package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blocks.AtlasCoreBlock;
import com.golemlogix.blocks.CardCatalogBlock;
import com.golemlogix.blocks.CatalogPartBlock;
import com.golemlogix.blocks.ChannelCounterBlock;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.CryoMainframeBlock;
import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.blocks.DistillationTowerBlock;
import com.golemlogix.blocks.EssentiaCauldronBlock;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.blocks.MainframePartBlock;
import com.golemlogix.blocks.ManaSaturatorBlock;
import com.golemlogix.blocks.OuijaBoardBlock;
import com.golemlogix.blocks.PatternProviderBlock;
import com.golemlogix.blocks.PrometheusCageBlock;
import com.golemlogix.blocks.ReelRewinderBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.blocks.VisCondenserBlock;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade tooltips (an optional dependency). The class is loaded only when Jade is installed.
 */
@WailaPlugin
public class GolemJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        try {
            // channel numbers come from the server's network, as AE2 sends its grid state (also for blocks without a block entity)
            registration.registerBlockDataProvider(ChannelProvider.INSTANCE, Block.class);
            registration.registerBlockDataProvider(CryoJarProvider.INSTANCE, CryoJarBlock.class);
            registration.registerBlockDataProvider(DistillationTowerProvider.INSTANCE, DistillationTowerBlock.class);
            registration.registerBlockDataProvider(VisCondenserProvider.INSTANCE, VisCondenserBlock.class);
            registration.registerBlockDataProvider(EssentiaCauldronProvider.INSTANCE, EssentiaCauldronBlock.class);
            registration.registerBlockDataProvider(CryoPumpProvider.INSTANCE, CryoPumpBlock.class);
            registration.registerBlockDataProvider(PrometheusCageProvider.INSTANCE, PrometheusCageBlock.class);
            registration.registerBlockDataProvider(OuijaBoardProvider.INSTANCE, OuijaBoardBlock.class);
            registration.registerBlockDataProvider(LogicalManaReceiverProvider.INSTANCE, LogicalManaReceiverBlock.class);
            registration.registerBlockDataProvider(ChannelCounterProvider.INSTANCE, ChannelCounterBlock.class);
            registration.registerBlockDataProvider(CryoVoidValveProvider.INSTANCE, CryoVoidValveBlock.class);
            registration.registerBlockDataProvider(ReelRewinderProvider.INSTANCE, ReelRewinderBlock.class);
            registration.registerBlockDataProvider(PatternProviderProvider.INSTANCE, PatternProviderBlock.class);
            registration.registerBlockDataProvider(DriveBayProvider.INSTANCE, CopperDriveBayBlock.class);
        } catch (LinkageError e) {
            GolemLogixMod.LOGGER.warn("Disabling Golem Logix Jade server providers after API mismatch: {}", e.toString());
        }
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        try {
            registration.registerBlockComponent(CoreProvider.INSTANCE, AtlasCoreBlock.class);
            registration.registerBlockComponent(CryoJarProvider.INSTANCE, CryoJarBlock.class);
            registration.registerBlockComponent(DistillationTowerProvider.INSTANCE, DistillationTowerBlock.class);
            registration.registerBlockComponent(VisCondenserProvider.INSTANCE, VisCondenserBlock.class);
            registration.registerBlockComponent(EssentiaCauldronProvider.INSTANCE, EssentiaCauldronBlock.class);
            registration.registerBlockComponent(CryoPumpProvider.INSTANCE, CryoPumpBlock.class);
            registration.registerBlockComponent(PrometheusCageProvider.INSTANCE, PrometheusCageBlock.class);
            registration.registerBlockComponent(OuijaBoardProvider.INSTANCE, OuijaBoardBlock.class);
            registration.registerBlockComponent(LogicalManaReceiverProvider.INSTANCE, LogicalManaReceiverBlock.class);
            registration.registerBlockComponent(ChannelCounterProvider.INSTANCE, ChannelCounterBlock.class);
            registration.registerBlockComponent(CryoVoidValveProvider.INSTANCE, CryoVoidValveBlock.class);
            registration.registerBlockComponent(ReelRewinderProvider.INSTANCE, ReelRewinderBlock.class);
            registration.registerBlockComponent(PatternProviderProvider.INSTANCE, PatternProviderBlock.class);
            registration.registerBlockComponent(DriveBayProvider.INSTANCE, CopperDriveBayBlock.class);
            registration.registerBlockComponent(SaturatorProvider.INSTANCE, ManaSaturatorBlock.class);
            registration.registerBlockComponent(SaturatorProvider.INSTANCE, SaturatorPartBlock.class);
            registration.registerBlockComponent(MainframeProvider.INSTANCE, CryoMainframeBlock.class);
            registration.registerBlockComponent(MainframeProvider.INSTANCE, MainframePartBlock.class);
            registration.registerBlockComponent(CatalogProvider.INSTANCE, CardCatalogBlock.class);
            registration.registerBlockComponent(CatalogProvider.INSTANCE, CatalogPartBlock.class);
            // channels on all network nodes (devices, pipes, bushings, expanders): the provider picks the mod's blocks itself
            registration.registerBlockComponent(ChannelProvider.INSTANCE, Block.class);
        } catch (LinkageError e) {
            GolemLogixMod.LOGGER.warn("Disabling Golem Logix Jade client providers after API mismatch: {}", e.toString());
        }
    }
}
