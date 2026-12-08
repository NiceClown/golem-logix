package com.golemlogix.client;

import com.golemlogix.blockentity.TerminalBlockEntity;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.smoothstep;

/**
 * Native 16x16 Dark Occult-Victorian renderer for {@code golem_logix:analog_terminal} (Analog Mine Hoist Terminal):
 * rotating 16x16 aged-brass pulley wheel, lifting dark-walnut hoist cage + crate + chain links, rotating winch drum
 * &amp; cogwheel, pivoting brass lever, 3 sloped console display items ({@code recent[0..2]}), crate items ({@code recent[0]}),
 * and the original living {@link CopperGolemPuppet} operator working inside the enclosed roof booth.
 */
public final class HoistTerminalRenderer {
    private static final ResourceLocation CHAIN = modBlock("st16_hoist_chain");
    private static final ResourceLocation J16_BRASS = modBlock("j16_brass");
    private static final ResourceLocation J16_COPPER = modBlock("j16_copper");
    private static final ResourceLocation J16_IRON = modBlock("j16_iron");
    private static final ResourceLocation J16_WALNUT = modBlock("j16_walnut");
    private static final ResourceLocation J16_FROST_GLOW = modBlock("j16_frost_glow");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BRIGHT_CYAN = 0xFF76ECFA;
    private static final float ORDER_ANIM_TICKS = 40f;

    private static final float PULLEY_X = 11.5f, PULLEY_Y = 12.5f, PULLEY_Z = 2.0f;
    private static final float HOIST_X = 11.5f, HOIST_DOCK_Y = 2.1f, HOIST_Z = 3.8f, HOIST_MAX_LIFT = 3.6f;
    private static final float WINCH_X = 4.8f, WINCH_Y = 11.6f, WINCH_Z = 10.6f;
    private static final float LEVER_X = 7.0f, LEVER_Y = 8.0f, LEVER_Z = 6.0f;

    // Sloped console [1,2,1]..[8,4,7] pivoted at (4.5, 3.5, 4.0) angle -22.5 deg
    private static final float CONSOLE_PIVOT_X = 4.5f, CONSOLE_PIVOT_Y = 3.5f, CONSOLE_PIVOT_Z = 4.0f;
    private static final float CONSOLE_TILT_DEG = -22.5f;
    private static final float[] WINDOW_X = {4.5f, 2.5f, 6.5f};
    private static final float WINDOW_Y = 4.18f, WINDOW_Z = 5.15f;

    // Original living CopperGolemPuppet operator standing on deck [1,6,5]..[9,7,14], well under roof at y=14
    private static final Vector3f GOLEM_POS = new Vector3f(4.8f * PIXEL, 7.0f * PIXEL, 7.6f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(0.32f, 0f, -0.947f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private record Meshes(int atlasEpoch,
                          Baked pulley,
                          Baked hoistCage,
                          Baked chainLink,
                          Baked winch,
                          Baked leverArm,
                          Baked gemGlow) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private HoistTerminalRenderer() {
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    Baked.bake(HoistTerminalRenderer::bakePulley),
                    Baked.bake(HoistTerminalRenderer::bakeHoistCage),
                    Baked.bake(HoistTerminalRenderer::bakeChainLink),
                    Baked.bake(HoistTerminalRenderer::bakeWinch),
                    Baked.bake(HoistTerminalRenderer::bakeLeverArm),
                    Baked.bake(HoistTerminalRenderer::bakeGemGlow)
            );
        }
        return meshes;
    }

    private static void bakeCogwheelX(VertexConsumer vc, PoseStack pose, ResourceLocation toothTex, ResourceLocation hubTex,
                                      float outerRadiusPx, float thicknessPx) {
        float halfT = thicknessPx * 0.5f;
        float coreR = Math.max(1.0f, outerRadiusPx - 0.8f);
        box(vc, pose.last(), -halfT, -coreR, -coreR, halfT, coreR, coreR, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT, -0.75f, -outerRadiusPx, halfT, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.02f, -outerRadiusPx, -0.75f, halfT - 0.02f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(45f));
        box(vc, pose.last(), -halfT + 0.04f, -0.75f, -outerRadiusPx, halfT - 0.04f, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.06f, -outerRadiusPx, -0.75f, halfT - 0.06f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.popPose();
        box(vc, pose.last(), -(halfT + 0.25f), -1.0f, -1.0f, halfT + 0.25f, 1.0f, 1.0f, hubTex, WHITE, 0);
    }

    private static void bakePulley(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -1.5f, -0.5f, -0.35f, 1.5f, 0.5f, 0.35f, J16_BRASS, WHITE, 0);
        box(vc, p, -0.5f, -1.5f, -0.33f, 0.5f, 1.5f, 0.33f, J16_BRASS, WHITE, 0);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(45f));
        box(vc, pose.last(), -1.4f, -0.45f, -0.31f, 1.4f, 0.45f, 0.31f, J16_BRASS, WHITE, 0);
        box(vc, pose.last(), -0.45f, -1.4f, -0.29f, 0.45f, 1.4f, 0.29f, J16_BRASS, WHITE, 0);
        pose.popPose();
        box(vc, p, -0.6f, -0.6f, -0.5f, 0.6f, 0.6f, 0.5f, J16_IRON, WHITE, 0);
    }

    private static void bakeHoistCage(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -1.5f, 0.0f, -1.5f, 1.5f, 0.5f, 1.5f, J16_WALNUT, WHITE, 0);
        box(vc, p, -1.5f, 0.5f, -1.5f, 1.5f, 1.7f, -1.1f, J16_WALNUT, WHITE, 0);
        box(vc, p, -1.5f, 0.5f, 1.1f, 1.5f, 1.7f, 1.5f, J16_WALNUT, WHITE, 0);
        box(vc, p, -1.5f, 0.5f, -1.1f, -1.1f, 1.7f, 1.1f, J16_WALNUT, WHITE, 0);
        box(vc, p, 1.1f, 0.5f, -1.1f, 1.5f, 1.7f, 1.1f, J16_WALNUT, WHITE, 0);
        box(vc, p, -1.5f, 1.7f, -0.3f, -1.1f, 4.0f, 0.3f, J16_COPPER, WHITE, 0);
        box(vc, p, 1.1f, 1.7f, -0.3f, 1.5f, 4.0f, 0.3f, J16_COPPER, WHITE, 0);
        box(vc, p, -1.5f, 3.7f, -0.35f, 1.5f, 4.3f, 0.35f, J16_BRASS, WHITE, 0);
        box(vc, p, -0.45f, 4.3f, -0.45f, 0.45f, 4.8f, 0.45f, J16_IRON, WHITE, 0);
    }

    private static void bakeChainLink(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -0.35f, 0.0f, -0.35f, 0.35f, 1.4f, 0.35f, CHAIN, WHITE, 0);
    }

    private static void bakeWinch(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -2.5f, -0.4f, -0.4f, 2.5f, 0.4f, 0.4f, J16_IRON, WHITE, 0);
        box(vc, p, -1.5f, -1.1f, -1.1f, 1.5f, 1.1f, 1.1f, CHAIN, WHITE, 0);
        box(vc, p, -1.9f, -1.4f, -1.4f, -1.5f, 1.4f, 1.4f, J16_COPPER, WHITE, 0);
        box(vc, p, 1.5f, -1.4f, -1.4f, 1.9f, 1.4f, 1.4f, J16_COPPER, WHITE, 0);
        pose.pushPose();
        pose.translate(-2.2f * PIXEL, 0f, 0f);
        bakeCogwheelX(vc, pose, J16_BRASS, J16_IRON, 1.9f, 0.7f);
        pose.popPose();
    }

    private static void bakeLeverArm(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.25f, 0.0f, -0.25f, 0.25f, 2.3f, 0.25f, J16_BRASS, WHITE, 0);
        box(vc, p, -0.65f, 2.1f, -0.35f, 0.65f, 2.7f, 0.35f, J16_IRON, WHITE, 0);
    }

    private static void bakeGemGlow(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -0.5f, -0.5f, -0.1f, 0.5f, 0.5f, 0.1f,
                J16_FROST_GLOW, BRIGHT_CYAN, LightTexture.FULL_BRIGHT);
    }

    static void render(TerminalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, Direction facing, boolean active) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        long gameTime = level.getGameTime();
        float time = (gameTime % 72000L) + partialTick;
        int frontLight = MachineParts.frontLight(level, be.getBlockPos(), facing);

        // 40-tick hoist lift + settle curve when an order arrives
        float age = (gameTime - be.lastOrderGameTime) + partialTick;
        float hoistFrac = 0f;
        float leverPull = 0f;
        if (age >= 0f && age < ORDER_ANIM_TICKS) {
            float t = age / ORDER_ANIM_TICKS;
            if (t < 0.15f) {
                leverPull = smoothstep(t / 0.15f);
            } else if (t < 0.70f) {
                leverPull = 1f;
            } else {
                leverPull = 1f - smoothstep((t - 0.70f) / 0.30f);
            }

            if (t >= 0.10f && t < 0.55f) {
                hoistFrac = smoothstep((t - 0.10f) / 0.45f);
            } else if (t >= 0.55f && t < 0.70f) {
                hoistFrac = 1f;
            } else if (t >= 0.70f) {
                hoistFrac = 1f - smoothstep((t - 0.70f) / 0.30f);
            }
        }

        float idleFloat = active ? (0.04f + 0.04f * Mth.sin(time * 0.07f)) : 0f;
        float hoistY = HOIST_DOCK_Y + hoistFrac * HOIST_MAX_LIFT + idleFloat;
        float wheelDeg = hoistFrac * 180f + (active ? Mth.sin(time * 0.07f) * 2.5f : 0f);
        float winchDeg = -hoistFrac * 150f + (active ? time * 0.35f : 0f);
        float leverTilt = -22f + leverPull * 34f + (active ? Mth.sin(time * 0.08f) * 2.0f : 0f);

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();
        var itemRenderer = Minecraft.getInstance().getItemRenderer();

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Rotating pulley wheel
        pose.pushPose();
        pose.translate(PULLEY_X * PIXEL, PULLEY_Y * PIXEL, PULLEY_Z * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(wheelDeg));
        m.pulley().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 2. Hoist cage + crate + recent[0] items + dynamic chain
        pose.pushPose();
        pose.translate(HOIST_X * PIXEL, hoistY * PIXEL, HOIST_Z * PIXEL);
        m.hoistCage().draw(buffers, cutout, pose.last(), frontLight, 0);
        ItemStack topItem = be.getRecent(0);
        if (!topItem.isEmpty()) {
            int crateLight = active ? frontLight : LightTexture.pack(
                    Math.max(0, LightTexture.block(frontLight) / 2), LightTexture.sky(frontLight));
            pose.pushPose();
            pose.translate(0.35f * PIXEL, 1.0f * PIXEL, -0.2f * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(22f));
            pose.mulPose(Axis.XP.rotationDegrees(-16f));
            float s = 1.4f * PIXEL;
            pose.scale(s, s, s);
            itemRenderer.renderStatic(topItem, ItemDisplayContext.FIXED, crateLight, OverlayTexture.NO_OVERLAY, pose, buffers, level, 10);
            pose.popPose();
        }
        pose.popPose();

        for (float cy = hoistY + 4.7f; cy < 12.1f; cy += 1.35f) {
            pose.pushPose();
            pose.translate(HOIST_X * PIXEL, cy * PIXEL, HOIST_Z * PIXEL);
            m.chainLink().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        // 3. Rotating winch drum + cogwheel
        pose.pushPose();
        pose.translate(WINCH_X * PIXEL, WINCH_Y * PIXEL, WINCH_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(winchDeg));
        m.winch().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 4. Pivoting brass lever arm
        pose.pushPose();
        pose.translate(LEVER_X * PIXEL, LEVER_Y * PIXEL, LEVER_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(leverTilt));
        m.leverArm().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 5. Active cyan status gem on left pillar
        if (active) {
            pose.pushPose();
            pose.translate(15.0f * PIXEL, 8.5f * PIXEL, -0.05f * PIXEL);
            m.gemGlow().draw(buffers, cutout, pose.last(), LightTexture.FULL_BRIGHT, 0);
            pose.popPose();
        }

        // 6. Sloped console: 3 recent item previews
        int itemLight = active ? LightTexture.FULL_BRIGHT : frontLight;
        pose.pushPose();
        pose.translate(CONSOLE_PIVOT_X * PIXEL, CONSOLE_PIVOT_Y * PIXEL, CONSOLE_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(CONSOLE_TILT_DEG));
        for (int slot = 0; slot < TerminalBlockEntity.MAX_RECENT; slot++) {
            ItemStack stack = be.getRecent(slot);
            if (stack.isEmpty()) {
                continue;
            }
            pose.pushPose();
            pose.translate((WINDOW_X[slot] - CONSOLE_PIVOT_X) * PIXEL,
                    (WINDOW_Y - CONSOLE_PIVOT_Y) * PIXEL,
                    (WINDOW_Z - CONSOLE_PIVOT_Z) * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(180f));
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            float s = 1.45f * PIXEL;
            pose.scale(s, s, 0.004f);
            itemRenderer.renderStatic(stack, ItemDisplayContext.GUI, itemLight, OverlayTexture.NO_OVERLAY, pose, buffers, level, slot);
            pose.popPose();
        }
        pose.popPose();

        // 7. Original living CopperGolemPuppet operator standing on deck inside enclosed booth
        float armOffset = leverPull * 0.28f;
        float bob = active ? Mth.sin(time * 0.08f) * 0.02f : 0f;
        float headYaw = active ? (0.24f + Mth.sin(time * 0.04f) * 0.14f) : 0.15f;
        CopperGolemPuppet.Arms arms = active
                ? new CopperGolemPuppet.Arms(-1.05f + armOffset, 0.25f, -1.15f + armOffset, 0.10f, headYaw)
                : new CopperGolemPuppet.Arms(-0.45f, 0.12f, -0.50f, -0.10f, 0.15f);
        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(active ? time * 0.1f : 0f, false, false,
                active ? (0.08f + leverPull * 0.18f + bob) : 0.15f);
        CopperGolemPuppet.render(pose, buffers, frontLight, GOLEM_POS, GOLEM_FWD, UP, 0.24f, anim, 0, null, arms);

        pose.popPose();
    }
}
