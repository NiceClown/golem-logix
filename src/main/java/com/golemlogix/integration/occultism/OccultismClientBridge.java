package com.golemlogix.integration.occultism;

import com.golemlogix.GolemLogixMod;
import com.klikli_dev.occultism.registry.OccultismEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.Arrays;

/**
 * Occultism client entity rendering bridge. Loaded ONLY when {@link OccultismCompat#isLoaded()} is {@code true}.
 */
final class OccultismClientBridge {
    private static final LivingEntity[] SPIRIT_CACHE = new LivingEntity[4];
    private static final float[] TIER_SCALE = {0.54f, 0.44f, 0.40f, 0.30f};
    private static final float[] TIER_BASE_Y = {0.52f, 0.46f, 0.48f, 0.55f};

    private static Level cachedLevel;
    private static boolean loggedFailure;

    private OccultismClientBridge() {
    }

    static void clearCache() {
        cachedLevel = null;
        Arrays.fill(SPIRIT_CACHE, null);
    }

    static boolean submitSpirit(int tierId, Level level, boolean working, float time, float partialTick,
                                int light, PoseStack poseStack, SubmitNodeCollector collector,
                                CameraRenderState camera) {
        if (tierId < 1 || tierId > 4) {
            return false;
        }
        try {
            LivingEntity entity = getOrCreateSpirit(tierId - 1, level);
            if (entity == null) {
                return false;
            }
            entity.tickCount = (int) (level.getGameTime() % 72000L);
            entity.yBodyRot = 0f;
            entity.yBodyRotO = 0f;
            entity.yHeadRot = 0f;
            entity.yHeadRotO = 0f;
            entity.setYRot(0f);
            entity.yRotO = 0f;

            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderState state = dispatcher.extractEntity(entity, partialTick);
            if (state == null) {
                return false;
            }
            state.shadowRadius = 0f;
            state.shadowPieces.clear();
            state.lightCoords = light;
            state.nameTag = null;

            int idx = tierId - 1;
            float scale = TIER_SCALE[idx];
            float bob = Mth.sin(time * (working ? 0.14f : 0.06f)) * (working ? 0.03f : 0.015f);
            float sway = Mth.sin(time * (working ? 0.11f : 0.045f)) * (tierId == 1 ? 8f : 4f);

            poseStack.pushPose();
            poseStack.translate(0.5f, TIER_BASE_Y[idx] + bob, 0.5f);
            poseStack.mulPose(Axis.YP.rotationDegrees(180f + sway));
            poseStack.scale(scale, scale, scale);
            dispatcher.submit(state, camera, 0.0, 0.0, 0.0, poseStack, collector);
            poseStack.popPose();
            return true;
        } catch (Throwable t) {
            if (!loggedFailure) {
                loggedFailure = true;
                GolemLogixMod.LOGGER.warn("Failed to render Occultism spirit model for tier {}: {}", tierId, t.toString());
            }
            return false;
        }
    }

    private static LivingEntity getOrCreateSpirit(int idx, Level level) {
        if (cachedLevel != level) {
            Arrays.fill(SPIRIT_CACHE, null);
            cachedLevel = level;
        }
        LivingEntity entity = SPIRIT_CACHE[idx];
        if (entity == null) {
            Entity spawned = switch (idx) {
                case 0 -> ((EntityType<?>) OccultismEntities.FOLIOT.get()).create(level, EntitySpawnReason.LOAD);
                case 1 -> ((EntityType<?>) OccultismEntities.DJINNI.get()).create(level, EntitySpawnReason.LOAD);
                case 2 -> ((EntityType<?>) OccultismEntities.AFRIT.get()).create(level, EntitySpawnReason.LOAD);
                default -> ((EntityType<?>) OccultismEntities.MARID.get()).create(level, EntitySpawnReason.LOAD);
            };
            if (spawned instanceof LivingEntity living) {
                entity = living;
                SPIRIT_CACHE[idx] = living;
            }
        }
        return entity;
    }
}
