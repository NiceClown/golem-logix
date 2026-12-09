package com.golemlogix.client;

import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.blocks.TelegraphBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.rgb;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * The whole Cryo-Source Telegraph, drawn from its main cell: a rusty copper base with frosted edges, gauges, and rune panel;
 * a copper golem operator keying Morse ("GOLEM") on a brass desk key; a rear mast housing a spinning crystal in a brass truss
 * flanked by glowing Cryo-Source crystal coil columns; and an octagonal brass-and-verdigris crystal-lantern pavilion stage where
 * a top-hatted snowman pantomimes to a gimbaled swirling magic portal-mirror.
 * <p>
 * Pixels in the main cell's north-facing frame: front is Z 0, viewer's right is -X; base spans X -16..16, Z 0..32,
 * mast and stage pavilion stand centered on X -8, Z 24.
 */
public class TelegraphRenderer implements BlockEntityRenderer<TelegraphBlockEntity> {
    private static final ResourceLocation RUST = modBlock("st16_tele_copper");
    private static final ResourceLocation VERDIGRIS = modBlock("st16_tele_verdigris");
    private static final ResourceLocation COPPER = modBlock("j16_copper");
    private static final ResourceLocation BRASS = modBlock("j16_brass");
    private static final ResourceLocation DARK = modBlock("j16_iron");
    private static final ResourceLocation ICE = modBlock("st16_tele_ice");
    private static final ResourceLocation GAUGE = modBlock("st16_tele_gauge");
    private static final ResourceLocation DIAL = modBlock("st16_tele_dial");
    private static final ResourceLocation CRYSTAL = modBlock("st16_tele_crystal");
    private static final ResourceLocation WHITE = mcBlock("white_concrete");
    private static final ResourceLocation PANEL = modBlock("st16_tele_panel");
    private static final ResourceLocation BAND = modBlock("st16_tele_band");
    private static final ResourceLocation WALNUT = modBlock("j16_walnut");
    private static final ResourceLocation RED_WOOL = mcBlock("red_wool");
    private static final ResourceLocation CRYO_COIL = modBlock("st16_tele_cryo_coil");
    private static final ResourceLocation MIRROR_PORTAL = modBlock("st16_tele_mirror_portal");
    private static final ResourceLocation GIMBAL_RUNES = modBlock("st16_tele_gimbal_runes");
    private static final ResourceLocation RUNES_WIDE = modBlock("st16_tele_runes");
    private static final int OPAQUE_WHITE = 0xFFFFFFFF;
    private static final float TAN_22_5 = 0.41421356f;
    /** Ticks a Morse light pulse takes to run from the base to the stage underside. */
    private static final float PULSE_TICKS = 16f;
    private static final float MAST_X = -8f, MAST_Z = 24f, MAST_BOTTOM = 16f, MAST_TOP = 33f;
    /** The key's knob, right under the operator's right hand when pressed. */
    private static final float KEY_X = 12.9f, KEY_Z = 9.5f;

    /** Stage deck and pavilion actor coordinates relative to (MAST_X, 0, MAST_Z). */
    private static final float STAGE_FLOOR_Y = 35.5f;
    private static final float MIRROR_DX = 1.4f, MIRROR_Y = 41.3f, MIRROR_DZ = 2.2f, MIRROR_YAW = -138f;
    private static final float SNOW_DX = -3.0f, SNOW_DZ = -1.8f, SNOW_SCALE = 0.26f;
    private static final float SNOW_YAW = (float) Math.toDegrees(Math.atan2(MIRROR_DX - SNOW_DX, MIRROR_DZ - SNOW_DZ));

    private static final float[][] BASE_CORNERS = {{-16.5f, -0.5f}, {14.5f, -0.5f}, {-16.5f, 30.5f}, {14.5f, 30.5f}};
    private static final float[][] BASE_ICICLES = {{-13f, 2.4f}, {-9.5f, 1.4f}, {-4f, 3.2f}, {1.5f, 1.8f}, {6f, 2.8f}, {12f, 1.2f}};
    private static final float[][][] SIDE_PANELS = {
            {{90f, -16.06f}, {-21.4f, -14.6f}},
            {{-90f, -16.06f}, {16.6f, 22.8f}, {23.6f, 29.8f}},
            {{180f, -32.06f}, {-14.4f, -8.2f}, {-6.6f, -0.4f}, {0.4f, 6.6f}, {8.2f, 14.4f}}
    };
    private static final float[][] BAND_WALLS = {
            {0f, -0.06f, -16f, 16f}, {90f, -16.06f, -32f, 0f}, {-90f, -16.06f, 0f, 32f}, {180f, -32.06f, -16f, 16f}
    };
    private static final float[][] CAGE_POSTS = {{-6.5f, -6.5f}, {4.5f, -6.5f}, {-6.5f, 4.5f}, {4.5f, 4.5f}};
    private static final float[][] LANTERN_CORNERS = {{-4.9f, -4.9f}, {4.9f, -4.9f}, {-4.9f, 4.9f}, {4.9f, 4.9f}};
    private static final float[] COIL_RINGS = {18.4f, 20.7f, 23.0f, 25.3f, 27.6f};
    private static final float[] STAGE_ICICLES = {2.2f, 1.4f, 2.5f, 1.6f, 2.3f, 1.5f, 2.1f, 1.7f};

    private static final Vector3f OPERATOR_POS = new Vector3f(9.5f * PIXEL, 15f * PIXEL, 11.5f * PIXEL);
    private static final Vector3f SNOW_POS = new Vector3f((MAST_X + SNOW_DX) * PIXEL, STAGE_FLOOR_Y * PIXEL, (MAST_Z + SNOW_DZ) * PIXEL);
    private static final Vector3f FWD_NORTH = new Vector3f(0f, 0f, -1f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private static final float[] COIL_SIDES = {-1f, 1f};
    private static final double DETAIL_SIGHT_SQ = 36.0 * 36.0;

    // Render-thread scratch vectors for SnowmanPuppet.Pose
    private static final Vector3f SNOW_L = new Vector3f(), SNOW_R = new Vector3f();
    private static final Vector3f TARGET_L = new Vector3f(), TARGET_R = new Vector3f();

    private record Meshes(int atlasEpoch, Baked body) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch, Baked.bake(TelegraphRenderer::bakeBody));
        }
        return meshes;
    }

    public TelegraphRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRender(TelegraphBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(TelegraphBlock.FACING) || !state.hasProperty(TelegraphBlock.PART)
                || state.getValue(TelegraphBlock.PART) != TelegraphBlock.Part.BASE) {
            return false;
        }
        return BlockEntityRenderer.super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(TelegraphBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        BlockState s = be.getBlockState();
        if (!s.hasProperty(TelegraphBlock.FACING)) {
            return new AABB(pos);
        }
        return computeBounds(pos, s.getValue(TelegraphBlock.FACING));
    }

    public static AABB computeBounds(BlockPos pos, Direction f) {
        Direction right = TelegraphBlock.rightOf(f);
        Direction back = f.getOpposite();
        int rx = right.getStepX(), rz = right.getStepZ();
        int bx = back.getStepX(), bz = back.getStepZ();
        return new AABB(
                pos.getX() + Math.min(0, rx) + Math.min(0, bx) - 0.55,
                pos.getY() - 0.55,
                pos.getZ() + Math.min(0, rz) + Math.min(0, bz) - 0.55,
                pos.getX() + 1 + Math.max(0, rx) + Math.max(0, bx) + 0.55,
                pos.getY() + 3.0 + 0.55 + 0.85,
                pos.getZ() + 1 + Math.max(0, rz) + Math.max(0, bz) + 0.55
        );
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public boolean shouldRenderOffScreen(TelegraphBlockEntity be) {
        return true;
    }

    @Override
    public void render(TelegraphBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(TelegraphBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(TelegraphBlock.FACING);
        BlockPos pos = be.getBlockPos();
        int light = clampMinLight(LevelRenderer.getLightColor(level, pos.above()));
        int stageLight = clampMinLight(LevelRenderer.getLightColor(level, TelegraphBlock.partPos(pos, facing, TelegraphBlock.Part.DISH)));
        float wake = Mth.lerp(partialTick, be.wakePrev, be.wake);
        // keep exact long tick for Morse timing so old worlds (>16M ticks) never drop odd ticks or partialTick fractions
        long baseTick = level.getGameTime() + Math.floorMod(pos.asLong(), 97L);
        float time = (baseTick % 72000L) + partialTick;
        boolean down = wake > 0.95f && TelegraphBlockEntity.keyDown(baseTick);
        float flash = TelegraphBlockEntity.crystalFlash(Math.floorMod(baseTick, TelegraphBlockEntity.CYCLE) + partialTick) * wake;
        Meshes baked = meshes();
        RenderType solid = Sprites.blocksCutoutNoCull();
        boolean showDetail = MachineParts.cameraDistSq(pose, 0.5f, 1.5f, 0.5f) < DETAIL_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.body().draw(buffers, solid, p, light, 0);

        VertexConsumer vc = buffers.getBuffer(solid);
        renderDynamicParts(vc, pose, buffers, p, light, stageLight, wake, flash, down, baseTick, partialTick, time, showDetail);
        if (showDetail) {
            renderOperator(pose, buffers, light, wake, down, time);
            renderSnowman(pose, buffers, stageLight, wake, flash, time);
        }
        pose.popPose();
    }

    private static int clampMinLight(int light) {
        return LightTexture.pack(Math.max(LightTexture.block(light), 5), LightTexture.sky(light));
    }

    private static void renderOperator(PoseStack pose, MultiBufferSource buffers, int light, float wake, boolean down, float time) {
        float bob = down ? -0.02f : 0f;
        CopperGolemPuppet.Arms arms = wake > 0.05f
                ? new CopperGolemPuppet.Arms(down ? -0.66f : -0.95f, 0.05f, -0.25f, -0.1f, 0.12f * Mth.sin(time * 0.03f))
                : new CopperGolemPuppet.Arms(0.1f, 0.12f, -0.15f, -0.08f, 0.6f * Mth.sin(time * 0.02f));
        CopperGolemPuppet.render(pose, buffers, light, OPERATOR_POS, FWD_NORTH,
                UP, 0.58f, new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0.12f + bob), 1, null, arms);
    }

    private static void renderDynamicParts(VertexConsumer vc, PoseStack pose, MultiBufferSource buffers, PoseStack.Pose p,
                                           int light, int stageLight, float wake, float flash, boolean down,
                                           long baseTick, float partialTick, float time, boolean showDetail) {
        TextureAtlasSprite whiteSprite = sprite(WHITE);
        renderRunePanel(vc, p, light, wake, time);
        renderCryoCoils(vc, p, light, wake, flash, time);
        renderMastCrystals(vc, pose, stageLight, wake, flash, time);
        renderDeskLampAndKey(vc, pose, p, whiteSprite, light, wake, down);
        renderPavilionGlows(vc, pose, whiteSprite, stageLight, wake, flash, time);
        if (wake >= 0.95f) {
            renderMorsePulses(vc, p, whiteSprite, baseTick, partialTick);
        }
        renderMirrorPortal(vc, pose, buffers, whiteSprite, stageLight, wake, flash, time, showDetail);
    }

    private static void renderRunePanel(VertexConsumer vc, PoseStack.Pose p, int light, float wake, float time) {
        float glow = 0.35f + 0.65f * wake * (0.75f + 0.25f * Mth.sin(time * 0.15f));
        int rune = 0xFF000000 | ((int) (0x40 * glow) << 16) | ((int) (0xF0 * glow) << 8) | (int) (0xE8 * glow);
        fitWall(vc, p, -14f, 2.5f, -2f, 8.5f, -0.06f, RUNES_WIDE, rune, wake > 0.05f ? LightTexture.FULL_BRIGHT : light);
    }

    private static void renderCryoCoils(VertexConsumer vc, PoseStack.Pose p, int light, float wake, float flash, float time) {
        boolean active = wake > 0.05f;
        float pulse = 0.42f + 0.45f * wake + 0.13f * flash + 0.06f * wake * Mth.sin(time * 0.18f);
        int colTint = active ? rgb(0.55f * pulse + 0.3f, 0.92f * pulse + 0.08f, 1f) : 0xFF5A889A;
        int colLight = active ? LightTexture.FULL_BRIGHT : light;
        TextureAtlasSprite coilSprite = sprite(CRYO_COIL);
        for (float side : COIL_SIDES) {
            float cx = MAST_X + side * 7.6f;
            box(vc, p, cx - 1.0f, 17.2f, MAST_Z - 1.0f, cx + 1.0f, 29.3f, MAST_Z + 1.0f, coilSprite, colTint, colLight);
        }
    }

    private static void renderMastCrystals(VertexConsumer vc, PoseStack pose, int stageLight, float wake, float flash, float time) {
        // spinning main crystal inside the mast truss
        float b = Math.min(1f, 0.62f + 0.23f * wake + 0.4f * flash);
        int crystal = rgb(b, Math.min(1f, b * 0.9f + 0.25f * flash), b);
        TextureAtlasSprite crystalSprite = sprite(CRYSTAL);
        pose.pushPose();
        pose.translate(MAST_X * PIXEL, 24f * PIXEL, MAST_Z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(45f + time * (0.4f + 2f * flash) * wake));
        PoseStack.Pose gp = pose.last();
        box(vc, gp, -2.0f, -2.5f, -2.0f, 2.0f, 2.5f, 2.0f, crystalSprite, crystal, LightTexture.FULL_BRIGHT);
        box(vc, gp, -1.4f, -4.5f, -1.4f, 1.4f, 4.5f, 1.4f, crystalSprite, crystal, LightTexture.FULL_BRIGHT);
        box(vc, gp, -0.7f, -6.3f, -0.7f, 0.7f, 6.3f, 0.7f, crystalSprite, crystal, LightTexture.FULL_BRIGHT);
        pose.popPose();

        // pale-cyan cryo-crystal finial crown atop the pavilion canopy
        boolean active = wake > 0.05f;
        int finialTint = active ? rgb(0.55f + 0.45f * flash, 0.92f + 0.08f * flash, 1f) : 0xFF7BB8CC;
        int finialLight = active ? LightTexture.FULL_BRIGHT : stageLight;
        box(vc, pose.last(), MAST_X - 0.65f, 55.32f, MAST_Z - 0.65f, MAST_X + 0.65f, 58.5f, MAST_Z + 0.65f, crystalSprite, finialTint, finialLight);
        box(vc, pose.last(), MAST_X - 1.35f, 55.32f, MAST_Z - 0.35f, MAST_X - 0.68f, 57.1f, MAST_Z + 0.35f, crystalSprite, finialTint, finialLight);
        box(vc, pose.last(), MAST_X + 0.68f, 55.32f, MAST_Z - 0.35f, MAST_X + 1.35f, 57.1f, MAST_Z + 0.35f, crystalSprite, finialTint, finialLight);
    }

    private static void renderPavilionGlows(VertexConsumer vc, PoseStack pose, TextureAtlasSprite whiteSprite,
                                            int stageLight, float wake, float flash, float time) {
        PoseStack.Pose p = pose.last();
        // warm glowing corner brass lanterns hanging from canopy eaves
        for (int i = 0; i < LANTERN_CORNERS.length; i++) {
            float[] c = LANTERN_CORNERS[i];
            float flicker = 0.88f + 0.12f * Mth.sin(time * 0.22f + i * 1.7f);
            int amber = rgb(1f * flicker, 0.78f * flicker, 0.34f * flicker);
            float lx = MAST_X + c[0], lz = MAST_Z + c[1];
            box(vc, p, lx - 0.46f, 45.87f, lz - 0.46f, lx + 0.46f, 47.48f, lz + 0.46f, whiteSprite, amber, LightTexture.FULL_BRIGHT);
        }
    }

    private static void renderMirrorPortal(VertexConsumer vc, PoseStack pose, MultiBufferSource buffers, TextureAtlasSprite whiteSprite,
                                           int stageLight, float wake, float flash, float time, boolean showDetail) {
        boolean active = wake > 0.05f;
        TextureAtlasSprite portalSprite = sprite(MIRROR_PORTAL);
        TextureAtlasSprite runeSprite = sprite(GIMBAL_RUNES);

        pose.pushPose();
        pose.translate((MAST_X + MIRROR_DX) * PIXEL, MIRROR_Y * PIXEL, (MAST_Z + MIRROR_DZ) * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(MIRROR_YAW));

        // Glowing cyan astrolabe rune ring (front and back faces separated from portal & brass frame)
        int runeColor = active ? rgb(0.65f + 0.35f * flash, 0.95f, 1f) : 0xFF6B7B85;
        int runeLight = active ? LightTexture.FULL_BRIGHT : stageLight;
        PoseStack.Pose mp = pose.last();
        doubleSidedSpriteQuad(vc, mp, 4.85f, 0.34f, runeSprite, runeColor, runeLight);

        // Swirling cyan-violet magic portal-mirror disc (dims & frosts when idle)
        int portalColor = active
                ? rgb(0.75f + 0.25f * wake + 0.18f * flash, 0.88f + 0.12f * wake, 1f)
                : rgb(0.30f, 0.44f, 0.56f);
        int portalLight = active ? LightTexture.FULL_BRIGHT : stageLight;
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(time * 0.8f * wake));
        doubleSidedSpriteQuad(vc, pose.last(), 3.72f, 0.20f, portalSprite, portalColor, portalLight);
        pose.popPose();

        // Expanding pulsing cyan signal rings radiating toward the Snowman when active and nearby
        if (active && showDetail) {
            VertexConsumer tvc = buffers.getBuffer(Sprites.blocksTranslucent());
            float speed = 0.045f + 0.025f * flash;
            for (int rIdx = 0; rIdx < 3; rIdx++) {
                float phase = (time * speed + rIdx / 3f) % 1f;
                float zOff = 0.55f + phase * 3.55f;
                float radius = 1.25f + phase * 1.95f;
                float alpha = Mth.sin(phase * Mth.PI) * 0.72f * wake * (0.75f + 0.25f * flash);
                if (alpha <= 0.02f) {
                    continue;
                }
                int aByte = (int) (Mth.clamp(alpha, 0f, 1f) * 255f);
                int ringColor = (aByte << 24) | (0x55 << 16) | (0xF2 << 8) | 0xFF;
                float halfSeg = radius * 0.268f; // tan(15 deg) for 12-sided ring
                for (int s = 0; s < 12; s++) {
                    pose.pushPose();
                    pose.mulPose(Axis.ZP.rotationDegrees(s * 30f));
                    box(tvc, pose.last(), -halfSeg, radius - 0.11f, zOff - 0.05f, halfSeg, radius + 0.11f, zOff + 0.05f,
                            whiteSprite, ringColor, LightTexture.FULL_BRIGHT);
                    pose.popPose();
                }
            }
        }
        pose.popPose();
    }

    private static void doubleSidedSpriteQuad(VertexConsumer vc, PoseStack.Pose p, float halfSize, float zOffset,
                                              TextureAtlasSprite s, int color, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        quad(vc, p, -halfSize, -halfSize, zOffset, halfSize, -halfSize, zOffset,
                halfSize, halfSize, zOffset, -halfSize, halfSize, zOffset, u0, v0, u1, v1, color, light, 0, 0, 1);
        quad(vc, p, halfSize, -halfSize, -zOffset, -halfSize, -halfSize, -zOffset,
                -halfSize, halfSize, -zOffset, halfSize, halfSize, -zOffset, u0, v0, u1, v1, color, light, 0, 0, -1);
    }

    private static void renderSnowman(PoseStack pose, MultiBufferSource buffers, int stageLight, float wake, float flash, float time) {
        float blend = smoothstep(Mth.clamp(wake, 0f, 1f));
        float idleYaw = 4f * Mth.sin(time * 0.025f);
        float idlePitch = 2f + 2f * Mth.sin(time * 0.04f);

        float bob = 0f, squash = 0f, headYaw = idleYaw, headPitch = idlePitch;
        SNOW_L.set(SnowmanPuppet.REST_LEFT);
        SNOW_R.set(SnowmanPuppet.REST_RIGHT);

        if (blend > 0.005f) {
            float cycle = (time / 160f) % 1f;
            int phase = Math.min(3, (int) (cycle * 4f));
            float local = (cycle * 4f) - phase;
            float hop = Math.abs(Mth.sin(time * 0.24f));
            float activeBob = 1.1f * hop + 1.4f * flash;
            float activeSquash = 0.06f * (1f - hop);
            float activeYaw, activePitch;

            switch (phase) {
                case 0 -> {
                    // wide-open theatrical charades arms
                    float open = smoothstep(Mth.sin(local * Mth.PI));
                    TARGET_L.set(12.5f, 22.0f + 2f * open, 6.5f);
                    TARGET_R.set(-12.5f, 22.0f + 2f * open, 6.5f);
                    activeYaw = 10f * Mth.sin(time * 0.12f);
                    activePitch = -10f;
                }
                case 1 -> {
                    // high enthusiastic wave toward the mirror
                    float wave = Mth.sin(time * 0.45f);
                    TARGET_L.set(9.5f, 14.0f, 3.5f);
                    TARGET_R.set(-8.5f + 3.0f * wave, 28.0f, 4.5f + 1.5f * wave);
                    activeYaw = -12f;
                    activePitch = -14f;
                }
                case 2 -> {
                    // emphatic double-hand push toward the portal-mirror
                    float push = 0.5f + 0.5f * Mth.sin(local * Mth.TWO_PI * 2f) + 0.35f * flash;
                    TARGET_L.set(4.2f, 19.5f, 10.5f + 2.8f * push);
                    TARGET_R.set(-4.2f, 19.5f, 10.5f + 2.8f * push);
                    activeYaw = 4f * Mth.sin(time * 0.2f);
                    activePitch = -6f + 6f * push;
                    activeSquash += 0.05f * push;
                }
                default -> {
                    // curious head tilts & alternating charades gestures
                    float alt = Mth.sin(local * Mth.TWO_PI);
                    TARGET_L.set(8.5f, 21.0f + 5.0f * alt, 7.0f);
                    TARGET_R.set(-8.5f, 21.0f - 5.0f * alt, 7.0f);
                    activeYaw = 18f * Mth.sin(local * Mth.TWO_PI);
                    activePitch = -12f;
                }
            }
            bob = Mth.lerp(blend, 0f, activeBob);
            squash = Mth.lerp(blend, 0f, activeSquash);
            headYaw = Mth.lerp(blend, idleYaw, activeYaw);
            headPitch = Mth.lerp(blend, idlePitch, activePitch);
            SNOW_L.lerp(TARGET_L, blend);
            SNOW_R.lerp(TARGET_R, blend);
        }

        SnowmanPuppet.Pose snowPose = new SnowmanPuppet.Pose(bob, squash, headYaw, headPitch, SNOW_L, SNOW_R);
        SnowmanPuppet.render(pose, buffers, stageLight, SNOW_POS, SNOW_YAW, SNOW_SCALE, SnowmanPuppet.Head.SNOW, snowPose, null,
                hp -> renderSnowmanHatAndScarf(hp, buffers, stageLight));
    }

    /** Blocky black-and-brass top hat + cozy red scarf in {@code headPart}'s local frame (+Y down, -Z forward). */
    private static void renderSnowmanHatAndScarf(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutoutNoCull());
        PoseStack.Pose p = pose.last();
        // Top hat (0.10 Snowman-px = 0.026 world-px clearance above head top y=-8.0; crown embeds inside wider brim)
        box(vc, p, -5.2f, -8.80f, -5.2f, 5.2f, -8.10f, 5.2f, DARK, 0xFF22252A, light);
        box(vc, p, -3.6f, -12.8f, -3.6f, 3.6f, -8.45f, 3.6f, DARK, 0xFF1A1C20, light);
        box(vc, p, -3.85f, -9.90f, -3.85f, 3.85f, -8.95f, 3.85f, BRASS, 0xFFE6C068, light);
        // Red scarf neck collar & hanging front tail
        box(vc, p, -4.45f, -0.95f, -4.45f, 4.45f, 0.25f, 4.45f, RED_WOOL, OPAQUE_WHITE, light);
        box(vc, p, 1.5f, 0.35f, -5.35f, 3.1f, 3.4f, -4.55f, RED_WOOL, OPAQUE_WHITE, light);
    }

    private static void renderDeskLampAndKey(VertexConsumer vc, PoseStack pose, PoseStack.Pose p, TextureAtlasSprite whiteSprite,
                                             int light, float wake, boolean down) {
        int bulb = down ? 0xFFFFE08A : (wake > 0.05f ? 0xFF8A7440 : 0xFF4A4030);
        box(vc, p, -6.0f, 17.6f, 2.3f, -3.0f, 19.2f, 4.7f, whiteSprite, bulb, down ? LightTexture.FULL_BRIGHT : light);
        if (down) {
            box(vc, p, -7.0f, 15.05f, 1.3f, -2.0f, 15.15f, 5.7f, whiteSprite, 0xFF8A7A4A, LightTexture.FULL_BRIGHT);
        }

        pose.pushPose();
        pose.translate(KEY_X * PIXEL, 16.2f * PIXEL, 4.6f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(down ? 6f : 0f));
        PoseStack.Pose kp = pose.last();
        box(vc, kp, -0.35f, -0.2f, -0.8f, 0.35f, 0.3f, 5.2f, BRASS, 0xFFF0D080, light);
        box(vc, kp, -0.8f, 0.3f, KEY_Z - 4.6f - 0.7f, 0.8f, 0.9f, KEY_Z - 4.6f + 0.7f, DARK, 0xFFFFFFFF, light);
        pose.popPose();
    }

    private static void renderMorsePulses(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite whiteSprite,
                                          long baseTick, float partialTick) {
        for (int k = 0; k < PULSE_TICKS; k++) {
            long s = baseTick - k;
            if (!TelegraphBlockEntity.keyPressed(s)) {
                continue;
            }
            float t = (k + partialTick) / PULSE_TICKS;
            if (t < 0f || t > 1f) {
                continue;
            }
            float y = MAST_BOTTOM + t * (MAST_TOP - MAST_BOTTOM);
            float fade = 1f - t * 0.5f;
            int c = PixelMesh.rgb(0.35f * fade, 0.95f * fade, 1f * fade);
            box(vc, p, MAST_X - 1.1f, y, MAST_Z - 7.9f, MAST_X + 1.1f, y + 2.4f, MAST_Z - 6.7f, whiteSprite, c, LightTexture.FULL_BRIGHT);
        }
    }

    // ------------------------------------------------------------------ baked static geometry

    private static void bakeBody(VertexConsumer vc, PoseStack pose) {
        bakeBase(vc, pose);
        bakeMast(vc, pose);
        bakeDeskAndKeyBase(vc, pose);
        bakePavilionStage(vc, pose, 0);
    }

    private static void bakeBase(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int white = 0xFFFFFFFF;
        int light = 0;
        box(vc, p, -16.3f, 0, -0.3f, 16.3f, 1.6f, 32.3f, DARK, white, light);
        box(vc, p, -16, 1.6f, 0, 16, 13, 32, RUST, OPAQUE_WHITE, light);
        box(vc, p, -15.6f, 13, 0.4f, 15.6f, 15, 31.6f, COPPER, OPAQUE_WHITE, light);
        for (float[] c : BASE_CORNERS) {
            box(vc, p, c[0], 0, c[1], c[0] + 2f, 15.4f, c[1] + 2f, BRASS, white, light);
        }
        box(vc, p, -16.2f, 9.5f, -0.2f, 16.2f, 10.5f, 32.2f, BRASS, 0xFFD8C090, light);
        box(vc, p, -16.2f, 14.6f, -0.4f, 16.2f, 15.6f, 1.0f, ICE, white, light);
        box(vc, p, -16.2f, 14.6f, 31f, 16.2f, 15.6f, 32.4f, ICE, white, light);
        box(vc, p, -16.4f, 14.6f, -0.4f, -15f, 15.6f, 32.4f, ICE, white, light);
        box(vc, p, 15f, 14.6f, -0.4f, 16.4f, 15.6f, 32.4f, ICE, white, light);
        for (float[] i : BASE_ICICLES) {
            box(vc, p, i[0], 14.6f - i[1], -0.6f, i[0] + 0.8f, 14.6f, 0.2f, ICE, white, light);
            box(vc, p, i[0] + 0.2f, 14.6f - i[1] - 0.8f, -0.4f, i[0] + 0.6f, 14.6f - i[1], 0f, ICE, white, light);
        }
        fitWall(vc, p, 2f, 5f, 7f, 10f, -0.06f, GAUGE, white, light);
        fitWall(vc, p, 9f, 5f, 14f, 10f, -0.06f, GAUGE, white, light);
        box(vc, p, 4f, 2f, -0.8f, 6f, 3.6f, 0f, DARK, white, light);
        box(vc, p, 10.5f, 2f, -0.8f, 12.5f, 3.6f, 0f, BRASS, 0xFFE0C070, light);
        box(vc, p, -14.6f, 2f, -0.5f, -1.4f, 2.5f, 0f, BRASS, white, light);
        box(vc, p, -14.6f, 8.5f, -0.5f, -1.4f, 9f, 0f, BRASS, white, light);
        box(vc, p, -14.6f, 2.5f, -0.5f, -14.0f, 8.5f, 0f, BRASS, white, light);
        box(vc, p, -2.0f, 2.5f, -0.5f, -1.4f, 8.5f, 0f, BRASS, white, light);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(90f));
        fitWall(vc, pose.last(), -14f, 3f, -6f, 11f, -16.06f, DIAL, white, light);
        fitWall(vc, pose.last(), -28f, 4f, -22f, 10f, -16.06f, GAUGE, white, light);
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90f));
        fitWall(vc, pose.last(), 6f, 3f, 14f, 11f, -16.06f, DIAL, white, light);
        pose.popPose();
        for (float[][] wall : SIDE_PANELS) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(wall[0][0]));
            for (int i = 1; i < wall.length; i++) {
                fitWall(vc, pose.last(), wall[i][0], 2.6f, wall[i][1], 8.9f, wall[0][1], PANEL, OPAQUE_WHITE, light);
            }
            pose.popPose();
        }
        for (float[] w : BAND_WALLS) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(w[0]));
            for (float x = w[2]; x < w[3] - 0.5f; x += 8f) {
                fitWall(vc, pose.last(), x, 10.7f, Math.min(x + 8f, w[3]), 12.7f, w[1], BAND, OPAQUE_WHITE, light);
            }
            pose.popPose();
        }
        box(vc, p, KEY_X + 1f, 15f, 8.4f, KEY_X + 1.8f, 15.7f, 19.8f, COPPER, white, light);
        box(vc, p, MAST_X, 15f, 18.8f, KEY_X + 1f, 15.7f, 19.8f, COPPER, white, light);
    }

    private static void bakeMast(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int white = 0xFFFFFFFF;
        int light = 0;
        float cx = MAST_X, cz = MAST_Z;
        box(vc, p, cx - 7, 15f, cz - 7, cx + 7, 17f, cz + 7, DARK, white, light);
        for (float[] c : CAGE_POSTS) {
            box(vc, p, cx + c[0], 17f, cz + c[1], cx + c[0] + 2f, 31f, cz + c[1] + 2f, BRASS, white, light);
        }
        for (float y = 19f; y < 30f; y += 1.6f) {
            box(vc, p, cx - 7.1f, y, cz - 7.1f, cx - 3.9f, y + 0.9f, cz - 3.9f, COPPER, white, light);
            box(vc, p, cx + 3.9f, y, cz - 7.1f, cx + 7.1f, y + 0.9f, cz - 3.9f, COPPER, white, light);
        }
        // 2 flanking Cryo-Source crystal coil column frames wrapped in aged-brass bands
        for (float side : new float[]{-1f, 1f}) {
            float colX = cx + side * 7.6f;
            box(vc, p, colX - 1.3f, 15.72f, cz - 1.3f, colX + 1.3f, 17.18f, cz + 1.3f, BRASS, OPAQUE_WHITE, light);
            box(vc, p, colX - 1.3f, 29.32f, cz - 1.3f, colX + 1.3f, 31.0f, cz + 1.3f, BRASS, OPAQUE_WHITE, light);
            for (float ry : COIL_RINGS) {
                box(vc, p, colX - 1.24f, ry, cz - 1.24f, colX + 1.24f, ry + 0.65f, cz + 1.24f, BRASS, 0xFFE6C884, light);
            }
        }
        // open central brass X-lattice truss on front and back
        for (float zOff : new float[]{-5.5f, 5.5f}) {
            limb(vc, pose, cx - 5.5f, 18f, cz + zOff, cx + 5.5f, 30f, cz + zOff, 0.75f, BRASS, light);
            limb(vc, pose, cx + 5.5f, 18f, cz + zOff + 0.04f, cx - 5.5f, 30f, cz + zOff + 0.04f, 0.75f, BRASS, light);
        }
        box(vc, p, cx - 0.85f, 23.15f, cz - 5.85f, cx + 0.85f, 24.85f, cz - 5.20f, BRASS, 0xFFF0D288, light);
        // stage support capital & Morse pulse conduit
        box(vc, p, cx - 7.2f, 31f, cz - 7.2f, cx + 7.2f, 32.5f, cz + 7.2f, BRASS, OPAQUE_WHITE, light);
        box(vc, p, cx - 7.4f, 32.2f, cz - 7.4f, cx + 7.4f, 33.0f, cz + 7.4f, ICE, OPAQUE_WHITE, light);
        box(vc, p, cx - 0.4f, MAST_BOTTOM, cz - 7.5f, cx + 0.4f, 31f, cz - 7.2f, DARK, 0xFF5A8898, light);
    }

    private static void bakeDeskAndKeyBase(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int white = 0xFFFFFFFF;
        int light = 0;
        box(vc, p, -6.5f, 15f, 3f, -2.5f, 15.7f, 7f, BRASS, white, light);
        limb(vc, pose, -4.5f, 15.6f, 6f, -4.5f, 19.6f, 6f, 0.7f, BRASS, light);
        limb(vc, pose, -4.5f, 19.6f, 6f, -4.5f, 20.2f, 4.2f, 0.6f, BRASS, light);
        box(vc, p, -7.5f, 19.2f, 1.8f, -1.5f, 20.6f, 5.2f, VERDIGRIS, white, light);
        box(vc, p, -14f, 15f, 2.5f, -9f, 16.2f, 8.5f, WALNUT, OPAQUE_WHITE, light);
        box(vc, p, -13.6f, 16.2f, 2.9f, -9.4f, 16.4f, 8.1f, WHITE, 0xFFE8DCC0, light);
        box(vc, p, -12.5f, 15f, 10f, -10.5f, 17f, 12f, DARK, white, light);
        box(vc, p, KEY_X - 1.7f, 15f, 2.8f, KEY_X + 1.7f, 15.6f, 8.4f, DARK, white, light);
        box(vc, p, KEY_X - 1f, 15.6f, 3.9f, KEY_X + 1f, 16.4f, 5.3f, BRASS, white, light);
        box(vc, p, KEY_X - 0.4f, 15.6f, 7.4f, KEY_X + 0.4f, 15.7f, 8.2f, BRASS, white, light);
    }

    private static void bakePavilionStage(VertexConsumer vc, PoseStack pose, int light) {
        pose.pushPose();
        pose.translate(MAST_X * PIXEL, 0f, MAST_Z * PIXEL);

        // Stage deck: oxidized-copper cornice, brass trim band, and raised dark-walnut floor (y = 33.05..35.50)
        bakeOctagonSlab(vc, pose, 33.05f, 35.10f, 8.40f, VERDIGRIS, OPAQUE_WHITE, light);
        bakeOctagonSlab(vc, pose, 33.55f, 34.35f, 8.55f, BRASS, 0xFFE0C078, light);
        bakeOctagonSlab(vc, pose, 35.12f, STAGE_FLOOR_Y, 7.65f, WALNUT, OPAQUE_WHITE, light);

        // Octagonal brass-and-verdigris ribbed canopy roof & cupola crown (y = 48.97..56.45)
        bakeOctagonSlab(vc, pose, 48.97f, 49.85f, 8.55f, BRASS, 0xFFE0C27A, light);
        bakeOctagonSlab(vc, pose, 49.88f, 51.60f, 7.95f, VERDIGRIS, OPAQUE_WHITE, light);
        bakeOctagonSlab(vc, pose, 51.62f, 53.35f, 5.75f, VERDIGRIS, OPAQUE_WHITE, light);
        bakeOctagonSlab(vc, pose, 53.37f, 54.85f, 3.55f, VERDIGRIS, OPAQUE_WHITE, light);
        bakeOctagonSlab(vc, pose, 54.88f, 55.40f, 2.35f, BRASS, 0xFFE6C884, light);

        // 8 octagonal radial assemblies: deck snow/icicles, columns, back/side snowflake balustrades, eave snow/icicles, dome ribs, cupola pinnacles
        float colAp = 7.45f, colS = colAp * TAN_22_5;
        float eaveS = 8.55f * TAN_22_5;
        for (int k = 0; k < 8; k++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(k * 45f));
            PoseStack.Pose rp = pose.last();

            // Deck snow rim & hanging icicles
            box(vc, rp, -2.75f, 35.14f, 7.72f, 2.75f, 35.68f, 8.65f, ICE, OPAQUE_WHITE, light);
            float icicleLen = STAGE_ICICLES[k];
            box(vc, rp, -1.6f, 33.05f - icicleLen, 7.80f, -0.8f, 33.15f, 8.45f, ICE, OPAQUE_WHITE, light);
            box(vc, rp, 0.9f, 33.05f - icicleLen * 0.72f, 7.85f, 1.5f, 33.15f, 8.40f, ICE, OPAQUE_WHITE, light);

            // Corner brass column (plinth + slender shaft + capital)
            box(vc, rp, colS - 0.58f, 35.12f, colAp - 0.58f, colS + 0.58f, 36.15f, colAp + 0.58f, BRASS, OPAQUE_WHITE, light);
            box(vc, rp, colS - 0.40f, 36.15f, colAp - 0.40f, colS + 0.40f, 48.05f, colAp + 0.40f, BRASS, OPAQUE_WHITE, light);
            box(vc, rp, colS - 0.58f, 48.05f, colAp - 0.58f, colS + 0.58f, 48.95f, colAp + 0.58f, BRASS, OPAQUE_WHITE, light);

            // Ornate brass snowflake balustrade railings along back/sides (open front 3 spans k=3,4,5)
            if (k <= 2 || k >= 6) {
                box(vc, rp, -2.52f, 35.55f, colAp - 0.24f, 2.52f, 36.00f, colAp + 0.24f, BRASS, OPAQUE_WHITE, light);
                box(vc, rp, -2.52f, 38.15f, colAp - 0.28f, 2.52f, 38.65f, colAp + 0.28f, BRASS, 0xFFEAD08C, light);
                box(vc, rp, -1.85f, 36.00f, colAp - 0.16f, -1.55f, 38.15f, colAp + 0.16f, BRASS, OPAQUE_WHITE, light);
                box(vc, rp, 1.55f, 36.00f, colAp - 0.16f, 1.85f, 38.15f, colAp + 0.16f, BRASS, OPAQUE_WHITE, light);
                // Central brass snowflake medallion
                box(vc, rp, -0.16f, 36.10f, colAp - 0.16f, 0.16f, 38.05f, colAp + 0.16f, BRASS, 0xFFF2D694, light);
                box(vc, rp, -0.95f, 36.92f, colAp - 0.19f, 0.95f, 37.24f, colAp + 0.19f, BRASS, 0xFFF2D694, light);
                limb(vc, pose, -0.72f, 36.36f, colAp + 0.03f, 0.72f, 37.80f, colAp + 0.03f, 0.28f, BRASS, light);
                limb(vc, pose, -0.72f, 37.80f, colAp - 0.03f, 0.72f, 36.36f, colAp - 0.03f, 0.28f, BRASS, light);
            }

            // Canopy eave snow rim, corner icicles, stepped dome snow dusting, aged-brass ribs & cupola pinnacle
            box(vc, rp, -2.85f, 49.60f, 7.90f, 2.85f, 50.35f, 8.85f, ICE, OPAQUE_WHITE, light);
            box(vc, rp, colS - 0.35f, 47.05f, 8.20f, colS + 0.35f, 49.10f, 8.75f, ICE, OPAQUE_WHITE, light);
            box(vc, rp, -0.45f, 47.55f, 8.25f, 0.25f, 49.10f, 8.70f, ICE, OPAQUE_WHITE, light);
            box(vc, rp, -2.2f, 51.62f, 5.95f, 2.2f, 52.05f, 7.65f, ICE, OPAQUE_WHITE, light);
            box(vc, rp, -1.5f, 53.37f, 3.75f, 1.5f, 53.75f, 5.45f, ICE, OPAQUE_WHITE, light);
            limb(vc, pose, eaveS, 49.85f, 8.55f, 0.95f, 55.15f, 2.30f, 0.65f, BRASS, light);
            box(vc, rp, 0.60f, 55.40f, 1.65f, 1.05f, 56.45f, 2.10f, BRASS, 0xFFEED08A, light);

            pose.popPose();
        }

        // 4 corner brass lantern cages under canopy eaves
        for (float[] c : LANTERN_CORNERS) {
            float lx = c[0], lz = c[1];
            PoseStack.Pose lp = pose.last();
            box(vc, lp, lx - 0.16f, 47.90f, lz - 0.16f, lx + 0.16f, 49.10f, lz + 0.16f, DARK, OPAQUE_WHITE, light);
            box(vc, lp, lx - 0.72f, 47.50f, lz - 0.72f, lx + 0.72f, 47.90f, lz + 0.72f, BRASS, OPAQUE_WHITE, light);
            box(vc, lp, lx - 0.72f, 45.50f, lz - 0.72f, lx + 0.72f, 45.85f, lz + 0.72f, BRASS, OPAQUE_WHITE, light);
            for (float sx : new float[]{-0.52f, 0.52f}) {
                for (float sz : new float[]{-0.52f, 0.52f}) {
                    box(vc, lp, lx + sx - 0.11f, 45.85f, lz + sz - 0.11f, lx + sx + 0.11f, 47.50f, lz + sz + 0.11f, BRASS, OPAQUE_WHITE, light);
                }
            }
        }

        // Brass astrolabe gimbal pedestal cradle & 12-segment sculpted ring
        pose.pushPose();
        pose.translate(MIRROR_DX * PIXEL, MIRROR_Y * PIXEL, MIRROR_DZ * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(MIRROR_YAW));
        PoseStack.Pose gp = pose.last();
        // Pedestal bolted to walnut floor (relative to MIRROR_Y = 41.3, floor is y = -5.8)
        box(vc, gp, -2.2f, -5.80f, -1.0f, 2.2f, -5.30f, 1.0f, BRASS, OPAQUE_WHITE, light);
        limb(vc, pose, -1.8f, -5.4f, 0f, -5.6f, -0.5f, 0f, 0.65f, BRASS, light);
        limb(vc, pose, 1.8f, -5.4f, 0f, 5.6f, -0.5f, 0f, 0.65f, BRASS, light);
        box(vc, gp, -5.95f, -0.60f, -0.60f, -5.15f, 0.60f, 0.60f, BRASS, 0xFFEED08A, light);
        box(vc, gp, 5.15f, -0.60f, -0.60f, 5.95f, 0.60f, 0.60f, BRASS, 0xFFEED08A, light);
        for (int i = 0; i < 12; i++) {
            float tz = (i % 2 == 0) ? 0.48f : 0.45f;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 30f));
            box(vc, pose.last(), -1.36f, 4.72f, -tz, 1.36f, 5.36f, tz, BRASS, OPAQUE_WHITE, light);
            if (i % 3 == 0) {
                box(vc, pose.last(), -0.45f, 5.36f, -0.58f, 0.45f, 5.82f, 0.58f, BRASS, 0xFFF2D288, light);
            }
            pose.popPose();
        }
        pose.popPose();

        pose.popPose();
    }

    /** Watertight octagonal slab centered at XZ (0, 0) spanning y0..y1 with apothem r (zero overlapping coplanar faces). */
    private static void bakeOctagonSlab(VertexConsumer vc, PoseStack pose, float y0, float y1, float r,
                                        ResourceLocation tex, int color, int light) {
        TextureAtlasSprite spr = sprite(tex);
        PoseStack.Pose p = pose.last();
        float s = r * TAN_22_5;
        octFace(vc, p, y1, r, s, spr, color, light, true);
        octFace(vc, p, y0, r, s, spr, color, light, false);
        for (int k = 0; k < 8; k++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(k * 45f));
            float u0 = spr.getU(0.5f - s / (2f * r)), u1 = spr.getU(0.5f + s / (2f * r));
            float v0 = spr.getV(1f - Math.min(1f, (y1 - y0) / 16f)), v1 = spr.getV(1f);
            quad(vc, pose.last(), -s, y0, r, s, y0, r, s, y1, r, -s, y1, r, u0, v0, u1, v1, color, light, 0, 0, 1);
            pose.popPose();
        }
    }

    private static void octFace(VertexConsumer vc, PoseStack.Pose p, float y, float r, float s,
                                TextureAtlasSprite spr, int color, int light, boolean top) {
        float ny = top ? 1f : -1f;
        // 3 non-overlapping strips: center rectangle + front (-Z) trapezoid + back (+Z) trapezoid
        octQuad(vc, p, y, r, spr, color, light, ny, top, -r, s, r, s, r, -s, -r, -s, -r, r, -s, s);
        octQuad(vc, p, y, r, spr, color, light, ny, top, -r, -s, r, -s, s, -r, -s, -r, -r, r, -r, -s);
        octQuad(vc, p, y, r, spr, color, light, ny, top, -s, r, s, r, r, s, -r, s, -r, r, s, r);
    }

    private static void octQuad(VertexConsumer vc, PoseStack.Pose p, float y, float r, TextureAtlasSprite spr,
                                int color, int light, float ny, boolean top,
                                float x0, float z0, float x1, float z1, float x2, float z2, float x3, float z3,
                                float uMinX, float uMaxX, float vMinZ, float vMaxZ) {
        float u0 = spr.getU(0.5f + uMinX / (2f * r)), u1 = spr.getU(0.5f + uMaxX / (2f * r));
        float v0 = spr.getV(0.5f + vMinZ / (2f * r)), v1 = spr.getV(0.5f + vMaxZ / (2f * r));
        if (top) {
            quad(vc, p, x0, y, z0, x1, y, z1, x2, y, z2, x3, y, z3, u0, v0, u1, v1, color, light, 0, ny, 0);
        } else {
            quad(vc, p, x3, y, z3, x2, y, z2, x1, y, z1, x0, y, z0, u0, v0, u1, v1, color, light, 0, ny, 0);
        }
    }
}
