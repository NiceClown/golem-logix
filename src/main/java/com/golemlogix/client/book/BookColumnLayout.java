package com.golemlogix.client.book;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Pure-JVM layout helpers for the Occult Logistics Grimoire: dual-column tab side parsing,
 * dynamic column compaction for sparse constellation maps, GUI-scale frame sizing,
 * inline backtick code segmentation, and single-line orphan page-break math.
 */
public final class BookColumnLayout {
    public record InlineCodeSpan(String text, boolean code) {
    }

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

    /**
     * Splits a text fragment into plain runs and backtick-delimited inline code runs, stripping the surrounding
     * backticks from matched non-empty {@code `...`} spans while leaving unmatched or empty backticks untouched.
     */
    public static List<InlineCodeSpan> splitInlineCode(String s) {
        List<InlineCodeSpan> out = new ArrayList<>();
        int start = 0;
        int i = 0;
        while (i < s.length()) {
            if (s.charAt(i) == '`') {
                int close = s.indexOf('`', i + 1);
                if (close > i + 1) {
                    if (i > start) {
                        out.add(new InlineCodeSpan(s.substring(start, i), false));
                    }
                    out.add(new InlineCodeSpan(s.substring(i + 1, close), true));
                    start = close + 1;
                    i = start;
                    continue;
                }
            }
            i++;
        }
        if (start < s.length()) {
            out.add(new InlineCodeSpan(s.substring(start), false));
        }
        return out;
    }

    /**
     * Prevents single-line orphan stubs at the bottom of a page (especially beneath a 144px illustration where less than
     * two lines of vertical room remain): when a multi-line paragraph or bullet item starts with room for fewer than two
     * lines, break to the next page before emitting its first line.
     */
    public static boolean shouldBreakBeforeParagraph(int wrappedLines, int y, int limit, int lineHeight) {
        return wrappedLines >= 2 && y + 2 * lineHeight > limit;
    }
}
