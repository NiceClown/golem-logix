package com.golemlogix.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlueprintArbiterOverlayTest {

    @Test
    void popupScrollsWithMouseWheelAndSelectsOnLeftClick() {
        int[] total = {9};
        int[] selected = {0};
        int[] cycled = {0};

        BlueprintArbiterState state = new BlueprintArbiterState(false);
        state.place(100, 20, 220);

        assertEquals(9, state.normalizeTotal(total[0]));
        assertFalse(state.isOpen());

        // LMB on trigger button opens popup
        assertTrue(state.mouseClicked(total[0], () -> selected[0], 105, 25, 0, idx -> selected[0] = idx, () -> {}));
        assertTrue(state.isOpen());
        assertEquals(0, state.scroll());

        // Hover over popup and spin mouse wheel down 3 steps -> scrolls window to offset 3
        assertTrue(state.mouseScrolled(total[0], 140, 55, -1.0, dir -> cycled[0] += dir));
        assertTrue(state.mouseScrolled(total[0], 140, 55, -1.0, dir -> cycled[0] += dir));
        assertTrue(state.mouseScrolled(total[0], 140, 55, -1.0, dir -> cycled[0] += dir));
        assertEquals(3, state.scroll(), "mouse wheel over popup with >5 recipes must scroll window to offset 3");

        // Clamps cleanly at total - VISIBLE = 9 - 5 = 4
        assertTrue(state.mouseScrolled(total[0], 140, 55, -1.0, dir -> cycled[0] += dir));
        assertTrue(state.mouseScrolled(total[0], 140, 55, -1.0, dir -> cycled[0] += dir));
        assertEquals(4, state.scroll());

        // Single LMB click on 5th visible cell (index = scroll(4) + 4 = 8) selects recipe #8 and closes unpinned popup
        assertTrue(state.mouseClicked(total[0], () -> selected[0], 140, 55, 0, idx -> selected[0] = idx, () -> {}));
        assertEquals(8, selected[0]);
        assertFalse(state.isOpen());

        // Right-click on trigger button opens & pins popup; auto-scrolls to show selected #8; stays open on LMB pick
        assertTrue(state.mouseClicked(total[0], () -> selected[0], 105, 25, 1, idx -> selected[0] = idx, () -> {}));
        assertTrue(state.isOpen() && state.isPinned());
        assertEquals(4, state.scroll());
        assertTrue(state.mouseClicked(total[0], () -> selected[0], 70, 55, 0, idx -> selected[0] = idx, () -> {}));
        assertEquals(4, selected[0]);
        assertTrue(state.isOpen(), "pinned popup stays open across LMB selections");

        // Dropping below 2 conflicting recipes resets state cleanly
        total[0] = 1;
        assertEquals(0, state.normalizeTotal(total[0]));
        assertFalse(state.isOpen());
        assertFalse(state.isPinned());
    }

    @Test
    void smallConflictPopupCentersCellsAndFallsBackBelowTopEdge() {
        BlueprintArbiterState state = new BlueprintArbiterState(true);
        state.place(120, 60, 240);

        int pw = BlueprintArbiterState.popupWidth(2);
        assertEquals(98, pw, "2-recipe popup must stay wide enough for localized title + counter");
        int px = state.popupX(2);
        int cx = state.cellsX(2);
        assertEquals(px + (pw - 2 * BlueprintArbiterState.CELL) / 2, cx, "2-recipe slot strip must be horizontally centered");
        assertTrue(state.popupY(2) < 60, "popupAbove must open above button when enough room exists");

        // When button is too close to the top of the screen, popupAbove falls back cleanly below the button
        state.place(120, 18, 240);
        assertEquals(18 + BlueprintArbiterState.BTN_H + 2, state.popupY(2));
    }
}
