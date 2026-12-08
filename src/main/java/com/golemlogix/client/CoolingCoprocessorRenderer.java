package com.golemlogix.client;

import com.golemlogix.blockentity.CoolingCoprocessorBlockEntity;
import com.golemlogix.blocks.CoolingCoprocessorBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.modBlock;

/**
 * Dynamic 16x16 Dark Occult-Victorian renderer for {@code golem_logix:cooling_coprocessor}:
 * <ul>
 *   <li>4 crisp 16x16 stitched slate-leather &amp; dark-bronze bellows pleats compressing inside the dark cast-iron cryo chamber.</li>
 *   <li>Pivoting dark aged-brass walking-beam, walnut T-handle, and hinged vertical bronze plunger rod.</li>
 *   <li>100% original living oxidized {@link CopperGolemPuppet} wearing glowing-cyan brass cryo-goggles pumping the T-handle on top.</li>
 * </ul>
 */
public class CoolingCoprocessorRenderer extends LegacyBer<CoolingCoprocessorBlockEntity> {
    private static final Identifier COP_BRONZE  = modBlock("cm16_bronze");
    private static final Identifier COP_BRASS   = modBlock("cm16_aged_brass");
    private static final Identifier COP_IRON    = modBlock("j16_iron");
    private static final Identifier COP_WALNUT  = modBlock("j16_walnut");
    private static final Identifier COP_BELLOWS = modBlock("cm16_cop_bellows");
    private static final Identifier COP_CRYO    = modBlock("j16_frost_glow");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int PLEAT_COUNT = 4;

    private static final float FULCRUM_X = 8.0f;
    private static final float FULCRUM_Y = 17.0f;
    private static final float FULCRUM_Z = 8.0f;
    private static final float HANDLE_ARM = 3.65f;
    private static final float PLUNGER_ARM = 7.0f;
    private static final float BEAM_MAX_RAD = 14.0f * Mth.DEG_TO_RAD;

    private static final float BASE_PLEAT_Y = 4.6f;
    private static final float TOP_PLEAT_EXPANDED = 10.8f;
    private static final float TOP_PLEAT_COMPRESSED = 8.8f;

    private static final float GOLEM_SCALE = 0.27f;
    private static final float GOLEM_X = 13.65f;
    private static final float GOLEM_Y = 14.0f;
    private static final float GOLEM_Z = 8.0f;
    private static final Vector3f GOLEM_POS = new Vector3f(GOLEM_X * PIXEL, GOLEM_Y * PIXEL, GOLEM_Z * PIXEL);
    private static final Vector3f FWD_WEST = new Vector3f(-1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private static final double GOLEM_SIGHT_SQ = 36.0 * 36.0;
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    private record Meshes(int atlasEpoch,
                          BerBuffers.Baked pleat,
                          BerBuffers.Baked walkingBeam,
                          BerBuffers.Baked bellowsClamp,
                          BerBuffers.Baked gogglesFrame,
                          BerBuffers.Baked gogglesLenses) {
    }

    private static Meshes meshes;

    public CoolingCoprocessorRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void clearBaked() {
        meshes = null;
    }

    @Override
    public int getViewDistance() {
        return 42;
    }

    @Override
    public AABB getRenderBoundingBox(CoolingCoprocessorBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos.getX() - 0.15, pos.getY(), pos.getZ() - 0.15,
                pos.getX() + 1.15, pos.getY() + 1.95, pos.getZ() + 1.15);
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakePleat),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeWalkingBeam),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeBellowsClamp),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeGogglesFrame),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeGogglesLenses)
            );
        }
        return meshes;
    }

    @Override
    public void render(CoolingCoprocessorBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        BlockState state = be.getBlockState();
        Direction facing = state.hasProperty(CoolingCoprocessorBlock.FACING)
                ? state.getValue(CoolingCoprocessorBlock.FACING) : Direction.NORTH;

        float speed = Mth.lerp(partialTick, be.speedPrev, be.speed);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 97L)) % 72000L) + partialTick;

        float idleWave = Mth.sin(time * 0.075f);
        float strokeSigned = speed * Mth.sin(phase) + (1f - speed) * (0.06f * idleWave);
        float compress = Mth.clamp(speed * (0.5f + 0.5f * Mth.sin(phase)) + (1f - speed) * (0.06f * (0.5f + 0.5f * idleWave)), 0f, 1f);
        float topPleatY = Mth.lerp(compress, TOP_PLEAT_EXPANDED, TOP_PLEAT_COMPRESSED);
        float beamRad = BEAM_MAX_RAD * strokeSigned;

        Meshes baked = meshes();
        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        int above = LevelRenderer.getLightCoords(level, pos.above());
        int topLight = LightCoordsUtil.pack(
                Math.max(LightCoordsUtil.block(light), LightCoordsUtil.block(above)),
                Math.max(LightCoordsUtil.sky(light), LightCoordsUtil.sky(above)));

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        // 1. 4 animated 16x16 stitched slate-leather & bronze bellows pleats
        for (int i = 0; i < PLEAT_COUNT; i++) {
            float frac = i / (float) (PLEAT_COUNT - 1);
            float y = Mth.lerp(frac, BASE_PLEAT_Y, topPleatY);
            pose.pushPose();
            pose.translate(0f, y * PIXEL, 0f);
            baked.pleat().draw(buffers, solid, pose.last(), light, 0);
            pose.popPose();
        }

        // 2. Bronze yoke clamp riding on the -X side of the top bellows pleat
        pose.pushPose();
        pose.translate(0f, topPleatY * PIXEL, 0f);
        baked.bellowsClamp().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();

        // 3. Pivoting dark aged-brass walking-beam + T-handle crossbar
        PoseStack.Pose bp = SCRATCH_POSE.last();
        bp.set(p);
        SCRATCH_QUAT.rotationZ(beamRad);
        bp.pose().translate(FULCRUM_X * PIXEL, FULCRUM_Y * PIXEL, FULCRUM_Z * PIXEL).rotate(SCRATCH_QUAT);
        bp.normal().rotate(SCRATCH_QUAT);
        baked.walkingBeam().draw(buffers, solid, bp, topLight, 0);

        // 4. Hinged vertical bronze plunger rod
        float plungerTopX = FULCRUM_X - PLUNGER_ARM * Mth.cos(beamRad);
        float plungerTopY = FULCRUM_Y - PLUNGER_ARM * Mth.sin(beamRad);
        float plungerBotX = 1.0f;
        float plungerBotY = topPleatY + 0.55f;
        VertexConsumer vc = buffers.getBuffer(solid);
        limb(vc, pose, plungerBotX, plungerBotY, FULCRUM_Z, plungerTopX, plungerTopY, FULCRUM_Z, 0.70f, COP_BRONZE, topLight);

        // 5. Original living CopperGolemPuppet with cryo-goggles pumping the T-handle
        if (MachineParts.cameraDistSq(pose, 0.5f, 1.05f, 0.5f) < GOLEM_SIGHT_SQ) {
            renderOperatorGolem(pose, buffers, baked, topLight, speed, phase, time, beamRad);
        }

        pose.popPose();
    }

    private static void renderOperatorGolem(PoseStack pose, MultiBufferSource buffers, Meshes baked,
                                            int light, float speed, float phase, float time, float beamRad) {
        float handleX = FULCRUM_X + HANDLE_ARM * Mth.cos(beamRad);
        float handleY = FULCRUM_Y + HANDLE_ARM * Mth.sin(beamRad);

        float activeBlend = Mth.clamp((speed - 0.03f) / 0.25f, 0f, 1f);
        float activeBow = Mth.lerp(0.5f - 0.5f * Mth.sin(phase), 0.08f, 0.42f);
        float idleBow = 0.14f + 0.03f * Mth.sin(time * 0.075f);
        float bow = Mth.lerp(activeBlend, idleBow, activeBow);

        float bodyX = bow * 0.35f;
        float shoulderX = GOLEM_X - 6f * GOLEM_SCALE * Mth.sin(bodyX);
        float shoulderY = GOLEM_Y + (5f + 6f * Mth.cos(bodyX)) * GOLEM_SCALE;
        float dFwd = shoulderX - handleX;
        float dUp = handleY - shoulderY;
        float armX = -Mth.HALF_PI - (float) Math.atan2(dUp, dFwd) - bodyX;

        float headYaw;
        float animPhase;
        if (speed > 0.03f) {
            headYaw = 0.10f * Mth.sin(phase * 0.5f);
            animPhase = phase * 0.5f;
        } else {
            float cyc = (time / 180f) % 1f;
            if (cyc < 0.28f) {
                float t = Mth.sin((cyc / 0.28f) * Mth.PI);
                headYaw = -0.52f * t;
                animPhase = time * 0.14f;
            } else if (cyc < 0.62f) {
                headYaw = 0.28f * Mth.sin((cyc - 0.28f) / 0.34f * Mth.TWO_PI);
                animPhase = time * 0.08f;
            } else {
                headYaw = 0.08f * Mth.sin(time * 0.04f);
                animPhase = time * 0.08f;
            }
        }

        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(animPhase, false, false, bow);
        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(armX, 0f, armX, 0f, headYaw);
        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);

        CopperGolemPuppet.render(pose, buffers, light, GOLEM_POS, FWD_WEST, UP, GOLEM_SCALE,
                anim, 1, null, arms, headPose -> {
                    baked.gogglesFrame().draw(buffers, solid, headPose.last(), light, 0);
                    baked.gogglesLenses().draw(buffers, solid, headPose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
                });
    }

    private static void bakePleat(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 2.5f, 0.0f, 2.5f, 13.5f, 0.35f, 13.5f, COP_BRONZE, WHITE, 0);
        box(vc, p, 2.0f, 0.35f, 2.0f, 14.0f, 1.15f, 14.0f, COP_BELLOWS, WHITE, 0);
    }

    private static void bakeWalkingBeam(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -PLUNGER_ARM, -0.5f, -0.5f, HANDLE_ARM, 0.5f, 0.5f, COP_BRONZE, WHITE, 0);
        box(vc, p, -0.8f, -0.6f, -0.65f, 0.8f, 0.6f, 0.65f, COP_IRON, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.4f, -0.4f, -2.0f, HANDLE_ARM + 0.4f, 0.4f, 2.0f, COP_WALNUT, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.5f, -0.5f, -0.6f, HANDLE_ARM + 0.5f, 0.5f, 0.6f, COP_BRASS, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.5f, -0.5f, -2.6f, HANDLE_ARM + 0.5f, 0.5f, -2.0f, COP_BRASS, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.5f, -0.5f, 2.0f, HANDLE_ARM + 0.5f, 0.5f, 2.6f, COP_BRASS, WHITE, 0);
        box(vc, p, -PLUNGER_ARM - 0.5f, -0.6f, -0.75f, -PLUNGER_ARM + 0.5f, 0.6f, 0.75f, COP_BRASS, WHITE, 0);
    }

    private static void bakeBellowsClamp(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 0.5f, 0.0f, 7.2f, 2.2f, 1.1f, 8.8f, COP_BRONZE, WHITE, 0);
        box(vc, p, 0.7f, 0.25f, 7.0f, 1.4f, 0.85f, 9.0f, COP_IRON, WHITE, 0);
    }

    private static void bakeGogglesFrame(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -4.22f, -4.45f, -5.12f, 4.22f, -3.55f, 5.18f, COP_IRON, WHITE, 0);
        box(vc, p, -4.42f, -4.60f, -1.2f, -4.18f, -3.40f, 0.4f, COP_BRASS, WHITE, 0);
        box(vc, p, 4.18f, -4.60f, -1.2f, 4.42f, -3.40f, 0.4f, COP_BRASS, WHITE, 0);
        box(vc, p, -3.65f, -5.30f, -5.92f, -0.55f, -2.85f, -4.92f, COP_BRASS, WHITE, 0);
        box(vc, p, 0.55f, -5.30f, -5.92f, 3.65f, -2.85f, -4.92f, COP_BRASS, WHITE, 0);
        box(vc, p, -0.60f, -4.35f, -5.65f, 0.60f, -3.65f, -4.98f, COP_BRASS, WHITE, 0);
    }

    private static void bakeGogglesLenses(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        var s = Sprites.block(COP_CRYO);
        float u0 = s.getU(0.25f), u1 = s.getU(0.75f);
        float v0 = s.getV(0.25f), v1 = s.getV(0.75f);
        Quads.box(vc, p, -3.10f * PIXEL, -4.80f * PIXEL, -6.10f * PIXEL, -1.10f * PIXEL, -3.35f * PIXEL, -5.86f * PIXEL,
                u0, v0, u1, v1, WHITE, 0);
        Quads.box(vc, p, 1.10f * PIXEL, -4.80f * PIXEL, -6.10f * PIXEL, 3.10f * PIXEL, -3.35f * PIXEL, -5.86f * PIXEL,
                u0, v0, u1, v1, WHITE, 0);
    }
}
