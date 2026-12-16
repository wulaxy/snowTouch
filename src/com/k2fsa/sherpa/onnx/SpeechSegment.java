package com.k2fsa.sherpa.onnx;

// 与 sherpa-onnx v2.0.4 官方 Kotlin API 等价的 Java 类(上游 Apache-2.0)。
public class SpeechSegment {
    public final int start;
    public final float[] samples;

    public SpeechSegment(int start, float[] samples) {
        this.start = start;
        this.samples = samples;
    }
}
