package com.golemlogix.blockentity;

import com.golemlogix.system.TerminalRecentMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerminalRecentItemsTest {
    private record StubStack(String id, int count) {
        static final StubStack EMPTY = new StubStack("", 0);

        boolean isEmpty() {
            return id == null || id.isEmpty() || count <= 0;
        }

        StubStack withCountOne() {
            return isEmpty() ? EMPTY : new StubStack(id, 1);
        }

        boolean sameType(StubStack other) {
            return !isEmpty() && !other.isEmpty() && id.equals(other.id);
        }
    }

    private static StubStack[] emptyRecent() {
        return new StubStack[]{StubStack.EMPTY, StubStack.EMPTY, StubStack.EMPTY};
    }

    private static StubStack[] emptyGrid() {
        StubStack[] grid = new StubStack[TerminalRecentMath.CRAFT_GRID_SIZE];
        for (int i = 0; i < grid.length; i++) {
            grid[i] = StubStack.EMPTY;
        }
        return grid;
    }

    private static boolean insert(StubStack[] recent, StubStack stack) {
        return TerminalRecentMath.insertRecent(
                recent,
                stack,
                StubStack::isEmpty,
                StubStack::sameType,
                StubStack::withCountOne
        );
    }

    @Test
    void defaultEmptyAndIgnoresEmptyStacks() {
        StubStack[] recent = emptyRecent();
        assertEquals(TerminalRecentMath.MAX_RECENT, recent.length);
        for (StubStack s : recent) {
            assertTrue(s.isEmpty());
        }
        assertFalse(insert(recent, null));
        assertFalse(insert(recent, StubStack.EMPTY));
        assertFalse(insert(recent, new StubStack("minecraft:diamond", 0)));
        for (StubStack s : recent) {
            assertTrue(s.isEmpty());
        }
    }

    @Test
    void mruShiftAndOldestEviction() {
        StubStack[] recent = emptyRecent();
        assertTrue(insert(recent, new StubStack("minecraft:coal", 16)));
        assertEquals("minecraft:coal", recent[0].id());
        assertTrue(recent[1].isEmpty());
        assertTrue(recent[2].isEmpty());

        assertTrue(insert(recent, new StubStack("minecraft:iron_ingot", 8)));
        assertEquals("minecraft:iron_ingot", recent[0].id());
        assertEquals("minecraft:coal", recent[1].id());
        assertTrue(recent[2].isEmpty());

        assertTrue(insert(recent, new StubStack("minecraft:diamond", 4)));
        assertEquals("minecraft:diamond", recent[0].id());
        assertEquals("minecraft:iron_ingot", recent[1].id());
        assertEquals("minecraft:coal", recent[2].id());

        assertTrue(insert(recent, new StubStack("minecraft:gold_ingot", 32)));
        assertEquals("minecraft:gold_ingot", recent[0].id());
        assertEquals("minecraft:diamond", recent[1].id());
        assertEquals("minecraft:iron_ingot", recent[2].id());
    }

    @Test
    void duplicatePromotesToFrontAndNormalizesCountToOne() {
        StubStack[] recent = emptyRecent();
        insert(recent, new StubStack("minecraft:coal", 64));
        insert(recent, new StubStack("minecraft:iron_ingot", 32));
        insert(recent, new StubStack("minecraft:diamond", 12));

        assertEquals(1, recent[0].count());
        assertEquals(1, recent[1].count());
        assertEquals(1, recent[2].count());

        // Promote oldest entry (index 2 -> index 0)
        assertTrue(insert(recent, new StubStack("minecraft:coal", 5)));
        assertEquals("minecraft:coal", recent[0].id());
        assertEquals(1, recent[0].count());
        assertEquals("minecraft:diamond", recent[1].id());
        assertEquals("minecraft:iron_ingot", recent[2].id());

        // Promote middle entry (index 1 -> index 0)
        assertTrue(insert(recent, new StubStack("minecraft:diamond", 64)));
        assertEquals("minecraft:diamond", recent[0].id());
        assertEquals("minecraft:coal", recent[1].id());
        assertEquals("minecraft:iron_ingot", recent[2].id());

        // Re-interacting with index 0 keeps order intact
        assertTrue(insert(recent, new StubStack("minecraft:diamond", 2)));
        assertEquals("minecraft:diamond", recent[0].id());
        assertEquals("minecraft:coal", recent[1].id());
        assertEquals("minecraft:iron_ingot", recent[2].id());
    }

    @Test
    void recordCraftNormalizesNineSlotGridAndResultToCountOne() {
        StubStack[] recent = emptyRecent();
        StubStack[] craftGrid = emptyGrid();
        assertEquals(9, craftGrid.length);

        StubStack[] input = emptyGrid();
        input[0] = new StubStack("minecraft:diamond", 12);
        input[1] = new StubStack("minecraft:diamond", 7);
        input[3] = new StubStack("minecraft:diamond", 4);
        input[4] = new StubStack("minecraft:stick", 16);
        input[7] = new StubStack("minecraft:stick", 8);

        assertTrue(TerminalRecentMath.recordCraft(
                craftGrid, recent, input, new StubStack("minecraft:diamond_axe", 2),
                StubStack.EMPTY, StubStack::isEmpty, StubStack::withCountOne));

        assertEquals("minecraft:diamond_axe", recent[0].id());
        assertEquals(1, recent[0].count());
        assertEquals("minecraft:diamond", craftGrid[0].id());
        assertEquals(1, craftGrid[0].count());
        assertEquals("minecraft:diamond", craftGrid[1].id());
        assertEquals(1, craftGrid[1].count());
        assertTrue(craftGrid[2].isEmpty());
        assertEquals("minecraft:diamond", craftGrid[3].id());
        assertEquals(1, craftGrid[3].count());
        assertEquals("minecraft:stick", craftGrid[4].id());
        assertEquals(1, craftGrid[4].count());
        assertTrue(craftGrid[5].isEmpty());
        assertTrue(craftGrid[6].isEmpty());
        assertEquals("minecraft:stick", craftGrid[7].id());
        assertEquals(1, craftGrid[7].count());
        assertTrue(craftGrid[8].isEmpty());
    }

    @Test
    void recordCraftPreviewIgnoresEmptyResultAndPreservesLastRecipe() {
        StubStack[] recent = emptyRecent();
        StubStack[] craftGrid = emptyGrid();

        StubStack[] input = emptyGrid();
        input[0] = new StubStack("minecraft:oak_log", 5);
        assertTrue(TerminalRecentMath.recordCraftPreview(
                craftGrid, recent, input, new StubStack("minecraft:oak_planks", 4),
                StubStack.EMPTY, StubStack::isEmpty, StubStack::sameType, StubStack::withCountOne));

        assertEquals("minecraft:oak_planks", recent[0].id());
        assertEquals(1, recent[0].count());
        assertEquals("minecraft:oak_log", craftGrid[0].id());
        assertEquals(1, craftGrid[0].count());

        // Identical preview returns false (no redundant update)
        assertFalse(TerminalRecentMath.recordCraftPreview(
                craftGrid, recent, input, new StubStack("minecraft:oak_planks", 4),
                StubStack.EMPTY, StubStack::isEmpty, StubStack::sameType, StubStack::withCountOne));

        // Clearing the grid (empty result) must NOT wipe the last crafted/previewed recipe
        StubStack[] cleared = emptyGrid();
        assertFalse(TerminalRecentMath.recordCraftPreview(
                craftGrid, recent, cleared, StubStack.EMPTY,
                StubStack.EMPTY, StubStack::isEmpty, StubStack::sameType, StubStack::withCountOne));

        assertEquals("minecraft:oak_planks", recent[0].id());
        assertEquals("minecraft:oak_log", craftGrid[0].id());
    }
}
