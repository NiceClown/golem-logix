package com.golemlogix.system;

import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.blocks.*;
import com.golemlogix.init.ModSounds;
import com.golemlogix.items.BrassSettingCaliperItem;
import com.golemlogix.menu.GolemMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic, lossless block-rotation engine for the Brass Setting Caliper's Vernier Gimbal Dial.
 * Shared between client (for radial dial candidate generation and 3D preview) and server (for strict
 * authoritative validation and in-place {@link BlockState} updates that preserve any {@link net.minecraft.world.level.block.entity.BlockEntity}).
 */
public final class CaliperRotations {
    /** Compass order for 6-way facing: 4 cardinal directions clockwise, then Up and Down. */
    private static final Direction[] SIX_WAY = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN
    };
    /** Compass order for 4-way horizontal facing: clockwise from North. */
    private static final Direction[] HORIZONTAL_WAY = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };
    /** Hopper output order: 4 horizontal cardinal sides clockwise, then Down. */
    private static final Direction[] HOPPER_WAY = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN
    };
    /** Stamping Gateway output modes: All Sides at 12 o'clock, then 4 cardinal sides clockwise, then Up/Down. */
    private static final ProviderOutput[] PROVIDER_MODES = {
            ProviderOutput.ALL, ProviderOutput.NORTH, ProviderOutput.EAST,
            ProviderOutput.SOUTH, ProviderOutput.WEST, ProviderOutput.UP, ProviderOutput.DOWN
    };
    /** 8 clean 45-degree compass steps for ROTATION_16 (signs, banners, skulls), clockwise from North (8). */
    private static final int[] ROTATION_16_SECTORS = {8, 10, 12, 14, 0, 2, 4, 6};
    private static final String[] ROTATION_16_KEYS = {
            "gui.golem_logix.caliper.rotate.dir.n",
            "gui.golem_logix.caliper.rotate.dir.ne",
            "gui.golem_logix.caliper.rotate.dir.e",
            "gui.golem_logix.caliper.rotate.dir.se",
            "gui.golem_logix.caliper.rotate.dir.s",
            "gui.golem_logix.caliper.rotate.dir.sw",
            "gui.golem_logix.caliper.rotate.dir.w",
            "gui.golem_logix.caliper.rotate.dir.nw"
    };
    private static final Direction[] ROTATION_16_DIRS = {
            Direction.NORTH, null, Direction.EAST, null, Direction.SOUTH, null, Direction.WEST, null
    };

    private CaliperRotations() {
    }

    public record RotationCandidate(BlockState state, Component label, @Nullable Direction direction) {
    }

    public static boolean isHoldingCaliper(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        return player.getMainHandItem().getItem() instanceof BrassSettingCaliperItem
                || player.getOffhandItem().getItem() instanceof BrassSettingCaliperItem;
    }

    /**
     * Whether a {@link CryoVoidValveBlock} at {@code pos} facing {@code facing} backs directly onto
     * a {@link CopperDriveBayBlock} (so {@code ATTACHED = true}).
     */
    public static boolean canAttachValve(Level level, BlockPos pos, Direction facing) {
        if (!facing.getAxis().isHorizontal()) {
            return false;
        }
        BlockPos mountPos = pos.relative(facing.getOpposite());
        return level.isLoaded(mountPos) && level.getBlockState(mountPos).getBlock() instanceof CopperDriveBayBlock;
    }

    /** Returns true if this block is explicitly excluded from single-block in-place rotation. */
    public static boolean isExcluded(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        }
        Block block = state.getBlock();
        if (block instanceof LiquidBlock) {
            return true;
        }
        if (state.getDestroySpeed(level, pos) < 0.0f) {
            return true;
        }

        // Vanilla multi-part and fragile stateful blocks
        if (block instanceof BedBlock
                || block instanceof DoorBlock
                || block instanceof DoublePlantBlock
                || block instanceof PistonHeadBlock
                || block instanceof MovingPistonBlock) {
            return true;
        }
        if (block instanceof PistonBaseBlock && state.hasProperty(PistonBaseBlock.EXTENDED)
                && state.getValue(PistonBaseBlock.EXTENDED)) {
            return true;
        }
        if (block instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE)
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return true;
        }
        // Generic 2-tall double-half guard (covers vanilla, modded, and Golem Logix 2-tall blocks like
        // Atlant, Cryo-Jar, Logical Mana Receiver, Prometheus Cage)
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return true;
        }

        // Golem Logix multi-block structures and assembled controllers
        if (block instanceof CopperDriveBayBlock
                || block instanceof CryoMixerBlock
                || block instanceof DistillationTowerBlock
                || block instanceof EssentiaCauldronBlock
                || block instanceof VisCondenserBlock
                || block instanceof TelegraphBlock
                || block instanceof SaturatorPartBlock
                || block instanceof MainframePartBlock
                || block instanceof CatalogPartBlock
                || block instanceof AtlasPart) {
            return true;
        }
        if (block instanceof CryoMainframeBlock && state.hasProperty(CryoMainframeBlock.FORMED)
                && state.getValue(CryoMainframeBlock.FORMED)) {
            return true;
        }
        if (block instanceof CardCatalogBlock && state.hasProperty(CardCatalogBlock.FORMED)
                && state.getValue(CardCatalogBlock.FORMED)) {
            return true;
        }
        if (block instanceof ManaSaturatorBlock && state.hasProperty(ManaSaturatorBlock.FORMED)
                && state.getValue(ManaSaturatorBlock.FORMED)) {
            return true;
        }

        return false;
    }

    /**
     * Computes the deterministic list of valid {@link RotationCandidate}s for the block at {@code pos}.
     * Returns an empty list if the block is excluded or has fewer than 2 valid survivable orientations.
     */
    public static List<RotationCandidate> candidates(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return List.of();
        }
        BlockState state = level.getBlockState(pos);
        if (isExcluded(level, pos, state)) {
            return List.of();
        }
        Block block = state.getBlock();
        List<RotationCandidate> out = new ArrayList<>();

        // 1. Special Golem Logix: Stamping Gateway (PatternProviderBlock) - All Sides + 6 directions
        if (block instanceof PatternProviderBlock && state.hasProperty(PatternProviderBlock.OUTPUT)) {
            for (ProviderOutput mode : PROVIDER_MODES) {
                BlockState cand = state.setValue(PatternProviderBlock.OUTPUT, mode);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, Component.translatable(mode.key()), mode.direction()));
                }
            }
            return finalizeCandidates(out);
        }

        // 2. Special Golem Logix: Cryo-Void Relief Valve - auto-computes ATTACHED & ACTIVE against adjacent CopperDriveBay
        if (block instanceof CryoVoidValveBlock && state.hasProperty(CryoVoidValveBlock.FACING)) {
            for (Direction dir : HORIZONTAL_WAY) {
                BlockPos mountPos = pos.relative(dir.getOpposite());
                BlockState mountState = level.isLoaded(mountPos) ? level.getBlockState(mountPos) : Blocks.AIR.defaultBlockState();
                boolean attached = mountState.getBlock() instanceof CopperDriveBayBlock;
                boolean active = attached && mountState.hasProperty(GolemProperties.ACTIVE)
                        && mountState.getValue(GolemProperties.ACTIVE);
                BlockState cand = state.setValue(CryoVoidValveBlock.FACING, dir)
                        .setValue(CryoVoidValveBlock.ATTACHED, attached)
                        .setValue(GolemProperties.ACTIVE, active);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, directionLabel(dir), dir));
                }
            }
            return finalizeCandidates(out);
        }

        // 3. General 6-way FACING (CryoDiode, CryoBus/Periscope/Formation/Annihilation, StockManometer, observers, dispensers, pistons, etc.)
        if (state.hasProperty(BlockStateProperties.FACING)) {
            boolean hasBusLinks = isBusWithLinks(block);
            for (Direction dir : SIX_WAY) {
                if (!BlockStateProperties.FACING.getPossibleValues().contains(dir)) {
                    continue;
                }
                BlockState cand = state.setValue(BlockStateProperties.FACING, dir);
                if (hasBusLinks) {
                    cand = BusLinks.connected(cand, level, pos);
                }
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, directionLabel(dir), dir));
                }
            }
            return finalizeCandidates(out);
        }

        // 4. General 4-way HORIZONTAL_FACING (ReelRewinder, StorageTerminals, CryoPump, StockRequester, OuijaBoard, furnaces, stairs, single chests, etc.)
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            for (Direction dir : HORIZONTAL_WAY) {
                if (!BlockStateProperties.HORIZONTAL_FACING.getPossibleValues().contains(dir)) {
                    continue;
                }
                BlockState cand = state.setValue(BlockStateProperties.HORIZONTAL_FACING, dir);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, directionLabel(dir), dir));
                }
            }
            return finalizeCandidates(out);
        }

        // 5. 5-way FACING_HOPPER (Hopper output direction)
        if (state.hasProperty(BlockStateProperties.FACING_HOPPER)) {
            for (Direction dir : HOPPER_WAY) {
                if (!BlockStateProperties.FACING_HOPPER.getPossibleValues().contains(dir)) {
                    continue;
                }
                BlockState cand = state.setValue(BlockStateProperties.FACING_HOPPER, dir);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, directionLabel(dir), dir));
                }
            }
            return finalizeCandidates(out);
        }

        // 6. 3-way AXIS (logs, pillars, chains, deepslate, purpur/quartz/copper pillars)
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            for (Direction.Axis axis : Direction.Axis.VALUES) {
                if (!BlockStateProperties.AXIS.getPossibleValues().contains(axis)) {
                    continue;
                }
                BlockState cand = state.setValue(BlockStateProperties.AXIS, axis);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, axisLabel(axis), null));
                }
            }
            return finalizeCandidates(out);
        }

        // 7. 2-way HORIZONTAL_AXIS (nether portals, etc.)
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
            for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
                if (!BlockStateProperties.HORIZONTAL_AXIS.getPossibleValues().contains(axis)) {
                    continue;
                }
                BlockState cand = state.setValue(BlockStateProperties.HORIZONTAL_AXIS, axis);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, axisLabel(axis), null));
                }
            }
            return finalizeCandidates(out);
        }

        // 8. Standing signs, banners, skulls (ROTATION_16 -> 8 clean 45-degree compass sectors)
        if (state.hasProperty(BlockStateProperties.ROTATION_16)) {
            for (int i = 0; i < ROTATION_16_SECTORS.length; i++) {
                int step = ROTATION_16_SECTORS[i];
                BlockState cand = state.setValue(BlockStateProperties.ROTATION_16, step);
                if (cand.canSurvive(level, pos)) {
                    out.add(new RotationCandidate(cand, Component.translatable(ROTATION_16_KEYS[i]), ROTATION_16_DIRS[i]));
                }
            }
            return finalizeCandidates(out);
        }

        return List.of();
    }

    private static boolean isBusWithLinks(Block block) {
        return block instanceof AbstractBusBlock || block instanceof PeriscopeStorageBusBlock;
    }

    private static List<RotationCandidate> finalizeCandidates(List<RotationCandidate> list) {
        if (list.size() < 2) {
            return List.of();
        }
        // Verify at least 2 distinct BlockStates exist
        BlockState first = list.get(0).state();
        for (int i = 1; i < list.size(); i++) {
            if (!list.get(i).state().equals(first)) {
                return List.copyOf(list);
            }
        }
        return List.of();
    }

    /** Finds the index of {@code currentState} within {@code candidates}, or {@code -1} if none matches. */
    public static int currentIndex(BlockState currentState, List<RotationCandidate> candidates) {
        for (int i = 0; i < candidates.size(); i++) {
            if (candidates.get(i).state().equals(currentState)) {
                return i;
            }
        }
        // Fallback for ROTATION_16 blocks sitting on an odd 22.5-degree sub-step: match closest even step
        if (currentState.hasProperty(BlockStateProperties.ROTATION_16)) {
            int cur = currentState.getValue(BlockStateProperties.ROTATION_16);
            int nearestEven = ((cur + 1) / 2 * 2) & 15;
            for (int i = 0; i < candidates.size(); i++) {
                BlockState s = candidates.get(i).state();
                if (s.hasProperty(BlockStateProperties.ROTATION_16)
                        && s.getValue(BlockStateProperties.ROTATION_16) == nearestEven) {
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * Pure-JVM radial dial geometry helpers (no Minecraft runtime dependencies; directly JUnit-testable).
     */
    public static final class DialMath {
        private DialMath() {
        }

        /**
         * Maps a cursor offset {@code (dx, dy)} from the dial center to a radial sector index
         * {@code [0, count - 1]} clockwise starting from 12 o'clock (top), or {@code -1} inside {@code deadzonePx}.
         */
        public static int sectorForOffset(double dx, double dy, int count, double deadzonePx) {
            if (count <= 0) {
                return -1;
            }
            if (dx * dx + dy * dy < deadzonePx * deadzonePx) {
                return -1;
            }
            // Screen coordinates: +X right, +Y down. Angle 0 = 12 o'clock (0, -1), increasing clockwise.
            double angle = Math.atan2(dx, -dy);
            if (angle < 0.0) {
                angle += Math.PI * 2.0;
            }
            double sectorSize = (Math.PI * 2.0) / count;
            return (int) Math.floor(((angle + sectorSize * 0.5) % (Math.PI * 2.0)) / sectorSize) % count;
        }

        /** Cyclic index step helper for mouse-wheel cycling around the dial. */
        public static int stepIndex(int current, int delta, int count) {
            if (count <= 0) {
                return -1;
            }
            int base = current < 0 ? 0 : current;
            return Math.floorMod(base + delta, count);
        }
    }

    public static int sectorForOffset(double dx, double dy, int count, double deadzonePx) {
        return DialMath.sectorForOffset(dx, dy, count, deadzonePx);
    }

    public static int stepIndex(int current, int delta, int count) {
        return DialMath.stepIndex(current, delta, count);
    }

    /**
     * Server-side authoritative application of a chosen {@link RotationCandidate}.
     * Validates caliper ownership, chunk load, player reach, and Golem Logix network BUILD security,
     * applies the state in-place without destroying any {@link net.minecraft.world.level.block.entity.BlockEntity},
     * invalidates capabilities, refreshes network / valve topology, and plays a mechanical brass ratchet sound.
     */
    public static boolean apply(ServerLevel level, BlockPos pos, Player player, int candidateIndex) {
        if (player == null || player.isSpectator() || !player.isAlive()) {
            return false;
        }
        if (!isHoldingCaliper(player)) {
            return false;
        }
        if (!level.isLoaded(pos) || !player.isWithinBlockInteractionRange(pos, 1.0)) {
            return false;
        }
        if (!player.mayBuild() || !level.mayInteract(player, pos)) {
            return false;
        }
        BlockState currentState = level.getBlockState(pos);
        if (!hasRotationPermission(player, level, pos, currentState)) {
            denySecurity(player);
            return false;
        }

        List<RotationCandidate> list = candidates(level, pos);
        if (candidateIndex < 0 || candidateIndex >= list.size()) {
            return false;
        }
        BlockState targetState = list.get(candidateIndex).state();
        if (targetState.equals(currentState)) {
            return true;
        }
        if (!hasRotationPermission(player, level, pos, targetState)) {
            denySecurity(player);
            return false;
        }
        if (!targetState.canSurvive(level, pos)) {
            return false;
        }

        // Update state in-place (same Block -> BlockEntity and all inventories/upgrades/modes remain 100% intact)
        level.setBlock(pos, targetState, Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
        level.invalidateCapabilities(pos);

        // If a wall-signaling StockManometer rotated, also update redstone on the previously-backed block
        if (currentState.getBlock() instanceof StockManometerBlock && currentState.hasProperty(StockManometerBlock.FACING)) {
            Direction oldBack = currentState.getValue(StockManometerBlock.FACING).getOpposite();
            level.updateNeighborsAt(pos.relative(oldBack), currentState.getBlock());
        }

        // Notify Golem Logix network / valve topology & wake buses
        Block block = targetState.getBlock();
        if (block instanceof GolemNode || currentState.getBlock() instanceof GolemNode) {
            GolemNetwork.nodesChanged(level, pos);
        }
        if (block instanceof CryoVoidValveBlock) {
            CryoVoidValveBlockEntity.bumpTopologyEpoch();
        }
        if (level.getBlockEntity(pos) instanceof BusBlockEntity bus) {
            bus.nudge();
        } else if (level.getBlockEntity(pos) instanceof GolemPlaneBlock.Waking waking) {
            waking.wake();
        }

        level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.PLAYERS, 0.55f, 1.25f);
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.PLAYERS, 0.35f, 1.45f);
        return true;
    }

    private static boolean hasRotationPermission(Player player, ServerLevel level, BlockPos pos, BlockState state) {
        if (!GolemMenu.hasBuildPermission(player, level, pos)) {
            return false;
        }
        if (state.getBlock() instanceof CryoVoidValveBlock
                && state.hasProperty(CryoVoidValveBlock.ATTACHED)
                && state.getValue(CryoVoidValveBlock.ATTACHED)) {
            BlockPos mountPos = pos.relative(state.getValue(CryoVoidValveBlock.FACING).getOpposite());
            return GolemMenu.hasBuildPermission(player, level, mountPos);
        }
        return true;
    }

    private static void denySecurity(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("message.golem_logix.security_denied"));
        }
    }

    public static Component directionLabel(Direction dir) {
        return Component.translatable("gui.golem_logix.provider.output." + dir.getName());
    }

    public static Component axisLabel(Direction.Axis axis) {
        return Component.translatable("gui.golem_logix.caliper.rotate.axis." + axis.getName());
    }
}
