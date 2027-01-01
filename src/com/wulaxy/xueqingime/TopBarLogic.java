package com.wulaxy.xueqingime;

/**
 * 顶栏与高度的纯逻辑:右上角 ∧○∨ 点击回到默认高度、
 * 拖动跟手连续高度、各页面默认高度真统一(固定高
 * body 容器,栏显示挤压键盘区)、空闲混排。左侧四键 2 列×2 行
 * (编辑/剪贴板、繁简/译;表情与符号在底行,设置进四宫格),中间第一行智能候选、第二行
 * 精准音候选且两行首词贴左分割线左对齐,最右上 ∧○∨ 把手、
 * 下展开按钮。不依赖 Android。
 */
public final class TopBarLogic {
    private TopBarLogic() {}

    // ---------- ∧○∨ 拖动跟手(0.0.20) ----------
    // 按住上下拖,高度实时跟随手指位移,松手停在拖到的高度;
    // 小位移算点击(回到默认高度);拖到下限也只停住不关闭。
    /** 点击判定:最大位移小于它算点击。 */
    public static final float HANDLE_TAP_MAX_DP = 10f;

    public static boolean isHandleTap(float maxAbsDyDp) {
        return maxAbsDyDp < HANDLE_TAP_MAX_DP;
    }

    /** 拖动下限:默认高度的 0.8(允许拖矮一点)。 */
    public static float minBodyDp(float defaultDp) {
        return defaultDp * 0.8f;
    }

    /** 拖动上限:总高不超过屏幕 70%(扣顶栏/分割线/底部边距)。 */
    public static float maxBodyDp(float defaultDp, float screenDp) {
        float cap = screenDp * 0.7f - TOPBAR_DP - 1 - BOTTOM_PAD_DP;
        return Math.max(defaultDp, cap);
    }

    /** 拖动中目标高度:起始高 - 手指位移(下正),钳制上下限。 */
    public static float dragBodyDp(float startDp, float dyDp,
                                   float minDp, float maxDp) {
        float t = startDp - dyDp;
        return Math.max(minDp, Math.min(maxDp, t));
    }

    // ---------- 手势意图:快甩关闭 vs 调整高度(0.0.24) ----------
    // 小宝原话:快甩是很短暂的一下甩动、没有停留;调整稍微长
    // 一点、也可能稍微短暂、但有停留动作。判定核心=时长+停留:
    // 按下后极短时间内快速下移松手、无停留(末段速度不衰减)
    // =快甩关闭;只要有停留(停住/速度衰减/总时长较长)=调整,
    // 哪怕位移短、速度曾经快也不关闭。阈值都是常量,真机好调。
    /** 快甩最长总时长 ms:超过这个时长一律算调整。 */
    public static final long HANDLE_FLING_MAX_DURATION_MS = 180;
    /** 快甩最小下移距离 dp,防原地抖动误关。 */
    public static final float HANDLE_FLING_MIN_DY_DP = 36f;
    /** 快甩末段速度下限 dp/秒:松手时还在往下甩、没衰减停住。 */
    public static final float HANDLE_FLING_END_VELOCITY_DP_PER_SEC = 300f;
    /** 停留判定:移动后手指近乎停住达到这个时长就算有停留。 */
    public static final long HANDLE_DWELL_MS = 50;
    /** 接近关闭提示:时长内下移够远且速度够快就变色预警。 */
    public static final float HANDLE_CLOSE_WARN_DP_PER_SEC = 500f;

    public static final int HANDLE_INTENT_TAP = 0;
    public static final int HANDLE_INTENT_RESIZE = 1;
    public static final int HANDLE_INTENT_CLOSE_FLING = 2;

    /**
     * 松手意图判定:小位移=点击回默认高;短暂甩动无停留=关闭(唯一
     * 关闭手势);其余一律调整高度停住,拖过下限也只停最低高度。
     * durationMs=按下到松手总时长,dwellMs=移动后最长停留
     * (handleDwellMs),endVelocityDpPerSec=末段下行速度(下正)。
     */
    public static int decideHandleRelease(float maxAbsDyDp, float dyDp,
                                          long durationMs, long dwellMs,
                                          float endVelocityDpPerSec) {
        if (isHandleTap(maxAbsDyDp)) return HANDLE_INTENT_TAP;
        if (dyDp >= HANDLE_FLING_MIN_DY_DP
                && durationMs <= HANDLE_FLING_MAX_DURATION_MS
                && dwellMs < HANDLE_DWELL_MS
                && endVelocityDpPerSec
                        >= HANDLE_FLING_END_VELOCITY_DP_PER_SEC) {
            return HANDLE_INTENT_CLOSE_FLING;
        }
        return HANDLE_INTENT_RESIZE;
    }

    /**
     * 拖动中是否接近关闭判定(把手变色+提示松手关闭):还在快甩
     * 时长内、下移够远、速度够快、无停留才预警;一旦超时或停留,
     * 意图已是调整,预警熄灭,慢拖到最低不预警不关闭。
     */
    public static boolean nearHandleCloseZone(float dyDp, long elapsedMs,
                                              long dwellMs,
                                              float velocityDpPerSec) {
        return elapsedMs <= HANDLE_FLING_MAX_DURATION_MS
                && dyDp >= HANDLE_FLING_MIN_DY_DP * 0.7f
                && dwellMs < HANDLE_DWELL_MS
                && velocityDpPerSec >= HANDLE_CLOSE_WARN_DP_PER_SEC;
    }

    /**
     * 停留时长 ms:手指开始移动(位移超 10dp)之后,最长一段
     * 近乎停住(位移范围 ≤3dp)的时间。按下后先停一会儿再甩
     * 不算停留;快拖后停住松手、短拖中途停一下都算停留=调整。
     * timesMs/yDp 为整段手势采样(含按下与松手点),下行 y 增大。
     */
    public static long handleDwellMs(long[] timesMs, float[] yDp) {
        if (timesMs == null || yDp == null || timesMs.length < 2) return 0;
        int start = -1;
        for (int i = 0; i < yDp.length; i++) {
            if (Math.abs(yDp[i]) > HANDLE_TAP_MAX_DP) { start = i; break; }
        }
        if (start < 0) return 0;
        long best = 0;
        for (int i = start; i < yDp.length; i++) {
            float lo = yDp[i], hi = yDp[i];
            for (int j = i + 1; j < yDp.length; j++) {
                lo = Math.min(lo, yDp[j]);
                hi = Math.max(hi, yDp[j]);
                if (hi - lo > 3f) break;
                best = Math.max(best, timesMs[j] - timesMs[i]);
            }
        }
        return best;
    }

    /**
     * 近窗口速度 dp/秒:取窗口内最早样本到当前点;样本不足、
     * 时间太短或最后样本离现在太久(拖住停住再松手)都返回 0,
     * 避免慢拖停住被误判快甩。timesMs/yDp 等长,下行 y 增大。
     */
    public static float recentVelocityDpPerSec(long[] timesMs, float[] yDp,
                                               long nowMs, long windowMs) {
        if (timesMs == null || yDp == null || timesMs.length < 2) return 0;
        int last = timesMs.length - 1;
        if (nowMs - timesMs[last] > windowMs) return 0;
        int first = last;
        while (first > 0 && nowMs - timesMs[first - 1] <= windowMs) first--;
        long dt = timesMs[last] - timesMs[first];
        if (dt < 16) return 0;
        return (yDp[last] - yDp[first]) * 1000f / dt;
    }

    // ---------- 状态栈:点击返回上一次状态 ----------
    public static final int PANEL_NONE = 0;
    public static final int PANEL_FUNC = 1;
    public static final int PANEL_EDIT = 2;
    public static final int PANEL_EMOJI = 3;
    public static final int PANEL_CLIPBOARD = 4;
    public static final int PANEL_CANDIDATES = 5;
    public static final int PANEL_SYMBOLS = 6;

    /** 一次状态快照:板块 + 高度 + 翻译/表情搜索子状态。 */
    public static final class Snapshot {
        public final int panel;
        public final float bodyDp;
        public final boolean translate;
        public final String translateSource;
        public final int translatePair;
        public final boolean translateDirLocked;
        /** 双行翻译槽位:上/下语言下标(中0英1日2韩3)+当前输入行。 */
        public final int translateTopLang;
        public final int translateBottomLang;
        public final int translateInputRow;
        public final boolean emojiSearch;
        public final String emojiQuery;
        /** 四宫格上下文:true=剪贴板态(只同步三行),false=通用功能。 */
        public final boolean funcClipboard;

        public Snapshot(int panel, float bodyDp, boolean translate,
                        String translateSource, int translatePair,
                        boolean translateDirLocked,
                        boolean emojiSearch, String emojiQuery) {
            this(panel, bodyDp, translate, translateSource, translatePair,
                    translateDirLocked,
                    pairTopLang(translatePair), pairBottomLang(translatePair),
                    0, emojiSearch, emojiQuery);
        }

        public Snapshot(int panel, float bodyDp, boolean translate,
                        String translateSource, int translatePair,
                        boolean translateDirLocked,
                        int translateTopLang, int translateBottomLang,
                        int translateInputRow,
                        boolean emojiSearch, String emojiQuery) {
            this(panel, bodyDp, translate, translateSource, translatePair,
                    translateDirLocked, translateTopLang,
                    translateBottomLang, translateInputRow,
                    emojiSearch, emojiQuery, false);
        }

        public Snapshot(int panel, float bodyDp, boolean translate,
                        String translateSource, int translatePair,
                        boolean translateDirLocked,
                        int translateTopLang, int translateBottomLang,
                        int translateInputRow,
                        boolean emojiSearch, String emojiQuery,
                        boolean funcClipboard) {
            this.panel = panel;
            this.bodyDp = bodyDp;
            this.translate = translate;
            this.translateSource = translateSource == null
                    ? "" : translateSource;
            this.translatePair = translatePair;
            this.translateDirLocked = translateDirLocked;
            this.translateTopLang = translateTopLang;
            this.translateBottomLang = translateBottomLang;
            this.translateInputRow = translateInputRow;
            this.emojiSearch = emojiSearch;
            this.emojiQuery = emojiQuery == null ? "" : emojiQuery;
            this.funcClipboard = funcClipboard;
        }

        private static int pairTopLang(int pair) {
            int[] t = {0, 1, 0, 2, 0, 3};
            return t[((pair % 6) + 6) % 6];
        }

        private static int pairBottomLang(int pair) {
            int[] b = {1, 0, 2, 0, 3, 0};
            return b[((pair % 6) + 6) % 6];
        }

        public boolean sameState(Snapshot o) {
            return o != null && panel == o.panel
                    && Math.abs(bodyDp - o.bodyDp) < 0.5f
                    && translate == o.translate
                    && translateSource.equals(o.translateSource)
                    && translatePair == o.translatePair
                    && translateDirLocked == o.translateDirLocked
                    && translateTopLang == o.translateTopLang
                    && translateBottomLang == o.translateBottomLang
                    && translateInputRow == o.translateInputRow
                    && emojiSearch == o.emojiSearch
                    && emojiQuery.equals(o.emojiQuery)
                    && funcClipboard == o.funcClipboard;
        }
    }

    /** 返回栈:导航前压入当前状态,返回键弹一步;栈空返回收起。 */
    public static final class NavStack {
        private final java.util.ArrayDeque<Snapshot> stack =
                new java.util.ArrayDeque<>();

        public void push(Snapshot s) {
            if (s == null) return;
            Snapshot top = stack.peek();
            if (top != null && top.sameState(s)) return; // 同状态不重复压
            stack.push(s);
            while (stack.size() > 32) stack.removeLast();
        }

        public Snapshot pop() { return stack.poll(); }
        public int size() { return stack.size(); }
        public void clear() { stack.clear(); }
    }

    // ---------- 高度真统一(0.0.20 逐页审计) ----------
    // 旧版不一致来源:表情搜索栏 42 + 结果区 111 直接加在键盘区
    // 上方没扣(搜索页高 153dp);翻译栏曾占 body 42 挤压键盘区,
    // 0.0.28 翻译栏整排删除,复用顶栏两行,不再占 body。
    // 新结构:顶栏 81 + 分割线 1 + 固定高 body + 底部边距,body 内
    // 结果区显示时挤压键盘区(stack 权重填剩余,搜索框在顶栏),
    // 总高构造上恒定,逐页像素一致。
    public static final int TOPBAR_DP = 81;
    public static final int BOTTOM_PAD_DP = 16;
    public static final int SEARCH_BAR_DP = 0; // 搜索框融入顶栏,不占 body
    /** 表情搜索结果区占 body 剩余高的比例,其余给键盘。 */
    public static final float SEARCH_RESULTS_RATIO = 0.35f;

    public static final int PAGE_KEYBOARD = 0;
    public static final int PAGE_FUNC = 1;
    public static final int PAGE_EDIT = 2;
    public static final int PAGE_EMOJI = 3;
    public static final int PAGE_CLIPBOARD = 4;
    public static final int PAGE_CANDIDATES = 5;
    public static final int PAGE_TRANSLATE = 6;
    public static final int PAGE_EMOJI_SEARCH = 7;
    public static final int PAGE_RECORDING = 8;
    public static final int PAGE_SYMBOLS = 9;
    public static final int PAGE_COUNT = 10;

    /** 键盘区/面板区(body)默认高 dp:各页面共用这一个数。 */
    public static int panelHeightDp(int heightIdx) {
        return 4 * ImeSettings.keyHeightDp(heightIdx) + 27;
    }

    // ---------- 横屏适配 ----------
    // 竖屏默认总高 317dp(顶栏81+body219+边距)放到横屏
    // (屏高约 360-430dp)占屏 75-88%,应用只剩一条缝,看着
    // 就像没被当输入法、直接盖在应用上。横屏默认总高封顶
    // 屏高 68%:366dp 屏总高约 249dp(body 约 151,每行键
    // 约 36dp,横屏键宽不怕矮),应用还露三成;拖动上限仍
    // 70%,想再高自己拖。竖屏/方形屏不变。
    public static final float LANDSCAPE_MAX_TOTAL_RATIO = 0.68f;
    /** 横屏 body 下限:屏再矮也不把键压没(总高约 218dp)。 */
    public static final float LANDSCAPE_MIN_BODY_DP = 120f;

    public static boolean isLandscape(float screenWDp, float screenHDp) {
        return screenWDp > screenHDp && screenHDp > 0;
    }

    /**
     * 默认 body 高:竖屏用设置档位原值;横屏按屏高封顶,
     * 高度档位在封顶内仍生效(特高档横屏也只到封顶)。
     */
    public static float defaultBodyDp(int heightIdx,
                                      float screenWDp, float screenHDp) {
        float portrait = panelHeightDp(heightIdx);
        if (!isLandscape(screenWDp, screenHDp)) return portrait;
        float cap = screenHDp * LANDSCAPE_MAX_TOTAL_RATIO
                - TOPBAR_DP - 1 - BOTTOM_PAD_DP;
        return Math.max(LANDSCAPE_MIN_BODY_DP,
                Math.min(portrait, cap));
    }

    /**
     * 应用内容开关(四宫格「应用内容」):用户可选三种——
     * 自动=竖屏抬高/横屏遮盖,抬高=横竖屏都让位不遮盖,
     * 遮盖=横屏遮盖、竖屏明确显示实际为抬高(不静默无效)。
     * 遮盖=横屏进 fullscreen extract,输入法窗口铺满全屏、
     * 顶部塞抽取编辑框,应用不被上移。悬浮键盘开着时恒不算
     * 遮盖——悬浮本就是小窗盖在应用上,再铺满全屏就自相矛盾。
     */
    public static final int APP_AUTO = 0;
    public static final int APP_LIFT = 1;
    public static final int APP_COVER = 2;
    /** 实际效果:悬浮小窗(既不上移应用也不遮盖)。 */
    public static final int APP_FLOAT = 3;
    public static final String[] APP_CONTENT_LABELS = {"自动", "抬高", "遮盖"};
    public static final String[] APP_ACTUAL_LABELS =
            {"自动", "抬高", "遮盖", "悬浮"};

    public static int clampAppContentMode(int mode) {
        return mode < APP_AUTO || mode > APP_COVER ? APP_LIFT : mode;
    }

    /** 当前方向/悬浮状态下实际生效的应用内容策略。 */
    public static int appContentActual(int mode, boolean floating,
                                       boolean landscape) {
        if (floating) return APP_FLOAT;
        int m = clampAppContentMode(mode);
        if (m == APP_LIFT) return APP_LIFT;
        return landscape ? APP_COVER : APP_LIFT;
    }

    /** 四宫格应用内容瓷砖选中态:用户选了非自动档(抬高/遮盖)才高亮。 */
    public static boolean appContentSelected(int mode) {
        return clampAppContentMode(mode) != APP_AUTO;
    }

    /** 四宫格状态字:存的档位 · 实际效果(两者不同才并列)。 */
    public static String appContentStatus(int mode, boolean floating,
                                          boolean landscape) {
        int m = clampAppContentMode(mode);
        int actual = appContentActual(m, floating, landscape);
        String stored = APP_CONTENT_LABELS[m];
        if (actual == m) return stored;
        return stored + " · " + APP_ACTUAL_LABELS[actual];
    }

    /** 遮盖才进全屏 extract;悬浮恒不进。 */
    public static boolean useFullscreenExtract(boolean liftAppContent,
                                               boolean floating,
                                               boolean landscape) {
        return useFullscreenExtract(liftAppContent ? APP_LIFT : APP_AUTO,
                floating, landscape);
    }

    public static boolean useFullscreenExtract(int mode, boolean floating,
                                               boolean landscape) {
        return appContentActual(mode, floating, landscape) == APP_COVER;
    }

    // ---------- 悬浮键盘 ----------
    // 窗口收窄居中、离底悬空、圆角,应用在两侧/下方露出来,
    // 点窗外是应用自己的。竖屏宽 88%(412dp 屏约 363dp,键
    // 还够大),横屏宽 60% 封顶 560dp(800dp 屏约 480dp)。
    // 位置靠 ∧○∨ 把手拖动(悬浮时把手改拖位置,不再调高),
    // 点把手回默认位(居中、离底 28dp),快甩关闭不变。
    public static final float FLOAT_DEFAULT_BOTTOM_DP = 28f;

    /** 悬浮宽度档位:窄/标准/宽;标准档保持原 88%(竖)/60%(横)。 */
    public static final float[] FLOAT_WIDTH_PORTRAIT = {0.80f, 0.88f, 0.96f};
    public static final float[] FLOAT_WIDTH_LANDSCAPE = {0.50f, 0.60f, 0.70f};

    public static float floatingWidthDp(float screenWDp,
                                        float screenHDp) {
        return floatingWidthDp(screenWDp, screenHDp, 1);
    }

    public static float floatingWidthDp(float screenWDp, float screenHDp,
                                        int widthIdx) {
        if (screenWDp <= 0) return 320f;
        int i = Math.max(0, Math.min(FLOAT_WIDTH_PORTRAIT.length - 1,
                widthIdx));
        if (isLandscape(screenWDp, screenHDp)) {
            return Math.min(screenWDp * FLOAT_WIDTH_LANDSCAPE[i], 560f);
        }
        return Math.min(screenWDp * FLOAT_WIDTH_PORTRAIT[i],
                screenWDp - 24f);
    }

    /** 悬浮横向偏移钳制:窗边不许出屏(留 4dp)。 */
    public static float clampFloatXDp(float xDp, float screenWDp,
                                      float screenHDp) {
        return clampFloatXDp(xDp, screenWDp, screenHDp, 1);
    }

    public static float clampFloatXDp(float xDp, float screenWDp,
                                      float screenHDp, int widthIdx) {
        float max = Math.max(0f,
                (screenWDp - floatingWidthDp(screenWDp, screenHDp, widthIdx))
                        / 2f - 4f);
        return Math.max(-max, Math.min(max, xDp));
    }

    /** 悬浮离底钳制:不沉底下、不把顶栏顶出屏(留 8dp)。 */
    public static float clampFloatBottomDp(float bottomDp,
                                           float screenHDp,
                                           float totalHeightDp) {
        float max = Math.max(8f, screenHDp - totalHeightDp - 8f);
        return Math.max(8f, Math.min(max, bottomDp));
    }

    /** 某页 body 内固定栏占高(只有搜索栏;翻译复用顶栏占 0)。 */
    public static int pageBarDp(int page) {
        if (page == PAGE_EMOJI_SEARCH) return SEARCH_BAR_DP;
        return 0;
    }

    /** 某页表情搜索结果区高(只有搜索页有,其余 0)。 */
    public static int pageSearchResultsDp(int page, float bodyDp) {
        if (page != PAGE_EMOJI_SEARCH) return 0;
        return Math.round((bodyDp - pageBarDp(page)) * SEARCH_RESULTS_RATIO);
    }

    /** 某页键盘区(stack)实际高:body 扣掉栏与结果区。 */
    public static float pageStackDp(int page, float bodyDp) {
        return bodyDp - pageBarDp(page) - pageSearchResultsDp(page, bodyDp);
    }

    /** 输入法总高 dp:顶栏 + 分割线 + body + 底部边距,逐页一致。 */
    public static float totalHeightDp(float bodyDp) {
        return TOPBAR_DP + 1 + bodyDp + BOTTOM_PAD_DP;
    }

    // ---------- 左侧四键 2 列×2 行 ----------
    // 编辑/剪贴板、繁简/译打通顶栏两行:每键 32×40.5,比原六键
    // 27 高更好点;表情与符号入口在底行左下两键,设置齿轮
    // 去掉(设置仍在四宫格功能页)。左侧总宽仍 64dp。
    public static final int LEFT_COLS = 2;
    public static final int LEFT_ROWS = 2;
    /** 左操作键宽 dp(保持 32 防误触)。 */
    public static final int ICON_W_DP = 32;
    /** 左操作键高 dp:顶栏 81 两等分约 40(布局权重填满 81)。 */
    public static final int ICON_H_DP = TOPBAR_DP / LEFT_ROWS;
    /** 左侧四键区总宽 dp。 */
    public static final int LEFT_BLOCK_W_DP = LEFT_COLS * ICON_W_DP;
    /** 顶栏左右边距 dp(每侧)。 */
    public static final int TOPBAR_SIDE_PAD_DP = 2;
    /** 最右按钮宽:第一行 ∧○∨ 把手 / 第二行展开按钮。 */
    public static final int RIGHT_BTN_W_DP = 40;
    /** 工具栏与中间候选栏之间的竖细分割线占宽 dp(左右各一根)。 */
    public static final int SECTION_DIVIDER_W_DP = 1;
    // 顶部所有分隔线一套格子:左四键十字、左右竖线、两行之间
    // 横线、顶栏底线,同色同粗细;竖线上下同内缩,横线贯通相交。
    // 颜色跟主题走(Theme.DIVIDER),这里只留粗细/内缩。
    public static final float TOP_DIVIDER_THICKNESS_DP = 0.5f;
    public static final int TOP_DIVIDER_INSET_DP = 8;
    /** 竖线长 dp:贯通两行,上下各内缩 8。 */
    public static final int TOP_DIVIDER_V_LEN_DP =
            TOPBAR_DP - 2 * TOP_DIVIDER_INSET_DP;
    /**
     * 中间区左边缘 x dp(=首词左边缘,两行相同):边距+左侧四键区
     * +竖分割线。组词拼音/状态文字移到第一行行尾,不再推开首词,
     * 两行首词都贴左分割线左对齐。
     */
    public static final int CONTENT_LEFT_X_DP = TOPBAR_SIDE_PAD_DP
            + LEFT_BLOCK_W_DP + SECTION_DIVIDER_W_DP;

    /**
     * 一排中间内容可用宽:屏宽 - 左侧四键区 - 最右按钮 - 状态文字
     * (组词拼音在第一行行尾,只第一行有,第二行传 0) - 两侧边距
     * - 两根竖分割线。412dp 屏第二行约 302dp(原 266)。
     */
    public static int rowContentAvailDp(int screenDp, int statusDp) {
        return rowContentAvailDp(screenDp, statusDp, false);
    }

    /** 翻译时右侧多一列语言框(把手/四宫格不让位),中间相应收窄。 */
    public static int rowContentAvailDp(int screenDp, int statusDp,
                                        boolean translateActive) {
        return Math.max(0, screenDp - LEFT_BLOCK_W_DP
                - RIGHT_BTN_W_DP - statusDp
                - (translateActive ? TRANSLATE_LANG_W_DP : 0)
                - 2 * TOPBAR_SIDE_PAD_DP
                - 2 * SECTION_DIVIDER_W_DP);
    }

    // ---------- 翻译模式顶栏布局(0.0.28 按标注重做) ----------
    // 翻译栏整排删除,不加高:左 2×2 不变(译激活态=开,再点关),
    // 中间两行各一种语言都可点选输入(输入行选中态,另一行译文,
    // 译文行尾上屏胶囊)。右侧两列并排:语言框(上/下点选该行
    // 语言、中间 ⇄ 互换)在左,∧○∨ 调整键+四宫格在最右常驻
    // 不让位,中间双行只收窄一列不重叠。组词时输入行保留原文,
    // 另一行临时放一排拼音候选(同表情搜索:上栏搜索框不动、
    // 下栏候选;翻译输入行可在上也可在下,候选走另一行),
    // 两行全变候选会把原文/译文顶没,打字时看不见在翻什么。
    /** 右侧语言切换框宽 dp(与把手/四宫格同宽,整高 81)。 */
    public static final int TRANSLATE_LANG_W_DP = RIGHT_BTN_W_DP;
    /** 翻译时右侧总宽:语言框 + 调整/四宫格列。 */
    public static final int TRANSLATE_RIGHT_W_DP =
            TRANSLATE_LANG_W_DP + RIGHT_BTN_W_DP;

    /** 翻译模式且无组词:第一行显示原文。 */
    public static boolean translateShowsSource(boolean active,
                                               boolean composing) {
        return active && !composing;
    }

    /** 翻译模式且无组词:第二行显示译文。 */
    public static boolean translateShowsResult(boolean active,
                                               boolean composing) {
        return active && !composing;
    }

    /** 翻译模式:输入行恒显示原文,组词时也不被候选顶没。 */
    public static boolean translateShowsInputRow(boolean active) {
        return active;
    }

    /** 翻译模式组词:非输入行显示一排拼音候选。 */
    public static boolean translateShowsCandidates(boolean active,
                                                   boolean composing) {
        return active && composing;
    }

    /** 翻译组词时候选所在行:输入行的另一行(0↔1)。 */
    public static int translateCandidateRow(int inputRow) {
        return inputRow == 0 ? 1 : 0;
    }

    /** 翻译模式:语言框与把手/四宫格并排同显,不互相让位。 */
    public static boolean translateShowsLangBox(boolean translateActive) {
        return translateActive;
    }

    /** 调整键/四宫格常驻:翻译态也显示。 */
    public static boolean rightControlsVisible(boolean translateActive) {
        return true;
    }

    // ---------- 表情搜索顶栏两栏 ----------
    // 上栏恒是搜索框(组词时也不让位消失),下栏是打字候选栏:
    // 组词时露拼音候选(智能首选在最前,空格选它进查询串),
    // 没组词时下栏空着,不放常用搜索词。

    /** 表情搜索:上栏显示搜索框,组词与否都显示。 */
    public static boolean emojiSearchShowsSearchBar(boolean active) {
        return active;
    }

    /** 表情搜索:下栏显示拼音候选(仅组词时有候选内容)。 */
    public static boolean emojiSearchShowsCandidates(boolean active,
                                                     boolean composing) {
        return active && composing;
    }

    // ---------- 语音长文本顶栏展开(约五排上下滑) ----------
    // 平时语音双行(上排原文两行+下排优化两行)仍占两行恒高 81dp;
    // 只有长语音文本(原文或优化结果超过两行)才把两排打通成一块
    // 约五排高、内部上下滚动看全文,不再省略号截断;短文本/打字
    // 候选保持原两排高度不乱跳。
    public static final int VOICE_SHORT_LINES = 2;
    public static final int VOICE_EXPAND_LINES = 5;
    public static final float VOICE_LINE_DP = 20f;
    public static final float VOICE_BLOCK_PAD_DP = 6f;
    public static final float VOICE_TEXT_SP = 14.5f;

    /** 长语音展开后顶栏高度 dp:约五排文字+上下内边距(112dp)。 */
    public static int voiceBlockHeightDp() {
        return Math.round(VOICE_EXPAND_LINES * VOICE_LINE_DP
                + 2f * VOICE_BLOCK_PAD_DP);
    }

    /** 估算文本在给定宽度/字号下的显示行数(中文按全角宽,英文数字偏窄)。 */
    public static int estimateLines(String text, int availDp,
                                    float textSizeSp) {
        if (text == null || text.isEmpty()) return 1;
        float avail = Math.max(1f, availDp);
        float size = Math.max(1f, textSizeSp);
        int lines = 0;
        int start = 0;
        while (start <= text.length()) {
            int nl = text.indexOf('\n', start);
            int end = nl < 0 ? text.length() : nl;
            float width = 0f;
            for (int i = start; i < end; i++) {
                char c = text.charAt(i);
                boolean wide = c >= 0x2E80 || c == '\t';
                width += wide ? size : size * 0.56f;
            }
            lines += Math.max(1, (int) Math.ceil(width / avail));
            if (nl < 0) break;
            start = nl + 1;
        }
        return Math.max(1, lines);
    }

    /** 语音原文或优化结果超过两行即视为长语音,需要展开成滚动块。 */
    public static boolean voiceNeedsExpand(String original, String result,
                                           int availDp) {
        return estimateLines(original, availDp, VOICE_TEXT_SP)
                        > VOICE_SHORT_LINES
                || estimateLines(result, availDp, VOICE_TEXT_SP)
                        > VOICE_SHORT_LINES;
    }

    /** 顶栏当前应为的高度 dp:短文本 81,长语音约五排块(112)。 */
    public static int voiceTopBarHeightDp(String original, String result,
                                          int availDp) {
        return voiceNeedsExpand(original, result, availDp)
                ? Math.max(TOPBAR_DP, voiceBlockHeightDp()) : TOPBAR_DP;
    }

    // ---------- 空闲两行混排(0.0.25) ----------
    // 默认(空闲、无组词)不显示剪贴板胶囊,只放常用短语+表情;
    // 剪贴板入口仍在左侧剪贴板按钮。组词时仍候选续排。
    public static final String[] DEFAULT_PHRASES = {
            "好的", "谢谢", "收到", "马上到", "等一下", "没问题",
            "辛苦了", "早安", "晚安", "哈哈", "可以的", "我看看"};
    // 空闲第二排表情个数:最近优先+常用补齐,横滑看后面
    public static final int IDLE_EMOJI_COUNT = 20;
    public static final int IDLE_EMOJI_W_DP = 36;

    /** 解析设置里存的短语(每行一句),空行丢弃,最多留 12 句。 */
    public static java.util.List<String> parsePhrases(String raw) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (raw != null) {
            for (String line : raw.split("\n")) {
                String t = line.trim();
                if (!t.isEmpty() && out.size() < 12) out.add(t);
            }
        }
        if (out.isEmpty()) {
            for (String t : DEFAULT_PHRASES) out.add(t);
        }
        return out;
    }

    /** 短语估算占宽 dp(0.0.26 左右内边距随候选收窄到 7)。 */
    public static int phraseWidthDp(String phrase) {
        int chars = Math.max(1, phrase.codePointCount(0, phrase.length()));
        return chars * 14 + 16;
    }

    // 空闲两行(0.0.34 后):第一排全部短语横滑,第二排表情横滑,
    // 不再按宽度截断分配,放不下的滑动看。

}
