package com.golemlogix.client;

import com.golemlogix.client.render.BlockQuads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import static com.golemlogix.client.CryoMainframeRenderer.BRASS;
import static com.golemlogix.client.CryoMainframeRenderer.BRONZE;
import static com.golemlogix.client.CryoMainframeRenderer.CLOCK;
import static com.golemlogix.client.CryoMainframeRenderer.COPPER;
import static com.golemlogix.client.CryoMainframeRenderer.FLOOR;
import static com.golemlogix.client.CryoMainframeRenderer.FROST;
import static com.golemlogix.client.CryoMainframeRenderer.GAUGE;
import static com.golemlogix.client.CryoMainframeRenderer.IRON;
import static com.golemlogix.client.CryoMainframeRenderer.PLINTH;
import static com.golemlogix.client.CryoMainframeRenderer.RUNE_DRUM;
import static com.golemlogix.client.CryoMainframeRenderer.RUNE_DRUM_GLOW;
import static com.golemlogix.client.CryoMainframeRenderer.SHELF_0_FLOOR;
import static com.golemlogix.client.CryoMainframeRenderer.SHELF_1_FLOOR;
import static com.golemlogix.client.CryoMainframeRenderer.VALVE_RED;
import static com.golemlogix.client.CryoMainframeRenderer.WALNUT;
import static com.golemlogix.client.CryoMainframeRenderer.WEATH_COPPER;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mbox;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Pure 16x16 static geometry baking and interior vanilla block props for {@link CryoMainframeRenderer}:
 * weathered copper/walnut/bronze cabinet hull, carved rune plinth, snow caps and icicles, shelf floors,
 * workshop furniture, hanging bunting pennants, overhead power cables, atlant pedestals, top frieze gauges,
 * roof valve pedestal/pipes, and animated drum/gear meshes.
 */
final class MainframeCabinetMesh {
    private static final Identifier SNOW = mcBlock("snow");
    private static final Identifier SPRUCE = mcBlock("spruce_planks");
    private static final Identifier STRIPPED = mcBlock("stripped_spruce_log");
    private static final Identifier WOOL = mcBlock("white_wool");
    private static final Identifier BLANKET = mcBlock("light_blue_wool");
    private static final Identifier RED = mcBlock("red_wool");
    private static final Identifier BLUE = mcBlock("blue_wool");
    private static final Identifier PAPER = mcBlock("white_concrete");
    private static final Identifier BLUE_ICE = mcBlock("blue_ice");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GARLAND_CORD_TINT = 0xFFB8B0A0;
    private static final float DRUM_RADIUS = 1.85f;
    private static final float DRUM_STAVE_H = 0.78f;

    private static final float[][] SNOWBALL_OFFSETS = {{24.4f, 4.4f}, {26.3f, 4.6f}, {27.6f, 6.2f}, {25f, 6.4f}, {26.6f, 5.2f}};
    private static final float[] WRENCH_Z = {8f, 12f};
    private static final float[] GARLAND_CEILINGS = {15f, 27.6f};
    private static final Identifier[] GARLAND_FLAGS = {RED, BLANKET, WOOL, BLUE};

    private MainframeCabinetMesh() {
    }

    /** Bakes all static cutout 16x16 cabinet geometry into a single replayable mesh (light is overridden at draw time). */
    static void bakeCabinet(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int light = 0;

        // Core hull: heavy cast-iron plinth (y=0..2), dark weathered-copper sides & roof, deep walnut back
        box(vc, p, -16, 0, 0, 32, 2, 32, IRON, WHITE, light);
        box(vc, p, -14, 2, 29, 30, 30, 32, WALNUT, WHITE, light);
        box(vc, p, -16, 2, 2, -14, 30, 32, WEATH_COPPER, WHITE, light);
        box(vc, p, 30, 2, 2, 32, 30, 32, WEATH_COPPER, WHITE, light);
        box(vc, p, -16, 30, 0, 32, 32, 32, WEATH_COPPER, WHITE, light);
        box(vc, p, -16, 2, 0, -14, 3, 2, WEATH_COPPER, WHITE, light);
        box(vc, p, 30, 2, 0, 32, 3, 2, WEATH_COPPER, WHITE, light);

        // Dark-bronze outer front frame (y=3..30)
        box(vc, p, -16, 3, -0.5f, -14, 30, 2, BRONZE, WHITE, light);
        box(vc, p, 30, 3, -0.5f, 32, 30, 2, BRONZE, WHITE, light);
        box(vc, p, -14, 28, -0.5f, 30, 30, 2, BRONZE, WHITE, light);

        // Lower carved-rune cast-iron plinth facade (y=0..3)
        box(vc, p, -16, 0.02f, -0.65f, -14.02f, 2.98f, -0.02f, WEATH_COPPER, WHITE, light);
        box(vc, p, 30.02f, 0.02f, -0.65f, 32, 2.98f, -0.02f, WEATH_COPPER, WHITE, light);
        box(vc, p, -14.0f, 0.02f, -0.62f, 30.0f, 0.45f, -0.02f, BRONZE, WHITE, light);
        box(vc, p, -14.0f, 2.02f, 0.0f, 30.0f, 2.46f, 2.0f, IRON, WHITE, light);
        box(vc, p, -14.0f, 2.46f, -0.55f, 5.4f, 3.0f, 2.0f, BRONZE, WHITE, light);
        box(vc, p, 10.6f, 2.46f, -0.55f, 30.0f, 3.0f, 2.0f, BRONZE, WHITE, light);
        box(vc, p, -14.0f, 0.45f, -0.42f, 5.4f, 2.46f, -0.02f, IRON, WHITE, light);
        box(vc, p, 10.6f, 0.45f, -0.42f, 30.0f, 2.46f, -0.02f, IRON, WHITE, light);

        // Central aged-brass plinth crystal pocket
        box(vc, p, 5.4f, 2.52f, -0.78f, 10.6f, 3.0f, 2.0f, BRASS, WHITE, light);
        box(vc, p, 5.4f, 0.45f, -0.78f, 6.2f, 2.52f, -0.02f, BRASS, WHITE, light);
        box(vc, p, 9.8f, 0.45f, -0.78f, 10.6f, 2.52f, -0.02f, BRASS, WHITE, light);
        box(vc, p, 6.2f, 0.45f, -0.58f, 9.8f, 2.52f, -0.02f, IRON, WHITE, light);

        TextureAtlasSprite ps = sprite(PLINTH);
        quad(vc, p, 4.8f, 0.50f, -0.45f, -13.0f, 0.50f, -0.45f, -13.0f, 2.42f, -0.45f, 4.8f, 2.42f, -0.45f,
                ps.getU(0f), ps.getV(1f / 16f), ps.getU(1f), ps.getV(5f / 16f), WHITE, light, 0, 0, -1);
        quad(vc, p, 29.0f, 0.50f, -0.45f, 11.2f, 0.50f, -0.45f, 11.2f, 2.42f, -0.45f, 29.0f, 2.42f, -0.45f,
                ps.getU(0f), ps.getV(10f / 16f), ps.getU(1f), ps.getV(14f / 16f), WHITE, light, 0, 0, -1);
        quad(vc, p, 9.6f, 0.50f, -0.61f, 6.4f, 0.50f, -0.61f, 6.4f, 2.46f, -0.61f, 9.6f, 2.46f, -0.61f,
                ps.getU(5f / 16f), ps.getV(5f / 16f), ps.getU(11f / 16f), ps.getV(11f / 16f), WHITE, light, 0, 0, -1);

        // Two interior shelves
        box(vc, p, -13.95f, 15, 3, 29.95f, 16, 28.95f, BRONZE, WHITE, light);
        box(vc, p, -13.95f, 3, 3, 29.95f, SHELF_0_FLOOR, 28.95f, WALNUT, WHITE, light);
        box(vc, p, -13.95f, 16, 3, 29.95f, SHELF_1_FLOOR, 28.95f, WALNUT, WHITE, light);
        TextureAtlasSprite fl = sprite(FLOOR);
        quad(vc, p, -13.95f, SHELF_0_FLOOR + 0.08f, 28.95f, 29.95f, SHELF_0_FLOOR + 0.08f, 28.95f,
                29.95f, SHELF_0_FLOOR + 0.08f, 3, -13.95f, SHELF_0_FLOOR + 0.08f, 3,
                fl.getU0(), fl.getV0(), fl.getU1(), fl.getV1(), WHITE, light, 0, 1, 0);
        quad(vc, p, -13.95f, SHELF_1_FLOOR + 0.08f, 28.95f, 29.95f, SHELF_1_FLOOR + 0.08f, 28.95f,
                29.95f, SHELF_1_FLOOR + 0.08f, 3, -13.95f, SHELF_1_FLOOR + 0.08f, 3,
                fl.getU0(), fl.getV0(), fl.getU1(), fl.getV1(), WHITE, light, 0, 1, 0);

        // Interior workshop furniture, snowdrifts, hanging bunting pennants & overhead power cables
        bakeInteriorProps(vc, p, light);

        // Atlant side pedestals (exact alignment with MainframeCrew.renderEmbeddedAtlants)
        for (int k = 0; k < 2; k++) {
            boolean right = k == 1;
            mbox(vc, pose, right, -25, 0.02f, 0.5f, -16.02f, 10.5f, 15.5f, WEATH_COPPER, WHITE, light);
            mbox(vc, pose, right, -22.5f, 3.2f, 0.16f, -18.5f, 7.2f, 0.48f, BRASS, WHITE, light);
            mbox(vc, pose, right, -25.5f, 10.5f, 0, -16.02f, 12, 16, BRONZE, WHITE, light);
            mbox(vc, pose, right, -25.4f, 12.02f, 0.04f, -17.2f, 12.6f, 1.88f, SNOW, WHITE, light);
            mbox(vc, pose, right, -24.4f, 10.0f, -0.35f, -23.6f, 11.98f, -0.02f, FROST, WHITE, light);
            mbox(vc, pose, right, -20.0f, 10.4f, -0.35f, -19.2f, 11.98f, -0.02f, FROST, WHITE, light);
            for (float z : new float[]{3.2f, 10.0f}) {
                mbox(vc, pose, right, -29.0f, 2.5f, z, -25.02f, 6.0f, z + 3.0f, IRON, WHITE, light);
                mbox(vc, pose, right, -29.0f, 6.0f, z, -26.0f, 7.0f, z + 3.0f, FROST, WHITE, light);
                mbox(vc, pose, right, -29.0f, 7.0f, z, -26.0f, 9.5f, z + 3.0f, BRONZE, WHITE, light);
            }
        }

        // Exterior side bays (Z 16.4..31.4) + Rear 3-Bay Cryo-Radiator (Z 32..34)
        for (int s = 0; s < 2; s++) {
            boolean right = s == 1;
            float xIn = right ? 32.02f : -16.7f;
            float xOut = right ? 32.7f : -16.02f;
            box(vc, p, xIn, 2f, 16.4f, xOut, 30f, 17.6f, BRONZE, WHITE, light);
            box(vc, p, xIn, 2f, 30.2f, xOut, 30f, 31.6f, BRONZE, WHITE, light);
            box(vc, p, xIn, 15f, 17.6f, xOut, 16.4f, 30.2f, BRONZE, WHITE, light);
            float fin0 = right ? 32.02f : -16.8f;
            float fin1 = right ? 32.8f : -16.02f;
            for (float fy : new float[]{18.5f, 21.8f, 25.0f}) {
                box(vc, p, fin0, fy, 18.6f, fin1, fy + 1.2f, 25.8f, FROST, WHITE, light);
            }
            float cap0 = right ? 32.02f : -17.2f;
            float cap1 = right ? 33.2f : -16.02f;
            box(vc, p, cap0, 18.0f, 27.0f, cap1, 19.0f, 29.0f, BRASS, WHITE, light);
            box(vc, p, cap0, 26.0f, 27.0f, cap1, 27.0f, 29.0f, BRASS, WHITE, light);
            box(vc, p, cap0, 5.2f, 19.6f, cap1, 12.8f, 28.4f, IRON, WHITE, light);
        }
        for (float[] rp : new float[][]{{-16.3f, -14.5f}, {-0.9f, 0.7f}, {15.3f, 16.9f}, {30.5f, 32.3f}}) {
            box(vc, p, rp[0], 0.02f, 32.02f, rp[1], 32.2f, 33.2f, BRONZE, WHITE, light);
        }
        for (int side = 0; side < 2; side++) {
            float hdr0 = side == 0 ? -13.7f : 27.5f;
            float hdr1 = side == 0 ? -11.5f : 29.7f;
            float finX0 = side == 0 ? -11.1f : 17.7f;
            float finX1 = side == 0 ? -1.7f : 27.1f;
            box(vc, p, hdr0, 3.4f, 32.2f, hdr1, 33.6f, 34.0f, IRON, WHITE, light);
            for (float fy : new float[]{5f, 8f, 11f, 18f, 21f, 24f, 27f}) {
                box(vc, p, finX0, fy, 32.2f, finX1, fy + 1.2f, 33.1f, FROST, WHITE, light);
            }
        }

        // Center rear gauge & inspection window frame
        box(vc, p, 2.0f, 4.2f, 32.2f, 14.0f, 13.8f, 33.2f, WEATH_COPPER, WHITE, light);
        box(vc, p, 5.2f, 6.2f, 33.2f, 10.8f, 11.8f, 33.7f, BRONZE, WHITE, light);
        TextureAtlasSprite gs = sprite(GAUGE);
        quad(vc, p, 5.6f, 6.6f, 33.74f, 10.4f, 6.6f, 33.74f, 10.4f, 11.4f, 33.74f, 5.6f, 11.4f, 33.74f,
                gs.getU0(), gs.getV0(), gs.getU1(), gs.getV1(), WHITE, light, 0, 0, 1);
        box(vc, p, 2.0f, 17.4f, 32.2f, 14.0f, 18.6f, 33.2f, BRONZE, WHITE, light);
        box(vc, p, 2.0f, 27.0f, 32.2f, 14.0f, 28.2f, 33.2f, BRONZE, WHITE, light);
        box(vc, p, 2.0f, 18.6f, 32.2f, 3.2f, 27.0f, 33.2f, BRONZE, WHITE, light);
        box(vc, p, 12.8f, 18.6f, 32.2f, 14.0f, 27.0f, 33.2f, BRONZE, WHITE, light);

        // Top Frieze Housing (flush roof deck at y=38.4 matching MainframeCrew.ROOF_FLOOR)
        box(vc, p, -15.95f, 32.02f, -0.5f, 31.95f, 33.58f, 3.0f, WALNUT, WHITE, light);
        box(vc, p, -15.8f, 32.02f, -1.75f, 31.8f, 32.55f, -0.52f, BRONZE, WHITE, light);
        box(vc, p, -16.5f, 33.6f, -1.6f, -13.52f, 38.4f, 16.0f, WEATH_COPPER, WHITE, light);
        box(vc, p, 29.52f, 33.6f, -1.6f, 32.5f, 38.4f, 16.0f, WEATH_COPPER, WHITE, light);
        box(vc, p, -13.5f, 33.6f, -1.5f, -1.4f, 37.38f, 16.0f, WALNUT, WHITE, light);
        box(vc, p, 17.4f, 33.6f, -1.5f, 29.5f, 37.38f, 16.0f, WALNUT, WHITE, light);
        box(vc, p, -1.4f, 33.6f, -0.1f, 17.4f, 37.38f, 16.0f, WALNUT, WHITE, light);
        box(vc, p, -1.4f, 34.4f, -2.5f, -0.2f, 36.8f, -0.12f, BRONZE, WHITE, light);
        box(vc, p, 16.2f, 34.4f, -2.5f, 17.4f, 36.8f, -0.12f, BRONZE, WHITE, light);
        box(vc, p, -13.5f, 37.4f, -1.5f, 29.5f, 38.4f, 15.5f, WEATH_COPPER, WHITE, light);
        box(vc, p, -13.5f, 37.4f, -1.95f, 29.5f, 38.0f, -1.52f, BRONZE, WHITE, light);

        // Twin front analog pressure gauges on frieze
        bakePressureGauge(vc, p, -10.5f, 35.5f, light);
        bakePressureGauge(vc, p, 26.5f, 35.5f, light);

        // Corner snow caps & hanging icicles (clear of roof Copper Golem)
        box(vc, p, -16.7f, 38.42f, -1.8f, -13.3f, 39.2f, 3.5f, SNOW, WHITE, light);
        box(vc, p, 29.3f, 38.42f, -1.8f, 32.7f, 39.2f, 3.5f, SNOW, WHITE, light);
        for (float[] ic : new float[][]{{-16.0f, 34.0f}, {-14.8f, 35.0f}, {30.2f, 34.8f}, {31.5f, 33.8f}}) {
            box(vc, p, ic[0], ic[1], -1.8f, ic[0] + 0.7f, 36.8f, -1.6f, FROST, WHITE, light);
        }

        // Roof valve stem & twin coolant manifold pipes
        box(vc, p, 23.5f, 38.42f, -1.2f, 25.5f, 39.1f, 0.6f, BRONZE, WHITE, light);
        box(vc, p, 24.0f, 39.1f, -0.8f, 25.0f, 40.5f, 0.2f, IRON, WHITE, light);
        for (float pz : new float[]{20.0f, 25.2f}) {
            box(vc, p, -13.7f, 32.35f, pz, 29.7f, 33.9f, pz + 1.8f, IRON, WHITE, light);
            for (float sx : new float[]{-8.0f, 7.2f, 22.4f}) {
                box(vc, p, sx, 32.02f, pz - 0.2f, sx + 1.6f, 32.35f, pz + 2.0f, BRONZE, WHITE, light);
            }
        }
    }

    private static void bakeInteriorProps(VertexConsumer vc, PoseStack.Pose p, int light) {
        for (float base : new float[]{SHELF_0_FLOOR, SHELF_1_FLOOR}) {
            float fy = base + 0.14f;
            box(vc, p, -13.9f, fy, 3.05f, -10.5f, fy + 0.8f, 5.5f, SNOW, WHITE, light);
            box(vc, p, -13.0f, fy + 0.8f, 3.05f, -11.5f, fy + 1.4f, 4.5f, SNOW, WHITE, light);
        }
        // Downstairs: snowball crate & snowballs
        box(vc, p, 23.5f, SHELF_0_FLOOR + 0.14f, 3.5f, 29.5f, 6.0f, 8.5f, STRIPPED, WHITE, light);
        box(vc, p, 24.0f, 6.0f, 4.0f, 29.0f, 6.3f, 8.0f, SNOW, WHITE, light);
        for (float[] b : SNOWBALL_OFFSETS) {
            box(vc, p, b[0], 6.3f, b[1], b[0] + 1.3f, 7.5f, b[1] + 1.3f, SNOW, WHITE, light);
        }
        // Right wall shelf with colored archive books
        box(vc, p, 26.0f, 10.0f, 9.0f, 29.95f, 10.6f, 20.0f, SPRUCE, WHITE, light);
        box(vc, p, 29.0f, 8.5f, 10.0f, 29.95f, 10.0f, 10.8f, STRIPPED, WHITE, light);
        box(vc, p, 29.0f, 8.5f, 18.0f, 29.95f, 10.0f, 18.8f, STRIPPED, WHITE, light);
        box(vc, p, 27.0f, 10.6f, 15.0f, 29.5f, 13.4f, 15.8f, RED, WHITE, light);
        box(vc, p, 27.0f, 10.6f, 15.8f, 29.5f, 13.0f, 16.6f, BLUE, WHITE, light);
        box(vc, p, 27.0f, 10.6f, 16.6f, 29.5f, 12.4f, 17.3f, BRASS, WHITE, light);
        // Left wall notice board with papers & crimson pin
        box(vc, p, -13.95f, 6.0f, 7.0f, -13.4f, 12.0f, 15.0f, SPRUCE, WHITE, light);
        box(vc, p, -13.4f, 6.8f, 8.0f, -13.2f, 9.8f, 10.5f, PAPER, WHITE, light);
        box(vc, p, -13.4f, 8.2f, 11.0f, -13.2f, 11.2f, 13.5f, PAPER, WHITE, light);
        box(vc, p, -13.4f, 7.0f, 12.0f, -13.1f, 7.8f, 14.0f, PAPER, WHITE, light);
        box(vc, p, -13.2f, 9.2f, 9.0f, -12.8f, 9.6f, 9.4f, RED, WHITE, light);
        // Upstairs: cot, wool pillow, light-blue blanket & framed ice picture
        box(vc, p, 23.5f, SHELF_1_FLOOR + 0.14f, 4.0f, 29.5f, 17.6f, 13.5f, STRIPPED, WHITE, light);
        box(vc, p, 24.0f, 17.6f, 4.5f, 29.0f, 18.6f, 13.4f, WOOL, WHITE, light);
        box(vc, p, 24.5f, 18.6f, 4.8f, 28.5f, 19.4f, 6.8f, WOOL, WHITE, light);
        box(vc, p, 23.8f, 18.91f, 7.5f, 29.2f, 19.2f, 13.45f, BLANKET, WHITE, light);
        box(vc, p, 23.5f, SHELF_1_FLOOR + 0.14f, 13.5f, 29.5f, 20.5f, 14.2f, STRIPPED, WHITE, light);
        box(vc, p, 29.4f, 21.0f, 5.5f, 29.95f, 25.5f, 12.0f, STRIPPED, WHITE, light);
        box(vc, p, 29.2f, 21.6f, 6.1f, 29.4f, 24.9f, 11.4f, BLUE_ICE, WHITE, light);
        // Upstairs left wall brass wrench rail & two dark-copper wrenches
        box(vc, p, -13.95f, 24.0f, 6.0f, -13.4f, 24.6f, 15.0f, BRASS, WHITE, light);
        for (float z : WRENCH_Z) {
            box(vc, p, -13.38f, 21.0f, z, -12.95f, 23.98f, z + 0.7f, COPPER, WHITE, light);
            box(vc, p, -13.38f, 20.0f, z - 0.4f, -12.95f, 21.0f, z + 1.1f, COPPER, WHITE, light);
        }
        // Overhead copper power cables running along rear interior ceiling on both shelves
        for (float cy : new float[]{14.4f, 27.2f}) {
            box(vc, p, -13.8f, cy, 26.8f, 29.8f, cy + 0.45f, 27.3f, COPPER, WHITE, light);
            box(vc, p, -13.8f, cy - 0.1f, 27.6f, 29.8f, cy + 0.25f, 28.0f, IRON, WHITE, light);
        }
        // Sagging festive bunting pennants & cords across both walnut shelves behind the glass doors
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

    private static void bakePressureGauge(VertexConsumer vc, PoseStack.Pose p, float cx, float cy, int light) {
        box(vc, p, cx - 1.75f, cy - 1.75f, -2.30f, cx + 1.75f, cy + 1.75f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx - 1.15f, cy + 1.75f, -2.24f, cx + 1.15f, cy + 2.25f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx - 1.15f, cy - 2.25f, -2.24f, cx + 1.15f, cy - 1.75f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx - 2.25f, cy - 1.15f, -2.24f, cx - 1.75f, cy + 1.15f, -1.52f, BRASS, WHITE, light);
        box(vc, p, cx + 1.75f, cy - 1.15f, -2.24f, cx + 2.25f, cy + 1.15f, -1.52f, BRASS, WHITE, light);
        fitWall(vc, p, cx - 1.55f, cy - 1.55f, cx + 1.55f, cy + 1.55f, -2.35f, CLOCK, WHITE, light);
    }

    static void bakeValveWheel(VertexConsumer vc, PoseStack pose) {
        for (int k = 0; k < 8; k++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(k * 45f));
            box(vc, pose.last(), -0.85f, 1.7f, -0.35f, 0.85f, 2.4f, 0.35f, VALVE_RED, WHITE, 0);
            if (k % 2 == 0) {
                box(vc, pose.last(), -0.25f, 0f, -0.25f, 0.25f, 1.7f, 0.25f, VALVE_RED, WHITE, 0);
            }
            pose.popPose();
        }
        box(vc, pose.last(), -0.65f, -0.65f, -0.5f, 0.65f, 0.65f, 0.5f, BRASS, WHITE, 0);
    }

    static void bakeRuneDrum(VertexConsumer vc, PoseStack pose) {
        bakeRuneDrumStaves(vc, pose, RUNE_DRUM, false);
    }

    static void bakeRuneDrumGlow(VertexConsumer vc, PoseStack pose) {
        bakeRuneDrumStaves(vc, pose, RUNE_DRUM_GLOW, true);
    }

    private static void bakeRuneDrumStaves(VertexConsumer vc, PoseStack pose, Identifier tex, boolean glowOnly) {
        TextureAtlasSprite s = sprite(tex);
        if (!glowOnly) {
            box(vc, pose.last(), 0.0f, -1.45f, -1.45f, 16.0f, 1.45f, 1.45f, IRON, WHITE, 0);
            for (float rx : new float[]{0.0f, 7.80f, 15.65f}) {
                float rw = rx == 7.80f ? 0.40f : 0.35f;
                for (int f = 0; f < 8; f++) {
                    pose.pushPose();
                    pose.mulPose(Axis.XP.rotationDegrees(f * 45f));
                    box(vc, pose.last(), rx, -DRUM_STAVE_H - 0.08f, -DRUM_RADIUS - 0.14f,
                            rx + rw, DRUM_STAVE_H + 0.08f, -DRUM_RADIUS + 0.08f, BRASS, WHITE, 0);
                    pose.popPose();
                }
            }
        }
        float zFace = glowOnly ? -DRUM_RADIUS - 0.03f : -DRUM_RADIUS;
        int vLight = glowOnly ? LightCoordsUtil.FULL_BRIGHT : 0;
        for (int f = 0; f < 8; f++) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(f * 45f));
            PoseStack.Pose p = pose.last();
            int rowL = f % 4;
            int rowR = (f + 2) % 4;
            float v0L = s.getV(rowL / 4f), v1L = s.getV((rowL + 1) / 4f);
            float v0R = s.getV(rowR / 4f), v1R = s.getV((rowR + 1) / 4f);
            float u0 = s.getU(0f), u1 = s.getU(1f);
            quad(vc, p, 7.78f, -DRUM_STAVE_H, zFace, 0.36f, -DRUM_STAVE_H, zFace,
                    0.36f, DRUM_STAVE_H, zFace, 7.78f, DRUM_STAVE_H, zFace, u0, v0L, u1, v1L, WHITE, vLight, 0, 0, -1);
            quad(vc, p, 15.64f, -DRUM_STAVE_H, zFace, 8.22f, -DRUM_STAVE_H, zFace,
                    8.22f, DRUM_STAVE_H, zFace, 15.64f, DRUM_STAVE_H, zFace, u0, v0R, u1, v1R, WHITE, vLight, 0, 0, -1);
            pose.popPose();
        }
    }

    static void bakeCogZ(VertexConsumer vc, PoseStack pose, Identifier toothTex, Identifier hubTex,
                         float outerR, float thickness) {
        float hz = thickness * 0.5f;
        float coreR = Math.max(0.8f, outerR - 0.6f);
        box(vc, pose.last(), -coreR, -coreR, -hz, coreR, coreR, hz, toothTex, WHITE, 0);
        box(vc, pose.last(), -0.55f, -outerR, -hz, 0.55f, outerR, hz, toothTex, WHITE, 0);
        box(vc, pose.last(), -outerR, -0.55f, -hz + 0.02f, outerR, 0.55f, hz - 0.02f, toothTex, WHITE, 0);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(45f));
        box(vc, pose.last(), -0.55f, -outerR, -hz + 0.04f, 0.55f, outerR, hz - 0.04f, toothTex, WHITE, 0);
        box(vc, pose.last(), -outerR, -0.55f, -hz + 0.06f, outerR, 0.55f, hz - 0.06f, toothTex, WHITE, 0);
        pose.popPose();
        box(vc, pose.last(), -0.6f, -0.6f, -hz - 0.2f, 0.6f, 0.6f, hz + 0.2f, hubTex, WHITE, 0);
    }

    static void bakeBackGear(VertexConsumer vc, PoseStack pose) {
        for (int k = 0; k < 8; k++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(k * 45f));
            box(vc, pose.last(), -2.0f, 4.6f, -0.2f, 2.0f, 6.0f, 0.2f, BRONZE, WHITE, 0);
            box(vc, pose.last(), -0.65f, 6.0f, -0.18f, 0.65f, 7.1f, 0.18f, BRASS, WHITE, 0);
            if (k % 2 == 0) {
                box(vc, pose.last(), -0.4f, 2.4f, -0.14f, 0.4f, 4.6f, 0.14f, BRONZE, WHITE, 0);
            }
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
}
