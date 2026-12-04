package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Arrays;

/**
 * Stock Requester: maintains target stock levels for up to 9 configured items or fluids by dispatching
 * autocraft orders whenever network stock drops below the slot's keep amount.
 */
public class StockRequesterBlockEntity extends BlockEntity {
    public static final int FILTER_SLOTS = 9;
    public static final int DATA_DEFERRED = FILTER_SLOTS;
    public static final int DATA_SIZE = FILTER_SLOTS + 1;
    public static final int STATUS_OK = 0;
    public static final int STATUS_CRAFTING = 1;
    public static final int STATUS_NO_PATTERN = 2;
    public static final int STATUS_MISSING_INGREDIENTS = 3;

    /** Synced to clients so the ledger pages render the configured entries. */
    private final OwnedContainer filters = new OwnedContainer(FILTER_SLOTS, this, s -> true) {
        @Override
        public void setChanged() {
            super.setChanged();
            satisfiedSkipValid = false;
            BlockEntities.sendUpdate(StockRequesterBlockEntity.this);
        }
    };

    private final int[] status = new int[FILTER_SLOTS];
    /** Transient gameTime until which auto-craft planning is shown as deferred (cleared on STARTED). */
    private long planningDeferredUntil = Long.MIN_VALUE;
    private boolean satisfiedSkipValid = false;
    private long lastSkipNetEpoch = Long.MIN_VALUE;
    private long lastSkipDiskEpoch = Long.MIN_VALUE;
    private long lastSkipDiskSum = Long.MIN_VALUE;
    private long lastSkipFluidEpoch = Long.MIN_VALUE;
    private int lastSkipPatternEpoch = Integer.MIN_VALUE;

    public StockRequesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STOCK_REQUESTER.get(), pos, state);
    }

    public Container getFilters() {
        return filters;
    }

    public int getSlotStatus(int slot) {
        return slot >= 0 && slot < FILTER_SLOTS ? status[slot] : 0;
    }

    /** True while auto-craft planning was recently deferred by the planner budget cap. */
    public boolean isPlanningDeferred(long now) {
        return now < planningDeferredUntil;
    }

    private boolean isPlanningDeferredNow() {
        return level != null && isPlanningDeferred(level.getGameTime());
    }

    private void noteCraftStartResult(GolemNetwork.StartType result, long now) {
        if (result == GolemNetwork.StartType.DEFERRED) {
            planningDeferredUntil = now + BlockEntities.PLANNING_DEFERRED_TICKS;
        } else if (result == GolemNetwork.StartType.STARTED) {
            planningDeferredUntil = Long.MIN_VALUE;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StockRequesterBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % 10 != 0) {
            return;
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        if (!net.isOnline() || !net.isDeviceActive(pos)) {
            be.satisfiedSkipValid = false;
            be.resetOffline(level, pos, state);
            return;
        }

        long netEpoch = net.networkEpoch();
        long diskEpoch = net.core() != null ? net.core().diskEpoch() : 0L;
        long diskSum = net.diskItemEpochSum();
        long fluidEpoch = com.golemlogix.system.DiskStorage.fluidMutationEpoch();
        int patEpoch = GolemNetwork.patternEpoch();
        if (be.satisfiedSkipValid && !net.hasExternals()
                && netEpoch == be.lastSkipNetEpoch
                && diskEpoch == be.lastSkipDiskEpoch
                && diskSum == be.lastSkipDiskSum
                && fluidEpoch == be.lastSkipFluidEpoch
                && patEpoch == be.lastSkipPatternEpoch) {
            return;
        }

        boolean changed = false;
        boolean noCpu = false;
        boolean allOk = true;
        boolean hasCryoTarget = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack ghost = be.filters.getItem(i);
            if (!ghost.isEmpty() && com.golemlogix.system.CryoSource.is(FluidGhostItem.fluid(Fuzzy.plain(ghost)))) {
                hasCryoTarget = true;
            }
            int oldStatus = be.status[i];
            int newStatus = be.evaluateSlot(net, pos, i, noCpu);
            if (newStatus < 0) {
                noCpu = true;
                newStatus = STATUS_CRAFTING;
            }
            if (newStatus != STATUS_OK) {
                allOk = false;
            }
            if (newStatus != oldStatus) {
                be.status[i] = newStatus;
                changed = true;
            }
        }
        be.satisfiedSkipValid = allOk && !hasCryoTarget;
        if (be.satisfiedSkipValid) {
            be.lastSkipNetEpoch = netEpoch;
            be.lastSkipDiskEpoch = diskEpoch;
            be.lastSkipDiskSum = diskSum;
            be.lastSkipFluidEpoch = fluidEpoch;
            be.lastSkipPatternEpoch = patEpoch;
        }
        if (changed) {
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    private void resetOffline(Level level, BlockPos pos, BlockState state) {
        boolean reset = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            if (status[i] != STATUS_OK) {
                status[i] = STATUS_OK;
                reset = true;
            }
        }
        if (reset) {
            setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    /** Evaluates one filter slot; returns the new status, or {@code -1} to signal NO_CPU (stored as STATUS_CRAFTING). */
    private int evaluateSlot(GolemNetwork net, BlockPos pos, int slot, boolean noCpu) {
        ItemStack ghost = filters.getItem(slot);
        if (ghost.isEmpty()) {
            return STATUS_OK;
        }
        int target = ghost.getOrDefault(ModDataComponents.KEEP_AMOUNT.get(), 0);
        if (target <= 0) {
            return STATUS_OK;
        }
        ItemStack plainGhost = Fuzzy.plain(ghost);
        ItemKey key = Ingredients.key(plainGhost);
        long stock;
        if (FluidGhostItem.is(plainGhost) || Ingredients.isFluid(key)) {
            FluidStack fluid = FluidGhostItem.is(plainGhost) ? FluidGhostItem.fluid(plainGhost) : Ingredients.fluid(key, 1);
            stock = net.fluidCountOf(fluid);
        } else {
            stock = net.itemCountOf(key);
        }
        if (stock >= target) {
            return STATUS_OK;
        }
        GlobalPos bus = GlobalPos.of((level != null ? level : net.level()).dimension(), pos);
        if (net.busCraftPending(bus, key)) {
            return STATUS_CRAFTING;
        }
        if (!net.canCraft(key)) {
            return STATUS_NO_PATTERN;
        }
        if (noCpu) {
            return STATUS_CRAFTING;
        }
        long batch = Math.min(target - stock, Ingredients.isFluid(key) ? 16_000 : 64);
        GolemNetwork.StartType result = BlockEntities.requestCraft(net, bus, key, batch).type();
        if (level != null) {
            noteCraftStartResult(result, level.getGameTime());
        }
        return switch (result) {
            case STARTED -> STATUS_CRAFTING;
            case MISSING, RESERVE_FAILED -> STATUS_MISSING_INGREDIENTS;
            case NO_PATTERN -> STATUS_NO_PATTERN;
            case NO_CPU, DEFERRED -> -1;
            default -> STATUS_CRAFTING;
        };
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index >= 0 && index < FILTER_SLOTS) {
                    return status[index];
                }
                return index == DATA_DEFERRED && isPlanningDeferredNow() ? 1 : 0;
            }

            @Override
            public void set(int index, int value) {
                if (index >= 0 && index < FILTER_SLOTS) {
                    status[index] = value;
                }
            }

            @Override
            public int getCount() {
                return DATA_SIZE;
            }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Filters", filters.createTag(registries));
        tag.putIntArray("Status", status);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        filters.fromTag(tag.getList("Filters", Tag.TAG_COMPOUND), registries);
        Arrays.fill(status, STATUS_OK);
        int[] st = tag.getIntArray("Status");
        System.arraycopy(st, 0, status, 0, Math.min(st.length, FILTER_SLOTS));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.put("Filters", filters.createTag(registries));
        tag.putIntArray("Status", status);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
