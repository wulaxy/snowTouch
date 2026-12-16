package com.wulaxy.xueqingime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 检查更新:手动点才查 GitHub 最新 Release,不自动弹窗骚扰。
 * 仓库路径还没定,下面 REPO 是占位,定下来改这一处即可。Release 的 tag 形如 v0.0.41,附件放 APK。
 * 有新版只在设置「关于」里提示,下载走 ModelDownload 断点续传,
 * 下完由用户点安装,不静默装。
 */
public final class UpdateCheck {
    public static final String REPO = "wulaxy/snowTouch"; // 占位,仓库名待定
    public static final String LATEST_API =
            "https://api.github.com/repos/" + REPO + "/releases/latest";

    public static final class Release {
        public String version = "";   // 去掉 v 前缀,如 0.0.41
        public String apkName = "";
        public String apkUrl = "";
        public long apkSize = -1;
        public String notes = "";
    }

    private UpdateCheck() {}

    /** 查最新 Release;没有 Release(404)抛 IOException 说明。 */
    public static Release fetchLatest() throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(LATEST_API).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "snowTouch");
        try {
            int code = c.getResponseCode();
            if (code == 404) throw new IOException("GitHub 上还没有 Release");
            if (code < 200 || code >= 300) {
                throw new IOException("检查更新失败 HTTP " + code);
            }
            String body;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > 2_000_000) throw new IOException("Release 信息太大");
                }
                body = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
            Release r = parseRelease(body);
            if (r == null) throw new IOException("Release 信息看不懂");
            return r;
        } finally {
            c.disconnect();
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
                        break;
                    }
                }
            }
            return r;
        } catch (RuntimeException e) {
            return null;
        }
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
