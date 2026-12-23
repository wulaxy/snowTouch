package com.wulaxy.xueqingime;

import java.util.List;

/**
 * 分段识别结果拼接(纯逻辑,可自测):
 * - 中文段之间不插空格,中文标点后直接接;
 * - 英文/数字词相邻时补一个空格(含英文标点后的新词),不丢空格;
 * - 相邻段音频不重叠(切段器保证),边界重复词是真说出来的,不去重:
 *   旧版按 >=2 字重叠去重会把「今天天气|天气很好」删成一句残话;
 * - 相邻段边界出现同类重复标点(如「你好，|，世界」)只留一个;
 * - 空段跳过,不改写任何字。
 */
public final class VoiceStitch {
    /** 同类标点归组:跨段重复时只保留前一个,中英同组标点也算重复。 */
    private static final String[] PUNCT_GROUPS = {
        ",，", ".。", "!！", "?？", ";；", ":：", "、", "…", "—",
        "\"'", "“”", "‘’", "（）()", "《》〈〉"
    };

    private VoiceStitch() {}

    public static String join(List<String> parts) {
        if (parts == null || parts.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String raw : parts) {
            if (raw == null) continue;
            String t = raw.trim();
            if (t.isEmpty()) continue;
            if (sb.length() == 0) {
                sb.append(t);
                continue;
            }
            char a = sb.charAt(sb.length() - 1);
            char b = t.charAt(0);
            int group = punctGroup(a);
            if (group != 0 && group == punctGroup(b)) {
                // 两段各自带标点时,段边界同类标点去重,不产生「，，」
                t = t.substring(1).trim();
                if (t.isEmpty()) continue;
                b = t.charAt(0);
            }
            if (needsSpace(a, b)) sb.append(' ');
            sb.append(t);
        }
        return sb.toString();
    }

    static boolean needsSpace(char a, char b) {
        if (isPunct(a) || isPunct(b)) {
            // 英文标点后接英文词仍要空格:「Hi.Bye」->「Hi. Bye」
            return isAsciiPunct(a) && isAsciiWord(b);
        }
        return isAsciiWord(a) && isAsciiWord(b);
    }

    private static boolean isAsciiWord(char c) {
        return c < 128 && Character.isLetterOrDigit(c);
    }

    private static boolean isAsciiPunct(char c) {
        return ",.!?;:".indexOf(c) >= 0;
    }

    private static boolean isPunct(char c) {
        return "，。！？；：、,.!?;:…—\"'“”‘’（）()《》〈〉".indexOf(c) >= 0;
    }

    private static int punctGroup(char c) {
        for (int i = 0; i < PUNCT_GROUPS.length; i++) {
            if (PUNCT_GROUPS[i].indexOf(c) >= 0) return i + 1;
        }
        return 0;
    }

}
