package com.golemlogix.integration.occultism;

import com.golemlogix.integration.ModCompatGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Safe client-side soft-dependency entry point for Occultism spirit rendering.
 * Contains ZERO references to Occultism classes so missing/forked Occultism fails safely.
 */
public final class OccultismClientCompat {
    private static final ModCompatGuard CLIENT_GUARD = new ModCompatGuard(
            OccultismCompat.MOD_ID,
            "com.klikli_dev.occultism.registry.OccultismEntities");

    private OccultismClientCompat() {
    }

    /**
     * Submits the real Occultism spirit entity model for {@code tierId} (1..4) centered inside a cage pose where
     * {@code -Z} is the cage front. Returns {@code true} when submitted, or {@code false} when Occultism is absent or fails.
     */
    public static boolean submitSpirit(int tierId, Level level, boolean working, float time, float partialTick,
                                       int light, PoseStack poseStack, SubmitNodeCollector collector,
                                       @Nullable CameraRenderState camera) {
        if (!OccultismCompat.isLoaded() || level == null || collector == null || camera == null) {
            return false;
        }
        return CLIENT_GUARD.call("submitSpirit",
                () -> OccultismClientBridge.submitSpirit(tierId, level, working, time, partialTick, light, poseStack, collector, camera),
                false);
    }

    /** Clears cached client-side spirit entities and level reference on disconnect or level unload. */
    public static void clearCache() {
        if (!OccultismCompat.isLoaded()) {
            return;
        }
        CLIENT_GUARD.run("clearCache", () -> OccultismClientBridge.clearCache());
    }
}
