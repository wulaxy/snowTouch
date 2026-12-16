package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.List;

/**
 * 语音后纠错:领域热词同音/近音替换。
 *
 * 为什么不走模型热词:sherpa-onnx 官方文档明说 hotwords 只支持
 * transducer 模型(还要 modified_beam_search),Paraformer 不支持,
 * 配置里填 hotwordsFile 也不会生效。所以只能识别完在文字层纠:
 * 拿领域词表(输入法相关词+用户学过词)滑窗比对识别结果,
 * 窗口与目标词逐字同音或近音(zh/z、sh/s、in/ing 这类)、
 * 且窗口本身不是常用词时才替换,防误纠正常句子。
 * 例:致适应->自适应、输入发->输入法、血清->雪青、手字母->首字母。
 * 纯逻辑,可自测(tools/VoiceCorrectSelfTest)。
 */
public final class VoiceCorrect {
    private VoiceCorrect() {}

    /** 窗口词频分数达到这个数算常用词,不纠(词典分数约 log 词频)。 */
    static final double COMMON_SCORE = 3.8;

    // 领域词:{词, 逐字音节(空格分隔)}
    private static final String[][] DOMAIN = {
        {"自适应", "zi shi ying"}, {"输入法", "shu ru fa"},
        {"雪青", "xue qing"}, {"小宝", "xiao bao"},
        {"首字母", "shou zi mu"}, {"候选词", "hou xuan ci"},
        {"候选栏", "hou xuan lan"}, {"候选", "hou xuan"},
        {"剪贴板", "jian tie ban"}, {"组词", "zu ci"},
        {"顶栏", "ding lan"}, {"工具栏", "gong ju lan"},
        {"分割线", "fen ge xian"}, {"左对齐", "zuo dui qi"},
        {"键盘", "jian pan"}, {"拼音", "pin yin"},
        {"简拼", "jian pin"}, {"全拼", "quan pin"},
        {"语音识别", "yu yin shi bie"}, {"语音", "yu yin"},
        {"识别", "shi bie"}, {"热词", "re ci"}, {"词库", "ci ku"},
        {"上屏", "shang ping"}, {"空格", "kong ge"},
        {"长按", "chang an"}, {"坚果云", "jian guo yun"},
        {"同步", "tong bu"}, {"模型", "mo xing"},
        {"表情", "biao qing"}, {"翻译", "fan yi"},
        {"繁体", "fan ti"}, {"编辑", "bian ji"},
        {"展开", "zhan kai"}, {"快甩", "kuai shuai"},
        {"误触", "wu chu"}, {"卡手", "ka shou"},
        {"候选字", "hou xuan zi"}, {"生僻字", "sheng pi zi"},
    };

    private static final class Target {
        final String word;
        final String[] syl;
        Target(String word, String[] syl) { this.word = word; this.syl = syl; }
    }

    /**
     * 纠错入口。engine 没加载好传 null 直接原样返回。
     * 长词优先、从左到右不重叠替换。
     */
    public static String correct(String text, PinyinEngine engine) {
        if (text == null || text.isEmpty() || engine == null) return text;
        List<Target> targets = new ArrayList<>();
        for (String[] d : DOMAIN) targets.add(new Target(d[0], d[1].split(" ")));
        for (String[] lw : engine.learnedWordPinyin()) {
            List<String> syl = engine.splitSyllables(lw[0], lw[1].length());
            if (syl != null) {
                targets.add(new Target(lw[1], syl.toArray(new String[0])));
            }
        }
        targets.sort((a, b) -> b.word.length() - a.word.length());

        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            Target hit = null;
            int hitCost = Integer.MAX_VALUE;
            for (Target t : targets) {
                int len = t.word.length();
                if (i + len > text.length()) continue;
                String window = text.substring(i, i + len);
                if (window.equals(t.word)) { hit = null; hitCost = -1; break; }
                int cost = matchCost(window, t, engine);
                if (cost >= 0 && cost < hitCost) { hit = t; hitCost = cost; }
            }
            if (hit != null) {
                out.append(hit.word);
                i += hit.word.length();
            } else {
                out.append(text.charAt(i));
                i++;
            }
        }
        return out.toString();
    }

    /**
     * 窗口与目标词的匹配代价:-1=不匹配。逐字:同字/同音 0 分,
     * 近音 1 分,其他直接不匹配。总代价上限:2 字词 1 分,
     * 3~4 字词 2 分;且至少一字同字或同音(防整词靠近音硬凑)。
     * 窗口本身是常用词不纠。
     */
    static int matchCost(String window, Target t, PinyinEngine engine) {
        int len = t.word.length();
        int cost = 0;
        int exact = 0;
        for (int k = 0; k < len; k++) {
            char c = window.charAt(k);
            if (!isHan(c)) return -1;
            if (c == t.word.charAt(k)) { exact++; continue; }
            int best = -1;
            for (String syl : engine.charSyllables(c)) {
                int d = syllableCost(syl, t.syl[k]);
                if (d >= 0 && (best < 0 || d < best)) best = d;
                if (best == 0) break;
            }
            if (best < 0) return -1;
            if (best == 0) exact++;
            cost += best;
        }
        if (exact == 0) return -1;
        int limit = len <= 2 ? 1 : 2;
        if (cost > limit) return -1;
        if (engine.wordScore(window) >= COMMON_SCORE) return -1;
        return cost;
    }

    /** 音节近音代价:相同 0,常见模糊音 1,其他 -1。 */
    static int syllableCost(String a, String b) {
        if (a.equals(b)) return 0;
        // 声母模糊:zh/z ch/c sh/s n/l f/h,韵母相同
        String[][] initPairs = {{"zh", "z"}, {"ch", "c"}, {"sh", "s"},
                {"n", "l"}, {"f", "h"}};
        for (String[] p : initPairs) {
            if (a.startsWith(p[0]) && b.startsWith(p[1])
                    && a.substring(p[0].length()).equals(b.substring(p[1].length()))) {
                return 1;
            }
            if (a.startsWith(p[1]) && b.startsWith(p[0])
                    && a.substring(p[1].length()).equals(b.substring(p[0].length()))) {
                return 1;
            }
        }
        // 韵母模糊:声母相同,韵母成对
        String ia = initialOf(a), ib = initialOf(b);
        if (ia.equals(ib)) {
            String fa = a.substring(ia.length()), fb = b.substring(ib.length());
            String[][] finalPairs = {{"in", "ing"}, {"an", "ang"},
                    {"en", "eng"}, {"ian", "iang"}, {"uan", "uang"},
                    {"ai", "ei"}, {"ao", "ou"}, {"ie", "ei"},
                    {"ong", "eng"}, {"un", "ong"}, {"ui", "ei"}};
            for (String[] p : finalPairs) {
                if ((fa.equals(p[0]) && fb.equals(p[1]))
                        || (fa.equals(p[1]) && fb.equals(p[0]))) {
                    return 1;
                }
            }
        }
        return -1;
    }

    private static String initialOf(String syl) {
        if (syl.startsWith("zh") || syl.startsWith("ch") || syl.startsWith("sh")) {
            return syl.substring(0, 2);
        }
        if (!syl.isEmpty() && "bpmfdtnlgkhjqxrzcsyw".indexOf(syl.charAt(0)) >= 0) {
            return syl.substring(0, 1);
        }
        return "";
    }

    private static boolean isHan(char c) {
        return c >= 0x4E00 && c <= 0x9FFF;
    }
}
