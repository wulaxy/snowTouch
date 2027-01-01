package com.wulaxy.xueqingime;

/**
 * 语音模型/标点缺失时的降级提示(纯逻辑,可自测)。
 * 不静默:增强模型未下回退基础、基础档本地标点未下或加载失败、
 * 识别模型完全未下都给出明确文案,界面负责显示气泡/下排提示。
 */
public final class VoiceDegrade {
    private VoiceDegrade() {}

    /** 选了增强但增强未就绪、基础已就绪:实际回退基础档识别。 */
    public static boolean recognitionFallback(int selectedTier,
            boolean basicReady, boolean enhancedReady) {
        return VoiceTier.clamp(selectedTier) == VoiceTier.ENHANCED
                && !enhancedReady && basicReady;
    }

    /** 基础档需要本地标点但标点模型未下载或加载失败。 */
    public static boolean punctUnavailable(boolean punctNeeded,
            boolean punctReady, boolean punctLoadFailed) {
        return punctNeeded && (!punctReady || punctLoadFailed);
    }

    /**
     * 识别完全无法开始时(所选档没模型)的提示;能开始(含回退基础)返回 null。
     */
    public static String blockedNotice(int selectedTier,
            boolean basicReady, boolean enhancedReady) {
        if (VoiceTier.clamp(selectedTier) == VoiceTier.ENHANCED) {
            if (!enhancedReady && !basicReady) {
                return "增强和基础语音模型都没下载,去设置里下载";
            }
            return null;
        }
        if (!basicReady) {
            return enhancedReady
                    ? "基础模型还没下载,去设置里下载;增强模型已就绪,可切到增强"
                    : "语音模型还没下载,去设置里下载";
        }
        return null;
    }

    /**
     * 三档启动阻断提示:流式档允许流式且流式就绪/有离线可回退都不阻断;
     * 不允许流式(密码框/表情搜索/翻译)时必须离线档就绪,否则明说当前
     * 输入框不使用流式识别且离线模型没下载。
     */
    public static String blockedNotice(int selectedTier,
            boolean basicReady, boolean enhancedReady, boolean streamReady,
            boolean streamingAllowed) {
        if (VoiceTier.clamp(selectedTier) == VoiceTier.STREAM) {
            if (streamingAllowed) {
                if (streamReady || basicReady || enhancedReady) return null;
                return "流式语音模型还没下载,去设置里下载";
            }
            if (basicReady || enhancedReady) return null;
            return "当前输入框不使用流式识别,离线语音模型还没下载,去设置里下载";
        }
        return blockedNotice(selectedTier, basicReady, enhancedReady);
    }

    /**
     * 三档结果区降级提示:流式模型未下回退离线 + 本地标点缺失/加载失败
     * 合并成一条;没有降级返回 null。
     */
    public static String resultNotice(int selectedTier,
            boolean basicReady, boolean enhancedReady, boolean streamReady,
            boolean streamingAllowed, boolean punctNeeded,
            boolean punctReady, boolean punctLoadFailed) {
        if (VoiceStreamPolicy.streamFallback(selectedTier, basicReady,
                enhancedReady, streamReady, streamingAllowed)) {
            String model = basicReady ? "基础" : "增强";
            boolean punctMissing = punctNeeded && !punctReady;
            boolean punctFailed = punctNeeded && punctReady && punctLoadFailed;
            if (punctMissing) {
                return "流式模型未下载,本次用" + model + "模型且未加标点";
            }
            if (punctFailed) {
                return "流式模型未下载,本次用" + model
                        + "模型;标点模型加载失败,未加标点";
            }
            return "流式模型未下载,本次用" + model + "模型识别";
        }
        return resultNotice(selectedTier, basicReady, enhancedReady,
                punctNeeded, punctReady, punctLoadFailed);
    }

    /**
     * 识别结果区的降级提示;没有降级返回 null。两类同时出现合并一条。
     */
    public static String resultNotice(int selectedTier,
            boolean basicReady, boolean enhancedReady,
            boolean punctNeeded, boolean punctReady,
            boolean punctLoadFailed) {
        boolean fallback = recognitionFallback(selectedTier,
                basicReady, enhancedReady);
        boolean punctMissing = punctNeeded && !punctReady;
        boolean punctFailed = punctNeeded && punctReady && punctLoadFailed;
        if (fallback && punctMissing) {
            return "增强和标点模型未下载,本次用基础模型且未加标点";
        }
        if (fallback && punctFailed) {
            return "增强模型未下载,本次用基础模型;标点模型加载失败,未加标点";
        }
        if (fallback) return "增强模型未下载,本次用基础模型识别";
        if (punctMissing) return "本地标点模型未下载,本次未加标点";
        if (punctFailed) return "本地标点模型加载失败,本次未加标点";
        return null;
    }
}
