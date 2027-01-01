package com.wulaxy.xueqingime;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 日志:未捕获异常+关键阶段事件写私有目录 crash.log,设置页可查看/复制。
 * 事件只记阶段和长度/状态,不记识别文本等内容;语音按了没反应时
 * 看最后一条停在哪一步,就知道卡在哪。
 */
public final class CrashLog {
    private static boolean installed;

    private CrashLog() {}

    public static synchronized void install(Context ctx) {
        if (installed) return;
        installed = true;
        final Context app = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            try {
                write(app, thread.getName(), e);
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(thread, e);
        });
    }

    public static File file(Context ctx) {
        return new File(ctx.getFilesDir(), "crash.log");
    }

    public static void write(Context ctx, String where, Throwable e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        append(ctx, where, LogSanitizer.sanitize(sw.toString()));
    }

    /** 阶段事件(非异常):一行说清走到哪、关键状态是什么。 */
    public static void event(Context ctx, String where, String message) {
        append(ctx, where, LogSanitizer.sanitize(message) + "\n");
    }

    // 追加写+全程同步:旧版读-改-写,多线程同时写会互相覆盖丢条目,
    // 语音线程和主线程一起写时日志正好最需要、也最容易丢。
    private static synchronized void append(Context ctx, String where,
            String body) {
        try {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                    Locale.CHINA).format(new Date());
            String entry = "==== " + time + " [" + where + "] ====\n"
                    + body + "\n";
            File f = file(ctx);
            if (f.length() > 120000) {
                // 太长只留尾部,并对齐到条目头,不留半条
                String old = read(ctx);
                int cut = old.indexOf("==== ",
                        Math.max(0, old.length() - 60000));
                old = cut >= 0 ? old.substring(cut) : "";
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(old.getBytes(StandardCharsets.UTF_8));
                }
            }
            try (FileOutputStream out = new FileOutputStream(f, true)) {
                out.write(entry.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    public static String read(Context ctx) {
        try {
            File f = file(ctx);
            if (!f.exists()) return "";
            // read() 一次不保证读满,循环读完;旧版单次读会截断日志
            java.io.ByteArrayOutputStream buf =
                    new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            try (FileInputStream in = new FileInputStream(f)) {
                int n;
                while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            }
            return buf.toString(StandardCharsets.UTF_8.name());
        } catch (Throwable e) {
            return "";
        }
    }

    /** 最后 maxLines 行(设置页预览用,最新在最下面)。 */
    public static String tailLines(String log, int maxLines) {
        if (log == null || log.isEmpty()) return "";
        int lines = 0;
        for (int i = log.length() - 1; i >= 0; i--) {
            if (log.charAt(i) == '\n' && ++lines > maxLines) {
                return log.substring(i + 1);
            }
        }
        return log;
    }

    public static void clear(Context ctx) {
        try {
            file(ctx).delete();
        } catch (Throwable ignored) {
        }
    }
}
