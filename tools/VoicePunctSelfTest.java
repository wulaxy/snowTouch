import com.wulaxy.xueqingime.VoicePunct;

/**
 * 本地标点守卫自测:已带标点不加、模型改字弃用。
 * 编译需全源码+android.jar(见汇报命令),只跑纯逻辑不加载 native。
 */
public class VoicePunctSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        check("无标点中文句可加", VoicePunct.shouldPunctuate("我今天用自己做的输入法说话"));
        check("无标点英文句可加", VoicePunct.shouldPunctuate("hello world this is a test"));
        check("已带句号不加", !VoicePunct.shouldPunctuate("我今天说话了。"));
        check("已带逗号不加", !VoicePunct.shouldPunctuate("我今天，说话了"));
        check("已带英文标点不加", !VoicePunct.shouldPunctuate("hello, world"));
        check("太短不加", !VoicePunct.shouldPunctuate("好"));
        check("短专名2字不加", !VoicePunct.shouldPunctuate("雪青"));
        check("短名词3字不加", !VoicePunct.shouldPunctuate("剪贴板"));
        check("短词4字不加", !VoicePunct.shouldPunctuate("输入法啊"));
        check("5字短句可加", VoicePunct.shouldPunctuate("今天天气好"));
        check("空不加", !VoicePunct.shouldPunctuate(""));
        check("null不加", !VoicePunct.shouldPunctuate(null));
        check("纯数字不加", !VoicePunct.shouldPunctuate("13800138000"));
        check("多行不加", !VoicePunct.shouldPunctuate("第一行\n第二行"));

        check("正常加标点采纳",
                "我今天说话了。".equals(
                        VoicePunct.accept("我今天说话了", "我今天说话了。")));
        check("加逗号句号采纳",
                "我今天，用自己做的输入法说话。".equals(VoicePunct.accept(
                        "我今天用自己做的输入法说话",
                        "我今天，用自己做的输入法说话。")));
        check("英文首字母大写采纳",
                "Hello world.".equals(
                        VoicePunct.accept("hello world", "Hello world.")));
        check("模型改字弃用",
                "我今天说话了".equals(
                        VoicePunct.accept("我今天说话了", "我昨天说话了。")));
        check("模型删字弃用",
                "我今天说话了".equals(
                        VoicePunct.accept("我今天说话了", "我说话了。")));
        check("模型加字弃用",
                "我今天说话了".equals(
                        VoicePunct.accept("我今天说话了", "我今天真的说话了。")));
        check("空结果弃用",
                "我今天说话了".equals(VoicePunct.accept("我今天说话了", "")));
        check("null结果弃用",
                "我今天说话了".equals(VoicePunct.accept("我今天说话了", null)));

        System.out.println("VOICEPUNCT_SELFTEST_OK");
    }
}
