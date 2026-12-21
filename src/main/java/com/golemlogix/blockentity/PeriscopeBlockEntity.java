package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.menu.Priority;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.TargetCaps;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Periscope Storage Bus: attaches an external container or tank to the network with configurable priority,
 * access direction (both / insert-only / extract-only), allow/deny + fuzzy filters, and redstone gating.
 */
public class PeriscopeBlockEntity extends BlockEntity implements Clearable {
    public static final int FILTER_SLOTS = 9;
    public static final int BOTH = 0, INSERT_ONLY = 1, EXTRACT_ONLY = 2;
    /** Monotonic server counter bumped on periscope removal, priority, upgrade, or redstone-gating changes. */
    private static long extMutationEpoch;

    public static long extMutationEpoch() {
        return extMutationEpoch;
    }

    private int priority = 0;
    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.PERISCOPE, this, this::invalidateNetwork);
    private final RedstoneControl redstone = new RedstoneControl();
    private final OwnedContainer filters = new OwnedContainer(FILTER_SLOTS, this, s -> true);
    private int access = BOTH;
    private boolean denyList;
    /** Last observed server-side {@link #storageEnabled()} state (-1 = unknown, 0 = disabled, 1 = enabled). */
    private int lastStorageEnabled = -1;
    /** Per-periscope mutation counter so unrelated periscopes in other networks never invalidate this network's DiskIndex. */
    private long localMutationEpoch = 0;

    public long localMutationEpoch() {
        return localMutationEpoch;
    }

    private void noteExtMutation() {
        localMutationEpoch++;
        extMutationEpoch++;
    }
    @Nullable
    private TargetCaps caps;

    public PeriscopeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PERISCOPE.get(), pos, state);
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int value) {
        this.priority = Mth.clamp(value, -Priority.MAX, Priority.MAX);
        setChanged();
        invalidateNetwork();
    }

    private void invalidateNetwork() {
        if (level != null && !level.isClientSide()) {
            storageEnabled();
            noteExtMutation();
            GolemNetwork.invalidateAt(level, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level == null || !level.isClientSide()) {
            noteExtMutation();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level == null || !level.isClientSide()) {
            noteExtMutation();
        }
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(upgrades);
    }

    public OwnedContainer getFilters() {
        return filters;
    }

    public boolean passes(ItemStack stack) {
        boolean fuzzy = upgrades.has(UpgradeType.FUZZY), any = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filters.getItem(i);
            if (f.isEmpty()) {
                continue;
            }
            any = true;
            if (!BlockEntities.ghostFluid(f).isEmpty()) {
                continue;
            }
            if (Fuzzy.matches(f, stack, fuzzy)) {
                return !denyList;
            }
        }
        return !any || denyList;
    }

    public boolean passes(FluidStack fluid) {
        boolean fuzzy = upgrades.has(UpgradeType.FUZZY), any = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack raw = filters.getItem(i);
            if (raw.isEmpty()) {
                continue;
            }
            any = true;
            FluidStack f = BlockEntities.ghostFluid(raw);
            if (f.isEmpty()) {
                continue;
            }
            boolean match = fuzzy ? FluidStack.isSameFluid(f, fluid) : FluidStack.isSameFluidSameComponents(f, fluid);
            if (match) {
                return !denyList;
            }
        }
        return !any || denyList;
    }

    public boolean mayInsert(ItemStack stack) {
        return access != EXTRACT_ONLY && passes(stack);
    }

    public boolean mayExtract(ItemStack stack) {
        return access != INSERT_ONLY && passes(stack);
    }

    public boolean mayInsert(FluidStack fluid) {
        return access != EXTRACT_ONLY && passes(fluid);
    }

    public boolean mayExtract(FluidStack fluid) {
        return access != INSERT_ONLY && passes(fluid);
    }

    public TargetCaps targetCaps(ServerLevel level, BlockPos target, Direction face) {
        caps = TargetCaps.of(caps, level, target, face, () -> !isRemoved(), () -> {
        });
        return caps;
    }

    public boolean storageEnabled() {
        boolean enabled;
        if (level == null || !upgrades.has(UpgradeType.REDSTONE)) {
            enabled = true;
        } else {
            boolean powered = level.hasNeighborSignal(worldPosition);
            enabled = switch (redstone.mode()) {
                case HIGH -> powered;
                case LOW -> !powered;
                default -> true;
            };
        }
        if (level != null && !level.isClientSide()) {
            lastStorageEnabled = enabled ? 1 : 0;
        }
        return enabled;
    }

    /** Invalidates the network cache only when a redstone-gated periscope actually flips enabled state. */
    public void onNeighborChanged() {
        if (level == null || level.isClientSide() || !upgrades.has(UpgradeType.REDSTONE)) {
            return;
        }
        int prev = lastStorageEnabled;
        boolean now = storageEnabled();
        if (prev < 0 || (prev == 1) != now) {
            invalidateNetwork();
        }
    }

    /** Window data: 0 = priority, 1 = redstone mode, 2 = access (BOTH, INSERT_ONLY, EXTRACT_ONLY), 3 = deny list. */
    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> priority;
                    case 1 -> redstone.mode().ordinal();
                    case 2 -> access;
                    default -> denyList ? 1 : 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) {
                    setPriority(value);
                } else if (index == 1) {
                    RedstoneMode m = RedstoneMode.byId(value);
                    redstone.setMode(m == RedstoneMode.PULSE ? RedstoneMode.IGNORE : m);
                    setChanged();
                    invalidateNetwork();
                } else if (index == 2) {
                    access = Math.floorMod(value, 3);
                    setChanged();
                } else {
                    denyList = value != 0;
                    setChanged();
                }
            }

            @Override
            public int getCount() {
                return 4;
            }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Priority", priority);
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.put("Filters", filters.createTag(registries));
        tag.putInt("Access", access);
        tag.putBoolean("DenyList", denyList);
        redstone.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        priority = tag.getInt("Priority");
        upgrades.fromTag(tag.getList("Upgrades", Tag.TAG_COMPOUND), registries);
        filters.fromTag(tag.getList("Filters", Tag.TAG_COMPOUND), registries);
        access = Math.floorMod(tag.getInt("Access"), 3);
        denyList = tag.getBoolean("DenyList");
        redstone.load(tag);
        lastStorageEnabled = -1;
        if (level == null || !level.isClientSide()) {
            noteExtMutation();
        }
    }
}
