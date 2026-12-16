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

/** 崩溃日志: 未捕获异常写私有目录 crash.log, 设置页可查看/复制。 */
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
        try {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
                    .format(new Date());
            String entry = "==== " + time + " [" + where + "] ====\n" + sw + "\n";
            File f = file(ctx);
            String old = read(ctx);
            if (old.length() > 60000) old = old.substring(old.length() - 60000);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write((old + entry).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    public static String read(Context ctx) {
        try {
            File f = file(ctx);
            if (!f.exists()) return "";
            byte[] buf = new byte[(int) Math.min(f.length(), 200000)];
            try (FileInputStream in = new FileInputStream(f)) {
                int n = in.read(buf);
                return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8) : "";
            }
        } catch (Throwable e) {
            return "";
        }
    }

    public static void clear(Context ctx) {
        try {
            file(ctx).delete();
        } catch (Throwable ignored) {
        }
    }
}
