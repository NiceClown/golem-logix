package com.golemlogix.integration;

import com.golemlogix.GolemLogixMod;
import net.neoforged.fml.ModList;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Fork- and API-mismatch guard for optional mod integrations.
 * Verifies mod presence plus expected common/server-safe classes ({@code initialize = false}) or registry entries,
 * and catches {@link LinkageError} around guarded calls to log one warning and latch the integration disabled.
 */
public final class ModCompatGuard {
    private static final int UNCHECKED = 0, ENABLED = 1, DISABLED = -1;

    private final String modId;
    private final String[] requiredTargets;
    private final BooleanSupplier modLoaded;
    private final Predicate<String> probe;
    private final Consumer<String> warn;
    private final boolean cachePositive;
    private volatile int state;

    private ModCompatGuard(String modId, BooleanSupplier modLoaded, Predicate<String> probe,
                           Consumer<String> warn, boolean cachePositive, String... requiredTargets) {
        this.modId = modId;
        this.modLoaded = modLoaded;
        this.probe = probe;
        this.warn = warn;
        this.cachePositive = cachePositive;
        this.requiredTargets = requiredTargets;
    }

    /** Guard for a mod integration checked by {@link ModList} + common/server-safe class names (never client-only). */
    public static ModCompatGuard of(String modId, String... requiredClasses) {
        return new ModCompatGuard(modId, () -> ModList.get().isLoaded(modId), ModCompatGuard::classExists,
                msg -> GolemLogixMod.LOGGER.warn(msg), true, requiredClasses);
    }

    /** Client-only (or sub-feature) guard that requires {@code parentLoaded} and probes extra classes only when called. */
    public static ModCompatGuard dependent(String modId, BooleanSupplier parentLoaded, String... requiredClasses) {
        return new ModCompatGuard(modId, parentLoaded, ModCompatGuard::classExists,
                msg -> GolemLogixMod.LOGGER.warn(msg), false, requiredClasses);
    }

    /** Guard for registry-only integrations (verifies expected blocks/items/fluids/serializers are registered). */
    public static ModCompatGuard ofRegistry(String modId, String expectedEntries, BooleanSupplier registered) {
        return new ModCompatGuard(modId, () -> ModList.get().isLoaded(modId), ignored -> registered.getAsBoolean(),
                msg -> GolemLogixMod.LOGGER.warn(msg), false, expectedEntries);
    }

    static ModCompatGuard forTest(String modId, BooleanSupplier modLoaded, Predicate<String> probe,
                                  Consumer<String> warn, String... requiredTargets) {
        return new ModCompatGuard(modId, modLoaded, probe, warn, true, requiredTargets);
    }

    static boolean classExists(String name) {
        try {
            Class.forName(name, false, ModCompatGuard.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    public boolean isAvailable() {
        int s = state;
        if (s == DISABLED) {
            return false;
        }
        if (s == ENABLED) {
            return cachePositive || modLoaded.getAsBoolean();
        }
        synchronized (this) {
            if (state != UNCHECKED) {
                return state == ENABLED && (cachePositive || modLoaded.getAsBoolean());
            }
            if (!modLoaded.getAsBoolean()) {
                if (cachePositive) {
                    state = DISABLED;
                }
                return false;
            }
            for (String target : requiredTargets) {
                if (!probe.test(target)) {
                    state = DISABLED;
                    warn.accept("Disabling Golem Logix '" + modId + "' integration: expected '" + target
                            + "' is missing or incompatible (an unofficial fork or incompatible version may be installed).");
                    return false;
                }
            }
            state = ENABLED;
            return true;
        }
    }

    /** Latches this integration disabled after a runtime {@link LinkageError} or reflective mismatch, logging once. */
    public void disable(Throwable cause) {
        synchronized (this) {
            if (state == DISABLED) {
                return;
            }
            state = DISABLED;
            warn.accept("Disabling Golem Logix '" + modId + "' integration after API mismatch: " + cause);
        }
    }

    public void run(Runnable action) {
        if (!isAvailable()) {
            return;
        }
        try {
            action.run();
        } catch (LinkageError | TypeNotPresentException e) {
            disable(e);
        }
    }

    public <T> T call(Supplier<T> action, T fallback) {
        if (!isAvailable()) {
            return fallback;
        }
        try {
            return action.get();
        } catch (LinkageError | TypeNotPresentException e) {
            disable(e);
            return fallback;
        }
    }

    public boolean callBoolean(BooleanSupplier action, boolean fallback) {
        if (!isAvailable()) {
            return fallback;
        }
        try {
            return action.getAsBoolean();
        } catch (LinkageError | TypeNotPresentException e) {
            disable(e);
            return fallback;
        }
    }

    public int callInt(IntSupplier action, int fallback) {
        if (!isAvailable()) {
            return fallback;
        }
        try {
            return action.getAsInt();
        } catch (LinkageError | TypeNotPresentException e) {
            disable(e);
            return fallback;
        }
    }
}
