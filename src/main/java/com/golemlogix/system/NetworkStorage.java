package com.golemlogix.system;

import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.blockentity.PeriscopeBlockEntity;
import com.golemlogix.blocks.CryoMixerBlock;
import com.golemlogix.blocks.DistillationTowerBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.golemlogix.items.FluidGhostItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Item, fluid, Cryo-Source, and Source storage operations over a {@link GolemNetwork}'s drive bays, periscopes, and Source suppliers.
 */
final class NetworkStorage {
    private static final int FLUID_MAP_THRESHOLD = 16;

    /** One mounted, non-duplicate disk in a drive cabinet, with its resolved server-side backing data. */
    private static final class DiskEntry {
        final CopperDriveBayBlockEntity bay;
        final ItemStack disk;
        final int capacity;
        final int orderIndex;
        final boolean whitelist;
        final boolean blacklist;
        int tierIndexHigh;
        @Nullable
        final DiskStore.Disk data;

        DiskEntry(CopperDriveBayBlockEntity bay, ItemStack disk, int capacity, int orderIndex,
                  boolean whitelist, boolean blacklist, @Nullable DiskStore.Disk data) {
            this.bay = bay;
            this.disk = disk;
            this.capacity = capacity;
            this.orderIndex = orderIndex;
            this.whitelist = whitelist;
            this.blacklist = blacklist;
            this.data = data;
        }
    }

    /** Storages (cabinets and periscopes) sharing one priority; equal ones go in network walk order. */
    private static final class Tier {
        final int priority;
        final int indexHigh;
        final List<DiskEntry> itemDisks;
        final List<DiskEntry> fluidDisks;
        final List<GolemNetwork.External> exts;
        final boolean hasWhitelistItemDisks;
        final boolean hasWhitelistFluidDisks;

        Tier(int priority, int indexHigh, List<DiskEntry> itemDisks, List<DiskEntry> fluidDisks, List<GolemNetwork.External> exts) {
            this.priority = priority;
            this.indexHigh = indexHigh;
            this.itemDisks = itemDisks;
            this.fluidDisks = fluidDisks;
            this.exts = exts;
            this.hasWhitelistItemDisks = anyWhitelist(itemDisks);
            this.hasWhitelistFluidDisks = anyWhitelist(fluidDisks);
        }

        private static boolean anyWhitelist(List<DiskEntry> disks) {
            for (int i = 0, n = disks.size(); i < n; i++) {
                if (disks.get(i).whitelist) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Per-network cached snapshot of mounted disks, priority tiers, capacities, an inverted item-location index,
     * and an incrementally maintained {@code Item -> List<ItemKey>} secondary index for O(variants) / O(|tag|) fuzzy queries.
     * Validated in O(1) via {@link DiskStorage#diskAllocEpoch()}, {@link CopperDriveBayBlockEntity#bayMutationEpoch()},
     * and {@link PeriscopeBlockEntity#extMutationEpoch()}.
     */
    static final class DiskIndex {
        @Nullable
        final DiskStore store;
        long diskAllocEpoch;
        long bayMutationEpoch;
        long extMutationEpoch;
        final long partitionMutationEpoch;
        final long localBayEpochSum;
        final long localExtEpochSum;
        final boolean hasUnallocatedDisk;

        final List<DiskEntry> itemDisks;
        final List<DiskEntry> fluidDisks;
        final List<Tier> tiersHigh;
        final List<Tier> tiersLow;
        final long itemCapacity;
        final long fluidCapacity;
        final boolean hasPartitionedItemDisks;
        final boolean hasPartitionedFluidDisks;

        /** Lazily built ItemKey -> DiskEntry (single disk) or List<DiskEntry> (sorted by tierIndexHigh ASC, orderIndex ASC). */
        @Nullable
        Map<ItemKey, Object> itemLocations;
        /** Secondary Item -> distinct ItemKeys currently present in itemLocations (incrementally maintained). */
        @Nullable
        Map<Item, List<ItemKey>> itemsByItem;
        long itemLocationsEpoch = -1;

        long cachedDiskItemEpochSum;
        long lastGlobalItemMutationEpoch = -1;

        long cachedItemsStored;
        long cachedItemsStoredEpoch = -1;
        long cachedFluidsStored;
        long cachedFluidsStoredEpoch = -1;

        DiskIndex(@Nullable DiskStore store, long diskAllocEpoch, long bayMutationEpoch, long extMutationEpoch,
                  long partitionMutationEpoch,
                  long localBayEpochSum, long localExtEpochSum, boolean hasUnallocatedDisk,
                  List<DiskEntry> itemDisks, List<DiskEntry> fluidDisks,
                  List<Tier> tiersHigh, List<Tier> tiersLow,
                  long itemCapacity, long fluidCapacity,
                  boolean hasPartitionedItemDisks, boolean hasPartitionedFluidDisks) {
            this.store = store;
            this.diskAllocEpoch = diskAllocEpoch;
            this.bayMutationEpoch = bayMutationEpoch;
            this.extMutationEpoch = extMutationEpoch;
            this.partitionMutationEpoch = partitionMutationEpoch;
            this.localBayEpochSum = localBayEpochSum;
            this.localExtEpochSum = localExtEpochSum;
            this.hasUnallocatedDisk = hasUnallocatedDisk;
            this.itemDisks = itemDisks;
            this.fluidDisks = fluidDisks;
            this.tiersHigh = tiersHigh;
            this.tiersLow = tiersLow;
            this.itemCapacity = itemCapacity;
            this.fluidCapacity = fluidCapacity;
            this.hasPartitionedItemDisks = hasPartitionedItemDisks;
            this.hasPartitionedFluidDisks = hasPartitionedFluidDisks;
        }

        boolean isValid(GolemNetwork net, @Nullable DiskStore st) {
            if (store != st || partitionMutationEpoch != DiskStorage.partitionMutationEpoch()) {
                return false;
            }
            long gAlloc = DiskStorage.diskAllocEpoch();
            long gBay = CopperDriveBayBlockEntity.bayMutationEpoch();
            long gExt = PeriscopeBlockEntity.extMutationEpoch();
            if (gAlloc == diskAllocEpoch && gBay == bayMutationEpoch && gExt == extMutationEpoch) {
                return true;
            }
            // Fast isolation check: ignore mutations that happened in other independent networks
            if (gAlloc != diskAllocEpoch) {
                if (hasUnallocatedDisk) {
                    return false;
                }
                diskAllocEpoch = gAlloc;
            }
            if (gBay != bayMutationEpoch) {
                if (sumBayEpochs(net.bays) != localBayEpochSum) {
                    return false;
                }
                bayMutationEpoch = gBay;
            }
            if (gExt != extMutationEpoch) {
                if (sumExtEpochs(net.externals) != localExtEpochSum) {
                    return false;
                }
                extMutationEpoch = gExt;
            }
            return true;
        }

        static long sumBayEpochs(List<CopperDriveBayBlockEntity> bays) {
            long sum = 0;
            for (int i = 0, n = bays.size(); i < n; i++) {
                CopperDriveBayBlockEntity bay = bays.get(i);
                sum = sum * 31L + (bay.localMutationEpoch() << 1) + (bay.isRemoved() ? 1L : 0L);
            }
            return sum;
        }

        static long sumExtEpochs(List<GolemNetwork.External> exts) {
            long sum = 0;
            for (int i = 0, n = exts.size(); i < n; i++) {
                GolemNetwork.External ex = exts.get(i);
                long e = ex.owner() != null ? ex.owner().localMutationEpoch() : 0L;
                sum = sum * 31L + (e << 1) + (isRemoved(ex) ? 1L : 0L);
            }
            return sum;
        }

        long diskItemEpochSum() {
            long global = DiskStorage.itemMutationEpoch();
            if (lastGlobalItemMutationEpoch == global) {
                return cachedDiskItemEpochSum;
            }
            long sum = 0;
            for (int i = 0, n = itemDisks.size(); i < n; i++) {
                DiskEntry d = itemDisks.get(i);
                if (d.data != null) {
                    sum += d.data.itemEpoch;
                }
            }
            cachedDiskItemEpochSum = sum;
            lastGlobalItemMutationEpoch = global;
            return sum;
        }

        /** O(1) epoch sum advance when this network itself just mutated one mounted disk. */
        long advanceEpochSum(long prevGlobal, long prevSum, long delta) {
            long curGlobal = DiskStorage.itemMutationEpoch();
            if (lastGlobalItemMutationEpoch == prevGlobal && curGlobal == prevGlobal + delta) {
                cachedDiskItemEpochSum = prevSum + delta;
                lastGlobalItemMutationEpoch = curGlobal;
                return cachedDiskItemEpochSum;
            }
            return diskItemEpochSum();
        }

        private void ensureItemMaps() {
            long epoch = diskItemEpochSum();
            if (itemLocations == null || itemLocationsEpoch != epoch) {
                int est = 0;
                for (int i = 0, n = itemDisks.size(); i < n; i++) {
                    DiskEntry d = itemDisks.get(i);
                    if (d.data != null) {
                        est += d.data.items.size();
                    }
                }
                Map<ItemKey, Object> map = new HashMap<>(Math.max(16, est * 4 / 3 + 1));
                Map<Item, List<ItemKey>> byItem = new HashMap<>(Math.max(16, est));
                for (Tier tier : tiersHigh) {
                    for (DiskEntry d : tier.itemDisks) {
                        if (d.data == null || d.data.items.isEmpty()) {
                            continue;
                        }
                        for (ItemKey k : d.data.items.keySet()) {
                            if (addLocationUnordered(map, k, d) && !Ingredients.isFluid(k)) {
                                byItem.computeIfAbsent(k.stack().getItem(), it -> new ArrayList<>(1)).add(k);
                            }
                        }
                    }
                }
                itemLocations = map;
                itemsByItem = byItem;
                itemLocationsEpoch = epoch;
            }
        }

        Map<ItemKey, Object> itemLocations() {
            ensureItemMaps();
            return itemLocations;
        }

        Map<Item, List<ItemKey>> itemsByItem() {
            ensureItemMaps();
            return itemsByItem;
        }

        /** Returns true if {@code key} was newly inserted into {@code map}. */
        @SuppressWarnings("unchecked")
        private static boolean addLocationUnordered(Map<ItemKey, Object> map, ItemKey key, DiskEntry d) {
            Object existing = map.get(key);
            if (existing == null) {
                map.put(key, d);
                return true;
            } else if (existing instanceof DiskEntry first) {
                List<DiskEntry> list = new ArrayList<>(2);
                list.add(first);
                list.add(d);
                map.put(key, list);
                return false;
            } else {
                ((List<DiskEntry>) existing).add(d);
                return false;
            }
        }

        /** Inserts d into itemLocations in (tierIndexHigh ASC, orderIndex ASC) order if not already present. */
        @SuppressWarnings("unchecked")
        void recordPresent(ItemKey key, DiskEntry d) {
            if (itemLocations == null) {
                return;
            }
            Object existing = itemLocations.get(key);
            if (existing == null) {
                itemLocations.put(key, d);
                if (itemsByItem != null && !Ingredients.isFluid(key)) {
                    itemsByItem.computeIfAbsent(key.stack().getItem(), it -> new ArrayList<>(1)).add(key);
                }
            } else if (existing instanceof DiskEntry first) {
                if (first == d) {
                    return;
                }
                List<DiskEntry> list = new ArrayList<>(2);
                if (compareHighOrder(first, d) <= 0) {
                    list.add(first);
                    list.add(d);
                } else {
                    list.add(d);
                    list.add(first);
                }
                itemLocations.put(key, list);
            } else {
                List<DiskEntry> list = (List<DiskEntry>) existing;
                int insertAt = list.size();
                for (int i = 0; i < list.size(); i++) {
                    DiskEntry cur = list.get(i);
                    if (cur == d) {
                        return;
                    }
                    if (compareHighOrder(d, cur) < 0) {
                        insertAt = i;
                        break;
                    }
                }
                list.add(insertAt, d);
            }
        }

        @SuppressWarnings("unchecked")
        void recordAbsent(ItemKey key, DiskEntry d) {
            if (itemLocations == null) {
                return;
            }
            Object existing = itemLocations.get(key);
            boolean removedKey = false;
            if (existing == d) {
                itemLocations.remove(key);
                removedKey = true;
            } else if (existing instanceof List<?> raw) {
                List<DiskEntry> list = (List<DiskEntry>) raw;
                list.remove(d);
                if (list.isEmpty()) {
                    itemLocations.remove(key);
                    removedKey = true;
                } else if (list.size() == 1) {
                    itemLocations.put(key, list.get(0));
                }
            }
            if (removedKey && itemsByItem != null && !Ingredients.isFluid(key)) {
                Item item = key.stack().getItem();
                List<ItemKey> vars = itemsByItem.get(item);
                if (vars != null) {
                    int idx = vars.indexOf(key);
                    if (idx >= 0) {
                        int last = vars.size() - 1;
                        if (idx < last) {
                            vars.set(idx, vars.get(last));
                        }
                        vars.remove(last);
                    }
                    if (vars.isEmpty()) {
                        itemsByItem.remove(item);
                    }
                }
            }
        }

        private static int compareHighOrder(DiskEntry a, DiskEntry b) {
            int cmp = Integer.compare(a.tierIndexHigh, b.tierIndexHigh);
            return cmp != 0 ? cmp : Integer.compare(a.orderIndex, b.orderIndex);
        }

        long itemsStored() {
            long epoch = diskItemEpochSum();
            if (cachedItemsStoredEpoch != epoch) {
                long sum = 0;
                for (DiskEntry d : itemDisks) {
                    if (d.data != null) {
                        sum += d.data.storedItems;
                    }
                }
                cachedItemsStored = sum;
                cachedItemsStoredEpoch = epoch;
            }
            return cachedItemsStored;
        }

        long fluidsStored() {
            long epoch = DiskStorage.fluidMutationEpoch();
            if (cachedFluidsStoredEpoch != epoch) {
                long sum = 0;
                for (DiskEntry d : fluidDisks) {
                    if (d.data != null) {
                        sum += d.data.storedFluids;
                    }
                }
                cachedFluidsStored = sum;
                cachedFluidsStoredEpoch = epoch;
            }
            return cachedFluidsStored;
        }
    }

    private NetworkStorage() {
    }

    // ------------------------------------------------------------- disk index

    static DiskIndex currentIndex(GolemNetwork net) {
        return index(net, DiskStorage.store());
    }

    private static DiskIndex index(GolemNetwork net, @Nullable DiskStore st) {
        DiskIndex cached = net.diskIndex;
        if (cached != null && cached.isValid(net, st)) {
            return cached;
        }
        DiskIndex fresh = buildIndex(net, st);
        net.diskIndex = fresh;
        return fresh;
    }

    private static DiskIndex buildIndex(GolemNetwork net, @Nullable DiskStore st) {
        long allocEpoch = DiskStorage.diskAllocEpoch();
        long bayEpoch = CopperDriveBayBlockEntity.bayMutationEpoch();
        long extEpoch = PeriscopeBlockEntity.extMutationEpoch();
        long partEpoch = DiskStorage.partitionMutationEpoch();
        int bayCount = net.bays.size();
        int extCount = net.externals.size();

        List<DiskEntry> itemDisks = new ArrayList<>();
        List<DiskEntry> fluidDisks = new ArrayList<>();
        long itemCap = 0;
        long fluidCap = 0;
        boolean hasPartitionedItems = false;
        boolean hasPartitionedFluids = false;

        // Deduplicate mounted disk UUIDs in network walk order (matching copiedDisks semantics)
        UUID firstItemId = null;
        Set<UUID> seenItemIds = null;
        UUID firstFluidId = null;
        Set<UUID> seenFluidIds = null;

        boolean hasAny = false;
        boolean singlePriority = true;
        boolean hasUnallocatedDisk = false;
        int firstPriority = 0;
        int orderIndex = 0;

        for (int b = 0; b < bayCount; b++) {
            CopperDriveBayBlockEntity bay = net.bays.get(b);
            if (bay.isRemoved()) {
                continue;
            }
            int p = bay.getPriority();
            if (!hasAny) {
                hasAny = true;
                firstPriority = p;
            } else if (p != firstPriority) {
                singlePriority = false;
            }
            NonNullList<ItemStack> disks = bay.getDisks();
            for (int s = 0; s < disks.size(); s++) {
                ItemStack disk = disks.get(s);
                if (disk.isEmpty()) {
                    continue;
                }
                boolean isItem = DiskStorage.isItemDisk(disk);
                boolean isFluid = !isItem && DiskStorage.isFluidDisk(disk);
                if (!isItem && !isFluid) {
                    continue;
                }
                UUID id = DiskStorage.diskId(disk);
                if (id == null) {
                    hasUnallocatedDisk = true;
                }
                if (isItem) {
                    if (id != null) {
                        if (seenItemIds != null) {
                            if (!seenItemIds.add(id)) {
                                continue;
                            }
                        } else if (firstItemId == null) {
                            firstItemId = id;
                        } else if (firstItemId.equals(id)) {
                            continue;
                        } else {
                            seenItemIds = new HashSet<>();
                            seenItemIds.add(firstItemId);
                            seenItemIds.add(id);
                        }
                    }
                    int cap = DiskStorage.capacity(disk);
                    boolean wl = DiskStorage.isWhitelistPartitioned(disk);
                    boolean bl = !wl && DiskStorage.isBlacklistPartitioned(disk);
                    hasPartitionedItems |= (wl || bl);
                    DiskStore.Disk data = st == null || id == null ? null : st.getOrNull(id);
                    if (data == null) {
                        hasUnallocatedDisk = true;
                    }
                    itemDisks.add(new DiskEntry(bay, disk, cap, orderIndex++, wl, bl, data));
                    itemCap += cap;
                } else {
                    if (id != null) {
                        if (seenFluidIds != null) {
                            if (!seenFluidIds.add(id)) {
                                continue;
                            }
                        } else if (firstFluidId == null) {
                            firstFluidId = id;
                        } else if (firstFluidId.equals(id)) {
                            continue;
                        } else {
                            seenFluidIds = new HashSet<>();
                            seenFluidIds.add(firstFluidId);
                            seenFluidIds.add(id);
                        }
                    }
                    int cap = DiskStorage.capacity(disk);
                    boolean wl = DiskStorage.isWhitelistPartitioned(disk);
                    boolean bl = !wl && DiskStorage.isBlacklistPartitioned(disk);
                    hasPartitionedFluids |= (wl || bl);
                    DiskStore.Disk data = st == null || id == null ? null : st.getOrNull(id);
                    if (data == null) {
                        hasUnallocatedDisk = true;
                    }
                    fluidDisks.add(new DiskEntry(bay, disk, cap, orderIndex++, wl, bl, data));
                    fluidCap += cap;
                }
            }
        }

        List<GolemNetwork.External> liveExts = null;
        for (int e = 0; e < extCount; e++) {
            GolemNetwork.External ex = net.externals.get(e);
            if (isRemoved(ex)) {
                continue;
            }
            if (liveExts == null) {
                liveExts = new ArrayList<>(extCount);
            }
            liveExts.add(ex);
            int p = ex.priority();
            if (!hasAny) {
                hasAny = true;
                firstPriority = p;
            } else if (p != firstPriority) {
                singlePriority = false;
            }
        }

        List<Tier> tiersHigh;
        List<Tier> tiersLow;
        if (!hasAny) {
            tiersHigh = List.of();
            tiersLow = List.of();
        } else if (singlePriority) {
            Tier only = new Tier(firstPriority, 0, itemDisks, fluidDisks, liveExts == null ? List.of() : liveExts);
            tiersHigh = List.of(only);
            tiersLow = tiersHigh;
        } else {
            TreeMap<Integer, TempTier> map = new TreeMap<>(Comparator.reverseOrder());
            for (DiskEntry d : itemDisks) {
                map.computeIfAbsent(d.bay.getPriority(), TempTier::new).itemDisks.add(d);
            }
            for (DiskEntry d : fluidDisks) {
                map.computeIfAbsent(d.bay.getPriority(), TempTier::new).fluidDisks.add(d);
            }
            if (liveExts != null) {
                for (GolemNetwork.External ex : liveExts) {
                    map.computeIfAbsent(ex.priority(), TempTier::new).exts.add(ex);
                }
            }
            tiersHigh = new ArrayList<>(map.size());
            int tIdx = 0;
            for (TempTier temp : map.values()) {
                for (DiskEntry d : temp.itemDisks) {
                    d.tierIndexHigh = tIdx;
                }
                for (DiskEntry d : temp.fluidDisks) {
                    d.tierIndexHigh = tIdx;
                }
                tiersHigh.add(new Tier(temp.priority, tIdx, temp.itemDisks, temp.fluidDisks, temp.exts));
                tIdx++;
            }
            tiersLow = new ArrayList<>(tiersHigh.size());
            for (int i = tiersHigh.size() - 1; i >= 0; i--) {
                tiersLow.add(tiersHigh.get(i));
            }
        }

        return new DiskIndex(st, allocEpoch, bayEpoch, extEpoch, partEpoch,
                DiskIndex.sumBayEpochs(net.bays), DiskIndex.sumExtEpochs(net.externals), hasUnallocatedDisk,
                itemDisks, fluidDisks, tiersHigh, tiersLow, itemCap, fluidCap,
                hasPartitionedItems, hasPartitionedFluids);
    }

    private static final class TempTier {
        final int priority;
        final List<DiskEntry> itemDisks = new ArrayList<>();
        final List<DiskEntry> fluidDisks = new ArrayList<>();
        final List<GolemNetwork.External> exts = new ArrayList<>();

        TempTier(int priority) {
            this.priority = priority;
        }
    }

    /** Only the cabinets whose disks really changed are marked (coalesced per tick to avoid redundant chunk/visual work). */
    private static void markBaysChanged(@Nullable Set<CopperDriveBayBlockEntity> touched) {
        if (touched == null) {
            return;
        }
        for (CopperDriveBayBlockEntity bay : touched) {
            bay.markContentsChanged();
        }
    }

    // ------------------------------------------------------------- externals

    /**
     * Tracks already-counted storage slots/tanks on shared targets in O(1) amortized time per slot without collapsing
     * independent sided handlers at identical local indices.
     * <ul>
     *   <li>Same handler reference or same {@link WorldlyContainer} physical slot collapses in O(1) via {@code seenIdentity}
     *       with zero transactions.</li>
     *   <li>Extractable slots on multi-owner shared targets are drained inside a single rolled-back {@link Transaction},
     *       so aliased handlers (in forward, reversed, or arbitrary slot order) read {@code 0} in O(1) and independent
     *       handlers with identical items each drain their own slot in O(1).</li>
     *   <li>Non-extractable or capped-extract slots (e.g. insert-only fluid ports or rate-limited handlers) run
     *       per-handler rolled-back forward and reverse group probes (with binary narrowing on partial/shared overlap)
     *       once per resource so subsequent slots resolve in O(1), falling back to per-slot probing only when both
     *       sides accept neither extraction nor insertion.</li>
     * </ul>
     */
    static final class ResourceSlotSeen<R extends Resource> implements AutoCloseable {
        private static final class HandlerSlot {
            final Object owner;
            final int slot;

            HandlerSlot(Object owner, int slot) {
                this.owner = owner;
                this.slot = slot;
            }

            @Override
            public boolean equals(Object o) {
                return o instanceof HandlerSlot hs && hs.owner == owner && hs.slot == slot;
            }

            @Override
            public int hashCode() {
                return System.identityHashCode(owner) * 31 + slot;
            }
        }

        private static final class ProbeOwnerKey {
            final GlobalPos canon;
            final ResourceHandler<?> handler;
            @Nullable
            final Object physicalOwner;

            ProbeOwnerKey(GlobalPos canon, ResourceHandler<?> handler, @Nullable Object physicalOwner) {
                this.canon = canon;
                this.handler = handler;
                this.physicalOwner = physicalOwner;
            }

            @Override
            public boolean equals(Object o) {
                return o instanceof ProbeOwnerKey k
                        && k.handler == handler
                        && k.physicalOwner == physicalOwner
                        && k.canon.equals(canon);
            }

            @Override
            public int hashCode() {
                int h = canon.hashCode();
                h = 31 * h + System.identityHashCode(handler);
                h = 31 * h + System.identityHashCode(physicalOwner);
                return h;
            }
        }

        private static final class ResourceProbe<R extends Resource> {
            int scannedUpTo;
            @Nullable
            BitSet aliasedSlots;
            @Nullable
            BitSet verifiedCleanSlots;
            @Nullable
            List<SlotSnapshot<R>> unprobed;
        }

        private static final class HandlerProbe<R extends Resource> {
            final Map<R, ResourceProbe<R>> byResource = new HashMap<>(4);
            @Nullable
            Map<R, IntArrayList> slotsByResource;
        }

        private record SlotSnapshot<R extends Resource>(
                ResourceHandler<R> handler, int slot, R resource, int amount, @Nullable Object physicalOwner) {
        }

        private final Set<HandlerSlot> seenIdentity = new HashSet<>();
        @Nullable
        private Transaction drainTx;
        private boolean anyCommittedDrain;
        @Nullable
        private Map<GlobalPos, Map<R, List<SlotSnapshot<R>>>> unextractable;
        @Nullable
        private Map<ProbeOwnerKey, HandlerProbe<R>> probes;

        boolean markNew(GlobalPos canon, ResourceHandler<R> h, int slot, R r, int amt) {
            return markNew(canon, h, slot, r, amt, null, slot, true);
        }

        boolean markNew(GlobalPos canon, ResourceHandler<R> h, int slot, R r, int amt,
                        @Nullable Object physicalOwner, int physicalSlot) {
            return markNew(canon, h, slot, r, amt, physicalOwner, physicalSlot, true);
        }

        boolean markNew(GlobalPos canon, ResourceHandler<R> h, int slot, R r, int amt,
                        @Nullable Object physicalOwner, int physicalSlot, boolean mayAliasOtherHandler) {
            Object idOwner = physicalOwner != null ? physicalOwner : h;
            int idSlot = physicalOwner != null ? physicalSlot : slot;
            if (!seenIdentity.add(new HandlerSlot(idOwner, idSlot))) {
                return false;
            }
            if (!mayAliasOtherHandler) {
                return true;
            }
            if (drainTx != null && h.getAmountAsInt(slot) <= 0) {
                return false;
            }
            if (drainTx == null) {
                drainTx = Transaction.openRoot();
            }
            List<SlotSnapshot<R>> prevs = unextractableCandidates(canon, r);
            ResourceProbe<R> probe = prevs != null ? syncGroupProbe(canon, prevs, h, r, physicalOwner) : null;
            if (probe != null && probe.aliasedSlots != null && probe.aliasedSlots.get(slot)) {
                return false;
            }
            List<SlotSnapshot<R>> unprobed = probe != null ? probe.unprobed : null;
            boolean verifiedClean = probe != null && probe.verifiedCleanSlots != null && probe.verifiedCleanSlots.get(slot);
            try (Transaction sub = Transaction.open(drainTx)) {
                int got = h.extract(slot, r, amt, sub);
                if (got >= amt || (got > 0 && h.getAmountAsInt(slot) == 0)) {
                    if (unprobed != null && !verifiedClean && droppedAnyCandidate(unprobed, h, physicalOwner)) {
                        return false;
                    }
                    sub.commit();
                    anyCommittedDrain = true;
                    return true;
                }
            }
            // Rare path: unextractable (e.g. insert-only fluid port) or capped-extract slot.
            if (unprobed != null && !verifiedClean && isAliasedUnextractable(unprobed, h, slot, r, amt, physicalOwner)) {
                return false;
            }
            recordUnextractable(canon, new SlotSnapshot<>(h, slot, r, amt, physicalOwner));
            return true;
        }

        @Override
        public void close() {
            if (drainTx != null) {
                drainTx.close();
                drainTx = null;
            }
        }

        private ResourceProbe<R> syncGroupProbe(GlobalPos canon, List<SlotSnapshot<R>> prevs,
                                                ResourceHandler<R> h, R r, @Nullable Object physicalOwner) {
            if (probes == null) {
                probes = new HashMap<>(4);
            }
            HandlerProbe<R> hp = probes.computeIfAbsent(
                    new ProbeOwnerKey(canon, h, physicalOwner), k -> new HandlerProbe<>());
            ResourceProbe<R> rp = hp.byResource.computeIfAbsent(r, k -> new ResourceProbe<>());
            int total = prevs.size();
            if (rp.scannedUpTo >= total) {
                return rp;
            }
            List<SlotSnapshot<R>> fresh = null;
            for (int i = rp.scannedUpTo; i < total; i++) {
                SlotSnapshot<R> prev = prevs.get(i);
                if (isCandidate(prev, h, physicalOwner)) {
                    if (fresh == null) {
                        fresh = new ArrayList<>();
                    }
                    fresh.add(prev);
                }
            }
            rp.scannedUpTo = total;
            if (fresh == null) {
                return rp;
            }
            IntArrayList hSlots = slotsForResource(canon, hp, h, r);
            int slotCount = hSlots.size();
            if (slotCount == 0) {
                if (rp.unprobed == null) {
                    rp.unprobed = new ArrayList<>(fresh.size());
                }
                rp.unprobed.addAll(fresh);
                rp.verifiedCleanSlots = null;
                return rp;
            }
            int[] baseline = new int[slotCount];
            for (int i = 0; i < slotCount; i++) {
                baseline[i] = h.getAmountAsInt(hSlots.getInt(i));
            }
            // Probe all extractable candidates together in one rolled-back transaction so h resolves each slot in O(1)
            List<SlotSnapshot<R>> notExtracted = null;
            try (Transaction tx = Transaction.open(drainTx)) {
                boolean anyExtracted = false;
                for (int i = 0, n = fresh.size(); i < n; i++) {
                    SlotSnapshot<R> prev = fresh.get(i);
                    if (probeExtract(prev.handler, prev.slot, r, prev.amount, tx) > 0) {
                        anyExtracted = true;
                    } else if ((!anyExtracted && !anyCommittedDrain)
                            || prev.handler.getAmountAsInt(prev.slot) >= prev.amount) {
                        if (notExtracted == null) {
                            notExtracted = new ArrayList<>();
                        }
                        notExtracted.add(prev);
                    }
                }
                if (anyExtracted) {
                    for (int i = 0; i < slotCount; i++) {
                        int s = hSlots.getInt(i);
                        if (baseline[i] > 0 && h.getAmountAsInt(s) < baseline[i]) {
                            markAliased(rp, s);
                        }
                    }
                }
            }
            if (notExtracted == null) {
                return rp;
            }
            // Probe remaining insertable candidates (e.g. non-full insert-only ports) together in one rolled-back transaction
            List<SlotSnapshot<R>> freshUnprobed = null;
            try (Transaction tx = Transaction.open(drainTx)) {
                boolean anyInserted = false;
                for (int i = 0, n = notExtracted.size(); i < n; i++) {
                    SlotSnapshot<R> prev = notExtracted.get(i);
                    if (probeInsert(prev.handler, prev.slot, r, prev.amount, tx) > 0) {
                        anyInserted = true;
                    } else if (!anyInserted || prev.handler.getAmountAsInt(prev.slot) <= prev.amount) {
                        if (freshUnprobed == null) {
                            freshUnprobed = new ArrayList<>();
                        }
                        freshUnprobed.add(prev);
                    }
                }
                if (anyInserted) {
                    for (int i = 0; i < slotCount; i++) {
                        int s = hSlots.getInt(i);
                        if (baseline[i] > 0 && h.getAmountAsInt(s) > baseline[i]) {
                            markAliased(rp, s);
                        }
                    }
                }
            }
            if (freshUnprobed == null) {
                return rp;
            }
            boolean hadPriorUnprobed = rp.unprobed != null && !rp.unprobed.isEmpty();
            if (rp.unprobed == null) {
                rp.unprobed = new ArrayList<>(freshUnprobed.size());
            }
            rp.unprobed.addAll(freshUnprobed);
            reverseGroupProbe(h, r, hSlots, baseline, freshUnprobed, rp, hadPriorUnprobed);
            return rp;
        }

        private void reverseGroupProbe(ResourceHandler<R> h, R r, IntArrayList hSlots, int[] baseline,
                                       List<SlotSnapshot<R>> freshUnprobed, ResourceProbe<R> rp,
                                       boolean hadPriorUnprobed) {
            int slotCount = hSlots.size();
            IntArrayList extractableIdx = null;
            IntArrayList nonExtractableIdx = null;
            List<SlotSnapshot<R>> droppedPrevs = null;
            // Reverse extract group probe: mutate h's extractable slots together, then scan freshUnprobed once
            try (Transaction tx = Transaction.open(drainTx)) {
                for (int i = 0; i < slotCount; i++) {
                    int s = hSlots.getInt(i);
                    int amt = baseline[i];
                    if (amt <= 0 || (rp.aliasedSlots != null && rp.aliasedSlots.get(s))) {
                        continue;
                    }
                    if (probeExtract(h, s, r, amt, tx) > 0) {
                        if (extractableIdx == null) {
                            extractableIdx = new IntArrayList();
                        }
                        extractableIdx.add(i);
                    } else {
                        if (nonExtractableIdx == null) {
                            nonExtractableIdx = new IntArrayList();
                        }
                        nonExtractableIdx.add(i);
                    }
                }
                if (extractableIdx != null) {
                    droppedPrevs = collectChangedPrevs(freshUnprobed, true);
                }
            }
            BitSet batchClean = null;
            if (extractableIdx != null) {
                if (droppedPrevs != null) {
                    resolveAliasedByBisect(h, r, hSlots, baseline, extractableIdx, 0, extractableIdx.size(),
                            droppedPrevs, rp, true);
                }
                batchClean = markUnaliasedClean(hSlots, extractableIdx, rp, batchClean);
            }
            // Symmetric reverse insert group probe for non-extractable slots of h
            if (nonExtractableIdx != null) {
                IntArrayList insertableIdx = null;
                List<SlotSnapshot<R>> raisedPrevs = null;
                try (Transaction tx = Transaction.open(drainTx)) {
                    for (int k = 0, n = nonExtractableIdx.size(); k < n; k++) {
                        int i = nonExtractableIdx.getInt(k);
                        int s = hSlots.getInt(i);
                        int amt = baseline[i];
                        if (probeInsert(h, s, r, amt, tx) > 0) {
                            if (insertableIdx == null) {
                                insertableIdx = new IntArrayList();
                            }
                            insertableIdx.add(i);
                        }
                    }
                    if (insertableIdx != null) {
                        raisedPrevs = collectChangedPrevs(freshUnprobed, false);
                    }
                }
                if (insertableIdx != null) {
                    if (raisedPrevs != null) {
                        resolveAliasedByBisect(h, r, hSlots, baseline, insertableIdx, 0, insertableIdx.size(),
                                raisedPrevs, rp, false);
                    }
                    batchClean = markUnaliasedClean(hSlots, insertableIdx, rp, batchClean);
                }
            }
            if (!hadPriorUnprobed) {
                rp.verifiedCleanSlots = batchClean;
            } else if (rp.verifiedCleanSlots != null) {
                if (batchClean == null) {
                    rp.verifiedCleanSlots = null;
                } else {
                    rp.verifiedCleanSlots.and(batchClean);
                }
            }
        }

        private void resolveAliasedByBisect(ResourceHandler<R> h, R r, IntArrayList hSlots, int[] baseline,
                                            IntArrayList idx, int from, int to, List<SlotSnapshot<R>> activePrevs,
                                            ResourceProbe<R> rp, boolean extract) {
            int len = to - from;
            if (len <= 0 || activePrevs.isEmpty()) {
                return;
            }
            if (len == 1) {
                markAliased(rp, hSlots.getInt(idx.getInt(from)));
                return;
            }
            int mid = from + (len >>> 1);
            List<SlotSnapshot<R>> leftHit = null;
            List<SlotSnapshot<R>> leftMiss = null;
            try (Transaction tx = Transaction.open(drainTx)) {
                for (int k = from; k < mid; k++) {
                    int i = idx.getInt(k);
                    probeSlot(h, hSlots.getInt(i), r, baseline[i], tx, extract);
                }
                for (int j = 0, n = activePrevs.size(); j < n; j++) {
                    SlotSnapshot<R> prev = activePrevs.get(j);
                    if (prevChanged(prev, extract)) {
                        if (leftHit == null) {
                            leftHit = new ArrayList<>();
                        }
                        leftHit.add(prev);
                    } else {
                        if (leftMiss == null) {
                            leftMiss = new ArrayList<>();
                        }
                        leftMiss.add(prev);
                    }
                }
            }
            if (leftHit == null) {
                resolveAliasedByBisect(h, r, hSlots, baseline, idx, mid, to, activePrevs, rp, extract);
                return;
            }
            resolveAliasedByBisect(h, r, hSlots, baseline, idx, from, mid, leftHit, rp, extract);
            if (to - mid == 1 && leftMiss != null) {
                markAliased(rp, hSlots.getInt(idx.getInt(mid)));
                return;
            }
            List<SlotSnapshot<R>> rightHit = leftMiss;
            try (Transaction tx = Transaction.open(drainTx)) {
                for (int k = mid; k < to; k++) {
                    int i = idx.getInt(k);
                    probeSlot(h, hSlots.getInt(i), r, baseline[i], tx, extract);
                }
                for (int j = 0, n = leftHit.size(); j < n; j++) {
                    SlotSnapshot<R> prev = leftHit.get(j);
                    if (prevChanged(prev, extract)) {
                        if (rightHit == null) {
                            rightHit = new ArrayList<>();
                        }
                        rightHit.add(prev);
                    }
                }
            }
            if (rightHit != null) {
                resolveAliasedByBisect(h, r, hSlots, baseline, idx, mid, to, rightHit, rp, extract);
            }
        }

        private void probeSlot(ResourceHandler<R> h, int slot, R r, int amt, Transaction tx, boolean extract) {
            if (extract) {
                probeExtract(h, slot, r, amt, tx);
            } else {
                probeInsert(h, slot, r, amt, tx);
            }
        }

        private static <R extends Resource> boolean prevChanged(SlotSnapshot<R> prev, boolean extract) {
            int now = prev.handler.getAmountAsInt(prev.slot);
            return extract ? now < prev.amount : now > prev.amount;
        }

        @Nullable
        private static <R extends Resource> List<SlotSnapshot<R>> collectChangedPrevs(
                List<SlotSnapshot<R>> prevs, boolean extract) {
            List<SlotSnapshot<R>> changed = null;
            for (int j = 0, n = prevs.size(); j < n; j++) {
                SlotSnapshot<R> prev = prevs.get(j);
                if (prevChanged(prev, extract)) {
                    if (changed == null) {
                        changed = new ArrayList<>();
                    }
                    changed.add(prev);
                }
            }
            return changed;
        }

        @Nullable
        private static <R extends Resource> BitSet markUnaliasedClean(
                IntArrayList hSlots, IntArrayList probedIdx, ResourceProbe<R> rp, @Nullable BitSet batchClean) {
            for (int k = 0, n = probedIdx.size(); k < n; k++) {
                int s = hSlots.getInt(probedIdx.getInt(k));
                if (rp.aliasedSlots == null || !rp.aliasedSlots.get(s)) {
                    if (batchClean == null) {
                        batchClean = new BitSet();
                    }
                    batchClean.set(s);
                }
            }
            return batchClean;
        }

        private IntArrayList slotsForResource(GlobalPos canon, HandlerProbe<R> hp, ResourceHandler<R> h, R r) {
            if (hp.slotsByResource == null) {
                Map<R, List<SlotSnapshot<R>>> byRes = unextractable != null ? unextractable.get(canon) : null;
                hp.slotsByResource = new HashMap<>(byRes != null ? byRes.size() * 2 : 4);
                if (byRes != null) {
                    for (R key : byRes.keySet()) {
                        hp.slotsByResource.put(key, new IntArrayList());
                    }
                }
                for (int s = 0, size = h.size(); s < size; s++) {
                    if (h.getAmountAsInt(s) <= 0) {
                        continue;
                    }
                    IntArrayList list = hp.slotsByResource.get(h.getResource(s));
                    if (list != null) {
                        list.add(s);
                    }
                }
            }
            IntArrayList slots = hp.slotsByResource.get(r);
            if (slots == null) {
                slots = new IntArrayList();
                for (int s = 0, size = h.size(); s < size; s++) {
                    if (h.getAmountAsInt(s) > 0 && h.getResource(s).equals(r)) {
                        slots.add(s);
                    }
                }
                hp.slotsByResource.put(r, slots);
            }
            return slots;
        }

        private static <R extends Resource> void markAliased(ResourceProbe<R> rp, int slot) {
            if (rp.aliasedSlots == null) {
                rp.aliasedSlots = new BitSet();
            }
            rp.aliasedSlots.set(slot);
        }

        @Nullable
        private List<SlotSnapshot<R>> unextractableCandidates(GlobalPos canon, R r) {
            if (unextractable == null) {
                return null;
            }
            Map<R, List<SlotSnapshot<R>>> byRes = unextractable.get(canon);
            return byRes != null ? byRes.get(r) : null;
        }

        private void recordUnextractable(GlobalPos canon, SlotSnapshot<R> snap) {
            if (unextractable == null) {
                unextractable = new HashMap<>();
            }
            unextractable.computeIfAbsent(canon, k -> new HashMap<>())
                    .computeIfAbsent(snap.resource, k -> new ArrayList<>(2))
                    .add(snap);
        }

        private static <R extends Resource> boolean isCandidate(
                SlotSnapshot<R> prev, ResourceHandler<R> h, @Nullable Object physicalOwner) {
            return prev.handler != h
                    && (physicalOwner == null || prev.physicalOwner != physicalOwner);
        }

        private static <R extends Resource> boolean droppedAnyCandidate(
                List<SlotSnapshot<R>> prevs, ResourceHandler<R> h, @Nullable Object physicalOwner) {
            for (int i = 0, n = prevs.size(); i < n; i++) {
                SlotSnapshot<R> prev = prevs.get(i);
                if (isCandidate(prev, h, physicalOwner) && prev.handler.getAmountAsInt(prev.slot) < prev.amount) {
                    return true;
                }
            }
            return false;
        }

        private boolean isAliasedUnextractable(List<SlotSnapshot<R>> prevs, ResourceHandler<R> h, int slot, R r,
                                               int amt, @Nullable Object physicalOwner) {
            int n = prevs.size();
            boolean hasCandidate = false;
            for (int i = 0; i < n; i++) {
                if (isCandidate(prevs.get(i), h, physicalOwner)) {
                    hasCandidate = true;
                    break;
                }
            }
            if (!hasCandidate) {
                return false;
            }
            try (Transaction tx = Transaction.open(drainTx)) {
                // Probe 1: extract probe for capped-extract handlers (got > 0 but < amt)
                if (probeExtract(h, slot, r, amt, tx) > 0) {
                    return droppedAnyCandidate(prevs, h, physicalOwner);
                }
                // Probe 2: insert fallback when extract is forbidden (e.g. insert-only wrappers)
                if (probeInsert(h, slot, r, amt, tx) > 0) {
                    for (int i = 0; i < n; i++) {
                        SlotSnapshot<R> prev = prevs.get(i);
                        if (isCandidate(prev, h, physicalOwner)
                                && prev.handler.getAmountAsInt(prev.slot) > prev.amount) {
                            return true;
                        }
                    }
                    return false;
                }
                // Probe 3: (h, slot) is neither extractable nor insertable; probe each candidate prev instead
                for (int i = 0; i < n; i++) {
                    SlotSnapshot<R> prev = prevs.get(i);
                    if (!isCandidate(prev, h, physicalOwner)) {
                        continue;
                    }
                    try (Transaction sub = Transaction.open(tx)) {
                        if (probeExtract(prev.handler, prev.slot, r, prev.amount, sub) > 0) {
                            if (h.getAmountAsInt(slot) < amt) {
                                return true;
                            }
                            continue;
                        }
                        if (probeInsert(prev.handler, prev.slot, r, prev.amount, sub) > 0) {
                            if (h.getAmountAsInt(slot) > amt) {
                                return true;
                            }
                            continue;
                        }
                    }
                    // shortcut: two 100%-full un-extractable handlers at identical slot & amount cannot be distinguished transactionally
                    if (prev.slot == slot && prev.amount == amt) {
                        return true;
                    }
                }
            }
            return false;
        }

        private int probeExtract(ResourceHandler<R> h, int slot, R r, int amt, Transaction tx) {
            int got = h.extract(slot, r, 1, tx);
            if (got == 0 && amt > 1) {
                got = h.extract(slot, r, amt, tx);
            }
            return got;
        }

        private int probeInsert(ResourceHandler<R> h, int slot, R r, int amt, Transaction tx) {
            int put = h.insert(slot, r, 1, tx);
            if (put == 0) {
                int room = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, h.getCapacityAsLong(slot, r) - amt));
                if (room > 1) {
                    put = h.insert(slot, r, room, tx);
                }
            }
            return put;
        }
    }

    /**
     * Canonical storage position for a periscope target: multi-block machines (Cryo-Mixer, Cryo-Distillation Tower,
     * Mana Saturator) map to their controller/base; both halves of a vanilla double chest map to the lexicographically
     * smaller half; all other blocks map to their own position.
     */
    static BlockPos canonicalTargetPos(Level level, BlockPos target) {
        if (!level.isLoaded(target)) {
            return target;
        }
        BlockState state = level.getBlockState(target);
        Block block = state.getBlock();
        if (block instanceof CryoMixerBlock) {
            return CryoMixerBlock.baseOf(target, state).immutable();
        }
        if (block instanceof DistillationTowerBlock) {
            return DistillationTowerBlock.baseOf(target, state).immutable();
        }
        if (block instanceof SaturatorPartBlock) {
            return SaturatorPartBlock.controllerOf(target, state).immutable();
        }
        BlockPos dc = doubleChestCanonicalPos(level, target, state);
        return dc != null ? dc : target;
    }

    @Nullable
    private static BlockPos doubleChestCanonicalPos(Level level, BlockPos target) {
        if (!level.isLoaded(target)) {
            return null;
        }
        return doubleChestCanonicalPos(level, target, level.getBlockState(target));
    }

    @Nullable
    private static BlockPos doubleChestCanonicalPos(Level level, BlockPos target, BlockState state) {
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)) {
            ChestType type = state.getValue(ChestBlock.TYPE);
            if (type != ChestType.SINGLE) {
                BlockPos other = target.relative(ChestBlock.getConnectedDirection(state));
                if (level.isLoaded(other)) {
                    BlockState otherState = level.getBlockState(other);
                    if (otherState.getBlock() == state.getBlock()
                            && otherState.hasProperty(ChestBlock.TYPE)
                            && otherState.getValue(ChestBlock.TYPE) == type.getOpposite()
                            && otherState.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING)) {
                        return (other.compareTo(target) < 0 ? other : target).immutable();
                    }
                }
            }
        }
        return null;
    }

    static GlobalPos canonicalTarget(Level level, BlockPos target) {
        GlobalPos occ = OccultismCompat.canonicalStorageTarget(level, target);
        if (occ != null) {
            return occ;
        }
        return GlobalPos.of(level.dimension(), canonicalTargetPos(level, target).immutable());
    }

    /**
     * Returns the set of canonical targets referenced by 2+ periscopes, or {@code null} when every periscope points to
     * a distinct storage (avoiding per-slot dedup allocations on single-path storages).
     */
    @Nullable
    private static Set<GlobalPos> sharedTargetSet(List<GolemNetwork.External> externals) {
        int n = externals.size();
        if (n <= 1) {
            return null;
        }
        if (n == 2) {
            GolemNetwork.External a = externals.get(0);
            GolemNetwork.External b = externals.get(1);
            GlobalPos ca = canonicalTarget(a.level(), a.target());
            GlobalPos cb = canonicalTarget(b.level(), b.target());
            return ca.equals(cb) ? Set.of(ca) : null;
        }
        Set<GlobalPos> seen = new HashSet<>(n * 2);
        Set<GlobalPos> dups = null;
        for (int i = 0; i < n; i++) {
            GolemNetwork.External ex = externals.get(i);
            GlobalPos c = canonicalTarget(ex.level(), ex.target());
            if (!seen.add(c)) {
                if (dups == null) {
                    dups = new HashSet<>();
                }
                dups.add(c);
            }
        }
        return dups;
    }

    @Nullable
    private static GlobalPos sharedCanonical(@Nullable Set<GlobalPos> shared, GolemNetwork.External ex) {
        if (shared == null) {
            return null;
        }
        GlobalPos c = canonicalTarget(ex.level(), ex.target());
        return shared.contains(c) ? c : null;
    }

    private record WorldlyView(WorldlyContainer container, int[] slots) {
    }

    @Nullable
    private static WorldlyView worldlyView(GolemNetwork.External ex, ResourceHandler<ItemResource> h) {
        if (h instanceof WorldlyContainerWrapper
                && ex.level().isLoaded(ex.target())
                && ex.level().getBlockEntity(ex.target()) instanceof WorldlyContainer wc) {
            int[] slots = wc.getSlotsForFace(ex.face());
            if (slots.length == h.size()) {
                return new WorldlyView(wc, slots);
            }
        }
        return null;
    }

    private static boolean skips(GolemNetwork net, GolemNetwork.External ex, @Nullable BlockPos skipTarget) {
        if (skipTarget == null || ex.level() != net.level) {
            return false;
        }
        if (ex.target().equals(skipTarget)) {
            return true;
        }
        // Max Manhattan span across any Golem Logix capability multiblock (3x3x3 Mana Saturator = 6)
        if (ex.target().distManhattan(skipTarget) > 6) {
            return false;
        }
        return canonicalTargetPos(ex.level(), ex.target()).equals(canonicalTargetPos(net.level, skipTarget));
    }

    private static boolean mayInsert(GolemNetwork.External ex, ItemStack s) {
        return ex.owner() == null || ex.owner().mayInsert(s);
    }

    private static boolean mayExtract(GolemNetwork.External ex, ItemStack s) {
        return ex.owner() == null || ex.owner().mayExtract(s);
    }

    private static boolean mayInsert(GolemNetwork.External ex, FluidStack f) {
        return ex.owner() == null || ex.owner().mayInsert(f);
    }

    private static boolean mayExtract(GolemNetwork.External ex, FluidStack f) {
        return ex.owner() == null || ex.owner().mayExtract(f);
    }

    private static boolean isRemoved(GolemNetwork.External ex) {
        return ex.owner() != null && ex.owner().isRemoved();
    }

    /**
     * Item handler of the container behind a periscope. Tries the face the periscope is pressed against, then null,
     * then the remaining faces: many tanks and chests expose capabilities only on certain sides.
     */
    @Nullable
    private static ResourceHandler<ItemResource> itemHandler(GolemNetwork.External ex) {
        Level lvl = ex.level();
        if (isRemoved(ex) || !lvl.isLoaded(ex.target())) {
            return null;
        }
        if (ex.owner() != null && lvl instanceof ServerLevel sl) {
            return ex.owner().targetCaps(sl, ex.target(), ex.face()).itemsAnySide();
        }
        return anySideCapability(lvl, ex.target(), ex.face(), Capabilities.Item.BLOCK);
    }

    @Nullable
    private static ResourceHandler<FluidResource> fluidHandler(GolemNetwork.External ex) {
        Level lvl = ex.level();
        if (isRemoved(ex) || !lvl.isLoaded(ex.target())) {
            return null;
        }
        if (ex.owner() != null && lvl instanceof ServerLevel sl) {
            return ex.owner().targetCaps(sl, ex.target(), ex.face()).fluidsAnySide();
        }
        return anySideCapability(lvl, ex.target(), ex.face(), Capabilities.Fluid.BLOCK);
    }

    @Nullable
    private static <R extends Resource> ResourceHandler<R> anySideCapability(
            Level lvl, BlockPos target, Direction preferred, BlockCapability<ResourceHandler<R>, Direction> cap) {
        ResourceHandler<R> h = lvl.getCapability(cap, target, preferred);
        if (h != null) {
            return h;
        }
        h = lvl.getCapability(cap, target, null);
        if (h != null) {
            return h;
        }
        for (Direction d : GolemNetwork.DIRECTIONS) {
            if (d == preferred) {
                continue;
            }
            h = lvl.getCapability(cap, target, d);
            if (h != null) {
                return h;
            }
        }
        return null;
    }

    /**
     * Among shared canonical targets, returns those with 2+ distinct owners (distinct handlers or non-matching
     * {@link WorldlyContainer}s). Single-owner shared targets collapse in O(1) via identity without any transaction.
     */
    @Nullable
    private static Set<GlobalPos> multiOwnerTargets(List<GolemNetwork.External> externals,
                                                    Set<GlobalPos> shared, boolean fluid) {
        Map<GlobalPos, Object> firstOwner = null;
        Set<GlobalPos> multi = null;
        for (int i = 0, n = externals.size(); i < n; i++) {
            GolemNetwork.External ex = externals.get(i);
            GlobalPos canon = sharedCanonical(shared, ex);
            if (canon == null) {
                continue;
            }
            Object owner;
            if (fluid) {
                ResourceHandler<FluidResource> h = fluidHandler(ex);
                if (h == null) {
                    continue;
                }
                owner = h;
            } else {
                ResourceHandler<ItemResource> h = itemHandler(ex);
                if (h == null) {
                    continue;
                }
                WorldlyView w = worldlyView(ex, h);
                owner = w != null ? w.container() : h;
            }
            if (firstOwner == null) {
                firstOwner = HashMap.newHashMap(shared.size());
            }
            Object prev = firstOwner.putIfAbsent(canon, owner);
            if (prev != null && prev != owner) {
                if (multi == null) {
                    multi = new HashSet<>();
                }
                multi.add(canon);
            }
        }
        return multi;
    }

    // --------------------------------------------------------- indexed fuzzy

    private static Map<Item, List<ItemKey>> activeByItem(GolemNetwork net) {
        if (net.externals.isEmpty()) {
            return index(net, DiskStorage.store()).itemsByItem();
        }
        return net.sharedListByItem();
    }

    static List<ItemKey> itemVariants(GolemNetwork net, Item item) {
        List<ItemKey> vars = activeByItem(net).get(item);
        return vars == null ? List.of() : vars;
    }

    static List<ItemKey> fuzzyCandidates(GolemNetwork net, ItemStack ghost) {
        if (ghost.isEmpty() || FluidGhostItem.is(ghost)) {
            return List.of();
        }
        Map<Item, List<ItemKey>> byItem = activeByItem(net);
        ItemStack plain = Fuzzy.plain(ghost);
        ItemKey exact = ItemKey.of(plain);
        List<ItemKey> out = new ArrayList<>(4);
        List<ItemKey> exactVars = byItem.get(plain.getItem());
        if (exactVars != null && exactVars.contains(exact)) {
            out.add(exact);
        }
        TagKey<Item> tag = Fuzzy.tag(ghost);
        if (tag == null) {
            if (exactVars != null) {
                for (int i = 0, n = exactVars.size(); i < n; i++) {
                    ItemKey k = exactVars.get(i);
                    if (!k.equals(exact)) {
                        out.add(k);
                    }
                }
            }
        } else {
            BuiltInRegistries.ITEM.get(tag).ifPresent(holders -> {
                for (Holder<Item> h : holders) {
                    List<ItemKey> vars = byItem.get(h.value());
                    if (vars == null) {
                        continue;
                    }
                    for (int i = 0, n = vars.size(); i < n; i++) {
                        ItemKey k = vars.get(i);
                        if (!k.equals(exact)) {
                            out.add(k);
                        }
                    }
                }
            });
        }
        return out;
    }

    static long fuzzyItemCount(GolemNetwork net, ItemStack ghost) {
        List<ItemKey> candidates = fuzzyCandidates(net, ghost);
        if (candidates.isEmpty()) {
            return 0L;
        }
        long total = 0L;
        if (net.externals.isEmpty()) {
            for (int i = 0, n = candidates.size(); i < n; i++) {
                total += itemCountOf(net, candidates.get(i));
            }
        } else {
            Map<ItemKey, Long> snap = net.listItemsShared();
            for (int i = 0, n = candidates.size(); i < n; i++) {
                total += snap.getOrDefault(candidates.get(i), 0L);
            }
        }
        return total;
    }

    @Nullable
    static List<ItemKey> matchingItemKeys(GolemNetwork net, Predicate<ItemStack> alt, ItemKey encoded) {
        Map<Item, List<ItemKey>> byItem = activeByItem(net);
        if (alt instanceof Fuzzy.ItemMatcher m) {
            List<ItemKey> vars = byItem.get(m.item());
            if (vars == null || vars.isEmpty()) {
                return List.of();
            }
            List<ItemKey> out = new ArrayList<>(vars.size());
            for (int i = 0, n = vars.size(); i < n; i++) {
                ItemKey k = vars.get(i);
                if (!k.equals(encoded)) {
                    out.add(k);
                }
            }
            return out;
        }
        if (alt instanceof Fuzzy.TagMatcher m) {
            List<ItemKey> out = new ArrayList<>(8);
            BuiltInRegistries.ITEM.get(m.tag()).ifPresent(holders -> {
                for (Holder<Item> h : holders) {
                    List<ItemKey> vars = byItem.get(h.value());
                    if (vars == null) {
                        continue;
                    }
                    for (int i = 0, n = vars.size(); i < n; i++) {
                        ItemKey k = vars.get(i);
                        if (!k.equals(encoded)) {
                            out.add(k);
                        }
                    }
                }
            });
            return out;
        }
        if (alt instanceof Fuzzy.RecipeMatcher m) {
            List<ItemKey> out = new ArrayList<>(8);
            Set<Item> seenItems = null;
            for (Holder<Item> h : m.ingredient().getValues()) {
                Item item = h.value();
                if (seenItems == null) {
                    seenItems = new HashSet<>(8);
                }
                if (!seenItems.add(item)) {
                    continue;
                }
                List<ItemKey> vars = byItem.get(item);
                if (vars == null) {
                    continue;
                }
                for (int i = 0, n = vars.size(); i < n; i++) {
                    ItemKey k = vars.get(i);
                    if (!k.equals(encoded) && alt.test(k.stack())) {
                        out.add(k);
                    }
                }
            }
            return out;
        }
        return null;
    }

    // ------------------------------------------------------------------ items

    static Map<ItemKey, Long> listItems(GolemNetwork net) {
        return listItems(net, index(net, DiskStorage.store()));
    }

    static Map<ItemKey, Long> listItems(GolemNetwork net, DiskIndex idx) {
        int est = 0;
        for (DiskEntry d : idx.itemDisks) {
            if (d.data != null) {
                est += d.data.items.size();
            }
        }
        Map<ItemKey, Long> all = new LinkedHashMap<>(Math.max(16, est * 4 / 3 + 1));
        for (DiskEntry d : idx.itemDisks) {
            if (d.data == null) {
                continue;
            }
            for (Map.Entry<ItemKey, Integer> e : d.data.items.entrySet()) {
                all.merge(e.getKey(), (long) e.getValue(), Long::sum);
            }
        }
        Set<GlobalPos> shared = sharedTargetSet(net.externals);
        Set<GlobalPos> multiOwner = shared != null ? multiOwnerTargets(net.externals, shared, false) : null;
        try (ResourceSlotSeen<ItemResource> seenSlots = shared != null ? new ResourceSlotSeen<>() : null) {
            for (GolemNetwork.External ex : net.externals) {
                ResourceHandler<ItemResource> h = itemHandler(ex);
                if (h == null) {
                    continue;
                }
                GlobalPos canon = sharedCanonical(shared, ex);
                WorldlyView worldly = canon != null ? worldlyView(ex, h) : null;
                boolean mayAlias = canon != null && multiOwner != null && multiOwner.contains(canon);
                for (int i = 0; i < h.size(); i++) {
                    ItemResource r = h.getResource(i);
                    int amt = h.getAmountAsInt(i);
                    if (!r.isEmpty() && amt > 0) {
                        ItemStack s = r.toStack(1);
                        if (mayExtract(ex, s)
                                && (canon == null || seenSlots.markNew(canon, h, i, r, amt,
                                        worldly != null ? worldly.container() : null,
                                        worldly != null ? worldly.slots()[i] : i, mayAlias))) {
                            all.merge(ItemKey.ofSingleOwned(s), (long) amt, Long::sum);
                        }
                    }
                }
            }
        }
        return all;
    }

    @SuppressWarnings("unchecked")
    static long itemCountOf(GolemNetwork net, ItemKey key) {
        if (key.stack().isEmpty()) {
            return 0;
        }
        DiskIndex idx = index(net, DiskStorage.store());
        long n = 0;
        if (!idx.itemDisks.isEmpty()) {
            Object loc = idx.itemLocations().get(key);
            if (loc instanceof DiskEntry d) {
                if (d.data != null) {
                    n += d.data.items.getOrDefault(key, 0);
                }
            } else if (loc instanceof List<?> raw) {
                for (DiskEntry d : (List<DiskEntry>) raw) {
                    if (d.data != null) {
                        n += d.data.items.getOrDefault(key, 0);
                    }
                }
            }
        }
        if (net.externals.isEmpty()) {
            return n;
        }
        ItemResource want = ItemResource.of(key.stack());
        Set<GlobalPos> shared = sharedTargetSet(net.externals);
        Set<GlobalPos> multiOwner = shared != null ? multiOwnerTargets(net.externals, shared, false) : null;
        try (ResourceSlotSeen<ItemResource> seenSlots = shared != null ? new ResourceSlotSeen<>() : null) {
            for (GolemNetwork.External ex : net.externals) {
                if (!mayExtract(ex, key.stack())) {
                    continue;
                }
                ResourceHandler<ItemResource> h = itemHandler(ex);
                if (h == null) {
                    continue;
                }
                GlobalPos canon = sharedCanonical(shared, ex);
                WorldlyView worldly = canon != null ? worldlyView(ex, h) : null;
                boolean mayAlias = canon != null && multiOwner != null && multiOwner.contains(canon);
                for (int i = 0; i < h.size(); i++) {
                    int amt = h.getAmountAsInt(i);
                    if (amt > 0 && h.getResource(i).equals(want)
                            && (canon == null || seenSlots.markNew(canon, h, i, want, amt,
                                    worldly != null ? worldly.container() : null,
                                    worldly != null ? worldly.slots()[i] : i, mayAlias))) {
                        n += amt;
                    }
                }
            }
        }
        return n;
    }

    static long diskCapacity(GolemNetwork net, boolean fluid) {
        DiskIndex idx = index(net, DiskStorage.store());
        return fluid ? idx.fluidCapacity : idx.itemCapacity;
    }

    static long diskStored(GolemNetwork net, boolean fluid) {
        DiskIndex idx = index(net, DiskStorage.store());
        return fluid ? idx.fluidsStored() : idx.itemsStored();
    }

    static ItemStack insertItem(GolemNetwork net, ItemStack input, boolean simulate, @Nullable BlockPos skipTarget) {
        return insertItem(net, input, simulate, skipTarget, true);
    }

    @SuppressWarnings("unchecked")
    static ItemStack insertItem(GolemNetwork net, ItemStack input, boolean simulate, @Nullable BlockPos skipTarget, boolean allowVoid) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        DiskStore st = DiskStorage.store();
        DiskIndex idx = index(net, st);
        ItemStack remaining = input.copy();
        int cost = Gear.cost(remaining);
        if (simulate) {
            return simulateInsertItem(net, st, idx, remaining, cost, skipTarget, allowVoid);
        }

        ItemKey itemKey = ItemKey.of(remaining);
        Map<ItemKey, Object> locations = idx.itemDisks.isEmpty() ? null : idx.itemLocations();
        Set<CopperDriveBayBlockEntity> touched = null;
        boolean storedAny = false;
        for (Tier tier : idx.tiersHigh) {
            if (!tier.itemDisks.isEmpty()) {
                if (tier.hasWhitelistItemDisks) {
                    // Explicit Whitelist disks in this tier fill first so whitelisted items stay on their dedicated cassettes
                    for (int i = 0; i < tier.itemDisks.size() && !remaining.isEmpty(); i++) {
                        DiskEntry d = tier.itemDisks.get(i);
                        if (!d.whitelist || !DiskStorage.allowsItem(d.disk, itemKey)) {
                            continue;
                        }
                        if (d.data != null && d.data.storedItems + cost > d.capacity
                                && !(cost > 1 && d.capacity <= Gear.COST && d.data.gearItems == 0)) {
                            continue;
                        }
                        int before = remaining.getCount();
                        touched = insertIntoDisk(st, idx, d, itemKey, cost, remaining, touched);
                        if (remaining.getCount() < before) {
                            storedAny = true;
                        }
                    }
                    // Strict whitelist-only void overflow: if a full Whitelist disk here marks itemKey for voiding
                    // AND its cabinet has a side-attached Cryo-Void Relief Valve, vent excess before Blacklist/unpartitioned storage.
                    if (!remaining.isEmpty()) {
                        CryoVoidValveBlockEntity valve = findItemVoidValve(tier.itemDisks, itemKey);
                        if (valve != null) {
                            if (allowVoid) {
                                valve.onVoided(remaining.getCount());
                                remaining = ItemStack.EMPTY;
                            }
                            break;
                        }
                    }
                }
                // Pass 0: Blacklist and unpartitioned disks in this tier that already hold this item (O(1) lookup via itemLocations)
                Object loc = locations == null ? null : locations.get(itemKey);
                if (loc instanceof DiskEntry d) {
                    if (d.tierIndexHigh == tier.indexHigh && !d.whitelist
                            && (!d.blacklist || DiskStorage.allowsItem(d.disk, itemKey))) {
                        int before = remaining.getCount();
                        touched = insertIntoDisk(st, idx, d, itemKey, cost, remaining, touched);
                        if (remaining.getCount() < before) {
                            storedAny = true;
                        }
                    }
                } else if (loc instanceof List<?> raw) {
                    List<DiskEntry> holders = (List<DiskEntry>) raw;
                    for (int i = 0; i < holders.size() && !remaining.isEmpty(); i++) {
                        DiskEntry d = holders.get(i);
                        if (d.tierIndexHigh == tier.indexHigh && !d.whitelist
                                && (!d.blacklist || DiskStorage.allowsItem(d.disk, itemKey))) {
                            int before = remaining.getCount();
                            touched = insertIntoDisk(st, idx, d, itemKey, cost, remaining, touched);
                            if (remaining.getCount() < before) {
                                storedAny = true;
                            }
                        }
                    }
                }
                // Pass 1: any Blacklist or unpartitioned disk in this tier with room that allows itemKey
                for (int i = 0; i < tier.itemDisks.size() && !remaining.isEmpty(); i++) {
                    DiskEntry d = tier.itemDisks.get(i);
                    if (d.whitelist || (d.blacklist && !DiskStorage.allowsItem(d.disk, itemKey))) {
                        continue;
                    }
                    if (d.data != null && d.data.storedItems + cost > d.capacity
                            && !(cost > 1 && d.capacity <= Gear.COST && d.data.gearItems == 0)) {
                        continue;
                    }
                    int before = remaining.getCount();
                    touched = insertIntoDisk(st, idx, d, itemKey, cost, remaining, touched);
                    if (remaining.getCount() < before) {
                        storedAny = true;
                    }
                }
            }
            if (!remaining.isEmpty()) {
                int before = remaining.getCount();
                remaining = insertIntoExternals(net, tier, remaining, false, skipTarget);
                if (remaining.getCount() < before) {
                    storedAny = true;
                }
            }
            if (remaining.isEmpty()) {
                break;
            }
        }
        markBaysChanged(touched);
        if (storedAny) {
            net.recordItemInserted(input.getItem());
        }
        return remaining;
    }

    @Nullable
    private static CryoVoidValveBlockEntity findItemVoidValve(List<DiskEntry> disks, ItemKey key) {
        for (int i = 0, n = disks.size(); i < n; i++) {
            DiskEntry d = disks.get(i);
            if (d.whitelist && (d.data == null || !d.data.hasUnknown()) && DiskStorage.voidsOverflowItem(d.disk, key)) {
                CryoVoidValveBlockEntity valve = d.bay.attachedVoidValve();
                if (valve != null) {
                    return valve;
                }
            }
        }
        return null;
    }

    @Nullable
    private static CryoVoidValveBlockEntity findFluidVoidValve(List<DiskEntry> disks, FluidStack fluid) {
        for (int i = 0, n = disks.size(); i < n; i++) {
            DiskEntry d = disks.get(i);
            if (d.whitelist && (d.data == null || !d.data.hasUnknown()) && DiskStorage.voidsOverflowFluid(d.disk, fluid)) {
                CryoVoidValveBlockEntity valve = d.bay.attachedVoidValve();
                if (valve != null) {
                    return valve;
                }
            }
        }
        return null;
    }

    @Nullable
    private static Set<CopperDriveBayBlockEntity> insertIntoDisk(@Nullable DiskStore st, DiskIndex idx, DiskEntry d,
                                                                 ItemKey key, int cost, ItemStack remaining,
                                                                 @Nullable Set<CopperDriveBayBlockEntity> touched) {
        long prevGlobal = DiskStorage.itemMutationEpoch();
        long prevEpoch = idx.diskItemEpochSum();
        long prevStored = d.data == null ? 0L : d.data.storedItems;
        int n = DiskStorage.insertItemDirect(st, d.disk, d.data, d.capacity, key, cost, remaining.getCount(), false);
        if (n > 0) {
            remaining.shrink(n);
            if (touched == null) {
                touched = new HashSet<>();
            }
            touched.add(d.bay);
            if (idx.diskAllocEpoch == DiskStorage.diskAllocEpoch()) {
                long newEpoch = idx.advanceEpochSum(prevGlobal, prevEpoch, 1L);
                if (idx.itemLocationsEpoch == prevEpoch) {
                    idx.recordPresent(key, d);
                    idx.itemLocationsEpoch = newEpoch;
                }
                if (idx.cachedItemsStoredEpoch == prevEpoch && d.data != null) {
                    idx.cachedItemsStored += d.data.storedItems - prevStored;
                    idx.cachedItemsStoredEpoch = newEpoch;
                }
            }
        }
        return touched;
    }

    private static ItemStack simulateInsertItem(GolemNetwork net, @Nullable DiskStore st, DiskIndex idx,
                                                ItemStack remaining, int cost, @Nullable BlockPos skipTarget, boolean allowVoid) {
        if (!idx.hasPartitionedItemDisks) {
            if (st != null && !idx.itemDisks.isEmpty()) {
                if (cost > 1) {
                    // Equipment takes more of a disk, and small disks have a rule of their own: each disk answers for itself
                    for (DiskEntry d : idx.itemDisks) {
                        int n = DiskStorage.insertItemDirect(st, d.disk, d.data, d.capacity, null, cost, remaining.getCount(), true);
                        remaining.shrink(n);
                        if (remaining.isEmpty()) {
                            return ItemStack.EMPTY;
                        }
                    }
                } else {
                    int need = remaining.getCount();
                    long free = 0;
                    for (DiskEntry d : idx.itemDisks) {
                        if (d.data != null && d.data.hasUnknown()) {
                            continue;
                        }
                        long stored = d.data == null ? 0L : d.data.storedItems;
                        free += Math.max(0L, d.capacity - stored);
                        if (free >= need) {
                            return ItemStack.EMPTY;
                        }
                    }
                    remaining.shrink((int) free);
                }
            }
            // Disks are already counted above; simulate all external containers within one rolled-back transaction so
            // multiple periscopes on the same chest or double-chest halves never double-count free space.
            if (!remaining.isEmpty() && !net.externals.isEmpty()) {
                ItemResource res = ItemResource.of(remaining);
                Set<GlobalPos> shared = sharedTargetSet(net.externals);
                Set<GlobalPos> triedDoubleChests = shared != null ? new HashSet<>() : null;
                try (Transaction tx = Transaction.openRoot()) {
                    for (Tier tier : idx.tiersHigh) {
                        if (remaining.isEmpty()) {
                            break;
                        }
                        simulateExternalsInTier(net, tier, res, remaining, skipTarget, triedDoubleChests, tx);
                    }
                }
            }
            return remaining;
        }

        // Partitioned path: evaluate tier by tier matching live routing (whitelist -> void valve -> blacklist/unpartitioned -> externals).
        ItemKey itemKey = ItemKey.of(remaining);
        ItemResource res = net.externals.isEmpty() ? null : ItemResource.of(remaining);
        Set<GlobalPos> shared = net.externals.isEmpty() ? null : sharedTargetSet(net.externals);
        Set<GlobalPos> triedDoubleChests = shared != null ? new HashSet<>() : null;
        Transaction tx = null;
        try {
            for (Tier tier : idx.tiersHigh) {
                if (remaining.isEmpty()) {
                    break;
                }
                if (st != null && !tier.itemDisks.isEmpty()) {
                    if (tier.hasWhitelistItemDisks) {
                        for (int i = 0; i < tier.itemDisks.size() && !remaining.isEmpty(); i++) {
                            DiskEntry d = tier.itemDisks.get(i);
                            if (!d.whitelist) {
                                continue;
                            }
                            int n = DiskStorage.insertItemDirect(st, d.disk, d.data, d.capacity, itemKey, cost, remaining.getCount(), true);
                            remaining.shrink(n);
                        }
                        if (!remaining.isEmpty() && findItemVoidValve(tier.itemDisks, itemKey) != null) {
                            return allowVoid ? ItemStack.EMPTY : remaining;
                        }
                    }
                    for (int i = 0; i < tier.itemDisks.size() && !remaining.isEmpty(); i++) {
                        DiskEntry d = tier.itemDisks.get(i);
                        if (d.whitelist) {
                            continue;
                        }
                        int n = DiskStorage.insertItemDirect(st, d.disk, d.data, d.capacity, itemKey, cost, remaining.getCount(), true);
                        remaining.shrink(n);
                    }
                }
                if (!remaining.isEmpty() && !tier.exts.isEmpty() && res != null) {
                    if (tx == null) {
                        tx = Transaction.openRoot();
                    }
                    simulateExternalsInTier(net, tier, res, remaining, skipTarget, triedDoubleChests, tx);
                }
            }
        } finally {
            if (tx != null) {
                tx.close();
            }
        }
        return remaining;
    }

    private static void simulateExternalsInTier(GolemNetwork net, Tier tier, ItemResource res, ItemStack remaining,
                                                @Nullable BlockPos skipTarget, @Nullable Set<GlobalPos> triedDoubleChests,
                                                Transaction tx) {
        for (GolemNetwork.External ex : tier.exts) {
            if (remaining.isEmpty()) {
                break;
            }
            if (skips(net, ex, skipTarget) || !mayInsert(ex, remaining)) {
                continue;
            }
            ResourceHandler<ItemResource> h = itemHandler(ex);
            if (h == null) {
                continue;
            }
            if (triedDoubleChests != null) {
                BlockPos dc = doubleChestCanonicalPos(ex.level(), ex.target());
                if (dc != null && !triedDoubleChests.add(GlobalPos.of(ex.level().dimension(), dc))) {
                    continue;
                }
            }
            int moved = h.insert(res, remaining.getCount(), tx);
            if (moved > 0) {
                remaining.shrink(moved);
            }
        }
    }

    private static ItemStack insertIntoExternals(GolemNetwork net, Tier tier, ItemStack remaining,
                                                 boolean simulate, @Nullable BlockPos skipTarget) {
        for (GolemNetwork.External ex : tier.exts) {
            if (remaining.isEmpty()) {
                break;
            }
            if (skips(net, ex, skipTarget)) {
                continue;
            }
            ResourceHandler<ItemResource> h = itemHandler(ex);
            if (h == null || !mayInsert(ex, remaining)) {
                continue;
            }
            remaining = Transfers.insertItem(h, remaining, false, simulate);
        }
        return remaining;
    }

    @SuppressWarnings("unchecked")
    static ItemStack extractItem(GolemNetwork net, ItemStack template, int amount, boolean simulate, @Nullable BlockPos skipTarget) {
        if (template.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        DiskStore st = DiskStorage.store();
        DiskIndex idx = index(net, st);
        ItemKey key = ItemKey.of(template);
        Object loc = idx.itemDisks.isEmpty() ? null : idx.itemLocations().get(key);
        if (loc == null && net.externals.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int cost = Gear.cost(template);
        int left = amount;
        Set<CopperDriveBayBlockEntity> touched = null;

        // Fast path when no external periscopes exist: extract directly from the 1+ disks holding key
        if (net.externals.isEmpty()) {
            if (loc instanceof DiskEntry d) {
                long prevGlobal = DiskStorage.itemMutationEpoch();
                long prevEpoch = idx.diskItemEpochSum();
                long prevStored = d.data == null ? 0L : d.data.storedItems;
                int n = DiskStorage.extractItemDirect(st, d.disk, d.data, key, cost, left, simulate);
                if (n > 0) {
                    left -= n;
                    if (!simulate) {
                        touched = new HashSet<>(2);
                        touched.add(d.bay);
                        updateIndexAfterExtract(idx, d, key, prevGlobal, prevEpoch, prevStored);
                    }
                }
            } else if (loc instanceof List<?> raw) {
                List<DiskEntry> holders = (List<DiskEntry>) raw;
                if (idx.tiersLow.size() == 1) {
                    for (int i = 0; i < holders.size() && left > 0; i++) {
                        DiskEntry d = holders.get(i);
                        long prevGlobal = DiskStorage.itemMutationEpoch();
                        long prevEpoch = idx.diskItemEpochSum();
                        long prevStored = d.data == null ? 0L : d.data.storedItems;
                        int n = DiskStorage.extractItemDirect(st, d.disk, d.data, key, cost, left, simulate);
                        if (n > 0) {
                            left -= n;
                            if (!simulate) {
                                if (touched == null) {
                                    touched = new HashSet<>();
                                }
                                touched.add(d.bay);
                                if (updateIndexAfterExtract(idx, d, key, prevGlobal, prevEpoch, prevStored)) {
                                    i--;
                                }
                            }
                        }
                    }
                } else {
                    for (Tier tier : idx.tiersLow) {
                        if (left <= 0) {
                            break;
                        }
                        for (int i = 0; i < holders.size() && left > 0; i++) {
                            DiskEntry d = holders.get(i);
                            if (d.tierIndexHigh != tier.indexHigh) {
                                continue;
                            }
                            long prevGlobal = DiskStorage.itemMutationEpoch();
                            long prevEpoch = idx.diskItemEpochSum();
                            long prevStored = d.data == null ? 0L : d.data.storedItems;
                            int n = DiskStorage.extractItemDirect(st, d.disk, d.data, key, cost, left, simulate);
                            if (n > 0) {
                                left -= n;
                                if (!simulate) {
                                    if (touched == null) {
                                        touched = new HashSet<>();
                                    }
                                    touched.add(d.bay);
                                    if (updateIndexAfterExtract(idx, d, key, prevGlobal, prevEpoch, prevStored)) {
                                        i--;
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!simulate) {
                markBaysChanged(touched);
                if (left != amount) {
                    net.recordExtracted();
                }
            }
            int taken = amount - left;
            return taken > 0 ? template.copyWithCount(taken) : ItemStack.EMPTY;
        }

        // General path with external periscopes: interleave disk extraction and external extraction per priority tier
        ItemResource want = ItemResource.of(template);
        Transaction tx = null;
        boolean txModified = false;
        try {
            for (Tier tier : idx.tiersLow) {
                if (left <= 0) {
                    break;
                }
                if (loc instanceof DiskEntry d) {
                    if (d.tierIndexHigh == tier.indexHigh) {
                        long prevGlobal = DiskStorage.itemMutationEpoch();
                        long prevEpoch = idx.diskItemEpochSum();
                        long prevStored = d.data == null ? 0L : d.data.storedItems;
                        int n = DiskStorage.extractItemDirect(st, d.disk, d.data, key, cost, left, simulate);
                        if (n > 0) {
                            left -= n;
                            if (!simulate) {
                                if (touched == null) {
                                    touched = new HashSet<>();
                                }
                                touched.add(d.bay);
                                updateIndexAfterExtract(idx, d, key, prevGlobal, prevEpoch, prevStored);
                            }
                        }
                    }
                } else if (loc instanceof List<?> raw) {
                    List<DiskEntry> holders = (List<DiskEntry>) raw;
                    for (int i = 0; i < holders.size() && left > 0; i++) {
                        DiskEntry d = holders.get(i);
                        if (d.tierIndexHigh != tier.indexHigh) {
                            continue;
                        }
                        long prevGlobal = DiskStorage.itemMutationEpoch();
                        long prevEpoch = idx.diskItemEpochSum();
                        long prevStored = d.data == null ? 0L : d.data.storedItems;
                        int n = DiskStorage.extractItemDirect(st, d.disk, d.data, key, cost, left, simulate);
                        if (n > 0) {
                            left -= n;
                            if (!simulate) {
                                if (touched == null) {
                                    touched = new HashSet<>();
                                }
                                touched.add(d.bay);
                                if (updateIndexAfterExtract(idx, d, key, prevGlobal, prevEpoch, prevStored)) {
                                    i--;
                                }
                            }
                        }
                    }
                }
                for (GolemNetwork.External ex : tier.exts) {
                    if (left <= 0) {
                        break;
                    }
                    if (skips(net, ex, skipTarget) || !mayExtract(ex, template)) {
                        continue;
                    }
                    ResourceHandler<ItemResource> h = itemHandler(ex);
                    if (h == null) {
                        continue;
                    }
                    if (tx == null) {
                        tx = Transaction.openRoot();
                    }
                    int got = h.extract(want, left, tx);
                    if (got > 0) {
                        left -= got;
                        txModified = true;
                    }
                }
            }
            if (tx != null && !simulate && txModified) {
                tx.commit();
            }
        } finally {
            if (tx != null) {
                tx.close();
            }
        }
        if (!simulate) {
            markBaysChanged(touched);
            if (left != amount) {
                net.recordExtracted();
            }
        }
        int taken = amount - left;
        return taken > 0 ? template.copyWithCount(taken) : ItemStack.EMPTY;
    }

    /** Returns true if d was removed from a multi-disk holders list (so callers iterating by index adjust their cursor). */
    private static boolean updateIndexAfterExtract(DiskIndex idx, DiskEntry d, ItemKey key,
                                                   long prevGlobal, long prevEpoch, long prevStored) {
        long newEpoch = idx.advanceEpochSum(prevGlobal, prevEpoch, 1L);
        boolean removedFromList = false;
        if (idx.itemLocationsEpoch == prevEpoch) {
            if (d.data == null || !d.data.items.containsKey(key)) {
                boolean wasList = idx.itemLocations != null && idx.itemLocations.get(key) instanceof List<?>;
                idx.recordAbsent(key, d);
                removedFromList = wasList;
            }
            idx.itemLocationsEpoch = newEpoch;
        }
        if (idx.cachedItemsStoredEpoch == prevEpoch && d.data != null) {
            idx.cachedItemsStored += d.data.storedItems - prevStored;
            idx.cachedItemsStoredEpoch = newEpoch;
        }
        return removedFromList;
    }

    // ----------------------------------------------------------------- fluids

    static List<FluidStack> listFluids(GolemNetwork net) {
        DiskIndex idx = index(net, DiskStorage.store());
        List<FluidStack> small = null;
        Map<FluidResource, Long> totals = null;

        for (DiskEntry d : idx.fluidDisks) {
            if (d.data == null) {
                continue;
            }
            for (FluidStack f : d.data.fluids) {
                if (f.isEmpty()) {
                    continue;
                }
                if (totals != null) {
                    totals.merge(FluidResource.of(f), (long) f.getAmount(), Long::sum);
                } else {
                    if (small == null) {
                        small = new ArrayList<>(4);
                    }
                    totals = mergeFluidSmall(small, f, f.getAmount());
                }
            }
        }
        Set<GlobalPos> shared = sharedTargetSet(net.externals);
        Set<GlobalPos> multiOwner = shared != null ? multiOwnerTargets(net.externals, shared, true) : null;
        try (ResourceSlotSeen<FluidResource> seenTanks = shared != null ? new ResourceSlotSeen<>() : null) {
            for (GolemNetwork.External ex : net.externals) {
                ResourceHandler<FluidResource> h = fluidHandler(ex);
                if (h == null) {
                    continue;
                }
                GlobalPos canon = sharedCanonical(shared, ex);
                boolean mayAlias = canon != null && multiOwner != null && multiOwner.contains(canon);
                for (int i = 0; i < h.size(); i++) {
                    FluidResource r = h.getResource(i);
                    int amt = h.getAmountAsInt(i);
                    if (r.isEmpty() || amt <= 0) {
                        continue;
                    }
                    FluidStack f = r.toStack(1);
                    // Liquid Cryo-Source in a tank behind a periscope is not network stock: the network makes its own from Source
                    if (!CryoSource.is(f) && mayExtract(ex, f)
                            && (canon == null || seenTanks.markNew(canon, h, i, r, amt, null, i, mayAlias))) {
                        if (totals != null) {
                            totals.merge(r, (long) amt, Long::sum);
                        } else {
                            if (small == null) {
                                small = new ArrayList<>(4);
                            }
                            totals = mergeFluidSmall(small, f, amt);
                        }
                    }
                }
            }
        }
        if (totals != null) {
            List<FluidStack> all = new ArrayList<>(totals.size());
            for (Map.Entry<FluidResource, Long> e : totals.entrySet()) {
                all.add(e.getKey().toStack((int) Math.min(e.getValue(), Integer.MAX_VALUE)));
            }
            return all;
        }
        return small == null ? List.of() : small;
    }

    /** Linear merge for small fluid counts (0..16 types); upgrades to a LinkedHashMap if a network exceeds the threshold. */
    @Nullable
    private static Map<FluidResource, Long> mergeFluidSmall(List<FluidStack> small, FluidStack fluid, int amount) {
        for (int i = 0; i < small.size(); i++) {
            FluidStack existing = small.get(i);
            if (FluidStack.isSameFluidSameComponents(existing, fluid)) {
                long sum = (long) existing.getAmount() + amount;
                existing.setAmount((int) Math.min(sum, Integer.MAX_VALUE));
                return null;
            }
        }
        if (small.size() < FLUID_MAP_THRESHOLD) {
            small.add(fluid.copyWithAmount(amount));
            return null;
        }
        Map<FluidResource, Long> map = new LinkedHashMap<>(small.size() * 2);
        for (FluidStack f : small) {
            map.merge(FluidResource.of(f), (long) f.getAmount(), Long::sum);
        }
        map.merge(FluidResource.of(fluid), (long) amount, Long::sum);
        return map;
    }

    static int insertFluid(GolemNetwork net, FluidStack input, boolean simulate, @Nullable BlockPos skipTarget) {
        return insertFluid(net, input, simulate, skipTarget, true);
    }

    static int insertFluid(GolemNetwork net, FluidStack input, boolean simulate, @Nullable BlockPos skipTarget, boolean allowVoid) {
        // Liquid Cryo-Source is never stored: it only exists while automation pumps it out of the network
        if (input.isEmpty() || CryoSource.is(input)) {
            return 0;
        }
        DiskStore st = DiskStorage.store();
        DiskIndex idx = index(net, st);
        int left = input.getAmount();
        boolean fastSimUnpartitioned = simulate && !idx.hasPartitionedFluidDisks;
        if (fastSimUnpartitioned) {
            if (st != null) {
                long free = 0;
                for (DiskEntry d : idx.fluidDisks) {
                    if (d.data != null && d.data.hasUnknown()) {
                        continue;
                    }
                    long stored = d.data == null ? 0L : d.data.storedFluids;
                    free += Math.max(0L, d.capacity - stored);
                    if (free >= left) {
                        return input.getAmount();
                    }
                }
                left -= (int) free;
            }
        }
        Set<CopperDriveBayBlockEntity> touched = null;
        boolean storedAny = false;
        FluidResource fluidRes = FluidResource.of(input);
        Transaction tx = null;
        boolean txModified = false;
        try {
            for (Tier tier : idx.tiersHigh) {
                if (left <= 0) {
                    break;
                }
                if (!fastSimUnpartitioned && st != null && !tier.fluidDisks.isEmpty()) {
                    if (tier.hasWhitelistFluidDisks) {
                        if (simulate) {
                            for (DiskEntry d : tier.fluidDisks) {
                                if (left <= 0) {
                                    break;
                                }
                                if (!d.whitelist) {
                                    continue;
                                }
                                int n = DiskStorage.insertFluidDirect(st, d.disk, d.data, d.capacity, input, left, true);
                                left -= n;
                            }
                        } else {
                            for (int pass = 0; pass < 2 && left > 0; pass++) {
                                for (DiskEntry d : tier.fluidDisks) {
                                    if (left <= 0) {
                                        break;
                                    }
                                    if (!d.whitelist) {
                                        continue;
                                    }
                                    if (pass == 0 && !DiskStorage.containsFluidDirect(d.data, input)) {
                                        continue;
                                    }
                                    int n = DiskStorage.insertFluidDirect(st, d.disk, d.data, d.capacity, input, left, false);
                                    if (n > 0) {
                                        left -= n;
                                        storedAny = true;
                                        if (touched == null) {
                                            touched = new HashSet<>();
                                        }
                                        touched.add(d.bay);
                                    }
                                }
                            }
                        }
                        if (left > 0) {
                            CryoVoidValveBlockEntity valve = findFluidVoidValve(tier.fluidDisks, input);
                            if (valve != null) {
                                if (allowVoid) {
                                    if (!simulate) {
                                        valve.onVoided(left);
                                    }
                                    left = 0;
                                }
                                break;
                            }
                        }
                    }
                    if (simulate) {
                        for (DiskEntry d : tier.fluidDisks) {
                            if (left <= 0) {
                                break;
                            }
                            if (d.whitelist) {
                                continue;
                            }
                            int n = DiskStorage.insertFluidDirect(st, d.disk, d.data, d.capacity, input, left, true);
                            left -= n;
                        }
                    } else {
                        for (int pass = 0; pass < 2 && left > 0; pass++) {
                            for (DiskEntry d : tier.fluidDisks) {
                                if (left <= 0) {
                                    break;
                                }
                                if (d.whitelist) {
                                    continue;
                                }
                                if (pass == 0 && !DiskStorage.containsFluidDirect(d.data, input)) {
                                    continue;
                                }
                                int n = DiskStorage.insertFluidDirect(st, d.disk, d.data, d.capacity, input, left, false);
                                if (n > 0) {
                                    left -= n;
                                    storedAny = true;
                                    if (touched == null) {
                                        touched = new HashSet<>();
                                    }
                                    touched.add(d.bay);
                                }
                            }
                        }
                    }
                }
                for (GolemNetwork.External ex : tier.exts) {
                    if (left <= 0) {
                        break;
                    }
                    if (skips(net, ex, skipTarget) || !mayInsert(ex, input)) {
                        continue;
                    }
                    ResourceHandler<FluidResource> h = fluidHandler(ex);
                    if (h == null) {
                        continue;
                    }
                    if (tx == null) {
                        tx = Transaction.openRoot();
                    }
                    int moved = h.insert(fluidRes, left, tx);
                    if (moved > 0) {
                        left -= moved;
                        storedAny = true;
                        txModified = true;
                    }
                }
            }
            if (tx != null && !simulate && txModified) {
                tx.commit();
            }
        } finally {
            if (tx != null) {
                tx.close();
            }
        }
        if (!simulate) {
            markBaysChanged(touched);
            if (storedAny) {
                net.recordFluidInserted(input.getFluid());
            }
        }
        return input.getAmount() - left;
    }

    static FluidStack extractFluid(GolemNetwork net, FluidStack template, int amount, boolean simulate, @Nullable BlockPos skipTarget) {
        if (template.isEmpty() || amount <= 0) {
            return FluidStack.EMPTY;
        }
        if (CryoSource.is(template)) {
            return extractCryoSource(net, amount, simulate);
        }
        DiskStore st = DiskStorage.store();
        DiskIndex idx = index(net, st);
        int left = amount;
        Set<CopperDriveBayBlockEntity> touched = null;
        FluidResource fluidRes = FluidResource.of(template);
        Transaction tx = null;
        boolean txModified = false;
        try {
            for (Tier tier : idx.tiersLow) {
                if (left <= 0) {
                    break;
                }
                for (DiskEntry d : tier.fluidDisks) {
                    if (left <= 0) {
                        break;
                    }
                    int n = DiskStorage.extractFluidDirect(st, d.disk, d.data, template, left, simulate);
                    if (n > 0) {
                        left -= n;
                        if (!simulate) {
                            if (touched == null) {
                                touched = new HashSet<>();
                            }
                            touched.add(d.bay);
                        }
                    }
                }
                for (GolemNetwork.External ex : tier.exts) {
                    if (left <= 0) {
                        break;
                    }
                    if (skips(net, ex, skipTarget) || !mayExtract(ex, template)) {
                        continue;
                    }
                    ResourceHandler<FluidResource> h = fluidHandler(ex);
                    if (h == null) {
                        continue;
                    }
                    if (tx == null) {
                        tx = Transaction.openRoot();
                    }
                    int got = h.extract(fluidRes, left, tx);
                    if (got > 0) {
                        left -= got;
                        txModified = true;
                    }
                }
            }
            if (tx != null && !simulate && txModified) {
                tx.commit();
            }
        } finally {
            if (tx != null) {
                tx.close();
            }
        }
        if (!simulate) {
            markBaysChanged(touched);
            if (left != amount) {
                net.recordExtracted();
            }
        }
        int taken = amount - left;
        return taken > 0 ? template.copyWithAmount(taken) : FluidStack.EMPTY;
    }

    static long fluidCountOf(GolemNetwork net, FluidStack fluid) {
        if (fluid.isEmpty()) {
            return 0;
        }
        if (CryoSource.is(fluid)) {
            return cryoSourceAvailable(net);
        }
        DiskIndex idx = index(net, DiskStorage.store());
        long n = 0;
        for (DiskEntry d : idx.fluidDisks) {
            n += DiskStorage.fluidCountDirect(d.data, fluid);
        }
        if (net.externals.isEmpty()) {
            return n;
        }
        FluidResource want = FluidResource.of(fluid);
        Set<GlobalPos> shared = sharedTargetSet(net.externals);
        Set<GlobalPos> multiOwner = shared != null ? multiOwnerTargets(net.externals, shared, true) : null;
        try (ResourceSlotSeen<FluidResource> seenTanks = shared != null ? new ResourceSlotSeen<>() : null) {
            for (GolemNetwork.External ex : net.externals) {
                if (!mayExtract(ex, fluid)) {
                    continue;
                }
                ResourceHandler<FluidResource> h = fluidHandler(ex);
                if (h == null) {
                    continue;
                }
                GlobalPos canon = sharedCanonical(shared, ex);
                boolean mayAlias = canon != null && multiOwner != null && multiOwner.contains(canon);
                for (int i = 0; i < h.size(); i++) {
                    int amt = h.getAmountAsInt(i);
                    if (amt > 0 && h.getResource(i).equals(want)
                            && (canon == null || seenTanks.markNew(canon, h, i, want, amt, null, i, mayAlias))) {
                        n += amt;
                    }
                }
            }
        }
        return n;
    }

    static long countOf(GolemNetwork net, ItemKey key) {
        return Ingredients.isFluid(key) ? fluidCountOf(net, Ingredients.fluid(key, 1)) : itemCountOf(net, key);
    }

    // --------------------------------------------------------- Source & Cryo

    private static long availableSource(GolemNetwork net) {
        if (net.sources.isEmpty()) {
            return 0;
        }
        Set<SourceHelper.Supplier> leaves = new LinkedHashSet<>();
        for (SourceHelper.Supplier s : net.sources) {
            s.collectLeafSuppliers(leaves);
        }
        long total = 0;
        for (SourceHelper.Supplier leaf : leaves) {
            total += leaf.available();
        }
        return total;
    }

    static long cryoSourceAvailable(GolemNetwork net) {
        if (!net.isOnline()) {
            return 0;
        }
        long per = GolemConfig.CRYO_SOURCE_COST.get();
        int discount = net.sourceDiscountPercent();
        if (per <= 0 || discount >= 100 || !SourceHelper.sourceRequired() || net.hasInfiniteSource()) {
            return Integer.MAX_VALUE;
        }
        long maxBase = net.sourceDiscount().maxAffordableBase(availableSource(net), discount);
        return maxBase / per;
    }

    /** Makes Liquid Cryo-Source from the network's Source (all of the amount that the Source covers). */
    private static FluidStack extractCryoSource(GolemNetwork net, int amount, boolean simulate) {
        int n = (int) Math.min(amount, cryoSourceAvailable(net));
        long per = GolemConfig.CRYO_SOURCE_COST.get();
        if (per > 0 && net.sourceDiscountPercent() < 100 && SourceHelper.sourceRequired() && !net.hasInfiniteSource()) {
            // consumeSource takes an int, so never hand out more mB than an int cost can pay for
            n = (int) Math.min(n, Integer.MAX_VALUE / per);
        }
        if (n <= 0) {
            return FluidStack.EMPTY;
        }
        if (!simulate && !consumeSource(net, (int) CryoSource.cost(n))) {
            return FluidStack.EMPTY;
        }
        return CryoSource.stack(n);
    }

    static boolean hasSource(GolemNetwork net, int amount) {
        if (amount <= 0 || !SourceHelper.sourceRequired() || net.hasInfiniteSource()) {
            return true;
        }
        int discount = net.sourceDiscountPercent();
        int needed = net.sourceDiscount().previewDrain(amount, discount);
        return availableSource(net) >= needed;
    }

    static boolean consumeSource(GolemNetwork net, int amount) {
        if (amount <= 0 || !SourceHelper.sourceRequired() || net.hasInfiniteSource()) {
            return true;
        }
        int discount = net.sourceDiscountPercent();
        SourceDiscount meter = net.sourceDiscount();
        int needed = meter.previewDrain(amount, discount);
        if (availableSource(net) < needed) {
            return false;
        }
        int left = needed;
        Set<SourceHelper.Supplier> visited = new LinkedHashSet<>();
        for (SourceHelper.Supplier s : net.sources) {
            if (left <= 0) {
                break;
            }
            left -= s.drainUnique(left, visited);
        }
        if (left > 0) {
            return false;
        }
        int creditBefore = meter.creditHundredths();
        meter.charge(amount, discount);
        if (net.core != null && meter.creditHundredths() != creditBefore) {
            net.core.setChanged();
        }
        return true;
    }
}
