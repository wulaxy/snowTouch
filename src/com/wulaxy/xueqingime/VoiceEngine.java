package com.wulaxy.xueqingime;

import android.content.Context;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineFunAsrNanoModelConfig;
import com.k2fsa.sherpa.onnx.OfflineParaformerModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;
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
    private OnlineRecognizer onlineRecognizer;
    private int onlineGen = -1;
    private int onlineActive; // 正在使用的流式会话数,归零前不释放 onlineRecognizer
    private boolean onlineReleasePending;
    private Vad vad;
    private int vadGen = -1;
    private long vadFailedLen = -1; // VAD 加载失败时的模型大小,换文件才重试
    // 闲置释放基线 30 分钟(0.0.70);0.0.71 起由「语音模型常驻」三档
    // 决定实际闲置时长(0=不排闲置释放,30 分钟,5 分钟)。
    // 系统内存压力时由 ImeService.onTrimMemory 主动释放,不无上限
    // 常驻近 1GB 增强模型。策略见 VoiceWarmPolicy。
    static final long IDLE_RELEASE_MS = VoiceWarmPolicy.IDLE_RELEASE_MS;
    // 同进程内活着的引擎与录音守卫:设置页改档位/切换模型时立即生效。
    private static volatile VoiceEngine liveEngine;
    private static volatile java.util.function.BooleanSupplier recordingGuard;

    public static void setRecordingGuard(
            java.util.function.BooleanSupplier guard) {
        recordingGuard = guard;
    }

    private static boolean isRecording() {
        java.util.function.BooleanSupplier g = recordingGuard;
        return g != null && g.getAsBoolean();
    }

    /**
     * 设置页切换「语音模型常驻」档位后立即生效:取消旧定时器,
     * 一直保留不放;30/5 分钟档按最后活动时间重排。录音中不放也不排,
     * 录音结束会按当前档位重新安排。
     */
    public static void applyKeepPolicy() {
        VoiceEngine e = liveEngine;
        if (e == null) return;
        synchronized (e) {
            e.cancelIdleRelease();
            if (isRecording()) return;
            int keep = Prefs.voiceModelKeep(e.ctx);
            if (keep == ImeSettings.VOICE_KEEP_ALWAYS) {
                CrashLog.event(e.ctx, "voice-keep", "切换为一直保留");
                return;
            }
            e.scheduleIdleRelease();
            CrashLog.event(e.ctx, "voice-keep", "切换常驻档位=" + keep);
        }
    }

    /** 切换识别模型时释放常驻模型(录音中不放),下次按需重建。 */
    public static void onModelSwitched() {
        VoiceEngine e = liveEngine;
        if (e == null || isRecording()) return;
        CrashLog.event(e.ctx, "voice-keep", "切换模型释放识别器");
        e.release();
    }

    private final VoiceWarmPolicy.WarmGate warmGate =
            new VoiceWarmPolicy.WarmGate();
    private boolean firstRealDecodeDone; // 本代识别器是否已跑过真实解码
    // ready=识别器建好且 dummy 热身(或真实解码)完成;释放/重建回未ready。
    // 状态变化回调通知界面刷新空格波形颜色,不靠轮询。
    public interface ReadyListener { void onReadyChanged(boolean ready); }
    private final VoiceWarmPolicy.ReadyTracker readyTracker =
            new VoiceWarmPolicy.ReadyTracker();
    private volatile ReadyListener readyListener;

    public void setReadyListener(ReadyListener listener) {
        readyListener = listener;
    }

    public boolean isWarmedReady() { return readyTracker.isReady(); }

    private void setWarmedReady(boolean ready) {
        if (readyTracker.set(ready)) {
            ReadyListener listener = readyListener;
            if (listener != null) listener.onReadyChanged(ready);
        }
    }
    private android.os.Handler idleHandler;
    private volatile int releaseEpoch;
    private boolean prewarming;
    private long lastActiveMs; // 最后一次语音使用/预热时间,算闲置剩余时长
    private final Runnable idleRelease;

    public VoiceEngine(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.idleRelease = () -> {
            if (isRecording() || !VoiceWarmPolicy.shouldReleaseOnIdle(
                    Prefs.voiceModelKeep(ctx), false)) {
                return; // 录音中或已改为一直保留:不放
            }
            CrashLog.event(this.ctx, "voice-idle", "闲置释放识别器");
            release();
        };
        liveEngine = this;
    }

    public boolean modelReady() {
        return Prefs.voiceReady(ctx);
    }

    /** 离线识别实际生效档;流式档走 openOnline,不在离线路径返回。 */
    public int effectiveTier() {
        return VoiceStreamPolicy.effectiveTier(Prefs.voiceTier(ctx),
                Prefs.modelReady(ctx), Prefs.funReady(ctx),
                Prefs.streamReady(ctx), false);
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
            ModelDownload.download(Prefs.funBase(ctx) + Prefs.FUN_FILES[i],
                    Prefs.funFile(ctx, i), "增强" + names[i],
                    Prefs.FUN_SIZES[i], Prefs.FUN_SHA256[i], force, pr);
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

    /** 只下载流式 Paraformer 模型(encoder/decoder/tokens),不捆绑 VAD/标点。后台调用。 */
    public void downloadStream(Progress progress, boolean force)
            throws IOException {
        File dir = Prefs.streamDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        // 重新下载前先撤掉旧完成标记:中途失败/半成品不能误判已就绪
        Prefs.streamDoneFile(ctx).delete();
        long[] base = {0};
        ModelDownload.Progress pr = cumulative(progress, base, Prefs.STREAM_TOTAL);
        String[] names = {"编码器", "解码器", "词表"};
        if (!force && Prefs.streamReady(ctx)) {
            if (progress != null) {
                progress.onProgress("流式模型", Prefs.STREAM_TOTAL, Prefs.STREAM_TOTAL);
            }
        } else for (int i = 0; i < Prefs.STREAM_FILES.length; i++) {
            ModelDownload.download(Prefs.streamBase(ctx) + Prefs.STREAM_FILES[i],
                    Prefs.streamFile(ctx, i), "流式" + names[i],
                    Prefs.STREAM_SIZES[i], Prefs.STREAM_SHA256[i], force, pr);
            base[0] += Prefs.STREAM_SIZES[i];
        }
        java.io.File done = Prefs.streamDoneFile(ctx);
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
        ModelDownload.download(Prefs.tokensUrl(ctx), Prefs.tokensFile(ctx),
                "tokens", Prefs.TOKENS_SIZE, Prefs.TOKENS_SHA256, force, p);
        base[0] += Prefs.TOKENS_SIZE;
        ModelDownload.download(Prefs.modelUrl(ctx), Prefs.modelFile(ctx),
                "基础模型", Prefs.MODEL_SIZE, Prefs.MODEL_SHA256, force, p);
        Prefs.modelGeneration++;
        release();
    }

    /** 只下载 Silero VAD 切段组件(两档共享)。后台调用。 */
    public void downloadVad(Progress progress, boolean force) throws IOException {
        File dir = Prefs.modelDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        ModelDownload.download(Prefs.vadUrl(ctx), Prefs.vadFile(ctx),
                "VAD", Prefs.VAD_SIZE, Prefs.VAD_SHA256, force,
                progress == null ? null
                        : (what, done, total) -> progress.onProgress(what, done, total));
        Prefs.modelGeneration++;
        release();
    }

    /** 只下载本地标点组件(基础档用,增强档自带标点)。后台调用。 */
    public void downloadPunct(Progress progress, boolean force) throws IOException {
        File dir = Prefs.modelDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("建模型目录失败");
        ModelDownload.download(Prefs.punctUrl(ctx), Prefs.punctFile(ctx),
                "本地标点", Prefs.PUNCT_SIZE, Prefs.PUNCT_SHA256, force,
                progress == null ? null
                        : (what, done, total) -> progress.onProgress(what, done, total));
        Prefs.modelGeneration++;
        release();
    }

    /** 标记最后一次语音活动,供「闲置 N 分钟释放」按剩余时长计时。 */
    private synchronized void markActive() {
        lastActiveMs = System.currentTimeMillis();
        cancelIdleRelease();
    }

    /** 取消闲置释放(开始使用语音/键盘呼出/释放时调用)。 */
    public synchronized void cancelIdleRelease() {
        if (idleHandler != null) idleHandler.removeCallbacks(idleRelease);
    }

    /** 安排闲置释放(最后一次语音使用/预热后调用);一直保留/录音中不排。 */
    public synchronized void scheduleIdleRelease() {
        cancelIdleRelease();
        int keep = Prefs.voiceModelKeep(ctx);
        if (!VoiceWarmPolicy.shouldReleaseOnIdle(keep, isRecording())) return;
        long idleMs = VoiceWarmPolicy.idleReleaseMs(keep);
        long base = lastActiveMs > 0 ? lastActiveMs : System.currentTimeMillis();
        long delay = Math.max(0L, idleMs - (System.currentTimeMillis() - base));
        if (idleHandler == null) {
            idleHandler = new android.os.Handler(
                    android.os.Looper.getMainLooper());
        }
        idleHandler.postDelayed(idleRelease, delay);
    }

    /** 后台预热: 提前建识别器/VAD/标点, 键盘呼出或长按说话时不用等加载。失败只记日志不崩。 */
    public void prewarm() {
        if (!modelReady()) return;
        markActive();
        synchronized (this) {
            if (prewarming) return;
            prewarming = true;
        }
        final int epoch = releaseEpoch;
        Thread prewarmThread = new Thread(() -> {
            // 预热延后 300ms 才启动(见 ImeService),首帧已出来;
            // 用接近正常优先级尽快热完,旧版低优先级拖太久,用户
            // 立刻长按说话时正好撞上没热完的识别器。
            Thread.currentThread().setPriority(Thread.NORM_PRIORITY - 1);
            boolean ok = false;
            try {
                CrashLog.event(ctx, "voice-prewarm",
                        "开始 selected=" + Prefs.voiceTier(ctx)
                                + " offlineTier=" + effectiveTier());
                if (epoch == releaseEpoch) {
                    if (Prefs.voiceTier(ctx) == VoiceTier.STREAM
                            && Prefs.streamReady(ctx)) {
                        onlineRecognizer();
                        warmUp(VoiceTier.STREAM);
                    } else {
                        recognizer();
                        // 只建识别器不够:首次真实解码才触发 ONNX 图优化/
                        // arena 扩容/线程池/模型页调入。新建后立刻跑一次
                        // dummy decode 热透推理路径,已热不重复。
                        warmUp(effectiveTier());
                    }
                }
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
            int punctTier = Prefs.voiceTier(ctx) == VoiceTier.STREAM
                    ? VoiceTier.STREAM : effectiveTier();
            if (epoch == releaseEpoch
                    && VoiceTier.needsLocalPunct(punctTier)) {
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

    /**
     * dummy 热身:合成类语音短音频真跑一遍编码器+解码器,绕开
     * 学习/热词/上屏,不记文本。只在识别器新建后跑一次(WarmGate
     * 按 tier+模型代际去重);失败只记日志并放行下次重试,不崩。
     * 全程持 VoiceEngine 锁与真实解码互斥(sherpa 识别器不保证
     * 并发 decode 安全);录音采集不拿这把锁,不挡录音。
     */
    private void warmUp(int tier) {
        synchronized (this) {
            if (tier == VoiceTier.STREAM) {
                if (onlineRecognizer == null) return;
                String key = tier + ":" + onlineGen;
                if (!warmGate.tryClaim(key)) {
                    CrashLog.event(ctx, "voice-warm",
                            "已热跳过 tier=" + tier);
                    return;
                }
                long t0 = System.currentTimeMillis();
                OnlineStream stream = null;
                try {
                    float[] dummy = VoiceWarmPolicy.dummySamples();
                    stream = onlineRecognizer.createStream();
                    stream.acceptWaveform(dummy, 16000);
                    stream.inputFinished();
                    stream.setOption("is_final", "1");
                    int guard = 0;
                    while (onlineRecognizer.isReady(stream) && guard++ < 1000) {
                        onlineRecognizer.decode(stream);
                    }
                    String text = onlineRecognizer.getResult(stream).text;
                    setWarmedReady(true);
                    CrashLog.event(ctx, "voice-warm", "dummy流式热身完成 tier="
                            + tier + " samples=" + dummy.length
                            + " warmMs=" + (System.currentTimeMillis() - t0)
                            + " textLen=" + (text == null ? 0 : text.length()));
                } catch (Throwable e) {
                    warmGate.releaseClaim(key);
                    CrashLog.write(ctx, "voice-warm", e);
                } finally {
                    if (stream != null) {
                        try { stream.release(); } catch (Throwable ignored) {}
                    }
                }
                return;
            }
            if (recognizer == null || recognizerTier != tier) return;
            String key = tier + ":" + recognizerGen;
            if (!warmGate.tryClaim(key)) {
                CrashLog.event(ctx, "voice-warm",
                        "已热跳过 tier=" + tier);
                return;
            }
            long t0 = System.currentTimeMillis();
            OfflineStream stream = null;
            try {
                float[] dummy = VoiceWarmPolicy.dummySamples();
                stream = recognizer.createStream();
                if (tier == VoiceTier.ENHANCED) {
                    stream.setOption("hotwords", "");
                }
                stream.acceptWaveform(dummy, 16000);
                recognizer.decode(stream);
                String text = recognizer.getResult(stream).text;
                setWarmedReady(true);
                CrashLog.event(ctx, "voice-warm", "dummy热身完成 tier="
                        + tier + " samples=" + dummy.length
                        + " warmMs=" + (System.currentTimeMillis() - t0)
                        + " textLen=" + (text == null ? 0 : text.length()));
            } catch (Throwable e) {
                warmGate.releaseClaim(key); // 失败不钉死,下次预热重试
                CrashLog.write(ctx, "voice-warm", e);
            } finally {
                if (stream != null) {
                    try { stream.release(); } catch (Throwable ignored) {}
                }
            }
        }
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
            setWarmedReady(false);
            long buildT0 = System.currentTimeMillis();
            recognizer = new OfflineRecognizer(null, config);
            CrashLog.event(ctx, "voice-asr", "识别器建好 buildMs="
                    + (System.currentTimeMillis() - buildT0));
            recognizerTier = tier;
            recognizerGen = Prefs.modelGeneration;
        }
        return recognizer;
    }

    private synchronized OnlineRecognizer onlineRecognizer() {
        if (onlineRecognizer != null && onlineGen != Prefs.modelGeneration
                && onlineActive == 0) {
            releaseOnlineRecognizerLocked();
        }
        if (onlineRecognizer == null) {
            if (!Prefs.streamReady(ctx)) {
                throw new IllegalStateException("流式模型文件不完整, 去设置里重新下载");
            }
            OnlineRecognizerConfig config = new OnlineRecognizerConfig();
            config.featConfig.sampleRate = 16000;
            config.featConfig.featureDim = 80;
            config.modelConfig.paraformer = new OnlineParaformerModelConfig();
            config.modelConfig.paraformer.encoder =
                    Prefs.streamFile(ctx, 0).getAbsolutePath();
            config.modelConfig.paraformer.decoder =
                    Prefs.streamFile(ctx, 1).getAbsolutePath();
            config.modelConfig.tokens =
                    Prefs.streamFile(ctx, 2).getAbsolutePath();
            config.modelConfig.numThreads = 4;
            config.modelConfig.provider = "cpu";
            config.modelConfig.debug = false;
            config.modelConfig.modelType = "paraformer";
            config.decodingMethod = "greedy_search";
            config.maxActivePaths = 4;
            config.enableEndpoint = false;
            CrashLog.event(ctx, "voice-asr", "建流式识别器");
            setWarmedReady(false);
            long buildT0 = System.currentTimeMillis();
            onlineRecognizer = new OnlineRecognizer(null, config);
            CrashLog.event(ctx, "voice-asr", "流式识别器建好 buildMs="
                    + (System.currentTimeMillis() - buildT0));
            onlineGen = Prefs.modelGeneration;
        }
        return onlineRecognizer;
    }

    /** 开一条流式会话流(录音中喂 PCM,松手同一流定稿)。 */
    public synchronized OnlineEngine openOnline() {
        if (!Prefs.streamReady(ctx)) {
            throw new IllegalStateException("流式模型文件不完整, 去设置里重新下载");
        }
        OnlineRecognizer rec = onlineRecognizer();
        OnlineStream stream = rec.createStream("");
        onlineActive++;
        return new OnlineEngine(rec, stream);
    }

    /** 流式引擎适配:所有 native 调用与离线/释放共用 VoiceEngine 锁,串行不抢。 */
    public final class OnlineEngine implements VoiceStreamSession.Engine {
        private final OnlineRecognizer rec;
        private final OnlineStream stream;
        private boolean released;

        OnlineEngine(OnlineRecognizer rec, OnlineStream stream) {
            this.rec = rec;
            this.stream = stream;
        }

        @Override
        public void accept(float[] samples, int sampleRate) {
            synchronized (VoiceEngine.this) {
                if (released) return;
                stream.acceptWaveform(samples, sampleRate);
            }
        }

        @Override
        public boolean isReady() {
            synchronized (VoiceEngine.this) {
                return !released && rec.isReady(stream);
            }
        }

        @Override
        public void decode() {
            synchronized (VoiceEngine.this) {
                if (!released) rec.decode(stream);
            }
        }

        @Override
        public String resultText() {
            synchronized (VoiceEngine.this) {
                if (released) return "";
                String t = rec.getResult(stream).text;
                return t == null ? "" : t.trim();
            }
        }

        @Override
        public String finish() {
            synchronized (VoiceEngine.this) {
                if (released) return "";
                stream.inputFinished();
                stream.setOption("is_final", "1");
                int guard = 0;
                while (rec.isReady(stream) && guard++ < 10000) {
                    rec.decode(stream);
                }
                String t = rec.getResult(stream).text;
                return t == null ? "" : t.trim();
            }
        }

        @Override
        public void release() {
            synchronized (VoiceEngine.this) {
                if (released) return;
                released = true;
                try { stream.release(); } catch (Throwable ignored) {}
                onlineActive = Math.max(0, onlineActive - 1);
                if (onlineActive == 0
                        && (onlineReleasePending
                                || onlineGen != Prefs.modelGeneration)) {
                    releaseOnlineRecognizerLocked();
                    warmGate.reset();
                    setWarmedReady(false);
                }
            }
        }
    }

    private void releaseOnlineRecognizerLocked() {
        if (onlineRecognizer != null) {
            try { onlineRecognizer.release(); } catch (Throwable ignored) {}
            onlineRecognizer = null;
        }
        onlineGen = -1;
        onlineReleasePending = false;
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
        markActive();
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
        markActive();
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
        long buildMs = System.currentTimeMillis() - t0;
        // 真实解码本身就热透推理路径,标记已热,预热不再补 dummy
        warmGate.tryClaim(tier + ":" + recognizerGen);
        boolean firstReal = !firstRealDecodeDone;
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
            firstRealDecodeDone = true;
            setWarmedReady(true); // 真实解码跑完同样算热透
            CrashLog.event(ctx, "voice-asr", "解码完成 stage=" + stage
                    + " buildMs=" + buildMs
                    + " decodeMs=" + (System.currentTimeMillis() - t0)
                    + " firstReal=" + firstReal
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
        warmGate.reset();
        firstRealDecodeDone = false;
        setWarmedReady(false);
        if (onlineActive == 0) {
            releaseOnlineRecognizerLocked();
        } else {
            onlineReleasePending = true;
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
        warmGate.reset();
        firstRealDecodeDone = false;
        setWarmedReady(false);
        VoicePunct.release();
        if (onlineActive == 0) {
            releaseOnlineRecognizerLocked();
        } else {
            onlineReleasePending = true;
        }
    }

    /** 服务销毁:释放模型并清掉静态实例引用。 */
    public void destroy() {
        release();
        if (liveEngine == this) liveEngine = null;
    }
}
