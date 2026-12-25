package com.wulaxy.xueqingime;

/**
 * 中英键状态机(0.0.75,纯 Java,可在电脑上自测)。
 *
 * 现行做法:
 * - ACTION_DOWN(按下)立刻切到另一种语言,不等松手;
 * - 轻点松手(未到长按)保持切换后的语言;
 * - 按住到长按触发后标记为临时:按住期间保持切换后的语言,
 *   松手恢复按下前的语言;
 * - 中途取消(ACTION_CANCEL、横滑接管、上下滑)总是恢复按下前的语言。
 *
 * 不改界面、不摸 View,只维护"当前语言 / 按下前语言 / 是否按住 /
 * 是否临时"四个状态,由 ImeService 按返回值同步键面与输入状态。
 */
public final class LangKeyLogic {
    private boolean chinese;
    private boolean beforePress;
    private boolean pressed;
    private boolean temporary;

    public LangKeyLogic(boolean chinese) {
        this.chinese = chinese;
    }

    public boolean isChinese() {
        return chinese;
    }

    public boolean isPressed() {
        return pressed;
    }

    /** 长按已触发,本次松开要恢复按下前语言。 */
    public boolean isTemporary() {
        return temporary;
    }

    /** 按下:立刻翻转语言;重复收到 DOWN 不重复翻转。 */
    public boolean onDown() {
        if (pressed) return chinese;
        beforePress = chinese;
        chinese = !chinese;
        pressed = true;
        temporary = false;
        return chinese;
    }

    /** 长按计时到点(仍按住):只标记临时,语言保持按下时切好的样子。 */
    public boolean onLongPress() {
        if (!pressed) return false;
        temporary = true;
        return true;
    }

    /** 松手:轻点保持切换结果;长按临时切换则恢复按下前语言。 */
    public boolean onUp() {
        if (!pressed) return chinese;
        if (temporary) chinese = beforePress;
        pressed = false;
        temporary = false;
        return chinese;
    }

    /** 取消(含横滑接管/上下滑/窗口丢触摸):总是恢复按下前语言。 */
    public boolean onCancel() {
        if (!pressed) return chinese;
        chinese = beforePress;
        pressed = false;
        temporary = false;
        return chinese;
    }
}
