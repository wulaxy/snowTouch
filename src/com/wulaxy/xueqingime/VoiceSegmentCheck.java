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
