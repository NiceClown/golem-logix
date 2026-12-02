package com.golemlogix.blockentity;

import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.ClientRenderMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pipe block entity: plugs on the sides (a plugged side connects to nothing, which is how neighbouring lines are kept apart
 * so their channels do not mix) and the running snowmen. Plugs are stored here and not in the block state: six
 * flags would multiply the number of pipe states by 64.
 */
public class PipeBlockEntity extends BlockEntity implements Clearable {
    public static int clientTopologyEpoch() {
        return ClientRenderMath.pipeTopologyEpoch();
    }

    public static void bumpClientTopology() {
        ClientRenderMath.bumpPipeTopology();
    }

    private int plugs;
    private transient BlockState cachedState;
    private transient int cachedPlugs = -1;
    private transient int cachedTerminalMask;
    private transient boolean cachedHasLamp;
    private transient boolean cachedDense;
    private transient boolean cachedLampAxisX;

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SNOW_PIPE.get(), pos, state);
    }

    public boolean isPlugged(Direction dir) {
        return (plugs & (1 << dir.ordinal())) != 0;
    }

    public int plugMask() {
        return plugs;
    }

    public int plugCount() {
        return Integer.bitCount(plugs);
    }

    @Override
    public void clearContent() {
        plugs = 0;
    }

    public void setPlugged(Direction dir, boolean on) {
        int before = plugs;
        plugs = on ? plugs | (1 << dir.ordinal()) : plugs & ~(1 << dir.ordinal());
        if (plugs != before) {
            setChanged();
            BlockEntities.sendUpdate(this);
        }
    }

    /** The heat lamp's reading (see SnowPipeBlock.hasLamp): channels running through this pipe and how many it carries. */
    private int lampLoad, lampCapacity;

    public int lampLoad() {
        return lampLoad;
    }

    public int lampCapacity() {
        return lampCapacity;
    }

    /** Server: the network's walk gives a lamp pipe its load; the client hears only of a change. */
    public void setLamp(int load, int capacity) {
        if (load != lampLoad || capacity != lampCapacity) {
            lampLoad = load;
            lampCapacity = capacity;
            BlockEntities.sendUpdate(this, 2);
        }
    }

    /** Whether side dir of the block at pos is closed by a plug (a non-pipe has no plugs). */
    public static boolean plugged(BlockGetter level, BlockPos pos, Direction dir) {
        return level.getBlockEntity(pos) instanceof PipeBlockEntity be && be.isPlugged(dir);
    }

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putByte("Plugs", (byte) plugs);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        plugs = tag.getByteOr("Plugs", (byte) 0) & 63;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putByte("Plugs", (byte) plugs);
        tag.putInt("LampLoad", lampLoad);
        tag.putInt("LampCapacity", lampCapacity);
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        int beforePlugs = plugs;
        plugs = tag.getByteOr("Plugs", (byte) 0) & 63;
        lampLoad = tag.getIntOr("LampLoad", 0);
        lampCapacity = tag.getIntOr("LampCapacity", 0);
        if (level != null && level.isClientSide() && plugs != beforePlugs) {
            bumpClientTopology();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) {
            bumpClientTopology();
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && level.isClientSide()) {
            bumpClientTopology();
        }
        super.setRemoved();
    }

    @Override
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        if (level != null && level.isClientSide() && linksChanged(old, state)) {
            bumpClientTopology();
        }
    }

    private static boolean linksChanged(BlockState old, BlockState state) {
        if (old.getBlock() != state.getBlock()) {
            return true;
        }
        if (!(state.getBlock() instanceof SnowPipeBlock)) {
            return false;
        }
        for (var prop : SnowPipeBlock.LINKS.values()) {
            if (old.getValue(prop) != state.getValue(prop)) {
                return true;
            }
        }
        return false;
    }

    public int cachedTerminalMask(BlockState state) {
        ensureClientRenderCache(state);
        return cachedTerminalMask;
    }

    public boolean cachedHasLamp(BlockState state) {
        ensureClientRenderCache(state);
        return cachedHasLamp;
    }

    public boolean cachedDense(BlockState state) {
        ensureClientRenderCache(state);
        return cachedDense;
    }

    public boolean cachedLampAxisX(BlockState state) {
        ensureClientRenderCache(state);
        return cachedLampAxisX;
    }

    private void ensureClientRenderCache(BlockState state) {
        if (cachedState == state && cachedPlugs == plugs) {
            return;
        }
        cachedState = state;
        cachedPlugs = plugs;
        cachedDense = state.getBlock() instanceof SnowPipeBlock p && p.isDense();
        cachedHasLamp = SnowPipeBlock.hasLamp(state, worldPosition);
        cachedLampAxisX = cachedHasLamp && SnowPipeBlock.straightAxis(state) == Direction.Axis.X;
        cachedTerminalMask = computeTerminalMask(state);
    }

    private int computeTerminalMask(BlockState state) {
        if (!(state.getBlock() instanceof SnowPipeBlock)) {
            return 0;
        }
        int mask = 0;
        int pipeLinks = 0;
        Direction singlePipeDir = null;
        int anyLinks = 0;
        Direction onlyLinkDir = null;
        for (int i = 0; i < BlockEntities.DIRECTIONS.length; i++) {
            Direction d = BlockEntities.DIRECTIONS[i];
            if (isPlugged(d)) {
                mask |= 1 << i;
            }
            SnowPipeBlock.Link link = SnowPipeBlock.link(state, d);
            if (link == SnowPipeBlock.Link.PIPE) {
                pipeLinks++;
                singlePipeDir = d;
            }
            if (link != SnowPipeBlock.Link.NONE) {
                anyLinks++;
                onlyLinkDir = d;
            }
        }
        if (pipeLinks == 1) {
            Direction deadEnd = singlePipeDir.getOpposite();
            if (SnowPipeBlock.link(state, deadEnd) == SnowPipeBlock.Link.NONE) {
                mask |= 1 << deadEnd.ordinal();
            }
        } else if (pipeLinks == 0 && anyLinks == 1) {
            Direction deadEnd = onlyLinkDir.getOpposite();
            if (SnowPipeBlock.link(state, deadEnd) == SnowPipeBlock.Link.NONE) {
                mask |= 1 << deadEnd.ordinal();
            }
        }
        return mask;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        BlockEntities.save(this, output, this::saveTag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        BlockEntities.load(input, this::loadTag);
    }

    @Override
    public void handleUpdateTag(net.minecraft.world.level.storage.ValueInput input) {
        BlockEntities.load(input, this::readUpdateTag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.world.level.storage.ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        BlockEntities.onPreRemove(this, pos, state);
    }
}
