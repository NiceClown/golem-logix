package com.golemlogix.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Overgrown Atlas Core: an inert Atlas Core transmuted by Botania's Pure Daisy and draped in living vines.
 * Pure static block (zero BlockEntity, zero channels, zero network participation) used as the centerpiece
 * for crafting the Logical Mana Receiver on a Runic Altar.
 */
public class OvergrownAtlasCoreBlock extends Block {
    public OvergrownAtlasCoreBlock(Properties properties) {
        super(properties.sound(SoundType.ANVIL).strength(5.5f).requiresCorrectToolForDrops().noOcclusion()
                .lightLevel(state -> 7));
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }
}
