package com.wulaxy.xueqingime;

/**
 * 内置常用 emoji+颜文字。用户喜欢 👍🥰,不喜欢 😂😅,后两者不收。
 * 0.0.10 类目按 Gboard 表情栏形态:最近/笑脸/手势与人物/动物/食物/
 * 活动/物品/符号(+颜文字),只学类目划分与交互,emoji 本身是 Unicode 字符。
 * 搜索靠中文关键词表:具体词(开心/爱心/大拇指/猫/吃…)优先,
 * 覆盖不到的至少类目词可搜。
 */
public final class EmojiData {
    private EmojiData() {}

    public static final String[] CATEGORIES = {
            "最近", "笑脸", "手势与人物", "动物", "食物", "活动", "物品", "符号", "颜文字"};

    /**
     * 面板下排分类(顶栏下排):最近/常用是排序不是分类,不进这里;
     * 排序在顶栏上排(常用/时间/自定义/默认,见 SortOrder)。
     */
    public static final String[] PANEL_CATEGORIES = {
            "笑脸", "手势", "动物", "食物", "活动", "物品", "符号", "颜文字"};

    /** 面板分类下标对应 PANEL_CATEGORIES,原始顺序。 */
    public static String[] panelCategory(int idx) {
        return byCategory(Math.floorMod(idx, PANEL_CATEGORIES.length) + 1);
    }

    /** 底部类目栏图标:用 emoji 本身作类目标识(Gboard 就是这样),颜文字用文字脸。 */
    public static final String[] CATEGORY_ICONS = {
            "🕐", "😀", "👍", "🐶", "🍔", "⚽", "💡", "❤️", "(^_^)"};

    /** 类目搜索词:搜类目词能出整类。 */
    public static final String[] CATEGORY_KEYWORDS = {
            "最近 常用 历史", "笑脸 表情 脸 开心 难过", "手势 人物 手",
            "动物 宠物", "食物 吃 美食 喝", "活动 运动 游戏 派对 节日",
            "物品 东西 工具 交通", "符号 爱心 星星 标记", "颜文字 文字脸"};

    /** 常用默认排(最近使用会置顶覆盖)。 */
    public static final String COMMON =
            "👍 🥰 😊 😄 😁 🤣 😍 😘 😎 🤔 😴 😭 😱 🙏 👏 💪 ❤️ 🔥 ✨ 🎉 "
            + "🌹 🍺 ☕ 🍚 🐱 🐶 🌙 ☀️ ⭐ 💯 ✅ ❌ ❓ ❗ 💤 👀 🤝 🫡 😏 🙄";

    public static final String[] FACES = split(
            "😀 😃 😄 😁 😆 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 "
            + "😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳 😏 😒 😞 😔 😟 😕 🙁 ☹️ 😣 😖 "
            + "😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 "
            + "🤫 🤥 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 "
            + "🤧 😷 🤒 🤕 🤑 🤠 😈 👿 👹 👺 🤡 💩 👻 💀 ☠️ 👽 👾 🤖 🎃");

    public static final String[] HANDS = split(
            "👍 👎 👊 ✊ 🤛 🤜 🤞 ✌️ 🤟 🤘 👌 🤌 🤏 👈 👉 👆 👇 ☝️ ✋ 🤚 "
            + "🖐️ 🖖 👋 🤙 💪 🦾 🖕 ✍️ 🙏 👏 🙌 👐 🤲 🤝 👍🏻 👍🏼 👍🏽 "
            + "👀 👁️ 👂 👃 👄 👅 🧠 🦷 🦴 💅 🤳 💃 🕺 🧍 🚶 🏃 🧎 👯");

    public static final String[] HEARTS = split(
            "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 "
            + "♥️ 💌 💋 🌹 🥀 🌷 🌸 🌺 🌻 🌼 💐 🍀 ⭐ 🌟 ✨ 💫 ⚡ 🔥 💥 "
            + "💦 💨 🕊️ 🦋 🌈 ☀️ 🌙 🌍 🎉 🎊 🎈 🎁 🏆 🥇 🎖️");

    public static final String[] ANIMALS = split(
            "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 "
            + "🐒 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 "
            + "🐞 🐜 🦟 🦗 🕷️ 🦂 🐢 🐍 🦎 🐙 🦑 🦐 🦀 🐡 🐠 🐟 🐬 "
            + "🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦛 🦏 🐪 🐫 🦒 🦘 🐃 🐂 🐄 "
            + "🐎 🐖 🐏 🐑 🦙 🐐 🦌 🐕 🐩 🐈 🐓 🦃 🦚 🦜 🦢 🦩 🐇 🦝 "
            + "🦨 🦡 🦦 🦥 🐁 🐀 🐿️ 🦔");

    public static final String[] FOOD = split(
            "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 "
            + "🍆 🥑 🥦 🥬 🥒 🌶️ 🫑 🌽 🥕 🫒 🧄 🧅 🥔 🍠 🥐 🥯 🍞 🥖 "
            + "🥨 🧀 🥚 🍳 🧈 🥞 🧇 🥓 🥩 🍗 🍖 🦴 🌭 🍔 🍟 🍕 🫓 🥪 "
            + "🥙 🧆 🌮 🌯 🫔 🥗 🥘 🫕 🥫 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🦪 🍤 "
            + "🍙 🍚 🍘 🍥 🥠 🥮 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 🍭 🍬 "
            + "🍫 🍿 🍩 🍪 🌰 🥜 🍯 🥛 🍼 ☕ 🍵 🧃 🥤 🧋 🍶 🍺 🍻 🥂 "
            + "🍷 🥃 🍸 🍹 🧉 🍾");

    public static final String[] OBJECTS = split(
            "⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 🖲️ 🕹️ 💽 💾 💿 📀 📷 📸 📹 🎥 "
            + "📞 ☎️ 📺 📻 🎙️ 🎚️ 🎛️ ⏰ ⏱️ ⏲️ 🕰️ ⌛ ⏳ 📡 🔋 🔌 💡 "
            + "🔦 🕯️ 💸 💵 💴 💶 💷 🪙 💰 💳 💎 ⚖️ 🪜 🧰 🔧 🔨 ⚒️ 🛠️ "
            + "⛏️ 🪚 🔩 ⚙️ 🧱 ⛓️ 🧲 🔫 💣 🧨 🪓 🔪 🗡️ ⚔️ 🛡️ 🚬 ⚰️ "
            + "🔮 📿 💈 ⚗️ 🔭 🔬 🕳️ 🩹 🩺 💊 💉 🩸 🧬 🦠 🧫 🧪 🌡️ "
            + "🧹 🧺 🧻 🚽 🚰 🚿 🛁 🪥 🧼 🪒 🧽 🧴 🔑 🗝️ 🚪 🪑 🛏️ 🛋️ "
            + "🪞 🪟 🧳 🛎️ 🖼️ 🧭 🗺️ 🏖️ 🏝️ 🏜️ 🌋 ⛰️ 🏔️ 🗻 🏕️ ⛺ "
            + "🏠 🏡 🏢 🏥 🏦 🏨 🏪 🏫 💒 🏰 🗼 🗽 ⛪ 🕌 🕍 ⛩️ 🛤️ "
            + "🛣️ 🗾 🎑 🏞️ 🌅 🌄 🌠 🎇 🎆 🌇 🌆 🏙️ 🌃 🌌 🌉 🌁 🚗 🚕 "
            + "🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🏍️ 🛵 🚲 🛴 🛹 🚏 "
            + "🛤️ ⛽ 🚨 🚥 🚦 🛑 🚧 ⚓ ⛵ 🛶 🚤 🛳️ ⛴️ 🛥️ 🚢 ✈️ 🛩️ "
            + "🛫 🛬 🪂 💺 🚁 🚟 🚠 🚡 🛰️ 🚀 🛸 🪐");

    public static final String[] ACTIVITY = split(
            "⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🪀 🏓 🏸 🏒 🏑 🥍 🏏 🪃 🥅 "
            + "⛳ 🪁 🏹 🎣 🤿 🥊 🥋 🎽 🛹 🛼 🛷 ⛸️ 🥌 🎿 ⛷️ 🏂 🪂 🏋️ "
            + "🤼 🤸 ⛹️ 🤺 🤾 🏌️ 🏇 🧘 🏄 🏊 🚣 🧗 🚵 🚴 🏆 🥇 🥈 🥉 "
            + "🏅 🎖️ 🏵️ 🎗️ 🎫 🎟️ 🎪 🤹 🎭 🩰 🎨 🎬 🎤 🎧 🎼 🎹 🥁 "
            + "🪘 🎷 🎺 🪗 🎸 🪕 🎻 🎲 ♟️ 🎯 🎳 🎮 🕹️ 🎰 🧩 🎉 🎊 "
            + "🎈 🎁 🎀 🪅 🪩 🎏 🎐 🧧 🎄 🎃 🎆 🎇 🧨 ✨");

    public static final String[] SYMBOLS = split(
            "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 "
            + "♥️ 💌 💋 ⭐ 🌟 ✨ 💫 ⚡ 🔥 💥 💦 💨 🌈 ☀️ 🌙 💯 ✅ ❌ "
            + "❓ ❗ ‼️ ⁉️ ⭕ 🚫 ♻️ ⚠️ 🔞 📵 🚭 ♿ 🅿️ 🈲 🉐 ㊗️ ㊙️ "
            + "🈴 🈵 🈹 🈺 🈶 🈚 🈸 🈷️ ✳️ ❇️ ✴️ 🆚 💮 🉑 🔴 🟠 🟡 "
            + "🟢 🔵 🟣 ⚫ ⚪ 🟤 🔺 🔻 🔶 🔷 🔸 🔹 🔲 🔳 ▪️ ▫️ ◾ ◽ "
            + "⬛ ⬜ 🟥 🟧 🟨 🟩 🟦 🟪 ⬆️ ⬇️ ⬅️ ➡️ ↗️ ↘️ ↙️ ↖️ ↕️ "
            + "↔️ ↩️ ↪️ ⤴️ ⤵️ 🔀 🔁 🔂 ▶️ ⏩ ⏭️ ⏯️ ◀️ ⏪ ⏮️ 🔼 ⏫ "
            + "🔽 ⏬ ⏸️ ⏹️ ⏺️ ⏏️ 🎦 🔅 🔆 📶 📳 📴 ♀️ ♂️ ⚧️ ✖️ ➕ ➖ "
            + "➗ 🟰 ♾️ 💲 💱 ™️ ©️ ®️ 〰️ ➰ ➿ 🔚 🔙 🔛 🔝 🔜 ✔️ ☑️ "
            + "🔘 🔴 ⭕ 🔃 🔄 🎵 🎶 ➕ 💤 👀 🗯️ 💭 🗨️ ♠️ ♥️ ♦️ ♣️ 🃏 🀄 🕐 🕑 🕒");

    public static final String[] KAOMOJI = {
            "(๑•̀ㅂ•́)و✧", "(≧▽≦)", "(´▽`ʃ♡ƪ)", "(*≧ω≦)", "(⁄ ⁄•⁄ω⁄•⁄ ⁄)",
            "(╯°□°）╯︵ ┻━┻", "┬─┬ ノ( ゜-゜ノ)", "(¬_¬)", "(눈_눈)", "(;´༎ຶД༎ຶ`)",
            "(ಥ﹏ಥ)", "_(´ཀ`」 ∠)_", "(o_ _)ﾉ", "(￣▽￣)~*", "(≖_≖ )",
            "φ(゜▽゜*)♪", "( •̀ ω •́ )✧", "ヾ(≧▽≦*)o", "(～￣▽￣)～", "╰(*°▽°*)╯",
            "(´･ω･`)?", "（；´д｀）ゞ", "(╬▔皿▔)╯", "┗|｀O′|┛", "(。・∀・)ノ",
            "m(_ _)m", "(づ￣ 3￣)づ", "(づ｡◕‿‿◕｡)づ", "ʕ•ᴥ•ʔ", "(=^･ω･^=)"};

    private static String[] split(String s) {
        return s.trim().split("\\s+");
    }

    /** 分类下标对应 CATEGORIES;0=最近(由调用方拼最近使用),这里返回默认常用。 */
    public static String[] byCategory(int idx) {
        switch (idx) {
            case 1: return FACES;
            case 2: return HANDS;
            case 3: return ANIMALS;
            case 4: return FOOD;
            case 5: return ACTIVITY;
            case 6: return OBJECTS;
            case 7: return SYMBOLS;
            case 8: return KAOMOJI;
            default: return split(COMMON);
        }
    }

    public static int totalCount() {
        return FACES.length + HANDS.length + HEARTS.length + ANIMALS.length
                + FOOD.length + OBJECTS.length + ACTIVITY.length + SYMBOLS.length;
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
            "星星 闪亮=⭐ 🌟 ✨ 💫 🌠",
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
