package com.golemlogix.menu;

import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.init.ModMenus;
import com.golemlogix.init.ModSounds;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.items.UpgradeItem;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Interface window: the "keep in stock" row (ghosts; the amount is a separate number in the slot settings window, the gear under the
 * slot or a click with an empty hand), under it the output row (what is in stock now) and the input row (items can be put here
 * by hand and go straight to the network). On the right the upgrade column, on the left the redstone mode.
 * <p>
 * Config slots can be neither scrolled with the wheel nor "dragged": any click except a click with an item (set) and a Shift-click
 * (clear) is ignored; scrolling mods used to manage to pull items out of them.
 */
public class InterfaceMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 214;
    /** The config row, under it the slot buttons (gear and mode, TOGGLE_Y, height 8), the stock row and the input row. */
    public static final int CONFIG_Y = 28, TOGGLE_Y = 46, STOCK_Y = 68, INBOX_Y = 98;
    /** External right-hand brass Aspirator Tab below the 7-slot Upgrade column. */
    public static final int ASPIRATOR_TAB_X = IMAGE_WIDTH;
    public static final int ASPIRATOR_TAB_Y = 140;
    public static final int ASPIRATOR_TAB_W = 46;
    public static final int ASPIRATOR_TAB_H = 68;
    public static final int ASPIRATOR_SLOT_X = ASPIRATOR_TAB_X + 15;
    public static final int ASPIRATOR_SLOT_Y = ASPIRATOR_TAB_Y + 9;
    /** Menu buttons "switch the mode of slot i": BUTTON_MODE + i. */
    public static final int BUTTON_MODE = 20;
    public static final int BUTTON_OPEN_ASPIRATOR = 30;
    public static final int BUTTON_TOGGLE_ASPIRATOR = 31;
    public static final int BUTTON_TOGGLE_ASPIRATOR_GOLEM = 32;

    private final Container config;
    private final Container aspirator;
    private final ContainerData data;
    private final int aspiratorMenuSlot;
    /** The interface itself (on the server): the amount and the item of the slots change through it. */
    @Nullable
    private final InterfaceBlockEntity be;

    public static InterfaceMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new InterfaceMenu(id, inv, new SimpleContainer(InterfaceBlockEntity.SLOTS), new SimpleContainer(InterfaceBlockEntity.SLOTS),
                new SimpleContainer(InterfaceBlockEntity.SLOTS), new SimpleContainer(UpgradeSpec.INTERFACE.slots()),
                new SimpleContainer(1), new SimpleContainerData(InterfaceBlockEntity.DATA_SIZE), null);
    }

    public InterfaceMenu(int id, Inventory inv, Container config, Container stock, Container inbox, Container upgrades, ContainerData data,
                         @Nullable InterfaceBlockEntity be) {
        this(id, inv, config, stock, inbox, upgrades, be != null ? be.getAspirator() : new SimpleContainer(1), data, be);
    }

    public InterfaceMenu(int id, Inventory inv, Container config, Container stock, Container inbox, Container upgrades,
                         Container aspirator, ContainerData data, @Nullable InterfaceBlockEntity be) {
        super(ModMenus.INTERFACE.get(), id);
        this.config = config;
        this.aspirator = aspirator;
        this.data = data;
        this.be = be;
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            this.addSlot(new GhostSlot(config, i, 8 + i * 18, CONFIG_Y) {
                @Override
                public boolean isActive() {
                    return !hasAspirator();
                }
            });
        }
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            this.addSlot(new TakeOnlySlot(stock, i, 8 + i * 18, STOCK_Y) {
                @Override
                public boolean isActive() {
                    return !hasAspirator();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return !hasAspirator() && super.mayPickup(player);
                }
            });
        }
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            this.addSlot(new Slot(inbox, i, 8 + i * 18, INBOX_Y) {
                @Override
                public boolean isActive() {
                    return !hasAspirator();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return !hasAspirator() && super.mayPickup(player);
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !hasAspirator() && super.mayPlace(stack);
                }
            });
        }
        this.containerSlotCount = InterfaceBlockEntity.SLOTS * 3;
        addUpgradeSlots(upgrades, UpgradeSpec.INTERFACE, IMAGE_WIDTH + 5, 8);
        this.aspiratorMenuSlot = this.slots.size();
        this.addSlot(new Slot(aspirator, 0, ASPIRATOR_SLOT_X, ASPIRATOR_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof AetherialAspiratorItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        });
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    /** A slot the player can only take from (putting in is not allowed: the interface fills the stock itself). */
    static class TakeOnlySlot extends Slot {
        TakeOnlySlot(Container c, int i, int x, int y) {
            super(c, i, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    public ItemStack configItem(int i) {
        return config.getItem(i);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(data.get(0));
    }

    /** True while auto-craft planning was recently deferred by the planner budget cap. */
    public boolean isPlanningDeferred() {
        return data.getCount() > InterfaceBlockEntity.DATA_DEFERRED
                && data.get(InterfaceBlockEntity.DATA_DEFERRED) != 0;
    }

    /** Slot i is in "item" mode (keeps the buckets themselves), not "fluid". */
    public boolean itemMode(int i) {
        return (data.get(1) & (1 << i)) != 0;
    }

    /** The config slot keeps fluid (it holds a container with fluid and the mode is "fluid"). */
    public boolean isFluidSlot(int i) {
        ItemStack cfg = config.getItem(i);
        return FluidGhostItem.is(cfg) || (!itemMode(i) && !InterfaceBlockEntity.containedFluid(cfg).isEmpty());
    }

    /** Fluid stock of slot i, mB (accurate to ten). */
    public int fluidAmount(int i) {
        return data.get(InterfaceBlockEntity.DATA_FLUID + i) * 10;
    }

    /** The set amount of a slot: items or mB. */
    public int amount(int i) {
        return (data.get(InterfaceBlockEntity.DATA_AMOUNT_LO + i) & 0x7FFF) | ((data.get(InterfaceBlockEntity.DATA_AMOUNT_HI + i) & 0x7FFF) << 15);
    }

    /** The slot amount limit: up to 256 buckets in mB for fluid, a stack for an item. */
    public int maxAmount(int i) {
        ItemStack cfg = config.getItem(i);
        return cfg.isEmpty() ? 0 : isFluidSlot(i) ? InterfaceBlockEntity.MAX_FLUID : cfg.getMaxStackSize();
    }

    public int aspiratorMenuSlot() {
        return aspiratorMenuSlot;
    }

    public ItemStack aspiratorStack() {
        ItemStack s = aspirator.getItem(0);
        return s.getItem() instanceof AetherialAspiratorItem ? s : ItemStack.EMPTY;
    }

    public boolean hasAspirator() {
        return !aspiratorStack().isEmpty();
    }

    private int magnetFlags() {
        return data.getCount() > InterfaceBlockEntity.DATA_MAGNET_FLAGS
                ? data.get(InterfaceBlockEntity.DATA_MAGNET_FLAGS) : 0;
    }

    private boolean hasSyncedMagnetData() {
        return (magnetFlags() & InterfaceBlockEntity.MAGNET_FLAG_HAS_ASPIRATOR) != 0;
    }

    public boolean isAspiratorEnabled() {
        if (!hasAspirator()) {
            return false;
        }
        return hasSyncedMagnetData()
                ? (magnetFlags() & InterfaceBlockEntity.MAGNET_FLAG_ENABLED) != 0
                : AetherialAspiratorItem.getConfig(aspiratorStack()).enabled();
    }

    public boolean isAspiratorShowGolem() {
        if (!hasAspirator()) {
            return false;
        }
        return hasSyncedMagnetData()
                ? (magnetFlags() & InterfaceBlockEntity.MAGNET_FLAG_SHOW_GOLEM) != 0
                : AetherialAspiratorItem.getConfig(aspiratorStack()).showGolem();
    }

    public boolean isAspiratorBlacklist() {
        if (!hasAspirator()) {
            return false;
        }
        return hasSyncedMagnetData()
                ? (magnetFlags() & InterfaceBlockEntity.MAGNET_FLAG_BLACKLIST) != 0
                : AetherialAspiratorItem.getConfig(aspiratorStack()).blacklist();
    }

    public boolean isAspiratorFuzzy() {
        if (!hasAspirator()) {
            return false;
        }
        return hasSyncedMagnetData()
                ? (magnetFlags() & InterfaceBlockEntity.MAGNET_FLAG_FUZZY) != 0
                : AetherialAspiratorItem.getConfig(aspiratorStack()).fuzzy();
    }

    public boolean hasRemainingInterfaceBuffer() {
        return hasAspirator() && (magnetFlags() & InterfaceBlockEntity.MAGNET_FLAG_HAS_BUFFER) != 0;
    }

    public int aspiratorRadius() {
        if (!hasAspirator()) {
            return AspiratorConfigData.DEFAULT_RADIUS;
        }
        if (hasSyncedMagnetData() && data.getCount() > InterfaceBlockEntity.DATA_MAGNET_RADIUS) {
            return AspiratorConfigData.clampRadius(data.get(InterfaceBlockEntity.DATA_MAGNET_RADIUS));
        }
        return AetherialAspiratorItem.getConfig(aspiratorStack()).radius();
    }

    public int aspiratorFilterCount() {
        if (!hasAspirator()) {
            return 0;
        }
        if (hasSyncedMagnetData() && data.getCount() > InterfaceBlockEntity.DATA_MAGNET_FILTER_COUNT) {
            return Math.max(0, data.get(InterfaceBlockEntity.DATA_MAGNET_FILTER_COUNT));
        }
        return AetherialAspiratorItem.getConfig(aspiratorStack()).filterCount();
    }

    /** Server: set a slot amount (InterfaceAmountPayload packet from the settings window). */
    public void setAmount(int i, int value) {
        if (hasAspirator()) {
            return;
        }
        if (be != null && i >= 0 && i < InterfaceBlockEntity.SLOTS) {
            be.setAmount(i, value);
        }
    }

    /** Server: clear a config slot. */
    public void clearSlot(int i) {
        if (hasAspirator()) {
            return;
        }
        if (be != null && i >= 0 && i < InterfaceBlockEntity.SLOTS) {
            be.setSlot(i, ItemStack.EMPTY, 0);
        }
    }

    /** Default amount for a new ghost: a bucket for fluid, for an item as many as in the cursor stack. */
    private int defaultAmount(int i, ItemStack stack) {
        if (FluidGhostItem.is(stack)) {
            return Math.max(1, FluidGhostItem.amount(stack));
        }
        boolean fluid = !itemMode(i) && !InterfaceBlockEntity.containedFluid(stack).isEmpty();
        return fluid ? stack.getCount() * InterfaceBlockEntity.MB_PER_BUCKET : stack.getCount();
    }

    @Override
    public void setGhost(Player player, int slotId, ItemStack stack) {
        if (hasAspirator()) {
            return;
        }
        if (isGhost(slotId) && be != null) {
            int i = this.slots.get(slotId).getContainerSlot();
            be.setSlot(i, stack, defaultAmount(i, stack.copyWithCount(1)));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_REDSTONE) {
            data.set(0, redstoneMode().next(true).ordinal());
            return true;
        }
        if (id == BUTTON_OPEN_ASPIRATOR) {
            if (be != null && be.hasAspirator() && player instanceof ServerPlayer sp) {
                AetherialAspiratorItem.openForInterface(sp, be.getBlockPos());
                return true;
            }
            return false;
        }
        if (id == BUTTON_TOGGLE_ASPIRATOR) {
            if (be != null && be.hasAspirator()) {
                AspiratorConfigData cur = be.aspiratorConfig();
                boolean nextEnabled = !cur.enabled();
                be.setAspiratorConfig(cur.withEnabled(nextEnabled));
                if (!player.level().isClientSide()) {
                    player.level().playSound(null, be.getBlockPos(), ModSounds.RELAY_CLICK.get(),
                            SoundSource.BLOCKS, 0.25f, nextEnabled ? 1.45f : 1.05f);
                }
                return true;
            }
            return false;
        }
        if (id == BUTTON_TOGGLE_ASPIRATOR_GOLEM) {
            if (be != null && be.hasAspirator()) {
                AspiratorConfigData cur = be.aspiratorConfig();
                boolean nextShow = !cur.showGolem();
                be.setAspiratorConfig(cur.withShowGolem(nextShow));
                if (!player.level().isClientSide()) {
                    player.level().playSound(null, be.getBlockPos(), ModSounds.RELAY_CLICK.get(),
                            SoundSource.BLOCKS, 0.25f, nextShow ? 1.4f : 1.1f);
                }
                return true;
            }
            return false;
        }
        if (id >= BUTTON_MODE && id < BUTTON_MODE + InterfaceBlockEntity.SLOTS) {
            if (hasAspirator()) {
                return false;
            }
            data.set(1, data.get(1) ^ (1 << (id - BUTTON_MODE)));
            return true;
        }
        return false;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (hasAspirator() && slotId >= 0 && slotId < containerSlotCount) {
            return;
        }
        if (isGhost(slotId)) {
            int i = this.slots.get(slotId).getContainerSlot();
            ItemStack carried = ghostFor(getCarried());
            if (clickType == ClickType.QUICK_MOVE) {
                clearSlot(i);
            } else if (clickType == ClickType.PICKUP && !carried.isEmpty() && be != null) {
                // an item on the cursor: set it (the amount follows the cursor stack, then it is edited in the settings window)
                be.setSlot(i, carried, defaultAmount(i, carried));
            }
            // everything else (wheel, dragging, a click with an empty hand, which opens the settings window on the client) is skipped
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        if (index == aspiratorMenuSlot) {
            ItemStack copy = stack.copy();
            if (!moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
            return finishQuickMove(slot, stack, copy, player);
        }
        boolean fromPlayer = index >= playerStart && index < playerEnd;
        if (fromPlayer && stack.getItem() instanceof AetherialAspiratorItem) {
            ItemStack copy = stack.copy();
            if (!moveItemStackTo(stack, aspiratorMenuSlot, aspiratorMenuSlot + 1, false)) {
                return ItemStack.EMPTY;
            }
            return finishQuickMove(slot, stack, copy, player);
        }
        if (hasAspirator()) {
            if (index < containerSlotCount) {
                return ItemStack.EMPTY;
            }
            if (!fromPlayer) {
                return super.quickMoveStack(player, index);
            }
            if (stack.getItem() instanceof UpgradeItem) {
                ItemStack copy = stack.copy();
                if (!moveUpgradeIn(stack)) {
                    return ItemStack.EMPTY;
                }
                return finishQuickMove(slot, stack, copy, player);
            }
            return ItemStack.EMPTY;
        }
        if (!fromPlayer || stack.getItem() instanceof UpgradeItem) {
            return super.quickMoveStack(player, index);
        }
        // shift-click from the inventory goes to the input row: the item goes straight to the network (when terminals are far away)
        int inboxStart = InterfaceBlockEntity.SLOTS * 2;
        ItemStack copy = stack.copy();
        if (!moveItemStackTo(stack, inboxStart, inboxStart + InterfaceBlockEntity.SLOTS, false)) {
            return ItemStack.EMPTY;
        }
        return finishQuickMove(slot, stack, copy, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return config.stillValid(player);
    }

    /** With a Fuzzy Card the item config slots keep anything that matches (any components, or a tag chosen with a middle-click). */
    @Override
    public boolean fuzzyActive(int slotId) {
        return !hasAspirator() && slotId < InterfaceBlockEntity.SLOTS && itemGhost(slotId) && !isFluidSlot(slotId)
                && hasUpgrade(UpgradeType.FUZZY);
    }
}
