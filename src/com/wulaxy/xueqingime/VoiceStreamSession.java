package com.wulaxy.xueqingime;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 录音中真流式解码会话(纯编排,可自测):
 * - 录音线程 feed PCM16 帧,按 VoiceStreamFeed 切块入队;
 * - 单后台线程顺序把块喂给同一 online stream,isReady 时 decode,
 *   实时把当前识别文本与稳定前缀回调给界面(只显示不上屏);
 * - 松手 finishAndAwait 冲刷剩余采样并收尾同一流(引擎负责
 *   inputFinished + is_final + decode 到不再 ready),返回同一流最终文本;
 *   重复调用返回同一结果,引擎 finish 只调一次;
 * - 取消/作废立即停用,清队列与实时文本,丢弃在途解码结果,引擎在
 *   解码返回后释放一次;取消后的结果绝不回调、finish 返回空串;
 * - 引擎异常/超时置 failed 并给出非静默错误,不吞异常。
 */
public final class VoiceStreamSession {
    public interface Engine {
        void accept(float[] samples, int sampleRate);
        boolean isReady();
        void decode();
        String resultText();
        String finish();
        void release();
    }

    public interface Listener {
        void onText(String text, int stableLen);
    }

    public static final int SAMPLE_RATE = VoiceStreamFeed.SAMPLE_RATE;

    private final long sessionId;
    private final Engine engine;
    private final Listener listener;
    private final VoiceSessionGate gate = new VoiceSessionGate();
    private final long gateId;
    private final Object lock = new Object();
    private final Deque<float[]> queue = new ArrayDeque<>();
    private final VoiceStreamFeed feed = new VoiceStreamFeed();
    private boolean started;
    private boolean finishRequested;
    private boolean finished;
    private boolean stopped;
    private boolean failed;
    private String error;
    private String current = "";
    private String finalText = "";
    private Thread worker;

    public VoiceStreamSession(long sessionId, Engine engine, Listener listener) {
        this.sessionId = sessionId;
        this.engine = engine;
        this.listener = listener;
        this.gateId = gate.begin();
    }

    public long sessionId() {
        return sessionId;
    }

    public void start() {
        synchronized (lock) {
            if (started || stopped) return;
            started = true;
        }
        worker = new Thread(this::run, "voice-stream-" + sessionId);
        worker.setDaemon(true);
        worker.start();
    }

    /** 录音线程每读到 PCM16 帧调用;只切块入队,不阻塞在解码上。 */
    public void feed(short[] pcm, int offset, int len) {
        synchronized (lock) {
            if (stopped || finishRequested) return;
            feed.accept(pcm, offset, len, chunk -> queue.add(chunk));
            lock.notifyAll();
        }
    }

    /**
     * 松手收尾:冲刷不足一块的尾巴,等同一流 decode 完取最终文本。
     * 超时/异常/已取消返回空串并由 failed()/error() 明说原因。
     */
    public String finishAndAwait(long timeoutMs) {
        synchronized (lock) {
            if (stopped) return "";
            if (finished) return finalText;
            if (!finishRequested) {
                finishRequested = true;
                feed.flush(chunk -> queue.add(chunk));
                lock.notifyAll();
            }
        }
        long deadline = System.currentTimeMillis() + Math.max(0, timeoutMs);
        synchronized (lock) {
            while (!finished && !stopped && !failed) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) break;
                try {
                    lock.wait(Math.min(left, 50));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (stopped) return "";
            if (finished && !failed) return finalText;
            if (!failed) {
                failed = true;
                error = "识别超时";
                stopped = true;
                gate.cancel(gateId);
                queue.clear();
                lock.notifyAll();
            }
            return "";
        }
    }

    /** 上滑取消/新录音/收键盘:作废会话,清队列与实时文本,不回调任何结果。 */
    public void cancel() {
        synchronized (lock) {
            if (stopped) return;
            stopped = true;
            gate.cancel(gateId);
            queue.clear();
            current = "";
            finalText = "";
            lock.notifyAll();
        }
    }

    public String currentText() {
        synchronized (lock) {
            return current;
        }
    }

    public boolean failed() {
        synchronized (lock) {
            return failed;
        }
    }

    public String error() {
        synchronized (lock) {
            return error;
        }
    }

    public boolean isFinished() {
        synchronized (lock) {
            return finished;
        }
    }

    public boolean isStopped() {
        synchronized (lock) {
            return stopped;
        }
    }

    public void join(long timeoutMs) {
        Thread w = worker;
        if (w == null) return;
        try {
            w.join(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        try {
            while (true) {
                float[] chunk = null;
                boolean doFinish = false;
                synchronized (lock) {
                    while (!stopped && queue.isEmpty() && !finishRequested) {
                        try {
                            lock.wait();
                        } catch (InterruptedException e) {
                            if (stopped) break;
                        }
                    }
                    if (stopped) break;
                    if (!queue.isEmpty()) {
                        chunk = queue.poll();
                    } else if (finishRequested) {
                        doFinish = true;
                    }
                }
                if (chunk != null) {
                    long seq = gate.schedule(gateId);
                    if (seq < 0) break;
                    engine.accept(chunk, SAMPLE_RATE);
                    int guard = 0;
                    while (!isStopped() && engine.isReady() && guard++ < 1000) {
                        engine.decode();
                    }
                    if (isStopped()) break;
                    String text = engine.resultText();
                    if (!gate.accept(gateId, seq)) continue;
                    deliver(text, false);
                } else if (doFinish) {
                    String text = engine.finish();
                    synchronized (lock) {
                        if (stopped) break;
                        finalText = text == null ? "" : text.trim();
                        current = finalText;
                        finished = true;
                        if (listener != null) {
                            listener.onText(finalText, finalText.length());
                        }
                        lock.notifyAll();
                    }
                    break;
                }
            }
        } catch (Throwable e) {
            synchronized (lock) {
                if (!stopped) {
                    failed = true;
                    error = e.getMessage() == null
                            ? e.toString() : e.getMessage();
                }
                lock.notifyAll();
            }
        } finally {
            try {
                engine.release();
            } catch (Throwable ignored) {
            }
            synchronized (lock) {
                if (finishRequested && !stopped && !finished && !failed) {
                    failed = true;
                    error = "识别中断";
                }
                lock.notifyAll();
            }
        }
    }

    private void deliver(String text, boolean finalResult) {
        synchronized (lock) {
            if (stopped) return;
            String t = text == null ? "" : text.trim();
            if (t.isEmpty()) return;
            int stable = finalResult ? t.length()
                    : VoicePreviewText.stablePrefixLen(current, t);
            current = t;
            if (listener != null) listener.onText(t, stable);
        }
    }
}
