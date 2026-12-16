package com.wulaxy.xueqingime;

/**
* 中英标点映射 + 符号翻页层(0.0.15)。纯 Java,可在电脑上自测。
*
* 字母键上滑保留第一页常用符号浮现层;完整符号另有独立符号页
* (底行「符号」打开,分类网格可滚动,拉高调整键多露几行)。
* 最上面一排(Q 行)上滑固定 1-0,翻页不动;符号只在下面两排
* (A 行 9 + Z 行 7)加空格左右逗号/句号两键的上滑里翻,
* 每页 18 槽。符号池按常用→标点→数学→货币单位→箭头特殊→希腊
* 的原顺序连续排,共 9 页(最后一页不满,空槽上滑无动作);
* 《》/<> 排在常用末尾,正好落第 1 页逗号/句号键上滑,和以前一样。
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
* 原常用类(数字+常用标点+《》)并入标点,默认序排最前。
* 排序在顶栏上排(常用/时间/自定义/默认,见 SortOrder)。
*/
public static final String[] PANEL_CATEGORY_NAMES = {
"标点", "数学", "货币单位", "箭头特殊", "希腊"};

public static final String[] PAGE_NAMES = {
"常用", "标点", "标点·数学", "数学·货币", "货币单位",
"货币·箭头", "箭头·希腊", "希腊", "希腊"};

/** 最上面一排固定数字,翻页不动。 */
public static final String[] DIGITS = {
"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};

/** 每页符号槽数:A 行 9 + Z 行 7 + 空格左右两键 2。 */
public static final int SLOTS_PER_PAGE = 18;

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
* 某页三行浮现符号,与字母行 qwertyuiop / asdfghjkl / zxcvbnm 对位:
* 第一行永远是固定数字 1-0,第二、三行是本页符号槽的前 16 个。
*/
public static String[][] pageRows(int page, boolean chinese) {
String[] slots = pageSlots(page, chinese);
String[] row2 = new String[9];
String[] row3 = new String[7];
System.arraycopy(slots, 0, row2, 0, 9);
System.arraycopy(slots, 9, row3, 0, 7);
return new String[][]{DIGITS.clone(), row2, row3};
}

/** 本页空格左右两键(逗号/句号)的上滑符号,槽位 17、18。 */
public static String[] bottomUps(int page, boolean chinese) {
String[] slots = pageSlots(page, chinese);
return new String[]{slots[16], slots[17]};
}

/** 本页 18 个符号槽,最后一页不满的槽位是空串。 */
public static String[] pageSlots(int page, boolean chinese) {
String[] pool = pool(chinese);
int start = Math.floorMod(page, PAGE_NAMES.length) * SLOTS_PER_PAGE;
String[] slots = new String[SLOTS_PER_PAGE];
for (int i = 0; i < SLOTS_PER_PAGE; i++) {
slots[i] = start + i < pool.length ? pool[start + i] : "";
}
return slots;
}

/**
* 符号池:六个类目按原顺序展开(常用跳过数字行),
* 《》/<> 插在常用 16 个之后。共 148 个,18 槽一页排 9 页。
*/
private static String[] pool(boolean chinese) {
java.util.List<String> out = new java.util.ArrayList<>();
for (int cat = 0; cat < 6; cat++) {
String[][] rows = categoryRows(cat, chinese);
// 常用类目第一行是数字(已固定顶排),不进池;其余类目三行全进
for (int r = cat == 0 ? 1 : 0; r < 3; r++) {
for (String sym : rows[r]) out.add(sym);
}
if (cat == 0) {
out.add(chinese ? "《" : "<");
out.add(chinese ? "》" : ">");
}
}
return out.toArray(new String[0]);
}

/** 面板分类全部符号(原始顺序):标点=原常用+标点合并去重,其余同原类目。 */
public static String[] panelCategorySymbols(int idx, boolean chinese) {
int panel = Math.floorMod(idx, PANEL_CATEGORY_NAMES.length);
java.util.List<String> out = new java.util.ArrayList<>();
if (panel == 0) {
for (String sym : categorySymbols(0, chinese)) {
if (!out.contains(sym)) out.add(sym);
}
for (String sym : categorySymbols(1, chinese)) {
if (!out.contains(sym)) out.add(sym);
}
} else {
for (String sym : categorySymbols(panel + 1, chinese)) out.add(sym);
}
// 面板扩充层:浮现层槽位有限,只放常用;独立符号页把常见符号补全
// (ASCII 标点中英两种模式都能找到 / \ | ~ ` 等半角符号,
// 不再被中文全角映射藏起来)。去重保证全局只出现一次。
for (String sym : panelExtras(panel, chinese)) {
if (!out.contains(sym)) out.add(sym);
}
return out.toArray(new String[0]);
}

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
case 1: // 标点:第 1 页和底行没有的标点/括号引号,不重复
return chinese? new String[][]{
{"？", "：", "；", "“", "”", "‘", "’", "·", "\\", "/"},
{"「", "」", "『", "』", "〈", "〉", "〖", "〗", "〔"},
{"〕", "、", "…", "△", "▲", "□", "■"},
}: new String[][]{
{"?", ":", ";", "\"", "'", "`", "~", "|", "\\", "/"},
{"「", "」", "{", "}", "〈", "〉", "〖", "〗", "〔"},
{"〕", "、", "…", "△", "▲", "□", "■"},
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
default: // 第 1 页常用:数字 + 常用标点,中英跟随
return chinese? new String[][]{
{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
{"！", "@", "#", "￥", "%", "^", "&", "*", "（"},
{"）", "—", "——", "=", "+", "\u3010", "\u3011"},
}: new String[][]{
{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
{"!", "@", "#", "$", "%", "^", "&", "*", "("},
{")", "-", "_", "=", "+", "[", "]"},
};
}
}

/** 某页某行某列浮现的符号;越界返回空串。 */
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
default: return half; // 数字 @ # % ^ & * + = 等通用符号不变
}
}
}
