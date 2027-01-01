import com.wulaxy.xueqingime.PinyinEngine;

import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** 负反馈与联想续写引擎自测:退格改掉、改选、联想未采纳、短语续写。 */
public class PinyinNegativeSelfTest {
    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static boolean has(List<PinyinEngine.Cand> c, String word, int rank) {
        return c.size() > rank && c.get(rank).text.equals(word);
    }

    public static void main(String[] args) throws Exception {
        // 1. 退格改掉:学过的词选后立刻退格,掉回原首选;再选一次抵消
        PinyinEngine e = new PinyinEngine(new FileInputStream(args[0]));
        List<PinyinEngine.Cand> base = e.candidates("dazi", 10);
        check(has(base, "打字", 0), "基线 dazi 首选应是打字");
        e.learn("dazi", "大字");
        check(has(e.candidates("dazi", 10), "大字", 0), "学过的大字应靠前");
        e.learnBackspace("dazi", "大字");
        Map<String, Integer> l = e.learned();
        check(!l.containsKey("dazi\t大字"), "退格改掉应扣掉学习计数");
        check(l.containsKey("~dazi\t大字") && l.get("~dazi\t大字") == 1,
                "退格改掉应记 ~ 负反馈");
        check(has(e.candidates("dazi", 10), "打字", 0),
                "退格改掉后应回到打字首选");
        e.learn("dazi", "大字");
        check(!e.learned().containsKey("~dazi\t大字"), "再选一次应抵消退格负反馈");

        // 2. 改选负反馈:记 !,再选一次抵消
        PinyinEngine e2 = new PinyinEngine(new FileInputStream(args[0]));
        e2.learnNegative("dazi", "打字");
        check(e2.learned().containsKey("!dazi\t打字"), "改选应记 ! 负反馈");
        e2.learn("dazi", "打字");
        check(!e2.learned().containsKey("!dazi\t打字"), "再选一次应抵消改选负反馈");

        // 3. 联想展示未采纳:连续未采纳到 6 次隐藏,采纳抵消后恢复
        PinyinEngine e3 = new PinyinEngine(new FileInputStream(args[0]));
        List<String> p0 = e3.predictNext("我输入", 10);
        check(!p0.isEmpty(), "我输入 应有联想");
        String w = p0.get(0);
        for (int i = 0; i < 8; i++) e3.learnNegativeCtx("输入", w);
        check(e3.learned().get("^输入\t" + w) == 8, "联想负反馈封顶 8");
        List<String> p1 = e3.predictNext("我输入", 10);
        check(!p1.contains(w), "连续未采纳 8 次后应隐藏 " + w + " 实际 " + p1);
        for (int i = 0; i < 3; i++) e3.learnContext("输入", w);
        check(e3.learned().get("^输入\t" + w) == 5, "采纳应抵消联想负反馈");
        List<String> p2 = e3.predictNext("我输入", 10);
        check(p2.contains(w), "采纳抵消后应恢复 " + w + " 实际 " + p2);

        // 4. 短语续写:设置短语以尾巴开头时补剩余 1-3 字
        PinyinEngine e4 = new PinyinEngine(new FileInputStream(args[0]));
        e4.setPhrases(Arrays.asList("测试短语续写"));
        List<String> p3 = e4.predictNext("测试短语", 20);
        check(p3.contains("续写"), "短语续写应推 续写 实际 " + p3);

        System.out.println("PINYIN_NEGATIVE_SELFTEST_OK");
    }
}
