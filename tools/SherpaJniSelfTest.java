import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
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

        System.out.println("SherpaJniSelfTest OK " + checks + " 项");
    }
}
