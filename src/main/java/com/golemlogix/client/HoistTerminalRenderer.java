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
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Dynamic renderer for the Mine Hoist Storage Access ({@code golem_logix:analog_terminal}):
 * rotating shaft pulley, vertical hoist cage + wooden crate + chain strip, rotating winch drum & brass gear,
 * console gear dial, pivoting lever arm, miniature Copper Golem operator, active status/highlight glow,
 * 3 sloped console display windows ({@code recent[0..2]}), and 2 tilted copies of {@code recent[0]} in the crate.
 */
public final class HoistTerminalRenderer {
    private static final ResourceLocation COPPER = modBlock("hoist_copper_clean");
    private static final ResourceLocation WALNUT = modBlock("hoist_walnut");
    private static final ResourceLocation BRASS = modBlock("hoist_brass_clean");
    private static final ResourceLocation IRON = modBlock("hoist_iron");
    private static final ResourceLocation CHAIN = modBlock("hoist_chain");
    private static final ResourceLocation GEM_ON = modBlock("hoist_gem_on");
    private static final ResourceLocation GEM_OFF = modBlock("hoist_gem_off");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int CYAN_FRAME_COLOR = 0xFF54E8FF;
    private static final int INACTIVE_ITEM_TINT = 0xFF889498;
    private static final float ORDER_ANIM_TICKS = 40f;

    /** Shaft pulley center (pixels, NORTH orientation). */
    private static final float PULLEY_X = 11.3f, PULLEY_Y = 12.75f, PULLEY_Z = 2.10f;
    /** Hoist cage dock position and travel (pixels). */
    private static final float HOIST_X = 11.25f, HOIST_DOCK_Y = 1.85f, HOIST_Z = 3.90f, HOIST_MAX_LIFT = 3.8f;
    /** Winch drum + brass gear center in upper right bay (pixels, clear of rear Cryo-Source conduit tube). */
    private static final float WINCH_X = 4.65f, WINCH_Y = 11.9f, WINCH_Z = 10.6f;
    /** Sloped console rotation pivot and angle (matches Terminals.java). */
    private static final float CONSOLE_PIVOT_X = 4.125f, CONSOLE_PIVOT_Y = 3.7f, CONSOLE_PIVOT_Z = 3.6f;
    private static final float CONSOLE_TILT_DEG = -22.5f;
    /** Console window item centers (pre-rotation pixels): recent[0] center, recent[1] viewer's right, recent[2] viewer's left. */
    private static final float[] WINDOW_X = {4.125f, 1.975f, 6.275f};
    private static final float WINDOW_Y = 4.42f, WINDOW_Z = 4.90f;
    /** Console gear dial center (pre-rotation pixels, bottom-left of console). */
    private static final float DIAL_X = 6.3f, DIAL_Y = 4.55f, DIAL_Z = 2.0f;
    /** Lever pivot at front-left of operator deck (pixels). */
    private static final float LEVER_X = 6.7f, LEVER_Y = 8.0f, LEVER_Z = 6.0f;

    private static final Vector3f GOLEM_POS = new Vector3f(5.0f * PIXEL, 7.5f * PIXEL, 7.35f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(0.30f, 0f, -0.954f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private record Meshes(int atlasEpoch,
                          Baked pulley,
                          Baked hoistCage,
                          Baked chainLink,
                          Baked winch,
                          Baked consoleDial,
                          Baked leverArm,
                          Baked highlightFrame,
                          Baked gemGlow,
                          Baked gemDim) {
    }

    private static Meshes meshes;

    private HoistTerminalRenderer() {
    }

    public static void clearBaked() {
        meshes = null;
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
                    Baked.bake(HoistTerminalRenderer::bakeConsoleDial),
                    Baked.bake(HoistTerminalRenderer::bakeLeverArm),
                    Baked.bake(HoistTerminalRenderer::bakeHighlightFrame),
                    Baked.bake(HoistTerminalRenderer::bakeGemGlow),
                    Baked.bake(HoistTerminalRenderer::bakeGemDim)
            );
        }
        return meshes;
    }

    private static void bakePulley(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        for (int i = 0; i < 8; i++) {
            float dz = (i % 2 == 0) ? 0.35f : 0.31f;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 45f));
            box(vc, pose.last(), -0.58f, 0.95f, -dz, 0.58f, 1.38f, dz, brass, WHITE, 0);
            if (i % 2 == 0) {
                box(vc, pose.last(), -0.18f, 0.25f, -0.15f, 0.18f, 0.95f, 0.15f, brass, WHITE, 0);
            }
            pose.popPose();
        }
        box(vc, pose.last(), -0.52f, -0.52f, -0.45f, 0.52f, 0.52f, 0.45f, iron, WHITE, 0);
        box(vc, pose.last(), -0.28f, -0.28f, -0.52f, 0.28f, 0.28f, 0.52f, brass, WHITE, 0);
    }

    private static void bakeHoistCage(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite walnut = sprite(WALNUT);
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite copper = sprite(COPPER);
        TextureAtlasSprite iron = sprite(IRON);

        // Wooden crate (floor + 4 walls + brass corner brackets)
        box(vc, p, -1.40f, 0.0f, -1.40f, 1.40f, 0.35f, 1.40f, walnut, WHITE, 0);
        box(vc, p, -1.40f, 0.35f, -1.40f, 1.40f, 1.60f, -1.10f, walnut, WHITE, 0);
        box(vc, p, -1.40f, 0.35f, 1.10f, 1.40f, 1.60f, 1.40f, walnut, WHITE, 0);
        box(vc, p, -1.40f, 0.35f, -1.10f, -1.10f, 1.60f, 1.10f, walnut, WHITE, 0);
        box(vc, p, 1.10f, 0.35f, -1.10f, 1.40f, 1.60f, 1.10f, walnut, WHITE, 0);
        for (float cx : new float[]{-1.45f, 1.15f}) {
            for (float cz : new float[]{-1.45f, 1.15f}) {
                box(vc, p, cx, -0.02f, cz, cx + 0.30f, 1.65f, cz + 0.30f, brass, WHITE, 0);
            }
        }

        // Copper/iron overhead hoist cage frame + triangular bridle
        for (float sx : new float[]{-1.50f, 1.24f}) {
            for (float sz : new float[]{-1.50f, 1.24f}) {
                box(vc, p, sx, 1.65f, sz, sx + 0.26f, 3.55f, sz + 0.26f, copper, WHITE, 0);
            }
        }
        box(vc, p, -1.55f, 3.55f, -1.55f, 1.55f, 3.85f, -1.25f, copper, WHITE, 0);
        box(vc, p, -1.55f, 3.55f, 1.25f, 1.55f, 3.85f, 1.55f, copper, WHITE, 0);
        box(vc, p, -1.55f, 3.55f, -1.25f, -1.25f, 3.85f, 1.25f, copper, WHITE, 0);
        box(vc, p, 1.25f, 3.55f, -1.25f, 1.55f, 3.85f, 1.25f, copper, WHITE, 0);
        limb(vc, pose, -1.35f, 3.70f, 0.0f, 0.0f, 4.58f, 0.0f, 0.26f, COPPER, 0);
        limb(vc, pose, 1.35f, 3.70f, 0.0f, 0.0f, 4.58f, 0.0f, 0.26f, COPPER, 0);
        box(vc, p, -0.32f, 4.45f, -0.32f, 0.32f, 4.85f, 0.32f, iron, WHITE, 0);
    }

    private static void bakeChainLink(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite chain = sprite(CHAIN);
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.26f, 0.0f, -0.14f, -0.10f, 0.72f, 0.14f, chain, WHITE, 0);
        box(vc, p, 0.10f, 0.0f, -0.14f, 0.26f, 0.72f, 0.14f, chain, WHITE, 0);
        box(vc, p, -0.14f, 0.56f, -0.14f, 0.14f, 0.76f, 0.14f, chain, WHITE, 0);
        box(vc, p, -0.14f, 0.62f, -0.26f, 0.14f, 1.34f, -0.10f, chain, WHITE, 0);
        box(vc, p, -0.14f, 0.62f, 0.10f, 0.14f, 1.34f, 0.26f, chain, WHITE, 0);
        box(vc, p, -0.14f, 1.18f, -0.14f, 0.14f, 1.38f, 0.14f, chain, WHITE, 0);
    }

    private static void bakeWinch(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite iron = sprite(IRON);
        TextureAtlasSprite copper = sprite(COPPER);
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite chain = sprite(CHAIN);

        // Axle
        box(vc, pose.last(), -2.85f, -0.34f, -0.34f, 2.75f, 0.34f, 0.34f, iron, WHITE, 0);
        // 8-sided coiled chain cylinder + copper end flanges (alternating X inset avoids overlap flicker)
        for (int f = 0; f < 8; f++) {
            float dx = (f % 2 == 0) ? 0f : 0.025f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(f * 45f));
            box(vc, pose.last(), -1.65f + dx, 1.05f, -0.72f, 1.65f - dx, 1.60f, 0.72f, chain, WHITE, 0);
            box(vc, pose.last(), -1.95f + dx, 0.80f, -0.82f, -1.67f + dx, 1.85f, 0.82f, copper, WHITE, 0);
            box(vc, pose.last(), 1.67f - dx, 0.80f, -0.82f, 1.95f - dx, 1.85f, 0.82f, copper, WHITE, 0);
            pose.popPose();
        }
        // 12-tooth brass drive gear on right (-X) side of winch (teeth strictly inset from disc faces)
        box(vc, pose.last(), -2.55f, -1.65f, -1.65f, -2.05f, 1.65f, 1.65f, brass, WHITE, 0);
        for (int t = 0; t < 12; t++) {
            float tx = (t % 2 == 0) ? 0.03f : 0.06f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(t * 30f));
            box(vc, pose.last(), -2.55f + tx, 1.60f, -0.28f, -2.05f - tx, 2.10f, 0.28f, brass, WHITE, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -2.75f, -0.48f, -0.48f, -1.95f, 0.48f, 0.48f, iron, WHITE, 0);
    }

    private static void bakeConsoleDial(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        box(vc, pose.last(), -0.55f, 0.0f, -0.55f, 0.55f, 0.32f, 0.55f, brass, WHITE, 0);
        for (int t = 0; t < 8; t++) {
            float inset = (t % 2 == 0) ? 0.02f : 0.05f;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(t * 45f));
            box(vc, pose.last(), -0.18f, inset, 0.52f, 0.18f, 0.32f - inset, 0.82f, brass, WHITE, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -0.20f, 0.32f, -0.20f, 0.20f, 0.46f, 0.20f, iron, WHITE, 0);
    }

    private static void bakeLeverArm(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        box(vc, p, -0.22f, 0.0f, -0.22f, 0.22f, 2.35f, 0.22f, brass, WHITE, 0);
        box(vc, p, -0.62f, 2.15f, -0.28f, 0.62f, 2.65f, 0.28f, iron, WHITE, 0);
    }

    private static void bakeHighlightFrame(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite gem = sprite(GEM_ON);
        box(vc, p, -1.08f, 0.0f, -1.12f, 1.08f, 0.08f, -0.96f, gem, CYAN_FRAME_COLOR, LightTexture.FULL_BRIGHT);
        box(vc, p, -1.08f, 0.0f, 0.96f, 1.08f, 0.08f, 1.12f, gem, CYAN_FRAME_COLOR, LightTexture.FULL_BRIGHT);
        box(vc, p, -1.08f, 0.0f, -0.96f, -0.92f, 0.08f, 0.96f, gem, CYAN_FRAME_COLOR, LightTexture.FULL_BRIGHT);
        box(vc, p, 0.92f, 0.0f, -0.96f, 1.08f, 0.08f, 0.96f, gem, CYAN_FRAME_COLOR, LightTexture.FULL_BRIGHT);
    }

    private static void bakeGemGlow(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite on = sprite(GEM_ON);
        box(vc, pose.last(), -0.50f, -0.50f, -0.02f, 0.50f, 0.50f, 0.04f, on, WHITE, LightTexture.FULL_BRIGHT);
    }

    private static void bakeGemDim(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite off = sprite(GEM_OFF);
        box(vc, pose.last(), -0.52f, -0.52f, -0.03f, 0.52f, 0.52f, 0.04f, off, WHITE, 0);
    }

    public static void render(TerminalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                              int light, Direction facing, boolean active) {
        if (be.getLevel() == null) {
            return;
        }
        long gameTime = be.getLevel().getGameTime();
        float time = (gameTime % 72000L) + partialTick;
        int frontLight = MachineParts.frontLight(be.getLevel(), be.getBlockPos(), facing);

        // Compute hoist animation state (40-tick lift + settle curve when an order arrives)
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
        float dialDeg = hoistFrac * 120f + (active ? time * 0.55f : 0f);
        float leverTilt = -22f + leverPull * 34f + (active ? Mth.sin(time * 0.08f) * 2.0f : 0f);

        Meshes m = meshes();
        RenderType cutout = RenderType.cutout();

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Pulley wheel (rotates around Z on shaft crossbeam)
        pose.pushPose();
        pose.translate(PULLEY_X * PIXEL, PULLEY_Y * PIXEL, PULLEY_Z * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(wheelDeg));
        m.pulley().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 2. Hoist cage + crate + dynamic chain link strip + 2 tilted copies of recent[0]
        pose.pushPose();
        pose.translate(HOIST_X * PIXEL, hoistY * PIXEL, HOIST_Z * PIXEL);
        m.hoistCage().draw(buffers, cutout, pose.last(), frontLight, 0);
        ItemStack topItem = be.getRecent(0);
        if (!topItem.isEmpty()) {
            renderCrateItems(buffers, pose, be, topItem, active ? frontLight : LightTexture.pack(
                    Math.max(0, LightTexture.block(frontLight) / 2), LightTexture.sky(frontLight)));
        }
        pose.popPose();

        float chainBottomY = hoistY + 4.65f;
        for (float cy = chainBottomY; cy < 11.9f; cy += 1.24f) {
            pose.pushPose();
            pose.translate(HOIST_X * PIXEL, cy * PIXEL, HOIST_Z * PIXEL);
            m.chainLink().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        // 3. Winch drum + coiled chain + brass gear wheel (rotates around X in open bay)
        pose.pushPose();
        pose.translate(WINCH_X * PIXEL, WINCH_Y * PIXEL, WINCH_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(winchDeg));
        m.winch().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 4. Lever arm pivoting out of deck housing
        pose.pushPose();
        pose.translate(LEVER_X * PIXEL, LEVER_Y * PIXEL, LEVER_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(leverTilt));
        m.leverArm().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 5. Left-pillar center gem active glow / inactive cover
        pose.pushPose();
        pose.translate(14.875f * PIXEL, 9.0f * PIXEL, 0.13f * PIXEL);
        if (active) {
            m.gemGlow().draw(buffers, cutout, pose.last(), LightTexture.FULL_BRIGHT, 0);
        } else {
            m.gemDim().draw(buffers, cutout, pose.last(), frontLight, 0);
        }
        pose.popPose();

        // 6. Sloped console: rotating gear dial, cyan button state, active highlight frame, and 3 window items
        pose.pushPose();
        pose.translate(CONSOLE_PIVOT_X * PIXEL, CONSOLE_PIVOT_Y * PIXEL, CONSOLE_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(CONSOLE_TILT_DEG));

        pose.pushPose();
        pose.translate((DIAL_X - CONSOLE_PIVOT_X) * PIXEL, (DIAL_Y - CONSOLE_PIVOT_Y) * PIXEL, (DIAL_Z - CONSOLE_PIVOT_Z) * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(dialDeg));
        m.consoleDial().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        if (!active) {
            pose.pushPose();
            pose.translate((2.8f - CONSOLE_PIVOT_X) * PIXEL, (4.84f - CONSOLE_PIVOT_Y) * PIXEL, (2.0f - CONSOLE_PIVOT_Z) * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            pose.scale(1.25f, 1.05f, 1f);
            m.gemDim().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        if (!topItem.isEmpty()) {
            pose.pushPose();
            pose.translate(0f, (4.56f - CONSOLE_PIVOT_Y) * PIXEL, (WINDOW_Z - CONSOLE_PIVOT_Z) * PIXEL);
            int frameLight = active ? LightTexture.FULL_BRIGHT : frontLight;
            int frameTint = active ? 0 : INACTIVE_ITEM_TINT;
            m.highlightFrame().draw(buffers, cutout, pose.last(), frameLight, frameTint);
            pose.popPose();
        }

        int itemLight = active ? LightTexture.FULL_BRIGHT : frontLight;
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
            float s = 1.42f * PIXEL;
            pose.scale(s, s, 0.004f);
            Minecraft.getInstance().getItemRenderer().renderStatic(
                    stack, ItemDisplayContext.GUI, itemLight, OverlayTexture.NO_OVERLAY,
                    pose, buffers, be.getLevel(), slot);
            pose.popPose();
        }
        pose.popPose();

        // 7. Miniature Copper Golem operator on deck facing front/lever
        float armOffset = leverPull * 0.28f;
        float bob = active ? Mth.sin(time * 0.08f) * 0.02f : 0f;
        float headYaw = active ? (0.24f + Mth.sin(time * 0.04f) * 0.14f) : 0.15f;
        CopperGolemPuppet.Arms arms = active
                ? new CopperGolemPuppet.Arms(-1.05f + armOffset, 0.25f, -1.15f + armOffset, 0.10f, headYaw)
                : new CopperGolemPuppet.Arms(-0.45f, 0.12f, -0.50f, -0.10f, 0.15f);
        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(active ? time * 0.1f : 0f, false, false,
                active ? (0.08f + leverPull * 0.18f + bob) : 0.15f);
        CopperGolemPuppet.render(pose, buffers, frontLight, GOLEM_POS, GOLEM_FWD, UP, 0.26f, anim, 0, null, arms);

        pose.popPose();
    }

    private static void renderCrateItems(MultiBufferSource buffers, PoseStack pose, TerminalBlockEntity be,
                                         ItemStack stack, int light) {
        // Two miniature copies of recent[0] nestled cleanly inside the wooden hoist crate
        pose.pushPose();
        pose.translate(0.40f * PIXEL, 0.95f * PIXEL, -0.24f * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(24f));
        pose.mulPose(Axis.XP.rotationDegrees(-18f));
        float s = 1.40f * PIXEL;
        pose.scale(s, s, s);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, be.getLevel(), 10);
        pose.popPose();

        pose.pushPose();
        pose.translate(-0.40f * PIXEL, 1.05f * PIXEL, 0.28f * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(-32f));
        pose.mulPose(Axis.XP.rotationDegrees(22f));
        pose.scale(s, s, s);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, be.getLevel(), 11);
        pose.popPose();
    }
}
