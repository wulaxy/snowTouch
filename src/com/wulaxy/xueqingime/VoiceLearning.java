package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 语音同音纠错学习(纯逻辑,可自测):
 * 记录「识别错词 -> 用户改后的词」映射,存在 Prefs("voice_fix", 随完全体备份走),
 * 下次语音先按映射替换,并把改后的词作为高优先热词。只学中文、长度 2~12 的
 * 改动片段;密码框/学习关闭由调用处拦截,不落任何日志正文。
 */
public final class VoiceLearning {
    private VoiceLearning() {}

    public static final int MAX_WORDS = 12;
    public static final int MAX_PAIRS = 200;

    /** 解析 "错词\t改后词\t次数" 每行一条。 */
    public static Map<String, Integer> parse(String raw) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            String[] p = line.split("\t");
            if (p.length != 3) continue;
            String wrong = p[0].trim();
            String right = p[1].trim();
            if (!validPair(wrong, right)) continue;
            try {
                int n = Integer.parseInt(p[2].trim());
                if (n > 0) out.put(wrong + "\t" + right, n);
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static String format(Map<String, Integer> map) {
        if (map == null || map.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            sb.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        }
        return sb.toString();
    }

    /** 学一次:计数 +1,超过上限裁掉次数最低的旧条目。 */
    public static void record(Map<String, Integer> map, String wrong, String right) {
        if (map == null || !validPair(wrong, right)) return;
        String key = wrong + "\t" + right;
        map.put(key, map.getOrDefault(key, 0) + 1);
        while (map.size() > MAX_PAIRS) {
            String drop = null;
            int min = Integer.MAX_VALUE;
            for (Map.Entry<String, Integer> e : map.entrySet()) {
                if (e.getValue() < min) {
                    min = e.getValue();
                    drop = e.getKey();
                }
            }
            if (drop == null) break;
            map.remove(drop);
        }
    }

    /** 合并备份里的学习:同一条取较大次数。 */
    public static void mergeMax(Map<String, Integer> into,
            Map<String, Integer> from) {
        if (into == null || from == null) return;
        for (Map.Entry<String, Integer> e : from.entrySet()) {
            into.merge(e.getKey(), e.getValue(), Math::max);
        }
        while (into.size() > MAX_PAIRS) {
            String drop = null;
            int min = Integer.MAX_VALUE;
            for (Map.Entry<String, Integer> e : into.entrySet()) {
                if (e.getValue() < min) {
                    min = e.getValue();
                    drop = e.getKey();
                }
            }
            if (drop == null) break;
            into.remove(drop);
        }
    }

    /** 学过的改后词(去重,次数高在前),给动态热词优先带。 */
    public static List<String> correctedWords(Map<String, Integer> map) {
        List<String> out = new ArrayList<>();
        if (map == null || map.isEmpty()) return out;
        List<Map.Entry<String, Integer>> es = new ArrayList<>(map.entrySet());
        es.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Integer> e : es) {
            String k = e.getKey();
            int tab = k.indexOf('\t');
            if (tab <= 0) continue;
            String right = k.substring(tab + 1);
            if (validPair(k.substring(0, tab), right) && !out.contains(right)) {
                out.add(right);
            }
        }
        return out;
    }

    /** 纠错映射展开为 {错词, 改后词} 列表,长错词优先防短词抢先。 */
    public static List<String[]> pairs(Map<String, Integer> map) {
        List<String[]> out = new ArrayList<>();
        if (map == null) return out;
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            String k = e.getKey();
            int tab = k.indexOf('\t');
            if (tab <= 0) continue;
            String wrong = k.substring(0, tab);
            String right = k.substring(tab + 1);
            if (validPair(wrong, right)) out.add(new String[]{wrong, right});
        }
        out.sort((a, b) -> b[0].length() - a[0].length());
        return out;
    }

    public static boolean validPair(String wrong, String right) {
        if (wrong == null || right == null) return false;
        int lw = wrong.length();
        int lr = right.length();
        if (lw < 2 || lr < 2 || lw > MAX_WORDS || lr > MAX_WORDS) return false;
        if (wrong.equals(right)) return false;
        if (!allHan(wrong) || !allHan(right)) return false;
        // 相邻同音改词长度差太多多半不是同音改词,不学防误伤
        if (Math.abs(lw - lr) > 2) return false;
        return true;
    }

    /**
     * 从「语音原文」和「用户改后的文本」取差异片段。
     * 改动只有 1 字时左右补 1 个相邻汉字成 2 字词(优先左补,其次右补),
     * 避免学成单字全局替换;找不到合法 2 字片段返回 null。
     */
    public static String[] diffPair(String original, String edited) {
        if (original == null || edited == null) return null;
        if (original.equals(edited)) return null;
        int ol = original.length();
        int el = edited.length();
        int p = 0;
        int maxP = Math.min(ol, el);
        while (p < maxP && original.charAt(p) == edited.charAt(p)) p++;
        int s = 0;
        int maxS = Math.min(ol - p, el - p);
        while (s < maxS
                && original.charAt(ol - 1 - s) == edited.charAt(el - 1 - s)) s++;
        int oEnd = ol - s;
        int eEnd = el - s;
        if (oEnd <= p || eEnd <= p) return null; // 纯增删不学
        if (oEnd - p == 1 && eEnd - p == 1) {
            // 单字改:向外扩一个相邻汉字
            if (p > 0 && isHan(original.charAt(p - 1))
                    && isHan(edited.charAt(p - 1))) {
                p--;
            } else if (oEnd < ol && eEnd < el
                    && isHan(original.charAt(oEnd))
                    && isHan(edited.charAt(eEnd))) {
                oEnd++;
                eEnd++;
            } else {
                return null;
            }
        }
        String wrong = original.substring(p, oEnd);
        String right = edited.substring(p, eEnd);
        if (!validPair(wrong, right)) return null;
        return new String[]{wrong, right};
    }

    private static boolean allHan(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!isHan(s.charAt(i))) return false;
        }
        return true;
    }

    private static boolean isHan(char c) {
        return c >= 0x4E00 && c <= 0x9FFF;
    }
}
