package com.golemlogix.client.book;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

/**
 * Pure-JVM layout helpers for the Occult Logistics Grimoire: dual-column tab side parsing,
 * dynamic column compaction for sparse constellation maps, and GUI-scale frame sizing.
 */
public final class BookColumnLayout {
    private BookColumnLayout() {
    }

    /** Returns true when a category's {@code side} attribute places its bookmark tab on the right edge. */
    public static boolean isRightSide(String side) {
        return side != null && "right".equalsIgnoreCase(side.trim());
    }

    /**
     * Compacts sparse visible X column coordinates into contiguous 0-based lanes preserving left-to-right order.
     * For example, visible lanes {@code [0, 6]} become {@code {0->0, 6->1}} so hidden mod integrations leave no blank void.
     */
    public static Map<Integer, Integer> compactColumns(Collection<Integer> visibleXs) {
        if (visibleXs == null || visibleXs.isEmpty()) {
            return Map.of();
        }
        TreeSet<Integer> sorted = new TreeSet<>(visibleXs);
        Map<Integer, Integer> out = new HashMap<>(sorted.size() * 2);
        int idx = 0;
        for (int x : sorted) {
            out.put(x, idx++);
        }
        return out;
    }

    /** Computes the uniform book scale factor keeping both left/right bookmark columns and brass corners inside the screen. */
    public static float bookScale(int screenW, int screenH, int bookW, int bookH) {
        return Math.max(0.1f, Math.min(1f, Math.min((screenW - 12f) / (bookW + 72f), (screenH - 12f) / (bookH + 12f))));
    }
}
