package com.wulaxy.xueqingime;

import java.nio.charset.StandardCharsets;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * 云端语音纠错(0.0.17,豆包式整段纠错):本地识别出原文先上屏,
 * 后台把这段文字发到用户自己填的 OpenAI 兼容接口(预设智谱),
 * 纠错结果只预览、点按才替换,不直接覆盖。开关默认关,Key 随完全体备份到坚果云。
 * 请求构造/响应解析/异步上下文校验抽成纯逻辑,可自测(tools/VoicePolishSelfTest)。
 */
public final class VoicePolish {
    private VoicePolish() {}

    // 连接 8s/读 20s,与旧 HttpURLConnection 一致。
    private static final OkHttpClient HTTP = Net.client(8000, 20000);
    private static final MediaType JSON =
            MediaType.parse("application/json; charset=utf-8");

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
                        : "纠错服务报错:" + LogSanitizer.shortMessage(
                                String.valueOf(msg), 120));
            }
            if (err instanceof String && !((String) err).trim().isEmpty()) {
                throw new Exception("纠错服务报错:" + LogSanitizer.shortMessage(
                        (String) err, 120));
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


    // ---------- 0.0.70 多套列表故障转移 ----------
    // 0.0.74 翻译与纠错共用同一列表:每套标类型,大模型两类都能用,
    // 专用翻译只用于翻译;旧配置/旧备份没有类型字段按大模型兼容。

    public static final String TYPE_LLM = "llm";
    public static final String TYPE_DEEPL = "deepl";
    public static final String TYPE_MICROSOFT = "microsoft";
    public static final String TYPE_VOLCENGINE = "volcengine";
    public static final String TYPE_TENCENT = "tencent";
    public static final String[] TYPES = {
            TYPE_LLM, TYPE_DEEPL, TYPE_MICROSOFT, TYPE_VOLCENGINE, TYPE_TENCENT};
    public static final String[] TYPE_LABELS = {
            "大模型", "DeepL", "微软", "火山", "腾讯"};

    public static String normalizeType(String type) {
        String t = trim(type);
        for (String known : TYPES) if (known.equals(t)) return t;
        return TYPE_LLM;
    }

    public static String typeLabel(String type) {
        String t = normalizeType(type);
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i].equals(t)) return TYPE_LABELS[i];
        }
        return TYPE_LABELS[0];
    }

    public static String typeHint(String type) {
        String t = normalizeType(type);
        switch (t) {
            case TYPE_DEEPL:
                return "专用翻译 · 地址留空用官方,Key 填 DeepL 密钥";
            case TYPE_MICROSOFT:
                return "专用翻译 · Key 填订阅密钥,模型栏可填区域(可选)";
            case TYPE_VOLCENGINE:
                return "专用翻译 · Key 填 AK:SK,模型栏填区域(默认 cn-north-1)";
            case TYPE_TENCENT:
                return "专用翻译 · Key 填 SecretId:SecretKey,模型栏填区域(默认 ap-guangzhou)";
            default:
                return "大模型(OpenAI 兼容) · 同时用于云端纠错和翻译";
        }
    }

    public static String nextType(String type) {
        String cur = normalizeType(type);
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i].equals(cur)) return TYPES[(i + 1) % TYPES.length];
        }
        return TYPE_LLM;
    }

    /** 一套云端服务配置(纠错/翻译共用)。Key 只存本机/完全体备份,不内置。 */
    public static final class Provider {
        public String name;
        public String type;
        public String base;
        public String model;
        public String key;
        public boolean enabled;

        public Provider(String name, String base, String model,
                        String key, boolean enabled) {
            this(name, TYPE_LLM, base, model, key, enabled);
        }

        public Provider(String name, String type, String base, String model,
                        String key, boolean enabled) {
            this.name = trim(name);
            this.type = normalizeType(type);
            this.base = trim(base);
            this.model = trim(model);
            this.key = trim(key);
            this.enabled = enabled;
        }

        public Provider copy() {
            return new Provider(name, type, base, model, key, enabled);
        }

        public boolean usable() {
            return enabled && !key.isEmpty();
        }

        /** 云端纠错只认 OpenAI 兼容大模型套。 */
        public boolean usableForPolish() {
            return usable() && TYPE_LLM.equals(type);
        }

        /** 翻译可用大模型或专用翻译套(只需启用且填了 Key)。 */
        public boolean usableForTranslate() {
            return usable();
        }

        /** 冷却身份:类型+名称+地址+模型,不含 Key。 */
        String cooldownId() {
            return type + "\n" + name + "\n" + base + "\n" + model;
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    public static boolean hasUsableProvider(List<Provider> providers) {
        return hasUsableProvider(providers, null);
    }

    public static boolean hasUsableProvider(List<Provider> providers,
                                            String type) {
        if (providers == null) return false;
        for (Provider p : providers) {
            if (p != null && p.usable()
                    && (type == null || type.equals(p.type))) return true;
        }
        return false;
    }

    public static boolean hasUsablePolishProvider(
            List<Provider> providers) {
        return hasUsableProvider(providers, TYPE_LLM);
    }

    public static boolean hasUsableTranslateProvider(
            List<Provider> providers) {
        return hasUsableProvider(providers, null);
    }

    public static boolean shouldCorrect(boolean enabled,
                                        List<Provider> providers,
                                        boolean translateMode,
                                        boolean password, String text) {
        return enabled && hasUsablePolishProvider(providers)
                && !translateMode && !password
                && text != null && !text.trim().isEmpty();
    }

    /** 旧单套配置迁移为列表第一套,Key 原样保留。 */
    public static List<Provider> migrateLegacy(String base, String model,
                                               String key) {
        String b = trim(base);
        String name = b.contains("bigmodel") ? "智谱"
                : b.contains("modelscope") ? "魔搭" : "服务1";
        List<Provider> out = new ArrayList<>();
        out.add(new Provider(name,
                b.isEmpty() ? DEFAULT_BASE : b,
                trim(model).isEmpty() ? DEFAULT_MODEL : trim(model),
                trim(key), true));
        return out;
    }

    public static List<Object> providersToObject(List<Provider> providers) {
        List<Object> out = new ArrayList<>();
        if (providers == null) return out;
        for (int i = 0; i < providers.size(); i++) {
            Provider p = providers.get(i);
            if (p == null) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", normalizeType(p.type));
            m.put("name", p.name.isEmpty() ? "服务" + (i + 1) : p.name);
            m.put("base", p.base);
            m.put("model", p.model);
            m.put("key", p.key);
            m.put("enabled", p.enabled);
            out.add(m);
        }
        return out;
    }

    public static String providersToJson(List<Provider> providers) {
        return Json.stringify(providersToObject(providers));
    }

    @SuppressWarnings("unchecked")
    public static List<Provider> providersFromObject(Object parsed) {
        List<Provider> out = new ArrayList<>();
        if (!(parsed instanceof List)) return out;
        List<?> list = (List<?>) parsed;
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            if (!(item instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) item;
            String name = str(m.get("name"));
            out.add(new Provider(
                    name.isEmpty() ? "服务" + (i + 1) : name,
                    normalizeType(str(m.get("type"))),
                    str(m.get("base")), str(m.get("model")),
                    str(m.get("key")),
                    !(m.get("enabled") instanceof Boolean)
                            || (Boolean) m.get("enabled")));
        }
        return out;
    }

    public static List<Provider> providersFromJson(String json) {
        if (json == null || json.trim().isEmpty()) return new ArrayList<>();
        try {
            return providersFromObject(Json.parse(json));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static String str(Object o) {
        return o instanceof String ? trim((String) o) : "";
    }

    /**
     * 备份恢复时定纠错列表:新备份带列表且有 Key 就整表用它;
     * 新备份列表全空 Key 时不抹本机已填的;旧备份没列表就从旧
     * 单套字段迁移,旧备份 Key 为空时保留本机第一套 Key。
     */
    public static List<Provider> resolveBackupProviders(
            List<Provider> current, Object incomingProviders,
            String legacyBase, String legacyModel, String legacyKey) {
        if (incomingProviders instanceof List) {
            List<Provider> incoming = providersFromObject(incomingProviders);
            if (!incoming.isEmpty()) {
                boolean anyKey = false;
                for (Provider p : incoming) anyKey |= !p.key.isEmpty();
                if (anyKey || !hasAnyKey(current)) return incoming;
                return copyProviders(current);
            }
        }
        List<Provider> migrated =
                migrateLegacy(legacyBase, legacyModel, legacyKey);
        if (migrated.get(0).key.isEmpty() && hasAnyKey(current)) {
            for (Provider p : current) {
                if (!p.key.isEmpty()) {
                    migrated.get(0).key = p.key;
                    break;
                }
            }
        }
        return migrated;
    }

    public static boolean hasAnyKey(List<Provider> providers) {
        if (providers == null) return false;
        for (Provider p : providers) {
            if (p != null && !p.key.isEmpty()) return true;
        }
        return false;
    }

    public static List<Provider> copyProviders(List<Provider> providers) {
        List<Provider> out = new ArrayList<>();
        if (providers != null) {
            for (Provider p : providers) if (p != null) out.add(p.copy());
        }
        return out;
    }

    /** 列表上下移,返回新列表;越界原样返回副本。 */
    public static List<Provider> moveProvider(List<Provider> providers,
                                              int index, int delta) {
        List<Provider> out = copyProviders(providers);
        int target = index + delta;
        if (index < 0 || index >= out.size()
                || target < 0 || target >= out.size()) return out;
        Provider p = out.remove(index);
        out.add(target, p);
        return out;
    }

    // ---------- 多配置当前使用项 ----------

    /** 当前项下标归一:空列表返回 -1,越界/负数回落第一套。 */
    public static int clampCurrent(int index, int size) {
        if (size <= 0) return -1;
        if (index < 0 || index >= size) return 0;
        return index;
    }

    public static Provider currentProvider(List<Provider> providers,
                                           int currentIndex) {
        int idx = clampCurrent(currentIndex,
                providers == null ? 0 : providers.size());
        if (idx < 0) return null;
        return providers.get(idx);
    }

    /** 实际请求只用当前选中项;其余配置保存备用,不静默换用其它 Key。 */
    public static List<Provider> activeProviders(List<Provider> providers,
                                                 int currentIndex) {
        List<Provider> out = new ArrayList<>();
        Provider p = currentProvider(providers, currentIndex);
        if (p != null) out.add(p);
        return out;
    }

    /** 上移/下移后当前项跟随原配置移动。 */
    public static int currentAfterMove(int current, int index, int delta,
                                       int size) {
        int cur = clampCurrent(current, size);
        if (cur < 0) return -1;
        int target = index + delta;
        if (index < 0 || index >= size || target < 0 || target >= size) {
            return cur;
        }
        if (cur == index) return target;
        if (index < target) {
            if (cur > index && cur <= target) return cur - 1;
        } else {
            if (cur >= target && cur < index) return cur + 1;
        }
        return cur;
    }

    /** 删除某项后当前项:删当前回落第一套,删前面项跟随后移,删后面项不变。 */
    public static int currentAfterDelete(int current, int index, int size) {
        int cur = clampCurrent(current, size);
        if (cur < 0 || index < 0 || index >= size) return cur;
        int left = size - 1;
        if (left <= 0) return -1;
        if (index < cur) cur = cur - 1;
        else if (index == cur) cur = 0;
        return clampCurrent(cur, left);
    }

    /** 备份恢复后当前项:新备份列表覆盖时用备份当前项,保留本机列表时沿用本机当前项。 */
    public static int resolveBackupCurrent(Object incomingCurrent,
                                           int restoredSize,
                                           int currentIndex,
                                           boolean usedIncoming) {
        if (restoredSize <= 0) return -1;
        if (!usedIncoming) return clampCurrent(currentIndex, restoredSize);
        int idx = incomingCurrent instanceof Number
                ? ((Number) incomingCurrent).intValue() : 0;
        return clampCurrent(idx, restoredSize);
    }

    /** 单套尝试(自测注入 mock,真机走 correct)。 */
    public interface Attempt {
        String run(Provider provider) throws Exception;
    }

    /** 尝试日志:只给套名/状态/耗时,绝不带 Key 和原文。 */
    public interface AttemptLog {
        void log(String providerName, String status, long elapsedMs);
    }

    public static final class Result {
        public final String text;
        public final String providerName;

        Result(String text, String providerName) {
            this.text = text;
            this.providerName = providerName;
        }
    }

    /**
     * 故障转移:按列表顺序依次试启用的套,任一失败(超时/网络/
     * 429/5xx/空返回/解析失败/Key 不对)切下一套;失败套冷却
     * 一段时间跳过,成功清冷却。全部在冷却时仍按顺序试,不让
     * 用户干等冷却结束。全挂抛错,上层保留本地原文。
     */
    public static final class Failover {
        public static final long DEFAULT_COOLDOWN_MS = 5 * 60 * 1000L;
        private final long cooldownMs;
        private final Map<String, Long> cooldownUntil = new HashMap<>();

        public Failover() { this(DEFAULT_COOLDOWN_MS); }

        public Failover(long cooldownMs) {
            this.cooldownMs = Math.max(0, cooldownMs);
        }

        public synchronized boolean cooling(Provider p, long nowMs) {
            Long until = cooldownUntil.get(p.cooldownId());
            return until != null && until > nowMs;
        }

        public synchronized void markSuccess(Provider p) {
            cooldownUntil.remove(p.cooldownId());
        }

        public synchronized void markFailure(Provider p, long nowMs) {
            cooldownUntil.put(p.cooldownId(), nowMs + cooldownMs);
        }

        public Result correct(List<Provider> providers, Attempt attempt,
                              AttemptLog log, long nowMs) throws Exception {
            List<Provider> usable = new ArrayList<>();
            if (providers != null) {
                for (Provider p : providers) {
                    if (p != null && p.usable()) usable.add(p);
                }
            }
            if (usable.isEmpty()) throw new Exception("还没填 API Key");
            List<Provider> order = new ArrayList<>();
            for (Provider p : usable) {
                if (!cooling(p, nowMs)) order.add(p);
            }
            if (order.isEmpty()) {
                order.addAll(usable); // 全冷却也依次试,不干等
            } else {
                for (Provider p : usable) {
                    if (cooling(p, nowMs) && log != null) {
                        log.log(p.name, "cooldown-skip", 0);
                    }
                }
            }
            Exception last = null;
            for (Provider p : order) {
                long t0 = System.currentTimeMillis();
                try {
                    String out = attempt.run(p);
                    if (out == null || out.trim().isEmpty()) {
                        throw new Exception("纠错服务没返回结果");
                    }
                    markSuccess(p);
                    if (log != null) {
                        log.log(p.name, "success",
                                System.currentTimeMillis() - t0);
                    }
                    return new Result(out.trim(), p.name);
                } catch (Exception e) {
                    last = e;
                    markFailure(p, nowMs);
                    if (log != null) {
                        log.log(p.name, "fail",
                                System.currentTimeMillis() - t0);
                    }
                }
            }
            throw last == null ? new Exception("纠错服务没返回结果") : last;
        }
    }

    private static final Failover SHARED_FAILOVER = new Failover();

    /** 按列表故障转移纠错(只挑大模型套,专用翻译套跳过)。阻塞调用,放后台线程;全挂抛错上层保留原文。 */
    public static Result correctWithFailover(List<Provider> providers,
                                             String prompt, String text,
                                             AttemptLog log)
            throws Exception {
        List<Provider> llmOnly = new ArrayList<>();
        if (providers != null) {
            for (Provider p : providers) {
                if (p != null && p.usableForPolish()) llmOnly.add(p);
            }
        }
        return SHARED_FAILOVER.correct(llmOnly,
                p -> correct(p.base, p.model, p.key, prompt, text),
                log, System.currentTimeMillis());
    }

    /** 单套测连接:不走故障转移,结果同步进冷却状态。阻塞调用。 */
    public static String testConnection(Provider provider, String prompt)
            throws Exception {
        try {
            String r = correct(provider.base, provider.model, provider.key,
                    prompt, "嗯那个我今天想去买点东西");
            SHARED_FAILOVER.markSuccess(provider);
            return r;
        } catch (Exception e) {
            SHARED_FAILOVER.markFailure(provider,
                    System.currentTimeMillis());
            throw e;
        }
    }

    /** 阻塞调用,放后台线程。失败抛 Exception,message 是给用户看的原因。 */
    public static String correct(String base, String model, String apiKey,
                                 String prompt, String text) throws Exception {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new Exception("还没填 API Key");
        }
        String body = buildRequestBody(model, prompt, text);
        Request req = Net.request(endpoint(base))
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("User-Agent", "XueqingIME/0.0.70")
                .post(RequestBody.create(body, JSON))
                .build();
        try (Response resp = HTTP.newCall(req).execute()) {
            int code = resp.code();
            ResponseBody respBody = resp.body();
            String respText = respBody == null ? ""
                    : new String(respBody.bytes(), StandardCharsets.UTF_8);
            if (code == 401 || code == 403) {
                throw new Exception("API Key 不对或没权限(HTTP " + code + ")");
            }
            if (code >= 400) {
                // 尽量把服务端 error.message 带出来,带不出就报状态码
                try {
                    parseResponse(respText);
                } catch (Exception e) {
                    if (e.getMessage() != null
                            && e.getMessage().startsWith("纠错服务报错")) {
                        throw e;
                    }
                }
                throw new Exception("纠错服务返回 HTTP " + code);
            }
            return parseResponse(respText);
        }
    }

    /** 测试连接:发一句短的,通了返回纠错后的样子。阻塞调用,放后台线程。 */
    public static String testConnection(String base, String model,
                                        String apiKey, String prompt)
            throws Exception {
        return correct(base, model, apiKey, prompt, "嗯那个我今天想去买点东西");
    }
}
