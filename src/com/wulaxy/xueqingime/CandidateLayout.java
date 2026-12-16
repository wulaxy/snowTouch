package com.wulaxy.xueqingime;

/**
 * 候选两行排布的纯逻辑:0.0.23 起第一行智能候选、第二行默认
 * 候选(与智能行去重补位),不再是同一串候选续排。
 * 宽度为估算 dp(字宽+内边距),只决定分行点,不影响点选。
 */
public final class CandidateLayout {
    private CandidateLayout() {}

    /** 候选左右内边距 dp(0.0.26 由 11 收窄到 7,一行多露候选)。 */
    public static final int CAND_PAD_DP = 7;
    /** 候选左右外间距 dp,热区高 34dp 不变防误触。 */
    public static final int CAND_MARGIN_DP = 1;

    /** 估算一个候选的占宽 dp:每字约字号宽,加左右内边距与间距。 */
    public static int estWidthDp(String text, float sizeSp) {
        int chars = Math.max(1, text.codePointCount(0, text.length()));
        return (int) Math.ceil(chars * sizeSp
                + 2 * CAND_PAD_DP + 2 * CAND_MARGIN_DP);
    }

    /**
     * 第一行能放几个:按顺序累加,超宽就停;至少放 1 个(首选必须在第一行),
     * 全部放得下就全放第一行,第二行留给最近表情等。
     */
    public static int firstRowCount(int[] widthsDp, int availDp) {
        if (widthsDp.length == 0) return 0;
        int used = 0;
        for (int i = 0; i < widthsDp.length; i++) {
            if (i > 0 && used + widthsDp[i] > availDp) return i;
            used += widthsDp[i];
        }
        return widthsDp.length;
    }

    /**
     * 默认行去重(0.0.23):默认候选里去掉已在智能行露面的同文,
     * 其余按原序补位;返回保留的下标。智能行没露面的同文不算重复。
     */
    public static java.util.List<Integer> dedupeDefaultIndices(
            java.util.List<String> smartShown,
            java.util.List<String> defaultTexts) {
        java.util.Set<String> shown = new java.util.HashSet<>(smartShown);
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < defaultTexts.size(); i++) {
            if (!shown.contains(defaultTexts.get(i))) out.add(i);
        }
        return out;
    }

    /** 展开网格每行放几个(按估算宽打包,至少 1 个)。 */
    public static int gridRowCount(int[] widthsDp, int start, int availDp) {
        if (start >= widthsDp.length) return 0;
        int used = 0;
        for (int i = start; i < widthsDp.length; i++) {
            if (i > start && used + widthsDp[i] > availDp) return i - start;
            used += widthsDp[i];
        }
        return widthsDp.length - start;
    }
}
