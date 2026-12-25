package com.wulaxy.xueqingime;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 极简 WebDAV 客户端:MKCOL/PUT/GET/DELETE + Basic Auth,走 OkHttp
 * (2026-12-16 前是手写 socket 协议,因为 HttpURLConnection 不允许
 * MKCOL;OkHttp 任意方法都行,手写协议已删)。纯 Java 可对 mock 自测。
 * 同步文件固定在 <base>/xueqing-ime/clipboard.json。密码只进 Authorization 头,不写日志。
 */
public class WebDavClient {
    public static final String DEFAULT_BASE = "https://dav.jianguoyun.com/dav/";
    public static final String FOLDER = "xueqing-ime";
    public static final String FILE = "clipboard.json";
    /** 完全体备份(全部设置/学习/短语+本地与云端剪贴板+纠错 Key)。 */
    public static final String BACKUP_FILE = "backup.json";

    private final String base;
    private final String auth;
    // 自己跟重定向:跨 host 不带密码跟(见 request),所以关掉自动跟随。
    // 连接 15s/读写 30s,与手写 socket 时代一致。
    private final OkHttpClient http = Net.client(15000, 30000, false);

    public WebDavClient(String baseUrl, String user, String password) {
        String b = (baseUrl == null || baseUrl.trim().isEmpty())
                ? DEFAULT_BASE : baseUrl.trim();
        if (!b.endsWith("/")) b += "/";
        this.base = b;
        String raw = (user == null ? "" : user.trim()) + ":" + (password == null ? "" : password);
        this.auth = "Basic " + Base64.getEncoder()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public String fileUrl() {
        return base + FOLDER + "/" + FILE;
    }

    private static final class Resp {
        int code;
        String body = "";
        byte[] bytes = new byte[0];
        String location;
        String etag;
    }

    /** 带 ETag 的远端文件;etag 为 null 表示服务端没给,无法条件写。 */
    public static final class RemoteFile {
        public final String body;
        public final String etag;
        RemoteFile(String body, String etag) {
            this.body = body;
            this.etag = etag;
        }
    }

    /** 条件写冲突:远端已被其他设备改过,调用方应重拉合并再推。 */
    public static final class ConflictException extends IOException {
        ConflictException(String msg) { super(msg); }
    }

    /** 带 HTTP 状态码的失败,供额度/权限类退避判断。 */
    public static final class StatusException extends IOException {
        public final int status;
        StatusException(String msg, int status) {
            super(msg);
            this.status = status;
        }
    }

    private Resp request(String method, String url, byte[] data) throws IOException {
        return request(method, url, data, "application/json; charset=utf-8", null);
    }

    private Resp request(String method, String url, byte[] data,
                         String contentType) throws IOException {
        return request(method, url, data, contentType, null);
    }

    private Resp request(String method, String url, byte[] data,
                         String contentType, String ifMatch) throws IOException {
        for (int hop = 0; hop <= 3; hop++) {
            Resp r = requestOnce(method, url, data, contentType, ifMatch);
            if ((r.code == 301 || r.code == 302 || r.code == 307 || r.code == 308)
                    && r.location != null) {
                HttpUrl cur = HttpUrl.parse(url);
                HttpUrl next = cur == null ? null : cur.resolve(r.location);
                if (next == null) throw new IOException("WebDAV 重定向地址不对");
                // 跨 host 不带密码跟;https 降级 http 同样不跟,密码不出门。
                if (!next.host().equals(cur.host())
                        || (cur.isHttps() && !next.isHttps())) return r;
                url = next.toString();
                continue;
            }
            return r;
        }
        throw new IOException("WebDAV 重定向太多");
    }

    private Resp requestOnce(String method, String urlStr, byte[] data,
                             String contentType, String ifMatch)
            throws IOException {
        Request.Builder b = Net.request(urlStr);
        if (ifMatch != null) b.header("If-Match", ifMatch);
        b
                .header("Authorization", auth)
                .header("User-Agent", "XueqingIME/1.0")
                // WebDAV 低频且部分服务端 MKCOL 响应无 Content-Length,
                // 连接复用会踩到已被服务端关闭的连接(Connection reset);
                // 直接关连接,一次请求一条,同步频率下无感。
                .header("Connection", "close");
        if (data != null) {
            b.method(method, RequestBody.create(data,
                    MediaType.parse(contentType)));
        } else if ("GET".equals(method) || "HEAD".equals(method)
                || "DELETE".equals(method)) {
            b.method(method, null);
        } else {
            // MKCOL 等无 body 也要带 Content-Length: 0,否则部分
            // 服务端读请求体时等不到结束,挂到超时(Connection reset)。
            b.method(method, RequestBody.create(new byte[0], null));
        }
        try (Response resp = http.newCall(b.build()).execute()) {
            Resp r = new Resp();
            r.code = resp.code();
            r.location = resp.header("Location");
            r.etag = resp.header("ETag");
            ResponseBody body = resp.body();
            // 与手写时代一致:GET 必读 body;其它方法只在服务端明说
            // 长度或分块时读,免得 MKCOL/PUT 的无长度响应挂着等关闭。
            if (body != null && ("GET".equals(method)
                    || body.contentLength() >= 0
                    || "chunked".equalsIgnoreCase(
                            resp.header("Transfer-Encoding", "")))) {
                r.bytes = body.bytes();
            }
            r.body = new String(r.bytes, StandardCharsets.UTF_8);
            return r;
        }
    }

    /** 建同步文件夹;已存在(405)算成功。返回 HTTP 状态码。 */
    public int ensureFolder() throws IOException {
        return request("MKCOL", base + FOLDER + "/", null).code;
    }

    public String fileUrl(String name) {
        return base + FOLDER + "/" + name;
    }

    /** 拉远端文件;不存在返回 null。 */
    public RemoteFile downloadFile(String name) throws IOException {
        Resp r = request("GET", fileUrl(name), null);
        if (r.code == 404) return null;
        if (r.code < 200 || r.code >= 300) {
            throw new StatusException("WebDAV 下载失败 HTTP " + r.code, r.code);
        }
        return new RemoteFile(r.body, r.etag);
    }

    /**
     * 推文件到远端。etag 非空时带 If-Match 条件写:多设备同时同步
     * 时后写者拿 412 ConflictException,重拉合并再推,不互相覆盖
     * 丢条目/墓碑。服务端不给 ETag 时退回无条件写(旧行为)。
     */
    public int uploadFile(String name, String content, String etag)
            throws IOException {
        int mk = ensureFolder();
        if (mk >= 400 && mk != 405) throw new IOException("WebDAV 建文件夹失败 HTTP " + mk);
        Resp r = request("PUT", fileUrl(name),
                content.getBytes(StandardCharsets.UTF_8),
                "application/json; charset=utf-8", etag);
        if (r.code == 412) {
            throw new ConflictException("远端已被其他设备更新");
        }
        if (r.code < 200 || r.code >= 300) {
            throw new StatusException("WebDAV 上传失败 HTTP " + r.code, r.code);
        }
        return r.code;
    }

    /** 拉远端内容;文件不存在返回 null。其它错误抛 IOException 带状态码。 */
    public String download() throws IOException {
        RemoteFile f = downloadFile(FILE);
        return f == null ? null : f.body;
    }

    /** 推内容到远端。返回 HTTP 状态码。 */
    public int upload(String content) throws IOException {
        return uploadFile(FILE, content, null);
    }

    // ---------- 云端图片文件(xueqing-ime/images/<id>.<ext>) ----------

    public String imageUrl(String fileName) {
        return base + FOLDER + "/images/" + fileName;
    }

    private void ensureImagesFolder() throws IOException {
        int mk = ensureFolder();
        if (mk >= 400 && mk != 405) {
            throw new IOException("WebDAV 建文件夹失败 HTTP " + mk);
        }
        int mk2 = request("MKCOL", base + FOLDER + "/images/", null).code;
        if (mk2 >= 400 && mk2 != 405) {
            throw new IOException("WebDAV 建图片文件夹失败 HTTP " + mk2);
        }
    }

    public void uploadImage(String fileName, byte[] data, String mime)
            throws IOException {
        ensureImagesFolder();
        Resp r = request("PUT", imageUrl(fileName), data, mime);
        if (r.code < 200 || r.code >= 300) {
            throw new StatusException("WebDAV 图片上传失败 HTTP " + r.code, r.code);
        }
    }

    /** 拉云端图片;不存在或超上限返回 null。 */
    public byte[] downloadImage(String fileName, long maxBytes)
            throws IOException {
        Resp r = request("GET", imageUrl(fileName), null);
        if (r.code == 404) return null;
        if (r.code < 200 || r.code >= 300) {
            throw new StatusException("WebDAV 图片下载失败 HTTP " + r.code, r.code);
        }
        return r.bytes.length <= maxBytes ? r.bytes : null;
    }

    public void deleteImage(String fileName) {
        try {
            request("DELETE", imageUrl(fileName), null);
        } catch (Exception ignored) {
        }
    }

    /** 测试连接:建夹 + 读文件(404 也算通)。返回给人看的结果。 */
    public String testConnection() {
        try {
            int mk = ensureFolder();
            if (mk == 401 || mk == 403) return "账号或应用密码不对(HTTP " + mk + ")";
            if (mk >= 400 && mk != 405) return "建文件夹失败 HTTP " + mk + ",检查地址";
            String body = download();
            return body == null
                    ? "连接成功,远端还没有同步文件,首次同步会自动创建"
                    : "连接成功,远端已有同步文件(" + body.length() + " 字符)";
        } catch (IOException e) {
            return "连接失败:" + e.getMessage();
        }
    }
}
