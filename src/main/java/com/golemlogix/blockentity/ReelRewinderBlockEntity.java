package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModItems;
import com.golemlogix.init.ModSounds;
import com.golemlogix.system.BusLoad;
import com.golemlogix.system.CryoSource;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.ReelRewinderMath;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Copper Reel Rewinder: drains or fills magnetic item/fluid cassettes against the rest of the network in bulk,
 * scaling smoothly from 0..28 Compressed Co-Processors (up to 65,536 items or 256,000 mB per tick).
 * Cassettes inside the rewinder are never mounted as network storage.
 */
public class ReelRewinderBlockEntity extends BlockEntity implements Clearable {
    public static final int INPUT_SLOTS = 3;
    public static final int OUTPUT_SLOTS = 4;

    public static final int REEL_TO_NETWORK = 0;
    public static final int NETWORK_TO_REEL = 1;

    public static final int WHEN_DONE = 0;
    public static final int WHEN_IDLE = 1;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_WORKING = 1;
    public static final int STATUS_OFFLINE = 2;
    public static final int STATUS_REDSTONE = 3;
    public static final int STATUS_NO_SOURCE = 4;
    public static final int STATUS_OUTPUT_FULL = 5;
    public static final int STATUS_NO_DISK = 6;

    public static final int DATA_COUNT = 10;

    private static final int MAX_IDLE_TICKS = 100;
    private static final int MAX_IDLE_STEPS = 6;
    private static final int VISUAL_HOLD_TICKS = 8;
    private static final int SOUND_COOLDOWN = 16;

    private final OwnedContainer input = slotContainer(INPUT_SLOTS, ReelRewinderBlockEntity::isValidInput, false);
    private final OwnedContainer active = slotContainer(1, ReelRewinderBlockEntity::isValidDeckOrOutput, true);
    private final OwnedContainer output = slotContainer(OUTPUT_SLOTS, ReelRewinderBlockEntity::isValidDeckOrOutput, false);
    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.REEL_REWINDER, this, this::onUpgradesChanged);
    private final RedstoneControl redstone = new RedstoneControl();

    private final InvWrapper inputWrapper = new InvWrapper(input);
    private final InvWrapper outputWrapper = new InvWrapper(output);

    /** Automation: external pipes/hoppers insert only into input queue and extract only from finished outputs. */
    private final IItemHandler itemHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return INPUT_SLOTS + OUTPUT_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < INPUT_SLOTS
                    ? inputWrapper.getStackInSlot(slot)
                    : outputWrapper.getStackInSlot(slot - INPUT_SLOTS);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot < 0 || slot >= INPUT_SLOTS || stack.isEmpty() || !isValidInput(stack)) {
                return stack;
            }
            return inputWrapper.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < INPUT_SLOTS || slot >= INPUT_SLOTS + OUTPUT_SLOTS) {
                return ItemStack.EMPTY;
            }
            return outputWrapper.extractItem(slot - INPUT_SLOTS, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= 0 && slot < INPUT_SLOTS && isValidInput(stack);
        }
    };

    private int directionMode = REEL_TO_NETWORK;
    private int completionPolicy = WHEN_DONE;
    private int status = STATUS_NO_DISK;
    private int discProgress = 0;

    private boolean upgradesDirty = true;
    private boolean cachedHasRedstone = false;
    private int cachedSpeed = 0;

    private int idleSteps = 0;
    private long nextRun = 0;
    private int deferrals = 0;
    private boolean sleeping = false;
    private int sleepStatus = STATUS_NO_DISK;
    private long sleepStorageEpoch = Long.MIN_VALUE;
    private long sleepDiskEpoch = Long.MIN_VALUE;
    private long sleepPowerEpoch = Long.MIN_VALUE;

    private long lastActiveTick = -1000L;
    private long lastSoundTick = -1000L;

    // Server -> client sync memoization
    private boolean sentWorking;
    private int sentDirection = -1;
    private boolean sentHasActive;
    private boolean sentFluidDisk;
    private boolean sentHasOutput;
    private int sentFillBucket = -1;
    private int sentSpeed = -1;

    // Client animation state
    public boolean clientWorking;
    public int clientDirection;
    public boolean clientHasActive;
    public boolean clientFluidDisk;
    public boolean clientHasOutput;
    public int clientFillPermille;
    public int clientSpeed;
    public float reelAngle, reelAnglePrev;
    public float workMix, workMixPrev;
    public float ejectSlide, ejectSlidePrev;

    /** Diagnostic counter of executed transfer passes (inspected by GameTests). */
    public int operations;

    public ReelRewinderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REEL_REWINDER.get(), pos, state);
    }

    /** Any playable music disc except an already-recorded Clockwork disc. */
    public static boolean isRecordableDisc(ItemStack stack) {
        return !stack.isEmpty()
                && !stack.is(ModItems.MUSIC_DISC_CLOCKWORK.get())
                && (stack.is(Tags.Items.MUSIC_DISCS) || stack.has(DataComponents.JUKEBOX_PLAYABLE));
    }

    /** Any playable music disc (including finished Clockwork discs waiting to eject). */
    public static boolean isAnyMusicDisc(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.is(ModItems.MUSIC_DISC_CLOCKWORK.get())
                || stack.is(Tags.Items.MUSIC_DISCS)
                || stack.has(DataComponents.JUKEBOX_PLAYABLE));
    }

    public static boolean isValidInput(ItemStack stack) {
        return DiskStorage.isDisk(stack) || isRecordableDisc(stack);
    }

    public static boolean isValidDeckOrOutput(ItemStack stack) {
        return DiskStorage.isDisk(stack) || isAnyMusicDisc(stack);
    }

    private OwnedContainer slotContainer(int size, java.util.function.Predicate<ItemStack> filter, boolean resetDiscOnEdit) {
        return new OwnedContainer(size, this, filter) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                if (resetDiscOnEdit) {
                    discProgress = 0;
                }
                wake();
            }
        };
    }

    public int activeDiscProgress() {
        ItemStack disk = active.getItem(0);
        if (disk.is(ModItems.MUSIC_DISC_CLOCKWORK.get())) {
            return ReelRewinderMath.DISC_RECORD_SOURCE;
        }
        return isRecordableDisc(disk) ? Mth.clamp(discProgress, 0, ReelRewinderMath.DISC_RECORD_SOURCE) : 0;
    }

    public OwnedContainer getInput() {
        return input;
    }

    public OwnedContainer getActive() {
        return active;
    }

    public OwnedContainer getOutput() {
        return output;
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public RedstoneControl redstone() {
        return redstone;
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    public int directionMode() {
        return directionMode;
    }

    public void setDirectionMode(int mode) {
        int next = Math.floorMod(mode, 2);
        if (this.directionMode != next) {
            this.directionMode = next;
            wake();
            setChanged();
            syncVisuals(false);
        }
    }

    public int completionPolicy() {
        return completionPolicy;
    }

    public void setCompletionPolicy(int policy) {
        int next = Math.floorMod(policy, 2);
        if (this.completionPolicy != next) {
            this.completionPolicy = next;
            wake();
            setChanged();
        }
    }

    public int status() {
        return status;
    }

    public int speedCount() {
        refreshUpgrades();
        return cachedSpeed;
    }

    public boolean hasRedstoneModule() {
        refreshUpgrades();
        return cachedHasRedstone;
    }

    private void refreshUpgrades() {
        if (upgradesDirty) {
            cachedHasRedstone = upgrades.has(UpgradeType.REDSTONE);
            cachedSpeed = upgrades.count(UpgradeType.SPEED);
            upgradesDirty = false;
        }
    }

    private void onUpgradesChanged() {
        upgradesDirty = true;
        wake();
        syncVisuals(false);
    }

    public void wake() {
        idleSteps = 0;
        nextRun = 0;
        sleeping = false;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        upgradesDirty = true;
    }

    /** Manually or automatically ejects the active cassette into the first empty output slot. */
    public boolean ejectActive() {
        ItemStack disk = active.getItem(0);
        if (disk.isEmpty()) {
            return false;
        }
        int outSlot = firstEmptyOutputSlot();
        if (outSlot < 0) {
            return false;
        }
        if (DiskStorage.isDisk(disk)) {
            DiskStorage.syncStored(disk);
        }
        discProgress = 0;
        active.setItem(0, ItemStack.EMPTY);
        output.setItem(outSlot, disk);
        promoteFromInput();
        wake();
        syncVisuals(false);
        return true;
    }

    private int firstEmptyOutputSlot() {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (output.getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private boolean hasAnyOutputDisk() {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (!output.getItem(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Pulls the next queued cassette from the input queue into the active deck slot if empty. */
    private boolean promoteFromInput() {
        if (!active.getItem(0).isEmpty()) {
            return false;
        }
        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack queued = input.getItem(i);
            if (!queued.isEmpty() && isValidInput(queued)) {
                input.setItem(i, ItemStack.EMPTY);
                active.setItem(0, queued);
                discProgress = 0;
                return true;
            }
        }
        return false;
    }

    public int comparatorSignal() {
        int finished = 0;
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (!output.getItem(i).isEmpty()) {
                finished++;
            }
        }
        if (finished > 0) {
            return Math.min(15, 3 + finished * 3);
        }
        return active.getItem(0).isEmpty() ? 0 : 1;
    }

    public void dropContents() {
        BlockEntities.dropContainers(level, worldPosition, input, active, output, upgrades);
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(input, active, output, upgrades);
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                ItemStack disk = active.getItem(0);
                boolean musicDisc = isAnyMusicDisc(disk);
                long stored = musicDisc ? activeDiscProgress() : (DiskStorage.isDisk(disk) ? DiskStorage.storedItems(disk) : 0L);
                int cap = musicDisc ? ReelRewinderMath.DISC_RECORD_SOURCE : (DiskStorage.isDisk(disk) ? DiskStorage.capacity(disk) : 0);
                int clampedStored = (int) Math.min(stored, Integer.MAX_VALUE);
                return switch (index) {
                    case 0 -> directionMode;
                    case 1 -> completionPolicy;
                    case 2 -> redstone.mode().ordinal();
                    case 3 -> status;
                    case 4 -> cap > 0 ? (int) Math.min(1000L, stored * 1000L / cap) : 0;
                    case 5 -> speedCount();
                    case 6 -> clampedStored & 0xFFFF;
                    case 7 -> (clampedStored >>> 16) & 0xFFFF;
                    case 8 -> cap & 0xFFFF;
                    case 9 -> (cap >>> 16) & 0xFFFF;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                switch (index) {
                    case 0 -> setDirectionMode(value);
                    case 1 -> setCompletionPolicy(value);
                    case 2 -> {
                        redstone.setMode(RedstoneMode.byId(value));
                        wake();
                        setChanged();
                    }
                    default -> {
                    }
                }
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    // ------------------------------------------------------------------ server tick

    public static void serverTick(Level level, BlockPos pos, BlockState state, ReelRewinderBlockEntity be) {
        be.tickServer(level, pos);
    }

    private void tickServer(Level level, BlockPos pos) {
        long now = level.getGameTime();
        boolean hasRedstone = hasRedstoneModule();
        boolean powered = BlockEntities.pollRedstone(level, pos, hasRedstone, redstone);

        // Instant wake if redstone started allowing operation
        if (sleeping && sleepStatus == STATUS_REDSTONE && redstone.allows(hasRedstone, powered, false)) {
            wake();
        }

        // Keep client animation hold smooth: when hold expires after work stops, sync idle state
        boolean visualWorkingNow = now - lastActiveTick <= VISUAL_HOLD_TICKS;
        if (sentWorking && !visualWorkingNow) {
            syncVisuals(false);
        }

        if (now < nextRun && !wokeFromEpochChange(level, pos)) {
            return;
        }

        // Always keep active slot fed from input queue when empty
        if (active.getItem(0).isEmpty()) {
            promoteFromInput();
        }
        ItemStack disk = active.getItem(0);
        if (disk.isEmpty() || !isValidDeckOrOutput(disk)) {
            status = STATUS_NO_DISK;
            sleepBackoff(now, ReelRewinderMath.BASE_INTERVAL, STATUS_NO_DISK);
            syncVisuals(false);
            return;
        }

        GolemNetwork net = GolemNetwork.get(level, pos);
        int speed = speedCount();
        int interval = ReelRewinderMath.interval(speed);

        if (!net.isOnline() || !net.isDeviceActive(pos)) {
            status = STATUS_OFFLINE;
            sleepBackoff(now, interval, STATUS_OFFLINE);
            syncVisuals(false);
            return;
        }

        if (!redstone.allows(hasRedstone, powered, false)) {
            status = STATUS_REDSTONE;
            sleepBackoff(now, interval, STATUS_REDSTONE);
            syncVisuals(false);
            return;
        }

        if (isAnyMusicDisc(disk)) {
            tickMusicDisc(level, pos, now, disk, net, speed, interval, hasRedstone, powered);
            return;
        }

        if (DiskStorage.hasUnknown(disk)) {
            status = STATUS_IDLE;
            sleepBackoff(now, interval, STATUS_IDLE);
            syncVisuals(false);
            return;
        }

        if (isDone(disk)) {
            handleDoneOrIdleEject(now, interval);
            syncVisuals(false);
            return;
        }

        if (!net.hasSource(1)) {
            status = STATUS_NO_SOURCE;
            sleepBackoff(now, interval, STATUS_NO_SOURCE);
            syncVisuals(false);
            return;
        }

        if (deferrals < BusLoad.MAX_DEFERRALS && BusLoad.overBudget(level)) {
            deferrals++;
            nextRun = now + 1;
            BusLoad.deferred();
            return;
        }
        deferrals = 0;

        long started = System.nanoTime();
        long movedItems = 0L;
        long movedFluids = 0L;
        if (DiskStorage.isItemDisk(disk)) {
            int budget = ReelRewinderMath.itemsPerOperation(speed);
            movedItems = directionMode == REEL_TO_NETWORK
                    ? drainItemDisk(disk, net, budget)
                    : fillItemDisk(disk, net, budget);
        } else if (DiskStorage.isFluidDisk(disk)) {
            int budget = ReelRewinderMath.fluidPerOperation(speed);
            movedFluids = directionMode == REEL_TO_NETWORK
                    ? drainFluidDisk(disk, net, budget)
                    : fillFluidDisk(disk, net, budget);
        }
        BusLoad.ran(level, System.nanoTime() - started);
        operations++;

        long moved = movedItems + movedFluids;
        if (moved > 0) {
            int cost = ReelRewinderMath.sourceCost(movedItems, movedFluids);
            if (cost > 0) {
                net.consumeSource(cost);
            }
            redstone.allows(hasRedstone, powered, true);
            lastActiveTick = now;
            status = STATUS_WORKING;
            idleSteps = 0;
            sleeping = false;
            setChanged();
            if (now - lastSoundTick >= SOUND_COOLDOWN) {
                lastSoundTick = now;
                level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.22f,
                        directionMode == REEL_TO_NETWORK ? 1.15f : 0.92f);
            }
            if (isDone(disk)) {
                handleDoneOrIdleEject(now, interval);
            } else {
                nextRun = now + interval;
            }
            syncVisuals(true);
            return;
        }

        // Zero units moved on an active pass against a live network
        if (completionPolicy == WHEN_IDLE) {
            handleDoneOrIdleEject(now, interval);
        } else {
            status = STATUS_IDLE;
            sleepBackoff(now, interval, STATUS_IDLE);
        }
        syncVisuals(false);
    }

    private void tickMusicDisc(Level level, BlockPos pos, long now, ItemStack disk, GolemNetwork net,
                               int speed, int interval, boolean hasRedstone, boolean powered) {
        if (disk.is(ModItems.MUSIC_DISC_CLOCKWORK.get()) || discProgress >= ReelRewinderMath.DISC_RECORD_SOURCE) {
            if (!disk.is(ModItems.MUSIC_DISC_CLOCKWORK.get())) {
                active.setItem(0, new ItemStack(ModItems.MUSIC_DISC_CLOCKWORK.get()));
                discProgress = 0;
            }
            handleDoneOrIdleEject(now, interval);
            syncVisuals(false);
            return;
        }
        int need = ReelRewinderMath.DISC_RECORD_SOURCE - Math.max(0, discProgress);
        int want = Math.min(need, ReelRewinderMath.discSourcePerOperation(speed));
        int afford = affordableSource(net, want);
        if (afford <= 0) {
            status = STATUS_NO_SOURCE;
            sleepBackoff(now, interval, STATUS_NO_SOURCE);
            syncVisuals(false);
            return;
        }
        net.consumeSource(afford);
        discProgress += afford;
        operations++;
        redstone.allows(hasRedstone, powered, true);
        lastActiveTick = now;
        status = STATUS_WORKING;
        idleSteps = 0;
        sleeping = false;
        setChanged();
        if (now - lastSoundTick >= SOUND_COOLDOWN) {
            lastSoundTick = now;
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.25f, 1.25f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5,
                        1, 0.12, 0.05, 0.12, (discProgress % 24) / 24.0);
            }
        }
        if (discProgress >= ReelRewinderMath.DISC_RECORD_SOURCE) {
            active.setItem(0, new ItemStack(ModItems.MUSIC_DISC_CLOCKWORK.get()));
            discProgress = 0;
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        3, 0.18, 0.08, 0.18, 0.45);
            }
            handleDoneOrIdleEject(now, interval);
        } else {
            nextRun = now + interval;
        }
        syncVisuals(true);
    }

    private static int affordableSource(GolemNetwork net, int want) {
        if (want <= 0) {
            return 0;
        }
        if (net.hasSource(want)) {
            return want;
        }
        if (!net.hasSource(1)) {
            return 0;
        }
        int lo = 1, hi = want - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (net.hasSource(mid)) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    private void handleDoneOrIdleEject(long now, int interval) {
        if (ejectActive()) {
            if (!active.getItem(0).isEmpty()) {
                status = STATUS_WORKING;
                nextRun = now + 1;
                idleSteps = 0;
                sleeping = false;
            } else {
                status = STATUS_NO_DISK;
                sleepBackoff(now, interval, STATUS_NO_DISK);
            }
        } else {
            status = STATUS_OUTPUT_FULL;
            sleepBackoff(now, interval, STATUS_OUTPUT_FULL);
        }
    }

    private boolean isDone(ItemStack disk) {
        if (DiskStorage.hasUnknown(disk)) {
            return false;
        }
        if (directionMode == REEL_TO_NETWORK) {
            if (DiskStorage.storedItems(disk) > 0) {
                return false;
            }
            return DiskStorage.isFluidDisk(disk)
                    ? DiskStorage.fluids(disk).isEmpty()
                    : DiskStorage.items(disk).isEmpty();
        }
        int cap = DiskStorage.capacity(disk);
        return cap > 0 && DiskStorage.storedItems(disk) >= cap;
    }

    // ------------------------------------------------------------------ bulk transfers

    private static long drainItemDisk(ItemStack disk, GolemNetwork net, int budget) {
        Map<ItemKey, Integer> raw = DiskStorage.items(disk);
        if (raw.isEmpty() || budget <= 0) {
            return 0L;
        }
        List<Map.Entry<ItemKey, Integer>> entries = new ArrayList<>(raw.entrySet());
        long moved = 0L;
        int remaining = budget;
        for (int i = 0, n = entries.size(); i < n && remaining > 0; i++) {
            Map.Entry<ItemKey, Integer> e = entries.get(i);
            int have = e.getValue();
            if (have <= 0) {
                continue;
            }
            ItemKey key = e.getKey();
            int want = Math.min(have, remaining);
            ItemStack restSim = net.insertItem(key.toStack(want), true);
            int accepted = want - restSim.getCount();
            if (accepted <= 0) {
                continue;
            }
            int extracted = DiskStorage.extractItem(disk, key.toStack(1), accepted, false);
            if (extracted <= 0) {
                continue;
            }
            ItemStack leftover = net.insertItem(key.toStack(extracted), false);
            int stored = extracted - leftover.getCount();
            if (!leftover.isEmpty()) {
                DiskStorage.insertItem(disk, leftover, false);
            }
            if (stored > 0) {
                moved += stored;
                remaining -= stored;
            }
        }
        return moved;
    }

    private static long fillItemDisk(ItemStack disk, GolemNetwork net, int budget) {
        if (budget <= 0) {
            return 0L;
        }
        Map<ItemKey, Long> stock = net.listItems();
        if (stock.isEmpty()) {
            return 0L;
        }
        long moved = 0L;
        int remaining = budget;
        for (Map.Entry<ItemKey, Long> e : stock.entrySet()) {
            if (remaining <= 0) {
                break;
            }
            long have = e.getValue();
            ItemKey key = e.getKey();
            if (have <= 0 || Ingredients.isFluid(key)) {
                continue;
            }
            int want = (int) Math.min(have, remaining);
            int canFit = DiskStorage.insertItem(disk, key.toStack(want), true);
            if (canFit <= 0) {
                continue;
            }
            ItemStack got = net.extractItem(key.toStack(1), canFit, false);
            if (got.isEmpty()) {
                continue;
            }
            int wrote = DiskStorage.insertItem(disk, got, false);
            if (wrote < got.getCount()) {
                net.insertItem(got.copyWithCount(got.getCount() - wrote), false);
            }
            if (wrote > 0) {
                moved += wrote;
                remaining -= wrote;
            }
        }
        return moved;
    }

    private static long drainFluidDisk(ItemStack disk, GolemNetwork net, int budget) {
        List<FluidStack> raw = DiskStorage.fluids(disk);
        if (raw.isEmpty() || budget <= 0) {
            return 0L;
        }
        List<FluidStack> snapshot = new ArrayList<>(raw.size());
        for (FluidStack f : raw) {
            if (!f.isEmpty()) {
                snapshot.add(f.copy());
            }
        }
        long moved = 0L;
        int remaining = budget;
        for (int i = 0, n = snapshot.size(); i < n && remaining > 0; i++) {
            FluidStack f = snapshot.get(i);
            int want = Math.min(f.getAmount(), remaining);
            if (want <= 0) {
                continue;
            }
            int accepted = net.insertFluid(f.copyWithAmount(want), true);
            if (accepted <= 0) {
                continue;
            }
            int extracted = DiskStorage.extractFluid(disk, f, accepted, false);
            if (extracted <= 0) {
                continue;
            }
            int stored = net.insertFluid(f.copyWithAmount(extracted), false);
            if (stored < extracted) {
                DiskStorage.insertFluid(disk, f.copyWithAmount(extracted - stored), false);
            }
            if (stored > 0) {
                moved += stored;
                remaining -= stored;
            }
        }
        return moved;
    }

    private static long fillFluidDisk(ItemStack disk, GolemNetwork net, int budget) {
        if (budget <= 0) {
            return 0L;
        }
        List<FluidStack> fluids = net.listFluids();
        if (fluids.isEmpty()) {
            return 0L;
        }
        long moved = 0L;
        int remaining = budget;
        for (int i = 0, n = fluids.size(); i < n && remaining > 0; i++) {
            FluidStack f = fluids.get(i);
            if (f.isEmpty() || CryoSource.is(f)) {
                continue;
            }
            int want = Math.min(f.getAmount(), remaining);
            int canFit = DiskStorage.insertFluid(disk, f.copyWithAmount(want), true);
            if (canFit <= 0) {
                continue;
            }
            FluidStack got = net.extractFluid(f, canFit, false);
            if (got.isEmpty()) {
                continue;
            }
            int wrote = DiskStorage.insertFluid(disk, got, false);
            if (wrote < got.getAmount()) {
                net.insertFluid(got.copyWithAmount(got.getAmount() - wrote), false);
            }
            if (wrote > 0) {
                moved += wrote;
                remaining -= wrote;
            }
        }
        return moved;
    }

    // ------------------------------------------------------------------ sleep & wake

    private void sleepBackoff(long now, int interval, int reason) {
        idleSteps = Math.min(MAX_IDLE_STEPS, idleSteps + 1);
        int wait = Math.max(interval, Math.min(MAX_IDLE_TICKS, interval << idleSteps));
        nextRun = now + wait;
        sleeping = true;
        sleepStatus = reason;
        sleepStorageEpoch = GolemNetwork.storageEpoch();
        sleepDiskEpoch = CopperDriveBayBlockEntity.diskChangeEpoch();
        sleepPowerEpoch = GolemNetwork.powerOrTopologyEpoch();
    }

    private boolean wokeFromEpochChange(Level level, BlockPos pos) {
        if (!sleeping) {
            return false;
        }
        if (sleepStatus == STATUS_OFFLINE) {
            long curPower = GolemNetwork.powerOrTopologyEpoch();
            if (curPower == sleepPowerEpoch) {
                return false;
            }
            sleepPowerEpoch = curPower;
            GolemNetwork net = GolemNetwork.get(level, pos);
            if (net.isOnline() && net.isDeviceActive(pos)) {
                wake();
                return true;
            }
            return false;
        }
        if (sleepStatus == STATUS_IDLE) {
            long curStorage = GolemNetwork.storageEpoch();
            long curDisk = CopperDriveBayBlockEntity.diskChangeEpoch();
            if (curStorage != sleepStorageEpoch || curDisk != sleepDiskEpoch) {
                wake();
                return true;
            }
        }
        if (sleepStatus == STATUS_NO_SOURCE) {
            GolemNetwork net = GolemNetwork.get(level, pos);
            if (net.isOnline() && net.isDeviceActive(pos) && net.hasSource(1)) {
                wake();
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ client tick & sync

    public void clientTick() {
        reelAnglePrev = reelAngle;
        workMixPrev = workMix;
        ejectSlidePrev = ejectSlide;

        float targetWork = clientWorking ? 1.0f : 0.0f;
        workMix += (targetWork - workMix) * (clientWorking ? 0.25f : 0.12f);

        float targetSlide = clientHasOutput ? 1.0f : 0.0f;
        ejectSlide += (targetSlide - ejectSlide) * 0.22f;

        if (workMix > 0.01f) {
            float speedScale = 1.0f + (clientSpeed / (float) ReelRewinderMath.MAX_SPEED) * 3.5f;
            float sign = clientDirection == REEL_TO_NETWORK ? 1.0f : -1.0f;
            reelAngle += sign * (9.0f * speedScale) * workMix;
            if (Math.abs(reelAngle) > 36000.0f) {
                float shift = Math.signum(reelAngle) * 36000.0f;
                reelAngle -= shift;
                reelAnglePrev -= shift;
            }
        }
    }

    private void syncVisuals(boolean workingNow) {
        if (level == null || level.isClientSide()) {
            return;
        }
        boolean holdWorking = workingNow || (level.getGameTime() - lastActiveTick <= VISUAL_HOLD_TICKS);
        ItemStack disk = active.getItem(0);
        boolean musicDisc = isAnyMusicDisc(disk);
        boolean hasActive = musicDisc || DiskStorage.isDisk(disk);
        boolean fluidDisk = !musicDisc && hasActive && DiskStorage.isFluidDisk(disk);
        boolean hasOutput = hasAnyOutputDisk();
        int cap = musicDisc ? ReelRewinderMath.DISC_RECORD_SOURCE : (hasActive ? DiskStorage.capacity(disk) : 0);
        long stored = musicDisc ? activeDiscProgress() : (hasActive ? DiskStorage.storedItems(disk) : 0L);
        int fillPermille = cap > 0 ? (int) Math.min(1000L, stored * 1000L / cap) : 0;
        int fillBucket = fillPermille / 50;
        int speed = speedCount();

        if (holdWorking != sentWorking || directionMode != sentDirection || hasActive != sentHasActive
                || fluidDisk != sentFluidDisk || hasOutput != sentHasOutput
                || fillBucket != sentFillBucket || speed != sentSpeed) {
            sentWorking = holdWorking;
            sentDirection = directionMode;
            sentHasActive = hasActive;
            sentFluidDisk = fluidDisk;
            sentHasOutput = hasOutput;
            sentFillBucket = fillBucket;
            sentSpeed = speed;
            BlockEntities.sendUpdate(this);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        boolean workingNow = level != null && (level.getGameTime() - lastActiveTick <= VISUAL_HOLD_TICKS);
        ItemStack disk = active.getItem(0);
        boolean musicDisc = isAnyMusicDisc(disk);
        boolean hasActive = musicDisc || DiskStorage.isDisk(disk);
        int cap = musicDisc ? ReelRewinderMath.DISC_RECORD_SOURCE : (hasActive ? DiskStorage.capacity(disk) : 0);
        long stored = musicDisc ? activeDiscProgress() : (hasActive ? DiskStorage.storedItems(disk) : 0L);
        int fillPermille = cap > 0 ? (int) Math.min(1000L, stored * 1000L / cap) : 0;
        tag.putBoolean("W", workingNow);
        tag.putInt("D", directionMode);
        tag.putBoolean("A", hasActive);
        tag.putBoolean("F", !musicDisc && hasActive && DiskStorage.isFluidDisk(disk));
        tag.putBoolean("O", hasAnyOutputDisk());
        tag.putInt("P", fillPermille);
        tag.putInt("S", speedCount());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        loadClientVisuals(pkt.getTag());
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider lookupProvider) {
        loadClientVisuals(tag);
    }

    private void loadClientVisuals(CompoundTag tag) {
        clientWorking = tag.getBoolean("W");
        clientDirection = Math.floorMod(tag.getInt("D"), 2);
        clientHasActive = tag.getBoolean("A");
        clientFluidDisk = tag.getBoolean("F");
        clientHasOutput = tag.getBoolean("O");
        clientFillPermille = Mth.clamp(tag.getInt("P"), 0, 1000);
        clientSpeed = Mth.clamp(tag.getInt("S"), 0, ReelRewinderMath.MAX_SPEED);
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Input", input.createTag(registries));
        tag.put("Active", active.createTag(registries));
        tag.put("Output", output.createTag(registries));
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.putInt("Direction", directionMode);
        tag.putInt("Policy", completionPolicy);
        if (discProgress > 0) {
            tag.putInt("DiscProgress", discProgress);
        }
        redstone.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        input.fromTag(tag.getList("Input", Tag.TAG_COMPOUND), registries);
        active.fromTag(tag.getList("Active", Tag.TAG_COMPOUND), registries);
        output.fromTag(tag.getList("Output", Tag.TAG_COMPOUND), registries);
        upgrades.fromTag(tag.getList("Upgrades", Tag.TAG_COMPOUND), registries);
        directionMode = Math.floorMod(tag.getInt("Direction"), 2);
        completionPolicy = Math.floorMod(tag.getInt("Policy"), 2);
        discProgress = isRecordableDisc(active.getItem(0))
                ? Mth.clamp(tag.getInt("DiscProgress"), 0, ReelRewinderMath.DISC_RECORD_SOURCE)
                : 0;
        redstone.load(tag);
        upgradesDirty = true;
        wake();
    }
}
