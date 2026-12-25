import com.wulaxy.xueqingime.PinyinEngine;

import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 固定评测集(0.0.73 起):tools/eval/pinyin_eval.tsv 四类场景——
 * initials 首字母简拼连打长句 / mixed 混打 / long 常用长句全拼 /
 * tricky 易错搭配。每个用例在干净引擎(无学习、无上下文)上跑
 * candidates(py, 40),量三项:
 *   首选命中:第一名就是期望整串(consumed=整串长度)
 *   Top3 命中:期望整串进前三
 *   整句召回:期望整串以前 40 名内完整候选出现(不管排第几)
 * 长句整句正确率另按「期望长度 >= 8 字」子集统计首选命中。
 * 用法: java PinyinEvalTest [pinyin.txt] [pinyin_eval.tsv] [--verbose]
 * 默认读 assets/pinyin.txt 与 tools/eval/pinyin_eval.tsv,同级自动
 * 合计首选低于底线(默认 53.0,可用 -Deval.floorTop1 覆盖)判失败。
 * 载入 bigram/trigram/dict-cats,与真机加载口径一致。
 */
public class PinyinEvalTest {
    static final int LIMIT = 40;
    static final int LONG_CHARS = 8;

    static final class Row {
        final String cat, py, expect;
        Row(String cat, String py, String expect) {
            this.cat = cat; this.py = py; this.expect = expect;
        }
    }

    static final class Stat {
        int n, top1, top3, recall;
        double pct(int v) { return n == 0 ? 0 : 100.0 * v / n; }
    }

    static void add(Stat s, boolean t1, boolean t3, boolean rec) {
        s.n++;
        if (t1) s.top1++;
        if (t3) s.top3++;
        if (rec) s.recall++;
    }

    public static void main(String[] args) throws Exception {
        String dict = "assets/pinyin.txt";
        String tsv = "tools/eval/pinyin_eval.tsv";
        boolean verbose = false;
        List<String> pos = new ArrayList<>();
        for (String a : args) {
            if (a.equals("--verbose")) verbose = true;
            else pos.add(a);
        }
        if (pos.size() > 0) dict = pos.get(0);
        if (pos.size() > 1) tsv = pos.get(1);
        Path dp = Paths.get(dict).toAbsolutePath();
        Path dir = dp.getParent();

        PinyinEngine e = new PinyinEngine(new FileInputStream(dp.toFile()));
        Path bigram = dir.resolve("bigram.txt");
        if (Files.exists(bigram)) e.loadBigrams(new FileInputStream(bigram.toFile()));
        Path trigram = dir.resolve("trigram.txt");
        if (Files.exists(trigram)) e.loadTrigrams(new FileInputStream(trigram.toFile()));
        Path catsFile = dir.resolve("dict-cats.txt");
        if (Files.exists(catsFile)) {
            e.loadDictCats(new FileInputStream(catsFile.toFile()));
        }
        System.out.println("评测集 " + tsv + " 词典keys=" + e.size()
                + " trigram=" + e.trigramSize() + " dictCats=" + e.dictCatSize());

        List<Row> rows = new ArrayList<>();
        for (String line : Files.readAllLines(Paths.get(tsv), StandardCharsets.UTF_8)) {
            if (line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\t");
            if (p.length < 3 || p[0].equals("category")) continue;
            rows.add(new Row(p[0], p[1], p[2]));
        }

        String[] cats = {"initials", "mixed", "long", "tricky"};
        String[] names = {"首字母简拼连打长句", "混打", "常用长句全拼", "易错搭配"};
        Stat[] stats = new Stat[cats.length];
        for (int i = 0; i < stats.length; i++) stats[i] = new Stat();
        Stat overall = new Stat();
        Stat longAll = new Stat(); // 期望 >= LONG_CHARS 的整句子集(三类句子)

        for (Row r : rows) {
            int ci = -1;
            for (int i = 0; i < cats.length; i++) if (cats[i].equals(r.cat)) ci = i;
            if (ci < 0) continue;
            e.setContext("");
            List<PinyinEngine.Cand> cand = e.candidates(r.py, LIMIT);
            int rank = -1;
            for (int i = 0; i < cand.size(); i++) {
                PinyinEngine.Cand c = cand.get(i);
                if (c.consumed == r.py.length() && c.text.equals(r.expect)) {
                    rank = i;
                    break;
                }
            }
            boolean t1 = rank == 0, t3 = rank >= 0 && rank < 3, rec = rank >= 0;
            add(stats[ci], t1, t3, rec);
            add(overall, t1, t3, rec);
            if (!r.cat.equals("tricky") && r.expect.length() >= LONG_CHARS) {
                add(longAll, t1, t3, rec);
            }
            if (verbose && !t1) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(4, cand.size()); i++) {
                    sb.append(cand.get(i).text).append(' ');
                }
                System.out.printf(Locale.CHINA,
                        "  MISS %-8s %-26s 期望=%s rank=%d 前4=%s%n",
                        r.cat, r.py, r.expect, rank, sb);
            }
        }

        System.out.println();
        for (int i = 0; i < cats.length; i++) {
            Stat s = stats[i];
            System.out.printf(Locale.CHINA,
                    "%-12s n=%-3d 首选 %3d (%.1f%%)  Top3 %3d (%.1f%%)  整句召回 %3d (%.1f%%)%n",
                    names[i], s.n, s.top1, s.pct(s.top1),
                    s.top3, s.pct(s.top3), s.recall, s.pct(s.recall));
        }
        System.out.printf(Locale.CHINA,
                "%-12s n=%-3d 首选 %3d (%.1f%%)  Top3 %3d (%.1f%%)  整句召回 %3d (%.1f%%)%n",
                "合计", overall.n, overall.top1, overall.pct(overall.top1),
                overall.top3, overall.pct(overall.top3),
                overall.recall, overall.pct(overall.recall));
        System.out.printf(Locale.CHINA,
                "长句整句正确率(期望>=%d字) n=%d 首选 %d (%.1f%%)  Top3 %d (%.1f%%)  整句召回 %d (%.1f%%)%n",
                LONG_CHARS, longAll.n, longAll.top1, longAll.pct(longAll.top1),
                longAll.top3, longAll.pct(longAll.top3),
                longAll.recall, longAll.pct(longAll.recall));

        // 防回归底线:只卡「合计首选」不低于基线地板,调优后只许抬不许降。
        // 具体数值随每轮评测更新(见 docs/EVAL-0.0.73.md)。
        double floorTop1 = Double.parseDouble(
                System.getProperty("eval.floorTop1", "53.0"));
        if (overall.pct(overall.top1) + 1e-9 < floorTop1) {
            throw new AssertionError("评测合计首选 " + overall.pct(overall.top1)
                    + "% 低于底线 " + floorTop1 + "%");
        }
        System.out.println("PINYIN_EVAL_OK");
    }
}
