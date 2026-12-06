package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LogicalManaReceiverMathTest {

    @Test
    void rateScalingHardCapsAtFourCoprocessors() {
        assertEquals(30, LogicalManaReceiverMath.ratePerSecond(30, 30, 0));
        assertEquals(60, LogicalManaReceiverMath.ratePerSecond(30, 30, 1));
        assertEquals(90, LogicalManaReceiverMath.ratePerSecond(30, 30, 2));
        assertEquals(120, LogicalManaReceiverMath.ratePerSecond(30, 30, 3));
        assertEquals(150, LogicalManaReceiverMath.ratePerSecond(30, 30, 4));
        assertEquals(150, LogicalManaReceiverMath.ratePerSecond(30, 30, 5), "must hard-cap at 4 coprocessors");
        assertEquals(150, LogicalManaReceiverMath.ratePerSecond(30, 30, 28), "must hard-cap at 4 coprocessors");
        assertEquals(30, LogicalManaReceiverMath.ratePerSecond(30, 30, -3), "negative counts clamp to 0");
    }

    @Test
    void batchCapMatchesHalfSecondCadence() {
        assertEquals(15, LogicalManaReceiverMath.batchCap(30, 10));
        assertEquals(30, LogicalManaReceiverMath.batchCap(60, 10));
        assertEquals(45, LogicalManaReceiverMath.batchCap(90, 10));
        assertEquals(60, LogicalManaReceiverMath.batchCap(120, 10));
        assertEquals(75, LogicalManaReceiverMath.batchCap(150, 10));
    }

    @Test
    void conversionPreservesRemainderLosslessly() {
        // Basic Mana Spreader burst = 160 Mana -> 6 Source (150 Mana) + 10 Mana remainder
        int stored = 160;
        int produced1 = LogicalManaReceiverMath.convertibleSource(stored, 25, 15);
        assertEquals(6, produced1);
        stored = LogicalManaReceiverMath.remainingMana(stored, produced1, 25);
        assertEquals(10, stored);

        // Next 160 Mana burst -> 170 Mana -> 6 Source (150 Mana) + 20 Mana remainder
        stored = LogicalManaReceiverMath.clampReceiveMana(stored, 160, 10_000);
        int produced2 = LogicalManaReceiverMath.convertibleSource(stored, 25, 15);
        assertEquals(6, produced2);
        stored = LogicalManaReceiverMath.remainingMana(stored, produced2, 25);
        assertEquals(20, stored);

        // 5 more Mana completes 1 Source with 0 loss
        stored = LogicalManaReceiverMath.clampReceiveMana(stored, 5, 10_000);
        int produced3 = LogicalManaReceiverMath.convertibleSource(stored, 25, 15);
        assertEquals(1, produced3);
        stored = LogicalManaReceiverMath.remainingMana(stored, produced3, 25);
        assertEquals(0, stored);
    }

    @Test
    void bufferClampingAvailableSpaceAndComparator() {
        assertEquals(10_000, LogicalManaReceiverMath.clampReceiveMana(9_500, 1_280, 10_000));
        assertEquals(10_000, LogicalManaReceiverMath.clampReceiveMana(10_000, Integer.MAX_VALUE, 10_000));
        assertEquals(0, LogicalManaReceiverMath.clampReceiveMana(100, -500, 10_000));

        assertEquals(2_500, LogicalManaReceiverMath.availableSpaceForMana(7_500, 10_000, true));
        assertEquals(0, LogicalManaReceiverMath.availableSpaceForMana(7_500, 10_000, false));
        assertEquals(0, LogicalManaReceiverMath.availableSpaceForMana(10_000, 10_000, true));

        assertEquals(0, LogicalManaReceiverMath.comparatorSignal(0, 10_000));
        assertEquals(1, LogicalManaReceiverMath.comparatorSignal(1, 10_000));
        assertEquals(8, LogicalManaReceiverMath.comparatorSignal(5_000, 10_000));
        assertEquals(15, LogicalManaReceiverMath.comparatorSignal(10_000, 10_000));
    }
}
