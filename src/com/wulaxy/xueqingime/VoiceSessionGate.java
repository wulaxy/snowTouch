package com.wulaxy.xueqingime;

/**
 * 语音会话隔离/过期过滤/输入环境校验(纯逻辑,可自测):
 * - 每次录音 begin() 得到新 sessionId,旧 session 立即失效;
 * - 预览任务带递增 seq,只有最新 seq 且未取消的结果才允许显示;
 *   解码途中又排了新窗口,旧结果回来直接丢弃;
 * - cancel() 后本 session 的预览与最终结果都不再上屏;
 * - 最终上屏前再比一次包名+InputConnection 是否还是开始录音时那个。
 */
public final class VoiceSessionGate {
    private long current;
    private boolean cancelled;
    private long latestSeq;
    private long appliedSeq;

    /** 开始新录音会话,旧会话全部失效;返回新的 sessionId(从 1 起)。 */
    public long begin() {
        current++;
        cancelled = false;
        latestSeq = 0;
        appliedSeq = 0;
        return current;
    }

    public long currentId() {
        return current;
    }

    public boolean isCurrent(long sessionId) {
        return sessionId != 0 && sessionId == current && !cancelled;
    }

    public boolean isCancelled(long sessionId) {
        return sessionId == current && cancelled;
    }

    public void cancel(long sessionId) {
        if (sessionId == current) cancelled = true;
    }

    /** 排一个预览任务,返回递增 seq;会话已失效返回 -1。 */
    public long schedule(long sessionId) {
        if (!isCurrent(sessionId)) return -1;
        return ++latestSeq;
    }

    /** 预览结果回来:必须是当前会话、最新 seq、且未用过。 */
    public boolean accept(long sessionId, long seq) {
        if (!isCurrent(sessionId)) return false;
        if (seq <= 0 || seq != latestSeq || seq <= appliedSeq) return false;
        appliedSeq = seq;
        return true;
    }

    /** 最终上屏前输入环境校验:包名不变且仍是同一个 InputConnection。 */
    public static boolean sameEnvironment(String startPackage,
            String nowPackage, boolean sameConnection) {
        boolean pkgSame = startPackage == null
                ? nowPackage == null : startPackage.equals(nowPackage);
        return pkgSame && sameConnection;
    }
}
