package com.golemlogix.system;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Blueprint Arbiter: enumerates and resolves conflicting Crafting, Smithing, and Cooking (Furnace / Blast Furnace /
 * Smoker / Campfire) recipes sharing identical inputs across terminals, the Card Perforator, Fuzzy substitutions, and CPUs.
 */
public final class RecipeConflicts {
    public record Match<R extends Recipe<?>>(RecipeHolder<R> holder, ItemStack output) {
    }

    private record SlotCell(ItemKey item, int count) {
    }

    private record QueryKey(RecipeType<?> type, int width, int height, List<Object> slots) {
    }

    private static final class ScopedCache {
        private Object snapshotIdentity;
        private int snapshotSize = -1;
        private final Map<QueryKey, List<Match<?>>> entries = new LinkedHashMap<>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<QueryKey, List<Match<?>>> eldest) {
                return size() > MAX_CACHE_ENTRIES;
            }
        };
        private final Map<RecipeType<?>, List<RecipeHolder<?>>> dynamicByType = new HashMap<>();

        private void ensureSnapshot(Object currentIdentity, int currentSize) {
            if (snapshotIdentity != currentIdentity || snapshotSize != currentSize) {
                entries.clear();
                dynamicByType.clear();
                snapshotIdentity = currentIdentity;
                snapshotSize = currentSize;
            }
        }

        synchronized List<Match<?>> get(Object currentIdentity, int currentSize, QueryKey key) {
            ensureSnapshot(currentIdentity, currentSize);
            return entries.get(key);
        }

        synchronized void put(Object currentIdentity, int currentSize, QueryKey key, List<Match<?>> value) {
            ensureSnapshot(currentIdentity, currentSize);
            entries.put(key, value);
        }

        synchronized void remove(QueryKey key) {
            entries.remove(key);
        }

        @SuppressWarnings("unchecked")
        synchronized <I extends RecipeInput, T extends Recipe<I>> List<RecipeHolder<T>> dynamicHolders(
                Object currentIdentity, int currentSize, Collection<RecipeHolder<?>> allView, RecipeType<T> type) {
            ensureSnapshot(currentIdentity, currentSize);
            List<RecipeHolder<?>> list = dynamicByType.get(type);
            if (list == null) {
                List<RecipeHolder<?>> found = new ArrayList<>();
                for (RecipeHolder<?> h : allView) {
                    if (h.value().getType() == type && !isPureDataRecipe(h.value())) {
                        found.add(h);
                    }
                }
                list = found.isEmpty() ? List.of() : List.copyOf(found);
                dynamicByType.put(type, list);
            }
            return (List<RecipeHolder<T>>) (List<?>) list;
        }
    }

    private static final int MAX_CACHE_ENTRIES = 512;
    private static final String EMPTY_CELL = "-";
    private static final Map<Object, ScopedCache> MATCH_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final CopyOnWriteArrayList<List<RecipeHolder<?>>> TEST_EXTRA_SCOPES = new CopyOnWriteArrayList<>();

    private RecipeConflicts() {
    }

    /** Clears cached recipe conflict lookups (used when client or mods mutate RecipeManager in place). */
    public static void clearCache() {
        MATCH_CACHE.clear();
    }

    public static List<RecipeHolder<?>> addTestExtraRecipes(List<RecipeHolder<?>> extras) {
        List<RecipeHolder<?>> copy = extras == null || extras.isEmpty() ? List.of() : List.copyOf(extras);
        if (!copy.isEmpty()) {
            TEST_EXTRA_SCOPES.add(copy);
        }
        return copy;
    }

    public static void removeTestExtraRecipes(List<RecipeHolder<?>> token) {
        if (token != null && !token.isEmpty()) {
            TEST_EXTRA_SCOPES.remove(token);
        }
    }

    public static boolean hasTestExtraRecipes() {
        return !TEST_EXTRA_SCOPES.isEmpty();
    }

    public static boolean sameChoice(ItemStack a, ItemStack b) {
        return !a.isEmpty() && !b.isEmpty()
                && a.getCount() == b.getCount()
                && ItemStack.isSameItemSameComponents(a, b);
    }

    public static int indexOfChoice(List<ItemStack> options, ItemStack current) {
        if (current.isEmpty() || options.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < options.size(); i++) {
            if (sameChoice(options.get(i), current)) {
                return i;
            }
        }
        for (int i = 0; i < options.size(); i++) {
            if (ItemStack.isSameItemSameComponents(options.get(i), current)) {
                return i;
            }
        }
        return -1;
    }

    public static CraftingInput craftingInput(List<ItemStack> cells) {
        List<ItemStack> grid = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            ItemStack s = i < cells.size() ? cells.get(i) : ItemStack.EMPTY;
            grid.add(s.isEmpty() ? ItemStack.EMPTY : s);
        }
        return CraftingInput.of(3, 3, grid);
    }

    public static SmithingRecipeInput smithingInput(List<ItemStack> cells) {
        ItemStack template = !cells.isEmpty() ? cells.get(0) : ItemStack.EMPTY;
        ItemStack base = cells.size() > 1 ? cells.get(1) : ItemStack.EMPTY;
        ItemStack addition = cells.size() > 2 ? cells.get(2) : ItemStack.EMPTY;
        return new SmithingRecipeInput(template, base, addition);
    }

    public static List<Match<CraftingRecipe>> craftingMatches(@Nullable Level level, CraftingInput input) {
        return findAllMatches(level, RecipeType.CRAFTING, input);
    }

    public static List<ItemStack> craftingOptions(@Nullable Level level, CraftingInput input) {
        return outputsOf(craftingMatches(level, input));
    }

    public static List<ItemStack> craftingOptions(@Nullable Level level, List<ItemStack> cells) {
        return craftingOptions(level, craftingInput(cells));
    }

    public static Optional<Match<CraftingRecipe>> resolveCrafting(@Nullable Level level, CraftingInput input,
                                                                  @Nullable ItemStack preferredOutput) {
        return pickPreferred(craftingMatches(level, input), preferredOutput);
    }

    public static Optional<Match<CraftingRecipe>> resolveCraftingLive(@Nullable Level level, CraftingInput input,
                                                                      @Nullable ItemStack preferredOutput) {
        return pickPreferred(findAllMatches(level, RecipeType.CRAFTING, input, false), preferredOutput);
    }

    public static Optional<Match<CraftingRecipe>> resolveCraftingStrict(@Nullable Level level, CraftingInput input,
                                                                        @Nullable ItemStack targetOutput) {
        return pickStrict(craftingMatches(level, input), targetOutput);
    }

    public static List<Match<SmithingRecipe>> smithingMatches(@Nullable Level level, SmithingRecipeInput input) {
        return findAllMatches(level, RecipeType.SMITHING, input);
    }

    public static List<ItemStack> smithingOptions(@Nullable Level level, List<ItemStack> cells) {
        return outputsOf(smithingMatches(level, smithingInput(cells)));
    }

    public static Optional<Match<SmithingRecipe>> resolveSmithing(@Nullable Level level, SmithingRecipeInput input,
                                                                  @Nullable ItemStack preferredOutput) {
        return pickPreferred(smithingMatches(level, input), preferredOutput);
    }

    public static Optional<Match<SmithingRecipe>> resolveSmithingStrict(@Nullable Level level, SmithingRecipeInput input,
                                                                        @Nullable ItemStack targetOutput) {
        return pickStrict(smithingMatches(level, input), targetOutput);
    }

    /** Deduplicated 1-item outputs across Furnace, Blast Furnace, Smoker, and Campfire recipes for {@code singleInput}. */
    public static List<ItemStack> cookingOptions(@Nullable Level level, ItemStack singleInput) {
        if (level == null || singleInput.isEmpty()) {
            return List.of();
        }
        SingleRecipeInput in = new SingleRecipeInput(singleInput.copyWithCount(1));
        List<ItemStack> unique = new ArrayList<>();
        collectCooking(level, RecipeType.SMELTING, in, unique);
        collectCooking(level, RecipeType.BLASTING, in, unique);
        collectCooking(level, RecipeType.SMOKING, in, unique);
        collectCooking(level, RecipeType.CAMPFIRE_COOKING, in, unique);
        return List.copyOf(unique);
    }

    private static <T extends AbstractCookingRecipe> void collectCooking(Level level, RecipeType<T> type,
                                                                         SingleRecipeInput in, List<ItemStack> out) {
        for (Match<T> m : findAllMatches(level, type, in)) {
            if (!containsChoice(out, m.output())) {
                out.add(m.output().copy());
            }
        }
    }

    private static QueryKey buildQueryKey(RecipeType<?> type, RecipeInput input) {
        int w = input instanceof CraftingInput ci ? ci.width() : input.size();
        int h = input instanceof CraftingInput ci ? ci.height() : 1;
        int n = input.size();
        List<Object> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ItemStack s = input.getItem(i);
            slots.add(s.isEmpty() ? EMPTY_CELL : new SlotCell(ItemKey.of(s), s.getCount()));
        }
        return new QueryKey(type, w, h, slots);
    }

    public static boolean isPureDataRecipe(Recipe<?> r) {
        Class<?> c = r.getClass();
        if (c == ShapedRecipe.class || c == ShapelessRecipe.class || c == StonecutterRecipe.class
                || c == SmeltingRecipe.class || c == BlastingRecipe.class
                || c == SmokingRecipe.class || c == CampfireCookingRecipe.class) {
            return !hasCustomIngredients(r.getIngredients());
        }
        if (c == SmithingTransformRecipe.class) {
            SmithingTransformRecipe tr = (SmithingTransformRecipe) r;
            return !tr.template.isCustom() && !tr.base.isCustom() && !tr.addition.isCustom();
        }
        if (c == SmithingTrimRecipe.class) {
            SmithingTrimRecipe trim = (SmithingTrimRecipe) r;
            return !trim.template.isCustom() && !trim.base.isCustom() && !trim.addition.isCustom();
        }
        return false;
    }

    private static boolean hasCustomIngredients(List<Ingredient> ings) {
        for (Ingredient ing : ings) {
            if (!ing.isEmpty() && ing.isCustom()) {
                return true;
            }
        }
        return false;
    }

    private static ScopedCache cacheFor(Object recipeScope) {
        return MATCH_CACHE.computeIfAbsent(recipeScope, k -> new ScopedCache());
    }

    private static <I extends RecipeInput, T extends Recipe<I>> List<Match<T>> findAllMatches(@Nullable Level level,
                                                                                              RecipeType<T> type,
                                                                                              I input) {
        return findAllMatches(level, type, input, true);
    }

    @SuppressWarnings("unchecked")
    private static <I extends RecipeInput, T extends Recipe<I>> List<Match<T>> findAllMatches(@Nullable Level level,
                                                                                              RecipeType<T> type,
                                                                                              I input,
                                                                                              boolean allowCache) {
        if (level == null || input.isEmpty()) {
            return List.of();
        }
        var rm = level.getRecipeManager();
        boolean useCache = allowCache && TEST_EXTRA_SCOPES.isEmpty();
        ScopedCache scopedCache = null;
        Object snapshotIdentity = null;
        int snapshotSize = 0;
        QueryKey cacheKey = null;
        if (useCache) {
            var allView = rm.getRecipes();
            snapshotIdentity = allView;
            snapshotSize = allView.size();
            scopedCache = cacheFor(rm);
            cacheKey = buildQueryKey(type, input);
            List<Match<?>> hit = scopedCache.get(snapshotIdentity, snapshotSize, cacheKey);
            if (hit != null) {
                List<Match<T>> typedHit = (List<Match<T>>) (List<?>) hit;
                List<RecipeHolder<T>> dyn = scopedCache.dynamicHolders(snapshotIdentity, snapshotSize, allView, type);
                if (isCacheHitValid(level, input, typedHit, dyn)) {
                    return typedHit;
                }
                scopedCache.remove(cacheKey);
            }
        }

        List<RecipeHolder<T>> all = new ArrayList<>(rm.getRecipesFor(type, input, level));
        if (!TEST_EXTRA_SCOPES.isEmpty()) {
            for (List<RecipeHolder<?>> scope : TEST_EXTRA_SCOPES) {
                for (RecipeHolder<?> raw : scope) {
                    if (raw.value().getType() == type) {
                        RecipeHolder<T> cast = (RecipeHolder<T>) raw;
                        if (cast.value().matches(input, level)) {
                            all.add(cast);
                        }
                    }
                }
            }
        }

        List<RecipeHolder<T>> ordered;
        if (all.size() <= 1 && useCache) {
            ordered = all;
        } else {
            ordered = new ArrayList<>(all.size() + 1);
            level.getRecipeManager().getRecipeFor(type, input, level).ifPresent(ordered::add);
            all.sort(Comparator.comparing(RecipeHolder::id));
            for (RecipeHolder<T> h : all) {
                if (!containsHolder(ordered, h)) {
                    ordered.add(h);
                }
            }
        }

        List<Match<T>> matches = new ArrayList<>(ordered.size());
        for (RecipeHolder<T> holder : ordered) {
            ItemStack assembled;
            try {
                assembled = holder.value().assemble(input, level.registryAccess());
            } catch (RuntimeException ignored) {
                continue;
            }
            if (assembled != null && !assembled.isEmpty() && assembled.isItemEnabled(level.enabledFeatures())
                    && !containsMatchOutput(matches, assembled)) {
                matches.add(new Match<>(holder, assembled.copy()));
            }
        }
        List<Match<T>> immutable = List.copyOf(matches);
        if (useCache && scopedCache != null) {
            scopedCache.put(snapshotIdentity, snapshotSize, cacheKey, (List<Match<?>>) (List<?>) immutable);
        }
        return immutable;
    }

    private static <I extends RecipeInput, T extends Recipe<I>> boolean isCacheHitValid(Level level, I input,
                                                                                        List<Match<T>> cached,
                                                                                        List<RecipeHolder<T>> dynamicHolders) {
        for (Match<T> m : cached) {
            T recipe = m.holder().value();
            if (!recipe.matches(input, level)) {
                return false;
            }
            ItemStack assembled;
            try {
                assembled = recipe.assemble(input, level.registryAccess());
            } catch (RuntimeException ex) {
                return false;
            }
            if (assembled == null || !assembled.isItemEnabled(level.enabledFeatures())
                    || !sameChoice(assembled, m.output())) {
                return false;
            }
        }
        for (RecipeHolder<T> h : dynamicHolders) {
            if (containsMatchHolder(cached, h)) {
                continue;
            }
            T recipe = h.value();
            if (!recipe.matches(input, level)) {
                continue;
            }
            ItemStack assembled;
            try {
                assembled = recipe.assemble(input, level.registryAccess());
            } catch (RuntimeException ex) {
                continue;
            }
            if (assembled != null && !assembled.isEmpty() && assembled.isItemEnabled(level.enabledFeatures())
                    && !containsMatchOutput(cached, assembled)) {
                return false;
            }
        }
        return true;
    }

    private static <R extends Recipe<?>> boolean containsMatchHolder(List<Match<R>> list, RecipeHolder<R> candidate) {
        for (Match<R> m : list) {
            if (m.holder().id().equals(candidate.id())) {
                return true;
            }
        }
        return false;
    }

    private static <R extends Recipe<?>> Optional<Match<R>> pickStrict(List<Match<R>> matches,
                                                                       @Nullable ItemStack target) {
        if (matches.isEmpty() || target == null || target.isEmpty()) {
            return Optional.empty();
        }
        for (Match<R> m : matches) {
            if (sameChoice(m.output(), target)) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    private static <R extends Recipe<?>> Optional<Match<R>> pickPreferred(List<Match<R>> matches,
                                                                          @Nullable ItemStack preferred) {
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        if (preferred == null || preferred.isEmpty()) {
            return Optional.of(matches.get(0));
        }
        for (Match<R> m : matches) {
            if (sameChoice(m.output(), preferred)) {
                return Optional.of(m);
            }
        }
        for (Match<R> m : matches) {
            if (ItemStack.isSameItemSameComponents(m.output(), preferred)) {
                return Optional.of(m);
            }
        }
        for (Match<R> m : matches) {
            if (ItemStack.isSameItem(m.output(), preferred)) {
                return Optional.of(m);
            }
        }
        return Optional.of(matches.get(0));
    }

    private static <R extends Recipe<?>> List<ItemStack> outputsOf(List<Match<R>> matches) {
        if (matches.isEmpty()) {
            return List.of();
        }
        List<ItemStack> out = new ArrayList<>(matches.size());
        for (Match<R> m : matches) {
            out.add(m.output().copy());
        }
        return out;
    }

    private static <T extends Recipe<?>> boolean containsHolder(List<RecipeHolder<T>> list, RecipeHolder<T> candidate) {
        for (RecipeHolder<T> existing : list) {
            if (existing.id().equals(candidate.id())) {
                return true;
            }
        }
        return false;
    }

    private static <R extends Recipe<?>> boolean containsMatchOutput(List<Match<R>> list, ItemStack candidate) {
        for (Match<R> m : list) {
            if (sameChoice(m.output(), candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsChoice(List<ItemStack> list, ItemStack candidate) {
        for (ItemStack s : list) {
            if (sameChoice(s, candidate)) {
                return true;
            }
        }
        return false;
    }
}
