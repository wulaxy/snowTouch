package com.k2fsa.sherpa.onnx;

// 按 sherpa-onnx v2.0.4 官方 Kotlin API 的类名/字段名/类型等价生成的 Java 类,
// 供纯 Java 工程调用其 JNI(libsherpa-onnx-jni.so)。上游 Apache-2.0。
public class OfflineMoonshineModelConfig {
    public String preprocessor = "";
    public String encoder = "";
    public String uncachedDecoder = "";
    public String cachedDecoder = "";
    public String mergedDecoder = "";
    public QnnConfig qnnConfig = new QnnConfig();
}
