package com.wulaxy.xueqingime;

/**
* 中英标点映射 + 符号翻页层(0.0.15)。纯 Java,可在电脑上自测。
*
* 字母键上滑保留第一页常用符号浮现层;完整符号另有独立符号页
* (底行「符号」打开,分类网格可滚动,拉高调整键多露几行)。
* 0.0.75 符号顺序沿用豆包 A/Z/Q/底行原序,但键面第一页按常用度与
* 中英相关性筛选:数字键单独一排(点按 1-0,上滑/下滑各带一排符号);
* A 行上滑 - / : ; ( ) ~ ' "(9);Z 行上滑 @ _ # & ? ! …(7);底行
* 逗号/句号上滑 <>/《》(2);Q 行上滑 { } [ ] \ $ % * = +(10);
* 数字上滑 | ` × ÷ ± ≠ ≈ ≤ ≥ ∞(10);数字下滑 √ ℃ ° € £ ¢ ← → ↑ ↓(10)。
* 中文模式同槽出全角对应(— 、 ： ； （ ） ～ ‘ “ / @ —— # & ？ ！ … /
* ｛ ｝ 【 】 ＼ ￥ % * = + / ｜ · × ÷ ± ≠ ≈ ≤ ≥ ∞),英文模式同槽
* 半角,中英一一同槽对应。
* 不常用括号/几何(「」『』〈〉〖〗〔〕△▲□■)与生僻数学/货币/希腊
* 不进第一页,仍留在符号页和 148 个符号池的后续页(池大小不变,只是
* 第一页 48 槽先放常用符号,48 槽一页共 4 页,最后一页不满、空槽上滑无动作)。
* 独立符号页是下滑滚动的,不照豆包分页硬拆成一堆小类:
* 只分标点/数学/货币单位/箭头特殊/希腊/其他文字六大段连续
* 下滑,点分类只是定位到该段。同一符号在整个符号页只出现
* 一次,跨段也不重复凑数(全局去重,先出现的段保留)。
*
* 去重规则:同一符号在符号池里只出现一次(固定数字行除外)。
* 中文全角/英文半角是同一槽位的两种样子(如 ！/!),不算重复;
* 底行 ，。/,. 本身不进浮现层。PunctSelfTest 有全局无重复断言。
*/
public final class Punct {
private Punct() {
}

public static final String[] CATEGORY_NAMES = {
"常用", "标点", "数学", "货币单位", "箭头特殊", "希腊"};

/**
* 面板下排分类(顶栏下排):常用是排序不是分类,不进这里;
* 原常用类(豆包序标点+《》+数字)并入标点,默认序排最前。
* 排序在顶栏上排(常用/时间/自定义/默认,见 SortOrder)。
*/
public static final String[] PANEL_CATEGORY_NAMES = {
"标点", "数学", "货币单位", "箭头特殊", "希腊", "其他文字"};

public static final String[] PAGE_NAMES = {
"常用·标点·数学", "数学·货币", "箭头·希腊", "希腊"};

/** 数字键一排固定数字(点按出字,单独成行)。 */
public static final String[] DIGITS = {
"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};

/** 每页符号槽数:A 9 + Z 7 + 底行 2 + Q 10 + 数字上滑 10 + 数字下滑 10。 */
public static final int SLOTS_PER_PAGE = 48;
/** 各排槽位起点与长度(与 pageSlots 下标一致)。 */
public static final int A_START = 0, A_LEN = 9;
public static final int Z_START = 9, Z_LEN = 7;
public static final int BOTTOM_START = 16, BOTTOM_LEN = 2;
public static final int Q_START = 18, Q_LEN = 10;
public static final int DIGIT_UP_START = 28, DIGIT_LEN = 10;
public static final int DIGIT_DOWN_START = 38, DIGIT_LEN2 = 10;

public static int pageCount() {
return PAGE_NAMES.length;
}

public static String pageName(int page) {
return PAGE_NAMES[Math.floorMod(page, PAGE_NAMES.length)];
}

/** 翻下一页(底行「下一页」点按,到头回第一页)。 */
public static int nextPage(int page) {
return Math.floorMod(page + 1, PAGE_NAMES.length);
}

/** 翻上一页(底行「上一页」点按,到头回最后一页)。 */
public static int prevPage(int page) {
return Math.floorMod(page - 1, PAGE_NAMES.length);
}

/**
* 某页五行浮现符号,按键盘从上到下:
* [0] 数字键上滑(10)、[1] Q 行上滑(10)、[2] A 行上滑(9)、
* [3] Z 行上滑(7)、[4] 数字键下滑(10)。
*/
public static String[][] pageRows(int page, boolean chinese) {
String[] slots = pageSlots(page, chinese);
return new String[][]{
range(slots, DIGIT_UP_START, DIGIT_LEN),
range(slots, Q_START, Q_LEN),
range(slots, A_START, A_LEN),
range(slots, Z_START, Z_LEN),
range(slots, DIGIT_DOWN_START, DIGIT_LEN2)};
}

private static String[] range(String[] src, int start, int len) {
String[] out = new String[len];
System.arraycopy(src, start, out, 0, len);
return out;
}

/** 数字键上滑一排 10 个。 */
public static String[] digitUps(int page, boolean chinese) {
return range(pageSlots(page, chinese), DIGIT_UP_START, DIGIT_LEN);
}

/** 数字键下滑一排 10 个。 */
public static String[] digitDowns(int page, boolean chinese) {
return range(pageSlots(page, chinese), DIGIT_DOWN_START, DIGIT_LEN2);
}

/** Q 行字母键上滑 10 个。 */
public static String[] qUps(int page, boolean chinese) {
return range(pageSlots(page, chinese), Q_START, Q_LEN);
}

/** A 行字母键上滑 9 个。 */
public static String[] aUps(int page, boolean chinese) {
return range(pageSlots(page, chinese), A_START, A_LEN);
}

/** Z 行字母键上滑 7 个。 */
public static String[] zUps(int page, boolean chinese) {
return range(pageSlots(page, chinese), Z_START, Z_LEN);
}

/** 本页空格左右两键(逗号/句号)的上滑符号,槽位 16、17。 */
public static String[] bottomUps(int page, boolean chinese) {
return range(pageSlots(page, chinese), BOTTOM_START, BOTTOM_LEN);
}

/** 本页 48 个符号槽,最后一页不满的槽位是空串。 */
public static String[] pageSlots(int page, boolean chinese) {
String[] pool = pool(chinese);
int start = Math.floorMod(page, PAGE_NAMES.length) * SLOTS_PER_PAGE;
String[] slots = new String[SLOTS_PER_PAGE];
for (int i = 0; i < SLOTS_PER_PAGE; i++) {
slots[i] = start + i < pool.length ? pool[start + i] : "";
}
return slots;
}

/** 符号语言:0.0.75 中英键按下即切语言,不再另叠临时翻转;
* 保留纯逻辑函数供符号页/自测直接表达两种语言的对应关系。 */
public static boolean symbolChinese(boolean chinese, boolean tempFlip) {
return tempFlip ? !chinese : chinese;
}

/**
* 键面第一页 48 槽(英文半角),槽位顺序:
* A 9 / Z 7 / 底行 2 / Q 10 / 数字上滑 10 / 数字下滑 10。
* 中文模式每格用 map(en, true) 得全角,天然同槽对应。
* 口径:中文优先常用全角标点、英文优先常用半角符号;不常用括号/几何、
* 生僻数学/货币单位留在符号页,不进第一页。
*/
private static final String[] KEY_FACE_EN = {
"-", "/", ":", ";", "(", ")", "~", "'", "\"",
"@", "_", "#", "&", "?", "!", "…",
"<", ">",
"{", "}", "[", "]", "\\", "$", "%", "*", "=", "+",
"|", "`", "×", "÷", "±", "≠", "≈", "≤", "≥", "∞",
"√", "℃", "°", "€", "£", "¢", "←", "→", "↑", "↓",
};

private static String[] keyFaceSymbols(boolean chinese) {
String[] out = new String[KEY_FACE_EN.length];
for (int i = 0; i < out.length; i++) {
out[i] = chinese ? map(KEY_FACE_EN[i], true) : KEY_FACE_EN[i];
}
return out;
}

/**
* 符号池:第一页放筛选后的常用 48 槽,其后接原六类目顺序的剩余符号
* (常用跳过数字行,《》/<> 在常用里);总共仍 148 个不增不减,48 槽一页 4 页。
*/
private static String[] pool(boolean chinese) {
String[] keyFace = keyFaceSymbols(chinese);
java.util.List<String> out = new java.util.ArrayList<>();
java.util.Set<String> seen = new java.util.HashSet<>();
for (String sym : keyFace) {
if (seen.add(sym)) out.add(sym);
}
for (int cat = 0; cat < 6; cat++) {
String[][] rows = categoryRows(cat, chinese);
// 常用类目第一行是数字(已固定顶排),不进池;其余类目三行全进
for (int r = cat == 0 ? 1 : 0; r < 3; r++) {
for (String sym : rows[r]) {
if (seen.add(sym)) out.add(sym);
}
}
if (cat == 0) {
for (String sym : new String[]{chinese ? "《" : "<",
chinese ? "》" : ">"}) {
if (seen.add(sym)) out.add(sym);
}
}
}
return out.toArray(new String[0]);
}

/** 面板某段全部符号:六大段连续下滑,不硬拆小类;
* 全局去重——前面段已出现的符号后面段不再重复。 */
public static String[] panelCategorySymbols(int idx, boolean chinese) {
int panel = Math.floorMod(idx, PANEL_CATEGORY_NAMES.length);
java.util.Set<String> seen = new java.util.HashSet<>();
for (int cat = 0; cat < panel; cat++) {
seen.addAll(rawPanelCategory(cat, chinese));
}
java.util.List<String> out = new java.util.ArrayList<>();
for (String sym : rawPanelCategory(panel, chinese)) {
if (seen.add(sym)) out.add(sym);
}
return out.toArray(new String[0]);
}

/** 六大段的原始符号来源(段内可重复,出门前全局去重)。 */
private static java.util.List<String> rawPanelCategory(
int panel, boolean chinese) {
java.util.List<String> out = new java.util.ArrayList<>();
switch (panel) {
case 1: // 数学
addAll(out, categorySymbols(2, chinese));
addAll(out, splitSyms(SYMBOL_SOURCES[4]));
addAll(out, panelExtras(1, chinese));
addAll(out, splitSyms(SYMBOL_SOURCES[7])); // 上下标
break;
case 2: // 货币单位
addAll(out, categorySymbols(3, chinese));
addAll(out, splitSyms(SYMBOL_SOURCES[3]));
addAll(out, panelExtras(2, chinese));
break;
case 3: // 箭头特殊
addAll(out, categorySymbols(4, chinese));
addAll(out, panelExtras(3, chinese));
addAll(out, splitSyms(SYMBOL_SOURCES[20]));
addAll(out, splitSyms(SYMBOL_SOURCES[21]));
break;
case 4: // 希腊
addAll(out, categorySymbols(5, chinese));
addAll(out, splitSyms(SYMBOL_SOURCES[15]));
addAll(out, splitSyms(SYMBOL_SOURCES[16]));
addAll(out, panelExtras(4, chinese));
break;
case 5: // 其他文字:中文数字/圈号/拼音/假名/拉丁,不再逐个拆类
for (int src : new int[]{5, 6, 8, 9, 10, 11, 12, 13, 14,
17, 18, 19}) {
addAll(out, splitSyms(SYMBOL_SOURCES[src]));
}
break;
default: // 标点:数字、逗号句号、书名号/尖括号打头
addAll(out, DIGITS);
out.add(comma(chinese));
out.add(period(chinese));
out.add(chinese ? "《" : "<");
out.add(chinese ? "》" : ">");
addAll(out, categorySymbols(0, chinese));
addAll(out, categorySymbols(1, chinese));
addAll(out, splitSyms(SYMBOL_SOURCES[0]));
addAll(out, splitSyms(SYMBOL_SOURCES[1]));
addAll(out, splitSyms(SYMBOL_SOURCES[2])); // 括号引号
addAll(out, splitSyms("¦ ´ ¡ ¿ ¨ ‖"));
addAll(out, panelExtras(0, chinese));
break;
}
return out;
}

private static void addAll(java.util.List<String> out, String[] syms) {
for (String sym : syms) out.add(sym);
}

/** 符号来源表(原豆包截图各页符号,只作素材池,不再当分类)。 */
private static final String[] SYMBOL_SOURCES = {
"- / | \\ 【 】 “ ” 「 」 ~ — ： ； 《 》 ￥ # @ · ， 、 。 ？ ！ …",
"- _ | # % & ^ * + = ~ / : ; ( ) $ @ \" · . , ? ! … '",
"【 】 「 」 ( ) [ ] { } 〔 〕 『 』 〈 〉 〖 〗 《 》 « » ‘ ’ “ ”",
"$ ￥ £ € ¢ ฿ ¤",
"+ - × ÷ / = ≠ ≈ > < · ± ^ % ‰ ‱ ≥ ≤ ≮ ≯ √ ∛ ∜",
"(一) (二) (三) (四) (五) (六) (七) (八) (九) (十) 壹 贰 叁 肆 伍 陆 柒 捌 玖 拾 Ⅶ Ⅷ Ⅸ Ⅹ Ⅺ Ⅻ",
"① ② ③ ④ ⑤ ⑥ ⑦ ⑧ ⑨ ⑩ ❶ ❷ ❸ ❹ ❺ ❻ ❼ ❽ ❾ ❿ Ⅰ Ⅱ Ⅲ Ⅳ Ⅴ Ⅵ",
"⁰ ¹ ² ³ ⁴ ⁵ ⁶ ⁷ ⁸ ⁹ ₀ ₁ ₂ ₃ ₄ ₅ ₆ ₇ ₈ ₉ ₐ ₑ ₒ ₓ ₔ ᵢ ₙ",
"ā á ǎ à ō ó ǒ ò ǖ ǘ ē é ě è ī í ǐ ì ǚ ǜ ū ú ǔ ù",
"あ い う え お か き く け こ さ し す せ そ た ち つ て と ぁ ぃ ぅ ぇ ぉ っ わ",
"な に ぬ ね の は ひ ふ へ ほ ま み む め も ら り る れ ろ や ゆ よ ゃ ゅ ょ",
"が ぎ ぐ げ ご ざ じ ず ぜ ぞ だ ぢ づ で ど ば び ぶ べ ぼ ぱ ぴ ぷ ぺ ぽ",
"ア イ ウ エ オ カ キ ク ケ コ サ シ ス セ ソ タ チ ツ テ ト ァ ィ ゥ ェ ォ ッ",
"ナ ニ ヌ ネ ノ ハ ヒ フ ヘ ホ マ ミ ム メ モ ラ リ ル レ ロ ヤ ユ ヨ ャ ュ ョ ヲ",
"ガ ギ グ ゲ ゴ ザ ジ ズ ゼ ゾ ダ ヂ ヅ デ ド バ ビ ブ ベ ボ パ ピ プ ペ ポ",
"Α Β Γ Δ Ε Ζ Η Θ Ι Κ Λ Μ Ν Ξ Ο Π Ρ Σ Τ Υ Φ Χ Ψ Ω",
"α β γ δ ε ζ η θ ι κ λ μ ν ξ ο π ρ σ τ υ φ χ ψ ω ς",
"Á É Í Ó Ú À È Ì Ò Ù Â Ê Î Ô Û Ä Ë Ï Ö Ü Ą Ę Į Ų",
"á é í ó ú à è ì ò ù â ê î ô û ä ë ï ö ü ą ę į ų",
"Ç Ş Ã Õ Ñ Æ Œ Ø Ĳ ẞ ç ş ã õ ñ æ œ ø ĳ ß Þ þ Ý ý Ÿ ÿ",
"︵ ︷ ┌ ︻ ︽ ↑ ← ↖ ↗ ☑ ︶ ︸ └ ︼ ︾ ↓ → ↘ ↙ ☒ ℗ ® © ℡ ™ Co.",
"✦ ✧ ❄ ❅ 〰 ∿ ⚡ ☀ ☾ ☽ ♩ ♪ ♫ ♬ ♭ ♮ ♯ 𝄞 𝄢 ⌘ 𝄫 𝄪 ◐ ◑ ⊙",
};

/**
* 各面板分类扩充符号(只进独立符号页,不进上滑浮现层)。
* 按 Unicode 常用区块人工审计补齐:ASCII 标点全集、中文标点、
* 数学关系/集合、货币单位、箭头几何、希腊大写。避开生僻字形
* (真机字体缺字会出豆腐块),只收安卓系统字体普遍覆盖的。
*/
private static String[] panelExtras(int panel, boolean chinese) {
switch (panel) {
case 1: // 数学扩充:关系/集合/逻辑/分数/上下标
return splitSyms("＋ － ＝ ＜ ＞ ≦ ≧ ≪ ≫ ≡ ≢ ≅ ∼ ∽ "
+ "∠ ⊥ ∥ ∶ ∷ ∧ ∨ ¬ ⊕ ⊗ ⊙ ∘ ∙ ⋅ ⋯ "
+ "∅ ⊆ ⊇ ⊄ ⊅ ⊈ ⊉ ∋ ∌ "
+ "½ ⅓ ⅔ ¼ ¾ ⅕ ⅖ ⅗ ⅘ ⅙ ⅚ ⅛ ⅜ ⅝ ⅞ "
+ "¹ ² ³ ⁴ ⁵ ⁶ ⁷ ⁸ ⁹ ⁰ ₁ ₂ ₃ ₄ ₅ ₆ ₇ ₈ ₉ ₀ ⁺ ⁻ ⁼ ₊ ₋ ₌");
case 2: // 货币单位扩充
return splitSyms("¥ ￠ ￡ ₩ ₽ ₹ ₺ ฿ ₫ ₴ ₸ ₿ ¤ "
+ "℃ ℉ ° ‰ ‱ № ℡ § † ‡ ′ ″ ‼ ⁉ "
+ "㎜ ㎝ ㎞ ㎏ ㎖ ㎡ ℓ ㏄ ㏎ ㎐ ㎒ ㎓ ㎔ ㎧ ㎨ ㎩ ㎪ ㎫ ㎬ ㎭ ㎮ ㎯ ㎰ ㎱ ㎲ ㎳ ㎴ ㎵ ㎶ ㎷ ㎸ ㎹ ㎺ ㎻ ㎼ ㎽ ㎾ ㎿");
case 3: // 箭头特殊扩充:几何/星月/牌面棋子/天气/圈号
return splitSyms("○ ● ◎ ◉ ◐ ◑ ◒ ◓ ◔ ◕ ◖ ◗ ◦ ◯ "
+ "▢ ▣ ▤ ▥ ▦ ▧ ▨ ▩ ▪ ▫ ▬ ▭ ▮ ▯ ▰ ▱ ▴ ▵ ▶ ▷ ▸ ▹ ► ▻ ▾ ▿ ◀ ◁ ◂ ◃ ◄ ◅ ◆ ◇ ◈ ◊ "
+ "✦ ✧ ✩ ✪ ✫ ✬ ✭ ✮ ✯ ✰ ✱ ✲ ✳ ✴ ✵ ✶ ✷ ✸ ✹ ✺ ✻ ✼ ✽ ✾ ✿ ❀ ❁ ❂ ❃ ❄ ❅ ❆ ❇ ❈ ❉ ❊ ❋ "
+ "☀ ☁ ☂ ☃ ☄ ☎ ☏ ☐ ☑ ☒ ☓ ☔ ☕ ☘ ☙ ☚ ☛ ☜ ☝ ☞ ☟ ☠ ☢ ☣ ☤ ☥ ☦ ☧ ☨ ☩ ☪ ☫ ☬ ☭ ☮ ☯ "
+ "☸ ☹ ☺ ☻ ☼ ☽ ☾ ☿ ♀ ♂ ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ ♔ ♕ ♖ ♗ ♘ ♙ ♚ ♛ ♜ ♝ ♞ ♟ "
+ "♡ ♢ ♤ ♧ ♨ ♩ ♪ ♫ ♬ ♭ ♮ ♯ ♰ ♱ ♲ ♻ ♾ ♿ "
+ "⚀ ⚁ ⚂ ⚃ ⚄ ⚅ ⚐ ⚑ ⚒ ⚓ ⚔ ⚕ ⚖ ⚗ ⚙ ⚛ ⚜ ⚠ ⚡ ⚪ ⚫ ⚽ ⚾ "
+ "⛄ ⛅ ⛈ ⛔ ⛪ ⛰ ⛲ ⛳ ⛵ ⛺ ⛽ "
+ "↚ ↛ ↜ ↝ ↞ ↟ ↠ ↡ ↢ ↣ ↤ ↥ ↦ ↧ ↨ ↩ ↪ ↫ ↬ ↭ ↮ ↯ ↰ ↱ ↲ ↳ ↴ ↵ ↶ ↷ ↸ ↹ ↺ ↻ ↼ ↽ ↾ ↿ "
+ "⇀ ⇁ ⇂ ⇃ ⇄ ⇅ ⇆ ⇇ ⇈ ⇉ ⇊ ⇋ ⇌ ⇍ ⇎ ⇏ ⇐ ⇑ ⇒ ⇓ ⇔ ⇕ ⇖ ⇗ ⇘ ⇙ ⇚ ⇛ ⇜ ⇝ ⇞ ⇟ ⇠ ⇡ ⇢ ⇣ ⇤ ⇥ ⇦ ⇧ ⇨ ⇩ "
+ "⟵ ⟶ ⟷ ⟸ ⟹ ⟺ ⟼ ⟽ ⟾ ⟿ "
+ "⤴ ⤵ ⤶ ⤷ ⤸ ⤹ ⤺ ⤻ ⤼ ⤽ ⤾ ⤿ "
+ "✔ ✕ ✖ ✘ ✙ ✚ ✛ ✜ ✝ ✞ ✟ ✠ ✡ ✢ ✣ ✤ ✥ "
+ "① ② ③ ④ ⑤ ⑥ ⑦ ⑧ ⑨ ⑩ ⑪ ⑫ ⑬ ⑭ ⑮ ⑯ ⑰ ⑱ ⑲ ⑳ "
+ "❶ ❷ ❸ ❹ ❺ ❻ ❼ ❽ ❾ ❿ ➀ ➁ ➂ ➃ ➄ ➅ ➆ ➇ ➈ ➉ "
+ "⓪");
case 4: // 希腊扩充:大写全集+常用变体
return splitSyms("Α Β Γ Δ Ε Ζ Η Θ Ι Κ Λ Μ Ν Ξ Ο Π Ρ Σ Τ Υ Φ Χ Ψ Ω "
+ "ϐ ϑ ϕ ϖ ϰ ϱ ϲ ϴ ϵ");
default: // 标点扩充:ASCII 半角全集+全角+中文标点
return splitSyms(chinese
? "。 ， 、 ； ： ？ ！ · … — —— ～ "
+ "“ ” ‘ ’ ‚ „ ‹ › « » 「 」 『 』 〈 〉 《 》 【 】 〔 〕 〖 〗 〘 〙 〚 〛 "
+ "（ ） ｛ ｝ ［ ］ ／ ＼ ｜ ～ ｀ ＂ ＇ ＿ ＊ ＆ ％ ＃ ＠ "
+ "/ \\ | ~ ` \" ' - _ $ { } [ ] < > ( ) ! ? : ; , . + = * & % # @ ^ "
+ "〃 々 〆 〇 〄 〒 〓 ￣ ‾ ⁂ ⁎ ⁑ ― ‐ ‑ ‒ –"
: "。 ， 、 ； ： ？ ！ · … — —— ～ "
+ "“ ” ‘ ’ ‚ „ ‹ › « » 「 」 『 』 〈 〉 《 》 【 】 〔 〕 〖 〗 〘 〙 〚 〛 "
+ "（ ） ｛ ｝ ［ ］ ／ ＼ ｜ ～ ｀ ＂ ＇ ＿ ＊ ＆ ％ ＃ ＠ "
+ "/ \\ | ~ ` \" ' - _ $ { } [ ] < > ( ) ! ? : ; , . + = * & % # @ ^ "
+ "〃 々 〆 〇 〄 〒 〓 ￣ ‾ ⁂ ⁎ ⁑ ― ‐ ‑ ‒ –");
}
}

private static String[] splitSyms(String s) {
return s.trim().split("\\s+");
}

/** 符号页某类目全部符号(常用含数字与《》),按类目原顺序。 */
public static String[] categorySymbols(int cat, boolean chinese) {
java.util.List<String> out = new java.util.ArrayList<>();
for (String[] row : categoryRows(cat, chinese)) {
for (String sym : row) out.add(sym);
}
if (Math.floorMod(cat, 6) == 0) {
out.add(chinese ? "《" : "<");
out.add(chinese ? "》" : ">");
}
return out.toArray(new String[0]);
}

/**
* 六个类目的原始三行:常用第一行是数字,其余类目三行全是符号。
* 常用/标点中英标点跟随,其余类目中英一致。
*/
private static String[][] categoryRows(int cat, boolean chinese) {
switch (Math.floorMod(cat, 6)) {
case 1: // 标点:豆包第一页没有的其余标点/括号引号,不重复;中英同槽全/半角对应
return chinese? new String[][]{
{"｛", "｝", "【", "】", "＼", "￥", "%", "*", "=", "+"},
{"｜", "·", "「", "」", "『", "』", "〈", "〉", "〖"},
{"〗", "〔", "〕", "△", "▲", "□", "■"},
}: new String[][]{
{"{", "}", "[", "]", "\\", "$", "%", "*", "=", "+"},
{"|", "`", "「", "」", "『", "』", "〈", "〉", "〖"},
{"〗", "〔", "〕", "△", "▲", "□", "■"},
};
case 2: // 数学
return new String[][]{
{"×", "÷", "≠", "≈", "≤", "≥", "∞", "√", "∝", "±"},
{"∓", "∑", "∏", "∫", "∂", "∇", "∈", "∉", "⊂"},
{"⊃", "∩", "∪", "∀", "∃", "∴", "∵"},
};
case 3: // 货币单位(￥/$ 已在第 1 页,不重复)
return new String[][]{
{"€", "£", "¢", "₩", "₽", "₹", "₺", "฿", "₫", "₴"},
{"₿", "¤", "°", "℃", "℉", "‰", "№", "℡", "§"},
{"㎡", "㎏", "㎞", "㎝", "㎜", "㎖", "ℓ"},
};
case 4: // 箭头特殊
return new String[][]{
{"←", "→", "↑", "↓", "↔", "↕", "↖", "↗", "↘", "↙"},
{"★", "☆", "♥", "♠", "♣", "♦", "♪", "♫", "✓"},
{"✗", "©", "®", "™", "•", "※", "¶"},
};
case 5: // 希腊:小写 24 个 + ΔΩ(π 只在这里出现)
return new String[][]{
{"α", "β", "γ", "δ", "ε", "ζ", "η", "θ", "ι", "κ"},
{"λ", "μ", "ν", "ξ", "ο", "π", "ρ", "σ", "τ"},
{"υ", "φ", "χ", "ψ", "ω", "Δ", "Ω"},
};
default: // 第 1 页常用:豆包序,数字 + A/Z 两行标点,中英同槽全角对应
return chinese? new String[][]{
{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
{"—", "、", "：", "；", "（", "）", "～", "‘", "“"},
{"@", "——", "#", "&", "？", "！", "…"},
}: new String[][]{
{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
{"-", "/", ":", ";", "(", ")", "~", "'", "\""},
{"@", "_", "#", "&", "?", "!", "…"},
};
}
}

/** 某页某行某列浮现的符号(行序同 pageRows);越界返回空串。 */
public static String symbolAt(int page, int row, int col, boolean chinese) {
String[][] rows = pageRows(page, chinese);
if (row < 0 || row >= rows.length || col < 0 || col >= rows[row].length) {
return "";
}
return rows[row][col];
}

public static String comma(boolean chinese) {
return chinese? "，": ",";
}

public static String period(boolean chinese) {
return chinese? "。": ".";
}

/** 单个半角标点在当前模式下上屏的样子;非标点原样返回。 */
public static String map(String half, boolean chinese) {
if (!chinese || half == null || half.length()!= 1) return half;
switch (half.charAt(0)) {
case ',': return "，";
case '.': return "。";
case '?': return "？";
case '!': return "！";
case ':': return "：";
case ';': return "；";
case '(': return "（";
case ')': return "）";
case '[': return "\u3010";
case ']': return "\u3011";
case '{': return "｛";
case '}': return "｝";
case '<': return "《";
case '>': return "》";
case '/': return "、";
case '\\': return "＼";
case '-': return "—";
case '_': return "——";
case '$': return "￥";
case '~': return "～";
case '`': return "·";
case '|': return "｜";
case '\'': return "‘";
case '"': return "“";
default: return half; // 数字 @ # % ^ & * + = 等通用符号不变
}
}
}
