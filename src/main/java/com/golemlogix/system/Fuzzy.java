package com.golemlogix.system;

import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.items.FluidGhostItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderSet;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Fuzzy mode (RS's fuzzy mode, AE2's Fuzzy Card and pattern substitutions), one rule for the whole mod:
 * <ul>
 * <li>a fuzzy ghost without a tag takes the same item with any components (damage, enchantments, a name);</li>
 * <li>with a tag chosen on it ({@link ModDataComponents#FUZZY_TAG}) it takes any item of the tag: stained glass for glass with
 * {@code #c:glass_blocks};</li>
 * <li>a fuzzy crafting table pattern takes in every cell what its recipe itself accepts there (any planks where the recipe says
 * planks), so the recipe always still works;</li>
 * <li>fluids always match exactly.</li>
 * </ul>
 * Fuzzy ghosts are filters of buses and the interface with a Fuzzy Card, and processing inputs in the encoder's fuzzy mode.
 */
public final class Fuzzy {
    /** Per-input fuzziness of a pattern: exact, the same item with any components, a tag ("#ns:path"), the recipe's own choice. */
    public static final String EXACT = "", ANY_COMPONENTS = "~", RECIPE = "@";

    private Fuzzy() {
    }

    @Nullable
    public static TagKey<Item> tag(ItemStack ghost) {
        return ghost.get(ModDataComponents.FUZZY_TAG.get());
    }

    /** The ghost without its filter-only metadata (fuzzy tag, keep amount, container item-mode flag): the real item it stands for. */
    public static ItemStack plain(ItemStack ghost) {
        if (!ghost.has(ModDataComponents.FUZZY_TAG.get())
                && !ghost.has(ModDataComponents.KEEP_AMOUNT.get())
                && !ghost.has(ModDataComponents.FILTER_ITEM_MODE.get())) {
            return ghost;
        }
        ItemStack copy = ghost.copy();
        copy.remove(ModDataComponents.FUZZY_TAG.get());
        copy.remove(ModDataComponents.KEEP_AMOUNT.get());
        copy.remove(ModDataComponents.FILTER_ITEM_MODE.get());
        return copy;
    }

    public static ItemStack withTag(ItemStack ghost, @Nullable TagKey<Item> tag) {
        ItemStack copy = ghost.copy();
        if (tag == null) {
            copy.remove(ModDataComponents.FUZZY_TAG.get());
        } else {
            copy.set(ModDataComponents.FUZZY_TAG.get(), tag);
        }
        return copy;
    }

    /** Whether stack can stand for ghost: exactly, or fuzzily (the same item with any components, or any item of the tag). */
    public static boolean matches(ItemStack ghost, ItemStack stack, boolean fuzzy) {
        if (ghost.isEmpty() || stack.isEmpty()) {
            return false;
        }
        if (!fuzzy || FluidGhostItem.is(ghost) || FluidGhostItem.is(stack)) {
            return ItemStack.isSameItemSameComponents(plain(ghost), stack);
        }
        TagKey<Item> t = tag(ghost);
        return t != null ? stack.is(t) : stack.is(ghost.getItem());
    }

    /** The tags of the ghost's item in the order a click goes through them: the common "c:" tags first, then Minecraft's, then others. */
    public static List<TagKey<Item>> tagsOf(ItemStack ghost) {
        if (ghost.isEmpty() || FluidGhostItem.is(ghost)) {
            return List.of();
        }
        return ghost.getItem().builtInRegistryHolder().tags()
                .sorted(Comparator.<TagKey<Item>>comparingInt(t -> t.location().getNamespace().equals("c") ? 0
                                : t.location().getNamespace().equals("minecraft") ? 1 : 2)
                        .thenComparing(t -> t.location().toString()))
                .toList();
    }

    /** The next choice on a click: no tag (any components) -> the first tag -> ... -> the last one -> no tag again. */
    public static ItemStack cycle(ItemStack ghost) {
        List<TagKey<Item>> tags = tagsOf(ghost);
        if (tags.isEmpty()) {
            return withTag(ghost, null);
        }
        TagKey<Item> cur = tag(ghost);
        int i = cur == null ? -1 : tags.indexOf(cur);
        return withTag(ghost, i + 1 < tags.size() ? tags.get(i + 1) : null);
    }

    public static int tagSize(TagKey<Item> tag) {
        return BuiltInRegistries.ITEM.getTag(tag).map(HolderSet.Named::size).orElse(0);
    }

    /** The network item types that can stand for the ghost, the exact one first. */
    public static List<ItemKey> candidates(ItemStack ghost, Collection<ItemKey> keys, boolean fuzzy) {
        ItemKey exact = ItemKey.of(plain(ghost));
        List<ItemKey> out = new ArrayList<>();
        if (keys.contains(exact)) {
            out.add(exact);
        }
        if (fuzzy) {
            for (ItemKey k : keys) {
                if (!k.equals(exact) && !Ingredients.isFluid(k) && matches(ghost, k.stack(), true)) {
                    out.add(k);
                }
            }
        }
        return out;
    }

    /** Tooltip line for a fuzzy ghost. */
    public static Component describe(ItemStack ghost) {
        TagKey<Item> t = tag(ghost);
        Component what = t == null ? Component.translatable("tooltip.golem_logix.fuzzy.any_components")
                : Component.translatable("tooltip.golem_logix.fuzzy.tag", "#" + t.location(), tagSize(t));
        return Component.translatable("tooltip.golem_logix.fuzzy", what).withStyle(ChatFormatting.AQUA);
    }

    // ---------------------------------------------------------------- patterns

    /** The fuzziness string of a processing input ghost: its tag, or "the same item with any components" (fluids: exact). */
    public static String specOf(ItemStack ghost) {
        if (ghost.isEmpty() || FluidGhostItem.is(ghost)) {
            return EXACT;
        }
        TagKey<Item> t = tag(ghost);
        return t == null ? ANY_COMPONENTS : "#" + t.location();
    }

    /** The tag of a "#ns:path" fuzziness string, or null. */
    @Nullable
    public static TagKey<Item> tagOfSpec(String spec) {
        if (!spec.startsWith("#")) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(spec.substring(1));
        return id == null ? null : TagKey.create(Registries.ITEM, id);
    }

    /** Structured fuzzy matcher for O(variants) / O(|tag|) / O(|ingredient|) indexed lookups in planner and buses. */
    public sealed interface Matcher extends Predicate<ItemStack> permits ItemMatcher, TagMatcher, RecipeMatcher {
    }

    public record ItemMatcher(Item item) implements Matcher {
        @Override
        public boolean test(ItemStack s) {
            return s.is(item);
        }
    }

    public record TagMatcher(TagKey<Item> tag) implements Matcher {
        @Override
        public boolean test(ItemStack s) {
            return s.is(tag);
        }
    }

    public record RecipeMatcher(Ingredient ingredient) implements Matcher {
        @Override
        public boolean test(ItemStack s) {
            return ingredient.test(s);
        }
    }

    /** What may stand for a pattern input: null = exactly the encoded item. */
    @Nullable
    public static Predicate<ItemStack> matcher(String spec, ItemStack encoded, @Nullable Ingredient recipeChoice) {
        if (spec.isEmpty() || encoded.isEmpty() || FluidGhostItem.is(encoded)) {
            return null;
        }
        if (spec.equals(RECIPE)) {
            return recipeChoice == null || recipeChoice.isEmpty() ? null : new RecipeMatcher(recipeChoice);
        }
        TagKey<Item> t = tagOfSpec(spec);
        return t != null ? new TagMatcher(t) : new ItemMatcher(encoded.getItem());
    }

    /** Per recipe manager (a reload makes a new one): grid (item keys, "-" for an empty cell) -> what each cell accepts. */
    private static final Map<RecipeManager, Map<List<Object>, List<Ingredient>>> SUBSTITUTES =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** Clears cached recipe substitutes (needed on client /reload where RecipeManager is updated in place). */
    public static void clearCache() {
        SUBSTITUTES.clear();
    }

    /** Per-cell recipe ingredients for any internal-CPU pattern (crafting, stonecutting, smithing). */
    public static List<Ingredient> recipeSubstitutes(Level level, PatternData pattern) {
        return switch (pattern.mode()) {
            case CRAFTING -> craftingSubstitutes(level, pattern.inputs(), pattern.primaryOutput());
            case STONECUTTING -> stonecutSubstitutes(level, pattern.inputs(), pattern.primaryOutput());
            case SMITHING -> smithingSubstitutes(level, pattern.inputs(), pattern.primaryOutput());
            case PROCESSING -> List.of();
        };
    }

    private static List<Ingredient> stonecutSubstitutes(Level level, List<ItemStack> inputs, ItemStack output) {
        if (inputs.isEmpty() || inputs.get(0).isEmpty() || output.isEmpty()) {
            return List.of(Ingredient.EMPTY);
        }
        SingleRecipeInput in = new SingleRecipeInput(inputs.get(0).copyWithCount(1));
        ItemKey wanted = ItemKey.of(output);
        for (RecipeHolder<StonecutterRecipe> holder : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, in, level)) {
            ItemStack out = holder.value().assemble(in, level.registryAccess());
            if (!out.isEmpty() && ItemKey.of(out).equals(wanted)) {
                NonNullList<Ingredient> ings = holder.value().getIngredients();
                return List.of(ings.isEmpty() ? Ingredient.EMPTY : ings.get(0));
            }
        }
        return List.of(Ingredient.EMPTY);
    }

    private static List<Ingredient> smithingSubstitutes(Level level, List<ItemStack> inputs,
                                                        @Nullable ItemStack targetOutput) {
        ItemStack t = !inputs.isEmpty() ? inputs.get(0) : ItemStack.EMPTY;
        ItemStack b = inputs.size() > 1 ? inputs.get(1) : ItemStack.EMPTY;
        ItemStack a = inputs.size() > 2 ? inputs.get(2) : ItemStack.EMPTY;
        SmithingRecipeInput in = new SmithingRecipeInput(t, b, a);
        Optional<RecipeConflicts.Match<SmithingRecipe>> found = targetOutput != null && !targetOutput.isEmpty()
                ? RecipeConflicts.resolveSmithingStrict(level, in, targetOutput)
                : RecipeConflicts.resolveSmithing(level, in, null);
        if (found.isEmpty()) {
            return List.of(Ingredient.EMPTY, Ingredient.EMPTY, Ingredient.EMPTY);
        }
        SmithingRecipe r = found.get().holder().value();
        Ingredient ti = Ingredient.EMPTY, bi = Ingredient.EMPTY, ai = Ingredient.EMPTY;
        if (r instanceof SmithingTransformRecipe tr) {
            ti = tr.template;
            bi = tr.base;
            ai = tr.addition;
        } else if (r instanceof SmithingTrimRecipe trim) {
            ti = trim.template;
            bi = trim.base;
            ai = trim.addition;
        }
        return List.of(
                t.isEmpty() ? Ingredient.EMPTY : ti,
                b.isEmpty() ? Ingredient.EMPTY : bi,
                a.isEmpty() ? Ingredient.EMPTY : ai
        );
    }

    /**
     * For a crafting table grid (9 cells): in every cell, what the recipe accepts there (Ingredient.EMPTY where the cell is empty or
     * the recipe is of a special kind: then only the encoded item). Like AE2's substitutions: the recipe still works with them.
     */
    public static List<Ingredient> craftingSubstitutes(Level level, List<ItemStack> grid) {
        return craftingSubstitutes(level, grid, null);
    }

    public static List<Ingredient> craftingSubstitutes(Level level, List<ItemStack> grid,
                                                       @Nullable ItemStack targetOutput) {
        RecipeManager manager = level.getRecipeManager();
        Map<List<Object>, List<Ingredient>> cache = SUBSTITUTES.computeIfAbsent(manager, m -> Collections.synchronizedMap(new HashMap<>()));
        List<ItemStack> nine = new ArrayList<>();
        List<Object> key = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            ItemStack s = i < grid.size() ? grid.get(i) : ItemStack.EMPTY;
            nine.add(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1));
            key.add(s.isEmpty() ? "-" : ItemKey.of(s));
        }
        key.add(targetOutput == null || targetOutput.isEmpty() ? "*" : ItemKey.of(targetOutput));
        key.add(targetOutput == null || targetOutput.isEmpty() ? 0 : targetOutput.getCount());
        boolean bypassCache = RecipeConflicts.hasTestExtraRecipes();
        List<Ingredient> cached = cache.get(key);
        if (cached != null && !bypassCache) {
            return cached;
        }
        List<Ingredient> out = new ArrayList<>(Collections.nCopies(9, Ingredient.EMPTY));
        CraftingInput.Positioned pos = CraftingInput.ofPositioned(3, 3, nine);
        CraftingInput in = pos.input();
        Optional<RecipeConflicts.Match<CraftingRecipe>> found = targetOutput != null && !targetOutput.isEmpty()
                ? RecipeConflicts.resolveCraftingStrict(level, in, targetOutput)
                : RecipeConflicts.resolveCrafting(level, in, null);
        if (found.isPresent()) {
            CraftingRecipe recipe = found.get().holder().value();
            if (recipe instanceof ShapedRecipe shaped && in.width() == shaped.getWidth() && in.height() == shaped.getHeight()) {
                NonNullList<Ingredient> ings = shaped.getIngredients();
                int w = shaped.getWidth(), h = shaped.getHeight();
                boolean mirrored = !fits(ings, w, h, in, false);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int cell = (pos.top() + y) * 3 + pos.left() + x;
                        Ingredient ing = ings.get((mirrored ? w - 1 - x : x) + y * w);
                        if (!nine.get(cell).isEmpty() && !ing.isEmpty()) {
                            out.set(cell, ing);
                        }
                    }
                }
            } else if (recipe instanceof ShapelessRecipe) {
                List<Ingredient> pool = recipe.getIngredients();
                List<Integer> filled = new ArrayList<>(9);
                for (int cell = 0; cell < 9; cell++) {
                    if (!nine.get(cell).isEmpty()) {
                        filled.add(cell);
                    }
                }
                int[] match = new int[filled.size()];
                if (filled.size() == pool.size()
                        && matchShapeless(0, filled, nine, pool, new boolean[pool.size()], match)) {
                    for (int idx = 0; idx < filled.size(); idx++) {
                        out.set(filled.get(idx), pool.get(match[idx]));
                    }
                }
            }
        }
        List<Ingredient> result = List.copyOf(out);
        if (cache.size() >= 4096) {
            cache.clear();
        }
        cache.put(key, result);
        return result;
    }

    /** Exact bipartite matching between non-empty grid cells and shapeless recipe ingredients (at most 9 cells). */
    private static boolean matchShapeless(int i, List<Integer> filled, List<ItemStack> nine,
                                          List<Ingredient> pool, boolean[] used, int[] match) {
        if (i == filled.size()) {
            return true;
        }
        ItemStack stack = nine.get(filled.get(i));
        for (int k = 0; k < pool.size(); k++) {
            if (!used[k] && pool.get(k).test(stack)) {
                used[k] = true;
                match[i] = k;
                if (matchShapeless(i + 1, filled, nine, pool, used, match)) {
                    return true;
                }
                used[k] = false;
            }
        }
        return false;
    }

    private static boolean fits(NonNullList<Ingredient> ings, int w, int h, CraftingInput in, boolean mirrored) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Ingredient ing = ings.get((mirrored ? w - 1 - x : x) + y * w);
                if (!ing.test(in.getItem(x, y))) {
                    return false;
                }
            }
        }
        return true;
    }
}
