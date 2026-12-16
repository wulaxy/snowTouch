package com.k2fsa.sherpa.onnx;

import android.content.res.AssetManager;

// 与 sherpa-onnx v2.0.4 官方 Kotlin API 等价的 Java 类(上游 Apache-2.0)。
// native 方法名/签名与官方 OfflinePunctuation.kt 一一对应。
public class OfflinePunctuation {
    private long ptr;

    public OfflinePunctuation(AssetManager assetManager,
            OfflinePunctuationConfig config) {
        ptr = assetManager != null ? newFromAsset(assetManager, config)
                : newFromFile(config);
        if (ptr == 0) {
            throw new IllegalArgumentException(
                    "Invalid OfflinePunctuationConfig: failed to create native OfflinePunctuation");
        }
    }

    public String addPunctuation(String text) {
        return addPunctuation(ptr, text);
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
    private native String addPunctuation(long ptr, String text);
    private native long newFromAsset(AssetManager assetManager,
            OfflinePunctuationConfig config);
    private native long newFromFile(OfflinePunctuationConfig config);

    static {
        System.loadLibrary("sherpa-onnx-jni");
    }
}
