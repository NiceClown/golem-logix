package com.golemlogix.system;

import javax.annotation.Nullable;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Pure-JVM MRU and 3x3 ghost crafting-grid helpers for {@code TerminalBlockEntity}
 * (unit-tested without Minecraft bootstrap).
 */
public final class TerminalRecentMath {
    public static final int MAX_RECENT = 3;
    public static final int CRAFT_GRID_SIZE = 9;

    private TerminalRecentMath() {
    }

    /**
     * Inserts {@code item} (normalized to count 1 via {@code normalize}) at index 0 of {@code slots},
     * promoting duplicates to index 0 or shifting entries right and dropping the oldest.
     */
    public static <T> boolean insertRecent(T[] slots, @Nullable T item, Predicate<T> isEmpty,
                                           BiPredicate<T, T> same, UnaryOperator<T> normalize) {
        if (slots == null || slots.length == 0 || item == null || isEmpty.test(item)) {
            return false;
        }
        T normalized = normalize.apply(item);
        if (normalized == null || isEmpty.test(normalized)) {
            return false;
        }
        int match = -1;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null && !isEmpty.test(slots[i]) && same.test(slots[i], normalized)) {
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
     * Copies non-empty {@code gridInput} slots normalized to count 1 into {@code craftGrid} and writes
     * count-1 {@code result} to {@code recent[0]}. Ignores empty results so prior craft recipes stay intact.
     */
    public static <T> boolean recordCraft(T[] craftGrid, T[] recent, @Nullable T[] gridInput, @Nullable T result,
                                            T empty, Predicate<T> isEmpty, UnaryOperator<T> normalize) {
        if (craftGrid == null || recent == null || recent.length == 0 || result == null || isEmpty.test(result)) {
            return false;
        }
        T normResult = normalize.apply(result);
        if (normResult == null || isEmpty.test(normResult)) {
            return false;
        }
        for (int i = 0; i < craftGrid.length; i++) {
            T in = gridInput != null && i < gridInput.length ? gridInput[i] : null;
            if (in == null || isEmpty.test(in)) {
                craftGrid[i] = empty;
            } else {
                T normIn = normalize.apply(in);
                craftGrid[i] = (normIn == null || isEmpty.test(normIn)) ? empty : normIn;
            }
        }
        recent[0] = normResult;
        return true;
    }

    /**
     * Updates {@code craftGrid} and {@code recent[0]} only when {@code result} is non-empty and differs
     * from the current ghost state; returns {@code true} if anything changed.
     */
    public static <T> boolean recordCraftPreview(T[] craftGrid, T[] recent, @Nullable T[] gridInput, @Nullable T result,
                                                   T empty, Predicate<T> isEmpty, BiPredicate<T, T> same,
                                                   UnaryOperator<T> normalize) {
        if (craftGrid == null || recent == null || recent.length == 0 || result == null || isEmpty.test(result)) {
            return false;
        }
        T normResult = normalize.apply(result);
        if (normResult == null || isEmpty.test(normResult)) {
            return false;
        }
        boolean changed = recent[0] == null || isEmpty.test(recent[0]) || !same.test(recent[0], normResult);
        for (int i = 0; i < craftGrid.length; i++) {
            T in = gridInput != null && i < gridInput.length ? gridInput[i] : null;
            T next = (in == null || isEmpty.test(in)) ? empty : normalize.apply(in);
            if (next == null || isEmpty.test(next)) {
                next = empty;
            }
            T prev = craftGrid[i];
            boolean prevEmpty = prev == null || isEmpty.test(prev);
            boolean nextEmpty = isEmpty.test(next);
            if (prevEmpty != nextEmpty || (!nextEmpty && !same.test(prev, next))) {
                changed = true;
            }
        }
        if (!changed) {
            return false;
        }
        return recordCraft(craftGrid, recent, gridInput, normResult, empty, isEmpty, normalize);
    }
}
