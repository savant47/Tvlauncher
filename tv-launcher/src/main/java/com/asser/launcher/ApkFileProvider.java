package com.asser.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Zero-AndroidX ContentProvider serving downloaded APKs from internal/external cache
 * so Android 7.0+ (API 24+) installs work without FileUriExposedException.
 */
public final class ApkFileProvider extends ContentProvider {
    public static final String AUTHORITY = "com.asser.launcher.fileprovider";

    public static Uri uriForApk(Context ctx, File file) {
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            return new Uri.Builder()
                    .scheme("content")
                    .authority(AUTHORITY)
                    .appendPath(file.getName())
                    .build();
        }
        return Uri.fromFile(file);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolveSafeFile(Uri uri) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || name.contains("..") || name.contains("/")) {
            throw new FileNotFoundException("Invalid APK path");
        }
        Context ctx = getContext();
        if (ctx == null) throw new FileNotFoundException("Context missing");
        File dir = ctx.getExternalCacheDir();
        if (dir == null) dir = ctx.getCacheDir();
        File f = new File(dir, name);
        if (!f.exists()) {
            File internal = new File(ctx.getCacheDir(), name);
            if (internal.exists()) return internal;
            throw new FileNotFoundException("APK not found: " + name);
        }
        return f;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolveSafeFile(uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File f = resolveSafeFile(uri);
            MatrixCursor mc = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            mc.addRow(new Object[]{f.getName(), f.length()});
            return mc;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
