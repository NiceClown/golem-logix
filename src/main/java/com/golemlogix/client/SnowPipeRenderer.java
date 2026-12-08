package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PipeBlockEntity;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Block-entity renderer for Snow Pipes:
 * <ul>
 * <li>End plugs and Victorian warehouse docks ({@link PipeWarehouseRenderer}) on plugged sides and dead ends.</li>
 * <li>Clockwork split-flap &amp; snowman cuckoo semaphore tally boxes on straight horizontal runs (every sixth block).</li>
 * <li>Snowman couriers and hanging copper-golem delivery arms running through powered networks ({@link PipeRunnerRenderer},
 * routed by {@link PipeRunners}).</li>
 * </ul>
 */
public class SnowPipeRenderer implements BlockEntityRenderer<PipeBlockEntity> {
    public static final ModelResourceLocation PLUG_BASIC = plugModel("basic_snow_pipe_plug");
    public static final ModelResourceLocation PLUG_DENSE = plugModel("dense_frost_pipe_plug");
    /** Warehouse dock door: a dead end elected as a warehouse is closed by a brass iris airlock with a golem emblem lock rather than a plug. */
    public static final ModelResourceLocation DOCK_BASIC = plugModel("basic_snow_pipe_dock");
    public static final ModelResourceLocation DOCK_DENSE = plugModel("dense_frost_pipe_dock");
    /** Tally boxes: baked 2-digit and 3-digit wide housings, drawn every sixth block of a straight horizontal pipe. */
    public static final ModelResourceLocation LAMP_BASIC = plugModel("basic_snow_pipe_lamp");
    public static final ModelResourceLocation LAMP_DENSE = plugModel("dense_frost_pipe_lamp");
    public static final ModelResourceLocation LAMP_BASIC_WIDE = plugModel("basic_snow_pipe_lamp_wide");
    public static final ModelResourceLocation LAMP_DENSE_WIDE = plugModel("dense_frost_pipe_lamp_wide");

    private static final ResourceLocation PIPE_FLAP_DIGITS = ResourceLocation.fromNamespaceAndPath(
            GolemLogixMod.MOD_ID, "textures/entity/pipe_flap_digits.png");
    private static final ResourceLocation TALLY_CRYSTAL = modBlock("pipe_tally_crystal");
    private static final ResourceLocation TALLY_LANTERN = modBlock("pipe_tally_lantern");
    private static final ResourceLocation TALLY_SNOW = modBlock("pipe_tally_snow");
    private static final ResourceLocation TALLY_DARK = modBlock("pipe_tally_dark");
    private static final ResourceLocation TALLY_SCARF = modBlock("pipe_tally_scarf");
    private static final ResourceLocation TALLY_CARROT = modBlock("pipe_tally_carrot");
    private static final ResourceLocation TALLY_WALNUT = modBlock("pipe_tally_walnut");
    private static final ResourceLocation TALLY_BRASS = modBlock("pipe_tally_brass");
    private static final ResourceLocation TALLY_FLAG = modBlock("pipe_tally_flag");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int CRYSTAL_DIM = 0xFF283642;
    private static final int CRYSTAL_CYAN = 0xFF6EF0FF;
    private static final int CRYSTAL_AMBER = 0xFFFFC458;
    private static final int CRYSTAL_CRIMSON = 0xFFFF5244;

    static final Direction[] DIRS = Direction.values();
    private static final Quaternionf ROT_LAMP_X = Axis.YP.rotationDegrees(-90f);
    private static final Quaternionf ROT_FLAG_YAW = Axis.YP.rotationDegrees(-48f);
    private static final PoseStack LAMP_POSE = new PoseStack();
    private static final double WAREHOUSE_DECOR_SIGHT_SQ = 28.0 * 28.0;
    private static final double LAMP_DETAIL_SIGHT_SQ = 28.0 * 28.0;

    /** Pre-baked directional plugs, warehouse docks/interiors, tally boxes (normal &amp; 3-digit wide), lantern cores, and cuckoo snowman parts. */
    private record PipeMeshes(TextureAtlasSprite atlasMark, BakedModel modelMark,
                              Baked[][] plugs, Baked[][] plugGlow,
                              Baked[][] docks, Baked[][] dockGlow,
                              Baked[][] warehouseDecor, Baked[][] warehouseWarm,
                              Baked[][] lamps, Baked[][] lampWarm,
                              Baked[][] lampsWide, Baked[][] lampWarmWide,
                              Baked snowman, Baked flagArm) {
    }

    private static PipeMeshes pipeMeshes;

    private static PipeMeshes pipeMeshes() {
        TextureAtlasSprite atlasMark = PixelMesh.sprite(MachineParts.BRASS);
        BakedModel modelMark = Minecraft.getInstance().getModelManager().getModel(PLUG_BASIC);
        if (pipeMeshes == null || pipeMeshes.atlasMark() != atlasMark || pipeMeshes.modelMark() != modelMark) {
            Baked[][] plugs = new Baked[2][6];
            Baked[][] plugGlow = new Baked[2][6];
            Baked[][] docks = new Baked[2][6];
            Baked[][] dockGlow = new Baked[2][6];
            Baked[][] warehouseDecor = new Baked[2][6];
            Baked[][] warehouseWarm = new Baked[2][6];
            Baked[][] lamps = new Baked[2][2];
            Baked[][] lampWarm = new Baked[2][2];
            Baked[][] lampsWide = new Baked[2][2];
            Baked[][] lampWarmWide = new Baked[2][2];
            for (int d = 0; d < 2; d++) {
                boolean dense = d == 1;
                ModelResourceLocation plugId = dense ? PLUG_DENSE : PLUG_BASIC;
                ModelResourceLocation dockId = dense ? DOCK_DENSE : DOCK_BASIC;
                ModelResourceLocation lampId = dense ? LAMP_DENSE : LAMP_BASIC;
                ModelResourceLocation lampWideId = dense ? LAMP_DENSE_WIDE : LAMP_BASIC_WIDE;
                for (int i = 0; i < DIRS.length; i++) {
                    Direction dir = DIRS[i];
                    plugs[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        Baked.drawModelShaded(p.last(), vc, plugId, 0, false);
                    });
                    plugGlow[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        Baked.drawModelShaded(p.last(), vc, plugId, LightTexture.FULL_BRIGHT, true);
                    });
                    docks[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        Baked.drawModelShaded(p.last(), vc, dockId, 0, false);
                    });
                    dockGlow[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        Baked.drawModelShaded(p.last(), vc, dockId, LightTexture.FULL_BRIGHT, true);
                    });
                    if (dir.getAxis().isHorizontal()) {
                        warehouseDecor[d][i] = Baked.bake((vc, p) -> {
                            Quads.orient(p, dir);
                            PipeWarehouseRenderer.bakeDecorations(p, vc, dense, false);
                        });
                        warehouseWarm[d][i] = Baked.bake((vc, p) -> {
                            Quads.orient(p, dir);
                            PipeWarehouseRenderer.bakeDecorations(p, vc, dense, true);
                        });
                    }
                }
                for (int ax = 0; ax < 2; ax++) {
                    boolean axisX = ax == 1;
                    lamps[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        Baked.drawModel(p.last(), vc, lampId);
                    });
                    lampWarm[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        bakeLanternCores(p.last(), vc, dense, false);
                    });
                    lampsWide[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        Baked.drawModel(p.last(), vc, lampWideId);
                    });
                    lampWarmWide[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        bakeLanternCores(p.last(), vc, dense, true);
                    });
                }
            }
            Baked snowman = Baked.bake(SnowPipeRenderer::bakeCupolaSnowman);
            Baked flagArm = Baked.bake(SnowPipeRenderer::bakeSemaphoreArm);
            pipeMeshes = new PipeMeshes(atlasMark, modelMark, plugs, plugGlow, docks, dockGlow, warehouseDecor, warehouseWarm,
                    lamps, lampWarm, lampsWide, lampWarmWide, snowman, flagArm);
        }
        return pipeMeshes;
    }

    private static void orientLampPose(PoseStack p, boolean axisX) {
        if (axisX) {
            p.translate(0.5f, 0.5f, 0.5f);
            p.mulPose(ROT_LAMP_X);
            p.translate(-0.5f, -0.5f, -0.5f);
        }
    }

    private static void orientLampPose(PoseStack.Pose p, boolean axisX) {
        if (axisX) {
            p.pose().translate(0.5f, 0.5f, 0.5f).rotate(ROT_LAMP_X).translate(-0.5f, -0.5f, -0.5f);
            p.normal().rotate(ROT_LAMP_X);
        }
    }

    private static void bakeLanternCores(PoseStack.Pose p, VertexConsumer vc, boolean dense, boolean wide) {
        float bx = dense ? 15.35f : 13.25f;
        float dy = dense ? 2.20f : 0f;
        float dz = wide ? 1.60f : 0f;
        TextureAtlasSprite s = sprite(TALLY_LANTERN);
        float u0 = s.getU0(), v0 = s.getV0(), u1 = s.getU1(), v1 = s.getV1();
        float x0 = bx + 0.98f, x1 = bx + 1.78f;
        float y0 = 5.18f + dy, y1 = 6.22f + dy;
        for (int sideSign : new int[]{-1, 1}) {
            float z0 = (sideSign > 0 ? 12.08f + dz : 3.04f - dz) + 0.08f;
            float z1 = (sideSign > 0 ? 12.96f + dz : 3.92f - dz) - 0.08f;
            quad(vc, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u0, v0, u1, v1, WHITE, LightTexture.FULL_BRIGHT, 1, 0, 0);
            quad(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u0, v0, u1, v1, WHITE, LightTexture.FULL_BRIGHT, -1, 0, 0);
            quad(vc, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, v0, u1, v1, WHITE, LightTexture.FULL_BRIGHT, 0, 0, -1);
            quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v0, u1, v1, WHITE, LightTexture.FULL_BRIGHT, 0, 0, 1);
        }
    }

    /** Miniature blocky Snowman standing at local feet (0, 0, 0) inside the cuckoo cupola, facing +X. */
    private static void bakeCupolaSnowman(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite snow = sprite(TALLY_SNOW);
        TextureAtlasSprite dark = sprite(TALLY_DARK);
        TextureAtlasSprite scarf = sprite(TALLY_SCARF);
        // Lower & upper snowball torso + coal chest buttons
        box(vc, p, -0.45f, 0.00f, -0.45f, 0.45f, 0.64f, 0.45f, snow, WHITE, 0);
        box(vc, p, -0.40f, 0.64f, -0.40f, 0.40f, 1.16f, 0.40f, snow, WHITE, 0);
        box(vc, p, 0.40f, 0.78f, -0.05f, 0.44f, 0.88f, 0.05f, dark, WHITE, 0);
        box(vc, p, 0.40f, 0.96f, -0.05f, 0.44f, 1.06f, 0.05f, dark, WHITE, 0);
        // Red wool scarf collar + trailing chest tail
        box(vc, p, -0.43f, 1.16f, -0.43f, 0.43f, 1.36f, 0.43f, scarf, WHITE, 0);
        box(vc, p, 0.40f, 0.78f, 0.10f, 0.48f, 1.16f, 0.34f, scarf, WHITE, 0);
        // Snowman head, coal eyes & carrot nose
        box(vc, p, -0.38f, 1.36f, -0.38f, 0.38f, 2.06f, 0.38f, snow, WHITE, 0);
        box(vc, p, 0.38f, 1.74f, -0.24f, 0.42f, 1.86f, -0.12f, dark, WHITE, 0);
        box(vc, p, 0.38f, 1.74f, 0.12f, 0.42f, 1.86f, 0.24f, dark, WHITE, 0);
        box(vc, p, 0.38f, 1.60f, -0.06f, 0.72f, 1.72f, 0.06f, TALLY_CARROT, WHITE, 0);
        // Black & crimson-ribbon top hat
        box(vc, p, -0.48f, 2.06f, -0.48f, 0.48f, 2.18f, 0.48f, dark, WHITE, 0);
        box(vc, p, -0.36f, 2.18f, -0.36f, 0.36f, 2.30f, 0.36f, scarf, WHITE, 0);
        box(vc, p, -0.36f, 2.30f, -0.36f, 0.36f, 2.68f, 0.36f, dark, WHITE, 0);
        // Left resting stick arm
        box(vc, p, -0.08f, 0.66f, 0.40f, 0.12f, 1.12f, 0.58f, TALLY_WALNUT, WHITE, 0);
    }

    /** Right stick arm + tucked brass flagpole + double-sided crimson-and-gold semaphore flag, pivoted at shoulder (0, 0, 0). */
    private static void bakeSemaphoreArm(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.07f, -0.22f, -0.46f, 0.07f, -0.04f, 0.00f, TALLY_WALNUT, WHITE, 0);
        // Hand grip connecting arm end to tucked flagpole base
        box(vc, p, -0.06f, -0.24f, -0.62f, 0.06f, -0.08f, -0.46f, TALLY_WALNUT, WHITE, 0);
        box(vc, p, -0.05f, -0.24f, -0.71f, 0.05f, 0.60f, -0.61f, TALLY_BRASS, WHITE, 0);
        TextureAtlasSprite flag = sprite(TALLY_FLAG);
        float u0 = flag.getU0(), v0 = flag.getV0(), u1 = flag.getU1(), v1 = flag.getV1();
        quad(vc, p, 0.02f, 0.12f, -0.68f, 0.02f, 0.12f, -1.26f, 0.02f, 0.58f, -1.26f, 0.02f, 0.58f, -0.68f, u0, v0, u1, v1, WHITE, 0, 1, 0, 0);
        quad(vc, p, -0.02f, 0.12f, -1.26f, -0.02f, 0.12f, -0.68f, -0.02f, 0.58f, -0.68f, -0.02f, 0.58f, -1.26f, u1, v0, u0, v1, WHITE, 0, -1, 0, 0);
    }

    public SnowPipeRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static ModelResourceLocation plugModel(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/" + name));
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRender(PipeBlockEntity be, Vec3 cameraPosition) {
        BlockPos pos = be.getBlockPos();
        double distSq = cameraPosition.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (distSq > 48.0 * 48.0) {
            return false;
        }
        Level level = be.getLevel();
        if (level == null) {
            return false;
        }
        BlockState state = be.getBlockState();
        if (be.cachedTerminalMask(state) != 0 || be.cachedHasLamp(state)) {
            return true;
        }
        if (distSq > 32.0 * 32.0 || !state.hasProperty(GolemProperties.ACTIVE) || !state.getValue(GolemProperties.ACTIVE)) {
            return false;
        }
        return PipeRunners.mayVisit(level, pos, level.getGameTime());
    }

    /** Clears static client-side pipe caches (warehouse election and cargo samples) on world/dimension unload. */
    public static void clearCaches() {
        PipeWarehouseRenderer.clearCache();
        PipeRunnerRenderer.clearCache();
    }

    /** Clears pre-baked meshes on client resource reload. */
    public static void clearBaked() {
        pipeMeshes = null;
        PipeRunnerRenderer.clearBaked();
    }

    /** Bitmask of terminal directions ({@code 1 << dir.ordinal()}); avoids list/array allocations per pipe. */
    static int terminalMask(PipeBlockEntity be, BlockState state) {
        return be.cachedTerminalMask(state);
    }

    /**
     * Returns the dead-end / terminal directions of this pipe:
     * <ol>
     * <li>Any side with an installed plug ({@code isPlugged}).</li>
     * <li>Any open dead end of a pipe run (exactly 1 {@code PIPE} link with {@code NONE} opposite).</li>
     * <li>The blind end opposite a single device link on a lone pipe.</li>
     * </ol>
     */
    public static List<Direction> getTerminalDirections(PipeBlockEntity be, BlockState state) {
        int mask = terminalMask(be, state);
        List<Direction> terminals = new ArrayList<>(2);
        for (int i = 0; i < DIRS.length; i++) {
            if ((mask & (1 << i)) != 0) {
                terminals.add(DIRS[i]);
            }
        }
        return terminals;
    }

    /** Whether this horizontal pipe dead end is elected as a Victorian warehouse (at most one within 3 blocks). */
    public static boolean isWarehouse(Level level, BlockPos pos, Direction dir) {
        return PipeWarehouseRenderer.isWarehouse(level, pos, dir);
    }

    @Override
    public void render(PipeBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        BlockState state = be.getBlockState();
        double distSq = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f);
        renderPlugsAndWarehouses(be, state, pose, buffers, light, overlay, distSq);
        if (be.cachedHasLamp(state)) {
            renderHeatLamp(be, level, state, partialTick, pose, buffers, light, distSq);
        }
        if (distSq > 32.0 * 32.0 || !state.hasProperty(GolemProperties.ACTIVE) || !state.getValue(GolemProperties.ACTIVE)) {
            return;
        }
        PipeRunnerRenderer.renderRunner(level, be.getBlockPos(), state, partialTick, pose, buffers, light, overlay);
    }

    /** Plugs and warehouse docks on closed sides and dead ends (pre-baked per orientation to avoid per-frame quad transforms). */
    private static void renderPlugsAndWarehouses(PipeBlockEntity be, BlockState state, PoseStack pose,
                                                 MultiBufferSource buffers, int light, int overlay, double distSq) {
        int mask = be.cachedTerminalMask(state);
        if (mask == 0) {
            return;
        }
        boolean dense = be.cachedDense(state);
        int dIdx = dense ? 1 : 0;
        PipeMeshes meshes = pipeMeshes();
        RenderType cutout = RenderType.cutout();
        PoseStack.Pose current = pose.last();
        BlockPos pos = be.getBlockPos();
        boolean nearDecor = distSq < WAREHOUSE_DECOR_SIGHT_SQ;
        for (int i = 0; i < DIRS.length; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            Direction d = DIRS[i];
            boolean warehouse = be.getLevel() != null && PipeWarehouseRenderer.isWarehouse(be.getLevel(), pos, d);
            if (warehouse) {
                meshes.docks()[dIdx][i].draw(buffers, cutout, current, light, 0);
                meshes.dockGlow()[dIdx][i].draw(buffers, cutout, current, LightTexture.FULL_BRIGHT, 0);
                if (nearDecor && meshes.warehouseDecor()[dIdx][i] != null) {
                    meshes.warehouseDecor()[dIdx][i].draw(buffers, cutout, current, light, 0);
                    meshes.warehouseWarm()[dIdx][i].draw(buffers, cutout, current, LightTexture.FULL_BRIGHT, 0);
                    PipeWarehouseRenderer.renderCornerChest(pose, d, buffers, dense, light, overlay);
                }
            } else {
                meshes.plugs()[dIdx][i].draw(buffers, cutout, current, light, 0);
                meshes.plugGlow()[dIdx][i].draw(buffers, cutout, current, LightTexture.FULL_BRIGHT, 0);
            }
        }
    }

    /**
     * Victorian Clockwork Split-Flap &amp; Snowman Cuckoo Semaphore Tally Box on straight horizontal runs (every sixth block,
     * see {@link SnowPipeBlock#hasLamp}): twin pipe clamps, walnut-and-brass split-flap drums (00..99, widening dynamically for
     * 100..999), glowing frost-crystal load strip, warm side lanterns, and an animated miniature Snowman waving a tucked
     * semaphore flag inside the top cuckoo cupola.
     */
    private static void renderHeatLamp(PipeBlockEntity be, Level level, BlockState state, float partialTick,
                                       PoseStack pose, MultiBufferSource buffers, int light, double distSq) {
        boolean dense = be.cachedDense(state);
        int dIdx = dense ? 1 : 0;
        boolean axisX = be.cachedLampAxisX(state);
        int axIdx = axisX ? 1 : 0;
        int load = Math.min(999, Math.max(0, be.lampLoad()));
        boolean wide = load >= 100;
        PipeMeshes meshes = pipeMeshes();
        PoseStack.Pose basePose = pose.last();
        RenderType cutout = RenderType.cutout();

        (wide ? meshes.lampsWide() : meshes.lamps())[dIdx][axIdx].draw(buffers, cutout, basePose, light, 0);
        (wide ? meshes.lampWarmWide() : meshes.lampWarm())[dIdx][axIdx].draw(buffers, RenderType.entityCutoutNoCull(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS), basePose, LightTexture.FULL_BRIGHT, 0);

        if (distSq >= LAMP_DETAIL_SIGHT_SQ) {
            return;
        }

        PoseStack.Pose localPose = basePose;
        if (axisX) {
            localPose = LAMP_POSE.last();
            copyPose(localPose, basePose);
            orientLampPose(localPose, true);
        }

        float bx = dense ? 15.35f : 13.25f;
        float rx = dense ? -0.38f : 1.72f;
        float dy = dense ? 2.20f : 0f;
        boolean active = state.hasProperty(GolemProperties.ACTIVE) && state.getValue(GolemProperties.ACTIVE);
        int cap = Math.max(1, be.lampCapacity());
        float ratio = active && load > 0 ? Mth.clamp(load / (float) cap, 0f, 1f) : 0f;
        int digitLight = LightTexture.pack(Math.max(LightTexture.block(light), 8), LightTexture.sky(light));
        RenderType blocksNoCull = Sprites.blocksCutoutNoCull();

        // Front (+X: SOUTH on X-axis pipe, EAST on Z-axis pipe)
        if (MachineParts.isFaceVisible(pose, 0.5f, 0.5f, 0.5f, axisX ? Direction.SOUTH : Direction.EAST, -0.35f)) {
            if (active || load > 0) {
                VertexConsumer digits = buffers.getBuffer(RenderType.entityCutout(PIPE_FLAP_DIGITS));
                if (wide) {
                    flapDigit(localPose, digits, load / 100, bx + 3.08f, 7.50f + dy, 11.15f, 2.48f, 3.42f, digitLight);
                    flapDigit(localPose, digits, (load / 10) % 10, bx + 3.08f, 7.50f + dy, 8.00f, 2.48f, 3.42f, digitLight);
                    flapDigit(localPose, digits, load % 10, bx + 3.08f, 7.50f + dy, 4.85f, 2.48f, 3.42f, digitLight);
                } else {
                    flapDigit(localPose, digits, load / 10, bx + 3.08f, 7.50f + dy, 9.55f, 2.48f, 3.42f, digitLight);
                    flapDigit(localPose, digits, load % 10, bx + 3.08f, 7.50f + dy, 6.45f, 2.48f, 3.42f, digitLight);
                }
            }
            renderCrystalLoadStrip(localPose, buffers.getBuffer(blocksNoCull), bx, dy, active ? load : 0, ratio, wide, light);
        }

        // Rear (-X: NORTH on X-axis pipe, WEST on Z-axis pipe)
        if (MachineParts.isFaceVisible(pose, 0.5f, 0.5f, 0.5f, axisX ? Direction.NORTH : Direction.WEST, -0.35f)) {
            if (active || load > 0) {
                VertexConsumer digits = buffers.getBuffer(RenderType.entityCutout(PIPE_FLAP_DIGITS));
                if (wide) {
                    flapDigitRear(localPose, digits, load / 100, rx, 7.50f + dy, 4.85f, 2.48f, 3.42f, digitLight);
                    flapDigitRear(localPose, digits, (load / 10) % 10, rx, 7.50f + dy, 8.00f, 2.48f, 3.42f, digitLight);
                    flapDigitRear(localPose, digits, load % 10, rx, 7.50f + dy, 11.15f, 2.48f, 3.42f, digitLight);
                } else {
                    flapDigitRear(localPose, digits, load / 10, rx, 7.50f + dy, 6.45f, 2.48f, 3.42f, digitLight);
                    flapDigitRear(localPose, digits, load % 10, rx, 7.50f + dy, 9.55f, 2.48f, 3.42f, digitLight);
                }
            }
            renderCrystalLoadStripRear(localPose, buffers.getBuffer(blocksNoCull), rx, dy, active ? load : 0, ratio, wide, light);
        }

        // Cupola Snowman + animated semaphore flag (visible from front and sides)
        PoseStack.Pose bodyPose = LAMP_POSE.last();
        copyPose(bodyPose, basePose);
        orientLampPose(bodyPose, axisX);
        bodyPose.pose().translate((bx + 1.80f) * PIXEL, (10.84f + dy) * PIXEL, 8.00f * PIXEL);
        meshes.snowman().draw(buffers, blocksNoCull, bodyPose, light, 0);

        float wave = 0f;
        float flagAngle = -8f;
        if (active) {
            float time = (level.getGameTime() % 24000L) + partialTick;
            BlockPos pos = be.getBlockPos();
            float seed = pos.getX() * 1.7f + pos.getY() * 2.3f + pos.getZ() * 3.1f;
            wave = Mth.sin(time * 0.16f + seed) * (load > 0 ? 5.5f + 5.5f * ratio : 2.5f);
            flagAngle = Mth.lerp(ratio, 2f, 28f) + wave;
        }
        Quaternionf pitch = Axis.XP.rotationDegrees(flagAngle);
        copyPose(bodyPose, basePose);
        orientLampPose(bodyPose, axisX);
        bodyPose.pose().translate((bx + 1.95f) * PIXEL, (11.86f + dy) * PIXEL, 7.52f * PIXEL).rotate(ROT_FLAG_YAW).rotate(pitch);
        bodyPose.normal().rotate(ROT_FLAG_YAW).rotate(pitch);
        meshes.flagArm().draw(buffers, blocksNoCull, bodyPose, light, 0);
    }

    private static void copyPose(PoseStack.Pose dst, PoseStack.Pose src) {
        dst.pose().set(src.pose());
        dst.normal().set(src.normal());
    }

    private static void flapDigit(PoseStack.Pose p, VertexConsumer vc, int digit,
                                  float x, float cy, float cz, float w, float h, int light) {
        if (digit < 0 || digit > 9) {
            return;
        }
        float u0 = digit / 10f, u1 = (digit + 1) / 10f;
        float hw = w * 0.5f, hh = h * 0.5f;
        // East-facing (+X): viewer's left is +Z, viewer's right is -Z
        quad(vc, p, x, cy - hh, cz + hw, x, cy - hh, cz - hw, x, cy + hh, cz - hw, x, cy + hh, cz + hw,
                u0, 0f, u1, 1f, WHITE, light, 1f, 0f, 0f);
    }

    private static void flapDigitRear(PoseStack.Pose p, VertexConsumer vc, int digit,
                                      float x, float cy, float cz, float w, float h, int light) {
        if (digit < 0 || digit > 9) {
            return;
        }
        float u0 = digit / 10f, u1 = (digit + 1) / 10f;
        float hw = w * 0.5f, hh = h * 0.5f;
        // West-facing (-X): viewer's left is -Z, viewer's right is +Z
        quad(vc, p, x, cy - hh, cz - hw, x, cy - hh, cz + hw, x, cy + hh, cz + hw, x, cy + hh, cz - hw,
                u0, 0f, u1, 1f, WHITE, light, -1f, 0f, 0f);
    }

    private static void renderCrystalLoadStrip(PoseStack.Pose p, VertexConsumer vc, float bx, float dy, int load, float ratio,
                                               boolean wide, int light) {
        TextureAtlasSprite crystal = sprite(TALLY_CRYSTAL);
        float z0 = wide ? 3.76f : 5.36f;
        float z1 = wide ? 12.24f : 10.64f;
        if (load <= 0) {
            box(vc, p, bx + 2.88f, 3.78f + dy, z0, bx + 3.10f, 4.44f + dy, z1, crystal, CRYSTAL_DIM, light);
            return;
        }
        float filledW = Math.max(0.32f, (z1 - z0) * ratio);
        float splitZ = z1 - filledW;
        int color = ratio < 0.50f ? CRYSTAL_CYAN : ratio <= 0.85f ? CRYSTAL_AMBER : CRYSTAL_CRIMSON;
        box(vc, p, bx + 2.88f, 3.78f + dy, splitZ, bx + 3.14f, 4.44f + dy, z1, crystal, color, LightTexture.FULL_BRIGHT);
        if (splitZ > z0 + 0.02f) {
            box(vc, p, bx + 2.88f, 3.80f + dy, z0, bx + 3.06f, 4.42f + dy, splitZ, crystal, CRYSTAL_DIM, light);
        }
    }

    private static void renderCrystalLoadStripRear(PoseStack.Pose p, VertexConsumer vc, float rx, float dy, int load, float ratio,
                                                   boolean wide, int light) {
        TextureAtlasSprite crystal = sprite(TALLY_CRYSTAL);
        float z0 = wide ? 3.76f : 5.36f;
        float z1 = wide ? 12.24f : 10.64f;
        if (load <= 0) {
            box(vc, p, rx - 0.02f, 3.78f + dy, z0, rx + 0.20f, 4.44f + dy, z1, crystal, CRYSTAL_DIM, light);
            return;
        }
        float filledW = Math.max(0.32f, (z1 - z0) * ratio);
        float splitZ = z0 + filledW;
        int color = ratio < 0.50f ? CRYSTAL_CYAN : ratio <= 0.85f ? CRYSTAL_AMBER : CRYSTAL_CRIMSON;
        box(vc, p, rx - 0.06f, 3.78f + dy, z0, rx + 0.20f, 4.44f + dy, splitZ, crystal, color, LightTexture.FULL_BRIGHT);
        if (splitZ < z1 - 0.02f) {
            box(vc, p, rx + 0.02f, 3.80f + dy, splitZ, rx + 0.20f, 4.42f + dy, z1, crystal, CRYSTAL_DIM, light);
        }
    }

    /** Renders a cube block of {@code size} centred at {@code (x, y, z)} in the current pose frame. */
    static void renderBlockBox(PoseStack pose, BlockRenderDispatcher dispatcher, MultiBufferSource buffers, BlockState state,
                               double x, double y, double z, float size, int light, int overlay) {
        renderBlockBox(pose, dispatcher, buffers, state, x, y, z, size, size, size, light, overlay);
    }

    /** Renders a block scaled to {@code (sx, sy, sz)} centred at {@code (x, y, z)} in the current pose frame. */
    static void renderBlockBox(PoseStack pose, BlockRenderDispatcher dispatcher, MultiBufferSource buffers, BlockState state,
                               double x, double y, double z, float sx, float sy, float sz, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(sx, sy, sz);
        pose.translate(-0.5, -0.5, -0.5);
        dispatcher.renderSingleBlock(state, pose, buffers, light, overlay);
        pose.popPose();
    }
}
