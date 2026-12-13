package com.golemlogix.blockentity;

import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.CryoPumpMath;
import com.golemlogix.system.NbtBridge;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.system.Transfers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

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

    private final FluidStacksResourceHandler waterTank = new FluidStacksResourceHandler(1, WATER_CAPACITY) {
        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.is(Fluids.WATER);
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            setChanged();
        }
    };
    private final OwnedContainer catalyst = new OwnedContainer(1, this, CryoPumpMath::isCatalyst);

    private final ResourceHandler<FluidResource> fluidResources = Transfers.insertOnly(waterTank);
    private final ResourceHandler<ItemResource> itemResources =
            Transfers.insertOnly(VanillaContainerWrapper.of(catalyst));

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

    public ResourceHandler<FluidResource> fluidResources() {
        return fluidResources;
    }

    public ResourceHandler<ItemResource> itemResources() {
        return itemResources;
    }

    public OwnedContainer getCatalyst() {
        return catalyst;
    }

    public FluidStack water() {
        return Transfers.getFluid(waterTank, 0);
    }

    public int waterAmount() {
        return waterTank.getAmountAsInt(0);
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
        int amt = waterTank.getAmountAsInt(0);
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
        if (WATER_CAPACITY - waterTank.getAmountAsInt(0) >= 1000) {
            trySuckWater();
        }

        // Check jar room first so neither catalyst nor water is wasted when jars are full or absent.
        if (SourceHelper.fillAroundAndNetworks(level, cells, 1, true) <= 0) {
            setStatus(STATUS_NO_JAR);
            return;
        }

        int waterPerSource = GolemConfig.CRYO_PUMP_WATER_PER_SOURCE.get();
        int waterAvail = waterTank.getAmountAsInt(0);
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
        consumeWater(put * waterPerSource);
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
            addWater(1000);
        } else if (bs.hasProperty(BlockStateProperties.WATERLOGGED) && bs.getValue(BlockStateProperties.WATERLOGGED)) {
            level.setBlock(intakePos, bs.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            addWater(1000);
        }
    }

    private void addWater(int mb) {
        int cur = waterTank.getAmountAsInt(0);
        int next = Math.min(WATER_CAPACITY, cur + mb);
        if (next != cur) {
            waterTank.set(0, FluidResource.of(Fluids.WATER), next);
            setChanged();
        }
    }

    private void consumeWater(int mb) {
        int left = Math.max(0, waterTank.getAmountAsInt(0) - mb);
        waterTank.set(0, left == 0 ? FluidResource.EMPTY : waterTank.getResource(0), left);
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
        int waterMb = waterTank.getAmountAsInt(0);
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
                    case 0 -> waterTank.getAmountAsInt(0);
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

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Water", NbtBridge.saveTank(waterTank, registries));
        tag.put("Catalyst", catalyst.createTag(registries));
        tag.putInt("CatalystCharge", catalystCharge);
        tag.putInt("CatalystMax", catalystMax);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        NbtBridge.loadTank(waterTank, registries, tag.getCompoundOrEmpty("Water"));
        catalyst.fromTag(tag.getListOrEmpty("Catalyst"), registries);
        catalystCharge = Math.max(0, tag.getIntOr("CatalystCharge", 0));
        catalystMax = Math.max(catalystCharge, tag.getIntOr("CatalystMax", 0));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Water", waterTank.getAmountAsInt(0));
        tag.putInt("Charge", catalystCharge);
        tag.putInt("ChargeMax", catalystMax);
        tag.putInt("Status", status);
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientWater = Mth.clamp(tag.getIntOr("Water", 0), 0, WATER_CAPACITY);
        clientCatalystCharge = Math.max(0, tag.getIntOr("Charge", 0));
        clientCatalystMax = Math.max(clientCatalystCharge, tag.getIntOr("ChargeMax", 0));
        clientStatus = tag.getIntOr("Status", STATUS_NO_WATER);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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
    public void handleUpdateTag(ValueInput input) {
        BlockEntities.load(input, this::readUpdateTag);
    }

    @Override
    public void onDataPacket(Connection net, ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        BlockEntities.onPreRemove(this, pos, state);
    }
}
