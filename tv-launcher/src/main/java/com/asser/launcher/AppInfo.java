package com.asser.launcher;

/**
 * Lightweight immutable-ish model representing an installed launchable app.
 */
public final class AppInfo {
    public final String label;
    public final String packageName;
    public final boolean isSystem;
    public boolean pinned;

    public AppInfo(String label, String packageName, boolean isSystem, boolean pinned) {
        this.label = label == null ? packageName : label;
        this.packageName = packageName;
        this.isSystem = isSystem;
        this.pinned = pinned;
    }
}
