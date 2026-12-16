import com.sun.net.httpserver.HttpServer;
import com.wulaxy.xueqingime.Translate;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

/**
 * 翻译自测:本地 mock 两个服务,测主服务成功、主挂切备用、
 * 备用额度用完与全挂的报错,以及请求参数/User-Agent。
 */
public class TranslateSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    // mock 模式:simply 的状态码/body,MyMemory 的 body
    static int simplyCode = 200;
    static String simplyBody = "{\"translated_text\":\"hello world\"}";
    static String mmBody = "{\"responseStatus\":200,\"responseData\":"
            + "{\"translatedText\":\"hello from backup\"}}";
    static String lastSimplyQuery;
    static String lastUserAgent;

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
            lastUserAgent = ex.getRequestHeaders().getFirst("User-Agent");
            int code;
            String body;
            if (path.startsWith("/api/translate")) {
                lastSimplyQuery = ex.getRequestURI().getRawQuery();
                code = simplyCode;
                body = simplyBody;
            } else {
                code = 200;
                body = mmBody;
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
        Translate.simplyBase = base;
        Translate.myMemoryBase = base;
        try {
            String r = Translate.translate("你好世界", "zh-CN", "en");
            check("主服务翻译成功: " + r, "hello world".equals(r));
            check("请求参数带 engine/from/to",
                    lastSimplyQuery.contains("engine=iciba")
                            && lastSimplyQuery.contains("from=zh-CN")
                            && lastSimplyQuery.contains("to=en"));
            check("User-Agent 不变", "XueqingIME/0.0.28".equals(lastUserAgent));

            // 主服务 500 空 body -> 切备用
            simplyCode = 500;
            simplyBody = "";
            r = Translate.translate("你好世界", "zh-CN", "en");
            check("主挂切备用: " + r, "hello from backup".equals(r));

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
        } finally {
            Translate.simplyBase = oldSimply;
            Translate.myMemoryBase = oldMm;
            server.stop(0);
        }
        System.out.println("TRANSLATE_SELFTEST_OK");
    }
}
