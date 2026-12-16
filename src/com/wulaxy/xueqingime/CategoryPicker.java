package com.wulaxy.xueqingime;

/**
 * 分类选择框纯逻辑(可自测):表情/符号下排分类行中间固定一个
 * 选择框,分类横滑时哪个滑入框中心就选中哪个,松手吸附居中;
 * 正常下滑内容时当前分类自动滑入框中。分类格固定宽,行两端
 * 留 (视口宽-格宽)/2 的空白,首尾分类也能滑到正中间。
 * 这里只算几何:中心点、最近分类、吸附位置、留白。
 */
public final class CategoryPicker {
    private CategoryPicker() {}

    /** 分类格固定宽(dp):四字分类(货币单位/箭头特殊/颜文字)放得下。 */
    public static final int ITEM_W_DP = 68;
    /** 选择框宽(dp):比格略宽一圈,框住居中的那个分类。 */
    public static final int BOX_W_DP = 72;
    /** 选择框高(dp):行高 38 内留边。 */
    public static final int BOX_H_DP = 32;

    /** 行两端留白(px):首/尾分类居中时正好顶到滚动尽头。 */
    public static int sidePad(int viewportW, int itemW) {
        return Math.max(0, (viewportW - itemW) / 2);
    }

    /** 第 i 个分类格中心在内容坐标里的 x(px)。 */
    public static int centerX(int i, int sidePad, int itemW) {
        return sidePad + i * itemW + itemW / 2;
    }

    /** 内容总宽(px,含两端留白)。 */
    public static int contentW(int count, int sidePad, int itemW) {
        return sidePad * 2 + count * itemW;
    }

    /** 最大滚动量(px):尾分类居中即尽头。 */
    public static int maxScroll(int count, int viewportW, int itemW) {
        return Math.max(0,
                contentW(count, sidePad(viewportW, itemW), itemW)
                        - viewportW);
    }

    /** 让第 i 个分类居中(进选择框)需要的 scrollX,钳在可滚范围。 */
    public static int scrollXFor(int i, int count, int viewportW,
                                 int itemW) {
        int pad = sidePad(viewportW, itemW);
        int x = centerX(i, pad, itemW) - viewportW / 2;
        return Math.max(0, Math.min(maxScroll(count, viewportW, itemW), x));
    }

    /**
     * 当前 scrollX 下哪个分类最接近选择框中心(视口正中)。
     * 横滑中实时判定:滑入框中心的那个就是选中分类。
     */
    public static int nearest(int scrollX, int count, int viewportW,
                              int itemW) {
        if (count <= 0) return 0;
        int pad = sidePad(viewportW, itemW);
        int center = scrollX + viewportW / 2;
        int best = 0;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            int dist = Math.abs(centerX(i, pad, itemW) - center);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }
}
