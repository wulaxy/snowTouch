package com.wulaxy.xueqingime;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import okhttp3.FormBody;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 多语言互译(中英/中日/中韩)。
 *
 * 0.0.74 起与云端纠错共用多套服务列表:每套按类型(大模型/DeepL/微软/
 * 火山/腾讯)按顺序故障转移,失败切下一套;全失败或没配服务时用免费
 * 服务兜底:SimplyTranslate(iciba) -> MyMemory(匿名每日额度)。
 * Key 用户自填不内置,日志只记套名/状态/耗时,不记 Key 和原文。
 * 翻译需联网,文本会发到所填服务;其余功能离线。阻塞调用,放后台线程。
 */
public final class Translate {
    private Translate() {}

    // 服务地址(可换镜像;自测指向本地 mock)。默认官方站。
    public static volatile String simplyBase = "https://simplytranslate.org";
    public static volatile String myMemoryBase =
            "https://api.mymemory.translated.net";
    public static volatile String deepLBase = "https://api-free.deepl.com";
    public static volatile String microsoftBase =
            "https://api.cognitive.microsofttranslator.com";
    public static volatile String volcBase =
            "https://translate.volcengineapi.com";
    public static volatile String tencentBase =
            "https://tmt.tencentcloudapi.com";

    /** 原文变化后防抖毫秒数(打字不停不联网)。 */
    public static final int DEBOUNCE_MS = 600;
    private static final String UA = "XueqingIME/0.0.28";
    private static final String FREE_SIMPLY = "免费·SimplyTranslate";
    private static final String FREE_MYMEMORY = "免费·MyMemory";

    // 连接 10s/读 15s,与旧 HttpURLConnection 一致。
    private static final OkHttpClient HTTP = Net.client(10000, 15000);
    private static final MediaType JSON =
            MediaType.parse("application/json; charset=utf-8");
    private static final VoicePolish.Failover TRANSLATE_FAILOVER =
            new VoicePolish.Failover();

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

    /** zhToEn=true 中->英(兼容旧调用);没有配置服务时走免费兜底。 */
    public static String translate(String text, boolean zhToEn) throws Exception {
        return translate(text, zhToEn ? "zh-CN" : "en",
                zhToEn ? "en" : "zh-CN");
    }

    /** from/to 为语言代码(zh-CN/en/ja/ko)。失败抛 Exception。 */
    public static String translate(String text, String from, String to)
            throws Exception {
        return translateWithFailover(Collections.<VoicePolish.Provider>emptyList(),
                text, from, to, null);
    }

    /**
     * 多套列表故障转移 + 免费兜底。providers 来自云端纠错同一列表,
     * 按顺序试启用的套(失败冷却 5 分钟跳过,成功清冷却);全挂或
     * 没配置时依次试 SimplyTranslate、MyMemory,都失败抛错。
     */
    public static String translateWithFailover(
            List<VoicePolish.Provider> providers, String text,
            String from, String to, VoicePolish.AttemptLog log)
            throws Exception {
        return translateWithFailover(providers, text, from, to, log, true);
    }

    /**
     * 同上;allowFree=false 时绝不走免费第三方兜底(未确认或用户在设置
     * 关闭),自有服务没配/全挂就明确报错,不静默发送。
     */
    public static String translateWithFailover(
            List<VoicePolish.Provider> providers, String text,
            String from, String to, VoicePolish.AttemptLog log,
            boolean allowFree) throws Exception {
        String q = text == null ? "" : text.trim();
        if (q.isEmpty()) throw new Exception("没有要翻译的文字");
        if (q.length() > 1000) q = q.substring(0, 1000);
        final String query = q;
        Exception providerError = null;
        if (VoicePolish.hasUsableTranslateProvider(providers)) {
            try {
                VoicePolish.Result r = TRANSLATE_FAILOVER.correct(providers,
                        p -> viaProvider(p, query, from, to), log,
                        System.currentTimeMillis());
                return r.text;
            } catch (Exception e) {
                providerError = e;
            }
        }
        if (!allowFree) {
            if (providerError != null) {
                String pm = LogSanitizer.shortMessage(
                        providerError.getMessage(), 120);
                throw new Exception("免费兜底未开启或未确认,未发送文本;"
                        + "自有翻译服务都失败了(" + pm + ")");
            }
            throw new Exception("没有可用的翻译服务;免费兜底未开启或未确认,未发送文本");
        }
        Exception firstFree;
        long t0 = System.currentTimeMillis();
        try {
            String out = simply(query, from, to);
            logFree(log, FREE_SIMPLY, "success", t0);
            return out;
        } catch (Exception e) {
            firstFree = e;
            logFree(log, FREE_SIMPLY, "fail", t0);
        }
        t0 = System.currentTimeMillis();
        try {
            String out = myMemory(query, from, to);
            logFree(log, FREE_MYMEMORY, "success", t0);
            return out;
        } catch (Exception e) {
            logFree(log, FREE_MYMEMORY, "fail", t0);
            String detail = firstFree.getMessage() == null
                    ? "没返回结果"
                    : LogSanitizer.shortMessage(firstFree.getMessage(), 120);
            if (providerError != null && providerError.getMessage() != null) {
                detail += ";付费线路:" + LogSanitizer.shortMessage(
                        providerError.getMessage(), 120);
            }
            throw new Exception("翻译服务连不上(" + detail + "),检查网络再试");
        }
    }

    /**
     * 单套测连接(设置页「测试」按钮用):按套的类型直接请求一次,
     * 不参与列表故障转移/冷却。阻塞调用,放后台线程。
     */
    public static String testConnection(VoicePolish.Provider p)
            throws Exception {
        if (p == null) throw new Exception("没有这套配置");
        if (p.key == null || p.key.trim().isEmpty()) {
            throw new Exception("还没填 API Key");
        }
        return viaProvider(p, "你好世界", "zh-CN", "en");
    }

    private static void logFree(VoicePolish.AttemptLog log, String name,
                                String status, long t0) {
        if (log != null) {
            log.log(name, status, System.currentTimeMillis() - t0);
        }
    }

    private static String viaProvider(VoicePolish.Provider p, String q,
                                      String from, String to) throws Exception {
        switch (VoicePolish.normalizeType(p.type)) {
            case VoicePolish.TYPE_DEEPL:
                return deepl(p, q, from, to);
            case VoicePolish.TYPE_MICROSOFT:
                return microsoft(p, q, from, to);
            case VoicePolish.TYPE_VOLCENGINE:
                return volcengine(p, q, from, to);
            case VoicePolish.TYPE_TENCENT:
                return tencent(p, q, from, to);
            default:
                return llm(p, q, from, to);
        }
    }

    // ---------- 大模型(OpenAI 兼容) ----------

    /** 翻译提示词:只要译文,不要解释/引号/扩写。 */
    public static String translatePrompt(String from, String to) {
        return "你是翻译器。把用户输入从" + langName(from) + "翻译成"
                + langName(to) + "。只输出译文，不要解释、不要加引号、"
                + "不要扩写，保留原意和语气。";
    }

    private static String langName(String code) {
        if ("zh-CN".equals(code)) return "中文";
        if ("en".equals(code)) return "英语";
        if ("ja".equals(code)) return "日语";
        if ("ko".equals(code)) return "韩语";
        return code == null ? "" : code;
    }

    private static String llm(VoicePolish.Provider p, String q,
                              String from, String to) throws Exception {
        return VoicePolish.correct(p.base, p.model, p.key,
                translatePrompt(from, to), q);
    }

    // ---------- DeepL ----------

    private static String deepl(VoicePolish.Provider p, String q,
                                String from, String to) throws Exception {
        String base = joinBase(p.base, deepLBase);
        String url = base.endsWith("/v2/translate")
                ? base : base + "/v2/translate";
        FormBody.Builder form = new FormBody.Builder()
                .add("text", q)
                .add("target_lang", deeplTarget(to));
        String src = deeplSource(from);
        if (!src.isEmpty()) form.add("source_lang", src);
        Request req = Net.request(url)
                .header("Authorization", "DeepL-Auth-Key " + p.key)
                .header("User-Agent", UA)
                .post(form.build())
                .build();
        Object parsed = Json.parse(httpText(req));
        if (parsed instanceof Map) {
            Object tr = ((Map<?, ?>) parsed).get("translations");
            if (tr instanceof List && !((List<?>) tr).isEmpty()) {
                Object first = ((List<?>) tr).get(0);
                if (first instanceof Map) {
                    Object text = ((Map<?, ?>) first).get("text");
                    if (text instanceof String
                            && !((String) text).trim().isEmpty()) {
                        return ((String) text).trim();
                    }
                }
            }
        }
        throw new Exception("翻译服务没返回结果");
    }

    private static String deeplSource(String code) {
        if ("zh-CN".equals(code)) return "ZH";
        if ("en".equals(code)) return "EN";
        if ("ja".equals(code)) return "JA";
        if ("ko".equals(code)) return "KO";
        return "";
    }

    private static String deeplTarget(String code) {
        if ("zh-CN".equals(code)) return "ZH";
        if ("en".equals(code)) return "EN-US";
        if ("ja".equals(code)) return "JA";
        if ("ko".equals(code)) return "KO";
        return "EN-US";
    }

    // ---------- 微软翻译 ----------

    private static String msLang(String code) {
        if ("zh-CN".equals(code)) return "zh-Hans";
        if ("en".equals(code)) return "en";
        if ("ja".equals(code)) return "ja";
        if ("ko".equals(code)) return "ko";
        return code == null ? "" : code;
    }

    private static String microsoft(VoicePolish.Provider p, String q,
                                    String from, String to) throws Exception {
        String base = joinBase(p.base, microsoftBase);
        String url = base.contains("/translate") ? base : base + "/translate";
        url += (url.contains("?") ? "&" : "?") + "api-version=3.0&from="
                + msLang(from) + "&to=" + msLang(to);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("Text", q);
        String body = Json.stringify(Collections.singletonList(item));
        Request.Builder rb = Net.request(url)
                .header("Ocp-Apim-Subscription-Key", p.key)
                .header("Content-Type", "application/json; charset=utf-8")
                .header("User-Agent", UA)
                .post(RequestBody.create(body, JSON));
        if (!p.model.isEmpty()) {
            rb.header("Ocp-Apim-Subscription-Region", p.model);
        }
        Object parsed = Json.parse(httpText(rb.build()));
        if (parsed instanceof List && !((List<?>) parsed).isEmpty()) {
            Object first = ((List<?>) parsed).get(0);
            if (first instanceof Map) {
                Object tr = ((Map<?, ?>) first).get("translations");
                if (tr instanceof List && !((List<?>) tr).isEmpty()) {
                    Object t0 = ((List<?>) tr).get(0);
                    if (t0 instanceof Map) {
                        Object text = ((Map<?, ?>) t0).get("text");
                        if (text instanceof String
                                && !((String) text).trim().isEmpty()) {
                            return ((String) text).trim();
                        }
                    }
                }
            }
        }
        throw new Exception("翻译服务没返回结果");
    }

    // ---------- 火山翻译(Volcengine 机器翻译) ----------

    private static String volcengine(VoicePolish.Provider p, String q,
                                     String from, String to) throws Exception {
        String[] cred = splitCredential(p.key);
        String base = joinBase(p.base, volcBase);
        URI uri = URI.create(base);
        String host = uri.getRawAuthority() != null
                ? uri.getRawAuthority() : "translate.volcengineapi.com";
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty()
                ? "/" : uri.getRawPath();
        String query = "Action=TranslateText&Version=2020-06-01";
        String url = base + (base.contains("?") ? "&" : "?") + query;
        String region = p.model.isEmpty() ? "cn-north-1" : p.model;
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("SourceLanguage", providerLang(from));
        bodyMap.put("TargetLanguage", providerLang(to));
        bodyMap.put("Text", q);
        String body = Json.stringify(bodyMap);
        String xDate = utcDate("yyyyMMdd'T'HHmmss'Z'", 0L);
        String date = xDate.substring(0, 8);
        String bodyHash = sha256Hex(body);
        String canonicalHeaders = "content-type:application/json\n"
                + "host:" + host + "\n"
                + "x-content-sha256:" + bodyHash + "\n"
                + "x-date:" + xDate + "\n";
        String signedHeaders =
                "content-type;host;x-content-sha256;x-date";
        String canonicalRequest = "POST\n" + path + "\n" + query + "\n"
                + canonicalHeaders + "\n" + signedHeaders + "\n" + bodyHash;
        String scope = date + "/" + region + "/translate/request";
        String stringToSign = "HMAC-SHA256\n" + xDate + "\n" + scope + "\n"
                + sha256Hex(canonicalRequest);
        byte[] kDate = hmac(cred[1].getBytes(StandardCharsets.UTF_8), date);
        byte[] kRegion = hmac(kDate, region);
        byte[] kService = hmac(kRegion, "translate");
        byte[] kSigning = hmac(kService, "request");
        String signature = hex(hmac(kSigning, stringToSign));
        String auth = "HMAC-SHA256 Credential=" + cred[0] + "/" + scope
                + ", SignedHeaders=" + signedHeaders
                + ", Signature=" + signature;
        Request req = Net.request(url)
                .header("Content-Type", "application/json")
                .header("Host", host)
                .header("X-Date", xDate)
                .header("X-Content-Sha256", bodyHash)
                .header("Authorization", auth)
                .header("User-Agent", UA)
                .post(RequestBody.create(body, JSON))
                .build();
        Object parsed = Json.parse(httpText(req));
        String out = findString(parsed, "Translation", "TranslatedText",
                "TargetText", "Text");
        if (!out.isEmpty()) return out;
        throw new Exception("翻译服务没返回结果");
    }

    // ---------- 腾讯翻译(TMT) ----------

    private static String tencent(VoicePolish.Provider p, String q,
                                  String from, String to) throws Exception {
        String[] cred = splitCredential(p.key);
        String base = joinBase(p.base, tencentBase);
        URI uri = URI.create(base);
        String host = uri.getRawAuthority() != null
                ? uri.getRawAuthority() : "tmt.tencentcloudapi.com";
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty()
                ? "/" : uri.getRawPath();
        String region = p.model.isEmpty() ? "ap-guangzhou" : p.model;
        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("SourceText", q);
        bodyMap.put("Source", providerLang(from));
        bodyMap.put("Target", providerLang(to));
        bodyMap.put("ProjectId", 0);
        String body = Json.stringify(bodyMap);
        long ts = System.currentTimeMillis() / 1000L;
        String date = utcDate("yyyy-MM-dd", ts * 1000L);
        String contentType = "application/json; charset=utf-8";
        String canonicalHeaders = "content-type:" + contentType + "\n"
                + "host:" + host + "\n";
        String signedHeaders = "content-type;host";
        String canonicalRequest = "POST\n" + path + "\n\n"
                + canonicalHeaders + "\n" + signedHeaders + "\n"
                + sha256Hex(body);
        String scope = date + "/tmt/tc3_request";
        String stringToSign = "TC3-HMAC-SHA256\n" + ts + "\n" + scope + "\n"
                + sha256Hex(canonicalRequest);
        byte[] secretDate = hmac(("TC3" + cred[1])
                .getBytes(StandardCharsets.UTF_8), date);
        byte[] secretService = hmac(secretDate, "tmt");
        byte[] secretSigning = hmac(secretService, "tc3_request");
        String signature = hex(hmac(secretSigning, stringToSign));
        String auth = "TC3-HMAC-SHA256 Credential=" + cred[0] + "/" + scope
                + ", SignedHeaders=" + signedHeaders
                + ", Signature=" + signature;
        Request req = Net.request(base)
                .header("Content-Type", contentType)
                .header("Host", host)
                .header("X-TC-Action", "TextTranslate")
                .header("X-TC-Timestamp", String.valueOf(ts))
                .header("X-TC-Version", "2018-03-21")
                .header("X-TC-Region", region)
                .header("Authorization", auth)
                .header("User-Agent", UA)
                .post(RequestBody.create(body, JSON))
                .build();
        Object parsed = Json.parse(httpText(req));
        if (parsed instanceof Map) {
            Object resp = ((Map<?, ?>) parsed).get("Response");
            if (resp instanceof Map) {
                Object err = ((Map<?, ?>) resp).get("Error");
                if (err instanceof Map) {
                    Object msg = ((Map<?, ?>) err).get("Message");
                    throw new Exception("翻译服务报错:"
                            + (msg == null ? "未知错误"
                                    : LogSanitizer.shortMessage(
                                            String.valueOf(msg), 120)));
                }
                Object text = ((Map<?, ?>) resp).get("TargetText");
                if (text instanceof String
                        && !((String) text).trim().isEmpty()) {
                    return ((String) text).trim();
                }
            }
        }
        throw new Exception("翻译服务没返回结果");
    }

    // ---------- 免费兜底服务 ----------

    private static String simply(String q, String from, String to)
            throws Exception {
        String url = simplyBase + "/api/translate/?engine=iciba"
                + "&from=" + from
                + "&to=" + to
                + "&text=" + URLEncoder.encode(q, "UTF-8");
        Request req = Net.request(url)
                .header("User-Agent", UA)
                .build();
        Object parsed = Json.parse(httpText(req));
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
        Request req = Net.request(url)
                .header("User-Agent", UA)
                .build();
        Object parsed = Json.parse(httpText(req));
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

    // ---------- HTTP / 签名工具 ----------

    private static String httpText(Request req) throws Exception {
        try (Response resp = HTTP.newCall(req).execute()) {
            int code = resp.code();
            ResponseBody body = resp.body();
            String text = body == null ? ""
                    : new String(body.bytes(), StandardCharsets.UTF_8);
            if (code == 401 || code == 403) {
                throw new Exception("API Key 不对或没权限(HTTP " + code + ")");
            }
            if (code >= 400) {
                throw new Exception("服务返回 HTTP " + code);
            }
            return text;
        }
    }

    private static String joinBase(String base, String fallback) {
        String b = base == null ? "" : base.trim();
        if (b.isEmpty()) b = fallback;
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b;
    }

    private static String[] splitCredential(String key) throws Exception {
        String k = key == null ? "" : key.trim();
        int sep = k.indexOf(':');
        if (sep <= 0 || sep >= k.length() - 1) {
            throw new Exception("Key 要填 AK:SK / SecretId:SecretKey");
        }
        return new String[]{k.substring(0, sep), k.substring(sep + 1)};
    }

    private static String providerLang(String code) {
        if ("zh-CN".equals(code)) return "zh";
        if ("en".equals(code)) return "en";
        if ("ja".equals(code)) return "ja";
        if ("ko".equals(code)) return "ko";
        return code == null ? "zh" : code;
    }

    private static String utcDate(String pattern, long epochMs) {
        long ms = epochMs == 0L ? System.currentTimeMillis() : epochMs;
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(ms));
    }

    private static byte[] hmac(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return hex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    /** 从响应 JSON 里按字段名递归找第一个非空字符串(兼容不同网关包装)。 */
    private static String findString(Object node, String... keys) {
        if (node instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) node;
            for (String k : keys) {
                Object v = map.get(k);
                if (v instanceof String && !((String) v).trim().isEmpty()
                        && !k.equals("RequestId")) {
                    return ((String) v).trim();
                }
            }
            for (Object v : map.values()) {
                String found = findString(v, keys);
                if (!found.isEmpty()) return found;
            }
        } else if (node instanceof List) {
            for (Object v : (List<?>) node) {
                String found = findString(v, keys);
                if (!found.isEmpty()) return found;
            }
        }
        return "";
    }
}
