import com.wulaxy.xueqingime.UpdateCheck;

/** 检查更新自测:版本比较 + Release JSON 解析 + 本地 mock 拉取。 */
public class UpdateCheckSelfTest {
    static int fail = 0;

    static void ok(boolean cond, String name) {
        if (!cond) { fail++; System.out.println("FAIL " + name); }
    }

    public static void main(String[] args) throws Exception {
        ok(UpdateCheck.isNewer("v0.0.41", "0.0.40"), "0.0.41>0.0.40");
        ok(!UpdateCheck.isNewer("0.0.40", "0.0.40"), "same not newer");
        ok(!UpdateCheck.isNewer("0.0.9", "0.0.40"), "0.0.9<0.0.40 numeric");
        ok(UpdateCheck.isNewer("1.0", "0.9.9"), "1.0>0.9.9");
        ok(!UpdateCheck.isNewer("v0.0.40", "v0.0.40"), "v prefix same");

        String json = "{\"tag_name\":\"v0.0.41\",\"body\":\"修了东西\","
                + "\"assets\":[{\"name\":\"notes.txt\",\"size\":10,"
                + "\"browser_download_url\":\"https://x/notes.txt\"},"
                + "{\"name\":\"snowTouch-0.0.41.apk\",\"size\":17728774,"
                + "\"browser_download_url\":\"https://github.com/wulaxy/"
                + "snowTouch/releases/download/v0.0.41/snowTouch-0.0.41.apk\"}]}";
        UpdateCheck.Release r = UpdateCheck.parseRelease(json);
        ok(r != null, "parse not null");
        if (r != null) {
            ok("0.0.41".equals(r.version), "version " + r.version);
            ok("snowTouch-0.0.41.apk".equals(r.apkName), "apk name");
            ok(r.apkSize == 17728774L, "apk size " + r.apkSize);
            ok(r.apkUrl.endsWith(".apk"), "apk url");
        }
        ok(UpdateCheck.parseRelease("{}") == null, "empty -> null");
        ok(UpdateCheck.parseRelease("not json") == null, "garbage -> null");
        UpdateCheck.Release noApk = UpdateCheck.parseRelease(
                "{\"tag_name\":\"v9.9.9\",\"assets\":[]}");
        ok(noApk != null && noApk.apkUrl.isEmpty(), "no apk asset");

        // 回归:ClipImageProvider 只能声明一次,两个 authority 分号并列。
        // 拆成两个 <provider> 声明同一类时系统只认第一个 authority,
        // 更新安装报 authority does not match 解析失败(0.0.42 真机)。
        try {
            String manifest = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("AndroidManifest.xml")),
                    java.nio.charset.StandardCharsets.UTF_8);
            int decl = manifest.split("android:name=\"\\.ClipImageProvider\"",
                    -1).length - 1;
            ok(decl == 1, "provider declared once, got " + decl);
            ok(manifest.contains("android:authorities=\"com.wulaxy."
                    + "xueqingime.clipimages;com.wulaxy.xueqingime.update\""),
                    "both authorities in one declaration");
        } catch (Exception e) {
            ok(false, "read AndroidManifest.xml: " + e);
        }


        // 跳转 Location 解析(网页查版主路,不走 API 限流)
        ok("0.0.45".equals(UpdateCheck.parseTagLocation(
                "https://github.com/wulaxy/snowTouch/releases/tag/v0.0.45")),
                "tag location");
        ok("0.0.45".equals(UpdateCheck.parseTagLocation(
                "/wulaxy/snowTouch/releases/tag/v0.0.45?x=1")),
                "tag location relative+query");
        ok(UpdateCheck.parseTagLocation(null) == null, "tag null");
        ok(UpdateCheck.parseTagLocation("https://github.com/login") == null,
                "tag non-release");
        ok(UpdateCheck.parseTagLocation(
                "https://github.com/a/b/releases/tag/nightly") == null,
                "tag non-numeric rejected");

        // ---- 本地 mock:fetchLatest 的 HTTP 行为 ----
        String[] seenHeaders = new String[3];
        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(
                        new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(task -> {
            Thread th = new Thread(task);
            th.setDaemon(true); // 不挡 JVM 退出
            return th;
        }));
        server.createContext("/", ex -> {
            seenHeaders[0] = ex.getRequestHeaders().getFirst("Accept");
            seenHeaders[1] = ex.getRequestHeaders().getFirst("User-Agent");
            seenHeaders[2] = ex.getRequestHeaders()
                    .getFirst("X-GitHub-Api-Version");
            String path = ex.getRequestURI().getPath();
            try {
                switch (path) {
                    case "/latest": {
                        byte[] body = json.getBytes(
                                java.nio.charset.StandardCharsets.UTF_8);
                        ex.sendResponseHeaders(200, body.length);
                        ex.getResponseBody().write(body);
                        break;
                    }
                    case "/none":
                        ex.sendResponseHeaders(404, -1);
                        break;
                    case "/big": {
                        byte[] body = new byte[2_100_000];
                        java.util.Arrays.fill(body, (byte) 'x');
                        ex.sendResponseHeaders(200, body.length);
                        ex.getResponseBody().write(body);
                        break;
                    }
                    case "/releases/latest":
                        ex.getResponseHeaders().set("Location",
                                "/wulaxy/snowTouch/releases/tag/v0.0.46");
                        ex.sendResponseHeaders(302, -1);
                        break;
                    case "/releases/download/v0.0.46/snowTouch-0.0.46.apk":
                        // HEAD 确认附件在:GitHub 真站回 302 到存储
                        ex.getResponseHeaders().set("Location",
                                "https://objects.example/x.apk");
                        ex.sendResponseHeaders(302, -1);
                        break;
                    case "/noasset/releases/latest":
                        ex.getResponseHeaders().set("Location",
                                "/wulaxy/snowTouch/releases/tag/v0.0.47");
                        ex.sendResponseHeaders(302, -1);
                        break;
                    case "/ratelimited":
                        ex.getResponseHeaders().set(
                                "X-RateLimit-Remaining", "0");
                        ex.sendResponseHeaders(403, -1);
                        break;
                    case "/forbidden":
                        ex.sendResponseHeaders(403, -1);
                        break;
                    case "/bad": {
                        byte[] body = "not json".getBytes(
                                java.nio.charset.StandardCharsets.UTF_8);
                        ex.sendResponseHeaders(200, body.length);
                        ex.getResponseBody().write(body);
                        break;
                    }
                    default:
                        ex.sendResponseHeaders(500, -1);
                }
            } finally {
                ex.close();
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            UpdateCheck.Release fetched =
                    UpdateCheck.fetchLatest(base + "/latest");
            ok("0.0.41".equals(fetched.version), "mock fetch version");
            ok("snowTouch-0.0.41.apk".equals(fetched.apkName),
                    "mock fetch apk name");
            ok("application/vnd.github+json".equals(seenHeaders[0]),
                    "Accept 头不变: " + seenHeaders[0]);
            ok(seenHeaders[1] != null
                    && seenHeaders[1].startsWith("snowTouch"),
                    "User-Agent 带 snowTouch: " + seenHeaders[1]);
            ok("2022-11-28".equals(seenHeaders[2]),
                    "API 版本头: " + seenHeaders[2]);
            // 网页跳转主路:不碰 API 也能查到版+附件地址
            UpdateCheck.Release web = UpdateCheck.fetchLatestFrom(
                    base + "/releases/latest", base + "/ratelimited");
            ok("0.0.46".equals(web.version), "web fetch version");
            ok("snowTouch-0.0.46.apk".equals(web.apkName), "web apk name");
            ok(web.apkUrl.equals(base
                    + "/releases/download/v0.0.46/snowTouch-0.0.46.apk"),
                    "web apk url " + web.apkUrl);
            // 网页路断了兜底 API;附件 HEAD 404 也兜底 API
            ok("0.0.41".equals(UpdateCheck.fetchLatestFrom(
                    base + "/broken/releases/latest",
                    base + "/latest").version), "web fail -> api");
            ok("0.0.41".equals(UpdateCheck.fetchLatestFrom(
                    base + "/noasset/releases/latest",
                    base + "/latest").version), "asset 404 -> api");
            ok(throwsWith(base + "/ratelimited", "限流"),
                    "403 限流说人话");
            ok(throwsWith(base + "/forbidden", "拒绝"),
                    "403 非限流说人话");
            ok(throwsWith(base + "/none", "还没有 Release"), "404 说明");
            ok(throwsWith(base + "/err", "HTTP 500"), "500 报错");
            ok(throwsWith(base + "/big", "太大"), "超 2MB 报错");
            ok(throwsWith(base + "/bad", "看不懂"), "坏 JSON 报错");
        } finally {
            server.stop(0);
        }

        if (fail > 0) { System.out.println("UPDATECHECK FAIL " + fail); System.exit(1); }
        System.out.println("UPDATECHECK OK");
    }

    static boolean throwsWith(String url, String needle) {
        try {
            UpdateCheck.fetchLatest(url);
            return false;
        } catch (Exception e) {
            return e.getMessage() != null && e.getMessage().contains(needle);
        }
    }
}
