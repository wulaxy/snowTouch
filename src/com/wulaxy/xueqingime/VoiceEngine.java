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
    private Vad vad;
    private long vadFailedLen = -1; // VAD 加载失败时的模型大小,换文件才重试

    public VoiceEngine(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public boolean modelReady() {
        return Prefs.voiceReady(ctx);
    }

    public int effectiveTier() {
        return Prefs.effectiveTier(ctx);
    }

    /** 下载增强档 Fun-ASR-Nano(约 948MB,6 文件)+共享 VAD,续传。后台调用。 */
    public void downloadEnhanced(Progress progress, boolean force)
            throws IOException {
        File dir = Prefs.funTokenizerDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        ModelDownload.Progress pr = progress == null ? null
                : (what, done, total) -> progress.onProgress(what, done, total);
        String[] names = {"编码器", "语言模型", "词嵌入",
                "分词表", "分词器", "词表"};
        for (int i = 0; i < Prefs.FUN_FILES.length; i++) {
            ModelDownload.download(Prefs.FUN_BASE + Prefs.FUN_FILES[i],
                    Prefs.funFile(ctx, i), "增强" + names[i],
                    Prefs.FUN_SIZES[i], force, pr);
        }
        try {
            ModelDownload.download(Prefs.VAD_URL, Prefs.vadFile(ctx),
                    "VAD", Prefs.VAD_SIZE, force, pr);
        } catch (IOException e) {
            release();
            throw new IOException("增强模型已下好,但" + e.getMessage(), e);
        }
        release();
    }

    /**
     * 下载识别模型+tokens(约 243MB)、Silero VAD(约 0.6MB)、
     * 本地标点(约 75.5MB),断点续传。在后台线程调用。
     * force=false:已下好的文件跳过,残文件(.part)接着下;
     * force=true:重新下载(仍续传已有残文件,下满校验后才替换旧模型,
     * 中途失败旧模型还能用)。VAD/标点下载失败不连累已下好的识别
     * 模型:先释放旧实例再抛错,设置页点「继续下载」只补这两件。
     */
    public void downloadModel(Progress progress, boolean force) throws IOException {
        File dir = Prefs.modelDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        ModelDownload.Progress p = progress == null ? null
                : (what, done, total) -> progress.onProgress(what, done, total);
        ModelDownload.download(Prefs.TOKENS_URL, Prefs.tokensFile(ctx),
                "tokens", Prefs.TOKENS_SIZE, force, p);
        ModelDownload.download(Prefs.MODEL_URL, Prefs.modelFile(ctx),
                "模型", Prefs.MODEL_SIZE, force, p);
        IOException extraError = null;
        try {
            ModelDownload.download(Prefs.VAD_URL, Prefs.vadFile(ctx),
                    "VAD", Prefs.VAD_SIZE, force, p);
        } catch (IOException e) {
            extraError = e;
        }
        // 标点精确大小未知(PUNCT_SIZE=0),已下好时自己跳过,免得每次重下
        if (force || !Prefs.punctReady(ctx)) {
            try {
                ModelDownload.download(Prefs.PUNCT_URL, Prefs.punctFile(ctx),
                        "标点模型", Prefs.PUNCT_SIZE, force, p);
            } catch (IOException e) {
                if (extraError == null) extraError = e;
            }
        }
        release();
        if (extraError != null) {
            throw new IOException("识别模型已下好,但" + extraError.getMessage(),
                    extraError);
        }
    }

    /** 后台预热: 提前建识别器/VAD/标点, 点停止时不用等加载。失败只记日志不崩。 */
    public void prewarm() {
        if (!modelReady()) return;
        new Thread(() -> {
            try {
                recognizer();
            } catch (Throwable e) {
                CrashLog.write(ctx, "voice-prewarm", e);
            }
            try {
                if (Prefs.vadReady(ctx)) vad();
            } catch (Throwable e) {
                CrashLog.write(ctx, "voice-vad-prewarm", e);
                vadFailedLen = Prefs.vadFile(ctx).length();
            }
            if (VoiceTier.needsLocalPunct(effectiveTier())) {
                VoicePunct.prewarm(ctx);
            }
        }, "voice-prewarm").start();
    }

    private synchronized OfflineRecognizer recognizer() {
        int tier = effectiveTier();
        if (recognizer != null && recognizerTier != tier) release();
        if (recognizer == null) {
            if (!modelReady()) {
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
                // 个人短语当热词:常说的话增强档优先认对
                mc.funasrNano.hotwords = Prefs.phrasesRaw(ctx)
                        .replace('\n', ',');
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
            recognizer = new OfflineRecognizer(null, config);
            recognizerTier = tier;
        }
        return recognizer;
    }

    private synchronized Vad vad() {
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
    public String transcribe(float[] samples) {
        OfflineRecognizer rec = recognizer();
        OfflineStream stream = rec.createStream();
        try {
            stream.acceptWaveform(samples, 16000);
            rec.decode(stream);
            String text = rec.getResult(stream).text;
            return text == null ? "" : text.trim();
        } finally {
            stream.release();
        }
    }

    public synchronized void release() {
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
