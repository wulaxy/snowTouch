import com.wulaxy.xueqingime.PinyinEngine;
import com.wulaxy.xueqingime.VoiceCorrect;
import com.wulaxy.xueqingime.VoiceLearning;
import java.io.FileInputStream;
import java.util.HashMap;
import java.util.Map;

/** 同音纠错学习/热词选择/识别后纠错加强自测。 */
public class VoiceLearningSelfTest {
    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK   " : "FAIL ") + what);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got
                + (ok ? "" : " (期望 " + want + ")"));
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        // 1. 解析/格式化/记录/合并
        Map<String, Integer> map = new HashMap<>();
        VoiceLearning.record(map, "大飞鱼", "大肥鱼");
        VoiceLearning.record(map, "大飞鱼", "大肥鱼");
        check("记录计数", map.get("大飞鱼\t大肥鱼") == 2);
        String raw = VoiceLearning.format(map);
        Map<String, Integer> back = VoiceLearning.parse(raw);
        eq("往返解析", back.get("大飞鱼\t大肥鱼"), 2);
        check("拒绝单字/非法", !VoiceLearning.validPair("鱼", "肥")
                && !VoiceLearning.validPair("ab", "cd")
                && !VoiceLearning.validPair("一样", "一样"));
        Map<String, Integer> merged = new HashMap<>();
        merged.put("大飞鱼\t大肥鱼", 1);
        VoiceLearning.mergeMax(merged, back);
        eq("合并取大", merged.get("大飞鱼\t大肥鱼"), 2);
        eq("改后词列表", VoiceLearning.correctedWords(back).get(0), "大肥鱼");
        // 200 条上限:超了裁掉次数最低的,不会无限涨
        Map<String, Integer> many = new HashMap<>();
        for (int i = 0; i < 210; i++) {
            String wrong = String.valueOf((char) (0x4E00 + i));
            String right = String.valueOf((char) (0x5200 + i));
            many.put(wrong + "词\t" + right + "词", 10 + i);
        }
        VoiceLearning.record(many, "学习", "雪青");
        check("学习表封顶200", many.size() == VoiceLearning.MAX_PAIRS
                && !many.containsKey(
                        String.valueOf((char) 0x4E00) + "词\t"
                        + String.valueOf((char) 0x5200) + "词"));

        // 2. 差异片段:整词改、单字改带邻字、纯增删/超长不学
        String[] p1 = VoiceLearning.diffPair("今天用大飞鱼输入", "今天用大肥鱼输入");
        check("整词改差异", p1 != null && p1[0].length() >= 2
                && p1[1].length() >= 2 && p1[0].charAt(1) == '飞'
                && p1[1].charAt(1) == '肥' && p1[0].charAt(0) == p1[1].charAt(0));
        String[] p2 = VoiceLearning.diffPair("这个输入发不好用", "这个输入法不好用");
        check("单字改带邻字", p2 != null && p2[0].length() >= 2
                && p2[1].length() >= 2);
        check("只加字不学", VoiceLearning.diffPair("你好", "你好啊") == null);
        check("只删字不学", VoiceLearning.diffPair("你好啊", "你好") == null);

        // 3. 下次同音优先出改后的词
        PinyinEngine e = new PinyinEngine(new FileInputStream(args.length > 0
                ? args[0] : "assets/pinyin.txt"));
        Map<String, Integer> fixes = new HashMap<>();
        VoiceLearning.record(fixes, "雪青", "学清");
        eq("学习映射纠回", VoiceCorrect.correct("雪青来了", e, fixes),
                "学清来了");
        eq("无映射原样", VoiceCorrect.correct("雪青来了", e), "雪青来了");
        eq("纠错先于领域纠错", VoiceCorrect.correct("雪青输入发", e, fixes),
                "学清输入法");

        // 4. 识别后纠错加强:口语功能词同音/近音,正常词不误伤
        eq("口语我们", VoiceCorrect.correct("窝们一起吃饭", e), "我们一起吃饭");
        eq("口语这个", VoiceCorrect.correct("这各东西不错", e), "这个东西不错");
        eq("口语然后", VoiceCorrect.correct("然候再说", e), "然后再说");
        eq("口语时候", VoiceCorrect.correct("什么时侯走", e), "什么时候走");
        eq("固定已经", VoiceCorrect.correct("以经好了", e), "已经好了");
        eq("正常常用词", VoiceCorrect.correct("自己知道这个事情", e),
                "自己知道这个事情");
        eq("正常句子", VoiceCorrect.correct("今天天气很好我们出去走走", e),
                "今天天气很好我们出去走走");

        // 5. 热词选择:缓存原词优先、个人高频优先、学到的改后词优先、弱话题少带
        Map<String, Integer> learned = new HashMap<>();
        learned.put("dafeiyu\t大肥鱼", 9);
        learned.put("xiyou\t稀有词", 2);
        learned.put("maomi\t猫咪", 20);
        String hwCache = VoiceCorrect.hotwordsDynamic(
                "自定义短语", learned, fixes, "晚上好", "刚才说的大肥鱼不错");
        check("缓存原词加最高优先级",
                hwCache.indexOf("大肥鱼") >= 0
                && hwCache.indexOf("大肥鱼") < hwCache.indexOf("猫咪")
                ? true : false);
        check("学到的改后词进热词", hwCache.contains("大肥鱼"));
        // 弱话题:只命中一个 2 字短词「模型」,不应带满语音话题词
        String weak = VoiceCorrect.hotwordsDynamic(
                null, learned, fixes, "这个模型不错", null);
        check("弱话题少带错词", !weak.contains("Paraformer")
                && !weak.contains("数据量") && !weak.contains("量化"));
        // 明确话题仍正常带,上限 24 词/150 字
        String strong = VoiceCorrect.hotwordsDynamic(
                null, learned, fixes, "量化之后数据量多大增强档慢不慢", null);
        check("强话题照常", strong.contains("量化") && strong.contains("数据量")
                && strong.contains("增强档") && strong.contains("Paraformer"));
        check("动态上限仍24词150字", strong.split(",").length <= 24
                && strong.length() <= 150);
        // 个人词库高频优先排在低频前
        String byCount = VoiceCorrect.hotwordsDynamic(null, learned, null,
                "晚上好", "");
        check("个人词库高频优先", byCount.indexOf("猫咪") >= 0
                && byCount.indexOf("猫咪") < byCount.indexOf("稀有词"));

        // 6. 备份源码接线:voiceFix 导出/导入都在,日志不记文本
        String prefs = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/com/wulaxy/xueqingime/Prefs.java")),
                "UTF-8");
        check("voiceFix 进完全体备份", prefs.contains("root.put(\"voiceFix\"")
                && prefs.contains("root.get(\"voiceFix\")"));
        String ime = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/com/wulaxy/xueqingime/ImeService.java")),
                "UTF-8");
        check("用户改词触发学习", ime.contains("beginVoiceEditWatch")
                && ime.contains("VoiceLearning.diffPair")
                && ime.contains("Prefs.learnVoiceFix"));
        check("密码框不学", ime.contains("!isPasswordField()")
                && ime.contains("isPasswordField() || !setLearnOn"));
        check("学习日志不记词", !ime.contains("voice-fix\", \"learned \" +")
                && ime.contains("wrongLen="));

        System.out.println("VoiceLearningSelfTest OK");
    }
}
