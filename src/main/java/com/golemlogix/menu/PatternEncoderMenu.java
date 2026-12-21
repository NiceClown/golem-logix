package com.golemlogix.menu;

import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.CopperPunchCardItem;
import com.golemlogix.items.DiamondPunchCardItem;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Pattern encoder: 3x3 ghost inputs, up to 3 ghost outputs, a blank punch card at the input,
 * the encoded one at the output. Modes: crafting table, processing (any machine), stonecutting, and smithing.
 */
public class PatternEncoderMenu extends GolemMenu {
    public static final int IMAGE_HEIGHT = 214;
    public static final int GRID_START = 0;
    public static final int OUT_START = 9;
    public static final int CARD_IN = 12;
    public static final int CARD_OUT = 13;

    public static final int STONECUT_SLOT = 4;
    public static final int SMITH_TEMPLATE = 3;
    public static final int SMITH_BASE = 4;
    public static final int SMITH_ADDITION = 5;

    public static final int BUTTON_TOGGLE = 0;
    public static final int BUTTON_ENCODE = 1;
    public static final int BUTTON_CLEAR = 2;
    public static final int BUTTON_LOAD = 3;
    public static final int BUTTON_FUZZY = 4;
    public static final int BUTTON_MULTIPLY_2 = 5;
    public static final int BUTTON_DIVIDE_2 = 6;
    public static final int BUTTON_CYCLE_CONFLICT_PREV = 18;
    public static final int BUTTON_CYCLE_CONFLICT_NEXT = 19;
    public static final int BUTTON_MODE_CRAFTING = 20;
    public static final int BUTTON_MODE_PROCESSING = 21;
    public static final int BUTTON_MODE_STONECUTTING = 22;
    public static final int BUTTON_MODE_SMITHING = 23;
    public static final int BUTTON_SELECT_STONECUT_BASE = 30;
    public static final int BUTTON_SELECT_CONFLICT_BASE = 10_000;

    public static final int SLOT_COUNT = 14;
    public static final int MAX_ITEM_GHOST = PatternBatchMath.MAX_ITEM_GHOST;

    private final Container container;
    private final ContainerData data;
    private final Level level;
    private boolean updating = false;
    private final ContainerListener listener = this::slotsChanged;
    private final ContainerLevelAccess access;
    /** Preserved per-input routing faces loaded from a Diamond-Dusted Punch Card, keyed by each slot's item identity. */
    private final Direction[] loadedFaces = new Direction[9];
    private final ItemKey[] loadedInputKeys = new ItemKey[9];

    public static PatternEncoderMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        SimpleContainer clientContainer = new SimpleContainer(SLOT_COUNT) {
            @Override
            public void setItem(int slot, ItemStack stack) {
                if (slot >= 0 && slot < CARD_IN) {
                    getItems().set(slot, stack);
                    stack.limitSize(MAX_ITEM_GHOST);
                    setChanged();
                    return;
                }
                super.setItem(slot, stack);
            }
        };
        return new PatternEncoderMenu(id, inv, clientContainer, new SimpleContainerData(2),
                ContainerLevelAccess.NULL);
    }

    /** container and data belong to the encoder block entity (on the client they are empty copies filled by window sync). */
    public PatternEncoderMenu(int id, Inventory inv, Container container, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.PATTERN_ENCODER.get(), id);
        this.level = inv.player.level();
        this.access = access;
        this.container = container;
        this.data = data;

        for (int i = 0; i < 9; i++) {
            this.addSlot(new GhostSlot(container, i, 30 + (i % 3) * 18, 18 + (i / 3) * 18));
        }
        for (int i = 0; i < 3; i++) {
            this.addSlot(new GhostSlot(container, OUT_START + i, 118, 18 + i * 18));
        }
        this.addSlot(new Slot(container, CARD_IN, 30, 84) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof CopperPunchCardItem;
            }

            @Override
            public void setByPlayer(ItemStack stack, ItemStack old) {
                super.setByPlayer(stack, old);
                if (!level.isClientSide() && CopperPunchCardItem.hasPattern(stack) && !ItemStack.matches(stack, old)) {
                    loadPattern(stack.get(ModDataComponents.PATTERN.get()));
                }
            }
        });
        // an already written punch card can be put into the finished card slot: its recipe opens in the grid for editing, "Stamp"
        // overwrites the same card (no blank card is spent)
        this.addSlot(new Slot(container, CARD_OUT, 118, 84) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return CopperPunchCardItem.hasPattern(stack);
            }

            @Override
            public void setByPlayer(ItemStack stack, ItemStack old) {
                super.setByPlayer(stack, old);
                if (!level.isClientSide() && CopperPunchCardItem.hasPattern(stack) && !ItemStack.matches(stack, old)) {
                    loadPattern(stack.get(ModDataComponents.PATTERN.get()));
                }
            }
        });
        this.containerSlotCount = SLOT_COUNT;
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        this.addDataSlots(data);

        if (container instanceof SimpleContainer sc) {
            sc.addListener(listener);
        }
        if (!level.isClientSide()) {
            seedLoadedFacesFromExistingCard();
        }
    }

    private void seedLoadedFacesFromExistingCard() {
        ItemStack out = container.getItem(CARD_OUT);
        ItemStack in = container.getItem(CARD_IN);
        PatternData source = out.getItem() instanceof DiamondPunchCardItem ? out.get(ModDataComponents.PATTERN.get())
                : (in.getItem() instanceof DiamondPunchCardItem ? in.get(ModDataComponents.PATTERN.get()) : null);
        if (source == null || source.mode() != PatternData.Mode.PROCESSING || !source.hasInputFaces()) {
            return;
        }
        for (int i = 0; i < Math.min(9, source.inputs().size()); i++) {
            ItemStack cur = container.getItem(i);
            ItemStack pat = source.inputs().get(i);
            Direction face = source.inputFace(i);
            if (!cur.isEmpty() && !pat.isEmpty() && face != null) {
                ItemKey patKey = Ingredients.key(Fuzzy.plain(pat));
                if (patKey.equals(Ingredients.key(Fuzzy.plain(cur)))) {
                    loadedFaces[i] = face;
                    loadedInputKeys[i] = patKey;
                }
            }
        }
    }

    private void clearLoadedFaces() {
        java.util.Arrays.fill(loadedFaces, null);
        java.util.Arrays.fill(loadedInputKeys, null);
    }

    private void syncLoadedFacesForEmptySlots() {
        for (int i = 0; i < 9; i++) {
            if (container.getItem(i).isEmpty()) {
                loadedFaces[i] = null;
                loadedInputKeys[i] = null;
            }
        }
    }

    public PatternData.Mode mode() {
        return PatternData.Mode.byOrdinal(data.get(0));
    }

    public boolean isCraftingMode() {
        return mode() == PatternData.Mode.CRAFTING;
    }

    public boolean isProcessingMode() {
        return mode() == PatternData.Mode.PROCESSING;
    }

    public boolean isInternalCpuMode() {
        return mode() != PatternData.Mode.PROCESSING;
    }

    public boolean isInputSlotActive(int slotId) {
        return switch (mode()) {
            case CRAFTING, PROCESSING -> slotId >= GRID_START && slotId < GRID_START + 9;
            case STONECUTTING -> slotId == STONECUT_SLOT;
            case SMITHING -> slotId >= SMITH_TEMPLATE && slotId <= SMITH_ADDITION;
        };
    }

    public boolean isSlotActiveInMode(int slotId) {
        if (slotId >= GRID_START && slotId < GRID_START + 9) {
            return isInputSlotActive(slotId);
        }
        if (isOutputSlot(slotId)) {
            return isProcessingMode() || slotId == OUT_START;
        }
        return true;
    }

    /** Available Stonecutter outputs for the item currently in {@link #STONECUT_SLOT} (works on both sides). */
    public List<ItemStack> stonecutOptions() {
        if (mode() != PatternData.Mode.STONECUTTING) {
            return List.of();
        }
        return CraftingJob.stonecutOptions(level, container.getItem(STONECUT_SLOT));
    }

    /** Conflicting outputs for the current Crafting, Smithing, or single-input Cooking layout (2+ entries when conflicted). */
    public List<ItemStack> conflictOptions() {
        return switch (mode()) {
            case CRAFTING -> {
                List<ItemStack> grid = new ArrayList<>(9);
                for (int i = 0; i < 9; i++) {
                    grid.add(container.getItem(i));
                }
                List<ItemStack> opts = com.golemlogix.system.RecipeConflicts.craftingOptions(level, grid);
                yield opts.size() > 1 ? opts : List.of();
            }
            case SMITHING -> {
                List<ItemStack> cells = List.of(
                        container.getItem(SMITH_TEMPLATE),
                        container.getItem(SMITH_BASE),
                        container.getItem(SMITH_ADDITION));
                List<ItemStack> opts = com.golemlogix.system.RecipeConflicts.smithingOptions(level, cells);
                yield opts.size() > 1 ? opts : List.of();
            }
            case PROCESSING -> processingCookingConflictOptions();
            case STONECUTTING -> List.of();
        };
    }

    private List<ItemStack> processingCookingConflictOptions() {
        if (!container.getItem(OUT_START + 1).isEmpty() || !container.getItem(OUT_START + 2).isEmpty()) {
            return List.of();
        }
        ItemStack single = ItemStack.EMPTY;
        for (int i = 0; i < 9; i++) {
            ItemStack s = container.getItem(i);
            if (!s.isEmpty()) {
                if (!single.isEmpty() || FluidGhostItem.is(s)) {
                    return List.of();
                }
                single = s;
            }
        }
        if (single.isEmpty()) {
            return List.of();
        }
        List<ItemStack> base = com.golemlogix.system.RecipeConflicts.cookingOptions(level, Fuzzy.plain(single));
        if (base.size() <= 1) {
            return List.of();
        }
        int mult = Math.max(1, single.getCount());
        List<ItemStack> scaled = new ArrayList<>(base.size());
        for (ItemStack opt : base) {
            long count = (long) opt.getCount() * mult;
            if (count >= 1 && count <= MAX_ITEM_GHOST) {
                scaled.add(opt.copyWithCount((int) count));
            }
        }
        return scaled.size() > 1 ? List.copyOf(scaled) : List.of();
    }

    /** Fuzzy mode: an internal-CPU recipe takes what the recipe accepts; a processing input takes its chosen tag or any components. */
    public boolean isFuzzy() {
        return data.get(1) != 0;
    }

    @Override
    public boolean fuzzyActive(int slotId) {
        return isFuzzy() && isInputSlotActive(slotId) && itemGhost(slotId);
    }

    /** A tag is chosen for processing inputs only: internal-CPU recipes decide for themselves. */
    @Override
    public boolean canCycleFuzzy(int slotId) {
        return fuzzyActive(slotId) && isProcessingMode();
    }

    @Override
    public Component fuzzyLine(int slotId) {
        if (fuzzyActive(slotId) && isInternalCpuMode()) {
            return Component.translatable("tooltip.golem_logix.fuzzy",
                    Component.translatable("tooltip.golem_logix.fuzzy.recipe")).withStyle(ChatFormatting.AQUA);
        }
        return super.fuzzyLine(slotId);
    }

    /** The slot window: how many of a processing cell's item (1..99) or mB of its fluid; internal-CPU modes take one each. */
    public void setCount(int slot, int amount) {
        if (slot < 0 || slot >= OUT_START + 3 || !isProcessingMode()) {
            return;
        }
        ItemStack s = container.getItem(slot);
        if (s.isEmpty()) {
            return;
        }
        container.setItem(slot, FluidGhostItem.is(s)
                ? FluidGhostItem.withAmount(s, Math.clamp(amount, 1, MAX_FLUID_GHOST))
                : s.copyWithCount(Math.clamp(amount, 1, MAX_ITEM_GHOST)));
        broadcastChanges();
    }

    /** Whether a single slot quantity can be doubled without exceeding its upper bound. */
    public static boolean canMultiplyAmount(int current, int max) {
        return PatternBatchMath.canMultiplyAmount(current, max);
    }

    /** Whether a single slot quantity can be halved evenly without rounding loss. */
    public static boolean canDivideAmount(int current) {
        return PatternBatchMath.canDivideAmount(current);
    }

    /**
     * Atomic batch x2 check: true only in Processing mode when at least one input and one output are present
     * and every non-empty input and output fits within its max bound when doubled.
     */
    public boolean canMultiply2() {
        if (!isProcessingMode()) {
            return false;
        }
        boolean hasInput = false;
        boolean hasOutput = false;
        for (int i = GRID_START; i < OUT_START + 3; i++) {
            ItemStack s = container.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (i < OUT_START) {
                hasInput = true;
            } else {
                hasOutput = true;
            }
            if (FluidGhostItem.is(s)) {
                if (!canMultiplyAmount(FluidGhostItem.amount(s), MAX_FLUID_GHOST)) {
                    return false;
                }
            } else if (!canMultiplyAmount(s.getCount(), MAX_ITEM_GHOST)) {
                return false;
            }
        }
        return hasInput && hasOutput;
    }

    /**
     * Atomic batch /2 check: true only in Processing mode when at least one input and one output are present
     * and every non-empty input and output is >= 2 and evenly divisible by 2.
     */
    public boolean canDivide2() {
        if (!isProcessingMode()) {
            return false;
        }
        boolean hasInput = false;
        boolean hasOutput = false;
        for (int i = GRID_START; i < OUT_START + 3; i++) {
            ItemStack s = container.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (i < OUT_START) {
                hasInput = true;
            } else {
                hasOutput = true;
            }
            if (FluidGhostItem.is(s)) {
                if (!canDivideAmount(FluidGhostItem.amount(s))) {
                    return false;
                }
            } else if (!canDivideAmount(s.getCount())) {
                return false;
            }
        }
        return hasInput && hasOutput;
    }

    private void multiply2() {
        if (!canMultiply2()) {
            return;
        }
        withUpdating(() -> {
            for (int i = GRID_START; i < OUT_START + 3; i++) {
                ItemStack s = container.getItem(i);
                if (s.isEmpty()) {
                    continue;
                }
                container.setItem(i, FluidGhostItem.is(s)
                        ? FluidGhostItem.withAmount(s, FluidGhostItem.amount(s) * 2)
                        : s.copyWithCount(s.getCount() * 2));
            }
        });
        broadcastChanges();
    }

    private void divide2() {
        if (!canDivide2()) {
            return;
        }
        withUpdating(() -> {
            for (int i = GRID_START; i < OUT_START + 3; i++) {
                ItemStack s = container.getItem(i);
                if (s.isEmpty()) {
                    continue;
                }
                container.setItem(i, FluidGhostItem.is(s)
                        ? FluidGhostItem.withAmount(s, FluidGhostItem.amount(s) / 2)
                        : s.copyWithCount(s.getCount() / 2));
            }
        });
        broadcastChanges();
    }

    @Override
    public void setGhost(Player player, int slotId, ItemStack stack) {
        // fluids, manual outputs, and grated-out cells belong to processing patterns only
        if (!isProcessingMode() && (FluidGhostItem.is(stack) || isOutputSlot(slotId) || !isInputSlotActive(slotId))) {
            return;
        }
        super.setGhost(player, slotId, stack);
        syncLoadedFacesForEmptySlots();
        refreshCraftingResult();
    }

    public Container getContainer() {
        return container;
    }

    private static boolean isOutputSlot(int slotId) {
        return slotId >= OUT_START && slotId < OUT_START + 3;
    }

    /** Runs a batch of container mutations without re-entering slotsChanged -> refreshCraftingResult on each slot. */
    private void withUpdating(Runnable action) {
        updating = true;
        try {
            action.run();
        } finally {
            updating = false;
        }
    }

    private void clearRecipeSlots() {
        clearLoadedFaces();
        for (int i = 0; i < OUT_START + 3; i++) {
            container.setItem(i, ItemStack.EMPTY);
        }
    }

    @Override
    public boolean countsGhostStack(int slotId) {
        return isProcessingMode();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (isGhost(slotId) && !isProcessingMode()) {
            if (slotId == OUT_START && mode() == PatternData.Mode.STONECUTTING && clickType == ClickType.PICKUP) {
                if (!level.isClientSide()) {
                    cycleStonecut(button == 1 ? -1 : 1);
                }
                return;
            }
            if (!isInputSlotActive(slotId)) {
                return;
            }
            boolean fluid = FluidGhostItem.is(ghostFor(getCarried()));
            if (fluid && clickType == ClickType.PICKUP) {
                return;
            }
        }
        if (handleGhostClick(slotId, button, clickType)) {
            syncLoadedFacesForEmptySlots();
            if (!isProcessingMode()) {
                refreshCraftingResult();
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public void slotsChanged(Container changed) {
        super.slotsChanged(changed);
        if (!updating) {
            syncLoadedFacesForEmptySlots();
            refreshCraftingResult();
        }
    }

    private void normalizeInternalInputs() {
        for (int i = 0; i < 9; i++) {
            ItemStack s = container.getItem(i);
            if (!isInputSlotActive(i) || FluidGhostItem.is(s)) {
                if (!s.isEmpty()) {
                    container.setItem(i, ItemStack.EMPTY);
                }
            } else if (!s.isEmpty() && s.getCount() != 1) {
                container.setItem(i, s.copyWithCount(1));
            }
        }
    }

    private void refreshCraftingResult() {
        PatternData.Mode m = mode();
        if (m == PatternData.Mode.PROCESSING || level.isClientSide()) {
            return;
        }
        withUpdating(() -> {
            normalizeInternalInputs();
            ItemStack out = ItemStack.EMPTY;
            if (m == PatternData.Mode.CRAFTING) {
                List<ItemStack> grid = new ArrayList<>(9);
                for (int i = 0; i < 9; i++) {
                    grid.add(container.getItem(i));
                }
                ItemStack cur = container.getItem(OUT_START);
                var match = com.golemlogix.system.RecipeConflicts.resolveCrafting(
                        level, com.golemlogix.system.RecipeConflicts.craftingInput(grid), cur);
                out = match.map(v -> v.output().copy()).orElse(ItemStack.EMPTY);
            } else if (m == PatternData.Mode.STONECUTTING) {
                List<ItemStack> opts = CraftingJob.stonecutOptions(level, container.getItem(STONECUT_SLOT));
                if (!opts.isEmpty()) {
                    ItemStack cur = container.getItem(OUT_START);
                    out = opts.get(0).copy();
                    if (!cur.isEmpty()) {
                        ItemKey curKey = ItemKey.of(cur);
                        for (ItemStack o : opts) {
                            if (ItemKey.of(o).equals(curKey)) {
                                out = o.copy();
                                break;
                            }
                        }
                    }
                }
            } else if (m == PatternData.Mode.SMITHING) {
                List<ItemStack> cells = List.of(
                        container.getItem(SMITH_TEMPLATE),
                        container.getItem(SMITH_BASE),
                        container.getItem(SMITH_ADDITION));
                ItemStack cur = container.getItem(OUT_START);
                var match = com.golemlogix.system.RecipeConflicts.resolveSmithing(
                        level, com.golemlogix.system.RecipeConflicts.smithingInput(cells), cur);
                out = match.map(v -> v.output().copy()).orElse(ItemStack.EMPTY);
            }
            if (!ItemStack.matches(container.getItem(OUT_START), out)) {
                container.setItem(OUT_START, out);
            }
            for (int i = 1; i < 3; i++) {
                if (!container.getItem(OUT_START + i).isEmpty()) {
                    container.setItem(OUT_START + i, ItemStack.EMPTY);
                }
            }
        });
    }

    private void selectStonecut(int idx) {
        if (mode() != PatternData.Mode.STONECUTTING || level.isClientSide()) {
            return;
        }
        List<ItemStack> opts = CraftingJob.stonecutOptions(level, container.getItem(STONECUT_SLOT));
        if (idx >= 0 && idx < opts.size()) {
            withUpdating(() -> container.setItem(OUT_START, opts.get(idx).copy()));
            broadcastChanges();
        }
    }

    private void cycleStonecut(int delta) {
        List<ItemStack> opts = CraftingJob.stonecutOptions(level, container.getItem(STONECUT_SLOT));
        if (opts.size() <= 1) {
            return;
        }
        ItemStack cur = container.getItem(OUT_START);
        int idx = 0;
        if (!cur.isEmpty()) {
            ItemKey curKey = ItemKey.of(cur);
            for (int i = 0; i < opts.size(); i++) {
                if (ItemKey.of(opts.get(i)).equals(curKey)) {
                    idx = i;
                    break;
                }
            }
        }
        selectStonecut(Math.floorMod(idx + delta, opts.size()));
    }

    /** Switches mode; switching into Processing carries over summed active inputs and the current output for customization. */
    private void switchMode(PatternData.Mode next) {
        PatternData.Mode prev = mode();
        if (next == prev) {
            return;
        }
        List<ItemStack> activeInputs = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (isInputSlotActive(i)) {
                ItemStack s = container.getItem(i);
                if (!s.isEmpty()) {
                    activeInputs.add(s.copy());
                }
            }
        }
        ItemStack prevOut = container.getItem(OUT_START).copy();
        if (next == PatternData.Mode.PROCESSING) {
            withUpdating(() -> {
                clearRecipeSlots();
                data.set(0, next.ordinal());
                int slot = 0;
                for (ItemStack s : activeInputs) {
                    ItemStack clean = sanitizeProcessingStack(s);
                    if (!clean.isEmpty() && !mergeProcessingInput(slot, clean) && slot < 9) {
                        container.setItem(slot++, clean);
                    }
                }
                ItemStack cleanOut = sanitizeProcessingStack(prevOut);
                if (!cleanOut.isEmpty()) {
                    container.setItem(OUT_START, cleanOut);
                }
            });
            broadcastChanges();
            return;
        }
        withUpdating(() -> {
            if (next == PatternData.Mode.CRAFTING) {
                for (int i = 0; i < 9; i++) {
                    ItemStack s = container.getItem(i);
                    container.setItem(i, s.isEmpty() || FluidGhostItem.is(s) ? ItemStack.EMPTY : Fuzzy.plain(s).copyWithCount(1));
                }
                for (int i = 0; i < 3; i++) {
                    container.setItem(OUT_START + i, ItemStack.EMPTY);
                }
            } else {
                clearRecipeSlots();
                List<ItemStack> plain = new ArrayList<>();
                for (ItemStack s : activeInputs) {
                    if (!FluidGhostItem.is(s)) {
                        plain.add(Fuzzy.plain(s).copyWithCount(1));
                    }
                }
                if (next == PatternData.Mode.STONECUTTING) {
                    if (!plain.isEmpty()) {
                        container.setItem(STONECUT_SLOT, plain.get(0));
                    }
                } else if (next == PatternData.Mode.SMITHING) {
                    for (int i = 0; i < Math.min(3, plain.size()); i++) {
                        container.setItem(SMITH_TEMPLATE + i, plain.get(i));
                    }
                }
            }
            data.set(0, next.ordinal());
        });
        refreshCraftingResult();
        broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= BUTTON_SELECT_CONFLICT_BASE) {
            selectConflict(id - BUTTON_SELECT_CONFLICT_BASE);
            return true;
        }
        if (id == BUTTON_CYCLE_CONFLICT_PREV || id == BUTTON_CYCLE_CONFLICT_NEXT) {
            int delta = id == BUTTON_CYCLE_CONFLICT_NEXT ? 1 : -1;
            if (mode() == PatternData.Mode.STONECUTTING) {
                cycleStonecut(delta);
            } else {
                cycleConflict(delta);
            }
            return true;
        }
        if (id >= BUTTON_SELECT_STONECUT_BASE) {
            selectStonecut(id - BUTTON_SELECT_STONECUT_BASE);
            return true;
        }
        switch (id) {
            case BUTTON_TOGGLE -> {
                switchMode(isCraftingMode() ? PatternData.Mode.PROCESSING : PatternData.Mode.CRAFTING);
                return true;
            }
            case BUTTON_MODE_CRAFTING -> {
                switchMode(PatternData.Mode.CRAFTING);
                return true;
            }
            case BUTTON_MODE_PROCESSING -> {
                switchMode(PatternData.Mode.PROCESSING);
                return true;
            }
            case BUTTON_MODE_STONECUTTING -> {
                switchMode(PatternData.Mode.STONECUTTING);
                return true;
            }
            case BUTTON_MODE_SMITHING -> {
                switchMode(PatternData.Mode.SMITHING);
                return true;
            }
            case BUTTON_CLEAR -> {
                withUpdating(this::clearRecipeSlots);
                refreshCraftingResult();
                return true;
            }
            case BUTTON_LOAD -> {
                loadFromCard();
                return true;
            }
            case BUTTON_FUZZY -> {
                data.set(1, isFuzzy() ? 0 : 1);
                if (!isFuzzy()) {
                    // exact again: the chosen tags go away with it
                    withUpdating(() -> {
                        for (int i = 0; i < 9; i++) {
                            ItemStack s = container.getItem(i);
                            if (Fuzzy.tag(s) != null) {
                                container.setItem(i, Fuzzy.plain(s));
                            }
                        }
                    });
                }
                return true;
            }
            case BUTTON_ENCODE -> {
                encode(player);
                return true;
            }
            case BUTTON_MULTIPLY_2 -> {
                multiply2();
                return true;
            }
            case BUTTON_DIVIDE_2 -> {
                divide2();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Legacy helper kept for existing callers/tests. */
    public void fillFromRecipe(boolean craftingRecipe, List<List<ItemStack>> inputs, List<ItemStack> outputs) {
        fillFromRecipe(craftingRecipe ? PatternData.Mode.CRAFTING : PatternData.Mode.PROCESSING, inputs, outputs);
    }

    private void selectConflict(int idx) {
        if (level.isClientSide()) {
            return;
        }
        List<ItemStack> opts = conflictOptions();
        if (idx >= 0 && idx < opts.size()) {
            withUpdating(() -> container.setItem(OUT_START, opts.get(idx).copy()));
            broadcastChanges();
        }
    }

    private void cycleConflict(int delta) {
        List<ItemStack> opts = conflictOptions();
        if (opts.size() <= 1) {
            return;
        }
        int cur = com.golemlogix.system.RecipeConflicts.indexOfChoice(opts, container.getItem(OUT_START));
        int next = Math.floorMod((cur < 0 ? 0 : cur) + delta, opts.size());
        selectConflict(next);
    }

    /**
     * A recipe from JEI ("+"): populates the encoder in the recipe's mode without consuming real items.
     */
    public void fillFromRecipe(PatternData.Mode targetMode, List<List<ItemStack>> inputs, List<ItemStack> outputs) {
        withUpdating(() -> {
            clearRecipeSlots();
            data.set(0, targetMode.ordinal());
            switch (targetMode) {
                case CRAFTING -> {
                    fillCraftingInputs(inputs);
                    if (!outputs.isEmpty() && !outputs.get(0).isEmpty() && !FluidGhostItem.is(outputs.get(0))) {
                        container.setItem(OUT_START, outputs.get(0).copy());
                    }
                }
                case PROCESSING -> fillProcessingRecipe(inputs, outputs);
                case STONECUTTING -> {
                    ItemStack first = inputs.isEmpty() ? ItemStack.EMPTY : firstOf(inputs.get(0));
                    if (!first.isEmpty() && !FluidGhostItem.is(first)) {
                        container.setItem(STONECUT_SLOT, first.copyWithCount(1));
                    }
                    if (!outputs.isEmpty() && !outputs.get(0).isEmpty() && !FluidGhostItem.is(outputs.get(0))) {
                        container.setItem(OUT_START, outputs.get(0).copy());
                    }
                }
                case SMITHING -> {
                    for (int i = 0; i < Math.min(3, inputs.size()); i++) {
                        ItemStack first = firstOf(inputs.get(i));
                        if (!first.isEmpty() && !FluidGhostItem.is(first)) {
                            container.setItem(SMITH_TEMPLATE + i, first.copyWithCount(1));
                        }
                    }
                    if (!outputs.isEmpty() && !outputs.get(0).isEmpty() && !FluidGhostItem.is(outputs.get(0))) {
                        container.setItem(OUT_START, outputs.get(0).copy());
                    }
                }
            }
        });
        refreshCraftingResult();
        broadcastChanges();
    }

    private void fillCraftingInputs(List<List<ItemStack>> inputs) {
        for (int i = 0; i < Math.min(9, inputs.size()); i++) {
            ItemStack first = firstOf(inputs.get(i));
            boolean usable = !first.isEmpty() && !FluidGhostItem.is(first);
            container.setItem(i, usable ? first.copyWithCount(1) : ItemStack.EMPTY);
        }
    }

    private void fillProcessingRecipe(List<List<ItemStack>> inputs, List<ItemStack> outputs) {
        int slot = 0;
        for (List<ItemStack> opts : inputs) {
            ItemStack first = sanitizeProcessingStack(firstOf(opts));
            if (first.isEmpty()) {
                continue;
            }
            if (!mergeProcessingInput(slot, first) && slot < 9) {
                container.setItem(slot++, first);
            }
        }
        for (int i = 0; i < Math.min(3, outputs.size()); i++) {
            ItemStack out = sanitizeProcessingStack(outputs.get(i));
            if (!out.isEmpty()) {
                container.setItem(OUT_START + i, out);
            }
        }
    }

    private boolean mergeProcessingInput(int filledSlots, ItemStack stack) {
        boolean fluid = FluidGhostItem.is(stack);
        for (int k = 0; k < filledSlots; k++) {
            ItemStack ex = container.getItem(k);
            if (fluid && Ingredients.key(ex).equals(Ingredients.key(stack))) {
                // the same fluid twice: one ghost with the summed mB
                long sum = (long) FluidGhostItem.amount(ex) + FluidGhostItem.amount(stack);
                container.setItem(k, FluidGhostItem.withAmount(ex, (int) Math.clamp(sum, 1L, MAX_FLUID_GHOST)));
                return true;
            }
            if (!fluid && ItemStack.isSameItemSameComponents(ex, stack)) {
                container.setItem(k, ex.copyWithCount(Math.min(MAX_ITEM_GHOST, ex.getCount() + stack.getCount())));
                return true;
            }
        }
        return false;
    }

    private static ItemStack sanitizeProcessingStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (FluidGhostItem.is(stack)) {
            if (FluidGhostItem.fluid(stack).isEmpty()) {
                return ItemStack.EMPTY;
            }
            return FluidGhostItem.withAmount(stack, Math.clamp(FluidGhostItem.amount(stack), 1, MAX_FLUID_GHOST));
        }
        return stack.copyWithCount(Math.clamp(stack.getCount(), 1, MAX_ITEM_GHOST));
    }

    private static ItemStack firstOf(List<ItemStack> options) {
        for (ItemStack s : options) {
            if (!s.isEmpty()) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    private void loadFromCard() {
        PatternData fromIn = container.getItem(CARD_IN).get(ModDataComponents.PATTERN.get());
        PatternData fromOut = container.getItem(CARD_OUT).get(ModDataComponents.PATTERN.get());
        loadPattern(fromIn != null ? fromIn : fromOut);
    }

    /** Open the card's recipe in the grid (for editing). */
    void loadPattern(@Nullable PatternData pattern) {
        if (pattern == null) {
            return;
        }
        withUpdating(() -> {
            clearRecipeSlots();
            PatternData.Mode m = pattern.mode();
            data.set(0, m.ordinal());
            data.set(1, pattern.isFuzzy() ? 1 : 0);
            switch (m) {
                case CRAFTING -> {
                    for (int i = 0; i < Math.min(9, pattern.inputs().size()); i++) {
                        container.setItem(i, pattern.inputs().get(i).copy());
                    }
                }
                case PROCESSING -> {
                    for (int i = 0; i < Math.min(9, pattern.inputs().size()); i++) {
                        ItemStack in = pattern.inputs().get(i).copy();
                        container.setItem(i, Fuzzy.withTag(in, Fuzzy.tagOfSpec(pattern.spec(i))));
                        Direction face = pattern.inputFace(i);
                        if (!in.isEmpty() && face != null) {
                            loadedFaces[i] = face;
                            loadedInputKeys[i] = Ingredients.key(Fuzzy.plain(in));
                        }
                    }
                }
                case STONECUTTING -> {
                    for (ItemStack in : pattern.inputs()) {
                        if (!in.isEmpty()) {
                            container.setItem(STONECUT_SLOT, in.copyWithCount(1));
                            break;
                        }
                    }
                }
                case SMITHING -> {
                    for (int i = 0; i < Math.min(3, pattern.inputs().size()); i++) {
                        container.setItem(SMITH_TEMPLATE + i, pattern.inputs().get(i).copy());
                    }
                }
            }
            for (int i = 0; i < Math.min(3, pattern.outputs().size()); i++) {
                container.setItem(OUT_START + i, pattern.outputs().get(i).copy());
            }
        });
        refreshCraftingResult();
        broadcastChanges();
    }

    private void encode(Player player) {
        ItemStack card = container.getItem(CARD_IN);
        // a written card lies in the output slot: overwrite it (recipe editing), no blank card is needed
        boolean rewrite = CopperPunchCardItem.hasPattern(container.getItem(CARD_OUT));
        if (!rewrite && (card.isEmpty() || !(card.getItem() instanceof CopperPunchCardItem))) {
            player.displayClientMessage(Component.translatable("message.golem_logix.encoder.no_card"), true);
            return;
        }
        if (!rewrite && !container.getItem(CARD_OUT).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.golem_logix.encoder.output_full"), true);
            return;
        }

        ItemStack outCard = container.getItem(CARD_OUT);
        boolean keepInputFaces = (rewrite ? outCard.getItem() : card.getItem()) instanceof DiamondPunchCardItem;
        PatternData pattern = buildPatternData(player, keepInputFaces);
        if (pattern == null) {
            return;
        }

        if (rewrite) {
            container.setItem(CARD_OUT, CopperPunchCardItem.written(outCard.getItem(), pattern));
            player.displayClientMessage(Component.translatable("message.golem_logix.encoder.rewritten"), true);
            return;
        }
        ItemStack encoded = CopperPunchCardItem.written(card.getItem(), pattern);
        card.shrink(1);
        container.setItem(CARD_IN, card.isEmpty() ? ItemStack.EMPTY : card);
        container.setItem(CARD_OUT, encoded);
        player.displayClientMessage(Component.translatable("message.golem_logix.encoder.done"), true);
    }

    @Nullable
    private PatternData buildPatternData(Player player, boolean keepInputFaces) {
        List<ItemStack> inputs = new ArrayList<>();
        List<ItemStack> outputs = new ArrayList<>();
        // fuzziness per input: the recipe's own choice in internal-CPU modes, the ghost's tag (or any components) in processing
        List<String> fuzzy = new ArrayList<>();
        List<String> inputFaces = new ArrayList<>();
        PatternData.Mode m = mode();
        switch (m) {
            case CRAFTING -> {
                for (int i = 0; i < 9; i++) {
                    ItemStack s = Fuzzy.plain(container.getItem(i));
                    inputs.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1));
                    fuzzy.add(isFuzzy() && !s.isEmpty() ? Fuzzy.RECIPE : Fuzzy.EXACT);
                }
                List<ItemStack> result = CraftingJob.craftResult(level, inputs, container.getItem(OUT_START));
                if (result == null) {
                    player.displayClientMessage(Component.translatable("message.golem_logix.encoder.no_recipe"), true);
                    return null;
                }
                outputs.add(result.get(0));
            }
            case STONECUTTING -> {
                ItemStack in = Fuzzy.plain(container.getItem(STONECUT_SLOT));
                if (!in.isEmpty()) {
                    inputs.add(in.copyWithCount(1));
                    fuzzy.add(isFuzzy() ? Fuzzy.RECIPE : Fuzzy.EXACT);
                }
                List<ItemStack> result = CraftingJob.stonecutResult(level, inputs, container.getItem(OUT_START));
                if (result == null) {
                    player.displayClientMessage(Component.translatable("message.golem_logix.encoder.no_recipe"), true);
                    return null;
                }
                outputs.add(result.get(0));
            }
            case SMITHING -> {
                for (int i = SMITH_TEMPLATE; i <= SMITH_ADDITION; i++) {
                    ItemStack s = Fuzzy.plain(container.getItem(i));
                    inputs.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1));
                    fuzzy.add(isFuzzy() && !s.isEmpty() ? Fuzzy.RECIPE : Fuzzy.EXACT);
                }
                List<ItemStack> result = CraftingJob.smithResult(level, inputs, container.getItem(OUT_START));
                if (result == null) {
                    player.displayClientMessage(Component.translatable("message.golem_logix.encoder.no_recipe"), true);
                    return null;
                }
                outputs.add(result.get(0));
            }
            case PROCESSING -> {
                for (int i = 0; i < 9; i++) {
                    ItemStack s = container.getItem(i);
                    if (!s.isEmpty()) {
                        ItemStack plain = Fuzzy.plain(s).copy();
                        inputs.add(plain);
                        fuzzy.add(isFuzzy() ? Fuzzy.specOf(s) : Fuzzy.EXACT);
                        Direction preserved = (keepInputFaces && loadedFaces[i] != null && loadedInputKeys[i] != null
                                && loadedInputKeys[i].equals(Ingredients.key(plain)))
                                ? loadedFaces[i] : null;
                        inputFaces.add(PatternData.serializeFace(preserved));
                    }
                }
                for (int i = 0; i < 3; i++) {
                    ItemStack s = container.getItem(OUT_START + i);
                    if (!s.isEmpty()) {
                        outputs.add(s.copy());
                    }
                }
            }
        }
        PatternData pattern = new PatternData(m, inputs, outputs, fuzzy, keepInputFaces ? inputFaces : List.of());
        if (!pattern.isValid()) {
            player.displayClientMessage(Component.translatable("message.golem_logix.encoder.incomplete"), true);
            return null;
        }
        return pattern;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || isGhost(index)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == CARD_IN || index == CARD_OUT) {
            if (!this.moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof CopperPunchCardItem) {
            if (CopperPunchCardItem.hasPattern(stack)) {
                // a written card goes to the editing slot (if free) or input slot (if free); either unpacks its recipe
                int target = container.getItem(CARD_OUT).isEmpty() ? CARD_OUT
                        : container.getItem(CARD_IN).isEmpty() ? CARD_IN : -1;
                if (target < 0) {
                    return ItemStack.EMPTY;
                }
                ItemStack one = stack.split(1);
                this.slots.get(target).setByPlayer(one, ItemStack.EMPTY);
            } else if (!this.moveItemStackTo(stack, CARD_IN, CARD_IN + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        return finishQuickMove(slot, stack, copy, player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // the contents stay in the encoder (blank cards, the finished card, the recipe)
        if (container instanceof SimpleContainer sc) {
            sc.removeListener(listener);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValidNetwork(access, player, ModBlocks.PATTERN_ENCODER.get());
    }
}
