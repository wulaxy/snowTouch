import com.wulaxy.xueqingime.Shuangpin;

/** 双拼解析纯逻辑自测:小鹤/自然码/微软基本音节、多音节、末键与边界。 */
public class ShuangpinSelfTest {
    static void eq(String got, String want, String msg) {
        if (!want.equals(got)) {
            throw new AssertionError(msg + ": got " + got + " want " + want);
        }
    }

    static void py(Shuangpin.Scheme s, String raw, String want) {
        eq(Shuangpin.toPinyin(raw, s), want, s.key + " " + raw);
    }

    public static void main(String[] args) {
        if (Shuangpin.fromKey(null) != Shuangpin.Scheme.NONE
                || Shuangpin.fromKey("unknown") != Shuangpin.Scheme.NONE
                || Shuangpin.fromKey("xiaohe") != Shuangpin.Scheme.XIAOHE
                || Shuangpin.fromKey("ZIRANMA") != Shuangpin.Scheme.ZIRANMA
                || Shuangpin.fromKey(" microsoft ") != Shuangpin.Scheme.MICROSOFT) {
            throw new AssertionError("fromKey");
        }
        eq(Shuangpin.keyOf(Shuangpin.Scheme.XIAOHE), "xiaohe", "keyOf");
        eq(Shuangpin.label(Shuangpin.Scheme.MICROSOFT), "微软双拼", "label");

        // 全拼原样透传
        py(Shuangpin.Scheme.NONE, "nihao", "nihao");
        py(Shuangpin.Scheme.NONE, "dazi", "dazi");

        // 小鹤
        py(Shuangpin.Scheme.XIAOHE, "nihc", "nihao");
        py(Shuangpin.Scheme.XIAOHE, "nihcma", "nihaoma");
        py(Shuangpin.Scheme.XIAOHE, "dazi", "dazi");
        py(Shuangpin.Scheme.XIAOHE, "womf", "women");
        py(Shuangpin.Scheme.XIAOHE, "vs", "zhong");
        py(Shuangpin.Scheme.XIAOHE, "vl", "zhuang");
        py(Shuangpin.Scheme.XIAOHE, "ul", "shuang");
        py(Shuangpin.Scheme.XIAOHE, "ir", "chuan");
        py(Shuangpin.Scheme.XIAOHE, "jt", "jue");
        py(Shuangpin.Scheme.XIAOHE, "lt", "lve");
        py(Shuangpin.Scheme.XIAOHE, "lv", "lv");
        py(Shuangpin.Scheme.XIAOHE, "jv", "ju");
        py(Shuangpin.Scheme.XIAOHE, "ju", "ju");
        py(Shuangpin.Scheme.XIAOHE, "nv", "nv");
        py(Shuangpin.Scheme.XIAOHE, "dv", "dui");
        py(Shuangpin.Scheme.XIAOHE, "vv", "zhui");
        py(Shuangpin.Scheme.XIAOHE, "gk", "guai");
        py(Shuangpin.Scheme.XIAOHE, "jk", "jing");
        py(Shuangpin.Scheme.XIAOHE, "xk", "xing");
        py(Shuangpin.Scheme.XIAOHE, "yk", "ying");
        py(Shuangpin.Scheme.XIAOHE, "nl", "niang");
        py(Shuangpin.Scheme.XIAOHE, "gl", "guang");
        py(Shuangpin.Scheme.XIAOHE, "jx", "jia");
        py(Shuangpin.Scheme.XIAOHE, "gx", "gua");
        py(Shuangpin.Scheme.XIAOHE, "bo", "bo");
        py(Shuangpin.Scheme.XIAOHE, "do", "duo");
        py(Shuangpin.Scheme.XIAOHE, "wo", "wo");
        py(Shuangpin.Scheme.XIAOHE, "yo", "yo");
        py(Shuangpin.Scheme.XIAOHE, "lo", "lo");
        py(Shuangpin.Scheme.XIAOHE, "er", "er");
        py(Shuangpin.Scheme.XIAOHE, "aa", "a");
        py(Shuangpin.Scheme.XIAOHE, "ad", "ai");
        py(Shuangpin.Scheme.XIAOHE, "ac", "ao");
        py(Shuangpin.Scheme.XIAOHE, "aj", "an");
        py(Shuangpin.Scheme.XIAOHE, "ah", "ang");
        py(Shuangpin.Scheme.XIAOHE, "ew", "ei");
        py(Shuangpin.Scheme.XIAOHE, "ef", "en");
        py(Shuangpin.Scheme.XIAOHE, "eg", "eng");
        py(Shuangpin.Scheme.XIAOHE, "oo", "o");
        py(Shuangpin.Scheme.XIAOHE, "oz", "ou");
        py(Shuangpin.Scheme.XIAOHE, "ee", "e");
        // 不完整末键保留,不吞键
        py(Shuangpin.Scheme.XIAOHE, "d", "d");
        py(Shuangpin.Scheme.XIAOHE, "nih", "nih");
        py(Shuangpin.Scheme.XIAOHE, "v", "zh");

        // 自然码
        py(Shuangpin.Scheme.ZIRANMA, "nihk", "nihao");
        py(Shuangpin.Scheme.ZIRANMA, "womf", "women");
        py(Shuangpin.Scheme.ZIRANMA, "dazi", "dazi");
        py(Shuangpin.Scheme.ZIRANMA, "vs", "zhong");
        py(Shuangpin.Scheme.ZIRANMA, "vd", "zhuang");
        py(Shuangpin.Scheme.ZIRANMA, "ud", "shuang");
        py(Shuangpin.Scheme.ZIRANMA, "jt", "jue");
        py(Shuangpin.Scheme.ZIRANMA, "lv", "lv");
        py(Shuangpin.Scheme.ZIRANMA, "dv", "dui");
        py(Shuangpin.Scheme.ZIRANMA, "vv", "zhui");
        py(Shuangpin.Scheme.ZIRANMA, "gy", "guai");
        py(Shuangpin.Scheme.ZIRANMA, "jy", "jing");
        py(Shuangpin.Scheme.ZIRANMA, "xy", "xing");
        py(Shuangpin.Scheme.ZIRANMA, "yy", "ying");
        py(Shuangpin.Scheme.ZIRANMA, "nd", "niang");
        py(Shuangpin.Scheme.ZIRANMA, "gd", "guang");
        py(Shuangpin.Scheme.ZIRANMA, "jw", "jia");
        py(Shuangpin.Scheme.ZIRANMA, "gw", "gua");
        py(Shuangpin.Scheme.ZIRANMA, "bo", "bo");
        py(Shuangpin.Scheme.ZIRANMA, "do", "duo");
        py(Shuangpin.Scheme.ZIRANMA, "dp", "dun");
        py(Shuangpin.Scheme.ZIRANMA, "jp", "jun");
        py(Shuangpin.Scheme.ZIRANMA, "xx", "xie");
        py(Shuangpin.Scheme.ZIRANMA, "qq", "qiu");
        py(Shuangpin.Scheme.ZIRANMA, "er", "er");
        py(Shuangpin.Scheme.ZIRANMA, "aa", "a");
        py(Shuangpin.Scheme.ZIRANMA, "al", "ai");
        py(Shuangpin.Scheme.ZIRANMA, "ak", "ao");
        py(Shuangpin.Scheme.ZIRANMA, "aj", "an");
        py(Shuangpin.Scheme.ZIRANMA, "ah", "ang");
        py(Shuangpin.Scheme.ZIRANMA, "ez", "ei");
        py(Shuangpin.Scheme.ZIRANMA, "ef", "en");
        py(Shuangpin.Scheme.ZIRANMA, "eg", "eng");
        py(Shuangpin.Scheme.ZIRANMA, "oo", "o");
        py(Shuangpin.Scheme.ZIRANMA, "ob", "ou");
        py(Shuangpin.Scheme.ZIRANMA, "ee", "e");

        // 微软
        py(Shuangpin.Scheme.MICROSOFT, "nihk", "nihao");
        py(Shuangpin.Scheme.MICROSOFT, "womf", "women");
        py(Shuangpin.Scheme.MICROSOFT, "dazi", "dazi");
        py(Shuangpin.Scheme.MICROSOFT, "vs", "zhong");
        py(Shuangpin.Scheme.MICROSOFT, "vd", "zhuang");
        py(Shuangpin.Scheme.MICROSOFT, "ud", "shuang");
        py(Shuangpin.Scheme.MICROSOFT, "jt", "jue");
        py(Shuangpin.Scheme.MICROSOFT, "ly", "lv");
        py(Shuangpin.Scheme.MICROSOFT, "ny", "nv");
        py(Shuangpin.Scheme.MICROSOFT, "jy", "ju");
        py(Shuangpin.Scheme.MICROSOFT, "dv", "dui");
        py(Shuangpin.Scheme.MICROSOFT, "vv", "zhui");
        py(Shuangpin.Scheme.MICROSOFT, "gy", "guai");
        py(Shuangpin.Scheme.MICROSOFT, "j;", "jing");
        py(Shuangpin.Scheme.MICROSOFT, "x;", "xing");
        py(Shuangpin.Scheme.MICROSOFT, "y;", "ying");
        py(Shuangpin.Scheme.MICROSOFT, "nd", "niang");
        py(Shuangpin.Scheme.MICROSOFT, "gd", "guang");
        py(Shuangpin.Scheme.MICROSOFT, "jw", "jia");
        py(Shuangpin.Scheme.MICROSOFT, "gw", "gua");
        py(Shuangpin.Scheme.MICROSOFT, "bo", "bo");
        py(Shuangpin.Scheme.MICROSOFT, "do", "duo");
        py(Shuangpin.Scheme.MICROSOFT, "oa", "a");
        py(Shuangpin.Scheme.MICROSOFT, "ol", "ai");
        py(Shuangpin.Scheme.MICROSOFT, "ok", "ao");
        py(Shuangpin.Scheme.MICROSOFT, "oj", "an");
        py(Shuangpin.Scheme.MICROSOFT, "oh", "ang");
        py(Shuangpin.Scheme.MICROSOFT, "oe", "e");
        py(Shuangpin.Scheme.MICROSOFT, "oz", "ei");
        py(Shuangpin.Scheme.MICROSOFT, "of", "en");
        py(Shuangpin.Scheme.MICROSOFT, "og", "eng");
        py(Shuangpin.Scheme.MICROSOFT, "or", "er");
        py(Shuangpin.Scheme.MICROSOFT, "oo", "o");
        py(Shuangpin.Scheme.MICROSOFT, "ob", "ou");

        // 分段边界:选词 consumed 全拼字符 -> 原始按键数
        Shuangpin.Converted c = Shuangpin.convert("nihcma", Shuangpin.Scheme.XIAOHE);
        eq(c.pinyin, "nihaoma", "boundary pinyin");
        if (c.rawConsumed(0) != 0 || c.rawConsumed(1) != 2
                || c.rawConsumed(2) != 2 || c.rawConsumed(4) != 4
                || c.rawConsumed(5) != 4 || c.rawConsumed(7) != 6
                || c.rawConsumed(99) != 6) {
            throw new AssertionError("rawConsumed: " + c.rawConsumed(1) + ","
                    + c.rawConsumed(2) + "," + c.rawConsumed(4) + ","
                    + c.rawConsumed(5) + "," + c.rawConsumed(7));
        }
        Shuangpin.Converted p = Shuangpin.convert("nih", Shuangpin.Scheme.XIAOHE);
        eq(p.pinyin, "nih", "partial pinyin");
        if (p.rawConsumed(2) != 2 || p.rawConsumed(3) != 3) {
            throw new AssertionError("partial boundary");
        }
        Shuangpin.Converted n = Shuangpin.convert("nihao", Shuangpin.Scheme.NONE);
        eq(n.pinyin, "nihao", "none pinyin");
        if (n.rawConsumed(3) != 3) throw new AssertionError("none boundary");

        // 非法/缺键不崩:保留原键
        py(Shuangpin.Scheme.XIAOHE, "z;", "z;");
        py(Shuangpin.Scheme.XIAOHE, "", "");
        py(Shuangpin.Scheme.XIAOHE, "d;", "d;");

        System.out.println("SHUANGPIN_SELFTEST_OK");
    }
}
