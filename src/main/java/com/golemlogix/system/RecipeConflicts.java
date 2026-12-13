package com.golemlogix.system;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Blueprint Arbiter: enumerates and resolves conflicting Crafting, Smithing, and Cooking (Furnace / Blast Furnace /
 * Smoker / Campfire) recipes sharing identical inputs across terminals, the Card Perforator, Fuzzy substitutions, and CPUs.
 */
public final class RecipeConflicts {
    public record Match<R extends Recipe<?>>(RecipeHolder<R> holder, ItemStack output) {
    }

    private static final CopyOnWriteArrayList<List<RecipeHolder<?>>> TEST_EXTRA_SCOPES = new CopyOnWriteArrayList<>();

    private RecipeConflicts() {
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

    public static Optional<Match<CraftingRecipe>> resolveCraftingStrict(@Nullable Level level, CraftingInput input,
                                                                        @Nullable ItemStack targetOutput) {
        return pickPreferred(craftingMatches(level, input), targetOutput);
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
        return pickPreferred(smithingMatches(level, input), targetOutput);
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
                out.add(m.output());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <I extends RecipeInput, T extends Recipe<I>> List<Match<T>> findAllMatches(@Nullable Level level,
                                                                                              RecipeType<T> type,
                                                                                              I input) {
        if (level == null || input.isEmpty()) {
            return List.of();
        }
        List<RecipeHolder<T>> ordered = new ArrayList<>();
        level.getRecipeManager().getRecipeFor(type, input, level).ifPresent(ordered::add);

        List<RecipeHolder<T>> all = new ArrayList<>(level.getRecipeManager().getRecipesFor(type, input, level));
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
        all.sort(Comparator.comparing(RecipeHolder::id));
        for (RecipeHolder<T> h : all) {
            if (!containsHolder(ordered, h)) {
                ordered.add(h);
            }
        }

        List<Match<T>> matches = new ArrayList<>(ordered.size());
        for (RecipeHolder<T> holder : ordered) {
            ItemStack assembled = holder.value().assemble(input, level.registryAccess());
            if (!assembled.isEmpty() && assembled.isItemEnabled(level.enabledFeatures())
                    && !containsMatchOutput(matches, assembled)) {
                matches.add(new Match<>(holder, assembled));
            }
        }
        return matches;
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
