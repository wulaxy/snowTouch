package com.wulaxy.xueqingime;

/**
 * 表情/符号自绘网格的无障碍纯逻辑:可见格判断与 contentDescription 文案。
 * 不可见格不朗读、不响应无障碍点击。
 */
public final class GridA11y {
    private GridA11y() {}

    public static String emojiDescription(String item, boolean kaomoji,
                                          boolean pinned) {
        String base = (kaomoji ? "颜文字 " : "表情 ")
                + (item == null ? "" : item);
        return pinned ? base + "（已固定）" : base;
    }

    public static String symbolDescription(String item, boolean pinned) {
        String base = "符号 " + (item == null ? "" : item);
        return pinned ? base + "（已固定）" : base;
    }

    /** 与绘制一致:格子与视口有交集即算可见。 */
    public static boolean visibleInViewport(int top, int height,
                                            int viewportHeight) {
        return height > 0 && viewportHeight > 0
                && top + height > 0 && top < viewportHeight;
    }
}
