package com.golemlogix.system;

import com.golemlogix.GolemLogixMod;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side store of magnetic disk contents. The disk itself only carries a UUID and a counter,
 * while the items and fluids live here (saved with the world). This way the contents do not travel over the network,
 * are not lost by client manipulations (the creative inventory) and do not bloat stacks.
 */
public class DiskStore extends SavedData {
    public static final String NAME = GolemLogixMod.MOD_ID + "_disks";

    /** Compact fluid+components lookup key for the optional O(1) fluid index on large fluid disks. */
    record FluidKey(Fluid fluid, DataComponentPatch patch) {
        static FluidKey of(FluidStack f) {
            return new FluidKey(f.getFluid(), f.getComponentsPatch());
        }
    }

    public static final class Disk {
        static final int FLUID_INDEX_THRESHOLD = 16;

        public final LinkedHashMap<ItemKey, Integer> items = new LinkedHashMap<>();
        public final List<FluidStack> fluids = new ArrayList<>();
        public long storedItems;
        public long storedFluids;
        /** Distinct equipment pieces on this disk: lets small disks check for equipment in O(1). */
        public int gearItems;
        /** Bumped whenever this disk's item map or storedItems changes (isolates per-network caches). */
        public long itemEpoch;
        /** Bumped whenever this disk's fluid list or storedFluids changes. */
        public long fluidEpoch;

        /** Optional O(1) fluid lookup index built lazily when a disk exceeds 16 fluid types (keeps {@link #fluids} order intact). */
        @Nullable
        transient Object2IntOpenHashMap<FluidKey> fluidIndex;
        transient long fluidIndexEpoch = Long.MIN_VALUE;

        /** Clean-disk serialized NBT cache for {@link DiskStore#save}; produces byte-for-byte identical tags. */
        @Nullable
        transient CompoundTag cachedTag;
        transient long cachedItemEpoch = Long.MIN_VALUE;
        transient long cachedFluidEpoch = Long.MIN_VALUE;
        @Nullable
        transient HolderLookup.Provider cachedProvider;

        public boolean isEmpty() {
            return items.isEmpty() && fluids.isEmpty();
        }

        int findFluidIndex(FluidStack fluid) {
            int size = fluids.size();
            if (size <= FLUID_INDEX_THRESHOLD) {
                for (int i = 0; i < size; i++) {
                    if (FluidStack.isSameFluidSameComponents(fluids.get(i), fluid)) {
                        return i;
                    }
                }
                return -1;
            }
            Object2IntOpenHashMap<FluidKey> map = ensureFluidIndex();
            return map.getInt(FluidKey.of(fluid));
        }

        Object2IntOpenHashMap<FluidKey> ensureFluidIndex() {
            if (fluidIndex == null || fluidIndexEpoch != fluidEpoch) {
                Object2IntOpenHashMap<FluidKey> map = new Object2IntOpenHashMap<>(Math.max(32, fluids.size() * 2));
                map.defaultReturnValue(-1);
                for (int i = 0, n = fluids.size(); i < n; i++) {
                    FluidStack f = fluids.get(i);
                    if (!f.isEmpty()) {
                        map.putIfAbsent(FluidKey.of(f), i);
                    }
                }
                fluidIndex = map;
                fluidIndexEpoch = fluidEpoch;
            }
            return fluidIndex;
        }

        void invalidateFluidIndex() {
            fluidIndex = null;
            fluidIndexEpoch = Long.MIN_VALUE;
        }

        boolean hasCachedTag() {
            return cachedTag != null;
        }

        boolean hasFluidIndex() {
            return fluidIndex != null;
        }
    }

    private record ServerCache(MinecraftServer server, DiskStore store) {
    }

    private final Map<UUID, Disk> disks = new HashMap<>();
    private static volatile ServerCache serverCache;
    /** Diagnostic counter: how many dirty disks ran codec encoding on the most recent {@link #save} call. */
    private int lastSaveEncodedDisks;

    public int lastSaveEncodedDisks() {
        return lastSaveEncodedDisks;
    }

    public static DiskStore get(MinecraftServer server) {
        ServerCache cached = serverCache;
        if (cached != null && cached.server() == server) {
            return cached.store();
        }
        DiskStore store = server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DiskStore::new, DiskStore::load, null), NAME);
        serverCache = new ServerCache(server, store);
        return store;
    }

    static void forgetCachedServer() {
        serverCache = null;
    }

    public Disk getOrNull(UUID id) {
        return disks.get(id);
    }

    public Disk getOrCreate(UUID id) {
        Disk d = disks.get(id);
        if (d == null) {
            d = new Disk();
            disks.put(id, d);
            DiskStorage.markDiskAllocated();
        }
        return d;
    }

    /** Recomputes used space and equipment counts after a /reload, in case the golem_logix:not_gear tag changed. */
    public void recount() {
        for (Disk disk : disks.values()) {
            long sum = 0;
            int gear = 0;
            for (Map.Entry<ItemKey, Integer> e : disk.items.entrySet()) {
                int c = e.getValue();
                int cost = Gear.cost(e.getKey().stack());
                sum += (long) c * cost;
                if (cost > 1) {
                    gear += c;
                }
            }
            disk.storedItems = sum;
            disk.gearItems = gear;
            disk.itemEpoch++;
        }
        DiskStorage.markItemsMutated();
    }

    // ------------------------------------------------------------------ NBT

    public static DiskStore load(CompoundTag tag, HolderLookup.Provider provider) {
        DiskStore store = new DiskStore();
        ListTag list = tag.getList("Disks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            if (!t.hasUUID("Id")) {
                continue;
            }
            UUID id = t.getUUID("Id");
            Disk disk = new Disk();

            ListTag items = t.getList("Items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) {
                CompoundTag it = items.getCompound(j);
                ItemStack stack = ItemStack.parse(provider, it.getCompound("Item")).orElse(ItemStack.EMPTY);
                int count = it.getInt("Count");
                if (!stack.isEmpty() && count > 0) {
                    disk.items.merge(ItemKey.of(stack), count, Integer::sum);
                    int cost = Gear.cost(stack);
                    disk.storedItems += (long) count * cost;
                    if (cost > 1) {
                        disk.gearItems += count;
                    }
                }
            }
            ListTag fluids = t.getList("Fluids", Tag.TAG_COMPOUND);
            for (int j = 0; j < fluids.size(); j++) {
                FluidStack.parse(provider, fluids.getCompound(j)).ifPresent(f -> {
                    if (!f.isEmpty()) {
                        disk.fluids.add(f);
                        disk.storedFluids += f.getAmount();
                    }
                });
            }
            if (!disk.isEmpty()) {
                store.disks.put(id, disk);
            }
        }
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        int encodedCount = 0;
        for (Map.Entry<UUID, Disk> e : disks.entrySet()) {
            Disk disk = e.getValue();
            if (disk.isEmpty()) {
                disk.cachedTag = null;
                continue;
            }
            if (disk.cachedTag != null
                    && disk.cachedProvider == provider
                    && disk.cachedItemEpoch == disk.itemEpoch
                    && disk.cachedFluidEpoch == disk.fluidEpoch) {
                list.add(disk.cachedTag.copy());
                continue;
            }
            encodedCount++;
            CompoundTag t = new CompoundTag();
            t.put("Id", NbtUtils.createUUID(e.getKey()));
            ListTag items = new ListTag();
            for (Map.Entry<ItemKey, Integer> it : disk.items.entrySet()) {
                try {
                    ItemStack one = it.getKey().toStack(1);
                    if (one.isEmpty()) {
                        continue;
                    }
                    Tag encoded = one.save(provider);
                    CompoundTag c = new CompoundTag();
                    c.put("Item", encoded);
                    c.putInt("Count", it.getValue());
                    items.add(c);
                } catch (Exception ex) {
                    GolemLogixMod.LOGGER.error("Failed to save item {} (x{}) on disk {}; skipping entry",
                            it.getKey().stack().getItem(), it.getValue(), e.getKey(), ex);
                }
            }
            t.put("Items", items);
            ListTag fluids = new ListTag();
            for (FluidStack f : disk.fluids) {
                try {
                    if (f.isEmpty()) {
                        continue;
                    }
                    fluids.add(f.save(provider));
                } catch (Exception ex) {
                    GolemLogixMod.LOGGER.error("Failed to save fluid {} ({} mB) on disk {}; skipping entry",
                            f.getFluid(), f.getAmount(), e.getKey(), ex);
                }
            }
            t.put("Fluids", fluids);
            if (!items.isEmpty() || !fluids.isEmpty()) {
                disk.cachedTag = t.copy();
                disk.cachedItemEpoch = disk.itemEpoch;
                disk.cachedFluidEpoch = disk.fluidEpoch;
                disk.cachedProvider = provider;
                list.add(t);
            } else {
                disk.cachedTag = null;
            }
        }
        lastSaveEncodedDisks = encodedCount;
        tag.put("Disks", list);
        return tag;
    }
}
