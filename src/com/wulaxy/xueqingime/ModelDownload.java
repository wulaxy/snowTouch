package com.wulaxy.xueqingime;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import java.util.ArrayList;
import java.util.List;

/**
 * 模型文件下载:断点续传。
 *
 * 旧版每次打开 .part 都截断重写、也不发 Range,下到一半失败再点
 * 下载就从 0 开始,残文件只占地方。现在:
 * - 已下部分留在 <dest>.part,下次带 Range: bytes=<已下>- 续下;
 * - 服务器回 206 且 Content-Range 起点对齐才追加;回 200(不支持
 *   Range)就截断从头下,不把整文件拼到残文件后面;
 * - 回 416 且残文件正好等于总大小,说明上次下完没来得及改名,
 *   直接校验改名启用;残文件比总大小还大是坏的,删掉重下一次;
 * - 只有下满总大小才 rename 成正式文件,半成品永不启用;
 * - 失败(断网/超时/HTTP 错误)保留 .part,下次接着下。
 */
public final class ModelDownload {
    public interface Progress {
        void onProgress(String what, long done, long total);
    }

    private ModelDownload() {}

    public static File partFile(File dest) {
        return new File(dest.getAbsolutePath() + ".part");
    }

    /** 残文件(.part)大小,没有为 0。 */
    public static long partSize(File dest) {
        File p = partFile(dest);
        return p.exists() ? p.length() : 0;
    }

    /**
     * 扫一个目录里的残留文件:除 keep 里大小对上的完整文件外,
     * 其余文件都算残留(.part、没下满的正式文件、旧版本留下的
     * 其它名字)。只认两个 .part 会漏掉正式名半成品,真机已踩。
     */
    public static List<File> residualFiles(File dir, File[] keep,
            long[] keepSizes) {
        List<File> out = new ArrayList<>();
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) return out;
        for (File f : files) {
            if (!f.isFile()) continue;
            boolean complete = false;
            for (int i = 0; i < keep.length; i++) {
                if (f.getName().equals(keep[i].getName())
                        && f.length() == keepSizes[i]) {
                    complete = true;
                    break;
                }
            }
            if (!complete) out.add(f);
        }
        return out;
    }

    public static long residualSize(List<File> files) {
        long n = 0;
        for (File f : files) n += f.length();
        return n;
    }

    /** 删残留文件,返回删掉的字节数。完整文件不在名单里,不动。 */
    public static long deleteResiduals(List<File> files) {
        long n = 0;
        for (File f : files) {
            long len = f.length();
            if (f.delete()) n += len;
        }
        return n;
    }

    /**
     * 正式名文件没下满(旧版本残留):改名成 .part 当续传起点,
     * 比现有 .part 还短就不抢,留作残文件等删除。
     */
    public static boolean adoptIncomplete(File dest, long expectedSize) {
        if (expectedSize <= 0 || !dest.isFile()) return false;
        long len = dest.length();
        if (len <= 0 || len >= expectedSize) return false;
        File part = partFile(dest);
        if (part.length() >= len) return false;
        if (part.exists() && !part.delete()) return false;
        return dest.renameTo(part);
    }

    /** 删残文件,返回删掉的字节数(没删成/没有为 0)。 */
    public static long deletePart(File dest) {
        File p = partFile(dest);
        long n = p.exists() ? p.length() : 0;
        return p.delete() ? n : 0;
    }

    /**
     * 下载 url 到 dest(续传)。expectedSize>0 时作完整性校验:
     * 服务器报的总大小与它不一致也以服务器为准完成,但下满后
     * 大小对不上 expectedSize 就报错保留 .part,不启用。
     * dest 已是完整文件且 !force 时直接跳过(已下好的不重下)。
     */
    public static void download(String url, File dest, String what,
            long expectedSize, boolean force, Progress progress)
            throws IOException {
        adoptIncomplete(dest, expectedSize);
        if (!force && expectedSize > 0 && dest.length() == expectedSize) {
            if (progress != null) progress.onProgress(what, expectedSize, expectedSize);
            return;
        }
        File part = partFile(dest);
        // 残文件比应有大小还大:坏了,删掉从头来
        if (expectedSize > 0 && part.length() > expectedSize) part.delete();
        long serverTotal;
        try {
            serverTotal = fetch(url, part, what, progress);
        } catch (RestartFresh e) {
            // 416 且残文件对不上总大小:删残文件重下一次
            part.delete();
            serverTotal = fetch(url, part, what, progress);
        }
        long done = part.length();
        // 服务器报了总大小且下满即完整(上游换文件大小变了也不卡死);
        // 没报总大小才拿预期大小校验。
        if (serverTotal <= 0 && expectedSize > 0 && done != expectedSize) {
            throw new IOException(what + "大小不对 " + done + "/" + expectedSize
                    + ",已保留进度可续下");
        }
        if (dest.exists() && !dest.delete()) {
            throw new IOException("替换旧" + what + "失败");
        }
        if (!part.renameTo(dest)) throw new IOException("保存" + what + "失败");
        if (progress != null) progress.onProgress(what, done, done);
    }

    private static final class RestartFresh extends IOException {}

    // 自己跟重定向(保证 Range 头不丢,HF 会 302 到 CDN),
    // 所以关掉 OkHttp 自动跟随。连接 20s/读 60s,与旧实现一致。
    private static final OkHttpClient HTTP = Net.client(20000, 60000, false);

    /** 返回服务器报的总大小,未知 -1。 */
    private static long fetch(String url, File part, String what,
            Progress progress) throws IOException {
        long offset = part.exists() ? part.length() : 0;
        String cur = url;
        for (int hop = 0; hop < 6; hop++) {
            Request.Builder b = Net.request(cur)
                    .header("Accept-Encoding", "identity");
            if (offset > 0) b.header("Range", "bytes=" + offset + "-");
            try (Response resp = HTTP.newCall(b.build()).execute()) {
                int code = resp.code();
                if (code == 301 || code == 302 || code == 303
                        || code == 307 || code == 308) {
                    String loc = resp.header("Location");
                    if (loc == null) {
                        throw new IOException("下载重定向无地址 HTTP " + code);
                    }
                    if (hop == 5) throw new IOException("下载重定向太多");
                    HttpUrl base = HttpUrl.parse(cur);
                    HttpUrl next = base == null ? null : base.resolve(loc);
                    if (next == null) {
                        throw new IOException("下载重定向地址不对 HTTP " + code);
                    }
                    cur = next.toString();
                    continue;
                }
                if (code == 416 && offset > 0) {
                    long total = parseRangeTotal(resp.header("Content-Range"));
                    if (total == offset) return total; // 已下满,只差改名
                    throw new RestartFresh();
                }
                if (code < 200 || code >= 300) {
                    throw new IOException(what + "下载失败 HTTP " + code
                            + (offset > 0 ? ",已保留 " + mb(offset) + "MB 可续下" : ""));
                }
                boolean append = false;
                long total = -1;
                ResponseBody body = resp.body();
                if (code == 206) {
                    long[] range = parseContentRange(
                            resp.header("Content-Range"));
                    if (range == null || range[0] != offset) {
                        throw new IOException(what + "续传位置对不上,已保留进度可重试");
                    }
                    append = offset > 0;
                    total = range[2];
                } else {
                    // 200:服务器没理 Range,整文件从头下,截断残文件
                    offset = 0;
                    total = body == null ? -1 : body.contentLength();
                }
                if (progress != null) progress.onProgress(what, offset, total);
                long done = offset;
                long lastReport = done;
                long lastSync = done;
                try (InputStream in = body.byteStream();
                     FileOutputStream out = new FileOutputStream(part, append)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        if (done - lastSync > 8_000_000) {
                            lastSync = done;
                            out.flush();
                            out.getFD().sync(); // 进程被杀也保住已下部分
                        }
                        if (progress != null && done - lastReport > 2_000_000) {
                            lastReport = done;
                            progress.onProgress(what, done, total);
                        }
                    }
                    out.flush();
                    out.getFD().sync();
                } catch (IOException e) {
                    // 断网/超时:.part 里已写的保留,下次 Range 续下
                    throw new IOException(what + "下载中断:" + e.getMessage()
                            + ",已保留 " + mb(part.length()) + "MB,点继续下载续下", e);
                }
                if (total > 0 && done != total) {
                    throw new IOException(what + "下载不完整 " + done + "/" + total
                            + ",已保留进度可续下");
                }
                return total;
            }
        }
        throw new IOException("下载重定向太多");
    }

    /** "bytes 100-199/243371212" -> {100,199,243371212};总大小未知为 -1。 */
    public static long[] parseContentRange(String s) {
        if (s == null) return null;
        try {
            String v = s.trim();
            if (!v.startsWith("bytes ")) return null;
            v = v.substring(6);
            int slash = v.indexOf('/');
            int dash = v.indexOf('-');
            if (slash < 0 || dash < 0 || dash > slash) return null;
            long start = Long.parseLong(v.substring(0, dash).trim());
            long end = Long.parseLong(v.substring(dash + 1, slash).trim());
            String tot = v.substring(slash + 1).trim();
            long total = "*".equals(tot) ? -1 : Long.parseLong(tot);
            return new long[]{start, end, total};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 416 的 Content-Range(星号斜杠总大小)取总大小;解析不了 -1。 */
    public static long parseRangeTotal(String s) {
        if (s == null) return -1;
        int slash = s.indexOf('/');
        if (slash < 0) return -1;
        try {
            return Long.parseLong(s.substring(slash + 1).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String mb(long bytes) {
        return String.format(java.util.Locale.CHINA, "%.0f", bytes / 1048576.0);
    }
}
