import com.wulaxy.xueqingime.DownloadPolicy;
import com.wulaxy.xueqingime.ModelDownload;
import com.wulaxy.xueqingime.Prefs;
import com.wulaxy.xueqingime.UpdateCheck;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Random;

/** P1-10 供应链边界自测:HTTPS 强制/重定向不降级、镜像代理显式改写、SHA-256/大小校验、失败可见。 */
public class DownloadPolicySelfTest {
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

    static boolean isSha256(String s) {
        return s != null && s.matches("[0-9a-f]{64}");
    }

    public static void main(String[] args) throws Exception {
        // ---------- URL/重定向策略 ----------
        check("https 地址允许", DownloadPolicy.isAllowedUrl(
                "https://huggingface.co/a/model.onnx"));
        check("非回环 http 禁止", !DownloadPolicy.isAllowedUrl(
                "http://huggingface.co/a/model.onnx"));
        check("本机回环 http 放行(桌面自测)",
                DownloadPolicy.isAllowedUrl("http://127.0.0.1:8080/x")
                        && DownloadPolicy.isAllowedUrl("http://localhost/x"));
        check("ftp/file 禁止", !DownloadPolicy.isAllowedUrl("ftp://x/y")
                && !DownloadPolicy.isAllowedUrl("file:///c:/x"));
        check("https→https 重定向允许", DownloadPolicy.redirectAllowed(
                "https://huggingface.co/a", "https://cdn-lfs.example/b"));
        check("https→http 降级禁止", !DownloadPolicy.redirectAllowed(
                "https://huggingface.co/a", "http://cdn.example/b"));
        check("https→ftp 禁止", !DownloadPolicy.redirectAllowed(
                "https://huggingface.co/a", "ftp://cdn.example/b"));
        check("回环 http→https 允许", DownloadPolicy.redirectAllowed(
                "http://127.0.0.1:1/a", "https://cdn.example/b"));
        check("非回环 http→http 禁止", !DownloadPolicy.redirectAllowed(
                "http://example.com/a", "http://example.com/b"));
        check("回环 http→回环 http 放行(自测 mock)", DownloadPolicy.redirectAllowed(
                "http://127.0.0.1:1/a", "http://127.0.0.1:1/b"));

        // ---------- 镜像/代理显式填写,不静默改源 ----------
        eq("空镜像不改写", DownloadPolicy.rewriteHfMirror(
                "https://huggingface.co/r/f", ""),
                "https://huggingface.co/r/f");
        eq("https 镜像替换 HF 主机前缀", DownloadPolicy.rewriteHfMirror(
                "https://huggingface.co/r/f", "https://hf-mirror.com/"),
                "https://hf-mirror.com/r/f");
        eq("http 镜像非法不生效(不静默改源)", DownloadPolicy.rewriteHfMirror(
                "https://huggingface.co/r/f", "http://hf-mirror.com"),
                "https://huggingface.co/r/f");
        eq("非 HF 地址不被镜像改", DownloadPolicy.rewriteHfMirror(
                "https://github.com/a/b", "https://hf-mirror.com"),
                "https://github.com/a/b");
        eq("空代理不改写", DownloadPolicy.rewriteGithubProxy(
                "https://github.com/a/b", ""),
                "https://github.com/a/b");
        eq("https 代理前缀拼接 GitHub 地址",
                DownloadPolicy.rewriteGithubProxy(
                        "https://github.com/a/b", "https://ghproxy.example"),
                "https://ghproxy.example/https://github.com/a/b");
        eq("http 代理非法不生效", DownloadPolicy.rewriteGithubProxy(
                "https://github.com/a/b", "http://ghproxy.example"),
                "https://github.com/a/b");
        eq("非 GitHub 地址不被代理改", DownloadPolicy.rewriteGithubProxy(
                "https://huggingface.co/r/f", "https://ghproxy.example"),
                "https://huggingface.co/r/f");

        // ---------- 官方哈希常量不编造 ----------
        check("基础模型官方 SHA-256", isSha256(Prefs.MODEL_SHA256));
        check("tokens 官方 SHA-256", isSha256(Prefs.TOKENS_SHA256));
        check("VAD 官方 SHA-256", isSha256(Prefs.VAD_SHA256));
        check("标点官方 SHA-256", isSha256(Prefs.PUNCT_SHA256));
        check("增强档 6 个官方 SHA-256",
                Prefs.FUN_SHA256.length == Prefs.FUN_FILES.length);
        for (String sha : Prefs.FUN_SHA256) {
            check("增强档哈希格式 " + sha.substring(0, 8), isSha256(sha));
        }

        // ---------- UpdateCheck digest 解析 ----------
        String hex = "37e1d8680951a8531402abe9d59a7e8b22e33ed8ffad01042407d1dc298f8bc1";
        eq("digest sha256 前缀解析", UpdateCheck.parseDigest("sha256:" + hex), hex);
        eq("digest 大写转小写", UpdateCheck.parseDigest(
                "sha256:" + hex.toUpperCase()), hex);
        eq("digest 非 sha256 不认", UpdateCheck.parseDigest("md5:abc"), "");
        eq("digest 长度不对不认", UpdateCheck.parseDigest("sha256:abc"), "");
        UpdateCheck.Release parsed = UpdateCheck.parseRelease(
                "{\"tag_name\":\"v0.0.79\",\"assets\":[{\"name\":\"a.apk\","
                        + "\"size\":123,\"digest\":\"sha256:" + hex + "\","
                        + "\"browser_download_url\":\"https://x/a.apk\"}]}");
        check("Release 解析 digest 到 apkSha256",
                parsed != null && hex.equals(parsed.apkSha256)
                        && parsed.apkSize == 123);
        UpdateCheck.Release noDigest = UpdateCheck.parseRelease(
                "{\"tag_name\":\"v0.0.79\",\"assets\":[{\"name\":\"a.apk\","
                        + "\"size\":123,\"browser_download_url\":\"https://x/a.apk\"}]}");
        check("Release 无 digest 留空不编造",
                noDigest != null && noDigest.apkSha256.isEmpty());

        // ---------- 下载哈希校验 + 重定向降级拒绝(本地 mock) ----------
        ModelDownload.retryBaseMs = 10;
        byte[] data = new byte[120_000];
        new Random(11).nextBytes(data);
        java.security.MessageDigest md =
                java.security.MessageDigest.getInstance("SHA-256");
        md.update(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        String goodSha = sb.toString();

        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(
                        new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(task -> {
            Thread th = new Thread(task);
            th.setDaemon(true);
            return th;
        }));
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            try {
                if ("/ok".equals(path)) {
                    ex.sendResponseHeaders(200, data.length);
                    ex.getResponseBody().write(data);
                } else if ("/bad".equals(path)) {
                    byte[] other = Arrays.copyOf(data, data.length);
                    other[0] ^= 0x55;
                    ex.sendResponseHeaders(200, other.length);
                    ex.getResponseBody().write(other);
                } else if ("/downgrade".equals(path)) {
                    ex.getResponseHeaders().set("Location",
                            "http://example.com/x");
                    ex.sendResponseHeaders(302, -1);
                } else {
                    ex.sendResponseHeaders(404, -1);
                }
            } catch (IOException ignored) {
            } finally {
                ex.close();
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            Path dir = Files.createTempDirectory("dlpolicy");
            File dest = dir.resolve("m.bin").toFile();

            ModelDownload.download(base + "/ok", dest, "模型",
                    data.length, goodSha, false, null);
            check("正确 SHA-256 下载成功且内容一致",
                    Arrays.equals(Files.readAllBytes(dest.toPath()), data));

            // 已有完整文件哈希不对:不认、删除坏文件、报错可见
            File badExisting = dir.resolve("existing.bin").toFile();
            Files.write(badExisting.toPath(), data);
            byte[] wrongBytes = Arrays.copyOf(data, data.length);
            wrongBytes[0] ^= 1;
            Files.write(badExisting.toPath(), wrongBytes);
            boolean threw = false;
            try {
                ModelDownload.download(base + "/ok", badExisting, "模型",
                        data.length, goodSha, false, null);
            } catch (IOException e) {
                threw = e.getMessage().contains("校验失败")
                        && e.getMessage().contains("SHA-256");
            }
            check("已有文件哈希不匹配报错并删除",
                    threw && !badExisting.exists());

            // 下到错误内容:校验失败、不启用、删除坏 .part
            File badDest = dir.resolve("bad.bin").toFile();
            threw = false;
            try {
                ModelDownload.download(base + "/bad", badDest, "模型",
                        data.length, goodSha, false, null);
            } catch (IOException e) {
                threw = e.getMessage().contains("校验失败")
                        && e.getMessage().contains("SHA-256");
            }
            check("错误内容校验失败不启用且清坏文件",
                    threw && !badDest.exists()
                            && ModelDownload.partSize(badDest) == 0);

            // https→http 降级重定向:直接拒绝,保留 .part
            File redirDest = dir.resolve("redir.bin").toFile();
            Files.write(ModelDownload.partFile(redirDest).toPath(),
                    Arrays.copyOf(data, 1000));
            threw = false;
            try {
                ModelDownload.download(base + "/downgrade", redirDest, "模型",
                        data.length, null, false, null);
            } catch (IOException e) {
                threw = e.getMessage().contains("HTTPS");
            }
            check("非 HTTPS 重定向被拒绝且保留进度",
                    threw && !redirDest.exists()
                            && ModelDownload.partSize(redirDest) == 1000);
        } finally {
            server.stop(0);
        }

        // ---------- 源码接线 ----------
        String model = src("src/com/wulaxy/xueqingime/ModelDownload.java");
        check("ModelDownload 逐跳检查重定向策略",
                model.contains("DownloadPolicy.redirectAllowed(cur, nextUrl)")
                        && model.contains("DownloadPolicy.isAllowedUrl(url)"));
        check("ModelDownload 校验 SHA-256 并删除坏文件",
                model.contains("verifyShaOrThrow(part, sha, what)")
                        && model.contains("SHA-256 不匹配"));
        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        check("Prefs 有镜像/代理读写与 URL 改写",
                prefs.contains("hfMirror(") && prefs.contains("githubProxy(")
                        && prefs.contains("DownloadPolicy.rewriteHfMirror(")
                        && prefs.contains("DownloadPolicy.rewriteGithubProxy("));
        String voice = src("src/com/wulaxy/xueqingime/VoiceEngine.java");
        check("VoiceEngine 模型下载走用户镜像并带官方哈希",
                voice.contains("Prefs.modelUrl(ctx)")
                        && voice.contains("Prefs.MODEL_SHA256")
                        && voice.contains("Prefs.FUN_SHA256[i]")
                        && voice.contains("Prefs.PUNCT_SHA256")
                        && voice.contains("Prefs.VAD_SHA256"));
        String settings = src("src/com/wulaxy/xueqingime/SettingsActivity.java");
        check("设置页显式填写下载源并校验 https",
                settings.contains("saveDownloadSource()")
                        && settings.contains("Prefs.setHfMirror(this, hfRaw)")
                        && settings.contains("Prefs.setGithubProxy(this, ghRaw)")
                        && settings.contains("必须是 https:// 地址"));
        check("更新下载应用代理与 APK SHA-256",
                settings.contains("Prefs.downloadUrl(this, r.apkUrl)")
                        && settings.contains("r.apkSha256, false"));
        System.out.println("DOWNLOADPOLICY_SELFTEST_OK");
    }
}
