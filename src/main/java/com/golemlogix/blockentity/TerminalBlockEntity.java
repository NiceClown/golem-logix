package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.NbtBridge;
import com.golemlogix.system.TerminalRecentMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Terminal block entity: tracks the 3 most recently accessed ghost items + order timestamp for the
 * Analog Mine Hoist renderer, and the 9-slot ghost crafting grid + result + craft timestamp for the
 * Analog Crafting Forge renderer.
 */
public class TerminalBlockEntity extends BlockEntity {
    public static final int MAX_RECENT = TerminalRecentMath.MAX_RECENT;
    public static final int CRAFT_GRID_SIZE = TerminalRecentMath.CRAFT_GRID_SIZE;

    /** Ghost display items (always stored with count 1; never dropped on block removal). */
    private final ItemStack[] recent = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    /** Ghost 3x3 crafting grid items (always stored with count 1; never dropped on block removal). */
    private final ItemStack[] craftGrid = new ItemStack[CRAFT_GRID_SIZE];
    /** Game time (ticks) when an interaction last arrived, synced to clients for the hoist lift animation. */
    public long lastOrderGameTime = -1000L;
    /** Game time (ticks) when a craft was last completed, synced to clients for forging hammer + sparks. */
    public long lastCraftGameTime = -1000L;

    /** Client animation state (not used on the server). */
    public boolean animInitialized;
    public boolean lastActive;
    /** Game time (in ticks with fractions) when the greeting started. */
    public float waveStart = -1000f;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERMINAL.get(), pos, state);
        Arrays.fill(craftGrid, ItemStack.EMPTY);
    }

    /**
     * Inserts {@code incoming} at slot 0 of {@code slots}, normalizing to count 1 and promoting any existing
     * match to slot 0 while shifting prior entries right. Empty or null inputs are ignored.
     */
    public static <T> boolean insertRecent(T[] slots, T incoming, Predicate<T> isEmpty,
                                           BiPredicate<T, T> isSame, UnaryOperator<T> normalizeCountOne) {
        return TerminalRecentMath.insertRecent(slots, incoming, isEmpty, isSame, normalizeCountOne);
    }

    /** Records an item interaction as a count-1 ghost display entry, marks dirty, and syncs to clients. */
    public void recordInteraction(ItemStack stack) {
        if (!insertRecent(recent, stack, ItemStack::isEmpty, ItemStack::isSameItemSameComponents,
                s -> s.copyWithCount(1))) {
            return;
        }
        if (level != null) {
            lastOrderGameTime = level.getGameTime();
        }
        setChanged();
        BlockEntities.sendUpdate(this, 3);
    }

    public ItemStack getRecent(int slot) {
        return slot >= 0 && slot < MAX_RECENT ? recent[slot] : ItemStack.EMPTY;
    }

    public List<ItemStack> getRecentItems() {
        return List.of(recent[0], recent[1], recent[2]);
    }

    public ItemStack getCraftSlot(int slot) {
        return slot >= 0 && slot < CRAFT_GRID_SIZE ? craftGrid[slot] : ItemStack.EMPTY;
    }

    /** Records a completed craft (9-slot count-1 grid + result) and triggers the forging animation. */
    public void recordCraft(ItemStack[] grid, ItemStack result) {
        if (!TerminalRecentMath.applyCraftSnapshot(craftGrid, recent, grid, result,
                ItemStack::isEmpty, s -> s.copyWithCount(1), ItemStack.EMPTY)) {
            return;
        }
        if (level != null) {
            lastCraftGameTime = level.getGameTime();
        }
        setChanged();
        BlockEntities.sendUpdate(this, 3);
    }

    /** Updates the displayed 3x3 recipe + output preview without triggering the forging hammer burst. */
    public void recordCraftPreview(CraftingContainer slots, ItemStack result) {
        if (slots == null || result.isEmpty()) {
            return;
        }
        ItemStack[] incoming = new ItemStack[CRAFT_GRID_SIZE];
        boolean changed = !ItemStack.isSameItemSameComponents(recent[0], result);
        for (int i = 0; i < CRAFT_GRID_SIZE; i++) {
            ItemStack s = i < slots.getContainerSize() ? slots.getItem(i) : ItemStack.EMPTY;
            incoming[i] = s;
            if (!changed && !ItemStack.isSameItemSameComponents(craftGrid[i], s)) {
                changed = true;
            }
        }
        if (!changed) {
            return;
        }
        if (TerminalRecentMath.applyCraftSnapshot(craftGrid, recent, incoming, result,
                ItemStack::isEmpty, s -> s.copyWithCount(1), ItemStack.EMPTY)) {
            setChanged();
            BlockEntities.sendUpdate(this, 3);
        }
    }

    private void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < MAX_RECENT; i++) {
            if (!recent[i].isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                NbtBridge.saveItemInto(recent[i], registries, entry);
                list.add(entry);
            }
        }
        tag.put("Recent", list);
        tag.putLong("LastOrder", lastOrderGameTime);

        ListTag craftList = new ListTag();
        for (int i = 0; i < CRAFT_GRID_SIZE; i++) {
            if (!craftGrid[i].isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                NbtBridge.saveItemInto(craftGrid[i], registries, entry);
                craftList.add(entry);
            }
        }
        tag.put("CraftGrid", craftList);
        tag.putLong("LastCraft", lastCraftGameTime);
    }

    private void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        Arrays.fill(recent, ItemStack.EMPTY);
        ListTag list = tag.getListOrEmpty("Recent");
        for (int k = 0; k < list.size(); k++) {
            CompoundTag entry = list.getCompoundOrEmpty(k);
            int slot = entry.getByteOr("Slot", (byte) -1);
            if (slot >= 0 && slot < MAX_RECENT) {
                ItemStack loaded = NbtBridge.loadItem(registries, entry).orElse(ItemStack.EMPTY);
                recent[slot] = loaded.isEmpty() ? ItemStack.EMPTY : loaded.copyWithCount(1);
            }
        }
        lastOrderGameTime = tag.getLongOr("LastOrder", -1000L);

        Arrays.fill(craftGrid, ItemStack.EMPTY);
        ListTag craftList = tag.getListOrEmpty("CraftGrid");
        for (int k = 0; k < craftList.size(); k++) {
            CompoundTag entry = craftList.getCompoundOrEmpty(k);
            int slot = entry.getByteOr("Slot", (byte) -1);
            if (slot >= 0 && slot < CRAFT_GRID_SIZE) {
                ItemStack loaded = NbtBridge.loadItem(registries, entry).orElse(ItemStack.EMPTY);
                craftGrid[slot] = loaded.isEmpty() ? ItemStack.EMPTY : loaded.copyWithCount(1);
            }
        }
        lastCraftGameTime = tag.getLongOr("LastCraft", -1000L);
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
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveTag(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(ValueInput in) {
        BlockEntities.load(in, this::loadTag);
    }

    @Override
    public void onDataPacket(Connection net, ValueInput in) {
        handleUpdateTag(in);
    }

    /** Since 1.21.5 the block's removal side effects run from here, while this entity and its contents are still in place. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && state.getBlock() instanceof com.golemlogix.blocks.RemovalAware r) {
            r.onRemoved(state, level, pos);
        }
    }
}
