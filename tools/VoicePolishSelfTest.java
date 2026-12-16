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

        System.out.println("VOICEPOLISH_SELFTEST_OK");
    }
}
