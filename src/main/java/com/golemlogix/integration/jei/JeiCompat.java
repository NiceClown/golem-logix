package com.golemlogix.integration.jei;

import com.golemlogix.integration.ModCompatGuard;

/**
 * Fork-safe soft-dependency entry point for JEI ({@code modId = "jei"}).
 * Contains zero {@code mezz.jei.*} imports so client code can safely call into JEI hooks.
 */
public final class JeiCompat {
    public static final String MOD_ID = "jei";
    private static final ModCompatGuard GUARD = new ModCompatGuard(
            MOD_ID,
            "mezz.jei.api.IModPlugin",
            "mezz.jei.api.runtime.IJeiRuntime");

    private JeiCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    public static void applySecrets() {
        GUARD.run("applySecrets", () -> GolemLogixJeiPlugin.applySecrets());
    }
}
