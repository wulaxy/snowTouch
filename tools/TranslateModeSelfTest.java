import com.wulaxy.xueqingime.TranslateMode;

/**
 * 键盘内翻译模式状态机自测(0.0.9):进入预填、打字进缓冲、退格、方向
 * 自动/锁定、异步旧结果丢弃、上屏留在模式、退出丢弃。
 * 编译运行见 README 自测一节,全过打印 TRANSLATEMODE_SELFTEST_OK。
 */
public class TranslateModeSelfTest {
    private static void check(boolean cond, String name) {
        if (!cond) throw new AssertionError("FAIL: " + name);
    }

    public static void main(String[] args) {
        TranslateMode m = new TranslateMode();
        check(!m.isActive(), "初始未激活");
        check(!m.append("你好"), "未激活 append 无效");

        // 进入预填中文:自动中->英
        m.enter("我今天用自己做的输入法说话");
        check(m.isActive() && m.hasSource(), "进入预填");
        check(m.zhToEn() && !m.dirLocked(), "中文自动中译英未锁定");
        int v1 = m.beginRequest();
        check(m.isBusy(), "请求中 busy");
        check(m.acceptResult(v1, "I used my own keyboard today"), "接受译文");
        check(m.hasResult() && !m.isBusy(), "译文就绪");

        // 打字改原文:旧译文立即失效,旧请求结果被丢弃
        m.append("，识别很准");
        check(!m.hasResult(), "原文变化旧译文失效");
        int v2 = m.beginRequest();
        m.append("。");
        check(!m.acceptResult(v2, "过期译文"), "旧 version 结果丢弃");
        check(!m.hasResult(), "丢弃后无译文");
        check(!m.acceptError(v2, "过期失败"), "旧 version 失败丢弃");
        int v3 = m.beginRequest();
        check(m.acceptError(v3, "翻译服务连不上"), "当前失败接受");
        check(!m.error().isEmpty() && !m.hasResult(), "失败状态");

        // 退格删原文,含代理对整删
        TranslateMode b = new TranslateMode();
        b.enter("");
        check(!b.hasSource(), "空进入无原文");
        b.append("hello");
        check(!b.zhToEn(), "英文自动英译中");
        b.append("😀");
        check(b.backspace() && b.source().equals("hello"), "退格整删 emoji");
        check(b.backspace() && b.source().equals("hell"), "退格删字母");
        b.clear();
        check(!b.hasSource() && b.isActive(), "清空留在模式");
        check(!b.backspace(), "空原文退格返回 false");

        // 英文预填自动落下行(上中下英),方向英->中
        // ⇄ 互换:上下语言+文本换位,焦点跟原文,方向不变并锁定
        TranslateMode d = new TranslateMode();
        d.enter("hello world");
        check(!d.zhToEn() && d.inputRow() == 1
                && d.topLabel().equals("中") && d.bottomLabel().equals("英")
                && d.rowText(1).equals("hello world"),
                "英文起手落下行英译中");
        d.swapDirection();
        check(!d.zhToEn() && d.dirLocked() && d.inputRow() == 0
                && d.topLabel().equals("英") && d.bottomLabel().equals("中")
                && d.rowText(0).equals("hello world"),
                "互换上下语言文本换位并锁定");
        d.append("你好世界你好世界");
        check(d.inputRow() == 0 && d.topLabel().equals("英"),
                "锁定后打中文不自动挪行");
        d.exit();
        check(!d.isActive() && !d.hasSource() && !d.dirLocked(), "退出丢弃并解锁");
        d.enter("hello");
        check(!d.zhToEn() && !d.dirLocked(), "重新进入方向自动");

        // 上屏:返回译文,清空原文,留在模式继续下一句
        TranslateMode c = new TranslateMode();
        c.enter("谢谢");
        int vc = c.beginRequest();
        c.acceptResult(vc, "Thank you");
        check("Thank you".equals(c.commitResult()), "上屏返回译文");
        check(c.isActive() && !c.hasSource() && !c.hasResult(), "上屏后留在模式已清空");
        check(c.commitResult().isEmpty(), "无译文上屏返回空");
        c.append("再见");
        check(c.hasSource() && c.zhToEn(), "下一句继续打字即译");

        // 退出后在途结果丢弃
        TranslateMode e = new TranslateMode();
        e.enter("你好");
        int ve = e.beginRequest();
        e.exit();
        check(!e.acceptResult(ve, "Hello"), "退出后结果丢弃");

        // 语言弹窗点选(0.0.29 右侧框):六组任意点选,不循环;
        // 选定锁定且原文保留、旧译文失效,选当前组也锁定
        TranslateMode g = new TranslateMode();
        g.enter("你好");
        check(g.pairLabel().equals("中→英"), "起手中英 " + g.pairLabel());
        check(TranslateMode.PAIR_NAMES.length == 6
                && TranslateMode.PAIR_NAMES[0].equals("中文 → English")
                && TranslateMode.PAIR_NAMES[5].equals("한국어 → 中文"),
                "弹窗六组全名");
        String[] expect = {"中→英", "英→中", "中→日", "日→中",
                "中→韩", "韩→中"};
        for (int i = 0; i < expect.length; i++) {
            int vg = g.beginRequest();
            g.acceptResult(vg, "旧译文");
            g.selectPair(i);
            check(g.pairIndex() == i
                    && g.pairLabel().equals(expect[i]),
                    "点选到 " + expect[i] + " 实际 " + g.pairLabel());
            check(g.dirLocked() && g.hasSource() && !g.hasResult(),
                    "点选锁定原文保留旧译文失效 " + expect[i]);
        }
        g.selectPair(0);
        check(g.fromCode().equals("zh-CN") && g.toCode().equals("en"),
                "语言代码中英");
        g.selectPair(2); // 中日
        check(g.fromCode().equals("zh-CN") && g.toCode().equals("ja"),
                "语言代码中日");
        g.swapDirection(); // 上下互换:上日下中,焦点跟原文到下行
        check(g.topLabel().equals("日") && g.bottomLabel().equals("中")
                && g.inputRow() == 1 && g.pairLabel().equals("中→日"),
                "互换上下日中");
        // 状态栈恢复语言对
        TranslateMode h = new TranslateMode();
        h.enter("hello");
        h.restorePair(4, true);
        check(h.pairLabel().equals("中→韩") && h.dirLocked(),
                "恢复中韩锁定");
        h.append("你好你好");
        check(h.pairLabel().equals("中→韩"), "锁定后打中文不自动翻");

        // 双行可输入:上中下英,上行打中文下行出英文;
        // 点下行切焦点改英文,上行重新出中文;两行文本都保留
        TranslateMode t = new TranslateMode();
        t.enter("");
        check(t.inputRow() == 0 && t.topLabel().equals("中")
                && t.bottomLabel().equals("英"), "双行起手上中下英焦点上");
        t.append("今天天气很好");
        int vt = t.beginRequest();
        t.acceptResult(vt, "The weather is nice today");
        check(t.rowText(0).equals("今天天气很好")
                && t.rowText(1).equals("The weather is nice today"),
                "上行中文下行英文");
        check(t.setInputRow(1) && t.dirLocked(), "点下行切焦点并锁定");
        check(t.source().equals("The weather is nice today")
                && t.result().equals("今天天气很好")
                && t.pairLabel().equals("英→中"),
                "切下行后英文成原文中文成译文");
        t.append("!");
        check(!t.hasResult(), "改下行英文旧中文译文失效");
        int vt2 = t.beginRequest();
        t.acceptResult(vt2, "今天天气很好!");
        check(t.rowText(0).equals("今天天气很好!"), "上行实时出中文");
        check("今天天气很好!".equals(t.commitResult())
                && t.inputRow() == 1 && !t.hasSource(),
                "译文上屏焦点行不变清空两行");

        // 上下语言各自弹窗选:给下行选日语;选到与上行相同则互换
        TranslateMode u = new TranslateMode();
        u.enter("你好");
        u.selectLanguage(1, 2); // 下行改日本語
        check(u.topLabel().equals("中") && u.bottomLabel().equals("日")
                && u.pairLabel().equals("中→日") && u.dirLocked()
                && u.hasSource() && !u.hasResult(),
                "下行单独选日语");
        u.selectLanguage(0, 2); // 上行选日语=与下行相同,上下互换
        check(u.topLabel().equals("日") && u.bottomLabel().equals("中"),
                "选到相同语言上下互换不出现日日");
        // 英->日不在旧六组表内,pairIndex=-1 但代码方向正确
        TranslateMode w = new TranslateMode();
        w.enter("hello");
        w.selectLanguage(0, 2);
        check(w.fromCode().equals("en") && w.toCode().equals("ja")
                && w.pairIndex() == -1, "英日组合方向代码");
        // 状态栈槽位恢复:上日下英焦点下行
        TranslateMode r = new TranslateMode();
        r.enter("hello");
        r.restoreSlots(2, 1, 1, true);
        check(r.topLabel().equals("日") && r.bottomLabel().equals("英")
                && r.inputRow() == 1 && r.source().equals("hello")
                && r.pairLabel().equals("英→日"), "槽位恢复");

        System.out.println("TRANSLATEMODE_SELFTEST_OK");
    }
}
