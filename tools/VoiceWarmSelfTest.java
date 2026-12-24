import com.wulaxy.xueqingime.VoiceWarmPolicy;

import java.nio.file.Files;
import java.nio.file.Paths;

/** 语音热身/释放策略回归:热身只跑一次、闲置与内存压力释放、预热时机。 */
public class VoiceWarmSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        // 闲置释放 30 分钟,不再 5 分钟激进释放
        ok(VoiceWarmPolicy.IDLE_RELEASE_MS == 30 * 60 * 1000L,
                "闲置释放 30 分钟");
        // 预热延后 300ms:不抢首帧,又不拖到用户长按才热
        ok(VoiceWarmPolicy.PREWARM_DELAY_MS == 300L, "预热延后 300ms");
        ok(VoiceWarmPolicy.PREWARM_DELAY_MS < 1200L, "比旧版 1.2 秒早");

        // 内存压力释放:前台告急/进后台放,收键盘 UI_HIDDEN 不放
        ok(VoiceWarmPolicy.shouldReleaseOnTrim(15), "RUNNING_CRITICAL 放");
        ok(!VoiceWarmPolicy.shouldReleaseOnTrim(20), "UI_HIDDEN 不放");
        ok(VoiceWarmPolicy.shouldReleaseOnTrim(40), "BACKGROUND 放");
        ok(VoiceWarmPolicy.shouldReleaseOnTrim(80), "COMPLETE 放");
        ok(!VoiceWarmPolicy.shouldReleaseOnTrim(5), "RUNNING_MODERATE 不放");
        ok(!VoiceWarmPolicy.shouldReleaseOnTrim(10), "RUNNING_LOW 不放");

        // dummy 音频:1.2 秒、有真实能量不被静音短路、不过载
        float[] dummy = VoiceWarmPolicy.dummySamples();
        ok(dummy.length == 19200, "dummy 1.2 秒 " + dummy.length);
        double sum = 0;
        float peak = 0;
        int nonzero = 0;
        for (float v : dummy) {
            sum += (double) v * v;
            peak = Math.max(peak, Math.abs(v));
            if (v != 0f) nonzero++;
        }
        double rms = Math.sqrt(sum / dummy.length);
        ok(rms > 0.03, "dummy RMS 像人声不被静音短路 rms=" + rms);
        ok(peak < 0.9f, "dummy 不过载 peak=" + peak);
        ok(nonzero > dummy.length / 2, "dummy 大半非零 " + nonzero);
        // 确定性:两次生成一致,不带随机
        float[] again = VoiceWarmPolicy.dummySamples();
        ok(java.util.Arrays.equals(dummy, again), "dummy 确定性生成");

        // 热身门:同一识别器只 claim 一次,换代可再热,失败可重试
        VoiceWarmPolicy.WarmGate gate = new VoiceWarmPolicy.WarmGate();
        ok(gate.tryClaim("1:0"), "首次 claim 成功");
        ok(!gate.tryClaim("1:0"), "同代重复 claim 跳过");
        ok(gate.isClaimed("1:0"), "已热标记在");
        ok(gate.tryClaim("1:1"), "换模型代际可再热");
        gate.releaseClaim("1:1");
        ok(gate.tryClaim("1:1"), "失败放行后可重试");
        gate.reset();
        ok(gate.tryClaim("1:1"), "释放 reset 后可再热");
        ok(!gate.tryClaim(null), "空 key 不 claim");

        // 波形红两种含义不混:未录音红=预热中,录音中红=取消区
        ok(VoiceWarmPolicy.waveformRed(false, true, false, false),
                "未录音没热好波形红");
        ok(!VoiceWarmPolicy.waveformRed(false, true, true, false),
                "热好恢复正常色");
        ok(!VoiceWarmPolicy.waveformRed(false, false, false, false),
                "没下模型不红不误导");
        ok(!VoiceWarmPolicy.waveformRed(true, true, false, false),
                "录音中没热好也不红");
        ok(VoiceWarmPolicy.waveformRed(true, true, false, true),
                "录音中取消区红");
        ok(VoiceWarmPolicy.waveformRed(true, true, true, true),
                "录音中热好取消区照样红");

        // ready 跟踪:只在变化时报,回调刷新不轮询
        VoiceWarmPolicy.ReadyTracker tracker =
                new VoiceWarmPolicy.ReadyTracker();
        ok(!tracker.isReady(), "初始未ready");
        ok(!tracker.set(false), "未ready重复设置不报变化");
        ok(tracker.set(true) && tracker.isReady(), "热好报变化");
        ok(!tracker.set(true), "ready重复设置不报变化");
        ok(tracker.set(false) && !tracker.isReady(), "释放回未ready报变化");

        // 接线钉死:预热跑 dummy、日志分段计时、trim 释放、延后常量
        String engine = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/VoiceEngine.java")), "UTF-8");
        ok(engine.contains("warmUp(effectiveTier())"), "预热后跑 dummy 热身");
        ok(engine.contains("dummySamples()"), "dummy 用合成类语音");
        ok(engine.contains("warmMs=") && engine.contains("buildMs=")
                && engine.contains("firstReal="), "日志分段计时齐");
        ok(engine.contains("VoiceWarmPolicy.IDLE_RELEASE_MS"),
                "闲置释放走策略常量");
        String ime = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/ImeService.java")), "UTF-8");
        ok(ime.contains("VoiceWarmPolicy.PREWARM_DELAY_MS"),
                "键盘呼出预热延后走策略常量");
        ok(!ime.contains("delayedPrewarm, 1200"), "旧 1.2 秒延后已去掉");
        ok(engine.contains("setWarmedReady(true)")
                && engine.contains("setWarmedReady(false)")
                && engine.contains("ReadyListener"),
                "ready 状态变化回调已接线");
        ok(ime.contains("warmAlert") && ime.contains("refreshSpaceWaveform")
                && ime.contains("setReadyListener"),
                "空格波形预热红已接线");
        ok(ime.contains("onTrimMemory")
                && ime.contains("shouldReleaseOnTrim"),
                "内存压力释放已接线");

        System.out.println("VoiceWarmSelfTest OK " + checks + " 项");
    }
}
