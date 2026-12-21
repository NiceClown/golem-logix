package com.golemlogix.system;

import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-JVM unit tests for Copper Reel Rewinder throughput/source scaling, UpgradeSpec.REEL_REWINDER,
 * and RedstoneMode cycling invariants used by both the Rewinder and Brass Setting Caliper.
 */
class ReelRewinderAndCaliperTest {

    @Test
    void rewinderThroughputScalesSmoothlyFrom0To28Upgrades() {
        assertEquals(4, ReelRewinderMath.interval(0));
        assertEquals(128, ReelRewinderMath.itemsPerOperation(0));
        assertEquals(4_000, ReelRewinderMath.fluidPerOperation(0));

        assertEquals(1, ReelRewinderMath.interval(28));
        assertEquals(65_536, ReelRewinderMath.itemsPerOperation(28));
        assertEquals(256_000, ReelRewinderMath.fluidPerOperation(28));

        // Clamping out-of-range inputs
        assertEquals(128, ReelRewinderMath.itemsPerOperation(-5));
        assertEquals(65_536, ReelRewinderMath.itemsPerOperation(99));
        assertEquals(4_000, ReelRewinderMath.fluidPerOperation(-1));
        assertEquals(256_000, ReelRewinderMath.fluidPerOperation(50));

        // Strict monotonic effective per-tick throughput across 0..28
        double prevItemsPerTick = 0.0;
        double prevFluidPerTick = 0.0;
        for (int s = 0; s <= UpgradeSpec.BUS_MAX_SPEED; s++) {
            int interval = ReelRewinderMath.interval(s);
            assertTrue(interval >= 1 && interval <= 4);
            double itemsPerTick = (double) ReelRewinderMath.itemsPerOperation(s) / interval;
            double fluidPerTick = (double) ReelRewinderMath.fluidPerOperation(s) / interval;
            assertTrue(itemsPerTick > prevItemsPerTick, "items/t must increase at speed " + s);
            assertTrue(fluidPerTick > prevFluidPerTick, "fluid/t must increase at speed " + s);
            prevItemsPerTick = itemsPerTick;
            prevFluidPerTick = fluidPerTick;
        }
    }

    @Test
    void rewinderSourceCostIsZeroWhenIdleAndProportionalWhenActive() {
        assertEquals(0, ReelRewinderMath.sourceCost(0, 0));
        assertEquals(1, ReelRewinderMath.sourceCost(1, 0));
        assertEquals(1, ReelRewinderMath.sourceCost(128, 0));
        assertEquals(1, ReelRewinderMath.sourceCost(0, 4_000));
        int fullItemsCost = ReelRewinderMath.sourceCost(65_536, 0);
        assertTrue(fullItemsCost > 1 && fullItemsCost <= ReelRewinderMath.MAX_SOURCE_COST_PER_OP);
        int fullFluidCost = ReelRewinderMath.sourceCost(0, 256_000);
        assertTrue(fullFluidCost > 1 && fullFluidCost <= ReelRewinderMath.MAX_SOURCE_COST_PER_OP);
        assertEquals(ReelRewinderMath.MAX_SOURCE_COST_PER_OP, ReelRewinderMath.sourceCost(10_000_000, 0));
    }

    @Test
    void rewinderUpgradeSpecAccepts28StackedSpeedAnd1Redstone() {
        UpgradeSpec spec = UpgradeSpec.REEL_REWINDER;
        assertEquals(2, spec.slots());
        assertEquals(UpgradeType.SPEED, spec.typeAt(0));
        assertEquals(UpgradeType.REDSTONE, spec.typeAt(1));
        assertEquals(28, spec.max(UpgradeType.SPEED));
        assertEquals(28, spec.perSlot(UpgradeType.SPEED));
        assertEquals(1, spec.max(UpgradeType.REDSTONE));
        assertEquals(1, spec.perSlot(UpgradeType.REDSTONE));
        assertEquals(0, spec.max(UpgradeType.CRAFTING));
        assertEquals(0, spec.max(UpgradeType.FUZZY));
        assertEquals(0, spec.max(UpgradeType.TEMPER));
    }

    @Test
    void redstoneModeByIdAndCaliperTargetUpgradeCapsAreConsistent() {
        for (RedstoneMode mode : RedstoneMode.values()) {
            assertEquals(mode, RedstoneMode.byId(mode.ordinal()));
        }
        // Caliper clamps desired upgrade counts by target UpgradeSpec.max(type)
        assertEquals(4, Math.min(28, UpgradeSpec.INTERFACE.max(UpgradeType.SPEED)));
        assertEquals(28, Math.min(28, UpgradeSpec.EXPORT_BUS.max(UpgradeType.SPEED)));
        assertEquals(28, Math.min(28, UpgradeSpec.REEL_REWINDER.max(UpgradeType.SPEED)));
        assertEquals(0, Math.min(28, UpgradeSpec.REDSTONE_ONLY.max(UpgradeType.SPEED)));
        assertEquals(1, Math.min(1, UpgradeSpec.REDSTONE_ONLY.max(UpgradeType.REDSTONE)));
    }

    @Test
    void caliperDialSectorGeometryMapsDeadzoneAndCompassAnglesDeterministically() {
        // Inside 24px deadzone returns -1
        assertEquals(-1, CaliperRotations.DialMath.sectorForOffset(0.0, 0.0, 4, 24.0));
        assertEquals(-1, CaliperRotations.DialMath.sectorForOffset(16.0, 16.0, 4, 24.0)); // hypot ~22.6 < 24
        assertEquals(-1, CaliperRotations.DialMath.sectorForOffset(40.0, 0.0, 0, 24.0));

        // 4 cardinal sectors clockwise from 12 o'clock: 0=Top(N), 1=Right(E), 2=Bottom(S), 3=Left(W)
        assertEquals(0, CaliperRotations.DialMath.sectorForOffset(0.0, -50.0, 4, 24.0));
        assertEquals(1, CaliperRotations.DialMath.sectorForOffset(50.0, 0.0, 4, 24.0));
        assertEquals(2, CaliperRotations.DialMath.sectorForOffset(0.0, 50.0, 4, 24.0));
        assertEquals(3, CaliperRotations.DialMath.sectorForOffset(-50.0, 0.0, 4, 24.0));

        // 8 sectors (ROTATION_16 45-degree steps): diagonals map cleanly
        assertEquals(0, CaliperRotations.DialMath.sectorForOffset(0.0, -50.0, 8, 24.0));
        assertEquals(1, CaliperRotations.DialMath.sectorForOffset(40.0, -40.0, 8, 24.0));
        assertEquals(2, CaliperRotations.DialMath.sectorForOffset(50.0, 0.0, 8, 24.0));
        assertEquals(3, CaliperRotations.DialMath.sectorForOffset(40.0, 40.0, 8, 24.0));
        assertEquals(4, CaliperRotations.DialMath.sectorForOffset(0.0, 50.0, 8, 24.0));
        assertEquals(5, CaliperRotations.DialMath.sectorForOffset(-40.0, 40.0, 8, 24.0));
        assertEquals(6, CaliperRotations.DialMath.sectorForOffset(-50.0, 0.0, 8, 24.0));
        assertEquals(7, CaliperRotations.DialMath.sectorForOffset(-40.0, -40.0, 8, 24.0));

        // Cyclic scroll wheel stepping wraps cleanly in both directions
        assertEquals(1, CaliperRotations.DialMath.stepIndex(0, 1, 6));
        assertEquals(5, CaliperRotations.DialMath.stepIndex(0, -1, 6));
        assertEquals(0, CaliperRotations.DialMath.stepIndex(5, 1, 6));
        assertEquals(6, CaliperRotations.DialMath.stepIndex(-1, -1, 7));
        assertEquals(-1, CaliperRotations.DialMath.stepIndex(0, 1, 0));
    }

    @Test
    void rewinderDiscRecordingBudgetScalesSmoothlyTo1000Source() {
        assertEquals(1_000, ReelRewinderMath.DISC_RECORD_SOURCE);
        assertEquals(50, ReelRewinderMath.discSourcePerOperation(0));
        assertEquals(1_000, ReelRewinderMath.discSourcePerOperation(28));
        assertEquals(50, ReelRewinderMath.discSourcePerOperation(-3));
        assertEquals(1_000, ReelRewinderMath.discSourcePerOperation(99));

        double prevRate = 0.0;
        for (int s = 0; s <= UpgradeSpec.BUS_MAX_SPEED; s++) {
            int perOp = ReelRewinderMath.discSourcePerOperation(s);
            assertTrue(perOp >= 50 && perOp <= ReelRewinderMath.DISC_RECORD_SOURCE);
            double rate = (double) perOp / ReelRewinderMath.interval(s);
            assertTrue(rate > prevRate, "disc Source/t must increase at speed " + s);
            prevRate = rate;
        }

        assertEquals("0", ReelRewinderMath.formatPerTick(0, 4));
        assertEquals("0.3", ReelRewinderMath.formatPerTick(1, 4));
        assertEquals("0.5", ReelRewinderMath.formatPerTick(2, 4));
        assertEquals("12.5", ReelRewinderMath.formatPerTick(50, 4));
        assertEquals("32", ReelRewinderMath.formatPerTick(128, 4));
        assertEquals("39.3", ReelRewinderMath.formatPerTick(118, 3));
        assertEquals("999.8", ReelRewinderMath.formatPerTick(3_999, 4));
        assertEquals("1.0k", ReelRewinderMath.formatPerTick(39_999, 40));
        assertEquals("1.0k", ReelRewinderMath.formatPerTick(4_000, 4));
        assertEquals("1.0k", ReelRewinderMath.formatPerTick(1_000, 1));
        assertEquals("256.0k", ReelRewinderMath.formatPerTick(256_000, 1));
    }

    @Test
    void unconditionalCoreRecipesUseNoIntegrationOnlyItems() throws Exception {
        Path recipeDir = Path.of("src/main/resources/data/golem_logix/recipe");
        assertTrue(Files.isDirectory(recipeDir), "Recipe directory missing: " + recipeDir.toAbsolutePath());

        Path rewinder = recipeDir.resolve("copper_reel_rewinder.json");
        assertTrue(Files.isRegularFile(rewinder), "Missing copper_reel_rewinder.json");
        String rewinderJson = Files.readString(rewinder);
        assertTrue(rewinderJson.contains("\"golem_logix:copper_disk_1k\""),
                "copper_reel_rewinder.json must use golem_logix:copper_disk_1k");
        assertFalse(rewinderJson.contains("raw_copper_mind"),
                "copper_reel_rewinder.json must not reference raw_copper_mind");

        List<String> forbidden = List.of(
                "raw_iron_mind", "raw_copper_mind", "raw_snow_mind",
                "torn_iron_mind", "torn_copper_mind", "torn_snow_mind",
                "ars_nouveau:", "create:", "botania:", "occultism:", "thaumaturge:", "neovitae:"
        );
        int scanned = 0;
        try (Stream<Path> files = Files.list(recipeDir)) {
            for (Path file : files.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".json")).toList()) {
                String content = Files.readString(file);
                if (content.contains("\"neoforge:conditions\"")) {
                    continue;
                }
                scanned++;
                for (String token : forbidden) {
                    assertFalse(content.contains(token),
                            file.getFileName() + " has no neoforge:conditions but references " + token);
                }
            }
        }
        assertTrue(scanned >= 10, "Expected at least 10 unconditional core recipes, scanned " + scanned);
    }
}
