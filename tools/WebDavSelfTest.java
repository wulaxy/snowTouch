import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.wulaxy.xueqingime.ClipboardData;
import com.wulaxy.xueqingime.WebDavClient;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * WebDAV 自测:无参数时起本地 mock 服务器(内存存储+Basic Auth 校验),
 * 带参数时对外部地址跑(旧用法)。覆盖 MKCOL/PUT/GET/DELETE、图片
 * 往返、同 host 重定向跟随、跨 host 重定向不带密码跟。
 */
public class WebDavSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    // ---- mock 状态 ----
    static final Map<String, byte[]> files = new HashMap<>();
    static final Set<String> folders = new HashSet<>();
    static final List<String> log = new ArrayList<>();
    static String lastUserAgent;
    static String lastPutContentType;
    static int port;

    static void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        lastUserAgent = ex.getRequestHeaders().getFirst("User-Agent");
        synchronized (log) {
            log.add(method + " " + path + " auth=" + (auth != null));
        }
        byte[] reqBody = ex.getRequestBody().readAllBytes();
        try {
            if (path.startsWith("/redir-same/")) {
                ex.getResponseHeaders().set("Location",
                        "/dav/" + path.substring("/redir-same/".length()));
                ex.sendResponseHeaders(302, -1);
                return;
            }
            if (path.startsWith("/redir-cross/")) {
                // localhost 与 127.0.0.1 是不同 host 字符串,模拟跨域
                ex.getResponseHeaders().set("Location",
                        "http://localhost:" + port + "/dav/"
                                + path.substring("/redir-cross/".length()));
                ex.sendResponseHeaders(302, -1);
                return;
            }
            String expect = "Basic " + Base64.getEncoder().encodeToString(
                    "user@example.com:app-password"
                            .getBytes(StandardCharsets.UTF_8));
            if (!expect.equals(auth)) {
                ex.sendResponseHeaders(401, -1);
                return;
            }
            switch (method) {
                case "MKCOL":
                    if (!folders.add(path)) {
                        ex.sendResponseHeaders(405, -1);
                    } else {
                        ex.sendResponseHeaders(201, -1);
                    }
                    break;
                case "PUT": {
                    lastPutContentType = ex.getRequestHeaders()
                            .getFirst("Content-Type");
                    String ifMatch = ex.getRequestHeaders().getFirst("If-Match");
                    byte[] cur = files.get(path);
                    String curEtag = cur == null ? null
                            : "\"" + cur.length + "-" + java.util.Arrays.hashCode(cur) + "\"";
                    if (ifMatch != null && !ifMatch.equals(curEtag)) {
                        ex.sendResponseHeaders(412, -1);
                        break;
                    }
                    files.put(path, reqBody);
                    ex.sendResponseHeaders(201, -1);
                    break;
                }
                case "GET": {
                    byte[] data = files.get(path);
                    if (data == null) {
                        ex.sendResponseHeaders(404, -1);
                    } else {
                        ex.getResponseHeaders().set("ETag",
                                "\"" + data.length + "-"
                                        + java.util.Arrays.hashCode(data) + "\"");
                        // 分块响应,覆盖 chunked 读取路径
                        ex.sendResponseHeaders(200, 0);
                        ex.getResponseBody().write(data);
                    }
                    break;
                }
                case "DELETE":
                    files.remove(path);
                    ex.sendResponseHeaders(204, -1);
                    break;
                default:
                    ex.sendResponseHeaders(405, -1);
            }
        } finally {
            ex.close();
        }
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = null;
        String base;
        if (args.length > 0) {
            base = args[0];
        } else {
            server = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", WebDavSelfTest::handle);
            server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread th = new Thread(task);
            th.setDaemon(true); // 不挡 JVM 退出
            return th;
        }));
            server.start();
            port = server.getAddress().getPort();
            base = "http://127.0.0.1:" + port + "/dav/";
            System.out.println("mock WebDAV: " + base);
        }
        try {
            run(base, server != null);
        } finally {
            if (server != null) server.stop(0);
        }
        System.out.println("WEBDAV_SELFTEST_OK");
    }

    static void run(String base, boolean mock) throws Exception {
        WebDavClient c = new WebDavClient(base, "user@example.com", "app-password");
        System.out.println("test: " + c.testConnection());

        List<ClipboardData.Entry> local = Arrays.asList(
                new ClipboardData.Entry("你好 \"世界\"\n第二行", 2000, "phone"),
                new ClipboardData.Entry("旧条目", 1000, "phone"));
        int code = c.upload(ClipboardData.toJson(local, "phone"));
        System.out.println("upload HTTP " + code);

        String got = c.download();
        List<ClipboardData.Entry> back = ClipboardData.fromJson(got);
        System.out.println("download 条目=" + back.size() + " 首条=" + back.get(0).text.replace("\n", "/"));
        if (back.size() != 2 || !back.get(0).text.startsWith("你好")) {
            throw new AssertionError("往返不一致");
        }

        // 合并:远端新条目 + 本地同文更新时间
        List<ClipboardData.Entry> merged = ClipboardData.merge(back, Arrays.asList(
                new ClipboardData.Entry("电脑复制的", 3000, "pc"),
                new ClipboardData.Entry("旧条目", 4000, "pc")));
        System.out.println("merged=" + merged.size() + " 顺序=" + merged.get(0).text
                + "," + merged.get(1).text + "," + merged.get(2).text);
        if (merged.size() != 3 || !"旧条目".equals(merged.get(0).text)) {
            throw new AssertionError("合并逻辑不对");
        }

        WebDavClient bad = new WebDavClient(base, "user@example.com", "wrong");
        System.out.println("bad-auth test: " + bad.testConnection());

        if (!mock) return;

        check("User-Agent 不变", "XueqingIME/1.0".equals(lastUserAgent));
        check("PUT Content-Type 是 json",
                lastPutContentType != null
                        && lastPutContentType.startsWith("application/json"));

        // ETag 条件写:多设备同时同步不互相覆盖
        WebDavClient.RemoteFile rf = c.downloadFile(WebDavClient.FILE);
        check("下载带ETag", rf != null && rf.etag != null);
        c.uploadFile(WebDavClient.FILE, rf.body + " ", rf.etag);
        boolean conflict = false;
        try {
            c.uploadFile(WebDavClient.FILE, "stale", rf.etag);
        } catch (WebDavClient.ConflictException e) {
            conflict = true;
        }
        check("旧ETag条件写412冲突", conflict);
        // 总体备份文件独立于 clipboard.json
        c.uploadFile(WebDavClient.BACKUP_FILE, "{\"backup\":1}", null);
        check("backup.json往返", c.downloadFile(WebDavClient.BACKUP_FILE)
                .body.contains("backup"));

        // 图片往返 + 上限 + 删除
        byte[] img = new byte[5000];
        for (int i = 0; i < img.length; i++) img[i] = (byte) (i % 251);
        c.uploadImage("a.png", img, "image/png");
        check("图片上传 Content-Type", "image/png".equals(lastPutContentType));
        byte[] imgBack = c.downloadImage("a.png", 10000);
        check("图片往返一致", Arrays.equals(img, imgBack));
        check("图片超上限返回 null", c.downloadImage("a.png", 100) == null);
        check("图片不存在返回 null", c.downloadImage("nope.png", 10000) == null);
        c.deleteImage("a.png");
        check("图片删除后不存在", c.downloadImage("a.png", 10000) == null);

        // 同 host 重定向:跟随且带密码,能下到内容
        WebDavClient redir = new WebDavClient(
                "http://127.0.0.1:" + port + "/redir-same/",
                "user@example.com", "app-password");
        String viaRedir = redir.download();
        check("同 host 重定向跟随下载", viaRedir != null
                && viaRedir.contains("你好"));

        // 跨 host 重定向:不跟,密码不泄漏到异 host
        int before;
        synchronized (log) { before = log.size(); }
        WebDavClient cross = new WebDavClient(
                "http://127.0.0.1:" + port + "/redir-cross/",
                "user@example.com", "app-password");
        boolean threw = false;
        try {
            cross.download();
        } catch (IOException e) {
            threw = e.getMessage().contains("302");
        }
        check("跨 host 重定向不跟随(报 302)", threw);
        synchronized (log) {
            check("跨 host 只发了第一跳,没往异 host 发请求",
                    log.size() == before + 1);
        }
    }
}
