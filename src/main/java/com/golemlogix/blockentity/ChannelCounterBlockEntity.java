package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.GolemNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Channel Counter: once a second it reads the channels running through the node it is fixed to and that node's capacity, and
 * tells the client only of a change.
 * The mode (in use / capacity) is the player's choice and is saved with the block.
 */
public class ChannelCounterBlockEntity extends BlockEntity {
    private int used, capacity;
    private boolean online;
    private boolean showCapacity;

    /** Client-only animation state for the golem's score-card swap gesture (not persisted to NBT). */
    public int clientLastValue = Integer.MIN_VALUE;
    public boolean clientLastMode;
    public boolean clientLastOnline;
    public long clientSwapTick = Long.MIN_VALUE;

    public ChannelCounterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHANNEL_COUNTER.get(), pos, state);
    }

    public int used() {
        return used;
    }

    public int capacity() {
        return capacity;
    }

    public boolean online() {
        return online;
    }

    public boolean showsCapacity() {
        return showCapacity;
    }

    public void toggleMode() {
        showCapacity = !showCapacity;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.playSound(null, worldPosition, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.4f, showCapacity ? 1.3f : 0.9f);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Once a second: the channels running through the node it is fixed to, and the most that node carries. */
    public void serverTick() {
        if (level == null || (level.getGameTime() + worldPosition.asLong()) % 20 != 0) {
            return;
        }
        BlockPos node = com.golemlogix.blocks.ChannelCounterBlock.attached(worldPosition, getBlockState());
        boolean on = false;
        int u = 0, c = 0;
        if (level.isLoaded(node) && level.getBlockState(node).getBlock() instanceof com.golemlogix.system.GolemNode) {
            GolemNetwork net = GolemNetwork.get(level, node);
            GolemNetwork.NodeChannels ch = net.channelsAt(node);
            on = net.hasCore() && net.isOnline() && ch.member();
            u = on ? ch.load() : 0;
            // a node with no limit of its own (the core, a device) shows the network's
            c = on ? (ch.capacity() > 0 && ch.capacity() < 100000 ? ch.capacity() : net.channelCapacity()) : 0;
        }
        if (on != online || u != used || c != capacity) {
            online = on;
            used = u;
            capacity = c;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    protected void saveTag(CompoundTag tag) {
        tag.putBoolean("ShowCapacity", showCapacity);
    }

    protected void loadTag(CompoundTag tag) {
        showCapacity = tag.getBooleanOr("ShowCapacity", false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Used", used);
        tag.putInt("Capacity", capacity);
        tag.putBoolean("Online", online);
        tag.putBoolean("ShowCapacity", showCapacity);
        return tag;
    }

    public void readUpdateTag(CompoundTag tag) {
        used = tag.getIntOr("Used", 0);
        capacity = tag.getIntOr("Capacity", 0);
        online = tag.getBooleanOr("Online", false);
        showCapacity = tag.getBooleanOr("ShowCapacity", false);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput out) {
        super.saveAdditional(out);
        BlockEntities.save(out, this::saveTag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput in) {
        super.loadAdditional(in);
        BlockEntities.load(in, this::loadTag);
    }

    @Override
    public void handleUpdateTag(net.minecraft.world.level.storage.ValueInput in) {
        BlockEntities.load(in, this::readUpdateTag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.world.level.storage.ValueInput in) {
        handleUpdateTag(in);
    }
}
