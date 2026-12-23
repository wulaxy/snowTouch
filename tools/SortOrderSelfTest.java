import com.wulaxy.xueqingime.EmojiData;
import com.wulaxy.xueqingime.Punct;
import com.wulaxy.xueqingime.SortOrder;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** 表情/符号排序自测:上排排序(常用/时间/自定义/默认),下排分类。 */
public class SortOrderSelfTest {
    static int fail = 0;

    static void eq(String name, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "PASS " : "FAIL ") + name
                + (ok ? "" : " got=" + got + " want=" + want));
        if (!ok) fail++;
    }

    public static void main(String[] args) {
        List<String> items = Arrays.asList("a", "b", "c", "d");
        Map<String, SortOrder.Stat> stats = SortOrder.parse("");
        // c 用 3 次(最近),a 用 1 次,b 用 2 次但更早
        SortOrder.recordUse(stats, "b", 100);
        SortOrder.recordUse(stats, "b", 200);
        SortOrder.recordUse(stats, "a", 300);
        SortOrder.recordUse(stats, "c", 400);
        SortOrder.recordUse(stats, "c", 500);
        SortOrder.recordUse(stats, "c", 600);

        eq("常用按次数", SortOrder.sort(items, SortOrder.MODE_COMMON, stats),
                Arrays.asList("c", "b", "a", "d"));
        eq("时间按最近", SortOrder.sort(items, SortOrder.MODE_TIME, stats),
                Arrays.asList("c", "a", "b", "d"));
        eq("默认原序", SortOrder.sort(items, SortOrder.MODE_DEFAULT, stats),
                items);
        eq("自定义无固定=默认",
                SortOrder.sort(items, SortOrder.MODE_CUSTOM, stats), items);

        // 固定 d 再固定 b:后固定的 b 更靠前,其余默认序
        eq("固定d", SortOrder.togglePin(stats, "d", 700), true);
        eq("固定b", SortOrder.togglePin(stats, "b", 800), true);
        eq("自定义固定在前",
                SortOrder.sort(items, SortOrder.MODE_CUSTOM, stats),
                Arrays.asList("b", "d", "a", "c"));
        eq("取消固定b", SortOrder.togglePin(stats, "b", 900), false);
        eq("取消后只剩d在前",
                SortOrder.sort(items, SortOrder.MODE_CUSTOM, stats),
                Arrays.asList("d", "a", "b", "c"));
        eq("isPinned", SortOrder.isPinned(stats, "d"), true);

        // 序列化往返:次数/时间/固定都保留
        Map<String, SortOrder.Stat> back =
                SortOrder.parse(SortOrder.format(stats));
        eq("往返次数", back.get("c").count, 3);
        eq("往返时间", back.get("c").last, 600L);
        eq("往返固定", back.get("d").pin, 700L);
        eq("往返排序一致",
                SortOrder.sort(items, SortOrder.MODE_COMMON, back),
                Arrays.asList("c", "b", "a", "d"));
        eq("坏JSON不崩", SortOrder.parse("{oops").size(), 0);
        eq("模式钳制", SortOrder.clampMode(99), SortOrder.MODE_COMMON);

        // 分类:常用/最近不是分类
        eq("表情分类数", EmojiData.PANEL_CATEGORIES.length, 10);
        eq("表情分类无最近",
                Arrays.asList(EmojiData.PANEL_CATEGORIES).contains("最近"),
                false);
        eq("表情首类笑脸", EmojiData.PANEL_CATEGORIES[0], "笑脸");
        // 描述表与面板分类同长一一对应(旧偏移取法末项越界崩键盘)
        eq("表情描述同长", EmojiData.PANEL_DESCRIPTIONS.length,
                EmojiData.PANEL_CATEGORIES.length);
        eq("表情描述末项", EmojiData.PANEL_DESCRIPTIONS[
                EmojiData.PANEL_DESCRIPTIONS.length - 1], "颜文字");
        eq("符号分类数", Punct.PANEL_CATEGORY_NAMES.length, 6);
        eq("符号分类序", Arrays.asList(Punct.PANEL_CATEGORY_NAMES),
                Arrays.asList("标点", "数学", "货币单位", "箭头特殊",
                        "希腊", "其他文字"));
        // 标点段打头:数字、逗号句号、书名号;下滑连续不硬拆
        String[] punct = Punct.panelCategorySymbols(0, true);
        List<String> punctList = Arrays.asList(punct);
        eq("标点段首", punct[0], "1");
        eq("标点段逗号", punct[10], "，");
        eq("标点段句号", punct[11], "。");
        eq("标点段书名号左", punct[12], "《");
        eq("标点段书名号右", punct[13], "》");
        String[] punctEn = Punct.panelCategorySymbols(0, false);
        eq("标点段尖括号左", punctEn[12], "<");
        eq("标点段尖括号右", punctEn[13], ">");
        eq("数学段含乘号",
                Arrays.asList(Punct.panelCategorySymbols(1, true))
                        .contains("×"), true);
        eq("货币段含欧元",
                Arrays.asList(Punct.panelCategorySymbols(2, true))
                        .contains("€"), true);
        eq("箭头段含右箭头",
                Arrays.asList(Punct.panelCategorySymbols(3, true))
                        .contains("→"), true);
        eq("希腊段含派",
                Arrays.asList(Punct.panelCategorySymbols(4, true))
                        .contains("π"), true);
        eq("其他文字含假名",
                Arrays.asList(Punct.panelCategorySymbols(5, true))
                        .contains("あ"), true);
        eq("颜文字分类序", Arrays.asList(EmojiData.KAOMOJI_CATEGORIES),
                Arrays.asList("热门","开心","生气","伤心","惊讶","亲吻","打招呼"));
        eq("表情分类序", Arrays.asList(EmojiData.PANEL_CATEGORIES),
                Arrays.asList("笑脸", "人物", "动物", "食物", "活动",
                        "旅行", "物体", "符号", "旗帜", "颜文字"));
        eq("笑脸常用前排", EmojiData.panelCategory(0)[0], "🥰");
        eq("手势常用前排", EmojiData.panelCategory(1)[0], "👍");
        eq("动物常用前排", EmojiData.panelCategory(2)[0], "🐱");
        eq("食物常用前排", EmojiData.panelCategory(3)[0], "🍚");
        eq("旗帜中国旗打头", EmojiData.panelCategory(8)[0], "🇨🇳");
        eq("标点无重复", punctList.size(),
                new java.util.HashSet<>(punctList).size());
        // 全部面板符号与原六类总量一致(不丢符号)
        int panelTotal = 0;
        java.util.Set<String> all = new java.util.HashSet<>();
        for (int i = 0; i < Punct.PANEL_CATEGORY_NAMES.length; i++) {
            for (String sym : Punct.panelCategorySymbols(i, true)) {
                panelTotal++;
                all.add(sym);
            }
        }
        int origTotal = 0;
        for (int i = 0; i < Punct.CATEGORY_NAMES.length; i++) {
            origTotal += Punct.categorySymbols(i, true).length;
        }
        eq("面板符号不丢且扩充", panelTotal > origTotal, true);
        // 同一符号全页只出现一次:总数必须等于去重后集合大小
        eq("面板符号全局无重复", panelTotal, all.size());
        eq("面板符号扩充不丢", all.size() > origTotal, true);
        for (int i = 0; i < Punct.PANEL_CATEGORY_NAMES.length; i++) {
            String[] sec = Punct.panelCategorySymbols(i, true);
            eq("符号段无重复" + i, new java.util.HashSet<>(
                    Arrays.asList(sec)).size(), sec.length);
        }

        // 连续段:每个面板分类都是一段,全量不丢;颜文字整串一项不拆碎
        int emojiTotal = 0;
        for (int i = 0; i < EmojiData.PANEL_CATEGORIES.length; i++) {
            String[] sec = EmojiData.panelCategory(i);
            eq("表情段非空" + i, sec.length > 0, true);
            emojiTotal += sec.length;
        }
        eq("颜文字段是末段", EmojiData.PANEL_CATEGORIES[
                EmojiData.PANEL_CATEGORIES.length - 1], "颜文字");
        eq("颜文字整串不拆", Arrays.asList(EmojiData.KAOMOJI)
                .contains("┬─┬ ノ( ゜-゜ノ)"), true);
        eq("颜文字含空格整串", Arrays.asList(EmojiData.KAOMOJI)
                .contains("(╯°□°）╯︵ ┻━┻"), true);
        eq("表情段总量", emojiTotal > 600, true);
        // 常用前排只重排:每段无重复、总量与生成数据一致
        for (int i = 0; i < EmojiData.PANEL_CATEGORIES.length; i++) {
            String[] sec = EmojiData.panelCategory(i);
            eq("表情段无重复" + i, new java.util.HashSet<>(
                    Arrays.asList(sec)).size(), sec.length);
        }
        eq("表情总量不丢", emojiTotal,
                EmojiData.totalCount() + EmojiData.KAOMOJI.length);
        // 段内排序不改变段内集合(定位/段高不变)
        Map<String, SortOrder.Stat> st2 = SortOrder.parse("");
        SortOrder.recordUse(st2, EmojiData.KAOMOJI[5], 100);
        List<String> kao = SortOrder.sort(
                Arrays.asList(EmojiData.KAOMOJI),
                SortOrder.MODE_COMMON, st2);
        eq("颜文字段内排序首位", kao.get(0), EmojiData.KAOMOJI[5]);
        eq("颜文字段内排序不丢", kao.size(), EmojiData.KAOMOJI.length);

        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAIL");
        if (fail > 0) System.exit(1);
    }
}
