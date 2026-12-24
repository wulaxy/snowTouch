package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.List;

/**
 * 语音后纠错:领域热词同音/近音替换。
 *
 * 基础档 Paraformer 不支持模型热词(sherpa-onnx 的 hotwords
 * 只支持 transducer/LLM 类),只能识别完在文字层纠;增强档
 * Fun-ASR-Nano 走提示热词(见 hotwords()),两层叠加:
 * 拿领域词表(输入法相关词+用户学过词)滑窗比对识别结果,
 * 窗口与目标词逐字同音或近音(zh/z、sh/s、in/ing 这类)、
 * 且窗口本身不是常用词时才替换,防误纠正常句子。
 * 例:致适应->自适应、输入发->输入法、血清->雪青、手字母->首字母。
 * 纯逻辑,可自测(tools/VoiceCorrectSelfTest)。
 */
public final class VoiceCorrect {
    private VoiceCorrect() {}

    /** 窗口词频分数达到这个数算常用词,不纠(词典分数约 log 词频)。 */
    static final double COMMON_SCORE = 3.8;

    // 领域词:{词, 逐字音节(空格分隔)}
    private static final String[][] DOMAIN = {
        {"自适应", "zi shi ying"}, {"输入法", "shu ru fa"},
        {"雪青", "xue qing"}, {"小宝", "xiao bao"},
        {"首字母", "shou zi mu"}, {"候选词", "hou xuan ci"},
        {"候选栏", "hou xuan lan"}, {"候选", "hou xuan"},
        {"剪贴板", "jian tie ban"}, {"组词", "zu ci"},
        {"顶栏", "ding lan"}, {"工具栏", "gong ju lan"},
        {"分割线", "fen ge xian"}, {"左对齐", "zuo dui qi"},
        {"键盘", "jian pan"}, {"拼音", "pin yin"},
        {"简拼", "jian pin"}, {"全拼", "quan pin"},
        {"语音识别", "yu yin shi bie"}, {"语音", "yu yin"},
        {"识别", "shi bie"}, {"热词", "re ci"}, {"词库", "ci ku"},
        {"上屏", "shang ping"}, {"空格", "kong ge"},
        {"长按", "chang an"}, {"坚果云", "jian guo yun"},
        {"同步", "tong bu"}, {"模型", "mo xing"},
        {"表情", "biao qing"}, {"翻译", "fan yi"},
        {"繁体", "fan ti"}, {"编辑", "bian ji"},
        {"展开", "zhan kai"}, {"快甩", "kuai shuai"},
        {"误触", "wu chu"}, {"卡手", "ka shou"},
        {"候选字", "hou xuan zi"}, {"生僻字", "sheng pi zi"},
        // 小宝日常领域词(仿大厂领域词库:只收他真会说的专名/术语,
        // 不塞通用词——通用词模型基底本来就会,塞了只稀释热词)
        {"豆包", "dou bao"}, {"词典", "ci dian"},
        {"字典", "zi dian"}, {"量化", "liang hua"},
        {"数据量", "shu ju liang"}, {"大模型", "da mo xing"},
        {"增强档", "zeng qiang dang"}, {"基础档", "ji chu dang"},
        {"断点续传", "duan dian xu chuan"}, {"打包", "da bao"},
        {"发行", "fa xing"}, {"崩溃", "beng kui"},
        {"日志", "ri zhi"}, {"热区", "re qu"},
        {"悬浮键盘", "xuan fu jian pan"}, {"横屏", "heng ping"},
        {"竖屏", "shu ping"}, {"符号", "fu hao"},
        {"表情包", "biao qing bao"}, {"颜文字", "yan wen zi"},
        {"备份", "bei fen"}, {"纠错", "jiu cuo"},
        {"标点", "biao dian"}, {"方言", "fang yan"},
        {"口音", "kou yin"}, {"专有名词", "zhuan you ming ci"},
        {"大肥鱼", "da fei yu"}, {"内网", "nei wang"},
        {"信箱", "xin xiang"}, {"旁聊", "pang liao"},
        {"上下文", "shang xia wen"}, {"联想", "lian xiang"},
        {"冷门", "leng men"}, {"长词", "chang ci"},
        {"光标", "guang biao"}, {"输入框", "shu ru kuang"},
        // 口语功能词:模型最容易听错成冷门同音字,文字层兜底
        {"觉得", "jue de"}, {"其实", "qi shi"},
        {"但是", "dan shi"}, {"因为", "yin wei"},
        {"所以", "suo yi"}, {"如果", "ru guo"},
        {"应该", "ying gai"}, {"已经", "yi jing"},
        {"还是", "hai shi"}, {"或者", "huo zhe"},
        {"怎么", "zen me"}, {"什么", "shen me"},
        {"为什么", "wei shen me"}, {"可以", "ke yi"},
        {"知道", "zhi dao"}, {"喜欢", "xi huan"},
        // 常见口语高频词再补一层:PinyinEngine.wordScore 只保护真正常用词,
        // 冷门同音错字才纠回,正常句子里的常用词原样放行
        {"我们", "wo men"}, {"你们", "ni men"}, {"他们", "ta men"},
        {"这个", "zhe ge"}, {"那个", "na ge"}, {"就是", "jiu shi"},
        {"然后", "ran hou"}, {"时候", "shi hou"}, {"现在", "xian zai"},
        {"真的", "zhen de"}, {"一起", "yi qi"}, {"不是", "bu shi"},
        {"没有", "mei you"}, {"可能", "ke neng"}, {"自己", "zi ji"},
        {"东西", "dong xi"}, {"事情", "shi qing"}, {"今天", "jin tian"},
        {"明天", "ming tian"}, {"昨天", "zuo tian"}, {"一样", "yi yang"},
        {"一直", "yi zhi"}, {"虽然", "sui ran"}, {"而且", "er qie"},
        {"只要", "zhi yao"}, {"只有", "zhi you"}, {"还有", "hai you"},
        {"说话", "shuo hua"}, {"刚才", "gang cai"}, {"马上", "ma shang"},
        {"比较", "bi jiao"},
    };

    // 项目/英文专名:只进模型热词(文字层同音纠错处理不了英文)
    private static final String[] PROJECT = {
        "snowTouch", "FastMesh", "iRead", "KnowBase", "Muse",
        "GitHub", "Paraformer", "SenseVoice", "Fun-ASR-Nano",
        "sherpa-onnx", "Android", "WebDAV",
    };

    // 通用词不进热词:模型基底本来就会,喂进去只占提示预算、
    // 还可能把正常句子往这些词上带偏(大厂热词只喂专名/生词)
    private static final java.util.Set<String> COMMON_STOP =
            new java.util.HashSet<>(java.util.Arrays.asList(
                    "好的", "是的", "没有", "应该", "现在", "今天",
                    "明天", "昨天", "怎么", "什么", "为什么", "可以",
                    "知道", "觉得", "喜欢", "手机", "电脑", "时间",
                    "时候", "东西", "事情", "朋友", "自己", "大家",
                    "一起", "真的", "非常", "已经", "还是", "或者",
                    "但是", "因为", "所以", "如果", "而且", "只是",
                    "就是", "这样", "那样", "问题", "谢谢", "你好",
                    "马上到", "等一下", "没问题", "辛苦了"));

    /**
     * 增强档模型热词,仿大厂分层(豆包/讯飞同理):
     * ①个人词库——打字学过的词(选过>=2次)按次数降序,这是
     *   最值钱的一层,此前根本没喂给模型,只在文字层纠;
     * ②个人短语——只收短的(<=10字、无句读),整句塞进提示
     *   只会稀释偏向;③领域词;④项目英文专名。
     * 总量封顶:热词是推理提示偏向,不改训练基底,喂太多
     * 每词分到的偏向越薄,还会挤占提示长度拖慢出字。
     * 通用词过滤:基底本来就会的词不喂。
     */
    static final int HOTWORD_MAX = 72;
    static final int HOTWORD_MAX_CHARS = 360;
    static final int LEARNED_MAX = 20;

    public static String hotwords(String phrasesRaw) {
        return hotwords(phrasesRaw, null);
    }

    public static String hotwords(String phrasesRaw,
            java.util.Map<String, Integer> learned) {
        java.util.LinkedHashSet<String> words =
                new java.util.LinkedHashSet<>();
        // ① 个人词库:学过>=2次、2~8字,按次数降序取前20
        if (learned != null) {
            java.util.List<java.util.Map.Entry<String, Integer>> es =
                    new java.util.ArrayList<>(learned.entrySet());
            es.sort((a, b) -> b.getValue() - a.getValue());
            int taken = 0;
            for (java.util.Map.Entry<String, Integer> e : es) {
                if (taken >= LEARNED_MAX) break;
                if (e.getValue() < 2) continue;
                String k = e.getKey();
                int tab = k.indexOf('\t');
                if (tab <= 0 || k.charAt(0) == '@') continue;
                String w = k.substring(tab + 1).trim();
                if (!usableHotword(w)) continue;
                if (words.add(w)) taken++;
            }
        }
        // ② 个人短语:短、无句读才进
        if (phrasesRaw != null) {
            for (String line : phrasesRaw.split("[\n,，]")) {
                String w = line.trim();
                if (w.length() <= 10 && usableHotword(w)) words.add(w);
            }
        }
        // ③ 项目专名 ④ 领域词:封顶较紧时专名不能被领域词挤掉
        for (String w : PROJECT) words.add(w);
        for (String[] d : DOMAIN) words.add(d[0]);
        // 封顶:超了从尾部(低优先级层)截,个人层在前不受影响
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String w : words) {
            if (n >= HOTWORD_MAX) break;
            if (sb.length() > 0
                    && sb.length() + 1 + w.length() > HOTWORD_MAX_CHARS) {
                break;
            }
            if (sb.length() > 0) sb.append(',');
            sb.append(w);
            n++;
        }
        return sb.toString();
    }

    // ---------- 动态热词:按话题相关+输出次数选,不每次全带 ----------
    //
    // 此前每次解码都带满 72 词/360 字提示:提示越长出字越慢,
    // 还把解码带空过(textLen=0)。现在每句只带选出来的一小撮
    // (上限 24 词/150 字),打分:
    //   上下文里原样出现过的词 +100(刚聊到,大概率还要说);
    //   话题命中(上下文碰到该话题触发词)该话题词 60;
    //   个人词库按输出次数 30+min(次数,20),次数越多越优先,
    //   只考虑次数前 10(上下文原样出现的不限);
    //   个人短语 28;核心名(雪青/小宝)不常带,只在上下文出现过才带;
    //   领域词/项目专名没话题命中只有 10/12 分,低于门槛 25
    //   不带——聊吃饭就不喂输入法术语。识别后同音纠错照旧兜底。

    static final int DYNAMIC_MAX = 24;
    static final int DYNAMIC_MAX_CHARS = 150;
    static final int DYNAMIC_MIN_SCORE = 25;
    static final int DYNAMIC_LEARNED_MAX = 10;

    // 话题触发词 -> 该话题热词(词可跨话题,如豆包/热词)
    private static final String[][] TOPIC_TRIGGERS = {
        {"输入法", "打字", "键盘", "候选", "拼音", "词典", "字典",
         "热词", "组词", "简拼", "全拼", "首字母", "上下文", "联想",
         "豆包", "snowTouch", "字词", "候选词"},
        {"语音", "识别", "模型", "量化", "数据量", "大模型", "增强档",
         "基础档", "方言", "口音", "热词", "豆包", "Paraformer",
         "Fun-ASR", "说话", "转写"},
        {"界面", "顶栏", "工具栏", "横屏", "竖屏", "悬浮", "表情",
         "符号", "颜文字", "光标", "热区", "误触", "主题", "好看",
         "布局", "按钮"},
        {"剪贴板", "同步", "备份", "坚果云", "信箱", "内网", "旁聊",
         "大肥鱼", "WebDAV", "FastMesh", "复制", "粘贴"},
        {"打包", "发行", "崩溃", "日志", "断点", "下载", "版本",
         "Android", "GitHub", "代码", "更新"},
    };
    private static final String[][] TOPIC_WORDS = {
        {"输入法", "键盘", "候选", "候选词", "候选栏", "候选字",
         "拼音", "简拼", "全拼", "首字母", "组词", "词典", "字典",
         "词库", "热词", "上下文", "联想", "冷门", "长词", "生僻字",
         "豆包", "snowTouch", "上屏", "空格", "长按"},
        {"语音", "语音识别", "识别", "模型", "大模型", "量化",
         "数据量", "增强档", "基础档", "豆包", "方言", "口音",
         "专有名词", "纠错", "标点", "热词", "Paraformer",
         "SenseVoice", "Fun-ASR-Nano", "sherpa-onnx"},
        {"顶栏", "工具栏", "分割线", "左对齐", "展开", "快甩",
         "误触", "卡手", "热区", "悬浮键盘", "横屏", "竖屏", "符号",
         "表情", "表情包", "颜文字", "光标", "输入框", "编辑",
         "翻译", "繁体"},
        {"剪贴板", "坚果云", "同步", "备份", "信箱", "内网", "旁聊",
         "大肥鱼", "WebDAV", "FastMesh", "iRead", "KnowBase",
         "GitHub"},
        {"打包", "发行", "崩溃", "日志", "断点续传", "Android",
         "GitHub", "Muse", "snowTouch", "自适应"},
    };

    private static final class Scored {
        final String word;
        int score;
        final int order;
        Scored(String word, int score, int order) {
            this.word = word;
            this.score = score;
            this.order = order;
        }
    }

    /**
     * 每句动态选热词。context 是光标前文本+最近上屏/语音原文
     * (话题来源),可为 null/空:那时只带核心名+高频学过词+短语。
     */
    public static String hotwordsDynamic(String phrasesRaw,
            java.util.Map<String, Integer> learned, String context) {
        return hotwordsDynamic(phrasesRaw, learned, null, context, null);
    }

    public static String hotwordsDynamic(String phrasesRaw,
            java.util.Map<String, Integer> learned, String context,
            String cache) {
        return hotwordsDynamic(phrasesRaw, learned, null, context, cache);
    }

    /**
     * fixes 是用户改语音上屏词学到的同音纠错映射(wrong\tright -> 次数),
     * 改后词作为高优先热词带;cache 是最近 100 字输出缓存,缓存里原样
     * 出现的词加最高优先分。话题触发不够强(只命中 1 个短词)时不带
     * 该话题词——宁可少带错词。上限仍是 24 词/150 字。
     */
    public static String hotwordsDynamic(String phrasesRaw,
            java.util.Map<String, Integer> learned,
            java.util.Map<String, Integer> fixes,
            String context, String cache) {
        String ctx = context == null ? "" : context;
        String cacheText = cache == null ? "" : cache;
        java.util.Map<String, Scored> pool =
                new java.util.LinkedHashMap<>();
        int[] order = {0};
        java.util.function.BiConsumer<String, Integer> add = (w, s) -> {
            Scored old = pool.get(w);
            if (old == null) pool.put(w, new Scored(w, s, order[0]++));
            else if (s > old.score) old.score = s;
        };
        // 核心名不常带:90 分常带时,语义全错的句子里也被硬塞
        // 「小宝」(真机实测两次)。只在最近上下文/100 字缓存里
        // 原样出现过才带(刚聊到才大概率再说),基础分 30 过门槛,
        // 再叠上下文加分排前面;没出现给 10 分,低于门槛不带。
        // 识别后同音纠错(血清->雪青)照旧兜底,不靠热词硬塞。
        boolean xueqingRecent = ctx.contains("雪青")
                || cacheText.contains("雪青");
        boolean xiaobaoRecent = ctx.contains("小宝")
                || cacheText.contains("小宝");
        add.accept("雪青", xueqingRecent ? 30 : 10);
        add.accept("小宝", xiaobaoRecent ? 30 : 10);
        // 用户改语音学到的改后词:高优先,下次同音尽量直接出对的词
        if (fixes != null) {
            for (String[] p : VoiceLearning.pairs(fixes)) {
                String w = p[1];
                if (usableHotword(w)) add.accept(w, 72);
            }
        }
        // 个人词库:输出次数优先,只考虑前 10;缓存/上下文出现过的不限
        if (learned != null) {
            java.util.List<java.util.Map.Entry<String, Integer>> es =
                    new java.util.ArrayList<>(learned.entrySet());
            es.sort((a, b) -> b.getValue() - a.getValue());
            int taken = 0;
            for (java.util.Map.Entry<String, Integer> e : es) {
                if (e.getValue() < 2) continue;
                String k = e.getKey();
                int tab = k.indexOf('\t');
                if (tab <= 0 || k.charAt(0) == '@') continue;
                String w = k.substring(tab + 1).trim();
                if (!usableHotword(w)) continue;
                boolean inRecent = ctx.contains(w) || cacheText.contains(w);
                if (!inRecent && taken >= DYNAMIC_LEARNED_MAX) continue;
                add.accept(w, 35 + Math.min(e.getValue(), 25));
                if (!inRecent) taken++;
            }
        }
        // 个人短语:短、无句读
        if (phrasesRaw != null) {
            int taken = 0;
            for (String line : phrasesRaw.split("[\n,，]")) {
                String w = line.trim();
                if (w.length() <= 10 && usableHotword(w)) {
                    if (!ctx.contains(w) && taken >= 6) continue;
                    add.accept(w, 28);
                    taken++;
                }
            }
        }
        // 领域词/项目专名:基础分低于门槛,靠话题/上下文抬进来
        for (String[] d : DOMAIN) {
            if (!COMMON_STOP.contains(d[0])) add.accept(d[0], 10);
        }
        for (String w : PROJECT) add.accept(w, 12);
        // 话题命中:足够确定才带该话题词,避免单个模糊词带偏一堆错词
        if (!ctx.isEmpty()) {
            int[] hits = new int[TOPIC_TRIGGERS.length];
            boolean[] strong = new boolean[TOPIC_TRIGGERS.length];
            int maxHits = 0;
            for (int t = 0; t < TOPIC_TRIGGERS.length; t++) {
                for (String trig : TOPIC_TRIGGERS[t]) {
                    if (ctx.contains(trig)) {
                        hits[t]++;
                        // 3 字以上专名/术语单个就足够明确
                        if (trig.length() >= 3) strong[t] = true;
                    }
                }
                maxHits = Math.max(maxHits, hits[t]);
            }
            for (int t = 0; t < TOPIC_TRIGGERS.length; t++) {
                // 只命中一个 2 字短词(如「模型」「符号」)话题不可靠,不带
                if (hits[t] == 0 || (hits[t] < 2 && !strong[t])) continue;
                // 话题内按清单顺序递减:词典/豆包这类要紧词
                // 不被组词/生僻字挤出上限;次要话题整体降档不抢上限
                int discount = (maxHits - hits[t]) * 20;
                for (int i = 0; i < TOPIC_WORDS[t].length; i++) {
                    add.accept(TOPIC_WORDS[t][i],
                            60 + TOPIC_WORDS[t].length - i - discount);
                }
            }
            // 上下文原样出现:最强信号;最近 100 字缓存里的再高一档
            for (Scored s : pool.values()) {
                if (s.word.length() < 2) continue;
                if (!cacheText.isEmpty() && cacheText.contains(s.word)) {
                    s.score += 120;
                } else if (ctx.contains(s.word)) {
                    s.score += 100;
                }
            }
        } else if (!cacheText.isEmpty()) {
            for (Scored s : pool.values()) {
                if (s.word.length() >= 2 && cacheText.contains(s.word)) {
                    s.score += 120;
                }
            }
        }
        java.util.List<Scored> list =
                new java.util.ArrayList<>(pool.values());
        list.removeIf(s -> s.score < DYNAMIC_MIN_SCORE);
        list.sort((a, b) -> a.score != b.score
                ? b.score - a.score : a.order - b.order);
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (Scored s : list) {
            if (n >= DYNAMIC_MAX) break;
            if (sb.length() > 0
                    && sb.length() + 1 + s.word.length()
                            > DYNAMIC_MAX_CHARS) {
                continue;
            }
            if (sb.length() > 0) sb.append(',');
            sb.append(s.word);
            n++;
        }
        return sb.toString();
    }

    private static boolean usableHotword(String w) {
        if (w.length() < 2 || w.length() > 12) return false;
        if (COMMON_STOP.contains(w)) return false;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if ("，。！？；：、,.!?;: \t".indexOf(c) >= 0) return false;
        }
        return true;
    }

    private static final class Target {
        final String word;
        final String[] syl;
        Target(String word, String[] syl) { this.word = word; this.syl = syl; }
    }

    /**
     * 纠错入口。engine 没加载好传 null 直接原样返回。
     * 长词优先、从左到右不重叠替换。
     */
    // 整串听错(字数都对不上的)固定纠回,只收真机出现过的
    private static final String[][] FIXED = {
        {"觉对齐实", "觉得其实"}, {"我觉对", "我觉得"},
        {"对齐实", "其实"}, {"以经", "已经"}, {"因该", "应该"},
        {"在见", "再见"},
    };

    public static String correct(String text, PinyinEngine engine) {
        return correct(text, engine, null);
    }

    /**
     * fixes 是用户改语音上屏词学到的同音映射(wrong\tright -> 次数),
     * 先做领域/学过词同音纠错,最后按长词优先整段替换学习映射。
     */
    public static String correct(String text, PinyinEngine engine,
            java.util.Map<String, Integer> fixes) {
        if (text == null || text.isEmpty()) return text;
        if (engine == null) {
            return fixes == null || fixes.isEmpty() ? text : applyFixes(text, fixes);
        }
        for (String[] f : FIXED) text = text.replace(f[0], f[1]);
        List<Target> targets = new ArrayList<>();
        for (String[] d : DOMAIN) targets.add(new Target(d[0], d[1].split(" ")));
        for (String[] lw : engine.learnedWordPinyin()) {
            List<String> syl = engine.splitSyllables(lw[0], lw[1].length());
            if (syl != null) {
                targets.add(new Target(lw[1], syl.toArray(new String[0])));
            }
        }
        targets.sort((a, b) -> b.word.length() - a.word.length());

        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            Target hit = null;
            int hitCost = Integer.MAX_VALUE;
            for (Target t : targets) {
                int len = t.word.length();
                if (i + len > text.length()) continue;
                String window = text.substring(i, i + len);
                if (window.equals(t.word)) { hit = null; hitCost = -1; break; }
                int cost = matchCost(window, t, engine);
                if (cost >= 0 && cost < hitCost) { hit = t; hitCost = cost; }
            }
            if (hit != null) {
                out.append(hit.word);
                i += hit.word.length();
            } else {
                out.append(text.charAt(i));
                i++;
            }
        }
        text = out.toString();
        // 学习映射最后替换:用户改过的词说了算,不能被领域同音纠错改回去
        // (如学到 雪青->学清 后,领域词 雪青 会把 学清 又纠回 雪青)。
        if (fixes != null && !fixes.isEmpty()) {
            text = applyFixes(text, fixes);
        }
        return text;
    }

    /** 按学习映射替换,长错词优先、一遍扫完防级联。 */
    static String applyFixes(String text, java.util.Map<String, Integer> fixes) {
        List<String[]> pairs = VoiceLearning.pairs(fixes);
        if (pairs.isEmpty()) return text;
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            String hit = null;
            for (String[] p : pairs) {
                if (i + p[0].length() <= text.length()
                        && text.startsWith(p[0], i)) {
                    hit = p[1];
                    i += p[0].length();
                    break;
                }
            }
            if (hit != null) {
                out.append(hit);
            } else {
                out.append(text.charAt(i));
                i++;
            }
        }
        return out.toString();
    }

    /**
     * 窗口与目标词的匹配代价:-1=不匹配。逐字:同字/同音 0 分,
     * 近音 1 分,其他直接不匹配。总代价上限:2 字词 1 分,
     * 3~4 字词 2 分;且至少一字同字或同音(防整词靠近音硬凑)。
     * 窗口本身是常用词不纠。
     */
    static int matchCost(String window, Target t, PinyinEngine engine) {
        int len = t.word.length();
        int cost = 0;
        int exact = 0;
        for (int k = 0; k < len; k++) {
            char c = window.charAt(k);
            if (!isHan(c)) return -1;
            if (c == t.word.charAt(k)) { exact++; continue; }
            int best = -1;
            for (String syl : engine.charSyllables(c)) {
                int d = syllableCost(syl, t.syl[k]);
                if (d >= 0 && (best < 0 || d < best)) best = d;
                if (best == 0) break;
            }
            if (best < 0) return -1;
            if (best == 0) exact++;
            cost += best;
        }
        if (exact == 0) return -1;
        int limit = len <= 2 ? 1 : 2;
        if (cost > limit) return -1;
        if (engine.wordScore(window) >= COMMON_SCORE) return -1;
        return cost;
    }

    /** 音节近音代价:相同 0,常见模糊音 1,其他 -1。 */
    static int syllableCost(String a, String b) {
        if (a.equals(b)) return 0;
        // 声母模糊:zh/z ch/c sh/s n/l f/h,韵母相同
        String[][] initPairs = {{"zh", "z"}, {"ch", "c"}, {"sh", "s"},
                {"n", "l"}, {"f", "h"}};
        for (String[] p : initPairs) {
            if (a.startsWith(p[0]) && b.startsWith(p[1])
                    && a.substring(p[0].length()).equals(b.substring(p[1].length()))) {
                return 1;
            }
            if (a.startsWith(p[1]) && b.startsWith(p[0])
                    && a.substring(p[1].length()).equals(b.substring(p[0].length()))) {
                return 1;
            }
        }
        // 韵母模糊:声母相同,韵母成对
        String ia = initialOf(a), ib = initialOf(b);
        if (ia.equals(ib)) {
            String fa = a.substring(ia.length()), fb = b.substring(ib.length());
            String[][] finalPairs = {{"in", "ing"}, {"an", "ang"},
                    {"en", "eng"}, {"ian", "iang"}, {"uan", "uang"},
                    {"ai", "ei"}, {"ao", "ou"}, {"ie", "ei"},
                    {"ong", "eng"}, {"un", "ong"}, {"ui", "ei"}, {"ui", "e"}};
            for (String[] p : finalPairs) {
                if ((fa.equals(p[0]) && fb.equals(p[1]))
                        || (fa.equals(p[1]) && fb.equals(p[0]))) {
                    return 1;
                }
            }
        }
        return -1;
    }

    private static String initialOf(String syl) {
        if (syl.startsWith("zh") || syl.startsWith("ch") || syl.startsWith("sh")) {
            return syl.substring(0, 2);
        }
        if (!syl.isEmpty() && "bpmfdtnlgkhjqxrzcsyw".indexOf(syl.charAt(0)) >= 0) {
            return syl.substring(0, 1);
        }
        return "";
    }

    private static boolean isHan(char c) {
        return c >= 0x4E00 && c <= 0x9FFF;
    }
}
