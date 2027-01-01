package com.wulaxy.xueqingime;

import java.util.Locale;

/**
 * 双拼解析(纯逻辑,不联网、不依赖资产):把双拼按键串按两键一音节
 * 转成引擎用的全拼串,并保留每段「全拼字符数 -> 原始按键数」的边界,
 * 供选词吃掉 consumed 段、退格删剩余键时换算。
 *
 * 支持小鹤、自然码、微软三套方案;全拼(NONE)原样透传。
 * 方案键位按各家标准表:
 * - 小鹤:zh=v ch=i sh=u,iu=q ei=w uan=r ue/ve=t un=y uo/o=o ie=p
 *   ong/iong=s ai=d en=f eng=g ing/uai=k iang/uang=l ang=h ian=m an=j
 *   ou=z ia/ua=x iao=n ao=c ui=v in=b;
 * - 自然码:声母同小鹤,韵母 iu=q ia/ua=w uan=r ue/ve=t ing/uai=y un=p
 *   ong/iong=s iang/uang=d en=f eng=g ang=h an=j ao=k ai=l ei=z
 *   ie=x iao=c ui=v ou=b in=n ian=m;
 * - 微软:声母同小鹤,韵母 iu=q ia/ua=w uan/er=r ue/ve=t uai/ü=y un=p
 *   ong/iong=s iang/uang=d en=f eng=g ang=h an=j ao=k ai=l ei=z
 *   ie=x iao=c ui=v ou=b in=n ian=m ing=;。
 * 零声母:小鹤/自然码用首字母作声母位(aa/ad/aj...,er 特例);
 * 微软用 o 作声母位(oa/ol/oj...,or=er)。
 * 不完整末键按首字母/零声母首字母保留,不吞键。
 */
public final class Shuangpin {
    public enum Scheme {
        NONE("none", "全拼"),
        XIAOHE("xiaohe", "小鹤双拼"),
        ZIRANMA("ziranma", "自然码"),
        MICROSOFT("microsoft", "微软双拼");

        public final String key;
        public final String label;

        Scheme(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    private Shuangpin() {}

    public static Scheme fromKey(String key) {
        if (key != null) {
            String k = key.trim().toLowerCase(Locale.ROOT);
            for (Scheme s : Scheme.values()) {
                if (s.key.equals(k)) return s;
            }
        }
        return Scheme.NONE;
    }

    public static String keyOf(Scheme scheme) {
        return scheme == null ? Scheme.NONE.key : scheme.key;
    }

    public static String label(Scheme scheme) {
        return scheme == null ? Scheme.NONE.label : scheme.label;
    }

    /** 转换结果:全拼串 + 分段边界。 */
    public static final class Converted {
        public final String pinyin;
        public final int rawLength;
        private final int[] rawEnds;
        private final int[] pinyinEnds;

        Converted(String pinyin, int rawLength, int[] rawEnds, int[] pinyinEnds) {
            this.pinyin = pinyin;
            this.rawLength = rawLength;
            this.rawEnds = rawEnds;
            this.pinyinEnds = pinyinEnds;
        }

        /**
         * 引擎候选吃掉的 consumed 个全拼字符,对应应删掉多少个原始按键。
         * 候选边界落在某个音节中间时向上取整到该音节末尾,避免留下半截键。
         */
        public int rawConsumed(int pinyinConsumed) {
            if (pinyinConsumed <= 0 || rawEnds.length == 0) return 0;
            int raw = 0;
            int prevPinyin = 0;
            for (int i = 0; i < rawEnds.length; i++) {
                if (pinyinConsumed <= prevPinyin) break;
                raw = rawEnds[i];
                prevPinyin = pinyinEnds[i];
                if (pinyinConsumed <= prevPinyin) break;
            }
            return Math.min(raw, rawLength);
        }
    }

    public static String toPinyin(String raw, Scheme scheme) {
        return convert(raw, scheme).pinyin;
    }

    public static int rawConsumed(String raw, Scheme scheme, int pinyinConsumed) {
        return convert(raw, scheme).rawConsumed(pinyinConsumed);
    }

    public static Converted convert(String raw, Scheme scheme) {
        if (raw == null) raw = "";
        Scheme s = scheme == null ? Scheme.NONE : scheme;
        String lower = raw.toLowerCase(Locale.ROOT);
        int n = lower.length();
        if (n == 0) return new Converted("", 0, new int[0], new int[0]);
        StringBuilder out = new StringBuilder(n * 2);
        int[] rawEnds = new int[n];
        int[] pinyinEnds = new int[n];
        int seg = 0;
        if (s == Scheme.NONE) {
            for (int i = 0; i < n; i++) {
                out.append(lower.charAt(i));
                rawEnds[seg] = i + 1;
                pinyinEnds[seg] = out.length();
                seg++;
            }
            return new Converted(out.toString(), n, rawEnds, pinyinEnds);
        }
        int i = 0;
        while (i < n) {
            if (i + 1 < n) {
                String py = decodePair(s, lower.charAt(i), lower.charAt(i + 1));
                if (py == null) py = lower.substring(i, i + 2);
                out.append(py);
                rawEnds[seg] = i + 2;
                pinyinEnds[seg] = out.length();
                seg++;
                i += 2;
            } else {
                out.append(trailingPinyin(lower.charAt(i)));
                rawEnds[seg] = i + 1;
                pinyinEnds[seg] = out.length();
                seg++;
                i++;
            }
        }
        if (seg != rawEnds.length) {
            int[] r = new int[seg];
            int[] p = new int[seg];
            System.arraycopy(rawEnds, 0, r, 0, seg);
            System.arraycopy(pinyinEnds, 0, p, 0, seg);
            rawEnds = r;
            pinyinEnds = p;
        }
        return new Converted(out.toString(), n, rawEnds, pinyinEnds);
    }

    private static String trailingPinyin(char c) {
        if (c == 'v') return "zh";
        if (c == 'i') return "ch";
        if (c == 'u') return "sh";
        return String.valueOf(c);
    }

    /** 两键一音节:返回全拼音节;无法解析返回 null(调用方保留原键)。 */
    static String decodePair(Scheme scheme, char k1, char k2) {
        if (scheme == Scheme.NONE) return "" + k1 + k2;
        if (k1 == 'a' || k1 == 'e' || k1 == 'o') {
            return zeroInitial(scheme, k1, k2);
        }
        if (scheme == Scheme.MICROSOFT && k1 == 'o') {
            return zeroInitial(scheme, k1, k2);
        }
        String initial = decodeInitial(k1);
        if (initial == null) return null;
        String fin = decodeFinal(scheme, initial, k2);
        if (fin == null) return null;
        return initial + fin;
    }

    private static String decodeInitial(char k) {
        if (k == 'v') return "zh";
        if (k == 'i') return "ch";
        if (k == 'u') return "sh";
        if ("bpmfdtnlgkhjqxrzcsyw".indexOf(k) >= 0) {
            return String.valueOf(k);
        }
        return null;
    }

    private static String zeroInitial(Scheme scheme, char k1, char k2) {
        if (scheme == Scheme.MICROSOFT) {
            if (k1 != 'o') return null;
            switch (k2) {
                case 'a': return "a";
                case 'e': return "e";
                case 'o': return "o";
                case 'l': return "ai";
                case 'z': return "ei";
                case 'k': return "ao";
                case 'b': return "ou";
                case 'j': return "an";
                case 'f': return "en";
                case 'h': return "ang";
                case 'g': return "eng";
                case 'r': return "er";
                default: return null;
            }
        }
        boolean zrm = scheme == Scheme.ZIRANMA;
        if (k1 == 'a') {
            switch (k2) {
                case 'a': return "a";
                case 'j': return "an";
                case 'h': return "ang";
                case 'd': return zrm ? null : "ai";
                case 'l': return zrm ? "ai" : null;
                case 'c': return zrm ? null : "ao";
                case 'k': return zrm ? "ao" : null;
                default: return null;
            }
        }
        if (k1 == 'e') {
            switch (k2) {
                case 'e': return "e";
                case 'f': return "en";
                case 'g': return "eng";
                case 'r': return "er";
                case 'w': return zrm ? null : "ei";
                case 'z': return zrm ? "ei" : null;
                default: return null;
            }
        }
        if (k1 == 'o') {
            switch (k2) {
                case 'o': return "o";
                case 'z': return zrm ? null : "ou";
                case 'b': return zrm ? "ou" : null;
                default: return null;
            }
        }
        return null;
    }

    private static boolean backAlveolar(String initial) {
        return (initial.length() == 1 && "gkh".indexOf(initial.charAt(0)) >= 0)
                || "zh".equals(initial) || "ch".equals(initial)
                || "sh".equals(initial);
    }

    private static boolean jqxy(String initial) {
        return "j".equals(initial) || "q".equals(initial)
                || "x".equals(initial) || "y".equals(initial);
    }

    private static boolean jqxnl(String initial) {
        return "j".equals(initial) || "q".equals(initial)
                || "x".equals(initial) || "n".equals(initial)
                || "l".equals(initial);
    }

    private static boolean jqx(String initial) {
        return "j".equals(initial) || "q".equals(initial)
                || "x".equals(initial);
    }

    private static boolean ln(String initial) {
        return "l".equals(initial) || "n".equals(initial);
    }

    private static boolean oOnly(String initial) {
        return "b".equals(initial) || "p".equals(initial)
                || "m".equals(initial) || "f".equals(initial)
                || "w".equals(initial) || "y".equals(initial)
                || "l".equals(initial);
    }

    private static String decodeFinal(Scheme scheme, String initial, char k) {
        switch (scheme) {
            case XIAOHE: return xiaoheFinal(initial, k);
            case ZIRANMA: return ziranmaFinal(initial, k);
            case MICROSOFT: return microsoftFinal(initial, k);
            default: return null;
        }
    }

    private static String xiaoheFinal(String initial, char k) {
        switch (k) {
            case 'a': return "a";
            case 'o': return oOnly(initial) ? "o" : "uo";
            case 'e': return "e";
            case 'i': return "i";
            case 'u': return "u";
            case 'v':
                if (ln(initial)) return "v";
                if (jqxy(initial)) return "u";
                return "ui";
            case 'b': return "in";
            case 'c': return "ao";
            case 'd': return "ai";
            case 'f': return "en";
            case 'g': return "eng";
            case 'h': return "ang";
            case 'j': return "an";
            case 'k': return backAlveolar(initial) ? "uai" : "ing";
            case 'l': return jqxnl(initial) ? "iang" : "uang";
            case 'm': return "ian";
            case 'n': return "iao";
            case 'p': return "ie";
            case 'q': return "iu";
            case 'r': return "uan";
            case 's': return jqx(initial) ? "iong" : "ong";
            case 't': return ln(initial) ? "ve" : "ue";
            case 'w': return "ei";
            case 'x': return backAlveolar(initial) ? "ua" : "ia";
            case 'y': return "un";
            case 'z': return "ou";
            default: return null;
        }
    }

    private static String ziranmaFinal(String initial, char k) {
        switch (k) {
            case 'a': return "a";
            case 'o': return oOnly(initial) ? "o" : "uo";
            case 'e': return "e";
            case 'i': return "i";
            case 'u': return "u";
            case 'v':
                if (ln(initial)) return "v";
                if (jqxy(initial)) return "u";
                return "ui";
            case 'b': return "ou";
            case 'c': return "iao";
            case 'd': return jqxnl(initial) ? "iang" : "uang";
            case 'f': return "en";
            case 'g': return "eng";
            case 'h': return "ang";
            case 'j': return "an";
            case 'k': return "ao";
            case 'l': return "ai";
            case 'm': return "ian";
            case 'n': return "in";
            case 'p': return "un";
            case 'q': return "iu";
            case 'r': return "uan";
            case 's': return jqx(initial) ? "iong" : "ong";
            case 't': return ln(initial) ? "ve" : "ue";
            case 'w': return backAlveolar(initial) ? "ua" : "ia";
            case 'x': return "ie";
            case 'y': return backAlveolar(initial) ? "uai" : "ing";
            case 'z': return "ei";
            default: return null;
        }
    }

    private static String microsoftFinal(String initial, char k) {
        switch (k) {
            case 'a': return "a";
            case 'o': return oOnly(initial) ? "o" : "uo";
            case 'e': return "e";
            case 'i': return "i";
            case 'u': return "u";
            case 'v': return "ui";
            case 'b': return "ou";
            case 'c': return "iao";
            case 'd': return jqxnl(initial) ? "iang" : "uang";
            case 'f': return "en";
            case 'g': return "eng";
            case 'h': return "ang";
            case 'j': return "an";
            case 'k': return "ao";
            case 'l': return "ai";
            case 'm': return "ian";
            case 'n': return "in";
            case 'p': return "un";
            case 'q': return "iu";
            case 'r': return "uan";
            case 's': return jqx(initial) ? "iong" : "ong";
            case 't': return ln(initial) ? "ve" : "ue";
            case 'w': return backAlveolar(initial) ? "ua" : "ia";
            case 'x': return "ie";
            case 'y':
                if (ln(initial)) return "v";
                if (jqxy(initial)) return "u";
                return "uai";
            case 'z': return "ei";
            case ';': return "ing";
            default: return null;
        }
    }
}
