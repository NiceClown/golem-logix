package com.golemlogix.client;

import com.golemlogix.client.render.BlockQuads;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Picture-in-Picture renderer that draws a live 3D isometric {@link BlockState} preview inside the
 * Brass Setting Caliper's central Vernier Gimbal Dial lens.
 */
public final class BlockStatePipRenderer extends PictureInPictureRenderer<BlockStatePipRenderer.State> {
    private static final Direction[] SIDES = {
            null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    @Nullable
    private BlockState cachedState;
    private float cachedPitch = Float.NaN;
    private float cachedYaw = Float.NaN;
    private float cachedScale = Float.NaN;

    public record State(
            BlockState blockState,
            float pitchDeg,
            float yawDeg,
            int x0,
            int y0,
            int x1,
            int y1,
            float scale,
            @Nullable ScreenRectangle scissorArea,
            @Nullable ScreenRectangle bounds
    ) implements PictureInPictureRenderState {
        public static State of(BlockState blockState, float pitchDeg, float yawDeg,
                               int x0, int y0, int x1, int y1, float scale,
                               @Nullable ScreenRectangle scissorArea) {
            return new State(blockState, pitchDeg, yawDeg, x0, y0, x1, y1, scale,
                    scissorArea, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
        }
    }

    public BlockStatePipRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected boolean textureIsReadyToBlit(State state) {
        return state.blockState().equals(cachedState)
                && Float.compare(state.pitchDeg(), cachedPitch) == 0
                && Float.compare(state.yawDeg(), cachedYaw) == 0
                && Float.compare(state.scale(), cachedScale) == 0;
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0f;
    }

    @Override
    protected void renderToTexture(State state, PoseStack pose) {
        cachedState = state.blockState();
        cachedPitch = state.pitchDeg();
        cachedYaw = state.yawDeg();
        cachedScale = state.scale();

        Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);

        // Flip GUI +Y-down into right-handed block +Y-up space without inverting face winding
        pose.mulPose(Axis.XP.rotationDegrees(180.0f));
        pose.mulPose(Axis.XP.rotationDegrees(state.pitchDeg()));
        pose.mulPose(Axis.YP.rotationDegrees(state.yawDeg()));
        pose.translate(-0.5f, -0.5f, -0.5f);

        VertexConsumer buffer = this.bufferSource.getBuffer(Sheets.cutoutBlockItemSheet());
        BlockQuads.draw(pose.last(), buffer, state.blockState(), 0xF000F0, OverlayTexture.NO_OVERLAY);
    }

    @Override
    protected String getTextureLabel() {
        return "golem_logix_caliper_block_preview";
    }

    /**
     * Checks whether {@code state} emits any baked model quads (blocks like chests/banners render via BER only
     * and gracefully fall back to a scaled item icon in the dial lens).
     */
    public static boolean hasBakedQuads(BlockState state) {
        if (state.getRenderShape() != RenderShape.MODEL) {
            return false;
        }
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet()
                .get(state).collectParts(RandomSource.create(42L), parts);
        for (BlockStateModelPart part : parts) {
            for (Direction side : SIDES) {
                if (!part.getQuads(side).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }
}
