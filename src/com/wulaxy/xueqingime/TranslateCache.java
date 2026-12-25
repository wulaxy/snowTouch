package com.wulaxy.xueqingime;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 翻译结果 LRU 缓存(纯逻辑,可自测):同一句重复译直接秒出,
 * key 由 方向+原文 组成,不存 Key/日志。线程安全,容量固定。
 */
public final class TranslateCache {
    public static final int DEFAULT_CAPACITY = 64;
    private final int capacity;
    private final LinkedHashMap<String, String> map;

    public TranslateCache() {
        this(DEFAULT_CAPACITY);
    }

    public TranslateCache(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.map = new LinkedHashMap<String, String>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(
                    Map.Entry<String, String> eldest) {
                return size() > TranslateCache.this.capacity;
            }
        };
    }

    /** 方向+原文组成缓存键(原文去首尾空白,不改中间)。 */
    public static String key(String from, String to, String text) {
        return (from == null ? "" : from) + ">"
                + (to == null ? "" : to) + ":"
                + (text == null ? "" : text.trim());
    }

    public synchronized String get(String key) {
        if (key == null) return null;
        return map.get(key);
    }

    public synchronized void put(String key, String value) {
        if (key == null || key.isEmpty()
                || value == null || value.trim().isEmpty()) return;
        map.put(key, value.trim());
    }

    public synchronized int size() {
        return map.size();
    }

    public synchronized int capacity() {
        return capacity;
    }

    public synchronized void clear() {
        map.clear();
    }
}
