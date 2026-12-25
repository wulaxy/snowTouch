package com.wulaxy.xueqingime;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.0.77 剪贴板同步策略(纯函数可自测):
 * - 自动同步彻底关闭,任何自动触发都不拉取/不上传,全部手动;
 * - 手动失败后记录原因与指数退避,额度/权限类(402/403/429/507)长停;
 * - 手动成功清零退避。
 */
public final class SyncPolicy {
    private SyncPolicy() {}

    /** 自动同步最小间隔(保留作状态/兼容);当前自动同步已整体关闭。 */
    public static final long AUTO_MIN_INTERVAL_MS = 30L * 60L * 1000L;
    public static final long DEBOUNCE_MS = 800L;
    public static final long RETRY_BASE_MS = 60L * 1000L;
    public static final long RETRY_MAX_MS = 30L * 60L * 1000L;
    /** 额度/权限类错误长时间停自动同步;全部手动下不会再自动重试。 */
    public static final long QUOTA_PAUSE_MS = 24L * 60L * 60L * 1000L;

    private static final Pattern HTTP_CODE =
            Pattern.compile("HTTP\\s+(\\d{3})");

    public static boolean quotaStatus(int status) {
        return status == 402 || status == 403 || status == 429 || status == 507;
    }

    public static int statusCode(String message) {
        if (message == null) return 0;
        Matcher m = HTTP_CODE.matcher(message);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    public static boolean isQuotaError(int status, String message) {
        return quotaStatus(status) || quotaStatus(statusCode(message));
    }

    /** 失败后距下次自动重试的等待;实际自动同步已关闭,仅状态与保护。 */
    public static long failureDelayMs(int failureCount, int status,
                                      String message) {
        if (isQuotaError(status, message)) return QUOTA_PAUSE_MS;
        int n = Math.max(1, failureCount);
        long delay = RETRY_BASE_MS;
        for (int i = 1; i < n && delay < RETRY_MAX_MS; i++) {
            delay *= 2;
        }
        return Math.min(delay, RETRY_MAX_MS);
    }

    public static boolean autoAllowed(long now, long nextAllowedAt) {
        return now >= nextAllowedAt;
    }

    public static String failureNote(int status, String message,
                                     long delayMs) {
        String msg = message == null || message.trim().isEmpty()
                ? "未知错误" : message.trim();
        if (isQuotaError(status, msg)) {
            return "同步失败(额度/权限受限,已暂停自动同步):" + msg;
        }
        long min = Math.max(1L, delayMs / 60000L);
        return "同步失败:" + msg + "(退避 " + min + " 分钟;全部手动,不会自动重试)";
    }

    public static String skipNote() {
        return "内容未变,已跳过上传";
    }

    public static String successNote(boolean skipped, int downImgs,
                                     int upImgs) {
        if (skipped) return skipNote();
        return "同步成功(下载图片 " + downImgs + " 张,上传图片 "
                + upImgs + " 张)";
    }

    public static boolean sameContent(String a, String b) {
        String ha = ClipboardData.contentHash(a);
        String hb = ClipboardData.contentHash(b);
        return !ha.isEmpty() && ha.equals(hb);
    }
}
