import com.wulaxy.xueqingime.PinyinFeedback;

import java.util.Arrays;
import java.util.List;

/** 打字负反馈状态机纯逻辑自测:退格改掉、联想展示未采纳。 */
public class PinyinFeedbackSelfTest {
    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        PinyinFeedback f = new PinyinFeedback();
        long t0 = 1000L;

        // 选词后马上退格:光标前仍是该词 -> 退格改掉
        f.notePick("dazi", "打字", t0);
        PinyinFeedback.Pick p = f.onBackspace("我想打字", t0 + 1500);
        check(p != null, "选词后立即退格应返回退格改掉");
        check("dazi".equals(p.py) && "打字".equals(p.text) && !p.assoc,
                "退格改掉应带拼音和词");
        check(f.onBackspace("我想打字", t0 + 1600) == null,
                "同一选词只记一次退格负反馈");

        // 超过窗口不记
        f.notePick("dazi", "打字", t0);
        check(f.onBackspace("我想打字", t0 + PinyinFeedback.PICK_WINDOW_MS + 1)
                == null, "超时退格不记负反馈");
        check(f.onBackspace("我想打字", t0 + 10) == null,
                "超时后已消费,不能重复记");

        // 光标前不是刚选的词(用户改了别的)不记
        f.notePick("dazi", "打字", t0);
        check(f.onBackspace("我想大事", t0 + 100) == null,
                "退格删的不是刚选的词不记");
        check(f.onBackspace("我想打字", t0 + 200) == null,
                "不匹配已清掉,后续匹配也不记");

        // 联想采纳后立刻退格:按联想处理并带前文
        f.noteAssocPick("输入", "法", t0);
        p = f.onBackspace("输入法", t0 + 800);
        check(p != null && p.assoc && "输入".equals(p.prev)
                && "法".equals(p.text), "联想退格应带前文和词");

        // 联想展示未采纳:只记前 3 条,采纳的那条排除
        List<String> preds = Arrays.asList("法", "数字", "密码", "验证码", "的");
        f.noteShownPredictions("输入", preds);
        PinyinFeedback.Unadopted u = f.takeUnadopted("数字");
        check(u != null && "输入".equals(u.tail), "应返回展示前文");
        check(u.items.equals(Arrays.asList("法", "密码")),
                "只记前3条且排除已采纳,实际 " + u.items);
        check(f.takeUnadopted(null) == null, "取过一次后清空");

        // 全部采纳/空前文不产生负反馈
        f.noteShownPredictions("输入", Arrays.asList("法"));
        check(f.takeUnadopted("法") == null, "唯一联想被采纳不应记负反馈");
        f.noteShownPredictions("", Arrays.asList("法", "数字"));
        check(f.takeUnadopted(null) == null, "空前文不记联想负反馈");

        // 繁体模式:实际显示 committed,学习仍用简体原文
        f.notePick("toufa", "头发", "頭髮", t0);
        p = f.onBackspace("我想頭髮", t0 + 100);
        check(p != null && "头发".equals(p.text)
                && "頭髮".equals(p.committed), "繁体按 committed 匹配");
        f.noteAssocPick("输入", "法", "法", t0);
        p = f.onBackspace("输入法", t0 + 100);
        check(p != null && p.assoc && "法".equals(p.text)
                && "法".equals(p.committed), "联想 committed");

        // 清空接口
        f.notePick("dazi", "打字", t0);
        f.clearPick();
        check(f.onBackspace("打字", t0 + 10) == null, "clearPick 后不记");
        f.noteShownPredictions("输入", Arrays.asList("法"));
        f.clearShown();
        check(f.takeUnadopted(null) == null, "clearShown 后不记");

        System.out.println("PINYIN_FEEDBACK_SELFTEST_OK");
    }
}
