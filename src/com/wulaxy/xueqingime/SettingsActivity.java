package com.wulaxy.xueqingime;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 设置页:启用 / 键盘 / 输入 / 词典 / 语音 / 语音纠错 / 剪贴板与同步 / 数据 / 关于。
 * 悬浮感靠分组容器:左栏一个小浮岛、右侧每组一个白色圆角容器
 * 浮在浅底上,行在容器内用发丝线分隔(不再每行一个大药丸气泡、
 * 阴影叠阴影);页眉纯文字。每个开关/档位都真实生效,没有摆设项。
 */
public class SettingsActivity extends Activity {
    // 与键盘同一色板:主题可切换,每次进设置页重新装载
    private int BLUE = Theme.BLUE;
    private int BLUE_DEEP = Theme.BLUE_DEEP;
    private int INK = Theme.INK;
    private int SUB = Theme.MUTED;
    private int LINE = Theme.LINE;
    private int BG = Theme.BG;
    private int BUBBLE_STROKE = Theme.LINE;
    private int TINT = Theme.TINT;
    private int WARN = Theme.WARN;
    private int DANGER = Theme.DANGER;
    private int KEY_FACE = Theme.KEY_FACE;
    private int CARD = Theme.CARD;
    private int ON_PRIMARY = Theme.ON_PRIMARY;
    private int PAGE_BG = Theme.PAGE_BG;
    private int FIELD_BG = Theme.FIELD_BG;
    private int SWITCH_OFF = Theme.SWITCH_OFF;
    private int ARROW = Theme.ARROW;

    private void assignColors() {
        BLUE = Theme.BLUE;
        BLUE_DEEP = Theme.BLUE_DEEP;
        INK = Theme.INK;
        SUB = Theme.MUTED;
        LINE = Theme.LINE;
        BG = Theme.BG;
        BUBBLE_STROKE = Theme.LINE;
        TINT = Theme.TINT;
        WARN = Theme.WARN;
        DANGER = Theme.DANGER;
        KEY_FACE = Theme.KEY_FACE;
        CARD = Theme.CARD;
        ON_PRIMARY = Theme.ON_PRIMARY;
        PAGE_BG = Theme.PAGE_BG;
        FIELD_BG = Theme.FIELD_BG;
        SWITCH_OFF = Theme.SWITCH_OFF;
        ARROW = Theme.ARROW;
    }

    private static final int REQ_EXPORT = 10;
    private static final int REQ_IMPORT = 11;
    /** 带目标页打开设置(键盘四宫格/语音提示跳对应分类)。 */
    public static final String EXTRA_PAGE = "setting_page";
    private static final String STATE_PAGE = "setting_page_state";
    public static final int PAGE_ENABLE = 0;
    public static final int PAGE_KEYBOARD = 1;
    public static final int PAGE_INPUT = 2;
    public static final int PAGE_DICT = 3;
    public static final int PAGE_VOICE = 4;
    public static final int PAGE_POLISH = 5;
    public static final int PAGE_SYNC = 6;
    public static final int PAGE_DATA = 7;
    public static final int PAGE_ABOUT = 8;
    private static java.lang.ref.WeakReference<SettingsActivity> downloadUi;
    private static SettingsActivity downloadOwner;
    private static String pendingDownloadKind = "";

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView headerStatus;
    private TextView enableStatus;
    private TextView currentStatus;
    private TextView micStatus;
    private TextView voiceComboStatus;
    private TextView basicTierValue;
    private TextView enhancedTierValue;
    private TextView streamTierValue;
    private TextView modelStatus;
    private Button modelButton;
    private Button modelDeleteButton;
    private TextView funStatus;
    private Button funButton;
    private Button funDeleteButton;
    private TextView streamStatus;
    private Button streamButton;
    private Button streamDeleteButton;
    private TextView vadStatus;
    private Button vadButton;
    private Button vadDeleteButton;
    private TextView punctStatus;
    private Button punctButton;
    private Button punctDeleteButton;
    private TextView modelPartStatus;
    private Button modelPartDeleteButton;
    private TextView davStatus;
    private EditText phrasesField;
    private LinearLayout polishList;
    private java.util.List<VoicePolish.Provider> polishDraft =
            new ArrayList<>();
    private final java.util.List<PolishHolder> polishHolders =
            new ArrayList<>();
    private int polishCurrentDraft;
    private EditText polishPrompt;
    private TextView polishStatus;
    private LinearLayout davAccountList;
    private final java.util.List<DavHolder> davHolders =
            new ArrayList<>();
    private java.util.List<WebDavAccounts.Account> davDraft =
            new ArrayList<>();
    private String davCurrentDraft = "";
    private TextView davAccountStatus;

    /** 坚果云账号列表一行:名称/地址/账号/应用密码。 */
    private static final class DavHolder {
        String id;
        EditText name;
        EditText base;
        EditText user;
        EditText pass;
    }

    /** 纠错服务列表一行:类型/名称/地址/模型区域/Key/启停/排序/测试/删除。 */
    private static final class PolishHolder {
        String type;
        EditText name;
        EditText base;
        EditText model;
        EditText key;
        Switch enabled;
    }
    private LinearLayout clipList;
    private TextView crashView;
    // static:退出设置重进是新 Activity,旧下载线程还在跑;
    // 实例字段会让新页面以为没在下载、再点一次并发写同一残文件。
    private static boolean downloading;
    private static String downloadingComponent = "";
    private TextView updateStatus;
    private Button updateButton;
    private EditText hfMirrorField;
    private EditText githubProxyField;
    private TextView sourceStatus;
    // static:切出设置重进是新 Activity,更新检查/下载线程还在跑;
    // 状态放静态,回来按当前设置页恢复按钮/进度/提示。
    private static boolean updateChecking;
    private static boolean updateDownloading;
    private static UpdateCheck.Release pendingUpdate;
    private static UpdateCheck.Release readyUpdate;
    private static java.io.File readyUpdateApk;
    private static String updateStatusText = "";
    private static int updateStatusTone; // 0=SUB 1=BLUE_DEEP 2=WARN
    private static String pendingUpdateNotice = "";
    private static java.lang.ref.WeakReference<SettingsActivity> updateUi;
    // 分类点击切页:左栏分类 + 右侧单页,不再一长页下滑
    private LinearLayout settingRail;
    private FrameLayout settingPageBox;
    private final List<View> settingPages = new ArrayList<>();
    private final List<TextView> settingTabs = new ArrayList<>();
    private int settingPage;
    private LinearLayout currentGroup; // 当前页的行分组容器
    private LinearLayout currentBody; // 当前二级折叠组内容(说明/输入框/按钮进这里)
    // 二级折叠组登记:再点当前一级分类整页全展开/全收起
    private final List<LinearLayout> foldContents = new ArrayList<>();
    private final List<TextView> foldChevrons = new ArrayList<>();
    private final List<Integer> foldPages = new ArrayList<>();
    private boolean settingInitialized;
    private LinearLayout dictList; // 词典分类行容器(排序后重建)
    // 主题:滑动选预设 + 小键盘预览 + 自定义槽
    private SwipePickView themePicker;
    private SwipePickView themeMaterialPicker;
    private ThemePreviewView themePreview;
    private LinearLayout customThemeBox;
    private final EditText[] themeColorFields = new EditText[4];
    private SeekBar themeRadiusBar;
    private TextView themeRadiusValue;
    private TextView themeNote;
    private int ctPrimary;
    private int ctBg;
    private int ctKey;
    private int ctInk;
    private int ctRadius = 8;
    private boolean ctOutline = true;
    private boolean ctShadow = true;
    private boolean themeUiBuilding;
    private String versionName() {
        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return v == null ? "" : "v" + v;
        } catch (Exception e) {
            return "";
        }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.loadTheme(this);
        assignColors();
        CrashLog.install(this);
        // 注意:applySystemBarAppearance 必须在 setContentView 之后,
        // 之前 getInsetsController 会因 DecorView 未建(mDecor=null)
        // 直接 NPE 闪退(0.0.33/0.0.34 真机设置页打不开根因)。
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        // 全页容器一律裁剪到自己边界:此前为保阴影到处关裁剪,
        // 右侧滚动页的卡片滑动时直接画到页眉/左栏上面(真机截图)。
        // 阴影改靠各层内边距/外边距留位,不靠关裁剪。
        // targetSdk 35 全面屏:内容会画到状态栏/挖孔/手势条下面,
        // 必须按系统 inset 避让,不能只靠固定 16dp(真机标题与状态栏重叠)。
        root.setPadding(0, dp(16), 0, dp(12));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int left, top, right, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.statusBars()
                                | WindowInsets.Type.navigationBars()
                                | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime =
                        insets.getInsets(WindowInsets.Type.ime());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = Math.max(bars.bottom, ime.bottom);
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left, top + dp(14), right, bottom + dp(10));
            return WindowInsets.CONSUMED;
        });

        // 页眉纯文字:名称 + 版本 + 一行状态摘要,不做巨型气泡
        LinearLayout headerBubble = new LinearLayout(this);
        headerBubble.setOrientation(LinearLayout.VERTICAL);
        headerBubble.setPadding(dp(6), dp(4), dp(6), dp(2));
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.setMargins(dp(14), 0, dp(14), dp(8));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("雪Touch", 20, INK);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(0, 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView ver = text(versionName(), 12.5f, SUB);
        ver.setPadding(0, 0, 0, 0);
        head.addView(ver);
        headerBubble.addView(head);
        headerStatus = text("", 12.5f, SUB);
        headerStatus.setPadding(0, dp(5), 0, 0);
        headerBubble.addView(headerStatus);
        root.addView(headerBubble, headerLp);

        // 分类栏 + 页面区:点分类切页,每页自己滚动
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setPadding(0, dp(2), 0, 0); // 左栏/卡片顶部阴影留位
        settingRail = new LinearLayout(this);
        settingRail.setOrientation(LinearLayout.VERTICAL);
        settingRail.setPadding(dp(6), dp(6), dp(6), dp(6));
        applyBubble(settingRail, CARD, 20, 2);
        LinearLayout.LayoutParams railLp = new LinearLayout.LayoutParams(
                dp(76), ViewGroup.LayoutParams.WRAP_CONTENT);
        railLp.setMargins(dp(14), dp(2), dp(2), 0);
        box.addView(settingRail, railLp);
        settingPageBox = new FrameLayout(this);
        box.addView(settingPageBox, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        root.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---------- 启用 ----------
        LinearLayout enable = section(root, "启用");
        fold(enable, "启用与权限", true);
        enableStatus = actionRow(enable, "在系统设置里启用", v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        divider(enable);
        currentStatus = actionRow(enable, "切换到雪Touch", v -> {
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });
        divider(enable);
        micStatus = actionRow(enable, "麦克风权限", v -> {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                toast("麦克风权限已经给了");
            } else {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            }
        });

        // ---------- 键盘 ----------
        LinearLayout kb = section(root, "键盘");
        fold(kb, "按键反馈", true);
        switchRow(kb, "按键震动", null,
                () -> Prefs.vibrateOn(this), v -> Prefs.setVibrateOn(this, v));
        divider(kb);
        cycleRow(kb, "震动强度", null,
                () -> ImeSettings.VIBRATE_LABELS[Prefs.vibrateIdx(this)],
                () -> {
                    Prefs.setVibrateIdx(this, ImeSettings.nextIndex(
                            Prefs.vibrateIdx(this), ImeSettings.VIBRATE_MS.length));
                    return ImeSettings.VIBRATE_LABELS[Prefs.vibrateIdx(this)];
                });
        divider(kb);
        switchRow(kb, "按键音", null,
                () -> Prefs.keySoundOn(this), v -> Prefs.setKeySoundOn(this, v));
        fold(kb, "键盘外观", false);
        buildThemeSection(kb);
        divider(kb);
        swipeRow(kb, "键盘高度", null,
                ImeSettings.HEIGHT_LABELS,
                () -> Prefs.heightIdx(this),
                i -> Prefs.setHeightIdx(this, i));
        divider(kb);
        swipeRow(kb, "候选字号", null,
                ImeSettings.CAND_SIZE_LABELS,
                () -> Prefs.candSizeIdx(this),
                i -> Prefs.setCandSizeIdx(this, i));
        divider(kb);
        swipeRow(kb, "候选个数", null,
                new String[]{"10", "20", "30", "50"},
                () -> Prefs.candCountIdx(this),
                i -> Prefs.setCandCountIdx(this, i));
        divider(kb);
        cycleRow(kb, "悬浮宽度", "只影响悬浮键盘;标准=原比例",
                () -> ImeSettings.FLOAT_WIDTH_LABELS[Prefs.floatWidthIdx(this)],
                () -> {
                    Prefs.setFloatWidthIdx(this, ImeSettings.nextIndex(
                            Prefs.floatWidthIdx(this),
                            ImeSettings.FLOAT_WIDTH_LABELS.length));
                    return ImeSettings.FLOAT_WIDTH_LABELS[
                            Prefs.floatWidthIdx(this)];
                });

        // ---------- 输入 ----------
        LinearLayout input = section(root, "输入");
        fold(input, "打字", true);
        switchRow(input, "繁体模式", "候选与语音上屏转繁體",
                () -> Prefs.traditional(this), v -> Prefs.setTraditional(this, v));
        divider(input);
        switchRow(input, "英文自动大写", "句首字母大写",
                () -> Prefs.autoCap(this), v -> Prefs.setAutoCap(this, v));
        divider(input);
        switchRow(input, "双击空格出句号", null,
                () -> Prefs.doubleSpacePeriod(this),
                v -> Prefs.setDoubleSpacePeriod(this, v));
        divider(input);
        switchRow(input, "选词学习", "选过的词下次靠前,随同步带走",
                () -> Prefs.learnOn(this), v -> Prefs.setLearnOn(this, v));
        divider(input);
        switchRow(input, "模糊拼音", "zh/z、in/ing 等音近也能出候选",
                () -> Prefs.fuzzyOn(this), v -> Prefs.setFuzzyOn(this, v));
        divider(input);
        switchRow(input, "模糊错键", "相邻键按偏也低权重补回,不抢正常首选",
                () -> Prefs.keyNeighborOn(this),
                v -> Prefs.setKeyNeighborOn(this, v));
        divider(input);
        cycleRowDyn(input, "双拼方案",
                () -> Shuangpin.fromKey(Prefs.shuangpinScheme(this))
                        == Shuangpin.Scheme.NONE
                        ? "全拼;双拼两键一音节,纯本地解析,不联网"
                        : "两键一音节,纯本地解析,不联网",
                () -> Shuangpin.label(Shuangpin.fromKey(
                        Prefs.shuangpinScheme(this))),
                () -> {
                    Shuangpin.Scheme cur = Shuangpin.fromKey(
                            Prefs.shuangpinScheme(this));
                    Shuangpin.Scheme[] all = Shuangpin.Scheme.values();
                    Shuangpin.Scheme next = all[(cur.ordinal() + 1) % all.length];
                    Prefs.setShuangpinScheme(this, next.key);
                    return Shuangpin.label(next);
                });
        divider(input);
        cycleRowDyn(input, "候选排序",
                () -> ImeSettings.CAND_SORT_SUBS[
                        ImeSettings.clampIndex(Prefs.candSortIdx(this),
                                ImeSettings.CAND_SORT_SUBS.length)],
                () -> ImeSettings.CAND_SORT_LABELS[Prefs.candSortIdx(this)],
                () -> {
                    Prefs.setCandSortIdx(this, ImeSettings.nextIndex(
                            Prefs.candSortIdx(this),
                            ImeSettings.CAND_SORT_LABELS.length));
                    return ImeSettings.CAND_SORT_LABELS[Prefs.candSortIdx(this)];
                });
        fold(input, "手势与长按", false);
        cycleRow(input, "上滑/下滑灵敏度", null,
                () -> ImeSettings.SWIPE_LABELS[Prefs.swipeIdx(this)],
                () -> {
                    Prefs.setSwipeIdx(this, ImeSettings.nextIndex(
                            Prefs.swipeIdx(this), ImeSettings.SWIPE_DP.length));
                    return ImeSettings.SWIPE_LABELS[Prefs.swipeIdx(this)];
                });
        divider(input);
        cycleRow(input, "长按空格说话", "按住多久开始录音",
                () -> ImeSettings.LONG_PRESS_LABELS[Prefs.longPressIdx(this)]
                        + " · " + ImeSettings.longPressMs(Prefs.longPressIdx(this)) + "ms",
                () -> {
                    Prefs.setLongPressIdx(this, ImeSettings.nextIndex(
                            Prefs.longPressIdx(this), ImeSettings.LONG_PRESS_MS.length));
                    return ImeSettings.LONG_PRESS_LABELS[Prefs.longPressIdx(this)]
                            + " · " + ImeSettings.longPressMs(Prefs.longPressIdx(this))
                            + "ms";
                });
        fold(input, "常用短语", false);
        phrasesField = promptField(input, "常用短语 · 每行一句,空闲时顶栏显示",
                Prefs.phrasesRaw(this), "每行一句,如:好的", 3);
        buttonRow(input, button("保存短语", true, v -> {
            Prefs.setPhrases(this, phrasesField.getText().toString());
            phrasesField.setText(Prefs.phrasesRaw(this));
        }));

        // ---------- 词典分类:开关 + 优先级排序 ----------
        LinearLayout dictSec = section(root, "词典");
        fold(dictSec, "分类开关与排序", true);
        dictList = new LinearLayout(this);
        dictList.setOrientation(LinearLayout.VERTICAL);
        currentGroup.addView(dictList);
        buildDictRows();
        note(dictSec, "越靠前越优先;关掉只影响这类专有词。");

        // ---------- 语音:按位置定义组合,每槽一个容器 ----------
        // 槽位固定:识别模型(基础/增强/流式三选一) -> VAD 切段/拒识 -> 标点。
        // 每件单独下载/删除,不再把 VAD/标点捆进识别模型包里;
        // 切换识别模型先确认,点一下不直接生效。
        LinearLayout voiceSec = section(root, "语音");
        fold(voiceSec, "当前组合", true);
        voiceComboStatus = note(voiceSec, "");
        note(voiceSec, "长按空格说话,松手出字,上滑取消。录音只在本机识别,不上传。");
        divider(voiceSec);
        cycleRowDyn(voiceSec, "语音模型常驻",
                () -> ImeSettings.VOICE_KEEP_SUBS[Prefs.voiceModelKeep(this)],
                () -> ImeSettings.VOICE_KEEP_LABELS[Prefs.voiceModelKeep(this)],
                () -> {
                    int next = ImeSettings.nextIndex(
                            Prefs.voiceModelKeep(this),
                            ImeSettings.VOICE_KEEP_LABELS.length);
                    Prefs.setVoiceModelKeep(this, next);
                    VoiceEngine.applyKeepPolicy(); // 切换选项立即生效
                    return ImeSettings.VOICE_KEEP_LABELS[next];
                });

        fold(voiceSec, "识别模型 · 基础 Paraformer",
                Prefs.voiceTier(this) == VoiceTier.BASIC);
        basicTierValue = actionRow(voiceSec, "使用基础模型",
                v -> confirmVoiceTier(VoiceTier.BASIC));
        divider(voiceSec);
        modelStatus = note(voiceSec, "");
        modelButton = button("", true, v -> downloadComponent("basic"));
        modelDeleteButton = button("删除基础模型", false, v ->
                confirm("删除基础模型?",
                        "只删 Paraformer 识别模型,不动 VAD 和本地标点。"
                                + "重新下载约 232MB。"
                                + (Prefs.voiceTier(this) == VoiceTier.BASIC
                                        && (Prefs.funReady(this)
                                                || Prefs.streamReady(this))
                                        ? "删后自动切到已就绪的离线/流式模型。"
                                        : ""),
                        () -> {
                            boolean a = Prefs.modelFile(this).delete();
                            boolean b = Prefs.tokensFile(this).delete();
                            Prefs.modelGeneration++;
                            if (Prefs.voiceTier(this) == VoiceTier.BASIC) {
                                if (Prefs.funReady(this)) {
                                    Prefs.setVoiceTier(this, VoiceTier.ENHANCED);
                                    VoiceEngine.onModelSwitched();
                                } else if (Prefs.streamReady(this)) {
                                    Prefs.setVoiceTier(this, VoiceTier.STREAM);
                                    VoiceEngine.onModelSwitched();
                                }
                            }
                            refreshModelStatus();
                            toast(a || b ? "基础模型已删除" : "没有可删的基础模型");
                        }));
        modelDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, modelButton, modelDeleteButton);
        note(voiceSec, "出字快,普通话为主。标点靠下面单独的本地标点组件。");

        fold(voiceSec, "识别模型 · 增强 Fun-ASR-Nano",
                Prefs.voiceTier(this) == VoiceTier.ENHANCED);
        enhancedTierValue = actionRow(voiceSec, "使用增强模型",
                v -> confirmVoiceTier(VoiceTier.ENHANCED));
        divider(voiceSec);
        funStatus = note(voiceSec, "");
        funButton = button("", true, v -> downloadComponent("enhanced"));
        funDeleteButton = button("删除增强模型", false, v ->
                confirm("删除增强模型?",
                        "只删 Fun-ASR-Nano 识别模型,不动基础模型、VAD 和本地标点。"
                                + "删后自动切回已就绪的离线/流式模型,重新下载约 963MB。",
                        () -> {
                            long n = Prefs.deleteFunModel(this);
                            VoiceEngine.onModelSwitched();
                            refreshModelStatus();
                            toast(n > 0 ? "增强模型已删除" : "没有可删的增强模型");
                        }));
        funDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, funButton, funDeleteButton);
        note(voiceSec, "更智能:方言/中英混说/自带标点,出字稍慢。");

        fold(voiceSec, "识别模型 · 流式 Paraformer",
                Prefs.voiceTier(this) == VoiceTier.STREAM);
        streamTierValue = actionRow(voiceSec, "使用流式模型",
                v -> confirmVoiceTier(VoiceTier.STREAM));
        divider(voiceSec);
        streamStatus = note(voiceSec, "");
        streamButton = button("", true, v -> downloadComponent("stream"));
        streamDeleteButton = button("删除流式模型", false, v ->
                confirm("删除流式模型?",
                        "只删流式 Paraformer 模型,不动基础/增强模型、VAD 和本地标点。"
                                + "删后自动切回已就绪的离线模型,重新下载约 226MB。",
                        () -> {
                            long n = Prefs.deleteStreamModel(this);
                            VoiceEngine.onModelSwitched();
                            refreshModelStatus();
                            toast(n > 0 ? "流式模型已删除" : "没有可删的流式模型");
                        }));
        streamDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, streamButton, streamDeleteButton);
        note(voiceSec, "边说边出字,松手用同一流定稿;普通话/中英混说,标点靠本地标点组件。");

        fold(voiceSec, "VAD 切段 · Silero", false);
        vadStatus = note(voiceSec, "");
        vadButton = button("", true, v -> downloadComponent("vad"));
        vadDeleteButton = button("删除 VAD", false, v ->
                confirm("删除 VAD?",
                        "只删 Silero VAD 切段组件,识别模型不动。"
                                + "删后自动退回能量 VAD 切段,重新下载约 0.6MB。",
                        () -> {
                            boolean a = Prefs.vadFile(this).delete();
                            Prefs.modelGeneration++;
                            refreshModelStatus();
                            toast(a ? "VAD 已删除" : "没有可删的 VAD");
                        }));
        vadDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, vadButton, vadDeleteButton);
        note(voiceSec, "三档共享:离线档切段,流式档做拒识守卫;没下载时用能量 VAD 兜底。");

        fold(voiceSec, "本地标点 · 基础档用", false);
        punctStatus = note(voiceSec, "");
        punctButton = button("", true, v -> downloadComponent("punct"));
        punctDeleteButton = button("删除本地标点", false, v ->
                confirm("删除本地标点?",
                        "只删本地标点组件,识别模型和 VAD 不动。"
                                + "删后基础档识别结果不加标点;增强档自带标点不受影响。"
                                + "重新下载约 72MB。",
                        () -> {
                            boolean a = Prefs.punctFile(this).delete();
                            Prefs.modelGeneration++;
                            refreshModelStatus();
                            toast(a ? "本地标点已删除" : "没有可删的本地标点");
                        }));
        punctDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, punctButton, punctDeleteButton);
        note(voiceSec, "只给基础/流式 Paraformer 断句加标点;增强 Fun-ASR-Nano 自带标点,不叠这一件。");

        fold(voiceSec, "下载残文件", false);
        modelPartStatus = note(voiceSec, "");
        modelPartDeleteButton = button("删除残文件", false, v ->
                confirm("删除下载残文件?",
                        "删掉没下完的半成品和旧残留,已下好的完整组件不动。"
                                + "之后下载要从头开始。",
                        () -> {
                            long n = Prefs.deleteModelResiduals(this);
                            refreshModelStatus();
                            toast(n > 0 ? String.format(Locale.CHINA,
                                    "残文件已删除 · %.0fMB", n / 1048576.0)
                                    : "没有残文件");
                        }));
        modelPartDeleteButton.setTextColor(DANGER);
        buttonRow(voiceSec, modelPartDeleteButton);

        // ---------- 语音纠错(云端,默认关) ----------
        LinearLayout polishSec = section(root, "语音纠错");
        fold(polishSec, "云端纠错", true);
        switchRow(polishSec, "云端纠错", "默认关 · 开启后语音文字发到所填服务",
                () -> Prefs.polishOn(this), v -> {
                    Prefs.setPolishOn(this, v);
                    refreshHeaderStatus();
                });
        fold(polishSec, "服务配置", false);
        note(polishSec, "纠错与翻译共用这份多配置列表:每套可命名保存名称/类型/地址/"
                + "模型或区域/API Key/启停,可新增、编辑、删除(删除前确认)、"
                + "排序、测试、切换当前;当前使用的那套决定实际请求,其余配置"
                + "保存备用,切换当前即生效(旧的按顺序依次试逻辑保留为故障转移"
                + "纯逻辑,不再自动换用其它 Key)。云端纠错只挑大模型套且失败"
                + "保留本地原文;翻译专用类型(DeepL/微软/火山/腾讯)只用于翻译,"
                + "全挂或没配时用免费服务兜底(可在下面关闭;首次使用前会提示文本"
                + "将发往第三方,确认后记住)。每套 Key 随完全体备份到坚果云,"
                + "日志只记套名/状态/耗时,不记 Key 和原文。");
        switchRow(polishSec, "翻译免费兜底",
                "全挂或没配时用 SimplyTranslate / MyMemory；首次使用前确认，文本会发往第三方",
                () -> Prefs.translateFreeOn(this), v -> {
                    Prefs.setTranslateFreeOn(this, v);
                });
        polishDraft = VoicePolish.copyProviders(Prefs.polishProviders(this));
        polishCurrentDraft = Prefs.polishCurrent(this);
        polishList = new LinearLayout(this);
        polishList.setOrientation(LinearLayout.VERTICAL);
        currentBody.addView(polishList);
        buildPolishRows(polishSec);
        buttonRow(polishSec,
                button("添加一套", false, v -> {
                    collectPolishDraft();
                    polishDraft.add(new VoicePolish.Provider(
                            "服务" + (polishDraft.size() + 1),
                            "", "", "", true));
                    buildPolishRows(polishSec);
                    polishStatus.setText("已新增一套「"
                            + currentPolishName() + "」,填好后点保存");
                }),
                button("保存", true, v -> {
                    savePolish();
                    polishStatus.setText("已保存 " + polishDraft.size()
                            + " 套,当前使用「" + currentPolishName() + "」");
                }));
        polishPrompt = promptField(polishSec, "提示词 · 清空用默认",
                Prefs.polishPrompt(this), VoicePolish.DEFAULT_PROMPT, 3);
        buttonRow(polishSec,
                button("恢复提示词", false, v -> {
                    polishPrompt.setText(VoicePolish.DEFAULT_PROMPT);
                    savePolish();
                }));
        polishStatus = statusText(polishSec);
        note(polishSec, "大模型走 OpenAI 兼容格式(预设智谱 GLM),同时用于纠错和翻译;"
                + "专用翻译按对应云厂商参数填。录音不上传,密码框和翻译模式不发给纠错。");

        // ---------- 剪贴板与同步 ----------
        LinearLayout syncSec = section(root, "剪贴板与同步");
        fold(syncSec, "同步设置", true);
        note(syncSec, "自动同步已关闭，全部手动：定时、打开键盘、复制、下载合并后都不会自动拉取或上传 clipboard.json 与图片；只有点下面「同步剪贴板与坚果云」或单条「上传到坚果云(仅此条)」才访问坚果云。完全体备份另算。");
        divider(syncSec);
        cycleRow(syncSec, "历史条数上限", null,
                () -> String.valueOf(Prefs.clipMax(this)),
                () -> {
                    Prefs.setClipMaxIdx(this, ImeSettings.nextIndex(
                            Prefs.clipMaxIdx(this), ImeSettings.CLIP_MAXES.length));
                    Prefs.saveClipboard(this, Prefs.clipboard(this));
                    refreshClipList();
                    return String.valueOf(Prefs.clipMax(this));
                });
        divider(syncSec);
        cycleRow(syncSec, "历史保留时长", null,
                () -> ImeSettings.CLIP_KEEP_LABELS[Prefs.clipKeepIdx(this)],
                () -> {
                    Prefs.setClipKeepIdx(this, ImeSettings.nextIndex(
                            Prefs.clipKeepIdx(this), ImeSettings.CLIP_KEEP_DAYS.length));
                    Prefs.saveClipboard(this, Prefs.clipboard(this));
                    refreshClipList();
                    return ImeSettings.CLIP_KEEP_LABELS[Prefs.clipKeepIdx(this)];
                });
        fold(syncSec, "坚果云账号", false);
        note(syncSec, "可保存多组坚果云/WebDAV 命名账号(名称/地址/账号/应用密码),"
                + "当前使用的那组决定剪贴板手动同步、完全体备份上传/恢复与同步状态"
                + "显示;切换当前即生效。旧单账号设置自动迁移成第一组并设为当前。"
                + "每套应用密码随完全体备份明文保存,日志不记密码。");
        davDraft = WebDavAccounts.copyAccounts(Prefs.davAccounts(this));
        davCurrentDraft = Prefs.davCurrentId(this);
        davAccountList = new LinearLayout(this);
        davAccountList.setOrientation(LinearLayout.VERTICAL);
        currentBody.addView(davAccountList);
        davAccountStatus = statusText(syncSec);
        buildDavRows(syncSec);
        buttonRow(syncSec,
                button("新增账号", false, v -> {
                    collectDavDraft();
                    String id = WebDavAccounts.nextId(davDraft);
                    davDraft.add(new WebDavAccounts.Account(id,
                            "账号" + (davDraft.size() + 1),
                            WebDavClient.DEFAULT_BASE, "", ""));
                    buildDavRows(syncSec);
                    davAccountStatus.setText("已新增账号「"
                            + currentDavName()
                            + "」,填好后点保存或设为当前");
                }),
                button("保存账号列表", true, v -> {
                    collectDavDraft();
                    saveDavDraft();
                    davAccountStatus.setText("已保存 " + davDraft.size()
                            + " 个账号,当前使用「" + currentDavName() + "」");
                    refreshHeaderStatus();
                    refreshSyncStatus();
                }));
        buttonRow(syncSec,
                button("同步剪贴板与坚果云", false, v -> {
                    saveDavDraft();
                    confirm("手动同步剪贴板与坚果云?",
                            "使用当前账号「" + currentDavName() + "」:手动从坚果云拉取云端条目/墓碑合并;内容有变化才推送,"
                                    + "内容未变自动跳过上传,不耗额度。"
                                    + "推送本机云端变更到坚果云(xueqing-ime/clipboard.json与images/);"
                                    + "日常只处理手动上传过的云端条目;"
                                    + "本地条目和本地图片不上传,也不改完全体备份文件。",
                            () -> {
                                davStatus.setText("正在同步剪贴板…");
                                new SyncManager(this).pull(msg -> main.post(() -> {
                                    davStatus.setText(msg + "\n" + clipSyncText());
                                    refreshClipList();
                                }));
                            });
                }));
        davStatus = statusText(syncSec);
        note(syncSec, "这里只管剪贴板与坚果云的手动同步(拉取+按需推送,自动同步已关闭、全部手动):复制只记本地,"
                + "长按卡片进入多选,只选 1 条点「单条操作」再选「上传到坚果云(仅此条)」"
                + "才上传(含图片,单图上限 5MB),本地保留、云端多一份;"
                + "「移出云端(只删云端)」只删云端副本,「删除本地副本(云端保留)」只删本地副本。"
                + "本地条目和纯本地图片不会自动上传。"
                + "完全体备份是另一件事,在「数据」页单独导出/上传备份文件。"
                + "应用密码在坚果云网页版 → 账户信息 → 安全选项 → 第三方应用管理里生成。");
        fold(syncSec, "剪贴板历史", false);
        clipList = new LinearLayout(this);
        clipList.setOrientation(LinearLayout.VERTICAL);
        currentBody.addView(clipList);

        // ---------- 数据 ----------
        LinearLayout data = section(root, "数据");
        fold(data, "清理", false);
        actionRow(data, "清空学习数据", v ->
                confirm("清空学习数据?", "选过的词不再靠前,同步过的其它设备下次同步可能带回来。",
                        () -> {
                            Prefs.clearUserWords(this);
                        }));
        divider(data);
        actionRow(data, "清空最近表情", v ->
                confirm("清空最近表情?", "只清空表情面板与空闲栏的最近使用顺序,常用表情保留。",
                        () -> Prefs.clearRecentEmoji(this)));
        divider(data);
        actionRow(data, "清空剪贴板历史", v ->
                confirm("清空剪贴板历史?", "只清这台手机的记录和图片文件,云端条目下次同步会拉回来。",
                        () -> {
                            Prefs.saveClipAll(this, ClipboardData.merge(null, null),
                                    new java.util.ArrayList<>(), Prefs.tombstones(this));
                            ClipImages.cleanup(this, new java.util.ArrayList<>());
                            refreshClipList();
                        }));
        fold(data, "备份文件", true);
        actionRow(data, "导出备份文件到本机", v ->
                confirm("导出备份文件到本机?",
                        "会生成一个备份文件,保存位置由你在下一步选择(只存在本机,"
                                + "不上传云端)。文件含全部设置、学习、短语、剪贴板"
                                + "本地+云端条目元数据、多套纠错/翻译配置(含 API Key 与当前项)、"
                                + "多组坚果云账号(含应用密码与当前账号),明文。"
                                + "谁拿到这个文件谁能看能用,不要发给别人、不要传网盘公开链接。"
                                + "图片文件本体不在导出文件里(只含条目信息)。",
                        () -> {
                            saveDavDraft();
                            savePolish();
                            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                            i.addCategory(Intent.CATEGORY_OPENABLE);
                            i.setType("application/json");
                            i.putExtra(Intent.EXTRA_TITLE,
                                    "xueqing-ime-backup.json");
                            startActivityForResult(i, REQ_EXPORT);
                        }));
        divider(data);
        actionRow(data, "从备份文件恢复", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_IMPORT);
        });
        fold(data, "日志(最新在最下面)", false);
        crashView = text("", 11, SUB);
        crashView.setTypeface(Typeface.MONOSPACE);
        crashView.setMaxLines(12);
        crashView.setEllipsize(TextUtils.TruncateAt.END);
        crashView.setBackground(roundedBg(FIELD_BG, 0, 12));
        crashView.setPadding(dp(14), dp(12), dp(14), dp(12));
        currentBody.addView(crashView);
        buttonRow(data,
                button("复制日志", false, v -> {
                    String log = CrashLog.read(this);
                    if (log.isEmpty()) { toast("没有日志记录"); return; }
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(
                                android.content.ClipData.newPlainText("crash", log));
                        toast("已复制,发给雪青看");
                    }
                }),
                button("清空日志", false, v -> {
                    CrashLog.clear(this);
                    refreshCrash();
                }));
        fold(data, "坚果云完全体备份", true);
        actionRow(data, "上传完全体备份到坚果云", v -> {
            saveDavDraft();
            savePolish();
            if (!Prefs.webdavConfigured(this)) {
                toast("先在同步页填坚果云账号和应用密码,并设为当前账号");
                return;
            }
            confirm("上传完全体备份到坚果云?",
                    "会用当前账号「" + currentDavName() + "」把 backup.json 上传到你的坚果云 xueqing-ime/,并把已在云端"
                            + "(手动上传过)的图片文件传到 xueqing-ime/images/。"
                            + "backup.json 含全部设置、学习、短语、剪贴板本地+云端"
                            + "条目元数据、多套纠错/翻译配置(含 API Key 与当前项)、"
                            + "多组坚果云账号(含应用密码与当前账号),明文。"
                            + "纯本地图片文件(没手动上传过的)不自动上传,只留本机。"
                            + "账号或应用密码泄露,对方就能看到这些。",
                    () -> {
                        final String account = currentDavName();
                        toast("正在上传完全体备份…");
                        new Thread(() -> {
                            try {
                                WebDavClient dav = Prefs.webdav(this);
                                // 只传已在云端(手动上传过)的图片;纯本地图片
                                // 不自动上传,留在本机。backup.json 最后传。
                                int cloudImgs = 0;
                                int localSkipped = 0;
                                for (ClipboardData.ImageEntry e
                                        : Prefs.clipImages(this)) {
                                    if (!e.cloud) {
                                        localSkipped++;
                                        continue;
                                    }
                                    byte[] imgData = ClipImages
                                            .readBytesForBackup(this, e);
                                    if (imgData != null) {
                                        dav.uploadImage(e.fileName(), imgData,
                                                e.mime);
                                        cloudImgs++;
                                    }
                                }
                                dav.uploadFile(WebDavClient.BACKUP_FILE,
                                        Prefs.exportBackup(this), null);
                                final int doneImgs = cloudImgs;
                                final int skipped = localSkipped;
                                main.post(() -> toast("已上传完全体备份到坚果云(当前账号「"
                                        + account + "」):"
                                        + "云端图片 " + doneImgs + " 张"
                                        + (skipped > 0
                                                ? ",纯本地图片 " + skipped
                                                        + " 张未上传(留本机)"
                                                : "")));
                            } catch (Exception e) {
                                main.post(() -> toast("备份上传失败:"
                                        + e.getMessage()));
                            }
                        }).start();
                    });
        });
        divider(data);
        actionRow(data, "从坚果云备份恢复", v -> {
            saveDavDraft();
            if (!Prefs.webdavConfigured(this)) {
                toast("先在同步页填坚果云账号和应用密码,并设为当前账号");
                return;
            }
            confirm("从坚果云备份恢复?",
                    "会用当前账号「" + currentDavName() + "」下载你坚果云里的 backup.json:设置、"
                            + "纠错/翻译多配置(含 API Key 与当前项)、坚果云多账号列表与当前账号会被备份覆盖;"
                            + "学习、统计、剪贴板本地+云端"
                            + "条目按条合并(本机独有的保留,同文取新的状态);"
                            + "备份里缺失的云端图片自动下载。不影响日常剪贴板同步规则。",
                    () -> new Thread(() -> {
                        try {
                            WebDavClient dav = Prefs.webdav(this);
                            WebDavClient.RemoteFile f = dav
                                    .downloadFile(WebDavClient.BACKUP_FILE);
                            if (f == null) {
                                main.post(() -> toast("坚果云里还没有备份文件"));
                                return;
                            }
                            String msg = Prefs.importBackup(this, f.body);
                            int imgs = 0;
                            for (ClipboardData.ImageEntry e
                                    : Prefs.clipImages(this)) {
                                if (ClipImages.file(this, e).exists()) {
                                    continue;
                                }
                                byte[] imgData = dav.downloadImage(e.fileName(),
                                        ClipboardData.IMAGE_LOCAL_MAX_BYTES);
                                if (imgData != null && ClipImages
                                        .saveBytesForBackup(this, e, imgData)) {
                                    imgs++;
                                }
                            }
                            String done = msg + (imgs > 0
                                    ? "图片补回 " + imgs + " 张。" : "");
                            main.post(() -> {
                                toast(done);
                                recreate(); // 设置已变,整页按新值重画
                            });
                        } catch (Exception e) {
                            main.post(() -> toast("备份恢复失败:" + e.getMessage()));
                        }
                    }).start());
        });
        note(data, "完全体备份含全部设置、学习、短语、表情统计、"
                + "剪贴板本地+云端条目元数据、多套纠错/翻译配置(含 API Key 与当前项)、"
                + "多组坚果云账号(含应用密码与当前账号),"
                + "明文存你自己的坚果云;账号泄露对方全能看到。"
                + "图片文件只上传已在云端(手动上传过)的,纯本地图片不自动上传。"
                + "日常同步仍只同步手动选的云端条目,且只用当前选中的坚果云账号。");

        // ---------- 关于 ----------
        LinearLayout about = section(root, "关于");
        fold(about, "更新", true);
        updateStatus = note(about, defaultUpdateStatusText());
        updateButton = button("检查更新", true, v -> onUpdateButton());
        buttonRow(about, updateButton);
        note(about, "下载源(可选):留空用官方源,只接受 https://,不会自动改源;"
                + "只影响语音模型与更新包下载。下载只允许 HTTPS,重定向不降级;"
                + "模型与更新包有可信官方 SHA-256 时校验,失败会明说并删除坏文件。");
        hfMirrorField = field(about,
                "HuggingFace 镜像地址(可选,如 https://hf-mirror.com)",
                Prefs.hfMirror(this), false);
        githubProxyField = field(about,
                "GitHub 下载代理前缀(可选,只用于更新包/VAD 下载)",
                Prefs.githubProxy(this), false);
        sourceStatus = statusText(about);
        buttonRow(about, button("保存下载源", true, v -> saveDownloadSource()));
        fold(about, "说明", false);
        note(about, "打字、拼音、语音识别全在本地。联网只有三件,都可关:"
                + "剪贴板同步到自己的坚果云;翻译把原文发到翻译服务(免费兜底首次"
                + "使用前会提示文本将发往第三方,可在服务配置关闭);"
                + "语音纠错开启后把语音文字发到所填模型服务。"
                + "密码框不读剪贴板历史、不学习、不发云端。");
        note(about, "开源组件:sherpa-onnx(Apache-2.0)、Paraformer-zh、"
                + "pinyin-data(MIT)、jieba 词频(MIT)、OpenCC 简繁表(Apache-2.0)。");

        int initialPage = savedInstanceState != null
                && savedInstanceState.containsKey(STATE_PAGE)
                ? savedInstanceState.getInt(STATE_PAGE)
                : getIntent() == null ? 0
                : getIntent().getIntExtra(EXTRA_PAGE, 0);
        selectSettingPage(Math.max(0,
                Math.min(settingPages.size() - 1, initialPage)));
        setContentView(root);
        applySystemBarAppearance();
        root.requestApplyInsets();
        refreshAll();
    }

    /** 浅色底配深色状态栏/导航栏图标;深色主题反过来配浅色图标。 */
    private void applySystemBarAppearance() {
        Window w = getWindow();
        boolean dark = Theme.luminance(BG) < 0.35;
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController
                                .APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(dark ? 0 : light, light);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (!dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        downloadUi = new java.lang.ref.WeakReference<>(this);
        updateUi = new java.lang.ref.WeakReference<>(this);
        refreshAll();
        if (!pendingDownloadKind.isEmpty()) {
            String kind = pendingDownloadKind;
            pendingDownloadKind = "";
            handleDownloadDone(kind);
        }
        if (!pendingUpdateNotice.isEmpty()) {
            String notice = pendingUpdateNotice;
            pendingUpdateNotice = "";
            toast(notice);
        }
    }

    @Override
    protected void onPause() {
        if (downloadUi != null && downloadUi.get() == this) {
            downloadUi = null;
        }
        if (updateUi != null && updateUi.get() == this) {
            updateUi = null;
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (downloadUi != null && downloadUi.get() == this) {
            downloadUi = null;
        }
        if (updateUi != null && updateUi.get() == this) {
            updateUi = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PAGE, settingPage);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && settingInitialized) {
            int page = intent.getIntExtra(EXTRA_PAGE, settingPage);
            selectSettingPage(Math.max(0,
                    Math.min(settingPages.size() - 1, page)));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions,
                grantResults);
        refreshEnableStatus();
        refreshHeaderStatus();
    }

    private void refreshAll() {
        refreshEnableStatus();
        refreshModelStatus();
        refreshClipList();
        refreshCrash();
        refreshHeaderStatus();
        refreshSyncStatus();
        applyUpdateUi();
    }

    /** 设置页同步状态:上次成功同步时间 + 待上传数量。 */
    private String clipSyncText() {
        int pending = ClipboardData.pendingCount(Prefs.clipboard(this),
                Prefs.clipImages(this), Prefs.tombstones(this));
        String summary = ClipSyncStatus.summary(Prefs.webdavConfigured(this),
                Prefs.clipLastSync(this), pending, Prefs.clipSyncNote(this));
        String account = Prefs.webdavAccountName(this);
        if (Prefs.webdavConfigured(this) && !account.isEmpty()) {
            summary += "\n当前账号:" + account;
        }
        return summary;
    }

    private void refreshSyncStatus() {
        if (davStatus != null) {
            CharSequence cur = davStatus.getText();
            if (cur == null || !(cur.toString().startsWith("测试中")
                    || cur.toString().startsWith("正在同步"))) {
                davStatus.setText(clipSyncText());
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IllegalStateException("打不开文件");
                    out.write(Prefs.exportBackup(this)
                            .getBytes(StandardCharsets.UTF_8));
                    main.post(() -> toast("备份文件已导出到所选位置"));
                } catch (Exception e) {
                    main.post(() -> toast("导出失败:" + e.getMessage()));
                }
            }).start();
        } else if (requestCode == REQ_IMPORT) {
            confirm("从备份文件恢复?",
                    "会用所选备份文件恢复:设置、纠错/翻译多配置(含 API Key 与当前项)、"
                            + "坚果云多账号列表与当前账号会被备份覆盖;学习、统计、剪贴板"
                            + "本地+云端条目按条合并,本机独有的保留。",
                    () -> importBackupFile(uri));
        }
    }

    private void importBackupFile(Uri uri) {
        new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IllegalStateException("打不开文件");
                    ByteArrayOutputStream buf = new ByteArrayOutputStream();
                    byte[] chunk = new byte[16384];
                    int n;
                    while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
                    String msg = Prefs.importBackup(this,
                            new String(buf.toByteArray(), StandardCharsets.UTF_8));
                    main.post(() -> {
                        toast(msg);
                        recreate(); // 设置已变,整页按新值重画
                    });
                } catch (Exception e) {
                    main.post(() -> toast("从备份文件恢复失败:" + e.getMessage()));
                }
            }).start();
    }

    private void confirm(String title, String msg, Runnable ok) {
        ThemeDialog.show(this, title, msg, ok);
    }

    /** 启用三行状态:已启用/当前输入法/麦克风,一眼可辨。 */
    private void refreshEnableStatus() {
        if (enableStatus == null) return;
        boolean enabled = false;
        InputMethodManager imm =
                (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (getPackageName().equals(info.getPackageName())) enabled = true;
            }
        }
        String current = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean isCurrent = current != null && current.startsWith(getPackageName());
        boolean mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        setStatus(enableStatus, enabled ? "已启用" : "未启用", enabled);
        setStatus(currentStatus, isCurrent ? "当前" : "未切换", isCurrent);
        setStatus(micStatus, mic ? "已授权" : "未授权", mic);
    }

    private void setStatus(TextView t, String s, boolean ok) {
        if (t == null) return;
        t.setText(s);
        t.setTextColor(ok ? BLUE_DEEP : WARN);
    }

    private void refreshHeaderStatus() {
        if (headerStatus == null) return;
        String model = Prefs.voiceReady(this)
                ? "语音" + VoiceTier.label(Prefs.effectiveTier(this)) + "档已就绪"
                : "语音模型未下载";
        boolean sync = Prefs.webdavConfigured(this);
        String account = Prefs.webdavAccountName(this);
        headerStatus.setText(model + " · 同步" + (sync
                        ? "已配置(" + account + ")" : "未配置")
                + " · 云端纠错" + (Prefs.polishOn(this) ? "开" : "关"));
    }

    private void refreshCrash() {
        if (crashView == null) return;
        String log = CrashLog.read(this);
        // 只露最后 12 行:旧版取尾部 3000 字再截前 8 行,
        // 看到的永远不是最新那条
        crashView.setText(log.isEmpty() ? "没有日志记录。"
                : CrashLog.tailLines(log, 12));
    }

    private void savePolish() {
        collectPolishDraft();
        polishCurrentDraft = VoicePolish.clampCurrent(
                polishCurrentDraft, polishDraft.size());
        Prefs.savePolishProviders(this, polishDraft,
                polishPrompt == null ? Prefs.polishPrompt(this)
                        : polishPrompt.getText().toString(),
                polishCurrentDraft);
    }

    private String currentPolishName() {
        int idx = VoicePolish.clampCurrent(polishCurrentDraft,
                polishDraft.size());
        if (idx < 0) return "无";
        VoicePolish.Provider p = polishDraft.get(idx);
        return p.name == null || p.name.isEmpty()
                ? "服务" + (idx + 1) : p.name;
    }

    /** 保存用户显式填写的下载源;非法(非 https://)不保存并明说。 */
    private void saveDownloadSource() {
        String hfRaw = hfMirrorField == null ? ""
                : hfMirrorField.getText().toString().trim();
        String ghRaw = githubProxyField == null ? ""
                : githubProxyField.getText().toString().trim();
        if (!hfRaw.isEmpty() && DownloadPolicy.normalizeMirror(hfRaw).isEmpty()) {
            sourceStatus.setText("HF 镜像必须是 https:// 地址,未保存");
            return;
        }
        if (!ghRaw.isEmpty()
                && DownloadPolicy.normalizeGithubProxy(ghRaw).isEmpty()) {
            sourceStatus.setText("GitHub 代理前缀必须是 https:// 地址,未保存");
            return;
        }
        Prefs.setHfMirror(this, hfRaw);
        Prefs.setGithubProxy(this, ghRaw);
        sourceStatus.setText("已保存:HF 镜像 "
                + (Prefs.hfMirror(this).isEmpty() ? "官方源" : Prefs.hfMirror(this))
                + ";GitHub 代理 "
                + (Prefs.githubProxy(this).isEmpty()
                        ? "官方直连" : Prefs.githubProxy(this)));
    }

    /** 把列表输入框收集回草稿,增删/排序/测试/保存前调用。 */
    private void collectPolishDraft() {
        if (polishHolders.isEmpty()) return;
        java.util.List<VoicePolish.Provider> out = new ArrayList<>();
        for (PolishHolder h : polishHolders) {
            out.add(new VoicePolish.Provider(
                    h.name.getText().toString(),
                    h.type == null ? VoicePolish.TYPE_LLM : h.type,
                    h.base.getText().toString(),
                    h.model.getText().toString(),
                    h.key.getText().toString(),
                    h.enabled.isChecked()));
        }
        polishDraft = out;
    }

    /** 服务配置列表行:序号标题+当前标记+名称/类型/地址/模型/Key+启停/切换当前/排序/测试/删除。 */
    private void buildPolishRows(LinearLayout polishSec) {
        if (polishList == null) return;
        polishList.removeAllViews();
        polishHolders.clear();
        polishCurrentDraft = VoicePolish.clampCurrent(
                polishCurrentDraft, polishDraft.size());
        LinearLayout savedGroup = currentGroup;
        LinearLayout savedBody = currentBody;
        currentGroup = polishList;
        currentBody = polishList;
        for (int i = 0; i < polishDraft.size(); i++) {
            final int idx = i;
            VoicePolish.Provider provider = polishDraft.get(i);
            boolean current = i == polishCurrentDraft;
            if (i > 0) divider(polishList);
            String shown = provider.name == null || provider.name.isEmpty()
                    ? "服务" + (i + 1) : provider.name;
            TextView title = text((i + 1) + " · " + shown
                    + (current ? " (当前使用)" : ""), 13,
                    current ? BLUE_DEEP : SUB);
            title.setPadding(dp(14), dp(8), dp(14), dp(0));
            title.setSelected(current);
            title.setContentDescription((current ? "当前使用 · " : "")
                    + "服务配置 " + shown);
            polishList.addView(title);
            PolishHolder h = new PolishHolder();
            provider.type = VoicePolish.normalizeType(provider.type);
            h.type = provider.type;
            cycleRowDyn(polishList, "类型",
                    () -> VoicePolish.typeHint(provider.type),
                    () -> VoicePolish.typeLabel(provider.type),
                    () -> {
                        provider.type = VoicePolish.nextType(provider.type);
                        h.type = provider.type;
                        return VoicePolish.typeLabel(provider.type);
                    });
            h.name = field(polishList, "名称", provider.name, false);
            h.base = field(polishList, "服务地址 · 留空用官方默认",
                    provider.base, false);
            h.model = field(polishList, "模型 / 区域(按类型填,可选)",
                    provider.model, false);
            h.key = field(polishList, "API Key · 随完全体备份到坚果云",
                    provider.key, true);
            switchRow(polishList, "启用这一套", null,
                    () -> provider.enabled, v -> { });
            // switchRow 把 Switch 加在行尾,取回来收集状态
            LinearLayout row = (LinearLayout) polishList.getChildAt(
                    polishList.getChildCount() - 1);
            h.enabled = (Switch) row.getChildAt(row.getChildCount() - 1);
            polishHolders.add(h);
            Button setCurrent = button(current ? "当前使用" : "设为当前",
                    false, v -> {
                        collectPolishDraft();
                        polishCurrentDraft = idx;
                        savePolish();
                        buildPolishRows(polishSec);
                        polishStatus.setText("已切换当前使用:「"
                                + currentPolishName() + "」");
                    });
            setCurrent.setEnabled(!current);
            buttonRow(polishList, setCurrent,
                    button("测试", false, v -> {
                        savePolish();
                        VoicePolish.Provider target = polishDraft.get(idx);
                        polishStatus.setText(target.name + " 测试中…");
                        new Thread(() -> {
                            boolean llm = VoicePolish.TYPE_LLM.equals(
                                    VoicePolish.normalizeType(target.type));
                            try {
                                String r = llm
                                        ? VoicePolish.testConnection(target,
                                                Prefs.polishPrompt(this))
                                        : Translate.testConnection(target);
                                main.post(() -> polishStatus.setText(
                                        target.name + " 连接成功,示例"
                                                + (llm ? "纠错:" : "翻译:")
                                                + r));
                            } catch (Exception e) {
                                main.post(() -> polishStatus.setText(
                                        target.name + " 连接失败:"
                                                + e.getMessage()));
                            }
                        }).start();
                    }),
                    button("删除", false, v -> {
                        collectPolishDraft();
                        String name = polishDraft.get(idx).name;
                        boolean deletingCurrent = idx == polishCurrentDraft;
                        confirm("删除这一套?",
                                "删掉「" + name + "」的地址、模型和 Key,"
                                        + "删了不能恢复。"
                                        + (deletingCurrent
                                                ? "它是当前使用配置,删除后自动回落到列表第一项。" : ""),
                                () -> {
                                    collectPolishDraft();
                                    int before = polishDraft.size();
                                    polishCurrentDraft =
                                            VoicePolish.currentAfterDelete(
                                                    polishCurrentDraft,
                                                    idx, before);
                                    polishDraft.remove(idx);
                                    if (polishDraft.isEmpty()) {
                                        polishDraft.add(
                                                new VoicePolish.Provider(
                                                        "服务1", "", "",
                                                        "", true));
                                        polishCurrentDraft = 0;
                                    }
                                    // 旧输入框已不包含被删项,先清空避免保存时
                                    // collect 又把刚删的一套收集回来
                                    polishHolders.clear();
                                    savePolish();
                                    buildPolishRows(polishSec);
                                    polishStatus.setText("已删除「" + name
                                            + "」,当前使用「"
                                            + currentPolishName() + "」");
                                });
                    }));
            buttonRow(polishList,
                    button("上移", false, v -> {
                        collectPolishDraft();
                        polishCurrentDraft = VoicePolish.currentAfterMove(
                                polishCurrentDraft, idx, -1,
                                polishDraft.size());
                        polishDraft = VoicePolish.moveProvider(
                                polishDraft, idx, -1);
                        buildPolishRows(polishSec);
                    }),
                    button("下移", false, v -> {
                        collectPolishDraft();
                        polishCurrentDraft = VoicePolish.currentAfterMove(
                                polishCurrentDraft, idx, 1,
                                polishDraft.size());
                        polishDraft = VoicePolish.moveProvider(
                                polishDraft, idx, 1);
                        buildPolishRows(polishSec);
                    }));
        }
        currentGroup = savedGroup;
        currentBody = savedBody;
    }

    /** 把坚果云账号输入框收集回草稿,增删/切换/测试/保存/同步前调用。 */
    private void collectDavDraft() {
        if (davHolders.isEmpty()) return;
        java.util.List<WebDavAccounts.Account> out = new ArrayList<>();
        for (DavHolder h : davHolders) {
            out.add(new WebDavAccounts.Account(
                    h.id,
                    h.name.getText().toString(),
                    h.base.getText().toString(),
                    h.user.getText().toString(),
                    h.pass.getText().toString()));
        }
        davDraft = out;
    }

    /** 保存账号列表与当前账号,并把当前账号镜像到旧单套字段。 */
    private void saveDavDraft() {
        collectDavDraft();
        davCurrentDraft = WebDavAccounts.currentId(davDraft,
                davCurrentDraft);
        Prefs.saveDavAccounts(this, davDraft, davCurrentDraft);
    }

    private String currentDavName() {
        int idx = WebDavAccounts.currentIndex(davDraft, davCurrentDraft);
        if (idx < 0) return "无";
        return WebDavAccounts.displayName(davDraft.get(idx), idx);
    }

    /** 坚果云账号列表行:名称/地址/账号/应用密码 + 保存/设为当前/测试/删除。 */
    private void buildDavRows(LinearLayout syncSec) {
        if (davAccountList == null) return;
        davAccountList.removeAllViews();
        davHolders.clear();
        davCurrentDraft = WebDavAccounts.currentId(davDraft,
                davCurrentDraft);
        if (davDraft.isEmpty()) {
            TextView empty = text("还没有坚果云账号,点下面「新增账号」添加。",
                    13, SUB);
            empty.setPadding(dp(8), dp(6), dp(8), dp(6));
            davAccountList.addView(empty);
            return;
        }
        LinearLayout savedGroup = currentGroup;
        LinearLayout savedBody = currentBody;
        currentGroup = davAccountList;
        currentBody = davAccountList;
        for (int i = 0; i < davDraft.size(); i++) {
            final int idx = i;
            WebDavAccounts.Account acc = davDraft.get(i);
            boolean current = acc.id.equals(davCurrentDraft);
            if (i > 0) divider(davAccountList);
            String shown = WebDavAccounts.displayName(acc, i);
            TextView title = text((i + 1) + " · " + shown
                    + (current ? " (当前使用)" : ""), 13,
                    current ? BLUE_DEEP : SUB);
            title.setPadding(dp(14), dp(8), dp(14), dp(0));
            title.setSelected(current);
            title.setContentDescription((current ? "当前使用 · " : "")
                    + "坚果云账号 " + shown);
            davAccountList.addView(title);
            DavHolder h = new DavHolder();
            h.id = acc.id;
            h.name = field(davAccountList, "名称", acc.name, false);
            h.base = field(davAccountList,
                    "WebDAV 地址 · 坚果云默认 https://dav.jianguoyun.com/dav/",
                    acc.base, false);
            h.user = field(davAccountList, "账号 · 坚果云登录邮箱",
                    acc.user, false);
            h.pass = field(davAccountList,
                    "应用密码 · 不是登录密码,随完全体备份", acc.pass, true);
            davHolders.add(h);
            Button setCurrent = button(current ? "当前使用" : "设为当前",
                    false, v -> {
                        collectDavDraft();
                        davCurrentDraft = h.id;
                        saveDavDraft();
                        buildDavRows(syncSec);
                        davAccountStatus.setText("已切换当前账号:「"
                                + currentDavName()
                                + "」,剪贴板同步与完全体备份都用它");
                        refreshHeaderStatus();
                        refreshSyncStatus();
                    });
            setCurrent.setEnabled(!current);
            buttonRow(davAccountList,
                    button("保存", false, v -> {
                        collectDavDraft();
                        saveDavDraft();
                        davAccountStatus.setText("已保存账号「"
                                + currentDavName() + "」");
                        refreshHeaderStatus();
                        refreshSyncStatus();
                    }),
                    setCurrent,
                    button("测试连接", false,
                            v -> testDavAccount(idx)));
            buttonRow(davAccountList,
                    button("删除", false, v -> {
                        collectDavDraft();
                        String name = WebDavAccounts.displayName(
                                davDraft.get(idx), idx);
                        boolean deletingCurrent = davDraft.get(idx).id
                                .equals(davCurrentDraft);
                        confirm("删除这个坚果云账号?",
                                "删掉「" + name + "」的名称、WebDAV 地址、账号"
                                        + "和应用密码,删了不能恢复。"
                                        + (deletingCurrent
                                                ? "它是当前使用账号,删除后自动回落到列表第一项。"
                                                : ""),
                                () -> {
                                    collectDavDraft();
                                    String deleted =
                                            WebDavAccounts.displayName(
                                                    davDraft.get(idx), idx);
                                    String fallback =
                                            WebDavAccounts.currentAfterDelete(
                                                    davDraft,
                                                    davCurrentDraft, idx);
                                    davDraft = WebDavAccounts.removeAt(
                                            davDraft, idx);
                                    davCurrentDraft = fallback;
                                    // 旧输入框已不包含被删账号,先清空避免保存时
                                    // collect 又把刚删的账号收集回来
                                    davHolders.clear();
                                    saveDavDraft();
                                    buildDavRows(syncSec);
                                    String now = davDraft.isEmpty()
                                            ? "账号列表已空,同步回到未配置"
                                            : "当前账号:「"
                                                    + currentDavName() + "」";
                                    davAccountStatus.setText(
                                            "已删除账号「" + deleted + "」,"
                                                    + now);
                                    refreshHeaderStatus();
                                    refreshSyncStatus();
                                });
                    }));
        }
        currentGroup = savedGroup;
        currentBody = savedBody;
    }

    private void testDavAccount(int idx) {
        collectDavDraft();
        saveDavDraft();
        if (idx < 0 || idx >= davDraft.size()) {
            davAccountStatus.setText("没有这个账号");
            return;
        }
        WebDavAccounts.Account a = davDraft.get(idx).copy();
        String name = WebDavAccounts.displayName(a, idx);
        davAccountStatus.setText("测试「" + name + "」连接中…");
        new Thread(() -> {
            String r = new WebDavClient(a.base, a.user, a.pass)
                    .testConnection();
            main.post(() -> davAccountStatus.setText(
                    "测试「" + name + "」:" + r));
        }).start();
    }

    /** 切换识别模型先确认:点行只弹确认,确定后才真正切换。 */
    private void confirmVoiceTier(int tier) {
        if (Prefs.voiceTier(this) == tier) {
            return;
        }
        boolean ready;
        String combo;
        if (tier == VoiceTier.ENHANCED) {
            ready = Prefs.funReady(this);
            combo = "组合变为:增强 Fun-ASR-Nano + VAD 切段 + 自带标点。";
        } else if (tier == VoiceTier.STREAM) {
            ready = Prefs.streamReady(this);
            combo = "组合变为:流式 Paraformer + 流式解码 + 本地标点。";
        } else {
            ready = Prefs.modelReady(this);
            combo = "组合变为:基础 Paraformer + VAD 切段 + 本地标点。";
        }
        confirm("切换到" + VoiceTier.label(tier) + "模型?",
                VoiceTier.desc(tier) + "。" + combo
                        + (ready ? "模型已就绪,确定后立即生效。"
                                : "模型还没下载好,确定后先按现有可用模型兜底,"
                                        + "下载好后自动用这一档。"),
                () -> {
                    Prefs.setVoiceTier(this, tier);
                    VoiceEngine.onModelSwitched(); // 切换模型即释放常驻识别器
                    refreshModelStatus();
                });
    }

    private static String mb(long bytes) {
        return String.format(Locale.CHINA, "%.0fMB", bytes / 1048576.0);
    }

    private void refreshModelStatus() {
        if (modelStatus == null) return;
        int tier = Prefs.voiceTier(this);
        boolean basicOk = Prefs.modelReady(this);
        boolean funOk = Prefs.funReady(this);
        boolean streamOk = Prefs.streamReady(this);
        boolean vadOk = Prefs.vadReady(this);
        boolean punctOk = Prefs.punctReady(this);
        if (voiceComboStatus != null) {
            String recognizer;
            String punct;
            String segment;
            if (tier == VoiceTier.ENHANCED) {
                recognizer = "增强 Fun-ASR-Nano" + (funOk ? "" : "(未就绪)");
                punct = "自带标点";
                segment = vadOk ? "Silero VAD" : "能量 VAD(Silero 未下载)";
            } else if (tier == VoiceTier.STREAM) {
                recognizer = "流式 Paraformer" + (streamOk ? "" : "(未就绪)");
                punct = punctOk ? "本地标点" : "本地标点(未下载,不加标点)";
                segment = "流式解码(松手同一流收尾)";
            } else {
                recognizer = "基础 Paraformer" + (basicOk ? "" : "(未就绪)");
                punct = punctOk ? "本地标点" : "本地标点(未下载,不加标点)";
                segment = vadOk ? "Silero VAD" : "能量 VAD(Silero 未下载)";
            }
            voiceComboStatus.setText("识别:" + recognizer
                    + "\n切段:" + segment
                    + "\n标点:" + punct);
            voiceComboStatus.setTextColor(
                    Prefs.voiceReady(this) ? BLUE_DEEP : WARN);
        }
        if (basicTierValue != null) {
            basicTierValue.setText(tier == VoiceTier.BASIC ? "使用中" : "切换");
            basicTierValue.setTextColor(
                    tier == VoiceTier.BASIC ? BLUE_DEEP : SUB);
        }
        if (enhancedTierValue != null) {
            enhancedTierValue.setText(
                    tier == VoiceTier.ENHANCED ? "使用中" : "切换");
            enhancedTierValue.setTextColor(
                    tier == VoiceTier.ENHANCED ? BLUE_DEEP : SUB);
        }
        if (streamTierValue != null) {
            streamTierValue.setText(tier == VoiceTier.STREAM ? "使用中" : "切换");
            streamTierValue.setTextColor(
                    tier == VoiceTier.STREAM ? BLUE_DEEP : SUB);
        }

        long basicPart = ModelDownload.partSize(Prefs.modelFile(this))
                + ModelDownload.partSize(Prefs.tokensFile(this));
        if (basicOk) {
            modelStatus.setText("已就绪 · " + mb(Prefs.modelFile(this).length()));
            modelStatus.setTextColor(BLUE_DEEP);
            modelButton.setText(basicPart > 0 ? "继续下载" : "重新下载");
        } else if (basicPart > 0 || Prefs.modelFile(this).exists()) {
            modelStatus.setText("没下完 · 已保留 " + mb(basicPart)
                    + ",点继续下载接着下");
            modelStatus.setTextColor(WARN);
            modelButton.setText("继续下载");
        } else {
            modelStatus.setText("未下载 · 约 232MB,存应用私有目录");
            modelStatus.setTextColor(WARN);
            modelButton.setText("下载基础模型");
        }
        modelDeleteButton.setVisibility(
                Prefs.modelFile(this).exists() || Prefs.tokensFile(this).exists()
                        ? View.VISIBLE : View.GONE);

        long funGot = Prefs.funDownloaded(this);
        if (funOk) {
            funStatus.setText("已就绪 · " + mb(Prefs.FUN_TOTAL));
            funStatus.setTextColor(BLUE_DEEP);
            funButton.setText("重新下载");
        } else if (funGot > 0) {
            funStatus.setText("没下完 · 已下 " + mb(funGot) + "/"
                    + mb(Prefs.FUN_TOTAL) + ",点继续下载接着下");
            funStatus.setTextColor(WARN);
            funButton.setText("继续下载");
        } else {
            funStatus.setText("未下载 · 约 963MB,存应用私有目录");
            funStatus.setTextColor(WARN);
            funButton.setText("下载增强模型");
        }
        funDeleteButton.setVisibility(funGot > 0 ? View.VISIBLE : View.GONE);

        long streamGot = Prefs.streamDownloaded(this);
        if (streamStatus != null) {
            if (streamOk) {
                streamStatus.setText("已就绪 · " + mb(Prefs.STREAM_TOTAL));
                streamStatus.setTextColor(BLUE_DEEP);
                streamButton.setText("重新下载");
            } else if (streamGot > 0) {
                streamStatus.setText("没下完 · 已下 " + mb(streamGot) + "/"
                        + mb(Prefs.STREAM_TOTAL) + ",点继续下载接着下");
                streamStatus.setTextColor(WARN);
                streamButton.setText("继续下载");
            } else {
                streamStatus.setText("未下载 · 约 226MB,流式边说边出字");
                streamStatus.setTextColor(WARN);
                streamButton.setText("下载流式模型");
            }
            streamDeleteButton.setVisibility(
                    streamGot > 0 ? View.VISIBLE : View.GONE);
        }

        if (vadStatus != null) {
            long vadPart = ModelDownload.partSize(Prefs.vadFile(this));
            vadStatus.setText(vadOk ? "已就绪 · 约 0.6MB"
                    : vadPart > 0 ? "没下完,点继续下载接着下"
                    : "未下载 · 约 0.6MB,没下载时用能量 VAD");
            vadStatus.setTextColor(vadOk ? BLUE_DEEP : WARN);
            vadButton.setText(vadOk ? "重新下载"
                    : vadPart > 0 ? "继续下载" : "下载 VAD");
            vadDeleteButton.setVisibility(
                    Prefs.vadFile(this).exists() ? View.VISIBLE : View.GONE);
        }
        if (punctStatus != null) {
            long punctPart = ModelDownload.partSize(Prefs.punctFile(this));
            punctStatus.setText(punctOk
                    ? "已就绪 · " + mb(Prefs.punctFile(this).length())
                    : punctPart > 0 ? "没下完 · 已保留 " + mb(punctPart)
                            + ",点继续下载接着下"
                    : "未下载 · 约 72MB,基础档结果不加标点");
            punctStatus.setTextColor(punctOk ? BLUE_DEEP : WARN);
            punctButton.setText(punctOk ? "重新下载"
                    : punctPart > 0 ? "继续下载" : "下载本地标点");
            punctDeleteButton.setVisibility(
                    Prefs.punctFile(this).exists() ? View.VISIBLE : View.GONE);
        }

        long part = Prefs.modelResidualSize(this);
        if (modelPartStatus != null) {
            modelPartStatus.setText(part > 0
                    ? "残文件 · " + mb(part) + " · "
                            + Prefs.modelResiduals(this).size()
                            + " 个(半成品/旧残留)"
                    : "没有残文件");
            modelPartStatus.setTextColor(part > 0 ? WARN : SUB);
            modelPartDeleteButton.setVisibility(
                    part > 0 ? View.VISIBLE : View.GONE);
        }

        modelButton.setEnabled(!downloading);
        modelDeleteButton.setEnabled(!downloading);
        funButton.setEnabled(!downloading);
        funDeleteButton.setEnabled(!downloading);
        if (streamButton != null) streamButton.setEnabled(!downloading);
        if (streamDeleteButton != null) streamDeleteButton.setEnabled(!downloading);
        if (vadButton != null) vadButton.setEnabled(!downloading);
        if (vadDeleteButton != null) vadDeleteButton.setEnabled(!downloading);
        if (punctButton != null) punctButton.setEnabled(!downloading);
        if (punctDeleteButton != null) punctDeleteButton.setEnabled(!downloading);
        if (modelPartDeleteButton != null) {
            modelPartDeleteButton.setEnabled(!downloading);
        }
        if (downloading && downloadOwner != this) {
            TextView st = componentStatus(downloadingComponent);
            if (st != null) {
                st.setText("下载中…切出去回来也别重复点,下完自动认");
            }
        }
        refreshHeaderStatus();
    }

    private TextView componentStatus(String kind) {
        switch (kind) {
            case "basic": return modelStatus;
            case "enhanced": return funStatus;
            case "stream": return streamStatus;
            case "vad": return vadStatus;
            case "punct": return punctStatus;
            default: return null;
        }
    }

    private static String componentName(String kind) {
        switch (kind) {
            case "basic": return "基础模型";
            case "enhanced": return "增强模型";
            case "stream": return "流式模型";
            case "vad": return "VAD";
            case "punct": return "本地标点";
            default: return "组件";
        }
    }

    /** 下载结束后更新当前在前的设置页;不在前台则回前台补提示。 */
    private static void finishDownload(String kind, boolean ok, String err) {
        downloading = false;
        downloadingComponent = "";
        downloadOwner = null;
        SettingsActivity ui = downloadUi == null ? null : downloadUi.get();
        if (ui == null || ui.isFinishing() || ui.isDestroyed()) {
            if (ok) pendingDownloadKind = kind;
            return;
        }
        ui.refreshModelStatus();
        if (ok) {
            ui.handleDownloadDone(kind);
        } else {
            TextView st = ui.componentStatus(kind);
            if (st != null) {
                st.setText("下载失败:" + err
                        + "。已保留进度,点继续下载接着下");
            }
        }
    }

    private void handleDownloadDone(String kind) {
        refreshModelStatus();
        toast(componentName(kind) + "下载完成");
        // 下载完不擅自切换识别模型,问过再切
        if ("stream".equals(kind)
                && Prefs.voiceTier(this) != VoiceTier.STREAM) {
            confirmVoiceTier(VoiceTier.STREAM);
        } else if ("enhanced".equals(kind)
                && Prefs.voiceTier(this) != VoiceTier.ENHANCED
                && Prefs.voiceTier(this) != VoiceTier.STREAM) {
            confirmVoiceTier(VoiceTier.ENHANCED);
        } else if ("basic".equals(kind)
                && Prefs.voiceTier(this) != VoiceTier.BASIC
                && Prefs.voiceTier(this) != VoiceTier.STREAM
                && !Prefs.funReady(this)) {
            confirmVoiceTier(VoiceTier.BASIC);
        }
    }

    /** 每件单独下载:识别模型/VAD/标点互不捆绑,断点续传。 */
    private void downloadComponent(String kind) {
        if (downloading) return;
        downloading = true;
        downloadingComponent = kind;
        downloadOwner = this;
        boolean force;
        switch (kind) {
            case "basic":
                force = Prefs.modelReady(this)
                        && ModelDownload.partSize(Prefs.modelFile(this)) == 0;
                break;
            case "enhanced":
                force = Prefs.funReady(this);
                break;
            case "stream":
                force = Prefs.streamReady(this);
                break;
            case "vad":
                force = Prefs.vadReady(this)
                        && ModelDownload.partSize(Prefs.vadFile(this)) == 0;
                break;
            case "punct":
                force = Prefs.punctReady(this)
                        && ModelDownload.partSize(Prefs.punctFile(this)) == 0;
                break;
            default:
                downloading = false;
                downloadingComponent = "";
                downloadOwner = null;
                return;
        }
        refreshModelStatus();
        TextView status = componentStatus(kind);
        if (status != null) status.setText("开始下载…");
        new Thread(() -> {
            try {
                VoiceEngine engine = new VoiceEngine(this);
                VoiceEngine.Progress progress = (what, done, total) ->
                        main.post(() -> {
                            TextView st = componentStatus(kind);
                            if (st != null) {
                                st.setText(total > 0
                                        ? String.format(Locale.CHINA,
                                                "下载%s %.0f%%(%.0f/%.0fMB)",
                                                what, done * 100.0 / total,
                                                done / 1048576.0,
                                                total / 1048576.0)
                                        : "下载" + what + " "
                                                + (done / 1048576) + "MB");
                            }
                        });
                switch (kind) {
                    case "basic": engine.downloadBasic(progress, force); break;
                    case "enhanced": engine.downloadEnhanced(progress, force); break;
                    case "stream": engine.downloadStream(progress, force); break;
                    case "vad": engine.downloadVad(progress, force); break;
                    case "punct": engine.downloadPunct(progress, force); break;
                }
                main.post(() -> finishDownload(kind, true, null));
            } catch (Exception e) {
                final String err = e.getMessage();
                main.post(() -> finishDownload(kind, false, err));
            }
        }, "component-download").start();
    }

    // ---------- 检查更新:手动查 GitHub Release,不自动弹窗 ----------

    private String defaultUpdateStatusText() {
        return "当前 " + versionName()
                + "。检查更新只在你点的时候查 GitHub,不自动弹窗。";
    }

    private static boolean updateUiAlive(SettingsActivity ui) {
        return ui != null && !ui.isFinishing() && !ui.isDestroyed();
    }

    private static SettingsActivity currentUpdateUi() {
        SettingsActivity ui = updateUi == null ? null : updateUi.get();
        return updateUiAlive(ui) ? ui : null;
    }

    /** 更新检查/下载状态变化后刷新当前在前的设置页,不在前台则等回来恢复。 */
    private static void notifyUpdateUi() {
        SettingsActivity ui = currentUpdateUi();
        if (ui != null) ui.applyUpdateUi();
    }

    /** 按静态状态恢复更新区按钮与提示(切出再回来也一致)。 */
    private void applyUpdateUi() {
        if (updateStatus == null || updateButton == null) return;
        boolean ready = readyUpdate != null && readyUpdateApk != null
                && readyUpdateApk.exists();
        String text = updateStatusText == null || updateStatusText.isEmpty()
                ? defaultUpdateStatusText() : updateStatusText;
        updateStatus.setText(text);
        updateStatus.setTextColor(updateStatusTone == 1 ? BLUE_DEEP
                : updateStatusTone == 2 ? WARN : SUB);
        updateButton.setEnabled(!updateChecking && !updateDownloading);
        int action = UpdateCheck.action(updateChecking, updateDownloading,
                ready, pendingUpdate != null);
        String readyVer = readyUpdate == null ? "" : readyUpdate.version;
        String pendingVer = pendingUpdate == null ? "" : pendingUpdate.version;
        updateButton.setText(UpdateCheck.actionLabel(action,
                updateChecking, updateDownloading, readyVer, pendingVer));
    }

    private void onUpdateButton() {
        boolean ready = readyUpdate != null && readyUpdateApk != null
                && readyUpdateApk.exists();
        int action = UpdateCheck.action(updateChecking, updateDownloading,
                ready, pendingUpdate != null);
        if (action == UpdateCheck.ACTION_INSTALL) {
            installUpdate(readyUpdateApk);
        } else if (action == UpdateCheck.ACTION_DOWNLOAD) {
            downloadUpdate();
        } else if (action == UpdateCheck.ACTION_CHECK) {
            checkUpdate();
        }
    }

    private void checkUpdate() {
        if (updateChecking || updateDownloading) return;
        updateChecking = true;
        updateStatusText = "正在查 GitHub 最新版…";
        updateStatusTone = 0;
        notifyUpdateUi();
        String current = UpdateCheck.stripV(versionName());
        new Thread(() -> {
            try {
                UpdateCheck.Release r = UpdateCheck.fetchLatest();
                main.post(() -> {
                    updateChecking = false;
                    if (UpdateCheck.isNewer(r.version, current)) {
                        if (r.apkUrl.isEmpty()) {
                            updateStatusText = "有新版 v" + r.version
                                    + ",但 Release 里没放 APK,去 GitHub 看看。";
                            updateStatusTone = 0;
                            if (currentUpdateUi() == null) {
                                pendingUpdateNotice = "发现新版 v" + r.version;
                            }
                        } else {
                            pendingUpdate = r;
                            readyUpdate = null;
                            readyUpdateApk = null;
                            updateStatusText = "有新版 v" + r.version + "(当前 v"
                                    + current + ")"
                                    + (r.apkSize > 0 ? String.format(Locale.CHINA,
                                            " · %.0fMB", r.apkSize / 1048576.0) : "")
                                    + "。下载断点续传,下完你点安装,不静默装。";
                            updateStatusTone = 1;
                            if (currentUpdateUi() == null) {
                                pendingUpdateNotice = "发现新版 v" + r.version;
                            }
                        }
                    } else {
                        pendingUpdate = null;
                        updateStatusText = "已是最新版 v" + current + "。";
                        updateStatusTone = 0;
                    }
                    notifyUpdateUi();
                });
            } catch (Exception e) {
                main.post(() -> {
                    updateChecking = false;
                    updateStatusText = "检查失败:" + e.getMessage();
                    updateStatusTone = 2;
                    if (currentUpdateUi() == null) {
                        pendingUpdateNotice = "检查更新失败:" + e.getMessage();
                    }
                    notifyUpdateUi();
                });
            }
        }, "update-check").start();
    }

    private void downloadUpdate() {
        if (updateDownloading || updateChecking) return;
        UpdateCheck.Release r = pendingUpdate;
        if (r == null) return;
        updateDownloading = true;
        java.io.File dir = new java.io.File(getFilesDir(), "update");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        java.io.File dest = new java.io.File(dir, r.apkName);
        long part = ModelDownload.partSize(dest);
        updateStatusText = part > 0 ? "继续下载…" : "开始下载…";
        updateStatusTone = 0;
        notifyUpdateUi();
        final String apkUrl = Prefs.downloadUrl(this, r.apkUrl);
        new Thread(() -> {
            try {
                ModelDownload.download(apkUrl, dest, "更新包",
                        r.apkSize, r.apkSha256, false, (what, done, total) ->
                                main.post(() -> {
                                    if (!updateDownloading) return;
                                    updateStatusText = total > 0
                                            ? String.format(Locale.CHINA,
                                                    "下载更新包 %.0f%%(%.0f/%.0fMB)",
                                                    done * 100.0 / total,
                                                    done / 1048576.0,
                                                    total / 1048576.0)
                                            : "下载更新包 "
                                                    + (done / 1048576) + "MB";
                                    updateStatusTone = 0;
                                    notifyUpdateUi();
                                }));
                main.post(() -> {
                    updateDownloading = false;
                    readyUpdate = r;
                    readyUpdateApk = dest;
                    pendingUpdate = null;
                    updateStatusText = "v" + r.version + " 下好了"
                            + (r.apkSha256.isEmpty() ? "" : "(SHA-256 已校验)")
                            + ",点「安装」覆盖升级,数据不丢。";
                    updateStatusTone = 1;
                    if (currentUpdateUi() == null) {
                        pendingUpdateNotice = "v" + r.version + " 更新包下载完成";
                    }
                    notifyUpdateUi();
                });
            } catch (Exception e) {
                main.post(() -> {
                    updateDownloading = false;
                    long p = ModelDownload.partSize(dest);
                    updateStatusText = "下载失败:" + e.getMessage()
                            + (p > 0 ? String.format(Locale.CHINA,
                                    "。已保留 %.0fMB,再点「下载」接着下",
                                    p / 1048576.0) : "");
                    updateStatusTone = 2;
                    if (currentUpdateUi() == null) {
                        pendingUpdateNotice = "更新包下载失败:" + e.getMessage();
                    }
                    notifyUpdateUi();
                });
            }
        }, "update-download").start();
    }

    private void installUpdate(java.io.File apk) {
        if (Build.VERSION.SDK_INT >= 26
                && !getPackageManager().canRequestPackageInstalls()) {
            toast("先允许雪Touch安装应用,再回来点安装");
            startActivity(new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        Uri uri = Uri.parse("content://com.wulaxy.xueqingime.update/"
                + apk.getName());
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void refreshClipList() {
        if (clipList == null) return;
        clipList.removeAllViews();
        List<ClipboardData.Entry> entries = Prefs.clipboard(this);
        if (entries.isEmpty()) {
            TextView empty = text("还没有记录。", 13, SUB);
            empty.setPadding(dp(8), dp(6), dp(8), dp(6));
            clipList.addView(empty);
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            TextView item = text(entries.get(i).text, 13.5f, INK);
            item.setSingleLine(true);
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setPadding(dp(14), dp(12), dp(14), dp(12));
            item.setBackground(roundedBg(FIELD_BG, 0, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            clipList.addView(item, lp);
        }
    }

    // ---------- 分组与行组件:无卡片,细分割线 ----------

    /**
     * 一个分类一页:左栏加分类钮,右侧加可滚动页面,点击切换。
     * root 参数保留旧调用形态,不再往长页里堆。
     */
    /** 词典分类行:序号 + 名称/例子 + 上下移 + 开关,排序后整表重建。 */
    private void buildDictRows() {
        if (dictList == null) return;
        dictList.removeAllViews();
        LinearLayout savedGroup = currentGroup;
        currentGroup = dictList;
        java.util.List<DictCats.Entry> entries =
                DictCats.parse(Prefs.dictConfig(this));
        for (int i = 0; i < entries.size(); i++) {
            DictCats.Entry e = entries.get(i);
            if (i > 0) divider(dictList);
            LinearLayout row = rowBase(dictList,
                    (i + 1) + "  " + DictCats.label(e.id),
                    DictCats.example(e.id));
            final String id = e.id;
            String raw = Prefs.dictConfig(this);
            boolean canUp = DictCats.canMove(raw, id, -1);
            boolean canDown = DictCats.canMove(raw, id, 1);
            row.addView(dictArrow("↑", "上移", canUp, v -> {
                Prefs.setDictConfig(this,
                        DictCats.move(Prefs.dictConfig(this), id, -1));
                buildDictRows();
            }));
            row.addView(dictArrow("↓", "下移", canDown, v -> {
                Prefs.setDictConfig(this,
                        DictCats.move(Prefs.dictConfig(this), id, 1));
                buildDictRows();
            }));
            Switch sw = new Switch(this);
            sw.setShowText(false);
            sw.setContentDescription(DictCats.label(e.id));
            ColorStateList track = new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{BLUE, SWITCH_OFF});
            sw.setTrackTintList(track);
            sw.setThumbTintList(ColorStateList.valueOf(ON_PRIMARY));
            sw.setChecked(e.enabled);
            sw.setOnCheckedChangeListener((b, checked) ->
                    Prefs.setDictConfig(this, DictCats.setEnabled(
                            Prefs.dictConfig(this), id, checked)));
            row.addView(sw);
            // 与其它开关行一致:整行可点切换,箭头自己消费触摸不误切
            row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        }
        currentGroup = savedGroup;
    }

    /** 词典排序箭头:36×40 热区,到头置灰且吞掉点击不误切整行开关。 */
    private TextView dictArrow(String label, String desc, boolean enabled,
                               View.OnClickListener click) {
        TextView t = text(label, 14, enabled ? SUB : SWITCH_OFF);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(36));
        t.setMinHeight(dp(40));
        t.setPadding(dp(6), dp(10), dp(6), dp(10));
        t.setContentDescription(desc);
        t.setAlpha(enabled ? 1f : 0.45f);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed,
                android.R.attr.state_enabled}, roundedBg(TINT, 0, 10));
        bg.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(0x00000000, 0, 10));
        bg.addState(new int[]{}, roundedBg(0x00000000, 0, 10));
        t.setBackground(bg);
        t.setClickable(true);
        t.setOnClickListener(v -> {
            if (enabled) click.onClick(v);
        });
        return t;
    }

    private LinearLayout section(LinearLayout root, String name) {
        String shortName = name.replace("语音纠错", "纠错")
                .replace("剪贴板与同步", "同步");
        final int idx = settingPages.size();
        TextView tab = text(shortName, 13.5f, SUB);
        tab.setGravity(Gravity.CENTER);
        tab.setSingleLine(true);
        tab.setIncludeFontPadding(false);
        tab.setPadding(dp(CategoryPicker.BOX_PAD_H_DP), 0,
                dp(CategoryPicker.BOX_PAD_H_DP), 0);
        tab.setOnClickListener(v -> selectSettingPage(idx));
        // 左栏一个浮岛容器,分类紧凑堆在顶部(44dp/项),不再被
        // 弹性间隔拉满整屏留大片空;选中蓝字+下划线无底色(S2)。
        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        if (idx > 0) tabLp.setMargins(0, dp(2), 0, 0);
        settingRail.addView(tab, tabLp);
        settingTabs.add(tab);

        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        // 滚动视口必须裁剪:卡片滑出视口就消失在页眉下方,
        // 不能盖住页眉状态行和左栏。关过拉伸/滚动条,滑动时
        // 容器不被拉变形、右缘不压一条滚动条在卡片上。
        page.setOverScrollMode(View.OVER_SCROLL_NEVER);
        page.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        // 内边距给卡片阴影留位(左10/右14/上4/下24),裁剪不吃阴影
        body.setPadding(dp(10), dp(4), dp(14), dp(24));
        page.addView(body);
        page.setVisibility(View.GONE);
        settingPageBox.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        settingPages.add(page);
        // 页面本身不套容器:每个二级折叠组自己是一个容器,
        // 不再先建一个空分组容器再往里套折叠容器(包装套包装)。
        currentGroup = null;
        currentBody = body;
        return body;
    }

    private void selectSettingPage(int idx) {
        // 再点当前一级分类:整页二级组全展开/全收起
        if (settingInitialized && idx == settingPage) {
            boolean anyOpen = false;
            for (int i = 0; i < foldContents.size(); i++) {
                if (foldPages.get(i) == idx
                        && foldContents.get(i).getVisibility()
                                == View.VISIBLE) {
                    anyOpen = true;
                    break;
                }
            }
            for (int i = 0; i < foldContents.size(); i++) {
                if (foldPages.get(i) != idx) continue;
                foldContents.get(i).setVisibility(
                        anyOpen ? View.GONE : View.VISIBLE);
                foldChevrons.get(i).setText(anyOpen ? "展开" : "收起");
            }
            if (anyOpen) clearFocusHideKeyboard();
            return;
        }
        settingInitialized = true;
        settingPage = idx;
        clearFocusHideKeyboard();
        for (int i = 0; i < settingPages.size(); i++) {
            settingPages.get(i).setVisibility(
                    i == idx ? View.VISIBLE : View.GONE);
            // 切页回顶部:上次滚下去的位置不能把本页第一组
            // (如词典分类)顶出屏幕外,看起来像没了。
            if (i == idx) settingPages.get(i).scrollTo(0, 0);
            TextView tab = settingTabs.get(i);
            boolean sel = i == idx;
            tab.setSelected(sel);
            tab.setTextColor(sel ? BLUE_DEEP : SUB);
            tab.setTypeface(sel
                    ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    : Typeface.DEFAULT);
            int flags = tab.getPaintFlags()
                    & ~Paint.UNDERLINE_TEXT_FLAG;
            tab.setPaintFlags(flags);
            // 统一选中态:蓝字+蓝色圆角框(无下划线);可见框高 32dp
            // 居中在 44dp 触控行里,与各页选框同高同圆角同内边距,
            // 按下给浅蓝瞬时反馈。
            android.graphics.drawable.Drawable inner = sel
                    ? roundedBg(0x00000000, BLUE,
                            CategoryPicker.SEL_RADIUS_DP)
                    : roundedBg(0x00000000, 0, CategoryPicker.SEL_RADIUS_DP);
            android.graphics.drawable.Drawable pressed =
                    roundedBg(TINT, sel ? BLUE : 0,
                            CategoryPicker.SEL_RADIUS_DP);
            StateListDrawable bg = new StateListDrawable();
            int vy = Math.max(0, (44 - CategoryPicker.BOX_H_DP) / 2);
            bg.addState(new int[]{android.R.attr.state_pressed},
                    new android.graphics.drawable.InsetDrawable(
                            pressed, 0, dp(vy), 0, dp(vy)));
            bg.addState(new int[]{},
                    new android.graphics.drawable.InsetDrawable(
                            inner, 0, dp(vy), 0, dp(vy)));
            tab.setBackground(bg);
        }
    }

    private void clearFocusHideKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) {
            focused.clearFocus();
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            }
        }
    }

    /**
     * 二级折叠组:一级是左栏分类,二级是页内小项分组。
     * 标题行列出组名+展开箭头,点按展开/收起小项;默认展开
     * 常用组、收起次要组,页面不再一长条。后续行/说明/输入框/
     * 按钮都进本组,直到下一个 fold() 或 section()。
     */
    private LinearLayout fold(LinearLayout body, String title,
                              boolean expanded) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(6), dp(2), dp(6), dp(6));
        applyBubble(container, CARD, 20, 2);
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(48));
        header.setPadding(dp(14), dp(6), dp(10), dp(6));
        StateListDrawable headerBg = new StateListDrawable();
        headerBg.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(TINT, 0, 14));
        headerBg.addState(new int[]{}, roundedBg(0x00000000, 0, 14));
        header.setBackground(headerBg);
        TextView t = text(title, 13.5f, INK);
        t.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        t.setPadding(0, 0, 0, 0);
        header.addView(t, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chevron = text(expanded ? "收起" : "展开", 12.5f, SUB);
        chevron.setPadding(dp(6), 0, dp(2), 0);
        header.addView(chevron);
        header.setContentDescription(title + (expanded ? "已展开" : "已折叠"));
        container.addView(header);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setVisibility(expanded ? View.VISIBLE : View.GONE);
        container.addView(content);
        header.setOnClickListener(v -> {
            boolean open = content.getVisibility() != View.VISIBLE;
            content.setVisibility(open ? View.VISIBLE : View.GONE);
            chevron.setText(open ? "收起" : "展开");
            header.setContentDescription(
                    title + (open ? "已展开" : "已折叠"));
            if (!open) clearFocusHideKeyboard();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        body.addView(container, lp);
        foldContents.add(content);
        foldChevrons.add(chevron);
        foldPages.add(settingPages.size() - 1);
        currentGroup = content;
        currentBody = content;
        return content;
    }

    /** 分组容器内行间发丝线,左内缩与标题对齐。 */
    private void divider(LinearLayout body) {
        if (currentGroup == null) return;
        View line = new View(this);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.75f)));
        lp.setMargins(dp(16), 0, dp(8), 0);
        currentGroup.addView(line, lp);
    }

    // ---------- 主题(键盘外观) ----------

    /** 主题区:滑动选预设 + 小键盘预览 + 自定义槽。 */
    private void buildThemeSection(LinearLayout body) {
        themeUiBuilding = true;
        LinearLayout host = currentGroup != null ? currentGroup : body;
        TextView title = text("主题", 13, INK);
        title.setPadding(dp(14), dp(6), dp(14), dp(2));
        host.addView(title);
        loadCustomColorsFromPrefs();
        themePreview = new ThemePreviewView(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(86));
        plp.setMargins(dp(12), dp(2), dp(12), dp(4));
        host.addView(themePreview, plp);
        themePicker = new SwipePickView(this, Theme.PRESET_NAMES, null,
                66, 70, SwipePickView.MODE_SETTLE);
        themePicker.setSelected(Prefs.themeId(this));
        themePicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                previewTheme(index);
            }

            @Override
            public void onCommit(int index) {
                applyThemeChoice(index);
            }
        });
        host.addView(themePicker, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        TextView matCap = text("材质包", 12, SUB);
        matCap.setPadding(dp(14), dp(6), dp(14), dp(2));
        host.addView(matCap);
        themeMaterialPicker = new SwipePickView(this,
                Theme.MATERIAL_NAMES, null, 72, CategoryPicker.BOX_W_DP,
                SwipePickView.MODE_SETTLE);
        themeMaterialPicker.setSelected(Prefs.themeMaterial(this));
        themeMaterialPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                previewTheme(themePicker == null
                        ? Prefs.themeId(SettingsActivity.this)
                        : themePicker.selected());
            }

            @Override
            public void onCommit(int index) {
                applyMaterialChoice(index);
            }
        });
        host.addView(themeMaterialPicker, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        themeNote = text("", 11.5f, SUB);
        themeNote.setPadding(dp(14), dp(2), dp(14), dp(4));
        host.addView(themeNote);
        customThemeBox = new LinearLayout(this);
        customThemeBox.setOrientation(LinearLayout.VERTICAL);
        customThemeBox.setVisibility(View.GONE);
        host.addView(customThemeBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        buildCustomThemeControls(customThemeBox);
        themeUiBuilding = false;
        refreshThemeUi(Prefs.themeId(this));
    }

    /** 自定义槽四色/圆角/描边/底影。改动只刷预览,保存才落盘。 */
    private void buildCustomThemeControls(LinearLayout box) {
        box.setPadding(dp(10), dp(4), dp(10), dp(8));
        TextView cap = text("自定义颜色", 12, SUB);
        cap.setPadding(dp(4), dp(6), dp(4), dp(2));
        box.addView(cap);
        int[][] swatches = {
                {0xFF2B7DE0, 0xFF3C9A5F, 0xFF0FA3A3, 0xFFC2703D,
                        0xFF7B61C9, 0xFFD2527F, 0xFF182A40, 0xFF66707C},
                {0xFFE2EBF6, 0xFFFFFFFF, 0xFFF7ECDD, 0xFF121820,
                        0xFFF0F4FA, 0xFFEEF3F8, 0xFFFDF2F8, 0xFFEAF3EC},
                {0xFFFFFFFF, 0xFFF7F9FC, 0xFFFFF9F0, 0xFF232F3D,
                        0xFFF0F3F8, 0xFFEFF7FF, 0xFFF5F0FF, 0xFFF0FAF4},
                {0xFF182A40, 0xFF3D2B1F, 0xFF14181D, 0xFFE6EDF5,
                        0xFF2F3A46, 0xFF4A3A5A, 0xFF5A2E2E, 0xFF1F3A34}};
        String[] names = {"主色", "背景", "键面", "文字"};
        for (int i = 0; i < names.length; i++) {
            themeColorRow(box, i, names[i], swatches[i]);
        }
        LinearLayout radiusRow = new LinearLayout(this);
        radiusRow.setOrientation(LinearLayout.HORIZONTAL);
        radiusRow.setGravity(Gravity.CENTER_VERTICAL);
        radiusRow.setPadding(dp(4), dp(8), dp(4), dp(2));
        TextView rl = text("键圆角", 13, INK);
        rl.setPadding(0, 0, dp(6), 0);
        radiusRow.addView(rl);
        themeRadiusValue = text(ctRadius + "dp", 12.5f, BLUE_DEEP);
        themeRadiusValue.setPadding(0, 0, dp(4), 0);
        radiusRow.addView(themeRadiusValue);
        themeRadiusBar = new SeekBar(this);
        themeRadiusBar.setMax(20);
        themeRadiusBar.setProgress(Math.max(0, Math.min(20, ctRadius)));
        themeRadiusBar.setPadding(0, 0, 0, 0);
        themeRadiusBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int value,
                                                  boolean fromUser) {
                        ctRadius = value;
                        if (themeRadiusValue != null) {
                            themeRadiusValue.setText(value + "dp");
                        }
                        refreshCustomPreview();
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                });
        radiusRow.addView(themeRadiusBar, new LinearLayout.LayoutParams(
                0, dp(36), 1f));
        box.addView(radiusRow);

        LinearLayout savedGroup = currentGroup;
        LinearLayout savedBody = currentBody;
        currentGroup = box;
        currentBody = box;
        switchRow(box, "键面描边", "关闭后只靠色阶和底影分层",
                () -> ctOutline, v -> {
                    ctOutline = v;
                    refreshCustomPreview();
                });
        divider(box);
        switchRow(box, "键面底影", null,
                () -> ctShadow, v -> {
                    ctShadow = v;
                    refreshCustomPreview();
                });
        currentGroup = savedGroup;
        currentBody = savedBody;

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(dp(4), dp(8), dp(4), dp(2));
        Button save = button("保存主题", true, v -> saveCustomTheme());
        Button reset = button("恢复默认", false, v -> resetTheme());
        LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(
                0, dp(42), 1f);
        bp1.setMargins(0, 0, dp(8), 0);
        buttons.addView(save, bp1);
        buttons.addView(reset, new LinearLayout.LayoutParams(0, dp(42), 1f));
        box.addView(buttons);
    }

    private void themeColorRow(LinearLayout box, int index, String label,
                               int[] swatches) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(5), dp(4), dp(2));
        TextView name = text(label, 13, INK);
        name.setPadding(0, 0, dp(6), 0);
        row.addView(name, new LinearLayout.LayoutParams(
                dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        EditText hex = new EditText(this);
        hex.setText(Theme.hex(colorAt(index)));
        hex.setTextColor(INK);
        hex.setTextSize(12.5f);
        hex.setSingleLine(true);
        hex.setHint("#RRGGBB");
        hex.setHintTextColor(ARROW);
        hex.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(7)});
        hex.setBackground(roundedBg(FIELD_BG, 0, 10));
        hex.setPadding(dp(8), dp(5), dp(8), dp(5));
        themeColorFields[index] = hex;
        hex.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start,
                                          int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before,
                                      int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (themeUiBuilding) return;
                int c = Theme.parseColor(s == null ? "" : s.toString(), 0);
                if (c == 0) return;
                setColorAt(index, c);
                refreshCustomPreview();
            }
        });
        row.addView(hex, new LinearLayout.LayoutParams(
                dp(96), dp(34)));
        box.addView(row);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(4), dp(2), dp(4), dp(2));
        for (int c : swatches) {
            View dot = new View(this);
            StateListDrawable dotBg = new StateListDrawable();
            dotBg.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(c, BLUE, 8));
            dotBg.addState(new int[]{}, roundedBg(c, Theme.LINE, 8));
            dot.setBackground(dotBg);
            dot.setContentDescription("选色 " + Theme.hex(c));
            dot.setOnClickListener(v -> {
                if (themeColorFields[index] != null) {
                    themeColorFields[index].setText(Theme.hex(c));
                }
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    dp(36), dp(36));
            dlp.setMargins(dp(2), 0, dp(2), 0);
            strip.addView(dot, dlp);
        }
        scroll.addView(strip);
        box.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
    }

    private int colorAt(int index) {
        switch (index) {
            case 0: return ctPrimary;
            case 1: return ctBg;
            case 2: return ctKey;
            default: return ctInk;
        }
    }

    private void setColorAt(int index, int color) {
        switch (index) {
            case 0: ctPrimary = color; break;
            case 1: ctBg = color; break;
            case 2: ctKey = color; break;
            default: ctInk = color; break;
        }
    }

    private void loadCustomColorsFromPrefs() {
        Theme.Palette p = Theme.decodeCustom(Prefs.themeCustomRaw(this));
        ctPrimary = p.basePrimary;
        ctBg = p.baseBg;
        ctKey = p.baseKey;
        ctInk = p.baseInk;
        ctRadius = p.radiusDp;
        ctOutline = p.outline;
        ctShadow = p.shadowOn;
    }

    private Theme.Palette currentCustomPalette() {
        return Theme.custom(ctPrimary, ctBg, ctKey, ctInk,
                ctRadius, ctOutline, ctShadow);
    }

    private int selectedMaterialId() {
        if (themeMaterialPicker != null) {
            return themeMaterialPicker.selected();
        }
        return Prefs.themeMaterial(this);
    }

    /** 滑动/点选材质包:预览即时变,松手/点选保存,回键盘生效。 */
    private void applyMaterialChoice(int index) {
        int mid = Theme.clampMaterial(index);
        Prefs.setThemeMaterial(this, mid);
        int tid = themePicker == null ? Prefs.themeId(this)
                : Theme.clampPreset(themePicker.selected());
        // 自定义色板还没点保存时不把草稿落盘,只按已存色板应用材质
        Theme.setCurrent(tid == Theme.PRESET_CUSTOM
                ? Theme.fromSetting(tid, Prefs.themeCustomRaw(this), mid)
                : Theme.applyMaterial(Theme.preset(tid), mid));
        if (themeMaterialPicker != null) {
            themeMaterialPicker.setSelected(mid);
            themeMaterialPicker.refreshColors();
        }
        refreshThemeUi(tid);
        recreate(); // 主题/材质落盘后整页立即换色,保留当前一级页
    }

    /** 滑动/点选主题:预览先变,松手/点选才保存。 */
    private void applyThemeChoice(int index) {
        int id = Theme.clampPreset(index);
        int mid = selectedMaterialId();
        if (id == Theme.PRESET_CUSTOM) {
            Theme.Palette p = currentCustomPalette();
            Prefs.setThemeId(this, id);
            Theme.setCurrent(Theme.applyMaterial(p, mid));
        } else {
            Prefs.setThemeId(this, id);
            Theme.setCurrent(Theme.applyMaterial(Theme.preset(id), mid));
        }
        refreshThemeUi(id);
        recreate(); // 主题落盘后整页立即换色,保留当前一级页
    }

    private void previewTheme(int index) {
        int id = Theme.clampPreset(index);
        Theme.Palette base = id == Theme.PRESET_CUSTOM
                ? currentCustomPalette() : Theme.preset(id);
        Theme.Palette p = Theme.applyMaterial(base, selectedMaterialId());
        if (themePreview != null) themePreview.setPalette(p);
        if (customThemeBox != null) {
            customThemeBox.setVisibility(id == Theme.PRESET_CUSTOM
                    ? View.VISIBLE : View.GONE);
        }
        if (themeNote != null) {
            String msg = "";
            if (id == Theme.PRESET_CUSTOM) {
                if (Theme.inkAdjusted(p)) {
                    msg = "文字色对比不足,已自动修正为 "
                            + Theme.hex(p.ink) + ";调好点「保存主题」。";
                } else {
                    msg = "改完预览立即变;点「保存主题」后回键盘生效。";
                }
            }
            themeNote.setText(msg);
        }
    }

    private void refreshThemeUi(int id) {
        int cid = Theme.clampPreset(id);
        if (themePicker != null) {
            themePicker.setSelected(cid);
            themePicker.refreshColors();
        }
        if (themeMaterialPicker != null) {
            themeMaterialPicker.setSelected(
                    Prefs.themeMaterial(this));
            themeMaterialPicker.refreshColors();
        }
        previewTheme(cid);
    }

    private void refreshCustomPreview() {
        if (themePicker == null || themePicker.selected()
                != Theme.PRESET_CUSTOM) return;
        previewTheme(Theme.PRESET_CUSTOM);
    }

    private void saveCustomTheme() {
        Theme.Palette p = currentCustomPalette();
        int mid = selectedMaterialId();
        Prefs.setThemeCustom(this, Theme.encodeCustom(p));
        Prefs.setThemeMaterial(this, mid);
        Prefs.setThemeId(this, Theme.PRESET_CUSTOM);
        Theme.setCurrent(Theme.applyMaterial(p, mid));
        refreshThemeUi(Theme.PRESET_CUSTOM);
        recreate(); // 自定义主题落盘后整页立即换色,保留当前一级页
    }

    private void resetTheme() {
        Prefs.setThemeCustom(this, "");
        Prefs.setThemeMaterial(this, Theme.MATERIAL_DEFAULT);
        Prefs.setThemeId(this, Theme.PRESET_BLUE);
        Theme.setCurrent(Theme.fromSetting(Theme.PRESET_BLUE, "",
                Theme.MATERIAL_DEFAULT));
        if (themeMaterialPicker != null) {
            themeMaterialPicker.setSelected(Theme.MATERIAL_DEFAULT);
        }
        loadCustomColorsFromPrefs();
        if (themeRadiusBar != null) {
            themeRadiusBar.setProgress(ccSafe(ctRadius));
        }
        if (themeRadiusValue != null) {
            themeRadiusValue.setText(ctRadius + "dp");
        }
        for (int i = 0; i < themeColorFields.length; i++) {
            if (themeColorFields[i] != null) {
                themeColorFields[i].setText(Theme.hex(colorAt(i)));
            }
        }
        refreshThemeUi(Theme.PRESET_BLUE);
        recreate(); // 恢复默认后整页立即换色,保留当前一级页
    }

    private static int ccSafe(int v) {
        return Math.max(0, Math.min(20, v));
    }

    /** 设置页里的滑动选择行(键盘高度/候选字号/个数)。 */
    private void swipeRow(LinearLayout body, String title, String sub,
                          String[] labels, Supplier<Integer> get,
                          Consumer<Integer> set) {
        LinearLayout row = rowBase(body, title, sub);
        int widest = 0;
        for (String l : labels) {
            widest = Math.max(widest, l.codePointCount(0, l.length()));
        }
        int itemW = widest >= 4 ? 72 : 54;
        int viewW = widest >= 4 ? 168 : 138;
        SwipePickView pick = new SwipePickView(this, labels, null,
                itemW, itemW + 4, SwipePickView.MODE_SETTLE);
        pick.setSelected(Math.max(0, Math.min(labels.length - 1, get.get())));
        pick.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 只预览选中样式
            }

            @Override
            public void onCommit(int index) {
                set.accept(index);
                int now = get.get();
                if (now != index) pick.setSelected(now);
            }
        });
        row.addView(pick, new LinearLayout.LayoutParams(
                dp(viewW), dp(36)));
    }

    private LinearLayout rowBase(LinearLayout body, String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(sub == null || sub.isEmpty() ? 52 : 60));
        row.setPadding(dp(14), dp(8), dp(10), dp(8));
        StateListDrawable rowBg = new StateListDrawable();
        rowBg.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(TINT, 0, 14));
        rowBg.addState(new int[]{}, roundedBg(0x00000000, 0, 14));
        row.setBackground(rowBg);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(title, 14.5f, INK);
        t.setPadding(0, 0, 0, 0);
        texts.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(sub, 11.5f, SUB);
            s.setPadding(0, dp(2), dp(10), 0);
            texts.addView(s);
        }
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        // 不碰容器可见性:折叠组收起时行照样加进去但保持收起,
        // 此前这里强制 VISIBLE,「清理/日志」标着展开却全露着。
        (currentGroup != null ? currentGroup : body).addView(row, lp);
        return row;
    }

    private void switchRow(LinearLayout body, String title, String sub,
                           BooleanSupplier get, Consumer<Boolean> set) {
        LinearLayout row = rowBase(body, title, sub);
        Switch sw = new Switch(this);
        sw.setShowText(false);
        ColorStateList track = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{BLUE, SWITCH_OFF});
        sw.setTrackTintList(track);
        sw.setThumbTintList(ColorStateList.valueOf(ON_PRIMARY));
        sw.setContentDescription(title);
        sw.setChecked(get.getAsBoolean());
        sw.setOnCheckedChangeListener((b, checked) -> set.accept(checked));
        row.addView(sw);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
    }

    private void cycleRow(LinearLayout body, String title, String sub,
                          Supplier<String> get, Supplier<String> cycle) {
        cycleRowDyn(body, title, sub == null ? null : () -> sub, get, cycle);
    }

    /** 副标题随档位变的循环行(如候选排序四档各一句说明)。 */
    private void cycleRowDyn(LinearLayout body, String title,
                          Supplier<String> sub, Supplier<String> get,
                          Supplier<String> cycle) {
        LinearLayout row = rowBase(body, title, sub == null ? null : sub.get());
        TextView value = text(get.get(), 13.5f, BLUE_DEEP);
        value.setPadding(dp(6), 0, dp(2), 0);
        row.addView(value);
        TextView arrow = text(" ›", 15, ARROW);
        arrow.setPadding(0, 0, 0, 0);
        row.addView(arrow);
        row.setOnClickListener(v -> {
            value.setText(cycle.get());
            if (sub != null && row.getChildAt(0) instanceof LinearLayout) {
                LinearLayout texts = (LinearLayout) row.getChildAt(0);
                if (texts.getChildCount() > 1
                        && texts.getChildAt(1) instanceof TextView) {
                    ((TextView) texts.getChildAt(1)).setText(sub.get());
                }
            }
        });
    }

    /** 返回右侧状态文字控件。 */
    private TextView actionRow(LinearLayout body, String title,
                               View.OnClickListener click) {
        LinearLayout row = rowBase(body, title, null);
        TextView value = text("", 12.5f, SUB);
        value.setPadding(dp(6), 0, dp(2), 0);
        row.addView(value);
        TextView arrow = text(" ›", 15, ARROW);
        arrow.setPadding(0, 0, 0, 0);
        row.addView(arrow);
        row.setOnClickListener(click);
        return value;
    }

    private GradientDrawable roundedBg(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(fill);
        if (stroke != 0) g.setStroke(Math.max(1, dp(0.75f)), stroke);
        return g;
    }

    /** 页面底:一层很浅的蓝灰,分组容器靠它浮起来,不用渐变。 */
    private GradientDrawable pageBackground() {
        return roundedBg(PAGE_BG, 0, 0);
    }

    /** 悬浮容器:圆角 20 + 极淡描边 + 一层轻阴影,按下时浅蓝。 */
    private void applyBubble(View v, int fill, float radiusDp, float elevationDp) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(TINT, BUBBLE_STROKE, radiusDp));
        sd.addState(new int[]{}, roundedBg(fill, BUBBLE_STROKE, radiusDp));
        v.setBackground(sd);
        v.setElevation(dp(elevationDp));
        v.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        v.setClipToOutline(false);
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    /** 分组内说明:小字,不抢行。 */
    private TextView note(LinearLayout body, String s) {
        TextView t = text(s, 12, SUB);
        t.setLineSpacing(dp(3), 1f);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(2), 0, dp(10));
        (currentBody != null ? currentBody : body).addView(t, lp);
        return t;
    }

    /** 操作结果状态行,空时不占高。 */
    private TextView statusText(LinearLayout body) {
        TextView t = text("", 12.5f, BLUE_DEEP);
        t.setPadding(dp(6), dp(4), dp(6), dp(8));
        (currentBody != null ? currentBody : body).addView(t);
        return t;
    }

    /** 一排按钮平分宽度,不再整排堆叠。 */
    private void buttonRow(LinearLayout body, Button... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, dp(2), 0, dp(10));
        row.setLayoutParams(rp);
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, dp(42), 1f);
            if (i > 0) p.setMargins(dp(8), 0, 0, 0);
            row.addView(buttons[i], p);
        }
        (currentBody != null ? currentBody : body).addView(row);
    }

    private Button button(String s, boolean primary, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(13.5f);
        b.setTextColor(new ColorStateList(
                new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{primary ? Theme.mix(ON_PRIMARY, BLUE, 0.55f) : SUB,
                        primary ? ON_PRIMARY : INK}));
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        StateListDrawable sd = new StateListDrawable();
        if (primary) {
            sd.addState(new int[]{-android.R.attr.state_enabled},
                    roundedBg(Theme.mix(BLUE, PAGE_BG, 0.55f), 0, 16));
            sd.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(BLUE_DEEP, 0, 16));
            sd.addState(new int[]{}, roundedBg(BLUE, 0, 16));
        } else {
            sd.addState(new int[]{-android.R.attr.state_enabled},
                    roundedBg(Theme.mix(CARD, PAGE_BG, 0.45f),
                            BUBBLE_STROKE, 16));
            sd.addState(new int[]{android.R.attr.state_pressed},
                    roundedBg(TINT, BUBBLE_STROKE, 16));
            sd.addState(new int[]{}, roundedBg(CARD, BUBBLE_STROKE, 16));
        }
        b.setBackground(sd);
        b.setElevation(dp(primary ? 2 : 1));
        b.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        b.setClipToOutline(false);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setOnClickListener(click);
        return b;
    }

    /** 输入框:标签+浅蓝输入区,直接放折叠容器里,不再套一层白卡。 */
    private EditText field(LinearLayout body, String label, String value,
                           boolean password) {
        LinearLayout wrap = fieldBubble(body, label);
        EditText e = new EditText(this);
        e.setHintTextColor(ARROW);
        e.setText(value);
        e.setTextColor(INK);
        e.setTextSize(13.5f);
        e.setSingleLine(true);
        e.setBackground(roundedBg(FIELD_BG, 0, 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        if (password) {
            e.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        wrap.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        summonKeyboardOnTap(e);
        return e;
    }

    private EditText promptField(LinearLayout body, String label, String value,
                                 String hint, int minLines) {
        LinearLayout wrap = fieldBubble(body, label);
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(ARROW);
        e.setText(value);
        e.setTextColor(INK);
        e.setTextSize(13.5f);
        e.setSingleLine(false);
        e.setMinLines(minLines);
        e.setGravity(Gravity.TOP);
        e.setBackground(roundedBg(FIELD_BG, 0, 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        wrap.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        summonKeyboardOnTap(e);
        return e;
    }

    /**
     * 设置页输入框点按必须呼出键盘:此前只靠系统默认焦点行为,
     * 页面 GONE/VISIBLE 切换后焦点残留在隐藏页,点输入框键盘
     * 不出来。点按/获焦都显式 requestFocus + showSoftInput。
     */
    private void summonKeyboardOnTap(EditText e) {
        e.setFocusable(true);
        e.setFocusableInTouchMode(true);
        e.setOnClickListener(v -> {
            e.requestFocus();
            summonKeyboard(e);
        });
        e.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) return;
            v.post(() -> summonKeyboard(e));
        });
    }

    /**
     * 强制呼键盘:SHOW_IMPLICIT 在用户用返回键收过键盘后会被
     * 系统忽略(0.0.49 真机仍呼不出),必须 restartInput 重新
     * 绑定输入连接再 showSoftInput(0)。延迟一帧等焦点落定,
     * 再补一次,防页面切换动画期间被吞。
     */
    private void summonKeyboard(EditText e) {
        InputMethodManager imm = (InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
        if (imm == null) return;
        imm.restartInput(e);
        imm.showSoftInput(e, 0);
        e.postDelayed(() -> {
            if (e.hasFocus()) imm.showSoftInput(e, 0);
        }, 120);
    }

    private LinearLayout fieldBubble(LinearLayout body, String label) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(14), dp(8), dp(14), dp(4));
        TextView lab = text(label, 11.5f, SUB);
        lab.setPadding(dp(2), 0, dp(2), dp(6));
        wrap.addView(lab);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        (currentBody != null ? currentBody : body).addView(wrap, lp);
        return wrap;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
