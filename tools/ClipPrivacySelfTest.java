import com.wulaxy.xueqingime.ClipPrivacy;
import com.wulaxy.xueqingime.PanelLogic;
import java.nio.file.Files;
import java.nio.file.Paths;

/** 剪贴板敏感门控自测:敏感标记跳过、密码框不捕获、密码框面板不露历史并明示。 */
public class ClipPrivacySelfTest {
    static void check(String what, boolean ok) {
        System.out.println(what + " -> " + ok);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object expect) {
        System.out.println(what + " -> " + got);
        if (expect == null ? got != null : !expect.equals(got)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), "UTF-8");
    }

    public static void main(String[] args) throws Exception {
        // 捕获判定:正常捕获;敏感标记跳过;密码框跳过(优先于敏感标记)
        eq("正常内容可捕获", ClipPrivacy.decide(false, false),
                ClipPrivacy.Action.CAPTURE);
        eq("敏感标记跳过", ClipPrivacy.decide(true, false),
                ClipPrivacy.Action.SKIP_SENSITIVE);
        eq("密码框跳过", ClipPrivacy.decide(false, true),
                ClipPrivacy.Action.SKIP_PASSWORD);
        eq("密码框且敏感标记优先报密码框", ClipPrivacy.decide(true, true),
                ClipPrivacy.Action.SKIP_PASSWORD);
        check("正常内容 shouldCapture", ClipPrivacy.shouldCapture(false, false));
        check("敏感标记不捕获", !ClipPrivacy.shouldCapture(true, false));
        check("密码框不捕获", !ClipPrivacy.shouldCapture(false, true));
        check("密码框+敏感都不捕获", !ClipPrivacy.shouldCapture(true, true));

        // Android 13 EXTRA_IS_SENSITIVE:缺失按 false,存在且 true 才算敏感
        check("无 extras 不算敏感", !ClipPrivacy.isSensitiveExtra(false, true));
        check("extras 值为 false 不算敏感", !ClipPrivacy.isSensitiveExtra(true, false));
        check("extras 值为 true 算敏感", ClipPrivacy.isSensitiveExtra(true, true));

        // 密码框面板:不展示历史、有明确提示(不静默)
        check("普通输入框展示历史", ClipPrivacy.showHistory(false));
        check("密码框不展示历史", !ClipPrivacy.showHistory(true));
        eq("普通输入框无提示", ClipPrivacy.panelNotice(false), "");
        String notice = ClipPrivacy.panelNotice(true);
        check("密码框提示非空", !notice.isEmpty());
        check("密码框提示写明不显示历史", notice.contains("密码框")
                && notice.contains("不显示剪贴板历史"));
        check("密码框提示写明不记录密码/验证码",
                notice.contains("不记录密码/验证码"));

        // 系统剪贴板粘贴能力保留(密码管理器复制密码后贴入密码框的习惯)
        check("有系统剪贴板文字可粘贴", ClipPrivacy.systemPasteAllowed(true));
        check("系统剪贴板空不可粘贴", !ClipPrivacy.systemPasteAllowed(false));
        check("编辑面板粘贴在密码框仍保留", PanelLogic.pasteEnabled(true));

        // 源码接线:监听层/补读同一门控,密码框面板分支与隐藏 chrome
        String sync = src("src/com/wulaxy/xueqingime/SyncManager.java");
        check("SyncManager 读取 EXTRA_IS_SENSITIVE",
                sync.contains("ClipDescription.EXTRA_IS_SENSITIVE"));
        check("SyncManager 监听与补读都过 ClipPrivacy",
                sync.contains("ClipPrivacy.shouldCapture(isSensitiveClip(), inPasswordField())"));
        check("SyncManager 提供密码框守卫", sync.contains("setPasswordGuard"));
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        check("ImeService 注入密码框判定",
                ime.contains("sync.setPasswordGuard(this::isPasswordField)"));
        check("ImeService 面板按 ClipPrivacy 决定是否展示历史",
                ime.contains("ClipPrivacy.showHistory(isPasswordField())")
                        && ime.contains("ClipPrivacy.panelNotice(true)"));
        check("密码框面板给粘贴系统剪贴板入口",
                ime.contains("ClipPrivacy.PASTE_LABEL")
                        && ime.contains("ClipPrivacy.systemPasteAllowed("));
        check("密码框隐藏页签/搜索排序 chrome",
                ime.contains("boolean clipBlocked = clipOpen && isPasswordField()")
                        && ime.contains("!clipBlocked"));
        System.out.println("CLIPPRIVACY_SELFTEST_OK");
    }
}
