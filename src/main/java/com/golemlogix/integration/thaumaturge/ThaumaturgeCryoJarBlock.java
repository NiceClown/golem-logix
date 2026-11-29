package com.golemlogix.integration.thaumaturge;

import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.JarForm;
import com.leclowndu93150.thaumaturge.api.infusion.IInfusionStabiliser;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Thaumaturge-aware subclass of {@link CryoJarBlock} implementing {@link IInfusionStabiliser}.
 *
 * <p>Single Cryo-Source Jars and 2x2 Giga Jars NEVER stabilize or cause asymmetry penalties. Only the 8 outer LOWER
 * cells of a charged 3x3 Antigravity Reactor centered directly beneath a valid Infusion Altar (dy = 4..7) act as
 * stabilisers, contributing 4 symmetric pairs totaling ~+1.00 stability ({@code 0.365 * (1 + 0.75 + 0.5625 + 0.421875) = 0.998}).
 */
final class ThaumaturgeCryoJarBlock extends CryoJarBlock implements IInfusionStabiliser {
    private static final float REACTOR_STABILIZATION = 0.365f;

    ThaumaturgeCryoJarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canStabiliseInfusion(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)
                || state.getValue(HALF) != DoubleBlockHalf.LOWER
                || state.getValue(FORM) != JarForm.SUPER) {
            return false;
        }
        if (!(level.getBlockEntity(pos) instanceof CryoJarBlockEntity cell) || cell.isRemoved()) {
            return false;
        }
        CryoJarBlockEntity owner = cell.owner();
        if (owner == null || owner.isRemoved() || owner.available() <= 0) {
            return false;
        }
        BlockPos controllerPos = owner.getBlockPos();
        if (pos.getX() == controllerPos.getX() + 1
                && pos.getY() == controllerPos.getY()
                && pos.getZ() == controllerPos.getZ() + 1) {
            return false;
        }
        return ThaumaturgeCompat.infusionAltarOffsetAboveReactor(level, controllerPos) > 0;
    }

    @Override
    public float getStabilizationAmount(Level level, BlockPos pos) {
        return canStabiliseInfusion(level, pos) ? REACTOR_STABILIZATION : 0f;
    }

    @Override
    public Block stabiliserIdentity(Level level, BlockPos pos) {
        return this;
    }
}
