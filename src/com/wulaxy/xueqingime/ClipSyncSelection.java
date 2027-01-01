package com.wulaxy.xueqingime;

import java.util.ArrayList;
import java.util.List;

/**
 * 剪贴板多选手动同步所选的纯逻辑(自测直接跑)。
 * 沿用现有 local/cloud 双标志与全部手动语义:
 * - 上传所选只标记勾选的 local=true、cloud=false 且非超 5MB 图片的条目,
 *   已在云端/图片超过 5MB 跳过并写明原因;未勾选条目不动;
 * - 移出所选云端只处理勾选的 cloud=true 条目(写待同步墓碑、cloud 置 false),
 *   不在云端的跳过并写明原因;
 * - 只改本地待同步标记与墓碑,是否访问坚果云由 ImeService 显式手动同步决定,
 *   没有任何自动触发。
 */
public final class ClipSyncSelection {
    public static final String UNCONFIGURED_NOTE =
            "还没填坚果云账号,已记待上传,填账号后手动同步";

    public static final class Target {
        public final String key;
        public final boolean text;
        public final boolean local;
        public final boolean cloud;
        public final boolean image;
        public final long bytes;

        public Target(String key, boolean text, boolean local, boolean cloud,
                      boolean image, long bytes) {
            this.key = key == null ? "" : key;
            this.text = text;
            this.local = local;
            this.cloud = cloud;
            this.image = image;
            this.bytes = bytes;
        }

        public boolean imageTooBig() {
            return image && bytes > ClipboardData.IMAGE_CLOUD_MAX_BYTES;
        }
    }

    public static final class Plan {
        /** 可上传:本地未上云且非超 5MB 图片。 */
        public final List<Target> upload = new ArrayList<>();
        /** 上传跳过:已在云端。 */
        public final List<Target> alreadyCloud = new ArrayList<>();
        /** 上传跳过:图片超过 5MB。 */
        public final List<Target> tooBigImage = new ArrayList<>();
        /** 可移出云端:当前 cloud=true。 */
        public final List<Target> removeCloud = new ArrayList<>();
        /** 移出跳过:不在云端。 */
        public final List<Target> notCloud = new ArrayList<>();
        private int total;

        public int total() {
            return total;
        }

        public int uploadCount() {
            return upload.size();
        }

        public int skipUploadCount() {
            return alreadyCloud.size() + tooBigImage.size();
        }

        public int removeCount() {
            return removeCloud.size();
        }

        public int skipRemoveCount() {
            return notCloud.size();
        }
    }

    private ClipSyncSelection() {}

    public static Plan plan(List<Target> targets) {
        Plan p = new Plan();
        if (targets == null) return p;
        for (Target t : targets) {
            if (t == null) continue;
            p.total++;
            if (t.cloud) {
                p.removeCloud.add(t);
                p.alreadyCloud.add(t);
            } else {
                p.notCloud.add(t);
                if (t.imageTooBig()) {
                    p.tooBigImage.add(t);
                } else if (t.local) {
                    p.upload.add(t);
                }
            }
        }
        return p;
    }

    public static boolean canUpload(Plan p) {
        return p != null && !p.upload.isEmpty();
    }

    public static boolean canRemove(Plan p) {
        return p != null && !p.removeCloud.isEmpty();
    }

    public static String title(Plan p) {
        int n = p == null ? 0 : p.total();
        return "同步所选 " + n + " 条";
    }

    /** 确认浮层说明:已选几条、可上传/可移出与各项跳过原因。 */
    public static String summaryMessage(Plan p) {
        if (p == null || p.total() == 0) return "没有选中条目。";
        StringBuilder sb = new StringBuilder();
        sb.append("已选 ").append(p.total()).append(" 条:可上传 ")
                .append(p.upload.size()).append(" 条");
        String upSkip = uploadSkipNote(p);
        if (!upSkip.isEmpty()) sb.append(",跳过上传(").append(upSkip).append(")");
        sb.append(";可移出云端 ").append(p.removeCloud.size()).append(" 条");
        if (!p.notCloud.isEmpty()) {
            sb.append(",跳过不在云端 ").append(p.notCloud.size()).append(" 条");
        }
        sb.append("。只处理勾选条目,未勾选条目状态不变;远端仍按整份")
                .append(" clipboard.json 合并推送。");
        return sb.toString();
    }

    public static String uploadActionLabel(Plan p) {
        if (p == null || p.upload.isEmpty()) {
            return "上传所选到云端(无可上传条目)";
        }
        return "上传所选到云端 (" + p.upload.size() + " 条)";
    }

    public static String removeActionLabel(Plan p) {
        if (p == null || p.removeCloud.isEmpty()) {
            return "移出所选云端(无云端条目)";
        }
        return "移出所选云端 (" + p.removeCloud.size() + " 条)";
    }

    static String uploadSkipNote(Plan p) {
        List<String> parts = new ArrayList<>();
        if (!p.alreadyCloud.isEmpty()) {
            parts.add("已在云端 " + p.alreadyCloud.size() + " 条");
        }
        if (!p.tooBigImage.isEmpty()) {
            parts.add("图片超过 5MB " + p.tooBigImage.size() + " 条");
        }
        return String.join("、", parts);
    }

    /** 上传所选开始/无可用项时的明确反馈。 */
    public static String uploadStartMessage(Plan p) {
        if (p == null || p.total() == 0) return "没有选中条目。";
        String skip = uploadSkipNote(p);
        if (p.upload.isEmpty()) {
            String why = skip.isEmpty() ? "所选没有可上传条目"
                    : "所选没有可上传条目(" + skip + ")";
            return "未上传任何条目:" + why;
        }
        String msg = "已标记上传到云端 " + p.upload.size()
                + " 条(本地保留)";
        if (!skip.isEmpty()) msg += ",跳过 " + skip;
        return msg;
    }

    /** 上传所选最终反馈:标记结果 + 跳过原因 + 手动同步结果(成功/失败/跳过)。 */
    public static String uploadResultMessage(Plan p, String syncMessage) {
        String base = uploadStartMessage(p);
        if (!canUpload(p)) return base;
        String sync = syncMessage == null ? "" : syncMessage.trim();
        if (sync.isEmpty()) return base;
        return base + ";" + sync;
    }

    /** 移出所选云端反馈:移出条数、跳过条数、待手动同步/未配置说明。 */
    public static String removeResultMessage(Plan p, boolean configured) {
        if (p == null || p.total() == 0) return "没有选中条目。";
        if (p.removeCloud.isEmpty()) {
            String skip = p.notCloud.isEmpty() ? ""
                    : "(跳过不在云端 " + p.notCloud.size() + " 条)";
            return "未移出任何云端条目:所选都不在云端" + skip;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("已移出云端 ").append(p.removeCloud.size())
                .append(" 条,只留本地并写墓碑");
        if (!p.notCloud.isEmpty()) {
            sb.append(",跳过不在云端 ").append(p.notCloud.size()).append(" 条");
        }
        if (configured) {
            sb.append(",等下次手动同步推送删除");
        } else {
            sb.append(",还没填坚果云账号,填账号后手动同步推送删除");
        }
        return sb.toString();
    }
}
