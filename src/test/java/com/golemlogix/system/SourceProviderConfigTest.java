package com.golemlogix.system;

import com.golemlogix.system.SourceProviderPolicy.CryoPumpMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourceProviderConfigTest {

    @Test
    void cryoPumpAutoFollowsEnabledMagicProviders() {
        assertTrue(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, false, false),
                "AUTO enables Cryo-Pump when no magic Source provider is active");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, true, false, false, false),
                "AUTO disables Cryo-Pump when Ars Nouveau Source is enabled");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, true, false, false),
                "AUTO disables Cryo-Pump when Cryo-Distillation is enabled");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, true, false),
                "AUTO disables Cryo-Pump when Thaumaturge Source is enabled");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, false, true, false),
                "AUTO disables Cryo-Pump when Occultism Source is enabled");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, false, false, true),
                "AUTO disables Cryo-Pump when Botania Source is enabled");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, true, true, true, true, true),
                "AUTO disables Cryo-Pump when all magic providers are enabled");
    }

    @Test
    void cryoPumpAlwaysAndNeverOverrideMagicProviders() {
        for (boolean ars : new boolean[]{false, true}) {
            for (boolean distill : new boolean[]{false, true}) {
                for (boolean thaum : new boolean[]{false, true}) {
                    for (boolean occ : new boolean[]{false, true}) {
                        for (boolean bot : new boolean[]{false, true}) {
                            assertTrue(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.ALWAYS, ars, distill, thaum, occ, bot),
                                    "ALWAYS enables Cryo-Pump regardless of magic mods");
                            assertFalse(SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.NEVER, ars, distill, thaum, occ, bot),
                                    "NEVER disables Cryo-Pump regardless of magic mods");
                        }
                    }
                }
            }
        }
    }

    @Test
    void cryoPumpForceOnToggleOverridesMode() {
        assertTrue(SourceProviderPolicy.isCryoPumpEnabled(
                        SourceProviderPolicy.effectiveCryoPumpMode(CryoPumpMode.AUTO, true),
                        true, false, false, false, false),
                "Force-ON toggle enables Cryo-Pump even when Ars Nouveau is active in AUTO mode");
        assertTrue(SourceProviderPolicy.isCryoPumpEnabled(
                        SourceProviderPolicy.effectiveCryoPumpMode(CryoPumpMode.NEVER, true),
                        true, true, true, true, true),
                "Force-ON toggle enables Cryo-Pump even over NEVER");
        assertFalse(SourceProviderPolicy.isCryoPumpEnabled(
                        SourceProviderPolicy.effectiveCryoPumpMode(CryoPumpMode.AUTO, false),
                        true, false, false, false, false),
                "Force-ON=false preserves AUTO hiding when a magic mod is active");
        assertTrue(SourceProviderPolicy.isCryoPumpEnabled(
                        SourceProviderPolicy.effectiveCryoPumpMode(CryoPumpMode.AUTO, false),
                        false, false, false, false, false),
                "Force-ON=false preserves AUTO activation when no magic mod is active");
    }

    @Test
    void cryoSourceJarAvailabilityMatchesEnabledProducers() {
        // Ars-only pack with default AUTO -> Cryo-Source Jar IS craftable (siphons from Ars Source Jars for Giga Jar / Reactor)
        boolean pumpArsOnly = SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, true, false, false, false);
        assertFalse(pumpArsOnly);
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(true, false, false, false, false, pumpArsOnly));

        // Modpack disables Ars Nouveau -> AUTO enables Cryo-Pump -> Cryo-Source Jar stays craftable
        boolean pumpArsDisabled = SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, false, false);
        assertTrue(pumpArsDisabled);
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, false, false, false, pumpArsDisabled));

        // Modpack enables Cryo-Pump ALWAYS alongside Ars -> Cryo-Source Jar stays craftable
        boolean pumpAlways = SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.ALWAYS, true, false, false, false);
        assertTrue(pumpAlways);
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(true, false, false, false, false, pumpAlways));

        // Distillation, Thaumaturge, or Occultism alone still provides Cryo-Source Jar even if Cryo-Pump is NEVER
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, true, false, false, false, false));
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, true, false, false, false));
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, false, true, false, false));

        // Occultism enabled + Cryo-Pump AUTO -> Cryo-Pump disabled, Cryo-Source Jar enabled
        boolean pumpOccultismOnly = SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, false, true, false);
        assertFalse(pumpOccultismOnly);
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, false, true, false, pumpOccultismOnly));

        // Botania enabled + Cryo-Pump AUTO -> Cryo-Pump disabled, Cryo-Source Jar enabled
        boolean pumpBotaniaOnly = SourceProviderPolicy.isCryoPumpEnabled(CryoPumpMode.AUTO, false, false, false, false, true);
        assertFalse(pumpBotaniaOnly);
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, false, false, true, pumpBotaniaOnly));

        // Botania alone still provides Cryo-Source Jar even if Cryo-Pump is NEVER
        assertTrue(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, false, false, true, false));

        // Every producer (including Ars Nouveau) disabled -> no Cryo-Source Jar producer active
        assertFalse(SourceProviderPolicy.isCryoSourceJarEnabled(false, false, false, false, false, false));
    }
}
