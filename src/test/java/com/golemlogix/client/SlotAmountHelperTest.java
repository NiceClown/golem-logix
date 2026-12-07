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
}
