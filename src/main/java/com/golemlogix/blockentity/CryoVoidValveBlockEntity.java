package com.golemlogix.blockentity;

import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.DiskStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Block entity for {@link CryoVoidValveBlock}: holds the 1-slot cassette partitioning bench, tracks attachment
 * to an adjacent {@link CopperDriveBayBlock}, and pulses active/particles when overflow is voided.
 */
public class CryoVoidValveBlockEntity extends BlockEntity implements Clearable {
    /** Monotonic server counter bumped whenever any valve loads, detaches, changes state, or is removed. */
    private static long topologyEpoch;

    public static long topologyEpoch() {
        return topologyEpoch;
    }

    public static void bumpTopologyEpoch() {
        topologyEpoch++;
    }

    private static final int VOID_HOLD_TICKS = 40;
    private static final long PARTICLE_COOLDOWN_TICKS = 4L;

    private final OwnedContainer diskSlot = new OwnedContainer(1, this, DiskStorage::isDisk);
    private int voidHoldTicks;
    private long lastParticleTick = Long.MIN_VALUE;

    public CryoVoidValveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYO_VOID_VALVE.get(), pos, state);
    }

    public OwnedContainer getDiskSlot() {
        return diskSlot;
    }

    /** The adjacent Copper Drive Bay cabinet master entity if this valve is mounted on one, else null. */
    @Nullable
    public CopperDriveBayBlockEntity attachedCabinet() {
        if (level == null) {
            return null;
        }
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof CryoVoidValveBlock) || !state.getValue(CryoVoidValveBlock.ATTACHED)) {
            return null;
        }
        BlockPos mountPos = worldPosition.relative(state.getValue(CryoVoidValveBlock.FACING).getOpposite());
        if (!level.isLoaded(mountPos)) {
            return null;
        }
        BlockState mountState = level.getBlockState(mountPos);
        if (!(mountState.getBlock() instanceof CopperDriveBayBlock)) {
            return null;
        }
        return CopperDriveBayBlock.entityOf(level, mountPos, mountState);
    }

    public boolean isAttachedToCabinet() {
        return attachedCabinet() != null;
    }

    public boolean isVoiding() {
        return voidHoldTicks > 0;
    }

    /** Called by NetworkStorage whenever this valve voids > 0 items or mB of whitelisted overflow. */
    public void onVoided(int amount) {
        if (amount <= 0 || level == null || level.isClientSide()) {
            return;
        }
        voidHoldTicks = VOID_HOLD_TICKS;
        BlockState state = getBlockState();
        if (state.getBlock() instanceof CryoVoidValveBlock && !state.getValue(GolemProperties.ACTIVE)) {
            level.setBlock(worldPosition, state.setValue(GolemProperties.ACTIVE, true),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        if (level instanceof ServerLevel sl) {
            long now = sl.getGameTime();
            if (now - lastParticleTick >= PARTICLE_COOLDOWN_TICKS) {
                lastParticleTick = now;
                Direction facing = state.getBlock() instanceof CryoVoidValveBlock
                        ? state.getValue(CryoVoidValveBlock.FACING) : Direction.NORTH;
                double x = worldPosition.getX() + 0.5 + facing.getStepX() * 0.45;
                double y = worldPosition.getY() + 0.55;
                double z = worldPosition.getZ() + 0.5 + facing.getStepZ() * 0.45;
                sl.sendParticles(ParticleTypes.SNOWFLAKE, x, y, z, 2, 0.08, 0.08, 0.08, 0.02);
                sl.sendParticles(ParticleTypes.WITCH, x, y, z, 2, 0.08, 0.08, 0.08, 0.02);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CryoVoidValveBlockEntity be) {
        boolean wasHolding = be.voidHoldTicks > 0;
        if (wasHolding) {
            be.voidHoldTicks--;
        }
        boolean justExpired = wasHolding && be.voidHoldTicks == 0;
        if (!justExpired && ((level.getGameTime() + pos.getX() + pos.getZ()) % 10L) != 0L) {
            return;
        }
        boolean attached = state.getValue(CryoVoidValveBlock.ATTACHED);
        boolean cabinetActive = false;
        if (attached) {
            BlockPos mountPos = pos.relative(state.getValue(CryoVoidValveBlock.FACING).getOpposite());
            if (level.isLoaded(mountPos)) {
                BlockState mountState = level.getBlockState(mountPos);
                cabinetActive = mountState.getBlock() instanceof CopperDriveBayBlock
                        && mountState.getValue(GolemProperties.ACTIVE);
            }
        }
        boolean desiredActive = cabinetActive || be.voidHoldTicks > 0;
        if (state.getValue(GolemProperties.ACTIVE) != desiredActive) {
            level.setBlock(pos, state.setValue(GolemProperties.ACTIVE, desiredActive),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            bumpTopologyEpoch();
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level == null || !level.isClientSide()) {
            bumpTopologyEpoch();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level == null || !level.isClientSide()) {
            bumpTopologyEpoch();
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (level != null && !level.isClientSide()) {
            bumpTopologyEpoch();
        }
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(diskSlot);
    }

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Disk", diskSlot.createTag(registries));
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        diskSlot.fromTag(tag.getListOrEmpty("Disk"), registries);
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
        BlockEntities.onPreRemove(this, pos, state);
    }
}
