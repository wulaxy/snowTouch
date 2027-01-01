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
     * (与 Paraformer 模型同为 HF 镜像下载)。精确字节数已核实:
     * PUNCT_SIZE=75,519,198(2026-12-20 实测 HF),下满校验后改名启用,
     * 就绪判定另用下限阈值。
     */
    public static final String PUNCT_URL =
            "https://huggingface.co/ranger810"
                    + "/sherpa-onnx-punct-ct-transformer-zh-en-vocab272727-2024-04-12-int8"
                    + "/resolve/main/model.int8.onnx";
    public static final long PUNCT_SIZE = 75519198L; // 2026-12-20 实测 HF
    /** 标点模型就绪下限(正式名只在下满后改名启用,半成品在 .part)。 */
    public static final long PUNCT_MIN_SIZE = 70_000_000L;
    /** 增强档 Fun-ASR-Nano int8(sherpa-onnx 官方转换,HF 单文件直链)。 */
    public static final String FUN_BASE =
            "https://huggingface.co/csukuangfj"
                    + "/sherpa-onnx-funasr-nano-int8-2025-12-30/resolve/main/";
    public static final String[] FUN_FILES = {
            "encoder_adaptor.int8.onnx", "llm.int8.onnx",
            "embedding.int8.onnx", "Qwen3-0.6B/merges.txt",
            "Qwen3-0.6B/tokenizer.json", "Qwen3-0.6B/vocab.json"};
    // 精确字节数 2026-12-20 实测 HF X-Linked-Size:此前三件写错,
    // 下满也判定没下完、点继续下载整包重下、完整文件还被算成
    // 残文件。改这里必须与上游实测对账。
    public static final long[] FUN_SIZES = {
            237792748L, 600356593L, 155584380L,
            1671853L, 11422654L, 2776833L};
    public static final long FUN_TOTAL = 1009605061L;
    /**
     * 流式 Paraformer 双语(zh-en)int8: sherpa-onnx 官方转换仓
     * csukuangfj/sherpa-onnx-streaming-paraformer-bilingual-zh-en
     * (Apache-2.0, 约 226MB, 不带标点/不支持模型热词)。
     * encoder/decoder 是 HF LFS 文件, SHA-256 取 LFS oid; tokens.txt
     * 与基础档同一 git blob(57bc045ddda0434ed4440c38e14287c595b258d9),
     * 复用基础档官方 SHA-256。
     */
    public static final String STREAM_BASE =
            "https://huggingface.co/csukuangfj"
                    + "/sherpa-onnx-streaming-paraformer-bilingual-zh-en"
                    + "/resolve/main/";
    public static final String[] STREAM_FILES = {
            "encoder.int8.onnx", "decoder.int8.onnx", "tokens.txt"};
    public static final long[] STREAM_SIZES = {
            165462184L, 71664561L, 75756L};
    public static final long STREAM_TOTAL = 237202501L;

    // ---------- 可信官方 SHA-256(2027-01-01 核对) ----------
    // 模型取 HuggingFace LFS oid;非 LFS 文件(tokens/merges/VAD)按官方
    // HTTPS 地址实测算出;APK 取 GitHub Release API 的 digest 字段。
    // 拿不到可信哈希的条目留空,不编造,只做 HTTPS + 大小校验。
    public static final String MODEL_SHA256 =
            "46e4f2f801479f97c1ae1cd202c33daeced2e4e99f01d52b717c65cf98a1efd6";
    public static final String TOKENS_SHA256 =
            "59aba8873a2ed1e122c25fee421e25f283b63290efbde85c1f01a853d83cb6e6";
    public static final String VAD_SHA256 =
            "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6";
    public static final String PUNCT_SHA256 =
            "65a3fb9f5ad7bfb96bf69e0dc4481df97f6ee60513c1d94ce981ba6effd524b1";
    public static final String[] FUN_SHA256 = {
            "f36dea2e30fbc33b5db1d7a7265cc976c5e5586c77b042d5adb1ad27c72db422",
            "dfbf9aa3be41bccc257587f151e15c63fbe1b549f2b517f5ccd5bdce3bf4322a",
            "95e61cd0c9c3b9543339a4cf973c95c116815e745ccc1e0285cbd81f76d18644",
            "8831e4f1a044471340f7c0a83d7bd71306a5b867e95fd870f74d0c5308a904d5",
            "aeb13307a71acd8fe81861d94ad54ab689df773318809eed3cbe794b4492dae4",
            "ca10d7e9fb3ed18575dd1e277a2579c16d108e32f27439684afa0e10b1440910"};
    public static final String[] STREAM_SHA256 = {
            "81a70226a8934e6ed92aa1d4fc486b428b5398e2f2619ed4897b7294cab90e9a",
            "f3cca9f77bb9d93c8fcbfb63ae617b6b1ee96818df3aa3b151c40658fe38594f",
            "59aba8873a2ed1e122c25fee421e25f283b63290efbde85c1f01a853d83cb6e6"};

    private Prefs() {}

    /**
     * 模型文件代次:下载/删除后 +1。输入法进程里缓存的识别器/VAD
     * 看到代次变了就释放重建,不然下完新模型还抱着旧文件句柄,
     * 表现为下载成功却识别不了。
     */
    public static volatile int modelGeneration;

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("xueqing", Context.MODE_PRIVATE);
    }

    public static String deviceName() {
        String m = Build.MODEL == null ? "android" : Build.MODEL;
        return m;
    }

    // ---------- 下载源(只由用户显式填写,默认留空即官方源,不静默改源) ----------

    public static String hfMirror(Context c) {
        return sp(c).getString("hf_mirror", "");
    }

    public static void setHfMirror(Context c, String v) {
        sp(c).edit().putString("hf_mirror",
                DownloadPolicy.normalizeMirror(v)).apply();
    }

    public static String githubProxy(Context c) {
        return sp(c).getString("github_proxy", "");
    }

    public static void setGithubProxy(Context c, String v) {
        sp(c).edit().putString("github_proxy",
                DownloadPolicy.normalizeGithubProxy(v)).apply();
    }

    public static String modelUrl(Context c) {
        return DownloadPolicy.rewriteHfMirror(MODEL_URL, hfMirror(c));
    }

    public static String tokensUrl(Context c) {
        return DownloadPolicy.rewriteHfMirror(TOKENS_URL, hfMirror(c));
    }

    public static String punctUrl(Context c) {
        return DownloadPolicy.rewriteHfMirror(PUNCT_URL, hfMirror(c));
    }

    public static String funBase(Context c) {
        return DownloadPolicy.rewriteHfMirror(FUN_BASE, hfMirror(c));
    }

    public static String streamBase(Context c) {
        return DownloadPolicy.rewriteHfMirror(STREAM_BASE, hfMirror(c));
    }

    public static String vadUrl(Context c) {
        return DownloadPolicy.rewriteGithubProxy(VAD_URL, githubProxy(c));
    }

    public static String downloadUrl(Context c, String officialUrl) {
        return DownloadPolicy.rewriteGithubProxy(officialUrl, githubProxy(c));
    }

    // ---------- 坚果云/WebDAV 多账号(旧单账号自动迁移为第一组并设为当前) ----------

    /** 账号列表:没存过多账号时把旧 dav_base/dav_user/dav_pass 迁成第一组并落盘。 */
    public static List<WebDavAccounts.Account> davAccounts(Context c) {
        SharedPreferences sp = sp(c);
        String raw = sp.getString("dav_accounts", null);
        if (raw != null) {
            if (raw.trim().equals("[]")) return new java.util.ArrayList<>();
            List<WebDavAccounts.Account> list =
                    WebDavAccounts.fromJson(raw);
            if (!list.isEmpty()) return list;
        }
        List<WebDavAccounts.Account> migrated =
                WebDavAccounts.migrateLegacy(
                        sp.getString("dav_base", WebDavClient.DEFAULT_BASE),
                        sp.getString("dav_user", ""),
                        sp.getString("dav_pass", ""));
        saveDavAccounts(c, migrated, WebDavAccounts.currentId(migrated, ""));
        return migrated;
    }

    public static String davCurrentId(Context c) {
        List<WebDavAccounts.Account> list = davAccounts(c);
        return WebDavAccounts.currentId(list,
                sp(c).getString("dav_current", ""));
    }

    public static WebDavAccounts.Account davCurrent(Context c) {
        return WebDavAccounts.current(davAccounts(c), davCurrentId(c));
    }

    /** 存账号列表+当前项,并把当前账号镜像到旧单套字段供旧版/旧备份兼容。 */
    public static void saveDavAccounts(Context c,
            List<WebDavAccounts.Account> accounts, String currentId) {
        List<WebDavAccounts.Account> list = accounts == null
                ? new java.util.ArrayList<>()
                : WebDavAccounts.copyAccounts(accounts);
        String cur = WebDavAccounts.currentId(list, currentId);
        WebDavAccounts.Account a = WebDavAccounts.current(list, cur);
        sp(c).edit()
                .putString("dav_accounts", WebDavAccounts.toJson(list))
                .putString("dav_current", cur)
                .putString("dav_base", a == null
                        ? WebDavClient.DEFAULT_BASE : a.base)
                .putString("dav_user", a == null ? "" : a.user)
                .putString("dav_pass", a == null ? "" : a.pass)
                .apply();
    }

    public static String webdavAccountName(Context c) {
        List<WebDavAccounts.Account> list = davAccounts(c);
        int idx = WebDavAccounts.currentIndex(list, davCurrentId(c));
        if (idx < 0) return "";
        return WebDavAccounts.displayName(list.get(idx), idx);
    }

    public static String webdavBase(Context c) {
        WebDavAccounts.Account a = davCurrent(c);
        return a == null ? WebDavClient.DEFAULT_BASE : a.base;
    }

    public static String webdavUser(Context c) {
        WebDavAccounts.Account a = davCurrent(c);
        return a == null ? "" : a.user;
    }

    public static String webdavPassword(Context c) {
        WebDavAccounts.Account a = davCurrent(c);
        return a == null ? "" : a.pass;
    }

    public static boolean webdavConfigured(Context c) {
        return WebDavAccounts.configured(davCurrent(c));
    }

    public static WebDavClient webdav(Context c) {
        WebDavAccounts.Account a = davCurrent(c);
        if (a == null) {
            return new WebDavClient(WebDavClient.DEFAULT_BASE, "", "");
        }
        return new WebDavClient(a.base, a.user, a.pass);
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

    /** 模糊错键默认开:相邻键按偏低权重补回目标词,不抢正常首选。 */
    public static boolean keyNeighborOn(Context c) {
        return bool(c, "key_neighbor_on", true);
    }
    public static void setKeyNeighborOn(Context c, boolean v) {
        putBool(c, "key_neighbor_on", v);
    }

    /** 双拼方案:默认全拼;只在本机解析,不联网。 */
    public static String shuangpinScheme(Context c) {
        return Shuangpin.keyOf(Shuangpin.fromKey(
                sp(c).getString("shuangpin_scheme", "none")));
    }
    public static void setShuangpinScheme(Context c, String v) {
        sp(c).edit().putString("shuangpin_scheme",
                Shuangpin.keyOf(Shuangpin.fromKey(v))).apply();
    }

    /**
     * 应用内容:0 自动(竖屏抬高/横屏遮盖)、1 抬高、2 遮盖。
     * 旧版只有 app_content_lift 布尔:true=抬高,false=旧版实际
     * 只有横屏遮盖、竖屏照样抬高,迁移成"自动",行为不跳变。
     * 没有旧字段时保持现行默认抬高。
     */
    public static int appContentMode(Context c) {
        if (sp(c).contains("app_content_mode")) {
            return TopBarLogic.clampAppContentMode(
                    sp(c).getInt("app_content_mode", TopBarLogic.APP_LIFT));
        }
        if (sp(c).contains("app_content_lift")) {
            return bool(c, "app_content_lift", true)
                    ? TopBarLogic.APP_LIFT : TopBarLogic.APP_AUTO;
        }
        return TopBarLogic.APP_LIFT;
    }
    public static void setAppContentMode(Context c, int v) {
        int mode = TopBarLogic.clampAppContentMode(v);
        putIdx(c, "app_content_mode", mode);
        // 旧字段同步写一份:旧版只有布尔,true=抬高、false=横屏遮盖,
        // 自动与遮盖都写 false,回滚旧版行为最接近。
        putBool(c, "app_content_lift", mode == TopBarLogic.APP_LIFT);
    }
    /** 兼容旧调用:true 仅表示恒抬高。 */
    public static boolean appContentLift(Context c) {
        return appContentMode(c) == TopBarLogic.APP_LIFT;
    }
    public static void setAppContentLift(Context c, boolean v) {
        setAppContentMode(c, v ? TopBarLogic.APP_LIFT : TopBarLogic.APP_AUTO);
    }

    /** 悬浮键盘开关:窗口收窄悬空,位置靠把手拖动并记住。默认关。 */
    public static boolean floatingKeyboard(Context c) {
        return bool(c, "floating_keyboard", false);
    }
    public static void setFloatingKeyboard(Context c, boolean v) {
        putBool(c, "floating_keyboard", v);
    }
    /** 悬浮宽度档位:窄/标准/宽,只影响悬浮窗宽度。 */
    public static int floatWidthIdx(Context c) {
        return idx(c, "float_width_idx", 1,
                ImeSettings.FLOAT_WIDTH_LABELS.length);
    }
    public static void setFloatWidthIdx(Context c, int v) {
        putIdx(c, "float_width_idx", v);
    }

    /**
     * 悬浮位置按横竖屏分别记:旋转后各回各的位置;老版本只有
     * 一份 float_x_dp/float_bottom_dp,首次读到哪一屏就沿用哪一屏。
     */
    public static int floatXDp(Context c, boolean landscape) {
        String key = landscape ? "float_x_land" : "float_x_port";
        if (sp(c).contains(key)) return sp(c).getInt(key, 0);
        return sp(c).getInt("float_x_dp", 0);
    }
    public static int floatBottomDp(Context c, boolean landscape) {
        String key = landscape ? "float_bottom_land" : "float_bottom_port";
        if (sp(c).contains(key)) {
            return sp(c).getInt(key,
                    (int) TopBarLogic.FLOAT_DEFAULT_BOTTOM_DP);
        }
        return sp(c).getInt("float_bottom_dp",
                (int) TopBarLogic.FLOAT_DEFAULT_BOTTOM_DP);
    }
    public static void setFloatPosDp(Context c, boolean landscape,
                                     int xDp, int bottomDp) {
        String x = landscape ? "float_x_land" : "float_x_port";
        String b = landscape ? "float_bottom_land" : "float_bottom_port";
        sp(c).edit().putInt(x, xDp).putInt(b, bottomDp).apply();
    }

    // ---------- 主题 ----------
    /** 主题编号(0 蓝白/1 深色/2 纯白/3 秋日/4 自定义)。 */
    public static int themeId(Context c) {
        return Theme.clampPreset(sp(c).getInt("theme_id", Theme.PRESET_BLUE));
    }
    public static String themeCustomRaw(Context c) {
        return sp(c).getString("theme_custom", "");
    }
    public static void setThemeId(Context c, int id) {
        sp(c).edit().putInt("theme_id", Theme.clampPreset(id)).apply();
    }
    public static void setThemeCustom(Context c, String raw) {
        sp(c).edit().putString("theme_custom", raw == null ? "" : raw)
                .apply();
    }
    /** 材质包编号(0 默认简约/1 圆润软键/2 胶囊光泽/3 纸感素雅/4 硬朗方角)。 */
    public static int themeMaterial(Context c) {
        return Theme.clampMaterial(sp(c).getInt("theme_material",
                Theme.MATERIAL_DEFAULT));
    }
    public static void setThemeMaterial(Context c, int id) {
        sp(c).edit().putInt("theme_material",
                Theme.clampMaterial(id)).apply();
    }
    /** 从设置装载当前色板+材质包(输入法打开/回到键盘时调)。 */
    public static void loadTheme(Context c) {
        Theme.setCurrent(Theme.fromSetting(themeId(c), themeCustomRaw(c),
                themeMaterial(c)));
    }

    /** 0.0.77 起剪贴板同步全部手动:自动同步恒关,忽略旧存档。 */
    public static boolean autoSync(Context c) { return false; }
    public static void setAutoSync(Context c, boolean v) {
        putBool(c, "auto_sync", false);
    }

    /** 上次剪贴板云同步成功时刻(只存本机显示,不进备份/同步协议)。 */
    public static long clipLastSync(Context c) {
        return sp(c).getLong("clip_last_sync", 0L);
    }
    public static void setClipLastSync(Context c, long ms) {
        sp(c).edit().putLong("clip_last_sync", ms).apply();
    }

    /** 上次成功上传 clipboard.json 的规范化内容哈希,重复内容跳过上传。 */
    public static String clipLastHash(Context c) {
        String v = sp(c).getString("clip_last_hash", "");
        return v == null ? "" : v;
    }
    public static void setClipLastHash(Context c, String hash) {
        sp(c).edit().putString("clip_last_hash", hash == null ? "" : hash)
                .apply();
    }

    /** 最近一次同步结果/跳过原因/失败原因,状态面板直接显示。 */
    public static String clipSyncNote(Context c) {
        String v = sp(c).getString("clip_sync_note", "");
        return v == null ? "" : v;
    }
    public static void setClipSyncNote(Context c, String note) {
        sp(c).edit().putString("clip_sync_note",
                note == null ? "" : note).apply();
    }

    public static int clipFailCount(Context c) {
        return sp(c).getInt("clip_fail_count", 0);
    }
    public static void setClipFailCount(Context c, int n) {
        sp(c).edit().putInt("clip_fail_count", Math.max(0, n)).apply();
    }

    public static long clipNextAutoAt(Context c) {
        return sp(c).getLong("clip_next_auto_at", 0L);
    }
    public static void setClipNextAutoAt(Context c, long ms) {
        sp(c).edit().putLong("clip_next_auto_at", Math.max(0L, ms)).apply();
    }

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

    // ---------- 0.0.17 云端语音纠错(Key 随完全体备份走) ----------

    public static boolean polishOn(Context c) { return bool(c, "polish_on", false); }
    public static void setPolishOn(Context c, boolean v) { putBool(c, "polish_on", v); }

    /** 翻译免费兜底开关(默认开;首次使用前仍需确认,可在设置关闭)。 */
    public static boolean translateFreeOn(Context c) {
        return bool(c, "translate_free_on", true);
    }

    public static void setTranslateFreeOn(Context c, boolean v) {
        SharedPreferences.Editor ed = sp(c).edit()
                .putBoolean("translate_free_on", v);
        if (!v) ed.putBoolean("translate_free_ack", false);
        ed.apply();
    }

    /** 是否已确认「文本将发往第三方」;关闭免费兜底时清掉,重新开启需再确认。 */
    public static boolean translateFreeAck(Context c) {
        return bool(c, "translate_free_ack", false);
    }

    public static void setTranslateFreeAck(Context c, boolean v) {
        putBool(c, "translate_free_ack", v);
    }

    public static int polishCurrent(Context c) {
        java.util.List<VoicePolish.Provider> list = polishProviders(c);
        return VoicePolish.clampCurrent(
                sp(c).getInt("polish_current", 0), list.size());
    }

    public static VoicePolish.Provider polishCurrentProvider(Context c) {
        java.util.List<VoicePolish.Provider> list = polishProviders(c);
        int idx = VoicePolish.clampCurrent(
                sp(c).getInt("polish_current", 0), list.size());
        return idx < 0 ? null : list.get(idx);
    }

    /** 实际请求只用当前使用的那一套配置。 */
    public static java.util.List<VoicePolish.Provider> polishActiveProviders(
            Context c) {
        java.util.List<VoicePolish.Provider> list = polishProviders(c);
        return VoicePolish.activeProviders(list, polishCurrent(c));
    }

    public static String polishBase(Context c) {
        VoicePolish.Provider p = polishCurrentProvider(c);
        return p == null || p.base.trim().isEmpty()
                ? VoicePolish.DEFAULT_BASE : p.base;
    }

    public static String polishModel(Context c) {
        VoicePolish.Provider p = polishCurrentProvider(c);
        return VoicePolish.effectiveModel(p == null ? "" : p.model);
    }

    public static String polishKey(Context c) {
        VoicePolish.Provider p = polishCurrentProvider(c);
        return p == null ? "" : p.key;
    }

    public static String polishPrompt(Context c) {
        return VoicePolish.effectivePrompt(sp(c).getString("polish_prompt", ""));
    }

    public static void savePolish(Context c, String base, String model,
                                  String key, String prompt) {
        // 旧单套入口保留:存成第一套并设为当前,免得两处配置打架
        savePolishProviders(c,
                VoicePolish.migrateLegacy(base, model, key), prompt, 0);
    }

    /** 服务配置列表:没存过列表就把旧单套迁移成第一套,Key 不丢,当前默认第一套。 */
    public static java.util.List<VoicePolish.Provider> polishProviders(
            Context c) {
        String raw = sp(c).getString("polish_providers", null);
        if (raw != null) {
            java.util.List<VoicePolish.Provider> list =
                    VoicePolish.providersFromJson(raw);
            if (!list.isEmpty()) return list;
        }
        return VoicePolish.migrateLegacy(
                sp(c).getString("polish_base", VoicePolish.DEFAULT_BASE),
                sp(c).getString("polish_model", ""),
                sp(c).getString("polish_key", ""));
    }

    /** 存列表+当前项+提示词;旧单套字段同步当前套,降级旧版/旧备份还能用。 */
    public static void savePolishProviders(Context c,
            java.util.List<VoicePolish.Provider> providers, String prompt) {
        savePolishProviders(c, providers, prompt,
                sp(c).getInt("polish_current", 0));
    }

    public static void savePolishProviders(Context c,
            java.util.List<VoicePolish.Provider> providers, String prompt,
            int currentIndex) {
        java.util.List<VoicePolish.Provider> list =
                providers == null || providers.isEmpty()
                        ? VoicePolish.migrateLegacy("", "", "")
                        : providers;
        int cur = VoicePolish.clampCurrent(currentIndex, list.size());
        if (cur < 0) cur = 0;
        VoicePolish.Provider current = list.get(cur);
        sp(c).edit()
                .putString("polish_providers",
                        VoicePolish.providersToJson(list))
                .putInt("polish_current", cur)
                .putString("polish_base", current.base)
                .putString("polish_model", current.model)
                .putString("polish_key", current.key)
                .putString("polish_prompt",
                        prompt == null ? "" : prompt.trim())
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

    // ---------- 完全体备份导出/导入(本地文件 + WebDAV backup.json) ----------
    // 语义(小宝定,推翻旧的只备份云端条目):备份是完全体——
    // 设置/学习/短语/表情符号统计/最近表情 + 剪贴板本地与云端
    // 全部条目(文字+图片元数据+固定+常用+墓碑)+ 纠错大模型
    // 完整配置(地址/模型/API Key/提示词)+ 坚果云账号与应用密码。
    // 日常同步不受影响:仍只有手动选的云端条目进 clipboard.json。
    // 安全:backup.json/导出文件含本地剪贴板原文与两个密钥,
    // 谁拿到谁能看、能用;上传/导出/恢复前设置页都有确认提示。
    // 图片文件本体不进 JSON:坚果云备份只另传 cloud=true(手动上传过)的
    // 图片到 images/;纯本地图片文件不自动上传,只留本机。
    // 恢复时缺文件自动下载;导出文件只有图片元数据。

    private static final String[] BACKUP_BOOL_KEYS = {
            "traditional", "vibrate_on", "key_sound", "auto_cap",
            "double_space_period", "learn_on", "fuzzy_on",
            "key_neighbor_on", "auto_sync", "polish_on",
            "translate_free_on",
            "app_content_lift", "floating_keyboard", "voice_preview_on"};
    private static final String[] BACKUP_INT_KEYS = {
            "vibrate_idx", "height_idx", "cand_size_idx", "cand_count_idx",
            "swipe_idx", "long_press_idx", "clip_max_idx", "clip_keep_idx",
            "cand_sort_idx", "float_x_dp", "float_bottom_dp",
            "float_x_port", "float_x_land", "float_bottom_port",
            "float_bottom_land", "float_width_idx", "app_content_mode",
            "theme_id", "theme_material", "emoji_sort", "symbol_sort",
            "voice_tier", "voice_model_keep"};

    public static String exportBackup(Context c) {
        java.util.Map<String, Object> root = new java.util.LinkedHashMap<>();
        root.put("app", "xueqing-ime");
        root.put("backupVersion", 3);
        root.put("full", true);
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
        settings.put("dav_pass", webdavPassword(c));
        // 坚果云多账号整表与当前账号明文进备份(含每套应用密码)
        settings.put("dav_accounts",
                WebDavAccounts.toObject(davAccounts(c)));
        settings.put("dav_current", davCurrentId(c));
        settings.put("hf_mirror", hfMirror(c));
        settings.put("github_proxy", githubProxy(c));
        // 纠错/翻译多配置列表整表与当前项进备份(含每套 Key,明文提醒沿用);
        // 旧单套字段同步当前套,旧版恢复这份备份也能用当前套
        settings.put("polish_providers",
                VoicePolish.providersToObject(polishProviders(c)));
        settings.put("polish_current", polishCurrent(c));
        settings.put("polish_base", polishBase(c));
        settings.put("polish_model", polishModel(c));
        settings.put("polish_key", polishKey(c));
        settings.put("polish_prompt", polishPrompt(c));
        settings.put("phrases", phrasesRaw(c));
        settings.put("dict_config", dictConfig(c));
        settings.put("shuangpin_scheme", shuangpinScheme(c));
        settings.put("theme_custom", themeCustomRaw(c));
        settings.put("theme_material", themeMaterial(c));
        root.put("settings", settings);
        root.put("userWordsRaw", sp.getString("user_words", ""));
        // 语音同音纠错学习(错词->改后词)随完全体备份走
        root.put("voiceFix", sp.getString("voice_fix", ""));
        root.put("recentEmoji", sp.getString("recent_emoji", ""));
        root.put("emojiStats", sp.getString("emoji_stats", ""));
        root.put("symbolStats", sp.getString("symbol_stats", ""));
        // 剪贴板完全体:本地+云端全部文字/图片元数据/墓碑(syncOnly=false),
        // cloud 标记原样保留,恢复后本地还是本地、云端还是云端;
        // 图片文件本体坚果云备份时只另传 cloud=true 的图片,纯本地
        // 图片不自动上传,导出文件不含本体
        List<ClipboardData.Entry> clips = clipboard(c);
        List<ClipboardData.ImageEntry> images = clipImages(c);
        root.put("clipboardJson", ClipboardData.toJson(
                clips, deviceName(), userWords(c), images,
                tombstones(c), false));
        root.put("clipPinned", new java.util.ArrayList<>(pinnedClips(c)));
        java.util.Map<String, Object> use = new java.util.LinkedHashMap<>();
        use.putAll(clipUseCounts(c));
        root.put("clipUse", use);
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
        java.util.List<VoicePolish.Provider> currentProviders =
                polishProviders(c);
        String currentPrompt = polishPrompt(c);
        int currentPolish = polishCurrent(c);
        java.util.List<WebDavAccounts.Account> currentDavAccounts =
                davAccounts(c);
        String currentDavId = davCurrentId(c);
        WebDavAccounts.Account currentDav = WebDavAccounts.current(
                currentDavAccounts, currentDavId);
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
                    "hf_mirror", "github_proxy",
                    "polish_base", "polish_model", "polish_prompt", "phrases",
                    "dict_config", "shuangpin_scheme", "theme_custom"}) {
                if (settings.get(k) instanceof String) {
                    ed.putString(k, (String) settings.get(k));
                }
            }
            // 完全体备份含纠错 API Key 与坚果云应用密码,恢复即覆盖;
            // 旧备份(v2)没有这两个字段、或字段为空时不动本机已填的,
            // 免得恢复一份没填 Key 时的旧备份把现用 Key 抹掉
            for (String k : new String[]{"polish_key", "dav_pass"}) {
                Object v = settings.get(k);
                if (v instanceof String && !((String) v).isEmpty()) {
                    ed.putString(k, (String) v);
                }
            }
        }
        // 旧备份没有「语音模型常驻」这一项时恢复默认闲置 30 分钟释放,
        // 不让本机残留的一直保留/5 分钟档被误当成备份里的设置。
        Object keepObj = settingsObj instanceof java.util.Map
                ? ((java.util.Map<?, ?>) settingsObj).get("voice_model_keep")
                : null;
        if (!(keepObj instanceof Number)) {
            ed.putInt("voice_model_keep", ImeSettings.VOICE_KEEP_DEFAULT);
        }
        ed.apply();
        VoiceEngine.applyKeepPolicy(); // 恢复后立即按新档位生效
        if (settingsObj instanceof java.util.Map) {
            // 新备份整表恢复列表;旧备份从单套字段迁移,空 Key 不抹本机
            java.util.Map<?, ?> settingsMap =
                    (java.util.Map<?, ?>) settingsObj;
            Object legacyBase = settingsMap.get("polish_base");
            Object legacyModel = settingsMap.get("polish_model");
            Object legacyKey = settingsMap.get("polish_key");
            Object legacyPrompt = settingsMap.get("polish_prompt");
            java.util.List<VoicePolish.Provider> resolved =
                    VoicePolish.resolveBackupProviders(currentProviders,
                            settingsMap.get("polish_providers"),
                            legacyBase instanceof String
                                    ? (String) legacyBase : polishBase(c),
                            legacyModel instanceof String
                                    ? (String) legacyModel : polishModel(c),
                            legacyKey instanceof String
                                    ? (String) legacyKey : "");
            boolean usedIncoming = false;
            if (settingsMap.get("polish_providers") instanceof List) {
                java.util.List<VoicePolish.Provider> incoming =
                        VoicePolish.providersFromObject(
                                settingsMap.get("polish_providers"));
                usedIncoming = !incoming.isEmpty()
                        && (VoicePolish.hasAnyKey(incoming)
                                || !VoicePolish.hasAnyKey(currentProviders));
            }
            int resolvedCurrent = VoicePolish.resolveBackupCurrent(
                    settingsMap.get("polish_current"), resolved.size(),
                    currentPolish, usedIncoming);
            savePolishProviders(c, resolved,
                    legacyPrompt instanceof String
                            ? (String) legacyPrompt : currentPrompt,
                    resolvedCurrent);
        }
        boolean restoredDav = false;
        if (settingsObj instanceof java.util.Map) {
            java.util.Map<?, ?> sm = (java.util.Map<?, ?>) settingsObj;
            Object incomingAccounts = sm.get("dav_accounts");
            if (incomingAccounts instanceof List) {
                java.util.List<WebDavAccounts.Account> restored =
                        WebDavAccounts.fromObject(incomingAccounts);
                Object curObj = sm.get("dav_current");
                saveDavAccounts(c, restored,
                        curObj instanceof String ? (String) curObj : "");
                restoredDav = true;
            } else if (sm.containsKey("dav_base")
                    || sm.containsKey("dav_user")
                    || sm.containsKey("dav_pass")) {
                String base = sm.get("dav_base") instanceof String
                        ? (String) sm.get("dav_base")
                        : (currentDav == null
                                ? WebDavClient.DEFAULT_BASE : currentDav.base);
                String user = sm.get("dav_user") instanceof String
                        ? (String) sm.get("dav_user")
                        : (currentDav == null ? "" : currentDav.user);
                String pass = sm.get("dav_pass") instanceof String
                        ? (String) sm.get("dav_pass") : "";
                if (pass.isEmpty() && currentDav != null) {
                    pass = currentDav.pass;
                }
                java.util.List<WebDavAccounts.Account> migrated =
                        WebDavAccounts.migrateLegacy(base, user, pass);
                saveDavAccounts(c, migrated,
                        WebDavAccounts.currentId(migrated, ""));
                restoredDav = true;
            }
        }
        if (root.get("recentEmoji") instanceof String) {
            // 最近表情合并:备份的在前,本机独有的接后面,不整表覆盖
            java.util.List<String> mergedRecent = new java.util.ArrayList<>();
            for (String e : ((String) root.get("recentEmoji")).split(" ")) {
                if (!e.isEmpty() && !mergedRecent.contains(e)) {
                    mergedRecent.add(e);
                }
            }
            for (String e : recentEmoji(c)) {
                if (!mergedRecent.contains(e)) mergedRecent.add(e);
            }
            while (mergedRecent.size() > 32) {
                mergedRecent.remove(mergedRecent.size() - 1);
            }
            sp(c).edit().putString("recent_emoji",
                    String.join(" ", mergedRecent)).apply();
        }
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
        if (root.get("voiceFix") instanceof String) {
            Map<String, Integer> merged = voiceFix(c);
            VoiceLearning.mergeMax(merged,
                    VoiceLearning.parse((String) root.get("voiceFix")));
            saveVoiceFix(c, merged);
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
        int localClips = 0;
        if (root.get("clipboardJson") instanceof String) {
            String clipJson = (String) root.get("clipboardJson");
            List<ClipboardData.Tombstone> tombs = ClipboardData.mergeTombstones(
                    tombstones(c), ClipboardData.tombstonesFromJson(clipJson));
            // 完全体备份含本地+云端,按条合并进本机(不整表替换):
            // 同文云端状态取 cloudTs 新的,墓碑压旧云端副本,
            // 本机独有条目保留;旧 v2 备份只有云端条目,同样能恢复
            List<ClipboardData.Entry> merged =
                    ClipboardData.mergeWithTombstones(clipboard(c),
                            ClipboardData.fromJson(clipJson),
                            tombs, clipMax(c));
            List<ClipboardData.ImageEntry> mergedImages =
                    ClipboardData.mergeImagesWithTombstones(clipImages(c),
                            ClipboardData.imagesFromJson(clipJson), tombs);
            saveClipAll(c, merged, mergedImages, tombs);
            for (ClipboardData.Entry e : merged) {
                if (e.cloud) clips++; else localClips++;
            }
            saveUserWords(c, ClipboardData.mergeUserWords(userWords(c),
                    ClipboardData.userWordsFromJson(clipJson)));
        }
        Object pinnedObj = root.get("clipPinned") != null
                ? root.get("clipPinned") : root.get("clipPinnedCloud");
        if (pinnedObj instanceof java.util.List) {
            java.util.Set<String> pinned = pinnedClips(c);
            for (Object o : (java.util.List<Object>) pinnedObj) {
                if (o instanceof String) pinned.add((String) o);
            }
            sp(c).edit().putStringSet("clip_pinned", pinned).apply();
        }
        Object useObj = root.get("clipUse") != null
                ? root.get("clipUse") : root.get("clipUseCloud");
        if (useObj instanceof java.util.Map) {
            Map<String, Integer> counts = clipUseCounts(c);
            for (Map.Entry<String, Object> e
                    : ((java.util.Map<String, Object>) useObj)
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
        boolean hasKey = settingsObj instanceof java.util.Map
                && (VoicePolish.hasAnyKey(VoicePolish.providersFromObject(
                        ((java.util.Map<?, ?>) settingsObj)
                                .get("polish_providers")))
                        || (((java.util.Map<?, ?>) settingsObj)
                                .get("polish_key") instanceof String
                                && !((String) ((java.util.Map<?, ?>)
                                        settingsObj).get("polish_key"))
                                        .isEmpty()));
        return "完全体恢复完成:设置、学习、短语、表情统计已恢复,"
                + "剪贴板本地 " + localClips + " 条+云端 " + clips
                + " 条按条合并;" + (restoredDav
                        ? "坚果云账号列表与当前账号已恢复;"
                        : "这份备份没有坚果云账号,本机账号没动;")
                + (hasKey
                        ? "纠错/翻译配置列表、当前项与 API Key 已随备份恢复。"
                        : "这份备份没有纠错 API Key,本机已填的没动。");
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

    /** 语音同音纠错学习:错词\t改后词 -> 次数,本机存,随完全体备份走。 */
    public static Map<String, Integer> voiceFix(Context c) {
        return VoiceLearning.parse(sp(c).getString("voice_fix", ""));
    }

    public static void saveVoiceFix(Context c, Map<String, Integer> map) {
        sp(c).edit().putString("voice_fix", VoiceLearning.format(map)).apply();
    }

    public static void learnVoiceFix(Context c, String wrong, String right) {
        Map<String, Integer> map = voiceFix(c);
        VoiceLearning.record(map, wrong, right);
        saveVoiceFix(c, map);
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

    public static File streamDir(Context c) {
        return new File(modelDir(c), "stream-paraformer");
    }

    public static File streamFile(Context c, int i) {
        return new File(streamDir(c), STREAM_FILES[i]);
    }

    /** 流式档下满标记:三件全部下载成功才写。 */
    public static File streamDoneFile(Context c) {
        return new File(streamDir(c), ".done");
    }

    public static boolean streamReady(Context c) {
        boolean exact = true;
        for (int i = 0; i < STREAM_FILES.length; i++) {
            long len = streamFile(c, i).length();
            if (len <= 0) return false;
            if (len != STREAM_SIZES[i]) exact = false;
        }
        return exact || streamDoneFile(c).exists();
    }

    public static long streamDownloaded(Context c) {
        long n = 0;
        for (int i = 0; i < STREAM_FILES.length; i++) {
            File f = streamFile(c, i);
            n += Math.min(Math.max(f.length(), ModelDownload.partSize(f)),
                    STREAM_SIZES[i]);
        }
        return Math.min(n, STREAM_TOTAL);
    }

    /** 删流式档全部文件(含 .part);删的是当前档则切回已就绪离线档。 */
    public static long deleteStreamModel(Context c) {
        long n = 0;
        for (int i = 0; i < STREAM_FILES.length; i++) {
            File f = streamFile(c, i);
            File p = ModelDownload.partFile(f);
            if (f.exists()) { n += f.length(); f.delete(); }
            if (p.exists()) { n += p.length(); p.delete(); }
        }
        streamDoneFile(c).delete();
        modelGeneration++;
        if (voiceTier(c) == VoiceTier.STREAM) {
            if (modelReady(c)) setVoiceTier(c, VoiceTier.BASIC);
            else if (funReady(c)) setVoiceTier(c, VoiceTier.ENHANCED);
            else setVoiceTier(c, VoiceTier.BASIC);
        }
        return n;
    }

    /** 语音档位:0 基础 Paraformer / 1 增强 Fun-ASR-Nano,像豆包两档自选。 */
    /**
     * 语音录音中预览开关(内部配置,默认开)。关掉即回退 0.0.77:
     * 不显示预览,长句走后台静音分段提前识别+末段拼接/整段兜底。
     */
    public static boolean voicePreviewOn(Context c) {
        return bool(c, "voice_preview_on", true);
    }

    public static void setVoicePreviewOn(Context c, boolean v) {
        putBool(c, "voice_preview_on", v);
    }

    public static int voiceTier(Context c) {
        return VoiceTier.clamp(sp(c).getInt("voice_tier", VoiceTier.BASIC));
    }

    public static void setVoiceTier(Context c, int tier) {
        sp(c).edit().putInt("voice_tier", VoiceTier.clamp(tier)).apply();
    }

    /** 语音模型常驻档位:0 一直保留 / 1 闲置30分钟(默认) / 2 闲置5分钟。 */
    public static int voiceModelKeep(Context c) {
        return ImeSettings.clampVoiceKeep(
                sp(c).getInt("voice_model_keep", ImeSettings.VOICE_KEEP_DEFAULT));
    }

    public static void setVoiceModelKeep(Context c, int mode) {
        sp(c).edit().putInt("voice_model_keep",
                ImeSettings.clampVoiceKeep(mode)).apply();
    }

    public static File funDir(Context c) {
        return new File(modelDir(c), "funasr-nano");
    }

    public static File funFile(Context c, int i) {
        return new File(funDir(c), FUN_FILES[i]);
    }

    public static File funTokenizerDir(Context c) {
        return new File(funDir(c), "Qwen3-0.6B");
    }

    /** 增强档下满标记:下载全程成功才写,上游换文件大小变了也不误判没下完。 */
    public static File funDoneFile(Context c) {
        return new File(funDir(c), ".done");
    }

    public static boolean funReady(Context c) {
        boolean exact = true;
        for (int i = 0; i < FUN_FILES.length; i++) {
            long len = funFile(c, i).length();
            if (len <= 0) return false;
            if (len != FUN_SIZES[i]) exact = false;
        }
        return exact || funDoneFile(c).exists();
    }

    /** 当前档能用;增强/流式没下好时离线档下好了也算能用(自动回退)。 */
    public static boolean voiceReady(Context c) {
        int tier = voiceTier(c);
        if (tier == VoiceTier.ENHANCED) return funReady(c) || modelReady(c);
        if (tier == VoiceTier.STREAM) {
            return streamReady(c) || modelReady(c) || funReady(c);
        }
        return modelReady(c);
    }

    /** 实际生效档:选增强/流式没下好时回退离线可用档,不让语音罢工。 */
    public static int effectiveTier(Context c) {
        return VoiceStreamPolicy.effectiveTier(voiceTier(c),
                modelReady(c), funReady(c), streamReady(c), true);
    }

    public static long funDownloaded(Context c) {
        long n = 0;
        for (int i = 0; i < FUN_FILES.length; i++) {
            File f = funFile(c, i);
            // 正式文件与 .part 只取大的一份,双算会报出超过总量的进度
            n += Math.min(Math.max(f.length(), ModelDownload.partSize(f)),
                    FUN_SIZES[i]);
        }
        return Math.min(n, FUN_TOTAL);
    }

    /** 删增强档全部文件(含 .part);删的是当前档则切回基础。返回删掉字节。 */
    public static long deleteFunModel(Context c) {
        long n = 0;
        for (int i = 0; i < FUN_FILES.length; i++) {
            File f = funFile(c, i);
            File p = ModelDownload.partFile(f);
            if (f.exists()) { n += f.length(); f.delete(); }
            if (p.exists()) { n += p.length(); p.delete(); }
        }
        funDoneFile(c).delete();
        modelGeneration++;
        if (voiceTier(c) == VoiceTier.ENHANCED) {
            if (modelReady(c)) setVoiceTier(c, VoiceTier.BASIC);
            else if (streamReady(c)) setVoiceTier(c, VoiceTier.STREAM);
            else setVoiceTier(c, VoiceTier.BASIC);
        }
        return n;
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
        // 增强档不进基础残文件账:此前完整增强文件被算成近 1GB
        // 残文件、点删残文件会误删增强模型。增强半成品走它自己
        // 的状态行与「删除增强模型」。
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
