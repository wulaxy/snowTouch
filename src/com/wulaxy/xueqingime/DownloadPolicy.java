package com.wulaxy.xueqingime;

import java.net.URI;
import java.util.Locale;

/**
 * 下载供应链边界纯逻辑:只允许 HTTPS(本机回环 http 仅给桌面 mock 自测)、
 * 重定向禁止 https→http 降级、HF 镜像与 GitHub 下载代理只按用户显式填写
 * 改写,默认官方源,非法配置不生效。
 */
public final class DownloadPolicy {
    private DownloadPolicy() {}

    public static boolean isLoopbackHost(String host) {
        if (host == null) return false;
        String h = host.trim().toLowerCase(Locale.ROOT);
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        return h.equals("127.0.0.1") || h.equals("localhost") || h.equals("::1");
    }

    public static boolean isHttpsUrl(String url) {
        try {
            URI u = URI.create(url);
            String scheme = u.getScheme();
            return scheme != null && scheme.equalsIgnoreCase("https")
                    && u.getHost() != null && !u.getHost().isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    /** 允许下载/重定向的地址:https 任意主机;http 仅本机回环。 */
    public static boolean isAllowedUrl(String url) {
        try {
            URI u = URI.create(url);
            String scheme = u.getScheme() == null ? ""
                    : u.getScheme().toLowerCase(Locale.ROOT);
            String host = u.getHost();
            if (scheme.equals("https")) {
                return host != null && !host.isEmpty();
            }
            if (scheme.equals("http")) return isLoopbackHost(host);
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /** 重定向:目标必须合法,且 https 不能降级到 http。 */
    public static boolean redirectAllowed(String fromUrl, String toUrl) {
        if (!isAllowedUrl(toUrl)) return false;
        try {
            URI from = URI.create(fromUrl);
            URI to = URI.create(toUrl);
            if ("https".equalsIgnoreCase(from.getScheme())
                    && !"https".equalsIgnoreCase(to.getScheme())) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 镜像地址规范化:留空返回空;只接受 https://,去掉尾部斜杠。 */
    public static String normalizeMirror(String mirror) {
        String m = mirror == null ? "" : mirror.trim();
        if (m.isEmpty()) return "";
        while (m.endsWith("/")) m = m.substring(0, m.length() - 1);
        return isHttpsUrl(m) ? m : "";
    }

    /** GitHub 下载代理前缀规范化:留空返回空;只接受 https://,保证尾斜杠。 */
    public static String normalizeGithubProxy(String proxy) {
        String p = proxy == null ? "" : proxy.trim();
        if (p.isEmpty() || !isHttpsUrl(p)) return "";
        return p.endsWith("/") ? p : p + "/";
    }

    public static String rewriteHfMirror(String officialUrl, String mirror) {
        if (officialUrl == null) return "";
        String m = normalizeMirror(mirror);
        String prefix = "https://huggingface.co";
        if (m.isEmpty() || !officialUrl.startsWith(prefix)) return officialUrl;
        return m + officialUrl.substring(prefix.length());
    }

    public static String rewriteGithubProxy(String officialUrl, String proxy) {
        if (officialUrl == null) return "";
        String p = normalizeGithubProxy(proxy);
        if (p.isEmpty() || !officialUrl.startsWith("https://github.com/")) {
            return officialUrl;
        }
        return p + officialUrl;
    }
}
