package com.golemlogix.system;

import com.golemlogix.integration.occultism.OccultismCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

/**
 * The item and fluid handlers of the block a bus or a periscope faces, looked up once and kept until NeoForge reports that they
 * changed (BlockCapabilityCache): buses and periscopes used to ask the world for them on every operation. Server only.
 * <p>
 * "Any side" (periscopes) probes lazily before registering extra fallback listeners so item-only chests do not register
 * 6 unused fluid capability listeners, and caches Occultism storage-proxy detection until invalidation.
 */
public final class TargetCaps {
    private static final Direction[] DIRECTIONS = Direction.values();
    private final ServerLevel level;
    private final BlockPos pos;
    @Nullable
    private final Direction side;
    private final BooleanSupplier valid;
    private final Runnable onChange;
    private final BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> items;
    private final BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> fluids;
    @Nullable
    private BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>[] itemsAny;
    @Nullable
    private BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction>[] fluidsAny;

    /** Set true when replaced by {@link #of} so rotated buses/periscopes drop old NeoForge listeners cleanly. */
    private boolean detached;
    /** Cached Occultism storage proxy status: -1 = unknown, 0 = false, 1 = true (cleared on capability invalidation). */
    private byte storageProxyState = -1;
    /** Backoff ticks before re-probing empty fallback sides for fluid/item capabilities on non-tank/non-chest blocks. */
    private long nextItemAnyProbe = Long.MIN_VALUE;
    private long nextFluidAnyProbe = Long.MIN_VALUE;
    private static final int ANY_PROBE_BACKOFF_TICKS = 40;

    private TargetCaps(ServerLevel level, BlockPos pos, @Nullable Direction side, BooleanSupplier ownerValid, Runnable ownerOnChange) {
        this.level = level;
        this.pos = pos.immutable();
        this.side = side;
        this.valid = () -> !this.detached && ownerValid.getAsBoolean();
        this.onChange = () -> {
            this.storageProxyState = -1;
            this.nextItemAnyProbe = Long.MIN_VALUE;
            this.nextFluidAnyProbe = Long.MIN_VALUE;
            if (!this.detached) {
                ownerOnChange.run();
            }
        };
        this.items = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, this.pos, side, this.valid, this.onChange);
        this.fluids = BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, this.pos, side, this.valid, this.onChange);
    }

    /**
     * The caches for this target: the old ones if they are for the same block and side, new ones otherwise.
     *
     * @param valid    false once the owner is gone (NeoForge then drops the listener)
     * @param onChange called when a handler there appears, disappears or changes
     */
    public static TargetCaps of(@Nullable TargetCaps old, ServerLevel level, BlockPos pos, @Nullable Direction side,
                                BooleanSupplier valid, Runnable onChange) {
        if (old != null && !old.detached && old.level == level && old.pos.equals(pos) && old.side == side) {
            return old;
        }
        if (old != null) {
            old.detached = true;
        }
        return new TargetCaps(level, pos, side, valid, onChange);
    }

    private boolean isStorageProxy() {
        byte state = storageProxyState;
        if (state < 0) {
            state = (byte) (OccultismCompat.isStorageProxy(level, pos) ? 1 : 0);
            storageProxyState = state;
        }
        return state != 0;
    }

    @Nullable
    public ResourceHandler<ItemResource> items() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (isStorageProxy()) {
            return level.getCapability(Capabilities.Item.BLOCK, pos, side);
        }
        return items.getCapability();
    }

    @Nullable
    public ResourceHandler<FluidResource> fluids() {
        return level.isLoaded(pos) ? fluids.getCapability() : null;
    }

    /** The item handler on this side, or else the unsided one, or else the one on any side. */
    @Nullable
    public ResourceHandler<ItemResource> itemsAnySide() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (isStorageProxy()) {
            return liveAnySide(Capabilities.Item.BLOCK);
        }
        var h = items.getCapability();
        if (h != null) {
            return h;
        }
        if (itemsAny != null) {
            return first(itemsAny);
        }
        long now = level.getGameTime();
        if (now < nextItemAnyProbe) {
            return null;
        }
        var found = liveAnySide(Capabilities.Item.BLOCK);
        if (found != null) {
            itemsAny = anyCaches(Capabilities.Item.BLOCK);
            return first(itemsAny);
        }
        nextItemAnyProbe = now + ANY_PROBE_BACKOFF_TICKS;
        return null;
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
    public ResourceHandler<FluidResource> fluidsAnySide() {
        if (!level.isLoaded(pos)) {
            return null;
        }
        var h = fluids.getCapability();
        if (h != null) {
            return h;
        }
        if (fluidsAny != null) {
            return first(fluidsAny);
        }
        long now = level.getGameTime();
        if (now < nextFluidAnyProbe) {
            return null;
        }
        var found = liveAnySide(Capabilities.Fluid.BLOCK);
        if (found != null) {
            fluidsAny = anyCaches(Capabilities.Fluid.BLOCK);
            return first(fluidsAny);
        }
        nextFluidAnyProbe = now + ANY_PROBE_BACKOFF_TICKS;
        return null;
    }

    /** Caches for the unsided handler and for each of the other sides, in that order (skipping the already-checked primary side). */
    @SuppressWarnings("unchecked")
    private <T> BlockCapabilityCache<T, @Nullable Direction>[] anyCaches(BlockCapability<T, @Nullable Direction> cap) {
        BlockCapabilityCache<T, @Nullable Direction>[] out = new BlockCapabilityCache[DIRECTIONS.length];
        int idx = 0;
        if (side != null) {
            out[idx++] = BlockCapabilityCache.create(cap, level, pos, null, valid, onChange);
        }
        for (Direction d : DIRECTIONS) {
            if (d != side) {
                out[idx++] = BlockCapabilityCache.create(cap, level, pos, d, valid, onChange);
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
