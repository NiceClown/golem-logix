package com.golemlogix.blockentity;

import com.golemlogix.system.TerminalRecentMath;
import org.junit.jupiter.api.Test;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerminalRecentItemsTest {
    private record FakeStack(String id, int count) {
        static final FakeStack EMPTY = new FakeStack("", 0);

        boolean isEmpty() {
            return count <= 0 || id.isEmpty();
        }

        FakeStack withCountOne() {
            return new FakeStack(id, 1);
        }

        static boolean same(FakeStack a, FakeStack b) {
            return Objects.equals(a.id, b.id);
        }
    }

    private static FakeStack[] emptySlots() {
        return new FakeStack[]{FakeStack.EMPTY, FakeStack.EMPTY, FakeStack.EMPTY};
    }

    private static boolean record(FakeStack[] slots, FakeStack incoming) {
        return TerminalRecentMath.insertRecent(
                slots,
                incoming,
                FakeStack::isEmpty,
                FakeStack::same,
                FakeStack::withCountOne
        );
    }

    @Test
    void defaultStateStartsEmptyWithThreeSlots() {
        assertEquals(3, TerminalRecentMath.MAX_RECENT);
        FakeStack[] slots = emptySlots();
        for (FakeStack s : slots) {
            assertTrue(s.isEmpty());
        }
    }

    @Test
    void threeSlotMruShiftAndEviction() {
        FakeStack[] slots = emptySlots();
        assertTrue(record(slots, new FakeStack("minecraft:coal", 1)));
        assertEquals("minecraft:coal", slots[0].id());
        assertTrue(slots[1].isEmpty());
        assertTrue(slots[2].isEmpty());

        assertTrue(record(slots, new FakeStack("minecraft:iron_ingot", 1)));
        assertEquals("minecraft:iron_ingot", slots[0].id());
        assertEquals("minecraft:coal", slots[1].id());
        assertTrue(slots[2].isEmpty());

        assertTrue(record(slots, new FakeStack("minecraft:diamond", 1)));
        assertEquals("minecraft:diamond", slots[0].id());
        assertEquals("minecraft:iron_ingot", slots[1].id());
        assertEquals("minecraft:coal", slots[2].id());

        // 4th distinct item shifts right and evicts oldest (coal)
        assertTrue(record(slots, new FakeStack("minecraft:gold_ingot", 1)));
        assertEquals("minecraft:gold_ingot", slots[0].id());
        assertEquals("minecraft:diamond", slots[1].id());
        assertEquals("minecraft:iron_ingot", slots[2].id());
    }

    @Test
    void duplicatePromotesToSlotZeroWithoutDuplicating() {
        FakeStack[] slots = emptySlots();
        record(slots, new FakeStack("minecraft:coal", 1));
        record(slots, new FakeStack("minecraft:iron_ingot", 1));
        record(slots, new FakeStack("minecraft:diamond", 1));
        // Order: [diamond, iron_ingot, coal]

        // Re-inserting slot 2 promotes it to slot 0 and shifts 0..1 right
        assertTrue(record(slots, new FakeStack("minecraft:coal", 1)));
        assertEquals("minecraft:coal", slots[0].id());
        assertEquals("minecraft:diamond", slots[1].id());
        assertEquals("minecraft:iron_ingot", slots[2].id());

        // Re-inserting slot 1 promotes it to slot 0 and leaves slot 2 unchanged
        assertTrue(record(slots, new FakeStack("minecraft:diamond", 1)));
        assertEquals("minecraft:diamond", slots[0].id());
        assertEquals("minecraft:coal", slots[1].id());
        assertEquals("minecraft:iron_ingot", slots[2].id());

        // Re-inserting slot 0 preserves order cleanly
        assertTrue(record(slots, new FakeStack("minecraft:diamond", 1)));
        assertEquals("minecraft:diamond", slots[0].id());
        assertEquals("minecraft:coal", slots[1].id());
        assertEquals("minecraft:iron_ingot", slots[2].id());
    }

    @Test
    void normalizesCountToOne() {
        FakeStack[] slots = emptySlots();
        assertTrue(record(slots, new FakeStack("minecraft:redstone", 64)));
        assertEquals("minecraft:redstone", slots[0].id());
        assertEquals(1, slots[0].count());
    }

    private static FakeStack[] emptyCraftGrid() {
        FakeStack[] grid = new FakeStack[TerminalRecentMath.CRAFT_GRID_SIZE];
        java.util.Arrays.fill(grid, FakeStack.EMPTY);
        return grid;
    }

    private static boolean snapshotCraft(FakeStack[] craftGrid, FakeStack[] recent,
                                         FakeStack[] incomingGrid, FakeStack result) {
        return TerminalRecentMath.applyCraftSnapshot(
                craftGrid,
                recent,
                incomingGrid,
                result,
                FakeStack::isEmpty,
                FakeStack::withCountOne,
                FakeStack.EMPTY
        );
    }

    @Test
    void ignoresEmptyAndNullInputs() {
        FakeStack[] slots = emptySlots();
        record(slots, new FakeStack("minecraft:emerald", 5));

        assertFalse(record(slots, FakeStack.EMPTY));
        assertFalse(record(slots, new FakeStack("minecraft:emerald", 0)));
        assertFalse(record(slots, null));

        assertEquals("minecraft:emerald", slots[0].id());
        assertEquals(1, slots[0].count());
        assertTrue(slots[1].isEmpty());
        assertTrue(slots[2].isEmpty());
    }

    @Test
    void craftSnapshotNormalizesNineSlotsAndPreservesEmpties() {
        assertEquals(9, TerminalRecentMath.CRAFT_GRID_SIZE);
        FakeStack[] craftGrid = emptyCraftGrid();
        FakeStack[] recent = emptySlots();
        FakeStack[] incoming = {
                new FakeStack("minecraft:iron_ingot", 16), FakeStack.EMPTY, new FakeStack("minecraft:iron_ingot", 32),
                FakeStack.EMPTY, new FakeStack("minecraft:stick", 8), FakeStack.EMPTY,
                FakeStack.EMPTY, new FakeStack("minecraft:stick", 8), null
        };

        assertTrue(snapshotCraft(craftGrid, recent, incoming, new FakeStack("minecraft:iron_pickaxe", 4)));
        assertEquals("minecraft:iron_pickaxe", recent[0].id());
        assertEquals(1, recent[0].count());
        assertEquals("minecraft:iron_ingot", craftGrid[0].id());
        assertEquals(1, craftGrid[0].count());
        assertTrue(craftGrid[1].isEmpty());
        assertEquals("minecraft:iron_ingot", craftGrid[2].id());
        assertEquals(1, craftGrid[2].count());
        assertEquals("minecraft:stick", craftGrid[4].id());
        assertEquals(1, craftGrid[4].count());
        assertEquals("minecraft:stick", craftGrid[7].id());
        assertEquals(1, craftGrid[7].count());
        assertTrue(craftGrid[8].isEmpty());
    }

    @Test
    void craftSnapshotIgnoresEmptyResultToKeepLastRecipeDisplayed() {
        FakeStack[] craftGrid = emptyCraftGrid();
        FakeStack[] recent = emptySlots();
        FakeStack[] initial = {
                new FakeStack("minecraft:oak_planks", 4), new FakeStack("minecraft:oak_planks", 4), FakeStack.EMPTY,
                new FakeStack("minecraft:oak_planks", 4), new FakeStack("minecraft:oak_planks", 4), FakeStack.EMPTY,
                FakeStack.EMPTY, FakeStack.EMPTY, FakeStack.EMPTY
        };
        assertTrue(snapshotCraft(craftGrid, recent, initial, new FakeStack("minecraft:crafting_table", 1)));

        // Clearing the grid produces an empty result and must NOT wipe the last displayed recipe
        FakeStack[] cleared = emptyCraftGrid();
        assertFalse(snapshotCraft(craftGrid, recent, cleared, FakeStack.EMPTY));
        assertFalse(snapshotCraft(craftGrid, recent, cleared, new FakeStack("minecraft:crafting_table", 0)));
        assertFalse(snapshotCraft(craftGrid, recent, cleared, null));

        assertEquals("minecraft:crafting_table", recent[0].id());
        assertEquals(1, recent[0].count());
        assertEquals("minecraft:oak_planks", craftGrid[0].id());
        assertEquals("minecraft:oak_planks", craftGrid[4].id());
        assertTrue(craftGrid[8].isEmpty());
    }
}
