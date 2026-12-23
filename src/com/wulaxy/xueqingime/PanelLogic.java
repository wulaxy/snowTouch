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

    public static final int PREVIEW_PASSWORD = 0;
    public static final int PREVIEW_SELECTION = 1;
    public static final int PREVIEW_CONTEXT = 2;
    public static final int PREVIEW_EMPTY = 3;

    /** 编辑预览条该显示哪种内容:密码 > 选中 > 上下文 > 空。 */
    public static int previewMode(String selected, String before, String after,
                                  boolean password) {
        if (password) return PREVIEW_PASSWORD;
        if (selected != null && !selected.isEmpty()) return PREVIEW_SELECTION;
        boolean hasBefore = before != null && !before.isEmpty();
        boolean hasAfter = after != null && !after.isEmpty();
        return hasBefore || hasAfter ? PREVIEW_CONTEXT : PREVIEW_EMPTY;
    }

    /** 选中内容预览:单行化,超长截断(高亮仍包住可见部分)。 */
    public static String previewSelected(String selected) {
        return clip(oneLine(selected == null ? "" : selected), 60);
    }

    /** 选中字数(按 Unicode 码点,表情算一个)。 */
    public static int selectionChars(String selected) {
        if (selected == null || selected.isEmpty()) return 0;
        return selected.codePointCount(0, selected.length());
    }

    /** 光标前文:只留尾部,截断时加省略号。 */
    public static String previewBefore(String before) {
        return tail(oneLine(before == null ? "" : before), 18);
    }

    /** 光标后文:只留头部,截断时加省略号。 */
    public static String previewAfter(String after) {
        return clip(oneLine(after == null ? "" : after), 18);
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
