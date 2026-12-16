package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 剪贴板数据:文字条目 {text,ts,device,cloud} + 图片条目 + 墓碑。
 * 同步规则(小宝定):只有 cloud=true 的条目进坚果云 WebDAV,
 * 本地条目默认不同步,手动「上传云端」才变 cloud。
 * 移出云端/删除云端条目写墓碑,同步时远端旧副本不再带回来;
 * 本地副本(cloud=false)不受墓碑影响。纯 Java 可自测。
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
        public final boolean cloud;

        public Entry(String text, long ts, String device) {
            this(text, ts, device, false);
        }

        public Entry(String text, long ts, String device, boolean cloud) {
            this.text = text;
            this.ts = ts;
            this.device = device == null ? "" : device;
            this.cloud = cloud;
        }

        public Entry withCloud(boolean c, long newTs) {
            return new Entry(text, newTs, device, c);
        }
    }

    /** 图片条目:id=内容 SHA-256,文件在应用私有目录 clip_images/<id>.<ext>。 */
    public static final class ImageEntry {
        public final String id;
        public final String mime;
        public final long ts;
        public final String device;
        public final boolean cloud;
        public final int width;
        public final int height;
        public final long bytes;

        public ImageEntry(String id, String mime, long ts, String device,
                          boolean cloud, int width, int height, long bytes) {
            this.id = id == null ? "" : id;
            this.mime = mime == null || mime.isEmpty() ? "image/png" : mime;
            this.ts = ts;
            this.device = device == null ? "" : device;
            this.cloud = cloud;
            this.width = width;
            this.height = height;
            this.bytes = bytes;
        }

        public ImageEntry withCloud(boolean c, long newTs) {
            return new ImageEntry(id, mime, newTs, device, c, width, height, bytes);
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

        public Tombstone(String key, long ts) {
            this.key = key == null ? "" : key;
            this.ts = ts;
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
                    Entry newer = e.ts > old.ts ? e : old;
                    byText.put(e.text, new Entry(newer.text, newer.ts,
                            newer.device, old.cloud || e.cloud));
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
     * 同步合并:墓碑压过云端旧副本。条目被墓碑盖住(ts<=墓碑)时,
     * 本地有副本就降回本地条目保留,没有就丢弃,不再被远端带回来。
     * 重新上传会把 ts 刷新到墓碑之后,不受影响。
     */
    public static List<Entry> mergeWithTombstones(List<Entry> local,
            List<Entry> remote, List<Tombstone> tombs, int max) {
        Map<String, Long> tomb = tombMap(tombs);
        java.util.Set<String> localTexts = new java.util.HashSet<>();
        if (local != null) {
            for (Entry e : local) if (e != null) localTexts.add(e.text);
        }
        List<Entry> merged = merge(local, remote, Integer.MAX_VALUE);
        List<Entry> out = new ArrayList<>();
        for (Entry e : merged) {
            Long t = tomb.get(e.text);
            if (t != null && e.ts <= t) {
                if (localTexts.contains(e.text) && !e.cloud) out.add(e);
                else if (localTexts.contains(e.text)) {
                    out.add(e.withCloud(false, e.ts)); // 移出云端:本地副本留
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
                    byId.put(e.id, new ImageEntry(newer.id, newer.mime,
                            newer.ts, newer.device, old.cloud || e.cloud,
                            Math.max(old.width, e.width),
                            Math.max(old.height, e.height),
                            Math.max(old.bytes, e.bytes)));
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
            for (ImageEntry e : local) if (e != null) localIds.add(e.id);
        }
        List<ImageEntry> out = new ArrayList<>();
        for (ImageEntry e : mergeImages(local, remote)) {
            Long t = tomb.get("img:" + e.fileName());
            if (t == null) t = tomb.get("img:" + e.id);
            if (t != null && e.ts <= t) {
                if (localIds.contains(e.id)) out.add(e.withCloud(false, e.ts));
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
        Map<String, Long> map = tombMap(a);
        tombMap(b).forEach((k, v) -> map.merge(k, v, Math::max));
        List<Tombstone> out = new ArrayList<>();
        for (Map.Entry<String, Long> e : map.entrySet()) {
            out.add(new Tombstone(e.getKey(), e.getValue()));
        }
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
     * 本地条目一个字都不出门。false 是本机存储,全含。
     */
    public static String toJson(List<Entry> entries, String device,
                                Map<String, Integer> userWords,
                                List<ImageEntry> images,
                                List<Tombstone> tombs, boolean syncOnly) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", 2);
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
                m.put("w", e.width);
                m.put("h", e.height);
                m.put("bytes", e.bytes);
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
     * 读文字条目。老格式没有 cloud 字段:那是自动同步时代的条目,
     * 已经在云端,按 cloud=true 迁移;新本地条目显式写 cloud=false。
     */
    @SuppressWarnings("unchecked")
    public static List<Entry> fromJson(String json) {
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
            out.add(new Entry((String) text, ts, dev, cloud));
        }
        return merge(out, null, Integer.MAX_VALUE);
    }

    @SuppressWarnings("unchecked")
    public static List<ImageEntry> imagesFromJson(String json) {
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
            int w = m.get("w") instanceof Number ? ((Number) m.get("w")).intValue() : 0;
            int h = m.get("h") instanceof Number ? ((Number) m.get("h")).intValue() : 0;
            long bytes = m.get("bytes") instanceof Number
                    ? ((Number) m.get("bytes")).longValue() : 0;
            out.add(new ImageEntry((String) id, mime, ts, dev, cloud, w, h, bytes));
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
            out.add(new Tombstone((String) key, ts));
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

    public static Map<String, Integer> mergeUserWords(
            Map<String, Integer> a, Map<String, Integer> b) {
        Map<String, Integer> out = new HashMap<>();
        if (a != null) out.putAll(a);
        if (b != null) b.forEach((k, v) -> out.merge(k, v, Math::max));
        return out;
    }
}
