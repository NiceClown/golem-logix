package com.golemlogix.blockentity;

import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.integration.botania.BotaniaReflectiveProxies;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Logical Mana Receiver block entity: buffers incoming Botania Mana (from Spreaders or an attached Mana Spark)
 * and converts it losslessly at 25:1 into Cryo-Source pushed to adjacent and network-connected jars every 10 ticks.
 * Contains zero hard Botania imports so it remains completely dormant and safe without Botania installed.
 */
public class LogicalManaReceiverBlockEntity extends BlockEntity implements Clearable, BotaniaReflectiveProxies.ReceiverTarget {
    public static final int DATA_COUNT = 10;

    public static final int STATUS_WORKING = 0;
    public static final int STATUS_WAITING_MANA = 1;
    public static final int STATUS_NO_JAR = 2;
    public static final int STATUS_REDSTONE = 3;
    public static final int STATUS_DISABLED_BY_CONFIG = 4;
    public static final int STATUS_NO_BOTANIA = 5;

    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.LOGICAL_MANA_RECEIVER, this);
    private final RedstoneControl redstone = new RedstoneControl();
    private final List<BlockPos> cells;

    private int storedMana;
    private int status = STATUS_WAITING_MANA;
    private boolean working;
    private boolean redstonePaused;
    private boolean sparkAttached;
    private boolean testSparkAttached;
    private boolean testAllowDormantConversion;
    private long lastManaReceivedTick = -100L;
    private boolean dirty;
    private long lastSync = -100L;

    // Last synced visual state
    private int sentMana = -1;
    private int sentMaxMana = -1;
    private int sentStatus = -1;
    private boolean sentWorking;
    private boolean sentSparkAttached;
    private int sentRate = -1;
    private boolean sentReceiving;

    // Client-synced state (read by LogicalManaReceiverRenderer & Jade)
    public int clientMana;
    public int clientMaxMana = LogicalManaReceiverMath.DEFAULT_MANA_BUFFER;
    public int clientStatus = STATUS_WAITING_MANA;
    public boolean clientWorking;
    public boolean clientSparkAttached;
    public int clientRate = LogicalManaReceiverMath.DEFAULT_BASE_SOURCE_PER_SECOND;
    public boolean clientReceiving;
    public float work, workPrev, phase, phasePrev, manaFill, manaFillPrev;

    public LogicalManaReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOGICAL_MANA_RECEIVER.get(), pos, state);
        this.cells = LogicalManaReceiverBlock.cells(pos);
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public RedstoneControl redstone() {
        return redstone;
    }

    public int manaPerSource() {
        return GolemConfig.SPEC.isLoaded()
                ? GolemConfig.BOTANIA_MANA_PER_SOURCE.get()
                : LogicalManaReceiverMath.DEFAULT_MANA_PER_SOURCE;
    }

    public int maxMana() {
        if (level != null && level.isClientSide()) {
            return Math.max(1, clientMaxMana);
        }
        return GolemConfig.SPEC.isLoaded()
                ? GolemConfig.BOTANIA_RECEIVER_MANA_BUFFER.get()
                : LogicalManaReceiverMath.DEFAULT_MANA_BUFFER;
    }

    public int maxSourcePerSecond() {
        if (level != null && level.isClientSide()) {
            return clientRate;
        }
        int base = GolemConfig.SPEC.isLoaded()
                ? GolemConfig.BOTANIA_RECEIVER_BASE_SOURCE_PER_SECOND.get()
                : LogicalManaReceiverMath.DEFAULT_BASE_SOURCE_PER_SECOND;
        int bonus = GolemConfig.SPEC.isLoaded()
                ? GolemConfig.BOTANIA_RECEIVER_COPROCESSOR_BONUS_PER_SECOND.get()
                : LogicalManaReceiverMath.DEFAULT_COPROCESSOR_BONUS_PER_SECOND;
        return LogicalManaReceiverMath.ratePerSecond(base, bonus, upgrades.count(UpgradeType.SPEED));
    }

    @Override
    public int currentMana() {
        return level != null && level.isClientSide() ? clientMana : storedMana;
    }

    public int status() {
        return level != null && level.isClientSide() ? clientStatus : status;
    }

    public boolean isWorking() {
        return level != null && level.isClientSide() ? clientWorking : working;
    }

    public boolean isRedstonePaused() {
        if (level == null || level.isClientSide()) {
            return status() == STATUS_REDSTONE;
        }
        boolean hasRedstone = upgrades.has(UpgradeType.REDSTONE);
        if (!hasRedstone) {
            return false;
        }
        boolean powered = level.hasNeighborSignal(worldPosition) || level.hasNeighborSignal(worldPosition.above());
        return !redstone.allows(true, powered, false);
    }

    /**
     * Whether a Botania Mana Spark is attached above this receiver (live {@code botania:mana_spark} entity in the
     * canonical {@code AABB(worldPosition.above())} OR server-synced test/dev flag).
     */
    public boolean hasAttachedSpark() {
        if (level != null && level.isClientSide()) {
            return clientSparkAttached || findAttachedSparkEntity() != null;
        }
        return testSparkAttached || sparkAttached || findAttachedSparkEntity() != null;
    }

    /** Package-private/dev hook so GameTests & DevShots on 26.1.2 can toggle and render the Spark orbital gimbal rings. */
    public void setSparkAttachedForTest(boolean attached) {
        if (this.testSparkAttached != attached) {
            this.testSparkAttached = attached;
            this.sparkAttached = attached || findAttachedSparkEntity() != null;
            this.dirty = true;
            if (level != null && !level.isClientSide()) {
                syncNow(level.getGameTime());
            }
        }
    }

    /** Test-only hook allowing 26.1.2 GameTests to drive the real serverTick conversion path when Botania is absent. */
    public void setAllowConversionWhenDormantForTest(boolean allow) {
        this.testAllowDormantConversion = allow;
        this.dirty = true;
    }

    public boolean isBotaniaActive() {
        return (SourceHelper.botaniaLoaded() || testAllowDormantConversion) && SourceHelper.botaniaConfigEnabled();
    }

    // -------------------------------------------------------- BotaniaCompat.ReceiverTarget

    @Override
    public @Nullable Object manaReceiverLevel() {
        return level;
    }

    @Override
    public @Nullable Object manaReceiverPos() {
        return worldPosition;
    }

    @Override
    public boolean isFullForMana() {
        return !isBotaniaActive() || isRedstonePaused() || storedMana >= maxMana();
    }

    @Override
    public void receiveMana(int delta) {
        int cap = maxMana();
        int next = LogicalManaReceiverMath.clampReceiveMana(storedMana, delta, cap);
        if (next != storedMana) {
            if (delta > 0 && level != null) {
                lastManaReceivedTick = level.getGameTime();
            }
            storedMana = next;
            setChanged();
        }
    }

    @Override
    public boolean canReceiveManaFromBursts() {
        return isBotaniaActive() && !isRedstonePaused();
    }

    @Override
    public boolean canAttachSpark() {
        return isBotaniaActive();
    }

    @Override
    public int availableSpaceForMana() {
        return LogicalManaReceiverMath.availableSpaceForMana(storedMana, maxMana(), !isFullForMana());
    }

    @Override
    public boolean areIncomingTransfersDone() {
        return isFullForMana();
    }

    @Override
    public @Nullable Object findAttachedSparkEntity() {
        if (level == null) {
            return null;
        }
        List<Entity> sparks = level.getEntitiesOfClass(Entity.class, new AABB(worldPosition.above()),
                LogicalManaReceiverBlockEntity::isBotaniaSparkEntity);
        return sparks.isEmpty() ? null : sparks.get(0);
    }

    private static boolean isBotaniaSparkEntity(Entity entity) {
        return entity != null && entity.isAlive()
                && BotaniaCompat.MANA_SPARK_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    // -------------------------------------------------------- comparator / lifecycle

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

    // -------------------------------------------------------- server tick

    public void serverTick() {
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (now % 5 == 0 || testSparkAttached != sparkAttached) {
            boolean detected = testSparkAttached || findAttachedSparkEntity() != null;
            if (detected != sparkAttached) {
                sparkAttached = detected;
                dirty = true;
            }
        }

        int cap = maxMana();
        if (storedMana > cap) {
            storedMana = cap;
            setChanged();
        }

        if (!SourceHelper.botaniaLoaded() && !testAllowDormantConversion) {
            redstonePaused = false;
            setStatus(STATUS_NO_BOTANIA, false);
            syncIfNeeded(now);
            return;
        }
        if (!SourceHelper.botaniaConfigEnabled()) {
            redstonePaused = false;
            setStatus(STATUS_DISABLED_BY_CONFIG, false);
            syncIfNeeded(now);
            return;
        }

        boolean hasRedstone = upgrades.has(UpgradeType.REDSTONE);
        boolean powered = hasRedstone && (level.hasNeighborSignal(worldPosition) || level.hasNeighborSignal(worldPosition.above()));
        if (hasRedstone) {
            redstone.observe(powered);
        }
        boolean allowed = redstone.allows(hasRedstone, powered, false);
        redstonePaused = !allowed;
        if (redstonePaused) {
            setStatus(STATUS_REDSTONE, false);
            syncIfNeeded(now);
            return;
        }

        if ((now + worldPosition.asLong()) % LogicalManaReceiverMath.CONVERSION_PERIOD_TICKS == 0) {
            conversionStep();
        }
        syncIfNeeded(now);
    }

    private void conversionStep() {
        int cost = manaPerSource();
        int batchCap = LogicalManaReceiverMath.batchCap(maxSourcePerSecond(), LogicalManaReceiverMath.CONVERSION_PERIOD_TICKS);
        int want = LogicalManaReceiverMath.convertibleSource(storedMana, cost, batchCap);
        if (want <= 0) {
            setStatus(STATUS_WAITING_MANA, false);
            return;
        }
        int put = SourceHelper.fillAroundAndBottomNetwork(level, cells, worldPosition, want, false);
        if (put <= 0) {
            setStatus(STATUS_NO_JAR, false);
            return;
        }
        storedMana = LogicalManaReceiverMath.remainingMana(storedMana, put, cost);
        setStatus(STATUS_WORKING, true);
        setChanged();
    }

    private void setStatus(int nextStatus, boolean nextWorking) {
        if (status != nextStatus || working != nextWorking) {
            status = nextStatus;
            working = nextWorking;
            dirty = true;
        }
    }

    private boolean isRecentlyReceiving(long now) {
        return (now - lastManaReceivedTick) <= 30L || (sparkAttached && storedMana < maxMana() && !redstonePaused);
    }

    private void syncIfNeeded(long now) {
        int cap = maxMana();
        int rate = maxSourcePerSecond();
        boolean receiving = isRecentlyReceiving(now);
        boolean immediate = status != sentStatus || working != sentWorking || sparkAttached != sentSparkAttached
                || receiving != sentReceiving;
        boolean periodic = (dirty || storedMana != sentMana || cap != sentMaxMana || rate != sentRate)
                && now - lastSync >= 5;
        if (immediate || periodic) {
            syncNow(now);
        }
    }

    private void syncNow(long now) {
        sentMana = storedMana;
        sentMaxMana = maxMana();
        sentStatus = status;
        sentWorking = working;
        sentSparkAttached = sparkAttached;
        sentRate = maxSourcePerSecond();
        sentReceiving = isRecentlyReceiving(now);
        dirty = false;
        lastSync = now;
        BlockEntities.sendUpdate(this);
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                int cap = maxMana();
                return switch (index) {
                    case 0 -> storedMana & 0xFFFF;
                    case 1 -> storedMana >>> 16;
                    case 2 -> cap & 0xFFFF;
                    case 3 -> cap >>> 16;
                    case 4 -> maxSourcePerSecond();
                    case 5 -> status;
                    case 6 -> working ? 1 : 0;
                    case 7 -> sparkAttached ? 1 : 0;
                    case 8 -> redstone.mode().ordinal();
                    case 9 -> upgrades.count(UpgradeType.SPEED);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 8) {
                    redstone.setMode(RedstoneMode.byId(value));
                    setChanged();
                }
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    // -------------------------------------------------------- client tick

    public void clientTick() {
        workPrev = work;
        phasePrev = phase;
        manaFillPrev = manaFill;
        float targetWork = (clientWorking || clientReceiving) ? 1.0f : (clientMana > 0 ? 0.35f : 0.0f);
        work += (targetWork - work) * 0.09f;
        phase += 0.035f + 0.14f * work;
        float targetFill = clientMaxMana > 0 ? Math.clamp(clientMana / (float) clientMaxMana, 0f, 1f) : 0f;
        manaFill += (targetFill - manaFill) * 0.18f;

        if (level != null && (clientWorking || clientReceiving) && level.getRandom().nextInt(7) == 0) {
            double x = worldPosition.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.35;
            double y = worldPosition.getY() + 1.44 + (level.getRandom().nextDouble() - 0.5) * 0.25;
            double z = worldPosition.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.35;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.0, 0.01, 0.0);
        }
    }

    // -------------------------------------------------------- persistence

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.putInt("StoredMana", storedMana);
        redstone.save(tag);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        upgrades.fromTag(tag.getListOrEmpty("Upgrades"), registries);
        storedMana = Math.max(0, tag.getIntOr("StoredMana", 0));
        redstone.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Mana", storedMana);
        tag.putInt("MaxMana", maxMana());
        tag.putInt("Status", status);
        tag.putBoolean("Working", working);
        tag.putBoolean("Spark", sparkAttached);
        tag.putInt("Rate", maxSourcePerSecond());
        tag.putBoolean("Receiving", level != null && isRecentlyReceiving(level.getGameTime()));
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientMana = Math.max(0, tag.getIntOr("Mana", 0));
        clientMaxMana = Math.max(1, tag.getIntOr("MaxMana", LogicalManaReceiverMath.DEFAULT_MANA_BUFFER));
        clientStatus = tag.getIntOr("Status", STATUS_WAITING_MANA);
        clientWorking = tag.getBooleanOr("Working", false);
        clientSparkAttached = tag.getBooleanOr("Spark", false);
        clientRate = Math.max(1, tag.getIntOr("Rate", LogicalManaReceiverMath.DEFAULT_BASE_SOURCE_PER_SECOND));
        clientReceiving = tag.getBooleanOr("Receiving", false);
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
