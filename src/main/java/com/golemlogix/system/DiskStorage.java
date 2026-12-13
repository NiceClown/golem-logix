package com.golemlogix.system;

import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.items.MagneticDiskItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Operations with magnetic disks. The contents are stored on the server in DiskStore by the disk UUID;
 * the disk itself only carries the UUID and the STORED counter (for the tooltip and the fill bar).
 * A disk stores a plain amount of pieces, any number of types; equipment takes many pieces each (see Gear).
 */
public final class DiskStorage {
    /** Bumped whenever any disk's item map or storedItems changes (server). */
    private static long itemMutationEpoch;
    /** Bumped whenever any disk's fluid list or storedFluids changes (server). */
    private static long fluidMutationEpoch;
    /** Bumped whenever a brand-new UUID or DiskStore.Disk entry is allocated (server). */
    private static long diskAllocEpoch;
    /** Bumped whenever a disk's partition component is mutated via {@link #setPartition}. */
    private static long partitionMutationEpoch;

    private DiskStorage() {
    }

    static long itemMutationEpoch() {
        return itemMutationEpoch;
    }

    public static long fluidMutationEpoch() {
        return fluidMutationEpoch;
    }

    static void markFluidsMutated() {
        fluidMutationEpoch++;
    }

    static long diskAllocEpoch() {
        return diskAllocEpoch;
    }

    static long partitionMutationEpoch() {
        return partitionMutationEpoch;
    }

    static void markItemsMutated() {
        itemMutationEpoch++;
    }

    static void markDiskAllocated() {
        diskAllocEpoch++;
    }

    public static boolean isItemDisk(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof MagneticDiskItem d && !d.isFluid();
    }

    public static boolean isFluidDisk(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof MagneticDiskItem d && d.isFluid();
    }

    public static boolean isDisk(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof MagneticDiskItem;
    }

    /** Maximum number of whitelist filter slots on a partitioned cassette (9x6). */
    public static final int PARTITION_SLOTS = 54;
    /** Bitmask covering all 54 valid partition slots (bits 0..53). */
    public static final long PARTITION_MASK = (1L << PARTITION_SLOTS) - 1L;

    /** Restricts a void bitmask to valid 54-slot indices that currently hold a filter entry. */
    public static long cleanVoidMask(long rawVoidMask, long filledMask) {
        return rawVoidMask & filledMask & PARTITION_MASK;
    }

    /** Restricts a void bitmask with Blacklist safety enforcement (always 0L in Blacklist mode). */
    public static long cleanVoidMask(long rawVoidMask, long filledMask, boolean blacklist) {
        return blacklist ? 0L : cleanVoidMask(rawVoidMask, filledMask);
    }

    /** Equal flag safety invariant: always false in Blacklist mode or when no filter slots are filled. */
    public static boolean cleanEqualFlag(boolean requestedEqual, long filledMask, boolean blacklist) {
        return requestedEqual && !blacklist && (filledMask & PARTITION_MASK) != 0L;
    }

    /** Per-resource capacity quota in Equal Distribution mode: {@code min(cap, matchingSlots * max(1, cap / filterCount))}. */
    public static long equalSlotQuota(int cap, int filterCount, int matchingSlots) {
        if (cap <= 0 || filterCount <= 0 || matchingSlots <= 0) {
            return 0L;
        }
        long baseShare = Math.max(1L, (long) cap / filterCount);
        return Math.min((long) cap, (long) matchingSlots * baseShare);
    }

    /** True when at least one slot is filled and every filled slot has its void bit set. */
    public static boolean allFilledVoid(long voidMask, long filledMask) {
        long filled = filledMask & PARTITION_MASK;
        return filled != 0L && (voidMask & filled) == filled;
    }

    /** Toggles void on all filled slots: clears all if all filled slots are already void, else marks every filled slot. */
    public static long toggleVoidAll(long currentVoidMask, long filledMask) {
        long filled = filledMask & PARTITION_MASK;
        if (filled == 0L) {
            return 0L;
        }
        return (currentVoidMask & filled) == filled ? 0L : filled;
    }

    /** Partition configuration stored on the disk, or null if none is set. */
    @Nullable
    public static DiskPartitionData partition(ItemStack disk) {
        return isDisk(disk) ? disk.get(ModDataComponents.DISK_PARTITION.get()) : null;
    }

    /** True when the disk has at least one partition entry configured (either Whitelist or Blacklist). */
    public static boolean isPartitioned(ItemStack disk) {
        DiskPartitionData data = partition(disk);
        return data != null && !data.isEmpty();
    }

    /** True when the disk has at least one Whitelist partition entry configured. */
    public static boolean isWhitelistPartitioned(ItemStack disk) {
        DiskPartitionData data = partition(disk);
        return data != null && !data.isEmpty() && !data.blacklist();
    }

    /** True when the disk has at least one Blacklist partition entry configured. */
    public static boolean isBlacklistPartitioned(ItemStack disk) {
        DiskPartitionData data = partition(disk);
        return data != null && !data.isEmpty() && data.blacklist();
    }

    /** Writes (or clears if default/null) the disk's partition component. */
    public static void setPartition(ItemStack disk, @Nullable DiskPartitionData data) {
        if (!isDisk(disk)) {
            return;
        }
        if (data == null || data.isDefault()) {
            disk.remove(ModDataComponents.DISK_PARTITION.get());
        } else {
            disk.set(ModDataComponents.DISK_PARTITION.get(), data);
        }
        partitionMutationEpoch++;
    }

    /** True when an item disk accepts {@code key} (unpartitioned: all; whitelist: matches; blacklist: does not match). */
    public static boolean allowsItem(ItemStack disk, ItemKey key) {
        if (!isItemDisk(disk) || key == null || key.stack().isEmpty() || FluidGhostItem.is(key.stack())) {
            return false;
        }
        DiskPartitionData data = partition(disk);
        if (data == null || data.isEmpty()) {
            return true;
        }
        return data.blacklist() ? !data.matchesItem(key.stack()) : data.matchesItem(key.stack());
    }

    private static boolean allowsItemWithPartition(ItemStack disk, DiskPartitionData data, ItemKey key) {
        if (!isItemDisk(disk) || key.stack().isEmpty() || FluidGhostItem.is(key.stack())) {
            return false;
        }
        return data.blacklist() ? !data.matchesItem(key.stack()) : data.matchesItem(key.stack());
    }

    /** True ONLY when an item disk has an explicit Whitelist entry matching {@code key} whose void-overflow bit is set. */
    public static boolean voidsOverflowItem(ItemStack disk, ItemKey key) {
        if (!isItemDisk(disk) || key == null || key.stack().isEmpty() || FluidGhostItem.is(key.stack())) {
            return false;
        }
        DiskPartitionData data = partition(disk);
        return data != null && !data.isEmpty() && !data.blacklist() && data.voidsItem(key.stack());
    }

    /** True when a fluid disk accepts {@code fluid} (unpartitioned: all; whitelist: matches; blacklist: does not match). */
    public static boolean allowsFluid(ItemStack disk, FluidStack fluid) {
        if (!isFluidDisk(disk) || fluid.isEmpty()) {
            return false;
        }
        DiskPartitionData data = partition(disk);
        if (data == null || data.isEmpty()) {
            return true;
        }
        return data.blacklist() ? !data.matchesFluid(fluid) : data.matchesFluid(fluid);
    }

    private static boolean allowsFluidWithPartition(DiskPartitionData data, FluidStack fluid) {
        return data.blacklist() ? !data.matchesFluid(fluid) : data.matchesFluid(fluid);
    }

    /** True ONLY when a fluid disk has an explicit Whitelist entry matching {@code fluid} whose void-overflow bit is set. */
    public static boolean voidsOverflowFluid(ItemStack disk, FluidStack fluid) {
        if (!isFluidDisk(disk) || fluid.isEmpty()) {
            return false;
        }
        DiskPartitionData data = partition(disk);
        return data != null && !data.isEmpty() && !data.blacklist() && data.voidsFluid(fluid);
    }

    public static int capacity(ItemStack disk) {
        return disk.getItem() instanceof MagneticDiskItem d ? d.getCapacity() : 0;
    }

    /** The disk store; server thread only (in single player the client thread must not read it bypassing the network). */
    @Nullable
    static DiskStore store() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null || !server.isSameThread() ? null : DiskStore.get(server);
    }

    /** The disk's id in the store (null before its first write). */
    @Nullable
    public static UUID diskId(ItemStack disk) {
        return id(disk);
    }

    @Nullable
    private static UUID id(ItemStack disk) {
        return disk.get(ModDataComponents.DISK_ID.get());
    }

    /** Gives the disk a UUID if it has none yet (on the first write). */
    private static UUID ensureId(ItemStack disk) {
        UUID id = id(disk);
        if (id == null) {
            id = UUID.randomUUID();
            disk.set(ModDataComponents.DISK_ID.get(), id);
            diskAllocEpoch++;
        }
        return id;
    }

    @Nullable
    static DiskStore.Disk read(@Nullable DiskStore st, ItemStack disk) {
        if (st == null) {
            return null;
        }
        UUID id = id(disk);
        return id == null ? null : st.getOrNull(id);
    }

    @Nullable
    private static DiskStore.Disk read(ItemStack disk) {
        // Server thread only: client renderers in singleplayer must never read server maps while they mutate
        return read(store(), disk);
    }

    private static void markStored(ItemStack disk, DiskStore.Disk data, long total) {
        if (total <= 0 && data.isEmpty()) {
            disk.remove(ModDataComponents.STORED.get());
        } else {
            disk.set(ModDataComponents.STORED.get(), (int) Math.min(total, Integer.MAX_VALUE));
        }
    }

    // ---------------------------------------------------------------- items

    /** Sets the disk item's STORED counter from the store (server): old disks were counted by an older rule. */
    public static boolean syncStored(ItemStack disk) {
        if (!isDisk(disk)) {
            return false;
        }
        DiskStore st = store();
        if (st == null) {
            return false;
        }
        DiskStore.Disk d = read(st, disk);
        long stored = d == null ? 0L : (isFluidDisk(disk) ? d.storedFluids : d.storedItems);
        Integer expected = (d == null || (stored <= 0 && d.isEmpty())) ? null : (int) Math.min(stored, Integer.MAX_VALUE);
        Integer shown = disk.get(ModDataComponents.STORED.get());
        if (!Objects.equals(shown, expected)) {
            if (expected == null) {
                disk.remove(ModDataComponents.STORED.get());
            } else {
                disk.set(ModDataComponents.STORED.get(), expected);
            }
            return true;
        }
        return false;
    }

    /** What is on an item disk (read only). */
    public static Map<ItemKey, Integer> items(ItemStack disk) {
        if (!isItemDisk(disk)) {
            return Collections.emptyMap();
        }
        DiskStore.Disk d = read(disk);
        return d == null ? Collections.emptyMap() : Collections.unmodifiableMap(d.items);
    }

    /** Count of one item key on an item disk without wrapper allocations. */
    public static int itemCount(ItemStack disk, ItemKey key) {
        if (!isItemDisk(disk)) {
            return 0;
        }
        DiskStore.Disk d = read(disk);
        return d == null ? 0 : d.items.getOrDefault(key, 0);
    }

    /** How many units are written to the disk (items or mB). */
    public static long storedItems(ItemStack disk) {
        DiskStore.Disk d = read(disk);
        if (d == null) {
            return 0;
        }
        return isFluidDisk(disk) ? d.storedFluids : d.storedItems;
    }

    /** True when this disk holds undecodable entries from a temporarily absent mod (writes and rewinding pause until restored). */
    public static boolean hasUnknown(ItemStack disk) {
        DiskStore.Disk d = read(disk);
        return d != null && d.hasUnknown();
    }

    public static boolean containsItem(ItemStack disk, ItemStack stack) {
        return containsItem(disk, ItemKey.of(stack));
    }

    static boolean containsItem(ItemStack disk, ItemKey key) {
        DiskStore.Disk d = read(disk);
        return d != null && isItemDisk(disk) && d.items.containsKey(key);
    }

    /** Puts items on the disk. Returns how many were actually put (with simulate the disk does not change). */
    public static int insertItem(ItemStack disk, ItemStack stack, boolean simulate) {
        if (!isItemDisk(disk) || stack.isEmpty()) {
            return 0;
        }
        DiskStore st = store();
        if (st == null) {
            return 0;
        }
        DiskStore.Disk d = read(st, disk);
        int cap = capacity(disk);
        int cost = Gear.cost(stack);
        ItemKey key = (!simulate || isPartitioned(disk)) ? ItemKey.of(stack) : null;
        return insertItemDirect(st, disk, d, cap, key, cost, stack.getCount(), simulate);
    }

    /** Hot-path item insert for NetworkStorage: avoids redundant store/capacity/Gear/ItemKey lookups across disks. */
    static int insertItemDirect(@Nullable DiskStore st, ItemStack disk, @Nullable DiskStore.Disk d, int cap,
                                @Nullable ItemKey key, int cost, int count, boolean simulate) {
        if (st == null || count <= 0 || (d != null && d.hasUnknown())) {
            return 0;
        }
        DiskPartitionData part = partition(disk);
        boolean hasPartition = part != null && !part.isEmpty();
        if (hasPartition && (key == null || !allowsItemWithPartition(disk, part, key))) {
            return 0;
        }
        long stored = d == null ? 0 : d.storedItems;
        int n;
        if (hasPartition && part.equal() && !part.blacklist()) {
            long matchingMask = part.matchingItemSlots(key.stack());
            int matchingSlots = Long.bitCount(matchingMask);
            if (matchingSlots <= 0) {
                return 0;
            }
            long slotQuota = equalSlotQuota(cap, part.filterCount(), matchingSlots);
            long slotStored = equalItemSlotStored(d, part, key, cost, matchingMask);
            long availCap = Math.min(Math.max(0L, cap - stored), Math.max(0L, slotQuota - slotStored));
            n = (int) Math.min(availCap / cost, count);
            if (n <= 0 && cost > 1 && slotStored == 0 && slotQuota < cost && cap <= Gear.COST && !holdsGear(d)) {
                n = 1;
            }
        } else {
            n = (int) Math.min((cap - stored) / cost, count);
            // A disk too small for even one by the sum, or partly filled, still takes one piece of equipment if it has none
            if (n <= 0 && cost > 1 && cap <= Gear.COST && !holdsGear(d)) {
                n = 1;
            }
        }
        if (n <= 0 || simulate) {
            return Math.max(n, 0);
        }
        if (d == null) {
            d = st.getOrCreate(ensureId(disk));
        }
        d.items.merge(key, n, Integer::sum);
        d.storedItems += (long) n * cost;
        if (cost > 1) {
            d.gearItems += n;
        }
        markStored(disk, d, d.storedItems);
        st.setDirty();
        d.itemEpoch++;
        itemMutationEpoch++;
        return n;
    }

    private static long equalItemSlotStored(@Nullable DiskStore.Disk d, DiskPartitionData part,
                                            ItemKey key, int cost, long matchingMask) {
        if (d == null || d.items.isEmpty()) {
            return 0L;
        }
        if (!part.fuzzy() && !part.anySlotHasFuzzyTag(matchingMask)) {
            return (long) d.items.getOrDefault(key, 0) * cost;
        }
        long sum = 0L;
        for (Map.Entry<ItemKey, Integer> entry : d.items.entrySet()) {
            int qty = entry.getValue();
            if (qty <= 0) {
                continue;
            }
            int firstSlot = part.firstMatchingItemSlot(entry.getKey().stack());
            if (firstSlot >= 0 && (matchingMask & (1L << firstSlot)) != 0L) {
                sum += (long) qty * Gear.cost(entry.getKey().stack());
            }
        }
        return sum;
    }

    private static boolean holdsGear(@Nullable DiskStore.Disk d) {
        return d != null && d.gearItems > 0;
    }

    /** Takes items from the disk. Returns how many were actually taken. */
    public static int extractItem(ItemStack disk, ItemStack template, int max, boolean simulate) {
        if (!isItemDisk(disk) || template.isEmpty() || max <= 0) {
            return 0;
        }
        DiskStore st = store();
        if (st == null) {
            return 0;
        }
        return extractItemDirect(st, disk, read(st, disk), ItemKey.of(template), Gear.cost(template), max, simulate);
    }

    /** Hot-path item extract for NetworkStorage with pre-resolved DiskStore/Disk, ItemKey, and gear cost. */
    static int extractItemDirect(@Nullable DiskStore st, ItemStack disk, @Nullable DiskStore.Disk d,
                                 ItemKey key, int cost, int max, boolean simulate) {
        if (st == null || d == null || max <= 0) {
            return 0;
        }
        Integer have = d.items.get(key);
        if (have == null) {
            return 0;
        }
        int take = Math.min(max, have);
        if (!simulate) {
            if (take >= have) {
                d.items.remove(key);
            } else {
                d.items.put(key, have - take);
            }
            d.storedItems = Math.max(0, d.storedItems - (long) take * cost);
            if (cost > 1) {
                d.gearItems = Math.max(0, d.gearItems - take);
            }
            markStored(disk, d, d.storedItems);
            st.setDirty();
            d.itemEpoch++;
            itemMutationEpoch++;
        }
        return take;
    }

    // --------------------------------------------------------------- fluids

    public static List<FluidStack> fluids(ItemStack disk) {
        if (!isFluidDisk(disk)) {
            return List.of();
        }
        DiskStore.Disk d = read(disk);
        return d == null ? List.of() : Collections.unmodifiableList(d.fluids);
    }

    /** Amount (mB) of one matching fluid on a fluid disk. */
    public static long fluidCount(ItemStack disk, FluidStack fluid) {
        if (!isFluidDisk(disk) || fluid.isEmpty()) {
            return 0L;
        }
        return fluidCountDirect(read(disk), fluid);
    }

    static long fluidCountDirect(@Nullable DiskStore.Disk d, FluidStack fluid) {
        if (d == null || d.fluids.isEmpty()) {
            return 0L;
        }
        int idx = d.findFluidIndex(fluid);
        return idx >= 0 ? d.fluids.get(idx).getAmount() : 0L;
    }

    public static boolean containsFluid(ItemStack disk, FluidStack fluid) {
        if (!isFluidDisk(disk) || fluid.isEmpty()) {
            return false;
        }
        return containsFluidDirect(read(disk), fluid);
    }

    static boolean containsFluidDirect(@Nullable DiskStore.Disk d, FluidStack fluid) {
        return d != null && !d.fluids.isEmpty() && d.findFluidIndex(fluid) >= 0;
    }

    public static int insertFluid(ItemStack disk, FluidStack fluid, boolean simulate) {
        if (!isFluidDisk(disk) || fluid.isEmpty()) {
            return 0;
        }
        DiskStore st = store();
        if (st == null) {
            return 0;
        }
        return insertFluidDirect(st, disk, read(st, disk), capacity(disk), fluid, fluid.getAmount(), simulate);
    }

    static int insertFluidDirect(@Nullable DiskStore st, ItemStack disk, @Nullable DiskStore.Disk d, int cap,
                                 FluidStack fluid, int amount, boolean simulate) {
        if (st == null || amount <= 0 || !isFluidDisk(disk) || fluid.isEmpty() || (d != null && d.hasUnknown())) {
            return 0;
        }
        DiskPartitionData part = partition(disk);
        boolean hasPartition = part != null && !part.isEmpty();
        if (hasPartition && !allowsFluidWithPartition(part, fluid)) {
            return 0;
        }
        long stored = d == null ? 0 : d.storedFluids;
        long availCap;
        if (hasPartition && part.equal() && !part.blacklist()) {
            int matchingSlots = part.matchingFluidSlotCount(fluid);
            if (matchingSlots <= 0) {
                return 0;
            }
            long slotQuota = equalSlotQuota(cap, part.filterCount(), matchingSlots);
            long slotStored = fluidCountDirect(d, fluid);
            availCap = Math.min(Math.max(0L, cap - stored), Math.max(0L, slotQuota - slotStored));
        } else {
            availCap = Math.max(0L, cap - stored);
        }
        int n = (int) Math.min(availCap, amount);
        if (n <= 0 || simulate) {
            return Math.max(n, 0);
        }
        if (d == null) {
            d = st.getOrCreate(ensureId(disk));
        }
        int idx = d.findFluidIndex(fluid);
        if (idx >= 0) {
            FluidStack f = d.fluids.get(idx);
            d.fluids.set(idx, f.copyWithAmount(f.getAmount() + n));
            d.fluidEpoch++;
            if (d.fluidIndex != null && d.fluidIndexEpoch == d.fluidEpoch - 1) {
                d.fluidIndexEpoch = d.fluidEpoch;
            }
        } else {
            int newIdx = d.fluids.size();
            d.fluids.add(fluid.copyWithAmount(n));
            d.fluidEpoch++;
            if (d.fluidIndex != null && d.fluidIndexEpoch == d.fluidEpoch - 1) {
                d.fluidIndex.put(net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid), newIdx);
                d.fluidIndexEpoch = d.fluidEpoch;
            }
        }
        d.storedFluids += n;
        markStored(disk, d, d.storedFluids);
        st.setDirty();
        fluidMutationEpoch++;
        return n;
    }

    public static int extractFluid(ItemStack disk, FluidStack template, int max, boolean simulate) {
        if (!isFluidDisk(disk) || template.isEmpty() || max <= 0) {
            return 0;
        }
        DiskStore st = store();
        if (st == null) {
            return 0;
        }
        return extractFluidDirect(st, disk, read(st, disk), template, max, simulate);
    }

    static int extractFluidDirect(@Nullable DiskStore st, ItemStack disk, @Nullable DiskStore.Disk d,
                                  FluidStack template, int max, boolean simulate) {
        if (st == null || d == null || max <= 0 || d.fluids.isEmpty()) {
            return 0;
        }
        int i = d.findFluidIndex(template);
        if (i < 0) {
            return 0;
        }
        FluidStack f = d.fluids.get(i);
        int take = Math.min(max, f.getAmount());
        if (!simulate) {
            if (take >= f.getAmount()) {
                d.fluids.remove(i);
                d.invalidateFluidIndex();
                d.fluidEpoch++;
            } else {
                d.fluids.set(i, f.copyWithAmount(f.getAmount() - take));
                d.fluidEpoch++;
                if (d.fluidIndex != null && d.fluidIndexEpoch == d.fluidEpoch - 1) {
                    d.fluidIndexEpoch = d.fluidEpoch;
                }
            }
            d.storedFluids = Math.max(0, d.storedFluids - take);
            markStored(disk, d, d.storedFluids);
            st.setDirty();
            fluidMutationEpoch++;
        }
        return take;
    }
}
