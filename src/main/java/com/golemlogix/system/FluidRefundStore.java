package com.golemlogix.system;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.crafting.CraftingJob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent fallback ledger for unreturned crafting fluids and compact overflow items rescued when a CPU or
 * Atlas Core is broken while disconnected, full, or unloaded; drained back into the owning network (or a verified
 * replacement core at the retired core's position) as soon as an Atlas Core ticks online.
 */
public final class FluidRefundStore extends SavedData {
    private static final int MAX_RETIRED_CORES = 512;
    private static final int MAX_CORE_SUCCESSORS = 512;
    private static final int MAX_SUCCESSOR_HOPS = 16;

    private record ServerCache(MinecraftServer server, FluidRefundStore store) {
    }

    private static final class Entry {
        @Nullable
        final UUID coreId;
        @Nullable
        final GlobalPos pos;
        final Map<ItemKey, Long> fluids = new LinkedHashMap<>();
        final Map<ItemKey, Long> items = new LinkedHashMap<>();

        Entry(@Nullable UUID coreId, @Nullable GlobalPos pos) {
            this.coreId = coreId;
            this.pos = pos;
        }

        boolean isEmpty() {
            return fluids.isEmpty() && items.isEmpty();
        }
    }

    private static volatile ServerCache serverCache;

    private static final SavedDataType<FluidRefundStore> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "fluid_refunds"),
            level -> new FluidRefundStore(),
            level -> {
                HolderLookup.Provider registries = ServerLifecycleHooks.getCurrentServer().registryAccess();
                return CompoundTag.CODEC.xmap(tag -> load(tag, registries), store -> store.save(new CompoundTag(), registries));
            });

    private final List<Entry> entries = new ArrayList<>();
    /** Persisted tombstones (oldCoreId -> brokenCorePos) proving a core was removed so a replacement core at that exact pos can inherit. */
    private final Map<UUID, GlobalPos> retiredCores = new LinkedHashMap<>();
    /** Persisted verified replacement lineage (oldCoreId -> newCoreId) so delayed/staggered refunds and multi-hop replacements resolve cleanly. */
    private final Map<UUID, UUID> coreSuccessors = new LinkedHashMap<>();

    private FluidRefundStore() {
    }

    static void forgetCachedServer() {
        serverCache = null;
    }

    public static FluidRefundStore get(MinecraftServer server) {
        ServerCache cached = serverCache;
        if (cached != null && cached.server() == server) {
            return cached.store();
        }
        FluidRefundStore store = server.getDataStorage().computeIfAbsent(TYPE);
        serverCache = new ServerCache(server, store);
        return store;
    }

    /** Records a broken Atlas Core's last world position so a replacement core on that exact spot can inherit its refunds. */
    public static void recordRetiredCore(ServerLevel level, @Nullable UUID coreId, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null || coreId == null) {
            return;
        }
        FluidRefundStore store = get(server);
        GlobalPos brokenPos = GlobalPos.of(level.dimension(), pos.immutable());
        GlobalPos prev = store.retiredCores.put(coreId, brokenPos);
        boolean clearedOldEdge = store.coreSuccessors.remove(coreId) != null;
        if (!brokenPos.equals(prev) || clearedOldEdge) {
            if (store.retiredCores.size() > MAX_RETIRED_CORES) {
                trimRetiredCores(store);
            }
            store.setDirty();
        }
    }

    /** Clears any retired tombstone and outgoing successor edge when an Atlas Core with {@code coreId} loads live back into the world. */
    public static void clearRetiredCore(ServerLevel level, @Nullable UUID coreId) {
        MinecraftServer server = level.getServer();
        if (server == null || coreId == null) {
            return;
        }
        FluidRefundStore store = get(server);
        boolean changed = store.retiredCores.remove(coreId) != null;
        changed |= store.coreSuccessors.remove(coreId) != null;
        if (changed) {
            store.setDirty();
        }
    }

    /**
     * Resolves {@code ownerId} through verified replacement lineage ({@link #coreSuccessors}) and any retired core
     * tombstone currently occupied by a live {@link AtlasCoreBlockEntity} at the exact retired {@link GlobalPos}.
     */
    public static UUID resolveEffectiveOwner(@Nullable MinecraftServer server, UUID ownerId) {
        if (server == null) {
            return ownerId;
        }
        FluidRefundStore store = get(server);
        UUID cur = ownerId;
        Set<UUID> visited = null;
        for (int hop = 0; hop < MAX_SUCCESSOR_HOPS; hop++) {
            if (AtlasCoreBlockEntity.findLive(cur) != null) {
                return cur;
            }
            UUID next = store.coreSuccessors.get(cur);
            if (next == null) {
                GlobalPos retiredPos = store.retiredCores.get(cur);
                if (retiredPos != null) {
                    ServerLevel retiredLevel = server.getLevel(retiredPos.dimension());
                    if (retiredLevel != null && retiredLevel.isLoaded(retiredPos.pos())
                            && retiredLevel.getBlockEntity(retiredPos.pos()) instanceof AtlasCoreBlockEntity liveAtPos
                            && !liveAtPos.isRemoved() && !liveAtPos.id().equals(cur)) {
                        next = liveAtPos.id();
                        recordSuccessor(store, cur, next);
                    }
                }
            }
            if (next == null || next.equals(cur)) {
                break;
            }
            if (visited == null) {
                visited = new HashSet<>(4);
                visited.add(cur);
            }
            if (!visited.add(next)) {
                break;
            }
            cur = next;
        }
        return cur;
    }

    /**
     * True iff {@code candidate} is a live, non-removed Atlas Core authorized for a job owned by {@code jobCoreId}
     * (either the exact original core, a verified replacement successor, or a legacy unowned job with null {@code jobCoreId}).
     */
    public static boolean isAuthorizedOwner(@Nullable Level level, @Nullable UUID jobCoreId,
                                            @Nullable AtlasCoreBlockEntity candidate) {
        if (candidate == null || candidate.isRemoved()) {
            return false;
        }
        if (jobCoreId == null) {
            return true;
        }
        UUID candidateId = candidate.id();
        if (jobCoreId.equals(candidateId)) {
            return true;
        }
        MinecraftServer server = level != null ? level.getServer() : null;
        if (server == null) {
            return false;
        }
        return candidateId.equals(resolveEffectiveOwner(server, jobCoreId));
    }

    private static void recordSuccessor(FluidRefundStore store, UUID oldId, UUID newId) {
        if (oldId.equals(newId)) {
            return;
        }
        UUID walk = newId;
        for (int hop = 0; hop < MAX_SUCCESSOR_HOPS && walk != null; hop++) {
            if (walk.equals(oldId)) {
                return;
            }
            walk = store.coreSuccessors.get(walk);
        }
        boolean removedRetired = store.retiredCores.remove(oldId) != null;
        UUID prev = store.coreSuccessors.put(oldId, newId);
        if (removedRetired || !newId.equals(prev)) {
            if (store.coreSuccessors.size() > MAX_CORE_SUCCESSORS) {
                trimCoreSuccessors(store);
            }
            store.setDirty();
        }
    }

    private static void promoteRetiredAt(FluidRefundStore store, GlobalPos corePos, UUID liveCoreId) {
        if (store.retiredCores.isEmpty()) {
            return;
        }
        List<UUID> promoted = null;
        for (Map.Entry<UUID, GlobalPos> r : store.retiredCores.entrySet()) {
            UUID oldId = r.getKey();
            if (!oldId.equals(liveCoreId) && corePos.equals(r.getValue())
                    && AtlasCoreBlockEntity.findLive(oldId) == null) {
                if (promoted == null) {
                    promoted = new ArrayList<>(1);
                }
                promoted.add(oldId);
            }
        }
        if (promoted != null) {
            for (UUID oldId : promoted) {
                recordSuccessor(store, oldId, liveCoreId);
            }
        }
    }

    private static Set<UUID> referencedCoreIds(FluidRefundStore store) {
        Set<UUID> referenced = new HashSet<>();
        for (Entry e : store.entries) {
            UUID cur = e.coreId;
            for (int hop = 0; hop < MAX_SUCCESSOR_HOPS && cur != null; hop++) {
                if (!referenced.add(cur)) {
                    break;
                }
                cur = store.coreSuccessors.get(cur);
            }
        }
        return referenced;
    }

    private static void trimRetiredCores(FluidRefundStore store) {
        Set<UUID> referenced = referencedCoreIds(store);
        Iterator<UUID> it = store.retiredCores.keySet().iterator();
        while (store.retiredCores.size() > MAX_RETIRED_CORES && it.hasNext()) {
            if (!referenced.contains(it.next())) {
                it.remove();
            }
        }
    }

    private static void trimCoreSuccessors(FluidRefundStore store) {
        Set<UUID> referenced = referencedCoreIds(store);
        Iterator<UUID> it = store.coreSuccessors.keySet().iterator();
        while (store.coreSuccessors.size() > MAX_CORE_SUCCESSORS && it.hasNext()) {
            if (!referenced.contains(it.next())) {
                it.remove();
            }
        }
    }

    /** Records unreturned non-cryo fluids until the owning Atlas Core (or verified replacement) can claim them. */
    public static void record(ServerLevel level, @Nullable UUID coreId, @Nullable BlockPos pos, Map<ItemKey, Long> fluids) {
        record(level, coreId, pos, fluids, null);
    }

    /** Records unreturned non-cryo fluids and/or compact overflow items until the owning Atlas Core can claim them. */
    public static void record(ServerLevel level, @Nullable UUID coreId, @Nullable BlockPos pos,
                              @Nullable Map<ItemKey, Long> fluids, @Nullable Map<ItemKey, Long> items) {
        MinecraftServer server = level.getServer();
        boolean hasFluids = fluids != null && !fluids.isEmpty();
        boolean hasItems = items != null && !items.isEmpty();
        if (server == null || (!hasFluids && !hasItems)) {
            return;
        }
        GlobalPos anchor = pos == null ? null : GlobalPos.of(level.dimension(), pos.immutable());
        FluidRefundStore store = get(server);
        Entry target = null;
        for (Entry e : store.entries) {
            if ((coreId != null && coreId.equals(e.coreId))
                    || (coreId == null && e.coreId == null && anchor != null && anchor.equals(e.pos))) {
                target = e;
                break;
            }
        }
        if (target == null) {
            target = new Entry(coreId, anchor);
            store.entries.add(target);
        }
        boolean added = false;
        if (hasFluids) {
            for (Map.Entry<ItemKey, Long> f : fluids.entrySet()) {
                long amt = f.getValue();
                if (amt > 0 && Ingredients.isFluid(f.getKey()) && !CraftingJob.isCryo(f.getKey())) {
                    target.fluids.merge(f.getKey(), amt, Long::sum);
                    added = true;
                }
            }
        }
        if (hasItems) {
            for (Map.Entry<ItemKey, Long> it : items.entrySet()) {
                long amt = it.getValue();
                if (amt > 0 && !Ingredients.isFluid(it.getKey())) {
                    target.items.merge(it.getKey(), amt, Long::sum);
                    added = true;
                }
            }
        }
        if (added) {
            store.setDirty();
        } else if (target.isEmpty()) {
            store.entries.remove(target);
        }
    }

    /**
     * Promotes any retired core at {@code core}'s exact {@link GlobalPos} into persisted successor lineage, then
     * transfers entries owned by {@code core}, resolved to {@code core} via verified replacement lineage, or legacy
     * unowned entries touching {@code net}, into {@code core}'s pending buffers.
     */
    public static void claimFor(AtlasCoreBlockEntity core, GolemNetwork net) {
        if (!(core.getLevel() instanceof ServerLevel sl) || sl.getServer() == null) {
            return;
        }
        MinecraftServer server = sl.getServer();
        FluidRefundStore store = get(server);
        if (store.entries.isEmpty() && store.retiredCores.isEmpty()) {
            return;
        }
        UUID coreId = core.id();
        GlobalPos corePos = GlobalPos.of(sl.dimension(), core.getBlockPos().immutable());
        promoteRetiredAt(store, corePos, coreId);
        if (store.entries.isEmpty()) {
            return;
        }
        boolean changed = false;
        Iterator<Entry> it = store.entries.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            boolean claim;
            if (e.coreId != null) {
                claim = coreId.equals(e.coreId)
                        || coreId.equals(resolveEffectiveOwner(server, e.coreId));
            } else {
                claim = matchesLegacyPosition(e, net);
            }
            if (claim) {
                if (!e.fluids.isEmpty()) {
                    core.addPendingFluids(e.fluids);
                }
                if (!e.items.isEmpty()) {
                    core.addPendingItems(e.items);
                }
                it.remove();
                changed = true;
            }
        }
        if (changed) {
            store.setDirty();
        }
    }

    private static boolean matchesLegacyPosition(Entry entry, GolemNetwork net) {
        if (entry.pos == null) {
            return false;
        }
        MinecraftServer server = net.level().getServer();
        ServerLevel entryLevel = server != null ? server.getLevel(entry.pos.dimension()) : null;
        if (entryLevel == null) {
            return false;
        }
        BlockPos p = entry.pos.pos();
        if (net.contains(entryLevel, p)) {
            return true;
        }
        for (Direction d : Direction.values()) {
            if (net.contains(entryLevel, p.relative(d))) {
                return true;
            }
        }
        return false;
    }

    /** Replaces this live store's in-memory state from a serialized tag (used by persistence round-trip tests). */
    public void reloadFrom(CompoundTag tag, HolderLookup.Provider registries) {
        FluidRefundStore loaded = load(tag, registries);
        entries.clear();
        entries.addAll(loaded.entries);
        retiredCores.clear();
        retiredCores.putAll(loaded.retiredCores);
        coreSuccessors.clear();
        coreSuccessors.putAll(loaded.coreSuccessors);
        setDirty();
    }

    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry e : entries) {
            if (e.isEmpty()) {
                continue;
            }
            CompoundTag t = new CompoundTag();
            if (e.coreId != null) {
                t.store("CoreId", UUIDUtil.CODEC, e.coreId);
            }
            if (e.pos != null) {
                t.putLong("Pos", e.pos.pos().asLong());
                t.putString("Dim", e.pos.dimension().identifier().toString());
            }
            if (!e.fluids.isEmpty()) {
                t.put("Fluids", CraftingJob.saveKeyMap(e.fluids, registries));
            }
            if (!e.items.isEmpty()) {
                t.put("Items", CraftingJob.saveKeyMap(e.items, registries));
            }
            list.add(t);
        }
        tag.put("Entries", list);
        if (!retiredCores.isEmpty()) {
            ListTag retired = new ListTag();
            for (Map.Entry<UUID, GlobalPos> r : retiredCores.entrySet()) {
                CompoundTag t = new CompoundTag();
                t.store("CoreId", UUIDUtil.CODEC, r.getKey());
                t.putLong("Pos", r.getValue().pos().asLong());
                t.putString("Dim", r.getValue().dimension().identifier().toString());
                retired.add(t);
            }
            tag.put("RetiredCores", retired);
        }
        if (!coreSuccessors.isEmpty()) {
            ListTag successors = new ListTag();
            for (Map.Entry<UUID, UUID> s : coreSuccessors.entrySet()) {
                CompoundTag t = new CompoundTag();
                t.store("OldCoreId", UUIDUtil.CODEC, s.getKey());
                t.store("NewCoreId", UUIDUtil.CODEC, s.getValue());
                successors.add(t);
            }
            tag.put("CoreSuccessors", successors);
        }
        return tag;
    }

    public static FluidRefundStore load(CompoundTag tag, HolderLookup.Provider registries) {
        FluidRefundStore store = new FluidRefundStore();
        ListTag list = tag.getListOrEmpty("Entries");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompoundOrEmpty(i);
            UUID coreId = t.read("CoreId", UUIDUtil.CODEC).orElse(null);
            GlobalPos pos = readGlobalPos(t);
            Entry e = new Entry(coreId, pos);
            CraftingJob.loadKeyMap(t.getListOrEmpty("Fluids"), e.fluids, registries);
            CraftingJob.loadKeyMap(t.getListOrEmpty("Items"), e.items, registries);
            if (!e.isEmpty()) {
                store.entries.add(e);
            }
        }
        ListTag retired = tag.getListOrEmpty("RetiredCores");
        for (int i = 0; i < retired.size(); i++) {
            CompoundTag t = retired.getCompoundOrEmpty(i);
            UUID coreId = t.read("CoreId", UUIDUtil.CODEC).orElse(null);
            GlobalPos pos = readGlobalPos(t);
            if (coreId != null && pos != null) {
                store.retiredCores.put(coreId, pos);
            }
        }
        ListTag successors = tag.getListOrEmpty("CoreSuccessors");
        for (int i = 0; i < successors.size(); i++) {
            CompoundTag t = successors.getCompoundOrEmpty(i);
            UUID oldId = t.read("OldCoreId", UUIDUtil.CODEC).orElse(null);
            UUID newId = t.read("NewCoreId", UUIDUtil.CODEC).orElse(null);
            if (oldId != null && newId != null && !oldId.equals(newId)) {
                store.coreSuccessors.put(oldId, newId);
            }
        }
        return store;
    }

    @Nullable
    private static GlobalPos readGlobalPos(CompoundTag t) {
        if (!t.contains("Pos")) {
            return null;
        }
        Identifier dimId = Identifier.tryParse(t.getStringOr("Dim", ""));
        if (dimId == null) {
            return null;
        }
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, dimId);
        return GlobalPos.of(dim, BlockPos.of(t.getLongOr("Pos", 0L)));
    }
}
