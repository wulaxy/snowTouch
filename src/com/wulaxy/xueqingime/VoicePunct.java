package com.wulaxy.xueqingime;

import android.content.Context;
import com.k2fsa.sherpa.onnx.OfflinePunctuation;
import com.k2fsa.sherpa.onnx.OfflinePunctuationConfig;

/**
 * 本地标点:ct-transformer zh-en int8(sherpa-onnx OfflinePunctuation),
 * 模型随语音模型一起下载到私有目录(约 75.5MB)。没下好/加载失败/
 * 结果可疑一律原样返回,不崩、不挡识别。云端纠错仍走原文上屏后
 * 的四行优化区,这里只给原文加标点。
 */
public final class VoicePunct {
    private VoicePunct() {}

    private static OfflinePunctuation punct;
    private static long failedLen = -1; // 加载失败时的模型文件大小,换文件才重试
    private static volatile boolean loadFailed; // 模型在但加载/推理失败,提示用

    /** 不够 5 字的短词/短专名不加标点,免得给「雪青」「剪贴板」硬加句号。 */
    static final int MIN_PUNCT_CHARS = 5;

    /** 已带标点/太短/不像句子就不加,免得双标点或给搜索词加句号。 */
    public static boolean shouldPunctuate(String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.length() < MIN_PUNCT_CHARS) return false;
        int letters = 0;
        int nonSpace = 0;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == '\n' || ch == '\r') return false;
            if ("，。？！、：；,.?!;:".indexOf(ch) >= 0) return false;
            if (!Character.isWhitespace(ch)) nonSpace++;
            if (Character.isLetter(ch)) letters++; // 含汉字
        }
        // 数字/符号占大半(号码、公式)不加标点
        return letters > 0 && letters * 2 >= nonSpace;
    }

    /**
     * 采纳校验:标点模型只许加标点/空格/改英文大小写,不许改字。
     * 去标点空格后与原文不一致(不分大小写)就弃用,原样返回。
     */
    public static String accept(String original, String punctuated) {
        if (original == null || punctuated == null) return original;
        String out = punctuated.trim();
        if (out.isEmpty()) return original;
        if (out.length() > original.length() + original.length() / 2 + 4) {
            return original;
        }
        if (!strip(original).equalsIgnoreCase(strip(out))) return original;
        return out;
    }

    private static String strip(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isWhitespace(ch)) continue;
            if ("，。？！、：；,.?!;:\"'“”‘’（）()《》〈〉…—·~～".indexOf(ch) >= 0) {
                continue;
            }
            b.append(ch);
        }
        return b.toString();
    }

    /** 本地标点模型是否处于加载/推理失败状态,供界面明说降级原因。 */
    public static boolean loadFailed() {
        return loadFailed;
    }

    /** 后台预热:模型下好才加载,失败只记日志。 */
    public static synchronized void prewarm(Context ctx) {
        if (!Prefs.punctReady(ctx)) return;
        try {
            punct(ctx);
        } catch (Throwable e) {
            CrashLog.write(ctx, "voice-punct-prewarm", e);
            failedLen = Prefs.punctFile(ctx).length();
            loadFailed = true;
        }
    }

    private static OfflinePunctuation punct(Context ctx) {
        if (punct == null) {
            OfflinePunctuationConfig config = new OfflinePunctuationConfig();
            config.model.ctTransformer =
                    Prefs.punctFile(ctx).getAbsolutePath();
            config.model.numThreads = 2;
            config.model.provider = "cpu";
            config.model.debug = false;
            punct = new OfflinePunctuation(null, config);
            failedLen = -1;
            loadFailed = false;
        }
        return punct;
    }

    /** 给识别原文加标点。在后台线程调用;任何失败原样返回。 */
    public static synchronized String add(Context ctx, String text) {
        if (!shouldPunctuate(text) || !Prefs.punctReady(ctx)) return text;
        long len = Prefs.punctFile(ctx).length();
        if (punct == null && len == failedLen) return text;
        try {
            return accept(text, punct(ctx).addPunctuation(text.trim()));
        } catch (Throwable e) {
            CrashLog.write(ctx, "voice-punct", e);
            releaseLocked();
            failedLen = len;
            loadFailed = true;
            return text;
        }
    }

    public static synchronized void release() {
        releaseLocked();
        failedLen = -1;
        loadFailed = false;
    }

    private static void releaseLocked() {
        if (punct != null) {
            try {
                punct.release();
            } catch (Throwable ignored) {
            }
            punct = null;
        }
    }
}
