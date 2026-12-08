package com.golemlogix.menu;

import com.golemlogix.blockentity.CardCatalogBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.SchematicConcentratorBlockEntity;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModMenus;
import com.golemlogix.network.ConcentratorLayoutPayload;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.MultiblockTargetResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cryo Schematic Concentrator window: the punch cards of all Pattern Providers of the network (and Catalog places) in one scrolling list.
 * Rows are grouped by category: "Crafting Table" (providers with only crafting-table cards, empty ones without a machine, and catalogs),
 * then by the machine the provider feeds (by its block name), and at the end providers with machine cards but no machine.
 * The window slots are the providers' real slots: cards can be taken out and put in; the server shifts the window by rows and sends
 * the layout (headers, icons, labels) in a ConcentratorLayoutPayload packet.
 */
public class ConcentratorMenu extends GolemMenu implements ScrollableMenu {
    public static final int IMAGE_WIDTH = 224;
    public static final int IMAGE_HEIGHT = 240;
    public static final int COLS = 9, ROWS = 6, WINDOW = COLS * ROWS;
    public static final int ICON_X = 9, GRID_X = 30, GRID_Y = 20;
    public static final int PING_X = GRID_X + COLS * 18 + 3;
    public static final int SCROLL_X = PING_X + 15, INFO_Y = GRID_Y + ROWS * 18 + 3;
    public static final int DATA_ROW = 0, DATA_SIZE = 1;
    private static final long PERIODIC_REBUILD_TICKS = 20;
    private static final long FILTER_REBUILD_TICKS = 4;

    /** A layout row: a category header or a row of slots (count = how many slots in it are active). */
    public record RowInfo(boolean header, ItemStack icon, Component title, int count,
                          @Nullable BlockPos targetPos, Component pingLabel, String customName) {
        public RowInfo(boolean header, ItemStack icon, Component title, int count) {
            this(header, icon, title, count, null, Component.empty(), "");
        }
    }

    /** A row on the server: where its slots come from. */
    private record Entry(RowInfo info, @Nullable Container container, @Nullable BlockEntity owner, int start, boolean crafting, String key) {
    }

    @Nullable
    private final Level level;
    @Nullable
    private final BlockPos pos;
    @Nullable
    private final ServerPlayer player;
    private final ContainerData data;
    private List<Entry> entries = List.of();
    private List<String> sentKeys = List.of();
    private int row = 0;
    private int pendingRow = 0;
    private String filter = "";
    private boolean filterDirty = false;
    private boolean layoutSent = false;
    private int lastPatternEpoch = GolemNetwork.patternEpoch();
    private long nextPeriodicRebuildTick = Long.MIN_VALUE;
    private long nextFilterRebuildTick = Long.MIN_VALUE;
    // client
    private List<RowInfo> clientRows = List.of();
    public int clientVersion = 0;

    public static ConcentratorMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new ConcentratorMenu(id, inv, null, null);
    }

    public ConcentratorMenu(int id, Inventory inv, @Nullable Level level, @Nullable BlockPos pos) {
        super(ModMenus.CONCENTRATOR.get(), id);
        this.level = level;
        this.pos = pos;
        this.player = level != null && inv.player instanceof ServerPlayer sp ? sp : null;
        Container grid = level != null ? new Window() : new SimpleContainer(WINDOW);
        this.data = level != null ? new ContainerData() {
            @Override
            public int get(int index) {
                return row;
            }

            @Override
            public void set(int index, int value) {
                row = value;
            }

            @Override
            public int getCount() {
                return DATA_SIZE;
            }
        } : new SimpleContainerData(DATA_SIZE);
        for (int i = 0; i < WINDOW; i++) {
            this.addSlot(new CardSlot(grid, i, GRID_X + (i % COLS) * 18, GRID_Y + (i / COLS) * 18, this));
        }
        this.containerSlotCount = WINDOW;
        addPlayerSlots(inv, (IMAGE_WIDTH - 162) / 2, IMAGE_HEIGHT - 82);
        addDataSlots(data);
        if (level != null && level.getBlockEntity(pos) instanceof SchematicConcentratorBlockEntity be) {
            be.startOpen();
        }
        if (level != null) {
            entries = build();
            nextPeriodicRebuildTick = level.getGameTime() + PERIODIC_REBUILD_TICKS;
        }
    }

    // ------------------------------------------------------------------ rows

    /** The machine the provider feeds (the first suitable side), as an item for the icon and the name; empty if there is none. */
    public static ItemStack machineOf(Level level, PatternProviderBlockEntity p) {
        return MultiblockTargetResolver.machineOf(level, p.getBlockPos(), p.output().direction());
    }

    private static final class Category {
        final RowInfo header;
        final boolean crafting;
        final List<Entry> rows = new ArrayList<>();

        Category(RowInfo header, boolean crafting) {
            this.header = header;
            this.crafting = crafting;
        }
    }

    private static boolean matchesText(@Nullable String text, @Nullable FilterQuery query) {
        if (query == null || query.empty()) {
            return true;
        }
        if (query.byMod() || text == null || text.isEmpty()) {
            return false;
        }
        return text.toLowerCase(Locale.ROOT).contains(query.needle());
    }

    private static boolean matchesCategory(Component categoryTitle, ItemStack machine, @Nullable FilterQuery query) {
        if (query == null || query.empty()) {
            return true;
        }
        if (!machine.isEmpty() && query.matches(machine)) {
            return true;
        }
        return matchesText(categoryTitle.getString(), query);
    }

    private static boolean matchesAnyCard(Container c, int start, int count, @Nullable FilterQuery query) {
        if (query == null) {
            return true;
        }
        for (int k = 0; k < count; k++) {
            PatternData d = c.getItem(start + k).get(ModDataComponents.PATTERN.get());
            if (d == null) {
                continue;
            }
            for (ItemStack out : d.outputs()) {
                if (query.matches(out)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Internal-CPU mode of a homogeneous pattern list (CRAFTING if mixed internal modes, null if empty or any PROCESSING). */
    @Nullable
    private static PatternData.Mode internalModeOf(List<PatternData> patterns) {
        if (patterns.isEmpty()) {
            return null;
        }
        PatternData.Mode common = null;
        for (PatternData p : patterns) {
            if (!p.isInternalCpu()) {
                return null;
            }
            if (common == null) {
                common = p.mode();
            } else if (common != p.mode()) {
                common = PatternData.Mode.CRAFTING;
            }
        }
        return common;
    }

    /** Uniform internal-CPU mode of cards in a catalog row slice (defaults to CRAFTING if empty or mixed). */
    private static PatternData.Mode catalogRowMode(Container c, int start, int count) {
        PatternData.Mode common = null;
        for (int k = 0; k < count; k++) {
            PatternData d = c.getItem(start + k).get(ModDataComponents.PATTERN.get());
            if (d == null || !d.isInternalCpu()) {
                continue;
            }
            if (common == null) {
                common = d.mode();
            } else if (common != d.mode()) {
                return PatternData.Mode.CRAFTING;
            }
        }
        return common == null ? PatternData.Mode.CRAFTING : common;
    }

    private static Category internalCategory(Map<String, Category> cats, Component craftTitle, PatternData.Mode mode) {
        return switch (mode) {
            case STONECUTTING -> cats.computeIfAbsent("0:1", k -> new Category(
                    new RowInfo(true, new ItemStack(Items.STONECUTTER), Blocks.STONECUTTER.getName(), 0), true));
            case SMITHING -> cats.computeIfAbsent("0:2", k -> new Category(
                    new RowInfo(true, new ItemStack(Items.SMITHING_TABLE), Blocks.SMITHING_TABLE.getName(), 0), true));
            default -> cats.computeIfAbsent("0:0", k -> new Category(
                    new RowInfo(true, new ItemStack(Items.CRAFTING_TABLE), craftTitle, 0), true));
        };
    }

    private static String posText(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private List<Entry> build() {
        if (level == null || pos == null) {
            return List.of();
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        // the keys order the categories: crafting table, machines by name, no machine
        Map<String, Category> cats = new TreeMap<>();
        Component craftTitle = Component.translatable("gui.golem_logix.concentrator.crafting");
        FilterQuery query = filter.isBlank() ? null : FilterQuery.parse(filter);
        addProviders(net, cats, craftTitle, query);
        addCatalogs(net, cats, craftTitle, query);
        return flattenCategories(cats);
    }

    private void addProviders(GolemNetwork net, Map<String, Category> cats, Component craftTitle, @Nullable FilterQuery query) {
        List<PatternProviderBlockEntity> providers = new ArrayList<>(net.providers());
        providers.sort(Comparator.comparingDouble(p -> p.getBlockPos().distSqr(pos)));
        for (PatternProviderBlockEntity p : providers) {
            if (p.isRemoved()) {
                continue;
            }
            List<PatternData> pats = p.getPatterns();
            PatternData.Mode internalMode = internalModeOf(pats);
            Level providerLevel = p.getLevel() != null ? p.getLevel() : level;
            ItemStack machine = internalMode != null ? ItemStack.EMPTY : machineOf(providerLevel, p);
            Category cat = categoryFor(cats, craftTitle, internalMode, pats.isEmpty(), machine);
            String customName = p.getCustomName() != null ? p.getCustomName().getString() : "";
            if (query != null
                    && !matchesAnyCard(p.getContainer(), 0, PatternProviderBlockEntity.SLOTS, query)
                    && !matchesText(customName, query)
                    && !matchesCategory(cat.header.title(), machine, query)) {
                continue;
            }
            Component baseLabel = Component.translatable("gui.golem_logix.concentrator.provider", posText(p.getBlockPos()));
            if (!machine.isEmpty()) {
                baseLabel = baseLabel.copy().append(" \u2192 ").append(machine.getHoverName());
            }
            Component label = customName.isEmpty()
                    ? baseLabel
                    : Component.literal(customName).append(" - ").append(baseLabel);
            Component pingLabel = !customName.isEmpty()
                    ? Component.literal(customName)
                    : !machine.isEmpty() ? machine.getHoverName() : cat.header.title();
            BlockPos targetPos = providerLevel.dimension().equals(level.dimension()) ? p.getBlockPos().immutable() : null;
            cat.rows.add(new Entry(new RowInfo(false, new ItemStack(ModBlocks.PATTERN_PROVIDER.get()), label,
                    PatternProviderBlockEntity.SLOTS, targetPos, pingLabel, customName),
                    p.getContainer(), p, 0, cat.crafting, "P" + p.getBlockPos().asLong() + ":" + customName));
        }
    }

    private static Category categoryFor(Map<String, Category> cats, Component craftTitle, @Nullable PatternData.Mode internalMode,
                                        boolean emptyPatterns, ItemStack machine) {
        if (internalMode != null) {
            return internalCategory(cats, craftTitle, internalMode);
        }
        if (machine.isEmpty() && emptyPatterns) {
            return internalCategory(cats, craftTitle, PatternData.Mode.CRAFTING);
        }
        if (!machine.isEmpty()) {
            String name = machine.getHoverName().getString();
            return cats.computeIfAbsent("1:" + name,
                    k -> new Category(new RowInfo(true, machine.copyWithCount(1), machine.getHoverName(), 0), false));
        }
        return cats.computeIfAbsent("2", k -> new Category(new RowInfo(true, new ItemStack(Items.BARRIER),
                Component.translatable("gui.golem_logix.concentrator.unconnected"), 0), false));
    }

    private void addCatalogs(GolemNetwork net, Map<String, Category> cats, Component craftTitle, @Nullable FilterQuery query) {
        for (CardCatalogBlockEntity c : net.catalogs()) {
            if (c.isRemoved() || !c.formed()) {
                continue;
            }
            Level catLevel = c.getLevel() != null ? c.getLevel() : level;
            BlockPos targetPos = catLevel.dimension().equals(level.dimension()) ? c.getBlockPos().immutable() : null;
            Component catalogName = ModBlocks.CARD_CATALOG.get().getName();
            int cap = c.capacity();
            for (int start = 0; start < cap; start += COLS) {
                int count = Math.min(COLS, cap - start);
                Category cat = internalCategory(cats, craftTitle, catalogRowMode(c.getCards(), start, count));
                if (query != null
                        && !matchesAnyCard(c.getCards(), start, count, query)
                        && !matchesText(cat.header.title().getString(), query)
                        && !matchesText(catalogName.getString(), query)) {
                    continue;
                }
                Component label = Component.translatable("gui.golem_logix.concentrator.catalog", posText(c.getBlockPos()), start + 1, start + count);
                cat.rows.add(new Entry(new RowInfo(false, start == 0 ? new ItemStack(ModBlocks.CARD_CATALOG.get()) : ItemStack.EMPTY,
                        label, count, targetPos, catalogName, ""),
                        c.getCards(), c, start, true, "C" + c.getBlockPos().asLong() + ":" + start + ":" + count));
            }
        }
    }

    private static List<Entry> flattenCategories(Map<String, Category> cats) {
        List<Entry> out = new ArrayList<>();
        for (Map.Entry<String, Category> e : cats.entrySet()) {
            Category cat = e.getValue();
            if (cat.rows.isEmpty()) {
                continue;
            }
            out.add(new Entry(cat.header, null, null, 0, cat.crafting, "H" + e.getKey()));
            out.addAll(cat.rows);
        }
        return out;
    }

    @Nullable
    private Entry entry(int index) {
        return index >= 0 && index < entries.size() ? entries.get(index) : null;
    }

    private static boolean live(@Nullable Entry e) {
        if (e == null || e.container == null || e.owner == null || e.owner.isRemoved()) {
            return false;
        }
        return !(e.owner instanceof CardCatalogBlockEntity cat) || cat.formed();
    }

    private static boolean liveSlot(@Nullable Entry e, int col) {
        if (!live(e) || col < 0 || col >= e.info.count()) {
            return false;
        }
        int abs = e.start + col;
        if (abs < 0 || abs >= e.container.getContainerSize()) {
            return false;
        }
        return !(e.owner instanceof CardCatalogBlockEntity cat) || abs < cat.capacity();
    }

    /** The window slots look into the list rows shifted by the first visible row. */
    private final class Window implements Container {
        @Nullable
        private Entry at(int i) {
            Entry e = entry(row + i / COLS);
            return liveSlot(e, i % COLS) ? e : null;
        }

        @Override
        public int getContainerSize() {
            return WINDOW;
        }

        @Override
        public boolean isEmpty() {
            return false;
        }

        @Override
        public ItemStack getItem(int i) {
            Entry e = at(i);
            return e == null ? ItemStack.EMPTY : e.container.getItem(e.start + i % COLS);
        }

        @Override
        public ItemStack removeItem(int i, int count) {
            Entry e = at(i);
            return e == null ? ItemStack.EMPTY : e.container.removeItem(e.start + i % COLS, count);
        }

        @Override
        public ItemStack removeItemNoUpdate(int i) {
            Entry e = at(i);
            return e == null ? ItemStack.EMPTY : e.container.removeItemNoUpdate(e.start + i % COLS);
        }

        @Override
        public void setItem(int i, ItemStack stack) {
            Entry e = at(i);
            if (e != null) {
                e.container.setItem(e.start + i % COLS, stack);
            }
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            for (int r = 0; r < ROWS; r++) {
                Entry e = entry(row + r);
                if (live(e)) {
                    e.container.setChanged();
                }
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
        }
    }

    /** A list slot: active only in a row of slots (not in a header and not past the end of a row). */
    public static class CardSlot extends Slot {
        private final ConcentratorMenu menu;

        CardSlot(Container c, int i, int x, int y, ConcentratorMenu menu) {
            super(c, i, x, y);
            this.menu = menu;
        }

        @Override
        public boolean isActive() {
            return menu.slotActive(getContainerSlot());
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (!isActive() || !stack.has(ModDataComponents.PATTERN.get())) {
                return false;
            }
            return !menu.craftingOnly(getContainerSlot()) || CardCatalogBlockEntity.isCraftingCard(stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return isActive();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }
    }

    /** Whether window slot i is active (on the server by the rows, on the client by the layout it received). */
    boolean slotActive(int i) {
        int r = row() + i / COLS;
        if (level != null) {
            return liveSlot(entry(r), i % COLS);
        }
        RowInfo info = r >= 0 && r < clientRows.size() ? clientRows.get(r) : null;
        return info != null && !info.header() && i % COLS < info.count();
    }

    /** A catalog slot: crafting-table cards only. */
    boolean craftingOnly(int i) {
        if (level == null) {
            return false;
        }
        Entry e = entry(row + i / COLS);
        return e != null && e.owner instanceof CardCatalogBlockEntity;
    }

    public int row() {
        return level != null ? row : data.get(DATA_ROW);
    }

    public List<RowInfo> clientRows() {
        return clientRows;
    }

    /** Server-side snapshot of the current layout rows (including target positions and custom names). */
    public List<RowInfo> serverRows() {
        List<RowInfo> out = new ArrayList<>(entries.size());
        for (Entry e : entries) {
            out.add(e.info());
        }
        return out;
    }

    public void setClientRows(List<RowInfo> rows) {
        clientRows = List.copyOf(rows);
        clientVersion++;
    }

    public int totalRows() {
        return level != null ? entries.size() : clientRows.size();
    }

    public int maxRow() {
        return Math.max(0, totalRows() - ROWS);
    }

    @Override
    public void view(int newRow, String newFilter) {
        if (level == null) {
            return;
        }
        pendingRow = newRow;
        if (!newFilter.equals(filter)) {
            filter = newFilter;
            long now = level.getGameTime();
            if (now >= nextFilterRebuildTick) {
                rebuild(now, true);
            } else {
                filterDirty = true;
                row = Math.max(0, Math.min(maxRow(), newRow));
            }
            return;
        }
        row = Math.max(0, Math.min(maxRow(), newRow));
    }

    private void rebuild(long now, boolean fromFilter) {
        entries = build();
        nextPeriodicRebuildTick = now + PERIODIC_REBUILD_TICKS;
        if (fromFilter) {
            nextFilterRebuildTick = now + FILTER_REBUILD_TICKS;
            filterDirty = false;
            row = Math.max(0, Math.min(maxRow(), pendingRow));
        } else {
            row = Math.max(0, Math.min(maxRow(), row));
        }
        layoutSent = true;
        sendLayout();
    }

    private boolean sameLayoutKeys() {
        if (entries.size() != sentKeys.size()) {
            return false;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).key().equals(sentKeys.get(i))) {
                return false;
            }
        }
        return true;
    }

    private void sendLayout() {
        if (player == null || sameLayoutKeys()) {
            return;
        }
        List<String> keys = new ArrayList<>(entries.size());
        List<RowInfo> rows = new ArrayList<>(entries.size());
        for (Entry e : entries) {
            keys.add(e.key());
            rows.add(e.info());
        }
        sentKeys = keys;
        PacketDistributor.sendToPlayer(player, new ConcentratorLayoutPayload(containerId, rows));
    }

    @Override
    public void broadcastChanges() {
        if (level != null) {
            long now = level.getGameTime();
            int curEpoch = GolemNetwork.patternEpoch();
            if (curEpoch != lastPatternEpoch) {
                lastPatternEpoch = curEpoch;
                nextPeriodicRebuildTick = now;
            }
            if (filterDirty && now >= nextFilterRebuildTick) {
                rebuild(now, true);
            } else if (now >= nextPeriodicRebuildTick) {
                // providers appear and disappear, cards get moved: the layout is rebuilt once a second
                rebuild(now, false);
            } else if (!layoutSent) {
                layoutSent = true;
                sendLayout();
            }
        }
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (index < containerSlotCount || slot == null || !slot.hasItem()) {
            return super.quickMoveStack(p, index);
        }
        ItemStack stack = slot.getItem();
        if (level == null || !stack.has(ModDataComponents.PATTERN.get())) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        boolean crafting = CardCatalogBlockEntity.isCraftingCard(stack);
        // a crafting-table card goes to the first free slot of the "Crafting Table" category, a machine card to the first slot at its machine
        for (int pass = 0; pass < 2 && !stack.isEmpty(); pass++) {
            for (Entry e : entries) {
                if (!live(e) || stack.isEmpty() || (e.owner instanceof CardCatalogBlockEntity && !crafting)) {
                    continue;
                }
                if (pass == 0 && e.crafting != crafting) {
                    continue;
                }
                for (int k = 0; k < e.info.count() && !stack.isEmpty(); k++) {
                    if (liveSlot(e, k) && e.container.getItem(e.start + k).isEmpty()) {
                        e.container.setItem(e.start + k, stack.split(1));
                    }
                }
            }
        }
        return finishQuickMove(slot, stack, copy, p);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (level != null && pos != null && level.isLoaded(pos)
                && level.getBlockEntity(pos) instanceof SchematicConcentratorBlockEntity be) {
            be.stopOpen();
        }
    }

    @Override
    public boolean stillValid(Player p) {
        if (level == null) {
            return true;
        }
        return pos != null && p.level() == level && level.isLoaded(pos)
                && level.getBlockState(pos).is(ModBlocks.SCHEMATIC_CONCENTRATOR.get())
                && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0
                && hasBuildPermission(p, level, pos);
    }
}
