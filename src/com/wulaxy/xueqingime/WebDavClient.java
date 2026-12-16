package com.wulaxy.xueqingime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * 极简 WebDAV 客户端:MKCOL/PUT/GET + Basic Auth。
 * 不用 HttpURLConnection——它不允许 MKCOL 方法(安卓上也一样),建不了同步文件夹。
 * 这里用 Socket/SSLSocket 手写 HTTP/1.1,只够这三个请求用,纯 Java 可对 mock 自测。
 * 同步文件固定在 <base>/xueqing-ime/clipboard.json。密码只进 Authorization 头,不写日志。
 */
public class WebDavClient {
    public static final String DEFAULT_BASE = "https://dav.jianguoyun.com/dav/";
    public static final String FOLDER = "xueqing-ime";
    public static final String FILE = "clipboard.json";

    private final String base;
    private final String auth;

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
    }

    private Resp request(String method, String url, byte[] data) throws IOException {
        return request(method, url, data, "application/json; charset=utf-8");
    }

    private Resp request(String method, String url, byte[] data,
                         String contentType) throws IOException {
        for (int hop = 0; hop <= 3; hop++) {
            Resp r = requestOnce(method, url, data, contentType);
            if ((r.code == 301 || r.code == 302 || r.code == 307 || r.code == 308)
                    && r.location != null) {
                URL next = new URL(new URL(url), r.location);
                if (!next.getHost().equals(new URL(url).getHost())) return r; // 跨域不带密码跟
                url = next.toString();
                continue;
            }
            return r;
        }
        throw new IOException("WebDAV 重定向太多");
    }

    private Resp requestOnce(String method, String urlStr, byte[] data,
                             String contentType) throws IOException {
        URL url = new URL(urlStr);
        boolean tls = "https".equalsIgnoreCase(url.getProtocol());
        int port = url.getPort() > 0 ? url.getPort() : (tls ? 443 : 80);
        String path = url.getPath().isEmpty() ? "/" : url.getPath();
        if (url.getQuery() != null) path += "?" + url.getQuery();

        Socket socket;
        if (tls) {
            SSLSocket s = (SSLSocket) SSLSocketFactory.getDefault()
                    .createSocket();
            s.connect(new InetSocketAddress(url.getHost(), port), 15000);
            SSLParameters p = s.getSSLParameters();
            p.setEndpointIdentificationAlgorithm("HTTPS");
            s.setSSLParameters(p);
            s.startHandshake();
            socket = s;
        } else {
            socket = new Socket();
            socket.connect(new InetSocketAddress(url.getHost(), port), 15000);
        }
        socket.setSoTimeout(30000);
        try (Socket sock = socket) {
            OutputStream os = sock.getOutputStream();
            StringBuilder head = new StringBuilder();
            head.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
            head.append("Host: ").append(url.getHost());
            if (url.getPort() > 0) head.append(':').append(url.getPort());
            head.append("\r\n");
            head.append("Authorization: ").append(auth).append("\r\n");
            head.append("User-Agent: XueqingIME/1.0\r\n");
            head.append("Connection: close\r\n");
            if (data != null) {
                head.append("Content-Type: ").append(contentType).append("\r\n");
                head.append("Content-Length: ").append(data.length).append("\r\n");
            }
            head.append("\r\n");
            os.write(head.toString().getBytes(StandardCharsets.UTF_8));
            if (data != null) os.write(data);
            os.flush();

            InputStream in = sock.getInputStream();
            String headerText = readUntil(in, "\r\n\r\n");
            String[] lines = headerText.split("\r\n");
            Resp r = new Resp();
            r.code = Integer.parseInt(lines[0].split(" ")[1]);
            Map<String, String> headers = new LinkedHashMap<>();
            for (int i = 1; i < lines.length; i++) {
                int colon = lines[i].indexOf(':');
                if (colon > 0) {
                    headers.put(lines[i].substring(0, colon).trim().toLowerCase(),
                            lines[i].substring(colon + 1).trim());
                }
            }
            r.location = headers.get("location");
            byte[] body;
            if (r.code == 204 || r.code == 304) {
                body = new byte[0];
            } else if ("chunked".equalsIgnoreCase(headers.getOrDefault("transfer-encoding", ""))) {
                body = readChunked(in);
            } else if (headers.containsKey("content-length")) {
                body = readN(in, Integer.parseInt(headers.get("content-length")));
            } else if ("GET".equals(method)) {
                body = readAll(in);
            } else {
                // MKCOL/PUT 响应常不带 Content-Length,body 不用读,别等连接关闭
                body = new byte[0];
            }
            r.bytes = body;
            r.body = new String(body, StandardCharsets.UTF_8);
            return r;
        }
    }

    private static String readUntil(InputStream in, String marker) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] m = marker.getBytes(StandardCharsets.UTF_8);
        int matched = 0;
        int b;
        while ((b = in.read()) >= 0) {
            bos.write(b);
            matched = (b == m[matched]) ? matched + 1 : (b == m[0] ? 1 : 0);
            if (matched == m.length) break;
            if (bos.size() > 65536) throw new IOException("WebDAV 响应头太大");
        }
        return bos.toString("UTF-8");
    }

    private static byte[] readN(InputStream in, int n) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int remain = n;
        while (remain > 0) {
            int r = in.read(buf, 0, Math.min(buf.length, remain));
            if (r < 0) break;
            bos.write(buf, 0, r);
            remain -= r;
        }
        return bos.toByteArray();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
        return bos.toByteArray();
    }

    private static byte[] readChunked(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readUntil(in, "\r\n").trim();
            int semi = sizeLine.indexOf(';');
            if (semi >= 0) sizeLine = sizeLine.substring(0, semi);
            int size = Integer.parseInt(sizeLine, 16);
            if (size == 0) {
                // 尾部 trailer 读到空行
                String line;
                do {
                    line = readUntil(in, "\r\n");
                } while (!line.equals("\r\n") && !line.isEmpty());
                break;
            }
            bos.write(readN(in, size));
            readUntil(in, "\r\n");
        }
        return bos.toByteArray();
    }

    /** 建同步文件夹;已存在(405)算成功。返回 HTTP 状态码。 */
    public int ensureFolder() throws IOException {
        return request("MKCOL", base + FOLDER + "/", null).code;
    }

    /** 拉远端内容;文件不存在返回 null。其它错误抛 IOException 带状态码。 */
    public String download() throws IOException {
        Resp r = request("GET", fileUrl(), null);
        if (r.code == 404) return null;
        if (r.code < 200 || r.code >= 300) {
            throw new IOException("WebDAV 下载失败 HTTP " + r.code);
        }
        return r.body;
    }

    /** 推内容到远端。返回 HTTP 状态码。 */
    public int upload(String content) throws IOException {
        int mk = ensureFolder();
        if (mk >= 400 && mk != 405) throw new IOException("WebDAV 建文件夹失败 HTTP " + mk);
        Resp r = request("PUT", fileUrl(), content.getBytes(StandardCharsets.UTF_8));
        if (r.code < 200 || r.code >= 300) {
            throw new IOException("WebDAV 上传失败 HTTP " + r.code);
        }
        return r.code;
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
            throw new IOException("WebDAV 图片上传失败 HTTP " + r.code);
        }
    }

    /** 拉云端图片;不存在或超上限返回 null。 */
    public byte[] downloadImage(String fileName, long maxBytes)
            throws IOException {
        Resp r = request("GET", imageUrl(fileName), null);
        if (r.code == 404) return null;
        if (r.code < 200 || r.code >= 300) {
            throw new IOException("WebDAV 图片下载失败 HTTP " + r.code);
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
