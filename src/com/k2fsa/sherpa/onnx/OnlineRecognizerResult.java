package com.k2fsa.sherpa.onnx;

// 与 sherpa-onnx v2.0.4 官方 Kotlin data class 同签名, JNI 按此构造
// (Ljava/lang/String;[Ljava/lang/String;[F[F)V。
public class OnlineRecognizerResult {
    public final String text;
    public final String[] tokens;
    public final float[] timestamps;
    public final float[] ysProbs;

    public OnlineRecognizerResult(String text, String[] tokens,
                                  float[] timestamps, float[] ysProbs) {
        this.text = text;
        this.tokens = tokens;
        this.timestamps = timestamps;
        this.ysProbs = ysProbs;
    }
}
