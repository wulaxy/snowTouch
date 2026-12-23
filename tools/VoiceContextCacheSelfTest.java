import com.wulaxy.xueqingime.VoiceContextCache;

/** 语音热词 100 字输出缓存:读写/裁剪/替换/上下文组装/源码接线。 */
public class VoiceContextCacheSelfTest {
    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    public static void main(String[] args) throws Exception {
        VoiceContextCache c = new VoiceContextCache();
        check(c.isEmpty() && c.length() == 0, "初始为空");
        c.append("雪青今天说语音输入");
        check(c.text().equals("雪青今天说语音输入"), "追加原文");
        // 只保留最近 100 字,不是 500 字
        c.append("一二三四五六七八九十".repeat(12));
        check(c.length() <= VoiceContextCache.MAX_CHARS, "缓存不超过100字");
        check(VoiceContextCache.MAX_CHARS == 100, "上限100字");
        check(!c.text().contains("雪青"), "最旧内容被裁掉");
        check(c.text().endsWith("一二三四五六七八九十"), "保留最近尾部");

        // 替换末尾(优化换原文/双击空格):末尾匹配才替换,否则追加
        VoiceContextCache r = new VoiceContextCache();
        r.append("原文一句话");
        r.replaceTail("原文一句话", "优化后一句");
        check(r.text().equals("优化后一句"), "替换末尾原文");
        r.replaceTail("不存在", "新词");
        check(r.text().equals("优化后一句新词"), "不匹配时按追加");
        // 替换后裁剪同样守住 100 字
        r.append("尾".repeat(120));
        r.replaceTail("尾".repeat(120), "收");
        check(r.length() <= 100 && r.text().endsWith("收"), "替换后仍守上限");

        // 上下文组装:缓存优先在前,光标前/语音原文/上一上屏依次拼
        String ctx = VoiceContextCache.composeContext(c.text(),
                "光标前文本", "上句语音", "上一词");
        check(ctx.startsWith(c.text()), "缓存排在最前优先用");
        check(ctx.contains("光标前文本") && ctx.contains("上句语音")
                && ctx.contains("上一词"), "其余上下文保留");
        String noCache = VoiceContextCache.composeContext("",
                "光标前文本", null, "");
        check(noCache.equals("光标前文本"), "缓存空时退化为原光标前文本");

        // 源码接线:密码框不记/不读;提交处写缓存;日志不记内容
        String ime = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get(
                        "src/com/wulaxy/xueqingime/ImeService.java")),
                "UTF-8");
        check(ime.contains("voiceContextCache.append"), "上屏写缓存");
        check(ime.contains("VoiceContextCache.composeContext"), "热词用缓存");
        check(ime.contains("isPasswordField()") && ime.contains("password ? \"\""),
                "密码框不记不读");
        int logIdx = ime.indexOf("VoiceContextCache");
        check(logIdx >= 0 && !ime.contains("CrashLog.event(this, \"voice-asr\", voiceContext"),
                "日志不记上下文内容");
        System.out.println("VoiceContextCacheSelfTest OK");
    }
}
