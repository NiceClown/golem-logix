package com.golemlogix.client;

import com.golemlogix.blockentity.AtlantHeadBlockEntity;
import com.golemlogix.blocks.AtlantBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.client.render.StandaloneModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** Atlant head: 16x16 mossy-stone head rotated around the neck (8, 6, 8), first by the statue's facing, then towards the player. */
public class AtlantHeadRenderer extends LegacyBer<AtlantHeadBlockEntity> {
    public static final Identifier HEAD = StandaloneModels.ATLANT_HEAD;
    private static final Identifier HEAD_TEX = PixelMesh.modBlock("ap16_atlant_head");
    private static final Identifier HEAD_FORMED_TEX = PixelMesh.modBlock("ap16_atlant_head_formed");
    private static final Identifier STONE_TEX = PixelMesh.modBlock("ap16_atlant_stone");
    private static final Identifier BELT_TEX = PixelMesh.modBlock("ap16_atlant_belt");
    private static final int WHITE = 0xFFFFFFFF;

    private record Meshes(int atlasEpoch, BerBuffers.Baked head, BerBuffers.Baked headFormed) {
    }

    private static Meshes meshes;

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    BerBuffers.bake((vc, p) -> bakeHead(vc, p.last(), false)),
                    BerBuffers.bake((vc, p) -> bakeHead(vc, p.last(), true)));
        }
        return meshes;
    }

    private static void bakeHead(VertexConsumer vc, PoseStack.Pose p, boolean formed) {
        // 16x16 ancient mossy golem-stone Atlant head [5,6,3]..[11,13,9] + carved stone nose & copper brow crown
        PixelMesh.box(vc, p, 5f, 6f, 3.05f, 11f, 12.5f, 9f, STONE_TEX, WHITE, 0);
        PixelMesh.fitWall(vc, p, 5f, 6f, 11f, 13f, 3.0f, formed ? HEAD_FORMED_TEX : HEAD_TEX, WHITE, 0);
        // Sculpted mossy livingrock stone nose bridge [7,7,1.5]..[9,9.5,3]
        PixelMesh.box(vc, p, 7f, 7f, 1.5f, 9f, 9.5f, 3f, STONE_TEX, WHITE, 0);
        // Weathered-copper & aged-brass crown cap [5,12.5,2.75]..[11,13.5,9.25]
        PixelMesh.box(vc, p, 5f, 12.5f, 2.75f, 11f, 13.5f, 9.25f, BELT_TEX, WHITE, 0);
    }

    public static void clearBaked() {
        meshes = null;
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
        boolean formed = be.getBlockState().hasProperty(AtlantBlock.FORMED)
                && be.getBlockState().getValue(AtlantBlock.FORMED);
        int headLight = formed ? LightCoordsUtil.FULL_BRIGHT : light;
        Meshes m = meshes();
        (formed ? m.headFormed() : m.head()).draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), headLight, 0);
        pose.popPose();
    }
}
