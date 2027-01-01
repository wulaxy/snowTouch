package com.wulaxy.xueqingime;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 剪贴板:复制只记本地(文字+图片),不自动上传。
 * 同步规则(小宝定):只有手动「上传云端」的 cloud 条目进坚果云;
 * 自动同步开关管的是云端条目的自动拉取/推送,本地条目永远不出门。
 * 打开键盘拉一次云端合并;云端变更(上传/移出/删除)防抖推送。
 * 安卓后台读剪贴板受限,靠监听+打开键盘/面板时 captureCurrent 补读。
 */
public class SyncManager {
    public interface Listener {
        void onHistoryChanged();
    }

    private final Context ctx;
    private final ClipboardManager cm;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private boolean suppressClipEvent;
    private String lastImageUriKey; // 同一图片 URI 不重复导入刷时间
    private java.util.function.BooleanSupplier passwordGuard;

    private final ClipboardManager.OnPrimaryClipChangedListener clipListener;

    public SyncManager(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        this.clipListener = () -> {
            if (suppressClipEvent) return;
            if (!ClipPrivacy.shouldCapture(isSensitiveClip(), inPasswordField())) {
                return;
            }
            captureCurrent();
        };
    }

    /** 密码框判定由 ImeService 提供(编辑框 inputType 变体),不在这里重复实现。 */
    public void setPasswordGuard(java.util.function.BooleanSupplier guard) {
        this.passwordGuard = guard;
    }

    private boolean inPasswordField() {
        try {
            return passwordGuard != null && passwordGuard.getAsBoolean();
        } catch (Exception e) {
            return false;
        }
    }

    /** Android 13+ 剪贴板敏感标记:密码管理器/验证码等会带 EXTRA_IS_SENSITIVE。 */
    private boolean isSensitiveClip() {
        try {
            if (cm == null || !cm.hasPrimaryClip()) return false;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null) return false;
            ClipDescription desc = clip.getDescription();
            if (desc == null) return false;
            android.os.PersistableBundle extras = desc.getExtras();
            return ClipPrivacy.isSensitiveExtra(extras != null,
                    extras != null && extras.getBoolean(
                            ClipDescription.EXTRA_IS_SENSITIVE, false));
        } catch (Exception e) {
            return false;
        }
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void start() {
        if (cm != null) cm.addPrimaryClipChangedListener(clipListener);
    }

    public void stop() {
        if (cm != null) cm.removePrimaryClipChangedListener(clipListener);
        io.shutdownNow();
    }

    /**
     * 读当前系统剪贴板记进本地历史:图片优先(落私有目录),
     * 否则文字。只记本地,不推送。打开键盘/剪贴板面板时调用补读。
     */
    public void captureCurrent() {
        try {
            if (!ClipPrivacy.shouldCapture(isSensitiveClip(), inPasswordField())) {
                return;
            }
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return;
            ClipDescription desc = clip.getDescription();
            boolean hasImage = desc != null
                    && (desc.hasMimeType("image/*")
                            || desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST));
            Uri imageUri = null;
            String imageMime = null;
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri u = clip.getItemAt(i).getUri();
                if (u == null) continue;
                String type = null;
                try {
                    type = ctx.getContentResolver().getType(u);
                } catch (Exception ignored) {
                }
                if (type != null && type.startsWith("image/")) {
                    imageUri = u;
                    imageMime = type;
                    break;
                }
                if (hasImage && imageUri == null) imageUri = u;
            }
            if (imageUri != null) {
                if (imageMime == null && desc != null) {
                    for (int i = 0; i < desc.getMimeTypeCount(); i++) {
                        String m = desc.getMimeType(i);
                        if (m != null && m.startsWith("image/")
                                && !m.endsWith("/*")) {
                            imageMime = m;
                            break;
                        }
                    }
                }
                if (imageUri.toString().equals(lastImageUriKey)) return;
                lastImageUriKey = imageUri.toString();
                final Uri fu = imageUri;
                final String fm = imageMime == null ? "image/png" : imageMime;
                io.execute(() -> {
                    ClipboardData.ImageEntry img =
                            ClipImages.importFromUri(ctx, fu, fm);
                    if (img == null) return;
                    List<ClipboardData.ImageEntry> merged =
                            ClipboardData.mergeImages(Prefs.clipImages(ctx),
                                    Collections.singletonList(img));
                    // 重复复制同图:刷新时间,保留原来的云端标记
                    Prefs.saveClipImages(ctx, merged);
                    ClipImages.cleanup(ctx, Prefs.clipImages(ctx));
                    notifyChanged();
                });
                return;
            }
            lastImageUriKey = null;
            String text = currentClipText();
            if (text == null || text.trim().isEmpty()) return;
            List<ClipboardData.Entry> existing = Prefs.clipboard(ctx);
            if (!existing.isEmpty() && existing.get(0).text.equals(text)) {
                return; // 已是最新,打开键盘补读不刷时间
            }
            // 复用同一份 existing 合并,不再为合并再解析一遍整份 clip_json
            List<ClipboardData.Entry> merged = ClipboardData.merge(
                    existing,
                    Collections.singletonList(new ClipboardData.Entry(
                            text, System.currentTimeMillis(),
                            Prefs.deviceName(), false)),
                    Prefs.clipMax(ctx));
            // merge 时 cloud 取或:已上传过的同文再复制仍是云端条目
            Prefs.saveClipboard(ctx, merged);
            notifyChanged();
        } catch (Exception ignored) {
            // 后台/无焦点读不到剪贴板是常态,打开键盘时再补读
        }
    }

    public String currentClipText() {
        try {
            if (cm == null || !cm.hasPrimaryClip()) return null;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return null;
            CharSequence t = clip.getItemAt(0).coerceToText(ctx);
            return t == null ? null : t.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private void notifyChanged() {
        if (listener != null) main.post(() -> listener.onHistoryChanged());
    }

    // 0.0.77:剪贴板云端同步全部手动。原来的 syncCloudSoon/pullIfStale
    // 自动触发已删除:定时/打开键盘/复制/下载合并/失败重试都不会拉取或
    // 上传 clipboard.json 与图片。只有设置页/四宫格手动同步按钮与单条
    // 「上传到坚果云(仅此条)」调用 pull()。

    public interface Callback {
        void done(String message);
    }

    /**
     * 同步云端条目:拉远端合并(墓碑压旧副本),补下载云端图片,
     * 上传本地已选云端的图片,再推回 syncOnly JSON(本地条目不出门)。
     */
    public void pull(Callback cb) {
        if (!Prefs.webdavConfigured(ctx)) {
            if (cb != null) cb.done("还没填坚果云账号和应用密码");
            return;
        }
        io.execute(() -> {
            // 多设备同时同步:ETag 条件写冲突就重拉合并再推(最多 3 次),
            // 不互相覆盖丢条目/墓碑。服务端不给 ETag 时无条件写。
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    String msg = syncOnce();
                    main.post(() -> {
                        notifyChanged();
                        if (cb != null) cb.done(msg);
                    });
                    return;
                } catch (WebDavClient.ConflictException e) {
                    if (attempt == 2) {
                        recordFailure(e, 0);
                        if (cb != null) {
                            main.post(() -> cb.done(
                                    "同步失败:其他设备也在同步,稍后再试"));
                        }
                    }
                } catch (Exception e) {
                    int st = e instanceof WebDavClient.StatusException
                            ? ((WebDavClient.StatusException) e).status : 0;
                    recordFailure(e, st);
                    if (cb != null) {
                        main.post(() -> cb.done("同步失败:" + e.getMessage()));
                    }
                    return;
                }
            }
        });
    }

    private String syncOnce() throws Exception {
        WebDavClient dav = Prefs.webdav(ctx);
        WebDavClient.RemoteFile remoteFile =
                dav.downloadFile(WebDavClient.FILE);
        String remote = remoteFile == null ? null : remoteFile.body;
        String etag = remoteFile == null ? null : remoteFile.etag;
        List<ClipboardData.Tombstone> tombs =
                ClipboardData.mergeTombstones(Prefs.tombstones(ctx),
                        ClipboardData.tombstonesFromJson(remote));
        // 远端 JSON 只有云端副本:local=false,不冒充本机复制
        List<ClipboardData.Entry> remoteEntries =
                ClipboardData.fromSyncJson(remote);
        List<ClipboardData.ImageEntry> remoteImages =
                ClipboardData.imagesFromSyncJson(remote);
        List<ClipboardData.Entry> merged =
                ClipboardData.mergeWithTombstones(Prefs.clipboard(ctx),
                        remoteEntries, tombs, Prefs.clipMax(ctx));
        List<ClipboardData.ImageEntry> mergedImages =
                ClipboardData.mergeImagesWithTombstones(
                        Prefs.clipImages(ctx), remoteImages, tombs);
        mergedImages = ClipboardData.pruneImages(mergedImages,
                ClipboardData.IMAGE_MAX, Prefs.clipKeepDays(ctx),
                System.currentTimeMillis(), Prefs.pinnedClips(ctx));
        Prefs.saveClipAll(ctx, merged, mergedImages, tombs);
        Prefs.saveUserWords(ctx, ClipboardData.mergeUserWords(
                Prefs.userWords(ctx),
                ClipboardData.userWordsFromJson(remote)));
        // 云端图片:本地缺文件就下载(超 5MB 的不下),本地有就上传;
        // 只处理 cloud=true(主人手动点上传过的)条目,纯本地图片不自动上传
        int downloadedImgs = 0;
        int uploadedImgs = 0;
        java.util.Set<String> remoteImageIds = new java.util.HashSet<>();
        for (ClipboardData.ImageEntry e : remoteImages) {
            remoteImageIds.add(e.id);
        }
        for (ClipboardData.ImageEntry e : mergedImages) {
            if (!e.cloud) continue;
            java.io.File f = ClipImages.file(ctx, e);
            if (!f.exists()) {
                byte[] data = dav.downloadImage(e.fileName(),
                        ClipboardData.IMAGE_CLOUD_MAX_BYTES);
                if (data != null) {
                    ClipImages.saveBytes(ctx, e, data);
                    downloadedImgs++;
                }
            } else if (!remoteImageIds.contains(e.id)) {
                byte[] data = ClipImages.readBytes(ctx, e);
                if (data != null) {
                    dav.uploadImage(e.fileName(), data, e.mime);
                    uploadedImgs++;
                }
            }
        }
        // 墓碑里的云端图片文件顺手删掉(删除同步到其他设备靠墓碑)
        for (ClipboardData.Tombstone t : tombs) {
            if (t.key.startsWith("img:") && t.key.contains(".")) {
                dav.deleteImage(t.key.substring(4));
            }
        }
        ClipImages.cleanup(ctx, Prefs.clipImages(ctx));
        String payload = ClipboardData.toJson(merged, Prefs.deviceName(),
                Prefs.userWords(ctx), mergedImages, tombs, true);
        String payloadHash = ClipboardData.contentHash(payload);
        String remoteHash = remote == null ? ""
                : ClipboardData.contentHash(remote);
        String lastHash = Prefs.clipLastHash(ctx);
        boolean skippedUpload = (!lastHash.isEmpty()
                && lastHash.equals(payloadHash))
                || (!remoteHash.isEmpty() && remoteHash.equals(payloadHash));
        if (!skippedUpload) {
            dav.uploadFile(WebDavClient.FILE, payload, etag);
        }
        // 推成功(或内容未变确认云端一致)才算已同步:
        // 待上传/待同步删除清零,多设备状态一致
        merged = ClipboardData.markSynced(merged);
        mergedImages = ClipboardData.markImagesSynced(mergedImages);
        tombs = ClipboardData.markTombsSynced(tombs);
        Prefs.saveClipAll(ctx, merged, mergedImages, tombs);
        long syncedAt = System.currentTimeMillis();
        Prefs.setClipLastSync(ctx, syncedAt);
        Prefs.setClipLastHash(ctx, payloadHash);
        Prefs.setClipSyncNote(ctx, SyncPolicy.successNote(
                skippedUpload, downloadedImgs, uploadedImgs));
        Prefs.setClipFailCount(ctx, 0);
        Prefs.setClipNextAutoAt(ctx, 0L);
        int cloudTexts = 0;
        for (ClipboardData.Entry e : merged) if (e.cloud) cloudTexts++;
        int cloudImgs = 0;
        for (ClipboardData.ImageEntry e : mergedImages) {
            if (e.cloud) cloudImgs++;
        }
        final List<ClipboardData.Entry> done = merged;
        final int fDownloaded = downloadedImgs;
        final int fUploaded = uploadedImgs;
        main.post(() -> applyLatestCloudToSystemClipboard(done));
        if (skippedUpload) {
            return "同步完成:云端文字 " + cloudTexts + " 条、图片 "
                    + cloudImgs + " 张;内容未变,已跳过上传(下载图片 "
                    + fDownloaded + " 张),待上传 0 条";
        }
        return "同步成功:云端文字 " + cloudTexts + " 条、图片 " + cloudImgs
                + " 张;本次下载图片 " + fDownloaded + " 张、上传图片 "
                + fUploaded + " 张,待上传 0 条";
    }

    private void recordFailure(Exception e, int status) {
        int code = status != 0 ? status : SyncPolicy.statusCode(
                e == null ? null : e.getMessage());
        String msg = e == null ? "未知错误" : e.getMessage();
        int fails = Prefs.clipFailCount(ctx) + 1;
        long now = System.currentTimeMillis();
        long delay = SyncPolicy.failureDelayMs(fails, code, msg);
        Prefs.setClipFailCount(ctx, fails);
        Prefs.setClipNextAutoAt(ctx, now + delay);
        Prefs.setClipSyncNote(ctx, SyncPolicy.failureNote(code, msg, delay));
    }

    /** 远端最新云端文字写回系统剪贴板方便直接粘贴;本地条目不参与。 */
    private void applyLatestCloudToSystemClipboard(
            List<ClipboardData.Entry> entries) {
        if (cm == null) return;
        ClipboardData.Entry latest = null;
        for (ClipboardData.Entry e : entries) {
            if (e.cloud && (latest == null || e.ts > latest.ts)) latest = e;
        }
        if (latest == null || latest.text.equals(currentClipText())) return;
        // 只在云端条目比本地已知更新时覆盖,避免打开键盘改掉刚复制的
        long localLatest = 0;
        for (ClipboardData.Entry e : entries) {
            if (!e.cloud) localLatest = Math.max(localLatest, e.ts);
        }
        if (latest.ts < localLatest) return;
        suppressClipEvent = true;
        try {
            cm.setPrimaryClip(ClipData.newPlainText("xueqing", latest.text));
        } catch (Exception ignored) {
        }
        main.postDelayed(() -> suppressClipEvent = false, 500);
    }
}
