package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 坚果云/WebDAV 多账号纯逻辑:命名账号(名称/地址/账号/应用密码)、
 * 序列化、旧单账号迁移、当前项解析与删除当前回落。不碰 Android API,
 * 桌面自测可跑;密码只随账号存取,不写日志。
 */
public final class WebDavAccounts {
    private WebDavAccounts() {}

    /** 一套坚果云/WebDAV 账号配置。 */
    public static final class Account {
        public String id;
        public String name;
        public String base;
        public String user;
        public String pass;

        public Account(String id, String name, String base, String user,
                       String pass) {
            this.id = trim(id);
            this.name = trim(name);
            this.base = trim(base).isEmpty()
                    ? WebDavClient.DEFAULT_BASE : trim(base);
            this.user = trim(user);
            this.pass = pass == null ? "" : pass;
        }

        public Account copy() {
            return new Account(id, name, base, user, pass);
        }
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    public static List<Account> migrateLegacy(String base, String user,
                                              String pass) {
        String b = trim(base);
        String name = b.isEmpty() || b.contains("jianguoyun")
                ? "坚果云" : "WebDAV1";
        List<Account> out = new ArrayList<>();
        out.add(new Account("dav1", name,
                b.isEmpty() ? WebDavClient.DEFAULT_BASE : b,
                trim(user), pass == null ? "" : pass));
        return out;
    }

    public static List<Account> copyAccounts(List<Account> accounts) {
        List<Account> out = new ArrayList<>();
        if (accounts != null) {
            for (Account a : accounts) if (a != null) out.add(a.copy());
        }
        return out;
    }

    public static List<Object> toObject(List<Account> accounts) {
        List<Object> out = new ArrayList<>();
        if (accounts == null) return out;
        for (int i = 0; i < accounts.size(); i++) {
            Account a = accounts.get(i);
            if (a == null) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.id.isEmpty() ? "dav" + (i + 1) : a.id);
            m.put("name", a.name.isEmpty() ? "账号" + (i + 1) : a.name);
            m.put("base", a.base);
            m.put("user", a.user);
            m.put("pass", a.pass);
            out.add(m);
        }
        return out;
    }

    public static String toJson(List<Account> accounts) {
        return Json.stringify(toObject(accounts));
    }

    @SuppressWarnings("unchecked")
    public static List<Account> fromObject(Object parsed) {
        List<Account> out = new ArrayList<>();
        if (!(parsed instanceof List)) return out;
        List<?> raw = (List<?>) parsed;
        Set<String> explicit = new HashSet<>();
        for (Object item : raw) {
            if (!(item instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) item;
            String id = str(m.get("id"));
            if (!id.isEmpty()) explicit.add(id);
        }
        Set<String> used = new HashSet<>();
        int seq = 1;
        for (int i = 0; i < raw.size(); i++) {
            Object item = raw.get(i);
            if (!(item instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) item;
            String id = str(m.get("id"));
            if (id.isEmpty() || used.contains(id)) {
                id = "dav" + seq;
                while (used.contains(id) || explicit.contains(id)) {
                    seq++;
                    id = "dav" + seq;
                }
            }
            used.add(id);
            seq++;
            String name = str(m.get("name"));
            out.add(new Account(id,
                    name.isEmpty() ? "账号" + (i + 1) : name,
                    str(m.get("base")), str(m.get("user")),
                    m.get("pass") instanceof String
                            ? (String) m.get("pass") : ""));
        }
        return out;
    }

    public static List<Account> fromJson(String json) {
        if (json == null || json.trim().isEmpty()) return new ArrayList<>();
        try {
            return fromObject(Json.parse(json));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static String str(Object o) {
        return o instanceof String ? trim((String) o) : "";
    }

    public static String nextId(List<Account> accounts) {
        int max = 0;
        Set<String> used = new HashSet<>();
        if (accounts != null) {
            for (Account a : accounts) {
                if (a == null) continue;
                used.add(a.id);
                if (a.id.startsWith("dav")) {
                    try {
                        max = Math.max(max,
                                Integer.parseInt(a.id.substring(3)));
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        int n = max + 1;
        while (used.contains("dav" + n)) n++;
        return "dav" + n;
    }

    public static int currentIndex(List<Account> accounts, String currentId) {
        if (accounts == null || accounts.isEmpty()) return -1;
        String want = trim(currentId);
        if (!want.isEmpty()) {
            for (int i = 0; i < accounts.size(); i++) {
                Account a = accounts.get(i);
                if (a != null && want.equals(a.id)) return i;
            }
        }
        return 0;
    }

    public static String currentId(List<Account> accounts, String currentId) {
        int idx = currentIndex(accounts, currentId);
        if (idx < 0) return "";
        Account a = accounts.get(idx);
        return a == null ? "" : a.id;
    }

    public static Account current(List<Account> accounts, String currentId) {
        int idx = currentIndex(accounts, currentId);
        return idx < 0 ? null : accounts.get(idx);
    }

    public static boolean configured(Account a) {
        return a != null && !trim(a.user).isEmpty() && !a.pass.isEmpty();
    }

    public static String displayName(Account a, int index) {
        if (a != null && !trim(a.name).isEmpty()) return trim(a.name);
        return "账号" + (index + 1);
    }

    public static List<Account> removeAt(List<Account> accounts, int index) {
        List<Account> out = copyAccounts(accounts);
        if (index < 0 || index >= out.size()) return out;
        out.remove(index);
        return out;
    }

    /** 删除 index 后新的当前账号 id:删当前回落第一项,删前面项跟随后移。 */
    public static String currentAfterDelete(List<Account> accounts,
                                            String currentId, int index) {
        List<Account> list = accounts == null
                ? new ArrayList<>() : accounts;
        if (list.isEmpty() || index < 0 || index >= list.size()) {
            return currentId(list, currentId);
        }
        int cur = currentIndex(list, currentId);
        List<Account> left = removeAt(list, index);
        if (left.isEmpty()) return "";
        if (cur == index) return left.get(0).id;
        if (index < cur) {
            return left.get(Math.max(0, cur - 1)).id;
        }
        return left.get(Math.min(cur, left.size() - 1)).id;
    }
}
