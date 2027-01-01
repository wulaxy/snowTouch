package com.wulaxy.xueqingime;

/**
 * emoji+颜文字。分类与关键词借开源数据:Unicode emoji-test 官方分组
 * + CLDR 中文标注(tools/gen_emoji_cldr.py 生成 EmojiCldrData,
 * 约 1900 个,排除肤色变体);UI/排序/颜文字是自家的。
 * 分类序只用一套:笑脸/手势/动物/食物/活动/物品/符号/旗帜/颜文字
 * (颜文字整串段在末尾,旗帜中国旗打头);每类内部常用前排
 * (见 FRONT),其余保持 Unicode 原序,一个不丢不重。
 * 用户喜欢 👍🥰 前排,不喜欢 😂😅,后两者不收。
 * 搜索:手写高频词优先,其次 CLDR 标注,类目词兜底。
 */
public final class EmojiData {
    private EmojiData() {}

    public static final String[] CATEGORIES = {
            "最近", "笑脸", "手势与人物", "动物", "食物", "活动", "物品", "符号", "旗帜", "颜文字"};

    /**
     * 面板下排分类(顶栏下排):最近/常用是排序不是分类,不进这里;
     * 排序在顶栏上排(常用/时间/自定义/默认,见 SortOrder)。
     */
    public static final String[] PANEL_CATEGORIES = {
            "笑脸", "人物", "动物", "食物", "活动", "旅行", "物体", "符号", "旗帜", "颜文字"};

    /** 面板分类无障碍描述,与 PANEL_CATEGORIES 一一对应同长。 */
    public static final String[] PANEL_DESCRIPTIONS = {
            "笑脸", "手势与人物", "动物", "食物", "活动", "旅行", "物体", "符号", "旗帜", "颜文字"};

    /** 面板分类下标对应 PANEL_CATEGORIES(豆包分类序),原始顺序。 */
    public static String[] panelCategory(int idx) {
        int i = Math.floorMod(idx, PANEL_CATEGORIES.length);
        if (i <= 4) return byCategory(i + 1);
        if (i == 9) return KAOMOJI;
        if (i == 7) return byCategory(7);
        if (i == 8) return byCategory(8);
        // 旅行/物体:OBJECTS 前段(地点/交通,到🧳)为旅行,其余为物体
        String[] obj = EmojiCldrData.OBJECTS;
        int cut = 0;
        for (int k = 0; k < obj.length; k++) {
            if (obj[k].equals("🧳")) { cut = k + 1; break; }
        }
        java.util.List<String> part = new java.util.ArrayList<>(
                java.util.Arrays.asList(java.util.Arrays.copyOfRange(obj,
                        i == 5 ? 0 : cut, i == 5 ? cut : obj.length)));
        // 常用前排只在本段内提前,不跨段搬运
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String e : FRONT[5]) if (part.contains(e)) out.add(e);
        for (String e : part) if (!out.contains(e)) out.add(e);
        return out.toArray(new String[0]);
    }

    /** 颜文字分类(豆包序):热门/开心/生气/伤心/惊讶/亲吻/打招呼。 */
    public static final String[] KAOMOJI_CATEGORIES = {
            "热门", "开心", "生气", "伤心", "惊讶", "亲吻", "打招呼"};

    /** 底部类目栏图标:用 emoji 本身作类目标识(Gboard 就是这样),颜文字用文字脸。 */
    public static final String[] CATEGORY_ICONS = {
            "🕐", "😀", "👍", "🐶", "🍔", "⚽", "💡", "❤️", "🚩", "(^_^)"};

    /** 类目搜索词:搜类目词能出整类。 */
    public static final String[] CATEGORY_KEYWORDS = {
            "最近 常用 历史", "笑脸 表情 脸 开心 难过", "手势 人物 手",
            "动物 宠物", "食物 吃 美食 喝", "活动 运动 游戏 派对 节日",
            "物品 东西 工具 交通", "符号 爱心 星星 标记", "旗帜 国旗 旗", "颜文字 文字脸"};

    /** 常用默认排(最近使用会置顶覆盖)。 */
    public static final String COMMON =
            "👍 🥰 😊 😄 😁 🤣 😍 😘 😎 🤔 😴 😭 😱 🙏 👏 💪 ❤️ 🔥 ✨ 🎉 "
            + "🌹 🍺 ☕ 🍚 🐱 🐶 🌙 ☀️ ⭐ 💯 ✅ ❌ ❓ ❗ 💤 👀 🤝 🫡 😏 🙄";

    /** 上面 COMMON 切好的数组:空闲行每次刷新都用,不能每次 split 一遍。 */
    public static final String[] COMMON_LIST = COMMON.split(" ");

    // 分类数据来自 EmojiCldrData(Unicode+CLDR 生成),这里只留别名
    public static final String[] FACES = EmojiCldrData.FACES;
    public static final String[] HANDS = EmojiCldrData.PEOPLE;

    public static final String[] KAOMOJI = {
            "(｡•̀ᴗ-｡)", "(◕‿◕)❤️", "(≧∇≦)/", "(¬_¬)", "(¬‿¬)",
            "(✧∇✧)/", "(⊙ω⊙)", "(•̀. •́)", "(´•ω•`)♡", "(๑❛ᴗ❛๑)", "(｡◕‿◕｡)", "(๑•̀ㅂ•́)و✧", "(≧▽≦)", "(´▽`ʃ♡ƪ)", "(*≧ω≦)", "(⁄ ⁄•⁄ω⁄•⁄ ⁄)",
            "(╯°□°）╯︵ ┻━┻", "┬─┬ ノ( ゜-゜ノ)", "(눈_눈)", "(;´༎ຶД༎ຶ`)",
            "(ಥ﹏ಥ)", "_(´ཀ`」 ∠)_", "(o_ _)ﾉ", "(￣▽￣)~*", "(≖_≖ )",
            "φ(゜▽゜*)♪", "( •̀ ω •́ )✧", "ヾ(≧▽≦*)o", "(～￣▽￣)～", "╰(*°▽°*)╯",
            "(´･ω･`)?", "（；´д｀）ゞ", "(╬▔皿▔)╯", "┗|｀O′|┛", "(。・∀・)ノ",
            "m(_ _)m", "(づ￣ 3￣)づ", "(づ｡◕‿‿◕｡)づ", "ʕ•ᴥ•ʔ", "(=^･ω･^=)"};

    private static String[] split(String s) {
        return s.trim().split("\\s+");
    }

    /**
     * 每类常用前排(下标对应 EmojiCldrData.CATEGORIES:
     * 笑脸/手势与人物/动物/食物/活动/物品/符号/旗帜)。
     * 只重排不增删:前排之后的其余 emoji 保持 Unicode 原序。
     */
    private static final String[][] FRONT = {
            split("🥰 😊 😄 😁 🤣 😍 😘 😎 🤔 🫡 😴 😭 😱 😏 🙄 🥺 😳"),
            split("👍 🙏 👏 💪 👌 ✌️ 👋 🤝 🫶 🤲 🙌 ✊ 👊 👀"),
            split("🐱 🐶 🐼 🐰 🐻 🐷 🐵 🐔 🐟 🐦 🌹 🌸 🌻 🍀"),
            split("🍚 🍜 🍔 🍟 🍕 🥟 🍗 ☕ 🍺 🧋 🍰 🎂 🍎 🍓 🍉 🍇"),
            split("🎉 🎊 🎁 🧧 ⚽ 🏀 🎮 🎲 🎯 🏆 ✨ 🎈"),
            split("📱 💻 🚗 ✈️ 🏠 ⭐ 🌙 ☀️ 🌈 ❄️ 💡 📷 🎵 🎤 💰 💎 🔑 ⏰"),
            split("✅ ❌ ❓ ❗ ⭕ ✔️ ✖️ ➕ ➖ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪"),
            split("🇨🇳 🇭🇰 🇹🇼 🇯🇵 🇰🇷 🇺🇸 🇬🇧 🇫🇷"),
    };

    private static final String[][] ORDERED =
            new String[EmojiCldrData.CATEGORIES.length][];

    /** 某类全部 emoji:常用前排 + 其余 Unicode 原序(缓存,集合不变)。 */
    private static String[] ordered(int cat) {
        if (ORDERED[cat] == null) {
            java.util.List<String> out = new java.util.ArrayList<>();
            for (String e : FRONT[cat]) {
                if (!out.contains(e)) out.add(e);
            }
            for (String e : EmojiCldrData.CATEGORIES[cat]) {
                if (!out.contains(e)) out.add(e);
            }
            ORDERED[cat] = out.toArray(new String[0]);
        }
        return ORDERED[cat];
    }

    /** 分类下标对应 CATEGORIES;0=最近(由调用方拼最近使用),这里返回默认常用。 */
    public static String[] byCategory(int idx) {
        if (idx >= 1 && idx <= EmojiCldrData.CATEGORIES.length) {
            return ordered(idx - 1);
        }
        if (idx == EmojiCldrData.CATEGORIES.length + 1) return KAOMOJI;
        return split(COMMON);
    }

    public static int totalCount() {
        int n = 0;
        for (String[] cat : EmojiCldrData.CATEGORIES) n += cat.length;
        return n;
    }

    /**
     * 关键词表:每行「关键词…=emoji…」。搜「开心」出笑脸、「大拇指」出 👍。
     * 只收已有数据里的 emoji(😂😅 不收,搜笑也不会出)。
     */
    private static final String[] KEYWORD_ROWS = {
            "开心 高兴 快乐 笑 哈哈=😀 😃 😄 😁 😆 🤣 😊 😇 🙂 😉 😌 🥰 😍 🤩 🥳 😋",
            "难过 哭 伤心 委屈=😢 😭 🥺 😞 😔 😟 🙁 ☹️ 😣 😖 😫 😩 😥 😓",
            "生气 愤怒 火大=😠 😡 🤬 😤 😾",
            "爱 爱心 心 喜欢 恋爱=❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ♥️ 💌 🥰 😍 😘 😗 😚",
            "大拇指 赞 好 点赞 棒=👍 👏 🙌 💪 ✅ 💯 🫡",
            "不好 差 踩=👎 ❌ 💩",
            "谢谢 拜托 祈祷=🙏 🤲 🫡",
            "鼓掌 拍手=👏 🙌 👐",
            "强壮 肌肉 力量 加油=💪 🦾 🏋️",
            "思考 想 疑问=🤔 🧐 🤨 ❓",
            "睡觉 困 晚安=😴 🥱 💤 🌙 😪",
            "惊讶 震惊 吓=😱 😲 😮 😯 🤯 😳",
            "酷 帅 墨镜=😎 🥸 🤠",
            "亲亲 吻=😘 😗 😙 😚 💋",
            "调皮 吐舌=😜 😝 😛 🤪",
            "无语 白眼=🙄 😒 😑 😐",
            "生病 不舒服=🤢 🤮 🤧 😷 🤒 🤕",
            "钱 红包 财富=🤑 💰 💸 💵 🧧 💳 🪙",
            "猫 猫咪=🐱 🐈 🙀 😺",
            "狗 狗狗=🐶 🐕 🐩",
            "熊 熊猫=🐻 🐼 🐻‍❄️",
            "兔 兔子=🐰 🐇",
            "猪=🐷 🐖 🐽",
            "猴 猴子=🐵 🙈 🙉 🙊 🐒",
            "鸡=🐔 🐓 🐤 🐣",
            "鱼=🐟 🐠 🐡 🦈 🐬 🐳 🐋",
            "鸟=🐦 🐧 🦆 🦅 🦉 🦜 🦢",
            "花 玫瑰=🌹 🌷 🌸 🌺 🌻 🌼 💐 🥀 🌺",
            "吃 饭 美食 饿=🍚 🍙 🍔 🍟 🍕 🍜 🍣 🍱 🥟 🍗 🍖 🥩 🌮 🌯 🥗 🍲 🍛",
            "喝 咖啡 茶 酒 啤酒 奶茶=☕ 🍵 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🧋 🥤 🧃 🥛",
            "水果 苹果 香蕉 草莓 西瓜 葡萄 桃 樱桃 柠檬=🍎 🍏 🍌 🍓 🍉 🍇 🍑 🍒 🍋 🍐 🍊 🍍 🥭 🥝 🫐 🍈 🥥",
            "蛋糕 生日 甜点 冰淇淋 糖=🎂 🍰 🧁 🍦 🍨 🍧 🍭 🍬 🍫 🍩 🍪 🍮",
            "汉堡 披萨 薯条=🍔 🍕 🍟 🌭 🥪",
            "庆祝 派对 节日 生日快乐=🎉 🎊 🎈 🎁 🎂 🥳 🪩 🧨 🎆 🎇",
            "火 热 火焰=🔥 🥵 🌋",
            "星星 闪亮 符号 标记=⭐ 🌟 ✨ 💫 🌠 ❤️ ✅ ❌ ❓ ❗",
            "太阳 晴天=☀️ 🌞 🌅 🌄",
            "月亮 夜晚=🌙 🌛 🌜 🌃 🌌",
            "雨 天气 云=🌧️ ⛈️ 🌩️ ☁️ 🌦️ ❄️ ⛄",
            "运动 球 足球 篮球 健身=⚽ 🏀 🏈 ⚾ 🎾 🏐 🏓 🏸 🥊 🏋️ 🏃 🚴 🏊",
            "游戏 玩=🎮 🕹️ 🎲 ♟️ 🎯 🎳 🧩 🃏",
            "音乐 歌 唱歌=🎵 🎶 🎤 🎧 🎸 🎹 🥁 🎷 🎺 🎻",
            "手机 电脑 科技=📱 💻 ⌨️ 🖥️ 🖱️ 📷 📸",
            "车 汽车 飞机 交通=🚗 🚕 🚙 🚌 🚓 🚑 🚒 🚲 🏍️ ✈️ 🚀 🚢 🚁",
            "房子 家=🏠 🏡 🏢 🏰 ⛺",
            "时间 时钟=⌚ ⏰ ⏱️ ⌛ ⏳ 🕐",
            "礼物 红包=🎁 🧧 🎀 💝",
            "眼睛 看=👀 👁️",
            "手 挥手 再见=👋 ✋ 🤚 🖐️ 🖖",
            "ok 好的 没问题=👌 ✅ 🆗",
            "胜利 耶 剪刀手=✌️ 🤞 🤟",
            "死亡 骷髅 鬼=💀 ☠️ 👻 🎃",
            "便便 屎=💩",
            "书 学习 读书=📚 📖 📝 ✏️",
            "工作 工具=🔧 🔨 🛠️ ⚙️ 🧰 💼",
            "钱币 钻石=💎 🪙 💰",
    };

    /**
     * 表情搜索按回车:空查询/空白查询不操作(不误上屏最近表情),
     * 非空查询且命中才返回第一条,没命中返回 null。
     */
    public static String enterCommit(String query) {
        if (query == null || query.trim().isEmpty()) return null;
        java.util.List<String> r = search(query);
        return r.isEmpty() ? null : r.get(0);
    }

    /**
     * 按中文关键词搜 emoji:具体关键词命中优先,其次类目词整类,
     * 结果去重、最多 96 个。空查询返回空。
     */
    public static java.util.List<String> search(String query) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (query == null) return out;
        String q = query.trim();
        if (q.isEmpty()) return out;
        for (String row : KEYWORD_ROWS) {
            int eq = row.indexOf('=');
            if (eq < 0) continue;
            String keys = row.substring(0, eq);
            boolean hit = false;
            for (String k : keys.split(" ")) {
                if (k.contains(q) || q.contains(k)) { hit = true; break; }
            }
            if (!hit) continue;
            for (String e : row.substring(eq + 1).trim().split("\\s+")) {
                if (!e.isEmpty() && !out.contains(e)) out.add(e);
            }
        }
        // CLDR 中文标注:搜具体名字/关键词(如「喜笑颜开」「拇指向上」)
        for (String row : EmojiCldrData.SEARCH_ROWS) {
            int eq = row.indexOf('=');
            if (eq < 0) continue;
            boolean hit = false;
            for (String k : row.substring(0, eq).split(" ")) {
                if (k.contains(q) || q.contains(k)) { hit = true; break; }
            }
            if (!hit) continue;
            String e = row.substring(eq + 1);
            if (!out.contains(e)) out.add(e);
            if (out.size() >= 96) return out;
        }
        for (int i = 1; i < CATEGORIES.length; i++) {
            boolean hit = CATEGORIES[i].contains(q);
            if (!hit) {
                for (String k : CATEGORY_KEYWORDS[i].split(" ")) {
                    if (k.contains(q) || q.contains(k)) { hit = true; break; }
                }
            }
            if (!hit) continue;
            for (String e : byCategory(i)) {
                if (!out.contains(e)) out.add(e);
                if (out.size() >= 96) return out;
            }
        }
        if (out.size() > 96) return out.subList(0, 96);
        return out;
    }
}
