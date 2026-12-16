package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 极小 JSON 读写,只够同步文件用;不引第三方库。解析结果:Map/List/String/Double/Boolean/null。 */
public final class Json {
    private Json() {}

    public static String stringify(Object v) {
        StringBuilder sb = new StringBuilder();
        write(v, sb);
        return sb.toString();
    }

    private static void write(Object v, StringBuilder sb) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            sb.append('"');
            for (char c : ((String) v).toCharArray()) {
                switch (c) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default:
                        if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                        else sb.append(c);
                }
            }
            sb.append('"');
        } else if (v instanceof Number || v instanceof Boolean) {
            sb.append(v.toString());
        } else if (v instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                write(String.valueOf(e.getKey()), sb);
                sb.append(':');
                write(e.getValue(), sb);
            }
            sb.append('}');
        } else if (v instanceof List) {
            sb.append('[');
            boolean first = true;
            for (Object o : (List<?>) v) {
                if (!first) sb.append(',');
                first = false;
                write(o, sb);
            }
            sb.append(']');
        } else {
            write(String.valueOf(v), sb);
        }
    }

    public static Object parse(String s) {
        int[] pos = {0};
        Object v = readValue(s, pos);
        skipWs(s, pos);
        return v;
    }

    private static void skipWs(String s, int[] pos) {
        while (pos[0] < s.length() && Character.isWhitespace(s.charAt(pos[0]))) pos[0]++;
    }

    private static Object readValue(String s, int[] pos) {
        skipWs(s, pos);
        if (pos[0] >= s.length()) throw new IllegalArgumentException("JSON 提前结束");
        char c = s.charAt(pos[0]);
        switch (c) {
            case '{': {
                pos[0]++;
                Map<String, Object> m = new LinkedHashMap<>();
                skipWs(s, pos);
                if (pos[0] < s.length() && s.charAt(pos[0]) == '}') { pos[0]++; return m; }
                while (true) {
                    String k = (String) readValue(s, pos);
                    skipWs(s, pos);
                    expect(s, pos, ':');
                    m.put(k, readValue(s, pos));
                    skipWs(s, pos);
                    if (pos[0] < s.length() && s.charAt(pos[0]) == ',') { pos[0]++; continue; }
                    expect(s, pos, '}');
                    return m;
                }
            }
            case '[': {
                pos[0]++;
                List<Object> l = new ArrayList<>();
                skipWs(s, pos);
                if (pos[0] < s.length() && s.charAt(pos[0]) == ']') { pos[0]++; return l; }
                while (true) {
                    l.add(readValue(s, pos));
                    skipWs(s, pos);
                    if (pos[0] < s.length() && s.charAt(pos[0]) == ',') { pos[0]++; continue; }
                    expect(s, pos, ']');
                    return l;
                }
            }
            case '"': {
                pos[0]++;
                StringBuilder sb = new StringBuilder();
                while (pos[0] < s.length()) {
                    char ch = s.charAt(pos[0]++);
                    if (ch == '"') return sb.toString();
                    if (ch == '\\' && pos[0] < s.length()) {
                        char e = s.charAt(pos[0]++);
                        switch (e) {
                            case 'n': sb.append('\n'); break;
                            case 'r': sb.append('\r'); break;
                            case 't': sb.append('\t'); break;
                            case 'b': sb.append('\b'); break;
                            case 'f': sb.append('\f'); break;
                            case 'u':
                                sb.append((char) Integer.parseInt(
                                        s.substring(pos[0], pos[0] + 4), 16));
                                pos[0] += 4;
                                break;
                            default: sb.append(e);
                        }
                    } else {
                        sb.append(ch);
                    }
                }
                throw new IllegalArgumentException("JSON 字符串未闭合");
            }
            case 't': expectWord(s, pos, "true"); return Boolean.TRUE;
            case 'f': expectWord(s, pos, "false"); return Boolean.FALSE;
            case 'n': expectWord(s, pos, "null"); return null;
            default: {
                int start = pos[0];
                while (pos[0] < s.length() && "-+0123456789.eE".indexOf(s.charAt(pos[0])) >= 0) pos[0]++;
                return Double.parseDouble(s.substring(start, pos[0]));
            }
        }
    }

    private static void expect(String s, int[] pos, char c) {
        skipWs(s, pos);
        if (pos[0] >= s.length() || s.charAt(pos[0]) != c) {
            throw new IllegalArgumentException("JSON 期望 " + c + " @" + pos[0]);
        }
        pos[0]++;
    }

    private static void expectWord(String s, int[] pos, String w) {
        if (!s.startsWith(w, pos[0])) throw new IllegalArgumentException("JSON 期望 " + w);
        pos[0] += w.length();
    }
}
