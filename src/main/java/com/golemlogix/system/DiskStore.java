package com.golemlogix.system;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.config.GolemConfig;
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
import java.lang.ref.SoftReference;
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
        /** Raw entries whose item or fluid could not be decoded (for example from a temporarily removed mod). */
        public final List<CompoundTag> unknownItems = new ArrayList<>(0);
        public final List<CompoundTag> unknownFluids = new ArrayList<>(0);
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

        /** Clean-disk serialized NBT cache for {@link DiskStore#save}; soft-referenced so GC can reclaim under pressure. */
        @Nullable
        transient SoftReference<CompoundTag> cachedTag;
        transient long cachedItemEpoch = Long.MIN_VALUE;
        transient long cachedFluidEpoch = Long.MIN_VALUE;
        @Nullable
        transient HolderLookup.Provider cachedProvider;

        public boolean isEmpty() {
            return items.isEmpty() && fluids.isEmpty() && unknownItems.isEmpty() && unknownFluids.isEmpty();
        }

        public boolean hasUnknown() {
            return !unknownItems.isEmpty() || !unknownFluids.isEmpty();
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

        @Nullable
        CompoundTag getCachedTag() {
            SoftReference<CompoundTag> ref = cachedTag;
            return ref != null ? ref.get() : null;
        }

        boolean hasCachedTag() {
            SoftReference<?> ref = cachedTag;
            return ref != null && ref.get() != null;
        }

        boolean hasFluidIndex() {
            return fluidIndex != null;
        }
    }

    private record ServerCache(MinecraftServer server, DiskStore store) {
    }

    private final Map<UUID, Disk> disks = new HashMap<>();
    private static volatile ServerCache serverCache;
    private static volatile boolean verifySaveCacheForTest;
    /** Diagnostic counter: how many dirty disks ran codec encoding on the most recent {@link #save} call. */
    private int lastSaveEncodedDisks;
    /** Diagnostic counter: how many cache-hit disks differed from a fresh encode when verification was enabled. */
    private int lastSaveCacheMismatches;

    public int lastSaveEncodedDisks() {
        return lastSaveEncodedDisks;
    }

    public int lastSaveCacheMismatches() {
        return lastSaveCacheMismatches;
    }

    public static void setVerifySaveCacheForTest(boolean enabled) {
        verifySaveCacheForTest = enabled;
    }

    private static boolean shouldVerifySaveCache() {
        if (verifySaveCacheForTest) {
            return true;
        }
        try {
            return GolemConfig.SPEC.isLoaded() && GolemConfig.VERIFY_DISK_SAVE_CACHE.get();
        } catch (Exception ignored) {
            return false;
        }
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
                int count = it.getInt("Count");
                if (count <= 0) {
                    continue;
                }
                CompoundTag rawItem = it.getCompound("Item");
                ItemStack stack = ItemStack.parse(provider, rawItem).orElse(ItemStack.EMPTY);
                if (!stack.isEmpty()) {
                    disk.items.merge(ItemKey.of(stack), count, Integer::sum);
                    int cost = Gear.cost(stack);
                    disk.storedItems += (long) count * cost;
                    if (cost > 1) {
                        disk.gearItems += count;
                    }
                } else if (!rawItem.isEmpty() && !"minecraft:air".equals(rawItem.getString("id"))) {
                    disk.unknownItems.add(it.copy());
                }
            }
            ListTag fluids = t.getList("Fluids", Tag.TAG_COMPOUND);
            for (int j = 0; j < fluids.size(); j++) {
                CompoundTag fl = fluids.getCompound(j);
                var parsed = FluidStack.parse(provider, fl);
                if (parsed.isPresent()) {
                    FluidStack f = parsed.get();
                    if (!f.isEmpty()) {
                        disk.fluids.add(f);
                        disk.storedFluids += f.getAmount();
                    }
                } else if (!fl.isEmpty()) {
                    int rawAmt = fl.contains("amount", Tag.TAG_ANY_NUMERIC) ? fl.getInt("amount")
                            : (fl.contains("Amount", Tag.TAG_ANY_NUMERIC) ? fl.getInt("Amount") : 1);
                    String rawId = fl.contains("id", Tag.TAG_STRING) ? fl.getString("id") : fl.getString("FluidName");
                    if (rawAmt > 0 && !"minecraft:empty".equals(rawId)) {
                        disk.unknownFluids.add(fl.copy());
                    }
                }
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
        int mismatches = 0;
        boolean verify = shouldVerifySaveCache();
        for (Map.Entry<UUID, Disk> e : disks.entrySet()) {
            Disk disk = e.getValue();
            if (disk.isEmpty()) {
                disk.cachedTag = null;
                continue;
            }
            CompoundTag cached = disk.getCachedTag();
            if (cached != null
                    && disk.cachedProvider == provider
                    && disk.cachedItemEpoch == disk.itemEpoch
                    && disk.cachedFluidEpoch == disk.fluidEpoch) {
                if (verify) {
                    CompoundTag fresh = encodeDisk(e.getKey(), disk, provider);
                    if (fresh == null || !cached.equals(fresh)) {
                        mismatches++;
                        GolemLogixMod.LOGGER.error(
                                "DiskStore save cache mismatch for disk {} (itemEpoch={}, fluidEpoch={}); emitting fresh tag",
                                e.getKey(), disk.itemEpoch, disk.fluidEpoch);
                        if (fresh != null) {
                            disk.cachedTag = new SoftReference<>(fresh.copy());
                            list.add(fresh);
                        } else {
                            disk.cachedTag = null;
                        }
                        continue;
                    }
                }
                list.add(cached.copy());
                continue;
            }
            encodedCount++;
            CompoundTag t = encodeDisk(e.getKey(), disk, provider);
            if (t != null) {
                disk.cachedTag = new SoftReference<>(t.copy());
                disk.cachedItemEpoch = disk.itemEpoch;
                disk.cachedFluidEpoch = disk.fluidEpoch;
                disk.cachedProvider = provider;
                list.add(t);
            } else {
                disk.cachedTag = null;
            }
        }
        lastSaveEncodedDisks = encodedCount;
        lastSaveCacheMismatches = mismatches;
        tag.put("Disks", list);
        return tag;
    }

    @Nullable
    private static CompoundTag encodeDisk(UUID id, Disk disk, HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        t.put("Id", NbtUtils.createUUID(id));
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
                        it.getKey().stack().getItem(), it.getValue(), id, ex);
            }
        }
        for (CompoundTag raw : disk.unknownItems) {
            items.add(raw.copy());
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
                        f.getFluid(), f.getAmount(), id, ex);
            }
        }
        for (CompoundTag raw : disk.unknownFluids) {
            fluids.add(raw.copy());
        }
        t.put("Fluids", fluids);
        return (!items.isEmpty() || !fluids.isEmpty()) ? t : null;
    }
}
