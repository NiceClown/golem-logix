package com.golemlogix.menu;

import com.golemlogix.blockentity.StockRequesterBlockEntity;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.FluidGhostItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

public class StockRequesterMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 166;
    public static final int GRID_X = 62;
    public static final int GRID_Y = 20;

    private final Container filters;
    private final ContainerData data;
    private final BlockPos devicePos;

    public static StockRequesterMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new StockRequesterMenu(id, inv, new SimpleContainer(StockRequesterBlockEntity.FILTER_SLOTS),
                new SimpleContainerData(StockRequesterBlockEntity.DATA_SIZE), pos);
    }

    public StockRequesterMenu(int id, Inventory inv, Container filters, ContainerData data, BlockPos devicePos) {
        super(ModMenus.STOCK_REQUESTER.get(), id);
        this.filters = filters;
        this.data = data;
        this.devicePos = devicePos;

        for (int i = 0; i < StockRequesterBlockEntity.FILTER_SLOTS; i++) {
            this.addSlot(new GhostSlot(filters, i, GRID_X + (i % 3) * 18, GRID_Y + (i / 3) * 18));
        }
        this.containerSlotCount = StockRequesterBlockEntity.FILTER_SLOTS;

        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    public BlockPos getDevicePos() {
        return devicePos;
    }

    public int getSlotStatus(int slot) {
        return slot >= 0 && slot < StockRequesterBlockEntity.FILTER_SLOTS && slot < data.getCount() ? data.get(slot) : 0;
    }

    /** True while auto-craft planning was recently deferred by the planner budget cap. */
    public boolean isPlanningDeferred() {
        return data.getCount() > StockRequesterBlockEntity.DATA_DEFERRED
                && data.get(StockRequesterBlockEntity.DATA_DEFERRED) != 0;
    }

    /** The slot window's switch on a fluid container: keep the container (filled buckets) or the fluid in it. */
    public static final int TOGGLE_FLUID = -2;

    /** A filled container (or a fluid ghost) can be kept either way. */
    public static boolean fluidSwitchable(ItemStack ghost) {
        return FluidGhostItem.is(ghost)
                || FluidUtil.getFluidContained(ghost).filter(f -> !f.isEmpty()).isPresent();
    }

    /** Bucket -> its fluid (the amount in buckets becomes mB) and back (a fluid without a bucket stays a fluid). */
    private static ItemStack switched(ItemStack ghost) {
        int keep = ghost.getOrDefault(ModDataComponents.KEEP_AMOUNT.get(), 0);
        ItemStack out;
        if (FluidGhostItem.is(ghost)) {
            FluidStack fluid = FluidGhostItem.fluid(ghost);
            ItemStack bucket = new ItemStack(fluid.getFluid().getBucket());
            if (bucket.isEmpty() || !fluidSwitchable(bucket)) {
                return ghost;
            }
            out = bucket;
            keep = keep <= 0 ? 0 : Math.max(1, keep / 1000);
        } else {
            FluidStack fluid = FluidUtil.getFluidContained(ghost).orElse(FluidStack.EMPTY);
            if (fluid.isEmpty()) {
                return ghost;
            }
            out = FluidGhostItem.of(fluid.copyWithAmount(1000));
            keep = (int) Math.min(Integer.MAX_VALUE, keep * 1000L);
        }
        if (keep > 0) {
            out.set(ModDataComponents.KEEP_AMOUNT.get(), keep);
        }
        return out;
    }

    public void setKeep(int slot, int amount) {
        if (slot < 0 || slot >= filters.getContainerSize() || filters.getItem(slot).isEmpty()) {
            return;
        }
        if (amount == TOGGLE_FLUID) {
            filters.setItem(slot, switched(filters.getItem(slot)));
            broadcastChanges();
            return;
        }
        if (amount < 0) {
            filters.setItem(slot, ItemStack.EMPTY);
            broadcastChanges();
            return;
        }
        ItemStack f = filters.getItem(slot).copy();
        if (amount == 0) {
            f.remove(ModDataComponents.KEEP_AMOUNT.get());
        } else {
            f.set(ModDataComponents.KEEP_AMOUNT.get(), amount);
        }
        filters.setItem(slot, f);
        broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (handleGhostClick(slotId, button, clickType)) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = this.slots.get(index).getItem();
        boolean fromPlayer = index >= playerStart && index < playerEnd;
        if (!fromPlayer || stack.isEmpty()) {
            return super.quickMoveStack(player, index);
        }
        copyToFilter(filters, containerSlotCount, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return filters.stillValid(player);
    }
}
