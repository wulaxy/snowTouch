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

        // 新增领域词同音纠回,不误纠正常句
        check("豆包纠回", VoiceCorrect.correct("豆宝输入法", e), "豆包输入法");
        check("词典纠回", VoiceCorrect.correct("这个辞典不好", e), "这个词典不好");
        check("量化纠回", VoiceCorrect.correct("亮化之后多大", e), "量化之后多大");
        check("正常句8", VoiceCorrect.correct("今天去买豆包吃", e), "今天去买豆包吃");
        check("正常句9", VoiceCorrect.correct("备份一下照片", e), "备份一下照片");
        // 真机整串听错+口语功能词
        check("觉得其实", VoiceCorrect.correct("我觉对齐实数据量没什么提升", e),
                "我觉得其实数据量没什么提升");
        check("上下文联想词", VoiceCorrect.correct("上下闻联想", e), "上下文联想");
        check("正常句10", VoiceCorrect.correct("我觉得其实还好", e), "我觉得其实还好");

        // 增强档热词分层:个人词库>短语>领域词>项目专名,去重封顶
        Map<String, Integer> lw = new HashMap<>();
        lw.put("dafeiyu\t大肥鱼", 9);
        lw.put("xueqing\t雪青", 5);
        lw.put("haode\t好的", 99);      // 通用词不喂
        lw.put("xiaohei\t小黑", 1);     // 没学够不喂
        lw.put("@前词\t搭配词", 9);    // 搭配学习不喂
        String hw = VoiceCorrect.hotwords(
                "好的\n雪青\n马上就到家了你先等我一下\n自定义短语", lw);
        check("热词含领域词", hw.contains("输入法") && hw.contains("热词")
                && hw.contains("豆包") && hw.contains("snowTouch")
                && hw.contains("FastMesh") ? "yes" : hw, "yes");
        check("热词个人词库在前", hw.indexOf("大肥鱼") >= 0
                && hw.indexOf("大肥鱼") < hw.indexOf("输入法")
                ? "yes" : hw, "yes");
        check("热词短语进整句不进", hw.contains("自定义短语")
                && !hw.contains("马上就到家了") ? "yes" : hw, "yes");
        check("热词通用词过滤", !hw.contains("好的") ? "yes" : hw, "yes");
        check("热词没学够不进", !hw.contains("小黑") ? "yes" : hw, "yes");
        check("热词去重", hw.indexOf("雪青") == hw.lastIndexOf("雪青")
                ? "yes" : hw, "yes");
        check("热词封顶", hw.split(",").length <= 72
                && hw.length() <= 360 ? "yes" : hw, "yes");

        // 动态热词:话题相关+输出次数优先,不每次全带
        String dynNone = VoiceCorrect.hotwordsDynamic(
                "自定义短语", lw, "");
        check("动态无话题只带高频学过词",
                dynNone.contains("雪青") && !dynNone.contains("小宝")
                && dynNone.contains("大肥鱼")
                && dynNone.contains("自定义短语")
                && !dynNone.contains("输入法")
                && !dynNone.contains("豆包")
                && !dynNone.contains("snowTouch")
                && !dynNone.contains("剪贴板")
                && dynNone.split(",").length <= 10
                ? "yes" : dynNone, "yes");
        String dynIme = VoiceCorrect.hotwordsDynamic(
                "自定义短语", lw, "这个输入法的热词怎么改进");
        check("动态输入法话题",
                dynIme.contains("输入法") && dynIme.contains("键盘")
                && dynIme.contains("候选") && dynIme.contains("词典")
                && dynIme.contains("豆包")
                && !dynIme.contains("剪贴板")
                && !dynIme.contains("坚果云")
                && !dynIme.contains("打包")
                && dynIme.split(",").length <= 24
                && dynIme.length() <= 150
                ? "yes" : dynIme, "yes");
        String dynVoice = VoiceCorrect.hotwordsDynamic(
                null, lw, "量化之后数据量多大,增强档慢不慢");
        check("动态语音话题",
                dynVoice.contains("量化") && dynVoice.contains("数据量")
                && dynVoice.contains("增强档")
                && dynVoice.contains("Paraformer")
                && !dynVoice.contains("剪贴板")
                && dynVoice.split(",").length <= 24
                ? "yes" : dynVoice, "yes");
        // 输出次数优先:学过次数多的排前面
        Map<String, Integer> lw2 = new HashMap<>();
        lw2.put("maomi\t猫咪", 20);
        lw2.put("gougou\t狗狗", 2);
        String dynCount = VoiceCorrect.hotwordsDynamic(null, lw2, "晚上好");
        check("动态输出次数优先",
                dynCount.indexOf("猫咪") >= 0
                && dynCount.indexOf("猫咪") < dynCount.indexOf("狗狗")
                ? "yes" : dynCount, "yes");
        // 上下文原样出现的学过词不限前10也带,且靠前
        Map<String, Integer> lw3 = new HashMap<>();
        String[] many = {"苹果", "香蕉", "西瓜", "葡萄", "橙子",
                "桃子", "梨子", "芒果", "菠萝", "草莓", "蓝莓", "樱桃"};
        for (int i = 0; i < many.length; i++) {
            lw3.put("py" + i + "\t" + many[i], 30 - i);
        }
        lw3.put("xiyou\t稀有词", 2);
        String dynExact = VoiceCorrect.hotwordsDynamic(
                null, lw3, "刚才说的稀有词再说一遍");
        check("动态上下文原词优先",
                dynExact.contains("稀有词")
                && dynExact.indexOf("稀有词") < dynExact.indexOf("苹果")
                && dynExact.split(",").length <= 24
                ? "yes" : dynExact, "yes");

        // 核心名不常带:上下文没出现就不喂,免得错句里硬塞「小宝」;
        // 上下文/最近缓存出现过才带
        String dynNoName = VoiceCorrect.hotwordsDynamic(
                null, null, "晚上吃什么好呢");
        check("核心名不常带",
                !dynNoName.contains("小宝") && !dynNoName.contains("雪青")
                ? "yes" : dynNoName, "yes");
        String dynName = VoiceCorrect.hotwordsDynamic(
                null, null, "小宝你看雪青这个界面");
        check("核心名上下文出现才带",
                dynName.contains("小宝") && dynName.contains("雪青")
                ? "yes" : dynName, "yes");
        String dynCacheName = VoiceCorrect.hotwordsDynamic(
                null, null, null, "刚才小宝说了这个");
        check("核心名缓存出现才带",
                dynCacheName.contains("小宝")
                && !dynCacheName.contains("雪青")
                ? "yes" : dynCacheName, "yes");

        System.out.println("VOICECORRECT ALL OK");
    }
}
