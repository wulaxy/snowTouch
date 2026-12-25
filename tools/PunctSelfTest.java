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

        // 上滑标点映射(豆包序 A 行 -/:;()~'" / Z 行 @_#&?!… / 底行 <>) 与全半角同槽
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

        // 0.0.74 数字键单独一排,每页 48 槽(数字上滑 10 + Q 10 + A 9 + Z 7 + 数字下滑 10 + 底行《》2 槽)
        eq("页数", String.valueOf(Punct.pageCount()), "4");
        String[] names = {"常用·标点·数学", "数学·货币", "箭头·希腊", "希腊"};
        for (int i = 0; i < names.length; i++) {
            eq("第" + (i + 1) + "页名", Punct.pageName(i), names[i]);
        }
        eq("下一页", String.valueOf(Punct.nextPage(0)), "1");
        eq("下一页回绕", String.valueOf(Punct.nextPage(3)), "0");
        eq("上一页", String.valueOf(Punct.prevPage(1)), "0");
        eq("上一页回绕", String.valueOf(Punct.prevPage(0)), "3");
        int walk = 0;
        for (int i = 0; i < Punct.pageCount(); i++) walk = Punct.nextPage(walk);
        eq("连翻下一页一圈回原地", String.valueOf(walk), "0");
        for (int i = 0; i < Punct.pageCount(); i++) walk = Punct.prevPage(walk);
        eq("连翻上一页一圈回原地", String.valueOf(walk), "0");

        // 每页五行:数字上滑 10、Q 上滑 10、A 上滑 9、Z 上滑 7、数字下滑 10
        // 同一槽位中英全/半角对应(zh == map(en, true)),全部页全局无重复
        Map<String, String> slotOf = new HashMap<>();
        int poolSize = 0;
        for (int page = 0; page < Punct.pageCount(); page++) {
            String[] zhSlots = Punct.pageSlots(page, true);
            String[] enSlots = Punct.pageSlots(page, false);
            eq("第" + (page + 1) + "页槽数", String.valueOf(zhSlots.length), "48");
            eq("常量槽数", String.valueOf(Punct.SLOTS_PER_PAGE), "48");
            for (int i = 0; i < zhSlots.length; i++) {
                eq("全半角同槽 " + page + "/" + i,
                        zhSlots[i], Punct.map(enSlots[i], true));
            }
            for (boolean zh : new boolean[]{true, false}) {
                String[][] rows = Punct.pageRows(page, zh);
                if (rows.length != 5 || rows[0].length != 10
                        || rows[1].length != 10 || rows[2].length != 9
                        || rows[3].length != 7 || rows[4].length != 10) {
                    throw new AssertionError("第" + page + "页行列应是 10/10/9/7/10");
                }
                String[] slots = Punct.pageSlots(page, zh);
                String[] joined = new String[48];
                System.arraycopy(rows[2], 0, joined, 0, 9);
                System.arraycopy(rows[3], 0, joined, 9, 7);
                String[] bottom = Punct.bottomUps(page, zh);
                joined[16] = bottom[0];
                joined[17] = bottom[1];
                System.arraycopy(rows[1], 0, joined, 18, 10);
                System.arraycopy(rows[0], 0, joined, 28, 10);
                System.arraycopy(rows[4], 0, joined, 38, 10);
                if (!Arrays.equals(joined, slots)) {
                    throw new AssertionError("第" + page + "页槽位拼不回去");
                }
                String[] digitUp = Punct.digitUps(page, zh);
                String[] digitDown = Punct.digitDowns(page, zh);
                String[] qUp = Punct.qUps(page, zh);
                String[] aUp = Punct.aUps(page, zh);
                String[] zUp = Punct.zUps(page, zh);
                if (!Arrays.equals(digitUp, rows[0])
                        || !Arrays.equals(digitDown, rows[4])
                        || !Arrays.equals(qUp, rows[1])
                        || !Arrays.equals(aUp, rows[2])
                        || !Arrays.equals(zUp, rows[3])) {
                    throw new AssertionError("第" + page + "页分行取值不一致");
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
        // 中文同槽全角对应,空格左右两键上滑《》/<>;Q 行接标点,
        // 数字键上滑/下滑各一排接后续符号,顺序不乱
        String[] doubaoEnA = {"-", "/", ":", ";", "(", ")", "~", "'", "\""};
        String[] doubaoZhA = {"—", "、", "：", "；", "（", "）", "～", "‘", "“"};
        String[] doubaoEnZ = {"@", "_", "#", "&", "?", "!", "…"};
        String[] doubaoZhZ = {"@", "——", "#", "&", "？", "！", "…"};
        for (int i = 0; i < 9; i++) {
            eq("豆包A行英文" + i, Punct.symbolAt(0, 2, i, false), doubaoEnA[i]);
            eq("豆包A行中文" + i, Punct.symbolAt(0, 2, i, true), doubaoZhA[i]);
        }
        for (int i = 0; i < 7; i++) {
            eq("豆包Z行英文" + i, Punct.symbolAt(0, 3, i, false), doubaoEnZ[i]);
            eq("豆包Z行中文" + i, Punct.symbolAt(0, 3, i, true), doubaoZhZ[i]);
        }
        eq("1页逗号键上滑中文", Punct.bottomUps(0, true)[0], "《");
        eq("1页句号键上滑中文", Punct.bottomUps(0, true)[1], "》");
        eq("1页逗号键上滑英文", Punct.bottomUps(0, false)[0], "<");
        eq("1页句号键上滑英文", Punct.bottomUps(0, false)[1], ">");
        // 第 0 页 Q 行 10 个符号与数字上/下滑:0.0.75 按常用度/中英相关性筛选,
        // 整排钉死顺序,中英同槽全/半角对应;不常用括号/几何不进键面第一页
        String[] qEnAll = {"{", "}", "[", "]", "\\", "$", "%", "*", "=", "+"};
        String[] qZhAll = {"｛", "｝", "【", "】", "＼", "￥", "%", "*", "=", "+"};
        String[] qEn = Punct.pageRows(0, false)[1];
        String[] qZh = Punct.pageRows(0, true)[1];
        for (int i = 0; i < 10; i++) {
            eq("Q行英文" + i, qEn[i], qEnAll[i]);
            eq("Q行中文" + i, qZh[i], qZhAll[i]);
        }
        String[] dEn = Punct.digitUps(0, false);
        String[] dZh = Punct.digitUps(0, true);
        String[] dEnAll = {"|", "`", "×", "÷", "±", "≠", "≈", "≤", "≥", "∞"};
        String[] dZhAll = {"｜", "·", "×", "÷", "±", "≠", "≈", "≤", "≥", "∞"};
        for (int i = 0; i < 10; i++) {
            eq("数字上滑英文" + i, dEn[i], dEnAll[i]);
            eq("数字上滑中文" + i, dZh[i], dZhAll[i]);
        }
        String[] ddEn = Punct.digitDowns(0, false);
        String[] ddZh = Punct.digitDowns(0, true);
        String[] ddEnAll = {"√", "℃", "°", "€", "£", "¢", "←", "→", "↑", "↓"};
        for (int i = 0; i < 10; i++) {
            eq("数字下滑英文" + i, ddEn[i], ddEnAll[i]);
            eq("数字下滑中文" + i, ddZh[i], ddEnAll[i]);
        }
        for (String bad : new String[]{"「", "」", "『", "』", "〈", "〉", "〖", "〗",
                "〔", "〕", "△", "▲", "□", "■"}) {
            for (int page = 0; page < Punct.pageCount(); page++) {
                for (String sym : Punct.pageSlots(page, true)) {
                    if (bad.equals(sym) && page == 0) {
                        throw new AssertionError("不常用括号/几何不该进键面第一页: " + bad);
                    }
                }
            }
        }

        // 数学/货币/箭头/希腊符号一个不少(中英一致的类目)
        String[] allZh = new String[148];
        int n = 0;
        for (int page = 0; page < Punct.pageCount(); page++) {
            for (String sym : Punct.pageSlots(page, true)) {
                if (!sym.isEmpty()) allZh[n++] = sym;
            }
        }
        for (String sym : new String[]{"｛", "｝", "【", "】", "＼", "￥", "｜", "·",
                "「", "」", "『", "』", "《", "》", "〖", "〗",
                "×", "÷", "≠", "≈", "≤", "≥",
                "∞", "√", "€", "£", "¢", "₩", "₽", "₹", "₺", "฿", "°", "℃", "℉",
                "‰", "№", "℡", "§", "㎡", "㎏", "←", "→", "↑", "↓", "↔",
                "↕", "★", "☆", "♥", "♠", "♣", "♦", "♪", "♫", "✓", "✗",
                "©", "®", "™", "α", "β", "γ", "δ", "ε", "ζ", "η", "θ",
                "ι", "κ", "π", "ω", "Δ", "Ω"}) {
            if (!contains(allZh, sym)) throw new AssertionError("符号池缺 " + sym);
        }
        // 最后一页只有希腊尾巴 4 个(ψ ω Δ Ω),后面空槽
        eq("末页首槽", Punct.pageSlots(3, true)[0], "ψ");
        eq("末页第2槽", Punct.pageSlots(3, true)[1], "ω");
        eq("末页第3槽", Punct.pageSlots(3, true)[2], "Δ");
        eq("末页第4槽", Punct.pageSlots(3, true)[3], "Ω");
        eq("末页空槽", Punct.pageSlots(3, true)[4], "");
        eq("末页末槽空", Punct.pageSlots(3, true)[47], "");
        // 越界安全
        eq("越界行", Punct.symbolAt(0, 5, 0, true), "");
        eq("越界列", Punct.symbolAt(0, 0, 99, true), "");
        // 长按中英键临时翻转符号语言
        eq("符号语言常态中", String.valueOf(Punct.symbolChinese(true, false)), "true");
        eq("符号语言临时翻英", String.valueOf(Punct.symbolChinese(true, true)), "false");
        eq("符号语言常态英", String.valueOf(Punct.symbolChinese(false, false)), "false");
        eq("符号语言临时翻中", String.valueOf(Punct.symbolChinese(false, true)), "true");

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
