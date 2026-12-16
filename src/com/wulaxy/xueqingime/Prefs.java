package com.wulaxy.xueqingime;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/** 本机设置与剪贴板历史,输入法和设置页共用。WebDAV 密码只存这里,不写日志。 */
public final class Prefs {
    public static final String MODEL_URL =
            "https://huggingface.co/yiyu-earth/sherpa-onnx-paraformer-zh-2024-04-25"
                    + "/resolve/main/model.int8.onnx";
    /** 预期大小(2026-12-16 实测 HF):完整性校验与"已下好跳过"用。 */
    public static final long MODEL_SIZE = 243371212L;
    public static final long TOKENS_SIZE = 75756L;
    public static final String TOKENS_URL =
            "https://huggingface.co/yiyu-earth/sherpa-onnx-paraformer-zh-2024-04-25"
                    + "/resolve/main/tokens.txt";
    /** Silero VAD(sherpa-onnx 官方 asr-models 发布件,643854 字节)。 */
    public static final String VAD_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download"
                    + "/asr-models/silero_vad.onnx";
    public static final long VAD_SIZE = 643854L;
    /**
     * 本地标点 ct-transformer zh-en int8(约 75.5MB)。官方只发
     * punctuation-models 的 tar.bz2 包,单文件直链用 HF 镜像
     * (与 Paraformer 模型同为 HF 镜像下载)。精确字节数未核实,
     * PUNCT_SIZE=0 表示未知:ModelDownload 按服务器报的总大小
     * 校验下满才改名启用,就绪判定用下限阈值。
     */
    public static final String PUNCT_URL =
            "https://huggingface.co/ranger810"
                    + "/sherpa-onnx-punct-ct-transformer-zh-en-vocab272727-2024-04-12-int8"
                    + "/resolve/main/model.int8.onnx";
    public static final long PUNCT_SIZE = 0L;
    /** 标点模型就绪下限(正式名只在下满后改名启用,半成品在 .part)。 */
    public static final long PUNCT_MIN_SIZE = 70_000_000L;

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("xueqing", Context.MODE_PRIVATE);
    }

    public static String deviceName() {
        String m = Build.MODEL == null ? "android" : Build.MODEL;
        return m;
    }

    public static String webdavBase(Context c) {
        return sp(c).getString("dav_base", WebDavClient.DEFAULT_BASE);
    }

    public static String webdavUser(Context c) {
        return sp(c).getString("dav_user", "");
    }

    public static String webdavPassword(Context c) {
        return sp(c).getString("dav_pass", "");
    }

    public static boolean webdavConfigured(Context c) {
        return !webdavUser(c).trim().isEmpty() && !webdavPassword(c).isEmpty();
    }

    public static WebDavClient webdav(Context c) {
        return new WebDavClient(webdavBase(c), webdavUser(c), webdavPassword(c));
    }

    public static List<ClipboardData.Entry> clipboard(Context c) {
        try {
            return ClipboardData.prune(
                    ClipboardData.fromJson(sp(c).getString("clip_json", "")),
                    clipMax(c), clipKeepDays(c), System.currentTimeMillis());
        } catch (Exception e) {
            return ClipboardData.merge(null, null);
        }
    }

    /** 固定条目(Gboard 式):只存本机文本集合,不改同步数据格式。 */
    public static Set<String> pinnedClips(Context c) {
        return new HashSet<>(sp(c).getStringSet("clip_pinned", new HashSet<>()));
    }

    public static void setClipPinned(Context c, String text, boolean pinned) {
        Set<String> set = pinnedClips(c);
        if (pinned) set.add(text); else set.remove(text);
        sp(c).edit().putStringSet("clip_pinned", set).apply();
    }

    /** 剪贴板粘贴次数(常用/优先排序):只存本机,不进同步。 */
    public static Map<String, Integer> clipUseCounts(Context c) {
        Map<String, Integer> out = new HashMap<>();
        try {
            Object root = Json.parse(sp(c).getString("clip_use", ""));
            if (root instanceof Map) {
                for (Map.Entry<?, ?> e : ((Map<?, ?>) root).entrySet()) {
                    if (e.getKey() instanceof String
                            && e.getValue() instanceof Number) {
                        out.put((String) e.getKey(),
                                ((Number) e.getValue()).intValue());
                    }
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static void bumpClipUse(Context c, String text) {
        Map<String, Integer> counts = clipUseCounts(c);
        counts.put(text, counts.getOrDefault(text, 0) + 1);
        Map<String, Object> root = new HashMap<>();
        root.putAll(counts);
        sp(c).edit().putString("clip_use", Json.stringify(root)).apply();
    }

    public static void saveClipboard(Context c, List<ClipboardData.Entry> entries) {
        saveClipAll(c, entries, clipImages(c), tombstones(c));
    }

    /** 图片条目(文件在私有目录 clip_images/,这里只存元数据)。 */
    public static List<ClipboardData.ImageEntry> clipImages(Context c) {
        try {
            return ClipboardData.pruneImages(
                    ClipboardData.imagesFromJson(sp(c).getString("clip_json", "")),
                    ClipboardData.IMAGE_MAX, clipKeepDays(c),
                    System.currentTimeMillis(), pinnedClips(c));
        } catch (Exception e) {
            return new java.util.ArrayList<>();
        }
    }

    public static List<ClipboardData.Tombstone> tombstones(Context c) {
        try {
            return ClipboardData.tombstonesFromJson(
                    sp(c).getString("clip_json", ""));
        } catch (Exception e) {
            return new java.util.ArrayList<>();
        }
    }

    /** 文字+图片+墓碑一份 JSON 存本机;推云端时另走 syncOnly 版本。 */
    public static void saveClipAll(Context c, List<ClipboardData.Entry> entries,
            List<ClipboardData.ImageEntry> images,
            List<ClipboardData.Tombstone> tombs) {
        long now = System.currentTimeMillis();
        List<ClipboardData.Entry> pruned = ClipboardData.prune(entries,
                clipMax(c), clipKeepDays(c), now);
        List<ClipboardData.ImageEntry> keptImages = ClipboardData.pruneImages(
                images, ClipboardData.IMAGE_MAX, clipKeepDays(c), now,
                pinnedClips(c));
        sp(c).edit().putString("clip_json", ClipboardData.toJson(
                pruned, deviceName(), null, keptImages,
                ClipboardData.mergeTombstones(tombs, null), false)).apply();
    }

    public static void saveClipImages(Context c,
            List<ClipboardData.ImageEntry> images) {
        saveClipAll(c, clipboard(c), images, tombstones(c));
    }

    public static void addTombstone(Context c, String key) {
        List<ClipboardData.Tombstone> tombs = tombstones(c);
        // 删除/移出先记待同步墓碑,推上远端后才算其他设备知道
        tombs.add(new ClipboardData.Tombstone(key,
                System.currentTimeMillis(), false));
        saveClipAll(c, clipboard(c), clipImages(c), tombs);
    }

    // ---------- 0.0.13 设置项(档位下标存 sp,取值钳制在 ImeSettings) ----------

    private static boolean bool(Context c, String key, boolean def) {
        return sp(c).getBoolean(key, def);
    }

    private static void putBool(Context c, String key, boolean v) {
        sp(c).edit().putBoolean(key, v).apply();
    }

    private static int idx(Context c, String key, int def, int len) {
        return ImeSettings.clampIndex(sp(c).getInt(key, def), len);
    }

    private static void putIdx(Context c, String key, int v) {
        sp(c).edit().putInt(key, v).apply();
    }

    public static boolean vibrateOn(Context c) { return bool(c, "vibrate_on", true); }
    public static void setVibrateOn(Context c, boolean v) { putBool(c, "vibrate_on", v); }
    public static int vibrateIdx(Context c) {
        return idx(c, "vibrate_idx", 1, ImeSettings.VIBRATE_MS.length);
    }
    public static void setVibrateIdx(Context c, int v) { putIdx(c, "vibrate_idx", v); }

    public static boolean keySoundOn(Context c) { return bool(c, "key_sound", false); }
    public static void setKeySoundOn(Context c, boolean v) { putBool(c, "key_sound", v); }

    public static int heightIdx(Context c) {
        return idx(c, "height_idx", 1, ImeSettings.HEIGHT_SCALE.length);
    }
    public static void setHeightIdx(Context c, int v) { putIdx(c, "height_idx", v); }

    public static int candSizeIdx(Context c) {
        return idx(c, "cand_size_idx", 1, ImeSettings.CAND_SIZE_SP.length);
    }
    public static void setCandSizeIdx(Context c, int v) { putIdx(c, "cand_size_idx", v); }

    public static int candCountIdx(Context c) {
        return idx(c, "cand_count_idx", 2, ImeSettings.CAND_COUNTS.length);
    }
    public static void setCandCountIdx(Context c, int v) { putIdx(c, "cand_count_idx", v); }

    public static int swipeIdx(Context c) {
        return idx(c, "swipe_idx", 1, ImeSettings.SWIPE_DP.length);
    }
    public static void setSwipeIdx(Context c, int v) { putIdx(c, "swipe_idx", v); }

    public static int longPressIdx(Context c) {
        return idx(c, "long_press_idx", 1, ImeSettings.LONG_PRESS_MS.length);
    }
    public static void setLongPressIdx(Context c, int v) { putIdx(c, "long_press_idx", v); }

    public static boolean autoCap(Context c) { return bool(c, "auto_cap", true); }
    public static void setAutoCap(Context c, boolean v) { putBool(c, "auto_cap", v); }

    public static boolean doubleSpacePeriod(Context c) {
        return bool(c, "double_space_period", true);
    }
    public static void setDoubleSpacePeriod(Context c, boolean v) {
        putBool(c, "double_space_period", v);
    }

    public static boolean learnOn(Context c) { return bool(c, "learn_on", true); }
    public static void setLearnOn(Context c, boolean v) { putBool(c, "learn_on", v); }

    /** 候选排序模式(智能/词频/学习/上下文),默认智能。 */
    public static int candSortIdx(Context c) {
        return idx(c, "cand_sort_idx", 0, ImeSettings.CAND_SORT_LABELS.length);
    }
    public static void setCandSortIdx(Context c, int v) {
        putIdx(c, "cand_sort_idx", v);
    }

    /** 词典分类开关与优先级(编码见 DictCats),默认全开。 */
    public static String dictConfig(Context c) {
        return DictCats.normalize(sp(c).getString("dict_config", ""));
    }
    public static void setDictConfig(Context c, String v) {
        sp(c).edit().putString("dict_config", DictCats.normalize(v)).apply();
    }

    /** 模糊拼音默认开:音近/错字候选垫后,精确候选好时不抢首选。 */
    public static boolean fuzzyOn(Context c) { return bool(c, "fuzzy_on", true); }
    public static void setFuzzyOn(Context c, boolean v) { putBool(c, "fuzzy_on", v); }

    /** 自动同步开关:关了只停自动拉/推,设置页手动同步照常。 */
    public static boolean autoSync(Context c) { return bool(c, "auto_sync", true); }
    public static void setAutoSync(Context c, boolean v) { putBool(c, "auto_sync", v); }

    public static int clipMaxIdx(Context c) {
        return idx(c, "clip_max_idx", 1, ImeSettings.CLIP_MAXES.length);
    }
    public static void setClipMaxIdx(Context c, int v) { putIdx(c, "clip_max_idx", v); }
    public static int clipMax(Context c) { return ImeSettings.clipMax(clipMaxIdx(c)); }

    public static int clipKeepIdx(Context c) {
        return idx(c, "clip_keep_idx", 0, ImeSettings.CLIP_KEEP_DAYS.length);
    }
    public static void setClipKeepIdx(Context c, int v) { putIdx(c, "clip_keep_idx", v); }
    public static int clipKeepDays(Context c) {
        return ImeSettings.clipKeepDays(clipKeepIdx(c));
    }

    public static void clearUserWords(Context c) {
        sp(c).edit().remove("user_words").apply();
    }

    public static void clearRecentEmoji(Context c) {
        sp(c).edit().remove("recent_emoji").apply();
    }

    // ---------- 0.0.17 云端语音纠错(Key 只存本机,不进备份) ----------

    public static boolean polishOn(Context c) { return bool(c, "polish_on", false); }
    public static void setPolishOn(Context c, boolean v) { putBool(c, "polish_on", v); }

    public static String polishBase(Context c) {
        String v = sp(c).getString("polish_base", VoicePolish.DEFAULT_BASE);
        return v == null || v.trim().isEmpty() ? VoicePolish.DEFAULT_BASE : v;
    }

    public static String polishModel(Context c) {
        return VoicePolish.effectiveModel(sp(c).getString("polish_model", ""));
    }

    public static String polishKey(Context c) {
        return sp(c).getString("polish_key", "");
    }

    public static String polishPrompt(Context c) {
        return VoicePolish.effectivePrompt(sp(c).getString("polish_prompt", ""));
    }

    public static void savePolish(Context c, String base, String model,
                                  String key, String prompt) {
        sp(c).edit()
                .putString("polish_base", base == null ? "" : base.trim())
                .putString("polish_model", model == null ? "" : model.trim())
                .putString("polish_key", key == null ? "" : key.trim())
                .putString("polish_prompt", prompt == null ? "" : prompt.trim())
                .apply();
    }

    // ---------- 0.0.19 空闲第二行常用短语(每行一句,设置可改) ----------

    public static String phrasesRaw(Context c) {
        String s = sp(c).getString("phrases", "");
        return s == null || s.trim().isEmpty()
                ? String.join("\n", TopBarLogic.DEFAULT_PHRASES) : s;
    }

    public static java.util.List<String> phrases(Context c) {
        return TopBarLogic.parsePhrases(sp(c).getString("phrases", ""));
    }

    public static void setPhrases(Context c, String raw) {
        sp(c).edit().putString("phrases", raw == null ? "" : raw.trim()).apply();
    }

    // ---------- 总体备份导出/导入(本地文件 + WebDAV backup.json) ----------
    // 语义(小宝定):备份 = 总体设置(设置/学习/短语/表情符号统计)
    // + 手动选的云端剪贴板条目。本地条目永远不进备份,一个字不出门;
    // 固定/常用键是条目原文,只带云端条目的,不借道带出本地条目。
    // WebDAV 密码与纠错 Key 不进备份,只留本机。

    private static final String[] BACKUP_BOOL_KEYS = {
            "traditional", "vibrate_on", "key_sound", "auto_cap",
            "double_space_period", "learn_on", "fuzzy_on", "auto_sync", "polish_on"};
    private static final String[] BACKUP_INT_KEYS = {
            "vibrate_idx", "height_idx", "cand_size_idx", "cand_count_idx",
            "swipe_idx", "long_press_idx", "clip_max_idx", "clip_keep_idx",
            "cand_sort_idx",
            "emoji_sort", "symbol_sort"};

    public static String exportBackup(Context c) {
        java.util.Map<String, Object> root = new java.util.LinkedHashMap<>();
        root.put("app", "xueqing-ime");
        root.put("backupVersion", 2);
        root.put("exportedAt", System.currentTimeMillis());
        root.put("device", deviceName());
        java.util.Map<String, Object> settings = new java.util.LinkedHashMap<>();
        SharedPreferences sp = sp(c);
        for (String k : BACKUP_BOOL_KEYS) {
            if (sp.contains(k)) settings.put(k, sp.getBoolean(k, false));
        }
        for (String k : BACKUP_INT_KEYS) {
            if (sp.contains(k)) settings.put(k, sp.getInt(k, 0));
        }
        settings.put("dav_base", webdavBase(c));
        settings.put("dav_user", webdavUser(c));
        settings.put("polish_base", polishBase(c));
        settings.put("polish_model", polishModel(c));
        settings.put("polish_prompt", polishPrompt(c));
        settings.put("phrases", phrasesRaw(c));
        settings.put("dict_config", dictConfig(c));
        // dav_pass 与 polish_key 故意不导出:备份可能被转发,密钥只留本机
        root.put("settings", settings);
        root.put("userWordsRaw", sp.getString("user_words", ""));
        root.put("recentEmoji", sp.getString("recent_emoji", ""));
        root.put("emojiStats", sp.getString("emoji_stats", ""));
        root.put("symbolStats", sp.getString("symbol_stats", ""));
        // 剪贴板只备份手动选的云端条目(syncOnly),本地条目不进备份;
        // 云端图片只带元数据,文件在坚果云 images/ 里,恢复后同步拉回
        List<ClipboardData.Entry> clips = clipboard(c);
        List<ClipboardData.ImageEntry> images = clipImages(c);
        root.put("clipboardJson", ClipboardData.toJson(
                clips, deviceName(), userWords(c), images,
                tombstones(c), true));
        java.util.Set<String> cloudKeys = new java.util.HashSet<>();
        for (ClipboardData.Entry e : clips) {
            if (e.cloud) cloudKeys.add(e.text);
        }
        for (ClipboardData.ImageEntry e : images) {
            if (e.cloud) cloudKeys.add(e.pinKey());
        }
        java.util.List<Object> pinned = new java.util.ArrayList<>();
        for (String k : pinnedClips(c)) {
            if (cloudKeys.contains(k)) pinned.add(k);
        }
        root.put("clipPinnedCloud", pinned);
        java.util.Map<String, Object> use = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : clipUseCounts(c).entrySet()) {
            if (cloudKeys.contains(e.getKey())) use.put(e.getKey(), e.getValue());
        }
        root.put("clipUseCloud", use);
        return Json.stringify(root);
    }

    /** 导入备份,返回导入了什么的说明;格式不对抛 IllegalArgumentException。 */
    @SuppressWarnings("unchecked")
    public static String importBackup(Context c, String json) {
        Object parsed = Json.parse(json == null ? "" : json);
        if (!(parsed instanceof java.util.Map)) {
            throw new IllegalArgumentException("不是雪Touch的备份文件");
        }
        java.util.Map<String, Object> root = (java.util.Map<String, Object>) parsed;
        if (!"xueqing-ime".equals(root.get("app"))) {
            throw new IllegalArgumentException("不是雪Touch的备份文件");
        }
        SharedPreferences.Editor ed = sp(c).edit();
        Object settingsObj = root.get("settings");
        if (settingsObj instanceof java.util.Map) {
            java.util.Map<String, Object> settings =
                    (java.util.Map<String, Object>) settingsObj;
            for (String k : BACKUP_BOOL_KEYS) {
                if (settings.get(k) instanceof Boolean) {
                    ed.putBoolean(k, (Boolean) settings.get(k));
                }
            }
            for (String k : BACKUP_INT_KEYS) {
                if (settings.get(k) instanceof Number) {
                    ed.putInt(k, ((Number) settings.get(k)).intValue());
                }
            }
            for (String k : new String[]{"dav_base", "dav_user",
                    "polish_base", "polish_model", "polish_prompt", "phrases",
                    "dict_config"}) {
                if (settings.get(k) instanceof String) {
                    ed.putString(k, (String) settings.get(k));
                }
            }
            // polish_key/dav_pass 不导入:备份里没有,本机已填的也不动
        }
        if (root.get("recentEmoji") instanceof String) {
            ed.putString("recent_emoji", (String) root.get("recentEmoji"));
        }
        ed.apply();
        // 学习/统计按条合并取大,不整表覆盖丢本机新学的
        if (root.get("userWordsRaw") instanceof String) {
            Map<String, Integer> incoming = new HashMap<>();
            for (String line : ((String) root.get("userWordsRaw")).split("\n")) {
                String[] parts = line.split("\t");
                if (parts.length != 3) continue;
                try {
                    incoming.put(parts[0] + "\t" + parts[1],
                            Integer.parseInt(parts[2]));
                } catch (NumberFormatException ignored) {}
            }
            saveUserWords(c, ClipboardData.mergeUserWords(userWords(c), incoming));
        }
        if (root.get("emojiStats") instanceof String) {
            saveStats(c, "emoji_stats", SortOrder.merge(emojiStats(c),
                    SortOrder.parse((String) root.get("emojiStats"))));
        }
        if (root.get("symbolStats") instanceof String) {
            saveStats(c, "symbol_stats", SortOrder.merge(symbolStats(c),
                    SortOrder.parse((String) root.get("symbolStats"))));
        }
        int clips = 0;
        if (root.get("clipboardJson") instanceof String) {
            String clipJson = (String) root.get("clipboardJson");
            List<ClipboardData.Tombstone> tombs = ClipboardData.mergeTombstones(
                    tombstones(c), ClipboardData.tombstonesFromJson(clipJson));
            // 备份里只有云端条目;本地条目不被覆盖,墓碑照常压旧副本
            List<ClipboardData.Entry> merged =
                    ClipboardData.mergeWithTombstones(clipboard(c),
                            ClipboardData.fromJson(clipJson),
                            tombs, clipMax(c));
            List<ClipboardData.ImageEntry> mergedImages =
                    ClipboardData.mergeImagesWithTombstones(clipImages(c),
                            ClipboardData.imagesFromJson(clipJson), tombs);
            saveClipAll(c, merged, mergedImages, tombs);
            for (ClipboardData.Entry e : merged) if (e.cloud) clips++;
            saveUserWords(c, ClipboardData.mergeUserWords(userWords(c),
                    ClipboardData.userWordsFromJson(clipJson)));
        }
        if (root.get("clipPinnedCloud") instanceof java.util.List) {
            java.util.Set<String> pinned = pinnedClips(c);
            for (Object o : (java.util.List<Object>) root.get("clipPinnedCloud")) {
                if (o instanceof String) pinned.add((String) o);
            }
            sp(c).edit().putStringSet("clip_pinned", pinned).apply();
        }
        if (root.get("clipUseCloud") instanceof java.util.Map) {
            Map<String, Integer> counts = clipUseCounts(c);
            for (Map.Entry<String, Object> e
                    : ((java.util.Map<String, Object>) root.get("clipUseCloud"))
                            .entrySet()) {
                if (e.getValue() instanceof Number) {
                    counts.merge(e.getKey(),
                            ((Number) e.getValue()).intValue(), Math::max);
                }
            }
            java.util.Map<String, Object> out = new HashMap<>();
            out.putAll(counts);
            sp(c).edit().putString("clip_use", Json.stringify(out)).apply();
        }
        return "设置、学习、短语、表情统计已恢复,云端剪贴板 " + clips
                + " 条(本地条目没动)。WebDAV 密码和纠错 API Key "
                + "没在备份里,需要重新填。";
    }

    /** 选词学习: "拼音\t词" -> 次数, 本机存一份, 同步时并入 userWords。 */
    public static Map<String, Integer> userWords(Context c) {
        Map<String, Integer> out = new HashMap<>();
        String s = sp(c).getString("user_words", "");
        for (String line : s.split("\n")) {
            String[] p = line.split("\t");
            if (p.length != 3) continue;
            try {
                out.put(p[0] + "\t" + p[1], Integer.parseInt(p[2]));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static void saveUserWords(Context c, Map<String, Integer> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            sb.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        }
        sp(c).edit().putString("user_words", sb.toString()).apply();
    }

    /** 繁体模式:开后拼音候选与语音上屏自动转繁体。 */
    public static boolean traditional(Context c) {
        return sp(c).getBoolean("traditional", false);
    }

    public static void setTraditional(Context c, boolean on) {
        sp(c).edit().putBoolean("traditional", on).apply();
    }

    /** 表情/符号排序统计(次数/最近时间/固定),只存本机。 */
    public static java.util.Map<String, SortOrder.Stat> emojiStats(Context c) {
        return SortOrder.parse(sp(c).getString("emoji_stats", ""));
    }

    public static java.util.Map<String, SortOrder.Stat> symbolStats(Context c) {
        return SortOrder.parse(sp(c).getString("symbol_stats", ""));
    }

    private static void saveStats(Context c, String key,
                                  java.util.Map<String, SortOrder.Stat> stats) {
        sp(c).edit().putString(key, SortOrder.format(stats)).apply();
    }

    /** 表情点选上屏:记次数/时间 + 最近列表(空闲行用)。 */
    public static void recordEmojiUse(Context c, String emoji) {
        java.util.Map<String, SortOrder.Stat> stats = emojiStats(c);
        SortOrder.recordUse(stats, emoji, System.currentTimeMillis());
        saveStats(c, "emoji_stats", stats);
        pushRecentEmoji(c, emoji);
    }

    public static void recordSymbolUse(Context c, String symbol) {
        java.util.Map<String, SortOrder.Stat> stats = symbolStats(c);
        SortOrder.recordUse(stats, symbol, System.currentTimeMillis());
        saveStats(c, "symbol_stats", stats);
    }

    /** 长按固定/取消,返回切换后是否已固定。 */
    public static boolean toggleEmojiPin(Context c, String emoji) {
        java.util.Map<String, SortOrder.Stat> stats = emojiStats(c);
        boolean pinned = SortOrder.togglePin(stats, emoji,
                System.currentTimeMillis());
        saveStats(c, "emoji_stats", stats);
        return pinned;
    }

    public static boolean toggleSymbolPin(Context c, String symbol) {
        java.util.Map<String, SortOrder.Stat> stats = symbolStats(c);
        boolean pinned = SortOrder.togglePin(stats, symbol,
                System.currentTimeMillis());
        saveStats(c, "symbol_stats", stats);
        return pinned;
    }

    /** 排序模式(常用/时间/自定义/默认),表情与符号各记各的。 */
    public static int emojiSortMode(Context c) {
        return SortOrder.clampMode(sp(c).getInt("emoji_sort", 0));
    }

    public static int symbolSortMode(Context c) {
        return SortOrder.clampMode(sp(c).getInt("symbol_sort", 0));
    }

    public static void setEmojiSortMode(Context c, int mode) {
        sp(c).edit().putInt("emoji_sort", SortOrder.clampMode(mode)).apply();
    }

    public static void setSymbolSortMode(Context c, int mode) {
        sp(c).edit().putInt("symbol_sort", SortOrder.clampMode(mode)).apply();
    }

    /** 最近使用的表情,空格分隔,最近在前,最多 32 个。 */
    public static java.util.List<String> recentEmoji(Context c) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String s = sp(c).getString("recent_emoji", "");
        for (String e : s.split(" ")) {
            if (!e.isEmpty()) out.add(e);
        }
        return out;
    }

    public static void pushRecentEmoji(Context c, String emoji) {
        java.util.List<String> list = recentEmoji(c);
        list.remove(emoji);
        list.add(0, emoji);
        while (list.size() > 32) list.remove(list.size() - 1);
        sp(c).edit().putString("recent_emoji", String.join(" ", list)).apply();
    }

    public static File modelDir(Context c) {
        return new File(c.getFilesDir(), "model");
    }

    public static File modelFile(Context c) {
        return new File(modelDir(c), "model.int8.onnx");
    }

    public static File tokensFile(Context c) {
        return new File(modelDir(c), "tokens.txt");
    }

    public static File vadFile(Context c) {
        return new File(modelDir(c), "silero_vad.onnx");
    }

    public static File punctFile(Context c) {
        return new File(modelDir(c), "punct.int8.onnx");
    }

    public static boolean modelReady(Context c) {
        // 正式文件只在下满校验后改名启用,半成品都在 .part 里不算就绪
        return modelFile(c).length() == MODEL_SIZE
                && tokensFile(c).length() == TOKENS_SIZE;
    }

    /** Silero VAD 模型就绪;没下好语音自动退回能量 VAD,不影响识别。 */
    public static boolean vadReady(Context c) {
        return vadFile(c).length() == VAD_SIZE;
    }

    /** 本地标点模型就绪;没下好识别结果不加标点,不影响识别。 */
    public static boolean punctReady(Context c) {
        return punctFile(c).length() >= PUNCT_MIN_SIZE;
    }

    /**
     * 模型残留文件:扫整个 model 目录,除大小对上的完整模型/
     * tokens 外全算(.part、没下满的正式文件、旧名字残留);
     * 应用文件根目录下的 .part 也算。设置页显示/一键删除用。
     */
    public static java.util.List<File> modelResiduals(Context c) {
        java.util.List<File> out = ModelDownload.residualFiles(modelDir(c),
                new File[]{modelFile(c), tokensFile(c), vadFile(c)},
                new long[]{MODEL_SIZE, TOKENS_SIZE, VAD_SIZE});
        // 标点模型精确大小未知,下满的正式文件不算残留(半成品在 .part 里)
        if (punctReady(c)) out.remove(punctFile(c));
        File[] rootFiles = c.getFilesDir().listFiles();
        if (rootFiles != null) {
            for (File f : rootFiles) {
                if (f.isFile() && f.getName().endsWith(".part")) out.add(f);
            }
        }
        return out;
    }

    public static long modelResidualSize(Context c) {
        return ModelDownload.residualSize(modelResiduals(c));
    }

    /** 只删残留,不碰已下好的完整模型。返回删掉字节数。 */
    public static long deleteModelResiduals(Context c) {
        return ModelDownload.deleteResiduals(modelResiduals(c));
    }
}
