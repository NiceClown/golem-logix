package com.golemlogix.client;

import com.golemlogix.blockentity.DistillationTowerBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.DistillationTowerBlock;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.scaledRgb;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * The Cryo-Distillation Tower, three blocks high, drawn from its plinth: an oxblood-burgundy brick plinth with blood-red
 * runes, brass valves, and a gauge; a glass column with a rising arterial crimson blood level, crimson vapour condenser
 * column, and five glowing coil rings shifting from crimson through amber and violet to icy cyan; a louvred bronze/brass
 * head under snow and icicles with overhead pipes to adjacent jars; and a copper golem turning the side feed valve while active.
 * <p>
 * Pixels in the north-facing frame: front is Z 0, viewer's right is -X; Y 0..48.
 */
public class DistillationTowerRenderer extends LegacyBer<DistillationTowerBlockEntity> {
    private static final Identifier GLOW = mcBlock("white_concrete");
    private static final Identifier TOWER_BRICK = modBlock("sc16_tower_brick");
    private static final Identifier TOWER_BLOOD = modBlock("sc16_tower_blood");
    private static final Identifier TOWER_VAPOUR = modBlock("sc16_tower_vapour");
    private static final float COLUMN_BOTTOM = 14.5f, COLUMN_TOP = 33.5f;
    /** Coil ring colours from bottom to top: blood, ember, violet, indigo, ice. */
    private static final int[] COIL_COLORS = {0xD02424, 0xE8661E, 0xC03CB0, 0x7A5CFF, 0x5CE6F8};
    private static final float[] PLINTH_VALVE_X = {9.4f, 12.2f};

    private static final Vector3f GOLEM_POS = new Vector3f(-3.2f * PIXEL, 18f * PIXEL, 3.9f * PIXEL);
    private static final Vector3f FWD_EAST = new Vector3f(1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final BlockPos.MutableBlockPos JAR_PROBE = new BlockPos.MutableBlockPos();
    private static final double CREW_SIGHT_SQ = 40.0 * 40.0;
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    private record Meshes(int atlasEpoch, BerBuffers.Baked lower, BerBuffers.Baked head,
                          BerBuffers.Baked coilRing, BerBuffers.Baked bracket, BerBuffers.Baked wheel) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    BerBuffers.bake(DistillationTowerRenderer::bakeLower),
                    BerBuffers.bake(DistillationTowerRenderer::bakeHead),
                    BerBuffers.bake(DistillationTowerRenderer::bakeCoilRing),
                    BerBuffers.bake((vc, p) -> {
                        box(vc, p.last(), -1f, 14f, 3f, 1f, 34f, 5f, Sc16Tex.COPPER, WHITE, 0);
                        box(vc, p.last(), -5f, 17f, 2f, -1f, 18f, 6f, Sc16Tex.IRON, WHITE, 0);
                    }),
                    BerBuffers.bake((vc, p) -> MachineParts.wheelX(vc, p, 0f, 0f, 0f, 2.4f, 0f, 0)));
        }
        return meshes;
    }

    public DistillationTowerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRender(DistillationTowerBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(DistillationTowerBlock.FACING) || !state.hasProperty(DistillationTowerBlock.SECTION)
                || state.getValue(DistillationTowerBlock.SECTION) != 0) {
            return false;
        }
        return super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(DistillationTowerBlockEntity be) {
        BlockPos p = be.getBlockPos();
        // outlet pipes extend over neighbouring jars
        return new AABB(p.getX() - 1.1, p.getY(), p.getZ() - 1.1, p.getX() + 2.1, p.getY() + 3.3, p.getZ() + 2.1);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void render(DistillationTowerBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(DistillationTowerBlock.FACING)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        int light = LevelRenderer.getLightCoords(level, pos.above());
        int lightTop = LevelRenderer.getLightCoords(level, pos.above(2));
        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float blood = Mth.lerp(partialTick, be.bloodPrev, be.blood);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 53L)) % 72000L) + partialTick;
        Meshes baked = meshes();
        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);

        VertexConsumer vc = buffers.getBuffer(solid);
        // world-aligned outlet pipes connecting to adjacent Cryo-Source Jars
        boolean piped = renderJarPipes(vc, pose.last(), level, pos, lightTop);

        Direction facing = state.getValue(DistillationTowerBlock.FACING);
        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 1.5f, 0.5f) < CREW_SIGHT_SQ;
        float golemTurn = showCrew ? MachineParts.golemTurn(level, pos, facing, 2) : 0f;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.lower().draw(buffers, solid, p, light, 0);
        baked.head().draw(buffers, solid, p, lightTop, 0);

        float runeGlow = 0.45f + 0.55f * work * (0.75f + 0.25f * Mth.sin(time * 0.12f));
        int rune = 0xFF000000 | ((int) (0xF0 * runeGlow) << 16) | ((int) (0x30 * runeGlow) << 8) | (int) (0x28 * runeGlow);
        MachineParts.plinthSightTube(vc, p, 1.4f, 2.4f, 14.6f, 5.4f, 0.6f, rune, work > 0.05f,
                phase * 3.5f + time * 0.45f, 0f, light, showCrew);

        if (!piped) {
            box(vc, p, 2.4f, 48f, 6.6f, 6.6f, 50.2f, 9.4f, Sc16Tex.BRASS, WHITE, lightTop);
            box(vc, p, 1.6f, 47.6f, 6.2f, 2.6f, 50.6f, 9.8f, Sc16Tex.ICE, WHITE, lightTop);
        }

        if (showCrew) {
            float turn = work > 0.05f ? phase * 14f : 0f;
            PoseStack.Pose bp = SCRATCH_POSE.last();
            bp.set(p);
            if (golemTurn != 0f) {
                SCRATCH_QUAT.rotationY(golemTurn * Mth.DEG_TO_RAD);
                bp.pose().rotateAround(SCRATCH_QUAT, 0.5f, 0.5f, 0.5f);
                bp.normal().rotate(SCRATCH_QUAT);
            }
            baked.bracket().draw(buffers, solid, bp, light, 0);

            SCRATCH_QUAT.rotationX(turn * Mth.DEG_TO_RAD);
            bp.pose().translate(-1.2f * PIXEL, 24f * PIXEL, 3.9f * PIXEL).rotate(SCRATCH_QUAT);
            bp.normal().rotate(SCRATCH_QUAT);
            baked.wheel().draw(buffers, solid, bp, light, 0);
        }

        renderCoil(vc, buffers, solid, baked.coilRing(), p, phase, work, time, blood);
        if (showCrew) {
            renderOperatorGolem(p, buffers, golemTurn, light, work, phase, time);
        }
        renderBloodAndGlass(p, buffers, light, blood, work, time);
        pose.popPose();
    }

    private static void renderOperatorGolem(PoseStack.Pose basePose, MultiBufferSource buffers, float golemTurn,
                                            int light, float work, float phase, float time) {
        float reach = work > 0.05f ? -1.2f + 0.15f * Mth.sin(phase * 0.7f) : -0.85f;
        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(reach, 0.25f, reach, -0.25f, 0.2f * Mth.sin(time * 0.013f));
        PoseStack.Pose bp = SCRATCH_POSE.last();
        bp.set(basePose);
        if (golemTurn != 0f) {
            SCRATCH_QUAT.rotationY(golemTurn * Mth.DEG_TO_RAD);
            bp.pose().rotateAround(SCRATCH_QUAT, 0.5f, 0.5f, 0.5f);
            bp.normal().rotate(SCRATCH_QUAT);
        }
        CopperGolemPuppet.render(SCRATCH_POSE, buffers, light, GOLEM_POS, FWD_EAST,
                UP, 0.45f, new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0.1f), 1, null, arms);
    }

    private static void renderBloodAndGlass(PoseStack.Pose p, MultiBufferSource buffers, int light,
                                            float blood, float work, float time) {
        VertexConsumer tv = buffers.getBuffer(RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
        if (blood > 0.002f) {
            float top = bloodLevelY(blood);
            TextureAtlasSprite bloodSprite = sprite(TOWER_BLOOD);
            box(tv, p, 2.8f, COLUMN_BOTTOM + 0.6f, 2.8f, 13.2f, top, 13.2f, bloodSprite, 0xEEFFFFFF, light);
            float wave = work > 0.05f ? 0.12f * Mth.sin(time * 0.35f) : 0f;
            box(tv, p, 2.9f, top - 0.25f + wave, 2.9f, 13.1f, top + wave, 13.1f, bloodSprite, 0xF4F8B0BC, LightCoordsUtil.FULL_BRIGHT);
            if (top < 32.8f) {
                float pulse = 0.85f + 0.15f * Mth.sin(time * 0.09f);
                int vapourAlpha = (int) ((work > 0.05f ? 190 : 135) * pulse);
                box(tv, p, 3.2f, top + 0.15f, 3.2f, 12.8f, 33.20f, 12.8f, sprite(TOWER_VAPOUR), (vapourAlpha << 24) | 0xFFFFFF,
                        work > 0.05f ? LightCoordsUtil.FULL_BRIGHT : light);
            }
        } else {
            // Subtle residual crimson blood-vapour inner condenser column so the glass chamber retains its blood hue even when idle
            float pulse = 0.88f + 0.12f * Mth.sin(time * 0.06f);
            int vapourAlpha = (int) (170 * pulse);
            box(tv, p, 3.2f, 15.55f, 3.2f, 12.8f, 33.20f, 12.8f, sprite(TOWER_VAPOUR), (vapourAlpha << 24) | 0xFFFFFF, light);
        }
        // inset a hair inside the frame rings (15.4 and 33.4) to avoid coplanar z-fighting
        box(tv, p, 2.6f, 15.43f, 2.6f, 13.4f, 33.37f, 13.4f, Sc16Tex.GLASS, 0xFFFCEEEF, light);
    }

    private static void bakeLower(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int oxbloodIron = 0xFFF4E6E8;
        box(vc, p, 0f, 0f, 0f, 16f, 2f, 16f, Sc16Tex.IRON, oxbloodIron, 0);
        // Deep blood-burgundy / dark oxblood-crimson boiler masonry
        box(vc, p, 0.6f, 2f, 0.6f, 15.4f, 13f, 15.4f, TOWER_BRICK, WHITE, 0);
        box(vc, p, 0f, 13f, 0f, 16f, 14.4f, 16f, Sc16Tex.IRON, oxbloodIron, 0);
        // Stepped aged-brass front feed valves
        for (float x : PLINTH_VALVE_X) {
            box(vc, p, x, 7.2f, -0.15f, x + 1.5f, 8.6f, 0.65f, Sc16Tex.BRASS, Sc16Tex.BRASS_DIM, 0);
            box(vc, p, x - 0.35f, 8.6f, -0.25f, x + 1.85f, 9.25f, 0.55f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, 0);
        }
        // Aged-brass framed front pressure gauge + stem
        box(vc, p, 1.8f, 6.6f, 0.46f, 7.4f, 12.2f, 0.72f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, 0);
        fitWall(vc, p, 2.2f, 7.0f, 7.0f, 11.8f, 0.42f, Sc16Tex.GAUGE, WHITE, 0);
        box(vc, p, 4.2f, 5.8f, 0.35f, 5.0f, 6.6f, 0.72f, Sc16Tex.BRASS, Sc16Tex.BRASS_DIM, 0);
        for (int[] c : new int[][]{{1, 1}, {14, 1}, {1, 14}, {14, 14}}) {
            box(vc, p, c[0], 14.4f, c[1], c[0] + 1f, 34.4f, c[1] + 1f, Sc16Tex.FRAME, WHITE, 0);
        }
        box(vc, p, 1f, 14.4f, 1f, 15f, 15.4f, 15f, Sc16Tex.BRONZE, WHITE, 0);
        box(vc, p, 1f, 33.4f, 1f, 15f, 34.4f, 15f, Sc16Tex.BRONZE, WHITE, 0);
    }

    private static void bakeHead(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 2f, 34.4f, 2f, 14f, 44f, 14f, Sc16Tex.BRONZE, WHITE, 0);
        for (int y = 35; y <= 43; y += 2) {
            box(vc, p, 1f, y, 1f, 15f, y + 1f, 15f, Sc16Tex.BRASS, WHITE, 0);
        }
        box(vc, p, 1f, 44f, 1f, 15f, 46f, 15f, Sc16Tex.SNOW, WHITE, 0);
        box(vc, p, 4f, 46f, 4f, 12f, 47f, 12f, Sc16Tex.SNOW, WHITE, 0);
        for (int[] ic : new int[][]{{2, 2}, {6, 1}, {9, 3}, {13, 2}}) {
            box(vc, p, ic[0], 44f - ic[1], 0.5f, ic[0] + 1f, 44f, 1.5f, Sc16Tex.ICE, WHITE, 0);
        }
        box(vc, p, 7f, 47f, 7f, 9f, 50f, 9f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 6f, 50f, 6f, 10f, 51f, 10f, Sc16Tex.ICE, WHITE, 0);
    }

    /** Pixel Y height of the blood surface for tank fill fraction {@code blood} ({@code 0..1}). */
    private static float bloodLevelY(float blood) {
        return COLUMN_BOTTOM + 0.6f + (COLUMN_TOP - COLUMN_BOTTOM - 1.2f) * Math.min(1f, blood);
    }

    private static void bakeCoilRing(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite glowSprite = sprite(GLOW);
        for (int i = 0; i < 12; i++) {
            float a = i * Mth.TWO_PI / 12f;
            float cx = Mth.cos(a) * 3.9f, cz = Mth.sin(a) * 3.9f;
            float dy = (i / 12f) * 1.2f;
            box(vc, p, cx - 0.75f, dy - 0.45f, cz - 0.75f, cx + 0.75f, dy + 0.45f, cz + 0.75f, glowSprite, WHITE, 0);
        }
    }

    /** Five helical coil rings climbing the column; rings submerged in blood glow and pulse while distilling. */
    private static void renderCoil(VertexConsumer vc, MultiBufferSource buffers, RenderType solid, BerBuffers.Baked coilRing,
                                   PoseStack.Pose basePose, float phase, float work, float time, float blood) {
        float surface = blood > 0.002f ? bloodLevelY(blood) : COLUMN_BOTTOM;
        PoseStack.Pose cp = SCRATCH_POSE.last();
        for (int k = 0; k < COIL_COLORS.length; k++) {
            float y = COLUMN_BOTTOM + 2.6f + k * 3.6f;
            float pulse = 0.5f + 0.5f * Mth.sin(phase * 1.6f - k * 1.2f);
            float idleFloor = k == 0 ? 0.34f : (k == 1 ? 0.24f : 0.14f);
            float b = y > surface ? idleFloor : 0.35f + 0.65f * (0.25f + 0.75f * work) * (0.55f + 0.45f * pulse);
            int col = scaledRgb(COIL_COLORS[k], b);
            SCRATCH_QUAT.rotationY((phase * 22f + k * 17f) * Mth.DEG_TO_RAD);
            cp.set(basePose);
            cp.pose().translate(8f * PIXEL, y * PIXEL, 8f * PIXEL).rotate(SCRATCH_QUAT);
            cp.normal().rotate(SCRATCH_QUAT);
            coilRing.draw(buffers, solid, cp, LightCoordsUtil.FULL_BRIGHT, col);
        }
        // Blood-crimson lower riser core transitioning to cryo-cyan upper condenser core
        float g = 0.2f + 0.5f * work * (0.8f + 0.2f * Mth.sin(time * 0.2f));
        float bg = 0.38f + 0.52f * work * (0.8f + 0.2f * Mth.sin(time * 0.2f));
        int bloodCore = 0xFF000000 | ((int) (0xE0 * bg) << 16) | ((int) (0x24 * bg) << 8) | (int) (0x30 * bg);
        int cryoCore = 0xFF000000 | ((int) (0x60 * g) << 16) | ((int) (0xC8 * g) << 8) | (int) (0xFF * g);
        float midY = COLUMN_BOTTOM + 10.5f;
        box(vc, basePose, 7.4f, COLUMN_BOTTOM + 2f, 7.4f, 8.6f, midY, 8.6f, sprite(GLOW), bloodCore, LightCoordsUtil.FULL_BRIGHT);
        box(vc, basePose, 7.4f, midY, 7.4f, 8.6f, COLUMN_TOP - 1.5f, 8.6f, sprite(GLOW), cryoCore, LightCoordsUtil.FULL_BRIGHT);
    }

    /** Overhead brass outlet pipes running from the tower riser down into adjacent Cryo-Source Jars. */
    private static boolean renderJarPipes(VertexConsumer vc, PoseStack.Pose p, Level level, BlockPos base, int light) {
        boolean any = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            JAR_PROBE.set(base.getX() + d.getStepX(), base.getY(), base.getZ() + d.getStepZ());
            BlockState s = level.getBlockState(JAR_PROBE);
            if (!(s.getBlock() instanceof CryoJarBlock) || s.getValue(CryoJarBlock.HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }
            JAR_PROBE.setY(base.getY() + 2);
            if (!level.getBlockState(JAR_PROBE).isAir()) {
                continue;
            }
            any = true;
            pipeRun(vc, p, d, 1.4f, 14.4f, 1.0f, 47.8f, 49.8f, Sc16Tex.BRASS, WHITE, light);
            pipeRun(vc, p, d, 7.4f, 8.4f, 1.3f, 47.5f, 50.1f, Sc16Tex.ICE, WHITE, light);
            pipeRun(vc, p, d, 14.4f, 17.6f, 1.6f, 47.2f, 50.4f, Sc16Tex.BRASS, WHITE, light);
            pipeRun(vc, p, d, 14.8f, 17.2f, 1.2f, 32.4f, 47.2f, Sc16Tex.BRASS, WHITE, light);
            pipeRun(vc, p, d, 14.6f, 17.4f, 1.4f, 38.6f, 39.4f, Sc16Tex.ICE, WHITE, light);
        }
        return any;
    }

    private static void pipeRun(VertexConsumer vc, PoseStack.Pose p, Direction d, float u0, float u1, float halfW,
                                float y0, float y1, Identifier tex, int tint, int light) {
        float a0 = 8 + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u0 : -u1);
        float a1 = 8 + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u1 : -u0);
        if (d.getAxis() == Direction.Axis.X) {
            box(vc, p, a0, y0, 8 - halfW, a1, y1, 8 + halfW, tex, tint, light);
        } else {
            box(vc, p, 8 - halfW, y0, a0, 8 + halfW, y1, a1, tex, tint, light);
        }
    }
}
