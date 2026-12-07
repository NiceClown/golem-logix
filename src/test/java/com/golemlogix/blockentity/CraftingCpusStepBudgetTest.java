package com.golemlogix.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftingCpusStepBudgetTest {
    private static final int[] RATES = {2, 4, 6, 8, 10, 14, 20, 28};

    @Test
    void exactStepTotalsOverTwentyAndFortyTicks() {
        for (int rate : RATES) {
            CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
            int steps20 = 0;
            for (int t = 0; t < CraftingCpus.TICKS_PER_SECOND; t++) {
                steps20 += budget.poll(rate);
            }
            assertEquals(rate, steps20, "20-tick total for " + rate + " crafts/s");

            int steps40 = steps20;
            for (int t = 0; t < CraftingCpus.TICKS_PER_SECOND; t++) {
                steps40 += budget.poll(rate);
            }
            assertEquals(rate * 2, steps40, "40-tick total for " + rate + " crafts/s");
        }
    }

    @Test
    void firesImmediatelyOnFirstTickAndAfterReset() {
        for (int rate : RATES) {
            CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
            int first = budget.poll(rate);
            assertTrue(first >= 1, "first tick should fire for rate " + rate);

            // Advance a tick where slow rates would normally return 0, then reset
            budget.poll(rate);
            budget.reset();

            int afterReset = budget.poll(rate);
            assertEquals(first, afterReset, "reset should restore first-tick responsiveness for rate " + rate);
        }
    }

    @Test
    void nonPositiveRateReturnsZero() {
        CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
        assertEquals(0, budget.poll(0));
        assertEquals(0, budget.poll(-5));
        assertEquals(1, budget.poll(2));
    }
}
