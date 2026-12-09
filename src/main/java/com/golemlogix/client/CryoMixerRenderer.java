package com.golemlogix.client;

import com.golemlogix.blockentity.CryoMixerBlockEntity;
import com.golemlogix.blocks.CryoMixerBlock;
import com.golemlogix.client.render.Baked;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.CRYO;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.scaledRgb;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Pure 16x16 Cryo-Mixer renderer, two blocks high, drawn from its lower block: a dark brick plinth with a glowing
 * cyan sight-tube, louvred bronze/brass wings around a verdigris module with a gauge and spinning gear, a front
 * output tray holding snow/ice cubes, twin upper glass flasks (water left, Cryo-Source with a glowing spiral right),
 * and a copper golem tending the side valve.
 */
public class CryoMixerRenderer implements BlockEntityRenderer<CryoMixerBlockEntity> {
    private static final ResourceLocation WATER = mcBlock("water_still"), GLOW = mcBlock("white_concrete");
    private static final int[] SPIRAL_COLORS = {0x5CE6F8, 0x7A5CFF, 0xC03CB0};
    private static final float FLASK_BOTTOM = 17.06f, FLASK_TOP = 27.4f, WATER_X = 12.1f, CRYO_X = 3.9f, FLASK_Z = 8f;
    private static final float[] FLASK_CENTERS_X = {WATER_X, CRYO_X};

    private static final Vector3f GOLEM_POS = new Vector3f(-2.1f * PIXEL, 6.6f * PIXEL, 3.5f * PIXEL);
    private static final Vector3f FWD_EAST = new Vector3f(1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final double CREW_SIGHT_SQ = 32.0 * 32.0;
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    private record Meshes(int atlasEpoch, Baked lower, Baked upper, Baked gear,
                          Baked bracket, Baked wheel) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    Baked.bake(CryoMixerRenderer::bakeLower),
                    Baked.bake(CryoMixerRenderer::bakeUpper),
                    Baked.bake(CryoMixerRenderer::bakeGear),
                    Baked.bake((vc, p) -> {
                        box(vc, p.last(), 0f, 6f, 3f, 1f, 15f, 4f, Sc16Tex.COPPER, WHITE, 0);
                        box(vc, p.last(), -4f, 6f, 2f, 1f, 7f, 6f, Sc16Tex.IRON, WHITE, 0);
                    }),
                    Baked.bake((vc, p) -> MachineParts.wheelX(vc, p, 0f, 0f, 0f, 2.0f, 0f, 0)));
        }
        return meshes;
    }

    public CryoMixerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRenderOffScreen(CryoMixerBlockEntity be) {
        return true;
    }

    @Override
    public boolean shouldRender(CryoMixerBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CryoMixerBlock.FACING) || !state.hasProperty(CryoMixerBlock.SECTION)
                || state.getValue(CryoMixerBlock.SECTION) != 0) {
            return false;
        }
        return BlockEntityRenderer.super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(CryoMixerBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 0.6, p.getY(), p.getZ() - 0.6, p.getX() + 1.6, p.getY() + 2.1, p.getZ() + 1.6);
    }

    @Override
    public void render(CryoMixerBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(CryoMixerBlock.FACING)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        int light = LevelRenderer.getLightColor(level, pos.above());
        int lightTop = LevelRenderer.getLightColor(level, pos.above(2));
        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float water = Mth.lerp(partialTick, be.waterPrev, be.waterLevel);
        float cryo = Mth.lerp(partialTick, be.cryoPrev, be.cryoLevel);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        Direction facing = state.getValue(CryoMixerBlock.FACING);
        double distSq = MachineParts.cameraDistSq(pose, 0.5f, 1.0f, 0.5f);
        boolean showCrew = distSq < CREW_SIGHT_SQ;
        float golemTurn = showCrew ? MachineParts.golemTurn(level, pos, facing, 2) : 0f;
        Meshes baked = meshes();
        RenderType solid = Sprites.blocksCutout();

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.lower().draw(buffers, solid, p, light, 0);
        baked.upper().draw(buffers, solid, p, lightTop, 0);

        pose.pushPose();
        pose.translate(8f * PIXEL, 8.6f * PIXEL, 1.6f * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(phase * 40f));
        baked.gear().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();

        VertexConsumer vc = buffers.getBuffer(solid);
        float glow = 0.25f + 0.75f * work * (0.8f + 0.2f * Mth.sin(phase * 0.9f));
        int rune = 0xFF000000 | ((int) (0x50 * glow) << 16) | ((int) (0xF0 * glow) << 8) | (int) (0xE8 * glow);
        boolean showTubeDetail = distSq < 36.0 * 36.0;
        float animPhase = phase * 4.5f + ((level.getGameTime() % 72000L) + partialTick) * 0.35f;
        MachineParts.plinthSightTube(vc, p, 1.6f, 1.7f, 14.4f, 4.5f, 1.0f, rune, work > 0.05f,
                animPhase, 0f, light, showTubeDetail);

        renderTrayOutput(vc, p, be.clientTray(), light);
        if (showTubeDetail) {
            renderSpiral(vc, pose, cryo, phase, work);
        }
        if (showCrew) {
            renderGolemBracket(baked, solid, pose, buffers, golemTurn, light, work, phase);
        }
        renderFluidsAndGlass(p, buffers, water, cryo, lightTop);
        pose.popPose();
    }

    private static void renderTrayOutput(VertexConsumer vc, PoseStack.Pose p, int tray, int light) {
        if (tray == 0) {
            return;
        }
        TextureAtlasSprite cubeSprite = sprite(tray < 0 ? Sc16Tex.ICE : Sc16Tex.SNOW);
        for (int i = 0; i < Math.min(3, Math.abs(tray)); i++) {
            float x0 = 10.3f + i * 1.5f;
            float y0 = 6.2f + (i == 1 ? 0.3f : 0f);
            box(vc, p, x0, y0, -0.6f + (i % 2) * 0.6f, x0 + 2.2f, y0 + 2.2f, 1.6f + (i % 2) * 0.6f, cubeSprite, WHITE, light);
        }
    }

    private static void renderGolemBracket(Meshes baked, RenderType solid, PoseStack pose, MultiBufferSource buffers,
                                           float golemTurn, int light, float work, float phase) {
        float turn = work > 0.05f ? phase * 30f : 0f;
        PoseStack.Pose bp = SCRATCH_POSE.last();
        bp.pose().set(pose.last().pose());
        bp.normal().set(pose.last().normal());
        if (golemTurn != 0f) {
            SCRATCH_QUAT.rotationY(golemTurn * Mth.DEG_TO_RAD);
            bp.pose().rotateAround(SCRATCH_QUAT, 0.5f, 0.5f, 0.5f);
            bp.normal().rotate(SCRATCH_QUAT);
        }
        baked.bracket().draw(buffers, solid, bp, light, 0);

        SCRATCH_QUAT.rotationX(turn * Mth.DEG_TO_RAD);
        bp.pose().translate(-0.2f * PIXEL, 10.4f * PIXEL, 3.5f * PIXEL).rotate(SCRATCH_QUAT);
        bp.normal().rotate(SCRATCH_QUAT);
        baked.wheel().draw(buffers, solid, bp, light, 0);

        bp.pose().set(pose.last().pose());
        bp.normal().set(pose.last().normal());
        if (golemTurn != 0f) {
            SCRATCH_QUAT.rotationY(golemTurn * Mth.DEG_TO_RAD);
            bp.pose().rotateAround(SCRATCH_QUAT, 0.5f, 0.5f, 0.5f);
            bp.normal().rotate(SCRATCH_QUAT);
        }
        float reach = work > 0.05f ? -1.1f + 0.12f * Mth.sin(phase * 0.8f) : -0.85f;
        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(reach, 0.2f, reach, -0.2f, 0.15f * Mth.sin(phase * 0.05f));
        CopperGolemPuppet.render(SCRATCH_POSE, buffers, light, GOLEM_POS, FWD_EAST,
                UP, 0.36f, new CopperGolemPuppet.Anim(phase * 0.5f, false, false, 0.08f), 1, null, arms);
    }

    private static void renderFluidsAndGlass(PoseStack.Pose p, MultiBufferSource buffers, float water, float cryo, int lightTop) {
        VertexConsumer tv = buffers.getBuffer(Sprites.blocksTranslucent());
        float span = FLASK_TOP - FLASK_BOTTOM - 0.2f;
        if (water > 0.01f) {
            float top = FLASK_BOTTOM + 0.1f + span * Math.min(1f, water);
            box(tv, p, WATER_X - 2.4f, FLASK_BOTTOM + 0.1f, FLASK_Z - 2.9f, WATER_X + 2.4f, top, FLASK_Z + 2.9f, WATER, 0xD0386EC8, lightTop);
        }
        if (cryo > 0.01f) {
            float top = FLASK_BOTTOM + 0.1f + span * Math.min(1f, cryo);
            box(tv, p, CRYO_X - 2.4f, FLASK_BOTTOM + 0.1f, FLASK_Z - 2.9f, CRYO_X + 2.4f, top, FLASK_Z + 2.9f, CRYO, 0xC8FFFFFF,
                    LightTexture.FULL_BRIGHT);
        }
        TextureAtlasSprite glassSprite = sprite(Sc16Tex.GLASS);
        box(tv, p, WATER_X - 2.8f, FLASK_BOTTOM, FLASK_Z - 3.3f, WATER_X + 2.8f, FLASK_TOP, FLASK_Z + 3.3f, glassSprite, WHITE, lightTop);
        box(tv, p, CRYO_X - 2.8f, FLASK_BOTTOM, FLASK_Z - 3.3f, CRYO_X + 2.8f, FLASK_TOP, FLASK_Z + 3.3f, glassSprite, WHITE, lightTop);
    }

    private static void bakeLower(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 0f, 0f, 0f, 16f, 1f, 16f, Sc16Tex.IRON, WHITE, 0);
        box(vc, p, 1f, 1f, 1f, 15f, 5f, 15f, Sc16Tex.BRICK, WHITE, 0);
        box(vc, p, 1f, 5f, 1f, 15f, 6f, 15f, Sc16Tex.IRON, WHITE, 0);
        for (int[] s : new int[][]{{1, 5}, {11, 15}}) {
            box(vc, p, s[0], 6f, 2f, s[1], 15f, 14f, Sc16Tex.BRONZE, WHITE, 0);
            for (int y = 7; y <= 13; y += 2) {
                box(vc, p, s[0] - 0.3f, y, 1.5f, s[1] + 0.3f, y + 1f, 14.5f, Sc16Tex.BRASS, WHITE, 0);
            }
            box(vc, p, s[0], 15f, 1.5f, s[1], 16f, 14.5f, Sc16Tex.SNOW, WHITE, 0);
        }
        box(vc, p, 5f, 6f, 2f, 11f, 16f, 14f, Sc16Tex.FRAME, WHITE, 0);
        fitWall(vc, p, 6f, 11f, 10f, 15f, 1.8f, Sc16Tex.GAUGE, WHITE, 0);
        box(vc, p, 7f, 16f, 7f, 9f, 17f, 9f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, 0);
        box(vc, p, 9f, 5f, -2f, 15f, 6f, 2f, Sc16Tex.BRASS, Sc16Tex.BRASS_DIM, 0);
        box(vc, p, 9f, 6f, -2f, 15f, 7f, -1f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 9f, 6f, -1f, 10f, 7f, 2f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 14f, 6f, -1f, 15f, 7f, 2f, Sc16Tex.BRASS, WHITE, 0);
    }

    private static void bakeUpper(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        for (float cx : FLASK_CENTERS_X) {
            box(vc, p, cx - 3f, 16f, FLASK_Z - 3.5f, cx + 3f, 17f, FLASK_Z + 3.5f, Sc16Tex.BRONZE, WHITE, 0);
            box(vc, p, cx - 3f, FLASK_TOP + 0.04f, FLASK_Z - 3.6f, cx + 3f, FLASK_TOP + 1.2f, FLASK_Z + 3.6f, Sc16Tex.SNOW, WHITE, 0);
            box(vc, p, cx - 0.6f, FLASK_TOP + 1.2f, FLASK_Z - 0.6f, cx + 0.6f, 29f, FLASK_Z + 0.6f, Sc16Tex.COPPER, WHITE, 0);
        }
        box(vc, p, CRYO_X - 0.6f, 29f, FLASK_Z - 0.6f, WATER_X + 0.6f, 30f, FLASK_Z + 0.6f, Sc16Tex.COPPER, WHITE, 0);
        box(vc, p, 7.4f, 17f, 7.4f, 8.6f, 29f, 8.6f, Sc16Tex.COPPER, WHITE, 0);
        box(vc, p, 7f, 29f, 7f, 9f, 31f, 9f, Sc16Tex.BRASS, Sc16Tex.BRASS_HI, 0);
    }

    private static void bakeGear(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -1.6f, -1.6f, -0.3f, 1.6f, 1.6f, 0.3f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, -0.5f, -0.5f, -0.6f, 0.5f, 0.5f, 0f, Sc16Tex.IRON, WHITE, 0);
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f;
            float tx = Mth.cos(a) * 2.1f, ty = Mth.sin(a) * 2.1f;
            box(vc, p, tx - 0.45f, ty - 0.45f, -0.25f, tx + 0.45f, ty + 0.45f, 0.25f, Sc16Tex.BRASS, Sc16Tex.BRASS_DIM, 0);
        }
    }

    /** Three rings of glowing beads rising inside the Cryo-Source flask up to the liquid surface. */
    private static void renderSpiral(VertexConsumer vc, PoseStack pose, float level, float phase, float work) {
        float top = FLASK_BOTTOM + 0.3f + (FLASK_TOP - FLASK_BOTTOM - 1f) * Math.min(1f, level);
        TextureAtlasSprite glowSprite = sprite(GLOW);
        for (int k = 0; k < SPIRAL_COLORS.length; k++) {
            float y = FLASK_BOTTOM + 2.2f + k * 3.0f;
            if (y > top) {
                break;
            }
            float b = 0.35f + 0.65f * (0.3f + 0.7f * work) * (0.6f + 0.4f * Mth.sin(phase * 1.4f - k * 1.3f));
            int col = scaledRgb(SPIRAL_COLORS[k], b);
            pose.pushPose();
            pose.translate(CRYO_X * PIXEL, y * PIXEL, FLASK_Z * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(phase * 30f + k * 40f));
            PoseStack.Pose p = pose.last();
            for (int i = 0; i < 8; i++) {
                float a = i * Mth.TWO_PI / 8f;
                float bx = Mth.cos(a) * 1.7f, bz = Mth.sin(a) * 1.7f, dy = i / 8f * 0.9f;
                box(vc, p, bx - 0.4f, dy - 0.3f, bz - 0.4f, bx + 0.4f, dy + 0.3f, bz + 0.4f, glowSprite, col, LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
    }
}
