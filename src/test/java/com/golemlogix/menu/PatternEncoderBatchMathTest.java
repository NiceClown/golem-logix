package com.golemlogix.menu;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatternEncoderBatchMathTest {

    @Test
    void multiplyBoundsEnforceMaxWithoutOverflow() {
        assertTrue(PatternBatchMath.canMultiplyAmount(1, PatternBatchMath.MAX_ITEM_GHOST));
        assertTrue(PatternBatchMath.canMultiplyAmount(49, PatternBatchMath.MAX_ITEM_GHOST));
        assertFalse(PatternBatchMath.canMultiplyAmount(50, PatternBatchMath.MAX_ITEM_GHOST));
        assertFalse(PatternBatchMath.canMultiplyAmount(99, PatternBatchMath.MAX_ITEM_GHOST));
        assertFalse(PatternBatchMath.canMultiplyAmount(0, PatternBatchMath.MAX_ITEM_GHOST));
        assertFalse(PatternBatchMath.canMultiplyAmount(-4, PatternBatchMath.MAX_ITEM_GHOST));
        assertFalse(PatternBatchMath.canMultiplyAmount(Integer.MAX_VALUE, Integer.MAX_VALUE));

        assertTrue(PatternBatchMath.canMultiplySlot(true, 250));
        assertTrue(PatternBatchMath.canMultiplySlot(true, 500_000));
        assertFalse(PatternBatchMath.canMultiplySlot(true, 500_001));
        assertFalse(PatternBatchMath.canMultiplySlot(true, 1_000_000));
    }

    @Test
    void divideBoundsRequireEvenAtLeastTwo() {
        assertFalse(PatternBatchMath.canDivideAmount(-2));
        assertFalse(PatternBatchMath.canDivideAmount(0));
        assertFalse(PatternBatchMath.canDivideAmount(1));
        assertTrue(PatternBatchMath.canDivideAmount(2));
        assertFalse(PatternBatchMath.canDivideAmount(3));
        assertTrue(PatternBatchMath.canDivideAmount(98));
        assertFalse(PatternBatchMath.canDivideAmount(99));
        assertTrue(PatternBatchMath.canDivideAmount(250));
        assertFalse(PatternBatchMath.canDivideAmount(125));
        assertTrue(PatternBatchMath.canDivideAmount(1_000_000));
    }

    @Test
    void atomicBatchScalingRejectsAnySingleSlotFailure() {
        assertTrue(PatternBatchMath.canScaleBatch(true, true, true, true,
                new int[]{3, 500, 2, 250}, new boolean[]{false, true, false, true}));
        assertFalse(PatternBatchMath.canScaleBatch(false, true, true, true,
                new int[]{3, 500, 2, 250}, new boolean[]{false, true, false, true}));
        assertTrue(PatternBatchMath.canScaleBatch(false, true, true, true,
                new int[]{6, 1000, 4, 500}, new boolean[]{false, true, false, true}));
        // Overflowing single item blocks entire batch
        assertFalse(PatternBatchMath.canScaleBatch(true, true, true, true,
                new int[]{50, 500, 2}, new boolean[]{false, true, false}));
        // Overflowing single fluid blocks entire batch
        assertFalse(PatternBatchMath.canScaleBatch(true, true, true, true,
                new int[]{2, 500_001, 2}, new boolean[]{false, true, false}));
        // Odd fluid blocks entire /2 batch
        assertFalse(PatternBatchMath.canScaleBatch(false, true, true, true,
                new int[]{4, 125, 2}, new boolean[]{false, true, false}));
        // Non-processing mode or missing input/output always rejected
        assertFalse(PatternBatchMath.canScaleBatch(true, false, true, true,
                new int[]{2, 2}, new boolean[]{false, false}));
        assertFalse(PatternBatchMath.canScaleBatch(true, true, false, true,
                new int[]{2}, new boolean[]{false}));
        assertFalse(PatternBatchMath.canScaleBatch(true, true, true, false,
                new int[]{2}, new boolean[]{false}));
    }
}
