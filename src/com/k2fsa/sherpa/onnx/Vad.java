package com.k2fsa.sherpa.onnx;

import android.content.res.AssetManager;

// 与 sherpa-onnx v2.0.4 官方 Kotlin API 等价的 Java 类(上游 Apache-2.0)。
// native 方法名/签名与官方 Vad.kt 一一对应,改名会 UnsatisfiedLinkError。
public class Vad {
    private long ptr;
    public VadModelConfig config;

    public Vad(AssetManager assetManager, VadModelConfig config) {
        this.config = config;
        ptr = assetManager != null ? newFromAsset(assetManager, config)
                : newFromFile(config);
        if (ptr == 0) {
            throw new IllegalArgumentException(
                    "Invalid VadModelConfig: failed to create native Vad");
        }
    }

    public float compute(float[] samples) {
        return compute(ptr, samples);
    }

    public void acceptWaveform(float[] samples) {
        acceptWaveform(ptr, samples);
    }

    public boolean empty() {
        return empty(ptr);
    }

    public void pop() {
        pop(ptr);
    }

    public SpeechSegment front() {
        // native 直接构造并返回 SpeechSegment(构造签名 (J[F)V),
        // 不是 Object[];声明错了会在 native 里 NoSuchMethodError。
        return front(ptr);
    }

    public void clear() {
        clear(ptr);
    }

    public boolean isSpeechDetected() {
        return isSpeechDetected(ptr);
    }

    public void reset() {
        reset(ptr);
    }

    public void flush() {
        flush(ptr);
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

    private native void delete(long ptr);
    private native long newFromAsset(AssetManager assetManager, VadModelConfig config);
    private native long newFromFile(VadModelConfig config);
    private native void acceptWaveform(long ptr, float[] samples);
    private native float compute(long ptr, float[] samples);
    private native boolean empty(long ptr);
    private native void pop(long ptr);
    private native void clear(long ptr);
    private native SpeechSegment front(long ptr);
    private native boolean isSpeechDetected(long ptr);
    private native void reset(long ptr);
    private native void flush(long ptr);

    static {
        System.loadLibrary("sherpa-onnx-jni");
    }
}
