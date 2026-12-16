package com.wulaxy.xueqingime;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/**
 * 把私有目录里的剪贴板图片以 content:// 递给目标 App(commitContent 用)。
 * 只认 <64位hex>.<图片扩展名> 文件名,不给目录穿越;只读。
 */
public class ClipImageProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name == null) return null;
        // 更新包:只认 snowTouch-<版本>.apk,在 files/update 下
        if ("com.wulaxy.xueqingime.update".equals(uri.getAuthority())) {
            if (!name.matches("snowTouch-[0-9.]+\\.apk")) return null;
            return new File(new File(getContext().getFilesDir(), "update"), name);
        }
        if (!name.matches("[0-9a-f]{64}\\.(jpg|png|gif|webp|bmp|heic|heif)")) {
            return null;
        }
        return new File(ClipImages.dir(getContext()), name);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null || !f.exists()) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        if ("com.wulaxy.xueqingime.update".equals(uri.getAuthority())) {
            return "application/vnd.android.package-archive";
        }
        String name = uri.getLastPathSegment();
        if (name == null || !name.contains(".")) return "image/png";
        return ClipboardData.mimeOfExt(name.substring(name.lastIndexOf('.') + 1));
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        return null;
    }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) {
        return 0;
    }
}
