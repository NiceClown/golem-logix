package com.golemlogix.blockentity;

import com.golemlogix.blocks.PatternProviderBlock;
import com.golemlogix.blocks.ProviderOutput;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.CryoSource;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.GolemNode;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.Nameable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Pattern Provider: holds up to 9 encoded punch cards, dispatches ingredients atomically into adjacent machines,
 * and accepts machine item/fluid returns straight back into the network.
 */
public class PatternProviderBlockEntity extends BlockEntity implements Clearable, Nameable {
    public static final int SLOTS = 9;
    public static final int RETURN_SLOTS = 3;
    public static final int RETURN_TANKS = 3, RETURN_TANK_MB = 16_000;
    private static final int RETURN_RETRY = 5;
    private static final int MAX_RETURN_RETRY = 80;

    public enum PushOutcome {
        PUSHED, BUSY, NO_MACHINE
    }

    private long nextFlush = 0;
    private int flushRetryTicks = RETURN_RETRY;
    private boolean pendingReturnsDirty = true;
    private boolean cachedPendingReturns = false;
    private boolean upgradesDirty = true;
    private boolean cachedHasRedstone = false;

    private final OwnedContainer container = new OwnedContainer(SLOTS, this,
            s -> s.has(ModDataComponents.PATTERN.get())) {
        @Override
        public void setChanged() {
            super.setChanged();
            patterns = null;
            if (level == null || !level.isClientSide()) {
                GolemNetwork.patternsChanged();
            }
        }
    };
    private final OwnedContainer returns = new OwnedContainer(RETURN_SLOTS, this, s -> true) {
        @Override
        public void setChanged() {
            pendingReturnsDirty = true;
            flushRetryTicks = RETURN_RETRY;
            nextFlush = 0;
            super.setChanged();
        }
    };
    private final FluidStack[] returnFluids = {FluidStack.EMPTY, FluidStack.EMPTY, FluidStack.EMPTY};
    /** Return tanks accept any fluid except Liquid Cryo-Source, stacking into matching tanks before empty ones. */
    private final IFluidHandler fluidReturns = new IFluidHandler() {
        @Override
        public int getTanks() {
            return RETURN_TANKS;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank >= 0 && tank < RETURN_TANKS ? returnFluids[tank] : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank >= 0 && tank < RETURN_TANKS ? RETURN_TANK_MB : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank >= 0 && tank < RETURN_TANKS && !CryoSource.is(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || CryoSource.is(resource)) {
                return 0;
            }
            int remaining = resource.getAmount();
            int inserted = 0;
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int i = 0; i < RETURN_TANKS && remaining > 0; i++) {
                    boolean match = !returnFluids[i].isEmpty()
                            && FluidStack.isSameFluidSameComponents(returnFluids[i], resource);
                    if (pass == 0 ? !match : !returnFluids[i].isEmpty()) {
                        continue;
                    }
                    int room = RETURN_TANK_MB - returnFluids[i].getAmount();
                    if (room <= 0) {
                        continue;
                    }
                    int n = Math.min(remaining, room);
                    if (action.execute()) {
                        returnFluids[i] = resource.copyWithAmount(returnFluids[i].getAmount() + n);
                    }
                    inserted += n;
                    remaining -= n;
                }
            }
            if (inserted > 0 && action.execute()) {
                pendingReturnsDirty = true;
                flushRetryTicks = RETURN_RETRY;
                nextFlush = 0;
                setChanged();
            }
            return inserted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    };
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return RETURN_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < RETURN_SLOTS ? returns.getItem(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot < 0 || slot >= RETURN_SLOTS || stack.isEmpty()) {
                return stack;
            }
            ItemStack cur = returns.getItem(slot);
            if (!cur.isEmpty() && !ItemStack.isSameItemSameComponents(cur, stack)) {
                return stack;
            }
            int room = Math.min(stack.getMaxStackSize(), 64) - cur.getCount();
            if (room <= 0) {
                return stack;
            }
            int n = Math.min(room, stack.getCount());
            if (!simulate) {
                if (cur.isEmpty()) {
                    returns.setItem(slot, stack.copyWithCount(n));
                } else {
                    cur.grow(n);
                    returns.setChanged();
                }
            }
            return n == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - n);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < RETURN_SLOTS ? 64 : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= 0 && slot < RETURN_SLOTS;
        }
    };
    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.REDSTONE_ONLY, this, () -> upgradesDirty = true);
    private final RedstoneControl redstone = new RedstoneControl();

    private List<PatternData> patterns;
    private int lastDirection = 0;
    private boolean blocking = false;
    @Nullable
    private Component customName;

    public PatternProviderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PATTERN_PROVIDER.get(), pos, state);
    }

    public OwnedContainer getContainer() {
        return container;
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public OwnedContainer getReturns() {
        return returns;
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(container, returns, upgrades);
    }

    public IFluidHandler fluidReturns() {
        return fluidReturns;
    }

    public FluidStack returnFluid(int i) {
        return returnFluids[i];
    }

    public IItemHandler automation() {
        return automation;
    }

    public boolean isBlocking() {
        return blocking;
    }

    public void setBlocking(boolean blocking) {
        this.blocking = blocking;
        setChanged();
    }

    public void setCustomName(@Nullable Component name) {
        this.customName = name;
        setChanged();
        BlockEntities.sendUpdate(this);
        if (level == null || !level.isClientSide()) {
            GolemNetwork.patternsChanged();
        }
    }

    @Override
    @Nullable
    public Component getCustomName() {
        return customName;
    }

    @Override
    public Component getName() {
        return customName != null ? customName : Component.translatable("block.golem_logix.pattern_provider");
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    public ProviderOutput output() {
        BlockState s = getBlockState();
        return s.hasProperty(PatternProviderBlock.OUTPUT) ? s.getValue(PatternProviderBlock.OUTPUT) : ProviderOutput.ALL;
    }

    public void setOutput(ProviderOutput out) {
        if (level != null && !level.isClientSide() && getBlockState().hasProperty(PatternProviderBlock.OUTPUT) && out != output()) {
            level.setBlock(worldPosition, getBlockState().setValue(PatternProviderBlock.OUTPUT, out), 3);
        }
    }

    /** Window data: 0 = wait mode (0/1), 1 = redstone mode, 2 = feeding side (ProviderOutput). */
    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> blocking ? 1 : 0;
                    case 1 -> redstone.mode().ordinal();
                    default -> output().ordinal();
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) {
                    setBlocking(value != 0);
                } else if (index == 1) {
                    redstone.setMode(RedstoneMode.byId(value));
                    setChanged();
                } else {
                    setOutput(ProviderOutput.byId(value));
                }
            }

            @Override
            public int getCount() {
                return 3;
            }
        };
    }

    private boolean hasRedstone() {
        if (upgradesDirty) {
            cachedHasRedstone = upgrades.has(UpgradeType.REDSTONE);
            upgradesDirty = false;
        }
        return cachedHasRedstone;
    }

    public boolean redstoneAllows(boolean consume) {
        if (level == null) {
            return true;
        }
        boolean installed = hasRedstone();
        return redstone.allows(installed, installed && level.hasNeighborSignal(worldPosition), consume);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PatternProviderBlockEntity be) {
        if (be.hasRedstone()) {
            BlockEntities.pollRedstone(level, pos, true, be.redstone);
        }
        if (!be.hasPendingReturns()) {
            return;
        }
        long now = level.getGameTime();
        if (now < be.nextFlush) {
            return;
        }
        if (be.flushReturns(level, pos)) {
            be.flushRetryTicks = RETURN_RETRY;
            be.nextFlush = 0;
        } else {
            be.nextFlush = now + be.flushRetryTicks;
            be.flushRetryTicks = Math.min(MAX_RETURN_RETRY, be.flushRetryTicks * 2);
        }
    }

    private boolean hasPendingReturns() {
        if (!pendingReturnsDirty) {
            return cachedPendingReturns;
        }
        boolean pending = !returns.isEmpty();
        if (!pending) {
            for (int i = 0; i < RETURN_TANKS; i++) {
                if (!returnFluids[i].isEmpty()) {
                    pending = true;
                    break;
                }
            }
        }
        cachedPendingReturns = pending;
        pendingReturnsDirty = false;
        return pending;
    }

    private boolean flushReturns(Level level, BlockPos pos) {
        if (!hasPendingReturns()) {
            return true;
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        if (!net.isOnline() || !net.isDeviceActive(pos)) {
            return false;
        }
        GlobalPos self = GlobalPos.of(level.dimension(), pos);
        boolean moved = false;
        for (int i = 0; i < RETURN_SLOTS; i++) {
            ItemStack in = returns.getItem(i);
            if (in.isEmpty()) {
                continue;
            }
            ItemStack leftover = net.insertFromMachine(in.copy(), null, self);
            if (leftover.getCount() != in.getCount()) {
                returns.setItem(i, leftover);
                moved = true;
            }
        }
        for (int i = 0; i < RETURN_TANKS; i++) {
            FluidStack f = returnFluids[i];
            if (!f.isEmpty()) {
                int n = net.insertFluidFromMachine(f.copy(), null, self);
                if (n > 0) {
                    returnFluids[i] = f.copyWithAmount(Math.max(0, f.getAmount() - n));
                    pendingReturnsDirty = true;
                    setChanged();
                    moved = true;
                }
            }
        }
        return moved;
    }

    public List<PatternData> getPatterns() {
        if (patterns == null) {
            List<PatternData> list = new ArrayList<>();
            for (int i = 0; i < SLOTS; i++) {
                PatternData data = container.getItem(i).get(ModDataComponents.PATTERN.get());
                if (data != null && data.isValid()) {
                    list.add(data);
                }
            }
            patterns = list;
        }
        return patterns;
    }

    public boolean hasPattern(PatternData pattern) {
        return getPatterns().contains(pattern);
    }

    private static boolean isMachineBlock(Block block) {
        // never push into network devices, except assembled Mana Saturator parts
        return !(block instanceof GolemNode) || block instanceof SaturatorPartBlock;
    }

    private boolean hasCapabilityOn(BlockPos target, Direction face) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, target, face) != null
                || level.getCapability(Capabilities.FluidHandler.BLOCK, target, face) != null;
    }

    /** Whether a valid target machine stands on a configured output side (considering per-input face overrides). */
    public boolean hasMachine() {
        if (level == null) {
            return false;
        }
        for (Direction dir : BlockEntities.directions(output().direction())) {
            BlockPos target = worldPosition.relative(dir);
            if (!level.isLoaded(target) || !isMachineBlock(level.getBlockState(target).getBlock())) {
                continue;
            }
            if (hasCapabilityOn(target, dir.getOpposite())) {
                return true;
            }
            for (PatternData p : getPatterns()) {
                if (p.mode() == PatternData.Mode.PROCESSING && p.hasInputFaces()) {
                    for (int i = 0; i < p.inputs().size(); i++) {
                        Direction face = p.inputFace(i);
                        if (face != null && hasCapabilityOn(target, face)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Nullable
    public List<ItemStack> tryPush(PatternData pattern) {
        return tryPush(pattern, pattern.inputs());
    }

    /** Unloads items and fluids for one execution into an adjacent machine (round-robin across enabled sides). */
    public List<ItemStack> tryPush(PatternData pattern, List<ItemStack> stacks) {
        List<ItemStack> rejected = new ArrayList<>();
        return tryPushDetailed(pattern, stacks, null, rejected) == PushOutcome.PUSHED ? rejected : null;
    }

    /** Single-pass push returning tri-state outcome (eliminates separate {@link #hasMachine()} capability lookups). */
    public PushOutcome tryPushDetailed(PatternData pattern, List<ItemStack> stacks) {
        return tryPushDetailed(pattern, stacks, null, null);
    }

    /** Single-pass push returning tri-state outcome and optionally collecting any unexpectedly rejected remainder stacks. */
    public PushOutcome tryPushDetailed(PatternData pattern, List<ItemStack> stacks, @Nullable List<ItemStack> rejectedOut) {
        return tryPushDetailed(pattern, stacks, null, rejectedOut);
    }

    private record RoutedItem(ItemStack stack, @Nullable Direction face) {
    }

    private record RoutedFluid(FluidStack fluid, @Nullable Direction face) {
    }

    /**
     * Single-pass atomic push supporting optional per-input machine face overrides (Diamond-Dusted Punch Card).
     * When {@code stackFaces} is non-null, it maps 1:1 to {@code stacks}; otherwise face overrides are derived from {@code pattern}.
     * Simulates every targeted face (grouping inputs/fluids per handler instance) before running any real insertion.
     */
    public PushOutcome tryPushDetailed(PatternData pattern, List<ItemStack> stacks,
                                       @Nullable List<Direction> stackFaces, @Nullable List<ItemStack> rejectedOut) {
        if (level == null || level.isClientSide()) {
            return PushOutcome.NO_MACHINE;
        }
        List<Direction> resolvedFaces = resolveStackFaces(pattern, stacks, stackFaces);
        List<RoutedItem> inputs = new ArrayList<>();
        List<RoutedFluid> fluids = new ArrayList<>();
        boolean hasFaceOverrides = false;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack s = stacks.get(i);
            if (s.isEmpty()) {
                continue;
            }
            Direction face = (resolvedFaces != null && i < resolvedFaces.size()) ? resolvedFaces.get(i) : null;
            if (face != null) {
                hasFaceOverrides = true;
            }
            FluidStack f = FluidGhostItem.fluid(s);
            if (f.isEmpty()) {
                inputs.add(new RoutedItem(s, face));
            } else {
                mergeRoutedFluid(fluids, f, face);
            }
        }

        boolean sawMachine = false;
        Direction[] dirs = BlockEntities.directions(output().direction());
        for (int k = 0; k < dirs.length; k++) {
            Direction dir = dirs[(lastDirection + 1 + k) % dirs.length];
            BlockPos target = worldPosition.relative(dir);
            if (!level.isLoaded(target) || !isMachineBlock(level.getBlockState(target).getBlock())) {
                continue;
            }
            Direction defaultSide = dir.getOpposite();
            if (!hasFaceOverrides) {
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, target, defaultSide);
                IFluidHandler tanks = (handler == null || !fluids.isEmpty())
                        ? level.getCapability(Capabilities.FluidHandler.BLOCK, target, defaultSide) : null;
                if (handler != null || tanks != null) {
                    sawMachine = true;
                }
                List<ItemStack> plainInputs = new ArrayList<>(inputs.size());
                for (RoutedItem in : inputs) {
                    plainInputs.add(in.stack());
                }
                List<FluidStack> plainFluids = new ArrayList<>(fluids.size());
                for (RoutedFluid rf : fluids) {
                    plainFluids.add(rf.fluid());
                }
                if ((!plainInputs.isEmpty() && (handler == null || !canAcceptAll(handler, plainInputs)))
                        || (!plainFluids.isEmpty() && (tanks == null || !canAcceptFluids(tanks, plainFluids)))) {
                    continue;
                }
                for (ItemStack in : plainInputs) {
                    ItemStack rest = ItemHandlerHelper.insertItem(handler, in.copy(), false);
                    if (!rest.isEmpty() && rejectedOut != null) {
                        rejectedOut.add(rest);
                    }
                }
                for (FluidStack f : plainFluids) {
                    int filled = tanks.fill(f.copy(), IFluidHandler.FluidAction.EXECUTE);
                    if (filled < f.getAmount() && rejectedOut != null) {
                        rejectedOut.add(FluidGhostItem.of(f.copyWithAmount(f.getAmount() - filled)));
                    }
                }
                lastDirection = (lastDirection + 1 + k) % dirs.length;
                return PushOutcome.PUSHED;
            }

            // Per-input sided routing: resolve capability per targeted face and simulate atomically across all faces
            IItemHandler[] itemCaps = new IItemHandler[6];
            boolean[] itemQueried = new boolean[6];
            IFluidHandler[] fluidCaps = new IFluidHandler[6];
            boolean[] fluidQueried = new boolean[6];

            boolean missingCap = false;
            boolean candidateHasAnyCap = false;
            java.util.IdentityHashMap<IItemHandler, List<ItemStack>> itemsByHandler = new java.util.IdentityHashMap<>();
            for (RoutedItem in : inputs) {
                Direction face = in.face() != null ? in.face() : defaultSide;
                int idx = face.ordinal();
                if (!itemQueried[idx]) {
                    itemQueried[idx] = true;
                    itemCaps[idx] = level.getCapability(Capabilities.ItemHandler.BLOCK, target, face);
                }
                if (itemCaps[idx] != null) {
                    candidateHasAnyCap = true;
                    itemsByHandler.computeIfAbsent(itemCaps[idx], h -> new ArrayList<>()).add(in.stack());
                } else {
                    missingCap = true;
                }
            }
            java.util.IdentityHashMap<IFluidHandler, List<FluidStack>> fluidsByHandler = new java.util.IdentityHashMap<>();
            for (RoutedFluid rf : fluids) {
                Direction face = rf.face() != null ? rf.face() : defaultSide;
                int idx = face.ordinal();
                if (!fluidQueried[idx]) {
                    fluidQueried[idx] = true;
                    fluidCaps[idx] = level.getCapability(Capabilities.FluidHandler.BLOCK, target, face);
                }
                if (fluidCaps[idx] != null) {
                    candidateHasAnyCap = true;
                    List<FluidStack> list = fluidsByHandler.computeIfAbsent(fluidCaps[idx], h -> new ArrayList<>());
                    mergeFluid(list, rf.fluid());
                } else {
                    missingCap = true;
                }
            }
            if (!candidateHasAnyCap && hasCapabilityOn(target, defaultSide)) {
                candidateHasAnyCap = true;
            }
            if (candidateHasAnyCap) {
                sawMachine = true;
            }
            if (missingCap) {
                continue;
            }

            boolean allFit = true;
            for (var entry : itemsByHandler.entrySet()) {
                if (!canAcceptAll(entry.getKey(), entry.getValue())) {
                    allFit = false;
                    break;
                }
            }
            if (allFit) {
                for (var entry : fluidsByHandler.entrySet()) {
                    if (!canAcceptFluids(entry.getKey(), entry.getValue())) {
                        allFit = false;
                        break;
                    }
                }
            }
            if (!allFit) {
                continue;
            }

            // Every face verified to fit atomically: now execute real insertions
            for (RoutedItem in : inputs) {
                Direction face = in.face() != null ? in.face() : defaultSide;
                ItemStack rest = ItemHandlerHelper.insertItem(itemCaps[face.ordinal()], in.stack().copy(), false);
                if (!rest.isEmpty() && rejectedOut != null) {
                    rejectedOut.add(rest);
                }
            }
            for (RoutedFluid rf : fluids) {
                Direction face = rf.face() != null ? rf.face() : defaultSide;
                int filled = fluidCaps[face.ordinal()].fill(rf.fluid().copy(), IFluidHandler.FluidAction.EXECUTE);
                if (filled < rf.fluid().getAmount() && rejectedOut != null) {
                    rejectedOut.add(FluidGhostItem.of(rf.fluid().copyWithAmount(rf.fluid().getAmount() - filled)));
                }
            }
            lastDirection = (lastDirection + 1 + k) % dirs.length;
            return PushOutcome.PUSHED;
        }
        return sawMachine ? PushOutcome.BUSY : PushOutcome.NO_MACHINE;
    }

    @Nullable
    private static List<Direction> resolveStackFaces(PatternData pattern, List<ItemStack> stacks,
                                                     @Nullable List<Direction> explicit) {
        if (explicit != null) {
            return explicit;
        }
        if (pattern.mode() != PatternData.Mode.PROCESSING || !pattern.hasInputFaces()) {
            return null;
        }
        List<ItemStack> patInputs = pattern.inputs();
        if (stacks.size() == patInputs.size()) {
            List<Direction> out = new ArrayList<>(stacks.size());
            for (int i = 0; i < stacks.size(); i++) {
                out.add(pattern.inputFace(i));
            }
            return out;
        }
        // Fallback when caller stripped empty slots from pattern.inputs()
        List<Direction> nonEmptyFaces = new ArrayList<>();
        for (int i = 0; i < patInputs.size(); i++) {
            if (!patInputs.get(i).isEmpty()) {
                nonEmptyFaces.add(pattern.inputFace(i));
            }
        }
        return nonEmptyFaces.size() == stacks.size() ? nonEmptyFaces : null;
    }

    private static void mergeRoutedFluid(List<RoutedFluid> list, FluidStack f, @Nullable Direction face) {
        for (int i = 0; i < list.size(); i++) {
            RoutedFluid ex = list.get(i);
            if (ex.face() == face && FluidStack.isSameFluidSameComponents(ex.fluid(), f)) {
                list.set(i, new RoutedFluid(ex.fluid().copyWithAmount(ex.fluid().getAmount() + f.getAmount()), face));
                return;
            }
        }
        list.add(new RoutedFluid(f.copy(), face));
    }

    /** Every distinct fluid fits together: each passes fill(SIMULATE) and has its own tank capacity (not sharing one empty tank). */
    private static boolean canAcceptFluids(IFluidHandler tanks, List<FluidStack> fluids) {
        for (FluidStack f : fluids) {
            if (tanks.fill(f.copy(), IFluidHandler.FluidAction.SIMULATE) < f.getAmount()) {
                return false;
            }
        }
        int tankCount = tanks.getTanks();
        if (fluids.size() <= 1 || tankCount <= 0) {
            return true;
        }
        boolean[] usedEmpty = new boolean[tankCount];
        for (int idx = 0; idx < fluids.size(); idx++) {
            FluidStack f = fluids.get(idx);
            long room = 0;
            for (int t = 0; t < tankCount; t++) {
                FluidStack cur = tanks.getFluidInTank(t);
                if (!cur.isEmpty() && FluidStack.isSameFluidSameComponents(cur, f)) {
                    room += Math.max(0, tanks.getTankCapacity(t) - cur.getAmount());
                }
            }
            // Prefer empty tanks specific to this fluid before claiming generic ones
            for (int pass = 0; pass < 2 && room < f.getAmount(); pass++) {
                for (int t = 0; t < tankCount && room < f.getAmount(); t++) {
                    if (usedEmpty[t] || !tanks.getFluidInTank(t).isEmpty() || !tanks.isFluidValid(t, f)) {
                        continue;
                    }
                    int cap = tanks.getTankCapacity(t);
                    if (cap <= 0) {
                        continue;
                    }
                    if (pass == 0) {
                        boolean acceptsOther = false;
                        for (int j = idx + 1; j < fluids.size(); j++) {
                            if (tanks.isFluidValid(t, fluids.get(j))) {
                                acceptsOther = true;
                                break;
                            }
                        }
                        if (acceptsOther) {
                            continue;
                        }
                    }
                    usedEmpty[t] = true;
                    room += cap;
                }
            }
            if (room < f.getAmount()) {
                return false;
            }
        }
        return true;
    }

    private static void mergeFluid(List<FluidStack> list, FluidStack f) {
        for (int i = 0; i < list.size(); i++) {
            if (FluidStack.isSameFluidSameComponents(list.get(i), f)) {
                list.set(i, list.get(i).copyWithAmount(list.get(i).getAmount() + f.getAmount()));
                return;
            }
        }
        list.add(f.copy());
    }

    /** All ingredients fit together across the handler's slots (tracks virtual slot occupancy across multiple stacks). */
    private static boolean canAcceptAll(IItemHandler handler, List<ItemStack> inputs) {
        if (inputs.size() == 1) {
            return ItemHandlerHelper.insertItem(handler, inputs.get(0).copy(), true).isEmpty();
        }
        int slots = handler.getSlots();
        if (slots <= 0) {
            return false;
        }
        ItemStack[] claimed = new ItemStack[slots];
        int[] room = new int[slots];
        for (ItemStack in : inputs) {
            int left = in.getCount();
            for (int s = 0; s < slots && left > 0; s++) {
                if (claimed[s] != null) {
                    if (ItemStack.isSameItemSameComponents(claimed[s], in) && room[s] > 0) {
                        int put = Math.min(left, room[s]);
                        room[s] -= put;
                        left -= put;
                    }
                    continue;
                }
                int slotLimit = handler.getSlotLimit(s);
                if (slotLimit <= 0) {
                    continue;
                }
                int probeCap = Math.min(slotLimit, Math.max(left, in.getMaxStackSize()));
                ItemStack rest = handler.insertItem(s, in.copyWithCount(probeCap), true);
                int free = probeCap - rest.getCount();
                if (free <= 0) {
                    continue;
                }
                int put = Math.min(left, free);
                claimed[s] = in;
                room[s] = free - put;
                left -= put;
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Patterns", container.createTag(registries));
        tag.put("Returns", returns.createTag(registries));
        BlockEntities.saveFluidSlots(tag, "ReturnFluids", returnFluids, registries);
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.putBoolean("Blocking", blocking);
        redstone.save(tag);
        if (customName != null) {
            tag.putString("CustomName", Component.Serializer.toJson(customName, registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        container.fromTag(tag.getList("Patterns", Tag.TAG_COMPOUND), registries);
        returns.fromTag(tag.getList("Returns", Tag.TAG_COMPOUND), registries);
        BlockEntities.loadFluidSlots(tag, "ReturnFluids", returnFluids, registries);
        upgrades.fromTag(tag.getList("Upgrades", Tag.TAG_COMPOUND), registries);
        blocking = tag.getBoolean("Blocking");
        redstone.load(tag);
        customName = tag.contains("CustomName", Tag.TAG_STRING)
                ? parseCustomNameSafe(tag.getString("CustomName"), registries) : null;
        patterns = null;
        pendingReturnsDirty = true;
        upgradesDirty = true;
        flushRetryTicks = RETURN_RETRY;
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput components) {
        super.applyImplicitComponents(components);
        customName = components.get(DataComponents.CUSTOM_NAME);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CUSTOM_NAME, customName);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("CustomName");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (customName != null) {
            tag.putString("CustomName", Component.Serializer.toJson(customName, registries));
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        customName = tag.contains("CustomName", Tag.TAG_STRING)
                ? parseCustomNameSafe(tag.getString("CustomName"), registries) : null;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag, registries);
        }
    }
}
