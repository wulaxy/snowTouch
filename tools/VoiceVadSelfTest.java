import com.wulaxy.xueqingime.VoiceVad;
import java.util.Random;

/** 语音 VAD/幻听守卫自测:合成静音、底噪、正常样本;无增益放大。 */
public class VoiceVadSelfTest {
    static final int SR = 16000;
    static final Random RND = new Random(42);

    static void check(String what, boolean ok) {
        System.out.println((ok ? "OK  " : "FAIL") + " " + what);
        if (!ok) throw new AssertionError(what);
    }

    /** 谐波音节串,模拟浊音说话:每音节 180ms,间隔 60ms。 */
    static float[] speechLike(double sec, double peak, double f0) {
        float[] out = new float[(int) (sec * SR)];
        int syll = (int) (0.24 * SR), burst = (int) (0.18 * SR);
        for (int i = 0; i < out.length; i++) {
            int pos = i % syll;
            if (pos >= burst) continue;
            double env = Math.sin(Math.PI * pos / burst);
            double t = i / (double) SR;
            double v = Math.sin(2 * Math.PI * f0 * t)
                    + 0.6 * Math.sin(2 * Math.PI * f0 * 2 * t)
                    + 0.35 * Math.sin(2 * Math.PI * f0 * 3.7 * t)
                    + 0.15 * Math.sin(2 * Math.PI * f0 * 7.3 * t);
            out[i] = (float) (peak * env * v / 2.1);
        }
        return out;
    }

    /** 滤波噪声音节串(无基频,过零率偏高)。 */
    static float[] whisperLike(double sec, double peak) {
        float[] out = new float[(int) (sec * SR)];
        int syll = (int) (0.26 * SR), burst = (int) (0.2 * SR);
        double lp = 0;
        for (int i = 0; i < out.length; i++) {
            lp += 0.25 * ((RND.nextDouble() * 2 - 1) - lp); // 一阶低通
            int pos = i % syll;
            if (pos >= burst) continue;
            double env = Math.sin(Math.PI * pos / burst);
            out[i] = (float) (peak * env * lp * 2.2);
        }
        return out;
    }

    static float[] noise(double sec, double rms, boolean lowpass) {
        float[] out = new float[(int) (sec * SR)];
        double lp = 0;
        for (int i = 0; i < out.length; i++) {
            double w = RND.nextDouble() * 2 - 1;
            if (lowpass) {
                lp += 0.08 * (w - lp);
                out[i] = (float) (lp * rms * 4.5 + 0.3 * rms * Math.sin(2 * Math.PI * 100 * i / SR));
            } else {
                out[i] = (float) (w * rms * 1.73);
            }
        }
        return out;
    }

    static float[] concat(float[]... parts) {
        int n = 0;
        for (float[] p : parts) n += p.length;
        float[] out = new float[n];
        int o = 0;
        for (float[] p : parts) {
            System.arraycopy(p, 0, out, o, p.length);
            o += p.length;
        }
        return out;
    }

    static float[] silence(double sec) {
        return new float[(int) (sec * SR)];
    }

    static double peak(float[] a) {
        double p = 0;
        for (float v : a) p = Math.max(p, Math.abs(v));
        return p;
    }

    public static void main(String[] args) {
        // 1. 全零(麦克风被占用给静音)
        VoiceVad.Result r = VoiceVad.process(silence(3));
        check("全零 -> MIC_SILENT", r.reject == VoiceVad.Reject.MIC_SILENT);

        // 2. 极低底噪(旧版会被放大16倍喂识别)
        r = VoiceVad.process(noise(3, 0.0008, true));
        check("极低底噪 -> 拒绝(" + r.reject + ")", r.reject != VoiceVad.Reject.NONE);

        // 3. 风扇底噪恒定
        r = VoiceVad.process(noise(3, 0.01, true));
        check("恒定风扇噪 -> NO_SPEECH(" + r.reject + ")", r.reject == VoiceVad.Reject.NO_SPEECH);

        // 4. 嘶声恒定
        r = VoiceVad.process(noise(3, 0.01, false));
        check("恒定嘶声 -> NO_SPEECH(" + r.reject + ")", r.reject == VoiceVad.Reject.NO_SPEECH);

        // 5. 正常说话,首尾带静音:裁剪+电平原样(无增益)
        float[] normal = concat(silence(0.8), speechLike(2.0, 0.7, 130), silence(0.8));
        r = VoiceVad.process(normal);
        check("正常语音通过", r.reject == VoiceVad.Reject.NONE);
        check("无增益:输出峰值=输入峰值 " + peak(r.samples) + "/" + peak(normal),
                Math.abs(peak(r.samples) - peak(normal)) < 1e-6);
        // 首尾各留 300ms 余量防切擦音字头,0.8s 静音裁掉约 0.5s×2
        check("首尾静音被裁留300ms余量(" + r.samples.length / (double) SR + "s)",
                r.samples.length < normal.length - (int) (0.8 * SR)
                        && r.samples.length > 2.4 * SR);
        check("语音占比合理 " + r.speechRatio, r.speechRatio > 0.3 && r.speechRatio < 0.75);
        System.out.println("  snr=" + r.snrDb + "dB speech=" + r.speechSec + "s");

        // 6. 低电平语音(峰值0.04)+底噪:不要求识别,但绝不放大
        float[] quiet = concat(noise(0.6, 0.0012, true), speechLike(2.0, 0.04, 150),
                noise(0.6, 0.0012, true));
        r = VoiceVad.process(quiet);
        if (r.reject == VoiceVad.Reject.NONE) {
            check("低电平无增益:输出峰值<=输入峰值 " + peak(r.samples),
                    peak(r.samples) <= peak(quiet) + 1e-6);
        } else {
            System.out.println("OK   低电平被拒(" + r.reject + "),不放大硬凑");
        }

        // 7. 噪声型音节串+安静环境:同样不要求通过,只验不放大
        float[] whisper = concat(silence(0.5), whisperLike(2.0, 0.05), silence(0.5));
        r = VoiceVad.process(whisper);
        if (r.reject == VoiceVad.Reject.NONE) {
            check("噪声型无增益:输出峰值<=输入峰值",
                    peak(r.samples) <= peak(whisper) + 1e-6);
        } else {
            System.out.println("OK   噪声型被拒(" + r.reject + ")");
        }

        // 8. 长停顿正常语音:停顿段与语音段电平都原样
        float[] gap = concat(speechLike(0.8, 0.5, 140), noise(1.2, 0.002, true),
                speechLike(0.8, 0.5, 140));
        float[] gapCopy = gap.clone();
        r = VoiceVad.process(gap);
        check("带长停顿正常语音通过", r.reject == VoiceVad.Reject.NONE);
        check("无增益:输出峰值=输入峰值",
                Math.abs(peak(r.samples) - peak(gapCopy)) < 1e-6);
        int mid = (int) (1.4 * SR); // 停顿中段
        check("停顿段未放大", Math.abs(r.samples[mid]) <= Math.abs(gapCopy[mid]) + 1e-6);

        // 9. 只有一下敲击声
        float[] tap = concat(silence(1), speechLike(0.1, 0.8, 200), silence(1));
        r = VoiceVad.process(tap);
        check("孤立短爆发拒绝(" + r.reject + ")", r.reject != VoiceVad.Reject.NONE);

        // 10. 幻听守卫
        VoiceVad.Result bad = new VoiceVad.Result();
        bad.snrDb = 5; bad.speechSec = 2.5; bad.speechRatio = 0.25;
        check("没有x10+低信噪 -> 拦",
                VoiceVad.isHallucination("没有没有没有没有没有没有没有没有没有没有", bad));
        VoiceVad.Result real = new VoiceVad.Result();
        real.snrDb = 22; real.speechSec = 1.6; real.speechRatio = 0.8;
        check("真说没有x4 -> 放行",
                !VoiceVad.isHallucination("没有没有没有没有", real));
        VoiceVad.Result real8 = new VoiceVad.Result();
        real8.snrDb = 20; real8.speechSec = 3.2; real8.speechRatio = 0.85;
        check("真说没有x8慢速高信噪 -> 放行",
                !VoiceVad.isHallucination("没有没有没有没有没有没有没有没有", real8));
        check("正常句 -> 放行",
                !VoiceVad.isHallucination("我今天用自己做的输入法说话识别很准", bad));
        check("短重复 -> 放行", !VoiceVad.isHallucination("好好好", bad));
        VoiceVad.Result fast = new VoiceVad.Result();
        fast.snrDb = 18; fast.speechSec = 0.8; fast.speechRatio = 0.8;
        check("没有x6但语音时长太短 -> 拦",
                VoiceVad.isHallucination("没有没有没有没有没有没有", fast));

        // 11. Silero 段拼接:两段语音+长静音,段间静音被去掉只留垫
        float[] two = concat(silence(0.5), speechLike(1.0, 0.6, 130),
                silence(2.0), speechLike(1.0, 0.6, 130), silence(0.5));
        int s1 = (int) (0.5 * SR), e1 = (int) (1.5 * SR);
        int s2 = (int) (3.5 * SR), e2 = (int) (4.5 * SR);
        r = VoiceVad.fromSegments(two, new int[]{s1, s2}, new int[]{e1, e2});
        check("Silero两段拼接通过", r.reject == VoiceVad.Reject.NONE && r.silero);
        check("拼接去掉长静音(" + r.samples.length / (double) SR + "s)",
                r.samples.length < 3.0 * SR && r.samples.length > 2.0 * SR);
        check("拼接无增益:输出峰值=输入峰值",
                Math.abs(peak(r.samples) - peak(two)) < 1e-6);
        check("拼接语音时长=两段和 " + r.speechSec,
                Math.abs(r.speechSec - 2.0) < 0.01);
        check("拼接信噪比为正 " + r.snrDb, r.snrDb > 0);

        // 12. 强切段相邻(maxSpeechDuration 切的):扩边合并回连续原音频
        float[] cont = concat(silence(0.3), speechLike(2.0, 0.6, 130), silence(0.3));
        int cut = (int) (1.3 * SR);
        r = VoiceVad.fromSegments(cont,
                new int[]{(int) (0.3 * SR), cut},
                new int[]{cut, (int) (2.3 * SR)});
        check("相邻段合并通过", r.reject == VoiceVad.Reject.NONE);
        check("合并后约等于整段+首尾扩边(" + r.samples.length / (double) SR + "s)",
                r.samples.length > 2.3 * SR && r.samples.length < 2.5 * SR);

        // 13. Silero 无段/太短/全零:拒识(调用方退回能量 VAD)
        r = VoiceVad.fromSegments(noise(2, 0.01, true), new int[0], new int[0]);
        check("Silero无段 -> NO_SPEECH", r.reject == VoiceVad.Reject.NO_SPEECH);
        float[] shorty = concat(silence(0.5), speechLike(0.1, 0.6, 130), silence(0.5));
        r = VoiceVad.fromSegments(shorty,
                new int[]{(int) (0.5 * SR)}, new int[]{(int) (0.6 * SR)});
        check("Silero段太短 -> TOO_SHORT", r.reject == VoiceVad.Reject.TOO_SHORT);
        r = VoiceVad.fromSegments(silence(2),
                new int[]{0}, new int[]{SR});
        check("Silero全零 -> MIC_SILENT", r.reject == VoiceVad.Reject.MIC_SILENT);

        // 14. 段下标越界/乱序不崩
        r = VoiceVad.fromSegments(two,
                new int[]{s2, -100, s1}, new int[]{e2 + 999999, 100, e1});
        check("越界乱序段钳制后通过", r.reject == VoiceVad.Reject.NONE);

        System.out.println("VOICEVAD_SELFTEST_OK");
    }
}
