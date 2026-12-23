import com.wulaxy.xueqingime.CategoryPicker;

/** 分类选择框自测:中间固定框,滑入框中心选中,松手吸附居中。 */
public class CategoryPickerSelfTest {
    static void eq(String name, Object got, Object want) {
        if (!want.equals(got)) {
            throw new AssertionError(name + " got=" + got + " want=" + want);
        }
    }

    public static void main(String[] args) {
        // 视口 300px,格 68px,8 个表情分类
        int vw = 300, item = 68, n = 8;
        eq("两端留白", CategoryPicker.sidePad(vw, item), 116);
        // 首分类居中时 scrollX=0,尾分类居中时到尽头
        eq("首分类居中", CategoryPicker.scrollXFor(0, n, vw, item), 0);
        eq("尾分类居中", CategoryPicker.scrollXFor(7, n, vw, item),
                CategoryPicker.maxScroll(n, vw, item));
        eq("最大滚动", CategoryPicker.maxScroll(n, vw, item), 7 * item);
        // 每个分类吸附位置正好让它落在框中心
        for (int i = 0; i < n; i++) {
            int x = CategoryPicker.scrollXFor(i, n, vw, item);
            eq("吸附居中" + i, CategoryPicker.nearest(x, n, vw, item), i);
            int center = CategoryPicker.centerX(
                    i, CategoryPicker.sidePad(vw, item), item);
            eq("框中心对齐" + i, center - x, vw / 2);
        }
        // 横滑过半格才换选中:滑入框中心哪个选哪个
        int x2 = CategoryPicker.scrollXFor(2, n, vw, item);
        eq("未过半仍是2",
                CategoryPicker.nearest(x2 + item / 2 - 1, n, vw, item), 2);
        eq("过半变3",
                CategoryPicker.nearest(x2 + item / 2 + 1, n, vw, item), 3);
        eq("往回滑过半变1",
                CategoryPicker.nearest(x2 - item / 2 - 1, n, vw, item), 1);
        // 两端钳制:滑过头不越界
        eq("左过头钳首", CategoryPicker.nearest(-500, n, vw, item), 0);
        eq("右过头钳尾", CategoryPicker.nearest(99999, n, vw, item), 7);
        // 5 个符号分类同理
        for (int i = 0; i < 5; i++) {
            int x = CategoryPicker.scrollXFor(i, 5, vw, item);
            eq("符号吸附" + i, CategoryPicker.nearest(x, 5, vw, item), i);
        }
        eq("符号尾居中", CategoryPicker.scrollXFor(4, 5, vw, item),
                4 * item);
        // 选项格至少与选框同宽:选框内只完整显示一项(不再露邻项半截字)
        try {
            String src = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get(
                            "src/com/wulaxy/xueqingime/SwipePickView.java")),
                    "UTF-8");
            eq("选项格>=选框宽", src.contains(
                    "this.cellWDp = Math.max(itemWDp, this.boxWDp)"), true);
            eq("格宽统一用于布局", src.contains("dp(cellWDp)"), true);
            eq("初始选中吸进框", src.contains("setSelectedInternal(index, true)"),
                    true);
            eq("布局后再回正", src.contains("protected void onLayout")
                    && src.contains("center(selected, false)"), true);
            eq("松手吸附最近项", src.contains("snapToSelected")
                    && src.contains("center(selected, true)"), true);
            eq("无下划线选框",
                    src.contains("~android.graphics.Paint.UNDERLINE_TEXT_FLAG"),
                    true);
        } catch (java.io.IOException e) {
            throw new AssertionError("读 SwipePickView 失败:" + e);
        }
        // 窄视口(格比视口还宽)不崩
        eq("窄视口留白", CategoryPicker.sidePad(50, item), 0);
        eq("窄视口最近", CategoryPicker.nearest(0, n, 50, item), 0);
        System.out.println("CATEGORYPICKER OK");
    }
}
