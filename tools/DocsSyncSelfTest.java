import java.nio.file.Files;
import java.nio.file.Paths;

/** P2-4 文档/注释漂移回归:设置折叠组数、词典实测数字、450ms 注释、PUNCT_SIZE 注释。 */
public class DocsSyncSelfTest {
    static void check(String what, boolean ok) {
        System.out.println(what + " -> " + ok);
        if (!ok) throw new AssertionError(what);
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        String settings = src("src/com/wulaxy/xueqingime/SettingsActivity.java");
        int folds = 0;
        for (String line : settings.split("\n")) {
            if (line.trim().startsWith("fold(")) folds++;
        }
        check("设置页实际 24 组二级折叠", folds == 24);
        String logic = src("docs/LOGIC.md");
        check("LOGIC 写 24 组", logic.contains("24 组"));
        check("LOGIC 记录剪贴板门控/翻译确认/下载边界",
                logic.contains("敏感内容门控")
                        && logic.contains("文本将发往第三方")
                        && logic.contains("下载边界"));

        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        check("ImeService 松手收尾注释是 450ms",
                ime.contains("tailCapture; // 松手后多录 450ms"));

        String prefs = src("src/com/wulaxy/xueqingime/Prefs.java");
        check("PUNCT_SIZE 注释不再写 0 表示未知",
                !prefs.contains("PUNCT_SIZE=0 表示未知"));
        check("PUNCT_SIZE 精确值 75,519,198",
                prefs.contains("PUNCT_SIZE = 75519198L"));

        String research = src("docs/CANDIDATE-RESEARCH.md");
        check("CANDIDATE-RESEARCH 不再写 18.5 万词",
                !research.contains("18.5 万词"));
        check("CANDIDATE-RESEARCH 写实测数字",
                research.contains("152,674") && research.contains("207,948"));

        String readme = src("README.md");
        check("README 写实测词典数字与 Windows 自测",
                readme.contains("152,674") && readme.contains("207,948")
                        && readme.contains("run_selftests.ps1"));
        String status = src("docs/现状.md");
        check("现状记录实测数字与本轮修复",
                status.contains("152,674") && status.contains("207,948")
                        && status.contains("ClipPrivacy")
                        && status.contains("DownloadPolicy"));
        System.out.println("DOCSSYNC_SELFTEST_OK");
    }
}
