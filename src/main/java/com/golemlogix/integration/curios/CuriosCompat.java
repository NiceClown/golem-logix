package com.golemlogix.integration.curios;

import com.golemlogix.integration.ModCompatGuard;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fork-safe soft-dependency entry point for Curios ({@code modId = "curios"}).
 * Contains ZERO Curios imports so Golem Logix boots and runs cleanly without Curios or with an incompatible fork.
 */
public final class CuriosCompat {
    public static final String MOD_ID = "curios";
    private static final ModCompatGuard GUARD = new ModCompatGuard(
            MOD_ID,
            "top.theillusivec4.curios.api.CuriosApi",
            "top.theillusivec4.curios.api.SlotResult");

    private CuriosCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    /** The Chronometer worn in a Curios slot (the live stack: charge changes go to the slot), or EMPTY. */
    public static ItemStack chronometer(Player player) {
        return GUARD.call("chronometer", () -> CuriosBridge.chronometer(player), ItemStack.EMPTY);
    }

    /** Puts the stack into the player's Chronometer slot (game tests); false if the player has no such slot. */
    public static boolean wear(Player player, ItemStack stack) {
        return GUARD.call("wear", () -> CuriosBridge.wear(player, stack), false);
    }

    /** What Curios gives this player (for test messages): the slot ids of its inventory, or "no inventory". */
    public static String describe(Player player) {
        return GUARD.call("describe", () -> CuriosBridge.describe(player), "no inventory");
    }
}
