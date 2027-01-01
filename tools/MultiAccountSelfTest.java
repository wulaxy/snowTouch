import com.wulaxy.xueqingime.Json;
import com.wulaxy.xueqingime.VoicePolish;
import com.wulaxy.xueqingime.WebDavAccounts;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SNOW-11 多账号配置自测:坚果云/WebDAV 多账号与 API 多配置的
 * 序列化/迁移/切换当前/删除当前回落/备份导出导入/敏感门控/手动同步接线。
 * 纯逻辑直接跑;Prefs/Settings 绑 Android 的部分用源码断言钉死。
 */
public class MultiAccountSelfTest {
    static int checks = 0;

    static void ok(String what, boolean cond) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        checks++;
        if (want == null ? got != null : !want.equals(got)) {
            throw new AssertionError(what + " got=" + got + " want=" + want);
        }
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        // ---------- 坚果云多账号:旧单账号迁移 ----------
        List<WebDavAccounts.Account> migrated =
                WebDavAccounts.migrateLegacy(
                        "https://dav.jianguoyun.com/dav/",
                        "old@example.com", "old-app-pass");
        eq("旧单账号迁成一组", migrated.size(), 1);
        eq("迁移账号 id", migrated.get(0).id, "dav1");
        eq("迁移保留名称", migrated.get(0).name, "坚果云");
        eq("迁移保留地址", migrated.get(0).base,
                "https://dav.jianguoyun.com/dav/");
        eq("迁移保留账号", migrated.get(0).user, "old@example.com");
        eq("迁移保留应用密码", migrated.get(0).pass, "old-app-pass");
        eq("迁移后当前项就是第一组",
                WebDavAccounts.currentId(migrated, ""), "dav1");
        eq("空地址回默认坚果云",
                WebDavAccounts.migrateLegacy("", "", "").get(0).base,
                "https://dav.jianguoyun.com/dav/");
        eq("非坚果云地址名称 WebDAV1",
                WebDavAccounts.migrateLegacy("https://dav.example.com/dav/",
                        "u", "p").get(0).name, "WebDAV1");
        ok("已配置判定需账号和应用密码",
                WebDavAccounts.configured(migrated.get(0))
                        && !WebDavAccounts.configured(
                                new WebDavAccounts.Account("dav2", "空",
                                        "", "", "")));

        // ---------- 序列化往返(含多组与密码) ----------
        List<WebDavAccounts.Account> accounts = Arrays.asList(
                new WebDavAccounts.Account("dav1", "工作坚果云",
                        "https://dav.jianguoyun.com/dav/",
                        "work@example.com", "pass-work"),
                new WebDavAccounts.Account("dav2", "备用 WebDAV",
                        "https://dav.example.com/dav/",
                        "home@example.com", "pass-home"));
        String json = WebDavAccounts.toJson(accounts);
        List<WebDavAccounts.Account> back =
                WebDavAccounts.fromJson(json);
        eq("多账号往返数量", back.size(), 2);
        eq("往返名称", back.get(1).name, "备用 WebDAV");
        eq("往返地址", back.get(1).base, "https://dav.example.com/dav/");
        eq("往返账号", back.get(1).user, "home@example.com");
        eq("往返密码", back.get(1).pass, "pass-home");
        eq("往返 id", back.get(0).id, "dav1");
        eq("当前项按 id 定位第二组",
                WebDavAccounts.currentId(back, "dav2"), "dav2");
        eq("当前项指向第二组账号",
                WebDavAccounts.current(back, "dav2").user,
                "home@example.com");
        eq("当前项无效回落第一组",
                WebDavAccounts.currentId(back, "missing"), "dav1");
        eq("当前项无效账号回落第一组",
                WebDavAccounts.current(back, "").name, "工作坚果云");
        eq("乱码 JSON 回空", WebDavAccounts.fromJson("不是JSON").size(), 0);
        List<WebDavAccounts.Account> missingId =
                WebDavAccounts.fromJson("[{\"name\":\"无id\","
                        + "\"base\":\"\",\"user\":\"u\",\"pass\":\"p\"}]");
        eq("缺 id 自动补 dav1", missingId.get(0).id, "dav1");
        eq("缺地址回默认", missingId.get(0).base,
                "https://dav.jianguoyun.com/dav/");
        List<WebDavAccounts.Account> dupId =
                WebDavAccounts.fromJson("[{\"id\":\"dav1\",\"name\":\"甲\"},"
                        + "{\"id\":\"dav1\",\"name\":\"乙\"}]");
        ok("重复 id 自动去重",
                !dupId.get(0).id.equals(dupId.get(1).id));
        eq("新账号 id 顺延",
                WebDavAccounts.nextId(accounts), "dav3");
        eq("新账号 id 跳过已用",
                WebDavAccounts.nextId(Arrays.asList(
                        new WebDavAccounts.Account("dav1", "a", "", "", ""),
                        new WebDavAccounts.Account("dav3", "b", "", "", ""))),
                "dav4");
        eq("空名显示兜底", WebDavAccounts.displayName(
                new WebDavAccounts.Account("dav9", "", "", "", ""), 2),
                "账号3");

        // ---------- 删除与当前回落 ----------
        eq("删当前账号回落第一项",
                WebDavAccounts.currentAfterDelete(accounts, "dav2", 1),
                "dav1");
        eq("删第一组后原当前项仍有效",
                WebDavAccounts.currentAfterDelete(accounts, "dav2", 0),
                "dav2");
        List<WebDavAccounts.Account> three = Arrays.asList(
                new WebDavAccounts.Account("dav1", "A", "", "", ""),
                new WebDavAccounts.Account("dav2", "B", "", "", ""),
                new WebDavAccounts.Account("dav3", "C", "", "", ""));
        eq("删前面项当前项跟随 id",
                WebDavAccounts.currentAfterDelete(three, "dav2", 0),
                "dav2");
        eq("删后面项当前项不变",
                WebDavAccounts.currentAfterDelete(three, "dav2", 2),
                "dav2");
        eq("删当前中间项回落第一项",
                WebDavAccounts.currentAfterDelete(three, "dav2", 1),
                "dav1");
        eq("删唯一账号后无当前项",
                WebDavAccounts.currentAfterDelete(migrated, "dav1", 0), "");
        eq("removeAt 不越界", WebDavAccounts.removeAt(three, 99).size(), 3);
        eq("removeAt 删中间", WebDavAccounts.removeAt(three, 1).size(), 2);

        // ---------- API 多配置:当前项 ----------
        VoicePolish.Provider pa = new VoicePolish.Provider(
                "甲", "https://a.example/v1", "m-a", "sk-a", true);
        VoicePolish.Provider pb = new VoicePolish.Provider(
                "乙", VoicePolish.TYPE_DEEPL, "", "", "sk-b", true);
        VoicePolish.Provider pc = new VoicePolish.Provider(
                "丙", "https://c.example/v1", "m-c", "sk-c", true);
        List<VoicePolish.Provider> providers = Arrays.asList(pa, pb, pc);
        eq("空列表当前项 -1", VoicePolish.clampCurrent(0, 0), -1);
        eq("当前项越界回落 0", VoicePolish.clampCurrent(9, 3), 0);
        eq("当前项负数回落 0", VoicePolish.clampCurrent(-2, 3), 0);
        eq("当前项合法保留", VoicePolish.clampCurrent(2, 3), 2);
        eq("当前项取第二套", VoicePolish.currentProvider(providers, 1).name,
                "乙");
        List<VoicePolish.Provider> active =
                VoicePolish.activeProviders(providers, 2);
        eq("实际请求只含当前一套", active.size(), 1);
        eq("实际请求当前项", active.get(0).name, "丙");
        eq("当前项 Key 决定请求", active.get(0).key, "sk-c");
        eq("空列表实际请求为空",
                VoicePolish.activeProviders(new ArrayList<>(), 0).size(), 0);
        eq("当前项越界请求回落第一套",
                VoicePolish.activeProviders(providers, 99).get(0).name, "甲");
        ok("当前项是专用翻译不触发纠错",
                !VoicePolish.hasUsablePolishProvider(
                        VoicePolish.activeProviders(providers, 1)));
        ok("当前项是大模型可用于纠错",
                VoicePolish.hasUsablePolishProvider(
                        VoicePolish.activeProviders(providers, 0)));
        ok("当前项是专用翻译可用于翻译",
                VoicePolish.hasUsableTranslateProvider(
                        VoicePolish.activeProviders(providers, 1)));

        // 移动后当前项跟随原配置
        eq("移动当前项下移跟随", VoicePolish.currentAfterMove(1, 1, 1, 3), 2);
        eq("移动当前项上移跟随", VoicePolish.currentAfterMove(1, 1, -1, 3), 0);
        eq("移动相邻前项当前项前移", VoicePolish.currentAfterMove(2, 1, 1, 3), 1);
        eq("移动前面不跨项当前项不变", VoicePolish.currentAfterMove(2, 0, 1, 3), 2);
        eq("移动后面项当前项不变", VoicePolish.currentAfterMove(0, 2, -1, 3), 0);
        eq("移动越界当前项不变", VoicePolish.currentAfterMove(1, 0, -1, 3), 1);
        // 删除后当前项回落
        eq("删除当前项回落第一套", VoicePolish.currentAfterDelete(1, 1, 3), 0);
        eq("删除前面项当前项前移", VoicePolish.currentAfterDelete(2, 0, 3), 1);
        eq("删除后面项当前项不变", VoicePolish.currentAfterDelete(1, 2, 3), 1);
        eq("删除唯一项当前项 -1", VoicePolish.currentAfterDelete(0, 0, 1), -1);
        // 旧单 key 迁移成第一套并设为当前
        List<VoicePolish.Provider> migratedProvider =
                VoicePolish.migrateLegacy("", "", "sk-legacy");
        eq("旧单 key 迁移当前第一套",
                VoicePolish.currentProvider(migratedProvider, 0).key,
                "sk-legacy");
        eq("旧单 key 实际请求用它",
                VoicePolish.activeProviders(migratedProvider, 0).get(0).key,
                "sk-legacy");
        // 备份当前项解析
        eq("新备份当前项恢复",
                VoicePolish.resolveBackupCurrent(2, 3, 0, true), 2);
        eq("新备份当前项越界回落",
                VoicePolish.resolveBackupCurrent(9, 3, 0, true), 0);
        eq("新备份缺当前项默认第一套",
                VoicePolish.resolveBackupCurrent(null, 3, 1, true), 0);
        eq("旧备份单套当前项归零",
                VoicePolish.resolveBackupCurrent(null, 1, 2, false), 0);
        eq("备份全空Key保留本机当前项",
                VoicePolish.resolveBackupCurrent(0, 3, 2, false), 2);
        eq("空恢复列表当前项 -1",
                VoicePolish.resolveBackupCurrent(0, 0, 1, true), -1);

        // ---------- 备份导出/导入纯逻辑往返(多账号+多配置+当前项) ----------
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("dav_accounts", WebDavAccounts.toObject(accounts));
        settings.put("dav_current", "dav2");
        settings.put("polish_providers",
                VoicePolish.providersToObject(providers));
        settings.put("polish_current", 1);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("app", "xueqing-ime");
        root.put("backupVersion", 3);
        root.put("settings", settings);
        String backup = Json.stringify(root);
        ok("新备份明文含多账号应用密码",
                backup.contains("pass-work") && backup.contains("pass-home"));
        ok("新备份明文含多套 API Key 与当前项",
                backup.contains("sk-a") && backup.contains("sk-c")
                        && backup.contains("\"polish_current\":1"));
        @SuppressWarnings("unchecked")
        Map<String, Object> parsedRoot =
                (Map<String, Object>) Json.parse(backup);
        @SuppressWarnings("unchecked")
        Map<String, Object> sm =
                (Map<String, Object>) parsedRoot.get("settings");
        List<WebDavAccounts.Account> restoredAccounts =
                WebDavAccounts.fromObject(sm.get("dav_accounts"));
        eq("备份恢复多账号数量", restoredAccounts.size(), 2);
        eq("备份恢复当前账号", WebDavAccounts.currentId(restoredAccounts,
                sm.get("dav_current") instanceof String
                        ? (String) sm.get("dav_current") : ""), "dav2");
        eq("备份恢复当前账号密码",
                WebDavAccounts.current(restoredAccounts, "dav2").pass,
                "pass-home");
        List<VoicePolish.Provider> restoredProviders =
                VoicePolish.providersFromObject(sm.get("polish_providers"));
        eq("备份恢复多配置数量", restoredProviders.size(), 3);
        int restoredCurrent = VoicePolish.resolveBackupCurrent(
                sm.get("polish_current"), restoredProviders.size(), 0, true);
        eq("备份恢复当前配置", restoredCurrent, 1);
        eq("备份恢复当前配置 Key",
                VoicePolish.currentProvider(restoredProviders,
                        restoredCurrent).key, "sk-b");
        // 旧版备份(无 dav_accounts/polish_current)导入后迁成一组/第一套
        List<WebDavAccounts.Account> oldDav =
                WebDavAccounts.migrateLegacy("https://dav.jianguoyun.com/dav/",
                        "old@example.com", "old-pass");
        eq("旧备份坚果云迁成一组", oldDav.size(), 1);
        eq("旧备份坚果云当前项",
                WebDavAccounts.currentId(oldDav, ""), "dav1");
        List<VoicePolish.Provider> oldPolish =
                VoicePolish.resolveBackupProviders(providers, null,
                        "https://api.bigmodel.cn", "glm", "sk-old");
        eq("旧备份 API 单 key 迁成第一套", oldPolish.size(), 1);
        eq("旧备份 API 当前项归零", VoicePolish.resolveBackupCurrent(
                null, oldPolish.size(), 2, false), 0);

        // ---------- 源码接线:Prefs 迁移/当前项/备份/同步只用当前账号 ----------
        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        ok("Prefs 旧单账号迁移落盘",
                prefs.contains("WebDavAccounts.migrateLegacy(")
                        && prefs.contains("saveDavAccounts(c, migrated"));
        ok("Prefs 账号列表与当前项持久化",
                prefs.contains("\"dav_accounts\"")
                        && prefs.contains("\"dav_current\""));
        ok("Prefs 保存时镜像当前账号到旧字段",
                prefs.contains("putString(\"dav_base\", a == null")
                        && prefs.contains("putString(\"dav_user\", a == null")
                        && prefs.contains("putString(\"dav_pass\", a == null"));
        ok("Prefs webdav 客户端由当前账号派生",
                prefs.contains("WebDavAccounts.Account a = davCurrent(c);")
                        && prefs.contains("new WebDavClient(a.base, a.user, a.pass)")
                        && prefs.contains("WebDavAccounts.configured(davCurrent(c))"));
        ok("Prefs API 当前项持久化与实际请求只走当前项",
                prefs.contains("\"polish_current\"")
                        && prefs.contains("VoicePolish.activeProviders(list,"));
        ok("Prefs 旧单 key 自动迁移并设为当前",
                prefs.contains("VoicePolish.migrateLegacy(")
                        && prefs.contains("VoicePolish.migrateLegacy(base, model, key), prompt, 0);"));
        ok("Prefs 导出含多账号/当前账号/多配置当前项与旧字段",
                prefs.contains("settings.put(\"dav_accounts\"")
                        && prefs.contains("settings.put(\"dav_current\"")
                        && prefs.contains("settings.put(\"polish_current\"")
                        && prefs.contains("settings.put(\"dav_pass\", webdavPassword(c))")
                        && prefs.contains("settings.put(\"polish_key\", polishKey(c))"));
        ok("Prefs 导入新备份覆盖账号列表与当前项",
                prefs.contains("sm.get(\"dav_accounts\")")
                        && prefs.contains("WebDavAccounts.fromObject(incomingAccounts)")
                        && prefs.contains("saveDavAccounts(c, restored,"));
        ok("Prefs 导入旧备份迁移成账号列表并保留空密码",
                prefs.contains("sm.containsKey(\"dav_base\")")
                        && prefs.contains("WebDavAccounts.migrateLegacy(base, user, pass)")
                        && prefs.contains("if (pass.isEmpty() && currentDav != null)"));
        ok("Prefs 导入 API 当前项走解析",
                prefs.contains("VoicePolish.resolveBackupCurrent(")
                        && prefs.contains("resolvedCurrent);"));
        ok("Prefs 仍保留空 Key/密码不抹本机保护",
                prefs.contains("!((String) v).isEmpty()"));

        String sync = src("src/com/wulaxy/xueqingime/SyncManager.java");
        ok("手动同步用当前账号的 Prefs.webdav",
                sync.contains("Prefs.webdavConfigured(ctx)")
                        && sync.contains("WebDavClient dav = Prefs.webdav(ctx);")
                        && !sync.contains("dav_accounts"));
        ok("敏感门控与密码框判定未破坏",
                sync.contains("ClipPrivacy.shouldCapture(isSensitiveClip(), inPasswordField())")
                        && sync.contains("isSensitiveClip()")
                        && sync.contains("inPasswordField()"));

        String settingsSrc = src("src/com/wulaxy/xueqingime/SettingsActivity.java");
        ok("设置页坚果云账号列表与当前标记",
                settingsSrc.contains("buildDavRows(")
                        && settingsSrc.contains("WebDavAccounts.copyAccounts(Prefs.davAccounts(this))")
                        && settingsSrc.contains("\"新增账号\"")
                        && settingsSrc.contains("\"保存账号列表\"")
                        && settingsSrc.contains("当前使用")
                        && settingsSrc.contains("设为当前")
                        && settingsSrc.contains("setEnabled(!current)"));
        ok("设置页账号操作有确认与状态反馈",
                settingsSrc.contains("删除这个坚果云账号?")
                        && settingsSrc.contains("davAccountStatus.setText(")
                        && settingsSrc.contains("测试「"));
        ok("设置页密码框仍走密码输入类型",
                settingsSrc.contains("acc.pass, true")
                        && settingsSrc.contains("provider.key, true"));
        ok("设置页账号行标题带无障碍描述",
                settingsSrc.contains("坚果云账号 \" + shown")
                        && settingsSrc.contains("服务配置 \" + shown"));
        ok("设置页服务配置当前项切换与删除确认",
                settingsSrc.contains("VoicePolish.currentAfterDelete(")
                        && settingsSrc.contains("VoicePolish.currentAfterMove(")
                        && settingsSrc.contains("删除这一套?")
                        && settingsSrc.contains("当前使用:「")
                        && settingsSrc.contains("polishCurrentDraft = idx;"));
        ok("设置页同步/备份用当前账号",
                settingsSrc.contains("Prefs.webdav(this)")
                        && settingsSrc.contains("currentDavName()")
                        && settingsSrc.contains("当前账号:「")
                        && !settingsSrc.contains("putString(\"dav_pass\""));
        ok("设置页服务配置保存带当前项",
                settingsSrc.contains("Prefs.savePolishProviders(this, polishDraft,")
                        && settingsSrc.contains("polishCurrentDraft);"));
        ok("设置页删除后先清空旧输入框再保存",
                settingsSrc.split("polishHolders.clear\\(\\);", -1).length - 1 >= 2
                        && settingsSrc.split("davHolders.clear\\(\\);", -1).length - 1 >= 2);
        ok("设置页备份确认仍保留明文提醒",
                settingsSrc.contains("多组坚果云账号(含应用密码与当前账号)")
                        && settingsSrc.contains("多套纠错/翻译配置(含 API Key 与当前项)"));

        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        ok("ImeService 纠错与翻译只发当前配置",
                ime.contains("VoicePolish.activeProviders(allProviders,")
                        && ime.contains("Prefs.polishCurrent(this)")
                        && ime.contains("Prefs.polishActiveProviders(this)"));
        ok("ImeService 同步状态显示当前账号",
                ime.contains("Prefs.webdavAccountName(this)")
                        && ime.contains("当前账号:"));

        String webdav = src("src/com/wulaxy/xueqingime/WebDavClient.java");
        ok("WebDavClient 仍只把密码放 Authorization 不写日志",
                webdav.contains("Authorization")
                        && !webdav.contains("Log.")
                        && !webdav.contains("System.out"));

        // ---------- 文档同步 ----------
        String logic = src("docs/LOGIC.md");
        ok("LOGIC 记录坚果云多账号与 API 多配置当前项",
                logic.contains("WebDavAccounts")
                        && logic.contains("dav_accounts")
                        && logic.contains("polish_current")
                        && logic.contains("删除当前账号自动回落"));
        String readme = src("README.md");
        ok("README 记录多账号与多配置",
                readme.contains("多账号") && readme.contains("多套")
                        && readme.contains("当前"));
        String status = src("docs/现状.md");
        ok("现状记录 SNOW-11 与 MultiAccountSelfTest",
                status.contains("SNOW-11")
                        && status.contains("MultiAccountSelfTest"));

        System.out.println("MultiAccountSelfTest OK " + checks + " 项");
    }
}
