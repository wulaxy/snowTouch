import com.wulaxy.xueqingime.ClipboardData;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** 图片剪贴板+手动上传云端规则自测:本地不出门/墓碑/图片裁剪。 */
public class ClipboardSelfTest {
    static int fail = 0;

    static void eq(String name, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "PASS " : "FAIL ") + name
                + (ok ? "" : " got=" + got + " want=" + want));
        if (!ok) fail++;
    }

    public static void main(String[] args) {
        ClipboardData.Entry local = new ClipboardData.Entry("本地秘密", 1000, "phone", false);
        ClipboardData.Entry cloud = new ClipboardData.Entry("云端条目", 2000, "phone", true);
        ClipboardData.ImageEntry localImg = new ClipboardData.ImageEntry(
                "a".repeat(64), "image/png", 3000, "phone", false, 800, 600, 12345);
        ClipboardData.ImageEntry cloudImg = new ClipboardData.ImageEntry(
                "b".repeat(64), "image/jpeg", 4000, "phone", true, 640, 480, 9999);

        // 推云端版本只含 cloud,本地文字/图片一个字都不出门
        String syncJson = ClipboardData.toJson(Arrays.asList(local, cloud),
                "phone", null, Arrays.asList(localImg, cloudImg), null, true);
        eq("syncOnly不含本地文字", syncJson.contains("本地秘密"), false);
        eq("syncOnly含云端文字", syncJson.contains("云端条目"), true);
        eq("syncOnly不含本地图", syncJson.contains("a".repeat(64)), false);
        eq("syncOnly含云端图", syncJson.contains("b".repeat(64)), true);

        // 本机版本全含且 cloud 标记往返
        String localJson = ClipboardData.toJson(Arrays.asList(local, cloud),
                "phone", null, Arrays.asList(localImg, cloudImg), null, false);
        List<ClipboardData.Entry> back = ClipboardData.fromJson(localJson);
        eq("往返条数", back.size(), 2);
        eq("本地标记保留", back.get(1).cloud, false);
        eq("云端标记保留", back.get(0).cloud, true);
        eq("图片往返", ClipboardData.imagesFromJson(localJson).size(), 2);

        // 老格式无 cloud 字段按已同步迁移
        String legacy = "{\"clipboard\":[{\"text\":\"旧\",\"ts\":5,\"device\":\"pc\"}]}";
        eq("老格式迁移为云端", ClipboardData.fromJson(legacy).get(0).cloud, true);

        // merge:同文 cloud 取或,时间取新
        List<ClipboardData.Entry> merged = ClipboardData.merge(
                Collections.singletonList(local),
                Collections.singletonList(local.withCloud(true, 500)));
        eq("merge云端取或", merged.get(0).cloud, true);
        eq("merge时间取新", merged.get(0).ts, 1000L);

        // 移出云端:墓碑压远端旧副本,本地副本降回本地保留
        ClipboardData.Tombstone tomb = new ClipboardData.Tombstone("云端条目", 5000);
        List<ClipboardData.Entry> afterMove = ClipboardData.mergeWithTombstones(
                Collections.singletonList(cloud.withCloud(false, 2000)),
                Collections.singletonList(cloud),
                Collections.singletonList(tomb), 50);
        eq("移出后本地保留", afterMove.size(), 1);
        eq("移出后是本地", afterMove.get(0).cloud, false);

        // 删除云端:本地没有副本,远端旧副本不再带回来
        List<ClipboardData.Entry> afterDelete = ClipboardData.mergeWithTombstones(
                Collections.emptyList(), Collections.singletonList(cloud),
                Collections.singletonList(tomb), 50);
        eq("删除后不复活", afterDelete.size(), 0);

        // 重新上传(ts 刷新到墓碑后)不受墓碑影响
        List<ClipboardData.Entry> reUp = ClipboardData.mergeWithTombstones(
                Collections.singletonList(cloud.withCloud(true, 6000)),
                Collections.singletonList(cloud),
                Collections.singletonList(tomb), 50);
        eq("重新上传保留", reUp.size(), 1);
        eq("重新上传是云端", reUp.get(0).cloud, true);

        // 图片墓碑同理
        ClipboardData.Tombstone imgTomb = new ClipboardData.Tombstone(
                "img:" + cloudImg.fileName(), 5000);
        List<ClipboardData.ImageEntry> imgAfter =
                ClipboardData.mergeImagesWithTombstones(
                        Collections.singletonList(cloudImg.withCloud(false, 4000)),
                        Collections.singletonList(cloudImg),
                        Collections.singletonList(imgTomb));
        eq("图片移出本地保留", imgAfter.size(), 1);
        eq("图片移出是本地", imgAfter.get(0).cloud, false);
        eq("图片文件名", cloudImg.fileName(), "b".repeat(64) + ".jpg");
        eq("图片固定键", cloudImg.pinKey(), "img:" + "b".repeat(64));

        // 图片裁剪:上限+固定豁免
        java.util.List<ClipboardData.ImageEntry> many = new java.util.ArrayList<>();
        for (int i = 0; i < 25; i++) {
            many.add(new ClipboardData.ImageEntry(
                    String.format("%064d", i), "image/png", 10000 - i,
                    "phone", false, 10, 10, 10));
        }
        eq("图片上限20", ClipboardData.pruneImages(many, 20, 0,
                System.currentTimeMillis(), null).size(), 20);
        java.util.Set<String> pinned = new HashSet<>(
                Collections.singletonList(many.get(24).pinKey()));
        List<ClipboardData.ImageEntry> pruned = ClipboardData.pruneImages(
                many, 20, 0, System.currentTimeMillis(), pinned);
        eq("固定图豁免上限", pruned.size(), 21);
        eq("固定图保留", pruned.stream()
                .anyMatch(e -> e.id.equals(many.get(24).id)), true);

        // 大小上限常量
        eq("云端图上限5MB", ClipboardData.IMAGE_CLOUD_MAX_BYTES, 5L * 1024 * 1024);
        eq("本地图上限20MB", ClipboardData.IMAGE_LOCAL_MAX_BYTES, 20L * 1024 * 1024);

        // 墓碑往返+合并取新
        String tombJson = ClipboardData.toJson(null, "phone", null, null,
                Arrays.asList(tomb, imgTomb), true);
        eq("墓碑往返", ClipboardData.tombstonesFromJson(tombJson).size(), 2);
        eq("墓碑合并取新", ClipboardData.mergeTombstones(
                Collections.singletonList(tomb),
                Collections.singletonList(
                        new ClipboardData.Tombstone("云端条目", 9000)))
                .get(0).ts, 9000L);

        // ---- 多设备按条合并/墓碑/待上传 ----
        // A 手动上传(待上传) -> 推成功 synced;B 拉到是云端已同步
        ClipboardData.Entry upA = local.withCloud(true, 10000);
        eq("手动上传待推", upA.synced, false);
        eq("待上传计数", ClipboardData.pendingCount(
                Collections.singletonList(upA), null,
                Collections.singletonList(
                        new ClipboardData.Tombstone("删", 1, false))), 2);
        ClipboardData.Entry upSynced = ClipboardData.markSynced(
                Collections.singletonList(upA)).get(0);
        eq("推成功已同步", upSynced.synced, true);
        String wire = ClipboardData.toJson(
                Collections.singletonList(upSynced), "A", null, null, null, true);
        eq("B拉到云端", ClipboardData.fromJson(wire).get(0).cloud, true);
        eq("B拉到已同步", ClipboardData.fromJson(wire).get(0).synced, true);
        eq("备份/同步不含本地", wire.contains("本地秘密"), true); // 已选云端才含
        String wireLocal = ClipboardData.toJson(
                Arrays.asList(local, cloud), "A", null, null, null, true);
        eq("本地条目不进备份", wireLocal.contains("本地秘密"), false);

        // A 删除云端条目(墓碑待推) -> B 同步:云端消失,本地副本保留
        ClipboardData.Tombstone delTomb =
                new ClipboardData.Tombstone("云端条目", 20000, false);
        List<ClipboardData.Entry> bAfterDel =
                ClipboardData.mergeWithTombstones(
                        Collections.singletonList(cloud), // B 已下载的云端副本
                        Collections.emptyList(), // 远端已无此条
                        Collections.singletonList(delTomb), 50);
        eq("删云端后B本地保留", bAfterDel.size(), 1);
        eq("删云端后B降本地", bAfterDel.get(0).cloud, false);
        // C 从没下载过:不被带回来
        eq("删云端后C不复活", ClipboardData.mergeWithTombstones(
                Collections.emptyList(), Collections.singletonList(cloud),
                Collections.singletonList(delTomb), 50).size(), 0);
        // B 重新复制同文只刷 ts,不复活云端;重新手动上传才复活
        ClipboardData.Entry recopy = new ClipboardData.Entry(
                "云端条目", 30000, "B", false);
        List<ClipboardData.Entry> bRecopy =
                ClipboardData.mergeWithTombstones(
                        Collections.singletonList(recopy),
                        Collections.singletonList(cloud),
                        Collections.singletonList(delTomb), 50);
        eq("重新复制不复活云端", bRecopy.get(0).cloud, false);
        eq("重新复制时间刷新", bRecopy.get(0).ts, 30000L);
        List<ClipboardData.Entry> bReUp =
                ClipboardData.mergeWithTombstones(
                        Collections.singletonList(recopy.withCloud(true, 31000)),
                        Collections.singletonList(cloud),
                        Collections.singletonList(delTomb), 50);
        eq("重新手动上传复活", bReUp.get(0).cloud, true);
        eq("复活后待上传", bReUp.get(0).synced, false);
        // A 移出云端(cloudTs 新)压过 B 旧云端副本,不靠墓碑也一致
        ClipboardData.Entry movedOut = cloud.withCloud(false, 40000);
        eq("移出状态按cloudTs合并", ClipboardData.merge(
                Collections.singletonList(movedOut),
                Collections.singletonList(cloud)).get(0).cloud, false);
        // 墓碑 synced 合并:任一设备推上过就算已同步
        eq("墓碑已同步合并", ClipboardData.mergeTombstones(
                Collections.singletonList(delTomb),
                Collections.singletonList(
                        new ClipboardData.Tombstone("云端条目", 20000, true)))
                .get(0).synced, true);

        System.out.println(fail == 0 ? "CLIPBOARD ALL PASS" : "FAIL=" + fail);
        if (fail > 0) System.exit(1);
    }
}
