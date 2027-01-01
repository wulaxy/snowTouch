import com.wulaxy.xueqingime.ImeSettings;
import com.wulaxy.xueqingime.VoiceWarmPolicy;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * 语音模型常驻三档自测:默认闲置 30 分钟释放、仍可选一直保留;
 * 纯逻辑档位/闲置释放判定 + 源码接线断言(Prefs 备份、VoiceEngine
 * 策略与录音守卫、SettingsActivity 立即生效、ImeService 释放时机)。
 */
public class VoiceModelKeepSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        String prefsPkg = "src/com/wulaxy/xueqingime/";

        // 三档取值:一直保留仍可选,默认改为闲置 30 分钟释放
        ok(ImeSettings.VOICE_KEEP_LABELS.length == 3, "三档标签");
        ok(ImeSettings.VOICE_KEEP_LABELS[0].equals("一直保留"), "档0=一直保留");
        ok(ImeSettings.VOICE_KEEP_LABELS[1].equals("闲置30分钟释放"), "档1=闲置30分钟释放");
        ok(ImeSettings.VOICE_KEEP_LABELS[2].equals("闲置5分钟释放"), "档2=闲置5分钟释放");
        ok(ImeSettings.VOICE_KEEP_DEFAULT == ImeSettings.VOICE_KEEP_30M,
                "默认闲置30分钟释放");
        ok(ImeSettings.VOICE_KEEP_DEFAULT != ImeSettings.VOICE_KEEP_ALWAYS,
                "默认不再一直保留");
        ok(ImeSettings.voiceKeepIdleMs(ImeSettings.VOICE_KEEP_DEFAULT)
                == 30 * 60 * 1000L, "默认档闲置时长 30 分钟");
        ok(ImeSettings.VOICE_KEEP_SUBS.length == 3, "每档副标题齐全");
        ok(ImeSettings.voiceKeepIdleMs(ImeSettings.VOICE_KEEP_ALWAYS) == 0L,
                "一直保留无闲置定时器");
        ok(ImeSettings.voiceKeepIdleMs(ImeSettings.VOICE_KEEP_30M)
                == 30 * 60 * 1000L, "30分钟档");
        ok(ImeSettings.voiceKeepIdleMs(ImeSettings.VOICE_KEEP_5M)
                == 5 * 60 * 1000L, "5分钟档");
        ok(ImeSettings.clampVoiceKeep(-9) == 0
                && ImeSettings.clampVoiceKeep(99) == 2, "怪值钳制");
        ok(ImeSettings.nextIndex(2, 3) == 0, "三档循环回头");

        // 闲置释放判定:默认 30 分钟空闲放;一直保留空闲也不放;录音中一律不放
        ok(VoiceWarmPolicy.shouldReleaseOnIdle(
                ImeSettings.VOICE_KEEP_DEFAULT, false), "默认档空闲会释放");
        ok(!VoiceWarmPolicy.shouldReleaseOnIdle(
                ImeSettings.VOICE_KEEP_ALWAYS, false), "一直保留空闲也不放");
        ok(VoiceWarmPolicy.shouldReleaseOnIdle(
                ImeSettings.VOICE_KEEP_30M, false), "30分钟档空闲可放");
        ok(VoiceWarmPolicy.shouldReleaseOnIdle(
                ImeSettings.VOICE_KEEP_5M, false), "5分钟档空闲可放");
        ok(!VoiceWarmPolicy.shouldReleaseOnIdle(
                ImeSettings.VOICE_KEEP_30M, true), "30分钟档录音中不放");
        ok(!VoiceWarmPolicy.shouldReleaseOnIdle(
                ImeSettings.VOICE_KEEP_5M, true), "5分钟档录音中不放");
        ok(VoiceWarmPolicy.idleReleaseMs(ImeSettings.VOICE_KEEP_ALWAYS) == 0L,
                "策略时长 0=不排闲置释放");

        // 0.0.70 不回退:30 分钟基线、内存守卫、预热红条语义不变
        ok(VoiceWarmPolicy.IDLE_RELEASE_MS == 30 * 60 * 1000L,
                "30分钟基线常量保留");
        ok(VoiceWarmPolicy.shouldReleaseOnTrim(15)
                && !VoiceWarmPolicy.shouldReleaseOnTrim(20)
                && VoiceWarmPolicy.shouldReleaseOnTrim(40),
                "onTrimMemory 现有守卫不变");
        ok(VoiceWarmPolicy.waveformRed(false, true, false, false)
                && !VoiceWarmPolicy.waveformRed(false, true, true, false)
                && VoiceWarmPolicy.waveformRed(true, true, false, true),
                "空格红条逻辑不变");

        // Prefs:三档持久化 + 完全体备份 + 旧备份无此项回默认(30 分钟释放)
        String prefs = src(prefsPkg + "Prefs.java");
        ok(prefs.contains("\"voice_model_keep\""), "设置键 voice_model_keep");
        ok(prefs.contains("sp(c).getInt(\"voice_model_keep\","
                + " ImeSettings.VOICE_KEEP_DEFAULT)"), "读档默认走 VOICE_KEEP_DEFAULT");
        ok(prefs.contains("\"voice_tier\", \"voice_model_keep\"}"),
                "键进完全体备份列表");
        ok(prefs.contains("!(keepObj instanceof Number)")
                && prefs.contains("ed.putInt(\"voice_model_keep\","
                        + " ImeSettings.VOICE_KEEP_DEFAULT)"),
                "旧备份缺项/非法值回默认闲置30分钟释放");
        ok(prefs.contains("VoiceEngine.applyKeepPolicy()"),
                "恢复备份后立即生效");

        // VoiceEngine:按档位动态排闲置、立即生效、录音守卫、切模型/销毁释放
        String engine = src(prefsPkg + "VoiceEngine.java");
        ok(engine.contains("VoiceWarmPolicy.IDLE_RELEASE_MS"),
                "沿用 30 分钟基线常量");
        ok(engine.contains("VoiceWarmPolicy.shouldReleaseOnIdle("),
                "闲置释放走三档策略判定");
        ok(engine.contains("VoiceWarmPolicy.idleReleaseMs(keep)"),
                "闲置时长按当前档位取");
        ok(engine.contains("lastActiveMs"), "按最后活动时间算剩余闲置");
        ok(engine.contains("markActive()"), "预热/使用更新活动时间");
        ok(engine.contains("VoiceEngine.setRecordingGuard")
                || engine.contains("setRecordingGuard("),
                "提供录音守卫注册");
        ok(engine.contains("public static void applyKeepPolicy()"),
                "切换选项立即生效入口");
        ok(engine.contains("public static void onModelSwitched()"),
                "切换模型释放入口");
        ok(engine.contains("if (liveEngine == this) liveEngine = null;"),
                "服务销毁清静态引用");

        // ImeService:内存告急守卫与录音条件保留,注册录音守卫/销毁释放
        String ime = src(prefsPkg + "ImeService.java");
        ok(ime.contains("if (voice != null && !recording")
                && ime.contains("VoiceWarmPolicy.shouldReleaseOnTrim(level)"),
                "内存告急守卫保留且录音中不放");
        ok(ime.contains("VoiceEngine.setRecordingGuard(() -> recording)"),
                "录音守卫接线");
        ok(ime.contains("voice.destroy()"), "服务销毁释放模型");
        ok(ime.contains("warmAlert") && ime.contains("refreshSpaceWaveform"),
                "空格红条接线保留");

        // SettingsActivity:三档循环行 + 立即生效 + 切模型释放
        String settings = src(prefsPkg + "SettingsActivity.java");
        ok(settings.contains("cycleRowDyn(voiceSec, \"语音模型常驻\""),
                "设置页新增语音模型常驻");
        ok(settings.contains("ImeSettings.VOICE_KEEP_LABELS")
                && settings.contains("ImeSettings.VOICE_KEEP_SUBS"),
                "标签/副标题沿用现有设置风格");
        ok(settings.contains("VoiceEngine.applyKeepPolicy()"),
                "点选后立即生效");
        ok(settings.contains("VoiceEngine.onModelSwitched()"),
                "切换模型释放接线");
        ok(settings.contains("按顺序依次试")
                && src(prefsPkg + "VoicePolish.java")
                        .contains("resolveBackupProviders"),
                "0.0.70 纠错多套故障转移保留");

        System.out.println("VoiceModelKeepSelfTest OK " + checks + " 项");
    }
}
