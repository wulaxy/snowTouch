package com.wulaxy.xueqingime;

import android.animation.ValueAnimator;
import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.text.style.ReplacementSpan;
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
    // 色板:构造视图时从 Theme 当前色板吸进实例字段;切换主题后
    // 重建一次输入视图即可全部换色,不重启输入法进程。
    private int BLUE = Theme.BLUE;
    private int BLUE_DEEP = Theme.BLUE_DEEP;
    private int INK = Theme.INK;
    private int MUTED = Theme.MUTED;
    private int COMP_INK = Theme.COMP_INK;
    private int COMP_CURSOR = Theme.COMP_CURSOR;
    private int SUB = Theme.SUB;
    private int LINE = Theme.LINE;
    private int BG = Theme.BG;
    private int BG_TOP = Theme.BG_TOP;
    private int TOPBAR = Theme.TOPBAR;
    private int FUNC = Theme.FUNC;
    private int FUNC_PRESSED = Theme.FUNC_PRESSED;
    private int KEY_PRESSED = Theme.KEY_PRESSED;
    private int TINT = Theme.TINT;
    private int ICON = Theme.ICON;
    private int DANGER = Theme.DANGER;
    private int WARN = Theme.WARN;
    private int KEY_FACE = Theme.KEY_FACE;
    private int CARD = Theme.CARD;
    private int OVERLAY = Theme.OVERLAY;
    private int OVERLAY_SOFT = Theme.OVERLAY_SOFT;
    private int ON_PRIMARY = Theme.ON_PRIMARY;
    private int SHADOW = Theme.SHADOW;
    private int KEY_RADIUS = Theme.KEY_RADIUS_DP;
    private boolean THEME_OUTLINE = Theme.OUTLINE;
    private boolean THEME_SHADOW = Theme.SHADOW_ON;
    private int KEY_SHAPE = Theme.KEY_SHAPE;
    private int KEY_TEXTURE = Theme.KEY_TEXTURE;
    private int KEY_LAYER = Theme.KEY_LAYER;
    private int KEY_MATERIAL = Theme.MATERIAL_ID;
    private String builtThemeKey = "";
    private boolean themeNeedsRebuild;
    private MaterialBackdrop rootBackdrop;
    private int rootInsetBottom;
    private boolean floatingNow;
    private FrameLayout topBarFrame;
    private LinearLayout topMiddleBox;
    private ScrollView voiceScroll;
    private LinearLayout voiceScrollBox;
    private int voiceTopBarH = TopBarLogic.TOPBAR_DP;
    private String voiceScrollKey = "";
    private final VoiceContextCache voiceContextCache =
            new VoiceContextCache();

    /**
     * 服务实例构造时 Theme 静态快照可能还是初始 0(进程刚起)或
     * 上一次设置页留下的旧值;onCreate/建视图前必须重新吸一次,
     * 否则首帧会拿 0 当颜色。
     */
    private void assignThemeColors() {
        BLUE = Theme.BLUE;
        BLUE_DEEP = Theme.BLUE_DEEP;
        INK = Theme.INK;
        MUTED = Theme.MUTED;
        COMP_INK = Theme.COMP_INK;
        COMP_CURSOR = Theme.COMP_CURSOR;
        SUB = Theme.SUB;
        LINE = Theme.LINE;
        BG = Theme.BG;
        BG_TOP = Theme.BG_TOP;
        TOPBAR = Theme.TOPBAR;
        FUNC = Theme.FUNC;
        FUNC_PRESSED = Theme.FUNC_PRESSED;
        KEY_PRESSED = Theme.KEY_PRESSED;
        TINT = Theme.TINT;
        ICON = Theme.ICON;
        DANGER = Theme.DANGER;
        WARN = Theme.WARN;
        KEY_FACE = Theme.KEY_FACE;
        CARD = Theme.CARD;
        OVERLAY = Theme.OVERLAY;
        OVERLAY_SOFT = Theme.OVERLAY_SOFT;
        ON_PRIMARY = Theme.ON_PRIMARY;
        SHADOW = Theme.SHADOW;
        KEY_RADIUS = Theme.KEY_RADIUS_DP;
        THEME_OUTLINE = Theme.OUTLINE;
        THEME_SHADOW = Theme.SHADOW_ON;
        KEY_SHAPE = Theme.KEY_SHAPE;
        KEY_TEXTURE = Theme.KEY_TEXTURE;
        KEY_LAYER = Theme.KEY_LAYER;
        KEY_MATERIAL = Theme.MATERIAL_ID;
    }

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
    private Shuangpin.Scheme shuangpinScheme = Shuangpin.Scheme.NONE;
    private final PinyinFeedback feedback = new PinyinFeedback();
    private String lastCommitted = ""; // 上一个上屏词,给候选做上下文搭配
    private List<String> contextPredictions = new ArrayList<>(); // 光标处联想
    private String contextTailCache = null; // 防 onUpdateSelection 反复刷新
    private long lastSpaceAtMs;

    // 后台线程发布、主线程读,volatile 保证看得见
    private volatile PinyinEngine engine;
    // 进程内复用:隔久了服务被销毁重建、进程还在时,不重解析 4.5MB
    // 词典+三张表(旧版每次 onCreate 都重来,键盘呼出半天没候选)。
    // 进程真被回收时静态自然没了,照旧后台加载。
    private static volatile PinyinEngine sharedEngine;
    private static volatile boolean sharedEngineLoading;
    private volatile S2T s2t;
    private volatile boolean s2tLoading;
    private boolean traditional;
    private SyncManager sync;
    private VoiceEngine voice;
    private boolean voiceWarmedReady; // 主线程读:模型预热完成才 true
    private final Handler main = new Handler(Looper.getMainLooper());
    // 语音预热延后 300ms:让键盘首帧/候选先出来,又不像旧版
    // 1.2 秒那样用户立刻长按说话时撞上没热完的识别器。
    // 长按说话时仍立即预热。
    private final Runnable delayedPrewarm = () -> {
        if (!isPasswordField() && voice != null && voice.modelReady()) {
            voice.prewarm();
        }
    };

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
    private HorizontalScrollView candScroll;   // 顶栏第一行候选(剪贴板打开时让位给页签)
    private HorizontalScrollView candScroll2;  // 顶栏第二行候选(剪贴板打开时让位给同步/关闭)
    private LinearLayout clipTopTabs;          // 剪贴板打开:搜索+本地/云端页签占顶栏第一行
    private LinearLayout clipTopActions;       // 剪贴板打开:排序选择+同步占顶栏第二行
    private int clipSortMode = 1;              // 0优先 1最新 2常用 3固定;默认最新(时间降序)
    private boolean clipSearchMode;            // 搜索态:面板缩到上半,键盘露出打字过滤
    private final StringBuilder clipQuery = new StringBuilder();
    private TextView clipSearchView;
    private TextView clipSearchClear;
    private TextView funcAppContentBtn;        // 四宫格应用内容:自动/抬高/遮盖
    private TextView funcFloatingBtn;          // 四宫格悬浮键盘:开/关
    private LinearLayout funcAppContentTile;   // 应用内容瓷砖(选中态底色)
    private LinearLayout funcFloatingTile;     // 悬浮键盘瓷砖(选中态底色)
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
    private boolean clipSelectMode;        // 剪贴板多选
    private final java.util.LinkedHashMap<String, ClipItem> clipSelected =
            new java.util.LinkedHashMap<>();
    private final List<ClipItem> clipVisible = new ArrayList<>();
    private ScrollView clipScroll;
    private int clipPendingScrollY = -1;
    private LinearLayout clipSelectTop;     // 多选顶栏第一行:已选数量/全选/退出
    private LinearLayout clipSelectActions; // 多选顶栏第二行:单条操作/同步所选/删除
    private TextView clipSelectCount;
    private TextView clipSelectAllBtn;
    private TextView clipSelectDeleteBtn;
    private TextView clipSelectOperateBtn;
    private TextView clipSelectSyncBtn;
    private LinearLayout funcPanel;
    private LinearLayout editPanel;
    private FrameLayout emojiPanel;
    private FrameLayout symbolPanel;      // 独立符号页(分类网格可滚动)
    private SymbolGridView symbolGridView; // 自绘网格(只画可见行,不逐符号建 View)
    private final String[][][] symbolBaseCache = new String[2][][]; // 六段基础符号(中/英各一份)
    private int symbolCat;  // 面板分类(下排):标点/数学/货币单位/箭头特殊/希腊
    private int symbolSort; // 排序(上排):常用/时间/自定义/默认
    private LinearLayout topBarView;
    private View topDivider;
    private EmojiGridView emojiGridView; // 自绘网格(0.0.22 滚动优化)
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
    private SwipePickView emojiCatPicker;  // 表情分类选择框(中间固定框)
    private SwipePickView symbolCatPicker; // 符号分类选择框(中间固定框)
    private SwipePickView emojiSortPicker; // 表情排序(滑动选择)
    private SwipePickView symbolSortPicker;// 符号排序(滑动选择)
    private SwipePickView clipSortPicker;  // 剪贴板排序(滑动选择)
    private SwipePickView clipTabPicker;   // 剪贴板本地/云端(滑动二选一)
    // 表情搜索:搜索框恒占上栏第一行(组词不消失),下栏第二行
    // 是打字候选栏(拼音候选,没组词空着不放常用词),
    // 结果贴键盘区上方,退出回表情面板
    private LinearLayout emojiSearchBar;
    private LinearLayout emojiSearchResults;
    private EmojiGridView emojiSearchGrid;
    private TextView emojiSearchEmpty;
    private TextView emojiSearchQueryView;
    private TextView emojiSearchClear;
    private boolean emojiSearchMode;
    private final StringBuilder emojiQuery = new StringBuilder();
    // 键盘内翻译模式(0.0.9;0.0.28 复用顶栏两行):状态机在
    // TranslateMode,这里只管顶栏原文/译文/语言框与防抖/联网
    private final TranslateMode translateMode = new TranslateMode();
    private final TranslateCache translateCache = new TranslateCache(); // 多句 LRU,重复译秒出
    private final Runnable translateDebounce = this::doTranslateNow;
    // 0.0.75 中英键状态机:按下即切、轻点保持、长按临时、松手/取消回退
    private final LangKeyLogic langLogic = new LangKeyLogic(true);
    private Bitmap emojiIconBitmap;
    private boolean emojiIconTried;
    private final Runnable insetsKick = () -> {
        try {
            if (rootView == null || getWindow() == null) return;
            applyFloatingWindow();
            rootView.requestLayout();
            rootView.requestApplyInsets();
            Window window = getWindow().getWindow();
            if (window != null) window.getDecorView().requestLayout();
        } catch (Throwable t) {
            CrashLog.write(this, "ime-insets-kick", t);
        }
    };
    private final java.util.List<KeyView> symbolKeys = new ArrayList<>();
    private KeyView emojiKey; // 底行表情/符号键,长按中英翻符号期间原地同步激活态不重建
    private KeyView symbolKey;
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
    private int voiceNoticePage = SettingsActivity.PAGE_VOICE; // 去设置落到哪一页

    private volatile boolean recording;
    private volatile boolean tailCapture; // 松手后多录 450ms 收字尾,期间界面已切识别中
    private long recordStartMs;
    private boolean recordCancelArmed;
    private Thread recordThread;
    private final short[] recordBuf = new short[16000 * 60];
    private int recordLen;
    private volatile double recordLevelDb = -60; // 实时电平,气泡显示
    private volatile double recordMaxPeak;       // 本次录音最大峰值,判麦克风没声音
    private volatile boolean recordError;        // AudioRecord 启动失败/读取出错
    private int voiceErrorToken;                 // 错误气泡自动收起的代次,防误收新录音气泡
    private volatile VoiceEarlyRecognizer voiceEarly; // 预览关闭时沿用 0.0.77 后台分段提前识别
    private static final long EARLY_AWAIT_MS = 60000L; // 宁可等后台分段跑完,也不把半截当结果
    private volatile VoicePreviewSession voicePreview;    // 预览开启时录音中后台窗口预览会话
    private volatile VoiceStreamSession voiceStream;      // 流式档录音中同一流解码会话
    private int voiceRecordTier;                 // 本次录音实际生效档(含流式)
    private boolean voiceRecordStreamingAllowed; // 本次录音是否允许流式
    private final VoiceStreamCommitGate voiceStreamCommit =
            new VoiceStreamCommitGate();             // 流式结果单次上屏门
    private boolean setVoicePreviewOn = true;    // 内部开关 voice_preview_on(默认开)
    private final VoiceSessionGate voiceSessionGate = new VoiceSessionGate();
    private long voiceSessionId;                 // 每次录音独立 sessionId
    private InputConnection voiceSessionIc;      // 开始录音时输入连接,上屏前校验
    private String voiceSessionPkg = "";         // 开始录音时包名,上屏前校验
    private boolean voicePreviewFeature;         // 本次录音是否启用预览功能(决定最终主路径)
    private String voicePreviewText;             // 录音中顶栏预览文字,只显示不上屏
    private int voicePreviewStableLen;           // 预览稳定前缀长度(正常色),其余浅色
    private String voicePreviewSnapshot = "";    // 松手时已累计预览,仅供整段失败兜底
    private String recordVoiceContext = "";      // 本次录音的动态热词话题上下文
    private String recordVoiceCache = "";        // 本次录音的最近 100 字输出缓存
    private volatile long voiceReleaseMs;        // 松手时刻,算松手→出字总耗时
    private String voiceEditOriginal;            // 刚上屏的语音文本(等用户改后学习)
    private String voiceEditAnchor;              // 上屏前光标前尾部,定位改后区段
    private String[] voiceEditPending;           // 防抖中的待学改动对
    private final Runnable voiceEditFinalizeRunnable = this::finalizeVoiceEdit;

    // 屏幕密度缓存:dp() 在 onDraw/每键布局里被调几百次,
    // 不必每次 getResources().getDisplayMetrics()
    private float density = 1f;

    private int dp(float v) {
        return (int) (v * density + 0.5f);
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

    /** 材质包只改键/按钮形状,不改卡片/弹窗的大圆角;默认材质原样返回。 */
    private float materialShapeRadius(float radiusDp) {
        if (KEY_MATERIAL == Theme.MATERIAL_DEFAULT) return radiusDp;
        if (KEY_SHAPE == Theme.SHAPE_CAPSULE) return 999f;
        if (KEY_SHAPE == Theme.SHAPE_SQUARE) return Math.min(radiusDp, 3f);
        return radiusDp;
    }

    /**
     * 带按下态的圆角底。注意必须每个 View 一份:Drawable 的 state/bounds
     * 是实例属性,共享一份会串按下态、bounds 还会画成别的 View 的尺寸。
     */
    private StateListDrawable pressBg(int fill, int pressed, float radiusDp) {
        StateListDrawable sd = new StateListDrawable();
        float rad = materialShapeRadius(radiusDp);
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(pressed, 0, rad));
        // 实心键带一圈细描边,白键在浅底上边缘更清爽;透明底不描
        sd.addState(new int[]{}, roundedBg(fill,
                fill == 0 || !THEME_OUTLINE ? 0 : LINE, rad));
        return sd;
    }

    // ---------- 选中态 S2:蓝字+蓝框,无底色无下划线(全局统一) ----------
    // 页签/排序/分类/候选首选/语言/搜索词等文字选中都走这里:
    // 选中深蓝字+统一圆角蓝色细框,未选灰/墨字无框;按下才有
    // 瞬时浅蓝反馈。不再画文字下划线,各页选框胖瘦一致。

    private void styleSelectedText(TextView t, boolean sel,
                                   int selColor, int normalColor) {
        styleSelectedText(t, sel, selColor, normalColor, TINT);
    }

    // 选中态字重:每次候选都 Typeface.create 会走一遍字型查找,
    // 两种（中/常规）建一次全局复用
    private static final Typeface TF_MEDIUM =
            Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface TF_NORMAL = Typeface.DEFAULT;

    /** 全局统一样式选择框底:选中蓝框,未选无框,按下浅蓝瞬时反馈。 */
    private StateListDrawable selectBoxBg(boolean sel, int pressedColor) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(pressedColor, sel ? BLUE : 0,
                        CategoryPicker.SEL_RADIUS_DP));
        sd.addState(new int[]{}, sel
                ? roundedBg(0x00000000, BLUE, CategoryPicker.SEL_RADIUS_DP)
                : roundedBg(0x00000000, 0, CategoryPicker.SEL_RADIUS_DP));
        return sd;
    }

    private void styleSelectedText(TextView t, boolean sel,
                                   int selColor, int normalColor,
                                   int pressedColor) {
        t.setTextColor(sel ? selColor : normalColor);
        t.setTypeface(sel ? TF_MEDIUM : TF_NORMAL);
        t.setSelected(sel);
        // 去掉选中文字下划线:蓝字+蓝框已表明选中
        int flags = t.getPaintFlags()
                & ~Paint.UNDERLINE_TEXT_FLAG;
        t.setPaintFlags(flags);
        t.setBackground(selectBoxBg(sel, pressedColor));
    }

    /** 行/图标选中态:改为统一蓝框样式(无下划线),按下浅蓝反馈。 */
    private StateListDrawable selLineBg(boolean sel, boolean center,
                                        float lineWDp, float bottomDp,
                                        float leftDp) {
        return selectBoxBg(sel, TINT);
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
        density = getResources().getDisplayMetrics().density;
        Prefs.loadTheme(this); // 主题先就位,再建任何视图
        assignThemeColors();
        CrashLog.install(this);
        traditional = Prefs.traditional(this);
        voice = new VoiceEngine(this);
        VoiceEngine.setRecordingGuard(() -> recording);
        // 预热状态变化回调刷新空格波形:未录音时红=还没预热好,
        // 热好恢复正常色。不轮询,状态变了才刷。
        voice.setReadyListener(ready -> main.post(() -> {
            voiceWarmedReady = ready;
            refreshSpaceWaveform();
        }));
        sync = new SyncManager(this);
        sync.setPasswordGuard(this::isPasswordField);
        sync.setListener(() -> {
            if (engine != null) engine.setLearned(Prefs.learnOn(this)
                    ? Prefs.userWords(this) : java.util.Collections.emptyMap());
            if (clipboardPanel != null && clipboardPanel.getVisibility() == View.VISIBLE) {
                refreshClipboardList();
            }
        });
        sync.start();
        if (sharedEngine != null) {
            engine = sharedEngine;
            CrashLog.event(this, "pinyin-load", "复用进程内词典引擎");
        } else if (!sharedEngineLoading) {
            sharedEngineLoading = true;
            long loadT0 = System.currentTimeMillis();
            Thread loadThread = new Thread(() -> {
            try {
                PinyinEngine e = new PinyinEngine(getAssets().open("pinyin.txt"));
                e.setDictConfig(Prefs.dictConfig(this));
                e.setPhrases(Prefs.phrases(this));
                e.setLearned(Prefs.learnOn(this) ? Prefs.userWords(this)
                        : java.util.Collections.emptyMap());
                e.setFuzzy(Prefs.fuzzyOn(this));
                e.setKeyNeighbor(Prefs.keyNeighborOn(this));
                e.setSortMode(Prefs.candSortIdx(this));
                // 词典本体就绪先发布能打字,三张可选表随后补:
                // 以前串行等全部解析完,切输入法立刻打字候选为空。
                // 表在引擎里整表换引用发布,打字中补上也安全
                engine = e;
                sharedEngine = e;
                CrashLog.event(this, "pinyin-load", "词典本体就绪 ms="
                        + (System.currentTimeMillis() - loadT0));
                main.post(this::updateCandidates);
                // 三张可选表低优先级慢慢补,不跟打字/键盘呼出抢 CPU
                Thread.currentThread().setPriority(Thread.MIN_PRIORITY + 1);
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
                CrashLog.event(this, "pinyin-load", "可选表补齐 ms="
                        + (System.currentTimeMillis() - loadT0));
                main.post(this::updateCandidates);
            } catch (Throwable t) {
                CrashLog.write(this, "pinyin-load", t);
            } finally {
                sharedEngineLoading = false;
            }
            }, "pinyin-load");
            loadThread.setPriority(Thread.MAX_PRIORITY - 1);
            loadThread.start();
        }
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

    /**
     * 系统内存压力:闲置释放延到 30 分钟后,靠这里兜底——前台
     * 告急或进程进后台就主动释放识别器,不无上限常驻近 1GB
     * 增强模型;收键盘的 TRIM_UI_HIDDEN 不放(见 VoiceWarmPolicy)。
     * 录音中不放,免得打断正在说的话。
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        try {
            if (voice != null && !recording
                    && VoiceWarmPolicy.shouldReleaseOnTrim(level)) {
                CrashLog.event(this, "voice-trim",
                        "内存压力释放识别器 level=" + level);
                voice.release();
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onDestroy() {
        try { stopRecording(false); } catch (Throwable ignored) {}
        if (sync != null) sync.stop();
        if (voice != null) voice.destroy();
        super.onDestroy();
    }

    private void refreshSettings() {
        Prefs.loadTheme(this);
        if (rootView != null
                && !Theme.currentKey().equals(builtThemeKey)) {
            themeNeedsRebuild = true;
        }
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
        shuangpinScheme = Shuangpin.fromKey(Prefs.shuangpinScheme(this));
        setVoicePreviewOn = Prefs.voicePreviewOn(this);
        if (engine != null) {
            engine.setLearned(setLearnOn ? Prefs.userWords(this)
                    : java.util.Collections.emptyMap());
            engine.setFuzzy(Prefs.fuzzyOn(this));
            engine.setKeyNeighbor(Prefs.keyNeighborOn(this));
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
     * 应用内容三档:自动(竖抬横遮)/抬高/遮盖。遮盖=横屏进
     * fullscreen extract 铺满盖住应用;竖屏遮盖没有安全做法,
     * 实际仍抬高并在四宫格状态字里明说「遮盖 · 抬高」,不静默。
     * 悬浮键盘开着恒不进 extract。
     */
    @Override
    public boolean onEvaluateFullscreenMode() {
        try {
            boolean landscape = getResources().getConfiguration().orientation
                    == Configuration.ORIENTATION_LANDSCAPE;
            return TopBarLogic.useFullscreenExtract(
                    Prefs.appContentMode(this),
                    Prefs.floatingKeyboard(this), landscape);
        } catch (Throwable t) {
            CrashLog.write(this, "fullscreen-mode", t);
            return false; // 出错恒普通模式,键盘先出来
        }
    }

    /**
     * 非全屏时按键盘根视图在窗口中的实际顶部显式报 IME insets,
     * 防止首次弹出时窗口布局未稳导致 WhatsApp 等 edge-to-edge 应用
     * 收不到正确的输入法高度而不抬高;全屏 extract 保持系统默认不缩应用。
     */
    @Override
    public void onComputeInsets(Insets outInsets) {
        super.onComputeInsets(outInsets);
        try {
            if (isFullscreenMode() || isExtractViewShown()) return;
            View input = rootView;
            if (input == null || input.getHeight() <= 0) return;
            int[] loc = new int[2];
            input.getLocationInWindow(loc);
            outInsets.contentTopInsets = loc[1];
            outInsets.visibleTopInsets = loc[1];
        } catch (Throwable t) {
            CrashLog.write(this, "compute-insets", t);
        }
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        try {
            applyFloatingWindow(); // 系统每次显示可能重置窗口属性
            // 窗口真正可见后补一次重排/insets 分发,强制 IME insets 源框重报:
            // 首帧窗口还没显示时 requestLayout 可能被吞,应用要等拖高度才抬高
            main.removeCallbacks(insetsKick);
            main.post(insetsKick);
            main.postDelayed(insetsKick, 80);
            refreshSpaceWaveform();
            // 预热延后 300ms:先让键盘首帧出来,不抢呼出那一下
            main.removeCallbacks(delayedPrewarm);
            main.postDelayed(delayedPrewarm,
                    VoiceWarmPolicy.PREWARM_DELAY_MS);
        } catch (Throwable t) {
            CrashLog.write(this, "window-shown", t);
        }
    }

    /** 旋转时重算高度:横屏封顶、竖屏恢复,不等下次打开键盘。 */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        try {
            updateFullscreenMode();
            bodyDp = defaultBodyDp();
            if (clipSavedBodyDp > 0) clipSavedBodyDp = bodyDp;
            applyBodyHeight();
            // 横竖屏各记一份位置:旋转后重新按当前方向读取
            floatXDp = Float.NaN;
            floatBottomDp = Float.NaN;
            applyFloatingWindow(); // 旋转后悬浮宽/位置按新屏钳制
            refreshFuncSwitches(); // 横竖屏切换后应用内容实际效果跟着变
        } catch (Throwable t) {
            CrashLog.write(this, "config-changed", t);
        }
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        try {
            onStartInputViewInner(info, restarting);
        } catch (Throwable t) {
            // 启动刷新出任何错都不许键盘呼不出来:记日志,键盘照常显示
            CrashLog.write(this, "start-input-view", t);
        }
    }

    private void onStartInputViewInner(EditorInfo info, boolean restarting) {
        refreshSettings();
        // 设置页换了主题:整棵视图按新色板重建一次,键盘立即生效,
        // 不用重开输入法(重建后 rootView/keysBox 等都指向新视图)
        if (themeNeedsRebuild) {
            setInputView(onCreateInputViewInner());
        }
        bodyDp = defaultBodyDp(); // 每次打开回到默认高度,拖动只当次有效
        closePanels();
        if (keysBox != null) buildKeys(); // 高度等设置改完回来即生效
        applyBodyHeight();
        applyFloatingWindow();
        refreshFuncSwitches();
        refreshHandle();
        invalidatePolish();
        exitTranslateMode();
        lastCommitted = "";
        contextTailCache = null;
        clearVoiceEditWatch();
        composition.setLength(0);
        feedback.clearPick();
        feedback.clearShown();
        refreshContextFromCursor();
        updateCandidates();
        if (!isPasswordField()) {
            sync.captureCurrent(); // 后台读不到,打开键盘补读刚复制的
            main.removeCallbacks(delayedPrewarm);
            main.postDelayed(delayedPrewarm,
                    VoiceWarmPolicy.PREWARM_DELAY_MS);
        }
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        // 任一步抛错都不许挡住 stopRecording:录音状态卡住后
        // 长按空格会被 startVoiceFromSpace 静默吞掉,按了没反应
        try { closePanels(); } catch (Throwable t) {
            CrashLog.write(this, "finish-input-view", t);
        }
        try { invalidatePolish(); } catch (Throwable ignored) {}
        try { exitEmojiSearch(false); } catch (Throwable ignored) {}
        try { exitTranslateMode(); } catch (Throwable ignored) {}
        try { finalizeVoiceEdit(); } catch (Throwable ignored) {}
        try { clearVoiceEditWatch(); } catch (Throwable ignored) {}
        feedback.clearPick();
        feedback.clearShown();
        stopRecording(false);
        main.removeCallbacks(delayedPrewarm);
        main.removeCallbacks(insetsKick);
        try { if (voice != null) voice.scheduleIdleRelease(); }
        catch (Throwable ignored) {}
        super.onFinishInputView(finishingInput);
    }

    // ---------- 界面 ----------

    @Override
    public View onCreateInputView() {
        try {
            return onCreateInputViewInner();
        } catch (Throwable t) {
            // 建键盘界面任何一处出错都不许键盘呼不出来:
            // 记日志,给一个能看见的兜底面(点开设置看日志)。
            CrashLog.write(this, "create-input-view", t);
            TextView fallback = new TextView(this);
            fallback.setText("雪Touch 键盘启动出错,点这里打开设置看崩溃日志");
            fallback.setTextSize(16f);
            fallback.setPadding(dp(20), dp(28), dp(20), dp(28));
            fallback.setOnClickListener(v -> {
                try {
                    android.content.Intent it = new android.content.Intent(
                            this, SettingsActivity.class);
                    it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(it);
                } catch (Throwable ignored) {}
            });
            return fallback;
        }
    }

    private View onCreateInputViewInner() {
        // 键盘视图可能因配置变化重建:密度按当前资源再取一次,dp() 缓存不失效
        density = getResources().getDisplayMetrics().density;
        Prefs.loadTheme(this);
        assignThemeColors();
        builtThemeKey = Theme.currentKey();
        themeNeedsRebuild = false;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG_TOP, BG}));
        // 底部安全边距: 不让手势条压住空格键
        root.setPadding(0, 0, 0, dp(16));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = insets.getSystemWindowInsetBottom();
            rootInsetBottom = Math.max(dp(14), bottom + dp(4));
            applyRootPadding(v);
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
                new int[]{KEY_FACE, TOPBAR}));
        topBox.setPadding(dp(TopBarLogic.TOPBAR_SIDE_PAD_DP), 0,
                dp(TopBarLogic.TOPBAR_SIDE_PAD_DP), 0);
        topBarView = topBox;
        // 左侧四键区:2 列×2 行,每键 32×40.5,总宽 64
        LinearLayout leftGrid = new LinearLayout(this);
        leftGrid.setOrientation(LinearLayout.VERTICAL);
        translateTopBtn = iconButton(IconView.TRANSLATE, v -> {
            if (translateMode.isActive()) exitTranslateMode();
            else enterTranslateMode();
        });
        tradTopBtn = iconButton(IconView.TRAD, v -> {
            toggleTraditional();
        });
        tradTopIcon = (IconView) ((FrameLayout) tradTopBtn).getChildAt(0);
        translateTopIcon =
                (IconView) ((FrameLayout) translateTopBtn).getChildAt(0);
        tradTopBtn.setContentDescription("繁简切换");
        // 调换后:翻译↔剪贴板、表情↔繁简(符号仍底行)
        View[][] leftKeys = {
            {iconButton(IconView.EDIT, v -> { togglePanel(editPanel); }),
             iconButton(IconView.CLIPBOARD, v -> { toggleClipboardPanel(); })},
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
        leftInnerV.setBackgroundColor(Theme.DIVIDER);
        FrameLayout.LayoutParams innerVLp = new FrameLayout.LayoutParams(
                Math.max(1, dp(TopBarLogic.TOP_DIVIDER_THICKNESS_DP)),
                dp(TopBarLogic.TOP_DIVIDER_V_LEN_DP));
        innerVLp.gravity = Gravity.CENTER;
        leftBox.addView(leftInnerV, innerVLp);
        View leftInnerH = new View(this);
        leftInnerH.setBackgroundColor(Theme.DIVIDER);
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
        searchField.setBackground(roundedBg(KEY_FACE, LINE, 999));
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
                0, dp(Theme.MIN_TOUCH_DP), 1f);
        searchLp.setMargins(0, 0, dp(8), 0);
        clipTopTabs.addView(searchField, searchLp);
        // 本地/云端二选一也走同款滑动选择:窗格放得下(约 124dp),
        // 不挤搜索框;滑动中只预览选中样式,松手才重建列表
        clipTabPicker = new SwipePickView(this,
                new String[]{"本地", "云端"}, null, 62, 66,
                SwipePickView.MODE_SETTLE);
        clipTabPicker.setSelected(0);
        clipTabPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 选中样式由 SwipePickView 自己刷,不重建卡片
            }

            @Override
            public void onCommit(int index) {
                clipCloudTab = index == 1;
                if (clipSelectMode) exitClipSelect();
                else refreshClipboardList();
            }
        });
        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(
                dp(140), ViewGroup.LayoutParams.MATCH_PARENT);
        clipTopTabs.addView(clipTabPicker, tabLp);
        FrameLayout.LayoutParams tabsLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        topBar.addView(clipTopTabs, tabsLp);
        // 多选顶栏覆盖第一条:已选数量 + 全选/退出(普通页签隐藏)
        clipSelectTop = new LinearLayout(this);
        clipSelectTop.setOrientation(LinearLayout.HORIZONTAL);
        clipSelectTop.setGravity(Gravity.CENTER_VERTICAL);
        clipSelectTop.setPadding(dp(12), 0, dp(4), 0);
        clipSelectTop.setBackgroundColor(TOPBAR);
        clipSelectTop.setClickable(true);
        clipSelectTop.setVisibility(View.GONE);
        clipSelectCount = new TextView(this);
        clipSelectCount.setTextSize(13.5f);
        clipSelectCount.setTextColor(INK);
        clipSelectCount.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        clipSelectCount.setSingleLine(true);
        clipSelectCount.setIncludeFontPadding(false);
        clipSelectCount.setGravity(Gravity.CENTER_VERTICAL);
        clipSelectTop.addView(clipSelectCount, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        clipSelectAllBtn = clipSelectTextButton("全选", BLUE_DEEP,
                v -> toggleSelectAllClips());
        clipSelectTop.addView(clipSelectAllBtn);
        TextView clipSelectExit = clipSelectTextButton("退出多选", MUTED,
                v -> exitClipSelect());
        clipSelectTop.addView(clipSelectExit);
        topBar.addView(clipSelectTop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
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
        // 排序也走同款滑动选择:最新/优先/常用/固定,滑进框选中,
        // 松手吸附后提交重建一次;点选立即生效
        final int[] sortModes = {1, 0, 2, 3};
        clipSortPicker = new SwipePickView(this,
                new String[]{"最新", "优先", "常用", "固定"}, null,
                56, 60, SwipePickView.MODE_SETTLE);
        clipSortPicker.setSelected(1);
        clipSortPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 滑动中只预览选中样式,不重排卡片
            }

            @Override
            public void onCommit(int index) {
                clipSortMode = sortModes[Math.max(0,
                        Math.min(sortModes.length - 1, index))];
                if (clipSelectMode) exitClipSelect();
                else refreshClipboardList();
            }
        });
        clipTopActions.addView(clipSortPicker,
                new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        // 返回键盘走右下四宫格返回态,这里不再放关闭;
        // 原位放同步入口,进剪贴板同步瓷砖(立即同步/自动/账号)
        TextView syncBtn = toolButton("同步", v -> {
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
        // 多选顶栏覆盖第二条:单条操作(仅选 1 条可用) + 同步所选 + 批量删除
        clipSelectActions = new LinearLayout(this);
        clipSelectActions.setOrientation(LinearLayout.HORIZONTAL);
        clipSelectActions.setGravity(Gravity.CENTER_VERTICAL);
        clipSelectActions.setPadding(dp(8), 0, dp(4), 0);
        clipSelectActions.setBackgroundColor(TOPBAR);
        clipSelectActions.setClickable(true);
        clipSelectActions.setVisibility(View.GONE);
        clipSelectOperateBtn = clipSelectTextButton("单条操作", BLUE_DEEP,
                v -> openSelectedActions());
        clipSelectActions.addView(clipSelectOperateBtn);
        clipSelectSyncBtn = clipSelectTextButton("同步所选", BLUE_DEEP,
                v -> openSelectedSyncActions());
        clipSelectActions.addView(clipSelectSyncBtn);
        View selectSpacer = new View(this);
        clipSelectActions.addView(selectSpacer, new LinearLayout.LayoutParams(
                0, 1, 1f));
        clipSelectDeleteBtn = clipSelectTextButton("删除", DANGER,
                v -> confirmDeleteSelectedClips());
        clipSelectActions.addView(clipSelectDeleteBtn);
        secondRow.addView(clipSelectActions, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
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
        topMiddleBox = middleBox;
        middleFrame.addView(middleBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        // 长语音打通块:平时隐藏,顶栏两排变成一块约五排高、
        // 内部上下滑动看全文(不设 maxLines/ellipsize);短文本
        // 与打字候选仍走原两排,不展开不跳高。
        voiceScroll = new ScrollView(this);
        voiceScroll.setVerticalScrollBarEnabled(false);
        voiceScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        voiceScroll.setFillViewport(false);
        voiceScroll.setBackgroundColor(TOPBAR);
        voiceScroll.setVisibility(View.GONE);
        voiceScrollBox = new LinearLayout(this);
        voiceScrollBox.setOrientation(LinearLayout.VERTICAL);
        voiceScrollBox.setPadding(dp(8), dp(4), dp(8), dp(4));
        voiceScroll.addView(voiceScrollBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        middleFrame.addView(voiceScroll, new FrameLayout.LayoutParams(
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
            // 语音结果态:这个位置就是优化(无字图标),不展开/不进功能
            if (voiceText != null && composition.length() == 0
                    && !translateMode.isActive()) {
                if (voiceNoticeSettings && !polishBusy
                        && polishPreview == null) {
                    openSettings(voiceNoticePage);
                } else {
                    onOptimizeClicked();
                }
                return;
            }
            // 返回态(表情搜索/表情/符号/剪贴板/剪贴板同步):
            // 点按直接回默认键盘,不逐层返回
            if (emojiSearchMode
                    || (emojiPanel != null
                    && emojiPanel.getVisibility() == View.VISIBLE)
                    || (symbolPanel != null
                    && symbolPanel.getVisibility() == View.VISIBLE)
                    || (clipboardPanel != null
                    && clipboardPanel.getVisibility() == View.VISIBLE)
                    || (funcPanel != null
                    && funcPanel.getVisibility() == View.VISIBLE
                    && funcClipboardContext)) {
                returnToDefaultKeyboard();
                return;
            }
            if (candExpanded) returnToDefaultKeyboard();
            else if (!candidates.isEmpty()) showPanel(candPanel);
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
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 27f));
        translateLangBox.addView(translateSwapBtn,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 27f));
        translateLangBox.addView(translateBottomLangBtn,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 27f));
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
        topBarFrame = topFrame;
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
        // 悬浮时把手是拖动窗口的唯一入口:热区比视觉再放一圈
        // (左/下各多几 dp),不抢候选与四宫格按钮
        topBox.post(() -> {
            if (topBox == null || handleBtn == null) return;
            android.graphics.Rect r = new android.graphics.Rect();
            handleBtn.getHitRect(r);
            int[] hp = new int[2];
            int[] tp = new int[2];
            handleBtn.getLocationInWindow(hp);
            topBox.getLocationInWindow(tp);
            r.offset(hp[0] - tp[0], hp[1] - tp[1]);
            r.inset(-dp(8), -dp(3));
            topBox.setTouchDelegate(
                    new android.view.TouchDelegate(r, handleBtn));
        });
        applyFloatingWindow();
        updateCandidates();
        return root;
    }

    /**
     * 悬浮键盘窗口:开=按宽度档位收窄居中、离底悬空、圆角透明窗边,
     * 应用在两侧下方露出来;关=恢复整宽贴底方角。横竖屏位置
     * 分别存(旋转后各回各的),每次应用都按当前屏与宽度档位钳制。
     */
    /** 悬浮外框留边(外阴影余量)+内边距,非悬浮=0 贴边。 */
    private static final int FLOAT_OUTER_PAD_DP = 5;
    private static final int FLOAT_INNER_PAD_DP = 4;
    private static final int FLOAT_RADIUS_DP = 20;

    private void applyRootPadding(View v) {
        int bottom = rootInsetBottom > 0 ? rootInsetBottom : dp(16);
        if (floatingNow) {
            int side = dp(FLOAT_OUTER_PAD_DP + FLOAT_INNER_PAD_DP);
            v.setPadding(side, side, side,
                    bottom + dp(FLOAT_OUTER_PAD_DP));
        } else {
            v.setPadding(0, 0, 0, bottom);
        }
    }

    /**
     * 根背景:非悬浮=原渐变(材质包非默认时叠纹理/层次);
     * 悬浮=外框圆角 20dp + 1dp 细描边 + 渐变/纹理 + 外留 5dp 给
     * 系统阴影,内再留 4dp 内边距,不再糊一块纯色方边。
     */
    private void applyRootChrome(boolean floating) {
        if (rootView == null) return;
        if (floating) {
            int outer = dp(FLOAT_OUTER_PAD_DP);
            MaterialBackdrop bd = new MaterialBackdrop();
            bd.configure(BG_TOP, BG, Theme.mix(LINE, BG, 0.12),
                    FLOAT_RADIUS_DP, 1.1f, KEY_TEXTURE, MUTED,
                    ON_PRIMARY, KEY_LAYER, density, true);
            rootBackdrop = bd;
            rootView.setBackground(new android.graphics.drawable.InsetDrawable(
                    bd, outer));
            rootView.setClipToOutline(true);
            rootView.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(outer, outer,
                            view.getWidth() - outer,
                            view.getHeight() - outer,
                            dp(FLOAT_RADIUS_DP));
                }
            });
            rootView.setElevation(dp(10));
        } else {
            if (KEY_TEXTURE == Theme.TEXTURE_NONE
                    && KEY_LAYER == Theme.LAYER_FLAT) {
                rootBackdrop = null;
                rootView.setBackground(new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{BG_TOP, BG}));
            } else {
                MaterialBackdrop bd = new MaterialBackdrop();
                bd.configure(BG_TOP, BG, 0, 0, 0, KEY_TEXTURE, MUTED,
                        ON_PRIMARY, KEY_LAYER, density, false);
                rootBackdrop = bd;
                rootView.setBackground(bd);
            }
            rootView.setClipToOutline(false);
            rootView.setOutlineProvider(null);
            rootView.setElevation(0);
        }
        rootView.requestLayout();
    }

    private void applyFloatingWindow() {
        boolean floating = Prefs.floatingKeyboard(this);
        floatingNow = floating;
        if (rootView != null) {
            applyRootPadding(rootView);
            applyRootChrome(floating);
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
        boolean landscape = TopBarLogic.isLandscape(screenWDp, screenHDp);
        int widthIdx = Prefs.floatWidthIdx(this);
        if (floating) {
            if (Float.isNaN(floatXDp)) {
                floatXDp = Prefs.floatXDp(this, landscape);
            }
            if (Float.isNaN(floatBottomDp)) {
                floatBottomDp = Prefs.floatBottomDp(this, landscape);
            }
            float xDp = TopBarLogic.clampFloatXDp(
                    floatXDp, screenWDp, screenHDp, widthIdx);
            float totalDp = TopBarLogic.totalHeightDp(
                    bodyDp < 0 ? defaultBodyDp() : bodyDp);
            float bottomDp = TopBarLogic.clampFloatBottomDp(
                    floatBottomDp, screenHDp, totalDp);
            floatXDp = xDp;
            floatBottomDp = bottomDp;
            lp.width = dp(TopBarLogic.floatingWidthDp(
                    screenWDp, screenHDp, widthIdx));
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
        window.getDecorView().requestLayout();
    }

    private float screenHeightDp() {
        android.util.DisplayMetrics dm =
                getResources().getDisplayMetrics();
        return dm.heightPixels / dm.density;
    }

    private boolean isLandscapeNow() {
        android.util.DisplayMetrics dm =
                getResources().getDisplayMetrics();
        return TopBarLogic.isLandscape(dm.widthPixels / dm.density,
                dm.heightPixels / dm.density);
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
            handleBtn.setBackground(pressBg(DANGER, Theme.shift(DANGER, -0.2), 10));
            handleIcon.setColor(ON_PRIMARY);
        } else {
            handleBtn.setBackground(custom
                    ? pressBg(BLUE, BLUE_DEEP, 10)
                    : pressBg(0x00000000, TINT, 10));
            handleIcon.setColor(custom ? ON_PRIMARY : ICON);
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

    /**
     * 返回直接回默认键盘,不逐层返回:关全部面板、退表情搜索、
     * 退翻译、关语言弹窗、清导航历史,一步到位。
     * 已在默认键盘时不调用(返回键交给系统收键盘)。
     */
    private void returnToDefaultKeyboard() {
        hideLangPopup();
        if (emojiSearchMode) exitEmojiSearch(false);
        if (translateMode.isActive()) exitTranslateMode();
        funcClipboardContext = false;
        closePanels();
        updateCandidates();
    }

    /** 是否不在默认键盘(有面板/搜索/翻译/弹窗开着)。 */
    private boolean nonDefaultState() {
        if (emojiSearchMode || translateMode.isActive()) return true;
        if (langPopup != null
                && langPopup.getVisibility() == View.VISIBLE) return true;
        for (View p : new View[]{clipboardPanel, funcPanel, editPanel,
                emojiPanel, symbolPanel, candPanel}) {
            if (p != null && p.getVisibility() == View.VISIBLE) {
                return true;
            }
        }
        return false;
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
        handleIcon = new IconView(IconView.HANDLE, ICON);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(24), dp(24));
        ip.gravity = Gravity.CENTER;
        f.addView(handleIcon, ip);
        final float[] downX = new float[1];
        final float[] downY = new float[1];
        final float[] startFloat = new float[2]; // 悬浮拖动起始 x/离底
        final long[] downTime = new long[1];
        final float[] startBody = new float[1];
        final float[] maxAbsDy = new float[1];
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
                            ? Prefs.floatXDp(ImeService.this, isLandscapeNow())
                            : floatXDp;
                    startFloat[1] = Float.isNaN(floatBottomDp)
                            ? Prefs.floatBottomDp(ImeService.this,
                                    isLandscapeNow())
                            : floatBottomDp;
                    downTime[0] = e.getEventTime();
                    startBody[0] = bodyDp < 0 ? defaultBodyDp() : bodyDp;
                    maxAbsDy[0] = 0;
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
                        // 悬浮时回默认位置
                        if (Prefs.floatingKeyboard(ImeService.this)) {
                            floatXDp = 0;
                            floatBottomDp =
                                    TopBarLogic.FLOAT_DEFAULT_BOTTOM_DP;
                            Prefs.setFloatPosDp(ImeService.this,
                                    isLandscapeNow(), 0,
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
                        // 悬浮拖动结束:按当前横竖屏记住位置
                        Prefs.setFloatPosDp(ImeService.this,
                                isLandscapeNow(),
                                Math.round(floatXDp),
                                Math.round(floatBottomDp));
                        updateCandidates();
                    } else {
                        // 调整高度:停在拖到的高度
                        refreshHandle();
                        updateCandidates(); // 清「松手关闭」提示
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
        symbolKeys.clear();
        // 0.0.74 五行等权填满键盘区(总高不变,每行等比):
        // 数字单独一排(点按 1-0,上滑/下滑各一排符号)、Q 行上滑一排符号、
        // A 行上滑、Z 行上滑、底行逗号/句号上滑《》<>。
        // 中英同槽全/半角对应,豆包 A/Z 原顺序不动,新符号接后面。
        String[][] zhRows = Punct.pageRows(symbolPage, true);
        String[][] enRows = Punct.pageRows(symbolPage, false);
        boolean symZh = symbolChinese();
        for (View row : new View[]{
                digitRow(zhRows[0], enRows[0], zhRows[4], enRows[4]),
                letterRow(ROWS[0], zhRows[1], enRows[1], 0),
                letterRow(ROWS[1], zhRows[2], enRows[2], 0.5f),
                thirdRow(zhRows[3], enRows[3]),
                bottomRow()}) {
            keysBox.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        syncSpaceBubbleColor(); // 重建空格键也跟上当前气泡色
    }

    /** 当前符号语言:直接跟当前中英语言(中英键按下即切,不再另叠临时翻转)。 */
    private boolean symbolChinese() {
        return chinese;
    }

    /** 中英/临时切换:原地换键面小符号与中英键蓝字,不重建按住的键。 */
    private void applySymbolLanguage() {
        boolean symZh = symbolChinese();
        for (KeyView k : symbolKeys) k.applySymbolLanguage(symZh);
        if (langKey != null) {
            langKey.langChinese = chinese;
            langKey.active = langLogic.isTemporary(); // 长按临时期间键面高亮,松手恢复
            langKey.invalidate();
        }
    }

    /** 底行表情/符号键激活态原地同步(不重建键盘)。 */
    private void syncBottomKeyActive() {
        if (emojiKey != null) {
            emojiKey.active = emojiPanel != null
                    && emojiPanel.getVisibility() == View.VISIBLE;
            emojiKey.invalidate();
        }
        if (symbolKey != null) {
            symbolKey.active = symbolPanel != null
                    && symbolPanel.getVisibility() == View.VISIBLE;
            symbolKey.invalidate();
        }
    }

    private void refreshSymbolPanelIfOpen() {
        if (symbolPanel != null
                && symbolPanel.getVisibility() == View.VISIBLE) {
            refreshSymbolPanel(true);
        }
    }

    /** 顶部横分隔线:与竖线/左四键十字同一套颜色粗细。 */
    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(Theme.DIVIDER);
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
                        Theme.DIVIDER),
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
        t.setBackground(pressBg(KEY_FACE, KEY_PRESSED, 999));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(36)));
        t.setOnClickListener(v -> {
            vibrate();
            click.onClick(v);
        });
        return t;
    }

    /** 顶栏线条图标按钮:统一描边风格,不用 emoji 当图标。 */
    private View iconButton(int type, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(this);
        // 按下反馈小圆角,不用胶囊(窄格圆弧溢出)
        f.setBackground(pressBg(0x00000000, TINT, 10));
        f.setLayoutParams(new LinearLayout.LayoutParams(
                dp(TopBarLogic.ICON_W_DP), dp(TopBarLogic.ICON_H_DP)));
        IconView icon = new IconView(type, ICON);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(17), dp(17));
        ip.gravity = Gravity.CENTER;
        f.addView(icon, ip);
        f.setContentDescription(iconButtonDesc(type));
        f.setOnClickListener(v -> {
            vibrate();
            click.onClick(v);
        });
        return f;
    }

    private static String iconButtonDesc(int type) {
        switch (type) {
            case IconView.EDIT: return "编辑";
            case IconView.CLIPBOARD: return "剪贴板";
            case IconView.TRANSLATE: return "翻译模式";
            case IconView.TRAD: return "繁简切换";
            case IconView.MENU: return "更多";
            default: return "";
        }
    }

    /** 数字键单独一排:点按 1-0,上滑/下滑各出一个符号。 */
    private LinearLayout digitRow(String[] upsZh, String[] upsEn,
                                  String[] downsZh, String[] downsEn) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        boolean symZh = symbolChinese();
        for (int i = 0; i < Punct.DIGITS.length; i++) {
            final String digit = Punct.DIGITS[i];
            String upZh = i < upsZh.length ? upsZh[i] : "";
            String upEn = i < upsEn.length ? upsEn[i] : "";
            String downZh = i < downsZh.length ? downsZh[i] : "";
            String downEn = i < downsEn.length ? downsEn[i] : "";
            KeyView k = new KeyView(digit, symZh ? upZh : upEn, false);
            k.subZh = upZh;
            k.subEn = upEn;
            k.subDownZh = downZh;
            k.subDownEn = downEn;
            k.subDown = symZh ? downZh : downEn;
            k.labelTextSize = 14f;
            k.labelShiftUpDp = 0f; // 三区布局:左上一符号、正中数字、右下一符号
            symbolKeys.add(k);
            k.setOnKey((id, gesture) -> onDigit(digit, k, gesture));
            row.addView(k, keyParams(1f));
        }
        return row;
    }

    private LinearLayout letterRow(String letters, String[] upsZh,
                                   String[] upsEn, float sidePadWeight) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (sidePadWeight > 0) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, sidePadWeight));
        }
        boolean symZh = symbolChinese();
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            String upZh = i < upsZh.length ? upsZh[i] : "";
            String upEn = i < upsEn.length ? upsEn[i] : "";
            KeyView k = new KeyView(String.valueOf(capsLock ? Character.toUpperCase(c) : c),
                    symZh ? upZh : upEn, false);
            k.subZh = upZh;
            k.subEn = upEn;
            symbolKeys.add(k);
            k.setOnKey((id, gesture) -> onLetter(c, k.sub, gesture));
            row.addView(k, keyParams(1f));
        }
        if (sidePadWeight > 0) {
            if (shuangpinScheme == Shuangpin.Scheme.MICROSOFT
                    && "asdfghjkl".equals(letters)) {
                KeyView semi = new KeyView(";", "", false);
                semi.setOnKey((id, gesture) -> onLetter(';', "", gesture));
                row.addView(semi, keyParams(sidePadWeight));
            } else {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, sidePadWeight));
            }
        }
        return row;
    }

    private LinearLayout thirdRow(String[] upsZh, String[] upsEn) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // Shift 1.5 键宽: Z 起始在 A(0.5 缩进)右下方, 标准 QWERTY 错位
        KeyView shift = new KeyView("⇧", "", true);
        shift.icon = KeyView.ICON_SHIFT;
        shift.active = capsLock;
        shift.setOnKey((id, gesture) -> {
            vibrate();
            capsLock = !capsLock;
            buildKeys();
            // 0.0.74 有组词时大写锁定/取消都刷新拼音条,不被状态文字覆盖
            if (composition.length() > 0) refreshCompositionStatus();
            else setStatus(capsLock ? "大写锁定" : "");
        });
        row.addView(shift, keyParams(1.5f));
        String letters = ROWS[2];
        boolean symZh = symbolChinese();
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            String upZh = i < upsZh.length ? upsZh[i] : "";
            String upEn = i < upsEn.length ? upsEn[i] : "";
            KeyView k = new KeyView(String.valueOf(capsLock ? Character.toUpperCase(c) : c),
                    symZh ? upZh : upEn, false);
            k.subZh = upZh;
            k.subEn = upEn;
            symbolKeys.add(k);
            k.setOnKey((id, gesture) -> onLetter(c, k.sub, gesture));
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
        // 底行顺序:中英 / 表情 / , / 空格 / . / 符号 / 换行。
        // 中英键按下即原地切中英并同步符号,轻点保持,长按临时、松手/取消回退。
        langKey = new KeyView("中", "英", true);
        langKey.langChinese = chinese;
        langKey.longPressLang = true;
        langKey.setOnKey((id, gesture) -> onLangKey(gesture));
        row.addView(langKey, keyParams(1.22f));

        KeyView emojiBtn = new KeyView("表情", "", true);
        emojiKey = emojiBtn;
        emojiKey.labelTextSize = 15f;
        emojiKey.icon = KeyView.ICON_EMOJI; // Doro 提供的蓝白表情图标,不自绘
        emojiKey.active = emojiPanel != null
                && emojiPanel.getVisibility() == View.VISIBLE;
        emojiKey.setOnKey((id, gesture) -> {
            vibrate();
            togglePanel(emojiPanel);
        });
        emojiKey.setContentDescription("表情");
        row.addView(emojiKey, keyParams(1.22f));

        // 空格左右两键:点按逗号/句号,上滑书名号《》(中文)
        // 或尖括号 <>(英文),键面小字露出来,不依赖符号翻页层;
        // 长按中英键临时翻转时跟随符号语言。
        boolean symZh = symbolChinese();
        KeyView comma = new KeyView(symZh ? "，" : ",", symZh ? "《" : "<", true);
        comma.labelZh = "，";
        comma.labelEn = ",";
        comma.subZh = "《";
        comma.subEn = "<";
        symbolKeys.add(comma);
        comma.setOnKey((id, gesture) -> {
            boolean sz = symbolChinese();
            commitSymbol(gesture == 1 ? (sz ? "《" : "<")
                    : (sz ? "，" : ","));
        });
        row.addView(comma, keyParams(0.98f));

        spaceKey = new KeyView("", "", false); // 豆包截图空格中央波形,长按说话不变
        spaceKey.space = true;
        spaceKey.longPressVoice = true;
        spaceKey.warmAlert = VoiceWarmPolicy.waveformRed(recording,
                voice != null && voice.modelReady(), voiceWarmedReady,
                false);
        spaceKey.setOnKey((id, gesture) -> onSpaceKey(gesture));
        row.addView(spaceKey, keyParams(2.82f));

        KeyView period = new KeyView(symZh ? "。" : ".", symZh ? "》" : ">", true);
        period.labelZh = "。";
        period.labelEn = ".";
        period.subZh = "》";
        period.subEn = ">";
        symbolKeys.add(period);
        period.setOnKey((id, gesture) -> {
            boolean sz = symbolChinese();
            commitSymbol(gesture == 1 ? (sz ? "》" : ">")
                    : (sz ? "。" : "."));
        });
        row.addView(period, keyParams(0.98f));

        KeyView symbolBtn = new KeyView("符号", "", true);
        symbolKey = symbolBtn;
        symbolKey.labelTextSize = 15f;
        symbolKey.active = symbolPanel != null
                && symbolPanel.getVisibility() == View.VISIBLE;
        symbolKey.setOnKey((id, gesture) -> {
            vibrate();
            togglePanel(symbolPanel);
        });
        symbolKey.setContentDescription("符号");
        row.addView(symbolKey, keyParams(1.22f));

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
        clipScroll = new ScrollView(this);
        ScrollView scroll = clipScroll;
        clipboardList = new LinearLayout(this);
        clipboardList.setOrientation(LinearLayout.VERTICAL);
        clipboardList.setPadding(dp(8), dp(2), dp(8), dp(12));
        scroll.addView(clipboardList);
        panel.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        clipActionOverlay = new FrameLayout(this);
        clipActionOverlay.setBackgroundColor(OVERLAY_SOFT);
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

    /** 表情第一行:搜索框(同剪贴板)+ 滑动排序(常用/时间/自定义/默认)。 */
    private LinearLayout buildEmojiTopTabs() {
        LinearLayout row = topOverlayRow();
        LinearLayout field = new LinearLayout(this);
        field.setOrientation(LinearLayout.HORIZONTAL);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(roundedBg(KEY_FACE, LINE, 999));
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
                dp(80), dp(Theme.MIN_TOUCH_DP));
        fp.setMargins(0, 0, dp(6), 0);
        row.addView(field, fp);
        emojiSortPicker = new SwipePickView(this, SortOrder.LABELS,
                sortDescriptions(), 58, 62, SwipePickView.MODE_SETTLE);
        emojiSortPicker.setSelected(emojiSort);
        emojiSortPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 滑动中只预览选中样式,不重排表情
            }

            @Override
            public void onCommit(int index) {
                emojiSort = Math.max(0,
                        Math.min(SortOrder.LABELS.length - 1, index));
                Prefs.setEmojiSortMode(ImeService.this, emojiSort);
                refreshEmojiGrid(); // 段内排序,段高不变,滚动位置不跳
            }
        });
        row.addView(emojiSortPicker, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    private static String[] sortDescriptions() {
        String[] out = new String[SortOrder.LABELS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = "排序 " + SortOrder.LABELS[i];
        }
        return out;
    }

    /** 表情第二行:分类选择框(横滑进框选中定位,下滑内容自动进框)。 */
    private LinearLayout buildEmojiTopActions() {
        LinearLayout row = topOverlayRow();
        // 描述与面板分类同表同长,禁止再拿旧 CATEGORIES 偏移一位取
        // (面板10类/旧表10项,旧写法末项 index=10 越界,键盘建不出来)
        String[] desc = EmojiData.PANEL_DESCRIPTIONS;
        emojiCatPicker = new SwipePickView(this,
                EmojiData.PANEL_CATEGORIES, desc,
                CategoryPicker.ITEM_W_DP, CategoryPicker.BOX_W_DP,
                SwipePickView.MODE_IMMEDIATE);
        emojiCatPicker.setSelected(emojiCat);
        emojiCatPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 分类模式进框即提交,这里不做事
            }

            @Override
            public void onCommit(int index) {
                // 分类不硬拆:连续滚动全量,进框即下滑定位到该段
                emojiCat = index;
                refreshEmojiBar();
                if (emojiGridView != null) {
                    emojiGridView.smoothToCat(index);
                }
            }
        });
        row.addView(emojiCatPicker, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }


    /** 符号第一行:无搜索不放搜索框,只放滑动排序。 */
    private LinearLayout buildSymbolTopTabs() {
        LinearLayout row = topOverlayRow();
        symbolSortPicker = new SwipePickView(this, SortOrder.LABELS,
                sortDescriptions(), 58, 62, SwipePickView.MODE_SETTLE);
        symbolSortPicker.setSelected(symbolSort);
        symbolSortPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 滑动中只预览选中样式,不重排符号
            }

            @Override
            public void onCommit(int index) {
                symbolSort = Math.max(0,
                        Math.min(SortOrder.LABELS.length - 1, index));
                Prefs.setSymbolSortMode(ImeService.this, symbolSort);
                refreshSymbolPanel(true);
            }
        });
        row.addView(symbolSortPicker, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    /** 符号第二行:分类选择框(同表情,常用是排序不在这里)。 */
    private LinearLayout buildSymbolTopActions() {
        LinearLayout row = topOverlayRow();
        symbolCatPicker = new SwipePickView(this,
                Punct.PANEL_CATEGORY_NAMES, null,
                CategoryPicker.ITEM_W_DP, CategoryPicker.BOX_W_DP,
                SwipePickView.MODE_IMMEDIATE);
        symbolCatPicker.setSelected(symbolCat);
        symbolCatPicker.setListener(new SwipePickView.Listener() {
            @Override
            public void onPreview(int index) {
                // 分类模式进框即提交,这里不做事
            }

            @Override
            public void onCommit(int index) {
                // 分类不硬拆:连续滚动全量,进框即下滑定位到该段
                symbolCat = index;
                refreshSymbolTabs();
                scrollSymbolToCat(index);
            }
        });
        row.addView(symbolCatPicker, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    private void refreshClipTabs(int localCount, int cloudCount) {
        if (clipTabPicker == null) return;
        clipTabPicker.setLabel(0, "本地 " + localCount);
        clipTabPicker.setLabel(1, "云端 " + cloudCount);
        clipTabPicker.setSelected(clipCloudTab ? 1 : 0);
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
        boolean local() { return text != null ? text.local : image.local; }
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

    private boolean isClipPanelOpen() {
        return clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE;
    }

    private TextView clipSelectTextButton(String label, int color,
                                          View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(color);
        t.setTextSize(13f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(36));
        t.setPadding(dp(10), 0, dp(10), 0);
        t.setBackground(pressBg(0x00000000, TINT, 999));
        t.setOnClickListener(v -> {
            vibrate();
            click.onClick(v);
        });
        return t;
    }

    private void clearClipSelectState() {
        clipSelectMode = false;
        clipSelected.clear();
        clipVisible.clear();
        if (clipActionOverlay != null) {
            clipActionOverlay.setVisibility(View.GONE);
        }
    }

    private void exitClipSelect() {
        exitClipSelect(true);
    }

    private void exitClipSelect(boolean refresh) {
        boolean was = clipSelectMode || !clipSelected.isEmpty();
        clearClipSelectState();
        if (!refresh) return;
        if (was && isClipPanelOpen()) refreshClipboardChrome(true);
        refreshClipboardList();
    }

    private void refreshClipboardList() {
        if (clipboardList == null) return;
        int keepScroll = clipPendingScrollY;
        clipPendingScrollY = -1;
        clipboardList.removeAllViews();
        if (!ClipPrivacy.showHistory(isPasswordField())) {
            clipVisible.clear();
            clearClipSelectState();
            TextView notice = new TextView(this);
            notice.setText(ClipPrivacy.panelNotice(true));
            notice.setTextColor(INK);
            notice.setTextSize(13);
            notice.setLineSpacing(dp(3), 1f);
            notice.setPadding(dp(14), dp(14), dp(14), dp(8));
            notice.setContentDescription(ClipPrivacy.PASSWORD_NOTICE);
            clipboardList.addView(notice, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            String systemClip = clipboardText();
            if (ClipPrivacy.systemPasteAllowed(systemClip != null
                    && !systemClip.isEmpty())) {
                TextView paste = clipSelectTextButton(ClipPrivacy.PASTE_LABEL,
                        BLUE_DEEP, v -> {
                            String t = clipboardText();
                            if (t == null || t.isEmpty()) {
                                Toast.makeText(this,
                                        "系统剪贴板没有可粘贴的文字",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            commitText(t);
                            closePanels();
                            updateCandidates();
                        });
                paste.setSingleLine(false);
                paste.setPadding(dp(14), dp(10), dp(14), dp(10));
                paste.setBackground(pressBg(KEY_FACE, KEY_PRESSED, 12));
                paste.setContentDescription(ClipPrivacy.PASTE_LABEL);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.setMargins(dp(8), dp(4), dp(8), dp(8));
                clipboardList.addView(paste, plp);
            }
            refreshClipSelectChrome();
            return;
        }
        List<ClipItem> local = new ArrayList<>();
        List<ClipItem> cloud = new ArrayList<>();
        // local 与 cloud 独立:本机上传的条目两边都显示,不是搬走
        for (ClipboardData.Entry e : Prefs.clipboard(this)) {
            ClipItem item = new ClipItem(e);
            if (e.local) local.add(item);
            if (e.cloud) cloud.add(item);
        }
        for (ClipboardData.ImageEntry e : Prefs.clipImages(this)) {
            ClipItem item = new ClipItem(e);
            if (e.local) local.add(item);
            if (e.cloud) cloud.add(item);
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
        clipVisible.clear();
        clipVisible.addAll(entries);
        if (clipSelectMode) {
            java.util.Map<String, ClipItem> latest =
                    new java.util.HashMap<>();
            for (ClipItem e : clipVisible) latest.put(e.key(), e);
            clipSelected.keySet().removeIf(k -> !latest.containsKey(k));
            for (String k : new ArrayList<>(clipSelected.keySet())) {
                clipSelected.put(k, latest.get(k));
            }
        }
        if (entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(!q.isEmpty() ? "没找到含「" + clipQuery + "」的条目。"
                    : clipSortMode == 3 ? "还没有固定的条目。长按卡片可以固定。"
                    : clipCloudTab
                    ? (Prefs.webdavConfigured(this)
                            ? "云端还没有条目。本地长按卡片进入多选,只选 1 条点「单条操作」上传。"
                            : "还没填坚果云账号。本地长按卡片进入多选,只选 1 条点「单条操作」上传,填账号后同步。")
                    : "本机还没有复制记录。复制文字或图片,这里会出现。");
            empty.setTextColor(MUTED);
            empty.setTextSize(13);
            empty.setPadding(dp(12), dp(14), dp(12), dp(14));
            clipboardList.addView(empty);
            refreshClipSelectChrome();
            if (keepScroll >= 0 && clipScroll != null) {
                clipScroll.post(() -> clipScroll.scrollTo(0, keepScroll));
            }
            return;
        }
        java.text.SimpleDateFormat fmt = clipTimeFmt;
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
        refreshClipSelectChrome();
        if (keepScroll >= 0 && clipScroll != null) {
            clipScroll.post(() -> clipScroll.scrollTo(0, keepScroll));
        }
    }

    /** 多选顶栏文案与禁用态:已选数量、全选/取消全选、空选禁删。 */
    private void refreshClipSelectChrome() {
        if (clipSelectCount == null) return;
        int n = clipSelected.size();
        clipSelectCount.setText("已选 " + n + " 条");
        boolean all = !clipVisible.isEmpty()
                && clipSelected.size() >= clipVisible.size();
        clipSelectAllBtn.setText(all ? "取消全选" : "全选");
        clipSelectAllBtn.setEnabled(!clipVisible.isEmpty());
        clipSelectAllBtn.setAlpha(clipVisible.isEmpty() ? 0.35f : 1f);
        boolean canDelete = ClipSelection.canDelete(n);
        clipSelectDeleteBtn.setText(canDelete ? "删除 (" + n + ")" : "删除");
        clipSelectDeleteBtn.setEnabled(canDelete);
        clipSelectDeleteBtn.setAlpha(canDelete ? 1f : 0.35f);
        boolean one = n == 1;
        clipSelectOperateBtn.setText(one ? "单条操作(上传/固定…)" : "单条操作");
        clipSelectOperateBtn.setEnabled(one);
        clipSelectOperateBtn.setAlpha(one ? 1f : 0.35f);
        if (clipSelectSyncBtn != null) {
            ClipSyncSelection.Plan plan = selectedSyncPlan();
            boolean canSync = ClipSyncSelection.canUpload(plan)
                    || ClipSyncSelection.canRemove(plan);
            clipSelectSyncBtn.setEnabled(canSync);
            clipSelectSyncBtn.setAlpha(canSync ? 1f : 0.35f);
        }
    }

    private void enterClipSelect(ClipItem item) {
        clipSelectMode = true;
        clipSelected.clear();
        if (item != null) clipSelected.put(item.key(), item);
        if (clipScroll != null) clipPendingScrollY = clipScroll.getScrollY();
        Toast.makeText(this, "已进入多选:点卡片勾选;只选 1 条可点「单条操作」上传/固定/移出",
                Toast.LENGTH_SHORT).show();
        refreshClipboardChrome(true);
        refreshClipboardList();
    }

    private void toggleClipSelected(ClipItem item) {
        if (item == null) return;
        if (clipSelected.containsKey(item.key())) {
            clipSelected.remove(item.key());
        } else {
            clipSelected.put(item.key(), item);
        }
        if (clipScroll != null) clipPendingScrollY = clipScroll.getScrollY();
        refreshClipboardList();
    }

    private void toggleSelectAllClips() {
        if (clipVisible.isEmpty()) return;
        if (clipSelected.size() >= clipVisible.size()) {
            clipSelected.clear();
        } else {
            clipSelected.clear();
            for (ClipItem e : clipVisible) clipSelected.put(e.key(), e);
        }
        if (clipScroll != null) clipPendingScrollY = clipScroll.getScrollY();
        refreshClipboardList();
    }

    private void openSelectedActions() {
        if (clipSelected.size() != 1) return;
        ClipItem item = clipSelected.values().iterator().next();
        boolean pinned = Prefs.pinnedClips(this).contains(item.key());
        showClipActions(item, pinned);
    }

    /** 多选条目转同步计划目标:文字 key=原文,图片 key=img:<id>。 */
    private ClipSyncSelection.Target syncTarget(ClipItem it) {
        return new ClipSyncSelection.Target(it.key(), it.text != null,
                it.local(), it.cloud(), it.image != null,
                it.image != null ? it.image.bytes : 0L);
    }

    private ClipSyncSelection.Plan selectedSyncPlan() {
        List<ClipSyncSelection.Target> targets = new ArrayList<>();
        for (ClipItem it : clipSelected.values()) {
            targets.add(syncTarget(it));
        }
        return ClipSyncSelection.plan(targets);
    }

    /** 多选「同步所选」确认浮层:写清可上传/可移出与跳过原因,只处理勾选条目。 */
    private void openSelectedSyncActions() {
        if (clipSelected.isEmpty() || isPasswordField()) return;
        if (clipActionOverlay == null) return;
        vibrate();
        ClipSyncSelection.Plan plan = selectedSyncPlan();
        clipActionOverlay.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedBg(KEY_FACE, 0, 16));
        box.setElevation(dp(6));
        box.setPadding(dp(16), dp(12), dp(16), dp(8));
        TextView title = new TextView(this);
        title.setText(ClipSyncSelection.title(plan));
        title.setTextColor(INK);
        title.setTextSize(15);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setIncludeFontPadding(false);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);
        TextView msg = new TextView(this);
        msg.setText(ClipSyncSelection.summaryMessage(plan));
        msg.setTextColor(SUB);
        msg.setTextSize(12.5f);
        msg.setLineSpacing(dp(2), 1f);
        msg.setIncludeFontPadding(false);
        msg.setPadding(0, 0, 0, dp(10));
        box.addView(msg);
        boolean canUpload = ClipSyncSelection.canUpload(plan);
        TextView upload = clipActionRow(ClipSyncSelection.uploadActionLabel(plan),
                canUpload ? BLUE_DEEP : MUTED, v -> {
                    if (!ClipSyncSelection.canUpload(plan)) return;
                    clipActionOverlay.setVisibility(View.GONE);
                    uploadSelectedToCloud(plan);
                });
        upload.setEnabled(canUpload);
        upload.setAlpha(canUpload ? 1f : 0.35f);
        box.addView(upload);
        boolean canRemove = ClipSyncSelection.canRemove(plan);
        TextView remove = clipActionRow(ClipSyncSelection.removeActionLabel(plan),
                canRemove ? INK : MUTED, v -> {
                    if (!ClipSyncSelection.canRemove(plan)) return;
                    clipActionOverlay.setVisibility(View.GONE);
                    removeSelectedFromCloud(plan);
                });
        remove.setEnabled(canRemove);
        remove.setAlpha(canRemove ? 1f : 0.35f);
        box.addView(remove);
        box.addView(clipActionRow("取消", MUTED,
                v -> clipActionOverlay.setVisibility(View.GONE)));
        box.setOnClickListener(v -> { });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(292), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        clipActionOverlay.addView(box, lp);
        clipActionOverlay.setVisibility(View.VISIBLE);
    }

    /** 上传所选到云端:只标记勾选的可上传条目,再走显式手动同步。 */
    private void uploadSelectedToCloud(ClipSyncSelection.Plan plan) {
        if (isPasswordField()) return;
        if (!ClipSyncSelection.canUpload(plan)) {
            notifyClipSync(ClipSyncSelection.uploadStartMessage(plan));
            return;
        }
        long now = System.currentTimeMillis();
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (ClipSyncSelection.Target t : plan.upload) keys.add(t.key);
        List<ClipboardData.Entry> allText = new ArrayList<>();
        for (ClipboardData.Entry x : Prefs.clipboard(this)) {
            allText.add(keys.contains(x.text) ? x.withCloud(true, now) : x);
        }
        List<ClipboardData.ImageEntry> allImg = new ArrayList<>();
        for (ClipboardData.ImageEntry x : Prefs.clipImages(this)) {
            allImg.add(keys.contains(x.pinKey()) ? x.withCloud(true, now) : x);
        }
        Prefs.saveClipAll(this, allText, allImg, Prefs.tombstones(this));
        exitClipSelect(true);
        if (Prefs.webdavConfigured(this)) {
            String start = ClipSyncSelection.uploadStartMessage(plan)
                    + ",正在手动同步";
            Toast.makeText(this, start, Toast.LENGTH_SHORT).show();
            setStatus(start);
            manualSyncAfterUpload(syncMsg ->
                    ClipSyncSelection.uploadResultMessage(plan, syncMsg));
        } else {
            notifyClipSync(ClipSyncSelection.uploadResultMessage(plan,
                    ClipSyncSelection.UNCONFIGURED_NOTE));
        }
    }

    /** 移出所选云端:只处理勾选的 cloud=true 条目,写墓碑后等手动同步推送。 */
    private void removeSelectedFromCloud(ClipSyncSelection.Plan plan) {
        if (isPasswordField()) return;
        boolean configured = Prefs.webdavConfigured(this);
        if (!ClipSyncSelection.canRemove(plan)) {
            notifyClipSync(ClipSyncSelection.removeResultMessage(plan, configured));
            return;
        }
        long now = System.currentTimeMillis();
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (ClipSyncSelection.Target t : plan.removeCloud) keys.add(t.key);
        List<ClipboardData.Tombstone> tombs =
                new ArrayList<>(Prefs.tombstones(this));
        List<ClipboardData.Entry> allText = new ArrayList<>();
        for (ClipboardData.Entry x : Prefs.clipboard(this)) {
            if (keys.contains(x.text) && x.cloud) {
                tombs.add(new ClipboardData.Tombstone(x.text, now, false));
                allText.add(x.withCloud(false, now));
            } else {
                allText.add(x);
            }
        }
        List<ClipboardData.ImageEntry> allImg = new ArrayList<>();
        for (ClipboardData.ImageEntry x : Prefs.clipImages(this)) {
            if (keys.contains(x.pinKey()) && x.cloud) {
                tombs.add(new ClipboardData.Tombstone(
                        "img:" + x.fileName(), now, false));
                allImg.add(x.withCloud(false, now));
            } else {
                allImg.add(x);
            }
        }
        Prefs.saveClipAll(this, allText, allImg, tombs);
        clipCloudTab = false;
        exitClipSelect(true);
        notifyClipSync(ClipSyncSelection.removeResultMessage(plan, configured));
    }

    /** 显式手动上传后的同步:结果(成功/失败/跳过原因)明确反馈,不静默。 */
    private void manualSyncAfterUpload(
            java.util.function.Function<String, String> format) {
        refreshFuncSync();
        sync.pull(syncMsg -> {
            String msg = format == null ? syncMsg : format.apply(syncMsg);
            if (syncMsg != null && syncMsg.startsWith("同步失败")) {
                String note = Prefs.clipSyncNote(this);
                if (!note.isEmpty() && !msg.contains(note)) {
                    msg = msg + ";" + note;
                }
            }
            notifyClipSync(msg);
        });
    }

    private void notifyClipSync(String msg) {
        Prefs.setClipSyncNote(this, msg);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        setStatus(msg);
        refreshFuncSync();
        if (clipboardPanel != null
                && clipboardPanel.getVisibility() == View.VISIBLE) {
            refreshClipboardList();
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
        if (clipSelectMode) exitClipSelect(false);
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

    /** 剪贴板卡片底:选中态与全局选择框一致(浅蓝底+蓝色圆角描边)。 */
    private StateListDrawable clipCardBg(boolean selected) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed},
                roundedBg(KEY_PRESSED, selected ? BLUE
                        : (THEME_OUTLINE ? LINE : 0), 12));
        sd.addState(new int[]{}, selected
                ? roundedBg(TINT, BLUE, 12)
                : roundedBg(KEY_FACE, THEME_OUTLINE ? LINE : 0, 12));
        return sd;
    }

    private View clipCard(ClipItem item, boolean pinned,
                          java.text.SimpleDateFormat fmt) {
        boolean selected = clipSelectMode && clipSelected.containsKey(item.key());
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(clipCardBg(selected));
        card.setSelected(selected);
        card.setElevation(dp(selected ? 2 : 1));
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
        if (selected) {
            TextView sel = new TextView(this);
            sel.setText("已选");
            sel.setTextColor(BLUE_DEEP);
            sel.setTextSize(10);
            sel.setIncludeFontPadding(false);
            metaRow.addView(sel);
        }
        if (pinned) {
            TextView pin = new TextView(this);
            pin.setText(selected ? " · 已固定" : "已固定");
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
            if (clipSelectMode) {
                toggleClipSelected(item);
                return;
            }
            if (item.image != null) {
                commitClipImage(item);
            } else {
                Prefs.bumpClipUse(this, item.key());
                if (clipSearchMode) exitClipSearch();
                commitText(item.text.text);
                closePanels();
                updateCandidates();
            }
        });
        card.setOnLongClickListener(v -> {
            vibrate();
            if (clipSelectMode) {
                toggleClipSelected(item);
            } else {
                enterClipSelect(item);
            }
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
        closePanels();
        updateCandidates();
    }

    /** 单条动作浮层(多选只选 1 条时「单条操作」进入):固定/上传或移出云端/删除/取消。 */
    private void showClipActions(ClipItem item, boolean pinned) {
        if (clipActionOverlay == null) return;
        clipActionOverlay.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedBg(KEY_FACE, 0, 16));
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
            exitClipSelect(true);
            setStatus(pinned ? "已取消固定" : "已固定");
        }));
        if (!item.cloud()) {
            box.addView(clipActionRow("上传到坚果云(仅此条)", BLUE_DEEP, v -> {
                clipActionOverlay.setVisibility(View.GONE);
                uploadClipToCloud(item);
            }));
        } else {
            box.addView(clipActionRow("移出云端(只删云端)", INK, v -> {
                clipActionOverlay.setVisibility(View.GONE);
                moveClipOutOfCloud(item);
            }));
        }
        // 同时有本地+云端副本时,「删除」只删本地这份,云端不动
        boolean both = item.local() && item.cloud();
        String delLabel = both ? "删除本地副本(云端保留)"
                : item.cloud() ? "删除云端副本(写墓碑)"
                : "删除本地条目(不写墓碑)";
        box.addView(clipActionRow(delLabel, DANGER, v -> {
            deleteClip(item);
            clipActionOverlay.setVisibility(View.GONE);
            String msg = both ? "已删除本地副本 1 条,云端保留"
                    : item.cloud() ? "已删除云端副本 1 条,已写墓碑"
                    : "已删除本地条目 1 条";
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            setStatus(msg);
            exitClipSelect(true);
        }));
        box.addView(clipActionRow("取消", MUTED,
                v -> clipActionOverlay.setVisibility(View.GONE)));
        box.setOnClickListener(v -> { });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                clipOverlayBoxWidth(248), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        clipActionOverlay.addView(box, lp);
        clipActionOverlay.setVisibility(View.VISIBLE);
    }

    /** 剪贴板浮层宽:按键盘实际宽度钳制,窄悬浮键盘不裁切。 */
    private int clipOverlayBoxWidth(int wantDp) {
        int avail = stackView != null && stackView.getWidth() > 0
                ? stackView.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        return Math.min(dp(wantDp), Math.max(dp(180), avail - dp(16)));
    }

    private void uploadClipToCloud(ClipItem item) {
        long now = System.currentTimeMillis();
        if (item.image != null
                && item.image.bytes > ClipboardData.IMAGE_CLOUD_MAX_BYTES) {
            notifyClipSync("未上传任何条目:图片超过 5MB,不能上传云端");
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
        // 留在当前页签:本地这条还在,云端也多一份,不是搬走
        // 单条动作完成即退出多选,回正常页签/操作栏
        exitClipSelect(true);
        ClipSyncSelection.Plan plan = ClipSyncSelection.plan(
                java.util.Collections.singletonList(syncTarget(item)));
        if (Prefs.webdavConfigured(this)) {
            String start = ClipSyncSelection.uploadStartMessage(plan)
                    + ",正在手动同步";
            Toast.makeText(this, start, Toast.LENGTH_SHORT).show();
            setStatus(start);
            manualSyncAfterUpload(syncMsg ->
                    ClipSyncSelection.uploadResultMessage(plan, syncMsg));
        } else {
            notifyClipSync(ClipSyncSelection.uploadResultMessage(plan,
                    ClipSyncSelection.UNCONFIGURED_NOTE));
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
        exitClipSelect(true);
        ClipSyncSelection.Plan plan = ClipSyncSelection.plan(
                java.util.Collections.singletonList(syncTarget(item)));
        // 移出云端只记待同步墓碑;0.0.77 全部手动,不在后台自动上传
        notifyClipSync(ClipSyncSelection.removeResultMessage(plan,
                Prefs.webdavConfigured(this)));
    }

    private void deleteClip(ClipItem item) {
        if (item.local() && item.cloud()) {
            // 只删本地这份:云端副本不动,不写墓碑、不推同步,
            // 图片文件也不能删(云端副本还要显示/上传)
            if (item.text != null) {
                List<ClipboardData.Entry> all = new ArrayList<>();
                for (ClipboardData.Entry x : Prefs.clipboard(this)) {
                    all.add(x.text.equals(item.text.text)
                            ? x.removeLocal() : x);
                }
                Prefs.saveClipboard(this, all);
            } else {
                List<ClipboardData.ImageEntry> all = new ArrayList<>();
                for (ClipboardData.ImageEntry x : Prefs.clipImages(this)) {
                    all.add(x.id.equals(item.image.id)
                            ? x.removeLocal() : x);
                }
                Prefs.saveClipImages(this, all);
            }
            Prefs.setClipPinned(this, item.key(), false);
            return;
        }
        // 纯本地直接删;纯云端写墓碑并删云端副本,其他设备本地副本仍保留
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
        // 纯云端删除只写墓碑;0.0.77 全部手动,等主人点同步才推送
    }

    /** 多选批量删除:只确认一次,写清总数与含云端数,逐条套同一规则。 */
    private void confirmDeleteSelectedClips() {
        if (!ClipSelection.canDelete(clipSelected.size())) return;
        List<ClipSelection.Target> targets = new ArrayList<>();
        for (ClipItem it : clipSelected.values()) {
            targets.add(new ClipSelection.Target(it.key(), it.text != null,
                    it.local(), it.cloud()));
        }
        ClipSelection.Plan plan = ClipSelection.plan(targets);
        if (clipActionOverlay == null) return;
        clipActionOverlay.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedBg(KEY_FACE, 0, 16));
        box.setElevation(dp(6));
        box.setPadding(dp(16), dp(12), dp(16), dp(8));
        TextView title = new TextView(this);
        title.setText(ClipSelection.confirmTitle(plan));
        title.setTextColor(INK);
        title.setTextSize(15);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setIncludeFontPadding(false);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);
        TextView msg = new TextView(this);
        msg.setText(ClipSelection.confirmMessage(plan));
        msg.setTextColor(SUB);
        msg.setTextSize(12.5f);
        msg.setLineSpacing(dp(2), 1f);
        msg.setIncludeFontPadding(false);
        msg.setPadding(0, 0, 0, dp(10));
        box.addView(msg);
        box.addView(clipActionRow("确认删除 " + plan.total() + " 条(含云端 "
                + plan.cloudCount() + " 条)", DANGER, v -> {
            clipActionOverlay.setVisibility(View.GONE);
            applyBatchDelete(plan);
        }));
        box.addView(clipActionRow("取消", MUTED,
                v -> clipActionOverlay.setVisibility(View.GONE)));
        box.setOnClickListener(v -> { });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                clipOverlayBoxWidth(292), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        clipActionOverlay.addView(box, lp);
        clipActionOverlay.setVisibility(View.VISIBLE);
    }

    /** 执行批量删除:逐条按 local/cloud 标记走与单条相同的删除语义。 */
    private void applyBatchDelete(ClipSelection.Plan plan) {
        java.util.Map<String, ClipItem> byKey = new java.util.HashMap<>();
        for (ClipItem it : clipSelected.values()) byKey.put(it.key(), it);
        long now = System.currentTimeMillis();
        List<ClipboardData.Entry> allText =
                new ArrayList<>(Prefs.clipboard(this));
        List<ClipboardData.ImageEntry> allImg =
                new ArrayList<>(Prefs.clipImages(this));
        List<ClipboardData.Tombstone> tombs =
                new ArrayList<>(Prefs.tombstones(this));

        // 1) 本地+云端:只删本地副本,云端保留、不写墓碑、不推同步
        for (ClipSelection.Target t : plan.removeLocalOnly) {
            ClipItem it = byKey.get(t.key);
            if (it == null) continue;
            if (it.text != null) {
                for (int i = 0; i < allText.size(); i++) {
                    ClipboardData.Entry x = allText.get(i);
                    if (x.text.equals(it.text.text)) {
                        allText.set(i, x.removeLocal());
                        break;
                    }
                }
            } else {
                for (int i = 0; i < allImg.size(); i++) {
                    ClipboardData.ImageEntry x = allImg.get(i);
                    if (x.id.equals(it.image.id)) {
                        allImg.set(i, x.removeLocal());
                        break;
                    }
                }
            }
            Prefs.setClipPinned(this, it.key(), false);
        }
        // 2) 纯云端:写墓碑并删云端副本(图片同时删本机文件)
        for (ClipSelection.Target t : plan.deleteCloud) {
            ClipItem it = byKey.get(t.key);
            if (it == null) continue;
            String tombKey = it.text != null ? it.text.text
                    : "img:" + it.image.fileName();
            tombs.add(new ClipboardData.Tombstone(tombKey, now, false));
            if (it.text != null) {
                for (int i = allText.size() - 1; i >= 0; i--) {
                    if (allText.get(i).text.equals(it.text.text)) {
                        allText.remove(i);
                    }
                }
            } else {
                for (int i = allImg.size() - 1; i >= 0; i--) {
                    if (allImg.get(i).id.equals(it.image.id)) {
                        allImg.remove(i);
                    }
                }
                ClipImages.deleteFile(this, it.image);
                clipThumbCache.remove(it.image.id);
            }
            Prefs.setClipPinned(this, it.key(), false);
        }
        // 3) 纯本地:直接删,不写墓碑
        for (ClipSelection.Target t : plan.deleteLocal) {
            ClipItem it = byKey.get(t.key);
            if (it == null) continue;
            if (it.text != null) {
                for (int i = allText.size() - 1; i >= 0; i--) {
                    if (allText.get(i).text.equals(it.text.text)) {
                        allText.remove(i);
                    }
                }
            } else {
                for (int i = allImg.size() - 1; i >= 0; i--) {
                    if (allImg.get(i).id.equals(it.image.id)) {
                        allImg.remove(i);
                    }
                }
                ClipImages.deleteFile(this, it.image);
                clipThumbCache.remove(it.image.id);
            }
            Prefs.setClipPinned(this, it.key(), false);
        }
        Prefs.saveClipAll(this, allText, allImg, tombs);
        ClipImages.cleanup(this, allImg);
        // 批量删除云端只写墓碑;0.0.77 全部手动,等主人点同步才推送
        String msg = ClipSelection.resultMessage(plan);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        setStatus(msg);
        exitClipSelect(false);
        refreshClipboardChrome(true);
        refreshClipboardList();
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
        t.setOnClickListener(v -> {
            vibrate();
            click.onClick(v);
        });
        return t;
    }

    private void toggleClipboardPanel() {
        if (clipboardPanel.getVisibility() == View.VISIBLE) {
            closePanels();
        } else {
            if (!isPasswordField()) sync.captureCurrent();
            // 每次打开默认落本地页签+最新排序(时间降序),
            // 不记上次页签/排序
            clearClipSelectState();
            clipCloudTab = false;
            clipSortMode = 1;
            if (clipSortPicker != null) clipSortPicker.setSelected(1, true);
            if (clipTabPicker != null) clipTabPicker.setSelected(0, true);
            refreshClipboardList();
            showPanel(clipboardPanel);
            // 0.0.77 剪贴板同步全部手动:打开面板不自动拉取/上传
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
        if (!clipOpen && (clipSelectMode || !clipSelected.isEmpty())) {
            clearClipSelectState();
        }
        boolean emojiOpen = emojiPanel != null
                && emojiPanel.getVisibility() == View.VISIBLE;
        boolean symbolOpen = symbolPanel != null
                && symbolPanel.getVisibility() == View.VISIBLE;
        boolean composing = ((clipOpen && clipSearchMode) || emojiSearchMode)
                && composition.length() > 0;
        boolean clipSelectChrome = clipOpen && !composing && clipSelectMode;
        boolean clipBlocked = clipOpen && isPasswordField();
        clipTopTabs.setVisibility(clipOpen && !composing && !clipSelectMode
                && !clipBlocked ? View.VISIBLE : View.GONE);
        clipTopActions.setVisibility(clipOpen && !composing && !clipSelectMode
                && !clipBlocked ? View.VISIBLE : View.GONE);
        if (clipSelectTop != null) {
            clipSelectTop.setVisibility(clipSelectChrome
                    ? View.VISIBLE : View.GONE);
        }
        if (clipSelectActions != null) {
            clipSelectActions.setVisibility(clipSelectChrome
                    ? View.VISIBLE : View.GONE);
        }
        if (clipSelectChrome) refreshClipSelectChrome();
        // 逐个判空:建界面中途失败时上行已赋值、下行仍 null,
        // 不能只判上行就碰下行(refreshPanelChrome NPE 连环)
        if (emojiTopTabs != null) {
            emojiTopTabs.setVisibility(emojiOpen && !emojiSearchMode
                    ? View.VISIBLE : View.GONE);
        }
        if (emojiTopActions != null) {
            emojiTopActions.setVisibility(emojiOpen && !emojiSearchMode
                    ? View.VISIBLE : View.GONE);
        }
        if (symbolTopTabs != null) {
            symbolTopTabs.setVisibility(symbolOpen
                    ? View.VISIBLE : View.GONE);
        }
        if (symbolTopActions != null) {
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
        // 中英键按住期间(含长按临时)不能重建键盘,否则会销毁按住的键、
        // 松手收不到回退;只原地刷底行激活态,等松手再恢复
        if (keysBox != null) {
            if (!langLogic.isPressed()) buildKeys();
            else syncBottomKeyActive();
        }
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
        if (keyCode == KeyEvent.KEYCODE_BACK && nonDefaultState()) {
            // 返回直接回默认键盘,不逐层返回;已在默认键盘
            // 才交给系统收起键盘
            returnToDefaultKeyboard();
            return true;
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
        t.setTextColor(primary ? ON_PRIMARY : INK);
        t.setTextSize(14f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setBackground(primary ? pressBg(BLUE, BLUE_DEEP, 8)
                : pressBg(KEY_FACE, KEY_PRESSED, 8));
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
        // 中列两格是开关:应用内容(自动/抬高/遮盖)与悬浮键盘
        // (开/关),替掉表情/符号瓷砖——符号、表情都在底行左下,
        // 不丢;设置保留。点开关不离面板,状态当场变(S2 蓝字下划线),
        // 状态字同时写清「存的档位 · 当前方向实际效果」。
        LinearLayout grow1 = funcGridRow();
        grow1.addView(funcTile(IconView.EDIT, "编辑", null,
                v -> { showPanel(editPanel); }));
        funcAppContentBtn = new TextView(this);
        funcAppContentTile = funcTile(IconView.APP_LIFT, "应用内容",
                funcAppContentBtn, v -> {
                    int next = (Prefs.appContentMode(this) + 1)
                            % TopBarLogic.APP_CONTENT_LABELS.length;
                    Prefs.setAppContentMode(this, next);
                    refreshFuncSwitches();
                    updateFullscreenMode();
                    // 全屏 extract 切换后窗口属性会重置,补一次
                    main.postDelayed(this::applyFloatingWindow, 60);
                });
        grow1.addView(funcAppContentTile);
        funcAppContentTile.setContentDescription(
                "应用内容,点按切换 自动/抬高/遮盖");
        grow1.addView(funcTile(IconView.TRANSLATE, "翻译模式", null,
                v -> { enterTranslateMode(); }));
        generalFuncGrid.addView(grow1);
        LinearLayout grow2 = funcGridRow();
        grow2.addView(funcTile(IconView.CLIPBOARD, "剪贴板", null,
                v -> { toggleClipboardPanel(); }));
        funcFloatingBtn = new TextView(this);
        funcFloatingTile = funcTile(IconView.FLOATING, "悬浮键盘",
                funcFloatingBtn, v -> {
                    Prefs.setFloatingKeyboard(this,
                            !Prefs.floatingKeyboard(this));
                    refreshFuncSwitches();
                    updateFullscreenMode();
                    applyFloatingWindow();
                    main.postDelayed(this::applyFloatingWindow, 60);
                });
        grow2.addView(funcFloatingTile);
        funcFloatingTile.setContentDescription("悬浮键盘,点按开关");
        grow2.addView(funcTile(IconView.SETTINGS, "设置", null,
                v -> openSettings(SettingsActivity.PAGE_ENABLE)));
        generalFuncGrid.addView(grow2);
        box.addView(generalFuncGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 同步只在剪贴板态四宫格:立即同步+状态,自动同步开关,
        // 账号设置入口;通用四宫格不混同步,剪贴板四宫格不混其他功能
        clipFuncGrid = new LinearLayout(this);
        clipFuncGrid.setOrientation(LinearLayout.VERTICAL);
        clipFuncGrid.setGravity(Gravity.CENTER);
        // 单排三块瓷砖定高居中,不再拉满整栏成三条高柱显空;
        // 上下留白与通用两排网格视觉分量一致。
        clipFuncGrid.setPadding(dp(0), dp(12), dp(0), dp(12));
        LinearLayout crow = funcGridRow();
        crow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(104)));
        funcSyncStatus = new TextView(this);
        funcSyncStatus.setTextSize(12f);
        crow.addView(funcTile(IconView.CLIPBOARD, "同步剪贴板",
                funcSyncStatus, v -> {
                    if (!Prefs.webdavConfigured(this)) {
                        openSettings(SettingsActivity.PAGE_SYNC);
                        return;
                    }
                    funcSyncStatus.setText("同步中…");
                    sync.pull(msg -> {
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        refreshFuncSync();
                        if (clipboardPanel != null
                                && clipboardPanel.getVisibility()
                                        == View.VISIBLE) {
                            refreshClipboardList();
                        }
                    });
                }));
        funcAutoSyncBtn = new TextView(this);
        funcAutoSyncBtn.setTextSize(12.5f);
        crow.addView(funcTile(IconView.SETTINGS, "同步方式",
                funcAutoSyncBtn, v -> {
                    vibrate();
                    Toast.makeText(this,
                            "自动同步已关闭，全部手动；长按剪贴板卡片进入多选，点「同步所选」只处理勾选条目",
                            Toast.LENGTH_SHORT).show();
                }));
        TextView syncSub = new TextView(this);
        syncSub.setText("坚果云账号");
        syncSub.setTextColor(MUTED);
        syncSub.setTextSize(11.5f);
        crow.addView(funcTile(IconView.SETTINGS, "同步设置", syncSub,
                v -> openSettings(SettingsActivity.PAGE_SYNC)));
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

    /**
     * 方块瓷砖按钮:图标/标题/状态三层完整显示,不裁切。
     * 三层总高约 61dp,横屏压缩后的瓷砖(约 65dp)也放得下;
     * 竖屏高一些时整体居中留白,不靠裁掉状态字硬塞。
     */
    private LinearLayout funcTile(int iconType, String title,
                                  TextView status,
                                  View.OnClickListener click) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(5), dp(3), dp(5), dp(4));
        tile.setBackground(pressBg(KEY_FACE, KEY_PRESSED, 16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        tile.setLayoutParams(p);
        tile.addView(new IconView(iconType, ICON),
                new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(INK);
        t.setTextSize(12.5f);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(1);
        tile.addView(t, tp);
        if (status != null) {
            status.setGravity(Gravity.CENTER);
            // 状态小字占内宽可折两行,不再用固定单行+maxWidth 裁字
            status.setSingleLine(false);
            status.setMaxLines(2);
            status.setEllipsize(null);
            status.setTextSize(10f);
            status.setIncludeFontPadding(false);
            status.setLineSpacing(0f, 0.95f);
            status.setPadding(dp(2), dp(1), dp(2), dp(1));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = dp(1);
            tile.addView(status, sp);
        }
        tile.setOnClickListener(v -> {
            vibrate();
            click.onClick(v);
        });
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

    /** 四宫格两开关状态:写清档位与实际效果,选中/关闭一眼可辨。 */
    private void refreshFuncSwitches() {
        boolean landscape = isLandscapeNow();
        boolean floating = Prefs.floatingKeyboard(this);
        if (funcAppContentBtn != null) {
            int mode = Prefs.appContentMode(this);
            boolean selected = TopBarLogic.appContentSelected(mode);
            funcAppContentBtn.setText(
                    (selected ? "● " : "○ ")
                            + TopBarLogic.appContentStatus(mode, floating,
                                    landscape));
            styleSelectedText(funcAppContentBtn, selected, BLUE_DEEP, MUTED);
            if (funcAppContentTile != null) {
                funcAppContentTile.setBackground(pressBg(
                        selected ? TINT : KEY_FACE, KEY_PRESSED, 16));
                funcAppContentTile.setSelected(selected);
            }
        }
        if (funcFloatingBtn != null) {
            funcFloatingBtn.setText(floating ? "● 开" : "○ 关");
            styleSelectedText(funcFloatingBtn, floating, BLUE_DEEP, MUTED);
            if (funcFloatingTile != null) {
                funcFloatingTile.setBackground(pressBg(
                        floating ? TINT : KEY_FACE, KEY_PRESSED, 16));
                funcFloatingTile.setSelected(floating);
            }
        }
    }

    private void refreshFuncSync() {
        boolean configured = Prefs.webdavConfigured(this);
        if (funcSyncStatus != null) {
            int pending = ClipboardData.pendingCount(Prefs.clipboard(this),
                    Prefs.clipImages(this), Prefs.tombstones(this));
            String summary = ClipSyncStatus.summary(configured,
                    Prefs.clipLastSync(this), pending,
                    Prefs.clipSyncNote(this));
            String account = Prefs.webdavAccountName(this);
            if (configured && !account.isEmpty()) {
                summary += "\n当前账号:" + account;
            }
            funcSyncStatus.setText(summary);
            styleSelectedText(funcSyncStatus, configured,
                    BLUE_DEEP, MUTED);
        }
        if (funcAutoSyncBtn != null) {
            funcAutoSyncBtn.setText("全部手动");
            styleSelectedText(funcAutoSyncBtn, false, BLUE_DEEP, MUTED);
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
            translateTopBtn.setSelected(on);
            if (translateTopIcon != null) {
                translateTopIcon.setColor(on ? BLUE_DEEP : ICON);
            }
        }
        if (tradTopBtn != null) {
            tradTopBtn.setBackground(
                    selLineBg(traditional, true, 16, 4, 0));
            tradTopBtn.setSelected(traditional);
            if (tradTopIcon != null) {
                tradTopIcon.setColor(traditional ? BLUE_DEEP : ICON);
            }
        }
    }

    private void toggleTraditional() {
        traditional = !traditional;
        if (traditional) ensureS2t();
        Prefs.setTraditional(this, traditional);
        refreshTradBtn();
        updateCandidates();
        // 组词时保留拼音条;空闲时才在状态条回显切换结果
        if (composition.length() == 0) {
            setStatus(traditional ? "繁體" : "简体");
        }
    }

    // ----- 编辑面板(0.0.61:预览高亮 + 分组动作条 + 底行发丝线) -----

    /**
     * 编辑面板重做视觉层次,功能不变:顶部预览条显示光标上下文
     * (选中部分圆角高亮),中间左十字方向键、右 2×2 动作组,
     * 底行六个功能键。分组内用发丝线分隔,不堆卡片框;总高与
     * 各页一致,窄悬浮/横屏靠权重和单行文字不裁切。
     */
    private LinearLayout buildEditPanel() {
        LinearLayout panel = panelBase();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(6), dp(6), dp(4)); // 同 keysBox 留白

        // 顶部选区预览条:白键面 + 细描边,选中内容圆角高亮
        editPreview = new TextView(this);
        editPreview.setTextColor(INK);
        editPreview.setTextSize(13);
        editPreview.setSingleLine(true);
        editPreview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        editPreview.setGravity(Gravity.CENTER_VERTICAL);
        editPreview.setBackground(roundedBg(KEY_FACE,
                THEME_OUTLINE ? LINE : 0, 10));
        editPreview.setPadding(dp(14), 0, dp(14), 0);
        editPreview.setContentDescription("光标上下文与选中内容");
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
        previewLp.setMargins(dp(2), dp(2), dp(2), dp(4));
        box.addView(editPreview, previewLp);

        // 中间:左边十字键(一组),右边常用动作 2×2(一组)
        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.HORIZONTAL);
        middle.setGravity(Gravity.CENTER_VERTICAL);
        middle.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 2.4f));

        LinearLayout cross = new LinearLayout(this);
        cross.setOrientation(LinearLayout.VERTICAL);
        TextView up = dirButton("↑", KeyEvent.KEYCODE_DPAD_UP, "上移光标");
        TextView left = dirButton("←", KeyEvent.KEYCODE_DPAD_LEFT, "左移光标");
        TextView right = dirButton("→", KeyEvent.KEYCODE_DPAD_RIGHT, "右移光标");
        TextView down = dirButton("↓", KeyEvent.KEYCODE_DPAD_DOWN, "下移光标");
        cross.addView(crossRow(null, up, null));
        selectBtn = new TextView(this);
        selectBtn.setGravity(Gravity.CENTER);
        selectBtn.setTextSize(12.5f);
        selectBtn.setIncludeFontPadding(false);
        selectBtn.setSingleLine(true);
        selectBtn.setContentDescription("选择模式开关");
        selectBtn.setOnClickListener(v -> {
            vibrate();
            selectMode = !selectMode;
            refreshSelectBtn();
            refreshEdit();
        });
        cross.addView(crossRow(left, selectBtn, right));
        cross.addView(crossRow(null, down, null));
        middle.addView(cross, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 3f));

        // 动作组:一个圆角容器 + 发丝线,不四张卡片拼块
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setPadding(dp(2), dp(2), dp(2), dp(2));
        actions.setBackground(roundedBg(CARD,
                THEME_OUTLINE ? LINE : 0, 12));
        editCopyBtn = flatAction("复制", v -> editCopyCut(false));
        editCutBtn = flatAction("剪切", v -> editCopyCut(true));
        editPasteBtn = flatAction("粘贴", v -> {
            editAction(android.R.id.paste);
            refreshEditDelayed();
        });
        TextView selectAll = flatAction("全选", v -> {
            editAction(android.R.id.selectAll);
            refreshEditDelayed();
        });
        actions.addView(actionPair(selectAll, editCopyBtn));
        actions.addView(hairLine(dp(8)));
        actions.addView(actionPair(editCutBtn, editPasteBtn));
        middle.addView(actions, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 4f));
        box.addView(middle);

        // 底行六个功能键:一组容器,发丝线分隔;移动/编辑用墨色,
        // 转换用主色,和动作区形成两级层次
        LinearLayout secondary = new LinearLayout(this);
        secondary.setOrientation(LinearLayout.HORIZONTAL);
        secondary.setGravity(Gravity.CENTER_VERTICAL);
        secondary.setPadding(dp(2), dp(2), dp(2), dp(2));
        secondary.setBackground(roundedBg(Theme.mix(FUNC, CARD, 0.3),
                THEME_OUTLINE ? LINE : 0, 12));
        secondary.addView(flatSmall("行首", INK, v -> {
            vibrate();
            editKey(KeyEvent.KEYCODE_MOVE_HOME);
            refreshEditDelayed();
        }));
        secondary.addView(vertLine());
        secondary.addView(flatSmall("行尾", INK, v -> {
            vibrate();
            editKey(KeyEvent.KEYCODE_MOVE_END);
            refreshEditDelayed();
        }));
        secondary.addView(vertLine());
        secondary.addView(flatSmall("删除", INK, v -> {
            onBackspace();
            refreshEditDelayed();
        }));
        secondary.addView(vertLine());
        secondary.addView(flatSmall("清空", INK, v -> editClear()));
        secondary.addView(groupGap());
        editTradBtn = flatSmall("转繁", BLUE_DEEP, v -> editConvert(true));
        editSimpBtn = flatSmall("转简", BLUE_DEEP, v -> editConvert(false));
        secondary.addView(editTradBtn);
        secondary.addView(vertLine());
        secondary.addView(editSimpBtn);
        box.addView(secondary, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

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
            p.setMargins(dp(2), dp(2), dp(2), dp(2));
            row.addView(cell, p);
        }
        return row;
    }

    private LinearLayout actionPair(TextView a, TextView b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        row.addView(a, p);
        row.addView(vertLine());
        row.addView(b, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    /** 分组内发丝线:1dp,两端内缩,不抢视线。 */
    private View hairLine(int inset) {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(0.6f)));
        lp.setMargins(inset, 0, inset, 0);
        v.setLayoutParams(lp);
        return v;
    }

    private View vertLine() {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Math.max(1, dp(0.6f)),
                ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(0, dp(7), 0, dp(7));
        v.setLayoutParams(lp);
        return v;
    }

    private View groupGap() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(5), 1));
        return v;
    }

    /** 动作格:容器内透明底,按下浅蓝;不使用独立卡片/阴影。 */
    private TextView flatAction(String label, View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(INK);
        t.setTextSize(14f);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setBackground(pressBg(0x00000000, TINT, 10));
        t.setTag(INK);
        t.setOnClickListener(click);
        return t;
    }

    /** 底行功能格:一组内平分,透明底 + 细线分隔。 */
    private TextView flatSmall(String label, int color,
                               View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(color);
        t.setTextSize(12.5f);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setBackground(pressBg(0x00000000, TINT, 8));
        t.setTag(color);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        t.setOnClickListener(click);
        return t;
    }

    /** 选择开关:开=蓝底白字(模式态),关=浅蓝底深蓝字。 */
    private void refreshSelectBtn() {
        if (selectBtn == null) return;
        selectBtn.setText("选择");
        selectBtn.setTextColor(selectMode ? ON_PRIMARY : BLUE_DEEP);
        selectBtn.setBackground(selectMode
                ? pressBg(BLUE, BLUE_DEEP, 10)
                : pressBg(TINT, FUNC_PRESSED, 10));
        selectBtn.setSelected(selectMode);
    }

    /** 禁用态:字色降到第三级,不整块发灰;保留可读但不抢眼。 */
    private void setBtnEnabled(TextView t, boolean enabled) {
        if (t == null) return;
        t.setEnabled(enabled);
        Object tag = t.getTag();
        int base = tag instanceof Integer ? (Integer) tag : INK;
        t.setTextColor(enabled ? base : SUB);
        t.setAlpha(enabled ? 1f : 0.9f);
        t.setClickable(enabled);
    }

    /** 方向键:点按移一格,长按连续移动(400ms 后每 70ms 一格)。 */
    private TextView dirButton(String label, int keyCode, String desc) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(INK);
        t.setTextSize(15.5f);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setContentDescription(desc);
        t.setBackground(pressBg(KEY_FACE, KEY_PRESSED, 10));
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
        int mode = PanelLogic.previewMode(sel, before, after, password);
        if (mode == PanelLogic.PREVIEW_PASSWORD) {
            editPreview.setText("密码框 · 内容不显示");
            editPreview.setTextColor(MUTED);
        } else if (mode == PanelLogic.PREVIEW_SELECTION) {
            String label = "已选中 " + PanelLogic.selectionChars(sel) + " 字  ";
            String shown = PanelLogic.previewSelected(sel);
            SpannableString ss = new SpannableString(label + shown);
            ss.setSpan(new ForegroundColorSpan(MUTED), 0, label.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss.setSpan(new RoundHighlightSpan(TINT, BLUE_DEEP),
                    label.length(), label.length() + shown.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            editPreview.setText(ss);
            editPreview.setTextColor(INK);
        } else if (mode == PanelLogic.PREVIEW_CONTEXT) {
            String b = PanelLogic.previewBefore(before);
            String a = PanelLogic.previewAfter(after);
            String label = "光标  ";
            int caret = label.length() + b.length();
            SpannableString ss = new SpannableString(label + b + "｜" + a);
            ss.setSpan(new ForegroundColorSpan(SUB), 0, label.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss.setSpan(new ForegroundColorSpan(MUTED), label.length(), caret,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss.setSpan(new ForegroundColorSpan(BLUE), caret, caret + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ss.setSpan(new StyleSpan(Typeface.BOLD), caret, caret + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (a.length() > 0) {
                ss.setSpan(new ForegroundColorSpan(INK), caret + 1,
                        ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            editPreview.setText(ss);
            editPreview.setTextColor(INK);
        } else {
            editPreview.setText("未选中 · 光标在空处");
            editPreview.setTextColor(SUB);
        }
        boolean hasSel = sel != null && !sel.isEmpty();
        setBtnEnabled(editCopyBtn, PanelLogic.copyCutEnabled(hasSel, password));
        setBtnEnabled(editCutBtn, PanelLogic.copyCutEnabled(hasSel, password));
        setBtnEnabled(editTradBtn, PanelLogic.convertEnabled(hasSel, password));
        setBtnEnabled(editSimpBtn, PanelLogic.convertEnabled(hasSel, password));
        String clip = clipboardText();
        setBtnEnabled(editPasteBtn,
                PanelLogic.pasteEnabled(clip != null && !clip.isEmpty()));
    }

    /** 选中内容圆角高亮:底色 TINT + 主色字,不撑高整行。 */
    private final class RoundHighlightSpan extends ReplacementSpan {
        private final int bg;
        private final int fg;

        RoundHighlightSpan(int bg, int fg) {
            this.bg = bg;
            this.fg = fg;
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end,
                           Paint.FontMetricsInt fm) {
            if (fm != null) {
                Paint.FontMetricsInt m = paint.getFontMetricsInt();
                fm.ascent = m.ascent;
                fm.descent = m.descent;
                fm.top = m.top;
                fm.bottom = m.bottom;
                fm.leading = m.leading;
            }
            return (int) (paint.measureText(text, start, end) + dp(8));
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end,
                         float x, int top, int y, int bottom, Paint paint) {
            float w = paint.measureText(text, start, end) + dp(8);
            int old = paint.getColor();
            Paint.Style oldStyle = paint.getStyle();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(bg);
            canvas.drawRoundRect(x, top + dp(1), x + w, bottom - dp(1),
                    dp(5), dp(5), paint);
            paint.setColor(fg);
            canvas.drawText(text, start, end, x + dp(4), y, paint);
            paint.setColor(old);
            paint.setStyle(oldStyle);
        }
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
        try { checkVoiceEditWatch(); } catch (Throwable ignored) {}
        if (editPanel != null && editPanel.getVisibility() == View.VISIBLE) {
            refreshEdit();
        }
        // 光标移动到哪,联想就跟到哪(大厂式上下文联想);
        // 组词中不打扰,候选排序已吃 engine context
        if (composition.length() == 0 && refreshContextFromCursor()) {
            updateCandidates();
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
        vibrate();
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
        vibrate();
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
        String converted = s2t.convert(sel.toString(), toTraditional);
        ic.commitText(converted, 1);
        if (!isPasswordField()) voiceContextCache.append(converted);
        setStatus(toTraditional ? "已转繁體" : "已转简体");
        refreshEditDelayed();
    }


    // ----- 符号页(独立面板,像表情一样分类网格滚动找) -----

    /**
     * 独立符号页:下滑滚动,只分标点/数学/货币单位/箭头特殊/
     * 希腊/其他文字六大段,不照分页硬拆小类,同一符号全页只
     * 出现一次不重复凑数;六段连续网格(8 列)滚动,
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
        // 0.0.59 自绘符号网格:沿用表情网格路子,只画可见行+触摸命中,
        // 打开/切排序只换数据列表,不再逐符号建 TextView/FrameLayout。
        symbolGridView = new SymbolGridView();
        symbolGridView.setOnPick(this::commitSymbol);
        symbolGridView.setOnLongPick(sym -> {
            vibrate();
            boolean pinned = Prefs.toggleSymbolPin(this, sym);
            Toast.makeText(this, pinned ? "已固定到前面" : "已取消固定",
                    Toast.LENGTH_SHORT).show();
            refreshSymbolPanel(true);
        });
        symbolGridView.setOnCatChanged(cat -> {
            // 用户正滑分类选择框定位内容时,不反过来挪框打架
            if (symbolCatPicker != null
                    && symbolCatPicker.isUserDriving()) return;
            if (cat != symbolCat) {
                symbolCat = cat;
                refreshSymbolTabs();
                // 正常下滑到哪段,哪个分类自动滑入选择框
                if (symbolCatPicker != null) {
                    symbolCatPicker.syncFromContent(cat, true);
                }
            }
        });
        content.addView(symbolGridView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        panel.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        TextView back = new TextView(this);
        back.setText("\u232B");
        back.setTextColor(INK);
        back.setTextSize(19);
        back.setGravity(Gravity.CENTER);
        back.setBackground(pressBg(KEY_FACE, KEY_PRESSED, 999));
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

    /** 点分类下滑定位到该段(自绘网格平滑滚动,不重建不硬拆)。 */
    private void scrollSymbolToCat(int idx) {
        if (symbolGridView != null) symbolGridView.smoothToCat(idx);
    }

    /** 六段基础符号按中/英各算一次(全局去重已由 Punct 做),打开只排序。 */
    private String[][] symbolBase(boolean cn) {
        int slot = cn ? 1 : 0;
        String[][] cache = symbolBaseCache[slot];
        if (cache == null) {
            cache = new String[Punct.PANEL_CATEGORY_NAMES.length][];
            for (int cat = 0; cat < cache.length; cat++) {
                cache[cat] = Punct.panelCategorySymbols(cat, cn);
            }
            symbolBaseCache[slot] = cache;
        }
        return cache;
    }

    /**
     * 刷新符号数据(中英跟随+段内排序:排序只在各分类段内排,段顺序
     * 和定位不动)。只换数据列表,不建 View。keepScroll 时保持当前
     * 滚动位置(切排序/长按固定不跳),否则回顶部。
     */
    private void refreshSymbolPanel(boolean keepScroll) {
        if (symbolGridView == null) return;
        symbolCat = Math.floorMod(symbolCat,
                Punct.PANEL_CATEGORY_NAMES.length);
        java.util.Map<String, SortOrder.Stat> stats =
                Prefs.symbolStats(this);
        String[][] base = symbolBase(symbolChinese());
        List<String> titles = new ArrayList<>();
        List<List<String>> sections = new ArrayList<>();
        for (int cat = 0; cat < Punct.PANEL_CATEGORY_NAMES.length; cat++) {
            titles.add(Punct.PANEL_CATEGORY_NAMES[cat]);
            sections.add(SortOrder.sort(
                    java.util.Arrays.asList(base[cat]), symbolSort, stats));
        }
        symbolGridView.setPinned(pinnedSet(stats));
        symbolGridView.setSections(titles, sections);
        if (!keepScroll) symbolGridView.scrollToTop();
        refreshSymbolTabs();
    }

    private void refreshSymbolTabs() {
        if (symbolSortPicker != null) symbolSortPicker.setSelected(symbolSort);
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
        back.setBackground(pressBg(KEY_FACE, KEY_PRESSED, 999));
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
        if (emojiSortPicker != null) emojiSortPicker.setSelected(emojiSort);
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
        field.setBackground(roundedBg(KEY_FACE, LINE, 999));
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
        emojiSearchClear = clear;
        clear.setText("×");
        clear.setTextColor(MUTED);
        clear.setTextSize(17);
        clear.setGravity(Gravity.CENTER);
        clear.setBackground(pressBg(0x00000000, TINT, 999));
        clear.setContentDescription("清空搜索");
        clear.setOnClickListener(v -> {
            vibrate();
            emojiQuery.setLength(0);
            composition.setLength(0);
            updateCandidates();
            refreshEmojiSearch();
        });
        field.addView(clear, new LinearLayout.LayoutParams(dp(Theme.MIN_TOUCH_DP), dp(Theme.MIN_TOUCH_DP)));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                0, dp(Theme.MIN_TOUCH_DP), 1f);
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
        if (emojiSearchClear != null) {
            emojiSearchClear.setVisibility(
                    emojiQuery.length() > 0 ? View.VISIBLE : View.INVISIBLE);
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
            for (String e : EmojiData.COMMON_LIST) {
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
        if (ic != null) {
            ic.commitText(e, 1);
            if (!isPasswordField()) voiceContextCache.append(e);
        }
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
        overlay.setBackgroundColor(OVERLAY);
        overlay.setOnClickListener(v -> hideLangPopup()); // 点外关闭
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBg(CARD, THEME_OUTLINE ? LINE : 0, 16));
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

    private void doTranslateNow() {
        if (!translateMode.isActive() || !translateMode.hasSource()) return;
        String q = translateMode.source().trim();
        String from = translateMode.fromCode();
        String to = translateMode.toCode();
        String key = TranslateCache.key(from, to, q);
        int reqVersion = translateMode.beginRequest();
        String cached = translateCache.get(key);
        if (cached != null && !cached.isEmpty()) {
            // 同一句重复译直接秒出,不联网也不打日志
            translateMode.acceptResult(reqVersion, cached);
            refreshTranslateUi();
            return;
        }
        final java.util.List<VoicePolish.Provider> allProviders =
                Prefs.polishProviders(this);
        final java.util.List<VoicePolish.Provider> providers =
                VoicePolish.activeProviders(allProviders,
                        Prefs.polishCurrent(this));
        boolean hasProvider = VoicePolish.hasUsableTranslateProvider(providers);
        boolean freeOn = Prefs.translateFreeOn(this);
        boolean acked = Prefs.translateFreeAck(this);
        if (!hasProvider && !TranslateFreeGate.canTranslate(
                false, freeOn, acked)) {
            translateMode.acceptError(reqVersion,
                    TranslateFreeGate.needsConfirm(freeOn, acked)
                            ? TranslateFreeGate.NOTICE
                            : TranslateFreeGate.blockedMessage(freeOn));
            refreshTranslateUi();
            return;
        }
        final boolean allowFree = TranslateFreeGate.allowFree(freeOn, acked);
        refreshTranslateUi();
        new Thread(() -> {
            try {
                String r = Translate.translateWithFailover(providers, q,
                        from, to, (name, status, ms) -> CrashLog.event(
                                this, "translate",
                                name + " " + status + " ms=" + ms),
                        allowFree);
                translateCache.put(key, r);
                main.post(() -> {
                    // 原文已变/已退出:旧译文丢弃,不覆盖新输入
                    translateMode.acceptResult(reqVersion, r);
                    refreshTranslateUi();
                });
            } catch (Exception e) {
                main.post(() -> {
                    translateMode.acceptError(reqVersion,
                            LogSanitizer.shortMessage(e.getMessage(), 160));
                    refreshTranslateUi();
                });
            }
        }, "translate").start();
    }

    /** 点按译文行错误:免费兜底首次确认即在此明确同意后重试。 */
    private void onTranslateErrorTap() {
        vibrate();
        String err = translateMode.error();
        if (!Prefs.translateFreeAck(this) && Prefs.translateFreeOn(this)
                && err != null && err.contains("免费兜底")) {
            Prefs.setTranslateFreeAck(this, true);
        }
        doTranslateNow();
    }

    /** 点译文预览/回车:译文上屏,清空原文,留在模式里继续下一句。 */
    private void commitTranslation() {
        String out = translateMode.commitResult();
        if (out.isEmpty()) return;
        vibrate();
        main.removeCallbacks(translateDebounce);
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.commitText(out, 1);
            if (!isPasswordField()) voiceContextCache.append(out);
        }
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
        box.setSelected(input);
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
            String err = translateMode.error();
            t.setText(err.contains("点按本行") ? err : err + " · 点按重试");
            t.setTextColor(DANGER);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setOnClickListener(v -> onTranslateErrorTap());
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
                    dp(36), dp(36)));
        } else if (!input && translateMode.hasResult()) {
            TextView commit = new TextView(this);
            commit.setText("上屏");
            commit.setTextColor(ON_PRIMARY);
            commit.setTextSize(12.5f);
            commit.setGravity(Gravity.CENTER);
            commit.setIncludeFontPadding(false);
            commit.setContentDescription("译文上屏");
            // 触控高 36dp,视觉胶囊仍 26dp(上下各内缩 5dp 绘制)
            commit.setBackground(new android.graphics.drawable.InsetDrawable(
                    pressBg(BLUE, BLUE_DEEP, 999), 0, dp(5), 0, dp(5)));
            commit.setOnClickListener(v -> commitTranslation());
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    dp(52), dp(36));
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
    private Vibrator vibrator;
    private AudioManager audioManager;

    private void vibrate() {
        try {
            if (setVibrateOn) {
                if (vibrator == null) {
                    vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                }
                if (vibrator != null) vibrator.vibrate(setVibrateMs);
            }
            if (setKeySound) {
                if (audioManager == null) {
                    audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
                }
                if (audioManager != null) {
                    audioManager.playSoundEffect(
                            AudioManager.FX_KEYPRESS_STANDARD, 0.4f);
                }
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * 按光标前文本刷新上下文:engine context(组词排序用)+
     * 空闲联想词。密码框/特殊模式不读。尾巴没变返回 false 防抖。
     */
    private boolean refreshContextFromCursor() {
        if (engine == null || isPasswordField() || emojiSearchMode
                || clipSearchMode || translateMode.isActive()
                || recording || voiceText != null) {
            feedback.clearShown();
            feedback.clearPick();
            if (!contextPredictions.isEmpty()) {
                contextPredictions = new ArrayList<>();
                contextTailCache = null;
                return true;
            }
            return false;
        }
        String before = textBeforeCursor(30);
        String tail = PinyinEngine.tailContext(before);
        if (tail.equals(contextTailCache)) return false;
        contextTailCache = tail;
        engine.setContext(tail);
        if (!tail.isEmpty()) lastCommitted = tail;
        contextPredictions = chinese
                ? engine.predictNext(before, 10) : new ArrayList<>();
        feedback.noteShownPredictions(tail, contextPredictions);
        return true;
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

    // 标点/换行断句判定:原来每次上屏都 text.matches(...) 现编一次正则
    private static final java.util.regex.Pattern PUNCT_BREAK =
            java.util.regex.Pattern.compile("[，。！？；：、,.!?;:\\n]");

    // 剪贴板卡片时间:原来每刷一次列表 new 一个 SimpleDateFormat
    private final java.text.SimpleDateFormat clipTimeFmt =
            new java.text.SimpleDateFormat("MM-dd HH:mm",
                    java.util.Locale.CHINA);

    private Shuangpin.Converted convertedComposition() {
        return Shuangpin.convert(composition.toString(), shuangpinScheme);
    }

    private String enginePy() {
        if (composition.length() == 0) return "";
        return shuangpinScheme == Shuangpin.Scheme.NONE
                ? composition.toString()
                : Shuangpin.toPinyin(composition.toString(), shuangpinScheme);
    }

    private int rawConsumedFor(Shuangpin.Converted conv, int pinyinConsumed) {
        int c = conv.rawConsumed(pinyinConsumed);
        if (c > 0) return Math.min(c, composition.length());
        return Math.min(pinyinConsumed, composition.length());
    }

    private boolean feedbackAllowed() {
        return !emojiSearchMode && !clipSearchMode
                && !translateMode.isActive() && !isPasswordField()
                && !recording && voiceText == null;
    }

    private void flushUnadoptedPredictions(String adopted) {
        if (!feedbackAllowed() || engine == null || !setLearnOn) {
            feedback.clearShown();
            return;
        }
        PinyinFeedback.Unadopted u = feedback.takeUnadopted(adopted);
        if (u == null) return;
        for (String w : u.items) engine.learnNegativeCtx(u.tail, w);
        Prefs.saveUserWords(this, engine.learned());
    }

    private void learnBackspaceFeedback(String before) {
        if (!feedbackAllowed() || engine == null || !setLearnOn) return;
        PinyinFeedback.Pick p = feedback.onBackspace(before,
                System.currentTimeMillis());
        if (p == null) return;
        if (p.assoc) {
            engine.learnNegativeCtx(p.prev, p.text);
        } else if (!p.py.isEmpty()) {
            engine.learnBackspace(p.py, p.text);
        }
        Prefs.saveUserWords(this, engine.learned());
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
        if (feedbackAllowed()) {
            flushUnadoptedPredictions(text);
        } else {
            feedback.clearShown();
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.commitText(text, 1);
            // 热词上下文缓存:打字/选词/表情/标点上屏都记最近约 100 字;
            // 密码框不记,只在本机内存里用(重启清空),不写日志内容。
            if (!isPasswordField()) voiceContextCache.append(text);
        }
        if (voiceEditOriginal != null) {
            try { checkVoiceEditWatch(); } catch (Throwable ignored) {}
        }
        // 标点/换行断句,上下文搭配清掉;普通文字不更新(选词路径单独记)
        if (PUNCT_BREAK.matcher(text).find()) {
            lastCommitted = "";
            if (engine != null) engine.setContext("");
        }
    }

    /** 选候选: 上屏 + 学习计数 + 只吃掉 consumed 段拼音, 剩余继续组词。 */
    private void pickCandidate(PinyinEngine.Cand cand) {
        invalidatePolish();
        Shuangpin.Converted conv = convertedComposition();
        int pinyinConsumed = Math.min(cand.consumed, conv.pinyin.length());
        String pyPart = conv.pinyin.substring(0, pinyinConsumed);
        String prev = lastCommitted;
        String committed = maybeTraditional(cand.text);
        commitText(committed);
        if (engine != null && !emojiSearchMode && !translateMode.isActive()
                && !isPasswordField()) {
            if (setLearnOn && !pyPart.isEmpty()) {
                // 改选负反馈:在第一排选了后面的,首选轻压一次
                int pickedIdx = candidates.indexOf(cand);
                if (pickedIdx > 0) {
                    PinyinEngine.Cand first = candidates.get(0);
                    if (first.consumed == cand.consumed) {
                        int fc = Math.min(first.consumed, conv.pinyin.length());
                        engine.learnNegative(
                                conv.pinyin.substring(0, fc),
                                first.text);
                    }
                }
                engine.learn(pyPart, cand.text);
                if (!prev.isEmpty()) engine.learnContext(prev, cand.text);
                Prefs.saveUserWords(this, engine.learned());
            }
            if (setLearnOn && feedbackAllowed()) {
                feedback.notePick(pyPart, cand.text, committed,
                        System.currentTimeMillis());
            }
            lastCommitted = cand.text;
            engine.setContext(cand.text);
        }
        int consumed = rawConsumedFor(conv, pinyinConsumed);
        composition.delete(0, consumed);
        compCursor = CompositionEdit.afterPick(compCursor, consumed,
                composition.length());
        updateCandidates();
    }

    private void flushComposition(boolean pickFirst) {
        if (composition.length() == 0) return;
        if (pickFirst && !candidates.isEmpty()) {
            PinyinEngine.Cand first = candidates.get(0);
            Shuangpin.Converted conv = convertedComposition();
            int pinyinConsumed = Math.min(first.consumed, conv.pinyin.length());
            int rawConsumed = rawConsumedFor(conv, pinyinConsumed);
            // 首选只吃一部分时, 先上屏它再把剩余拼音原文上屏, 不丢字
            String restRaw = composition.substring(rawConsumed);
            String rest = restRaw.isEmpty() ? ""
                    : Shuangpin.toPinyin(restRaw, shuangpinScheme);
            pickCandidate(first);
            if (!rest.isEmpty()) {
                commitText(rest);
                composition.setLength(0);
                updateCandidates();
            }
        } else {
            commitText(enginePy());
            composition.setLength(0);
            updateCandidates();
        }
    }

    /** 数字键:点按数字,上滑/下滑各出当前符号语言的一排符号。 */
    private void onDigit(String digit, KeyView k, int gesture) {
        vibrate();
        invalidatePolish();
        if (gesture == 1) {
            String up = k.sub;
            if (!up.isEmpty()) {
                flushComposition(true);
                commitText(up);
            }
            return;
        }
        if (gesture == 2) {
            String down = k.subDown;
            if (!down.isEmpty()) {
                flushComposition(true);
                commitText(down);
            }
            return;
        }
        flushComposition(true);
        commitText(digit);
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
            if (composition.length() == 0) {
                feedback.clearPick();
                if (feedbackAllowed()) flushUnadoptedPredictions(null);
                else feedback.clearShown();
            }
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
                if (!isPasswordField()) voiceContextCache.replaceTail(" ", repl);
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
        if (feedbackAllowed()) learnBackspaceFeedback(textBeforeCursor(64));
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
        if (before && feedbackAllowed() && around != null) {
            String beforeText = around.toString();
            if (beforeText.length() > 64) {
                beforeText = beforeText.substring(beforeText.length() - 64);
            }
            learnBackspaceFeedback(beforeText);
        }
        int n = around != null ? around.length() : 100000;
        if (n > 0) {
            ic.deleteSurroundingText(before ? n : 0, before ? 0 : n);
        }
    }

    /**
     * 中英键手势(0.0.75 状态机 LangKeyLogic):
     * 8=按下即切语言并原地刷新符号,不重建按键;
     * 3=长按到点标记临时,按住期间保持切后语言、键面高亮;
     * 0=轻点松手保持切后语言;
     * 4=长按松手、5=取消/横滑接管/上下滑/窗口丢触摸都恢复按下前语言。
     */
    private void onLangKey(int gesture) {
        switch (gesture) {
            case 8:
                if (langLogic.isPressed()) return;
                vibrate();
                applyLanguageState(langLogic.onDown());
                break;
            case 3:
                if (langLogic.onLongPress()) {
                    if (langKey != null) {
                        langKey.langChinese = chinese;
                        langKey.active = true;
                        langKey.invalidate();
                    }
                }
                break;
            case 0:
            case 4:
                applyLanguageState(langLogic.onUp());
                break;
            case 5:
            case 1:
            case 2:
                applyLanguageState(langLogic.onCancel());
                break;
            default:
                break;
        }
    }

    /** 应用中英键状态机结果:语言真变了才清组词/刷候选,键面始终原地同步不重建。 */
    private void applyLanguageState(boolean newChinese) {
        boolean changed = chinese != newChinese;
        if (changed) {
            invalidatePolish();
            flushComposition(false);
            chinese = newChinese;
            setStatus("");
        }
        applySymbolLanguage();
        if (changed) {
            refreshSymbolPanelIfOpen();
            updateCandidates();
        }
    }

    // 候选 TextView 复用池:候选行每次按键都重建,原来每键 new 二三十个
    // TextView(+LayoutParams);现在回收再用,只改文本/样式/监听。
    private final java.util.ArrayList<TextView> candViewPool = new ArrayList<>();
    private static final Object CAND_VIEW_TAG = new Object();

    /** 清空两排候选:本服务建的候选 TextView 收回池里,其它内容直接丢。 */
    private void clearCandidateRows() {
        recycleCandRow(candidateRow);
        recycleCandRow(candidateRow2);
    }

    private void recycleCandRow(LinearLayout row) {
        if (row == null) return;
        for (int i = row.getChildCount() - 1; i >= 0; i--) {
            View v = row.getChildAt(i);
            if (v instanceof TextView && v.getTag() == CAND_VIEW_TAG) {
                row.removeViewAt(i);
                if (candViewPool.size() < 64) {
                    ((TextView) v).setPressed(false);
                    candViewPool.add((TextView) v);
                }
            }
        }
        row.removeAllViews();
    }

    private void updateCandidates() {
        if (candidateRow == null) return;
        clearCandidateRows();
        if (voiceText == null) collapseVoiceBar();
        String py = composition.length() > 0 ? enginePy() : "";
        candidates = (chinese && engine != null && composition.length() > 0)
                ? engine.candidates(py, setCandCount)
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
            } else if (recording) {
                // 录音中:顶栏只显示预览(稳定前缀正常色/尾部浅色),
                // 只显示绝不上屏;短句未到 8 秒时保持空白
                addPreviewRow();
            } else if (TopBarLogic.translateShowsSource(
                    translateMode.isActive(), false)) {
                // 双行可输入:点哪行打哪行,另一行译文,不加高不加栏
                addTranslateRow(0, candidateRow);
                addTranslateRow(1, candidateRow2);
            } else {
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
                : engine.candidatesRow2(py, setCandCount + firstCount);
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
        // 复用池里的 TextView:下面每一项都会重设,不残留上一个候选的状态
        TextView t = candViewPool.isEmpty()
                ? new TextView(this)
                : candViewPool.remove(candViewPool.size() - 1);
        t.setTag(CAND_VIEW_TAG);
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
        t.setOnClickListener(v -> {
            vibrate();
            pickCandidate(cand);
        });
        return t;
    }

    /**
     * 空闲两行(0.0.34 后):默认不显示剪贴板胶囊;第一排全部
     * 常用短语横滑(默认 12 句,设置可改),第二排表情横滑
     * (最近优先+常用补齐共 20 个)。两排都是横滑容器,放不下
     * 的滑动看,不截断。密码框空闲同样不显示。组词时不走这里。
     */
    /** 录音中顶栏语音预览行:稳定前缀正常色,不稳定尾部浅色;只显示不响应点按。 */
    private void addPreviewRow() {
        if (candidateRow == null || voicePreviewText == null
                || voicePreviewText.isEmpty()) return;
        int screenDp = (int) (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        int avail = TopBarLogic.rowContentAvailDp(screenDp, 0);
        VoicePreviewText.Display shown = VoicePreviewText.display(
                voicePreviewText, voicePreviewStableLen, 72);
        SpannableString ss = new SpannableString(shown.text);
        int stable = shown.stableLen;
        if (stable > 0) {
            ss.setSpan(new ForegroundColorSpan(INK), 0, stable,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (stable < shown.text.length()) {
            ss.setSpan(new ForegroundColorSpan(MUTED), stable,
                    shown.text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView tv = new TextView(this);
        tv.setText(ss);
        tv.setTextSize(14.5f);
        tv.setMaxLines(2);
        tv.setLineSpacing(dp(1), 1f);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        tv.setPadding(dp(10), 0, dp(6), 0);
        tv.setContentDescription("语音预览,未上屏");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(Math.max(60, avail)), dp(42));
        lp.setMargins(dp(2), 0, dp(2), 0);
        candidateRow.addView(tv, lp);
    }

    private void addIdleRow() {
        if (candidateRow2 == null || isPasswordField()) return;
        // 光标处联想排最前(蓝字),后面接常用短语横滑
        for (String pred : contextPredictions) {
            TextView t = new TextView(this);
            t.setText(maybeTraditional(pred));
            t.setTextSize(15);
            t.setTextColor(BLUE_DEEP);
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
                String prev = lastCommitted;
                String committed = maybeTraditional(pred);
                feedback.clearShown();
                if (setLearnOn && feedbackAllowed()) {
                    feedback.noteAssocPick(prev, pred, committed,
                            System.currentTimeMillis());
                }
                commitText(committed);
                if (engine != null && setLearnOn && !prev.isEmpty()) {
                    engine.learnContext(prev, pred);
                    Prefs.saveUserWords(this, engine.learned());
                }
                lastCommitted = pred;
                if (engine != null) engine.setContext(pred);
                contextTailCache = null;
                refreshContextFromCursor();
                updateCandidates();
            });
            candidateRow.addView(t);
        }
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
        for (String e : EmojiData.COMMON_LIST) {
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
                ? engine.expandedCandidates(enginePy())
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
                ? (polishBusy ? MUTED : BLUE_DEEP) : ICON);
        candExpandBtn.setContentDescription(voice
                ? (voiceNoticeSettings && !polishBusy && polishPreview == null
                        ? "去设置" : "用云端 API 优化这段话")
                : back ? "返回"
                : expand ? "展开全部候选" : "更多");
    }

    /** 长语音才把顶栏两排打通成约五排滚动块;短文本/打字恢复两排原高。 */
    private void applyVoiceBarExpanded(boolean expanded) {
        int want = expanded ? TopBarLogic.voiceBlockHeightDp()
                : TopBarLogic.TOPBAR_DP;
        if (voiceTopBarH != want) {
            voiceTopBarH = want;
            if (topBarFrame != null) {
                ViewGroup.LayoutParams lp = topBarFrame.getLayoutParams();
                if (lp != null) {
                    lp.height = dp(want);
                    topBarFrame.setLayoutParams(lp);
                }
            }
        }
        if (topMiddleBox != null) {
            topMiddleBox.setVisibility(expanded ? View.GONE : View.VISIBLE);
        }
        if (voiceScroll != null) {
            voiceScroll.setVisibility(expanded ? View.VISIBLE : View.GONE);
        }
    }

    private void collapseVoiceBar() {
        boolean wasExpanded = voiceTopBarH != TopBarLogic.TOPBAR_DP
                || (voiceScroll != null
                && voiceScroll.getVisibility() == View.VISIBLE);
        if (!wasExpanded) return;
        applyVoiceBarExpanded(false);
        if (voiceScrollBox != null) voiceScrollBox.removeAllViews();
    }

    private void addVoiceRows() {
        int screenDp = (int) (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        int avail = TopBarLogic.rowContentAvailDp(screenDp, 0);
        // 长语音(原文或优化结果超过两排)才展开约五排上下滑看全文;
        // 优化中/提示/占位文案不算长文本,保持两排不跳。
        boolean expanded = TopBarLogic.voiceNeedsExpand(voiceText,
                polishPreview, Math.max(1, avail - 20));
        applyVoiceBarExpanded(expanded);
        if (expanded) {
            buildExpandedVoiceBlock();
            return;
        }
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
            result.setTextColor(voiceNoticeSettings ? DANGER : MUTED);
            result.setTextSize(13.5f);
        } else {
            result.setText("点右下图标优化,结果显示在这里");
            result.setTextColor(MUTED);
            result.setTextSize(13.5f);
        }
        bottom.addView(result, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                dp(Math.max(60, avail)), dp(38));
        bp.setMargins(dp(2), 0, dp(2), 0);
        candidateRow2.addView(bottom, bp);
    }

    /** 展开态内容:原文+优化结果整段不截断,块内上下滑动看全文。 */
    private void buildExpandedVoiceBlock() {
        if (voiceScrollBox == null) return;
        voiceScrollBox.removeAllViews();
        TextView orig = new TextView(this);
        orig.setText(voiceText);
        orig.setTextColor(INK);
        orig.setTextSize(TopBarLogic.VOICE_TEXT_SP);
        orig.setLineSpacing(dp(1), 1f);
        orig.setIncludeFontPadding(false);
        orig.setGravity(Gravity.CENTER_VERTICAL);
        orig.setPadding(dp(10), dp(2), dp(4), dp(2));
        orig.setContentDescription("语音识别原文,已上屏,上下滑动看全文");
        voiceScrollBox.addView(orig, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView result = new TextView(this);
        result.setLineSpacing(dp(1), 1f);
        result.setIncludeFontPadding(false);
        result.setGravity(Gravity.CENTER_VERTICAL);
        result.setPadding(dp(10), dp(2), dp(6), dp(2));
        if (polishBusy) {
            result.setText("优化中…");
            result.setTextColor(MUTED);
            result.setTextSize(14);
        } else if (polishPreview != null) {
            result.setText(polishPreview);
            result.setTextColor(BLUE_DEEP);
            result.setTextSize(TopBarLogic.VOICE_TEXT_SP);
            result.setTypeface(TF_MEDIUM);
            result.setBackground(pressBg(0x00000000, TINT, 10));
            result.setContentDescription("优化结果,点按替换上屏");
            result.setOnClickListener(v -> applyPolish());
        } else if (voiceNotice != null) {
            result.setText(voiceNotice);
            result.setTextColor(voiceNoticeSettings ? DANGER : MUTED);
            result.setTextSize(13.5f);
        } else {
            result.setText("点右下图标优化,结果显示在这里");
            result.setTextColor(MUTED);
            result.setTextSize(13.5f);
        }
        voiceScrollBox.addView(result, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        if (voiceScroll != null) voiceScroll.scrollTo(0, 0);
    }

    /** 点右下优化图标:没开/没填 Key 先在下排提示去设置,不直接发请求。 */
    private void onOptimizeClicked() {
        if (voiceText == null || polishBusy) return;
        if (!Prefs.polishOn(this)) {
            voiceNotice = "云端优化未开启";
            voiceNoticeSettings = true;
            voiceNoticePage = SettingsActivity.PAGE_POLISH;
            polishPreview = null;
            updateCandidates();
            return;
        }
        if (!VoicePolish.hasUsablePolishProvider(
                Prefs.polishActiveProviders(this))) {
            voiceNotice = "还没填 API Key";
            voiceNoticeSettings = true;
            voiceNoticePage = SettingsActivity.PAGE_POLISH;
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
        clearVoiceEditWatch(); // 云端优化替换不算用户改错,不学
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
            if (!isPasswordField()) {
                voiceContextCache.replaceTail(original, corrected);
            }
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
        final java.util.List<VoicePolish.Provider> allProviders =
                Prefs.polishProviders(this);
        final java.util.List<VoicePolish.Provider> providers =
                VoicePolish.activeProviders(allProviders,
                        Prefs.polishCurrent(this));
        final String prompt = Prefs.polishPrompt(this);
        new Thread(() -> {
            try {
                // 多套依次故障转移;全挂抛错走下面保留原文
                String corrected = maybeTraditional(
                        VoicePolish.correctWithFailover(providers, prompt,
                                original,
                                (name, status, ms) -> CrashLog.event(this,
                                        "voice-polish",
                                        name + " " + status + " ms=" + ms))
                                .text);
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
        // 0.0.74 按光标前后实际可移动字数钳制步数:滑到最右/最左
        // 只停在末尾/开头,不再多按方向键把光标弄丢或触发键盘收起。
        CharSequence before = ic.getTextBeforeCursor(100000, 0);
        CharSequence after = ic.getTextAfterCursor(100000, 0);
        int steps = CompositionEdit.clampCursorSteps(
                before == null ? 0 : before.length(),
                after == null ? 0 : after.length(), delta);
        if (steps == 0) return;
        int code = steps < 0
                ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
        for (int i = 0; i < Math.abs(steps); i++) {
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

    private void openSettings(int page) {
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        i.putExtra(SettingsActivity.EXTRA_PAGE, page);
        startActivity(i);
    }

    // ---------- 语音 ----------

    /** 空格键:短按=空格/选首选;长按约300ms开始录音,松手识别,上滑松手取消。 */
    private void onSpaceKey(int gesture) {
        try {
            onSpaceKeyInner(gesture);
        } catch (Throwable t) {
            CrashLog.write(this, "voice-space", t);
            showVoiceErrorBubble("语音启动出错", "日志在设置-数据页");
        }
    }

    private void onSpaceKeyInner(int gesture) {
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
        if (recording) {
            // 录音线程已死/超时还没停=状态卡死,重置后继续,
            // 不能静默 return 让长按永远没反应
            Thread t = recordThread;
            boolean stuck = t == null || !t.isAlive()
                    || System.currentTimeMillis() - recordStartMs > 70000;
            CrashLog.event(this, "voice-start",
                    "已在录音 stuck=" + stuck);
            if (!stuck) {
                showVoiceErrorBubble("已在录音", "松手识别,上滑取消");
                return;
            }
            recording = false;
            tailCapture = false;
            recordThread = null;
            VoiceEarlyRecognizer old = voiceEarly;
            voiceEarly = null;
            if (old != null) old.cancel();
            VoicePreviewSession oldPreview = voicePreview;
            voicePreview = null;
            if (oldPreview != null) oldPreview.cancel();
            VoiceStreamSession oldStream = voiceStream;
            voiceStream = null;
            if (oldStream != null) oldStream.cancel();
            voiceSessionGate.cancel(voiceSessionId);
            voicePreviewText = null;
            voicePreviewStableLen = 0;
            voicePreviewSnapshot = "";
            clearRecordUi();
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            CrashLog.event(this, "voice-start", "无麦克风权限");
            Toast.makeText(this, "先在设置里给麦克风权限", Toast.LENGTH_LONG).show();
            openSettings(SettingsActivity.PAGE_ENABLE);
            return;
        }
        int selectedTier = Prefs.voiceTier(this);
        boolean basicReady = Prefs.modelReady(this);
        boolean enhancedReady = Prefs.funReady(this);
        boolean streamReady = Prefs.streamReady(this);
        boolean streamingAllowed = VoiceStreamPolicy.streamingAllowed(
                isPasswordField(), emojiSearchMode, translateMode.isActive());
        String blocked = VoiceDegrade.blockedNotice(selectedTier,
                basicReady, enhancedReady, streamReady, streamingAllowed);
        if (blocked != null) {
            CrashLog.event(this, "voice-start", "模型未就绪 tier="
                    + selectedTier + " basic=" + basicReady
                    + " enhanced=" + enhancedReady
                    + " stream=" + streamReady
                    + " streamingAllowed=" + streamingAllowed);
            Toast.makeText(this, blocked, Toast.LENGTH_LONG).show();
            openSettings(SettingsActivity.PAGE_VOICE);
            return;
        }
        CrashLog.event(this, "voice-start",
                "开始录音 selected=" + selectedTier
                        + " offlineTier=" + voice.effectiveTier()
                        + " streamReady=" + streamReady
                        + " streamingAllowed=" + streamingAllowed);
        // 闲置被释放后长按说话也能边录边后台重建识别器,不白等
        voice.prewarm();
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
            CrashLog.event(this, "voice-record",
                    "AudioRecord 打不开 minBuf=" + minBuf);
            showVoiceErrorBubble("麦克风打不开", "可能被别的 App 占用");
            return;
        }
        final AudioRecord rec = recorder;
        recording = true;
        voiceErrorToken++;
        voiceSessionId = voiceSessionGate.begin();
        VoiceStreamSession staleStream = voiceStream;
        voiceStream = null;
        if (staleStream != null) staleStream.cancel();
        voiceSessionIc = getCurrentInputConnection();
        EditorInfo startEi = getCurrentInputEditorInfo();
        voiceSessionPkg = startEi != null && startEi.packageName != null
                ? startEi.packageName.toString() : "";
        voicePreviewFeature = setVoicePreviewOn;
        voicePreviewText = null;
        voicePreviewStableLen = 0;
        voicePreviewSnapshot = "";
        recordLen = 0;
        recordLevelDb = -60;
        recordMaxPeak = 0;
        recordError = false;
        recordStartMs = System.currentTimeMillis();
        voiceReleaseMs = 0;
        recordCancelArmed = false;
        // 动态热词的话题来源在开录时就定下:优先最近约 100 字输出缓存,
        // 再并光标前文本+上一句语音/上屏词;密码框不读不记。后台预览
        // 与松手后的最终识别用同一份上下文。
        boolean password = isPasswordField();
        boolean streamingAllowed = VoiceStreamPolicy.streamingAllowed(password,
                emojiSearchMode, translateMode.isActive());
        voiceRecordStreamingAllowed = streamingAllowed;
        voiceRecordTier = VoiceStreamPolicy.effectiveTier(
                Prefs.voiceTier(this), Prefs.modelReady(this),
                Prefs.funReady(this), Prefs.streamReady(this), streamingAllowed);
        boolean streamFlow = VoiceStreamPolicy.usesStreaming(voiceRecordTier);
        VoiceStreamSession createdStream = null;
        if (streamFlow) {
            try {
                final long trackId = voiceSessionId;
                VoiceStreamSession session = new VoiceStreamSession(
                        trackId, voice.openOnline(),
                        (text, stableLen) -> main.post(() -> {
                            if (!recording
                                    || !voiceSessionGate.isCurrent(trackId)
                                    || voiceStream == null
                                    || voiceStream.sessionId() != trackId) {
                                return;
                            }
                            voicePreviewText = text;
                            voicePreviewStableLen = stableLen;
                            if (candidateRow != null) updateCandidates();
                        }));
                session.start();
                voiceStream = session;
                createdStream = session;
                CrashLog.event(this, "voice-stream", "流式会话开始 session="
                        + trackId);
            } catch (Throwable e) {
                CrashLog.write(this, "voice-stream-start", e);
                recording = false;
                voiceSessionGate.cancel(voiceSessionId);
                try { rec.release(); } catch (Throwable ignored) {}
                clearRecordUi();
                showVoiceErrorBubble("流式识别启动失败", "去设置检查流式模型");
                voice.scheduleIdleRelease();
                return;
            }
        }
        // 录音线程直接持本地会话引用喂帧:松手收尾清掉 voiceStream 字段后,
        // 最后一次读到并写进 recordBuf 的 50ms 采样也不漏喂同一流。
        final VoiceStreamSession feedStream = createdStream;
        String beforeCursor = password ? null : textBeforeCursor(120);
        String cached = password ? "" : voiceContextCache.text();
        recordVoiceCache = cached;
        recordVoiceContext = VoiceContextCache.composeContext(
                cached, beforeCursor, voiceText, lastCommitted);
        final String earlyContext = recordVoiceContext;
        final String earlyCache = cached;
        final long trackSessionId = voiceSessionId;
        final boolean previewAllowed = voicePreviewFeature && !password
                && !emojiSearchMode && !translateMode.isActive() && !streamFlow;
        VoiceEarlyRecognizer early = null;
        if (previewAllowed) {
            VoicePreviewSession.Source src = new VoicePreviewSession.Source() {
                @Override
                public float[] copyWindow(int startSample, int endSample) {
                    synchronized (recordBuf) {
                        int s = Math.max(0, startSample);
                        int e = Math.min(recordLen, endSample);
                        if (e <= s) return new float[0];
                        float[] out = new float[e - s];
                        for (int i = 0; i < out.length; i++) {
                            out[i] = recordBuf[s + i] / 32768f;
                        }
                        return out;
                    }
                }

                @Override
                public String decode(float[] segSamples, long seq) {
                    long t0 = System.currentTimeMillis();
                    // 与最终识别共用 voice.transcribe 的 synchronized 推理锁,
                    // 单任务串行,不并行抢 CPU
                    String s = voice.transcribe(segSamples, segSamples,
                            earlyContext, earlyCache);
                    CrashLog.event(ImeService.this, "voice-preview",
                            "窗口 seq=" + seq + " samples="
                                    + segSamples.length + " decodeMs="
                                    + (System.currentTimeMillis() - t0)
                                    + " textLen=" + s.length());
                    return s;
                }
            };
            VoicePreviewSession preview = new VoicePreviewSession(
                    trackSessionId, src, (fullText, stableLen) -> main.post(() -> {
                        if (!recording
                                || !voiceSessionGate.isCurrent(trackSessionId)
                                || voicePreview == null
                                || voicePreview.sessionId() != trackSessionId) {
                            return;
                        }
                        voicePreviewText = fullText;
                        voicePreviewStableLen = stableLen;
                        if (candidateRow != null) updateCandidates();
                    }));
            preview.start();
            voicePreview = preview;
        } else if (!voicePreviewFeature && !streamFlow) {
            // 内部开关关掉预览:完全回到 0.0.77 的后台分段提前识别路径
            early = new VoiceEarlyRecognizer(
                    (segSamples, idx) -> {
                        long t0 = System.currentTimeMillis();
                        // 分段已由切段器按静音切好并留了余量,不再过第二遍
                        // VAD 裁剪:Silero 会把段内小声词裁掉再拼,识别就
                        // 截断/错字,拼完还被当可信结果。整段音频的 VAD
                        // 拒识守卫在松手后照旧跑。
                        String s = voice.transcribe(segSamples, segSamples,
                                earlyContext, earlyCache);
                        CrashLog.event(ImeService.this, "voice-asr",
                                "分段识别 index=" + idx
                                        + " samples=" + segSamples.length
                                        + " decodeMs="
                                        + (System.currentTimeMillis() - t0)
                                        + " textLen=" + s.length());
                        return s;
                    });
        }
        voiceEarly = early;
        if (early != null) early.start();
        vibrate();
        updateCandidates(); // 录音态第二行清空,不留最近表情
        refreshRecordUi();
        main.postDelayed(recordTicker, 100);
        recordThread = new Thread(() -> {
            try {
                rec.startRecording();
                if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                    recordError = true; // 被占用时可能初始化成功但录不起来
                    CrashLog.event(this, "voice-record",
                            "startRecording 后状态异常 state="
                                    + rec.getRecordingState());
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
                        int copied = 0;
                        synchronized (recordBuf) {
                            int copy = Math.min(n, recordBuf.length - recordLen);
                            if (copy > 0) {
                                System.arraycopy(buf, 0, recordBuf, recordLen, copy);
                                recordLen += copy;
                                copied = copy;
                            }
                        }
                        // 流式档:同一 online stream 持续吃 PCM 帧,边说边出字
                        if (feedStream != null && copied > 0) {
                            feedStream.feed(buf, 0, copied);
                        }
                        // 预览窗口按统一 PCM 时间轴推进(与最终识别共用推理锁)
                        VoicePreviewSession previewRef = voicePreview;
                        if (previewRef != null) {
                            previewRef.onPcmAppended(recordLen);
                        }
                        // 预览关闭时沿用旧流式切段:完整段交给后台先识别,不上屏
                        VoiceEarlyRecognizer earlyRef = voiceEarly;
                        if (earlyRef != null) earlyRef.accept(buf, 0, n);
                    } else if (n < 0) {
                        recordError = true;
                        CrashLog.event(this, "voice-record",
                                "read 出错 code=" + n);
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
            spaceKey.warmAlert = false; // 录音中红只表示取消区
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

    /**
     * 空格波形颜色:未录音红=预热中,录音中红只表示取消区
     * (recordAlert 单独管),没下模型不红。见 VoiceWarmPolicy。
     * 长按说话不因未 ready 被拦,照常录音,解码等热身完成。
     */
    private void refreshSpaceWaveform() {
        if (spaceKey == null) return;
        spaceKey.warmAlert = !recording && VoiceWarmPolicy.waveformRed(
                recording, voice != null && voice.modelReady(),
                voiceWarmedReady, spaceKey.recordAlert);
        spaceKey.invalidate();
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
        refreshSpaceWaveform(); // 录音结束回未录音态:没热好仍红
    }

    private void cancelRecording() {
        if (!recording) return;
        stopRecording(false);
        setStatus(""); // 取消不提示,顶栏保持原样
    }

    private void stopRecording(boolean transcribe) {
        if (!recording) return;
        if (transcribe && voiceReleaseMs == 0) {
            voiceReleaseMs = System.currentTimeMillis();
        }
        // 松手多录 450ms 收字尾:人说话和松手几乎同时,立刻停会切尾字;
        // 300ms 对短词尾音偏紧,放宽到 450ms 仍只多等一点。
        // 界面先切「识别中」,录音线程继续收尾巴,到点再真停。
        if (transcribe && !tailCapture
                && System.currentTimeMillis() - recordStartMs >= 500) {
            tailCapture = true;
            // 松手即刻停预览并清顶栏预览,释放推理锁给最终整段识别
            VoicePreviewSession stopPreview = voicePreview;
            voicePreview = null;
            voicePreviewSnapshot = stopPreview != null
                    ? stopPreview.cancelAndSnapshot() : "";
            voicePreviewText = null;
            voicePreviewStableLen = 0;
            main.removeCallbacks(recordTicker);
            showRecognizingBubble();
            updateCandidates();
            main.postDelayed(() -> {
                tailCapture = false;
                doStopRecording(true);
            }, 450);
            return;
        }
        doStopRecording(transcribe);
    }

    private void doStopRecording(boolean transcribe) {
        if (!recording) return;
        recording = false;
        tailCapture = false;
        long heldMs = System.currentTimeMillis() - recordStartMs;
        Thread t = recordThread;
        recordThread = null;
        VoiceEarlyRecognizer early = voiceEarly;
        voiceEarly = null;
        VoicePreviewSession preview = voicePreview;
        voicePreview = null;
        final String previewFallback = preview != null
                ? preview.cancelAndSnapshot() : voicePreviewSnapshot;
        voicePreviewSnapshot = "";
        final VoiceStreamSession stream = voiceStream;
        voiceStream = null;
        final boolean streamFlow = stream != null;
        final boolean previewFlow = voicePreviewFeature;
        final int recordTier = voiceRecordTier;
        final boolean streamingAllowed = voiceRecordStreamingAllowed;
        final long sessionId = voiceSessionId;
        final InputConnection startIc = voiceSessionIc;
        final String startPkg = voiceSessionPkg;
        voicePreviewText = null;
        voicePreviewStableLen = 0;
        if (!transcribe) {
            // 上滑取消:丢弃全部后台提前识别/预览/流式结果与队列,会话作废不上屏
            if (early != null) early.cancel();
            if (stream != null) stream.cancel();
            voiceSessionGate.cancel(sessionId);
            clearRecordUi();
            updateCandidates();
            setStatus("");
            voice.scheduleIdleRelease();
            CrashLog.event(this, "voice-stop", "cancelled heldMs=" + heldMs);
            return;
        }
        CrashLog.event(this, "voice-stop", "heldMs=" + heldMs
                + " recordError=" + recordError);
        if (heldMs < 500) {
            if (early != null) early.cancel();
            if (stream != null) stream.cancel();
            voiceSessionGate.cancel(sessionId);
            clearRecordUi();
            updateCandidates();
            voice.scheduleIdleRelease();
            // 以前静默:按了松手什么都没有,像没反应。明说太短
            showVoiceErrorBubble("太短了", "按住空格说话,松手识别");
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
                && VoiceTier.needsLocalPunct(recordTier);
        final String voiceContext = recordVoiceContext;
        final String voiceCache = recordVoiceCache;
        final VoiceEarlyRecognizer earlySession = early;
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            boolean earlyCancelled = false;
            try {
                if (t != null) t.join(3000);
                long joinMs = System.currentTimeMillis() - t0;
                float[] samples;
                synchronized (recordBuf) {
                    samples = new float[recordLen];
                    for (int i = 0; i < recordLen; i++) samples[i] = recordBuf[i] / 32768f;
                }
                CrashLog.event(this, "voice-asr", "samples="
                        + samples.length + " peak="
                        + String.format(java.util.Locale.CHINA, "%.4f",
                                recordMaxPeak)
                        + " recordError=" + recordError
                        + " joinMs=" + joinMs);
                if (samples.length < 8000) { // 不足 0.5 秒不识别
                    if (earlySession != null) earlySession.cancel();
                    if (stream != null) stream.cancel();
                    earlyCancelled = true;
                    voiceSessionGate.cancel(sessionId);
                    main.post(() -> {
                        if (!voiceSessionGate.isCancelled(sessionId)) return;
                        clearRecordUi();
                        showVoiceErrorBubble(
                                recordError ? "麦克风被占用或没声音"
                                        : "没收到足够声音",
                                "检查别的 App 是否在录音");
                        voice.scheduleIdleRelease();
                    });
                    return;
                }
                // 短句整句识别:8 秒以内不分段拼接,整段一次送识别
                // 保上下文(分段独立解码没语境,短句错字明显);
                // 后台已切出的段结果直接丢弃,不等它跑完。
                // 长句才收尾后台分段:等已切出的完整段识别完
                // (只取结果,不上屏),最后一截留到松手后识别。
                boolean shortWhole =
                        VoiceSegmentCheck.isShortUtterance(samples.length);
                float[] tail = null;
                List<String> done = new ArrayList<>();
                int expectedSegments = 0;
                boolean earlyComplete = true;
                if (earlySession != null && shortWhole) {
                    earlySession.cancel();
                } else if (earlySession != null) {
                    tail = earlySession.finish();
                    earlySession.awaitCompleted(EARLY_AWAIT_MS);
                    earlyComplete = earlySession.isComplete();
                    expectedSegments = earlySession.segmentCount();
                    done = earlySession.results();
                }
                long earlyMs = System.currentTimeMillis() - t0;
                // 先 VAD:Silero 切段优先,没下/失败退能量 VAD 裁静音
                // (原样电平,不放大);没语音就不送识别,
                // 免得 Paraformer 对底噪幻听出「没有没有…」
                long vadStart = System.currentTimeMillis();
                VoiceVad.Result vad = voice.processVad(samples);
                long vadMs = System.currentTimeMillis() - vadStart;
                CrashLog.event(this, "voice-vad", "reject=" + vad.reject
                        + " kept=" + (vad.samples == null ? 0
                                : vad.samples.length)
                        + " vadMs=" + vadMs);
                if (vad.reject != VoiceVad.Reject.NONE) {
                    if (stream != null) stream.cancel();
                    boolean micSilent =
                            vad.reject == VoiceVad.Reject.MIC_SILENT;
                    main.post(() -> {
                        if (!voiceSessionGate.isCurrent(sessionId)) return;
                        clearRecordUi();
                        showVoiceErrorBubble(
                                micSilent ? "麦克风被占用或没声音"
                                        : "没听清",
                                micSilent ? "检查别的 App 是否在录音"
                                        : "靠近一点再说一次");
                        voice.scheduleIdleRelease();
                    });
                    return;
                }
                // 短句(<2 秒)送识别前补头尾静音并凑到至少 2 秒;VAD 只做
                // 拒识守卫不裁短句音频,补静音不改原电平。
                if (VoiceShortAudio.isShortPhrase(samples.length)) {
                    samples = VoiceShortAudio.padForShort(samples);
                }
                String raw;
                if (streamFlow) {
                    // 流式档:松手用同一 online stream 定稿(剩余采样+
                    // inputFinished+is_final 收尾),不改成离线整段重识别。
                    long ss0 = System.currentTimeMillis();
                    raw = stream.finishAndAwait(5000);
                    if (raw == null) raw = "";
                    boolean streamFailed = stream.failed();
                    CrashLog.event(this, "voice-asr", "流式定稿 samples="
                            + samples.length + " ok=" + !streamFailed
                            + " decodeMs=" + (System.currentTimeMillis() - ss0)
                            + " textLen=" + raw.length());
                    if (streamFailed) {
                        String detail = stream.error();
                        final String hint = detail == null || detail.isEmpty()
                                ? "再说一次" : detail;
                        main.post(() -> {
                            if (!voiceSessionGate.isCurrent(sessionId)) return;
                            clearRecordUi();
                            updateCandidates();
                            showVoiceErrorBubble("识别失败", hint);
                            voice.scheduleIdleRelease();
                        });
                        return;
                    }
                } else if (previewFlow) {
                    // 预览开启:最终以完整音频整段识别为准(短句/长句同路),
                    // 预览文字绝不参与最终结果;整段失败(异常/空串)才兜底。
                    long sw0 = System.currentTimeMillis();
                    String whole = "";
                    boolean wholeOk = false;
                    try {
                        whole = voice.transcribe(samples, samples,
                                voiceContext, voiceCache);
                        wholeOk = whole != null && !whole.trim().isEmpty();
                    } catch (Throwable wholeErr) {
                        CrashLog.write(this, "voice-asr", wholeErr);
                    }
                    if (whole == null) whole = "";
                    CrashLog.event(this, "voice-asr", "整段识别 samples="
                            + samples.length + " ok=" + wholeOk
                            + " decodeMs=" + (System.currentTimeMillis() - sw0)
                            + " textLen=" + whole.length());
                    raw = whole;
                    if (!wholeOk) {
                        // 兜底:先用手头预览对齐结果,没有再现场按静音分片拼接
                        if (previewFallback != null
                                && !previewFallback.trim().isEmpty()) {
                            raw = previewFallback.trim();
                            CrashLog.event(this, "voice-asr",
                                    "预览兜底 textLen=" + raw.length());
                        } else {
                            long fb0 = System.currentTimeMillis();
                            raw = transcribeSegmentedFallback(samples,
                                    voiceContext, voiceCache);
                            CrashLog.event(this, "voice-asr",
                                    "分片兜底 decodeMs="
                                            + (System.currentTimeMillis() - fb0)
                                            + " textLen=" + raw.length());
                        }
                    }
                } else if (shortWhole) {
                    // 短句整句:未裁剪原音频一次送识别,头尾轻声字
                    // 和整句上下文都在;VAD 只做拒识守卫,不裁音频
                    long sw0 = System.currentTimeMillis();
                    raw = voice.transcribe(samples, samples,
                            voiceContext, voiceCache);
                    CrashLog.event(this, "voice-asr", "短句整句 samples="
                            + samples.length
                            + " decodeMs=" + (System.currentTimeMillis() - sw0)
                            + " textLen=" + raw.length());
                } else {
                // 长句:已完成分段 + 松手后只识别最后一截,再拼接
                List<String> parts = new ArrayList<>();
                for (String s : done) {
                    if (s != null && !s.isEmpty()) parts.add(s);
                }
                String tailText = "";
                if (tail != null && tail.length > 0) {
                    long tt0 = System.currentTimeMillis();
                    // 末段同理不二次 VAD 裁剪,小声字尾别被裁没;
                    // 识别为空仍触发整段兜底,不拼半截
                    tailText = voice.transcribe(tail, tail,
                            voiceContext, voiceCache);
                    CrashLog.event(this, "voice-asr", "末段识别 samples="
                            + tail.length
                            + " decodeMs=" + (System.currentTimeMillis() - tt0)
                            + " textLen=" + tailText.length());
                }
                if (!tailText.isEmpty()) parts.add(tailText);
                boolean tailPresent = tail != null && tail.length > 0;
                // 分段结果对不上(超时/跳段/空段/末段没出字)一律不拼半截,
                // 整段兜底重识别:宁可慢一点,也不能丢段
                boolean stitchOk = earlySession == null
                        || VoiceSegmentCheck.trustStitch(done, expectedSegments,
                                earlyComplete, earlySession.isCancelled(),
                                tailPresent, tailText);
                raw = stitchOk ? VoiceStitch.join(parts) : "";
                long stitchMs = System.currentTimeMillis() - t0;
                CrashLog.event(this, "voice-asr", "分段完成 done=" + done.size()
                        + " expected=" + expectedSegments
                        + " complete=" + earlyComplete
                        + " stitchOk=" + stitchOk
                        + " tailLen=" + tailText.length()
                        + " earlyMs=" + earlyMs + " stitchMs=" + stitchMs
                        + " textLen=" + raw.length());
                if (!stitchOk || raw.isEmpty()) {
                    // 分段缺段/空段/没出字:整段兜底识别,不丢内容;
                    // 用未裁剪原音频,不用 VAD 裁过的 vad.samples,
                    // 免得兜底又把轻声头尾裁掉
                    long fb0 = System.currentTimeMillis();
                    raw = voice.transcribe(samples, samples,
                            voiceContext, voiceCache);
                    CrashLog.event(this, "voice-asr", "整段兜底 decodeMs="
                            + (System.currentTimeMillis() - fb0)
                            + " textLen=" + raw.length());
                }
                }
                CrashLog.event(this, "voice-asr",
                        "识别完成 textLen=" + raw.length());
                if (VoiceVad.isHallucination(raw, vad)) {
                    main.post(() -> {
                        if (!voiceSessionGate.isCurrent(sessionId)) return;
                        clearRecordUi();
                        showVoiceErrorBubble("没听清", "再说一次");
                        voice.scheduleIdleRelease();
                    });
                    return;
                }
                // 同音纠错学习 + 领域/学过词后纠错(Paraformer 不支持模型
                // 热词,只能文字层纠)
                java.util.Map<String, Integer> fixes = setLearnOn
                        ? Prefs.voiceFix(this) : null;
                raw = VoiceCorrect.correct(raw, engine, fixes);
                // 本地标点加在原文上(模型没下/已带标点则原样);
                // 云端优化在四行区拿带标点的原文继续,不冲突
                if (punctOk) raw = VoicePunct.add(this, raw);
                // 降级不静默:增强模型没下回退基础、基础档标点没下/加载失败
                // 都在结果区明说,不悄悄少标点或少能力
                final int selectedTier = Prefs.voiceTier(this);
                final boolean basicReady = Prefs.modelReady(this);
                final boolean enhancedReady = Prefs.funReady(this);
                final boolean streamReady = Prefs.streamReady(this);
                final boolean punctReady = Prefs.punctReady(this);
                final boolean punctLoadFailed = VoicePunct.loadFailed();
                final String degradeNotice = VoiceDegrade.resultNotice(
                        selectedTier, basicReady, enhancedReady, streamReady,
                        streamingAllowed, punctOk, punctReady, punctLoadFailed);
                if (degradeNotice != null) {
                    CrashLog.event(this, "voice-degrade",
                            "fallback=" + VoiceDegrade.recognitionFallback(
                                    selectedTier, basicReady, enhancedReady)
                                    + " streamFallback="
                                    + VoiceStreamPolicy.streamFallback(
                                            selectedTier, basicReady,
                                            enhancedReady, streamReady,
                                            streamingAllowed)
                                    + " punctReady=" + punctReady
                                    + " punctLoadFailed=" + punctLoadFailed);
                }
                String text = maybeTraditional(raw);
                main.post(() -> {
                    // 上屏前校验:还是同一会话且输入环境(包名+InputConnection)没变,
                    // 旧 session 结果绝不写进新输入框
                    if (!voiceSessionGate.isCurrent(sessionId)) {
                        CrashLog.event(this, "voice-asr", "丢弃:会话已失效");
                        if (!recording) {
                            clearRecordUi();
                            updateCandidates();
                        }
                        voice.scheduleIdleRelease();
                        return;
                    }
                    if (!VoiceSessionGate.sameEnvironment(startPkg,
                            currentEditorPackage(),
                            getCurrentInputConnection() == startIc)) {
                        CrashLog.event(this, "voice-asr", "丢弃:输入环境已变");
                        clearRecordUi();
                        updateCandidates();
                        voice.scheduleIdleRelease();
                        return;
                    }
                    clearRecordUi();
                    if (text.isEmpty()) {
                        showVoiceErrorBubble("没听清", "再说一次");
                        CrashLog.event(this, "voice-asr", "出字失败 totalMs="
                                + (System.currentTimeMillis() - voiceReleaseMs));
                    } else if (streamFlow
                            && !voiceStreamCommit.claim(sessionId)) {
                        // 同一流式会话只上屏一次:重复回调直接丢弃
                        CrashLog.event(this, "voice-stream",
                                "丢弃:本会话已上屏过");
                        updateCandidates();
                        voice.scheduleIdleRelease();
                        return;
                    } else if (emojiSearchMode || translateMode.isActive()
                            || isPasswordField()) {
                        // 表情搜索/翻译/密码框:照旧直接进查询串/原文
                        // 缓冲/输入框,不出语音四行、不走云端优化
                        commitText(text);
                        setStatus("");
                        if (degradeNotice != null) {
                            Toast.makeText(this, degradeNotice,
                                    Toast.LENGTH_SHORT).show();
                        }
                        CrashLog.event(this, "voice-asr", "出字完成 totalMs="
                                + (System.currentTimeMillis() - voiceReleaseMs)
                                + " textLen=" + text.length());
                    } else {
                        // 原文直接上屏并显示上排(两行),下排留给
                        // 优化结果,点右下图标才走云端
                        InputConnection ic = getCurrentInputConnection();
                        if (ic != null) {
                            String anchor = textBeforeCursor(8);
                            ic.commitText(text, 1);
                            if (!isPasswordField()) {
                                voiceContextCache.append(text);
                                beginVoiceEditWatch(text, anchor);
                            } else {
                                clearVoiceEditWatch();
                            }
                        }
                        voiceText = text;
                        polishPreview = null;
                        polishBusy = false;
                        voiceNotice = degradeNotice;
                        voiceNoticeSettings = degradeNotice != null;
                        voiceNoticePage = SettingsActivity.PAGE_VOICE;
                        setStatus("");
                        updateCandidates();
                        CrashLog.event(this, "voice-asr", "出字完成 totalMs="
                                + (System.currentTimeMillis() - voiceReleaseMs)
                                + " textLen=" + text.length());
                    }
                    voice.scheduleIdleRelease();
                });
            } catch (Throwable e) {
                if (earlySession != null && !earlyCancelled) {
                    try { earlySession.cancel(); } catch (Throwable ignored) {}
                }
                CrashLog.write(this, "voice-asr", e);
                String msg = e.getMessage();
                String detail = msg == null ? e.toString() : msg;
                if (detail.length() > 22) {
                    detail = detail.substring(0, 22) + "…";
                }
                final String hint = detail;
                main.post(() -> {
                    if (!voiceSessionGate.isCurrent(sessionId)) return;
                    clearRecordUi();
                    showVoiceErrorBubble("识别失败", hint);
                    voice.scheduleIdleRelease();
                });
            }
        }, "voice-asr").start();
    }

    /** 当前输入框所属包名(上屏前输入环境校验用,空串表示未知)。 */
    private String currentEditorPackage() {
        EditorInfo ei = getCurrentInputEditorInfo();
        return ei != null && ei.packageName != null
                ? ei.packageName.toString() : "";
    }

    /**
     * 整段识别失败时的最后兜底:松手后对整个未裁剪音频过静音切段,
     * 各段串行识别再按 VoiceStitch 拼接。只在预览开启且整段失败时走。
     */
    private String transcribeSegmentedFallback(float[] samples,
            String context, String cache) {
        if (samples == null || samples.length < 800) return "";
        short[] pcm = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            int v = Math.round(samples[i] * 32768f);
            pcm[i] = (short) Math.max(-32768, Math.min(32767, v));
        }
        VoiceSegmenter seg = new VoiceSegmenter();
        List<float[]> segs = new ArrayList<>();
        for (int off = 0; off < pcm.length; off += 800) {
            int len = Math.min(800, pcm.length - off);
            segs.addAll(seg.accept(pcm, off, len));
        }
        float[] tail = seg.finish();
        if (tail != null && tail.length > 0) segs.add(tail);
        List<String> parts = new ArrayList<>();
        for (float[] s : segs) {
            if (s == null || s.length == 0) continue;
            String one;
            try {
                one = voice.transcribe(s, s, context, cache);
            } catch (Throwable e) {
                CrashLog.write(this, "voice-seg-fallback", e);
                one = "";
            }
            if (one != null && !one.trim().isEmpty()) parts.add(one);
        }
        return VoiceStitch.join(parts);
    }

    // ---------- 语音纠错学习:用户改掉语音上屏的词后本地记同音映射 ----------

    /** 语音上屏后开始观察用户是否退格/改掉了其中的词(密码框不调用)。 */
    private void beginVoiceEditWatch(String text, String anchor) {
        if (text == null || text.isEmpty() || isPasswordField()) {
            clearVoiceEditWatch();
            return;
        }
        main.removeCallbacks(voiceEditFinalizeRunnable);
        voiceEditOriginal = text;
        voiceEditAnchor = anchor == null ? "" : anchor;
        voiceEditPending = null;
    }

    private void clearVoiceEditWatch() {
        main.removeCallbacks(voiceEditFinalizeRunnable);
        voiceEditOriginal = null;
        voiceEditAnchor = null;
        voiceEditPending = null;
    }

    /**
     * 看光标前文本是否还把语音原文改成了别的:只在改掉之后停顿约 1.2 秒
     * 或切框/收起键盘时把差异片段记成同音映射,中间退格状态不学。
     */
    private void checkVoiceEditWatch() {
        String original = voiceEditOriginal;
        if (original == null) return;
        if (isPasswordField()) {
            clearVoiceEditWatch();
            return;
        }
        if (recording || composition.length() > 0 || translateMode.isActive()
                || emojiSearchMode || clipSearchMode) return;
        String before = textBeforeCursor(original.length()
                + (voiceEditAnchor == null ? 0 : voiceEditAnchor.length()) + 24);
        if (before == null) return;
        String seg;
        String anchor = voiceEditAnchor == null ? "" : voiceEditAnchor;
        if (anchor.isEmpty()) {
            seg = before;
        } else {
            int idx = before.lastIndexOf(anchor);
            if (idx < 0) {
                finalizeVoiceEdit();
                clearVoiceEditWatch();
                return;
            }
            seg = before.substring(idx + anchor.length());
        }
        if (seg.startsWith(original)) {
            if (!seg.equals(original)) {
                // 原文没改、只是在后面继续打字:不算改错
                clearVoiceEditWatch();
            }
            return;
        }
        if (original.startsWith(seg)) {
            // 还在逐字退格中,等真正打出改后的词
            voiceEditPending = null;
            main.removeCallbacks(voiceEditFinalizeRunnable);
            return;
        }
        String[] pair = VoiceLearning.diffPair(original, seg);
        if (pair == null) {
            voiceEditPending = null;
            main.removeCallbacks(voiceEditFinalizeRunnable);
            return;
        }
        voiceEditPending = pair;
        main.removeCallbacks(voiceEditFinalizeRunnable);
        main.postDelayed(voiceEditFinalizeRunnable, 1200);
    }

    /** 防抖到点/收起键盘:把待学同音纠错写入本地(只记长度日志)。 */
    private void finalizeVoiceEdit() {
        String[] p = voiceEditPending;
        voiceEditPending = null;
        if (p == null || p[0].equals(p[1]) || isPasswordField() || !setLearnOn) {
            return;
        }
        Prefs.learnVoiceFix(this, p[0], p[1]);
        CrashLog.event(this, "voice-fix", "learned wrongLen="
                + p[0].length() + " rightLen=" + p[1].length());
        voiceEditOriginal = null;
        voiceEditAnchor = null;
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
                    ? (alert ? DANGER : BLUE)
                    : (alert ? Theme.mix(DANGER, KEY_FACE, 0.82) : FUNC));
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
        // 上屏文字(已按简繁转换)与格框/字高都按帧复用,不在 onDraw 里
        // 每格重新转换/新建 RectF(繁体中尤其重)
        private String[] labels = new String[0];
        private final RectF cellRect = new RectF();
        private final Paint.FontMetrics cellFm = new Paint.FontMetrics();

        CandGridView() {
            super(ImeService.this);
            textPaint.setTextAlign(Paint.Align.CENTER);
            cellPaint.setColor(CARD);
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
            labels = new String[items.size()];
            for (int i = 0; i < items.size(); i++) {
                labels[i] = maybeTraditional(items.get(i).text);
                widthsDp[i] = CandidateLayout.estWidthDp(
                        labels[i], setCandSizeSp) + 6;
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
            textPaint.getFontMetrics(cellFm);
            for (int r = firstRow; r < rows.size(); r++) {
                int rowTop = dp(6) + r * rowH - scrollY;
                if (rowTop > height) break;
                if (rowTop + cellH < 0) continue;
                int[] row = rows.get(r);
                float x = dp(6);
                for (int j = 0; j < row[1]; j++) {
                    int idx = row[0] + j;
                    if (idx >= labels.length) break;
                    float w = dp(widthsDp[idx]) - dp(4);
                    RectF rect = cellRect;
                    rect.set(x + dp(2), rowTop + dp(2),
                            x + dp(2) + w, rowTop + dp(2) + cellH);
                    cellPaint.setColor(idx == pressedIdx ? FUNC_PRESSED
                            : CARD);
                    canvas.drawRoundRect(rect, dp(8), dp(8), cellPaint);
                    canvas.drawRoundRect(rect, dp(8), dp(8), linePaint);
                    textPaint.setColor(idx == 0 ? BLUE_DEEP : INK);
                    String label = labels[idx];
                    canvas.drawText(label, rect.centerX(),
                            rect.centerY() - (cellFm.ascent + cellFm.descent) / 2f,
                            textPaint);
                    if (idx == 0) { // 首选蓝框,与候选行统一选择态(无下划线)
                        float sw = Math.max(1f,
                                dp(CategoryPicker.BOX_STROKE_DP));
                        selPaint.setStyle(Paint.Style.STROKE);
                        selPaint.setStrokeWidth(sw);
                        selPaint.setColor(BLUE);
                        float in = sw / 2f;
                        canvas.drawRoundRect(new RectF(
                                rect.left + in, rect.top + in,
                                rect.right - in, rect.bottom - in),
                                dp(CategoryPicker.SEL_RADIUS_DP),
                                dp(CategoryPicker.SEL_RADIUS_DP), selPaint);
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
                        vibrate();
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
        private GridAccessibilityProvider a11yProvider;

        EmojiGridView() {
            super(ImeService.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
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

        @Override
        public android.view.accessibility.AccessibilityNodeProvider
                getAccessibilityNodeProvider() {
            if (a11yProvider == null) {
                a11yProvider = new GridAccessibilityProvider(
                        new GridAccessibilityProvider.Host() {
                            @Override public View hostView() {
                                return EmojiGridView.this;
                            }
                            @Override public List<GridAccessibilityProvider.Cell>
                                    visibleCells() {
                                return collectVisibleCells();
                            }
                            @Override public GridAccessibilityProvider.Cell
                                    findCell(int id) {
                                return cellById(id);
                            }
                            @Override public void clickCell(int id) {
                                String item = itemById(id);
                                if (item != null && onPick != null) {
                                    onPick.accept(item);
                                }
                            }
                            @Override public void longClickCell(int id) {
                                String item = itemById(id);
                                if (item != null && onLongPick != null) {
                                    onLongPick.accept(item);
                                }
                            }
                        });
            }
            return a11yProvider;
        }

        private static int cellId(int sec, int idx) {
            return (sec << 16) | ((idx + 1) & 0xFFFF);
        }

        private static int[] decodeCellId(int id) {
            int raw = id - 1;
            return new int[]{raw >> 16, raw & 0xFFFF};
        }

        private String itemById(int id) {
            int[] p = decodeCellId(id);
            if (p[0] < 0 || p[0] >= sections.size()) return null;
            List<String> items = sections.get(p[0]);
            if (p[1] < 0 || p[1] >= items.size()) return null;
            return items.get(p[1]);
        }

        private java.util.List<GridAccessibilityProvider.Cell>
                collectVisibleCells() {
            List<GridAccessibilityProvider.Cell> out = new ArrayList<>();
            int width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return out;
            for (int sec = 0; sec < sections.size(); sec++) {
                int secTop = tops[sec] - scrollY;
                int secH = sectionHeight(sec);
                if (secTop + secH < 0 || secTop > height) continue;
                List<String> items = sections.get(sec);
                int perRow = perRow(sec);
                int cellH = cellH(sec);
                float cellW = (width - dp(8)) / (float) perRow;
                int rows = (items.size() + perRow - 1) / perRow;
                boolean kaomoji = isKaomoji(sec);
                for (int row = 0; row < rows; row++) {
                    int rowTop = secTop + headerH(sec) + row * cellH;
                    if (!GridA11y.visibleInViewport(rowTop, cellH, height)) {
                        continue;
                    }
                    for (int col = 0; col < perRow; col++) {
                        int idx = row * perRow + col;
                        if (idx >= items.size()) break;
                        int left = (int) (dp(4) + col * cellW);
                        int right = (int) (dp(4) + (col + 1) * cellW);
                        String item = items.get(idx);
                        boolean pinnedItem = pinned.contains(item);
                        out.add(new GridAccessibilityProvider.Cell(
                                cellId(sec, idx),
                                new android.graphics.Rect(left, rowTop,
                                        right, rowTop + cellH),
                                GridA11y.emojiDescription(item, kaomoji,
                                        pinnedItem),
                                pinnedItem));
                    }
                }
            }
            return out;
        }

        private GridAccessibilityProvider.Cell cellById(int id) {
            int[] p = decodeCellId(id);
            if (p[0] < 0 || p[0] >= sections.size()) return null;
            List<String> items = sections.get(p[0]);
            if (p[1] < 0 || p[1] >= items.size()) return null;
            int width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return null;
            int sec = p[0], idx = p[1];
            int secTop = tops[sec] - scrollY;
            int perRow = perRow(sec);
            int cellH = cellH(sec);
            int row = idx / perRow, col = idx % perRow;
            int rowTop = secTop + headerH(sec) + row * cellH;
            if (!GridA11y.visibleInViewport(rowTop, cellH, height)) {
                return null;
            }
            float cellW = (width - dp(8)) / (float) perRow;
            int left = (int) (dp(4) + col * cellW);
            int right = (int) (dp(4) + (col + 1) * cellW);
            String item = items.get(idx);
            boolean pinnedItem = pinned.contains(item);
            return new GridAccessibilityProvider.Cell(
                    cellId(sec, idx),
                    new android.graphics.Rect(left, rowTop, right,
                            rowTop + cellH),
                    GridA11y.emojiDescription(item, isKaomoji(sec),
                            pinnedItem),
                    pinnedItem);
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
     * 符号自绘网格(0.0.59):六大段连续滚动,固定 8 列、格高 40dp、
     * 段头 17dp。只画可见行、按坐标命中触摸,打开/切排序/长按固定
     * 只换数据列表不重建 View——旧版每次打开逐符号建 FrameLayout+
     * TextView(上百个)挂在 ScrollView 里,主线程卡一会儿。
     * 点符号上屏留在面板可连发;长按固定/取消(蓝点标记);分类
     * 滚动高亮跟随,点分类平滑定位。
     */
    class SymbolGridView extends View {

        private List<String> titles = new ArrayList<>();
        private List<List<String>> sections = new ArrayList<>();
        private int[] tops = new int[0];   // 每段 top(px)
        private int totalH;
        private int scrollY;
        private int curCat = -1;
        private java.util.function.Consumer<String> onPick;
        private java.util.function.Consumer<String> onLongPick;
        private java.util.function.IntConsumer onCatChanged;
        private java.util.Set<String> pinned = new java.util.HashSet<>();
        private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private GridAccessibilityProvider a11yProvider;
        private final float singlePx;   // 单字符像素字号(19sp)
        private final float multiPx;    // 多字符像素字号(14sp)
        private final Paint.FontMetrics fmSingle;
        private final Paint.FontMetrics fmMulti;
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

        SymbolGridView() {
            super(ImeService.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            float scaled = getResources().getDisplayMetrics().scaledDensity;
            headerPaint.setTextSize(11 * scaled);
            headerPaint.setColor(MUTED);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(INK);
            singlePx = 19 * scaled;
            multiPx = 14 * scaled;
            textPaint.setTextSize(singlePx);
            fmSingle = textPaint.getFontMetrics();
            textPaint.setTextSize(multiPx);
            fmMulti = textPaint.getFontMetrics();
            textPaint.setTextSize(singlePx);
            pressPaint.setColor(TINT);
            pinPaint.setColor(BLUE);
            setWillNotDraw(false);
        }

        void setOnPick(java.util.function.Consumer<String> p) { onPick = p; }
        void setOnLongPick(java.util.function.Consumer<String> p) {
            onLongPick = p;
        }
        void setPinned(java.util.Set<String> pins) {
            pinned = pins == null ? new java.util.HashSet<>() : pins;
            invalidate();
        }
        void setOnCatChanged(java.util.function.IntConsumer c) {
            onCatChanged = c;
        }

        private int headerH() { return dp(17); }
        private int cellH() { return dp(40); }
        private int perRow() { return 8; }

        @Override
        public android.view.accessibility.AccessibilityNodeProvider
                getAccessibilityNodeProvider() {
            if (a11yProvider == null) {
                a11yProvider = new GridAccessibilityProvider(
                        new GridAccessibilityProvider.Host() {
                            @Override public View hostView() {
                                return SymbolGridView.this;
                            }
                            @Override public List<GridAccessibilityProvider.Cell>
                                    visibleCells() {
                                return collectVisibleCells();
                            }
                            @Override public GridAccessibilityProvider.Cell
                                    findCell(int id) {
                                return cellById(id);
                            }
                            @Override public void clickCell(int id) {
                                String item = itemById(id);
                                if (item != null && onPick != null) {
                                    onPick.accept(item);
                                }
                            }
                            @Override public void longClickCell(int id) {
                                String item = itemById(id);
                                if (item != null && onLongPick != null) {
                                    onLongPick.accept(item);
                                }
                            }
                        });
            }
            return a11yProvider;
        }

        private static int cellId(int sec, int idx) {
            return (sec << 16) | ((idx + 1) & 0xFFFF);
        }

        private static int[] decodeCellId(int id) {
            int raw = id - 1;
            return new int[]{raw >> 16, raw & 0xFFFF};
        }

        private String itemById(int id) {
            int[] p = decodeCellId(id);
            if (p[0] < 0 || p[0] >= sections.size()) return null;
            List<String> items = sections.get(p[0]);
            if (p[1] < 0 || p[1] >= items.size()) return null;
            return items.get(p[1]);
        }

        private java.util.List<GridAccessibilityProvider.Cell>
                collectVisibleCells() {
            List<GridAccessibilityProvider.Cell> out = new ArrayList<>();
            int width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return out;
            int cellH = cellH();
            int perRow = perRow();
            float cellW = (width - dp(8)) / (float) perRow;
            for (int sec = 0; sec < sections.size(); sec++) {
                int secTop = tops[sec] - scrollY;
                int secH = sectionHeight(sec);
                if (secTop + secH < 0 || secTop > height) continue;
                List<String> items = sections.get(sec);
                int rows = (items.size() + perRow - 1) / perRow;
                for (int row = 0; row < rows; row++) {
                    int rowTop = secTop + headerH() + row * cellH;
                    if (!GridA11y.visibleInViewport(rowTop, cellH, height)) {
                        continue;
                    }
                    for (int col = 0; col < perRow; col++) {
                        int idx = row * perRow + col;
                        if (idx >= items.size()) break;
                        int left = (int) (dp(4) + col * cellW);
                        int right = (int) (dp(4) + (col + 1) * cellW);
                        String item = items.get(idx);
                        boolean pinnedItem = pinned.contains(item);
                        out.add(new GridAccessibilityProvider.Cell(
                                cellId(sec, idx),
                                new android.graphics.Rect(left, rowTop,
                                        right, rowTop + cellH),
                                GridA11y.symbolDescription(item, pinnedItem),
                                pinnedItem));
                    }
                }
            }
            return out;
        }

        private GridAccessibilityProvider.Cell cellById(int id) {
            int[] p = decodeCellId(id);
            if (p[0] < 0 || p[0] >= sections.size()) return null;
            List<String> items = sections.get(p[0]);
            if (p[1] < 0 || p[1] >= items.size()) return null;
            int width = getWidth(), height = getHeight();
            if (width <= 0 || height <= 0) return null;
            int sec = p[0], idx = p[1];
            int secTop = tops[sec] - scrollY;
            int cellH = cellH();
            int perRow = perRow();
            int row = idx / perRow, col = idx % perRow;
            int rowTop = secTop + headerH() + row * cellH;
            if (!GridA11y.visibleInViewport(rowTop, cellH, height)) {
                return null;
            }
            float cellW = (width - dp(8)) / (float) perRow;
            int left = (int) (dp(4) + col * cellW);
            int right = (int) (dp(4) + (col + 1) * cellW);
            String item = items.get(idx);
            boolean pinnedItem = pinned.contains(item);
            return new GridAccessibilityProvider.Cell(
                    cellId(sec, idx),
                    new android.graphics.Rect(left, rowTop, right,
                            rowTop + cellH),
                    GridA11y.symbolDescription(item, pinnedItem),
                    pinnedItem);
        }

        private int sectionHeight(int sec) {
            int rows = (sections.get(sec).size() + perRow() - 1) / perRow();
            return headerH() + rows * cellH();
        }

        void setSections(List<String> titles, List<List<String>> sections) {
            this.titles = titles;
            this.sections = sections;
            tops = new int[titles.size()];
            int top = dp(2);
            for (int sec = 0; sec < titles.size(); sec++) {
                tops[sec] = top;
                top += sectionHeight(sec);
            }
            totalH = top + dp(58); // 底部留白避悬浮退格
            scrollY = clampScroll(scrollY);
            curCat = -1;
            notifyCat();
            invalidate();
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
            if (cat < 0 || cat >= tops.length) return;
            int target = clampScroll(tops[cat]);
            scroller.startScroll(0, scrollY, 0, target - scrollY, 260);
            postInvalidateOnAnimation();
        }

        private void notifyCat() {
            if (onCatChanged == null || tops.length == 0) return;
            int cat = 0;
            for (int i = 0; i < tops.length; i++) {
                if (scrollY + dp(10) >= tops[i]) cat = i;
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

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int width = getWidth(), height = getHeight();
            int cellH = cellH();
            int perRow = perRow();
            float cellW = (width - dp(8)) / (float) perRow;
            Paint.FontMetrics hfm = headerPaint.getFontMetrics();
            for (int sec = 0; sec < sections.size(); sec++) {
                int secTop = tops[sec] - scrollY;
                int secH = sectionHeight(sec);
                if (secTop + secH < 0 || secTop > height) continue;
                float hBase = secTop + headerH() / 2f
                        - (hfm.ascent + hfm.descent) / 2f;
                canvas.drawText(titles.get(sec), dp(12), hBase, headerPaint);
                List<String> items = sections.get(sec);
                int rows = (items.size() + perRow - 1) / perRow;
                for (int row = 0; row < rows; row++) {
                    int rowTop = secTop + headerH() + row * cellH;
                    if (rowTop + cellH < 0 || rowTop > height) continue;
                    for (int col = 0; col < perRow; col++) {
                        int idx = row * perRow + col;
                        if (idx >= items.size()) break;
                        float left = dp(4) + col * cellW;
                        if (sec == pressedSec && idx == pressedIdx) {
                            RectF r = new RectF(left, rowTop,
                                    left + cellW, rowTop + cellH);
                            canvas.drawRoundRect(r, dp(10), dp(10),
                                    pressPaint);
                        }
                        String sym = items.get(idx);
                        boolean multi = sym.length() > 1;
                        textPaint.setTextSize(multi ? multiPx : singlePx);
                        Paint.FontMetrics tfm = multi ? fmMulti : fmSingle;
                        canvas.drawText(sym, left + cellW / 2f,
                                rowTop + cellH / 2f
                                        - (tfm.ascent + tfm.descent) / 2f,
                                textPaint);
                        if (pinned.contains(sym)) {
                            canvas.drawCircle(left + cellW - dp(6.5f),
                                    rowTop + dp(6.5f), dp(2.5f), pinPaint);
                        }
                    }
                }
            }
        }

        /** 坐标 -> {段, 下标},没命中返回 null。 */
        private int[] cellAt(float x, float y) {
            int contentY = (int) y + scrollY;
            float cellW = (getWidth() - dp(8)) / (float) perRow();
            for (int sec = 0; sec < sections.size(); sec++) {
                int top = tops[sec];
                if (contentY < top || contentY >= top + sectionHeight(sec)) {
                    continue;
                }
                int relY = contentY - top - headerH();
                if (relY < 0) return null;
                int row = relY / cellH();
                int col = (int) ((x - dp(4)) / cellW);
                if (col < 0 || col >= perRow()) return null;
                int idx = row * perRow() + col;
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
            return alert ? Theme.mix(DANGER, KEY_FACE, 0.88) : KEY_FACE;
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
            paint.setColor(SHADOW);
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
            paint.setColor(alert ? Theme.mix(DANGER, KEY_FACE, 0.55) : FUNC_PRESSED);
            canvas.drawPath(outline, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(alert ? DANGER : BLUE_DEEP);
            paint.setTextSize(dp(15));
            Paint.FontMetrics fm = paint.getFontMetrics();
            float titleY = level >= 0 ? dp(21) : (body.height() / 2f);
            canvas.drawText(title, w / 2f,
                    titleY - (fm.ascent + fm.descent) / 2f, paint);
            if (level >= 0) {
                drawLevelBar(canvas, w / 2f, dp(38), dp(120), level, alert);
            }
            if (hint != null && !hint.isEmpty()) {
                paint.setColor(alert ? DANGER : MUTED);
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
        boolean recordAlert; // 空格录音取消区:波形变红(只录音中)
        boolean warmAlert;   // 空格波形变红:模型还没预热好(只未录音)
        int bubbleColor; // 气泡可见时衍生到空格的底色,0=无气泡恢复白键
        boolean accent; // 动作键(换行):蓝底白字
        boolean space;  // 空格:白底胶囊
        int icon = ICON_NONE;
        boolean langChinese; // 中英键当前中文(蓝字)
        boolean longPressVoice; // 空格键:长按约300ms开始录音(gesture 3),松手识别(4),上滑取消(5/6/7)
        boolean longPressLang;  // 中英键:长按临时翻转符号语言(3),松手/取消恢复(4/5),点按仍切中英(0)
        String subZh;   // 上滑符号中英两套(原地换语言不重建键)
        String subEn;
        String subDown = ""; // 数字键下滑符号
        String subDownZh;
        String subDownEn;
        String labelZh; // 主键面中英两套(逗号/句号)
        String labelEn;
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
        // 键面每帧重绘:矩形/图标路径/字高只建一次,onDraw 里 reset 复用
        private final RectF keyRect = new RectF();
        private final RectF shadowRect = new RectF();
        private final Path keyPath = new Path();
        private final Paint.FontMetrics keyFm = new Paint.FontMetrics();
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

        /** 懒加载 Doro 提供的表情图标(256×256 透明底);失败返回 null 走文字兜底。 */
        private Bitmap emojiBitmap() {
            if (!emojiIconTried) {
                emojiIconTried = true;
                try {
                    int id = getResources().getIdentifier(
                            "emoji_icon", "drawable", getPackageName());
                    if (id != 0) {
                        emojiIconBitmap = BitmapFactory.decodeResource(
                                getResources(), id);
                    }
                } catch (Throwable t) {
                    emojiIconBitmap = null;
                }
            }
            return emojiIconBitmap;
        }

        /** 原地切符号语言:中英长按期间所有符号键换另一套,松手换回。 */
        void applySymbolLanguage(boolean symZh) {
            if (labelZh != null) label = symZh ? labelZh : labelEn;
            if (subZh != null) sub = symZh ? subZh : subEn;
            if (subDownZh != null) {
                subDown = symZh ? subDownZh : subDownEn;
            }
            invalidate();
        }

        void setOnKey(OnKey onKey) {
            this.onKey = onKey;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float inset = pressed ? dp(1.2f) : dp(0.5f);
            float r = space ? getHeight() / 2f
                    : (KEY_SHAPE == Theme.SHAPE_CAPSULE
                    ? getHeight() / 2f : dp(KEY_RADIUS));
            RectF rect = keyRect;
            rect.set(inset, inset, getWidth() - inset,
                    getHeight() - inset - (pressed ? 0 : dp(1)));
            // 极轻底影:键面浮起感,不描边(主题/材质包可调)
            if (!pressed && THEME_SHADOW) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(SHADOW);
                float lift = KEY_LAYER == Theme.LAYER_RAISED
                        ? dp(1.8f) : (KEY_LAYER == Theme.LAYER_INSET
                        ? dp(0.8f) : dp(1.2f));
                shadowRect.set(rect.left, rect.top + lift,
                        rect.right, rect.bottom + lift);
                canvas.drawRoundRect(shadowRect, r, r, paint);
            }
            int fill;
            if (accent) fill = pressed ? BLUE_DEEP : BLUE;
            // 气泡可见时空格同气泡底色(液桥一体),盖过按下反馈;
            // 无气泡恢复白键,普通点按才给按下反馈
            else if (space) fill = bubbleColor != 0 ? bubbleColor
                    : ((pressed && !active) ? KEY_PRESSED : KEY_FACE);
            else if (active) fill = pressed ? FUNC_PRESSED
                    : (special ? FUNC : KEY_FACE); // 选中无底色(S2),靠蓝字+下划线
            else if (pressed) fill = special ? FUNC_PRESSED : KEY_PRESSED;
            else fill = special ? FUNC : KEY_FACE;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            float keyLift = KEY_LAYER == Theme.LAYER_RAISED ? -0.05f
                    : (KEY_LAYER == Theme.LAYER_INSET ? -0.04f : 0f);
            if (KEY_LAYER == Theme.LAYER_RAISED && !pressed
                    && fill == KEY_FACE) {
                // 键面微凸:上亮下暗的轻渐变(默认材质 FLAT 不走)
                paint.setShader(new android.graphics.LinearGradient(
                        0, rect.top, 0, rect.bottom,
                        Theme.shift(fill, 0.10f),
                        Theme.shift(fill, -0.05f),
                        android.graphics.Shader.TileMode.CLAMP));
            } else {
                paint.setColor(keyLift != 0f && fill == KEY_FACE
                        ? Theme.shift(fill, keyLift) : fill);
            }
            canvas.drawRoundRect(rect, r, r, paint);
            paint.setShader(null);
            // 材质纹理/光泽:叠在键面填充上,默认材质 NONE 无变化
            if (KEY_TEXTURE != Theme.TEXTURE_NONE) {
                MaterialTexture.draw(canvas, rect, r, KEY_TEXTURE,
                        getResources().getDisplayMetrics().density,
                        MUTED, ON_PRIMARY);
            }
            if (KEY_LAYER == Theme.LAYER_INSET && fill == KEY_FACE) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, dp(0.7f)));
                paint.setColor(Theme.mix(LINE, 0xFF000000, 0.15f));
                canvas.drawRoundRect(rect, r, r, paint);
            }
            if (KEY_MATERIAL != Theme.MATERIAL_DEFAULT && THEME_OUTLINE) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, dp(0.8f)));
                paint.setColor(LINE);
                canvas.drawRoundRect(rect, r, r, paint);
            }
            paint.setStyle(Paint.Style.FILL);

            paint.setTextAlign(Paint.Align.CENTER);
            if (label.isEmpty()) {
                // 空格键:豆包截图中央波形(自绘竖条,不靠字形);
                // 录音状态在上方气泡里,键面不重复显示文字
                paint.setColor(recordAlert || warmAlert ? DANGER : MUTED);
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
            boolean hasSubDown = subDown != null && !subDown.isEmpty();
            if (!sub.isEmpty()) {
                paint.setTextSize(dp(8.5f));
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setColor(gesture == 1 ? BLUE : INK); // 小符号与字母同色
                canvas.drawText(sub, dp(6),
                        hasSubDown ? dp(12) : dp(13), paint);
                if (hasSubDown) {
                    // 数字键三区:左上是上滑符号、正中数字、右下是下滑符号
                    paint.setTextAlign(Paint.Align.RIGHT);
                    paint.setColor(gesture == 2 ? BLUE : INK);
                    canvas.drawText(subDown, getWidth() - dp(6),
                            getHeight() - dp(5), paint);
                }
                paint.setTextAlign(Paint.Align.CENTER);
            }
            String mainText = label;
            boolean letter = label.length() == 1 && Character.isLetter(label.charAt(0));
            // 键面大小写与豆包截图一致:未锁定小写,Shift 锁定才大写
            paint.setColor(accent ? ON_PRIMARY
                    : (active ? BLUE_DEEP : (gesture != 0 ? BLUE : INK)));
            paint.setTextSize(dp(labelTextSize > 0 ? labelTextSize
                    : (letter ? 18 : (special ? 13 : 16))));
            paint.getFontMetrics(keyFm);
            float y = getHeight() / 2f - (keyFm.ascent + keyFm.descent) / 2f
                    + ((sub.isEmpty() || hasSubDown) ? 0 : dp(2.5f))
                    - dp(labelShiftUpDp);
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
            Path path = keyPath;
            path.reset();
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
            } else if (icon == ICON_EMOJI) { // 表情:用 Doro 提供的蓝白图标,不自绘
                Bitmap bmp = emojiBitmap();
                if (bmp != null) {
                    float size = dp(25);
                    float left = cx - size / 2f, top = cy - size / 2f;
                    RectF dst = new RectF(left, top, left + size, top + size);
                    // 深色键面蓝线对比不足:先垫白色圆底保证图标清楚
                    if (Theme.luminance(KEY_FACE) < 0.35) {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(0xFFFFFFFF);
                        canvas.drawCircle(cx, cy, size * 0.46f, paint);
                    }
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawBitmap(bmp, null, dst, paint);
                } else {
                    // 资源缺失兜底:退回文字「表情」,不画自绘假图标
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(color);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(dp(15f));
                    paint.getFontMetrics(keyFm);
                    canvas.drawText(label, cx,
                            cy - (keyFm.ascent + keyFm.descent) / 2f, paint);
                }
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
                    // 0.0.75 中英键按下即切:不等松手/长按计时,ACTION_DOWN 立刻通知
                    if (longPressLang && onKey != null) onKey.onKey(label, 8);
                    if (repeat && onKey != null) {
                        onKey.onKey(label, 0);
                        handler.postDelayed(repeater, 400);
                    }
                    if (longPressVoice || longPressLang) {
                        handler.postDelayed(longTimer, setLongPressMs);
                    }
                    if (clearSwipe) handler.postDelayed(clearCheck, setLongPressMs);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lastY = event.getY();
                    lastX = event.getX();
                    if (clearSwipe && !clearFired) checkClearSwipe();
                    if (longFired) {
                        if (longPressVoice) {
                            // 录音中上滑超过 40dp 判定取消,滑回恢复
                            boolean armed = lastY < voiceBaseY - dp(40);
                            if (armed != cancelArmed) {
                                cancelArmed = armed;
                                if (onKey != null) {
                                    onKey.onKey(label, armed ? 6 : 7);
                                }
                            }
                        }
                    } else if (!repeat) {
                        float dy = event.getY() - downY;
                        float dx = event.getX() - downX;
                        float density = getResources()
                                .getDisplayMetrics().density;
                        // 左右滑移光标:横向占优且上下滑手势未先触发
                        // 才接管(不抢上滑符号/下滑大写,不误触打字);
                        // 接管后取消空格长按语音计时,滑多少移多少格
                        // 空格键门槛抬到 36dp:按住等长按语音时拇指
                        // 漂移 20dp 就接管横滑并取消长按计时,是
                        // 「长按没反应」的一条真路径;真想滑光标
                        // 多滑一点照样触发
                        if (!cursorSwipe && gesture == 0
                                && CompositionEdit.swipeDominant(
                                        dx / density, dy / density,
                                        longPressVoice ? 36f
                                                : CompositionEdit
                                                        .SWIPE_THRESHOLD_DP)) {
                            cursorSwipe = true;
                            handler.removeCallbacks(longTimer);
                            // 横滑接管光标=取消中英键本次按下,临时/按下即切都回退
                            if (longPressLang && onKey != null) {
                                onKey.onKey(label, 5);
                            }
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
                                // 中英键上下滑不取符号/大写,立即取消并回退语言
                                if (longPressLang && g != 0 && onKey != null) {
                                    onKey.onKey(label, 5);
                                }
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
                        if (onKey != null) onKey.onKey(label, cancelArmed ? 5 : 4);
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
                    if (longFired && onKey != null) onKey.onKey(label, 5);
                    else if (longPressLang && onKey != null) onKey.onKey(label, 5);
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
            // 每键都会刷图标:值没变不重绘
            if (this.type == type) return;
            this.type = type;
            invalidate();
        }

        void setColor(int color) {
            if (this.color == color) return;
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
