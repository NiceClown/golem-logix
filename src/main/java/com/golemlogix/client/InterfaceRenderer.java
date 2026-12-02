package com.golemlogix.client;

import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.client.render.StandaloneModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Moving parts of the Interface: turbines in the funnels on all six sides and pendulums of flat metronomes on the four side faces.
 */
public class InterfaceRenderer extends LegacyBer<InterfaceBlockEntity> {
    public static final Identifier TURBINE = StandaloneModels.TURBINE;
    public static final Identifier PENDULUM = StandaloneModels.PENDULUM;
    private static final Direction[] DIRS = Direction.values();
    /**
     * Metronomes lying flat on the side faces (as in tools/Interface.java: left of the funnel as seen by the viewer, axis at height 5.2,
     * in front of the body at depth 0.42 from the block plane): x, z of the axis in pixels and the rotation of the pendulum model facing outwards.
     */
    private static final float[][] METRONOMES = {{13.15f, 0.42f, 0f}, {2.85f, 15.58f, 180f}, {0.42f, 2.85f, 90f}, {15.58f, 13.15f, -90f}};
    private static final Direction[] METRONOME_DIRS = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final float PIVOT_Y = 5.2f;
    /** Pendulum swing: in the face plane it touches neither the funnel nor the frame edge. */
    private static final float SWING = 11f;
    private static final BlockPos.MutableBlockPos SCRATCH_POS = new BlockPos.MutableBlockPos();

    private record Meshes(TextureAtlasSprite atlasMark, List<BakedQuad> turbineMark, List<BakedQuad> pendulumMark,
                          BerBuffers.Baked turbine, BerBuffers.Baked pendulum) {
    }

    private static Meshes meshes;

    private static Meshes meshes() {
        TextureAtlasSprite atlasMark = Sprites.block(MachineParts.BRASS);
        List<BakedQuad> turbineQuads = StandaloneModels.quads(TURBINE);
        List<BakedQuad> pendulumQuads = StandaloneModels.quads(PENDULUM);
        if (meshes == null || meshes.atlasMark() != atlasMark
                || meshes.turbineMark() != turbineQuads || meshes.pendulumMark() != pendulumQuads) {
            meshes = new Meshes(atlasMark, turbineQuads, pendulumQuads,
                    BerBuffers.bake((vc, p) -> StandaloneModels.render(p.last(), vc, turbineQuads, 1f, 1f, 1f, 0, OverlayTexture.NO_OVERLAY)),
                    BerBuffers.bake((vc, p) -> StandaloneModels.render(p.last(), vc, pendulumQuads, 1f, 1f, 1f, 0, OverlayTexture.NO_OVERLAY)));
        }
        return meshes;
    }

    public static void clearBaked() {
        meshes = null;
    }

    public InterfaceRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 36;
    }

    @Override
    public void render(InterfaceBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        BlockPos pos = be.getBlockPos();
        int visibleMask = 0;
        for (Direction d : DIRS) {
            if (MachineParts.isFaceVisible(pose,
                    0.5f + 0.5f * d.getStepX(), 0.5f + 0.5f * d.getStepY(), 0.5f + 0.5f * d.getStepZ(), d, -0.05)
                    && (level == null || !level.getBlockState(SCRATCH_POS.setWithOffset(pos, d)).isSolidRender())) {
                visibleMask |= 1 << d.ordinal();
            }
        }
        if (visibleMask == 0) {
            return;
        }

        Meshes baked = meshes();
        RenderType cutout = Sheets.cutoutBlockSheet();
        float spin = Mth.lerp(partialTick, be.spinPrev, be.spin);
        float activity = Mth.lerp(partialTick, be.activityPrev, be.activity);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);

        for (Direction d : DIRS) {
            if ((visibleMask & (1 << d.ordinal())) == 0) {
                continue;
            }
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            switch (d) {
                case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                case UP -> pose.mulPose(Axis.XP.rotationDegrees(90));
                case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                default -> {
                }
            }
            // neighbouring sides spin in opposite directions, like gears
            pose.mulPose(Axis.ZP.rotationDegrees(d.ordinal() % 2 == 0 ? spin : -spin));
            pose.translate(-0.5, -0.5, -0.5);
            baked.turbine().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }

        // pendulum: upside down (axis at the bottom), swings in the face plane; the swing grows with the spin-up, neighbouring faces are in antiphase
        for (int i = 0; i < METRONOMES.length; i++) {
            if ((visibleMask & (1 << METRONOME_DIRS[i].ordinal())) == 0) {
                continue;
            }
            float[] m = METRONOMES[i];
            float swing = SWING * activity * Mth.sin(phase + i * Mth.HALF_PI);
            pose.pushPose();
            pose.translate(m[0] / 16f, PIVOT_Y / 16f, m[1] / 16f);
            pose.mulPose(Axis.YP.rotationDegrees(m[2]));
            pose.mulPose(Axis.ZP.rotationDegrees(swing));
            pose.translate(-0.5, 0, -0.5);
            baked.pendulum().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }
    }
}
