package com.golemlogix.system;

/**
 * Pure-Java conversion, buffer, and upgrade scaling math for the Logical Mana Receiver (unit-testable without Minecraft bootstrap).
 */
public final class LogicalManaReceiverMath {
    public static final int PERIOD_TICKS = 10;
    public static final int MAX_SPEED_UPGRADES = 4;

    public record ConversionStep(int sourceProduced, int manaConsumed, int remainingMana) {
    }

    private LogicalManaReceiverMath() {
    }

    /** Maximum Cryo-Source/s converted at the given Compressed Co-Processor count (clamped to 0..4). */
    public static int maxSourcePerSecond(int basePerSec, int bonusPerSec, int speedUpgrades) {
        int clamped = Math.clamp(speedUpgrades, 0, MAX_SPEED_UPGRADES);
        return Math.max(1, basePerSec) + Math.max(0, bonusPerSec) * clamped;
    }

    /** Maximum Cryo-Source produced during a single conversion cycle of {@code periodTicks}. */
    public static int batchSourceLimit(int ratePerSec, int periodTicks) {
        long scaled = ((long) Math.max(1, ratePerSec) * Math.max(1, periodTicks)) / 20L;
        return (int) Math.clamp(scaled, 1L, Integer.MAX_VALUE);
    }

    /**
     * Computes one lossless integer Mana-to-Source conversion step. Any remainder smaller than {@code manaPerSource}
     * stays untouched in {@code remainingMana}.
     */
    public static ConversionStep computeStep(int storedMana, int manaPerSource, int batchMaxSource, int availableJarRoom) {
        int safeStored = Math.max(0, storedMana);
        int safeRatio = Math.max(1, manaPerSource);
        int safeBatch = Math.max(0, batchMaxSource);
        int safeRoom = Math.max(0, availableJarRoom);
        int convertible = safeStored / safeRatio;
        int produced = Math.min(Math.min(safeBatch, convertible), safeRoom);
        int consumed = produced * safeRatio;
        return new ConversionStep(produced, consumed, safeStored - consumed);
    }

    /** Applies a Mana delta clamped to {@code [0, maxMana]} without integer overflow. */
    public static int acceptMana(int currentMana, int maxMana, int delta) {
        int cap = Math.max(0, maxMana);
        long next = (long) Math.max(0, currentMana) + delta;
        return (int) Math.clamp(next, 0L, cap);
    }

    /** Remaining Mana room exposed to Botania Sparks; returns 0 when paused, disabled, or full. */
    public static int availableManaSpace(int currentMana, int maxMana, boolean paused, boolean enabled) {
        if (paused || !enabled) {
            return 0;
        }
        return Math.max(0, Math.max(0, maxMana) - Math.max(0, currentMana));
    }

    /** Whether Spreaders and Sparks should stop sending Mana (full buffer, redstone pause, or disabled). */
    public static boolean isFull(int currentMana, int maxMana, boolean paused, boolean enabled) {
        return !enabled || paused || currentMana >= Math.max(0, maxMana);
    }

    /** Vanilla comparator signal (0..15) proportional to buffered Mana. */
    public static int comparatorSignal(int currentMana, int maxMana) {
        if (maxMana <= 0 || currentMana <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(15, (int) Math.ceil(15.0 * currentMana / maxMana)));
    }
}
