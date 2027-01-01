import com.wulaxy.xueqingime.GridA11y;
import java.nio.file.Files;
import java.nio.file.Paths;

/** P2-3 无障碍自测:表情/符号可见项 contentDescription 文案与网格虚拟节点接线。 */
public class GridA11ySelfTest {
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
        eq("表情未固定文案", GridA11y.emojiDescription("😀", false, false),
                "表情 😀");
        eq("表情已固定文案", GridA11y.emojiDescription("😀", false, true),
                "表情 😀（已固定）");
        eq("颜文字文案", GridA11y.emojiDescription("(・ω・)", true, false),
                "颜文字 (・ω・)");
        eq("颜文字已固定", GridA11y.emojiDescription("(・ω・)", true, true),
                "颜文字 (・ω・)（已固定）");
        eq("符号未固定文案", GridA11y.symbolDescription("，", false),
                "符号 ，");
        eq("符号已固定文案", GridA11y.symbolDescription("，", true),
                "符号 ，（已固定）");
        check("空项也不抛", GridA11y.emojiDescription(null, false, false)
                .startsWith("表情"));
        check("格子与视口有交集算可见",
                GridA11y.visibleInViewport(-10, 20, 100));
        check("格子完全在上方不可见",
                !GridA11y.visibleInViewport(-20, 20, 100));
        check("格子完全在下方不可见",
                !GridA11y.visibleInViewport(100, 20, 100));
        check("格子顶部贴底边仍可见",
                GridA11y.visibleInViewport(90, 20, 100));
        check("零高/零视口不可见",
                !GridA11y.visibleInViewport(0, 0, 100)
                        && !GridA11y.visibleInViewport(0, 20, 0));

        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        int providers = ime.split("getAccessibilityNodeProvider\\(\\)", -1).length - 1;
        check("表情/符号两个网格都提供无障碍虚拟节点", providers >= 2);
        int important = ime.split(
                "setImportantForAccessibility\\(IMPORTANT_FOR_ACCESSIBILITY_YES\\)",
                -1).length - 1;
        check("两个网格都对无障碍可见", important >= 2);
        check("网格可见项用 GridA11y 生成描述",
                ime.contains("GridA11y.emojiDescription(")
                        && ime.contains("GridA11y.symbolDescription(")
                        && ime.contains("GridA11y.visibleInViewport("));
        check("网格只暴露可见格并支持点击/长按",
                ime.contains("collectVisibleCells()")
                        && ime.contains("cellById(id)")
                        && ime.contains("onPick.accept(item)")
                        && ime.contains("onLongPick.accept(item)"));
        String provider = src(
                "src/com/wulaxy/xueqingime/GridAccessibilityProvider.java");
        check("虚拟节点带 contentDescription",
                provider.contains("setContentDescription(cell.description)"));
        check("虚拟节点支持无障碍点击/长按",
                provider.contains("ACTION_CLICK") && provider.contains("ACTION_LONG_CLICK"));
        System.out.println("GRIDA11Y_SELFTEST_OK");
    }
}
