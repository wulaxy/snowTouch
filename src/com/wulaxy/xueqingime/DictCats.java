package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 词典分类:网络热词/游戏/科技/生活/地名/人名/文化/专业。
 * 每类可开关、可上下移排优先级,顺序越靠前候选加权越高;
 * 关掉一类后,只属于该类的词不再出候选(基础词典里也有的
 * 常用词不受影响,只是失去分类加权)。
 * 配置编码成一串存设置:"net,game:0,tech,..." 顺序即优先级,
 * 后缀 :0 表示关。解析容错:未知 id 丢弃、缺的类按默认序补
 * 在后面、重复只留第一次,旧备份/怪值不会把词典弄坏。
 * 纯逻辑不依赖 Android,可自测(tools/DictCatsSelfTest.java)。
 * 分类 id 的顺序同时是 assets/dict-cats.txt 里掩码的位序,
 * 改这里必须同步 tools/gen_dict.py 的 CAT_ORDER。
 */
public final class DictCats {
    private DictCats() {}

    public static final String[] IDS = {
            "net", "game", "tech", "life",
            "place", "person", "culture", "pro"};
    public static final String[] LABELS = {
            "网络热词", "游戏", "科技", "生活",
            "地名", "人名", "文化", "专业"};
    public static final String[] EXAMPLES = {
            "破防、躺平、热搜", "原神、王者荣耀、上分",
            "大模型、芯片、智能体", "奶茶、外卖、品牌",
            "北京、深圳、县镇", "名人、明星、作者",
            "成语、诗词、历史", "财经、医疗、法律"};

    /** 一条分类配置:顺序即优先级,enabled 为开关。 */
    public static final class Entry {
        public final String id;
        public boolean enabled;

        Entry(String id, boolean enabled) {
            this.id = id;
            this.enabled = enabled;
        }
    }

    public static int indexOf(String id) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) return i;
        }
        return -1;
    }

    public static String label(String id) {
        int i = indexOf(id);
        return i < 0 ? id : LABELS[i];
    }

    public static String example(String id) {
        int i = indexOf(id);
        return i < 0 ? "" : EXAMPLES[i];
    }

    /** 默认配置:全部开启,网络热词/游戏/科技在前。 */
    public static List<Entry> defaults() {
        List<Entry> out = new ArrayList<>();
        for (String id : IDS) out.add(new Entry(id, true));
        return out;
    }

    /** 解析配置串;null/空/全是怪值时退回默认。 */
    public static List<Entry> parse(String raw) {
        List<Entry> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                String p = part.trim();
                if (p.isEmpty()) continue;
                boolean enabled = true;
                int colon = p.indexOf(':');
                if (colon >= 0) {
                    enabled = !"0".equals(p.substring(colon + 1).trim());
                    p = p.substring(0, colon).trim();
                }
                if (indexOf(p) < 0 || !seen.add(p)) continue;
                out.add(new Entry(p, enabled));
            }
        }
        for (String id : IDS) {
            if (seen.add(id)) out.add(new Entry(id, true));
        }
        return out;
    }

    public static String encode(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.id);
            if (!e.enabled) sb.append(":0");
        }
        return sb.toString();
    }

    /** 规范化:解析再编码,存设置前过一遍。 */
    public static String normalize(String raw) {
        return encode(parse(raw));
    }

    /** 指定分类能否再上移/下移一位(到头 false,UI 据此置灰箭头)。 */
    public static boolean canMove(String raw, String id, int dir) {
        List<Entry> list = parse(raw);
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).id.equals(id)) continue;
            int j = i + (dir < 0 ? -1 : 1);
            return j >= 0 && j < list.size();
        }
        return false;
    }

    /** 上移/下移一位(dir=-1/+1),到头不动;返回新配置串。 */
    public static String move(String raw, String id, int dir) {
        List<Entry> list = parse(raw);
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).id.equals(id)) continue;
            int j = i + (dir < 0 ? -1 : 1);
            if (j < 0 || j >= list.size()) return encode(list);
            Entry tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
            return encode(list);
        }
        return encode(list);
    }

    public static String setEnabled(String raw, String id, boolean on) {
        List<Entry> list = parse(raw);
        for (Entry e : list) {
            if (e.id.equals(id)) e.enabled = on;
        }
        return encode(list);
    }

    /**
     * 优先级加权:排第 1 的类 +0.42,每往后一位少 0.06,
     * 最后一位 0。只叠在分类词上,基础词不吃;幅度够让
     * 同音分类词翻过接近的常用词,又不至于压过真高频词。
     */
    public static double boostForRank(int rank, int total) {
        if (rank < 0 || total <= 1) return 0;
        return Math.max(0, (total - 1 - rank) * 0.06);
    }
}
