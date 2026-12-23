package com.wulaxy.xueqingime;

/**
 * 全局主题色板(纯 Java,可自测):预设蓝白/深色/纯白极简/秋日暖色 +
 * 自定义槽。键盘、顶栏、符号、表情、剪贴板、编辑、四宫格、翻译、
 * 设置页全部读这一份,不在各处写死颜色。
 *
 * 旧代码的 Theme.BLUE 等仍可用:它们是"当前色板"的静态快照,
 * Theme.setCurrent() 切换主题时一起换。视图构造时把值吸进实例
 * 字段,主题变更后重建一次界面即可全部跟上(不重启输入法进程)。
 *
 * 自定义色只填 主色/背景/键面/文字 四个基础色,其余层次色由
 * 基础色推导;推导后做对比度兜底(白底白字、深底深字自动修正)。
 */
public final class Theme {
    private Theme() {}

    // ---------- 当前色板(视图构造时读取;主题切换时整体替换) ----------
    public static int BLUE;
    public static int BLUE_DEEP;
    public static int INK;
    public static int MUTED;
    public static int COMP_INK;
    public static int COMP_CURSOR;
    public static int SUB;
    public static int LINE;
    public static int DIVIDER;
    public static int BG_TOP;
    public static int BG;
    public static int TOPBAR;
    public static int FUNC;
    public static int FUNC_PRESSED;
    public static int KEY_PRESSED;
    public static int TINT;
    public static int ICON;
    public static int DANGER;
    public static int WARN;
    /** 字母键键面(默认白;深色主题深灰)。 */
    public static int KEY_FACE;
    /** 卡片/浮层底色(剪贴板卡片、语言弹窗、编辑动作组)。 */
    public static int CARD;
    /** 模态遮罩(语言弹窗/剪贴板长按浮层各一档)。 */
    public static int OVERLAY;
    public static int OVERLAY_SOFT;
    /** 主色键上的文字色。 */
    public static int ON_PRIMARY;
    /** 键面底影色(带 alpha)。 */
    public static int SHADOW;
    /** 设置页页面底/输入区/开关关闭态/箭头等衍生色。 */
    public static int PAGE_BG;
    public static int FIELD_BG;
    public static int SWITCH_OFF;
    public static int ARROW;
    /** 键面圆角 dp(自定义可调)。 */
    public static int KEY_RADIUS_DP = 8;
    /** 键面/卡片细描边开关。 */
    public static boolean OUTLINE = true;
    /** 键面底影开关。 */
    public static boolean SHADOW_ON = true;
    /** 当前材质包与键面几何/质感字段(材质包在色板之上叠一层)。 */
    public static int MATERIAL_ID = 0;
    public static String MATERIAL_NAME = "默认简约";
    public static int KEY_SHAPE = 0;
    public static int KEY_TEXTURE = 0;
    public static int KEY_LAYER = 0;
    /** 当前主题名与编号。 */
    public static String CURRENT_NAME = "蓝白";
    public static int CURRENT_ID = 0;

    // ---------- 材质包常量 ----------
    public static final int SHAPE_ROUNDED = 0;
    public static final int SHAPE_CAPSULE = 1;
    public static final int SHAPE_SQUARE = 2;
    public static final int TEXTURE_NONE = 0;
    public static final int TEXTURE_PAPER = 1;
    public static final int TEXTURE_DOTS = 2;
    public static final int TEXTURE_SHEEN = 3;
    public static final int LAYER_FLAT = 0;
    public static final int LAYER_RAISED = 1;
    public static final int LAYER_INSET = 2;
    public static final int MATERIAL_DEFAULT = 0;

    /** 材质包:形状/圆角增量/描边/底影/纹理/键面层次。 */
    public static final class Material {
        public final int id;
        public final String name;
        public final int shape;
        public final int radiusDeltaDp;
        public final int radiusExplicitDp; // -1=不用显式值
        public final int outlineMode;      // -1=跟色板,1=开,0=关
        public final int shadowMode;       // -1=跟色板,1=开,0=关
        public final int texture;
        public final int layer;

        Material(int id, String name, int shape, int radiusDeltaDp,
                 int radiusExplicitDp, int outlineMode, int shadowMode,
                 int texture, int layer) {
            this.id = id;
            this.name = name;
            this.shape = shape;
            this.radiusDeltaDp = radiusDeltaDp;
            this.radiusExplicitDp = radiusExplicitDp;
            this.outlineMode = outlineMode;
            this.shadowMode = shadowMode;
            this.texture = texture;
            this.layer = layer;
        }
    }

    public static final Material[] MATERIALS = {
            new Material(0, "默认简约", SHAPE_ROUNDED, 0, -1, -1, -1,
                    TEXTURE_NONE, LAYER_FLAT),
            new Material(1, "圆润软键", SHAPE_ROUNDED, 5, -1, -1, 1,
                    TEXTURE_NONE, LAYER_RAISED),
            new Material(2, "胶囊光泽", SHAPE_CAPSULE, 0, -1, -1, 1,
                    TEXTURE_SHEEN, LAYER_RAISED),
            new Material(3, "纸感素雅", SHAPE_ROUNDED, -2, -1, 1, 0,
                    TEXTURE_PAPER, LAYER_FLAT),
            new Material(4, "硬朗方角", SHAPE_SQUARE, 0, 3, 1, 1,
                    TEXTURE_DOTS, LAYER_INSET),
    };
    public static final String[] MATERIAL_NAMES = {
            "默认简约", "圆润软键", "胶囊光泽", "纸感素雅", "硬朗方角"};

    public static int clampMaterial(int id) {
        return id < 0 || id >= MATERIALS.length ? MATERIAL_DEFAULT : id;
    }

    public static Material material(int id) {
        return MATERIALS[clampMaterial(id)];
    }

    /** 点击热区下限 dp:小图标/页签/清除钮不小于此(视觉可小,热区要够)。 */
    public static final int MIN_TOUCH_DP = 40;
    /** 候选热区高 dp(顶栏两行恒高内尽量拉满)。 */
    public static final int CAND_TOUCH_H_DP = 38;

    // ---------- 预设 ----------
    public static final int PRESET_BLUE = 0;
    public static final int PRESET_DARK = 1;
    public static final int PRESET_WHITE = 2;
    public static final int PRESET_AUTUMN = 3;
    public static final int PRESET_CUSTOM = 4;
    public static final String[] PRESET_NAMES =
            {"蓝白", "深色", "纯白极简", "秋日暖色", "自定义"};

    public static int clampPreset(int id) {
        return id < 0 || id >= PRESET_NAMES.length ? PRESET_BLUE : id;
    }

    /** 一套完整色板。基础四色 + 风格参数可自定义,其余为推导结果。 */
    public static final class Palette {
        public final int id;
        public final String name;
        public final int primary;
        public final int primaryDeep;
        public final int ink;
        public final int muted;
        public final int compInk;
        public final int compCursor;
        public final int sub;
        public final int line;
        public final int divider;
        public final int bgTop;
        public final int bg;
        public final int topbar;
        public final int key;
        public final int func;
        public final int funcPressed;
        public final int keyPressed;
        public final int tint;
        public final int icon;
        public final int danger;
        public final int warn;
        public final int card;
        public final int overlay;
        public final int onPrimary;
        public final int shadow;
        public final int radiusDp;
        public final boolean outline;
        public final boolean shadowOn;
        /** 用户自定义槽的原始描边/底影(材质包覆盖不改写它们)。 */
        public final boolean baseOutline;
        public final boolean baseShadow;
        /** 材质包:编号/形状/纹理/键面层次 + 实际生效圆角。 */
        public final int materialId;
        public final int shape;
        public final int texture;
        public final int layer;
        public final int keyRadiusDp;
        /** 用户填的原始四色(对比度修正前),自定义界面回显用。 */
        public final int basePrimary;
        public final int baseBg;
        public final int baseKey;
        public final int baseInk;

        Palette(int id, String name,
                int primary, int primaryDeep, int ink, int muted,
                int compInk, int compCursor, int sub, int line, int divider,
                int bgTop, int bg, int topbar, int key, int func,
                int funcPressed, int keyPressed, int tint, int icon,
                int danger, int warn, int card, int overlay, int onPrimary,
                int shadow, int radiusDp, boolean outline, boolean shadowOn,
                int basePrimary, int baseBg, int baseKey, int baseInk) {
            this(id, name, primary, primaryDeep, ink, muted, compInk,
                    compCursor, sub, line, divider, bgTop, bg, topbar, key,
                    func, funcPressed, keyPressed, tint, icon, danger, warn,
                    card, overlay, onPrimary, shadow, radiusDp, outline,
                    shadowOn, outline, shadowOn, MATERIAL_DEFAULT,
                    SHAPE_ROUNDED, TEXTURE_NONE, LAYER_FLAT, radiusDp,
                    basePrimary, baseBg, baseKey, baseInk);
        }

        Palette(int id, String name,
                int primary, int primaryDeep, int ink, int muted,
                int compInk, int compCursor, int sub, int line, int divider,
                int bgTop, int bg, int topbar, int key, int func,
                int funcPressed, int keyPressed, int tint, int icon,
                int danger, int warn, int card, int overlay, int onPrimary,
                int shadow, int radiusDp, boolean outline, boolean shadowOn,
                boolean baseOutline, boolean baseShadow, int materialId,
                int shape, int texture, int layer, int keyRadiusDp,
                int basePrimary, int baseBg, int baseKey, int baseInk) {
            this.id = id;
            this.name = name;
            this.primary = primary;
            this.primaryDeep = primaryDeep;
            this.ink = ink;
            this.muted = muted;
            this.compInk = compInk;
            this.compCursor = compCursor;
            this.sub = sub;
            this.line = line;
            this.divider = divider;
            this.bgTop = bgTop;
            this.bg = bg;
            this.topbar = topbar;
            this.key = key;
            this.func = func;
            this.funcPressed = funcPressed;
            this.keyPressed = keyPressed;
            this.tint = tint;
            this.icon = icon;
            this.danger = danger;
            this.warn = warn;
            this.card = card;
            this.overlay = overlay;
            this.onPrimary = onPrimary;
            this.shadow = shadow;
            this.radiusDp = radiusDp;
            this.outline = outline;
            this.shadowOn = shadowOn;
            this.baseOutline = baseOutline;
            this.baseShadow = baseShadow;
            this.materialId = materialId;
            this.shape = shape;
            this.texture = texture;
            this.layer = layer;
            this.keyRadiusDp = keyRadiusDp;
            this.basePrimary = basePrimary;
            this.baseBg = baseBg;
            this.baseKey = baseKey;
            this.baseInk = baseInk;
        }

        public boolean isDark() {
            return luminance(bg) < 0.35;
        }
    }

    /** 蓝白:现行样子,所有色值与旧 Theme 完全一致。 */
    public static final Palette BLUE_WHITE = new Palette(
            PRESET_BLUE, "蓝白",
            0xFF2B7DE0, 0xFF1B62BC, 0xFF182A40, 0xFF647E9C,
            0xFF4E93DC, 0xFFF0A500, 0xFFA9BED6, 0xFFD3E2F2, 0xFFC7D8EC,
            0xFFEFF5FC, 0xFFE2EBF6, 0xFFF7FAFE, 0xFFFFFFFF, 0xFFCFDEF0,
            0xFFACC6E6, 0xFFD6E7F9, 0xFFDCEBFB, 0xFF3D567A,
            0xFFC93B3B, 0xFFB7791F, 0xFFF8FBFE, 0x551B2A3D, 0xFFFFFFFF,
            0x1F33506E, 8, true, true,
            0xFF2B7DE0, 0xFFE2EBF6, 0xFFFFFFFF, 0xFF182A40);

    /** 深色:深灰蓝底、亮字、蓝色主调。 */
    public static final Palette DARK = new Palette(
            PRESET_DARK, "深色",
            0xFF2E7BE0, 0xFF78B0F5, 0xFFE6EDF5, 0xFFA6B8CB,
            0xFF7FB3F0, 0xFFFFC24D, 0xFF6F8398, 0xFF33465C, 0xFF3A4C60,
            0xFF18212B, 0xFF121820, 0xFF1A2430, 0xFF232F3D, 0xFF2A3949,
            0xFF3A4F66, 0xFF30425A, 0xFF1D3550, 0xFFC6D6E6,
            0xFFFF7B72, 0xFFE6B85C, 0xFF1D2733, 0x66000000, 0xFFFFFFFF,
            0x33000000, 8, true, true,
            0xFF2E7BE0, 0xFF121820, 0xFF232F3D, 0xFFE6EDF5);

    /** 纯白极简:白底白键,靠细线和极淡底影分层。 */
    public static final Palette WHITE_MIN = new Palette(
            PRESET_WHITE, "纯白极简",
            0xFF2B7DE0, 0xFF1B62BC, 0xFF14181D, 0xFF66707C,
            0xFF4E93DC, 0xFFE08A00, 0xFFA6AFBA, 0xFFE4EBF4, 0xFFD8E2EE,
            0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF2F5FA,
            0xFFE6ECF5, 0xFFEDF3FB, 0xFFF0F6FE, 0xFF2E3844,
            0xFFC93B3B, 0xFFB7791F, 0xFFFFFFFF, 0x551B2A3D, 0xFFFFFFFF,
            0x1433506E, 10, true, true,
            0xFF2B7DE0, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF14181D);

    /** 秋日暖色:米色底、暖橙主调、深棕字。 */
    public static final Palette AUTUMN = new Palette(
            PRESET_AUTUMN, "秋日暖色",
            0xFFC2703D, 0xFF9C5226, 0xFF3D2B1F, 0xFF8A6F55,
            0xFFB5652F, 0xFFD98E00, 0xFFBCA488, 0xFFE6D0B4, 0xFFDCC2A3,
            0xFFFCF6EB, 0xFFF7ECDD, 0xFFFBF1E3, 0xFFFFF9F0, 0xFFEFDFC8,
            0xFFE2C9A8, 0xFFF8E4C8, 0xFFFBE7CE, 0xFF6A4B32,
            0xFFC0392B, 0xFFA9681A, 0xFFFFFBF5, 0x551B1208, 0xFFFFFFFF,
            0x1F5A3D22, 10, true, true,
            0xFFC2703D, 0xFFF7ECDD, 0xFFFFF9F0, 0xFF3D2B1F);

    public static Palette preset(int id) {
        switch (clampPreset(id)) {
            case PRESET_DARK: return DARK;
            case PRESET_WHITE: return WHITE_MIN;
            case PRESET_AUTUMN: return AUTUMN;
            case PRESET_CUSTOM: return BLUE_WHITE;
            default: return BLUE_WHITE;
        }
    }

    /**
     * 在色板之上叠材质包:默认材质原样返回(默认观感不变);
     * 其他材质覆盖形状/圆角/描边/底影/纹理/键面层次。
     */
    public static Palette applyMaterial(Palette base, int materialId) {
        if (base == null) base = BLUE_WHITE;
        Material m = material(clampMaterial(materialId));
        int r;
        if (m.shape == SHAPE_CAPSULE) r = 999;
        else if (m.shape == SHAPE_SQUARE) r = Math.max(0, Math.min(24,
                m.radiusExplicitDp >= 0 ? m.radiusExplicitDp : 3));
        else r = Math.max(0, Math.min(24, base.radiusDp
                + (m.radiusExplicitDp >= 0
                        ? m.radiusExplicitDp - base.radiusDp
                        : m.radiusDeltaDp)));
        boolean outline = m.outlineMode < 0 ? base.baseOutline
                : m.outlineMode == 1;
        boolean shadow = m.shadowMode < 0 ? base.baseShadow
                : m.shadowMode == 1;
        return new Palette(base.id, base.name, base.primary,
                base.primaryDeep, base.ink, base.muted, base.compInk,
                base.compCursor, base.sub, base.line, base.divider,
                base.bgTop, base.bg, base.topbar, base.key, base.func,
                base.funcPressed, base.keyPressed, base.tint, base.icon,
                base.danger, base.warn, base.card, base.overlay,
                base.onPrimary, base.shadow, base.radiusDp, outline, shadow,
                base.baseOutline, base.baseShadow, m.id, m.shape,
                m.texture, m.layer, r, base.basePrimary, base.baseBg,
                base.baseKey, base.baseInk);
    }

    /**
     * 自定义色板:由四个基础色推导全部层次色,并做对比度兜底。
     * radiusDp 钳在 0..20;主色太浅/太深时取可读的文字色。
     */
    public static Palette custom(int primary, int bg, int key, int ink,
                                 int radiusDp, boolean outline,
                                 boolean shadowOn) {
        int p = opaque(primary, BLUE_WHITE.primary);
        int b = opaque(bg, BLUE_WHITE.bg);
        int k = opaque(key, BLUE_WHITE.key);
        int reqInk = opaque(ink, BLUE_WHITE.ink);
        // 文字色对键面和背景都要看得清,不够就向黑/白靠
        int t = ensureContrast(reqInk, k, 4.5);
        t = ensureContrast(t, b, 4.5);
        int pDeep = ensureContrast(shift(p, luminance(k) > 0.4 ? -0.18 : 0.25),
                k, 3.0);
        pDeep = ensureContrast(pDeep, b, 3.0);
        int onPrimary = contrast(0xFFFFFFFF, p) >= contrast(0xFF101418, p)
                ? 0xFFFFFFFF : 0xFF101418;
        boolean dark = luminance(b) < 0.35;
        int muted = ensureContrast(mix(t, b, 0.38), b, 3.0);
        int sub = ensureContrast(mix(t, b, 0.55), b, 2.2);
        int line = mix(b, t, 0.14);
        int tint = mix(b, p, 0.12);
        int keyPressed = mix(k, p, 0.14);
        int func = mix(k, b, 0.22);
        int funcPressed = mix(k, p, 0.28);
        int compInk = ensureContrast(mix(p, k, 0.18), k, 3.0);
        int icon = ensureContrast(t, b, 3.0);
        int danger = ensureContrast(dark ? 0xFFFF7B72 : 0xFFC93B3B, b, 3.0);
        int warn = ensureContrast(dark ? 0xFFE6B85C : 0xFFB7791F, b, 3.0);
        int cursor = dark ? 0xFFFFC24D : 0xFFD98E00;
        int shadow = dark ? 0x33000000 : 0x1F33506E;
        int radius = Math.max(0, Math.min(20, radiusDp));
        return new Palette(PRESET_CUSTOM, "自定义",
                p, pDeep, t, muted, compInk, cursor, sub, line,
                mix(b, t, 0.22), mix(b, k, 0.5), b, mix(b, k, 0.6), k,
                func, funcPressed, keyPressed, tint, icon, danger, warn,
                k, dark ? 0x66000000 : 0x551B2A3D, onPrimary, shadow,
                radius, outline, shadowOn, p, b, k, reqInk);
    }

    /** 自定义槽序列化:主色|背景|键面|文字|圆角|描边|底影(6 位十六进制)。 */
    public static String encodeCustom(Palette p) {
        if (p == null) p = BLUE_WHITE;
        return hex(p.basePrimary) + "|" + hex(p.baseBg) + "|"
                + hex(p.baseKey) + "|" + hex(p.baseInk) + "|"
                + p.radiusDp + "|" + (p.baseOutline ? 1 : 0) + "|"
                + (p.baseShadow ? 1 : 0);
    }

    public static Palette decodeCustom(String s) {
        if (s == null) return customFromBlue();
        String[] parts = s.split("\\|");
        if (parts.length < 4) return customFromBlue();
        try {
            int p = parseColor(parts[0], BLUE_WHITE.primary);
            int b = parseColor(parts[1], BLUE_WHITE.bg);
            int k = parseColor(parts[2], BLUE_WHITE.key);
            int t = parseColor(parts[3], BLUE_WHITE.ink);
            int r = parts.length > 4
                    ? Integer.parseInt(parts[4].trim()) : 8;
            boolean outline = parts.length <= 5
                    || "1".equals(parts[5].trim());
            boolean shadow = parts.length <= 6
                    || "1".equals(parts[6].trim());
            return custom(p, b, k, t, r, outline, shadow);
        } catch (Exception e) {
            return customFromBlue();
        }
    }

    /** 自定义槽初值 = 蓝白基础四色(不是当前预设,避免来回套娃)。 */
    public static Palette customFromBlue() {
        return custom(BLUE_WHITE.basePrimary, BLUE_WHITE.baseBg,
                BLUE_WHITE.baseKey, BLUE_WHITE.baseInk,
                BLUE_WHITE.radiusDp, true, true);
    }

    /**
     * 设置值 -> 色板:预设直接取;自定义槽解序列化;再叠材质包。
     * 老版本没有主题/材质字段时给默认蓝白与默认材质。
     */
    public static Palette fromSetting(int id, String custom) {
        return fromSetting(id, custom, MATERIAL_DEFAULT);
    }

    public static Palette fromSetting(int id, String custom,
                                      int materialId) {
        int p = clampPreset(id);
        Palette base = p == PRESET_CUSTOM ? decodeCustom(custom) : preset(p);
        return applyMaterial(base, materialId);
    }

    /** 切换当前色板:所有 Theme.XXX 静态快照一起更新。 */
    public static void setCurrent(Palette p) {
        if (p == null) p = BLUE_WHITE;
        BLUE = p.primary;
        BLUE_DEEP = p.primaryDeep;
        INK = p.ink;
        MUTED = p.muted;
        COMP_INK = p.compInk;
        COMP_CURSOR = p.compCursor;
        SUB = p.sub;
        LINE = p.line;
        DIVIDER = p.divider;
        BG_TOP = p.bgTop;
        BG = p.bg;
        TOPBAR = p.topbar;
        FUNC = p.func;
        FUNC_PRESSED = p.funcPressed;
        KEY_PRESSED = p.keyPressed;
        TINT = p.tint;
        ICON = p.icon;
        DANGER = p.danger;
        WARN = p.warn;
        KEY_FACE = p.key;
        CARD = p.card;
        OVERLAY = p.overlay;
        ON_PRIMARY = p.onPrimary;
        SHADOW = p.shadow;
        KEY_RADIUS_DP = p.keyRadiusDp;
        OUTLINE = p.outline;
        SHADOW_ON = p.shadowOn;
        MATERIAL_ID = p.materialId;
        MATERIAL_NAME = material(p.materialId).name;
        KEY_SHAPE = p.shape;
        KEY_TEXTURE = p.texture;
        KEY_LAYER = p.layer;
        if (p.id == PRESET_BLUE) {
            OVERLAY_SOFT = 0x402E4A6B;
            PAGE_BG = 0xFFF0F4FA;
            FIELD_BG = 0xFFF2F7FD;
            SWITCH_OFF = 0xFFC9D8EC;
            ARROW = 0xFFA9BCD4;
        } else if (p.id == PRESET_DARK) {
            OVERLAY_SOFT = 0x55000000;
            PAGE_BG = 0xFF0E141B;
            FIELD_BG = 0xFF1A242F;
            SWITCH_OFF = 0xFF33465C;
            ARROW = 0xFF6F8398;
        } else if (p.id == PRESET_WHITE) {
            OVERLAY_SOFT = 0x402E4A6B;
            PAGE_BG = 0xFFF7F9FC;
            FIELD_BG = 0xFFF4F7FB;
            SWITCH_OFF = 0xFFDCE3EC;
            ARROW = 0xFFA6AFBA;
        } else if (p.id == PRESET_AUTUMN) {
            OVERLAY_SOFT = 0x402E1A08;
            PAGE_BG = 0xFFFBF3E7;
            FIELD_BG = 0xFFFDF8EF;
            SWITCH_OFF = 0xFFE0C9AC;
            ARROW = 0xFFBCA488;
        } else {
            OVERLAY_SOFT = luminance(p.bg) < 0.35
                    ? 0x55000000 : 0x402E4A6B;
            PAGE_BG = mix(p.bg, p.key, 0.55);
            FIELD_BG = mix(p.bg, p.key, 0.68);
            SWITCH_OFF = mix(p.line, p.key, 0.4);
            ARROW = p.muted;
        }
        CURRENT_ID = p.id;
        CURRENT_NAME = p.name;
    }

    /** 界面重建判断用:色板变了才重建,设置页改别的不用重建键盘。 */
    public static String currentKey() {
        return CURRENT_ID + ":" + Integer.toHexString(BLUE) + ":"
                + Integer.toHexString(BG) + ":"
                + Integer.toHexString(KEY_FACE) + ":"
                + Integer.toHexString(INK) + ":" + KEY_RADIUS_DP + ":"
                + (OUTLINE ? 1 : 0) + ":" + (SHADOW_ON ? 1 : 0)
                + ":" + MATERIAL_ID + ":" + KEY_SHAPE + ":"
                + KEY_TEXTURE + ":" + KEY_LAYER;
    }

    // ---------- 颜色工具(纯 Java) ----------

    public static int opaque(int color, int fallback) {
        if ((color >>> 24) == 0) return fallback;
        return 0xFF000000 | (color & 0x00FFFFFF);
    }

    public static int parseColor(String s, int fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() == 3) {
            t = "" + t.charAt(0) + t.charAt(0) + t.charAt(1) + t.charAt(1)
                    + t.charAt(2) + t.charAt(2);
        }
        if (t.length() != 6) return fallback;
        try {
            return 0xFF000000 | Integer.parseInt(t, 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String hex(int color) {
        return String.format(java.util.Locale.ROOT, "#%06X",
                color & 0x00FFFFFF);
    }

    /** 两色按比例混合,t=0 取 a,t=1 取 b。 */
    public static int mix(int a, int b, double t) {
        double k = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - k)
                + ((b >> 16) & 0xFF) * k);
        int g = (int) Math.round(((a >> 8) & 0xFF) * (1 - k)
                + ((b >> 8) & 0xFF) * k);
        int bl = (int) Math.round((a & 0xFF) * (1 - k) + (b & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** 调亮/调暗:amt>0 向白靠,amt<0 向黑靠。 */
    public static int shift(int color, double amt) {
        return amt >= 0 ? mix(color, 0xFFFFFFFF, amt)
                : mix(color, 0xFF000000, -amt);
    }

    /** WCAG 相对亮度 0..1。 */
    public static double luminance(int color) {
        double r = channel((color >> 16) & 0xFF);
        double g = channel((color >> 8) & 0xFF);
        double b = channel(color & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** 对比度 1..21。 */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        double hi = Math.max(la, lb);
        double lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    /**
     * 文字对比度兜底:不够就沿着原色向黑/白渐变,取第一个达标的;
     * 都不行就取对比更高的一极(黑或白)。保留色相优先。
     */
    public static int ensureContrast(int fg, int bg, double min) {
        if (contrast(fg, bg) >= min) return fg;
        int dark = 0xFF101418;
        int light = 0xFFF8FAFC;
        int target = contrast(dark, bg) >= contrast(light, bg) ? dark : light;
        for (int i = 1; i <= 10; i++) {
            int c = mix(fg, target, i / 10.0);
            if (contrast(c, bg) >= min) return c;
        }
        return target;
    }

    /** 自定义文字色是否被自动修正(设置页提示用)。 */
    public static boolean inkAdjusted(Palette p) {
        return p != null && p.baseInk != p.ink;
    }
}
