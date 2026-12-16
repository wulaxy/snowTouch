package com.wulaxy.xueqingime;

/**
 * 键盘内翻译模式状态机(0.0.9;0.0.28 复用顶栏两行;未打包新设计
 * 双行可输入):不换屏不加高,顶栏两行各是一种语言,右侧框上半/
 * 下半分别点选该行语言,中间 ⇄ 互换上下语言。点哪一行焦点就
 * 在哪一行,打字进该行缓冲,另一行实时出译文;当前输入行有选中
 * 态。译文行尾「上屏」胶囊/回车把译文上屏,留在模式继续下一句。
 * 纯逻辑不依赖 Android,方便自测(tools/TranslateModeSelfTest)。
 *
 * 两行各存一份文本:输入行文本=原文,另一行=译文。点另一行只是
 * 切焦点,两份文本都保留——切过去就能改刚才的译文,改动后对面
 * 行重新翻译。原文变化时旧译文立即失效,防抖翻译回来前不显示
 * 过期结果。异步校验:原文/语言/焦点每次变化 version++,请求带
 * 当时 version,结果回来对不上就丢弃。
 *
 * 未手动干预时自动判向:预填/打字明显是另一行语言,就把文本和
 * 焦点一起挪到那一行(如上方中、下方英时打英文自动落到下行)。
 * 点行/选语言/互换后锁定,不再自动挪,直到退出模式。
 */
public final class TranslateMode {
    /** 可选语言:{代码,单字名,全名},右侧框上下各点选一种。 */
    public static final String[][] LANGS = {
            {"zh-CN", "中", "中文"},
            {"en", "英", "English"},
            {"ja", "日", "日本語"},
            {"ko", "韩", "한국어"}};
    /** 旧语言对表(兼容状态栈/自测):{from 代码,to 代码,from 名,to 名}。 */
    public static final String[][] PAIRS = {
            {"zh-CN", "en", "中", "英"},
            {"en", "zh-CN", "英", "中"},
            {"zh-CN", "ja", "中", "日"},
            {"ja", "zh-CN", "日", "中"},
            {"zh-CN", "ko", "中", "韩"},
            {"ko", "zh-CN", "韩", "中"}};
    /** 旧弹窗六组全名,与 PAIRS 同序(兼容保留)。 */
    public static final String[] PAIR_NAMES = {
            "中文 → English", "English → 中文",
            "中文 → 日本語", "日本語 → 中文",
            "中文 → 한국어", "한국어 → 中文"};

    private boolean active;
    private final int[] lang = {0, 1};              // 上行/下行语言下标
    private final StringBuilder[] text = {
            new StringBuilder(), new StringBuilder()}; // 上行/下行文本
    private int inputRow;                            // 当前输入行 0上 1下
    private String error = "";
    private boolean busy;
    private boolean dirLocked;
    private int version;

    public boolean isActive() { return active; }
    public int inputRow() { return inputRow; }
    public boolean isInputRow(int row) { return inputRow == row; }
    public int langIndex(int row) { return lang[row & 1]; }
    public String langCode(int row) { return LANGS[lang[row & 1]][0]; }
    public String langLabel(int row) { return LANGS[lang[row & 1]][1]; }
    public String topLabel() { return langLabel(0); }
    public String bottomLabel() { return langLabel(1); }
    /** 某一行当前文本(输入行=原文,另一行=译文)。 */
    public String rowText(int row) { return text[row & 1].toString(); }
    public String source() { return text[inputRow].toString(); }
    public String result() { return text[1 - inputRow].toString(); }
    public String error() { return error; }
    public boolean isBusy() { return busy; }
    public boolean zhToEn() {
        return lang[inputRow] == 0 && lang[1 - inputRow] == 1;
    }
    /** 当前方向在旧语言对表里的下标,不在表内(如英→日)返回 -1。 */
    public int pairIndex() {
        for (int i = 0; i < PAIRS.length; i++) {
            if (PAIRS[i][0].equals(fromCode())
                    && PAIRS[i][1].equals(toCode())) return i;
        }
        return -1;
    }
    public String fromCode() { return langCode(inputRow); }
    public String toCode() { return langCode(1 - inputRow); }
    public String fromLabel() { return langLabel(inputRow); }
    public String toLabel() { return langLabel(1 - inputRow); }
    /** 当前方向显示,如「中→英」(输入行→译文行)。 */
    public String pairLabel() { return fromLabel() + "→" + toLabel(); }
    public boolean dirLocked() { return dirLocked; }
    public int version() { return version; }
    public boolean hasSource() { return source().trim().length() > 0; }
    public boolean hasResult() { return !result().trim().isEmpty(); }

    /** 进入模式:上中下英、焦点在上行;预填选中文本按语言落行。 */
    public void enter(String prefill) {
        active = true;
        lang[0] = 0;
        lang[1] = 1;
        inputRow = 0;
        text[0].setLength(0);
        text[1].setLength(0);
        error = "";
        busy = false;
        dirLocked = false;
        if (prefill != null && !prefill.trim().isEmpty()) {
            text[0].append(prefill.trim());
            autoDirection();
        }
        version++;
    }

    /** 退出模式:未上屏文本丢弃(退出按钮文案明确,不偷偷保留)。 */
    public void exit() {
        active = false;
        text[0].setLength(0);
        text[1].setLength(0);
        error = "";
        busy = false;
        dirLocked = false;
        version++;
    }

    /** 点某一行:焦点切过去,两行文本都保留;切后锁定不再自动挪。 */
    public boolean setInputRow(int row) {
        if (!active) return false;
        row &= 1;
        dirLocked = true;
        if (row == inputRow) return false;
        inputRow = row;
        error = "";
        busy = false; // 在途旧方向结果靠 version 丢弃
        version++;
        return true;
    }

    /** 打字/选词/语音进当前输入行缓冲,不上屏。返回文本是否变化。 */
    public boolean append(String s) {
        if (!active || s == null || s.isEmpty()) return false;
        text[inputRow].append(s);
        onSourceChanged();
        return true;
    }

    /** 退格删输入行最后一个字符(代理对整删)。已空返回 false。 */
    public boolean backspace() {
        if (!active || text[inputRow].length() == 0) return false;
        StringBuilder b = text[inputRow];
        int end = b.length() - 1;
        if (end > 0 && Character.isLowSurrogate(b.charAt(end))
                && Character.isHighSurrogate(b.charAt(end - 1))) {
            end--;
        }
        b.setLength(end);
        onSourceChanged();
        return true;
    }

    /** 清空两行文本,留在模式里,焦点不动。 */
    public void clear() {
        if (!active) return;
        text[0].setLength(0);
        text[1].setLength(0);
        error = "";
        busy = false;
        version++;
    }

    /**
     * 中间 ⇄:上下语言互换,两行文本跟着语言一起换位,焦点跟随
     * 原文走(方向不变,译文仍有效不用重译);互换后锁定。
     */
    public void swapLanguages() {
        if (!active) return;
        int t = lang[0]; lang[0] = lang[1]; lang[1] = t;
        String top = text[0].toString();
        text[0].setLength(0); text[0].append(text[1]);
        text[1].setLength(0); text[1].append(top);
        inputRow = 1 - inputRow;
        dirLocked = true;
        error = "";
        busy = false;
        version++;
    }

    /** 旧名兼容:手动互换方向。 */
    public void swapDirection() { swapLanguages(); }

    /**
     * 弹窗给某一行选语言:选定锁定;选到与另一行相同则两行语言
     * 互换(不出现中→中);原文保留,旧译文失效,调用方重新翻译。
     */
    public void selectLanguage(int row, int langIdx) {
        if (!active) return;
        row &= 1;
        langIdx = ((langIdx % LANGS.length) + LANGS.length) % LANGS.length;
        if (langIdx == lang[1 - row]) {
            lang[1 - row] = lang[row];
        }
        lang[row] = langIdx;
        dirLocked = true;
        text[1 - inputRow].setLength(0);
        error = "";
        busy = false;
        version++;
    }

    /** 旧弹窗点选语言对:上行=from、下行=to、焦点回上行并锁定。 */
    public void selectPair(int idx) {
        if (!active) return;
        idx = ((idx % PAIRS.length) + PAIRS.length) % PAIRS.length;
        lang[0] = langIndexOfCode(PAIRS[idx][0]);
        lang[1] = langIndexOfCode(PAIRS[idx][1]);
        // 原文挪到上行,译文失效
        String src = source();
        text[0].setLength(0); text[0].append(src);
        text[1].setLength(0);
        inputRow = 0;
        dirLocked = true;
        error = "";
        busy = false;
        version++;
    }

    /** 状态栈恢复(旧):语言对+锁定,原文已由 enter 预填在上行。 */
    public void restorePair(int idx, boolean locked) {
        if (!active) return;
        idx = ((idx % PAIRS.length) + PAIRS.length) % PAIRS.length;
        lang[0] = langIndexOfCode(PAIRS[idx][0]);
        lang[1] = langIndexOfCode(PAIRS[idx][1]);
        String src = source();
        text[0].setLength(0); text[0].append(src);
        text[1].setLength(0);
        inputRow = 0;
        dirLocked = locked;
        error = "";
        busy = false;
        version++;
    }

    /** 状态栈恢复(新):上下语言+输入行+锁定,原文落到输入行。 */
    public void restoreSlots(int topLang, int bottomLang, int row,
                             boolean locked) {
        if (!active) return;
        String src = source();
        lang[0] = clampLang(topLang);
        lang[1] = clampLang(bottomLang);
        if (lang[0] == lang[1]) lang[1] = (lang[0] + 1) % LANGS.length;
        inputRow = row & 1;
        text[0].setLength(0);
        text[1].setLength(0);
        text[inputRow].append(src);
        dirLocked = locked;
        error = "";
        busy = false;
        version++;
    }

    private static int clampLang(int i) {
        return ((i % LANGS.length) + LANGS.length) % LANGS.length;
    }

    private static int langIndexOfCode(String code) {
        for (int i = 0; i < LANGS.length; i++) {
            if (LANGS[i][0].equals(code)) return i;
        }
        return 0;
    }

    private void onSourceChanged() {
        // 原文变了:旧译文/旧错误立即失效,防抖翻译回来前不显示过期结果
        text[1 - inputRow].setLength(0);
        error = "";
        busy = false;
        autoDirection();
        version++;
    }

    /**
     * 未锁定时自动落行:文本明显是另一行语言,就把文本和焦点一起
     * 挪过去(上中下英打英文落下行,反之落上行)。
     */
    private void autoDirection() {
        if (dirLocked) return;
        int detected = detectLang(source());
        if (detected < 0 || detected == lang[inputRow]) return;
        if (detected != lang[1 - inputRow]) return;
        String src = source();
        text[inputRow].setLength(0);
        inputRow = 1 - inputRow;
        text[inputRow].setLength(0);
        text[inputRow].append(src);
    }

    /** 粗判文本语言:汉字→中,假名→日,谚文→韩,拉丁字母→英。 */
    static int detectLang(String s) {
        if (s == null) return -1;
        int han = 0, kana = 0, hangul = 0, latin = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) han++;
            else if ((c >= 0x3040 && c <= 0x30FF)) kana++;
            else if (c >= 0xAC00 && c <= 0xD7AF) hangul++;
            else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) latin++;
        }
        int best = -1, bestN = 0;
        int[] counts = {han, latin, kana, hangul};
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > bestN) { bestN = counts[i]; best = i; }
        }
        return best;
    }

    /** 发起翻译前调用:标记忙,返回请求要带的 version。 */
    public int beginRequest() {
        busy = true;
        error = "";
        return version;
    }

    /** 译文回来:version 对得上且还在模式里才接受,落到译文行。 */
    public boolean acceptResult(int reqVersion, String s) {
        if (!active || reqVersion != version) return false;
        busy = false;
        error = "";
        text[1 - inputRow].setLength(0);
        if (s != null) text[1 - inputRow].append(s.trim());
        return true;
    }

    /** 翻译失败:同样校验 version,旧请求的失败不盖新输入。 */
    public boolean acceptError(int reqVersion, String message) {
        if (!active || reqVersion != version) return false;
        busy = false;
        text[1 - inputRow].setLength(0);
        error = message == null || message.isEmpty() ? "翻译失败,点按重试" : message;
        return true;
    }

    /**
     * 上屏译文:返回译文行文本并清空两行,留在模式、焦点行不变
     * 继续下一句。没有译文返回空串,调用方不要上屏。
     */
    public String commitResult() {
        if (!active || !hasResult()) return "";
        String out = result();
        text[0].setLength(0);
        text[1].setLength(0);
        error = "";
        busy = false;
        version++;
        return out;
    }
}
