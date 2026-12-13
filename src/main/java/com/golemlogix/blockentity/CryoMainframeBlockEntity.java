package com.golemlogix.blockentity;

import com.golemlogix.blocks.CryoMainframeBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.crafting.CraftingCpu;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModSounds;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.MainframeStructure;
import com.golemlogix.system.NbtBridge;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cryo-Mainframe: a cabinet of Cryo-Calculators. Every calculator inside gives several independent cores (autocraft
 * processors, one job per core), and every Compressed Co-Processor scales up all cores at once. In the network the
 * whole cabinet counts as one device on one channel.
 */
public class CryoMainframeBlockEntity extends BlockEntity implements Clearable {
    public static final int CALC_SLOTS = 12;
    public static final int EVENT_VIEWERS = ViewerTracker.EVENT_VIEWERS;
    private static final int BOOST_HOLD = 60;

    private final OwnedContainer calculators = new OwnedContainer(CALC_SLOTS, this,
            s -> s.is(ModBlocks.CRYO_CALCULATOR.get().asItem())) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            syncCores(true);
        }
    };
    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.MAINFRAME, this);
    private final RedstoneControl redstone = new RedstoneControl();
    private final ViewerTracker viewerTracker = new ViewerTracker();
    private final List<Core> cores = new ArrayList<>();
    /** Jobs loaded for core slots trimmed by a reduced {@code coresPerCalculator} config; refunded once a level ticks. */
    private final List<CraftingJob> orphanJobs = new ArrayList<>(0);
    private boolean active = false;
    private boolean boosted = false;
    private long boostUntil = 0;
    private long helpUntil = 0;
    private long lastSync = -100;
    /** Last-synced client summary values (avoids allocating a summary String on every 10-tick check). */
    private int sentCores = -1, sentBusy = -1, sentCalcs = -1, sentWorkers = -1;
    private boolean sentActive, sentBoosted;
    @Nullable
    private Item sentItem0, sentItem1;
    private final VisualHold[] holds = {new VisualHold(), new VisualHold()};

    // --- client
    private int clientCores, clientBusy, clientCalcs, clientWorkers;
    private boolean clientBoosted;
    private final ItemStack[] clientCurrent = {ItemStack.EMPTY, ItemStack.EMPTY};
    private final ItemStack[] visualItems = {ItemStack.EMPTY, ItemStack.EMPTY};
    private final CraftingCpus.Animation animation = new CraftingCpus.Animation();
    /** Door opening 0..1, work spin-up 0..1, and foreman visibility 0..1 (read by renderer). */
    public float doors, doorsPrev, spin, spinPrev, foreman, foremanPrev;
    public int visualWorkTimer = 0;
    /** Smoothed poses of the three copper golems (shelves 0 and 1, roof): x, y, z, yaw, last frame time, "already set". */
    public final float[][] golemSmooth = new float[3][6];
    /** Heads of the built-in atlants (left, right): {yaw, pitch}, current and previous tick. */
    public final float[][] heads = {{0f, 0f}, {0f, 0f}}, headsPrev = {{0f, 0f}, {0f, 0f}};

    private boolean devWorking = false;
    private ItemStack devItem0 = ItemStack.EMPTY, devItem1 = ItemStack.EMPTY;

    public CryoMainframeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYO_MAINFRAME.get(), pos, state);
    }

    public OwnedContainer getCalculators() {
        return calculators;
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public List<Core> cores() {
        return cores;
    }

    public boolean formed() {
        BlockState s = getBlockState();
        return s.hasProperty(CryoMainframeBlock.FORMED) && s.getValue(CryoMainframeBlock.FORMED);
    }

    public int calculatorCount() {
        int n = 0;
        for (int i = 0; i < calculators.getContainerSize(); i++) {
            if (!calculators.getItem(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    public static int coresPerCalculator() {
        return GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.get();
    }

    public static int coprocessorMultiplier() {
        return GolemConfig.MAINFRAME_COPROCESSOR_MULTIPLIER.get();
    }

    public int workersPerCore() {
        return (CryoCalculatorBlockEntity.BASE_WORKERS
                + CryoCalculatorBlockEntity.WORKERS_PER_COMPRESSED * upgrades.count(UpgradeType.SPEED))
                * coprocessorMultiplier();
    }

    public boolean isBoosted() {
        return boosted;
    }

    public int busyCores() {
        int n = 0;
        for (Core c : cores) {
            if (c.job != null) {
                n++;
            }
        }
        return n;
    }

    /** Adjusts core count to match installed calculators, refunding jobs from removed cores when {@code refund} is true. */
    private void syncCores(boolean refund) {
        int target = calculatorCount() * coresPerCalculator();
        boolean changed = cores.size() != target;
        while (cores.size() < target) {
            cores.add(new Core(cores.size()));
        }
        while (cores.size() > target) {
            Core gone = cores.remove(cores.size() - 1);
            if (gone.job != null && refund) {
                gone.refund();
            }
        }
        if (changed && level != null && !level.isClientSide()) {
            GolemNetwork.invalidateAt(level, worldPosition);
        }
    }

    // ------------------------------------------------------------------------------------------------ core

    /** Independent autocraft processor inside the cabinet; all cores share one block and channel. */
    public final class Core implements CraftingCpu {
        private final int index;
        final CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
        @Nullable
        private CraftingJob job;

        Core(int index) {
            this.index = index;
        }

        @Override
        @Nullable
        public CraftingJob getJob() {
            return job;
        }

        @Override
        public void startJob(CraftingJob newJob) {
            job = newJob;
            budget.reset();
            setChanged();
            syncNow();
        }

        @Override
        public void cancelJob() {
            if (job == null || level == null || level.isClientSide()) {
                return;
            }
            if (CraftingCpus.cancelAndDrop(level, worldPosition, job, GolemNetwork.get(level, worldPosition), 1.0)) {
                job = null;
            }
            budget.reset();
            setChanged();
            syncNow();
        }

        private void refund() {
            budget.reset();
            if (job == null || level == null || level.isClientSide()) {
                job = null;
                return;
            }
            CraftingCpus.refundAndDrop(level, worldPosition, job, GolemNetwork.get(level, worldPosition), 1.0);
            job = null;
        }

        @Override
        public long wants(ItemKey key) {
            return job == null ? 0L : job.wants(key);
        }

        @Override
        public ItemStack absorb(ItemStack stack, @Nullable net.minecraft.core.GlobalPos provider) {
            if (job == null) {
                return stack;
            }
            ItemStack rest = job.absorb(stack, provider);
            if (rest.getCount() != stack.getCount()) {
                setChanged();
            }
            return rest;
        }

        @Override
        public int absorbFluid(FluidStack fluid, @Nullable net.minecraft.core.GlobalPos provider) {
            int n = job == null ? 0 : job.absorbFluid(fluid, provider);
            if (n > 0) {
                setChanged();
            }
            return n;
        }

        @Override
        public boolean isRemoved() {
            return CryoMainframeBlockEntity.this.isRemoved() || !cores.contains(this);
        }

        @Override
        public boolean acceptsHelp() {
            return formed() && !upgrades.has(UpgradeType.REDSTONE);
        }

        @Override
        public BlockPos cpuPos() {
            return worldPosition;
        }

        @Override
        @Nullable
        public Level cpuLevel() {
            return getLevel();
        }

        @Override
        public int core() {
            return index + 1;
        }

        @Override
        public int getWorkers() {
            return workersPerCore();
        }

        @Override
        public int getCoprocessors() {
            return upgrades.count(UpgradeType.SPEED) * coprocessorMultiplier();
        }

        @Override
        public boolean canRun(GolemNetwork net) {
            Level l = cpuLevel();
            return formed() && l != null && net.isDeviceActive(l, worldPosition);
        }
    }

    // ------------------------------------------------------------------------------------------------ window

    /** Window data: 0 = redstone mode, 1 = cores, 2 = busy, 3 = crafts/s per core, 4 = calculators, 5 = multiplier. */
    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> redstone.mode().ordinal();
                    case 1 -> cores.size();
                    case 2 -> busyCores();
                    case 3 -> workersPerCore();
                    case 4 -> calculatorCount();
                    case 5 -> coprocessorMultiplier();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) {
                    redstone.setMode(RedstoneMode.byId(value));
                    setChanged();
                }
            }

            @Override
            public int getCount() {
                return 6;
            }
        };
    }

    public int viewers() {
        return viewerTracker.viewers();
    }

    public void startOpen() {
        viewerTracker.open(this, () -> {
            level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.7f, 1.3f);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.6f);
        });
    }

    public void stopOpen() {
        viewerTracker.close(this, () ->
                level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.3f));
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        return viewerTracker.handleEvent(id, param) || super.triggerEvent(id, param);
    }

    /** Refunds running jobs to the network (dropping overflow) and drops calculators and upgrades. */
    public void dropContents() {
        if (level == null || level.isClientSide()) {
            return;
        }
        GolemNetwork refundTo = GolemNetwork.aroundRemoved(level, worldPosition);
        int dropBudget = CraftingJob.MAX_IMMEDIATE_DROP_STACKS;
        for (Core c : cores) {
            c.budget.reset();
            if (c.job != null) {
                dropBudget = Math.max(0, dropBudget - CraftingCpus.refundAndDrop(level, worldPosition, c.job, refundTo, 0.5, dropBudget));
                c.job = null;
            }
        }
        for (CraftingJob orphan : orphanJobs) {
            CraftingCpus.refundAndDrop(level, worldPosition, orphan, refundTo, 0.5, 0);
        }
        orphanJobs.clear();
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.5, z = worldPosition.getZ() + 0.5;
        dropContainer(calculators, x, y, z);
        dropContainer(upgrades, x, y, z);
        cores.clear();
    }

    @Override
    public void clearContent() {
        for (Core c : cores) {
            c.budget.reset();
            c.job = null;
        }
        cores.clear();
        orphanJobs.clear();
        BlockEntities.clearContainers(calculators, upgrades);
    }

    private void dropContainer(net.minecraft.world.Container container, double x, double y, double z) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (!container.getItem(i).isEmpty()) {
                Containers.dropItemStack(level, x, y, z, container.removeItemNoUpdate(i));
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ work

    public static void serverTick(Level level, BlockPos pos, BlockState state, CryoMainframeBlockEntity be) {
        if (!be.orphanJobs.isEmpty()) {
            be.flushOrphanJobs(level, pos);
        }
        long time = level.getGameTime();
        if ((time + pos.asLong()) % 20 == 0) {
            be.checkStructure(level, pos, state.getValue(CryoMainframeBlock.FACING));
        }
        boolean hasRedstone = be.upgrades.has(UpgradeType.REDSTONE);
        boolean powered = BlockEntities.pollRedstone(level, pos, hasRedstone, be.redstone);
        boolean wasActive = be.active;
        boolean needSync = be.tickCycle(level, pos, hasRedstone, powered, time);
        boolean boostedNow = time < be.boostUntil && (be.active || be.busyCores() == 0);
        if (boostedNow != be.boosted || wasActive != be.active) {
            be.boosted = boostedNow;
            needSync = true;
        }
        for (VisualHold h : be.holds) {
            needSync |= h.ended(time);
        }
        if (needSync) {
            be.syncNow();
        }
    }

    private void checkStructure(Level level, BlockPos pos, Direction facing) {
        if (!BlockEntities.allLoaded(level, MainframeStructure.CELLS.length, i -> MainframeStructure.cellPos(pos, facing, i))) {
            return;
        }
        boolean valid = MainframeStructure.valid(level, pos, facing);
        if (formed() && !valid) {
            MainframeStructure.disassemble(level, pos, facing, null);
        } else if (!formed() && valid) {
            MainframeStructure.form(level, pos, facing);
        }
    }

    /** Reusable per-tick tracking fields (avoids allocating a scratch array every tick). */
    private int cycleShelf;
    private boolean cycleClicked;
    private boolean cycleNeedSync;
    private boolean cycleJobMutated;
    private boolean cycleAuthorizedBusy;

    private void resetAllBudgets() {
        for (Core c : cores) {
            c.budget.reset();
        }
    }

    private void flushOrphanJobs(Level level, BlockPos pos) {
        GolemNetwork net = GolemNetwork.get(level, pos);
        for (CraftingJob orphan : orphanJobs) {
            CraftingCpus.refundAndDrop(level, pos, orphan, net, 1.0, 0);
        }
        orphanJobs.clear();
        setChanged();
    }

    private boolean tickCycle(Level level, BlockPos pos, boolean hasRedstone, boolean powered, long time) {
        boolean hasOwnJob = busyCores() > 0;
        if (!formed() || (!hasOwnJob && (cores.isEmpty() || hasRedstone))) {
            resetAllBudgets();
            active = false;
            return summaryChanged(time);
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        boolean ok = net.isOnline() && net.isDeviceActive(pos);
        boolean pulseMode = hasRedstone && redstone.mode() == RedstoneMode.PULSE;
        // only consume a redstone pulse when an owned job is ready to step
        boolean allowed = redstone.allows(hasRedstone, powered, ok && hasOwnJob);
        int workers = workersPerCore();

        cycleShelf = 0;
        cycleClicked = false;
        cycleNeedSync = false;
        cycleJobMutated = false;
        cycleAuthorizedBusy = false;
        tickOwnCores(level, net, ok, allowed, pulseMode, workers, time);
        if (ok && !hasRedstone && net.hasActiveJobs()) {
            lendIdleCores(net, workers, time);
        } else {
            for (Core c : cores) {
                if (c.job == null) {
                    c.budget.reset();
                }
            }
        }
        if (cycleClicked) {
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.3f, 1.0f);
        }
        if (cycleJobMutated) {
            setChanged();
        }
        active = ok && allowed && (cycleAuthorizedBusy || time < helpUntil);
        return cycleNeedSync || summaryChanged(time);
    }

    private void tickOwnCores(Level level, GolemNetwork net, boolean ok, boolean allowed, boolean pulseMode, int workers, long time) {
        boolean boostedUp = upgrades.count(UpgradeType.SPEED) > 0;
        for (Core core : cores) {
            CraftingJob job = core.job;
            if (job == null) {
                continue;
            }
            int myShelf = cycleShelf < holds.length ? cycleShelf++ : -1;
            if (myShelf >= 0 && holds[myShelf].show(job.current().stack(), time)) {
                cycleNeedSync = true;
            }
            GolemNetwork jobNet = ok ? GolemNetwork.authorizedForJob(level, net, job.coreId()) : null;
            if (jobNet == null) {
                core.budget.reset();
                continue;
            }
            if (!allowed && !job.isCancelled()) {
                core.budget.reset();
                if (job.status() != CraftingJob.Status.PAUSED) {
                    job.setStatus(CraftingJob.Status.PAUSED);
                    cycleNeedSync = true;
                    cycleJobMutated = true;
                }
                continue;
            }
            int steps = pulseMode ? Math.max(1, workers / 5) : core.budget.poll(workers);
            if (steps <= 0 && !job.isDone()) {
                cycleAuthorizedBusy = true;
                continue;
            }
            CraftingJob.Status before = job.status();
            long doneBefore = job.doneExecutions();
            long invBefore = job.inventoryVersion();
            if (steps > 0) {
                job.tick(jobNet, steps);
            }
            if (myShelf >= 0) {
                holds[myShelf].show(job.current().stack(), time);
            }
            long done = job.doneExecutions() - doneBefore;
            if (done > 0) {
                cycleClicked = true;
                cycleJobMutated = true;
                if (boostedUp) {
                    boostUntil = time + BOOST_HOLD;
                }
            }
            if (job.inventoryVersion() != invBefore) {
                cycleJobMutated = true;
            }
            if (job.isDone()) {
                if (!job.isCancelled()) {
                    CryoCalculatorBlockEntity.notifyFinished(level, job);
                }
                core.job = null;
                core.budget.reset();
                cycleNeedSync = true;
                cycleJobMutated = true;
            } else {
                cycleAuthorizedBusy = true;
                if (job.status() != before) {
                    cycleNeedSync = true;
                    cycleJobMutated = true;
                }
            }
        }
    }

    private void lendIdleCores(GolemNetwork net, int workers, long time) {
        boolean boostedUp = upgrades.count(UpgradeType.SPEED) > 0;
        for (Core core : cores) {
            if (core.job != null) {
                continue;
            }
            CraftingJob target = net.jobWantingHelp();
            if (target == null) {
                core.budget.reset();
                continue;
            }
            int steps = core.budget.poll(workers);
            if (steps <= 0) {
                continue;
            }
            long before = target.doneExecutions();
            target.tick(net, steps);
            long done = target.doneExecutions() - before;
            if (done <= 0) {
                continue;
            }
            cycleClicked = true;
            helpUntil = time + 20;
            if (boostedUp) {
                boostUntil = time + BOOST_HOLD;
            }
            if (cycleShelf < holds.length && holds[cycleShelf++].show(target.current().stack(), time)) {
                cycleNeedSync = true;
            }
        }
    }

    private boolean summaryChanged(long time) {
        if (time - lastSync < 10) {
            return false;
        }
        int busy = 0;
        Item item0 = null, item1 = null;
        for (Core c : cores) {
            if (c.job != null) {
                if (busy == 0) {
                    item0 = c.job.current().stack().getItem();
                } else if (busy == 1) {
                    item1 = c.job.current().stack().getItem();
                }
                busy++;
            }
        }
        return cores.size() != sentCores || busy != sentBusy || active != sentActive || boosted != sentBoosted
                || calculatorCount() != sentCalcs || workersPerCore() != sentWorkers
                || item0 != sentItem0 || item1 != sentItem1;
    }

    private void recordSentSummary() {
        int busy = 0;
        Item item0 = null, item1 = null;
        for (Core c : cores) {
            if (c.job != null) {
                if (busy == 0) {
                    item0 = c.job.current().stack().getItem();
                } else if (busy == 1) {
                    item1 = c.job.current().stack().getItem();
                }
                busy++;
            }
        }
        sentCores = cores.size();
        sentBusy = busy;
        sentActive = active;
        sentBoosted = boosted;
        sentCalcs = calculatorCount();
        sentWorkers = workersPerCore();
        sentItem0 = item0;
        sentItem1 = item1;
    }

    private void syncNow() {
        if (level != null && !level.isClientSide()) {
            lastSync = level.getGameTime();
            BlockEntities.sendUpdate(this);
        }
    }

    // ------------------------------------------------------------------------------------------------ client

    public int clientCores() {
        return clientCores;
    }

    public int clientBusy() {
        return clientBusy;
    }

    public int clientCalcs() {
        return clientCalcs;
    }

    public int clientWorkers() {
        return clientWorkers;
    }

    public ItemStack clientCurrent(int shelf) {
        return clientCurrent[shelf];
    }

    public ItemStack clientDisplayItem(int shelf) {
        return !clientCurrent[shelf].isEmpty() ? clientCurrent[shelf] : visualItems[shelf];
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CryoMainframeBlockEntity be) {
        if (state.getValue(CryoMainframeBlock.FORMED)) {
            Direction facing = state.getValue(CryoMainframeBlock.FACING);
            for (int k = 0; k < 2; k++) {
                be.headsPrev[k][0] = be.heads[k][0];
                be.headsPrev[k][1] = be.heads[k][1];
                BlockPos head = MainframeStructure.cellPos(pos, facing, MainframeStructure.ATLANTS[k], 1, 0);
                AtlantHeadBlockEntity.track(level, head, facing, be.heads[k]);
            }
        }
        be.doorsPrev = be.doors;
        be.doors = Math.max(0f, Math.min(1f, be.doors + (be.viewerTracker.isClientOpen() ? 0.09f : -0.07f)));

        boolean on = be.clientBusy > 0 || !be.clientCurrent[0].isEmpty() || !be.clientCurrent[1].isEmpty();
        if (on) {
            for (int i = 0; i < 2; i++) {
                if (!be.clientCurrent[i].isEmpty()) {
                    be.visualItems[i] = be.clientCurrent[i];
                }
            }
        }
        be.animation.visualWorkTimer = be.visualWorkTimer;
        if (be.animation.tick(on, be.clientBoosted)) {
            be.visualItems[0] = ItemStack.EMPTY;
            be.visualItems[1] = ItemStack.EMPTY;
        }
        be.spin = be.animation.spin;
        be.spinPrev = be.animation.spinPrev;
        be.foreman = be.animation.foreman;
        be.foremanPrev = be.animation.foremanPrev;
        be.visualWorkTimer = be.animation.visualWorkTimer;
    }

    // ------------------------------------------------------------------------------------------------ saving

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Calculators", calculators.createTag(registries));
        tag.put("Upgrades", upgrades.createTag(registries));
        ListTag jobs = new ListTag();
        for (Core c : cores) {
            if (c.job != null) {
                CompoundTag e = new CompoundTag();
                e.putInt("Core", c.index);
                e.put("Job", c.job.save(registries));
                jobs.add(e);
            }
        }
        int orphanIdx = cores.size();
        for (CraftingJob orphan : orphanJobs) {
            CompoundTag e = new CompoundTag();
            e.putInt("Core", orphanIdx++);
            e.put("Job", orphan.save(registries));
            jobs.add(e);
        }
        tag.put("Jobs", jobs);
        redstone.save(tag);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        cores.clear();
        orphanJobs.clear();
        calculators.fromTag(tag.getListOrEmpty("Calculators"), registries);
        upgrades.fromTag(tag.getListOrEmpty("Upgrades"), registries);
        syncCores(false);
        ListTag jobs = tag.getListOrEmpty("Jobs");
        var defaultDim = level != null ? level.dimension() : null;
        for (int i = 0; i < jobs.size(); i++) {
            CompoundTag e = jobs.getCompoundOrEmpty(i);
            CraftingJob loaded = CraftingJob.load(e.getCompoundOrEmpty("Job"), registries, defaultDim);
            if (loaded == null) {
                continue;
            }
            int idx = e.getIntOr("Core", 0);
            if (idx >= 0 && idx < cores.size() && cores.get(idx).job == null) {
                cores.get(idx).job = loaded;
            } else {
                orphanJobs.add(loaded);
            }
        }
        redstone.load(tag);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level != null) {
            var dim = level.dimension();
            for (Core c : cores) {
                if (c.job != null) {
                    c.job.resolveLegacyDimension(dim);
                }
            }
            for (CraftingJob orphan : orphanJobs) {
                orphan.resolveLegacyDimension(dim);
            }
        }
    }

    public void setVisualWorkForDev(boolean on, @Nullable String item0, @Nullable String item1) {
        this.devWorking = on;
        this.devItem0 = CraftingCpus.resolveDevItem(item0);
        this.devItem1 = CraftingCpus.resolveDevItem(item1);
        setChanged();
        syncNow();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Cores", cores.size());
        long now = level == null ? 0 : level.getGameTime();
        int showing = 0;
        for (VisualHold h : holds) {
            showing += h.active(now) ? 1 : 0;
        }
        tag.putInt("Busy", devWorking ? 2 : Math.max(busyCores(), showing));
        tag.putInt("Calcs", calculatorCount());
        tag.putInt("Workers", workersPerCore());
        tag.putBoolean("Boosted", devWorking || boosted);
        tag.putBoolean("Open", viewerTracker.isOpen());
        if (devWorking) {
            if (!devItem0.isEmpty()) {
                tag.put("Cur0", NbtBridge.saveItem(devItem0, registries));
            }
            if (!devItem1.isEmpty()) {
                tag.put("Cur1", NbtBridge.saveItem(devItem1, registries));
            }
        } else {
            int shown = 0;
            for (Core c : cores) {
                if (c.job != null && shown < 2) {
                    ItemStack cur = c.job.current().stack();
                    if (!cur.isEmpty()) {
                        tag.put("Cur" + shown, NbtBridge.saveItem(cur, registries));
                    }
                    shown++;
                }
            }
            for (int i = shown; i < 2; i++) {
                ItemStack held = holds[i].item(now);
                if (!held.isEmpty()) {
                    tag.put("Cur" + i, NbtBridge.saveItem(held, registries));
                }
            }
        }
        recordSentSummary();
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientCores = tag.getIntOr("Cores", 0);
        clientBusy = tag.getIntOr("Busy", 0);
        clientCalcs = tag.getIntOr("Calcs", 0);
        clientWorkers = tag.getIntOr("Workers", 0);
        clientBoosted = tag.getBooleanOr("Boosted", false);
        viewerTracker.setClientOpen(tag.getBooleanOr("Open", false));
        for (int i = 0; i < 2; i++) {
            String key = "Cur" + i;
            clientCurrent[i] = tag.contains(key)
                    ? NbtBridge.loadItem(registries, tag.getCompoundOrEmpty(key)).orElse(ItemStack.EMPTY)
                    : ItemStack.EMPTY;
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public Map<String, Integer> stats() {
        return Map.of("cores", cores.size(), "busy", busyCores(), "workers", workersPerCore(), "calcs", calculatorCount());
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
