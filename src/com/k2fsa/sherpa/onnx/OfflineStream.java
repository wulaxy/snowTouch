package com.k2fsa.sherpa.onnx;

// 与 sherpa-onnx v2.0.4 官方 Kotlin API 等价的 Java 类(上游 Apache-2.0)。
public class OfflineStream {
    public long ptr;

    public OfflineStream(long ptr) {
        if (ptr == 0) throw new IllegalArgumentException("Failed to create native OfflineStream");
        this.ptr = ptr;
    }

    public void acceptWaveform(float[] samples, int sampleRate) {
        acceptWaveform(ptr, samples, sampleRate);
    }

    /**
     * 每条流的运行时选项(v2.0.4 per-stream prompt options):
     * FunASR-Nano 可逐句设 "hotwords"(逗号分隔)等提示选项,
     * 不用为换热词重建识别器重载模型。
     */
    public void setOption(String key, String value) {
        setOption(ptr, key, value);
    }

    public String getOption(String key) {
        return getOption(ptr, key);
    }

    public void release() {
        if (ptr != 0) {
            delete(ptr);
            ptr = 0;
        }
    }

    @Override
    protected void finalize() {
        release();
    }

    private native void acceptWaveform(long ptr, float[] samples, int sampleRate);
    private native void setOption(long ptr, String key, String value);
    private native String getOption(long ptr, String key);
    private native void delete(long ptr);

    static {
        System.loadLibrary("sherpa-onnx-jni");
    }
}
