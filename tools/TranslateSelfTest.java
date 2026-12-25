import com.sun.net.httpserver.HttpServer;
import com.wulaxy.xueqingime.Translate;
import com.wulaxy.xueqingime.TranslateCache;
import com.wulaxy.xueqingime.VoicePolish;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * 翻译自测:
 * 1) 免费兜底 SimplyTranslate(iciba) -> MyMemory 的成功/切换/全挂报错;
 * 2) 0.0.74 与纠错共用的多套服务列表:大模型/DeepL/微软/火山/腾讯
 *    按类型请求、按顺序故障转移、日志不含 Key/原文;
 * 3) 翻译结果 LRU 缓存(同一句重复译秒出)。
 * 全部走本地 mock,不联外网。
 */
public class TranslateSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object expect) {
        boolean ok = expect == null ? got == null : expect.equals(got);
        System.out.println((ok ? "OK  " : "FAIL") + " " + what
                + " -> " + got);
        if (!ok) throw new AssertionError(what + " got=" + got
                + " expect=" + expect);
    }

    // mock 模式:free 服务状态码/body
    static volatile int simplyCode = 200;
    static volatile String simplyBody =
            "{\"translated_text\":\"hello world\"}";
    static volatile String mmBody = "{\"responseStatus\":200,\"responseData\":"
            + "{\"translatedText\":\"hello from backup\"}}";
    static volatile String lastSimplyQuery;
    static volatile String lastUserAgent;
    static volatile String lastPath;
    static volatile String lastQuery;
    static volatile String lastAuth;
    static volatile String lastOcpKey;
    static volatile String lastOcpRegion;
    static volatile String lastTencentAction;
    static volatile String lastBody;
    static final List<String> paths = Collections.synchronizedList(
            new ArrayList<String>());

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread th = new Thread(task);
            th.setDaemon(true); // 不挡 JVM 退出
            return th;
        }));
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            lastPath = path;
            lastQuery = ex.getRequestURI().getRawQuery();
            lastUserAgent = ex.getRequestHeaders().getFirst("User-Agent");
            lastAuth = ex.getRequestHeaders().getFirst("Authorization");
            lastOcpKey = ex.getRequestHeaders()
                    .getFirst("Ocp-Apim-Subscription-Key");
            lastOcpRegion = ex.getRequestHeaders()
                    .getFirst("Ocp-Apim-Subscription-Region");
            lastTencentAction = ex.getRequestHeaders()
                    .getFirst("X-TC-Action");
            lastBody = new String(ex.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            paths.add(path);
            int code = 200;
            String body;
            if (path.startsWith("/api/translate")) {
                lastSimplyQuery = ex.getRequestURI().getRawQuery();
                code = simplyCode;
                body = simplyBody;
            } else if (path.equals("/get")) {
                body = mmBody;
            } else if (path.startsWith("/llm-bad")) {
                code = 500;
                body = "{\"error\":{\"message\":\"llm bad\"}}";
            } else if (path.startsWith("/llm-ok")) {
                body = "{\"choices\":[{\"message\":{\"content\":"
                        + "\"llm translated\"}}]}";
            } else if (path.startsWith("/fail")) {
                code = 500;
                body = "{\"error\":{\"message\":\"bad service\"}}";
            } else if (path.startsWith("/deepl")) {
                body = "{\"translations\":[{\"text\":\"deepl translated\"}]}";
            } else if (path.startsWith("/ms")) {
                body = "[{\"translations\":[{\"text\":\"ms translated\"}]}]";
            } else if (path.startsWith("/volc")) {
                body = "{\"Translation\":{\"Text\":\"volc translated\"}}";
            } else if (path.startsWith("/tencent")) {
                body = "{\"Response\":{\"TargetText\":\"tencent translated\"}}";
            } else {
                code = 404;
                body = "{\"error\":{\"message\":\"not found\"}}";
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            try {
                ex.sendResponseHeaders(code, bytes.length);
                ex.getResponseBody().write(bytes);
            } finally {
                ex.close();
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        String oldSimply = Translate.simplyBase;
        String oldMm = Translate.myMemoryBase;
        String oldDeepL = Translate.deepLBase;
        String oldMs = Translate.microsoftBase;
        String oldVolc = Translate.volcBase;
        String oldTencent = Translate.tencentBase;
        Translate.simplyBase = base;
        Translate.myMemoryBase = base;
        Translate.deepLBase = base + "/deepl";
        Translate.microsoftBase = base + "/ms";
        Translate.volcBase = base + "/volc";
        Translate.tencentBase = base + "/tencent";
        try {
            // ---------- 免费兜底原有行为 ----------
            String r = Translate.translate("你好世界", "zh-CN", "en");
            eq("主服务翻译成功", r, "hello world");
            check("请求参数带 engine/from/to",
                    lastSimplyQuery.contains("engine=iciba")
                            && lastSimplyQuery.contains("from=zh-CN")
                            && lastSimplyQuery.contains("to=en"));
            eq("User-Agent 不变", lastUserAgent, "XueqingIME/0.0.28");

            // 主服务 500 空 body -> 切备用
            simplyCode = 500;
            simplyBody = "";
            r = Translate.translate("你好世界", "zh-CN", "en");
            eq("主挂切备用", r, "hello from backup");

            // 主服务没结果 + 备用额度用完 -> 报错(外层包装信息)
            simplyCode = 200;
            simplyBody = "{}";
            mmBody = "{\"responseStatus\":429,\"responseData\":"
                    + "{\"translatedText\":\"MYMEMORY WARNING: quota\"}}";
            String msg = "";
            try {
                Translate.translate("你好世界", "zh-CN", "en");
            } catch (Exception e) {
                msg = e.getMessage();
            }
            check("全挂报错: " + msg, msg.contains("翻译服务连不上"));
            // 复位 free mock
            simplyCode = 200;
            simplyBody = "{\"translated_text\":\"hello world\"}";
            mmBody = "{\"responseStatus\":200,\"responseData\":"
                    + "{\"translatedText\":\"hello from backup\"}}";

            // ---------- 0.0.74 翻译缓存 LRU ----------
            eq("缓存键去首尾空白",
                    TranslateCache.key("zh-CN", "en", "  你好  "),
                    "zh-CN>en:你好");
            TranslateCache cache = new TranslateCache(2);
            cache.put("zh>en:你好", "hello");
            cache.put("zh>en:再见", "bye");
            eq("缓存命中", cache.get("zh>en:你好"), "hello");
            cache.put("zh>en:新句", "new");
            eq("超过容量逐出最久未用", cache.get("zh>en:再见"), null);
            eq("最近使用的还在", cache.get("zh>en:你好"), "hello");
            eq("新句也在", cache.get("zh>en:新句"), "new");
            eq("容量固定", cache.size(), 2);
            cache.put("zh>en:空", "  ");
            cache.put(null, "x");
            eq("空译文/空键不占缓存", cache.size(), 2);
            eq("默认容量", new TranslateCache().capacity(), 64);
            cache.clear();
            eq("清空缓存", cache.size(), 0);

            // ---------- 大模型(OpenAI 兼容) ----------
            VoicePolish.Provider llm = new VoicePolish.Provider(
                    "大模型74", VoicePolish.TYPE_LLM, base + "/llm-ok/",
                    "glm-test", "sk-llm74-secret", true);
            List<String> logs = new ArrayList<>();
            r = Translate.translateWithFailover(Collections.singletonList(llm),
                    "你好LLM", "zh-CN", "en",
                    (name, status, ms) -> logs.add(name + ":" + status));
            eq("大模型翻译结果", r, "llm translated");
            check("大模型走 chat/completions",
                    lastPath.startsWith("/llm-ok"));
            eq("大模型 Key 走 Bearer", lastAuth, "Bearer sk-llm74-secret");
            check("大模型请求带原文和翻译提示",
                    lastBody.contains("你好LLM") && lastBody.contains("翻译"));
            check("大模型日志成功且无 Key/原文",
                    logs.toString().contains("大模型74:success")
                            && !logs.toString().contains("sk-llm74-secret")
                            && !logs.toString().contains("你好LLM"));

            // ---------- DeepL ----------
            VoicePolish.Provider deepl = new VoicePolish.Provider(
                    "DeepL74", VoicePolish.TYPE_DEEPL, "", "", "dk74-secret", true);
            logs.clear();
            r = Translate.translateWithFailover(Collections.singletonList(deepl),
                    "你好DeepL", "zh-CN", "en",
                    (name, status, ms) -> logs.add(name + ":" + status));
            eq("DeepL 翻译结果", r, "deepl translated");
            check("DeepL 路径", lastPath.startsWith("/deepl/v2/translate"));
            eq("DeepL 鉴权头", lastAuth, "DeepL-Auth-Key dk74-secret");
            check("DeepL 表单带原文/目标语言",
                    lastBody.contains("target_lang=EN-US")
                            && lastBody.contains("source_lang=ZH")
                            && lastBody.contains("text="));
            check("DeepL 日志无 Key", !logs.toString().contains("dk74-secret"));
            // 单套测试连接
            eq("DeepL 测试连接", Translate.testConnection(deepl),
                    "deepl translated");

            // ---------- 微软 ----------
            VoicePolish.Provider ms = new VoicePolish.Provider(
                    "微软74", VoicePolish.TYPE_MICROSOFT, "", "eastasia",
                    "ms74-secret", true);
            logs.clear();
            r = Translate.translateWithFailover(Collections.singletonList(ms),
                    "你好微软", "zh-CN", "en",
                    (name, status, ms2) -> logs.add(name + ":" + status));
            eq("微软翻译结果", r, "ms translated");
            check("微软路径/参数", lastPath.startsWith("/ms/translate")
                    && lastQuery.contains("api-version=3.0")
                    && lastQuery.contains("from=zh-Hans")
                    && lastQuery.contains("to=en"));
            eq("微软订阅 Key 头", lastOcpKey, "ms74-secret");
            eq("微软区域头", lastOcpRegion, "eastasia");
            check("微软请求体带原文", lastBody.contains("你好微软"));
            check("微软日志无 Key", !logs.toString().contains("ms74-secret"));

            // ---------- 火山 ----------
            VoicePolish.Provider volc = new VoicePolish.Provider(
                    "火山74", VoicePolish.TYPE_VOLCENGINE, "", "",
                    "AK74:SK74-secret", true);
            logs.clear();
            r = Translate.translateWithFailover(Collections.singletonList(volc),
                    "你好火山", "zh-CN", "en",
                    (name, status, ms2) -> logs.add(name + ":" + status));
            eq("火山翻译结果", r, "volc translated");
            check("火山路径/查询",
                    lastPath.startsWith("/volc")
                            && lastQuery.contains("Action=TranslateText")
                            && lastQuery.contains("Version=2020-06-01"));
            check("火山 HMAC 鉴权",
                    lastAuth != null
                            && lastAuth.startsWith("HMAC-SHA256 Credential=AK74/"));
            check("火山请求体带原文/语言",
                    lastBody.contains("你好火山")
                            && lastBody.contains("\"SourceLanguage\":\"zh\"")
                            && lastBody.contains("\"TargetLanguage\":\"en\""));
            check("火山日志无 Key", !logs.toString().contains("SK74-secret"));

            // ---------- 腾讯 ----------
            VoicePolish.Provider tencent = new VoicePolish.Provider(
                    "腾讯74", VoicePolish.TYPE_TENCENT, "", "",
                    "SID74:SKEY74-secret", true);
            logs.clear();
            r = Translate.translateWithFailover(
                    Collections.singletonList(tencent),
                    "你好腾讯", "zh-CN", "en",
                    (name, status, ms2) -> logs.add(name + ":" + status));
            eq("腾讯翻译结果", r, "tencent translated");
            check("腾讯路径/Action",
                    lastPath.startsWith("/tencent")
                            && "TextTranslate".equals(lastTencentAction));
            check("腾讯 TC3 鉴权",
                    lastAuth != null
                            && lastAuth.startsWith("TC3-HMAC-SHA256 Credential=SID74/"));
            check("腾讯请求体带原文/语言",
                    lastBody.contains("你好腾讯")
                            && lastBody.contains("\"Source\":\"zh\"")
                            && lastBody.contains("\"Target\":\"en\""));
            check("腾讯日志无 Key", !logs.toString().contains("SKEY74-secret"));

            // ---------- 按列表顺序故障转移 + 日志脱敏 ----------
            VoicePolish.Provider badLlm = new VoicePolish.Provider(
                    "坏LLM74", VoicePolish.TYPE_LLM, base + "/llm-bad",
                    "m-bad", "sk-bad74-secret", true);
            VoicePolish.Provider badMs = new VoicePolish.Provider(
                    "坏微软74", VoicePolish.TYPE_MICROSOFT, base + "/fail-ms",
                    "", "ms-bad74-secret", true);
            logs.clear();
            paths.clear();
            r = Translate.translateWithFailover(
                    Arrays.asList(badLlm, badMs, tencent),
                    "原始故障转移Unique74", "zh-CN", "en",
                    (name, status, ms2) -> logs.add(name + ":" + status));
            eq("失败切下一套成功", r, "tencent translated");
            eq("按顺序试完坏两套再到腾讯",
                    logs.toString(),
                    "[坏LLM74:fail, 坏微软74:fail, 腾讯74:success]");
            check("日志不含任何 Key 和原文",
                    !logs.toString().contains("sk-bad74-secret")
                            && !logs.toString().contains("ms-bad74-secret")
                            && !logs.toString().contains("SKEY74-secret")
                            && !logs.toString().contains("原始故障转移Unique74"));

            // ---------- 付费全挂 -> 免费兜底 ----------
            VoicePolish.Provider allBad = new VoicePolish.Provider(
                    "全挂74", VoicePolish.TYPE_LLM, base + "/llm-bad",
                    "m", "sk-allbad74-secret", true);
            logs.clear();
            r = Translate.translateWithFailover(
                    Collections.singletonList(allBad),
                    "付费全挂Unique74", "zh-CN", "en",
                    (name, status, ms2) -> logs.add(name + ":" + status));
            eq("付费全挂用免费兜底", r, "hello world");
            check("兜底日志含付费失败和免费成功且无 Key/原文",
                    logs.toString().contains("全挂74:fail")
                            && logs.toString().contains("免费·SimplyTranslate:success")
                            && !logs.toString().contains("sk-allbad74-secret")
                            && !logs.toString().contains("付费全挂Unique74"));

            // ---------- 付费全挂 + Simply 挂 -> MyMemory 兜底 ----------
            simplyCode = 500;
            simplyBody = "";
            VoicePolish.Provider allBad2 = new VoicePolish.Provider(
                    "全挂74b", VoicePolish.TYPE_DEEPL, base + "/fail-deepl",
                    "", "dk-allbad74-secret", true);
            logs.clear();
            r = Translate.translateWithFailover(
                    Collections.singletonList(allBad2),
                    "二级兜底Unique74", "zh-CN", "en",
                    (name, status, ms2) -> logs.add(name + ":" + status));
            eq("再切 MyMemory", r, "hello from backup");
            check("二级兜底日志含三层",
                    logs.toString().contains("全挂74b:fail")
                            && logs.toString().contains("免费·SimplyTranslate:fail")
                            && logs.toString().contains("免费·MyMemory:success"));
            simplyCode = 200;
            simplyBody = "{\"translated_text\":\"hello world\"}";

        } finally {
            Translate.simplyBase = oldSimply;
            Translate.myMemoryBase = oldMm;
            Translate.deepLBase = oldDeepL;
            Translate.microsoftBase = oldMs;
            Translate.volcBase = oldVolc;
            Translate.tencentBase = oldTencent;
            server.stop(0);
        }
        System.out.println("TRANSLATE_SELFTEST_OK");
    }
}
