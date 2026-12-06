package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicalManaReceiverMathTest {

    @Test
    void coprocessorScalingRespectsHardCapAtFour() {
        assertEquals(30, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 0));
        assertEquals(60, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 1));
        assertEquals(90, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 2));
        assertEquals(120, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 3));
        assertEquals(150, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 4));
        // Hard cap: > 4 stays 150, negative clamps to 0
        assertEquals(150, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 8));
        assertEquals(150, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, 28));
        assertEquals(30, LogicalManaReceiverMath.maxSourcePerSecond(30, 30, -3));
    }

    @Test
    void batchLimitMatchesHalfSecondCadence() {
        assertEquals(15, LogicalManaReceiverMath.batchSourceLimit(30, 10));
        assertEquals(30, LogicalManaReceiverMath.batchSourceLimit(60, 10));
        assertEquals(75, LogicalManaReceiverMath.batchSourceLimit(150, 10));
        assertEquals(1, LogicalManaReceiverMath.batchSourceLimit(1, 10));
    }

    @Test
    void conversionPreservesSubUnitRemainderLosslessly() {
        // 1024 Mana at 25:1 -> 40 Source (1000 Mana consumed), 24 Mana left untouched
        LogicalManaReceiverMath.ConversionStep step1 = LogicalManaReceiverMath.computeStep(1024, 25, 75, 1000);
        assertEquals(40, step1.sourceProduced());
        assertEquals(1000, step1.manaConsumed());
        assertEquals(24, step1.remainingMana());

        // Adding 1 Mana reaches 25 -> yields 1 Source with 0 remainder
        LogicalManaReceiverMath.ConversionStep step2 = LogicalManaReceiverMath.computeStep(step1.remainingMana() + 1, 25, 75, 1000);
        assertEquals(1, step2.sourceProduced());
        assertEquals(25, step2.manaConsumed());
        assertEquals(0, step2.remainingMana());
    }

    @Test
    void conversionHonorsBatchCapAndJarRoom() {
        // 10,000 Mana available (400 Source), base batch cap 15 Source/10t
        LogicalManaReceiverMath.ConversionStep byBatch = LogicalManaReceiverMath.computeStep(10000, 25, 15, 1000);
        assertEquals(15, byBatch.sourceProduced());
        assertEquals(375, byBatch.manaConsumed());
        assertEquals(9625, byBatch.remainingMana());

        // Jar only has room for 6 Source
        LogicalManaReceiverMath.ConversionStep byRoom = LogicalManaReceiverMath.computeStep(10000, 25, 75, 6);
        assertEquals(6, byRoom.sourceProduced());
        assertEquals(150, byRoom.manaConsumed());
        assertEquals(9850, byRoom.remainingMana());

        // Full jar -> 0 consumed
        LogicalManaReceiverMath.ConversionStep noRoom = LogicalManaReceiverMath.computeStep(10000, 25, 75, 0);
        assertEquals(0, noRoom.sourceProduced());
        assertEquals(0, noRoom.manaConsumed());
        assertEquals(10000, noRoom.remainingMana());
    }

    @Test
    void bufferClampingBackpressureAndComparator() {
        assertEquals(10000, LogicalManaReceiverMath.acceptMana(9500, 10000, 1280));
        assertEquals(10000, LogicalManaReceiverMath.acceptMana(5000, 10000, Integer.MAX_VALUE));
        assertEquals(0, LogicalManaReceiverMath.acceptMana(100, 10000, -500));

        assertFalse(LogicalManaReceiverMath.isFull(9999, 10000, false, true));
        assertTrue(LogicalManaReceiverMath.isFull(10000, 10000, false, true));
        assertTrue(LogicalManaReceiverMath.isFull(0, 10000, true, true));
        assertTrue(LogicalManaReceiverMath.isFull(0, 10000, false, false));

        assertEquals(4000, LogicalManaReceiverMath.availableManaSpace(6000, 10000, false, true));
        assertEquals(0, LogicalManaReceiverMath.availableManaSpace(6000, 10000, true, true));
        assertEquals(0, LogicalManaReceiverMath.availableManaSpace(6000, 10000, false, false));

        assertEquals(0, LogicalManaReceiverMath.comparatorSignal(0, 10000));
        assertEquals(1, LogicalManaReceiverMath.comparatorSignal(1, 10000));
        assertEquals(8, LogicalManaReceiverMath.comparatorSignal(5000, 10000));
        assertEquals(15, LogicalManaReceiverMath.comparatorSignal(10000, 10000));
    }
}
