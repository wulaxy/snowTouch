package com.wulaxy.xueqingime;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 剪贴板同步状态文案:上次成功同步时间 + 待上传数量。纯函数可自测。 */
public final class ClipSyncStatus {
    private ClipSyncStatus() {}

    public static String timeText(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
                .format(new Date(ms));
    }

    /** timeText 为空表示还没有成功同步过。 */
    public static String summary(boolean configured, String lastSyncTime,
                                 int pending) {
        return summary(configured, lastSyncTime, pending, "");
    }

    /** 0.0.77:状态固定写明「自动同步已关闭，全部手动」,并可带跳过/失败原因。 */
    public static String summary(boolean configured, String lastSyncTime,
                                 int pending, String note) {
        int p = Math.max(0, pending);
        String head;
        if (!configured) {
            head = "未配置坚果云\n待上传 " + p + " 条";
        } else {
            String t = lastSyncTime == null ? "" : lastSyncTime.trim();
            if (t.isEmpty()) head = "尚未同步\n待上传 " + p + " 条";
            else head = "上次同步 " + t + "\n待上传 " + p + " 条";
        }
        String s = head + "\n自动同步已关闭，全部手动";
        String n = note == null ? "" : note.trim();
        if (!n.isEmpty()) s += "\n" + n;
        return s;
    }

    public static String summary(boolean configured, long lastSyncMs,
                                 int pending) {
        return summary(configured, timeText(lastSyncMs), pending);
    }

    public static String summary(boolean configured, long lastSyncMs,
                                 int pending, String note) {
        return summary(configured, timeText(lastSyncMs), pending, note);
    }
}
