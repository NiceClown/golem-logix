package com.golemlogix.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftingCpusStepBudgetTest {

    @Test
    void exactTotalsOverOneAndTwoSeconds() {
        int[] rates = {2, 4, 6, 8, 10, 14, 20, 28};
        for (int rate : rates) {
            CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
            int first20 = 0;
            int first40 = 0;
            for (int tick = 0; tick < 40; tick++) {
                int steps = budget.poll(rate);
                if (tick == 0) {
                    assertTrue(steps >= 1, "first tick must execute immediately for rate " + rate);
                }
                if (tick < 20) {
                    first20 += steps;
                }
                first40 += steps;
            }
            assertEquals(rate, first20, "exact 20-tick total for rate " + rate);
            assertEquals(rate * 2, first40, "exact 40-tick total for rate " + rate);
        }
    }

    @Test
    void resetRestoresFirstTickResponsiveness() {
        CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
        assertEquals(1, budget.poll(2));
        assertEquals(0, budget.poll(2));
        budget.reset();
        assertEquals(1, budget.poll(2));
    }

    @Test
    void nonPositiveRatesReturnZero() {
        CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
        assertEquals(0, budget.poll(0));
        assertEquals(0, budget.poll(-5));
        assertEquals(1, budget.poll(2));
    }

    @Test
    void superTickRate28AlternatesOneAndTwoStepsSmoothly() {
        CraftingCpus.StepBudget budget = new CraftingCpus.StepBudget();
        int ones = 0;
        int twos = 0;
        for (int tick = 0; tick < 20; tick++) {
            int steps = budget.poll(28);
            assertTrue(steps == 1 || steps == 2, "expected 1 or 2 steps, got " + steps);
            if (steps == 1) {
                ones++;
            } else {
                twos++;
            }
        }
        assertEquals(12, ones);
        assertEquals(8, twos);
    }
}
