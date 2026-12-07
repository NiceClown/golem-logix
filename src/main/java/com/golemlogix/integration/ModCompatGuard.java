package com.golemlogix.integration;

import com.golemlogix.GolemLogixMod;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Fork- and API-mismatch guard for optional mod integrations.
 * Probes required common/server-safe classes once with {@code initialize = false}, and latches the integration
 * disabled on the first {@link LinkageError} or reflective/API mismatch with a single warning.
 */
public final class ModCompatGuard {
    private final String modId;
    private final String[] requiredClasses;
    private final Predicate<String> modLoadedCheck;
    private final ClassLoader probeLoader;
    private final BiConsumer<String, Throwable> warnSink;

    private volatile Boolean probed;
    private volatile boolean disabled;
    private volatile boolean warned;

    public ModCompatGuard(String modId, String... requiredCommonClasses) {
        this(modId, requiredCommonClasses, ModCompatGuard::isModLoaded, ModCompatGuard.class.getClassLoader(), ModCompatGuard::logWarn);
    }

    ModCompatGuard(String modId, String[] requiredCommonClasses, Predicate<String> modLoadedCheck,
                   ClassLoader probeLoader, BiConsumer<String, Throwable> warnSink) {
        this.modId = modId;
        this.requiredClasses = requiredCommonClasses.clone();
        this.modLoadedCheck = modLoadedCheck;
        this.probeLoader = probeLoader;
        this.warnSink = warnSink;
    }

    private static boolean isModLoaded(String modId) {
        ModList list = ModList.get();
        return list != null && list.isLoaded(modId);
    }

    private static void logWarn(String message, @Nullable Throwable cause) {
        if (cause != null) {
            GolemLogixMod.LOGGER.warn(message, cause);
        } else {
            GolemLogixMod.LOGGER.warn(message);
        }
    }

    /** True only when the mod is loaded, all required API classes exist, and no compatibility failure has latched. */
    public boolean isAvailable() {
        if (disabled) {
            return false;
        }
        Boolean cached = probed;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (disabled) {
                return false;
            }
            if (probed != null) {
                return probed;
            }
            if (!modLoadedCheck.test(modId)) {
                probed = Boolean.FALSE;
                return false;
            }
            for (String cls : requiredClasses) {
                if (!classPresent(cls)) {
                    disable("missing expected API class " + cls, null);
                    probed = Boolean.FALSE;
                    return false;
                }
            }
            probed = Boolean.TRUE;
            return true;
        }
    }

    /** Runs a guarded side-effecting bridge call, disabling this integration on LinkageError or type mismatch. */
    public void run(String context, Runnable action) {
        if (!isAvailable()) {
            return;
        }
        try {
            action.run();
        } catch (LinkageError | ClassCastException | TypeNotPresentException e) {
            disable(context + " (" + e + ")", e);
        }
    }

    /** Runs a guarded bridge call returning a value, or {@code fallback} when disabled or on compatibility failure. */
    public <T> T call(String context, Supplier<T> action, T fallback) {
        if (!isAvailable()) {
            return fallback;
        }
        try {
            return action.get();
        } catch (LinkageError | ClassCastException | TypeNotPresentException e) {
            disable(context + " (" + e + ")", e);
            return fallback;
        }
    }

    /** Latches this integration disabled after a caught reflective or API mismatch, logging once. */
    public void fail(String reason, @Nullable Throwable cause) {
        disable(reason, cause);
    }

    private boolean classPresent(String name) {
        try {
            Class.forName(name, false, probeLoader);
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private void disable(String reason, @Nullable Throwable cause) {
        disabled = true;
        probed = Boolean.FALSE;
        if (!warned) {
            synchronized (this) {
                if (!warned) {
                    warned = true;
                    warnSink.accept("Disabling '" + modId + "' integration due to incompatible mod/fork API: " + reason, cause);
                }
            }
        }
    }
}
