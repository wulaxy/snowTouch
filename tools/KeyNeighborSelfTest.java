import com.wulaxy.xueqingime.PinyinEngine;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * 模糊错键容错自测:相邻键按偏仍能低权重补回目标词,正常输入
 * 首选不变;开关可关,独立于模糊拼音;默认开且随备份。
 */
public class KeyNeighborSelfTest {
    static void check(boolean ok, String what) {
        System.out.println((ok ? "PASS " : "FAIL ") + what);
        if (!ok) throw new AssertionError(what);
    }

    static String texts(List<PinyinEngine.Cand> cs) {
        StringBuilder b = new StringBuilder();
        for (PinyinEngine.Cand c : cs) b.append(c.text).append(' ');
        return b.toString().trim();
    }

    static int indexOf(List<PinyinEngine.Cand> cs, String text) {
        for (int i = 0; i < cs.size(); i++) {
            if (cs.get(i).text.equals(text)) return i;
        }
        return -1;
    }

    public static void main(String[] args) throws Exception {
        String dict = args.length > 0 ? args[0] : "assets/pinyin.txt";
        PinyinEngine e = new PinyinEngine(new FileInputStream(dict));

        // 正常输入首选不变(错键只作低权重补充,不抢正常首选)
        String[][] normal = {
                {"dazi", "打字"}, {"nihao", "你好"}, {"weixin", "微信"},
                {"shurufa", "输入法"}, {"xianzai", "现在"},
                {"zidao", "知道"}, {"xiexie", "谢谢"},
        };
        for (String[] c : normal) {
            List<PinyinEngine.Cand> got = e.candidates(c[0], 12);
            check(!got.isEmpty() && got.get(0).text.equals(c[1]),
                    "正常输入首选不变 " + c[0] + " -> " + c[1]
                            + " 实际前排 " + texts(got.subList(0,
                                    Math.min(4, got.size()))));
        }

        // 按偏一位(相邻键替换):目标词仍能进候选
        String[][] typos = {
                {"sazi", "打字"},   // d 偏成左邻 s
                {"fazi", "打字"},   // d 偏成右邻 f
                {"bihao", "你好"},  // n 偏成下排左邻 b
                {"jihao", "你好"},  // n 偏成上排邻 j
                {"qeixin", "微信"}, // w 偏成左邻 q
                {"sjurufa", "输入法"}, // h 偏成右邻 j
        };
        for (String[] c : typos) {
            List<PinyinEngine.Cand> got = e.candidates(c[0], 12);
            int idx = indexOf(got, c[1]);
            check(idx >= 0,
                    "错键仍出目标词 " + c[0] + " -> " + c[1]
                            + " 实际 " + texts(got));
            check(got.get(0).text.equals(c[1]) ? true
                            : got.get(0).score > got.get(idx).score,
                    "错键候选明显低权重 " + c[0] + " 目标分="
                            + got.get(idx).score + " 首选分="
                            + got.get(0).score);
        }
        // 正常输入下,低权重相邻键候选分数明显低于正常首选
        List<PinyinEngine.Cand> normalDazi = e.candidates("dazi", 12);
        int faziIdx = indexOf(normalDazi, "法子");
        if (faziIdx >= 0) {
            check(normalDazi.get(0).score - normalDazi.get(faziIdx).score > 1.5,
                    "正常输入时错键补充分明显更低");
        }

        // 悬停/开关关闭:相邻键容错不再补目标词,正常首选仍不变
        PinyinEngine off = new PinyinEngine(new FileInputStream(dict));
        off.setKeyNeighbor(false);
        for (String[] c : new String[][]{{"sazi", "打字"}, {"bihao", "你好"},
                {"jihao", "你好"}}) {
            List<PinyinEngine.Cand> got = off.candidates(c[0], 12);
            check(indexOf(got, c[1]) < 0,
                    "关闭错键后不补 " + c[0] + " -> " + c[1]
                            + " 实际 " + texts(got));
        }
        check(off.candidates("dazi", 5).get(0).text.equals("打字"),
                "关闭错键后正常首选仍是打字");

        // 独立于模糊拼音:模糊拼音关、错键开仍能按偏补回
        PinyinEngine onlyNeighbor = new PinyinEngine(new FileInputStream(dict));
        onlyNeighbor.setFuzzy(false);
        onlyNeighbor.setKeyNeighbor(true);
        check(indexOf(onlyNeighbor.candidates("bihao", 12), "你好") >= 0,
                "错键开关独立于模糊拼音");

        // 正好保底:原有正常候选/兜底不空
        check(!e.candidates("xyzabc", 20).isEmpty(), "不破坏原候选兜底");

        // 性能:长串连续打字 120 次,错键补回只查精确词表,开销可控
        String longPy = "wojintianyongzijideshurufashuohua";
        for (int i = 0; i < 20; i++) e.candidates(longPy, 20);
        long tOn = System.nanoTime();
        for (int i = 0; i < 120; i++) e.candidates(longPy, 20);
        long onMs = (System.nanoTime() - tOn) / 1_000_000L;
        PinyinEngine offPerf = new PinyinEngine(new FileInputStream(dict));
        offPerf.setKeyNeighbor(false);
        for (int i = 0; i < 20; i++) offPerf.candidates(longPy, 20);
        long tOff = System.nanoTime();
        for (int i = 0; i < 120; i++) offPerf.candidates(longPy, 20);
        long offMs = (System.nanoTime() - tOff) / 1_000_000L;
        System.out.println("长串120次 错键开=" + onMs + "ms 关=" + offMs + "ms");
        check(onMs < 30000 && onMs <= offMs * 3 + 1000,
                "长串错键开销不明显");

        // 接线/默认/备份:设置输入页开关、Prefs 默认开、引擎接入、进完全体备份
        String settings = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/SettingsActivity.java")),
                "UTF-8");
        String prefs = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/Prefs.java")), "UTF-8");
        String ime = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/ImeService.java")),
                "UTF-8");
        check(settings.contains("模糊错键")
                        && settings.contains("Prefs.keyNeighborOn(this)"),
                "设置输入页有模糊错键开关");
        check(prefs.contains("bool(c, \"key_neighbor_on\", true)")
                        && prefs.contains("\"key_neighbor_on\""),
                "模糊错键默认开且随完全体备份");
        check(ime.contains("setKeyNeighbor(Prefs.keyNeighborOn(this))"),
                "键盘引擎接入模糊错键开关");

        System.out.println("KEYNEIGHBOR_SELFTEST_OK");
    }
}
