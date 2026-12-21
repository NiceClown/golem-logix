package com.golemlogix.client;

import com.golemlogix.client.SlotAmountHelper.AmountMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlotAmountHelperTest {
    @Test
    void itemStepsFromOneSnapToDeltaWhenDeltaGreaterThanOne() {
        assertEquals(2, AmountMath.stepAmount(1, 1, false, 1, 9_999_999));
        assertEquals(10, AmountMath.stepAmount(1, 10, false, 1, 9_999_999));
        assertEquals(64, AmountMath.stepAmount(1, 64, false, 1, 9_999_999));
    }

    @Test
    void itemStepsFromOtherValuesAddNormally() {
        assertEquals(12, AmountMath.stepAmount(2, 10, false, 1, 9_999_999));
        assertEquals(66, AmountMath.stepAmount(2, 64, false, 1, 9_999_999));
        assertEquals(10, AmountMath.stepAmount(0, 10, false, 0, Integer.MAX_VALUE));
        assertEquals(64, AmountMath.stepAmount(0, 64, false, 0, Integer.MAX_VALUE));
    }

    @Test
    void negativeStepsAndClamping() {
        assertEquals(1, AmountMath.stepAmount(10, -64, false, 1, 9_999_999));
        assertEquals(0, AmountMath.stepAmount(10, -64, false, 0, Integer.MAX_VALUE));
        assertEquals(54, AmountMath.stepAmount(64, -10, false, 1, 9_999_999));
        assertEquals(16, AmountMath.stepAmount(1, 64, false, 1, 16));
        assertEquals(99, AmountMath.stepAmount(90, 64, false, 1, 99));
        assertEquals(Integer.MAX_VALUE, AmountMath.stepAmount(Integer.MAX_VALUE, 64, false, 0, Integer.MAX_VALUE));
    }

    @Test
    void fluidStepsNeverSnapFromOneAndAddNormally() {
        assertEquals(2000, AmountMath.stepAmount(1000, 1000, true, 1, 9_999_999));
        assertEquals(1001, AmountMath.stepAmount(1, 1000, true, 1, 9_999_999));
        assertEquals(1, AmountMath.stepAmount(100, -1000, true, 1, 256_000));
        assertEquals(256_000, AmountMath.stepAmount(250_000, 10_000, true, 1, 256_000));
    }

    @Test
    void wheelKeepStepsItemsAndUnstackableBucketsAndFluids() {
        assertEquals(1, AmountMath.wheelKeepStep(0, 1, false, false, 64));
        assertEquals(2, AmountMath.wheelKeepStep(1, 1, false, false, 64));
        assertEquals(0, AmountMath.wheelKeepStep(1, -1, false, false, 64));
        assertEquals(0, AmountMath.wheelKeepStep(0, -1, false, false, 64));

        assertEquals(64, AmountMath.wheelKeepStep(0, 1, false, true, 64));
        assertEquals(64, AmountMath.wheelKeepStep(1, 1, false, true, 64));
        assertEquals(128, AmountMath.wheelKeepStep(64, 1, false, true, 64));
        assertEquals(0, AmountMath.wheelKeepStep(64, -1, false, true, 64));
        assertEquals(16, AmountMath.wheelKeepStep(0, 1, false, true, 16));
        assertEquals(10, AmountMath.wheelKeepStep(0, 1, false, true, 1));

        assertEquals(1000, AmountMath.wheelKeepStep(0, 1, true, false, 1));
        assertEquals(2000, AmountMath.wheelKeepStep(1000, 1, true, false, 1));
        assertEquals(0, AmountMath.wheelKeepStep(1000, -1, true, false, 1));
        assertEquals(10_000, AmountMath.wheelKeepStep(0, 1, true, true, 1));
        assertEquals(0, AmountMath.wheelKeepStep(5_000, -1, true, true, 1));

        // Manometer threshold lower bound (min = 1): steps cleanly around 100 and never drops below 1
        assertEquals(101, AmountMath.wheelKeepStep(100, 1, false, false, 64, 1));
        assertEquals(99, AmountMath.wheelKeepStep(100, -1, false, false, 64, 1));
        assertEquals(1, AmountMath.wheelKeepStep(1, -1, false, false, 64, 1));
        assertEquals(1, AmountMath.wheelKeepStep(1, -1, false, true, 64, 1));
    }

    @Test
    void tenDigitAmountsAndInvalidFallbackAndNonRepeatingPresets() {
        assertEquals(10_000_000, AmountMath.parseAmount("10000000", true, -1));
        assertEquals(Integer.MAX_VALUE, AmountMath.parseAmount("2147483647", true, -1));
        assertEquals(10_000_000, AmountMath.parseAmount("10000B", true, -1));
        assertEquals(Integer.MAX_VALUE, AmountMath.parseAmount("3000000B", true, -1));
        assertEquals(0, AmountMath.parseAmount("0", true, -1));

        assertEquals(-1, AmountMath.parseAmount("", true, -1));
        assertEquals(-1, AmountMath.parseAmount("B", true, -1));
        assertEquals(10_000_000, AmountMath.parseAmount("", true, 10_000_000));

        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{0, 1, 4, 16, 64}, AmountMath.itemKeepPresets(1));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{0, 4, 16, 64, 256}, AmountMath.itemKeepPresets(16));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{0, 16, 64, 256, 1024}, AmountMath.itemKeepPresets(64));

        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{1, 4, 16, 64, 256}, AmountMath.itemThresholdPresets(1));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{1, 4, 16, 64, 256}, AmountMath.itemThresholdPresets(16));
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                new int[]{1, 16, 64, 256, 1024}, AmountMath.itemThresholdPresets(64));
    }
}
