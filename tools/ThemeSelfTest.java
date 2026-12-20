import com.wulaxy.xueqingime.Theme;

import java.nio.file.Files;
import java.nio.file.Paths;

/** 主题与热区回归:色板唯一来源、热区下限、逻辑文档在位。 */
public class ThemeSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        ok(Theme.MIN_TOUCH_DP >= 40, "小图标热区下限 40dp");
        ok(Theme.CAND_TOUCH_H_DP >= 38, "候选热区高 38dp");
        String ime = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/ImeService.java")), "UTF-8");
        String settings = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/SettingsActivity.java")), "UTF-8");
        ok(ime.contains("Theme.BLUE") && settings.contains("Theme.BLUE"),
                "键盘与设置共用 Theme 色板");
        ok(!ime.contains("0xFF42597A"), "旧图标色已收进 Theme.ICON");
        ok(ime.contains("Theme.MIN_TOUCH_DP"), "清除钮热区走下限");
        String doc = new String(Files.readAllBytes(
                Paths.get("docs/LOGIC.md")), "UTF-8");
        for (String s : new String[]{"打字", "语音两档", "完全体备份",
                "点击热区", "审计清单"}) {
            ok(doc.contains(s), "逻辑文档含:" + s);
        }
        System.out.println("ThemeSelfTest OK " + checks + " 项");
    }
}
