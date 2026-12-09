package com.golemlogix.system;

import com.golemlogix.blockentity.*;
import com.golemlogix.blocks.*;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.data.CaliperSettingsData;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.UpgradeItem;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

import static com.golemlogix.data.CaliperSettingsData.*;

/**
 * Unified snapshot copy/paste & upgrade reconciliation logic for the Brass Setting Caliper across all Golem Logix machines.
 * Resolves multiblock parts to their master BlockEntity and reconciles installed upgrades against the player's inventory
 * without ever voiding or duplicating items.
 */
public final class CaliperTransfers {
    private CaliperTransfers() {
    }

    public record Target(BlockPos pos, BlockState state, BlockEntity be) {
    }

    public record UpgradeResult(int installed, int removed, int missing, boolean changed) {
        public static final UpgradeResult NONE = new UpgradeResult(0, 0, 0, false);
    }

    public record ApplyResult(boolean applied, int installedUpgrades, int removedUpgrades, int missingUpgrades) {
        public static final ApplyResult INCOMPATIBLE = new ApplyResult(false, 0, 0, 0);
    }

    /** Resolves a clicked block (including any multiblock half or slave part) to its canonical master BlockEntity. */
    @Nullable
    public static Target resolveTarget(Level level, BlockPos clickedPos) {
        if (!level.isLoaded(clickedPos)) {
            return null;
        }
        BlockState state = level.getBlockState(clickedPos);
        Block block = state.getBlock();
        BlockEntity be = null;

        if (block instanceof CopperDriveBayBlock) {
            be = CopperDriveBayBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof MainframePartBlock) {
            BlockPos master = MainframePartBlock.controllerOf(clickedPos, state);
            be = level.isLoaded(master) ? level.getBlockEntity(master) : null;
        } else if (block instanceof CatalogPartBlock) {
            BlockPos master = CatalogPartBlock.controllerOf(clickedPos, state);
            be = level.isLoaded(master) ? level.getBlockEntity(master) : null;
        } else if (block instanceof SaturatorPartBlock) {
            BlockPos master = SaturatorPartBlock.controllerOf(clickedPos, state);
            be = level.isLoaded(master) ? level.getBlockEntity(master) : null;
        } else if (block instanceof DistillationTowerBlock) {
            be = DistillationTowerBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof CryoMixerBlock) {
            be = CryoMixerBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof PrometheusCageBlock) {
            be = PrometheusCageBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof LogicalManaReceiverBlock) {
            be = LogicalManaReceiverBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof EssentiaCauldronBlock) {
            be = EssentiaCauldronBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof TelegraphBlock) {
            be = TelegraphBlock.entityOf(level, clickedPos, state);
        } else if (block instanceof VisCondenserBlock) {
            be = VisCondenserBlock.entityOf(level, clickedPos, state);
        } else {
            be = level.getBlockEntity(clickedPos);
        }

        if (be == null || !isConfigurable(be)) {
            return null;
        }
        BlockPos masterPos = be.getBlockPos();
        BlockState masterState = level.getBlockState(masterPos);
        return new Target(masterPos, masterState, be);
    }

    public static boolean isConfigurable(BlockEntity be) {
        return be instanceof BusBlockEntity
                || be instanceof PeriscopeBlockEntity
                || be instanceof FormationBusBlockEntity
                || be instanceof AnnihilationBusBlockEntity
                || be instanceof InterfaceBlockEntity
                || be instanceof PatternProviderBlockEntity
                || be instanceof StockManometerBlockEntity
                || be instanceof StockRequesterBlockEntity
                || be instanceof ReelRewinderBlockEntity
                || be instanceof CopperDriveBayBlockEntity
                || be instanceof CryoDiodeBlockEntity
                || be instanceof CryoCalculatorBlockEntity
                || be instanceof CryoMainframeBlockEntity
                || be instanceof CardCatalogBlockEntity
                || be instanceof CryoMixerBlockEntity
                || be instanceof DistillationTowerBlockEntity
                || be instanceof EssentiaCauldronBlockEntity
                || be instanceof PrometheusCageBlockEntity
                || be instanceof OuijaBoardBlockEntity
                || be instanceof LogicalManaReceiverBlockEntity
                || be instanceof ManaSaturatorBlockEntity
                || be instanceof CryoPumpBlockEntity;
    }

    /** Captures a full configuration snapshot from a resolved target machine. */
    public static CaliperSettingsData capture(Level level, Target target) {
        HolderLookup.Provider regs = level.registryAccess();
        BlockEntity be = target.be();
        BlockState state = target.state();
        Identifier sourceId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        CompoundTag tag = new CompoundTag();

        UpgradeContainer upgrades = upgradesOf(be);
        if (upgrades != null) {
            tag.put(KEY_UPGRADES, serializeUpgrades(readUpgradeCounts(upgrades)));
        }

        if (be instanceof BusBlockEntity bus) {
            var data = bus.menuData();
            tag.putInt(KEY_PRIORITY, bus.getPriority());
            tag.putInt(KEY_REDSTONE_MODE, data.get(1));
            if (bus.isExport()) {
                tag.putInt(KEY_ORDER, data.get(2));
            } else {
                tag.putBoolean(KEY_DENY_LIST, data.get(2) != 0);
            }
            tag.put(KEY_FILTERS, bus.getFilters().createTag(regs));
        } else if (be instanceof PeriscopeBlockEntity periscope) {
            var data = periscope.menuData();
            tag.putInt(KEY_PRIORITY, periscope.getPriority());
            tag.putInt(KEY_REDSTONE_MODE, data.get(1));
            tag.putInt(KEY_PERISCOPE_ACCESS, data.get(2));
            tag.putBoolean(KEY_DENY_LIST, data.get(3) != 0);
            tag.put(KEY_FILTERS, periscope.getFilters().createTag(regs));
        } else if (be instanceof FormationBusBlockEntity formation) {
            var data = formation.menuData();
            tag.putInt(KEY_REDSTONE_MODE, data.get(1));
            tag.putInt(KEY_ORDER, data.get(2));
            tag.putBoolean(KEY_REPLACE_FLUIDS, formation.replaceFluids());
            tag.put(KEY_FILTERS, formation.getFilters().createTag(regs));
        } else if (be instanceof AnnihilationBusBlockEntity ann) {
            var data = ann.menuData();
            tag.putInt(KEY_REDSTONE_MODE, data.get(0));
            tag.putInt(KEY_ANNIHILATION_MODE, data.get(1));
            tag.putBoolean(KEY_ANNIHILATION_SNEAK, data.get(2) != 0);
            tag.putBoolean(KEY_DENY_LIST, data.get(3) != 0);
            tag.putBoolean(KEY_ANNIHILATION_GROWN, data.get(4) != 0);
            tag.put(KEY_FILTERS, ann.getFilters().createTag(regs));
        } else if (be instanceof InterfaceBlockEntity iface) {
            var data = iface.menuData();
            tag.putInt(KEY_REDSTONE_MODE, data.get(0));
            tag.putInt(KEY_INTERFACE_ITEM_MASK, data.get(1));
            tag.put(KEY_INTERFACE_CONFIG, iface.getConfig().createTag(regs));
            int[] amounts = new int[InterfaceBlockEntity.SLOTS];
            for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
                amounts[i] = iface.amount(i);
            }
            tag.putIntArray(KEY_INTERFACE_AMOUNTS, amounts);
            boolean hasAsp = iface.hasAspirator();
            tag.putBoolean(KEY_INTERFACE_HAS_ASPIRATOR, hasAsp);
            if (hasAsp) {
                AspiratorConfigData.CODEC.encodeStart(regs.createSerializationContext(NbtOps.INSTANCE), iface.aspiratorConfig())
                        .result().ifPresent(nbt -> tag.put(KEY_INTERFACE_ASPIRATOR_CONFIG, nbt));
            }
        } else if (be instanceof PatternProviderBlockEntity provider) {
            var data = provider.menuData();
            tag.putInt(KEY_REDSTONE_MODE, data.get(1));
            tag.putInt(KEY_PROVIDER_OUTPUT, provider.output().ordinal());
            tag.putBoolean(KEY_PROVIDER_BLOCKING, provider.isBlocking());
        } else if (be instanceof StockManometerBlockEntity mano) {
            ItemStack f = mano.getFilter().getItem(0);
            if (!f.isEmpty()) {
                tag.put(KEY_MANOMETER_FILTER, NbtBridge.saveItem(f, regs));
            }
            tag.putInt(KEY_MANOMETER_MODE, mano.getMode());
            tag.putInt(KEY_MANOMETER_THRESHOLD, mano.getThreshold());
            tag.putInt(KEY_MANOMETER_HYSTERESIS, mano.getHysteresis());
        } else if (be instanceof StockRequesterBlockEntity req) {
            tag.put(KEY_FILTERS, saveContainerTag(req.getFilters(), regs));
        } else if (be instanceof ReelRewinderBlockEntity rewinder) {
            tag.putInt(KEY_REDSTONE_MODE, rewinder.redstone().mode().ordinal());
            tag.putInt(KEY_REWINDER_DIR, rewinder.directionMode());
            tag.putInt(KEY_REWINDER_POLICY, rewinder.completionPolicy());
        } else if (be instanceof CopperDriveBayBlockEntity bay) {
            tag.putInt(KEY_PRIORITY, bay.getPriority());
        } else if (be instanceof CryoCalculatorBlockEntity calc) {
            tag.putInt(KEY_REDSTONE_MODE, calc.menuData().get(0));
        } else if (be instanceof CryoMainframeBlockEntity mf) {
            tag.putInt(KEY_REDSTONE_MODE, mf.menuData().get(0));
        } else if (be instanceof CardCatalogBlockEntity cat) {
            tag.putInt(KEY_REDSTONE_MODE, cat.menuData().get(2));
        } else if (be instanceof CryoMixerBlockEntity mixer) {
            var data = mixer.menuData();
            tag.putInt(KEY_MIXER_MODE, data.get(4));
            tag.putInt(KEY_REDSTONE_MODE, data.get(7));
            tag.putBoolean(KEY_AUTO_OUTPUT, mixer.autoOutput());
        } else if (be instanceof OuijaBoardBlockEntity ouija) {
            var data = ouija.menuData();
            tag.putInt(KEY_REDSTONE_MODE, data.get(6));
            tag.putBoolean(KEY_AUTO_OUTPUT, data.get(10) != 0);
        } else if (be instanceof LogicalManaReceiverBlockEntity receiver) {
            tag.putInt(KEY_REDSTONE_MODE, receiver.redstone().mode().ordinal());
        } else if (be instanceof ManaSaturatorBlockEntity sat) {
            EnumMap<UpgradeType, Integer> up = new EnumMap<>(UpgradeType.class);
            if (sat.hasRedstoneModule()) {
                up.put(UpgradeType.REDSTONE, 1);
            }
            tag.put(KEY_UPGRADES, serializeUpgrades(up));
            tag.putInt(KEY_REDSTONE_MODE, sat.redstoneMode().ordinal());
            tag.putBoolean(KEY_AUTO_OUTPUT, sat.autoOutput());
        }

        // Safe freestanding directional FACING (never wall-mounted buses or multiblocks)
        Direction safeFacing = safeRotatableFacing(state);
        if (safeFacing != null) {
            tag.putInt(KEY_FACING, safeFacing.ordinal());
        }

        return new CaliperSettingsData(sourceId, tag);
    }

    /** Applies a saved configuration snapshot onto a resolved target machine and reconciles its upgrades. */
    public static ApplyResult apply(Level level, Target target, CaliperSettingsData snapshot, Player player) {
        HolderLookup.Provider regs = level.registryAccess();
        BlockEntity be = target.be();
        BlockState state = target.state();
        BlockPos pos = target.pos();
        CompoundTag tag = snapshot.payload();
        Identifier targetId = BuiltInRegistries.BLOCK.getKey(state.getBlock());

        boolean appliedAny = false;
        int installed = 0;
        int removed = 0;
        int missing = 0;

        // 1. Reconcile UpgradeContainer if both snapshot and target have upgrades
        UpgradeContainer upgrades = upgradesOf(be);
        if (upgrades != null && snapshot.hasUpgrades()) {
            UpgradeResult ur = reconcileUpgrades(upgrades, snapshot.upgrades(), player);
            installed += ur.installed();
            removed += ur.removed();
            missing += ur.missing();
            if (ur.changed() || targetId.equals(snapshot.sourceBlockId())
                    || anyCompatibleUpgradeSpec(upgrades.spec(), snapshot.upgrades())) {
                appliedAny = true;
            }
        }

        // 2. Apply machine-specific modes, priorities, directions, and filters
        if (be instanceof BusBlockEntity bus) {
            var data = bus.menuData();
            if (tag.contains(KEY_PRIORITY)) {
                bus.setPriority(tag.getIntOr(KEY_PRIORITY, 0));
                appliedAny = true;
            }
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(1, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (bus.isExport() && tag.contains(KEY_ORDER)) {
                data.set(2, tag.getIntOr(KEY_ORDER, FormationBusBlockEntity.IN_ORDER));
                appliedAny = true;
            } else if (!bus.isExport() && tag.contains(KEY_DENY_LIST)) {
                data.set(2, tag.getBooleanOr(KEY_DENY_LIST, false) ? 1 : 0);
                appliedAny = true;
            }
            if (tag.contains(KEY_FILTERS)) {
                bus.getFilters().fromTag(tag.getListOrEmpty(KEY_FILTERS), regs);
                appliedAny = true;
            }
            bus.setChanged();
        } else if (be instanceof PeriscopeBlockEntity periscope) {
            var data = periscope.menuData();
            if (tag.contains(KEY_PRIORITY)) {
                periscope.setPriority(tag.getIntOr(KEY_PRIORITY, 0));
                appliedAny = true;
            }
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(1, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_PERISCOPE_ACCESS)) {
                data.set(2, tag.getIntOr(KEY_PERISCOPE_ACCESS, PeriscopeBlockEntity.BOTH));
                appliedAny = true;
            }
            if (tag.contains(KEY_DENY_LIST)) {
                data.set(3, tag.getBooleanOr(KEY_DENY_LIST, false) ? 1 : 0);
                appliedAny = true;
            }
            if (tag.contains(KEY_FILTERS)) {
                periscope.getFilters().fromTag(tag.getListOrEmpty(KEY_FILTERS), regs);
                appliedAny = true;
            }
            periscope.setChanged();
        } else if (be instanceof FormationBusBlockEntity formation) {
            var data = formation.menuData();
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(1, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_ORDER)) {
                data.set(2, tag.getIntOr(KEY_ORDER, FormationBusBlockEntity.IN_ORDER));
                appliedAny = true;
            }
            if (tag.contains(KEY_REPLACE_FLUIDS)) {
                formation.setReplaceFluids(tag.getBooleanOr(KEY_REPLACE_FLUIDS, true));
                appliedAny = true;
            }
            if (tag.contains(KEY_FILTERS)) {
                formation.getFilters().fromTag(tag.getListOrEmpty(KEY_FILTERS), regs);
                appliedAny = true;
            }
            formation.setChanged();
        } else if (be instanceof AnnihilationBusBlockEntity ann) {
            var data = ann.menuData();
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(0, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_ANNIHILATION_MODE)) {
                data.set(1, tag.getIntOr(KEY_ANNIHILATION_MODE, 0));
                appliedAny = true;
            }
            if (tag.contains(KEY_ANNIHILATION_SNEAK)) {
                data.set(2, tag.getBooleanOr(KEY_ANNIHILATION_SNEAK, false) ? 1 : 0);
                appliedAny = true;
            }
            if (tag.contains(KEY_DENY_LIST)) {
                data.set(3, tag.getBooleanOr(KEY_DENY_LIST, true) ? 1 : 0);
                appliedAny = true;
            }
            if (tag.contains(KEY_ANNIHILATION_GROWN)) {
                data.set(4, tag.getBooleanOr(KEY_ANNIHILATION_GROWN, false) ? 1 : 0);
                appliedAny = true;
            }
            if (tag.contains(KEY_FILTERS)) {
                ann.getFilters().fromTag(tag.getListOrEmpty(KEY_FILTERS), regs);
                appliedAny = true;
            }
            ann.setChanged();
        } else if (be instanceof InterfaceBlockEntity iface) {
            var data = iface.menuData();
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(0, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_INTERFACE_CONFIG)) {
                iface.getConfig().fromTag(tag.getListOrEmpty(KEY_INTERFACE_CONFIG), regs);
                if (tag.contains(KEY_INTERFACE_ITEM_MASK)) {
                    data.set(1, tag.getIntOr(KEY_INTERFACE_ITEM_MASK, 0));
                }
                int[] savedAmounts = tag.getIntArray(KEY_INTERFACE_AMOUNTS).orElse(new int[0]);
                for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
                    ItemStack cfg = iface.getConfig().getItem(i);
                    if (cfg.isEmpty()) {
                        iface.setSlot(i, ItemStack.EMPTY, 0);
                    } else if (i < savedAmounts.length && savedAmounts[i] > 0) {
                        iface.setAmount(i, savedAmounts[i]);
                    }
                }
                appliedAny = true;
            }
            if (tag.contains(KEY_INTERFACE_HAS_ASPIRATOR)) {
                boolean wantAspirator = tag.getBooleanOr(KEY_INTERFACE_HAS_ASPIRATOR, false);
                boolean hadAspirator = iface.hasAspirator();
                if (wantAspirator && !hadAspirator) {
                    ItemStack supplied = player.isCreative()
                            ? new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get())
                            : consumeAspiratorFromPlayer(player);
                    if (!supplied.isEmpty()) {
                        iface.getAspirator().setItem(0, supplied.copyWithCount(1));
                        installed++;
                        appliedAny = true;
                    } else {
                        missing++;
                    }
                } else if (!wantAspirator && hadAspirator) {
                    ItemStack removedStack = iface.aspiratorStack().copy();
                    iface.getAspirator().setItem(0, ItemStack.EMPTY);
                    if (!player.isCreative()) {
                        giveToPlayer(player, removedStack);
                    }
                    removed++;
                    appliedAny = true;
                }
                if (wantAspirator && iface.hasAspirator()) {
                    AspiratorConfigData cfg = AspiratorConfigData.DEFAULT;
                    if (tag.contains(KEY_INTERFACE_ASPIRATOR_CONFIG)) {
                        cfg = AspiratorConfigData.CODEC.parse(
                                        regs.createSerializationContext(NbtOps.INSTANCE),
                                        tag.get(KEY_INTERFACE_ASPIRATOR_CONFIG))
                                .result().orElse(AspiratorConfigData.DEFAULT);
                    }
                    iface.setAspiratorConfig(cfg);
                    appliedAny = true;
                }
            }
            iface.wakeStock();
            iface.setChanged();
        } else if (be instanceof PatternProviderBlockEntity provider) {
            var data = provider.menuData();
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(1, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_PROVIDER_OUTPUT)) {
                provider.setOutput(ProviderOutput.byId(tag.getIntOr(KEY_PROVIDER_OUTPUT, 0)));
                appliedAny = true;
            }
            if (tag.contains(KEY_PROVIDER_BLOCKING)) {
                provider.setBlocking(tag.getBooleanOr(KEY_PROVIDER_BLOCKING, false));
                appliedAny = true;
            }
            provider.setChanged();
        } else if (be instanceof StockManometerBlockEntity mano) {
            if (tag.contains(KEY_MANOMETER_MODE) || tag.contains(KEY_MANOMETER_THRESHOLD) || tag.contains(KEY_MANOMETER_FILTER)) {
                ItemStack f = tag.contains(KEY_MANOMETER_FILTER)
                        ? NbtBridge.loadItem(regs, tag.getCompoundOrEmpty(KEY_MANOMETER_FILTER)).orElse(ItemStack.EMPTY)
                        : ItemStack.EMPTY;
                mano.getFilter().setItem(0, f);
                if (tag.contains(KEY_MANOMETER_MODE)) {
                    mano.setMode(tag.getIntOr(KEY_MANOMETER_MODE, StockManometerBlockEntity.MODE_ABOVE));
                }
                if (tag.contains(KEY_MANOMETER_THRESHOLD)) {
                    mano.setThreshold(tag.getIntOr(KEY_MANOMETER_THRESHOLD, 100));
                }
                if (tag.contains(KEY_MANOMETER_HYSTERESIS)) {
                    mano.setHysteresis(tag.getIntOr(KEY_MANOMETER_HYSTERESIS, 0));
                }
                mano.setChanged();
                appliedAny = true;
            }
        } else if (be instanceof StockRequesterBlockEntity req) {
            if (tag.contains(KEY_FILTERS)) {
                loadContainerTag(req.getFilters(), tag.getListOrEmpty(KEY_FILTERS), regs);
                req.setChanged();
                appliedAny = true;
            }
        } else if (be instanceof ReelRewinderBlockEntity rewinder) {
            var data = rewinder.menuData();
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(2, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_REWINDER_DIR)) {
                rewinder.setDirectionMode(tag.getIntOr(KEY_REWINDER_DIR, ReelRewinderBlockEntity.REEL_TO_NETWORK));
                appliedAny = true;
            }
            if (tag.contains(KEY_REWINDER_POLICY)) {
                rewinder.setCompletionPolicy(tag.getIntOr(KEY_REWINDER_POLICY, ReelRewinderBlockEntity.WHEN_DONE));
                appliedAny = true;
            }
            rewinder.wake();
            rewinder.setChanged();
        } else if (be instanceof CopperDriveBayBlockEntity bay) {
            if (tag.contains(KEY_PRIORITY)) {
                bay.setPriority(tag.getIntOr(KEY_PRIORITY, 0));
                appliedAny = true;
            }
        } else if (be instanceof CryoCalculatorBlockEntity calc) {
            if (tag.contains(KEY_REDSTONE_MODE)) {
                calc.menuData().set(0, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
        } else if (be instanceof CryoMainframeBlockEntity mf) {
            if (tag.contains(KEY_REDSTONE_MODE)) {
                mf.menuData().set(0, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
        } else if (be instanceof CardCatalogBlockEntity cat) {
            if (tag.contains(KEY_REDSTONE_MODE)) {
                cat.menuData().set(2, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
        } else if (be instanceof CryoMixerBlockEntity mixer) {
            var data = mixer.menuData();
            if (tag.contains(KEY_MIXER_MODE)) {
                data.set(4, tag.getIntOr(KEY_MIXER_MODE, 0));
                appliedAny = true;
            }
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(7, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_AUTO_OUTPUT)) {
                data.set(8, tag.getBooleanOr(KEY_AUTO_OUTPUT, true) ? 1 : 0);
                appliedAny = true;
            }
        } else if (be instanceof OuijaBoardBlockEntity ouija) {
            var data = ouija.menuData();
            if (tag.contains(KEY_REDSTONE_MODE)) {
                data.set(6, tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                appliedAny = true;
            }
            if (tag.contains(KEY_AUTO_OUTPUT)) {
                data.set(10, tag.getBooleanOr(KEY_AUTO_OUTPUT, true) ? 1 : 0);
                appliedAny = true;
            }
        } else if (be instanceof LogicalManaReceiverBlockEntity receiver) {
            if (tag.contains(KEY_REDSTONE_MODE)) {
                receiver.redstone().setMode(RedstoneMode.byId(tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal())));
                receiver.setChanged();
                appliedAny = true;
            }
        } else if (be instanceof ManaSaturatorBlockEntity sat) {
            if (snapshot.hasUpgrades()) {
                boolean wantRedstone = snapshot.upgrades().getOrDefault(UpgradeType.REDSTONE, 0) > 0;
                if (wantRedstone && !sat.hasRedstoneModule()) {
                    if (player.isCreative() || consumeUpgradeFromPlayer(player, UpgradeType.REDSTONE, 1) > 0) {
                        sat.installOrCycleRedstone();
                        installed++;
                        appliedAny = true;
                    } else {
                        missing++;
                    }
                } else if (!wantRedstone && sat.hasRedstoneModule()) {
                    if (sat.removeRedstoneModule()) {
                        if (!player.isCreative()) {
                            giveToPlayer(player, new ItemStack(ModItems.REDSTONE_MODULE.get()));
                        }
                        removed++;
                        appliedAny = true;
                    }
                }
            }
            if (tag.contains(KEY_REDSTONE_MODE) && sat.hasRedstoneModule()) {
                RedstoneMode want = RedstoneMode.byId(tag.getIntOr(KEY_REDSTONE_MODE, RedstoneMode.HIGH.ordinal()));
                for (int guard = 0; guard < RedstoneMode.values().length && sat.redstoneMode() != want; guard++) {
                    sat.installOrCycleRedstone();
                }
                appliedAny = true;
            }
            if (tag.contains(KEY_AUTO_OUTPUT)) {
                if (sat.autoOutput() != tag.getBooleanOr(KEY_AUTO_OUTPUT, true)) {
                    sat.toggleAutoOutput();
                }
                appliedAny = true;
            }
        }

        // 3. Apply safe in-place FACING when source & target are the same freestanding single-block type
        if (targetId.equals(snapshot.sourceBlockId()) && tag.contains(KEY_FACING)) {
            Direction savedFacing = snapshot.facing();
            if (savedFacing != null && applySafeFacing(level, pos, state, savedFacing)) {
                appliedAny = true;
            }
        }

        if (!appliedAny && installed == 0 && removed == 0 && missing == 0) {
            return ApplyResult.INCOMPATIBLE;
        }
        return new ApplyResult(true, installed, removed, missing);
    }

    /**
     * Reconciles a machine's {@link UpgradeContainer} to match {@code desiredMap} (clamped by target {@link UpgradeSpec}).
     * Excess upgrades are returned to the player (or dropped at their feet if inventory is full) - never voided.
     * Missing upgrades are pulled from the player's inventory in Survival or supplied directly in Creative.
     */
    public static UpgradeResult reconcileUpgrades(UpgradeContainer container, Map<UpgradeType, Integer> desiredMap, Player player) {
        UpgradeSpec spec = container.spec();
        int installed = 0;
        int removed = 0;
        int missing = 0;
        boolean changed = false;

        for (UpgradeType type : UpgradeType.values()) {
            int maxAllowed = spec.max(type);
            if (maxAllowed <= 0) {
                continue;
            }
            int desired = Math.min(Math.max(0, desiredMap.getOrDefault(type, 0)), maxAllowed);
            int current = container.count(type);
            if (current == desired) {
                continue;
            }

            if (current > desired) {
                int toRemove = current - desired;
                for (int i = container.getContainerSize() - 1; i >= 0 && toRemove > 0; i--) {
                    if (spec.typeAt(i) != type) {
                        continue;
                    }
                    ItemStack in = container.getItem(i);
                    if (in.isEmpty() || !(in.getItem() instanceof UpgradeItem up) || up.type() != type) {
                        continue;
                    }
                    int take = Math.min(toRemove, in.getCount());
                    ItemStack taken = in.split(take);
                    container.setItem(i, in.isEmpty() ? ItemStack.EMPTY : in);
                    if (!player.isCreative()) {
                        giveToPlayer(player, taken);
                    }
                    toRemove -= take;
                    removed += take;
                    changed = true;
                }
            } else {
                int need = desired - current;
                int room = availableRoom(container, type);
                int toInsert = Math.min(need, room);
                if (toInsert <= 0) {
                    continue;
                }
                int supplied = player.isCreative()
                        ? toInsert
                        : consumeUpgradeFromPlayer(player, type, toInsert);
                if (supplied > 0) {
                    int placed = insertUpgrades(container, type, supplied);
                    if (placed < supplied && !player.isCreative()) {
                        giveToPlayer(player, new ItemStack(upgradeItemFor(type), supplied - placed));
                    }
                    installed += placed;
                    if (placed > 0) {
                        changed = true;
                    }
                }
                if (supplied < toInsert) {
                    missing += (toInsert - supplied);
                }
            }
        }

        if (changed) {
            container.setChanged();
        }
        return new UpgradeResult(installed, removed, missing, changed);
    }

    public static Item upgradeItemFor(UpgradeType type) {
        return switch (type) {
            case SPEED -> ModItems.COMPRESSED_COPROCESSOR.get();
            case CRAFTING -> ModItems.AUTOCRAFT_MODULE.get();
            case REDSTONE -> ModItems.REDSTONE_MODULE.get();
            case FUZZY -> ModItems.FUZZY_CARD.get();
            case TEMPER -> ModItems.PLASMA_TEMPER.get();
        };
    }

    @Nullable
    public static UpgradeContainer upgradesOf(BlockEntity be) {
        if (be instanceof BusBlockEntity b) return b.getUpgrades();
        if (be instanceof PeriscopeBlockEntity b) return b.getUpgrades();
        if (be instanceof FormationBusBlockEntity b) return b.getUpgrades();
        if (be instanceof AnnihilationBusBlockEntity b) return b.getUpgrades();
        if (be instanceof InterfaceBlockEntity b) return b.getUpgrades();
        if (be instanceof PatternProviderBlockEntity b) return b.getUpgrades();
        if (be instanceof StockManometerBlockEntity b) return b.getUpgrades();
        if (be instanceof ReelRewinderBlockEntity b) return b.getUpgrades();
        if (be instanceof CryoCalculatorBlockEntity b) return b.getUpgrades();
        if (be instanceof CryoMainframeBlockEntity b) return b.getUpgrades();
        if (be instanceof CardCatalogBlockEntity b) return b.getUpgrades();
        if (be instanceof CryoMixerBlockEntity b) return b.getUpgrades();
        if (be instanceof DistillationTowerBlockEntity b) return b.getUpgrades();
        if (be instanceof EssentiaCauldronBlockEntity b) return b.getUpgrades();
        if (be instanceof PrometheusCageBlockEntity b) return b.getUpgrades();
        if (be instanceof OuijaBoardBlockEntity b) return b.getUpgrades();
        if (be instanceof LogicalManaReceiverBlockEntity b) return b.getUpgrades();
        return null;
    }

    private static Map<UpgradeType, Integer> readUpgradeCounts(UpgradeContainer upgrades) {
        EnumMap<UpgradeType, Integer> map = new EnumMap<>(UpgradeType.class);
        for (UpgradeType type : UpgradeType.values()) {
            int c = upgrades.count(type);
            if (c > 0) {
                map.put(type, c);
            }
        }
        return map;
    }

    private static boolean anyCompatibleUpgradeSpec(UpgradeSpec spec, Map<UpgradeType, Integer> desired) {
        for (UpgradeType type : UpgradeType.values()) {
            if (spec.max(type) > 0 && desired.getOrDefault(type, 0) > 0) {
                return true;
            }
        }
        return false;
    }

    private static int availableRoom(UpgradeContainer container, UpgradeType type) {
        UpgradeSpec spec = container.spec();
        int perSlot = spec.perSlot(type);
        int room = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (spec.typeAt(i) != type) {
                continue;
            }
            ItemStack in = container.getItem(i);
            if (in.isEmpty()) {
                room += perSlot;
            } else if (in.getItem() instanceof UpgradeItem up && up.type() == type) {
                room += Math.max(0, perSlot - in.getCount());
            }
        }
        return room;
    }

    private static int insertUpgrades(UpgradeContainer container, UpgradeType type, int amount) {
        UpgradeSpec spec = container.spec();
        int perSlot = spec.perSlot(type);
        Item item = upgradeItemFor(type);
        int left = amount;
        // Pass 0: top up existing stacks; Pass 1: fill empty slots
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < container.getContainerSize() && left > 0; i++) {
                if (spec.typeAt(i) != type) {
                    continue;
                }
                ItemStack in = container.getItem(i);
                if (pass == 0) {
                    if (!in.isEmpty() && in.getItem() instanceof UpgradeItem up && up.type() == type) {
                        int add = Math.min(left, perSlot - in.getCount());
                        if (add > 0) {
                            in.grow(add);
                            container.setItem(i, in);
                            left -= add;
                        }
                    }
                } else if (in.isEmpty()) {
                    int add = Math.min(left, perSlot);
                    container.setItem(i, new ItemStack(item, add));
                    left -= add;
                }
            }
        }
        return amount - left;
    }

    private static int consumeUpgradeFromPlayer(Player player, UpgradeType type, int needed) {
        Inventory inv = player.getInventory();
        int taken = 0;
        for (int i = 0; i < inv.getContainerSize() && taken < needed; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !(s.getItem() instanceof UpgradeItem up) || up.type() != type) {
                continue;
            }
            int take = Math.min(needed - taken, s.getCount());
            s.shrink(take);
            if (s.isEmpty()) {
                inv.setItem(i, ItemStack.EMPTY);
            }
            taken += take;
        }
        if (taken > 0) {
            inv.setChanged();
        }
        return taken;
    }

    /** Pulls one {@link AetherialAspiratorItem} from player inventory, preferring an unconfigured default module first. */
    private static ItemStack consumeAspiratorFromPlayer(Player player) {
        Inventory inv = player.getInventory();
        int fallbackSlot = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !(s.getItem() instanceof AetherialAspiratorItem)) {
                continue;
            }
            if (AetherialAspiratorItem.getConfig(s).isDefault()) {
                ItemStack taken = s.split(1);
                if (s.isEmpty()) {
                    inv.setItem(i, ItemStack.EMPTY);
                }
                inv.setChanged();
                return taken;
            }
            if (fallbackSlot < 0) {
                fallbackSlot = i;
            }
        }
        if (fallbackSlot >= 0) {
            ItemStack s = inv.getItem(fallbackSlot);
            ItemStack taken = s.split(1);
            if (s.isEmpty()) {
                inv.setItem(fallbackSlot, ItemStack.EMPTY);
            }
            inv.setChanged();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    private static void giveToPlayer(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    @Nullable
    private static Direction safeRotatableFacing(BlockState state) {
        Block b = state.getBlock();
        if (b instanceof CryoDiodeBlock) {
            return state.getValue(DirectionalBlock.FACING);
        }
        if (b instanceof CryoPumpBlock) {
            return state.getValue(CryoPumpBlock.FACING);
        }
        return null;
    }

    private static boolean applySafeFacing(Level level, BlockPos pos, BlockState state, Direction targetFacing) {
        Block b = state.getBlock();
        if (b instanceof CryoDiodeBlock) {
            if (state.getValue(DirectionalBlock.FACING) != targetFacing) {
                level.setBlock(pos, state.setValue(DirectionalBlock.FACING, targetFacing), Block.UPDATE_ALL);
                GolemNetwork.nodesChanged(level, pos);
                return true;
            }
            return true;
        }
        if (!targetFacing.getAxis().isHorizontal()) {
            return false;
        }
        if (b instanceof CryoPumpBlock) {
            if (state.getValue(CryoPumpBlock.FACING) != targetFacing) {
                level.setBlock(pos, state.setValue(CryoPumpBlock.FACING, targetFacing), Block.UPDATE_ALL);
            }
            return true;
        }
        return false;
    }

    private static ListTag saveContainerTag(Container container, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                list.add(NbtBridge.saveItemInto(s, registries, entry));
            }
        }
        return list;
    }

    private static void loadContainerTag(Container container, ListTag list, HolderLookup.Provider registries) {
        container.clearContent();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompoundOrEmpty(i);
            ItemStack stack = NbtBridge.loadItem(registries, entry).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            int slot = entry.contains("Slot") ? entry.getIntOr("Slot", -1) : -1;
            if (slot >= 0 && slot < container.getContainerSize() && container.getItem(slot).isEmpty()) {
                container.setItem(slot, stack);
            }
        }
    }
}
