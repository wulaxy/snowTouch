package com.wulaxy.xueqingime;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 云端语音纠错(0.0.17,豆包式整段纠错):本地识别出原文先上屏,
 * 后台把这段文字发到用户自己填的 OpenAI 兼容接口(预设智谱),
 * 纠错结果只预览、点按才替换,不直接覆盖。开关默认关,Key 只存本机。
 * 请求构造/响应解析/异步上下文校验抽成纯逻辑,可自测(tools/VoicePolishSelfTest)。
 */
public final class VoicePolish {
    private VoicePolish() {}

    public static final String DEFAULT_BASE =
            "https://open.bigmodel.cn/api/paas/v4/";
    public static final String DEFAULT_MODEL = "glm-4.7-flash";
    public static final String DEFAULT_PROMPT =
            "你是语音转文字纠错器。修正错别字和同音字，加标点断句，"
                    + "去掉嗯啊那个等赘词，保留原意和语气，不扩写不解释，"
                    + "只输出修正后的文本。";

    /** 要不要走云端纠错:开关开、填了 Key、非翻译/非密码框、原文非空。 */
    public static boolean shouldCorrect(boolean enabled, String apiKey,
                                        boolean translateMode, boolean password,
                                        String text) {
        return enabled
                && apiKey != null && !apiKey.trim().isEmpty()
                && !translateMode && !password
                && text != null && !text.trim().isEmpty();
    }

    /** Base URL 拼成 chat/completions 端点;已带完整路径就不重复拼。 */
    public static String endpoint(String base) {
        String b = base == null ? "" : base.trim();
        if (b.isEmpty()) b = DEFAULT_BASE;
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        if (b.endsWith("/chat/completions")) return b;
        return b + "/chat/completions";
    }

    /** 提示词为空时回默认,免得发一条没指令的请求。 */
    public static String effectivePrompt(String prompt) {
        return prompt == null || prompt.trim().isEmpty()
                ? DEFAULT_PROMPT : prompt.trim();
    }

    public static String effectiveModel(String model) {
        return model == null || model.trim().isEmpty()
                ? DEFAULT_MODEL : model.trim();
    }

    /** OpenAI 兼容 chat 请求体:system=提示词,user=原文。 */
    public static String buildRequestBody(String model, String prompt, String text) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("model", effectiveModel(model));
        List<Object> messages = new ArrayList<>();
        Map<String, Object> sys = new LinkedHashMap<>();
        sys.put("role", "system");
        sys.put("content", effectivePrompt(prompt));
        messages.add(sys);
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("role", "user");
        user.put("content", text == null ? "" : text);
        messages.add(user);
        root.put("messages", messages);
        root.put("temperature", 0.2);
        root.put("stream", false);
        return Json.stringify(root);
    }

    /** 解析 chat 响应,取 choices[0].message.content;错误/空结果抛带原因的异常。 */
    @SuppressWarnings("unchecked")
    public static String parseResponse(String json) throws Exception {
        Object parsed;
        try {
            parsed = Json.parse(json == null ? "" : json);
        } catch (Exception e) {
            throw new Exception("纠错服务返回看不懂");
        }
        if (parsed instanceof Map) {
            Map<String, Object> root = (Map<String, Object>) parsed;
            Object err = root.get("error");
            if (err instanceof Map) {
                Object msg = ((Map<?, ?>) err).get("message");
                throw new Exception(msg == null ? "纠错服务报错"
                        : "纠错服务报错:" + msg);
            }
            if (err instanceof String && !((String) err).trim().isEmpty()) {
                throw new Exception("纠错服务报错:" + err);
            }
            Object choices = root.get("choices");
            if (choices instanceof List && !((List<?>) choices).isEmpty()) {
                Object first = ((List<?>) choices).get(0);
                if (first instanceof Map) {
                    Object message = ((Map<?, ?>) first).get("message");
                    if (message instanceof Map) {
                        Object content = ((Map<?, ?>) message).get("content");
                        if (content instanceof String) {
                            String out = cleanResult((String) content);
                            if (!out.isEmpty()) return out;
                        }
                    }
                    // 有些兼容接口把结果放在 text 字段
                    Object text = ((Map<?, ?>) first).get("text");
                    if (text instanceof String) {
                        String out = cleanResult((String) text);
                        if (!out.isEmpty()) return out;
                    }
                }
            }
        }
        throw new Exception("纠错服务没返回结果");
    }

    /** 去掉模型偶尔带的代码围栏和首尾空白,不动正文。 */
    public static String cleanResult(String s) {
        if (s == null) return "";
        String out = s.trim();
        if (out.startsWith("```")) {
            int nl = out.indexOf('\n');
            if (nl >= 0) out = out.substring(nl + 1).trim();
            if (out.endsWith("```")) {
                out = out.substring(0, out.length() - 3).trim();
            }
        }
        return out;
    }

    /**
     * 异步上下文校验:每次纠错发一个 version,用户继续打字/切框就作废,
     * 旧结果回来直接丢弃,免得覆盖后续输入(与璃萱讨论定的 P1)。
     */
    public static final class Tracker {
        private int version;
        private String original = "";

        /** 开始一次纠错,返回这次的 version。 */
        public synchronized int begin(String originalText) {
            original = originalText == null ? "" : originalText;
            return ++version;
        }

        /** 用户继续输入/切框:在途与待预览的结果全部作废。 */
        public synchronized void invalidate() {
            version++;
            original = "";
        }

        public synchronized boolean isCurrent(int v) {
            return v == version && !original.isEmpty();
        }

        public synchronized String original() {
            return original;
        }
    }

    /** 阻塞调用,放后台线程。失败抛 Exception,message 是给用户看的原因。 */
    public static String correct(String base, String model, String apiKey,
                                 String prompt, String text) throws Exception {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new Exception("还没填 API Key");
        }
        String body = buildRequestBody(model, prompt, text);
        HttpURLConnection conn = (HttpURLConnection)
                new URL(endpoint(base)).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(20000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
        conn.setRequestProperty("User-Agent", "XueqingIME/0.0.19");
        try {
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream()
                    : conn.getInputStream();
            String resp = "";
            if (in != null) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    char[] buf = new char[4096];
                    int n;
                    while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
                }
                resp = sb.toString();
            }
            if (code == 401 || code == 403) {
                throw new Exception("API Key 不对或没权限(HTTP " + code + ")");
            }
            if (code >= 400) {
                // 尽量把服务端 error.message 带出来,带不出就报状态码
                try {
                    parseResponse(resp);
                } catch (Exception e) {
                    if (e.getMessage() != null
                            && e.getMessage().startsWith("纠错服务报错")) {
                        throw e;
                    }
                }
                throw new Exception("纠错服务返回 HTTP " + code);
            }
            return parseResponse(resp);
        } finally {
            conn.disconnect();
        }
    }

    /** 测试连接:发一句短的,通了返回纠错后的样子。阻塞调用,放后台线程。 */
    public static String testConnection(String base, String model,
                                        String apiKey, String prompt)
            throws Exception {
        return correct(base, model, apiKey, prompt, "嗯那个我今天想去买点东西");
    }
}
