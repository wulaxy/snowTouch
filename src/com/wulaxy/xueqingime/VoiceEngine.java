package com.wulaxy.xueqingime;

import android.content.Context;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineParaformerModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import java.io.File;
import java.io.IOException;

/** 本地 Paraformer 语音:模型下载到应用私有目录,sherpa-onnx 离线整句识别。 */
public class VoiceEngine {
    public interface Progress {
        void onProgress(String what, long done, long total);
    }

    private final Context ctx;
    private OfflineRecognizer recognizer;

    public VoiceEngine(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public boolean modelReady() {
        return Prefs.modelReady(ctx);
    }

    /**
     * 下载模型+tokens(约 243MB),断点续传。在后台线程调用。
     * force=false:已下好的文件跳过,残文件(.part)接着下;
     * force=true:重新下载(仍续传已有残文件,下满校验后才替换旧模型,
     * 中途失败旧模型还能用)。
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
        release();
    }

    /** 后台预热: 提前建识别器, 点停止时不用等加载模型。失败只记日志不崩。 */
    public void prewarm() {
        if (!modelReady()) return;
        new Thread(() -> {
            try {
                recognizer();
            } catch (Throwable e) {
                CrashLog.write(ctx, "voice-prewarm", e);
            }
        }, "voice-prewarm").start();
    }

    private synchronized OfflineRecognizer recognizer() {
        if (recognizer == null) {
            if (!modelReady()) {
                throw new IllegalStateException("模型文件不完整, 去设置里重新下载");
            }
            OfflineRecognizerConfig config = new OfflineRecognizerConfig();
            config.featConfig.sampleRate = 16000;
            config.featConfig.featureDim = 80;
            OfflineModelConfig mc = config.modelConfig;
            mc.paraformer = new OfflineParaformerModelConfig();
            mc.paraformer.model = Prefs.modelFile(ctx).getAbsolutePath();
            mc.tokens = Prefs.tokensFile(ctx).getAbsolutePath();
            mc.modelType = "paraformer";
            mc.numThreads = 4;
            mc.provider = "cpu";
            mc.debug = false;
            recognizer = new OfflineRecognizer(null, config);
        }
        return recognizer;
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
        }
    }
}
