package com.golemlogix.client;

import com.golemlogix.blockentity.CryoMainframeBlockEntity;
import com.golemlogix.blocks.CryoMainframeBlock;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.system.MainframeStructure;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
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
import static com.golemlogix.client.render.PixelMesh.sprite;
import static com.golemlogix.client.render.PixelMesh.wall;

/**
 * The whole assembled Cryo-Mainframe: a weathered copper and walnut 3 x 2 x 2 cabinet in an aged-brass frame
 * with snow caps, hanging icicles, and a carved glowing rune plinth; behind double glass doors a clockwork brass
 * gear &amp; rune back wall and two shelves of calculators on which snowman crews assemble items; on top a frieze
 * with a rotating rune drum, flanking brass gears, two analog pressure gauges, and a red roof valve wheel.
 * Atlants hold the cabinet at the sides (they are real blocks). While someone has the cabinet window open, the doors swing outwards.
 * <p>
 * Static cabinet geometry lives in {@link MainframeCabinetMesh}; embedded atlants and copper golems live in
 * {@link MainframeCrew}. Coordinates are pixels in the owner's north-facing frame: X -16..32, Y 0..32, Z 0..32 (front = Z 0).
 */
public class CryoMainframeRenderer implements BlockEntityRenderer<CryoMainframeBlockEntity> {
    static final ResourceLocation BRONZE = modBlock("sat_bronze"), BRASS = modBlock("sat_brass"), DARK = modBlock("sat_dark"),
            WEATH_COPPER = modBlock("mainframe_copper"), WALNUT = modBlock("mainframe_walnut"),
            PLINTH_RUNES = modBlock("mainframe_plinth_runes"), PLINTH_RUNES_GLOW = modBlock("mainframe_plinth_runes_glow"),
            RUNE_DRUM = modBlock("mainframe_rune_drum"), RUNE_DRUM_GLOW = modBlock("mainframe_rune_drum_glow"),
            BACK_GEARS = modBlock("mainframe_back_gears"), BACK_GEARS_GLOW = modBlock("mainframe_back_gears_glow"),
            GLASS = modBlock("sat_glass"), ICE = modBlock("sat_ice"),
            GAUGE = modBlock("monitor_gauge"), FLOOR = modBlock("mainframe_floor");

    static final float SHELF_0_FLOOR = 3.2f, SHELF_1_FLOOR = 16.2f;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DOOR_GLASS_TINT = 0xB0DDF6FF;
    private static final int DOOR_HANDLE_TINT = 0xFFFFE6A0;
    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;
    private static final Vector3f SCRATCH_PROJ = new Vector3f();

    private record Meshes(int atlasEpoch, Baked cabinet, Baked valveWheel,
                          Baked runeDrum, Baked runeDrumGlow, Baked friezeGear, Baked backGear,
                          Baked calcIdle, Baked calcActive,
                          Baked closedDoorsFrame, Baked closedDoorsGlass) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            BlockState calc = ModBlocks.CRYO_CALCULATOR.get().defaultBlockState();
            meshes = new Meshes(epoch,
                    Baked.bake(MainframeCabinetMesh::bakeCabinet),
                    Baked.bake(MainframeCabinetMesh::bakeValveWheel),
                    Baked.bake(MainframeCabinetMesh::bakeRuneDrum),
                    Baked.bake(MainframeCabinetMesh::bakeRuneDrumGlow),
                    Baked.bake(MainframeCabinetMesh::bakeFriezeGear),
                    Baked.bake(MainframeCabinetMesh::bakeBackGear),
                    Baked.bake((vc, p) -> Baked.drawBlock(p.last(), vc, calc.setValue(GolemProperties.ACTIVE, false))),
                    Baked.bake((vc, p) -> Baked.drawBlock(p.last(), vc, calc.setValue(GolemProperties.ACTIVE, true))),
                    Baked.bake(CryoMainframeRenderer::bakeClosedDoorsFrame),
                    Baked.bake(CryoMainframeRenderer::bakeClosedDoorsGlass));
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

    public CryoMainframeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRender(CryoMainframeBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CryoMainframeBlock.FORMED) || !state.getValue(CryoMainframeBlock.FORMED)) {
            return false;
        }
        return BlockEntityRenderer.super.shouldRender(be, cameraPos);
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
        int light = LevelRenderer.getLightColor(level, be.getBlockPos().relative(facing));
        light = LightTexture.pack(Math.max(LightTexture.block(light), 7), LightTexture.sky(light));
        float doors = Mth.lerp(partialTick, be.doorsPrev, be.doors);
        float spin = Mth.lerp(partialTick, be.spinPrev, be.spin);
        float foreman = Mth.lerp(partialTick, be.foremanPrev, be.foreman);
        Meshes baked = meshes();
        RenderType solid = Sprites.blocksCutoutNoCull();
        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 1.0f, 0.5f) < CREW_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        // static hull, frame, shelves, interior furniture, atlant pedestals, crest, gauges and rear pipes
        baked.cabinet().draw(buffers, solid, p, light, 0);

        // inside: Variant A clockwork gears & glowing runes back wall + rotating central cogwheel, plinth glows, rear inspection window
        VertexConsumer vc = buffers.getBuffer(solid);
        renderBackClockworkWall(pose, buffers, solid, vc, p, baked.backGear(), light, time, spin);
        renderPlinthGlows(vc, p, time, spin);
        renderExteriorGlows(vc, p, light, time, spin);
        MainframeCabinetMesh.furnishBlocks(pose, buffers, light);

        renderInstalledCalculators(be, pose, buffers, light, spin, baked);
        if (showCrew) {
            renderShelfSnowCrews(be, level, pose, buffers, light, time, spin, foreman);
            MainframeCrew.renderShelfGolems(be, pose, buffers, light, time, spin);
        }
        MainframeCrew.renderEmbeddedAtlants(be, pose, buffers, light, partialTick, time, spin);

        // Variant B frieze rotating rune cylinder + flanking gears, horizontal roof valve wheel & roof copper golem
        renderFriezeRuneDrumAndGears(pose, buffers, solid, baked, light, time, spin);
        renderValveWheel(pose, buffers, solid, baked.valveWheel(), light, time, spin);
        if (showCrew) {
            MainframeCrew.renderRoofGolem(be, pose, buffers, light, time, spin);
        }

        // translucent exterior side sight-glass sleeves + double glass doors hinged at the outer posts
        renderSideSightGlassSleeves(buffers, p, light);
        float open = PixelMesh.smoothstep(doors) * 95f;
        if (open <= 0.01f) {
            baked.closedDoorsFrame().draw(buffers, solid, p, light, 0);
            baked.closedDoorsGlass().draw(buffers, Sprites.blocksTranslucent(), p, light, 0);
        } else {
            renderDoor(pose, buffers, -14f, 8f, open, light);
            renderDoor(pose, buffers, 30f, 8f, -open, light);
        }
        pose.popPose();
    }

    /** Installed calculators arranged along the back of both interior shelves. */
    private static void renderInstalledCalculators(CryoMainframeBlockEntity be, PoseStack pose, MultiBufferSource buffers,
                                                   int light, float spin, Meshes baked) {
        int calcs = be.clientCalcs();
        if (calcs <= 0) {
            return;
        }
        Baked calcMesh = spin > 0.5f ? baked.calcActive() : baked.calcIdle();
        RenderType cutout = RenderType.cutout();
        for (int k = 0; k < Math.min(calcs, CryoMainframeBlockEntity.CALC_SLOTS); k++) {
            int shelf = k / 6, slot = k % 6;
            pose.pushPose();
            pose.translate((-12.5f + slot * 7.2f) * PIXEL, (shelf == 0 ? SHELF_0_FLOOR : SHELF_1_FLOOR) * PIXEL, 22.5f * PIXEL);
            pose.scale(5.5f * PIXEL, 5.5f * PIXEL, 5.5f * PIXEL);
            calcMesh.draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }
    }

    /** Snowman assembler crews and floating item projections on both interior shelves. */
    private static void renderShelfSnowCrews(CryoMainframeBlockEntity be, Level level, PoseStack pose, MultiBufferSource buffers,
                                             int light, float time, float spin, float foreman) {
        long seed = be.getBlockPos().asLong();
        float appear = PixelMesh.smoothstep(spin);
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
                Minecraft.getInstance().getItemRenderer().renderStatic(current, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** Variant A interior back wall: dark bronze clockwork medallion, glowing cyan runes & diamond, and slowly rotating central cogwheel. */
    private static void renderBackClockworkWall(PoseStack pose, MultiBufferSource buffers, RenderType solid, VertexConsumer vc,
                                              PoseStack.Pose p, Baked backGear, int light, float time, float spin) {
        wall(vc, p, -13.95f, 3.25f, 29.95f, 28.95f, 28.96f, BRONZE, 0xFF8C7262, light);
        fitWall(vc, p, -5.0f, 3.5f, 21.0f, 28.5f, 28.92f, BACK_GEARS, WHITE, light);
        int glowTint = pulseTint(time, spin);
        fitWall(vc, p, -5.0f, 3.5f, 21.0f, 28.5f, 28.88f, BACK_GEARS_GLOW, glowTint, LightTexture.FULL_BRIGHT);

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
                u0, ps.getV(1f / 32f), u1, ps.getV(9f / 32f), glowTint, LightTexture.FULL_BRIGHT, 0, 0, -1);
        quad(vc, p, 29.0f, 0.48f, -0.48f, 11.2f, 0.48f, -0.48f, 11.2f, 2.42f, -0.48f, 29.0f, 2.42f, -0.48f,
                u0, ps.getV(22f / 32f), u1, ps.getV(30f / 32f), glowTint, LightTexture.FULL_BRIGHT, 0, 0, -1);
        quad(vc, p, 9.6f, 0.50f, -0.64f, 6.4f, 0.50f, -0.64f, 6.4f, 2.46f, -0.64f, 9.6f, 2.46f, -0.64f,
                ps.getU(11f / 32f), ps.getV(11f / 32f), ps.getU(21f / 32f), ps.getV(21f / 32f),
                glowTint, LightTexture.FULL_BRIGHT, 0, 0, -1);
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
                glowTint, LightTexture.FULL_BRIGHT, 0, 0, 1);

        // Frosted inner cryo cores inside the left & right side sight-glass tube housings
        TextureAtlasSprite iceSprite = sprite(ICE);
        int iceTint = spin > 0.01f ? 0xFFE8FFFF : 0xFFB8E8F4;
        int iceLight = spin > 0.01f ? LightTexture.FULL_BRIGHT : light;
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
        baked.runeDrumGlow().draw(buffers, solid, pose.last(), LightTexture.FULL_BRIGHT, 0);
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
    private static void renderValveWheel(PoseStack pose, MultiBufferSource buffers, RenderType solid, Baked valveWheel,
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

    /** Door leaf hinged at {@code x = hinge} reaching {@code x = edge}, opened outward by {@code angle} degrees. */
    private static void renderDoor(PoseStack pose, MultiBufferSource buffers, float hinge, float edge, float angle, int light) {
        float w = edge - hinge;
        pose.pushPose();
        pose.translate(hinge * PIXEL, 0f, PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutoutNoCull());
        PoseStack.Pose p = pose.last();
        float x0 = Math.min(0, w), x1 = Math.max(0, w);
        // brass door frame and crossbar
        box(vc, p, x0, 3, -0.6f, x1, 4.4f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0, 26.6f, -0.6f, x1, 28, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0, 4.4f, -0.6f, x0 + 1.4f, 26.6f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x1 - 1.4f, 4.4f, -0.6f, x1, 26.6f, 0.6f, BRASS, WHITE, light);
        box(vc, p, x0 + 1.4f, 15f, -0.4f, x1 - 1.4f, 16f, 0.4f, BRASS, WHITE, light);
        // handle at the free edge
        float hx = w > 0 ? x1 - 3.2f : x0 + 2.2f;
        box(vc, p, hx, 13f, -1.6f, hx + 1f, 18f, -0.6f, BRASS, DOOR_HANDLE_TINT, light);
        // upper and lower glass panes
        VertexConsumer glass = buffers.getBuffer(Sprites.blocksTranslucent());
        PoseStack.Pose gp = pose.last();
        wall(glass, gp, x0 + 1.4f, 4.4f, x1 - 1.4f, 15f, 0f, GLASS, DOOR_GLASS_TINT, light);
        wall(glass, gp, x0 + 1.4f, 16f, x1 - 1.4f, 26.6f, 0f, GLASS, DOOR_GLASS_TINT, light);
        pose.popPose();
    }
}
