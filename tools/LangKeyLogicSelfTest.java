import com.wulaxy.xueqingime.LangKeyLogic;

/** 0.0.75 中英键状态机自测:按下即切、轻点保持、长按临时、松手/取消回退。 */
public class LangKeyLogicSelfTest {
    static int fail = 0;

    static void ok(String name, boolean cond) {
        System.out.println((cond ? "PASS " : "FAIL ") + name);
        if (!cond) fail++;
    }

    public static void main(String[] args) {
        // 1. 轻点:按下立刻切,松手保持新语言
        LangKeyLogic l = new LangKeyLogic(true);
        ok("初始中文", l.isChinese());
        ok("按下立刻切英文", l.onDown() == false);
        ok("按下中已标记按下", l.isPressed() && !l.isTemporary());
        ok("重复 DOWN 不重复翻转", l.onDown() == false && l.isPressed());
        ok("轻点松手保持英文", l.onUp() == false);
        ok("松手后未按下", !l.isPressed() && !l.isTemporary());
        ok("再轻点切回中文", l.onDown() == true && l.onUp() == true);
        ok("没有按下时 UP 不改语言", l.onUp() == true);
        ok("没有按下时 CANCEL 不改语言", l.onCancel() == true);

        // 2. 长按:按住期间保持切后语言,松手恢复按下前语言
        LangKeyLogic hold = new LangKeyLogic(true);
        ok("长按按下切英文", hold.onDown() == false);
        ok("长按到点标记临时", hold.onLongPress());
        ok("长按期间保持英文", !hold.isChinese() && hold.isTemporary());
        ok("长按期间重复到点不重复", hold.onLongPress());
        ok("长按松手恢复中文", hold.onUp() == true);
        ok("长按松手清临时/按下", !hold.isPressed() && !hold.isTemporary());

        LangKeyLogic holdEn = new LangKeyLogic(false);
        ok("英文长按按下切中文", holdEn.onDown() == true);
        ok("英文长按到点", holdEn.onLongPress());
        ok("英文长按期间保持中文", holdEn.isChinese());
        ok("英文长按松手恢复英文", holdEn.onUp() == false);

        // 3. 取消:未到长按/已到长按都恢复按下前语言
        LangKeyLogic cancel = new LangKeyLogic(true);
        ok("取消前按下切英文", cancel.onDown() == false);
        ok("未到长按取消恢复中文", cancel.onCancel() == true);
        ok("取消后清按下/临时", !cancel.isPressed() && !cancel.isTemporary());

        LangKeyLogic cancelLong = new LangKeyLogic(false);
        ok("长按取消前按下切中文", cancelLong.onDown() == true);
        cancelLong.onLongPress();
        ok("长按后取消恢复英文", cancelLong.onCancel() == false);
        ok("长按取消后清按下/临时",
                !cancelLong.isPressed() && !cancelLong.isTemporary());

        // 4. 连续多轮轻点/长按/取消互不串状态
        LangKeyLogic mix = new LangKeyLogic(true);
        mix.onDown();
        mix.onLongPress();
        mix.onCancel(); // 回到中文
        ok("长按取消后轻点切英文", mix.onDown() == false && mix.onUp() == false);
        ok("轻点保持后长按切中文松手回英文",
                mix.onDown() == true && mix.onLongPress() && mix.onUp() == false);
        ok("最后状态英文", !mix.isChinese() && !mix.isPressed());

        System.out.println(fail == 0 ? "LANG_KEY_LOGIC_SELFTEST_OK"
                : "LANG_KEY_LOGIC_SELFTEST_FAIL " + fail);
        if (fail > 0) System.exit(1);
    }
}
