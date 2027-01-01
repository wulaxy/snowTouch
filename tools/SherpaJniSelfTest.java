import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizerResult;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.SpeechSegment;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * sherpa JNI 签名回归(0.0.46 真机 voice-vad 崩溃后补)。
 *
 * libsherpa-onnx-jni.so 在 native 侧按签名构造结果类:
 * SpeechSegment 是 (J[F)V(start 为 long),写成 int 就
 * NoSuchMethodError;Vad.front 的 native 返回 SpeechSegment 本身,
 * 声明成 Object[] 同样对不上。这类错误编译期查不出来、桌面也跑不到
 * native,只能把签名钉死在这里,改错了自测先红。
 * Vad 类有静态 loadLibrary,桌面加载不了,用不初始化的反射只看声明。
 */
public class SherpaJniSelfTest {
    static int checks = 0;

    static void ok(boolean cond, String what) {
        checks++;
        if (!cond) throw new AssertionError(what);
    }

    static void field(Class<?> cls, String name, Class<?> type) {
        try {
            Field f = cls.getField(name);
            ok(f.getType() == type, cls.getSimpleName() + "." + name
                    + " 类型应为 " + type.getSimpleName() + ", 实际 "
                    + f.getType().getSimpleName());
        } catch (NoSuchFieldException e) {
            throw new AssertionError(cls.getSimpleName() + " 缺字段 " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        // SpeechSegment:(J[F)V + long start 字段
        Constructor<SpeechSegment> seg =
                SpeechSegment.class.getConstructor(long.class, float[].class);
        ok(seg != null, "SpeechSegment 构造必须是 (long,float[])");
        Field start = SpeechSegment.class.getField("start");
        ok(start.getType() == long.class, "SpeechSegment.start 必须是 long");
        SpeechSegment s = seg.newInstance(123456789012L, new float[]{1f, 2f});
        ok(s.start == 123456789012L && s.samples.length == 2,
                "SpeechSegment 构造赋值");

        // Vad.front:native 返回 SpeechSegment,不是 Object[]
        Class<?> vad = Class.forName("com.k2fsa.sherpa.onnx.Vad", false,
                SherpaJniSelfTest.class.getClassLoader());
        Method front = vad.getDeclaredMethod("front", long.class);
        ok(Modifier.isNative(front.getModifiers()), "Vad.front(long) 必须是 native");
        ok(front.getReturnType() == SpeechSegment.class,
                "Vad.front(long) 返回必须是 SpeechSegment,实际 "
                        + front.getReturnType());

        // OfflineRecognizerResult:native 按此构造,签名钉死
        Constructor<OfflineRecognizerResult> res =
                OfflineRecognizerResult.class.getConstructor(
                        String.class, String[].class, float[].class,
                        String.class, String.class, String.class,
                        float[].class, int[].class);
        ok(res != null, "OfflineRecognizerResult 构造签名");

        // OfflineStream.setOption:逐句动态热词走 per-stream 选项,
        // native 签名 (JLjava/lang/String;Ljava/lang/String;)V 钉死
        Class<?> stream = Class.forName(
                "com.k2fsa.sherpa.onnx.OfflineStream", false,
                SherpaJniSelfTest.class.getClassLoader());
        Method setOpt = stream.getDeclaredMethod(
                "setOption", long.class, String.class, String.class);
        ok(Modifier.isNative(setOpt.getModifiers())
                && Modifier.isPrivate(setOpt.getModifiers()),
                "OfflineStream.setOption(long,String,String) 必须是 private native");
        Method pubSetOpt = stream.getMethod(
                "setOption", String.class, String.class);
        ok(!Modifier.isNative(pubSetOpt.getModifiers()),
                "OfflineStream.setOption(String,String) 公开包装必须存在");

        // keep 规则:sherpa 全包保留,build.gradle 两处都挂上
        String rules = new String(Files.readAllBytes(
                Paths.get("proguard-rules.pro")), "UTF-8");
        ok(rules.contains("-keep class com.k2fsa.sherpa.onnx.**"),
                "proguard-rules.pro 必须全包 keep sherpa");
        String gradle = new String(Files.readAllBytes(
                Paths.get("build.gradle")), "UTF-8");
        int refs = gradle.split("proguard-rules\\.pro", -1).length - 1;
        ok(refs >= 2, "build.gradle debug/release 都要挂 proguard-rules.pro");

        // OnlineRecognizer/OnlineStream: v2.0.4 原生库导出在线识别 JNI,
        // Java 封装字段名/方法签名按上游 Kotlin API 与 JNI 对齐钉死。
        ClassLoader cl = SherpaJniSelfTest.class.getClassLoader();
        Class<?> onRec = Class.forName(
                "com.k2fsa.sherpa.onnx.OnlineRecognizer", false, cl);
        Method onNewFile = onRec.getDeclaredMethod("newFromFile",
                OnlineRecognizerConfig.class);
        ok(Modifier.isNative(onNewFile.getModifiers())
                && onNewFile.getReturnType() == long.class,
                "OnlineRecognizer.newFromFile(Config) native long");
        Method onNewAsset = onRec.getDeclaredMethod("newFromAsset",
                android.content.res.AssetManager.class,
                OnlineRecognizerConfig.class);
        ok(Modifier.isNative(onNewAsset.getModifiers())
                && onNewAsset.getReturnType() == long.class,
                "OnlineRecognizer.newFromAsset native long");
        Method onCreate = onRec.getDeclaredMethod("createStream",
                long.class, String.class);
        ok(Modifier.isNative(onCreate.getModifiers())
                && onCreate.getReturnType() == long.class,
                "OnlineRecognizer.createStream(long,String) native long");
        Method onReset = onRec.getDeclaredMethod("reset",
                long.class, long.class);
        ok(Modifier.isNative(onReset.getModifiers())
                && onReset.getReturnType() == void.class,
                "OnlineRecognizer.reset(long,long) native void");
        Method onDecode = onRec.getDeclaredMethod("decode",
                long.class, long.class);
        ok(Modifier.isNative(onDecode.getModifiers())
                && onDecode.getReturnType() == void.class,
                "OnlineRecognizer.decode(long,long) native void");
        Method onIsEndpoint = onRec.getDeclaredMethod("isEndpoint",
                long.class, long.class);
        ok(Modifier.isNative(onIsEndpoint.getModifiers())
                && onIsEndpoint.getReturnType() == boolean.class,
                "OnlineRecognizer.isEndpoint(long,long) native boolean");
        Method onIsReady = onRec.getDeclaredMethod("isReady",
                long.class, long.class);
        ok(Modifier.isNative(onIsReady.getModifiers())
                && onIsReady.getReturnType() == boolean.class,
                "OnlineRecognizer.isReady(long,long) native boolean");
        Method onGetResult = onRec.getDeclaredMethod("getResult",
                long.class, long.class);
        ok(Modifier.isNative(onGetResult.getModifiers())
                && onGetResult.getReturnType() == OnlineRecognizerResult.class,
                "OnlineRecognizer.getResult(long,long) native OnlineRecognizerResult");
        Method onDelete = onRec.getDeclaredMethod("delete", long.class);
        ok(Modifier.isNative(onDelete.getModifiers())
                && onDelete.getReturnType() == void.class,
                "OnlineRecognizer.delete(long) native void");
        Method pubCreate = onRec.getMethod("createStream", String.class);
        ok(!Modifier.isNative(pubCreate.getModifiers())
                && pubCreate.getReturnType() == OnlineStream.class,
                "OnlineRecognizer.createStream(String) 公开包装返回 OnlineStream");
        Method pubReady = onRec.getMethod("isReady", OnlineStream.class);
        ok(!Modifier.isNative(pubReady.getModifiers())
                && pubReady.getReturnType() == boolean.class,
                "OnlineRecognizer.isReady(OnlineStream) 公开包装");
        Method pubGet = onRec.getMethod("getResult", OnlineStream.class);
        ok(!Modifier.isNative(pubGet.getModifiers())
                && pubGet.getReturnType() == OnlineRecognizerResult.class,
                "OnlineRecognizer.getResult(OnlineStream) 公开包装");

        Class<?> onStream = Class.forName(
                "com.k2fsa.sherpa.onnx.OnlineStream", false, cl);
        Method sAccept = onStream.getDeclaredMethod("acceptWaveform",
                long.class, float[].class, int.class);
        ok(Modifier.isNative(sAccept.getModifiers())
                && Modifier.isPrivate(sAccept.getModifiers())
                && sAccept.getReturnType() == void.class,
                "OnlineStream.acceptWaveform(long,float[],int) private native");
        Method sFinished = onStream.getDeclaredMethod("inputFinished", long.class);
        ok(Modifier.isNative(sFinished.getModifiers())
                && Modifier.isPrivate(sFinished.getModifiers()),
                "OnlineStream.inputFinished(long) private native");
        Method sSet = onStream.getDeclaredMethod("setOption",
                long.class, String.class, String.class);
        ok(Modifier.isNative(sSet.getModifiers())
                && Modifier.isPrivate(sSet.getModifiers()),
                "OnlineStream.setOption(long,String,String) private native");
        Method sGet = onStream.getDeclaredMethod("getOption",
                long.class, String.class);
        ok(Modifier.isNative(sGet.getModifiers())
                && sGet.getReturnType() == String.class,
                "OnlineStream.getOption(long,String) private native String");
        Method sDelete = onStream.getDeclaredMethod("delete", long.class);
        ok(Modifier.isNative(sDelete.getModifiers()),
                "OnlineStream.delete(long) private native");
        Method sPubAccept = onStream.getMethod("acceptWaveform",
                float[].class, int.class);
        ok(!Modifier.isNative(sPubAccept.getModifiers()),
                "OnlineStream.acceptWaveform(float[],int) 公开包装");
        Method sPubSet = onStream.getMethod("setOption",
                String.class, String.class);
        ok(!Modifier.isNative(sPubSet.getModifiers()),
                "OnlineStream.setOption(String,String) 公开包装");

        // OnlineRecognizerResult: JNI 按 (String,String[],float[],float[]) 构造
        Constructor<OnlineRecognizerResult> onRes =
                OnlineRecognizerResult.class.getConstructor(String.class,
                        String[].class, float[].class, float[].class);
        ok(onRes != null, "OnlineRecognizerResult 构造签名");
        field(OnlineRecognizerResult.class, "text", String.class);
        field(OnlineRecognizerResult.class, "tokens", String[].class);
        field(OnlineRecognizerResult.class, "timestamps", float[].class);
        field(OnlineRecognizerResult.class, "ysProbs", float[].class);

        // 在线配置类字段名/类型与 JNI GetFieldID 逐一对齐
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "featConfig", com.k2fsa.sherpa.onnx.FeatureConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "modelConfig", com.k2fsa.sherpa.onnx.OnlineModelConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "lmConfig", com.k2fsa.sherpa.onnx.OnlineLMConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "ctcFstDecoderConfig",
                com.k2fsa.sherpa.onnx.OnlineCtcFstDecoderConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "hr", com.k2fsa.sherpa.onnx.HomophoneReplacerConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "endpointConfig", com.k2fsa.sherpa.onnx.EndpointConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "enableEndpoint", boolean.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "decodingMethod", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "maxActivePaths", int.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "hotwordsFile", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "hotwordsScore", float.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "ruleFsts", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "ruleFars", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineRecognizerConfig.class,
                "blankPenalty", float.class);
        Class<?> omc = com.k2fsa.sherpa.onnx.OnlineModelConfig.class;
        field(omc, "transducer",
                com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig.class);
        field(omc, "paraformer",
                com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig.class);
        field(omc, "zipformer2Ctc",
                com.k2fsa.sherpa.onnx.OnlineZipformer2CtcModelConfig.class);
        field(omc, "neMoCtc",
                com.k2fsa.sherpa.onnx.OnlineNeMoCtcModelConfig.class);
        field(omc, "toneCtc",
                com.k2fsa.sherpa.onnx.OnlineToneCtcModelConfig.class);
        field(omc, "kaldi", com.k2fsa.sherpa.onnx.KaldiModelConfig.class);
        field(omc, "tokens", String.class);
        field(omc, "numThreads", int.class);
        field(omc, "debug", boolean.class);
        field(omc, "provider", String.class);
        field(omc, "modelType", String.class);
        field(omc, "modelingUnit", String.class);
        field(omc, "bpeVocab", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig.class,
                "encoder", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig.class,
                "decoder", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig.class,
                "encoder", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig.class,
                "decoder", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig.class,
                "joiner", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig.class,
                "qnnConfig", com.k2fsa.sherpa.onnx.QnnConfig.class);
        field(com.k2fsa.sherpa.onnx.OnlineLMConfig.class,
                "model", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineLMConfig.class,
                "scale", float.class);
        field(com.k2fsa.sherpa.onnx.OnlineCtcFstDecoderConfig.class,
                "graph", String.class);
        field(com.k2fsa.sherpa.onnx.OnlineCtcFstDecoderConfig.class,
                "maxActive", int.class);
        Class<?> ep = com.k2fsa.sherpa.onnx.EndpointConfig.class;
        field(ep, "rule1", com.k2fsa.sherpa.onnx.EndpointRule.class);
        field(ep, "rule2", com.k2fsa.sherpa.onnx.EndpointRule.class);
        field(ep, "rule3", com.k2fsa.sherpa.onnx.EndpointRule.class);
        Class<?> er = com.k2fsa.sherpa.onnx.EndpointRule.class;
        field(er, "mustContainNonSilence", boolean.class);
        field(er, "minTrailingSilence", float.class);
        field(er, "minUtteranceLength", float.class);

        System.out.println("SherpaJniSelfTest OK " + checks + " 项");
    }
}
