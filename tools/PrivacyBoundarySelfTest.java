import com.wulaxy.xueqingime.LogSanitizer;
import com.wulaxy.xueqingime.TranslateFreeGate;
import java.nio.file.Files;
import java.nio.file.Paths;

/** P1-9 隐私边界自测:免费翻译首次确认/可关闭 + 日志/异常消息脱敏接线。 */
public class PrivacyBoundarySelfTest {
    static void check(String what, boolean ok) {
        System.out.println(what + " -> " + ok);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object expect) {
        System.out.println(what + " -> " + got);
        if (expect == null ? got != null : !expect.equals(got)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        // ---------- 免费翻译兜底首次确认 ----------
        check("开启且未确认需要确认", TranslateFreeGate.needsConfirm(true, false));
        check("已确认不再问", !TranslateFreeGate.needsConfirm(true, true));
        check("已关闭不确认也不兜底", !TranslateFreeGate.needsConfirm(false, false));
        check("开启且已确认才允许免费兜底",
                TranslateFreeGate.allowFree(true, true));
        check("未确认不允许免费兜底",
                !TranslateFreeGate.allowFree(true, false));
        check("已关闭不允许免费兜底",
                !TranslateFreeGate.allowFree(false, true));
        check("有自有服务可翻译",
                TranslateFreeGate.canTranslate(true, false, false));
        check("无自有服务+开启+确认可翻译",
                TranslateFreeGate.canTranslate(false, true, true));
        check("无自有服务+未确认不可翻译",
                !TranslateFreeGate.canTranslate(false, true, false));
        check("无自有服务+已关闭不可翻译",
                !TranslateFreeGate.canTranslate(false, false, true));
        check("提示写明文本将发往第三方",
                TranslateFreeGate.NOTICE.contains("文本将发往第三方"));
        check("提示点名两个免费服务",
                TranslateFreeGate.NOTICE.contains("SimplyTranslate")
                        && TranslateFreeGate.NOTICE.contains("MyMemory"));
        check("未确认拦截文案可读",
                TranslateFreeGate.blockedMessage(true).contains("确认"));
        check("已关闭拦截文案可读",
                TranslateFreeGate.blockedMessage(false).contains("关闭"));

        // ---------- 日志/异常消息脱敏 ----------
        String s1 = LogSanitizer.sanitize(
                "GET https://api.example/x?text=你好世界&key=SECRET123&q=abc");
        check("URL text 参数脱敏", !s1.contains("你好世界")
                && s1.contains("text=***"));
        check("URL key 参数脱敏", !s1.contains("SECRET123")
                && s1.contains("key=***"));
        check("URL q 参数脱敏", !s1.contains("q=abc")
                && s1.contains("q=***"));
        String s2 = LogSanitizer.sanitize(
                "Authorization: Bearer sk-abcdef123456");
        check("Authorization/Bearer 密钥脱敏",
                !s2.contains("abcdef123456") && s2.contains("***"));
        String s2b = LogSanitizer.sanitize("Bearer sk-abcdef123456");
        check("Bearer 前缀脱敏", !s2b.contains("abcdef123456")
                && s2b.contains("Bearer ***"));
        String s2c = LogSanitizer.sanitize("sk-abcdef123456");
        check("sk- 密钥脱敏", !s2c.contains("abcdef123456")
                && s2c.contains("sk-***"));
        String s3 = LogSanitizer.sanitize(
                "{\"key\":\"abc123\",\"text\":\"私密内容\"}");
        check("JSON key/text 字段脱敏", !s3.contains("abc123")
                && !s3.contains("私密内容")
                && s3.contains("\"key\":\"***\""));
        eq("普通错误消息原样保留",
                LogSanitizer.sanitize("普通错误 HTTP 500"),
                "普通错误 HTTP 500");
        String shortMsg = LogSanitizer.shortMessage(
                "第一行\n第二行   多余空白 " + "x".repeat(300), 50);
        check("短摘要单行且截断", !shortMsg.contains("\n")
                && shortMsg.length() <= 51
                && shortMsg.endsWith("…"));

        // ---------- 源码接线 ----------
        String crash = src("src/com/wulaxy/xueqingime/CrashLog.java");
        check("CrashLog 写入异常/事件都过 LogSanitizer",
                crash.contains("LogSanitizer.sanitize(sw.toString())")
                        && crash.contains("LogSanitizer.sanitize(message)"));
        String translate = src("src/com/wulaxy/xueqingime/Translate.java");
        check("Translate 支持 allowFree 门控",
                translate.contains("boolean allowFree")
                        && translate.contains("if (!allowFree)"));
        check("Translate 异常/服务端消息脱敏",
                translate.contains("LogSanitizer.shortMessage"));
        check("自有服务失败时免费门控报错含免费兜底字样",
                translate.contains("免费兜底未开启或未确认,未发送文本;"));
        String polish = src("src/com/wulaxy/xueqingime/VoicePolish.java");
        check("VoicePolish 服务端报错脱敏",
                polish.contains("LogSanitizer.shortMessage"));
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        check("ImeService 翻译前检查免费确认门控",
                ime.contains("TranslateFreeGate.canTranslate(")
                        && ime.contains("TranslateFreeGate.allowFree(freeOn, acked)")
                        && ime.contains("Prefs.translateFreeAck(this)"));
        check("ImeService 点按错误行确认后重试",
                ime.contains("onTranslateErrorTap()")
                        && ime.contains("Prefs.setTranslateFreeAck(this, true)"));
        String settings = src("src/com/wulaxy/xueqingime/SettingsActivity.java");
        check("设置页有翻译免费兜底开关",
                settings.contains("\"翻译免费兜底\"")
                        && settings.contains("Prefs.translateFreeOn(this)")
                        && settings.contains("Prefs.setTranslateFreeOn(this, v)"));
        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        check("Prefs 存免费开关与确认且开关进备份",
                prefs.contains("\"translate_free_on\"")
                        && prefs.contains("\"translate_free_ack\"")
                        && prefs.contains("\"translate_free_on\","));
        System.out.println("PRIVACYBOUNDARY_SELFTEST_OK");
    }
}
