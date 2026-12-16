import com.wulaxy.xueqingime.UpdateCheck;

/** 检查更新自测:版本比较 + Release JSON 解析(不联网)。 */
public class UpdateCheckSelfTest {
    static int fail = 0;

    static void ok(boolean cond, String name) {
        if (!cond) { fail++; System.out.println("FAIL " + name); }
    }

    public static void main(String[] args) {
        ok(UpdateCheck.isNewer("v0.0.41", "0.0.40"), "0.0.41>0.0.40");
        ok(!UpdateCheck.isNewer("0.0.40", "0.0.40"), "same not newer");
        ok(!UpdateCheck.isNewer("0.0.9", "0.0.40"), "0.0.9<0.0.40 numeric");
        ok(UpdateCheck.isNewer("1.0", "0.9.9"), "1.0>0.9.9");
        ok(!UpdateCheck.isNewer("v0.0.40", "v0.0.40"), "v prefix same");

        String json = "{\"tag_name\":\"v0.0.41\",\"body\":\"修了东西\","
                + "\"assets\":[{\"name\":\"notes.txt\",\"size\":10,"
                + "\"browser_download_url\":\"https://x/notes.txt\"},"
                + "{\"name\":\"snowTouch-0.0.41.apk\",\"size\":17728774,"
                + "\"browser_download_url\":\"https://github.com/wulaxy/"
                + "snowTouch/releases/download/v0.0.41/snowTouch-0.0.41.apk\"}]}";
        UpdateCheck.Release r = UpdateCheck.parseRelease(json);
        ok(r != null, "parse not null");
        if (r != null) {
            ok("0.0.41".equals(r.version), "version " + r.version);
            ok("snowTouch-0.0.41.apk".equals(r.apkName), "apk name");
            ok(r.apkSize == 17728774L, "apk size " + r.apkSize);
            ok(r.apkUrl.endsWith(".apk"), "apk url");
        }
        ok(UpdateCheck.parseRelease("{}") == null, "empty -> null");
        ok(UpdateCheck.parseRelease("not json") == null, "garbage -> null");
        UpdateCheck.Release noApk = UpdateCheck.parseRelease(
                "{\"tag_name\":\"v9.9.9\",\"assets\":[]}");
        ok(noApk != null && noApk.apkUrl.isEmpty(), "no apk asset");

        // 回归:ClipImageProvider 只能声明一次,两个 authority 分号并列。
        // 拆成两个 <provider> 声明同一类时系统只认第一个 authority,
        // 更新安装报 authority does not match 解析失败(0.0.42 真机)。
        try {
            String manifest = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("AndroidManifest.xml")),
                    java.nio.charset.StandardCharsets.UTF_8);
            int decl = manifest.split("android:name=\"\\.ClipImageProvider\"",
                    -1).length - 1;
            ok(decl == 1, "provider declared once, got " + decl);
            ok(manifest.contains("android:authorities=\"com.wulaxy."
                    + "xueqingime.clipimages;com.wulaxy.xueqingime.update\""),
                    "both authorities in one declaration");
        } catch (Exception e) {
            ok(false, "read AndroidManifest.xml: " + e);
        }

        if (fail > 0) { System.out.println("UPDATECHECK FAIL " + fail); System.exit(1); }
        System.out.println("UPDATECHECK OK");
    }
}
