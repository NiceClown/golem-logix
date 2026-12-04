package com.golemlogix.client;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM unit checks for P1-1 and P2-4 TerminalCatalog bounded-LRU capacity, tooltip frame budget, and view/sort state.
 * Full 10,000-item TerminalMenu + TerminalCatalog + TerminalSync churn test runs in PerfStressGameTests.terminalSyncAndCatalogChurn.
 */
class TerminalSyncAndCatalogChurnTest {

    @Test
    void catalogLimitsAndTooltipBudgetMatchPerfSpec() {
        assertEquals(32768, TerminalCatalog.META_CACHE_LIMIT,
                "metaCache LRU limit must exceed 8192 so 10k-item networks never thrash");
        assertEquals(256, TerminalCatalog.TOOLTIP_BUDGET_PER_FRAME,
                "#tooltip indexing must cap per-frame tooltip computation to <= 256 items");
    }

    @Test
    void boundedLruCacheRetainsTenThousandEntriesAndEvictsEldestAboveLimit() {
        Map<Integer, String> cache = TerminalCatalog.newLruCache(TerminalCatalog.META_CACHE_LIMIT);
        for (int i = 0; i < 10_000; i++) {
            cache.put(i, "item_" + i);
        }
        assertEquals(10_000, cache.size(), "10,000-item network must NEVER wipe cache at 8192");
        assertTrue(cache.containsKey(0));

        // Verify LRU eviction at small bound
        Map<Integer, String> lru = TerminalCatalog.newLruCache(3);
        lru.put(1, "a");
        lru.put(2, "b");
        lru.put(3, "c");
        // Touch key 1 so key 2 becomes eldest
        assertEquals("a", lru.get(1));
        lru.put(4, "d");
        assertEquals(3, lru.size());
        assertTrue(lru.containsKey(1));
        assertFalse(lru.containsKey(2));
        assertTrue(lru.containsKey(3));
        assertTrue(lru.containsKey(4));
    }

    @Test
    void modeTransitionsAreClean() {
        TerminalCatalog.SortMode origSort = TerminalCatalog.sortMode();
        TerminalCatalog.ViewMode origView = TerminalCatalog.viewMode();
        try {
            TerminalCatalog.setSortMode(TerminalCatalog.SortMode.NAME);
            assertEquals(TerminalCatalog.SortMode.NAME, TerminalCatalog.sortMode());
            TerminalCatalog.cycleSort();
            assertEquals(TerminalCatalog.SortMode.COUNT, TerminalCatalog.sortMode());
            TerminalCatalog.cycleSort();
            assertEquals(TerminalCatalog.SortMode.MOD, TerminalCatalog.sortMode());
            TerminalCatalog.cycleSort();
            assertEquals(TerminalCatalog.SortMode.NAME, TerminalCatalog.sortMode());

            TerminalCatalog.setViewMode(TerminalCatalog.ViewMode.ALL);
            TerminalCatalog.cycleView();
            assertEquals(TerminalCatalog.ViewMode.ITEMS, TerminalCatalog.viewMode());
            TerminalCatalog.cycleView();
            assertEquals(TerminalCatalog.ViewMode.FLUIDS, TerminalCatalog.viewMode());
            TerminalCatalog.cycleView();
            assertEquals(TerminalCatalog.ViewMode.ALL, TerminalCatalog.viewMode());
        } finally {
            TerminalCatalog.setSortMode(origSort);
            TerminalCatalog.setViewMode(origView);
        }
    }
}
