package com.golemlogix.system;

import com.golemlogix.blockentity.EternalFrostResonatorBlockEntity;
import com.golemlogix.blocks.PeriscopeStorageBusBlock;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Per-level network cache, per-network/per-item storage &amp; pattern epoch tracking, chunk-boundary invalidation,
 * and end-of-tick visual refresh for {@link GolemNetwork}.
 */
final class NetworkCache {
    /** Shared invalidation flag across cross-dimension Telegraph views of the same network scan. */
    static final class InvalidationFlag {
        boolean invalidated;
    }

    /** Per-network storage mutation epochs, shared across dimensions via core anchor. */
    static final class EpochState {
        private static final int MAX_ITEM_EPOCHS = 8192;
        private static final int MAX_FLUID_EPOCHS = 2048;

        long networkEpoch;
        long bulkInsertEpoch;
        long anyExtractEpoch;
        @Nullable
        private Object2LongOpenHashMap<Item> itemInsertEpochs;
        @Nullable
        private Object2LongOpenHashMap<Fluid> fluidInsertEpochs;

        void recordBulk(long epoch) {
            networkEpoch = epoch;
            bulkInsertEpoch = epoch;
            anyExtractEpoch = epoch;
        }

        void recordItemInsert(Item item, long epoch) {
            networkEpoch = epoch;
            if (itemInsertEpochs == null) {
                itemInsertEpochs = new Object2LongOpenHashMap<>(32);
                itemInsertEpochs.defaultReturnValue(0L);
            } else if (itemInsertEpochs.size() >= MAX_ITEM_EPOCHS && !itemInsertEpochs.containsKey(item)) {
                itemInsertEpochs.clear();
                bulkInsertEpoch = epoch;
            }
            itemInsertEpochs.put(item, epoch);
        }

        void recordFluidInsert(Fluid fluid, long epoch) {
            networkEpoch = epoch;
            if (fluidInsertEpochs == null) {
                fluidInsertEpochs = new Object2LongOpenHashMap<>(8);
                fluidInsertEpochs.defaultReturnValue(0L);
            } else if (fluidInsertEpochs.size() >= MAX_FLUID_EPOCHS && !fluidInsertEpochs.containsKey(fluid)) {
                fluidInsertEpochs.clear();
                bulkInsertEpoch = epoch;
            }
            fluidInsertEpochs.put(fluid, epoch);
        }

        void recordExtract(long epoch) {
            networkEpoch = epoch;
            anyExtractEpoch = epoch;
        }

        long itemInsertEpoch(Item item) {
            long specific = itemInsertEpochs == null ? 0L : itemInsertEpochs.getLong(item);
            return Math.max(bulkInsertEpoch, specific);
        }

        long fluidInsertEpoch(Fluid fluid) {
            long specific = fluidInsertEpochs == null ? 0L : fluidInsertEpochs.getLong(fluid);
            return Math.max(bulkInsertEpoch, specific);
        }
    }

    /**
     * What is remembered for one level. The server and the client keep separate maps: in single player both run in one process, and
     * a network walked over the client's copy of the world must never serve the server.
     */
    private static final class LevelCache {
        /** Networks walked from this level, under every node of theirs in this level. */
        final Map<BlockPos, CacheEntry> byPos = new HashMap<>();
        /** Nodes and peripherals of the remembered networks in this level, with their blocks: tells a real change from a look change. */
        final Map<BlockPos, Block> known = new HashMap<>();
        /** Cached networks that have at least one node or peripheral in each chunk (for O(1) ChunkEvent.Unload/Load). */
        final Long2ObjectOpenHashMap<Set<GolemNetwork>> byChunk = new Long2ObjectOpenHashMap<>();
        /** Cached networks with a border node adjacent to each neighboring chunk (wakes immediately on ChunkEvent.Load). */
        final Long2ObjectOpenHashMap<Set<GolemNetwork>> borderNeighbors = new Long2ObjectOpenHashMap<>();
    }

    private record CacheEntry(GolemNetwork network, long time, int version) {
    }

    private static final Map<Level, LevelCache> SERVER_CACHE = new WeakHashMap<>();
    private static final Map<Level, LevelCache> CLIENT_CACHE = new WeakHashMap<>();
    /** Where nodes changed during this tick: the networks there are recomputed at the end of the tick. */
    private static final Map<Level, Set<BlockPos>> CHANGED = new WeakHashMap<>();
    /** Per-network storage epochs keyed by core anchor so cross-dimension Telegraph networks share one epoch table. */
    private static final Map<GlobalPos, EpochState> EPOCHS = new HashMap<>();
    /** Diagnostic scan counters keyed by core anchor (used by isolation tests). */
    private static final Map<GlobalPos, Long> SCANS_BY_ANCHOR = new HashMap<>();

    /**
     * Safety-net TTL for cached networks now that block changes, local device edits, and chunk load/unload events
     * invalidate affected networks immediately.
     */
    private static final int CACHE_TTL = 600;

    /** Global invalidation counter (used only for explicit clearCache / level unload / server stop / known-map overflow). */
    private static int serverVersion;
    /** Grows whenever items or fluids go into or out of any network's storage (server). */
    private static long storageEpoch;
    /** Grows whenever an Atlas Core changes power state or processChanges finishes a network rescan. */
    private static long powerOrTopologyEpoch;
    /** Raised when the punch cards of a provider or a catalog change: the remembered pattern indexes are rebuilt. */
    private static volatile int patternEpoch;
    /** Total server-side network scans executed (diagnostic / tests). */
    private static long totalServerScans;

    private NetworkCache() {
    }

    static long storageEpoch() {
        return storageEpoch;
    }

    static long powerOrTopologyEpoch() {
        return powerOrTopologyEpoch;
    }

    static void bumpPowerOrTopologyEpoch() {
        powerOrTopologyEpoch++;
    }

    static int patternEpoch() {
        return patternEpoch;
    }

    static void patternsChanged() {
        patternEpoch++;
    }

    static void clearCache() {
        serverVersion++;
        powerOrTopologyEpoch++;
    }

    static long totalServerScans() {
        return totalServerScans;
    }

    static long scanCountFor(@Nullable GlobalPos anchor) {
        return anchor == null ? 0L : SCANS_BY_ANCHOR.getOrDefault(anchor, 0L);
    }

    private static EpochState epochState(GolemNetwork net) {
        GlobalPos anchor = net.anchor();
        if (anchor != null) {
            if (EPOCHS.size() > 65536 && !EPOCHS.containsKey(anchor)) {
                EPOCHS.clear();
            }
            return EPOCHS.computeIfAbsent(anchor, k -> new EpochState());
        }
        return net.localEpochState;
    }

    static void bumpEpoch(GolemNetwork net) {
        long e = ++storageEpoch;
        EpochState state = epochState(net);
        state.recordBulk(e);
        net.networkEpoch = e;
    }

    static void recordItemInserted(GolemNetwork net, Item item) {
        long e = ++storageEpoch;
        EpochState state = epochState(net);
        state.recordItemInsert(item, e);
        net.networkEpoch = e;
    }

    static void recordFluidInserted(GolemNetwork net, Fluid fluid) {
        long e = ++storageEpoch;
        EpochState state = epochState(net);
        state.recordFluidInsert(fluid, e);
        net.networkEpoch = e;
    }

    static void recordExtracted(GolemNetwork net) {
        long e = ++storageEpoch;
        EpochState state = epochState(net);
        state.recordExtract(e);
        net.networkEpoch = e;
    }

    static long networkEpoch(GolemNetwork net) {
        GlobalPos anchor = net.anchor();
        if (anchor != null) {
            EpochState state = EPOCHS.get(anchor);
            if (state != null) {
                return state.networkEpoch;
            }
        }
        return Math.max(net.networkEpoch, net.localEpochState.networkEpoch);
    }

    static long bulkInsertEpoch(GolemNetwork net) {
        GlobalPos anchor = net.anchor();
        if (anchor != null) {
            EpochState state = EPOCHS.get(anchor);
            if (state != null) {
                return state.bulkInsertEpoch;
            }
        }
        return net.localEpochState.bulkInsertEpoch;
    }

    static long anyExtractEpoch(GolemNetwork net) {
        GlobalPos anchor = net.anchor();
        if (anchor != null) {
            EpochState state = EPOCHS.get(anchor);
            if (state != null) {
                return state.anyExtractEpoch;
            }
        }
        return net.localEpochState.anyExtractEpoch;
    }

    static long itemInsertEpoch(GolemNetwork net, Item item) {
        GlobalPos anchor = net.anchor();
        if (anchor != null) {
            EpochState state = EPOCHS.get(anchor);
            if (state != null) {
                return state.itemInsertEpoch(item);
            }
        }
        return net.localEpochState.itemInsertEpoch(item);
    }

    static long fluidInsertEpoch(GolemNetwork net, Fluid fluid) {
        GlobalPos anchor = net.anchor();
        if (anchor != null) {
            EpochState state = EPOCHS.get(anchor);
            if (state != null) {
                return state.fluidInsertEpoch(fluid);
            }
        }
        return net.localEpochState.fluidInsertEpoch(fluid);
    }

    private static LevelCache cacheOf(Level level) {
        return (level.isClientSide() ? CLIENT_CACHE : SERVER_CACHE).computeIfAbsent(level, l -> new LevelCache());
    }

    private static int versionFor(Level level) {
        return level.isClientSide() ? 0 : serverVersion;
    }

    private static long chunkKey(int cx, int cz) {
        return ((long) cx & 0xFFFFFFFFL) | (((long) cz & 0xFFFFFFFFL) << 32);
    }

    private static long chunkKey(BlockPos pos) {
        return chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
    }

    static GolemNetwork get(Level level, BlockPos start) {
        LevelCache cache = cacheOf(level);
        long now = level.getGameTime();
        CacheEntry entry = cache.byPos.get(start);
        if (entry != null && !entry.network.isInvalidated()
                && entry.version == versionFor(level) && now - entry.time < CACHE_TTL && now >= entry.time) {
            return entry.network;
        }
        return remember(level, inherit(level, entry, NetworkScanner.scan(level, start)), now);
    }

    static GolemNetwork refresh(Level level, BlockPos start) {
        CacheEntry before = cacheOf(level).byPos.get(start);
        return remember(level, inherit(level, before, NetworkScanner.scan(level, start)), level.getGameTime());
    }

    @Nullable
    static GolemNetwork aroundRemoved(Level level, BlockPos pos) {
        for (Direction d : GolemNetwork.DIRECTIONS) {
            BlockPos n = pos.relative(d);
            if (!level.isLoaded(n) || !(level.getBlockState(n).getBlock() instanceof GolemNode)) {
                continue;
            }
            GolemNetwork net = NetworkScanner.scan(level, n);
            if (net.isOnline()) {
                return net;
            }
        }
        return null;
    }

    /** Invalidates only the network(s) touching {@code pos} (or its 6 neighbors), leaving unrelated networks untouched. */
    static void invalidateAt(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        invalidateAround(level, pos);
    }

    static void nodesChanged(Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        invalidateAround(level, pos);
        CHANGED.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable());
    }

    private static void invalidateAround(Level level, BlockPos pos) {
        LevelCache cache = SERVER_CACHE.get(level);
        if (cache == null) {
            return;
        }
        invalidateEntryAt(cache, pos);
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction d : GolemNetwork.DIRECTIONS) {
            neighbor.setWithOffset(pos, d);
            invalidateEntryAt(cache, neighbor);
        }
    }

    private static void invalidateEntryAt(LevelCache cache, BlockPos pos) {
        CacheEntry entry = cache.byPos.get(pos);
        if (entry != null) {
            entry.network.invalidate();
        }
    }

    static void forgetAll() {
        OrderBackoff.forget();
        BusLoad.forget();
        CraftLoad.forget();
        DiskStore.forgetCachedServer();
        EPOCHS.clear();
        SCANS_BY_ANCHOR.clear();
        SERVER_CACHE.clear();
        CHANGED.clear();
        serverVersion++;
        powerOrTopologyEpoch++;
    }

    /**
     * LevelCache values hold GolemNetwork instances which strongly reference their Level key, so WeakHashMap alone cannot
     * collect unloaded levels. Evicting on LevelEvent.Unload prevents leaking worlds across disconnects and dimension switches.
     */
    static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof Level unloaded)) {
            return;
        }
        if (unloaded.isClientSide()) {
            CLIENT_CACHE.remove(unloaded);
        } else {
            SERVER_CACHE.remove(unloaded);
            CHANGED.remove(unloaded);
            for (LevelCache cache : SERVER_CACHE.values()) {
                cache.byPos.clear();
                cache.byChunk.clear();
                cache.borderNeighbors.clear();
            }
            serverVersion++;
            powerOrTopologyEpoch++;
        }
    }

    /** O(1) empty-chunk skip; immediately invalidates only networks spanning an unloaded chunk. */
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) {
            return;
        }
        LevelCache cache = SERVER_CACHE.get(level);
        if (cache == null || cache.byChunk.isEmpty()) {
            return;
        }
        ChunkPos cp = event.getChunk().getPos();
        int cx = cp.getMinBlockX() >> 4;
        int cz = cp.getMinBlockZ() >> 4;
        long ck = chunkKey(cx, cz);
        Set<GolemNetwork> nets = cache.byChunk.remove(ck);
        if (nets == null || nets.isEmpty()) {
            return;
        }
        Set<BlockPos> changed = null;
        for (GolemNetwork net : nets) {
            boolean wasInvalid = net.isInvalidated();
            if (!wasInvalid) {
                net.invalidate();
            }
            if (chunkKey(net.start) == ck) {
                CacheEntry cur = cache.byPos.get(net.start);
                if (cur != null && (cur.network == net || cur.network.isInvalidated())) {
                    cache.byPos.remove(net.start);
                }
            }
            boolean queuedSurvivor = wasInvalid;
            for (GolemNetwork.Node n : net.nodeList) {
                if (n.level() != level) {
                    continue;
                }
                BlockPos np = n.pos();
                pruneBorderNeighborsForNode(cache, np);
                if (chunkKey(np) == ck) {
                    CacheEntry cur = cache.byPos.get(np);
                    if (cur != null && (cur.network == net || cur.network.isInvalidated())) {
                        cache.byPos.remove(np);
                    }
                } else if (!queuedSurvivor && level.isLoaded(np)) {
                    // Queue one surviving node outside the unloading chunk so channels/lights update at end of tick
                    if (changed == null) {
                        changed = CHANGED.computeIfAbsent(level, l -> new HashSet<>());
                    }
                    changed.add(np);
                    queuedSurvivor = true;
                }
            }
        }
        pruneChunkBucket(cache.borderNeighbors, ck);
        powerOrTopologyEpoch++;
    }

    private static void pruneBorderNeighborsForNode(LevelCache cache, BlockPos pos) {
        if (cache.borderNeighbors.isEmpty()) {
            return;
        }
        int lx = pos.getX() & 15;
        int lz = pos.getZ() & 15;
        if (lx != 0 && lx != 15 && lz != 0 && lz != 15) {
            return;
        }
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        if (lx == 0) {
            pruneChunkBucket(cache.borderNeighbors, chunkKey(cx - 1, cz));
        } else if (lx == 15) {
            pruneChunkBucket(cache.borderNeighbors, chunkKey(cx + 1, cz));
        }
        if (lz == 0) {
            pruneChunkBucket(cache.borderNeighbors, chunkKey(cx, cz - 1));
        } else if (lz == 15) {
            pruneChunkBucket(cache.borderNeighbors, chunkKey(cx, cz + 1));
        }
    }

    private static void pruneChunkBucket(Long2ObjectOpenHashMap<Set<GolemNetwork>> map, long ck) {
        Set<GolemNetwork> set = map.get(ck);
        if (set != null) {
            set.removeIf(GolemNetwork::isInvalidated);
            if (set.isEmpty()) {
                map.remove(ck);
            }
        }
    }

    /** O(1) empty-chunk skip; immediately invalidates networks touching or bordering a newly loaded chunk. */
    static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) {
            return;
        }
        LevelCache cache = SERVER_CACHE.get(level);
        if (cache == null || (cache.byChunk.isEmpty() && cache.borderNeighbors.isEmpty())) {
            return;
        }
        ChunkPos cp = event.getChunk().getPos();
        int cx = cp.getMinBlockX() >> 4;
        int cz = cp.getMinBlockZ() >> 4;
        long ck = chunkKey(cx, cz);
        Set<GolemNetwork> inChunk = cache.byChunk.get(ck);
        Set<GolemNetwork> bordering = cache.borderNeighbors.get(ck);
        if ((inChunk == null || inChunk.isEmpty()) && (bordering == null || bordering.isEmpty())) {
            return;
        }
        Set<BlockPos> changed = null;
        changed = invalidateChunkSet(level, inChunk, changed);
        changed = invalidateChunkSet(level, bordering, changed);
        if (changed != null) {
            powerOrTopologyEpoch++;
        }
    }

    @Nullable
    private static Set<BlockPos> invalidateChunkSet(Level level, @Nullable Set<GolemNetwork> nets, @Nullable Set<BlockPos> changed) {
        if (nets == null || nets.isEmpty()) {
            return changed;
        }
        for (GolemNetwork net : nets) {
            if (net.isInvalidated()) {
                continue;
            }
            net.invalidate();
            for (GolemNetwork.Node n : net.nodeList) {
                if (n.level() == level && level.isLoaded(n.pos())) {
                    if (changed == null) {
                        changed = CHANGED.computeIfAbsent(level, l -> new HashSet<>());
                    }
                    changed.add(n.pos());
                    break;
                }
            }
        }
        return changed;
    }

    static void onBlockChanged(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) {
            return;
        }
        LevelCache cache = SERVER_CACHE.get(level);
        Block was = cache == null ? null : cache.known.get(pos);
        Block now;
        if (state.getBlock() instanceof GolemNode) {
            now = state.getBlock();
        } else {
            now = cache != null && peripheralCandidate(level, pos, state, cache) ? state.getBlock() : null;
        }
        if (was == now) {
            return;
        }
        // Keep what really stands there now: without it a block of the same kind put back where its kind stood before
        // (a jar taken out and set again, a pipe rebuilt) looks like no change at all and the networks stay stale for seconds
        invalidateAround(level, pos);
        if (cache != null) {
            if (now == null) {
                cache.known.remove(pos);
                cache.byPos.remove(pos);
            } else {
                cache.known.put(pos.immutable(), now);
            }
        }
        CHANGED.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable());
    }

    /** End of a server level tick: the networks where nodes changed get their channels and lights recomputed. */
    static void processChanges(Level level) {
        Set<BlockPos> changed = CHANGED.remove(level);
        if (changed == null) {
            return;
        }
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos pos : changed) {
            rescanIfNode(level, pos, done);
            for (Direction d : GolemNetwork.DIRECTIONS) {
                rescanIfNode(level, pos.relative(d), done);
            }
        }
        if (!done.isEmpty()) {
            powerOrTopologyEpoch++;
        }
    }

    private static void rescanIfNode(Level level, BlockPos pos, Set<BlockPos> done) {
        if (done.contains(pos) || !level.isLoaded(pos) || !(level.getBlockState(pos).getBlock() instanceof GolemNode)) {
            return;
        }
        GolemNetwork net = refresh(level, pos);
        done.add(pos);
        for (GolemNetwork.Node n : net.nodeList) {
            if (n.level() == level) {
                done.add(n.pos());
            }
        }
        net.syncActiveVisuals(net.isOnline());
    }

    /**
     * A new walk of a network keeps the contents epoch of the walk before it when topology is unchanged;
     * after a real change to this network's own nodes, storages or peripherals the contents count as changed.
     */
    private static GolemNetwork inherit(Level level, @Nullable CacheEntry before, GolemNetwork fresh) {
        if (before != null && !level.isClientSide()) {
            if ((!before.network.isInvalidated() && before.version == versionFor(level)) || sameTopology(before.network, fresh)) {
                fresh.networkEpoch = before.network.networkEpoch();
                fresh.localEpochState.networkEpoch = fresh.networkEpoch;
            } else {
                bumpEpoch(fresh);
            }
        }
        return fresh;
    }

    /** Whether two scans found the same core, nodes (and block types), active devices, storages, crafting nodes, and peripherals. */
    private static boolean sameTopology(GolemNetwork a, GolemNetwork b) {
        if (a.coreLevel != b.coreLevel
                || !Objects.equals(a.corePos, b.corePos)
                || a.nodeList.size() != b.nodeList.size()
                || a.activeDevices.size() != b.activeDevices.size()
                || a.bays.size() != b.bays.size()
                || a.externals.size() != b.externals.size()
                || a.providers.size() != b.providers.size()
                || a.catalogs.size() != b.catalogs.size()
                || a.cpus.size() != b.cpus.size()
                || a.peripherals.size() != b.peripherals.size()
                || a.sources.size() != b.sources.size()
                || a.gigaJars != b.gigaJars
                || a.reactors != b.reactors
                || a.channelCapacity != b.channelCapacity
                || a.telegraphLinks != b.telegraphLinks) {
            return false;
        }
        for (int i = 0; i < a.nodeList.size(); i++) {
            Integer j = b.nodeIndex.get(a.nodeList.get(i));
            if (j == null || a.nodeStates.get(i).getBlock() != b.nodeStates.get(j).getBlock()) {
                return false;
            }
        }
        return a.peripherals.equals(b.peripherals)
                && a.activeDevices.equals(b.activeDevices)
                && sameElements(a.bays, b.bays)
                && sameElements(a.externals, b.externals)
                && sameElements(a.providers, b.providers)
                && sameElements(a.catalogs, b.catalogs)
                && sameElements(a.cpus, b.cpus);
    }

    private static <T> boolean sameElements(List<T> a, List<T> b) {
        int n = a.size();
        if (n != b.size()) {
            return false;
        }
        if (n == 0) {
            return true;
        }
        if (n == 1) {
            return Objects.equals(a.get(0), b.get(0));
        }
        return a.equals(b) || new HashSet<>(a).equals(new HashSet<>(b));
    }

    private static GolemNetwork remember(Level level, GolemNetwork net, long now) {
        if (!level.isClientSide()) {
            totalServerScans++;
            GlobalPos anchor = net.anchor();
            if (anchor != null) {
                if (SCANS_BY_ANCHOR.size() > 65536 && !SCANS_BY_ANCHOR.containsKey(anchor)) {
                    SCANS_BY_ANCHOR.clear();
                }
                SCANS_BY_ANCHOR.merge(anchor, 1L, Long::sum);
            }
        }
        int ver = versionFor(level);
        LevelCache localCache = cacheOf(level);
        trimIfHuge(localCache, now);
        CacheEntry localEntry = new CacheEntry(net, now, ver);
        localCache.byPos.put(net.start, localEntry);

        // Populate sibling positions in this level AND cross-dimension Telegraph levels via lightweight shared views
        Map<Level, CacheEntry> remoteEntries = null;
        for (int i = 0, nCount = net.nodeList.size(); i < nCount; i++) {
            GolemNetwork.Node n = net.nodeList.get(i);
            Level nl = n.level();
            if (nl == level) {
                localCache.byPos.put(n.pos(), localEntry);
            } else {
                if (remoteEntries == null) {
                    remoteEntries = new IdentityHashMap<>(2);
                }
                CacheEntry remote = remoteEntries.get(nl);
                if (remote == null) {
                    GolemNetwork view = net.forLevel(nl, n.pos());
                    remote = new CacheEntry(view, nl.getGameTime(), ver);
                    remoteEntries.put(nl, remote);
                    trimIfHuge(cacheOf(nl), nl.getGameTime());
                }
                cacheOf(nl).byPos.put(n.pos(), remote);
            }
        }

        if (!level.isClientSide()) {
            for (int i = 0, nCount = net.nodeList.size(); i < nCount; i++) {
                GolemNetwork.Node n = net.nodeList.get(i);
                Level nl = n.level();
                LevelCache targetCache = nl == level ? localCache : cacheOf(nl);
                GolemNetwork targetNet = nl == level ? net : remoteEntries.get(nl).network();
                knownOf(targetCache).put(n.pos(), net.nodeStates.get(i).getBlock());
                registerChunkNode(targetCache, n.pos(), targetNet);
            }
            for (Map.Entry<GolemNetwork.Node, Block> p : net.peripherals.entrySet()) {
                GolemNetwork.Node pn = p.getKey();
                Level pl = pn.level();
                LevelCache targetCache = pl == level ? localCache : cacheOf(pl);
                GolemNetwork targetNet = pl == level ? net
                        : (remoteEntries != null && remoteEntries.containsKey(pl) ? remoteEntries.get(pl).network() : net);
                knownOf(targetCache).put(pn.pos(), p.getValue());
                registerChunkEntry(targetCache.byChunk, chunkKey(pn.pos()), targetNet);
            }
        }
        return net;
    }

    private static void trimIfHuge(LevelCache cache, long now) {
        if (cache.byPos.size() > 65536) {
            cache.byPos.values().removeIf(c -> c.network.isInvalidated() || now - c.time > 1200 || now < c.time);
            pruneChunkMap(cache.byChunk);
            pruneChunkMap(cache.borderNeighbors);
        }
    }

    private static void pruneChunkMap(Long2ObjectOpenHashMap<Set<GolemNetwork>> map) {
        var it = map.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Set<GolemNetwork> set = it.next().getValue();
            set.removeIf(GolemNetwork::isInvalidated);
            if (set.isEmpty()) {
                it.remove();
            }
        }
    }

    private static void registerChunkNode(LevelCache cache, BlockPos pos, GolemNetwork net) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        registerChunkEntry(cache.byChunk, chunkKey(cx, cz), net);
        int lx = pos.getX() & 15;
        int lz = pos.getZ() & 15;
        if (lx == 0) {
            registerChunkEntry(cache.borderNeighbors, chunkKey(cx - 1, cz), net);
        } else if (lx == 15) {
            registerChunkEntry(cache.borderNeighbors, chunkKey(cx + 1, cz), net);
        }
        if (lz == 0) {
            registerChunkEntry(cache.borderNeighbors, chunkKey(cx, cz - 1), net);
        } else if (lz == 15) {
            registerChunkEntry(cache.borderNeighbors, chunkKey(cx, cz + 1), net);
        }
    }

    private static void registerChunkEntry(Long2ObjectOpenHashMap<Set<GolemNetwork>> map, long ck, GolemNetwork net) {
        Set<GolemNetwork> set = map.get(ck);
        if (set == null) {
            set = Collections.newSetFromMap(new IdentityHashMap<>(2));
            map.put(ck, set);
        } else {
            set.removeIf(GolemNetwork::isInvalidated);
        }
        set.add(net);
    }

    private static Map<BlockPos, Block> knownOf(LevelCache c) {
        if (c.known.size() > 262144) {
            // Forget everything once in a long while: the next walks repopulate it
            c.known.clear();
            serverVersion++;
        }
        return c.known;
    }

    /** A block next to a remembered node that the network would use: a Source supplier, a resonator, a container in front of a periscope. */
    private static boolean peripheralCandidate(Level level, BlockPos pos, BlockState state, LevelCache cache) {
        if (!state.hasBlockEntity()) {
            return false;
        }
        boolean nearNode = false;
        boolean faced = false;
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction d : GolemNetwork.DIRECTIONS) {
            neighbor.setWithOffset(pos, d);
            Block b = cache.known.get(neighbor);
            if (b instanceof GolemNode) {
                nearNode = true;
                if (b instanceof PeriscopeStorageBusBlock && level.isLoaded(neighbor)) {
                    BlockState ns = level.getBlockState(neighbor);
                    faced |= ns.getBlock() instanceof PeriscopeStorageBusBlock && ns.getValue(PeriscopeStorageBusBlock.FACING) == d.getOpposite();
                }
            }
        }
        if (!nearNode) {
            return false;
        }
        if (faced) {
            return true;
        }
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof EternalFrostResonatorBlockEntity || (be != null && SourceHelper.asSupplier(be) != null);
    }
}
