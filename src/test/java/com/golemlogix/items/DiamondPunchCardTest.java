package com.golemlogix.items;

import com.golemlogix.data.InputFaceRouting;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-JVM unit tests for Diamond-Dusted Punch Card directional face normalization,
 * cycle ordering, badge labels, and per-slot face update invariants.
 */
class DiamondPunchCardTest {

    @Test
    void faceNameNormalizationHandlesCaseDefaultAndInvalidValues() {
        assertEquals("", InputFaceRouting.normalizeName(null));
        assertEquals("", InputFaceRouting.normalizeName(""));
        assertEquals("", InputFaceRouting.normalizeName("invalid_side"));
        assertEquals("up", InputFaceRouting.normalizeName("UP"));
        assertEquals("down", InputFaceRouting.normalizeName("Down"));
        assertEquals("north", InputFaceRouting.normalizeName("north"));
        assertEquals("south", InputFaceRouting.normalizeName("SOUTH"));
        assertEquals("east", InputFaceRouting.normalizeName("east"));
        assertEquals("west", InputFaceRouting.normalizeName("West"));
    }

    @Test
    void faceCycleStepsDeterministicallyForwardBackwardAndWraps() {
        assertEquals(7, InputFaceRouting.CYCLE_NAMES.length);
        assertArrayEquals(new String[]{"", "up", "down", "north", "south", "east", "west"}, InputFaceRouting.CYCLE_NAMES);

        String cur = "";
        for (int step = 1; step <= 7; step++) {
            cur = InputFaceRouting.cycleName(cur, 1);
            assertEquals(InputFaceRouting.CYCLE_NAMES[step % 7], cur);
        }
        assertEquals("", cur);

        // Backward wrap from Default -> west -> east
        assertEquals("west", InputFaceRouting.cycleName("", -1));
        assertEquals("east", InputFaceRouting.cycleName("west", -1));
        assertEquals("", InputFaceRouting.cycleName("up", -1));

        // Index round-trips and out-of-bounds clamping to Default
        for (int i = 0; i < InputFaceRouting.CYCLE_NAMES.length; i++) {
            String name = InputFaceRouting.cycleIndexToName(i);
            assertEquals(InputFaceRouting.CYCLE_NAMES[i], name);
            assertEquals(i, InputFaceRouting.nameToCycleIndex(name));
        }
        assertEquals("", InputFaceRouting.cycleIndexToName(-1));
        assertEquals("", InputFaceRouting.cycleIndexToName(99));
    }

    @Test
    void faceBadgesMatchEveryDirectionAndDefault() {
        assertEquals("AUTO", InputFaceRouting.badgeForName(null));
        assertEquals("AUTO", InputFaceRouting.badgeForName(""));
        assertEquals("AUTO", InputFaceRouting.badgeForName("unknown"));
        assertEquals("UP", InputFaceRouting.badgeForName("up"));
        assertEquals("DN", InputFaceRouting.badgeForName("down"));
        assertEquals("N", InputFaceRouting.badgeForName("north"));
        assertEquals("S", InputFaceRouting.badgeForName("south"));
        assertEquals("E", InputFaceRouting.badgeForName("east"));
        assertEquals("W", InputFaceRouting.badgeForName("west"));
    }

    @Test
    void normalizeAndWithFaceAtMaintainCompactCanonicalLists() {
        boolean[] slots = {true, true, false};

        // Non-processing mode always normalizes to empty
        assertTrue(InputFaceRouting.normalizeFaceList(false, slots, List.of("up", "north")).isEmpty());
        // All-default processing normalizes to empty
        assertTrue(InputFaceRouting.normalizeFaceList(true, slots, List.of("", "", "")).isEmpty());
        // Empty slot face override is stripped
        assertTrue(InputFaceRouting.normalizeFaceList(true, slots, List.of("", "", "up")).isEmpty());

        // Active overrides pad cleanly to input slot length and strip invalid entries
        List<String> routed = InputFaceRouting.normalizeFaceList(true, slots, List.of("UP", "bad"));
        assertEquals(List.of("up", "", ""), routed);

        // Updating slot 1 adds north; resetting both collapses back to empty list
        List<String> both = InputFaceRouting.withFaceAt(true, slots, routed, 1, "north");
        assertEquals(List.of("up", "north", ""), both);

        // Updating an empty slot (slot 2) is a no-op
        assertEquals(both, InputFaceRouting.withFaceAt(true, slots, both, 2, "west"));

        List<String> cleared0 = InputFaceRouting.withFaceAt(true, slots, both, 0, "");
        assertEquals(List.of("", "north", ""), cleared0);
        List<String> clearedAll = InputFaceRouting.withFaceAt(true, slots, cleared0, 1, null);
        assertTrue(clearedAll.isEmpty());
    }
}
