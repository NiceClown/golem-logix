package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiblockTargetResolverTest {

    public record DummyPos(int x, int y, int z) {
    }

    public static final class MasterPosDummy {
        private final DummyPos master;

        MasterPosDummy(DummyPos master) {
            this.master = master;
        }

        public DummyPos getMasterPos() {
            return master;
        }
    }

    public static final class MainPosDummy {
        private final DummyPos main;

        MainPosDummy(DummyPos main) {
            this.main = main;
        }

        public DummyPos getMainPos() {
            return main;
        }
    }

    public static final class ThrowingThenFallbackDummy {
        private final DummyPos fallback;

        ThrowingThenFallbackDummy(DummyPos fallback) {
            this.fallback = fallback;
        }

        public DummyPos getMasterPos() {
            throw new AssertionError("unformed multiblock");
        }

        public DummyPos getControllerPos() {
            return fallback;
        }
    }

    public static final class InvalidSignatureDummy {
        public static DummyPos getMasterPos() {
            return new DummyPos(1, 2, 3);
        }

        public DummyPos getMainPos(int extraArg) {
            return new DummyPos(1, 2, 3);
        }

        public String getControllerPos() {
            return "not-a-pos";
        }
    }

    @Test
    void probesMasterPosAndMainPosAndCachesMethodList() {
        DummyPos master = new DummyPos(12, 66, 10);

        List<Method> first = MultiblockProbeSupport.masterMethodsFor(MasterPosDummy.class, DummyPos.class);
        List<Method> second = MultiblockProbeSupport.masterMethodsFor(MasterPosDummy.class, DummyPos.class);
        assertEquals(1, first.size());
        assertSame(first, second);

        DummyPos foundMaster = MultiblockProbeSupport.probeFirst(new MasterPosDummy(master), first,
                raw -> raw instanceof DummyPos p ? p : null);
        assertEquals(master, foundMaster);

        List<Method> mainMethods = MultiblockProbeSupport.masterMethodsFor(MainPosDummy.class, DummyPos.class);
        DummyPos foundMain = MultiblockProbeSupport.probeFirst(new MainPosDummy(master), mainMethods,
                raw -> raw instanceof DummyPos p ? p : null);
        assertEquals(master, foundMain);
    }

    @Test
    void catchesThrowablesAndFallsThroughToNextGetter() {
        DummyPos controller = new DummyPos(0, 66, 1);
        List<Method> methods = MultiblockProbeSupport.masterMethodsFor(ThrowingThenFallbackDummy.class, DummyPos.class);
        assertEquals(2, methods.size());

        DummyPos resolved = MultiblockProbeSupport.probeFirst(new ThrowingThenFallbackDummy(controller), methods,
                raw -> raw instanceof DummyPos p ? p : null);
        assertEquals(controller, resolved);
    }

    @Test
    void rejectsInvalidSignaturesAndEnforcesOverflowSafeDistanceBounds() {
        assertTrue(MultiblockProbeSupport.masterMethodsFor(InvalidSignatureDummy.class, DummyPos.class).isEmpty());
        assertNull(MultiblockProbeSupport.probeFirst(new InvalidSignatureDummy(), List.of(), raw -> raw));

        assertFalse(MultiblockProbeSupport.isValidMasterOffset(10, 64, 10, 10, 64, 10));
        assertTrue(MultiblockProbeSupport.isValidMasterOffset(10, 64, 10, 10 + 32, 64, 10));
        assertFalse(MultiblockProbeSupport.isValidMasterOffset(10, 64, 10, 10 + 33, 64, 10));
        assertFalse(MultiblockProbeSupport.isValidMasterOffset(10, 64, 10, 10 + 23, 64 + 23, 10)); // 529+529=1058 > 1024
        assertFalse(MultiblockProbeSupport.isValidMasterOffset(10, 64, 10, Integer.MAX_VALUE, 64, 10));
        assertFalse(MultiblockProbeSupport.isValidMasterOffset(10, 64, 10, Integer.MIN_VALUE, 64, 10));
    }

    @Test
    void fallbackRankingPrefersMenuProviderThenNearestThenDeterministicCoords() {
        assertTrue(MultiblockProbeSupport.isBetterFallback(true, 3, 1, 1, 1, false, 1, 1, 0, 0, true));
        assertFalse(MultiblockProbeSupport.isBetterFallback(false, 1, 1, 0, 0, true, 3, 1, 1, 1, true));
        assertTrue(MultiblockProbeSupport.isBetterFallback(true, 1, 1, 0, 0, true, 3, 1, 1, 1, true));
        assertTrue(MultiblockProbeSupport.isBetterFallback(false, 1, -1, 0, 0, false, 1, 1, 0, 0, true));
        assertTrue(MultiblockProbeSupport.isBetterFallback(false, 2, 0, 0, 0, true, 1, 0, 0, 0, false));
    }
}
