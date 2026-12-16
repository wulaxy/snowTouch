import com.wulaxy.xueqingime.PinyinEngine;
import com.wulaxy.xueqingime.VoiceCorrect;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.Map;

/** 语音后纠错自测:领域词同音/近音纠回,正常句子不误纠。 */
public class VoiceCorrectSelfTest {
    static void check(String what, String got, String expect) {
        boolean ok = expect.equals(got);
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got
                + (ok ? "" : " (期望 " + expect + ")"));
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        PinyinEngine e = new PinyinEngine(new FileInputStream(args[0]));

        // 同音错字纠回
        check("输入发", VoiceCorrect.correct("这个输入发不好用", e), "这个输入法不好用");
        check("血清", VoiceCorrect.correct("血清你看看这个", e), "雪青你看看这个");
        check("手字母", VoiceCorrect.correct("我喜欢手字母输入", e), "我喜欢首字母输入");
        check("简贴版", VoiceCorrect.correct("简贴版同步了", e), "剪贴板同步了");
        check("后选词", VoiceCorrect.correct("后选词太少了", e), "候选词太少了");
        check("祖词", VoiceCorrect.correct("祖词的时候", e), "组词的时候");
        // 近音(zh/z、in/ing)纠回
        check("致适应", VoiceCorrect.correct("致适应输入法", e), "自适应输入法");
        check("自适应本身", VoiceCorrect.correct("自适应输入法", e), "自适应输入法");
        check("自适因", VoiceCorrect.correct("自适因的键盘", e), "自适应的键盘");
        check("顶兰", VoiceCorrect.correct("顶兰太挤了", e), "顶栏太挤了");
        // 正常句子不误纠
        check("正常句1", VoiceCorrect.correct("今天晚上去吃饭", e), "今天晚上去吃饭");
        check("正常句2", VoiceCorrect.correct("自然风景很好看", e), "自然风景很好看");
        check("正常句3", VoiceCorrect.correct("键盘很好用", e), "键盘很好用");
        check("正常句4", VoiceCorrect.correct("编辑一下照片", e), "编辑一下照片");
        check("正常句5", VoiceCorrect.correct("同步一下数据", e), "同步一下数据");
        check("正常句6", VoiceCorrect.correct("候选人名单", e), "候选人名单");
        check("正常句7", VoiceCorrect.correct("语音识别很准", e), "语音识别很准");
        check("标点不跨", VoiceCorrect.correct("输入，发给你", e), "输入，发给你");
        check("空串", VoiceCorrect.correct("", e), "");
        check("无引擎", VoiceCorrect.correct("输入发", null), "输入发");

        // 用户学过词(选过>=2次)进热词
        Map<String, Integer> learned = new HashMap<>();
        learned.put("dafeiyu\t大肥鱼", 3);
        learned.put("xiaohei\t小黑", 1); // 只选过1次不进
        e.setLearned(learned);
        check("学过词", VoiceCorrect.correct("大飞鱼来了", e), "大肥鱼来了");
        check("没学够", VoiceCorrect.correct("小嘿来了", e), "小嘿来了");

        System.out.println("VOICECORRECT ALL OK");
    }
}
