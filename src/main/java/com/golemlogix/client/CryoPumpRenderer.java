package com.golemlogix.client;

import com.golemlogix.blockentity.CryoPumpBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.client.render.Baked;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.BRASS;
import static com.golemlogix.client.MachineParts.BRICK;
import static com.golemlogix.client.MachineParts.BRICK_TINT;
import static com.golemlogix.client.MachineParts.COPPER;
import static com.golemlogix.client.MachineParts.DARK;
import static com.golemlogix.client.MachineParts.FRAME;
import static com.golemlogix.client.MachineParts.GAUGE;
import static com.golemlogix.client.MachineParts.GLASS;
import static com.golemlogix.client.MachineParts.ICE;
import static com.golemlogix.client.MachineParts.LIGHT_BRASS;
import static com.golemlogix.client.MachineParts.RUNES;
import static com.golemlogix.client.MachineParts.SNOW;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * The standalone Cryo-Pump (1x1): a dark brick plinth with a front cyan rune strip, brass corner trim, and analog gauge;
 * a rear copper water-suction collar with brass flange and dark grate facing into the adjacent water block; a verdigris-framed
 * glass water chamber with floating frost crystals when charged; a vertical copper/brass pump cylinder with an animated
 * reciprocating brass piston rod and rocker lever; and a tiny copper golem on a side bracket pumping the handle in sync.
 * <p>
 * Pixels in the north-facing frame: front is Z 0, back intake is Z 16, viewer's right is -X, viewer's left is +X; Y 0..16.
 */
public class CryoPumpRenderer implements BlockEntityRenderer<CryoPumpBlockEntity> {
    private static final ResourceLocation WATER = mcBlock("water_still");
    private static final ResourceLocation GLOW = mcBlock("white_concrete");

    private static final float WATER_BOTTOM = 6.10f, WATER_TOP = 13.50f;
    private static final float CHAMBER_CX = 11.2f, CHAMBER_CZ = 7.3f;
    private static final float PISTON_X = 3.9f, PISTON_Z = 7.6f;
    private static final float FULCRUM_X = 6.45f, FULCRUM_Y = 14.0f, FULCRUM_Z = 7.6f;
    private static final float PISTON_ARM = FULCRUM_X - PISTON_X;
    private static final float HANDLE_ARM = 5.75f;
    private static final float GOLEM_SCALE = 0.36f;

    private static final float[][] PLINTH_CORNERS = {{0.6f, 0.6f}, {14.2f, 0.6f}, {0.6f, 14.2f}, {14.2f, 14.2f}};
    private static final float[][] CHAMBER_CORNERS = {{7.3f, 1.7f}, {14.3f, 1.7f}, {7.3f, 12.1f}, {14.3f, 12.1f}};
    private static final float[][] ICICLES = {{8.4f, 1.1f}, {10.9f, 0.7f}, {13.1f, 1.3f}};

    private static final Vector3f GOLEM_POS = new Vector3f(-2.0f * PIXEL, 10.2f * PIXEL, 7.6f * PIXEL);
    private static final Vector3f FWD_EAST = new Vector3f(1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;

    private static final BlockPos.MutableBlockPos SIDE_PROBE = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos JAR_PROBE = new BlockPos.MutableBlockPos();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    private record Meshes(TextureAtlasSprite atlasMark, Baked body,
                          Baked bracket, Baked lever) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        TextureAtlasSprite mark = sprite(BRASS);
        if (meshes == null || meshes.atlasMark() != mark) {
            meshes = new Meshes(mark,
                    Baked.bake(CryoPumpRenderer::bakeBody),
                    Baked.bake(CryoPumpRenderer::bakeBracket),
                    Baked.bake(CryoPumpRenderer::bakeLever));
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
        RenderType solid = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer vc = buffers.getBuffer(solid);
        int lightAbove = LevelRenderer.getLightColor(level, pos.above());
        int lightTop = LevelRenderer.getLightColor(level, pos.above(2));
        boolean piped = renderJarPipes(vc, pose.last(), level, pos, facing, lightTop);

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.body().draw(buffers, solid, p, light, 0);
        if (!piped && !level.getBlockState(pos.above()).isCollisionShapeFullBlock(level, pos.above())) {
            box(vc, p, 10.2f, 16.2f, 6.3f, 12.2f, 17.6f, 8.3f, BRASS, LIGHT_BRASS, lightAbove);
            box(vc, p, 9.9f, 17.5f, 6.0f, 12.5f, 18.2f, 8.6f, ICE, WHITE, lightAbove);
        }

        // Front plinth brass-caged cryo sight-tube coupled to piston stroke
        int rune = MachineParts.cyanRuneColor(time, working);
        boolean showTubeDetail = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < CREW_SIGHT_SQ;
        MachineParts.plinthSightTube(vc, p, 5.4f, 1.5f, 14.0f, 3.9f, 0.9f, rune, working,
                phase * 2.5f + time * 0.35f, working ? stroke : 0f, light, showTubeDetail);

        // Animated brass piston rod and clevis yoke pumping inside the cylinder gland
        float rodTop = FULCRUM_Y + pistonDy;
        box(vc, p, PISTON_X - 0.55f, 11.4f, PISTON_Z - 0.55f, PISTON_X + 0.55f, rodTop, PISTON_Z + 0.55f, BRASS, LIGHT_BRASS, light);
        box(vc, p, PISTON_X - 0.85f, rodTop - 0.55f, PISTON_Z - 0.85f, PISTON_X + 0.85f, rodTop + 0.45f, PISTON_Z + 0.85f, DARK, WHITE, light);

        // Pivoting brass rocker lever driven in sync with the piston
        PoseStack.Pose lp = SCRATCH_POSE.last();
        SCRATCH_QUAT.rotationZ(leverRad);
        lp.pose().set(p.pose()).translate(FULCRUM_X * PIXEL, FULCRUM_Y * PIXEL, FULCRUM_Z * PIXEL).rotate(SCRATCH_QUAT);
        lp.normal().set(p.normal()).rotate(SCRATCH_QUAT);
        baked.lever().draw(buffers, solid, lp, light, 0);

        // Subtle floating frost/ice crystals inside the water chamber when catalyst charge > 0
        if (be.clientCatalystCharge > 0) {
            renderFrostCrystals(vc, p, water, be.clientCatalystCharge, be.clientCatalystMax, working, time);
        }

        // Side bracket and tiny copper golem pumping the brass T-handle in sync with the piston
        if (showCrew) {
            baked.bracket().draw(buffers, solid, p, light, 0);
            renderGolem(pose, buffers, light, stroke, leverRad, phase, time, working);
        }

        // Translucent water fill and verdigris-framed glass shell (glass omitted under Iris shader packs)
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
        TextureAtlasSprite iceSprite = sprite(ICE);
        TextureAtlasSprite glowSprite = sprite(GLOW);
        PoseStack.Pose cp = SCRATCH_POSE.last();
        for (int i = 0; i < 4; i++) {
            float a = time * speed + i * Mth.HALF_PI;
            float cx = CHAMBER_CX + Mth.cos(a) * 1.35f;
            float cz = CHAMBER_CZ + Mth.sin(a) * 2.2f;
            float cy = Mth.clamp(waterSurface - 0.7f - (i & 1) * 1.2f + 0.32f * Mth.sin(time * 0.11f + i * 1.7f),
                    WATER_BOTTOM + 0.55f, WATER_TOP - 0.55f);
            float sz = 0.36f + 0.12f * frac;
            SCRATCH_QUAT.rotationYXZ(time * 0.045f + i * 1.1f, 0.65f, 0.45f);
            cp.pose().set(p.pose()).translate(cx * PIXEL, cy * PIXEL, cz * PIXEL).rotate(SCRATCH_QUAT);
            cp.normal().set(p.normal()).rotate(SCRATCH_QUAT);
            TextureAtlasSprite s = (i & 1) == 0 ? iceSprite : glowSprite;
            int col = (i & 1) == 0 ? 0xFFC8F6FF : 0xFF90EEFF;
            box(vc, cp, -sz, -sz, -sz, sz, sz, sz, s, col, LightTexture.FULL_BRIGHT);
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
        boolean pack = JarWholeRenderer.shaderPackActive();
        VertexConsumer tv = buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        if (water > 0.005f) {
            float top = WATER_BOTTOM + (WATER_TOP - WATER_BOTTOM) * Math.min(1f, water);
            box(tv, p, 8.30f, WATER_BOTTOM, 2.70f, 14.10f, top, 11.90f, WATER, 0xD0386EC8, light);
        }
        if (!pack) {
            box(tv, p, 8.15f, 6.05f, 2.55f, 14.25f, 13.55f, 12.05f, GLASS, 0x88E8F8FF, light);
        }
    }

    private static void bakeBody(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Dark brick plinth with brass corner trim and front analog gauge
        box(vc, p, 0.4f, 0f, 0.4f, 15.6f, 1.0f, 15.6f, DARK, WHITE, 0);
        box(vc, p, 0.9f, 1.0f, 0.9f, 15.1f, 4.4f, 15.1f, BRICK, BRICK_TINT, 0);
        box(vc, p, 0.6f, 4.4f, 0.6f, 15.4f, 5.2f, 15.4f, DARK, WHITE, 0);
        for (float[] c : PLINTH_CORNERS) {
            box(vc, p, c[0], 1.0f, c[1], c[0] + 1.2f, 4.4f, c[1] + 1.2f, BRASS, 0xFFD8B878, 0);
        }
        // Tiny front analog gauge (front-right plinth under the pump cylinder)
        box(vc, p, 1.9f, 1.2f, 0.56f, 5.1f, 4.4f, 1.0f, BRASS, 0xFFE6C472, 0);
        fitWall(vc, p, 2.2f, 1.5f, 4.8f, 4.1f, 0.52f, GAUGE, WHITE, 0);
        box(vc, p, 3.2f, 4.3f, 0.65f, 3.8f, 5.0f, 1.0f, BRASS, WHITE, 0);

        // Rear suction intake collar (Z 13.6..16.0) with brass mounting flange and dark grate facing into adjacent water
        box(vc, p, 4.8f, 5.4f, 13.6f, 11.2f, 11.8f, 15.4f, COPPER, WHITE, 0);
        box(vc, p, 4.3f, 11.3f, 15.1f, 11.7f, 12.2f, 16.0f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 4.3f, 5.0f, 15.1f, 11.7f, 5.9f, 16.0f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 10.8f, 5.9f, 15.1f, 11.7f, 11.3f, 16.0f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 4.3f, 5.9f, 15.1f, 5.2f, 11.3f, 16.0f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 5.2f, 5.9f, 14.5f, 10.8f, 11.3f, 15.2f, DARK, 0xFF2A2E34, 0);
        for (float gy : new float[]{6.95f, 8.35f, 9.75f}) {
            box(vc, p, 5.2f, gy, 15.35f, 10.8f, gy + 0.5f, 15.85f, DARK, 0xFF707880, 0);
        }
        for (float gx : new float[]{6.8f, 8.7f}) {
            box(vc, p, gx, 5.9f, 15.35f, gx + 0.5f, 11.3f, 15.85f, DARK, 0xFF707880, 0);
        }
        box(vc, p, 8.6f, 6.8f, 12.6f, 11.0f, 9.2f, 13.8f, COPPER, WHITE, 0);

        // Upper left/center: verdigris frame for the transparent water chamber + frosted snow cap
        box(vc, p, 7.2f, 5.2f, 1.6f, 15.2f, 6.0f, 13.0f, FRAME, WHITE, 0);
        box(vc, p, 7.2f, 13.6f, 1.6f, 15.2f, 14.4f, 13.0f, FRAME, WHITE, 0);
        for (float[] c : CHAMBER_CORNERS) {
            box(vc, p, c[0], 6.0f, c[1], c[0] + 0.8f, 13.6f, c[1] + 0.8f, FRAME, WHITE, 0);
        }
        box(vc, p, 7.6f, 14.4f, 2.0f, 14.8f, 15.0f, 12.6f, BRASS, 0xFFE0BC70, 0);
        box(vc, p, 7.8f, 15.0f, 2.2f, 14.6f, 15.7f, 12.4f, SNOW, WHITE, 0);
        for (float[] ic : ICICLES) {
            box(vc, p, ic[0], 15.0f - ic[1], 1.5f, ic[0] + 0.5f, 15.0f, 2.0f, ICE, WHITE, 0);
        }
        box(vc, p, 9.8f, 15.6f, 5.9f, 12.6f, 16.2f, 8.7f, BRASS, 0xFFE0BC70, 0);

        // Upper right: vertical copper/brass pump cylinder, crossover pipe, and lever fulcrum bracket
        box(vc, p, 1.4f, 5.2f, 4.8f, 6.4f, 6.0f, 10.4f, BRASS, 0xFFD8B878, 0);
        box(vc, p, 1.9f, 6.0f, 5.3f, 5.9f, 11.8f, 9.9f, COPPER, WHITE, 0);
        box(vc, p, 1.6f, 7.6f, 5.0f, 6.2f, 8.3f, 10.2f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 1.6f, 9.8f, 5.0f, 6.2f, 10.5f, 10.2f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, 2.3f, 11.8f, 5.7f, 5.5f, 12.5f, 9.5f, BRASS, 0xFFE8C878, 0);
        box(vc, p, 5.8f, 7.4f, 6.8f, 7.6f, 9.0f, 8.4f, COPPER, WHITE, 0);
        box(vc, p, 6.3f, 7.1f, 6.5f, 7.1f, 9.3f, 8.7f, BRASS, LIGHT_BRASS, 0);
        // Fulcrum post and pivot hub
        box(vc, p, 6.0f, 11.6f, 7.0f, 6.9f, 14.5f, 8.2f, DARK, WHITE, 0);
        box(vc, p, 5.8f, 13.6f, 6.8f, 7.1f, 14.4f, 8.4f, BRASS, LIGHT_BRASS, 0);
    }

    private static void bakeBracket(VertexConsumer vc, PoseStack pose) {
        MachineParts.platform(vc, pose, -3.4f, 1.4f, 10.2f, 5.2f, 10.0f, 4.8f, 0.7f, 0);
    }

    private static void bakeLever(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Horizontal brass rocker beam pivoted at (0, 0, 0), spanning across piston yoke (-2.55) to T-handle (-5.75)
        box(vc, p, -5.85f, -0.35f, -0.35f, 0.65f, 0.35f, 0.35f, BRASS, LIGHT_BRASS, 0);
        box(vc, p, -2.95f, -0.50f, -0.55f, -2.15f, 0.50f, 0.55f, DARK, WHITE, 0);
        box(vc, p, -6.15f, -0.45f, -2.45f, -5.35f, 0.45f, 2.45f, BRASS, 0xFFF2D070, 0);
        box(vc, p, -6.20f, -0.50f, -2.75f, -5.30f, 0.50f, -2.45f, COPPER, WHITE, 0);
        box(vc, p, -6.20f, -0.50f, 2.45f, -5.30f, 0.50f, 2.75f, COPPER, WHITE, 0);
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
                box(vc, p, ox - 0.95f, 16.0f, oz - 0.95f, ox + 0.95f, 32.1f, oz + 0.95f, BRASS, WHITE, light);
                box(vc, p, ox - 1.25f, 23.8f, oz - 1.25f, ox + 1.25f, 25.0f, oz + 1.25f, ICE, WHITE, light);
                box(vc, p, ox - 1.20f, 32.1f, oz - 1.20f, ox + 1.20f, 34.3f, oz + 1.20f, BRASS, 0xFFE8C878, light);
            }
            float tx = 8f + d.getStepX() * 16f, tz = 8f + d.getStepZ() * 16f;
            if (d.getAxis() == Direction.Axis.X) {
                box(vc, p, ox - 0.90f, 32.35f, Math.min(oz, 8f) - 0.90f, ox + 0.90f, 34.05f, Math.max(oz, 8f) + 0.90f, BRASS, 0xFFE8C878, light);
                box(vc, p, Math.min(ox, tx) - 0.95f, 32.3f, 8f - 0.95f, Math.max(ox, tx) + 0.95f, 34.1f, 8f + 0.95f, BRASS, 0xFFE8C878, light);
                float cx = 8f + d.getStepX() * 11.4f;
                box(vc, p, cx - 0.8f, 32.0f, 8f - 1.3f, cx + 0.8f, 34.4f, 8f + 1.3f, ICE, WHITE, light);
            } else {
                box(vc, p, Math.min(ox, 8f) - 0.90f, 32.35f, oz - 0.90f, Math.max(ox, 8f) + 0.90f, 34.05f, oz + 0.90f, BRASS, 0xFFE8C878, light);
                box(vc, p, 8f - 0.95f, 32.3f, Math.min(oz, tz) - 0.95f, 8f + 0.95f, 34.1f, Math.max(oz, tz) + 0.95f, BRASS, 0xFFE8C878, light);
                float cz = 8f + d.getStepZ() * 11.4f;
                box(vc, p, 8f - 1.3f, 32.0f, cz - 0.8f, 8f + 1.3f, 34.4f, cz + 0.8f, ICE, WHITE, light);
            }
            box(vc, p, tx - 1.2f, 31.4f, tz - 1.2f, tx + 1.2f, 34.2f, tz + 1.2f, BRASS, WHITE, light);
        }
        return any;
    }
}
