package com.golemlogix.system;

import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.CardCatalogBlockEntity;
import com.golemlogix.blockentity.CraftingCpus;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.crafting.CraftingCpu;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.crafting.CraftingPlan;
import com.golemlogix.crafting.CraftingPlanner;
import com.golemlogix.data.PatternData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Pattern indexing, crafting CPU selection, job reservation/rollback, and machine-output absorption for {@link GolemNetwork}.
 */
final class NetworkCrafting {
    private NetworkCrafting() {
    }

    /** Index "item -> the pattern that produces it"; rebuilt when punch cards change (the network itself is remembered longer). */
    static Map<ItemKey, GolemNetwork.PatternRef> patternIndex(GolemNetwork net) {
        int epoch = NetworkCache.patternEpoch();
        if (net.patternIndex == null || net.patternIndexEpoch != epoch) {
            net.patternIndexEpoch = epoch;
            net.patternIndex = new LinkedHashMap<>();
            Map<Item, List<ItemKey>> byItem = new HashMap<>();
            for (PatternProviderBlockEntity provider : net.providers) {
                if (provider.isRemoved()) {
                    continue;
                }
                for (PatternData pattern : provider.getPatterns()) {
                    for (ItemKey out : pattern.outputTotals().keySet()) {
                        if (net.patternIndex.putIfAbsent(out, new GolemNetwork.PatternRef(pattern, provider)) == null
                                && !Ingredients.isFluid(out)) {
                            byItem.computeIfAbsent(out.stack().getItem(), it -> new ArrayList<>(1)).add(out);
                        }
                    }
                }
            }
            for (CardCatalogBlockEntity catalog : net.catalogs) {
                if (catalog.isRemoved()) {
                    continue;
                }
                for (PatternData pattern : catalog.patterns()) {
                    for (ItemKey out : pattern.outputTotals().keySet()) {
                        if (net.patternIndex.putIfAbsent(out, new GolemNetwork.PatternRef(pattern, null)) == null
                                && !Ingredients.isFluid(out)) {
                            byItem.computeIfAbsent(out.stack().getItem(), it -> new ArrayList<>(1)).add(out);
                        }
                    }
                }
            }
            net.patternKeysByItem = byItem;
        }
        return net.patternIndex;
    }

    /** O(1) / O(|tag|) / O(|ingredient|) lookup for a craftable substitute matching {@code alt}. */
    @Nullable
    static ItemKey matchingPatternKey(GolemNetwork net, Predicate<ItemStack> alt, ItemKey encoded, Set<ItemKey> onPath) {
        Map<ItemKey, GolemNetwork.PatternRef> index = patternIndex(net);
        Map<Item, List<ItemKey>> byItem = net.patternKeysByItem;
        if (byItem != null) {
            if (alt instanceof Fuzzy.ItemMatcher m) {
                return firstMatching(byItem.get(m.item()), encoded, onPath, null);
            }
            if (alt instanceof Fuzzy.TagMatcher m) {
                var opt = BuiltInRegistries.ITEM.getTag(m.tag());
                if (opt.isPresent()) {
                    for (Holder<Item> h : opt.get()) {
                        ItemKey found = firstMatching(byItem.get(h.value()), encoded, onPath, null);
                        if (found != null) {
                            return found;
                        }
                    }
                }
                return null;
            }
            if (alt instanceof Fuzzy.RecipeMatcher m) {
                Set<Item> seen = null;
                for (ItemStack s : m.ingredient().getItems()) {
                    Item item = s.getItem();
                    if (seen == null) {
                        seen = new HashSet<>(8);
                    }
                    if (!seen.add(item)) {
                        continue;
                    }
                    ItemKey found = firstMatching(byItem.get(item), encoded, onPath, alt);
                    if (found != null) {
                        return found;
                    }
                }
                return null;
            }
        }
        for (ItemKey k : index.keySet()) {
            if (!k.equals(encoded) && !Ingredients.isFluid(k) && alt.test(k.stack()) && !onPath.contains(k)) {
                return k;
            }
        }
        return null;
    }

    @Nullable
    private static ItemKey firstMatching(@Nullable List<ItemKey> vars, ItemKey encoded, Set<ItemKey> onPath,
                                         @Nullable Predicate<ItemStack> extraCheck) {
        if (vars == null) {
            return null;
        }
        for (int i = 0, n = vars.size(); i < n; i++) {
            ItemKey k = vars.get(i);
            if (!k.equals(encoded) && !onPath.contains(k) && (extraCheck == null || extraCheck.test(k.stack()))) {
                return k;
            }
        }
        return null;
    }

    /**
     * Every gateway that can run this step: those holding the very pattern first, then those holding the same recipe with other
     * fuzziness (a player may have the same plate on two gateways, only one of them at the machine).
     */
    static List<PatternProviderBlockEntity> providersFor(GolemNetwork net, PatternData pattern) {
        List<PatternProviderBlockEntity> exact = new ArrayList<>();
        List<PatternProviderBlockEntity> same = null;
        for (PatternProviderBlockEntity provider : net.providers) {
            if (provider.isRemoved()) {
                continue;
            }
            if (provider.hasPattern(pattern)) {
                exact.add(provider);
            } else {
                for (PatternData p : provider.getPatterns()) {
                    if (p.sameRecipe(pattern)) {
                        if (same == null) {
                            same = new ArrayList<>();
                        }
                        same.add(provider);
                        break;
                    }
                }
            }
        }
        if (same != null) {
            exact.addAll(same);
        }
        return exact;
    }

    @Nullable
    static CraftingCpu freeCpu(GolemNetwork net) {
        for (CraftingCpu c : net.cpus) {
            if (!c.isRemoved() && c.isIdle() && c.canRun(net)) {
                return c;
            }
        }
        return null;
    }

    private static boolean ownsJob(GolemNetwork net, @Nullable CraftingJob job) {
        return job != null && GolemNetwork.authorizedForJob(net.level, net, job.coreId()) != null;
    }

    @Nullable
    static CraftingJob jobWantingHelp(GolemNetwork net) {
        CraftingJob best = null;
        long most = 0;
        for (CraftingCpu c : net.cpus) {
            CraftingJob job = c.isRemoved() ? null : c.getJob();
            if (ownsJob(net, job) && job.wantsHelp() && job.remainingExecutions() > most && c.acceptsHelp() && c.canRun(net)) {
                best = job;
                most = job.remainingExecutions();
            }
        }
        return best != null && CraftLoad.nanosLeft(net.level) > 0 ? best : null;
    }

    static GolemNetwork.StartResult startCrafting(GolemNetwork net, Map<ItemKey, Long> targets,
                                                  @Nullable UUID requester, @Nullable GlobalPos bus) {
        if (!net.isOnline()) {
            return new GolemNetwork.StartResult(GolemNetwork.StartType.OFFLINE, null);
        }
        if (targets.isEmpty()) {
            return new GolemNetwork.StartResult(GolemNetwork.StartType.NO_PATTERN, null);
        }
        for (ItemKey t : targets.keySet()) {
            if (!net.canCraft(t)) {
                return new GolemNetwork.StartResult(GolemNetwork.StartType.NO_PATTERN, null);
            }
        }
        // A device's order: no plan without a free calculator, and none yet if it has just failed
        long now = net.level.getGameTime();
        if (bus != null) {
            if (freeCpu(net) == null) {
                return new GolemNetwork.StartResult(GolemNetwork.StartType.NO_CPU, null);
            }
            if (OrderBackoff.waiting(bus.dimension(), bus.pos(), targets.keySet(), now, net)) {
                return new GolemNetwork.StartResult(GolemNetwork.StartType.MISSING, null);
            }
        }
        CraftingPlan plan = CraftingPlanner.plan(net, targets, bus != null);
        if (plan.deferred()) {
            if (bus != null) {
                OrderBackoff.failed(bus.dimension(), bus.pos(), targets.keySet(), now, net, Set.of());
            }
            return new GolemNetwork.StartResult(GolemNetwork.StartType.DEFERRED, plan);
        }
        if (!plan.missing().isEmpty()) {
            if (bus != null) {
                OrderBackoff.failed(bus.dimension(), bus.pos(), targets.keySet(), now, net, plan.missing().keySet());
            }
            return new GolemNetwork.StartResult(GolemNetwork.StartType.MISSING, plan);
        }
        if (plan.steps().isEmpty()) {
            return new GolemNetwork.StartResult(GolemNetwork.StartType.NO_PATTERN, plan);
        }
        CraftingCpu cpu = freeCpu(net);
        if (cpu == null) {
            return new GolemNetwork.StartResult(GolemNetwork.StartType.NO_CPU, plan);
        }
        Map<ItemKey, Long> reserved = reserveAll(net, plan, cpu);
        if (reserved == null) {
            if (bus != null) {
                OrderBackoff.failed(bus.dimension(), bus.pos(), targets.keySet(), now, net, Set.of());
            }
            return new GolemNetwork.StartResult(GolemNetwork.StartType.RESERVE_FAILED, plan);
        }
        if (bus != null) {
            OrderBackoff.succeeded(bus.dimension(), bus.pos(), targets.keySet());
        }
        cpu.startJob(new CraftingJob(plan, reserved)
                .requestedBy(requester, bus)
                .onCore(net.core != null ? net.core.id() : null));
        return new GolemNetwork.StartResult(GolemNetwork.StartType.STARTED, plan);
    }

    /** Reserves every source material required by plan (all or nothing), rolling back on any race. */
    @Nullable
    private static Map<ItemKey, Long> reserveAll(GolemNetwork net, CraftingPlan plan, CraftingCpu cpu) {
        for (Map.Entry<ItemKey, Long> e : plan.fromStorage().entrySet()) {
            if (net.countOf(e.getKey()) < e.getValue()) {
                return null;
            }
        }
        // Liquid Cryo-Source goes last: it is made from Source and cannot be put back if something else fails
        List<Map.Entry<ItemKey, Long>> order = new ArrayList<>(plan.fromStorage().entrySet());
        order.sort(Comparator.comparing((Map.Entry<ItemKey, Long> e) -> Ingredients.isFluid(e.getKey())
                && CryoSource.is(Ingredients.fluid(e.getKey(), 1))));
        Map<ItemKey, Long> reserved = new LinkedHashMap<>();
        for (Map.Entry<ItemKey, Long> e : order) {
            long got = reserve(net, e.getKey(), e.getValue());
            if (got > 0) {
                reserved.merge(e.getKey(), got, Long::sum);
            }
            if (got < e.getValue()) {
                rollbackReserved(net, cpu, reserved);
                return null;
            }
        }
        return reserved;
    }

    /** Returns partially reserved ingredients to storage; drops bounded overflow items and preserves remaining items/fluids. */
    private static void rollbackReserved(GolemNetwork net, CraftingCpu cpu, Map<ItemKey, Long> reserved) {
        Level cpuLevel = cpu.cpuLevel();
        boolean useCpu = cpuLevel != null || net.contains(net.level, cpu.cpuPos());
        Level dropLevel = cpuLevel != null ? cpuLevel : (useCpu ? net.level : net.coreLevel);
        BlockPos dropPos = useCpu ? cpu.cpuPos() : net.corePos;
        Map<ItemKey, Long> unreturnedFluids = null;
        Map<ItemKey, Long> unreturnedItems = null;
        int droppedStacks = 0;
        for (Map.Entry<ItemKey, Long> r : reserved.entrySet()) {
            long leftover = giveBack(net, r.getKey(), r.getValue());
            if (leftover <= 0) {
                continue;
            }
            if (Ingredients.isFluid(r.getKey())) {
                if (!CraftingJob.isCryo(r.getKey())) {
                    if (unreturnedFluids == null) {
                        unreturnedFluids = new LinkedHashMap<>();
                    }
                    unreturnedFluids.merge(r.getKey(), leftover, Long::sum);
                }
            } else {
                if (dropLevel != null && dropPos != null && droppedStacks < CraftingJob.MAX_IMMEDIATE_DROP_STACKS) {
                    int maxStack = Math.max(1, r.getKey().stack().getMaxStackSize());
                    while (leftover > 0 && droppedStacks < CraftingJob.MAX_IMMEDIATE_DROP_STACKS) {
                        int chunk = (int) Math.min(leftover, maxStack);
                        CraftingCpus.dropStackEntity(dropLevel, dropPos.getX() + 0.5, dropPos.getY() + 1.0,
                                dropPos.getZ() + 0.5, r.getKey().toStack(chunk));
                        leftover -= chunk;
                        droppedStacks++;
                    }
                }
                if (leftover > 0) {
                    if (unreturnedItems == null) {
                        unreturnedItems = new LinkedHashMap<>();
                    }
                    unreturnedItems.merge(r.getKey(), leftover, Long::sum);
                }
            }
        }
        if ((unreturnedFluids != null && !unreturnedFluids.isEmpty())
                || (unreturnedItems != null && !unreturnedItems.isEmpty())) {
            preserveUnreturnedRefunds(net, dropLevel, dropPos, net.core != null ? net.core.id() : null,
                    unreturnedFluids, unreturnedItems);
        }
    }

    /** Routes unreturned non-cryo fluids into the owning Atlas Core's NBT or the world SavedData refund ledger. */
    static void preserveUnreturnedFluids(@Nullable GolemNetwork net, @Nullable Level level, @Nullable BlockPos pos,
                                         @Nullable UUID coreId, Map<ItemKey, Long> fluids) {
        preserveUnreturnedRefunds(net, level, pos, coreId, fluids, null);
    }

    /**
     * Routes unreturned non-cryo fluids and/or compact overflow items to their owning Atlas Core's NBT or
     * {@link FluidRefundStore}. When {@code coreId != null}, foreign adjacent cores are never granted ownership.
     */
    static void preserveUnreturnedRefunds(@Nullable GolemNetwork net, @Nullable Level level, @Nullable BlockPos pos,
                                          @Nullable UUID coreId, @Nullable Map<ItemKey, Long> fluids,
                                          @Nullable Map<ItemKey, Long> items) {
        Map<ItemKey, Long> nonCryo = null;
        if (fluids != null) {
            for (Map.Entry<ItemKey, Long> e : fluids.entrySet()) {
                if (e.getValue() > 0 && Ingredients.isFluid(e.getKey()) && !CraftingJob.isCryo(e.getKey())) {
                    if (nonCryo == null) {
                        nonCryo = new LinkedHashMap<>();
                    }
                    nonCryo.merge(e.getKey(), e.getValue(), Long::sum);
                }
            }
        }
        Map<ItemKey, Long> keptItems = null;
        if (items != null) {
            for (Map.Entry<ItemKey, Long> e : items.entrySet()) {
                if (e.getValue() > 0 && !Ingredients.isFluid(e.getKey())) {
                    if (keptItems == null) {
                        keptItems = new LinkedHashMap<>();
                    }
                    keptItems.merge(e.getKey(), e.getValue(), Long::sum);
                }
            }
        }
        if (nonCryo == null && keptItems == null) {
            return;
        }
        UUID effectiveCoreId = coreId;
        if (coreId != null && level instanceof ServerLevel sl && sl.getServer() != null) {
            effectiveCoreId = FluidRefundStore.resolveEffectiveOwner(sl.getServer(), coreId);
        }
        AtlasCoreBlockEntity targetCore = null;
        if (effectiveCoreId != null) {
            if (net != null && net.core != null && !net.core.isRemoved() && effectiveCoreId.equals(net.core.id())) {
                targetCore = net.core;
            } else {
                targetCore = AtlasCoreBlockEntity.findLive(effectiveCoreId);
            }
        } else {
            if (net != null && net.core != null && !net.core.isRemoved()) {
                targetCore = net.core;
            } else if (level != null && pos != null) {
                for (Direction d : GolemNetwork.DIRECTIONS) {
                    BlockPos n = pos.relative(d);
                    if (!level.isLoaded(n) || !(level.getBlockState(n).getBlock() instanceof GolemNode)) {
                        continue;
                    }
                    GolemNetwork adjacent = NetworkScanner.scan(level, n);
                    if (adjacent.core != null && !adjacent.core.isRemoved()) {
                        targetCore = adjacent.core;
                        break;
                    }
                }
            }
        }
        if (targetCore != null) {
            if (nonCryo != null) {
                targetCore.addPendingFluids(nonCryo);
            }
            if (keptItems != null) {
                targetCore.addPendingItems(keptItems);
            }
        } else if (level instanceof ServerLevel sl) {
            FluidRefundStore.record(sl, effectiveCoreId, pos, nonCryo, keptItems);
        }
    }

    /** Takes up to amount of an ingredient out of storage (items by count, fluids in mB); returns how much was taken. */
    private static long reserve(GolemNetwork net, ItemKey key, long amount) {
        long left = amount;
        boolean fluid = Ingredients.isFluid(key);
        while (left > 0) {
            int chunk = (int) Math.min(left, 1_000_000_000L);
            int got = fluid ? net.extractFluid(Ingredients.fluid(key, 1), chunk, false).getAmount()
                    : net.extractItem(key.stack(), chunk, false).getCount();
            if (got <= 0) {
                break;
            }
            left -= got;
        }
        return amount - left;
    }

    /** Puts an ingredient back into storage without voiding overflow; returns how much did not fit (Liquid Cryo-Source never fits). */
    static long giveBack(GolemNetwork net, ItemKey key, long amount) {
        long n = amount;
        while (n > 0) {
            int chunk = (int) Math.min(n, 1_000_000_000L);
            int stored = Ingredients.isFluid(key)
                    ? NetworkStorage.insertFluid(net, Ingredients.fluid(key, chunk), false, null, false)
                    : chunk - NetworkStorage.insertItem(net, key.toStack(chunk), false, null, false).getCount();
            n -= stored;
            if (stored < chunk) {
                break;
            }
        }
        return n;
    }

    static boolean providerBusy(GolemNetwork net, GlobalPos provider) {
        for (CraftingCpu cpu : net.cpus) {
            CraftingJob job = cpu.isRemoved() ? null : cpu.getJob();
            if (ownsJob(net, job) && job.hasInFlight(provider)) {
                return true;
            }
        }
        return false;
    }

    static boolean busCraftPending(GolemNetwork net, GlobalPos bus, ItemKey key) {
        for (CraftingCpu cpu : net.cpus) {
            CraftingJob job = cpu.isRemoved() ? null : cpu.getJob();
            if (job != null && bus.equals(job.requesterBus()) && job.targets().containsKey(key)) {
                return true;
            }
        }
        return false;
    }

    static int machineWants(GolemNetwork net, ItemKey key) {
        long n = 0;
        for (CraftingCpu cpu : net.cpus) {
            if (!cpu.isRemoved() && ownsJob(net, cpu.getJob())) {
                n += cpu.wants(key);
            }
        }
        return (int) Math.min(n, Integer.MAX_VALUE);
    }

    static ItemStack insertFromMachine(GolemNetwork net, ItemStack stack, @Nullable BlockPos skipTarget,
                                       @Nullable GlobalPos provider) {
        ItemStack rest = stack;
        if (provider != null && !rest.isEmpty()) {
            ItemKey key = ItemKey.of(rest);
            for (CraftingCpu cpu : net.cpus) {
                if (rest.isEmpty()) {
                    break;
                }
                CraftingJob job = cpu.isRemoved() ? null : cpu.getJob();
                long own = ownsJob(net, job) ? job.inFlightAmount(provider, key) : 0L;
                if (own > 0) {
                    int cap = (int) Math.min(rest.getCount(), own);
                    ItemStack leftover = cpu.absorb(rest.copyWithCount(cap), provider);
                    int taken = cap - leftover.getCount();
                    if (taken > 0) {
                        rest = rest.copyWithCount(rest.getCount() - taken);
                    }
                }
            }
        }
        for (CraftingCpu cpu : net.cpus) {
            if (rest.isEmpty()) {
                break;
            }
            if (!cpu.isRemoved() && ownsJob(net, cpu.getJob())) {
                rest = cpu.absorb(rest, provider);
            }
        }
        return net.insertItem(rest, false, skipTarget);
    }

    static int insertFluidFromMachine(GolemNetwork net, FluidStack fluid, @Nullable BlockPos skipTarget,
                                      @Nullable GlobalPos provider) {
        if (fluid.isEmpty()) {
            return 0;
        }
        int taken = 0;
        if (provider != null) {
            ItemKey key = Ingredients.fluidKey(fluid);
            for (CraftingCpu cpu : net.cpus) {
                if (taken >= fluid.getAmount()) {
                    break;
                }
                CraftingJob job = cpu.isRemoved() ? null : cpu.getJob();
                long own = ownsJob(net, job) ? job.inFlightAmount(provider, key) : 0L;
                if (own > 0) {
                    int cap = (int) Math.min(fluid.getAmount() - taken, own);
                    taken += cpu.absorbFluid(fluid.copyWithAmount(cap), provider);
                }
            }
        }
        for (CraftingCpu cpu : net.cpus) {
            if (taken >= fluid.getAmount()) {
                break;
            }
            if (!cpu.isRemoved() && ownsJob(net, cpu.getJob())) {
                taken += cpu.absorbFluid(fluid.copyWithAmount(fluid.getAmount() - taken), provider);
            }
        }
        return taken >= fluid.getAmount() ? taken
                : taken + net.insertFluid(fluid.copyWithAmount(fluid.getAmount() - taken), false, skipTarget);
    }
}
