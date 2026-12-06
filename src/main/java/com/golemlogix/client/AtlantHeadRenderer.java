package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlantHeadBlockEntity;
import com.golemlogix.blocks.AtlantBlock;
import com.golemlogix.client.render.Baked;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Atlant head: the head model rotated around the neck (8, 10, 8), first by the statue's facing, then towards the player. */
public class AtlantHeadRenderer implements BlockEntityRenderer<AtlantHeadBlockEntity> {
    public static final ModelResourceLocation HEAD = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/atlas_atlant_head"));

    private static BakedModel headModelMark;
    private static Baked headMesh;

    public static void clearBaked() {
        headModelMark = null;
        headMesh = null;
    }

    private static Baked headMesh() {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(HEAD);
        if (headMesh == null || headModelMark != model) {
            headModelMark = model;
            headMesh = Baked.bake((vc, p) -> Baked.drawModel(p.last(), vc, HEAD));
        }
        return headMesh;
    }

    public AtlantHeadRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void render(AtlantHeadBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!be.getBlockState().hasProperty(AtlantBlock.FACING)) {
            return;
        }
        float yaw = be.yawPrev + Mth.wrapDegrees(be.yaw - be.yawPrev) * partialTick;
        float pitch = Mth.lerp(partialTick, be.pitchPrev, be.pitch);
        pose.pushPose();
        Quads.faceModel(pose, be.getBlockState().getValue(AtlantBlock.FACING));
        pose.translate(0.5, 6 / 16.0, 0.5);
        // the model faces north (-Z); a positive yaw turns towards a player from right to left, pitch is a nod upwards
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.translate(-0.5, -6 / 16.0, -0.5);
        int headLight = be.getBlockState().hasProperty(AtlantBlock.FORMED)
                && be.getBlockState().getValue(AtlantBlock.FORMED)
                ? LightTexture.FULL_BRIGHT
                : light;
        headMesh().draw(buffers, RenderType.cutout(), pose.last(), headLight, 0);
        pose.popPose();
    }
}
