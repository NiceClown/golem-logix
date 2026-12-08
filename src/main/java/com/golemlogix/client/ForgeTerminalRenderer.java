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
 * Native 16x16 Dark Occult-Victorian renderer for {@code golem_logix:crafting_terminal}:
 * original living {@link CopperGolemPuppet} smith wielding a forged hammer inside the enclosed forge booth
 * with 3-strike craft swing and glowing 1x1x1 cryo-spark bursts, rotating 16x16 aged-brass drive cogwheel
 * on the right flank, live 3x3 {@code craftGrid[0..8]} items on the 9x9 workbench inlay, and {@code recent[0]}
 * on the mini-anvil.
 */
public final class ForgeTerminalRenderer {
    private static final ResourceLocation J16_BRASS = modBlock("j16_brass");
    private static final ResourceLocation J16_IRON = modBlock("j16_iron");
    private static final ResourceLocation J16_WALNUT = modBlock("j16_walnut");
    private static final ResourceLocation J16_FROST_GLOW = modBlock("j16_frost_glow");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BRIGHT_CYAN = 0xFF76ECFA;
    private static final float CRAFT_ANIM_TICKS = 45f;

    // 3x3 crafting grid inlay centers on lowered counter top [1,7,1]..[15,8,10] (x=6..15, z=1..10)
    private static final float[] GRID_COL_X = {13.0f, 10.0f, 7.0f};
    private static final float[] GRID_ROW_Z = {8.0f, 5.0f, 2.0f};
    private static final float GRID_ITEM_Y = 8.12f;

    // Mini-anvil workpiece center & spark burst origin (mini-anvil top at y=10)
    private static final float ANVIL_X = 3.5f, ANVIL_Y = 10.12f, ANVIL_Z = 4.5f;
    // Right-side aged-brass drive cogwheel alcove
    private static final float GEAR_X = 1.5f, GEAR_Y = 10.5f, GEAR_Z = 10.0f;
    // Original CopperGolemPuppet smith standing cleanly at y=7.5 behind y=8 bench, torso & hammer fully visible under y=14 roof
    private static final Vector3f SMITH_POS = new Vector3f(7.5f * PIXEL, 7.5f * PIXEL, 10.8f * PIXEL);
    private static final Vector3f SMITH_FWD = new Vector3f(-0.34f, 0f, -0.940f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private record Meshes(int atlasEpoch,
                          Baked driveGear,
                          Baked hammer,
                          Baked sparkCube) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private ForgeTerminalRenderer() {
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    Baked.bake((vc, p) -> bakeCogwheelX(vc, p, J16_BRASS, J16_IRON, 2.2f, 1.0f)),
                    Baked.bake(ForgeTerminalRenderer::bakeHammer),
                    Baked.bake(ForgeTerminalRenderer::bakeSparkCube)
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

    private static void bakeHammer(VertexConsumer vc, PoseStack pose) {
        // Baked in CopperGolemPuppet right-hand space (-Z points forward/up during arm swing)
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.8f, -0.6f, -9.0f, 0.8f, 0.6f, 1.8f, J16_WALNUT, WHITE, 0);
        box(vc, p, -1.5f, -2.5f, -10.6f, 1.5f, 2.5f, -7.4f, J16_IRON, WHITE, 0);
        box(vc, p, -1.6f, -2.6f, -9.5f, 1.6f, 2.6f, -8.5f, J16_BRASS, WHITE, 0);
    }

    private static void bakeSparkCube(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -0.45f, -0.45f, -0.45f, 0.45f, 0.45f, 0.45f,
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

        // 3 rhythmic forging strikes over 45 ticks after a completed craft
        float age = (gameTime - be.lastCraftGameTime) + partialTick;
        boolean crafting = age >= 0f && age < CRAFT_ANIM_TICKS;
        float strikeSwing = 0f;
        float sparkBurst = 0f;
        if (crafting) {
            float sub = (age % 15f) / 15f;
            if (sub < 0.40f) {
                strikeSwing = -smoothstep(sub / 0.40f);
            } else if (sub < 0.60f) {
                float drop = (sub - 0.40f) / 0.20f;
                strikeSwing = -1f + 1.45f * drop * drop;
            } else {
                float recover = (sub - 0.60f) / 0.40f;
                strikeSwing = 0.45f * (1f - smoothstep(recover));
                sparkBurst = recover < 0.65f ? 1f - (recover / 0.65f) : 0f;
            }
        }

        float gearSpeed = crafting ? 3.5f : (active ? 0.70f : 0f);
        float gearDeg = time * gearSpeed + (crafting ? age * 4.5f : 0f);

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();
        var itemRenderer = Minecraft.getInstance().getItemRenderer();

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Rotating aged-brass drive cogwheel on right side alcove
        pose.pushPose();
        pose.translate(GEAR_X * PIXEL, GEAR_Y * PIXEL, GEAR_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(gearDeg));
        m.driveGear().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 2. Original living CopperGolemPuppet smith holding forged hammer behind anvil & workbench
        float idleSwing = active ? Mth.sin(time * 0.09f) * 0.08f : 0f;
        float rightX = crafting ? (-1.05f + strikeSwing * 0.72f) : (active ? (-0.95f + idleSwing) : -0.45f);
        float leftX = crafting ? (-0.85f + Mth.clamp(strikeSwing, 0f, 0.3f) * 0.25f) : (active ? -0.75f : -0.40f);
        float headYaw = crafting ? (-0.18f - strikeSwing * 0.10f) : (active ? (-0.12f + Mth.sin(time * 0.05f) * 0.14f) : -0.08f);
        float bow = crafting ? (0.18f + Math.max(0f, strikeSwing) * 0.26f) : (active ? 0.10f : 0.14f);

        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                rightX, 0.16f, leftX, -0.14f, headYaw,
                p -> m.hammer().draw(buffers, cutout, p.last(), frontLight, 0),
                null
        );
        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(active ? time * 0.1f : 0f, false, false, bow);
        CopperGolemPuppet.render(pose, buffers, frontLight, SMITH_POS, SMITH_FWD, UP, 0.24f, anim, 0, null, arms);

        // 3. Chunky glowing cyan spark cubes on hammer impact
        if (sparkBurst > 0.01f && active) {
            float travel = 1f - sparkBurst;
            for (int i = 0; i < 5; i++) {
                float angle = (i * 72f + age * 14f) * Mth.DEG_TO_RAD;
                float dist = (0.4f + travel * 1.8f) * PIXEL;
                float dx = Mth.cos(angle) * dist;
                float dz = Mth.sin(angle) * dist;
                float dy = (0.3f + travel * 1.5f - travel * travel * 1.0f) * PIXEL;
                float s = 0.35f + 0.65f * sparkBurst;
                pose.pushPose();
                pose.translate(ANVIL_X * PIXEL + dx, ANVIL_Y * PIXEL + dy, ANVIL_Z * PIXEL + dz);
                pose.scale(s, s, s);
                m.sparkCube().draw(buffers, cutout, pose.last(), LightTexture.FULL_BRIGHT, 0);
                pose.popPose();
            }
        }

        // 4. Live 3D miniature craftGrid[0..8] items on the 3x3 crafting inlay
        int itemLight = active ? LightTexture.FULL_BRIGHT : frontLight;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slot = row * 3 + col;
                ItemStack stack = be.getCraftSlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                pose.pushPose();
                pose.translate(GRID_COL_X[col] * PIXEL, GRID_ITEM_Y * PIXEL, GRID_ROW_Z[row] * PIXEL);
                pose.mulPose(Axis.YP.rotationDegrees(180f));
                pose.mulPose(Axis.XP.rotationDegrees(-90f));
                float s = 2.0f * PIXEL;
                pose.scale(s, s, 0.004f);
                itemRenderer.renderStatic(stack, ItemDisplayContext.GUI, itemLight, OverlayTexture.NO_OVERLAY, pose, buffers, level, 20 + slot);
                pose.popPose();
            }
        }

        // 5. Recent output item resting on the mini-anvil
        ItemStack crafted = be.getRecent(0);
        if (!crafted.isEmpty()) {
            pose.pushPose();
            pose.translate(ANVIL_X * PIXEL, ANVIL_Y * PIXEL, ANVIL_Z * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(180f));
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            float s = 2.4f * PIXEL;
            pose.scale(s, s, 0.004f);
            itemRenderer.renderStatic(crafted, ItemDisplayContext.GUI, itemLight, OverlayTexture.NO_OVERLAY, pose, buffers, level, 30);
            pose.popPose();
        }

        pose.popPose();
    }
}
