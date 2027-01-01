package com.k2fsa.sherpa.onnx;

// 按 sherpa-onnx v2.0.4 官方 Kotlin API 的类名/字段名/类型等价生成的 Java 类,
// 供纯 Java 工程调用其 JNI(libsherpa-onnx-jni.so)。上游 Apache-2.0。
public class EndpointRule {
    public boolean mustContainNonSilence = false;
    public float minTrailingSilence = 0.0f;
    public float minUtteranceLength = 0.0f;

    public EndpointRule() {}

    public EndpointRule(boolean mustContainNonSilence, float minTrailingSilence,
                        float minUtteranceLength) {
        this.mustContainNonSilence = mustContainNonSilence;
        this.minTrailingSilence = minTrailingSilence;
        this.minUtteranceLength = minUtteranceLength;
    }
}
