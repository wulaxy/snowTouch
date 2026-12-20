package com.wulaxy.xueqingime;

import android.animation.ValueAnimator;
import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Outline;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.inputmethodservice.InputMethodService;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.OverScroller;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/**
 * 雪青输入法 0.0.19:26 键 QQ 手势(点击小写/上滑数字标点符号/下滑大写),
 * 拼音高频词优先+选词学习,本地 Paraformer 语音,坚果云 WebDAV 剪贴板同步,
 * 编辑/表情面板,键盘内翻译模式,简繁转换(OpenCC)。
 * UI 0.0.7 重做:借鉴 FlorisBoard 工具栏/候选条、HeliBoard 键位分级
 * (normal/function/space/action)、Gboard 功能键分层与回车强调的设计语言,
 * 只学比例与配色逻辑,图标全部自绘线条,不抄任何开源代码与资产。
 * 0.0.8 编辑交互重做:选区预览条+十字键长按连移,没选中复制剪切置灰。
 * 0.0.9 翻译改键盘内模式(参照 Gboard 翻译模式交互):不换屏,顶栏变翻译栏,
 * 打字先进原文缓冲,防抖自动翻译,译文预览点按/回车上屏,留在模式继续下一句;
 * 旧整屏翻译面板删除。
 * 0.0.10 表情按 Gboard 表情栏形态重做(搜索栏+底部类目图标栏)。
 * 0.0.11 表情再简化:只保留底部一条文字类目栏,搜索栏/分段栏收掉,
 * 退格改右下悬浮胶囊,搜索藏进底部栏小放大镜。只学布局交互,不抄资产。
 * 0.0.12 表情面板恢复正常顶栏常驻(候选/工具图标照常可用),
 * 面板只占键盘区高度,格子微压保住一屏 4 行。
 * 0.0.13 设置补齐:震动/按键音/键盘高度/候选字号个数/手势与长按阈值/
 * 英文自动大写/双击空格句号/学习与自动同步开关等,设置页改完回键盘生效。
 * 0.0.14 五条:符号改翻页浮现键面(旧整页符号界面删除);顶栏重排
 * (功能/编辑/繁/译/表情/剪贴板/收起,删标点条与设置齿轮,设置收进
 * 功能面板);顶栏四态文字对齐(录音电平条独立绘制不压字);
 * 拼音音节切分+词频 DP 整句/简拼/叠字/兜底。
 * 0.0.15 纠正:底行恢复「符号」「123」两键,点「符号」翻上一页、
 * 点「123」翻下一页(不是打开符号界面,也不是单键切页);
 * 符号层扩到 6 页且全局不重复(底行 ，。/《》 不进浮现层)。
 * 0.0.16 改名:底行两键键面直接写「上一页」「下一页」,
 * 不再写「符号」「123」,方向小字去掉,功能不变。
 * 0.0.17 顶栏常驻两行(高度恒定不跳):第一行图标+组词+前段候选,
 * 第二行整行续排候选+展开箭头,无组词放最近表情;展开箭头开
 * 候选网格页(键盘区全部候选)。云端语音纠错(默认关,智谱预设,
 * 原文先上屏、结果预览点按替换)。
 * 0.0.18:键面小符号加深、编辑按钮重做、翻译不预填剪贴板、
 * 删面板标题行。0.0.19 七条:顶栏第一行图标全靠左(功能/编辑/
 * 繁/译/表情/剪贴板)拼音热词靠后;空闲第二行混排(剪贴板胶囊+
 * 常用短语+4 表情);小符号与字母同色;候选展开画细格子、展开
 * 箭头展开态变 ∧;右上角 ∧○∨ 三用箭头(上滑抬高/点击退出板块/
 * 下滑关闭,抬高态下滑先落回);各页面默认高度统一,只有箭头
 * 上滑才抬高;箭头图标 ∧○∨ 自绘,抬高态蓝底白线。
 * 0.0.20 真机反馈三条:∧○∨ 点击改返回上一次状态(状态栈:
 * 板块+高度+翻译/表情搜索子状态,逐步回退,栈空收起);拖动
 * 跟手连续高度(下限默认 0.8、上限总高屏幕 70%,拖到下限再
 * 下滑松手关闭);默认高度真统一(固定高 body,翻译/搜索栏在
 * body 内挤压键盘区,修搜索页高 153dp、翻译矮 1dp)。
 * 0.0.21 简拼整句/k-best/上下文搭配/模糊;0.0.22 表情自绘网格
 * 治卡手、kashou 垃圾候选修。0.0.23 顶栏两行重排:操作键分
 * 两排左边(第一行功能/编辑/繁,第二行译/表情/剪贴板),第一行
 * 上排热度候选第二行精准音去重补位,最右把手/展开不变;把手
 * 手势意图:慢拖只改高绝不关闭,关闭唯一手势=快速下甩,
 * 接近关闭区变红提示。
 * 0.0.24 单字全表:展开页懒加载 chars.txt 全部单字含生僻,
 * 自绘网格只画可见行滚动到底;把手判定改时长+停留:短暂
 * 甩动无停留才关闭,有停留一律调整高度。
 * 0.0.27 两排自适应+左侧 2×3+词左对齐+语音修复。
 * 0.0.28 翻译按标注重做:翻译栏整排删除不加高,复用顶栏两行
 * (第一行原文、第二行译文点按上屏),右侧框整高切换语言对
 * (中英/中日/中韩,把手/展开让位),退出靠左侧译按钮
 * 开关态;组词时两行临时回候选。0.0.29 语言切换改弹窗
 * 列表点选,不循环点按;tanchuang 弹窗词补进热词、嗯段
 * 与句中语气词段重罚,不抢切分。
 */
public class ImeService extends InputMethodService {
    // 蓝白色板:底浅蓝灰、字母键白、功能键蓝灰、动作键(换行)蓝,层次靠色阶不靠描边
    private static final int BLUE = Theme.BLUE;
    private static final int BLUE_DEEP = Theme.BLUE_DEEP;
    private static final int INK = Theme.INK;
    private static final int MUTED = Theme.MUTED;
    private static final int COMP_INK = Theme.COMP_INK;
    private static final int COMP_CURSOR = Theme.COMP_CURSOR;
    private static final int SUB = Theme.SUB;
    private static final int LINE = Theme.LINE;
    private static final int BG = Theme.BG;
    private static final int TOPBAR = Theme.TOPBAR;
    private static final int FUNC = Theme.FUNC;
    private static final int FUNC_PRESSED = Theme.FUNC_PRESSED;
    private static final int KEY_PRESSED = Theme.KEY_PRESSED;
    private static final int TINT = Theme.TINT;

    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};

    // 0.0.13 设置缓存:每次打开键盘从 Prefs 刷新,设置页改完回来即生效
    private boolean setVibrateOn = true;
    private long setVibrateMs = 8;
    private boolean setKeySound;
    private int setHeightIdx = 1;
    private float setCandSizeSp = 15.5f;
    private int setCandCount = 30;
    private int setSwipeDp = 20;
    private int setLongPressMs = 300;
    private boolean setAutoCap = true;
    private boolean setDoubleSpace = true;
    private boolean setLearnOn = true;
    private String lastCommitted = ""; // 上一个上屏词,给候选做上下文搭配
    private long lastSpaceAtMs;

    // 后台线程发布、主线程读,volatile 保证看得见
    private volatile PinyinEngine engine;
    private volatile S2T s2t;
    private volatile boolean s2tLoading;
    private boolean traditional;
    private SyncManager sync;
    private VoiceEngine voice;
    private final Handler main = new Handler(Looper.getMainLooper());

    private boolean chinese = true;
    private int symbolPage; // 上滑浮现层固定第 1 页常用(完整符号走符号页)
    private boolean capsLock;
    private final StringBuilder composition = new StringBuilder();
    private int compCursor = -1; // 组词光标:-1 跟随末尾,点拼音串后落字母间
    private int compWindowStart; // 长串显示窗口起始(点选定位换算用)
    private int compWindowChars = 36; // 整宽拼音条一窗字母数(按实宽算)
    private List<PinyinEngine.Cand> candidates = new ArrayList<>();

    private LinearLayout candidateRow;   // 第一行智能候选(热度/使用,左功能/编辑/繁)
    private LinearLayout candidateRow2;  // 第二行精准音候选/空闲混排/预览(左译/表情/剪贴板)
    private View candExpandBtn;          // 第二行右端四宫格(更多/展开,常驻)
    private IconView candExpandIcon;     // 四宫格:普通/返回(表情符号)/展开(组词)三态
    private FrameLayout stackView;       // 键盘区/面板区,在固定高 body 内填剩余
    private LinearLayout bodyBox;        // 固定高容器:栏显示挤压键盘区,总高恒定
    private View rightDivider;           // 右侧把手/四宫格间横分割线(常驻)
    private LinearLayout translateLangBox; // 语言框(翻译时整高,与调整/四宫格并排):上/⇄/下
    private TextView translateTopLangBtn;    // 上行语言,点按弹窗选
    private TextView translateBottomLangBtn; // 下行语言,点按弹窗选
    private TextView translateSwapBtn;       // 中间 ⇄,点按上下互换
    private int langPopupTargetRow;          // 语言弹窗正在给哪一行选
    private FrameLayout langPopup;       // 语言选择弹窗浮层(0.0.29,键盘内)
    private final List<TextView> langPopupRows = new ArrayList<>();
    private float bodyDp = -1;           // 当前 body 高 dp(拖动连续可变)
    private final TopBarLogic.NavStack navStack = new TopBarLogic.NavStack();
    private boolean applyingState;       // 回退应用快照中,不再压栈
    private View handleBtn;              // 右上角 ∧○∨
    private IconView handleIcon;
    private boolean handleCloseArmed;    // 拖动接近关闭区:把手变色预警
    private LinearLayout candPanel;      // 候选展开网格页(占键盘区)
    private CandGridView candGrid;       // 自绘网格:全表上千字只画可见行
    private boolean charsLoading;        // 单字全表懒加载中(展开页首次开)
    private boolean candExpanded;
    private TextView statusView;
    private KeyView spaceKey;
    private KeyView langKey;
    private LinearLayout keysBox;
    private View clipboardPanel;
    private LinearLayout clipboardList;
    private boolean clipCloudTab;       // 剪贴板页签:false=本地 true=云端
    private TextView clipTabLocal;
    private TextView clipTabCloud;
    private HorizontalScrollView candScroll;   // 顶栏第一行候选(剪贴板打开时让位给页签)
    private HorizontalScrollView candScroll2;  // 顶栏第二行候选(剪贴板打开时让位给同步/关闭)
    private LinearLayout clipTopTabs;          // 剪贴板打开:搜索+本地/云端页签占顶栏第一行
    private LinearLayout clipTopActions;       // 剪贴板打开:排序选择+同步占顶栏第二行
    private int clipSortMode = 1;              // 0优先 1最新 2常用 3固定;默认最新(时间降序)
    private final float[] clipSortLineFrac = new float[4]; // 选中下划线生长进度
    private final List<TextView> clipSortBtns = new ArrayList<>();
    private boolean clipSearchMode;            // 搜索态:面板缩到上半,键盘露出打字过滤
    private final StringBuilder clipQuery = new StringBuilder();
    private TextView clipSearchView;
    private TextView clipSearchClear;
    private TextView funcAppContentBtn;        // 四宫格应用内容:抬高/遮盖
    private TextView funcFloatingBtn;          // 四宫格悬浮键盘:开/关
    private View rootView;                     // 输入法根视图(悬浮圆角)
    private float floatXDp = Float.NaN;        // 悬浮位置(拖动中实时值)
    private float floatBottomDp = Float.NaN;
    private TextView funcSyncStatus;           // 剪贴板四宫格同步状态/反馈
    private TextView funcAutoSyncBtn;          // 剪贴板四宫格自动同步开关
    private boolean funcClipboardContext;      // 四宫格上下文:剪贴板态只同步三行
    private LinearLayout generalFuncGrid;      // 通用四宫格方块瓷砖 3x2
    private LinearLayout clipFuncGrid;         // 剪贴板四宫格方块瓷砖 3x1
    private float clipSavedBodyDp = -1;        // 搜索抬高前 body 高,退出恢复
    private FrameLayout clipActionOverlay; // 长按卡片:固定/删除浮层
    private LinearLayout funcPanel;
    private LinearLayout editPanel;
    private FrameLayout emojiPanel;
    private FrameLayout symbolPanel;      // 独立符号页(分类网格可滚动)
    private ScrollView symbolScroll;
    private final List<View> symbolSectionViews = new ArrayList<>(); // 各分类段头,点分类下滑定位
    private boolean symbolScrollSync = true; // 滚动高亮跟随(重建恢复位置时关)
    private final List<TextView> symbolTabViews = new ArrayList<>();
    private final List<TextView> symbolSortViews = new ArrayList<>();
    private int symbolCat;  // 面板分类(下排):标点/数学/货币单位/箭头特殊/希腊
    private int symbolSort; // 排序(上排):常用/时间/自定义/默认
    private LinearLayout topBarView;
    private View topDivider;
    private EmojiGridView emojiGridView; // 自绘网格(0.0.22 滚动优化)
    private final List<TextView> emojiTabViews = new ArrayList<>();
    private final List<TextView> emojiSortViews = new ArrayList<>();
    private int emojiCat;  // 面板分类(下排):笑脸/手势/动物/食物/活动/物品/符号/颜文字
    private int emojiSort; // 排序(上排):常用/时间/自定义/默认
    // 表情/符号像剪贴板一样排版:面板区只剩网格,底栏类目栏删除。
    // 上排是排序(常用/时间/自定义/默认),下排才是分类;
    // 常用/最近是排序不是分类。表情上排搜索框+排序,符号无搜索
    // 上排只放排序。排序作用于当前分类内,长按固定到前面。
    private LinearLayout emojiTopTabs;    // 表情顶栏第一行:搜索+排序
    private LinearLayout emojiTopActions; // 表情顶栏第二行:分类选择框
    private LinearLayout symbolTopTabs;   // 符号顶栏第一行:排序(无搜索)
    private LinearLayout symbolTopActions;// 符号顶栏第二行:分类选择框
    private CategoryPickerView emojiCatPicker;  // 表情分类选择框(中间固定框)
    private CategoryPickerView symbolCatPicker; // 符号分类选择框(中间固定框)
    // 表情搜索:搜索框恒占上栏第一行(组词不消失),下栏第二行
    // 是打字候选栏(拼音候选,没组词空着不放常用词),
    // 结果贴键盘区上方,退出回表情面板
    private LinearLayout emojiSearchBar;
    private LinearLayout emojiSearchResults;
    private EmojiGridView emojiSearchGrid;
    private TextView emojiSearchEmpty;
    private TextView emojiSearchQueryView;
    private boolean emojiSearchMode;
    private final StringBuilder emojiQuery = new StringBuilder();
    // 键盘内翻译模式(0.0.9;0.0.28 复用顶栏两行):状态机在
    // TranslateMode,这里只管顶栏原文/译文/语言框与防抖/联网
    private final TranslateMode translateMode = new TranslateMode();
    private String translateDoneKey = ""; // 上次成功翻译的原文+方向,防重复联网
    private String translateDoneResult = "";
    private final Runnable translateDebounce = this::doTranslateNow;
    private boolean selectMode;
    private View translateTopBtn;     // 顶栏翻译按钮,激活时蓝字+下划线(S2)
    private View tradTopBtn;          // 顶栏繁简按钮(与底行表情调换),繁体时蓝+下划线
    private IconView tradTopIcon;
    private IconView translateTopIcon;
    private RecordBubbleView recordBubble; // 空格上方录音气泡(状态/电平/上滑取消全收一处)
    private TextView selectBtn;
    private TextView editPreview;
    private TextView editCopyBtn;
    private TextView editCutBtn;
    private TextView editPasteBtn;
    private TextView editTradBtn;
    private TextView editSimpBtn;

    // 语音结果双行:识别原文直接上屏并显示上排,下排整行放优化
    // 结果;优化入口是右下四宫格位置的无字图标(语音态变身),
    // 点它才走云端(默认关需 Key),
    // 点下排优化文字替换上屏;继续打字/切框作废双行(原文已上屏不丢)
    private final VoicePolish.Tracker polishTracker = new VoicePolish.Tracker();
    private boolean polishBusy;
    private String polishPreview; // 下排待点按替换的优化结果,null=没有
    private String voiceText;     // 上排识别原文,null=没有语音双行
    private String voiceNotice;   // 下排提示(未开启/失败/无需优化),null=占位文案
    private boolean voiceNoticeSettings; // 提示时右侧按钮变「去设置」

    private volatile boolean recording;
    private volatile boolean tailCapture; // 松手后多录 300ms 收字尾,期间界面已切识别中
    private long recordStartMs;
    private boolean recordCancelArmed;
    private Thread recordThread;
    private final short[] recordBuf = new short[16000 * 60];
    private int recordLen;
    private volatile double recordLevelDb = -60; // 实时电平,气泡显示
    private volatile double recordMaxPeak;       // 本次录音最大峰值,判麦克风没声音
    private volatile boolean recordError;        // AudioRecord 启动失败/读取出错
    private int voiceErrorToken;                 // 错误气泡自动收起的代次,防误收新录音气泡

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 圆角底:fill 填充,stroke<=0 不描边。 */
    private GradientDrawable roundedBg(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(fill);
        if (stroke != 0) g.setStroke(Math.max(1, dp(0.75f)), stroke);
        return g;
    }

    /** 带按下态的圆角底。 */
    private StateListDrawable pressBg(int fill, int pressed, float radiusDp) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(pressed, 0, radiusDp));
        // 实心键带一圈细描边,白键在浅底上边缘更清爽;透明底不描
        sd.addState(new int[]{}, roundedBg(fill,
                fill == 0 ? 0 : LINE, radiusDp));
        return sd;
    }

    // ---------- 选中态 S2:蓝字+下划线,无底色(全局统一) ----------
    // 页签/排序/分类/候选首选/语言/搜索词等文字选中都走这里:
    // 选中深蓝字+字下短线,未选灰字;按下才有浅蓝反馈(瞬时,
    // 不是选中底)。旧浅蓝胶囊在窄格里圆弧溢出,全部撤掉。

    private void styleSelectedText(TextView t, boolean sel,
                                   int selColor, int normalColor) {
        styleSelectedText(t, sel, selColor, normalColor, TINT);
    }

    private void styleSelectedText(TextView t, boolean sel,
                                   int selColor, int normalColor,
                                   int pressedColor) {
        t.setTextColor(sel ? selColor : normalColor);
        t.setTypeface(sel
                ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                : Typeface.DEFAULT);
        int flags = t.getPaintFlags();
        t.setPaintFlags(sel
                ? flags | Paint.UNDERLINE_TEXT_FLAG
                : flags & ~Paint.UNDERLINE_TEXT_FLAG);
        t.setBackground(pressBg(0x00000000, pressedColor, 10));
    }

    /** 图标/整行选中下划线:底部一小段蓝线,无底色;按下浅蓝反馈。 */
    private StateListDrawable selLineBg(boolean sel, boolean center,
                                        float lineWDp, float bottomDp,
                                        float leftDp) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(TINT, 0, 10));
        sd.addState(new int[]{}, sel
                ? new SelLineDrawable(center, lineWDp, bottomDp, leftDp)
                : roundedBg(0x00000000, 0, 10));
        return sd;
    }

    private final class SelLineDrawable extends Drawable {
        private final boolean center;
        private final float lineWDp, bottomDp, leftDp;
        float frac = 1f; // 下划线生长进度 0..1(选中动效)
        private final Paint selLinePaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        SelLineDrawable(boolean center, float lineWDp,
                        float bottomDp, float leftDp) {
            this.center = center;
            this.lineWDp = lineWDp;
            this.bottomDp = bottomDp;
            this.leftDp = leftDp;
            selLinePaint.setColor(BLUE_DEEP);
            selLinePaint.setStrokeWidth(Math.max(1f, dp(2)));
            selLinePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float w = dp(lineWDp) * Math.max(0f, Math.min(1f, frac));
            if (w < 1f) return;
            float x = center ? b.centerX() - w / 2f : b.left + dp(leftDp);
            float y = b.bottom - dp(bottomDp);
            canvas.drawLine(x, y, x + w, y, selLinePaint);
        }

        @Override public void setAlpha(int alpha) {
            selLinePaint.setAlpha(alpha);
        }

        @Override public void setColorFilter(
                android.graphics.ColorFilter cf) {
            selLinePaint.setColorFilter(cf);
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
        traditional = Prefs.traditional(this);
        voice = new VoiceEngine(this);
        sync = new SyncManager(this);
        sync.setListener(() -> {
            if (engine != null) engine.setLearned(Prefs.learnOn(this)
                    ? Prefs.userWords(this) : java.util.Collections.emptyMap());
            if (clipboardPanel != null && clipboardPanel.getVisibility() == View.VISIBLE) {
                refreshClipboardList();
            }
        });
        sync.start();
        new Thread(() -> {
            try {
                PinyinEngine e = new PinyinEngine(getAssets().open("pinyin.txt"));
                e.setDictConfig(Prefs.dictConfig(this));
                e.setPhrases(Prefs.phrases(this));
                e.setLearned(Prefs.learnOn(this) ? Prefs.userWords(this)
                        : java.util.Collections.emptyMap());
                e.setFuzzy(Prefs.fuzzyOn(this));
                e.setSortMode(Prefs.candSortIdx(this));
                // 词典本体就绪先发布能打字,三张可选表随后补:
                // 以前串行等全部解析完,切输入法立刻打字候选为空。
                // 表在引擎里整表换引用发布,打字中补上也安全
                engine = e;
                main.post(this::updateCandidates);
                try {
                    e.loadBigrams(getAssets().open("bigram.txt"));
                } catch (Throwable ignored) {
                    // 二元表缺失不挡打字,退回内置搭配
                }
                try {
                    e.loadTrigrams(getAssets().open("trigram.txt"));
                } catch (Throwable ignored) {
                    // 三元表缺失不挡打字,只是不做整句重排
                }
                try {
                    e.loadDictCats(getAssets().open("dict-cats.txt"));
                } catch (Throwable ignored) {
                    // 分类标签缺失不挡打字,分类功能整体不生效
                }
                main.post(this::updateCandidates);
            } catch (Throwable t) {
                CrashLog.write(this, "pinyin-load", t);
            }
        }, "pinyin-load").start();
        // 简繁词典真懒加载:繁体默认关,以前每次启动都白解析
        // 1MB opencc 并常驻;开着繁体才在启动时加载
        if (traditional) ensureS2t();
    }

    /** 需要简繁转换时才后台加载 opencc,只加载一次。 */
    private void ensureS2t() {
        if (s2t != null || s2tLoading) return;
        s2tLoading = true;
        new Thread(() -> {
            try {
                s2t = new S2T(getAssets().open("opencc.txt"));
                main.post(this::updateCandidates);
            } catch (Throwable t) {
                CrashLog.write(this, "opencc-load", t);
            } finally {
                s2tLoading = false;
            }
        }, "opencc-load").start();
    }

    /** 繁体模式下把要上屏的中文转繁体;词典没加载完就原样。 */
    private String maybeTraditional(String text) {
        return (traditional && s2t != null) ? s2t.toTraditional(text) : text;
    }

    @Override
    public void onDestroy() {
        stopRecording(false);
        if (sync != null) sync.stop();
        if (voice != null) voice.release();
        super.onDestroy();
    }

    private void refreshSettings() {
        traditional = Prefs.traditional(this);
        if (traditional) ensureS2t();
        setVibrateOn = Prefs.vibrateOn(this);
        setVibrateMs = ImeSettings.vibrateMs(Prefs.vibrateIdx(this));
        setKeySound = Prefs.keySoundOn(this);
        setHeightIdx = Prefs.heightIdx(this);
        setCandSizeSp = ImeSettings.candSizeSp(Prefs.candSizeIdx(this));
        setCandCount = ImeSettings.candCount(Prefs.candCountIdx(this));
        setSwipeDp = ImeSettings.swipeDp(Prefs.swipeIdx(this));
        setLongPressMs = ImeSettings.longPressMs(Prefs.longPressIdx(this));
        setAutoCap = Prefs.autoCap(this);
        setDoubleSpace = Prefs.doubleSpacePeriod(this);
        setLearnOn = Prefs.learnOn(this);
        if (engine != null) {
            engine.setLearned(setLearnOn ? Prefs.userWords(this)
                    : java.util.Collections.emptyMap());
            engine.setFuzzy(Prefs.fuzzyOn(this));
            engine.setSortMode(Prefs.candSortIdx(this));
            engine.setDictConfig(Prefs.dictConfig(this));
            engine.setPhrases(Prefs.phrases(this));
        }
        refreshTradBtn();
    }

    private boolean isPasswordField() {
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei == null) return false;
        int variation = ei.inputType & InputType.TYPE_MASK_VARIATION;
        return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                || variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    }

    /**
     * 应用内容开关:抬高(默认)不进全屏 extract,横竖屏都按
     * 普通输入法报高度/insets,应用在键盘上方缩放让位;
     * 遮盖只在横屏进 fullscreen extract 铺满盖住应用。
     * 悬浮键盘开着恒不进 extract。横屏高度另在
     * defaultBodyDp 按屏高封顶。
     */
    @Override
    public boolean onEvaluateFullscreenMode() {
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        return TopBarLogic.useFullscreenExtract(
                Prefs.appContentLift(this),
                Prefs.floatingKeyboard(this), landscape);
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        applyFloatingWindow(); // 系统每次显示可能重置窗口属性
    }

    /** 旋转时重算高度:横屏封顶、竖屏恢复,不等下次打开键盘。 */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateFullscreenMode();
        bodyDp = defaultBodyDp();
        if (clipSavedBodyDp > 0) clipSavedBodyDp = bodyDp;
        applyBodyHeight();
        applyFloatingWindow(); // 旋转后悬浮宽/位置按新屏钳制
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        refreshSettings();
        bodyDp = defaultBodyDp(); // 每次打开回到默认高度,拖动只当次有效
        navStack.clear();
        closePanels();
        if (keysBox != null) buildKeys(); // 高度等设置改完回来即生效
        applyBodyHeight();
        applyFloatingWindow();
        refreshFuncSwitches();
        refreshHandle();
        invalidatePolish();
        exitTranslateMode();
        lastCommitted = "";
        if (engine != null) engine.setContext("");
        composition.setLength(0);
        updateCandidates();
        if (!isPasswordField()) {
            sync.captureCurrent(); // 后台读不到,打开键盘补读刚复制的
            sync.pullIfStale();
            voice.prewarm();
        }
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        navStack.clear();
        closePanels();
        invalidatePolish();
        exitEmojiSearch(false);
        exitTranslateMode();
        stopRecording(false);
        super.onFinishInputView(finishingInput);
    }

    // ---------- 界面 ----------

    @Override
    public View onCreateInputView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Theme.BG_TOP, BG}));
        // 底部安全边距: 不让手势条压住空格键
        root.setPadding(0, 0, 0, dp(16));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = insets.getSystemWindowInsetBottom();
            v.setPadding(0, 0, 0, Math.max(dp(14), bottom + dp(4)));
            return insets;
        });

        // 顶栏常驻两行(高度恒定不跳):左侧四键 2 列×2 行打通
        // 两行高(编辑/剪贴板、繁简/译;表情与符号在底行左下,
        // 设置齿轮去掉、设置进四宫格),中间两行候选(第一行智能
        // 按热度/使用,第二行精准音),最右上 ∧○∨ 把手、下四宫格。
        // 左 2×2 与中间、中间与右侧之间各一根竖细分割线(左线各状态都在)。词左对齐:
        // 组词拼音从最左边起横在两排中间、替代那条横分隔线,
        // 横贯整个顶栏(含左四键区),条长随拼音长度伸缩;
        // 无组词时拼音条隐藏、分隔线照常露。
        LinearLayout topBox = new LinearLayout(this);
        topBox.setOrientation(LinearLayout.HORIZONTAL);
        topBox.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.WHITE, TOPBAR}));
        topBox.setPadding(dp(TopBarLogic.TOPBAR_SIDE_PAD_DP), 0,
                dp(TopBarLogic.TOPBAR_SIDE_PAD_DP), 0);
        topBarView = topBox;
        // 左侧四键区:2 列×2 行,每键 32×40.5,总宽 64
        LinearLayout leftGrid = new LinearLayout(this);
        leftGrid.setOrientation(LinearLayout.VERTICAL);
        translateTopBtn = iconButton(IconView.TRANSLATE, v -> {
            vibrate();
            pushNav();
            if (translateMode.isActive()) exitTranslateMode();
            else enterTranslateMode();
        });
        tradTopBtn = iconButton(IconView.TRAD, v -> {
            vibrate();
            toggleTraditional();
        });
        tradTopIcon = (IconView) ((FrameLayout) tradTopBtn).getChildAt(0);
        translateTopIcon =
                (IconView) ((FrameLayout) translateTopBtn).getChildAt(0);
        tradTopBtn.setContentDescription("繁简切换");
        // 调换后:翻译↔剪贴板、表情↔繁简(符号仍底行)
        View[][] leftKeys = {
            {iconButton(IconView.EDIT, v -> { pushNav(); togglePanel(editPanel); }),
             iconButton(IconView.CLIPBOARD, v -> { pushNav(); toggleClipboardPanel(); })},
            {tradTopBtn, translateTopBtn}};
        for (View[] rowKeys : leftKeys) {
            LinearLayout lr = new LinearLayout(this);
            lr.setOrientation(LinearLayout.HORIZONTAL);
            for (View k : rowKeys) {
                lr.addView(k, new LinearLayout.LayoutParams(
                        dp(TopBarLogic.ICON_W_DP),
                        ViewGroup.LayoutParams.MATCH_PARENT));
            }
            leftGrid.addView(lr, new LinearLayout.LayoutParams(
                    dp(TopBarLogic.LEFT_BLOCK_W_DP), 0, 1f));
        }
        // 四键之间也要细分割线(小宝纠正:不是左侧区右侧那条):
        // 覆盖层画,不占位不改键宽,不可点不挡触摸。与左右竖线
        // 连贯成格:竖线同长贯通两行,横线贯通左区、与竖线相交,
        // 并接上中间/右侧两行之间的横线,同一套颜色粗细。
        FrameLayout leftBox = new FrameLayout(this);
        leftBox.addView(leftGrid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        View leftInnerV = new View(this);
        leftInnerV.setBackgroundColor(TopBarLogic.TOP_DIVIDER_COLOR);
        FrameLayout.LayoutParams innerVLp = new FrameLayout.LayoutParams(
                Math.max(1, dp(TopBarLogic.TOP_DIVIDER_THICKNESS_DP)),
                dp(TopBarLogic.TOP_DIVIDER_V_LEN_DP));
        innerVLp.gravity = Gravity.CENTER;
        leftBox.addView(leftInnerV, innerVLp);
        View leftInnerH = new View(this);
        leftInnerH.setBackgroundColor(TopBarLogic.TOP_DIVIDER_COLOR);
        FrameLayout.LayoutParams innerHLp = new FrameLayout.LayoutParams(
                dp(TopBarLogic.LEFT_BLOCK_W_DP),
                Math.max(1, dp(TopBarLogic.TOP_DIVIDER_THICKNESS_DP)));
        // 与中间/右侧两行之间的横线同 y(第一行高 42),连成一条
        innerHLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        innerHLp.topMargin = dp(42);
        leftBox.addView(leftInnerH, innerHLp);
        topBox.addView(leftBox, new LinearLayout.LayoutParams(
                dp(TopBarLogic.LEFT_BLOCK_W_DP),
                ViewGroup.LayoutParams.MATCH_PARENT));
        topBox.addView(vDivider());
        // 中间大候选栏:两行,首词贴左分割线左对齐
        LinearLayout middleBox = new LinearLayout(this);
        middleBox.setOrientation(LinearLayout.VERTICAL);
        // 第一行:平时智能候选+行尾状态;剪贴板打开时本地/云端
        // 页签居中占这一行,候选/状态让位(面板区只剩卡片)
        FrameLayout topBar = new FrameLayout(this);
        candScroll = new HorizontalScrollView(this);
        candScroll.setHorizontalScrollBarEnabled(false);
        candidateRow = new LinearLayout(this);
        candidateRow.setOrientation(LinearLayout.HORIZONTAL);
        candidateRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        candScroll.addView(candidateRow);
        // 第一行=候选/短语滚动区 + 状态文字并排占位:状态出现时
        // 滚动区收窄,状态不再悬浮叠在短语/候选上(旧版 FrameLayout
        // 右对齐叠加,语音提示与「等一下」等短语字形互相穿插)
        LinearLayout firstRow = new LinearLayout(this);
        firstRow.setOrientation(LinearLayout.HORIZONTAL);
        firstRow.addView(candScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        topBar.addView(firstRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        clipTopTabs = new LinearLayout(this);
        clipTopTabs.setOrientation(LinearLayout.HORIZONTAL);
        clipTopTabs.setGravity(Gravity.CENTER_VERTICAL);
        clipTopTabs.setPadding(dp(8), 0, dp(4), 0);
        clipTopTabs.setBackgroundColor(TOPBAR);
        clipTopTabs.setClickable(true); // 覆盖层空白消费触摸,不穿透候选行
        clipTopTabs.setVisibility(View.GONE);
        // 页签旁搜索框填满空旷处:点开进搜索态打字过滤条目
        LinearLayout searchField = new LinearLayout(this);
        searchField.setOrientation(LinearLayout.HORIZONTAL);
        searchField.setGravity(Gravity.CENTER_VERTICAL);
        searchField.setBackground(roundedBg(Color.WHITE, LINE, 999));
        searchField.setPadding(dp(10), 0, dp(2), 0);
        searchField.setContentDescription("搜索剪贴板");
        searchField.addView(new IconView(IconView.SEARCH, MUTED),
                new LinearLayout.LayoutParams(dp(16), dp(16)));
        clipSearchView = new TextView(this);
        clipSearchView.setTextSize(13);
        clipSearchView.setSingleLine(true);
        clipSearchView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        clipSearchView.setIncludeFontPadding(false);
        clipSearchView.setGravity(Gravity.CENTER_VERTICAL);
        clipSearchView.setPadding(dp(6), 0, 0, 0);
        searchField.addView(clipSearchView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        clipSearchClear = new TextView(this);
        clipSearchClear.setText("×");
        clipSearchClear.setTextColor(MUTED);
        clipSearchClear.setTextSize(16);
        clipSearchClear.setGravity(Gravity.CENTER);
        clipSearchClear.setIncludeFontPadding(false);
        clipSearchClear.setBackground(pressBg(0x00000000, TINT, 999));
        clipSearchClear.setContentDescription("清空搜索");
        clipSearchClear.setOnClickListener(v -> {
            vibrate();
            clipQuery.setLength(0);
            composition.setLength(0);
            exitClipSearch();
            refreshClipboardList();
        });
        searchField.addView(clipSearchClear,
                new LinearLayout.LayoutParams(dp(Theme.MIN_TOUCH_DP), dp(Theme.MIN_TOUCH_DP)));
        searchField.setOnClickListener(v -> enterClipSearch());
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                0, dp(32), 1f);
        searchLp.setMargins(0, 0, dp(8), 0);
        clipTopTabs.addView(searchField, searchLp);
        clipTabLocal = clipTab("本地", false);
        clipTabCloud = clipTab("云端", true);
        clipTopTabs.addView(clipTabLocal);
        clipTopTabs.addView(clipTabCloud);
        FrameLayout.LayoutParams tabsLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        topBar.addView(clipTopTabs, tabsLp);
        refreshClipSearchField();
        middleBox.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        middleBox.addView(divider());
        // 第二行:平时精准音候选横滑,首词与第一行同 x 左对齐;
        // 剪贴板打开时同步/关闭靠右占这一行,候选让位
        FrameLayout secondRow = new FrameLayout(this);
        candScroll2 = new HorizontalScrollView(this);
        candScroll2.setHorizontalScrollBarEnabled(false);
        candidateRow2 = new LinearLayout(this);
        candidateRow2.setOrientation(LinearLayout.HORIZONTAL);
        candidateRow2.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        candScroll2.addView(candidateRow2);
        secondRow.addView(candScroll2, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        clipTopActions = new LinearLayout(this);
        clipTopActions.setOrientation(LinearLayout.HORIZONTAL);
        clipTopActions.setGravity(Gravity.CENTER_VERTICAL);
        clipTopActions.setPadding(dp(8), 0, dp(4), 0);
        clipTopActions.setBackgroundColor(TOPBAR);
        clipTopActions.setClickable(true);
        clipTopActions.setVisibility(View.GONE);
        // 排序点击切换(不下滑找):最新=时间降序(默认,排最前),
        // 优先=固定+常用+新鲜综合,常用=粘贴次数,固定=只看固定。
        // 输入视图会重建,按钮列表先清空——不清会把选中态刷到
        // 已脱离界面的旧按钮上,新按钮看不到选中(真机反馈)。
        clipSortBtns.clear();
        String[] sortLabels = {"最新", "优先", "常用", "固定"};
        int[] sortModes = {1, 0, 2, 3};
        for (int i = 0; i < sortLabels.length; i++) {
            final int mode = sortModes[i];
            TextView chip = new TextView(this);
            chip.setText(sortLabels[i]);
            chip.setTextSize(13);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setIncludeFontPadding(false);
            chip.setPadding(dp(13), 0, dp(13), 0);
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            chipLp.setMargins(dp(1), 0, dp(1), 0);
            chip.setLayoutParams(chipLp);
            chip.setOnClickListener(v -> {
                vibrate();
                clipSortMode = mode;
                refreshClipSortBtns(true);
                refreshClipboardList();
            });
            clipSortBtns.add(chip);
            clipTopActions.addView(chip);
        }
        refreshClipSortBtns();
        View clipSpacer = new View(this);
        clipTopActions.addView(clipSpacer, new LinearLayout.LayoutParams(
                0, 1, 1f));
        // 返回键盘走右下四宫格返回态,这里不再放关闭;
        // 原位放同步入口,进剪贴板同步瓷砖(立即同步/自动/账号)
        TextView syncBtn = toolButton("同步", v -> {
            vibrate();
            pushNav();
            funcClipboardContext = true;
            showPanel(funcPanel);
        });
        // 同步是动作不是选中项:无底色,别做成白胶囊冒充选中(S2)
        syncBtn.setBackground(pressBg(0x00000000, TINT, 999));
        syncBtn.setTextColor(MUTED);
        LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        cbp.setMargins(dp(8), 0, dp(4), 0);
        syncBtn.setLayoutParams(cbp);
        syncBtn.setPadding(dp(14), 0, dp(14), 0);
        clipTopActions.addView(syncBtn);
        FrameLayout.LayoutParams actionsLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        secondRow.addView(clipTopActions, actionsLp);
        // 表情/符号顶栏两行(同剪贴板):上排排序、下排分类,
        // 覆盖候选行,面板打开时露面;排序模式读回上次选择
        emojiSort = Prefs.emojiSortMode(this);
        symbolSort = Prefs.symbolSortMode(this);
        emojiTopTabs = buildEmojiTopTabs();
        emojiTopActions = buildEmojiTopActions();
        symbolTopTabs = buildSymbolTopTabs();
        symbolTopActions = buildSymbolTopActions();
        topBar.addView(emojiTopTabs, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        secondRow.addView(emojiTopActions, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        topBar.addView(symbolTopTabs, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        secondRow.addView(symbolTopActions, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        middleBox.addView(secondRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));
        // 拼音条覆盖层:从最左边起横在两排中间(y=42 分隔线处,
        // 高 18 上下各压 9),底色同顶栏遮住被拼音占的那段
        // 分隔线——拼音替代线,条长随拼音长度伸缩不整宽死占;
        // 长串开窗跟随光标,点选按左起字宽换算。无组词隐藏,
        // 分隔线恢复。状态短句也走这条。覆盖层挂 topBox 外层。
        statusView = new TextView(this);
        statusView.setTextColor(COMP_INK);
        statusView.setTextSize(12.5f);
        statusView.setSingleLine(true);
        statusView.setIncludeFontPadding(false);
        statusView.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        statusView.setPadding(dp(4), 0, dp(6), 0); // 从最左边开始
        statusView.setBackgroundColor(TOPBAR);
        statusView.setVisibility(View.GONE);
        statusView.setContentDescription("组词拼音,点按移动光标");
        statusView.setOnTouchListener((v, e) -> {
            if (composition.length() == 0) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    placeCompCursor(e.getX());
                    return true;
                case MotionEvent.ACTION_UP:
                    v.performClick();
                    return true;
                default:
                    return true;
            }
        });
        FrameLayout middleFrame = new FrameLayout(this);
        middleFrame.addView(middleBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        topBox.addView(middleFrame, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        topBox.addView(vDivider());
        // 右侧两列:翻译时语言框在左、调整/四宫格在最右常驻并排,
        // 非翻译只剩调整/四宫格一列;中间双行只收窄不重叠
        LinearLayout rightBox = new LinearLayout(this);
        rightBox.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout rightControls = new LinearLayout(this);
        rightControls.setOrientation(LinearLayout.VERTICAL);
        handleBtn = buildHandleButton();
        rightControls.addView(handleBtn, new LinearLayout.LayoutParams(
                dp(TopBarLogic.RIGHT_BTN_W_DP), dp(42)));
        rightDivider = divider();
        rightControls.addView(rightDivider);
        candExpandBtn = iconButton(IconView.MENU, v -> {
            vibrate();
            // 语音结果态:这个位置就是优化(无字图标),不展开/不进功能
            if (voiceText != null && composition.length() == 0
                    && !translateMode.isActive()) {
                if (voiceNoticeSettings && !polishBusy
                        && polishPreview == null) openSettings();
                else onOptimizeClicked();
                return;
            }
            // 表情搜索:四宫格返回态,点按退回表情面板
            if (emojiSearchMode) {
                navStack.clear();
                exitEmojiSearch(true);
                return;
            }
            // 表情/符号页:四宫格变返回(右上格半圆弧回退),与剪贴板
            // 一致点按直接退回键盘(底栏不再放 ABC)
            if ((emojiPanel != null
                    && emojiPanel.getVisibility() == View.VISIBLE)
                    || (symbolPanel != null
                    && symbolPanel.getVisibility() == View.VISIBLE)) {
                navStack.clear();
                closePanels();
                updateCandidates();
                return;
            }
            // 剪贴板面板:四宫格同样是返回态,点按直接退回键盘
            // (替代原第二行关闭按钮;同步入口在第二行右侧)
            if (clipboardPanel != null
                    && clipboardPanel.getVisibility() == View.VISIBLE) {
                navStack.clear();
                closePanels();
                updateCandidates();
                return;
            }
            pushNav();
            if (candExpanded) closePanels();
            else if (funcPanel.getVisibility() == View.VISIBLE
                    && funcClipboardContext) {
                // 剪贴板四宫格再点四宫格:回剪贴板卡片
                refreshClipboardList();
                showPanel(clipboardPanel);
            } else if (!candidates.isEmpty()) showPanel(candPanel);
            else {
                funcClipboardContext = false; // 空闲点四宫格=通用功能
                togglePanel(funcPanel);
            }
        });
        candExpandIcon = (IconView) ((FrameLayout) candExpandBtn).getChildAt(0);
        candExpandBtn.setContentDescription("更多/展开全部候选");
        rightControls.addView(candExpandBtn, new LinearLayout.LayoutParams(
                dp(TopBarLogic.RIGHT_BTN_W_DP), dp(38)));
        // 翻译语言框(双行可输入):上半上行语言、下半下行语言,
        // 各自点按弹窗选;中间 ⇄ 点按上下语言互换。与最右调整/
        // 四宫格并排同显,不让位、不挤压双行输入
        translateLangBox = new LinearLayout(this);
        translateLangBox.setOrientation(LinearLayout.VERTICAL);
        // 语言框无底色(S2):当前输入行语言蓝字+下划线,另一行灰字
        translateLangBox.setBackgroundColor(0x00000000);
        translateLangBox.setVisibility(View.GONE);
        translateTopLangBtn = langSlotButton(0);
        translateSwapBtn = new TextView(this);
        translateSwapBtn.setText("⇄");
        translateSwapBtn.setTextSize(14);
        translateSwapBtn.setTextColor(BLUE_DEEP);
        translateSwapBtn.setGravity(Gravity.CENTER);
        translateSwapBtn.setIncludeFontPadding(false);
        translateSwapBtn.setContentDescription("上下语言互换");
        translateSwapBtn.setBackground(pressBg(0x00000000, FUNC_PRESSED, 8));
        translateSwapBtn.setOnClickListener(v -> {
            vibrate();
            hideLangPopup();
            main.removeCallbacks(translateDebounce);
            translateMode.swapLanguages();
            refreshTranslateUi();
            // 互换后译文仍有效;没译文且有原文才补翻
            if (translateMode.hasSource() && !translateMode.hasResult()) {
                doTranslateNow();
            }
        });
        translateBottomLangBtn = langSlotButton(1);
        translateLangBox.addView(translateTopLangBtn,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 32f));
        translateLangBox.addView(translateSwapBtn,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 17f));
        translateLangBox.addView(translateBottomLangBtn,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 32f));
        rightBox.addView(translateLangBox, new LinearLayout.LayoutParams(
                dp(TopBarLogic.TRANSLATE_LANG_W_DP),
                ViewGroup.LayoutParams.MATCH_PARENT));
        rightBox.addView(rightControls, new LinearLayout.LayoutParams(
                dp(TopBarLogic.RIGHT_BTN_W_DP),
                ViewGroup.LayoutParams.MATCH_PARENT));
        topBox.addView(rightBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        // 拼音条覆盖整个顶栏(含左四键区):topBox 外包一层
        // FrameLayout,拼音条从最左压在两排中间分隔线处,
        // 宽度随拼音长度伸缩(refreshCompositionStatus 里定)
        FrameLayout topFrame = new FrameLayout(this);
        topFrame.addView(topBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams statusLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(18));
        statusLp.gravity = Gravity.TOP | Gravity.LEFT;
        statusLp.topMargin = dp(42 - 9);
        topFrame.addView(statusView, statusLp);
        root.addView(topFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(TopBarLogic.TOPBAR_DP)));
        refreshTopBarStates();
        refreshTranslateChrome();
        topDivider = divider();
        LinearLayout.LayoutParams topDivLp =
                (LinearLayout.LayoutParams) topDivider.getLayoutParams();
        topDivLp.setMargins(dp(TopBarLogic.TOPBAR_SIDE_PAD_DP), 0,
                dp(TopBarLogic.TOPBAR_SIDE_PAD_DP), 0);
        root.addView(topDivider);
        // 固定高 body(0.0.20 高度真统一):表情搜索栏+结果区在
        // body 内,显示时挤压键盘区(stack 权重填剩余),各页面总高
        // 构造上恒定;只有拖 ∧○∨ 才连续改变 body 高。翻译复用
        // 顶栏两行(0.0.28),不占 body、键盘区不被挤压。
        bodyBox = new LinearLayout(this);
        bodyBox.setOrientation(LinearLayout.VERTICAL);
        if (bodyDp < 0) bodyDp = defaultBodyDp();
        root.addView(bodyBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(bodyDp)));
        // 表情搜索栏融入顶栏第一行(覆盖第一候选行,组词时也不
        // 消失,候选走第二行),不再在 body 里单独占一行;
        // 结果区贴键盘区上方一体排版
        emojiSearchBar = buildEmojiSearchBar();
        emojiSearchBar.setVisibility(View.GONE);
        topBar.addView(emojiSearchBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        emojiSearchResults = new LinearLayout(this);
        emojiSearchResults.setOrientation(LinearLayout.VERTICAL);
        emojiSearchResults.setBackgroundColor(BG);
        emojiSearchResults.setClickable(true);
        emojiSearchResults.setVisibility(View.GONE);
        bodyBox.addView(emojiSearchResults, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0,
                TopBarLogic.SEARCH_RESULTS_RATIO));
        FrameLayout stack = new FrameLayout(this);
        stackView = stack;
        keysBox = new LinearLayout(this);
        keysBox.setOrientation(LinearLayout.VERTICAL);
        keysBox.setPadding(dp(4), dp(4), dp(4), dp(3));
        stack.addView(keysBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        clipboardPanel = buildClipboardPanel();
        clipboardPanel.setVisibility(View.GONE);
        stack.addView(clipboardPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        funcPanel = buildFuncPanel();
        editPanel = buildEditPanel();
        emojiPanel = buildEmojiPanel();
        symbolPanel = buildSymbolPanel();
        candPanel = buildCandPanel();
        for (View panel : new View[]{
                funcPanel, editPanel, emojiPanel, symbolPanel, candPanel}) {
            panel.setVisibility(View.GONE);
            stack.addView(panel, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        // 语言选择弹窗(0.0.29):键盘内浮层盖住键盘区,遮罩点外
        // 关闭,卡片靠右上贴语言框下方,六组语言对点选当前高亮
        langPopup = buildLangPopup();
        langPopup.setVisibility(View.GONE);
        stack.addView(langPopup, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        // 录音气泡浮层:从空格键向上延伸,盖在键盘区上方不占布局,
        // 位置按空格键实际坐标定位(见 positionRecordBubble)
        recordBubble = new RecordBubbleView();
        recordBubble.setVisibility(View.GONE);
        recordBubble.setClickable(false);
        stack.addView(recordBubble, new FrameLayout.LayoutParams(
                dp(252), dp(78)));
        bodyBox.addView(stack, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0,
                1f - TopBarLogic.SEARCH_RESULTS_RATIO));
        buildKeys();
        applyBodyHeight();
        refreshHandle();
        rootView = root;
        applyFloatingWindow();
        updateCandidates();
        return root;
    }

    /**
     * 悬浮键盘窗口:开=收窄居中、离底悬空、圆角透明窗边,
     * 应用在两侧下方露出来;关=恢复整宽贴底方角。位置存
     * Prefs(把手拖动改),每次应用都按当前屏钳制不出屏。
     */
    private void applyFloatingWindow() {
        boolean floating = Prefs.floatingKeyboard(this);
        if (rootView != null) {
            if (floating) {
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(BG);
                bg.setCornerRadius(dp(18));
                rootView.setBackground(bg);
                rootView.setClipToOutline(true);
                rootView.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(),
                                view.getHeight(), dp(18));
                    }
                });
                rootView.setElevation(dp(12));
            } else {
                rootView.setBackgroundColor(BG);
                rootView.setClipToOutline(false);
                rootView.setOutlineProvider(null);
                rootView.setElevation(0);
            }
        }
        if (getWindow() == null) return;
        Window window = getWindow().getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(
                new ColorDrawable(Color.TRANSPARENT));
        WindowManager.LayoutParams lp = window.getAttributes();
        android.util.DisplayMetrics dm =
                getResources().getDisplayMetrics();
        float screenWDp = dm.widthPixels / dm.density;
        float screenHDp = dm.heightPixels / dm.density;
        if (floating) {
            if (Float.isNaN(floatXDp)) floatXDp = Prefs.floatXDp(this);
            if (Float.isNaN(floatBottomDp)) {
                floatBottomDp = Prefs.floatBottomDp(this);
            }
            float xDp = TopBarLogic.clampFloatXDp(
                    floatXDp, screenWDp, screenHDp);
            float totalDp = TopBarLogic.totalHeightDp(
                    bodyDp < 0 ? defaultBodyDp() : bodyDp);
            float bottomDp = TopBarLogic.clampFloatBottomDp(
                    floatBottomDp, screenHDp, totalDp);
            floatXDp = xDp;
            floatBottomDp = bottomDp;
            lp.width = dp(TopBarLogic.floatingWidthDp(
                    screenWDp, screenHDp));
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.x = dp(xDp);
            lp.y = dp(bottomDp);
        } else {
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM;
            lp.x = 0;
            lp.y = 0;
        }
        window.setAttributes(lp);
    }

    private float screenHeightDp() {
        android.util.DisplayMetrics dm =
                getResources().getDisplayMetrics();
        return dm.heightPixels / dm.density;
    }

    private float defaultBodyDp() {
        android.util.DisplayMetrics dm =
                getResources().getDisplayMetrics();
        return TopBarLogic.defaultBodyDp(setHeightIdx,
                dm.widthPixels / dm.density,
                dm.heightPixels / dm.density);
    }

    /**
     * body 固定高:默认各页面总高一致,翻译/搜索栏在 body 内挤压
     * 键盘区;拖 ∧○∨ 时 bodyDp 连续变化,内容实时重排。
     */
    private void applyBodyHeight() {
        if (bodyBox == null) return;
        if (bodyDp < 0) bodyDp = defaultBodyDp();
        bodyBox.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(bodyDp)));
        refreshHandle();
    }

    /**
     * ∧○∨ 状态色:接近关闭区红底白线预警(0.0.23 手势意图),
     * 非默认高度蓝底白线,默认高灰蓝线条无底。
     */
    private void refreshHandle() {
        if (handleBtn == null || handleIcon == null) return;
        boolean custom = Math.abs(bodyDp - defaultBodyDp()) > 2f;
        if (handleCloseArmed) {
            handleBtn.setBackground(pressBg(0xFFC93B3B, 0xFFA82E2E, 10));
            handleIcon.setColor(Color.WHITE);
        } else {
            handleBtn.setBackground(custom
                    ? pressBg(BLUE, BLUE_DEEP, 10)
                    : pressBg(0x00000000, TINT, 10));
            handleIcon.setColor(custom ? Color.WHITE : Theme.ICON);
        }
    }

    /** 拖动接近/离开关闭区:变色 + 状态提示,离开恢复组词/状态。 */
    private void setHandleCloseArmed(boolean armed) {
        if (handleCloseArmed == armed) return;
        handleCloseArmed = armed;
        refreshHandle();
        if (armed) {
            setStatus("松手关闭");
        } else {
            updateCandidates(); // 恢复组词拼音/空闲状态文字
        }
    }

    /** 右侧框上/下语言槽:点按弹窗给该行选语言。 */
    private TextView langSlotButton(int row) {
        TextView t = new TextView(this);
        t.setTextSize(13);
        t.setTextColor(MUTED);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setBackground(pressBg(0x00000000, FUNC_PRESSED, 10));
        t.setOnClickListener(v -> toggleLangPopup(row));
        return t;
    }

    private boolean anyPanelVisible() {
        for (View p : new View[]{clipboardPanel, funcPanel, editPanel,
                emojiPanel, symbolPanel, candPanel}) {
            if (p != null && p.getVisibility() == View.VISIBLE) return true;
        }
        return false;
    }

    // ---------- 状态栈:∧○∨ 点击返回上一次状态(0.0.20) ----------

    private int currentPanelId() {
        if (funcPanel != null && funcPanel.getVisibility() == View.VISIBLE)
            return TopBarLogic.PANEL_FUNC;
        if (editPanel != null && editPanel.getVisibility() == View.VISIBLE)
            return TopBarLogic.PANEL_EDIT;
        if (emojiPanel != null && emojiPanel.getVisibility() == View.VISIBLE)
            return TopBarLogic.PANEL_EMOJI;
        if (clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE)
            return TopBarLogic.PANEL_CLIPBOARD;
        if (symbolPanel != null && symbolPanel.getVisibility() == View.VISIBLE)
            return TopBarLogic.PANEL_SYMBOLS;
        if (candPanel != null && candPanel.getVisibility() == View.VISIBLE)
            return TopBarLogic.PANEL_CANDIDATES;
        return TopBarLogic.PANEL_NONE;
    }

    private View panelById(int id) {
        switch (id) {
            case TopBarLogic.PANEL_FUNC: return funcPanel;
            case TopBarLogic.PANEL_EDIT: return editPanel;
            case TopBarLogic.PANEL_EMOJI: return emojiPanel;
            case TopBarLogic.PANEL_CLIPBOARD: return clipboardPanel;
            case TopBarLogic.PANEL_SYMBOLS: return symbolPanel;
            case TopBarLogic.PANEL_CANDIDATES: return candPanel;
            default: return null;
        }
    }

    private TopBarLogic.Snapshot snapshot() {
        return new TopBarLogic.Snapshot(currentPanelId(),
                bodyDp < 0 ? defaultBodyDp() : bodyDp,
                translateMode.isActive(), translateMode.source(),
                translateMode.pairIndex(), translateMode.dirLocked(),
                translateMode.langIndex(0), translateMode.langIndex(1),
                translateMode.inputRow(),
                emojiSearchMode,
                emojiQuery.toString(),
                funcPanel != null
                        && funcPanel.getVisibility() == View.VISIBLE
                        && funcClipboardContext);
    }

    /** 显式导航前压入当前状态,返回键可逐步回退。 */
    private void pushNav() {
        if (!applyingState) navStack.push(snapshot());
    }

    /** 回退一步:恢复板块+高度+翻译/表情搜索子状态;栈空收起。 */
    private void handleTapBack() {
        TopBarLogic.Snapshot s = navStack.pop();
        if (s == null) {
            requestHideSelf(0);
            return;
        }
        applyingState = true;
        try {
            // 快照可能是旋转前存的竖屏高,横屏恢复也封顶
            bodyDp = Math.min(s.bodyDp, TopBarLogic.maxBodyDp(
                    defaultBodyDp(), screenHeightDp()));
            applyBodyHeight();
            // 翻译子状态
            if (s.translate && !translateMode.isActive()) {
                translateMode.enter(s.translateSource);
                translateMode.restoreSlots(s.translateTopLang,
                        s.translateBottomLang, s.translateInputRow,
                        s.translateDirLocked);
                refreshTranslateUi();
                if (translateMode.hasSource()) doTranslateNow();
            } else if (!s.translate && translateMode.isActive()) {
                exitTranslateMode();
            }
            // 表情搜索子状态(进入会关面板,故在恢复板块之前)
            if (s.emojiSearch && !emojiSearchMode) {
                emojiSearchMode = true;
                emojiQuery.setLength(0);
                emojiQuery.append(s.emojiQuery);
                composition.setLength(0);
                closePanels();
                emojiSearchResults.setVisibility(View.VISIBLE);
                refreshEmojiChrome();
                refreshEmojiSearch();
            } else if (!s.emojiSearch && emojiSearchMode) {
                exitEmojiSearch(false);
            }
            if (!s.emojiSearch) {
                funcClipboardContext = s.funcClipboard;
                View panel = panelById(s.panel);
                if (panel == clipboardPanel) refreshClipboardList();
                showPanel(panel);
            }
        } finally {
            applyingState = false;
        }
        updateCandidates();
    }

    /** 退出类按钮:有历史先回退一步,没有才直接退出当前子状态。 */
    private void backOrDirect(Runnable direct) {
        if (navStack.size() > 0) handleTapBack();
        else direct.run();
    }

    /**
     * 右上角 ∧○∨:点击回到默认高度(板块不动,回退走返回键);
     * 上下拖高度实时跟手,松手停在拖到的高度(下限默认 0.8、
     * 上限总高屏幕 70%),拖多远都只停最低高度绝不关闭;
     * 关闭唯一手势=很短暂的一下快甩、没有停留(0.0.24 时长+停留
     * 判定);调整可能也短暂,但有停留动作。接近关闭判定把手
     * 变红提示「松手关闭」,超时/停留后预警熄灭。
     */
    /** 整段手势采样转数组:{timesMs, yDp}(时长/停留/末段速度判定用)。 */
    private Object[] handleSamples(java.util.List<Long> times,
                                   java.util.List<Float> ys) {
        long[] t = new long[times.size()];
        float[] y = new float[ys.size()];
        for (int i = 0; i < t.length; i++) t[i] = times.get(i);
        for (int i = 0; i < y.length; i++) y[i] = ys.get(i);
        return new Object[]{t, y};
    }

    private View buildHandleButton() {
        FrameLayout f = new FrameLayout(this);
        f.setContentDescription("点击回到默认高度,上下拖动调整高度;悬浮时拖动移动键盘,点击回默认位置");
        handleIcon = new IconView(IconView.HANDLE, Theme.ICON);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(24), dp(24));
        ip.gravity = Gravity.CENTER;
        f.addView(handleIcon, ip);
        final float[] downX = new float[1];
        final float[] downY = new float[1];
        final float[] startFloat = new float[2]; // 悬浮拖动起始 x/离底
        final long[] downTime = new long[1];
        final float[] startBody = new float[1];
        final float[] maxAbsDy = new float[1];
        final TopBarLogic.Snapshot[] startSnap = new TopBarLogic.Snapshot[1];
        // 整段手势采样(手势意图:时长+停留,快甩关闭 vs 调整高度)
        final java.util.List<Long> sampleTimes = new ArrayList<>();
        final java.util.List<Float> sampleY = new ArrayList<>();
        f.setOnTouchListener((v, e) -> {
            float density = getResources().getDisplayMetrics().density;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX[0] = e.getRawX();
                    downY[0] = e.getRawY();
                    startFloat[0] = Float.isNaN(floatXDp)
                            ? Prefs.floatXDp(ImeService.this) : floatXDp;
                    startFloat[1] = Float.isNaN(floatBottomDp)
                            ? Prefs.floatBottomDp(ImeService.this)
                            : floatBottomDp;
                    downTime[0] = e.getEventTime();
                    startBody[0] = bodyDp < 0 ? defaultBodyDp() : bodyDp;
                    maxAbsDy[0] = 0;
                    startSnap[0] = snapshot();
                    sampleTimes.clear();
                    sampleY.clear();
                    sampleTimes.add(e.getEventTime());
                    sampleY.add(0f);
                    handleCloseArmed = false;
                    v.setPressed(true);
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dyDp = (e.getRawY() - downY[0]) / density;
                    maxAbsDy[0] = Math.max(maxAbsDy[0], Math.abs(dyDp));
                    sampleTimes.add(e.getEventTime());
                    sampleY.add(dyDp);
                    float dxDp = (e.getRawX() - downX[0]) / density;
                    if (Prefs.floatingKeyboard(ImeService.this)) {
                        // 悬浮时把手拖位置(不调高):横移改 x、
                        // 上拖离底变大;钳制在 applyFloatingWindow
                        if (!TopBarLogic.isHandleTap(
                                Math.max(maxAbsDy[0], Math.abs(dxDp)))) {
                            floatXDp = startFloat[0] + dxDp;
                            floatBottomDp = startFloat[1] - dyDp;
                            applyFloatingWindow();
                            Object[] arr = handleSamples(
                                    sampleTimes, sampleY);
                            long[] times = (long[]) arr[0];
                            float[] ys = (float[]) arr[1];
                            float vel = TopBarLogic
                                    .recentVelocityDpPerSec(times, ys,
                                            e.getEventTime(), 80);
                            setHandleCloseArmed(TopBarLogic
                                    .nearHandleCloseZone(dyDp,
                                            e.getEventTime() - downTime[0],
                                            TopBarLogic.handleDwellMs(
                                                    times, ys), vel));
                        }
                    } else if (!TopBarLogic.isHandleTap(maxAbsDy[0])) {
                        float screenDp = screenHeightDp();
                        bodyDp = TopBarLogic.dragBodyDp(startBody[0], dyDp,
                                TopBarLogic.minBodyDp(defaultBodyDp()),
                                TopBarLogic.maxBodyDp(
                                        defaultBodyDp(), screenDp));
                        applyBodyHeight(); // 跟手实时重排
                        Object[] arr = handleSamples(sampleTimes, sampleY);
                        long[] times = (long[]) arr[0];
                        float[] ys = (float[]) arr[1];
                        float vel = TopBarLogic.recentVelocityDpPerSec(
                                times, ys, e.getEventTime(), 80);
                        setHandleCloseArmed(TopBarLogic.nearHandleCloseZone(
                                dyDp, e.getEventTime() - downTime[0],
                                TopBarLogic.handleDwellMs(times, ys), vel));
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP: {
                    v.setPressed(false);
                    float dyDp = (e.getRawY() - downY[0]) / density;
                    maxAbsDy[0] = Math.max(maxAbsDy[0], Math.abs(dyDp));
                    sampleTimes.add(e.getEventTime());
                    sampleY.add(dyDp);
                    Object[] arr = handleSamples(sampleTimes, sampleY);
                    long[] times = (long[]) arr[0];
                    float[] ys = (float[]) arr[1];
                    float endVel = TopBarLogic.recentVelocityDpPerSec(
                            times, ys, e.getEventTime(), 80);
                    int intent = TopBarLogic.decideHandleRelease(
                            maxAbsDy[0], dyDp,
                            e.getEventTime() - downTime[0],
                            TopBarLogic.handleDwellMs(times, ys), endVel);
                    // 悬浮横拖松手不是点击,不能回默认位置
                    float dxDp = (e.getRawX() - downX[0]) / density;
                    if (intent == TopBarLogic.HANDLE_INTENT_TAP
                            && Prefs.floatingKeyboard(ImeService.this)
                            && !TopBarLogic.isHandleTap(Math.abs(dxDp))) {
                        intent = TopBarLogic.HANDLE_INTENT_RESIZE;
                    }
                    handleCloseArmed = false;
                    vibrate();
                    if (intent == TopBarLogic.HANDLE_INTENT_TAP) {
                        // 点击调整键:回到默认高度(板块不动);
                        // 悬浮时回默认位置;回退上一步走返回键
                        if (Prefs.floatingKeyboard(ImeService.this)) {
                            floatXDp = 0;
                            floatBottomDp =
                                    TopBarLogic.FLOAT_DEFAULT_BOTTOM_DP;
                            Prefs.setFloatPosDp(ImeService.this, 0,
                                    (int) floatBottomDp);
                            applyFloatingWindow();
                        } else {
                            bodyDp = defaultBodyDp();
                            applyBodyHeight();
                        }
                        updateCandidates();
                    } else if (intent
                            == TopBarLogic.HANDLE_INTENT_CLOSE_FLING) {
                        bodyDp = defaultBodyDp();
                        applyBodyHeight();
                        requestHideSelf(0);
                    } else if (Prefs.floatingKeyboard(ImeService.this)) {
                        // 悬浮拖动结束:位置记住,下次打开还在原地
                        Prefs.setFloatPosDp(ImeService.this,
                                Math.round(floatXDp),
                                Math.round(floatBottomDp));
                        updateCandidates();
                    } else {
                        // 调整高度:停在拖到的高度,拖前状态压栈
                        refreshHandle();
                        updateCandidates(); // 清「松手关闭」提示
                        if (Math.abs(bodyDp - startBody[0]) > 2f
                                && !applyingState) {
                            navStack.push(startSnap[0]);
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    handleCloseArmed = false;
                    bodyDp = startBody[0];
                    floatXDp = startFloat[0];
                    floatBottomDp = startFloat[1];
                    applyBodyHeight();
                    applyFloatingWindow();
                    updateCandidates();
                    return true;
                default:
                    return true;
            }
        });
        return f;
    }

    private void buildKeys() {
        if (keysBox == null) return;
        keysBox.removeAllViews();
        // 字母键永远不动;最上面一排上滑固定 1-0,翻页只换下面
        // 两排加空格左右两键浮现在键面左上角的上滑符号层。
        // 四行等权填满键盘区:默认高下每行正好键高,抬高时等比拉开。
        String[][] ups = Punct.pageRows(symbolPage, chinese);
        for (View row : new View[]{letterRow(ROWS[0], ups[0], 0),
                letterRow(ROWS[1], ups[1], 0.5f),
                thirdRow(ups[2]), bottomRow()}) {
            keysBox.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        syncSpaceBubbleColor(); // 重建空格键也跟上当前气泡色
    }

    /** 顶部横分隔线:与竖线/左四键十字同一套颜色粗细。 */
    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(TopBarLogic.TOP_DIVIDER_COLOR);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(TopBarLogic.TOP_DIVIDER_THICKNESS_DP))));
        return v;
    }

    /** 竖细分割线:分隔左 2×2/右工具栏与中间大候选栏,贯通
     *  顶栏两行、上下内缩 8,与左四键竖线同长同色同粗细,
     *  横线在两行之间贯通相交,整体连成一套格子。占宽仍 1dp
     *  (布局不变),线本身 0.5dp 居中画在占宽内。 */
    private View vDivider() {
        View v = new View(this);
        int slot = Math.max(1, dp(TopBarLogic.SECTION_DIVIDER_W_DP));
        int line = Math.max(1, dp(TopBarLogic.TOP_DIVIDER_THICKNESS_DP));
        int inset = Math.max(0, (slot - line) / 2);
        v.setBackground(new android.graphics.drawable.InsetDrawable(
                new android.graphics.drawable.ColorDrawable(
                        TopBarLogic.TOP_DIVIDER_COLOR),
                inset, 0, slot - line - inset, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                slot, dp(TopBarLogic.TOP_DIVIDER_V_LEN_DP));
        lp.gravity = Gravity.CENTER_VERTICAL;
        v.setLayoutParams(lp);
        return v;
    }

    private TextView toolButton(String text, View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(BLUE_DEEP);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setBackground(pressBg(Color.WHITE, KEY_PRESSED, 999));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(36)));
        t.setOnClickListener(click);
        return t;
    }

    /** 顶栏线条图标按钮:统一描边风格,不用 emoji 当图标。 */
    private View iconButton(int type, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(this);
        // 按下反馈小圆角,不用胶囊(窄格圆弧溢出)
        f.setBackground(pressBg(0x00000000, TINT, 10));
        f.setLayoutParams(new LinearLayout.LayoutParams(
                dp(TopBarLogic.ICON_W_DP), dp(TopBarLogic.ICON_H_DP)));
        IconView icon = new IconView(type, Theme.ICON);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(17), dp(17));
        ip.gravity = Gravity.CENTER;
        f.addView(icon, ip);
        f.setOnClickListener(click);
        return f;
    }

    private LinearLayout letterRow(String letters, String[] ups, float sidePadWeight) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (sidePadWeight > 0) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, sidePadWeight));
        }
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            String up = i < ups.length ? ups[i] : "";
            KeyView k = new KeyView(String.valueOf(capsLock ? Character.toUpperCase(c) : c), up, false);
            k.setOnKey((id, gesture) -> onLetter(c, up, gesture));
            row.addView(k, keyParams(1f));
        }
        if (sidePadWeight > 0) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, sidePadWeight));
        }
        return row;
    }

    private LinearLayout thirdRow(String[] ups) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // Shift 1.5 键宽: Z 起始在 A(0.5 缩进)右下方, 标准 QWERTY 错位
        KeyView shift = new KeyView("⇧", "", true);
        shift.icon = KeyView.ICON_SHIFT;
        shift.active = capsLock;
        shift.setOnKey((id, gesture) -> {
            capsLock = !capsLock;
            buildKeys();
            setStatus(capsLock ? "大写锁定" : "");
        });
        row.addView(shift, keyParams(1.5f));
        String letters = ROWS[2];
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            String up = i < ups.length ? ups[i] : "";
            KeyView k = new KeyView(String.valueOf(capsLock ? Character.toUpperCase(c) : c), up, false);
            k.setOnKey((id, gesture) -> onLetter(c, up, gesture));
            row.addView(k, keyParams(1f));
        }
        KeyView back = new KeyView("⌫", "", true);
        back.icon = KeyView.ICON_BACKSPACE;
        back.repeat = true;
        back.clearSwipe = true; // 长按后上滑清光标前/下滑清光标后
        back.setOnKey((id, gesture) -> onBackspace());
        row.addView(back, keyParams(1.5f));
        return row;
    }

    private LinearLayout bottomRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // 底行严格按豆包截图:符号 / 123 / , / 空格 / . / 中英 / 换行。
        // 表情不丢:长按「符号」进表情面板(点按仍进符号页)。
        KeyView symbolKey = new KeyView("符号", "", true);
        symbolKey.labelTextSize = 15f;
        symbolKey.longPressEmoji = true;
        symbolKey.active = (symbolPanel != null
                && symbolPanel.getVisibility() == View.VISIBLE)
                || (emojiPanel != null
                && emojiPanel.getVisibility() == View.VISIBLE);
        symbolKey.setOnKey((id, gesture) -> {
            vibrate();
            pushNav();
            togglePanel(gesture == 3 ? emojiPanel : symbolPanel);
        });
        symbolKey.setContentDescription("符号,长按表情");
        row.addView(symbolKey, keyParams(1.22f));
        KeyView numberKey = new KeyView("123", "", true);
        numberKey.labelTextSize = 16f;
        numberKey.setOnKey((id, gesture) -> {
            vibrate();
            pushNav();
            symbolCat = 0;
            togglePanel(symbolPanel);
            scrollSymbolToCat(0);
        });
        row.addView(numberKey, keyParams(1.22f));

        // 空格左右两键的上滑是常用层槽位(《》,
        // 中英跟随;空槽上滑无动作
        String[] bottomUps = Punct.bottomUps(symbolPage, chinese);
        KeyView comma = new KeyView(Punct.comma(chinese), "", true);
        comma.setOnKey((id, gesture) -> {
            if (gesture == 1 && bottomUps[0].isEmpty()) return;
            commitSymbol(gesture == 1 ? bottomUps[0] : Punct.comma(chinese));
        });
        row.addView(comma, keyParams(0.98f));

        spaceKey = new KeyView("", "", false); // 豆包截图空格中央波形,长按说话不变
        spaceKey.space = true;
        spaceKey.longPressVoice = true;
        spaceKey.setOnKey((id, gesture) -> onSpaceKey(gesture));
        row.addView(spaceKey, keyParams(2.82f));

        KeyView period = new KeyView(Punct.period(chinese), "", true);
        period.setOnKey((id, gesture) -> {
            if (gesture == 1 && bottomUps[1].isEmpty()) return;
            commitSymbol(gesture == 1 ? bottomUps[1] : Punct.period(chinese));
        });
        row.addView(period, keyParams(0.98f));

        langKey = new KeyView("中", "英", true);
        langKey.langChinese = chinese;
        langKey.setOnKey((id, gesture) -> toggleLanguage());
        row.addView(langKey, keyParams(1.22f));

        KeyView enter = new KeyView("换行", "", true);
        enter.labelTextSize = 15f; // 豆包截图灰底黑字,不用蓝底
        enter.setOnKey((id, gesture) -> onEnter());
        row.addView(enter, keyParams(1.36f));
        return row;
    }

    private LinearLayout.LayoutParams keyParams(float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
        p.setMargins(dp(2), dp(2.5f), dp(2), dp(2.5f));
        return p;
    }

    private View buildClipboardPanel() {
        // 页签/同步/关闭已搬进顶栏两行(见 onCreateInputView),
        // 面板区只剩卡片,整高都给条目多露几张。
        // 条目 Gboard 式双列白卡,已固定置顶,点按粘贴、长按固定/删除;
        // 卡片动态高度:双列各自往下排(瀑布流),短条目矮卡、长条目高卡,不强制等高。
        FrameLayout panel = new FrameLayout(this);
        panel.setBackgroundColor(BG);
        panel.setClickable(true); // 空白消费触摸,不穿透键盘
        ScrollView scroll = new ScrollView(this);
        clipboardList = new LinearLayout(this);
        clipboardList.setOrientation(LinearLayout.VERTICAL);
        clipboardList.setPadding(dp(8), dp(2), dp(8), dp(12));
        scroll.addView(clipboardList);
        panel.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        clipActionOverlay = new FrameLayout(this);
        clipActionOverlay.setBackgroundColor(0x402E4A6B);
        clipActionOverlay.setVisibility(View.GONE);
        clipActionOverlay.setOnClickListener(v -> clipActionOverlay.setVisibility(View.GONE));
        panel.addView(clipActionOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return panel;
    }

    /** 顶栏覆盖行(同剪贴板两行):空白消费触摸,不穿透候选行。 */
    private LinearLayout topOverlayRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), 0, dp(4), 0);
        row.setBackgroundColor(TOPBAR);
        row.setClickable(true);
        row.setVisibility(View.GONE);
        return row;
    }

    /** 类目页签:第一行同剪贴板本地/云端(32 高),第二行同排序(30 高)。 */
    private TextView categoryTab(String label, boolean firstRow,
                                 Runnable onClick) {
        TextView tab = new TextView(this);
        tab.setText(label);
        tab.setTextSize(firstRow ? 13.5f : 13);
        tab.setGravity(Gravity.CENTER);
        tab.setSingleLine(true);
        tab.setIncludeFontPadding(false);
        tab.setPadding(dp(firstRow ? 11 : 13), 0, dp(firstRow ? 11 : 13), 0);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(firstRow ? 32 : 30));
        tp.setMargins(dp(1), 0, dp(1), 0);
        tab.setLayoutParams(tp);
        tab.setOnClickListener(v -> {
            vibrate();
            onClick.run();
        });
        return tab;
    }

    private void styleCategoryTabs(List<TextView> tabs, int selected) {
        for (int i = 0; i < tabs.size(); i++) {
            styleSelectedText(tabs.get(i), i == selected,
                    BLUE_DEEP, MUTED);
        }
    }

    /** 排序页签(上排):常用/时间/自定义/默认,同剪贴板页签样式。 */
    private TextView sortTab(int mode, boolean emoji) {
        TextView tab = categoryTab(SortOrder.LABELS[mode], true, () -> {
            if (emoji) {
                emojiSort = mode;
                Prefs.setEmojiSortMode(this, mode);
                refreshEmojiBar();
                refreshEmojiGrid(); // 段内排序,段高不变,滚动位置不跳
            } else {
                symbolSort = mode;
                Prefs.setSymbolSortMode(this, mode);
                refreshSymbolTabs();
                refreshSymbolPanel(true);
            }
        });
        tab.setPadding(dp(7), 0, dp(7), 0); // 紧凑些,表情行搜索+四排序一屏放下
        tab.setContentDescription("排序 " + SortOrder.LABELS[mode]);
        (emoji ? emojiSortViews : symbolSortViews).add(tab);
        return tab;
    }


    /**
     * 分类选择框(表情/符号下排):中间固定一个框,分类格横滑穿过。
     * 横滑时哪个分类滑入框中心就选中并定位内容到该段,松手/惯性
     * 停下后吸附居中;不滑分类、正常下滑内容时,当前分类自动
     * 滑入框中。点分类也定位。两端留白让首尾也能进框正中。
     * 防打架:用户滑分类期间内容滚动回调不许反过来挪框;
     * 程序挪框(内容跟随/吸附/点选)期间不按位置重选分类。
     */
    private final class CategoryPickerView {
        private final HorizontalScrollView scroll;
        private final LinearLayout tabsBox;
        private final List<TextView> tabs;
        private final java.util.function.IntConsumer onSelect;
        private int selected;
        private boolean touching;      // 手指正滑分类行
        private boolean programmatic;  // 程序在挪框,位置变化不重选
        private int programmaticTargetX; // 程序挪框目标,到达才解除保护
        private long driveUntilMs;     // 分类驱动内容定位的保护期
        private final Runnable snap = this::snapToSelected;
        private final Runnable clearProgrammatic =
                () -> programmatic = false;

        CategoryPickerView(String[] labels, String[] descriptions,
                           List<TextView> tabSink,
                           java.util.function.IntConsumer onSelect) {
            this.tabs = tabSink;
            this.onSelect = onSelect;
            scroll = new HorizontalScrollView(ImeService.this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.setHorizontalFadingEdgeEnabled(true);
            scroll.setFadingEdgeLength(dp(28));
            tabsBox = new LinearLayout(ImeService.this);
            tabsBox.setOrientation(LinearLayout.HORIZONTAL);
            tabsBox.setGravity(Gravity.CENTER_VERTICAL);
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                TextView tab = new TextView(ImeService.this);
                tab.setText(labels[i]);
                tab.setTextSize(13);
                tab.setGravity(Gravity.CENTER);
                tab.setSingleLine(true);
                tab.setIncludeFontPadding(false);
                if (descriptions != null && i < descriptions.length) {
                    tab.setContentDescription(descriptions[i]);
                }
                tab.setLayoutParams(new LinearLayout.LayoutParams(
                        dp(CategoryPicker.ITEM_W_DP), dp(36)));
                tab.setOnClickListener(v -> {
                    vibrate();
                    selectFromPicker(idx, true);
                });
                tabs.add(tab);
                tabsBox.addView(tab);
            }
            scroll.addView(tabsBox);
            // 视口宽定下来才知道两端留白;变宽(旋转/抬高)重算并回正
            scroll.addOnLayoutChangeListener(
                    (v, l, t, r, b, ol, ot, orr, ob) -> {
                        int w = r - l;
                        if (w <= 0 || w == orr - ol) return;
                        int pad = CategoryPicker.sidePad(
                                w, dp(CategoryPicker.ITEM_W_DP));
                        tabsBox.setPadding(pad, 0, pad, 0);
                        center(selected, false);
                    });
            scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
                if (programmatic) {
                    if (Math.abs(x - programmaticTargetX) <= 2) {
                        programmatic = false;
                        main.removeCallbacks(clearProgrammatic);
                    }
                    return;
                }
                if (scroll.getWidth() <= 0) return;
                int near = CategoryPicker.nearest(x, tabs.size(),
                        scroll.getWidth(),
                        dp(CategoryPicker.ITEM_W_DP));
                if (near != selected) selectFromPicker(near, false);
                if (!touching) scheduleSnap(); // 惯性滑动停下后吸附
            });
            scroll.setOnTouchListener((v, e) -> {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        touching = true;
                        programmatic = false; // 用户接管,程序挪框作废
                        main.removeCallbacks(snap);
                        main.removeCallbacks(clearProgrammatic);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        touching = false;
                        scheduleSnap();
                        break;
                    default:
                        break;
                }
                return false; // 不吞事件,横滑/点选照常
            });
            styleSelected();
        }

        /** 组装:横滑分类行 + 中间固定选择框(不挡触摸)。 */
        FrameLayout build() {
            FrameLayout frame = new FrameLayout(ImeService.this);
            frame.addView(scroll, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            View box = new View(ImeService.this);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(dp(16));
            bg.setColor(0x00000000); // 框只描边无底色(S2),选中靠蓝字+下划线
            bg.setStroke(Math.max(1, dp(1.5f)), BLUE);
            box.setBackground(bg);
            box.setClickable(false);
            box.setFocusable(false);
            box.setContentDescription("分类选择框");
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    dp(CategoryPicker.BOX_W_DP),
                    dp(CategoryPicker.BOX_H_DP));
            bp.gravity = Gravity.CENTER;
            frame.addView(box, bp);
            return frame;
        }

        /** 用户滑/点分类:选中、定位内容;点选再把该分类滑进框。 */
        private void selectFromPicker(int idx, boolean centerIt) {
            selected = idx;
            styleSelected();
            driveUntilMs = System.currentTimeMillis() + 500;
            if (centerIt) center(idx, true);
            onSelect.accept(idx);
        }

        /** 内容下滑到哪段,哪个分类自动滑入框中(用户滑分类时不抢)。 */
        void syncFromContent(int cat, boolean animate) {
            syncFromContent(cat, animate, false);
        }

        void syncFromContent(int cat, boolean animate, boolean force) {
            if (!force && isUserDriving()) return;
            selected = cat;
            styleSelected();
            center(cat, animate);
        }

        /** 只刷选中样式,不挪位置(排序切换/重建时用)。 */
        void styleSelected() {
            for (int i = 0; i < tabs.size(); i++) {
                styleSelectedText(tabs.get(i), i == selected,
                        BLUE_DEEP, MUTED);
            }
        }

        void setSelected(int cat) {
            selected = cat;
            styleSelected();
        }

        boolean isUserDriving() {
            return touching
                    || System.currentTimeMillis() < driveUntilMs;
        }

        private void scheduleSnap() {
            main.removeCallbacks(snap);
            main.postDelayed(snap, 140);
        }

        /** 松手吸附:最近的分类滑到框正中。 */
        private void snapToSelected() {
            if (touching || scroll.getWidth() <= 0) return;
            driveUntilMs = System.currentTimeMillis() + 500;
            center(selected, true);
        }

        private void center(int idx, boolean animate) {
            // 宽还没定(刚露面)先记下选中,布局回调会回正
            if (scroll.getWidth() <= 0) return;
            int x = CategoryPicker.scrollXFor(idx, tabs.size(),
                    scroll.getWidth(), dp(CategoryPicker.ITEM_W_DP));
            if (Math.abs(x - scroll.getScrollX()) <= 1) return;
            programmatic = true;
            programmaticTargetX = x;
            main.removeCallbacks(clearProgrammatic);
            if (animate) {
                scroll.smoothScrollTo(x, 0);
                // 到达目标在滚动回调里解除,这里只是兜底超时
                main.postDelayed(clearProgrammatic, 900);
            } else {
                scroll.scrollTo(x, 0);
                main.postDelayed(clearProgrammatic, 60);
            }
        }
    }

    /** 表情第一行:搜索框(同剪贴板)+排序页签横滑。 */
    private LinearLayout buildEmojiTopTabs() {
        LinearLayout row = topOverlayRow();
        LinearLayout field = new LinearLayout(this);
        field.setOrientation(LinearLayout.HORIZONTAL);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(roundedBg(Color.WHITE, LINE, 999));
        field.setPadding(dp(10), 0, dp(6), 0);
        field.setContentDescription("搜索表情");
        field.addView(new IconView(IconView.SEARCH, MUTED),
                new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView hint = new TextView(this);
        hint.setText("搜索");
        hint.setTextColor(MUTED);
        hint.setTextSize(13);
        hint.setSingleLine(true);
        hint.setIncludeFontPadding(false);
        hint.setGravity(Gravity.CENTER_VERTICAL);
        hint.setPadding(dp(6), 0, 0, 0);
        field.addView(hint, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        field.setOnClickListener(v -> enterEmojiSearch());
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                dp(84), dp(32)); // 搜索框收窄,给四排序页签让位一屏放下
        fp.setMargins(0, 0, dp(8), 0);
        row.addView(field, fp);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < SortOrder.LABELS.length; i++) {
            tabs.addView(sortTab(i, true));
        }
        scroll.addView(tabs);
        row.addView(scroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    /** 表情第二行:分类选择框(横滑进框选中定位,下滑内容自动进框)。 */
    private LinearLayout buildEmojiTopActions() {
        LinearLayout row = topOverlayRow();
        String[] desc = new String[EmojiData.PANEL_CATEGORIES.length];
        for (int i = 0; i < desc.length; i++) {
            desc[i] = EmojiData.CATEGORIES[i + 1];
        }
        emojiCatPicker = new CategoryPickerView(
                EmojiData.PANEL_CATEGORIES, desc, emojiTabViews, idx -> {
                    // 分类不硬拆:连续滚动全量,进框即下滑定位到该段
                    emojiCat = idx;
                    refreshEmojiBar();
                    if (emojiGridView != null) {
                        emojiGridView.smoothToCat(idx);
                    }
                });
        row.addView(emojiCatPicker.build(),
                new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }


    /** 符号第一行:无搜索不放搜索框,只放排序页签。 */
    private LinearLayout buildSymbolTopTabs() {
        LinearLayout row = topOverlayRow();
        for (int i = 0; i < SortOrder.LABELS.length; i++) {
            row.addView(sortTab(i, false));
        }
        return row;
    }

    /** 符号第二行:分类选择框(同表情,常用是排序不在这里)。 */
    private LinearLayout buildSymbolTopActions() {
        LinearLayout row = topOverlayRow();
        symbolCatPicker = new CategoryPickerView(
                Punct.PANEL_CATEGORY_NAMES, null, symbolTabViews, idx -> {
                    // 分类不硬拆:连续滚动全量,进框即下滑定位到该段
                    symbolCat = idx;
                    refreshSymbolTabs();
                    scrollSymbolToCat(idx);
                });
        row.addView(symbolCatPicker.build(),
                new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    /** 页签:选中蓝字+下划线无底色(S2),点击切换。 */
    private TextView clipTab(String label, boolean cloud) {
        TextView tab = new TextView(this);
        tab.setText(label);
        tab.setTextSize(13.5f);
        tab.setGravity(Gravity.CENTER);
        tab.setSingleLine(true);
        tab.setIncludeFontPadding(false);
        tab.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        tp.setMargins(dp(1), 0, dp(1), 0);
        tab.setLayoutParams(tp);
        tab.setOnClickListener(v -> {
            vibrate();
            clipCloudTab = cloud;
            refreshClipboardList();
        });
        return tab;
    }

    private void refreshClipTabs(int localCount, int cloudCount) {
        if (clipTabLocal == null) return;
        clipTabLocal.setText("本地 " + localCount);
        clipTabCloud.setText("云端 " + cloudCount);
        for (TextView tab : new TextView[]{clipTabLocal, clipTabCloud}) {
            boolean sel = (tab == clipTabCloud) == clipCloudTab;
            styleSelectedText(tab, sel, BLUE_DEEP, MUTED);
        }
    }

    /** 云端条目=手动上传过的;本地条目不同步。 */
    private boolean isCloudEntry(ClipboardData.Entry e) {
        return e.cloud;
    }

    /** 面板统一条目:文字或图片,排序/固定/常用同一套。 */
    private static final class ClipItem {
        final ClipboardData.Entry text;
        final ClipboardData.ImageEntry image;

        ClipItem(ClipboardData.Entry t) { text = t; image = null; }
        ClipItem(ClipboardData.ImageEntry i) { text = null; image = i; }

        long ts() { return text != null ? text.ts : image.ts; }
        boolean cloud() { return text != null ? text.cloud : image.cloud; }
        boolean pending() {
            return text != null ? (text.cloud && !text.synced)
                    : (image.cloud && !image.synced);
        }
        String device() { return text != null ? text.device : image.device; }
        String key() { return text != null ? text.text : image.pinKey(); }
    }

    private final java.util.Map<String, Bitmap> clipThumbCache =
            new java.util.HashMap<>();

    private void refreshClipboardList() {
        if (clipboardList == null) return;
        clipboardList.removeAllViews();
        List<ClipItem> local = new ArrayList<>();
        List<ClipItem> cloud = new ArrayList<>();
        for (ClipboardData.Entry e : Prefs.clipboard(this)) {
            (e.cloud ? cloud : local).add(new ClipItem(e));
        }
        for (ClipboardData.ImageEntry e : Prefs.clipImages(this)) {
            (e.cloud ? cloud : local).add(new ClipItem(e));
        }
        refreshClipTabs(local.size(), cloud.size());
        List<ClipItem> entries = clipCloudTab ? cloud : local;
        String q = clipQuery.toString().trim().toLowerCase(java.util.Locale.ROOT);
        if (!q.isEmpty()) {
            List<ClipItem> filtered = new ArrayList<>();
            for (ClipItem e : entries) {
                String hay = e.text != null ? e.text.text
                        : "图片 " + e.image.mime;
                if (hay.toLowerCase(java.util.Locale.ROOT).contains(q)
                        || e.device().toLowerCase(java.util.Locale.ROOT)
                                .contains(q)) {
                    filtered.add(e);
                }
            }
            entries = filtered;
        }
        java.util.Set<String> pinned = Prefs.pinnedClips(this);
        if (clipSortMode == 3) {
            List<ClipItem> only = new ArrayList<>();
            for (ClipItem e : entries) {
                if (pinned.contains(e.key())) only.add(e);
            }
            entries = only;
        }
        if (entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(!q.isEmpty() ? "没找到含「" + clipQuery + "」的条目。"
                    : clipSortMode == 3 ? "还没有固定的条目。长按卡片可以固定。"
                    : clipCloudTab
                    ? (Prefs.webdavConfigured(this)
                            ? "云端还没有条目。本地长按卡片选「上传云端」。"
                            : "还没填坚果云账号。本地长按卡片可先选「上传云端」,填了账号再同步。")
                    : "本机还没有复制记录。复制文字或图片,这里会出现。");
            empty.setTextColor(MUTED);
            empty.setTextSize(13);
            empty.setPadding(dp(12), dp(14), dp(12), dp(14));
            clipboardList.addView(empty);
            return;
        }
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(
                "MM-dd HH:mm", java.util.Locale.CHINA);
        java.util.Map<String, Integer> use = Prefs.clipUseCounts(this);
        long now = System.currentTimeMillis();
        List<ClipItem> sorted = new ArrayList<>(entries);
        sorted.sort((a, b) -> {
            if (clipSortMode == 1 || clipSortMode == 3) {
                return Long.compare(b.ts(), a.ts());
            }
            if (clipSortMode == 2) {
                int c = Integer.compare(use.getOrDefault(b.key(), 0),
                        use.getOrDefault(a.key(), 0));
                return c != 0 ? c : Long.compare(b.ts(), a.ts());
            }
            return Double.compare(clipPriority(b, pinned, use, now),
                    clipPriority(a, pinned, use, now));
        });
        if (clipSortMode == 0) {
            List<ClipItem> pinnedList = new ArrayList<>();
            List<ClipItem> recent = new ArrayList<>();
            for (ClipItem e : sorted) {
                (pinned.contains(e.key()) ? pinnedList : recent).add(e);
            }
            if (!pinnedList.isEmpty()) {
                clipboardList.addView(clipSectionTitle("已固定"));
                addClipGrid(pinnedList, pinned, fmt);
            }
            if (!recent.isEmpty()) {
                if (!pinnedList.isEmpty()) {
                    clipboardList.addView(clipSectionTitle("最近"));
                }
                addClipGrid(recent, pinned, fmt);
            }
        } else {
            addClipGrid(sorted, pinned, fmt);
        }
    }

    /** 优先度:固定大加成 + 粘贴次数 + 一周内新鲜度。 */
    private double clipPriority(ClipItem e,
                                java.util.Set<String> pinned,
                                java.util.Map<String, Integer> use, long now) {
        double score = use.getOrDefault(e.key(), 0) * 10.0;
        if (pinned.contains(e.key())) score += 1000.0;
        if (e.ts() > 0) {
            double days = (now - e.ts()) / 86400000.0;
            score += Math.max(0.0, 7.0 - days);
        }
        return score;
    }

    private void refreshClipSortBtns() {
        refreshClipSortBtns(false);
    }

    /**
     * 剪贴板排序选中态(S2):蓝字+底部短下划线,无底色。
     * 下划线不用文字下划线(太细看不见),走 SelLineDrawable
     * 2dp 圆头线;切换时新选中线从中心生长、旧选中线收缩,
     * 字色同步过渡,180ms。按钮顺序最新/优先/常用/固定,
     * 与模式 1/0/2/3 对应。
     */
    private void refreshClipSortBtns(boolean animate) {
        int[] modes = {1, 0, 2, 3};
        for (int i = 0; i < clipSortBtns.size() && i < modes.length; i++) {
            TextView chip = clipSortBtns.get(i);
            boolean sel = modes[i] == clipSortMode;
            int fromColor = chip.getCurrentTextColor();
            styleSelectedText(chip, sel, BLUE_DEEP, MUTED);
            // 去掉文字下划线,换底部短线(与本地/云端页签同粗细)
            chip.setPaintFlags(chip.getPaintFlags()
                    & ~Paint.UNDERLINE_TEXT_FLAG);
            SelLineDrawable line = new SelLineDrawable(true, 26, 3, 0);
            StateListDrawable bg = new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(TINT, 0, 10));
            bg.addState(new int[]{}, line);
            chip.setBackground(bg);
            float target = sel ? 1f : 0f;
            if (!animate) {
                clipSortLineFrac[i] = target;
                line.frac = target;
                continue;
            }
            final int idx = i;
            int toColor = sel ? BLUE_DEEP : MUTED;
            ValueAnimator anim = ValueAnimator.ofFloat(
                    clipSortLineFrac[idx], target);
            anim.setDuration(180);
            anim.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                clipSortLineFrac[idx] = f;
                line.frac = f;
                chip.invalidate();
                float t = a.getAnimatedFraction();
                chip.setTextColor(blendColor(fromColor, toColor, t));
            });
            anim.start();
        }
    }

    private static int blendColor(int from, int to, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * t);
        int g = (int) (Color.green(from)
                + (Color.green(to) - Color.green(from)) * t);
        int b = (int) (Color.blue(from)
                + (Color.blue(to) - Color.blue(from)) * t);
        return Color.rgb(r, g, b);
    }

    private void refreshClipSearchField() {
        if (clipSearchView == null) return;
        String shown = clipQuery.toString()
                + (clipSearchMode ? composition.toString() : "");
        clipSearchView.setText(shown.isEmpty() ? "搜索" : shown);
        clipSearchView.setTextColor(shown.isEmpty() ? MUTED : INK);
        if (clipSearchClear != null) {
            clipSearchClear.setVisibility(
                    clipSearchMode || clipQuery.length() > 0
                            ? View.VISIBLE : View.INVISIBLE);
        }
    }

    /** 搜索态:面板缩到上半露出键盘,打字进查询串过滤,不上屏。 */
    private void enterClipSearch() {
        vibrate();
        if (clipSearchMode) return;
        clipSearchMode = true;
        composition.setLength(0);
        // 搜索时整体抬高:卡片上半+键盘下半都不挤,退出恢复
        clipSavedBodyDp = bodyDp < 0 ? defaultBodyDp() : bodyDp;
        // 抬高也封顶总高 70%:横屏 +130 会把应用又盖没
        bodyDp = Math.min(
                Math.max(clipSavedBodyDp, defaultBodyDp() + 130f),
                TopBarLogic.maxBodyDp(defaultBodyDp(),
                        screenHeightDp()));
        applyBodyHeight();
        if (stackView != null) stackView.post(this::applyClipPanelHeight);
        applyClipPanelHeight();
        refreshClipSearchField();
        refreshClipboardChrome(true);
    }

    private void exitClipSearch() {
        if (!clipSearchMode) return;
        clipSearchMode = false;
        composition.setLength(0);
        if (clipSavedBodyDp > 0) {
            bodyDp = clipSavedBodyDp;
            clipSavedBodyDp = -1;
            applyBodyHeight();
        }
        applyClipPanelHeight();
        refreshClipSearchField();
        boolean clipOpen = clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE;
        refreshClipboardChrome(clipOpen);
        updateCandidates();
    }

    private void applyClipPanelHeight() {
        if (clipboardPanel == null || stackView == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)
                clipboardPanel.getLayoutParams();
        int panelH = 0;
        if (clipSearchMode && stackView.getHeight() > 0) {
            panelH = (int) (stackView.getHeight() * 0.52f);
            lp.height = panelH;
        } else {
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
        }
        lp.gravity = Gravity.TOP;
        clipboardPanel.setLayoutParams(lp);
        // 键盘行等权填剩余高:上内边距让出卡片区,四行压缩露出打字
        if (keysBox != null) {
            keysBox.setPadding(dp(4), panelH > 0 ? panelH + dp(2) : dp(4),
                    dp(4), dp(3));
        }
    }

    private TextView clipSectionTitle(String title) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(MUTED);
        t.setTextSize(11.5f);
        t.setIncludeFontPadding(false);
        t.setPadding(dp(6), dp(8), dp(6), dp(5));
        return t;
    }

    /** 双列瀑布流:每张卡进当前较矮的那列,列内各自往下排,不强制等高。 */
    private void addClipGrid(List<ClipItem> entries,
                             java.util.Set<String> pinnedSet,
                             java.text.SimpleDateFormat fmt) {
        LinearLayout cols = new LinearLayout(this);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout[] col = new LinearLayout[2];
        for (int c = 0; c < 2; c++) {
            col[c] = new LinearLayout(this);
            col[c].setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cp =
                    new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (c == 1) cp.setMargins(dp(8), 0, 0, 0);
            cols.addView(col[c], cp);
        }
        float[] colH = new float[2];
        for (ClipItem e : entries) {
            int c = colH[1] < colH[0] ? 1 : 0;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            col[c].addView(clipCard(e, pinnedSet.contains(e.key()), fmt), lp);
            colH[c] += clipCardEstHeightDp(e) + 8;
        }
        clipboardList.addView(cols, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** 估卡高只用于分列平衡:文字按行数,图片按宽高比钳制。 */
    private float clipCardEstHeightDp(ClipItem item) {
        if (item.image != null) return clipImageHeightDp(item.image) + 30f;
        ClipboardData.Entry e = item.text;
        float screenDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        float textW = Math.max(80f, (screenDp - 24f) / 2f - 22f);
        int lines = 0;
        for (String para : e.text.replace('\r', ' ').split("\n", -1)) {
            float w = 0;
            for (int i = 0; i < para.length(); i++) {
                w += para.charAt(i) < 128 ? 7f : 13f;
            }
            lines += Math.max(1, (int) Math.ceil(w / textW));
            if (lines >= 4) { lines = 4; break; }
        }
        return 30f + 15f * Math.max(1, lines);
    }

    private float clipImageHeightDp(ClipboardData.ImageEntry e) {
        float screenDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        float cardW = (screenDp - 24f) / 2f - 16f;
        float ratio = e.width > 0 && e.height > 0
                ? (float) e.height / e.width : 0.75f;
        return Math.max(72f, Math.min(168f, cardW * ratio));
    }

    private View clipCard(ClipItem item, boolean pinned,
                          java.text.SimpleDateFormat fmt) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(pressBg(Color.WHITE, KEY_PRESSED, 12));
        card.setElevation(dp(1));
        card.setPadding(dp(11), dp(8), dp(11), dp(6));
        if (item.image != null) {
            card.setPadding(dp(8), dp(8), dp(8), dp(6));
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(roundedBg(TINT, 0, 8));
            iv.setClipToOutline(true);
            iv.setContentDescription("图片");
            Bitmap cached = clipThumbCache.get(item.image.id);
            if (cached != null) {
                iv.setImageBitmap(cached);
            } else {
                iv.setTag(item.image.id);
                new Thread(() -> {
                    Bitmap bmp = ClipImages.thumbnail(this, item.image, 420);
                    if (bmp == null) return;
                    clipThumbCache.put(item.image.id, bmp);
                    main.post(() -> {
                        if (item.image.id.equals(iv.getTag())) {
                            iv.setImageBitmap(bmp);
                        }
                    });
                }, "clip-thumb").start();
            }
            card.addView(iv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(clipImageHeightDp(item.image))));
        } else {
            TextView text = new TextView(this);
            text.setText(item.text.text.replace('\r', ' '));
            text.setTextColor(INK);
            text.setTextSize(13);
            text.setMaxLines(4);
            text.setEllipsize(android.text.TextUtils.TruncateAt.END);
            text.setIncludeFontPadding(false);
            text.setLineSpacing(0, 1.12f);
            card.addView(text, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView meta = new TextView(this);
        String metaText = item.ts() > 0
                ? (clipCloudTab && !item.device().isEmpty()
                        ? item.device() + " · " : "")
                        + fmt.format(new java.util.Date(item.ts()))
                : "";
        if (item.image != null) {
            metaText = "图片" + (metaText.isEmpty() ? "" : " · " + metaText);
        }
        if (item.pending()) {
            metaText = "待上传" + (metaText.isEmpty() ? "" : " · " + metaText);
        }
        meta.setText(metaText);
        meta.setTextColor(SUB);
        meta.setTextSize(10);
        meta.setSingleLine(true);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        meta.setIncludeFontPadding(false);
        metaRow.addView(meta, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (pinned) {
            TextView pin = new TextView(this);
            pin.setText("已固定");
            pin.setTextColor(BLUE_DEEP);
            pin.setTextSize(10);
            pin.setIncludeFontPadding(false);
            metaRow.addView(pin);
        }
        LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        mrp.setMargins(0, dp(4), 0, 0);
        card.addView(metaRow, mrp);
        card.setOnClickListener(v -> {
            vibrate();
            if (item.image != null) {
                commitClipImage(item);
            } else {
                Prefs.bumpClipUse(this, item.key());
                if (clipSearchMode) exitClipSearch();
                commitText(item.text.text);
                navStack.clear();
                closePanels();
                updateCandidates();
            }
        });
        card.setOnLongClickListener(v -> {
            vibrate();
            showClipActions(item, pinned);
            return true;
        });
        return card;
    }

    /** 点图片卡:commitContent 送进输入框,不支持的 App 简短提示留在面板。 */
    private void commitClipImage(ClipItem item) {
        ClipboardData.ImageEntry e = item.image;
        java.io.File f = ClipImages.file(this, e);
        if (!f.exists()) {
            Toast.makeText(this, "图片文件还没下载下来,同步后再试",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        boolean supported = false;
        if (ei != null && ei.contentMimeTypes != null) {
            for (String m : ei.contentMimeTypes) {
                if (m != null && (m.equals(e.mime) || m.equals("image/*")
                        || m.equals("*/*"))) {
                    supported = true;
                    break;
                }
            }
        }
        boolean ok = false;
        if (ic != null && supported) {
            android.view.inputmethod.InputContentInfo info =
                    new android.view.inputmethod.InputContentInfo(
                            ClipImages.uri(e),
                            new android.content.ClipDescription("图片",
                                    new String[]{e.mime}),
                            null);
            try {
                ok = ic.commitContent(info,
                        InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                        null);
            } catch (Exception ex) {
                ok = false;
            }
        }
        if (!ok) {
            Toast.makeText(this, "这个输入框不支持粘贴图片",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.bumpClipUse(this, item.key());
        if (clipSearchMode) exitClipSearch();
        navStack.clear();
        closePanels();
        updateCandidates();
    }

    /** 长按卡片浮层:固定/上传云端或移出云端/删除/取消。 */
    private void showClipActions(ClipItem item, boolean pinned) {
        if (clipActionOverlay == null) return;
        clipActionOverlay.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedBg(Color.WHITE, 0, 16));
        box.setElevation(dp(6));
        box.setPadding(dp(16), dp(12), dp(16), dp(8));
        TextView preview = new TextView(this);
        preview.setText(item.text != null
                ? item.text.text.replace('\r', ' ')
                : "图片" + (item.image.width > 0
                        ? " " + item.image.width + "×" + item.image.height
                        : ""));
        preview.setTextColor(MUTED);
        preview.setTextSize(12);
        preview.setMaxLines(2);
        preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        preview.setPadding(0, 0, 0, dp(6));
        box.addView(preview);
        box.addView(clipActionRow(pinned ? "取消固定" : "固定", INK, v -> {
            Prefs.setClipPinned(this, item.key(), !pinned);
            clipActionOverlay.setVisibility(View.GONE);
            refreshClipboardList();
            setStatus(pinned ? "已取消固定" : "已固定");
        }));
        if (!item.cloud()) {
            box.addView(clipActionRow("上传云端", BLUE_DEEP, v -> {
                clipActionOverlay.setVisibility(View.GONE);
                uploadClipToCloud(item);
            }));
        } else {
            box.addView(clipActionRow("移出云端", INK, v -> {
                clipActionOverlay.setVisibility(View.GONE);
                moveClipOutOfCloud(item);
            }));
        }
        box.addView(clipActionRow("删除", 0xFFC93B3B, v -> {
            deleteClip(item);
            clipActionOverlay.setVisibility(View.GONE);
            refreshClipboardList();
            setStatus("已删除");
        }));
        box.addView(clipActionRow("取消", MUTED,
                v -> clipActionOverlay.setVisibility(View.GONE)));
        box.setOnClickListener(v -> { });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(248), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        clipActionOverlay.addView(box, lp);
        clipActionOverlay.setVisibility(View.VISIBLE);
    }

    private void uploadClipToCloud(ClipItem item) {
        long now = System.currentTimeMillis();
        if (item.image != null
                && item.image.bytes > ClipboardData.IMAGE_CLOUD_MAX_BYTES) {
            Toast.makeText(this, "图片超过 5MB,不能上传云端",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (item.text != null) {
            List<ClipboardData.Entry> all = new ArrayList<>();
            for (ClipboardData.Entry x : Prefs.clipboard(this)) {
                all.add(x.text.equals(item.text.text)
                        ? x.withCloud(true, now) : x);
            }
            Prefs.saveClipboard(this, all);
        } else {
            List<ClipboardData.ImageEntry> all = new ArrayList<>();
            for (ClipboardData.ImageEntry x : Prefs.clipImages(this)) {
                all.add(x.id.equals(item.image.id)
                        ? x.withCloud(true, now) : x);
            }
            Prefs.saveClipImages(this, all);
        }
        clipCloudTab = true; // 上传完切到云端页签,看见它进去了
        refreshClipboardList();
        if (Prefs.webdavConfigured(this)) {
            setStatus("待上传,同步中");
            sync.syncCloudSoon();
        } else {
            setStatus("待上传,填坚果云账号后同步");
        }
    }

    private void moveClipOutOfCloud(ClipItem item) {
        long now = System.currentTimeMillis();
        // 先写墓碑再降回本地,同步时远端旧副本不会带回来
        Prefs.addTombstone(this, item.text != null
                ? item.text.text : "img:" + item.image.fileName());
        if (item.text != null) {
            List<ClipboardData.Entry> all = new ArrayList<>();
            for (ClipboardData.Entry x : Prefs.clipboard(this)) {
                all.add(x.text.equals(item.text.text)
                        ? x.withCloud(false, now) : x);
            }
            Prefs.saveClipboard(this, all);
        } else {
            List<ClipboardData.ImageEntry> all = new ArrayList<>();
            for (ClipboardData.ImageEntry x : Prefs.clipImages(this)) {
                all.add(x.id.equals(item.image.id)
                        ? x.withCloud(false, now) : x);
            }
            Prefs.saveClipImages(this, all);
        }
        clipCloudTab = false;
        refreshClipboardList();
        setStatus("已移出云端,只留本地");
        sync.syncCloudSoon();
    }

    private void deleteClip(ClipItem item) {
        if (item.cloud()) {
            Prefs.addTombstone(this, item.text != null
                    ? item.text.text : "img:" + item.image.fileName());
        }
        if (item.text != null) {
            List<ClipboardData.Entry> all = new ArrayList<>();
            for (ClipboardData.Entry x : Prefs.clipboard(this)) {
                if (!x.text.equals(item.text.text)) all.add(x);
            }
            Prefs.saveClipboard(this, all);
        } else {
            List<ClipboardData.ImageEntry> all = new ArrayList<>();
            for (ClipboardData.ImageEntry x : Prefs.clipImages(this)) {
                if (!x.id.equals(item.image.id)) all.add(x);
            }
            Prefs.saveClipImages(this, all);
            ClipImages.deleteFile(this, item.image);
            clipThumbCache.remove(item.image.id);
        }
        Prefs.setClipPinned(this, item.key(), false);
        if (item.cloud()) sync.syncCloudSoon();
    }

    private TextView clipActionRow(String label, int color,
                                   View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(color);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        t.setPadding(dp(4), 0, dp(4), 0);
        t.setBackground(pressBg(0x00000000, TINT, 10));
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        t.setOnClickListener(click);
        return t;
    }

    private void toggleClipboardPanel() {
        if (clipboardPanel.getVisibility() == View.VISIBLE) {
            closePanels();
        } else {
            if (!isPasswordField()) sync.captureCurrent();
            // 每次打开默认落本地页签+最新排序(时间降序),
            // 不记上次页签/排序
            clipCloudTab = false;
            clipSortMode = 1;
            refreshClipSortBtns();
            refreshClipboardList();
            showPanel(clipboardPanel);
            if (!isPasswordField()) sync.pullIfStale();
        }
    }

    // ---------- 功能面板(编辑/表情/翻译/繁体) ----------

    /**
     * 面板顶栏两行统一(剪贴板/表情/符号同排版):第一行搜索框
     * (有搜索才有)+排序/类型页签,第二行分类/排序;候选与状态让位,
     * 关掉恢复。剪贴板搜索组词时两行让给候选选词,选完自动
     * 回来;表情搜索上栏恒是搜索框、下栏是打字候选栏。
     * 左侧四键与右侧把手/四宫格不动。
     */
    private void refreshPanelChrome(boolean clipOpen) {
        if (clipTopTabs == null || clipTopActions == null) return;
        if (!clipOpen && clipSearchMode) {
            clipSearchMode = false;
            clipQuery.setLength(0);
            composition.setLength(0);
            if (clipSavedBodyDp > 0) {
                bodyDp = clipSavedBodyDp;
                clipSavedBodyDp = -1;
                applyBodyHeight();
            }
            applyClipPanelHeight();
            refreshClipSearchField();
        }
        boolean emojiOpen = emojiPanel != null
                && emojiPanel.getVisibility() == View.VISIBLE;
        boolean symbolOpen = symbolPanel != null
                && symbolPanel.getVisibility() == View.VISIBLE;
        boolean composing = ((clipOpen && clipSearchMode) || emojiSearchMode)
                && composition.length() > 0;
        clipTopTabs.setVisibility(clipOpen && !composing
                ? View.VISIBLE : View.GONE);
        clipTopActions.setVisibility(clipOpen && !composing
                ? View.VISIBLE : View.GONE);
        if (emojiTopTabs != null) {
            emojiTopTabs.setVisibility(emojiOpen && !emojiSearchMode
                    ? View.VISIBLE : View.GONE);
            emojiTopActions.setVisibility(emojiOpen && !emojiSearchMode
                    ? View.VISIBLE : View.GONE);
        }
        if (symbolTopTabs != null) {
            symbolTopTabs.setVisibility(symbolOpen
                    ? View.VISIBLE : View.GONE);
            symbolTopActions.setVisibility(symbolOpen
                    ? View.VISIBLE : View.GONE);
        }
        if (emojiSearchBar != null) {
            // 上栏恒是搜索框:组词时也不消失让位
            emojiSearchBar.setVisibility(
                    TopBarLogic.emojiSearchShowsSearchBar(emojiSearchMode)
                            ? View.VISIBLE : View.GONE);
        }
        boolean overlay = clipOpen || emojiOpen || symbolOpen
                || emojiSearchMode;
        if (candScroll != null) {
            // 表情搜索第一行被搜索框占,候选只走第二行
            candScroll.setVisibility(!overlay
                    || (composing && !emojiSearchMode)
                    ? View.VISIBLE : View.INVISIBLE);
        }
        if (candScroll2 != null) {
            // 表情搜索下栏是打字候选栏,不藏(没组词时空着)
            candScroll2.setVisibility(!overlay || composing || emojiSearchMode
                    ? View.VISIBLE : View.INVISIBLE);
        }
        if (statusView != null) {
            CharSequence st = statusView.getText();
            statusView.setVisibility((!overlay || composing)
                    && st != null && st.length() > 0
                    ? View.VISIBLE : View.GONE);
        }
        if (clipOpen) refreshClipSearchField();
        if (emojiOpen) refreshEmojiBar();
        if (symbolOpen) refreshSymbolTabs();
    }

    private void refreshClipboardChrome(boolean clipOpen) {
        refreshPanelChrome(clipOpen);
    }

    private void showPanel(View panel) {
        hideLangPopup(); // 面板与语言弹窗互斥,切面板先关弹窗
        if (emojiSearchMode && panel != null) exitEmojiSearch(false);
        for (View p : new View[]{clipboardPanel, funcPanel, editPanel,
                emojiPanel, symbolPanel, candPanel}) {
            if (p != null) p.setVisibility(p == panel ? View.VISIBLE : View.GONE);
        }
        candExpanded = panel == candPanel && panel != null;
        if (candExpanded) refreshCandGrid();
        refreshPanelChrome(panel == clipboardPanel && panel != null);
        // 四宫格三态:表情/符号=返回,组词=展开,语音=优化,其余普通
        refreshExpandBtn();
        if (keysBox != null) buildKeys(); // 底行符号激活态随面板刷新
        // 正常顶栏常驻:表情面板打开时候选/工具图标照常显示可用,
        // 面板只占键盘区高度(默认统一,抬高态跟着抬),总高不跳
        if (topBarView != null) topBarView.setVisibility(View.VISIBLE);
        if (topDivider != null) topDivider.setVisibility(View.VISIBLE);
        if (panel == emojiPanel) {
            // 连续段从头打开(排序模式持久化),打开重排一次
            emojiCat = 0;
            refreshEmojiGrid();
            if (emojiCatPicker != null) {
                emojiCatPicker.syncFromContent(0, false, true);
            }
            if (emojiGridView != null) emojiGridView.post(() -> emojiGridView.scrollToTop());
        }
        if (panel == editPanel) refreshEdit();
        if (panel == symbolPanel) {
            symbolCat = 0;
            refreshSymbolPanel(false);
            if (symbolCatPicker != null) {
                symbolCatPicker.syncFromContent(0, false, true);
            }
        }
        if (panel == funcPanel) {
            refreshFuncContext();
            refreshFuncSync();
        }
    }

    private void togglePanel(View panel) {
        if (panel == null) return;
        showPanel(panel.getVisibility() == View.VISIBLE ? null : panel);
    }

    private void closePanels() {
        showPanel(null);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (langPopup != null
                    && langPopup.getVisibility() == View.VISIBLE) {
                hideLangPopup(); // 返回键先关语言弹窗,不退翻译不回退
                return true;
            }
            if (navStack.size() > 0) {
                handleTapBack(); // 返回键回上一次状态
                return true;
            }
            if (emojiSearchMode) {
                exitEmojiSearch(true); // 返回键先退搜索回表情面板
                return true;
            }
            for (View p : new View[]{clipboardPanel, funcPanel, editPanel,
                    emojiPanel, symbolPanel, candPanel}) {
                if (p != null && p.getVisibility() == View.VISIBLE) {
                    closePanels();
                    return true;
                }
            }
            if (translateMode.isActive()) {
                exitTranslateMode(); // 返回键先退出翻译模式,不收键盘
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    /** 面板底座(0.0.18 删标题行):不再有「标题+返回键盘」整行,
     *  靠顶栏图标再点/返回键切换,高度全给内容。 */
    private LinearLayout panelBase() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(BG);
        // 面板盖在键盘上:空白处消费触摸,不穿透到下面按键
        // (编辑十字区空白曾点穿触发键盘)
        panel.setClickable(true);
        return panel;
    }

    private TextView gridButton(String label, View.OnClickListener click) {
        return panelButton(label, false, click);
    }

    /** 面板按钮与键盘同一套键面:白键/动作蓝键,圆角 8dp、
     *  间距 2x2.5dp、无描边,层次靠色阶(同 KeyView)。 */
    private TextView panelButton(String label, boolean primary,
                                 View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(primary ? Color.WHITE : INK);
        t.setTextSize(14f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setBackground(primary ? pressBg(BLUE, BLUE_DEEP, 8)
                : pressBg(Color.WHITE, KEY_PRESSED, 8));
        t.setElevation(dp(1)); // 同键盘键面极轻底影
        t.setPadding(dp(4), dp(8), dp(4), dp(8));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(2), dp(2.5f), dp(2), dp(2.5f));
        t.setLayoutParams(p);
        t.setOnClickListener(click);
        return t;
    }

    private LinearLayout buttonRow(TextView... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(7), dp(1), dp(7), dp(1));
        for (TextView b : buttons) row.addView(b);
        return row;
    }

    private LinearLayout buildFuncPanel() {
        // 方块瓷砖网格:通用六项 3x2,剪贴板同步三项 3x1;
        // 图标在上、文字在下,开关/状态蓝字+下划线收进方块内(S2)
        LinearLayout panel = panelBase();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));

        generalFuncGrid = new LinearLayout(this);
        generalFuncGrid.setOrientation(LinearLayout.VERTICAL);
        // 中列两格是开关:应用内容(抬高/遮盖)与悬浮键盘(开/关),
        // 替掉表情/符号瓷砖——符号在底行、长按进表情,不丢;
        // 设置保留。点开关不离面板,状态当场变(S2 蓝字下划线)。
        LinearLayout grow1 = funcGridRow();
        grow1.addView(funcTile(IconView.EDIT, "编辑", null,
                v -> { pushNav(); showPanel(editPanel); }));
        funcAppContentBtn = new TextView(this);
        funcAppContentBtn.setTextSize(12.5f);
        grow1.addView(funcTile(IconView.APP_LIFT, "应用内容",
                funcAppContentBtn, v -> {
                    vibrate();
                    Prefs.setAppContentLift(this,
                            !Prefs.appContentLift(this));
                    refreshFuncSwitches();
                    updateFullscreenMode();
                }));
        grow1.addView(funcTile(IconView.TRANSLATE, "翻译模式", null,
                v -> { pushNav(); enterTranslateMode(); }));
        generalFuncGrid.addView(grow1);
        LinearLayout grow2 = funcGridRow();
        grow2.addView(funcTile(IconView.CLIPBOARD, "剪贴板", null,
                v -> { pushNav(); toggleClipboardPanel(); }));
        funcFloatingBtn = new TextView(this);
        funcFloatingBtn.setTextSize(12.5f);
        grow2.addView(funcTile(IconView.FLOATING, "悬浮键盘",
                funcFloatingBtn, v -> {
                    vibrate();
                    Prefs.setFloatingKeyboard(this,
                            !Prefs.floatingKeyboard(this));
                    refreshFuncSwitches();
                    updateFullscreenMode();
                    applyFloatingWindow();
                }));
        grow2.addView(funcTile(IconView.SETTINGS, "设置", null,
                v -> openSettings()));
        generalFuncGrid.addView(grow2);
        box.addView(generalFuncGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 同步只在剪贴板态四宫格:立即同步+状态,自动同步开关,
        // 账号设置入口;通用四宫格不混同步,剪贴板四宫格不混其他功能
        clipFuncGrid = new LinearLayout(this);
        clipFuncGrid.setOrientation(LinearLayout.VERTICAL);
        clipFuncGrid.setGravity(Gravity.CENTER_VERTICAL);
        // 上下留白让单排瓷砖接近方形,不拉满成三条高柱
        clipFuncGrid.setPadding(0, dp(34), 0, dp(34));
        LinearLayout crow = funcGridRow();
        funcSyncStatus = new TextView(this);
        funcSyncStatus.setTextSize(12f);
        crow.addView(funcTile(IconView.CLIPBOARD, "同步剪贴板",
                funcSyncStatus, v -> {
                    vibrate();
                    if (!Prefs.webdavConfigured(this)) {
                        openSettings(); // 没填账号直接去同步设置
                        return;
                    }
                    funcSyncStatus.setText("同步中…");
                    sync.pull(msg -> {
                        funcSyncStatus.setText(msg);
                        refreshFuncSync();
                    });
                }));
        funcAutoSyncBtn = new TextView(this);
        funcAutoSyncBtn.setTextSize(12.5f);
        crow.addView(funcTile(IconView.SETTINGS, "自动同步",
                funcAutoSyncBtn, v -> {
                    vibrate();
                    Prefs.setAutoSync(this, !Prefs.autoSync(this));
                    refreshFuncSync();
                }));
        TextView syncSub = new TextView(this);
        syncSub.setText("坚果云账号");
        syncSub.setTextColor(MUTED);
        syncSub.setTextSize(11.5f);
        crow.addView(funcTile(IconView.SETTINGS, "同步设置", syncSub,
                v -> openSettings()));
        clipFuncGrid.addView(crow);
        box.addView(clipFuncGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        panel.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        refreshTradBtn();
        refreshFuncContext();
        refreshFuncSwitches();
        return panel;
    }

    private LinearLayout funcGridRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return row;
    }

    /** 方块瓷砖按钮:白底圆角,图标+文字居中,状态在文字下。 */
    private LinearLayout funcTile(int iconType, String title,
                                  TextView status,
                                  View.OnClickListener click) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(6), dp(8), dp(6), dp(8));
        tile.setBackground(pressBg(Color.WHITE, KEY_PRESSED, 16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        tile.setLayoutParams(p);
        tile.addView(new IconView(iconType, Theme.ICON),
                new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(INK);
        t.setTextSize(14.5f);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(7);
        tile.addView(t, tp);
        if (status != null) {
            status.setGravity(Gravity.CENTER);
            status.setSingleLine(true);
            status.setEllipsize(android.text.TextUtils.TruncateAt.START);
            status.setMaxWidth(dp(110));
            status.setIncludeFontPadding(false);
            status.setPadding(dp(12), dp(4), dp(12), dp(4));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = dp(7);
            tile.addView(status, sp);
        }
        tile.setOnClickListener(click);
        return tile;
    }

    /** 四宫格按上下文切换:剪贴板态只露同步瓷砖,通用态只露其他功能。 */
    private void refreshFuncContext() {
        if (generalFuncGrid != null) {
            generalFuncGrid.setVisibility(funcClipboardContext
                    ? View.GONE : View.VISIBLE);
        }
        if (clipFuncGrid != null) {
            clipFuncGrid.setVisibility(funcClipboardContext
                    ? View.VISIBLE : View.GONE);
        }
    }

    /** 四宫格两开关状态:抬高/开=S2 蓝字下划线,遮盖/关=灰字。 */
    private void refreshFuncSwitches() {
        if (funcAppContentBtn != null) {
            boolean lift = Prefs.appContentLift(this);
            funcAppContentBtn.setText(lift ? "抬高" : "遮盖");
            styleSelectedText(funcAppContentBtn, lift,
                    BLUE_DEEP, MUTED);
        }
        if (funcFloatingBtn != null) {
            boolean on = Prefs.floatingKeyboard(this);
            funcFloatingBtn.setText(on ? "开" : "关");
            styleSelectedText(funcFloatingBtn, on,
                    BLUE_DEEP, MUTED);
        }
    }

    private void refreshFuncSync() {
        if (funcSyncStatus != null) {
            boolean configured = Prefs.webdavConfigured(this);
            CharSequence cur = funcSyncStatus.getText();
            if (cur == null || cur.length() == 0
                    || "同步中…".contentEquals(cur) == false
                    && !configured) {
                funcSyncStatus.setText(configured ? "立即同步" : "未填账号");
            }
            styleSelectedText(funcSyncStatus, configured,
                    BLUE_DEEP, MUTED);
        }
        if (funcAutoSyncBtn != null) {
            boolean on = Prefs.autoSync(this);
            funcAutoSyncBtn.setText(on ? "开" : "关");
            styleSelectedText(funcAutoSyncBtn, on, BLUE_DEEP, MUTED);
        }
    }

    private void refreshTradBtn() {
        refreshTopBarStates();
    }

    /** 顶栏译/繁开关态(S2):开=蓝图标+底部短下划线无底色,关=灰图标。 */
    private void refreshTopBarStates() {
        if (translateTopBtn != null) {
            boolean on = translateMode.isActive();
            translateTopBtn.setBackground(selLineBg(on, true, 16, 4, 0));
            if (translateTopIcon != null) {
                translateTopIcon.setColor(on ? BLUE_DEEP : Theme.ICON);
            }
        }
        if (tradTopBtn != null) {
            tradTopBtn.setBackground(
                    selLineBg(traditional, true, 16, 4, 0));
            if (tradTopIcon != null) {
                tradTopIcon.setColor(traditional ? BLUE_DEEP : Theme.ICON);
            }
        }
    }

    private void toggleTraditional() {
        traditional = !traditional;
        if (traditional) ensureS2t();
        Prefs.setTraditional(this, traditional);
        refreshTradBtn();
        setStatus(traditional ? "繁體" : "简体");
        updateCandidates();
    }

    // ----- 编辑面板(0.0.8:选区预览 + 十字键 + 长按连移,不再 4x4 网格) -----

    private LinearLayout buildEditPanel() {
        LinearLayout panel = panelBase();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(4), dp(4), dp(4), dp(3)); // 同 keysBox

        // 顶部选区预览条:选了什么一眼看见,操作后实时刷新
        editPreview = new TextView(this);
        editPreview.setTextColor(INK);
        editPreview.setTextSize(13);
        editPreview.setSingleLine(true);
        editPreview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        editPreview.setGravity(Gravity.CENTER_VERTICAL);
        editPreview.setBackground(roundedBg(Color.WHITE, 0, 8));
        editPreview.setElevation(dp(1));
        editPreview.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.6f);
        previewLp.setMargins(dp(2), dp(2.5f), dp(2), dp(2.5f));
        box.addView(editPreview, previewLp);

        // 中间:左边十字键,右边常用动作 2x2 大按钮
        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.HORIZONTAL);
        middle.setGravity(Gravity.CENTER_VERTICAL);
        middle.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 2.4f));

        LinearLayout cross = new LinearLayout(this);
        cross.setOrientation(LinearLayout.VERTICAL);
        cross.addView(crossRow(null, dirButton("↑", KeyEvent.KEYCODE_DPAD_UP), null));
        selectBtn = new TextView(this);
        selectBtn.setGravity(Gravity.CENTER);
        selectBtn.setTextSize(12.5f);
        selectBtn.setOnClickListener(v -> {
            vibrate();
            selectMode = !selectMode;
            refreshSelectBtn();
            refreshEdit();
        });
        cross.addView(crossRow(
                dirButton("←", KeyEvent.KEYCODE_DPAD_LEFT), selectBtn,
                dirButton("→", KeyEvent.KEYCODE_DPAD_RIGHT)));
        cross.addView(crossRow(null, dirButton("↓", KeyEvent.KEYCODE_DPAD_DOWN), null));
        middle.addView(cross, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 3f));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        
        editCopyBtn = panelButton("复制", false, v -> editCopyCut(false));
        editCutBtn = panelButton("剪切", false, v -> editCopyCut(true));
        editPasteBtn = panelButton("粘贴", false, v -> {
            editAction(android.R.id.paste);
            refreshEditDelayed();
        });
        actions.addView(actionRow(
                panelButton("全选", false, v -> {
                    editAction(android.R.id.selectAll);
                    refreshEditDelayed();
                }), editCopyBtn));
        actions.addView(actionRow(editCutBtn, editPasteBtn));
        middle.addView(actions, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 4f));
        box.addView(middle);

        // 底行六个功能键:同键盘底行特殊键(FUNC 底),占一整行键高
        editTradBtn = smallButton("转繁", v -> editConvert(true));
        editSimpBtn = smallButton("转简", v -> editConvert(false));
        LinearLayout secondary = new LinearLayout(this);
        secondary.setOrientation(LinearLayout.HORIZONTAL);
        secondary.setGravity(Gravity.CENTER_VERTICAL);
        secondary.addView(smallButton("行首", v -> {
            editKey(KeyEvent.KEYCODE_MOVE_HOME);
            refreshEditDelayed();
        }));
        secondary.addView(smallButton("行尾", v -> {
            editKey(KeyEvent.KEYCODE_MOVE_END);
            refreshEditDelayed();
        }));
        secondary.addView(smallButton("删除", v -> {
            onBackspace();
            refreshEditDelayed();
        }));
        secondary.addView(smallButton("清空", v -> editClear()));
        secondary.addView(editTradBtn);
        secondary.addView(editSimpBtn);
        box.addView(secondary, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 不滚动:内容等权填满统一面板高,抬高态中间区拉开
        panel.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        refreshSelectBtn();
        return panel;
    }

    private LinearLayout crossRow(View left, View center, View right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        for (View v : new View[]{left, center, right}) {
            View cell = v != null ? v : new View(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            p.setMargins(dp(2), dp(2.5f), dp(2), dp(2.5f));
            row.addView(cell, p);
        }
        return row;
    }

    private LinearLayout actionRow(TextView a, TextView b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        for (TextView t : new TextView[]{a, b}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            p.setMargins(dp(2), dp(2.5f), dp(2), dp(2.5f));
            t.setLayoutParams(p);
            t.setTextSize(14f);
            row.addView(t);
        }
        return row;
    }

    /** 底行功能键:蓝灰 FUNC 底+深蓝字,与选择关态同套,按下加深。 */
    private TextView smallButton(String label, View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(BLUE_DEEP);
        t.setTextSize(13f);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setBackground(pressBg(FUNC, FUNC_PRESSED, 8));
        t.setElevation(dp(1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        p.setMargins(dp(2), dp(2.5f), dp(2), dp(2.5f));
        t.setLayoutParams(p);
        t.setOnClickListener(click);
        return t;
    }

    /** 方向键:点按移一格,长按连续移动(400ms 后每 70ms 一格)。 */
    private TextView dirButton(String label, int keyCode) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(INK);
        t.setTextSize(16);
        t.setGravity(Gravity.CENTER);
        t.setBackground(pressBg(Color.WHITE, KEY_PRESSED, 8));
        t.setElevation(dp(1));
        final Runnable[] repeat = new Runnable[1];
        repeat[0] = () -> {
            editKey(keyCode);
            main.postDelayed(repeat[0], 70);
        };
        t.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    vibrate();
                    editKey(keyCode);
                    refreshEditDelayed();
                    main.postDelayed(repeat[0], 400);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    main.removeCallbacks(repeat[0]);
                    refreshEditDelayed();
                    return true;
                default:
                    return true;
            }
        });
        return t;
    }

    private void refreshSelectBtn() {
        if (selectBtn == null) return;
        selectBtn.setText("选择");
        selectBtn.setTextColor(selectMode ? Color.WHITE : BLUE_DEEP);
        selectBtn.setBackground(selectMode
                ? pressBg(BLUE, BLUE_DEEP, 8)
                : pressBg(FUNC, FUNC_PRESSED, 8));
        selectBtn.setElevation(dp(1));
    }

    private void setBtnEnabled(TextView t, boolean enabled) {
        if (t == null) return;
        t.setEnabled(enabled);
        t.setAlpha(enabled ? 1f : 0.38f);
    }

    /** 刷新选区预览与按钮置灰:复制/剪切/转繁简没选中或密码框置灰。 */
    private void refreshEdit() {
        if (editPreview == null) return;
        boolean password = isPasswordField();
        String sel = null, before = "", after = "";
        InputConnection ic = getCurrentInputConnection();
        if (ic != null && !password) {
            CharSequence s = ic.getSelectedText(0);
            sel = s == null ? null : s.toString();
            CharSequence b = ic.getTextBeforeCursor(40, 0);
            CharSequence a = ic.getTextAfterCursor(40, 0);
            before = b == null ? "" : b.toString();
            after = a == null ? "" : a.toString();
        }
        editPreview.setText(PanelLogic.previewText(sel, before, after, password));
        editPreview.setTextColor(password ? MUTED : INK);
        boolean hasSel = sel != null && !sel.isEmpty();
        setBtnEnabled(editCopyBtn, PanelLogic.copyCutEnabled(hasSel, password));
        setBtnEnabled(editCutBtn, PanelLogic.copyCutEnabled(hasSel, password));
        setBtnEnabled(editTradBtn, PanelLogic.convertEnabled(hasSel, password));
        setBtnEnabled(editSimpBtn, PanelLogic.convertEnabled(hasSel, password));
        String clip = clipboardText();
        setBtnEnabled(editPasteBtn,
                PanelLogic.pasteEnabled(clip != null && !clip.isEmpty()));
    }

    /** 操作后宿主 App 更新选区可能慢半拍,延迟一帧再刷新预览。 */
    private void refreshEditDelayed() {
        main.postDelayed(this::refreshEdit, 80);
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd,
                                  int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);
        if (editPanel != null && editPanel.getVisibility() == View.VISIBLE) {
            refreshEdit();
        }
    }

    private void editKey(int keyCode) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int meta = selectMode
                ? KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON : 0;
        long now = System.currentTimeMillis();
        ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta));
        ic.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta));
    }

    private void editAction(int action) {
        vibrate();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(action);
    }

    private void editCopyCut(boolean cut) {
        if (isPasswordField()) {
            setStatus("密码框不能复制/剪切");
            return;
        }
        editAction(cut ? android.R.id.cut : android.R.id.copy);
        setStatus(cut ? "已剪切" : "已复制");
        refreshEditDelayed();
    }

    private void editClear() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.performContextMenuAction(android.R.id.selectAll);
        ic.commitText("", 1);
        selectMode = false;
        refreshSelectBtn();
        refreshEditDelayed();
    }

    /** 对当前选中文本做简繁转换并替换上屏。 */
    private void editConvert(boolean toTraditional) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel == null || sel.length() == 0) {
            setStatus("先选中文字再转换");
            return;
        }
        if (s2t == null) {
            ensureS2t();
            setStatus("简繁词典还在加载");
            return;
        }
        ic.commitText(s2t.convert(sel.toString(), toTraditional), 1);
        setStatus(toTraditional ? "已转繁體" : "已转简体");
        refreshEditDelayed();
    }


    // ----- 符号页(独立面板,像表情一样分类网格滚动找) -----

    /**
     * 独立符号页:下排分类(标点/数学/货币单位/箭头特殊/希腊,
     * 原常用并入标点)不硬拆,全部分类连续段网格(8 列)滚动,
     * 点分类下滑定位到该段、滚动高亮跟随;上排排序(常用次数/
     * 时间/自定义固定在前/默认),无搜索不放搜索框,返回走右下
     * 四宫格。右下悬浮退格长按连删。点符号上屏留在面板可连发
     * (不立即重排免得连发时格子跑),长按固定/取消;中英标点
     * 跟随当前中英模式,打开时按当前模式重建。
     */
    private FrameLayout buildSymbolPanel() {
        FrameLayout panel = new FrameLayout(this);
        panel.setBackgroundColor(BG);
        panel.setClickable(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        symbolScroll = new ScrollView(this);
        symbolScroll.setVerticalScrollBarEnabled(false);
        symbolScroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (!symbolScrollSync) return;
            // 用户正滑分类选择框定位内容时,不反过来挪框打架
            if (symbolCatPicker != null
                    && symbolCatPicker.isUserDriving()) return;
            int cat = 0;
            for (int i = 0; i < symbolSectionViews.size(); i++) {
                if (y + dp(10) >= symbolSectionViews.get(i).getTop()) cat = i;
            }
            if (cat != symbolCat) {
                symbolCat = cat;
                refreshSymbolTabs();
                // 正常下滑到哪段,哪个分类自动滑入选择框
                if (symbolCatPicker != null) {
                    symbolCatPicker.syncFromContent(cat, true);
                }
            }
        });
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(4), dp(2), dp(4), dp(58)); // 底部留白避悬浮退格
        grid.setTag("symbolGrid");
        symbolScroll.addView(grid);
        content.addView(symbolScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        panel.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        TextView back = new TextView(this);
        back.setText("\u232B");
        back.setTextColor(INK);
        back.setTextSize(19);
        back.setGravity(Gravity.CENTER);
        back.setBackground(pressBg(Color.WHITE, KEY_PRESSED, 999));
        back.setElevation(dp(5));
        back.setContentDescription("退格,长按连删");
        final Runnable[] repeat = new Runnable[1];
        repeat[0] = () -> {
            onBackspace();
            main.postDelayed(repeat[0], 70);
        };
        back.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    onBackspace();
                    main.postDelayed(repeat[0], 400);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    main.removeCallbacks(repeat[0]);
                    return true;
                default:
                    return true;
            }
        });
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(62), dp(44));
        bp.gravity = Gravity.BOTTOM | Gravity.END;
        bp.setMargins(0, 0, dp(10), dp(10)); // 无底栏,贴底悬浮
        panel.addView(back, bp);
        return panel;
    }

    /** 点分类下滑定位到该段(连续滚动,不重建不硬拆)。 */
    private void scrollSymbolToCat(int idx) {
        if (symbolScroll == null || idx < 0
                || idx >= symbolSectionViews.size()) return;
        View head = symbolSectionViews.get(idx);
        symbolScroll.post(() ->
                symbolScroll.smoothScrollTo(0, Math.max(0, head.getTop())));
    }

    /**
     * 重建全部符号连续段(中英跟随+段内排序:排序只在各分类段内
     * 排,段顺序和定位不动)。keepScroll 时恢复滚动位置(切排序/
     * 长按固定不跳),否则回顶部。
     */
    private void refreshSymbolPanel(boolean keepScroll) {
        if (symbolPanel == null || symbolScroll == null) return;
        LinearLayout grid = symbolPanel.findViewWithTag("symbolGrid");
        if (grid == null) return;
        int keepY = keepScroll ? symbolScroll.getScrollY() : 0;
        grid.removeAllViews();
        symbolSectionViews.clear();
        symbolCat = Math.floorMod(symbolCat,
                Punct.PANEL_CATEGORY_NAMES.length);
        java.util.Map<String, SortOrder.Stat> stats =
                Prefs.symbolStats(this);
        for (int cat = 0; cat < Punct.PANEL_CATEGORY_NAMES.length; cat++) {
            TextView head = new TextView(this);
            head.setText(Punct.PANEL_CATEGORY_NAMES[cat]);
            head.setTextColor(MUTED);
            head.setTextSize(11);
            head.setIncludeFontPadding(false);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(dp(8), 0, 0, 0);
            grid.addView(head, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(17)));
            symbolSectionViews.add(head);
            List<String> symbols = SortOrder.sort(
                    java.util.Arrays.asList(
                            Punct.panelCategorySymbols(cat, chinese)),
                    symbolSort, stats);
            for (int start = 0; start < symbols.size(); start += 8) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                for (int col = 0; col < 8; col++) {
                    int idx = start + col;
                    FrameLayout cellWrap = new FrameLayout(this);
                    if (idx < symbols.size()) {
                        String sym = symbols.get(idx);
                        TextView cell = new TextView(this);
                        cell.setGravity(Gravity.CENTER);
                        cell.setIncludeFontPadding(false);
                        cell.setText(sym);
                        cell.setTextColor(INK);
                        cell.setTextSize(sym.length() > 1 ? 14 : 19);
                        cell.setBackground(pressBg(0x00000000, TINT, 10));
                        cell.setContentDescription("符号 " + sym
                                + (SortOrder.isPinned(stats, sym)
                                ? ",已固定,长按取消" : ",长按固定"));
                        cell.setOnClickListener(v -> commitSymbol(sym));
                        cell.setOnLongClickListener(v -> {
                            vibrate();
                            boolean pinned = Prefs.toggleSymbolPin(this, sym);
                            Toast.makeText(this,
                                    pinned ? "已固定到前面" : "已取消固定",
                                    Toast.LENGTH_SHORT).show();
                            refreshSymbolPanel(true);
                            return true;
                        });
                        cellWrap.addView(cell, new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT));
                        if (SortOrder.isPinned(stats, sym)) {
                            View dot = new View(this);
                            dot.setBackground(roundedBg(BLUE, 0, 999));
                            FrameLayout.LayoutParams dpLp =
                                    new FrameLayout.LayoutParams(dp(5), dp(5));
                            dpLp.gravity = Gravity.TOP | Gravity.END;
                            dpLp.setMargins(0, dp(4), dp(4), 0);
                            cellWrap.addView(dot, dpLp);
                        }
                    }
                    row.addView(cellWrap, new LinearLayout.LayoutParams(
                            0, dp(40), 1f));
                }
                grid.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            }
        }
        refreshSymbolTabs();
        symbolScrollSync = false;
        symbolScroll.post(() -> {
            symbolScroll.scrollTo(0, keepY);
            symbolScrollSync = true;
        });
    }

    private void refreshSymbolTabs() {
        styleCategoryTabs(symbolSortViews, symbolSort);
        if (symbolCatPicker != null) {
            symbolCatPicker.setSelected(symbolCat);
        }
    }

    // ----- 表情面板(上排排序下排分类同剪贴板,面板只剩网格) -----

    private FrameLayout buildEmojiPanel() {
        FrameLayout panel = new FrameLayout(this);
        panel.setBackgroundColor(BG);
        panel.setClickable(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        // 网格:段(最近使用/热门/各类目/颜文字)整页滚动,类目高亮跟随。
        // 0.0.22 自绘网格只画可见行+emoji 位图缓存,旧版六百多个
        // TextView 全量挂 ScrollView 滑动卡手
        emojiGridView = new EmojiGridView();
        emojiGridView.setOnCatChanged(cat -> {
            // 用户正滑分类选择框定位内容时,不反过来挪框打架
            if (emojiCatPicker != null
                    && emojiCatPicker.isUserDriving()) return;
            // 正常下滑到哪段,哪个分类自动滑入选择框
            if (cat != emojiCat) {
                emojiCat = cat;
                refreshEmojiBar();
                if (emojiCatPicker != null) {
                    emojiCatPicker.syncFromContent(cat, true);
                }
            }
        });
        emojiGridView.setOnPick(e -> {
            vibrate();
            commitText(e); // 翻译模式中进原文缓冲,留在面板可连发
            Prefs.recordEmojiUse(this, e); // 记次数/时间,不立即重排
        });
        emojiGridView.setOnLongPick(e -> {
            vibrate();
            boolean pinned = Prefs.toggleEmojiPin(this, e);
            Toast.makeText(this, pinned ? "已固定到前面" : "已取消固定",
                    Toast.LENGTH_SHORT).show();
            refreshEmojiGrid();
        });
        content.addView(emojiGridView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        panel.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        // 退格:右下悬浮胶囊,长按连删
        TextView back = new TextView(this);
        back.setText("\u232B");
        back.setTextColor(INK);
        back.setTextSize(19);
        back.setGravity(Gravity.CENTER);
        back.setBackground(pressBg(Color.WHITE, KEY_PRESSED, 999));
        back.setElevation(dp(5));
        back.setContentDescription("退格,长按连删");
        final Runnable[] repeat = new Runnable[1];
        repeat[0] = () -> {
            onBackspace();
            main.postDelayed(repeat[0], 70);
        };
        back.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    onBackspace();
                    main.postDelayed(repeat[0], 400);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    main.removeCallbacks(repeat[0]);
                    return true;
                default:
                    return true;
            }
        });
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(62), dp(44));
        bp.gravity = Gravity.BOTTOM | Gravity.END;
        bp.setMargins(0, 0, dp(10), dp(10)); // 无底栏,贴底悬浮
        panel.addView(back, bp);
        return panel;
    }

    /** 顶栏上排排序+下排分类页签高亮。 */
    private void refreshEmojiBar() {
        styleCategoryTabs(emojiSortViews, emojiSort);
        if (emojiCatPicker != null) {
            emojiCatPicker.setSelected(emojiCat);
        }
    }

    /**
     * 全部表情连续段(笑脸→颜文字整页滚动,点下排分类下滑定位,
     * 滚动高亮跟随)。排序只在各分类段内排(常用/时间/自定义/
     * 默认),段顺序和定位不动,切排序滚动位置不跳。
     */
    private void refreshEmojiGrid() {
        if (emojiGridView == null) return;
        emojiCat = Math.floorMod(emojiCat,
                EmojiData.PANEL_CATEGORIES.length);
        java.util.Map<String, SortOrder.Stat> stats =
                Prefs.emojiStats(this);
        List<String> titles = new ArrayList<>();
        List<Integer> cats = new ArrayList<>();
        List<List<String>> sections = new ArrayList<>();
        for (int cat = 0; cat < EmojiData.PANEL_CATEGORIES.length; cat++) {
            titles.add(EmojiData.PANEL_CATEGORIES[cat]);
            cats.add(cat);
            sections.add(SortOrder.sort(
                    java.util.Arrays.asList(EmojiData.panelCategory(cat)),
                    emojiSort, stats));
        }
        emojiGridView.setPinned(pinnedSet(stats));
        emojiGridView.setSections(titles, cats, sections);
        refreshEmojiBar();
    }

    private static java.util.Set<String> pinnedSet(
            java.util.Map<String, SortOrder.Stat> stats) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (java.util.Map.Entry<String, SortOrder.Stat> e
                : stats.entrySet()) {
            if (e.getValue().pin > 0) out.add(e.getKey());
        }
        return out;
    }

    // ----- 表情搜索(打字过滤,键盘出现,结果在键盘上方) -----

    /** 顶栏第一行内的搜索框(返回走右下四宫格,不再单独一行)。 */
    private LinearLayout buildEmojiSearchBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(TOPBAR);
        bar.setClickable(true);
        bar.setPadding(dp(8), 0, dp(4), 0);
        LinearLayout field = new LinearLayout(this);
        field.setOrientation(LinearLayout.HORIZONTAL);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(roundedBg(Color.WHITE, LINE, 999));
        field.setPadding(dp(12), 0, dp(6), 0);
        IconView mag = new IconView(IconView.SEARCH, MUTED);
        field.addView(mag, new LinearLayout.LayoutParams(dp(18), dp(18)));
        emojiSearchQueryView = new TextView(this);
        emojiSearchQueryView.setTextColor(INK);
        emojiSearchQueryView.setTextSize(14);
        emojiSearchQueryView.setSingleLine(true);
        emojiSearchQueryView.setIncludeFontPadding(false);
        emojiSearchQueryView.setGravity(Gravity.CENTER_VERTICAL);
        emojiSearchQueryView.setPadding(dp(8), 0, 0, 0);
        field.addView(emojiSearchQueryView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        TextView clear = new TextView(this);
        clear.setText("×");
        clear.setTextColor(MUTED);
        clear.setTextSize(17);
        clear.setGravity(Gravity.CENTER);
        clear.setBackground(pressBg(0x00000000, TINT, 999));
        clear.setContentDescription("清空搜索");
        clear.setOnClickListener(v -> {
            emojiQuery.setLength(0);
            composition.setLength(0);
            updateCandidates();
            refreshEmojiSearch();
        });
        field.addView(clear, new LinearLayout.LayoutParams(dp(Theme.MIN_TOUCH_DP), dp(Theme.MIN_TOUCH_DP)));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                0, dp(32), 1f);
        bar.addView(field, fp);
        return bar;
    }

    /** 表情顶栏:面板类目两行 / 搜索框第一行,统一走 panel chrome。 */
    private void refreshEmojiChrome() {
        refreshPanelChrome(clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE);
    }

    private void enterEmojiSearch() {
        vibrate();
        pushNav();
        emojiSearchMode = true;
        emojiQuery.setLength(0);
        composition.setLength(0);
        closePanels(); // 键盘出现,结果贴键盘区上方
        emojiSearchResults.setVisibility(View.VISIBLE);
        refreshEmojiChrome();
        updateCandidates();
        refreshEmojiSearch();
    }

    private void exitEmojiSearch(boolean backToPanel) {
        if (!emojiSearchMode) return;
        emojiSearchMode = false;
        emojiQuery.setLength(0);
        composition.setLength(0);
        if (emojiSearchBar != null) emojiSearchBar.setVisibility(View.GONE);
        if (emojiSearchResults != null) emojiSearchResults.setVisibility(View.GONE);
        updateCandidates();
        if (backToPanel && emojiPanel != null) showPanel(emojiPanel);
    }

    private void refreshEmojiSearch() {
        if (emojiSearchQueryView != null) {
            emojiSearchQueryView.setText(emojiQuery.length() == 0
                    ? "搜索表情" : emojiQuery.toString());
            emojiSearchQueryView.setTextColor(
                    emojiQuery.length() == 0 ? MUTED : INK);
        }
        if (emojiSearchResults == null) return;
        // 结果网格复用自绘视图,打字过滤不再每键重建上百格
        if (emojiSearchGrid == null) {
            emojiSearchGrid = new EmojiGridView();
            emojiSearchGrid.setOnPick(e -> {
                vibrate();
                commitEmojiDirect(e); // 搜索结果直接上屏,留在搜索可连发
                Prefs.recordEmojiUse(this, e);
            });
            emojiSearchGrid.setOnLongPick(e -> {
                vibrate();
                boolean pinned = Prefs.toggleEmojiPin(this, e);
                Toast.makeText(this,
                        pinned ? "已固定到前面" : "已取消固定",
                        Toast.LENGTH_SHORT).show();
                refreshEmojiSearch();
            });
            emojiSearchResults.addView(emojiSearchGrid,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            emojiSearchEmpty = new TextView(this);
            emojiSearchEmpty.setTextColor(MUTED);
            emojiSearchEmpty.setTextSize(13);
            emojiSearchEmpty.setGravity(Gravity.CENTER);
            emojiSearchEmpty.setVisibility(View.GONE);
            emojiSearchResults.addView(emojiSearchEmpty,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
        }
        java.util.List<String> results;
        if (emojiQuery.length() == 0) {
            // 空查询直接露最近+常用,不放提示行
            results = new java.util.ArrayList<>(Prefs.recentEmoji(this));
            for (String e : EmojiData.COMMON.split(" ")) {
                if (!results.contains(e)) results.add(e);
            }
        } else {
            results = EmojiData.search(emojiQuery.toString());
        }
        if (results.isEmpty()) {
            emojiSearchGrid.setVisibility(View.GONE);
            emojiSearchEmpty.setVisibility(View.VISIBLE);
            emojiSearchEmpty.setText("没找到相关表情");
            return;
        }
        emojiSearchEmpty.setVisibility(View.GONE);
        emojiSearchGrid.setVisibility(View.VISIBLE);
        emojiSearchGrid.setPinned(pinnedSet(Prefs.emojiStats(this)));
        List<String> titles = new ArrayList<>();
        titles.add("");
        List<Integer> cats = new ArrayList<>();
        cats.add(0);
        List<List<String>> sections = new ArrayList<>();
        sections.add(new ArrayList<>(results));
        emojiSearchGrid.setSections(titles, cats, sections);
        emojiSearchGrid.scrollToTop();
    }

    /** 表情直接上屏(绕过搜索查询拦截;翻译模式仍进原文缓冲)。 */
    private void commitEmojiDirect(String e) {
        if (translateMode.isActive()) {
            if (translateMode.append(e)) {
                scheduleTranslate();
                refreshTranslateUi();
            }
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(e, 1);
    }

    // ----- 键盘内翻译模式(0.0.9:不换屏,打字即译,参照 Gboard 翻译模式交互) -----

    /**
     * 进入翻译模式:键盘不变不加高,顶栏两行变原文/译文,
     * 右侧框变语言对切换。只预填选中文字立即翻译
     * (0.0.18 去掉剪贴板预填),没有选中就空原文打字即译。
     */
    private void enterTranslateMode() {
        if (translateMode.isActive()) {
            closePanels();
            return;
        }
        invalidatePolish(); // 进翻译收起语音四行
        String prefill = PanelLogic.pickText(selectedText());
        translateMode.enter(prefill);
        closePanels();
        refreshTranslateUi();
        if (translateMode.hasSource()) doTranslateNow();
    }

    /** 退出翻译模式:未上屏原文丢弃(左侧译按钮再点/返回键走这里)。 */
    private void exitTranslateMode() {
        hideLangPopup();
        if (!translateMode.isActive()) return;
        main.removeCallbacks(translateDebounce);
        translateMode.exit();
        refreshTranslateUi();
    }

    /** 语言选择弹窗浮层:遮罩+右上卡片,四种语言 2×2 点选。 */
    private FrameLayout buildLangPopup() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0x551B2A3D);
        overlay.setOnClickListener(v -> hideLangPopup()); // 点外关闭
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBg(0xFFF8FBFE, LINE, 16));
        card.setPadding(dp(6), dp(6), dp(6), dp(6));
        card.setOnClickListener(v -> { }); // 卡片内点按不穿透到遮罩
        // 2 列×2 行:中文/English/日本語/한국어,给目标行选一种
        langPopupRows.clear();
        for (int r = 0; r < 2; r++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2; c++) {
                final int idx = r * 2 + c;
                TextView row = new TextView(this);
                row.setText(TranslateMode.LANGS[idx][2]);
                row.setTextSize(14f);
                row.setGravity(Gravity.CENTER);
                row.setIncludeFontPadding(false);
                row.setSingleLine(true);
                row.setOnClickListener(v -> selectTranslateLanguage(idx));
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        0, dp(48), 1f);
                if (c == 0) rp.setMargins(0, 0, dp(4), 0);
                line.addView(row, rp);
                langPopupRows.add(row);
            }
            if (r > 0) {
                View sep = divider();
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                sp.setMargins(dp(10), dp(2), dp(10), dp(2));
                card.addView(sep, sp);
            }
            card.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                dp(316), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        cp.setMargins(0, dp(8), dp(8), 0);
        overlay.addView(card, cp);
        return overlay;
    }

    /** 右侧框上/下语言点按:弹窗给该行选语言,不循环。 */
    private void toggleLangPopup(int row) {
        if (langPopup == null || !translateMode.isActive()) return;
        vibrate();
        if (langPopup.getVisibility() == View.VISIBLE
                && langPopupTargetRow == row) {
            hideLangPopup();
            return;
        }
        langPopupTargetRow = row;
        refreshLangPopup();
        langPopup.setVisibility(View.VISIBLE);
        langPopup.bringToFront();
    }

    private void hideLangPopup() {
        if (langPopup != null) langPopup.setVisibility(View.GONE);
    }

    /** 弹窗高亮(S2):目标行当前语言蓝字+下划线,其余墨字无底。 */
    private void refreshLangPopup() {
        for (int i = 0; i < langPopupRows.size(); i++) {
            TextView row = langPopupRows.get(i);
            boolean cur = i == translateMode.langIndex(langPopupTargetRow);
            styleSelectedText(row, cur, BLUE_DEEP, INK);
            row.setContentDescription(TranslateMode.LANGS[i][2]
                    + (cur ? ",当前" : ""));
        }
    }

    /** 弹窗点选目标行语言并锁定,原文保留立即重译。 */
    private void selectTranslateLanguage(int langIdx) {
        vibrate();
        hideLangPopup();
        main.removeCallbacks(translateDebounce);
        translateMode.selectLanguage(langPopupTargetRow, langIdx);
        refreshTranslateUi();
        if (translateMode.hasSource()) doTranslateNow();
    }

    /** 原文变化后防抖 600ms 自动翻译,打字不停不联网。 */
    private void scheduleTranslate() {
        main.removeCallbacks(translateDebounce);
        if (translateMode.isActive() && translateMode.hasSource()) {
            main.postDelayed(translateDebounce, 600);
        }
    }

    private String translateKey() {
        return translateMode.fromCode() + ">" + translateMode.toCode() + ":"
                + translateMode.source().trim();
    }

    private void doTranslateNow() {
        if (!translateMode.isActive() || !translateMode.hasSource()) return;
        String q = translateMode.source().trim();
        String key = translateKey();
        int reqVersion = translateMode.beginRequest();
        if (key.equals(translateDoneKey) && !translateDoneResult.isEmpty()) {
            translateMode.acceptResult(reqVersion, translateDoneResult);
            refreshTranslateUi();
            return;
        }
        refreshTranslateUi();
        String from = translateMode.fromCode();
        String to = translateMode.toCode();
        new Thread(() -> {
            try {
                String r = Translate.translate(q, from, to);
                main.post(() -> {
                    // 原文已变/已退出:旧译文丢弃,不覆盖新输入
                    if (translateMode.acceptResult(reqVersion, r)) {
                        translateDoneKey = key;
                        translateDoneResult = r;
                    }
                    refreshTranslateUi();
                });
            } catch (Exception e) {
                main.post(() -> {
                    translateMode.acceptError(reqVersion, e.getMessage());
                    refreshTranslateUi();
                });
            }
        }, "translate").start();
    }

    /** 点译文预览/回车:译文上屏,清空原文,留在模式里继续下一句。 */
    private void commitTranslation() {
        String out = translateMode.commitResult();
        if (out.isEmpty()) return;
        vibrate();
        main.removeCallbacks(translateDebounce);
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(out, 1);
        refreshTranslateUi();
    }

    /**
     * 右侧形态:翻译时语言框(上/⇄/下)与最右调整键/四宫格并排
     * 同显,调整键点击回默认高/拖动/快甩、四宫格展开/功能照常;
     * 非翻译语言框收起只剩调整/四宫格。只管右侧,不重排候选。
     */
    private void refreshTranslateChrome() {
        boolean on = TopBarLogic.translateShowsLangBox(
                translateMode.isActive());
        if (translateLangBox != null) {
            translateLangBox.setVisibility(on ? View.VISIBLE : View.GONE);
            if (on) {
                translateTopLangBtn.setText(translateMode.topLabel());
                translateBottomLangBtn.setText(translateMode.bottomLabel());
                translateTopLangBtn.setContentDescription("上行语言"
                        + translateMode.topLabel() + ",点按弹窗选择");
                translateBottomLangBtn.setContentDescription("下行语言"
                        + translateMode.bottomLabel() + ",点按弹窗选择");
                // 当前输入行语言蓝字+下划线,另一行灰字(S2)
                styleSelectedText(translateTopLangBtn,
                        translateMode.isInputRow(0), BLUE_DEEP, MUTED,
                        FUNC_PRESSED);
                styleSelectedText(translateBottomLangBtn,
                        translateMode.isInputRow(1), BLUE_DEEP, MUTED,
                        FUNC_PRESSED);
            }
        }
        // 调整键/横分割线/四宫格常驻,翻译态不让位
        if (handleBtn != null) handleBtn.setVisibility(View.VISIBLE);
        if (rightDivider != null) rightDivider.setVisibility(View.VISIBLE);
        if (candExpandBtn != null) {
            candExpandBtn.setVisibility(View.VISIBLE);
        }
    }

    /** 刷新翻译顶栏(右侧语言框+原文/译文两行)+ 左侧译开关态。 */
    private void refreshTranslateUi() {
        refreshTopBarStates();
        refreshTranslateChrome();
        updateCandidates();
    }

    /**
     * 翻译双行之一:点哪行焦点在哪行(选中态无底+底部蓝下划线+光标),
     * 输入行显示原文+尾部 × 清空;另一行显示译文,行尾「上屏」
     * 胶囊点按上屏(点行本身切焦点改译文,不误上屏)。
     */
    private void addTranslateRow(int row, LinearLayout container) {
        int screenDp = (int) (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        int avail = TopBarLogic.rowContentAvailDp(screenDp, 0, true);
        boolean input = translateMode.isInputRow(row);
        String rowText = translateMode.rowText(row);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(selLineBg(input, false, 36, 4, 10));
        box.setContentDescription((row == 0 ? "上行" : "下行")
                + translateMode.langLabel(row)
                + (input ? ",输入中" : ",点按在此行输入"));
        box.setOnClickListener(v -> {
            vibrate();
            if (translateMode.setInputRow(row)) {
                main.removeCallbacks(translateDebounce);
                refreshTranslateUi();
                if (translateMode.hasSource()
                        && !translateMode.hasResult()) {
                    scheduleTranslate();
                }
            }
        });
        TextView t = new TextView(this);
        t.setTextSize(15);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        t.setPadding(dp(10), 0, dp(2), 0);
        if (input) {
            boolean empty = rowText.isEmpty();
            t.setText(empty ? "打字即译" : rowText + " |");
            t.setTextColor(INK);
            t.setEllipsize(android.text.TextUtils.TruncateAt.START);
        } else if (translateMode.isBusy()) {
            t.setText("翻译中…");
            t.setTextColor(MUTED);
        } else if (!translateMode.error().isEmpty()) {
            t.setText(translateMode.error() + " · 点按重试");
            t.setTextColor(0xFFC93B3B);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setOnClickListener(v -> {
                vibrate();
                doTranslateNow();
            });
        } else if (!rowText.isEmpty()) {
            t.setText(rowText);
            t.setTextColor(BLUE_DEEP);
            t.setTypeface(Typeface.create("sans-serif-medium",
                    Typeface.NORMAL));
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        } else {
            t.setText(translateMode.hasSource() ? "…" : "译文");
            t.setTextColor(MUTED);
        }
        box.addView(t, new LinearLayout.LayoutParams(
                0, dp(34), 1f));
        if (input && !rowText.isEmpty()) {
            TextView clear = new TextView(this);
            clear.setText("×");
            clear.setTextColor(MUTED);
            clear.setTextSize(15);
            clear.setGravity(Gravity.CENTER);
            clear.setIncludeFontPadding(false);
            clear.setContentDescription("清空");
            clear.setBackground(pressBg(0x00000000, FUNC_PRESSED, 999));
            clear.setOnClickListener(v -> {
                vibrate();
                main.removeCallbacks(translateDebounce);
                translateMode.clear();
                refreshTranslateUi();
            });
            box.addView(clear, new LinearLayout.LayoutParams(
                    dp(34), dp(34)));
        } else if (!input && translateMode.hasResult()) {
            TextView commit = new TextView(this);
            commit.setText("上屏");
            commit.setTextColor(Color.WHITE);
            commit.setTextSize(12.5f);
            commit.setGravity(Gravity.CENTER);
            commit.setIncludeFontPadding(false);
            commit.setContentDescription("译文上屏");
            commit.setBackground(pressBg(BLUE, BLUE_DEEP, 999));
            commit.setOnClickListener(v -> commitTranslation());
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    dp(46), dp(26));
            cp.setMargins(dp(2), 0, dp(6), 0);
            box.addView(commit, cp);
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                dp(Math.max(60, avail)), dp(38));
        bp.setMargins(dp(2), 0, dp(2), 0);
        container.addView(box, bp);
    }

    private String selectedText() {
        if (isPasswordField()) return null;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return null;
        CharSequence sel = ic.getSelectedText(0);
        return sel == null ? null : sel.toString();
    }

    private String clipboardText() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData clip = cm.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence t = clip.getItemAt(0).coerceToText(this);
                    return t == null ? null : t.toString();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    // ---------- 输入逻辑 ----------

    /** 按键反馈:震动开关/强度、按键音开关都在设置里(0.0.13)。 */
    private void vibrate() {
        try {
            if (setVibrateOn) {
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v != null) v.vibrate(setVibrateMs);
            }
            if (setKeySound) {
                AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                if (am != null) {
                    am.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.4f);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private String textBeforeCursor(int n) {
        try {
            InputConnection ic = getCurrentInputConnection();
            if (ic == null) return null;
            CharSequence t = ic.getTextBeforeCursor(n, 0);
            return t == null ? null : t.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private void commitText(String text) {
        if (text == null || text.isEmpty()) return;
        invalidatePolish(); // 继续输入(打字/表情/剪贴板上屏)作废旧纠错
        if (emojiSearchMode) {
            // 搜索打字:选词/英文/语音先进查询串过滤 emoji,不上屏
            String t = text.trim();
            if (!t.isEmpty()) {
                emojiQuery.append(t);
                refreshEmojiSearch();
            }
            return;
        }
        if (clipSearchMode) {
            String t = text.trim();
            if (!t.isEmpty()) {
                clipQuery.append(t);
                refreshClipSearchField();
                refreshClipboardList();
            }
            return;
        }
        if (translateMode.isActive()) {
            // 打字/选词/语音/表情/剪贴板都先进原文缓冲,不上屏,防抖自动翻译
            if (!translateMode.hasSource() && text.trim().isEmpty()) return;
            if (translateMode.append(text)) {
                scheduleTranslate();
                refreshTranslateUi();
            }
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(text, 1);
        // 标点/换行断句,上下文搭配清掉;普通文字不更新(选词路径单独记)
        if (text.matches(".*[，。！？；：、,.!?;:\\n].*")) {
            lastCommitted = "";
            if (engine != null) engine.setContext("");
        }
    }

    /** 选候选: 上屏 + 学习计数 + 只吃掉 consumed 段拼音, 剩余继续组词。 */
    private void pickCandidate(PinyinEngine.Cand cand) {
        invalidatePolish();
        String pyPart = composition.substring(0, Math.min(cand.consumed, composition.length()));
        String prev = lastCommitted;
        commitText(maybeTraditional(cand.text));
        if (engine != null && !emojiSearchMode && !translateMode.isActive()
                && !isPasswordField()) {
            if (setLearnOn && !pyPart.isEmpty()) {
                // 改选负反馈:在第一排选了后面的,首选轻压一次
                int pickedIdx = candidates.indexOf(cand);
                if (pickedIdx > 0) {
                    PinyinEngine.Cand first = candidates.get(0);
                    if (first.consumed == cand.consumed) {
                        engine.learnNegative(
                                composition.substring(0, Math.min(
                                        first.consumed,
                                        composition.length())),
                                first.text);
                    }
                }
                engine.learn(pyPart, cand.text);
                if (!prev.isEmpty()) engine.learnContext(prev, cand.text);
                Prefs.saveUserWords(this, engine.learned());
            }
            lastCommitted = cand.text;
            engine.setContext(cand.text);
        }
        int consumed = Math.min(cand.consumed, composition.length());
        composition.delete(0, consumed);
        compCursor = CompositionEdit.afterPick(compCursor, consumed,
                composition.length());
        updateCandidates();
    }

    private void flushComposition(boolean pickFirst) {
        if (composition.length() == 0) return;
        if (pickFirst && !candidates.isEmpty()) {
            PinyinEngine.Cand first = candidates.get(0);
            // 首选只吃一部分时, 先上屏它再把剩余拼音原文上屏, 不丢字
            String rest = composition.substring(
                    Math.min(first.consumed, composition.length()));
            pickCandidate(first);
            if (!rest.isEmpty()) {
                commitText(rest);
                composition.setLength(0);
                updateCandidates();
            }
        } else {
            commitText(composition.toString());
            composition.setLength(0);
            updateCandidates();
        }
    }

    private void onLetter(char c, String up, int gesture) {
        vibrate();
        invalidatePolish();
        if (gesture == 1) { // 上滑符号;空槽(最后一页)无动作,不误出字母
            if (!up.isEmpty()) {
                flushComposition(true);
                commitText(up);
            }
            return;
        }
        if (gesture == 2) {
            flushComposition(true);
            commitText(String.valueOf(Character.toUpperCase(c)));
            return;
        }
        if (capsLock) {
            flushComposition(true);
            commitText(String.valueOf(Character.toUpperCase(c)));
        } else if (chinese) {
            compCursor = CompositionEdit.insert(composition, compCursor, c);
            updateCandidates();
        } else {
            char out = c;
            if (setAutoCap && !emojiSearchMode) {
                String before = translateMode.isActive()
                        ? translateMode.source() : textBeforeCursor(8);
                if (ImeSettings.shouldCapitalize(before)) {
                    out = Character.toUpperCase(c);
                }
            }
            commitText(String.valueOf(out));
        }
    }

    private void commitSymbol(String s) {
        vibrate();
        invalidatePolish();
        flushComposition(true);
        commitText(s);
        Prefs.recordSymbolUse(this, s); // 排序统计,不立即重排
    }

    private void onSpace() {
        vibrate();
        invalidatePolish();
        if (chinese && composition.length() > 0 && !candidates.isEmpty()) {
            pickCandidate(candidates.get(0));
        } else if (composition.length() > 0) {
            flushComposition(false);
        } else if (setDoubleSpace && !emojiSearchMode && !translateMode.isActive()
                && System.currentTimeMillis() - lastSpaceAtMs < 600) {
            // 双击空格出句号:把上一个空格换成句号(中英跟随)
            String repl = ImeSettings.doubleSpaceReplacement(
                    textBeforeCursor(4), chinese);
            InputConnection ic = getCurrentInputConnection();
            if (repl != null && ic != null) {
                ic.deleteSurroundingText(1, 0);
                ic.commitText(repl, 1);
                lastSpaceAtMs = 0;
            } else {
                commitText(" ");
                lastSpaceAtMs = System.currentTimeMillis();
            }
        } else {
            commitText(" ");
            lastSpaceAtMs = System.currentTimeMillis();
        }
    }

    private void onEnter() {
        vibrate();
        invalidatePolish();
        if (clipSearchMode) {
            if (composition.length() > 0 && !candidates.isEmpty()) {
                pickCandidate(candidates.get(0));
            } else {
                exitClipSearch(); // 回车确认,保留过滤看结果
            }
            return;
        }
        if (emojiSearchMode) {
            if (composition.length() > 0 && !candidates.isEmpty()) {
                pickCandidate(candidates.get(0)); // 组词先选首选进查询串
            } else {
                java.util.List<String> r = EmojiData.search(emojiQuery.toString());
                if (!r.isEmpty()) commitEmojiDirect(r.get(0));
            }
            return;
        }
        if (composition.length() > 0) {
            flushComposition(false);
            return;
        }
        if (translateMode.isActive()) {
            if (translateMode.hasResult()) {
                commitTranslation(); // 回车把译文上屏,留在模式继续下一句
                return;
            }
            if (translateMode.hasSource()) {
                main.removeCallbacks(translateDebounce);
                doTranslateNow(); // 译文还没回来:不等防抖,立即翻
                return;
            }
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
        }
    }

    private void onBackspace() {
        vibrate();
        invalidatePolish();
        if (emojiSearchMode && composition.length() == 0) {
            if (emojiQuery.length() > 0) {
                int end = emojiQuery.length();
                int start = emojiQuery.offsetByCodePoints(end, -1);
                emojiQuery.delete(start, end);
                refreshEmojiSearch();
            }
            return; // 搜索时退格只删查询串,不删输入框文字
        }
        if (clipSearchMode && composition.length() == 0) {
            if (clipQuery.length() > 0) {
                int end = clipQuery.length();
                int start = clipQuery.offsetByCodePoints(end, -1);
                clipQuery.delete(start, end);
                refreshClipSearchField();
                refreshClipboardList();
            } else {
                exitClipSearch(); // 查询空了再退格退出搜索
            }
            return;
        }
        if (composition.length() == 0 && translateMode.isActive()
                && translateMode.backspace()) {
            scheduleTranslate();
            refreshTranslateUi();
            return;
        }
        if (composition.length() > 0) {
            // 删光标前字母;光标在最前不删,也不误删输入框文字
            compCursor = CompositionEdit.backspace(composition, compCursor);
            updateCandidates();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null && !ic.deleteSurroundingText(1, 0)) {
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
        }
    }

    /**
     * 退格长按上下滑:上滑清光标前全部,下滑清光标后全部。
     * 组词时作用于拼音串光标两侧;搜索/翻译清各自缓冲;
     * 空闲清输入框文字(先量长度再删,量不到退大数删除)。
     */
    private void clearAroundCursor(boolean before) {
        vibrate();
        invalidatePolish();
        if (composition.length() > 0) {
            compCursor = before
                    ? CompositionEdit.clearBefore(composition, compCursor)
                    : CompositionEdit.clearAfter(composition, compCursor);
            updateCandidates();
            return;
        }
        if (emojiSearchMode) {
            if (before && emojiQuery.length() > 0) {
                emojiQuery.setLength(0);
                refreshEmojiSearch();
            }
            return;
        }
        if (clipSearchMode) {
            if (before && clipQuery.length() > 0) {
                clipQuery.setLength(0);
                refreshClipSearchField();
                refreshClipboardList();
            }
            return;
        }
        if (translateMode.isActive()) {
            if (before) {
                translateMode.clear();
                scheduleTranslate();
                refreshTranslateUi();
            }
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence around = before
                ? ic.getTextBeforeCursor(100000, 0)
                : ic.getTextAfterCursor(100000, 0);
        int n = around != null ? around.length() : 100000;
        if (n > 0) {
            ic.deleteSurroundingText(before ? n : 0, before ? 0 : n);
        }
    }

    private void toggleLanguage() {
        invalidatePolish();
        flushComposition(false);
        chinese = !chinese;
        buildKeys(); // 符号页不变,浮现标点随中英重映射
        setStatus("");
        updateCandidates();
    }

    private void updateCandidates() {
        if (candidateRow == null) return;
        candidateRow.removeAllViews();
        if (candidateRow2 != null) candidateRow2.removeAllViews();
        candidates = (chinese && engine != null && composition.length() > 0)
                ? engine.candidates(composition.toString(), setCandCount)
                : new ArrayList<>();
        if (composition.length() > 0) {
            refreshCompositionStatus();
        } else if (!recording) {
            compCursor = -1;
            setStatus(""); // 录音状态全在空格气泡里,顶栏不再重复显示
        }
        if (clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE) {
            refreshClipboardChrome(true);
        }
        refreshEmojiChrome();
        // 组词没了展开页自动收回;还在组词就刷新网格(部分上屏继续选)
        if (candExpanded && composition.length() == 0) {
            closePanels();
        } else if (candExpanded) {
            refreshCandGrid();
        }
        if (candExpandBtn != null) {
            // 四宫格常驻:翻译态与语言框并排,组词展开/空闲进功能
            candExpandBtn.setVisibility(View.VISIBLE);
            refreshExpandBtn();
        }
        if (composition.length() == 0) {
            // 无组词:特殊态预览占第二行中段(左侧四键照常);
            // 空闲两行混排短语/表情,不显示剪贴板胶囊、不放标点条
            if (emojiSearchMode) {
                // 下栏是打字候选栏:没组词就空着,不放常用搜索词
            } else if (voiceText != null) {
                // 语音四行紧凑拼齐:上排原文两行,下排优化结果两行;
                // 优化入口是右下四宫格位置的无字图标
                addVoiceRows();
            } else if (TopBarLogic.translateShowsSource(
                    translateMode.isActive(), false)) {
                // 双行可输入:点哪行打哪行,另一行译文,不加高不加栏
                addTranslateRow(0, candidateRow);
                addTranslateRow(1, candidateRow2);
            } else if (!recording) {
                addIdleRow();
            }
            return;
        }
        if (TopBarLogic.emojiSearchShowsCandidates(
                emojiSearchMode, true)) {
            // 表情搜索组词:上栏搜索框不动,下栏一排拼音候选
            // (智能序,首选蓝字下划线在最前,空格选它进查询串;
            // 点候选同样进查询串过滤,不上屏)
            for (int i = 0; i < candidates.size(); i++) {
                candidateRow2.addView(
                        candidateView(candidates.get(i), i == 0));
            }
            return;
        }
        if (TopBarLogic.translateShowsCandidates(
                translateMode.isActive(), true)) {
            // 翻译组词:输入行保留原文不动(同表情搜索上栏搜索框),
            // 另一行一排拼音候选(智能序,首选蓝字下划线在最前,
            // 空格/点选进原文缓冲,不上屏);选完恢复原文/译文双行。
            // 两行全变候选会把原文顶没,打字时看不见在翻什么。
            int inputRow = translateMode.inputRow();
            addTranslateRow(inputRow,
                    inputRow == 0 ? candidateRow : candidateRow2);
            LinearLayout candRow = TopBarLogic.translateCandidateRow(
                    inputRow) == 0 ? candidateRow : candidateRow2;
            for (int i = 0; i < candidates.size(); i++) {
                candRow.addView(
                        candidateView(candidates.get(i), i == 0));
            }
            return;
        }
        // 组词(0.0.27 两排自适应):第一行按热度排(热词+个人
        // 使用次数+上下文;首字母/混打时是整句,空格上首选整句),
        // 第二行按打法分工——全拼精准音、混打精准音段、首字母/
        // 简拼次优整句+首段词(分段选后剩余继续组词),与上排
        // 露面的去重后补位横滑;
        // 展开网格仍是智能候选全量。录音时电平条占第一行中段,
        // 智能行只露首选,候选主要看第二行/展开。
        int[] widths = new int[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            widths[i] = CandidateLayout.estWidthDp(
                    maybeTraditional(candidates.get(i).text), setCandSizeSp);
        }
        int screenDp = (int) (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        int statusDp = 0; // 拼音条横在两排中间替代分隔线,不占候选行宽
        int avail = recording ? 0
                : TopBarLogic.rowContentAvailDp(screenDp, statusDp,
                        translateMode.isActive());
        int firstCount = CandidateLayout.firstRowCount(widths, Math.max(avail, 0));
        List<String> smartShown = new ArrayList<>();
        for (int i = 0; i < firstCount && i < candidates.size(); i++) {
            candidateRow.addView(candidateView(candidates.get(i), i == 0));
            smartShown.add(candidates.get(i).text);
        }
        List<PinyinEngine.Cand> row2 = engine == null
                ? new ArrayList<>()
                : engine.candidatesRow2(composition.toString(),
                        setCandCount + firstCount);
        List<String> defaultTexts = new ArrayList<>();
        for (PinyinEngine.Cand c : row2) defaultTexts.add(c.text);
        int added = 0;
        for (int idx : CandidateLayout.dedupeDefaultIndices(
                smartShown, defaultTexts)) {
            candidateRow2.addView(candidateView(row2.get(idx), false));
            added++;
        }
        if (added == 0) {
            // 第二排全与上排重复或为空时,补上排后续,不空着
            for (int i = firstCount; i < candidates.size(); i++) {
                candidateRow2.addView(candidateView(candidates.get(i), false));
            }
        }
    }

    /** 单个候选(S2):首选蓝字+下划线无底色,其余墨字。 */
    private TextView candidateView(PinyinEngine.Cand cand, boolean first) {
        TextView t = new TextView(this);
        t.setText(maybeTraditional(cand.text));
        t.setTextSize(setCandSizeSp);
        styleSelectedText(t, first, BLUE_DEEP, INK,
                first ? FUNC_PRESSED : TINT);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setPadding(dp(CandidateLayout.CAND_PAD_DP), 0,
                dp(CandidateLayout.CAND_PAD_DP), 0);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(Theme.CAND_TOUCH_H_DP));
        cp.setMargins(dp(CandidateLayout.CAND_MARGIN_DP), 0,
                dp(CandidateLayout.CAND_MARGIN_DP), 0);
        t.setLayoutParams(cp);
        t.setOnClickListener(v -> pickCandidate(cand));
        return t;
    }

    /**
     * 空闲两行(0.0.34 后):默认不显示剪贴板胶囊;第一排全部
     * 常用短语横滑(默认 12 句,设置可改),第二排表情横滑
     * (最近优先+常用补齐共 20 个)。两排都是横滑容器,放不下
     * 的滑动看,不截断。密码框空闲同样不显示。组词时不走这里。
     */
    private void addIdleRow() {
        if (candidateRow2 == null || isPasswordField()) return;
        List<String> phrases = Prefs.phrases(this);
        for (String phrase : phrases) {
            TextView t = new TextView(this);
            t.setText(phrase);
            t.setTextSize(14);
            t.setTextColor(INK);
            t.setSingleLine(true);
            t.setIncludeFontPadding(false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(CandidateLayout.CAND_PAD_DP), 0,
                    dp(CandidateLayout.CAND_PAD_DP), 0);
            t.setBackground(pressBg(0x00000000, TINT, 10));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            pp.setMargins(dp(1), 0, dp(1), 0);
            t.setLayoutParams(pp);
            t.setOnClickListener(v -> {
                vibrate();
                commitText(maybeTraditional(phrase));
            });
            candidateRow.addView(t);
        }
        List<String> recent = Prefs.recentEmoji(this);
        List<String> items = new ArrayList<>();
        if (!recent.isEmpty()) {
            items.addAll(recent.subList(0,
                    Math.min(TopBarLogic.IDLE_EMOJI_COUNT, recent.size())));
        }
        for (String e : EmojiData.COMMON.split(" ")) {
            if (items.size() >= TopBarLogic.IDLE_EMOJI_COUNT) break;
            if (!e.isEmpty() && !items.contains(e)) items.add(e);
        }
        for (String e : items) {
            TextView t = new TextView(this);
            t.setText(e);
            t.setTextSize(19);
            t.setGravity(Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setBackground(pressBg(0x00000000, TINT, 10));
            t.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(TopBarLogic.IDLE_EMOJI_W_DP), dp(Theme.CAND_TOUCH_H_DP)));
            t.setOnClickListener(v -> {
                vibrate();
                commitText(e);
                Prefs.recordEmojiUse(this, e);
                updateCandidates();
            });
            candidateRow2.addView(t);
        }
    }

    // ----- 候选展开页:键盘区网格看全部候选(0.0.24 含生僻全表) -----

    private LinearLayout buildCandPanel() {
        LinearLayout panel = panelBase();
        candGrid = new CandGridView();
        panel.addView(candGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return panel;
    }

    /** 单字全表懒加载:展开页首次打开才读 chars.txt,不拖启动。 */
    private void ensureCharsLoaded() {
        if (engine == null || engine.charsLoaded() || charsLoading) return;
        charsLoading = true;
        final PinyinEngine e = engine;
        new Thread(() -> {
            try {
                e.loadChars(getAssets().open("chars.txt"));
            } catch (Throwable t) {
                CrashLog.write(this, "chars-load", t);
            }
            charsLoading = false;
            main.post(() -> {
                if (candExpanded) refreshCandGrid();
            });
        }, "chars-load").start();
    }

    /**
     * 展开网格:智能候选 + 单字全表(常用靠前生僻垫后,不截断
     * 滚动到底);长串组词含首段音节全表,选字后剩余继续组词。
     * 自绘只画可见行,yi 这类上千字也不卡。
     */
    private void refreshCandGrid() {
        if (candGrid == null) return;
        ensureCharsLoaded();
        List<PinyinEngine.Cand> all = (engine != null
                && composition.length() > 0)
                ? engine.expandedCandidates(composition.toString())
                : candidates;
        candGrid.setCandidates(all);
    }

    /** 作废语音双行与在途优化(继续打字、切框、收键盘时调)。原文已上屏,清掉不丢字。 */
    private void invalidatePolish() {
        boolean had = polishBusy || polishPreview != null
                || voiceText != null || voiceNotice != null;
        polishTracker.invalidate();
        polishBusy = false;
        polishPreview = null;
        voiceText = null;
        voiceNotice = null;
        voiceNoticeSettings = false;
        if (had && candidateRow != null && composition.length() == 0
                && !recording) {
            updateCandidates();
        }
    }

    /**
     * 语音四行:上排识别原文占两行文字(无 ×,继续打字/切框自动
     * 收起),下排优化结果占两行文字,四行紧凑拼进现有顶栏高度
     * 不加高,长句两行装下不截断。优化入口不在行内:右下四宫格
     * 位置在语音态变无字优化图标,点它才走云端,结果填下排,点
     * 下排文字替换上屏(核对光标前还是原文才换);没开/没填 Key
     * 时下排给提示、再点该图标去设置。
     */
    /**
     * 右下四宫格四态(小图标位置各异,其余三格空心方框):
     * 普通=左上实心,表情/符号/剪贴板=右上半圆弧回退,
     * 组词=左下向下箭头展开候选;
     * 语音结果态=无字优化图标;其余=普通四宫格。
     */
    private void refreshExpandBtn() {
        if (candExpandIcon == null || candExpandBtn == null) return;
        boolean voice = voiceText != null && composition.length() == 0
                && !translateMode.isActive();
        boolean back = emojiSearchMode || (emojiPanel != null
                && emojiPanel.getVisibility() == View.VISIBLE)
                || (symbolPanel != null
                && symbolPanel.getVisibility() == View.VISIBLE)
                || (clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE)
                || (funcPanel != null
                && funcPanel.getVisibility() == View.VISIBLE
                && funcClipboardContext);
        boolean expand = composition.length() > 0 && !clipSearchMode;
        int type = voice ? IconView.MENU_VOICE
                : back ? IconView.MENU_BACK
                : expand ? IconView.MENU_EXPAND : IconView.MENU;
        candExpandIcon.setType(type);
        candExpandIcon.setColor(voice
                ? (polishBusy ? MUTED : BLUE_DEEP) : Theme.ICON);
        candExpandBtn.setContentDescription(voice
                ? (voiceNoticeSettings && !polishBusy && polishPreview == null
                        ? "去设置开启云端优化" : "用云端 API 优化这段话")
                : back ? "返回"
                : expand ? "展开全部候选" : "更多");
    }

    private void addVoiceRows() {
        int screenDp = (int) (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        int avail = TopBarLogic.rowContentAvailDp(screenDp, 0);
        // 上排:原文
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView orig = new TextView(this);
        orig.setText(voiceText);
        orig.setTextColor(INK);
        orig.setTextSize(14.5f);
        orig.setMaxLines(2);
        orig.setLineSpacing(dp(1), 1f);
        orig.setEllipsize(android.text.TextUtils.TruncateAt.END);
        orig.setIncludeFontPadding(false);
        orig.setGravity(Gravity.CENTER_VERTICAL);
        orig.setPadding(dp(10), 0, dp(2), 0);
        orig.setContentDescription("语音识别原文,已上屏");
        top.addView(orig, new LinearLayout.LayoutParams(0, dp(42), 1f));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                dp(Math.max(60, avail)), dp(42));
        tp.setMargins(dp(2), 0, dp(2), 0);
        candidateRow.addView(top, tp);
        // 下排:优化结果整行(优化入口在右下图标位)
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        TextView result = new TextView(this);
        result.setMaxLines(2);
        result.setLineSpacing(dp(1), 1f);
        result.setEllipsize(android.text.TextUtils.TruncateAt.END);
        result.setIncludeFontPadding(false);
        result.setGravity(Gravity.CENTER_VERTICAL);
        result.setPadding(dp(10), 0, dp(6), 0);
        if (polishBusy) {
            result.setText("优化中…");
            result.setTextColor(MUTED);
            result.setTextSize(14);
        } else if (polishPreview != null) {
            result.setText(polishPreview);
            result.setTextColor(BLUE_DEEP);
            result.setTextSize(14.5f);
            result.setTypeface(Typeface.create("sans-serif-medium",
                    Typeface.NORMAL));
            result.setBackground(pressBg(0x00000000, TINT, 10)); // 无底,蓝字示意可点替换
            result.setContentDescription("优化结果,点按替换上屏");
            result.setOnClickListener(v -> applyPolish());
        } else if (voiceNotice != null) {
            result.setText(voiceNotice);
            result.setTextColor(voiceNoticeSettings ? 0xFFC93B3B : MUTED);
            result.setTextSize(13.5f);
        } else {
            result.setText("点右下图标优化,结果显示在这里");
            result.setTextColor(MUTED);
            result.setTextSize(13.5f);
        }
        bottom.addView(result, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                dp(Math.max(60, avail)), dp(34));
        bp.setMargins(dp(2), 0, dp(2), 0);
        candidateRow2.addView(bottom, bp);
    }

    /** 点右下优化图标:没开/没填 Key 先在下排提示去设置,不直接发请求。 */
    private void onOptimizeClicked() {
        if (voiceText == null || polishBusy) return;
        if (!Prefs.polishOn(this)) {
            voiceNotice = "云端优化未开启";
            voiceNoticeSettings = true;
            polishPreview = null;
            updateCandidates();
            return;
        }
        String key = Prefs.polishKey(this);
        if (key == null || key.trim().isEmpty()) {
            voiceNotice = "还没填 API Key";
            voiceNoticeSettings = true;
            polishPreview = null;
            updateCandidates();
            return;
        }
        startPolish(voiceText);
    }

    /** 点下排优化文字:核对光标前还是原文,是才删原文换优化结果上屏。 */
    private void applyPolish() {
        vibrate();
        String original = voiceText;
        String corrected = polishPreview;
        polishTracker.invalidate();
        polishBusy = false;
        polishPreview = null;
        InputConnection ic = getCurrentInputConnection();
        String before = original == null || original.isEmpty() ? null
                : textBeforeCursor(original.length());
        if (ic != null && corrected != null && original != null
                && original.equals(before)) {
            ic.deleteSurroundingText(original.length(), 0);
            ic.commitText(corrected, 1);
            // 上排换成优化文,下排报已上屏,双行留着可再优化
            voiceText = corrected;
            voiceNotice = "已替换上屏";
            voiceNoticeSettings = false;
        } else {
            voiceNotice = "原文已变,未替换";
            voiceNoticeSettings = false;
        }
        updateCandidates();
    }

    /**
     * 点优化后发云端:下排「优化中…」,回来结果填下排点按替换;
     * 用户已继续打字/切框(version 作废)旧结果丢弃;失败下排报
     * 原因、原文保留,可再点图标重试。
     */
    private void startPolish(String original) {
        final int version = polishTracker.begin(original);
        polishBusy = true;
        polishPreview = null;
        voiceNotice = null;
        voiceNoticeSettings = false;
        updateCandidates();
        final String base = Prefs.polishBase(this);
        final String model = Prefs.polishModel(this);
        final String key = Prefs.polishKey(this);
        final String prompt = Prefs.polishPrompt(this);
        new Thread(() -> {
            try {
                String corrected = maybeTraditional(
                        VoicePolish.correct(base, model, key, prompt, original));
                main.post(() -> {
                    if (!polishTracker.isCurrent(version)) return; // 旧结果丢弃
                    polishBusy = false;
                    if (corrected.equals(original)) {
                        voiceNotice = "无需优化,原文已很好";
                    } else {
                        polishPreview = corrected;
                    }
                    updateCandidates();
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (!polishTracker.isCurrent(version)) return;
                    polishBusy = false;
                    polishPreview = null;
                    voiceNotice = "优化失败,已保留原文";
                    voiceNoticeSettings = false;
                    updateCandidates();
                });
            }
        }, "voice-polish").start();
    }

    /**
     * 组词拼音串渲染:从最左边起横在两排中间替代分隔线,
     * 条长随拼音长度伸缩;淡蓝字母,光标以黄色竖线落在
     * 字母之间,长串按整宽开窗保证光标
     * 可见。点选定位靠 compWindowStart + 字宽测量换算。
     */
    private void refreshCompositionStatus() {
        if (statusView == null) return;
        int len = composition.length();
        int cursor = CompositionEdit.effective(compCursor, len);
        compWindowChars = compMaxChars();
        compWindowStart = CompositionEdit.windowStart(len, compCursor,
                compWindowChars);
        int end = Math.min(len, compWindowStart + compWindowChars);
        String shown = composition.substring(compWindowStart, end);
        int caretAt = cursor - compWindowStart;
        SpannableString text = new SpannableString(
                shown.substring(0, caretAt) + "|" + shown.substring(caretAt));
        // 拼音淡蓝、光标黄竖线,两色拉开不糊在一起
        text.setSpan(new ForegroundColorSpan(COMP_INK), 0, text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(COMP_CURSOR), caretAt, caretAt + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new StyleSpan(Typeface.BOLD), caretAt, caretAt + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        statusView.setTextColor(COMP_INK);
        statusView.setText(text);
        // 条长自适应:只占拼音实宽(+左右 padding),短串线短、
        // 长串线长,没占到的分隔线照常露;上限整宽
        ViewGroup.LayoutParams lp = statusView.getLayoutParams();
        if (lp != null) {
            int want = (int) Math.ceil(statusView.getPaint()
                    .measureText(text.toString()))
                    + statusView.getPaddingLeft()
                    + statusView.getPaddingRight();
            View parent = (View) statusView.getParent();
            if (parent != null && parent.getWidth() > 0) {
                want = Math.min(want, parent.getWidth());
            }
            if (lp.width != want) {
                lp.width = want;
                statusView.setLayoutParams(lp);
            }
        }
        boolean clipOpen = clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE;
        statusView.setVisibility(clipOpen ? View.GONE : View.VISIBLE);
    }

    /** 整宽拼音条一窗能放几个字母:按实宽/字宽算,未布局时估。 */
    private int compMaxChars() {
        Paint paint = statusView.getPaint();
        float charPx = paint.measureText("m") * 0.92f;
        // 条宽随拼音伸缩,不能拿自身宽算窗口;用父容器整宽
        View parent = (View) statusView.getParent();
        int avail = (parent != null ? parent.getWidth() : 0)
                - statusView.getPaddingLeft() - statusView.getPaddingRight()
                - (int) paint.measureText("|");
        if (avail <= 0) { // 首帧未布局:拼音条可横贯整宽,屏宽减边距估
            float density = getResources().getDisplayMetrics().density;
            int screenDp = (int) (getResources().getDisplayMetrics()
                    .widthPixels / density);
            avail = (int) ((screenDp - 10) * density);
        }
        return CompositionEdit.maxCharsForWidth(avail, charPx);
    }

    /** 点拼音串:x 换算到最近字母间隙,光标落位(可拖动)。 */
    private void placeCompCursor(float x) {
        if (statusView == null || composition.length() == 0) return;
        int len = composition.length();
        int end = Math.min(len, compWindowStart + compWindowChars);
        String shown = composition.substring(compWindowStart, end);
        // 渲染串含光标竖线,测量时按无竖线字宽算间隙位置;
        // 拼音条从最左边起,左缘=paddingLeft
        Paint paint = statusView.getPaint();
        float left = statusView.getPaddingLeft();
        float[] gaps = new float[shown.length() + 1];
        int caretAt = CompositionEdit.effective(compCursor, len)
                - compWindowStart;
        for (int i = 0; i <= shown.length(); i++) {
            gaps[i] = left + paint.measureText(shown.substring(0, i))
                    + (i > caretAt ? paint.measureText("|") : 0);
        }
        int gap = CompositionEdit.nearestGap(gaps, x);
        int next = compWindowStart + gap;
        if (next != CompositionEdit.effective(compCursor, len)) {
            vibrate();
        }
        compCursor = next;
        refreshCompositionStatus();
    }

    /**
     * 键盘区左右滑移光标(像空格滑移,滑多少移多少格):
     * 组词时移拼音串光标;空闲时移输入框文字光标(方向键)。
     * 翻译/搜索无组词时不移,免得光标跑到输入框里。
     */
    private void moveCursorBy(int delta) {
        if (delta == 0) return;
        if (composition.length() > 0) {
            int next = CompositionEdit.moveBy(compCursor, delta,
                    composition.length());
            if (next != CompositionEdit.effective(compCursor,
                    composition.length())) {
                compCursor = next;
                vibrate();
                refreshCompositionStatus();
            }
            return;
        }
        if (translateMode.isActive() || emojiSearchMode || clipSearchMode
                || recording) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int code = delta < 0
                ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
        for (int i = 0; i < Math.abs(delta); i++) {
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        }
        vibrate();
    }

    private void setStatus(String s) {
        if (statusView == null) return;
        statusView.setTextColor(MUTED);
        statusView.setText(s);
        // 状态短句条宽随文本自适应,不留组词时的长条
        ViewGroup.LayoutParams lp = statusView.getLayoutParams();
        if (lp != null && lp.width != ViewGroup.LayoutParams.WRAP_CONTENT) {
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            statusView.setLayoutParams(lp);
        }
        // 空状态不占位,候选/短语贴左分割线左对齐;
        // 剪贴板打开时第一行是页签,状态不露面(关掉后按文本恢复)
        boolean clipOpen = clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE;
        statusView.setVisibility(s == null || s.isEmpty() || clipOpen
                ? View.GONE : View.VISIBLE);
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    // ---------- 语音 ----------

    /** 空格键:短按=空格/选首选;长按约300ms开始录音,松手识别,上滑松手取消。 */
    private void onSpaceKey(int gesture) {
        switch (gesture) {
            case 0: onSpace(); break;
            case 3: startVoiceFromSpace(); break;
            case 4: stopRecording(true); break;
            case 5: cancelRecording(); break;
            case 6: setRecordCancelArmed(true); break;
            case 7: setRecordCancelArmed(false); break;
            default: break;
        }
    }

    private void startVoiceFromSpace() {
        if (recording) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "先在设置里给麦克风权限", Toast.LENGTH_LONG).show();
            openSettings();
            return;
        }
        if (!voice.modelReady()) {
            Toast.makeText(this, "语音模型还没下载,去设置里下载",
                    Toast.LENGTH_LONG).show();
            openSettings();
            return;
        }
        flushComposition(true);
        invalidatePolish();
        startRecording();
    }

    private void startRecording() {
        int minBuf = AudioRecord.getMinBufferSize(16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        // VOICE_RECOGNITION 是为语音识别调的音源(少一道 OEM 降噪/增益泵动),
        // 开源 ASR 应用通行选择;开不了再退回 MIC。
        AudioRecord recorder = openRecorder(MediaRecorder.AudioSource.VOICE_RECOGNITION, minBuf);
        if (recorder == null) {
            recorder = openRecorder(MediaRecorder.AudioSource.MIC, minBuf);
        }
        if (recorder == null) {
            showVoiceErrorBubble("麦克风打不开", "可能被别的 App 占用");
            return;
        }
        final AudioRecord rec = recorder;
        recording = true;
        voiceErrorToken++;
        recordLen = 0;
        recordLevelDb = -60;
        recordMaxPeak = 0;
        recordError = false;
        recordStartMs = System.currentTimeMillis();
        recordCancelArmed = false;
        vibrate();
        updateCandidates(); // 录音态第二行清空,不留最近表情
        refreshRecordUi();
        main.postDelayed(recordTicker, 100);
        recordThread = new Thread(() -> {
            try {
                rec.startRecording();
                if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                    recordError = true; // 被占用时可能初始化成功但录不起来
                }
                short[] buf = new short[800]; // 50ms 一读,电平显示跟手
                while (recording) {
                    int n = rec.read(buf, 0, buf.length);
                    if (n > 0) {
                        double peak = 0, sum = 0;
                        for (int i = 0; i < n; i++) {
                            double v = buf[i] / 32768.0;
                            peak = Math.max(peak, Math.abs(v));
                            sum += v * v;
                        }
                        recordMaxPeak = Math.max(recordMaxPeak, peak);
                        double rms = Math.sqrt(sum / n);
                        recordLevelDb = rms > 1e-6 ? 20 * Math.log10(rms) : -60;
                        // 读到的这一块是松手前录的,照收;旧版在这里丢弃,
                        // 等于每句尾巴少最多 50ms,尾字容易被切
                        synchronized (recordBuf) {
                            int copy = Math.min(n, recordBuf.length - recordLen);
                            if (copy > 0) {
                                System.arraycopy(buf, 0, recordBuf, recordLen, copy);
                                recordLen += copy;
                            }
                        }
                    } else if (n < 0) {
                        recordError = true;
                        break;
                    }
                }
            } catch (Throwable e) {
                recordError = true;
                CrashLog.write(this, "voice-record", e);
            } finally {
                try {
                    rec.stop();
                } catch (Throwable ignored) {
                }
                rec.release();
            }
        }, "voice-record");
        recordThread.start();
    }

    /** 16k 单声道 PCM16 开录音器;失败返回 null。缓冲至少 1 秒防溢出丢采样。 */
    private AudioRecord openRecorder(int source, int minBuf) {
        try {
            AudioRecord r = new AudioRecord(source, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBuf, 32000));
            if (r.getState() != AudioRecord.STATE_INITIALIZED) {
                r.release();
                return null;
            }
            return r;
        } catch (Throwable e) {
            CrashLog.write(this, "voice-record-init", e);
            return null;
        }
    }

    private final Runnable recordTicker = new Runnable() {
        @Override
        public void run() {
            if (!recording || tailCapture) return;
            refreshRecordUi();
            main.postDelayed(this, 100);
        }
    };

    private void setRecordCancelArmed(boolean armed) {
        if (!recording || recordCancelArmed == armed) return;
        recordCancelArmed = armed;
        refreshRecordUi();
    }

    /**
     * 录音状态只在空格上方气泡里显示(正在听时长/电平/上滑取消
     * 一处收拢),顶栏和空格键面不再各显示一份;滑到取消区气泡
     * 变红「松手取消录音」。
     */
    private void refreshRecordUi() {
        if (!recording) return;
        float sec = (System.currentTimeMillis() - recordStartMs) / 1000f;
        double level = Math.max(0, Math.min(1, (recordLevelDb + 55) / 50.0));
        setStatus("");
        if (spaceKey != null) {
            spaceKey.active = true;
            spaceKey.recordAlert = recordCancelArmed;
            spaceKey.invalidate();
        }
        if (recordBubble == null) return;
        if (recordCancelArmed) {
            recordBubble.title = "松手取消录音";
            recordBubble.hint = "滑回空格继续录";
            recordBubble.alert = true;
        } else if (sec > 1.2f && recordMaxPeak < 0.003) {
            // 按了半天电平纹丝不动:麦克风多半被别的 App 占着,明说别装听
            recordBubble.title = "没收到声音";
            recordBubble.hint = "检查麦克风占用";
            recordBubble.alert = false;
        } else {
            recordBubble.title = String.format(java.util.Locale.CHINA,
                    "正在听 %.1fs", sec);
            recordBubble.hint = "上滑取消";
            recordBubble.alert = false;
        }
        recordBubble.level = level;
        positionRecordBubble();
        recordBubble.setVisibility(View.VISIBLE);
        syncSpaceBubbleColor();
        recordBubble.invalidate();
    }

    /**
     * 气泡状态色衍生到空格:液桥本是一体,气泡什么底色空格就
     * 什么底色(正常/识别中白、取消/错误浅红);气泡收起清掉,
     * 空格恢复白键。以后气泡新增状态色也走这里,不各写一份。
     */
    private void syncSpaceBubbleColor() {
        if (spaceKey == null) return;
        spaceKey.bubbleColor = recordBubble != null
                && recordBubble.getVisibility() == View.VISIBLE
                ? recordBubble.fillColor() : 0;
        spaceKey.recordAlert = recordBubble != null
                && recordBubble.getVisibility() == View.VISIBLE
                && recordBubble.alert;
        spaceKey.invalidate();
    }

    private void hideRecordBubble() {
        if (recordBubble != null) recordBubble.setVisibility(View.GONE);
        syncSpaceBubbleColor();
    }

    /** 气泡锚在空格键上方:连接颈中心对准空格中心,随空格实际坐标走。 */
    private void positionRecordBubble() {
        if (recordBubble == null || spaceKey == null || stackView == null) {
            return;
        }
        int bw = dp(252), bh = dp(106); // 泡身68+连接颈38
        int left = dp(8), top = dp(8);
        float tailX = bw / 2f;
        if (spaceKey.getWidth() > 0 && stackView.getWidth() > 0) {
            int[] sp = new int[2];
            int[] st = new int[2];
            spaceKey.getLocationInWindow(sp);
            stackView.getLocationInWindow(st);
            int spaceLeft = sp[0] - st[0];
            int spaceTop = sp[1] - st[1];
            int spaceCx = spaceLeft + spaceKey.getWidth() / 2;
            left = Math.max(dp(8), Math.min(
                    stackView.getWidth() - bw - dp(8), spaceCx - bw / 2));
            // 泡身抬高到空格上方26dp,连接颈下端没入空格键面12dp连成一体
            top = Math.max(dp(4), spaceTop - bh + dp(12));
            tailX = spaceCx - left;
            recordBubble.spaceHalfW = spaceKey.getWidth() / 2f;
            recordBubble.spaceH = spaceKey.getHeight();
        }
        recordBubble.tailX = tailX;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(bw, bh);
        lp.leftMargin = left;
        lp.topMargin = top;
        recordBubble.setLayoutParams(lp);
    }

    /** 松手后气泡切「识别中…」,结果出来再收起,不闪回顶栏提示。 */
    private void showRecognizingBubble() {
        if (recordBubble == null) return;
        recordBubble.title = "识别中…";
        recordBubble.hint = "";
        recordBubble.level = -1;
        recordBubble.alert = false;
        positionRecordBubble();
        recordBubble.setVisibility(View.VISIBLE);
        syncSpaceBubbleColor();
        recordBubble.invalidate();
    }

    /**
     * 真错误也显示在空格气泡里,不占顶栏:语音已移到空格,
     * 状态/错误都跟空格走。约 2.6 秒自动收起;期间开始新
     * 录音则代次变化,旧定时器不会误收录音气泡。
     */
    private void showVoiceErrorBubble(String title, String hint) {
        setStatus("");
        if (recordBubble == null) return;
        final int token = ++voiceErrorToken;
        recordBubble.title = title;
        recordBubble.hint = hint == null ? "" : hint;
        recordBubble.level = -1;
        recordBubble.alert = true;
        positionRecordBubble();
        recordBubble.setVisibility(View.VISIBLE);
        syncSpaceBubbleColor(); // 错误浅红衍生到空格,液桥一体
        recordBubble.invalidate();
        main.postDelayed(() -> {
            if (token == voiceErrorToken && !recording) {
                hideRecordBubble(); // 收起恢复白键
            }
        }, 2600);
    }

    private void clearRecordUi() {
        main.removeCallbacks(recordTicker);
        recordCancelArmed = false;
        hideRecordBubble();
        if (spaceKey != null) {
            spaceKey.active = false;
            spaceKey.recordAlert = false;
            spaceKey.invalidate();
        }
    }

    private void cancelRecording() {
        if (!recording) return;
        stopRecording(false);
        setStatus(""); // 取消不提示,顶栏保持原样
    }

    private void stopRecording(boolean transcribe) {
        if (!recording) return;
        // 松手多录 300ms 收字尾:人说话和松手几乎同时,立刻停会切尾字。
        // 界面先切「识别中」,录音线程继续收尾巴,到点再真停。
        if (transcribe && !tailCapture
                && System.currentTimeMillis() - recordStartMs >= 500) {
            tailCapture = true;
            main.removeCallbacks(recordTicker);
            showRecognizingBubble();
            main.postDelayed(() -> {
                tailCapture = false;
                doStopRecording(true);
            }, 300);
            return;
        }
        doStopRecording(transcribe);
    }

    private void doStopRecording(boolean transcribe) {
        if (!recording) return;
        recording = false;
        long heldMs = System.currentTimeMillis() - recordStartMs;
        Thread t = recordThread;
        recordThread = null;
        if (!transcribe) {
            clearRecordUi();
            updateCandidates();
            setStatus("");
            return;
        }
        if (heldMs < 500) {
            clearRecordUi();
            updateCandidates();
            setStatus(""); // 太短不提示,顶栏保持原样
            return;
        }
        main.removeCallbacks(recordTicker);
        if (spaceKey != null) {
            spaceKey.active = false;
            spaceKey.invalidate();
        }
        showRecognizingBubble();
        updateCandidates();
        // 表情搜索/密码框不加本地标点(搜索词/口令加句号只会碍事)
        final boolean punctOk = !emojiSearchMode && !isPasswordField()
                && VoiceTier.needsLocalPunct(voice.effectiveTier());
        new Thread(() -> {
            try {
                if (t != null) t.join(3000);
                float[] samples;
                synchronized (recordBuf) {
                    samples = new float[recordLen];
                    for (int i = 0; i < recordLen; i++) samples[i] = recordBuf[i] / 32768f;
                }
                if (samples.length < 8000) { // 不足 0.5 秒不识别
                    main.post(() -> {
                        clearRecordUi();
                        if (recordError) {
                            showVoiceErrorBubble("麦克风被占用或没声音",
                                    "检查别的 App 是否在录音");
                        } else {
                            setStatus("");
                        }
                    });
                    return;
                }
                // 先 VAD:Silero 切段优先,没下/失败退能量 VAD 裁静音
                // (原样电平,不放大);没语音就不送识别,
                // 免得 Paraformer 对底噪幻听出「没有没有…」
                VoiceVad.Result vad = voice.processVad(samples);
                if (vad.reject != VoiceVad.Reject.NONE) {
                    boolean micSilent =
                            vad.reject == VoiceVad.Reject.MIC_SILENT;
                    main.post(() -> {
                        clearRecordUi();
                        if (micSilent) {
                            showVoiceErrorBubble("麦克风被占用或没声音",
                                    "检查别的 App 是否在录音");
                        } else {
                            setStatus(""); // 太短/没听清不提示
                        }
                    });
                    return;
                }
                String raw = voice.transcribe(vad.samples);
                if (VoiceVad.isHallucination(raw, vad)) {
                    main.post(() -> {
                        clearRecordUi();
                        setStatus(""); // 没听清不提示
                    });
                    return;
                }
                // 领域热词后纠错(Paraformer 不支持模型热词,只能文字层纠)
                raw = VoiceCorrect.correct(raw, engine);
                // 本地标点加在原文上(模型没下/已带标点则原样);
                // 云端优化在四行区拿带标点的原文继续,不冲突
                if (punctOk) raw = VoicePunct.add(this, raw);
                String text = maybeTraditional(raw);
                main.post(() -> {
                    clearRecordUi();
                    if (text.isEmpty()) {
                        setStatus(""); // 没听清不提示
                    } else if (emojiSearchMode || translateMode.isActive()
                            || isPasswordField()) {
                        // 表情搜索/翻译/密码框:照旧直接进查询串/原文
                        // 缓冲/输入框,不出语音四行、不走云端优化
                        commitText(text);
                        setStatus("");
                    } else {
                        // 原文直接上屏并显示上排(两行),下排留给
                        // 优化结果,点右下图标才走云端
                        InputConnection ic = getCurrentInputConnection();
                        if (ic != null) ic.commitText(text, 1);
                        voiceText = text;
                        polishPreview = null;
                        polishBusy = false;
                        voiceNotice = null;
                        voiceNoticeSettings = false;
                        setStatus("");
                        updateCandidates();
                    }
                });
            } catch (Throwable e) {
                CrashLog.write(this, "voice-asr", e);
                String msg = e.getMessage();
                String detail = msg == null ? e.toString() : msg;
                if (detail.length() > 22) {
                    detail = detail.substring(0, 22) + "…";
                }
                final String hint = detail;
                main.post(() -> {
                    clearRecordUi();
                    showVoiceErrorBubble("识别失败", hint);
                });
            }
        }, "voice-asr").start();
    }

    // ---------- 键 ----------

    interface OnKey {
        void onKey(String id, int gesture);
    }

    /** 电平条:8 格圆角小条,填充格数随电平;顶栏与空格键共用,不压文字。 */
    private void drawLevelBar(Canvas canvas, float cx, float cy, float width,
                              double level, boolean alert) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int segs = 8;
        float gap = dp(3);
        float segW = (width - gap * (segs - 1)) / segs;
        float segH = dp(5);
        int filled = (int) Math.round(level * segs);
        float x = cx - width / 2f;
        for (int i = 0; i < segs; i++) {
            paint.setColor(i < filled
                    ? (alert ? 0xFFC93B3B : BLUE)
                    : (alert ? 0xFFF0CFCF : FUNC));
            canvas.drawRoundRect(new RectF(x, cy - segH / 2f,
                    x + segW, cy + segH / 2f), segH / 2f, segH / 2f, paint);
            x += segW + gap;
        }
    }

    /** 顶栏录音电平条 View:独立区域绘制,与状态/时长文字分开排。 */
    /**
     * 表情自绘网格(0.0.22 滚动优化):旧版六百多个 TextView 全量挂
     * ScrollView,每格一个 StateListDrawable,滑动时彩色 emoji 反复
     * 塑形绘制+类目栏重建,真机卡手。新版只画可见行,emoji 首次
     * 露面渲染成位图缓存之后贴图,滚动走 OverScroller 惯性,
     * 类目变化才回调(栏只改颜色)。颜文字直接画字不缓存。
     */
    /**
     * 候选展开自绘网格(0.0.24):按估算宽打包成行,只画可见行,
     * 惯性滚动;全表上千候选不建上千个 View。细格子描边分隔,
     * 首选蓝字+下划线无底色(S2)。
     */
    class CandGridView extends View {
        private List<PinyinEngine.Cand> items = new ArrayList<>();
        private final List<int[]> rows = new ArrayList<>(); // {start,count}
        private int[] widthsDp = new int[0];
        private int totalH;
        private int scrollY;
        private int pressedIdx = -1;
        private final OverScroller scroller = new OverScroller(ImeService.this);
        private VelocityTracker velocity;
        private float downY, lastY;
        private boolean dragging;
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CandGridView() {
            super(ImeService.this);
            textPaint.setTextAlign(Paint.Align.CENTER);
            cellPaint.setColor(0xFFF8FBFE);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setColor(LINE);
            selPaint.setColor(BLUE_DEEP);
            selPaint.setStrokeCap(Paint.Cap.ROUND);
            setWillNotDraw(false);
        }

        void setCandidates(List<PinyinEngine.Cand> list) {
            items = list == null ? new ArrayList<>() : list;
            int screenDp = (int) (getResources().getDisplayMetrics()
                    .widthPixels / getResources().getDisplayMetrics().density);
            int avail = screenDp - 12;
            widthsDp = new int[items.size()];
            for (int i = 0; i < items.size(); i++) {
                widthsDp[i] = CandidateLayout.estWidthDp(
                        maybeTraditional(items.get(i).text), setCandSizeSp) + 6;
            }
            rows.clear();
            int i = 0;
            while (i < items.size()) {
                int n = CandidateLayout.gridRowCount(widthsDp, i, avail);
                if (n <= 0) n = 1;
                rows.add(new int[]{i, n});
                i += n;
            }
            totalH = dp(6) + rows.size() * dp(46) + dp(6);
            scrollY = clampScroll(scrollY);
            invalidate();
        }

        private int maxScroll() {
            return Math.max(0, totalH - getHeight());
        }

        private int clampScroll(int y) {
            return Math.max(0, Math.min(maxScroll(), y));
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            scrollY = clampScroll(scrollY);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scaled = getResources().getDisplayMetrics().scaledDensity;
            textPaint.setTextSize(setCandSizeSp * scaled);
            linePaint.setStrokeWidth(Math.max(1f,
                    getResources().getDisplayMetrics().density * 0.75f));
            int height = getHeight();
            int rowH = dp(46), cellH = dp(42);
            int firstRow = Math.max(0, (scrollY - dp(6)) / rowH);
            for (int r = firstRow; r < rows.size(); r++) {
                int rowTop = dp(6) + r * rowH - scrollY;
                if (rowTop > height) break;
                if (rowTop + cellH < 0) continue;
                int[] row = rows.get(r);
                float x = dp(6);
                for (int j = 0; j < row[1]; j++) {
                    int idx = row[0] + j;
                    float w = dp(widthsDp[idx]) - dp(4);
                    RectF rect = new RectF(x + dp(2), rowTop + dp(2),
                            x + dp(2) + w, rowTop + dp(2) + cellH);
                    cellPaint.setColor(idx == pressedIdx ? FUNC_PRESSED
                            : 0xFFF8FBFE);
                    canvas.drawRoundRect(rect, dp(8), dp(8), cellPaint);
                    canvas.drawRoundRect(rect, dp(8), dp(8), linePaint);
                    textPaint.setColor(idx == 0 ? BLUE_DEEP : INK);
                    Paint.FontMetrics fm = textPaint.getFontMetrics();
                    String label = maybeTraditional(items.get(idx).text);
                    canvas.drawText(label, rect.centerX(),
                            rect.centerY() - (fm.ascent + fm.descent) / 2f,
                            textPaint);
                    if (idx == 0) { // 首选下划线,宽随字宽钳在格内
                        float lw = Math.min(textPaint.measureText(label),
                                rect.width() - dp(16));
                        selPaint.setStrokeWidth(Math.max(1f, dp(2)));
                        float ly = rect.centerY() + dp(11);
                        canvas.drawLine(rect.centerX() - lw / 2f, ly,
                                rect.centerX() + lw / 2f, ly, selPaint);
                    }
                    x += dp(widthsDp[idx]);
                }
            }
        }

        private int cellAt(float x, float y) {
            int contentY = (int) y + scrollY - dp(6);
            if (contentY < 0) return -1;
            int r = contentY / dp(46);
            if (r >= rows.size()) return -1;
            int[] row = rows.get(r);
            float cx = dp(6);
            for (int j = 0; j < row[1]; j++) {
                int idx = row[0] + j;
                float w = dp(widthsDp[idx]);
                if (x >= cx && x < cx + w) return idx;
                cx += w;
            }
            return -1;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int slop = ViewConfiguration.get(ImeService.this)
                    .getScaledTouchSlop();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    scroller.abortAnimation();
                    if (velocity == null) velocity = VelocityTracker.obtain();
                    else velocity.clear();
                    velocity.addMovement(e);
                    downY = lastY = e.getY();
                    dragging = false;
                    pressedIdx = cellAt(e.getX(), e.getY());
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (velocity != null) velocity.addMovement(e);
                    if (!dragging && Math.abs(e.getY() - downY) > slop) {
                        dragging = true;
                        pressedIdx = -1;
                    }
                    if (dragging) {
                        scrollY = clampScroll(scrollY - (int) (e.getY() - lastY));
                        invalidate();
                    }
                    lastY = e.getY();
                    return true;
                case MotionEvent.ACTION_UP: {
                    if (velocity != null) {
                        velocity.addMovement(e);
                        velocity.computeCurrentVelocity(1000);
                    }
                    if (dragging) {
                        float vy = velocity == null ? 0
                                : velocity.getYVelocity();
                        int minFling = ViewConfiguration.get(ImeService.this)
                                .getScaledMinimumFlingVelocity();
                        if (Math.abs(vy) > minFling) {
                            scroller.fling(0, scrollY, 0, (int) -vy,
                                    0, 0, 0, maxScroll());
                            postInvalidateOnAnimation();
                        }
                    } else if (pressedIdx >= 0
                            && cellAt(e.getX(), e.getY()) == pressedIdx) {
                        pickCandidate(items.get(pressedIdx));
                    }
                    pressedIdx = -1;
                    dragging = false;
                    if (velocity != null) {
                        velocity.recycle();
                        velocity = null;
                    }
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    pressedIdx = -1;
                    dragging = false;
                    if (velocity != null) {
                        velocity.recycle();
                        velocity = null;
                    }
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public void computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollY = clampScroll(scroller.getCurrY());
                postInvalidateOnAnimation();
            }
        }
    }

    class EmojiGridView extends View {

        private List<String> titles = new ArrayList<>();
        private List<Integer> cats = new ArrayList<>();
        private List<List<String>> sections = new ArrayList<>();
        private int[] tops = new int[0];      // 每段 top(px)
        private int[] catTops = new int[0];   // 类目 -> 首段 top(px)
        private int totalH;
        private int scrollY;
        private int curCat = -1;
        private java.util.function.Consumer<String> onPick;
        private java.util.function.Consumer<String> onLongPick;
        private java.util.function.IntConsumer onCatChanged;
        private java.util.Set<String> pinned = new java.util.HashSet<>();
        private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean longPressed;
        private final OverScroller scroller = new OverScroller(ImeService.this);
        private VelocityTracker velocity;
        private float downX, downY, lastY;
        private boolean dragging;
        private int pressedSec = -1, pressedIdx = -1;
        private final Runnable longPressRun = () -> {
            if (!dragging && pressedSec >= 0 && onLongPick != null) {
                longPressed = true;
                onLongPick.accept(sections.get(pressedSec).get(pressedIdx));
            }
        };
        private final Paint emojiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint kaomojiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.Map<String, Bitmap> bmpCache =
                new java.util.HashMap<>();

        EmojiGridView() {
            super(ImeService.this);
            float density = getResources().getDisplayMetrics().density;
            float scaled = getResources().getDisplayMetrics().scaledDensity;
            emojiPaint.setTextSize(24 * scaled);
            emojiPaint.setTextAlign(Paint.Align.CENTER);
            kaomojiPaint.setTextSize(13.5f * scaled);
            kaomojiPaint.setTextAlign(Paint.Align.CENTER);
            kaomojiPaint.setColor(INK);
            headerPaint.setTextSize(11 * scaled);
            headerPaint.setColor(MUTED);
            pressPaint.setColor(TINT);
            pinPaint.setColor(BLUE);
            setWillNotDraw(false);
            // density 只用于初始化占位,实际尺寸走 dp()
            if (density <= 0) throw new IllegalStateException();
        }

        void setOnPick(java.util.function.Consumer<String> p) { onPick = p; }
        void setOnLongPick(java.util.function.Consumer<String> p) {
            onLongPick = p;
        }
        void setPinned(java.util.Set<String> pins) {
            pinned = pins == null ? new java.util.HashSet<>() : pins;
            invalidate();
        }
        void setOnCatChanged(java.util.function.IntConsumer c) { onCatChanged = c; }

        void setSections(List<String> titles, List<Integer> cats,
                         List<List<String>> sections) {
            this.titles = titles;
            this.cats = cats;
            this.sections = sections;
            tops = new int[titles.size()];
            catTops = new int[EmojiData.PANEL_CATEGORIES.length];
            java.util.Arrays.fill(catTops, -1);
            int top = dp(2);
            for (int sec = 0; sec < titles.size(); sec++) {
                tops[sec] = top;
                int cat = cats.get(sec);
                if (cat >= 0 && cat < catTops.length && catTops[cat] < 0) {
                    catTops[cat] = top;
                }
                top += sectionHeight(sec);
            }
            for (int i = 0; i < catTops.length; i++) {
                if (catTops[i] < 0) catTops[i] = 0;
            }
            totalH = top + dp(60); // 底部留白避悬浮退格
            scrollY = clampScroll(scrollY);
            curCat = -1;
            notifyCat();
            invalidate();
        }

        private boolean isKaomoji(int sec) {
            // 颜文字整串一格(2 列宽),别当单个 emoji 位图裁碎
            return cats.get(sec) == EmojiData.PANEL_CATEGORIES.length - 1;
        }

        private int headerH(int sec) {
            return titles.get(sec).isEmpty() ? 0 : dp(17);
        }

        private int perRow(int sec) { return isKaomoji(sec) ? 2 : 8; }
        private int cellH(int sec) { return dp(isKaomoji(sec) ? 34 : 33); }

        private int sectionHeight(int sec) {
            int rows = (sections.get(sec).size() + perRow(sec) - 1)
                    / perRow(sec);
            return headerH(sec) + rows * cellH(sec);
        }

        private int maxScroll() {
            return Math.max(0, totalH - getHeight());
        }

        private int clampScroll(int y) {
            return Math.max(0, Math.min(maxScroll(), y));
        }

        void scrollToTop() {
            scroller.abortAnimation();
            scrollY = 0;
            notifyCat();
            invalidate();
        }

        void smoothToCat(int cat) {
            if (cat < 0 || cat >= catTops.length) return;
            int target = clampScroll(catTops[cat]);
            scroller.startScroll(0, scrollY, 0, target - scrollY, 260);
            postInvalidateOnAnimation();
        }

        private void notifyCat() {
            if (onCatChanged == null || tops.length == 0) return;
            int cat = cats.get(0);
            for (int i = 0; i < tops.length; i++) {
                if (scrollY + dp(10) >= tops[i]) cat = cats.get(i);
            }
            if (cat != curCat) {
                curCat = cat;
                onCatChanged.accept(cat);
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            scrollY = clampScroll(scrollY);
        }

        private Bitmap emojiBitmap(String e) {
            Bitmap b = bmpCache.get(e);
            if (b != null) return b;
            int w = dp(42), h = dp(33);
            b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint.FontMetrics fm = emojiPaint.getFontMetrics();
            float baseline = h / 2f - (fm.ascent + fm.descent) / 2f;
            c.drawText(e, w / 2f, baseline, emojiPaint);
            if (bmpCache.size() > 900) bmpCache.clear();
            bmpCache.put(e, b);
            return b;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int width = getWidth(), height = getHeight();
            for (int sec = 0; sec < sections.size(); sec++) {
                int secTop = tops[sec] - scrollY;
                int secH = sectionHeight(sec);
                if (secTop + secH < 0 || secTop > height) continue;
                if (headerH(sec) > 0) {
                    Paint.FontMetrics fm = headerPaint.getFontMetrics();
                    float baseline = secTop + headerH(sec) / 2f
                            - (fm.ascent + fm.descent) / 2f;
                    canvas.drawText(titles.get(sec), dp(12), baseline,
                            headerPaint);
                }
                List<String> items = sections.get(sec);
                int perRow = perRow(sec);
                int cellH = cellH(sec);
                float cellW = (width - dp(8)) / (float) perRow;
                int rows = (items.size() + perRow - 1) / perRow;
                for (int row = 0; row < rows; row++) {
                    int rowTop = secTop + headerH(sec) + row * cellH;
                    if (rowTop + cellH < 0 || rowTop > height) continue;
                    for (int col = 0; col < perRow; col++) {
                        int idx = row * perRow + col;
                        if (idx >= items.size()) break;
                        float cx = dp(4) + col * cellW + cellW / 2f;
                        float cy = rowTop + cellH / 2f;
                        if (sec == pressedSec && idx == pressedIdx) {
                            RectF r = new RectF(dp(4) + col * cellW + dp(2),
                                    rowTop + dp(1),
                                    dp(4) + (col + 1) * cellW - dp(2),
                                    rowTop + cellH - dp(1));
                            canvas.drawRoundRect(r, dp(10), dp(10),
                                    pressPaint);
                        }
                        String e = items.get(idx);
                        if (isKaomoji(sec)) {
                            float base = kaomojiPaint.getTextSize();
                            float tw = kaomojiPaint.measureText(e);
                            float maxW = cellW - dp(8);
                            if (tw > maxW) {
                                kaomojiPaint.setTextSize(
                                        base * maxW / tw);
                            }
                            Paint.FontMetrics fm =
                                    kaomojiPaint.getFontMetrics();
                            canvas.drawText(e, cx,
                                    cy - (fm.ascent + fm.descent) / 2f,
                                    kaomojiPaint);
                            kaomojiPaint.setTextSize(base);
                        } else {
                            Bitmap b = emojiBitmap(e);
                            canvas.drawBitmap(b, cx - b.getWidth() / 2f,
                                    cy - b.getHeight() / 2f, null);
                        }
                        if (pinned.contains(e)) {
                            canvas.drawCircle(
                                    dp(4) + (col + 1) * cellW - dp(7),
                                    rowTop + dp(7), dp(2.5f), pinPaint);
                        }
                    }
                }
            }
        }

        /** 坐标 -> {段, 下标},没命中返回 null。 */
        private int[] cellAt(float x, float y) {
            int contentY = (int) y + scrollY;
            for (int sec = 0; sec < sections.size(); sec++) {
                int top = tops[sec];
                if (contentY < top || contentY >= top + sectionHeight(sec)) {
                    continue;
                }
                int relY = contentY - top - headerH(sec);
                if (relY < 0) return null;
                int row = relY / cellH(sec);
                float cellW = (getWidth() - dp(8)) / (float) perRow(sec);
                int col = (int) ((x - dp(4)) / cellW);
                if (col < 0 || col >= perRow(sec)) return null;
                int idx = row * perRow(sec) + col;
                if (idx >= sections.get(sec).size()) return null;
                return new int[]{sec, idx};
            }
            return null;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int slop = ViewConfiguration.get(ImeService.this)
                    .getScaledTouchSlop();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    scroller.abortAnimation();
                    if (velocity == null) velocity = VelocityTracker.obtain();
                    else velocity.clear();
                    velocity.addMovement(e);
                    downX = e.getX();
                    downY = lastY = e.getY();
                    dragging = false;
                    longPressed = false;
                    int[] cell = cellAt(downX, downY);
                    pressedSec = cell == null ? -1 : cell[0];
                    pressedIdx = cell == null ? -1 : cell[1];
                    if (pressedSec >= 0 && onLongPick != null) {
                        postDelayed(longPressRun, 450);
                    }
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (velocity != null) velocity.addMovement(e);
                    float dy = e.getY() - lastY;
                    if (!dragging && Math.abs(e.getY() - downY) > slop) {
                        dragging = true;
                        pressedSec = pressedIdx = -1;
                        removeCallbacks(longPressRun);
                    }
                    if (dragging) {
                        scrollY = clampScroll(scrollY - (int) dy);
                        notifyCat();
                        invalidate();
                    }
                    lastY = e.getY();
                    return true;
                case MotionEvent.ACTION_UP: {
                    if (velocity != null) {
                        velocity.addMovement(e);
                        velocity.computeCurrentVelocity(1000);
                    }
                    if (dragging) {
                        float vy = velocity == null ? 0
                                : velocity.getYVelocity();
                        int minFling = ViewConfiguration.get(ImeService.this)
                                .getScaledMinimumFlingVelocity();
                        if (Math.abs(vy) > minFling) {
                            scroller.fling(0, scrollY, 0, (int) -vy,
                                    0, 0, 0, maxScroll());
                            postInvalidateOnAnimation();
                        }
                    } else if (pressedSec >= 0 && !longPressed) {
                        int[] upCell = cellAt(e.getX(), e.getY());
                        if (upCell != null && upCell[0] == pressedSec
                                && upCell[1] == pressedIdx && onPick != null) {
                            onPick.accept(sections.get(pressedSec)
                                    .get(pressedIdx));
                        }
                    }
                    pressedSec = pressedIdx = -1;
                    dragging = false;
                    removeCallbacks(longPressRun);
                    if (velocity != null) {
                        velocity.recycle();
                        velocity = null;
                    }
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    pressedSec = pressedIdx = -1;
                    dragging = false;
                    removeCallbacks(longPressRun);
                    if (velocity != null) {
                        velocity.recycle();
                        velocity = null;
                    }
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public void computeScroll() {
            if (scroller.computeScrollOffset()) {
                scrollY = clampScroll(scroller.getCurrY());
                notifyCat();
                postInvalidateOnAnimation();
            }
        }
    }

    /**
     * 录音气泡:上气泡、下空格是两个圆角矩形,中间像两个泡泡/
     * 液体互相粘连(metaball):各自保持完整圆角感,靠一条液桥
     * 连成一体,液桥两侧是内凹的液面弧线,中间收出腰身。
     * 正在听时长、电平条、上滑取消提示全在气泡里;滑到取消区
     * 整泡变红「松手取消录音」;松手切「识别中…」直到结果出来收起。
     */
    class RecordBubbleView extends View {
        String title = "";
        String hint = "";
        double level = -1; // <0 不画电平条(识别中)
        boolean alert;
        float tailX; // 连接段中心 x(相对气泡左),对准空格中心
        float spaceHalfW; // 空格半宽(液桥与胶囊圆弧相切汇入用)
        float spaceH;     // 空格高(胶囊半径=高/2)
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        RecordBubbleView() {
            super(ImeService.this);
            setWillNotDraw(false);
        }

        /** 气泡状态底色,空格同步用同一份(见 syncSpaceBubbleColor)。 */
        int fillColor() {
            return alert ? 0xFFFBEAEA : Color.WHITE;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float neckH = dp(38); // 液桥段高:泡身底到空格键面内
            RectF body = new RectF(dp(1), dp(1), w - dp(1), h - neckH);
            float tx = Math.max(dp(76), Math.min(w - dp(76), tailX));
            // 两个圆角矩形靠液桥粘连:泡身四角圆角完整,底边走到
            // 液桥口后两侧内凹液面弧收腰(半宽 62→44),下半是与
            // 空格胶囊圆弧相切的凹圆弧(液面弧),在胶囊肩部切线
            // 连续汇入;填充再沿胶囊轮廓走,不探出尖唇。
            float bodyBot = h - neckH;          // 泡身底 y
            float waistY = bodyBot + dp(13);    // 液桥腰 y
            float spaceTop = h - dp(12);        // 空格顶面 y(没入 12)
            float r = spaceH > 0 ? spaceH / 2f : dp(24); // 胶囊半径
            float halfW = spaceHalfW > 0 ? spaceHalfW : dp(69.5f);
            float a = Math.max(dp(10), halfW - r); // 胶囊平顶半宽
            float waistHalf = dp(44);
            // 凹圆弧半径:圆心在腰外侧(与腰竖直切线相切),且与
            // 胶囊圆外切 -> 两端切线都连续
            float dx0 = waistHalf - a;
            float dy0 = (spaceTop + r) - waistY;
            float filletR = (dx0 * dx0 + dy0 * dy0 - r * r)
                    / (2f * (r - dx0));
            filletR = Math.max(dp(8), Math.min(dp(40), filletR));
            float fx = waistHalf + filletR;     // 凹圆弧圆心(偏移)
            float fy = waistY;
            float cy = spaceTop + r;            // 胶囊圆心 y
            // 相切汇入点(偏移坐标)
            float tOff = a + r * (fx - a) / (filletR + r);
            float tY = cy + r * (fy - cy) / (filletR + r);
            List<float[]> bridge = bridgePoints(bodyBot, waistY,
                    fx, fy, filletR, tOff, tY);
            List<float[]> capsule = capsulePoints(a, cy, r, tOff, tY, h);
            // 填充轮廓:泡身->右液桥->沿胶囊轮廓->左液桥->泡身
            Path blob = new Path();
            blob.moveTo(dp(17), dp(1));
            blob.lineTo(w - dp(17), dp(1));
            blob.quadTo(w - dp(1), dp(1), w - dp(1), dp(17));
            blob.lineTo(w - dp(1), bodyBot - dp(16));
            blob.quadTo(w - dp(1), bodyBot, w - dp(17), bodyBot);
            blob.lineTo(tx + dp(62), bodyBot);
            for (float[] pt : bridge) blob.lineTo(tx + pt[0], pt[1]);
            for (float[] pt : capsule) blob.lineTo(tx + pt[0], pt[1]);
            for (int i = capsule.size() - 1; i >= 0; i--) {
                blob.lineTo(tx - capsule.get(i)[0], capsule.get(i)[1]);
            }
            for (int i = bridge.size() - 1; i >= 0; i--) {
                blob.lineTo(tx - bridge.get(i)[0], bridge.get(i)[1]);
            }
            blob.lineTo(dp(17), bodyBot);
            blob.quadTo(dp(1), bodyBot, dp(1), bodyBot - dp(16));
            blob.lineTo(dp(1), dp(17));
            blob.quadTo(dp(1), dp(1), dp(17), dp(1));
            blob.close();
            // 描边轮廓:左汇入点->左液桥->泡身->右液桥->右汇入点,
            // 端点正落在胶囊肩部切点,不进空格、不截出尖角
            Path outline = new Path();
            outline.moveTo(tx - tOff, tY);
            for (int i = bridge.size() - 1; i >= 0; i--) {
                outline.lineTo(tx - bridge.get(i)[0], bridge.get(i)[1]);
            }
            outline.lineTo(dp(17), bodyBot);
            outline.quadTo(dp(1), bodyBot, dp(1), bodyBot - dp(16));
            outline.lineTo(dp(1), dp(17));
            outline.quadTo(dp(1), dp(1), dp(17), dp(1));
            outline.lineTo(w - dp(17), dp(1));
            outline.quadTo(w - dp(1), dp(1), w - dp(1), dp(17));
            outline.lineTo(w - dp(1), bodyBot - dp(16));
            outline.quadTo(w - dp(1), bodyBot, w - dp(17), bodyBot);
            outline.lineTo(tx + dp(62), bodyBot);
            for (float[] pt : bridge) outline.lineTo(tx + pt[0], pt[1]);
            // 轻影+填充:状态色衍生到空格,气泡与空格同底色,
            // 液桥融成一体;收起后空格恢复白键
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x1F33506E);
            canvas.save();
            canvas.clipRect(0, 0, w, h - dp(12)); // 影子止于空格顶面
            canvas.translate(0, dp(2));
            canvas.drawPath(blob, paint);
            canvas.restore();
            paint.setColor(fillColor());
            canvas.drawPath(blob, paint);
            // 描边只勾泡身+液桥,端点落在胶囊肩部切点
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, dp(0.75f)));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(alert ? 0xFFE3A6A6 : FUNC_PRESSED);
            canvas.drawPath(outline, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(alert ? 0xFFC93B3B : BLUE_DEEP);
            paint.setTextSize(dp(15));
            Paint.FontMetrics fm = paint.getFontMetrics();
            float titleY = level >= 0 ? dp(21) : (body.height() / 2f);
            canvas.drawText(title, w / 2f,
                    titleY - (fm.ascent + fm.descent) / 2f, paint);
            if (level >= 0) {
                drawLevelBar(canvas, w / 2f, dp(38), dp(120), level, alert);
            }
            if (hint != null && !hint.isEmpty()) {
                paint.setColor(alert ? 0xFFC93B3B : MUTED);
                paint.setTextSize(dp(11.5f));
                fm = paint.getFontMetrics();
                canvas.drawText(hint, w / 2f,
                        dp(55) - (fm.ascent + fm.descent) / 2f, paint);
            }
        }

        /**
         * 液桥一侧轮廓点(偏移坐标,口->汇入点):上半 Hermite
         * 收腰口 62→腰 44(腰部竖直切线);下半凹圆弧与空格
         * 胶囊圆相切,汇入胶囊肩部时切线连续,无尖角尖唇。
         */
        private List<float[]> bridgePoints(float topY, float waistY,
                float fx, float fy, float filletR, float tOff, float tY) {
            List<float[]> pts = new ArrayList<>();
            int steps = 14;
            for (int i = 1; i <= steps; i++) {
                float u = i / (float) steps;
                float y = topY + (waistY - topY) * u;
                float half = hermite(u, dp(62), dp(44),
                        -3f * (waistY - topY), 0);
                pts.add(new float[]{half, y});
            }
            double ang0 = Math.PI;
            double ang1 = Math.atan2(tY - fy, tOff - fx);
            for (int i = 1; i <= steps; i++) {
                double ang = ang0 + (ang1 - ang0) * i / steps;
                pts.add(new float[]{
                        fx + filletR * (float) Math.cos(ang),
                        fy + filletR * (float) Math.sin(ang)});
            }
            return pts;
        }

        /** 胶囊轮廓点:汇入切点沿胶囊圆弧走到气泡底边。 */
        private List<float[]> capsulePoints(float a, float cy, float r,
                float tOff, float tY, float botY) {
            List<float[]> pts = new ArrayList<>();
            double ang0 = Math.atan2(tY - cy, tOff - a);
            double sinB = Math.max(-1, Math.min(1, (botY - cy) / r));
            double ang1 = Math.asin(sinB);
            int steps = 12;
            for (int i = 1; i <= steps; i++) {
                double ang = ang0 + (ang1 - ang0) * i / steps;
                pts.add(new float[]{
                        a + r * (float) Math.cos(ang),
                        cy + r * (float) Math.sin(ang)});
            }
            return pts;
        }

        private float hermite(float t, float x0, float x1,
                              float m0, float m1) {
            float t2 = t * t, t3 = t2 * t;
            return (2 * t3 - 3 * t2 + 1) * x0 + (t3 - 2 * t2 + t) * m0
                    + (-2 * t3 + 3 * t2) * x1 + (t3 - t2) * m1;
        }
    }

    class KeyView extends View {
        private String label;
        private String sub;
        private final boolean special;
        static final int ICON_NONE = 0, ICON_SHIFT = 1, ICON_BACKSPACE = 2,
                ICON_EMOJI = 3;
        boolean repeat;
        boolean clearSwipe; // 退格:长按后上下滑清光标前/后全部
        boolean active;
        boolean recordAlert; // 空格录音取消区:字变红
        int bubbleColor; // 气泡可见时衍生到空格的底色,0=无气泡恢复白键
        boolean accent; // 动作键(换行):蓝底白字
        boolean space;  // 空格:白底胶囊
        int icon = ICON_NONE;
        boolean longPressEmoji; // 符号键长按进表情
        boolean langChinese; // 中英键当前中文(蓝字)
        boolean longPressVoice; // 空格键:长按约300ms开始录音(gesture 3),松手识别(4),上滑取消(5/6/7)
        float labelShiftUpDp; // 键面文字上移量
        float labelTextSize; // >0 时键面字号(上一页/下一页略缩后用 12)
        private boolean longFired;
        private boolean cancelArmed;
        private boolean cursorSwipe; // 键盘区左右滑移光标中,松手不触发按键
        private int cursorSteps;     // 本次滑移已应用格数
        private boolean clearFired;  // 本次退格已触发清除,不再连删
        private long downTimeMs;
        private float lastX;
        private final Runnable clearCheck = this::checkClearSwipe;
        private float lastY;
        private float voiceBaseY;
        private final Runnable longTimer = this::fireLongPress;
        private OnKey onKey;
        private float downY;
        private float downX;
        private int gesture;
        private boolean pressed;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Runnable repeater = new Runnable() {
            @Override
            public void run() {
                if (pressed && onKey != null) {
                    onKey.onKey(label, 0);
                    handler.postDelayed(this, 60);
                }
            }
        };

        KeyView(String label, String sub, boolean special) {
            super(ImeService.this);
            this.label = label;
            this.sub = sub;
            this.special = special;
        }

        private void fireLongPress() {
            longFired = true;
            if (longPressEmoji) {
                if (onKey != null) onKey.onKey(label, 3);
                return;
            }
            voiceBaseY = lastY;
            cancelArmed = false;
            if (onKey != null) onKey.onKey(label, 3);
            invalidate();
        }

        /** 长按到点时按当前位置判定清除滑(手指停住不再发 MOVE)。 */
        private void checkClearSwipe() {
            if (!pressed || !clearSwipe || clearFired) return;
            float density = getResources().getDisplayMetrics().density;
            int dir = CompositionEdit.clearSwipeDirection(
                    (lastX - downX) / density, (lastY - downY) / density,
                    System.currentTimeMillis() - downTimeMs, setLongPressMs);
            if (dir != 0) {
                clearFired = true;
                handler.removeCallbacks(repeater); // 停连删
                clearAroundCursor(dir < 0);
                invalidate();
            }
        }

        void setOnKey(OnKey onKey) {
            this.onKey = onKey;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float inset = pressed ? dp(1.2f) : dp(0.5f);
            float r = space ? getHeight() / 2f : dp(8);
            RectF rect = new RectF(inset, inset, getWidth() - inset,
                    getHeight() - inset - (pressed ? 0 : dp(1)));
            // 极轻底影:键面浮起感,不描边
            if (!pressed) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x1F33506E);
                canvas.drawRoundRect(new RectF(rect.left, rect.top + dp(1.2f),
                        rect.right, rect.bottom + dp(1.2f)), r, r, paint);
            }
            int fill;
            if (accent) fill = pressed ? BLUE_DEEP : BLUE;
            // 气泡可见时空格同气泡底色(液桥一体),盖过按下反馈;
            // 无气泡恢复白键,普通点按才给按下反馈
            else if (space) fill = bubbleColor != 0 ? bubbleColor
                    : ((pressed && !active) ? KEY_PRESSED : Color.WHITE);
            else if (active) fill = pressed ? FUNC_PRESSED
                    : (special ? FUNC : Color.WHITE); // 选中无底色(S2),靠蓝字+下划线
            else if (pressed) fill = special ? FUNC_PRESSED : KEY_PRESSED;
            else fill = special ? FUNC : Color.WHITE;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            canvas.drawRoundRect(rect, r, r, paint);

            paint.setTextAlign(Paint.Align.CENTER);
            if (label.isEmpty()) {
                // 空格键:豆包截图中央波形(自绘竖条,不靠字形);
                // 录音状态在上方气泡里,键面不重复显示文字
                paint.setColor(recordAlert ? 0xFFC93B3B : MUTED);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2.2f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                float[] hs = {5f, 9f, 13f, 9f, 5f};
                for (int i = 0; i < hs.length; i++) {
                    float x = cx + (i - 2) * dp(6f);
                    canvas.drawLine(x, cy - dp(hs[i]) / 2f,
                            x, cy + dp(hs[i]) / 2f, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                return;
            }
            if (icon != ICON_NONE) {
                drawKeyIcon(canvas, active ? BLUE_DEEP : INK);
                if (active) drawSelLine(canvas);
                return;
            }
            if (label.equals("中") && sub.equals("英")) {
                // 豆包截图:中在左上、英在右下,当前语言蓝字
                paint.setTextSize(dp(13f));
                paint.setColor(langChinese ? BLUE : MUTED);
                canvas.drawText("中", getWidth() / 2f - dp(7), getHeight() / 2f - dp(1), paint);
                paint.setColor(langChinese ? MUTED : BLUE);
                canvas.drawText("英", getWidth() / 2f + dp(7), getHeight() / 2f + dp(13), paint);
                return;
            }
            if (!sub.isEmpty()) {
                paint.setColor(gesture == 1 ? BLUE : INK); // 小符号与字母同色
                paint.setTextSize(dp(8.5f));
                paint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText(sub, dp(6), dp(13), paint);
                paint.setTextAlign(Paint.Align.CENTER);
            }
            String mainText = label;
            boolean letter = label.length() == 1 && Character.isLetter(label.charAt(0));
            // 键面大小写与豆包截图一致:未锁定小写,Shift 锁定才大写
            paint.setColor(accent ? Color.WHITE
                    : (active ? BLUE_DEEP : (gesture != 0 ? BLUE : INK)));
            paint.setTextSize(dp(labelTextSize > 0 ? labelTextSize
                    : (letter ? 18 : (special ? 13 : 16))));
            Paint.FontMetrics fm = paint.getFontMetrics();
            float y = getHeight() / 2f - (fm.ascent + fm.descent) / 2f
                    + (sub.isEmpty() ? 0 : dp(2.5f)) - dp(labelShiftUpDp);
            canvas.drawText(mainText, getWidth() / 2f, y, paint);
            if (active && !accent) drawSelLine(canvas);
        }

        /** 选中键底部短下划线(S2),无底色。 */
        private void drawSelLine(Canvas canvas) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, dp(2)));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(BLUE_DEEP);
            float w = dp(16), ly = getHeight() - dp(7);
            canvas.drawLine(getWidth() / 2f - w / 2f, ly,
                    getWidth() / 2f + w / 2f, ly, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        /** Shift / 退格自绘线条图标,和顶栏图标同一描边语言。 */
        private void drawKeyIcon(Canvas canvas, int color) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.8f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(color);
            Path path = new Path();
            if (icon == ICON_SHIFT) {
                float w = dp(10), h = dp(11);
                path.moveTo(cx, cy - h);
                path.lineTo(cx + w, cy - dp(1));
                path.lineTo(cx + dp(4.5f), cy - dp(1));
                path.lineTo(cx + dp(4.5f), cy + h - dp(2));
                path.lineTo(cx - dp(4.5f), cy + h - dp(2));
                path.lineTo(cx - dp(4.5f), cy - dp(1));
                path.lineTo(cx - w, cy - dp(1));
                path.close();
                if (active) {
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawPath(path, paint);
                } else {
                    canvas.drawPath(path, paint);
                }
            } else if (icon == ICON_EMOJI) { // 表情:圆脸+双眼+笑弧
                float r = dp(9);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx - dp(3.4f), cy - dp(2), dp(1.2f), paint);
                canvas.drawCircle(cx + dp(3.4f), cy - dp(2), dp(1.2f), paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawArc(new RectF(cx - dp(4.8f), cy - dp(3.6f),
                        cx + dp(4.8f), cy + dp(4.8f)), 25, 130, false, paint);
            } else { // backspace:圆角框 + ×
                float w = dp(13), h = dp(9.5f);
                path.moveTo(cx - w + dp(5), cy - h);
                path.lineTo(cx + w, cy - h);
                path.lineTo(cx + w, cy + h);
                path.lineTo(cx - w + dp(5), cy + h);
                path.lineTo(cx - w, cy);
                path.close();
                canvas.drawPath(path, paint);
                float d = dp(3.5f), ox = cx + dp(2.5f);
                canvas.drawLine(ox - d, cy - d, ox + d, cy + d, paint);
                canvas.drawLine(ox + d, cy - d, ox - d, cy + d, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = true;
                    gesture = 0;
                    downY = event.getY();
                    downX = event.getX();
                    lastY = downY;
                    longFired = false;
                    cancelArmed = false;
                    cursorSwipe = false;
                    cursorSteps = 0;
                    clearFired = false;
                    downTimeMs = System.currentTimeMillis();
                    lastX = downX;
                    invalidate();
                    if (repeat && onKey != null) {
                        onKey.onKey(label, 0);
                        handler.postDelayed(repeater, 400);
                    }
                    if (longPressVoice || longPressEmoji) handler.postDelayed(longTimer, setLongPressMs);
                    if (clearSwipe) handler.postDelayed(clearCheck, setLongPressMs);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lastY = event.getY();
                    lastX = event.getX();
                    if (clearSwipe && !clearFired) checkClearSwipe();
                    if (longFired) {
                        // 录音中上滑超过 40dp 判定取消,滑回恢复
                        boolean armed = lastY < voiceBaseY - dp(40);
                        if (armed != cancelArmed) {
                            cancelArmed = armed;
                            if (onKey != null) onKey.onKey(label, armed ? 6 : 7);
                        }
                    } else if (!repeat) {
                        float dy = event.getY() - downY;
                        float dx = event.getX() - downX;
                        float density = getResources()
                                .getDisplayMetrics().density;
                        // 左右滑移光标:横向占优且上下滑手势未先触发
                        // 才接管(不抢上滑符号/下滑大写,不误触打字);
                        // 接管后取消空格长按语音计时,滑多少移多少格
                        if (!cursorSwipe && gesture == 0
                                && CompositionEdit.swipeDominant(
                                        dx / density, dy / density)) {
                            cursorSwipe = true;
                            handler.removeCallbacks(longTimer);
                            vibrate();
                        }
                        if (cursorSwipe) {
                            int steps = CompositionEdit.swipeSteps(
                                    dx / density);
                            if (steps != cursorSteps) {
                                moveCursorBy(steps - cursorSteps);
                                cursorSteps = steps;
                            }
                        } else {
                            int g = dy < -dp(setSwipeDp) ? 1
                                    : (dy > dp(setSwipeDp) ? 2 : 0);
                            if (g != gesture) {
                                gesture = g;
                                invalidate();
                            }
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    pressed = false;
                    handler.removeCallbacks(repeater);
                    handler.removeCallbacks(longTimer);
                    handler.removeCallbacks(clearCheck);
                    invalidate();
                    if (longFired) {
                        if (!longPressEmoji && onKey != null) onKey.onKey(label, cancelArmed ? 5 : 4);
                    } else if (!repeat && !cursorSwipe && onKey != null) {
                        onKey.onKey(label, gesture);
                    }
                    longFired = false;
                    cancelArmed = false;
                    cursorSwipe = false;
                    gesture = 0;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pressed = false;
                    gesture = 0;
                    handler.removeCallbacks(repeater);
                    handler.removeCallbacks(longTimer);
                    handler.removeCallbacks(clearCheck);
                    if (longFired && !longPressEmoji && onKey != null) onKey.onKey(label, 5);
                    longFired = false;
                    cancelArmed = false;
                    cursorSwipe = false;
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }
    }

    /** 自绘线条图标:统一 1.7dp 圆头描边,不用 emoji/字符拼凑,不抄开源资产。 */
    class IconView extends View {
        static final int MENU = 1, EMOJI = 2, CLIPBOARD = 3, SETTINGS = 4,
                CHEVRON_DOWN = 5, CHEVRON_RIGHT = 6, EDIT = 7, TRANSLATE = 8,
                SYMBOL = 9, SEARCH = 10, BACK = 11, CHEVRON_UP = 12,
                HANDLE = 13, OPTIMIZE = 14, MENU_BACK = 15,
                MENU_EXPAND = 16, TRAD = 17, MENU_VOICE = 18,
                APP_LIFT = 19, FLOATING = 20; // ∧○∨/优化/四宫格返回/展开/繁简
        private int type;
        private int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(int type, int color) {
            super(ImeService.this);
            this.type = type;
            this.color = color;
        }

        void setType(int type) {
            this.type = type;
            invalidate();
        }

        void setColor(int color) {
            this.color = color;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, u = Math.min(w, h) / 24f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.4f, 1.7f * u));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(color);
            Path p = new Path();
            switch (type) {
                case MENU: // 2×2 功能格,左上实心蓝
                case MENU_BACK: // 右上格半圆弧回退箭头(返回)
                case MENU_EXPAND: // 左下格向下箭头(展开)
                case MENU_VOICE: { // 右下格星星,其余三格空心
                    // 几何以 cx/cy 为轴严格对称:格 6.8u、间距 2.4u,
                    // 总跨 16u,四格中心 (±4.6u, ±4.6u);小图标
                    // 包围盒中心与所在格中心重合,不再歪。
                    float cell = 6.8f * u, half = 4.6f * u, r = 2.0f * u;
                    int gi = (type == MENU || type == MENU_BACK) ? 0 : 1;
                    int gj = (type == MENU || type == MENU_EXPAND) ? 0 : 1;
                    paint.setStrokeWidth(Math.max(1.2f, 1.1f * u));
                    for (int i = 0; i < 2; i++) {
                        for (int j = 0; j < 2; j++) {
                            if (i == gi && j == gj) continue;
                            float ccx = cx + (j == 0 ? -half : half);
                            float ccy = cy + (i == 0 ? -half : half);
                            canvas.drawRoundRect(new RectF(
                                    ccx - cell / 2, ccy - cell / 2,
                                    ccx + cell / 2, ccy + cell / 2),
                                    r, r, paint);
                        }
                    }
                    float gx = cx + (gj == 0 ? -half : half);
                    float gy = cy + (gi == 0 ? -half : half);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(BLUE_DEEP);
                    if (type == MENU) {
                        canvas.drawRoundRect(new RectF(
                                gx - cell / 2, gy - cell / 2,
                                gx + cell / 2, gy + cell / 2), r, r, paint);
                    } else if (type == MENU_BACK) {
                        // 半圆弧回退(↩式):右半圆弧带+左箭头尖衔接,
                        // 包围盒 6.2×5.8u,中心对齐右上格心。外弧
                        // r2.6/内弧 r1.1 同心 (gx+0.5u, gy+0.3u),
                        // 箭头尖在上横带左端。
                        float acx = gx + 0.5f * u, acy = gy + 0.3f * u;
                        p.moveTo(gx - 3.1f * u, gy - 1.55f * u); // 箭头尖
                        p.lineTo(gx - 0.9f * u, gy - 2.9f * u);
                        p.lineTo(gx - 0.9f * u, gy - 2.3f * u);
                        p.lineTo(acx, acy - 2.6f * u);
                        p.arcTo(new RectF(acx - 2.6f * u, acy - 2.6f * u,
                                acx + 2.6f * u, acy + 2.6f * u),
                                -90, 180, false); // 外半圆弧
                        p.lineTo(acx, acy + 1.1f * u);
                        p.arcTo(new RectF(acx - 1.1f * u, acy - 1.1f * u,
                                acx + 1.1f * u, acy + 1.1f * u),
                                90, -180, false); // 内半圆弧回上横带
                        p.lineTo(gx - 0.9f * u, gy - 0.8f * u);
                        p.lineTo(gx - 0.9f * u, gy - 0.2f * u);
                        p.close();
                        canvas.drawPath(p, paint);
                    } else if (type == MENU_EXPAND) {
                        // 完整向下箭头:一竖+三角,包围盒 4.4×6.4u 居中
                        p.moveTo(gx - 0.8f * u, gy - 3.2f * u);
                        p.lineTo(gx + 0.8f * u, gy - 3.2f * u);
                        p.lineTo(gx + 0.8f * u, gy + 0.6f * u);
                        p.lineTo(gx + 2.2f * u, gy + 0.6f * u);
                        p.lineTo(gx, gy + 3.2f * u);
                        p.lineTo(gx - 2.2f * u, gy + 0.6f * u);
                        p.lineTo(gx - 0.8f * u, gy + 0.6f * u);
                        p.close();
                        canvas.drawPath(p, paint);
                    } else { // MENU_VOICE 单颗四角星,中心对齐格心
                        float sr = 3.2f * u;
                        p.moveTo(gx, gy - sr);
                        p.quadTo(gx, gy, gx + sr, gy);
                        p.quadTo(gx, gy, gx, gy + sr);
                        p.quadTo(gx, gy, gx - sr, gy);
                        p.quadTo(gx, gy, gx, gy - sr);
                        p.close();
                        canvas.drawPath(p, paint);
                    }
                    break;
                }
                case TRAD: // 简 / 繁 对角(同翻译文/A 语言)
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(10.5f * u);
                    canvas.drawText("简", cx - 3.6f * u, cy - 0.5f * u, paint);
                    canvas.drawText("繁", cx + 3.6f * u, cy + 7.5f * u, paint);
                    break;
                case EMOJI:
                    canvas.drawCircle(cx, cy, 8.5f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx - 3.2f * u, cy - 1.8f * u, 1.15f * u, paint);
                    canvas.drawCircle(cx + 3.2f * u, cy - 1.8f * u, 1.15f * u, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    canvas.drawArc(new RectF(cx - 4.6f * u, cy - 3.4f * u,
                            cx + 4.6f * u, cy + 4.4f * u), 25, 130, false, paint);
                    break;
                case CLIPBOARD:
                    canvas.drawRoundRect(new RectF(cx - 6.5f * u, cy - 8 * u,
                            cx + 6.5f * u, cy + 9 * u), 2 * u, 2 * u, paint);
                    canvas.drawRoundRect(new RectF(cx - 3 * u, cy - 10 * u,
                            cx + 3 * u, cy - 5.5f * u), 1.6f * u, 1.6f * u, paint);
                    canvas.drawLine(cx - 3.4f * u, cy + 0.5f * u,
                            cx + 3.4f * u, cy + 0.5f * u, paint);
                    canvas.drawLine(cx - 3.4f * u, cy + 4.5f * u,
                            cx + 1.5f * u, cy + 4.5f * u, paint);
                    break;
                case SETTINGS: // 齿轮:外圈短齿 + 内圈
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        canvas.drawLine(cx + (float) Math.cos(a) * 7.0f * u,
                                cy + (float) Math.sin(a) * 7.0f * u,
                                cx + (float) Math.cos(a) * 9.2f * u,
                                cy + (float) Math.sin(a) * 9.2f * u, paint);
                    }
                    canvas.drawCircle(cx, cy, 6.8f * u, paint);
                    canvas.drawCircle(cx, cy, 2.4f * u, paint);
                    break;
                case CHEVRON_DOWN:
                    p.moveTo(cx - 5.5f * u, cy - 2.5f * u);
                    p.lineTo(cx, cy + 3.5f * u);
                    p.lineTo(cx + 5.5f * u, cy - 2.5f * u);
                    canvas.drawPath(p, paint);
                    break;
                case CHEVRON_UP:
                    p.moveTo(cx - 5.5f * u, cy + 2.5f * u);
                    p.lineTo(cx, cy - 3.5f * u);
                    p.lineTo(cx + 5.5f * u, cy + 2.5f * u);
                    canvas.drawPath(p, paint);
                    break;
                case HANDLE: // ∧○∨:以 cx/cy 为轴左右上下严格对称
                    paint.setStrokeWidth(1.8f * u);
                    p.moveTo(cx - 6f * u, cy - 5f * u);
                    p.lineTo(cx, cy - 10f * u);
                    p.lineTo(cx + 6f * u, cy - 5f * u);
                    canvas.drawPath(p, paint);
                    canvas.drawCircle(cx, cy, 2.8f * u, paint);
                    Path p2 = new Path();
                    p2.moveTo(cx - 6f * u, cy + 5f * u);
                    p2.lineTo(cx, cy + 10f * u);
                    p2.lineTo(cx + 6f * u, cy + 5f * u);
                    canvas.drawPath(p2, paint);
                    break;
                case CHEVRON_RIGHT:
                    p.moveTo(cx - 2.5f * u, cy - 5.5f * u);
                    p.lineTo(cx + 3.5f * u, cy);
                    p.lineTo(cx - 2.5f * u, cy + 5.5f * u);
                    canvas.drawPath(p, paint);
                    break;
                case EDIT: // 铅笔
                    p.moveTo(cx - 7 * u, cy + 7 * u);
                    p.lineTo(cx - 5.6f * u, cy + 2.2f * u);
                    p.lineTo(cx + 3.4f * u, cy - 6.8f * u);
                    p.lineTo(cx + 6.8f * u, cy - 3.4f * u);
                    p.lineTo(cx - 2.2f * u, cy + 5.6f * u);
                    p.close();
                    canvas.drawPath(p, paint);
                    canvas.drawLine(cx + 1.2f * u, cy - 4.6f * u,
                            cx + 4.6f * u, cy - 1.2f * u, paint);
                    break;
                case TRANSLATE: // 文 / A
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(11 * u);
                    canvas.drawText("文", cx - 3.4f * u, cy - 0.5f * u, paint);
                    paint.setTextSize(10 * u);
                    canvas.drawText("A", cx + 4.6f * u, cy + 7.5f * u, paint);
                    break;
                case SYMBOL:
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(14 * u);
                    Paint.FontMetrics fm = paint.getFontMetrics();
                    canvas.drawText("#", cx,
                            cy - (fm.ascent + fm.descent) / 2f, paint);
                    break;
                case APP_LIFT: // 应用窗 + 上箭头(内容抬高让位)
                    canvas.drawRoundRect(new RectF(cx - 8.5f * u,
                            cy - 1 * u, cx + 8.5f * u, cy + 9 * u),
                            2 * u, 2 * u, paint);
                    p.moveTo(cx, cy + 5.5f * u);
                    p.lineTo(cx, cy - 8.5f * u);
                    p.moveTo(cx - 3.8f * u, cy - 4.8f * u);
                    p.lineTo(cx, cy - 8.8f * u);
                    p.lineTo(cx + 3.8f * u, cy - 4.8f * u);
                    canvas.drawPath(p, paint);
                    break;
                case FLOATING: // 小键盘窗悬空:后窗错位 + 前窗键点
                    canvas.drawRoundRect(new RectF(cx - 4 * u,
                            cy - 9.5f * u, cx + 9.5f * u, cy + 1 * u),
                            2.4f * u, 2.4f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(TOPBAR);
                    canvas.drawRoundRect(new RectF(cx - 9.5f * u,
                            cy - 2.5f * u, cx + 5.5f * u, cy + 9 * u),
                            2.4f * u, 2.4f * u, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(color);
                    canvas.drawRoundRect(new RectF(cx - 9.5f * u,
                            cy - 2.5f * u, cx + 5.5f * u, cy + 9 * u),
                            2.4f * u, 2.4f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    for (int r = 0; r < 2; r++) {
                        for (int c = 0; c < 3; c++) {
                            canvas.drawCircle(cx + (-6 + c * 4) * u,
                                    cy + (1.5f + r * 4) * u, 1.05f * u,
                                    paint);
                        }
                    }
                    break;
                case SEARCH: // 放大镜
                    canvas.drawCircle(cx - 2.5f * u, cy - 2.5f * u, 6.5f * u, paint);
                    canvas.drawLine(cx + 2.2f * u, cy + 2.2f * u,
                            cx + 8.5f * u, cy + 8.5f * u, paint);
                    break;
                case BACK: // 左箭头(退搜索)
                    p.moveTo(cx + 7 * u, cy);
                    p.lineTo(cx - 7 * u, cy);
                    p.moveTo(cx - 2 * u, cy - 5 * u);
                    p.lineTo(cx - 7.5f * u, cy);
                    p.lineTo(cx - 2 * u, cy + 5 * u);
                    canvas.drawPath(p, paint);
                    break;
                case OPTIMIZE: // 星芒:大四角星 + 右上小星,无文字
                    paint.setStyle(Paint.Style.FILL);
                    Path star = new Path();
                    float sx = cx - 2.5f * u, sy = cy + 1.5f * u, sr = 8.5f * u;
                    star.moveTo(sx, sy - sr);
                    star.quadTo(sx, sy, sx + sr, sy);
                    star.quadTo(sx, sy, sx, sy + sr);
                    star.quadTo(sx, sy, sx - sr, sy);
                    star.quadTo(sx, sy, sx, sy - sr);
                    star.close();
                    canvas.drawPath(star, paint);
                    float tx2 = cx + 6.5f * u, ty2 = cy - 6.5f * u, tr = 3.6f * u;
                    Path small = new Path();
                    small.moveTo(tx2, ty2 - tr);
                    small.quadTo(tx2, ty2, tx2 + tr, ty2);
                    small.quadTo(tx2, ty2, tx2, ty2 + tr);
                    small.quadTo(tx2, ty2, tx2 - tr, ty2);
                    small.quadTo(tx2, ty2, tx2, ty2 - tr);
                    small.close();
                    canvas.drawPath(small, paint);
                    break;
                default:
                    break;
            }
        }
    }
}
