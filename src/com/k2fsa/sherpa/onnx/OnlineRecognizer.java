package com.k2fsa.sherpa.onnx;

import android.content.res.AssetManager;

// 与 sherpa-onnx v2.0.4 官方 Kotlin API 等价的 Java 类(上游 Apache-2.0)。
public class OnlineRecognizer {
    private long ptr;
    public final OnlineRecognizerConfig config;

    public OnlineRecognizer(AssetManager assetManager, OnlineRecognizerConfig config) {
        this.config = config;
        ptr = assetManager != null ? newFromAsset(assetManager, config) : newFromFile(config);
        if (ptr == 0) {
            throw new IllegalArgumentException(
                    "Invalid OnlineRecognizerConfig: failed to create native OnlineRecognizer");
        }
    }

    public OnlineStream createStream() {
        return createStream("");
    }

    public OnlineStream createStream(String hotwords) {
        return new OnlineStream(createStream(ptr, hotwords == null ? "" : hotwords));
    }

    public void reset(OnlineStream stream) {
        reset(ptr, stream.ptr);
    }

    public void decode(OnlineStream stream) {
        decode(ptr, stream.ptr);
    }

    public boolean isEndpoint(OnlineStream stream) {
        return isEndpoint(ptr, stream.ptr);
    }

    public boolean isReady(OnlineStream stream) {
        return isReady(ptr, stream.ptr);
    }

    public OnlineRecognizerResult getResult(OnlineStream stream) {
        return getResult(ptr, stream.ptr);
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
    private native long newFromAsset(AssetManager assetManager, OnlineRecognizerConfig config);
    private native long newFromFile(OnlineRecognizerConfig config);
    private native long createStream(long ptr, String hotwords);
    private native void reset(long ptr, long streamPtr);
    private native void decode(long ptr, long streamPtr);
    private native boolean isEndpoint(long ptr, long streamPtr);
    private native boolean isReady(long ptr, long streamPtr);
    private native OnlineRecognizerResult getResult(long ptr, long streamPtr);

    public static native void prependAdspLibraryPath(String newPath);

    static {
        System.loadLibrary("sherpa-onnx-jni");
    }
}
