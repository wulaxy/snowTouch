package com.wulaxy.xueqingime;

import java.util.regex.Pattern;

/**
 * 日志/异常消息脱敏纯逻辑:不写原文、API Key、密码;服务端返回压成单行
 * 短摘要。桌面自测钉住常见形态(Bearer/sk-/查询参数/JSON 字段)。
 */
public final class LogSanitizer {
    private LogSanitizer() {}

    private static final Pattern BEARER = Pattern.compile(
            "(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]{4,}");
    private static final Pattern SK_KEY = Pattern.compile(
            "(?i)(sk-)[A-Za-z0-9._-]{6,}");
    private static final Pattern QUERY_SECRET = Pattern.compile(
            "(?i)([?&](?:text|q|query|key|api_key|apikey|token|password|"
                    + "pass|secret|access_token)=)[^&\\s\"']*");
    private static final Pattern HEADER_OR_PAIR = Pattern.compile(
            "(?i)((?:DeepL-Auth-Key|Ocp-Apim-Subscription-Key|X-Api-Key|"
                    + "Authorization|api[_-]?key|access_token|token|password|"
                    + "passwd|secret|key)\\s*[:=]\\s*)([^\\s,;\"'&}]+)");
    private static final Pattern JSON_FIELD = Pattern.compile(
            "(?i)(\"(?:key|api_key|apiKey|token|password|text|q|content|"
                    + "prompt)\"\\s*:\\s*\")[^\"]*(\")");
    private static final Pattern SPACE_RUN = Pattern.compile("\\s+");

    public static String sanitize(String s) {
        if (s == null || s.isEmpty()) return "";
        String out = BEARER.matcher(s).replaceAll("$1***");
        out = SK_KEY.matcher(out).replaceAll("$1***");
        out = QUERY_SECRET.matcher(out).replaceAll("$1***");
        out = HEADER_OR_PAIR.matcher(out).replaceAll("$1***");
        out = JSON_FIELD.matcher(out).replaceAll("$1***$2");
        return out;
    }

    /** 服务端返回/异常消息给用户或日志看:脱敏 + 单行 + 截断。 */
    public static String shortMessage(String s, int maxChars) {
        String out = SPACE_RUN.matcher(sanitize(s)).replaceAll(" ").trim();
        if (maxChars > 0 && out.length() > maxChars) {
            out = out.substring(0, maxChars) + "…";
        }
        return out;
    }
}
