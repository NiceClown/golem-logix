package com.golemlogix.system;

import com.golemlogix.upgrade.UpgradeSpec;
import com.golemlogix.upgrade.UpgradeType;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OccultismMachinesTest {

    @Test
    void spiritGemEnchantmentAndAnvilPolicy() {
        assertTrue(OccultismMachineMath.isSpiritGemEnchantmentAllowed(OccultismMachineMath.ENCHANTMENT_UNBREAKING));
        assertFalse(OccultismMachineMath.isSpiritGemEnchantmentAllowed(OccultismMachineMath.ENCHANTMENT_MENDING));
        assertFalse(OccultismMachineMath.isSpiritGemEnchantmentAllowed("minecraft:efficiency"));
        assertFalse(OccultismMachineMath.isSpiritGemEnchantmentAllowed(null));

        assertTrue(OccultismMachineMath.isSpiritGemAnvilBlocked(true, true, false));
        assertTrue(OccultismMachineMath.isSpiritGemAnvilBlocked(true, false, true));
        assertTrue(OccultismMachineMath.isSpiritGemAnvilBlocked(true, true, true));
        assertFalse(OccultismMachineMath.isSpiritGemAnvilBlocked(true, false, false));
        assertFalse(OccultismMachineMath.isSpiritGemAnvilBlocked(false, true, true));

        assertEquals(15000L, OccultismMachineMath.remainingSpiritSource(150, 100));
        assertEquals(50000L, OccultismMachineMath.remainingSpiritSource(
                OccultismMachineMath.DJINNI_DEFAULT_DURABILITY, 100));
        assertEquals(150000L, OccultismMachineMath.remainingSpiritSource(
                OccultismMachineMath.AFRIT_DEFAULT_DURABILITY, 100));
        assertEquals(500000L, OccultismMachineMath.remainingSpiritSource(
                OccultismMachineMath.MARID_DEFAULT_DURABILITY, 100));
        assertEquals(0L, OccultismMachineMath.remainingSpiritSource(0, 100));
        assertEquals(0L, OccultismMachineMath.remainingSpiritSource(10, 0));
    }

    @Test
    void prometheusRateScalingAndProportionalDurabilityDrain() {
        assertEquals(20.0, OccultismMachineMath.prometheusRatePerSecond(
                OccultismMachineMath.FOLIOT_DEFAULT_RATE, 0, 1.0), 1e-9);
        assertEquals(40.0, OccultismMachineMath.prometheusRatePerSecond(
                OccultismMachineMath.FOLIOT_DEFAULT_RATE, 1, 1.0), 1e-9);
        assertEquals(100.0, OccultismMachineMath.prometheusRatePerSecond(
                OccultismMachineMath.FOLIOT_DEFAULT_RATE, 4, 1.0), 1e-9);
        assertEquals(7250.0, OccultismMachineMath.prometheusRatePerSecond(
                OccultismMachineMath.MARID_DEFAULT_RATE, 28, 1.0), 1e-9);
        assertEquals(0.0, OccultismMachineMath.prometheusRatePerSecond(0, 4, 1.0), 1e-9);

        // Proportional durability drain: 100 Source / durability means drain scales identically with Source/s
        int sourcePerDur = 100;
        double basePerSec = OccultismMachineMath.prometheusRatePerSecond(
                OccultismMachineMath.DJINNI_DEFAULT_RATE, 0, 1.0); // 50 Source/s -> 0.5 dur/s
        double boostedPerSec = OccultismMachineMath.prometheusRatePerSecond(
                OccultismMachineMath.DJINNI_DEFAULT_RATE, 3, 1.0); // 200 Source/s -> 2.0 dur/s
        assertEquals(5, (int) Math.round((basePerSec * 10.0) / sourcePerDur),
                "10s at 50 Source/s drains 5 durability");
        assertEquals(20, (int) Math.round((boostedPerSec * 10.0) / sourcePerDur),
                "10s at 200 Source/s (3 co-processors) drains 20 durability (4x base)");

        Random rng = new Random(42L);
        assertEquals(100, OccultismMachineMath.rollUnbreakingDamage(100, 0, rng::nextDouble));
        assertEquals(0, OccultismMachineMath.rollUnbreakingDamage(0, 3, rng::nextDouble));
        int unbreaking3 = OccultismMachineMath.rollUnbreakingDamage(4000, 3, rng::nextDouble);
        assertTrue(unbreaking3 > 850 && unbreaking3 < 1150,
                "Expected ~1000 damage out of 4000 with Unbreaking III, got " + unbreaking3);
    }

    @Test
    void ouijaCraftSpeedScalingFireBarAndUpgradeSpecs() {
        assertEquals(100, OccultismMachineMath.ouijaTicksForCraft(100, 0));
        assertEquals(50, OccultismMachineMath.ouijaTicksForCraft(100, 1));
        assertEquals(33, OccultismMachineMath.ouijaTicksForCraft(100, 2));
        assertEquals(25, OccultismMachineMath.ouijaTicksForCraft(100, 3));
        assertEquals(20, OccultismMachineMath.ouijaTicksForCraft(100, 4));
        assertEquals(1, OccultismMachineMath.ouijaTicksForCraft(1, 4));

        // Fire Bar 16-charge reload math: 1 igniter durability -> 16 charges -> reloads before craft #1 and #17
        int charges = 0;
        int igniterUses = 0;
        for (int craft = 1; craft <= 32; craft++) {
            if (charges <= 0) {
                igniterUses++;
                charges = 16;
            }
            charges--;
        }
        assertEquals(2, igniterUses, "32 crafts consume exactly 2 igniter durability (16 charges each)");
        assertEquals(0, charges, "32nd craft leaves Fire Bar at 0 charges");

        assertEquals(1, UpgradeSpec.PROMETHEUS_CAGE.slots());
        assertEquals(UpgradeType.SPEED, UpgradeSpec.PROMETHEUS_CAGE.typeAt(0));
        assertEquals(UpgradeSpec.BUS_MAX_SPEED, UpgradeSpec.PROMETHEUS_CAGE.perSlot(UpgradeType.SPEED));
        assertFalse(UpgradeSpec.PROMETHEUS_CAGE.redstone());

        assertEquals(5, UpgradeSpec.OUIJA_BOARD.slots());
        assertEquals(UpgradeType.SPEED, UpgradeSpec.OUIJA_BOARD.typeAt(0));
        assertEquals(UpgradeType.SPEED, UpgradeSpec.OUIJA_BOARD.typeAt(3));
        assertEquals(UpgradeType.REDSTONE, UpgradeSpec.OUIJA_BOARD.typeAt(4));
        assertEquals(1, UpgradeSpec.OUIJA_BOARD.perSlot(UpgradeType.SPEED));
    }
}
