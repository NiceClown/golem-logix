package com.golemlogix;

import com.golemlogix.system.CryoPumpMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CryoPumpMathTest {

    @Test
    void catalystValuesAndExactCraftingRatios() {
        int snowball = CryoPumpMath.catalystSourceById("minecraft:snowball");
        int snowBlock = CryoPumpMath.catalystSourceById("minecraft:snow_block");
        int ice = CryoPumpMath.catalystSourceById("minecraft:ice");
        int packedIce = CryoPumpMath.catalystSourceById("minecraft:packed_ice");
        int blueIce = CryoPumpMath.catalystSourceById("minecraft:blue_ice");

        assertEquals(5, snowball);
        assertEquals(20, snowBlock);
        assertEquals(80, ice);
        assertEquals(720, packedIce);
        assertEquals(6480, blueIce);

        assertEquals(snowBlock, 4 * snowball, "4 snowballs must equal 1 snow block");
        assertEquals(packedIce, 9 * ice, "9 ice must equal 1 packed ice");
        assertEquals(blueIce, 9 * packedIce, "9 packed ice must equal 1 blue ice");
        assertEquals(blueIce, 81 * ice, "81 ice must equal 1 blue ice");
    }

    @Test
    void unknownAndNullItemsReturnZero() {
        assertEquals(0, CryoPumpMath.catalystSourceById("minecraft:stone"));
        assertEquals(0, CryoPumpMath.catalystSourceById("minecraft:water_bucket"));
        assertEquals(0, CryoPumpMath.catalystSourceById("minecraft:powder_snow_bucket"));
        assertEquals(0, CryoPumpMath.catalystSourceById("golem_logix:cryo_pump"));
        assertEquals(0, CryoPumpMath.catalystSourceById(""));
        assertEquals(0, CryoPumpMath.catalystSourceById(null));
    }

    @Test
    void catalystYieldsStayStrictlyBelowCryoMixerCosts() {
        assertTrue(CryoPumpMath.SNOW_BLOCK_SOURCE < CryoPumpMath.DEFAULT_MIXER_SNOW_CRYO,
                "Snow block yield (20) must be strictly less than Cryo-Mixer snow cost (25)");
        assertTrue(CryoPumpMath.ICE_SOURCE < CryoPumpMath.DEFAULT_MIXER_ICE_CRYO,
                "Ice yield (80) must be strictly less than Cryo-Mixer ice cost (100)");
    }

    @Test
    void batchTargetAndWaterLimitedProduction() {
        assertEquals(10, CryoPumpMath.batchTarget(20, false));
        assertEquals(10, CryoPumpMath.batchTarget(20, true));
        assertEquals(0, CryoPumpMath.batchTarget(1, false));
        assertEquals(1, CryoPumpMath.batchTarget(1, true));
        assertEquals(10, CryoPumpMath.batchTarget(21, false));
        assertEquals(11, CryoPumpMath.batchTarget(21, true));
        assertEquals(0, CryoPumpMath.batchTarget(0, false));
        assertEquals(0, CryoPumpMath.batchTarget(0, true));

        for (int rate : new int[]{0, 1, 2, 3, 19, 20, 21, 99, 10000}) {
            assertEquals(rate, CryoPumpMath.batchTarget(rate, false) + CryoPumpMath.batchTarget(rate, true),
                    "two half-second batches must sum to exact ratePerSecond=" + rate);
        }

        assertEquals(10, CryoPumpMath.maxBatchSource(10, 80, 1000, 10));
        assertEquals(4, CryoPumpMath.maxBatchSource(10, 80, 45, 10));
        assertEquals(3, CryoPumpMath.maxBatchSource(10, 3, 1000, 10));
        assertEquals(0, CryoPumpMath.maxBatchSource(10, 80, 9, 10));
        assertEquals(0, CryoPumpMath.maxBatchSource(10, 0, 1000, 10));
        assertEquals(0, CryoPumpMath.maxBatchSource(0, 80, 1000, 10));
    }
}
