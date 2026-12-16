import com.wulaxy.xueqingime.EmojiData;
import com.wulaxy.xueqingime.S2T;
import com.wulaxy.xueqingime.Translate;
import java.io.FileInputStream;
import java.util.Arrays;

public class V12SelfTest {
    static void eq(String what, String got, String expect) {
        System.out.println(what + " -> " + got);
        if (!got.equals(expect)) {
            throw new AssertionError(what + " 应是 " + expect + " 实际 " + got);
        }
    }

    static void checkSearch(String q, String expect) {
        java.util.List<String> r = EmojiData.search(q);
        System.out.println("搜索「" + q + "」-> " + r.size() + " 个,前5=" 
                + r.subList(0, Math.min(5, r.size())));
        if (!r.contains(expect)) {
            throw new AssertionError("搜索「" + q + "」应含 " + expect);
        }
    }

    public static void main(String[] args) throws Exception {
        S2T s2t = new S2T(new FileInputStream(args[0]));
        System.out.println("opencc 条目=" + s2t.size());
        // 简->繁:整词与词组级(头发/发展靠词组表区分发)
        eq("简体中文", s2t.toTraditional("简体中文"), "簡體中文");
        eq("输入法", s2t.toTraditional("输入法"), "輸入法");
        eq("头发", s2t.toTraditional("头发"), "頭髮");
        eq("发展", s2t.toTraditional("发展"), "發展");
        eq("干燥", s2t.toTraditional("干燥"), "乾燥");
        eq("软件和网络", s2t.toTraditional("软件和网络"), "軟件和網絡");
        eq("我爱你", s2t.toTraditional("我爱你"), "我愛你");
        // 繁->简
        eq("簡體中文", s2t.toSimplified("簡體中文"), "简体中文");
        eq("輸入法", s2t.toSimplified("輸入法"), "输入法");
        eq("頭髮", s2t.toSimplified("頭髮"), "头发");
        eq("發展", s2t.toSimplified("發展"), "发展");
        // 非中文原样
        eq("hello123", s2t.toTraditional("hello123"), "hello123");

        // 表情:数量、含👍🥰、不含😂😅
        int total = EmojiData.totalCount();
        String all = String.join(" ", EmojiData.FACES) + String.join(" ", EmojiData.HANDS)
                + EmojiData.COMMON;
        System.out.println("emoji 总数=" + total);
        if (total < 1500) throw new AssertionError("emoji 应1500+(CLDR),实际" + total);
        if (!all.contains("👍") || !all.contains("🥰")) {
            throw new AssertionError("应含👍🥰");
        }
        if (all.contains("😂") || all.contains("😅")) {
            throw new AssertionError("不该收😂😅");
        }
        if (EmojiData.KAOMOJI.length < 10) throw new AssertionError("颜文字太少");
        // 表情搜索(0.0.10):中文关键词过滤,类目词可搜,不出😂😅
        checkSearch("开心", "😊");
        checkSearch("爱心", "❤️");
        checkSearch("大拇指", "👍");
        checkSearch("猫", "🐱");
        checkSearch("吃", "🍚");
        checkSearch("动物", "🐶");
        checkSearch("活动", "⚽");
        checkSearch("符号", "⭐");
        checkSearch("旗帜", "🚩");
        checkSearch("喜笑颜开", "🥰");
        java.util.List<String> laugh = EmojiData.search("笑");
        if (laugh.contains("😂") || laugh.contains("😅")) {
            throw new AssertionError("搜索不该出😂😅");
        }
        if (!EmojiData.search("").isEmpty()) throw new AssertionError("空查询应为空");
        if (EmojiData.CATEGORIES.length != EmojiData.CATEGORY_ICONS.length) {
            throw new AssertionError("类目与图标数不一致");
        }

        // 翻译方向判断
        if (!Translate.looksChinese("你好世界")) throw new AssertionError("中文判断错");
        if (Translate.looksChinese("hello world")) throw new AssertionError("英文判断错");
        if (!Translate.looksChinese("用Paraformer识别")) throw new AssertionError("中英混判断错");

        System.out.println("V12_SELFTEST_OK");
    }
}
