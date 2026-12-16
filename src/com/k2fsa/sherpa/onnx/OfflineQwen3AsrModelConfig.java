package com.k2fsa.sherpa.onnx;

// 按 sherpa-onnx v2.0.4 官方 Kotlin API 的类名/字段名/类型等价生成的 Java 类,
// 供纯 Java 工程调用其 JNI(libsherpa-onnx-jni.so)。上游 Apache-2.0。
public class OfflineQwen3AsrModelConfig {
    public String convFrontend = "";
    public String encoder = "";
    public String decoder = "";
    public String tokenizer = "";
    public int maxTotalLen = 512;
    public int maxNewTokens = 128;
    public float temperature = 1e-6f;
    public float topP = 0.8f;
    public int seed = 42;
    public String hotwords = "";
}
