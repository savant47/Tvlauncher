package com.asser.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Top Shelf (Pinned Favorites Dock) with translucent glass tiles and 1.06x focus scale.
 */
public final class DockAdapter {
    public interface DockItemListener {
        void onDockClick(AppInfo app);
        void onDockLongClick(AppInfo app);
    }

    private DockAdapter() {
    }

    public static void populateDock(
            Context ctx,
            LinearLayout container,
            List<AppInfo> pinnedApps,
            IconCache dockIconCache,
            ThemeTokens theme,
            I18n i18n,
            final DockItemListener listener) {
        container.removeAllViews();
        if (pinnedApps == null || pinnedApps.isEmpty()) {
            TextView hint = new TextView(ctx);
            hint.setText(i18n.dockHint());
            hint.setTextColor(theme.textSecondary);
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            hint.setPadding(ThemeTokens.dp(ctx, 16), ThemeTokens.dp(ctx, 18),
                    ThemeTokens.dp(ctx, 16), ThemeTokens.dp(ctx, 18));
            container.addView(hint);
            return;
        }

        int maxShown = Math.min(8, pinnedApps.size());
        int cardW = ThemeTokens.dp(ctx, 138);
        int cardH = ThemeTokens.dp(ctx, 84);
        int iconPx = ThemeTokens.dp(ctx, 44);
        int gap = ThemeTokens.dp(ctx, 10);

        for (int i = 0; i < maxShown; i++) {
            final AppInfo info = pinnedApps.get(i);
            final LinearLayout tile = new LinearLayout(ctx);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setFocusable(true);
            tile.setFocusableInTouchMode(false);
            tile.setClickable(true);
            tile.setBackground(theme.focusableCard(ctx, 14));
            int pad = ThemeTokens.dp(ctx, 8);
            tile.setPadding(pad, pad, pad, pad);

            ImageView iv = new ImageView(ctx);
            Bitmap bmp = dockIconCache.get(info.packageName);
            if (bmp != null) iv.setImageBitmap(bmp);
            else iv.setImageResource(android.R.drawable.sym_def_app_icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(iconPx, iconPx);
            ivLp.bottomMargin = ThemeTokens.dp(ctx, 4);
            tile.addView(iv, ivLp);

            TextView tv = new TextView(ctx);
            tv.setText(info.label);
            tv.setTextColor(theme.textPrimary);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(tv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            tile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    float s = hasFocus ? 1.06f : 1.0f;
                    v.animate().scaleX(s).scaleY(s).setDuration(110).start();
                }
            });
            tile.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (listener != null) listener.onDockClick(info); }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (listener != null) listener.onDockLongClick(info);
                    return true;
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, cardH);
            lp.setMargins(gap / 2, 0, gap / 2, 0);
            container.addView(tile, lp);
        }
    }
}
