package com.golemlogix.menu;

/**
 * Pure-JVM atomic batch scaling math for Copper Card Perforator processing patterns (x2 / /2).
 */
public final class PatternBatchMath {
    public static final int MAX_ITEM_GHOST = 99;
    public static final int MAX_FLUID_GHOST = 1_000_000;

    private PatternBatchMath() {
    }

    /** Whether a single slot quantity can be doubled without exceeding its upper bound. */
    public static boolean canMultiplyAmount(int current, int max) {
        return current > 0 && (long) current * 2L <= max;
    }

    /** Whether a single slot quantity can be halved evenly without rounding loss. */
    public static boolean canDivideAmount(int current) {
        return current >= 2 && (current % 2) == 0;
    }

    /** Whether a single slot (item or fluid) can be multiplied by 2 within encoder limits. */
    public static boolean canMultiplySlot(boolean fluid, int amount) {
        return canMultiplyAmount(amount, fluid ? MAX_FLUID_GHOST : MAX_ITEM_GHOST);
    }

    /**
     * Atomic batch check over all active slots: every non-empty slot must scale cleanly without clamping or remainder,
     * and at least one input and one output must be present in Processing mode.
     */
    public static boolean canScaleBatch(boolean multiply, boolean processingMode, boolean hasInput, boolean hasOutput,
                                        int[] amounts, boolean[] isFluid) {
        if (!processingMode || !hasInput || !hasOutput || amounts.length != isFluid.length) {
            return false;
        }
        for (int i = 0; i < amounts.length; i++) {
            int amt = amounts[i];
            if (multiply ? !canMultiplySlot(isFluid[i], amt) : !canDivideAmount(amt)) {
                return false;
            }
        }
        return true;
    }
}
