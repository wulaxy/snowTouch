import com.wulaxy.xueqingime.VoiceEarlyRecognizer;
import com.wulaxy.xueqingime.VoiceSegmentCheck;
import com.wulaxy.xueqingime.VoiceSegmenter;
import com.wulaxy.xueqingime.VoiceStitch;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 语音分片与提前结束专项自测(可重复运行,进入 tools/run_selftests.sh)。
 *
 * 真实执行的生产代码:VoiceSegmenter(PCM16 流式切段)、VoiceEarlyRecognizer
 * (排队/后台线程/收尾/取消/等待)、VoiceSegmentCheck(拼接可信性)、
 * VoiceStitch(结果拼接),以及 ImeService.doStopRecording 的接线断言。
 * 模拟部分:ASR 解码器按段索引返回预设文本、VAD 拒识(空串)、慢解码;
 * 本机没有 Android arm64 原生库与下载到手机私有目录的 Paraformer/Silero
 * 模型,故不做真实语言识别,真机验收项见汇报。
 */
public class VoiceSegmentEarlyEndSelfTest {
    static final int SR = 16000;
    static int caseCount = 0;
    static int checkCount = 0;

    interface TailDecoder {
        String decode(float[] samples);
    }

    static void check(String what, boolean ok) {
        check(what, ok, null);
    }

    static void check(String what, boolean ok, String detail) {
        checkCount++;
        System.out.println((ok ? "OK   " : "FAIL ") + what
                + (detail == null ? "" : " [" + detail + "]"));
        if (!ok) throw new AssertionError(what
                + (detail == null ? "" : " [" + detail + "]"));
    }

    static void eq(String what, Object got, Object want) {
        checkCount++;
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got
                + (ok ? "" : " (期望 " + want + ")"));
        if (!ok) throw new AssertionError(what + " got=" + got + " want=" + want);
    }

    static void scenario(String name) {
        caseCount++;
        System.out.println("--- 场景 " + caseCount + ": " + name + " ---");
    }

    /** 合成带音节包络的 PCM16 语音,峰值/基频可调,便于校验段边界采样归属。 */
    static short[] speech(double sec, double peak, double f0) {
        int n = (int) (sec * SR);
        short[] out = new short[n];
        int syll = (int) (0.24 * SR), burst = (int) (0.18 * SR);
        for (int i = 0; i < n; i++) {
            int pos = i % syll;
            if (pos >= burst) continue;
            double env = Math.sin(Math.PI * pos / burst);
            double t = i / (double) SR;
            double v = Math.sin(2 * Math.PI * f0 * t)
                    + 0.6 * Math.sin(2 * Math.PI * f0 * 2 * t)
                    + 0.35 * Math.sin(2 * Math.PI * f0 * 3.7 * t);
            out[i] = (short) (peak * env * v / 2.1 * 32767);
        }
        return out;
    }

    static short[] silence(double sec) {
        return new short[(int) (sec * SR)];
    }

    static short[] concat(short[]... parts) {
        int n = 0;
        for (short[] p : parts) n += p.length;
        short[] out = new short[n];
        int o = 0;
        for (short[] p : parts) {
            System.arraycopy(p, 0, out, o, p.length);
            o += p.length;
        }
        return out;
    }

    static float maxAbs(float[] a) {
        float m = 0;
        for (float v : a) m = Math.max(m, Math.abs(v));
        return m;
    }

    static float peakOf(short[] pcm) {
        float m = 0;
        for (short s : pcm) m = Math.max(m, Math.abs(s) / 32768f);
        return m;
    }

    /** 各段峰值序列:用于判断语音包络覆盖与顺序,峰值不同即代表不同语音块。 */
    static List<Float> segPeaks(List<float[]> segs) {
        List<Float> out = new ArrayList<>();
        for (float[] s : segs) out.add(maxAbs(s));
        return out;
    }

    /** 按 ImeService.doStopRecording(5963-6038) 的判定顺序复刻松手决策,便于自测。 */
    static final class Outcome {
        boolean tailPresent;
        String tailText;
        boolean complete;
        int expected;
        List<String> done;
        boolean stitchOk;
        boolean fallback;
        String output;
        float[] tail;
    }

    static final class Session {
        final VoiceEarlyRecognizer early;
        final TailDecoder tailDecoder;
        final String fullText;
        final String tag;

        Session(String tag, VoiceEarlyRecognizer.Decoder segDecoder,
                TailDecoder tailDecoder, String fullText) {
            this.tag = tag;
            this.early = new VoiceEarlyRecognizer(segDecoder);
            this.tailDecoder = tailDecoder;
            this.fullText = fullText;
            this.early.start();
        }

        void accept(short[] pcm) {
            for (int off = 0; off < pcm.length; off += 800) {
                early.accept(pcm, off, Math.min(800, pcm.length - off));
            }
        }

        Outcome release(long awaitMs) {
            float[] tail = early.finish();
            boolean complete = early.awaitCompleted(awaitMs);
            int expected = early.segmentCount();
            List<String> done = early.results();
            boolean tailPresent = tail != null && tail.length > 0;
            String tailText = "";
            if (tailPresent) {
                try {
                    String t = tailDecoder.decode(tail);
                    if (t != null) tailText = t;
                } catch (Throwable ignored) {
                }
            }
            boolean stitchOk = VoiceSegmentCheck.trustStitch(done, expected,
                    complete, early.isCancelled(), tailPresent, tailText);
            List<String> parts = new ArrayList<>();
            for (String s : done) {
                if (s != null && !s.isEmpty()) parts.add(s);
            }
            if (!tailText.isEmpty()) parts.add(tailText);
            String stitched = stitchOk ? VoiceStitch.join(parts) : "";
            boolean fallback = !stitchOk || stitched.isEmpty();
            Outcome o = new Outcome();
            o.tailPresent = tailPresent;
            o.tailText = tailText;
            o.complete = complete;
            o.expected = expected;
            o.done = done;
            o.stitchOk = stitchOk;
            o.fallback = fallback;
            o.output = fallback ? fullText : stitched;
            o.tail = tail;
            return o;
        }
    }

    public static void main(String[] args) throws Exception {
        // 1. 短句单段 / 快松手:没有完整段,全部语音在末段
        scenario("短句单段/快松手");
        List<Integer> decodedIdx = new ArrayList<>();
        short[] quick = concat(silence(0.1), speech(0.45, 0.6, 130));
        Session s1 = new Session("quick", (samples, idx) -> {
            decodedIdx.add(idx);
            return "段" + idx;
        }, samples -> "好的", "好的");
        s1.accept(quick);
        Outcome o1 = s1.release(3000);
        eq("短句无排队完整段", o1.expected, 0);
        eq("短句后台无解码", decodedIdx, new ArrayList<>());
        check("短句末段存在且覆盖全部语音", o1.tailPresent
                && maxAbs(o1.tail) >= peakOf(speech(0.45, 0.6, 130)) * 0.5f);
        check("短句单段可信拼接", o1.stitchOk && !o1.fallback);
        eq("快松手不丢尾字", o1.output, "好的");

        // 2. 长句多段:边界不丢字、不重叠、顺序正确
        scenario("长句多段/段边界采样不丢不重");
        short[] b1 = speech(0.9, 0.60, 130);
        short[] b2 = speech(0.9, 0.45, 160);
        short[] b3 = speech(0.7, 0.30, 190);
        short[] longPcm = concat(silence(0.2), b1, silence(1.0),
                b2, silence(1.0), b3, silence(0.1));
        List<Integer> longIdx = new ArrayList<>();
        final String[] cn = {"第一段", "第二段", "第三段", "第四段"};
        Session s2 = new Session("long", (samples, idx) -> {
            longIdx.add(idx);
            return cn[idx];
        }, samples -> "第三段", "第一段第二段第三段");
        s2.accept(longPcm);
        Outcome o2 = s2.release(3000);
        eq("三段语音切出两段完整段", o2.expected, 2);
        eq("后台按序解码", longIdx, Arrays.asList(0, 1));
        eq("后台结果按序", o2.done, Arrays.asList("第一段", "第二段"));
        check("末段存在", o2.tailPresent);
        List<float[]> allSegs = new ArrayList<>();
        List<float[]> emitted = new ArrayList<>();
        // 重新用 VoiceSegmenter 逐段取原始音频做采样级覆盖校验
        VoiceSegmenter probe = new VoiceSegmenter();
        for (int off = 0; off < longPcm.length; off += 800) {
            emitted.addAll(probe.accept(longPcm, off, Math.min(800, longPcm.length - off)));
        }
        float[] probeTail = probe.finish();
        allSegs.addAll(emitted);
        allSegs.add(probeTail);
        eq("采样级段数与会话一致", allSegs.size(), o2.expected + 1);
        int totalSamples = 0;
        for (float[] seg : allSegs) totalSamples += seg.length;
        check("分段总采样不超过原录音(无重复段)",
                totalSamples <= longPcm.length,
                "total=" + totalSamples + " pcm=" + longPcm.length);
        List<Float> peaks = segPeaks(allSegs);
        check("三段语音各被唯一段覆盖(无丢字)",
                peaks.size() == 3
                        && peaks.get(0) >= peakOf(b1) * 0.5f
                        && peaks.get(1) >= peakOf(b2) * 0.5f
                        && peaks.get(2) >= peakOf(b3) * 0.5f,
                "peaks=" + peaks);
        check("峰值递减说明段顺序与说话顺序一致",
                peaks.get(0) > peaks.get(1) && peaks.get(1) > peaks.get(2));
        check("长句多段拼接可信且非兜底", o2.stitchOk && !o2.fallback);
        eq("长句多段输出", o2.output, "第一段第二段第三段");

        // 3. 拼接/标点:不丢字、边界重复词不删、标点不重复不缺失
        scenario("拼接与标点");
        eq("中文两段不插空格",
                VoiceStitch.join(Arrays.asList("今天天气", "很好")), "今天天气很好");
        eq("中文标点后直接接",
                VoiceStitch.join(Arrays.asList("你好，", "世界")), "你好，世界");
        eq("句尾句号不丢",
                VoiceStitch.join(Arrays.asList("好的。", "走吧")), "好的。走吧");
        eq("英文词间补空格",
                VoiceStitch.join(Arrays.asList("hello", "world")), "hello world");
        eq("英文标点后补空格",
                VoiceStitch.join(Arrays.asList("Hi.", "Bye")), "Hi. Bye");
        eq("中英交界不硬插空格",
                VoiceStitch.join(Arrays.asList("用", "snowTouch")), "用snowTouch");
        eq("边界重复词保留不截断",
                VoiceStitch.join(Arrays.asList("今天天气", "天气很好")), "今天天气天气很好");
        eq("三字重复保留不截断",
                VoiceStitch.join(Arrays.asList("今天天气很好", "天气很好啊")),
                "今天天气很好天气很好啊");
        eq("叠词不误合并",
                VoiceStitch.join(Arrays.asList("哈哈", "哈哈")), "哈哈哈哈");
        eq("单字重复不误合并",
                VoiceStitch.join(Arrays.asList("我", "我")), "我我");
        eq("空段跳过",
                VoiceStitch.join(Arrays.asList("第一段", "", null, "第二段")),
                "第一段第二段");
        eq("段尾段首中文逗号重复去重",
                VoiceStitch.join(Arrays.asList("你好，", "，世界")), "你好，世界");
        eq("段尾段首全角顿号重复去重",
                VoiceStitch.join(Arrays.asList("苹果、", "、香蕉")), "苹果、香蕉");
        eq("英文逗号重复去重并补空格",
                VoiceStitch.join(Arrays.asList("Hi,", ",Bye")), "Hi, Bye");
        eq("中文逗号与英文逗号重复去重",
                VoiceStitch.join(Arrays.asList("你好，", ",世界")), "你好，世界");
        eq("顺序敏感(乱序输入不被偷偷重排)",
                VoiceStitch.join(Arrays.asList("第二段", "第一段")), "第二段第一段");

        // 4. 中间段为空(VAD 拒识/解码空串):必须整段兜底,不接受半截
        scenario("中间段为空/VAD 拒识");
        short[] threePcm = concat(silence(0.2), speech(0.9, 0.6, 130),
                silence(1.0), speech(0.9, 0.6, 130), silence(1.0),
                speech(0.7, 0.6, 130), silence(0.1));
        Session s4 = new Session("empty-mid",
                (samples, idx) -> idx == 1 ? "" : "段" + idx,
                samples -> "末段", "整句第一段第二段第三段");
        s4.accept(threePcm);
        Outcome o4 = s4.release(3000);
        eq("结果段数与排队段数一致(空段占位不静默丢)", o4.done.size(), o4.expected);
        eq("空段被计数", s4.early.emptyCount(), 1);
        check("中间段为空必须整段兜底", !o4.stitchOk && o4.fallback);
        eq("兜底输出完整句而非半截", o4.output, "整句第一段第二段第三段");

        // 解码抛异常等同空串,同样兜底
        Session s4b = new Session("throw-mid", (samples, idx) -> {
            if (idx == 1) throw new IllegalStateException("decode failed");
            return "段" + idx;
        }, samples -> "末段", "整句第一段第二段第三段");
        s4b.accept(threePcm);
        Outcome o4b = s4b.release(3000);
        eq("解码异常段数仍对齐", o4b.done.size(), o4b.expected);
        eq("解码异常计为空段", s4b.early.emptyCount(), 1);
        check("解码异常必须整段兜底", !o4b.stitchOk && o4b.fallback);
        eq("解码异常兜底输出", o4b.output, "整句第一段第二段第三段");

        // 5. 段乱序到达:不同段解码耗时不同,结果顺序仍必须按录音顺序
        scenario("段乱序到达/解码耗时不一");
        List<Integer> arriveIdx = new ArrayList<>();
        Session s5 = new Session("out-of-order", (samples, idx) -> {
            arriveIdx.add(idx);
            try {
                Thread.sleep(idx == 0 ? 180 : idx == 1 ? 5 : 60);
            } catch (InterruptedException ignored) {
            }
            return "段" + idx;
        }, samples -> "段2", "段0段1段2");
        s5.accept(threePcm);
        Outcome o5 = s5.release(3000);
        eq("排队段数", o5.expected, 2);
        eq("后台解码按排队顺序发起", arriveIdx, Arrays.asList(0, 1));
        eq("乱序耗时下结果仍按录音顺序", o5.done,
                Arrays.asList("段0", "段1"));
        check("乱序耗时下拼接可信", o5.stitchOk && !o5.fallback);
        eq("乱序耗时输出", o5.output, "段0段1段2");

        // 6. 尾段未完成时松手:后台仍在解码,不能把半截拼接/上屏
        scenario("尾段未完成松手/等待超时");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Session s6 = new Session("slow", (samples, idx) -> {
            started.countDown();
            try {
                release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
            return "段" + idx;
        }, samples -> "末段", "整句第一段第二段末段");
        s6.accept(threePcm);
        check("后台解码已开始", started.await(2, TimeUnit.SECONDS));
        Outcome o6 = s6.release(50);
        check("短等待判定超时", !o6.complete);
        check("超时不接受半截拼接", !o6.stitchOk && o6.fallback);
        eq("超时输出整段兜底结果", o6.output, "整句第一段第二段末段");
        release.countDown();
        check("释放后后台能正常收尾", s6.early.awaitCompleted(3000));
        eq("收尾后段数结果数一致", s6.early.results().size(), o6.expected);
        check("即便此刻结果已齐,超时标志仍禁止拼接", !VoiceSegmentCheck.trustStitch(
                s6.early.results(), o6.expected, false, false,
                o6.tailPresent, o6.tailText));

        // 7. 说到一半松手:正在说的尾字必须落在末段里
        scenario("说到一半松手/尾段完整收尾");
        short[] ongoing = concat(silence(0.2), b1, silence(1.0), b2,
                silence(1.0), speech(0.35, 0.5, 180));
        Session s7 = new Session("mid-speech",
                (samples, idx) -> idx == 0 ? "第一段" : "第二段",
                samples -> "第三段最后几个字", "第一段第二段第三段最后几个字");
        s7.accept(ongoing);
        Outcome o7 = s7.release(3000);
        eq("前两段已切出", o7.expected, 2);
        check("尾段覆盖正在说的一截(未丢尾字)", o7.tailPresent
                && maxAbs(o7.tail) >= peakOf(speech(0.35, 0.5, 180)) * 0.5f);
        check("说到一半松手拼接可信", o7.stitchOk && !o7.fallback);
        eq("说到一半松手输出含尾字", o7.output, "第一段第二段第三段最后几个字");

        // 8. 末段被 VAD 拒识:不能只上屏前半段
        scenario("末段 VAD 拒识/空尾段");
        Session s8 = new Session("tail-reject", (samples, idx) -> "段" + idx,
                samples -> "", "整句第一段第二段末段");
        s8.accept(threePcm);
        Outcome o8 = s8.release(3000);
        check("末段为空不接受半截", !o8.stitchOk && o8.fallback);
        eq("末段拒识走整段兜底", o8.output, "整句第一段第二段末段");

        // 9. 取消:丢弃全部后台结果
        scenario("取消录音");
        CountDownLatch cancelStarted = new CountDownLatch(1);
        CountDownLatch cancelRelease = new CountDownLatch(1);
        Session s9 = new Session("cancel", (samples, idx) -> {
            cancelStarted.countDown();
            try {
                cancelRelease.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
            return "不该上屏";
        }, samples -> "不该上屏", "不该上屏");
        s9.accept(threePcm);
        check("取消前解码已开始", cancelStarted.await(2, TimeUnit.SECONDS));
        s9.early.cancel();
        cancelRelease.countDown();
        Outcome o9 = s9.release(2000);
        check("取消后结果为空", s9.early.results().isEmpty()
                && s9.early.isCancelled());
        check("取消后禁止拼接", !o9.stitchOk && o9.fallback);

        // 10. ImeService 接线核对:测试的决策顺序与线上一致
        scenario("ImeService 接线核对");
        String ime = new String(Files.readAllBytes(
                Paths.get("src/com/wulaxy/xueqingime/ImeService.java")),
                StandardCharsets.UTF_8);
        check("录音中喂入流式切段", ime.contains("earlyRef.accept(buf, 0, n)"));
        check("松手先收尾再等后台", ime.contains("tail = earlySession.finish()")
                && ime.contains("earlySession.awaitCompleted(EARLY_AWAIT_MS)"));
        check("等待上限 60 秒而非 4 秒截断",
                ime.contains("EARLY_AWAIT_MS = 60000L")
                        && !ime.contains("awaitCompleted(4000)"));
        check("段数/空段/末段可信校验", ime.contains("VoiceSegmentCheck.trustStitch")
                && ime.contains("earlySession.segmentCount()")
                && ime.contains("tailPresent, tailText"));
        check("不可信或空结果走整段兜底(未裁剪原音频)",
                ime.contains("!stitchOk || raw.isEmpty()")
                        && ime.contains("raw = voice.transcribe(samples, samples,"));
        check("短句整句不分段拼接",
                ime.contains("VoiceSegmentCheck.isShortUtterance(samples.length)")
                        && ime.contains("短句整句 samples="));
        check("松手多录 450ms 收字尾", ime.contains("tailCapture")
                && ime.contains("}, 450);"));
        check("日志不含识别文本内容",
                !ime.contains("\"识别完成 \" + raw")
                        && !ime.contains("text=\" + text"));

        System.out.println("VoiceSegmentEarlyEndSelfTest OK: 场景 " + caseCount
                + ", 断言 " + checkCount);
    }
}
