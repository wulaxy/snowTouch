package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.List;

/**
 * 打字反馈状态机(纯逻辑):记录刚上屏的候选/联想,判断随后退格
 * 是否算「退格改掉」;记录空闲行展示过的联想,判断随后打字/选别的是否
 * 算「联想展示未采纳」。时间窗口、文本后缀校验、条数上限都在这里,
 * ImeService 只上报动作;密码框/翻译/搜索/录音的门控仍在界面层。
 */
public final class PinyinFeedback {
    /** 选词后多久内退格才算改掉(毫秒)。 */
    public static final long PICK_WINDOW_MS = 8000L;
    /** 联想未采纳最多记前几条,避免一次打字惩罚整行。 */
    public static final int SHOWN_LIMIT = 3;

    public static final class Pick {
        public final String py;
        public final String prev;
        /** 学习/负反馈用的词(词典简体原文)。 */
        public final String text;
        /** 实际已上屏文本(繁体模式可能不同),退格按它校验后缀。 */
        public final String committed;
        public final boolean assoc;
        public final long at;

        Pick(String py, String prev, String text, String committed,
             boolean assoc, long at) {
            this.py = py;
            this.prev = prev;
            this.text = text;
            this.committed = committed == null ? text : committed;
            this.assoc = assoc;
            this.at = at;
        }
    }

    public static final class Unadopted {
        public final String tail;
        public final List<String> items;

        Unadopted(String tail, List<String> items) {
            this.tail = tail;
            this.items = items;
        }
    }

    private Pick lastPick;
    private String shownTail = "";
    private final List<String> shown = new ArrayList<>();

    /** 选词上屏后记录(拼音前缀 + 词),用于随后退格改掉负反馈。 */
    public void notePick(String py, String text, long now) {
        notePick(py, text, text, now);
    }

    public void notePick(String py, String text, String committed, long now) {
        if (text == null || text.isEmpty()) {
            lastPick = null;
            return;
        }
        lastPick = new Pick(py == null ? "" : py, "", text, committed,
                false, now);
    }

    /** 点联想词上屏后记录(前文 + 词),退格时按联想未采纳处理。 */
    public void noteAssocPick(String prev, String text, long now) {
        noteAssocPick(prev, text, text, now);
    }

    public void noteAssocPick(String prev, String text, String committed,
                              long now) {
        if (text == null || text.isEmpty()) {
            lastPick = null;
            return;
        }
        lastPick = new Pick("", prev == null ? "" : prev, text, committed,
                true, now);
    }

    public void clearPick() {
        lastPick = null;
    }

    /**
     * 退格前调用:光标前文本仍以刚上屏的词结尾且在时间窗口内,
     * 返回该次选词(并消费掉,避免连删重复记账);否则返回 null。
     */
    public Pick onBackspace(String beforeCursor, long now) {
        Pick p = lastPick;
        if (p == null) return null;
        if (now < p.at || now - p.at > PICK_WINDOW_MS) {
            lastPick = null;
            return null;
        }
        if (beforeCursor == null || !beforeCursor.endsWith(p.committed)) {
            lastPick = null;
            return null;
        }
        lastPick = null;
        return p;
    }

    /** 光标处联想刷新后记录展示过的联想(只留前 SHOWN_LIMIT 条)。 */
    public void noteShownPredictions(String tail, List<String> predictions) {
        shownTail = tail == null ? "" : tail;
        shown.clear();
        if (shownTail.isEmpty() || predictions == null) return;
        for (String p : predictions) {
            if (p == null || p.isEmpty()) continue;
            if (shown.size() >= SHOWN_LIMIT) break;
            if (!shown.contains(p)) shown.add(p);
        }
    }

    public void clearShown() {
        shownTail = "";
        shown.clear();
    }

    /**
     * 用户打字/选词/上屏别的动作后调用:返回展示过但未采纳的联想
     * (排除 adopted 相同的词),并清空展示记录;没有则返回 null。
     */
    public Unadopted takeUnadopted(String adopted) {
        if (shown.isEmpty()) {
            clearShown();
            return null;
        }
        List<String> rest = new ArrayList<>();
        for (String s : shown) {
            if (adopted != null && s.equals(adopted)) continue;
            rest.add(s);
        }
        String tail = shownTail;
        clearShown();
        if (tail.isEmpty() || rest.isEmpty()) return null;
        return new Unadopted(tail, rest);
    }
}
