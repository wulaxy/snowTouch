package com.k2fsa.sherpa.onnx;

// 与 sherpa-onnx v2.0.4 官方 Kotlin data class 同签名, JNI 按此构造。
public class OfflineRecognizerResult {
    public final String text;
    public final String[] tokens;
    public final float[] timestamps;
    public final String lang;
    public final String emotion;
    public final String event;
    public final float[] durations;
    public final int[] words;

    public OfflineRecognizerResult(String text, String[] tokens, float[] timestamps,
                                   String lang, String emotion, String event,
                                   float[] durations, int[] words) {
        this.text = text;
        this.tokens = tokens;
        this.timestamps = timestamps;
        this.lang = lang;
        this.emotion = emotion;
        this.event = event;
        this.durations = durations;
        this.words = words;
    }
}
