package com.wulaxy.xueqingime;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 剪贴板数据:文字条目 + 图片条目 + 墓碑,纯 Java 可自测。
 * 同步/备份规则(小宝定):日常同步只有手动「上传云端」选中的
 * cloud 条目进坚果云,本地条目不参与同步;但手动点的完全体
 * 备份含本地+云端全部条目(见 Prefs.exportBackup)。
 * ts=复制时刻(排序用);cloudTs=云端状态最后变更时刻(上传/移出),
 * 墓碑只跟 cloudTs 比:重新复制只刷 ts,不把已删云端条目带回来,
 * 重新手动上传才复活。synced=false 表示已选云端/已删但还没推上
 * 远端(待上传/待同步删除),推成功才置 true,多设备状态一致。
 * 删除/移出云端写墓碑:其他设备同步后云端副本消失,本地已有
 * 副本的降回本地保留(不删本地),没副本的不再被远端带回来。
 *
 * 0.0.72:local 与 cloud 独立——
 * local=true,cloud=false=本机复制(只进本地页签,不同步);
 * local=true,cloud=true=本机上传(本地页签和云端页签都显示,复制不是搬走);
 * local=false,cloud=true=云端副本(他机同步来的或本机删了本地副本的,
 * 只进云端页签,不冒充本机复制)。
 * 旧数据/旧备份没有 local 字段时按 local=true 迁移(原来的 cloud=true
 * 都是本机上传的),坚果云 syncOnly 报文不写 local,读回来一律 local=false。
 */
public final class ClipboardData {
    public static final int MAX = 50;
    /** 图片历史上限(张),固定图不占名额。 */
    public static final int IMAGE_MAX = 20;
    /** 单图本地保存上限 20MB,超过不收。 */
    public static final long IMAGE_LOCAL_MAX_BYTES = 20L * 1024 * 1024;
    /** 单图上传云端上限 5MB,超过只能留本地。 */
    public static final long IMAGE_CLOUD_MAX_BYTES = 5L * 1024 * 1024;
    public static final int TOMB_MAX = 200;

    public static final class Entry {
        public final String text;
        public final long ts;
        public final String device;
        /** 本机是否还留着这份副本(与 cloud 独立)。 */
        public final boolean local;
        public final boolean cloud;
        public final long cloudTs;
        public final boolean synced;

        public Entry(String text, long ts, String device) {
            this(text, ts, device, false);
        }

        /** 兼容旧构造:本机副本 local=true,cloud 独立。 */
        public Entry(String text, long ts, String device, boolean cloud) {
            this(text, ts, device, cloud, cloud ? ts : 0, cloud);
        }

        public Entry(String text, long ts, String device, boolean cloud,
                     long cloudTs, boolean synced) {
            this(text, ts, device, cloud, true, cloudTs, synced);
        }

        public Entry(String text, long ts, String device, boolean cloud,
                     boolean local, long cloudTs, boolean synced) {
            this.text = text;
            this.ts = ts;
            this.device = device == null ? "" : device;
            // 不在云端就必然是本地副本,不产生两标志都 false 的幽灵条目
            this.local = local || !cloud;
            this.cloud = cloud;
            this.cloudTs = cloudTs;
            this.synced = cloud && synced;
        }

        /** 手动上传/移出:云端状态变更,待推远端(synced=false),本地副本保留。 */
        public Entry withCloud(boolean c, long now) {
            return new Entry(text, c ? Math.max(ts, now) : ts, device, c,
                    true, now, false);
        }

        /** 只删本地这份:云端副本不动,不写墓碑、不推同步。 */
        public Entry removeLocal() {
            return cloud ? new Entry(text, ts, device, true, false,
                    cloudTs, synced) : this;
        }

        public Entry withLocal(boolean l) {
            return new Entry(text, ts, device, cloud, l, cloudTs, synced);
        }

        public Entry withSynced(boolean s) {
            return new Entry(text, ts, device, cloud, local, cloudTs, s);
        }
    }

    /** 图片条目:id=内容 SHA-256,文件在应用私有目录 clip_images/<id>.<ext>。 */
    public static final class ImageEntry {
        public final String id;
        public final String mime;
        public final long ts;
        public final String device;
        /** 本机是否还留着这份副本(与 cloud 独立)。 */
        public final boolean local;
        public final boolean cloud;
        public final int width;
        public final int height;
        public final long bytes;
        public final long cloudTs;
        public final boolean synced;

        public ImageEntry(String id, String mime, long ts, String device,
                          boolean cloud, int width, int height, long bytes) {
            this(id, mime, ts, device, cloud, width, height, bytes,
                    cloud ? ts : 0, cloud);
        }

        public ImageEntry(String id, String mime, long ts, String device,
                          boolean cloud, int width, int height, long bytes,
                          long cloudTs, boolean synced) {
            this(id, mime, ts, device, cloud, true, width, height, bytes,
                    cloudTs, synced);
        }

        public ImageEntry(String id, String mime, long ts, String device,
                          boolean cloud, boolean local, int width, int height,
                          long bytes, long cloudTs, boolean synced) {
            this.id = id == null ? "" : id;
            this.mime = mime == null || mime.isEmpty() ? "image/png" : mime;
            this.ts = ts;
            this.device = device == null ? "" : device;
            this.local = local || !cloud;
            this.cloud = cloud;
            this.width = width;
            this.height = height;
            this.bytes = bytes;
            this.cloudTs = cloudTs;
            this.synced = cloud && synced;
        }

        /** 手动上传/移出:云端状态变更,待推远端(synced=false),本地副本保留。 */
        public ImageEntry withCloud(boolean c, long now) {
            return new ImageEntry(id, mime, c ? Math.max(ts, now) : ts,
                    device, c, true, width, height, bytes, now, false);
        }

        /** 只删本地这份:云端副本和图片文件都不动。 */
        public ImageEntry removeLocal() {
            return cloud ? new ImageEntry(id, mime, ts, device, true, false,
                    width, height, bytes, cloudTs, synced) : this;
        }

        public ImageEntry withLocal(boolean l) {
            return new ImageEntry(id, mime, ts, device, cloud, l, width,
                    height, bytes, cloudTs, synced);
        }

        public ImageEntry withSynced(boolean s) {
            return new ImageEntry(id, mime, ts, device, cloud, local, width,
                    height, bytes, cloudTs, s);
        }

        public String fileName() {
            return id + "." + extOf(mime);
        }

        /** 固定/常用计数共用键,与文字条目同一套集合。 */
        public String pinKey() {
            return "img:" + id;
        }
    }

    /** 墓碑:key=文字原文或 img:<id>.<ext>,ts=移出/删除时刻。 */
    public static final class Tombstone {
        public final String key;
        public final long ts;
        /** false=删除还没推上远端,其他设备还不知道。 */
        public final boolean synced;

        public Tombstone(String key, long ts) {
            this(key, ts, true);
        }

        public Tombstone(String key, long ts, boolean synced) {
            this.key = key == null ? "" : key;
            this.ts = ts;
            this.synced = synced;
        }

        public Tombstone withSynced(boolean s) {
            return new Tombstone(key, ts, s);
        }
    }

    private ClipboardData() {}

    public static String extOf(String mime) {
        if (mime == null) return "png";
        switch (mime.toLowerCase(java.util.Locale.ROOT)) {
            case "image/jpeg": return "jpg";
            case "image/png": return "png";
            case "image/gif": return "gif";
            case "image/webp": return "webp";
            case "image/bmp": return "bmp";
            case "image/heic": return "heic";
            case "image/heif": return "heif";
            default: return "png";
        }
    }

    public static String mimeOfExt(String ext) {
        if (ext == null) return "image/png";
        switch (ext.toLowerCase(java.util.Locale.ROOT)) {
            case "jpg": case "jpeg": return "image/jpeg";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "bmp": return "image/bmp";
            case "heic": return "image/heic";
            case "heif": return "image/heif";
            default: return "image/png";
        }
    }

    // ---------- 文字条目合并/裁剪 ----------

    public static List<Entry> merge(List<Entry> a, List<Entry> b) {
        return merge(a, b, MAX);
    }

    public static List<Entry> merge(List<Entry> a, List<Entry> b, int max) {
        Map<String, Entry> byText = new LinkedHashMap<>();
        for (List<Entry> list : new List[]{a, b}) {
            if (list == null) continue;
            for (Entry e : list) {
                if (e == null || e.text == null || e.text.isEmpty()) continue;
                Entry old = byText.get(e.text);
                if (old == null) {
                    byText.put(e.text, e);
                } else {
                    // 复制时间取新;云端状态取 cloudTs 新的那份
                    // (移出/删除后的旧云端副本压不过来,反之亦然)
                    Entry newer = e.ts > old.ts ? e : old;
                    Entry state = e.cloudTs > old.cloudTs ? e : old;
                    boolean cloud = e.cloudTs == old.cloudTs
                            ? (old.cloud || e.cloud) : state.cloud;
                    // 本地副本只要任一侧有就留着;他机云端条目 local=false
                    // 不会把本机已有本地副本顶掉,也不会凭空生成本地副本
                    boolean local = old.local || e.local;
                    // 已同步只认推上过当前 cloudTs 版本的副本:
                    // 墓碑后重新上传 cloudTs 更新,旧副本的 synced 不算
                    long stateTs = Math.max(old.cloudTs, e.cloudTs);
                    boolean synced = cloud && ((old.cloud && old.synced
                            && old.cloudTs >= stateTs)
                            || (e.cloud && e.synced && e.cloudTs >= stateTs));
                    byText.put(e.text, new Entry(newer.text, newer.ts,
                            newer.device, cloud, local,
                            Math.max(old.cloudTs, e.cloudTs), synced));
                }
            }
        }
        List<Entry> out = new ArrayList<>(byText.values());
        out.sort(Comparator.comparingLong((Entry e) -> e.ts).reversed());
        int cap = max > 0 ? max : MAX;
        if (out.size() > cap) out = new ArrayList<>(out.subList(0, cap));
        return out;
    }

    /**
     * 同步合并:墓碑压过云端旧副本。删除/移出同步到其他设备后,
     * 云端副本消失;本地已有副本的降回本地保留,没有的不带回来。
     * 重新手动上传(cloudTs 刷新到墓碑之后)才复活。
     */
    public static List<Entry> mergeWithTombstones(List<Entry> local,
            List<Entry> remote, List<Tombstone> tombs, int max) {
        Map<String, Long> tomb = tombMap(tombs);
        java.util.Set<String> localTexts = new java.util.HashSet<>();
        if (local != null) {
            for (Entry e : local) {
                if (e != null && e.local) localTexts.add(e.text);
            }
        }
        List<Entry> merged = merge(local, remote, Integer.MAX_VALUE);
        List<Entry> out = new ArrayList<>();
        for (Entry e : merged) {
            Long t = tomb.get(e.text);
            // 墓碑只压云端状态(cloudTs),重新复制刷 ts 不复活;
            // 墓碑后重新手动上传(cloudTs 更新)才复活。
            if (t != null && e.cloud && e.cloudTs <= t) {
                // 墓碑只压云端副本:本地已有副本降回本地保留,不删本地;
                // 没有本地副本就不带回来(也不把云端副本变成新本地条目)
                if (localTexts.contains(e.text)) {
                    out.add(new Entry(e.text, e.ts, e.device, false,
                            true, t, false));
                }
                continue;
            }
            out.add(e);
        }
        int cap = max > 0 ? max : MAX;
        if (out.size() > cap) out = new ArrayList<>(out.subList(0, cap));
        return out;
    }

    public static List<Entry> prune(List<Entry> entries, int max, int keepDays, long nowMs) {
        List<Entry> out = new ArrayList<>();
        if (entries == null) return out;
        long cutoff = keepDays > 0 ? nowMs - keepDays * 86400000L : Long.MIN_VALUE;
        for (Entry e : entries) {
            if (e == null || e.text == null || e.text.isEmpty()) continue;
            if (e.ts > 0 && e.ts < cutoff) continue;
            out.add(e);
        }
        out.sort(Comparator.comparingLong((Entry e) -> e.ts).reversed());
        int cap = max > 0 ? max : MAX;
        if (out.size() > cap) out = new ArrayList<>(out.subList(0, cap));
        return out;
    }

    // ---------- 图片条目合并/裁剪 ----------

    public static List<ImageEntry> mergeImages(List<ImageEntry> a,
                                               List<ImageEntry> b) {
        Map<String, ImageEntry> byId = new LinkedHashMap<>();
        for (List<ImageEntry> list : new List[]{a, b}) {
            if (list == null) continue;
            for (ImageEntry e : list) {
                if (e == null || e.id.isEmpty()) continue;
                ImageEntry old = byId.get(e.id);
                if (old == null) {
                    byId.put(e.id, e);
                } else {
                    ImageEntry newer = e.ts > old.ts ? e : old;
                    ImageEntry state = e.cloudTs > old.cloudTs ? e : old;
                    boolean cloud = e.cloudTs == old.cloudTs
                            ? (old.cloud || e.cloud) : state.cloud;
                    boolean local = old.local || e.local;
                    long stateTs = Math.max(old.cloudTs, e.cloudTs);
                    boolean synced = cloud && ((old.cloud && old.synced
                            && old.cloudTs >= stateTs)
                            || (e.cloud && e.synced && e.cloudTs >= stateTs));
                    byId.put(e.id, new ImageEntry(newer.id, newer.mime,
                            newer.ts, newer.device, cloud, local,
                            Math.max(old.width, e.width),
                            Math.max(old.height, e.height),
                            Math.max(old.bytes, e.bytes),
                            Math.max(old.cloudTs, e.cloudTs), synced));
                }
            }
        }
        List<ImageEntry> out = new ArrayList<>(byId.values());
        out.sort(Comparator.comparingLong((ImageEntry e) -> e.ts).reversed());
        return out;
    }

    public static List<ImageEntry> mergeImagesWithTombstones(
            List<ImageEntry> local, List<ImageEntry> remote,
            List<Tombstone> tombs) {
        Map<String, Long> tomb = tombMap(tombs);
        java.util.Set<String> localIds = new java.util.HashSet<>();
        if (local != null) {
            for (ImageEntry e : local) {
                if (e != null && e.local) localIds.add(e.id);
            }
        }
        List<ImageEntry> out = new ArrayList<>();
        for (ImageEntry e : mergeImages(local, remote)) {
            Long t = tomb.get("img:" + e.fileName());
            if (t == null) t = tomb.get("img:" + e.id);
            if (t != null && e.cloud && e.cloudTs <= t) {
                if (localIds.contains(e.id)) {
                    out.add(new ImageEntry(e.id, e.mime, e.ts, e.device,
                            false, true, e.width, e.height, e.bytes, t, false));
                }
                continue;
            }
            out.add(e);
        }
        return out;
    }

    /** 图片裁剪:上限张数+保留天数,固定图豁免(文件跟着条目走,误删代价大)。 */
    public static List<ImageEntry> pruneImages(List<ImageEntry> entries,
            int max, int keepDays, long nowMs, java.util.Set<String> pinnedKeys) {
        List<ImageEntry> sorted = mergeImages(entries, null);
        long cutoff = keepDays > 0 ? nowMs - keepDays * 86400000L : Long.MIN_VALUE;
        int cap = max > 0 ? max : IMAGE_MAX;
        List<ImageEntry> out = new ArrayList<>();
        int kept = 0;
        for (ImageEntry e : sorted) {
            boolean pinned = pinnedKeys != null && pinnedKeys.contains(e.pinKey());
            if (!pinned && e.ts > 0 && e.ts < cutoff) continue;
            if (!pinned && kept >= cap) continue;
            out.add(e);
            if (!pinned) kept++;
        }
        return out;
    }

    // ---------- 墓碑 ----------

    public static Map<String, Long> tombMap(List<Tombstone> tombs) {
        Map<String, Long> out = new HashMap<>();
        if (tombs != null) {
            for (Tombstone t : tombs) {
                if (t == null || t.key.isEmpty()) continue;
                out.merge(t.key, t.ts, Math::max);
            }
        }
        return out;
    }

    public static List<Tombstone> mergeTombstones(List<Tombstone> a,
                                                  List<Tombstone> b) {
        Map<String, Tombstone> map = new HashMap<>();
        for (List<Tombstone> list : new List[]{a, b}) {
            if (list == null) continue;
            for (Tombstone t : list) {
                if (t == null || t.key.isEmpty()) continue;
                Tombstone old = map.get(t.key);
                if (old == null || t.ts > old.ts) map.put(t.key, t);
                else if (t.ts == old.ts && t.synced && !old.synced) {
                    map.put(t.key, t);
                }
            }
        }
        List<Tombstone> out = new ArrayList<>(map.values());
        out.sort(Comparator.comparingLong((Tombstone t) -> t.ts).reversed());
        if (out.size() > TOMB_MAX) out = new ArrayList<>(out.subList(0, TOMB_MAX));
        return out;
    }

    // ---------- JSON ----------

    public static String toJson(List<Entry> entries, String device) {
        return toJson(entries, device, null);
    }

    public static String toJson(List<Entry> entries, String device,
                                Map<String, Integer> userWords) {
        return toJson(entries, device, userWords, null, null, false);
    }

    /**
     * syncOnly=true 是推坚果云的版本:只含 cloud 条目/图片+墓碑+userWords,
     * 本地条目一个字都不出门,且不写 local 字段(远端条目只算云端副本)。
     * false 是本机存储/完全体备份,全含并写 local 字段区分本地+云端与纯云端。
     */
    public static String toJson(List<Entry> entries, String device,
                                Map<String, Integer> userWords,
                                List<ImageEntry> images,
                                List<Tombstone> tombs, boolean syncOnly) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", 3);
        root.put("device", device);
        root.put("updated", System.currentTimeMillis());
        List<Object> arr = new ArrayList<>();
        if (entries != null) {
            for (Entry e : entries) {
                if (syncOnly && !e.cloud) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("text", e.text);
                m.put("ts", e.ts);
                m.put("device", e.device);
                m.put("cloud", e.cloud);
                if (!syncOnly) m.put("local", e.local);
                m.put("cloudTs", e.cloudTs);
                m.put("synced", e.synced);
                arr.add(m);
            }
        }
        root.put("clipboard", arr);
        List<Object> imgs = new ArrayList<>();
        if (images != null) {
            for (ImageEntry e : images) {
                if (syncOnly && !e.cloud) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", e.id);
                m.put("mime", e.mime);
                m.put("ts", e.ts);
                m.put("device", e.device);
                m.put("cloud", e.cloud);
                if (!syncOnly) m.put("local", e.local);
                m.put("w", e.width);
                m.put("h", e.height);
                m.put("bytes", e.bytes);
                m.put("cloudTs", e.cloudTs);
                m.put("synced", e.synced);
                imgs.add(m);
            }
        }
        root.put("images", imgs);
        List<Object> tb = new ArrayList<>();
        if (tombs != null) {
            for (Tombstone t : tombs) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("key", t.key);
                m.put("ts", t.ts);
                m.put("synced", t.synced);
                tb.add(m);
            }
        }
        root.put("tombstones", tb);
        List<Object> uw = new ArrayList<>();
        if (userWords != null) {
            for (Map.Entry<String, Integer> e : userWords.entrySet()) {
                String[] parts = e.getKey().split("\t", 2);
                if (parts.length != 2) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("py", parts[0]);
                m.put("word", parts[1]);
                m.put("count", e.getValue());
                uw.add(m);
            }
        }
        root.put("userWords", uw);
        root.put("settings", new LinkedHashMap<>());
        return Json.stringify(root);
    }

    /**
     * 0.0.77 同步内容规范化哈希:忽略每次生成都会变的 updated、根 device,
     * 以及同步状态 synced;按 key 排序后 SHA-256。内容真变了哈希才变,
     * 用来在上传前跳过内容未变的重复 PUT。
     */
    public static String contentHash(String json) {
        if (json == null || json.trim().isEmpty()) return "";
        Object root;
        try {
            root = Json.parse(json);
        } catch (Exception e) {
            root = json;
        }
        Object canonical = canonicalForHash(root, true);
        String text = Json.stringify(canonical);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }

    @SuppressWarnings("unchecked")
    private static Object canonicalForHash(Object v, boolean root) {
        if (v instanceof Map) {
            TreeMap<String, Object> out = new TreeMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                String k = String.valueOf(e.getKey());
                if (root && ("updated".equals(k) || "device".equals(k))) continue;
                if ("synced".equals(k)) continue;
                out.put(k, canonicalForHash(e.getValue(), false));
            }
            return out;
        }
        if (v instanceof List) {
            List<Object> out = new ArrayList<>();
            for (Object o : (List<?>) v) out.add(canonicalForHash(o, false));
            return out;
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> rootOf(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            Object root = Json.parse(json);
            return root instanceof Map ? (Map<String, Object>) root : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 读本机/完全体备份的文字条目。老格式没有 cloud 字段:那是自动同步
     * 时代的条目,按 cloud=true 迁移;没有 local 字段按 local=true 迁移
     * (旧 cloud=true 本来就是本机上传的,迁移后本地页签也看得见)。
     */
    public static List<Entry> fromJson(String json) {
        return fromJson(json, false);
    }

    /** 读坚果云同步 JSON:远端条目只是云端副本,一律 local=false。 */
    public static List<Entry> fromSyncJson(String json) {
        return fromJson(json, true);
    }

    @SuppressWarnings("unchecked")
    private static List<Entry> fromJson(String json, boolean syncOnly) {
        List<Entry> out = new ArrayList<>();
        Map<String, Object> root = rootOf(json);
        if (root == null) return out;
        Object arr = root.get("clipboard");
        if (!(arr instanceof List)) return out;
        for (Object o : (List<Object>) arr) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            Object text = m.get("text");
            if (!(text instanceof String) || ((String) text).isEmpty()) continue;
            long ts = m.get("ts") instanceof Number ? ((Number) m.get("ts")).longValue() : 0;
            String dev = m.get("device") instanceof String ? (String) m.get("device") : "";
            boolean cloud = !(m.get("cloud") instanceof Boolean)
                    || (Boolean) m.get("cloud");
            boolean local = !syncOnly && (!(m.get("local") instanceof Boolean)
                    || (Boolean) m.get("local"));
            long cloudTs = m.get("cloudTs") instanceof Number
                    ? ((Number) m.get("cloudTs")).longValue()
                    : (cloud ? ts : 0);
            boolean synced = !(m.get("synced") instanceof Boolean)
                    || (Boolean) m.get("synced");
            out.add(new Entry((String) text, ts, dev, cloud, local,
                    cloudTs, synced));
        }
        return merge(out, null, Integer.MAX_VALUE);
    }

    public static List<ImageEntry> imagesFromJson(String json) {
        return imagesFromJson(json, false);
    }

    /** 读坚果云同步 JSON 里的图片:远端副本一律 local=false。 */
    public static List<ImageEntry> imagesFromSyncJson(String json) {
        return imagesFromJson(json, true);
    }

    @SuppressWarnings("unchecked")
    private static List<ImageEntry> imagesFromJson(String json,
                                                   boolean syncOnly) {
        List<ImageEntry> out = new ArrayList<>();
        Map<String, Object> root = rootOf(json);
        if (root == null) return out;
        Object arr = root.get("images");
        if (!(arr instanceof List)) return out;
        for (Object o : (List<Object>) arr) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            Object id = m.get("id");
            if (!(id instanceof String) || ((String) id).isEmpty()) continue;
            String mime = m.get("mime") instanceof String ? (String) m.get("mime") : "image/png";
            long ts = m.get("ts") instanceof Number ? ((Number) m.get("ts")).longValue() : 0;
            String dev = m.get("device") instanceof String ? (String) m.get("device") : "";
            boolean cloud = m.get("cloud") instanceof Boolean && (Boolean) m.get("cloud");
            boolean local = !syncOnly && (!(m.get("local") instanceof Boolean)
                    || (Boolean) m.get("local"));
            int w = m.get("w") instanceof Number ? ((Number) m.get("w")).intValue() : 0;
            int h = m.get("h") instanceof Number ? ((Number) m.get("h")).intValue() : 0;
            long bytes = m.get("bytes") instanceof Number
                    ? ((Number) m.get("bytes")).longValue() : 0;
            long cloudTs = m.get("cloudTs") instanceof Number
                    ? ((Number) m.get("cloudTs")).longValue()
                    : (cloud ? ts : 0);
            boolean synced = !(m.get("synced") instanceof Boolean)
                    || (Boolean) m.get("synced");
            out.add(new ImageEntry((String) id, mime, ts, dev, cloud, local,
                    w, h, bytes, cloudTs, synced));
        }
        return mergeImages(out, null);
    }

    @SuppressWarnings("unchecked")
    public static List<Tombstone> tombstonesFromJson(String json) {
        List<Tombstone> out = new ArrayList<>();
        Map<String, Object> root = rootOf(json);
        if (root == null) return out;
        Object arr = root.get("tombstones");
        if (!(arr instanceof List)) return out;
        for (Object o : (List<Object>) arr) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            Object key = m.get("key");
            if (!(key instanceof String) || ((String) key).isEmpty()) continue;
            long ts = m.get("ts") instanceof Number ? ((Number) m.get("ts")).longValue() : 0;
            boolean synced = !(m.get("synced") instanceof Boolean)
                    || (Boolean) m.get("synced");
            out.add(new Tombstone((String) key, ts, synced));
        }
        return mergeTombstones(out, null);
    }

    /** 从同步 JSON 读 userWords; 合并时同词取次数最大值。 */
    @SuppressWarnings("unchecked")
    public static Map<String, Integer> userWordsFromJson(String json) {
        Map<String, Integer> out = new HashMap<>();
        Map<String, Object> root = rootOf(json);
        if (root == null) return out;
        Object arr = root.get("userWords");
        if (!(arr instanceof List)) return out;
        for (Object o : (List<Object>) arr) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            Object py = m.get("py"), word = m.get("word"), count = m.get("count");
            if (!(py instanceof String) || !(word instanceof String)) continue;
            int n = count instanceof Number ? ((Number) count).intValue() : 1;
            out.merge(py + "\t" + word, n, Math::max);
        }
        return out;
    }

    /** 待推远端的变更数:已选云端未推上 + 删除墓碑未推上。 */
    public static int pendingCount(List<Entry> entries,
            List<ImageEntry> images, List<Tombstone> tombs) {
        int n = 0;
        if (entries != null) {
            for (Entry e : entries) if (e.cloud && !e.synced) n++;
        }
        if (images != null) {
            for (ImageEntry e : images) if (e.cloud && !e.synced) n++;
        }
        if (tombs != null) {
            for (Tombstone t : tombs) if (!t.synced) n++;
        }
        return n;
    }

    public static List<Entry> markSynced(List<Entry> entries) {
        List<Entry> out = new ArrayList<>();
        if (entries != null) {
            for (Entry e : entries) out.add(e.cloud ? e.withSynced(true) : e);
        }
        return out;
    }

    public static List<ImageEntry> markImagesSynced(List<ImageEntry> images) {
        List<ImageEntry> out = new ArrayList<>();
        if (images != null) {
            for (ImageEntry e : images) {
                out.add(e.cloud ? e.withSynced(true) : e);
            }
        }
        return out;
    }

    public static List<Tombstone> markTombsSynced(List<Tombstone> tombs) {
        List<Tombstone> out = new ArrayList<>();
        if (tombs != null) {
            for (Tombstone t : tombs) out.add(t.withSynced(true));
        }
        return out;
    }

    public static Map<String, Integer> mergeUserWords(
            Map<String, Integer> a, Map<String, Integer> b) {
        Map<String, Integer> out = new HashMap<>();
        if (a != null) out.putAll(a);
        if (b != null) b.forEach((k, v) -> out.merge(k, v, Math::max));
        return out;
    }
}
