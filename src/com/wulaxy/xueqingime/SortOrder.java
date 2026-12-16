package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 表情/符号排序(纯 Java,可自测):顶栏上排是排序、下排是分类,
 * 常用/最近不是分类。分类不硬拆:全部分类连续段滚动,
 * 点分类下滑定位、滚动高亮跟随;排序只作用于各分类段内,
 * 常用=使用次数降序,时间=最近使用降序,
 * 自定义=长按固定的排最前(后固定的更靠前),其余默认序,
 * 默认=原始顺序。没用过/没固定的保持默认序垫后。
 * 统计 {次数,最近时间,固定时间} 序列化成 JSON 存本机。
 */
public final class SortOrder {
    private SortOrder() {}

    public static final int MODE_COMMON = 0; // 常用:次数
    public static final int MODE_TIME = 1;   // 时间:最近使用
    public static final int MODE_CUSTOM = 2; // 自定义:固定在前
    public static final int MODE_DEFAULT = 3;// 默认:原始顺序
    public static final String[] LABELS = {"常用", "时间", "自定义", "默认"};

    public static final class Stat {
        public int count;
        public long last;
        public long pin; // >0 已固定,值=固定时刻
    }

    public static int clampMode(int mode) {
        return mode < 0 || mode >= LABELS.length ? MODE_COMMON : mode;
    }

    /** 点选上屏记录一次使用。 */
    public static void recordUse(Map<String, Stat> stats, String item, long now) {
        if (item == null || item.isEmpty()) return;
        Stat s = stats.get(item);
        if (s == null) {
            s = new Stat();
            stats.put(item, s);
        }
        s.count++;
        s.last = now;
    }

    /** 长按固定/取消固定,返回切换后是否已固定。 */
    public static boolean togglePin(Map<String, Stat> stats, String item, long now) {
        Stat s = stats.get(item);
        if (s == null) {
            s = new Stat();
            stats.put(item, s);
        }
        s.pin = s.pin > 0 ? 0 : Math.max(1, now);
        return s.pin > 0;
    }

    public static boolean isPinned(Map<String, Stat> stats, String item) {
        Stat s = stats.get(item);
        return s != null && s.pin > 0;
    }

    /** 按模式排序一份副本,同分保持原始顺序(稳定)。 */
    public static List<String> sort(List<String> items, int mode,
                                    Map<String, Stat> stats) {
        List<String> out = new ArrayList<>(items);
        int m = clampMode(mode);
        if (m == MODE_DEFAULT || stats == null || stats.isEmpty()) return out;
        // 带原始下标做稳定次序,同分不乱跳
        Map<String, Integer> idx = new LinkedHashMap<>();
        for (int i = 0; i < items.size(); i++) idx.putIfAbsent(items.get(i), i);
        out.sort((a, b) -> {
            Stat sa = stats.get(a);
            Stat sb = stats.get(b);
            int cmp;
            if (m == MODE_COMMON) {
                cmp = Integer.compare(sb == null ? 0 : sb.count,
                        sa == null ? 0 : sa.count);
                if (cmp == 0) cmp = Long.compare(sb == null ? 0 : sb.last,
                        sa == null ? 0 : sa.last);
            } else if (m == MODE_TIME) {
                cmp = Long.compare(sb == null ? 0 : sb.last,
                        sa == null ? 0 : sa.last);
                if (cmp == 0) cmp = Integer.compare(sb == null ? 0 : sb.count,
                        sa == null ? 0 : sa.count);
            } else { // 自定义:固定在前,后固定的更靠前;未固定默认序
                long pa = sa == null ? 0 : sa.pin;
                long pb = sb == null ? 0 : sb.pin;
                cmp = Long.compare(pb, pa);
            }
            if (cmp != 0) return cmp;
            return Integer.compare(idx.getOrDefault(a, 0),
                    idx.getOrDefault(b, 0));
        });
        return out;
    }

    /** 多设备/备份合并:次数取大、最近/固定取新,不互相覆盖。 */
    public static Map<String, Stat> merge(Map<String, Stat> a,
                                          Map<String, Stat> b) {
        Map<String, Stat> out = new LinkedHashMap<>();
        for (Map<String, Stat> m : new Map[]{a, b}) {
            if (m == null) continue;
            for (Map.Entry<String, Stat> e : m.entrySet()) {
                Stat s = out.get(e.getKey());
                if (s == null) {
                    s = new Stat();
                    out.put(e.getKey(), s);
                }
                s.count = Math.max(s.count, e.getValue().count);
                s.last = Math.max(s.last, e.getValue().last);
                s.pin = Math.max(s.pin, e.getValue().pin);
            }
        }
        return out;
    }

    public static String format(Map<String, Stat> stats) {
        Map<String, Object> root = new LinkedHashMap<>();
        for (Map.Entry<String, Stat> e : stats.entrySet()) {
            Stat s = e.getValue();
            if (s.count <= 0 && s.pin <= 0) continue;
            List<Object> v = new ArrayList<>();
            v.add(s.count);
            v.add(s.last);
            v.add(s.pin);
            root.put(e.getKey(), v);
        }
        return Json.stringify(root);
    }

    public static Map<String, Stat> parse(String json) {
        Map<String, Stat> out = new LinkedHashMap<>();
        try {
            Object root = Json.parse(json == null ? "" : json);
            if (!(root instanceof Map)) return out;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) root).entrySet()) {
                if (!(e.getKey() instanceof String)
                        || !(e.getValue() instanceof List)) continue;
                List<?> v = (List<?>) e.getValue();
                Stat s = new Stat();
                if (v.size() > 0 && v.get(0) instanceof Number) {
                    s.count = ((Number) v.get(0)).intValue();
                }
                if (v.size() > 1 && v.get(1) instanceof Number) {
                    s.last = ((Number) v.get(1)).longValue();
                }
                if (v.size() > 2 && v.get(2) instanceof Number) {
                    s.pin = ((Number) v.get(2)).longValue();
                }
                if (s.count > 0 || s.pin > 0) out.put((String) e.getKey(), s);
            }
        } catch (Exception ignored) {}
        return out;
    }
}
