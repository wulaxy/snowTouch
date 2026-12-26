import com.wulaxy.xueqingime.PinyinEngine;
import com.wulaxy.xueqingime.VoiceCorrect;
import com.wulaxy.xueqingime.VoicePunct;
import com.wulaxy.xueqingime.VoiceShortAudio;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * 0.0.79 短语音分层定位自测(纯逻辑,不加载 native/模型):
 * 1) 短音频补静音垫的长度/零填充/不改长音频;
 * 2) 短词/短专名不加本地标点;
 * 3) 后处理层不背识别错例的锅:给定错例原样放行,不堆词表补丁;
 * 4) 源码接线:短句整段识别前补padding、短路径不裁VAD音频、
 *    增强档热词逐句setOption、快档不走模型热词。
 */
public class VoiceShortSelfTest {
    static final int SR = 16000;

    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK   " : "FAIL ") + what);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got
                + (ok ? "" : " (期望 " + want + ")"));
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        // 1. 短音频补静音垫:头 300ms、尾 500ms,总长至少 2 秒
        float[] shortClip = new float[SR * 6 / 10]; // 0.6s
        for (int i = 0; i < shortClip.length; i++) {
            shortClip[i] = (float) Math.sin(i * 0.05) * 0.4f;
        }
        check("2秒内按短句处理", VoiceShortAudio.isShortPhrase(shortClip.length));
        float[] padded = VoiceShortAudio.padForShort(shortClip);
        check("短音频补后引用变化", padded != shortClip);
        check("补后至少2秒", padded.length >= VoiceShortAudio.MIN_PADDED_SAMPLES);
        check("头垫300ms静音",
                padded.length >= VoiceShortAudio.HEAD_PAD_SAMPLES
                        && padded[0] == 0f
                        && padded[VoiceShortAudio.HEAD_PAD_SAMPLES - 1] == 0f);
        check("原采样在头垫后原样保留",
                padded[VoiceShortAudio.HEAD_PAD_SAMPLES] == shortClip[0]
                        && padded[VoiceShortAudio.HEAD_PAD_SAMPLES + shortClip.length - 1]
                        == shortClip[shortClip.length - 1]);
        check("尾垫至少500ms静音",
                padded.length - VoiceShortAudio.HEAD_PAD_SAMPLES
                        - shortClip.length >= VoiceShortAudio.TAIL_PAD_SAMPLES
                        && padded[padded.length - 1] == 0f);

        float[] near2s = new float[SR * 2 - 100];
        float[] pad2 = VoiceShortAudio.padForShort(near2s);
        check("近2秒补后不少于2秒且头尾都有垫",
                pad2.length >= VoiceShortAudio.MIN_PADDED_SAMPLES
                        && pad2.length == VoiceShortAudio.HEAD_PAD_SAMPLES
                        + near2s.length + VoiceShortAudio.TAIL_PAD_SAMPLES);
        float[] twoSec = new float[SR * 2];
        check("满2秒不再补", VoiceShortAudio.padForShort(twoSec) == twoSec);
        float[] longClip = new float[SR * 5];
        check("长音频不动", VoiceShortAudio.padForShort(longClip) == longClip
                && !VoiceShortAudio.isShortPhrase(longClip.length));
        check("空/null安全",
                VoiceShortAudio.padForShort(null) == null
                        && VoiceShortAudio.padForShort(new float[0]).length == 0);

        // 2. 短词/短专名不加本地标点
        check("短专名2字不加", !VoicePunct.shouldPunctuate("雪青"));
        check("短名词3字不加", !VoicePunct.shouldPunctuate("剪贴板"));
        check("短词4字不加", !VoicePunct.shouldPunctuate("输入法啊"));
        check("5字短句可加", VoicePunct.shouldPunctuate("今天天气好"));

        // 3. 后处理层对照:真实错例「先不到」不是同音纠错能改的,
        // 现有逻辑原样放行,说明根因不在文字纠错/标点层(不塞错例补丁)
        PinyinEngine e = new PinyinEngine(new FileInputStream(args[0]));
        String bad = "我现在一时半会儿也先不到啊";
        eq("错例不被同音纠错误改", VoiceCorrect.correct(bad, e), bad);
        check("错例不靠塞热词修",
                !VoiceCorrect.hotwords(null).contains("找不到"));
        eq("普通短动宾不被改成专名",
                VoiceCorrect.correct("找不到", e), "找不到");
        eq("常用短句不改", VoiceCorrect.correct("你好", e), "你好");
        eq("短专名正例仍可纠回",
                VoiceCorrect.correct("血清", e), "雪青");
        eq("短专名正例仍可纠回2",
                VoiceCorrect.correct("豆宝", e), "豆包");

        // 4. 源码接线核对
        String ime = src("ImeService.java");
        String engine = src("VoiceEngine.java");
        String stream = new String(Files.readAllBytes(Paths.get(
                "src/com/k2fsa/sherpa/onnx/OfflineStream.java")), "UTF-8");
        String correct = src("VoiceCorrect.java");
        check("短句整段识别前补静音",
                ime.contains("VoiceShortAudio.isShortPhrase(samples.length)")
                        && ime.contains("samples = VoiceShortAudio.padForShort(samples)"));
        check("短句不拿VAD裁剪音频送识别",
                ime.contains("raw = voice.transcribe(samples, samples,"));
        check("松手收尾450ms",
                ime.contains("}, 450);")
                        && ime.contains("松手多录 450ms"));
        check("增强档逐句塞热词", engine.contains("stream.setOption(\"hotwords\"")
                && stream.contains("setOption"));
        check("基础档不走模型热词",
                engine.contains("effectiveTier() == VoiceTier.ENHANCED"));
        check("热词带上上下文/缓存",
                engine.contains("VoiceCorrect.hotwordsDynamic(")
                        && engine.contains("fixes, context, cache)"));
        check("纠错有常用词/近音门槛",
                correct.contains("COMMON_SCORE")
                        && correct.contains("engine.wordScore(window) >= COMMON_SCORE"));

        System.out.println("VOICESHORT_SELFTEST_OK");
    }

    static String src(String file) throws Exception {
        return new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/" + file)), "UTF-8");
    }
}
