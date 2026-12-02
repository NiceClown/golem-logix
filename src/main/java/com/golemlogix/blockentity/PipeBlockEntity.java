package com.golemlogix.blockentity;

import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Pipe block entity: plugs on the sides (a plugged side connects to nothing, which is how neighbouring lines are kept apart
 * so their channels do not mix) and the running snowmen. Plugs are stored here and not in the block state: six
 * flags would multiply the number of pipe states by 64.
 */
public class PipeBlockEntity extends BlockEntity implements Clearable {
    private static final Direction[] DIRS = Direction.values();

    /** Pure-Java topology epoch and render-cache helpers (unit-tested without Minecraft bootstrap). */
    public static final class ClientCacheMath {
        private static int clientTopologyEpoch;

        private ClientCacheMath() {
        }

        public static int clientTopologyEpoch() {
            return clientTopologyEpoch;
        }

        public static void bumpClientTopology() {
            clientTopologyEpoch++;
        }

        public static boolean isCacheHit(Object cachedState, Object state, int cachedPlugs, int plugs) {
            return cachedState != null && cachedState == state && cachedPlugs == plugs;
        }

        /** Opposite direction index in Direction.values() order (0:D, 1:U, 2:N, 3:S, 4:W, 5:E). */
        public static int oppositeIndex(int dirIndex) {
            return dirIndex ^ 1;
        }

        /** Computes the 6-bit terminal mask from precomputed link bitmasks and plug mask. */
        public static int computeTerminalMask(int pipeLinkMask, int anyLinkMask, int plugMask) {
            int mask = plugMask & 63;
            int pipeLinks = Integer.bitCount(pipeLinkMask);
            if (pipeLinks == 1) {
                int singleDir = Integer.numberOfTrailingZeros(pipeLinkMask);
                int oppositeBit = 1 << oppositeIndex(singleDir);
                if ((anyLinkMask & oppositeBit) == 0) {
                    mask |= oppositeBit;
                }
            } else if (pipeLinks == 0 && Integer.bitCount(anyLinkMask) == 1) {
                // a single pipe: a plug only on the blind end, if it has one exit (otherwise it would close off a device)
                int onlyDir = Integer.numberOfTrailingZeros(anyLinkMask);
                int oppositeBit = 1 << oppositeIndex(onlyDir);
                if ((anyLinkMask & oppositeBit) == 0) {
                    mask |= oppositeBit;
                }
            }
            return mask;
        }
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

    public static int clientTopologyEpoch() {
        return ClientCacheMath.clientTopologyEpoch();
    }

    public static void bumpClientTopology() {
        ClientCacheMath.bumpClientTopology();
    }

    private void ensureClientRenderCache(BlockState state) {
        if (state == null || ClientCacheMath.isCacheHit(cachedState, state, cachedPlugs, plugs)) {
            return;
        }
        cachedState = state;
        cachedPlugs = plugs;
        if (!(state.getBlock() instanceof SnowPipeBlock pipe)) {
            cachedTerminalMask = 0;
            cachedHasLamp = false;
            cachedDense = false;
            cachedLampAxisX = false;
            return;
        }
        cachedDense = pipe.isDense();
        cachedHasLamp = SnowPipeBlock.hasLamp(state, worldPosition);
        cachedLampAxisX = SnowPipeBlock.straightAxis(state) == Direction.Axis.X;
        int pipeLinkMask = 0;
        int anyLinkMask = 0;
        for (int i = 0; i < DIRS.length; i++) {
            SnowPipeBlock.Link link = SnowPipeBlock.link(state, DIRS[i]);
            if (link == SnowPipeBlock.Link.PIPE) {
                pipeLinkMask |= 1 << i;
            }
            if (link != SnowPipeBlock.Link.NONE) {
                anyLinkMask |= 1 << i;
            }
        }
        cachedTerminalMask = ClientCacheMath.computeTerminalMask(pipeLinkMask, anyLinkMask, plugs);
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

    private static boolean linksOrBlockChanged(BlockState oldState, BlockState newState) {
        if (oldState == newState) {
            return false;
        }
        if (oldState.getBlock() != newState.getBlock()) {
            return true;
        }
        if (!(newState.getBlock() instanceof SnowPipeBlock)) {
            return false;
        }
        for (EnumProperty<SnowPipeBlock.Link> prop : SnowPipeBlock.LINKS.values()) {
            if (oldState.getValue(prop) != newState.getValue(prop)) {
                return true;
            }
        }
        return false;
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
        BlockState oldState = getBlockState();
        super.setBlockState(state);
        if (level != null && level.isClientSide() && linksOrBlockChanged(oldState, state)) {
            bumpClientTopology();
        }
    }

    @Override
    public void clearContent() {
        plugs = 0;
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByte("Plugs", (byte) plugs);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        plugs = tag.getByte("Plugs") & 63;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putByte("Plugs", (byte) plugs);
        tag.putInt("LampLoad", lampLoad);
        tag.putInt("LampCapacity", lampCapacity);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        int oldPlugs = plugs;
        plugs = tag.getByte("Plugs") & 63;
        lampLoad = tag.getInt("LampLoad");
        lampCapacity = tag.getInt("LampCapacity");
        if (plugs != oldPlugs && level != null && level.isClientSide()) {
            bumpClientTopology();
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }
}
