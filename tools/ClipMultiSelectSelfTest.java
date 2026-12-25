import com.wulaxy.xueqingime.ClipSelection;
import com.wulaxy.xueqingime.ClipSyncStatus;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 0.0.76 剪贴板多选/批量删除/同步状态/备份上传范围自测。
 * 纯逻辑跑 ClipSelection 与 ClipSyncStatus;接线用源码断言。
 */
public class ClipMultiSelectSelfTest {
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
        // ---------- 多选批量删除计划 ----------
        ok(!ClipSelection.canDelete(0), "空选禁用删除");
        ok(ClipSelection.canDelete(1), "选 1 条可删");

        ClipSelection.Target localOnly =
                new ClipSelection.Target("纯本地", true, true, false);
        ClipSelection.Target cloudOnly =
                new ClipSelection.Target("纯云端", true, false, true);
        ClipSelection.Target both =
                new ClipSelection.Target("本地+云端", true, true, true);
        ClipSelection.Target imgBoth =
                new ClipSelection.Target("img:abc", false, true, true);
        ClipSelection.Plan plan = ClipSelection.plan(
                Arrays.asList(localOnly, cloudOnly, both, imgBoth));

        eq("总条数", plan.total(), 4);
        eq("含云端条数=纯云端+双副本", plan.cloudCount(), 3);
        eq("写墓碑条数=纯云端", plan.tombstoneCount(), 1);
        eq("纯本地直接删", plan.deleteLocal.size(), 1);
        eq("纯云端写墓碑", plan.deleteCloud.size(), 1);
        eq("本地+云端只删本地", plan.removeLocalOnly.size(), 2);

        String title = ClipSelection.confirmTitle(plan);
        ok(title.contains("4") && title.contains("?"), "确认标题写清条数");
        String msg = ClipSelection.confirmMessage(plan);
        ok(msg.contains("4 条") && msg.contains("云端 3 条"),
                "确认文案写清总数和含云端数");
        ok(msg.contains("本地+云端") && msg.contains("只删本地副本")
                        && msg.contains("不写墓碑"),
                "确认文案分分支说明双副本删除");
        ok(msg.contains("纯云端") && msg.contains("写墓碑")
                        && msg.contains("移出云端"), "确认文案说明纯云端删除");
        ok(msg.contains("纯本地") && msg.contains("不写墓碑"),
                "确认文案说明纯本地删除");
        String result = ClipSelection.resultMessage(plan);
        ok(result.contains("4 条") && result.contains("云端 3 条")
                        && result.contains("移出云端 1 条")
                        && result.contains("仅删本地副本 2 条")
                        && result.contains("纯本地 1 条"),
                "结果文案按分支写清条数");
        eq("空计划结果", ClipSelection.resultMessage(
                ClipSelection.plan(Collections.emptyList())),
                "未删除任何条目");
        eq("空计划确认", ClipSelection.confirmMessage(null), "没有选中条目。");

        // 只有双副本:不写墓碑、不推同步
        ClipSelection.Plan bothOnly = ClipSelection.plan(
                Collections.singletonList(both));
        eq("双副本墓碑 0", bothOnly.tombstoneCount(), 0);
        eq("双副本含云端 1", bothOnly.cloudCount(), 1);
        ok(ClipSelection.confirmMessage(bothOnly).contains("云端 1 条"),
                "仅双副本仍写含云端数");

        // ---------- 同步状态文案 ----------
        String time = ClipSyncStatus.timeText(0L);
        eq("未同步时间为空", time, "");
        String formatted = ClipSyncStatus.timeText(1700000000000L);
        ok(formatted.matches("\\d{2}-\\d{2} \\d{2}:\\d{2}"),
                "同步时间格式 MM-dd HH:mm got=" + formatted);
        String manual = "\n自动同步已关闭，全部手动";
        eq("已配置有上次同步",
                ClipSyncStatus.summary(true, formatted, 2),
                "上次同步 " + formatted + "\n待上传 2 条" + manual);
        eq("已配置未同步过",
                ClipSyncStatus.summary(true, "", 0),
                "尚未同步\n待上传 0 条" + manual);
        eq("未配置",
                ClipSyncStatus.summary(false, formatted, -3),
                "未配置坚果云\n待上传 0 条" + manual);
        eq("ms 重载",
                ClipSyncStatus.summary(true, 1700000000000L, 1),
                "上次同步 " + formatted + "\n待上传 1 条" + manual);
        eq("带跳过/失败原因",
                ClipSyncStatus.summary(true, formatted, 1, "内容未变,已跳过上传"),
                "上次同步 " + formatted + "\n待上传 1 条" + manual
                        + "\n内容未变,已跳过上传");

        // ---------- 接线断言 ----------
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        ok(ime.contains("card.setOnLongClickListener")
                        && ime.contains("enterClipSelect(item);")
                        && ime.contains("toggleClipSelected(item);"),
                "长按进入多选,点卡片切换勾选");
        ok(ime.contains("refreshClipSelectChrome()")
                        && ime.contains("已选 \" + n + \" 条\"")
                        && ime.contains("ClipSelection.canDelete(n)")
                        && ime.contains("setEnabled(canDelete)"),
                "顶部显示已选数量且空选禁用删除");
        ok(ime.contains("toggleSelectAllClips()")
                        && ime.contains("全选") && ime.contains("取消全选"),
                "多选支持全选/取消全选");
        ok(ime.contains("ClipSelection.plan(targets)")
                        && ime.contains("ClipSelection.confirmMessage(plan)")
                        && ime.contains("ClipSelection.resultMessage(plan)"),
                "批量删除走统一计划/确认/结果文案");
        ok(ime.contains("confirmDeleteSelectedClips()")
                        && ime.contains("applyBatchDelete(plan)")
                        && ime.contains("removeLocalOnly")
                        && ime.contains("deleteCloud")
                        && ime.contains("deleteLocal"),
                "批量删除逐条按 local/cloud 分支执行");
        ok(ime.contains("openSelectedActions()")
                        && ime.contains("showClipActions(item, pinned)")
                        && ime.contains("单条操作")
                        && ime.contains("上传到坚果云(仅此条)"),
                "只选 1 条保留单条操作入口与手动上传");
        ok(ime.contains("ClipSyncStatus.summary(configured,")
                        && ime.contains("Prefs.clipLastSync(this)")
                        && ime.contains("ClipboardData.pendingCount"),
                "四宫格同步状态显示上次同步时间和待上传数");
        ok(ime.contains("clearClipSelectState()")
                        && ime.contains("exitClipSelect()")
                        && ime.contains("退出多选"),
                "退出多选/关面板清理多选状态");

        String sync = src("src/com/wulaxy/xueqingime/SyncManager.java");
        ok(sync.contains("Prefs.setClipLastSync(ctx, syncedAt)"),
                "同步成功后记录上次同步时间");
        ok(sync.indexOf("dav.uploadFile(WebDavClient.FILE") >= 0
                        && sync.indexOf("Prefs.setClipLastSync(ctx, syncedAt)")
                        > sync.indexOf("dav.uploadFile(WebDavClient.FILE"),
                "推送成功后才写上次同步时间");
        ok(sync.contains("if (!e.cloud) continue;"),
                "日常同步只处理云端图片");
        ok(!sync.contains("本地图也传"), "注释不再说本地图上传");

        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        ok(prefs.contains("\"clip_last_sync\"")
                        && prefs.contains("setClipLastSync"),
                "上次同步时间持久化到本机 Prefs");
        ok(prefs.contains("// 图片文件本体不进 JSON:坚果云备份只另传 cloud=true"),
                "Prefs 注释与备份只传云端图片一致");

        String settings =
                src("src/com/wulaxy/xueqingime/SettingsActivity.java");
        ok(settings.contains("导出备份文件到本机")
                        && settings.contains("从备份文件恢复")
                        && settings.contains("上传完全体备份到坚果云")
                        && settings.contains("从坚果云备份恢复")
                        && settings.contains("同步剪贴板与坚果云"),
                "设置页三类入口文案写清动作和去向");
        ok(settings.indexOf("if (!e.cloud) {")
                        < settings.indexOf("readBytesForBackup(this, e)")
                        && settings.contains("纯本地图片 \" + skipped"),
                "完全体备份只上传 cloud=true 图片,跳过并汇报本地图");
        ok(settings.contains("ClipSyncStatus.summary(Prefs.webdavConfigured(this),")
                        && settings.contains("Prefs.clipLastSync(this)")
                        && settings.contains("ClipboardData.pendingCount"),
                "设置页同步状态显示上次同步时间和待上传数");

        String gradle = src("build.gradle");
        ok(gradle.contains("versionCode 77")
                        && gradle.contains("versionName '0.0.77'"),
                "版本升到 0.0.77");

        System.out.println("ClipMultiSelectSelfTest OK " + checks + " 项");
    }
}
