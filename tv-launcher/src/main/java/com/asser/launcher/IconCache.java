package com.asser.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

/**
 * Memory-safe LRU cache capped strictly at 8MB for 512MB RAM KitKat TVs.
 * Includes RGB_565 background decoding capped to 1280x720 and subtle per-app card tints.
 */
public final class IconCache {
    private static final int MAX_BYTES = 8 * 1024 * 1024; // 8 MB strict cap
    private static final int[] CARD_TINTS = new int[]{
            0xB8142138, 0xB819223B, 0xB8132630, 0xB81E1E36,
            0xB816292F, 0xB8211E33, 0xB8122436, 0xB81B2632
    };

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

    public static int tintForPackage(String pkg, boolean dark) {
        if (!dark) return Color.parseColor("#E6FFFFFF");
        if (pkg == null) return CARD_TINTS[0];
        int h = pkg.hashCode();
        if (h == Integer.MIN_VALUE) h = 0;
        return CARD_TINTS[Math.abs(h) % CARD_TINTS.length];
    }

    /** Decodes any optional wallpaper strictly in RGB_565 capped to 1280x720 (< 1.8MB RAM). */
    public static Bitmap decodeCappedBackground(String path) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 720) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Throwable t) {
            return null;
        }
    }

    public void evictAll() {
        cache.evictAll();
    }
}
