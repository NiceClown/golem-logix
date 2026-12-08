package com.golemlogix.system;

import com.golemlogix.blocks.CryoMixerBlock;
import com.golemlogix.blocks.DistillationTowerBlock;
import com.golemlogix.blocks.EssentiaCauldronBlock;
import com.golemlogix.blocks.HollowGolemHeadBlock;
import com.golemlogix.blocks.ManaSaturatorBlock;
import com.golemlogix.blocks.OuijaBoardBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Resolves the representative machine {@link ItemStack} (icon + display name) for a block fed by a Stamping Gateway
 * (Pattern Provider), supporting Golem Logix processing multiblocks, external mod controller-delegating multiblock parts,
 * fluid-only machines, and un-itemized dummy multiblock parts.
 */
public final class MultiblockTargetResolver {
    /** Maximum Euclidean distance (in blocks) allowed when following a reflected master/controller pointer. */
    public static final int MAX_MASTER_DISTANCE = MultiblockProbeSupport.MAX_MASTER_DISTANCE;

    private MultiblockTargetResolver() {
    }

    /**
     * Finds the first adjacent machine icon around {@code providerPos} (restricted to {@code onlyOut} when non-null).
     * Returns {@link ItemStack#EMPTY} if no eligible machine is adjacent.
     */
    public static ItemStack machineOf(@Nullable Level level, @Nullable BlockPos providerPos, @Nullable Direction onlyOut) {
        if (level == null || providerPos == null) {
            return ItemStack.EMPTY;
        }
        Direction[] dirs = onlyOut == null ? Direction.values() : new Direction[]{onlyOut};
        for (Direction dir : dirs) {
            ItemStack icon = resolveMachineIcon(level, providerPos.relative(dir), dir.getOpposite());
            if (!icon.isEmpty()) {
                return icon;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Resolves the machine icon {@link ItemStack} for {@code targetPos} as seen from {@code faceFromMachineToProvider}.
     * Returns {@link ItemStack#EMPTY} if the target is air, a non-processing {@link GolemNode}, lacks both item and
     * fluid capabilities (unless it is a known Golem Logix processing multiblock), or has no resolvable item icon.
     */
    public static ItemStack resolveMachineIcon(@Nullable Level level, @Nullable BlockPos targetPos,
                                               @Nullable Direction faceFromMachineToProvider) {
        if (level == null || targetPos == null || !level.isLoaded(targetPos)) {
            return ItemStack.EMPTY;
        }
        BlockState state = level.getBlockState(targetPos);
        if (state.isAir()) {
            return ItemStack.EMPTY;
        }
        Block block = state.getBlock();
        boolean golemMultiblock = isGolemProcessingMultiblock(block);
        if (block instanceof GolemNode && !golemMultiblock) {
            return ItemStack.EMPTY;
        }
        boolean hasCapability = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, faceFromMachineToProvider) != null
                || level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, faceFromMachineToProvider) != null;
        if (!hasCapability && !golemMultiblock) {
            return ItemStack.EMPTY;
        }

        BlockEntity targetBe = level.getBlockEntity(targetPos);

        // Tier 1: Golem Logix processing multiblocks & parts
        ItemStack tier1 = resolveTier1GolemMultiblock(block);
        if (tier1 != null) {
            BlockEntity controllerBe = resolveTier1ControllerBe(level, targetPos, state, targetBe);
            return applyDisplayName(tier1, controllerBe, targetBe, null, false);
        }

        // Tier 2: External mod multiblock controller resolution (cached, Throwable-safe)
        BlockPos masterPos = probeMasterPos(targetBe, targetPos, level);
        BlockEntity masterBe = null;
        ItemStack icon = ItemStack.EMPTY;
        if (masterPos != null) {
            BlockState masterState = level.getBlockState(masterPos);
            if (!masterState.isAir()) {
                masterBe = level.getBlockEntity(masterPos);
                icon = iconForBlockState(level, masterPos, masterState);
            }
        }
        if (icon.isEmpty()) {
            icon = iconForBlockState(level, targetPos, state);
        }

        // Tier 3: Un-itemized modded dummy block fallback (3x3x3 same-namespace BlockEntity scan)
        boolean usedFallback = false;
        BlockEntity fallbackBe = null;
        if (icon.isEmpty()) {
            FallbackMatch match = scanSameNamespaceFallback(level, targetPos, block);
            if (match != null) {
                icon = match.icon();
                fallbackBe = match.blockEntity();
                usedFallback = !icon.isEmpty();
            }
        }

        if (icon.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return applyDisplayName(icon, masterBe, targetBe, fallbackBe, usedFallback);
    }

    /** True for Golem Logix processing multiblocks and their parts that may be targeted by a Pattern Provider. */
    public static boolean isGolemProcessingMultiblock(Block block) {
        return block instanceof SaturatorPartBlock
                || block instanceof ManaSaturatorBlock
                || block instanceof CryoMixerBlock
                || block instanceof DistillationTowerBlock
                || block instanceof EssentiaCauldronBlock
                || block instanceof HollowGolemHeadBlock
                || block instanceof OuijaBoardBlock;
    }

    @Nullable
    private static ItemStack resolveTier1GolemMultiblock(Block block) {
        if (block instanceof SaturatorPartBlock || block instanceof ManaSaturatorBlock) {
            return new ItemStack(ModBlocks.MANA_SATURATOR.get());
        }
        if (block instanceof CryoMixerBlock) {
            return new ItemStack(ModBlocks.CRYO_MIXER.get());
        }
        if (block instanceof DistillationTowerBlock) {
            return new ItemStack(ModBlocks.CRYO_DISTILLATION_TOWER.get());
        }
        if (block instanceof HollowGolemHeadBlock || block instanceof EssentiaCauldronBlock) {
            return new ItemStack(ModBlocks.ESSENTIA_CAULDRON.get());
        }
        if (block instanceof OuijaBoardBlock) {
            return new ItemStack(ModBlocks.OUIJA_BOARD.get());
        }
        return null;
    }

    @Nullable
    private static BlockEntity resolveTier1ControllerBe(Level level, BlockPos targetPos, BlockState state,
                                                        @Nullable BlockEntity targetBe) {
        if (state.getBlock() instanceof SaturatorPartBlock) {
            BlockPos ctl = SaturatorPartBlock.controllerOf(targetPos, state);
            return level.isLoaded(ctl) ? level.getBlockEntity(ctl) : null;
        }
        if (state.getBlock() instanceof CryoMixerBlock) {
            return CryoMixerBlock.entityOf(level, targetPos, state);
        }
        if (state.getBlock() instanceof DistillationTowerBlock) {
            return DistillationTowerBlock.entityOf(level, targetPos, state);
        }
        if (state.getBlock() instanceof EssentiaCauldronBlock) {
            return EssentiaCauldronBlock.entityOf(level, targetPos, state);
        }
        return targetBe;
    }

    @Nullable
    static BlockPos probeMasterPos(@Nullable Object blockEntity, BlockPos originPos, @Nullable Level level) {
        if (blockEntity == null) {
            return null;
        }
        List<Method> methods = MultiblockProbeSupport.masterMethodsFor(blockEntity.getClass(), BlockPos.class, BlockEntity.class);
        return MultiblockProbeSupport.probeFirst(blockEntity, methods, raw -> {
            BlockPos candidate = extractMasterPos(raw, level);
            if (candidate == null) {
                return null;
            }
            if (!MultiblockProbeSupport.isValidMasterOffset(
                    originPos.getX(), originPos.getY(), originPos.getZ(),
                    candidate.getX(), candidate.getY(), candidate.getZ())) {
                return null;
            }
            return level == null || level.isLoaded(candidate) ? candidate : null;
        });
    }

    @Nullable
    private static BlockPos extractMasterPos(@Nullable Object result, @Nullable Level level) {
        if (result instanceof BlockPos pos) {
            return pos.immutable();
        }
        if (result instanceof BlockEntity masterBe) {
            if (masterBe.isRemoved()) {
                return null;
            }
            if (level != null && masterBe.getLevel() != null && masterBe.getLevel() != level) {
                return null;
            }
            BlockPos pos = masterBe.getBlockPos();
            return pos == null ? null : pos.immutable();
        }
        return null;
    }

    private static ItemStack iconForBlockState(Level level, BlockPos pos, BlockState state) {
        ItemStack cloned = safeCloneItemStack(state, level, pos);
        if (!cloned.isEmpty()) {
            return cloned;
        }
        return itemOfBlock(state.getBlock());
    }

    @SuppressWarnings("deprecation")
    private static ItemStack safeCloneItemStack(BlockState state, Level level, BlockPos pos) {
        try {
            ItemStack cloned = state.getBlock().getCloneItemStack(level, pos, state);
            return cloned == null ? ItemStack.EMPTY : cloned;
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

    private static ItemStack itemOfBlock(Block block) {
        Item item = block.asItem();
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private record FallbackMatch(ItemStack icon, BlockEntity blockEntity) {
    }

    @Nullable
    private static FallbackMatch scanSameNamespaceFallback(Level level, BlockPos targetPos, Block targetBlock) {
        String namespace = BuiltInRegistries.BLOCK.getKey(targetBlock).getNamespace();
        BlockPos bestPos = null;
        BlockState bestState = null;
        BlockEntity bestBe = null;
        boolean bestIsMenu = false;
        int bestDistSq = Integer.MAX_VALUE;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos pos = targetPos.offset(dx, dy, dz);
                    if (!level.isLoaded(pos)) {
                        continue;
                    }
                    BlockState neighborState = level.getBlockState(pos);
                    if (neighborState.isAir()) {
                        continue;
                    }
                    Block neighborBlock = neighborState.getBlock();
                    if (!namespace.equals(BuiltInRegistries.BLOCK.getKey(neighborBlock).getNamespace())) {
                        continue;
                    }
                    if (neighborBlock.asItem() == Items.AIR) {
                        continue;
                    }
                    BlockEntity neighborBe = level.getBlockEntity(pos);
                    if (neighborBe == null) {
                        continue;
                    }
                    boolean isMenu = neighborBe instanceof MenuProvider;
                    int distSq = dx * dx + dy * dy + dz * dz;
                    int bx = bestPos == null ? 0 : bestPos.getX();
                    int by = bestPos == null ? 0 : bestPos.getY();
                    int bz = bestPos == null ? 0 : bestPos.getZ();
                    if (MultiblockProbeSupport.isBetterFallback(
                            isMenu, distSq, pos.getX(), pos.getY(), pos.getZ(),
                            bestIsMenu, bestDistSq, bx, by, bz, bestPos != null)) {
                        bestPos = pos;
                        bestState = neighborState;
                        bestBe = neighborBe;
                        bestIsMenu = isMenu;
                        bestDistSq = distSq;
                    }
                }
            }
        }
        if (bestPos == null || bestState == null || bestBe == null) {
            return null;
        }
        ItemStack icon = iconForBlockState(level, bestPos, bestState);
        return icon.isEmpty() ? null : new FallbackMatch(icon, bestBe);
    }

    private static ItemStack applyDisplayName(ItemStack icon, @Nullable BlockEntity masterBe,
                                              @Nullable BlockEntity targetBe, @Nullable BlockEntity fallbackBe,
                                              boolean usedFallback) {
        ItemStack out = icon.copyWithCount(1);
        Component customName = customNameOf(masterBe);
        if (customName == null) {
            customName = customNameOf(targetBe);
        }
        if (customName == null) {
            customName = customNameOf(fallbackBe);
        }
        if (customName != null) {
            out.set(DataComponents.CUSTOM_NAME, customName);
            return out;
        }
        if (usedFallback) {
            Component menuName = menuDisplayNameOf(targetBe);
            if (menuName == null) {
                menuName = menuDisplayNameOf(fallbackBe);
            }
            if (menuName != null) {
                out.set(DataComponents.ITEM_NAME, menuName);
            }
        }
        return out;
    }

    @Nullable
    private static Component customNameOf(@Nullable BlockEntity be) {
        if (!(be instanceof Nameable nameable)) {
            return null;
        }
        try {
            if (!nameable.hasCustomName()) {
                return null;
            }
            Component name = nameable.getCustomName();
            return name != null && !name.getString().isEmpty() ? name : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static Component menuDisplayNameOf(@Nullable BlockEntity be) {
        if (!(be instanceof MenuProvider provider)) {
            return null;
        }
        try {
            Component name = provider.getDisplayName();
            return name != null && !name.getString().isEmpty() ? name : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
