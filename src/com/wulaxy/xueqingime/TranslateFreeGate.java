package com.wulaxy.xueqingime;

/**
 * 翻译免费兜底(SimplyTranslate / MyMemory)的首次确认门控纯逻辑:
 * 首次使用前明确提示文本将发往第三方,用户确认后记住,设置可关闭。
 */
public final class TranslateFreeGate {
    private TranslateFreeGate() {}

    public static final String NOTICE =
            "首次使用免费翻译：文本将发往第三方 SimplyTranslate / MyMemory，"
                    + "敏感文本不要使用。点按本行同意并继续（可在设置关闭免费兜底）。";
    public static final String BLOCKED_DISABLED =
            "免费翻译兜底已关闭；请先在设置里配置并启用翻译服务，"
                    + "或在设置「服务配置」打开免费兜底";
    public static final String BLOCKED_UNCONFIRMED =
            "免费翻译兜底需要先确认文本将发往第三方（SimplyTranslate / MyMemory），"
                    + "点按本行同意并继续";

    public static boolean needsConfirm(boolean freeEnabled, boolean confirmed) {
        return freeEnabled && !confirmed;
    }

    public static boolean allowFree(boolean freeEnabled, boolean confirmed) {
        return freeEnabled && confirmed;
    }

    public static boolean canTranslate(boolean hasProvider,
                                       boolean freeEnabled, boolean confirmed) {
        return hasProvider || allowFree(freeEnabled, confirmed);
    }

    /** 未确认或已关闭时给用户的明确说明,不静默失败。 */
    public static String blockedMessage(boolean freeEnabled) {
        return freeEnabled ? BLOCKED_UNCONFIRMED : BLOCKED_DISABLED;
    }
}
