import com.wulaxy.xueqingime.VoicePreviewPlan;
import com.wulaxy.xueqingime.VoicePreviewSession;
import com.wulaxy.xueqingime.VoicePreviewText;
import com.wulaxy.xueqingime.VoiceSessionGate;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** 0.0.78 语音预览:窗口推进、稳定前缀、过期过滤、会话隔离、对齐拼接、源码接线。 */
public class VoicePreviewSelfTest {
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
        // 1. 窗口推进:8 秒内不启动,超过 8 秒取最后 8 秒,每 2 秒推进
        VoicePreviewPlan plan = new VoicePreviewPlan();
        check("8 秒整不启动预览", plan.poll(8 * SR) == null);
        check("8 秒内不启动预览", plan.poll(5 * SR) == null);
        int t1 = 8 * SR + 800;
        VoicePreviewPlan.Window w1 = plan.poll(t1);
        check("超过 8 秒出首个窗口", w1 != null);
        eq("首窗结束=当前采样", w1.endSample, t1);
        eq("首窗起点=结尾-8秒", w1.startSample, t1 - 8 * SR);
        eq("首窗长 8 秒", w1.length(), 8 * SR);
        int due1 = plan.nextDueSample();
        eq("下一次推进 2 秒后", due1, t1 + 2 * SR);
        check("未到推进点不出窗", plan.poll(t1 + SR) == null);
        VoicePreviewPlan.Window w2 = plan.poll(due1);
        check("到推进点出新窗口", w2 != null);
        eq("第二窗结束=当前采样", w2.endSample, due1);
        eq("第二窗起点=结尾-8秒", w2.startSample, due1 - 8 * SR);
        check("相邻窗口音频重叠至少 1.5 秒",
                w1.endSample - w2.startSample >= (int) (1.5 * SR));
        check("窗口区间在参数档内",
                VoicePreviewPlan.WINDOW_MS >= 6000
                        && VoicePreviewPlan.WINDOW_MS <= 10000
                        && VoicePreviewPlan.STEP_MS >= 1500
                        && VoicePreviewPlan.STEP_MS <= 2500
                        && VoicePreviewPlan.ALIGN_OVERLAP_MS >= 1000
                        && VoicePreviewPlan.ALIGN_OVERLAP_MS <= 1500);
        plan.reset();
        check("reset 后可重新启动",
                plan.poll(8 * SR) == null && plan.poll(9 * SR) != null);

        // 2. 对齐拼接与稳定前缀
        eq("空累计取当前窗", VoicePreviewText.alignExtend("", "你好"), "你好");
        eq("当前窗为空保留累计", VoicePreviewText.alignExtend("你好", ""), "你好");
        eq("完整包含直接取新",
                VoicePreviewText.alignExtend("今天天气", "今天天气很好"),
                "今天天气很好");
        eq("按后缀=前缀重叠加长",
                VoicePreviewText.alignExtend("今天天气很好", "天气很好我们走吧"),
                "今天天气很好我们走吧");
        eq("英文词重叠对齐",
                VoicePreviewText.alignExtend("hello world", "world peace"),
                "hello world peace");
        eq("对不上重叠不硬拼",
                VoicePreviewText.alignExtend("今天天气很好", "完全不同的内容"),
                "完全不同的内容");
        eq("首次预览稳定前缀为 0",
                VoicePreviewText.stablePrefixLen("", "你好世界"), 0);
        eq("新预览延长旧前缀时旧文全稳定",
                VoicePreviewText.stablePrefixLen("今天天气", "今天天气很好"), 4);
        eq("结尾改写只保留公共前缀稳定",
                VoicePreviewText.stablePrefixLen("今天天气很好", "今天天气不错"), 4);
        eq("完全相同整段稳定",
                VoicePreviewText.stablePrefixLen("你好", "你好"), 2);
        VoicePreviewText.Display clipped = VoicePreviewText.display(
                "0123456789", 9, 5);
        eq("过长显示保留尾部", clipped.text, "…56789");
        eq("裁剪后稳定前缀左移", clipped.stableLen, 5);
        VoicePreviewText.Display shortLine = VoicePreviewText.display(
                "你好世界", 2, 10);
        eq("不长不裁剪原文", shortLine.text, "你好世界");
        eq("不长不裁剪稳定长度", shortLine.stableLen, 2);

        // 3. 会话隔离/过期过滤/输入环境
        VoiceSessionGate gate = new VoiceSessionGate();
        long s1 = gate.begin();
        eq("首会话 id=1", s1, 1L);
        check("新会话有效", gate.isCurrent(s1));
        long seq1 = gate.schedule(s1);
        long seq2 = gate.schedule(s1);
        eq("seq 递增", seq1, 1L);
        eq("seq 递增 2", seq2, 2L);
        check("被新窗口顶掉的旧结果丢弃", !gate.accept(s1, seq1));
        check("最新窗口结果通过", gate.accept(s1, seq2));
        check("同 seq 重复结果丢弃", !gate.accept(s1, seq2));
        gate.cancel(s1);
        check("取消后会话失效", !gate.isCurrent(s1) && gate.isCancelled(s1));
        check("取消后不再排任务", gate.schedule(s1) == -1);
        long s2 = gate.begin();
        eq("新录音开启新会话 id=2", s2, 2L);
        check("旧会话永不生效", !gate.isCurrent(s1));
        long seq3 = gate.schedule(s2);
        check("旧会话结果不写新会话", !gate.accept(s1, seq3));
        check("新会话最新结果通过", gate.accept(s2, seq3));
        check("输入环境相同可上屏",
                VoiceSessionGate.sameEnvironment("com.a", "com.a", true));
        check("包名变了丢弃",
                !VoiceSessionGate.sameEnvironment("com.a", "com.b", true));
        check("输入连接变了丢弃",
                !VoiceSessionGate.sameEnvironment("com.a", "com.a", false));

        // 4. 运行时预览会话:单任务串行、最新窗口覆盖、过期丢弃、按重叠对齐
        CountDownLatch started1 = new CountDownLatch(1);
        CountDownLatch release1 = new CountDownLatch(1);
        CountDownLatch got1 = new CountDownLatch(1);
        CountDownLatch got2 = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        List<String> texts = Collections.synchronizedList(new ArrayList<>());
        List<Integer> stables = Collections.synchronizedList(new ArrayList<>());
        VoicePreviewSession.Listener listener = (fullText, stableLen) -> {
            texts.add(fullText);
            stables.add(stableLen);
            if (texts.size() == 1) got1.countDown();
            if (texts.size() == 2) got2.countDown();
        };
        VoicePreviewSession.Source source = new VoicePreviewSession.Source() {
            @Override
            public float[] copyWindow(int startSample, int endSample) {
                return new float[Math.max(0, endSample - startSample)];
            }

            @Override
            public String decode(float[] samples, long sequence) {
                int call = calls.incrementAndGet();
                if (call == 1) {
                    started1.countDown();
                    try {
                        release1.await(3, TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) {
                    }
                    return "不该显示的过期窗口";
                }
                if (call == 2) return "你好世界";
                return "世界和平";
            }
        };
        VoicePreviewSession session = new VoicePreviewSession(7, source, listener);
        session.start();
        int total1 = 8 * SR + 800;
        session.onPcmAppended(total1);
        check("首个预览窗口已开始解码", started1.await(2, TimeUnit.SECONDS));
        int total2 = total1 + 2 * SR;
        session.onPcmAppended(total2); // seq2 覆盖排队,不并行
        check("解码中不并行出第二结果", texts.isEmpty());
        release1.countDown();
        check("过期窗口被丢弃且新窗口对齐出结果",
                got1.await(3, TimeUnit.SECONDS));
        eq("首次可接受预览=最新窗口", texts.get(0), "你好世界");
        eq("首次预览全部为不稳定尾部", stables.get(0), 0);
        int total3 = total2 + 2 * SR;
        session.onPcmAppended(total3);
        check("下一窗口按重叠拼接", got2.await(3, TimeUnit.SECONDS));
        eq("累计预览按重叠后缀/前缀对齐", texts.get(1), "你好世界和平");
        eq("旧前缀变稳定前缀", stables.get(1), 4);
        eq("取消返回预览兜底文本",
                session.cancelAndSnapshot(), "你好世界和平");
        check("取消后不再出预览", !session.currentText().isEmpty());

        // 取消时正在解码的结果绝不再回调
        CountDownLatch cancelStarted = new CountDownLatch(1);
        CountDownLatch cancelRelease = new CountDownLatch(1);
        CountDownLatch decodeReturned = new CountDownLatch(1);
        AtomicInteger delivered = new AtomicInteger();
        VoicePreviewSession cancelSession = new VoicePreviewSession(8,
                new VoicePreviewSession.Source() {
                    @Override
                    public float[] copyWindow(int startSample, int endSample) {
                        return new float[Math.max(0, endSample - startSample)];
                    }

                    @Override
                    public String decode(float[] samples, long sequence) {
                        cancelStarted.countDown();
                        try {
                            cancelRelease.await(3, TimeUnit.SECONDS);
                        } catch (InterruptedException ignored) {
                        }
                        decodeReturned.countDown();
                        return "取消后不回显";
                    }
                }, (fullText, stableLen) -> delivered.incrementAndGet());
        cancelSession.start();
        cancelSession.onPcmAppended(8 * SR + 1600);
        check("取消场景解码已开始",
                cancelStarted.await(2, TimeUnit.SECONDS));
        eq("取消前无预览文本", cancelSession.cancelAndSnapshot(), "");
        cancelRelease.countDown();
        check("取消场景解码返回", decodeReturned.await(2, TimeUnit.SECONDS));
        Thread.sleep(80);
        eq("取消后旧结果不回调", delivered.get(), 0);

        // 5. 源码接线:预览与最终分离、共用推理锁、输入环境校验、回退开关
        String ime = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/ImeService.java")),
                StandardCharsets.UTF_8);
        String prefs = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/Prefs.java")),
                StandardCharsets.UTF_8);
        check("录音中按时间轴喂预览窗口",
                ime.contains("onPcmAppended(recordLen)"));
        check("预览解码走 voice.transcribe 共用推理锁",
                ime.contains("voice.transcribe(segSamples, segSamples"));
        check("预览只显示不进 commit",
                !ime.contains("commitText(voicePreviewText")
                        && ime.contains("addPreviewRow()"));
        check("预览稳定前缀/尾部两色",
                ime.contains("VoicePreviewText.display(")
                        && ime.contains("ForegroundColorSpan(INK)")
                        && ime.contains("ForegroundColorSpan(MUTED)"));
        check("松手取消预览并作废会话",
                ime.contains("preview.cancelAndSnapshot()")
                        && ime.contains("voiceSessionGate.cancel(sessionId)"));
        check("最终整段识别为准", ime.contains("\"整段识别 samples=\""));
        check("整段失败才预览/分片兜底",
                ime.contains("\"预览兜底 textLen=\"")
                        && ime.contains("\"分片兜底 decodeMs=\"")
                        && ime.contains("transcribeSegmentedFallback(samples"));
        check("上屏前校验会话和输入环境",
                ime.contains("VoiceSessionGate.sameEnvironment(startPkg")
                        && ime.contains("voiceSessionGate.isCurrent(sessionId)"));
        check("密码框不预览",
                ime.contains("voicePreviewFeature && !password"));
        check("回退开关默认开且进备份",
                prefs.contains("\"voice_preview_on\", true")
                        && prefs.contains("setVoicePreviewOn")
                        && prefs.contains("\"voice_preview_on\"};"));
        String sessionSrc = new String(Files.readAllBytes(Paths.get(
                "src/com/wulaxy/xueqingime/VoicePreviewSession.java")),
                StandardCharsets.UTF_8);
        check("预览会话单线程串行",
                sessionSrc.contains("pending = new Pending(w, seq)")
                        && sessionSrc.contains("gate.accept(gateId, job.sequence)"));

        System.out.println("VoicePreviewSelfTest OK");
    }
}
