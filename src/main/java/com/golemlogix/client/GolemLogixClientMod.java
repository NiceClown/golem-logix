package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client entrypoint enabling the in-game NeoForge Mods -> Golem Logix -> Config screen.
 */
@Mod(value = GolemLogixMod.MOD_ID, dist = Dist.CLIENT)
public final class GolemLogixClientMod {
    public GolemLogixClientMod(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
