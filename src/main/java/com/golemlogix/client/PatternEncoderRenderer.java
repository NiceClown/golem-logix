package com.golemlogix.client;

import com.golemlogix.blockentity.PatternEncoderBlockEntity;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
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

/**
 * Dynamic 16x16 Dark Occult-Victorian renderer for {@code golem_logix:pattern_encoder}:
 * original living {@link CopperGolemPuppet} turning the rear dark-bronze/aged-brass crank wheel under the
 * enclosed booth roof, low roller with glowing cyan runes, thin Copper Punch Card,
 * 4 tapping aged-brass punch keys, and a side cogwheel in the pedestal recess.
 */
public class PatternEncoderRenderer extends LegacyBer<PatternEncoderBlockEntity> {
    private static final Identifier ROLLER_TEX  = modBlock("enc16_roller");
    private static final Identifier ROLLER_GLOW = modBlock("enc16_roller_glow");
    private static final Identifier CARD_TEX    = modBlock("enc16_card");
    private static final Identifier BRONZE_TEX  = modBlock("cm16_bronze");
    private static final Identifier BRASS_TEX   = modBlock("cm16_aged_brass");
    private static final Identifier IRON_TEX    = modBlock("j16_iron");

    private static final int WHITE = 0xFFFFFFFF;

    private static final Vector3f GOLEM_POS = new Vector3f(8.6f * PIXEL, 8.55f * PIXEL, 10.95f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(-0.72f, 0f, -0.70f);
    private static final Vector3f UP        = new Vector3f(0f, 1f, 0f);

    private static final float CRANK_X = 5.35f, CRANK_Y = 10.4f, CRANK_Z = 10.1f;
    private static final float SIDE_GEAR_X = 15.0f, SIDE_GEAR_Y = 3.5f, SIDE_GEAR_Z = 9.5f;
    private static final float ROLLER_X = 8.0f, ROLLER_Y = 9.25f, ROLLER_Z = 6.7f;
    private static final float[] KEY_X = {3.0f, 6.0f, 10.0f, 13.0f};

    private static final Direction[] DIRS = Direction.values();
    private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();

    private record Meshes(int atlasEpoch,
                          BerBuffers.Baked crankWheel,
                          BerBuffers.Baked sideGear,
                          BerBuffers.Baked roller,
                          BerBuffers.Baked rollerGlow,
                          BerBuffers.Baked punchCard,
                          BerBuffers.Baked punchKey) {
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
                    BerBuffers.bake((vc, p) -> bakeCogwheelX(vc, p, BRASS_TEX, IRON_TEX, 1.96f, 0.86f)),
                    BerBuffers.bake((vc, p) -> bakeCogwheelX(vc, p, BRONZE_TEX, IRON_TEX, 2.2f, 1.0f)),
                    BerBuffers.bake(PatternEncoderRenderer::bakeRoller),
                    BerBuffers.bake(PatternEncoderRenderer::bakeRollerGlow),
                    BerBuffers.bake(PatternEncoderRenderer::bakePunchCard),
                    BerBuffers.bake(PatternEncoderRenderer::bakePunchKey)
            );
        }
        return meshes;
    }

    private static void bakeCogwheelX(VertexConsumer vc, PoseStack pose, Identifier toothTex, Identifier hubTex,
                                      float outerRadiusPx, float thicknessPx) {
        float halfT = thicknessPx * 0.5f;
        float coreR = Math.max(1.0f, outerRadiusPx - 0.8f);
        box(vc, pose.last(), -halfT - 0.085f, -coreR, -coreR, halfT + 0.085f, coreR, coreR, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT, -0.75f, -outerRadiusPx, halfT, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.02f, -outerRadiusPx, -0.75f, halfT - 0.02f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(45f));
        box(vc, pose.last(), -halfT + 0.04f, -0.75f, -outerRadiusPx, halfT - 0.04f, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.06f, -outerRadiusPx, -0.75f, halfT - 0.06f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.popPose();
        box(vc, pose.last(), -(halfT + 0.25f), -1.0f, -1.0f, halfT + 0.25f, 1.0f, 1.0f, hubTex, WHITE, 0);
    }

    private static void bakeRoller(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -3.5f, -0.5f, -0.5f, 3.5f, 0.5f, 0.5f, IRON_TEX, WHITE, 0);
        box(vc, p, -3.0f, -1.0f, -1.0f, 3.0f, 1.0f, 1.0f, ROLLER_TEX, WHITE, 0);
    }

    private static void bakeRollerGlow(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -3.01f, -1.03f, -1.03f, 3.01f, 1.03f, 1.03f,
                ROLLER_GLOW, WHITE, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void bakePunchCard(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -3.0f, 0.0f, -2.0f, 3.0f, 1.0f, 2.0f, CARD_TEX, WHITE, 0);
    }

    private static void bakePunchKey(VertexConsumer vc, PoseStack pose) {
        box(vc, pose.last(), -1.0f, 0.0f, -1.0f, 1.0f, 1.0f, 1.0f, BRASS_TEX, WHITE, 0);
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
        int frontLight = frontLight(level, be.getBlockPos(), facing);

        boolean hasIn = be.clientHasInputCard();
        boolean hasOut = be.clientHasOutputCard();
        boolean active = hasIn || hasOut;

        if (be.clientAnimTick != now) {
            long delta = be.clientAnimTick == Long.MIN_VALUE ? 10L : Math.min(10L, Math.max(1L, now - be.clientAnimTick));
            if (be.clientAnimTick == Long.MIN_VALUE) {
                be.clientActiveMix = active ? 1f : 0f;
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
            }
            be.clientAnimTick = now;
        }

        float crankSpeed = (active ? 3.2f : 0.45f) + 5.5f * be.clientStampBurst;
        float crankDeg = be.clientCrankAngle + crankSpeed * partialTick;
        float crankRad = crankDeg * Mth.DEG_TO_RAD;
        float activeMix = PixelMesh.smoothstep(Mth.clamp(be.clientActiveMix, 0f, 1f));

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Original living CopperGolemPuppet perched in the upper-rear bay turning the crank wheel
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
        CopperGolemPuppet.render(pose, buffers, frontLight, GOLEM_POS, GOLEM_FWD, UP, 0.249f, anim, 0, null, arms);

        // 2. Chunky 1px-thick aged-brass crank wheel in upper-rear alcove
        pose.pushPose();
        pose.translate(CRANK_X * PIXEL, CRANK_Y * PIXEL, CRANK_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(-crankDeg));
        m.crankWheel().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 3. Chunky dark-bronze side cogwheel in lower-left pedestal recess
        pose.pushPose();
        pose.translate(SIDE_GEAR_X * PIXEL, SIDE_GEAR_Y * PIXEL, SIDE_GEAR_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(-crankDeg * 0.75f));
        m.sideGear().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 4. Chunky 6x2x2 horizontal runic carriage roller + glowing cyan runes
        pose.pushPose();
        // Keep the crank operator in sight above the roller, even from the front.
        pose.translate(ROLLER_X * PIXEL, (ROLLER_Y - 0.23f * be.clientStampBurst) * PIXEL, ROLLER_Z * PIXEL);
        pose.scale(1f, 0.585f, 0.585f);
        pose.mulPose(Axis.XP.rotationDegrees(crankDeg * 0.60f));
        m.roller().draw(buffers, cutout, pose.last(), frontLight, 0);
        m.rollerGlow().draw(buffers, cutout, pose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
        pose.popPose();

        // 5. Chunky 6x1x4 Copper Punch Card when a card is slotted or encoding
        if (hasIn || hasOut) {
            float slideZ = hasOut ? (3.2f - 0.8f * (1f - be.clientStampBurst)) : 4.2f;
            pose.pushPose();
            pose.translate(8.0f * PIXEL, 8.03f * PIXEL, slideZ * PIXEL);
            pose.scale(1f, 0.31f, 1f);
            m.punchCard().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        // 6. 4 chunky 2x1x2 aged-brass punch keys tapping along the front rail
        float tapAmp = 0.14f + 0.30f * activeMix + 0.20f * be.clientStampBurst;
        float tapFreq = 0.28f + 0.24f * activeMix;
        for (int i = 0; i < KEY_X.length; i++) {
            float wave = Math.max(0f, Mth.sin(time * tapFreq - i * 1.35f));
            float drop = wave * wave * tapAmp;
            pose.pushPose();
            pose.translate(KEY_X[i] * PIXEL, (4.0f - drop) * PIXEL, 1.0f * PIXEL);
            m.punchKey().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        pose.popPose();
    }

    private static int frontLight(Level level, BlockPos pos, Direction facing) {
        int self = LevelRenderer.getLightCoords(level, pos);
        int block = LightCoordsUtil.block(self), sky = LightCoordsUtil.sky(self);
        Direction back = facing.getOpposite();
        for (Direction d : DIRS) {
            if (d != back) {
                LIGHT_POS.setWithOffset(pos, d);
                int c = LevelRenderer.getLightCoords(level, LIGHT_POS);
                block = Math.max(block, LightCoordsUtil.block(c));
                sky = Math.max(sky, LightCoordsUtil.sky(c));
            }
        }
        return LightCoordsUtil.pack(block, sky);
    }
}
