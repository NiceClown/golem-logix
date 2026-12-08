package com.golemlogix.client;

import com.golemlogix.blockentity.CryoDiodeBlockEntity;
import com.golemlogix.blocks.CryoDiodeBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Cryo-Diode: 16x16 3D crimson-painted iron and aged-brass handwheel on the valve's stem. It turns slowly while Source flows
 * through the valve and stops where it is when the flow stops.
 */
public class CryoDiodeRenderer implements BlockEntityRenderer<CryoDiodeBlockEntity> {
    private static final float SPEED = 2.5f;
    private static final ResourceLocation WHEEL_TEX = PixelMesh.modBlock("ap16_crimson_iron");
    private static final ResourceLocation BRASS_TEX = PixelMesh.modBlock("ap16_brass");
    private static final int WHITE = 0xFFFFFFFF;

    private record Meshes(int atlasEpoch, Baked wheel) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    Baked.bake((vc, p) -> {
                        PoseStack.Pose lp = p.last();
                        // Integer-voxel 16x16 dark crimson-iron & aged-brass valve handwheel at y=15..16
                        PixelMesh.box(vc, lp, 4f, 15f, 4f, 12f, 16f, 5f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 4f, 15f, 11f, 12f, 16f, 12f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 4f, 15f, 5f, 5f, 16f, 11f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 11f, 15f, 5f, 12f, 16f, 11f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 5f, 15f, 7f, 7f, 16f, 9f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 9f, 15f, 7f, 11f, 16f, 9f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 7f, 15f, 5f, 9f, 16f, 7f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 7f, 15f, 9f, 9f, 16f, 11f, WHEEL_TEX, WHITE, 0);
                        PixelMesh.box(vc, lp, 7f, 14.5f, 7f, 9f, 16.25f, 9f, BRASS_TEX, WHITE, 0);
                    }));
        }
        return meshes;
    }

    public CryoDiodeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 36;
    }

    @Override
    public void render(CryoDiodeBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || !be.getBlockState().hasProperty(CryoDiodeBlock.FACING)) {
            return;
        }
        long now = be.getLevel().getGameTime();
        boolean turning = be.flowing(now);
        // the angle is kept on the block entity, so a stop leaves the wheel where it is
        if (now != be.wheelTick) {
            long delta = now - be.wheelTick;
            if (turning && delta > 0L) {
                be.wheelAngle = (be.wheelAngle + SPEED * Math.min(3L, delta)) % 360f;
            }
            be.wheelTick = now;
        }
        float angle = be.wheelAngle + (turning ? SPEED * partialTick : 0f);

        pose.pushPose();
        Quads.orient(pose, be.getFacing());
        pose.translate(0.5f, 0, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-0.5f, 0, -0.5f);
        meshes().wheel().draw(buffers, Sprites.blocksCutout(), pose.last(), light, 0);
        pose.popPose();
    }
}
