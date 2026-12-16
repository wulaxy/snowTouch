package com.wulaxy.xueqingime;

/**
 * 编辑/翻译面板的纯逻辑(0.0.8 交互重做):自动取词优先级、按钮可用条件、
 * 选区预览文案。抽出来不依赖 Android,方便电脑上自测(tools/PanelSelfTest)。
 */
public final class PanelLogic {
    private PanelLogic() {}

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    /** 翻译预填(0.0.18):只用选中文字,不再拿剪贴板上次复制的文本;
     *  没有选中返回空,打字即译。 */
    public static String pickText(String selected) {
        return trim(selected);
    }

    /** 复制/剪切:有选中且不是密码框才可用。 */
    public static boolean copyCutEnabled(boolean hasSelection, boolean password) {
        return hasSelection && !password;
    }

    /** 选中转繁/转简:同复制,没选中或密码框置灰。 */
    public static boolean convertEnabled(boolean hasSelection, boolean password) {
        return hasSelection && !password;
    }

    /** 粘贴:剪贴板有文字才可用(密码框也允许粘贴)。 */
    public static boolean pasteEnabled(boolean clipboardHasText) {
        return clipboardHasText;
    }

    /** 上屏/复制译文:有译文才可用。 */
    public static boolean resultEnabled(String result) {
        return result != null && !result.trim().isEmpty();
    }

    /**
     * 编辑面板顶部预览条文案:选中了显示选中内容,没选中显示光标前后文,
     * 密码框什么都不显示。
     */
    public static String previewText(String selected, String before, String after,
                                     boolean password) {
        if (password) return "密码框 · 内容不显示";
        String sel = selected == null ? "" : selected;
        if (!sel.isEmpty()) {
            return "已选中 " + sel.length() + " 字：" + clip(oneLine(sel), 60);
        }
        String b = oneLine(before == null ? "" : before);
        String a = oneLine(after == null ? "" : after);
        if (b.isEmpty() && a.isEmpty()) return "未选中";
        return "未选中 · " + tail(b, 18) + "｜" + clip(a, 18);
    }

    static String oneLine(String s) {
        return s.replace('\n', ' ').replace('\r', ' ');
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static String tail(String s, int max) {
        return s.length() <= max ? s : "…" + s.substring(s.length() - max);
    }
}
