package com.wulaxy.xueqingime;

/**
 * 流式结果单次上屏门(纯逻辑,可自测):
 * 同一个 sessionId 只允许 claim 一次;新 sessionId 可以再 claim;
 * sessionId<=0 一律拒绝。界面层仍同时校验 VoiceSessionGate 与输入环境。
 */
public final class VoiceStreamCommitGate {
    private long committed;

    public boolean claim(long sessionId) {
        if (sessionId <= 0 || sessionId == committed) return false;
        committed = sessionId;
        return true;
    }

    public boolean isCommitted(long sessionId) {
        return sessionId > 0 && sessionId == committed;
    }

    public void reset() {
        committed = 0;
    }
}
