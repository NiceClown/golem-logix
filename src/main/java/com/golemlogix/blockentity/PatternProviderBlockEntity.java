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
import com.golemlogix.system.Transfers;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.Nameable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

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
    /** Return tanks accept any fluid except Liquid Cryo-Source, stacking into matching tanks before empty ones. */
    private final FluidStacksResourceHandler returnFluids = new FluidStacksResourceHandler(RETURN_TANKS, RETURN_TANK_MB) {
        @Override
        public boolean isValid(int index, FluidResource resource) {
            return !CryoSource.is(resource.toStack(1));
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext tx) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            int inserted = 0;
            for (int pass = 0; pass < 2 && inserted < amount; pass++) {
                for (int i = 0; i < size() && inserted < amount; i++) {
                    if ((pass == 0) == (getAmountAsInt(i) > 0 && getResource(i).equals(resource))) {
                        inserted += insert(i, resource, amount - inserted, tx);
                    }
                }
            }
            return inserted;
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            pendingReturnsDirty = true;
            flushRetryTicks = RETURN_RETRY;
            nextFlush = 0;
            setChanged();
        }
    };
    private final ResourceHandler<ItemResource> itemResources = Transfers.insertOnly(VanillaContainerWrapper.of(returns));
    private final ResourceHandler<FluidResource> fluidResources = Transfers.insertOnly(returnFluids);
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

    public ResourceHandler<FluidResource> fluidResources() {
        return fluidResources;
    }

    public FluidStack returnFluid(int i) {
        return Transfers.getFluid(returnFluids, i);
    }

    public ResourceHandler<ItemResource> itemResources() {
        return itemResources;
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
                if (returnFluids.getAmountAsInt(i) > 0) {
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
            FluidStack f = returnFluid(i);
            if (!f.isEmpty()) {
                int n = net.insertFluidFromMachine(f.copy(), null, self);
                if (n > 0) {
                    int left = Math.max(0, f.getAmount() - n);
                    returnFluids.set(i, left == 0 ? FluidResource.EMPTY : FluidResource.of(f), left);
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
        return level.getCapability(Capabilities.Item.BLOCK, target, face) != null
                || level.getCapability(Capabilities.Fluid.BLOCK, target, face) != null;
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

    /** Atomically inserts items and fluids for one execution into an adjacent machine (round-robin across enabled sides). */
    public List<ItemStack> tryPush(PatternData pattern, List<ItemStack> stacks) {
        return tryPushDetailed(pattern, stacks) == PushOutcome.PUSHED ? List.of() : null;
    }

    /** Single-pass push returning tri-state outcome (eliminates separate {@link #hasMachine()} capability lookups). */
    public PushOutcome tryPushDetailed(PatternData pattern, List<ItemStack> stacks) {
        return tryPushDetailed(pattern, stacks, null);
    }

    private record RoutedItem(ItemStack stack, @Nullable Direction face) {
    }

    private record RoutedFluid(FluidStack fluid, @Nullable Direction face) {
    }

    /**
     * Single-pass atomic push supporting optional per-input machine face overrides (Diamond-Dusted Punch Card).
     * When {@code stackFaces} is non-null, it maps 1:1 to {@code stacks}; otherwise face overrides are derived from {@code pattern}.
     */
    public PushOutcome tryPushDetailed(PatternData pattern, List<ItemStack> stacks, @Nullable List<Direction> stackFaces) {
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
                mergeFluid(fluids, f, face);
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
                ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, target, defaultSide);
                ResourceHandler<FluidResource> tanks = (handler == null || !fluids.isEmpty())
                        ? level.getCapability(Capabilities.Fluid.BLOCK, target, defaultSide) : null;
                if (handler != null || tanks != null) {
                    sawMachine = true;
                }
                if ((!inputs.isEmpty() && handler == null) || (!fluids.isEmpty() && tanks == null)) {
                    continue;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    boolean ok = true;
                    for (RoutedItem in : inputs) {
                        if (handler.insert(ItemResource.of(in.stack()), in.stack().getCount(), tx) < in.stack().getCount()) {
                            ok = false;
                            break;
                        }
                    }
                    if (ok) {
                        for (RoutedFluid rf : fluids) {
                            if (tanks.insert(FluidResource.of(rf.fluid()), rf.fluid().getAmount(), tx) < rf.fluid().getAmount()) {
                                ok = false;
                                break;
                            }
                        }
                    }
                    if (ok) {
                        tx.commit();
                        lastDirection = (lastDirection + 1 + k) % dirs.length;
                        return PushOutcome.PUSHED;
                    }
                }
                continue;
            }

            // Per-input sided routing: cache capability lookups per face for this candidate machine
            @SuppressWarnings("unchecked")
            ResourceHandler<ItemResource>[] itemCaps = new ResourceHandler[6];
            boolean[] itemQueried = new boolean[6];
            @SuppressWarnings("unchecked")
            ResourceHandler<FluidResource>[] fluidCaps = new ResourceHandler[6];
            boolean[] fluidQueried = new boolean[6];

            boolean missingCap = false;
            boolean candidateHasAnyCap = false;
            for (RoutedItem in : inputs) {
                Direction face = in.face() != null ? in.face() : defaultSide;
                int idx = face.ordinal();
                if (!itemQueried[idx]) {
                    itemQueried[idx] = true;
                    itemCaps[idx] = level.getCapability(Capabilities.Item.BLOCK, target, face);
                }
                if (itemCaps[idx] != null) {
                    candidateHasAnyCap = true;
                } else {
                    missingCap = true;
                }
            }
            for (RoutedFluid rf : fluids) {
                Direction face = rf.face() != null ? rf.face() : defaultSide;
                int idx = face.ordinal();
                if (!fluidQueried[idx]) {
                    fluidQueried[idx] = true;
                    fluidCaps[idx] = level.getCapability(Capabilities.Fluid.BLOCK, target, face);
                }
                if (fluidCaps[idx] != null) {
                    candidateHasAnyCap = true;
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
            try (Transaction tx = Transaction.openRoot()) {
                boolean ok = true;
                for (RoutedItem in : inputs) {
                    Direction face = in.face() != null ? in.face() : defaultSide;
                    ResourceHandler<ItemResource> handler = itemCaps[face.ordinal()];
                    if (handler.insert(ItemResource.of(in.stack()), in.stack().getCount(), tx) < in.stack().getCount()) {
                        ok = false;
                        break;
                    }
                }
                if (ok) {
                    for (RoutedFluid rf : fluids) {
                        Direction face = rf.face() != null ? rf.face() : defaultSide;
                        ResourceHandler<FluidResource> tanks = fluidCaps[face.ordinal()];
                        if (tanks.insert(FluidResource.of(rf.fluid()), rf.fluid().getAmount(), tx) < rf.fluid().getAmount()) {
                            ok = false;
                            break;
                        }
                    }
                }
                if (ok) {
                    tx.commit();
                    lastDirection = (lastDirection + 1 + k) % dirs.length;
                    return PushOutcome.PUSHED;
                }
            }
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

    private static void mergeFluid(List<RoutedFluid> list, FluidStack f, @Nullable Direction face) {
        for (int i = 0; i < list.size(); i++) {
            RoutedFluid ex = list.get(i);
            if (ex.face() == face && FluidStack.isSameFluidSameComponents(ex.fluid(), f)) {
                list.set(i, new RoutedFluid(ex.fluid().copyWithAmount(ex.fluid().getAmount() + f.getAmount()), face));
                return;
            }
        }
        list.add(new RoutedFluid(f.copy(), face));
    }

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Patterns", container.createTag(registries));
        tag.put("Returns", returns.createTag(registries));
        BlockEntities.saveFluidSlots(tag, "ReturnFluids", returnFluids, registries);
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.putBoolean("Blocking", blocking);
        redstone.save(tag);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        container.fromTag(tag.getListOrEmpty("Patterns"), registries);
        returns.fromTag(tag.getListOrEmpty("Returns"), registries);
        BlockEntities.loadFluidSlots(tag, "ReturnFluids", returnFluids, registries);
        upgrades.fromTag(tag.getListOrEmpty("Upgrades"), registries);
        blocking = tag.getBooleanOr("Blocking", false);
        redstone.load(tag);
        patterns = null;
        pendingReturnsDirty = true;
        upgradesDirty = true;
        flushRetryTicks = RETURN_RETRY;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        BlockEntities.save(this, output, this::saveTag);
        output.storeNullable("CustomName", ComponentSerialization.CODEC, customName);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        BlockEntities.load(input, this::loadTag);
        customName = parseCustomNameSafe(input, "CustomName");
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        customName = components.get(DataComponents.CUSTOM_NAME);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CUSTOM_NAME, customName);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("CustomName");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (customName != null) {
            ComponentSerialization.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), customName)
                    .result().ifPresent(nbt -> tag.put("CustomName", nbt));
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        customName = parseCustomNameSafe(input, "CustomName");
    }

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        BlockEntities.onPreRemove(this, pos, state);
    }
}
