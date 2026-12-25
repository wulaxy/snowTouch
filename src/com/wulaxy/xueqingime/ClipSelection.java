package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.List;

/**
 * 剪贴板多选批量删除的纯逻辑规则(自测直接跑)。
 * 逐条沿用单条删除语义:
 * - local=true 且 cloud=true:只删本地副本,云端保留,不写墓碑、不推同步;
 * - cloud=true 且 local=false(纯云端):写墓碑并删云端副本;
 * - local=true 且 cloud=false(纯本地):直接删,不写墓碑。
 * 确认文案一次写清总条数、含云端条数及各分支后果。
 */
public final class ClipSelection {
    public static final class Target {
        public final String key;
        public final boolean text;
        public final boolean local;
        public final boolean cloud;

        public Target(String key, boolean text, boolean local, boolean cloud) {
            this.key = key == null ? "" : key;
            this.text = text;
            this.local = local;
            this.cloud = cloud;
        }
    }

    public static final class Plan {
        /** 本地+云端:只删本地副本。 */
        public final List<Target> removeLocalOnly = new ArrayList<>();
        /** 纯云端:写墓碑并删云端副本。 */
        public final List<Target> deleteCloud = new ArrayList<>();
        /** 纯本地:直接删。 */
        public final List<Target> deleteLocal = new ArrayList<>();

        public int total() {
            return removeLocalOnly.size() + deleteCloud.size()
                    + deleteLocal.size();
        }

        /** 选中条目里带云端副本的条数(含本地+云端与纯云端)。 */
        public int cloudCount() {
            return removeLocalOnly.size() + deleteCloud.size();
        }

        /** 需要写墓碑的条数(只有纯云端删除才写)。 */
        public int tombstoneCount() {
            return deleteCloud.size();
        }
    }

    private ClipSelection() {}

    public static boolean canDelete(int selectedCount) {
        return selectedCount > 0;
    }

    public static Plan plan(List<Target> targets) {
        Plan p = new Plan();
        if (targets == null) return p;
        for (Target t : targets) {
            if (t == null) continue;
            if (t.local && t.cloud) p.removeLocalOnly.add(t);
            else if (t.cloud) p.deleteCloud.add(t);
            else if (t.local) p.deleteLocal.add(t);
        }
        return p;
    }

    public static String confirmTitle(Plan p) {
        int n = p == null ? 0 : p.total();
        return "删除已选 " + n + " 条?";
    }

    public static String confirmMessage(Plan p) {
        if (p == null || p.total() == 0) return "没有选中条目。";
        StringBuilder sb = new StringBuilder();
        sb.append("将删除 ").append(p.total()).append(" 条(含云端 ")
                .append(p.cloudCount()).append(" 条)。");
        if (!p.removeLocalOnly.isEmpty()) {
            sb.append("\n· ").append(p.removeLocalOnly.size())
                    .append(" 条本地+云端:只删本地副本,云端保留,不写墓碑、不推同步。");
        }
        if (!p.deleteCloud.isEmpty()) {
            sb.append("\n· ").append(p.deleteCloud.size())
                    .append(" 条纯云端:写墓碑并移出云端,其他设备同步后云端副本消失。");
        }
        if (!p.deleteLocal.isEmpty()) {
            sb.append("\n· ").append(p.deleteLocal.size())
                    .append(" 条纯本地:直接删除,不写墓碑。");
        }
        return sb.toString();
    }

    public static String resultMessage(Plan p) {
        if (p == null || p.total() == 0) return "未删除任何条目";
        return "已删除 " + p.total() + " 条(含云端 " + p.cloudCount()
                + " 条:移出云端 " + p.deleteCloud.size()
                + " 条,仅删本地副本 " + p.removeLocalOnly.size()
                + " 条,纯本地 " + p.deleteLocal.size() + " 条)";
    }
}
