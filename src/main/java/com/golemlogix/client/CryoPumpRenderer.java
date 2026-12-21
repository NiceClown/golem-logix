package com.golemlogix.client;

import com.golemlogix.blockentity.CryoPumpBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.GlowTypes;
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
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Pure 16x16 Cryo-Pump renderer (1x1): a dark brick plinth with a front cyan sight-tube, brass corner trim, and
 * analog gauge; a rear copper water-suction collar with brass flange and dark grate facing into the adjacent water
 * block; a verdigris-framed glass water chamber with floating frost crystals when charged; a vertical copper/brass
 * pump cylinder with an animated reciprocating brass piston rod and rocker lever; and a tiny copper golem on a side
 * bracket pumping the handle in sync.
 */
public class CryoPumpRenderer extends LegacyBer<CryoPumpBlockEntity> {
    private static final Identifier WATER = mcBlock("water_still");
    private static final Identifier GLOW = mcBlock("white_concrete");

    private static final float WATER_BOTTOM = 6.10f, WATER_TOP = 13.50f;
    private static final float CHAMBER_CX = 11.2f, CHAMBER_CZ = 7.3f;
    private static final float PISTON_X = 3.9f, PISTON_Z = 7.6f;
    private static final float FULCRUM_X = 6.45f, FULCRUM_Y = 14.0f, FULCRUM_Z = 7.6f;
    private static final float PISTON_ARM = FULCRUM_X - PISTON_X;
    private static final float HANDLE_ARM = 5.75f;
    private static final float GOLEM_SCALE = 0.36f;

    private static final Vector3f GOLEM_POS = new Vector3f(-2.0f * PIXEL, 10.2f * PIXEL, 7.6f * PIXEL);
    private static final Vector3f FWD_EAST = new Vector3f(1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;

    private static final BlockPos.MutableBlockPos SIDE_PROBE = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos JAR_PROBE = new BlockPos.MutableBlockPos();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    private record Meshes(int atlasEpoch, BerBuffers.Baked body,
                          BerBuffers.Baked bracket, BerBuffers.Baked lever) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    BerBuffers.bake(CryoPumpRenderer::bakeBody),
                    BerBuffers.bake(CryoPumpRenderer::bakeBracket),
                    BerBuffers.bake(CryoPumpRenderer::bakeLever));
        }
        return meshes;
    }

    public CryoPumpRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public AABB getRenderBoundingBox(CryoPumpBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 1.1, p.getY(), p.getZ() - 1.1, p.getX() + 2.1, p.getY() + 2.3, p.getZ() + 2.1);
    }

    @Override
    public void render(CryoPumpBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(CryoPumpBlock.FACING)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        Direction facing = state.getValue(CryoPumpBlock.FACING);
        int light = MachineParts.frontLight(level, pos, facing);
        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float water = Mth.lerp(partialTick, be.waterPrev, be.waterLevel);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 53L)) % 72000L) + partialTick;
        boolean working = be.clientStatus == CryoPumpBlockEntity.STATUS_WORKING;

        float stroke = work * Mth.sin(phase * 1.4f);
        float pistonDy = stroke * 0.72f;
        float leverRad = -(float) Math.atan2(pistonDy, PISTON_ARM);

        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 0.7f, 0.5f) < CREW_SIGHT_SQ
                && sideClear(level, pos, facing.getCounterClockWise());

        Meshes baked = meshes();
        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer vc = buffers.getBuffer(solid);
        int lightAbove = LevelRenderer.getLightCoords(level, pos.above());
        int lightTop = LevelRenderer.getLightCoords(level, pos.above(2));
        boolean piped = renderJarPipes(vc, pose.last(), level, pos, facing, lightTop);

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.body().draw(buffers, solid, p, light, 0);
        if (!piped && !level.getBlockState(pos.above()).isCollisionShapeFullBlock(level, pos.above())) {
            box(vc, p, 10.2f, 16.2f, 6.3f, 12.2f, 17.6f, 8.3f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, lightAbove);
            box(vc, p, 9.9f, 17.5f, 6.0f, 12.5f, 18.2f, 8.6f, Sc16Tex.ICE, WHITE, lightAbove);
        }

        int rune = MachineParts.cyanRuneColor(time, working);
        boolean showTubeDetail = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < CREW_SIGHT_SQ;
        MachineParts.plinthSightTube(vc, p, 5.4f, 1.5f, 14.0f, 3.9f, 0.9f, rune, working,
                phase * 2.5f + time * 0.35f, working ? stroke : 0f, light, showTubeDetail);

        float rodTop = FULCRUM_Y + pistonDy;
        box(vc, p, PISTON_X - 0.55f, 11.4f, PISTON_Z - 0.55f, PISTON_X + 0.55f, rodTop, PISTON_Z + 0.55f,
                Sc16Tex.BRASS, Sc16Tex.BRASS_HI, light);
        box(vc, p, PISTON_X - 0.85f, rodTop - 0.55f, PISTON_Z - 0.85f, PISTON_X + 0.85f, rodTop + 0.45f, PISTON_Z + 0.85f,
                Sc16Tex.IRON, WHITE, light);

        PoseStack.Pose lp = SCRATCH_POSE.last();
        lp.set(p);
        SCRATCH_QUAT.rotationZ(leverRad);
        lp.pose().translate(FULCRUM_X * PIXEL, FULCRUM_Y * PIXEL, FULCRUM_Z * PIXEL).rotate(SCRATCH_QUAT);
        lp.normal().rotate(SCRATCH_QUAT);
        baked.lever().draw(buffers, solid, lp, light, 0);

        if (be.clientCatalystCharge > 0) {
            renderFrostCrystals(vc, p, water, be.clientCatalystCharge, be.clientCatalystMax, working, time);
        }

        if (showCrew) {
            baked.bracket().draw(buffers, solid, p, light, 0);
            renderGolem(pose, buffers, light, stroke, leverRad, phase, time, working);
        }

        renderWaterAndGlass(p, buffers, water, light);
        pose.popPose();
    }

    private static boolean sideClear(Level level, BlockPos pos, Direction dir) {
        SIDE_PROBE.set(pos.getX() + dir.getStepX(), pos.getY(), pos.getZ() + dir.getStepZ());
        return level.getBlockState(SIDE_PROBE).getCollisionShape(level, SIDE_PROBE).isEmpty();
    }

    private static void renderFrostCrystals(VertexConsumer vc, PoseStack.Pose p, float water, int charge, int maxCharge,
                                            boolean working, float time) {
        float waterSurface = Mth.lerp(Mth.clamp(water, 0f, 1f), WATER_BOTTOM + 0.6f, WATER_TOP - 0.6f);
        float frac = maxCharge > 0 ? Mth.clamp(charge / (float) maxCharge, 0.25f, 1f) : 0.5f;
        float speed = working ? 0.065f : 0.022f;
        TextureAtlasSprite iceSprite = sprite(Sc16Tex.ICE);
        TextureAtlasSprite glowSprite = sprite(GLOW);
        PoseStack.Pose cp = SCRATCH_POSE.last();
        for (int i = 0; i < 4; i++) {
            float a = time * speed + i * Mth.HALF_PI;
            float cx = CHAMBER_CX + Mth.cos(a) * 1.35f;
            float cz = CHAMBER_CZ + Mth.sin(a) * 2.2f;
            float cy = Mth.clamp(waterSurface - 0.7f - (i & 1) * 1.2f + 0.32f * Mth.sin(time * 0.11f + i * 1.7f),
                    WATER_BOTTOM + 0.55f, WATER_TOP - 0.55f);
            float sz = 0.36f + 0.12f * frac;
            cp.set(p);
            SCRATCH_QUAT.rotationYXZ(time * 0.045f + i * 1.1f, 0.65f, 0.45f);
            cp.pose().translate(cx * PIXEL, cy * PIXEL, cz * PIXEL).rotate(SCRATCH_QUAT);
            cp.normal().rotate(SCRATCH_QUAT);
            TextureAtlasSprite s = (i & 1) == 0 ? iceSprite : glowSprite;
            int col = (i & 1) == 0 ? 0xFFC8F6FF : 0xFF90EEFF;
            box(vc, cp, -sz, -sz, -sz, sz, sz, sz, s, col, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private static void renderGolem(PoseStack pose, MultiBufferSource buffers, int light, float stroke, float leverRad,
                                    float phase, float time, boolean working) {
        float hx = FULCRUM_X - HANDLE_ARM * Mth.cos(leverRad);
        float hy = FULCRUM_Y - HANDLE_ARM * Mth.sin(leverRad);
        float bow = 0.10f - 0.10f * stroke;
        float shoulderX = -2.0f + bow * 1.2f;
        float shoulderY = 10.2f + 11f * GOLEM_SCALE - bow * 0.4f;
        float armX = -Mth.HALF_PI - (float) Math.atan2(hy - shoulderY, hx - shoulderX) - bow * 0.35f;
        float headYaw = working ? 0.12f * Mth.sin(phase * 0.35f) : 0.16f * Mth.sin(time * 0.02f);

        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(armX, 0f, armX, 0f, headYaw);
        CopperGolemPuppet.render(pose, buffers, light, GOLEM_POS, FWD_EAST, UP, GOLEM_SCALE,
                new CopperGolemPuppet.Anim(time * 0.1f, false, false, bow), 1, null, arms);
    }

    private static void renderWaterAndGlass(PoseStack.Pose p, MultiBufferSource buffers, float water, int light) {
        boolean pack = GlowTypes.shaderPackActive();
        VertexConsumer tv = buffers.getBuffer(RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
        if (water > 0.005f) {
            float top = WATER_BOTTOM + (WATER_TOP - WATER_BOTTOM) * Math.min(1f, water);
            box(tv, p, 8.30f, WATER_BOTTOM, 2.70f, 14.10f, top, 11.90f, WATER, 0xD0386EC8, light);
        }
        if (!pack) {
            box(tv, p, 8f, 6.02f, 3f, 14f, 13.02f, 12f, Sc16Tex.GLASS, WHITE, light);
        }
    }

    private static void bakeBody(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 0f, 0f, 0f, 16f, 1f, 16f, Sc16Tex.IRON, WHITE, 0);
        box(vc, p, 1f, 1f, 1f, 15f, 4f, 15f, Sc16Tex.BRICK, WHITE, 0);
        box(vc, p, 0f, 4f, 0f, 16f, 5f, 16f, Sc16Tex.IRON, WHITE, 0);
        for (int[] c : new int[][]{{0, 0}, {14, 0}, {0, 14}, {14, 14}}) {
            box(vc, p, c[0], 1f, c[1], c[0] + 2f, 4f, c[1] + 2f, Sc16Tex.BRASS, WHITE, 0);
        }
        box(vc, p, 2f, 1f, 0.5f, 5f, 4f, 1f, Sc16Tex.BRASS, WHITE, 0);
        fitWall(vc, p, 2.2f, 1.2f, 4.8f, 3.8f, 0.45f, Sc16Tex.GAUGE, WHITE, 0);

        box(vc, p, 5f, 5f, 13f, 11f, 11f, 15f, Sc16Tex.COPPER, WHITE, 0);
        box(vc, p, 4f, 11f, 15f, 12f, 12f, 16f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 4f, 5f, 15f, 12f, 6f, 16f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 11f, 6f, 15f, 12f, 11f, 16f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 4f, 6f, 15f, 5f, 11f, 16f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 5f, 6f, 15f, 11f, 11f, 15.5f, Sc16Tex.IRON, WHITE, 0);

        box(vc, p, 7f, 5f, 2f, 15f, 6f, 13f, Sc16Tex.FRAME, WHITE, 0);
        box(vc, p, 7f, 13f, 2f, 15f, 14f, 13f, Sc16Tex.FRAME, WHITE, 0);
        for (int[] c : new int[][]{{7, 2}, {14, 2}, {7, 12}, {14, 12}}) {
            box(vc, p, c[0], 6f, c[1], c[0] + 1f, 13f, c[1] + 1f, Sc16Tex.FRAME, WHITE, 0);
        }
        box(vc, p, 8f, 14f, 2f, 15f, 15f, 13f, Sc16Tex.BRASS, Sc16Tex.BRASS_DIM, 0);
        box(vc, p, 8f, 15f, 2f, 15f, 16f, 13f, Sc16Tex.SNOW, WHITE, 0);
        box(vc, p, 10f, 15.5f, 6f, 12f, 16.2f, 8f, Sc16Tex.BRASS, WHITE, 0);

        box(vc, p, 1f, 5f, 5f, 6f, 6f, 10f, Sc16Tex.BRONZE, WHITE, 0);
        box(vc, p, 2f, 6f, 5f, 6f, 12f, 10f, Sc16Tex.COPPER, WHITE, 0);
        box(vc, p, 1.5f, 8f, 4.8f, 6.2f, 9f, 10.2f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 2f, 12f, 6f, 6f, 13f, 9f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, 0);
        box(vc, p, 6f, 7f, 7f, 7f, 8.85f, 8f, Sc16Tex.COPPER, WHITE, 0);
        box(vc, p, 6f, 12f, 7f, 7f, 15f, 8f, Sc16Tex.IRON, WHITE, 0);
    }

    private static void bakeBracket(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -3f, 9f, 5f, 1f, 10f, 10f, Sc16Tex.IRON, WHITE, 0);
        box(vc, p, -3f, 8f, 6f, 1f, 9f, 9f, Sc16Tex.BRONZE, WHITE, 0);
    }

    private static void bakeLever(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -6f, -0.4f, -0.4f, 1f, 0.4f, 0.4f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, 0);
        box(vc, p, -3f, -0.5f, -0.5f, -2f, 0.5f, 0.5f, Sc16Tex.IRON, WHITE, 0);
        box(vc, p, -6.2f, -0.5f, -2.5f, -5.2f, 0.5f, 2.5f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, -6.2f, -0.5f, -2.8f, -5.2f, 0.5f, -2.5f, Sc16Tex.COPPER, WHITE, 0);
        box(vc, p, -6.2f, -0.5f, 2.5f, -5.2f, 0.5f, 2.8f, Sc16Tex.COPPER, WHITE, 0);
    }

    /** Overhead brass-and-ice outlet pipes auto-connecting from the pump's top outlet to adjacent Cryo-Source Jars. */
    private static boolean renderJarPipes(VertexConsumer vc, PoseStack.Pose p, Level level, BlockPos base,
                                          Direction facing, int light) {
        if (level.getBlockState(base.above()).isCollisionShapeFullBlock(level, base.above())) {
            return false;
        }
        float dx = CHAMBER_CX - 8f, dz = CHAMBER_CZ - 8f;
        float ox, oz;
        switch (facing) {
            case SOUTH -> { ox = 8f - dx; oz = 8f - dz; }
            case EAST  -> { ox = 8f - dz; oz = 8f + dx; }
            case WEST  -> { ox = 8f + dz; oz = 8f - dx; }
            default    -> { ox = 8f + dx; oz = 8f + dz; }
        }
        boolean any = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            JAR_PROBE.set(base.getX() + d.getStepX(), base.getY(), base.getZ() + d.getStepZ());
            BlockState s = level.getBlockState(JAR_PROBE);
            if (!(s.getBlock() instanceof CryoJarBlock) || s.getValue(CryoJarBlock.HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }
            if (!any) {
                any = true;
                box(vc, p, ox - 0.95f, 16.0f, oz - 0.95f, ox + 0.95f, 32.1f, oz + 0.95f, Sc16Tex.BRASS, WHITE, light);
                box(vc, p, ox - 1.25f, 23.8f, oz - 1.25f, ox + 1.25f, 25.0f, oz + 1.25f, Sc16Tex.ICE, WHITE, light);
                box(vc, p, ox - 1.20f, 32.1f, oz - 1.20f, ox + 1.20f, 34.3f, oz + 1.20f, Sc16Tex.BRASS, WHITE, light);
            }
            float tx = 8f + d.getStepX() * 16f, tz = 8f + d.getStepZ() * 16f;
            if (d.getAxis() == Direction.Axis.X) {
                box(vc, p, ox - 0.90f, 32.35f, Math.min(oz, 8f) - 0.90f, ox + 0.90f, 34.05f, Math.max(oz, 8f) + 0.90f, Sc16Tex.BRASS, WHITE, light);
                box(vc, p, Math.min(ox, tx) - 0.95f, 32.3f, 8f - 0.95f, Math.max(ox, tx) + 0.95f, 34.1f, 8f + 0.95f, Sc16Tex.BRASS, WHITE, light);
                float cx = 8f + d.getStepX() * 11.4f;
                box(vc, p, cx - 0.8f, 32.0f, 8f - 1.3f, cx + 0.8f, 34.4f, 8f + 1.3f, Sc16Tex.ICE, WHITE, light);
            } else {
                box(vc, p, Math.min(ox, 8f) - 0.90f, 32.35f, oz - 0.90f, Math.max(ox, 8f) + 0.90f, 34.05f, oz + 0.90f, Sc16Tex.BRASS, WHITE, light);
                box(vc, p, 8f - 0.95f, 32.3f, Math.min(oz, tz) - 0.95f, 8f + 0.95f, 34.1f, Math.max(oz, tz) + 0.95f, Sc16Tex.BRASS, WHITE, light);
                float cz = 8f + d.getStepZ() * 11.4f;
                box(vc, p, 8f - 1.3f, 32.0f, cz - 0.8f, 8f + 1.3f, 34.4f, cz + 0.8f, Sc16Tex.ICE, WHITE, light);
            }
            box(vc, p, tx - 1.2f, 31.4f, tz - 1.2f, tx + 1.2f, 34.2f, tz + 1.2f, Sc16Tex.BRASS, WHITE, light);
        }
        return any;
    }
}
