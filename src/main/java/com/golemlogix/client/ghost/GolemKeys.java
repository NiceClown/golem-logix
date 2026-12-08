package com.golemlogix.client.ghost;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Keys that control the build projection (rebindable in the controls settings).
 * Y fixes it (Yes), N cancels it (No). While the projection is on, these keys
 * take priority over the same keys of other mods (see {@link GhostEvents#onKey}).
 */
public final class GolemKeys {
    /** Shown as "key.category.golem_logix.main". */
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(net.minecraft.resources.Identifier.fromNamespaceAndPath("golem_logix", "main"));
    public static final KeyMapping GHOST_CONFIRM = new KeyMapping("key.golem_logix.ghost_confirm",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);
    public static final KeyMapping GHOST_CANCEL = new KeyMapping("key.golem_logix.ghost_cancel",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);
    /** Opens the Portable Chronometer worn in the Curios slot or carried anywhere in the inventory (Ctrl+E). */
    public static final KeyMapping OPEN_CHRONOMETER = new KeyMapping("key.golem_logix.open_chronometer",
            KeyConflictContext.IN_GAME, net.neoforged.neoforge.client.settings.KeyModifier.CONTROL, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_E, CATEGORY);
    /** Opens the Brass Setting Caliper's Vernier Gimbal Dial to rotate the targeted block (R). */
    public static final KeyMapping CALIPER_ROTATE = new KeyMapping("key.golem_logix.caliper_rotate",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    /**
     * Formats {@link #CALIPER_ROTATE} for HUD hints and item tooltips. When the game language is English
     * but the OS keyboard layout is non-Latin (so GLFW reports e.g. Cyrillic 'К' for physical key R),
     * falls back to the Latin key letter so English UI stays readable.
     */
    public static net.minecraft.network.chat.Component caliperKeyDisplayName() {
        net.minecraft.network.chat.Component raw = CALIPER_ROTATE.getTranslatedKeyMessage();
        String s = raw.getString();
        if (s.length() == 1 && s.charAt(0) > 127) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            String lang = mc != null && mc.getLanguageManager() != null ? mc.getLanguageManager().getSelected() : "en_us";
            if (lang.startsWith("en")) {
                String keyName = CALIPER_ROTATE.getKey().getName();
                if (keyName.startsWith("key.keyboard.") && keyName.length() == "key.keyboard.".length() + 1) {
                    return net.minecraft.network.chat.Component.literal(
                            keyName.substring("key.keyboard.".length()).toUpperCase(java.util.Locale.ROOT));
                }
            }
        }
        return raw;
    }

    private GolemKeys() {
    }
}
