package com.golemlogix.mixin;

/**
 * Pure-JDK runtime flags for gating DevShots non-intrusive window and mouse-grab guards.
 */
public final class DevShotsFlags {
    public static final String DEVSHOTS_PROPERTY = "golemlogix.devshots";
    public static final String DEVSHOTS_WINDOW_PROPERTY = "golemlogix.devshots.window";

    private DevShotsFlags() {
    }

    public static boolean isDevShotsActive() {
        return System.getProperty(DEVSHOTS_PROPERTY) != null;
    }

    public static boolean isKeepWindow() {
        return "keep".equalsIgnoreCase(System.getProperty(DEVSHOTS_WINDOW_PROPERTY, "").trim());
    }

    public static boolean isSecondMonitorWindow() {
        return "second".equalsIgnoreCase(System.getProperty(DEVSHOTS_WINDOW_PROPERTY, "").trim());
    }
}
