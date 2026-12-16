package com.k2fsa.sherpa.onnx;

// 按 sherpa-onnx v2.0.4 官方 Kotlin API 的类名/字段名/类型等价生成的 Java 类,
// 供纯 Java 工程调用其 JNI(libsherpa-onnx-jni.so)。上游 Apache-2.0。
public class OfflineFunAsrNanoModelConfig {
    public String encoderAdaptor = "";
    public String llm = "";
    public String embedding = "";
    public String tokenizer = "";
    public String systemPrompt = "You are a helpful assistant.";
    public String userPrompt = "语音转写：";
    public int maxNewTokens = 512;
    public float temperature = 1e-6f;
    public float topP = 0.8f;
    public int seed = 42;
    public String language = "";
    public boolean itn = true;
    public String hotwords = "";
}
