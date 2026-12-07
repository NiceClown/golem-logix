package com.golemlogix.integration.create;

import com.golemlogix.integration.ModCompatGuard;

/**
 * Fork-safe detection entry point for Create ({@code modId = "create"}).
 * Contains zero Create imports so Golem Logix stays dormant and safe without Create or with an incompatible fork.
 */
public final class CreateCompat {
    public static final String MOD_ID = "create";
    private static final ModCompatGuard GUARD = new ModCompatGuard(MOD_ID, "com.simibubi.create.Create");

    private CreateCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }
}
