package com.golemlogix.client;

import com.golemlogix.blockentity.CryoMainframeBlockEntity;
import com.golemlogix.blocks.CryoMainframeBlock;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.BlockQuads;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.system.MainframeStructure;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;
import static com.golemlogix.client.render.PixelMesh.wall;

/**
 * The whole assembled Cryo-Mainframe: a weathered copper and walnut 3 x 2 x 2 cabinet in an aged-brass frame
 * with snow caps, hanging icicles, and a carved glowing rune plinth; behind double glass doors a clockwork brass
 * gear &amp; rune back wall and two shelves of calculators on which snowman crews assemble items; on top a frieze
 * with a rotating rune drum, flanking brass gears, two analog pressure gauges, and a red roof valve wheel.
 * Atlants hold the cabinet at the sides (they are real blocks). While someone has the cabinet window open, the doors swing outwards.
 * <p>
 * Static cabinet geometry lives in {@link MainframeCabinetMesh}; animated atlants and copper golems live in {@link MainframeCrew}.
 * Coordinates are pixels in the owner's north-facing frame: X -16..32 (three cells across), Y 0..32, Z 0..32 (front = Z 0).
 */
public class CryoMainframeRenderer extends LegacyBer<CryoMainframeBlockEntity> {
    static final Identifier BRONZE = modBlock("sat_bronze"), BRASS = modBlock("sat_brass"), DARK = modBlock("sat_dark"),
            WEATH_COPPER = modBlock("mainframe_copper"), WALNUT = modBlock("mainframe_walnut"),
            PLINTH_RUNES = modBlock("mainframe_plinth_runes"), PLINTH_RUNES_GLOW = modBlock("mainframe_plinth_runes_glow"),
            RUNE_DRUM = modBlock("mainframe_rune_drum"), RUNE_DRUM_GLOW = modBlock("mainframe_rune_drum_glow"),
            BACK_GEARS = modBlock("mainframe_back_gears"), BACK_GEARS_GLOW = modBlock("mainframe_back_gears_glow"),
            GLASS = modBlock("sat_glass"), ICE = modBlock("sat_ice"),
            GAUGE = modBlock("monitor_gauge"), FLOOR = modBlock("mainframe_floor");

    static final float SHELF_0_FLOOR = 3.2f, SHELF_1_FLOOR = 16.2f;
    private static final float DOOR_MAX_ANGLE = 95f;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DOOR_HANDLE_TINT = 0xFFFFE6A0;
    private static final int DOOR_GLASS_TINT = 0xB0DDF6FF;

    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;
    private static final Vector3f SCRATCH_PROJ = new Vector3f();

    private record Meshes(int atlasEpoch, BerBuffers.Baked cabinet, BerBuffers.Baked valveWheel,
                          BerBuffers.Baked runeDrum, BerBuffers.Baked runeDrumGlow,
                          BerBuffers.Baked friezeGear, BerBuffers.Baked backGear,
                          BerBuffers.Baked calcOff, BerBuffers.Baked calcOn,
                          BerBuffers.Baked furnishAmbient, BerBuffers.Baked furnishLanterns,
                          BerBuffers.Baked closedDoorsFrame, BerBuffers.Baked closedDoorsGlass) {
    }

    private static Meshes meshes;

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            BlockState baseCalc = ModBlocks.CRYO_CALCULATOR.get().defaultBlockState();
            meshes = new Meshes(epoch,
                    BerBuffers.bake(MainframeCabinetMesh::bakeCabinet),
                    BerBuffers.bake(MainframeCabinetMesh::bakeValveWheel),
                    BerBuffers.bake(MainframeCabinetMesh::bakeRuneDrum),
                    BerBuffers.bake(MainframeCabinetMesh::bakeRuneDrumGlow),
                    BerBuffers.bake(MainframeCabinetMesh::bakeFriezeGear),
                    BerBuffers.bake(MainframeCabinetMesh::bakeBackGear),
                    bakeUnitBlock(baseCalc.setValue(GolemProperties.ACTIVE, false)),
                    bakeUnitBlock(baseCalc.setValue(GolemProperties.ACTIVE, true)),
                    BerBuffers.bake(MainframeCabinetMesh::bakeFurnishAmbient),
                    BerBuffers.bake(MainframeCabinetMesh::bakeFurnishLanterns),
                    BerBuffers.bake(CryoMainframeRenderer::bakeClosedDoorsFrame),
                    BerBuffers.bake(CryoMainframeRenderer::bakeClosedDoorsGlass));
        }
        return meshes;
    }

    private static void bakeClosedDoorsFrame(VertexConsumer vc, PoseStack pose) {
        bakeDoorFrame(vc, pose, -14f, 8f, 0);
        bakeDoorFrame(vc, pose, 30f, 8f, 0);
    }

    private static void bakeClosedDoorsGlass(VertexConsumer vc, PoseStack pose) {
        bakeDoorGlass(vc, pose, -14f, 8f, 0);
        bakeDoorGlass(vc, pose, 30f, 8f, 0);
    }

    private static void bakeDoorFrame(VertexConsumer vc, PoseStack pose, float hinge, float edge, int light) {
        float w = edge - hinge;
        pose.pushPose();
        pose.translate(hinge * PIXEL, 0f, PIXEL);
        PoseStack.Pose p = pose.last();
        float x0 = Math.min(0, w), x1 = Math.max(0, w);
        box(vc, p, x0, 3, -0.6f, x1, 4.4f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0, 26.6f, -0.6f, x1, 28, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0, 4.4f, -0.6f, x0 + 1.4f, 26.6f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x1 - 1.4f, 4.4f, -0.6f, x1, 26.6f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0 + 1.4f, 15f, -0.4f, x1 - 1.4f, 16f, 0.4f, BRASS, WHITE, light);
        float hx = w > 0 ? x1 - 3.2f : x0 + 2.2f;
        box(vc, p, hx, 13f, -1.6f, hx + 1f, 18f, -0.6f, BRASS, DOOR_HANDLE_TINT, light);
        pose.popPose();
    }

    private static void bakeDoorGlass(VertexConsumer glass, PoseStack pose, float hinge, float edge, int light) {
        float w = edge - hinge;
        pose.pushPose();
        pose.translate(hinge * PIXEL, 0f, PIXEL);
        PoseStack.Pose gp = pose.last();
        float x0 = Math.min(0, w), x1 = Math.max(0, w);
        wall(glass, gp, x0 + 1.4f, 4.4f, x1 - 1.4f, 15f, 0f, GLASS, DOOR_GLASS_TINT, light);
        wall(glass, gp, x0 + 1.4f, 16f, x1 - 1.4f, 26.6f, 0f, GLASS, DOOR_GLASS_TINT, light);
        pose.popPose();
    }

    private static BerBuffers.Baked bakeUnitBlock(BlockState state) {
        return BerBuffers.bake((vc, p) -> BlockQuads.draw(p.last(), vc, state, 0, OverlayTexture.NO_OVERLAY));
    }

    public static void clearBaked() {
        meshes = null;
    }

    public CryoMainframeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRender(CryoMainframeBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CryoMainframeBlock.FORMED) || !state.getValue(CryoMainframeBlock.FORMED)) {
            return false;
        }
        return super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(CryoMainframeBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        BlockState s = be.getBlockState();
        if (!s.hasProperty(CryoMainframeBlock.FACING)) {
            return new AABB(pos);
        }
        return computeBounds(pos, s.getValue(CryoMainframeBlock.FACING));
    }

    public static AABB computeBounds(BlockPos pos, Direction f) {
        Direction cw = f.getClockWise();
        Direction back = f.getOpposite();
        int dxA = Math.abs(cw.getStepX()) * 2;
        int dzA = Math.abs(cw.getStepZ()) * 2;
        int dxD = back.getStepX();
        int dzD = back.getStepZ();
        return new AABB(
                pos.getX() - dxA + Math.min(0, dxD) - 1.0,
                pos.getY() - 1.0,
                pos.getZ() - dzA + Math.min(0, dzD) - 1.0,
                pos.getX() + 1 + dxA + Math.max(0, dxD) + 1.0,
                pos.getY() + 3.0,
                pos.getZ() + 1 + dzA + Math.max(0, dzD) + 1.0
        );
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void render(CryoMainframeBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(CryoMainframeBlock.FORMED) || !state.getValue(CryoMainframeBlock.FORMED)) {
            return;
        }
        Direction facing = state.getValue(CryoMainframeBlock.FACING);
        float time = (level.getGameTime() % 72000L) + partialTick;
        int light = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(facing));
        light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 7), LightCoordsUtil.sky(light));
        float doors = Mth.lerp(partialTick, be.doorsPrev, be.doors);
        float spin = Mth.lerp(partialTick, be.spinPrev, be.spin);
        float foreman = Mth.lerp(partialTick, be.foremanPrev, be.foreman);
        Meshes baked = meshes();
        RenderType solid = Sprites.blocksCutout();
        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 1.0f, 0.5f) < CREW_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        // static body, frame, shelves, interior furniture boxes, atlant pedestals, crest, gauges and copper pipes
        baked.cabinet().draw(buffers, solid, p, light, 0);

        // inside: Variant A clockwork gears & glowing runes back wall + rotating central cogwheel, plinth glows, rear inspection window
        VertexConsumer vc = buffers.getBuffer(solid);
        renderBackClockworkWall(pose, buffers, solid, vc, p, baked.backGear(), light, time, spin);
        renderPlinthGlows(vc, p, time, spin);
        renderExteriorGlows(vc, p, light, time, spin);

        // vanilla blocks inside the cabinet (barrels, potted orchid, hanging lanterns)
        RenderType cutout = Sheets.cutoutBlockSheet();
        baked.furnishAmbient().draw(buffers, cutout, p, light, 0);
        baked.furnishLanterns().draw(buffers, cutout, p, LightCoordsUtil.FULL_BRIGHT, 0);

        // inserted calculators and (when close) snowman assembler crews & shelf golems
        renderCalculators(be, pose, buffers, baked, cutout, light, spin);
        if (showCrew) {
            renderSnowCrews(be, level, pose, buffers, light, time, spin, foreman);
            MainframeCrew.renderShelfGolems(be, pose, buffers, light, time, spin);
        }
        MainframeCrew.renderEmbeddedAtlants(be, pose, buffers, light, partialTick, time, spin);

        // Variant B frieze rotating rune cylinder + flanking gears, horizontal roof valve wheel & roof copper golem
        renderFriezeRuneDrumAndGears(pose, buffers, solid, baked, light, time, spin);
        renderValveWheel(pose, buffers, solid, baked.valveWheel(), light, time, spin);
        if (showCrew) {
            MainframeCrew.renderRoofGolem(be, pose, buffers, light, time, spin);
        }

        // translucent exterior side sight-glass sleeves + double glass doors hinged at the side posts
        renderSideSightGlassSleeves(buffers, p, light);
        float openAngle = smoothstep(doors) * DOOR_MAX_ANGLE;
        if (openAngle <= 0.01f) {
            baked.closedDoorsFrame().draw(buffers, solid, p, light, 0);
            baked.closedDoorsGlass().draw(buffers, Sprites.blocksTranslucent(), p, light, 0);
        } else {
            renderDoor(pose, buffers, -14f, 8f, openAngle, light);
            renderDoor(pose, buffers, 30f, 8f, -openAngle, light);
        }
        pose.popPose();
    }

    /** Calculators standing along the back of both shelves (up to 6 per shelf). */
    private static void renderCalculators(CryoMainframeBlockEntity be, PoseStack pose, MultiBufferSource buffers,
                                          Meshes baked, RenderType cutout, int light, float spin) {
        int calcs = be.clientCalcs();
        BerBuffers.Baked calcMesh = spin > 0.5f ? baked.calcOn() : baked.calcOff();
        for (int k = 0; k < Math.min(calcs, CryoMainframeBlockEntity.CALC_SLOTS); k++) {
            int shelf = k / 6, slot = k % 6;
            float shelfFloor = shelf == 0 ? SHELF_0_FLOOR : SHELF_1_FLOOR;
            pose.pushPose();
            pose.translate((-12.5f + slot * 7.2f) * PIXEL, shelfFloor * PIXEL, 22.5f * PIXEL);
            pose.scale(5.5f * PIXEL, 5.5f * PIXEL, 5.5f * PIXEL);
            calcMesh.draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }
    }

    /** Snowman crews on both shelves assembling the current item projections (foreman on shelf 0 when coprocessors boost). */
    private static void renderSnowCrews(CryoMainframeBlockEntity be, Level level, PoseStack pose, MultiBufferSource buffers,
                                        int light, float time, float spin, float foreman) {
        long seed = be.getBlockPos().asLong();
        float appear = smoothstep(spin);
        for (int shelf = 0; shelf < 2; shelf++) {
            float floor = shelf == 0 ? SHELF_0_FLOOR : SHELF_1_FLOOR;
            pose.pushPose();
            pose.translate(0f, 0f, 5f * PIXEL);
            SCRATCH_PROJ.set(0.5f, floor * PIXEL + 0.5f + Mth.sin(time * 0.1f + shelf) * 0.02f, 0.45f);
            float shelfWork = (shelf == 0 || be.clientBusy() > 1 || !be.clientDisplayItem(shelf).isEmpty()) ? spin : 0f;
            SnowCrew.render(pose, buffers, light, time, seed + shelf * 7919L, (floor + 0.14f) * PIXEL, shelfWork,
                    shelf == 0 ? foreman : 0f, SCRATCH_PROJ);
            ItemStack current = be.clientDisplayItem(shelf);
            if (!current.isEmpty() && appear > 0.005f) {
                float size = (current.getItem() instanceof BlockItem ? 0.3f : 0.26f) * appear;
                pose.pushPose();
                pose.translate(SCRATCH_PROJ.x, SCRATCH_PROJ.y, SCRATCH_PROJ.z);
                pose.mulPose(Axis.YP.rotationDegrees(time * 3f + shelf * 90f));
                pose.scale(size, size, size);
                BerBuffers.item(buffers, current, ItemDisplayContext.FIXED, LightCoordsUtil.FULL_BRIGHT, pose, level, 0);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** Variant A interior back wall: dark bronze clockwork medallion, glowing cyan runes & diamond, and slowly rotating central cogwheel. */
    private static void renderBackClockworkWall(PoseStack pose, MultiBufferSource buffers, RenderType solid, VertexConsumer vc,
                                              PoseStack.Pose p, BerBuffers.Baked backGear, int light, float time, float spin) {
        wall(vc, p, -13.95f, 3.25f, 29.95f, 28.95f, 28.96f, BRONZE, 0xFF8C7262, light);
        fitWall(vc, p, -5.0f, 3.5f, 21.0f, 28.5f, 28.92f, BACK_GEARS, WHITE, light);
        int glowTint = pulseTint(time, spin);
        fitWall(vc, p, -5.0f, 3.5f, 21.0f, 28.5f, 28.88f, BACK_GEARS_GLOW, glowTint, LightCoordsUtil.FULL_BRIGHT);

        // Slowly rotating open-spoked central brass cogwheel (z=28.44..28.80, clear of calculators z<=28.0 and glow z=28.88)
        pose.pushPose();
        pose.translate(8.0f * PIXEL, 16.0f * PIXEL, 28.62f * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(time * (spin > 0.01f ? 0.85f : 0.14f)));
        backGear.draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();
    }

    /** Full-bright glowing cyan rune and central cryo-crystal overlays on the lower plinth facade. */
    private static void renderPlinthGlows(VertexConsumer vc, PoseStack.Pose p, float time, float spin) {
        TextureAtlasSprite ps = sprite(PLINTH_RUNES_GLOW);
        int glowTint = pulseTint(time, spin);
        float u0 = ps.getU(0f), u1 = ps.getU(1f);
        quad(vc, p, 4.8f, 0.48f, -0.48f, -13.0f, 0.48f, -0.48f, -13.0f, 2.42f, -0.48f, 4.8f, 2.42f, -0.48f,
                u0, ps.getV(1f / 32f), u1, ps.getV(9f / 32f), glowTint, LightCoordsUtil.FULL_BRIGHT, 0, 0, -1);
        quad(vc, p, 29.0f, 0.48f, -0.48f, 11.2f, 0.48f, -0.48f, 11.2f, 2.42f, -0.48f, 29.0f, 2.42f, -0.48f,
                u0, ps.getV(22f / 32f), u1, ps.getV(30f / 32f), glowTint, LightCoordsUtil.FULL_BRIGHT, 0, 0, -1);
        quad(vc, p, 9.6f, 0.50f, -0.64f, 6.4f, 0.50f, -0.64f, 6.4f, 2.46f, -0.64f, 9.6f, 2.46f, -0.64f,
                ps.getU(11f / 32f), ps.getV(11f / 32f), ps.getU(21f / 32f), ps.getV(21f / 32f),
                glowTint, LightCoordsUtil.FULL_BRIGHT, 0, 0, -1);
    }

    /** Rear clockwork inspection hatch and inner frosted cryo sight-glass cores on both exterior sides. */
    private static void renderExteriorGlows(VertexConsumer vc, PoseStack.Pose p, int light, float time, float spin) {
        TextureAtlasSprite backSprite = sprite(BACK_GEARS);
        TextureAtlasSprite backGlow = sprite(BACK_GEARS_GLOW);
        int glowTint = pulseTint(time, spin);
        // Rear center inspection window (+Z face at z = 32.85f + glow at z = 32.88f, behind brass bars at z = 33.05f)
        quad(vc, p, 3.2f, 18.6f, 32.85f, 12.8f, 18.6f, 32.85f, 12.8f, 27.0f, 32.85f, 3.2f, 27.0f, 32.85f,
                backSprite.getU0(), backSprite.getV0(), backSprite.getU1(), backSprite.getV1(), WHITE, light, 0, 0, 1);
        quad(vc, p, 3.2f, 18.6f, 32.88f, 12.8f, 18.6f, 32.88f, 12.8f, 27.0f, 32.88f, 3.2f, 27.0f, 32.88f,
                backGlow.getU0(), backGlow.getV0(), backGlow.getU1(), backGlow.getV1(),
                glowTint, LightCoordsUtil.FULL_BRIGHT, 0, 0, 1);

        // Frosted inner cryo cores inside the left & right side sight-glass tube housings
        TextureAtlasSprite iceSprite = sprite(ICE);
        int iceTint = spin > 0.01f ? 0xFFE8FFFF : 0xFFB8E8F4;
        int iceLight = spin > 0.01f ? LightCoordsUtil.FULL_BRIGHT : light;
        box(vc, p, -17.00f, 18.97f, 27.5f, -16.65f, 26.03f, 28.5f, iceSprite, iceTint, iceLight);
        box(vc, p, 32.65f, 18.97f, 27.5f, 33.00f, 26.03f, 28.5f, iceSprite, iceTint, iceLight);
    }

    /** Translucent frosted glass sleeves enclosing the left & right exterior cryo sight-glass columns. */
    private static void renderSideSightGlassSleeves(MultiBufferSource buffers, PoseStack.Pose p, int light) {
        VertexConsumer glass = buffers.getBuffer(Sprites.blocksTranslucent());
        TextureAtlasSprite glassSprite = sprite(GLASS);
        box(glass, p, -17.10f, 18.97f, 27.3f, -16.65f, 26.03f, 28.7f, glassSprite, DOOR_GLASS_TINT, light);
        box(glass, p, 32.65f, 18.97f, 27.3f, 33.10f, 26.03f, 28.7f, glassSprite, DOOR_GLASS_TINT, light);
    }

    /** Top frieze rotating brass rune cylinder flanked by interlocking brass cogwheels (active when spin &gt; 0.01f). */
    private static void renderFriezeRuneDrumAndGears(PoseStack pose, MultiBufferSource buffers, RenderType solid, Meshes baked,
                                                     int light, float time, float spin) {
        float drumAngle = spin > 0.01f ? time * 1.8f : 0f;
        pose.pushPose();
        pose.translate(0f, 35.6f * PIXEL, -2.2f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(drumAngle));
        baked.runeDrum().draw(buffers, solid, pose.last(), light, 0);
        baked.runeDrumGlow().draw(buffers, solid, pose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
        pose.popPose();

        float gearAngle = spin > 0.01f ? time * 2.4f : 0f;
        for (int side = 0; side < 2; side++) {
            float gx = side == 0 ? -3.4f : 19.4f;
            float dir = side == 0 ? 1f : -1f;
            pose.pushPose();
            pose.translate(gx * PIXEL, 35.6f * PIXEL, -2.0f * PIXEL);
            pose.mulPose(Axis.ZP.rotationDegrees(gearAngle * dir));
            baked.friezeGear().draw(buffers, solid, pose.last(), light, 0);
            pose.popPose();
        }
    }

    /** Horizontal red roof valve wheel on the brass roof stem (turned by the roof copper golem). */
    private static void renderValveWheel(PoseStack pose, MultiBufferSource buffers, RenderType solid, BerBuffers.Baked valveWheel,
                                         int light, float time, float spin) {
        pose.pushPose();
        pose.translate(24.5f * PIXEL, 40.6f * PIXEL, -0.3f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.mulPose(Axis.ZP.rotationDegrees(time * (spin > 0.01f ? 2.5f : 0.3f)));
        valveWheel.draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();
    }

    private static int pulseTint(float time, float spin) {
        float pulse = spin > 0.01f ? 0.85f + 0.15f * Mth.sin(time * 0.22f) : 0.65f + 0.12f * Mth.sin(time * 0.06f);
        int c = (int) (255f * pulse);
        return 0xFF000000 | (c << 16) | (c << 8) | c;
    }

    /** Door leaf hinged at {@code x = hinge} with free edge at {@code x = edge}, rotated by {@code angle} degrees. */
    private static void renderDoor(PoseStack pose, MultiBufferSource buffers, float hinge, float edge, float angle, int light) {
        float w = edge - hinge;
        pose.pushPose();
        pose.translate(hinge * PIXEL, 0f, PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutout());
        PoseStack.Pose p = pose.last();
        float x0 = Math.min(0, w), x1 = Math.max(0, w);
        // door leaf brass frame and horizontal muntin
        box(vc, p, x0, 3, -0.6f, x1, 4.4f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0, 26.6f, -0.6f, x1, 28, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0, 4.4f, -0.6f, x0 + 1.4f, 26.6f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x1 - 1.4f, 4.4f, -0.6f, x1, 26.6f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0 + 1.4f, 15f, -0.4f, x1 - 1.4f, 16f, 0.4f, BRASS, WHITE, light);
        // handle at the free edge
        float hx = w > 0 ? x1 - 3.2f : x0 + 2.2f;
        box(vc, p, hx, 13f, -1.6f, hx + 1f, 18f, -0.6f, BRASS, DOOR_HANDLE_TINT, light);
        // translucent glass panes
        VertexConsumer glass = buffers.getBuffer(Sprites.blocksTranslucent());
        PoseStack.Pose gp = pose.last();
        wall(glass, gp, x0 + 1.4f, 4.4f, x1 - 1.4f, 15f, 0f, GLASS, DOOR_GLASS_TINT, light);
        wall(glass, gp, x0 + 1.4f, 16f, x1 - 1.4f, 26.6f, 0f, GLASS, DOOR_GLASS_TINT, light);
        pose.popPose();
    }
}
