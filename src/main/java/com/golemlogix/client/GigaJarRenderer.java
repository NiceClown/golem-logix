package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.golemlogix.client.JarWholeRenderer.FWD_EAST;
import static com.golemlogix.client.JarWholeRenderer.FWD_SOUTH;
import static com.golemlogix.client.JarWholeRenderer.UP;
import static com.golemlogix.client.MachineParts.BRASS;
import static com.golemlogix.client.MachineParts.BRICK;
import static com.golemlogix.client.MachineParts.BRICK_TINT;
import static com.golemlogix.client.MachineParts.COPPER;
import static com.golemlogix.client.MachineParts.CRYO;
import static com.golemlogix.client.MachineParts.DARK;
import static com.golemlogix.client.MachineParts.DIM_BRASS;
import static com.golemlogix.client.MachineParts.FRAME;
import static com.golemlogix.client.MachineParts.GAUGE;
import static com.golemlogix.client.MachineParts.GLASS;
import static com.golemlogix.client.MachineParts.ICE;
import static com.golemlogix.client.MachineParts.LIGHT_BRASS;
import static com.golemlogix.client.MachineParts.SNOW;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Static mesh baking and animated rendering of the 2x2 Giga Jar ({@link JarWholeRenderer}): a large glass tank on a brick
 * rune plinth topped by a snowy deck, a lattice samson post, a nodding walking-beam pumpjack with crank/counterweight/piston,
 * and three copper golems tending the valve, gauge, and ladder.
 */
final class GigaJarRenderer {
    private static final float CRANK_RADIUS = 3.2f;
    private static final float BEAM_PIVOT_X = 16f, BEAM_PIVOT_Y = 60f;
    private static final float TAIL_ARM = 12.5f, HEAD_ARM = 12f;
    private static final float CRANK_X = 25.4f, CRANK_Y = 41f, CRANK_Z = 20.2f;
    private static final float TANK_BOTTOM = 8.26f, TANK_TOP = 26.74f;
    private static final float GOLEM_SCALE = 0.36f;
    private static final float INSPECTOR_CYCLE_TICKS = 600f;
    private static final float INSPECTOR_NW_YAW = (float) Math.atan2(-0.85, -0.52);
    private static final ResourceLocation GRATE = mcBlock("iron_trapdoor");

    private static final float[][] TANK_CORNERS = {{1.6f, 1.6f}, {28.9f, 1.6f}, {1.6f, 28.9f}, {28.9f, 28.9f}};
    private static final float[][] DECK_SNOW = {{1.2f, 1.2f, 7f, 4f}, {25.8f, 1.2f, 30.8f, 3.4f}, {1.2f, 26f, 5f, 30.8f}, {26.5f, 27f, 30.8f, 30.8f}};
    private static final float[][] DECK_ICICLES = {{3f, 1.6f}, {6.5f, 2.4f}, {11f, 1.3f}, {18f, 2f}, {23.4f, 1.5f}, {28f, 2.6f}};
    private static final float[][] SAMSON_FEET = {{9f, 9f}, {23f, 9f}, {23f, 23f}, {9f, 23f}};
    private static final float[][] SAMSON_TOPS = {{14f, 14f}, {18f, 14f}, {18f, 18f}, {14f, 18f}};
    private static final float[] SAMSON_LEVELS = {0f, 0.3f, 0.58f, 0.82f};

    private static final Vector3f SCRATCH_POS = new Vector3f();
    private static final Vector3f SCRATCH_FWD = new Vector3f();

    private static final Supplier<ItemStack> WRENCH_STACK = Suppliers.memoize(() -> new ItemStack(Items.LEVER));
    private static final Supplier<ItemStack> LOGBOOK_STACK = Suppliers.memoize(() -> new ItemStack(Items.WRITABLE_BOOK));
    private static final Supplier<ItemStack> BRUSH_STACK = Suppliers.memoize(() -> new ItemStack(Items.BRUSH));

    private GigaJarRenderer() {
    }

    /** Bakes the static Giga Jar structure (plinth, frame, snowy deck, samson post, gearbox, and optional near details). */
    static void bakeStatic(VertexConsumer vc, PoseStack pose, boolean detail) {
        PoseStack.Pose p = pose.last();
        int light = 0;
        bakePlinthAndTankFrame(vc, pose, p, detail, light);
        bakeSamsonPost(vc, pose, p, detail, light);
        bakeGearboxAndControls(vc, p, detail, light);
    }

    /** Bakes the rotating brass counterweight lobe for the Giga Jar pumpjack. */
    static void bakeCounterweight(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose cw = pose.last();
        box(vc, cw, -4.2f, -1.1f, -0.5f, 0f, 1.1f, 0.5f, BRASS, WHITE, 0);
        box(vc, cw, -7.6f, -3f, -0.8f, -4.2f, 3f, 0.8f, BRASS, LIGHT_BRASS, 0);
        box(vc, cw, -8.6f, -2f, -0.8f, -7.6f, 2f, 0.8f, BRASS, WHITE, 0);
    }

    /** Bakes the walking beam, snowy ridge, saddle hub, and curved brass horse head. */
    static void bakeWalkingBeam(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose b = pose.last();
        box(vc, b, -HEAD_ARM + 1f, -1.2f, -1.7f, TAIL_ARM + 1f, 1.2f, 1.7f, FRAME, WHITE, 0);
        box(vc, b, -HEAD_ARM + 1f, 1.2f, -1.2f, TAIL_ARM + 1f, 1.7f, 1.2f, SNOW, WHITE, 0);
        box(vc, b, -1.2f, -1.6f, -2f, 1.2f, 1.6f, 2f, BRASS, LIGHT_BRASS, 0);
        box(vc, b, TAIL_ARM - 1f, -1.6f, -2.8f, TAIL_ARM + 1.4f, 1.6f, 3.6f, BRASS, WHITE, 0);
        for (int i = 0; i < 7; i++) {
            float k = i / 6f * 2f - 1f;
            float x = -HEAD_ARM - 1.4f * Mth.sqrt(Math.max(0f, 1f - k * k)) - 0.3f;
            box(vc, b, x - 0.9f, k * 5.6f - 0.9f, -1.5f, -HEAD_ARM + 1.2f, k * 5.6f + 0.9f, 1.5f,
                    BRASS, i % 3 == 0 ? LIGHT_BRASS : WHITE, 0);
        }
    }

    /** Renders the Giga Jar: baked structure, glowing runes, pumpjack mechanism, crew, Source fluid, and glass. */
    static void render(PoseStack pose, MultiBufferSource buffers, JarWholeRenderer.Meshes meshes, int light,
                       float time, float fill, boolean on, boolean crew, boolean detail, float ambient) {
        RenderType solid = Sprites.blocksCutoutNoCull();
        (detail ? meshes.gigaNear() : meshes.gigaFar()).draw(buffers, solid, pose.last(), light, 0);

        VertexConsumer vc = buffers.getBuffer(solid);
        int tubeColor = MachineParts.cyanRuneColor(time, on);
        for (int side = 0; side < 4; side++) {
            pose.pushPose();
            pose.rotateAround(Axis.YP.rotationDegrees(side * 90f), 1.0f, 0f, 1.0f);
            MachineParts.plinthSightTube(vc, pose.last(), 3.0f, 2.1f, 29.0f, 5.3f, 0.8f,
                    tubeColor, on, time * 0.85f, 0f, light, detail);
            pose.popPose();
        }
        renderPumpjack(vc, pose, buffers, solid, meshes, light, time, on);

        float turn = MachineParts.valveTurnAngle(time, on);
        if (detail) {
            MachineParts.wheelX(vc, pose, 3f, 35.8f, 3.6f, 2.2f, turn, light);
        }
        if (crew) {
            renderCrew(pose, buffers, light, time, turn, on);
        }
        renderFluidAndGlass(pose, buffers, fill, ambient);
    }

    private static void bakePlinthAndTankFrame(VertexConsumer vc, PoseStack pose, PoseStack.Pose p, boolean detail, int light) {
        // plinth
        box(vc, p, 0.4f, 0, 0.4f, 31.6f, 1.4f, 31.6f, DARK, WHITE, light);
        box(vc, p, 0.8f, 1.4f, 0.8f, 31.2f, 6.2f, 31.2f, BRICK, BRICK_TINT, light);
        box(vc, p, 0.5f, 6.2f, 0.5f, 31.5f, 7.4f, 31.5f, DARK, WHITE, light);
        JarWholeRenderer.cornerSnow(vc, p, 32f, 7.4f, detail, light);

        // tank frame: four corner posts, four mid-side posts, bottom ring
        for (float[] c : TANK_CORNERS) {
            box(vc, p, c[0], 7.4f, c[1], c[0] + 1.5f, 27.6f, c[1] + 1.5f, FRAME, WHITE, light);
        }
        box(vc, p, 15.6f, 7.4f, 1.8f, 16.4f, 27.6f, 2.6f, FRAME, WHITE, light);
        box(vc, p, 15.6f, 7.4f, 29.4f, 16.4f, 27.6f, 30.2f, FRAME, WHITE, light);
        box(vc, p, 1.8f, 7.4f, 15.6f, 2.6f, 27.6f, 16.4f, FRAME, WHITE, light);
        box(vc, p, 29.4f, 7.4f, 15.6f, 30.2f, 27.6f, 16.4f, FRAME, WHITE, light);
        box(vc, p, 1.4f, 7.4f, 1.4f, 30.6f, 8.2f, 30.6f, FRAME, WHITE, light);

        // upper deck with lip, snow patches, icicles, ladder and catwalks
        box(vc, p, 1.2f, 26.8f, 1.2f, 30.8f, 28.4f, 30.8f, FRAME, WHITE, light);
        box(vc, p, 1.8f, 28.4f, 1.8f, 30.2f, 30.8f, 30.2f, BRICK, BRICK_TINT, light);
        box(vc, p, 1.2f, 30.8f, 1.2f, 30.8f, 31.6f, 30.8f, BRICK, 0xFFE0B8A8, light);
        for (float[] s : DECK_SNOW) {
            box(vc, p, s[0], 31.62f, s[1], s[2], 32.12f, s[3], SNOW, WHITE, light);
        }
        if (detail) {
            for (float[] i : DECK_ICICLES) {
                box(vc, p, i[0], 26.8f - i[1], 1.0f, i[0] + 0.6f, 26.8f, 1.6f, ICE, WHITE, light);
            }
            // open ladder well on the right side with safety grab-bars, lower service step, and adjacent inspection catwalk
            JarWholeRenderer.ladder(vc, p, 31.2f, 7.4f, 31.3f, 17.6f, 22.0f, light);
            for (float gz : new float[]{17.65f, 21.35f}) {
                box(vc, p, 31.35f, 31.3f, gz, 32.05f, 34.8f, gz + 0.6f, BRASS, LIGHT_BRASS, light);
                box(vc, p, 30.3f, 34.3f, gz, 32.05f, 34.8f, gz + 0.6f, BRASS, WHITE, light);
                box(vc, p, 30.3f, 31.6f, gz, 30.85f, 34.3f, gz + 0.6f, BRASS, DIM_BRASS, light);
            }
            box(vc, p, 31.5f, 6.9f, 17.4f, 34.8f, 7.4f, 22.2f, GRATE, 0xFF6E6A66, light);
            box(vc, p, 34.55f, 6.75f, 17.3f, 34.95f, 7.45f, 22.3f, BRASS, DIM_BRASS, light);
            limb(vc, pose, 34.6f, 6.85f, 17.8f, 31.2f, 5.5f, 17.8f, 0.55f, BRASS, light);
            limb(vc, pose, 34.6f, 6.85f, 21.8f, 31.2f, 5.5f, 21.8f, 0.55f, BRASS, light);

            // grated inspection catwalk beside the ladder top (ladder entry side z = 22.0 stays open)
            JarWholeRenderer.catwalk(vc, pose, 30.4f, 36.6f, 22.0f, 29.6f, 30.8f, 30.4f, 25.4f, light);
            box(vc, p, 36.45f, 33.1f, 22.2f, 36.75f, 33.45f, 29.35f, BRASS, DIM_BRASS, light);
            box(vc, p, 30.85f, 31.3f, 28.95f, 31.35f, 35.2f, 29.45f, BRASS, WHITE, light);
            box(vc, p, 30.85f, 35.0f, 28.95f, 36.35f, 35.5f, 29.45f, BRASS, LIGHT_BRASS, light);
            box(vc, p, 31.35f, 33.1f, 29.05f, 36.45f, 33.45f, 29.35f, BRASS, DIM_BRASS, light);

            // valve catwalk on the left
            JarWholeRenderer.catwalk(vc, pose, -4.4f, 1.6f, 0.6f, 7f, 30.8f, 1.6f, 25.4f, light);
        }
    }

    /** Lattice samson post: four tapered brass legs, horizontal girders, cross-braces, and top saddle bearing. */
    private static void bakeSamsonPost(VertexConsumer vc, PoseStack pose, PoseStack.Pose p, boolean detail, int light) {
        float y0 = 31.6f, y1 = 56f;
        for (int i = 0; i < 4; i++) {
            box(vc, p, SAMSON_FEET[i][0] - 1.4f, y0, SAMSON_FEET[i][1] - 1.4f,
                    SAMSON_FEET[i][0] + 1.4f, y0 + 0.8f, SAMSON_FEET[i][1] + 1.4f, DARK, WHITE, light);
            limb(vc, pose, SAMSON_FEET[i][0], y0, SAMSON_FEET[i][1], SAMSON_TOPS[i][0], y1, SAMSON_TOPS[i][1], 1.3f, BRASS, light);
        }
        for (int l = 0; l < SAMSON_LEVELS.length - 1; l++) {
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                Vector3f a = lerpLeg(SAMSON_FEET[i], SAMSON_TOPS[i], y0, y1, SAMSON_LEVELS[l]);
                Vector3f b = lerpLeg(SAMSON_FEET[j], SAMSON_TOPS[j], y0, y1, SAMSON_LEVELS[l]);
                Vector3f c = lerpLeg(SAMSON_FEET[i], SAMSON_TOPS[i], y0, y1, SAMSON_LEVELS[l + 1]);
                Vector3f d = lerpLeg(SAMSON_FEET[j], SAMSON_TOPS[j], y0, y1, SAMSON_LEVELS[l + 1]);
                limb(vc, pose, c, d, 0.9f, FRAME, light);
                if (detail) {
                    limb(vc, pose, a, d, 0.6f, FRAME, light);
                    limb(vc, pose, b, c, 0.6f, FRAME, light);
                }
            }
        }
        box(vc, p, 13.2f, 56f, 13.2f, 18.8f, 57.6f, 18.8f, FRAME, WHITE, light);
        box(vc, p, 15f, 57.6f, 13.6f, 17f, 59.4f, 18.4f, BRASS, LIGHT_BRASS, light);
    }

    private static void bakeGearboxAndControls(VertexConsumer vc, PoseStack.Pose p, boolean detail, int light) {
        // gearbox at back right and rod stuffing box on the deck
        box(vc, p, 22.4f, 31.6f, 21f, 29.4f, 36.2f, 28.4f, FRAME, WHITE, light);
        box(vc, p, 22f, 36.2f, 20.6f, 29.8f, 37f, 28.8f, BRASS, DIM_BRASS, light);
        box(vc, p, 24f, 37f, 20.8f, 26.8f, 43f, 22.4f, FRAME, WHITE, light);
        box(vc, p, 0.6f, 31.6f, 14f, 4.6f, 33.2f, 18f, BRASS, DIM_BRASS, light);
        if (detail) {
            // valve stand at deck front left and gauge stand for the second golem
            box(vc, p, 3.6f, 32.35f, 3f, 4.8f, 36.6f, 4.2f, COPPER, WHITE, light);
            box(vc, p, 2.8f, 31.61f, 2.2f, 5.6f, 32.35f, 5f, BRASS, DIM_BRASS, light);
            box(vc, p, 21.6f, 31.6f, 8f, 27.4f, 38f, 9f, FRAME, WHITE, light);
            fitWall(vc, p, 22.2f, 32.6f, 26.8f, 37.2f, 7.7f, GAUGE, WHITE, light);
            // side pressure gauge and copper lubrication valve stud on the gearbox wall facing the right catwalk (+X)
            box(vc, p, 29.4f, 32.8f, 23.8f, 29.9f, 35.8f, 26.8f, BRASS, DIM_BRASS, light);
            TextureAtlasSprite sideGauge = sprite(GAUGE);
            quad(vc, p, 29.93f, 33.05f, 26.55f, 29.93f, 33.05f, 24.05f,
                    29.93f, 35.55f, 24.05f, 29.93f, 35.55f, 26.55f,
                    sideGauge.getU0(), sideGauge.getV0(), sideGauge.getU1(), sideGauge.getV1(), WHITE, light, 1f, 0f, 0f);
            box(vc, p, 29.4f, 32.0f, 25.05f, 29.75f, 32.8f, 25.55f, COPPER, WHITE, light);
            box(vc, p, 29.4f, 33.5f, 27.05f, 30.15f, 34.2f, 27.75f, COPPER, WHITE, light);
            box(vc, p, 30.15f, 33.35f, 26.9f, 30.55f, 34.35f, 27.9f, BRASS, LIGHT_BRASS, light);
        }
    }

    /** Moving pumpjack parts: crank wheel, counterweight, pitman arm, nodding walking beam with horse head, rod, and piston. */
    private static void renderPumpjack(VertexConsumer vc, PoseStack pose, MultiBufferSource buffers, RenderType solid,
                                       JarWholeRenderer.Meshes meshes, int light, float time, boolean on) {
        PoseStack.Pose p = pose.last();
        float crank = on ? time * 0.075f : 0.6f;
        float tailRise = CRANK_RADIUS * Mth.sin(crank);
        float beamAngle = (float) Math.atan2(tailRise, TAIL_ARM);

        // crank wheel and baked brass counterweight lobe on the front of the gearbox
        MachineParts.wheelZ(vc, pose, CRANK_X, CRANK_Y, CRANK_Z, 4f, crank * Mth.RAD_TO_DEG, light);
        pose.pushPose();
        pose.translate(CRANK_X * PIXEL, CRANK_Y * PIXEL, (CRANK_Z - 1f) * PIXEL);
        pose.mulPose(Axis.ZP.rotation(crank));
        meshes.gigaCounterweight().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();

        // pitman arm linking crank pin to walking beam tail
        float pinX = CRANK_X + CRANK_RADIUS * Mth.cos(crank);
        float pinY = CRANK_Y + CRANK_RADIUS * Mth.sin(crank);
        float pinZ = CRANK_Z - 0.6f;
        float tailX = BEAM_PIVOT_X + TAIL_ARM * Mth.cos(beamAngle);
        float tailY = BEAM_PIVOT_Y + TAIL_ARM * Mth.sin(beamAngle);
        limb(vc, pose, pinX, pinY, pinZ, tailX, tailY, 19.6f, 0.9f, BRASS, light);
        box(vc, p, pinX - 0.7f, pinY - 0.7f, pinZ - 0.9f, pinX + 0.7f, pinY + 0.7f, pinZ + 0.5f, DARK, WHITE, light);

        // baked walking beam, snowy ridge, saddle hub, and curved brass horse head
        pose.pushPose();
        pose.translate(BEAM_PIVOT_X * PIXEL, BEAM_PIVOT_Y * PIXEL, 16f * PIXEL);
        pose.mulPose(Axis.ZP.rotation(beamAngle));
        meshes.gigaWalkingBeam().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();

        // polished rod and submerged piston hanging straight down from the horse head into the tank
        float rodTop = BEAM_PIVOT_Y - HEAD_ARM * Mth.sin(beamAngle) - 5.4f;
        float rodX = BEAM_PIVOT_X - HEAD_ARM - 1.4f;
        box(vc, p, rodX - 0.45f, rodTop - 44f, 15.55f, rodX + 0.45f, rodTop, 16.45f, BRASS, LIGHT_BRASS, light);
        box(vc, p, rodX - 2.2f, rodTop - 47.4f, 13.8f, rodX + 2.2f, rodTop - 44f, 18.2f, FRAME, WHITE, light);
    }

    /** Three copper golems: valve tender on the left catwalk, gauge watcher on the deck, and ladder climber on the right. */
    private static void renderCrew(PoseStack pose, MultiBufferSource buffers, int light, float time, float turn, boolean on) {
        // at the valve, facing it
        float reach = on ? -1.15f + 0.12f * Mth.sin(turn * Mth.DEG_TO_RAD) : -0.9f;
        SCRATCH_POS.set(-1f * PIXEL, 31.4f * PIXEL, 3.6f * PIXEL);
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, FWD_EAST, UP,
                GOLEM_SCALE, new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0.08f), 1, null,
                new CopperGolemPuppet.Arms(reach, 0.2f, reach, -0.2f, 0.15f * Mth.sin(time * 0.017f)));
        // at the gauge, looking it over and scratching its antenna
        float look = 0.25f * Mth.sin(time * 0.023f);
        SCRATCH_POS.set(24.5f * PIXEL, 31.6f * PIXEL, 3.2f * PIXEL);
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, FWD_SOUTH, UP,
                GOLEM_SCALE, new CopperGolemPuppet.Anim(time * 0.08f, false, false, 0.03f), 2, null,
                new CopperGolemPuppet.Arms(-0.5f + 0.2f * Mth.sin(time * 0.05f), 0.15f, -0.2f, -0.1f, look));
        // right-side station inspector: 7-stage continuous 30s routine (ladder -> catwalk -> gearbox gauge -> logbook -> lower seam)
        renderStationInspector(pose, buffers, light, time);
    }

    /** Multi-stage station inspector routine with smooth transitions across ladder, upper catwalk, gearbox gauge, and plinth seam. */
    private static void renderStationInspector(PoseStack pose, MultiBufferSource buffers, int light, float time) {
        float cycle = (time / INSPECTOR_CYCLE_TICKS) % 1f;
        float x, y, z;
        float yaw = -Mth.HALF_PI;
        float phase = time * 0.1f;
        boolean walking = false;
        float bow = 0f;
        float rightX = -0.45f, rightZ = 0.10f;
        float leftX = -0.45f, leftZ = -0.10f;
        float headYaw = 0f;
        Consumer<PoseStack> heldRight = null;
        Consumer<PoseStack> heldLeft = null;

        if (cycle < 0.20f) {
            // Phase 1 (0.00..0.20): climb up the ladder with alternating hand-over-hand arms and subtle leg climb motion
            float t = cycle / 0.20f;
            float e = smoothstep(t);
            float env = edgeRamp(t, 0.12f);
            float grab = edgeRamp(t, 0.14f);
            float wave = Mth.sin(time * 0.36f);
            float hands = 0.42f * env * wave;
            float baseArm = Mth.lerp(grab, -0.45f, -1.85f);
            x = 33.4f;
            y = Mth.lerp(e, 7.4f, 31.3f);
            z = 19.8f;
            phase = 0.44f * env * wave;
            walking = true;
            bow = 0.04f * env;
            rightX = baseArm + hands;
            leftX = baseArm - hands;
        } else if (cycle < 0.26f) {
            // Phase 2 (0.20..0.26): step smoothly off the ladder top onto the grated catwalk landing facing the gearbox gauge
            float t = (cycle - 0.20f) / 0.06f;
            float e = smoothstep(t);
            x = Mth.lerp(e, 33.4f, 32.8f) + 0.55f * Mth.sin(e * Mth.PI);
            y = 31.3f;
            z = Mth.lerp(e, 19.8f, 25.4f);
            yaw = -Mth.HALF_PI + 1.25f * Mth.sin(e * Mth.PI);
            walking = true;
            phase = t * Mth.TWO_PI * 2f;
            float armSwing = 0.35f * Mth.sin(phase);
            rightX = -0.45f - armSwing;
            leftX = -0.45f + armSwing;
        } else if (cycle < 0.46f) {
            // Phase 3 (0.26..0.46): inspect gearbox side gauge & ratchet copper lubrication fitting while glancing at counterweight
            float t = (cycle - 0.26f) / 0.20f;
            float env = edgeRamp(t, 0.12f);
            float sub = smoothstep(Mth.clamp((t - 0.50f) / 0.10f, 0f, 1f));
            float ratchet = Mth.sin(time * 0.72f);
            float tap = Math.max(0f, Mth.sin(time * 0.85f));
            float workRightX = Mth.lerp(sub, -1.25f + 0.30f * ratchet, -1.35f - 0.18f * tap);
            float workRightZ = Mth.lerp(sub, 0.18f, 0.08f);
            float workLeftX = Mth.lerp(sub, -0.85f, -0.55f);
            float glance = Mth.lerp(sub, 0.12f + 0.08f * Mth.sin(time * 0.25f), -0.22f + 0.28f * Mth.sin(time * 0.09f));
            x = 32.8f;
            y = 31.3f;
            z = 25.4f;
            bow = 0.22f * env;
            rightX = Mth.lerp(env, -0.45f, workRightX);
            rightZ = Mth.lerp(env, 0.10f, workRightZ);
            leftX = Mth.lerp(env, -0.45f, workLeftX);
            headYaw = glance * env;
            if (t > 0.03f && t < 0.97f) {
                heldRight = held(WRENCH_STACK.get(), 0.36f, 90f, light, buffers);
            }
        } else if (cycle < 0.64f) {
            // Phase 4 (0.46..0.64): check Cryo-Source tank level and jot readings into the open shift logbook
            float t = (cycle - 0.46f) / 0.18f;
            float move = smoothstep(Mth.clamp(t / 0.16f, 0f, 1f));
            x = Mth.lerp(move, 32.8f, 32.6f);
            y = 31.3f;
            z = Mth.lerp(move, 25.4f, 23.2f);
            yaw = Mth.lerp(move, -Mth.HALF_PI, INSPECTOR_NW_YAW);
            if (t < 0.16f) {
                walking = true;
                phase = (t / 0.16f) * Mth.TWO_PI;
                float armSwing = 0.28f * Mth.sin(phase);
                rightX = -0.45f - armSwing;
                leftX = -0.45f + armSwing;
            } else {
                float wt = (t - 0.16f) / 0.84f;
                float workEnv = edgeRamp(wt, 0.14f);
                float jot = Mth.sin(time * 0.65f);
                float nod = Mth.sin(time * 0.16f);
                bow = (0.14f + 0.07f * nod) * workEnv;
                rightX = Mth.lerp(workEnv, -0.45f, -1.05f + 0.14f * jot);
                rightZ = Mth.lerp(workEnv, 0.10f, 0.24f + 0.08f * Mth.cos(time * 0.50f));
                leftX = Mth.lerp(workEnv, -0.45f, -1.08f);
                leftZ = Mth.lerp(workEnv, -0.10f, -0.22f);
                headYaw = 0.28f * workEnv * Mth.sin(time * 0.08f);
                if (wt > 0.02f && wt < 0.97f) {
                    heldLeft = held(LOGBOOK_STACK.get(), 0.35f, 0f, light, buffers);
                }
            }
        } else if (cycle < 0.70f) {
            // Phase 5 (0.64..0.70): walk smoothly back to the open ladder hatch
            float t = (cycle - 0.64f) / 0.06f;
            float e = smoothstep(t);
            x = Mth.lerp(e, 32.6f, 33.4f) + 0.55f * Mth.sin(e * Mth.PI);
            y = 31.3f;
            z = Mth.lerp(e, 23.2f, 19.8f);
            yaw = Mth.lerp(e, INSPECTOR_NW_YAW, -Mth.HALF_PI) - 0.85f * Mth.sin(e * Mth.PI);
            walking = true;
            phase = t * Mth.TWO_PI * 2f;
            float armSwing = 0.35f * Mth.sin(phase);
            rightX = -0.45f - armSwing;
            leftX = -0.45f + armSwing;
        } else if (cycle < 0.88f) {
            // Phase 6 (0.70..0.88): climb smoothly down the ladder
            float t = (cycle - 0.70f) / 0.18f;
            float e = smoothstep(t);
            float env = edgeRamp(t, 0.12f);
            float grab = edgeRamp(t, 0.14f);
            float wave = Mth.sin(-time * 0.36f);
            float hands = 0.42f * env * wave;
            float baseArm = Mth.lerp(grab, -0.45f, -1.85f);
            x = 33.4f;
            y = Mth.lerp(e, 31.3f, 7.4f);
            z = 19.8f;
            phase = 0.44f * env * wave;
            walking = true;
            bow = 0.04f * env;
            rightX = baseArm + hands;
            leftX = baseArm - hands;
        } else {
            // Phase 7 (0.88..1.00): brush frost off lower glass seam & inspect the glowing cyan plinth sight-tube
            float t = (cycle - 0.88f) / 0.12f;
            float env = edgeRamp(t, 0.18f);
            float sweep = Mth.sin(time * 0.55f);
            x = Mth.lerp(env, 33.4f, 33.2f);
            y = 7.4f;
            z = 19.8f;
            bow = 0.26f * env;
            rightX = Mth.lerp(env, -0.45f, -1.05f + 0.24f * sweep);
            rightZ = Mth.lerp(env, 0.10f, 0.16f + 0.22f * Mth.cos(time * 0.55f));
            leftX = Mth.lerp(env, -0.45f, -0.55f);
            headYaw = 0.22f * env * Mth.sin(time * 0.18f);
            if (t > 0.04f && t < 0.96f) {
                heldRight = held(BRUSH_STACK.get(), 0.36f, 90f, light, buffers);
            }
        }

        SCRATCH_POS.set(x * PIXEL, y * PIXEL, z * PIXEL);
        SCRATCH_FWD.set(Mth.sin(yaw), 0f, Mth.cos(yaw));
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, SCRATCH_FWD, UP,
                GOLEM_SCALE, new CopperGolemPuppet.Anim(phase, walking, false, bow), 0, null,
                new CopperGolemPuppet.Arms(rightX, rightZ, leftX, leftZ, headYaw, heldRight, heldLeft));
    }

    private static float edgeRamp(float t, float margin) {
        if (t < margin) {
            return smoothstep(t / margin);
        }
        if (t > 1f - margin) {
            return smoothstep((1f - t) / margin);
        }
        return 1f;
    }

    private static Consumer<PoseStack> held(ItemStack stack, float scale, float rotX, int light, MultiBufferSource buffers) {
        return hp -> {
            hp.scale(scale, scale, scale);
            if (rotX != 0f) {
                hp.mulPose(Axis.XP.rotationDegrees(rotX));
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, hp, buffers, null, 0);
        };
    }

    /** Translucent Source column and outer glass (glass skipped under shader packs, see {@link JarWholeRenderer}). */
    private static void renderFluidAndGlass(PoseStack pose, MultiBufferSource buffers, float fill, float ambient) {
        boolean pack = JarWholeRenderer.shaderPackActive();
        VertexConsumer tv = buffers.getBuffer(JarWholeRenderer.clearType(pack));
        PoseStack.Pose t = pose.last();
        if (fill > 0.002f) {
            box(tv, t, 3.1f, TANK_BOTTOM, 3.1f, 28.9f, TANK_BOTTOM + (TANK_TOP - TANK_BOTTOM) * fill, 28.9f,
                    CRYO, 0xC8FFFFFF, LightTexture.FULL_BRIGHT);
        }
        if (!pack) {
            int glass = 0x90000000 | ((int) (0xE8 * ambient) << 16) | ((int) (0xF8 * ambient) << 8) | (int) (0xFF * ambient);
            box(tv, t, 2.6f, 8.23f, 2.6f, 29.4f, 26.77f, 29.4f, GLASS, glass, LightTexture.FULL_BRIGHT);
        }
    }

    private static Vector3f lerpLeg(float[] foot, float[] top, float y0, float y1, float k) {
        return new Vector3f(Mth.lerp(k, foot[0], top[0]), Mth.lerp(k, y0, y1), Mth.lerp(k, foot[1], top[1]));
    }
}
