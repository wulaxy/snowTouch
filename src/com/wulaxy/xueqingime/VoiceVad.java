package com.wulaxy.xueqingime;

import java.util.Arrays;

/**
 * 语音前处理:能量 VAD + 过零率 + 自适应噪声底,裁首尾静音,原样电平送识别(不做增益放大),
 * 再加一道幻听守卫。纯函数,可自测。
 *
 * 为什么:Paraformer 对静音/底噪会幻听出高频词重复(真机出过「没有没有…」)。
 * 通行做法是识别前先 VAD 分段(sherpa-onnx 官方示例就是 Silero VAD 切段再喂
 * 离线识别;FunASR 管线也带 fsmn-vad)。Silero 模型下好时优先用它切段
 * (fromSegments 拼接,见 VoiceEngine.processVad);没下/失败/拒识时退回
 * 这里的能量 VAD,幻听守卫两条路都保留。方法借鉴开源通行做法,代码自写。
 */
public final class VoiceVad {
    private VoiceVad() {}

    public static final int SAMPLE_RATE = 16000;
    private static final int FRAME = 320;          // 20ms 一帧
    private static final double ABS_FLOOR_RMS = 0.0035;  // 约 -49dBFS,低于此不算语音
    private static final double MIC_SILENT_PEAK = 0.0015; // 全段峰值低于此=麦克风没声音
    private static final double NOISE_MULT = 3.16;  // 语音帧要高出噪声底 10dB
    private static final double MIN_SPEECH_SEC = 0.18;
    private static final int HANGOVER_FRAMES = 15;  // 语音间隙 <=300ms 填平(词间停顿)
    private static final int PAD_FRAMES = 15;       // 裁剪时首尾各留 300ms:擦音字头(z/s/x)能量低,
                                                    // VAD 判出语音时往往已晚一截,160ms 余量会切字;
                                                    // Paraformer 吃 300ms 静音垫没问题,幻听有守卫兜
    private static final int MIN_BURST_FRAMES = 6;  // 孤立短爆发 <120ms 丢弃(敲击/咳嗽声)

    public enum Reject { NONE, MIC_SILENT, NO_SPEECH, TOO_SHORT }

    public static final class Result {
        public float[] samples;      // 裁首尾静音后原样电平送识别的采样;被拒时为 null
        public Reject reject = Reject.NONE;
        public double totalSec;      // 原始录音时长
        public double speechSec;     // VAD 判定语音时长
        public double speechRatio;   // speechSec / totalSec
        public double snrDb;         // 语音 RMS 中位数高出噪声底多少 dB
        public double peak;          // 原始峰值
        public boolean silero;       // true=Silero 切段,false=能量 VAD
    }

    /** 分帧判定语音,裁首尾静音,电平原样不放大。 */
    public static Result process(float[] in) {
        Result r = new Result();
        if (in == null || in.length == 0) {
            r.reject = Reject.MIC_SILENT;
            return r;
        }
        r.totalSec = in.length / (double) SAMPLE_RATE;
        for (float s : in) r.peak = Math.max(r.peak, Math.abs(s));
        if (r.peak < MIC_SILENT_PEAK) {
            // 全零/近全零:多半麦克风被别的 App 占用(安卓并发录音会给静音)
            r.reject = Reject.MIC_SILENT;
            return r;
        }
        int frames = (in.length + FRAME - 1) / FRAME;
        double[] rms = new double[frames];
        double[] zcr = new double[frames];
        for (int f = 0; f < frames; f++) {
            int start = f * FRAME;
            int end = Math.min(in.length, start + FRAME);
            double sum = 0;
            int crossings = 0;
            for (int i = start; i < end; i++) {
                sum += (double) in[i] * in[i];
                if (i > start && (in[i] >= 0) != (in[i - 1] >= 0)) crossings++;
            }
            rms[f] = Math.sqrt(sum / Math.max(1, end - start));
            zcr[f] = crossings / (double) Math.max(1, end - start);
        }
        // 噪声底:帧 RMS 的 20 分位(说话占大半时也多半落在停顿上)
        double[] sorted = rms.clone();
        Arrays.sort(sorted);
        double noise = sorted[Math.min(frames - 1, (int) (frames * 0.2))];
        double thresh = Math.max(noise * NOISE_MULT, ABS_FLOOR_RMS);

        boolean[] speech = new boolean[frames];
        for (int f = 0; f < frames; f++) {
            // 能量过门槛,且过零率不像白噪声(嘶声 zcr~0.5,浊音低);
            // 能量很强时放宽 zcr,免得误杀擦音。
            speech[f] = rms[f] >= thresh && (zcr[f] <= 0.42 || rms[f] >= thresh * 2);
        }
        fillGaps(speech, HANGOVER_FRAMES);
        dropShortBursts(speech, MIN_BURST_FRAMES);

        int speechFrames = 0, first = -1, last = -1;
        for (int f = 0; f < frames; f++) {
            if (speech[f]) {
                speechFrames++;
                if (first < 0) first = f;
                last = f;
            }
        }
        r.speechSec = speechFrames * FRAME / (double) SAMPLE_RATE;
        r.speechRatio = r.totalSec > 0 ? r.speechSec / r.totalSec : 0;
        if (speechFrames == 0) {
            r.reject = Reject.NO_SPEECH;
            return r;
        }
        if (r.speechSec < MIN_SPEECH_SEC) {
            r.reject = Reject.TOO_SHORT;
            return r;
        }
        // 信噪比:语音帧 RMS 中位数 vs 噪声底
        double[] speechRms = new double[speechFrames];
        int idx = 0;
        for (int f = 0; f < frames; f++) {
            if (!speech[f]) continue;
            speechRms[idx++] = rms[f];
        }
        Arrays.sort(speechRms);
        double medSpeech = speechRms[speechRms.length / 2];
        r.snrDb = Math.min(60, 20 * Math.log10(
                Math.max(medSpeech, 1e-9) / Math.max(noise, 1e-9)));

        // 裁首尾静音,各留 PAD
        int from = Math.max(0, (first - PAD_FRAMES) * FRAME);
        int to = Math.min(in.length, (last + 1 + PAD_FRAMES) * FRAME);
        float[] out = Arrays.copyOfRange(in, from, to);

        // 不做增益放大:原样电平喂模型,只做防爆音限幅(不抬升)。
        for (int i = 0; i < out.length; i++) {
            out[i] = Math.max(-1.0f, Math.min(1.0f, out[i]));
        }
        r.samples = out;
        return r;
    }

    private static final int SEG_PAD = 3200;  // 段首尾各扩 200ms 防切擦音字头/字尾
    private static final int SEG_GAP = 2400;  // 拼接段之间垫 150ms 静音,免得词粘连

    /**
     * Silero 切段拼接:starts/ends 是语音段在原始采样里的起止下标
     * (end 不含)。每段从原音频扩 SEG_PAD 取样,重叠的合并成连续段
     * (maxSpeechDuration 强切的段靠这步接回原样,不切字),段间垫
     * SEG_GAP 静音。电平原样不放大。无段/太短与能量 VAD 同样拒识,
     * 调用方据此退回能量 VAD。
     */
    public static Result fromSegments(float[] in, int[] starts, int[] ends) {
        Result r = new Result();
        r.silero = true;
        if (in == null || in.length == 0) {
            r.reject = Reject.MIC_SILENT;
            return r;
        }
        r.totalSec = in.length / (double) SAMPLE_RATE;
        for (float s : in) r.peak = Math.max(r.peak, Math.abs(s));
        if (r.peak < MIC_SILENT_PEAK) {
            r.reject = Reject.MIC_SILENT;
            return r;
        }
        int n = starts == null || ends == null ? 0
                : Math.min(starts.length, ends.length);
        // 钳制到原始范围,丢空段,按起点排序(段数很少,插入排序够)
        int[] st = new int[n];
        int[] en = new int[n];
        int m = 0;
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, Math.min(in.length, starts[i]));
            int b = Math.max(0, Math.min(in.length, ends[i]));
            if (b <= a) continue;
            int j = m++;
            while (j > 0 && st[j - 1] > a) {
                st[j] = st[j - 1];
                en[j] = en[j - 1];
                j--;
            }
            st[j] = a;
            en[j] = b;
        }
        long speechSamples = 0;
        for (int i = 0; i < m; i++) speechSamples += en[i] - st[i];
        r.speechSec = speechSamples / (double) SAMPLE_RATE;
        r.speechRatio = r.totalSec > 0 ? r.speechSec / r.totalSec : 0;
        if (m == 0) {
            r.reject = Reject.NO_SPEECH;
            return r;
        }
        if (r.speechSec < MIN_SPEECH_SEC) {
            r.reject = Reject.TOO_SHORT;
            return r;
        }
        r.snrDb = snrDb(in, st, en, m);
        // 扩边合并
        int[] gs = new int[m];
        int[] ge = new int[m];
        int g = 0;
        for (int i = 0; i < m; i++) {
            int a = Math.max(0, st[i] - SEG_PAD);
            int b = Math.min(in.length, en[i] + SEG_PAD);
            if (g > 0 && a <= ge[g - 1]) {
                ge[g - 1] = Math.max(ge[g - 1], b);
            } else {
                gs[g] = a;
                ge[g] = b;
                g++;
            }
        }
        int total = 0;
        for (int i = 0; i < g; i++) total += ge[i] - gs[i];
        total += SEG_GAP * Math.max(0, g - 1);
        float[] out = new float[total];
        int o = 0;
        for (int i = 0; i < g; i++) {
            if (i > 0) o += SEG_GAP; // 静音垫(数组默认 0)
            int len = ge[i] - gs[i];
            System.arraycopy(in, gs[i], out, o, len);
            o += len;
        }
        for (int i = 0; i < out.length; i++) {
            out[i] = Math.max(-1.0f, Math.min(1.0f, out[i]));
        }
        r.samples = out;
        return r;
    }

    /** 信噪比:语音段内帧 RMS 中位数 vs 全段帧 RMS 20 分位噪声底。 */
    private static double snrDb(float[] in, int[] st, int[] en, int m) {
        int frames = (in.length + FRAME - 1) / FRAME;
        double[] rms = new double[frames];
        for (int f = 0; f < frames; f++) {
            int start = f * FRAME;
            int end = Math.min(in.length, start + FRAME);
            double sum = 0;
            for (int i = start; i < end; i++) sum += (double) in[i] * in[i];
            rms[f] = Math.sqrt(sum / Math.max(1, end - start));
        }
        double[] sorted = rms.clone();
        Arrays.sort(sorted);
        double noise = sorted[Math.min(frames - 1, (int) (frames * 0.2))];
        double[] speechRms = new double[frames];
        int idx = 0;
        for (int f = 0; f < frames; f++) {
            int center = f * FRAME + FRAME / 2;
            for (int i = 0; i < m; i++) {
                if (center >= st[i] && center < en[i]) {
                    speechRms[idx++] = rms[f];
                    break;
                }
            }
        }
        if (idx == 0) return 0;
        Arrays.sort(speechRms, 0, idx);
        double med = speechRms[idx / 2];
        return Math.min(60, 20 * Math.log10(
                Math.max(med, 1e-9) / Math.max(noise, 1e-9)));
    }

    private static void fillGaps(boolean[] speech, int maxGap) {
        int i = 0;
        while (i < speech.length) {
            if (speech[i]) { i++; continue; }
            int j = i;
            while (j < speech.length && !speech[j]) j++;
            if (i > 0 && j < speech.length && j - i <= maxGap) {
                for (int k = i; k < j; k++) speech[k] = true;
            }
            i = j;
        }
    }

    private static void dropShortBursts(boolean[] speech, int minFrames) {
        int i = 0;
        while (i < speech.length) {
            if (!speech[i]) { i++; continue; }
            int j = i;
            while (j < speech.length && speech[j]) j++;
            if (j - i < minFrames) {
                for (int k = i; k < j; k++) speech[k] = false;
            }
            i = j;
        }
    }

    /**
     * 幻听守卫:同一短词高重复 + 语音特征不匹配才拦截,真说重复词不误杀。
     * 判定:去掉标点空格后,最小重复单元(1~4 字)重复 >=4 次且覆盖 >=80%,
     * 并且满足任一可疑条件——信噪比 <10dB、每个重复单元分到的语音时长
     * <0.22s(真人说「没有」一遍约 0.35s 以上)、语音占比 <30%。
     * 真人连说四遍「没有」:时长约 1.6s、信噪比正常,三条都不沾,放行。
     * 另:重复 >=8 次且覆盖 >=90% 且信噪比 <14dB 也拦(噪声段越长幻听越长)。
     */
    public static boolean isHallucination(String text, Result r) {
        if (text == null || r == null) return false;
        String t = text.replaceAll("[\\s，。？！、：；,.?!:;\"'“”‘’（）()…—·~～]", "");
        if (t.length() < 8) return false;
        int bestCount = 0;
        double bestCoverage = 0;
        for (int unitLen = 1; unitLen <= 4 && unitLen * 4 <= t.length(); unitLen++) {
            String unit = t.substring(0, unitLen);
            int count = 0;
            int pos = 0;
            while (t.startsWith(unit, pos)) {
                count++;
                pos += unitLen;
            }
            double coverage = (double) pos / t.length();
            if (count > bestCount && coverage >= 0.8) {
                bestCount = count;
                bestCoverage = coverage;
            }
        }
        if (bestCount < 4) return false;
        double secPerUnit = r.speechSec / bestCount;
        boolean suspicious = r.snrDb < 10 || secPerUnit < 0.22 || r.speechRatio < 0.3;
        if (suspicious) return true;
        return bestCount >= 8 && bestCoverage >= 0.9 && r.snrDb < 14;
    }
}
