package com.wulaxy.xueqingime;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 简繁转换,数据来自 OpenCC(Apache-2.0,https://github.com/BYVoid/OpenCC),
 * 资产 assets/opencc.txt 由 tools/gen_opencc.py 生成。最长匹配,词组优先于单字。
 */
public final class S2T {
    private final Map<String, String> s2t = new HashMap<>();
    private final Map<String, String> t2s = new HashMap<>();
    private int maxLenS2t = 1;
    private int maxLenT2s = 1;

    public S2T(InputStream in) throws Exception {
        Map<String, String> cur = null;
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.equals("#S2T")) { cur = s2t; continue; }
                if (line.equals("#T2S")) { cur = t2s; continue; }
                if (cur == null || line.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String k = line.substring(0, tab);
                String v = line.substring(tab + 1);
                cur.put(k, v);
                if (cur == s2t) maxLenS2t = Math.max(maxLenS2t, k.length());
                else maxLenT2s = Math.max(maxLenT2s, k.length());
            }
        }
    }

    public int size() {
        return s2t.size() + t2s.size();
    }

    /** toTraditional=true 简->繁,false 繁->简。 */
    public String convert(String text, boolean toTraditional) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        Map<String, String> map = toTraditional ? s2t : t2s;
        int maxLen = toTraditional ? maxLenS2t : maxLenT2s;
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            String hit = null;
            int hitLen = 0;
            int limit = Math.min(maxLen, text.length() - i);
            for (int len = limit; len >= 1; len--) {
                String v = map.get(text.substring(i, i + len));
                if (v != null) {
                    hit = v;
                    hitLen = len;
                    break;
                }
            }
            if (hit != null) {
                out.append(hit);
                i += hitLen;
            } else {
                out.append(text.charAt(i));
                i++;
            }
        }
        return out.toString();
    }

    public String toTraditional(String text) {
        return convert(text, true);
    }

    public String toSimplified(String text) {
        return convert(text, false);
    }
}
