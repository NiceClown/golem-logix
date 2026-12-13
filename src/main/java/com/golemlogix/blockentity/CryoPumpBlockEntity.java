package com.golemlogix.blockentity;

import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.CryoPumpMath;
import com.golemlogix.system.SourceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.List;

/**
 * Standalone Cryo-Pump block entity: draws water from its rear intake (or pipes/buckets) and consumes
 * snow/ice catalysts to supply Cryo-Source to adjacent and network-joined jars when no magic Source mod is present.
 */
public class CryoPumpBlockEntity extends BlockEntity implements Clearable {
    public static final int WATER_CAPACITY = 8000;
    public static final int DATA_COUNT = 6;

    public static final int STATUS_WORKING = 0;
    public static final int STATUS_NO_WATER = 1;
    public static final int STATUS_NO_CATALYST = 2;
    public static final int STATUS_NO_JAR = 3;
    public static final int STATUS_REDSTONE = 4;
    public static final int STATUS_MAGIC_MOD_PRESENT = 5;
    public static final int STATUS_DISABLED_BY_CONFIG = 6;

    private static final int PERIOD = 10;

    private final List<BlockPos> cells;

    private final FluidTank waterTank = new FluidTank(WATER_CAPACITY, fs -> fs.getFluid().isSame(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final OwnedContainer catalyst = new OwnedContainer(1, this, CryoPumpMath::isCatalyst);
    private final InvWrapper catalystWrapper = new InvWrapper(catalyst);

    private final IFluidHandler fluidHandler = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return waterTank.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return WATER_CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return waterTank.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return waterTank.fill(resource, action);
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

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return catalystWrapper.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return catalystWrapper.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return catalystWrapper.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return catalystWrapper.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return CryoPumpMath.isCatalyst(stack);
        }
    };

    private int catalystCharge;
    private int catalystMax;
    private int status = STATUS_NO_WATER;
    private boolean working;
    private long lastWork = -100;
    private boolean dirty;
    private long lastSync = -100;

    // Quantized visual state last broadcast to clients
    private int sentWater = -1;
    private int sentCharge = -1;
    private int sentChargeMax = -1;
    private int sentStatus = -1;
    private boolean sentWorking;

    // Client-synced visual & animation state (read by CryoPumpRenderer)
    public int clientWater, clientCatalystCharge, clientCatalystMax, clientStatus;
    public float work, workPrev, waterLevel, waterPrev, phase, phasePrev;

    public CryoPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYO_PUMP.get(), pos, state);
        this.cells = List.of(pos.immutable());
    }

    public IFluidHandler fluidHandler() {
        return fluidHandler;
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    public OwnedContainer getCatalyst() {
        return catalyst;
    }

    public FluidStack water() {
        return waterTank.getFluid();
    }

    public int waterAmount() {
        return waterTank.getFluidAmount();
    }

    public int catalystCharge() {
        return catalystCharge;
    }

    public int catalystMax() {
        return catalystMax;
    }

    public int status() {
        return status;
    }

    public boolean isWorking() {
        return working;
    }

    public int ratePerSecond() {
        return GolemConfig.CRYO_PUMP_RATE.get();
    }

    public int waterPerSource() {
        return GolemConfig.CRYO_PUMP_WATER_PER_SOURCE.get();
    }

    public int comparatorSignal() {
        int amt = waterTank.getFluidAmount();
        if (amt <= 0) {
            return 0;
        }
        return Math.max(1, amt * 15 / WATER_CAPACITY);
    }

    public void dropContents() {
        BlockEntities.dropContainers(level, worldPosition, catalyst);
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(catalyst);
    }

    @Override
    public void setChanged() {
        dirty = true;
        super.setChanged();
    }

    public void serverTick() {
        long now = level.getGameTime();
        if (!SourceHelper.cryoPumpEnabled()) {
            setStatus(SourceHelper.cryoPumpConfigMode() == com.golemlogix.system.SourceProviderPolicy.CryoPumpMode.NEVER
                    ? STATUS_DISABLED_BY_CONFIG : STATUS_MAGIC_MOD_PRESENT);
            syncIfNeeded(now);
            return;
        }
        if (level.hasNeighborSignal(worldPosition)) {
            setStatus(STATUS_REDSTONE);
            syncIfNeeded(now);
            return;
        }
        if ((now + worldPosition.asLong()) % PERIOD == 0) {
            pumpStep(now);
        }
        syncIfNeeded(now);
    }

    private void pumpStep(long now) {
        if (WATER_CAPACITY - waterTank.getFluidAmount() >= 1000) {
            trySuckWater();
        }

        // Check jar room first so neither catalyst nor water is wasted when jars are full or absent.
        if (SourceHelper.fillAroundAndNetworks(level, cells, 1, true) <= 0) {
            setStatus(STATUS_NO_JAR);
            return;
        }

        int waterPerSource = GolemConfig.CRYO_PUMP_WATER_PER_SOURCE.get();
        int waterAvail = waterTank.getFluidAmount();
        if (waterAvail < waterPerSource) {
            setStatus(STATUS_NO_WATER);
            return;
        }

        boolean oddStep = (Math.floorDiv(now + worldPosition.asLong(), PERIOD) & 1L) != 0L;
        int batchMax = CryoPumpMath.batchTarget(GolemConfig.CRYO_PUMP_RATE.get(), oddStep);
        if (batchMax <= 0) {
            if (catalystCharge <= 0 && !CryoPumpMath.isCatalyst(catalyst.getItem(0))) {
                setStatus(STATUS_NO_CATALYST);
                return;
            }
            setStatus(STATUS_WORKING);
            lastWork = now;
            return;
        }

        if (catalystCharge <= 0) {
            ItemStack slot = catalyst.getItem(0);
            int val = CryoPumpMath.catalystSource(slot);
            if (val <= 0) {
                setStatus(STATUS_NO_CATALYST);
                return;
            }
            slot.shrink(1);
            catalyst.setChanged();
            catalystCharge = val;
            catalystMax = val;
        }

        int canMake = CryoPumpMath.maxBatchSource(batchMax, catalystCharge, waterAvail, waterPerSource);
        if (canMake <= 0) {
            setStatus(STATUS_NO_WATER);
            return;
        }

        int put = SourceHelper.fillAroundAndNetworks(level, cells, canMake, false);
        if (put <= 0) {
            setStatus(STATUS_NO_JAR);
            return;
        }

        catalystCharge -= put;
        if (catalystCharge <= 0) {
            catalystCharge = 0;
            catalystMax = 0;
        }
        waterTank.drain(put * waterPerSource, IFluidHandler.FluidAction.EXECUTE);
        setStatus(STATUS_WORKING);
        lastWork = now;
        setChanged();
        if (now % 40 < PERIOD) {
            level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.18f, 1.35f);
        }
    }

    private void trySuckWater() {
        Direction facing = getBlockState().getValue(CryoPumpBlock.FACING);
        BlockPos intakePos = worldPosition.relative(facing.getOpposite());
        if (!level.isLoaded(intakePos)) {
            return;
        }
        BlockState bs = level.getBlockState(intakePos);
        FluidState fs = bs.getFluidState();
        if (!fs.isSource() || !Fluids.WATER.isSame(fs.getType())) {
            return;
        }
        if (bs.getBlock() instanceof LiquidBlock) {
            level.setBlock(intakePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            waterTank.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        } else if (bs.hasProperty(BlockStateProperties.WATERLOGGED) && bs.getValue(BlockStateProperties.WATERLOGGED)) {
            level.setBlock(intakePos, bs.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            waterTank.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private void setStatus(int newStatus) {
        boolean nowWorking = newStatus == STATUS_WORKING;
        if (status != newStatus || working != nowWorking) {
            status = newStatus;
            working = nowWorking;
            dirty = true;
        }
    }

    private void syncIfNeeded(long now) {
        if (!dirty && now - lastSync < 10) {
            return;
        }
        if (now - lastSync < 5) {
            return;
        }
        dirty = false;
        int waterMb = waterTank.getFluidAmount();
        int wBucket = waterMb == 0 ? 0 : waterMb == WATER_CAPACITY ? 21 : 1 + (waterMb * 19 / WATER_CAPACITY);
        int cBucket = catalystCharge == 0 ? 0 : 1 + (catalystCharge * 19 / Math.max(1, catalystMax));
        if (wBucket != sentWater || cBucket != sentCharge || catalystMax != sentChargeMax
                || status != sentStatus || working != sentWorking) {
            sentWater = wBucket;
            sentCharge = cBucket;
            sentChargeMax = catalystMax;
            sentStatus = status;
            sentWorking = working;
            lastSync = now;
            BlockEntities.sendUpdate(this);
        }
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> waterTank.getFluidAmount();
                    case 1 -> WATER_CAPACITY;
                    case 2 -> catalystCharge;
                    case 3 -> catalystMax;
                    case 4 -> status;
                    case 5 -> ratePerSecond();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    // ----------------------------------------------------------------- client

    public void clientTick() {
        workPrev = work;
        waterPrev = waterLevel;
        phasePrev = phase;
        boolean active = clientStatus == STATUS_WORKING;
        work += ((active ? 1f : 0f) - work) * (active ? 0.08f : 0.04f);
        float targetWater = Mth.clamp(clientWater / (float) WATER_CAPACITY, 0f, 1f);
        waterLevel += (targetWater - waterLevel) * 0.12f;
        phase += 0.015f + 0.22f * work;
        if (active && level != null && level.getRandom().nextInt(5) == 0) {
            double x = worldPosition.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.55;
            double z = worldPosition.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.55;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, worldPosition.getY() + 0.9, z, 0.0, 0.015, 0.0);
        }
    }

    // ------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Water", waterTank.writeToNBT(registries, new CompoundTag()));
        tag.put("Catalyst", catalyst.createTag(registries));
        tag.putInt("CatalystCharge", catalystCharge);
        tag.putInt("CatalystMax", catalystMax);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        waterTank.readFromNBT(registries, tag.getCompound("Water"));
        catalyst.fromTag(tag.getList("Catalyst", Tag.TAG_COMPOUND), registries);
        catalystCharge = Math.max(0, tag.getInt("CatalystCharge"));
        catalystMax = Math.max(catalystCharge, tag.getInt("CatalystMax"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Water", waterTank.getFluidAmount());
        tag.putInt("Charge", catalystCharge);
        tag.putInt("ChargeMax", catalystMax);
        tag.putInt("Status", status);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientWater = Mth.clamp(tag.getInt("Water"), 0, WATER_CAPACITY);
        clientCatalystCharge = Math.max(0, tag.getInt("Charge"));
        clientCatalystMax = Math.max(clientCatalystCharge, tag.getInt("ChargeMax"));
        clientStatus = tag.contains("Status") ? tag.getInt("Status") : STATUS_NO_WATER;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }
}
