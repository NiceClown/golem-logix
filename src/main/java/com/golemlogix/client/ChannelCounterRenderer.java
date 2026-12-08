package com.golemlogix.client;

import com.golemlogix.blockentity.ChannelCounterBlockEntity;
import com.golemlogix.blocks.ChannelCounterBlock;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
 * Native 16x16 Dark Occult-Victorian BlockEntityRenderer for {@code golem_logix:channel_counter}:
 * <ul>
 *   <li>4 crisp, high-contrast cream-white split-flap digit cards ({@code cnt16_card}) with dark charcoal 3x5 numerals
 *       suspended cleanly in the upper fascia header above the open golem window (front &amp; rear), never blocking the
 *       golem's chest.</li>
 *   <li>Original {@link CopperGolemPuppet} standing clearly visible on the interior step-stool, performing the exact
 *       24-tick manual card-swap gesture when the displayed value or mode changes, gentle checking when online, and
 *       resting posture when offline.</li>
 * </ul>
 */
public class ChannelCounterRenderer implements BlockEntityRenderer<ChannelCounterBlockEntity> {
    private static final ResourceLocation CARD_TEX = modBlock("cnt16_card");
    private static final ResourceLocation AGED_BRASS = modBlock("ap16_brass");
    private static final ResourceLocation WHITE_TEX = mcBlock("white_concrete");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int CHARCOAL_INK = 0xFF14181E;
    private static final int BRIGHT_CYAN = 0xFF56E4E0;
    private static final int CAP_GOLD = 0xFFDFB252;
    private static final int LOAD_AMBER = 0xFFE5A43B;
    private static final int LOAD_CRIMSON = 0xFFE04838;
    private static final int OFFLINE_BRASS = 0xFF7D5824;

    private static final float SWAP_TICKS = 24.0f;
    private static final double GOLEM_SIGHT_SQ = 28.0 * 28.0;
    private static final int GLYPH_DASH = 10;
    private static final int SWAP_SLOT = 2;

    /** 4 upper-fascia hanging card X centers (north-facing -Z model: +X is viewer's left, -X is viewer's right). */
    private static final float[] FRONT_CARD_X = {11.45f, 9.15f, 6.85f, 4.55f};
    private static final float FRONT_HOOK_Y = 11.75f;
    private static final float FRONT_CARD_Z = 4.45f;
    private static final float CARD_W = 1.96f;
    private static final float CARD_H = 2.68f;
    private static final float CARD_D = 0.24f;

    /** 4 rear upper-fascia split-flap card X centers (viewed from +Z: -X is viewer's left, +X is viewer's right). */
    private static final float[] REAR_CARD_X = {4.75f, 6.92f, 9.08f, 11.25f};
    private static final float REAR_CARD_Y = 9.75f;
    private static final float REAR_CARD_Z = 12.14f;
    private static final float REAR_W = 1.80f;
    private static final float REAR_H = 2.40f;
    private static final float REAR_D = 0.18f;

    private static final float HELD_W = 1.48f;
    private static final float HELD_H = 2.04f;
    private static final float HELD_D = 0.20f;

    /** Crisp 3x5 bitmap glyphs (top row -> bottom row; bit 2 = left col, bit 1 = mid col, bit 0 = right col). */
    private static final int[][] FONT_3X5 = {
            {0b111, 0b101, 0b101, 0b101, 0b111}, // 0
            {0b010, 0b110, 0b010, 0b010, 0b111}, // 1
            {0b111, 0b001, 0b111, 0b100, 0b111}, // 2
            {0b111, 0b001, 0b111, 0b001, 0b111}, // 3
            {0b101, 0b101, 0b111, 0b001, 0b001}, // 4
            {0b111, 0b100, 0b111, 0b001, 0b111}, // 5
            {0b111, 0b100, 0b111, 0b101, 0b111}, // 6
            {0b111, 0b001, 0b001, 0b010, 0b010}, // 7
            {0b111, 0b101, 0b111, 0b101, 0b111}, // 8
            {0b111, 0b101, 0b111, 0b001, 0b111}, // 9
            {0b000, 0b000, 0b111, 0b000, 0b000}  // -
    };

    private static final int[] SCRATCH_GLYPHS = new int[4];
    private static final Vector3f GOLEM_FWD = new Vector3f(-0.34f, 0f, -0.94f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f SCRATCH_POS = new Vector3f();

    public static void clearBaked() {
    }

    public ChannelCounterRenderer(BlockEntityRendererProvider.Context context) {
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
        boolean swapping = online && swapAge >= 0.0f && swapAge < SWAP_TICKS;
        float swapProg = swapping ? swapAge / SWAP_TICKS : 1.0f;

        int frontLight = MachineParts.frontLight(level, pos, facing);
        int boothLight = LightTexture.pack(Math.max(LightTexture.block(frontLight), 11), LightTexture.sky(frontLight));
        int cardLight = online
                ? LightTexture.FULL_BRIGHT
                : LightTexture.pack(Math.max(LightTexture.block(frontLight), 13), LightTexture.sky(frontLight));

        float dy = switch (mount) {
            case HUB_DENSE -> -2.0f;
            case HUB_BASIC -> -4.0f;
            default -> 0.0f;
        };

        fillGlyphs(online, displayedVal, SCRATCH_GLYPHS);
        int accent = accentColor(online, capMode, be.used(), be.capacity());

        boolean showRear = !mount.side();
        boolean showGolem = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < GOLEM_SIGHT_SQ;

        TextureAtlasSprite cardSprite = sprite(CARD_TEX);
        TextureAtlasSprite whiteSprite = sprite(WHITE_TEX);
        TextureAtlasSprite brassSprite = sprite(AGED_BRASS);

        pose.pushPose();
        Quads.faceModel(pose, facing);

        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutout());

        // 1. 4 crisp cream-white split-flap digit cards hanging in the upper fascia header (above the golem)
        for (int i = 0; i < 4; i++) {
            if (i == SWAP_SLOT && swapping && swapProg < 0.65f) {
                continue;
            }
            pose.pushPose();
            pose.translate(FRONT_CARD_X[i] * PIXEL, (FRONT_HOOK_Y + dy) * PIXEL, FRONT_CARD_Z * PIXEL);
            float sway = online ? Mth.sin(time * 0.045f + i * 1.9f) * 1.0f : 0f;
            if (i == SWAP_SLOT && swapping) {
                float settle = (swapProg - 0.65f) / 0.35f;
                sway += (1f - settle) * Mth.sin(settle * Mth.TWO_PI * 1.5f) * 14f;
            }
            pose.mulPose(Axis.XP.rotationDegrees(sway));
            pose.translate(0f, -CARD_H * 0.50f * PIXEL, 0f);
            drawSplitFlapCard(vc, pose.last(), SCRATCH_GLYPHS[i], CARD_W, CARD_H, CARD_D, true, false,
                    cardSprite, whiteSprite, brassSprite, accent, cardLight);
            pose.popPose();
        }

        // 2. 4 crisp cream-white split-flap digit cards mounted in the rear upper fascia (when not wall-mounted)
        if (showRear) {
            for (int i = 0; i < 4; i++) {
                pose.pushPose();
                pose.translate(REAR_CARD_X[i] * PIXEL, (REAR_CARD_Y + dy) * PIXEL, REAR_CARD_Z * PIXEL);
                drawSplitFlapCard(vc, pose.last(), SCRATCH_GLYPHS[i], REAR_W, REAR_H, REAR_D, false, true,
                        cardSprite, whiteSprite, brassSprite, accent, cardLight);
                pose.popPose();
            }
        }

        // 3. Original living CopperGolemPuppet standing clearly visible on the interior step-stool
        if (showGolem) {
            renderStoolGolem(pose, buffers, cardSprite, whiteSprite, brassSprite,
                    SCRATCH_GLYPHS[SWAP_SLOT], accent, dy, time, online, swapping, swapProg, boothLight, cardLight);
        }

        pose.popPose();
    }

    /**
     * Draws a single high-contrast cream-white split-flap digit card with an aged-brass clip/frame,
     * top status accent stripe, and crisp dark-charcoal 3x5 numeral rendered with proper outward normal.
     */
    private static void drawSplitFlapCard(VertexConsumer vc, PoseStack.Pose p, int glyph,
                                          float w, float h, float d, boolean hasHook, boolean faceSouth,
                                          TextureAtlasSprite cardSprite, TextureAtlasSprite whiteSprite,
                                          TextureAtlasSprite brassSprite, int accentColor, int light) {
        float hw = w * 0.5f;
        float hh = h * 0.5f;
        float hd = d * 0.5f;

        box(vc, p, -hw, -hh, -hd, hw, hh, hd, cardSprite, WHITE, light);

        float faceZ = faceSouth ? (hd + 0.018f) : -(hd + 0.018f);
        float cu0 = cardSprite.getU0(), cv0 = cardSprite.getV0();
        float cu1 = cardSprite.getU1(), cv1 = cardSprite.getV1();
        if (faceSouth) {
            quad(vc, p, -hw, -hh, faceZ, hw, -hh, faceZ, hw, hh, faceZ, -hw, hh, faceZ,
                    cu0, cv0, cu1, cv1, WHITE, light, 0f, 0f, 1f);
        } else {
            quad(vc, p, hw, -hh, faceZ, -hw, -hh, faceZ, -hw, hh, faceZ, hw, hh, faceZ,
                    cu0, cv0, cu1, cv1, WHITE, light, 0f, 0f, -1f);
        }

        float barZ = hd + 0.032f;
        box(vc, p, -hw * 0.84f, hh * 0.74f, -barZ, hw * 0.84f, hh * 0.92f, barZ, whiteSprite, accentColor, light);

        if (hasHook) {
            box(vc, p, -0.20f, hh, -hd * 0.90f, 0.20f, hh + 0.34f, hd * 0.90f, brassSprite, WHITE, light);
        }

        if (glyph < 0 || glyph >= FONT_3X5.length) {
            return;
        }
        int[] rows = FONT_3X5[glyph];
        float pxW = (w * 0.62f) / 3.0f;
        float pxH = (h * 0.62f) / 5.0f;
        float totalW = 3.0f * pxW;
        float totalH = 5.0f * pxH;
        float topY = -0.10f + totalH * 0.5f;
        float dirX = faceSouth ? 1.0f : -1.0f;
        float startLeftX = -dirX * (totalW * 0.5f);
        float inkZ = faceSouth ? (hd + 0.048f) : -(hd + 0.048f);

        float wu0 = whiteSprite.getU0(), wv0 = whiteSprite.getV0();
        float wu1 = whiteSprite.getU1(), wv1 = whiteSprite.getV1();

        for (int r = 0; r < 5; r++) {
            int bits = rows[r];
            if (bits == 0) {
                continue;
            }
            float y1 = topY - r * pxH;
            float y0 = y1 - pxH;
            int c = 0;
            while (c < 3) {
                if ((bits & (1 << (2 - c))) == 0) {
                    c++;
                    continue;
                }
                int end = c + 1;
                while (end < 3 && (bits & (1 << (2 - end))) != 0) {
                    end++;
                }
                float xa = startLeftX + dirX * (c * pxW);
                float xb = startLeftX + dirX * (end * pxW);
                float xMin = Math.min(xa, xb);
                float xMax = Math.max(xa, xb);
                if (faceSouth) {
                    quad(vc, p, xMin, y0, inkZ, xMax, y0, inkZ, xMax, y1, inkZ, xMin, y1, inkZ,
                            wu0, wv0, wu1, wv1, CHARCOAL_INK, light, 0f, 0f, 1f);
                } else {
                    quad(vc, p, xMax, y0, inkZ, xMin, y0, inkZ, xMin, y1, inkZ, xMax, y1, inkZ,
                            wu0, wv0, wu1, wv1, CHARCOAL_INK, light, 0f, 0f, -1f);
                }
                c = end;
            }
        }
    }

    private static void renderStoolGolem(PoseStack pose, MultiBufferSource buffers,
                                         TextureAtlasSprite cardSprite, TextureAtlasSprite whiteSprite,
                                         TextureAtlasSprite brassSprite,
                                         int swapGlyph, int accentColor, float dy, float time,
                                         boolean online, boolean swapping, float swapProg, int light, int cardLight) {
        SCRATCH_POS.set(8.00f * PIXEL, (4.05f + dy) * PIXEL, 8.35f * PIXEL);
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
                    VertexConsumer cvc = buffers.getBuffer(Sprites.blocksCutout());
                    drawSplitFlapCard(cvc, hp.last(), swapGlyph, HELD_W, HELD_H, HELD_D, true, false,
                            cardSprite, whiteSprite, brassSprite, accentColor, cardLight);
                } : null,
                null
        );
        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(time * 0.08f, false, false, bow);
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, GOLEM_FWD, UP, 0.27f, anim, 0, null, arms);
    }

    /** Populates {@code out} with 4 left-to-right glyph indices (e.g. {@code 0 0 0 2}, or {@code - - - -} offline). */
    private static void fillGlyphs(boolean online, int val, int[] out) {
        if (!online || val < 0) {
            out[0] = GLYPH_DASH;
            out[1] = GLYPH_DASH;
            out[2] = GLYPH_DASH;
            out[3] = GLYPH_DASH;
            return;
        }
        out[0] = (val / 1000) % 10;
        out[1] = (val / 100) % 10;
        out[2] = (val / 10) % 10;
        out[3] = val % 10;
    }

    private static int accentColor(boolean online, boolean capMode, int used, int capacity) {
        if (!online) {
            return OFFLINE_BRASS;
        }
        if (capMode) {
            return CAP_GOLD;
        }
        if (used <= 0) {
            return BRIGHT_CYAN;
        }
        float ratio = used / (float) Math.max(1, capacity);
        return ratio < 0.50f ? BRIGHT_CYAN : (ratio < 0.85f ? LOAD_AMBER : LOAD_CRIMSON);
    }
}
