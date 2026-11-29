package com.golemlogix.integration.thaumaturge;

import com.golemlogix.blocks.EternalFrostResonatorBlock;
import com.leclowndu93150.thaumaturge.api.infusion.IInfusionStabiliser;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Thaumaturge-aware subclass of {@link EternalFrostResonatorBlock} implementing {@link IInfusionStabiliser}
 * (+0.25 stability per symmetric pair with standard 0.75^k diminishing returns). Only loaded when Thaumaturge is present.
 */
final class ThaumaturgeResonatorBlock extends EternalFrostResonatorBlock implements IInfusionStabiliser {
    private static final float STABILIZATION = 0.25f;

    ThaumaturgeResonatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canStabiliseInfusion(Level level, BlockPos pos) {
        return true;
    }

    @Override
    public float getStabilizationAmount(Level level, BlockPos pos) {
        return STABILIZATION;
    }

    @Override
    public Block stabiliserIdentity(Level level, BlockPos pos) {
        return this;
    }
}
