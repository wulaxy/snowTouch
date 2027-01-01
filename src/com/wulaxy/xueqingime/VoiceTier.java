package com.wulaxy.xueqingime;

/**
 * 语音三档:基础 Paraformer(离线快,默认)、增强 Fun-ASR-Nano(离线强)、
 * 流式 Paraformer(在线识别,边说边出字)。纯逻辑,自测钉死;文件/下载在
 * Prefs/VoiceEngine。
 */
public final class VoiceTier {
    public static final int BASIC = 0;
    public static final int ENHANCED = 1;
    public static final int STREAM = 2;

    private VoiceTier() {}

    public static int clamp(int tier) {
        return tier == ENHANCED || tier == STREAM ? tier : BASIC;
    }

    /** 保留离线两档切换语义;流式档在设置页单独点选。 */
    public static int next(int tier) {
        return clamp(tier) == BASIC ? ENHANCED : BASIC;
    }

    public static String label(int tier) {
        int t = clamp(tier);
        return t == ENHANCED ? "增强" : t == STREAM ? "流式" : "基础";
    }

    public static String name(int tier) {
        int t = clamp(tier);
        return t == ENHANCED ? "增强 · Fun-ASR-Nano"
                : t == STREAM ? "流式 · Paraformer" : "基础 · Paraformer";
    }

    public static String desc(int tier) {
        int t = clamp(tier);
        if (t == ENHANCED) {
            return "更智能:方言/中英混说/自带标点,约 963MB,出字稍慢";
        }
        if (t == STREAM) {
            return "边说边出字:普通话/中英混说,约 226MB,标点靠本地标点";
        }
        return "出字快:普通话为主,约 232MB,VAD/标点另算";
    }

    /** 选增强但没下好、基础就绪时回退基础;都没下好按所选档报缺模型。 */
    public static int effective(int selected, boolean basicReady,
            boolean enhancedReady) {
        if (clamp(selected) == ENHANCED) {
            return enhancedReady ? ENHANCED : BASIC;
        }
        return BASIC;
    }

    /** 流式档就绪用流式;否则基础优先,其次增强;离线两档规则不变。 */
    public static int effective(int selected, boolean basicReady,
            boolean enhancedReady, boolean streamReady) {
        if (clamp(selected) == STREAM) {
            if (streamReady) return STREAM;
            if (basicReady) return BASIC;
            if (enhancedReady) return ENHANCED;
            return BASIC;
        }
        return effective(selected, basicReady, enhancedReady);
    }

    /** 增强档自带标点/ITN,不再叠本地标点;基础档与流式档都叠本地标点。 */
    public static boolean needsLocalPunct(int effectiveTier) {
        return clamp(effectiveTier) != ENHANCED;
    }
}
