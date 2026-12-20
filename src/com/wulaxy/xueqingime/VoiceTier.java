package com.wulaxy.xueqingime;

/**
 * 语音两档(像豆包):基础 Paraformer 快、增强 Fun-ASR-Nano 强。
 * 纯逻辑,自测钉死;文件/下载在 Prefs/VoiceEngine。
 */
public final class VoiceTier {
    public static final int BASIC = 0;
    public static final int ENHANCED = 1;

    private VoiceTier() {}

    public static int clamp(int tier) {
        return tier == ENHANCED ? ENHANCED : BASIC;
    }

    public static int next(int tier) {
        return clamp(tier) == BASIC ? ENHANCED : BASIC;
    }

    public static String label(int tier) {
        return clamp(tier) == ENHANCED ? "增强" : "基础";
    }

    public static String name(int tier) {
        return clamp(tier) == ENHANCED
                ? "增强 · Fun-ASR-Nano" : "基础 · Paraformer";
    }

    public static String desc(int tier) {
        return clamp(tier) == ENHANCED
                ? "更智能:方言/中英混说/自带标点,约 948MB,出字稍慢"
                : "出字快:普通话为主,约 319MB(含 VAD 与标点)";
    }

    /** 选增强但没下好、基础就绪时回退基础;都没下好按所选档报缺模型。 */
    public static int effective(int selected, boolean basicReady,
            boolean enhancedReady) {
        if (clamp(selected) == ENHANCED) {
            return enhancedReady ? ENHANCED : BASIC;
        }
        return BASIC;
    }

    /** 增强档自带标点/ITN,不再叠本地标点;基础档才叠。 */
    public static boolean needsLocalPunct(int effectiveTier) {
        return clamp(effectiveTier) == BASIC;
    }
}
