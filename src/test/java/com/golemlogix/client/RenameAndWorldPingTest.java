package com.golemlogix.client;

import com.golemlogix.system.NameSanitizer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure JUnit coverage for inline nameplate sanitization and the 15-second WorldPingTracker.
 */
class RenameAndWorldPingTest {

    @Test
    void sanitizeCustomNameTrimsStripsControlsAndCapsAt32() {
        assertEquals("", NameSanitizer.sanitize(null));
        assertEquals("", NameSanitizer.sanitize(""));
        assertEquals("", NameSanitizer.sanitize("   \t\r\n\u0007\u007F  "));
        assertEquals("Плавка руд #1", NameSanitizer.sanitize("  \u0007Плавка руд #1\n\t "));
        assertEquals("NoColorCode", NameSanitizer.sanitize("\u00A7NoColorCode"));

        String overlong = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_EXTRA";
        String capped = NameSanitizer.sanitize(overlong);
        assertEquals(NameSanitizer.MAX_LENGTH, capped.length());
        assertEquals("ABCDEFGHIJKLMNOPQRSTUVWXYZ012345", capped);

        // Trailing space created by cutoff is also trimmed
        String cutoffOnSpace = "1234567890123456789012345678901 XYZ";
        assertEquals("1234567890123456789012345678901", NameSanitizer.sanitize(cutoffOnSpace));
    }

    @Test
    void pingTrackerEnforcesCapRefreshesExpiresAndClearsOnDimChange() {
        WorldPingTracker<String, String, String> tracker = new WorldPingTracker<>();
        long t0 = 1000L;

        // Add MAX_PINGS + 2 entries -> oldest 2 evicted, size stays at MAX_PINGS
        for (int i = 0; i < WorldPingTracker.MAX_PINGS + 2; i++) {
            tracker.add("overworld", "pos:" + i, "G" + i, t0 + i);
        }
        assertEquals(WorldPingTracker.MAX_PINGS, tracker.size());
        assertFalse(tracker.contains("pos:0"));
        assertFalse(tracker.contains("pos:1"));
        assertTrue(tracker.contains("pos:2"));
        assertTrue(tracker.contains("pos:17"));

        // Re-pinging an existing pos refreshes its expiry without growing size
        tracker.add("overworld", "pos:2", "Updated G2", t0 + 100);
        assertEquals(WorldPingTracker.MAX_PINGS, tracker.size());

        // Advance past original expiry of G3..G17 (t0 + 17 + 300 = 1317), before refreshed G2 (t0 + 100 + 300 = 1400)
        tracker.tick("overworld", t0 + 350);
        List<WorldPingTracker.Entry<String, String, String>> remaining = tracker.snapshot("overworld", t0 + 350);
        assertEquals(1, remaining.size());
        assertEquals("pos:2", remaining.get(0).key());
        assertEquals("Updated G2", remaining.get(0).label());

        // Advance to exact expiration of refreshed G2
        tracker.tick("overworld", t0 + 100 + WorldPingTracker.DURATION_TICKS);
        assertEquals(0, tracker.size());

        // Dimension switch clears all previous pings
        tracker.add("overworld", "pos:2", "Overworld Ping", 2000L);
        assertEquals(1, tracker.size());
        tracker.tick("the_nether", 2001L);
        assertEquals(0, tracker.size());
    }
}
