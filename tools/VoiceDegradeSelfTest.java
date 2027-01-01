import com.wulaxy.xueqingime.VoiceDegrade;
import com.wulaxy.xueqingime.VoiceTier;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * 语音降级提示自测(纯逻辑,不加载 native/模型):
 * 1) 增强模型未下回退基础、基础档标点未下/加载失败、识别模型全未下
 *    都给出明确文案,不静默;
 * 2) 两类降级同时出现合并成一条;无降级返回 null;
 * 3) 源码接线:ImeService 结果下排/非四行短提示/启动阻断提示,
 *    VoicePunct 记录加载失败状态。
 */
public class VoiceDegradeSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        System.out.println((cond ? "OK   " : "FAIL ") + what);
        if (!cond) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        boolean same = want == null ? got == null : want.equals(got);
        ok(same, what + " -> " + got);
    }

    public static void main(String[] args) throws Exception {
        // 1. 回退判定:只有「选增强、增强没下好、基础就绪」才算静默降级
        ok(VoiceDegrade.recognitionFallback(
                VoiceTier.ENHANCED, true, false), "增强未下回退基础");
        ok(!VoiceDegrade.recognitionFallback(
                VoiceTier.ENHANCED, false, false), "两档都没下不算回退");
        ok(!VoiceDegrade.recognitionFallback(
                VoiceTier.ENHANCED, true, true), "增强就绪不回退");
        ok(!VoiceDegrade.recognitionFallback(
                VoiceTier.BASIC, true, false), "基础档本就用基础");
        ok(!VoiceDegrade.recognitionFallback(
                VoiceTier.BASIC, false, true), "基础没下不静默回退增强");

        // 2. 标点不可用判定:未下载或加载失败都算
        ok(VoiceDegrade.punctUnavailable(true, false, false), "标点未下载");
        ok(VoiceDegrade.punctUnavailable(true, true, true), "标点加载失败");
        ok(!VoiceDegrade.punctUnavailable(true, true, false), "标点可用");
        ok(!VoiceDegrade.punctUnavailable(false, false, false),
                "密码框/增强档不需要本地标点不报");

        // 3. 启动阻断提示:按所选档明说缺哪档
        String bothMissing = VoiceDegrade.blockedNotice(
                VoiceTier.ENHANCED, false, false);
        ok(bothMissing != null && bothMissing.contains("增强")
                && bothMissing.contains("基础") && bothMissing.contains("去设置"),
                "增强档两档都缺:明说增强和基础");
        eq("增强没下但基础就绪不阻断",
                VoiceDegrade.blockedNotice(VoiceTier.ENHANCED, true, false),
                null);
        eq("增强就绪不阻断",
                VoiceDegrade.blockedNotice(VoiceTier.ENHANCED, false, true),
                null);
        String basicMissingEnhancedReady = VoiceDegrade.blockedNotice(
                VoiceTier.BASIC, false, true);
        ok(basicMissingEnhancedReady != null
                && basicMissingEnhancedReady.contains("基础")
                && basicMissingEnhancedReady.contains("增强")
                && basicMissingEnhancedReady.contains("去设置"),
                "基础档缺基础但增强就绪:明说缺基础且可切增强");
        String basicBothMissing = VoiceDegrade.blockedNotice(
                VoiceTier.BASIC, false, false);
        ok(basicBothMissing != null && basicBothMissing.contains("还没下载")
                && basicBothMissing.contains("去设置"),
                "基础档两档都缺:明说还没下载");
        eq("基础就绪不阻断",
                VoiceDegrade.blockedNotice(VoiceTier.BASIC, true, false),
                null);

        // 4. 结果区提示:无降级 null,单降级明确,双降级合并一条
        eq("一切正常不提示", VoiceDegrade.resultNotice(
                VoiceTier.ENHANCED, true, true, false, false, false), null);
        eq("基础档标点就绪不提示", VoiceDegrade.resultNotice(
                VoiceTier.BASIC, true, false, true, true, false), null);
        String fbOnly = VoiceDegrade.resultNotice(
                VoiceTier.ENHANCED, true, false, false, true, false);
        ok(fbOnly != null && fbOnly.contains("增强模型未下载")
                && fbOnly.contains("基础模型"), "增强回退基础单独提示");
        String punctMissing = VoiceDegrade.resultNotice(
                VoiceTier.BASIC, true, false, true, false, false);
        ok(punctMissing != null && punctMissing.contains("本地标点模型未下载")
                && punctMissing.contains("未加标点"), "标点未下载提示");
        String punctFailed = VoiceDegrade.resultNotice(
                VoiceTier.BASIC, true, false, true, true, true);
        ok(punctFailed != null && punctFailed.contains("加载失败")
                && punctFailed.contains("未加标点"), "标点加载失败提示");
        String both = VoiceDegrade.resultNotice(
                VoiceTier.ENHANCED, true, false, true, false, false);
        ok(both != null && both.contains("增强")
                && both.contains("标点") && both.contains("未加标点"),
                "增强回退+标点未下载合并一条");
        String bothFailed = VoiceDegrade.resultNotice(
                VoiceTier.ENHANCED, true, false, true, true, true);
        ok(bothFailed != null && bothFailed.contains("增强模型未下载")
                && bothFailed.contains("加载失败"), "增强回退+标点加载失败合并一条");
        eq("增强档自带标点不报标点缺失", VoiceDegrade.resultNotice(
                VoiceTier.ENHANCED, true, true, false, false, false), null);

        // 5. 源码接线:不静默提示接到界面与日志,标点记录加载失败
        String ime = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/ImeService.java")), "UTF-8");
        ok(ime.contains("VoiceDegrade.blockedNotice("),
                "启动阻断走 VoiceDegrade");
        ok(ime.contains("VoiceDegrade.resultNotice("),
                "结果降级走 VoiceDegrade");
        ok(ime.contains("voiceNotice = degradeNotice")
                && ime.contains("voiceNoticeSettings = degradeNotice != null"),
                "语音四行下排显示降级提示并可去设置");
        ok(ime.contains("Toast.makeText(this, degradeNotice,"),
                "非语音四行场景用短提示");
        ok(ime.contains("CrashLog.event(this, \"voice-degrade\""),
                "降级记日志标记不记原文");
        ok(ime.contains("VoicePunct.loadFailed()"),
                "标点加载失败状态接入提示");
        String punct = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/VoicePunct.java")), "UTF-8");
        ok(punct.contains("public static boolean loadFailed()")
                && punct.contains("loadFailed = true")
                && punct.contains("loadFailed = false"),
                "VoicePunct 记录/重置加载失败状态");

        System.out.println("VoiceDegradeSelfTest OK " + checks + " 项");
    }
}
