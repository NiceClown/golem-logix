package com.golemlogix.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlotAmountHelperTest {

    @Test
    void itemStepsFromOneJumpToStepSizeExceptPlusOne() {
        assertEquals(2, SlotAmountHelper.stepAmount(1, 1, false, 1, 9_999_999));
        assertEquals(10, SlotAmountHelper.stepAmount(1, 10, false, 1, 9_999_999));
        assertEquals(64, SlotAmountHelper.stepAmount(1, 64, false, 1, 9_999_999));
    }

    @Test
    void itemStepsFromOtherValuesAddNormally() {
        assertEquals(12, SlotAmountHelper.stepAmount(2, 10, false, 1, 9_999_999));
        assertEquals(66, SlotAmountHelper.stepAmount(2, 64, false, 1, 9_999_999));
        assertEquals(10, SlotAmountHelper.stepAmount(0, 10, false, 0, Integer.MAX_VALUE));
        assertEquals(64, SlotAmountHelper.stepAmount(0, 64, false, 0, Integer.MAX_VALUE));
    }

    @Test
    void negativeStepsAndClamping() {
        assertEquals(54, SlotAmountHelper.stepAmount(64, -10, false, 1, 9_999_999));
        assertEquals(1, SlotAmountHelper.stepAmount(1, -10, false, 1, 9_999_999));
        assertEquals(0, SlotAmountHelper.stepAmount(10, -64, false, 0, Integer.MAX_VALUE));
        assertEquals(99, SlotAmountHelper.stepAmount(64, 64, false, 1, 99));
        assertEquals(Integer.MAX_VALUE, SlotAmountHelper.stepAmount(Integer.MAX_VALUE, 64, false, 0, Integer.MAX_VALUE));
    }

    @Test
    void fluidStepsAlwaysAddNormally() {
        assertEquals(2000, SlotAmountHelper.stepAmount(1000, 1000, true, 1, 9_999_999));
        assertEquals(1001, SlotAmountHelper.stepAmount(1, 1000, true, 1, 9_999_999));
        assertEquals(1, SlotAmountHelper.stepAmount(1000, -10_000, true, 1, 9_999_999));
    }
}
