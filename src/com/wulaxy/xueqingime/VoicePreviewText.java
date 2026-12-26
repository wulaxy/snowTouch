package com.wulaxy.xueqingime;

/**
 * 预览文字对齐与稳定前缀(纯逻辑,可自测):
 * - 相邻预览窗口在音频上有重叠,后一个窗口的识别文字通常从前一个
 *   结果的后缀开始;按最长后缀=前缀重叠加长整段预览,不重复字;
 * - 对不上重叠(模型整句改写)时退回用当前窗口结果,不硬拼出重复;
 * - 稳定前缀 = 上次预览全文与本次预览全文的最长公共前缀;
 *   正常色显示稳定前缀,浅色显示不稳定尾部;
 * - 显示过长时只保留尾部 maxChars 字(开头补省略号),尾部是用户
 *   正在说的最新内容,不能被顶栏截掉。
 */
public final class VoicePreviewText {
    public static final class Display {
        public final String text;
        public final int stableLen;

        public Display(String text, int stableLen) {
            this.text = text;
            this.stableLen = Math.max(0, Math.min(stableLen,
                    text == null ? 0 : text.length()));
        }
    }

    private VoicePreviewText() {}

    /** 把最新窗口文字按后缀/前缀重叠对齐到已累计预览全文。 */
    public static String alignExtend(String prev, String next) {
        String p = prev == null ? "" : prev.trim();
        String n = next == null ? "" : next.trim();
        if (n.isEmpty()) return p;
        if (p.isEmpty()) return n;
        if (n.startsWith(p)) return n;
        if (p.endsWith(n)) return p;
        int max = Math.min(p.length(), n.length());
        for (int k = max; k >= 2; k--) {
            if (p.regionMatches(p.length() - k, n, 0, k)) {
                return p + n.substring(k);
            }
        }
        // 对不上重叠:以当前窗口结果为准,避免把两份不同说法拼成重复句
        return n;
    }

    /** 两次预览全文的最长公共前缀长度(稳定前缀字数)。 */
    public static int stablePrefixLen(String prev, String current) {
        if (prev == null || current == null) return 0;
        int n = Math.min(prev.length(), current.length());
        int i = 0;
        while (i < n && prev.charAt(i) == current.charAt(i)) i++;
        return i;
    }

    /**
     * 生成顶栏显示行:过长保留尾部,开头补「…」(算正常色)。
     * stableLen 是 current 全文中稳定前缀的长度,裁剪后相应左移。
     */
    public static Display display(String current, int stableLen, int maxChars) {
        String text = current == null ? "" : current;
        int stable = Math.max(0, Math.min(stableLen, text.length()));
        if (maxChars <= 0 || text.length() <= maxChars) {
            return new Display(text, stable);
        }
        int cut = text.length() - maxChars;
        String shown = "…" + text.substring(cut);
        int shownStable = Math.max(1, Math.min(shown.length(),
                stable - cut + 1));
        return new Display(shown, shownStable);
    }
}
