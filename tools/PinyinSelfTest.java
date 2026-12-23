import com.wulaxy.xueqingime.PinyinEngine;
import java.io.FileInputStream;
import java.util.List;

public class PinyinSelfTest {
    static List<String> texts(List<PinyinEngine.Cand> c) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (PinyinEngine.Cand x : c) out.add(x.text);
        return out;
    }

    static void checkFirst(PinyinEngine e, String py, String expect) {
        List<PinyinEngine.Cand> c = e.candidates(py, 20);
        System.out.println(py + " -> " + texts(c.subList(0, Math.min(6, c.size()))));
        if (c.isEmpty() || !c.get(0).text.equals(expect)) {
            throw new AssertionError(py + " 首选应是 " + expect + " 实际 " + texts(c));
        }
    }

    public static void main(String[] args) throws Exception {
        long t0 = System.currentTimeMillis();
        PinyinEngine e = new PinyinEngine(new FileInputStream(args[0]));
        System.out.println("词典 keys=" + e.size() + " 加载 " + (System.currentTimeMillis() - t0) + "ms");

        // 用户真机反馈 + 日常高频词必须首选
        String[][] cases = {
            {"dazi", "打字"}, {"wo", "我"}, {"ni", "你"}, {"de", "的"},
            {"le", "了"}, {"shi", "是"}, {"tai", "太"}, {"xianzai", "现在"},
            {"yuyin", "语音"}, {"shurufa", "输入法"}, {"wenti", "问题"},
            {"dianji", "点击"}, {"tingzhi", "停止"}, {"ranhou", "然后"},
            {"jianpan", "键盘"}, {"buju", "布局"}, {"meiyou", "没有"},
            {"yinggai", "应该"}, {"nanyizhixin", "难以置信"},
            {"nihao", "你好"}, {"xiexie", "谢谢"}, {"zhongguo", "中国"},
            {"nihaoshijie", "你好世界"}, {"woxianzai", "我现在"},
            {"yuyinyouwent", "语音有问"}, // 故意截断不测首选, 见下
        };
        for (String[] c : cases) {
            if (c[0].equals("yuyinyouwent")) continue;
            checkFirst(e, c[0], c[1]);
        }

        // dazi 前排不许有低频词
        List<String> dazi = texts(e.candidates("dazi", 10));
        for (String bad : new String[]{"大子儿", "大字报", "大事化小"}) {
            if (dazi.subList(0, Math.min(5, dazi.size())).contains(bad)) {
                throw new AssertionError("dazi 前5不该有 " + bad + " 实际 " + dazi);
            }
        }
        System.out.println("dazi 前排干净 OK " + dazi);

        // 长句整句拼接(音节切分 + 词频 DP,0.0.14)
        checkFirst(e, "woxianzaishurufa", "我现在输入法");
        checkFirst(e, "yuyinyouwenti", "语音有问题");
        checkFirst(e, "wojintianyongzijideshurufashuohua", "我今天用自己的输入法说话");

        // 叠字串:连打单字母/同一音节不再空白,出叠字
        checkFirst(e, "lllllll", "啦啦啦啦啦啦啦");
        checkFirst(e, "lalala", "啦啦啦");
        checkFirst(e, "hahaha", "哈哈哈");

        // 简拼:首字母索引
        checkFirst(e, "nh", "你好");
        List<PinyinEngine.Cand> nhsj = e.candidates("nhsj", 10);
        System.out.println("nhsj -> " + texts(nhsj));
        if (nhsj.isEmpty() || nhsj.get(0).consumed != 4) {
            throw new AssertionError("nhsj 应有整串吃掉的候选,实际 " + texts(nhsj));
        }

        // 切不干净也永不空白:至少首段候选 + 原字母兜底
        for (String py : new String[]{"xyzabc", "woxzsf", "qqqq", "bcdfg"}) {
            List<PinyinEngine.Cand> c = e.candidates(py, 20);
            System.out.println(py + " -> " + texts(c.subList(0, Math.min(5, c.size()))));
            if (c.isEmpty()) throw new AssertionError(py + " 候选不该为空");
            boolean hasRaw = false;
            for (PinyinEngine.Cand x : c) if (x.text.equals(py)) hasRaw = true;
            if (!hasRaw) throw new AssertionError(py + " 应有原字母兜底候选");
        }

        // 首词部分候选: 选了只吃前面一段
        List<PinyinEngine.Cand> part = e.candidates("jianpanbuju", 20);
        System.out.println("jianpanbuju -> " + texts(part.subList(0, Math.min(6, part.size()))));
        boolean hasPartial = false;
        for (PinyinEngine.Cand c : part) {
            if (c.text.equals("键盘") && c.consumed == 7) hasPartial = true;
        }
        if (!hasPartial) throw new AssertionError("应有部分候选 键盘(consumed=7)");

        // 选词学习: 选过一次下次靠前
        PinyinEngine e2 = new PinyinEngine(new FileInputStream(args[0]));
        String before = e2.candidates("dazi", 10).get(0).text;
        e2.learn("dazi", "大字");
        List<PinyinEngine.Cand> after = e2.candidates("dazi", 10);
        System.out.println("学习前首选=" + before + " 选过大字后 -> "
                + texts(after.subList(0, Math.min(4, after.size()))));
        if (!after.get(0).text.equals("大字")) {
            throw new AssertionError("选词学习后大字应首选");
        }
        // 跨打法学习:全拼选过,首字母也记住
        e2.learn("woxihuanzheyang", "我喜欢这样");
        if (!e2.candidates("wxhzy", 5).get(0).text.equals("我喜欢这样")) {
            throw new AssertionError("全拼学习后首字母 wxhzy 应首选我喜欢这样");
        }
        // 上下文整句尾巴:选整句后 context=整句,尾字搭配仍生效
        e2.setContext("宝贝我想你");
        System.out.println("上下文整句尾巴 -> "
                + texts(e2.candidates("le", 5)));
        e2.setContext("");
        // 学习计数可导出/载入(持久化与同步用)
        PinyinEngine e3 = new PinyinEngine(new FileInputStream(args[0]));
        e3.setLearned(e2.learned());
        if (!e3.candidates("dazi", 5).get(0).text.equals("大字")) {
            throw new AssertionError("学习计数载入后应保持排序");
        }
                // 0.0.21 热词/分词/简拼整句/模糊
        checkFirst(e, "zuixhzy", "最喜欢这样");
        checkFirst(e, "wxhzy", "我喜欢这样");
        checkFirst(e, "wjd", "我觉得");
        checkFirst(e, "baobeiwoxiangni", "宝贝我想你");
        checkFirst(e, "xiexie", "谢谢");
        checkFirst(e, "nihao", "你好");
        // 0.0.22 真机:kashou 曾全是卡时候藕类垃圾(简拼段抢切分)
        checkFirst(e, "kashou", "卡手");
        checkFirst(e, "kadun", "卡顿");
        checkFirst(e, "huadong", "滑动");
        checkFirst(e, "shunshou", "顺手");
        checkFirst(e, "biaoqingdehuadongyoukashou", "表情的滑动有卡手");
        for (PinyinEngine.Cand c : e.candidates("kashou", 10)) {
            if (c.text.contains("时候藕") || c.text.contains("时候欧")) {
                throw new AssertionError("kashou 不应再出垃圾候选 " + c.text);
            }
        }
        // 次优整句:不只一条整句候选
        int sentences = 0;
        for (PinyinEngine.Cand c : e.candidates("woxiangquwanle", 20)) {
            if (c.consumed == 14 && c.text.length() >= 5) sentences++;
        }
        if (sentences < 2) throw new AssertionError("应有次优整句候选,实际 " + sentences);
        // 整句学习:选过的简拼整句下次首选
        PinyinEngine e4 = new PinyinEngine(new FileInputStream(args[0]));
        e4.learn("wqxzb", "我去洗澡");
        if (!e4.candidates("wqxzb", 5).get(0).text.equals("我去洗澡")) {
            throw new AssertionError("整句学习后应首选");
        }
        // 上下文搭配:输入 后 法 靠前
        PinyinEngine e5 = new PinyinEngine(new FileInputStream(args[0]));
        e5.setContext("输入");
        boolean faTop = false;
        for (PinyinEngine.Cand c : e5.candidates("fa", 3)) {
            if (c.text.equals("法")) faTop = true;
        }
        if (!faTop) throw new AssertionError("上下文 输入 后 法 应进前三");
        // 模糊开:音近/漏字母出候选;关:不靠模糊首选
        checkFirst(e, "zidao", "知道");
        checkFirst(e, "shurfa", "输入法");
        PinyinEngine e6 = new PinyinEngine(new FileInputStream(args[0]));
        e6.setFuzzy(false);
        if (e6.candidates("zidao", 5).get(0).text.equals("知道")) {
            throw new AssertionError("模糊关时 zidao 不应靠模糊首选知道");
        }
        // 双排序(0.0.25):上排按热度/使用次数,下排精准音
        PinyinEngine e7 = new PinyinEngine(new FileInputStream(args[0]));
        for (int i = 0; i < 5; i++) e7.learn("dazi", "大字");
        checkFirst(e7, "dazi", "大字"); // 上排:高频使用词靠前首选
        String preciseFirst = e7.candidatesPrecise("dazi", 10).get(0).text;
        System.out.println("dazi 上排首选=大字 下排精准音首选=" + preciseFirst);
        if (!preciseFirst.equals("打字")) {
            throw new AssertionError("下排精准音不带使用次数,dazi 应首选打字,实际 "
                    + preciseFirst);
        }
        // 使用次数越多上排越靠前:同拼音两词,多用者排前面
        PinyinEngine e7b = new PinyinEngine(new FileInputStream(args[0]));
        e7b.learn("dazi", "大事");
        for (int i = 0; i < 6; i++) e7b.learn("dazi", "大字");
        java.util.List<PinyinEngine.Cand> hot = e7b.candidates("dazi", 10);
        int idxDazi = -1, idxDashi = -1;
        for (int i = 0; i < hot.size(); i++) {
            if (hot.get(i).text.equals("大字")) idxDazi = i;
            if (hot.get(i).text.equals("大事")) idxDashi = i;
        }
        if (idxDazi < 0 || idxDashi < 0 || idxDazi > idxDashi) {
            throw new AssertionError("使用次数多的应靠前:大字@" + idxDazi
                    + " 大事@" + idxDashi);
        }
        // 下排精准音:精确音节候选在,模糊候选不进前列
        checkFirst(e, "zidao", "知道"); // 上排靠模糊纠正
        java.util.List<PinyinEngine.Cand> preciseZidao =
                e7.candidatesPrecise("zidao", 10);
        for (int i = 0; i < Math.min(5, preciseZidao.size()); i++) {
            if (preciseZidao.get(i).text.equals("知道")) {
                throw new AssertionError("模糊候选知道不应进下排精准音前列");
            }
        }
        // 简拼不是精准音:nh 上排你好,下排不收你好
        checkFirst(e, "nh", "你好");
        for (PinyinEngine.Cand c : e.candidatesPrecise("nh", 10)) {
            if (c.text.equals("你好")) {
                throw new AssertionError("简拼你好不应进下排精准音");
            }
        }
        // 前缀补全不进下排:没打完的音下排只给精确段
        for (PinyinEngine.Cand c : e.candidatesPrecise("shuruf", 10)) {
            if (c.text.equals("输入法")) {
                throw new AssertionError("前缀补全输入法不应进下排精准音");
            }
        }
        // 下排不带整句学习
        PinyinEngine e8 = new PinyinEngine(new FileInputStream(args[0]));
        e8.learn("wqxzb", "我去洗澡");
        for (PinyinEngine.Cand c : e8.candidatesPrecise("wqxzb", 10)) {
            if (c.text.equals("我去洗澡")) {
                throw new AssertionError("下排精准音不带整句学习");
            }
        }
        // 两行可不同:上下文只影响上排热度
        PinyinEngine e9 = new PinyinEngine(new FileInputStream(args[0]));
        e9.setContext("输入");
        System.out.println("fa 上排=" + texts(e9.candidates("fa", 4))
                + " 下排精准音=" + texts(e9.candidatesPrecise("fa", 4)));

        // 两排自适应(0.0.27):打法判定稳,不误判全拼为简拼
        String[][] styles = {
            {"dazi", "FULL"}, {"kashou", "FULL"}, {"xianzai", "FULL"},
            {"shurufa", "FULL"}, {"baobeiwoxiangni", "FULL"},
            {"wxhzy", "INITIALS"}, {"wjd", "INITIALS"}, {"nh", "INITIALS"},
            {"bbwxn", "INITIALS"}, {"srf", "INITIALS"},
            {"zuixhzy", "MIXED"}, {"wxihuan", "MIXED"},
            {"nihaoxh", "MIXED"},
        };
        for (String[] st : styles) {
            String got = e.inputStyle(st[0]).name();
            if (!got.equals(st[1])) {
                throw new AssertionError(st[0] + " 打法应是 " + st[1]
                        + " 实际 " + got);
            }
        }
        System.out.println("打法判定 OK");
        // 首字母:第一排整句首选(空格上它),第二排次优整句+首段词
        checkFirst(e, "wxhzy", "我喜欢这样");
        java.util.List<PinyinEngine.Cand> row2Init =
                e.candidatesRow2("wxhzy", 20);
        System.out.println("wxhzy 第二排=" + texts(row2Init));
        boolean altWhole = false, headWord = false;
        for (PinyinEngine.Cand c : row2Init) {
            if (c.consumed == 5 && !c.text.equals("我喜欢这样")) altWhole = true;
            if (c.consumed < 5 && c.consumed >= 1) headWord = true;
            if (c.text.equals("wxhzy")) {
                throw new AssertionError("原字母兜底不该进第二排");
            }
        }
        if (!altWhole) throw new AssertionError("首字母第二排应有次优整句");
        if (!headWord) throw new AssertionError("首字母第二排应有首段词");
        // 全拼:第二排仍是精准音,不带使用次数
        if (!e7.candidatesRow2("dazi", 10).get(0).text.equals("打字")) {
            throw new AssertionError("全拼第二排应是精准音打字");
        }
        // 混打:第一排整句,第二排精准音段(只吃全拼那截)
        checkFirst(e, "zuixhzy", "最喜欢这样");
        java.util.List<PinyinEngine.Cand> row2Mixed =
                e.candidatesRow2("zuixhzy", 20);
        System.out.println("zuixhzy 第二排=" + texts(row2Mixed));
        boolean preciseSeg = false;
        for (PinyinEngine.Cand c : row2Mixed) {
            if (c.text.equals("最") && c.consumed == 3) preciseSeg = true;
            if (c.consumed >= 7) {
                throw new AssertionError("混打第二排应是精准音段,不该整串 "
                        + c.text);
            }
        }
        if (!preciseSeg) throw new AssertionError("混打第二排应有精准音段最");
        // 学习:选过的首字母整句同串下次置顶第一排
        PinyinEngine e10 = new PinyinEngine(new FileInputStream(args[0]));
        e10.learn("wxhzy", "我想喝粥呀");
        if (!e10.candidates("wxhzy", 10).get(0).text.equals("我想喝粥呀")) {
            throw new AssertionError("选过的首字母整句应置顶第一排,实际 "
                    + texts(e10.candidates("wxhzy", 5)));
        }

        // 0.0.28 真机:yasuole 上下文「不会被」首选曾是呀所了。
        // 根因:呀/所/了 各选过几次后,每段学习加成被单字拼凑
        // 三段各吃一份,平均后压过压缩+了。DP 内加成打折+
        // 单字段加罚+被动搭配后,常用词整句应首选。
        PinyinEngine e11 = new PinyinEngine(new FileInputStream(args[0]));
        java.util.Map<String, Integer> learned11 = new java.util.HashMap<>();
        learned11.put("ya\t呀", 3);
        learned11.put("suo\t所", 3);
        learned11.put("le\t了", 9);
        e11.setLearned(learned11);
        e11.setContext("被");
        checkFirst(e11, "yasuole", "压缩了");
        e11.setContext("不会被");
        checkFirst(e11, "yasuole", "压缩了");
        e11.setContext("");
        checkFirst(e11, "yasuole", "压缩了");
        System.out.println("yasuole 学习污染下首选=压缩了 OK");
        // 0.0.28 真机:yasl/yasuol 首选曾是有啊说了/有啊素哦了。
        // 简拼段有+啊抢切分+压缩进不了 ys 前排;修后应是压缩了。
        checkFirst(e11, "yasl", "压缩了");
        checkFirst(e11, "yasuol", "压缩了");
        checkFirst(e, "yasl", "压缩了");
        checkFirst(e, "yasuol", "压缩了");
        System.out.println("yasl/yasuol 首选=压缩了 OK");
        // 0.0.29 真机:tanchuang 首选曾是他嗯出啊嗯/镗床,弹窗没影。
        // 根因:弹窗 jieba 词频 3 被截断不在词典+n/ng 嗯段抢切分。
        // 热词补弹窗+嗯段/句中语气词段重罚后,两排首选都应是弹窗,
        // 他/嗯/出/啊 学习污染下也不许抢回来。
        checkFirst(e, "tanchuang", "弹窗");
        if (!e.candidatesRow2("tanchuang", 8).get(0).text.equals("弹窗")) {
            throw new AssertionError("tanchuang 第二排首选应是弹窗,实际 "
                    + texts(e.candidatesRow2("tanchuang", 5)));
        }
        java.util.Map<String, Integer> learned12 = new java.util.HashMap<>();
        learned12.put("ta\t他", 5);
        learned12.put("n\t嗯", 5);
        learned12.put("chu\t出", 5);
        learned12.put("a\t啊", 5);
        PinyinEngine e12 = new PinyinEngine(new FileInputStream(args[0]));
        e12.setLearned(learned12);
        checkFirst(e12, "tanchuang", "弹窗");
        checkFirst(e, "fuceng", "浮层");
        checkFirst(e, "gongjulan", "工具栏");
        System.out.println("tanchuang 两排首选=弹窗 OK");
        // 0.0.35 真机:感觉+yehaiky 首选曾是也很爱可以,次选也会爱看要。
        // 根因三层:hai 被拆 h+ai(单首字母+元音段)、混打段 hai=很爱
        // 藏在段内绕过、DP 按原始总分剪枝把少段正确路径挤掉(学习
        // 污染下干净引擎也复现)。完整音节优先+段对齐+平均分剪枝后:
        checkFirst(e, "yehaiky", "也还可以");
        checkFirst(e, "yehaikeyi", "也还可以");
        checkFirst(e, "haiky", "还可以");
        checkFirst(e, "yehaik", "也还看");
        // 学习污染:很/爱/可以/也/还 各选 30 次 + 搭配学习,也不许抢
        PinyinEngine e13 = new PinyinEngine(new FileInputStream(args[0]));
        if (args.length > 2) e13.loadBigrams(new FileInputStream(args[2]));
        for (int i = 0; i < 30; i++) {
            e13.learn("hen", "很"); e13.learn("ai", "爱");
            e13.learn("keyi", "可以"); e13.learn("ye", "也");
            e13.learn("hai", "还");
            e13.learnContext("也", "很"); e13.learnContext("很", "爱");
            e13.learnContext("爱", "可以");
        }
        e13.setContext("感觉");
        checkFirst(e13, "yehaiky", "也还可以");
        checkFirst(e13, "haiky", "还可以");
        // yhky 纯首字母本身歧义(以后可以/也还可以都成立),只锁
        // 整串吃掉且不许出拆音节垃圾
        List<PinyinEngine.Cand> yhky = e.candidates("yhky", 10);
        System.out.println("yhky -> " + texts(yhky.subList(0, Math.min(5, yhky.size()))));
        if (yhky.isEmpty() || yhky.get(0).consumed != 4
                || !(yhky.get(0).text.equals("以后可以")
                        || yhky.get(0).text.equals("也还可以")
                        || yhky.get(0).text.equals("也会可以"))) {
            throw new AssertionError("yhky 首选应整串吃掉且合理,实际 " + texts(yhky));
        }
        System.out.println("yehaiky 完整音节优先 OK");
        // 上下文联想:光标前尾巴预测下一个词,冷门长词不推
        if (!"我喜欢".equals(PinyinEngine.tailContext("今天很好。我喜欢"))) {
            throw new AssertionError("tailContext 应只留最后一句");
        }
        List<String> pred = e13.predictNext("我", 10);
        System.out.println("联想 我->" + pred);
        if (pred.isEmpty() || pred.stream().anyMatch(w -> w.length() > 3)) {
            throw new AssertionError("联想应非空且无冷门长词,实际 " + pred);
        }
        if (!e13.predictNext("。", 10).isEmpty()) {
            throw new AssertionError("句号后不应联想");
        }
        System.out.println("上下文联想 OK");
        // 如后联想:旧版 LCCC 推斯/山/初恋/潮水(诗意搭配量化分
        // 封顶压过一切);现行词补全优先,果/何/此/今打头
        List<String> ruPred = e13.predictNext("2,如", 10);
        System.out.println("联想 如->" + ruPred);
        if (ruPred.size() < 4 || !ruPred.get(0).equals("果")
                || !ruPred.subList(0, 4).containsAll(
                        java.util.Arrays.asList("果", "何", "此", "今"))) {
            throw new AssertionError("如后联想应果何此今打头,实际 " + ruPred);
        }
        for (String bad : new String[]{"斯", "初恋", "潮水", "滔滔"}) {
            if (ruPred.contains(bad)) {
                throw new AssertionError("如后联想不该有冷门词 "
                        + bad + ",实际 " + ruPred);
            }
        }
        // 比如已是整词:推下一个词,不再补全果
        List<String> biruPred = e13.predictNext("比如", 10);
        System.out.println("联想 比如->" + biruPred);
        if (biruPred.contains("果") || biruPred.isEmpty()) {
            throw new AssertionError("比如后应推下一个词,实际 " + biruPred);
        }
        // 输入->法(两字词组补全);喜欢已是整词不推迎
        List<String> shuruPred = e13.predictNext("输入", 10);
        System.out.println("联想 输入->" + shuruPred);
        if (!shuruPred.contains("法")) {
            throw new AssertionError("输入后联想应有法,实际 " + shuruPred);
        }
        List<String> xihuanPred = e13.predictNext("我喜欢", 10);
        System.out.println("联想 我喜欢->" + xihuanPred);
        if (xihuanPred.contains("迎") || xihuanPred.isEmpty()) {
            throw new AssertionError("喜欢后不该推迎,实际 " + xihuanPred);
        }
        System.out.println("如后联想/词补全 OK");
        // 字词句统一打分:五项分可解释、词级后缀搭配、会话主题、
        // 联想固定评测集、低置信门控、个人短语续写、负反馈记账
        {
            PinyinEngine eu = new PinyinEngine(
                    new FileInputStream(args[0]));
            if (args.length > 2) {
                eu.loadBigrams(new FileInputStream(args[2]));
            }
            eu.setContext("输入法");
            PinyinEngine.ScoreBreakdown bd = eu.breakdown(
                    0, 3.0, "jianpan", "键盘", true, 0);
            if (bd.context <= 0 || Math.abs(bd.total()
                    - (bd.match + bd.freq + bd.context + bd.personal
                            - bd.penalty)) > 1e-9) {
                throw new AssertionError("统一分五项应可加总且主题生效");
            }
            eu.setContext("宝贝我想");
            checkFirst(eu, "ni", "你");
            if (eu.breakdown(0, 3.0, "ni", "你", true, 0).context <= 0) {
                throw new AssertionError("词级后缀我想应给你搭配分");
            }
            eu.setContext("");
            String[][] predictCases = {
                {"如", "果"}, {"比如", "说"}, {"输入", "法"},
                {"我喜欢", "你"}, {"如果", "你"}, {"因为", "我"},
                {"但是", "我"}, {"已经", "是"}, {"可以", "吗"},
                {"没有", "了"}, {"不是", "吗"}, {"就是", "这样"},
                {"还是", "这样"}, {"或者", "是"}, {"而且", "是"},
                {"只是", "这样"}, {"应该", "是"}, {"谢谢", "你"},
                {"宝贝", "我"}, {"我", "想"},
            };
            int top3 = 0;
            for (String[] c : predictCases) {
                int rank = eu.predictNext(c[0], 10).indexOf(c[1]);
                if (rank >= 0 && rank < 3) top3++;
            }
            System.out.println("联想评测前三 " + top3 + "/"
                    + predictCases.length);
            if (top3 < 19) {
                throw new AssertionError("联想评测前三应>=19 实际 " + top3);
            }
            if (!eu.predictNext("龘", 10).isEmpty()) {
                throw new AssertionError("低置信联想不应推");
            }
            eu.learn("lsxx", "路上小心");
            if (!eu.predictNext("路上", 10).contains("小心")) {
                throw new AssertionError("个人短语应续写小心");
            }
            PinyinEngine en2 = new PinyinEngine(
                    new FileInputStream(args[0]));
            checkFirst(en2, "dazi", "打字");
            for (int i = 0; i < 3; i++) en2.learnNegative("dazi", "打字");
            if (texts(en2.candidates("dazi", 5)).get(0).equals("打字")) {
                throw new AssertionError("负反馈记账应压下未学过的首选");
            }
            en2.learn("dazi", "打字");
            checkFirst(en2, "dazi", "打字");
            System.out.println("统一打分/主题/负反馈/联想门控 OK");
        }
        // 0.0.30 真机:单字母 w 出外、d 出大,我/的得地没影。
        // 根因:单字母只有前缀补全,字母序扫前400个key扫不到wo/de。
        // 常用单字索引进主池后 w 首选我,d 首选的且得/地在前10。
        checkFirst(e, "w", "我");
        checkFirst(e, "d", "的");
        List<String> dTop = texts(e.candidates("d", 10));
        if (!dTop.contains("得") || !dTop.contains("地")) {
            throw new AssertionError("d 前10应有得/地,实际 " + dTop);
        }
        checkFirst(e, "n", "你");
        System.out.println("单字母 w=我 d=的得地靠前 OK " + dTop);
        // 真机 h 展开:单字只露前10,后面全是 ha/hai 冷门长词
        // (海克斯科技/海伦司),回/花/何/海没影。根因:h 不是
        // 音节走智能候选120条+前缀补全只扫字母序前400个key。
        // 后改 50 单字在前又成单字墙,联想词滑很久才露面;
        // 现行单字与联想词同分混排(字少而准+联想多,大厂式):
        // 还是/还有/孩子进前15,回/花/何在前35,海/红/黑在前50,
        // 前20里联想词不少于5个,不再是50个单字打头
        List<String> hExp = texts(e.expandedCandidates("h"));
        System.out.println("h 展开前60=" + hExp.subList(0, 60));
        for (String w : new String[]{"还是", "还有", "孩子"}) {
            if (hExp.indexOf(w) < 0 || hExp.indexOf(w) >= 15) {
                throw new AssertionError("h 展开联想词应在前15 "
                        + w + ",实际位置 " + hExp.indexOf(w));
            }
        }
        for (String ch : new String[]{"回", "花", "何"}) {
            if (hExp.indexOf(ch) < 0 || hExp.indexOf(ch) >= 35) {
                throw new AssertionError("h 展开常用字应在前35 "
                        + ch + ",实际位置 " + hExp.indexOf(ch));
            }
        }
        for (String ch : new String[]{"海", "红", "黑"}) {
            if (hExp.indexOf(ch) < 0 || hExp.indexOf(ch) >= 50) {
                throw new AssertionError("h 展开常用字应在前50 "
                        + ch + ",实际位置 " + hExp.indexOf(ch));
            }
        }
        long hWords20 = hExp.subList(0, 20).stream()
                .filter(w -> w.length() >= 2).count();
        if (hWords20 < 5) {
            throw new AssertionError("h 展开前20联想词应>=5,实际 "
                    + hExp.subList(0, 20));
        }
        for (String bad : new String[]{"海克斯科技", "海伦司",
                "哈迪斯", "哈尔滨市", "海底捞"}) {
            if (hExp.contains(bad)) {
                throw new AssertionError("h 展开不该有冷门长词 "
                        + bad + ",实际 " + hExp);
            }
        }
        List<String> hTop = texts(e.candidates("h", 20));
        System.out.println("h 顶栏前20=" + hTop);
        if (!hTop.get(0).equals("好")
                || hTop.indexOf("还是") < 0 || hTop.indexOf("还是") >= 10
                || hTop.contains("海克斯")) {
            throw new AssertionError("h 顶栏应好首选且还是进前10,实际 " + hTop);
        }
        System.out.println("h 展开单字/常用词优先 OK");

        // 单字全表(0.0.24):展开页全部单字含生僻,顶栏排序不受影响
        if (args.length > 1) {
            PinyinEngine ec = new PinyinEngine(new FileInputStream(args[0]));
            if (ec.charsLoaded()) throw new AssertionError("全表应懒加载");
            ec.loadChars(new FileInputStream(args[1]));
            if (!ec.charsLoaded()) throw new AssertionError("全表加载后应就绪");
            System.out.println("全表 yi=" + ec.charCount("yi")
                    + " li=" + ec.charCount("li")
                    + " wang=" + ec.charCount("wang"));
            // 0.0.28 分级过滤 yi468/li280/wang49,0.0.30 再滤纯繁体
            // yi411/li224/wang46;常用字一个不少即可
            if (ec.charCount("yi") < 400) throw new AssertionError("yi 单字太少");
            if (ec.charCount("li") < 200) throw new AssertionError("li 单字太少");
            if (ec.charCount("wang") < 40) throw new AssertionError("wang 单字太少");
            // 生僻字必须在展开候选里(按 pinyin-data 实际收录)
            String[][] rare = {{"da", "龘"}, {"ben", "犇"}, {"miao", "淼"},
                    {"yan", "焱"}, {"yao", "垚"}};
            for (String[] r : rare) {
                boolean found = false;
                for (PinyinEngine.Cand c : ec.expandedCandidates(r[0])) {
                    if (c.text.equals(r[1]) && c.consumed == r[0].length()) {
                        found = true;
                    }
                }
                if (!found) throw new AssertionError(
                        r[0] + " 展开应有生僻字 " + r[1]);
            }
            // 展开不截断:yi 展开数接近全表数,常用靠前
            List<PinyinEngine.Cand> yiAll = ec.expandedCandidates("yi");
            System.out.println("yi 展开=" + yiAll.size() + " 前排="
                    + texts(yiAll.subList(0, Math.min(8, yiAll.size()))));
            if (yiAll.size() < ec.charCount("yi")) {
                throw new AssertionError("yi 展开被截断 " + yiAll.size());
            }
            // 0.0.28:展开默认先出通用规范汉字一级常用字,
            // 前排不许有扩展区豆腐块(>U+FFFF)
            String yiFront = String.join("", texts(yiAll.subList(0,
                    Math.min(30, yiAll.size()))));
            for (String common : new String[]{"一", "以", "已", "意"}) {
                if (!yiFront.contains(common)) {
                    throw new AssertionError("yi 展开前排应有常用字 "
                            + common + ",实际 " + yiFront);
                }
            }
            for (PinyinEngine.Cand c : yiAll.subList(0,
                    Math.min(200, yiAll.size()))) {
                if (c.text.codePointAt(0) > 0xFFFF) {
                    throw new AssertionError("yi 展开前200不该有扩展区字 "
                            + c.text);
                }
            }
            System.out.println("yi 展开常用字靠前/无豆腐块 OK");
            // 0.0.30 展开分区:一级->二级单字->词->三级->表外,
            // 词不抢单字首位,繁体/模糊/前缀音节词不混前排。
            // le 曾是了乐肋笏勒劼鲽泺+累类型,lai 曾是来说抢来前面
            List<String> leAll = texts(ec.expandedCandidates("le"));
            List<String> laiAll = texts(ec.expandedCandidates("lai"));
            System.out.println("le 展开前14=" + leAll.subList(0, 14));
            System.out.println("lai 展开前16=" + laiAll.subList(0, 16));
            if (!leAll.subList(0, 4).equals(
                    java.util.Arrays.asList("了", "乐", "肋", "勒"))) {
                throw new AssertionError("le 展开前4应是了乐肋勒,实际 "
                        + leAll.subList(0, 8));
            }
            for (String bad : new String[]{"樂", "楽", "累", "类型"}) {
                if (leAll.contains(bad)) {
                    throw new AssertionError("le 展开不该有繁体/lei词 "
                            + bad + ",实际 " + leAll.subList(0, 20));
                }
            }
            // 乐器读 yueqi,词级读音校验后不在 le 展开里;词区
            // 位置改用乐趣(lequ)验
            if (leAll.contains("乐器")
                    || leAll.indexOf("乐趣") < leAll.indexOf("嘞")) {
                throw new AssertionError("le 词区应在二级单字之后,实际 "
                        + leAll.subList(0, 14));
            }
            if (!laiAll.get(0).equals("来")) {
                throw new AssertionError("lai 展开首选应是来,实际 "
                        + laiAll.subList(0, 8));
            }
            if (laiAll.indexOf("来说") < laiAll.indexOf("黧")) {
                throw new AssertionError("lai 词区应在二级单字之后,实际 "
                        + laiAll.subList(0, 16));
            }
            for (String bad : new String[]{"來", "里", "爱"}) {
                if (laiAll.subList(0, 13).contains(bad)) {
                    throw new AssertionError("lai 展开前13不该有繁体/模糊字 "
                            + bad + ",实际 " + laiAll.subList(0, 13));
                }
            }
            // yi 次读音常用字台/它/听不混前排(0.0.30 次读音加重扣分)
            List<String> yiTexts = texts(yiAll);
            if (yiTexts.indexOf("台") < 20 || yiTexts.indexOf("一般") < 50) {
                throw new AssertionError("yi 展开台/一般位置不对,台="
                        + yiTexts.indexOf("台") + " 一般="
                        + yiTexts.indexOf("一般"));
            }
            System.out.println("展开分区 le/lai/yi OK");
            // 长串首段全表:nihao 展开含首段 ni 的生僻字,consumed=2
            boolean headRare = false;
            for (PinyinEngine.Cand c : ec.expandedCandidates("nihao")) {
                if (c.consumed == 2 && c.text.length() == 1
                        && ec.charCount("ni") > 0) headRare = true;
            }
            if (!headRare) throw new AssertionError("长串展开应有首段单字");
            int niAll = ec.expandedCandidates("nihao").size();
            System.out.println("nihao 展开=" + niAll + " ni全表="
                    + ec.charCount("ni"));
            if (niAll < ec.charCount("ni")) {
                throw new AssertionError("长串首段全表被截断");
            }
            // 顶栏智能/默认首选不被生僻抢
            checkFirst(ec, "dazi", "打字");
            checkFirst(ec, "yi", "一");
            if (!ec.candidatesPrecise("yi", 5).get(0).text.equals("一")) {
                throw new AssertionError("默认 yi 首选应是一");
            }
        }

        // 豆包式架构本地版:三元重排+短语直达+学习衰减/负反馈
        {
            PinyinEngine et = new PinyinEngine(new FileInputStream(args[0]));
            String triPath = args[0].replace("pinyin.txt", "trigram.txt");
            et.loadTrigrams(new FileInputStream(triPath));
            if (et.trigramSize() < 10000) {
                throw new AssertionError("三元表太小 " + et.trigramSize());
            }
            checkFirst(et, "wxhzy", "我喜欢这样");
            checkFirst(et, "srfhy", "输入法好用");
            checkFirst(et, "wcfl", "我吃饭了");
            // 个人短语首字母直达+差一字母联想
            et.setPhrases(java.util.Arrays.asList("路上小心", "马上就好"));
            checkFirst(et, "lsxx", "路上小心");
            checkFirst(et, "msjh", "马上就好");
            if (!texts(et.candidates("lsx", 10)).contains("路上小心")) {
                throw new AssertionError("短语差一字母应联想出路上小心");
            }
            // 学习衰减:学满 200 次全体打七折
            PinyinEngine ed = new PinyinEngine(new FileInputStream(args[0]));
            for (int i = 0; i < 200; i++) ed.learn("dazi", "打字");
            int decayed = ed.learned().getOrDefault("dazi\t打字", 0);
            if (decayed != 140) {
                throw new AssertionError("衰减后应 140 实际 " + decayed);
            }
            // 改选负反馈:压一次少一次,压到 0 忘掉
            ed.learnNegative("dazi", "打字");
            if (ed.learned().getOrDefault("dazi\t打字", 0) != 139) {
                throw new AssertionError("负反馈应 139");
            }
            PinyinEngine en = new PinyinEngine(new FileInputStream(args[0]));
            en.learn("dazi", "大字");
            en.learnNegative("dazi", "大字");
            if (en.learned().containsKey("dazi\t大字")) {
                throw new AssertionError("负反馈压到 0 应忘掉");
            }
            // 条数上限:超 8000 裁剪
            java.util.Map<String, Integer> many = new java.util.HashMap<>();
            for (int i = 0; i < 8100; i++) many.put("py" + i + "\t词" + i, 1);
            en.setLearned(many);
            en.learn("dazi", "打字");
            if (en.learned().size() > 8001) {
                throw new AssertionError("学习条数应裁到 8000 实际 "
                        + en.learned().size());
            }
            System.out.println("三元重排/短语直达/衰减/负反馈 OK");
        }

        // 候选排序可调:智能/词频/学习/上下文 + 展开一致
        {
            PinyinEngine es = new PinyinEngine(new FileInputStream(args[0]));
            if (args.length > 2) {
                es.loadBigrams(new FileInputStream(args[2]));
            }
            es.loadChars(new FileInputStream(args[1]));
            for (int i = 0; i < 5; i++) es.learn("dazi", "大字");
            es.setSortMode(PinyinEngine.SORT_SMART);
            checkFirst(es, "dazi", "大字"); // 学习把大字顶到打字前
            es.setSortMode(PinyinEngine.SORT_FREQ);
            checkFirst(es, "dazi", "打字"); // 纯词频不吃学习
            es.setSortMode(PinyinEngine.SORT_LEARN);
            checkFirst(es, "dazi", "大字");
            // 上下文:洗+zao 智能/上下文出澡,纯词频出早
            es.setContext("洗");
            es.setSortMode(PinyinEngine.SORT_CONTEXT);
            checkFirst(es, "zao", "澡");
            es.setSortMode(PinyinEngine.SORT_FREQ);
            checkFirst(es, "zao", "早");
            es.setContext("");
            es.setSortMode(99);
            if (es.sortMode() != PinyinEngine.SORT_CONTEXT) {
                throw new AssertionError("排序模式应钳制到上下文");
            }
            // 展开一致:长串展开前段与顶栏逐项相同
            es.setSortMode(PinyinEngine.SORT_SMART);
            java.util.List<String> cand = texts(es.candidates("weixin", 5));
            java.util.List<String> exp = texts(
                    es.expandedCandidates("weixin").subList(0, 5));
            if (!cand.equals(exp)) {
                throw new AssertionError("weixin 展开应与候选一致 "
                        + cand + " vs " + exp);
            }
            // 单音节展开词区同权重:学过乐趣后词区靠前,纯词频不靠前
            for (int i = 0; i < 5; i++) es.learn("le", "乐趣");
            es.setSortMode(PinyinEngine.SORT_LEARN);
            int learnIdx = texts(es.expandedCandidates("le")).indexOf("乐趣");
            es.setSortMode(PinyinEngine.SORT_FREQ);
            int freqIdx = texts(es.expandedCandidates("le")).indexOf("乐趣");
            if (learnIdx < 0 || freqIdx < 0 || learnIdx >= freqIdx) {
                throw new AssertionError("le 展开词区学习应靠前 learn="
                        + learnIdx + " freq=" + freqIdx);
            }
            System.out.println("候选排序四档/展开一致 OK");
        }

        // 字典排序:条目本身的顺序,不是候选排序设置。
        // pinyin.txt key 字母序、行内词频分降序;chars.txt key 字母序;
        // 精准音/纯词频候选里精确词的相对顺序与字典行内一致
        {
            java.util.Map<String, java.util.List<String>> dict =
                    new java.util.HashMap<>();
            String prevKey = "";
            int dictEntries = 0;
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(
                            new FileInputStream(args[0]),
                            java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    int tab = line.indexOf('\t');
                    String key = line.substring(0, tab);
                    if (key.compareTo(prevKey) <= 0) {
                        throw new AssertionError("字典 key 应字母序: "
                                + prevKey + " -> " + key);
                    }
                    prevKey = key;
                    java.util.List<String> texts =
                            new java.util.ArrayList<>();
                    double prevScore = Double.MAX_VALUE;
                    for (String tok : line.substring(tab + 1).split(" ")) {
                        int colon = tok.lastIndexOf(':');
                        double score = Double.parseDouble(
                                tok.substring(colon + 1));
                        if (score > prevScore) {
                            throw new AssertionError("字典行内应词频降序: "
                                    + key + " " + tok);
                        }
                        prevScore = score;
                        texts.add(tok.substring(0, colon));
                        dictEntries++;
                    }
                    dict.put(key, texts);
                }
            }
            prevKey = "";
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(
                            new FileInputStream(args[1]),
                            java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String key = line.split("\t", -1)[0];
                    if (key.compareTo(prevKey) <= 0) {
                        throw new AssertionError("单字表 key 应字母序: "
                                + prevKey + " -> " + key);
                    }
                    prevKey = key;
                }
            }
            PinyinEngine ed = new PinyinEngine(
                    new FileInputStream(args[0]));
            ed.setSortMode(PinyinEngine.SORT_FREQ);
            for (String py : new String[]{"weixin", "dazi", "meiwei",
                    "jizhi", "baishi"}) {
                java.util.List<String> dictOrder = dict.get(py);
                for (java.util.List<PinyinEngine.Cand> cands
                        : java.util.Arrays.asList(
                                ed.candidatesPrecise(py, 20),
                                ed.candidates(py, 20))) {
                    int last = -1;
                    for (PinyinEngine.Cand c : cands) {
                        int idx = dictOrder.indexOf(c.text);
                        if (idx < 0) continue; // DP 拼凑词不在该行
                        if (idx < last) {
                            throw new AssertionError(py
                                    + " 候选顺序应与字典序一致: "
                                    + texts(cands) + " 字典 " + dictOrder);
                        }
                        last = idx;
                    }
                }
            }
            System.out.println("字典排序 OK keys=" + dict.size()
                    + " entries=" + dictEntries
                    + " weixin=" + dict.get("weixin"));
        }

        System.out.println("PINYIN_SELFTEST_OK");
    }
}
