package com.golemlogix.integration.ars;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.integration.ModCompatGuard;
import com.golemlogix.secret.GolemMinds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;

/**
 * Ars Nouveau integration without a compile-time dependency: probes {@code ISourceTile} for fork safety and
 * listens for {@code EffectResolveEvent.Pre} (looked up by name) so Dispel on a golem of the rituals goes to
 * {@link GolemMinds#dispel}.
 */
public final class ArsCompat {
    public static final String MOD_ID = "ars_nouveau";
    public static final String SOURCE_TILE_CLASS = "com.hollingsworth.arsnouveau.api.source.ISourceTile";
    private static final String EVENT = "com.hollingsworth.arsnouveau.api.event.EffectResolveEvent$Pre";

    private static final ModCompatGuard GUARD = new ModCompatGuard(MOD_ID, SOURCE_TILE_CLASS);

    private static Field shooter, hit, effect;
    private static volatile boolean dispelDisabled;

    private ArsCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    /** Disables Ars Nouveau integration if reflective Source-tile lookup detects an incompatible API. */
    public static void failSourceApi(String reason, @Nullable Throwable cause) {
        GUARD.fail(reason, cause);
    }

    @SuppressWarnings("unchecked")
    public static void init() {
        if (!isLoaded()) {
            return;
        }
        try {
            Class<? extends Event> type = (Class<? extends Event>) Class.forName(EVENT);
            shooter = type.getField("shooter");
            hit = type.getField("rayTraceResult");
            effect = type.getField("resolveEffect");
            listen(type);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError ex) {
            dispelDisabled = true;
            GolemLogixMod.LOGGER.warn("Ars Nouveau found, but its spell events are not as expected: the Dispel method is off", ex);
        }
    }

    private static <T extends Event> void listen(Class<T> type) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, type, (T e) -> onEffect(e));
    }

    private static void onEffect(Event event) {
        if (dispelDisabled || !isLoaded()) {
            return;
        }
        try {
            Object glyph = effect.get(event);
            if (glyph == null || !glyph.getClass().getSimpleName().equals("EffectDispel")
                    || !(hit.get(event) instanceof EntityHitResult target)) {
                return;
            }
            ServerPlayer caster = shooter.get(event) instanceof ServerPlayer sp ? sp : null;
            if (GolemMinds.dispel(caster, target.getEntity()) && event instanceof ICancellableEvent c) {
                c.setCanceled(true);
            }
        } catch (IllegalAccessException | ClassCastException | LinkageError ex) {
            dispelDisabled = true;
            GolemLogixMod.LOGGER.warn("Disabling Ars Nouveau Dispel hook due to incompatible event API", ex);
        }
    }
}
