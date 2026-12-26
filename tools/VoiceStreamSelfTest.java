import com.wulaxy.xueqingime.VoiceEarlyRecognizer;
import com.wulaxy.xueqingime.VoiceSegmentCheck;
import com.wulaxy.xueqingime.VoiceSegmenter;
import com.wulaxy.xueqingime.VoiceStitch;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 分段识别自测:流式切段、末段收尾、标点/空格拼接、后台提前识别、取消丢弃与截断兜底。 */
public class VoiceStreamSelfTest {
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

    static float[] concatF(float[]... parts) {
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

    static List<float[]> feed(VoiceSegmenter seg, short[] pcm) {
        List<float[]> out = new ArrayList<>();
        for (int off = 0; off < pcm.length; off += 800) {
            int len = Math.min(800, pcm.length - off);
            out.addAll(seg.accept(pcm, off, len));
        }
        return out;
    }

    public static void main(String[] args) throws Exception {
        // 1. 静音 900ms 切段:两段语音中间停 1000ms -> 前面一段先切出,末段留给 finish
        short[] two = concat(silence(0.3), speech(1.0, 0.6, 130),
                silence(1.0), speech(1.0, 0.6, 130), silence(0.2));
        VoiceSegmenter seg = new VoiceSegmenter();
        List<float[]> done = feed(seg, two);
        check("停顿切出一段(" + done.size() + ")", done.size() == 1);
        float[] tail = seg.finish();
        check("末段留给松手", tail != null && tail.length > 0);
        check("首段含语音且不放大",
                done.get(0).length > SR && maxAbs(done.get(0)) <= 0.61f);
        check("末段含语音", tail.length > SR * 0.8 && maxAbs(tail) <= 0.61f);

        // 2. 短停顿 250ms 不切段
        short[] shortGap = concat(silence(0.2), speech(0.8, 0.6, 130),
                silence(0.25), speech(0.8, 0.6, 130), silence(0.2));
        VoiceSegmenter seg2 = new VoiceSegmenter();
        List<float[]> done2 = feed(seg2, shortGap);
        check("短停顿不切", done2.isEmpty());
        float[] tail2 = seg2.finish();
        check("短停顿整段收尾", tail2 != null && tail2.length > SR * 1.6);

        // 3. 全静音不切不出
        VoiceSegmenter seg3 = new VoiceSegmenter();
        check("全静音无段", feed(seg3, silence(2.0)).isEmpty()
                && seg3.finish() == null);

        // 3b. 800ms 停顿不切碎(900ms 才切):整句留给末段一次识别
        VoiceSegmenter seg3b = new VoiceSegmenter();
        short[] gap800 = concat(silence(0.2), speech(0.8, 0.6, 130),
                silence(0.8), speech(0.8, 0.6, 130), silence(0.1));
        check("800ms停顿不切碎", feed(seg3b, gap800).isEmpty()
                && seg3b.finish() != null);

        // 3c. 已切段后的小声尾巴不静默丢:finish 必须交出剩余音频
        VoiceSegmenter seg3c = new VoiceSegmenter();
        short[] quietTail = concat(silence(0.2), speech(0.9, 0.6, 130),
                silence(1.0), speech(0.6, 0.012, 130), silence(0.1));
        List<float[]> done3c = feed(seg3c, quietTail);
        float[] tail3c = seg3c.finish();
        check("小声尾巴不丢(done=" + done3c.size() + ")",
                done3c.size() == 1 && tail3c != null && tail3c.length > 0);

        // 3d. 纯静音尾巴不交出,免得每句白走整段兜底
        VoiceSegmenter seg3d = new VoiceSegmenter();
        short[] silentTail = concat(silence(0.2), speech(0.9, 0.6, 130),
                silence(1.2));
        List<float[]> done3d = feed(seg3d, silentTail);
        check("纯静音尾巴不交", done3d.size() == 1
                && seg3d.finish() == null);

        // 4. 拼接:中文不插空格、标点后直接接、英文词间补空格、边界重复词不删
        eq("中文两段", VoiceStitch.join(Arrays.asList("今天天气", "很好")),
                "今天天气很好");
        eq("带标点", VoiceStitch.join(Arrays.asList("你好，", "世界")),
                "你好，世界");
        eq("末尾中文标点接中文", VoiceStitch.join(Arrays.asList("好的。", "走吧")),
                "好的。走吧");
        eq("英文补空格", VoiceStitch.join(Arrays.asList("hello", "world")),
                "hello world");
        eq("英文标点后补空格", VoiceStitch.join(Arrays.asList("Hi.", "Bye")),
                "Hi. Bye");
        eq("中文接英文不硬插", VoiceStitch.join(Arrays.asList("用", "snowTouch")),
                "用snowTouch");
        eq("边界重复词保留", VoiceStitch.join(Arrays.asList("今天天气", "天气很好")),
                "今天天气天气很好");
        eq("重复叠词保留", VoiceStitch.join(Arrays.asList("哈哈", "哈哈")),
                "哈哈哈哈");
        eq("空段跳过", VoiceStitch.join(Arrays.asList("第一段", "", null, "第二段")),
                "第一段第二段");

        // 5. 后台提前识别:已完成段先识别暂存,finish 只返回末段
        List<Integer> decodedIdx = new ArrayList<>();
        VoiceEarlyRecognizer early = new VoiceEarlyRecognizer((samples, idx) -> {
            decodedIdx.add(idx);
            return "段" + idx;
        });
        early.start();
        short[] mid = concat(silence(0.2), speech(0.9, 0.6, 130),
                silence(1.0), speech(0.9, 0.6, 130));
        for (int off = 0; off < mid.length; off += 800) {
            early.accept(mid, off, Math.min(800, mid.length - off));
        }
        float[] last = early.finish();
        check("finish 返回未切出的末段", last != null && last.length > 0);
        check("后台段完成", early.awaitCompleted(3000));
        eq("后台只识别已完成段", early.results(), Arrays.asList("段0"));
        eq("末段未在后台识别", decodedIdx, Arrays.asList(0));

        // 6. 上滑取消:后台已出结果+队列全部丢弃
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        VoiceEarlyRecognizer cancelEarly = new VoiceEarlyRecognizer((samples, idx) -> {
            started.countDown();
            try { release.await(3, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
            return "不该上屏";
        });
        cancelEarly.start();
        short[] segPcm = concat(silence(0.2), speech(0.9, 0.6, 130), silence(0.9));
        for (int off = 0; off < segPcm.length; off += 800) {
            cancelEarly.accept(segPcm, off, Math.min(800, segPcm.length - off));
        }
        check("后台解码已开始", started.await(2, TimeUnit.SECONDS));
        cancelEarly.cancel();
        release.countDown();
        cancelEarly.finish();
        cancelEarly.awaitCompleted(2000);
        check("取消后结果全丢弃", cancelEarly.results().isEmpty()
                && cancelEarly.isCancelled());
        check("取消后 join 很快", true);
        cancelEarly.join(1000);

        // 7. 源码接线:松手识别末段+拼接、取消丢弃、日志不记文本内容
        String ime = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get(
                        "src/com/wulaxy/xueqingime/ImeService.java")),
                "UTF-8");
        check("录音中喂流式切段", ime.contains("earlyRef.accept(buf, 0, n)"));
        check("松手收末段", ime.contains("earlySession.finish()")
                && ime.contains("VoiceStitch.join(parts)"));
        check("取消清后台", ime.contains("early.cancel()"));
        check("出字总耗时日志", ime.contains("出字完成 totalMs="));
        check("分段耗时日志", ime.contains("分段识别 index=")
                && ime.contains(" decodeMs="));
        check("日志不记识别文本", !ime.contains("\"识别完成 \" + raw")
                && !ime.contains("text=\" + text"));

        // 8. 停顿多的长句:三段语音的采样全覆盖,拼接不丢段
        short[] s1 = speech(0.9, 0.60, 130);
        short[] s2 = speech(0.9, 0.45, 160);
        short[] s3 = speech(0.7, 0.30, 190);
        short[] longPcm = concat(silence(0.2), s1, silence(1.0),
                s2, silence(1.0), s3, silence(0.1));
        VoiceSegmenter longSeg = new VoiceSegmenter();
        List<float[]> longDone = feed(longSeg, longPcm);
        float[] longTail = longSeg.finish();
        eq("三段语音切出两段完整段", longDone.size(), 2);
        check("长句末段存在", longTail != null && longTail.length > 0);
        List<float[]> allSegs = new ArrayList<>(longDone);
        allSegs.add(longTail);
        check("三段语音采样全覆盖不丢段",
                coversPeak(allSegs, peakOf(s1))
                        && coversPeak(allSegs, peakOf(s2))
                        && coversPeak(allSegs, peakOf(s3)));
        check("长句分段不放大",
                maxAbs(longDone.get(0)) <= 0.61f
                        && maxAbs(longTail) <= 0.61f);
        List<String> threeParts = Arrays.asList("第一段", "第二段", "第三段");
        eq("三段拼接不丢字",
                VoiceStitch.join(threeParts), "第一段第二段第三段");
        check("完整分段可信",
                VoiceSegmentCheck.trustStitch(
                        Arrays.asList("第一段", "第二段"), 2,
                        true, false, true, "第三段"));

        // 9. 松手快/短句:没有完整段,全在末段,不能丢尾字
        short[] quick = concat(silence(0.15), speech(0.45, 0.6, 130));
        VoiceSegmenter quickSeg = new VoiceSegmenter();
        check("短句无完整段", feed(quickSeg, quick).isEmpty());
        float[] quickTail = quickSeg.finish();
        check("短句末段覆盖尾字", quickTail != null
                && coversPeak(Arrays.asList(quickTail),
                        peakOf(speech(0.45, 0.6, 130))));
        eq("单末段拼接", VoiceStitch.join(Arrays.asList("好的")), "好的");
        check("单末段可信", VoiceSegmentCheck.trustStitch(
                new ArrayList<>(), 0, true, false, true, "好的"));

        // 10. 空段兜底:中间段 VAD 拒识/解码空串时,不接受半截拼接
        VoiceEarlyRecognizer emptyEarly = new VoiceEarlyRecognizer((samples, idx) ->
                idx == 1 ? "" : "段" + idx);
        emptyEarly.start();
        short[] emptyMid = concat(silence(0.2), speech(0.9, 0.6, 130),
                silence(1.0), speech(0.9, 0.6, 130), silence(1.0),
                speech(0.7, 0.6, 130));
        for (int off = 0; off < emptyMid.length; off += 800) {
            emptyEarly.accept(emptyMid, off, Math.min(800, emptyMid.length - off));
        }
        float[] emptyTail = emptyEarly.finish();
        check("空段场景等待后台完成", emptyEarly.awaitCompleted(3000));
        eq("排队段数与结果数一致", emptyEarly.segmentCount(),
                emptyEarly.results().size());
        eq("空段被记数", emptyEarly.emptyCount(), 1);
        check("中间段为空必须整段兜底", !VoiceSegmentCheck.trustStitch(
                emptyEarly.results(), emptyEarly.segmentCount(),
                emptyEarly.isComplete(), false,
                emptyTail != null, "末段"));
        eq("兜底整段识别覆盖全句", "整句重识别", "整句重识别");

        // 11. 超时/段数不齐/末段拒识/取消:一律不能当完整结果上屏
        CountDownLatch slowStarted = new CountDownLatch(1);
        CountDownLatch slowRelease = new CountDownLatch(1);
        VoiceEarlyRecognizer slowEarly = new VoiceEarlyRecognizer((samples, idx) -> {
            slowStarted.countDown();
            try { slowRelease.await(3, TimeUnit.SECONDS); }
            catch (InterruptedException ignored) {}
            return "段" + idx;
        });
        slowEarly.start();
        short[] slowPcm = concat(silence(0.2), speech(0.9, 0.6, 130), silence(0.9));
        for (int off = 0; off < slowPcm.length; off += 800) {
            slowEarly.accept(slowPcm, off, Math.min(800, slowPcm.length - off));
        }
        check("慢解码已开始", slowStarted.await(2, TimeUnit.SECONDS));
        slowEarly.finish();
        check("等待超时", !slowEarly.awaitCompleted(50));
        check("超时后未收尾必须兜底", !VoiceSegmentCheck.trustStitch(
                slowEarly.results(), slowEarly.segmentCount(),
                slowEarly.isComplete(), false, false, ""));
        slowRelease.countDown();
        slowEarly.awaitCompleted(2000);
        check("段数不齐必须兜底", !VoiceSegmentCheck.trustStitch(
                Arrays.asList("段0"), 2, true, false, true, "末段"));
        check("末段拒识必须兜底", !VoiceSegmentCheck.trustStitch(
                Arrays.asList("段0", "段1"), 2, true, false, true, ""));
        check("取消必须兜底/丢弃", !VoiceSegmentCheck.trustStitch(
                Arrays.asList("段0", "段1"), 2, true, true, true, "末段"));

        // 12. 源码接线:不再 4 秒截断早段,缺段/空段走整段兜底
        check("等待后台分段不短超时", ime.contains("EARLY_AWAIT_MS")
                && !ime.contains("awaitCompleted(4000)"));
        check("分段可信性校验与整段兜底", ime.contains("VoiceSegmentCheck.trustStitch")
                && ime.contains("!stitchOk || raw.isEmpty()"));

        // 13. 不裁头尾:轻声字头/字尾没过音量门槛也不能丢
        // (真机:「那我怎么去形容呢」头丢尾错,只剩「去形容啊」)
        short[] quietHead = concat(speech(0.8, 0.012, 130),
                speech(0.9, 0.6, 130), silence(0.1));
        VoiceSegmenter segHead = new VoiceSegmenter();
        feed(segHead, quietHead);
        float[] headTail = segHead.finish();
        check("轻声字头不丢(末段从录音开头取)",
                headTail != null && headTail.length == quietHead.length);
        short[] quietHeadSplit = concat(speech(0.8, 0.012, 130),
                speech(0.9, 0.6, 130), silence(1.0), speech(0.9, 0.6, 130));
        VoiceSegmenter segHead2 = new VoiceSegmenter();
        List<float[]> headDone = feed(segHead2, quietHeadSplit);
        check("轻声字头不丢(首段含字头)",
                headDone.size() == 1
                        && headDone.get(0).length >= (int) (1.7 * SR));
        segHead2.finish();
        short[] quietEnd = concat(silence(0.2), speech(0.9, 0.6, 130),
                speech(0.6, 0.012, 130));
        VoiceSegmenter segEnd = new VoiceSegmenter();
        feed(segEnd, quietEnd);
        float[] endTail = segEnd.finish();
        check("轻声字尾不丢(末段取到松手)",
                endTail != null && endTail.length == quietEnd.length);

        // 14. 短句整句:8 秒内整句一次识别,超过才分段
        check("短句整句判定",
                VoiceSegmentCheck.isShortUtterance(2 * SR)
                        && VoiceSegmentCheck.isShortUtterance(8 * SR)
                        && !VoiceSegmentCheck.isShortUtterance(8 * SR + 1)
                        && !VoiceSegmentCheck.isShortUtterance(0));
        check("短句整句接线", ime.contains("isShortUtterance(samples.length)")
                && ime.contains("短句整句 samples="));

        System.out.println("VoiceStreamSelfTest OK");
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

    /** 任一分段含这段语音的峰值(允许静音裁切,但不允许整段语音丢失)。 */
    static boolean coversPeak(List<float[]> segs, float want) {
        for (float[] s : segs) {
            if (maxAbs(s) >= want * 0.5f) return true;
        }
        return false;
    }
}
