package com.wulaxy.xueqingime;

/**
 * 录音中预览窗口推进(纯逻辑,可自测):
 * - 录音不超过 8 秒不启动预览(短句保持整段识别);
 * - 超过 8 秒后按 sample 时间轴取最后 8 秒为一个窗口;
 * - 之后每推进 2 秒再取一次最新窗口(每次 query 时总采样数已增长);
 * - 相邻窗口自然重叠 6 秒(>= 对齐所需至少 1.5 秒);
 * 只负责"何时取哪一段",不碰 PCM/线程/识别器。
 */
public final class VoicePreviewPlan {
    public static final int SAMPLE_RATE = 16000;
    public static final int START_MS = 8000;       // 超过 8 秒才启动预览
    public static final int WINDOW_MS = 8000;      // 单窗口 8 秒(6~10 秒档)
    public static final int STEP_MS = 2000;        // 每 2 秒推进一次(1.5~2.5 秒档)
    public static final int ALIGN_OVERLAP_MS = 1500; // 相邻结果对齐至少保留的重叠

    public static final int START_SAMPLES = START_MS * SAMPLE_RATE / 1000;
    public static final int WINDOW_SAMPLES = WINDOW_MS * SAMPLE_RATE / 1000;
    public static final int STEP_SAMPLES = STEP_MS * SAMPLE_RATE / 1000;

    public static final class Window {
        public final int startSample;
        public final int endSample; // 不含

        public Window(int startSample, int endSample) {
            this.startSample = startSample;
            this.endSample = endSample;
        }

        public int length() {
            return Math.max(0, endSample - startSample);
        }
    }

    private int nextDueSample = -1;

    /**
     * 通知录音总采样数已增长到 totalSamples。
     * 到点返回一个新窗口;未到点/仍不超过 8 秒返回 null。
     */
    public Window poll(int totalSamples) {
        if (totalSamples <= START_SAMPLES) return null;
        if (nextDueSample >= 0 && totalSamples < nextDueSample) return null;
        int end = totalSamples;
        int start = Math.max(0, end - WINDOW_SAMPLES);
        nextDueSample = end + STEP_SAMPLES;
        return new Window(start, end);
    }

    /** 下一次最早可推进到的总采样数;还没启动返回 -1。 */
    public int nextDueSample() {
        return nextDueSample;
    }

    public void reset() {
        nextDueSample = -1;
    }
}
