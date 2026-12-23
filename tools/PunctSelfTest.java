import com.wulaxy.xueqingime.Punct;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class PunctSelfTest {
    static void eq(String what, String got, String expect) {
        System.out.println(what + " -> " + got);
        if (!got.equals(expect)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    static boolean contains(String[] row, String s) {
        return Arrays.asList(row).contains(s);
    }

    public static void main(String[] args) {
        // 底行逗号/句号
        eq("中文逗号", Punct.comma(true), "，");
        eq("英文逗号", Punct.comma(false), ",");
        eq("中文句号", Punct.period(true), "。");
        eq("英文句号", Punct.period(false), ".");

        // 上滑标点映射(豆包序 A 行 -/:;()~'" / Z 行 @_#&?!… / 底行 <>)
        eq("上滑!中文", Punct.map("!", true), "！");
        eq("上滑!英文", Punct.map("!", false), "!");
        eq("上滑(中文", Punct.map("(", true), "（");
        eq("上滑)英文", Punct.map(")", false), ")");
        eq("上滑$中文", Punct.map("$", true), "￥");
        eq("上滑-中文", Punct.map("-", true), "—");
        eq("上滑_中文", Punct.map("_", true), "——");
        eq("上滑[中文", Punct.map("[", true), "【");
        eq("上滑]英文", Punct.map("]", false), "]");
        eq("上滑{中文", Punct.map("{", true), "｛");
        eq("上滑'中文", Punct.map("'", true), "‘");
        eq("上滑\"中文", Punct.map("\"", true), "“");
        eq("上滑/中文", Punct.map("/", true), "、");
        eq("逗号键上滑中文", Punct.map("<", true), "《");
        eq("句号键上滑英文", Punct.map(">", false), ">");
        // 通用符号不变
        for (String s : new String[]{"1", "0", "@", "#", "%", "^", "&", "*", "+", "="}) {
            eq("通用" + s, Punct.map(s, true), s);
            eq("通用en" + s, Punct.map(s, false), s);
        }

        // 符号翻页层:最上面一排固定 1-0,符号在下面两排加
        // 空格左右两键里翻,每页 18 槽,共 9 页
        eq("页数", String.valueOf(Punct.pageCount()), "9");
        String[] names = {"常用", "标点", "标点·数学", "数学·货币",
                "货币单位", "货币·箭头", "箭头·希腊", "希腊", "希腊"};
        for (int i = 0; i < names.length; i++) {
            eq("第" + (i + 1) + "页名", Punct.pageName(i), names[i]);
        }
        eq("下一页", String.valueOf(Punct.nextPage(0)), "1");
        eq("下一页回绕", String.valueOf(Punct.nextPage(8)), "0");
        eq("上一页", String.valueOf(Punct.prevPage(1)), "0");
        eq("上一页回绕", String.valueOf(Punct.prevPage(0)), "8");
        int walk = 0;
        for (int i = 0; i < Punct.pageCount(); i++) walk = Punct.nextPage(walk);
        eq("连翻下一页一圈回原地", String.valueOf(walk), "0");
        for (int i = 0; i < Punct.pageCount(); i++) walk = Punct.prevPage(walk);
        eq("连翻上一页一圈回原地", String.valueOf(walk), "0");

        // 每页第一行永远固定数字 1-0,翻页不动
        for (int page = 0; page < Punct.pageCount(); page++) {
            for (boolean zh : new boolean[]{true, false}) {
                String[] top = Punct.pageRows(page, zh)[0];
                if (!Arrays.equals(top, Punct.DIGITS)) {
                    throw new AssertionError("第" + page + "页顶排不是固定数字");
                }
            }
        }
        eq("任意页Q上滑", Punct.symbolAt(4, 0, 0, true), "1");
        eq("任意页P上滑", Punct.symbolAt(8, 0, 9, false), "0");

        // 全局无重复:同一模式内符号池每个符号只占一个槽位(固定数字除外)。
        // 中英同槽位是同一符号的两种样子(！/!);、中文在 A 行、
        // 英文在标点页,同字形不同槽跨模式不算重复。
        // 底行 ，。/,. 本身不进池。最后一页尾部允许空槽。
        Map<String, String> slotOf = new HashMap<>();
        int poolSize = 0;
        for (int page = 0; page < Punct.pageCount(); page++) {
            for (boolean zh : new boolean[]{true, false}) {
                String[][] rows = Punct.pageRows(page, zh);
                if (rows.length != 3 || rows[0].length != 10
                        || rows[1].length != 9 || rows[2].length != 7) {
                    throw new AssertionError("第" + page + "页行列应是 10/9/7");
                }
                String[] slots = Punct.pageSlots(page, zh);
                if (slots.length != 18) {
                    throw new AssertionError("第" + page + "页应 18 槽");
                }
                // pageRows 第二、三行 + bottomUps 必须拼回 pageSlots
                String[] bottom = Punct.bottomUps(page, zh);
                String[] joined = new String[18];
                System.arraycopy(rows[1], 0, joined, 0, 9);
                System.arraycopy(rows[2], 0, joined, 9, 7);
                joined[16] = bottom[0];
                joined[17] = bottom[1];
                if (!Arrays.equals(joined, slots)) {
                    throw new AssertionError("第" + page + "页槽位拼不回去");
                }
                for (int i = 0; i < slots.length; i++) {
                    String sym = slots[i];
                    if (sym.isEmpty()) {
                        if (page != Punct.pageCount() - 1) {
                            throw new AssertionError("第" + page + "页有空槽");
                        }
                        continue;
                    }
                    if (zh) poolSize++;
                    String slot = page + "/" + i;
                    String prev = slotOf.putIfAbsent((zh ? "zh" : "en") + sym, slot);
                    if (prev != null && !prev.equals(slot)) {
                        throw new AssertionError("符号重复: " + sym
                                + " 同时在槽位 " + prev + " 和 " + slot);
                    }
                }
            }
        }
        eq("符号池大小", String.valueOf(poolSize), "148");
        for (String sym : new String[]{"，", ",", "。", "."}) {
            if (slotOf.containsKey("zh" + sym) || slotOf.containsKey("en" + sym)) {
                throw new AssertionError("底行符号进了符号池: " + sym);
            }
        }
        System.out.println("全局符号槽位(中英分开计) " + slotOf.size() + " 个,无重复");

        // 第 1 页常用:豆包序整排钉死(A 行 -/:;()~'"、Z 行 @_#&?!…),
        // 中文同槽全角对应,空格左右两键上滑《》/<>
        String[] doubaoEnA = {"-", "/", ":", ";", "(", ")", "~", "'", "\""};
        String[] doubaoZhA = {"—", "、", "：", "；", "（", "）", "～", "‘", "“"};
        String[] doubaoEnZ = {"@", "_", "#", "&", "?", "!", "…"};
        String[] doubaoZhZ = {"@", "——", "#", "&", "？", "！", "…"};
        for (int i = 0; i < 9; i++) {
            eq("豆包A行英文" + i, Punct.symbolAt(0, 1, i, false), doubaoEnA[i]);
            eq("豆包A行中文" + i, Punct.symbolAt(0, 1, i, true), doubaoZhA[i]);
        }
        for (int i = 0; i < 7; i++) {
            eq("豆包Z行英文" + i, Punct.symbolAt(0, 2, i, false), doubaoEnZ[i]);
            eq("豆包Z行中文" + i, Punct.symbolAt(0, 2, i, true), doubaoZhZ[i]);
        }
        eq("1页逗号键上滑中文", Punct.bottomUps(0, true)[0], "《");
        eq("1页句号键上滑中文", Punct.bottomUps(0, true)[1], "》");
        eq("1页逗号键上滑英文", Punct.bottomUps(0, false)[0], "<");
        eq("1页句号键上滑英文", Punct.bottomUps(0, false)[1], ">");
        // 第 2 页标点:豆包第一页没有的其余标点在下面两排,不再占顶排
        String[] zh2 = Punct.pageSlots(1, true);
        String[] en2 = Punct.pageSlots(1, false);
        for (String sym : new String[]{"”", "’", "·", "\\", "￥", "%", "^",
                "*", "=", "+", "【", "】", "「", "」", "『", "』", "〈", "〉"}) {
            if (!contains(zh2, sym)) throw new AssertionError("2页中文缺 " + sym);
        }
        for (String sym : new String[]{"{", "}", "、", "\\", "$", "%", "^",
                "*", "=", "+", "[", "]", "「", "」", "`", "|", "〈", "〉"}) {
            if (!contains(en2, sym)) throw new AssertionError("2页英文缺 " + sym);
        }
        // 数学/货币/箭头/希腊符号一个不少(中英一致的类目)
        String[] allZh = new String[148];
        int n = 0;
        for (int page = 0; page < Punct.pageCount(); page++) {
            for (String sym : Punct.pageSlots(page, true)) {
                if (!sym.isEmpty()) allZh[n++] = sym;
            }
        }
        for (String sym : new String[]{"×", "÷", "≠", "≈", "≤", "≥", "∞", "√",
                "€", "£", "¢", "₩", "₽", "₹", "₺", "฿", "°", "℃", "℉",
                "‰", "№", "℡", "§", "㎡", "㎏", "←", "→", "↑", "↓", "↔",
                "↕", "★", "☆", "♥", "♠", "♣", "♦", "♪", "♫", "✓", "✗",
                "©", "®", "™", "α", "β", "γ", "δ", "ε", "ζ", "η", "θ",
                "ι", "κ", "π", "ω", "Δ", "Ω"}) {
            if (!contains(allZh, sym)) throw new AssertionError("符号池缺 " + sym);
        }
        // 最后一页只有希腊尾巴 4 个,后面空槽
        eq("末页首槽", Punct.pageSlots(8, true)[0], "ψ");
        eq("末页空槽", Punct.pageSlots(8, true)[17], "");
        // 越界安全
        eq("越界行", Punct.symbolAt(0, 5, 0, true), "");
        eq("越界列", Punct.symbolAt(0, 0, 99, true), "");

        // 独立符号页分类:六类齐全,常用含数字与《》,总数无重复
        eq("符号页类目数", String.valueOf(Punct.CATEGORY_NAMES.length), "6");
        java.util.Set<String> catAll = new java.util.HashSet<>();
        int catTotal = 0;
        for (int cat = 0; cat < Punct.CATEGORY_NAMES.length; cat++) {
            for (String sym : Punct.categorySymbols(cat, true)) {
                catTotal++;
                if (!catAll.add(sym)) {
                    throw new AssertionError("符号页重复 " + sym);
                }
            }
        }
        eq("符号页总数", String.valueOf(catTotal), "158");
        if (!contains(Punct.categorySymbols(0, true), "《")) {
            throw new AssertionError("符号页常用缺《");
        }

        // 独立符号页扩充:ASCII 标点全集两种模式都能找到(含 / \\|~`),
        // 下滑六大段不硬拆小类,同一符号全页只出现一次不重复凑数
        String ascii = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";
        for (boolean zh : new boolean[]{true, false}) {
            java.util.Set<String> panelAll = new java.util.HashSet<>();
            int panelTotal = 0;
            for (int i = 0; i < Punct.PANEL_CATEGORY_NAMES.length; i++) {
                for (String sym : Punct.panelCategorySymbols(i, zh)) {
                    panelTotal++;
                    if (!panelAll.add(sym)) {
                        throw new AssertionError("符号页跨段重复 " + sym);
                    }
                }
            }
            eq("符号页六大段", String.valueOf(
                    Punct.PANEL_CATEGORY_NAMES.length), "6");
            // 标点段打头:数字、逗号句号、书名号/尖括号
            String[] punctSec = Punct.panelCategorySymbols(0, zh);
            eq("标点段首", punctSec[0], "1");
            if (!contains(punctSec, zh ? "《" : "<")
                    || !contains(punctSec, zh ? "》" : ">")) {
                throw new AssertionError("标点段缺书名号/尖括号");
            }
            for (char c : ascii.toCharArray()) {
                if (!panelAll.contains(String.valueOf(c))) {
                    throw new AssertionError("面板缺 ASCII " + c
                            + (zh ? "(中文)" : "(英文)"));
                }
            }
            for (String sym : new String[]{"/", "\\", "／", "＼", "。", "，",
                    "①", "Α", "Ω", "≦", "½", "☀", "♞", "⇑", "⟶"}) {
                if (!panelAll.contains(sym)) {
                    throw new AssertionError("面板缺 " + sym);
                }
            }
            System.out.println((zh ? "中文" : "英文") + "面板符号 "
                    + panelTotal + " 个");
            if (panelTotal < 400) {
                throw new AssertionError("面板符号太少 " + panelTotal);
            }
        }

        System.out.println("PUNCT_SELFTEST_OK");
    }
}
