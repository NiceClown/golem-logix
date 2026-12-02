package com.golemlogix.client;

import com.golemlogix.blockentity.CoolingCoprocessorBlockEntity;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.client.render.StandaloneModels;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Cooling Co-Processor fins as a "flywheel": while the neighbouring calculator works, the five radiator fins rhythmically squeeze
 * towards the middle and spread out; spin-up and run-down are smooth (stroke and amplitude grow and fade together).
 */
public class CoolingCoprocessorRenderer extends LegacyBer<CoolingCoprocessorBlockEntity> {
    public static final Identifier FIN = StandaloneModels.FIN;
    /** Rest position of the fins (bottom edge, pixels) and the centre they squeeze towards. */
    private static final float[] REST = {3.5f, 5.5f, 7.5f, 9.5f, 11.5f};
    private static final float CENTER = 7.5f;

    private record Meshes(TextureAtlasSprite atlasMark, List<BakedQuad> modelMark, BerBuffers.Baked fin) {
    }

    private static Meshes meshes;

    private static BerBuffers.Baked finMesh() {
        TextureAtlasSprite atlasMark = Sprites.block(MachineParts.BRASS);
        List<BakedQuad> modelMark = StandaloneModels.quads(FIN);
        if (meshes == null || meshes.atlasMark() != atlasMark || meshes.modelMark() != modelMark) {
            meshes = new Meshes(atlasMark, modelMark,
                    BerBuffers.bake((vc, p) -> StandaloneModels.render(p.last(), vc, modelMark, 1f, 1f, 1f, 0, OverlayTexture.NO_OVERLAY)));
        }
        return meshes.fin();
    }

    public static void clearBaked() {
        meshes = null;
    }

    public CoolingCoprocessorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 36;
    }

    @Override
    public void render(CoolingCoprocessorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float speed = Mth.lerp(partialTick, be.speedPrev, be.speed);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        // squeeze 0..1: (1 - cos)/2 gives a soft stroke without jerks at the extremes
        float squeeze = (1f - Mth.cos(phase)) * 0.5f * speed;
        BerBuffers.Baked fin = finMesh();
        RenderType cutout = Sheets.cutoutBlockSheet();
        for (int i = 0; i < REST.length; i++) {
            float y = REST[i] + (CENTER - REST[i]) * 0.7f * squeeze;
            // the outer fins lag a little: a wave across the radiator
            float lag = (Mth.sin(phase - i * 0.35f) * 0.35f) * speed;
            pose.pushPose();
            pose.translate(0, (y + lag) / 16f, 0);
            fin.draw(buffers, cutout, pose.last(), light, 0);
            pose.popPose();
        }
    }
}
