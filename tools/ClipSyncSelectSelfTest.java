import com.wulaxy.xueqingime.ClipPrivacy;
import com.wulaxy.xueqingime.ClipSyncSelection;
import com.wulaxy.xueqingime.ClipboardData;
import com.wulaxy.xueqingime.SyncPolicy;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 剪贴板手动同步可勾选自测:
 * - 所选计划分类(可上传/已在云端/图片超 5MB/可移出云端/不在云端)与文案;
 * - 只标记勾选条目上云,未勾选本地不出门;内容哈希未变跳过;
 * - 移出所选云端写待同步墓碑、本地保留、等手动同步;
 * - 无自动触发、失败退避不自动重试、密码框/敏感门控不变;
 * - UI 与文档接线断言。
 */
public class ClipSyncSelectSelfTest {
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
        // ---------- 选择集合分类 ----------
        ClipSyncSelection.Target localText = new ClipSyncSelection.Target(
                "纯本地文字", true, true, false, false, 0);
        ClipSyncSelection.Target localImg = new ClipSyncSelection.Target(
                "img:small", false, true, false, true, 1024);
        ClipSyncSelection.Target bigImg = new ClipSyncSelection.Target(
                "img:big", false, true, false, true,
                ClipboardData.IMAGE_CLOUD_MAX_BYTES + 1);
        ClipSyncSelection.Target bothText = new ClipSyncSelection.Target(
                "本地+云端", true, true, true, false, 0);
        ClipSyncSelection.Target cloudOnly = new ClipSyncSelection.Target(
                "纯云端文字", true, false, true, false, 0);
        ClipSyncSelection.Target cloudImg = new ClipSyncSelection.Target(
                "img:cloud", false, false, true, true, 2048);

        ClipSyncSelection.Plan plan = ClipSyncSelection.plan(Arrays.asList(
                localText, localImg, bigImg, bothText, cloudOnly, cloudImg));
        eq("已选总数", plan.total(), 6);
        eq("可上传=纯本地文字+小图", plan.uploadCount(), 2);
        eq("可移出云端=带云端标志 3 条", plan.removeCount(), 3);
        eq("上传跳过=已在云端 3 + 超 5MB 1", plan.skipUploadCount(), 4);
        eq("已在云端 3 条", plan.alreadyCloud.size(), 3);
        eq("图片超过 5MB 1 条", plan.tooBigImage.size(), 1);
        eq("移出跳过不在云端 3 条", plan.skipRemoveCount(), 3);
        ok(ClipSyncSelection.canUpload(plan), "有计划可上传");
        ok(ClipSyncSelection.canRemove(plan), "有计划可移出云端");
        ok(plan.upload.contains(localText) && plan.upload.contains(localImg),
                "纯本地文字和小图可上传");
        ok(!plan.upload.contains(bigImg), "超 5MB 图片不上传");
        ok(!plan.upload.contains(bothText) && !plan.upload.contains(cloudOnly),
                "已在云端条目不重复上传");
        ok(plan.removeCloud.contains(bothText)
                        && plan.removeCloud.contains(cloudOnly)
                        && plan.removeCloud.contains(cloudImg),
                "所有 cloud=true 条目可移出云端");
        ok(!plan.removeCloud.contains(localText)
                        && !plan.removeCloud.contains(bigImg),
                "不在云端条目不移出");

        // ---------- 文案:确认/动作标签/成功失败跳过原因 ----------
        eq("浮层标题", ClipSyncSelection.title(plan), "同步所选 6 条");
        String summary = ClipSyncSelection.summaryMessage(plan);
        ok(summary.contains("已选 6 条") && summary.contains("可上传 2 条")
                        && summary.contains("跳过上传")
                        && summary.contains("已在云端 3 条")
                        && summary.contains("图片超过 5MB 1 条")
                        && summary.contains("可移出云端 3 条")
                        && summary.contains("跳过不在云端 3 条")
                        && summary.contains("未勾选条目状态不变"),
                "确认浮层写清可上传/可移出与跳过原因: " + summary);
        eq("上传动作标签",
                ClipSyncSelection.uploadActionLabel(plan),
                "上传所选到云端 (2 条)");
        eq("移出动作标签",
                ClipSyncSelection.removeActionLabel(plan),
                "移出所选云端 (3 条)");

        String upStart = ClipSyncSelection.uploadStartMessage(plan);
        ok(upStart.contains("已标记上传到云端 2 条(本地保留)")
                        && upStart.contains("跳过")
                        && upStart.contains("已在云端 3 条")
                        && upStart.contains("图片超过 5MB 1 条"),
                "上传开始反馈写清标记数与跳过原因: " + upStart);
        String upOk = ClipSyncSelection.uploadResultMessage(plan,
                "同步成功:云端文字 2 条、图片 1 张");
        ok(upOk.contains("已标记上传到云端 2 条")
                        && upOk.contains("同步成功:云端文字 2 条、图片 1 张"),
                "上传成功结果明确反馈");
        String upSkip = ClipSyncSelection.uploadResultMessage(plan,
                "同步完成:内容未变,已跳过上传");
        ok(upSkip.contains("内容未变") && upSkip.contains("已跳过上传"),
                "上传跳过哈希原因明确反馈");
        String upFail = ClipSyncSelection.uploadResultMessage(plan,
                "同步失败:HTTP 507");
        ok(upFail.contains("同步失败:HTTP 507"), "上传失败原因明确反馈");
        String upNoAccount = ClipSyncSelection.uploadResultMessage(plan,
                ClipSyncSelection.UNCONFIGURED_NOTE);
        ok(upNoAccount.contains("还没填坚果云账号"), "未配置明确反馈");

        String rmOk = ClipSyncSelection.removeResultMessage(plan, true);
        ok(rmOk.contains("已移出云端 3 条")
                        && rmOk.contains("只留本地并写墓碑")
                        && rmOk.contains("跳过不在云端 3 条")
                        && rmOk.contains("等下次手动同步推送删除"),
                "移出云端结果明确反馈待手动同步: " + rmOk);
        String rmNoAccount = ClipSyncSelection.removeResultMessage(plan, false);
        ok(rmNoAccount.contains("还没填坚果云账号"), "移出未配置明确反馈");

        // 无可用项:动作标签/结果不静默,说明跳过原因
        ClipSyncSelection.Plan onlyCloud = ClipSyncSelection.plan(
                Arrays.asList(bothText, cloudOnly));
        ok(!ClipSyncSelection.canUpload(onlyCloud), "只有云端条目时不可上传");
        ok(ClipSyncSelection.canRemove(onlyCloud), "只有云端条目时可移出");
        eq("无上传项动作标签",
                ClipSyncSelection.uploadActionLabel(onlyCloud),
                "上传所选到云端(无可上传条目)");
        String noUpload = ClipSyncSelection.uploadStartMessage(onlyCloud);
        ok(noUpload.contains("未上传任何条目")
                        && noUpload.contains("已在云端 2 条"),
                "无可上传项写明跳过原因: " + noUpload);

        ClipSyncSelection.Plan onlyLocal = ClipSyncSelection.plan(
                Arrays.asList(localText, bigImg));
        ok(ClipSyncSelection.canUpload(onlyLocal), "纯本地可上传");
        ok(!ClipSyncSelection.canRemove(onlyLocal), "纯本地不可移出云端");
        eq("无移出项动作标签",
                ClipSyncSelection.removeActionLabel(onlyLocal),
                "移出所选云端(无云端条目)");
        ok(ClipSyncSelection.removeResultMessage(onlyLocal, true)
                        .contains("未移出任何云端条目"),
                "无可移出项写明原因");
        ClipSyncSelection.Plan empty = ClipSyncSelection.plan(
                Collections.emptyList());
        eq("空选总数", empty.total(), 0);
        ok(!ClipSyncSelection.canUpload(empty)
                        && !ClipSyncSelection.canRemove(empty),
                "空选两动作都不可用");
        eq("空选确认", ClipSyncSelection.summaryMessage(empty), "没有选中条目。");

        // ---------- 只标记勾选条目上云:未勾选本地不出门 ----------
        long now = 5000L;
        ClipboardData.Entry selLocal = new ClipboardData.Entry(
                "选中的本地", 1000L, "A");
        ClipboardData.Entry otherLocal = new ClipboardData.Entry(
                "没勾选的本地", 2000L, "A");
        ClipboardData.Entry selCloud = new ClipboardData.Entry(
                "已在上云的", 3000L, "A", true, 3000L, true);
        ClipboardData.Entry otherCloud = new ClipboardData.Entry(
                "没勾选的云端", 4000L, "A", true, 4000L, true);
        ClipboardData.ImageEntry smallImg = new ClipboardData.ImageEntry(
                "a".repeat(64), "image/png", 1000L, "A", false, 100, 100, 1024);
        ClipboardData.ImageEntry bigImgE = new ClipboardData.ImageEntry(
                "b".repeat(64), "image/png", 1000L, "A", false, 100, 100,
                ClipboardData.IMAGE_CLOUD_MAX_BYTES + 1);
        ClipSyncSelection.Plan p2 = ClipSyncSelection.plan(Arrays.asList(
                new ClipSyncSelection.Target(selLocal.text, true,
                        selLocal.local, selLocal.cloud, false, 0),
                new ClipSyncSelection.Target(selCloud.text, true,
                        selCloud.local, selCloud.cloud, false, 0),
                new ClipSyncSelection.Target(smallImg.pinKey(), false,
                        smallImg.local, smallImg.cloud, true, smallImg.bytes),
                new ClipSyncSelection.Target(bigImgE.pinKey(), false,
                        bigImgE.local, bigImgE.cloud, true, bigImgE.bytes)));
        eq("p2 可上传 2 条", p2.uploadCount(), 2);
        Set<String> uploadKeys = new HashSet<>();
        for (ClipSyncSelection.Target t : p2.upload) uploadKeys.add(t.key);
        List<ClipboardData.Entry> afterText = new ArrayList<>();
        for (ClipboardData.Entry e : Arrays.asList(
                selLocal, otherLocal, selCloud, otherCloud)) {
            afterText.add(uploadKeys.contains(e.text)
                    ? e.withCloud(true, now) : e);
        }
        List<ClipboardData.ImageEntry> afterImg = new ArrayList<>();
        for (ClipboardData.ImageEntry e : Arrays.asList(smallImg, bigImgE)) {
            afterImg.add(uploadKeys.contains(e.pinKey())
                    ? e.withCloud(true, now) : e);
        }
        ClipboardData.Entry upSel = afterText.get(0);
        ok(upSel.local && upSel.cloud && !upSel.synced,
                "选中本地标记上云,本地保留,待推远端");
        eq("选中本地 cloudTs 刷新", upSel.cloudTs, now);
        ok(!afterText.get(1).cloud && afterText.get(1).local,
                "未勾选本地保持纯本地");
        ok(afterText.get(2).cloud, "已上云选中条目保持云端");
        ok(afterText.get(3).cloud, "未勾选云端条目状态不变");
        ok(afterImg.get(0).cloud && afterImg.get(0).local,
                "勾选小图手动上云");
        ok(!afterImg.get(1).cloud && afterImg.get(1).local,
                "超 5MB 图片保持本地不上云");

        String syncJson = ClipboardData.toJson(afterText, "A", null,
                afterImg, Collections.emptyList(), true);
        ok(syncJson.contains("选中的本地"), "syncOnly 含勾选上云文字");
        ok(!syncJson.contains("没勾选的本地"), "未勾选本地文字不出门");
        ok(!syncJson.contains(bigImgE.id), "超 5MB 图片不上云不出门");
        ok(!syncJson.contains("\"local\""), "同步 JSON 协议不变,不写 local");
        ok(syncJson.contains("没勾选的云端"), "既有云端条目仍随整份协议合并");

        // ---------- 跳过哈希与待上传计数 ----------
        String remoteSame = ClipboardData.toJson(afterText, "B", null,
                afterImg, Collections.emptyList(), true);
        ok(SyncPolicy.sameContent(syncJson, remoteSame),
                "上传后内容与远端一致时规范化哈希相同,跳过 PUT");
        ok(SyncPolicy.skipNote().contains("内容未变")
                        && SyncPolicy.skipNote().contains("跳过上传"),
                "跳过原因可读");
        String remoteDiff = ClipboardData.toJson(
                Collections.singletonList(selCloud), "B", null, null, null, true);
        ok(!SyncPolicy.sameContent(syncJson, remoteDiff),
                "新增勾选条目后哈希变化,不会误跳过");
        int pending = ClipboardData.pendingCount(afterText, afterImg,
                Collections.emptyList());
        eq("待上传=勾选上云的 2 条", pending, 2);

        // 失败退避不自动重试(全部手动)
        long delay = SyncPolicy.failureDelayMs(2, 500, "HTTP 500");
        ok(delay == 120_000L, "普通失败指数退避");
        ok(SyncPolicy.failureNote(500, "HTTP 500", delay)
                        .contains("不会自动重试"),
                "失败文案写明不自动重试");
        ok(SyncPolicy.failureDelayMs(1, 429, "HTTP 429")
                        == SyncPolicy.QUOTA_PAUSE_MS,
                "额度受限长停");

        // ---------- 移出所选云端:写待同步墓碑、本地保留、等手动同步 ----------
        ClipboardData.Tombstone selTomb = new ClipboardData.Tombstone(
                selCloud.text, now, false);
        ClipboardData.Entry selMoved = selCloud.withCloud(false, now);
        ok(selMoved.local && !selMoved.cloud, "移出云端后本地副本保留");
        ok(!selTomb.synced, "移出写待同步墓碑");
        List<ClipboardData.Entry> afterMove = ClipboardData.mergeWithTombstones(
                Arrays.asList(selMoved, otherLocal, otherCloud),
                Arrays.asList(selCloud, otherCloud),
                Collections.singletonList(selTomb), 50);
        int cloudSel = 0, cloudOther = 0, localSel = 0;
        for (ClipboardData.Entry e : afterMove) {
            if (e.text.equals(selCloud.text)) {
                if (e.cloud) cloudSel++;
                if (e.local) localSel++;
            }
            if (e.text.equals(otherCloud.text) && e.cloud) cloudOther++;
        }
        eq("移出云端后云端消失", cloudSel, 0);
        eq("移出云端后本地保留", localSel, 1);
        eq("未勾选云端条目不受影响", cloudOther, 1);
        eq("待推墓碑计入待上传",
                ClipboardData.pendingCount(Collections.emptyList(),
                        Collections.emptyList(),
                        Collections.singletonList(selTomb)), 1);
        ClipboardData.Tombstone imgTomb = new ClipboardData.Tombstone(
                "img:" + smallImg.fileName(), now, false);
        ok(imgTomb.key.startsWith("img:"), "图片墓碑 key 为 img:<id>.<ext>");
        List<ClipboardData.ImageEntry> imgAfterMove =
                ClipboardData.mergeImagesWithTombstones(
                        Collections.singletonList(smallImg.withCloud(false, now)),
                        Collections.singletonList(smallImg.withCloud(true, 4000)),
                        Collections.singletonList(imgTomb));
        eq("图片移出云端后本地保留", imgAfterMove.size(), 1);
        ok(imgAfterMove.get(0).local && !imgAfterMove.get(0).cloud,
                "图片移出云端后只剩本地");

        // ---------- 密码框/敏感内容门控不变 ----------
        ok(!ClipPrivacy.shouldCapture(true, false),
                "敏感标记剪贴板不捕获");
        ok(!ClipPrivacy.shouldCapture(false, true),
                "密码框不捕获");
        ok(ClipPrivacy.shouldCapture(false, false),
                "普通输入框正常捕获");
        ok(!ClipPrivacy.showHistory(true),
                "密码框不展示历史列表");
        ok(ClipPrivacy.panelNotice(true).contains("不记录密码/验证码"),
                "密码框明确提示");
        ok(ClipPrivacy.systemPasteAllowed(true),
                "密码框保留粘贴系统剪贴板能力");

        // ---------- 接线断言:手动、无自动触发、反馈不静默 ----------
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        ok(ime.contains("clipSelectTextButton(\"同步所选\"")
                        && ime.contains("openSelectedSyncActions()"),
                "多选第二行新增同步所选按钮");
        ok(ime.contains("ClipSyncSelection.plan(")
                        && ime.contains("selectedSyncPlan()")
                        && ime.contains("ClipSyncSelection.canUpload(plan)")
                        && ime.contains("ClipSyncSelection.canRemove(plan)"),
                "多选同步走 ClipSyncSelection 计划");
        ok(ime.contains("ClipSyncSelection.title(plan)")
                        && ime.contains("ClipSyncSelection.summaryMessage(plan)")
                        && ime.contains("ClipSyncSelection.uploadActionLabel(plan)")
                        && ime.contains("ClipSyncSelection.removeActionLabel(plan)"),
                "同步所选浮层写清动作与跳过原因");
        ok(ime.contains("uploadSelectedToCloud(plan)")
                        && ime.contains("removeSelectedFromCloud(plan)")
                        && ime.contains("upload.setEnabled(canUpload)")
                        && ime.contains("remove.setEnabled(canRemove)"),
                "上传所选/移出所选云端入口与禁用态");
        ok(ime.contains("if (clipSelected.isEmpty() || isPasswordField()) return;"),
                "同步所选入口受密码框门控");
        ok(ime.contains("ClipPrivacy.showHistory(isPasswordField())")
                        && ime.contains("clearClipSelectState();"),
                "密码框清空多选并隐藏历史");
        ok(ime.contains("ClipSyncSelection.uploadResultMessage(plan, syncMsg)")
                        && ime.contains("ClipSyncSelection.removeResultMessage(")
                        && ime.contains("notifyClipSync("),
                "上传/移出结果明确反馈,不静默");
        ok(ime.contains("new ClipboardData.Tombstone(x.text, now, false)")
                        && ime.contains("new ClipboardData.Tombstone(")
                        && ime.contains("\"img:\" + x.fileName(), now, false")
                        && ime.contains("withCloud(false, now)"),
                "批量移出所选云端写待同步墓碑并降回本地");
        ok(ime.contains("manualSyncAfterUpload(")
                        && ime.contains("sync.pull(syncMsg ->")
                        && !ime.contains("sync.pull(null)"),
                "单条/多选上传走显式手动同步回调反馈");
        ok(ime.contains("msg = msg + \";\" + note;")
                        && ime.contains("Prefs.clipSyncNote(this)"),
                "手动同步失败反馈保留退避/不自动重试说明");
        int pullCalls = ime.split("sync\\.pull\\(", -1).length - 1;
        eq("ImeService 仅手动同步面板与上传后手动同步两处 pull", pullCalls, 2);
        ok(ime.contains("长按剪贴板卡片进入多选，点「同步所选」只处理勾选条目"),
                "同步面板提示勾选同步入口");
        ok(!ime.contains("pullIfStale") && !ime.contains("syncCloudSoon"),
                "无自动拉取/自动上传触发");

        String sync = src("src/com/wulaxy/xueqingime/SyncManager.java");
        ok(sync.contains("ClipboardData.contentHash(payload)")
                        && sync.contains("ClipboardData.contentHash(remote)")
                        && sync.contains("Prefs.clipLastHash(ctx)")
                        && sync.contains("if (!skippedUpload)"),
                "上传前内容哈希未变跳过保护保留");
        ok(sync.contains("SyncPolicy.failureDelayMs")
                        && sync.contains("SyncPolicy.failureNote")
                        && !sync.contains("Prefs.autoSync")
                        && !sync.contains("pendingSync"),
                "失败退避且无自动重试/自动同步");
        ok(sync.contains("ClipPrivacy.shouldCapture(isSensitiveClip(), inPasswordField())"),
                "监听与补读仍走敏感/密码框门控");

        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        ok(prefs.contains("public static boolean autoSync(Context c) { return false; }"),
                "自动同步恒关");

        String logic = src("docs/LOGIC.md");
        ok(logic.contains("手动同步可勾选")
                        && logic.contains("ClipSyncSelection")
                        && logic.contains("上传所选到云端")
                        && logic.contains("移出所选云端")
                        && logic.contains("已在云端")
                        && logic.contains("超过 5MB")
                        && logic.contains("待同步墓碑")
                        && logic.contains("密码框"),
                "LOGIC 已按现行做法记录可勾选手动同步");
        String readme = src("README.md");
        ok(readme.contains("勾选") && readme.contains("同步所选"),
                "README 已写可勾选手动同步");
        String status = src("docs/现状.md");
        ok(status.contains("ClipSyncSelection") && status.contains("同步所选"),
                "现状记录本轮可勾选同步");
        String gradle = src("build.gradle");
        ok(gradle.contains("versionCode 80")
                        && gradle.contains("versionName '0.0.80'"),
                "版本升到 0.0.80");

        System.out.println("ClipSyncSelectSelfTest OK " + checks + " 项");
    }
}
