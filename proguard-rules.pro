# sherpa-onnx JNI 全包 keep(2026-12-17,voice-vad 崩溃后补)。
#
# libsherpa-onnx-jni.so 按全限定类名+字段名+构造/方法签名找 Java 类:
# 配置类字段逐个按名读(OfflineModelConfig 等),结果类在 native 里
# 按签名构造(OfflineRecognizerResult、SpeechSegment (J[F)V),
# native 方法按 Java_com_k2fsa_sherpa_onnx_* 符号链接。
# R8 一旦改名/删字段/删构造,运行时就是 NoSuchMethodError /
# NoSuchFieldError / UnsatisfiedLinkError,而且只在真机调到那条路才爆。
# 所以整个包原样保留,不逐类挑——漏一个就是一次真机崩溃。
# 现在 minifyEnabled 还是 false,这份规则是给将来开 R8 时兜底的;
# 0.0.46 的 voice-vad 崩溃不是混淆,是 SpeechSegment.start 写成
# int、Vad.front 声明成 Object[],与 native 签名对不上(已修)。
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keepclassmembers class com.k2fsa.sherpa.onnx.** { *; }
