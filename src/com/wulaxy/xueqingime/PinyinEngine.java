package com.wulaxy.xueqingime;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 词典式拼音候选。资产每行 key<TAB>候选:分数 ...（tools/gen_dict.py）。
 * 排序: 精确匹配按分数(词频/热词) + 选词学习加成; 前缀补全排在精确候选之后,
 * 不挤前排。候选带 consumed(吃掉的拼音长度),选部分候选后剩余拼音留在
 * 组词区继续选,长句不用一口气打对。
 *
 * 0.0.14 分词整句:借 librime/libpinyin 的规则(只学算法,不抄代码)——
 * 先按音节表切分,再用词频 DP 拼整句;简拼(nh→你好)走首字母索引,
 * 单字母段也能进 DP(lll… 不再空白);叠字串(lalala/lllllll)出叠字候选;
 * 切不干净时给首段候选 + 原字母兜底,候选永不为空。
 * 0.0.21 顺手度:DP 改 k-best(每段看前几个候选 + 二元搭配加成,
 * 出多条整句候选)、简拼/单字母段重罚不抢全拼、上屏上下文影响候选、
 * 整句学习(选过的整句下次首选)、模糊音近(zh/z、in/ing 等)与
 * 漏/多字母错字纠正垫后(设置可关)。
 * 0.0.23 双排序,0.0.25 定型:上排智能(candidates)按热度排
 * ——热词词频+个人使用次数+上下文搭配,越常用越靠前;
 * 下排精准音(candidatesPrecise)只收拼音精确匹配(精确词+
 * 精确音节分词),纯音准排序,不带学习/上下文/模糊/简拼/
 * 前缀补全,模糊候选不进下排。
 * 0.0.24 单字全表:assets/chars.txt 全量单字含生僻多音,展开页
 * 懒加载合并(expandedCandidates),常用靠前生僻垫后;顶栏两行
 * 排序不走全表,生僻字不抢首选。
 * 0.0.30 展开分区:单音节展开按通用规范汉字表
 * 一级->二级单字->词->三级->表外 单字排,词不抢单字首位,
 * 不再混智能候选(模糊单字/前缀词/繁体字混前排);字表生成时
 * 已滤纯繁体字,简体模式展开不出繁体。长串展开仍智能在前
 * 接首段单字全表。
 * 0.0.27 两排自适应:按打法分工——首字母/简拼第一排整句
 * (热度+使用次数+上下文,空格上首选整句)、第二排次优整句+
 * 首段词(分段选后剩余继续组词);全拼第一排热度、第二排
 * 精准音;混打第一排整句、第二排精准音段。选过的首字母
 * 整句同串下次置顶第一排。
 * 0.0.28 排序修:yasuole 首选曾是呀所了——每段学习加成
 * (+2.8 起)被单字拼凑三段各吃一份,平均后压过压缩+了。
 * DP 内学习加成打折、单字段加罚、被/把等介词后多字词
 * 加成且语气词不吃加成,常用词整句压过生僻拼凑。
 * 未打包 豆包式架构本地版:多路召回(精确/DP 整句扩到
 * 10 条/简拼/混打/模糊/个人短语首字母直达/学习整句)统一
 * 进池,再用 LCCC 字级三元 LM(assets/trigram.txt)对整串
 * 候选重排;学习加计数衰减(每学 200 次全体打七折)+
 * 改选负反馈(选了后面的,首选轻压)+条数上限裁剪。
 * 豆包强在海量数据与云端重排,这里只借架构,全本地。
 * 纯 Java, 可在电脑上自测(tools/PinyinSelfTest.java)。
 */
public class PinyinEngine {
    public static final class Cand {
        public final String text;
        public final int consumed;   // 吃掉的拼音字符数
        public final double score;

        Cand(String text, int consumed, double score) {
            this.text = text;
            this.consumed = consumed;
            this.score = score;
        }

        @Override public String toString() { return text; }
    }

    private final String[] keys;
    private final String[][] candText;
    private final float[][] candScore;
    // 选词学习: "拼音\t词" -> 次数
    private final Map<String, Integer> learned = new HashMap<>();
    // 音节表:词典里有单字候选的 key 就是一个音节(约 414 个)
    private final java.util.Set<String> syllables = new java.util.HashSet<>();
    // 简拼索引:首字母串 -> 候选,如 nh -> 你好
    private final Map<String, List<Cand>> abbrev = new HashMap<>();
    // 混打索引(0.0.28):一截全拼+其余首字母 -> 候选,
    // 如 yas -> 压缩(ya 全拼 + s 首字母)、xzai -> 现在(x + zai)
    private final Map<String, List<Cand>> mixedAbbrev = new HashMap<>();
    // 单字母首选:某首字母下分数最高的单字,DP 单字母段用
    private final Map<Character, Cand> initialTop = new HashMap<>();
    // 单字母对应常用字前10(首字母连打:w=我 d=的得地 x=想/向 n=你/呢)
    private final Map<Character, List<Cand>> initialChars = new HashMap<>();
    // 学习按拼音索引:整句学习选过的句子不在词典里,靠它出候选
    private final Map<String, List<String>> learnedByPy = new HashMap<>();
    // 个人使用次数:词 -> 总次数(不分拼音,搭配学习不计),上排热度用
    private final Map<String, Integer> wordUse = new HashMap<>();
    // 模糊拼音开关(音近+错字纠正),设置页可关
    private boolean fuzzy = true;
    // 单字全表(0.0.24,0.0.30 分级分段):音节 -> [一级,二级,三级,表外]
    // 四段单字连写,段内按字频;展开页首次打开才懒加载,不拖启动;
    // 没加载时展开只有智能候选
    private volatile Map<String, String[]> charTable;
    // 上一个上屏词:上下文二元组影响下一个候选
    private String context = "";
    // 字级三元 LM:前两字 -> (第三字 -> 量化增益*10),重排用
    private final Map<String, Map<String, Byte>> trigram = new HashMap<>();
    // 个人短语首字母直达:首字母串 -> 短语(设置里常用短语)
    private final Map<String, List<String>> phraseInitials = new HashMap<>();
    // 学习衰减计数:每学满 200 次全体计数打七折,旧习惯让位
    private int learnSinceDecay = 0;
    // 三元重排权重(语料扫出来的,见 dist 报告;自测可调)
    public double lmWeight = 0.5;

    // 常用二元搭配:DP 转移和上下文排序时加成。口语里这些词总是一起出现,
    // 单看词频会输给同音高频字(想输给向、试输给是、嘛输给吗)。
    private static final java.util.Set<String> BIGRAM = new java.util.HashSet<>();
    static {
        String[][] pairs = {
            {"我", "想 去 来 看 说 吃 喝 睡 玩 买 听 写 打 觉得 知道 喜欢 要 会 能 在 是 有 不 没 先 再 也 都 还 就"},
            {"你", "想 去 来 看 说 吃 喝 睡 玩 在 是 有 不 没 好 呢 吗 吧 的 了 回 来"},
            {"他", "想 去 来 说 在 是 有 不 没 的 了"},
            {"她", "想 去 来 说 在 是 有 不 没 的 了"},
            {"我们", "一起 去 来 看 说 吃 玩 在 是 有 不 没"},
            {"你们", "一起 去 来 在 是 有 不 没"},
            {"想", "你 吃 喝 睡 去 来 看 说 买 玩 要 不 起来 一下"},
            {"去", "看 吃 喝 睡 玩 买 洗澡 上班 回家 哪 里 了 吧"},
            {"来", "看 吃 喝 玩 了 吧 吗 一下"},
            {"看", "一下 电影 小说 视频 不懂 懂 了 吧"},
            {"说", "什么 话 得 了 吧 一下 不清楚 清楚"},
            {"吃", "饭 火锅 了 吗 什么 饱"},
            {"喝", "水 奶茶 酒 了 吗"},
            {"睡", "觉 了 吗 好 着"},
            {"打", "游戏 字 电话 开 不开"},
            {"写", "代码 字 作业 完"},
            {"听", "音乐 歌 不清 懂 了"},
            {"买", "东西 了 什么"},
            {"玩", "游戏 了 吗"},
            {"洗", "澡 脸 手 衣服"},
            {"试", "一下 试"},
            {"等", "一下 我 等"},
            {"先", "去 来 看 说 吃 睡"},
            {"再", "说 来 看 去 一次"},
            {"还", "没 有 是 在 要 能 不"},
            {"没", "有 电 事 空 吃 睡 看 说 关系 问题"},
            {"不", "会 能 要 行 信 知道 清楚 着急 客气 关系 问题 错 上 开 懂 清 起来 骗 走 说"},
            {"别", "走 说 骗 熬夜 急 哭"},
            {"这", "是 个 里 样 些"},
            {"那", "个 里 样 些 什么"},
            {"哪", "个 里 儿"},
            {"什么", "事 时候 东西 意思"},
            {"怎么", "办 弄 样 可能 回事"},
            {"多少", "钱 个"},
            {"几", "点 个 分钟 天"},
            {"干", "嘛 什么 活"},
            {"在", "干 哪 家 这里 那里 吗"},
            {"到", "了 家 哪"},
            {"回", "家 来 去"},
            {"放", "假 心 下"},
            {"卡", "死 了 住"},
            {"累", "死 了"},
            {"搞", "错 懂 定"},
            {"记", "错 住 得"},
            {"连", "不上 上"},
            {"找", "不到 到"},
            {"便宜", "一点"},
            {"快", "一点 回来 递"},
            {"慢", "一点 慢 来"},
            {"好", "吧 好 玩 吃 看 听 用 的 了 吗"},
            {"真", "好 的 假的"},
            {"真的", "假的 吗"},
            {"不会", "吧 的"},
            {"应该", "是 会 能 没"},
            {"已经", "到 吃 睡 说 看 完 了"},
            {"刚刚", "说 到 吃 回来"},
            {"马上", "来 到 就好"},
            {"今天", "晚上 早上 放假 吃饭 天气"},
            {"明天", "早上 晚上 再说 见"},
            {"昨天", "晚上"},
            {"现在", "几点了 在 是 就"}, {"几点", "了"},
            {"输入", "法"}, {"用", "自己"}, {"的", "滑动 卡手"}, {"滑动", "有"}, {"表情", "的 滑动"}, {"自己", "的"}, {"我的", "输入法"},
            {"被", "压缩 发现 骂 打 骗 偷 关 开"}, {"不会", "被"},
            {"压缩", "了 完成 好了"},
            {"是", "什么 谁 哪"}, {"玩", "了 吧"}, {"去玩", "了"},
            {"手机", "没电 电脑"},
            {"电脑", "手机"},
            {"下载", "好了 完成"},
            {"更新", "完成 好了"},
            {"宝贝", "我 你"},
            {"最", "喜欢 好 想 爱"}, {"喜欢", "这样 你 吃 玩"},
            {"你好", "世界 吗"}, {"觉得", "这样 可以 不错"},
            {"然后", "呢 就"}, {"谢谢", "了 你 宝贝"},
            {"等", "我 一下"}, {"看", "我 一下"}, {"说", "我 一下"},
            {"等我", "一下"}, {"看我", "一下"}, {"说我", "一下"}, {"我", "一下"},
            {"这个", "输入法"}, {"晚上", "吃"}, {"去", "洗澡"},
            {"电脑", "看"}, {"看", "手机"}, {"我", "去"}, {"去", "看"},
            {"谢谢", "你 宝贝"},
            {"爱", "你"},
            {"喜欢", "你 吃 玩"},
            {"觉得", "这样 不错 好"},
            {"知道", "了 吗"},
            {"明白", "了"},
            {"忘记", "了"},
            {"做", "完 好 了 什么"},
            {"弄", "好 懂 了"},
            {"差不", "多了"},
            {"说得", "对"},
            {"有", "问题 道理 空 钱 时间 意思"},
            {"没什么", "事"},
            {"一", "下 点 个 起 会儿"},
            {"一下", "子"},
            {"一点", "点"},
            {"起", "来 床"},
            {"起来", "了"},
            {"得", "对 到"},
            {"的", "话 时候 东西"},
            {"了", "吗 吧 呢 没"},
            {"吃了", "吗"}, {"睡了", "吗"}, {"好了", "吗"}, {"到了", "吗"},
            {"死", "了"}, {"不好", "用"}, {"好", "用"},
            {"吗", "呢"},
            {"吧", "好"},
            {"呢", "吗"},
            {"嘛", "呢"},
        };
        for (String[] p : pairs) {
            for (String next : p[1].split(" ")) BIGRAM.add(p[0] + "|" + next);
        }
    }

    // 口语常用词:DP 里加成,首字母连打时压过单位/武器/口味等书面词
    private static final java.util.Set<String> COLLOQUIAL = new java.util.HashSet<>(
            java.util.Arrays.asList(("我 你 他 她 它 的 了 是 在 有 和 不 就 都 也 很 还 这 那 个 人 说 话 "
            + "想 去 来 看 吃 喝 睡 玩 买 听 写 打 等 问 知道 觉得 喜欢 谢谢 你好 好的 不是 不要 不能 会 要 "
            + "手机 电脑 时间 时候 东西 事情 朋友 自己 大家 一起 一下 一点 一些 一个 这个 那个 这里 那里 哪里 谁 多少 "
            + "真的 非常 已经 还是 或者 但是 因为 所以 如果 而且 只是 就是 这样 那样 怎么 什么 为什么 可以 没有 应该 现在 "
            + "今天 明天 昨天 晚上 早上 下午 中午 凌晨 宝贝 老婆 输入法 问题 键盘 语音 下载 更新 设置 游戏 视频 照片 "
            + "吃饭 喝水 睡觉 起床 上班 下班 回家 出门 开心 希望 需要 可能 一定 马上 刚才 经常 总是 正在 "
            + "没关系 没问题 怎么办 是吗 对吧 好吧 行吧 谢谢了 你好吗 然后呢 我觉得 我喜欢 喜欢这样 "
            + "下方 上方 前方 后方 左边 右边 里面 外面 "
            + "我是 我在 你的 我的 他的 她的 卡手 卡顿 滑动 顺手 流畅 "
            + "压缩 解压 文件夹 上传 下载 弹窗 浮层 搜索框 工具栏 二维码 验证码 "
            + "好用 不好用 洗澡 到家 安装 打开 关闭 开始 结束 继续 取消 确认 保存 删除 复制 发送 聊天 "
            + "是不是 可不可以 能不能 会不会 要不要 有没有 行不行 好不好 对不对 知不知道 喜不喜欢 想不想 "
            + "累了 饿了 困了 睡了 吃了 喝了 到了 来了 去了 看了 说了 好了 完了 错了 知道了 明白了 可以了 "
            + "真好 好玩 好吃 好看 好听 累死 卡死 闪退 崩溃 发热 耗电 没电 没事 没空 不知道 不清楚 不着急 "
            + "干嘛 在哪 放假 辛苦了 路上小心 慢慢来 别走 快回来 等等我 差不多了 马上就好 还没完").split(" ")));

    // LCCC 二元搭配表(0.0.35):prev -> (next -> 量化加成*10),
    // tools/gen_bigram.py 离线统计对话语料生成,运行时只查表
    private final Map<String, Map<String, Byte>> lcccBigram = new HashMap<>();

    /** 载入 LCCC 二元搭配表 assets/bigram.txt,可选;没载入时只有内置搭配。 */
    public void loadBigrams(InputStream in) throws IOException {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                Map<String, Byte> m = new HashMap<>();
                for (String part : line.substring(tab + 1).split(" ")) {
                    int colon = part.lastIndexOf(':');
                    if (colon <= 0) continue;
                    try {
                        m.put(part.substring(0, colon),
                                Byte.parseByte(part.substring(colon + 1)));
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (!m.isEmpty()) lcccBigram.put(line.substring(0, tab), m);
            }
        }
    }

    /** 载入字级三元 LM assets/trigram.txt,可选;没载入时不重排。 */
    public void loadTrigrams(InputStream in) throws IOException {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab != 2) continue;
                Map<String, Byte> m = new HashMap<>();
                for (String part : line.substring(tab + 1).split(" ")) {
                    int colon = part.lastIndexOf(':');
                    if (colon != 1) continue;
                    try {
                        m.put(part.substring(0, 1),
                                Byte.parseByte(part.substring(colon + 1)));
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (!m.isEmpty()) trigram.put(line.substring(0, 2), m);
            }
        }
    }

    public int trigramSize() {
        return trigram.size();
    }

    /**
     * 三元 LM 重排分:候选整句逐字看「前两字 -> 这字」的增益,
     * 上下文尾巴拼在前面一起算(选完整句再打下一句也吃得到)。
     * 表里没有的三元给小罚(生僻拼凑整句的典型长相),平均后
     * 乘权重并封顶,不许压过学习置顶/精确高分词。
     */
    double lmBoost(String text) {
        if (trigram.isEmpty() || text == null || text.length() < 3) return 0;
        String ctx = context.length() > 2
                ? context.substring(context.length() - 2) : context;
        String seq = ctx + text;
        double sum = 0;
        int n = 0;
        for (int i = Math.max(2, ctx.length()); i < seq.length(); i++) {
            Map<String, Byte> m = trigram.get(seq.substring(i - 2, i));
            Byte q = m == null ? null : m.get(seq.substring(i, i + 1));
            // 前两字在表里却接不上这字,是拼凑的典型长相,罚重些;
            // 前两字本身表外只是没见过,轻罚
            sum += q != null ? q / 10.0 : (m != null ? -0.35 : -0.15);
            n++;
        }
        if (n == 0) return 0;
        double b = lmWeight * sum / n;
        return Math.max(-1.1, Math.min(1.1, b));
    }

    /**
     * 个人短语首字母直达:设置里常用短语按每字读音首字母建
     * 索引(多音字各读音都算,组合上限 64),打首字母串整句
     * 直接出短语,不用去空闲行点。短语改了重新调一次即可。
     */
    public void setPhrases(List<String> phrases) {
        phraseInitials.clear();
        if (phrases == null) return;
        buildReverse();
        for (String phrase : phrases) {
            if (phrase == null) continue;
            String p = phrase.trim();
            if (p.length() < 2 || p.length() > 12) continue;
            List<String> combos = new ArrayList<>();
            combos.add("");
            boolean ok = true;
            for (int i = 0; i < p.length() && ok; i++) {
                List<String> syls = charSyl.get(p.charAt(i));
                if (syls == null || syls.isEmpty()) { ok = false; break; }
                java.util.Set<Character> inits = new java.util.HashSet<>();
                for (String s : syls) inits.add(s.charAt(0));
                List<String> next = new ArrayList<>();
                for (String pre : combos) {
                    for (char c : inits) {
                        next.add(pre + c);
                        if (next.size() >= 64) break;
                    }
                    if (next.size() >= 64) break;
                }
                combos = next;
            }
            if (!ok) continue;
            for (String ini : combos) {
                List<String> list = phraseInitials.computeIfAbsent(
                        ini, k -> new ArrayList<>());
                if (!list.contains(p)) list.add(p);
            }
        }
    }

    private double bigramBoost(String prev, String next, boolean smart) {
        return bigramBoost(prev, next, smart, 1.0);
    }

    /** 二元搭配加成:LCCC 表 + 内置搭配 + 用户选词学到的搭配。
     *  lcccWeight:简拼串 DP 里段多为单字首字母,LCCC 全量加成
     *  会把生僻字对抬过常用词(语料首字母首选 80.6->71),
     *  简拼风格打折用。0.6 折是扩充首字母语料扫出来的:
     *  0.3 时搭配太弱,喜欢/睡觉这类段拼不过想和/时间。 */
    private double bigramBoost(String prev, String next, boolean smart,
                               double lcccWeight) {
        if (!smart || prev == null || prev.isEmpty() || next == null || next.isEmpty()) return 0;
        // 上下文常是整句上屏的尾巴(选整句后 context=整句),
        // 整串查不到搭配就退到尾 2 字、尾 1 字查:「我喜欢」->喜欢/欢,
        // 下一个词仍吃得到搭配,不然整句选完上下文等于没有
        double b = 0;
        int n = 0;
        for (int cut = 0; cut < prev.length() && cut <= 2; cut++) {
            String p = prev.substring(cut == 0 ? 0
                    : Math.max(0, prev.length() - (3 - cut)));
            if (cut > 0 && p.length() >= prev.length()) continue;
            if (BIGRAM.contains(p + "|" + next)) b = Math.max(b, 2.4);
            Map<String, Byte> m = lcccBigram.get(p);
            if (m != null) {
                Byte q = m.get(next);
                if (q != null) b = Math.max(b, q / 10.0 * lcccWeight);
            }
            n = Math.max(n, learned.getOrDefault("@" + p + "\t" + next, 0));
            if (prev.length() <= 2) break;
        }
        if (n > 0) b += 1.0 + 0.6 * Math.log(n);
        // 被动/处置介词后接多字动词短语:不会被压缩/被发现/把门关上;
        // 上下文可能是整段上屏的「不会被」,按尾字判
        boolean prep = prev.endsWith("被") || prev.endsWith("把")
                || prev.endsWith("让") || prev.endsWith("给");
        if (prep && next.length() >= 2) b += 1.2;
        // 程度副词后接谓词/名词短语:极致美味/非常感谢/特别喜欢。
        // 这类书面搭配在 LCCC 对话语料里共现为 0,二元/三元表
        // 全是表外,词频上机制(3.81)又压极致(2.83),不给语法
        // 加成整句首选就是机制美味。prev 可能是整句尾巴,按尾词判
        if (next.length() >= 2 && (prev.endsWith("极致")
                || prev.endsWith("非常") || prev.endsWith("十分")
                || prev.endsWith("特别") || prev.endsWith("相当")
                || prev.endsWith("极其") || prev.endsWith("无比")
                || prev.endsWith("超级") || prev.endsWith("格外")
                || prev.endsWith("异常"))) {
            b = Math.max(b, 1.2);
        }
        // 语气词跟在实词后面:不会吧/睡了吗/到了,吧/吗/呢/嘛 本身词频输给把/马/哪;
        // 介词后面接语气词不成立(被呀),不给加成
        if (b == 0 && !prep && next.length() == 1
                && "吧吗呢嘛啊呀".contains(next)
                && !"吧吗呢嘛啊呀了的".contains(prev)) {
            b = 0.5;
        }
        return b;
    }

    // 叠字串的常用字:lalala/lllllll 想打的是啦啦啦,不是拉拉拉/了了了
    private static final Map<String, String> REPEAT_CHAR = new HashMap<>();
    static {
        REPEAT_CHAR.put("la", "啦");
        REPEAT_CHAR.put("ha", "哈");
        REPEAT_CHAR.put("a", "啊");
        REPEAT_CHAR.put("he", "呵");
        REPEAT_CHAR.put("xi", "嘻");
        REPEAT_CHAR.put("wa", "哇");
        REPEAT_CHAR.put("ya", "呀");
        REPEAT_CHAR.put("ma", "嘛");
        REPEAT_CHAR.put("ne", "呢");
        REPEAT_CHAR.put("l", "啦");
        REPEAT_CHAR.put("h", "哈");
        REPEAT_CHAR.put("w", "哇");
        REPEAT_CHAR.put("x", "嘻");
        REPEAT_CHAR.put("y", "呀");
        REPEAT_CHAR.put("m", "嘛");
        REPEAT_CHAR.put("n", "呢");
    }

    public PinyinEngine(InputStream in) throws IOException {
        List<String> ks = new ArrayList<>();
        List<String[]> ts = new ArrayList<>();
        List<float[]> ss = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                ks.add(line.substring(0, tab));
                String[] parts = line.substring(tab + 1).split(" ");
                String[] texts = new String[parts.length];
                float[] scores = new float[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    int colon = parts[i].lastIndexOf(':');
                    if (colon > 0) {
                        texts[i] = parts[i].substring(0, colon);
                        try {
                            scores[i] = Float.parseFloat(parts[i].substring(colon + 1));
                        } catch (NumberFormatException e) {
                            scores[i] = 0;
                        }
                    } else {
                        texts[i] = parts[i];
                    }
                }
                ts.add(texts);
                ss.add(scores);
            }
        }
        keys = ks.toArray(new String[0]);
        candText = ts.toArray(new String[0][]);
        candScore = ss.toArray(new float[0][]);
        buildIndexes();
    }

    /** 建音节表、单字母首选、简拼索引。词典加载在后台线程,一次建好。 */
    private void buildIndexes() {
        for (int i = 0; i < keys.length; i++) {
            for (int j = 0; j < candText[i].length; j++) {
                if (candText[i][j].length() == 1) {
                    syllables.add(keys[i]);
                    char init = keys[i].charAt(0);
                    Cand cur = initialTop.get(init);
                    if (cur == null || candScore[i][j] > cur.score) {
                        initialTop.put(init,
                                new Cand(candText[i][j], 1, candScore[i][j]));
                    }
                }
            }
        }
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].length() < 2) continue;
            for (int j = 0; j < candText[i].length; j++) {
                if (candText[i][j].length() != 1) continue;
                List<Cand> list = initialChars.computeIfAbsent(
                        keys[i].charAt(0), k -> new ArrayList<>());
                Cand cand = new Cand(candText[i][j], 1, candScore[i][j]);
                // 同字多读音去重保留最高分(旧版先到先得,字母序靠前
                // 的次读音分数会冒充常用度,0.0.30 修)
                boolean dup = false;
                for (int k = 0; k < list.size(); k++) {
                    if (list.get(k).text.equals(cand.text)) {
                        dup = true;
                        if (cand.score > list.get(k).score) list.set(k, cand);
                        break;
                    }
                }
                if (dup) {
                    list.sort(Comparator.comparingDouble(
                            (Cand c) -> c.score).reversed());
                    continue;
                }
                list.add(cand);
                list.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
                if (list.size() > 10) list.remove(list.size() - 1);
            }
        }
        // 简拼:只收常用词,按候选字数把 key 切成等量音节取首字母。
        // 0.0.28:每 key 不只收最高分词——yasuo 只有压缩一个候选却
        // 被 ys 列表上限12挤出,yasl 拼不出压缩了;改收每 key 前8个
        // 候选、列表上限24,先攒后排免得逐个插入排序拖慢加载。
        Map<String, Map<String, Double>> abbrevTmp =
                new java.util.LinkedHashMap<>();
        Map<String, Map<String, Double>> mixedTmp =
                new java.util.LinkedHashMap<>();
        Map<String, List<String>> splitCache = new HashMap<>();
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            if (key.length() < 3 || candText[i].length == 0) continue;
            for (int j = 0; j < Math.min(candText[i].length, 8); j++) {
                int chars = candText[i][j].length();
                if (chars < 2 || chars > 4 || candScore[i][j] < 2.6f) {
                    continue;
                }
                String cacheKey = key + "\u0001" + chars;
                List<String> syls = splitCache.get(cacheKey);
                if (syls == null && !splitCache.containsKey(cacheKey)) {
                    syls = splitSyllables(key, chars);
                    splitCache.put(cacheKey, syls);
                }
                if (syls == null) continue;
                StringBuilder ini = new StringBuilder();
                for (String syl : syls) ini.append(syl.charAt(0));
                String initials = ini.toString();
                if (!initials.equals(key)) {
                    abbrevTmp.computeIfAbsent(initials,
                                    k -> new java.util.LinkedHashMap<>())
                            .merge(candText[i][j], (double) candScore[i][j],
                                    Math::max);
                }
                // 混打两种形:首音节全拼+其余首字母 / 其余首字母+末音节全拼
                String formA = syls.get(0) + initials.substring(1);
                String formB = initials.substring(0, chars - 1)
                        + syls.get(chars - 1);
                // 缩写部分只许辅音首字母:shurfa=输入法啊(shu+rfa)
                // 这类带元音首字母的形会抢正常候选,不收
                boolean iniAok = initials.substring(1).chars()
                        .noneMatch(c -> "aeiou".indexOf(c) >= 0);
                boolean iniBok = initials.substring(0, chars - 1).chars()
                        .noneMatch(c -> "aeiou".indexOf(c) >= 0);
                // 混打只收分够高的常用词,免得索引膨胀拖慢加载
                if (candScore[i][j] < 3.2f) continue;
                String[] forms = {iniAok ? formA : null, iniBok ? formB : null};
                for (String form : forms) {
                    if (form == null || form.length() < 3
                            || form.equals(key)
                            || form.equals(initials)) continue;
                    mixedTmp.computeIfAbsent(form,
                                    k -> new java.util.LinkedHashMap<>())
                            .merge(candText[i][j], (double) candScore[i][j],
                                    Math::max);
                }
            }
        }
        for (Map.Entry<String, Map<String, Double>> e
                : abbrevTmp.entrySet()) {
            List<Cand> list = new ArrayList<>();
            for (Map.Entry<String, Double> c : e.getValue().entrySet()) {
                list.add(new Cand(c.getKey(), e.getKey().length(),
                        c.getValue()));
            }
            list.sort(Comparator.comparingDouble((Cand c) -> c.score)
                    .reversed());
            if (list.size() > 24) list = list.subList(0, 24);
            abbrev.put(e.getKey(), list);
        }
        for (Map.Entry<String, Map<String, Double>> e
                : mixedTmp.entrySet()) {
            List<Cand> list = new ArrayList<>();
            for (Map.Entry<String, Double> c : e.getValue().entrySet()) {
                list.add(new Cand(c.getKey(), e.getKey().length(),
                        c.getValue()));
            }
            list.sort(Comparator.comparingDouble((Cand c) -> c.score)
                    .reversed());
            if (list.size() > 12) list = list.subList(0, 12);
            mixedAbbrev.put(e.getKey(), list);
        }
    }

    /** 把 key 切成恰好 n 个音节,返回首字母串;切不出返回 null。偏好长音节。 */
    private String initialsOf(String key, int n) {
        return initialsOf(key, 0, n, new StringBuilder());
    }

    private String initialsOf(String key, int pos, int left, StringBuilder out) {
        if (left == 0) return pos == key.length() ? out.toString() : null;
        // 剩余长度须够每音节至少 1 字母、至多 6 字母
        int remain = key.length() - pos;
        if (remain < left || remain > left * 6) return null;
        for (int len = Math.min(6, remain - left + 1); len >= 1; len--) {
            String syl = key.substring(pos, pos + len);
            if (!syllables.contains(syl)) continue;
            out.append(syl.charAt(0));
            String r = initialsOf(key, pos + len, left - 1, out);
            if (r != null) return r;
            out.deleteCharAt(out.length() - 1);
        }
        return null;
    }

    public int size() {
        return keys.length;
    }

    /** 懒加载单字全表 assets/chars.txt(每行 音节<TAB>一级<TAB>二级
     *  <TAB>三级<TAB>表外,段内按字频;旧格式两列当一级段)。 */
    public void loadChars(InputStream in) throws IOException {
        Map<String, String[]> table = new HashMap<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] parts = line.split("\t", -1);
                if (parts.length < 2 || parts[0].isEmpty()) continue;
                String[] sections = {"", "", "", ""};
                for (int i = 1; i < parts.length && i <= 4; i++) {
                    sections[i - 1] = parts[i];
                }
                table.put(parts[0], sections);
            }
        }
        charTable = table;
    }

    public boolean charsLoaded() {
        return charTable != null;
    }

    /** 某音节全表单字数(没加载或没这个音节返回 0)。 */
    public int charCount(String syllable) {
        Map<String, String[]> table = charTable;
        if (table == null) return 0;
        String[] sections = table.get(syllable);
        if (sections == null) return 0;
        int n = 0;
        for (String sec : sections) n += sec.codePointCount(0, sec.length());
        return n;
    }

    private static void addChars(List<Cand> out, java.util.Set<String> seen,
                                 String chars, int consumed) {
        for (int i = 0; i < chars.length(); ) {
            int cp = chars.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            i += Character.charCount(cp);
            if (!seen.add(ch + "\u0001" + consumed)) continue;
            out.add(new Cand(ch, consumed, -1 - out.size() * 0.001));
        }
    }

    /**
     * 单音节展开的词区(0.0.30):首音节正好是 py 的词(来了/来说
     * 之于 lai),按分数排,上限 60。le 的前缀词累/类型首音节是
     * lei 不是 le,不进;模糊/简拼候选不进展开。
     */
    private List<Cand> expandedWords(String py) {
        Map<String, Double> best = new HashMap<>();
        int lo = lowerBound(py);
        for (int i = lo; i < keys.length && keys[i].startsWith(py); i++) {
            String rest = keys[i].substring(py.length());
            if (!rest.isEmpty() && !segmentable(rest)) continue;
            // 边界含糊不算首音节是 py:le+isi 其实是 lei+si(累死),
            // le+iaojie 是 liao+jie(了解);yi+an(议案)边界清楚,放行
            if (!rest.isEmpty() && "aeiouv".indexOf(rest.charAt(0)) >= 0
                    && "iuv".indexOf(py.charAt(py.length() - 1)) < 0) {
                continue;
            }
            for (int j = 0; j < candText[i].length; j++) {
                String t = candText[i][j];
                if (t.length() < 2) continue;
                best.merge(t, (double) candScore[i][j], Math::max);
            }
        }
        List<Cand> out = new ArrayList<>();
        for (Map.Entry<String, Double> e : best.entrySet()) {
            out.add(new Cand(e.getKey(), py.length(), e.getValue()));
        }
        out.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
        return out.size() > 60 ? new ArrayList<>(out.subList(0, 60)) : out;
    }

    /**
     * 展开页全部候选(0.0.24,0.0.30 分区重排):
     * - 整串是单音节:通用规范汉字表一级->二级单字在前,词区
     *   (首音节为该音节的词)居中,三级->表外单字垫后。单字
     *   为主、词不抢单字首位;不混智能候选,模糊单字(里/爱
     *   之于 lai)、前缀音节词(累/类型之于 le)、繁体字
     *   (字表生成已滤)都不进前排。
     * - 长串:智能候选在前,其后接首段音节全部单字
     *   (consumed=首段长,选生僻字后剩余拼音继续组词)。
     * 不截断单字,可滚动到底;顶栏两行不用这个,排序不受影响。
     * 全表没加载完时退回智能候选。
     */
    public List<Cand> expandedCandidates(String py) {
        if (py == null || py.isEmpty()) return new ArrayList<>();
        py = py.toLowerCase();
        Map<String, String[]> table = charTable;
        if (table == null) return new ArrayList<>(candidates(py, 120));
        String[] sections = table.get(py);
        List<Cand> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        if (sections != null) {
            addChars(out, seen, sections[0], py.length());
            addChars(out, seen, sections[1], py.length());
            for (Cand c : expandedWords(py)) {
                if (seen.add(c.text + "\u0001" + c.consumed)) out.add(c);
            }
            addChars(out, seen, sections[2], py.length());
            addChars(out, seen, sections[3], py.length());
            return out;
        }
        out.addAll(candidates(py, 120));
        for (Cand c : out) seen.add(c.text + "\u0001" + c.consumed);
        for (int len = Math.min(6, py.length() - 1); len >= 1; len--) {
            String[] head = table.get(py.substring(0, len));
            if (head == null) continue;
            for (String sec : head) addChars(out, seen, sec, len);
            break;
        }
        return out;
    }

    /** 载入选词学习计数("拼音\t词" -> 次数;"@前词\t词" 是搭配学习)。 */
    public void setLearned(Map<String, Integer> map) {
        learned.clear();
        if (map != null) learned.putAll(map);
        rebuildLearnedIndex();
    }

    private void rebuildLearnedIndex() {
        learnedByPy.clear();
        wordUse.clear();
        for (Map.Entry<String, Integer> e : learned.entrySet()) {
            String k = e.getKey();
            int tab = k.indexOf('\t');
            if (tab <= 0 || k.charAt(0) == '@') continue;
            String word = k.substring(tab + 1);
            learnedByPy.computeIfAbsent(k.substring(0, tab),
                    x -> new ArrayList<>()).add(word);
            wordUse.merge(word, e.getValue(), Integer::sum);
        }
    }

    public Map<String, Integer> learned() {
        return new HashMap<>(learned);
    }

    // 语音后纠错用的反查索引,首次用时才建(词典 21 万 key,建一次约几十 ms)
    private volatile Map<Character, List<String>> charSyl;
    private volatile Map<String, Double> wordScores;

    private synchronized void buildReverse() {
        if (charSyl != null) return;
        Map<Character, List<String>> cs = new HashMap<>();
        Map<String, Double> ws = new HashMap<>();
        for (int i = 0; i < keys.length; i++) {
            for (int j = 0; j < candText[i].length; j++) {
                String t = candText[i][j];
                if (t.length() == 1 && syllables.contains(keys[i])) {
                    List<String> list = cs.computeIfAbsent(t.charAt(0),
                            k -> new ArrayList<>());
                    if (!list.contains(keys[i])) list.add(keys[i]);
                } else if (t.length() >= 2) {
                    ws.merge(t, (double) candScore[i][j], Math::max);
                }
            }
        }
        wordScores = ws;
        charSyl = cs;
    }

    /** 单字的全部读音音节(词典没收录返回空表)。 */
    public List<String> charSyllables(char c) {
        buildReverse();
        List<String> list = charSyl.get(c);
        return list == null ? java.util.Collections.emptyList() : list;
    }

    /** 词在词典里的最高分数;不在词典返回负无穷。分数越高越常用。 */
    public double wordScore(String word) {
        buildReverse();
        Double s = wordScores.get(word);
        return s == null ? Double.NEGATIVE_INFINITY : s;
    }

    /** 用户学过的词(选过 >=2 次、2~6 字):{拼音串, 词}。语音纠错热词用。 */
    public List<String[]> learnedWordPinyin() {
        List<String[]> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : learned.entrySet()) {
            if (e.getValue() < 2) continue;
            String k = e.getKey();
            int tab = k.indexOf('\t');
            if (tab <= 0 || k.charAt(0) == '@') continue;
            String py = k.substring(0, tab);
            String word = k.substring(tab + 1);
            if (word.length() < 2 || word.length() > 6) continue;
            if (!py.matches("[a-z]+")) continue;
            out.add(new String[]{py, word});
        }
        return out;
    }

    /** 把拼音串切成恰好 n 个音节;切不出返回 null。 */
    public List<String> splitSyllables(String key, int n) {
        List<String> out = new ArrayList<>();
        return splitSyllables(key, 0, n, out) ? out : null;
    }

    private boolean splitSyllables(String key, int pos, int left, List<String> out) {
        if (left == 0) return pos == key.length();
        int remain = key.length() - pos;
        if (remain < left || remain > left * 6) return false;
        for (int len = Math.min(6, remain - left + 1); len >= 1; len--) {
            String syl = key.substring(pos, pos + len);
            if (!syllables.contains(syl)) continue;
            out.add(syl);
            if (splitSyllables(key, pos + len, left - 1, out)) return true;
            out.remove(out.size() - 1);
        }
        return false;
    }

    /** 用户选了词: 计数+1, 下次同拼音靠前。整句也走这里,下次整句首选。 */
    public int learn(String py, String word) {
        String k = py + "\t" + word;
        int n = learned.getOrDefault(k, 0) + 1;
        learned.put(k, n);
        if (!py.startsWith("@")) {
            wordUse.merge(word, 1, Integer::sum);
            List<String> list = learnedByPy.computeIfAbsent(py,
                    x -> new ArrayList<>());
            if (!list.contains(word)) list.add(word);
            // 跨打法学习:全拼选过的词,首字母打法也记住。
            // 他主力首字母连打,偶尔全拼选一次的词/整句,
            // 下次打首字母不该从零开始。py 能切成与字数等量
            // 音节时取首字母串同步计数(不重复计 wordUse)
            if (word.length() >= 2 && py.length() > word.length()) {
                String ini = initialsOf(py, word.length());
                if (ini != null && !ini.equals(py)) {
                    String ik = ini + "\t" + word;
                    learned.put(ik, learned.getOrDefault(ik, 0) + 1);
                    List<String> il = learnedByPy.computeIfAbsent(ini,
                            x -> new ArrayList<>());
                    if (!il.contains(word)) il.add(word);
                }
            }
        }
        decayLearnedIfNeeded();
        return n;
    }

    /**
     * 学习衰减+上限(豆包弱反馈的本地版):每学满 200 次,
     * 全体计数打七折(整数截断,1 次的清掉),旧习惯慢慢
     * 让位给新习惯,不再只涨不衰;总条数超 8000 时裁掉
     * 次数最低的一批,存盘/加载不无限膨胀。衰减后重建
     * 索引,持久化仍是原来的 Map 格式,不动同步/备份。
     */
    private void decayLearnedIfNeeded() {
        if (++learnSinceDecay < 200 && learned.size() <= 8000) return;
        learnSinceDecay = 0;
        learned.replaceAll((k, v) -> (int) (v * 0.7));
        learned.values().removeIf(v -> v <= 0);
        if (learned.size() > 8000) {
            List<Map.Entry<String, Integer>> all =
                    new ArrayList<>(learned.entrySet());
            all.sort(Map.Entry.comparingByValue());
            int drop = learned.size() - 8000;
            for (int i = 0; i < drop; i++) learned.remove(all.get(i).getKey());
        }
        rebuildLearnedIndex();
    }

    /**
     * 改选负反馈:用户没选首选、选了后面的,说明首选排错了,
     * 轻压它一次(计数-1,压到 0 就忘掉)。只压学过的计数,
     * 词典词频不动——一次改选不该把常用词打入冷宫,多次
     * 改选自然累积。界面在 pickCandidate 时调。
     */
    public void learnNegative(String py, String word) {
        if (py == null || word == null) return;
        String k = py + "\t" + word;
        Integer n = learned.get(k);
        if (n == null) return;
        if (n <= 1) learned.remove(k);
        else learned.put(k, n - 1);
        rebuildLearnedIndex();
    }

    /** 学搭配:prev 后面选了 word,下次 prev 后 word 靠前。 */
    public void learnContext(String prev, String word) {
        if (prev == null || prev.isEmpty() || word == null || word.isEmpty()) return;
        learn("@" + prev, word);
    }

    /** 上一个上屏词(标点/换输入框时传空串清掉)。 */
    public void setContext(String prev) {
        context = prev == null ? "" : prev;
    }

    public void setFuzzy(boolean on) {
        fuzzy = on;
    }

    /**
     * 上排热度加成(0.0.25):个人使用次数为主——同拼音选过次数
     * 权重最高,词的总使用次数也算(别的拼音下常用同样靠前);
     * 口语热词再加一档。下排精准音不走这里(smart=false 返回 0)。
     */
    private double learnBoost(String py, String word, boolean smart) {
        return learnBoost(py, word, smart, 1.0);
    }

    /**
     * scale:DP 分段内打折(0.3)。整句路径分是各段平均,每段
     * 全额学习加成会让单字拼凑(呀+所+了,三段各吃一份)
     * 压过常用词整句(压缩+了,只有一段吃到);精确候选与
     * 整句学习仍全额,选过的词照样靠前。
     */
    private double learnBoost(String py, String word, boolean smart,
                              double scale) {
        if (!smart) return 0;
        int n = learned.getOrDefault(py + "\t" + word, 0);
        int total = wordUse.getOrDefault(word, 0);
        double b = 0;
        if (n > 0) b += 1.4 + 0.9 * Math.log1p(n);
        if (total > n) b += 0.7 * Math.log1p(total - n);
        if (COLLOQUIAL.contains(word)) b += 0.25;
        return b * scale;
    }

    private int indexOf(String key) {
        return Arrays.binarySearch(keys, key);
    }

    /** 某 key 的首选及其分数(含学习加成), 没有返回 null。 */
    private Cand topOf(String key, int consumed, boolean smart) {
        List<Cand> top = topKOf(key, consumed, 1, smart);
        return top.isEmpty() ? null : top.get(0);
    }

    /** 某 key 的前 k 个候选(分数+学习加成),DP 每段看几个不只看首选。 */
    private List<Cand> topKOf(String key, int consumed, int k, boolean smart) {
        return topKOf(key, consumed, k, smart, 1.0);
    }

    private List<Cand> topKOf(String key, int consumed, int k,
                              boolean smart, double boostScale) {
        List<Cand> out = new ArrayList<>();
        int i = indexOf(key);
        if (i < 0) return out;
        // 资产内候选已按分数降序,取前 k 只需扫前一段加学习加成
        // 重排;同拼音学过词时全扫(学过的词可能排在后面靠加成顶上来)。
        // 模糊纠错每打一个字母要查几百个变体 key,全扫全排序是
        // 长串打字延迟的大头
        int scan = learnedByPy.containsKey(key) ? candText[i].length
                : Math.min(candText[i].length, Math.max(k * 4, 24));
        for (int j = 0; j < scan; j++) {
            out.add(new Cand(candText[i][j], consumed,
                    candScore[i][j]
                            + learnBoost(key, candText[i][j], smart,
                                    boostScale)));
        }
        out.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
        return out.size() > k ? new ArrayList<>(out.subList(0, k)) : out;
    }

    /** 上排智能候选:热词 + 个人使用次数 + 上下文搭配,越常用越靠前。 */
    public List<Cand> candidates(String py, int limit) {
        return candidates(py, limit, true);
    }

    /**
     * 下排精准音候选:只收拼音精确匹配(精确词+精确音节分词),
     * 纯音准排序;不带使用次数/上下文/模糊/简拼/前缀补全,
     * 模糊与简拼候选不进下排。无精确匹配时可为空,界面再补位。
     */
    public List<Cand> candidatesPrecise(String py, int limit) {
        return candidates(py, limit, false);
    }

    /** 旧名兼容:等同精准音。 */
    public List<Cand> candidatesDefault(String py, int limit) {
        return candidatesPrecise(py, limit);
    }

    /** 打法判定(0.0.27 两排自适应)。 */
    public enum InputStyle { FULL, INITIALS, MIXED }

    /**
     * 判定打法,要稳、不误判全拼为简拼:整串能切成合法音节
     * 一律全拼(dazi/kashou/xianzai),哪怕它也可能是首字母串;
     * 切不成的串里若含一截全拼(zuixhzy 的 zui、wxihuan 的
     * xihuan、nihaoxh 的 nihao)是混打;其余是首字母/简拼
     * (wxhzy/wjd/nh)。全拼串永不进简拼分工,排序不退步。
     */
    public InputStyle inputStyle(String py) {
        if (py == null || py.isEmpty()) return InputStyle.FULL;
        py = py.toLowerCase();
        if (segmentable(py)) return InputStyle.FULL;
        return hasFullChunk(py) ? InputStyle.MIXED : InputStyle.INITIALS;
    }

    /** 串里有没有一截全拼:首/尾音节(>=2 字母)或中间可切段 >=4。 */
    private boolean hasFullChunk(String py) {
        int n = py.length();
        for (int len = Math.min(6, n - 1); len >= 2; len--) {
            if (syllables.contains(py.substring(0, len))) return true;
            if (syllables.contains(py.substring(n - len))) return true;
        }
        for (int i = 1; i + 4 < n; i++) {
            for (int len = Math.min(8, n - i - 1); len >= 4; len--) {
                if (segmentable(py.substring(i, i + len))) return true;
            }
        }
        return false;
    }

    /**
     * 第二排候选(0.0.27 按打法自适应),第一排恒为 candidates
     * (热度+使用次数+上下文;首字母/混打时是整句,空格上首选):
     * - 全拼:精准音(现状,不带学习/模糊/简拼);
     * - 混打:精准音段(全拼那截的精确词,分段选后剩余继续);
     * - 首字母/简拼:次优整句在前、首段词在后——整句不对
     *   不用删,点首段词上屏、剩余首字母继续组词。
     * 与第一排露面的去重由界面做;无候选时界面补第一排后续。
     */
    public List<Cand> candidatesRow2(String py, int limit) {
        if (py == null || py.isEmpty() || limit <= 0) return new ArrayList<>();
        py = py.toLowerCase();
        if (inputStyle(py) != InputStyle.INITIALS) {
            return candidatesPrecise(py, limit);
        }
        List<Cand> pool = candidates(py, Math.max(limit * 3, 60));
        List<Cand> whole = new ArrayList<>();
        List<Cand> heads = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Cand c : pool) {
            if (c.text.equals(py)) continue; // 原字母兜底不进第二排
            if (!seen.add(c.text + "\u0001" + c.consumed)) continue;
            if (c.consumed >= py.length()) whole.add(c);
            else heads.add(c);
        }
        // 首段词吃得越长越靠前(一次选掉一截),同长按分数
        heads.sort(Comparator.comparingInt((Cand c) -> c.consumed).reversed()
                .thenComparing(Comparator.comparingDouble(
                        (Cand c) -> c.score).reversed()));
        List<Cand> out = new ArrayList<>(whole);
        out.addAll(heads);
        return out.size() > limit
                ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    private List<Cand> candidates(String py, int limit, boolean smart) {
        Map<String, Cand> out = new LinkedHashMap<>();
        if (py == null || py.isEmpty()) return new ArrayList<>();
        py = py.toLowerCase();

        // 1) 主候选池:学习整句 + 精确 + DP 整句(多条) + 简拼 + 模糊/错字,
        // 统一按分数排(上下文搭配加成计入),不再分层硬压。
        List<Cand> primary = new ArrayList<>();
        List<String> learnedWords = smart ? learnedByPy.get(py) : null;
        if (learnedWords != null) {
            for (String w : learnedWords) {
                int n = learned.getOrDefault(py + "\t" + w, 0);
                // 选过的整句同串下次置顶第一排(0.0.27 首字母整句
                // 学习):分数压过一切词典/DP 候选,空格直接上它
                primary.add(new Cand(w, py.length(), 6.2 + 0.5 * Math.log(Math.max(1, n))));
            }
        }
        // 个人短语首字母直达路:打短语每字首字母整句出短语;
        // 还差 1-2 个字母时也出(联想补全),分低一档不抢精确词
        if (smart && py.length() >= 2 && !phraseInitials.isEmpty()) {
            List<String> exactPhrase = phraseInitials.get(py);
            if (exactPhrase != null) {
                for (String p : exactPhrase) {
                    primary.add(new Cand(p, py.length(), 6.0));
                }
            } else if (py.length() >= 3) {
                for (Map.Entry<String, List<String>> en
                        : phraseInitials.entrySet()) {
                    if (en.getKey().length() > py.length()
                            && en.getKey().length() <= py.length() + 2
                            && en.getKey().startsWith(py)) {
                        for (String p : en.getValue()) {
                            primary.add(new Cand(p, py.length(), 5.0));
                        }
                    }
                }
            }
        }
        int exact = indexOf(py);
        if (exact >= 0) {
            for (int j = 0; j < candText[exact].length; j++) {
                String t = candText[exact][j];
                primary.add(new Cand(t, py.length(),
                        candScore[exact][j] + learnBoost(py, t, smart)
                                + bigramBoost(context, t, smart)));
            }
        }
        if (smart && py.length() == 1) {
            // 单字母首字母(0.0.30):常用单字优先。旧版单字母只有
            // 前缀补全,按字母序扫前 400 个 key,wa/da 开头的词
            // (外面/打包)把 wo/de 的我/的得地挤得没影——w 出外、
            // d 出大。initialChars 本就是每首字母常用单字前 10,
            // 直接进主池按分数排,前缀词只能垫后。
            List<Cand> singles = initialChars.get(py.charAt(0));
            if (singles != null) {
                for (Cand c : singles) {
                    primary.add(new Cand(c.text, 1,
                            c.score + learnBoost(py, c.text, smart)
                                    + bigramBoost(context, c.text, smart)));
                }
            }
        }
        if (py.length() >= 2) {
            double exactTop0 = -1e9;
            for (Cand c : primary) exactTop0 = Math.max(exactTop0, c.score);
            // 多路召回:DP 整句多召回几条进池,靠三元重排选,
            // 不再只拿前 3 条——正确整句常排在 DP 第 4-10 位
            for (Cand c : segmentList(py, smart ? 10 : 3, smart)) {
                if (exactTop0 >= 4.5 && c.score > exactTop0 - 0.1) {
                    c = new Cand(c.text, c.consumed, exactTop0 - 0.1);
                }
                primary.add(c);
            }
            Cand rep = repeated(py, smart);
            if (rep != null) {
                double exactTop1 = -1e9;
                for (Cand c : primary) exactTop1 = Math.max(exactTop1, c.score);
                if (exactTop1 >= 4.5 && rep.score > exactTop1 - 0.1) {
                    rep = new Cand(rep.text, rep.consumed, exactTop1 - 0.1);
                }
                primary.add(rep);
            }
        }
        if (smart && exact < 0 && py.length() >= 3) {
            // 整串混打:xzai=现在(x+zai)、nhao=你好(n+hao)
            List<Cand> mixed = mixedAbbrev.get(py);
            if (mixed != null) {
                for (Cand c : mixed) {
                    primary.add(new Cand(c.text, py.length(),
                            c.score + learnBoost(py, c.text, smart)
                                    + bigramBoost(context, c.text, smart)
                                    + (COLLOQUIAL.contains(c.text)
                                            ? 0.7 : 0) - 0.3));
                }
            }
        }
        if (smart && exact < 0 && py.length() >= 2) {
            List<Cand> hit = abbrev.get(py);
            if (hit != null) {
                for (Cand c : hit) {
                    primary.add(new Cand(c.text, py.length(),
                            c.score + learnBoost(py, c.text, smart)
                                    + bigramBoost(context, c.text, smart)
                                    // 口语词压过同简拼的界面/书面词
                                    // (xh 喜欢 > 下滑,jt 今天 > 截图)
                                    + (smart && COLLOQUIAL.contains(c.text)
                                            ? 0.7 : 0)));
                }
            }
        }
        if (smart && fuzzy && py.length() >= 2) {
            // 精确候选已经很好时,模糊/错字只垫后,不许抢首选(xiexie→些些)
            double exactTop = -1e9;
            for (Cand c : primary) exactTop = Math.max(exactTop, c.score);
            boolean abbrevStyle = !py.matches(".*[aeiou].*");
            for (Cand c : fuzzyCandidates(py)) {
                if (abbrevStyle && c.text.length() >= 3
                        && c.consumed == py.length()) continue;
                if (exactTop >= 4.0 && c.score > exactTop - 0.2) {
                    c = new Cand(c.text, c.consumed, exactTop - 0.2);
                }
                primary.add(c);
            }
        }
        // 重排(豆包级联的本地版):各路召回先按文本去重留最高分,
        // 整串候选再过字级三元 LM 调整——像人话的整句加分,
        // 生僻拼凑减分。学习置顶(>=6.2)与短语直达(6.0)不调,
        // 用户明确选过/设过的东西不许被模型压下去
        if (smart && !trigram.isEmpty()) {
            Map<String, Cand> dedup = new LinkedHashMap<>();
            for (Cand c : primary) {
                String key = c.text + "\u0001" + c.consumed;
                Cand old = dedup.get(key);
                if (old == null || c.score > old.score) dedup.put(key, c);
            }
            primary = new ArrayList<>();
            for (Cand c : dedup.values()) {
                if (c.consumed == py.length() && c.text.length() >= 3
                        && c.score < 6.0) {
                    c = new Cand(c.text, c.consumed,
                            c.score + lmBoost(c.text));
                }
                primary.add(c);
            }
        }
        primary.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
        for (Cand c : primary) {
            out.putIfAbsent(c.text, c);
            if (out.size() >= limit) return trim(out, limit);
        }

        // 4) 首段候选: 前缀词/字/简拼, 选了只吃掉前面一段, 剩下继续组词。
        // 切不干净的长串靠它一步步往前走,不空白。
        if (py.length() >= 2) {
            for (int len = Math.min(py.length() - 1, 12); len >= 1; len--) {
                String head = py.substring(0, len);
                List<Cand> heads = new ArrayList<>();
                int hi = indexOf(head);
                if (hi >= 0) {
                    for (int j = 0; j < Math.min(candText[hi].length, 6); j++) {
                        String t = candText[hi][j];
                        if (t.length() < 2 && len > 3) continue;
                        heads.add(new Cand(t, len,
                                candScore[hi][j] + learnBoost(head, t, smart)));
                    }
                } else if (smart && len >= 2 && abbrev.containsKey(head)) {
                    for (Cand c : abbrev.get(head)) {
                        heads.add(new Cand(c.text, len, c.score - 0.5));
                        if (heads.size() >= 2) break;
                    }
                } else if (smart && len == 1 && initialTop.containsKey(head.charAt(0))) {
                    Cand c = initialTop.get(head.charAt(0));
                    heads.add(new Cand(c.text, 1, c.score - 2.0));
                }
                heads.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
                for (int h = 0; h < Math.min(heads.size(), 2); h++) {
                    Cand c = heads.get(h);
                    boolean dupText = false; // 同字已以更长段出现就别重复
                    for (Cand o : out.values()) {
                        if (o.text.equals(c.text)) { dupText = true; break; }
                    }
                    if (dupText) continue;
                    out.putIfAbsent(c.text + "\u0001" + c.consumed, c);
                }
                if (out.size() >= limit) return trim(out, limit);
            }
        }

        // 5) 前缀补全(只上排):按各自首选分数排,只补在后面;
        // 下排精准音不收没打完的音,不补全
        if (smart && out.size() < limit) {
            List<Cand> comp = new ArrayList<>();
            int lo = lowerBound(py);
            for (int i = lo; i < keys.length && i < lo + 400; i++) {
                if (!keys[i].startsWith(py)) break;
                if (keys[i].length() == py.length()) continue;
                Cand top = topOf(keys[i], py.length(), smart);
                if (top != null) comp.add(top);
            }
            comp.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
            for (Cand c : comp) {
                out.putIfAbsent(c.text, c);
                if (out.size() >= limit) break;
            }
        }
        // 6) 原字母兜底(只上排):切不干净也永不空白;
        // 下排无精确音就空着,界面用上排后续补位
        if (smart && out.size() < limit) {
            out.putIfAbsent(py, new Cand(py, py.length(), -10));
        }
        return trim(out, limit);
    }

    private List<Cand> trim(Map<String, Cand> out, int limit) {
        List<Cand> list = new ArrayList<>(out.values());
        return list.size() > limit ? list.subList(0, limit) : list;
    }

    private int lowerBound(String py) {
        int i = Arrays.binarySearch(keys, py);
        return i >= 0 ? i : -i - 1;
    }

    /** DP 路径:分数 + 上一位置/名次 + 本段词,用于 k-best 回溯。
     *  lastInitial:本段是单辅音首字母段时的字母,否则 0——
     *  下一段若以元音开头且拼回去是完整音节(h+ai=hai),
     *  那是把完整音节拆碎了,要罚(见 segmentList)。 */
    private static final class Path {
        final double score;
        final int fromPos;
        final int fromRank;
        final String word;
        final int parts;
        final char lastInitial;

        Path(double score, int fromPos, int fromRank, String word, int parts) {
            this(score, fromPos, fromRank, word, parts, (char) 0);
        }

        Path(double score, int fromPos, int fromRank, String word, int parts,
             char lastInitial) {
            this.score = score;
            this.fromPos = fromPos;
            this.fromRank = fromRank;
            this.word = word;
            this.parts = parts;
            this.lastInitial = lastInitial;
        }
    }

    /**
     * k-best DP 分词整句(0.0.21):每段看前 4 个候选而不是只看首选,
     * 转移分 = 词分 + 二元搭配加成 - 段惩罚,出最多 k 条整句候选。
     * 简拼/单字母段重罚,只在全拼切不完时兜底,不抢正常全拼
     * (旧版 zhenhao 被切成 这你好奥 就是它们抢的)。
     */
    private static final java.util.Set<String> SYLLABLES = buildSyllables();

    private static java.util.Set<String> buildSyllables() {
        String[] initials = {"", "b", "p", "m", "f", "d", "t", "n", "l", "g", "k", "h",
                "j", "q", "x", "zh", "ch", "sh", "r", "z", "c", "s", "y", "w"};
        String[] finals = {"a", "o", "e", "ai", "ei", "ao", "ou", "an", "en", "ang",
                "eng", "ong", "i", "ia", "ie", "iao", "iu", "ian", "in", "iang", "ing",
                "iong", "u", "ua", "uo", "uai", "ui", "uan", "un", "uang", "ueng",
                "v", "ve", "van", "vn", "er"};
        java.util.Set<String> set = new java.util.HashSet<>();
        for (String i : initials) for (String f : finals) set.add(i + f);
        return set;
    }

    private static boolean segmentable(String py) {
        int n = py.length();
        boolean[] ok = new boolean[n + 1];
        ok[0] = true;
        for (int i = 0; i < n; i++) {
            if (!ok[i]) continue;
            for (int len = 1; len <= 6 && i + len <= n; len++) {
                if (SYLLABLES.contains(py.substring(i, i + len))) ok[i + len] = true;
            }
        }
        return ok[n];
    }

    /** 最少音节数,切不成返回 -1。段对齐判用:一段字母若能切成
     *  比词字数少的音节(hai=1 音节却出很爱 2 字),说明词的
     *  音节边界和用户打的字母对不齐,是混打形藏进了完整音节。 */
    private static int minSyllables(String py) {
        int n = py.length();
        int[] dp = new int[n + 1];
        java.util.Arrays.fill(dp, Integer.MAX_VALUE);
        dp[0] = 0;
        for (int i = 0; i < n; i++) {
            if (dp[i] == Integer.MAX_VALUE) continue;
            for (int len = 1; len <= 6 && i + len <= n; len++) {
                if (SYLLABLES.contains(py.substring(i, i + len))) {
                    dp[i + len] = Math.min(dp[i + len], dp[i] + 1);
                }
            }
        }
        return dp[n] == Integer.MAX_VALUE ? -1 : dp[n];
    }

    /** 段尾的单首字母:段形如 全拼音节+首字母尾巴(yeh=ye+h
     *  也会、yas=ya+s 压缩、ky 纯首字母),且字数正好对得上
     *  (音节数+尾巴字母数=字数),返回尾巴末字母,否则 0。
     *  下一段以元音开头且拼回去是完整音节时按拆碎罚——
     *  yehaik 的也会+爱看(yeh+aik)就是这么绕过 h+ai 的。 */
    private static char trailingInitial(String piece, int wordLen) {
        int cut = piece.length();
        while (cut > 0 && "aeiou".indexOf(piece.charAt(cut - 1)) < 0) cut--;
        if (cut == piece.length()) return 0;
        int syl = cut == 0 ? 0 : minSyllables(piece.substring(0, cut));
        if (syl < 0) return 0;
        return syl + (piece.length() - cut) == wordLen
                ? piece.charAt(piece.length() - 1) : 0;
    }

    List<Cand> segmentList(String py, int k, boolean smart) {
        int n = py.length();
        // 简拼风格:整串切不成合法音节(xhzy/dwyx/zuixhzy)。
        // 全拼串里单字母首字母段禁用,否则 xianzai 会被切成 西啊你在爱。
        boolean abbrevStyle = !segmentable(py);
        List<List<Path>> dp = new ArrayList<>();
        for (int i = 0; i <= n; i++) dp.add(new ArrayList<>());
        dp.get(0).add(new Path(0, -1, -1, smart ? context : "", 0));
        Map<String, List<Cand>> pieceCache = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (dp.get(i).isEmpty()) continue;
            int maxLen = Math.min(16, n - i);
            for (int len = 1; len <= maxLen; len++) {
                String piece = py.substring(i, i + len);
                boolean consonantCtx = abbrevStyle;
                String cacheKey = len == 1 ? piece + (consonantCtx ? "1" : "0") : piece;
                List<Cand> options = pieceCache.get(cacheKey);
                if (options == null) {
                    options = new ArrayList<>();
                    // DP 段内学习加成打折,防单字拼凑各吃一份压常用词;
                    // 简拼/混打/单首字母段同样带(0.3 折),否则用户
                    // 常打的还/可以 在 yhky 这类首字母串里吃不到学习,
                    // 排序和全拼时两张皮
                    options.addAll(topKOf(piece, len, 6, smart, 0.3));
                    // 简拼段只在简拼风格串里用(0.0.22):全拼串里放行
                    // 会被 sh=时候 这类首字母段抢切分,kashou 拼出
                    // 卡时候藕(ka+sh+ou)压过卡手
                    if (smart && options.isEmpty() && abbrevStyle && len >= 2
                            && !piece.equals("ng")
                            && abbrev.containsKey(piece)) {
                        // 简拼词段:首字母连打的主力,但长简拼词(相互作用 xhzy)
                        // 不能靠少分段抢掉 喜欢+这样,字母越长罚越多
                        double pen = 2.6 + 3.2 * Math.max(0, len - 2);
                        // 多看几个(0.0.22):热词进简拼索引后,觉得这类
                        // 口语词会被截断等挤出前 4,wjd 就拼不出我觉得
                        List<Cand> sorted = new ArrayList<>(abbrev.get(piece));
                        sorted.sort(Comparator.comparingDouble(
                                (Cand a) -> a.score
                                        + (smart && COLLOQUIAL.contains(a.text)
                                                ? 1.2 : 0)).reversed());
                        int added = 0;
                        for (Cand a : sorted) {
                            options.add(new Cand(a.text, len, a.score - pen
                                    + learnBoost(piece, a.text, smart, 0.3)));
                            // 0.0.28 多看几个:压缩这类分不高但常用的词
                            // 在 ys 里排不进前6,yasl 就拼不出压缩了
                            if (++added >= 12) break;
                        }
                    }
                    // 混打段(0.0.28):yas=压缩(ya+s),yasl 靠它拼压缩了;
                    // 只在简拼风格串里用,全拼串不抢正常切分
                    if (smart && abbrevStyle && len >= 3
                            && mixedAbbrev.containsKey(piece)) {
                        double pen = 1.6 + 0.8 * Math.max(0, len - 3);
                        int added = 0;
                        for (Cand a : mixedAbbrev.get(piece)) {
                            boolean dup = false;
                            for (Cand o : options) {
                                if (o.text.equals(a.text)) { dup = true; break; }
                            }
                            if (dup) continue;
                            options.add(new Cand(a.text, len, a.score - pen
                                    + learnBoost(piece, a.text, smart, 0.3)));
                            if (++added >= 6) break;
                        }
                    }
                    if (smart && len == 1 && consonantCtx
                            && "aeiou".indexOf(piece.charAt(0)) < 0
                            && initialChars.containsKey(piece.charAt(0))) {
                        // 单辅音字母=某字首字母(我想你 wxn),给前4个常用字靠搭配选
                        options.clear();
                        for (Cand a : initialChars.get(piece.charAt(0))) {
                            options.add(new Cand(a.text, 1, a.score - 2.2
                                    + learnBoost(piece, a.text, smart, 0.3)));
                        }
                    }
                    pieceCache.put(cacheKey, options);
                }
                if (options.isEmpty()) continue;
                int pieceSyl = minSyllables(piece);
                char[] optInitials = new char[options.size()];
                if (abbrevStyle) {
                    for (int oi = 0; oi < options.size(); oi++) {
                        optInitials[oi] = trailingInitial(piece,
                                options.get(oi).text.length());
                    }
                }
                List<Path> target = dp.get(i + len);
                for (int rank = 0; rank < dp.get(i).size(); rank++) {
                    Path prev = dp.get(i).get(rank);
                    for (int oi = 0; oi < options.size(); oi++) {
                        Cand opt = options.get(oi);
                        // 单字母首字母段(等我一下的 d/w)惩罚轻,单字母音节(a/e/o)重罚
                        double penalty = (len == 1 && consonantCtx) ? 4.4
                                : 4.0 - (opt.text.length() - 1) * 2.6
                                + (opt.text.length() == 1 ? 1.0 : 0)
                                // 全拼单字段再加罚:有常用多字词切法时
                                // 不让单字拼凑(呀所了)抢整句
                                + (opt.text.length() == 1 && len >= 2
                                        ? 1.0 : 0)
                                + (len == 1 && opt.text.length() == 1 ? 3.0 : 0)
                                // 低分单字(藕/鏂/艘这类)再罚一档,
                                // 整句拼接时不让生僻字抢常用词
                                + (opt.text.length() == 1 && opt.score < 3.4
                                        ? (3.4 - opt.score) * 1.5 : 0);
                        // 单元音段跟在辅音字母后基本不成立:yasl 切成
                        // 有+啊+说了、shurfa 切成输入法+啊 就是它抢的;
                        // 全拼后(nihaoa 的 a 前是元音)仍可作语气词
                        if (len == 1 && i > 0
                                && "aeiou".indexOf(piece.charAt(0)) >= 0
                                && "aeiou".indexOf(py.charAt(i - 1)) < 0) {
                            penalty += 4.5;
                        }
                        // 全拼串里 n/m/ng 嗯段不成立:tanchuang 切成
                        // 他+嗯+床 就是它抢的(0.0.27 真机他嗯出啊嗯);
                        // 单独打 n/ng 出嗯走精确候选,不受影响
                        if (!abbrevStyle && n > 2
                                && (piece.equals("n") || piece.equals("m")
                                        || piece.equals("ng"))) {
                            penalty += 4.0;
                        }
                        // 语气词段只该在句尾:句中啊/呀/哦/嗯抢切分
                        // 拼出他嗯出啊嗯这类垃圾,句中重罚
                        if (opt.text.length() == 1 && i + len < n
                                && "啊呀哦嗯呃哎唉哼呣唔".contains(opt.text)) {
                            penalty += 3.0;
                        }
                        if (abbrevStyle && len == 1 && i + len < n
                                && "吧吗呢嘛".contains(opt.text)) {
                            penalty += 1.2;
                        }
                        // 完整音节优先于拆碎(真机 yehaiky 首选曾是
                        // 也很爱可以):上一段是单辅音首字母、这一段
                        // 以元音开头,且拼回去正好是完整音节
                        // (h+ai=hai),说明把用户打全的音节拆成了
                        // 首字母+韵母,重罚。混打的正道是全拼段在前、
                        // 首字母在后(hai+k),或首字母后接辅音开头的
                        // 全拼段(n+hao),都不受影响;真想打 h+ai
                        // (很爱)时靠学习/搭配仍可顶上来,只是不抢
                        // 完整音节的切法。
                        if (prev.lastInitial != 0 && len >= 2
                                && "aeiou".indexOf(piece.charAt(0)) >= 0) {
                            for (int pl = Math.min(5, len); pl >= 2; pl--) {
                                String head = piece.substring(0, pl);
                                if (SYLLABLES.contains(head)
                                        && SYLLABLES.contains(
                                                prev.lastInitial + head)) {
                                    penalty += 9.0;
                                    break;
                                }
                            }
                        }
                        // 段对齐(同上真机案例的另一半):混打段
                        // hai=很爱(h+ai)藏在一段里,段边界看着
                        // 对齐,词内音节却和字母对不齐——hai 是
                        // 1 个完整音节,很爱是 2 个字。段字母能切
                        // 成的音节数少于词字数就罚,完整音节优先
                        // 出它自己的字(还)。简拼段 ky 切不成音节,
                        // 不受影响;精确词字数=音节数,也不受影响。
                        if (pieceSyl > 0 && opt.text.length() > pieceSyl) {
                            penalty += 9.0 * (opt.text.length() - pieceSyl);
                        }
                        double s = prev.score + opt.score - penalty
                                + (smart && COLLOQUIAL.contains(opt.text)
                                        && (len == 1 || indexOf(piece) < 0) ? 1.2 : 0)
                                + bigramBoost(prev.word, opt.text, smart,
                                        abbrevStyle ? 0.6 : 1.0)
                                + (smart && i + len == n && opt.text.length() == 1
                                        && "吗呢吧嘛".contains(opt.text)
                                        ? 2.0 : 0);
                        target.add(new Path(s, i, rank, opt.text,
                                prev.parts + 1, optInitials[oi]));
                    }
                }
                // 每位置只留前 6 条且同词去重,防路径爆炸。
                // 按平均每段分剪枝,不按原始总分:总分随段数涨
                // (每段净加成为正),多段拼凑路径会把少段的
                // 正确路径(也还+可以)挤出保留集,最后按平均分
                // 排名时它已经没了(yehaiky 学习污染下实测)。
                target.sort(Comparator.comparingDouble(
                        (Path p) -> p.score / Math.max(1, p.parts)).reversed());
                List<Path> kept = new ArrayList<>();
                java.util.Set<String> seenWord = new java.util.HashSet<>();
                for (Path p : target) {
                    if (!seenWord.add(p.word + "@" + p.fromPos)) continue;
                    kept.add(p);
                    if (kept.size() >= 6) break;
                }
                dp.set(i + len, kept);
            }
        }
        List<Cand> out = new ArrayList<>();
        java.util.Set<String> seenText = new java.util.HashSet<>();
        // 先全量回溯再按平均分排序取前 k:dp 末位顺序是剪枝序,
        // 直接截前 k 会把平均分更高的少段路径截掉
        for (int rank = 0; rank < dp.get(n).size(); rank++) {
            Path p = dp.get(n).get(rank);
            if (p.parts < 2) continue;
            List<String> parts = new ArrayList<>();
            Path cur = p;
            boolean ok = true;
            while (cur.fromPos > 0) {
                parts.add(0, cur.word);
                List<Path> prevList = dp.get(cur.fromPos);
                if (cur.fromRank >= prevList.size()) { ok = false; break; }
                cur = prevList.get(cur.fromRank);
            }
            if (!ok) continue;
            parts.add(0, cur.word);
            String text = String.join("", parts);
            if (!seenText.add(text)) continue;
            // 归一化成与词分可比的量级:平均每段得分 + 段数惩罚已在转移里
            double score = p.score / p.parts + 2.2;
            out.add(new Cand(text, n, score));
        }
        out.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
        return out.size() > k ? new ArrayList<>(out.subList(0, k)) : out;
    }

    /**
     * 模糊音近 + 错字纠正:规则组按 Rime 朙月拼音 spelling algebra
     * 模糊音模块(只学规则组,不抄代码):zh/z、ch/c、sh/s、n/l、
     * r/l、hu/fu(f/h)、in/ing、an/ang、en/eng、ian/iang、uan/uang、
     * eng/ong(唇音)、ü/u(v/u)。变体查精确词/整句,扣分垫后,
     * 精确候选好时不抢首选;双模糊(句中两处)也出,多扣一档。
     * 漏/多字母、相邻打反只查精确词。
     */
    /** 一步模糊变体:变体串 -> 扣分。声母类只在音节开头位置换
     *  (串首或元音后),韵母类任意位置。 */
    private Map<String, Double> fuzzyVariants(String py) {
        Map<String, Double> out = new LinkedHashMap<>();
        String[][] swaps = {
            {"zh", "z"}, {"ch", "c"}, {"sh", "s"},
            {"ing", "in"}, {"ang", "an"}, {"eng", "en"},
            {"iang", "ian"}, {"uang", "uan"},
        };
        String[][] swapsRev = {
            {"in", "ing"}, {"an", "ang"}, {"en", "eng"},
            {"ian", "iang"}, {"uan", "uang"},
        };
        for (String[][] group : new String[][][]{swaps, swapsRev}) {
            for (String[] sw : group) {
                int idx = 0;
                while ((idx = py.indexOf(sw[0], idx)) >= 0) {
                    if (sw[0].length() == 2 && idx + 2 < py.length()
                            && py.charAt(idx + 2) == 'g') { idx++; continue; }
                    if (sw[0].equals("ian") && idx + 3 < py.length()
                            && py.charAt(idx + 3) == 'g') { idx++; continue; }
                    out.putIfAbsent(py.substring(0, idx) + sw[1]
                            + py.substring(idx + sw[0].length()), 0.55);
                    idx++;
                }
            }
        }
        // z/c/s -> zh/ch/sh:后面跟元音才是声母位
        for (int i = 0; i + 1 < py.length(); i++) {
            char c = py.charAt(i);
            if ((c == 'z' || c == 'c' || c == 's')
                    && "aeiou".indexOf(py.charAt(i + 1)) >= 0
                    && (i == 0 || "aeioun".indexOf(py.charAt(i - 1)) >= 0)) {
                out.putIfAbsent(py.substring(0, i) + c + "h"
                        + py.substring(i + 1), 0.55);
            }
        }
        // 声母互换 n/l、r/l、f/h、s/z:音节开头(串首或元音/n 后)
        for (int i = 0; i < py.length(); i++) {
            char c = py.charAt(i);
            boolean initial = i == 0
                    || "aeiouvn".indexOf(py.charAt(i - 1)) >= 0;
            if (!initial) continue;
            String alts = null;
            if (c == 'n') alts = "l";
            else if (c == 'l') alts = "nr";
            else if (c == 'r') alts = "l";
            else if (c == 'f') alts = "h";
            else if (c == 'h' && (i == 0
                    || "zcs".indexOf(py.charAt(i - 1)) < 0)) alts = "f";
            else if (c == 's') alts = "z";
            else if (c == 'z') alts = "s";
            if (alts == null) continue;
            for (char a : alts.toCharArray()) {
                out.putIfAbsent(py.substring(0, i) + a
                        + py.substring(i + 1), 0.65);
            }
            // hu<->fu 组(朙月 hu_f_buhun):hui<->fei、hua<->fa、huo<->fo
            if (py.startsWith("hu", i) && i + 2 < py.length()) {
                char v = py.charAt(i + 2);
                if (v == 'i' || v == 'n') {
                    out.putIfAbsent(py.substring(0, i) + "fe"
                            + py.substring(i + 2), 0.65);
                } else if (v == 'a' || v == 'o') {
                    out.putIfAbsent(py.substring(0, i) + "f"
                            + py.substring(i + 2), 0.65);
                }
            }
            if (c == 'f' && i + 1 < py.length()) {
                char v = py.charAt(i + 1);
                if (v == 'a' || v == 'o') {
                    out.putIfAbsent(py.substring(0, i) + "hu"
                            + py.substring(i + 1), 0.65);
                }
            }
            if (py.startsWith("fe", i) && i + 2 < py.length()
                    && (py.charAt(i + 2) == 'i' || py.charAt(i + 2) == 'n')) {
                out.putIfAbsent(py.substring(0, i) + "hu"
                        + py.substring(i + 2), 0.65);
            }
        }
        // ü/u:v<->u(n/l/j/q/x/y 后),nue<->nve
        for (int i = 1; i < py.length(); i++) {
            char c = py.charAt(i);
            if ("nljqxy".indexOf(py.charAt(i - 1)) < 0) continue;
            if (c == 'u') {
                out.putIfAbsent(py.substring(0, i) + 'v'
                        + py.substring(i + 1), 0.5);
            } else if (c == 'v') {
                out.putIfAbsent(py.substring(0, i) + 'u'
                        + py.substring(i + 1), 0.5);
            }
        }
        // eng/ong 唇音:beng<->bong、meng<->mong、feng<->fong
        for (String[] sw : new String[][]{{"eng", "ong"}, {"ong", "eng"}}) {
            int idx = 0;
            while ((idx = py.indexOf(sw[0], idx)) >= 0) {
                if (idx > 0 && "bpmf".indexOf(py.charAt(idx - 1)) >= 0) {
                    out.putIfAbsent(py.substring(0, idx) + sw[1]
                            + py.substring(idx + 3), 0.7);
                }
                idx++;
            }
        }
        out.remove(py);
        return out;
    }

    List<Cand> fuzzyCandidates(String py) {
        Map<String, Cand> found = new LinkedHashMap<>();
        Map<String, Double> variants = fuzzyVariants(py);
        // 双模糊:一步变体再换一处(句中两处模糊音),多扣一档,限量防爆
        if (py.length() >= 6) {
            Map<String, Double> two = new LinkedHashMap<>();
            for (Map.Entry<String, Double> e : variants.entrySet()) {
                for (Map.Entry<String, Double> e2
                        : fuzzyVariants(e.getKey()).entrySet()) {
                    if (e2.getKey().equals(py)) continue;
                    two.merge(e2.getKey(), e.getValue() + e2.getValue() + 0.35,
                            Math::min);
                    if (two.size() >= 80) break;
                }
                if (two.size() >= 80) break;
            }
            for (Map.Entry<String, Double> e : two.entrySet()) {
                variants.merge(e.getKey(), e.getValue(), Math::min);
            }
        }
        // 变体按扣分升序,整句 DP 只给扣分最低的前 8 个变体做:
        // 长串变体几十个,逐个跑 DP 是延迟大头,扣分高的变体
        // 整句本来也排不进前列
        List<Map.Entry<String, Double>> sortedVariants =
                new ArrayList<>(variants.entrySet());
        sortedVariants.sort(Map.Entry.comparingByValue());
        int segDone = 0;
        for (Map.Entry<String, Double> e : sortedVariants) {
            String v = e.getKey();
            double pen = e.getValue();
            for (Cand c : topKOf(v, py.length(), 2, true)) {
                addFuzzy(found, c, pen + (c.score >= 5.0 ? 0 : 0.35));
            }
            // 模糊整句只对能切成合法音节的变体做:切不成的变体会靠
            // 简拼段拼出垃圾整句。扣分按变体档位,不再一刀切重罚,
            // 句中一处模糊的整句能顶上来(wozidaole->我知道了)
            if (v.length() >= 5 && segDone < 8 && segmentable(v)) {
                segDone++;
                for (Cand c : segmentList(v, 1, true)) {
                    addFuzzy(found, new Cand(c.text, py.length(), c.score),
                            pen + 0.9);
                }
            }
        }
        // 错字:多打一字母(删)、漏打一字母(插入 a-z)、相邻打反,只查精确词
        java.util.Set<String> typo = new java.util.LinkedHashSet<>();
        for (int i = 0; i < py.length(); i++) {
            typo.add(py.substring(0, i) + py.substring(i + 1));
            if (i + 1 < py.length()) {
                typo.add(py.substring(0, i) + py.charAt(i + 1) + py.charAt(i)
                        + py.substring(i + 2));
            }
        }
        // 漏打一字母的插入变体有 26*(n+1) 个;长串整串恰好是
        // 词典词的概率极低,超过 12 字母只查删/打反,不查插入
        if (py.length() <= 12) {
            for (int i = 0; i <= py.length(); i++) {
                for (char c = 'a'; c <= 'z'; c++) {
                    typo.add(py.substring(0, i) + c + py.substring(i));
                }
            }
        }
        for (String v : typo) {
            if (v.length() < 2 || v.equals(py)) continue;
            for (Cand c : topKOf(v, py.length(), 1, true)) {
                if (c.score >= 3.8) addFuzzy(found, c, 1.4);
            }
        }
        List<Cand> out = new ArrayList<>(found.values());
        out.sort(Comparator.comparingDouble((Cand c) -> c.score).reversed());
        return out.size() > 8 ? new ArrayList<>(out.subList(0, 8)) : out;
    }

    private void addFuzzy(Map<String, Cand> found, Cand c, double penalty) {
        Cand adj = new Cand(c.text, c.consumed, c.score - penalty);
        Cand old = found.get(c.text);
        if (old == null || adj.score > old.score) found.put(c.text, adj);
    }

    /**
     * 叠字串:lalala / lllllll / hahaha 这类同一音节(或单字母)重复,
     * 出叠字候选(啦啦啦),分数给够高排首选;不是叠字串返回 null。
     */
    Cand repeated(String py, boolean smart) {
        int n = py.length();
        if (n < 3) return null;
        for (int unitLen = 1; unitLen <= 3; unitLen++) {
            if (n % unitLen != 0) continue;
            int reps = n / unitLen;
            if (reps < 2 || (unitLen == 1 && reps < 3)) continue;
            String unit = py.substring(0, unitLen);
            boolean same = true;
            for (int i = unitLen; i < n; i += unitLen) {
                if (!py.substring(i, i + unitLen).equals(unit)) {
                    same = false;
                    break;
                }
            }
            if (!same) continue;
            String ch = REPEAT_CHAR.get(unit);
            if (ch == null) {
                Cand top = topOf(unit, unitLen, smart);
                if (top == null || top.text.length() != 1) continue;
                ch = top.text;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < reps; i++) sb.append(ch);
            return new Cand(sb.toString(), n, 4.6);
        }
        return null;
    }
}
