package com.wulaxy.xueqingime;

import java.util.List;

/**
 * 分段拼接可信性判定(纯逻辑,可自测):
 * 只有后台把全部排队段识别完、结果段数与排队段数一致、且每段(含
 * 松手末段)都非空时,才允许用分段拼接结果。任何一条不满足都必须
 * 走整段兜底重识别——宁可慢一点,也不丢段、不把半截当整句上屏。
 */
public final class VoiceSegmentCheck {
    private VoiceSegmentCheck() {}

    /**
     * 短句整句识别上限(采样数):8 秒以内的录音不走分段拼接,
     * 整段一次送识别。分段每段独立解码没上下文,短句本来一口气
     * 说完,切开只会丢语境、错字变多(真机:「那我怎么去形容呢」
     * 分段后只剩残句);8 秒整句在增强档的解码耗时仍可接受,
     * 超过 8 秒才靠后台分段提前识别保松手出字速度。
     */
    static final int WHOLE_MAX_SAMPLES = 8 * 16000;

    /** 这段录音是否短到应该整句一次识别(不分段拼接)。 */
    public static boolean isShortUtterance(int samples) {
        return samples > 0 && samples <= WHOLE_MAX_SAMPLES;
    }

    /**
     * @param done       后台已完成的段结果(按录音顺序)
     * @param expected   排队段总数(不含松手末段)
     * @param allDecoded 后台是否已收尾(awaitCompleted 未超时)
     * @param cancelled  本次录音是否已取消
     * @param tailPresent 松手末段是否有音频
     * @param tailText   松手末段识别结果
     */
    public static boolean trustStitch(List<String> done, int expected,
            boolean allDecoded, boolean cancelled,
            boolean tailPresent, String tailText) {
        if (cancelled || !allDecoded) return false;
        int n = done == null ? 0 : done.size();
        if (expected < 0 || n != expected) return false;
        for (int i = 0; i < n; i++) {
            String s = done.get(i);
            if (s == null || s.trim().isEmpty()) return false;
        }
        if (tailPresent && (tailText == null || tailText.trim().isEmpty())) {
            return false;
        }
        return true;
    }
}
