import com.wulaxy.xueqingime.CompositionEdit;

/** 组词拼音串可编辑自测:点选落位/插入/退格/选词平移/长串窗口。 */
public class CompositionEditSelfTest {
    static int fail = 0;

    static void eq(String name, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "PASS " : "FAIL ") + name
                + (ok ? "" : " got=" + got + " want=" + want));
        if (!ok) fail++;
    }

    public static void main(String[] args) {
        // 没点过:光标跟随末尾,打字追加、退格删尾
        StringBuilder comp = new StringBuilder("dazi");
        eq("跟随末尾", CompositionEdit.effective(-1, comp.length()), 4);
        int cur = CompositionEdit.insert(comp, -1, 'x');
        eq("末尾插入", comp.toString(), "dazix");
        eq("仍跟随", cur, -1);
        cur = CompositionEdit.backspace(comp, cur);
        eq("末尾退格", comp.toString(), "dazi");

        // 点到 da|zi 之间:插入落中间,退格删光标前
        cur = 2;
        cur = CompositionEdit.insert(comp, cur, 'n');
        eq("中间插入", comp.toString(), "danzi");
        eq("插入后光标", cur, 3);
        cur = CompositionEdit.backspace(comp, cur);
        eq("删光标前", comp.toString(), "dazi");
        eq("退格后光标", cur, 2);

        // 光标在最前:退格不删;在最后:插入追加
        eq("最前退格不删", CompositionEdit.backspace(comp, 0), 0);
        eq("最前退格串不变", comp.toString(), "dazi");
        cur = CompositionEdit.insert(comp, 0, 'x');
        eq("最前插入", comp.toString(), "xdazi");
        eq("最前插入光标", cur, 1);

        // 选候选吃掉前段:光标随剩余平移,不越界
        eq("选词平移", CompositionEdit.afterPick(3, 2, 3), 1);
        eq("选词吃过光标", CompositionEdit.afterPick(1, 2, 3), 0);
        eq("跟随选词仍跟随", CompositionEdit.afterPick(-1, 2, 3), -1);

        // 长串窗口:光标始终在窗口内
        eq("短串窗口0", CompositionEdit.windowStart(4, 2, 14), 0);
        int ws = CompositionEdit.windowStart(30, 2, 14);
        eq("光标靠前窗口", ws, 0);
        ws = CompositionEdit.windowStart(30, 28, 14);
        eq("光标靠后窗口", ws, 16);
        ws = CompositionEdit.windowStart(30, 15, 14);
        eq("光标居中窗口含光标", ws <= 15 && 15 <= ws + 14, true);
        eq("跟随末尾窗口", CompositionEdit.windowStart(30, -1, 14), 16);

        // 点选定位:最近字母间隙
        float[] gaps = {0, 10, 20, 30, 40};
        eq("点最左", CompositionEdit.nearestGap(gaps, -5), 0);
        eq("点中间偏左", CompositionEdit.nearestGap(gaps, 14), 1);
        eq("点中间偏右", CompositionEdit.nearestGap(gaps, 16), 2);
        eq("点最右", CompositionEdit.nearestGap(gaps, 99), 4);

        // 整宽拼音条开窗:宽/字宽向下取整,钳制 12..64
        eq("整宽一窗", CompositionEdit.maxCharsForWidth(300, 10), 30);
        eq("窄屏至少12", CompositionEdit.maxCharsForWidth(50, 10), 12);
        eq("超宽至多64", CompositionEdit.maxCharsForWidth(2000, 10), 64);
        eq("字宽异常兜底", CompositionEdit.maxCharsForWidth(300, 0), 36);
        // 长串整宽窗口含光标(30 字母一窗 30 全露)
        eq("长串全露", CompositionEdit.windowStart(30, -1, 30), 0);
        eq("超长串跟随", CompositionEdit.windowStart(60, -1, 30), 30);

        // 空闲横滑光标:按前后可移动字数钳制,最左/最右不越界
        eq("右滑够位", CompositionEdit.clampCursorSteps(3, 5, 2), 2);
        eq("右滑到末尾", CompositionEdit.clampCursorSteps(3, 2, 5), 2);
        eq("已最右不动", CompositionEdit.clampCursorSteps(3, 0, 4), 0);
        eq("左滑够位", CompositionEdit.clampCursorSteps(5, 3, -2), -2);
        eq("左滑到开头", CompositionEdit.clampCursorSteps(1, 3, -5), -1);
        eq("已最左不动", CompositionEdit.clampCursorSteps(0, 3, -4), 0);
        eq("零步不动", CompositionEdit.clampCursorSteps(3, 3, 0), 0);
        eq("负数长度兜底", CompositionEdit.clampCursorSteps(-1, -1, 3), 0);

        // 空格键横滑门槛 36dp:按住漂移 25dp 不接管(不取消长按
        // 语音),滑满 40dp 才接管;普通键 20dp 照旧
        eq("空格漂移不接管", CompositionEdit.swipeDominant(25f, 2f, 36f), false);
        eq("空格滑满接管", CompositionEdit.swipeDominant(40f, 2f, 36f), true);
        eq("普通键门槛不变", CompositionEdit.swipeDominant(25f, 2f), true);

        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
