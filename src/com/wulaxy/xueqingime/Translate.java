package com.wulaxy.xueqingime;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 多语言互译(中英/中日/中韩),免费免 key 服务。主:SimplyTranslate
 * 的 iciba 引擎(云端实测中英互译通);
 * 备:MyMemory(匿名有每日额度,超了会返回 429 提示)。
 * 翻译需联网,文本会发到上述服务;其余功能离线。阻塞调用,放后台线程。
 */
public final class Translate {
    private Translate() {}

    // 服务地址(可换镜像;自测指向本地 mock)。默认官方站。
    public static volatile String simplyBase = "https://simplytranslate.org";
    public static volatile String myMemoryBase =
            "https://api.mymemory.translated.net";

    // 连接 10s/读 15s,与旧 HttpURLConnection 一致。
    private static final OkHttpClient HTTP = Net.client(10000, 15000);

    public static boolean looksChinese(String text) {
        int zh = 0;
        int en = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) zh++;
            else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) en++;
        }
        return zh >= 3 || (zh > 0 && zh * 2 >= en);
    }

    /** zhToEn=true 中->英(兼容旧调用)。 */
    public static String translate(String text, boolean zhToEn) throws Exception {
        return translate(text, zhToEn ? "zh-CN" : "en",
                zhToEn ? "en" : "zh-CN");
    }

    /** from/to 为语言代码(zh-CN/en/ja/ko)。失败抛 Exception。 */
    public static String translate(String text, String from, String to)
            throws Exception {
        String q = text == null ? "" : text.trim();
        if (q.isEmpty()) throw new Exception("没有要翻译的文字");
        if (q.length() > 1000) q = q.substring(0, 1000);
        Exception firstError;
        try {
            return simply(q, from, to);
        } catch (Exception e) {
            firstError = e;
        }
        try {
            return myMemory(q, from, to);
        } catch (Exception e) {
            throw new Exception("翻译服务连不上(" + firstError.getMessage()
                    + "),检查网络再试");
        }
    }

    private static String simply(String q, String from, String to)
            throws Exception {
        String url = simplyBase + "/api/translate/?engine=iciba"
                + "&from=" + from
                + "&to=" + to
                + "&text=" + URLEncoder.encode(q, "UTF-8");
        Object parsed = Json.parse(httpGet(url));
        if (parsed instanceof Map) {
            Object t = ((Map<?, ?>) parsed).get("translated_text");
            if (t instanceof String && !((String) t).trim().isEmpty()) {
                return ((String) t).trim();
            }
        }
        throw new Exception("翻译服务没返回结果");
    }

    private static String myMemory(String q, String from, String to)
            throws Exception {
        String url = myMemoryBase + "/get?q="
                + URLEncoder.encode(q, "UTF-8")
                + "&langpair=" + from + "%7C" + to;
        Object parsed = Json.parse(httpGet(url));
        if (parsed instanceof Map) {
            Map<?, ?> root = (Map<?, ?>) parsed;
            Object status = root.get("responseStatus");
            Object data = root.get("responseData");
            if (data instanceof Map) {
                Object t = ((Map<?, ?>) data).get("translatedText");
                if (t instanceof String && !((String) t).trim().isEmpty()
                        && !"429".equals(String.valueOf(status))
                        && !((String) t).startsWith("MYMEMORY WARNING")) {
                    return ((String) t).trim();
                }
            }
            if ("429".equals(String.valueOf(status))) {
                throw new Exception("免费翻译额度用完了,明天再试");
            }
        }
        throw new Exception("翻译服务没返回结果");
    }

    private static String httpGet(String url) throws Exception {
        Request req = Net.request(url)
                .header("User-Agent", "XueqingIME/0.0.28")
                .build();
        try (Response resp = HTTP.newCall(req).execute()) {
            int code = resp.code();
            ResponseBody body = resp.body();
            // 错误响应也读 body:MyMemory 的 429 说明在 body 里,
            // 上层靠它区分额度用完与连不上(与旧实现一致)。
            String text = body == null ? ""
                    : new String(body.bytes(), StandardCharsets.UTF_8);
            if (code >= 400 && text.isEmpty()) {
                throw new Exception("HTTP " + code);
            }
            return text;
        }
    }
}
