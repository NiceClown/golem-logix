package com.golemlogix.blockentity;

import com.golemlogix.blocks.PrometheusCageBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.golemlogix.items.SpiritGemItem;
import com.golemlogix.items.SpiritGemItem.SpiritTier;
import com.golemlogix.system.OccultismMachineMath;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.system.Transfers;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Prometheus Cage block entity: drains Spirit Gems into Cryo-Source for adjacent and network-joined jars,
 * scales output and drain with Compressed Co-Processors, honors Unbreaking, shatters spent gems, and promotes
 * the queued gem in the same tick for uninterrupted generation.
 */
public class PrometheusCageBlockEntity extends BlockEntity implements Clearable {
    public static final int SLOT_ACTIVE = 0;
    public static final int SLOT_QUEUE = 1;
    public static final int DATA_COUNT = 10;

    public static final int STATUS_WORKING = 0;
    public static final int STATUS_NO_GEM = 1;
    public static final int STATUS_NO_JAR = 2;
    public static final int STATUS_DISABLED_BY_CONFIG = 3;
    public static final int STATUS_NO_OCCULTISM = 4;

    private final OwnedContainer gems = new OwnedContainer(2, this, s -> s.getItem() instanceof SpiritGemItem) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };
    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.PROMETHEUS_CAGE, this);
    private final ResourceHandler<ItemResource> itemResources =
            Transfers.insertOnly(VanillaContainerWrapper.of(gems));
    private final List<BlockPos> cells;

    private double sourceCarry;
    private double producedTowardsDurability;
    private int status = STATUS_NO_GEM;
    private boolean working;
    private boolean dirty;
    private long lastSync = -100;

    // Last synced visual state
    private int sentTierId = -1;
    private boolean sentWorking;
    private int sentStatus = -1;
    private int sentDurability = -1;
    private int sentMaxDurability = -1;
    private boolean sentHasQueue;
    private int sentRateTenths = -1;

    // Client-synced state (read by PrometheusCageRenderer and Jade)
    public int clientTierId;
    public boolean clientWorking;
    public int clientStatus = STATUS_NO_GEM;
    public int clientDurability;
    public int clientMaxDurability;
    public boolean clientHasQueue;
    public int clientRateTenths;
    public float work, workPrev, phase, phasePrev;

    public PrometheusCageBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PROMETHEUS_CAGE.get(), pos, state);
        this.cells = PrometheusCageBlock.cells(pos);
    }

    public OwnedContainer getGems() {
        return gems;
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public ResourceHandler<ItemResource> itemResources(@Nullable Direction side) {
        return itemResources;
    }

    public boolean isDisabledByConfig() {
        return !SourceHelper.occultismSourceEnabled();
    }

    public int status() {
        return level != null && level.isClientSide() ? clientStatus : status;
    }

    public boolean isWorking() {
        return level != null && level.isClientSide() ? clientWorking : working;
    }

    @Nullable
    public SpiritTier activeTier() {
        if (level != null && level.isClientSide()) {
            return SpiritTier.byDataId(clientTierId);
        }
        ItemStack active = gems.getItem(SLOT_ACTIVE);
        return active.getItem() instanceof SpiritGemItem gem ? gem.tier() : null;
    }

    public boolean hasQueuedGem() {
        if (level != null && level.isClientSide()) {
            return clientHasQueue;
        }
        return !gems.getItem(SLOT_QUEUE).isEmpty();
    }

    public int activeDurability() {
        if (level != null && level.isClientSide()) {
            return clientDurability;
        }
        return SpiritGemItem.remainingDurability(gems.getItem(SLOT_ACTIVE));
    }

    public int activeMaxDurability() {
        if (level != null && level.isClientSide()) {
            return clientMaxDurability;
        }
        ItemStack active = gems.getItem(SLOT_ACTIVE);
        return active.getItem() instanceof SpiritGemItem gem ? gem.getMaxDamage(active) : 0;
    }

    public double ratePerSecond() {
        if (level != null && level.isClientSide()) {
            return clientRateTenths / 10.0;
        }
        ItemStack active = gems.getItem(SLOT_ACTIVE);
        if (!(active.getItem() instanceof SpiritGemItem gem)) {
            return 0.0;
        }
        return ratePerSecond(gem.sourcePerSec(), upgrades.count(UpgradeType.SPEED),
                GolemConfig.PROMETHEUS_COPROCESSOR_MULTIPLIER.get());
    }

    public static double ratePerSecond(int baseRate, int speedCount, double coprocessorMultiplier) {
        return OccultismMachineMath.prometheusRatePerSecond(baseRate, speedCount, coprocessorMultiplier);
    }

    /** Rolls vanilla Unbreaking durability damage for {@code drainUnits} attempts (chance 1 / (level + 1) each). */
    public static int rollUnbreakingDamage(int drainUnits, int unbreakingLevel, RandomSource random) {
        return OccultismMachineMath.rollUnbreakingDamage(drainUnits, unbreakingLevel, random::nextFloat);
    }

    public int comparatorSignal() {
        int max = activeMaxDurability();
        int rem = activeDurability();
        if (max <= 0 || rem <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(15, (int) Math.ceil(15.0 * rem / max)));
    }

    public void dropContents() {
        BlockEntities.dropContainers(level, worldPosition, gems, upgrades);
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(gems, upgrades);
    }

    @Override
    public void setChanged() {
        dirty = true;
        super.setChanged();
    }

    private boolean promoteQueueIfEmpty() {
        if (!gems.getItem(SLOT_ACTIVE).isEmpty()) {
            return false;
        }
        ItemStack queued = gems.getItem(SLOT_QUEUE);
        if (queued.isEmpty()) {
            return false;
        }
        gems.setItem(SLOT_ACTIVE, queued);
        gems.setItem(SLOT_QUEUE, ItemStack.EMPTY);
        producedTowardsDurability = 0.0;
        setChanged();
        return true;
    }

    public void serverTick() {
        long now = level.getGameTime();
        promoteQueueIfEmpty();

        if (!OccultismCompat.isLoaded()) {
            setStatus(STATUS_NO_OCCULTISM, false);
            syncIfNeeded(now);
            return;
        }
        if (!SourceHelper.occultismConfigEnabled()) {
            setStatus(STATUS_DISABLED_BY_CONFIG, false);
            syncIfNeeded(now);
            return;
        }

        ItemStack active = gems.getItem(SLOT_ACTIVE);
        if (active.isEmpty() || !(active.getItem() instanceof SpiritGemItem gem)) {
            producedTowardsDurability = 0.0;
            setStatus(STATUS_NO_GEM, false);
            syncIfNeeded(now);
            return;
        }

        // Deliver any fractional carried Source first
        if (sourceCarry >= 1.0) {
            int owed = (int) Math.floor(sourceCarry + 1e-9);
            int put = SourceHelper.fillAroundAndNetworks(level, cells, owed, false);
            if (put > 0) {
                sourceCarry = Math.max(0.0, sourceCarry - put);
                setChanged();
            }
            if (sourceCarry >= 1.0) {
                setStatus(STATUS_NO_JAR, false);
                syncIfNeeded(now);
                return;
            }
        }

        int room = SourceHelper.fillAroundAndNetworks(level, cells, Integer.MAX_VALUE, true);
        if (room <= 0) {
            setStatus(STATUS_NO_JAR, false);
            syncIfNeeded(now);
            return;
        }

        double perTick = ratePerSecond(gem.sourcePerSec(), upgrades.count(UpgradeType.SPEED),
                GolemConfig.PROMETHEUS_COPROCESSOR_MULTIPLIER.get()) / 20.0;
        double gen = Math.min(perTick, Math.max(0.0, room - sourceCarry));
        if (gen <= 1e-9) {
            setStatus(STATUS_NO_JAR, false);
            syncIfNeeded(now);
            return;
        }

        sourceCarry += gen;
        int whole = (int) Math.floor(sourceCarry + 1e-9);
        if (whole > 0) {
            int delivered = SourceHelper.fillAroundAndNetworks(level, cells, whole, false);
            sourceCarry = Math.max(0.0, sourceCarry - delivered);
        }

        producedTowardsDurability += gen;
        setStatus(STATUS_WORKING, true);

        int sourcePerDurability = Math.max(1, GolemConfig.PROMETHEUS_SOURCE_PER_DURABILITY.get());
        int drainUnits = (int) Math.floor((producedTowardsDurability + 1e-9) / sourcePerDurability);
        if (drainUnits > 0) {
            producedTowardsDurability = Math.max(0.0, producedTowardsDurability - (double) drainUnits * sourcePerDurability);
            int unbreakingLevel = unbreakingLevel(active);
            int actualDamage = rollUnbreakingDamage(drainUnits, unbreakingLevel, level.getRandom());
            if (actualDamage > 0) {
                int maxDamage = Math.max(1, active.getMaxDamage());
                int nextDamage = active.getDamageValue() + actualDamage;
                if (nextDamage >= maxDamage) {
                    shatterActiveGem();
                    promoteQueueIfEmpty();
                } else {
                    active.setDamageValue(nextDamage);
                }
            }
            setChanged();
        }

        syncIfNeeded(now);
    }

    private int unbreakingLevel(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return 0;
        }
        Holder<Enchantment> unbreaking = level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(Enchantments.UNBREAKING)
                .orElse(null);
        return unbreaking != null ? stack.getEnchantmentLevel(unbreaking) : 0;
    }

    private void shatterActiveGem() {
        gems.setItem(SLOT_ACTIVE, ItemStack.EMPTY);
        producedTowardsDurability = 0.0;
        if (level instanceof ServerLevel sl) {
            double x = worldPosition.getX() + 0.5;
            double y = worldPosition.getY() + 1.05;
            double z = worldPosition.getZ() + 0.5;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 18, 0.25, 0.25, 0.25, 0.05);
            sl.sendParticles(ParticleTypes.SOUL, x, y, z, 8, 0.2, 0.2, 0.2, 0.03);
            sl.playSound(null, worldPosition.above(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.9f, 1.1f);
            sl.playSound(null, worldPosition.above(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7f, 1.0f);
        }
        dirty = true;
        setChanged();
    }

    private void setStatus(int nextStatus, boolean nextWorking) {
        if (status != nextStatus || working != nextWorking) {
            status = nextStatus;
            working = nextWorking;
            dirty = true;
        }
    }

    private int rateTenths() {
        return (int) Math.clamp(Math.round(ratePerSecond() * 10.0), 0L, Integer.MAX_VALUE);
    }

    private void syncIfNeeded(long now) {
        SpiritTier tier = activeTier();
        int tierId = tier != null ? tier.dataId() : 0;
        int dur = activeDurability();
        int maxDur = activeMaxDurability();
        boolean hasQueue = hasQueuedGem();
        int rTenths = rateTenths();

        boolean immediate = tierId != sentTierId || working != sentWorking || status != sentStatus || hasQueue != sentHasQueue;
        boolean periodic = dirty && now - lastSync >= 5 && (dur != sentDurability || maxDur != sentMaxDurability || rTenths != sentRateTenths);
        if (immediate || periodic) {
            sentTierId = tierId;
            sentWorking = working;
            sentStatus = status;
            sentDurability = dur;
            sentMaxDurability = maxDur;
            sentHasQueue = hasQueue;
            sentRateTenths = rTenths;
            dirty = false;
            lastSync = now;
            BlockEntities.sendUpdate(this);
        }
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                SpiritTier tier = activeTier();
                int dur = activeDurability();
                int maxDur = activeMaxDurability();
                int rate = rateTenths();
                return switch (index) {
                    case 0 -> tier != null ? tier.dataId() : 0;
                    case 1 -> dur & 0xFFFF;
                    case 2 -> dur >>> 16;
                    case 3 -> maxDur & 0xFFFF;
                    case 4 -> maxDur >>> 16;
                    case 5 -> rate & 0xFFFF;
                    case 6 -> rate >>> 16;
                    case 7 -> status;
                    case 8 -> working ? 1 : 0;
                    case 9 -> upgrades.count(UpgradeType.SPEED);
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
        phasePrev = phase;
        work += ((clientWorking ? 1.0f : 0.0f) - work) * (clientWorking ? 0.08f : 0.04f);
        phase += 0.03f + 0.16f * work;
        if (level != null && clientWorking && level.getRandom().nextInt(6) == 0) {
            double x = worldPosition.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.4;
            double y = worldPosition.getY() + 0.95 + level.getRandom().nextDouble() * 0.45;
            double z = worldPosition.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.4;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0.0, 0.015, 0.0);
        }
    }

    // ------------------------------------------------------------ persistence

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Gems", gems.createTag(registries));
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.putDouble("SourceCarry", sourceCarry);
        tag.putDouble("ProducedTowardsDurability", producedTowardsDurability);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        gems.fromTag(tag.getListOrEmpty("Gems"), registries);
        upgrades.fromTag(tag.getListOrEmpty("Upgrades"), registries);
        sourceCarry = Math.max(0.0, tag.getDoubleOr("SourceCarry", 0.0));
        producedTowardsDurability = Math.max(0.0, tag.getDoubleOr("ProducedTowardsDurability", 0.0));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        SpiritTier tier = activeTier();
        tag.putInt("TierId", tier != null ? tier.dataId() : 0);
        tag.putBoolean("Working", working);
        tag.putInt("Status", status);
        tag.putInt("Durability", activeDurability());
        tag.putInt("MaxDurability", activeMaxDurability());
        tag.putBoolean("HasQueue", hasQueuedGem());
        tag.putInt("RateTenths", rateTenths());
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientTierId = tag.getIntOr("TierId", 0);
        clientWorking = tag.getBooleanOr("Working", false);
        clientStatus = tag.getIntOr("Status", STATUS_NO_GEM);
        clientDurability = tag.getIntOr("Durability", 0);
        clientMaxDurability = tag.getIntOr("MaxDurability", 0);
        clientHasQueue = tag.getBooleanOr("HasQueue", false);
        clientRateTenths = tag.getIntOr("RateTenths", 0);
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
