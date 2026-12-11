package com.golemlogix.system;

/**
 * Pure policy logic for {@code [source_providers]} toggles (unit-testable without Minecraft/NeoForge bootstrap).
 */
public final class SourceProviderPolicy {
    /** Controls when the built-in standalone Cryo-Pump is active. */
    public enum CryoPumpMode {
        AUTO,
        ALWAYS,
        NEVER
    }

    private SourceProviderPolicy() {
    }

    public static CryoPumpMode effectiveCryoPumpMode(CryoPumpMode mode, boolean forceOn) {
        return forceOn ? CryoPumpMode.ALWAYS : mode;
    }

    public static boolean isCryoPumpEnabled(
            CryoPumpMode mode,
            boolean arsEnabled,
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled) {
        return isCryoPumpEnabled(mode, arsEnabled, distillationEnabled, thaumaturgeEnabled, occultismEnabled, false);
    }

    public static boolean isCryoPumpEnabled(
            CryoPumpMode mode,
            boolean arsEnabled,
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean botaniaEnabled) {
        return switch (mode) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> !(arsEnabled || distillationEnabled || thaumaturgeEnabled || occultismEnabled || botaniaEnabled);
        };
    }

    public static boolean isCryoSourceJarEnabled(
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean cryoPumpEnabled) {
        return isCryoSourceJarEnabled(false, distillationEnabled, thaumaturgeEnabled, occultismEnabled, false, cryoPumpEnabled);
    }

    public static boolean isCryoSourceJarEnabled(
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean botaniaEnabled,
            boolean cryoPumpEnabled) {
        return isCryoSourceJarEnabled(false, distillationEnabled, thaumaturgeEnabled, occultismEnabled, botaniaEnabled, cryoPumpEnabled);
    }

    public static boolean isCryoSourceJarEnabled(
            boolean arsEnabled,
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean botaniaEnabled,
            boolean cryoPumpEnabled) {
        return arsEnabled || distillationEnabled || thaumaturgeEnabled || occultismEnabled || botaniaEnabled || cryoPumpEnabled;
    }
}
