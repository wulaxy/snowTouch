import com.wulaxy.xueqingime.PinyinEngine;

import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 固定评测集(0.0.73 起;2027-01 扩容):
 * - tools/eval/pinyin_eval.tsv:initials 首字母简拼连打长句 / mixed 混打 /
 *   long 常用长句全拼 / tricky 易错搭配(主评测,245 条);
 * - tools/eval/pinyin_eval_daily.tsv:从 PinyinCorpusTest 既有语料原样导出
 *   的 daily_full 日常全拼 / abbrev 简拼词 / abbrev_sent 首字母整句 /
 *   fuzzy 音近错字 / context 上下文搭配(4 列,含前文);
 * - tools/eval/pinyin_eval_assoc.tsv:从 PinyinSelfTest 原样导出的
 *   assoc 光标联想 20 条。
 * 每个打字用例在干净引擎(无学习、无上下文)上跑 candidates(py, 40),量:
 *   首选命中 / Top3 命中 / 整句召回(前 40 名内完整出现);
 * 长句整句正确率按主评测「期望长度 >= 8 字」子集统计首选命中。
 * assoc 用 predictNext(context, 10),量首选 / 前三 / 前 10 召回。
 * 底线:合计 Top1/Top3/召回、长句 Top1、各分类 Top1、联想 Top3 都有地板,
 * 可用 -Deval.floorTop1 / -Deval.floorTop3 / -Deval.floorRecall /
 * -Deval.floorLongTop1 / -Deval.floorAssocTop3 / -Deval.floorTop1.<cat> 覆盖。
 * 用法: java PinyinEvalTest [pinyin.txt] [tsv...] [--verbose]
 * 不给 tsv 时自动读 tools/eval 下三份评测集。
 */
public class PinyinEvalTest {
    static final int LIMIT = 40;
    static final int ASSOC_LIMIT = 10;
    static final int LONG_CHARS = 8;

    static final String[] CAT_ORDER = {
        "initials", "mixed", "long", "tricky",
        "daily_full", "abbrev", "abbrev_sent", "fuzzy", "context", "assoc"
    };
    static final String[] MAIN_CATS = {"initials", "mixed", "long", "tricky"};
    static final String[] LONG_CATS = {"initials", "mixed", "long"};

    static final Map<String, Double> CAT_TOP1_FLOORS = new LinkedHashMap<>();
    static {
        CAT_TOP1_FLOORS.put("initials", 28.0);
        CAT_TOP1_FLOORS.put("mixed", 35.0);
        CAT_TOP1_FLOORS.put("long", 55.0);
        CAT_TOP1_FLOORS.put("tricky", 93.0);
        CAT_TOP1_FLOORS.put("daily_full", 95.0);
        CAT_TOP1_FLOORS.put("abbrev", 88.0);
        CAT_TOP1_FLOORS.put("abbrev_sent", 72.0);
        CAT_TOP1_FLOORS.put("fuzzy", 82.0);
        CAT_TOP1_FLOORS.put("context", 90.0);
    }

    static final class Row {
        final String cat, py, expect, context;
        Row(String cat, String py, String expect, String context) {
            this.cat = cat; this.py = py; this.expect = expect;
            this.context = context;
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

    static String catName(String c) {
        switch (c) {
            case "initials": return "首字母简拼连打长句";
            case "mixed": return "混打";
            case "long": return "常用长句全拼";
            case "tricky": return "易错搭配";
            case "daily_full": return "日常全拼连打";
            case "abbrev": return "简拼词";
            case "abbrev_sent": return "首字母整句";
            case "fuzzy": return "音近错字";
            case "context": return "上下文搭配";
            case "assoc": return "光标联想";
            default: return c;
        }
    }

    static boolean contains(String[] arr, String v) {
        for (String s : arr) if (s.equals(v)) return true;
        return false;
    }

    static double prop(String key, double def) {
        String v = System.getProperty(key);
        if (v == null || v.trim().isEmpty()) return def;
        return Double.parseDouble(v.trim());
    }

    public static void main(String[] args) throws Exception {
        String dict = "assets/pinyin.txt";
        List<String> tsvs = new ArrayList<>();
        boolean verbose = false;
        List<String> pos = new ArrayList<>();
        for (String a : args) {
            if (a.equals("--verbose")) verbose = true;
            else pos.add(a);
        }
        if (pos.size() > 0) dict = pos.get(0);
        if (pos.size() > 1) {
            for (int i = 1; i < pos.size(); i++) tsvs.add(pos.get(i));
        } else {
            for (String d : new String[]{"tools/eval/pinyin_eval.tsv",
                    "tools/eval/pinyin_eval_daily.tsv",
                    "tools/eval/pinyin_eval_assoc.tsv"}) {
                if (Files.exists(Paths.get(d))) tsvs.add(d);
            }
            if (tsvs.isEmpty()) tsvs.add("tools/eval/pinyin_eval.tsv");
        }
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
        System.out.println("评测集 " + tsvs + " 词典keys=" + e.size()
                + " trigram=" + e.trigramSize() + " dictCats=" + e.dictCatSize());

        List<Row> rows = new ArrayList<>();
        for (String tsv : tsvs) {
            for (String line : Files.readAllLines(Paths.get(tsv),
                    StandardCharsets.UTF_8)) {
                if (line.trim().isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\t", -1);
                if (p.length < 3 || p[0].equals("category")) continue;
                String ctx = p.length >= 4 ? p[3] : "";
                rows.add(new Row(p[0], p[1], p[2], ctx));
            }
        }

        Map<String, Stat> stats = new LinkedHashMap<>();
        for (String c : CAT_ORDER) stats.put(c, new Stat());
        Stat main = new Stat();
        Stat overall = new Stat();
        Stat assoc = new Stat();
        Stat longAll = new Stat();

        for (Row r : rows) {
            if (r.cat.equals("assoc")) {
                e.setContext("");
                List<String> pred = e.predictNext(r.py, ASSOC_LIMIT);
                int rank = pred.indexOf(r.expect);
                boolean t1 = rank == 0, t3 = rank >= 0 && rank < 3,
                        rec = rank >= 0;
                add(assoc, t1, t3, rec);
                if (verbose && !t3) {
                    System.out.printf(Locale.CHINA,
                            "  ASSOC-MISS %-12s 期望=%s rank=%d 前5=%s%n",
                            r.py, r.expect, rank,
                            pred.subList(0, Math.min(5, pred.size())));
                }
                continue;
            }
            if (!stats.containsKey(r.cat)) stats.put(r.cat, new Stat());
            Stat s = stats.get(r.cat);
            e.setContext(r.context);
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
            add(s, t1, t3, rec);
            add(overall, t1, t3, rec);
            if (contains(MAIN_CATS, r.cat)) add(main, t1, t3, rec);
            if (contains(LONG_CATS, r.cat) && r.expect.length() >= LONG_CHARS) {
                add(longAll, t1, t3, rec);
            }
            if (verbose && !t1) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < Math.min(4, cand.size()); i++) {
                    sb.append(cand.get(i).text).append(' ');
                }
                System.out.printf(Locale.CHINA,
                        "  MISS %-10s %-26s 期望=%s rank=%d 前4=%s%n",
                        r.cat, r.py, r.expect, rank, sb);
            }
        }

        System.out.println();
        for (String c : CAT_ORDER) {
            if (c.equals("assoc")) continue;
            Stat s = stats.get(c);
            if (s.n == 0) continue;
            System.out.printf(Locale.CHINA,
                    "%-12s n=%-3d 首选 %3d (%.1f%%)  Top3 %3d (%.1f%%)  整句召回 %3d (%.1f%%)%n",
                    catName(c), s.n, s.top1, s.pct(s.top1),
                    s.top3, s.pct(s.top3), s.recall, s.pct(s.recall));
        }
        if (main.n > 0) {
            System.out.printf(Locale.CHINA,
                    "%-12s n=%-3d 首选 %3d (%.1f%%)  Top3 %3d (%.1f%%)  整句召回 %3d (%.1f%%)%n",
                    "主评测合计", main.n, main.top1, main.pct(main.top1),
                    main.top3, main.pct(main.top3),
                    main.recall, main.pct(main.recall));
        }
        if (overall.n != main.n) {
            System.out.printf(Locale.CHINA,
                    "%-12s n=%-3d 首选 %3d (%.1f%%)  Top3 %3d (%.1f%%)  整句召回 %3d (%.1f%%)%n",
                    "全部打字合计", overall.n, overall.top1, overall.pct(overall.top1),
                    overall.top3, overall.pct(overall.top3),
                    overall.recall, overall.pct(overall.recall));
        }
        System.out.printf(Locale.CHINA,
                "长句整句正确率(期望>=%d字) n=%d 首选 %d (%.1f%%)  Top3 %d (%.1f%%)  整句召回 %d (%.1f%%)%n",
                LONG_CHARS, longAll.n, longAll.top1, longAll.pct(longAll.top1),
                longAll.top3, longAll.pct(longAll.top3),
                longAll.recall, longAll.pct(longAll.recall));
        if (assoc.n > 0) {
            System.out.printf(Locale.CHINA,
                    "%-12s n=%-3d 首选 %3d (%.1f%%)  Top3 %3d (%.1f%%)  前%d召回 %3d (%.1f%%)%n",
                    catName("assoc"), assoc.n, assoc.top1, assoc.pct(assoc.top1),
                    assoc.top3, assoc.pct(assoc.top3), ASSOC_LIMIT,
                    assoc.recall, assoc.pct(assoc.recall));
        }

        // 防回归底线:主评测合计 Top1/Top3/召回、长句 Top1、各分类 Top1、
        // 联想 Top3 都不低于地板;只许抬不许降,具体数值见 docs/EVAL-0.0.73.md。
        List<String> failures = new ArrayList<>();
        Stat base = main.n > 0 ? main : overall;
        double floorTop1 = prop("eval.floorTop1", 55.0);
        double floorTop3 = prop("eval.floorTop3", 63.5);
        double floorRecall = prop("eval.floorRecall", 72.5);
        double floorLong = prop("eval.floorLongTop1", 42.0);
        double floorAssoc = prop("eval.floorAssocTop3", 95.0);
        if (base.n > 0) {
            if (base.pct(base.top1) + 1e-9 < floorTop1) {
                failures.add("主评测合计首选 " + base.pct(base.top1)
                        + "% < " + floorTop1 + "%");
            }
            if (base.pct(base.top3) + 1e-9 < floorTop3) {
                failures.add("主评测合计 Top3 " + base.pct(base.top3)
                        + "% < " + floorTop3 + "%");
            }
            if (base.pct(base.recall) + 1e-9 < floorRecall) {
                failures.add("主评测合计召回 " + base.pct(base.recall)
                        + "% < " + floorRecall + "%");
            }
        }
        if (longAll.n > 0 && longAll.pct(longAll.top1) + 1e-9 < floorLong) {
            failures.add("长句首选 " + longAll.pct(longAll.top1)
                    + "% < " + floorLong + "%");
        }
        for (Map.Entry<String, Double> en : CAT_TOP1_FLOORS.entrySet()) {
            Stat s = stats.get(en.getKey());
            if (s == null || s.n == 0) continue;
            double floor = prop("eval.floorTop1." + en.getKey(), en.getValue());
            if (s.pct(s.top1) + 1e-9 < floor) {
                failures.add(catName(en.getKey()) + " 首选 "
                        + s.pct(s.top1) + "% < " + floor + "%");
            }
        }
        if (assoc.n > 0 && assoc.pct(assoc.top3) + 1e-9 < floorAssoc) {
            failures.add("光标联想 Top3 " + assoc.pct(assoc.top3)
                    + "% < " + floorAssoc + "%");
        }
        if (!failures.isEmpty()) {
            throw new AssertionError("评测低于底线: " + failures);
        }
        System.out.println("PINYIN_EVAL_OK");
    }
}
