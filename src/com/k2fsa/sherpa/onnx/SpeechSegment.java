package com.k2fsa.sherpa.onnx;

// 与 sherpa-onnx v2.0.4 官方 Kotlin API 等价的 Java 类(上游 Apache-2.0)。
// start 必须是 long:libsherpa-onnx-jni.so 里 Vad.front 在 native 侧
// 按 (J[F)V 构造本类,写成 int 会 NoSuchMethodError(0.0.46 真机日志)。
// 类名/字段名/构造签名都不能改,混淆靠 proguard-rules.pro 全包 keep。
public class SpeechSegment {
    public final long start;
    public final float[] samples;

    public SpeechSegment(long start, float[] samples) {
        this.start = start;
        this.samples = samples;
    }
}
