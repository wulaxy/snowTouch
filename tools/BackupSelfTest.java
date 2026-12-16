import com.wulaxy.xueqingime.ClipboardData;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 完全体备份自测:剪贴板本地+云端全含、纠错 API Key 进备份、
 * 恢复按条合并。Prefs 绑 Android 跑不了桌面,导出字段用源码断言
 * 钉死(同 SherpaJniSelfTest 先例),合并语义跑纯逻辑。
 */
public class BackupSelfTest {
    static int fail = 0;

    static void eq(String name, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "PASS " : "FAIL ") + name
                + (ok ? "" : " got=" + got + " want=" + want));
        if (!ok) fail++;
    }

    public static void main(String[] args) throws Exception {
        // 完全体备份的剪贴板 JSON(syncOnly=false):本地+云端全含,
        // cloud 标记原样往返;日常同步的 syncOnly=true 仍不带本地
        ClipboardData.Entry local =
                new ClipboardData.Entry("本地条目", 1000, "phone", false);
        ClipboardData.Entry cloud =
                new ClipboardData.Entry("云端条目", 2000, "phone", true);
        String full = ClipboardData.toJson(Arrays.asList(local, cloud),
                "phone", null, null, null, false);
        eq("完全体含本地", full.contains("本地条目"), true);
        eq("完全体含云端", full.contains("云端条目"), true);
        List<ClipboardData.Entry> back = ClipboardData.fromJson(full);
        eq("恢复本地还是本地", back.get(1).cloud, false);
        eq("恢复云端还是云端", back.get(0).cloud, true);
        String sync = ClipboardData.toJson(Arrays.asList(local, cloud),
                "phone", null, null, null, true);
        eq("日常同步仍不带本地", sync.contains("本地条目"), false);

        // 恢复合并:备份的本地条目并进本机,本机独有保留,不整表替换
        ClipboardData.Entry mine =
                new ClipboardData.Entry("本机独有", 3000, "phone", false);
        List<ClipboardData.Entry> merged = ClipboardData.mergeWithTombstones(
                Collections.singletonList(mine), back,
                Collections.emptyList(), 50);
        eq("合并后三条都在", merged.size(), 3);
        // 同文:备份里是本地、本机已手动上传云端(cloudTs 更新),
        // 恢复不把云端状态打回本地
        List<ClipboardData.Entry> merged2 = ClipboardData.mergeWithTombstones(
                Collections.singletonList(local.withCloud(true, 9000)),
                Collections.singletonList(local),
                Collections.emptyList(), 50);
        eq("同文云端状态不被旧备份打回", merged2.get(0).cloud, true);
        // 墓碑压备份里的旧云端副本:本机没副本就不带回来
        List<ClipboardData.Entry> merged3 = ClipboardData.mergeWithTombstones(
                Collections.emptyList(),
                Collections.singletonList(cloud.withCloud(true, 2000)),
                Collections.singletonList(
                        new ClipboardData.Tombstone("云端条目", 5000)),
                50);
        eq("墓碑压旧云端副本", merged3.size(), 0);

        // 导出字段源码断言:版本 3、纠错 Key 与坚果云密码进备份、
        // 固定/常用全带、导入兼容旧 v2 的 clipPinnedCloud/clipUseCloud
        String prefs = Files.readString(
                Paths.get("src/com/wulaxy/xueqingime/Prefs.java"));
        eq("backupVersion 3", prefs.contains("put(\"backupVersion\", 3)"), true);
        eq("导出 polish_key",
                prefs.contains("settings.put(\"polish_key\", polishKey(c))"),
                true);
        eq("导出 dav_pass",
                prefs.contains("settings.put(\"dav_pass\", webdavPassword(c))"),
                true);
        eq("剪贴板 syncOnly=false 全含",
                prefs.contains("tombstones(c), false)"), true);
        eq("固定全带", prefs.contains("put(\"clipPinned\""), true);
        eq("常用全带", prefs.contains("put(\"clipUse\""), true);
        eq("导入兼容旧固定键", prefs.contains("clipPinnedCloud"), true);
        eq("导入兼容旧常用键", prefs.contains("clipUseCloud"), true);
        eq("空 Key 不抹本机",
                prefs.contains("!((String) v).isEmpty()"), true);

        // 设置页:备份/导出/恢复都有明文安全确认,图片本体走 images/
        String settings = Files.readString(
                Paths.get("src/com/wulaxy/xueqingime/SettingsActivity.java"));
        eq("备份确认提示", settings.contains("完全体备份到坚果云?"), true);
        eq("导出确认提示", settings.contains("导出完全体备份?"), true);
        eq("恢复确认提示", settings.contains("从坚果云完全体恢复?"), true);
        eq("备份传本地图片本体",
                settings.contains("readBytesForBackup"), true);
        eq("恢复补图片本体",
                settings.contains("saveBytesForBackup"), true);
        // 词典条目浏览已删,分类开关排序保留
        eq("条目浏览已删", settings.contains("DictBrowse"), false);
        eq("分类行保留", settings.contains("buildDictRows()"), true);
        // 0.0.46 分类整组看不见:父分组容器默认 GONE,
        // buildDictRows 只露 dictList 本身。钉死显式露父容器
        // + 切页回顶部,分类行必须在页首可见。
        eq("分类父容器显式露面", settings.contains(
                "currentGroup.setVisibility(View.VISIBLE);\n"
                        + "        currentGroup.addView(dictList);"), true);
        eq("切页回顶部", settings.contains(
                "settingPages.get(i).scrollTo(0, 0)"), true);

        System.out.println(fail == 0 ? "BackupSelfTest OK"
                : "BackupSelfTest FAIL " + fail);
        if (fail > 0) System.exit(1);
    }
}
