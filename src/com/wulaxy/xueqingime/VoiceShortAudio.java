package com.wulaxy.xueqingime;

/**
 * 短语音识别前补静音垫(纯逻辑,可自测):
 * 短句/短词录音常常开头就是字、松手尾音也薄,直接送离线模型时
 * 声学特征边界容易把首尾字吞掉或听偏。给 2 秒以内的短音频首尾
 * 各补静音并凑到至少 2 秒,识别更稳;长音频不动。
 * 只补零静音,不放大电平、不改原采样。
 */
public final class VoiceShortAudio {
    private VoiceShortAudio() {}

    public static final int SAMPLE_RATE = 16000;
    /** 短句/短词阈值:2 秒(含)。 */
    public static final int SHORT_PHRASE_MAX_SAMPLES = 2 * SAMPLE_RATE;
    /** 短音频头尾静音垫:头 300ms、尾 500ms。 */
    public static final int HEAD_PAD_SAMPLES = SAMPLE_RATE * 3 / 10;
    public static final int TAIL_PAD_SAMPLES = SAMPLE_RATE / 2;
    /** 补静音后的最短总长度:2 秒。 */
    public static final int MIN_PADDED_SAMPLES = 2 * SAMPLE_RATE;

    /** 这段录音是否按短句处理(<=2 秒,含已经补到 2 秒的)。 */
    public static boolean isShortPhrase(int samples) {
        return samples > 0 && samples <= SHORT_PHRASE_MAX_SAMPLES;
    }

    /**
     * 短音频(<2 秒)前后补零静音:头 300ms、尾至少 500ms,
     * 总长不足 2 秒时尾静音补到 2 秒。>=2 秒或空返回原数组引用,
     * 不复制、不改长音频。
     */
    public static float[] padForShort(float[] in) {
        if (in == null || in.length == 0
                || in.length >= SHORT_PHRASE_MAX_SAMPLES) {
            return in;
        }
        int tail = Math.max(TAIL_PAD_SAMPLES,
                MIN_PADDED_SAMPLES - HEAD_PAD_SAMPLES - in.length);
        float[] out = new float[HEAD_PAD_SAMPLES + in.length + tail];
        System.arraycopy(in, 0, out, HEAD_PAD_SAMPLES, in.length);
        return out;
    }
}
