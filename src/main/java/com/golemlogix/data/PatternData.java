package com.golemlogix.data;

import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * An encoded recipe on a punch card.
 *
 * @param mode       execution mode ({@link Mode#CRAFTING}, {@link Mode#PROCESSING}, {@link Mode#STONECUTTING}, {@link Mode#SMITHING})
 * @param fuzzy      empty = every input exactly as encoded; otherwise one entry per input (see {@link Fuzzy}): "" exactly, "~" the
 *                   same item with any components, "#ns:path" any item of the tag, "@" whatever the recipe accepts there
 * @param inputFaces optional per-input machine face overrides for {@link Mode#PROCESSING} on a Diamond-Dusted Punch Card
 *                   ("" = default gateway side, or "down"/"up"/"north"/"south"/"west"/"east"); empty list when all slots use default
 */
public record PatternData(Mode mode, List<ItemStack> inputs, List<ItemStack> outputs, List<String> fuzzy, List<String> inputFaces) {
    public enum Mode {
        CRAFTING("crafting"),
        PROCESSING("processing"),
        STONECUTTING("stonecutting"),
        SMITHING("smithing");

        private static final Mode[] VALUES = values();
        private final String serializedName;

        Mode(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static Mode byOrdinal(int id) {
            return id >= 0 && id < VALUES.length ? VALUES[id] : CRAFTING;
        }

        public static Mode byName(String name) {
            for (Mode m : VALUES) {
                if (m.serializedName.equals(name)) {
                    return m;
                }
            }
            return CRAFTING;
        }
    }

    public static final int GRID = 9;

    public static final Codec<PatternData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("mode").forGetter(p -> Optional.of(p.mode().serializedName())),
            Codec.BOOL.optionalFieldOf("crafting").forGetter(p -> Optional.of(p.crafting())),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(PatternData::inputs),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("outputs").forGetter(PatternData::outputs),
            // patterns written before fuzzy mode have no such field: exact
            Codec.STRING.listOf().optionalFieldOf("fuzzy", List.of()).forGetter(PatternData::fuzzy),
            // optional per-input side overrides for Diamond-Dusted Punch Cards
            Codec.STRING.listOf().optionalFieldOf("input_faces", List.of()).forGetter(PatternData::inputFaces)
    ).apply(i, (modeName, craftingFlag, inputs, outputs, fuzzy, inputFaces) -> {
        Mode resolved = modeName.map(Mode::byName)
                .orElseGet(() -> craftingFlag.orElse(false) ? Mode.CRAFTING : Mode.PROCESSING);
        return new PatternData(resolved, inputs, outputs, fuzzy, inputFaces);
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(Mode::byOrdinal, Mode::ordinal), PatternData::mode,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, PatternData::inputs,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, PatternData::outputs,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PatternData::fuzzy,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), PatternData::inputFaces,
            PatternData::new);

    public PatternData {
        mode = mode == null ? Mode.CRAFTING : mode;
        inputs = copyList(inputs);
        outputs = copyList(outputs);
        if (!hasAnyFuzzy(fuzzy)) {
            fuzzy = List.of();
        } else {
            List<String> f = new ArrayList<>(inputs.size());
            int n = Math.min(fuzzy.size(), inputs.size());
            for (int i = 0; i < n; i++) {
                f.add(fuzzy.get(i));
            }
            while (f.size() < inputs.size()) {
                f.add(Fuzzy.EXACT);
            }
            fuzzy = List.copyOf(f);
        }
        inputFaces = normalizeInputFaces(mode, inputs, inputFaces);
    }

    /** A pattern with explicit mode and fuzziness, using default gateway side for all inputs. */
    public PatternData(Mode mode, List<ItemStack> inputs, List<ItemStack> outputs, List<String> fuzzy) {
        this(mode, inputs, outputs, fuzzy, List.of());
    }

    /** An exact pattern with an explicit mode. */
    public PatternData(Mode mode, List<ItemStack> inputs, List<ItemStack> outputs) {
        this(mode, inputs, outputs, List.of(), List.of());
    }

    /** Legacy constructor: crafting = true -> CRAFTING, false -> PROCESSING. */
    public PatternData(boolean crafting, List<ItemStack> inputs, List<ItemStack> outputs, List<String> fuzzy) {
        this(crafting ? Mode.CRAFTING : Mode.PROCESSING, inputs, outputs, fuzzy, List.of());
    }

    /** Legacy constructor for an exact crafting/processing pattern. */
    public PatternData(boolean crafting, List<ItemStack> inputs, List<ItemStack> outputs) {
        this(crafting ? Mode.CRAFTING : Mode.PROCESSING, inputs, outputs, List.of(), List.of());
    }

    public boolean crafting() {
        return mode == Mode.CRAFTING;
    }

    /** True for modes executed directly inside a Cryo-Calculator / Cryo-Mainframe without an external machine. */
    public boolean isInternalCpu() {
        return mode != Mode.PROCESSING;
    }

    /** True for positional modes whose empty input cells must stay aligned (3x3 crafting grid, 3-slot smithing). */
    public boolean keepsEmptySlots() {
        return mode == Mode.CRAFTING || mode == Mode.SMITHING;
    }

    private static boolean hasAnyFuzzy(List<String> fuzzy) {
        for (String s : fuzzy) {
            if (!s.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static List<ItemStack> copyList(List<ItemStack> in) {
        List<ItemStack> out = new ArrayList<>(in.size());
        for (ItemStack s : in) {
            out.add(s.copy());
        }
        return List.copyOf(out);
    }

    private static boolean hasNonEmpty(List<ItemStack> stacks) {
        for (ItemStack s : stacks) {
            if (!s.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Total ingredients (without empty slots) in order of appearance. */
    public Map<ItemKey, Integer> ingredientTotals() {
        return totals(inputs);
    }

    public Map<ItemKey, Integer> outputTotals() {
        return totals(outputs);
    }

    /** Items count by the stack, fluids (fluid ghosts) in mB under a fluid key. */
    private static Map<ItemKey, Integer> totals(List<ItemStack> stacks) {
        Map<ItemKey, Integer> map = new LinkedHashMap<>();
        for (ItemStack s : stacks) {
            if (!s.isEmpty()) {
                map.merge(Ingredients.key(s), Ingredients.amount(s), Integer::sum);
            }
        }
        return map;
    }

    /** Whether the pattern feeds any fluid into its machine. */
    public boolean hasFluidInputs() {
        for (ItemStack s : inputs) {
            if (FluidGhostItem.is(s)) {
                return true;
            }
        }
        return false;
    }

    /** How many of the given item the recipe gives per execution (a fluid in mB). */
    public int outputCount(ItemKey key) {
        int n = 0;
        for (ItemStack s : outputs) {
            if (!s.isEmpty() && Ingredients.key(s).equals(key)) {
                n += Ingredients.amount(s);
            }
        }
        return n;
    }

    public boolean isValid() {
        return hasNonEmpty(inputs) && hasNonEmpty(outputs);
    }

    public ItemStack primaryOutput() {
        for (ItemStack s : outputs) {
            if (!s.isEmpty()) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    // ---------------------------------------------------------------- fuzzy mode

    public boolean isFuzzy() {
        return !fuzzy.isEmpty();
    }

    /** The fuzziness of input i ("" = exactly). */
    public String spec(int i) {
        return i < fuzzy.size() ? fuzzy.get(i) : Fuzzy.EXACT;
    }

    /** What may stand for input i, or null if only the encoded item will do (the recipe's choice needs the level's recipes). */
    @Nullable
    public Predicate<ItemStack> matcher(int i, @Nullable Level level) {
        if (i < 0 || i >= inputs.size()) {
            return null;
        }
        return resolveMatcher(i, inputs.get(i), spec(i), level, null);
    }

    @Nullable
    private Predicate<ItemStack> resolveMatcher(int i, ItemStack encoded, String spec, @Nullable Level level,
                                                @Nullable List<Optional<Ingredient>> cachedSubstitutes) {
        if (spec.isEmpty()) {
            return null;
        }
        Ingredient recipeChoice = null;
        if (spec.equals(Fuzzy.RECIPE)) {
            if (level == null || !isInternalCpu()) {
                return null;
            }
            List<Optional<Ingredient>> subs = cachedSubstitutes != null ? cachedSubstitutes : Fuzzy.recipeSubstitutes(level, this);
            recipeChoice = i < subs.size() ? subs.get(i).orElse(null) : null;
        }
        return Fuzzy.matcher(spec, encoded, recipeChoice);
    }

    /** One kind of input of an execution: the encoded item, how many (mB for fluids), and what else may stand for it (null = nothing). */
    public record Need(ItemKey key, int amount, @Nullable Predicate<ItemStack> alternatives) {
    }

    private record NeedKey(ItemKey key, String spec, int uniqueSlot) {
    }

    /** The inputs of one execution, identical ones (same item, same fuzziness) summed, in order of appearance. */
    public List<Need> needs(@Nullable Level level) {
        Map<NeedKey, Need> map = new LinkedHashMap<>();
        List<Optional<Ingredient>> substitutes = null;
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack s = inputs.get(i);
            if (s.isEmpty()) {
                continue;
            }
            ItemKey key = Ingredients.key(s);
            int amount = Ingredients.amount(s);
            String spec = spec(i);
            boolean isRecipe = spec.equals(Fuzzy.RECIPE);
            if (isRecipe && substitutes == null && level != null && isInternalCpu()) {
                substitutes = Fuzzy.recipeSubstitutes(level, this);
            }
            Predicate<ItemStack> alt = resolveMatcher(i, s, spec, level, substitutes);
            // a recipe's choice differs per cell, so cells with it are not merged
            NeedKey id = new NeedKey(key, spec, isRecipe ? i : -1);
            Need old = map.get(id);
            map.put(id, old != null ? new Need(key, old.amount() + amount, old.alternatives()) : new Need(key, amount, alt));
        }
        return new ArrayList<>(map.values());
    }

    // ------------------------------------------------------------ per-input face routing

    /** Parses a serialized input face name ("down"/"up"/"north"/"south"/"west"/"east"), or null for Default. */
    @Nullable
    public static Direction parseFace(@Nullable String name) {
        String norm = InputFaceRouting.normalizeName(name);
        return norm.isEmpty() ? null : Direction.byName(norm);
    }

    /** Serializes a target face (null -> "" for Default). */
    public static String serializeFace(@Nullable Direction face) {
        return face == null ? "" : face.getSerializedName();
    }

    /** Normalizes face overrides to match input slots; returns an empty list if all inputs use the default side. */
    public static List<String> normalizeInputFaces(Mode mode, List<ItemStack> inputs, @Nullable List<String> raw) {
        if (mode != Mode.PROCESSING || raw == null || raw.isEmpty() || inputs.isEmpty()) {
            return List.of();
        }
        boolean[] nonEmpty = new boolean[inputs.size()];
        for (int i = 0; i < inputs.size(); i++) {
            nonEmpty[i] = !inputs.get(i).isEmpty();
        }
        return InputFaceRouting.normalizeFaceList(true, nonEmpty, raw);
    }

    /** True when at least one processing input has a non-default target machine face override. */
    public boolean hasInputFaces() {
        return !inputFaces.isEmpty();
    }

    /** Configured target machine face for input {@code slot}, or null for the gateway's default contact side. */
    @Nullable
    public Direction inputFace(int slot) {
        if (mode != Mode.PROCESSING || slot < 0 || slot >= inputFaces.size()) {
            return null;
        }
        return parseFace(inputFaces.get(slot));
    }

    /** Returns a copy of this pattern with input {@code slot} routed to {@code face} (null = Default). */
    public PatternData withInputFace(int slot, @Nullable Direction face) {
        if (mode != Mode.PROCESSING || slot < 0 || slot >= inputs.size() || inputs.get(slot).isEmpty()) {
            return this;
        }
        List<String> next = new ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            next.add(i < inputFaces.size() ? inputFaces.get(i) : "");
        }
        next.set(slot, serializeFace(face));
        return new PatternData(mode, inputs, outputs, fuzzy, next);
    }

    /** Returns a copy of this pattern with all per-input face overrides cleared back to Default. */
    public PatternData withoutInputFaces() {
        return inputFaces.isEmpty() ? this : new PatternData(mode, inputs, outputs, fuzzy, List.of());
    }

    /** The same recipe whatever the inputs' fuzziness or face overrides: the same kind, inputs and outputs as encoded. */
    public boolean sameRecipe(PatternData p) {
        return mode == p.mode && ItemStack.listMatches(inputs, p.inputs) && ItemStack.listMatches(outputs, p.outputs);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PatternData p && mode == p.mode && fuzzy.equals(p.fuzzy) && inputFaces.equals(p.inputFaces)
                && ItemStack.listMatches(inputs, p.inputs) && ItemStack.listMatches(outputs, p.outputs);
    }

    @Override
    public int hashCode() {
        int h = mode.ordinal() + 1;
        for (ItemStack s : inputs) {
            h = h * 31 + ItemStack.hashItemAndComponents(s) + s.getCount();
        }
        for (ItemStack s : outputs) {
            h = h * 37 + ItemStack.hashItemAndComponents(s) + s.getCount();
        }
        h = h * 41 + fuzzy.hashCode();
        h = h * 43 + inputFaces.hashCode();
        return h;
    }
}
