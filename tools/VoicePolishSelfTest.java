import com.wulaxy.xueqingime.Json;
import com.wulaxy.xueqingime.VoicePolish;
import java.util.List;
import java.util.Map;

/** 0.0.17 云端语音纠错自测:请求构造/响应解析/上下文丢弃/失败保留原文逻辑(mock,不联网)。 */
public class VoicePolishSelfTest {
    static void check(String what, boolean ok) {
        System.out.println(what + " -> " + ok);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object expect) {
        System.out.println(what + " -> " + got);
        if (expect == null ? got != null : !expect.equals(got)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        // 默认值:智谱预设 + 默认提示词
        eq("默认地址", VoicePolish.DEFAULT_BASE,
                "https://open.bigmodel.cn/api/paas/v4/");
        eq("默认模型", VoicePolish.DEFAULT_MODEL, "glm-4.7-flash");
        check("默认提示词含纠错指令",
                VoicePolish.DEFAULT_PROMPT.contains("修正错别字和同音字")
                        && VoicePolish.DEFAULT_PROMPT.contains("只输出修正后的文本"));
        eq("空提示词回默认", VoicePolish.effectivePrompt("  "),
                VoicePolish.DEFAULT_PROMPT);
        eq("空模型回默认", VoicePolish.effectiveModel(null),
                VoicePolish.DEFAULT_MODEL);

        // 端点拼接
        eq("智谱端点", VoicePolish.endpoint(VoicePolish.DEFAULT_BASE),
                "https://open.bigmodel.cn/api/paas/v4/chat/completions");
        eq("无尾斜杠", VoicePolish.endpoint("https://api.example.com/v1"),
                "https://api.example.com/v1/chat/completions");
        eq("已带完整路径不重复拼",
                VoicePolish.endpoint("https://api.example.com/v1/chat/completions"),
                "https://api.example.com/v1/chat/completions");
        eq("空地址回默认", VoicePolish.endpoint(""),
                "https://open.bigmodel.cn/api/paas/v4/chat/completions");

        // 请求构造
        String body = VoicePolish.buildRequestBody("glm-4.7-flash",
                VoicePolish.DEFAULT_PROMPT, "嗯那个我今天想去买点东西");
        Map<String, Object> root = (Map<String, Object>) Json.parse(body);
        eq("请求模型", root.get("model"), "glm-4.7-flash");
        List<Object> msgs = (List<Object>) root.get("messages");
        eq("两条消息", msgs.size(), 2);
        Map<String, Object> sys = (Map<String, Object>) msgs.get(0);
        Map<String, Object> user = (Map<String, Object>) msgs.get(1);
        eq("system 角色", sys.get("role"), "system");
        eq("system 是提示词", sys.get("content"), VoicePolish.DEFAULT_PROMPT);
        eq("user 是原文", user.get("content"), "嗯那个我今天想去买点东西");
        eq("非流式", root.get("stream"), Boolean.FALSE);
        // 原文带引号/换行也要正确转义往返
        String body2 = VoicePolish.buildRequestBody("", "", "他说\"好\"\n然后走了");
        Map<String, Object> root2 = (Map<String, Object>) Json.parse(body2);
        List<Object> msgs2 = (List<Object>) root2.get("messages");
        eq("转义往返", ((Map<String, Object>) msgs2.get(1)).get("content"),
                "他说\"好\"\n然后走了");
        eq("空模型用默认", root2.get("model"), VoicePolish.DEFAULT_MODEL);

        // 响应解析(mock)
        eq("正常响应", VoicePolish.parseResponse(
                "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                        + "\"content\":\"我今天想去买点东西。\"}}]}"),
                "我今天想去买点东西。");
        eq("代码围栏剥掉", VoicePolish.parseResponse(
                "{\"choices\":[{\"message\":{\"content\":\"```\\n你好。\\n```\"}}]}"),
                "你好。");
        eq("text 字段兜底", VoicePolish.parseResponse(
                "{\"choices\":[{\"text\":\"你好。\"}]}"), "你好。");
        boolean threw = false;
        try {
            VoicePolish.parseResponse(
                    "{\"error\":{\"message\":\"模型不存在\",\"code\":\"1211\"}}");
        } catch (Exception e) {
            threw = e.getMessage().contains("模型不存在");
        }
        check("错误响应带原因", threw);
        threw = false;
        try {
            VoicePolish.parseResponse("{\"choices\":[]}");
        } catch (Exception e) {
            threw = true;
        }
        check("空结果抛错(上层保留原文)", threw);
        threw = false;
        try {
            VoicePolish.parseResponse("不是JSON");
        } catch (Exception e) {
            threw = true;
        }
        check("乱码响应抛错(上层保留原文)", threw);

        // 要不要纠错:默认关/没 Key/翻译模式/密码框都不发
        check("开+有Key才纠错", VoicePolish.shouldCorrect(
                true, "sk-x", false, false, "你好"));
        check("关着不纠错", !VoicePolish.shouldCorrect(
                false, "sk-x", false, false, "你好"));
        check("没Key不纠错", !VoicePolish.shouldCorrect(
                true, " ", false, false, "你好"));
        check("翻译模式不纠错", !VoicePolish.shouldCorrect(
                true, "sk-x", true, false, "你好"));
        check("密码框不发云端", !VoicePolish.shouldCorrect(
                true, "sk-x", false, true, "你好"));
        check("空原文不纠错", !VoicePolish.shouldCorrect(
                true, "sk-x", false, false, " "));

        // 异步上下文:继续打字/切框作废,旧结果丢弃
        VoicePolish.Tracker t = new VoicePolish.Tracker();
        int v1 = t.begin("原文一");
        check("当前 version 有效", t.isCurrent(v1));
        eq("记着原文", t.original(), "原文一");
        t.invalidate(); // 用户继续打字
        check("作废后旧结果丢弃", !t.isCurrent(v1));
        int v2 = t.begin("原文二");
        check("新一轮有效", t.isCurrent(v2));
        check("上一轮仍作废", !t.isCurrent(v1));
        int v3 = t.begin("原文三"); // 连说两段,前一段结果回来也丢弃
        check("连说时前段丢弃", !t.isCurrent(v2) && t.isCurrent(v3));



        // ---- 0.0.70 多套列表故障转移 ----
        VoicePolish.Provider pa = new VoicePolish.Provider(
                "甲", "https://a.example/v1", "m-a", "sk-a", true);
        VoicePolish.Provider pb = new VoicePolish.Provider(
                "乙", "https://b.example/v1", "m-b", "sk-b", true);
        VoicePolish.Provider pc = new VoicePolish.Provider(
                "丙", "https://c.example/v1", "m-c", "sk-c", false);
        java.util.List<VoicePolish.Provider> providers =
                java.util.Arrays.asList(pa, pb, pc);
        check("有可用套", VoicePolish.hasUsableProvider(providers));
        check("列表版shouldCorrect", VoicePolish.shouldCorrect(
                true, providers, false, false, "你好"));
        check("全停用不纠错", !VoicePolish.shouldCorrect(true,
                java.util.Collections.singletonList(pc),
                false, false, "你好"));

        // 顺序切换:甲失败(429式)切乙成功,丙停用不试
        java.util.List<String> tried = new java.util.ArrayList<>();
        java.util.List<String> logs = new java.util.ArrayList<>();
        VoicePolish.Failover fo = new VoicePolish.Failover(60_000);
        VoicePolish.Result r1 = fo.correct(providers, p -> {
            tried.add(p.name);
            if (p.name.equals("甲")) throw new Exception("HTTP 429");
            return "纠正后。";
        }, (name, status, ms) -> logs.add(name + ":" + status), 1_000);
        eq("切到乙成功", r1.providerName, "乙");
        eq("结果文本", r1.text, "纠正后。");
        eq("依次试甲乙不试停用丙", tried.toString(), "[甲, 乙]");
        check("日志只有套名状态", logs.toString().contains("甲:fail")
                && logs.toString().contains("乙:success")
                && !logs.toString().contains("sk-"));

        // 冷却:甲冷却内跳过直接乙;冷却过后再试甲
        tried.clear(); logs.clear();
        VoicePolish.Result r2 = fo.correct(providers, p -> {
            tried.add(p.name);
            return "乙的结果。";
        }, (name, status, ms) -> logs.add(name + ":" + status), 2_000);
        eq("冷却内只试乙", tried.toString(), "[乙]");
        check("冷却跳过有日志", logs.toString().contains("甲:cooldown-skip"));
        tried.clear();
        fo.correct(providers, p -> {
            tried.add(p.name);
            return "甲恢复。";
        }, null, 1_000 + 60_001);
        eq("冷却结束恢复顺序先试甲", tried.toString(), "[甲]");

        // 空返回也切下一套
        VoicePolish.Failover fo2 = new VoicePolish.Failover(60_000);
        VoicePolish.Result r3 = fo2.correct(providers,
                p -> p.name.equals("甲") ? "  " : "乙兜住。",
                null, 5_000);
        eq("空返回切乙", r3.providerName, "乙");

        // 全挂抛错(上层保留原文);全冷却仍依次试不干等
        boolean allFailed = false;
        try {
            fo2.correct(providers, p -> {
                throw new Exception("超时");
            }, null, 6_000);
        } catch (Exception e) {
            allFailed = true;
        }
        check("全挂抛错保留原文", allFailed);
        tried.clear();
        VoicePolish.Result r4 = fo2.correct(providers, p -> {
            tried.add(p.name);
            if (p.name.equals("甲")) throw new Exception("还挂");
            return "乙又兜住。";
        }, null, 7_000);
        eq("全冷却仍依次试", tried.toString(), "[甲, 乙]");
        eq("全冷却乙成功", r4.providerName, "乙");

        // 迁移:旧单套成第一套,Key 不丢,名称按地址猜
        java.util.List<VoicePolish.Provider> migrated =
                VoicePolish.migrateLegacy(
                        "https://api-inference.modelscope.cn/v1",
                        "Qwen/Qwen3.8-Flash-Next", "sk-old");
        eq("迁移一套", migrated.size(), 1);
        eq("迁移猜名魔搭", migrated.get(0).name, "魔搭");
        eq("迁移Key保留", migrated.get(0).key, "sk-old");
        eq("迁移模型保留", migrated.get(0).model,
                "Qwen/Qwen3.8-Flash-Next");
        check("迁移默认启用", migrated.get(0).enabled);

        // 序列化往返(含启停与 Key)
        String providersJson = VoicePolish.providersToJson(providers);
        java.util.List<VoicePolish.Provider> back =
                VoicePolish.providersFromJson(providersJson);
        eq("往返三套", back.size(), 3);
        eq("往返名称", back.get(1).name, "乙");
        eq("往返Key", back.get(1).key, "sk-b");
        check("往返停用保留", !back.get(2).enabled);
        eq("乱码列表回空", VoicePolish.providersFromJson("不是JSON").size(), 0);

        // 0.0.74 类型:旧配置/旧 JSON 无类型按大模型;专用翻译只用于翻译
        eq("默认类型大模型", pa.type, VoicePolish.TYPE_LLM);
        eq("未知类型归大模型", VoicePolish.normalizeType("unknown"),
                VoicePolish.TYPE_LLM);
        eq("类型标签", VoicePolish.typeLabel(VoicePolish.TYPE_DEEPL), "DeepL");
        eq("类型循环", VoicePolish.nextType(VoicePolish.TYPE_TENCENT),
                VoicePolish.TYPE_LLM);
        java.util.List<VoicePolish.Provider> oldJson = VoicePolish.providersFromJson(
                "[{\"name\":\"旧\",\"base\":\"https://x\",\"model\":\"m\","
                        + "\"key\":\"k\",\"enabled\":true}]");
        eq("旧JSON无类型按大模型", oldJson.get(0).type, VoicePolish.TYPE_LLM);
        VoicePolish.Provider deepl = new VoicePolish.Provider(
                "翻译专用", VoicePolish.TYPE_DEEPL, "", "", "sk-deepl", true);
        check("专用翻译纠错不可用", !deepl.usableForPolish());
        check("专用翻译翻译可用", deepl.usableForTranslate());
        check("专用翻译不算纠错可用",
                !VoicePolish.hasUsablePolishProvider(
                        java.util.Arrays.asList(deepl)));
        check("专用翻译算翻译可用",
                VoicePolish.hasUsableTranslateProvider(
                        java.util.Arrays.asList(deepl)));
        check("只有专用翻译不触发纠错",
                !VoicePolish.shouldCorrect(true,
                        java.util.Arrays.asList(deepl),
                        false, false, "你好"));
        check("大模型纠错可用",
                VoicePolish.hasUsablePolishProvider(
                        java.util.Arrays.asList(pa)));
        check("类型写进 JSON", VoicePolish.providersToJson(
                java.util.Arrays.asList(pa, deepl)).contains("\"type\":\"deepl\""));
        java.util.List<VoicePolish.Provider> typedBack =
                VoicePolish.providersFromJson(VoicePolish.providersToJson(
                        java.util.Arrays.asList(pa, deepl)));
        eq("往返类型保留", typedBack.get(1).type, VoicePolish.TYPE_DEEPL);
        java.util.List<VoicePolish.Provider> backupTyped =
                VoicePolish.resolveBackupProviders(
                        VoicePolish.migrateLegacy("", "", "sk-local"),
                        VoicePolish.providersToObject(
                                java.util.Arrays.asList(deepl)),
                        "", "", "");
        eq("备份恢复保留类型", backupTyped.get(0).type, VoicePolish.TYPE_DEEPL);

        // 排序移动
        java.util.List<VoicePolish.Provider> moved =
                VoicePolish.moveProvider(providers, 1, -1);
        eq("上移后乙第一", moved.get(0).name, "乙");
        eq("越界移动不变",
                VoicePolish.moveProvider(providers, 0, -1).get(0).name, "甲");

        // 备份兼容:新备份整表 / 旧备份迁移 / 空Key不抹本机
        java.util.List<VoicePolish.Provider> current =
                VoicePolish.migrateLegacy("", "", "sk-current");
        java.util.List<VoicePolish.Provider> fromNew =
                VoicePolish.resolveBackupProviders(current,
                        VoicePolish.providersToObject(providers),
                        "", "", "");
        eq("新备份整表恢复", fromNew.size(), 3);
        eq("新备份Key恢复", fromNew.get(0).key, "sk-a");
        java.util.List<VoicePolish.Provider> fromOld =
                VoicePolish.resolveBackupProviders(current, null,
                        VoicePolish.DEFAULT_BASE, "glm-4.7-flash", "sk-legacy");
        eq("旧备份迁移一套", fromOld.size(), 1);
        eq("旧备份Key恢复", fromOld.get(0).key, "sk-legacy");
        java.util.List<VoicePolish.Provider> oldNoKey =
                VoicePolish.resolveBackupProviders(current, null,
                        VoicePolish.DEFAULT_BASE, "glm-4.7-flash", "");
        eq("旧备份空Key保留本机", oldNoKey.get(0).key, "sk-current");
        java.util.List<VoicePolish.Provider> newNoKey =
                VoicePolish.resolveBackupProviders(current,
                        VoicePolish.providersToObject(
                                VoicePolish.migrateLegacy("", "", "")),
                        "", "", "");
        eq("新备份全空Key不抹本机", newNoKey.get(0).key, "sk-current");

        // ---- 本地 mock:correct() 的 HTTP 行为 ----
        String[] seen = new String[3]; // Authorization, User-Agent, body
        int[] mode = {200};
        int[] hits = {0};
        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(
                        new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(task -> {
            Thread th = new Thread(task);
            th.setDaemon(true); // 不挡 JVM 退出
            return th;
        }));
        server.createContext("/", ex -> {
            hits[0]++;
            seen[0] = ex.getRequestHeaders().getFirst("Authorization");
            seen[1] = ex.getRequestHeaders().getFirst("User-Agent");
            seen[2] = new String(ex.getRequestBody().readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
            String path = ex.getRequestURI().getPath();
            String resp;
            if (path.startsWith("/bad/")) {
                resp = "{\"error\":{\"message\":\"坏服务\"}}";
                byte[] badBytes = resp.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8);
                try {
                    ex.sendResponseHeaders(500, badBytes.length);
                    ex.getResponseBody().write(badBytes);
                } finally {
                    ex.close();
                }
                return;
            }
            if (mode[0] == 401) {
                resp = "{\"error\":{\"message\":\"bad key\"}}";
            } else if (mode[0] == 500) {
                resp = "{\"error\":{\"message\":\"服务忙\"}}";
            } else {
                resp = "{\"choices\":[{\"message\":{\"content\":"
                        + "\"我想去买点东西。\"}}]}";
            }
            byte[] respBytes = resp.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8);
            try {
                ex.sendResponseHeaders(mode[0], respBytes.length);
                ex.getResponseBody().write(respBytes);
            } finally {
                ex.close();
            }
        });
        server.start();
        String rootUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        String base = rootUrl + "/v4/";
        try {
            String fixed = VoicePolish.correct(base, "", "sk-test", "",
                    "嗯那个我今天想去买点东西");
            eq("mock 纠错结果", fixed, "我想去买点东西。");
            eq("Authorization Bearer", seen[0], "Bearer sk-test");
            eq("User-Agent 不变", seen[1], "XueqingIME/0.0.70");
            check("请求体带原文", seen[2].contains("买点东西"));

            mode[0] = 401;
            String msg = "";
            try {
                VoicePolish.correct(base, "", "sk-bad", "", "你好");
            } catch (Exception e) {
                msg = e.getMessage();
            }
            check("401 报 Key 不对: " + msg, msg.contains("API Key 不对"));

            mode[0] = 500;
            msg = "";
            try {
                VoicePolish.correct(base, "", "sk-test", "", "你好");
            } catch (Exception e) {
                msg = e.getMessage();
            }
            check("500 带服务端 error.message: " + msg,
                    msg.contains("服务忙"));

            // 0.0.74 correctWithFailover:跳过专用翻译,大模型故障转移,日志不含 Key/原文
            mode[0] = 200;
            int before = hits[0];
            msg = "";
            try {
                VoicePolish.correctWithFailover(
                        java.util.Arrays.asList(
                                new VoicePolish.Provider("专用74",
                                        VoicePolish.TYPE_DEEPL, rootUrl + "/good/",
                                        "", "sk-dedicated74", true)),
                        "", "原文TS", null);
            } catch (Exception e) {
                msg = e.getMessage();
            }
            check("只有专用翻译不发给纠错: " + msg,
                    msg.contains("还没填 API Key") && hits[0] == before);
            java.util.List<String> pcLogs = new java.util.ArrayList<>();
            VoicePolish.Result pcRes = VoicePolish.correctWithFailover(
                    java.util.Arrays.asList(
                            new VoicePolish.Provider("坏74",
                                    VoicePolish.TYPE_LLM, rootUrl + "/bad/",
                                    "m-bad", "sk-bad74-secret", true),
                            new VoicePolish.Provider("专用74b",
                                    VoicePolish.TYPE_MICROSOFT, rootUrl + "/good/",
                                    "", "sk-ms74-secret", true),
                            new VoicePolish.Provider("好74",
                                    VoicePolish.TYPE_LLM, rootUrl + "/good/",
                                    "m-good", "sk-good74-secret", true)),
                    "", "原始纠错内容Unique74",
                    (name, status, ms) -> pcLogs.add(
                            name + ":" + status + ":" + ms));
            eq("故障转移切好74", pcRes.providerName, "好74");
            eq("故障转移结果", pcRes.text, "我想去买点东西。");
            String logsText = pcLogs.toString();
            check("故障转移日志含坏失败好成功",
                    logsText.contains("坏74:fail")
                            && logsText.contains("好74:success"));
            check("专用翻译没进纠错日志",
                    !logsText.contains("专用74"));
            check("日志不含 Key 与原文",
                    !logsText.contains("sk-bad74-secret")
                            && !logsText.contains("sk-good74-secret")
                            && !logsText.contains("原始纠错内容Unique74"));
        } finally {
            server.stop(0);
        }

        System.out.println("VOICEPOLISH_SELFTEST_OK");
    }
}
