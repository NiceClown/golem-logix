package com.golemlogix.event;

/**
 * Pure-Java decision policy for granting the starter Occult Logistics Grimoire on first world join.
 * Kept free of Minecraft/NeoForge imports so unit tests can exercise every branch directly.
 */
public final class StarterBookPolicy {
    public static final String GIVEN_GUIDE_BOOK_KEY = "golem_logix:given_guide_book";

    /** Action to take for a player login: whether to set the persisted NBT flag and whether to give the book item. */
    public record Decision(boolean markPersistedFlag, boolean grantBook) {
    }

    private StarterBookPolicy() {
    }

    /**
     * Evaluates whether a logging-in player should be marked as having claimed the starter Grimoire
     * and whether a new Grimoire stack should be placed in their inventory.
     */
    public static Decision evaluate(boolean configEnabled, boolean alreadyFlagged, boolean alreadyHasBook) {
        if (!configEnabled || alreadyFlagged) {
            return new Decision(false, false);
        }
        return new Decision(true, !alreadyHasBook);
    }
}
