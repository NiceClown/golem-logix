package com.golemlogix.system;

import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Automatic orders that fail for lack of ingredients (or reservation races) wait exponentially before being planned again:
 * 1 second, then 2, 4 and so on up to 30. Only when one of the failed plan's missing ingredients enters the network
 * (or a disk/topology bulk change happens) does the wait shorten to 2 seconds; unrelated network traffic does not defeat backoff.
 */
public final class OrderBackoff {
    public static final int FIRST = 20, MAX = 600, AFTER_CHANGE = 40;
    private static final int PRUNE_AT = 4096;

    private record Order(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets) {
    }

    private static final class Wait {
        long failedAt;
        int ticks = FIRST;
        long epoch;
        long bulkEpoch;
        long diskEpoch;
        @Nullable
        Set<Item> missingItems;
        @Nullable
        Set<Fluid> missingFluids;
        boolean missingCryo;
        /** True if this failure had specific missing ingredients recorded; false for RESERVE_FAILED or planner cap aborts. */
        boolean trackIngredients;
    }

    private static final Map<Order, Wait> WAITS = new HashMap<>();

    private OrderBackoff() {
    }

    /** Legacy epoch-only check (kept for backwards compatibility / direct callers). */
    public static boolean waiting(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets, long now, long epoch) {
        Wait w = WAITS.get(new Order(dimension, device, targets));
        if (w == null) {
            return false;
        }
        long pause = w.epoch == epoch ? w.ticks : Math.min(w.ticks, AFTER_CHANGE);
        return now >= w.failedAt && now - w.failedAt < pause;
    }

    /** Ingredient-aware check: shortens wait to 2s only if a recorded missing ingredient entered the network or a bulk/disk change happened. */
    public static boolean waiting(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets, long now, GolemNetwork net) {
        Wait w = WAITS.get(new Order(dimension, device, targets));
        if (w == null) {
            return false;
        }
        long pause = relevantChange(w, net) ? Math.min(w.ticks, AFTER_CHANGE) : w.ticks;
        return now >= w.failedAt && now - w.failedAt < pause;
    }

    private static boolean relevantChange(Wait w, GolemNetwork net) {
        if (!w.trackIngredients) {
            return false;
        }
        long curDisk = coreDiskEpoch(net);
        if (curDisk != w.diskEpoch || net.bulkInsertEpoch() != w.bulkEpoch) {
            return true;
        }
        if (net.networkEpoch() == w.epoch) {
            return false;
        }
        if (w.missingItems != null) {
            for (Item item : w.missingItems) {
                if (net.itemInsertEpoch(item) > w.epoch) {
                    return true;
                }
            }
        }
        if (w.missingFluids != null) {
            for (Fluid fluid : w.missingFluids) {
                if (net.fluidInsertEpoch(fluid) > w.epoch) {
                    return true;
                }
            }
        }
        return w.missingCryo && net.networkEpoch() != w.epoch;
    }

    public static void failed(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets, long now, long epoch) {
        Wait w = recordFailure(dimension, device, targets, now, epoch);
        w.bulkEpoch = 0L;
        w.diskEpoch = 0L;
        w.missingItems = null;
        w.missingFluids = null;
        w.missingCryo = false;
        w.trackIngredients = false;
    }

    /** Records a failure along with the missing keys from the failed plan (empty set for RESERVE_FAILED / cap aborts). */
    public static void failed(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets,
                              long now, GolemNetwork net, Set<ItemKey> missingKeys) {
        Wait w = recordFailure(dimension, device, targets, now, net.networkEpoch());
        w.bulkEpoch = net.bulkInsertEpoch();
        w.diskEpoch = coreDiskEpoch(net);
        w.missingItems = null;
        w.missingFluids = null;
        w.missingCryo = false;
        if (missingKeys.isEmpty()) {
            w.trackIngredients = false;
            return;
        }
        w.trackIngredients = true;
        for (ItemKey k : missingKeys) {
            if (Ingredients.isFluid(k)) {
                var fs = Ingredients.fluid(k, 1);
                if (CryoSource.is(fs)) {
                    w.missingCryo = true;
                } else if (!fs.isEmpty()) {
                    if (w.missingFluids == null) {
                        w.missingFluids = new HashSet<>(2);
                    }
                    w.missingFluids.add(fs.getFluid());
                }
            } else if (!k.stack().isEmpty()) {
                if (w.missingItems == null) {
                    w.missingItems = new HashSet<>(4);
                }
                w.missingItems.add(k.stack().getItem());
            }
        }
    }

    private static Wait recordFailure(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets, long now, long epoch) {
        if (WAITS.size() >= PRUNE_AT) {
            WAITS.values().removeIf(w -> now - w.failedAt > 2L * MAX || now < w.failedAt);
        }
        Order order = new Order(dimension, device.immutable(), Set.copyOf(targets));
        Wait w = WAITS.get(order);
        if (w == null) {
            w = new Wait();
            WAITS.put(order, w);
        } else {
            w.ticks = Math.min(MAX, w.ticks * 2);
        }
        w.failedAt = now;
        w.epoch = epoch;
        return w;
    }

    private static long coreDiskEpoch(GolemNetwork net) {
        AtlasCoreBlockEntity core = net.core();
        return core != null ? core.diskEpoch() : 0L;
    }

    public static void succeeded(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets) {
        if (!WAITS.isEmpty()) {
            WAITS.remove(new Order(dimension, device, targets));
        }
    }

    /** Current backoff pause duration in ticks for diagnostics/tests, or 0 if not backed off. */
    public static int currentWaitTicks(ResourceKey<Level> dimension, BlockPos device, Set<ItemKey> targets) {
        Wait w = WAITS.get(new Order(dimension, device, targets));
        return w == null ? 0 : w.ticks;
    }

    /** Pure-Java next backoff wait duration (20 -> 40 -> 80 -> 160 -> 320 -> 600t). */
    public static int nextWaitTicks(int previousTicks) {
        return previousTicks <= 0 ? FIRST : Math.min(MAX, previousTicks * 2);
    }

    /** Pure-Java effective wait duration given whether a missing ingredient entered the network. */
    public static int effectiveWaitTicks(int waitTicks, boolean missingIngredientArrived) {
        return missingIngredientArrived ? Math.min(waitTicks, AFTER_CHANGE) : waitTicks;
    }

    /** The server stopped. */
    public static void forget() {
        WAITS.clear();
    }
}
