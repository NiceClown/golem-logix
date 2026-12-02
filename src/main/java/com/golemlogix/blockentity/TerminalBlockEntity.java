package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.TerminalRecentMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/**
 * Terminal block entity: stores client animation state, up to {@link #MAX_RECENT} count-1 ghost items
 * for the Mine Hoist Storage Access ({@code analog_terminal}), and the 3x3 ghost crafting grid + output
 * for the Cryo-Forge Crafting Terminal ({@code crafting_terminal}).
 */
public class TerminalBlockEntity extends BlockEntity {
    public static final int MAX_RECENT = TerminalRecentMath.MAX_RECENT;
    public static final int CRAFT_GRID_SIZE = TerminalRecentMath.CRAFT_GRID_SIZE;

    /** Client animation state (not used on the server). */
    public boolean animInitialized;
    public boolean lastActive;
    /** Game time (in ticks with fractions) when the greeting started. */
    public float waveStart = -1000f;

    /** Ghost display items for the Mine Hoist console windows (index 0 = most recent, normalized to count 1). */
    private final ItemStack[] recent = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    /** Ghost 3x3 crafting grid items for the Cryo-Forge Crafting Terminal (normalized to count 1). */
    private final ItemStack[] craftGrid = {
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY
    };
    /** Game time of the last recorded interaction, synced to clients to drive hoist lift animation. */
    public long lastOrderGameTime = -1000L;
    /** Game time of the last completed craft, synced to clients to drive smithing hammer + sparks animation. */
    public long lastCraftGameTime = -1000L;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERMINAL.get(), pos, state);
    }

    public ItemStack getRecent(int slot) {
        return slot >= 0 && slot < MAX_RECENT ? recent[slot] : ItemStack.EMPTY;
    }

    public ItemStack[] getRecentItems() {
        return recent.clone();
    }

    public ItemStack getCraftSlot(int slot) {
        return slot >= 0 && slot < CRAFT_GRID_SIZE ? craftGrid[slot] : ItemStack.EMPTY;
    }

    public long lastOrderGameTime() {
        return lastOrderGameTime;
    }

    public long lastCraftGameTime() {
        return lastCraftGameTime;
    }

    /**
     * Records an item interaction as a count-1 ghost display entry at {@code recent[0]} and syncs to clients.
     */
    public void recordInteraction(ItemStack stack) {
        if (level == null || level.isClientSide() || stack.isEmpty()) {
            return;
        }
        if (!TerminalRecentMath.insertRecent(recent, stack, ItemStack::isEmpty, ItemStack::isSameItemSameComponents, s -> s.copyWithCount(1))) {
            return;
        }
        lastOrderGameTime = level.getGameTime();
        setChanged();
        BlockEntities.sendUpdate(this, 3);
    }

    /**
     * Records a completed craft: normalizes {@code grid[0..8]} and {@code result} to count 1 ghost displays,
     * updates {@link #lastCraftGameTime}, and syncs to clients.
     */
    public void recordCraft(ItemStack[] grid, ItemStack result) {
        if (level == null || level.isClientSide() || result.isEmpty()) {
            return;
        }
        if (!TerminalRecentMath.recordCraft(craftGrid, recent, grid, result, ItemStack.EMPTY,
                ItemStack::isEmpty, s -> s.copyWithCount(1))) {
            return;
        }
        lastCraftGameTime = level.getGameTime();
        setChanged();
        BlockEntities.sendUpdate(this, 3);
    }

    /**
     * Updates the ghost bench preview when a valid crafting recipe is present without triggering
     * {@link #lastCraftGameTime}; ignores empty results so the last crafted recipe remains visible.
     */
    public void recordCraftPreview(CraftingContainer slots, ItemStack result) {
        if (level == null || level.isClientSide() || slots == null || result.isEmpty()) {
            return;
        }
        ItemStack[] grid = new ItemStack[CRAFT_GRID_SIZE];
        int n = Math.min(CRAFT_GRID_SIZE, slots.getContainerSize());
        for (int i = 0; i < CRAFT_GRID_SIZE; i++) {
            grid[i] = i < n ? slots.getItem(i) : ItemStack.EMPTY;
        }
        if (!TerminalRecentMath.recordCraftPreview(craftGrid, recent, grid, result, ItemStack.EMPTY,
                ItemStack::isEmpty, ItemStack::isSameItemSameComponents, s -> s.copyWithCount(1))) {
            return;
        }
        setChanged();
        BlockEntities.sendUpdate(this, 3);
    }

    private void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        saveSlotArray(tag, "Recent", recent, registries);
        saveSlotArray(tag, "CraftGrid", craftGrid, registries);
        tag.putLong("LastOrderGameTime", lastOrderGameTime);
        tag.putLong("LastCraftGameTime", lastCraftGameTime);
    }

    private void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        loadSlotArray(tag, "Recent", recent, registries);
        loadSlotArray(tag, "CraftGrid", craftGrid, registries);
        lastOrderGameTime = tag.contains("LastOrderGameTime") ? tag.getLong("LastOrderGameTime") : -1000L;
        lastCraftGameTime = tag.contains("LastCraftGameTime") ? tag.getLong("LastCraftGameTime") : -1000L;
    }

    private static void saveSlotArray(CompoundTag tag, String key, ItemStack[] slots, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < slots.length; i++) {
            if (!slots[i].isEmpty() && slots[i].save(registries) instanceof CompoundTag entry) {
                entry.putByte("Slot", (byte) i);
                list.add(entry);
            }
        }
        tag.put(key, list);
    }

    private static void loadSlotArray(CompoundTag tag, String key, ItemStack[] slots, HolderLookup.Provider registries) {
        Arrays.fill(slots, ItemStack.EMPTY);
        ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getByte("Slot");
            if (slot >= 0 && slot < slots.length) {
                ItemStack parsed = ItemStack.parseOptional(registries, entry);
                slots[slot] = parsed.isEmpty() ? ItemStack.EMPTY : parsed.copyWithCount(1);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveTag(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loadTag(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveTag(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        loadTag(tag, registries);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }
}
