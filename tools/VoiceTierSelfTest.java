import com.k2fsa.sherpa.onnx.OfflineFunAsrNanoModelConfig;
import com.wulaxy.xueqingime.Prefs;
import com.wulaxy.xueqingime.VoiceTier;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Paths;

/** 语音两档回归:档位逻辑、增强文件清单、JNI 配置字段、设置页入口。 */
public class VoiceTierSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        ok(VoiceTier.clamp(0) == VoiceTier.BASIC, "0=基础");
        ok(VoiceTier.clamp(1) == VoiceTier.ENHANCED, "1=增强");
        ok(VoiceTier.clamp(9) == VoiceTier.BASIC, "乱值回基础");
        ok(VoiceTier.next(VoiceTier.BASIC) == VoiceTier.ENHANCED, "基础切增强");
        ok(VoiceTier.next(VoiceTier.ENHANCED) == VoiceTier.BASIC, "增强切基础");
        ok(VoiceTier.effective(VoiceTier.ENHANCED, true, false)
                == VoiceTier.BASIC, "增强没下好回退基础");
        ok(VoiceTier.effective(VoiceTier.ENHANCED, false, true)
                == VoiceTier.ENHANCED, "增强就绪用增强");
        ok(VoiceTier.needsLocalPunct(VoiceTier.BASIC), "基础叠本地标点");
        ok(!VoiceTier.needsLocalPunct(VoiceTier.ENHANCED), "增强自带标点不叠");

        ok(Prefs.FUN_FILES.length == 6 && Prefs.FUN_SIZES.length == 6,
                "增强 6 文件");
        long sum = 0;
        for (long s : Prefs.FUN_SIZES) sum += s;
        ok(sum == Prefs.FUN_TOTAL, "增强总大小对账 " + sum);
        ok(Prefs.FUN_BASE.startsWith("https://huggingface.co/csukuangfj/"),
                "增强直链官方转换仓");

        // JNI 配置字段名/类型钉死(手写类,写错真机才崩)
        for (String f : new String[]{"encoderAdaptor", "llm", "embedding",
                "tokenizer", "hotwords"}) {
            Field field = OfflineFunAsrNanoModelConfig.class.getField(f);
            ok(field.getType() == String.class, "funasrNano." + f + " String");
        }
        ok(OfflineFunAsrNanoModelConfig.class.getField("itn").getType()
                == boolean.class, "funasrNano.itn boolean");

        String settings = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/SettingsActivity.java")), "UTF-8");
        ok(settings.contains("语音模型") && settings.contains("下载增强")
                && settings.contains("删除增强模型"), "设置页两档可选可删");
        String engine = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/VoiceEngine.java")), "UTF-8");
        ok(engine.contains("mc.funasrNano") && engine.contains("downloadEnhanced"),
                "引擎接增强档");
        String prefs = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/Prefs.java")), "UTF-8");
        ok(prefs.contains("\"voice_tier\""), "档位随完全体备份");

        System.out.println("VoiceTierSelfTest OK " + checks + " 项");
    }
}
