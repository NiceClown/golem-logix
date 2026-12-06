package com.golemlogix.client;

import com.golemlogix.blockentity.PatternEncoderBlockEntity;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Dynamic renderer for the Copper Punch Card Encoder ({@code golem_logix:pattern_encoder}):
 * <ul>
 *   <li>Upper-rear bay: miniature copper golem turning the rotating brass crank wheel + inner rear brass gear.</li>
 *   <li>Lower-left bay: rotating brass drive gear in the iron alcove frame.</li>
 *   <li>Sloped desk: rotating engraved brass runic carriage roller, feeding copper punch card (blank or perforated),
 *       and sweeping analog brass dial gauge needle.</li>
 *   <li>Lower front rail: 8 mechanical copper/brass punch keys tapping smoothly during activity.</li>
 * </ul>
 */
public class PatternEncoderRenderer extends LegacyBer<PatternEncoderBlockEntity> {
    private static final Identifier COPPER = modBlock("enc_copper");
    private static final Identifier BRASS = modBlock("enc_brass");
    private static final Identifier IRON = modBlock("enc_iron");
    private static final Identifier KEYCAP = modBlock("enc_keycap");
    private static final Identifier ROLLER = modBlock("enc_roller_runes");
    private static final Identifier ROLLER_GLOW = modBlock("enc_roller_runes_glow");
    private static final Identifier CARD_PUNCHED = modBlock("enc_punch_card");
    private static final Identifier CARD_BLANK = modBlock("enc_punch_card_blank");

    private static final int WHITE = 0xFFFFFFFF;
    private static final float SLOPE_PIVOT_X = 8.0f, SLOPE_PIVOT_Y = 5.8f, SLOPE_PIVOT_Z = 4.4f;
    private static final float SLOPE_DEG = -45f;

    private static final float CRANK_X = 4.25f, CRANK_Y = 10.35f, CRANK_Z = 7.75f;
    private static final float INNER_GEAR_X = 11.80f, INNER_GEAR_Y = 10.65f, INNER_GEAR_Z = 10.80f;
    private static final float SIDE_GEAR_X = 14.02f, SIDE_GEAR_Y = 4.55f, SIDE_GEAR_Z = 9.40f;
    private static final float ROLLER_X = 8.00f, ROLLER_Y = 8.67f, ROLLER_Z = 5.53f;
    private static final float DIAL_X = 3.85f, DIAL_Y = 6.43f, DIAL_Z = 2.55f;

    private static final Vector3f GOLEM_POS = new Vector3f(7.20f * PIXEL, 7.90f * PIXEL, 8.70f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(-0.82f, 0f, -0.57f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private static final double DETAIL_SIGHT_SQ = 28.0 * 28.0;

    private record Meshes(int atlasEpoch,
                          BerBuffers.Baked punchKey,
                          BerBuffers.Baked carriageRoller,
                          BerBuffers.Baked carriageRollerGlow,
                          BerBuffers.Baked crankWheel,
                          BerBuffers.Baked sideGear,
                          BerBuffers.Baked innerGear,
                          BerBuffers.Baked dialNeedle,
                          BerBuffers.Baked punchedCard,
                          BerBuffers.Baked blankCard) {
    }

    private static Meshes meshes;

    public PatternEncoderRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void clearBaked() {
        meshes = null;
    }

    @Override
    public int getViewDistance() {
        return 40;
    }

    @Override
    public AABB getRenderBoundingBox(PatternEncoderBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.1);
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    BerBuffers.bake(PatternEncoderRenderer::bakePunchKey),
                    BerBuffers.bake(PatternEncoderRenderer::bakeCarriageRoller),
                    BerBuffers.bake(PatternEncoderRenderer::bakeCarriageRollerGlow),
                    BerBuffers.bake(PatternEncoderRenderer::bakeCrankWheel),
                    BerBuffers.bake((vc, p) -> bakeGear(vc, p, 1.85f, 0.22f, 10)),
                    BerBuffers.bake((vc, p) -> bakeGear(vc, p, 1.55f, 0.20f, 8)),
                    BerBuffers.bake(PatternEncoderRenderer::bakeDialNeedle),
                    BerBuffers.bake((vc, p) -> bakePunchCard(vc, p, CARD_PUNCHED)),
                    BerBuffers.bake((vc, p) -> bakePunchCard(vc, p, CARD_BLANK))
            );
        }
        return meshes;
    }

    private static void bakePunchKey(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite copper = sprite(COPPER);
        TextureAtlasSprite cap = sprite(KEYCAP);
        // Brass vertical stem (nested cleanly inside static collar y=2.10..2.65 at rest y=2.70)
        box(vc, p, -0.18f, -0.35f, -0.18f, 0.18f, 0.55f, 0.18f, brass, WHITE, 0);
        // Copper keycap base body
        box(vc, p, -0.52f, 0.55f, -0.52f, 0.52f, 0.855f, 0.52f, copper, WHITE, 0);
        // Full-UV stamped copper keycap top plate (0.025 px above base body, zero Z-fighting)
        quad(vc, p,
                -0.52f, 0.88f, 0.52f,
                0.52f, 0.88f, 0.52f,
                0.52f, 0.88f, -0.52f,
                -0.52f, 0.88f, -0.52f,
                cap.getU0(), cap.getV0(), cap.getU1(), cap.getV1(), WHITE, 0, 0f, 1f, 0f);
    }

    private static void bakeCarriageRoller(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        TextureAtlasSprite runes = sprite(ROLLER);
        PoseStack.Pose p = pose.last();
        // Central iron axle docking into cheek brackets
        box(vc, p, -2.75f, -0.22f, -0.22f, 2.75f, 0.22f, 0.22f, iron, WHITE, 0);
        // End brass flange collars
        box(vc, p, -2.60f, -0.92f, -0.92f, -2.38f, 0.92f, 0.92f, brass, WHITE, 0);
        box(vc, p, 2.38f, -0.92f, -0.92f, 2.60f, 0.92f, 0.92f, brass, WHITE, 0);
        // 8-sided engraved brass roller barrel (alternating X inset avoids coplanar end flicker)
        for (int i = 0; i < 8; i++) {
            float dx = (i % 2 == 0) ? 0f : 0.025f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(i * 45f));
            PoseStack.Pose sp = pose.last();
            box(vc, sp, -2.37f + dx, 0.42f, -0.34f, 2.37f - dx, 0.82f, 0.34f, brass, WHITE, 0);
            quad(vc, sp,
                    -2.34f + dx, 0.845f, 0.32f,
                    2.34f - dx, 0.845f, 0.32f,
                    2.34f - dx, 0.845f, -0.32f,
                    -2.34f + dx, 0.845f, -0.32f,
                    runes.getU0(), runes.getV0(), runes.getU1(), runes.getV1(), WHITE, 0, 0f, 1f, 0f);
            pose.popPose();
        }
    }

    private static void bakeCarriageRollerGlow(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite glow = sprite(ROLLER_GLOW);
        for (int i = 0; i < 8; i++) {
            float dx = (i % 2 == 0) ? 0f : 0.025f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(i * 45f));
            quad(vc, pose.last(),
                    -2.34f + dx, 0.868f, 0.32f,
                    2.34f - dx, 0.868f, 0.32f,
                    2.34f - dx, 0.868f, -0.32f,
                    -2.34f + dx, 0.868f, -0.32f,
                    glow.getU0(), glow.getV0(), glow.getU1(), glow.getV1(),
                    WHITE, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
            pose.popPose();
        }
    }

    private static void bakeCrankWheel(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        // Axle extending -X into bearing stand + central iron hub
        box(vc, pose.last(), -0.85f, -0.20f, -0.20f, 0.28f, 0.20f, 0.20f, iron, WHITE, 0);
        box(vc, pose.last(), -0.26f, -0.38f, -0.38f, 0.26f, 0.38f, 0.38f, brass, WHITE, 0);
        // 8-segment outer brass wheel rim + 4 spokes (alternating X inset avoids overlap flicker)
        for (int i = 0; i < 8; i++) {
            float dx = (i % 2 == 0) ? 0f : 0.03f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(i * 45f));
            box(vc, pose.last(), -0.20f + dx, 1.18f, -0.58f, 0.20f - dx, 1.56f, 0.58f, brass, WHITE, 0);
            if (i % 2 == 0) {
                box(vc, pose.last(), -0.14f, 0.38f, -0.14f, 0.14f, 1.18f, 0.14f, brass, WHITE, 0);
            }
            pose.popPose();
        }
        // Protruding brass crank handle pin on +X face toward the golem
        box(vc, pose.last(), 0.20f, 1.12f, -0.16f, 0.84f, 1.44f, 0.16f, brass, WHITE, 0);
        box(vc, pose.last(), 0.72f, 1.08f, -0.20f, 0.90f, 1.48f, 0.20f, iron, WHITE, 0);
    }

    private static void bakeGear(VertexConsumer vc, PoseStack pose, float radius, float halfThick, int teeth) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        // Hub & axle
        box(vc, pose.last(), -halfThick - 0.10f, -0.32f, -0.32f, halfThick + 0.10f, 0.32f, 0.32f, iron, WHITE, 0);
        box(vc, pose.last(), -halfThick, -radius * 0.72f, -radius * 0.72f, halfThick, radius * 0.72f, radius * 0.72f, brass, WHITE, 0);
        float step = 360f / teeth;
        for (int i = 0; i < teeth; i++) {
            float dx = (i % 2 == 0) ? 0.02f : 0.045f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(i * step));
            box(vc, pose.last(), -halfThick + dx, radius * 0.70f, -0.20f, halfThick - dx, radius + 0.24f, 0.20f, brass, WHITE, 0);
            pose.popPose();
        }
    }

    private static void bakeDialNeedle(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite iron = sprite(IRON);
        TextureAtlasSprite brass = sprite(BRASS);
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.09f, -0.02f, -0.88f, 0.09f, 0.04f, 0.18f, iron, WHITE, 0);
        box(vc, p, -0.15f, -0.02f, -0.15f, 0.15f, 0.06f, 0.15f, brass, WHITE, 0);
    }

    private static void bakePunchCard(VertexConsumer vc, PoseStack pose, Identifier cardTex) {
        TextureAtlasSprite card = sprite(cardTex);
        TextureAtlasSprite copper = sprite(COPPER);
        PoseStack.Pose p = pose.last();
        // Thin copper card sheet lying above sloped bed & frost slit (y_pre=5.98..6.06)
        box(vc, p, 6.25f, 5.98f, 2.05f, 9.75f, 6.04f, 6.75f, copper, WHITE, 0);
        // Full-UV card top surface (0.022 px above base sheet, zero Z-fighting)
        quad(vc, p,
                6.25f, 6.062f, 6.75f,
                9.75f, 6.062f, 6.75f,
                9.75f, 6.062f, 2.05f,
                6.25f, 6.062f, 2.05f,
                card.getU0(), card.getV0(), card.getU1(), card.getV1(), WHITE, 0, 0f, 1f, 0f);
    }

    @Override
    public void render(PatternEncoderBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        BlockState state = be.getBlockState();
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        long now = level.getGameTime();
        float time = (now % 72000L) + partialTick;
        int frontLight = MachineParts.frontLight(level, be.getBlockPos(), facing);

        boolean hasIn = be.clientHasInputCard();
        boolean hasOut = be.clientHasOutputCard();
        boolean active = hasIn || hasOut;
        float targetNeedleDeg = switch (be.clientMode()) {
            case 0 -> 48f;
            case 1 -> -48f;
            case 2 -> 16f;
            default -> -16f;
        };

        if (be.clientAnimTick != now) {
            long delta = be.clientAnimTick == Long.MIN_VALUE ? 10L : Math.min(10L, Math.max(1L, now - be.clientAnimTick));
            if (be.clientAnimTick == Long.MIN_VALUE) {
                be.clientActiveMix = active ? 1f : 0f;
                be.clientDialNeedle = targetNeedleDeg;
                be.clientPrevHasOut = hasOut;
            } else {
                float speed = active ? 3.2f : 0.45f;
                if (be.clientStampBurst > 0f) {
                    speed += 5.5f * be.clientStampBurst;
                    be.clientStampBurst = Math.max(0f, be.clientStampBurst - 0.045f * delta);
                }
                if (hasOut && !be.clientPrevHasOut) {
                    be.clientStampBurst = 1.0f;
                }
                be.clientPrevHasOut = hasOut;
                be.clientCrankAngle = (be.clientCrankAngle + speed * delta) % 360f;
                be.clientActiveMix += ((active ? 1f : 0f) - be.clientActiveMix) * Math.min(1f, 0.18f * delta);
                be.clientDialNeedle += (targetNeedleDeg - be.clientDialNeedle) * Math.min(1f, 0.20f * delta);
            }
            be.clientAnimTick = now;
        }

        float crankSpeed = (active ? 3.2f : 0.45f) + 5.5f * be.clientStampBurst;
        float crankDeg = be.clientCrankAngle + crankSpeed * partialTick;
        float crankRad = crankDeg * Mth.DEG_TO_RAD;
        float activeMix = PixelMesh.smoothstep(Mth.clamp(be.clientActiveMix, 0f, 1f));

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();
        boolean showDetail = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < DETAIL_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Miniature copper golem perched in the upper-rear bay turning the crank wheel
        if (showDetail) {
            float crankWave = Mth.sin(crankRad);
            float crankCos = Mth.cos(crankRad);
            float amp = 0.08f + 0.18f * activeMix + 0.14f * be.clientStampBurst;
            CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                    -1.22f + crankWave * amp, 0.08f,
                    -1.18f + crankCos * amp, -0.08f,
                    crankWave * 0.10f
            );
            CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(
                    time * 0.08f, false, false, 0.12f + 0.10f * activeMix + crankCos * 0.06f);
            CopperGolemPuppet.render(pose, buffers, frontLight, GOLEM_POS, GOLEM_FWD, UP, 0.215f, anim, 0, null, arms);
        }

        // 2. Rotating brass crank wheel (upper right bay)
        pose.pushPose();
        pose.translate(CRANK_X * PIXEL, CRANK_Y * PIXEL, CRANK_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(-crankDeg));
        m.crankWheel().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 3. Rotating inner rear brass gear (upper left bay) & lower-left side brass gear
        pose.pushPose();
        pose.translate(INNER_GEAR_X * PIXEL, INNER_GEAR_Y * PIXEL, INNER_GEAR_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(crankDeg * 0.85f));
        m.innerGear().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        pose.pushPose();
        pose.translate(SIDE_GEAR_X * PIXEL, SIDE_GEAR_Y * PIXEL, SIDE_GEAR_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(-crankDeg * 0.75f));
        m.sideGear().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 4. Rotating engraved brass runic carriage roller + glowing cyan runes
        float rollerDeg = crankDeg * 0.60f;
        pose.pushPose();
        pose.translate(ROLLER_X * PIXEL, ROLLER_Y * PIXEL, ROLLER_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(rollerDeg));
        m.carriageRoller().draw(buffers, cutout, pose.last(), frontLight, 0);
        m.carriageRollerGlow().draw(buffers, cutout, pose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
        pose.popPose();

        // 5. Sloped deck widgets: copper punch card (when slotted) + sweeping analog dial needle
        pose.pushPose();
        pose.translate(SLOPE_PIVOT_X * PIXEL, SLOPE_PIVOT_Y * PIXEL, SLOPE_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(SLOPE_DEG));
        pose.translate(-SLOPE_PIVOT_X * PIXEL, -SLOPE_PIVOT_Y * PIXEL, -SLOPE_PIVOT_Z * PIXEL);

        if (hasOut || hasIn) {
            float feedSlide = hasOut ? -0.35f * (1f - be.clientStampBurst) : 0.25f;
            pose.pushPose();
            pose.translate(0f, 0f, feedSlide * PIXEL);
            (hasOut ? m.punchedCard() : m.blankCard()).draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        float dialJitter = active ? Mth.sin(time * 0.35f) * 2.5f : Mth.sin(time * 0.06f) * 1.2f;
        pose.pushPose();
        pose.translate(DIAL_X * PIXEL, DIAL_Y * PIXEL, DIAL_Z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(be.clientDialNeedle + dialJitter));
        m.dialNeedle().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        pose.popPose();

        // 6. 8 mechanical copper/brass punch keys tapping in typewriter wave (only when nearby)
        if (showDetail) {
            float keyTapAmp = 0.06f + 0.14f * activeMix + 0.10f * be.clientStampBurst;
            for (int i = 0; i < 8; i++) {
                float cx = 2.75f + i * 1.50f;
                float wave = Math.max(0f, Mth.sin(time * (0.28f + 0.22f * activeMix) - i * 0.85f));
                float drop = wave * wave * keyTapAmp;
                pose.pushPose();
                pose.translate(cx * PIXEL, (2.70f - drop) * PIXEL, 1.06f * PIXEL);
                m.punchKey().draw(buffers, cutout, pose.last(), frontLight, 0);
                pose.popPose();
            }
        }

        pose.popPose();
    }
}
