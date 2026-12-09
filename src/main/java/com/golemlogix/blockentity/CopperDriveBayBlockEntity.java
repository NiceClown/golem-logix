package com.golemlogix.blockentity;

import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.items.MagneticDiskItem;
import com.golemlogix.menu.Priority;
import com.golemlogix.system.ClientRenderMath;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.GolemNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Arrays;

/**
 * Copper Drive Cabinet (2x2 multiblock): 10 slots (2 columns x 5 rows) for magnetic item and fluid storage disks.
 * Lives in the bottom-left master cell; syncs slot occupancy, fill levels, and door open state to tracking clients.
 */
public class CopperDriveBayBlockEntity extends BlockEntity implements Clearable {
    public static final int SLOTS = 10;
    public static final int EVENT_VIEWERS = ViewerTracker.EVENT_VIEWERS;
    /** Monotonic server counter bumped on physical disk insert, remove, or swap in any cabinet. */
    private static long diskChangeEpoch;
    /** Monotonic server counter bumped on any cabinet slot, priority, load, or removal change (O(1) DiskIndex validation). */
    private static long bayMutationEpoch;

    public static long diskChangeEpoch() {
        return diskChangeEpoch;
    }

    public static long bayMutationEpoch() {
        return bayMutationEpoch;
    }

    private final ViewerTracker viewerTracker = new ViewerTracker();

    private final OwnedContainer container = new OwnedContainer(SLOTS, this, DiskStorage::isDisk) {
        @Override
        public void setChanged() {
            super.setChanged();
            refreshVisuals();
            if (level != null && !level.isClientSide()) {
                AtlasCoreBlockEntity core = GolemNetwork.get(level, worldPosition).core();
                if (core != null) {
                    core.onDiskChanged();
                }
                diskChangeEpoch++;
                noteBayMutation();
                GolemNetwork.invalidateAt(level, worldPosition);
            }
        }

        @Override
        public void startOpen(ContainerUser user) {
            if (!(user.getLivingEntity() instanceof Player player) || !player.isSpectator()) {
                viewerTracker.open(CopperDriveBayBlockEntity.this, () ->
                        level.playSound(null, worldPosition, SoundEvents.COPPER_DOOR_OPEN, SoundSource.BLOCKS, 0.6f, 1.25f));
            }
        }

        @Override
        public void stopOpen(ContainerUser user) {
            if (!(user.getLivingEntity() instanceof Player player) || !player.isSpectator()) {
                viewerTracker.close(CopperDriveBayBlockEntity.this, () ->
                        level.playSound(null, worldPosition, SoundEvents.COPPER_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.25f));
            }
        }
    };

    /** Client door opening 0..1. */
    public float door, doorPrev;
    /** Bit mask of occupied slots (synced to clients). */
    private int mask = 0;
    /** Quantized signature of visible disk states so redundant updates are skipped. */
    private int visualSig = 0;
    /** Coalesces high-throughput disk IO dirty/visual checks to at most once per server tick per cabinet. */
    private long lastContentsMarkTick = Long.MIN_VALUE;
    /** Higher-priority cabinets fill earlier and empty later. */
    private int priority = 0;
    /** Per-cabinet mutation counter so unrelated bays in other networks never invalidate this network's DiskIndex. */
    private long localMutationEpoch = 0;
    /** O(1) cached Cryo-Void Relief Valve mounted on any horizontal side of this 2x2x1 cabinet. */
    private long cachedValveEpoch = Long.MIN_VALUE;
    @org.jetbrains.annotations.Nullable
    private CryoVoidValveBlockEntity cachedValve;

    public long localMutationEpoch() {
        return localMutationEpoch;
    }

    private void noteBayMutation() {
        localMutationEpoch++;
        bayMutationEpoch++;
    }

    /** Client-only slot visual cache and baked cassette mesh cache (rebuilt on load/update/refreshVisuals). */
    public final transient byte[] clientTier = new byte[SLOTS];
    public final transient boolean[] clientFluid = new boolean[SLOTS];
    public final transient byte[] clientLit = new byte[SLOTS];
    public final transient float[] clientFill = new float[SLOTS];
    public transient int clientCacheEpoch = 1;
    public transient Object clientBakedCache;

    {
        Arrays.fill(clientTier, (byte) -1);
    }

    public CopperDriveBayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COPPER_DRIVE_BAY.get(), pos, state);
    }

    public int viewers() {
        return viewerTracker.viewers();
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        return viewerTracker.handleEvent(id, param) || super.triggerEvent(id, param);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CopperDriveBayBlockEntity be) {
        be.doorPrev = be.door;
        be.door = Math.max(0f, Math.min(1f, be.door + (be.viewerTracker.isClientOpen() ? 0.1f : -0.08f)));
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int value) {
        this.priority = Mth.clamp(value, -Priority.MAX, Priority.MAX);
        setChanged();
        if (level != null && !level.isClientSide()) {
            noteBayMutation();
            GolemNetwork.invalidateAt(level, worldPosition);
        }
    }

    public ContainerData priorityData() {
        return Priority.data(this::getPriority, this::setPriority);
    }

    public Container getContainer() {
        return container;
    }

    @Override
    public void clearContent() {
        // Clears only slot references so ship assembly does not duplicate disks; DiskStore data is untouched.
        BlockEntities.clearContainers(container);
        if (level == null || !level.isClientSide()) {
            noteBayMutation();
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level == null || !level.isClientSide()) {
            noteBayMutation();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level == null || !level.isClientSide()) {
            noteBayMutation();
        }
    }

    /** Coalesced dirty/visual notification for high-throughput disk item/fluid transfers. */
    public void markContentsChanged() {
        if (level != null && !level.isClientSide()) {
            long now = level.getGameTime();
            if (lastContentsMarkTick == now) {
                return;
            }
            lastContentsMarkTick = now;
        }
        int prevMask = mask;
        int prevSig = visualSig;
        refreshVisuals();
        if (mask != prevMask || visualSig != prevSig) {
            setChanged();
        } else if (level != null) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public NonNullList<ItemStack> getDisks() {
        return container.getItems();
    }

    /**
     * O(1) lookup of an attached Cryo-Void Relief Valve mounted on any horizontal side face of this 2x2x1 cabinet.
     * Re-scans the cabinet perimeter only when {@link CryoVoidValveBlockEntity#topologyEpoch()} advances.
     */
    @org.jetbrains.annotations.Nullable
    public CryoVoidValveBlockEntity attachedVoidValve() {
        if (level == null || isRemoved()) {
            return null;
        }
        long epoch = CryoVoidValveBlockEntity.topologyEpoch();
        if (cachedValveEpoch == epoch && (cachedValve == null || !cachedValve.isRemoved())) {
            return cachedValve;
        }
        cachedValveEpoch = epoch;
        cachedValve = findAttachedVoidValve();
        return cachedValve;
    }

    @org.jetbrains.annotations.Nullable
    private CryoVoidValveBlockEntity findAttachedVoidValve() {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof CopperDriveBayBlock)) {
            return null;
        }
        Direction facing = state.getValue(CopperDriveBayBlock.FACING);
        for (CopperDriveBayBlock.Part part : CopperDriveBayBlock.Part.values()) {
            BlockPos partPos = CopperDriveBayBlock.partPos(worldPosition, facing, part);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos valvePos = partPos.relative(dir);
                if (!level.isLoaded(valvePos)) {
                    continue;
                }
                BlockState valveState = level.getBlockState(valvePos);
                if (valveState.getBlock() instanceof CryoVoidValveBlock
                        && valveState.getValue(CryoVoidValveBlock.ATTACHED)
                        && valveState.getValue(CryoVoidValveBlock.FACING) == dir
                        && level.getBlockEntity(valvePos) instanceof CryoVoidValveBlockEntity valve
                        && !valve.isRemoved()) {
                    return valve;
                }
            }
        }
        return null;
    }

    public int getMask() {
        return mask;
    }

    /** Recomputes slot mask and fill-level signature, broadcasting a single update packet when changed. */
    public void refreshVisuals() {
        int m = 0;
        int sig = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack d = container.getItem(i);
            if (!d.isEmpty()) {
                m |= 1 << i;
                int cap = Math.max(1, DiskStorage.capacity(d));
                long stored = MagneticDiskItem.getStoredCount(d);
                int pct = stored <= 0 ? 0 : Math.max(1, (int) Math.min(100, stored * 100L / cap));
                int zone = stored <= 0 ? 0 : (stored * 100L < cap * 65L ? 1 : stored * 100L <= cap * 85L ? 2 : 3);
                sig = sig * 31 + (i + 1) * 409 + pct * 4 + zone + 977 * BuiltInRegistries.ITEM.getId(d.getItem());
            }
        }
        if (level != null && level.isClientSide()) {
            rebuildClientSlotCache();
        }
        if (m != mask || sig != visualSig) {
            mask = m;
            visualSig = sig;
            BlockEntities.sendUpdate(this);
        }
    }

    public void rebuildClientSlotCache() {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack disk = container.getItem(i);
            if (disk.isEmpty()) {
                clientTier[i] = -1;
                clientFluid[i] = false;
                clientLit[i] = 0;
                clientFill[i] = 0f;
            } else {
                int cap = Math.max(1, DiskStorage.capacity(disk));
                long stored = MagneticDiskItem.getStoredCount(disk);
                clientTier[i] = ClientRenderMath.driveBayTier(cap);
                clientFluid[i] = disk.getItem() instanceof MagneticDiskItem d && d.isFluid();
                clientLit[i] = ClientRenderMath.driveBayLit(stored, cap);
                clientFill[i] = ClientRenderMath.driveBayFill(stored, cap);
            }
        }
        clientCacheEpoch++;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) {
            rebuildClientSlotCache();
        } else if (level != null && !level.isClientSide()) {
            boolean changed = false;
            for (int i = 0; i < container.getContainerSize(); i++) {
                changed |= DiskStorage.syncStored(container.getItem(i));
            }
            if (changed) {
                setChanged();
                refreshVisuals();
                diskChangeEpoch++;
                noteBayMutation();
                GolemNetwork.invalidateAt(level, worldPosition);
            }
        }
    }

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Disks", container.createTag(registries));
        tag.putInt("Priority", priority);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        container.fromTag(tag.getListOrEmpty("Disks"), registries);
        priority = tag.getIntOr("Priority", 0);
        if (level == null || !level.isClientSide()) {
            noteBayMutation();
        }
        refreshVisuals();
        if (level == null || level.isClientSide()) {
            rebuildClientSlotCache();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Mask", mask);
        tag.put("Disks", container.createTag(registries));
        tag.putBoolean("Open", viewerTracker.isOpen());
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider lookupProvider) {
        mask = tag.getIntOr("Mask", 0);
        viewerTracker.setClientOpen(tag.getBooleanOr("Open", false));
        container.fromTag(tag.getListOrEmpty("Disks"), lookupProvider);
        rebuildClientSlotCache();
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
    public void handleUpdateTag(ValueInput input) {
        BlockEntities.load(input, this::readUpdateTag);
    }

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        BlockEntities.onPreRemove(this, pos, state);
    }
}
