package com.wulaxy.xueqingime;

import android.content.Context;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineFunAsrNanoModelConfig;
import com.k2fsa.sherpa.onnx.OfflineParaformerModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.SpeechSegment;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 本地语音:Paraformer 识别 + Silero VAD 切段 + 本地标点,模型都
 * 下载到应用私有目录,sherpa-onnx 离线运行。VAD/标点没下好时
 * 分别退回能量 VAD/不加标点,识别本身不受影响。
 */
public class VoiceEngine {
    public interface Progress {
        void onProgress(String what, long done, long total);
    }

    private final Context ctx;
    private OfflineRecognizer recognizer;
    private int recognizerTier = -1;
    private int recognizerGen = -1;
    private Vad vad;
    private int vadGen = -1;
    private long vadFailedLen = -1; // VAD 加载失败时的模型大小,换文件才重试
    // 闲置释放:键盘/语音可能用到时预热,最后一次使用后 5 分钟没再动就
    // 释放识别器/VAD/标点,省内存和电量;下次呼出键盘或长按说话会重建。
    static final long IDLE_RELEASE_MS = 5 * 60 * 1000L;
    private android.os.Handler idleHandler;
    private volatile int releaseEpoch;
    private boolean prewarming;
    private final Runnable idleRelease;

    public VoiceEngine(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.idleRelease = () -> {
            CrashLog.event(this.ctx, "voice-idle", "闲置释放识别器");
            release();
        };
    }

    public boolean modelReady() {
        return Prefs.voiceReady(ctx);
    }

    public int effectiveTier() {
        return Prefs.effectiveTier(ctx);
    }

    /**
     * 进度按整包累计报:此前按单文件报,6 件每件从 0% 重来,
     * 看着像断点续传不存在/一直在重下。base[0] 是已完成件的
     * 累计字节,total 是整包总字节。
     */
    private static ModelDownload.Progress cumulative(Progress progress,
            long[] base, long total) {
        if (progress == null) return null;
        return (what, done, t) -> progress.onProgress(what,
                Math.min(total, base[0] + Math.max(0, done)), total);
    }

    /** 下载增强识别模型 Fun-ASR-Nano(6 文件),不捆绑 VAD/标点。后台调用。 */
    public void downloadEnhanced(Progress progress, boolean force)
            throws IOException {
        File dir = Prefs.funTokenizerDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        long[] base = {0};
        ModelDownload.Progress pr = cumulative(progress, base, Prefs.FUN_TOTAL);
        String[] names = {"编码器", "语言模型", "词嵌入",
                "分词表", "分词器", "词表"};
        if (!force && Prefs.funReady(ctx)) {
            if (progress != null) {
                progress.onProgress("增强模型", Prefs.FUN_TOTAL, Prefs.FUN_TOTAL);
            }
        } else for (int i = 0; i < Prefs.FUN_FILES.length; i++) {
            ModelDownload.download(Prefs.FUN_BASE + Prefs.FUN_FILES[i],
                    Prefs.funFile(ctx, i), "增强" + names[i],
                    Prefs.FUN_SIZES[i], force, pr);
            base[0] += Prefs.FUN_SIZES[i];
        }
        // 六件全下满才写标记,就绪判定不只靠精确大小
        java.io.File done = Prefs.funDoneFile(ctx);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(done)) {
            out.write(1);
        }
        Prefs.modelGeneration++;
        release();
    }

    /** 只下载基础识别模型 Paraformer+tokens,不捆绑 VAD/标点。后台调用。 */
    public void downloadBasic(Progress progress, boolean force) throws IOException {
        File dir = Prefs.modelDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        long[] base = {0};
        long total = Prefs.TOKENS_SIZE + Prefs.MODEL_SIZE;
        ModelDownload.Progress p = cumulative(progress, base, total);
        ModelDownload.download(Prefs.TOKENS_URL, Prefs.tokensFile(ctx),
                "tokens", Prefs.TOKENS_SIZE, force, p);
        base[0] += Prefs.TOKENS_SIZE;
        ModelDownload.download(Prefs.MODEL_URL, Prefs.modelFile(ctx),
                "基础模型", Prefs.MODEL_SIZE, force, p);
        Prefs.modelGeneration++;
        release();
    }

    /** 只下载 Silero VAD 切段组件(两档共享)。后台调用。 */
    public void downloadVad(Progress progress, boolean force) throws IOException {
        File dir = Prefs.modelDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        ModelDownload.download(Prefs.VAD_URL, Prefs.vadFile(ctx),
                "VAD", Prefs.VAD_SIZE, force,
                progress == null ? null
                        : (what, done, total) -> progress.onProgress(what, done, total));
        Prefs.modelGeneration++;
        release();
    }

    /** 只下载本地标点组件(基础档用,增强档自带标点)。后台调用。 */
    public void downloadPunct(Progress progress, boolean force) throws IOException {
        File dir = Prefs.modelDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        ModelDownload.download(Prefs.PUNCT_URL, Prefs.punctFile(ctx),
                "本地标点", Prefs.PUNCT_SIZE, force,
                progress == null ? null
                        : (what, done, total) -> progress.onProgress(what, done, total));
        Prefs.modelGeneration++;
        release();
    }

    /** 取消闲置释放(开始使用语音/键盘呼出时调用)。 */
    public synchronized void cancelIdleRelease() {
        if (idleHandler != null) idleHandler.removeCallbacks(idleRelease);
    }

    /** 安排闲置释放(最后一次语音使用/预热后调用)。 */
    public synchronized void scheduleIdleRelease() {
        cancelIdleRelease();
        if (idleHandler == null) {
            idleHandler = new android.os.Handler(
                    android.os.Looper.getMainLooper());
        }
        idleHandler.postDelayed(idleRelease, IDLE_RELEASE_MS);
    }

    /** 后台预热: 提前建识别器/VAD/标点, 键盘呼出或长按说话时不用等加载。失败只记日志不崩。 */
    public void prewarm() {
        if (!modelReady()) return;
        cancelIdleRelease();
        synchronized (this) {
            if (prewarming) return;
            prewarming = true;
        }
        final int epoch = releaseEpoch;
        Thread prewarmThread = new Thread(() -> {
            // 预热是后台重活,低优先级,别跟键盘呼出/词典加载抢 CPU
            Thread.currentThread().setPriority(Thread.MIN_PRIORITY + 2);
            boolean ok = false;
            try {
                CrashLog.event(ctx, "voice-prewarm",
                        "开始 tier=" + effectiveTier());
                if (epoch == releaseEpoch) recognizer();
                CrashLog.event(ctx, "voice-prewarm", "识别器就绪");
            } catch (Throwable e) {
                CrashLog.write(ctx, "voice-prewarm", e);
            }
            try {
                if (epoch == releaseEpoch && Prefs.vadReady(ctx)) vad();
            } catch (Throwable e) {
                CrashLog.write(ctx, "voice-vad-prewarm", e);
                vadFailedLen = Prefs.vadFile(ctx).length();
            }
            if (epoch == releaseEpoch
                    && VoiceTier.needsLocalPunct(effectiveTier())) {
                VoicePunct.prewarm(ctx);
            }
            synchronized (this) {
                prewarming = false;
            }
            if (epoch == releaseEpoch) scheduleIdleRelease();
            else release(); // 预热途中已被释放/销毁,别留着刚建好的识别器
            ok = true;
        }, "voice-prewarm");
        prewarmThread.start();
    }

    private synchronized OfflineRecognizer recognizer() {
        return recognizer(effectiveTier());
    }

    /**
     * 识别器建时不写死热词:热词逐句动态选(话题相关+输出次数),
     * 解码时走 per-stream 选项塞进这一条流,不为换热词重建
     * 识别器重载近 1GB 模型。tier 可指定基础档(空结果兜底)。
     */
    private synchronized OfflineRecognizer recognizer(int tier) {
        if (recognizer != null && (recognizerTier != tier
                || recognizerGen != Prefs.modelGeneration)) release();
        if (recognizer == null) {
            boolean ready = tier == VoiceTier.ENHANCED
                    ? Prefs.funReady(ctx) : Prefs.modelReady(ctx);
            if (!ready) {
                throw new IllegalStateException("模型文件不完整, 去设置里重新下载");
            }
            OfflineRecognizerConfig config = new OfflineRecognizerConfig();
            config.featConfig.sampleRate = 16000;
            config.featConfig.featureDim = 80;
            OfflineModelConfig mc = config.modelConfig;
            if (tier == VoiceTier.ENHANCED) {
                mc.funasrNano = new OfflineFunAsrNanoModelConfig();
                mc.funasrNano.encoderAdaptor =
                        Prefs.funFile(ctx, 0).getAbsolutePath();
                mc.funasrNano.llm = Prefs.funFile(ctx, 1).getAbsolutePath();
                mc.funasrNano.embedding =
                        Prefs.funFile(ctx, 2).getAbsolutePath();
                mc.funasrNano.tokenizer =
                        Prefs.funTokenizerDir(ctx).getAbsolutePath();
                mc.funasrNano.itn = true;
                // 热词不写死在识别器:逐句动态选,per-stream 塞
                mc.funasrNano.hotwords = "";
                mc.modelType = "funasr_nano";
            } else {
                mc.paraformer = new OfflineParaformerModelConfig();
                mc.paraformer.model = Prefs.modelFile(ctx).getAbsolutePath();
                mc.tokens = Prefs.tokensFile(ctx).getAbsolutePath();
                mc.modelType = "paraformer";
            }
            mc.numThreads = 4;
            mc.provider = "cpu";
            mc.debug = false;
            CrashLog.event(ctx, "voice-asr", "建识别器 tier=" + tier);
            recognizer = new OfflineRecognizer(null, config);
            CrashLog.event(ctx, "voice-asr", "识别器建好");
            recognizerTier = tier;
            recognizerGen = Prefs.modelGeneration;
        }
        return recognizer;
    }

    private synchronized Vad vad() {
        if (vad != null && vadGen != Prefs.modelGeneration) {
            try { vad.release(); } catch (Throwable ignored) {}
            vad = null;
        }
        if (vad == null) {
            VadModelConfig config = new VadModelConfig();
            config.sileroVadModelConfig.model =
                    Prefs.vadFile(ctx).getAbsolutePath();
            config.sileroVadModelConfig.threshold = 0.5f;
            config.sileroVadModelConfig.minSilenceDuration = 0.3f;
            // 短词(「好」「嗯」)也要留住,比官方默认 0.25 放宽
            config.sileroVadModelConfig.minSpeechDuration = 0.1f;
            config.sileroVadModelConfig.windowSize = 512;
            config.sileroVadModelConfig.maxSpeechDuration = 5.0f;
            config.sampleRate = 16000;
            config.numThreads = 1;
            config.provider = "cpu";
            config.debug = false;
            vad = new Vad(null, config);
            vadGen = Prefs.modelGeneration;
            vadFailedLen = -1;
        }
        return vad;
    }

    /**
     * 语音前处理:Silero VAD 切段优先;模型没下/加载或运行失败/
     * Silero 拒识(怕误杀小声说话)时退回能量 VAD。两条路都拒识
     * 才拒识,幻听守卫在识别后照旧。在后台线程调用。
     */
    public VoiceVad.Result processVad(float[] samples) {
        cancelIdleRelease();
        if (Prefs.vadReady(ctx)
                && Prefs.vadFile(ctx).length() != vadFailedLen) {
            try {
                VoiceVad.Result r = sileroVad(samples);
                if (r.reject == VoiceVad.Reject.NONE) return r;
                VoiceVad.Result energy = VoiceVad.process(samples);
                return energy.reject == VoiceVad.Reject.NONE ? energy : r;
            } catch (Throwable e) {
                CrashLog.write(ctx, "voice-vad", e);
                synchronized (this) {
                    if (vad != null) {
                        try {
                            vad.release();
                        } catch (Throwable ignored) {
                        }
                        vad = null;
                    }
                    vadFailedLen = Prefs.vadFile(ctx).length();
                }
            }
        }
        return VoiceVad.process(samples);
    }

    /** 512 采样一窗喂 Silero,边喂边收段,最后 flush 收尾段。 */
    private VoiceVad.Result sileroVad(float[] samples) {
        Vad v = vad();
        List<Integer> starts = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();
        synchronized (this) {
            v.reset();
            v.clear();
            int window = 512;
            float[] chunk = new float[window];
            for (int off = 0; off < samples.length; off += window) {
                int len = Math.min(window, samples.length - off);
                System.arraycopy(samples, off, chunk, 0, len);
                if (len < window) {
                    // 尾窗补零喂满,段尾扩边拼接会钳回原始长度
                    java.util.Arrays.fill(chunk, len, window, 0f);
                }
                v.acceptWaveform(chunk);
                drain(v, starts, ends);
            }
            v.flush();
            drain(v, starts, ends);
        }
        int[] st = new int[starts.size()];
        int[] en = new int[ends.size()];
        for (int i = 0; i < st.length; i++) {
            st[i] = starts.get(i);
            en[i] = ends.get(i);
        }
        return VoiceVad.fromSegments(samples, st, en);
    }

    private static void drain(Vad v, List<Integer> starts, List<Integer> ends) {
        while (!v.empty()) {
            SpeechSegment seg = v.front();
            v.pop();
            if (seg != null && seg.samples != null && seg.samples.length > 0) {
                starts.add((int) seg.start);
                ends.add((int) seg.start + seg.samples.length);
            }
        }
    }

    /** 16kHz 单声道 float 采样 -> 文字。在后台线程调用。 */
    public synchronized String transcribe(float[] samples) {
        return transcribe(samples, samples, null);
    }

    public synchronized String transcribe(float[] samples, float[] original) {
        return transcribe(samples, original, null);
    }

    /**
     * samples 是 VAD 裁剪后音频,original 是未裁剪原音频;
     * context 是光标前文本+最近上屏/语音原文,只用来动态选
     * 热词(话题相关+输出次数),不记日志、不外传。
     * 增强档每句只带选出的少量热词(上限24词),不再每次全带
     * 72 词拖慢出字。空结果依次用原音频重试、无热词重试、
     * 基础档 Paraformer 兜底(已下载时)。全程不做增益放大。
     */
    public synchronized String transcribe(float[] samples, float[] original,
            String context) {
        return transcribe(samples, original, context, null);
    }

    public synchronized String transcribe(float[] samples, float[] original,
            String context, String cache) {
        cancelIdleRelease();
        java.util.Map<String, Integer> fixes =
                Prefs.learnOn(ctx) ? Prefs.voiceFix(ctx) : null;
        String hotwords = effectiveTier() == VoiceTier.ENHANCED
                ? VoiceCorrect.hotwordsDynamic(Prefs.phrasesRaw(ctx),
                        Prefs.learnOn(ctx) ? Prefs.userWords(ctx) : null,
                        fixes, context, cache)
                : "";
        String text = decode(samples, effectiveTier(), hotwords, "vad");
        if (!text.isEmpty() || effectiveTier() != VoiceTier.ENHANCED) {
            return text;
        }
        if (original != null && original != samples
                && original.length != samples.length) {
            text = decode(original, VoiceTier.ENHANCED, hotwords,
                    "original");
            if (!text.isEmpty()) return text;
        }
        float[] retry = original != null ? original : samples;
        text = decode(retry, VoiceTier.ENHANCED, "", "no-hotwords");
        if (!text.isEmpty()) return text;
        if (Prefs.modelReady(ctx)) {
            try {
                text = decode(retry, VoiceTier.BASIC, "", "basic-fallback");
            } finally {
                releaseRecognizerOnly(); // 下次回增强档重建
            }
        }
        return text;
    }

    private String decode(float[] samples, int tier,
            String hotwords, String stage) {
        int hwCount = hotwords == null || hotwords.isEmpty() ? 0
                : hotwords.split(",").length;
        CrashLog.event(ctx, "voice-asr", "解码开始 stage=" + stage
                + " tier=" + tier + " samples=" + samples.length
                + " hotwords=" + hwCount);
        long t0 = System.currentTimeMillis();
        OfflineRecognizer rec = recognizer(tier);
        OfflineStream stream = rec.createStream();
        try {
            if (tier == VoiceTier.ENHANCED) {
                // 逐句动态热词:只塞这一条流,不重建识别器
                stream.setOption("hotwords",
                        hotwords == null ? "" : hotwords);
            }
            stream.acceptWaveform(samples, 16000);
            rec.decode(stream);
            String text = rec.getResult(stream).text;
            text = text == null ? "" : text.trim();
            CrashLog.event(ctx, "voice-asr", "解码完成 stage=" + stage
                    + " decodeMs=" + (System.currentTimeMillis() - t0)
                    + " textLen=" + text.length());
            return text;
        } finally {
            stream.release();
        }
    }

    private synchronized void releaseRecognizerOnly() {
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
            recognizerTier = -1;
        }
    }

    public synchronized void release() {
        releaseEpoch++;
        cancelIdleRelease();
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
            recognizerTier = -1;
        }
        if (vad != null) {
            vad.release();
            vad = null;
        }
        vadFailedLen = -1;
        VoicePunct.release();
    }
}
