package com.wulaxy.xueqingime;

/**
 * 流式 PCM16 帧切块(纯逻辑,可自测):
 * 录音线程每次读到的 short 采样数不固定,这里累积成固定 50ms(800 采样)
 * 的浮点块喂给 online stream,松手 flush 剩余不足一块的尾巴;
 * 采样一个不丢、不重排,只做 /32768 归一化到 [-1,1]。
 */
public final class VoiceStreamFeed {
    public static final int SAMPLE_RATE = 16000;
    public static final int CHUNK_SAMPLES = 800; // 50ms @16kHz

    public interface Sink {
        void onChunk(float[] samples);
    }

    private final short[] pending = new short[CHUNK_SAMPLES];
    private int pendingLen;

    public void accept(short[] pcm, int offset, int len, Sink sink) {
        if (pcm == null || sink == null || len <= 0) return;
        int off = Math.max(0, offset);
        int end = Math.min(pcm.length, off + len);
        while (off < end) {
            int take = Math.min(CHUNK_SAMPLES - pendingLen, end - off);
            System.arraycopy(pcm, off, pending, pendingLen, take);
            pendingLen += take;
            off += take;
            if (pendingLen == CHUNK_SAMPLES) emit(sink);
        }
    }

    public void flush(Sink sink) {
        if (pendingLen > 0 && sink != null) emit(sink);
    }

    public int pending() {
        return pendingLen;
    }

    private void emit(Sink sink) {
        float[] out = new float[pendingLen];
        for (int i = 0; i < pendingLen; i++) out[i] = pending[i] / 32768f;
        pendingLen = 0;
        sink.onChunk(out);
    }
}
