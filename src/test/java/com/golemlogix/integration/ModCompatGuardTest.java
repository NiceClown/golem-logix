package com.golemlogix.integration;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModCompatGuardTest {

    /** Static initializer explodes if Class.forName initializes it — proves probing uses initialize = false. */
    static final class ThrowingStaticInit {
        static {
            if (true) {
                throw new ExceptionInInitializerError("must not be initialized during probe");
            }
        }
    }

    @Test
    void absentModReturnsFalseSilently() {
        List<String> warnings = new ArrayList<>();
        ModCompatGuard guard = new ModCompatGuard(
                "botania",
                new String[]{"org.violetmoon.botania.api.mana.ManaReceiver"},
                id -> false,
                ModCompatGuardTest.class.getClassLoader(),
                (msg, err) -> warnings.add(msg));

        assertFalse(guard.isAvailable());
        assertFalse(guard.isAvailable());
        assertEquals("fallback", guard.call("op", () -> "live", "fallback"));
        assertTrue(warnings.isEmpty(), "absent optional mod must not emit warnings");
    }

    @Test
    void missingProbedClassReturnsFalseAndWarnsOnce() {
        List<String> warnings = new ArrayList<>();
        String missing = "velrondevs.nonexistent.FakeBotaniaApi";
        ModCompatGuard guard = new ModCompatGuard(
                "botania",
                new String[]{missing},
                id -> true,
                ModCompatGuardTest.class.getClassLoader(),
                (msg, err) -> warnings.add(msg));

        assertFalse(guard.isAvailable());
        assertFalse(guard.isAvailable());
        assertEquals("fallback", guard.call("op", () -> "live", "fallback"));
        assertEquals(1, warnings.size(), "missing API class must log exactly once");
        assertTrue(warnings.get(0).contains("botania"), "warning must name modId");
        assertTrue(warnings.get(0).contains(missing), "warning must name missing class");
    }

    @Test
    void probeDoesNotInitializeTargetClass() {
        List<String> warnings = new ArrayList<>();
        ModCompatGuard guard = new ModCompatGuard(
                "probe_test",
                new String[]{ThrowingStaticInit.class.getName()},
                id -> true,
                ModCompatGuardTest.class.getClassLoader(),
                (msg, err) -> warnings.add(msg));

        assertTrue(guard.isAvailable(), "probing must use initialize=false");
        assertTrue(warnings.isEmpty());
    }

    @Test
    void linkageErrorInGuardedCallCatchesReturnsFallbackAndLatchesDisabled() {
        List<String> warnings = new ArrayList<>();
        AtomicInteger attempts = new AtomicInteger();
        ModCompatGuard guard = new ModCompatGuard(
                "thaumaturge",
                new String[]{String.class.getName()},
                id -> true,
                ModCompatGuardTest.class.getClassLoader(),
                (msg, err) -> warnings.add(msg));

        assertTrue(guard.isAvailable());

        String first = guard.call("readAura", () -> {
            attempts.incrementAndGet();
            throw new NoSuchMethodError("AuraHelper.getVis");
        }, "empty");

        assertEquals("empty", first);
        assertFalse(guard.isAvailable(), "LinkageError must latch integration disabled");

        String second = guard.call("readAura", () -> {
            attempts.incrementAndGet();
            return "live";
        }, "empty");
        guard.run("polluteAura", attempts::incrementAndGet);

        assertEquals("empty", second);
        assertEquals(1, attempts.get(), "latched-off guard must not re-invoke bridge");
        assertEquals(1, warnings.size(), "LinkageError must log exactly once");
        assertTrue(warnings.get(0).contains("thaumaturge"));
        assertTrue(warnings.get(0).contains("NoSuchMethodError"));
    }

    @Test
    void linkageErrorInGuardedRunLatchesDisabledAndUnrelatedRuntimeExceptionPropagates() {
        List<String> warnings = new ArrayList<>();
        ModCompatGuard guard = new ModCompatGuard(
                "occultism",
                new String[]{String.class.getName()},
                id -> true,
                ModCompatGuardTest.class.getClassLoader(),
                (msg, err) -> warnings.add(msg));

        assertThrows(IllegalStateException.class, () -> guard.run("bug", () -> {
            throw new IllegalStateException("internal bug");
        }));
        assertTrue(guard.isAvailable(), "unrelated runtime exceptions must not disable the integration");

        guard.run("registerCapabilities", () -> {
            throw new NoClassDefFoundError("com/klikli_dev/occultism/Missing");
        });
        assertFalse(guard.isAvailable());
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("occultism"));
        assertTrue(warnings.get(0).contains("NoClassDefFoundError"));
    }
}
