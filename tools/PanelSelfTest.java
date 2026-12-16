import com.wulaxy.xueqingime.PanelLogic;
import com.wulaxy.xueqingime.Translate;

/** 0.0.8 编辑/翻译面板交互逻辑自测:翻译预填、方向判断、按钮置灰、选区预览。 */
public class PanelSelfTest {
    static void check(String what, boolean ok) {
        System.out.println(what + " -> " + ok);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object expect) {
        System.out.println(what + " -> " + got);
        if (!expect.equals(got)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    public static void main(String[] args) {
        // 翻译预填(0.0.18):只用选中,不拿剪贴板
        eq("取选中原文", PanelLogic.pickText(" 你好 "), "你好");
        eq("无选中空白打字即译", PanelLogic.pickText(null), "");
        eq("选中全空白算没有", PanelLogic.pickText("  \n "), "");

        // 方向自动判断
        check("中文判中→英", Translate.looksChinese("我今天用自己做的输入法说话"));
        check("英文判英→中", !Translate.looksChinese("I used my own keyboard today"));
        check("中英混判中文", Translate.looksChinese("用Paraformer识别"));
        check("纯数字不判中文", !Translate.looksChinese("12345"));

        // 按钮置灰条件
        check("有选中可复制", PanelLogic.copyCutEnabled(true, false));
        check("无选中复制置灰", !PanelLogic.copyCutEnabled(false, false));
        check("密码框复制置灰", !PanelLogic.copyCutEnabled(true, true));
        check("有选中可转繁简", PanelLogic.convertEnabled(true, false));
        check("无选中转繁简置灰", !PanelLogic.convertEnabled(false, false));
        check("密码框转繁简置灰", !PanelLogic.convertEnabled(true, true));
        check("剪贴板有字可粘贴", PanelLogic.pasteEnabled(true));
        check("剪贴板空粘贴置灰", !PanelLogic.pasteEnabled(false));
        check("有译文可上屏", PanelLogic.resultEnabled("hello"));
        check("无译文上屏置灰", !PanelLogic.resultEnabled(""));
        check("译文全空白置灰", !PanelLogic.resultEnabled("  "));

        // 选区预览
        eq("密码框不显示", PanelLogic.previewText("secret", "a", "b", true),
                "密码框 · 内容不显示");
        eq("选中预览", PanelLogic.previewText("你好世界", "", "", false),
                "已选中 4 字：你好世界");
        eq("未选中看前后文", PanelLogic.previewText("", "前面", "后面", false),
                "未选中 · 前面｜后面");
        eq("空输入框", PanelLogic.previewText("", "", "", false), "未选中");
        String longSel = PanelLogic.previewText("字".repeat(100), "", "", false);
        check("长选中截断", longSel.length() < 80 && longSel.endsWith("…"));
        String longBefore = PanelLogic.previewText("", "前".repeat(50), "后", false);
        check("长前文取尾巴", longBefore.contains("…") && longBefore.endsWith("｜后"));

        System.out.println("PANEL_SELFTEST_OK");
    }
}
