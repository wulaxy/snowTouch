package com.wulaxy.xueqingime;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * 录音中后台分段提前识别(纯编排,可自测):录音线程喂入 PCM,
 * 已说完的段进队列,由单独后台线程顺序识别并暂存(不上屏)。
 * 松手时 finish() 收最后一截,调用方等已有段完成后再识别末段并拼接;
 * cancel()(上滑取消)清空队列与结果,已出的结果全部丢弃。
 *
 * 识别器调用可能很慢且不可中断,所以取消只标旗+清结果,
 * 正在解码的那段回来后也不再写入 results。
 */
public final class VoiceEarlyRecognizer {
    public interface Decoder {
        String decode(float[] samples, int index);
    }

    private static final class Job {
        final float[] samples;
        final int index;
        Job(float[] samples, int index) {
            this.samples = samples;
            this.index = index;
        }
    }

    private final VoiceSegmenter segmenter = new VoiceSegmenter();
    private final Decoder decoder;
    private final Object lock = new Object();
    private final Deque<Job> queue = new ArrayDeque<>();
    private final List<String> results = new ArrayList<>();
    private int nextIndex;
    private int emptyResults;
    private boolean stopQueued;
    private boolean cancelled;
    private boolean workerDone;
    private Thread worker;

    public VoiceEarlyRecognizer(Decoder decoder) {
        this.decoder = decoder;
    }

    public void start() {
        worker = new Thread(this::run, "voice-early");
        worker.setDaemon(true);
        worker.start();
    }

    /** 录音线程喂入一段 PCM16,切出完整段就排队给后台识别。 */
    public void accept(short[] buf, int off, int len) {
        synchronized (lock) {
            if (cancelled || stopQueued) return;
            // 与 finish() 串行,防止录音线程迟到时并发改 VoiceSegmenter
            // 或往已收尾的队列里补段(补了也没人识别,等于丢段)
            List<float[]> segs = segmenter.accept(buf, off, len);
            for (float[] s : segs) {
                queue.add(new Job(s, nextIndex++));
            }
            lock.notifyAll();
        }
    }

    /**
     * 松手收尾(录音线程已停后调用):处理半帧,返回最后一截待调用方识别;
     * 并通知后台线程把已切出的完整段处理完。取消后返回 null。
     */
    public float[] finish() {
        synchronized (lock) {
            if (cancelled || stopQueued) return null;
            float[] tail = segmenter.finish();
            stopQueued = true;
            lock.notifyAll();
            return tail;
        }
    }

    /** 上滑取消:丢弃全部后台结果与未识别段。 */
    public void cancel() {
        Thread w;
        synchronized (lock) {
            cancelled = true;
            queue.clear();
            results.clear();
            stopQueued = true;
            lock.notifyAll();
            w = worker;
        }
        if (w != null) w.interrupt();
    }

    public boolean awaitCompleted(long timeoutMs) {
        long deadline = System.currentTimeMillis() + Math.max(0, timeoutMs);
        synchronized (lock) {
            while (!workerDone) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) break;
                try {
                    lock.wait(Math.min(left, 100));
                } catch (InterruptedException e) {
                    break;
                }
            }
            return workerDone;
        }
    }

    /** 已完成的完整段结果(按录音顺序);取消后恒为空。 */
    public List<String> results() {
        synchronized (lock) {
            if (cancelled) return new ArrayList<>();
            return new ArrayList<>(results);
        }
    }

    public boolean isCancelled() {
        synchronized (lock) {
            return cancelled;
        }
    }

    /** 已排队的完整段总数(不含松手末段);用于校验结果有没有丢段。 */
    public int segmentCount() {
        synchronized (lock) {
            return nextIndex;
        }
    }

    /** 后台识别为空的段数(VAD 拒识/解码空串);任一段为空都不能直接拼接。 */
    public int emptyCount() {
        synchronized (lock) {
            return emptyResults;
        }
    }

    /** 后台是否已把排队段全部处理完(未取消且 worker 正常收尾)。 */
    public boolean isComplete() {
        synchronized (lock) {
            return workerDone && !cancelled;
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
                Job job = null;
                synchronized (lock) {
                    while (!cancelled && queue.isEmpty() && !stopQueued) {
                        try {
                            lock.wait();
                        } catch (InterruptedException e) {
                            if (cancelled) break;
                        }
                    }
                    if (cancelled) break;
                    if (!queue.isEmpty()) {
                        job = queue.poll();
                    } else if (stopQueued) {
                        workerDone = true;
                        lock.notifyAll();
                        return;
                    }
                }
                if (job != null) {
                    String text = "";
                    try {
                        text = decoder.decode(job.samples, job.index);
                    } catch (Throwable ignored) {
                    }
                    if (text == null) text = "";
                    synchronized (lock) {
                        if (!cancelled) {
                            results.add(text);
                            if (text.isEmpty()) emptyResults++;
                        }
                    }
                }
            }
        } finally {
            synchronized (lock) {
                workerDone = true;
                lock.notifyAll();
            }
        }
    }
}
