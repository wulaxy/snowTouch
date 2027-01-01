import com.wulaxy.xueqingime.Prefs;
import com.wulaxy.xueqingime.VoiceDegrade;
import com.wulaxy.xueqingime.VoiceSessionGate;
import com.wulaxy.xueqingime.VoiceStreamCommitGate;
import com.wulaxy.xueqingime.VoiceStreamFeed;
import com.wulaxy.xueqingime.VoiceStreamPolicy;
import com.wulaxy.xueqingime.VoiceStreamSession;
import com.wulaxy.xueqingime.VoiceTier;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 真流式语音自测(纯逻辑,不加载 native/模型):
 * 档位/门控/降级提示、PCM 帧切块喂入、同一流定稿与只定稿一次、
 * 取消丢弃在途结果并释放、异常/超时非静默、单次上屏门、模型槽位
 * 常量与源码接线。
 */
public class VoiceStreamingSelfTest {
    static int checks = 0;

    static void check(String what, boolean ok) {
        checks++;
        System.out.println((ok ? "OK   " : "FAIL ") + what);
        if (!ok) throw new AssertionError(what);
    }

    static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        checks++;
        System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got
                + (ok ? "" : " (期望 " + want + ")"));
        if (!ok) throw new AssertionError(what);
    }

    static boolean waitUntil(java.util.function.BooleanSupplier cond,
            long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (cond.getAsBoolean()) return true;
            Thread.sleep(10);
        }
        return cond.getAsBoolean();
    }

    static String src(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)),
                StandardCharsets.UTF_8);
    }

    static final class FakeEngine implements VoiceStreamSession.Engine {
        final List<float[]> chunks =
                Collections.synchronizedList(new ArrayList<>());
        final List<Integer> rates =
                Collections.synchronizedList(new ArrayList<>());
        volatile int total;
        volatile int decodeCount;
        volatile int finishCount;
        volatile int releaseCount;
        volatile String finishText = "";
        volatile String liveText = "";
        volatile boolean ready = false;
        volatile CountDownLatch decodeStarted;
        volatile CountDownLatch decodeRelease;
        volatile RuntimeException fail;
        volatile String[] sequence;
        int decodeIndex;

        @Override
        public void accept(float[] samples, int sampleRate) {
            float[] copy = samples.clone();
            chunks.add(copy);
            rates.add(sampleRate);
            total += copy.length;
            ready = true;
        }

        @Override
        public boolean isReady() {
            return ready;
        }

        @Override
        public void decode() {
            decodeCount++;
            ready = false;
            if (decodeStarted != null) decodeStarted.countDown();
            if (decodeRelease != null) {
                try {
                    decodeRelease.await(2, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                }
            }
            if (fail != null) throw fail;
            if (sequence != null && decodeIndex < sequence.length) {
                liveText = sequence[decodeIndex++];
            }
        }

        @Override
        public String resultText() {
            return liveText;
        }

        @Override
        public String finish() {
            finishCount++;
            if (fail != null) throw fail;
            return finishText;
        }

        @Override
        public void release() {
            releaseCount++;
        }
    }

    public static void main(String[] args) throws Exception {
        // 1. 三档纯逻辑:流式档钳制/文案/有效档/本地标点
        eq("流式档编号", VoiceTier.STREAM, 2);
        eq("流式档钳制", VoiceTier.clamp(VoiceTier.STREAM), VoiceTier.STREAM);
        eq("乱值仍回基础", VoiceTier.clamp(99), VoiceTier.BASIC);
        eq("流式档标签", VoiceTier.label(VoiceTier.STREAM), "流式");
        check("流式档名称", VoiceTier.name(VoiceTier.STREAM).contains("流式")
                && VoiceTier.name(VoiceTier.STREAM).contains("Paraformer"));
        check("流式档描述", VoiceTier.desc(VoiceTier.STREAM).contains("边说边出字"));
        eq("流式就绪用流式", VoiceTier.effective(
                VoiceTier.STREAM, true, true, true), VoiceTier.STREAM);
        eq("流式没下好回退基础", VoiceTier.effective(
                VoiceTier.STREAM, true, true, false), VoiceTier.BASIC);
        eq("流式没下好且基础缺回退增强", VoiceTier.effective(
                VoiceTier.STREAM, false, true, false), VoiceTier.ENHANCED);
        eq("增强没下好仍回退基础", VoiceTier.effective(
                VoiceTier.ENHANCED, true, false, false), VoiceTier.BASIC);
        check("流式档叠本地标点", VoiceTier.needsLocalPunct(VoiceTier.STREAM));
        check("基础档叠本地标点", VoiceTier.needsLocalPunct(VoiceTier.BASIC));
        check("增强档不叠本地标点", !VoiceTier.needsLocalPunct(VoiceTier.ENHANCED));

        // 2. 门控:密码框/表情搜索/翻译不流式
        check("普通输入框允许流式",
                VoiceStreamPolicy.streamingAllowed(false, false, false));
        check("密码框不流式",
                !VoiceStreamPolicy.streamingAllowed(true, false, false));
        check("表情搜索不流式",
                !VoiceStreamPolicy.streamingAllowed(false, true, false));
        check("翻译不流式",
                !VoiceStreamPolicy.streamingAllowed(false, false, true));
        eq("允许且流式就绪 -> 流式", VoiceStreamPolicy.effectiveTier(
                VoiceTier.STREAM, true, true, true, true), VoiceTier.STREAM);
        eq("密码框选流式 -> 离线基础", VoiceStreamPolicy.effectiveTier(
                VoiceTier.STREAM, true, true, true, false), VoiceTier.BASIC);
        eq("密码框选流式且基础缺 -> 离线增强", VoiceStreamPolicy.effectiveTier(
                VoiceTier.STREAM, false, true, true, false), VoiceTier.ENHANCED);
        eq("流式缺且基础缺 -> 离线增强", VoiceStreamPolicy.effectiveTier(
                VoiceTier.STREAM, false, true, false, true), VoiceTier.ENHANCED);
        eq("离线增强缺回退基础", VoiceStreamPolicy.effectiveTier(
                VoiceTier.ENHANCED, true, false, true, true), VoiceTier.BASIC);
        eq("离线基础档保持基础", VoiceStreamPolicy.effectiveTier(
                VoiceTier.BASIC, true, true, true, true), VoiceTier.BASIC);
        check("流式判定", VoiceStreamPolicy.usesStreaming(VoiceTier.STREAM)
                && !VoiceStreamPolicy.usesStreaming(VoiceTier.BASIC));
        check("流式缺回退判定", VoiceStreamPolicy.streamFallback(
                VoiceTier.STREAM, true, true, false, true));
        check("流式就绪不算回退", !VoiceStreamPolicy.streamFallback(
                VoiceTier.STREAM, true, true, true, true));
        check("密码框不算流式回退", !VoiceStreamPolicy.streamFallback(
                VoiceTier.STREAM, true, true, false, false));
        eq("流式缺回退基础提示", VoiceStreamPolicy.streamFallbackNotice(
                VoiceTier.STREAM, true, true, false, true),
                "流式模型未下载,本次用基础模型识别");
        eq("流式缺回退增强提示", VoiceStreamPolicy.streamFallbackNotice(
                VoiceTier.STREAM, false, true, false, true),
                "流式模型未下载,本次用增强模型识别");
        eq("流式就绪无回退提示", VoiceStreamPolicy.streamFallbackNotice(
                VoiceTier.STREAM, true, true, true, true), null);

        // 3. 降级/阻断提示:不静默,合并一条
        eq("流式就绪不阻断", VoiceDegrade.blockedNotice(
                VoiceTier.STREAM, false, false, true, true), null);
        String streamMissing = VoiceDegrade.blockedNotice(
                VoiceTier.STREAM, false, false, false, true);
        check("流式档全缺明说流式未下", streamMissing != null
                && streamMissing.contains("流式语音模型还没下载")
                && streamMissing.contains("去设置"));
        eq("流式缺但基础就绪不阻断", VoiceDegrade.blockedNotice(
                VoiceTier.STREAM, true, false, false, true), null);
        String gatedNoOffline = VoiceDegrade.blockedNotice(
                VoiceTier.STREAM, false, false, true, false);
        check("密码框选流式且离线缺:明说当前输入框不流式",
                gatedNoOffline != null
                        && gatedNoOffline.contains("当前输入框不使用流式识别")
                        && gatedNoOffline.contains("离线语音模型还没下载"));
        eq("密码框选流式且离线就绪不阻断", VoiceDegrade.blockedNotice(
                VoiceTier.STREAM, true, false, true, false), null);
        eq("流式缺回退基础结果提示", VoiceDegrade.resultNotice(
                VoiceTier.STREAM, true, false, false, true,
                false, false, false),
                "流式模型未下载,本次用基础模型识别");
        eq("流式缺回退基础且标点缺合并", VoiceDegrade.resultNotice(
                VoiceTier.STREAM, true, false, false, true,
                true, false, false),
                "流式模型未下载,本次用基础模型且未加标点");
        String streamPunctFailed = VoiceDegrade.resultNotice(
                VoiceTier.STREAM, false, true, false, true,
                true, true, true);
        check("流式缺回退增强且标点加载失败合并",
                streamPunctFailed.contains("流式模型未下载")
                        && streamPunctFailed.contains("增强模型")
                        && streamPunctFailed.contains("加载失败"));
        eq("流式就绪无降级提示", VoiceDegrade.resultNotice(
                VoiceTier.STREAM, true, true, true, true,
                true, true, false), null);
        eq("离线增强回退仍明说", VoiceDegrade.resultNotice(
                VoiceTier.ENHANCED, true, false, true, true,
                false, false, false), "增强模型未下载,本次用基础模型识别");
        eq("离线基础标点缺仍明说", VoiceDegrade.resultNotice(
                VoiceTier.BASIC, true, false, true, true,
                true, false, false), "本地标点模型未下载,本次未加标点");

        // 4. PCM 帧切块:50ms 固定块、尾巴 flush、不丢不重、浮点归一化
        List<float[]> chunks = new ArrayList<>();
        VoiceStreamFeed feed = new VoiceStreamFeed();
        short[] pcm = new short[1923];
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = (short) ((i % 2000) - 1000);
        }
        feed.accept(pcm, 0, 300, chunks::add);
        eq("不足一块不提前喂", chunks.size(), 0);
        eq("不足一块挂起 300", feed.pending(), 300);
        feed.accept(pcm, 300, 500, chunks::add);
        eq("凑满 800 喂一块", chunks.size(), 1);
        eq("整块长 800", chunks.get(0).length, VoiceStreamFeed.CHUNK_SAMPLES);
        feed.accept(pcm, 800, 1000, chunks::add);
        eq("再满一块", chunks.size(), 2);
        feed.accept(pcm, 1800, 123, chunks::add);
        eq("尾巴挂起 323", feed.pending(), 323);
        feed.flush(chunks::add);
        eq("flush 交出尾巴", chunks.size(), 3);
        eq("尾巴长 323", chunks.get(2).length, 323);
        eq("flush 后挂起清空", feed.pending(), 0);
        int got = 0;
        boolean valuesOk = true;
        for (float[] c : chunks) {
            for (int i = 0; i < c.length; i++) {
                float want = pcm[got + i] / 32768f;
                if (Math.abs(c[i] - want) > 1e-6f) valuesOk = false;
            }
            got += c.length;
        }
        eq("总采样不丢不重", got, pcm.length);
        check("浮点归一化值对得上", valuesOk);
        int[] before = {chunks.size()};
        feed.accept(null, 0, 100, chunks::add);
        feed.accept(pcm, 0, 0, chunks::add);
        eq("空输入安全", chunks.size(), before[0]);
        eq("切块 50ms 常量", VoiceStreamFeed.CHUNK_SAMPLES,
                VoiceStreamFeed.SAMPLE_RATE / 20);

        // 5. 流式会话:实时文本 + 稳定前缀 + 同一流定稿只定稿一次
        FakeEngine eng = new FakeEngine();
        eng.sequence = new String[]{"你好", "你好世界"};
        eng.finishText = "你好世界和平";
        List<String> texts = new CopyOnWriteArrayList<>();
        List<Integer> stables = new CopyOnWriteArrayList<>();
        VoiceStreamSession session = new VoiceStreamSession(1, eng,
                (text, stable) -> {
                    texts.add(text);
                    stables.add(stable);
                });
        session.start();
        short[] one = new short[VoiceStreamFeed.CHUNK_SAMPLES];
        one[0] = 16384; // 0.5
        session.feed(one, 0, one.length);
        check("首块出实时文本", waitUntil(() -> texts.size() >= 1, 2000));
        eq("首次实时文本", texts.get(0), "你好");
        eq("首次全为不稳定尾部", stables.get(0), 0);
        eq("喂入采样率 16k", eng.rates.get(0), 16000);
        eq("首块 800 采样", eng.chunks.get(0).length, 800);
        check("首采样归一化", Math.abs(eng.chunks.get(0)[0] - 0.5f) < 1e-6f);
        session.feed(one, 0, one.length);
        check("第二块出实时文本", waitUntil(() -> texts.size() >= 2, 2000));
        eq("实时文本延长", texts.get(1), "你好世界");
        eq("稳定前缀=公共前缀", stables.get(1), 2);
        String finalText = session.finishAndAwait(2000);
        eq("同一流定稿文本", finalText, "你好世界和平");
        eq("定稿后再调返回同结果", session.finishAndAwait(2000),
                "你好世界和平");
        eq("引擎 finish 只调一次", eng.finishCount, 1);
        check("定稿回调文本", waitUntil(() -> texts.size() >= 3, 2000));
        eq("最终回调文本", texts.get(texts.size() - 1), "你好世界和平");
        eq("最终回调全稳定", stables.get(stables.size() - 1),
                "你好世界和平".length());
        session.join(2000);
        eq("会话结束释放引擎一次", eng.releaseCount, 1);
        eq("总喂入采样", eng.total, 1600);

        // 6. 不足一块的尾巴由 finish 冲刷喂入同一流
        FakeEngine engTail = new FakeEngine();
        engTail.finishText = "短";
        VoiceStreamSession tailSession = new VoiceStreamSession(2, engTail,
                (text, stable) -> {});
        tailSession.start();
        short[] shortPcm = new short[300];
        shortPcm[0] = 8192; // 0.25
        tailSession.feed(shortPcm, 0, 300);
        eq("尾巴冲刷定稿", tailSession.finishAndAwait(2000), "短");
        eq("尾巴作为一块喂入", engTail.chunks.size(), 1);
        eq("尾巴长度 300", engTail.chunks.get(0).length, 300);
        check("尾巴值归一化",
                Math.abs(engTail.chunks.get(0)[0] - 0.25f) < 1e-6f);
        tailSession.join(2000);
        eq("尾巴会话释放一次", engTail.releaseCount, 1);

        // 7. 取消:丢弃在途结果、不回调、不调用 finish、解码返回后释放
        FakeEngine engCancel = new FakeEngine();
        engCancel.decodeStarted = new CountDownLatch(1);
        engCancel.decodeRelease = new CountDownLatch(1);
        engCancel.sequence = new String[]{"取消后不该出现"};
        AtomicInteger cancelledCallbacks = new AtomicInteger();
        VoiceStreamSession cancelSession = new VoiceStreamSession(3, engCancel,
                (text, stable) -> cancelledCallbacks.incrementAndGet());
        cancelSession.start();
        cancelSession.feed(one, 0, one.length);
        check("取消场景解码已开始",
                engCancel.decodeStarted.await(2, TimeUnit.SECONDS));
        cancelSession.cancel();
        eq("取消后 finish 返回空", cancelSession.finishAndAwait(1000), "");
        engCancel.decodeRelease.countDown();
        cancelSession.join(2000);
        Thread.sleep(50);
        eq("取消后旧结果不回调", cancelledCallbacks.get(), 0);
        eq("取消后不调用 finish", engCancel.finishCount, 0);
        eq("取消后引擎释放一次", engCancel.releaseCount, 1);

        // 8. 异常非静默:failed/error 有值,finish 返回空,引擎释放
        FakeEngine engFail = new FakeEngine();
        engFail.fail = new RuntimeException("boom");
        VoiceStreamSession failSession = new VoiceStreamSession(4, engFail,
                (text, stable) -> {});
        failSession.start();
        failSession.feed(one, 0, one.length);
        eq("异常会话定稿返回空", failSession.finishAndAwait(2000), "");
        check("异常置 failed", failSession.failed());
        check("异常原因保留", failSession.error() != null
                && failSession.error().contains("boom"));
        failSession.join(2000);
        eq("异常会话释放一次", engFail.releaseCount, 1);

        // 9. 超时非静默:不无限等,置 failed,解码返回后释放
        FakeEngine engSlow = new FakeEngine();
        engSlow.decodeStarted = new CountDownLatch(1);
        engSlow.decodeRelease = new CountDownLatch(1);
        VoiceStreamSession slowSession = new VoiceStreamSession(5, engSlow,
                (text, stable) -> {});
        slowSession.start();
        slowSession.feed(one, 0, one.length);
        check("超时场景解码已开始",
                engSlow.decodeStarted.await(2, TimeUnit.SECONDS));
        eq("超时返回空", slowSession.finishAndAwait(120), "");
        check("超时置 failed", slowSession.failed());
        eq("超时原因", slowSession.error(), "识别超时");
        engSlow.decodeRelease.countDown();
        slowSession.join(2000);
        eq("超时后解码返回仍释放", engSlow.releaseCount, 1);

        // 10. 单次上屏门 + 会话隔离
        VoiceStreamCommitGate commit = new VoiceStreamCommitGate();
        check("同一会话首次可上屏", commit.claim(11));
        check("同一会话第二次拒绝", !commit.claim(11));
        check("新会话可再次上屏", commit.claim(12));
        check("非法会话拒绝", !commit.claim(0));
        check("已上屏标记", commit.isCommitted(12)
                && !commit.isCommitted(11));
        VoiceSessionGate gate = new VoiceSessionGate();
        long s1 = gate.begin();
        long s2 = gate.begin();
        check("新录音作废旧会话", !gate.isCurrent(s1)
                && gate.isCurrent(s2));
        gate.cancel(s2);
        check("取消后会话失效", gate.isCancelled(s2)
                && !gate.isCurrent(s2));

        // 11. 模型槽位:官方 URL/大小/SHA-256/独立目录/下载删除/备份字段
        check("流式槽位 3 文件", Prefs.STREAM_FILES.length == 3
                && Prefs.STREAM_SIZES.length == 3
                && Prefs.STREAM_SHA256.length == 3);
        eq("流式模型 encoder 大小", Prefs.STREAM_SIZES[0], 165462184L);
        eq("流式模型 decoder 大小", Prefs.STREAM_SIZES[1], 71664561L);
        eq("流式模型 tokens 大小", Prefs.STREAM_SIZES[2], 75756L);
        long sum = 0;
        for (long sz : Prefs.STREAM_SIZES) sum += sz;
        eq("流式总大小对账", sum, Prefs.STREAM_TOTAL);
        eq("流式总大小常量", Prefs.STREAM_TOTAL, 237202501L);
        boolean shaOk = true;
        for (String h : Prefs.STREAM_SHA256) {
            if (h == null || !h.matches("[0-9a-f]{64}")) shaOk = false;
        }
        check("流式 SHA-256 长度/格式", shaOk);
        eq("流式 tokens 复用基础档官方哈希",
                Prefs.STREAM_SHA256[2], Prefs.TOKENS_SHA256);
        check("流式模型官方 HF 仓",
                Prefs.STREAM_BASE.startsWith(
                        "https://huggingface.co/csukuangfj/")
                        && Prefs.STREAM_BASE.contains(
                                "sherpa-onnx-streaming-paraformer-bilingual-zh-en"));
        String prefsSrc = src("src/com/wulaxy/xueqingime/Prefs.java");
        check("流式模型独立目录", prefsSrc.contains("\"stream-paraformer\""));
        check("流式模型就绪/进度/删除",
                prefsSrc.contains("public static boolean streamReady(")
                        && prefsSrc.contains("public static long streamDownloaded(")
                        && prefsSrc.contains("public static long deleteStreamModel("));
        check("流式档位随完全体备份", prefsSrc.contains("\"voice_tier\""));
        check("流式镜像改写", prefsSrc.contains(
                "DownloadPolicy.rewriteHfMirror(STREAM_BASE, hfMirror(c))"));

        // 12. 源码接线:引擎在线识别/帧喂入/同一流定稿/取消/只上屏一次/设置槽位
        String engine = src("src/com/wulaxy/xueqingime/VoiceEngine.java");
        check("引擎接 OnlineRecognizer", engine.contains("OnlineRecognizer")
                && engine.contains("OnlineParaformerModelConfig")
                && engine.contains("new OnlineRecognizer(null, config)"));
        check("引擎收尾 is_final + inputFinished",
                engine.contains("stream.setOption(\"is_final\", \"1\")")
                        && engine.contains("stream.inputFinished()"));
        check("引擎流式下载入口", engine.contains("downloadStream(")
                && engine.contains("Prefs.streamBase(ctx)"));
        check("引擎流式会话延后释放",
                engine.contains("onlineActive") && engine.contains("openOnline("));
        String ime = src("src/com/wulaxy/xueqingime/ImeService.java");
        check("长按录音建流式会话",
                ime.contains("voice.openOnline()")
                        && ime.contains("new VoiceStreamSession("));
        check("录音 PCM 帧持续喂入(收尾不丢最后一块)",
                ime.contains("final VoiceStreamSession feedStream")
                        && ime.contains("feedStream.feed(buf, 0, copied)"));
        check("松手同一流定稿",
                ime.contains("stream.finishAndAwait(5000)"));
        check("取消作废流式会话",
                ime.contains("stream.cancel()")
                        && ime.contains("voiceStream = null"));
        check("密码框/表情搜索/翻译不流式",
                ime.contains("VoiceStreamPolicy.streamingAllowed(")
                        && ime.contains("emojiSearchMode, translateMode.isActive()"));
        check("流式结果只上屏一次",
                ime.contains("voiceStreamCommit.claim(sessionId)"));
        check("流式上屏前仍校验会话/环境",
                ime.contains("voiceSessionGate.isCurrent(sessionId)")
                        && ime.contains("VoiceSessionGate.sameEnvironment(startPkg"));
        check("流式降级提示接界面",
                ime.contains("VoiceDegrade.resultNotice(")
                        && ime.contains("streamingAllowed, punctOk"));
        String settings = src(
                "src/com/wulaxy/xueqingime/SettingsActivity.java");
        check("设置页流式槽位可显示/下载/删除",
                settings.contains("识别模型 · 流式 Paraformer")
                        && settings.contains("使用流式模型")
                        && settings.contains("下载流式模型")
                        && settings.contains("删除流式模型")
                        && settings.contains("downloadComponent(\"stream\")")
                        && settings.contains("confirmVoiceTier(VoiceTier.STREAM)"));
        check("设置页接流式下载",
                settings.contains("engine.downloadStream(progress, force)"));

        System.out.println("VoiceStreamingSelfTest OK " + checks + " 项");
    }
}
