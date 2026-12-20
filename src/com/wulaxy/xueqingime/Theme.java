package com.wulaxy.xueqingime;

/**
 * 全局蓝白主题色板:键盘与设置页共用一份,不再各写一份漂移。
 * 层次靠色阶+细描边,不靠重阴影;选中态 S2(蓝字下划线无底)不变。
 */
public final class Theme {
    private Theme() {}

    public static final int BLUE = 0xFF2B7DE0;
    public static final int BLUE_DEEP = 0xFF1B62BC;
    public static final int INK = 0xFF182A40;
    public static final int MUTED = 0xFF647E9C;
    public static final int COMP_INK = 0xFF4E93DC;
    public static final int COMP_CURSOR = 0xFFF0A500;
    public static final int SUB = 0xFFA9BED6;
    public static final int LINE = 0xFFD3E2F2;
    public static final int BG_TOP = 0xFFEFF5FC;
    public static final int BG = 0xFFE2EBF6;
    public static final int TOPBAR = 0xFFF7FAFE;
    public static final int FUNC = 0xFFCFDEF0;
    public static final int FUNC_PRESSED = 0xFFACC6E6;
    public static final int KEY_PRESSED = 0xFFD6E7F9;
    public static final int TINT = 0xFFDCEBFB;
    public static final int ICON = 0xFF3D567A;
    public static final int DANGER = 0xFFC93B3B;
    public static final int WARN = 0xFFB7791F;

    /** 点击热区下限 dp:小图标/页签/清除钮不小于此(视觉可小,热区要够)。 */
    public static final int MIN_TOUCH_DP = 40;
    /** 候选热区高 dp(顶栏两行恒高内尽量拉满)。 */
    public static final int CAND_TOUCH_H_DP = 38;
}
