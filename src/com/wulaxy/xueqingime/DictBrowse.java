package com.wulaxy.xueqingime;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 词典条目浏览:设置「词典」页里看条目本身的排序、按拼音/汉字搜索。
 * 数据就是 assets/pinyin.txt 的真实行:key 按拼音字母序 a->z,
 * 同一 key 内按词频分降序(字典序)。这里不改顺序、不造数据,
 * 只是把文件原样读出来给人看;另给两种看法:分数从高到低、
 * 分数从低到高。分类标签来自 assets/dict-cats.txt(掩码位序
 * 与 DictCats.IDS 一致),只作标注,不影响浏览顺序。
 * 纯逻辑不依赖 Android,可自测(tools/DictBrowseSelfTest.java)。
 */
public final class DictBrowse {
    private DictBrowse() {}

    /** 排序看法:字典序(文件原序)/ 分数高->低 / 分数低->高。 */
    public static final int SORT_DICT = 0;
    public static final int SORT_SCORE_DESC = 1;
    public static final int SORT_SCORE_ASC = 2;
    public static final String[] SORT_LABELS = {"字典序", "分数高→低", "分数低→高"};

    /** 一条词典条目:拼音 key + 词 + 词频分 + 同音内名次(1 起)。 */
    public static final class Row {
        public final String key;
        public final String word;
        public final double score;
        public final int rankInKey;
        /** 分类掩码(位序=DictCats.IDS),0=无分类标签。 */
        public int catMask;

        Row(String key, String word, double score, int rankInKey) {
            this.key = key;
            this.word = word;
            this.score = score;
            this.rankInKey = rankInKey;
        }

        /** 分类名串,如「网络热词」;无标签返回空串。 */
        public String catLabels() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < DictCats.IDS.length; i++) {
                if ((catMask & (1 << i)) == 0) continue;
                if (sb.length() > 0) sb.append('·');
                sb.append(DictCats.LABELS[i]);
            }
            return sb.toString();
        }
    }

    /** 搜索结果:命中总数 + 截断后的前 limit 条。 */
    public static final class Result {
        public final int total;
        public final List<Row> rows;

        Result(int total, List<Row> rows) {
            this.total = total;
            this.rows = rows;
        }
    }

    /** 读 pinyin.txt:每行「key\t词:分 词:分 …」,原样保序。 */
    public static List<Row> parse(InputStream in) throws IOException {
        List<Row> out = new ArrayList<>();
        BufferedReader br = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while ((line = br.readLine()) != null) {
            int tab = line.indexOf('\t');
            if (tab <= 0) continue;
            String key = line.substring(0, tab).trim();
            if (key.isEmpty()) continue;
            int rank = 0;
            for (String tok : line.substring(tab + 1).trim().split("\\s+")) {
                int colon = tok.lastIndexOf(':');
                if (colon <= 0) continue;
                double score;
                try {
                    score = Double.parseDouble(tok.substring(colon + 1));
                } catch (NumberFormatException e) {
                    continue;
                }
                rank++;
                out.add(new Row(key, tok.substring(0, colon), score, rank));
            }
        }
        return out;
    }

    /**
     * 读 dict-cats.txt 给条目标分类:每行「掩码\t专有0/1\t词 词 …」,
     * 掩码是单个分类位(1<<类序)。同词多行掩码合并。
     * 文件缺失/读坏不抛错,浏览照常只是没有分类标注。
     */
    public static void applyCats(List<Row> rows, InputStream in) {
        if (in == null) return;
        try {
            Map<String, Integer> maskByWord = new HashMap<>();
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\t", 3);
                if (parts.length < 3) continue;
                int mask;
                try {
                    mask = Integer.parseInt(parts[0].trim());
                } catch (NumberFormatException e) {
                    continue;
                }
                for (String w : parts[2].trim().split("\\s+")) {
                    if (!w.isEmpty()) {
                        maskByWord.merge(w, mask, (a, b) -> a | b);
                    }
                }
            }
            for (Row r : rows) {
                Integer m = maskByWord.get(r.word);
                if (m != null) r.catMask = m;
            }
        } catch (IOException ignored) {
            // 分类标注是锦上添花,读不到不挡浏览
        }
    }

    /** key 总数(不同拼音个数)。 */
    public static int keyCount(List<Row> rows) {
        int n = 0;
        String prev = null;
        for (Row r : rows) {
            if (!r.key.equals(prev)) {
                n++;
                prev = r.key;
            }
        }
        return n;
    }

    /**
     * 按看法排好的全表(新列表,不动原字典序列表)。
     * 分数看法同分时按 key 字母序、再按同音名次,顺序定死可复现。
     */
    public static List<Row> sorted(List<Row> rows, int sortMode) {
        List<Row> out = new ArrayList<>(rows);
        if (sortMode == SORT_SCORE_DESC || sortMode == SORT_SCORE_ASC) {
            Comparator<Row> byScore = Comparator.comparingDouble(r -> r.score);
            if (sortMode == SORT_SCORE_DESC) byScore = byScore.reversed();
            out.sort(byScore
                    .thenComparing(r -> r.key)
                    .thenComparingInt(r -> r.rankInKey));
        }
        return out;
    }

    /** 查询规范化:去空格/撇号,字母转小写(WeiXin、wei'xin 都认)。 */
    public static String normalizeQuery(String q) {
        if (q == null) return "";
        return q.replaceAll("[\\s'’·-]", "")
                .toLowerCase(Locale.ROOT);
    }

    private static boolean isAsciiLetters(String q) {
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (c < 'a' || c > 'z') return false;
        }
        return !q.isEmpty();
    }

    /**
     * 搜索:纯字母查拼音 key(精确在前、key 前缀其次、key 包含最后,
     * 组内保持当前排序看法);含汉字查词包含。空查询返回全表前 limit 条。
     * ordered 必须是 sorted() 排好的表,结果顺序跟随它。
     */
    public static Result search(List<Row> ordered, String query, int limit) {
        String q = normalizeQuery(query);
        if (q.isEmpty()) {
            int n = Math.min(limit, ordered.size());
            return new Result(ordered.size(),
                    new ArrayList<>(ordered.subList(0, n)));
        }
        List<Row> exact = new ArrayList<>();
        List<Row> prefix = new ArrayList<>();
        List<Row> contains = new ArrayList<>();
        boolean letters = isAsciiLetters(q);
        int total = 0;
        for (Row r : ordered) {
            int bucket = -1;
            if (letters) {
                if (r.key.equals(q)) bucket = 0;
                else if (r.key.startsWith(q)) bucket = 1;
                else if (r.key.contains(q)) bucket = 2;
            } else if (r.word.contains(q)) {
                bucket = 0;
            }
            if (bucket < 0) continue;
            total++;
            List<Row> dst = bucket == 0 ? exact
                    : bucket == 1 ? prefix : contains;
            // 每组最多留 limit 条就够拼前 limit;总数照常数全
            if (dst.size() < limit) dst.add(r);
        }
        List<Row> out = new ArrayList<>();
        for (List<Row> group : new List[]{exact, prefix, contains}) {
            for (Row r : group) {
                if (out.size() >= limit) break;
                out.add(r);
            }
        }
        return new Result(total, out);
    }
}
