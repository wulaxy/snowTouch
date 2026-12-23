package com.wulaxy.xueqingime;

/**
 * 语音热词上下文缓存(纯逻辑,可自测):记录最近输出的文本,
 * 只留最近约 100 字(语音/打字上屏都记)。热词选择优先用这份
 * 缓存判断话题/带词,不再只靠光标前 120 字——一直语音时
 * 光标前没字,缓存仍能带上当前话题。
 *
 * 密码框由调用处判断不记也不读;只在本机内存里用,重启清空,
 * 不落盘、不写日志内容。动态热词上限(24 词/150 字)与空结果
 * 兜底仍在 VoiceCorrect / VoiceEngine,这里不碰。
 */
public final class VoiceContextCache {
    /** 缓存最多保留最近多少个字符。 */
    public static final int MAX_CHARS = 100;
    /** 少于此长度视为还没形成有效上下文(调用处仍可兜底光标前文本)。 */
    public static final int MIN_USABLE_CHARS = 1;

    private final StringBuilder recent = new StringBuilder();

    /** 上屏后追加输出文本;只保留尾部 MAX_CHARS 字。 */
    public void append(String text) {
        if (text == null || text.isEmpty()) return;
        recent.append(text);
        int over = recent.length() - MAX_CHARS;
        if (over > 0) recent.delete(0, over);
        // 不把代理对从中间劈开
        if (recent.length() > 0
                && Character.isLowSurrogate(recent.charAt(0))) {
            recent.deleteCharAt(0);
        }
    }

    public String text() {
        return recent.toString();
    }

    /**
     * 替换刚输出到末尾的一段(优化替换原文/双击空格换句号):
     * 末尾确实是 old 才替换,否则按普通追加处理,保证缓存和
     * 实际输出一致。
     */
    public void replaceTail(String oldText, String newText) {
        if (oldText == null || oldText.isEmpty()) {
            append(newText);
            return;
        }
        int n = recent.length();
        if (n >= oldText.length() && recent.substring(
                n - oldText.length(), n).equals(oldText)) {
            recent.setLength(n - oldText.length());
        }
        append(newText);
    }

    public int length() {
        return recent.length();
    }

    public boolean isEmpty() {
        return recent.length() == 0;
    }

    public void clear() {
        recent.setLength(0);
    }

    /**
     * 组装热词话题上下文:缓存优先放在最前(最多 100 字),
     * 再拼光标前文本(可为空)、上一句语音/优化原文、上一上屏词。
     * 缓存为空时退化为原来的光标前文本,不改旧行为。
     */
    public static String composeContext(String cache, String beforeCursor,
                                        String voiceText,
                                        String lastCommitted) {
        StringBuilder sb = new StringBuilder();
        if (cache != null && !cache.isEmpty()) {
            String c = cache.length() > MAX_CHARS
                    ? cache.substring(cache.length() - MAX_CHARS) : cache;
            sb.append(c);
        }
        appendPart(sb, beforeCursor);
        appendPart(sb, voiceText);
        appendPart(sb, lastCommitted);
        return sb.toString();
    }

    private static void appendPart(StringBuilder sb, String part) {
        if (part == null || part.isEmpty()) return;
        if (sb.length() > 0) sb.append(' ');
        sb.append(part);
    }
}
