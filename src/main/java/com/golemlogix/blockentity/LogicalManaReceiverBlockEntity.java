package com.golemlogix.blockentity;

import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.system.LogicalManaReceiverMath;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Logical Mana Receiver block entity: buffers Botania Mana delivered by Mana Spreaders or Mana Sparks and converts
 * it every 10 ticks into Cryo-Source pushed to adjacent and networked jars at a lossless integer ratio (default 25:1).
 * Contains zero Botania imports so Golem Logix stays 100% safe when Botania is absent.
 */
public class LogicalManaReceiverBlockEntity extends BlockEntity implements Clearable {
    public static final int DATA_COUNT = 10;

    public static final int STATUS_WORKING = 0;
    public static final int STATUS_WAITING_MANA = 1;
    public static final int STATUS_NO_JAR = 2;
    public static final int STATUS_REDSTONE = 3;
    public static final int STATUS_DISABLED_BY_CONFIG = 4;
    public static final int STATUS_NO_BOTANIA = 5;

    private static final int PERIOD = LogicalManaReceiverMath.PERIOD_TICKS;

    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.LOGICAL_MANA_RECEIVER, this);
    private final RedstoneControl redstone = new RedstoneControl();
    private final List<BlockPos> cells;

    private int storedMana;
    private int status = STATUS_WAITING_MANA;
    private boolean working;
    private boolean sparkAttached;
    private boolean sparkAttachedForTest;
    private boolean allowConversionWhenDormantForTest;

    public void setAllowConversionWhenDormantForTest(boolean allow) {
        this.allowConversionWhenDormantForTest = allow;
    }
    private long lastReceiveTick = -100;
    private boolean dirty;
    private long lastSync = -100;

    // Last synced visual state
    private int sentMana = -1;
    private int sentMaxMana = -1;
    private int sentStatus = -1;
    private boolean sentWorking;
    private boolean sentSpark;
    private boolean sentReceiving;
    private int sentRate = -1;

    // Client-synced visual state (read by LogicalManaReceiverRenderer & WandHUD)
    public int clientMana;
    public int clientMaxMana = 10000;
    public int clientStatus = STATUS_WAITING_MANA;
    public boolean clientWorking;
    public boolean clientSparkAttached;
    public boolean clientReceiving;
    public int clientRatePerSec = 30;
    public float work, workPrev, phase, phasePrev, needle, needlePrev, receivePulse, receivePulsePrev;

    public LogicalManaReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOGICAL_MANA_RECEIVER.get(), pos, state);
        this.cells = LogicalManaReceiverBlock.cells(pos);
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public RedstoneMode redstoneMode() {
        return redstone.mode();
    }

    public void setRedstoneMode(RedstoneMode mode) {
        redstone.setMode(mode);
        setChanged();
    }

    public int currentMana() {
        return level != null && level.isClientSide() ? clientMana : storedMana;
    }

    public int maxMana() {
        if (level != null && level.isClientSide()) {
            return Math.max(1, clientMaxMana);
        }
        return GolemConfig.SPEC.isLoaded() ? GolemConfig.BOTANIA_RECEIVER_MANA_BUFFER.get() : 10000;
    }

    public int manaPerSource() {
        return GolemConfig.SPEC.isLoaded() ? GolemConfig.BOTANIA_MANA_PER_SOURCE.get() : 25;
    }

    public int ratePerSecond() {
        if (level != null && level.isClientSide()) {
            return Math.max(1, clientRatePerSec);
        }
        int base = GolemConfig.SPEC.isLoaded() ? GolemConfig.BOTANIA_RECEIVER_BASE_SOURCE_PER_SEC.get() : 30;
        int bonus = GolemConfig.SPEC.isLoaded() ? GolemConfig.BOTANIA_RECEIVER_COPROCESSOR_BONUS_PER_SEC.get() : 30;
        return LogicalManaReceiverMath.maxSourcePerSecond(base, bonus, upgrades.count(UpgradeType.SPEED));
    }

    public int status() {
        return level != null && level.isClientSide() ? clientStatus : status;
    }

    public boolean isWorking() {
        return level != null && level.isClientSide() ? clientWorking : working;
    }

    public boolean hasAttachedSpark() {
        if (level == null) {
            return sparkAttachedForTest || sparkAttached;
        }
        if (level.isClientSide()) {
            return clientSparkAttached || sparkAttachedForTest || BotaniaCompat.hasAttachedSpark(level, worldPosition);
        }
        return sparkAttached || sparkAttachedForTest || BotaniaCompat.hasAttachedSpark(level, worldPosition);
    }

    /** Hook for GameTests and dev screenshot rigs to preview or verify Spark orbital ring state. */
    public void setSparkAttachedForTest(boolean attached) {
        this.sparkAttachedForTest = attached;
        this.sparkAttached = attached;
        this.dirty = true;
        setChanged();
    }

    /** Called by {@link com.golemlogix.integration.botania.BotaniaCapabilities} when a Spark attaches to this receiver. */
    public void onSparkAttached() {
        sparkAttached = true;
        dirty = true;
        setChanged();
    }

    public boolean isRedstonePaused() {
        if (level == null) {
            return false;
        }
        boolean powered = level.hasNeighborSignal(worldPosition) || level.hasNeighborSignal(worldPosition.above());
        if (upgrades.has(UpgradeType.REDSTONE)) {
            return !redstone.allows(true, powered, false);
        }
        return powered;
    }

    public boolean canReceiveFromBursts() {
        return SourceHelper.botaniaSourceEnabled() && !isRedstonePaused();
    }

    public boolean isFull() {
        return LogicalManaReceiverMath.isFull(storedMana, maxMana(), isRedstonePaused(), SourceHelper.botaniaSourceEnabled());
    }

    public int availableSpaceForMana() {
        return LogicalManaReceiverMath.availableManaSpace(storedMana, maxMana(), isRedstonePaused(), SourceHelper.botaniaSourceEnabled());
    }

    public void receiveMana(int mana) {
        if (mana == 0) {
            return;
        }
        if (mana > 0 && !SourceHelper.botaniaSourceEnabled() && !allowConversionWhenDormantForTest) {
            return;
        }
        int next = LogicalManaReceiverMath.acceptMana(storedMana, maxMana(), mana);
        if (next != storedMana) {
            storedMana = next;
            if (mana > 0 && level != null) {
                lastReceiveTick = level.getGameTime();
            }
            setChanged();
        }
    }

    public int comparatorSignal() {
        return LogicalManaReceiverMath.comparatorSignal(storedMana, maxMana());
    }

    public void dropContents() {
        BlockEntities.dropContainers(level, worldPosition, upgrades);
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(upgrades);
    }

    @Override
    public void setChanged() {
        dirty = true;
        super.setChanged();
    }

    public void serverTick() {
        long now = level.getGameTime();
        boolean hasSpark = sparkAttachedForTest || BotaniaCompat.hasAttachedSpark(level, worldPosition);
        if (hasSpark != sparkAttached) {
            sparkAttached = hasSpark;
            dirty = true;
        }

        if (!BotaniaCompat.isLoaded() && !allowConversionWhenDormantForTest) {
            setStatus(STATUS_NO_BOTANIA, false);
            syncIfNeeded(now);
            return;
        }
        if (!SourceHelper.botaniaConfigEnabled() && !allowConversionWhenDormantForTest) {
            setStatus(STATUS_DISABLED_BY_CONFIG, false);
            syncIfNeeded(now);
            return;
        }
        if (isRedstonePaused()) {
            setStatus(STATUS_REDSTONE, false);
            syncIfNeeded(now);
            return;
        }

        // Actively pull from nearby Mana Pool Sparks when a Spark is attached and buffer has room
        if (sparkAttached && !isFull() && (now + worldPosition.asLong()) % 5 == 0) {
            BotaniaCompat.tickAttachedSpark(level, worldPosition);
        }

        if ((now + worldPosition.asLong()) % PERIOD == 0) {
            convertMana();
        }
        syncIfNeeded(now);
    }

    private void convertMana() {
        int ratio = manaPerSource();
        int cap = maxMana();
        if (storedMana > cap) {
            storedMana = cap;
            setChanged();
        }
        if (storedMana < ratio) {
            setStatus(STATUS_WAITING_MANA, false);
            return;
        }
        int batchMax = LogicalManaReceiverMath.batchSourceLimit(ratePerSecond(), PERIOD);
        int room = SourceHelper.fillAroundAndBottomNetwork(level, cells, worldPosition, batchMax, true);
        if (room <= 0) {
            setStatus(STATUS_NO_JAR, false);
            return;
        }
        LogicalManaReceiverMath.ConversionStep step = LogicalManaReceiverMath.computeStep(storedMana, ratio, batchMax, room);
        if (step.sourceProduced() <= 0) {
            setStatus(STATUS_WAITING_MANA, false);
            return;
        }
        int delivered = SourceHelper.fillAroundAndBottomNetwork(level, cells, worldPosition, step.sourceProduced(), false);
        if (delivered > 0) {
            storedMana = Math.max(0, storedMana - delivered * ratio);
            setStatus(STATUS_WORKING, true);
            setChanged();
        } else {
            setStatus(STATUS_NO_JAR, false);
        }
    }

    private void setStatus(int nextStatus, boolean nextWorking) {
        if (status != nextStatus || working != nextWorking) {
            status = nextStatus;
            working = nextWorking;
            dirty = true;
        }
    }

    private boolean isReceivingRecently(long now) {
        return now - lastReceiveTick <= 25;
    }

    private void syncIfNeeded(long now) {
        int cap = maxMana();
        int rate = ratePerSecond();
        boolean receiving = isReceivingRecently(now);
        boolean immediate = status != sentStatus || working != sentWorking || sparkAttached != sentSpark || receiving != sentReceiving;
        boolean periodic = (dirty || storedMana != sentMana || cap != sentMaxMana || rate != sentRate) && now - lastSync >= 4;
        if (immediate || periodic) {
            sentMana = storedMana;
            sentMaxMana = cap;
            sentStatus = status;
            sentWorking = working;
            sentSpark = sparkAttached;
            sentReceiving = receiving;
            sentRate = rate;
            dirty = false;
            lastSync = now;
            BlockEntities.sendUpdate(this);
        }
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                int mana = currentMana();
                int cap = maxMana();
                return switch (index) {
                    case 0 -> mana & 0xFFFF;
                    case 1 -> mana >>> 16;
                    case 2 -> cap & 0xFFFF;
                    case 3 -> cap >>> 16;
                    case 4 -> ratePerSecond();
                    case 5 -> status;
                    case 6 -> upgrades.count(UpgradeType.SPEED);
                    case 7 -> redstone.mode().ordinal();
                    case 8 -> hasAttachedSpark() ? 1 : 0;
                    case 9 -> manaPerSource();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 7) {
                    setRedstoneMode(RedstoneMode.byId(value));
                }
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
        phasePrev = phase;
        needlePrev = needle;
        receivePulsePrev = receivePulse;

        boolean active = clientWorking || clientReceiving;
        work += ((active ? 1f : 0f) - work) * (active ? 0.10f : 0.05f);
        receivePulse += ((clientReceiving ? 1f : 0f) - receivePulse) * (clientReceiving ? 0.18f : 0.07f);
        float targetNeedle = clientMaxMana > 0 ? Mth.clamp(clientMana / (float) clientMaxMana, 0f, 1f) : 0f;
        needle += (targetNeedle - needle) * 0.14f;
        phase += 0.025f + 0.17f * work;

        if (level != null && active && level.getRandom().nextInt(5) == 0) {
            double x = worldPosition.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.36;
            double z = worldPosition.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.36;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, worldPosition.getY() + 1.15, z, 0.0, 0.012, 0.0);
        }
    }

    // ------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("StoredMana", storedMana);
        tag.put("Upgrades", upgrades.createTag(registries));
        redstone.save(tag);
        if (sparkAttachedForTest) {
            tag.putBoolean("SparkTest", true);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedMana = Math.max(0, tag.getInt("StoredMana"));
        upgrades.fromTag(tag.getList("Upgrades", Tag.TAG_COMPOUND), registries);
        redstone.load(tag);
        sparkAttachedForTest = tag.getBoolean("SparkTest");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Mana", storedMana);
        tag.putInt("MaxMana", maxMana());
        tag.putInt("Status", status);
        tag.putBoolean("Working", working);
        tag.putBoolean("Spark", sparkAttached || sparkAttachedForTest);
        tag.putBoolean("Receiving", level != null && isReceivingRecently(level.getGameTime()));
        tag.putInt("Rate", ratePerSecond());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientMana = Math.max(0, tag.getInt("Mana"));
        clientMaxMana = Math.max(1, tag.contains("MaxMana") ? tag.getInt("MaxMana") : 10000);
        clientStatus = tag.contains("Status") ? tag.getInt("Status") : STATUS_WAITING_MANA;
        clientWorking = tag.getBoolean("Working");
        clientSparkAttached = tag.getBoolean("Spark");
        clientReceiving = tag.getBoolean("Receiving");
        clientRatePerSec = Math.max(1, tag.contains("Rate") ? tag.getInt("Rate") : 30);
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
