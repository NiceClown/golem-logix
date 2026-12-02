package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * Moving parts of the Interface: turbines in the funnels on all six sides and pendulums of flat metronomes on the four side faces.
 */
public class InterfaceRenderer implements BlockEntityRenderer<InterfaceBlockEntity> {
    public static final ModelResourceLocation TURBINE = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/golem_interface_turbine"));
    public static final ModelResourceLocation PENDULUM = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/golem_interface_pendulum"));
    private static final Direction[] DIRS = Direction.values();
    /**
     * Metronomes lying flat on the side faces (as in tools/Interface.java: left of the funnel as seen by the viewer, axis at height 5.2,
     * in front of the body at depth 0.42 from the block plane): x, z of the axis in pixels and the rotation of the pendulum model facing outwards.
     */
    private static final float[][] METRONOMES = MetronomeMath.SPECS;
    private static final Direction[] METRONOME_DIRS = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final float PIVOT_Y = 5.2f;
    /** Pendulum swing: in the face plane it touches neither the funnel nor the frame edge. */
    private static final float SWING = 11f;
    private static final BlockPos.MutableBlockPos SCRATCH_POS = new BlockPos.MutableBlockPos();

    /** Pure-Java metronome geometry and rotation math (unit-tested without Minecraft bootstrap). */
    static final class MetronomeMath {
        static final float[][] SPECS = {{13.15f, 0.42f, 0f}, {2.85f, 15.58f, 180f}, {0.42f, 2.85f, 90f}, {15.58f, 13.15f, -90f}};

        private MetronomeMath() {
        }

        static int[] rotatedNormalXZ(float yawDeg) {
            double rad = Math.toRadians(yawDeg);
            return new int[]{Math.round((float) -Math.sin(rad)), Math.round((float) -Math.cos(rad))};
        }

        static boolean pivotMatchesFace(int index, int stepX, int stepZ) {
            float xPx = SPECS[index][0];
            float zPx = SPECS[index][1];
            if (stepZ < 0) return zPx < 1.0f;
            if (stepZ > 0) return zPx > 15.0f;
            if (stepX < 0) return xPx < 1.0f;
            if (stepX > 0) return xPx > 15.0f;
            return false;
        }
    }

    private record Meshes(TextureAtlasSprite atlasMark, BakedModel turbineModelMark, Baked turbine, Baked pendulum) {
    }

    private static Meshes meshes;

    public InterfaceRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** Clears pre-baked turbine and pendulum meshes on client resource reload. */
    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        TextureAtlasSprite atlasMark = PixelMesh.sprite(MachineParts.BRASS);
        BakedModel turbineModelMark = Minecraft.getInstance().getModelManager().getModel(TURBINE);
        if (meshes == null || meshes.atlasMark() != atlasMark || meshes.turbineModelMark() != turbineModelMark) {
            meshes = new Meshes(
                    atlasMark,
                    turbineModelMark,
                    Baked.bake((vc, p) -> Baked.drawModel(p.last(), vc, TURBINE)),
                    Baked.bake((vc, p) -> Baked.drawModel(p.last(), vc, PENDULUM))
            );
        }
        return meshes;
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
            if (!MachineParts.isFaceVisible(pose, 0.5f + 0.5f * d.getStepX(), 0.5f + 0.5f * d.getStepY(), 0.5f + 0.5f * d.getStepZ(), d, -0.05f)) {
                continue;
            }
            if (level != null && level.getBlockState(SCRATCH_POS.setWithOffset(pos, d)).isSolidRender(level, SCRATCH_POS)) {
                continue;
            }
            visibleMask |= 1 << d.ordinal();
        }
        if (visibleMask == 0) {
            return;
        }

        Meshes m = meshes();
        RenderType cutout = RenderType.cutout();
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
            m.turbine().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }

        // pendulum: upside down (axis at the bottom), swings in the face plane; the swing grows with the spin-up, neighbouring faces are in antiphase
        for (int i = 0; i < METRONOMES.length; i++) {
            if ((visibleMask & (1 << METRONOME_DIRS[i].ordinal())) == 0) {
                continue;
            }
            float[] spec = METRONOMES[i];
            float swing = SWING * activity * Mth.sin(phase + i * Mth.HALF_PI);
            pose.pushPose();
            pose.translate(spec[0] / 16f, PIVOT_Y / 16f, spec[1] / 16f);
            pose.mulPose(Axis.YP.rotationDegrees(spec[2]));
            pose.mulPose(Axis.ZP.rotationDegrees(swing));
            pose.translate(-0.5, 0, -0.5);
            m.pendulum().draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }
    }
}
