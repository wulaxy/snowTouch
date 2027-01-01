import com.wulaxy.xueqingime.ClipSyncStatus;
import com.wulaxy.xueqingime.ClipboardData;
import com.wulaxy.xueqingime.SyncPolicy;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;

/**
 * 0.0.77 紧急修复自测:剪贴板同步全部手动(自动触发零上传)、
 * 规范化内容哈希跳过未变内容、失败指数退避/额度类长停、状态文案。
 */
public class SyncManualSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        ok(want == null ? got == null : want.equals(got),
                what + " got=" + got + " want=" + want);
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        // ---------- 规范化哈希:updated/根 device/synced 变化不影响 ----------
        ClipboardData.Entry e1 = new ClipboardData.Entry(
                "同步内容", 1000L, "deviceA", true, 2000L, true);
        ClipboardData.Entry e2 = new ClipboardData.Entry(
                "同步内容", 1000L, "deviceA", true, 2000L, false);
        String a = ClipboardData.toJson(Collections.singletonList(e1),
                "deviceA", null, null, null, true);
        String b = ClipboardData.toJson(Collections.singletonList(e2),
                "deviceB", null, null, null, true);
        String ha = ClipboardData.contentHash(a);
        String hb = ClipboardData.contentHash(b);
        ok(ha.length() == 64, "SHA-256 64 位十六进制");
        eq("updated/根 device/synced 变化哈希不变", ha, hb);
        ok(SyncPolicy.sameContent(a, b), "sameContent 忽略易变字段");

        ClipboardData.Entry changed = new ClipboardData.Entry(
                "同步内容变了", 1000L, "deviceA", true, 2000L, true);
        String c = ClipboardData.toJson(Collections.singletonList(changed),
                "deviceA", null, null, null, true);
        ok(!ha.equals(ClipboardData.contentHash(c)), "内容变化哈希变化");
        ok(!SyncPolicy.sameContent(a, c), "同文判断内容变了为 false");

        // 下载合并结果与云端一致:规范化哈希相同,可跳过回传
        String remote = ClipboardData.toJson(
                Collections.singletonList(new ClipboardData.Entry(
                        "同步内容", 1000L, "deviceA", true, 2000L, true)),
                "deviceA", null, null, null, true);
        String merged = ClipboardData.toJson(Collections.singletonList(e2),
                "deviceB", null, null, null, true);
        ok(SyncPolicy.sameContent(remote, merged),
                "下载合并结果与云端一致不再回传");

        // ---------- 失败退避:指数增长封顶,额度类长停 ----------
        long d1 = SyncPolicy.failureDelayMs(1, 500, "HTTP 500");
        long d2 = SyncPolicy.failureDelayMs(2, 500, "HTTP 500");
        long d3 = SyncPolicy.failureDelayMs(3, 500, "HTTP 500");
        long dBig = SyncPolicy.failureDelayMs(20, 500, "HTTP 500");
        eq("首次退避 1 分钟", d1, 60_000L);
        eq("二次退避 2 分钟", d2, 120_000L);
        eq("三次退避 4 分钟", d3, 240_000L);
        eq("退避上限 30 分钟", dBig, 30L * 60L * 1000L);
        for (int st : new int[]{402, 403, 429, 507}) {
            ok(SyncPolicy.quotaStatus(st), "额度/权限码 " + st);
            eq("额度码长停 " + st,
                    SyncPolicy.failureDelayMs(1, st, "HTTP " + st),
                    SyncPolicy.QUOTA_PAUSE_MS);
            ok(SyncPolicy.isQuotaError(st, "x"), "isQuotaError " + st);
        }
        ok(!SyncPolicy.quotaStatus(500), "500 不算额度受限");
        eq("从文案解析 HTTP 状态", SyncPolicy.statusCode("上传失败 HTTP 507"),
                507);
        ok(SyncPolicy.failureNote(507, "HTTP 507", SyncPolicy.QUOTA_PAUSE_MS)
                        .contains("额度/权限受限")
                && SyncPolicy.failureNote(507, "HTTP 507",
                        SyncPolicy.QUOTA_PAUSE_MS).contains("自动同步"),
                "额度失败原因状态可读");
        ok(SyncPolicy.failureNote(0, "timeout", d2).contains("退避 2 分钟")
                && SyncPolicy.failureNote(0, "timeout", d2)
                        .contains("不会自动重试"),
                "普通失败退避状态可读");
        ok(SyncPolicy.successNote(true, 0, 0).contains("内容未变")
                && SyncPolicy.successNote(true, 0, 0).contains("跳过上传"),
                "跳过上传原因可读");

        // ---------- 状态文案:上次时间 + 待上传 + 全部手动 + 原因 ----------
        String summary = ClipSyncStatus.summary(true, 1700000000000L, 2,
                SyncPolicy.skipNote());
        ok(summary.contains("上次同步 "), "显示上次同步时间");
        ok(summary.contains("待上传 2 条"), "显示待上传数量");
        ok(summary.contains("自动同步已关闭，全部手动"), "状态写明全部手动");
        ok(summary.contains("内容未变") && summary.contains("跳过上传"),
                "显示跳过原因");
        String failSummary = ClipSyncStatus.summary(true, 1700000000000L, 2,
                "同步失败:HTTP 507");
        ok(failSummary.contains("同步失败:HTTP 507"), "显示失败原因");
        ok(ClipSyncStatus.summary(false, "", 0,
                        SyncPolicy.skipNote())
                        .contains("自动同步已关闭，全部手动"),
                "未配置时也写明全部手动");

        // ---------- 接线:自动触发路径不产生上传 ----------
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        ok(!ime.contains("pullIfStale") && !ime.contains("syncCloudSoon")
                        && !ime.contains("Prefs.setAutoSync"),
                "键盘打开/复制/移出/删除路径不再自动触发同步");
        int pullCalls = ime.split("sync\\.pull\\(", -1).length - 1;
        eq("ImeService 仅手动同步面板与上传后手动同步两处 pull",
                pullCalls, 2);
        ok(ime.contains("正在手动同步\"")
                        && ime.contains("manualSyncAfterUpload(")
                        && ime.contains("sync.pull(syncMsg ->")
                        && !ime.contains("sync.pull(null)"),
                "单条/多选手动上传走显式手动 pull 回调并反馈结果");
        ok(ime.contains("ClipSyncStatus.summary(configured,")
                        && ime.contains("Prefs.clipSyncNote(this)"),
                "四宫格同步状态显示跳过/失败原因");

        String sync = src("src/com/wulaxy/xueqingime/SyncManager.java");
        ok(!sync.contains("Prefs.autoSync") && !sync.contains("pendingSync"),
                "SyncManager 无自动同步/定时重试触发");
        ok(sync.contains("ClipboardData.contentHash(payload)")
                        && sync.contains("ClipboardData.contentHash(remote)")
                        && sync.contains("Prefs.clipLastHash(ctx)"),
                "上传前比较规范化哈希与上次哈希/远端哈希");
        int uploadPos = sync.indexOf("dav.uploadFile(WebDavClient.FILE");
        int guardPos = sync.indexOf("if (!skippedUpload)");
        ok(uploadPos > 0 && guardPos > 0 && guardPos < uploadPos,
                "clipboard.json 的 PUT 被未变跳过保护包住");
        ok(sync.contains("SyncPolicy.failureDelayMs")
                        && sync.contains("SyncPolicy.failureNote"),
                "失败记录退避与原因");
        ok(sync.contains("Prefs.setClipLastHash(ctx, payloadHash)"),
                "成功后记录上传哈希");

        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        ok(prefs.contains("public static boolean autoSync(Context c) { return false; }"),
                "自动同步恒关");
        ok(prefs.contains("\"clip_last_hash\"")
                        && prefs.contains("\"clip_sync_note\"")
                        && prefs.contains("\"clip_next_auto_at\"")
                        && prefs.contains("\"clip_fail_count\""),
                "哈希/状态原因/退避字段持久化");

        String settings = src("src/com/wulaxy/xueqingime/SettingsActivity.java");
        ok(!settings.contains("Prefs.setAutoSync")
                        && settings.contains("自动同步已关闭，全部手动"),
                "设置页去掉自动同步开关并写明全部手动");
        ok(settings.contains("Prefs.clipSyncNote(this)"),
                "设置页状态显示跳过/失败原因");

        String status = src("src/com/wulaxy/xueqingime/ClipSyncStatus.java");
        ok(status.contains("自动同步已关闭，全部手动"),
                "状态纯函数统一输出全部手动");

        String logic = src("docs/LOGIC.md");
        ok(logic.contains("剪贴板云端同步全部手动")
                        && logic.contains("内容哈希") && logic.contains("退避"),
                "LOGIC.md 已按现行全部手动+哈希+退避记录");

        String gradle = src("build.gradle");
        ok(gradle.contains("versionCode 79")
                        && gradle.contains("versionName '0.0.79'"),
                "版本 0.0.79");

        System.out.println("SyncManualSelfTest OK " + checks + " 项");
    }
}
