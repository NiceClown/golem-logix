package com.golemlogix.client;

import com.golemlogix.blockentity.SecurityTerminalBlockEntity;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Dynamic renderer for the Gatekeeper's Brass Vault Booth ({@code golem_logix:security_terminal}):
 * <ul>
 *     <li>Upper arched booth: miniature copper golem watchman wearing an iron helm + cyan monocle and holding a brass key,
 *     gently scanning or tracking the nearest player in front of the booth.</li>
 *     <li>Lower front left: rotating 3D brass vault combination wheel.</li>
 *     <li>Lower front center: protruding engraved copper identity punch card when {@code clientCardCount > 0}.</li>
 *     <li>Lower front right: physical crimson/emerald iron semaphore flip-flags (cleanly flips between unlocked &amp; secured).</li>
 * </ul>
 */
public class SecurityTerminalRenderer extends LegacyBer<SecurityTerminalBlockEntity> {
    private static final Identifier COPPER = modBlock("sec_copper");
    private static final Identifier BRASS = modBlock("sec_brass");
    private static final Identifier IRON = modBlock("sec_iron");
    private static final Identifier GEM = modBlock("sec_top_gem");
    private static final Identifier FLAG_RED = modBlock("sec_flag_red");
    private static final Identifier FLAG_GREEN = modBlock("sec_flag_green");

    private static final int WHITE = 0xFFFFFFFF;
    private static final float PLAYER_TRACK_RANGE = 10.0f;
    private static final float MAX_HEAD_YAW_RAD = 0.65f;

    /** Miniature golem watchman inside the upper arched booth (NORTH orientation, pixels). */
    private static final Vector3f GOLEM_POS = new Vector3f(8.15f * PIXEL, 6.45f * PIXEL, 4.95f * PIXEL);
    private static final Vector3f GOLEM_FWD = new Vector3f(0f, 0f, -1f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    /** Lower-front widget centers (NORTH orientation, pixels). */
    private static final float DIAL_X = 12.20f, DIAL_Y = 3.60f, DIAL_Z = 0.88f;
    private static final float CARD_X = 8.05f, CARD_Y = 3.55f, CARD_Z = 1.10f;
    private static final float FLAG_HINGE_X = 4.85f, FLAG_HINGE_Z = 0.92f;
    private static final float RED_FLAG_Y = 4.35f, GREEN_FLAG_Y = 2.75f;

    private static final double CREW_SIGHT_SQ = 28.0 * 28.0;

    private record Meshes(int atlasEpoch,
                          BerBuffers.Baked watchmanHelm,
                          BerBuffers.Baked watchmanMonocle,
                          BerBuffers.Baked brassKey,
                          BerBuffers.Baked vaultDial,
                          BerBuffers.Baked punchCard,
                          BerBuffers.Baked flagRed,
                          BerBuffers.Baked flagGreen) {
    }

    private static Meshes meshes;

    public SecurityTerminalRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void clearBaked() {
        meshes = null;
    }

    @Override
    public int getViewDistance() {
        return 36;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    BerBuffers.bake(SecurityTerminalRenderer::bakeWatchmanHelm),
                    BerBuffers.bake(SecurityTerminalRenderer::bakeWatchmanMonocle),
                    BerBuffers.bake(SecurityTerminalRenderer::bakeBrassKey),
                    BerBuffers.bake(SecurityTerminalRenderer::bakeVaultDial),
                    BerBuffers.bake(SecurityTerminalRenderer::bakePunchCard),
                    BerBuffers.bake((vc, p) -> bakeSemaphoreFlag(vc, p, FLAG_RED)),
                    BerBuffers.bake((vc, p) -> bakeSemaphoreFlag(vc, p, FLAG_GREEN))
            );
        }
        return meshes;
    }

    private static void bakeWatchmanHelm(VertexConsumer vc, PoseStack pose) {
        // Head ModelPart frame: Y down, face -Z, head box [-4..4, -5..0, -5..5]
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite iron = sprite(IRON);
        TextureAtlasSprite brass = sprite(BRASS);
        // Wrought-iron dome & strictly disjoint brow brim
        box(vc, p, -4.45f, -5.55f, -5.45f, 4.45f, -3.15f, 5.45f, iron, WHITE, 0);
        box(vc, p, -4.65f, -3.15f, -5.85f, 4.65f, -2.50f, -5.15f, iron, WHITE, 0);
        // Brass central crest ridge & front nose-bridge guard
        box(vc, p, -1.15f, -5.95f, -5.55f, 1.15f, -5.55f, 5.55f, brass, WHITE, 0);
        box(vc, p, -1.15f, -5.55f, -5.85f, 1.15f, -2.50f, -5.45f, brass, WHITE, 0);
    }

    private static void bakeWatchmanMonocle(VertexConsumer vc, PoseStack pose) {
        // Viewer's right eye (+X in head ModelPart frame)
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite gem = sprite(GEM);
        // Brass octagonal monocle rim (4 disjoint bars)
        box(vc, p, 1.25f, -2.65f, -5.75f, 3.85f, -2.35f, -5.20f, brass, WHITE, 0);
        box(vc, p, 1.25f, -0.65f, -5.75f, 3.85f, -0.35f, -5.20f, brass, WHITE, 0);
        box(vc, p, 1.25f, -2.35f, -5.75f, 1.55f, -0.65f, -5.20f, brass, WHITE, 0);
        box(vc, p, 3.55f, -2.35f, -5.75f, 3.85f, -0.65f, -5.20f, brass, WHITE, 0);
        // Glowing cyan lens strictly inside frame
        box(vc, p, 1.55f, -2.35f, -5.60f, 3.55f, -0.65f, -5.35f, gem, WHITE, LightCoordsUtil.FULL_BRIGHT);
        // Tiny brass chain drop on cheek
        box(vc, p, 3.60f, -0.35f, -5.60f, 3.95f, 0.55f, -5.25f, brass, WHITE, 0);
    }

    private static void bakeBrassKey(VertexConsumer vc, PoseStack pose) {
        // Held in golem right hand frame (-Z points upward/forward out of raised arm)
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brass = sprite(BRASS);
        // Shaft
        box(vc, p, -0.45f, -0.45f, -5.60f, 0.45f, 0.45f, 1.40f, brass, WHITE, 0);
        // Ornate hollow key bow at tip (4 disjoint bars)
        box(vc, p, -1.75f, -1.75f, -8.20f, 1.75f, -0.85f, -7.20f, brass, WHITE, 0);
        box(vc, p, -1.75f, 0.85f, -8.20f, 1.75f, 1.75f, -7.20f, brass, WHITE, 0);
        box(vc, p, -1.75f, -0.85f, -8.20f, -0.85f, 0.85f, -7.20f, brass, WHITE, 0);
        box(vc, p, 0.85f, -0.85f, -8.20f, 1.75f, 0.85f, -7.20f, brass, WHITE, 0);
        box(vc, p, -0.65f, -0.65f, -7.20f, 0.65f, 0.65f, -5.60f, brass, WHITE, 0);
        // Key ward teeth near handle
        box(vc, p, 0.45f, -0.38f, -1.80f, 1.75f, 0.38f, -0.85f, brass, WHITE, 0);
        box(vc, p, 0.45f, -0.38f, -3.20f, 1.45f, 0.38f, -2.35f, brass, WHITE, 0);
    }

    private static void bakeVaultDial(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        // 8-segmented notched brass combination ring & 4 spokes (alternating Z inset prevents overlap flicker)
        for (int i = 0; i < 8; i++) {
            float dz = (i % 2 == 0) ? 0.28f : 0.24f;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 45f));
            box(vc, pose.last(), -0.52f, 1.05f, -dz, 0.52f, 1.48f, dz, brass, WHITE, 0);
            if (i % 2 == 0) {
                box(vc, pose.last(), -0.18f, 0.45f, -0.18f, 0.18f, 1.05f, 0.18f, brass, WHITE, 0);
            }
            pose.popPose();
        }
        // Central wrought-iron hub & raised brass knob + pointer notch
        box(vc, pose.last(), -0.45f, -0.45f, -0.32f, 0.45f, 0.45f, 0.32f, iron, WHITE, 0);
        box(vc, pose.last(), -0.25f, -0.25f, -0.42f, 0.25f, 0.25f, 0.42f, brass, WHITE, 0);
        box(vc, pose.last(), -0.13f, 0.45f, -0.34f, 0.13f, 1.15f, -0.18f, brass, WHITE, 0);
    }

    private static void bakePunchCard(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite copper = sprite(COPPER);
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        TextureAtlasSprite red = sprite(FLAG_RED);
        // Engraved copper card blade extending downward (-Y) from slot pivot
        box(vc, p, -0.50f, -1.72f, -0.08f, 0.50f, 0.0f, 0.08f, copper, WHITE, 0);
        // Brass lower trim edge
        box(vc, p, -0.52f, -1.90f, -0.09f, 0.52f, -1.72f, 0.09f, brass, WHITE, 0);
        // Punched perforation dots (protruding 0.02px cleanly on both sides)
        for (float py : new float[]{-0.78f, -1.25f}) {
            for (float px : new float[]{-0.26f, 0.10f}) {
                box(vc, p, px, py, -0.10f, px + 0.16f, py + 0.18f, 0.10f, iron, WHITE, 0);
            }
        }
        // Small crimson wax seal stamp near tip
        box(vc, p, -0.34f, -1.62f, -0.105f, -0.06f, -1.36f, 0.105f, red, WHITE, 0);
    }

    private static void bakeSemaphoreFlag(VertexConsumer vc, PoseStack pose, Identifier flagTex) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite flag = sprite(flagTex);
        TextureAtlasSprite brass = sprite(BRASS);
        // Brass hinge collar at x=0
        box(vc, p, -0.28f, -0.48f, -0.14f, 0.04f, 0.48f, 0.14f, brass, WHITE, 0);
        // Solid swallowtail pennant body (3 disjoint boxes so zero transparent side artifacts)
        box(vc, p, -2.05f, -0.42f, -0.09f, -0.28f, 0.42f, 0.09f, flag, WHITE, 0);
        box(vc, p, -2.55f, 0.10f, -0.09f, -2.05f, 0.42f, 0.09f, flag, WHITE, 0);
        box(vc, p, -2.55f, -0.42f, -0.09f, -2.05f, -0.10f, 0.09f, flag, WHITE, 0);
    }

    @Override
    public void render(SecurityTerminalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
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
        BlockPos pos = be.getBlockPos();
        long now = level.getGameTime();
        float time = (now % 72000L) + partialTick;
        int frontLight = MachineParts.frontLight(level, pos, facing);

        boolean secured = be.clientSecured();
        boolean hasCard = be.clientCardCount() > 0;

        // Step smooth client animation & player tracking strictly once per game tick (20 Hz), not per render frame
        if (be.clientAnimTick != now) {
            float targetYaw = Mth.sin((now % 72000L) * 0.045f) * 0.34f;
            double wx = pos.getX() + 0.5, wy = pos.getY() + 0.55, wz = pos.getZ() + 0.5;
            Player nearest = level.getNearestPlayer(wx, wy, wz, PLAYER_TRACK_RANGE, false);
            if (nearest != null) {
                double dx = nearest.getX() - wx;
                double dz = nearest.getZ() - wz;
                if (dx * dx + dz * dz > 0.04) {
                    float worldDeg = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float relDeg = Mth.wrapDegrees(worldDeg - facing.toYRot());
                    if (Math.abs(relDeg) < 105f) {
                        targetYaw = Mth.clamp(relDeg * Mth.DEG_TO_RAD, -MAX_HEAD_YAW_RAD, MAX_HEAD_YAW_RAD);
                    }
                }
            }
            long delta = be.clientAnimTick == Long.MIN_VALUE ? 10L : Math.min(10L, Math.max(1L, now - be.clientAnimTick));
            if (be.clientAnimTick == Long.MIN_VALUE) {
                be.clientHeadYaw = targetYaw;
                be.clientFlagMix = secured ? 1f : 0f;
            } else {
                float alpha = Math.min(1f, 0.22f * delta);
                be.clientHeadYaw += (targetYaw - be.clientHeadYaw) * alpha;
                float targetFlag = secured ? 1f : 0f;
                be.clientFlagMix += (targetFlag - be.clientFlagMix) * Math.min(1f, 0.26f * delta);
                if (secured) {
                    be.clientDialAngle = (be.clientDialAngle + 0.85f * delta) % 360f;
                }
            }
            be.clientAnimTick = now;
        }

        float dialAngle = be.clientDialAngle + (secured ? 0.85f * partialTick : 0f);
        float flagMix = PixelMesh.smoothstep(Mth.clamp(be.clientFlagMix, 0f, 1f));

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();
        boolean showWatchman = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < CREW_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Upper arched booth: miniature copper golem watchman + wrought-iron helm + cyan monocle + brass key
        if (showWatchman) {
            float idleBreath = Mth.sin(time * 0.08f) * 0.03f;
            float rightArmX = -1.10f + (secured ? Mth.sin(time * 0.09f) * 0.05f : 0.08f);
            CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                    rightArmX, 0.08f,
                    -0.55f, -0.10f,
                    be.clientHeadYaw,
                    p -> m.brassKey().draw(buffers, cutout, p.last(), frontLight, 0),
                    null
            );
            CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(time * 0.08f, false, false, 0.06f + idleBreath);
            CopperGolemPuppet.render(pose, buffers, frontLight, GOLEM_POS, GOLEM_FWD, UP, 0.25f, anim, 0, null, arms, headPose -> {
                m.watchmanHelm().draw(buffers, cutout, headPose.last(), frontLight, 0);
                m.watchmanMonocle().draw(buffers, cutout, headPose.last(), frontLight, 0);
            });
        }

        // 2. Lower-left rotating brass vault dial
        pose.pushPose();
        pose.translate(DIAL_X * PIXEL, DIAL_Y * PIXEL, DIAL_Z * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(dialAngle));
        m.vaultDial().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 3. Lower-center protruding engraved copper punch card (when cards are inserted)
        if (hasCard) {
            pose.pushPose();
            pose.translate(CARD_X * PIXEL, CARD_Y * PIXEL, CARD_Z * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(42f));
            m.punchCard().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        // 4. Lower-right physical red/green iron semaphore flip-flags (ZERO LEDs!)
        // Secured (flagMix=1): red flag extends horizontally (0 deg), green folds down & swings edge-on.
        // Unlocked (flagMix=0): green flag extends horizontally (0 deg), red tilts up & swings edge-on.
        float redDrop = 1f - flagMix;
        pose.pushPose();
        pose.translate(FLAG_HINGE_X * PIXEL, RED_FLAG_Y * PIXEL, FLAG_HINGE_Z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(-62f * redDrop));
        pose.mulPose(Axis.ZP.rotationDegrees(-24f * redDrop));
        m.flagRed().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        float greenDrop = flagMix;
        pose.pushPose();
        pose.translate(FLAG_HINGE_X * PIXEL, GREEN_FLAG_Y * PIXEL, FLAG_HINGE_Z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(-62f * greenDrop));
        pose.mulPose(Axis.ZP.rotationDegrees(24f * greenDrop));
        m.flagGreen().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        pose.popPose();
    }
}
