package com.wulaxy.xueqingime;

/**
 * 组词拼音串可编辑(纯 Java,可自测):光标落在字母之间,
 * 打字插入、退格删光标前字母。cursor=-1 表示跟随末尾
 * (没点过拼音串时的老行为);点选后是 0..length 的明确位置。
 */
public final class CompositionEdit {
    private CompositionEdit() {}

    /** 有效光标位置:-1 跟随末尾,越界钳制。 */
    public static int effective(int cursor, int length) {
        if (cursor < 0 || cursor > length) return length;
        return cursor;
    }

    /** 在光标处插入一个字母,返回新光标(-1 仍跟随末尾)。 */
    public static int insert(StringBuilder comp, int cursor, char c) {
        int at = effective(cursor, comp.length());
        comp.insert(at, c);
        return cursor < 0 ? -1 : at + 1;
    }

    /** 删光标前一个字母,返回新光标;光标在最前不删、原样返回。 */
    public static int backspace(StringBuilder comp, int cursor) {
        int at = effective(cursor, comp.length());
        if (at <= 0) return cursor;
        comp.deleteCharAt(at - 1);
        return cursor < 0 ? -1 : at - 1;
    }

    /** 选候选吃掉前 consumed 段后,光标随剩余串平移。 */
    public static int afterPick(int cursor, int consumed, int newLength) {
        if (cursor < 0) return -1;
        int at = Math.max(0, cursor - Math.max(0, consumed));
        return Math.min(at, newLength);
    }

    /**
     * 长串显示窗口:最多露 maxChars 个字母且保证光标在窗口内,
     * 返回窗口起始下标。短串返回 0。
     */
    public static int windowStart(int length, int cursor, int maxChars) {
        if (length <= maxChars) return 0;
        int at = effective(cursor, length);
        int start = at - maxChars / 2;
        return Math.max(0, Math.min(start, length - maxChars));
    }

    /**
     * 整宽拼音条一窗字母数:可用宽/单字宽向下取整,
     * 钳制 12..64(窄屏至少露 12,超宽不无限开窗)。
     */
    public static int maxCharsForWidth(float availPx, float charPx) {
        if (charPx <= 0) return 36;
        int n = (int) (availPx / charPx);
        return Math.max(12, Math.min(64, n));
    }

    /** 键盘区左右滑移光标:起步门槛与每格步长(dp)。 */
    public static final float SWIPE_THRESHOLD_DP = 20f;
    public static final float SWIPE_STEP_DP = 16f;

    /**
     * 横滑位移 -> 光标格数:未过门槛 0 格(不误触打字),
     * 过门槛先移 1 格,之后每多滑 SWIPE_STEP_DP 再移 1 格,
     * 滑多少移多少;负数向左。
     */
    public static int swipeSteps(float dxDp) {
        float abs = Math.abs(dxDp);
        if (abs < SWIPE_THRESHOLD_DP) return 0;
        int steps = 1 + (int) ((abs - SWIPE_THRESHOLD_DP) / SWIPE_STEP_DP);
        return dxDp < 0 ? -steps : steps;
    }

    /** 横滑是否占优:横向明显大于纵向才接管,不抢上下滑手势。 */
    public static boolean swipeDominant(float dxDp, float dyDp) {
        return swipeDominant(dxDp, dyDp, SWIPE_THRESHOLD_DP);
    }

    /** 同上,门槛可调(空格键抬高,防按住漂移误取消长按语音)。 */
    public static boolean swipeDominant(float dxDp, float dyDp,
            float thresholdDp) {
        return Math.abs(dxDp) >= thresholdDp
                && Math.abs(dxDp) > Math.abs(dyDp) * 1.5f;
    }

    /** 光标按格数移动并钳制在串内。 */
    public static int moveBy(int cursor, int delta, int length) {
        return Math.max(0, Math.min(length,
                effective(cursor, length) + delta));
    }

    /** 空闲横滑移动输入框光标:按光标前后可移动字数钳制步数。 */
    public static int clampCursorSteps(int beforeLen, int afterLen,
            int delta) {
        if (delta == 0) return 0;
        int avail = Math.max(0, delta > 0 ? afterLen : beforeLen);
        int want = Math.abs(delta);
        int steps = Math.min(want, avail);
        return delta < 0 ? -steps : steps;
    }

    /** 退格长按上下滑清除的防误触门槛(dp),比普通手势大。 */
    public static final float CLEAR_SWIPE_DP = 36f;

    /**
     * 退格长按后上下滑方向:-1 上滑清光标前,+1 下滑清光标后,
     * 0 不触发。须先长按够时长、纵向位移过门槛且纵向占优,
     * 普通点按/连删/横滑都不会误触。
     */
    public static int clearSwipeDirection(float dxDp, float dyDp,
            long heldMs, long longPressMs) {
        if (heldMs < longPressMs) return 0;
        if (Math.abs(dyDp) < CLEAR_SWIPE_DP) return 0;
        if (Math.abs(dyDp) <= Math.abs(dxDp) * 1.5f) return 0;
        return dyDp < 0 ? -1 : 1;
    }

    /** 清光标前全部,返回新光标(0)。 */
    public static int clearBefore(StringBuilder comp, int cursor) {
        int cur = effective(cursor, comp.length());
        comp.delete(0, cur);
        return 0;
    }

    /** 清光标后全部,返回新光标(不变)。 */
    public static int clearAfter(StringBuilder comp, int cursor) {
        int cur = effective(cursor, comp.length());
        comp.delete(cur, comp.length());
        return cur;
    }

    /**
     * 点选定位:boundaries[i]=第 i 个字母间隙的 x(共 length+1 个,
     * 相对文本左缘),返回离 x 最近的间隙下标。
     */
    public static int nearestGap(float[] boundaries, float x) {
        int best = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < boundaries.length; i++) {
            float dist = Math.abs(boundaries[i] - x);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }
}
