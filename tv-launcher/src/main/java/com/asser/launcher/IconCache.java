package com.asser.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

/**
 * Memory-safe LRU cache holding downscaled app icons (48dp grid / 56dp dock)
 * to keep heap usage low on 512MB RAM KitKat TVs.
 */
public final class IconCache {
    private static final int MAX_BYTES = 2 * 1024 * 1024; // 2 MB strict cap
    private final PackageManager pm;
    private final int iconPx;
    private final LruCache<String, Bitmap> cache;

    public IconCache(Context context, int iconSizeDp) {
        this.pm = context.getApplicationContext().getPackageManager();
        this.iconPx = Math.max(32, ThemeTokens.dp(context, iconSizeDp));
        this.cache = new LruCache<String, Bitmap>(MAX_BYTES) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value == null ? 0 : value.getRowBytes() * value.getHeight();
            }
        };
    }

    public Bitmap get(String packageName) {
        if (packageName == null) return null;
        Bitmap cached = cache.get(packageName);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        try {
            Drawable d = pm.getApplicationIcon(packageName);
            Bitmap bmp = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, iconPx, iconPx);
            d.draw(c);
            cache.put(packageName, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public void evictAll() {
        cache.evictAll();
    }
}
