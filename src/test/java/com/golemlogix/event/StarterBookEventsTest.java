package com.golemlogix.event;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarterBookEventsTest {

    @Test
    void grantsOnceOnFirstJoinAndNeverDuplicatesAfterFlagIsPersisted() {
        assertEquals("golem_logix:given_guide_book", StarterBookPolicy.GIVEN_GUIDE_BOOK_KEY);

        StarterBookPolicy.Decision firstJoin = StarterBookPolicy.evaluate(true, false, false);
        assertTrue(firstJoin.markPersistedFlag(), "First join should set the persisted flag");
        assertTrue(firstJoin.grantBook(), "First join should grant the starter Grimoire");

        // Relogging or respawning after death preserves PlayerPersisted -> alreadyFlagged == true
        StarterBookPolicy.Decision relogOrRespawn = StarterBookPolicy.evaluate(true, true, false);
        assertFalse(relogOrRespawn.markPersistedFlag(), "Subsequent logins must not re-claim the flag");
        assertFalse(relogOrRespawn.grantBook(), "Relog or respawn must never grant a duplicate Grimoire");
    }

    @Test
    void skipsGrantWhenPlayerAlreadyCarriesBookOrConfigIsDisabled() {
        StarterBookPolicy.Decision alreadyCarrying = StarterBookPolicy.evaluate(true, false, true);
        assertTrue(alreadyCarrying.markPersistedFlag(), "Flag should still be marked when player already holds a Grimoire");
        assertFalse(alreadyCarrying.grantBook(), "Must not duplicate when player already carries a Grimoire");

        StarterBookPolicy.Decision disabled = StarterBookPolicy.evaluate(false, false, false);
        assertFalse(disabled.markPersistedFlag(), "Config-disabled login must not mark the flag");
        assertFalse(disabled.grantBook(), "Config-disabled login must not grant a Grimoire");
    }
}
