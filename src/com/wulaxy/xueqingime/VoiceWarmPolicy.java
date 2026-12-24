package com.wulaxy.xueqingime;

/**
 * 语音识别器热身/释放策略(纯逻辑,可自测)。
 *
 * 真机问题(0.0.68):安装后第一次语音转文字卡很久,后面好几次
 * 才正常。旧预热只建 OfflineRecognizer 不跑推理,首次真实解码
 * 才触发 ONNX 图优化、内存 arena 扩容、线程池启动和模型页调入,
 * 所以建好识别器第一次仍卡;闲置 5 分钟就释放,隔久了又冷启动。
 *
 * 策略:新建识别器后立刻跑一次短 dummy decode 把推理路径热透;
 * 闲置释放延到 30 分钟,并在系统内存压力时主动释放,不无上限
 * 常驻近 1GB 的增强模型。取舍:30 分钟内常驻多占内存,换隔一会
 * 再说话不冷启动;系统真缺内存时 onTrimMemory 先放,不等系统杀。
 */
public final class VoiceWarmPolicy {
    private VoiceWarmPolicy() {}

    /** 闲置释放基线(30 分钟档):最后一次使用/预热后 30 分钟没再动才释放。 */
    public static final long IDLE_RELEASE_MS = 30 * 60 * 1000L;

    /**
     * 0.0.71 三档常驻策略下的闲置释放时长:0=一直保留不排闲置释放;
     * 1=30 分钟(沿用 0.0.70),2=5 分钟(旧版激进档)。
     */
    public static long idleReleaseMs(int keepMode) {
        return ImeSettings.voiceKeepIdleMs(keepMode);
    }

    /** 是否允许闲置释放:一直保留或录音中都不放。 */
    public static boolean shouldReleaseOnIdle(int keepMode, boolean recording) {
        return !recording && idleReleaseMs(keepMode) > 0;
    }

    /**
     * 键盘呼出后预热延后:300ms 让首帧和候选先出来,又不像旧版
     * 1.2 秒那样用户立刻长按说话时撞上还没热完的识别器。
     */
    public static final long PREWARM_DELAY_MS = 300L;

    // ComponentCallbacks2 的 trim level 值(纯逻辑不引安卓类):
    static final int TRIM_RUNNING_CRITICAL = 15; // 前台进程内存告急
    static final int TRIM_UI_HIDDEN = 20;        // 界面隐藏(收键盘就会来)
    static final int TRIM_BACKGROUND = 40;       // 进程进后台 LRU

    /**
     * 内存压力时是否释放识别器:前台告急或进程进后台就放;
     * TRIM_UI_HIDDEN 收键盘每次都来,放了等于闲置策略白做,不放。
     */
    public static boolean shouldReleaseOnTrim(int level) {
        return level == TRIM_RUNNING_CRITICAL || level >= TRIM_BACKGROUND;
    }

    /** dummy 热身音频长度:1.2 秒,够编码器和解码器完整跑一遍。 */
    public static final int DUMMY_SAMPLES = 19200; // 1.2s @16kHz

    /**
     * 合成一段类语音音频给 dummy decode:四段带包络的谐波扫频,
     * 能量和频谱都像人声,不会被静音短路,编码器+解码器真跑。
     * 不含任何真实文本,不记日志内容、不上屏、不进学习。
     */
    public static float[] dummySamples() {
        float[] out = new float[DUMMY_SAMPLES];
        int burst = 3200;   // 每段 200ms
        int gap = 1600;     // 段间 100ms
        double[] base = {140, 180, 160, 200}; // 基频,像四声节
        for (int b = 0; b < base.length; b++) {
            int start = b * (burst + gap);
            for (int i = 0; i < burst && start + i < out.length; i++) {
                double t = i / 16000.0;
                double env = Math.sin(Math.PI * i / burst); // 两端渐入渐出
                double f0 = base[b] * (1.0 + 0.15 * Math.sin(2 * Math.PI * 5 * t));
                double v = Math.sin(2 * Math.PI * f0 * t)
                        + 0.6 * Math.sin(2 * Math.PI * f0 * 2.7 * t)
                        + 0.35 * Math.sin(2 * Math.PI * f0 * 5.1 * t)
                        + 0.15 * Math.sin(2 * Math.PI * f0 * 8.3 * t);
                out[start + i] = (float) (0.22 * env * v);
            }
        }
        return out;
    }

    /**
     * 空格波形是否变红,两种红不混:
     * 未录音时红=模型还没预热好(识别器建好+dummy热身完成才算好);
     * 录音中红只表示上滑取消区(recordAlert),预热状态不掺进来。
     * 没下模型/模型不完整时不红——那不是预热中,长按走现有
     * 「去设置下载」提示,一直红着只会误导。
     */
    public static boolean waveformRed(boolean recording, boolean modelReady,
            boolean warmedReady, boolean recordAlert) {
        if (recording) return recordAlert;
        return modelReady && !warmedReady;
    }

    /** ready 状态跟踪:只在变化时报 true,供回调刷新界面不轮询。 */
    public static final class ReadyTracker {
        private boolean ready;
        public synchronized boolean set(boolean value) {
            if (ready == value) return false;
            ready = value;
            return true;
        }
        public synchronized boolean isReady() { return ready; }
    }

    /**
     * 热身只跑一次的门:同一识别器(tier+模型代际)只 claim 成功
     * 一次,已热/热身中再来直接跳过;释放或换模型 reset 后可再热。
     * 热身失败 releaseClaim 允许下次预热重试,不把失败钉死。
     */
    public static final class WarmGate {
        private String claimedKey;

        public synchronized boolean tryClaim(String key) {
            if (key == null || key.equals(claimedKey)) return false;
            claimedKey = key;
            return true;
        }

        public synchronized void releaseClaim(String key) {
            if (key != null && key.equals(claimedKey)) claimedKey = null;
        }

        public synchronized void reset() {
            claimedKey = null;
        }

        public synchronized boolean isClaimed(String key) {
            return key != null && key.equals(claimedKey);
        }
    }
}
