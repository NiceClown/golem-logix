package com.golemlogix.system;

import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Pure-JVM helpers for the 3-slot MRU recent-items buffer (Analog Mine Hoist) and
 * 9-slot crafting ghost grid + result snapshot (Analog Crafting Forge).
 */
public final class TerminalRecentMath {
    public static final int MAX_RECENT = 3;
    public static final int CRAFT_GRID_SIZE = 9;

    private TerminalRecentMath() {
    }

    /**
     * Inserts {@code incoming} at slot 0 of {@code slots}, normalizing to count 1 and promoting any existing
     * match to slot 0 while shifting prior entries right. Empty or null inputs are ignored.
     */
    public static <T> boolean insertRecent(T[] slots, T incoming, Predicate<T> isEmpty,
                                           BiPredicate<T, T> isSame, UnaryOperator<T> normalizeCountOne) {
        if (slots == null || slots.length == 0 || incoming == null || isEmpty.test(incoming)) {
            return false;
        }
        T normalized = normalizeCountOne.apply(incoming);
        if (normalized == null || isEmpty.test(normalized)) {
            return false;
        }
        int match = -1;
        for (int i = 0; i < slots.length; i++) {
            T existing = slots[i];
            if (existing != null && !isEmpty.test(existing) && isSame.test(existing, normalized)) {
                match = i;
                break;
            }
        }
        int shiftEnd = match >= 0 ? match : slots.length - 1;
        for (int i = shiftEnd; i > 0; i--) {
            slots[i] = slots[i - 1];
        }
        slots[0] = normalized;
        return true;
    }

    /**
     * Snapshots up to {@code CRAFT_GRID_SIZE} grid items and {@code result} (all normalized to count 1) into
     * {@code craftGrid} and {@code recent[0]}. Empty or null {@code result} is ignored so the last valid
     * crafted recipe stays displayed when the crafting grid is cleared.
     */
    public static <T> boolean applyCraftSnapshot(T[] craftGrid, T[] recent, T[] incomingGrid, T result,
                                                 Predicate<T> isEmpty, UnaryOperator<T> normalizeCountOne,
                                                 T emptyValue) {
        if (craftGrid == null || recent == null || recent.length == 0
                || result == null || isEmpty.test(result)) {
            return false;
        }
        T normalizedResult = normalizeCountOne.apply(result);
        if (normalizedResult == null || isEmpty.test(normalizedResult)) {
            return false;
        }
        for (int i = 0; i < craftGrid.length; i++) {
            T in = (incomingGrid != null && i < incomingGrid.length) ? incomingGrid[i] : null;
            if (in != null && !isEmpty.test(in)) {
                T norm = normalizeCountOne.apply(in);
                craftGrid[i] = (norm != null && !isEmpty.test(norm)) ? norm : emptyValue;
            } else {
                craftGrid[i] = emptyValue;
            }
        }
        recent[0] = normalizedResult;
        return true;
    }
}
