package com.golemlogix.client;

import com.golemlogix.blockentity.CryoDiodeBlockEntity;
import com.golemlogix.blocks.CryoDiodeBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.client.render.StandaloneModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;

import java.util.List;

/**
 * Cryo-Diode: 3D crimson-painted iron and brass handwheel on the valve's stem. It turns slowly while Source flows through the
 * valve and stops where it is when the flow stops.
 */
public class CryoDiodeRenderer extends LegacyBer<CryoDiodeBlockEntity> {
    private static final float SPEED = 2.5f;

    private record Meshes(TextureAtlasSprite atlasMark, List<BakedQuad> modelMark, BerBuffers.Baked wheel) {
    }

    private static Meshes meshes;

    private static BerBuffers.Baked wheelMesh() {
        TextureAtlasSprite atlasMark = Sprites.block(MachineParts.BRASS);
        List<BakedQuad> modelMark = StandaloneModels.quads(StandaloneModels.DIODE_WHEEL);
        if (meshes == null || meshes.atlasMark() != atlasMark || meshes.modelMark() != modelMark) {
            meshes = new Meshes(atlasMark, modelMark,
                    BerBuffers.bake((vc, p) -> StandaloneModels.render(p.last(), vc, modelMark, 1f, 1f, 1f, 0, OverlayTexture.NO_OVERLAY)));
        }
        return meshes.wheel();
    }

    public static void clearBaked() {
        meshes = null;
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
        pose.translate(0.5f, 0f, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-0.5f, 0f, -0.5f);
        wheelMesh().draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), light, 0);
        pose.popPose();
    }
}
