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

    public static boolean isCryoPumpEnabled(
            CryoPumpMode mode,
            boolean arsEnabled,
            boolean distillationEnabled,
            boolean thaumaturgeEnabled) {
        return switch (mode) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> !(arsEnabled || distillationEnabled || thaumaturgeEnabled);
        };
    }

    public static boolean isCryoSourceJarEnabled(
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean cryoPumpEnabled) {
        return distillationEnabled || thaumaturgeEnabled || cryoPumpEnabled;
    }
}
