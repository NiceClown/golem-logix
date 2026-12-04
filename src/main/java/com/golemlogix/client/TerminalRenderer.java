package com.golemlogix.client;

import com.golemlogix.blockentity.TerminalBlockEntity;
import com.golemlogix.blocks.AnalogTerminalBlock;
import com.golemlogix.blocks.CraftingTerminalBlock;
import com.golemlogix.blocks.GolemProperties;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity renderer for terminals: dispatches Analog Terminal rendering to {@link HoistTerminalRenderer}
 * and Crafting Terminal rendering to {@link ForgeTerminalRenderer}.
 */
public class TerminalRenderer implements BlockEntityRenderer<TerminalBlockEntity> {
    public TerminalRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 24;
    }

    @Override
    public void render(TerminalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        BlockState state = be.getBlockState();
        if (!state.hasProperty(GolemProperties.ACTIVE) || !state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return;
        }
        boolean active = state.getValue(GolemProperties.ACTIVE);
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        // Terminal booth back wall is solid opaque: skip interior BER draws when viewing strictly from behind.
        if (!MachineParts.isFaceVisible(pose,
                0.5f + 0.5f * facing.getStepX(), 0.5f, 0.5f + 0.5f * facing.getStepZ(),
                facing.getStepX(), 0f, facing.getStepZ(), -0.25f)) {
            return;
        }
        if (state.getBlock() instanceof AnalogTerminalBlock) {
            HoistTerminalRenderer.render(be, partialTick, pose, buffers, light, facing, active);
        } else if (state.getBlock() instanceof CraftingTerminalBlock) {
            ForgeTerminalRenderer.render(be, partialTick, pose, buffers, light, facing, active);
        }
    }
}
