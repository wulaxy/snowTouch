import com.wulaxy.xueqingime.ClipboardData;
import com.wulaxy.xueqingime.VoicePolish;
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
        eq("导出 polish_providers 整表",
                prefs.contains("settings.put(\"polish_providers\""),
                true);
        eq("导入恢复 polish_providers",
                prefs.contains("resolveBackupProviders"), true);
        // 0.0.74 共用服务列表带类型:导出含 type,旧备份无类型按大模型
        String voicePolish = Files.readString(
                Paths.get("src/com/wulaxy/xueqingime/VoicePolish.java"));
        eq("导出带 type 字段", voicePolish.contains("m.put(\"type\""), true);
        eq("导入按类型归一", voicePolish.contains(
                "normalizeType(str(m.get(\"type\")))"), true);
        List<VoicePolish.Provider> roundTrip =
                VoicePolish.providersFromJson(VoicePolish.providersToJson(
                        Arrays.asList(new VoicePolish.Provider("译",
                                        VoicePolish.TYPE_TENCENT, "", "", "k", true),
                                new VoicePolish.Provider("模", "", "", "", "k2",
                                        true))));
        eq("新列表类型往返", roundTrip.get(0).type, VoicePolish.TYPE_TENCENT);
        eq("默认大模型类型", roundTrip.get(1).type, VoicePolish.TYPE_LLM);
        List<VoicePolish.Provider> oldList =
                VoicePolish.providersFromJson("[{\"name\":\"旧备份\","
                        + "\"base\":\"https://api.bigmodel.cn\","
                        + "\"model\":\"glm\",\"key\":\"old\",\"enabled\":true}]");
        eq("旧备份列表无类型按大模型", oldList.get(0).type,
                VoicePolish.TYPE_LLM);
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
        // 0.0.61 主题与应用内容三档随完全体备份走
        eq("主题编号进备份", prefs.contains("\"theme_id\""), true);
        eq("自定义主题进备份", prefs.contains("settings.put(\"theme_custom\""),
                true);
        eq("应用内容三档进备份", prefs.contains("\"app_content_mode\""), true);
        eq("悬浮宽度进备份", prefs.contains("\"float_width_idx\""), true);
        // 语音同音纠错学习(错词->改后词)随完全体备份走
        eq("语音纠错学习进备份", prefs.contains("root.put(\"voiceFix\""), true);
        eq("语音纠错学习可从备份恢复", prefs.contains("root.get(\"voiceFix\")"),
                true);
        // 0.0.71 语音模型常驻随完全体备份走,旧备份无此项回默认一直保留
        eq("语音模型常驻进备份", prefs.contains("\"voice_model_keep\""), true);
        eq("旧备份无此项回默认", prefs.contains(
                "ed.putInt(\"voice_model_keep\", ImeSettings.VOICE_KEEP_DEFAULT)"),
                true);

        // 设置页:备份/导出/恢复都有明文安全确认,图片本体只传已在云端(cloud=true)
        String settings = Files.readString(
                Paths.get("src/com/wulaxy/xueqingime/SettingsActivity.java"));
        eq("备份确认提示", settings.contains("上传完全体备份到坚果云?"), true);
        eq("导出确认提示", settings.contains("导出备份文件到本机?"), true);
        eq("恢复确认提示", settings.contains("从坚果云备份恢复?"), true);
        eq("备份传云端图片本体",
                settings.contains("readBytesForBackup"), true);
        eq("恢复补图片本体",
                settings.contains("saveBytesForBackup"), true);
        eq("备份跳过纯本地图片",
                settings.contains("if (!e.cloud) {"), true);
        eq("备份结果写清云端与本地跳过张数",
                settings.contains("纯本地图片 \" + skipped")
                && settings.contains("张未上传(留本机)"), true);
        // 词典条目浏览已删,分类开关排序保留
        eq("条目浏览已删", settings.contains("DictBrowse"), false);
        eq("分类行保留", settings.contains("buildDictRows()"), true);
        // 0.0.46 分类整组看不见是旧分组容器默认 GONE;现在每组
        // 一个折叠容器、分类组默认展开,加行不许强制露面收起组
        // (否则「清理/日志」标着展开却全露着)。钉死新不变量
        // + 切页回顶部,分类行必须在页首可见。
        eq("分类组默认展开", settings.contains(
                "fold(dictSec, \"分类开关与排序\", true);"), true);
        eq("加行不强制露面", settings.contains(
                "currentGroup.setVisibility(View.VISIBLE)"), false);
        eq("切页回顶部", settings.contains(
                "settingPages.get(i).scrollTo(0, 0)"), true);

        System.out.println(fail == 0 ? "BackupSelfTest OK"
                : "BackupSelfTest FAIL " + fail);
        if (fail > 0) System.exit(1);
    }
}
