package com.golemlogix.integration.thaumaturge;

import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.EternalFrostResonatorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Isolation indirection so {@link ThaumaturgeCompat} never references {@code IInfusionStabiliser} subclasses. */
final class ThaumaturgeStabiliserFactory {
    private ThaumaturgeStabiliserFactory() {
    }

    static EternalFrostResonatorBlock createResonator(BlockBehaviour.Properties properties) {
        return new ThaumaturgeResonatorBlock(properties);
    }

    static CryoJarBlock createCryoJar(BlockBehaviour.Properties properties) {
        return new ThaumaturgeCryoJarBlock(properties);
    }
}
