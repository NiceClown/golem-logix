package com.golemlogix.system;

import com.golemlogix.integration.occultism.OccultismCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

/**
 * The item and fluid handlers of the block a bus or a periscope faces, looked up once and kept until NeoForge reports that they
 * changed (BlockCapabilityCache): buses and periscopes used to ask the world for them on every operation. Server only.
 * <p>
 * "Any side" (periscopes) falls back to the unsided handler and then to every side in turn, as the plain lookups did; those
 * extra caches are made only when the first ones find nothing.
 */
public final class TargetCaps {
    private static final Direction[] DIRECTIONS = Direction.values();
    private final ServerLevel level;
    private final BlockPos pos;
    @Nullable
    private final Direction side;
    private final BooleanSupplier valid;
    private final Runnable onChange;
    /** False once replaced by a newer TargetCaps for another target/side, so NeoForge drops the old listeners. */
    private boolean alive = true;
    private final BlockCapabilityCache<IItemHandler, @Nullable Direction> items;
    private final BlockCapabilityCache<IFluidHandler, @Nullable Direction> fluids;
    @Nullable
    private BlockCapabilityCache<IItemHandler, @Nullable Direction>[] itemsAny;
    @Nullable
    private BlockCapabilityCache<IFluidHandler, @Nullable Direction>[] fluidsAny;

    private TargetCaps(ServerLevel level, BlockPos pos, @Nullable Direction side, BooleanSupplier valid, Runnable onChange) {
        this.level = level;
        this.pos = pos.immutable();
        this.side = side;
        this.valid = () -> alive && valid.getAsBoolean();
        this.onChange = () -> {
            if (alive) {
                onChange.run();
            }
        };
        this.items = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, this.pos, side, this.valid, this.onChange);
        this.fluids = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, this.pos, side, this.valid, this.onChange);
    }

    /**
     * The caches for this target: the old ones if they are for the same block and side, new ones otherwise.
     *
     * @param valid    false once the owner is gone (NeoForge then drops the listener)
     * @param onChange called when a handler there appears, disappears or changes
     */
    public static TargetCaps of(@Nullable TargetCaps old, ServerLevel level, BlockPos pos, @Nullable Direction side,
                                BooleanSupplier valid, Runnable onChange) {
        if (old != null && old.level == level && old.pos.equals(pos) && old.side == side) {
            return old;
        }
        if (old != null) {
            old.alive = false;
        }
        return new TargetCaps(level, pos, side, valid, onChange);
    }

    @Nullable
    public IItemHandler items() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (OccultismCompat.isStorageProxy(level, pos)) {
            return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        }
        return items.getCapability();
    }

    @Nullable
    public IFluidHandler fluids() {
        return level.isLoaded(pos) ? fluids.getCapability() : null;
    }

    /** The item handler on this side, or else the unsided one, or else the one on any side. */
    @Nullable
    public IItemHandler itemsAnySide() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (OccultismCompat.isStorageProxy(level, pos)) {
            return liveAnySide(Capabilities.ItemHandler.BLOCK);
        }
        IItemHandler h = items.getCapability();
        if (h != null) {
            return h;
        }
        if (itemsAny == null) {
            itemsAny = anyCaches(Capabilities.ItemHandler.BLOCK);
        }
        return first(itemsAny);
    }

    @Nullable
    private <T> T liveAnySide(BlockCapability<T, @Nullable Direction> cap) {
        T h = level.getCapability(cap, pos, side);
        if (h != null) {
            return h;
        }
        if (side != null) {
            h = level.getCapability(cap, pos, null);
            if (h != null) {
                return h;
            }
        }
        for (Direction d : DIRECTIONS) {
            if (d == side) {
                continue;
            }
            h = level.getCapability(cap, pos, d);
            if (h != null) {
                return h;
            }
        }
        return null;
    }

    /** The fluid handler on this side, or else the unsided one, or else the one on any side. */
    @Nullable
    public IFluidHandler fluidsAnySide() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        IFluidHandler h = fluids.getCapability();
        if (h != null) {
            return h;
        }
        if (fluidsAny == null) {
            fluidsAny = anyCaches(Capabilities.FluidHandler.BLOCK);
        }
        return first(fluidsAny);
    }

    /** Caches for the unsided handler and each remaining side (skipping the primary side already checked). */
    @SuppressWarnings("unchecked")
    private <T> BlockCapabilityCache<T, @Nullable Direction>[] anyCaches(BlockCapability<T, @Nullable Direction> cap) {
        BlockCapabilityCache<T, @Nullable Direction>[] out = new BlockCapabilityCache[DIRECTIONS.length];
        int k = 0;
        if (side != null) {
            out[k++] = BlockCapabilityCache.create(cap, level, pos, null, valid, onChange);
        }
        for (Direction d : DIRECTIONS) {
            if (d != side) {
                out[k++] = BlockCapabilityCache.create(cap, level, pos, d, valid, onChange);
            }
        }
        return out;
    }

    @Nullable
    private static <T> T first(BlockCapabilityCache<T, @Nullable Direction>[] caches) {
        for (BlockCapabilityCache<T, @Nullable Direction> c : caches) {
            T h = c.getCapability();
            if (h != null) {
                return h;
            }
        }
        return null;
    }
}
