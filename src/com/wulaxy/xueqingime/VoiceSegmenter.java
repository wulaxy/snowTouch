package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.List;

/**
 * 录音中的流式切段(纯逻辑,可自测):边收 PCM16 边按静音切出已说完的段,
 * 供后台提前识别。和 VoiceVad 一样原样电平不放大,只做防爆音限幅。
 *
 * 只输出高置信的完整段:语音后静音 >=900ms 才切(600ms 切太碎,
 * 每段独立识别没上下文,识字错误明显)。长按语音是明确意图,
 * 不裁头尾:第一段从录音开头取、最后一段取到松手(audioLen),
 * 段与段首尾相接无缝覆盖整段录音——轻声字头(「那我怎么」)
 * 没过音量门槛时,靠段首回退余量救不回来,只有不裁才不丢;
 * 轻声字尾(「呢」)同理。切段只管中间停顿分段。太短的孤立
 * 爆发(<60ms)不单独成段,但其音频留在下一段里不丢。没说完
 * 的最后一截由 finish() 返回,松手后才识别。拼接交给 VoiceStitch。
 */
public final class VoiceSegmenter {
    public static final int SAMPLE_RATE = 16000;
    static final int FRAME = 320;                 // 20ms
    static final int PAD_SAMPLES = 4800;          // 300ms 首尾余量
    static final int SPLIT_SILENCE_FRAMES = 45;   // 900ms 静音才切段
    static final int MIN_SPEECH_FRAMES = 3;       // 60ms 以下爆发丢,短应答「嗯/好」要留
    static final double ABS_FLOOR_RMS = 0.0028;  // 小声字尾别判成静音切掉
    static final double NOISE_MULT = 3.16;

    private short[] audio = new short[SAMPLE_RATE * 10];
    private int audioLen;
    private final short[] leftover = new short[FRAME];
    private int leftoverLen;
    private long frameIndex;
    private double noise = 0.0015;
    private boolean inSpeech;
    private int segSpeechFrames;
    private long lastSpeechFrame = -1;
    private int segStartSample;
    private int nextAllowedStart;
    private final List<float[]> emitted = new ArrayList<>();

    /** 喂入一段录音(录音线程调用)。返回本次新切出的完整段(可能为空)。 */
    public List<float[]> accept(short[] buf, int off, int len) {
        List<float[]> out = new ArrayList<>();
        if (buf == null || len <= 0 || off < 0 || off >= buf.length) return out;
        int n = Math.min(len, buf.length - off);
        if (audioLen + n > audio.length) {
            int cap = audio.length;
            while (cap < audioLen + n) cap = cap + (cap >> 1) + 1024;
            short[] grown = new short[cap];
            System.arraycopy(audio, 0, grown, 0, audioLen);
            audio = grown;
        }
        System.arraycopy(buf, off, audio, audioLen, n);
        audioLen += n;
        int i = off;
        int end = off + n;
        while (i < end) {
            int take = Math.min(FRAME - leftoverLen, end - i);
            System.arraycopy(buf, i, leftover, leftoverLen, take);
            leftoverLen += take;
            i += take;
            if (leftoverLen == FRAME) {
                processFrame();
                leftoverLen = 0;
            }
        }
        synchronized (emitted) {
            if (!emitted.isEmpty()) {
                out.addAll(emitted);
                emitted.clear();
            }
        }
        return out;
    }

    /** 松手收尾:处理半帧并返回尚未切出的最后一截(无语音返回 null)。 */
    public float[] finish() {
        if (leftoverLen > 0) {
            // 不足一帧的尾巴补零成一帧分析;复制时仍按真实 audioLen 钳制
            for (int i = leftoverLen; i < FRAME; i++) leftover[i] = 0;
            processFrame();
            leftoverLen = 0;
        }
        if (inSpeech) {
            // 末段哪怕很短也强制出:松手前最后一声「好/嗯」丢了就是截断
            emitSegment(lastSpeechFrame, true);
            inSpeech = false;
        } else {
            // 已切段之后还有没触发语音判定的小声尾巴:只要有像样的
            // 能量就整段交出去识别,识别为空会触发整段兜底;
            // 纯静音尾巴不交,免得每句都白走兜底变慢
            float[] rest = remainderIfAudible();
            if (rest != null) {
                synchronized (emitted) {
                    emitted.add(rest);
                }
            }
        }
        synchronized (emitted) {
            if (emitted.isEmpty()) return null;
            // 正常情况下 finish 只多出一段;若半帧分析恰好又切出一段,
            // 合并返回而不是只取最后一段,避免静默丢掉前一段
            float[] tail = null;
            for (float[] seg : emitted) {
                if (tail == null) {
                    tail = seg;
                } else {
                    float[] merged = new float[tail.length + seg.length];
                    System.arraycopy(tail, 0, merged, 0, tail.length);
                    System.arraycopy(seg, 0, merged, tail.length, seg.length);
                    tail = merged;
                }
            }
            emitted.clear();
            return tail;
        }
    }

    private void processFrame() {
        int base = (int) (frameIndex * FRAME);
        double sum = 0;
        int crossings = 0;
        int prevSign = 0;
        for (int i = 0; i < FRAME; i++) {
            int idx = base + i;
            short s = idx < audioLen ? audio[idx] : 0;
            sum += (double) s * s;
            int sign = s >= 0 ? 1 : 0;
            if (i > 0 && sign != prevSign) crossings++;
            prevSign = sign;
        }
        double rms = Math.sqrt(sum / FRAME) / 32768.0;
        double zcr = crossings / (double) FRAME;
        double thresh = Math.max(noise * NOISE_MULT, ABS_FLOOR_RMS);
        boolean speech = rms >= thresh
                && (zcr <= 0.55 || rms >= thresh * 2); // zh/ch/sh 擦音过零率高,别误判静音
        if (!speech) {
            noise = 0.95 * noise + 0.05 * rms;
            if (noise < 1e-4) noise = 1e-4;
        }
        if (speech) {
            if (!inSpeech) {
                inSpeech = true;
                segSpeechFrames = 0;
                // 不裁段首:从上一段结束处(第一段即录音开头 0)取起。
                // 轻声字头可能在音量门槛之下好几百毫秒,回退固定
                // 余量仍会把字头扔在段外;整段都交模型判断。
                segStartSample = nextAllowedStart;
            }
            segSpeechFrames++;
            lastSpeechFrame = frameIndex;
        } else if (inSpeech) {
            long silent = frameIndex - lastSpeechFrame;
            if (silent >= SPLIT_SILENCE_FRAMES) {
                emitSegment(lastSpeechFrame, false);
                inSpeech = false;
            }
        }
        frameIndex++;
    }

    private void emitSegment(long lastSpeech, boolean force) {
        if (!force && segSpeechFrames < MIN_SPEECH_FRAMES) return;
        long rawEnd = (lastSpeech + 1) * FRAME;
        // 中间段在停顿处切,段尾留 300ms 余量,余下静音归下一段;
        // 末段(force,松手收尾)不裁尾,取到 audioLen:轻声字尾
        // 没过门槛时 lastSpeech 停在前一个响字,按它裁会丢尾字。
        int end = force ? audioLen
                : (int) Math.min(audioLen, rawEnd + PAD_SAMPLES);
        int start = Math.min(segStartSample, end);
        if (end - start < FRAME) return;
        float[] seg = new float[end - start];
        for (int i = 0; i < seg.length; i++) {
            float v = audio[start + i] / 32768f;
            seg[i] = Math.max(-1f, Math.min(1f, v));
        }
        nextAllowedStart = end;
        synchronized (emitted) {
            emitted.add(seg);
        }
    }

    /**
     * 已切出段之后剩下的音频:逐帧看能量,任一帧 RMS 达到绝对
     * 地板 7 成(小声说话的量级)就认为可能有没被判成语音的尾巴,
     * 把剩余整段返回;全是静音/底噪返回 null。
     */
    private float[] remainderIfAudible() {
        int start = Math.min(nextAllowedStart, audioLen);
        if (audioLen - start < FRAME * 3) return null;
        double need = Math.max(ABS_FLOOR_RMS * 0.7, noise * 1.8);
        boolean audible = false;
        for (int base = start; base + FRAME <= audioLen && !audible;
                base += FRAME) {
            double sum = 0;
            for (int i = 0; i < FRAME; i++) {
                double v = audio[base + i] / 32768.0;
                sum += v * v;
            }
            if (Math.sqrt(sum / FRAME) >= need) audible = true;
        }
        if (!audible) return null;
        float[] seg = new float[audioLen - start];
        for (int i = 0; i < seg.length; i++) {
            float v = audio[start + i] / 32768f;
            seg[i] = Math.max(-1f, Math.min(1f, v));
        }
        nextAllowedStart = audioLen;
        return seg;
    }
}
