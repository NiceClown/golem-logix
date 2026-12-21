package com.golemlogix.crafting;

import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.data.PatternData;
import com.golemlogix.system.CraftLoad;
import com.golemlogix.system.CryoSource;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * A running autocraft job. It lives inside a Cryo-Calculator:
 * keeps its own inventory (reserved network items and intermediate products)
 * and runs steps as ingredients become ready.
 */
public class CraftingJob {
    public static final class StepState {
        public final PatternData pattern;
        public long remaining;

        public StepState(PatternData pattern, long remaining) {
            this.pattern = pattern;
            this.remaining = remaining;
        }

        // Paused jobs must not keep old recipes alive or reuse results after a reload.
        @Nullable
        private WeakReference<Collection<RecipeHolder<?>>> lastRecipes;
        private List<ItemStack> lastCells;
        private List<ItemStack> lastResult;
        @Nullable
        private CraftingInput encodedCraftInput;
        @Nullable
        private SmithingRecipeInput encodedSmithInput;
        @Nullable
        private WeakReference<Collection<RecipeHolder<?>>> verifiedSnapshot;
        private boolean verifiedPure;
        @Nullable
        private List<ItemStack> verifiedCells;
        @Nullable
        private List<ItemStack> verifiedResult;

        /** The internal-CPU recipe result for these cells, or null if there is no such recipe. */
        @Nullable
        public List<ItemStack> craft(Level level, List<ItemStack> cells) {
            var recipes = level.getRecipeManager().getRecipes();
            if (lastRecipes != null && lastRecipes.refersTo(recipes) && lastCells != null && ItemStack.listMatches(lastCells, cells)) {
                return lastResult;
            }
            List<ItemStack> result = switch (pattern.mode()) {
                case CRAFTING -> craftResultPreferred(level, cells, pattern.primaryOutput());
                case STONECUTTING -> stonecutResult(level, cells, pattern.primaryOutput());
                case SMITHING -> smithResultPreferred(level, cells, pattern.primaryOutput());
                case PROCESSING -> null;
            };
            lastRecipes = result == null ? null : new WeakReference<>(recipes);
            lastCells = result == null ? null : cells;
            lastResult = result;
            return result;
        }

        /**
         * Resolves the exact recipe strictly from the pattern's encoded inputs + output (rejecting stale cards),
         * then executes that verified recipe on {@code cells} (preserving component transfers on fuzzy substitutes).
         * Pure data recipes cache across identical cell runs per recipe snapshot; dynamic recipes re-evaluate every execution.
         */
        @Nullable
        List<ItemStack> craftForPattern(Level level, List<ItemStack> cells) {
            ItemStack target = pattern.primaryOutput();
            if (target.isEmpty()) {
                return null;
            }
            var snap = level.getRecipeManager().getRecipes();
            boolean canCache = !com.golemlogix.system.RecipeConflicts.hasTestExtraRecipes();
            if (canCache && verifiedPure && verifiedResult != null && verifiedSnapshot != null && verifiedSnapshot.refersTo(snap)
                    && verifiedCells != null && ItemStack.listMatches(verifiedCells, cells)) {
                return verifiedResult;
            }
            boolean[] pureOut = {false};
            List<ItemStack> result = switch (pattern.mode()) {
                case CRAFTING -> executeVerifiedCrafting(level, cells, target, pureOut);
                case STONECUTTING -> executeVerifiedStonecutting(level, cells, target, pureOut);
                case SMITHING -> executeVerifiedSmithing(level, cells, target, pureOut);
                case PROCESSING -> null;
            };
            if (canCache && pureOut[0] && result != null) {
                verifiedSnapshot = new WeakReference<>(snap);
                verifiedPure = true;
                verifiedCells = cells;
                verifiedResult = result;
            } else {
                verifiedPure = false;
                verifiedCells = null;
                verifiedResult = null;
            }
            return result;
        }

        @Nullable
        private List<ItemStack> executeVerifiedCrafting(Level level, List<ItemStack> cells, ItemStack target, boolean[] pureOut) {
            if (encodedCraftInput == null) {
                encodedCraftInput = com.golemlogix.system.RecipeConflicts.craftingInput(pattern.inputs());
            }
            var verified = com.golemlogix.system.RecipeConflicts.resolveCraftingStrict(level, encodedCraftInput, target);
            if (verified.isEmpty()) {
                return null;
            }
            CraftingRecipe recipe = verified.get().holder().value();
            CraftingInput actualIn = com.golemlogix.system.RecipeConflicts.craftingInput(cells);
            if (!recipe.matches(actualIn, level)) {
                return null;
            }
            ItemStack assembled;
            try {
                assembled = recipe.assemble(actualIn, level.registryAccess());
            } catch (RuntimeException ex) {
                return null;
            }
            if (!matchesPatternOutput(level, assembled, target, pattern.isFuzzy())) {
                return null;
            }
            pureOut[0] = com.golemlogix.system.RecipeConflicts.isPureDataRecipe(recipe);
            List<ItemStack> out = new ArrayList<>();
            out.add(assembled.copy());
            for (ItemStack rem : recipe.getRemainingItems(actualIn)) {
                if (!rem.isEmpty()) {
                    out.add(rem);
                }
            }
            return out;
        }

        @Nullable
        private List<ItemStack> executeVerifiedStonecutting(Level level, List<ItemStack> cells, ItemStack target, boolean[] pureOut) {
            ItemStack encIn = firstNonEmpty(pattern.inputs());
            ItemStack actIn = firstNonEmpty(cells);
            if (encIn.isEmpty() || actIn.isEmpty()) {
                return null;
            }
            SingleRecipeInput encSingle = new SingleRecipeInput(encIn.copyWithCount(1));
            for (RecipeHolder<StonecutterRecipe> holder : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, encSingle, level)) {
                StonecutterRecipe recipe = holder.value();
                if (!com.golemlogix.system.RecipeConflicts.sameChoice(recipe.assemble(encSingle, level.registryAccess()), target)) {
                    continue;
                }
                SingleRecipeInput actSingle = new SingleRecipeInput(actIn.copyWithCount(1));
                if (!recipe.matches(actSingle, level)) {
                    continue;
                }
                ItemStack assembled = recipe.assemble(actSingle, level.registryAccess());
                if (matchesPatternOutput(level, assembled, target, pattern.isFuzzy())) {
                    pureOut[0] = com.golemlogix.system.RecipeConflicts.isPureDataRecipe(recipe);
                    return List.of(assembled.copy());
                }
            }
            return null;
        }

        @Nullable
        private List<ItemStack> executeVerifiedSmithing(Level level, List<ItemStack> cells, ItemStack target, boolean[] pureOut) {
            if (encodedSmithInput == null) {
                encodedSmithInput = com.golemlogix.system.RecipeConflicts.smithingInput(pattern.inputs());
            }
            var verified = com.golemlogix.system.RecipeConflicts.resolveSmithingStrict(level, encodedSmithInput, target);
            if (verified.isEmpty()) {
                return null;
            }
            SmithingRecipe recipe = verified.get().holder().value();
            SmithingRecipeInput actualIn = com.golemlogix.system.RecipeConflicts.smithingInput(cells);
            if (!recipe.matches(actualIn, level)) {
                return null;
            }
            ItemStack assembled;
            try {
                assembled = recipe.assemble(actualIn, level.registryAccess());
            } catch (RuntimeException ex) {
                return null;
            }
            if (!matchesPatternOutput(level, assembled, target, pattern.isFuzzy())) {
                return null;
            }
            pureOut[0] = com.golemlogix.system.RecipeConflicts.isPureDataRecipe(recipe);
            return List.of(assembled.copy());
        }

        private static ItemStack firstNonEmpty(List<ItemStack> cells) {
            for (ItemStack s : cells) {
                if (!s.isEmpty()) {
                    return s;
                }
            }
            return ItemStack.EMPTY;
        }

        private static boolean matchesPatternOutput(Level level, @Nullable ItemStack assembled,
                                                    ItemStack target, boolean fuzzy) {
            if (assembled == null || assembled.isEmpty() || !assembled.isItemEnabled(level.enabledFeatures())) {
                return false;
            }
            return fuzzy
                    ? assembled.is(target.getItem()) && assembled.getCount() == target.getCount()
                    : com.golemlogix.system.RecipeConflicts.sameChoice(assembled, target);
        }
    }

    /** What is unloaded through one Provider and not back yet: what we still expect from it (for the wait-for-result mode). */
    public static final class InFlight {
        public GlobalPos provider;
        public final Map<ItemKey, Long> left = new LinkedHashMap<>();
        boolean legacyDim;

        InFlight(GlobalPos provider) {
            this(provider, false);
        }

        InFlight(GlobalPos provider, boolean legacyDim) {
            this.provider = GlobalPos.of(provider.dimension(), provider.pos().immutable());
            this.legacyDim = legacyDim;
        }
    }

    public enum Status {
        RUNNING,
        WAITING_MACHINE,
        NO_PROVIDER,
        NO_SOURCE,
        INVALID_PATTERN,
        DELIVERING,
        DONE,
        PAUSED,
        /** No gateway with the pattern has a machine beside it (on the side it feeds). */
        NO_MACHINE
    }

    public static final int MAX_IMMEDIATE_DROP_STACKS = 16;

    private static final AtomicLong NEXT_JOB_ID = new AtomicLong(System.nanoTime() ^ 0x9E3779B97F4A7C15L);
    private static final int DELIVER_RETRY_TICKS = 10;

    private long jobId;
    private final Map<ItemKey, Long> targets = new LinkedHashMap<>();
    private final List<StepState> steps = new ArrayList<>();
    private final Map<ItemKey, Long> inventory = new LinkedHashMap<>();
    private final Map<ItemKey, Long> awaiting = new LinkedHashMap<>();
    private final List<InFlight> inFlight = new ArrayList<>();
    private long totalExecutions;
    private long doneExecutions;
    private Status status = Status.RUNNING;
    /** Who ordered it (gets the "ready" notification); null for an order from a machine. */
    @Nullable
    private UUID requester;
    /** The export bus with an Autocraft Module that ordered this job (so it does not order again). */
    @Nullable
    private GlobalPos requesterBus;
    /** True when loaded from a legacy save without dimension info before the owning BE received its Level. */
    private boolean legacyRequesterBusDim;
    /** Owning Atlas Core UUID so demolished CPUs can hand leftover fluids back even after pipe disconnect. */
    @Nullable
    private UUID coreId;
    /** True once cancelled while still holding unreturned non-cryo fluids in {@link Status#DELIVERING}. */
    private boolean cancelled;
    /** Polite retry pacing while waiting for full storage to free up in {@link Status#DELIVERING}. */
    private long nextDeliverTick = Long.MIN_VALUE;
    private long lastDeliverExtractEpoch = Long.MIN_VALUE;
    /** Bumped whenever {@link #deliver} drains any item or fluid so CPUs persist partial refunds to NBT. */
    private long inventoryVersion;
    /** What is being made right now, for the mini model above the calculator. */
    @Nullable
    private ItemKey current;
    /** Last Stamping Gateway that blocked a processing step (for Recipe Monitor Locate/Ping). */
    @Nullable
    private GlobalPos blockedProvider;
    /** Its last cycle ended only because the steps ran out: more of them would have got more done. */
    private boolean starved;

    private static long nextJobId() {
        long id;
        do {
            id = NEXT_JOB_ID.incrementAndGet();
        } while (id == 0L);
        return id;
    }

    public CraftingJob(CraftingPlan plan, Map<ItemKey, Long> reserved) {
        this.jobId = nextJobId();
        this.targets.putAll(plan.targets());
        for (CraftingPlan.Step s : plan.steps()) {
            steps.add(new StepState(s.pattern(), s.times()));
            totalExecutions += s.times();
        }
        inventory.putAll(reserved);
    }

    private CraftingJob() {
    }

    public long jobId() {
        return jobId;
    }

    public CraftingJob onCore(@Nullable UUID coreId) {
        this.coreId = coreId;
        return this;
    }

    @Nullable
    public UUID coreId() {
        return coreId;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public long inventoryVersion() {
        return inventoryVersion;
    }

    public CraftingJob requestedBy(@Nullable UUID player, @Nullable GlobalPos bus) {
        this.requester = player;
        this.requesterBus = bus == null ? null : GlobalPos.of(bus.dimension(), bus.pos().immutable());
        this.legacyRequesterBusDim = false;
        return this;
    }

    /** The main ordered item. */
    public ItemKey target() {
        return targets.keySet().iterator().next();
    }

    public long amount() {
        return targets.values().iterator().next();
    }

    public Map<ItemKey, Long> targets() {
        return targets;
    }

    @Nullable
    public UUID requester() {
        return requester;
    }

    @Nullable
    public GlobalPos requesterBus() {
        return requesterBus;
    }

    /** What is being made now (the output of the last executed step), otherwise the main order. */
    public ItemKey current() {
        return current != null ? current : target();
    }

    public long totalExecutions() {
        return totalExecutions;
    }

    public long doneExecutions() {
        return doneExecutions;
    }

    public Status status() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Map<ItemKey, Long> inventory() {
        return inventory;
    }

    public List<StepState> steps() {
        return steps;
    }

    public Map<ItemKey, Long> awaiting() {
        return awaiting;
    }

    /** Active in-flight batches sent to Stamping Gateways whose outputs have not yet returned. */
    public List<InFlight> inFlight() {
        return Collections.unmodifiableList(inFlight);
    }

    /** Most recent Stamping Gateway that blocked a processing step (busy, paused, or missing machine), if any. */
    @Nullable
    public GlobalPos blockedProvider() {
        return blockedProvider;
    }

    public boolean isDone() {
        return status == Status.DONE;
    }

    /** Whether an idle processor would get something done by lending this job its steps. */
    public boolean wantsHelp() {
        return starved && status == Status.RUNNING;
    }

    public long remainingExecutions() {
        return totalExecutions - doneExecutions;
    }

    /** How many of this item the job is still waiting for from machines. */
    public long wants(ItemKey key) {
        return awaiting.getOrDefault(key, 0L);
    }

    public long awaitingTotal() {
        long n = 0;
        for (long v : awaiting.values()) {
            n += v;
        }
        return n;
    }

    /** Whether there are portions unloaded by this Provider whose result has not come back yet. */
    public boolean hasInFlight(GlobalPos provider) {
        for (InFlight f : inFlight) {
            if (f.provider.equals(provider)) {
                return true;
            }
        }
        return false;
    }

    /** Binds any dimension-less legacy save entries to the owning calculator's actual dimension once its Level is attached. */
    public void resolveLegacyDimension(ResourceKey<Level> dim) {
        if (legacyRequesterBusDim && requesterBus != null) {
            requesterBus = GlobalPos.of(dim, requesterBus.pos());
            legacyRequesterBusDim = false;
        }
        for (InFlight f : inFlight) {
            if (f.legacyDim) {
                f.provider = GlobalPos.of(dim, f.provider.pos());
                f.legacyDim = false;
            }
        }
    }

    /** Whether this job is currently waiting on a result for a specific item from the given provider. */
    public boolean hasInFlight(GlobalPos provider, ItemKey key) {
        return inFlightAmount(provider, key) > 0;
    }

    /** How much of {@code key} this job is currently waiting for specifically from {@code provider}. */
    public long inFlightAmount(GlobalPos provider, ItemKey key) {
        long total = 0;
        for (InFlight f : inFlight) {
            if (provider.equals(f.provider)) {
                total += f.left.getOrDefault(key, 0L);
            }
        }
        return total;
    }

    // ----------------------------------------------------------------- absorb

    /** Takes from the incoming stack what the job is waiting for. Returns the rest. */
    public ItemStack absorb(ItemStack stack) {
        return absorb(stack, null);
    }

    /** Takes from the incoming stack what the job is waiting for, settling {@code provider}'s own batch first. */
    public ItemStack absorb(ItemStack stack, @Nullable GlobalPos provider) {
        if (awaiting.isEmpty() || stack.isEmpty()) {
            return stack;
        }
        int take = absorbAmount(ItemKey.of(stack), stack.getCount(), provider);
        return take == 0 ? stack : stack.copyWithCount(stack.getCount() - take);
    }

    /** Takes from an incoming fluid what the job is waiting for (a fluid output of a processing pattern). Returns the mB taken. */
    public int absorbFluid(FluidStack fluid) {
        return absorbFluid(fluid, null);
    }

    /** Takes from an incoming fluid what the job is waiting for, settling {@code provider}'s own batch first. */
    public int absorbFluid(FluidStack fluid, @Nullable GlobalPos provider) {
        if (awaiting.isEmpty() || fluid.isEmpty()) {
            return 0;
        }
        return absorbAmount(Ingredients.fluidKey(fluid), fluid.getAmount(), provider);
    }

    private int absorbAmount(ItemKey key, int available, @Nullable GlobalPos provider) {
        long want = awaiting.getOrDefault(key, 0L);
        if (want <= 0) {
            return 0;
        }
        int take = (int) Math.min(want, available);
        long left = want - take;
        if (left <= 0) {
            awaiting.remove(key);
        } else {
            awaiting.put(key, left);
        }
        inventory.merge(key, (long) take, Long::sum);
        settleInFlight(key, take, provider);
        return take;
    }

    /** A received result closes the returning provider's own portions first, then remaining portions in FIFO order. */
    private void settleInFlight(ItemKey key, long amount, @Nullable GlobalPos provider) {
        if (provider != null) {
            amount = settleInFlightPass(key, amount, provider);
        }
        if (amount > 0) {
            settleInFlightPass(key, amount, null);
        }
    }

    private long settleInFlightPass(ItemKey key, long amount, @Nullable GlobalPos onlyProvider) {
        Iterator<InFlight> it = inFlight.iterator();
        while (it.hasNext() && amount > 0) {
            InFlight f = it.next();
            if (onlyProvider != null && !onlyProvider.equals(f.provider)) {
                continue;
            }
            long need = f.left.getOrDefault(key, 0L);
            if (need <= 0) {
                continue;
            }
            long take = Math.min(need, amount);
            amount -= take;
            if (need - take <= 0) {
                f.left.remove(key);
            } else {
                f.left.put(key, need - take);
            }
            if (f.left.isEmpty()) {
                it.remove();
            }
        }
        return amount;
    }

    // ------------------------------------------------------------------- tick

    /**
     * One work cycle. workers = how many pattern executions can be done per cycle.
     */
    public void tick(GolemNetwork net, int workers) {
        if (status == Status.DONE) {
            return;
        }
        if (GolemNetwork.authorizedForJob(net.level(), net, coreId) == null) {
            return;
        }
        if (net.core() != null) {
            coreId = net.core().id();
        }
        Level level = net.level();
        if (status == Status.DELIVERING && level.getGameTime() < nextDeliverTick
                && net.anyExtractEpoch() == lastDeliverExtractEpoch) {
            return;
        }
        int stepSource = GolemConfig.CRAFT_STEP_SOURCE.get();

        Status blocked = null;
        int budget = workers;
        long started = System.nanoTime();
        long nanosLeft = CraftLoad.nanosLeft(level);
        boolean outOfTime = false;

        for (StepState s : steps) {
            if (s.remaining <= 0) {
                continue;
            }
            List<PatternProviderBlockEntity> candidates = null;
            while (budget > 0 && s.remaining > 0) {
                // Server tick budget; every cycle still runs at least one step so no job starves
                if (budget < workers && System.nanoTime() - started >= nanosLeft) {
                    outOfTime = true;
                    break;
                }
                // Ingredients for this execution: encoded items, or substitutes for a fuzzy pattern
                Taken taken = take(s.pattern, level);
                if (taken == null) {
                    break;
                }
                Status failure;
                if (s.pattern.isInternalCpu()) {
                    failure = runCraftingStep(s, taken, net, level, stepSource);
                } else {
                    if (candidates == null) {
                        candidates = net.providersFor(s.pattern);
                    }
                    failure = runProcessingStep(s, taken, candidates, net, stepSource);
                }
                if (failure != null) {
                    blocked = failure;
                    break;
                }
                ItemStack primary = s.pattern.primaryOutput();
                if (!primary.isEmpty()) {
                    current = ItemKey.of(primary);
                }
                s.remaining--;
                doneExecutions++;
                budget--;
            }
            if (budget <= 0 || outOfTime) {
                break;
            }
        }

        boolean allStepsIssued = allStepsIssued();
        updateStatus(net, allStepsIssued, blocked, budget, workers, outOfTime);
        starved = budget <= 0 && !allStepsIssued;
        CraftLoad.ran(System.nanoTime() - started);
    }

    @Nullable
    private Status runCraftingStep(StepState s, Taken taken, GolemNetwork net, Level level, int stepSource) {
        List<ItemStack> result = s.craftForPattern(level, taken.stacks());
        if (result == null || result.isEmpty()) {
            return Status.INVALID_PATTERN;
        }
        if (!net.consumeSource(stepSource)) {
            return Status.NO_SOURCE;
        }
        consume(taken);
        for (ItemStack r : result) {
            add(inventory, r);
        }
        return null;
    }

    @Nullable
    private Status runProcessingStep(StepState s, Taken taken, List<PatternProviderBlockEntity> candidates,
                                     GolemNetwork net, int stepSource) {
        if (candidates.isEmpty()) {
            return Status.NO_PROVIDER;
        }
        if (!net.hasSource(stepSource)) {
            return Status.NO_SOURCE;
        }
        PatternProviderBlockEntity provider = null;
        PatternProviderBlockEntity firstBlocker = null;
        List<ItemStack> rejected = new ArrayList<>(0);
        Status why = Status.NO_MACHINE;
        for (PatternProviderBlockEntity p : candidates) {
            // Wait mode: until the result of the previous portion returns, no new one is loaded
            if (p.isBlocking() && net.providerBusy(providerKey(p, net))) {
                why = Status.WAITING_MACHINE;
                if (firstBlocker == null) {
                    firstBlocker = p;
                }
                continue;
            }
            if (!p.redstoneAllows(false)) {
                if (why == Status.NO_MACHINE) {
                    why = Status.PAUSED;
                }
                if (firstBlocker == null) {
                    firstBlocker = p;
                }
                continue;
            }
            PatternProviderBlockEntity.PushOutcome outcome = p.tryPushDetailed(s.pattern, taken.stacks(), taken.faces(), rejected);
            if (outcome == PatternProviderBlockEntity.PushOutcome.PUSHED) {
                provider = p;
                break;
            }
            if (outcome == PatternProviderBlockEntity.PushOutcome.BUSY) {
                why = Status.WAITING_MACHINE;
                if (firstBlocker == null) {
                    firstBlocker = p;
                }
            }
        }
        if (provider == null) {
            PatternProviderBlockEntity blamed = firstBlocker != null ? firstBlocker : candidates.get(0);
            blockedProvider = providerKey(blamed, net);
            return why;
        }
        blockedProvider = null;
        provider.redstoneAllows(true);
        net.consumeSource(stepSource);
        consume(taken);
        // What the machine did not accept goes back into the job's inventory
        for (ItemStack back : rejected) {
            add(inventory, back);
        }
        // One record per Provider however many portions are out: a job of millions must not bloat the save
        InFlight f = inFlightOf(providerKey(provider, net));
        for (Map.Entry<ItemKey, Integer> out : s.pattern.outputTotals().entrySet()) {
            awaiting.merge(out.getKey(), (long) out.getValue(), Long::sum);
            f.left.merge(out.getKey(), (long) out.getValue(), Long::sum);
        }
        if (f.left.isEmpty()) {
            inFlight.remove(f);
        }
        return null;
    }

    private boolean allStepsIssued() {
        for (StepState s : steps) {
            if (s.remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private void updateStatus(GolemNetwork net, boolean allStepsIssued, @Nullable Status blocked,
                              int budget, int workers, boolean outOfTime) {
        if (allStepsIssued && awaiting.isEmpty()) {
            deliver(net);
        } else if (blocked != null && budget > 0 && !outOfTime) {
            status = blocked;
        } else if (!awaiting.isEmpty() && budget > 0 && !outOfTime) {
            status = Status.WAITING_MACHINE;
        } else if (!allStepsIssued && awaiting.isEmpty() && blocked == null && budget == workers && !outOfTime) {
            status = Status.INVALID_PATTERN;
        } else {
            status = Status.RUNNING;
        }
    }

    private static GlobalPos providerKey(PatternProviderBlockEntity provider, GolemNetwork net) {
        Level lvl = provider.getLevel();
        return GlobalPos.of((lvl != null ? lvl : net.level()).dimension(), provider.getBlockPos());
    }

    private InFlight inFlightOf(GlobalPos provider) {
        for (InFlight f : inFlight) {
            if (f.provider.equals(provider)) {
                return f;
            }
        }
        InFlight f = new InFlight(provider);
        inFlight.add(f);
        return f;
    }

    private void deliver(GolemNetwork net) {
        current = null;
        boolean left = false;
        List<ItemKey> keys = new ArrayList<>(inventory.keySet());
        for (ItemKey key : keys) {
            long before = inventory.get(key);
            long n = net.giveBack(key, before);
            // Leftover Liquid Cryo-Source cannot be stored: it returns to the aether
            if (n <= 0 || isCryo(key)) {
                inventory.remove(key);
                inventoryVersion++;
            } else {
                if (n != before) {
                    inventory.put(key, n);
                    inventoryVersion++;
                }
                left = true;
            }
        }
        status = left ? Status.DELIVERING : Status.DONE;
        if (left) {
            nextDeliverTick = net.level().getGameTime() + DELIVER_RETRY_TICKS;
            lastDeliverExtractEpoch = net.anyExtractEpoch();
        } else {
            nextDeliverTick = Long.MIN_VALUE;
        }
    }

    /**
     * Cancels the job, returning all fitting items/fluids immediately. Any unreturned items or non-cryo fluids
     * stay compactly in {@link #inventory} under {@link Status#DELIVERING} so the CPU flushes them back to storage
     * once online/space returns (preventing mass item-entity lag on large offline/full cancels); Liquid Cryo-Source
     * returns to the aether.
     */
    public List<ItemStack> cancelAndRefund(@Nullable GolemNetwork net) {
        GolemNetwork authorized = GolemNetwork.authorizedForJob(net != null ? net.level() : null, net, coreId);
        boolean online = authorized != null && authorized.isOnline();
        Iterator<Map.Entry<ItemKey, Long>> it = inventory.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ItemKey, Long> e = it.next();
            ItemKey key = e.getKey();
            long before = e.getValue();
            long n = online ? authorized.giveBack(key, before) : before;
            if (n <= 0 || isCryo(key)) {
                it.remove();
                inventoryVersion++;
            } else if (n != before) {
                e.setValue(n);
                inventoryVersion++;
            }
        }
        steps.clear();
        awaiting.clear();
        inFlight.clear();
        current = null;
        blockedProvider = null;
        requester = null;
        requesterBus = null;
        starved = false;
        cancelled = true;
        nextDeliverTick = Long.MIN_VALUE;
        lastDeliverExtractEpoch = Long.MIN_VALUE;
        status = inventory.isEmpty() ? Status.DONE : Status.DELIVERING;
        return List.of();
    }

    /** Returns all job contents to the network; up to {@link #MAX_IMMEDIATE_DROP_STACKS} overflowing item stacks come back to drop. */
    public List<ItemStack> refundAll(@Nullable GolemNetwork net) {
        return refundAll(net, null, null, MAX_IMMEDIATE_DROP_STACKS);
    }

    /**
     * Returns all job contents to the network for demolition/removal: up to {@link #MAX_IMMEDIATE_DROP_STACKS}
     * overflowing item stacks are returned to drop, and any unreturned non-cryo fluids are appended to
     * {@code unreturnedFluids} (never voided).
     */
    public List<ItemStack> refundAll(@Nullable GolemNetwork net, @Nullable Map<ItemKey, Long> unreturnedFluids) {
        return refundAll(net, unreturnedFluids, null, MAX_IMMEDIATE_DROP_STACKS);
    }

    /**
     * Returns all job contents to the network for demolition/removal: at most {@code maxDropStacks} (capped at
     * {@link #MAX_IMMEDIATE_DROP_STACKS}) overflowing item stacks are materialized to drop, while any remaining
     * unreturned items and non-cryo fluids are appended compactly to {@code unreturnedItems} / {@code unreturnedFluids}.
     */
    public List<ItemStack> refundAll(@Nullable GolemNetwork net, @Nullable Map<ItemKey, Long> unreturnedFluids,
                                     @Nullable Map<ItemKey, Long> unreturnedItems, int maxDropStacks) {
        List<ItemStack> overflow = new ArrayList<>();
        GolemNetwork authorized = GolemNetwork.authorizedForJob(net != null ? net.level() : null, net, coreId);
        boolean online = authorized != null && authorized.isOnline();
        int cap = Math.max(0, Math.min(maxDropStacks, MAX_IMMEDIATE_DROP_STACKS));
        for (Map.Entry<ItemKey, Long> e : inventory.entrySet()) {
            ItemKey key = e.getKey();
            long n = online ? authorized.giveBack(key, e.getValue()) : e.getValue();
            if (n <= 0 || isCryo(key)) {
                continue;
            }
            if (Ingredients.isFluid(key)) {
                if (unreturnedFluids != null) {
                    unreturnedFluids.merge(key, n, Long::sum);
                }
                continue;
            }
            long dropped = appendBoundedOverflow(overflow, key, n, cap - overflow.size());
            long kept = n - dropped;
            if (kept > 0 && unreturnedItems != null) {
                unreturnedItems.merge(key, kept, Long::sum);
            }
        }
        inventory.clear();
        steps.clear();
        awaiting.clear();
        inFlight.clear();
        current = null;
        blockedProvider = null;
        status = Status.DONE;
        return overflow;
    }

    private static long appendBoundedOverflow(List<ItemStack> overflow, ItemKey key, long n, int maxStacks) {
        if (maxStacks <= 0 || n <= 0) {
            return 0L;
        }
        int maxStack = Math.max(1, key.stack().getMaxStackSize());
        long dropped = 0L;
        int stacks = 0;
        while (n > 0 && stacks < maxStacks) {
            int chunk = (int) Math.min(n, maxStack);
            overflow.add(key.toStack(chunk));
            n -= chunk;
            dropped += chunk;
            stacks++;
        }
        return dropped;
    }

    // ----------------------------------------------------------------- helpers

    /**
     * The items one execution takes from the job's inventory: per input the encoded item, and for a fuzzy input also what may stand
     * for it (the encoded one first). stacks: what goes into the machine or the crafting grid (for a crafting pattern one per cell,
     * empty cells included); faces: optional parallel per-stack machine face overrides (null when all inputs use default side);
     * used: how much of each kind. Null if something is missing.
     */
    private record Taken(List<ItemStack> stacks, @Nullable List<Direction> faces, Map<ItemKey, Long> used) {
    }

    @Nullable
    private Taken take(PatternData pattern, Level level) {
        List<ItemStack> inputs = pattern.inputs();
        Map<ItemKey, Long> used = new LinkedHashMap<>(inputs.size() * 2);
        List<ItemStack> stacks = new ArrayList<>(inputs.size());
        List<Direction> faces = pattern.mode() == PatternData.Mode.PROCESSING && pattern.hasInputFaces()
                ? new ArrayList<>(inputs.size()) : null;
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack s = inputs.get(i);
            if (s.isEmpty()) {
                if (pattern.keepsEmptySlots()) {
                    stacks.add(ItemStack.EMPTY);
                }
                continue;
            }
            Direction face = faces != null ? pattern.inputFace(i) : null;
            ItemKey key = Ingredients.key(s);
            long amount = Ingredients.amount(s);
            if (Ingredients.isFluid(key)) {
                if (free(key, used) < amount) {
                    return null;
                }
                used.merge(key, amount, Long::sum);
                stacks.add(s);
                if (faces != null) {
                    faces.add(face);
                }
                continue;
            }
            Predicate<ItemStack> alt = pattern.matcher(i, level);
            if (alt == null) {
                if (free(key, used) < amount) {
                    return null;
                }
                used.merge(key, amount, Long::sum);
                stacks.add(key.toStack((int) amount));
                if (faces != null) {
                    faces.add(face);
                }
            } else if (!takeFuzzy(key, amount, alt, pattern.isInternalCpu(), face, used, stacks, faces)) {
                return null;
            }
        }
        return new Taken(stacks, faces, used);
    }

    /** Takes amount of a fuzzy input from the job's inventory (encoded item first, then matching substitutes). */
    private boolean takeFuzzy(ItemKey key, long amount, Predicate<ItemStack> alt, boolean crafting, @Nullable Direction face,
                              Map<ItemKey, Long> used, List<ItemStack> stacks, @Nullable List<Direction> faces) {
        long rest = amount;
        long first = Math.min(rest, free(key, used));
        if (first > 0 && (!crafting || first >= rest)) {
            used.merge(key, first, Long::sum);
            stacks.add(key.toStack((int) first));
            if (faces != null) {
                faces.add(face);
            }
            rest -= first;
            if (rest <= 0) {
                return true;
            }
        }
        for (ItemKey k : inventory.keySet()) {
            if (k.equals(key) || Ingredients.isFluid(k) || !alt.test(k.stack())) {
                continue;
            }
            long n = Math.min(rest, free(k, used));
            // A crafting grid cell holds one item of one kind
            if (n <= 0 || (crafting && n < rest)) {
                continue;
            }
            used.merge(k, n, Long::sum);
            stacks.add(k.toStack((int) n));
            if (faces != null) {
                faces.add(face);
            }
            rest -= n;
            if (rest <= 0) {
                return true;
            }
        }
        return false;
    }

    private long free(ItemKey key, Map<ItemKey, Long> used) {
        return inventory.getOrDefault(key, 0L) - used.getOrDefault(key, 0L);
    }

    private void consume(Taken taken) {
        for (Map.Entry<ItemKey, Long> in : taken.used().entrySet()) {
            long left = inventory.getOrDefault(in.getKey(), 0L) - in.getValue();
            if (left <= 0) {
                inventory.remove(in.getKey());
            } else {
                inventory.put(in.getKey(), left);
            }
        }
    }

    private static void add(Map<ItemKey, Long> map, ItemStack stack) {
        if (!stack.isEmpty()) {
            map.merge(Ingredients.key(stack), (long) Ingredients.amount(stack), Long::sum);
        }
    }

    public static boolean isCryo(ItemKey key) {
        return Ingredients.isFluid(key) && CryoSource.is(Ingredients.fluid(key, 1));
    }

    /** Crafting table recipe result + the remaining items (buckets and the like), or null if there is no recipe. */
    @Nullable
    public static List<ItemStack> craftResult(Level level, PatternData pattern) {
        return craftResult(level, pattern.inputs(), pattern.primaryOutput());
    }

    /** The same for the items actually in the grid (a fuzzy pattern's substitutes). */
    @Nullable
    public static List<ItemStack> craftResult(Level level, List<ItemStack> cells) {
        return craftResult(level, cells, null);
    }

    @Nullable
    private static List<ItemStack> craftResultPreferred(Level level, List<ItemStack> cells, @Nullable ItemStack preferred) {
        CraftingInput input = com.golemlogix.system.RecipeConflicts.craftingInput(cells);
        var match = com.golemlogix.system.RecipeConflicts.resolveCrafting(level, input, preferred);
        if (match.isEmpty()) {
            return null;
        }
        List<ItemStack> out = new ArrayList<>();
        out.add(match.get().output().copy());
        for (ItemStack rem : match.get().holder().value().getRemainingItems(input)) {
            if (!rem.isEmpty()) {
                out.add(rem);
            }
        }
        return out;
    }

    /** Crafting table result matching {@code target} when non-empty (Blueprint Arbiter conflict resolution), or default winner. */
    @Nullable
    public static List<ItemStack> craftResult(Level level, List<ItemStack> cells, @Nullable ItemStack target) {
        CraftingInput input = com.golemlogix.system.RecipeConflicts.craftingInput(cells);
        var match = target != null && !target.isEmpty()
                ? com.golemlogix.system.RecipeConflicts.resolveCraftingStrict(level, input, target)
                : com.golemlogix.system.RecipeConflicts.resolveCrafting(level, input, null);
        if (match.isEmpty()) {
            return null;
        }
        List<ItemStack> out = new ArrayList<>();
        out.add(match.get().output().copy());
        for (ItemStack rem : match.get().holder().value().getRemainingItems(input)) {
            if (!rem.isEmpty()) {
                out.add(rem);
            }
        }
        return out;
    }

    /** Deduplicated Stonecutter outputs for one input item, sorted deterministically by recipe id across client and server. */
    public static List<ItemStack> stonecutOptions(@Nullable Level level, ItemStack input) {
        if (level == null || input.isEmpty()) {
            return List.of();
        }
        SingleRecipeInput in = new SingleRecipeInput(input.copyWithCount(1));
        List<RecipeHolder<StonecutterRecipe>> holders = new ArrayList<>(
                level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, in, level));
        holders.sort(Comparator.comparing(RecipeHolder::id));
        Map<ItemKey, ItemStack> unique = new LinkedHashMap<>();
        for (RecipeHolder<StonecutterRecipe> holder : holders) {
            ItemStack out = holder.value().assemble(in, level.registryAccess());
            if (!out.isEmpty()) {
                unique.putIfAbsent(ItemKey.of(out), out);
            }
        }
        return List.copyOf(unique.values());
    }

    /** Stonecutter result matching {@code target} for the given input cell(s), or null if no recipe produces it. */
    @Nullable
    public static List<ItemStack> stonecutResult(Level level, List<ItemStack> cells, ItemStack target) {
        if (target.isEmpty() || cells.isEmpty()) {
            return null;
        }
        ItemStack inStack = ItemStack.EMPTY;
        for (ItemStack s : cells) {
            if (!s.isEmpty()) {
                inStack = s;
                break;
            }
        }
        if (inStack.isEmpty()) {
            return null;
        }
        SingleRecipeInput in = new SingleRecipeInput(inStack.copyWithCount(1));
        for (RecipeHolder<StonecutterRecipe> holder : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, in, level)) {
            ItemStack out = holder.value().assemble(in, level.registryAccess());
            if (com.golemlogix.system.RecipeConflicts.sameChoice(out, target)) {
                return List.of(out);
            }
        }
        return null;
    }

    /** Smithing table result for {@code [template, base, addition]} (preserving components via vanilla assemble), or null. */
    @Nullable
    public static List<ItemStack> smithResult(Level level, List<ItemStack> cells) {
        return smithResult(level, cells, null);
    }

    @Nullable
    private static List<ItemStack> smithResultPreferred(Level level, List<ItemStack> cells, @Nullable ItemStack preferred) {
        SmithingRecipeInput in = com.golemlogix.system.RecipeConflicts.smithingInput(cells);
        return com.golemlogix.system.RecipeConflicts.resolveSmithing(level, in, preferred)
                .map(m -> List.of(m.output().copy()))
                .orElse(null);
    }

    /** Smithing table result matching {@code target} when non-empty (Blueprint Arbiter conflict resolution), or default winner. */
    @Nullable
    public static List<ItemStack> smithResult(Level level, List<ItemStack> cells, @Nullable ItemStack target) {
        SmithingRecipeInput in = com.golemlogix.system.RecipeConflicts.smithingInput(cells);
        var match = target != null && !target.isEmpty()
                ? com.golemlogix.system.RecipeConflicts.resolveSmithingStrict(level, in, target)
                : com.golemlogix.system.RecipeConflicts.resolveSmithing(level, in, null);
        return match.map(m -> List.of(m.output().copy())).orElse(null);
    }

    // ------------------------------------------------------------ persistence

    public CompoundTag save(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("JobId", jobId);
        // Old format (one item) is kept for compatibility; the list of orders is saved next to it
        tag.put("Target", target().toStack(1).save(provider));
        tag.putLong("Amount", amount());
        tag.put("Targets", saveMap(targets, provider));
        tag.putLong("Total", totalExecutions);
        tag.putLong("Done", doneExecutions);
        tag.putString("Status", status.name());
        if (cancelled) {
            tag.putBoolean("Cancelled", true);
        }
        if (coreId != null) {
            tag.putUUID("CoreId", coreId);
        }
        if (requester != null) {
            tag.putUUID("Requester", requester);
        }
        if (requesterBus != null) {
            tag.putLong("RequesterBus", requesterBus.pos().asLong());
            tag.putString("RequesterBusDim", requesterBus.dimension().location().toString());
        }

        ListTag stepList = new ListTag();
        var ops = provider.createSerializationContext(NbtOps.INSTANCE);
        for (StepState s : steps) {
            CompoundTag t = new CompoundTag();
            PatternData.CODEC.encodeStart(ops, s.pattern)
                    .result().ifPresent(p -> t.put("Pattern", p));
            t.putLong("Remaining", s.remaining);
            stepList.add(t);
        }
        tag.put("Steps", stepList);
        tag.put("Inventory", saveMap(inventory, provider));
        tag.put("Awaiting", saveMap(awaiting, provider));
        ListTag flights = new ListTag();
        for (InFlight f : inFlight) {
            CompoundTag t = new CompoundTag();
            t.putLong("Provider", f.provider.pos().asLong());
            t.putString("Dim", f.provider.dimension().location().toString());
            t.put("Left", saveMap(f.left, provider));
            flights.add(t);
        }
        tag.put("InFlight", flights);
        return tag;
    }

    public static ListTag saveKeyMap(Map<ItemKey, Long> map, HolderLookup.Provider provider) {
        return saveMap(map, provider);
    }

    public static void loadKeyMap(ListTag list, Map<ItemKey, Long> map, HolderLookup.Provider provider) {
        loadMap(list, map, provider);
    }

    private static ListTag saveMap(Map<ItemKey, Long> map, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<ItemKey, Long> e : map.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.put("Item", e.getKey().toStack(1).save(provider));
            t.putLong("Count", e.getValue());
            list.add(t);
        }
        return list;
    }

    private static void loadMap(ListTag list, Map<ItemKey, Long> map, HolderLookup.Provider provider) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ItemStack stack = ItemStack.parse(provider, t.getCompound("Item")).orElse(ItemStack.EMPTY);
            long count = t.getLong("Count");
            if (!stack.isEmpty() && count > 0) {
                map.merge(ItemKey.of(stack), count, Long::sum);
            }
        }
    }

    @Nullable
    private static ResourceKey<Level> parseDimension(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_STRING)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(key));
        return id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
    }

    @Nullable
    public static CraftingJob load(CompoundTag tag, HolderLookup.Provider provider) {
        return load(tag, provider, null);
    }

    @Nullable
    public static CraftingJob load(CompoundTag tag, HolderLookup.Provider provider, @Nullable ResourceKey<Level> defaultDim) {
        CraftingJob job = new CraftingJob();
        long loadedId = tag.getLong("JobId");
        job.jobId = loadedId != 0L ? loadedId : nextJobId();
        loadMap(tag.getList("Targets", Tag.TAG_COMPOUND), job.targets, provider);
        if (job.targets.isEmpty()) {
            ItemStack target = ItemStack.parse(provider, tag.getCompound("Target")).orElse(ItemStack.EMPTY);
            if (!target.isEmpty()) {
                job.targets.put(ItemKey.of(target), tag.getLong("Amount"));
            }
        }
        job.totalExecutions = tag.getLong("Total");
        job.doneExecutions = tag.getLong("Done");
        try {
            job.status = Status.valueOf(tag.getString("Status"));
        } catch (IllegalArgumentException ex) {
            job.status = Status.RUNNING;
        }
        job.cancelled = tag.getBoolean("Cancelled");
        if (tag.hasUUID("CoreId")) {
            job.coreId = tag.getUUID("CoreId");
        }
        if (tag.hasUUID("Requester")) {
            job.requester = tag.getUUID("Requester");
        }
        if (tag.contains("RequesterBus")) {
            BlockPos busPos = BlockPos.of(tag.getLong("RequesterBus"));
            ResourceKey<Level> busDim = parseDimension(tag, "RequesterBusDim");
            if (busDim != null) {
                job.requesterBus = GlobalPos.of(busDim, busPos);
            } else {
                job.requesterBus = GlobalPos.of(defaultDim != null ? defaultDim : Level.OVERWORLD, busPos);
                job.legacyRequesterBusDim = defaultDim == null;
            }
        }
        ListTag stepList = tag.getList("Steps", Tag.TAG_COMPOUND);
        var ops = provider.createSerializationContext(NbtOps.INSTANCE);
        boolean missingActiveStep = false;
        for (int i = 0; i < stepList.size(); i++) {
            CompoundTag t = stepList.getCompound(i);
            long rem = t.getLong("Remaining");
            Optional<PatternData> parsed = PatternData.CODEC.parse(ops, t.get("Pattern")).result();
            if (parsed.isPresent()) {
                job.steps.add(new StepState(parsed.get(), rem));
            } else if (rem > 0L) {
                missingActiveStep = true;
            }
        }
        loadMap(tag.getList("Inventory", Tag.TAG_COMPOUND), job.inventory, provider);
        loadMap(tag.getList("Awaiting", Tag.TAG_COMPOUND), job.awaiting, provider);
        ListTag flights = tag.getList("InFlight", Tag.TAG_COMPOUND);
        for (int i = 0; i < flights.size(); i++) {
            CompoundTag t = flights.getCompound(i);
            BlockPos provPos = BlockPos.of(t.getLong("Provider"));
            ResourceKey<Level> provDim = parseDimension(t, "Dim");
            InFlight f = provDim != null
                    ? new InFlight(GlobalPos.of(provDim, provPos), false)
                    : new InFlight(GlobalPos.of(defaultDim != null ? defaultDim : Level.OVERWORLD, provPos), defaultDim == null);
            loadMap(t.getList("Left", Tag.TAG_COMPOUND), f.left, provider);
            if (!f.left.isEmpty()) {
                job.inFlight.add(f);
            }
        }
        if (job.targets.isEmpty() || missingActiveStep) {
            job.cancelAndRefund(null);
            if (job.inventory.isEmpty()) {
                return null;
            }
            if (job.targets.isEmpty()) {
                Map.Entry<ItemKey, Long> first = job.inventory.entrySet().iterator().next();
                job.targets.put(first.getKey(), first.getValue());
            }
        }
        return job;
    }
}
