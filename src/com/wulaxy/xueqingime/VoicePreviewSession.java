package com.wulaxy.xueqingime;

/**
 * 录音中后台预览会话(运行时编排,纯逻辑在 VoicePreviewPlan/
 * VoicePreviewText/VoiceSessionGate):
 * - 单后台线程串行识别,最新窗口覆盖还没开始的旧窗口;
 * - 过期 seq / 已取消 / 旧会话结果一律丢弃;
 * - decode 走外部 Source(输入法里是 voice.transcribe,与最终识别
 *   共用同一把 synchronized 推理锁,不并行抢 CPU);
 * - 只通过 listener 回传显示文字,绝不直接上屏。
 * 取消不打断正在解码的 native 调用(不可中断),回来时按 stopped
 * 与 gate 校验丢掉即可。
 */
public final class VoicePreviewSession {
    public interface Source {
        /** 从连续 PCM 时间轴复制 [startSample,endSample) 为 -1..1 浮点。 */
        float[] copyWindow(int startSample, int endSample);
        /** 串行识别一段窗口音频(与最终识别共用推理锁)。 */
        String decode(float[] samples, long sequence);
    }

    public interface Listener {
        /** 在后台线程回调:fullText 为累计预览全文,stableLen 为稳定前缀长度。 */
        void onPreview(String fullText, int stableLen);
    }

    private static final class Pending {
        final VoicePreviewPlan.Window window;
        final long sequence;

        Pending(VoicePreviewPlan.Window window, long sequence) {
            this.window = window;
            this.sequence = sequence;
        }
    }

    private final long sessionId;
    private final Source source;
    private final Listener listener;
    private final VoicePreviewPlan plan = new VoicePreviewPlan();
    private final VoiceSessionGate gate = new VoiceSessionGate();
    private final long gateId;
    private final Object lock = new Object();
    private Pending pending;
    private String merged = "";
    private boolean stopped;
    private Thread worker;

    public VoicePreviewSession(long sessionId, Source source, Listener listener) {
        this.sessionId = sessionId;
        this.source = source;
        this.listener = listener;
        this.gateId = gate.begin();
    }

    public long sessionId() {
        return sessionId;
    }

    public void start() {
        worker = new Thread(this::run, "voice-preview-" + sessionId);
        worker.setDaemon(true);
        worker.start();
    }

    /** 录音线程每追加一段 PCM 后调用;采样总数到点才排窗口。 */
    public void onPcmAppended(int totalSamples) {
        synchronized (lock) {
            if (stopped) return;
            VoicePreviewPlan.Window w = plan.poll(totalSamples);
            if (w == null) return;
            long seq = gate.schedule(gateId);
            if (seq < 0) return;
            // 最新窗口覆盖还没开始的旧窗口
            pending = new Pending(w, seq);
            lock.notifyAll();
        }
    }

    /** 松手/取消:停止预览并返回已累计的预览文字(仅作最终失败兜底)。 */
    public String cancelAndSnapshot() {
        synchronized (lock) {
            if (!stopped) {
                stopped = true;
                gate.cancel(gateId);
                pending = null;
                lock.notifyAll();
            }
            return merged;
        }
    }

    public void cancel() {
        cancelAndSnapshot();
    }

    public String currentText() {
        synchronized (lock) {
            return merged;
        }
    }

    private void run() {
        try {
            while (true) {
                Pending job;
                synchronized (lock) {
                    while (!stopped && pending == null) {
                        try {
                            lock.wait();
                        } catch (InterruptedException e) {
                            if (stopped) return;
                        }
                    }
                    if (stopped) return;
                    job = pending;
                    pending = null;
                }
                if (job == null) continue;
                float[] samples = null;
                try {
                    samples = source.copyWindow(job.window.startSample,
                            job.window.endSample);
                } catch (Throwable ignored) {
                }
                if (samples == null || samples.length == 0) continue;
                String text = "";
                try {
                    text = source.decode(samples, job.sequence);
                } catch (Throwable ignored) {
                }
                if (text == null) text = "";
                synchronized (lock) {
                    if (stopped) return;
                    if (!gate.accept(gateId, job.sequence)) continue;
                    if (text.trim().isEmpty()) continue;
                    String next = VoicePreviewText.alignExtend(merged, text);
                    int stable = VoicePreviewText.stablePrefixLen(merged, next);
                    merged = next;
                    listener.onPreview(next, stable);
                }
            }
        } finally {
            synchronized (lock) {
                pending = null;
            }
        }
    }
}
