package com.golemlogix.client;

import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.blocks.ReelRewinderBlock;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;

/**
 * Native 16x16 Dark Occult-Victorian BlockEntityRenderer for {@code golem_logix:copper_reel_rewinder}:
 * <ul>
 *   <li>Two chunky 4x1x4-texel dark-copper/aged-brass cross-reels spinning on the -22.5 deg slanted tape deck with glowing cyan tape cores.</li>
 *   <li>Rear rotating 1x1-texel aged-brass L-crank handle atop the gearbox housing.</li>
 *   <li>Original living {@link CopperGolemPuppet} perched behind the crank turning it (distance-culled).</li>
 *   <li>Chunky 8x2x3-texel dark-copper/aged-brass cassette sliding out of the front slot bezel with two 2x1 glowing tape windows.</li>
 * </ul>
 */
public class ReelRewinderRenderer implements BlockEntityRenderer<ReelRewinderBlockEntity> {
    private static final ResourceLocation J16_COPPER = modBlock("j16_copper");
    private static final ResourceLocation J16_BRASS = modBlock("j16_brass");
    private static final ResourceLocation J16_FROST_GLOW = modBlock("j16_frost_glow");
    private static final ResourceLocation REEL = modBlock("rew16_reel");
    private static final ResourceLocation HUB = modBlock("rew16_hub");
    private static final ResourceLocation RIM = modBlock("rew16_rim");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int DIM_CYAN = 0xFF285866;
    private static final int BRIGHT_CYAN = 0xFF76ECFA;
    private static final int CYAN_FLUID = 0xFF4CAEFF;

    private static final float DECK_PIVOT_X = 8.0f, DECK_PIVOT_Y = 8.0f, DECK_PIVOT_Z = 1.0f;
    private static final float DECK_SLOPE_DEG = -22.5f;
    private static final float LEFT_REEL_X = 4.5f, RIGHT_REEL_X = 11.5f, REEL_Y = 10.0f, REEL_Z = 6.5f;
    private static final float CRANK_X = 8.0f, CRANK_Y = 12.0f, CRANK_Z = 11.5f;
    private static final Vector3f GOLEM_POS = new Vector3f(8.0f * PIXEL, 12.0f * PIXEL, 13.7f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(0f, 0f, -1f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;

    public ReelRewinderRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void clearBaked() {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public AABB getRenderBoundingBox(ReelRewinderBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 0.3, p.getY(), p.getZ() - 0.3, p.getX() + 1.3, p.getY() + 1.5, p.getZ() + 1.3);
    }

    @Override
    public void render(ReelRewinderBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(ReelRewinderBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(ReelRewinderBlock.FACING);
        boolean powered = state.hasProperty(GolemProperties.ACTIVE) && state.getValue(GolemProperties.ACTIVE);
        int light = MachineParts.frontLight(level, be.getBlockPos(), facing);

        float angle = Mth.lerp(partialTick, be.reelAnglePrev, be.reelAngle);
        float work = Mth.lerp(partialTick, be.workMixPrev, be.workMix);
        float slide = Mth.lerp(partialTick, be.ejectSlidePrev, be.ejectSlide);
        float time = ((level.getGameTime() + Math.floorMod(be.getBlockPos().asLong(), 47L)) % 72000L) + partialTick;

        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 0.75f, 0.5f) < CREW_SIGHT_SQ;
        boolean showTape = be.clientHasActive || work > 0.05f;
        int glowColor = !powered ? DIM_CYAN : (be.clientFluidDisk ? CYAN_FLUID : BRIGHT_CYAN);
        int glowLight = powered ? LightTexture.FULL_BRIGHT : light;

        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutout());

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Two chunky 4x1x4-texel dark-copper/aged-brass cross-reels on the -22.5 deg slanted tape deck
        pose.pushPose();
        pose.translate(DECK_PIVOT_X * PIXEL, DECK_PIVOT_Y * PIXEL, DECK_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(DECK_SLOPE_DEG));
        pose.translate(-DECK_PIVOT_X * PIXEL, -DECK_PIVOT_Y * PIXEL, -DECK_PIVOT_Z * PIXEL);

        drawReel(pose, vc, LEFT_REEL_X, REEL_Y, REEL_Z, angle, showTape, glowColor, light, glowLight);
        drawReel(pose, vc, RIGHT_REEL_X, REEL_Y, REEL_Z, angle, showTape, glowColor, light, glowLight);

        pose.popPose();

        // 2. Rear rotating chunky 1x1-texel aged-brass L-crank handle atop the gearbox
        pose.pushPose();
        pose.translate(CRANK_X * PIXEL, CRANK_Y * PIXEL, CRANK_Z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(-angle * 0.85f));
        PoseStack.Pose cp = pose.last();
        box(vc, cp, -0.5f, 0.0f, -0.5f, 0.5f, 2.0f, 0.5f, J16_BRASS, WHITE, light);
        box(vc, cp, -2.0f, 2.0f, -0.5f, 0.5f, 3.0f, 0.5f, J16_BRASS, WHITE, light);
        box(vc, cp, -2.0f, 3.0f, -0.5f, -1.0f, 4.5f, 0.5f, J16_COPPER, WHITE, light);
        pose.popPose();

        // 3. Original living CopperGolemPuppet perched behind the crank turning it (culled beyond 36 blocks)
        if (showCrew) {
            float crankRad = -angle * 0.85f * Mth.DEG_TO_RAD;
            float amp = 0.08f + 0.24f * work;
            float sway = Mth.sin(crankRad) * amp;
            float reach = Mth.cos(crankRad) * amp;
            CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                    -1.15f + reach, 0.14f + sway * 0.4f,
                    -1.15f - reach, -0.14f - sway * 0.4f,
                    Mth.sin(time * 0.04f) * 0.10f + sway * 0.25f
            );
            CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(
                    time * 0.12f, false, false, 0.18f + 0.14f * work + Math.abs(sway) * 0.15f);
            CopperGolemPuppet.render(pose, buffers, light, GOLEM_POS, GOLEM_FWD, UP, 0.28f, anim, 0, null, arms);
        }

        // 4. Chunky 8x2x3-texel dark-copper & aged-brass cassette sliding out of the front slot (x=4..12, y=3..5)
        if (slide > 0.02f) {
            pose.pushPose();
            pose.translate(0.0f, 0.0f, (-2.6f * slide) * PIXEL);
            PoseStack.Pose kp = pose.last();
            box(vc, kp, 4.0f, 3.0f, 0.6f, 12.0f, 5.0f, 3.6f, J16_COPPER, WHITE, light);
            box(vc, kp, 3.96f, 2.96f, 0.55f, 5.0f, 5.04f, 1.55f, J16_BRASS, WHITE, light);
            box(vc, kp, 11.0f, 2.96f, 0.55f, 12.04f, 5.04f, 1.55f, J16_BRASS, WHITE, light);
            box(vc, kp, 7.0f, 3.5f, 0.2f, 9.0f, 4.5f, 0.6f, J16_BRASS, WHITE, light);
            box(vc, kp, 5.0f, 5.0f, 1.3f, 7.0f, 5.14f, 2.3f, J16_FROST_GLOW, glowColor, glowLight);
            box(vc, kp, 9.0f, 5.0f, 1.3f, 11.0f, 5.14f, 2.3f, J16_FROST_GLOW, glowColor, glowLight);
            pose.popPose();
        }

        pose.popPose();
    }

    private static void drawReel(PoseStack pose, VertexConsumer vc, float cx, float cy, float cz,
                                 float angleDeg, boolean showTape, int glowColor, int light, int glowLight) {
        pose.pushPose();
        pose.translate(cx * PIXEL, cy * PIXEL, cz * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(angleDeg));
        PoseStack.Pose rp = pose.last();
        // Thin copper reel flanges and a recessed centre band. Keep the spokes legible at rest.
        box(vc, rp, -2.15f, 0.04f, -1.35f, 2.15f, 0.40f, 1.35f, REEL, WHITE, light);
        box(vc, rp, -1.35f, 0.04f, -2.15f, 1.35f, 0.40f, -1.35f, REEL, WHITE, light);
        box(vc, rp, -1.35f, 0.04f, 1.35f, 1.35f, 0.40f, 2.15f, REEL, WHITE, light);
        box(vc, rp, -1.38f, 0.40f, -1.38f, 1.38f, 0.82f, 1.38f,
                showTape ? J16_FROST_GLOW : HUB, showTape ? glowColor : WHITE, showTape ? glowLight : light);
        box(vc, rp, -1.98f, 0.82f, -0.4f, 1.98f, 1.15f, 0.4f, RIM, WHITE, light);
        box(vc, rp, -0.4f, 0.82f, -1.98f, 0.4f, 1.15f, -0.4f, RIM, WHITE, light);
        box(vc, rp, -0.4f, 0.82f, 0.4f, 0.4f, 1.15f, 1.98f, RIM, WHITE, light);
        box(vc, rp, -0.64f, 1.15f, -0.64f, 0.64f, 1.54f, 0.64f, REEL, WHITE, light);
        pose.popPose();
    }
}
