import com.wulaxy.xueqingime.ModelDownload;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 模型断点续传自测:纯逻辑+文件层+本地 mock 服务器的 HTTP 行为
 * (206 续传/200 不理 Range/416/重定向带 Range/截断保留 .part)。
 */
public class ModelDownloadSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        long[] r = ModelDownload.parseContentRange("bytes 1000000-243371211/243371212");
        check("Content-Range 解析", r != null && r[0] == 1000000
                && r[1] == 243371211 && r[2] == 243371212);
        r = ModelDownload.parseContentRange("bytes 0-99/*");
        check("Content-Range 总大小未知", r != null && r[2] == -1);
        check("Content-Range 垃圾输入", ModelDownload.parseContentRange("nope") == null
                && ModelDownload.parseContentRange(null) == null);
        check("416 总大小解析",
                ModelDownload.parseRangeTotal("bytes */243371212") == 243371212);
        check("416 解析不了", ModelDownload.parseRangeTotal("bytes */*") == -1
                && ModelDownload.parseRangeTotal(null) == -1);

        Path dir = Files.createTempDirectory("modeldl");
        File dest = dir.resolve("model.onnx").toFile();
        byte[] data = new byte[300_000];
        new Random(7).nextBytes(data);
        Files.write(dest.toPath(), data);

        // 已下好(大小对上)跳过,不发请求——给个假 URL 也不该碰网络
        ModelDownload.download("http://127.0.0.1:1/m", dest, "模型",
                data.length, false, null);
        check("已下好跳过不重下", dest.length() == data.length);

        // 残文件大小/删除:只删 .part,不动完整模型
        Files.write(ModelDownload.partFile(dest).toPath(), new byte[12345]);
        check("残文件大小", ModelDownload.partSize(dest) == 12345);
        check("删残文件返回字节", ModelDownload.deletePart(dest) == 12345);
        check("删残文件不动完整模型", dest.length() == data.length
                && ModelDownload.partSize(dest) == 0);
        check("没残文件删返回 0", ModelDownload.deletePart(dest) == 0);
        // 已下好+残文件并存(重新下载中途断):跳过时清残文件,
        // 不然残文件账永远清不掉、点继续下载假成功
        Files.write(ModelDownload.partFile(dest).toPath(), new byte[999]);
        ModelDownload.download("http://127.0.0.1:1/m", dest, "模型",
                data.length, false, null);
        check("已下好跳过时清孤儿残文件",
                ModelDownload.partSize(dest) == 0
                        && dest.length() == data.length);

        // 残留扫描:正式名半成品、旧名字、.part 都算,完整文件不算
        Path mdir = Files.createTempDirectory("modelres");
        File model = mdir.resolve("model.int8.onnx").toFile();
        File tokens = mdir.resolve("tokens.txt").toFile();
        Files.write(model.toPath(), new byte[1000]);      // 没下满的正式文件
        Files.write(tokens.toPath(), new byte[75756]);    // 完整 tokens
        Files.write(mdir.resolve("model.int8.onnx.part").toFile().toPath(),
                new byte[500]);
        Files.write(mdir.resolve("old-model.tmp").toFile().toPath(),
                new byte[300]);
        java.util.List<File> res = ModelDownload.residualFiles(mdir.toFile(),
                new File[]{model, tokens}, new long[]{243371212L, 75756L});
        check("残留扫描抓正式名半成品+旧名+.part", res.size() == 3
                && ModelDownload.residualSize(res) == 1800);
        check("删残留不动完整 tokens",
                ModelDownload.deleteResiduals(res) == 1800
                && tokens.length() == 75756 && !model.exists());
        // 正式名半成品收编为 .part 续传起点;完整文件不收编
        Files.write(model.toPath(), new byte[2000]);
        check("半成品收编 .part", ModelDownload.adoptIncomplete(model, 243371212L)
                && !model.exists()
                && ModelDownload.partSize(model) == 2000);
        Files.write(model.toPath(), new byte[3000]);
        check("完整文件不收编", !ModelDownload.adoptIncomplete(model, 3000)
                && model.length() == 3000);


        // ---------- 本地 mock 服务器:HTTP 续传行为 ----------
        byte[] full = new byte[200_000];
        new Random(42).nextBytes(full);
        java.util.List<String> reqLog =
                java.util.Collections.synchronizedList(new ArrayList<>());
        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(
                        new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(task -> {
            Thread th = new Thread(task);
            th.setDaemon(true); // 不挡 JVM 退出
            return th;
        }));
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            String range = ex.getRequestHeaders().getFirst("Range");
            reqLog.add(path + " Range=" + range);
            try {
                switch (path) {
                    case "/redir":
                        ex.getResponseHeaders().set("Location", "/full");
                        ex.sendResponseHeaders(302, -1);
                        break;
                    case "/ignore-range":
                        ex.sendResponseHeaders(200, full.length);
                        ex.getResponseBody().write(full);
                        break;
                    case "/flaky": {
                        long seen = reqLog.stream()
                                .filter(x -> x.startsWith("/flaky")).count();
                        if (seen <= 1) {
                            ex.sendResponseHeaders(200, full.length);
                            ex.getResponseBody().write(full, 0,
                                    full.length / 2);
                            ex.getResponseBody().flush();
                        } else {
                            long off2 = 0;
                            if (range != null && range.startsWith("bytes=")) {
                                off2 = Long.parseLong(range.substring(6,
                                        range.indexOf('-')));
                            }
                            ex.getResponseHeaders().set("Content-Range",
                                    "bytes " + off2 + "-" + (full.length - 1)
                                            + "/" + full.length);
                            ex.sendResponseHeaders(206, full.length - off2);
                            ex.getResponseBody().write(full, (int) off2,
                                    full.length - (int) off2);
                        }
                        break;
                    }
                    case "/notfound":
                        ex.sendResponseHeaders(404, -1);
                        break;
                    case "/truncate":
                        // 报全长只给一半就断,模拟下载中断
                        ex.sendResponseHeaders(200, full.length);
                        ex.getResponseBody().write(full, 0, full.length / 2);
                        ex.getResponseBody().flush();
                        break;
                    case "/range-mismatch":
                        ex.getResponseHeaders().set("Content-Range",
                                "bytes 0-" + (full.length - 1) + "/" + full.length);
                        ex.sendResponseHeaders(206, full.length);
                        ex.getResponseBody().write(full);
                        break;
                    default: { // /full:老实支持 Range
                        long off = 0;
                        if (range != null && range.startsWith("bytes=")) {
                            off = Long.parseLong(range.substring(6,
                                    range.indexOf('-')));
                        }
                        if (off >= full.length) {
                            ex.getResponseHeaders().set("Content-Range",
                                    "bytes */" + full.length);
                            ex.sendResponseHeaders(416, -1);
                        } else if (off > 0) {
                            ex.getResponseHeaders().set("Content-Range",
                                    "bytes " + off + "-" + (full.length - 1)
                                            + "/" + full.length);
                            ex.sendResponseHeaders(206, full.length - off);
                            ex.getResponseBody().write(full, (int) off,
                                    full.length - (int) off);
                        } else {
                            ex.sendResponseHeaders(200, full.length);
                            ex.getResponseBody().write(full);
                        }
                    }
                }
            } catch (IOException ignored) {
                // truncate 故意断开,服务端写失败不用管
            } finally {
                ex.close();
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            Path d2 = Files.createTempDirectory("modeldl-http");
            File dest2 = d2.resolve("model.onnx").toFile();

            // 全新下载
            ModelDownload.download(base + "/full", dest2, "模型",
                    full.length, false, null);
            check("mock 全新下载内容一致",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));

            // 续传:.part 已有 120k,应带 Range 只下剩余
            dest2.delete();
            Files.write(ModelDownload.partFile(dest2).toPath(),
                    Arrays.copyOf(full, 120_000));
            reqLog.clear();
            ModelDownload.download(base + "/full", dest2, "模型",
                    full.length, false, null);
            check("续传带 Range 头", reqLog.toString()
                    .contains("/full Range=bytes=120000-"));
            check("续传拼完整文件",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));

            // 服务器不理 Range 回 200:截断残文件从头下,不拼错
            dest2.delete();
            byte[] garbage = new byte[120_000];
            Arrays.fill(garbage, (byte) 9);
            Files.write(ModelDownload.partFile(dest2).toPath(), garbage);
            ModelDownload.download(base + "/ignore-range", dest2, "模型",
                    full.length, false, null);
            check("200 不理 Range 时截断重下",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));

            // 416 且残文件正好下满:直接改名启用
            dest2.delete();
            Files.write(ModelDownload.partFile(dest2).toPath(), full);
            ModelDownload.download(base + "/full", dest2, "模型",
                    full.length, false, null);
            check("416 已下满直接启用",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));

            // 416 且残文件比总大小还大(坏的):删掉重下一次
            dest2.delete();
            Files.write(ModelDownload.partFile(dest2).toPath(),
                    new byte[full.length + 1000]);
            ModelDownload.download(base + "/full", dest2, "模型",
                    0, false, null);
            check("416 残文件对不上时重下",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));

            // 重定向带 Range(HF 302 到 CDN 的情形)
            dest2.delete();
            Files.write(ModelDownload.partFile(dest2).toPath(),
                    Arrays.copyOf(full, 50_000));
            reqLog.clear();
            ModelDownload.download(base + "/redir", dest2, "模型",
                    full.length, false, null);
            check("重定向后仍带 Range", reqLog.toString()
                    .contains("/full Range=bytes=50000-"));
            check("重定向续传完整",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));

            // HTTP 错误保留 .part
            dest2.delete();
            Files.write(ModelDownload.partFile(dest2).toPath(),
                    Arrays.copyOf(full, 10_000));
            boolean threw = false;
            try {
                ModelDownload.download(base + "/notfound", dest2, "模型",
                        full.length, false, null);
            } catch (IOException e) {
                threw = e.getMessage().contains("404");
            }
            check("404 报错且保留 .part", threw && !dest2.exists()
                    && ModelDownload.partSize(dest2) == 10_000);

            // 206 起点对不上:报错保留进度,不拼错文件
            threw = false;
            try {
                ModelDownload.download(base + "/range-mismatch", dest2, "模型",
                        full.length, false, null);
            } catch (IOException e) {
                threw = e.getMessage().contains("续传位置对不上");
            }
            check("206 起点对不上报错保留 .part", threw && !dest2.exists()
                    && ModelDownload.partSize(dest2) == 10_000);

            // 正式文件已下满但预期大小对不上(上游换文件):
            // 探服务器总大小正好相等就直接认,不重下
            Files.write(dest2.toPath(), full);
            reqLog.clear();
            ModelDownload.download(base + "/full", dest2, "模型",
                    full.length + 12345, false, null);
            check("下满文件大小对不上预期也认(探总大小)",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full)
                            && reqLog.toString().contains(
                                    "Range=bytes=" + full.length + "-"));
            dest2.delete();

            // 断一次自动续传重试:一次调用内下完,不用人再点
            ModelDownload.retryBaseMs = 10;
            reqLog.clear();
            ModelDownload.download(base + "/flaky", dest2, "模型",
                    full.length, false, null);
            check("中断自动续传重试下完",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full)
                            && reqLog.toString().contains("Range=bytes="));
            dest2.delete();

            // 并发下载同一文件:串行化,不互相截断拼错
            Thread t1 = new Thread(() -> {
                try {
                    ModelDownload.download(base + "/full", dest2, "模型",
                            full.length, false, null);
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            Thread t2 = new Thread(() -> {
                try {
                    ModelDownload.download(base + "/full", dest2, "模型",
                            full.length, false, null);
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            t1.start(); t2.start(); t1.join(); t2.join();
            check("并发下载串行不拼错",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));
            dest2.delete();

            // 下载中断(截断):.part 保留已下部分,下次续上
            ModelDownload.deletePart(dest2);
            threw = false;
            try {
                ModelDownload.download(base + "/truncate", dest2, "模型",
                        full.length, false, null);
            } catch (IOException e) {
                threw = true;
            }
            long kept = ModelDownload.partSize(dest2);
            check("截断后保留已下部分", threw && kept > 0
                    && kept <= full.length / 2 && !dest2.exists());
            ModelDownload.download(base + "/full", dest2, "模型",
                    full.length, false, null);
            check("中断后可续下完成",
                    Arrays.equals(Files.readAllBytes(dest2.toPath()), full));
        } finally {
            server.stop(0);
        }

        System.out.println("MODELDOWNLOAD ALL OK");
    }
}
