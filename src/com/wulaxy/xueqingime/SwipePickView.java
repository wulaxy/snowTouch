package com.wulaxy.xueqingime;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 通用横滑选择条:中间固定选择框,选项横滑进框就选中,松手吸附
 * 居中,点选仍可用;首尾项靠两端留白也能滑进框正中。几何计算全部
 * 走 CategoryPicker,不在这里复制一套。
 *
 * 两种提交节奏:
 * - MODE_IMMEDIATE(分类):进框即回调,内容实时跟着定位;
 * - MODE_SETTLE(排序/剪贴板/主题):滑动中只回调预览样式,松手
 *   吸附或点选后才回调提交,避免横滑途中反复重建列表卡顿。
 *
 * 宽高变化(旋转/悬浮窗变宽变窄)重算留白并把当前项回正。
 * 横滑与内容竖滑互不抢:只吃横向手势,竖滑交给父容器。
 */
public final class SwipePickView extends FrameLayout {
    public interface Listener {
        /** 滑动中/进框时的预览(排序类不重建列表,只换选中样式)。 */
        void onPreview(int index);
        /** 真正提交(吸附/松手/点选);分类模式=每次进框。 */
        void onCommit(int index);
    }

    public static final int MODE_IMMEDIATE = 0;
    public static final int MODE_SETTLE = 1;

    private final HorizontalScrollView scroll;
    private final LinearLayout tabsBox;
    private final List<TextView> tabs = new ArrayList<>();
    /** 选项格宽 dp:至少与选择框同宽,选框里只完整框住一项,不露邻项半截字。 */
    private final int cellWDp;
    private final int boxWDp;
    private final int mode;
    private View box;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private int selected;
    private int lastCommitted = -1;
    private boolean touching;       // 手指正滑这一行
    private boolean programmatic;   // 程序在挪框,位置变化不重选
    private int programmaticTargetX;
    private long driveUntilMs;      // 选择驱动内容的保护期
    private boolean laidOut;
    private final Runnable snap = this::snapToSelected;
    private final Runnable clearProgrammatic = () -> programmatic = false;

    public SwipePickView(Context ctx, String[] labels, String[] descriptions,
                         int itemWDp, int boxWDp, int mode) {
        super(ctx);
        this.boxWDp = CategoryPicker.BOX_W_DP; // 全局统一选框宽,不因入口胖瘦不一
        this.cellWDp = Math.max(itemWDp, this.boxWDp);
        this.mode = mode;
        scroll = new HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setHorizontalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(28));
        tabsBox = new LinearLayout(ctx);
        tabsBox.setOrientation(LinearLayout.HORIZONTAL);
        tabsBox.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tab = new TextView(ctx);
            tab.setText(labels[i]);
            tab.setTextSize(13);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setIncludeFontPadding(false);
            tab.setPadding(dp(CategoryPicker.BOX_PAD_H_DP), 0,
                    dp(CategoryPicker.BOX_PAD_H_DP), 0);
            if (descriptions != null && i < descriptions.length) {
                tab.setContentDescription(descriptions[i]);
            }
            tab.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(cellWDp), dp(CategoryPicker.TAB_H_DP)));
            tab.setOnClickListener(v -> {
                vibrate();
                commitIndex(idx, true);
            });
            tabs.add(tab);
            tabsBox.addView(tab);
        }
        scroll.addView(tabsBox, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        addView(scroll, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        View box = new View(ctx);
        this.box = box;
        box.setBackground(buildBoxBg());
        box.setClickable(false);
        box.setFocusable(false);
        box.setContentDescription("选择框");
        // 全局统一选框几何:宽/高/圆角全走 CategoryPicker,各页胖瘦一致
        LayoutParams bp = new LayoutParams(dp(boxWDp),
                dp(CategoryPicker.BOX_H_DP));
        bp.gravity = Gravity.CENTER;
        addView(box, bp);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (programmatic) {
                if (Math.abs(x - programmaticTargetX) <= 2) {
                    programmatic = false;
                    main.removeCallbacks(clearProgrammatic);
                }
                return;
            }
            if (getWidth() <= 0) return;
            int near = CategoryPicker.nearest(x, tabs.size(), getWidth(),
                    dp(cellWDp));
            if (near != selected) previewIndex(near);
            if (!touching) scheduleSnap(); // 惯性停下后吸附
        });
        styleSelected();
    }

    /**
     * 在外层统一跟踪触摸:子项可点击时 ScrollView 自己的 OnTouchListener
     * 收不到 ACTION_DOWN,会误以为没在触摸,拖动中提前吸附跟手指打架。
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true;
                programmatic = false;
                main.removeCallbacks(snap);
                main.removeCallbacks(clearProgrammatic);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                // 松手即吸回最近项(短延迟让 ScrollView 先结束手势/惯性)
                scheduleSnap();
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0) return;
        int pad = CategoryPicker.sidePad(w, dp(cellWDp));
        tabsBox.setPadding(pad, 0, pad, 0);
        laidOut = true;
        // 首帧子选项还没按新留白量完,scrollTo 会被钳在 0;
        // 先在 layout 后再回正一次,下一帧再兜底一次,保证初始
        // 选中项一定吸附居中(之前只 post 一次会停在 0/半截)。
        post(() -> {
            if (laidOut) center(selected, false);
        });
        postDelayed(() -> {
            if (laidOut && !touching) center(selected, false);
        }, 48);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right,
                            int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (getWidth() > 0) {
            laidOut = true;
            // 每次布局(含子选项留白重算/旋转/悬浮变宽)都把当前项
            // 稳在选框正中;用户正拖时不抢。
            if (!touching) center(selected, false);
        }
    }

    /** 换文案(剪贴板本地/云端带条数、主题名不变)。 */
    public void setLabel(int index, String text) {
        if (index < 0 || index >= tabs.size()) return;
        TextView t = tabs.get(index);
        if (t.getText() == null || !text.contentEquals(t.getText())) {
            t.setText(text);
        }
    }

    /** 程序设定选中并把选项吸进中间选框(初始/回显用)。 */
    public void setSelected(int index) {
        setSelectedInternal(index, true);
    }

    /** 程序设定选中;centerIt=true 时把选项滑进框。 */
    public void setSelected(int index, boolean centerIt) {
        setSelectedInternal(index, centerIt);
    }

    private void setSelectedInternal(int index, boolean centerIt) {
        selected = Math.max(0, Math.min(tabs.size() - 1, index));
        // 程序设定即已生效的选中项,作为 MODE_SETTLE 的提交基准,
        // 避免第一次轻触/吸附时无意义再提交重建一次。
        lastCommitted = selected;
        styleSelected();
        if (centerIt && !touching) center(selected, false);
    }

    public int selected() {
        return selected;
    }

    public boolean isUserDriving() {
        return touching || System.currentTimeMillis() < driveUntilMs;
    }

    /** 内容滚到哪段,分类选择框自动跟进(用户正滑时不抢)。 */
    public void syncFromContent(int cat, boolean animate) {
        syncFromContent(cat, animate, false);
    }

    public void syncFromContent(int cat, boolean animate, boolean force) {
        if (!force && isUserDriving()) return;
        int idx = Math.max(0, Math.min(tabs.size() - 1, cat));
        if (idx == selected) {
            if (animate) center(idx, true);
            return;
        }
        selected = idx;
        styleSelected();
        center(idx, animate);
    }

    /** 只刷选中样式,不挪位置(重建列表/排序切换时用)。 */
    public void refreshStyle() {
        styleSelected();
    }

    /** 主题切换后重刷描边与字色(设置页主题条自身要跟着变)。 */
    public void refreshColors() {
        if (box != null) box.setBackground(buildBoxBg());
        styleSelected();
    }

    /** 统一样式选择框:圆角描边、透明底,不画文字下划线。 */
    private GradientDrawable buildBoxBg() {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(CategoryPicker.BOX_RADIUS_DP));
        bg.setColor(0x00000000); // 只描边无底色,选中靠蓝字+蓝框
        bg.setStroke(Math.max(1, dp(CategoryPicker.BOX_STROKE_DP)),
                Theme.BLUE);
        return bg;
    }

    private void previewIndex(int near) {
        selected = near;
        styleSelected();
        vibrateTick();
        driveUntilMs = System.currentTimeMillis() + 500;
        if (listener != null) listener.onPreview(near);
        if (mode == MODE_IMMEDIATE) {
            lastCommitted = near;
            if (listener != null) listener.onCommit(near);
        }
    }

    /** 点选/吸附后提交;animate 时先滑进框再回调。 */
    private void commitIndex(int idx, boolean centerIt) {
        main.removeCallbacks(snap);
        selected = Math.max(0, Math.min(tabs.size() - 1, idx));
        styleSelected();
        driveUntilMs = System.currentTimeMillis() + 500;
        if (centerIt) center(selected, true);
        boolean changed = selected != lastCommitted;
        lastCommitted = selected;
        if (listener != null && (mode == MODE_IMMEDIATE || changed)) {
            listener.onCommit(selected);
        }
    }

    private void styleSelected() {
        for (int i = 0; i < tabs.size(); i++) {
            boolean sel = i == selected;
            TextView t = tabs.get(i);
            t.setSelected(sel);
            t.setTextColor(sel ? Theme.BLUE_DEEP : Theme.MUTED);
            t.setTypeface(sel
                    ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    : Typeface.DEFAULT);
            // 选框下不再画文字下划线(蓝字+蓝框已表明选中)
            int flags = t.getPaintFlags()
                    & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG;
            t.setPaintFlags(flags);
            StateListDrawable bg = new StateListDrawable();
            GradientDrawable pressed = new GradientDrawable();
            pressed.setShape(GradientDrawable.RECTANGLE);
            pressed.setCornerRadius(dp(CategoryPicker.SEL_RADIUS_DP));
            pressed.setColor(Theme.TINT);
            GradientDrawable normal = new GradientDrawable();
            normal.setShape(GradientDrawable.RECTANGLE);
            normal.setCornerRadius(dp(CategoryPicker.SEL_RADIUS_DP));
            normal.setColor(0x00000000);
            bg.addState(new int[]{android.R.attr.state_pressed}, pressed);
            bg.addState(new int[]{}, normal);
            t.setBackground(bg);
        }
    }

    private void scheduleSnap() {
        main.removeCallbacks(snap);
        main.postDelayed(snap, 70);
    }

    /** 松手吸附:最近的选项滑到框正中;排序类在这里提交一次。 */
    private void snapToSelected() {
        if (touching || getWidth() <= 0) return;
        driveUntilMs = System.currentTimeMillis() + 500;
        center(selected, true);
        if (listener != null && CategoryPicker.shouldCommitOnSnap(
                mode == MODE_SETTLE, selected, lastCommitted)) {
            lastCommitted = selected;
            listener.onCommit(selected);
        }
    }

    private void center(int idx, boolean animate) {
        if (touching || !laidOut || getWidth() <= 0) return;
        int x = CategoryPicker.scrollXFor(idx, tabs.size(), getWidth(),
                dp(cellWDp));
        if (Math.abs(x - scroll.getScrollX()) <= 1) {
            programmatic = false;
            return;
        }
        programmatic = true;
        programmaticTargetX = x;
        main.removeCallbacks(clearProgrammatic);
        if (animate) {
            scroll.smoothScrollTo(x, 0);
            main.postDelayed(clearProgrammatic, 900);
        } else {
            scroll.scrollTo(x, 0);
            main.postDelayed(clearProgrammatic, 60);
        }
    }

    /** 选项变化轻震动;点选/吸附由调用处显式震一次。 */
    private void vibrateTick() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private void vibrate() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }
}
