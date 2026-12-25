import com.wulaxy.xueqingime.ClipboardData;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 0.0.72 剪贴板「上传是复制不是搬走」自测:
 * local/cloud 双标志、上传后本地与云端都存在、移出云端、删本地不误删云端、
 * 墓碑同步、旧数据/旧备份迁移、他机拉取不冒充本地、图片同理、接线断言。
 */
public class ClipboardCopySelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        ok(want == null ? got == null : want.equals(got),
                what + " got=" + got + " want=" + want);
    }

    /** 模拟 ImeService 两个页签的过滤:本地看 local,云端看 cloud。 */
    static int localTab(List<ClipboardData.Entry> es, String text) {
        int n = 0;
        for (ClipboardData.Entry e : es) if (e.local && e.text.equals(text)) n++;
        return n;
    }

    static int cloudTab(List<ClipboardData.Entry> es, String text) {
        int n = 0;
        for (ClipboardData.Entry e : es) if (e.cloud && e.text.equals(text)) n++;
        return n;
    }

    static int localImgTab(List<ClipboardData.ImageEntry> es, String id) {
        int n = 0;
        for (ClipboardData.ImageEntry e : es) if (e.local && e.id.equals(id)) n++;
        return n;
    }

    static int cloudImgTab(List<ClipboardData.ImageEntry> es, String id) {
        int n = 0;
        for (ClipboardData.ImageEntry e : es) if (e.cloud && e.id.equals(id)) n++;
        return n;
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        String id = "c".repeat(64);
        // ---------- 文字:新复制 -> 上传 -> 两页签都在 ----------
        ClipboardData.Entry fresh = new ClipboardData.Entry("本地秘密", 1000, "A");
        ok(fresh.local && !fresh.cloud, "本地新复制 local=true cloud=false");
        eq("新复制只在本地页签", localTab(Collections.singletonList(fresh), "本地秘密"), 1);
        eq("新复制不在云端页签", cloudTab(Collections.singletonList(fresh), "本地秘密"), 0);

        ClipboardData.Entry up = fresh.withCloud(true, 2000);
        ok(up.local && up.cloud, "上传后 local 与 cloud 同时为真");
        ok(!up.synced, "上传后待推远端");
        List<ClipboardData.Entry> both = ClipboardData.merge(
                Collections.singletonList(fresh), Collections.singletonList(up));
        eq("上传后本地仍在", localTab(both, "本地秘密"), 1);
        eq("上传后云端多一份", cloudTab(both, "本地秘密"), 1);

        // syncOnly 只含云端条目,本地条目不出门,且不写 local 字段
        String wire = ClipboardData.toJson(both, "A", null, null, null, true);
        ok(wire.contains("本地秘密"), "syncOnly 含已上传条目");
        ok(!wire.contains("\"local\""), "syncOnly 不写 local 字段");
        String full = ClipboardData.toJson(both, "A", null, null, null, false);
        ok(full.contains("\"local\":true"), "本机/备份 JSON 写 local 字段");
        eq("本机 JSON 往返仍是双标志",
                ClipboardData.fromJson(full).get(0).local, true);
        eq("本机 JSON 往返云端标志",
                ClipboardData.fromJson(full).get(0).cloud, true);

        // 纯本地条目 syncOnly 一律不出现
        String wireOnlyLocal = ClipboardData.toJson(
                Collections.singletonList(fresh), "A", null, null, null, true);
        ok(!wireOnlyLocal.contains("本地秘密"), "未上传本地条目不出门");

        // ---------- 移出云端:本地保留,墓碑只压云端副本 ----------
        ClipboardData.Tombstone removeTomb =
                new ClipboardData.Tombstone("本地秘密", 5000);
        ClipboardData.Entry moved = up.withCloud(false, 4000);
        ok(moved.local && !moved.cloud, "移出云端后只剩本地");
        List<ClipboardData.Entry> afterMove = ClipboardData.mergeWithTombstones(
                Collections.singletonList(moved),
                Collections.singletonList(up),
                Collections.singletonList(removeTomb), 50);
        eq("移出后本地保留", localTab(afterMove, "本地秘密"), 1);
        eq("移出后云端消失", cloudTab(afterMove, "本地秘密"), 0);
        // 他机有本地副本:云端消失本地留;无本地副本:不复活
        List<ClipboardData.Entry> otherWithLocal =
                ClipboardData.mergeWithTombstones(
                        Collections.singletonList(up),
                        Collections.emptyList(),
                        Collections.singletonList(removeTomb), 50);
        eq("他机移出后本地保留", localTab(otherWithLocal, "本地秘密"), 1);
        eq("他机移出后云端消失", cloudTab(otherWithLocal, "本地秘密"), 0);
        eq("无本地副本不被墓碑带回来",
                ClipboardData.mergeWithTombstones(
                        Collections.emptyList(),
                        Collections.singletonList(up),
                        Collections.singletonList(removeTomb), 50).size(), 0);

        // ---------- 删本地:只删本地这份,云端不误删、不写墓碑 ----------
        ClipboardData.Entry cloudOnly = up.removeLocal();
        ok(!cloudOnly.local && cloudOnly.cloud, "删本地后仅云端副本");
        eq("删本地后本地页签无", localTab(Collections.singletonList(cloudOnly), "本地秘密"), 0);
        eq("删本地后云端页签仍在", cloudTab(Collections.singletonList(cloudOnly), "本地秘密"), 1);
        String wireAfterLocalDel = ClipboardData.toJson(
                Collections.singletonList(cloudOnly), "A", null, null,
                Collections.emptyList(), true);
        ok(wireAfterLocalDel.contains("本地秘密"), "删本地不误删云端,仍推云端");
        List<ClipboardData.Entry> cloudMerge = ClipboardData.mergeWithTombstones(
                Collections.singletonList(cloudOnly),
                ClipboardData.fromSyncJson(wire),
                Collections.emptyList(), 50);
        eq("删本地后同步云端仍在", cloudTab(cloudMerge, "本地秘密"), 1);
        eq("删本地后不会自动变回本地", localTab(cloudMerge, "本地秘密"), 0);
        // 之后云端再被移出且写墓碑:不应凭空生成本地副本
        List<ClipboardData.Entry> cloudThenRemove =
                ClipboardData.mergeWithTombstones(
                        Collections.singletonList(cloudOnly),
                        Collections.emptyList(),
                        Collections.singletonList(removeTomb), 50);
        eq("纯云端被移出后本地不复活", cloudThenRemove.size(), 0);

        // ---------- 旧数据/旧备份迁移 ----------
        String legacyOld = "{\"clipboard\":[{\"text\":\"旧本机上传\","
                + "\"ts\":5,\"device\":\"A\",\"cloud\":true,\"synced\":true}],"
                + "\"images\":[{\"id\":\"" + id + "\",\"mime\":\"image/png\","
                + "\"ts\":6,\"device\":\"A\",\"cloud\":true,\"synced\":true}]}";
        ClipboardData.Entry migrated = ClipboardData.fromJson(legacyOld).get(0);
        ok(migrated.local && migrated.cloud, "旧 cloud=true 迁移为本地+云端");
        ok(ClipboardData.imagesFromJson(legacyOld).get(0).local,
                "旧图片 cloud=true 迁移为本地+云端");
        String legacyLocal = "{\"clipboard\":[{\"text\":\"旧本地\","
                + "\"ts\":7,\"device\":\"A\",\"cloud\":false}],\"images\":[]}";
        ok(ClipboardData.fromJson(legacyLocal).get(0).local,
                "旧 cloud=false 仍是本地");
        // 旧备份恢复(无 local 字段)按本机上传迁移:本地页签可见
        List<ClipboardData.Entry> restored = ClipboardData.mergeWithTombstones(
                Collections.emptyList(), ClipboardData.fromJson(legacyOld),
                Collections.emptyList(), 50);
        eq("旧备份恢复本地页签可见", localTab(restored, "旧本机上传"), 1);
        eq("旧备份恢复云端页签可见", cloudTab(restored, "旧本机上传"), 1);

        // ---------- 他机拉取:进云端页签,不冒充本机复制 ----------
        List<ClipboardData.Entry> pulled = ClipboardData.mergeWithTombstones(
                Collections.emptyList(), ClipboardData.fromSyncJson(wire),
                Collections.emptyList(), 50);
        eq("他机拉到云端页签", cloudTab(pulled, "本地秘密"), 1);
        eq("他机拉到不进本地页签", localTab(pulled, "本地秘密"), 0);
        // 他机本机已有同名本地副本:合并后两边都有,且不把远端当本地新复制
        List<ClipboardData.Entry> pulledWithLocal =
                ClipboardData.mergeWithTombstones(
                        Collections.singletonList(fresh),
                        ClipboardData.fromSyncJson(wire),
                        Collections.emptyList(), 50);
        eq("他机已有本地+拉到云端", localTab(pulledWithLocal, "本地秘密"), 1);
        eq("他机已有本地+拉到云端两份", cloudTab(pulledWithLocal, "本地秘密"), 1);

        // ---------- 图片同理 ----------
        ClipboardData.ImageEntry freshImg = new ClipboardData.ImageEntry(
                id, "image/png", 1000, "A", false, 800, 600, 12345);
        ok(freshImg.local && !freshImg.cloud, "新图片 local=true cloud=false");
        ClipboardData.ImageEntry upImg = freshImg.withCloud(true, 2000);
        ok(upImg.local && upImg.cloud, "图片上传后双标志");
        List<ClipboardData.ImageEntry> bothImgs = ClipboardData.mergeImages(
                Collections.singletonList(freshImg),
                Collections.singletonList(upImg));
        eq("图片上传后本地仍在", localImgTab(bothImgs, id), 1);
        eq("图片上传后云端多一份", cloudImgTab(bothImgs, id), 1);
        String imgWire = ClipboardData.toJson(null, "A", null, bothImgs, null, true);
        ok(imgWire.contains(id) && !imgWire.contains("\"local\""),
                "图片 syncOnly 含云端且无 local 字段");
        ClipboardData.ImageEntry cloudOnlyImg = upImg.removeLocal();
        ok(!cloudOnlyImg.local && cloudOnlyImg.cloud, "图片删本地仅云端");
        eq("图片删本地后云端仍在", cloudImgTab(
                Collections.singletonList(cloudOnlyImg), id), 1);
        eq("图片删本地后本地无", localImgTab(
                Collections.singletonList(cloudOnlyImg), id), 0);
        ClipboardData.Tombstone imgTomb = new ClipboardData.Tombstone(
                "img:" + cloudOnlyImg.fileName(), 5000);
        List<ClipboardData.ImageEntry> imgAfterMove =
                ClipboardData.mergeImagesWithTombstones(
                        Collections.singletonList(upImg.withCloud(false, 4000)),
                        Collections.singletonList(upImg),
                        Collections.singletonList(imgTomb));
        eq("图片移出云端本地保留", localImgTab(imgAfterMove, id), 1);
        eq("图片移出云端云端消失", cloudImgTab(imgAfterMove, id), 0);
        eq("图片纯云端被移出不复活",
                ClipboardData.mergeImagesWithTombstones(
                        Collections.singletonList(cloudOnlyImg),
                        Collections.emptyList(),
                        Collections.singletonList(imgTomb)).size(), 0);
        List<ClipboardData.ImageEntry> pulledImgs =
                ClipboardData.mergeImagesWithTombstones(
                        Collections.emptyList(),
                        ClipboardData.imagesFromSyncJson(imgWire),
                        Collections.emptyList());
        eq("他机图片拉到云端页签", cloudImgTab(pulledImgs, id), 1);
        eq("他机图片不进本地页签", localImgTab(pulledImgs, id), 0);
        // markSynced 保留 local 标志
        ClipboardData.ImageEntry syncedImg = ClipboardData.markImagesSynced(
                Collections.singletonList(upImg)).get(0);
        ok(syncedImg.local && syncedImg.cloud && syncedImg.synced,
                "图片推成功已同步且本地仍在");
        ClipboardData.Entry syncedText = ClipboardData.markSynced(
                Collections.singletonList(up)).get(0);
        ok(syncedText.local && syncedText.cloud && syncedText.synced,
                "文字推成功已同步且本地仍在");

        // ---------- 接线断言 ----------
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        ok(ime.contains("if (e.local) local.add(item);")
                && ime.contains("if (e.cloud) cloud.add(item);"),
                "两个页签按 local/cloud 独立过滤");
        ok(ime.contains("x.removeLocal()"), "删本地只删本地副本");
        ok(ime.contains("删除本地副本(云端保留)"), "UI 文案说清云端保留");
        ok(!ime.contains("clipCloudTab = true; // 上传完"),
                "上传后不再强制切走本地页签");
        String sync = src("src/com/wulaxy/xueqingime/SyncManager.java");
        ok(sync.contains("ClipboardData.fromSyncJson(remote)")
                && sync.contains("ClipboardData.imagesFromSyncJson(remote)"),
                "远端同步 JSON 按云端副本读");
        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        ok(prefs.contains("tombstones(c), false)")
                && prefs.contains("ClipboardData.fromJson(clipJson)"),
                "完全体备份仍走本机全含 JSON 且旧备份兼容");
        String gradle = src("build.gradle");
        ok(gradle.contains("versionCode 77")
                && gradle.contains("versionName '0.0.77'"),
                "版本升到 0.0.77");

        System.out.println("ClipboardCopySelfTest OK " + checks + " 项");
    }
}
