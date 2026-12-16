import com.wulaxy.xueqingime.DictCats;
import com.wulaxy.xueqingime.PinyinEngine;
import java.io.FileInputStream;
import java.util.List;

// 词典分类:网络热词/游戏/科技等可开关、可排序优先级,影响候选。
// 纯逻辑(DictCats)+ 引擎接线(关类消失/基础词保留/排序翻转)。
public class DictCatsSelfTest {
    static void eq(Object a, Object b, String msg) {
        if (!String.valueOf(a).equals(String.valueOf(b))) {
            throw new AssertionError(msg + " 期望=" + b + " 实际=" + a);
        }
    }

    static List<String> texts(List<PinyinEngine.Cand> c) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (PinyinEngine.Cand x : c) out.add(x.text);
        return out;
    }

    public static void main(String[] args) throws Exception {
        // 默认:8 类全开,网络热词第一
        List<DictCats.Entry> d = DictCats.parse(null);
        eq(d.size(), 8, "默认类数");
        eq(d.get(0).id, "net", "默认第一");
        for (DictCats.Entry e : d) eq(e.enabled, true, "默认全开 " + e.id);
        eq(DictCats.encode(d), DictCats.normalize(null), "默认编码稳定");

        // 容错:未知 id 丢弃、重复只留第一次、缺的补后面
        List<DictCats.Entry> p = DictCats.parse("game,xxx,game:0,net:0");
        eq(p.size(), 8, "容错后类数");
        eq(p.get(0).id, "game", "容错第一");
        eq(p.get(0).enabled, true, "重复只留第一次");
        eq(p.get(1).id, "net", "容错第二");
        eq(p.get(1).enabled, false, ":0 是关");
        eq(DictCats.parse("").size(), 8, "空串退默认");
        eq(DictCats.parse("::::").size(), 8, "怪值退默认");

        // 移动:上移/下移一位,到头不动
        String moved = DictCats.move(null, "game", -1);
        eq(DictCats.parse(moved).get(0).id, "game", "游戏上移一位到第一");
        eq(DictCats.move(null, "net", -1), DictCats.normalize(null),
                "第一名上移不动");
        eq(DictCats.move(null, "pro", 1), DictCats.normalize(null),
                "最后一名下移不动");

        // 开关
        String off = DictCats.setEnabled(null, "game", false);
        for (DictCats.Entry e : DictCats.parse(off)) {
            if (e.id.equals("game")) eq(e.enabled, false, "关游戏");
        }
        String on = DictCats.setEnabled(off, "game", true);
        eq(on, DictCats.normalize(null), "重新打开回默认");

        // 优先级加权:越靠前越多,最后一名 0
        if (!(DictCats.boostForRank(0, 8) > DictCats.boostForRank(1, 8)
                && DictCats.boostForRank(7, 8) == 0)) {
            throw new AssertionError("boostForRank 单调性");
        }

        // 引擎:默认全开,游戏/热词/科技整词首选
        PinyinEngine e = new PinyinEngine(new FileInputStream(args[0]));
        e.loadDictCats(new FileInputStream(args[1]));
        if (e.dictCatSize() < 50000) {
            throw new AssertionError("分类标签太少 " + e.dictCatSize());
        }
        String[][] first = {
            {"yuanshen", "原神"}, {"wangzherongyao", "王者荣耀"},
            {"guaiwulieren", "怪物猎人"}, {"juequling", "绝区零"},
            {"xianyanbao", "显眼包"}, {"zhinengti", "智能体"},
            {"weixin", "微信"},
        };
        for (String[] c : first) {
            List<String> t = texts(e.candidates(c[0], 20));
            if (t.isEmpty() || !t.get(0).equals(c[1])) {
                throw new AssertionError(c[0] + " 首选应是 " + c[1]
                        + " 实际 " + t);
            }
        }
        System.out.println("默认全开首选 OK");

        // 关游戏:只靠游戏类进词表的词消失,基础词保留
        e.setDictConfig(DictCats.setEnabled(null, "game", false));
        if (texts(e.candidates("yuanshen", 20)).contains("原神")) {
            throw new AssertionError("关游戏后原神还在");
        }
        if (texts(e.candidates("wangzherongyao", 20)).contains("王者荣耀")) {
            throw new AssertionError("关游戏后王者荣耀还在");
        }
        if (!texts(e.candidates("youxi", 20)).contains("游戏")) {
            throw new AssertionError("关游戏后基础词游戏没了");
        }
        // 展开列表同样受开关影响
        if (texts(e.expandedCandidates("yuanshen")).contains("原神")) {
            throw new AssertionError("关游戏后展开里原神还在");
        }
        System.out.println("关游戏 OK");

        // 关网络热词:显眼包/微信(只靠热词补充进表)消失
        e.setDictConfig(DictCats.setEnabled(null, "net", false));
        if (texts(e.candidates("xianyanbao", 20)).contains("显眼包")) {
            throw new AssertionError("关热词后显眼包还在");
        }
        if (texts(e.candidates("weixin", 20)).contains("微信")) {
            throw new AssertionError("关热词后微信还在(语义:只靠热词类)");
        }
        System.out.println("关网络热词 OK");

        // 排序影响候选:游戏排第一 vs 排最后,原神分数差一档加权
        e.setDictConfig(DictCats.move(null, "game", -1));
        double topScore = -1;
        for (PinyinEngine.Cand c : e.candidates("yuanshen", 20)) {
            if (c.text.equals("原神")) topScore = c.score;
        }
        String last = null;
        for (int i = 0; i < 7; i++) {
            last = DictCats.move(last, "game", 1);
        }
        e.setDictConfig(last);
        double lastScore = -1;
        for (PinyinEngine.Cand c : e.candidates("yuanshen", 20)) {
            if (c.text.equals("原神")) lastScore = c.score;
        }
        if (!(topScore > lastScore)) {
            throw new AssertionError("游戏排第一原神分应更高 top="
                    + topScore + " last=" + lastScore);
        }
        System.out.println("排序加权 OK top=" + topScore
                + " last=" + lastScore);
        System.out.println("DictCatsSelfTest OK");
    }
}
