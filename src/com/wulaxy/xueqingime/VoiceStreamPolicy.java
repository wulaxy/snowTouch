package com.wulaxy.xueqingime;

/**
 * 流式语音档的门控/有效档位/回退判定(纯逻辑,可自测):
 * - 密码框/表情搜索/翻译模式不流式,沿用离线档与现有门控;
 * - 流式档就绪且当前输入框允许时用流式;否则按可用离线档回退;
 * - 流式模型没下好且离线档就绪时算回退,要给出降级提示;
 * - 离线两档的有效档规则保持 0.0.79 原样。
 */
public final class VoiceStreamPolicy {
    private VoiceStreamPolicy() {}

    /** 当前输入框是否允许流式识别:密码框/表情搜索/翻译一律不流式。 */
    public static boolean streamingAllowed(boolean passwordField,
            boolean emojiSearch, boolean translateActive) {
        return !passwordField && !emojiSearch && !translateActive;
    }

    /**
     * 实际生效档位:选流式且允许且流式就绪 -> 流式;选流式但未就绪/不允许 ->
     * 离线可用档(基础优先,其次增强);离线两档按原有规则(选增强没下好回退基础)。
     */
    public static int effectiveTier(int selectedTier, boolean basicReady,
            boolean enhancedReady, boolean streamReady, boolean streamingAllowed) {
        int selected = VoiceTier.clamp(selectedTier);
        if (selected == VoiceTier.STREAM) {
            if (streamingAllowed && streamReady) return VoiceTier.STREAM;
            if (basicReady) return VoiceTier.BASIC;
            if (enhancedReady) return VoiceTier.ENHANCED;
            return VoiceTier.BASIC;
        }
        return VoiceTier.effective(selected, basicReady, enhancedReady);
    }

    public static boolean usesStreaming(int effectiveTier) {
        return VoiceTier.clamp(effectiveTier) == VoiceTier.STREAM;
    }

    /** 选流式、当前输入框允许流式、流式没下好但至少一个离线档就绪:回退离线。 */
    public static boolean streamFallback(int selectedTier, boolean basicReady,
            boolean enhancedReady, boolean streamReady, boolean streamingAllowed) {
        return VoiceTier.clamp(selectedTier) == VoiceTier.STREAM
                && streamingAllowed && !streamReady
                && (basicReady || enhancedReady);
    }

    /** 流式模型未下载回退离线时的提示;没有回退返回 null。 */
    public static String streamFallbackNotice(int selectedTier,
            boolean basicReady, boolean enhancedReady, boolean streamReady,
            boolean streamingAllowed) {
        if (!streamFallback(selectedTier, basicReady, enhancedReady,
                streamReady, streamingAllowed)) {
            return null;
        }
        return "流式模型未下载,本次用" + (basicReady ? "基础" : "增强")
                + "模型识别";
    }
}
