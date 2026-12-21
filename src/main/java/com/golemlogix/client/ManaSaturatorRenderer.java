package com.golemlogix.client;

import com.golemlogix.blockentity.ManaSaturatorBlockEntity;
import com.golemlogix.blocks.ManaSaturatorBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.system.EndRodRitual;
import com.golemlogix.system.SaturatorStructure;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;

/**
 * Pure 16x16 Dark Occult-Victorian renderer for {@code golem_logix:mana_saturator}:
 * <ul>
 *   <li>Unformed ({@code formed=false}): draws the manual anvil item / End Rod ritual atop the 16x16 anvil.</li>
 *   <li>Formed ({@code formed=true}): renders the entire {@code 3x3x2} multiblock ({@code 48x48x32} integer texels)
 *       in heavy cast iron, dark bronze, deep walnut, cut copper, aged-brass trim, translucent cryo-mana glass columns,
 *       blazing violet hourglass/triple-cross runes, dynamic Victorian burgundy theater stage curtains &amp; brass valance
 *       that smoothly part and billow for helper carriers, vanilla Iron Golem smith with poppy, Copper Golem carrier
 *       shuttles ({@link SaturatorCarrierRenderer}), roof {@link LampGolem}, and spinning 16x16 roof cooler fans.</li>
 * </ul>
 */
public class ManaSaturatorRenderer implements BlockEntityRenderer<ManaSaturatorBlockEntity> {
    private static final ResourceLocation GOLEM = ResourceLocation.withDefaultNamespace("textures/entity/iron_golem/iron_golem.png");

    private static final ResourceLocation SAT16_IRON            = modBlock("sat16_iron");
    private static final ResourceLocation SAT16_BRONZE          = modBlock("cm16_sat_bronze");
    private static final ResourceLocation SAT16_BRASS           = modBlock("sat16_brass");
    private static final ResourceLocation SAT16_COPPER          = modBlock("sat16_copper");
    private static final ResourceLocation SAT16_WALNUT          = modBlock("sat16_walnut");
    private static final ResourceLocation SAT16_RUNE_LEFT       = modBlock("sat16_rune_left");
    private static final ResourceLocation SAT16_RUNE_LEFT_GLOW  = modBlock("sat16_rune_left_glow");
    private static final ResourceLocation SAT16_RUNE_RIGHT      = modBlock("sat16_rune_right");
    private static final ResourceLocation SAT16_RUNE_RIGHT_GLOW = modBlock("sat16_rune_right_glow");
    private static final ResourceLocation SAT16_FRIEZE          = modBlock("sat16_frieze");
    private static final ResourceLocation SAT16_FRIEZE_GLOW     = modBlock("sat16_frieze_glow");
    private static final ResourceLocation SAT16_PORTHOLE        = modBlock("sat16_porthole");
    private static final ResourceLocation SAT16_PORTHOLE_GLOW   = modBlock("sat16_porthole_glow");
    private static final ResourceLocation SAT16_GLASS           = modBlock("sat16_glass");
    private static final ResourceLocation SAT16_LIQUID          = modBlock("sat16_liquid");
    private static final ResourceLocation SAT16_VENT            = modBlock("sat16_vent");
    private static final ResourceLocation SAT16_CRYSTAL_GLOW    = modBlock("sat16_crystal_glow");
    private static final ResourceLocation SAT16_ANVIL_TOP       = modBlock("sat16_anvil_top");
    private static final ResourceLocation SAT16_CURTAIN         = modBlock("sat16_curtain");
    private static final ResourceLocation SAT16_CURTAIN_VALANCE = modBlock("sat16_curtain_valance");
    private static final ResourceLocation CM16_GAUGE            = modBlock("cm16_gauge");
    private static final ResourceLocation FROST_GLOW            = modBlock("j16_frost_glow");

    /** Smith golem about 8.6 units tall (chamber is 9.5): feet on the anvil behind the blank, facing front. */
    private static final float GOLEM_SCALE = 0.2f;
    static final float ANVIL_TOP = 29.5f;
    private static final float GOLEM_Z = 11.2f;
    static final float ITEM_Z = 6.2f;
    private static final int WHITE = 0xFFFFFFFF;
    private static final float[] CARRIER_STATE = new float[4];

    private static ItemStack orbitEye;
    private static ItemStack orbitTear;
    private static ItemStack orbitNetherite;

    private record Meshes(int atlasEpoch,
                          Baked staticHull,
                          Baked staticGlow,
                          Baked glassColumns,
                          Baked coolerCollar,
                          Baked coolerFan,
                          Baked poppy) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            BlockState poppyState = Blocks.POPPY.defaultBlockState();
            meshes = new Meshes(
                    epoch,
                    Baked.bake(ManaSaturatorRenderer::bakeStaticHull),
                    Baked.bake(ManaSaturatorRenderer::bakeStaticGlow),
                    Baked.bake(ManaSaturatorRenderer::bakeGlassColumns),
                    Baked.bake(ManaSaturatorRenderer::bakeCoolerCollar),
                    Baked.bake(ManaSaturatorRenderer::bakeCoolerFan),
                    Baked.bake((vc, p) -> Baked.drawBlock(p.last(), vc, poppyState))
            );
        }
        return meshes;
    }

    private final ItemRenderer itemRenderer;
    private final ModelPart golem;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ManaSaturatorRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = Minecraft.getInstance().getItemRenderer();
        this.golem = context.bakeLayer(ModelLayers.IRON_GOLEM);
        this.head = golem.getChild("head");
        this.rightArm = golem.getChild("right_arm");
        this.leftArm = golem.getChild("left_arm");
        this.rightLeg = golem.getChild("right_leg");
        this.leftLeg = golem.getChild("left_leg");
    }

    /** Machine coordinates -> owner block fractions (facing north; X grows to the viewer's left, so it is mirrored). */
    static float lx(float x) {
        return (32f - x) / 16f;
    }

    static float ly(float y) {
        return (y - 32f) / 16f;
    }

    static float lz(float z) {
        return z / 16f;
    }

    /** The assembled machine spans 3x3x2 blocks: expand the bounding box so the single owner cell does not cull it. */
    @Override
    public AABB getRenderBoundingBox(ManaSaturatorBlockEntity entity) {
        BlockPos pos = entity.getBlockPos();
        BlockState state = entity.getBlockState();
        if (!state.hasProperty(ManaSaturatorBlock.FORMED) || !state.getValue(ManaSaturatorBlock.FORMED)
                || !state.hasProperty(ManaSaturatorBlock.FACING)) {
            return new AABB(pos).expandTowards(0, 0.7, 0);
        }
        AABB box = new AABB(pos);
        for (BlockPos p : SaturatorStructure.cells(pos, state.getValue(ManaSaturatorBlock.FACING))) {
            box = box.minmax(new AABB(p));
        }
        return box.inflate(0.5);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public boolean shouldRenderOffScreen(ManaSaturatorBlockEntity entity) {
        return true;
    }

    @Override
    public void render(ManaSaturatorBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = entity.getLevel();
        if (level == null) {
            return;
        }
        BlockState state = entity.getBlockState();
        if (!state.hasProperty(ManaSaturatorBlock.FORMED)) {
            return;
        }
        if (!state.getValue(ManaSaturatorBlock.FORMED)) {
            renderManualAnvilItem(entity, partialTick, pose, buffers, level);
            return;
        }
        if (!state.hasProperty(ManaSaturatorBlock.FACING)) {
            return;
        }

        Direction facing = state.getValue(ManaSaturatorBlock.FACING);
        float time = (level.getGameTime() % 72000L) + partialTick;
        int sampled = LevelRenderer.getLightColor(level, entity.getBlockPos().above());
        int light = LightTexture.pack(
                Math.max(LightTexture.block(sampled), 10),
                Math.max(LightTexture.sky(sampled), 6));

        float progress = entity.isCrafting()
                ? Math.min(1f, entity.getProgressFraction() + partialTick * entity.speed() / (float) entity.currentWork())
                : 0f;

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Baked 16px Dark Occult static hull + full-bright violet/cyan rune, socket & crystal glow
        m.staticHull().draw(buffers, cutout, pose.last(), light, 0);
        m.staticGlow().draw(buffers, cutout, pose.last(), LightTexture.FULL_BRIGHT, 0);

        VertexConsumer vc = buffers.getBuffer(cutout);

        // 2. Smooth glowing Cryo-Source liquid inside both FRONT glazed wing columns (Z 4..12)
        renderColumnLiquid(entity, vc, pose.last(), time);

        // 3. Stamping Press Ram above anvil (clears vanilla Iron Golem head when idle)
        renderPressRam(entity, vc, pose.last(), light, progress);

        // 3b. Animated Victorian Theater Stage Curtains behind the Iron Golem & carrier entry wings
        renderAnimatedStageCurtains(entity, vc, pose.last(), light, time, partialTick);

        // 4. Authentic living golems (Iron Golem Smith + Poppy, Copper Carriers, Roof LampGolem) & anvil/deck items
        renderSmithGolem(entity, pose, buffers, m.poppy(), light, time, progress);
        renderAnvilBlank(entity, pose, buffers, light, packedOverlay, time, progress);
        SaturatorCarrierRenderer.render(itemRenderer, entity, pose, buffers, light, packedOverlay, time, partialTick);
        LampGolem.render(pose, buffers, light, entity.walker, partialTick, entity.lampState(), time, 32f, 12f);

        // 5. Installed Roof Cooling Co-Processor collars + spinning 1px aged-brass fans
        renderRoofCoolers(entity, level, facing, m, cutout, pose, buffers, light, time);

        // 6. Translucent smooth glowing cryo-cyan mana glass columns with vertical specular sheen (drawn after liquid)
        m.glassColumns().draw(buffers, Sprites.blocksTranslucent(), pose.last(), light, 0);

        pose.popPose();
    }

    // =========================================================================
    // Baked Dark Occult Static Hull (48 x 48 x 32 integer texels: X -16..32, Y -32..16, Z 0..32)
    // =========================================================================

    private static void bakeStaticHull(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();

        // --- A. Heavy Cast-Iron & Dark-Bronze Foundation Plinth (Y -32 .. -28) ---
        box(vc, p, -16f, -32f, 0f, 32f, -30f, 32f, SAT16_IRON, WHITE, 0);
        box(vc, p, -15f, -30f, 1f, 31f, -28f, 31f, SAT16_BRONZE, WHITE, 0);

        // --- B. 4 Network Pipe Sockets (10x10 integer-voxel bronze/iron housings) ---
        bakeSocketFront(vc, p, false);
        bakeSocketBack(vc, p, false);
        bakeSocketLeft(vc, p, false);
        bakeSocketRight(vc, p, false);

        // --- C. Lower Wing Pedestals (Y -28 .. -4) ---
        bakeLowerWing(vc, p, 16f, true);
        bakeLowerWing(vc, p, -16f, false);

        // --- D. Center Forge Pedestal, Anvil (top at Y = -2.5 = ANVIL_TOP 29.5) & Rear Wall ---
        box(vc, p, 2f, -28f, 2f, 14f, -6f, 30f, SAT16_IRON, WHITE, 0);
        box(vc, p, 0f, -28f, 2f, 2f, -6f, 30f, SAT16_COPPER, WHITE, 0);
        box(vc, p, 14f, -28f, 2f, 16f, -6f, 30f, SAT16_COPPER, WHITE, 0);
        box(vc, p, 0f, -18f, 1.5f, 16f, -16f, 2f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 0f, -18f, 30f, 16f, -16f, 30.5f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 4.5f, -15.5f, 1.4f, 11.5f, -8.5f, 2f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, 4.5f, -15.5f, 11.5f, -8.5f, 1.37f, SAT16_PORTHOLE);
        box(vc, p, 0.7f, -14.3f, 1.45f, 4.1f, -10.9f, 2f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, 0.9f, -14.1f, 3.9f, -11.1f, 1.42f, CM16_GAUGE);
        box(vc, p, 11.9f, -14.3f, 1.45f, 15.3f, -10.9f, 2f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, 12.1f, -14.1f, 15.1f, -11.1f, 1.42f, CM16_GAUGE);
        box(vc, p, 1f, -7.8f, 1.45f, 15f, -6.8f, 2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 0f, -6f, 2f, 16f, -4f, 31f, SAT16_IRON, WHITE, 0);
        box(vc, p, 0f, -6f, 1f, 16f, -4f, 2f, SAT16_BRONZE, WHITE, 0);

        // Cast-Iron Anvil seated on forge deck (X 2..14, Y -4..-2.5, Z 2..14 -> top flush with ANVIL_TOP = 29.5f)
        box(vc, p, 3f, -4f, 3f, 13f, -3.2f, 13f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 2f, -3.2f, 2f, 14f, -2.5f, 14f, SAT16_IRON, WHITE, 0);
        TextureAtlasSprite anvilTop = PixelMesh.sprite(SAT16_ANVIL_TOP);
        quad(vc, p,
                2f, -2.48f, 14f, 14f, -2.48f, 14f, 14f, -2.48f, 2f, 2f, -2.48f, 2f,
                anvilTop.getU(2f / 16f), anvilTop.getV(2f / 16f), anvilTop.getU(14f / 16f), anvilTop.getV(14f / 16f),
                WHITE, 0, 0f, 1f, 0f);

        // Rear Forge Backing Wall (X 0..16, Y -4..+8, Z 15..31)
        box(vc, p, 2f, -4f, 15f, 14f, 8f, 30f, SAT16_IRON, WHITE, 0);
        box(vc, p, 0f, -4f, 15f, 2f, 8f, 31f, SAT16_COPPER, WHITE, 0);
        box(vc, p, 14f, -4f, 15f, 16f, 8f, 31f, SAT16_COPPER, WHITE, 0);

        // --- D2. Victorian Theater Stage Curtains Proscenium ---
        bakeTheaterCurtainStage(vc, p);

        // Dark-bronze arch-frame pillars at front of forging chamber & outer wing corners (Y -4..+8)
        box(vc, p, 30f, -4f, 1f, 32f, 8f, 3f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 15f, -4f, 1f, 17f, 8f, 3f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -1f, -4f, 1f, 1f, 8f, 3f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -16f, -4f, 1f, -14f, 8f, 3f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 30f, -4f, 29f, 32f, 8f, 31f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -16f, -4f, 29f, -14f, 8f, 31f, SAT16_BRONZE, WHITE, 0);

        // --- E. Upper Glazed Source Columns at FRONT (Z 2..14) ---
        bakeGlazedColumn(vc, p, 18f, 2f);
        bakeGlazedColumn(vc, p, -14f, 2f);

        // --- F. Heavy Dark-Bronze Top Header Beam with Glowing Violet Rune Frieze, Aged-Brass Reliefs & Dual Gauges ---
        box(vc, p, -16f, 8f, 1f, 32f, 9f, 31f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -15f, 9f, 2f, 31f, 11f, 30f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -16f, 11f, 1f, 32f, 12f, 31f, SAT16_IRON, WHITE, 0);
        box(vc, p, -16.125f, 8.2f, 0.7f, -12.5f, 11.8f, 1.2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 28.5f, 8.2f, 0.7f, 32.125f, 11.8f, 1.2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -16.125f, 8.2f, 30.8f, -12.5f, 11.8f, 31.3f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 28.5f, 8.2f, 30.8f, 32.125f, 11.8f, 31.3f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -12.5f, 11.2f, 0.8f, 28.5f, 11.9f, 1.2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -12.5f, 8.1f, 0.8f, 28.5f, 8.8f, 1.2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -12.5f, 8.8f, 0.9f, -0.5f, 11.2f, 2f, SAT16_COPPER, WHITE, 0);
        box(vc, p, 16.5f, 8.8f, 0.9f, 28.5f, 11.2f, 2f, SAT16_COPPER, WHITE, 0);
        box(vc, p, -9.8f, 8.3f, 0.65f, -6.2f, 11.7f, 1.0f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, -9.5f, 8.55f, -6.5f, 11.45f, 0.62f, CM16_GAUGE);
        box(vc, p, 22.2f, 8.3f, 0.65f, 25.8f, 11.7f, 1.0f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, 22.5f, 8.55f, 25.5f, 11.45f, 0.62f, CM16_GAUGE);
        box(vc, p, -0.5f, 8.3f, 0.68f, 16.5f, 11.7f, 1.1f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, 0.0f, 8.5f, 16.0f, 11.5f, 0.64f, SAT16_FRIEZE);
        float[] strapX = {-1f, 15f};
        for (float sx : strapX) {
            box(vc, p, sx, 9f, 30f, sx + 2f, 11f, 31f, SAT16_BRASS, WHITE, 0);
        }
        float[] strapZ = {1f, 15f, 29f};
        for (float sz : strapZ) {
            box(vc, p, 31f, 9f, sz, 32f, 11f, sz + 2f, SAT16_BRASS, WHITE, 0);
            box(vc, p, -16f, 9f, sz, -15f, 11f, sz + 2f, SAT16_BRASS, WHITE, 0);
        }

        // --- G. 5 Roof Vent-Grille Bays at SaturatorStructure.VENTS (Y +12 .. +12.5) ---
        TextureAtlasSprite ventSprite = PixelMesh.sprite(SAT16_VENT);
        for (int vent : SaturatorStructure.VENTS) {
            float cx = 32f - (16f * SaturatorStructure.col(vent) + 8f);
            float cz = 16f * SaturatorStructure.dep(vent) + 8f;
            box(vc, p, cx - 5f, 12f, cz - 5f, cx + 5f, 12.5f, cz + 5f, SAT16_IRON, WHITE, 0);
            quad(vc, p,
                    cx - 4.5f, 12.52f, cz + 4.5f,
                    cx + 4.5f, 12.52f, cz + 4.5f,
                    cx + 4.5f, 12.52f, cz - 4.5f,
                    cx - 4.5f, 12.52f, cz - 4.5f,
                    ventSprite.getU0(), ventSprite.getV0(), ventSprite.getU1(), ventSprite.getV1(),
                    WHITE, 0, 0f, 1f, 0f);
        }

        // --- H. Dark-Bronze & Aged-Brass Cradle for Apex Prism Crystal ---
        box(vc, p, 4f, 12f, 4f, 12f, 13f, 12f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 4f, 13f, 4f, 5f, 14f, 5f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 11f, 13f, 4f, 12f, 14f, 5f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 4f, 13f, 11f, 5f, 14f, 12f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 11f, 13f, 11f, 12f, 14f, 12f, SAT16_BRASS, WHITE, 0);
    }

    private static void bakeLowerWing(VertexConsumer vc, PoseStack.Pose p, float x0, boolean isLeft) {
        float x1 = x0 + 16f;
        box(vc, p, x0 + 1f, -28f, 2f, x1 - 1f, -6f, 30f, SAT16_COPPER, WHITE, 0);
        box(vc, p, x0, -28f, 1f, x0 + 2f, -6f, 3f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x1 - 2f, -28f, 1f, x1, -6f, 3f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x0, -28f, 29f, x0 + 2f, -6f, 31f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x1 - 2f, -28f, 29f, x1, -6f, 31f, SAT16_BRONZE, WHITE, 0);

        ResourceLocation runeTex = isLeft ? SAT16_RUNE_LEFT : SAT16_RUNE_RIGHT;
        box(vc, p, x0 + 2f, -24f, 1.5f, x1 - 2f, -8f, 2.0f, SAT16_IRON, WHITE, 0);
        runeQuadNorth(vc, p, x0 + 2f, -24f, x1 - 2f, -8f, 1.47f, runeTex);
        box(vc, p, x0 + 2f, -27.4f, 1.5f, x1 - 2f, -24.8f, 2.0f, SAT16_BRASS, WHITE, 0);
        fullQuadNorth(vc, p, x0 + 3.2f, -27.1f, x0 + 5.6f, -25.1f, 1.46f, CM16_GAUGE);
        fullQuadNorth(vc, p, x1 - 5.6f, -27.1f, x1 - 3.2f, -25.1f, 1.46f, CM16_GAUGE);

        box(vc, p, x0 + 2f, -25f, 30.0f, x1 - 2f, -9f, 30.5f, SAT16_IRON, WHITE, 0);
        runeQuadSouth(vc, p, x0 + 2f, -25f, x1 - 2f, -9f, 30.53f, runeTex);
        if (isLeft) {
            box(vc, p, x1 - 1.0f, -25f, 4f, x1 - 0.5f, -9f, 16f, SAT16_IRON, WHITE, 0);
            runeQuadEast(vc, p, x1 - 0.47f, -25f, -9f, 4f, 16f, runeTex);
        } else {
            box(vc, p, x0 + 0.5f, -25f, 4f, x0 + 1.0f, -9f, 16f, SAT16_IRON, WHITE, 0);
            runeQuadWest(vc, p, x0 + 0.47f, -25f, -9f, 4f, 16f, runeTex);
        }

        // Deep Walnut & Dark-Bronze Carrier Deck at Y -6..-4 (top at Y = -4.0 matching SaturatorCarrierRenderer)
        box(vc, p, x0, -6f, 1f, x1, -5f, 31f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x0 + 1f, -5f, 2f, x1 - 1f, -4f, 30f, SAT16_WALNUT, WHITE, 0);
        box(vc, p, x0, -5f, 1f, x1, -4f, 2f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x0, -5f, 30f, x1, -4f, 31f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x0, -5f, 2f, x0 + 1f, -4f, 30f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x1 - 1f, -5f, 2f, x1, -4f, 30f, SAT16_BRONZE, WHITE, 0);
    }

    private static void bakeGlazedColumn(VertexConsumer vc, PoseStack.Pose p, float x0, float z0) {
        float x1 = x0 + 12f;
        float z1 = z0 + 12f;
        box(vc, p, x0, -4f, z0, x0 + 2f, 8f, z0 + 2f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x1 - 2f, -4f, z0, x1, 8f, z0 + 2f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x0, -4f, z1 - 2f, x0 + 2f, 8f, z1, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x1 - 2f, -4f, z1 - 2f, x1, 8f, z1, SAT16_BRONZE, WHITE, 0);
        box(vc, p, x0 + 2f, -4f, z0, x1 - 2f, -3f, z0 + 2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, x0 + 2f, -4f, z1 - 2f, x1 - 2f, -3f, z1, SAT16_BRASS, WHITE, 0);
        box(vc, p, x0, -4f, z0 + 2f, x0 + 2f, -3f, z1 - 2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, x1 - 2f, -4f, z0 + 2f, x1, -3f, z1 - 2f, SAT16_BRASS, WHITE, 0);

        box(vc, p, x0 + 2f, 7f, z0, x1 - 2f, 8f, z0 + 2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, x0 + 2f, 7f, z1 - 2f, x1 - 2f, 8f, z1, SAT16_BRASS, WHITE, 0);
        box(vc, p, x0, 7f, z0 + 2f, x0 + 2f, 8f, z1 - 2f, SAT16_BRASS, WHITE, 0);
        box(vc, p, x1 - 2f, 7f, z0 + 2f, x1, 8f, z1 - 2f, SAT16_BRASS, WHITE, 0);
    }

    private static void bakeGlassColumns(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        bakeColumnGlassPanes(vc, p, 18f, 2f);
        bakeColumnGlassPanes(vc, p, -14f, 2f);
    }

    private static void bakeColumnGlassPanes(VertexConsumer vc, PoseStack.Pose p, float x0, float z0) {
        float x1 = x0 + 12f;
        float z1 = z0 + 12f;
        TextureAtlasSprite glass = PixelMesh.sprite(SAT16_GLASS);
        float u0 = glass.getU0(), v0 = glass.getV0(), u1 = glass.getU1(), v1 = glass.getV1();
        float gx0 = x0 + 2f, gx1 = x1 - 2f;
        float gz0 = z0 + 2f, gz1 = z1 - 2f;
        float gy0 = -3f, gy1 = 7f;
        quad(vc, p, gx1, gy0, z0 + 1f, gx0, gy0, z0 + 1f, gx0, gy1, z0 + 1f, gx1, gy1, z0 + 1f, u0, v0, u1, v1, WHITE, 0, 0, 0, -1);
        quad(vc, p, gx0, gy0, z0 + 1f, gx1, gy0, z0 + 1f, gx1, gy1, z0 + 1f, gx0, gy1, z0 + 1f, u0, v0, u1, v1, WHITE, 0, 0, 0, 1);
        quad(vc, p, gx0, gy0, z1 - 1f, gx1, gy0, z1 - 1f, gx1, gy1, z1 - 1f, gx0, gy1, z1 - 1f, u0, v0, u1, v1, WHITE, 0, 0, 0, 1);
        quad(vc, p, gx1, gy0, z1 - 1f, gx0, gy0, z1 - 1f, gx0, gy1, z1 - 1f, gx1, gy1, z1 - 1f, u0, v0, u1, v1, WHITE, 0, 0, 0, -1);
        quad(vc, p, x0 + 1f, gy0, gz0, x0 + 1f, gy0, gz1, x0 + 1f, gy1, gz1, x0 + 1f, gy1, gz0, u0, v0, u1, v1, WHITE, 0, -1, 0, 0);
        quad(vc, p, x0 + 1f, gy0, gz1, x0 + 1f, gy0, gz0, x0 + 1f, gy1, gz0, x0 + 1f, gy1, gz1, u0, v0, u1, v1, WHITE, 0, 1, 0, 0);
        quad(vc, p, x1 - 1f, gy0, gz1, x1 - 1f, gy0, gz0, x1 - 1f, gy1, gz0, x1 - 1f, gy1, gz1, u0, v0, u1, v1, WHITE, 0, 1, 0, 0);
        quad(vc, p, x1 - 1f, gy0, gz0, x1 - 1f, gy0, gz1, x1 - 1f, gy1, gz1, x1 - 1f, gy1, gz0, u0, v0, u1, v1, WHITE, 0, -1, 0, 0);
    }

    // =========================================================================
    // Baked Static Glow (drawn full-bright)
    // =========================================================================

    private static void bakeStaticGlow(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();

        bakeSocketFront(vc, p, true);
        bakeSocketBack(vc, p, true);
        bakeSocketLeft(vc, p, true);
        bakeSocketRight(vc, p, true);

        runeQuadNorth(vc, p, 18f, -24f, 30f, -8f, 1.41f, SAT16_RUNE_LEFT_GLOW);
        runeQuadSouth(vc, p, 18f, -25f, 30f, -9f, 30.59f, SAT16_RUNE_LEFT_GLOW);
        runeQuadEast(vc, p, 31.59f, -25f, -9f, 4f, 16f, SAT16_RUNE_LEFT_GLOW);

        runeQuadNorth(vc, p, -14f, -24f, -2f, -8f, 1.41f, SAT16_RUNE_RIGHT_GLOW);
        runeQuadSouth(vc, p, -14f, -25f, -2f, -9f, 30.59f, SAT16_RUNE_RIGHT_GLOW);
        runeQuadWest(vc, p, -15.59f, -25f, -9f, 4f, 16f, SAT16_RUNE_RIGHT_GLOW);

        fullQuadNorth(vc, p, 0.0f, 8.5f, 16.0f, 11.5f, 0.59f, SAT16_FRIEZE_GLOW);
        fullQuadNorth(vc, p, 4.5f, -15.5f, 11.5f, -8.5f, 1.32f, SAT16_PORTHOLE_GLOW);

        box(vc, p, 5f, 13f, 5f, 11f, 15f, 11f, SAT16_CRYSTAL_GLOW, WHITE, 0);
        box(vc, p, 6f, 15f, 6f, 10f, 16f, 10f, SAT16_CRYSTAL_GLOW, WHITE, 0);
    }

    private static void bakeSocketFront(VertexConsumer vc, PoseStack.Pose p, boolean glow) {
        if (!glow) {
            box(vc, p, 3.5f, -28.5f, 0.4f, 12.5f, -19.5f, 2f, SAT16_BRONZE, WHITE, 0);
            fullQuadNorth(vc, p, 3.8f, -28.2f, 12.2f, -19.8f, 0.36f, SAT16_PORTHOLE);
        } else {
            fullQuadNorth(vc, p, 3.8f, -28.2f, 12.2f, -19.8f, 0.31f, SAT16_PORTHOLE_GLOW);
        }
    }

    private static void bakeSocketBack(VertexConsumer vc, PoseStack.Pose p, boolean glow) {
        if (!glow) {
            box(vc, p, 3f, -21f, 30f, 13f, -19f, 32f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 3f, -29f, 30f, 13f, -27f, 32f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 11f, -27f, 30f, 13f, -21f, 32f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 3f, -27f, 30f, 5f, -21f, 32f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 5f, -27f, 30f, 11f, -21f, 31f, SAT16_IRON, WHITE, 0);
            box(vc, p, 7f, -25f, 31f, 9f, -23f, 31.6f, SAT16_IRON, WHITE, 0);
        } else {
            box(vc, p, 6f, -23f, 31f, 10f, -22f, 31.5f, FROST_GLOW, WHITE, 0);
            box(vc, p, 6f, -26f, 31f, 10f, -25f, 31.5f, FROST_GLOW, WHITE, 0);
            box(vc, p, 9f, -25f, 31f, 10f, -23f, 31.5f, FROST_GLOW, WHITE, 0);
            box(vc, p, 6f, -25f, 31f, 7f, -23f, 31.5f, FROST_GLOW, WHITE, 0);
        }
    }

    private static void bakeSocketLeft(VertexConsumer vc, PoseStack.Pose p, boolean glow) {
        if (!glow) {
            box(vc, p, 30f, -21f, 19f, 32f, -19f, 29f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 30f, -29f, 19f, 32f, -27f, 29f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 30f, -27f, 19f, 32f, -21f, 21f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 30f, -27f, 27f, 32f, -21f, 29f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, 30f, -27f, 21f, 31f, -21f, 27f, SAT16_IRON, WHITE, 0);
            box(vc, p, 31f, -25f, 23f, 31.6f, -23f, 25f, SAT16_IRON, WHITE, 0);
        } else {
            box(vc, p, 31f, -23f, 22f, 31.5f, -22f, 26f, FROST_GLOW, WHITE, 0);
            box(vc, p, 31f, -26f, 22f, 31.5f, -25f, 26f, FROST_GLOW, WHITE, 0);
            box(vc, p, 31f, -25f, 22f, 31.5f, -23f, 23f, FROST_GLOW, WHITE, 0);
            box(vc, p, 31f, -25f, 25f, 31.5f, -23f, 26f, FROST_GLOW, WHITE, 0);
        }
    }

    private static void bakeSocketRight(VertexConsumer vc, PoseStack.Pose p, boolean glow) {
        if (!glow) {
            box(vc, p, -16f, -21f, 19f, -14f, -19f, 29f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, -16f, -29f, 19f, -14f, -27f, 29f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, -16f, -27f, 19f, -14f, -21f, 21f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, -16f, -27f, 27f, -14f, -21f, 29f, SAT16_BRONZE, WHITE, 0);
            box(vc, p, -15f, -27f, 21f, -14f, -21f, 27f, SAT16_IRON, WHITE, 0);
            box(vc, p, -15.6f, -25f, 23f, -15f, -23f, 25f, SAT16_IRON, WHITE, 0);
        } else {
            box(vc, p, -15.5f, -23f, 22f, -15f, -22f, 26f, FROST_GLOW, WHITE, 0);
            box(vc, p, -15.5f, -26f, 22f, -15f, -25f, 26f, FROST_GLOW, WHITE, 0);
            box(vc, p, -15.5f, -25f, 22f, -15f, -23f, 23f, FROST_GLOW, WHITE, 0);
            box(vc, p, -15.5f, -25f, 25f, -15f, -23f, 26f, FROST_GLOW, WHITE, 0);
        }
    }

    private static void fullQuadNorth(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1,
                                      float z, ResourceLocation tex) {
        TextureAtlasSprite s = PixelMesh.sprite(tex);
        quad(vc, p, x1, y0, z, x0, y0, z, x0, y1, z, x1, y1, z,
                s.getU0(), s.getV0(), s.getU1(), s.getV1(), WHITE, 0, 0, 0, -1);
    }

    private static void runeQuadNorth(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1,
                                      float z, ResourceLocation tex) {
        TextureAtlasSprite s = PixelMesh.sprite(tex);
        quad(vc, p, x1, y0, z, x0, y0, z, x0, y1, z, x1, y1, z,
                s.getU(2f / 16f), s.getV(0f), s.getU(14f / 16f), s.getV(1f), WHITE, 0, 0, 0, -1);
    }

    private static void runeQuadSouth(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1,
                                      float z, ResourceLocation tex) {
        TextureAtlasSprite s = PixelMesh.sprite(tex);
        quad(vc, p, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z,
                s.getU(2f / 16f), s.getV(0f), s.getU(14f / 16f), s.getV(1f), WHITE, 0, 0, 0, 1);
    }

    private static void runeQuadEast(VertexConsumer vc, PoseStack.Pose p, float x, float y0, float y1, float z0, float z1,
                                     ResourceLocation tex) {
        TextureAtlasSprite s = PixelMesh.sprite(tex);
        quad(vc, p, x, y0, z1, x, y0, z0, x, y1, z0, x, y1, z1,
                s.getU(2f / 16f), s.getV(0f), s.getU(14f / 16f), s.getV(1f), WHITE, 0, 1, 0, 0);
    }

    private static void runeQuadWest(VertexConsumer vc, PoseStack.Pose p, float x, float y0, float y1, float z0, float z1,
                                     ResourceLocation tex) {
        TextureAtlasSprite s = PixelMesh.sprite(tex);
        quad(vc, p, x, y0, z0, x, y0, z1, x, y1, z1, x, y1, z0,
                s.getU(2f / 16f), s.getV(0f), s.getU(14f / 16f), s.getV(1f), WHITE, 0, -1, 0, 0);
    }

    private static void bakeTheaterCurtainStage(VertexConsumer vc, PoseStack.Pose p) {
        // 1. Continuous aged-brass theater curtain rod under header beam
        box(vc, p, -14.2f, 7.35f, 14.0f, 30.2f, 7.95f, 14.55f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -14.5f, 7.1f, 13.85f, -13.6f, 8.0f, 14.7f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 29.6f, 7.1f, 13.85f, 30.5f, 8.0f, 14.7f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -0.3f, 7.15f, 13.85f, 0.5f, 8.0f, 14.7f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 15.5f, 7.15f, 13.85f, 16.3f, 8.0f, 14.7f, SAT16_BRASS, WHITE, 0);

        // 2. Top draped scalloped burgundy velvet valance/pelmet across entire stage
        TextureAtlasSprite valance = PixelMesh.sprite(SAT16_CURTAIN_VALANCE);
        for (float vx = -14f; vx < 29.9f; vx += 8f) {
            float vx1 = Math.min(30f, vx + 8f);
            float uSpan = (vx1 - vx) / 8f;
            float u0 = valance.getU0(), u1 = valance.getU(uSpan);
            float v0 = valance.getV0(), v1 = valance.getV1();
            quad(vc, p, vx1, 5.2f, 13.85f, vx, 5.2f, 13.85f, vx, 7.8f, 13.85f, vx1, 7.8f, 13.85f,
                    u0, v0, u1, v1, WHITE, 0, 0f, 0f, -1f);
            quad(vc, p, vx, 5.2f, 13.85f, vx1, 5.2f, 13.85f, vx1, 7.8f, 13.85f, vx, 7.8f, 13.85f,
                    u0, v0, u1, v1, WHITE, 0, 0f, 0f, 1f);
        }

        // 3. Center Stage 3D-pleated velvet backdrop right behind the Iron Golem
        TextureAtlasSprite curtain = PixelMesh.sprite(SAT16_CURTAIN);
        int centerStrips = 8;
        float cx0 = 0.6f, cx1 = 15.4f;
        float stripW = (cx1 - cx0) / centerStrips;
        for (int i = 0; i < centerStrips; i++) {
            float sx0 = cx0 + i * stripW;
            float sx1 = sx0 + stripW;
            float zA = (i % 2 == 0) ? 14.34f : 14.72f;
            float zB = (i % 2 == 0) ? 14.72f : 14.34f;
            float u0 = curtain.getU((i % 4) * 0.25f);
            float u1 = curtain.getU(((i % 4) + 1) * 0.25f);
            float v0 = curtain.getV0(), v1 = curtain.getV1();
            quad(vc, p, sx1, -3.8f, zB, sx0, -3.8f, zA, sx0, 6.8f, zA, sx1, 6.8f, zB,
                    u0, v0, u1, v1, WHITE, 0, 0f, 0f, -1f);
        }

        // 4. Fixed outer wing velvet curtains behind the front glazed columns
        bakeFlatDoubleCurtain(vc, p, curtain, 20.2f, 30.0f, -3.8f, 6.8f, 14.55f);
        bakeFlatDoubleCurtain(vc, p, curtain, -14.0f, -4.2f, -3.8f, 6.8f, 14.55f);

        // 5. Rear backstage cyclorama velvet drapes & outer backstage side wings
        bakeFlatDoubleCurtain(vc, p, curtain, 16.0f, 30.0f, -4.0f, 8.0f, 30.15f);
        bakeFlatDoubleCurtain(vc, p, curtain, -14.0f, 0.0f, -4.0f, 8.0f, 30.15f);
        float cu0 = curtain.getU0(), cu1 = curtain.getU1(), cv0 = curtain.getV0(), cv1 = curtain.getV1();
        quad(vc, p, 29.85f, -4.0f, 14.6f, 29.85f, -4.0f, 30.1f, 29.85f, 8.0f, 30.1f, 29.85f, 8.0f, 14.6f,
                cu0, cv0, cu1, cv1, WHITE, 0, -1f, 0f, 0f);
        quad(vc, p, 29.85f, -4.0f, 30.1f, 29.85f, -4.0f, 14.6f, 29.85f, 8.0f, 14.6f, 29.85f, 8.0f, 30.1f,
                cu0, cv0, cu1, cv1, WHITE, 0, 1f, 0f, 0f);
        quad(vc, p, -13.85f, -4.0f, 30.1f, -13.85f, -4.0f, 14.6f, -13.85f, 8.0f, 14.6f, -13.85f, 8.0f, 30.1f,
                cu0, cv0, cu1, cv1, WHITE, 0, 1f, 0f, 0f);
        quad(vc, p, -13.85f, -4.0f, 14.6f, -13.85f, -4.0f, 30.1f, -13.85f, 8.0f, 30.1f, -13.85f, 8.0f, 14.6f,
                cu0, cv0, cu1, cv1, WHITE, 0, -1f, 0f, 0f);
    }

    private static void bakeFlatDoubleCurtain(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s,
                                              float x0, float x1, float y0, float y1, float z) {
        float u0 = s.getU0();
        float u1 = s.getU(Mth.clamp((x1 - x0) / 14f, 0.25f, 1f));
        float v0 = s.getV0(), v1 = s.getV1();
        quad(vc, p, x1, y0, z, x0, y0, z, x0, y1, z, x1, y1, z, u0, v0, u1, v1, WHITE, 0, 0f, 0f, -1f);
        quad(vc, p, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, u0, v0, u1, v1, WHITE, 0, 0f, 0f, 1f);
    }

    /**
     * Renders the left & right parted theater wing curtains aligned directly over the Bringer (X=17.3) and Taker
     * (X=-1.3) carrier entry passages at Z=14.5 so they smoothly part laterally and billow as helper golems pass.
     */
    private static void renderAnimatedStageCurtains(ManaSaturatorBlockEntity entity, VertexConsumer vc, PoseStack.Pose p,
                                                    int light, float time, float partialTick) {
        TextureAtlasSprite curtain = PixelMesh.sprite(SAT16_CURTAIN);

        SaturatorCarrierRenderer.carrierState(entity.bringer, true, partialTick, CARRIER_STATE);
        renderPartedPassageCurtains(vc, p, curtain, light, time,
                15.3f, 17.3f, 20.3f, CARRIER_STATE[2], CARRIER_STATE[3], 0f);

        SaturatorCarrierRenderer.carrierState(entity.taker, false, partialTick, CARRIER_STATE);
        renderPartedPassageCurtains(vc, p, curtain, light, time,
                -4.3f, -1.3f, 0.7f, CARRIER_STATE[2], CARRIER_STATE[3], 2.1f);
    }

    private static void renderPartedPassageCurtains(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s,
                                                    int light, float time, float anchorMinX, float splitX,
                                                    float anchorMaxX, float carrierZ, float moveDirZ, float phase) {
        float dist = Math.abs(carrierZ - 14.5f);
        float open = PixelMesh.smoothstep(1f - Mth.clamp(dist / 5.8f, 0f, 1f));
        float dirSign = (Math.abs(moveDirZ) > 0.1f) ? moveDirZ : ((carrierZ < 14.5f) ? -0.55f : 0.35f);
        float idleBreath = 0.12f * Mth.sin(time * 0.055f + phase);
        float activeRipple = 0.22f * open * Mth.sin(time * 0.32f + phase);

        boolean minIsGlassSide = anchorMinX < 0f;
        boolean maxIsGlassSide = anchorMaxX > 16f;

        renderDrapedCurtainLeaf(vc, p, s, light, anchorMinX, splitX + 0.12f, -1f, open,
                dirSign, idleBreath + activeRipple, minIsGlassSide);
        renderDrapedCurtainLeaf(vc, p, s, light, anchorMaxX, splitX - 0.12f, 1f, open,
                dirSign, -idleBreath + activeRipple, maxIsGlassSide);
    }

    private static void renderDrapedCurtainLeaf(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s, int light,
                                                float anchorX, float closedFreeX, float partDir, float open,
                                                float billowDir, float ripple, boolean clampBehindGlass) {
        float[] ys = {6.9f, 3.6f, 0.1f, -3.8f};
        float[] vs = {0f, 0.31f, 0.64f, 1f};
        float[] latFactors = {0.22f, 0.68f, 0.94f, 1.0f};
        float[] billowFactors = {0.0f, 0.48f, 0.86f, 1.0f};

        float baseZ = 14.52f;
        float leafWidth = Math.abs(closedFreeX - anchorX);
        float maxPart = Math.min(leafWidth * 0.72f, 1.85f);
        float u0 = s.getU0();
        float u1 = s.getU(Mth.clamp(leafWidth / 4.5f, 0.35f, 1f));

        for (int seg = 0; seg < 3; seg++) {
            float yTop = ys[seg], yBot = ys[seg + 1];
            float vTop = s.getV(vs[seg]), vBot = s.getV(vs[seg + 1]);

            float freeTopX = closedFreeX + partDir * maxPart * open * latFactors[seg];
            float freeBotX = closedFreeX + partDir * maxPart * open * latFactors[seg + 1];

            float zOffTop = (billowDir * 1.45f * open + ripple) * billowFactors[seg];
            float zOffBot = (billowDir * 1.45f * open + ripple) * billowFactors[seg + 1];

            float freeTopZ = baseZ + zOffTop;
            float freeBotZ = baseZ + zOffBot;
            if (clampBehindGlass) {
                freeTopZ = Math.max(14.32f, freeTopZ);
                freeBotZ = Math.max(14.32f, freeBotZ);
            }

            float x0Top, z0Top, x1Top, z1Top, x0Bot, z0Bot, x1Bot, z1Bot;
            if (anchorX < closedFreeX) {
                x0Top = anchorX; z0Top = baseZ; x1Top = freeTopX; z1Top = freeTopZ;
                x0Bot = anchorX; z0Bot = baseZ; x1Bot = freeBotX; z1Bot = freeBotZ;
            } else {
                x0Top = freeTopX; z0Top = freeTopZ; x1Top = anchorX; z1Top = baseZ;
                x0Bot = freeBotX; z0Bot = freeBotZ; x1Bot = anchorX; z1Bot = baseZ;
            }
            quad(vc, p, x1Bot, yBot, z1Bot, x0Bot, yBot, z0Bot, x0Top, yTop, z0Top, x1Top, yTop, z1Top,
                    u0, vTop, u1, vBot, WHITE, light, 0f, 0f, -1f);
            quad(vc, p, x0Bot, yBot, z0Bot, x1Bot, yBot, z1Bot, x1Top, yTop, z1Top, x0Top, yTop, z0Top,
                    u0, vTop, u1, vBot, WHITE, light, 0f, 0f, 1f);
        }
    }

    private static void bakeCoolerCollar(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -5f, 0f, -5f, 5f, 2f, -3.5f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -5f, 0f, 3.5f, 5f, 2f, 5f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -5f, 0f, -3.5f, -3.5f, 2f, 3.5f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, 3.5f, 0f, -3.5f, 5f, 2f, 3.5f, SAT16_BRONZE, WHITE, 0);
        box(vc, p, -3.5f, 0f, -3.5f, 3.5f, 0.8f, 3.5f, SAT16_IRON, WHITE, 0);
        box(vc, p, -5f, 2f, -5f, -3.5f, 2.6f, -3.5f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 3.5f, 2f, -5f, 5f, 2.6f, -3.5f, SAT16_BRASS, WHITE, 0);
        box(vc, p, -5f, 2f, 3.5f, -3.5f, 2.6f, 5f, SAT16_BRASS, WHITE, 0);
        box(vc, p, 3.5f, 2f, 3.5f, 5f, 2.6f, 5f, SAT16_BRASS, WHITE, 0);
    }

    private static void bakeCoolerFan(VertexConsumer vc, PoseStack pose) {
        for (int b = 0; b < 4; b++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(b * 90f));
            pose.mulPose(Axis.XP.rotationDegrees(12f));
            box(vc, pose.last(), -0.75f, -0.5f, 1.0f, 0.75f, 0.5f, 3.5f, SAT16_BRASS, WHITE, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -1.0f, -0.5f, -1.0f, 1.0f, 0.75f, 1.0f, SAT16_IRON, WHITE, 0);
    }

    // =========================================================================
    // Dynamic Parts & Living Golems
    // =========================================================================

    private static void renderColumnLiquid(ManaSaturatorBlockEntity entity, VertexConsumer vc, PoseStack.Pose p, float time) {
        if (entity.getSource() <= 0) {
            return;
        }
        float fill = 0.1f + 0.9f * entity.getSourceFraction();
        float wob = entity.isCrafting() ? 0.35f * Mth.sin(time * 0.45f) : 0.12f * Mth.sin(time * 0.14f);
        float topY = Mth.clamp(-3.8f + 10.6f * fill + wob, -3.2f, 7.1f);
        box(vc, p, 20f, -3.8f, 4f, 28f, topY, 12f, SAT16_LIQUID, WHITE, LightTexture.FULL_BRIGHT);
        box(vc, p, -12f, -3.8f, 4f, -4f, topY, 12f, SAT16_LIQUID, WHITE, LightTexture.FULL_BRIGHT);
    }

    /** Strike phase {@code 0..1} within one of the five hammer strikes of a ritual. */
    private static float strikePhase(float progress) {
        return (progress * 5f) % 1f;
    }

    private static void renderPressRam(ManaSaturatorBlockEntity entity, VertexConsumer vc, PoseStack.Pose p, int light, float progress) {
        float ramY = 6.3f;
        if (entity.isCrafting()) {
            float ph = strikePhase(progress);
            if (ph < 0.65f) {
                float k = ph / 0.65f;
                ramY = Mth.lerp(PixelMesh.smoothstep(k), 5.6f, 6.4f);
            } else if (ph < 0.75f) {
                float k = (ph - 0.65f) / 0.10f;
                ramY = Mth.lerp(k * k, 6.4f, 1.0f);
            } else if (ph < 0.86f) {
                ramY = 1.0f;
            } else {
                float k = (ph - 0.86f) / 0.14f;
                ramY = Mth.lerp(PixelMesh.smoothstep(k), 1.0f, 5.6f);
            }
        }
        if (ramY + 1.6f < 8.0f) {
            box(vc, p, 6f, ramY + 1.6f, 4f, 10f, 8.0f, 8f, SAT16_IRON, WHITE, light);
        }
        box(vc, p, 4.5f, ramY, 3.5f, 11.5f, ramY + 0.9f, 8.5f, SAT16_IRON, WHITE, light);
        box(vc, p, 4.0f, ramY + 0.9f, 3.0f, 12.0f, ramY + 1.6f, 9.0f, SAT16_BRONZE, WHITE, light);
    }

    /**
     * Iron golem smith: five wind-up/strike/pause beats per ritual. When waiting for a blank it watches calmly; when completely
     * idle it holds out a poppy like a vanilla village iron golem.
     */
    private void renderSmithGolem(ManaSaturatorBlockEntity entity, PoseStack pose, MultiBufferSource buffers,
                                  Baked poppy, int light, float time, float progress) {
        rightLeg.xRot = 0f;
        leftLeg.xRot = 0f;
        boolean hasItem = !entity.getHeldItem().isEmpty() || !entity.bringer.hands.isEmpty();
        boolean flower = false;
        if (entity.isCrafting()) {
            float ph = strikePhase(progress);
            float arm;
            if (ph < 0.65f) {
                float k = ph / 0.65f;
                arm = -1.15f - 0.6f * PixelMesh.smoothstep(k);
            } else if (ph < 0.75f) {
                float k = (ph - 0.65f) / 0.1f;
                arm = -1.75f + 0.6f * k * k;
            } else {
                arm = -1.15f;
            }
            rightArm.xRot = arm;
            leftArm.xRot = arm;
            head.xRot = 0.45f;
            head.yRot = 0f;
        } else if (hasItem) {
            rightArm.xRot = -0.35f;
            leftArm.xRot = -0.35f;
            head.xRot = 0.4f;
            head.yRot = Mth.sin(time * 0.04f) * 0.25f;
        } else {
            flower = true;
            rightArm.xRot = -0.8f + 0.025f * Mth.sin(time * 0.09f);
            leftArm.xRot = 0f;
            head.xRot = 0.1f;
            head.yRot = Mth.sin(time * 0.03f) * 0.35f;
        }
        rightArm.yRot = 0f;
        leftArm.yRot = 0f;

        pose.pushPose();
        pose.translate(lx(24f), ly(ANVIL_TOP), lz(GOLEM_Z));
        pose.scale(-GOLEM_SCALE, -GOLEM_SCALE, GOLEM_SCALE);
        pose.translate(0f, -1.501f, 0f);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GOLEM));
        golem.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (flower) {
            pose.pushPose();
            rightArm.translateAndRotate(pose);
            pose.translate(-1.1875f, 1.0625f, -0.9375f);
            pose.translate(0.5f, 0.5f, 0.5f);
            pose.scale(0.5f, 0.5f, 0.5f);
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            pose.translate(-0.5f, -0.5f, -0.5f);
            poppy.draw(buffers, RenderType.cutout(), pose.last(), light, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Blank lying on the anvil: flattens progressively across the ritual and squashes momentarily on each strike. */
    private void renderAnvilBlank(ManaSaturatorBlockEntity entity, PoseStack pose, MultiBufferSource buffers, int light,
                                  int overlay, float time, float progress) {
        ItemStack held = entity.getHeldItem();
        if (held.isEmpty()) {
            return;
        }
        boolean block = held.getItem() instanceof BlockItem;
        float squash = 1f;
        if (entity.isCrafting()) {
            float ph = strikePhase(progress);
            float hit = ph >= 0.73f && ph < 0.86f ? 1f - Math.abs(ph - 0.76f) / 0.1f : 0f;
            squash = (1f - 0.45f * progress) * (1f - 0.3f * Math.max(0f, hit));
        }
        pose.pushPose();
        if (block) {
            float size = 0.56f;
            pose.translate(lx(24f), ly(ANVIL_TOP) + size * 0.25f * squash, lz(ITEM_Z));
            pose.scale(1f, squash, 1f);
            pose.mulPose(Axis.YP.rotationDegrees(entity.isCrafting() ? 0f : 18f + Mth.sin(time * 0.05f) * 6f));
            pose.scale(size, size, size);
        } else {
            pose.translate(lx(24f), ly(ANVIL_TOP) + 0.02f, lz(ITEM_Z));
            pose.mulPose(Axis.XP.rotationDegrees(90f));
            pose.mulPose(Axis.ZP.rotationDegrees(15f));
            pose.scale(0.3f, 0.3f, 0.3f);
        }
        itemRenderer.renderStatic(held, ItemDisplayContext.FIXED, light, overlay, pose, buffers, entity.getLevel(), 0);
        pose.popPose();
    }

    private static void renderRoofCoolers(ManaSaturatorBlockEntity entity, Level level, Direction facing,
                                          Meshes m, RenderType cutout, PoseStack pose, MultiBufferSource buffers,
                                          int light, float time) {
        BlockPos controller = entity.getBlockPos();
        float speed = entity.isCrafting() ? 20f : 3f;
        for (int vent : SaturatorStructure.VENTS) {
            BlockState s = level.getBlockState(SaturatorStructure.cellPos(controller, facing, vent));
            if (!(s.getBlock() instanceof SaturatorPartBlock) || !s.getValue(SaturatorPartBlock.COOLER)) {
                continue;
            }
            float cx = 32f - (16f * SaturatorStructure.col(vent) + 8f);
            float cz = 16f * SaturatorStructure.dep(vent) + 8f;

            pose.pushPose();
            pose.translate(cx * PIXEL, 12.0f * PIXEL, cz * PIXEL);
            m.coolerCollar().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();

            pose.pushPose();
            pose.translate(cx * PIXEL, 13.0f * PIXEL, cz * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees((time * speed + vent * 37f) % 360f));
            m.coolerFan().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }
    }

    // =========================================================================
    // Unformed Standalone Anvil Item / End Rod Ritual
    // =========================================================================

    private static void renderManualAnvilItem(ManaSaturatorBlockEntity entity, float partialTick, PoseStack pose,
                                              MultiBufferSource buffers, Level level) {
        ItemStack item = entity.anvilItem();
        if (item.isEmpty()) {
            return;
        }
        int light = LevelRenderer.getLightColor(level, entity.getBlockPos().above());
        float time = (level.getGameTime() % 72000L) + partialTick;
        if (entity.rodStage() != EndRodRitual.NONE) {
            float progress = EndRodRitual.overallProgress(entity.rodStage(), entity.manualHits());
            float width = Mth.lerp(progress, 0.34f, 0.14f);
            float height = Mth.lerp(progress, 0.34f, 0.54f);
            pose.pushPose();
            pose.translate(0.5, 15f / 16f + height * 0.5f, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(time * 0.8f));
            pose.scale(width, height, width);
            Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
            pose.popPose();

            int totalOrbit = entity.rodEyes() + entity.rodTears() + entity.rodNetherite();
            if (totalOrbit > 0) {
                if (orbitEye == null) {
                    orbitEye = new ItemStack(Items.ENDER_EYE);
                    orbitTear = new ItemStack(Items.GHAST_TEAR);
                    orbitNetherite = new ItemStack(Items.NETHERITE_INGOT);
                }
                int idx = 0;
                for (int i = 0; i < entity.rodEyes(); i++, idx++) {
                    renderOrbitReagent(pose, buffers, level, light, time, idx, totalOrbit, orbitEye);
                }
                for (int i = 0; i < entity.rodTears(); i++, idx++) {
                    renderOrbitReagent(pose, buffers, level, light, time, idx, totalOrbit, orbitTear);
                }
                for (int i = 0; i < entity.rodNetherite(); i++, idx++) {
                    renderOrbitReagent(pose, buffers, level, light, time, idx, totalOrbit, orbitNetherite);
                }
            }
            return;
        }
        pose.pushPose();
        if (ManaSaturatorBlockEntity.isManualInput(level, item)) {
            float squash = 1f - 0.55f * entity.manualHits() / (float) ManaSaturatorBlockEntity.MANUAL_HITS;
            float size = 0.36f;
            pose.translate(0.5, 15f / 16f + size * squash * 0.5f, 0.5);
            pose.scale(size * (1f + (1f - squash) * 0.35f), size * squash, size * (1f + (1f - squash) * 0.35f));
            Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        } else {
            pose.translate(0.5, 15.2f / 16f, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(15f * Mth.sin(time * 0.05f)));
            pose.mulPose(Axis.XP.rotationDegrees(90f));
            pose.scale(0.45f, 0.45f, 0.45f);
            Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        }
        pose.popPose();
    }

    private static void renderOrbitReagent(PoseStack pose, MultiBufferSource buffers, Level level, int light,
                                           float time, int idx, int total, ItemStack reagent) {
        float angle = (time * 0.06f) + (float) (2.0 * Math.PI * idx / total);
        double radius = 0.34;
        double y = 1.18 + 0.04 * Mth.sin(time * 0.08f + idx);
        pose.pushPose();
        pose.translate(0.5 + radius * Math.cos(angle), y, 0.5 + radius * Math.sin(angle));
        pose.mulPose(Axis.YP.rotation(-angle));
        pose.scale(0.20f, 0.20f, 0.20f);
        Minecraft.getInstance().getItemRenderer().renderStatic(reagent, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        pose.popPose();
    }
}
