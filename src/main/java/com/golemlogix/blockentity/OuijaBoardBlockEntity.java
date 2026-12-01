package com.golemlogix.blockentity;

import com.golemlogix.blocks.OuijaBoardBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModItems;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.golemlogix.system.AutoOutput;
import com.golemlogix.system.NbtBridge;
import com.golemlogix.system.OccultismMachineMath;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.upgrade.RedstoneControl;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeContainer;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Spirit-Fire Ouija Crucible block entity: automates Occultism Spirit Fire recipes and Golem Logix
 * Cryo-Shackle transmutations using flint-and-steel fire charges, Demon's Dream Fruit, and Cryo-Source.
 */
public class OuijaBoardBlockEntity extends BlockEntity implements Clearable {
    public static final int SLOT_IGNITER = 0;
    public static final int SLOT_CATALYST = 1;
    public static final int SLOT_INPUT = 2;
    public static final int SLOT_OUTPUT = 3;
    public static final int SLOT_COUNT = 4;
    public static final int DATA_COUNT = 11;

    public static final int STATUS_WORKING = 0;
    public static final int STATUS_NO_INPUT = 1;
    public static final int STATUS_INVALID_INPUT = 2;
    public static final int STATUS_NO_CATALYST = 3;
    public static final int STATUS_NO_IGNITER = 4;
    public static final int STATUS_NO_SOURCE = 5;
    public static final int STATUS_OUTPUT_FULL = 6;
    public static final int STATUS_REDSTONE = 7;
    public static final int STATUS_NO_OCCULTISM = 8;

    public static final Identifier DATURA_ID = Identifier.fromNamespaceAndPath(OccultismCompat.MOD_ID, "datura");

    /** One custom Spirit-Fire transmutation built into the Ouija Board (Cryo-Shackles). */
    public record OuijaRecipe(Ingredient input, ItemStack output) {
    }

    private static volatile @Nullable List<OuijaRecipe> cachedShackleRecipes;

    /** The 3 built-in Golem Logix Cryo-Shackle Spirit-Fire recipes (shared with JEI). */
    public static List<OuijaRecipe> cryoShackleRecipes() {
        List<OuijaRecipe> cached = cachedShackleRecipes;
        if (cached == null) {
            cached = List.of(
                    new OuijaRecipe(Ingredient.of(ModItems.FLATTENED_CRYO_SUBSTRATE.get()),
                            new ItemStack(ModItems.DJINNI_CRYO_SHACKLE.get())),
                    new OuijaRecipe(Ingredient.of(ModItems.AETHER_RESONANCE_CORE.get()),
                            new ItemStack(ModItems.AFRIT_CRYO_SHACKLE.get())),
                    new OuijaRecipe(Ingredient.of(ModItems.COMPRESSED_COPROCESSOR.get()),
                            new ItemStack(ModItems.MARID_CRYO_SHACKLE.get()))
            );
            cachedShackleRecipes = cached;
        }
        return cached;
    }

    public static boolean isIgniter(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        boolean tool = stack.is(Items.FLINT_AND_STEEL) || stack.is(Tags.Items.TOOLS_IGNITER);
        if (!tool) {
            return false;
        }
        return !stack.isDamageableItem() || stack.getDamageValue() < stack.getMaxDamage();
    }

    public static boolean isCatalyst(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(DATURA_ID);
    }

    public static ItemStack findResult(@Nullable Level level, ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        for (OuijaRecipe recipe : cryoShackleRecipes()) {
            if (recipe.input().test(input)) {
                return recipe.output().copy();
            }
        }
        if (level instanceof ServerLevel sl) {
            return OccultismCompat.findSpiritFireResult(sl, input);
        }
        return ItemStack.EMPTY;
    }

    public static boolean isValidInput(@Nullable Level level, ItemStack input) {
        return !findResult(level, input).isEmpty();
    }

    public static int ticksForCraft(int baseTicks, int speedCount) {
        return OccultismMachineMath.ouijaTicksForCraft(baseTicks, speedCount);
    }

    private final OwnedContainer inventory = new OwnedContainer(SLOT_COUNT, this, s -> true) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return switch (slot) {
                case SLOT_IGNITER -> isIgniter(stack);
                case SLOT_CATALYST -> isCatalyst(stack);
                case SLOT_INPUT -> !isIgniter(stack) && !isCatalyst(stack);
                default -> false;
            };
        }
    };
    private final UpgradeContainer upgrades = new UpgradeContainer(UpgradeSpec.OUIJA_BOARD, this);
    private final RedstoneControl redstone = new RedstoneControl();

    private final ResourceHandler<ItemResource> itemResources = new DelegatingResourceHandler<>(VanillaContainerWrapper.of(inventory)) {
        @Override
        public boolean isValid(int index, ItemResource resource) {
            Objects.checkIndex(index, SLOT_COUNT);
            if (resource.isEmpty()) {
                return false;
            }
            ItemStack probe = resource.toStack(1);
            return switch (index) {
                case SLOT_IGNITER -> isIgniter(probe);
                case SLOT_CATALYST -> isCatalyst(probe);
                case SLOT_INPUT -> isValidInput(level, probe);
                default -> false;
            };
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
            Objects.checkIndex(index, SLOT_COUNT);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (!isValid(index, resource)) {
                return 0;
            }
            return getDelegate().insert(index, resource, amount, tx);
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext tx) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount <= 0 || resource.isEmpty()) {
                return 0;
            }
            ItemStack probe = resource.toStack(1);
            if (isIgniter(probe)) {
                return getDelegate().insert(SLOT_IGNITER, resource, amount, tx);
            }
            if (isCatalyst(probe)) {
                return getDelegate().insert(SLOT_CATALYST, resource, amount, tx);
            }
            if (isValidInput(level, probe)) {
                return getDelegate().insert(SLOT_INPUT, resource, amount, tx);
            }
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
            Objects.checkIndex(index, SLOT_COUNT);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (index != SLOT_OUTPUT) {
                return 0;
            }
            return getDelegate().extract(SLOT_OUTPUT, resource, amount, tx);
        }

        @Override
        public int extract(ItemResource resource, int amount, TransactionContext tx) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return getDelegate().extract(SLOT_OUTPUT, resource, amount, tx);
        }
    };

    private int progress;
    private int fireCharges;
    private int sourceBuffer;
    private boolean sourceShortage;
    private boolean redstoneDisabled;
    private int status = STATUS_NO_INPUT;
    private boolean autoOutput = true;
    private boolean working;
    private boolean dirty;
    private long lastSync = -100;

    // Last synced visual state
    private boolean sentWorking;
    private int sentProgress = -1;
    private int sentMaxProgress = -1;
    private int sentFireCharges = -1;
    private int sentStatus = -1;
    private boolean sentSourceShortage;
    private boolean sentRedstoneDisabled;
    private Item sentInputItem = Items.AIR;
    private int sentInputCount = -1;

    // Client-synced state (read by OuijaBoardRenderer)
    public boolean clientWorking;
    public int clientProgress;
    public int clientMaxProgress = 100;
    public int clientFireCharges;
    public int clientStatus = STATUS_NO_INPUT;
    public boolean clientSourceShortage;
    public boolean clientRedstoneDisabled;
    public ItemStack clientInputStack = ItemStack.EMPTY;
    public float work, workPrev, phase, phasePrev;

    public OuijaBoardBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OUIJA_BOARD.get(), pos, state);
    }

    public OwnedContainer getInventory() {
        return inventory;
    }

    public UpgradeContainer getUpgrades() {
        return upgrades;
    }

    public ResourceHandler<ItemResource> itemResources() {
        return itemResources;
    }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(OuijaBoardBlock.FACING) ? s.getValue(OuijaBoardBlock.FACING) : Direction.NORTH;
    }

    public boolean isWorking() {
        return level != null && level.isClientSide() ? clientWorking : working;
    }

    public int progress() {
        return level != null && level.isClientSide() ? clientProgress : progress;
    }

    public int maxProgress() {
        return level != null && level.isClientSide() ? clientMaxProgress : ticksPerCraft();
    }

    public int ticksPerCraft() {
        return ticksForCraft(GolemConfig.OUIJA_BASE_TICKS.get(), upgrades.count(UpgradeType.SPEED));
    }

    public int fireCharges() {
        return level != null && level.isClientSide() ? clientFireCharges : fireCharges;
    }

    public int maxFireCharges() {
        return GolemConfig.OUIJA_RECIPES_PER_CATALYST.get();
    }

    public boolean sourceShortage() {
        return level != null && level.isClientSide() ? clientSourceShortage : sourceShortage;
    }

    public boolean redstoneDisabled() {
        return level != null && level.isClientSide() ? clientRedstoneDisabled : redstoneDisabled;
    }

    public int status() {
        return level != null && level.isClientSide() ? clientStatus : status;
    }

    public boolean autoOutput() {
        return autoOutput;
    }

    public ItemStack inputStack() {
        return level != null && level.isClientSide()
                ? clientInputStack.copy()
                : inventory.getItem(SLOT_INPUT).copy();
    }

    public int comparatorSignal() {
        if (!inventory.getItem(SLOT_OUTPUT).isEmpty()) {
            return 15;
        }
        return working ? Math.max(1, progress * 14 / Math.max(1, ticksPerCraft())) : 0;
    }

    public void dropContents() {
        BlockEntities.dropContainers(level, worldPosition, inventory, upgrades);
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(inventory, upgrades);
    }

    @Override
    public void setChanged() {
        dirty = true;
        super.setChanged();
    }

    public void serverTick() {
        long now = level.getGameTime();
        int maxFire = maxFireCharges();
        if (fireCharges > maxFire) {
            fireCharges = maxFire;
        }
        tickCraft(now, maxFire);
        if (autoOutput && !inventory.getItem(SLOT_OUTPUT).isEmpty() && now % AutoOutput.INTERVAL == 0) {
            ItemStack out = inventory.getItem(SLOT_OUTPUT);
            ItemStack rest = AutoOutput.push(level, List.of(worldPosition), out);
            if (rest.getCount() != out.getCount()) {
                inventory.setItem(SLOT_OUTPUT, rest);
                inventory.setChanged();
                setChanged();
            }
        }
        syncIfNeeded(now);
    }

    private void tickCraft(long now, int maxFire) {
        if (!OccultismCompat.isLoaded()) {
            progress = 0;
            sourceShortage = false;
            redstoneDisabled = false;
            setStatus(STATUS_NO_OCCULTISM, false);
            return;
        }

        boolean hasRedstone = upgrades.has(UpgradeType.REDSTONE);
        boolean powered = hasRedstone && level.hasNeighborSignal(worldPosition);
        if (hasRedstone) {
            redstone.observe(powered);
        }

        ItemStack input = inventory.getItem(SLOT_INPUT);
        if (input.isEmpty()) {
            progress = 0;
            sourceShortage = false;
            redstoneDisabled = false;
            setStatus(STATUS_NO_INPUT, false);
            return;
        }

        ItemStack result = findResult(level, input);
        if (result.isEmpty()) {
            progress = 0;
            sourceShortage = false;
            redstoneDisabled = false;
            setStatus(STATUS_INVALID_INPUT, false);
            return;
        }

        if (!canFitOutput(result)) {
            sourceShortage = false;
            redstoneDisabled = false;
            setStatus(STATUS_OUTPUT_FULL, false);
            return;
        }

        ItemStack igniter = inventory.getItem(SLOT_IGNITER);
        if (igniter.isEmpty() || !isIgniter(igniter)) {
            progress = 0;
            sourceShortage = false;
            redstoneDisabled = false;
            setStatus(STATUS_NO_IGNITER, false);
            return;
        }

        if (fireCharges <= 0 && !isCatalyst(inventory.getItem(SLOT_CATALYST))) {
            progress = 0;
            sourceShortage = false;
            redstoneDisabled = false;
            setStatus(STATUS_NO_CATALYST, false);
            return;
        }

        boolean allowed = progress == 0
                ? redstone.allows(hasRedstone, powered, false)
                : (redstone.mode() == RedstoneMode.PULSE || redstone.allows(hasRedstone, powered, false));
        if (!allowed) {
            sourceShortage = false;
            redstoneDisabled = true;
            setStatus(STATUS_REDSTONE, false);
            return;
        }
        redstoneDisabled = false;

        int cost = SourceHelper.sourceRequired() ? GolemConfig.OUIJA_SOURCE_PER_CRAFT.get() : 0;
        if (sourceBuffer < cost) {
            int pulled = SourceHelper.drainAroundAndNetworks(level, List.of(worldPosition), cost - sourceBuffer);
            if (pulled > 0) {
                sourceBuffer += pulled;
                setChanged();
            }
        }
        if (sourceBuffer < cost) {
            sourceShortage = true;
            setStatus(STATUS_NO_SOURCE, false);
            return;
        }
        sourceShortage = false;

        if (progress == 0) {
            if (fireCharges <= 0) {
                ItemStack catalyst = inventory.getItem(SLOT_CATALYST);
                if (!isCatalyst(catalyst)) {
                    setStatus(STATUS_NO_CATALYST, false);
                    return;
                }
                catalyst.shrink(1);
                inventory.setChanged();
                fireCharges = maxFire;
            }
            redstone.allows(hasRedstone, powered, true);
        }

        int maxProgress = ticksPerCraft();
        setStatus(STATUS_WORKING, true);
        progress++;
        if (progress >= maxProgress) {
            progress = 0;
            sourceBuffer = Math.max(0, sourceBuffer - cost);
            fireCharges = Math.max(0, fireCharges - 1);
            input.shrink(1);
            consumeIgniterDurability();
            insertOutput(result);
            inventory.setChanged();
            playCraftEffects();
        }
        setChanged();
    }

    private boolean canFitOutput(ItemStack result) {
        ItemStack out = inventory.getItem(SLOT_OUTPUT);
        if (out.isEmpty()) {
            return true;
        }
        int max = Math.min(out.getMaxStackSize(), inventory.getMaxStackSize());
        return ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= max;
    }

    private void insertOutput(ItemStack result) {
        ItemStack out = inventory.getItem(SLOT_OUTPUT);
        if (out.isEmpty()) {
            inventory.setItem(SLOT_OUTPUT, result.copy());
        } else {
            out.grow(result.getCount());
        }
    }

    private boolean consumeIgniterDurability() {
        ItemStack igniter = inventory.getItem(SLOT_IGNITER);
        if (!isIgniter(igniter)) {
            return false;
        }
        if (igniter.isDamageableItem() && level instanceof ServerLevel sl) {
            igniter.hurtAndBreak(1, sl, (LivingEntity) null, broken -> {
                level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 0.7f, 1.0f);
            });
            inventory.setChanged();
        }
        return true;
    }

    private void playCraftEffects() {
        if (level instanceof ServerLevel sl) {
            double x = worldPosition.getX() + 0.5;
            double y = worldPosition.getY() + 0.75;
            double z = worldPosition.getZ() + 0.5;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 12, 0.2, 0.12, 0.2, 0.02);
            sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.15f);
            sl.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.4f, 1.25f);
        }
    }

    private void setStatus(int nextStatus, boolean nextWorking) {
        if (status != nextStatus || working != nextWorking) {
            status = nextStatus;
            working = nextWorking;
            dirty = true;
        }
    }

    private void syncIfNeeded(long now) {
        int maxProg = ticksPerCraft();
        ItemStack in = inventory.getItem(SLOT_INPUT);
        boolean inputChanged = in.getItem() != sentInputItem || in.getCount() != sentInputCount;
        boolean immediate = working != sentWorking
                || status != sentStatus
                || sourceShortage != sentSourceShortage
                || redstoneDisabled != sentRedstoneDisabled
                || inputChanged
                || (fireCharges == 0) != (sentFireCharges == 0);
        boolean periodic = dirty && now - lastSync >= 5
                && (progress != sentProgress || maxProg != sentMaxProgress || fireCharges != sentFireCharges);
        if (immediate || periodic) {
            sentWorking = working;
            sentProgress = progress;
            sentMaxProgress = maxProg;
            sentFireCharges = fireCharges;
            sentStatus = status;
            sentSourceShortage = sourceShortage;
            sentRedstoneDisabled = redstoneDisabled;
            sentInputItem = in.getItem();
            sentInputCount = in.getCount();
            dirty = false;
            lastSync = now;
            BlockEntities.sendUpdate(this);
        }
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                int maxProg = ticksPerCraft();
                return switch (index) {
                    case 0 -> progress & 0xFFFF;
                    case 1 -> maxProg & 0xFFFF;
                    case 2 -> fireCharges;
                    case 3 -> maxFireCharges();
                    case 4 -> sourceShortage ? 1 : 0;
                    case 5 -> redstoneDisabled ? 1 : 0;
                    case 6 -> redstone.mode().ordinal();
                    case 7 -> status;
                    case 8 -> progress >>> 16;
                    case 9 -> maxProg >>> 16;
                    case 10 -> autoOutput ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 6) {
                    redstone.setMode(RedstoneMode.byId(value));
                    setChanged();
                } else if (index == 10) {
                    autoOutput = value != 0;
                    setChanged();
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
        work += ((clientWorking ? 1.0f : 0.0f) - work) * (clientWorking ? 0.10f : 0.05f);
        phase += 0.025f + 0.18f * work;
        if (clientWorking && clientProgress < clientMaxProgress) {
            clientProgress++;
        }
        if (level != null && clientWorking && level.getRandom().nextInt(5) == 0) {
            double x = worldPosition.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.45;
            double y = worldPosition.getY() + 0.68;
            double z = worldPosition.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.45;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0.0, 0.015, 0.0);
        }
    }

    // ------------------------------------------------------------ persistence

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Inventory", inventory.createTag(registries));
        tag.put("Upgrades", upgrades.createTag(registries));
        tag.putInt("Progress", progress);
        tag.putInt("FireCharges", fireCharges);
        tag.putInt("SourceBuffer", sourceBuffer);
        tag.putBoolean("AutoOutput", autoOutput);
        redstone.save(tag);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        inventory.fromTag(tag.getListOrEmpty("Inventory"), registries);
        upgrades.fromTag(tag.getListOrEmpty("Upgrades"), registries);
        progress = Math.max(0, tag.getIntOr("Progress", 0));
        fireCharges = Math.max(0, tag.getIntOr("FireCharges", 0));
        sourceBuffer = Math.max(0, tag.getIntOr("SourceBuffer", 0));
        autoOutput = tag.getBooleanOr("AutoOutput", true);
        redstone.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Working", working);
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", ticksPerCraft());
        tag.putInt("FireCharges", fireCharges);
        tag.putInt("Status", status);
        tag.putBoolean("SourceShortage", sourceShortage);
        tag.putBoolean("RedstoneDisabled", redstoneDisabled);
        ItemStack in = inventory.getItem(SLOT_INPUT);
        if (!in.isEmpty()) {
            tag.put("InputStack", NbtBridge.saveItem(in, registries));
        }
        return tag;
    }

    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientWorking = tag.getBooleanOr("Working", false);
        clientProgress = tag.getIntOr("Progress", 0);
        clientMaxProgress = Math.max(1, tag.getIntOr("MaxProgress", 100));
        clientFireCharges = tag.getIntOr("FireCharges", 0);
        clientStatus = tag.getIntOr("Status", STATUS_NO_INPUT);
        clientSourceShortage = tag.getBooleanOr("SourceShortage", false);
        clientRedstoneDisabled = tag.getBooleanOr("RedstoneDisabled", false);
        clientInputStack = tag.contains("InputStack")
                ? NbtBridge.loadItem(registries, tag.getCompoundOrEmpty("InputStack")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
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
