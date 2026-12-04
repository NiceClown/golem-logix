package com.golemlogix.client;

import com.golemlogix.client.render.BlockQuads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import static com.golemlogix.client.CryoMainframeRenderer.BRASS;
import static com.golemlogix.client.CryoMainframeRenderer.BRONZE;
import static com.golemlogix.client.CryoMainframeRenderer.DARK;
import static com.golemlogix.client.CryoMainframeRenderer.FLOOR;
import static com.golemlogix.client.CryoMainframeRenderer.GAUGE;
import static com.golemlogix.client.CryoMainframeRenderer.PLINTH_RUNES;
import static com.golemlogix.client.CryoMainframeRenderer.RUNE_DRUM;
import static com.golemlogix.client.CryoMainframeRenderer.SHELF_0_FLOOR;
import static com.golemlogix.client.CryoMainframeRenderer.SHELF_1_FLOOR;
import static com.golemlogix.client.CryoMainframeRenderer.WALNUT;
import static com.golemlogix.client.CryoMainframeRenderer.WEATH_COPPER;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mbox;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Static geometry baking and interior vanilla block props for {@link CryoMainframeRenderer}: weathered copper/walnut
 * cabinet hull, brass frame, rune plinth, snow caps and icicles, shelf floors, workshop furniture, atlant pedestal
 * housings, top frieze gauges, roof valve pedestal/pipes, and animated drum/gear meshes.
 */
final class MainframeCabinetMesh {
    private static final Identifier COPPER = mcBlock("copper_block");
    private static final Identifier FROST_PIPE = modBlock("resonator_pipe");
    private static final Identifier ICE = modBlock("sat_ice");
    private static final Identifier SPRUCE = mcBlock("spruce_planks");
    private static final Identifier STRIPPED = mcBlock("stripped_spruce_log");
    private static final Identifier WOOL = mcBlock("white_wool");
    private static final Identifier BLANKET = mcBlock("light_blue_wool");
    private static final Identifier RED = mcBlock("red_wool");
    private static final Identifier BLUE = mcBlock("blue_wool");
    private static final Identifier PAPER = mcBlock("white_concrete");
    private static final Identifier SNOW = mcBlock("snow");
    private static final Identifier BLUE_ICE = mcBlock("blue_ice");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int FRAME_TINT = 0xFFE4D4BA;
    private static final int GARLAND_CORD_TINT = 0xFFB8B0A0;
    private static final int GEAR_TINT = 0xFFFFE6A0;
    private static final int VALVE_RED = 0xFFC8432F;
    private static final int VALVE_HUB = 0xFFFFE6A0;
    private static final float VALVE_RADIUS = 2.1f;
    private static final float DRUM_RADIUS = 1.95f;
    private static final float DRUM_STAVE_H = 0.82f;

    private static final float[] SHELF_FLOORS = {SHELF_0_FLOOR, SHELF_1_FLOOR};
    private static final float[][] SNOWBALL_OFFSETS = {{24.4f, 4.4f}, {26.3f, 4.6f}, {27.6f, 6.2f}, {25, 6.4f}, {26.6f, 5.2f}};
    private static final float[] WRENCH_Z = {8f, 12f};
    private static final float[] GARLAND_CEILINGS = {15f, 27.6f};
    private static final Identifier[] GARLAND_FLAGS = {RED, BLANKET, WOOL, BLUE};

    private MainframeCabinetMesh() {
    }

    /** Bakes all static cutout cabinet geometry into a single replayable mesh (light is overridden at draw time). */
    static void bakeCabinet(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int light = 0;
        bakeHullAndFrame(vc, p, light);
        bakeShelves(vc, p, light);
        bakeFurniture(vc, p, light);
        bakeAtlantPedestals(vc, pose, light);
        bakeExteriorSidesAndBack(vc, p, light);
        bakeCrestAndPipes(vc, p, light);
    }

    /** Bakes the 12-segment red valve wheel centred at the origin in the XY plane. */
    static void bakeValveWheel(VertexConsumer vc, PoseStack pose) {
        pose.pushPose();
        for (int k = 0; k < 12; k++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(k * 30f));
            box(vc, pose.last(), -0.62f, VALVE_RADIUS - 0.35f, -0.35f, 0.62f, VALVE_RADIUS + 0.35f, 0.35f, BRASS, VALVE_RED, 0);
            pose.popPose();
        }
        for (int k = 0; k < 4; k++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(k * 90f + 45f));
            box(vc, pose.last(), -0.24f, 0f, -0.24f, 0.24f, VALVE_RADIUS - 0.3f, 0.24f, BRASS, VALVE_RED, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -0.65f, -0.65f, -0.55f, 0.65f, 0.65f, 0.45f, BRASS, VALVE_HUB, 0);
        pose.popPose();
    }

    /** Bakes the 8-sided rotating rune cylinder spanning x=0..16 around the X axis. */
    static void bakeRuneDrum(VertexConsumer vc, PoseStack pose) {
        bakeRuneDrumStaves(vc, pose, RUNE_DRUM, false);
    }

    /** Bakes only the glowing rune overlay quads of the rotating rune cylinder. */
    static void bakeRuneDrumGlow(VertexConsumer vc, PoseStack pose) {
        bakeRuneDrumStaves(vc, pose, CryoMainframeRenderer.RUNE_DRUM_GLOW, true);
    }

    private static void bakeRuneDrumStaves(VertexConsumer vc, PoseStack pose, Identifier tex, boolean glowOnly) {
        TextureAtlasSprite s = sprite(tex);
        if (!glowOnly) {
            box(vc, pose.last(), 0.0f, -1.55f, -1.55f, 16.0f, 1.55f, 1.55f, DARK, WHITE, 0);
            for (float rx : new float[]{0.0f, 7.82f, 15.7f}) {
                float rw = rx == 7.82f ? 0.36f : 0.3f;
                for (int f = 0; f < 8; f++) {
                    pose.pushPose();
                    pose.mulPose(Axis.XP.rotationDegrees(f * 45f));
                    box(vc, pose.last(), rx, -DRUM_STAVE_H - 0.08f, -DRUM_RADIUS - 0.14f,
                            rx + rw, DRUM_STAVE_H + 0.08f, -DRUM_RADIUS + 0.08f, BRASS, GEAR_TINT, 0);
                    pose.popPose();
                }
            }
        }
        float zFace = glowOnly ? -DRUM_RADIUS - 0.03f : -DRUM_RADIUS;
        for (int f = 0; f < 8; f++) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(f * 45f));
            PoseStack.Pose p = pose.last();
            int rowL = f % 4;
            int rowR = (f + 2) % 4;
            float v0L = s.getV(rowL / 4f), v1L = s.getV((rowL + 1) / 4f);
            float v0R = s.getV(rowR / 4f), v1R = s.getV((rowR + 1) / 4f);
            float u0 = s.getU(0f), u1 = s.getU(1f);
            quad(vc, p, 7.8f, -DRUM_STAVE_H, zFace, 0.32f, -DRUM_STAVE_H, zFace,
                    0.32f, DRUM_STAVE_H, zFace, 7.8f, DRUM_STAVE_H, zFace, u0, v0L, u1, v1L, WHITE, 0, 0, 0, -1);
            quad(vc, p, 15.68f, -DRUM_STAVE_H, zFace, 8.2f, -DRUM_STAVE_H, zFace,
                    8.2f, DRUM_STAVE_H, zFace, 15.68f, DRUM_STAVE_H, zFace, u0, v0R, u1, v1R, WHITE, 0, 0, 0, -1);
            pose.popPose();
        }
    }

    /** Bakes an 8-tooth brass frieze gear centred at the origin in the XY plane. */
    static void bakeFriezeGear(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -1.35f, -1.35f, -0.25f, 1.35f, 1.35f, 0.25f, BRASS, GEAR_TINT, 0);
        for (int t = 0; t < 8; t++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(t * 45f));
            box(vc, pose.last(), -0.35f, 1.35f, -0.22f, 0.35f, 1.92f, 0.22f, BRASS, GEAR_TINT, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -0.55f, -0.55f, -0.45f, 0.55f, 0.55f, 0.45f, DARK, WHITE, 0);
    }

    /** Bakes an open-spoked 12-tooth brass cogwheel for the interior clockwork back wall (hollow center shows the cryo diamond). */
    static void bakeBackGear(VertexConsumer vc, PoseStack pose) {
        for (int k = 0; k < 8; k++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(k * 45f));
            box(vc, pose.last(), -2.1f, 4.6f, -0.18f, 2.1f, 6.0f, 0.18f, BRASS, GEAR_TINT, 0);
            pose.popPose();
        }
        for (int t = 0; t < 12; t++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(t * 30f));
            box(vc, pose.last(), -0.65f, 6.0f, -0.16f, 0.65f, 7.15f, 0.16f, BRASS, GEAR_TINT, 0);
            pose.popPose();
        }
        for (int s = 0; s < 4; s++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(s * 90f + 45f));
            box(vc, pose.last(), -0.35f, 2.4f, -0.12f, 0.35f, 4.58f, 0.12f, BRASS, FRAME_TINT, 0);
            pose.popPose();
        }
    }

    /** Bakes ambient vanilla block props inside the cabinet (barrels and potted orchid). */
    static void bakeFurnishAmbient(VertexConsumer vc, PoseStack pose) {
        BlockState barrel = Blocks.BARREL.defaultBlockState();
        bakeScaledBlock(vc, pose, barrel, 26.5f, SHELF_0_FLOOR, 14.5f, 0.3f, 15f);
        bakeScaledBlock(vc, pose, barrel, 26.5f, 8f, 14.5f, 0.3f, -20f);
        bakeScaledBlock(vc, pose, Blocks.POTTED_BLUE_ORCHID.defaultBlockState(), 27.8f, 10.6f, 11.5f, 0.45f, 0f);
        bakeScaledBlock(vc, pose, barrel, 21.8f, SHELF_1_FLOOR, 4.2f, 0.28f, 40f);
    }

    /** Bakes the four full-bright hanging lanterns inside the cabinet. */
    static void bakeFurnishLanterns(VertexConsumer vc, PoseStack pose) {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        float lanternDrop = 0.35f * 16f;
        bakeScaledBlock(vc, pose, lantern, 0f, 15f - lanternDrop, 11f, 0.35f, 0f);
        bakeScaledBlock(vc, pose, lantern, 19f, 15f - lanternDrop, 11f, 0.35f, 0f);
        bakeScaledBlock(vc, pose, lantern, 0f, 28.9f - lanternDrop, 11f, 0.35f, 0f);
        bakeScaledBlock(vc, pose, lantern, 19f, 28.9f - lanternDrop, 11f, 0.35f, 0f);
    }

    private static void bakeScaledBlock(VertexConsumer vc, PoseStack pose, BlockState state,
                                        float x, float y, float z, float scale, float yaw) {
        pose.pushPose();
        pose.translate(x * PIXEL, y * PIXEL, z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(scale, scale, scale);
        pose.translate(-0.5f, 0f, -0.5f);
        BlockQuads.draw(pose.last(), vc, state, 0, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static void bakeHullAndFrame(VertexConsumer vc, PoseStack.Pose p, int light) {
        // Strictly disjoint core hull: plinth (y=0..2), left (-16..-14), right (30..32), back (-14..30), roof (y=30..32)
        box(vc, p, -16, 0, 0, 32, 2, 32, DARK, WHITE, light);
        box(vc, p, -14, 2, 29, 30, 30, 32, WALNUT, WHITE, light);
        box(vc, p, -16, 2, 2, -14, 30, 32, WEATH_COPPER, WHITE, light);
        box(vc, p, 30, 2, 2, 32, 30, 32, WEATH_COPPER, WHITE, light);
        box(vc, p, -16, 30, 0, 32, 32, 32, WEATH_COPPER, WHITE, light);
        box(vc, p, -16, 2, 0, -14, 3, 2, WEATH_COPPER, WHITE, light);
        box(vc, p, 30, 2, 0, 32, 3, 2, WEATH_COPPER, WHITE, light);

        // Aged-brass outer front frame (strictly disjoint from plinth facade below y=3)
        box(vc, p, -16, 3, -0.5f, -14, 30, 2, BRASS, FRAME_TINT, light);
        box(vc, p, 30, 3, -0.5f, 32, 30, 2, BRASS, FRAME_TINT, light);
        box(vc, p, -14, 28, -0.5f, 30, 30, 2, BRASS, FRAME_TINT, light);

        // Lower carved-rune plinth facade (y=0..3, z=-0.78..0, strictly disjoint from core y=0..2 & door sill y=2.46..3)
        box(vc, p, -16, 0.02f, -0.65f, -14.02f, 2.98f, -0.02f, WEATH_COPPER, WHITE, light);
        box(vc, p, 30.02f, 0.02f, -0.65f, 32, 2.98f, -0.02f, WEATH_COPPER, WHITE, light);
        box(vc, p, -14.0f, 0.02f, -0.62f, 30.0f, 0.44f, -0.02f, BRASS, FRAME_TINT, light);
        box(vc, p, -14.0f, 2.02f, 0.0f, 30.0f, 2.46f, 2.0f, DARK, WHITE, light);
        box(vc, p, -14.0f, 2.46f, -0.55f, 5.4f, 3.0f, 2.0f, BRASS, FRAME_TINT, light);
        box(vc, p, 10.6f, 2.46f, -0.55f, 30.0f, 3.0f, 2.0f, BRASS, FRAME_TINT, light);
        box(vc, p, -14.0f, 0.44f, -0.42f, 5.4f, 2.46f, -0.02f, DARK, WHITE, light);
        box(vc, p, 10.6f, 0.44f, -0.42f, 30.0f, 2.46f, -0.02f, DARK, WHITE, light);

        // Central raised brass bezel & cryo crystal pocket (x=5.4..10.6, y=0.44..3.0)
        box(vc, p, 5.4f, 2.52f, -0.78f, 10.6f, 3.0f, 2.0f, BRASS, FRAME_TINT, light);
        box(vc, p, 5.4f, 0.44f, -0.78f, 6.2f, 2.52f, -0.02f, BRASS, FRAME_TINT, light);
        box(vc, p, 9.8f, 0.44f, -0.78f, 10.6f, 2.52f, -0.02f, BRASS, FRAME_TINT, light);
        box(vc, p, 6.2f, 0.44f, -0.58f, 9.8f, 2.52f, -0.02f, DARK, WHITE, light);

        TextureAtlasSprite ps = sprite(PLINTH_RUNES);
        float u0 = ps.getU(0f), u1 = ps.getU(1f);
        quad(vc, p, 4.8f, 0.48f, -0.45f, -13.0f, 0.48f, -0.45f, -13.0f, 2.42f, -0.45f, 4.8f, 2.42f, -0.45f,
                u0, ps.getV(1f / 32f), u1, ps.getV(9f / 32f), WHITE, light, 0, 0, -1);
        quad(vc, p, 29.0f, 0.48f, -0.45f, 11.2f, 0.48f, -0.45f, 11.2f, 2.42f, -0.45f, 29.0f, 2.42f, -0.45f,
                u0, ps.getV(22f / 32f), u1, ps.getV(30f / 32f), WHITE, light, 0, 0, -1);
        quad(vc, p, 9.6f, 0.50f, -0.61f, 6.4f, 0.50f, -0.61f, 6.4f, 2.46f, -0.61f, 9.6f, 2.46f, -0.61f,
                ps.getU(11f / 32f), ps.getV(11f / 32f), ps.getU(21f / 32f), ps.getV(21f / 32f),
                WHITE, light, 0, 0, -1);
    }

    private static void bakeShelves(VertexConsumer vc, PoseStack.Pose p, int light) {
        box(vc, p, -13.95f, 15, 3, 29.95f, 16, 28.95f, BRASS, WHITE, light);
        box(vc, p, -13.95f, 3, 3, 29.95f, SHELF_0_FLOOR, 28.95f, WALNUT, WHITE, light);
        box(vc, p, -13.95f, 16, 3, 29.95f, SHELF_1_FLOOR, 28.95f, WALNUT, WHITE, light);
        shelfFloor(vc, p, SHELF_0_FLOOR + 0.12f, light);
        shelfFloor(vc, p, SHELF_1_FLOOR + 0.12f, light);
    }

    /** Floor picture of a shelf over its whole top (x -13.95..29.95, z 3..28.95 pixels): 44 x 26 units of the 48 x 32 texture. */
    private static void shelfFloor(VertexConsumer vc, PoseStack.Pose p, float y, int light) {
        TextureAtlasSprite s = sprite(FLOOR);
        quad(vc, p, -13.95f, y, 28.95f, 29.95f, y, 28.95f, 29.95f, y, 3, -13.95f, y, 3,
                s.getU(0f), s.getV(0f), s.getU(44f / 48f), s.getV(26f / 32f), WHITE, light, 0, 1, 0);
    }

    /** Static workshop props inside the cabinet: snowdrifts, snowball crate, bookshelf, notice board, cot, ice painting, hooks, garlands. */
    private static void bakeFurniture(VertexConsumer vc, PoseStack.Pose p, int light) {
        for (float base : SHELF_FLOORS) {
            float floor = base + 0.14f;
            box(vc, p, -13.9f, floor, 3.05f, -10.5f, floor + 0.8f, 5.5f, SNOW, WHITE, light);
            box(vc, p, -13, floor + 0.8f, 3.05f, -11.5f, floor + 1.4f, 4.5f, SNOW, WHITE, light);
        }
        // downstairs: snowball crate
        box(vc, p, 23.5f, SHELF_0_FLOOR + 0.14f, 3.5f, 29.5f, 6, 8.5f, STRIPPED, WHITE, light);
        box(vc, p, 24, 6, 4, 29, 6.3f, 8, SNOW, WHITE, light);
        for (float[] b : SNOWBALL_OFFSETS) {
            box(vc, p, b[0], 6.3f, b[1], b[0] + 1.3f, 7.5f, b[1] + 1.3f, SNOW, WHITE, light);
        }
        // right wall shelf with books
        box(vc, p, 26, 10, 9, 29.95f, 10.6f, 20, SPRUCE, WHITE, light);
        box(vc, p, 29, 8.5f, 10, 29.95f, 10, 10.8f, STRIPPED, WHITE, light);
        box(vc, p, 29, 8.5f, 18, 29.95f, 10, 18.8f, STRIPPED, WHITE, light);
        box(vc, p, 27, 10.6f, 15, 29.5f, 13.4f, 15.8f, RED, WHITE, light);
        box(vc, p, 27, 10.6f, 15.8f, 29.5f, 13, 16.6f, BLUE, WHITE, light);
        box(vc, p, 27, 10.6f, 16.6f, 29.5f, 12.4f, 17.3f, BRASS, WHITE, light);
        // left wall notice board with papers and red pin
        box(vc, p, -13.95f, 6, 7, -13.4f, 12, 15, SPRUCE, WHITE, light);
        box(vc, p, -13.4f, 6.8f, 8, -13.2f, 9.8f, 10.5f, PAPER, WHITE, light);
        box(vc, p, -13.4f, 8.2f, 11, -13.2f, 11.2f, 13.5f, PAPER, WHITE, light);
        box(vc, p, -13.4f, 7, 12, -13.1f, 7.8f, 14, PAPER, WHITE, light);
        box(vc, p, -13.2f, 9.2f, 9, -12.8f, 9.6f, 9.4f, RED, WHITE, light);
        // upstairs: cot, pillow, blanket and framed ice picture
        box(vc, p, 23.5f, SHELF_1_FLOOR + 0.14f, 4, 29.5f, 17.6f, 13.5f, STRIPPED, WHITE, light);
        box(vc, p, 24, 17.6f, 4.5f, 29, 18.6f, 13.4f, WOOL, WHITE, light);
        box(vc, p, 24.5f, 18.6f, 4.8f, 28.5f, 19.4f, 6.8f, WOOL, WHITE, light);
        box(vc, p, 23.8f, 18.91f, 7.5f, 29.2f, 19.2f, 13.45f, BLANKET, WHITE, light);
        box(vc, p, 23.5f, SHELF_1_FLOOR + 0.14f, 13.5f, 29.5f, 20.5f, 14.2f, STRIPPED, WHITE, light);
        box(vc, p, 29.4f, 21, 5.5f, 29.95f, 25.5f, 12, STRIPPED, WHITE, light);
        box(vc, p, 29.2f, 21.6f, 6.1f, 29.4f, 24.9f, 11.4f, BLUE_ICE, WHITE, light);
        // upstairs left wall wrench rail and two copper wrenches
        box(vc, p, -13.95f, 24, 6, -13.4f, 24.6f, 15, BRASS, WHITE, light);
        for (float z : WRENCH_Z) {
            box(vc, p, -13.38f, 21f, z, -12.95f, 23.98f, z + 0.7f, COPPER, WHITE, light);
            box(vc, p, -13.38f, 20f, z - 0.4f, -12.95f, 21f, z + 1.1f, COPPER, WHITE, light);
        }
        // sagging flag garlands behind the glass on both shelves (upstairs hangs lower to clear the top door frame)
        for (float ceiling : GARLAND_CEILINGS) {
            for (int k = 0; k < 13; k++) {
                float x = -12.5f + k * 3.3f;
                float t = (x + 12.5f) / 39.6f;
                float sag = 1.0f * 4f * t * (1f - t);
                float y = ceiling - 0.8f - sag;
                box(vc, p, x, y, 3.6f, x + 3.3f, y + 0.25f, 3.8f, WOOL, GARLAND_CORD_TINT, light);
                box(vc, p, x + 0.6f, y - 1.6f, 3.62f, x + 2.2f, y, 3.75f, GARLAND_FLAGS[k % GARLAND_FLAGS.length], WHITE, light);
            }
        }
    }

    /** Static pedestal housings, snow caps, icicles, and frosted coolant pipes under both embedded side atlants. */
    private static void bakeAtlantPedestals(VertexConsumer vc, PoseStack pose, int light) {
        for (int k = 0; k < 2; k++) {
            boolean right = k == 1;
            mbox(vc, pose, right, -25, 0.02f, 0.5f, -16.02f, 10.5f, 15.5f, WEATH_COPPER, WHITE, light);
            mbox(vc, pose, right, -22.5f, 3.2f, 0.16f, -18.5f, 7.2f, 0.48f, BRASS, GEAR_TINT, light);
            mbox(vc, pose, right, -25.5f, 10.5f, 0, -16.02f, 12, 16, BRASS, WHITE, light);
            // Non-Z-fighting snow cap on front pedestal ledge (strictly in front of atlant belt z=2..14) + hanging icicles
            mbox(vc, pose, right, -25.4f, 12.02f, 0.04f, -17.2f, 12.58f, 1.88f, SNOW, WHITE, light);
            mbox(vc, pose, right, -25.0f, 12.58f, 0.2f, -20.5f, 12.95f, 1.4f, SNOW, WHITE, light);
            mbox(vc, pose, right, -24.4f, 9.6f, -0.35f, -23.7f, 11.98f, -0.02f, ICE, WHITE, light);
            mbox(vc, pose, right, -23.3f, 10.4f, -0.35f, -22.7f, 11.98f, -0.02f, ICE, WHITE, light);
            mbox(vc, pose, right, -19.2f, 10.2f, -0.35f, -18.6f, 11.98f, -0.02f, ICE, WHITE, light);
            for (int zi = 0; zi < 2; zi++) {
                float z = zi == 0 ? 3.2f : 10.0f;
                mbox(vc, pose, right, -26.5f, 2.5f, z, -25.02f, 5.5f, z + 2.8f, FROST_PIPE, WHITE, light);
                mbox(vc, pose, right, -29.5f, 2.2f, z - 0.3f, -26.5f, 6.4f, z + 3.1f, FROST_PIPE, WHITE, light);
                mbox(vc, pose, right, -29.5f, 7.2f, z - 0.3f, -26.5f, 9.5f, z + 3.1f, FROST_PIPE, WHITE, light);
                mbox(vc, pose, right, -29.8f, 6.4f, z - 0.6f, -26.2f, 7.2f, z + 3.4f, ICE, WHITE, light);
                mbox(vc, pose, right, -28.4f, 0.6f, z + 1.0f, -27.8f, 2.2f, z + 1.6f, ICE, WHITE, light);
            }
        }
    }

    /**
     * Sculpted 3D side and rear exterior architecture for the Cryo-Mainframe:
     * 3-bay rear Cryo-Radiator & Arcane Backplane (dual frosted fin heat-exchangers + central clockwork inspection hatch)
     * and framed side coolant manifold bays with frosted sight-glass tube housings — every sub-box strictly disjoint.
     */
    private static void bakeExteriorSidesAndBack(VertexConsumer vc, PoseStack.Pose p, int light) {
        // --- 1. Exposed left & right rear side bays (Z = 16.4..31.4, behind the Atlants)
        for (int s = 0; s < 2; s++) {
            boolean right = s == 1;
            float xIn = right ? 32.02f : -16.65f;
            float xOut = right ? 32.65f : -16.02f;
            float xDeep0 = right ? 32.02f : -17.15f;
            float xDeep1 = right ? 33.15f : -16.02f;

            // Vertical aged-brass side pilasters & horizontal mid-deck belt
            box(vc, p, xDeep0, 2.02f, 16.3f, xDeep1, 29.98f, 17.6f, BRASS, FRAME_TINT, light);
            box(vc, p, xDeep0, 2.02f, 30.2f, xDeep1, 29.98f, 31.6f, BRASS, FRAME_TINT, light);
            box(vc, p, xIn, 28.6f, 17.6f, xOut, 29.98f, 30.2f, BRASS, FRAME_TINT, light);
            box(vc, p, xIn, 15.0f, 17.6f, xOut, 16.4f, 30.2f, BRASS, FRAME_TINT, light);
            box(vc, p, xIn, 2.02f, 17.6f, xOut, 3.4f, 30.2f, BRASS, FRAME_TINT, light);

            // Recessed dark-walnut side paneling inside upper & lower bays
            float back0 = right ? 32.02f : -16.32f;
            float back1 = right ? 32.32f : -16.02f;
            box(vc, p, back0, 3.4f, 17.6f, back1, 15.0f, 30.2f, WALNUT, WHITE, light);
            box(vc, p, back0, 16.4f, 17.6f, back1, 28.6f, 30.2f, WALNUT, WHITE, light);

            // Upper side bay: 3 horizontal frosted cryo-fin louvers + brass sight-glass tube caps
            float fin0 = right ? 32.32f : -16.85f;
            float fin1 = right ? 32.85f : -16.32f;
            for (float fy : new float[]{18.4f, 21.6f, 24.8f}) {
                box(vc, p, fin0, fy, 18.6f, fin1, fy + 1.3f, 25.8f, ICE, WHITE, light);
            }
            float bez0 = right ? 32.32f : -16.65f;
            float bez1 = right ? 32.65f : -16.32f;
            float cap0 = right ? 32.32f : -17.15f;
            float cap1 = right ? 33.15f : -16.32f;
            box(vc, p, bez0, 18.95f, 26.8f, bez1, 26.05f, 29.2f, BRASS, WHITE, light);
            box(vc, p, cap0, 18.0f, 27.1f, cap1, 18.95f, 28.9f, BRASS, FRAME_TINT, light);
            box(vc, p, cap0, 26.05f, 27.1f, cap1, 27.0f, 28.9f, BRASS, FRAME_TINT, light);

            // Lower side bay: bolted dark-iron cryo-collector chest with brass straps & frost pipe feeding toward Atlant
            float man0 = right ? 32.32f : -17.25f;
            float man1 = right ? 33.25f : -16.32f;
            box(vc, p, man0, 5.2f, 19.6f, man1, 12.8f, 28.4f, DARK, WHITE, light);
            float strap0 = right ? 33.25f : -17.45f;
            float strap1 = right ? 33.45f : -17.25f;
            box(vc, p, strap0, 5.6f, 20.4f, strap1, 12.4f, 21.6f, BRASS, FRAME_TINT, light);
            box(vc, p, strap0, 5.6f, 26.4f, strap1, 12.4f, 27.6f, BRASS, FRAME_TINT, light);
            box(vc, p, fin0, 7.6f, 17.6f, fin1, 10.4f, 19.6f, FROST_PIPE, WHITE, light);
        }

        // --- 2. Rear 3-Bay Cryo-Radiator & Arcane Backplane (Z = 32.02..34.2, X = -16..32)
        float[][] rearPosts = {{-16.35f, -14.5f}, {-0.9f, 0.7f}, {15.3f, 16.9f}, {30.5f, 32.35f}};
        for (float[] rp : rearPosts) {
            box(vc, p, rp[0], 0.02f, 32.02f, rp[1], 32.3f, 33.25f, BRASS, FRAME_TINT, light);
        }
        float[][] bays = {{-14.5f, -0.9f}, {0.7f, 15.3f}, {16.9f, 30.5f}};
        for (float[] b : bays) {
            box(vc, p, b[0], 29.2f, 32.02f, b[1], 31.2f, 32.95f, BRASS, FRAME_TINT, light);
            box(vc, p, b[0], 14.9f, 32.02f, b[1], 16.5f, 32.95f, BRASS, FRAME_TINT, light);
            box(vc, p, b[0], 2.02f, 32.02f, b[1], 3.4f, 32.95f, BRASS, FRAME_TINT, light);
            box(vc, p, b[0], 3.4f, 32.02f, b[1], 14.9f, 32.35f, WALNUT, WHITE, light);
            box(vc, p, b[0], 16.5f, 32.02f, b[1], 29.2f, 32.35f, WALNUT, WHITE, light);
        }

        // Left & Right Rear Bays: Dual-tier frosted Cryo-Fin Heat-Sink Louvers + vertical frost collector headers
        for (int side = 0; side < 2; side++) {
            float bx0 = side == 0 ? -14.5f : 16.9f;
            float bx1 = side == 0 ? -0.9f : 30.5f;
            float hdr0 = side == 0 ? -13.7f : 27.5f;
            float hdr1 = side == 0 ? -11.5f : 29.7f;
            float finX0 = side == 0 ? -11.1f : 17.7f;
            float finX1 = side == 0 ? -1.7f : 27.1f;

            box(vc, p, hdr0, 3.4f, 32.35f, hdr1, 33.8f, 34.15f, FROST_PIPE, WHITE, light);
            for (float cy : new float[]{8.2f, 18.6f, 26.8f}) {
                box(vc, p, hdr0 - 0.25f, cy, 32.35f, hdr1 + 0.25f, cy + 1.1f, 34.4f, BRASS, WHITE, light);
            }
            for (float fy : new float[]{4.6f, 7.2f, 9.8f, 12.4f, 17.8f, 20.4f, 23.0f, 25.6f}) {
                box(vc, p, finX0, fy, 32.35f, finX1, fy + 1.25f, 33.25f, ICE, WHITE, light);
            }
            float cx0 = side == 0 ? bx0 + 0.2f : bx1 - 0.6f;
            box(vc, p, cx0, 3.4f, 32.35f, cx0 + 0.4f, 29.2f, 32.7f, COPPER, WHITE, light);
        }

        // Center Rear Bay (X = 0.7..15.3): Arcane Data-Bus Backplane & Clockwork Inspection Hatch
        box(vc, p, 2.1f, 4.2f, 32.35f, 13.9f, 13.8f, 33.45f, WEATH_COPPER, WHITE, light);
        box(vc, p, 5.3f, 6.3f, 33.45f, 10.7f, 11.7f, 33.85f, BRASS, WHITE, light);
        quad(vc, p, 5.6f, 6.6f, 33.88f, 10.4f, 6.6f, 33.88f, 10.4f, 11.4f, 33.88f, 5.6f, 11.4f, 33.88f,
                sprite(GAUGE).getU0(), sprite(GAUGE).getV0(), sprite(GAUGE).getU1(), sprite(GAUGE).getV1(), WHITE, light, 0, 0, 1);
        box(vc, p, 3.2f, 13.8f, 32.45f, 4.4f, 17.4f, 33.25f, COPPER, WHITE, light);
        box(vc, p, 11.6f, 13.8f, 32.45f, 12.8f, 17.4f, 33.25f, COPPER, WHITE, light);

        // Upper inspection bezel framing the clockwork & rune core window (drawn in CryoMainframeRenderer)
        box(vc, p, 2.0f, 17.4f, 32.35f, 14.0f, 18.6f, 33.35f, BRASS, WHITE, light);
        box(vc, p, 2.0f, 27.0f, 32.35f, 14.0f, 28.2f, 33.35f, BRASS, WHITE, light);
        box(vc, p, 2.0f, 18.6f, 32.35f, 3.2f, 27.0f, 33.35f, BRASS, WHITE, light);
        box(vc, p, 12.8f, 18.6f, 32.35f, 14.0f, 27.0f, 33.35f, BRASS, WHITE, light);
        box(vc, p, 3.2f, 21.1f, 33.05f, 12.8f, 21.7f, 33.4f, BRASS, FRAME_TINT, light);
        box(vc, p, 3.2f, 23.9f, 33.05f, 12.8f, 24.5f, 33.4f, BRASS, FRAME_TINT, light);
    }

    /** Variant B frieze housing, two round analog gauges, snow caps, hanging icicles, valve pedestal, and roof manifolds. */
    private static void bakeCrestAndPipes(VertexConsumer vc, PoseStack.Pose p, int light) {
        // Lower frieze neck & front brass molding
        box(vc, p, -15.95f, 32.02f, -0.5f, 31.95f, 33.58f, 3.0f, WALNUT, WHITE, light);
        box(vc, p, -15.8f, 32.02f, -1.75f, 31.8f, 32.55f, -0.52f, BRASS, FRAME_TINT, light);

        // Copper corner piers & walnut frieze wings framing the central recessed rune-drum bay (z = -0.1..16)
        box(vc, p, -16.5f, 33.6f, -1.6f, -13.52f, 36.78f, 16.0f, WEATH_COPPER, WHITE, light);
        box(vc, p, -16.7f, 36.8f, -1.85f, -13.52f, 38.38f, 1.5f, BRASS, FRAME_TINT, light);
        box(vc, p, -16.5f, 36.8f, 1.52f, -13.52f, 38.4f, 16.0f, WEATH_COPPER, WHITE, light);
        box(vc, p, 29.52f, 33.6f, -1.6f, 32.5f, 36.78f, 16.0f, WEATH_COPPER, WHITE, light);
        box(vc, p, 29.52f, 36.8f, -1.85f, 32.7f, 38.38f, 1.5f, BRASS, FRAME_TINT, light);
        box(vc, p, 29.52f, 36.8f, 1.52f, 32.5f, 38.4f, 16.0f, WEATH_COPPER, WHITE, light);
        box(vc, p, -13.5f, 33.6f, -1.5f, -1.4f, 37.38f, 16.0f, WALNUT, WHITE, light);
        box(vc, p, 17.4f, 33.6f, -1.5f, 29.5f, 37.38f, 16.0f, WALNUT, WHITE, light);
        box(vc, p, -1.4f, 33.6f, -0.1f, 17.4f, 37.38f, 16.0f, WALNUT, WHITE, light);
        box(vc, p, -1.35f, 34.4f, -2.5f, -0.15f, 36.8f, -0.12f, BRASS, FRAME_TINT, light);
        box(vc, p, 16.15f, 34.4f, -2.5f, 17.35f, 36.8f, -0.12f, BRASS, FRAME_TINT, light);

        // Flush top roof deck (y=38.4 matches MainframeCrew.ROOF_FLOOR) + upper brass front rail
        box(vc, p, -13.5f, 37.4f, -1.5f, 29.5f, 38.4f, 15.5f, WEATH_COPPER, WHITE, light);
        box(vc, p, -13.5f, 37.4f, -1.95f, 29.5f, 38.0f, -1.52f, BRASS, FRAME_TINT, light);

        // Two symmetrical round analog brass pressure gauges (left at x=-10.5 aligns with roof golem idle tap)
        bakePressureGauge(vc, p, -10.5f, 35.5f, light);
        bakePressureGauge(vc, p, 26.5f, 35.5f, light);
        box(vc, p, -7.8f, 35.1f, -1.85f, -5.5f, 35.9f, -1.52f, BRONZE, WHITE, light);
        box(vc, p, 21.5f, 35.1f, -1.85f, 23.8f, 35.9f, -1.52f, BRONZE, WHITE, light);

        // Non-Z-fighting snow caps at top corners (strictly clear of roof golem path x=-10.5..24.5)
        box(vc, p, -16.8f, 38.42f, -1.9f, -13.3f, 39.15f, 3.6f, SNOW, WHITE, light);
        box(vc, p, -16.4f, 39.15f, -1.4f, -14.2f, 39.65f, 2.0f, SNOW, WHITE, light);
        box(vc, p, 29.3f, 38.42f, -1.9f, 32.8f, 39.15f, 3.6f, SNOW, WHITE, light);
        box(vc, p, 30.2f, 39.15f, -1.4f, 32.4f, 39.65f, 2.0f, SNOW, WHITE, light);
        box(vc, p, -16.2f, 32.02f, 28.2f, -13.9f, 32.75f, 32.0f, SNOW, WHITE, light);
        box(vc, p, 29.9f, 32.02f, 28.2f, 32.2f, 32.75f, 32.0f, SNOW, WHITE, light);

        // Hanging icicles at top corners and frieze overhangs (strictly disjoint from corner brackets & door lintel)
        for (float[] ic : new float[][]{{-16.1f, 33.6f}, {-15.1f, 34.4f}, {-14.2f, 35.1f},
                {30.0f, 35.0f}, {31.0f, 34.1f}, {31.9f, 33.5f}}) {
            box(vc, p, ic[0], ic[1], -1.82f, ic[0] + 0.65f, 36.76f, -1.62f, ICE, WHITE, light);
        }
        for (float[] ic : new float[][]{{-8.4f, 30.2f}, {-7.5f, 30.8f}, {23.5f, 30.7f}, {24.4f, 30.1f}}) {
            box(vc, p, ic[0], ic[1], -1.65f, ic[0] + 0.65f, 32.0f, -0.95f, ICE, WHITE, light);
        }

        // Brass valve stem & base collar on the roof deck for the horizontal red valve wheel (clear of golem feet at z=3.2)
        box(vc, p, 23.5f, 38.42f, -1.2f, 25.5f, 39.1f, 0.6f, BRASS, WHITE, light);
        box(vc, p, 24.0f, 39.1f, -0.8f, 25.0f, 40.5f, 0.2f, BRONZE, WHITE, light);

        // Twin roof manifold pipes elevated on brass saddles (zero coplanar contact with roof y=32)
        for (float pz : new float[]{20.0f, 25.2f}) {
            box(vc, p, -13.7f, 32.35f, pz, 29.7f, 33.9f, pz + 1.8f, FROST_PIPE, WHITE, light);
            for (float sx : new float[]{-8.0f, 7.2f, 22.4f}) {
                box(vc, p, sx, 32.02f, pz - 0.2f, sx + 1.6f, 32.35f, pz + 2.0f, BRASS, WHITE, light);
            }
        }
        box(vc, p, -13.7f, 32.35f, 21.8f, -11.5f, 33.8f, 32.35f, FROST_PIPE, WHITE, light);
        box(vc, p, 27.5f, 32.35f, 21.8f, 29.7f, 33.8f, 32.35f, FROST_PIPE, WHITE, light);
    }

    private static void bakePressureGauge(VertexConsumer vc, PoseStack.Pose p, float cx, float cy, int light) {
        box(vc, p, cx - 1.7f, cy - 1.7f, -2.3f, cx + 1.7f, cy + 1.7f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx - 1.1f, cy + 1.7f, -2.25f, cx + 1.1f, cy + 2.2f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx - 1.1f, cy - 2.2f, -2.25f, cx + 1.1f, cy - 1.7f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx - 2.2f, cy - 1.1f, -2.25f, cx - 1.7f, cy + 1.1f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx + 1.7f, cy - 1.1f, -2.25f, cx + 2.2f, cy + 1.1f, -1.52f, BRASS, WHITE, light);
        fitWall(vc, p, cx - 1.5f, cy - 1.5f, cx + 1.5f, cy + 1.5f, -2.34f, GAUGE, WHITE, light);
    }
}
