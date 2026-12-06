package com.golemlogix.system;

/**
 * Pure conversion, backpressure, and upgrade math for the Botania Logical Mana Receiver
 * (unit-testable on plain JVM without Minecraft bootstrap).
 */
public final class LogicalManaReceiverMath {
    public static final int CONVERSION_PERIOD_TICKS = 10;
    public static final int MAX_COPROCESSORS = 4;
    public static final int DEFAULT_MANA_PER_SOURCE = 25;
    public static final int DEFAULT_MANA_BUFFER = 10_000;
    public static final int DEFAULT_BASE_SOURCE_PER_SECOND = 30;
    public static final int DEFAULT_COPROCESSOR_BONUS_PER_SECOND = 30;

    private LogicalManaReceiverMath() {
    }

    /** Configured Source/s output cap given 0..4 Compressed Co-Processors (hard-capped at 4). */
    public static int ratePerSecond(int baseSourcePerSecond, int bonusPerCoprocessor, int coprocessors) {
        int base = Math.max(1, baseSourcePerSecond);
        int bonus = Math.max(0, bonusPerCoprocessor);
        int clamped = Math.clamp(coprocessors, 0, MAX_COPROCESSORS);
        return base + bonus * clamped;
    }

    /** Maximum Source converted in one conversion step ({@code periodTicks} ticks). */
    public static int batchCap(int ratePerSecond, int periodTicks) {
        long scaled = (long) Math.max(1, ratePerSecond) * Math.max(1, periodTicks);
        return (int) Math.max(1L, scaled / 20L);
    }

    /** How much whole Source can be converted right now from {@code storedMana}, bounded by {@code batchCap}. */
    public static int convertibleSource(int storedMana, int manaPerSource, int batchCap) {
        if (storedMana <= 0 || batchCap <= 0) {
            return 0;
        }
        int cost = Math.max(1, manaPerSource);
        return Math.min(batchCap, storedMana / cost);
    }

    /** Exact Mana consumed for {@code producedSource} delivered Source (remainder stays in buffer: zero loss). */
    public static int manaConsumed(int producedSource, int manaPerSource) {
        if (producedSource <= 0) {
            return 0;
        }
        return producedSource * Math.max(1, manaPerSource);
    }

    /** Remaining Mana after delivering {@code producedSource} Source. */
    public static int remainingMana(int storedMana, int producedSource, int manaPerSource) {
        return Math.max(0, storedMana - manaConsumed(producedSource, manaPerSource));
    }

    /** Clamps {@code storedMana + delta} safely into {@code [0, maxMana]} without integer overflow. */
    public static int clampReceiveMana(int storedMana, int delta, int maxMana) {
        int cap = Math.max(0, maxMana);
        long next = (long) Math.max(0, storedMana) + delta;
        return (int) Math.clamp(next, 0L, cap);
    }

    /** Remaining Mana intake capacity advertised to Botania Sparks; 0 when paused/disabled/full. */
    public static int availableSpaceForMana(int storedMana, int maxMana, boolean accepting) {
        if (!accepting) {
            return 0;
        }
        return Math.max(0, Math.max(0, maxMana) - Math.max(0, storedMana));
    }

    /** Analog comparator output (0..15) proportional to internal Mana buffer fill. */
    public static int comparatorSignal(int storedMana, int maxMana) {
        if (storedMana <= 0 || maxMana <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(15, (int) Math.ceil(15.0 * storedMana / maxMana)));
    }
}
