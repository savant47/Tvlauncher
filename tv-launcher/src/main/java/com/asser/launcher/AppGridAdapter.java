package com.asser.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Uniform tvOS-style 16:9 frosted-glass app card adapter.
 * Centers legacy square app icons inside subtle tinted cards with 1.06x focus scale.
 */
public final class AppGridAdapter extends BaseAdapter {
    private final Context context;
    private final IconCache iconCache;
    private ThemeTokens theme;
    private final List<AppInfo> items = new ArrayList<AppInfo>();
    private int selectedPos = -1;

    public AppGridAdapter(Context context, IconCache iconCache, ThemeTokens theme) {
        this.context = context;
        this.iconCache = iconCache;
        this.theme = theme;
    }

    public void setTheme(ThemeTokens theme) {
        this.theme = theme;
        notifyDataSetChanged();
    }

    public void setItems(List<AppInfo> apps) {
        items.clear();
        if (apps != null) {
            items.addAll(apps);
        }
        notifyDataSetChanged();
    }

    public void setSelectedPosition(int pos) {
        if (this.selectedPos != pos) {
            this.selectedPos = pos;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getCount() { return items.size(); }

    @Override
    public AppInfo getItem(int position) { return items.get(position); }

    @Override
    public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            int ph = ThemeTokens.dp(context, 10);
            int pv = ThemeTokens.dp(context, 8);
            card.setPadding(ph, pv, ph, pv);
            // Uniform 16:9 TV card proportions (~192x108dp on 1280x720 4-column grid)
            card.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ThemeTokens.dp(context, 108)));

            ImageView icon = new ImageView(context);
            int iconPx = ThemeTokens.dp(context, 48);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconPx, iconPx);
            iconLp.bottomMargin = ThemeTokens.dp(context, 8);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(icon, iconLp);

            TextView label = new TextView(context);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            h = new Holder(card, icon, label);
            card.setTag(h);
            convertView = card;
        } else {
            h = (Holder) convertView.getTag();
        }

        AppInfo info = items.get(position);
        boolean isFocused = (position == selectedPos) && parent.hasFocus();
        int r = ThemeTokens.dp(context, 14);
        int sw = isFocused ? Math.max(2, ThemeTokens.dp(context, 2)) : Math.max(1, ThemeTokens.dp(context, 1));
        int fill = isFocused ? theme.bgCardFocused : IconCache.tintForPackage(info.packageName, theme.dark);
        h.card.setBackground(theme.roundedRect(
                fill, isFocused ? theme.strokeFocus : theme.strokeSubtle, r, sw));
        h.label.setTextColor(isFocused ? theme.textPrimary : theme.textSecondary);
        h.label.setText(info.pinned ? ("\u2605 " + info.label) : info.label);

        float targetScale = isFocused ? 1.06f : 1.0f;
        if (Math.abs(h.card.getScaleX() - targetScale) > 0.005f) {
            h.card.animate().scaleX(targetScale).scaleY(targetScale).setDuration(110).start();
        }

        Bitmap bmp = iconCache.get(info.packageName);
        if (bmp != null) {
            h.icon.setImageBitmap(bmp);
        } else {
            h.icon.setImageResource(android.R.drawable.sym_def_app_icon);
        }
        return convertView;
    }

    private static final class Holder {
        final LinearLayout card;
        final ImageView icon;
        final TextView label;

        Holder(LinearLayout card, ImageView icon, TextView label) {
            this.card = card;
            this.icon = icon;
            this.label = label;
        }
    }
}
