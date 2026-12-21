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

    @Test
    void wheelKeepStepsItemsAndUnstackableBucketsAndFluids() {
        // Items: normal wheel +/- 1 down to 0 (Off); Shift+wheel +/- stack (or 10 for maxStack=1 buckets)
        assertEquals(1, SlotAmountHelper.wheelKeepStep(0, 1, false, false, 64));
        assertEquals(2, SlotAmountHelper.wheelKeepStep(1, 1, false, false, 64));
        assertEquals(0, SlotAmountHelper.wheelKeepStep(1, -1, false, false, 64));
        assertEquals(0, SlotAmountHelper.wheelKeepStep(0, -1, false, false, 64));

        assertEquals(64, SlotAmountHelper.wheelKeepStep(0, 1, false, true, 64));
        assertEquals(64, SlotAmountHelper.wheelKeepStep(1, 1, false, true, 64));
        assertEquals(128, SlotAmountHelper.wheelKeepStep(64, 1, false, true, 64));
        assertEquals(0, SlotAmountHelper.wheelKeepStep(64, -1, false, true, 64));
        assertEquals(16, SlotAmountHelper.wheelKeepStep(0, 1, false, true, 16));
        assertEquals(10, SlotAmountHelper.wheelKeepStep(0, 1, false, true, 1));

        // Fluids: normal wheel +/- 1000 mB (1B); Shift+wheel +/- 10000 mB (10B)
        assertEquals(1000, SlotAmountHelper.wheelKeepStep(0, 1, true, false, 1));
        assertEquals(2000, SlotAmountHelper.wheelKeepStep(1000, 1, true, false, 1));
        assertEquals(0, SlotAmountHelper.wheelKeepStep(1000, -1, true, false, 1));
        assertEquals(10_000, SlotAmountHelper.wheelKeepStep(0, 1, true, true, 1));
        assertEquals(0, SlotAmountHelper.wheelKeepStep(5_000, -1, true, true, 1));

        // Manometer threshold lower bound (min = 1): steps cleanly around 100 and never drops below 1
        assertEquals(101, SlotAmountHelper.wheelKeepStep(100, 1, false, false, 64, 1));
        assertEquals(99, SlotAmountHelper.wheelKeepStep(100, -1, false, false, 64, 1));
        assertEquals(1, SlotAmountHelper.wheelKeepStep(1, -1, false, false, 64, 1));
        assertEquals(1, SlotAmountHelper.wheelKeepStep(1, -1, false, true, 64, 1));
    }

    @Test
    void tenDigitAmountsAndInvalidFallbackAndNonRepeatingPresets() {
        assertEquals(10_000_000, SlotAmountHelper.parseAmount("10000000", true, -1));
        assertEquals(Integer.MAX_VALUE, SlotAmountHelper.parseAmount("2147483647", true, -1));
        assertEquals(10_000_000, SlotAmountHelper.parseAmount("10000B", true, -1));
        assertEquals(Integer.MAX_VALUE, SlotAmountHelper.parseAmount("3000000B", true, -1));
        assertEquals(0, SlotAmountHelper.parseAmount("0", true, -1));

        // Empty or unparseable text preserves fallback rather than silently writing 0
        assertEquals(-1, SlotAmountHelper.parseAmount("", true, -1));
        assertEquals(-1, SlotAmountHelper.parseAmount("B", true, -1));
        assertEquals(10_000_000, SlotAmountHelper.parseAmount("", true, 10_000_000));

        // Stack-1 items (buckets, tools) never repeat "1" across adjacent preset buttons
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{0, 1, 4, 16, 64}, SlotAmountHelper.itemKeepPresets(1));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{0, 4, 16, 64, 256}, SlotAmountHelper.itemKeepPresets(16));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{0, 16, 64, 256, 1024}, SlotAmountHelper.itemKeepPresets(64));

        // Stock Manometer threshold presets are strictly >= 1 with zero duplicate adjacent values
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{1, 4, 16, 64, 256}, SlotAmountHelper.itemThresholdPresets(1));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{1, 4, 16, 64, 256}, SlotAmountHelper.itemThresholdPresets(16));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{1, 16, 64, 256, 1024}, SlotAmountHelper.itemThresholdPresets(64));
    }
}
