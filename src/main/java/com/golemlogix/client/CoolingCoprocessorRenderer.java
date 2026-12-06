package com.golemlogix.client;

import com.golemlogix.blockentity.CoolingCoprocessorBlockEntity;
import com.golemlogix.blocks.CoolingCoprocessorBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.client.render.StandaloneModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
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

import java.util.List;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.modBlock;

/**
 * Dynamic renderer for the Cryo-Accelerator ({@code golem_logix:cooling_coprocessor}, Concept 2: Miniature Copper Golem
 * Walking-Beam Forge Bellows):
 * <ul>
 *   <li>4 stitched slate-leather &amp; antique-brass concertina pleats compressing smoothly between plinth and header.</li>
 *   <li>Pivoting antique-brass walking-beam ({@code коромысло}) with a T-handle crossbar and hinged vertical brass plunger rod
 *       linked cleanly into the top bellows pleat's brass yoke socket.</li>
 *   <li>Miniature oxidized Copper Golem ({@code scale = 0.27}) wearing custom glowing-cyan brass cryo-goggles on the upper
 *       deck, leaning into every pump stroke with both hands locked onto the T-handle and glancing at the deck rune when idle.</li>
 * </ul>
 */
public class CoolingCoprocessorRenderer extends LegacyBer<CoolingCoprocessorBlockEntity> {
    public static final Identifier FIN = StandaloneModels.FIN;

    private static final Identifier COP_BRASS = modBlock("coprocessor_brass");
    private static final Identifier COP_IRON = modBlock("coprocessor_iron");
    private static final Identifier COP_WALNUT = modBlock("coprocessor_walnut");
    private static final Identifier COP_CRYO = modBlock("coprocessor_cryo");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int PLEAT_COUNT = 4;

    // Fulcrum, beam arm lengths, and bellows travel (block pixels, 16 px = 1 block)
    private static final float FULCRUM_X = 8.0f;
    private static final float FULCRUM_Y = 16.95f;
    private static final float FULCRUM_Z = 8.0f;
    private static final float HANDLE_ARM = 3.65f;
    private static final float PLUNGER_ARM = 7.18f;
    private static final float BEAM_MAX_RAD = 14.0f * Mth.DEG_TO_RAD;

    private static final float BASE_PLEAT_Y = 4.75f;
    private static final float TOP_PLEAT_EXPANDED = 11.15f;
    private static final float TOP_PLEAT_COMPRESSED = 9.15f;

    // Miniature Copper Golem standing on the +X side of the upper deck facing -X toward the T-handle & fulcrum
    private static final float GOLEM_SCALE = 0.27f;
    private static final float GOLEM_X = 13.65f;
    private static final float GOLEM_Y = 14.40f;
    private static final float GOLEM_Z = 8.00f;
    private static final Vector3f GOLEM_POS = new Vector3f(GOLEM_X * PIXEL, GOLEM_Y * PIXEL, GOLEM_Z * PIXEL);
    private static final Vector3f FWD_WEST = new Vector3f(-1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private static final double GOLEM_SIGHT_SQ = 36.0 * 36.0;
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    private record Meshes(int atlasEpoch,
                          List<BakedQuad> modelMark,
                          BerBuffers.Baked fin,
                          BerBuffers.Baked walkingBeam,
                          BerBuffers.Baked bellowsClamp,
                          BerBuffers.Baked gogglesFrame,
                          BerBuffers.Baked gogglesLenses) {
    }

    private static Meshes meshes;

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        List<BakedQuad> modelMark = StandaloneModels.quads(FIN);
        if (meshes == null || meshes.atlasEpoch() != epoch || meshes.modelMark() != modelMark) {
            meshes = new Meshes(
                    epoch,
                    modelMark,
                    BerBuffers.bake((vc, p) -> StandaloneModels.render(p.last(), vc, modelMark, 1f, 1f, 1f, 0, OverlayTexture.NO_OVERLAY)),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeWalkingBeam),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeBellowsClamp),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeGogglesFrame),
                    BerBuffers.bake(CoolingCoprocessorRenderer::bakeGogglesLenses)
            );
        }
        return meshes;
    }

    public static void clearBaked() {
        meshes = null;
    }

    public CoolingCoprocessorRenderer(BlockEntityRendererProvider.Context context) {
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

    @Override
    public void render(CoolingCoprocessorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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

        // Compression 0..1 (+1 on active downstroke sin(phase) == +1, gentle 0.06 idle breathing when speed == 0)
        float idleWave = Mth.sin(time * 0.075f);
        float strokeSigned = speed * Mth.sin(phase) + (1f - speed) * (0.06f * idleWave);
        float compress = Mth.clamp(speed * (0.5f + 0.5f * Mth.sin(phase)) + (1f - speed) * (0.06f * (0.5f + 0.5f * idleWave)), 0f, 1f);
        float topPleatY = Mth.lerp(compress, TOP_PLEAT_EXPANDED, TOP_PLEAT_COMPRESSED);
        float beamRad = BEAM_MAX_RAD * strokeSigned;

        Meshes baked = meshes();
        RenderType cutout = Sheets.cutoutBlockSheet();
        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        int above = LevelRenderer.getLightCoords(level, pos.above());
        int topLight = LightCoordsUtil.pack(
                Math.max(LightCoordsUtil.block(light), LightCoordsUtil.block(above)),
                Math.max(LightCoordsUtil.sky(light), LightCoordsUtil.sky(above)));

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        // 1. 4 animated stitched slate-leather & brass concertina pleats
        for (int i = 0; i < PLEAT_COUNT; i++) {
            float frac = i / (float) (PLEAT_COUNT - 1);
            float y = Mth.lerp(frac, BASE_PLEAT_Y, topPleatY);
            pose.pushPose();
            pose.translate(0f, y * PIXEL, 0f);
            baked.fin().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }

        // 2. Brass yoke clamp riding on the -X side of the top bellows pleat
        pose.pushPose();
        pose.translate(0f, topPleatY * PIXEL, 0f);
        baked.bellowsClamp().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();

        // 3. Pivoting antique-brass walking-beam (коромысло) + T-handle crossbar
        PoseStack.Pose bp = SCRATCH_POSE.last();
        bp.set(p);
        SCRATCH_QUAT.rotationZ(beamRad);
        bp.pose().translate(FULCRUM_X * PIXEL, FULCRUM_Y * PIXEL, FULCRUM_Z * PIXEL).rotate(SCRATCH_QUAT);
        bp.normal().rotate(SCRATCH_QUAT);
        baked.walkingBeam().draw(buffers, solid, bp, topLight, 0);

        // 4. Hinged vertical brass plunger rod connecting beam clevis to top-pleat brass yoke
        float plungerTopX = FULCRUM_X - PLUNGER_ARM * Mth.cos(beamRad);
        float plungerTopY = FULCRUM_Y - PLUNGER_ARM * Mth.sin(beamRad);
        float plungerBotX = 0.82f;
        float plungerBotY = topPleatY + 0.55f;
        VertexConsumer vc = buffers.getBuffer(solid);
        limb(vc, pose, plungerBotX, plungerBotY, FULCRUM_Z, plungerTopX, plungerTopY, FULCRUM_Z, 0.62f, COP_BRASS, topLight);

        // 5. Miniature oxidized Copper Golem with brass cryo-goggles pumping the T-handle
        if (MachineParts.cameraDistSq(pose, 0.5f, 1.05f, 0.5f) < GOLEM_SIGHT_SQ) {
            renderOperatorGolem(pose, buffers, baked, topLight, speed, phase, time, beamRad);
        }

        pose.popPose();
    }

    private static void renderOperatorGolem(PoseStack pose, MultiBufferSource buffers, Meshes baked,
                                            int light, float speed, float phase, float time, float beamRad) {
        float handleX = FULCRUM_X + HANDLE_ARM * Mth.cos(beamRad);
        float handleY = FULCRUM_Y + HANDLE_ARM * Mth.sin(beamRad);

        // Active: leans forward heavily on handle downstroke (0.08..0.42); Idle: gentle breathing stance
        float activeBlend = Mth.clamp((speed - 0.03f) / 0.25f, 0f, 1f);
        float activeBow = Mth.lerp(0.5f - 0.5f * Mth.sin(phase), 0.08f, 0.42f);
        float idleBow = 0.14f + 0.03f * Mth.sin(time * 0.075f);
        float bow = Mth.lerp(activeBlend, idleBow, activeBow);

        // Exact shoulder-to-handle inverse kinematics so both hands stay locked onto the brass T-handle
        float bodyX = bow * 0.35f;
        float shoulderX = GOLEM_X - 6f * GOLEM_SCALE * Mth.sin(bodyX);
        float shoulderY = GOLEM_Y + (5f + 6f * Mth.cos(bodyX)) * GOLEM_SCALE;
        float dFwd = shoulderX - handleX;
        float dUp = handleY - shoulderY;
        float armX = -Mth.HALF_PI - (float) Math.atan2(dUp, dFwd) - bodyX;

        // Head motion: subtle exertion sway when pumping; periodic glance left/right and down at the glowing deck rune (-Z) when idle
        float headYaw;
        float animPhase;
        if (speed > 0.03f) {
            headYaw = 0.10f * Mth.sin(phase * 0.5f);
            animPhase = phase * 0.5f;
        } else {
            float cyc = (time / 180f) % 1f;
            if (cyc < 0.28f) {
                // Glance toward the glowing cyan octagonal deck rune (-Z is golem's right => negative headYaw)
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

    private static void bakeWalkingBeam(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Main forged antique-brass beam spanning plunger arm (-6.35) to handle arm (+3.65)
        box(vc, p, -PLUNGER_ARM, -0.45f, -0.52f, HANDLE_ARM, 0.45f, 0.52f, COP_BRASS, WHITE, 0);
        // Center charcoal-iron trunnion band around the fulcrum axle
        box(vc, p, -0.75f, -0.55f, -0.60f, 0.75f, 0.55f, 0.60f, COP_IRON, WHITE, 0);
        // Golem T-handle crossbar (width 5.2 px: z = -2.6 .. +2.6)
        box(vc, p, HANDLE_ARM - 0.35f, -0.36f, -1.95f, HANDLE_ARM + 0.35f, 0.36f, 1.95f, COP_WALNUT, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.45f, -0.48f, -0.62f, HANDLE_ARM + 0.45f, 0.48f, 0.62f, COP_BRASS, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.45f, -0.48f, -2.60f, HANDLE_ARM + 0.45f, 0.48f, -1.95f, COP_BRASS, WHITE, 0);
        box(vc, p, HANDLE_ARM - 0.45f, -0.48f, 1.95f, HANDLE_ARM + 0.45f, 0.48f, 2.60f, COP_BRASS, WHITE, 0);
        // Plunger-end clevis knuckle & dark-iron hinge pin
        box(vc, p, -PLUNGER_ARM - 0.42f, -0.58f, -0.72f, -PLUNGER_ARM + 0.48f, 0.58f, 0.72f, COP_BRASS, WHITE, 0);
        box(vc, p, -PLUNGER_ARM - 0.22f, -0.28f, -0.84f, -PLUNGER_ARM + 0.28f, 0.28f, 0.84f, COP_IRON, WHITE, 0);
    }

    private static void bakeBellowsClamp(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Brass yoke clamp bolted onto the -X rim of the top bellows pleat reaching out to the plunger rod
        box(vc, p, 0.38f, -0.05f, 7.22f, 1.98f, 1.05f, 8.78f, COP_BRASS, WHITE, 0);
        box(vc, p, 0.52f, 0.22f, 7.12f, 1.22f, 0.78f, 8.88f, COP_IRON, WHITE, 0);
    }

    private static void bakeGogglesFrame(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Head box in ModelPart frame (Y down, face to -Z) is x=[-4..4], y=[-5..0], z=[-5..5]
        // Dark leather/iron goggle strap wrapping around forehead
        box(vc, p, -4.22f, -4.45f, -5.12f, 4.22f, -3.55f, 5.18f, COP_IRON, WHITE, 0);
        // Side brass strap buckles
        box(vc, p, -4.42f, -4.60f, -1.2f, -4.18f, -3.40f, 0.4f, COP_BRASS, WHITE, 0);
        box(vc, p, 4.18f, -4.60f, -1.2f, 4.42f, -3.40f, 0.4f, COP_BRASS, WHITE, 0);
        // Twin antique-brass goggle rims on forehead above eyes
        box(vc, p, -3.65f, -5.30f, -5.92f, -0.55f, -2.85f, -4.92f, COP_BRASS, WHITE, 0);
        box(vc, p, 0.55f, -5.30f, -5.92f, 3.65f, -2.85f, -4.92f, COP_BRASS, WHITE, 0);
        // Nose bridge bar
        box(vc, p, -0.60f, -4.35f, -5.65f, 0.60f, -3.65f, -4.98f, COP_BRASS, WHITE, 0);
    }

    private static void bakeGogglesLenses(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        var s = Sprites.block(COP_CRYO);
        float u0 = s.getU(0.30f), u1 = s.getU(0.70f);
        float v0 = s.getV(0.65f), v1 = s.getV(0.85f);
        // Glowing icy-cyan cryo lenses set slightly forward inside the brass rims (rendered FULL_BRIGHT)
        Quads.box(vc, p, -3.10f * PIXEL, -4.80f * PIXEL, -6.10f * PIXEL, -1.10f * PIXEL, -3.35f * PIXEL, -5.86f * PIXEL,
                u0, v0, u1, v1, WHITE, 0);
        Quads.box(vc, p, 1.10f * PIXEL, -4.80f * PIXEL, -6.10f * PIXEL, 3.10f * PIXEL, -3.35f * PIXEL, -5.86f * PIXEL,
                u0, v0, u1, v1, WHITE, 0);
    }
}
