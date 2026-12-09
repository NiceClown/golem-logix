package com.golemlogix.integration.occultism;

import com.golemlogix.integration.ModCompatGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;

/**
 * Safe client-side soft-dependency entry point for Occultism spirit rendering.
 * Contains ZERO references to Occultism classes so {@code -PnoOccultism} runs cleanly.
 */
public final class OccultismClientCompat {
    private static final ModCompatGuard CLIENT_GUARD = ModCompatGuard.dependent(OccultismCompat.MOD_ID,
            OccultismCompat::isLoaded,
            "com.klikli_dev.occultism.registry.OccultismEntities");

    private OccultismClientCompat() {
    }

    /**
     * Renders the real Occultism spirit entity model for {@code tierId} (1..4) centered inside a cage pose where
     * {@code -Z} is the cage front. Returns {@code true} when rendered, or {@code false} when Occultism is absent or fails.
     */
    public static boolean renderSpirit(int tierId, Level level, boolean working, float time, float partialTick,
                                       int light, PoseStack poseStack, MultiBufferSource buffers) {
        if (level == null || buffers == null) {
            return false;
        }
        return CLIENT_GUARD.callBoolean(
                () -> OccultismClientBridge.renderSpirit(tierId, level, working, time, partialTick, light, poseStack, buffers),
                false);
    }

    /** Clears cached client-side spirit entities and level reference on disconnect or level unload. */
    public static void clearCache() {
        if (!OccultismCompat.isLoaded()) {
            return;
        }
        CLIENT_GUARD.run(() -> OccultismClientBridge.clearCache());
    }
}
