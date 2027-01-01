package com.wulaxy.xueqingime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 检查更新:手动点才查 GitHub 最新 Release,不自动弹窗骚扰。
 * Release 的 tag 形如 v0.0.42,附件放 APK(snowTouch-<版本>.apk)。
 * 有新版只在设置「关于」里提示,下载走 ModelDownload 断点续传,
 * 下完由用户点安装,不静默装。
 *
 * 查版走网页跳转,不走 api.github.com:未登录 API 按出口 IP 限流
 * 60 次/小时,手机流量是运营商共享出口,额度早被别人用完,
 * 真机报过 HTTP 403(UA/Accept 当时都有,不是缺头)。
 * github.com/<repo>/releases/latest 会 302 跳到 .../tag/v<版本>,
 * 解析 Location 就拿到最新版,没有 API 额度问题;API 只作兜底。
 */
public final class UpdateCheck {
    public static final String REPO = "wulaxy/snowTouch";
    public static final String LATEST_WEB =
            "https://github.com/" + REPO + "/releases/latest";
    public static final String LATEST_API =
            "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String UA =
            "snowTouch (Android; +https://github.com/" + REPO + ")";

    public static final class Release {
        public String version = "";   // 去掉 v 前缀,如 0.0.41
        public String apkName = "";
        public String apkUrl = "";
        public long apkSize = -1;
        /** GitHub Release API 的 digest 字段(sha256:...);拿不到留空不编造。 */
        public String apkSha256 = "";
        public String notes = "";
    }

    private UpdateCheck() {}

    /** 更新按钮动作:进行中不重复触发;已下好先安装;有新版先下载;否则检查。 */
    public static final int ACTION_NONE = 0;
    public static final int ACTION_CHECK = 1;
    public static final int ACTION_DOWNLOAD = 2;
    public static final int ACTION_INSTALL = 3;

    public static int action(boolean checking, boolean downloading,
                             boolean ready, boolean pending) {
        if (checking || downloading) return ACTION_NONE;
        if (ready) return ACTION_INSTALL;
        if (pending) return ACTION_DOWNLOAD;
        return ACTION_CHECK;
    }

    /** 更新按钮文案:进行中显示状态;已下好显示安装;有新版显示下载;否则检查。 */
    public static String actionLabel(int action, boolean checking,
                                     boolean downloading, String readyVersion,
                                     String pendingVersion) {
        if (downloading) return "下载中…";
        if (checking) return "检查中…";
        if (action == ACTION_INSTALL) {
            return "安装 v" + (readyVersion == null ? "" : readyVersion);
        }
        if (action == ACTION_DOWNLOAD) {
            return "下载 v" + (pendingVersion == null ? "" : pendingVersion);
        }
        return "检查更新";
    }

    // 连接 15s/读 20s,与旧 HttpURLConnection 一致。
    private static final OkHttpClient HTTP = Net.client(15000, 20000);
    // 网页跳转要自己看 Location,不能让 OkHttp 跟过去。
    private static final OkHttpClient HTTP_NO_FOLLOW =
            Net.client(15000, 20000, false);

    /** 查最新 Release:先网页跳转,失败再兜底 API。 */
    public static Release fetchLatest() throws IOException {
        return fetchLatestFrom(LATEST_WEB, LATEST_API);
    }

    /** 同上,地址可指定(自测指向本地 mock)。 */
    public static Release fetchLatestFrom(String webUrl, String apiUrl)
            throws IOException {
        try {
            return fetchLatestWeb(webUrl);
        } catch (IOException webFail) {
            try {
                return fetchLatest(apiUrl);
            } catch (IOException apiFail) {
                // 两条路都断:报 API 的错(信息更具体,如限流),
                // 网页那条的错挂 suppressed 备查,不拼进文案吓人。
                apiFail.addSuppressed(webFail);
                throw apiFail;
            }
        }
    }

    /**
     * 网页跳转查版:GET releases/latest 不跟跳转,Location 里是
     * .../releases/tag/v<版本>;附件名按发版约定 snowTouch-<版本>.apk
     * 拼下载地址,再 HEAD 一下确认附件真在(302 即在),
     * 不在就抛错让上层走 API 拿真实附件名。大小未知(-1),
     * 下载时 ModelDownload 用服务器 Content-Length 校验完整性。
     */
    public static Release fetchLatestWeb(String webUrl) throws IOException {
        Request req = Net.request(webUrl)
                .header("Accept", "text/html")
                .header("User-Agent", UA)
                .build();
        String location;
        try (Response resp = HTTP_NO_FOLLOW.newCall(req).execute()) {
            int code = resp.code();
            if (code == 404) throw new IOException("GitHub 上还没有 Release");
            if (code < 300 || code >= 400) {
                throw new IOException("检查更新失败 HTTP " + code);
            }
            location = resp.header("Location");
        }
        String version = parseTagLocation(location);
        if (version == null) {
            throw new IOException("Release 跳转看不懂");
        }
        // webUrl 形如 <仓库>/releases/latest,仓库根 = 去掉这段后缀。
        String suffix = "/releases/latest";
        String repoBase = webUrl.endsWith(suffix)
                ? webUrl.substring(0, webUrl.length() - suffix.length())
                : "https://github.com/" + REPO;
        Release r = new Release();
        r.version = version;
        r.apkName = "snowTouch-" + version + ".apk";
        r.apkUrl = repoBase + "/releases/download/v" + version
                + "/" + r.apkName;
        Request head = Net.request(r.apkUrl)
                .head()
                .header("User-Agent", UA)
                .build();
        try (Response resp = HTTP_NO_FOLLOW.newCall(head).execute()) {
            int code = resp.code();
            if (code >= 400) {
                throw new IOException("Release 里没找到 " + r.apkName
                        + "(HTTP " + code + ")");
            }
        }
        return r;
    }

    /** 从跳转 Location 里抠版本号:.../releases/tag/v0.0.45 -> 0.0.45。 */
    public static String parseTagLocation(String location) {
        if (location == null) return null;
        String marker = "/releases/tag/";
        int i = location.indexOf(marker);
        if (i < 0) return null;
        String tag = location.substring(i + marker.length());
        int cut = tag.length();
        for (char c : new char[]{'/', '?', '#'}) {
            int j = tag.indexOf(c);
            if (j >= 0 && j < cut) cut = j;
        }
        tag = tag.substring(0, cut).trim();
        if (tag.isEmpty()) return null;
        String version = stripV(tag);
        // 只认数字点分版本,防把别的跳转当版本。
        if (!version.matches("[0-9]+(\\.[0-9]+)*")) return null;
        return version;
    }

    /** API 查版(兜底);地址可指定(自测指向本地 mock)。 */
    public static Release fetchLatest(String apiUrl) throws IOException {
        Request req = Net.request(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", UA)
                .build();
        try (Response resp = HTTP.newCall(req).execute()) {
            int code = resp.code();
            if (code == 404) throw new IOException("GitHub 上还没有 Release");
            if (code == 403 || code == 429) {
                // 未登录 API 按出口 IP 限流,共享出口常爆;说人话。
                String remaining = resp.header("X-RateLimit-Remaining");
                if ("0".equals(remaining) || code == 429) {
                    throw new IOException("GitHub 限流了(HTTP " + code
                            + "),过会儿再查,或换个网络");
                }
                throw new IOException("GitHub 拒绝了请求(HTTP 403)"
                        + ",过会儿再查,或换个网络");
            }
            if (code < 200 || code >= 300) {
                throw new IOException("检查更新失败 HTTP " + code);
            }
            String body;
            ResponseBody respBody = resp.body();
            try (InputStream in = respBody == null
                    ? new java.io.ByteArrayInputStream(new byte[0])
                    : respBody.byteStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > 2_000_000) {
                        throw new IOException("Release 信息太大");
                    }
                }
                body = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
            Release r = parseRelease(body);
            if (r == null) throw new IOException("Release 信息看不懂");
            return r;
        }
    }

    /** 解析 GitHub Release JSON;挑第一个 .apk 附件。解析不了返回 null。 */
    @SuppressWarnings("unchecked")
    public static Release parseRelease(String json) {
        try {
            Object v = Json.parse(json);
            if (!(v instanceof Map)) return null;
            Map<String, Object> m = (Map<String, Object>) v;
            Release r = new Release();
            Object tag = m.get("tag_name");
            if (!(tag instanceof String) || ((String) tag).isEmpty()) return null;
            r.version = stripV((String) tag);
            Object body = m.get("body");
            if (body instanceof String) r.notes = ((String) body).trim();
            Object assets = m.get("assets");
            if (assets instanceof List) {
                for (Object a : (List<Object>) assets) {
                    if (!(a instanceof Map)) continue;
                    Map<String, Object> am = (Map<String, Object>) a;
                    Object name = am.get("name");
                    Object url = am.get("browser_download_url");
                    if (name instanceof String && url instanceof String
                            && ((String) name).toLowerCase(java.util.Locale.ROOT)
                                    .endsWith(".apk")) {
                        r.apkName = (String) name;
                        r.apkUrl = (String) url;
                        Object size = am.get("size");
                        if (size instanceof Number) r.apkSize = ((Number) size).longValue();
                        Object digest = am.get("digest");
                        if (digest instanceof String) {
                            r.apkSha256 = parseDigest((String) digest);
                        }
                        break;
                    }
                }
            }
            return r;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** GitHub 资产 digest 形如 sha256:<64位hex>;格式不对返回空,不编造。 */
    public static String parseDigest(String digest) {
        if (digest == null) return "";
        String d = digest.trim();
        if (d.regionMatches(true, 0, "sha256:", 0, 7)) {
            d = d.substring(7).trim();
        } else {
            return "";
        }
        if (!d.matches("[0-9a-fA-F]{64}")) return "";
        return d.toLowerCase(java.util.Locale.ROOT);
    }

    public static String stripV(String tag) {
        String t = tag.trim();
        return (t.startsWith("v") || t.startsWith("V")) ? t.substring(1) : t;
    }

    /** latest 是否比 current 新;按点分数字逐段比,非数字段按 0。 */
    public static boolean isNewer(String latest, String current) {
        return compare(latest, current) > 0;
    }

    public static int compare(String a, String b) {
        String[] pa = stripV(a).split("\\.");
        String[] pb = stripV(b).split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? num(pa[i]) : 0;
            int y = i < pb.length ? num(pb[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    private static int num(String s) {
        StringBuilder d = new StringBuilder();
        for (char ch : s.trim().toCharArray()) {
            if (Character.isDigit(ch)) d.append(ch);
            else break;
        }
        if (d.length() == 0) return 0;
        try {
            return Integer.parseInt(d.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
