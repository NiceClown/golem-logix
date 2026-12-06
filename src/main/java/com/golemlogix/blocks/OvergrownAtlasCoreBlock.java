package com.golemlogix.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;

/**
 * Overgrown Atlas Core: an inert, vine-draped Atlas Core transmuted beside a Botania Pure Daisy.
 * Pure decorative/intermediate block with zero BlockEntity and zero network channels; used on the Runic Altar
 * to forge the Logical Mana Receiver.
 */
public class OvergrownAtlasCoreBlock extends Block {
    public OvergrownAtlasCoreBlock(Properties properties) {
        super(properties
                .sound(SoundType.ANVIL)
                .strength(5.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .lightLevel(state -> 7));
    }
}
