package com.golemlogix.menu;

import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.items.UpgradeItem;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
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

/**
 * Bus menu: 3x3 ghost filter slots, priority, upgrade slots to the right of the window and buttons on the left: the redstone
 * mode (with a Redstone Module), the order (Export and Formation Buses), allow / deny list (Import Bus and Periscope) and the
 * periscope's access (both ways, insert only, extract only), as the storage bus of AE2 or RS.
 */
public class BusMenu extends GolemMenu {
    public static final int IMAGE_HEIGHT = 212;
    public static final int IMAGE_WIDTH = 176;

    /** Left edge of the filter grid frame: the grid and the priority panel (54) stand symmetrically in the window. */
    public static final int FILTER_X = 29;

    public static final int KIND_IMPORT = 0;
    public static final int KIND_EXPORT = 1;
    public static final int KIND_PERISCOPE = 2;
    /** The Formation Bus: an export-bus filter and upgrades, no priority. */
    public static final int KIND_FORMATION = 3;
    /** The order button of the Export and Formation Buses (in order / round robin / at random). */
    public static final int BUTTON_ORDER = 30;
    /** Allow / deny list (Import Bus, Periscope). */
    public static final int BUTTON_LIST = 31;
    /** The periscope's access: both ways, insert only, extract only. */
    public static final int BUTTON_ACCESS = 32;
    /** The Formation Bus's fluid replacement toggle (replace fluids vs respect fluids). */
    public static final int BUTTON_FLUIDS = 33;

    private final Container filters;
    private final int kind;
    private final ContainerData data;

    public static UpgradeSpec specOf(int kind) {
        return switch (kind) {
            case KIND_EXPORT -> UpgradeSpec.EXPORT_BUS;
            case KIND_FORMATION -> UpgradeSpec.FORMATION_BUS;
            case KIND_IMPORT -> UpgradeSpec.IMPORT_BUS;
            default -> UpgradeSpec.PERISCOPE;
        };
    }

    private static int dataCount(int kind) {
        return kind == KIND_FORMATION ? 5 : 4;
    }

    public static BusMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        int kind = buf.readVarInt();
        return new BusMenu(id, inv, new SimpleContainer(BusBlockEntity.FILTER_SLOTS),
                new SimpleContainer(specOf(kind).slots()), kind,
                new SimpleContainerData(dataCount(kind)));
    }

    public BusMenu(int id, Inventory inv, Container filters, Container upgrades, int kind, ContainerData data) {
        super(ModMenus.BUS.get(), id);
        this.filters = filters;
        this.kind = kind;
        this.data = data;
        for (int i = 0; i < filters.getContainerSize(); i++) {
            this.addSlot(new GhostSlot(filters, i, FILTER_X + 2 + (i % 3) * 18, 20 + (i / 3) * 18));
        }
        this.containerSlotCount = filters.getContainerSize();
        addUpgradeSlots(upgrades, specOf(kind), IMAGE_WIDTH + 5, 8);
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    public boolean isExport() {
        return kind == KIND_EXPORT;
    }

    public boolean isPeriscope() {
        return kind == KIND_PERISCOPE;
    }

    public boolean isFormation() {
        return kind == KIND_FORMATION;
    }

    /** True when a fluid-bearing container in a bus filter slot is explicitly set to match the container item itself. */
    public static boolean isItemMode(ItemStack filter) {
        return !filter.isEmpty() && !FluidGhostItem.is(filter)
                && filter.getOrDefault(ModDataComponents.FILTER_ITEM_MODE.get(), false);
    }

    private static FluidStack containerFluid(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).orElse(FluidStack.EMPTY);
    }

    /** True when a bus filter slot filters a fluid (a JEI fluid ghost, or a filled container not toggled into item mode). */
    public static boolean isFluidFilter(ItemStack filter) {
        return !filter.isEmpty() && !isItemMode(filter)
                && (FluidGhostItem.is(filter) || !containerFluid(filter).isEmpty());
    }

    /** True when a bus filter ghost can switch between Fluid (mB) and Container Item mode (excludes bucketless fluids). */
    public static boolean fluidSwitchable(ItemStack filter) {
        if (filter.isEmpty()) {
            return false;
        }
        if (FluidGhostItem.is(filter)) {
            FluidStack fluid = FluidGhostItem.fluid(filter);
            if (fluid.isEmpty()) {
                return false;
            }
            ItemStack bucket = new ItemStack(fluid.getFluid().getBucket());
            return !bucket.isEmpty() && !containerFluid(bucket).isEmpty();
        }
        return !containerFluid(filter).isEmpty();
    }

    /** Switches a bus filter ghost between Fluid mode and Container Item mode, scaling any Export Bus keep amount. */
    public static ItemStack toggleFluidMode(ItemStack filter, boolean scaleKeep) {
        int keep = keep(filter);
        if (FluidGhostItem.is(filter)) {
            FluidStack fluid = FluidGhostItem.fluid(filter);
            ItemStack bucket = new ItemStack(fluid.getFluid().getBucket());
            FluidStack bf = bucket.isEmpty() ? FluidStack.EMPTY : containerFluid(bucket);
            if (bf.isEmpty()) {
                return filter;
            }
            int unit = Math.max(1, bf.getAmount());
            ItemStack out = bucket.copyWithCount(1);
            out.set(ModDataComponents.FILTER_ITEM_MODE.get(), true);
            if (scaleKeep && keep > 0) {
                out.set(ModDataComponents.KEEP_AMOUNT.get(), Math.max(1, keep / unit));
            }
            return out;
        }
        FluidStack fluid = containerFluid(filter);
        if (fluid.isEmpty()) {
            return filter;
        }
        int unit = Math.max(1, fluid.getAmount());
        ItemStack out = filter.copyWithCount(1);
        if (isItemMode(filter)) {
            out.remove(ModDataComponents.FILTER_ITEM_MODE.get());
            out.remove(ModDataComponents.FUZZY_TAG.get());
            if (scaleKeep && keep > 0) {
                out.set(ModDataComponents.KEEP_AMOUNT.get(), (int) Math.min(Integer.MAX_VALUE, (long) keep * unit));
            } else {
                out.remove(ModDataComponents.KEEP_AMOUNT.get());
            }
        } else {
            out.set(ModDataComponents.FILTER_ITEM_MODE.get(), true);
            if (scaleKeep && keep > 0) {
                out.set(ModDataComponents.KEEP_AMOUNT.get(), Math.max(1, keep / unit));
            } else {
                out.remove(ModDataComponents.KEEP_AMOUNT.get());
            }
        }
        return out;
    }

    /** How much the container in front should hold of what a filter ghost names (0: export without a limit). */
    public static int keep(ItemStack filter) {
        return filter.getOrDefault(ModDataComponents.KEEP_AMOUNT.get(), 0);
    }

    public int keepAt(int slot) {
        return slot >= 0 && slot < filters.getContainerSize() ? keep(filters.getItem(slot)) : 0;
    }

    public ItemStack filterAt(int slot) {
        return slot >= 0 && slot < filters.getContainerSize() ? filters.getItem(slot) : ItemStack.EMPTY;
    }

    /** The bus slot window: keep limit on Export Bus (0: no limit), TOGGLE_FLUID on fluid-capable buses, or <0 to clear. */
    public void setKeep(int slot, int amount) {
        if (slot < 0 || slot >= filters.getContainerSize() || filters.getItem(slot).isEmpty()) {
            return;
        }
        if (amount == StockRequesterMenu.TOGGLE_FLUID) {
            if (!isFormation()) {
                filters.setItem(slot, toggleFluidMode(filters.getItem(slot), isExport()));
            }
            return;
        }
        if (amount < 0) {
            filters.setItem(slot, ItemStack.EMPTY);
            return;
        }
        if (!isExport()) {
            return;
        }
        ItemStack f = filters.getItem(slot).copy();
        if (amount == 0) {
            f.remove(ModDataComponents.KEEP_AMOUNT.get());
        } else {
            f.set(ModDataComponents.KEEP_AMOUNT.get(), amount);
        }
        filters.setItem(slot, f);
    }

    /** The Export and Formation Buses go through their filter slots in an order. */
    public boolean hasOrder() {
        return isFormation() || isExport();
    }

    /** The order of the filter slots (FormationBusBlockEntity.IN_ORDER, ROUND_ROBIN, RANDOM). */
    public int order() {
        return hasOrder() ? data.get(2) : 0;
    }

    /** The Import Bus and the Periscope filter as an allow or a deny list. */
    public boolean hasList() {
        return isPeriscope() || kind == KIND_IMPORT;
    }

    public boolean denyList() {
        return hasList() && data.get(isPeriscope() ? 3 : 2) != 0;
    }

    /** The periscope's access (PeriscopeBlockEntity.BOTH, INSERT_ONLY, EXTRACT_ONLY). */
    public int access() {
        return isPeriscope() ? data.get(2) : 0;
    }

    /** Whether the Formation Bus may place blocks into replaceable fluids such as water. */
    public boolean replaceFluids() {
        return isFormation() && data.get(3) != 0;
    }

    /** True while auto-craft planning was recently deferred by the planner budget cap. */
    public boolean isPlanningDeferred() {
        if (isExport()) {
            return data.getCount() > 3 && data.get(3) != 0;
        }
        if (isFormation()) {
            return data.getCount() > 4 && data.get(4) != 0;
        }
        return false;
    }

    public int getPriority() {
        return data.get(0);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(data.get(1));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_REDSTONE) {
            data.set(1, redstoneMode().next(!isPeriscope()).ordinal());
            return true;
        }
        if (id == BUTTON_ORDER && hasOrder()) {
            data.set(2, (order() + 1) % 3);
            return true;
        }
        if (id == BUTTON_LIST && hasList()) {
            data.set(isPeriscope() ? 3 : 2, denyList() ? 0 : 1);
            return true;
        }
        if (id == BUTTON_ACCESS && isPeriscope()) {
            data.set(2, (access() + 1) % 3);
            return true;
        }
        if (id == BUTTON_FLUIDS && isFormation()) {
            data.set(3, replaceFluids() ? 0 : 1);
            return true;
        }
        if (isFormation()) {
            return false;
        }
        return Priority.handle(data, id);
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
        // upgrades go into their slots (and back), everything else from the inventory is copied into the filter
        if (!fromPlayer || stack.getItem() instanceof UpgradeItem) {
            return super.quickMoveStack(player, index);
        }
        copyToFilter(filters, containerSlotCount, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return filters.stillValid(player);
    }

    @Override
    protected boolean itemGhost(int slotId) {
        return super.itemGhost(slotId) && !isFluidFilter(this.slots.get(slotId).getItem());
    }

    /** With a Fuzzy Card the item filters match fuzzily, and a middle-click chooses a filter's tag. */
    @Override
    public boolean fuzzyActive(int slotId) {
        return slotId < filters.getContainerSize() && itemGhost(slotId) && hasUpgrade(UpgradeType.FUZZY);
    }
}
