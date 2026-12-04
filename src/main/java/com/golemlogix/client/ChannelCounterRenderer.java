package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.ChannelCounterBlockEntity;
import com.golemlogix.blocks.ChannelCounterBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Dynamic renderer for the Channel Counter Victorian Scoreboard Booth ({@code golem_logix:channel_counter}):
 * <ul>
 *     <li>4 hanging manual score-card plaques suspended from the upper brass rail (empty hooks when offline), plus a compact
 *     4-digit tally strip on the rear panel so pipe runs remain readable from behind.</li>
 *     <li>Miniature Copper Golem standing on the interior step-stool, performing a 24-tick manual card-swap gesture when the
 *     displayed value or mode changes, gentle checking when online, and rested posture when offline.</li>
 * </ul>
 */
public class ChannelCounterRenderer implements BlockEntityRenderer<ChannelCounterBlockEntity> {
    private static final ResourceLocation COUNTER_DIGITS =
            ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/counter_card_digits.png");
    private static final ResourceLocation BRASS = modBlock("counter_brass");
    private static final ResourceLocation IRON = modBlock("counter_iron");
    private static final ResourceLocation WHITE = mcBlock("white_concrete");

    private static final int WHITE_ARGB = 0xFFFFFFFF;
    private static final int CAP_GOLD = 0xFFFFC857;
    private static final int IDLE_BRASS = 0xFF8C6B3A;
    private static final float SWAP_TICKS = 24f;

    /** Hanging front plaque geometry (North-facing model pixels: +X is viewer's left, -X is viewer's right). */
    private static final float[] FRONT_CARD_X = {11.42f, 9.14f, 6.86f, 4.58f};
    private static final float FRONT_HOOK_Y = 11.65f, FRONT_CARD_Z = 6.60f;
    private static final float CARD_W = 1.72f, CARD_H = 2.60f, CARD_D = 0.18f;
    private static final int SWAP_SLOT = 2;

    /** Compact rear tally readout (looking from +Z: -X is viewer's left, +X is viewer's right). */
    private static final float[] REAR_CARD_X = {5.36f, 7.12f, 8.88f, 10.64f};
    private static final float REAR_CARD_Y = 7.22f, REAR_CARD_Z = 12.06f;
    private static final float REAR_W = 1.28f, REAR_H = 1.90f, REAR_D = 0.12f;

    private static final float HELD_W = 1.28f, HELD_H = 1.92f, HELD_D = 0.16f;

    private static final Vector3f GOLEM_FWD = new Vector3f(-0.34f, 0f, -0.94f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f SCRATCH_POS = new Vector3f();
    private static final int[] SCRATCH_DIGITS = new int[4];
    private static final double GOLEM_SIGHT_SQ = 28.0 * 28.0;
    private static RenderType cardDigitsType;

    private static RenderType cardDigitsType() {
        RenderType rt = cardDigitsType;
        if (rt == null) {
            rt = RenderType.entityCutout(COUNTER_DIGITS);
            cardDigitsType = rt;
        }
        return rt;
    }

    private record Meshes(int atlasEpoch,
                          Baked cardBack,
                          Baked heldCard,
                          Baked rearCard) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    public ChannelCounterRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    Baked.bake((vc, p) -> bakeCardFrame(vc, p, CARD_W, CARD_H, CARD_D, 0.28f)),
                    Baked.bake((vc, p) -> bakeCardFrame(vc, p, HELD_W, HELD_H, HELD_D, 0.22f)),
                    Baked.bake((vc, p) -> bakeCardFrame(vc, p, REAR_W, REAR_H, REAR_D, 0f))
            );
        }
        return meshes;
    }

    private static void bakeCardFrame(VertexConsumer vc, PoseStack pose, float w, float h, float d, float ringH) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        float hw = w * 0.45f, hh = h * 0.45f, hd = d * 0.5f;
        float ow = w * 0.51f, oh = h * 0.50f, od = hd + 0.025f;
        box(vc, p, -hw, -hh, -hd, hw, hh, hd, iron, WHITE_ARGB, 0);
        box(vc, p, -ow, -oh, -od, -hw, oh, od, brass, WHITE_ARGB, 0);
        box(vc, p, hw, -oh, -od, ow, oh, od, brass, WHITE_ARGB, 0);
        box(vc, p, -hw, hh, -od, hw, oh, od, brass, WHITE_ARGB, 0);
        box(vc, p, -hw, -oh, -od, hw, -hh, od, brass, WHITE_ARGB, 0);
        if (ringH > 0f) {
            box(vc, p, -0.16f, oh, -hd * 0.85f, 0.16f, oh + ringH, hd * 0.85f, brass, WHITE_ARGB, 0);
        }
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public AABB getRenderBoundingBox(ChannelCounterBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.5);
    }

    @Override
    public void render(ChannelCounterBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(ChannelCounterBlock.MOUNT)) {
            return;
        }
        Direction facing = state.getValue(ChannelCounterBlock.FACING);
        ChannelCounterBlock.Mount mount = state.getValue(ChannelCounterBlock.MOUNT);
        BlockPos pos = be.getBlockPos();
        long now = level.getGameTime();
        float time = (now % 72000L) + partialTick;

        boolean online = be.online();
        boolean capMode = be.showsCapacity();
        int displayedVal = online ? Math.clamp(capMode ? be.capacity() : be.used(), 0, 9999) : -1;

        if (be.clientLastValue == Integer.MIN_VALUE) {
            be.clientLastValue = displayedVal;
            be.clientLastMode = capMode;
            be.clientLastOnline = online;
            be.clientSwapTick = now - 100L;
        } else if (displayedVal != be.clientLastValue || capMode != be.clientLastMode || online != be.clientLastOnline) {
            be.clientLastValue = displayedVal;
            be.clientLastMode = capMode;
            be.clientLastOnline = online;
            be.clientSwapTick = now;
        }

        float swapAge = (now - be.clientSwapTick) + partialTick;
        boolean swapping = online && swapAge >= 0f && swapAge < SWAP_TICKS;
        float swapProg = swapping ? swapAge / SWAP_TICKS : 1f;

        int frontLight = MachineParts.frontLight(level, pos, facing);
        int boothLight = LightTexture.pack(Math.max(LightTexture.block(frontLight), 9), LightTexture.sky(frontLight));

        Meshes m = meshes();
        RenderType blockCutout = Sprites.blocksCutoutNoCull();
        RenderType cardCutout = cardDigitsType();
        TextureAtlasSprite whiteSprite = sprite(WHITE);
        boolean frontVisible = MachineParts.isFaceVisible(pose, 0.5f, 0.5f, 0.5f, facing, -0.35f);
        boolean rearVisible = mount != ChannelCounterBlock.Mount.SIDE_BLOCK
                && MachineParts.isFaceVisible(pose, 0.5f, 0.5f, 0.5f, facing.getOpposite(), -0.35f);
        boolean showGolem = frontVisible && MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < GOLEM_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        float dy = mount.dy, dz = mount.dz;

        int[] digits = null;
        if (online) {
            SCRATCH_DIGITS[0] = (displayedVal / 1000) % 10;
            SCRATCH_DIGITS[1] = (displayedVal / 100) % 10;
            SCRATCH_DIGITS[2] = (displayedVal / 10) % 10;
            SCRATCH_DIGITS[3] = displayedVal % 10;
            digits = SCRATCH_DIGITS;
        }
        int accent = online ? accentColor(capMode, be.used(), be.capacity()) : IDLE_BRASS;

        if (digits != null && frontVisible) {
            renderHangingCards(pose, buffers, blockCutout, cardCutout, m.cardBack(), whiteSprite,
                    digits, accent, dy, dz, time, swapping, swapProg, boothLight);
        }
        if (rearVisible) {
            renderRearTally(pose, buffers, blockCutout, cardCutout, m.rearCard(), whiteSprite,
                    digits, accent, dy, dz, frontLight);
        }
        if (showGolem) {
            renderGolem(pose, buffers, blockCutout, cardCutout, m.heldCard(), whiteSprite,
                    digits != null ? digits[SWAP_SLOT] : 0, accent, dy, dz, time, online, swapping, swapProg, boothLight);
        }

        pose.popPose();
    }

    private static void renderHangingCards(PoseStack pose, MultiBufferSource buffers, RenderType blockCutout, RenderType cardCutout,
                                           Baked cardBack, TextureAtlasSprite whiteSprite,
                                           int[] digits, int accent, float dy, float dz, float time,
                                           boolean swapping, float swapProg, int light) {
        for (int i = 0; i < 4; i++) {
            if (i == SWAP_SLOT && swapping && swapProg < 0.65f) {
                continue;
            }
            pose.pushPose();
            pose.translate(FRONT_CARD_X[i] * PIXEL, (FRONT_HOOK_Y + dy) * PIXEL, (FRONT_CARD_Z + dz) * PIXEL);
            float sway = Mth.sin(time * 0.045f + i * 1.9f) * 1.1f;
            if (i == SWAP_SLOT && swapping) {
                float settle = (swapProg - 0.65f) / 0.35f;
                sway += (1f - settle) * Mth.sin(settle * Mth.TWO_PI * 1.5f) * 14f;
            }
            pose.mulPose(Axis.XP.rotationDegrees(sway));
            pose.translate(0f, -CARD_H * 0.50f * PIXEL, 0f);
            drawCardPlaque(pose.last(), buffers, blockCutout, cardCutout, cardBack, whiteSprite,
                    digits[i], accent, CARD_W, CARD_H, CARD_D, false, light);
            pose.popPose();
        }
    }

    private static void renderRearTally(PoseStack pose, MultiBufferSource buffers, RenderType blockCutout, RenderType cardCutout,
                                        Baked rearCard, TextureAtlasSprite whiteSprite,
                                        int[] digits, int accent, float dy, float dz, int light) {
        if (digits == null) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(REAR_CARD_X[i] * PIXEL, (REAR_CARD_Y + dy) * PIXEL, (REAR_CARD_Z + dz) * PIXEL);
            drawCardPlaque(pose.last(), buffers, blockCutout, cardCutout, rearCard, whiteSprite,
                    digits[i], accent, REAR_W, REAR_H, REAR_D, true, light);
            pose.popPose();
        }
    }

    private static void drawCardPlaque(PoseStack.Pose p, MultiBufferSource buffers, RenderType blockCutout, RenderType cardCutout,
                                       Baked cardBack, TextureAtlasSprite whiteSprite,
                                       int digit, int accent, float w, float h, float d, boolean faceSouth, int light) {
        cardBack.draw(buffers, blockCutout, p, light, 0);
        VertexConsumer blockVc = buffers.getBuffer(blockCutout);
        float hd = d * 0.5f;
        float zBar = hd + 0.055f;
        box(blockVc, p, -w * 0.43f, h * 0.39f, -zBar, w * 0.43f, h * 0.455f, zBar, whiteSprite, accent, light);
        VertexConsumer digitVc = buffers.getBuffer(cardCutout);
        float digitZ = faceSouth ? (hd + 0.030f) : -(hd + 0.030f);
        drawDigitQuad(p, digitVc, digit, digitZ, w * 0.88f, h * 0.88f, faceSouth, light);
    }

    private static void drawDigitQuad(PoseStack.Pose p, VertexConsumer vc, int digit,
                                      float zPx, float wPx, float hPx, boolean faceSouth, int light) {
        int d = Math.clamp(digit, 0, 9);
        float u0 = d / 10f, u1 = (d + 1) / 10f;
        float hw = wPx * 0.5f, hh = hPx * 0.5f;
        if (faceSouth) {
            quad(vc, p, -hw, -hh, zPx, hw, -hh, zPx, hw, hh, zPx, -hw, hh, zPx, u0, 0f, u1, 1f, WHITE_ARGB, light, 0f, 0f, 1f);
        } else {
            quad(vc, p, hw, -hh, zPx, -hw, -hh, zPx, -hw, hh, zPx, hw, hh, zPx, u0, 0f, u1, 1f, WHITE_ARGB, light, 0f, 0f, -1f);
        }
    }

    private static void renderGolem(PoseStack pose, MultiBufferSource buffers, RenderType blockCutout, RenderType cardCutout,
                                    Baked heldCard, TextureAtlasSprite whiteSprite,
                                    int swapDigit, int accent, float dy, float dz, float time,
                                    boolean online, boolean swapping, float swapProg, int light) {
        SCRATCH_POS.set(8.00f * PIXEL, (4.65f + dy) * PIXEL, (8.20f + dz) * PIXEL);
        float rightX, rightZ, leftX, leftZ, headYaw, bow;
        boolean showHeld = false;
        if (swapping) {
            float lift = swapProg < 0.65f
                    ? PixelMesh.smoothstep(swapProg / 0.65f)
                    : 1f - PixelMesh.smoothstep((swapProg - 0.65f) / 0.35f) * 0.45f;
            rightX = -1.65f - lift * 0.80f;
            leftX = -1.55f - lift * 0.75f;
            rightZ = 0.08f;
            leftZ = -0.08f;
            headYaw = -0.22f + 0.18f * lift;
            bow = -0.08f;
            showHeld = swapProg < 0.65f;
        } else if (online) {
            rightX = -1.25f + Mth.sin(time * 0.06f) * 0.14f;
            leftX = -0.70f + Mth.cos(time * 0.05f) * 0.10f;
            rightZ = 0.08f;
            leftZ = -0.10f;
            headYaw = Mth.sin(time * 0.035f) * 0.28f;
            bow = 0.04f + Mth.sin(time * 0.07f) * 0.025f;
        } else {
            rightX = 0.12f;
            leftX = 0.12f;
            rightZ = 0.10f;
            leftZ = -0.10f;
            headYaw = Mth.sin(time * 0.02f) * 0.12f;
            bow = 0.14f;
        }

        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                rightX, rightZ, leftX, leftZ, headYaw,
                showHeld ? hp -> {
                    hp.translate(2.2f * PIXEL, 1.4f * PIXEL, -0.3f * PIXEL);
                    hp.mulPose(Axis.XP.rotation(-rightX));
                    hp.mulPose(Axis.ZP.rotationDegrees(180f));
                    drawCardPlaque(hp.last(), buffers, blockCutout, cardCutout, heldCard, whiteSprite,
                            swapDigit, accent, HELD_W, HELD_H, HELD_D, false, light);
                } : null,
                null
        );
        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(time * 0.08f, false, false, bow);
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, GOLEM_FWD, UP, 0.27f, anim, 0, null, arms);
    }

    private static int accentColor(boolean capMode, int used, int capacity) {
        if (capMode) {
            return CAP_GOLD;
        }
        if (used <= 0) {
            return IDLE_BRASS;
        }
        float ratio = used / (float) Math.max(1, capacity);
        return ratio < 0.50f ? 0xFF6FF4FF : ratio < 0.85f ? 0xFFFFB347 : 0xFFFF5038;
    }
}
