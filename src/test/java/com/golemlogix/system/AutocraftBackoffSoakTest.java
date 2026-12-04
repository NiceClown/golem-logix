package com.golemlogix.system;

import com.golemlogix.crafting.CraftingPlanner;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pure-JVM unit tests for P0-3 OrderBackoff exponential decay, unrelated-traffic immunity, and CraftingPlanner auto caps.
 * Full 20 Export Bus + 5 Stock Requester + cyclic recipe soak runs in PerfStressGameTests.autocraftBackoffSoak.
 */
class AutocraftBackoffSoakTest {

    @Test
    void plannerAutoBudgetsAreBounded() {
        assertEquals(2048, CraftingPlanner.MAX_AUTO_PLAN_NODES);
        assertEquals(5_000_000L, CraftingPlanner.MAX_AUTO_PLAN_NANOS);
    }

    @Test
    void backoffDoublesExponentiallyUpToMaxWaitAndOnlyShortensWhenMissingIngredientArrives() {
        int w1 = OrderBackoff.nextWaitTicks(0);
        int w2 = OrderBackoff.nextWaitTicks(w1);
        int w3 = OrderBackoff.nextWaitTicks(w2);
        int w4 = OrderBackoff.nextWaitTicks(w3);
        int w5 = OrderBackoff.nextWaitTicks(w4);
        int w6 = OrderBackoff.nextWaitTicks(w5);

        assertEquals(20, w1);
        assertEquals(40, w2);
        assertEquals(80, w3);
        assertEquals(160, w4);
        assertEquals(320, w5);
        assertEquals(600, w6);

        // Unrelated traffic does NOT shorten wait
        assertEquals(600, OrderBackoff.effectiveWaitTicks(w6, false));
        assertEquals(80, OrderBackoff.effectiveWaitTicks(w3, false));
        // Actual missing ingredient arrival shortens long waits to AFTER_CHANGE (40t)
        assertEquals(40, OrderBackoff.effectiveWaitTicks(w6, true));
        assertEquals(40, OrderBackoff.effectiveWaitTicks(w3, true));
        assertEquals(20, OrderBackoff.effectiveWaitTicks(w1, true));
    }
}
