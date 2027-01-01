package com.wulaxy.xueqingime;

/**
 * 设置项的取值范围与纯逻辑(0.0.13 设置补齐)。不依赖 Android,可自测。
 * 所有档位都钳制:存了旧值/导入了怪值也不会把键盘弄坏。
 */
public final class ImeSettings {
    private ImeSettings() {}

    // 震动强度:弱/中/强(毫秒),中=原来的 8ms
    public static final String[] VIBRATE_LABELS = {"弱", "中", "强"};
    public static final long[] VIBRATE_MS = {4, 8, 16};

    // 键盘高度:矮/标准/高/特高,行高缩放
    public static final String[] HEIGHT_LABELS = {"矮", "标准", "高", "特高"};
    public static final float[] HEIGHT_SCALE = {0.9f, 1.0f, 1.1f, 1.2f};
    public static final int BASE_KEY_H_DP = 48;

    // 候选字号:小/标准/大(sp)
    public static final String[] CAND_SIZE_LABELS = {"小", "标准", "大"};
    public static final float[] CAND_SIZE_SP = {14f, 15.5f, 17.5f};

    // 候选个数
    public static final int[] CAND_COUNTS = {10, 20, 30, 50};

    // 候选排序:智能(词频+学习+上下文)/词频优先/学习优先/上下文优先,
    // 值与 PinyinEngine.SORT_* 一致
    public static final String[] CAND_SORT_LABELS =
            {"智能", "词频优先", "学习优先", "上下文优先"};
    // 与上面四档一一对应的副标题,设置页随档位显示,不写死讲智能
    public static final String[] CAND_SORT_SUBS = {
            "词频+学习+上下文一起排",
            "只按词频,不带学习和上下文",
            "选过的词更靠前",
            "更看重前后搭配"};

    // 上滑/下滑手势阈值(dp):灵敏/标准/迟钝,标准=原来的 20
    public static final String[] SWIPE_LABELS = {"灵敏", "标准", "迟钝"};
    public static final int[] SWIPE_DP = {14, 20, 28};

    // 语音长按触发时长(ms):快/标准/慢,标准=原来的 300
    public static final String[] LONG_PRESS_LABELS = {"快", "标准", "慢"};
    public static final int[] LONG_PRESS_MS = {200, 300, 450};

    // 剪贴板历史条数上限
    public static final int[] CLIP_MAXES = {20, 50, 100, 200};

    // 剪贴板保留时长(天,0=不限)
    public static final String[] CLIP_KEEP_LABELS = {"不限", "1 天", "7 天", "30 天"};
    public static final int[] CLIP_KEEP_DAYS = {0, 1, 7, 30};

    // 悬浮键盘宽度:窄/标准/宽(标准=原竖屏 88%、横屏 60%)
    public static final String[] FLOAT_WIDTH_LABELS = {"窄", "标准", "宽"};

    // 语音模型常驻(0.0.71):一直保留/闲置30分钟释放(默认)/闲置5分钟释放。
    // 一直保留只在内存告急、切换模型、服务销毁时释放,录音中不放;
    // 0=不排闲置释放定时器,1/2=最后一次使用后闲置对应时长释放。
    // 默认闲置 30 分钟释放,不长期常驻近 1GB 识别器;仍可手动选一直保留。
    public static final int VOICE_KEEP_ALWAYS = 0;
    public static final int VOICE_KEEP_30M = 1;
    public static final int VOICE_KEEP_5M = 2;
    public static final int VOICE_KEEP_DEFAULT = VOICE_KEEP_30M;
    public static final String[] VOICE_KEEP_LABELS =
            {"一直保留", "闲置30分钟释放", "闲置5分钟释放"};
    public static final String[] VOICE_KEEP_SUBS = {
            "仅内存告急/切换模型/服务销毁时释放,录音中不放",
            "闲置 30 分钟释放,录音中不放",
            "闲置 5 分钟释放,录音中不放"};
    public static final long[] VOICE_KEEP_IDLE_MS = {
            0L, VoiceWarmPolicy.IDLE_RELEASE_MS, 5 * 60 * 1000L};

    public static int clampVoiceKeep(int idx) {
        return clampIndex(idx, VOICE_KEEP_IDLE_MS.length);
    }

    public static long voiceKeepIdleMs(int idx) {
        return VOICE_KEEP_IDLE_MS[clampVoiceKeep(idx)];
    }

    public static int clampIndex(int idx, int len) {
        if (len <= 0) return 0;
        return Math.max(0, Math.min(len - 1, idx));
    }

    public static int nextIndex(int idx, int len) {
        return len <= 0 ? 0 : (clampIndex(idx, len) + 1) % len;
    }

    public static long vibrateMs(int idx) {
        return VIBRATE_MS[clampIndex(idx, VIBRATE_MS.length)];
    }

    public static float heightScale(int idx) {
        return HEIGHT_SCALE[clampIndex(idx, HEIGHT_SCALE.length)];
    }

    /** 缩放后的单行键高(dp)。 */
    public static int keyHeightDp(int idx) {
        return Math.round(BASE_KEY_H_DP * heightScale(idx));
    }

    public static float candSizeSp(int idx) {
        return CAND_SIZE_SP[clampIndex(idx, CAND_SIZE_SP.length)];
    }

    public static int candCount(int idx) {
        return CAND_COUNTS[clampIndex(idx, CAND_COUNTS.length)];
    }

    public static int swipeDp(int idx) {
        return SWIPE_DP[clampIndex(idx, SWIPE_DP.length)];
    }

    public static int longPressMs(int idx) {
        return LONG_PRESS_MS[clampIndex(idx, LONG_PRESS_MS.length)];
    }

    public static int clipMax(int idx) {
        return CLIP_MAXES[clampIndex(idx, CLIP_MAXES.length)];
    }

    public static int clipKeepDays(int idx) {
        return CLIP_KEEP_DAYS[clampIndex(idx, CLIP_KEEP_DAYS.length)];
    }

    /**
     * 英文自动大写:光标前是空的、或刚结束一句(. ! ? 。！？ 后跟空格/换行),
     * 下一个英文字母大写。before 为光标前最多一小段文本,可为 null。
     */
    public static boolean shouldCapitalize(String before) {
        if (before == null || before.isEmpty()) return true;
        int i = before.length() - 1;
        boolean sawSpace = false;
        while (i >= 0 && (before.charAt(i) == ' ' || before.charAt(i) == '\n')) {
            if (before.charAt(i) == '\n') return true;
            sawSpace = true;
            i--;
        }
        if (i < 0) return true; // 全是空白
        if (!sawSpace) return false; // 词中间/刚打完句号还没空格
        char c = before.charAt(i);
        return c == '.' || c == '!' || c == '?' || c == '。' || c == '！' || c == '？';
    }

    /**
     * 双击空格出句号:光标前是「词字 + 一个空格」时,第二个空格换成句号。
     * 返回要替换掉那个空格的文本(英文 ". ",中文 "。"),不触发返回 null。
     */
    public static String doubleSpaceReplacement(String before, boolean chinese) {
        if (before == null || before.length() < 2) return null;
        if (before.charAt(before.length() - 1) != ' ') return null;
        char c = before.charAt(before.length() - 2);
        if (c == ' ' || c == '\n') return null;
        if (!(Character.isLetterOrDigit(c) || c >= 0x4E00)) return null;
        return chinese ? "。" : ". ";
    }
}
