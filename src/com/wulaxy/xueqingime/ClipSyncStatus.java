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
        int p = Math.max(0, pending);
        if (!configured) return "未配置坚果云\n待上传 " + p + " 条";
        String t = lastSyncTime == null ? "" : lastSyncTime.trim();
        if (t.isEmpty()) return "尚未同步\n待上传 " + p + " 条";
        return "上次同步 " + t + "\n待上传 " + p + " 条";
    }

    public static String summary(boolean configured, long lastSyncMs,
                                 int pending) {
        return summary(configured, timeText(lastSyncMs), pending);
    }
}
