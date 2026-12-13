package com.golemlogix.system;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.config.GolemConfig;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import javax.annotation.Nullable;
import java.io.IOException;
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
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
        public long itemEpoch;
        public long fluidEpoch;

        /** Optional O(1) fluid lookup index built lazily when a disk exceeds 16 fluid types (keeps {@link #fluids} order intact). */
        @Nullable
        transient Object2IntOpenHashMap<FluidResource> fluidIndex;
        transient long fluidIndexEpoch = Long.MIN_VALUE;

        /** Clean-disk serialized NBT cache for {@link DiskStore#save}; SoftReference so GC can reclaim under memory pressure with zero data loss. */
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
            Object2IntOpenHashMap<FluidResource> map = ensureFluidIndex();
            return map.getInt(FluidResource.of(fluid));
        }

        Object2IntOpenHashMap<FluidResource> ensureFluidIndex() {
            if (fluidIndex == null || fluidIndexEpoch != fluidEpoch) {
                Object2IntOpenHashMap<FluidResource> map = new Object2IntOpenHashMap<>(Math.max(32, fluids.size() * 2));
                map.defaultReturnValue(-1);
                for (int i = 0, n = fluids.size(); i < n; i++) {
                    FluidStack f = fluids.get(i);
                    if (!f.isEmpty()) {
                        map.putIfAbsent(FluidResource.of(f), i);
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
            return cachedTag != null && cachedTag.get() != null;
        }

        public void clearCachedTag() {
            if (cachedTag != null) {
                cachedTag.clear();
            }
            cachedTag = null;
        }

        boolean hasFluidIndex() {
            return fluidIndex != null;
        }

        static void recountAll(Iterable<Disk> disks) {
            for (Disk disk : disks) {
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
    }

    private record ServerCache(MinecraftServer server, DiskStore store) {}

    private final Map<UUID, Disk> disks = new HashMap<>();
    private static volatile ServerCache serverCache;
    private static volatile boolean verifySaveCacheForTest;
    /** Diagnostic counter: how many dirty disks ran codec encoding on the most recent {@link #save} call. */
    private int lastSaveEncodedDisks;
    /** Diagnostic counter: how many cached disks mismatched fresh encoding on the most recent verified {@link #save} call. */
    private int lastSaveCacheMismatches;

    public int lastSaveEncodedDisks() {
        return lastSaveEncodedDisks;
    }

    public int lastSaveCacheMismatches() {
        return lastSaveCacheMismatches;
    }

    /** Test hook to force save-cache verification without mutating ModConfigSpec. */
    public static void setVerifySaveCacheForTest(boolean enabled) {
        verifySaveCacheForTest = enabled;
    }

    private static boolean shouldVerifySaveCache() {
        return verifySaveCacheForTest
                || (GolemConfig.SPEC.isLoaded() && GolemConfig.VERIFY_DISK_SAVE_CACHE.get());
    }

    /** Saved as one compound (the format of 1.21.1, now in data/golem_logix/disks.dat) through the server's registries. */
    private static final SavedDataType<DiskStore> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "disks"),
            level -> fromLegacyFile(),
            level -> {
                HolderLookup.Provider registries = registries();
                return CompoundTag.CODEC.xmap(tag -> load(tag, registries), store -> store.save(new CompoundTag(), registries));
            });

    public static DiskStore get(MinecraftServer server) {
        ServerCache cached = serverCache;
        if (cached != null && cached.server() == server) {
            return cached.store();
        }
        DiskStore store = server.getDataStorage().computeIfAbsent(TYPE);
        serverCache = new ServerCache(server, store);
        return store;
    }

    static void forgetCachedServer() {
        serverCache = null;
    }

    private static HolderLookup.Provider registries() {
        return ServerLifecycleHooks.getCurrentServer().registryAccess();
    }

    /** A world from 1.21.1 kept its disks in data/golem_logix_disks.dat: they move to the new file on the next save. */
    private static DiskStore fromLegacyFile() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            Path old = server.getWorldPath(LevelResource.DATA).resolve(NAME + ".dat");
            if (Files.isRegularFile(old)) {
                try {
                    CompoundTag root = NbtIo.readCompressed(old, NbtAccounter.unlimitedHeap());
                    DiskStore store = load(root.getCompoundOrEmpty("data"), server.registryAccess());
                    store.setDirty();
                    GolemLogixMod.LOGGER.info("Golem Logix: moved {} disks from {}", store.disks.size(), old.getFileName());
                    return store;
                } catch (IOException | RuntimeException e) {
                    GolemLogixMod.LOGGER.warn("Golem Logix: could not read the old disk file {}", old, e);
                }
            }
        }
        return new DiskStore();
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
        Disk.recountAll(disks.values());
    }

    // ------------------------------------------------------------------ NBT

    public static DiskStore load(CompoundTag tag, HolderLookup.Provider provider) {
        DiskStore store = new DiskStore();
        ListTag list = tag.getListOrEmpty("Disks");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompoundOrEmpty(i);
            UUID id = t.read("Id", UUIDUtil.CODEC).orElse(null);
            if (id == null) {
                continue;
            }
            Disk disk = new Disk();

            ListTag items = t.getListOrEmpty("Items");
            for (int j = 0; j < items.size(); j++) {
                CompoundTag it = items.getCompoundOrEmpty(j);
                int count = it.getIntOr("Count", 0);
                if (count <= 0) {
                    continue;
                }
                CompoundTag rawItem = it.getCompoundOrEmpty("Item");
                ItemStack stack = NbtBridge.loadItem(provider, rawItem).orElse(ItemStack.EMPTY);
                if (!stack.isEmpty()) {
                    disk.items.merge(ItemKey.of(stack), count, Integer::sum);
                    int cost = Gear.cost(stack);
                    disk.storedItems += (long) count * cost;
                    if (cost > 1) {
                        disk.gearItems += count;
                    }
                } else if (!rawItem.isEmpty() && !"minecraft:air".equals(rawItem.getStringOr("id", ""))) {
                    disk.unknownItems.add(it.copy());
                }
            }
            ListTag fluids = t.getListOrEmpty("Fluids");
            for (int j = 0; j < fluids.size(); j++) {
                CompoundTag fl = fluids.getCompoundOrEmpty(j);
                var parsed = NbtBridge.loadFluid(provider, fl);
                if (parsed.isPresent()) {
                    FluidStack f = parsed.get();
                    if (!f.isEmpty()) {
                        disk.fluids.add(f);
                        disk.storedFluids += f.getAmount();
                    }
                } else if (!fl.isEmpty()
                        && fl.getIntOr("amount", fl.getIntOr("Amount", 1)) > 0
                        && !"minecraft:empty".equals(fl.getStringOr("id", fl.getStringOr("FluidName", "")))) {
                    disk.unknownFluids.add(fl.copy());
                }
            }
            if (!disk.isEmpty()) {
                store.disks.put(id, disk);
            }
        }
        return store;
    }

    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        RegistryOps<Tag> ops = null;
        ListTag list = new ListTag();
        boolean verify = shouldVerifySaveCache();
        int encodedCount = 0;
        int mismatches = 0;
        for (Map.Entry<UUID, Disk> e : disks.entrySet()) {
            Disk disk = e.getValue();
            if (disk.isEmpty()) {
                disk.cachedTag = null;
                continue;
            }
            CompoundTag cached = disk.cachedTag != null ? disk.cachedTag.get() : null;
            if (cached != null
                    && disk.cachedProvider == provider
                    && disk.cachedItemEpoch == disk.itemEpoch
                    && disk.cachedFluidEpoch == disk.fluidEpoch) {
                if (verify) {
                    if (ops == null) {
                        ops = provider.createSerializationContext(NbtOps.INSTANCE);
                    }
                    CompoundTag fresh = encodeDisk(e.getKey(), disk, ops);
                    if (!cached.equals(fresh)) {
                        mismatches++;
                        GolemLogixMod.LOGGER.error(
                                "Golem Logix: DiskStore save cache mismatch on disk {} (emitting fresh encode)", e.getKey());
                        disk.cachedTag = new SoftReference<>(fresh.copy());
                    }
                    list.add(fresh);
                } else {
                    list.add(cached.copy());
                }
                continue;
            }
            if (ops == null) {
                ops = provider.createSerializationContext(NbtOps.INSTANCE);
            }
            encodedCount++;
            CompoundTag t = encodeDisk(e.getKey(), disk, ops);
            disk.cachedTag = new SoftReference<>(t.copy());
            disk.cachedItemEpoch = disk.itemEpoch;
            disk.cachedFluidEpoch = disk.fluidEpoch;
            disk.cachedProvider = provider;
            list.add(t);
        }
        lastSaveEncodedDisks = encodedCount;
        lastSaveCacheMismatches = mismatches;
        tag.put("Disks", list);
        return tag;
    }

    private static CompoundTag encodeDisk(UUID id, Disk disk, RegistryOps<Tag> ops) {
        CompoundTag t = new CompoundTag();
        t.store("Id", UUIDUtil.CODEC, id);
        ListTag items = new ListTag();
        for (Map.Entry<ItemKey, Integer> it : disk.items.entrySet()) {
            try {
                ItemStack stack = it.getKey().toStack(1);
                ItemStack.CODEC.encodeStart(ops, stack)
                        .resultOrPartial(err -> GolemLogixMod.LOGGER.error(
                                "Golem Logix: failed to save item {} on disk {}: {}", stack.getItem(), id, err))
                        .ifPresent(encoded -> {
                            CompoundTag c = new CompoundTag();
                            c.put("Item", encoded);
                            c.putInt("Count", it.getValue());
                            items.add(c);
                        });
            } catch (RuntimeException ex) {
                GolemLogixMod.LOGGER.error("Golem Logix: failed to save item on disk {}", id, ex);
            }
        }
        for (CompoundTag raw : disk.unknownItems) {
            items.add(raw.copy());
        }
        t.put("Items", items);
        ListTag fluids = new ListTag();
        for (FluidStack f : disk.fluids) {
            try {
                FluidStack.CODEC.encodeStart(ops, f)
                        .resultOrPartial(err -> GolemLogixMod.LOGGER.error(
                                "Golem Logix: failed to save fluid {} on disk {}: {}", f.getFluid(), id, err))
                        .ifPresent(fluids::add);
            } catch (RuntimeException ex) {
                GolemLogixMod.LOGGER.error("Golem Logix: failed to save fluid on disk {}", id, ex);
            }
        }
        for (CompoundTag raw : disk.unknownFluids) {
            fluids.add(raw.copy());
        }
        t.put("Fluids", fluids);
        return t;
    }
}
