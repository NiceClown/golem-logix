package com.golemlogix.client;

import com.golemlogix.config.GolemClientConfig;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.network.TerminalInfoPayload;
import com.golemlogix.network.TerminalListPayload;
import com.golemlogix.system.Gear;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Data model, filtering, sorting, bounded-LRU metadata caching, in-place count-delta updates,
 * budgeted {@code #tooltip} indexing, and persisted view preferences for {@link TerminalScreen}.
 */
public final class TerminalCatalog {
    public enum SortMode {
        NAME, COUNT, MOD;

        SortMode next() {
            SortMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }

        String langKey() {
            return "gui.golem_logix.sort." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** What the list shows: everything together (the default), only items or only fluids. */
    public enum ViewMode {
        ALL, ITEMS, FLUIDS;

        ViewMode next() {
            ViewMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }

        String langKey() {
            return "gui.golem_logix.view." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** A list row: either an item with a count or a fluid (then fluid is not empty). */
    record Row(ItemStack stack, long count, boolean craftable, FluidStack fluid, String name, String namespace,
               String countText, boolean gear) {
        boolean isFluid() {
            return !fluid.isEmpty();
        }

        /** Count "in units": buckets for a fluid. */
        double units() {
            return isFluid() ? fluid.getAmount() / 1000.0 : count;
        }
    }

    /** Cached per-EntryKey display metadata so periodic network sync rebuilds skip hover-name/tag/gear recomputation. */
    private record ItemMeta(String lowerName, String namespace, boolean gear) {
    }

    static final int META_CACHE_LIMIT = 32768;
    static final int TOOLTIP_BUDGET_PER_FRAME = 256;

    private static SortMode sortMode = SortMode.NAME;
    private static boolean reverse = false;
    private static ViewMode viewMode = ViewMode.ALL;
    private static boolean craftableOnly = false;
    private static String lastSearch = "";

    private final Function<ItemStack, ItemMeta> metaResolver;
    private final BiFunction<Object, ItemStack, String> tooltipResolver;

    private int builtVersion = -1;
    private boolean dirty = true;
    private final List<Row> rows = new ArrayList<>();
    private final Map<TerminalMenu.EntryKey, Integer> rowIndexByKey = new HashMap<>();
    private final Map<TerminalMenu.EntryKey, ItemMeta> metaCache = newLruCache(META_CACHE_LIMIT);
    private final Map<TerminalMenu.EntryKey, String> tooltipCache = newLruCache(META_CACHE_LIMIT);

    private int fullRebuildCount;
    private int inPlaceUpdateCount;
    private int lastFrameTooltipsComputed;

    TerminalCatalog() {
        this(TerminalCatalog::defaultMeta, TerminalCatalog::defaultTooltipText);
    }

    /** Constructor for headless testing without requiring a live client GUI/Screen instance. */
    public TerminalCatalog(Function<ItemStack, String> lowerNameFn,
                           Function<ItemStack, String> namespaceFn,
                           Function<ItemStack, Boolean> gearFn,
                           Function<ItemStack, String> tooltipFn) {
        this(s -> new ItemMeta(lowerNameFn.apply(s), namespaceFn.apply(s), gearFn.apply(s)),
                (mc, s) -> tooltipFn.apply(s));
    }

    private TerminalCatalog(Function<ItemStack, ItemMeta> metaResolver,
                            BiFunction<Object, ItemStack, String> tooltipResolver) {
        this.metaResolver = metaResolver;
        this.tooltipResolver = tooltipResolver;
    }

    static <K, V> Map<K, V> newLruCache(int maxEntries) {
        return new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > maxEntries;
            }
        };
    }

    private static ItemMeta defaultMeta(ItemStack stack) {
        return new ItemMeta(
                stack.getHoverName().getString().toLowerCase(Locale.ROOT),
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace(),
                Gear.is(stack));
    }

    private static String defaultTooltipText(Object mc, ItemStack stack) {
        return ClientTooltip.resolve(mc, stack);
    }

    /** Isolated client-only bridge so headless/dedicated-server tests never class-load Minecraft/Screen. */
    private static final class ClientTooltip {
        static String resolve(Object mc, ItemStack stack) {
            StringBuilder sb = new StringBuilder();
            for (Component line : net.minecraft.client.gui.screens.Screen.getTooltipFromItem(
                    (net.minecraft.client.Minecraft) mc, stack)) {
                sb.append(line.getString().toLowerCase(Locale.ROOT)).append('\n');
            }
            return sb.toString();
        }
    }

    private static String formatCount(long n) {
        if (n < 1000) {
            return Long.toString(n);
        }
        if (n < 1_000_000) {
            return trim(n / 1000.0) + "k";
        }
        if (n < 1_000_000_000L) {
            return trim(n / 1_000_000.0) + "M";
        }
        return trim(n / 1_000_000_000.0) + "G";
    }

    private static String formatBuckets(long mb) {
        if (mb <= 0) {
            return "0";
        }
        if (mb < 50) {
            return "<0.1";
        }
        return mb < 1_000_000 ? trim(mb / 1000.0) : formatCount(mb / 1000);
    }

    private static String trim(double v) {
        if (v >= 100) {
            return Long.toString(Math.round(v));
        }
        String s = String.format(Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    // ------------------------------------------------------------------ shared preferences & config

    public static SortMode sortMode() {
        return sortMode;
    }

    public static void setSortMode(SortMode mode) {
        sortMode = mode;
    }

    static void cycleSort() {
        sortMode = sortMode.next();
    }

    static boolean reverse() {
        return reverse;
    }

    static void toggleReverse() {
        reverse = !reverse;
    }

    public static ViewMode viewMode() {
        return viewMode;
    }

    public static void setViewMode(ViewMode mode) {
        viewMode = mode;
    }

    static void cycleView() {
        viewMode = viewMode.next();
    }

    static boolean craftableOnly() {
        return craftableOnly;
    }

    static void toggleCraftableOnly() {
        craftableOnly = !craftableOnly;
    }

    static String lastSearch() {
        return lastSearch;
    }

    static void setLastSearch(String s) {
        lastSearch = s;
    }

    static GolemClientConfig.JeiSync jeiSync() {
        try {
            return GolemClientConfig.JEI_SYNC.get();
        } catch (IllegalStateException notLoaded) {
            return GolemClientConfig.JeiSync.TWO_WAY;
        }
    }

    static GolemClientConfig.TerminalSize sizeMode() {
        try {
            return GolemClientConfig.TERMINAL_SIZE.get();
        } catch (IllegalStateException notLoaded) {
            return GolemClientConfig.TerminalSize.NORMAL;
        }
    }

    static void setJeiSync(GolemClientConfig.JeiSync mode) {
        try {
            GolemClientConfig.JEI_SYNC.set(mode);
            GolemClientConfig.JEI_SYNC.save();
        } catch (IllegalStateException ignored) {
        }
    }

    static void setSizeMode(GolemClientConfig.TerminalSize mode) {
        try {
            GolemClientConfig.TERMINAL_SIZE.set(mode);
            GolemClientConfig.TERMINAL_SIZE.save();
        } catch (IllegalStateException ignored) {
        }
    }

    // ------------------------------------------------------------------ catalog state

    public void markDirty() {
        dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearCaches() {
        metaCache.clear();
        tooltipCache.clear();
    }

    public int metaCacheSize() {
        return metaCache.size();
    }

    public int tooltipCacheSize() {
        return tooltipCache.size();
    }

    public int fullRebuildCount() {
        return fullRebuildCount;
    }

    public int inPlaceUpdateCount() {
        return inPlaceUpdateCount;
    }

    public int lastFrameTooltipsComputed() {
        return lastFrameTooltipsComputed;
    }

    public int size() {
        return rows.size();
    }

    Row get(int idx) {
        return rows.get(idx);
    }

    /** Rebuilds or updates the filtered and sorted list whenever network data or query/filter state changed. Returns true if updated. */
    public boolean ensureBuilt(TerminalMenu menu, String rawQuery, @Nullable Object mc) {
        if (!dirty && builtVersion == menu.clientVersion) {
            return false;
        }
        if (!dirty && builtVersion + 1 == menu.clientVersion
                && menu.isLastUpdateCountOnly()
                && (sortMode == SortMode.NAME || sortMode == SortMode.MOD)
                && viewMode != ViewMode.FLUIDS) {
            applyCountOnlyDeltas(menu);
            return true;
        }
        rebuild(menu, rawQuery, mc);
        return true;
    }

    private void applyCountOnlyDeltas(TerminalMenu menu) {
        builtVersion = menu.clientVersion;
        inPlaceUpdateCount++;
        lastFrameTooltipsComputed = 0;
        String craftShort = null;
        List<TerminalMenu.EntryKey> keys = menu.lastDeltaKeys();
        List<TerminalListPayload.Entry> entries = menu.lastDeltaEntries();
        for (int i = 0, n = keys.size(); i < n; i++) {
            Integer rowIdx = rowIndexByKey.get(keys.get(i));
            if (rowIdx == null) {
                continue;
            }
            TerminalListPayload.Entry e = entries.get(i);
            Row old = rows.get(rowIdx);
            if (old.count() == e.count()) {
                continue;
            }
            String countText;
            if (e.count() > 0) {
                countText = formatCount(e.count());
            } else {
                if (craftShort == null) {
                    craftShort = Component.translatable("gui.golem_logix.craft_short").getString();
                }
                countText = craftShort;
            }
            rows.set(rowIdx, new Row(e.key(), e.count(), e.craftable(), FluidStack.EMPTY,
                    old.name(), old.namespace(), countText, old.gear()));
        }
    }

    int indexOfName(TerminalMenu menu, String rawQuery, Object mc, String part) {
        ensureBuilt(menu, rawQuery, mc);
        String q = part.toLowerCase(Locale.ROOT);
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).name().contains(q)) {
                return i;
            }
        }
        return -1;
    }

    private ItemMeta metaOf(TerminalMenu.EntryKey key, ItemStack stack) {
        return metaCache.computeIfAbsent(key, k -> metaResolver.apply(stack));
    }

    private void rebuild(TerminalMenu menu, String rawQuery, @Nullable Object mc) {
        dirty = false;
        builtVersion = menu.clientVersion;
        fullRebuildCount++;
        lastFrameTooltipsComputed = 0;
        rows.clear();
        rowIndexByKey.clear();

        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        String craftShort = Component.translatable("gui.golem_logix.craft_short").getString();
        TerminalInfoPayload info = menu.clientInfo;
        boolean showItems = viewMode != ViewMode.FLUIDS;
        boolean showFluids = viewMode != ViewMode.ITEMS && info != null;
        boolean tooltipQuery = query.startsWith("#");
        String tooltipNeedle = tooltipQuery ? query.substring(1) : "";
        int tooltipBudget = TOOLTIP_BUDGET_PER_FRAME;

        // craftable fluids come as fluid ghost keys among the items: they go with the fluids
        List<ItemStack> craftFluids = showFluids ? new ArrayList<>() : null;
        List<TerminalMenu.EntryKey> matchedItemKeys = null;
        List<TerminalListPayload.Entry> entries = menu.clientEntries;
        for (int i = 0, n = entries.size(); i < n; i++) {
            TerminalListPayload.Entry e = entries.get(i);
            ItemStack keyStack = e.key();
            if (FluidGhostItem.is(keyStack)) {
                if (craftFluids != null && e.craftable()) {
                    craftFluids.add(keyStack);
                }
                continue;
            }
            if (!showItems || (craftableOnly && !e.craftable())) {
                continue;
            }
            TerminalMenu.EntryKey key = menu.clientEntryKey(i);
            ItemMeta meta = metaOf(key, keyStack);
            boolean matched;
            if (tooltipQuery) {
                String tt = tooltipCache.get(key);
                if (tt == null) {
                    if (tooltipBudget > 0) {
                        tt = tooltipResolver.apply(mc, keyStack);
                        tooltipCache.put(key, tt);
                        tooltipBudget--;
                        lastFrameTooltipsComputed++;
                    } else {
                        dirty = true;
                        continue;
                    }
                }
                matched = tt.contains(tooltipNeedle);
            } else {
                matched = matchesItemNonTooltip(meta, query);
            }
            if (matched) {
                String countText = e.count() > 0 ? formatCount(e.count()) : craftShort;
                rows.add(new Row(keyStack, e.count(), e.craftable(), FluidStack.EMPTY,
                        meta.lowerName(), meta.namespace(), countText, meta.gear()));
                if (matchedItemKeys == null) {
                    matchedItemKeys = new ArrayList<>(Math.min(entries.size(), 256));
                }
                matchedItemKeys.add(key);
            }
        }
        if (showFluids) {
            appendFluids(info.fluids(), craftFluids, query, craftShort);
        }

        Comparator<Row> byName = Comparator.comparing(Row::name);
        Comparator<Row> cmp = switch (sortMode) {
            case NAME -> byName;
            case COUNT -> Comparator.comparingDouble(Row::units).reversed().thenComparing(byName);
            case MOD -> Comparator.comparing(Row::namespace).thenComparing(byName);
        };
        Comparator<Row> finalCmp = reverse ? cmp.reversed() : cmp;

        // Sort rows and record post-sort EntryKey -> row index for O(delta) in-place count updates
        if (matchedItemKeys != null && (sortMode == SortMode.NAME || sortMode == SortMode.MOD)) {
            int count = rows.size();
            Map<Row, TerminalMenu.EntryKey> keyOfRow = new java.util.IdentityHashMap<>(matchedItemKeys.size());
            for (int i = 0; i < matchedItemKeys.size(); i++) {
                keyOfRow.put(rows.get(i), matchedItemKeys.get(i));
            }
            rows.sort(finalCmp);
            for (int i = 0; i < count; i++) {
                TerminalMenu.EntryKey k = keyOfRow.get(rows.get(i));
                if (k != null) {
                    rowIndexByKey.put(k, i);
                }
            }
        } else {
            rows.sort(finalCmp);
        }
    }

    private void appendFluids(List<FluidStack> storedFluids, List<ItemStack> craftFluids, String query, String craftShort) {
        for (FluidStack f : storedFluids) {
            if (f.isEmpty()) {
                continue;
            }
            ItemStack ghost = ItemStack.EMPTY;
            for (int i = 0; i < craftFluids.size(); i++) {
                if (FluidStack.isSameFluidSameComponents(FluidGhostItem.fluid(craftFluids.get(i)), f)) {
                    ghost = craftFluids.remove(i);
                    break;
                }
            }
            if (craftableOnly && ghost.isEmpty()) {
                continue;
            }
            String name = f.getHoverName().getString().toLowerCase(Locale.ROOT);
            String ns = BuiltInRegistries.FLUID.getKey(f.getFluid()).getNamespace();
            if (matchesFluid(name, ns, query)) {
                String countText = viewMode == ViewMode.FLUIDS
                        ? formatCount(f.getAmount()) : formatBuckets(f.getAmount());
                rows.add(new Row(ghost, f.getAmount(), !ghost.isEmpty(), f, name, ns, countText, false));
            }
        }
        // none of it in the network, but a pattern makes it: a row to order it from
        for (ItemStack ghost : craftFluids) {
            FluidStack f = FluidGhostItem.fluid(ghost);
            if (f.isEmpty()) {
                continue;
            }
            String name = f.getHoverName().getString().toLowerCase(Locale.ROOT);
            String ns = BuiltInRegistries.FLUID.getKey(f.getFluid()).getNamespace();
            if (matchesFluid(name, ns, query)) {
                rows.add(new Row(ghost, 0, true, f.copyWithAmount(1), name, ns, craftShort, false));
            }
        }
    }

    private static boolean matchesFluid(String name, String namespace, String query) {
        if (query.isEmpty()) {
            return true;
        }
        if (query.startsWith("@")) {
            return namespace.contains(query.substring(1));
        }
        if (query.startsWith("#")) {
            return false;
        }
        return name.contains(query);
    }

    private static boolean matchesItemNonTooltip(ItemMeta meta, String query) {
        if (query.isEmpty()) {
            return true;
        }
        if (query.startsWith("@")) {
            return meta.namespace().contains(query.substring(1));
        }
        return meta.lowerName().contains(query);
    }
}
