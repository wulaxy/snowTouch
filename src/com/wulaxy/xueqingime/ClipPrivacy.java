package com.wulaxy.xueqingime;

/**
 * 剪贴板敏感内容与密码框门控的纯逻辑:监听/补读是否捕获、密码框面板
 * 是否展示历史与提示、系统剪贴板粘贴是否保留。不依赖 Android,桌面自测。
 */
public final class ClipPrivacy {
    private ClipPrivacy() {}

    public static final String PASSWORD_NOTICE =
            "密码框：不显示剪贴板历史，也不记录密码/验证码。";
    public static final String PASTE_LABEL = "粘贴系统剪贴板内容";

    public enum Action { CAPTURE, SKIP_SENSITIVE, SKIP_PASSWORD }

    /** 捕获判定:密码框优先于敏感标记,两者任一命中都不捕获。 */
    public static Action decide(boolean sensitive, boolean password) {
        if (password) return Action.SKIP_PASSWORD;
        if (sensitive) return Action.SKIP_SENSITIVE;
        return Action.CAPTURE;
    }

    public static boolean shouldCapture(boolean sensitive, boolean password) {
        return decide(sensitive, password) == Action.CAPTURE;
    }

    /** ClipDescription extras 里的 EXTRA_IS_SENSITIVE:缺失按 false。 */
    public static boolean isSensitiveExtra(boolean hasExtras, boolean extraValue) {
        return hasExtras && extraValue;
    }

    /** 密码框不展示历史列表与计数/搜索排序。 */
    public static boolean showHistory(boolean password) {
        return !password;
    }

    /** 密码框面板的明确提示(非空,不静默)。 */
    public static String panelNotice(boolean password) {
        return password ? PASSWORD_NOTICE : "";
    }

    /** 系统剪贴板粘贴能力保留(密码管理器复制密码后贴入密码框的常见习惯)。 */
    public static boolean systemPasteAllowed(boolean clipboardHasText) {
        return clipboardHasText;
    }
}
