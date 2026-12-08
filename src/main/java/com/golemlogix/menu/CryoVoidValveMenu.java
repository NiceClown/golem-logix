package com.golemlogix.menu;

import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.blockentity.OwnedContainer;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.Transfers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Menu for {@link CryoVoidValveBlock}: 1 cassette slot + 9x6 (54) ghost partition filter grid with
 * per-slot void-overflow toggles, fuzzy toggle, populate-from-disk, toggle-void-all, and clear actions.
 */
public class CryoVoidValveMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 212;
    public static final int IMAGE_HEIGHT = 246;

    public static final int DISK_SLOT = 0;
    public static final int FILTER_START = 1;
    public static final int FILTER_COUNT = DiskPartitionData.SLOTS;
    public static final int FILTER_END = FILTER_START + FILTER_COUNT;

    public static final int GRID_X = 25;
    public static final int GRID_Y = 47;
    public static final int DISK_X = 10;
    public static final int DISK_Y = 27;

    public static final int BUTTON_FUZZY = 0;
    public static final int BUTTON_FROM_DISK = 1;
    public static final int BUTTON_TOGGLE_VOID_ALL = 2;
    public static final int BUTTON_CLEAR = 3;
    public static final int BUTTON_MODE = 4;
    public static final int BUTTON_EQUAL = 5;

    public static final int DISK_NONE = 0;
    public static final int DISK_ITEM = 1;
    public static final int DISK_FLUID = 2;

    private static final int DATA_COUNT = 5;

    private final Container diskSlot;
    @Nullable
    private final CryoVoidValveBlockEntity valve;
    private final SimpleContainer filters = new SimpleContainer(FILTER_COUNT);
    private final ContainerData data;
    @Nullable
    private final Consumer<Container> diskListener;

    private long voidMask;
    private boolean fuzzy;
    private boolean equal;
    private boolean blacklist;
    private boolean syncing;

    public static CryoVoidValveMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new CryoVoidValveMenu(id, inv, new SimpleContainer(1), null, new SimpleContainerData(DATA_COUNT));
    }

    public CryoVoidValveMenu(int id, Inventory inv, CryoVoidValveBlockEntity valve) {
        this(id, inv, valve.getDiskSlot(), valve, null);
    }

    private CryoVoidValveMenu(int id, Inventory inv, Container diskSlot,
                              @Nullable CryoVoidValveBlockEntity valve, @Nullable ContainerData clientData) {
        super(ModMenus.CRYO_VOID_VALVE.get(), id);
        this.diskSlot = diskSlot;
        this.valve = valve;

        this.addSlot(new Slot(diskSlot, 0, DISK_X, DISK_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DiskStorage.isDisk(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        for (int i = 0; i < FILTER_COUNT; i++) {
            int col = i % DiskPartitionData.COLS;
            int row = i / DiskPartitionData.COLS;
            this.addSlot(new GhostSlot(filters, i, GRID_X + col * 18, GRID_Y + row * 18));
        }

        this.containerSlotCount = FILTER_END;
        addPlayerSlots(inv, GRID_X, 166);

        if (clientData != null) {
            this.data = clientData;
            this.diskListener = null;
        } else {
            this.data = new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> (int) (voidMask & 0xFFFFL);
                        case 1 -> (int) ((voidMask >>> 16) & 0xFFFFL);
                        case 2 -> (int) ((voidMask >>> 32) & 0xFFFFL);
                        case 3 -> (int) ((voidMask >>> 48) & 0x3FL);
                        case 4 -> packFlags();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {
                }

                @Override
                public int getCount() {
                    return DATA_COUNT;
                }
            };
            loadFromDisk();
            if (diskSlot instanceof OwnedContainer owned) {
                this.diskListener = c -> loadFromDisk();
                owned.addListener(this.diskListener);
            } else {
                this.diskListener = null;
            }
        }
        addDataSlots(this.data);
    }

    private int packFlags() {
        int attached = valve != null && valve.isAttachedToCabinet() ? 1 : 0;
        int fuzzyBit = fuzzy ? 2 : 0;
        int kind = diskKindOf(diskSlot.getItem(0));
        int equalBit = (!blacklist && equal) ? 16 : 0;
        int blacklistBit = blacklist ? 32 : 0;
        return attached | fuzzyBit | (kind << 2) | equalBit | blacklistBit;
    }

    private static int diskKindOf(ItemStack stack) {
        if (DiskStorage.isItemDisk(stack)) {
            return DISK_ITEM;
        }
        if (DiskStorage.isFluidDisk(stack)) {
            return DISK_FLUID;
        }
        return DISK_NONE;
    }

    public boolean isAttached() {
        return (data.get(4) & 1) != 0;
    }

    public boolean isFuzzy() {
        return (data.get(4) & 2) != 0;
    }

    public int diskKind() {
        return (data.get(4) >>> 2) & 3;
    }

    public boolean isEqual() {
        return (data.get(4) & 16) != 0;
    }

    public boolean isBlacklist() {
        return (data.get(4) & 32) != 0;
    }

    public boolean hasDisk() {
        return diskKind() != DISK_NONE;
    }

    public boolean isItemDisk() {
        return diskKind() == DISK_ITEM;
    }

    public boolean isFluidDisk() {
        return diskKind() == DISK_FLUID;
    }

    /** Custom name currently stored on the inserted cassette in slot 0, or empty string if unnamed/absent. */
    public String currentDiskCustomName() {
        ItemStack disk = this.slots.get(DISK_SLOT).getItem();
        if (!DiskStorage.isDisk(disk)) {
            return "";
        }
        Component custom = disk.get(DataComponents.CUSTOM_NAME);
        return custom != null ? custom.getString() : "";
    }

    @Override
    public void renameTarget(Player player, String rawName) {
        if (valve == null || valve.isRemoved() || !stillValid(player)) {
            return;
        }
        ItemStack disk = diskSlot.getItem(0);
        if (!DiskStorage.isDisk(disk)) {
            return;
        }
        String cleaned = sanitizeCustomName(rawName);
        if (cleaned.isEmpty()) {
            disk.remove(DataComponents.CUSTOM_NAME);
        } else {
            disk.set(DataComponents.CUSTOM_NAME, Component.literal(cleaned));
        }
        diskSlot.setChanged();
    }

    public long voidMask() {
        return isBlacklist() ? 0L : (data.get(0) & 0xFFFFL)
                | ((data.get(1) & 0xFFFFL) << 16)
                | ((data.get(2) & 0xFFFFL) << 32)
                | ((data.get(3) & 0x3FL) << 48);
    }

    public boolean isVoidSlot(int filterIndex) {
        return !isBlacklist() && filterIndex >= 0 && filterIndex < FILTER_COUNT
                && (voidMask() & (1L << filterIndex)) != 0L
                && !filters.getItem(filterIndex).isEmpty();
    }

    public boolean allFilledVoid() {
        return !isBlacklist() && DiskStorage.allFilledVoid(voidMask(), filledMask());
    }

    public int filledCount() {
        int n = 0;
        for (int i = 0; i < FILTER_COUNT; i++) {
            if (!filters.getItem(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    public int voidCount() {
        return isBlacklist() ? 0 : Long.bitCount(voidMask() & filledMask());
    }

    private long filledMask() {
        long mask = 0L;
        for (int i = 0; i < FILTER_COUNT; i++) {
            if (!filters.getItem(i).isEmpty()) {
                mask |= 1L << i;
            }
        }
        return mask;
    }

    public boolean isFilterSlot(int slotId) {
        return slotId >= FILTER_START && slotId < FILTER_END;
    }

    /** Server: loads partition filter entries, voidMask, fuzzy, equal, and blacklist flags from the disk in slot 0. */
    private void loadFromDisk() {
        if (syncing) {
            return;
        }
        syncing = true;
        try {
            ItemStack disk = diskSlot.getItem(0);
            DiskPartitionData part = DiskStorage.partition(disk);
            if (part == null || !DiskStorage.isDisk(disk)) {
                for (int i = 0; i < FILTER_COUNT; i++) {
                    filters.setItem(i, ItemStack.EMPTY);
                }
                voidMask = 0L;
                fuzzy = false;
                equal = false;
                blacklist = false;
            } else {
                for (int i = 0; i < FILTER_COUNT; i++) {
                    filters.setItem(i, part.filterAt(i).copy());
                }
                voidMask = part.voidMask();
                fuzzy = !DiskStorage.isFluidDisk(disk) && part.fuzzy();
                blacklist = part.blacklist();
                equal = !blacklist && part.equal();
            }
        } finally {
            syncing = false;
        }
    }

    /** Server: writes the current filter grid and partition flags back onto the disk in slot 0. */
    private void saveToDisk() {
        if (syncing || valve == null) {
            return;
        }
        ItemStack disk = diskSlot.getItem(0);
        if (!DiskStorage.isDisk(disk)) {
            return;
        }
        syncing = true;
        try {
            List<ItemStack> list = new ArrayList<>(FILTER_COUNT);
            long cleanedMask = 0L;
            for (int i = 0; i < FILTER_COUNT; i++) {
                ItemStack s = filters.getItem(i);
                if (s.isEmpty()) {
                    list.add(ItemStack.EMPTY);
                } else {
                    list.add(s.copyWithCount(1));
                    if (!blacklist && (voidMask & (1L << i)) != 0L) {
                        cleanedMask |= 1L << i;
                    }
                }
            }
            boolean effectiveFuzzy = !DiskStorage.isFluidDisk(disk) && fuzzy;
            boolean effectiveEqual = !blacklist && equal;
            DiskPartitionData next = new DiskPartitionData(list, cleanedMask, effectiveFuzzy, effectiveEqual, blacklist);
            voidMask = next.voidMask();
            fuzzy = effectiveFuzzy;
            equal = next.equal();
            blacklist = next.blacklist();
            DiskStorage.setPartition(disk, next.isDefault() ? null : next);
            diskSlot.setChanged();
        } finally {
            syncing = false;
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (diskListener != null && diskSlot instanceof OwnedContainer owned) {
            owned.removeListener(diskListener);
        }
    }

    /** Converts a clicked/dragged stack to a valid filter ghost for the currently inserted disk, or EMPTY if incompatible. */
    public static ItemStack normalizeFilterForDisk(ItemStack raw, boolean fluidDisk) {
        if (raw.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (fluidDisk) {
            ItemStack g = ghostFor(raw);
            FluidStack f = FluidGhostItem.fluid(g);
            if (f.isEmpty()) {
                f = Transfers.fluidOf(g);
            }
            return f.isEmpty() ? ItemStack.EMPTY : FluidGhostItem.of(f.copyWithAmount(1000));
        }
        if (FluidGhostItem.is(raw)) {
            return ItemStack.EMPTY;
        }
        return Fuzzy.plain(raw).copyWithCount(1);
    }

    private static boolean sameFilterEntry(ItemStack a, ItemStack b, boolean fluidDisk) {
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        if (fluidDisk) {
            FluidStack fa = FluidGhostItem.fluid(a);
            FluidStack fb = FluidGhostItem.fluid(b);
            return !fa.isEmpty() && !fb.isEmpty() && FluidStack.isSameFluidSameComponents(fa, fb);
        }
        return ItemStack.isSameItemSameComponents(Fuzzy.plain(a), Fuzzy.plain(b));
    }

    private boolean addUniqueFilter(ItemStack normalized, boolean fluidDisk) {
        if (normalized.isEmpty()) {
            return false;
        }
        int firstEmpty = -1;
        for (int i = 0; i < FILTER_COUNT; i++) {
            ItemStack existing = filters.getItem(i);
            if (existing.isEmpty()) {
                if (firstEmpty < 0) {
                    firstEmpty = i;
                }
            } else if (sameFilterEntry(existing, normalized, fluidDisk)) {
                return false;
            }
        }
        if (firstEmpty >= 0) {
            filters.setItem(firstEmpty, normalized);
            voidMask &= ~(1L << firstEmpty);
            return true;
        }
        return false;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        ItemStack disk = diskSlot.getItem(0);
        if (!DiskStorage.isDisk(disk)) {
            return false;
        }
        boolean fluidDisk = DiskStorage.isFluidDisk(disk);
        switch (id) {
            case BUTTON_FUZZY -> {
                if (fluidDisk) {
                    return false;
                }
                fuzzy = !fuzzy;
                saveToDisk();
                return true;
            }
            case BUTTON_FROM_DISK -> {
                populateFromDisk(disk, fluidDisk);
                saveToDisk();
                return true;
            }
            case BUTTON_TOGGLE_VOID_ALL -> {
                if (blacklist) {
                    return false;
                }
                long filled = filledMask();
                if (filled == 0L) {
                    return false;
                }
                voidMask = DiskStorage.toggleVoidAll(voidMask, filled);
                saveToDisk();
                return true;
            }
            case BUTTON_CLEAR -> {
                for (int i = 0; i < FILTER_COUNT; i++) {
                    filters.setItem(i, ItemStack.EMPTY);
                }
                voidMask = 0L;
                fuzzy = false;
                equal = false;
                blacklist = false;
                saveToDisk();
                return true;
            }
            case BUTTON_MODE -> {
                blacklist = !blacklist;
                if (blacklist) {
                    voidMask = 0L;
                    equal = false;
                }
                saveToDisk();
                return true;
            }
            case BUTTON_EQUAL -> {
                if (blacklist || filledMask() == 0L) {
                    return false;
                }
                equal = !equal;
                saveToDisk();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void populateFromDisk(ItemStack disk, boolean fluidDisk) {
        if (fluidDisk) {
            for (FluidStack f : DiskStorage.fluids(disk)) {
                if (!f.isEmpty()) {
                    addUniqueFilter(FluidGhostItem.of(f.copyWithAmount(1000)), true);
                }
            }
        } else {
            for (Map.Entry<ItemKey, Integer> e : DiskStorage.items(disk).entrySet()) {
                if (e.getValue() > 0 && !e.getKey().stack().isEmpty()) {
                    addUniqueFilter(Fuzzy.plain(e.getKey().stack()).copyWithCount(1), false);
                }
            }
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (isFilterSlot(slotId)) {
            handlePartitionClick(slotId - FILTER_START, button, clickType);
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    private void handlePartitionClick(int fi, int button, ContainerInput clickType) {
        ItemStack disk = diskSlot.getItem(0);
        if (!DiskStorage.isDisk(disk)) {
            return;
        }
        boolean fluidDisk = DiskStorage.isFluidDisk(disk);
        if (clickType == ContainerInput.QUICK_MOVE) {
            filters.setItem(fi, ItemStack.EMPTY);
            voidMask &= ~(1L << fi);
            saveToDisk();
            return;
        }
        if (clickType != ContainerInput.PICKUP) {
            return;
        }
        ItemStack carried = getCarried();
        ItemStack cur = filters.getItem(fi);
        if (!carried.isEmpty()) {
            ItemStack normalized = normalizeFilterForDisk(carried, fluidDisk);
            if (normalized.isEmpty()) {
                return;
            }
            if (!sameFilterEntry(cur, normalized, fluidDisk)) {
                voidMask &= ~(1L << fi);
            }
            filters.setItem(fi, normalized);
            saveToDisk();
            return;
        }
        if (cur.isEmpty()) {
            return;
        }
        if (button == 1) {
            // Empty-hand right-click toggles Void Overflow on this whitelisted slot (locked off in Blacklist mode)
            if (blacklist) {
                return;
            }
            voidMask ^= 1L << fi;
            saveToDisk();
        } else if (button == 0) {
            // Empty-hand left-click clears this filter slot
            filters.setItem(fi, ItemStack.EMPTY);
            voidMask &= ~(1L << fi);
            saveToDisk();
        }
    }

    @Override
    public void setGhost(Player player, int slotId, ItemStack stack) {
        if (!isFilterSlot(slotId)) {
            return;
        }
        ItemStack disk = diskSlot.getItem(0);
        if (!DiskStorage.isDisk(disk)) {
            return;
        }
        int fi = slotId - FILTER_START;
        if (stack.isEmpty()) {
            filters.setItem(fi, ItemStack.EMPTY);
            voidMask &= ~(1L << fi);
            saveToDisk();
            return;
        }
        boolean fluidDisk = DiskStorage.isFluidDisk(disk);
        ItemStack normalized = normalizeFilterForDisk(stack, fluidDisk);
        if (normalized.isEmpty()) {
            return;
        }
        if (!sameFilterEntry(filters.getItem(fi), normalized, fluidDisk)) {
            voidMask &= ~(1L << fi);
        }
        filters.setItem(fi, normalized);
        saveToDisk();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || slot instanceof GhostSlot) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == DISK_SLOT) {
            if (!this.moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
            return finishQuickMove(slot, stack, copy, player);
        }
        // From player inventory: a magnetic disk goes into slot 0 if empty; otherwise copy into first empty filter slot
        if (DiskStorage.isDisk(stack) && diskSlot.getItem(0).isEmpty()) {
            if (this.moveItemStackTo(stack, DISK_SLOT, DISK_SLOT + 1, false)) {
                return finishQuickMove(slot, stack, copy, player);
            }
            return ItemStack.EMPTY;
        }
        ItemStack disk = diskSlot.getItem(0);
        if (DiskStorage.isDisk(disk)) {
            boolean fluidDisk = DiskStorage.isFluidDisk(disk);
            ItemStack normalized = normalizeFilterForDisk(stack, fluidDisk);
            if (!normalized.isEmpty() && addUniqueFilter(normalized, fluidDisk)) {
                saveToDisk();
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean fuzzyActive(int slotId) {
        return isFilterSlot(slotId) && itemGhost(slotId) && isItemDisk() && isFuzzy();
    }

    @Override
    public void cycleFuzzy(int slotId) {
        super.cycleFuzzy(slotId);
        if (isFilterSlot(slotId)) {
            saveToDisk();
        }
    }

    @Override
    public void setFuzzyTag(int slotId, String tagId) {
        super.setFuzzyTag(slotId, tagId);
        if (isFilterSlot(slotId)) {
            saveToDisk();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (!diskSlot.stillValid(player)) {
            return false;
        }
        if (valve != null && valve.getLevel() != null && !valve.getLevel().isClientSide()) {
            BlockState state = valve.getBlockState();
            if (state.getBlock() instanceof CryoVoidValveBlock && state.getValue(CryoVoidValveBlock.ATTACHED)) {
                BlockPos mountPos = valve.getBlockPos().relative(state.getValue(CryoVoidValveBlock.FACING).getOpposite());
                return hasBuildPermission(player, valve.getLevel(), mountPos);
            }
        }
        return true;
    }
}
