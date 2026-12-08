package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PipeBlockEntity;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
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
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Native 16x16 Dark Occult-Victorian BlockEntityRenderer for {@code basic_snow_pipe} and {@code dense_frost_pipe}:
 * <ul>
 * <li><b>2C Volumetric Stepped Pipe Plugs:</b> dark-copper stepped caps with crimson-iron handwheels and glowing cyan
 * frost-pins on plugged sides and non-warehouse dead ends.</li>
 * <li><b>1B+1C Volumetric Iris Airlock Depot Gates &amp; Mini-Warehouses:</b> dark-bronze/iron volumetric iris bulkhead doors
 * with raised 3D aged-brass Golem Medallion Locks, 4 glowing cyan clamp pixels, and the miniature Victorian warehouse
 * interior ({@link PipeWarehouseRenderer}) visible right through the transparent frosted-glass pipe walls.</li>
 * <li><b>Cuckoo Snowman Split-Flap Tally Houses (every 6th straight horizontal pipe):</b> dark-walnut, aged-brass, and
 * snow-dusted verdigris gabled tally housing with 2- or 3-digit split-flap readout, glowing frost load bar, warm amber
 * side lanterns, and the popping cuckoo snowman waving its semaphore flag in the top cupola.</li>
 * <li>Snowman couriers and hanging copper-golem delivery arms running through powered networks ({@link PipeRunnerRenderer},
 * routed by {@link PipeRunners}).</li>
 * </ul>
 */
public class SnowPipeRenderer implements BlockEntityRenderer<PipeBlockEntity> {
    private static final ResourceLocation PIPE_FLAP_DIGITS = ResourceLocation.fromNamespaceAndPath(
            GolemLogixMod.MOD_ID, "textures/entity/pipe_flap_digits.png");

    private static final ResourceLocation AP16_PLUG_COPPER = modBlock("ap16_plug_copper");
    private static final ResourceLocation AP16_IRON = modBlock("ap16_iron");
    private static final ResourceLocation AP16_BRONZE = modBlock("ap16_bronze");
    private static final ResourceLocation AP16_BRASS = modBlock("ap16_brass");
    private static final ResourceLocation AP16_CRIMSON_IRON = modBlock("ap16_crimson_iron");
    private static final ResourceLocation AP16_CYAN = modBlock("ap16_crystal_cyan");
    private static final ResourceLocation AP16_DOCK_IRIS = modBlock("ap16_dock_iris");
    private static final ResourceLocation AP16_DOCK_CREST = modBlock("ap16_dock_crest");
    private static final ResourceLocation AP16_TALLY_WALNUT = modBlock("ap16_tally_walnut");
    private static final ResourceLocation AP16_TALLY_BRASS = modBlock("ap16_tally_brass");
    private static final ResourceLocation AP16_TALLY_FLAG = modBlock("ap16_tally_flag");
    private static final ResourceLocation AP16_TALLY_LANTERN = modBlock("ap16_tally_lantern");
    private static final ResourceLocation AP16_TALLY_ROOF = modBlock("ap16_tally_roof");
    private static final ResourceLocation AP16_TALLY_SNOW = modBlock("ap16_pipe_snow");
    private static final ResourceLocation TALLY_SCARF = mcBlock("red_wool");
    private static final ResourceLocation TALLY_CARROT = modBlock("j16_pumpkin");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int CRYSTAL_DIM = 0xFF1F2B34;
    private static final int CRYSTAL_CYAN = 0xFF45D6D2;
    private static final int CRYSTAL_AMBER = 0xFFE5A43B;
    private static final int CRYSTAL_CRIMSON = 0xFFD84638;

    static final Direction[] DIRS = Direction.values();
    private static final Quaternionf ROT_LAMP_X = Axis.YP.rotationDegrees(-90f);
    private static final Quaternionf ROT_FLAG_YAW = Axis.YP.rotationDegrees(-48f);
    private static final PoseStack SCRATCH_POSE = new PoseStack();
    private static final PoseStack SCRATCH_FLAG_POSE = new PoseStack();
    private static final double WAREHOUSE_DECOR_SIGHT_SQ = 28.0 * 28.0;
    private static final double LAMP_DETAIL_SIGHT_SQ = 28.0 * 28.0;
    private static final double RUNNER_SIGHT_SQ = 32.0 * 32.0;
    private static final double VIEW_SIGHT_SQ = 48.0 * 48.0;

    /** Pre-baked 16x16 directional plugs, iris docks, warehouse interiors, tally houses, and cupola snowman parts. */
    private record PipeMeshes(int atlasEpoch,
                              Baked[][] plugs, Baked[][] plugGlow,
                              Baked[][] docks, Baked[][] dockGlow,
                              Baked[][] warehouseDecor, Baked[][] warehouseWarm,
                              Baked[][] lamps, Baked[][] lampWarm,
                              Baked[][] lampsWide, Baked[][] lampWarmWide,
                              Baked snowman, Baked flagArm) {
    }

    private static PipeMeshes pipeMeshes;

    private static PipeMeshes pipeMeshes() {
        int epoch = Sprites.atlasEpoch();
        if (pipeMeshes == null || pipeMeshes.atlasEpoch() != epoch) {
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
                for (int i = 0; i < DIRS.length; i++) {
                    Direction dir = DIRS[i];
                    plugs[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        bakeSteppedPlug(vc, p.last(), dense, false);
                    });
                    plugGlow[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        bakeSteppedPlug(vc, p.last(), dense, true);
                    });
                    docks[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        bakeIrisAirlockDock(vc, p.last(), dense, false);
                    });
                    dockGlow[d][i] = Baked.bake((vc, p) -> {
                        Quads.orient(p, dir);
                        bakeIrisAirlockDock(vc, p.last(), dense, true);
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
                        bakeTallyHouse(vc, p.last(), dense, false, false);
                    });
                    lampWarm[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        bakeTallyHouse(vc, p.last(), dense, false, true);
                    });
                    lampsWide[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        bakeTallyHouse(vc, p.last(), dense, true, false);
                    });
                    lampWarmWide[d][ax] = Baked.bake((vc, p) -> {
                        orientLampPose(p, axisX);
                        bakeTallyHouse(vc, p.last(), dense, true, true);
                    });
                }
            }
            Baked snowman = Baked.bake(SnowPipeRenderer::bakeCupolaSnowman);
            Baked flagArm = Baked.bake(SnowPipeRenderer::bakeSemaphoreArm);
            pipeMeshes = new PipeMeshes(epoch, plugs, plugGlow, docks, dockGlow, warehouseDecor, warehouseWarm,
                    lamps, lampWarm, lampsWide, lampWarmWide, snowman, flagArm);
        }
        return pipeMeshes;
    }

    /** 2C Volumetric Stepped Pipe Plug (dark-bronze/copper stepped cap + crimson-iron valve handwheel + glowing cyan frost-pin). */
    private static void bakeSteppedPlug(VertexConsumer vc, PoseStack.Pose p, boolean dense, boolean glowOnly) {
        float hubZ = dense ? 2.0f : 4.0f;
        float lo = dense ? 2.0f : 4.0f;
        float hi = dense ? 14.0f : 12.0f;
        if (glowOnly) {
            box(vc, p, 7.25f, 7.25f, hubZ - 2.55f, 8.75f, 8.75f, hubZ - 2.05f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
            return;
        }
        // Flush outer dark-bronze sleeve collar gripping the pipe rim
        box(vc, p, lo - 0.45f, lo - 0.45f, hubZ - 0.70f, hi + 0.45f, hi + 0.45f, hubZ + 0.20f, AP16_BRONZE, WHITE, 0);
        // Stepped weathered-copper cap
        box(vc, p, lo + 1.0f, lo + 1.0f, hubZ - 1.35f, hi - 1.0f, hi - 1.0f, hubZ - 0.70f, AP16_PLUG_COPPER, WHITE, 0);
        // Aged-brass valve stem & central collar boss
        box(vc, p, 6.75f, 6.75f, hubZ - 1.65f, 9.25f, 9.25f, hubZ - 1.30f, AP16_BRASS, WHITE, 0);
        box(vc, p, 7.25f, 7.25f, hubZ - 2.15f, 8.75f, 8.75f, hubZ - 1.60f, AP16_BRASS, WHITE, 0);

        // Compact 16x16 crimson-iron spoked valve handwheel mounted proud of the stepped cap
        float r = dense ? 3.55f : 2.65f;
        float rim = 0.80f;
        float wz0 = hubZ - 2.35f;
        float wz1 = hubZ - 1.80f;
        box(vc, p, 8.0f - r, 8.0f + r - rim, wz0, 8.0f + r, 8.0f + r, wz1, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f - r, 8.0f - r, wz0, 8.0f + r, 8.0f - r + rim, wz1, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f - r, 8.0f - r + rim, wz0, 8.0f - r + rim, 8.0f + r - rim, wz1, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f + r - rim, 8.0f - r + rim, wz0, 8.0f + r, 8.0f + r - rim, wz1, AP16_CRIMSON_IRON, WHITE, 0);
        float sHalf = 0.42f;
        float hubHalf = 0.90f;
        box(vc, p, 8.0f - sHalf, 8.0f + hubHalf, wz0 + 0.08f, 8.0f + sHalf, 8.0f + r - rim, wz1 - 0.08f, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f - sHalf, 8.0f - r + rim, wz0 + 0.08f, 8.0f + sHalf, 8.0f - hubHalf, wz1 - 0.08f, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f - r + rim, 8.0f - sHalf, wz0 + 0.08f, 8.0f - hubHalf, 8.0f + sHalf, wz1 - 0.08f, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f + hubHalf, 8.0f - sHalf, wz0 + 0.08f, 8.0f + r - rim, 8.0f + sHalf, wz1 - 0.08f, AP16_CRIMSON_IRON, WHITE, 0);
        box(vc, p, 8.0f - hubHalf, 8.0f - hubHalf, wz0 - 0.04f, 8.0f + hubHalf, 8.0f + hubHalf, wz1 + 0.04f, AP16_BRASS, WHITE, 0);
    }

    /** 1B+1C Volumetric Iris Airlock Depot Gate (dark-bronze/iron bezel + iris face + raised 3D Golem Medallion Lock + 4 cyan clamps). */
    private static void bakeIrisAirlockDock(VertexConsumer vc, PoseStack.Pose p, boolean dense, boolean glowOnly) {
        float hubZ = dense ? 2.0f : 4.0f;
        float lo = dense ? 2.0f : 4.0f;
        float hi = dense ? 14.0f : 12.0f;
        if (glowOnly) {
            if (dense) {
                box(vc, p, 7.0f, 12.25f, hubZ - 1.55f, 9.0f, 13.25f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
                box(vc, p, 7.0f, 2.75f, hubZ - 1.55f, 9.0f, 3.75f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
                box(vc, p, 2.75f, 7.0f, hubZ - 1.55f, 3.75f, 9.0f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
                box(vc, p, 12.25f, 7.0f, hubZ - 1.55f, 13.25f, 9.0f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
            } else {
                box(vc, p, 7.25f, 10.75f, hubZ - 1.55f, 8.75f, 11.75f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
                box(vc, p, 7.25f, 4.25f, hubZ - 1.55f, 8.75f, 5.25f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
                box(vc, p, 4.25f, 7.25f, hubZ - 1.55f, 5.25f, 8.75f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
                box(vc, p, 10.75f, 7.25f, hubZ - 1.55f, 11.75f, 8.75f, hubZ - 1.10f, AP16_CYAN, WHITE, LightTexture.FULL_BRIGHT);
            }
            return;
        }
        box(vc, p, lo - 0.8f, lo - 0.8f, hubZ - 0.75f, hi + 0.8f, hi + 0.8f, hubZ + 0.25f, AP16_BRONZE, WHITE, 0);
        box(vc, p, lo, lo, hubZ - 1.25f, hi, hi, hubZ - 0.75f, AP16_IRON, WHITE, 0);
        fitWall(vc, p, lo + 0.5f, lo + 0.5f, hi - 0.5f, hi - 0.5f, hubZ - 1.28f, AP16_DOCK_IRIS, WHITE, 0);
        float mLo = dense ? 5.25f : 6.0f;
        float mHi = dense ? 10.75f : 10.0f;
        box(vc, p, mLo, mLo, hubZ - 1.75f, mHi, mHi, hubZ - 1.25f, AP16_BRASS, WHITE, 0);
        fitWall(vc, p, mLo + 0.2f, mLo + 0.2f, mHi - 0.2f, mHi - 0.2f, hubZ - 1.78f, AP16_DOCK_CREST, WHITE, 0);
        float cLo = lo + 0.25f, cHi = hi - 0.25f;
        box(vc, p, 6.5f, cHi - 1.5f, hubZ - 1.45f, 9.5f, cHi, hubZ - 1.15f, AP16_IRON, WHITE, 0);
        box(vc, p, 6.5f, cLo, hubZ - 1.45f, 9.5f, cLo + 1.5f, hubZ - 1.15f, AP16_IRON, WHITE, 0);
        box(vc, p, cLo, 6.5f, hubZ - 1.45f, cLo + 1.5f, 9.5f, hubZ - 1.15f, AP16_IRON, WHITE, 0);
        box(vc, p, cHi - 1.5f, 6.5f, hubZ - 1.45f, cHi, 9.5f, hubZ - 1.15f, AP16_IRON, WHITE, 0);
    }

    /** 16x16 Dark Occult-Victorian Cuckoo Snowman Split-Flap Tally House mounted on straight horizontal runs. */
    private static void bakeTallyHouse(VertexConsumer vc, PoseStack.Pose p, boolean dense, boolean wide, boolean warmOnly) {
        float lo = dense ? 2.0f : 4.0f;
        float hi = dense ? 14.0f : 12.0f;
        float bx = dense ? 14.5f : 12.5f;
        float rx = dense ? -0.5f : 1.5f;
        float dy = dense ? 2.0f : 0.0f;
        float z0 = wide ? 2.5f : 4.0f;
        float z1 = wide ? 13.5f : 12.0f;

        if (warmOnly) {
            for (float lz : new float[]{z0 - 1.0f, z1 + 0.1f}) {
                box(vc, p, bx + 0.9f, 5.0f + dy, lz, bx + 1.9f, 6.2f + dy, lz + 0.9f, AP16_TALLY_LANTERN, WHITE, LightTexture.FULL_BRIGHT);
            }
            return;
        }

        // Twin sleek flush dark-bronze pipe clamp bands at z=3..4 and z=12..13 (leaving glass interior clear!)
        for (float cz : new float[]{3.0f, 12.0f}) {
            box(vc, p, lo - 0.45f, hi, cz, hi + 0.45f, hi + 0.45f, cz + 1.0f, AP16_BRONZE, WHITE, 0);
            box(vc, p, lo - 0.45f, lo - 0.45f, cz, hi + 0.45f, lo, cz + 1.0f, AP16_BRONZE, WHITE, 0);
            box(vc, p, lo - 0.45f, lo, cz, lo, hi, cz + 1.0f, AP16_BRONZE, WHITE, 0);
            box(vc, p, hi, lo, cz, hi + 0.45f, hi, cz + 1.0f, AP16_BRONZE, WHITE, 0);
        }

        // Front (+X) dark walnut & aged-brass split-flap tally box
        box(vc, p, bx, 3.0f + dy, z0, bx + 2.9f, 10.5f + dy, z1, AP16_TALLY_WALNUT, WHITE, 0);
        box(vc, p, bx + 2.75f, 4.8f + dy, z0 + 0.5f, bx + 3.00f, 9.6f + dy, z1 - 0.5f, AP16_IRON, WHITE, 0);
        box(vc, p, bx - 0.25f, 10.25f + dy, z0 - 0.5f, bx + 3.25f, 11.1f + dy, z1 + 0.5f, AP16_BRASS, WHITE, 0);
        box(vc, p, bx - 0.10f, 11.1f + dy, z0 - 0.35f, bx + 3.15f, 11.45f + dy, 6.20f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx - 0.10f, 11.1f + dy, 9.80f, bx + 3.15f, 11.45f + dy, z1 + 0.35f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx - 0.25f, 2.75f + dy, z0 - 0.4f, bx + 3.15f, 3.4f + dy, z1 + 0.4f, AP16_BRASS, WHITE, 0);
        for (float lz : new float[]{z0 - 1.1f, z1}) {
            box(vc, p, bx + 0.75f, 6.2f + dy, lz, bx + 2.05f, 6.75f + dy, lz + 1.1f, AP16_IRON, WHITE, 0);
            box(vc, p, bx + 0.75f, 4.5f + dy, lz, bx + 2.05f, 5.0f + dy, lz + 1.1f, AP16_BRASS, WHITE, 0);
        }

        // Top cuckoo cupola housing (open front & sides for popping cuckoo snowman)
        box(vc, p, bx + 0.25f, 11.1f + dy, 6.15f, bx + 1.05f, 14.3f + dy, 6.90f, AP16_TALLY_WALNUT, WHITE, 0);
        box(vc, p, bx + 0.25f, 11.1f + dy, 9.10f, bx + 1.05f, 14.3f + dy, 9.85f, AP16_TALLY_WALNUT, WHITE, 0);
        box(vc, p, bx + 0.25f, 11.1f + dy, 6.90f, bx + 0.85f, 14.3f + dy, 9.10f, AP16_TALLY_WALNUT, WHITE, 0);

        // Snow-dusted white/verdigris pitched gable roof over the cuckoo cupola
        box(vc, p, bx - 0.20f, 14.20f + dy, 5.20f, bx + 3.30f, 14.80f + dy, 10.80f, AP16_TALLY_ROOF, WHITE, 0);
        box(vc, p, bx - 0.15f, 14.80f + dy, 5.25f, bx + 3.25f, 15.15f + dy, 6.35f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx - 0.15f, 14.80f + dy, 9.65f, bx + 3.25f, 15.15f + dy, 10.75f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx - 0.05f, 14.80f + dy, 6.05f, bx + 3.15f, 15.55f + dy, 9.95f, AP16_TALLY_ROOF, WHITE, 0);
        box(vc, p, bx - 0.05f, 15.55f + dy, 6.00f, bx + 3.15f, 15.92f + dy, 7.15f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx - 0.05f, 15.55f + dy, 8.85f, bx + 3.15f, 15.92f + dy, 10.00f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx + 0.10f, 15.55f + dy, 6.85f, bx + 3.05f, 16.25f + dy, 9.15f, AP16_TALLY_ROOF, WHITE, 0);
        box(vc, p, bx + 0.05f, 16.25f + dy, 6.90f, bx + 3.10f, 16.68f + dy, 9.10f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx + 0.20f, 16.68f + dy, 7.45f, bx + 2.95f, 17.05f + dy, 8.55f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, bx + 2.85f, 15.95f + dy, 7.70f, bx + 3.35f, 16.85f + dy, 8.30f, AP16_BRASS, WHITE, 0);

        // Rear (-X) compact dark walnut, brass & snow-dusted verdigris-capped tally box
        box(vc, p, rx, 3.25f + dy, z0, rx + 2.0f, 10.25f + dy, z1, AP16_TALLY_WALNUT, WHITE, 0);
        box(vc, p, rx - 0.10f, 4.8f + dy, z0 + 0.5f, rx + 0.15f, 9.6f + dy, z1 - 0.5f, AP16_IRON, WHITE, 0);
        box(vc, p, rx - 0.25f, 10.0f + dy, z0 - 0.35f, rx + 2.15f, 10.70f + dy, z1 + 0.35f, AP16_BRASS, WHITE, 0);
        box(vc, p, rx - 0.15f, 10.70f + dy, z0 - 0.20f, rx + 2.05f, 11.15f + dy, z1 + 0.20f, AP16_TALLY_ROOF, WHITE, 0);
        box(vc, p, rx - 0.05f, 11.15f + dy, z0 + 0.35f, rx + 1.95f, 11.50f + dy, z1 - 0.35f, AP16_TALLY_SNOW, WHITE, 0);
        box(vc, p, rx - 0.20f, 2.9f + dy, z0 - 0.35f, rx + 2.15f, 3.5f + dy, z1 + 0.35f, AP16_BRASS, WHITE, 0);
    }

    /** Miniature blocky Snowman standing at local feet (0, 0, 0) inside the cuckoo cupola, facing +X. */
    private static void bakeCupolaSnowman(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite snow = sprite(AP16_TALLY_SNOW);
        TextureAtlasSprite dark = sprite(AP16_IRON);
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
        box(vc, p, -0.08f, 0.66f, 0.40f, 0.12f, 1.12f, 0.58f, AP16_TALLY_WALNUT, WHITE, 0);
    }

    /** Right stick arm + tucked brass flagpole + double-sided crimson-and-gold semaphore flag, pivoted at shoulder (0, 0, 0). */
    private static void bakeSemaphoreArm(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.07f, -0.22f, -0.46f, 0.07f, -0.04f, 0.00f, AP16_TALLY_WALNUT, WHITE, 0);
        box(vc, p, -0.06f, -0.24f, -0.62f, 0.06f, -0.08f, -0.46f, AP16_TALLY_WALNUT, WHITE, 0);
        box(vc, p, -0.05f, -0.24f, -0.71f, 0.05f, 0.60f, -0.61f, AP16_TALLY_BRASS, WHITE, 0);
        TextureAtlasSprite flag = sprite(AP16_TALLY_FLAG);
        float u0 = flag.getU0(), v0 = flag.getV0(), u1 = flag.getU1(), v1 = flag.getV1();
        quad(vc, p, 0.02f, 0.12f, -0.68f, 0.02f, 0.12f, -1.26f, 0.02f, 0.58f, -1.26f, 0.02f, 0.58f, -0.68f, u0, v0, u1, v1, WHITE, 0, 1, 0, 0);
        quad(vc, p, -0.02f, 0.12f, -1.26f, -0.02f, 0.12f, -0.68f, -0.02f, 0.58f, -0.68f, -0.02f, 0.58f, -1.26f, u1, v0, u0, v1, WHITE, 0, -1, 0, 0);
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

    private static void copyPose(PoseStack.Pose dst, PoseStack.Pose src) {
        dst.pose().set(src.pose());
        dst.normal().set(src.normal());
    }

    public SnowPipeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRender(PipeBlockEntity be, Vec3 cameraPosition) {
        Level level = be.getLevel();
        if (level == null) {
            return false;
        }
        BlockPos pos = be.getBlockPos();
        double distSq = cameraPosition.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (distSq > VIEW_SIGHT_SQ) {
            return false;
        }
        BlockState state = be.getBlockState();
        if (be.cachedTerminalMask(state) != 0 || be.cachedHasLamp(state)) {
            return true;
        }
        if (distSq > RUNNER_SIGHT_SQ || !state.hasProperty(GolemProperties.ACTIVE) || !state.getValue(GolemProperties.ACTIVE)) {
            return false;
        }
        return PipeRunners.mayVisit(level, pos, level.getGameTime());
    }

    /** Clears static baked pipe meshes on resource reload. */
    public static void clearBaked() {
        pipeMeshes = null;
        PipeRunnerRenderer.clearBaked();
    }

    /** Clears static client-side pipe caches (warehouse election and cargo samples) on world/dimension unload. */
    public static void clearCaches() {
        PipeWarehouseRenderer.clearCache();
        PipeRunnerRenderer.clearCache();
    }

    /** Bitmask of terminal directions ({@code 1 << dir.ordinal()}); cached on {@link PipeBlockEntity}. */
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
        renderPlugsAndWarehouses(be, level, state, pose, buffers, light, overlay, distSq);
        if (be.cachedHasLamp(state)) {
            renderTallyHouse(be, level, state, partialTick, pose, buffers, light, distSq);
        }
        if (distSq > RUNNER_SIGHT_SQ || !state.hasProperty(GolemProperties.ACTIVE) || !state.getValue(GolemProperties.ACTIVE)) {
            return;
        }
        PipeRunnerRenderer.renderRunner(level, be.getBlockPos(), state, partialTick, pose, buffers, light, overlay);
    }

    private static void renderPlugsAndWarehouses(PipeBlockEntity be, Level level, BlockState state,
                                                 PoseStack pose, MultiBufferSource buffers, int light, int overlay, double distSq) {
        int mask = be.cachedTerminalMask(state);
        if (mask == 0) {
            return;
        }
        boolean dense = be.cachedDense(state);
        int dIdx = dense ? 1 : 0;
        PipeMeshes m = pipeMeshes();
        RenderType blockMesh = Sprites.blocksCutout();
        RenderType worldBlock = RenderType.cutout();
        PoseStack.Pose current = pose.last();
        BlockPos pos = be.getBlockPos();
        boolean nearDecor = distSq < WAREHOUSE_DECOR_SIGHT_SQ;
        boolean active = state.hasProperty(GolemProperties.ACTIVE) && state.getValue(GolemProperties.ACTIVE);
        int glowLight = active ? LightTexture.FULL_BRIGHT : light;

        for (int i = 0; i < DIRS.length; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            Direction d = DIRS[i];
            boolean warehouse = PipeWarehouseRenderer.isWarehouse(level, pos, d);
            if (warehouse) {
                m.docks()[dIdx][i].draw(buffers, blockMesh, current, light, 0);
                m.dockGlow()[dIdx][i].draw(buffers, blockMesh, current, LightTexture.FULL_BRIGHT, 0);
                if (nearDecor && m.warehouseDecor()[dIdx][i] != null) {
                    m.warehouseDecor()[dIdx][i].draw(buffers, worldBlock, current, light, 0);
                    m.warehouseWarm()[dIdx][i].draw(buffers, worldBlock, current, LightTexture.FULL_BRIGHT, 0);
                    PipeWarehouseRenderer.renderCornerChest(pose, d, buffers, dense, light, overlay);
                }
            } else {
                m.plugs()[dIdx][i].draw(buffers, blockMesh, current, light, 0);
                m.plugGlow()[dIdx][i].draw(buffers, blockMesh, current, glowLight, 0);
            }
        }
    }

    private static void renderTallyHouse(PipeBlockEntity be, Level level, BlockState state, float partialTick,
                                         PoseStack pose, MultiBufferSource buffers, int light, double distSq) {
        boolean dense = be.cachedDense(state);
        int dIdx = dense ? 1 : 0;
        boolean axisX = be.cachedLampAxisX(state);
        int axIdx = axisX ? 1 : 0;
        int load = Math.min(999, Math.max(0, be.lampLoad()));
        boolean wide = load >= 100;
        PipeMeshes m = pipeMeshes();
        PoseStack.Pose basePose = pose.last();
        RenderType cutout = Sprites.blocksCutout();

        (wide ? m.lampsWide() : m.lamps())[dIdx][axIdx].draw(buffers, cutout, basePose, light, 0);
        (wide ? m.lampWarmWide() : m.lampWarm())[dIdx][axIdx].draw(buffers, cutout, basePose, LightTexture.FULL_BRIGHT, 0);

        if (distSq >= LAMP_DETAIL_SIGHT_SQ) {
            return;
        }

        PoseStack.Pose localPose = basePose;
        if (axisX) {
            localPose = SCRATCH_POSE.last();
            copyPose(localPose, basePose);
            orientLampPose(localPose, true);
        }

        float bx = dense ? 14.5f : 12.5f;
        float rx = dense ? -0.5f : 1.5f;
        float dy = dense ? 2.0f : 0.0f;
        boolean active = state.hasProperty(GolemProperties.ACTIVE) && state.getValue(GolemProperties.ACTIVE);
        int cap = Math.max(1, be.lampCapacity());
        float ratio = active && load > 0 ? Mth.clamp(load / (float) cap, 0f, 1f) : 0f;
        int digitLight = active
                ? LightTexture.FULL_BRIGHT
                : LightTexture.pack(Math.max(LightTexture.block(light), 13), LightTexture.sky(light));

        // Always render crisp bright cream-white split-flap digits on BOTH front (+X) and rear (-X) faces
        VertexConsumer digits = buffers.getBuffer(RenderType.entityCutout(PIPE_FLAP_DIGITS));
        if (wide) {
            flapDigit(localPose, digits, load / 100, bx + 3.08f, 7.20f + dy, 11.10f, 2.40f, 3.35f, digitLight);
            flapDigit(localPose, digits, (load / 10) % 10, bx + 3.08f, 7.20f + dy, 8.00f, 2.40f, 3.35f, digitLight);
            flapDigit(localPose, digits, load % 10, bx + 3.08f, 7.20f + dy, 4.90f, 2.40f, 3.35f, digitLight);
            flapDigitRear(localPose, digits, load / 100, rx - 0.18f, 7.20f + dy, 4.90f, 2.40f, 3.35f, digitLight);
            flapDigitRear(localPose, digits, (load / 10) % 10, rx - 0.18f, 7.20f + dy, 8.00f, 2.40f, 3.35f, digitLight);
            flapDigitRear(localPose, digits, load % 10, rx - 0.18f, 7.20f + dy, 11.10f, 2.40f, 3.35f, digitLight);
        } else {
            flapDigit(localPose, digits, load / 10, bx + 3.08f, 7.20f + dy, 9.50f, 2.40f, 3.35f, digitLight);
            flapDigit(localPose, digits, load % 10, bx + 3.08f, 7.20f + dy, 6.50f, 2.40f, 3.35f, digitLight);
            flapDigitRear(localPose, digits, load / 10, rx - 0.18f, 7.20f + dy, 6.50f, 2.40f, 3.35f, digitLight);
            flapDigitRear(localPose, digits, load % 10, rx - 0.18f, 7.20f + dy, 9.50f, 2.40f, 3.35f, digitLight);
        }
        renderLoadBar(localPose, buffers.getBuffer(cutout), bx, rx, dy, active ? load : 0, ratio, wide, light);

        // Popping cuckoo snowman + waving semaphore flag in top cupola
        float time = (level.getGameTime() % 24000L) + partialTick;
        BlockPos pos = be.getBlockPos();
        float seed = pos.getX() * 1.7f + pos.getY() * 2.3f + pos.getZ() * 3.1f;
        float popOffset = active ? Math.max(0f, Mth.sin(time * 0.09f + seed)) * 0.35f : 0f;

        PoseStack.Pose bodyPose = SCRATCH_POSE.last();
        copyPose(bodyPose, basePose);
        orientLampPose(bodyPose, axisX);
        bodyPose.pose().translate((bx + 1.65f) * PIXEL, (11.10f + dy + popOffset) * PIXEL, 8.00f * PIXEL);

        float wave = 0f;
        float flagAngle = -8f;
        if (active) {
            wave = Mth.sin(time * 0.16f + seed) * (load > 0 ? 5.5f + 5.5f * ratio : 2.5f);
            flagAngle = Mth.lerp(ratio, 2f, 28f) + wave;
        }
        Quaternionf pitch = Axis.XP.rotationDegrees(flagAngle);
        PoseStack.Pose flagPose = SCRATCH_FLAG_POSE.last();
        copyPose(flagPose, basePose);
        orientLampPose(flagPose, axisX);
        flagPose.pose().translate((bx + 1.80f) * PIXEL, (12.12f + dy + popOffset) * PIXEL, 7.52f * PIXEL)
                .rotate(ROT_FLAG_YAW).rotate(pitch);
        flagPose.normal().rotate(ROT_FLAG_YAW).rotate(pitch);

        m.snowman().draw(buffers, cutout, bodyPose, light, 0);
        m.flagArm().draw(buffers, cutout, flagPose, light, 0);
    }

    private static void flapDigit(PoseStack.Pose p, VertexConsumer vc, int digit,
                                  float x, float cy, float cz, float w, float h, int light) {
        if (digit < 0 || digit > 9) {
            return;
        }
        float u0 = digit / 10f, u1 = (digit + 1) / 10f;
        float hw = w * 0.5f, hh = h * 0.5f;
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
        quad(vc, p, x, cy - hh, cz - hw, x, cy - hh, cz + hw, x, cy + hh, cz + hw, x, cy + hh, cz - hw,
                u0, 0f, u1, 1f, WHITE, light, -1f, 0f, 0f);
    }

    private static void renderLoadBar(PoseStack.Pose p, VertexConsumer vc, float bx, float rx, float dy,
                                      int load, float ratio, boolean wide, int light) {
        TextureAtlasSprite crystal = sprite(AP16_CYAN);
        float z0 = wide ? 3.5f : 5.0f;
        float z1 = wide ? 12.5f : 11.0f;
        int color = ratio < 0.50f ? CRYSTAL_CYAN : ratio <= 0.85f ? CRYSTAL_AMBER : CRYSTAL_CRIMSON;
        if (load <= 0) {
            box(vc, p, bx + 2.85f, 3.70f + dy, z0, bx + 3.08f, 4.35f + dy, z1, crystal, CRYSTAL_DIM, light);
            box(vc, p, rx - 0.12f, 3.70f + dy, z0, rx + 0.12f, 4.35f + dy, z1, crystal, CRYSTAL_DIM, light);
            return;
        }
        float filledW = Math.max(0.4f, (z1 - z0) * ratio);
        float splitFront = z1 - filledW;
        box(vc, p, bx + 2.85f, 3.70f + dy, splitFront, bx + 3.12f, 4.35f + dy, z1, crystal, color, LightTexture.FULL_BRIGHT);
        if (splitFront > z0 + 0.05f) {
            box(vc, p, bx + 2.85f, 3.72f + dy, z0, bx + 3.04f, 4.33f + dy, splitFront, crystal, CRYSTAL_DIM, light);
        }
        float splitRear = z0 + filledW;
        box(vc, p, rx - 0.15f, 3.70f + dy, z0, rx + 0.12f, 4.35f + dy, splitRear, crystal, color, LightTexture.FULL_BRIGHT);
        if (splitRear < z1 - 0.05f) {
            box(vc, p, rx - 0.06f, 3.72f + dy, splitRear, rx + 0.12f, 4.33f + dy, z1, crystal, CRYSTAL_DIM, light);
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
