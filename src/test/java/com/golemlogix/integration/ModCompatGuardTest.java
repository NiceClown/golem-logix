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
    private static boolean clinitRan;

    static final class UninitializedProbeTarget {
        static {
            clinitRan = true;
        }
    }

    @Test
    void classProbeUsesInitializeFalse() {
        assertTrue(ModCompatGuard.classExists(UninitializedProbeTarget.class.getName()));
        assertFalse(clinitRan, "classExists must pass initialize = false so target classes never run <clinit>");
        assertFalse(ModCompatGuard.classExists("org.example.DefinitelyMissingClass"));
    }

    @Test
    void missingModDisablesSilentlyWithoutProbingClasses() {
        List<String> warnings = new ArrayList<>();
        AtomicInteger probes = new AtomicInteger();
        ModCompatGuard guard = ModCompatGuard.forTest("botania", () -> false,
                cls -> {
                    probes.incrementAndGet();
                    return true;
                }, warnings::add, "org.violetmoon.botania.api.mana.ManaReceiver");

        assertFalse(guard.isAvailable());
        assertFalse(guard.isAvailable());
        assertEquals(0, probes.get(), "absent mod must not probe classes");
        assertTrue(warnings.isEmpty(), "absent mod must not log warnings");
    }

    @Test
    void missingProbedClassReturnsFalseAndWarnsOnce() {
        List<String> warnings = new ArrayList<>();
        AtomicInteger probes = new AtomicInteger();
        ModCompatGuard guard = ModCompatGuard.forTest("botania", () -> true,
                cls -> {
                    probes.incrementAndGet();
                    return false;
                }, warnings::add, "org.violetmoon.botania.api.mana.capability.ManaSparkAttachable");

        assertFalse(guard.isAvailable());
        assertFalse(guard.isAvailable());
        assertEquals(1, probes.get(), "probe result should latch after first mismatch");
        assertEquals(1, warnings.size(), "missing class should log exactly one warning");
        assertTrue(warnings.get(0).contains("botania"));
        assertTrue(warnings.get(0).contains("ManaSparkAttachable"));
    }

    @Test
    void linkageErrorInGuardedActionReturnsFallbackAndLatchesDisabled() {
        List<String> warnings = new ArrayList<>();
        ModCompatGuard guard = ModCompatGuard.forTest("botania", () -> true, cls -> true,
                warnings::add, "org.violetmoon.botania.api.mana.ManaReceiver");

        assertTrue(guard.isAvailable());
        AtomicInteger invocations = new AtomicInteger();

        String result = guard.call(() -> {
            invocations.incrementAndGet();
            throw new NoSuchMethodError("org.violetmoon.botania.api.mana.ManaReceiver.receiveMana(I)V");
        }, "fallback");

        assertEquals("fallback", result);
        assertFalse(guard.isAvailable(), "LinkageError must latch integration disabled");
        assertEquals(1, warnings.size(), "LinkageError should log exactly one warning");
        assertTrue(warnings.get(0).contains("botania"));
        assertTrue(warnings.get(0).contains("NoSuchMethodError"));

        // Subsequent calls must short-circuit without invoking the broken bridge or logging again.
        assertFalse(guard.callBoolean(() -> {
            invocations.incrementAndGet();
            return true;
        }, false));
        guard.run(invocations::incrementAndGet);
        assertEquals(-1, guard.callInt(() -> {
            invocations.incrementAndGet();
            return 42;
        }, -1));
        assertEquals(1, invocations.get());
        assertEquals(1, warnings.size());
    }

    @Test
    void dependentClientGuardTracksParentDisableLatch() {
        List<String> warnings = new ArrayList<>();
        ModCompatGuard parent = ModCompatGuard.forTest("botania", () -> true, cls -> true,
                warnings::add, "org.violetmoon.botania.api.mana.ManaReceiver");
        ModCompatGuard client = ModCompatGuard.dependent("botania", parent::isAvailable,
                "java.lang.String");

        assertTrue(client.isAvailable());
        parent.disable(new NoClassDefFoundError("org/violetmoon/botania/api/mana/spark/ManaSpark"));
        assertFalse(client.isAvailable(), "dependent client guard must turn off when parent latches disabled");
    }

    @Test
    void unrelatedRuntimeExceptionsPropagateWithoutDisablingGuard() {
        List<String> warnings = new ArrayList<>();
        ModCompatGuard guard = ModCompatGuard.forTest("botania", () -> true, cls -> true,
                warnings::add, "org.violetmoon.botania.api.mana.ManaReceiver");

        assertThrows(IllegalStateException.class, () -> guard.run(() -> {
            throw new IllegalStateException("bug");
        }));
        assertTrue(guard.isAvailable(), "unrelated runtime exceptions must not disable the integration");
        assertTrue(warnings.isEmpty());
    }
}
