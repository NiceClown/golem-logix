package com.golemlogix.blockentity;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModSounds;
import com.golemlogix.system.AtlasStructure;
import com.golemlogix.system.FluidRefundStore;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.NbtBridge;
import com.golemlogix.system.SourceDiscount;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.system.Transfers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Atlas Core: once a second validates its array structure, draws Source to power the network, refreshes pipe lights
 * on state changes, and periodically samples cargo items/fluids for client pipe-carrier visuals.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID)
public class AtlasCoreBlockEntity extends BlockEntity {
    private static final int CARGO_SECONDS = 15, CARGO_ITEMS = 12, CARGO_FLUIDS = 4;
    private static final int VISUAL_RESYNC_SECONDS = 60;
    /** Loaded server cores indexed by persistent UUID so bound Chronometers follow ship/sub-level moves. */
    private static final LiveRegistry<AtlasCoreBlockEntity, Level> LIVE_CORES =
            new LiveRegistry<>(AtlasCoreBlockEntity::isLive);

    /** Pure-Java live core index: preserves first live instance against clones, supports ship relocation, and evicts on level unload. */
    public static final class LiveRegistry<T, L> {
        private final Predicate<T> isLive;
        private final Map<UUID, List<T>> byId = new HashMap<>();
        private final IdentityHashMap<T, UUID> idOf = new IdentityHashMap<>();
        private final IdentityHashMap<T, L> levelOf = new IdentityHashMap<>();

        public LiveRegistry(Predicate<T> isLive) {
            this.isLive = isLive;
        }

        public void track(T core, L level, UUID coreId) {
            levelOf.put(core, level);
            UUID prevId = idOf.put(core, coreId);
            if (prevId != null && !prevId.equals(coreId)) {
                removeEntry(prevId, core);
            }
            List<T> list = byId.computeIfAbsent(coreId, k -> new ArrayList<>(1));
            boolean present = false;
            List<T> stale = null;
            for (T existing : list) {
                if (existing == core) {
                    present = true;
                } else if (!isLive.test(existing)) {
                    if (stale == null) {
                        stale = new ArrayList<>(1);
                    }
                    stale.add(existing);
                }
            }
            if (stale != null) {
                for (T dead : stale) {
                    untrack(dead);
                }
                list = byId.computeIfAbsent(coreId, k -> new ArrayList<>(1));
            }
            if (!present) {
                list.add(core);
            }
        }

        public void untrack(T core) {
            levelOf.remove(core);
            UUID prevId = idOf.remove(core);
            if (prevId != null) {
                removeEntry(prevId, core);
            }
        }

        public void evictLevel(@Nullable L unloaded) {
            if (unloaded == null || levelOf.isEmpty()) {
                return;
            }
            List<T> toRemove = null;
            for (Map.Entry<T, L> entry : levelOf.entrySet()) {
                if (entry.getValue() == unloaded) {
                    if (toRemove == null) {
                        toRemove = new ArrayList<>();
                    }
                    toRemove.add(entry.getKey());
                }
            }
            if (toRemove != null) {
                for (T core : toRemove) {
                    untrack(core);
                }
            }
        }

        @Nullable
        public T findLive(UUID coreId) {
            List<T> list = byId.get(coreId);
            if (list == null) {
                return null;
            }
            for (T candidate : list) {
                if (isLive.test(candidate)) {
                    return candidate;
                }
            }
            return null;
        }

        public void clear() {
            byId.clear();
            idOf.clear();
            levelOf.clear();
        }

        private void removeEntry(UUID coreId, T core) {
            List<T> list = byId.get(coreId);
            if (list == null) {
                return;
            }
            list.removeIf(e -> e == core);
            if (list.isEmpty()) {
                byId.remove(coreId);
            }
        }
    }

    @Nullable
    private UUID id;

    private boolean powered = false;
    private int channelsUsed = 0;
    private int channelCapacity = 0;
    private int devices = 0;
    private int sourcePerSecond = 0;
    private int sourcePerSecondHundredths = 0;
    private boolean infiniteSource = false;
    private boolean hasGigaJar = false;
    private boolean hasReactor = false;
    private boolean tower = false;
    private int gigaDiscountPercent = 0;
    private int reactorBonusPercent = 0;
    private final SourceDiscount sourceDiscount = new SourceDiscount();
    private boolean duplicate = false;
    private boolean wasDuplicate = false;
    private boolean formed = false;
    private boolean initialized = false;
    /** Client electron animation phase. */
    public float orbit = 0;
    /** Client-side per-tick cached light coordinate of the open cell above this core. */
    public transient long clientLightTick = Long.MIN_VALUE;
    public transient int clientAboveLight;
    /** Sampled items and fluid buckets synced to clients for pipe-carrier crates. */
    private List<ItemStack> cargoItems = List.of(), cargoFluids = List.of();
    private int secondsSinceCargo = CARGO_SECONDS;
    private long cargoEpoch = Long.MIN_VALUE;
    private long cargoDiskEpoch = Long.MIN_VALUE;
    /** Bumped by drive bays on this network when disks are inserted, removed, or swapped. */
    private long diskEpoch = 0;
    private boolean visualsSynced = false;
    private int secondsSinceSync = 0;
    private int visualSyncCount = 0;
    private int cargoPickCount = 0;
    /** Non-cryo fluids rescued from demolished CPUs or failed reservations; flushed back once fluid storage has space. */
    private final Map<ItemKey, Long> pendingFluids = new LinkedHashMap<>();
    /** Compact overflow items rescued from demolished CPUs or failed reservations; flushed back once item storage has space. */
    private final Map<ItemKey, Long> pendingItems = new LinkedHashMap<>();

    public AtlasCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ATLAS_CORE.get(), pos, state);
    }

    public UUID id() {
        if (id == null) {
            id = UUID.randomUUID();
            if (level != null && !level.isClientSide()) {
                setChanged();
            }
        }
        return id;
    }

    private static boolean isLive(@Nullable AtlasCoreBlockEntity core) {
        Level l = core == null ? null : core.getLevel();
        return l != null && !l.isClientSide() && !core.isRemoved() && l.isLoaded(core.getBlockPos());
    }

    @Nullable
    public static AtlasCoreBlockEntity findLive(UUID coreId) {
        return LIVE_CORES.findLive(coreId);
    }

    public static void clearLiveCores() {
        LIVE_CORES.clear();
    }

    /** Evicts all tracked cores belonging to an unloaded level so closed dimensions/sub-levels never leak. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level unloaded && !unloaded.isClientSide()) {
            LIVE_CORES.evictLevel(unloaded);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            UUID coreId = id();
            LIVE_CORES.track(this, level, coreId);
            if (level instanceof ServerLevel sl) {
                FluidRefundStore.clearRetiredCore(sl, coreId);
            }
        }
    }

    @Override
    public void onChunkUnloaded() {
        unregisterLive();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        unregisterLive();
        super.setRemoved();
    }

    private void unregisterLive() {
        if (level == null || !level.isClientSide()) {
            LIVE_CORES.untrack(this);
        }
    }

    public boolean isPowered() {
        return powered;
    }

    public int getChannelsUsed() {
        return channelsUsed;
    }

    public int getChannelCapacity() {
        return channelCapacity;
    }

    public int getDevices() {
        return devices;
    }

    public int getSourcePerSecond() {
        return sourcePerSecond;
    }

    public int getSourcePerSecondHundredths() {
        return sourcePerSecondHundredths;
    }

    public String formattedSourcePerSecond() {
        return SourceDiscount.formatRate(sourcePerSecondHundredths);
    }

    public SourceDiscount sourceDiscount() {
        return sourceDiscount;
    }

    public boolean hasGigaJar() {
        return hasGigaJar;
    }

    public boolean hasReactor() {
        return hasReactor;
    }

    public boolean isTower() {
        return tower;
    }

    public int getGigaDiscountPercent() {
        return gigaDiscountPercent;
    }

    public int getReactorBonusPercent() {
        return reactorBonusPercent;
    }

    public boolean isInfiniteSource() {
        return infiniteSource;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isDuplicate() {
        return duplicate;
    }

    public List<ItemStack> cargoItems() {
        return cargoItems;
    }

    public List<ItemStack> cargoFluids() {
        return cargoFluids;
    }

    public int visualSyncCount() {
        return visualSyncCount;
    }

    public int cargoPickCount() {
        return cargoPickCount;
    }

    public long diskEpoch() {
        return diskEpoch;
    }

    void onDiskChanged() {
        diskEpoch++;
    }

    /** Buffers unreturned non-cryo crafting fluids in this core's NBT until network fluid storage can accept them. */
    public void addPendingFluids(Map<ItemKey, Long> fluids) {
        boolean changed = false;
        for (Map.Entry<ItemKey, Long> e : fluids.entrySet()) {
            long amt = e.getValue();
            if (amt > 0 && Ingredients.isFluid(e.getKey()) && !CraftingJob.isCryo(e.getKey())) {
                pendingFluids.merge(e.getKey(), amt, Long::sum);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
    }

    /** Buffers compact overflow crafting items in this core's NBT until network item storage can accept them. */
    public void addPendingItems(Map<ItemKey, Long> items) {
        boolean changed = false;
        for (Map.Entry<ItemKey, Long> e : items.entrySet()) {
            long amt = e.getValue();
            if (amt > 0 && !Ingredients.isFluid(e.getKey())) {
                pendingItems.merge(e.getKey(), amt, Long::sum);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
    }

    private boolean flushPendingRefunds(GolemNetwork net) {
        FluidRefundStore.claimFor(this, net);
        boolean changed = flushPendingMap(net, pendingFluids, true);
        changed |= flushPendingMap(net, pendingItems, false);
        return changed;
    }

    private static boolean flushPendingMap(GolemNetwork net, Map<ItemKey, Long> map, boolean fluidMap) {
        if (map.isEmpty()) {
            return false;
        }
        boolean changed = false;
        Iterator<Map.Entry<ItemKey, Long>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ItemKey, Long> e = it.next();
            long before = e.getValue();
            long left = (fluidMap && CraftingJob.isCryo(e.getKey())) ? 0L : net.giveBack(e.getKey(), before);
            if (left <= 0L) {
                it.remove();
                changed = true;
            } else if (left != before) {
                e.setValue(left);
                changed = true;
            }
        }
        return changed;
    }

    /** Samples up to CARGO_ITEMS items and CARGO_FLUIDS fluid buckets for client visuals. Returns true on change. */
    private boolean pickCargo(GolemNetwork net) {
        cargoPickCount++;
        List<ItemStack> items = new ArrayList<>();
        Map<ItemKey, Long> all = net.listItemsShared();
        int step = Math.max(1, all.size() / CARGO_ITEMS);
        int i = 0;
        for (ItemKey key : all.keySet()) {
            if (i++ % step == 0 && !Ingredients.isFluid(key)) {
                items.add(key.toStack(1));
                if (items.size() >= CARGO_ITEMS) {
                    break;
                }
            }
        }
        List<ItemStack> fluids = new ArrayList<>();
        for (FluidStack f : net.listFluids()) {
            if (fluids.size() >= CARGO_FLUIDS) {
                break;
            }
            ItemStack bucket = Transfers.filledBucket(f);
            if (!bucket.isEmpty()) {
                fluids.add(bucket);
            }
        }
        boolean changed = !ItemStack.listMatches(items, cargoItems) || !ItemStack.listMatches(fluids, cargoFluids);
        cargoItems = List.copyOf(items);
        cargoFluids = List.copyOf(fluids);
        return changed;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AtlasCoreBlockEntity be) {
        if (be.powered && (level.getGameTime() + pos.asLong()) % 100 == 0) {
            level.playSound(null, pos, ModSounds.VACUUM_HUM.get(), SoundSource.BLOCKS, 0.35f, 1.0f);
        }
        if (be.initialized && (level.getGameTime() + pos.asLong()) % 20 != 0) {
            return;
        }
        boolean first = !be.initialized;
        be.initialized = true;
        be.update(level, pos, first);
    }

    /** Forced rescan (right-click on the core, tests); shared with every device on the network. */
    public void refresh(Level level, BlockPos pos) {
        update(level, pos, true);
    }

    private void update(Level level, BlockPos pos, boolean force) {
        if (!level.isClientSide() && AtlasStructure.migrateLegacyEdgeCasings(level, pos)) {
            force = true;
        }
        GolemNetwork net = resolveNetwork(level, pos, force);
        duplicate = !net.isPrimaryCore(pos);
        if (!duplicate && !net.hasGigaJar()) {
            sourceDiscount.reset();
        }
        int cost = duplicate ? 0 : powerCost(net);
        boolean newPowered = !duplicate && net.consumeSource(cost);
        boolean newFormed = duplicate ? AtlasStructure.check(level, pos).valid()
                : net.structure() != null && net.structure().valid();
        boolean topologyChanged = newFormed != formed || net.channelsUsed() != channelsUsed
                || net.channelCapacity() != channelCapacity || net.deviceCount() != devices
                || duplicate != wasDuplicate;

        if (duplicate) {
            visualsSynced = false;
            cargoEpoch = Long.MIN_VALUE;
            cargoDiskEpoch = Long.MIN_VALUE;
        } else if (force || !visualsSynced || newPowered != powered || topologyChanged
                || ++secondsSinceSync >= VISUAL_RESYNC_SECONDS) {
            net.syncActiveVisuals(newPowered);
            visualsSynced = true;
            secondsSinceSync = 0;
            visualSyncCount++;
        }
        if (newFormed && !formed) {
            AtlasStructure.orientAtlants(level, pos);
        }
        AtlasStructure.dress(level, pos, newFormed);

        boolean newInfinite = net.hasInfiniteSource() || !SourceHelper.sourceRequired();
        boolean newGiga = !duplicate && net.hasGigaJar();
        boolean newReactor = !duplicate && net.hasReactor();
        boolean newTower = !duplicate && net.isTower();
        int newDiscount = duplicate ? 0 : net.sourceDiscountPercent();
        int newChannelBonus = duplicate ? 0 : net.channelBonusPercent();
        int newSpsHundredths = newInfinite ? 0 : SourceDiscount.effectiveCostHundredths(cost, newDiscount);
        int newSps = newInfinite ? 0 : (int) Math.round(newSpsHundredths / 100.0);
        boolean persistedChanged = topologyChanged || newPowered != powered
                || newInfinite != infiniteSource || newSps != sourcePerSecond
                || newSpsHundredths != sourcePerSecondHundredths
                || newGiga != hasGigaJar || newReactor != hasReactor || newTower != tower
                || newDiscount != gigaDiscountPercent || newChannelBonus != reactorBonusPercent;
        boolean cargoChanged = false;
        if (!duplicate) {
            if (secondsSinceCargo < VISUAL_RESYNC_SECONDS) {
                secondsSinceCargo++;
            }
            long epoch = net.networkEpoch();
            if (force || cargoEpoch == Long.MIN_VALUE || topologyChanged || diskEpoch != cargoDiskEpoch
                    || (epoch != cargoEpoch && secondsSinceCargo >= CARGO_SECONDS)
                    || secondsSinceCargo >= VISUAL_RESYNC_SECONDS) {
                cargoEpoch = epoch;
                cargoDiskEpoch = diskEpoch;
                secondsSinceCargo = 0;
                cargoChanged = pickCargo(net);
            }
        }
        boolean powerFlipped = newPowered != powered;
        wasDuplicate = duplicate;
        powered = newPowered;
        if (powerFlipped) {
            GolemNetwork.bumpPowerOrTopologyEpoch();
        }
        formed = newFormed;
        channelsUsed = net.channelsUsed();
        channelCapacity = net.channelCapacity();
        devices = net.deviceCount();
        infiniteSource = newInfinite;
        sourcePerSecond = newSps;
        sourcePerSecondHundredths = newSpsHundredths;
        hasGigaJar = newGiga;
        hasReactor = newReactor;
        tower = newTower;
        gigaDiscountPercent = newDiscount;
        reactorBonusPercent = newChannelBonus;
        if (!duplicate && newPowered && flushPendingRefunds(net)) {
            persistedChanged = true;
        }
        if (persistedChanged) {
            setChanged();
        }
        if (persistedChanged || cargoChanged) {
            BlockEntities.sendUpdate(this);
        }
    }

    private static GolemNetwork resolveNetwork(Level level, BlockPos pos, boolean force) {
        GolemNetwork net = force ? GolemNetwork.refresh(level, pos) : GolemNetwork.get(level, pos);
        // casings, expanders, and Atlants are not GolemNodes, so recheck structure & expander counts here
        if (!force && net.isPrimaryCore(pos) && !Objects.equals(AtlasStructure.check(level, pos), net.structure())) {
            GolemNetwork.nodesChanged(level, pos);
            net = GolemNetwork.refresh(level, pos);
        }
        return net;
    }

    public static int powerCost(GolemNetwork net) {
        return GolemConfig.CORE_SOURCE_PER_SECOND.get()
                + (int) Math.ceil(net.channelsUsed() * GolemConfig.CHANNEL_SOURCE_PER_SECOND.get())
                + net.telegraphLinks() * GolemConfig.TELEGRAPH_SOURCE_PER_SECOND.get();
    }

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        if (id == null && (level == null || !level.isClientSide())) {
            id = UUID.randomUUID();
        }
        if (id != null) {
            tag.store("CoreId", UUIDUtil.CODEC, id);
        }
        tag.putBoolean("Powered", powered);
        tag.putBoolean("Formed", formed);
        tag.putInt("ChannelsUsed", channelsUsed);
        tag.putInt("ChannelCapacity", channelCapacity);
        tag.putInt("Devices", devices);
        tag.putInt("SourcePerSecond", sourcePerSecond);
        tag.putInt("SourcePerSecondHundredths", sourcePerSecondHundredths);
        tag.putInt("SourceCredit", sourceDiscount.creditHundredths());
        tag.putBoolean("InfiniteSource", infiniteSource);
        tag.putBoolean("HasGigaJar", hasGigaJar);
        tag.putBoolean("HasReactor", hasReactor);
        tag.putBoolean("Tower", tower);
        tag.putInt("GigaDiscount", gigaDiscountPercent);
        tag.putInt("ReactorBonus", reactorBonusPercent);
        tag.putBoolean("Duplicate", duplicate);
        if (!pendingFluids.isEmpty()) {
            tag.put("PendingFluids", CraftingJob.saveKeyMap(pendingFluids, registries));
        }
        if (!pendingItems.isEmpty()) {
            tag.put("PendingItems", CraftingJob.saveKeyMap(pendingItems, registries));
        }
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        UUID loadedId = tag.read("CoreId", UUIDUtil.CODEC).orElse(null);
        if (loadedId != null && !loadedId.equals(id)) {
            if (level == null || !level.isClientSide()) {
                LIVE_CORES.untrack(this);
            }
            id = loadedId;
            if (level != null && !level.isClientSide() && !isRemoved()) {
                LIVE_CORES.track(this, level, id);
                if (level instanceof ServerLevel sl) {
                    FluidRefundStore.clearRetiredCore(sl, id);
                }
            }
        }
        powered = tag.getBooleanOr("Powered", false);
        formed = tag.getBooleanOr("Formed", false);
        channelsUsed = tag.getIntOr("ChannelsUsed", 0);
        channelCapacity = tag.getIntOr("ChannelCapacity", 0);
        devices = tag.getIntOr("Devices", 0);
        sourcePerSecond = tag.getIntOr("SourcePerSecond", 0);
        sourcePerSecondHundredths = tag.getIntOr("SourcePerSecondHundredths", sourcePerSecond * 100);
        sourceDiscount.setCreditHundredths(tag.getIntOr("SourceCredit", 0));
        infiniteSource = tag.getBooleanOr("InfiniteSource", false);
        hasGigaJar = tag.getBooleanOr("HasGigaJar", false);
        hasReactor = tag.getBooleanOr("HasReactor", false);
        tower = tag.getBooleanOr("Tower", false);
        gigaDiscountPercent = tag.getIntOr("GigaDiscount", 0);
        reactorBonusPercent = tag.getIntOr("ReactorBonus", 0);
        duplicate = tag.getBooleanOr("Duplicate", false);
        wasDuplicate = duplicate;
        // only in update packets (client visuals), never saved with the world
        if (tag.contains("CargoItems")) {
            cargoItems = readStacks(tag.getListOrEmpty("CargoItems"), registries);
            cargoFluids = readStacks(tag.getListOrEmpty("CargoFluids"), registries);
        } else {
            pendingFluids.clear();
            CraftingJob.loadKeyMap(tag.getListOrEmpty("PendingFluids"), pendingFluids, registries);
            pendingItems.clear();
            CraftingJob.loadKeyMap(tag.getListOrEmpty("PendingItems"), pendingItems, registries);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveTag(tag, registries);
        tag.remove("PendingFluids");
        tag.remove("PendingItems");
        tag.put("CargoItems", writeStacks(cargoItems, registries));
        tag.put("CargoFluids", writeStacks(cargoFluids, registries));
        return tag;
    }

    private static ListTag writeStacks(List<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack s : stacks) {
            list.add(NbtBridge.saveItem(s, registries));
        }
        return list;
    }

    private static List<ItemStack> readStacks(ListTag list, HolderLookup.Provider registries) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            ItemStack s = NbtBridge.loadItem(registries, list.getCompoundOrEmpty(i)).orElse(ItemStack.EMPTY);
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return List.copyOf(out);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        BlockEntities.save(this, output, this::saveTag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        BlockEntities.load(input, this::loadTag);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !level.isClientSide()) {
            if (level instanceof ServerLevel sl) {
                if (id != null) {
                    FluidRefundStore.recordRetiredCore(sl, id, pos);
                }
                if (!pendingFluids.isEmpty() || !pendingItems.isEmpty()) {
                    FluidRefundStore.record(sl, id, pos, pendingFluids, pendingItems);
                    pendingFluids.clear();
                    pendingItems.clear();
                }
            }
            AtlasStructure.dress(level, pos, false);
        }
        BlockEntities.onPreRemove(this, pos, state);
    }
}
