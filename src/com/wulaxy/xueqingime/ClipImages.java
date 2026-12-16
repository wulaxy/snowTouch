package com.wulaxy.xueqingime;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.List;

/**
 * 图片剪贴板文件层:复制的图片落应用私有目录 clip_images/<sha256>.<ext>,
 * 不依赖源 App 的 URI 权限活多久。粘贴走 ClipImageProvider + commitContent。
 */
public final class ClipImages {
    public static final String AUTHORITY = "com.wulaxy.xueqingime.clipimages";

    private ClipImages() {}

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "clip_images");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File file(Context c, ClipboardData.ImageEntry e) {
        return new File(dir(c), e.fileName());
    }

    public static Uri uri(ClipboardData.ImageEntry e) {
        return Uri.parse("content://" + AUTHORITY + "/" + e.fileName());
    }

    /**
     * 把剪贴板图片 URI 复制进私有目录。返回条目(cloud=false 本地),
     * 超过本地上限/读不到返回 null。同图重复复制同 id,上层合并刷新时间。
     */
    public static ClipboardData.ImageEntry importFromUri(Context c, Uri uri,
            String mime) {
        File tmp = new File(dir(c), "tmp-" + System.nanoTime());
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream in = c.getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(tmp)) {
                if (in == null) return null;
                byte[] buf = new byte[65536];
                int r;
                while ((r = in.read(buf)) > 0) {
                    total += r;
                    if (total > ClipboardData.IMAGE_LOCAL_MAX_BYTES) {
                        tmp.delete();
                        return null;
                    }
                    md.update(buf, 0, r);
                    out.write(buf, 0, r);
                }
            }
            if (total == 0) {
                tmp.delete();
                return null;
            }
            StringBuilder id = new StringBuilder();
            for (byte b : md.digest()) id.append(String.format("%02x", b));
            String m = mime == null || mime.isEmpty() ? "image/png" : mime;
            File dest = new File(dir(c), id + "." + ClipboardData.extOf(m));
            if (dest.exists() && dest.length() == total) {
                tmp.delete();
            } else if (!tmp.renameTo(dest)) {
                tmp.delete();
                return null;
            }
            int[] wh = bounds(dest);
            return new ClipboardData.ImageEntry(id.toString(), m,
                    System.currentTimeMillis(), Prefs.deviceName(), false,
                    wh[0], wh[1], total);
        } catch (Exception e) {
            tmp.delete();
            return null;
        }
    }

    /** 云端下载的图片字节落盘(已校验大小)。 */
    public static boolean saveBytes(Context c, ClipboardData.ImageEntry e,
                                   byte[] data) {
        return saveBytes(c, e, data, ClipboardData.IMAGE_CLOUD_MAX_BYTES);
    }

    /** 完全体备份恢复的图片落盘:本地图上限 20MB,不吃云端同步的 5MB。 */
    public static boolean saveBytesForBackup(Context c,
            ClipboardData.ImageEntry e, byte[] data) {
        return saveBytes(c, e, data, ClipboardData.IMAGE_LOCAL_MAX_BYTES);
    }

    private static boolean saveBytes(Context c, ClipboardData.ImageEntry e,
                                     byte[] data, long maxBytes) {
        if (data == null || data.length == 0 || data.length > maxBytes) {
            return false;
        }
        File dest = file(c, e);
        File tmp = new File(dir(c), "tmp-" + System.nanoTime());
        try (OutputStream out = new FileOutputStream(tmp)) {
            out.write(data);
        } catch (Exception ex) {
            tmp.delete();
            return false;
        }
        if (dest.exists()) dest.delete();
        return tmp.renameTo(dest);
    }

    public static byte[] readBytes(Context c, ClipboardData.ImageEntry e) {
        return readBytes(c, e, ClipboardData.IMAGE_CLOUD_MAX_BYTES);
    }

    /** 完全体备份读本地图片文件:上限 20MB,云端同步仍走 5MB 的 readBytes。 */
    public static byte[] readBytesForBackup(Context c,
                                            ClipboardData.ImageEntry e) {
        return readBytes(c, e, ClipboardData.IMAGE_LOCAL_MAX_BYTES);
    }

    private static byte[] readBytes(Context c, ClipboardData.ImageEntry e,
                                    long maxBytes) {
        File f = file(c, e);
        if (!f.exists() || f.length() > maxBytes) {
            return null;
        }
        try (InputStream in = new FileInputStream(f)) {
            byte[] data = new byte[(int) f.length()];
            int off = 0;
            while (off < data.length) {
                int r = in.read(data, off, data.length - off);
                if (r < 0) break;
                off += r;
            }
            return off == data.length ? data : null;
        } catch (Exception ex) {
            return null;
        }
    }

    public static int[] bounds(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        return new int[]{Math.max(0, o.outWidth), Math.max(0, o.outHeight)};
    }

    /** 缩略图:采样解码到约 maxPx,原图不动。 */
    public static Bitmap thumbnail(Context c, ClipboardData.ImageEntry e,
                                   int maxPx) {
        File f = file(c, e);
        if (!f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxPx) {
            sample *= 2;
        }
        o.inJustDecodeBounds = false;
        o.inSampleSize = sample;
        try {
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 条目被裁剪/删除后清掉无主文件,tmp 残留一并清。 */
    public static void cleanup(Context c, List<ClipboardData.ImageEntry> keep) {
        java.util.Set<String> names = new java.util.HashSet<>();
        if (keep != null) {
            for (ClipboardData.ImageEntry e : keep) names.add(e.fileName());
        }
        File[] files = dir(c).listFiles();
        if (files == null) return;
        for (File f : files) {
            if (!names.contains(f.getName())) f.delete();
        }
    }

    public static void deleteFile(Context c, ClipboardData.ImageEntry e) {
        file(c, e).delete();
    }
}
