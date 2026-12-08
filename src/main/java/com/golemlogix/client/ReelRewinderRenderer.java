package com.golemlogix.client;

import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.blocks.ReelRewinderBlock;
import com.golemlogix.client.render.Baked;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.BRASS;
import static com.golemlogix.client.MachineParts.COPPER;
import static com.golemlogix.client.MachineParts.DARK;
import static com.golemlogix.client.MachineParts.LIGHT_BRASS;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Dynamic 3D BlockEntityRenderer for the Copper Reel Rewinder, aligned directly with the
 * static {@code copper_reel_rewinder} block model (slanted deck origin [8, 7.6, 1.0], angle -22.5 deg):
 * <ul>
 *   <li>Two horizontal spoked copper tape reels spinning on the slanted deck (direction reverses between
 *       {@code REEL_TO_NETWORK} and {@code NETWORK_TO_REEL}) with glowing cyan tape wound beneath the spokes.</li>
 *   <li>Rear brass Z-crank handle rotating atop the gearbox housing.</li>
 *   <li>Miniature goggled copper golem standing at the rear cranking the top brass handle (distance-culled).</li>
 *   <li>Protruding copper/brass magnetic cassette sliding out of the front brass bezel whenever any output slot holds a cassette.</li>
 * </ul>
 */
public class ReelRewinderRenderer implements BlockEntityRenderer<ReelRewinderBlockEntity> {
    private static final ResourceLocation GLOW = mcBlock("white_concrete");

    private static final float DECK_PIVOT_X = 8.0f, DECK_PIVOT_Y = 7.6f, DECK_PIVOT_Z = 1.0f;
    private static final float DECK_SLOPE_DEG = -22.5f;

    private static final float LEFT_REEL_X = 4.4f, RIGHT_REEL_X = 11.6f, REEL_Y = 8.05f, REEL_Z = 8.2f;
    private static final float CRANK_X = 8.0f, CRANK_Y = 12.8f, CRANK_Z = 10.4f;
    private static final Vector3f GOLEM_POS = new Vector3f(8.0f * PIXEL, 12.6f * PIXEL, 13.1f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(0f, 0f, -1f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;
    private static final int CYAN_ON = 0xFF66F4FF;
    private static final int CYAN_FLUID = 0xFF4CAEFF;
    private static final int CYAN_OFF = 0xFF285866;

    private record Meshes(TextureAtlasSprite atlasMark,
                          Baked reel,
                          Baked crank,
                          Baked cassette) {
    }

    private static Meshes meshes;

    public ReelRewinderRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void clearBaked() {
        meshes = null;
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

    private static Meshes meshes() {
        TextureAtlasSprite mark = sprite(COPPER);
        if (meshes == null || meshes.atlasMark() != mark) {
            meshes = new Meshes(
                    mark,
                    Baked.bake(ReelRewinderRenderer::bakeReel),
                    Baked.bake(ReelRewinderRenderer::bakeCrank),
                    Baked.bake(ReelRewinderRenderer::bakeCassette)
            );
        }
        return meshes;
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
        int glowColor = !powered ? CYAN_OFF : (be.clientFluidDisk ? CYAN_FLUID : CYAN_ON);
        int glowLight = powered ? LightTexture.FULL_BRIGHT : light;

        Meshes baked = meshes();
        RenderType cutout = RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer vc = buffers.getBuffer(cutout);

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Two spoked copper tape reels spinning on the slanted deck (-22.5 deg around [8, 7.6, 1.0])
        pose.pushPose();
        pose.translate(DECK_PIVOT_X * PIXEL, DECK_PIVOT_Y * PIXEL, DECK_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(DECK_SLOPE_DEG));
        pose.translate(-DECK_PIVOT_X * PIXEL, -DECK_PIVOT_Y * PIXEL, -DECK_PIVOT_Z * PIXEL);

        boolean showTape = be.clientHasActive || work > 0.05f;
        renderReel(pose, buffers, cutout, baked.reel(), LEFT_REEL_X, REEL_Y, REEL_Z, angle, showTape, glowColor, light, glowLight);
        renderReel(pose, buffers, cutout, baked.reel(), RIGHT_REEL_X, REEL_Y, REEL_Z, angle, showTape, glowColor, light, glowLight);

        pose.popPose();

        // 2. Rear rotating brass Z-crank handle atop the gearbox
        pose.pushPose();
        pose.translate(CRANK_X * PIXEL, CRANK_Y * PIXEL, CRANK_Z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(-angle * 0.85f));
        baked.crank().draw(buffers, cutout, pose.last(), light, 0);
        pose.popPose();

        // 3. Miniature goggled copper golem standing at the rear cranking the handle (culled beyond 36 blocks)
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
            CopperGolemPuppet.render(pose, buffers, light, GOLEM_POS, GOLEM_FWD, UP, 0.30f, anim, 0, null, arms);
        }

        // 4. Protruding finished cassette sliding out of the front brass bezel (X 4.1..11.9, Y 3.1..4.7, Z -2.0..1.3)
        if (slide > 0.02f) {
            pose.pushPose();
            pose.translate(0f, 0f, (-2.8f * slide) * PIXEL);
            baked.cassette().draw(buffers, cutout, pose.last(), light, 0);
            PoseStack.Pose cp = pose.last();
            box(vc, cp, 5.1f, 4.65f, 1.35f, 7.0f, 4.78f, 2.85f, GLOW, glowColor, glowLight);
            box(vc, cp, 9.0f, 4.65f, 1.35f, 10.9f, 4.78f, 2.85f, GLOW, glowColor, glowLight);
            pose.popPose();
        }

        pose.popPose();
    }

    private static void renderReel(PoseStack pose, MultiBufferSource buffers, RenderType cutout, Baked reel,
                                   float cx, float cy, float cz, float angleDeg, boolean hasTape,
                                   int glowColor, int light, int glowLight) {
        pose.pushPose();
        pose.translate(cx * PIXEL, cy * PIXEL, cz * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(angleDeg));
        reel.draw(buffers, cutout, pose.last(), light, 0);
        if (hasTape) {
            VertexConsumer vc = buffers.getBuffer(cutout);
            PoseStack.Pose rp = pose.last();
            box(vc, rp, -1.65f, 0.10f, -1.65f, 1.65f, 0.72f, 1.65f, GLOW, glowColor, glowLight);
        }
        pose.popPose();
    }

    private static void bakeReel(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.60f, 0.0f, -0.60f, 0.60f, 1.45f, 0.60f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, -0.95f, 0.0f, -0.95f, 0.95f, 1.05f, 0.95f, COPPER, WHITE, 0);
        for (int i = 0; i < 8; i++) {
            float dy = (i % 2 == 0) ? 0.0f : 0.02f;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 45.0f));
            PoseStack.Pose sp = pose.last();
            box(vc, sp, -0.95f, 0.0f + dy, 1.78f, 0.95f, 1.08f - dy, 2.30f, COPPER, WHITE, 0);
            if (i % 2 == 0) {
                box(vc, sp, -0.26f, 0.15f, 0.85f, 0.26f, 0.98f, 1.88f, COPPER, WHITE, 0);
            }
            pose.popPose();
        }
    }

    private static void bakeCrank(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.40f, 0.0f, -0.40f, 0.40f, 1.50f, 0.40f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, -1.40f, 1.20f, -0.40f, 0.50f, 1.90f, 0.40f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, -1.40f, 1.90f, -0.40f, -0.60f, 2.95f, 0.40f, BRASS, 0xFFF2D070, 0);
    }

    private static void bakeCassette(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 4.1f, 3.10f, 0.80f, 11.9f, 4.65f, 4.10f, COPPER, WHITE, 0);
        box(vc, p, 4.0f, 3.02f, 0.65f, 5.2f, 4.72f, 1.65f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 10.8f, 3.02f, 0.65f, 12.0f, 4.72f, 1.65f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 6.5f, 3.45f, 0.42f, 9.5f, 4.25f, 0.85f, BRASS, 0xFFF0CC6C, 0);
        box(vc, p, 7.3f, 4.62f, 1.45f, 8.7f, 4.76f, 2.75f, DARK, WHITE, 0);
    }
}
