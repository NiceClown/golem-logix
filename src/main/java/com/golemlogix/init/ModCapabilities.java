package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.ManaSaturatorBlockEntity;
import com.golemlogix.blocks.SaturatorPartBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Automation access to the mod's blocks. Mana Saturator: an item onto the anvil and the finished plates through any part of the machine. */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID)
public final class ModCapabilities {
    private ModCapabilities() {
    }

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.MANA_SATURATOR.get(),
                (be, side) -> be.automationResources());
        event.registerBlock(Capabilities.Item.BLOCK,
                (level, pos, state, be, side) -> {
                    var controller = SaturatorPartBlock.controllerOf(pos, state);
                    return level.isLoaded(controller) && level.getBlockEntity(controller) instanceof ManaSaturatorBlockEntity saturator
                            ? saturator.automationResources() : null;
                },
                ModBlocks.SATURATOR_PART.get());
        // Pattern Provider: its return slots take what the machines hand back (into the network)
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.itemResources());
        // ...and its return tanks the fluids (a machine's fluid result for a job, or anything piped in)
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.fluidResources());
        // Interface: handing out stock and taking into the network, from any side
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.itemResources());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.fluidResources());
        // Cryo-Distillation Tower: blood goes in through any of its blocks
        event.registerBlock(Capabilities.Fluid.BLOCK,
                (level, pos, state, be, side) -> {
                    var tower = com.golemlogix.blocks.DistillationTowerBlock.entityOf(level, pos, state);
                    return tower == null ? null : tower.inputResources();
                },
                ModBlocks.CRYO_DISTILLATION_TOWER.get());
        // Cryo-Mixer: water and Cryo-Source go in through either block, the snow or ice comes out of the tray
        event.registerBlock(Capabilities.Fluid.BLOCK,
                (level, pos, state, be, side) -> {
                    var mixer = com.golemlogix.blocks.CryoMixerBlock.entityOf(level, pos, state);
                    return mixer == null ? null : mixer.fluidResources();
                },
                ModBlocks.CRYO_MIXER.get());
        event.registerBlock(Capabilities.Item.BLOCK,
                (level, pos, state, be, side) -> {
                    var mixer = com.golemlogix.blocks.CryoMixerBlock.entityOf(level, pos, state);
                    return mixer == null ? null : mixer.itemResources();
                },
                ModBlocks.CRYO_MIXER.get());
        // Copper Tank: one tank from every side; as an item, the fluid it carries (buckets, the terminal, other mods' machines)
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.COPPER_TANK.get(), (be, side) -> be.tank());
        event.registerItem(Capabilities.Fluid.ITEM, (stack, access) -> new com.golemlogix.items.CopperTankItem.Contents(access),
                ModBlocks.COPPER_TANK.get().asItem());
        // Cryo-Pump: water in via pipes/buckets from any side; snow/ice catalysts insert-only from any side
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CRYO_PUMP.get(), (be, side) -> be.fluidResources());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.CRYO_PUMP.get(), (be, side) -> be.itemResources());
        // Thaumaturge Essentia capabilities for the Essentia Cryo-Cauldron (only when Thaumaturge is loaded)
        com.golemlogix.integration.thaumaturge.ThaumaturgeCompat.registerCapabilities(event);
        // Occultism machines: Prometheus Cage (both halves insert-only Spirit Gems) & Ouija Board (strict input/output routing)
        event.registerBlock(Capabilities.Item.BLOCK,
                (level, pos, state, be, side) -> {
                    var cage = com.golemlogix.blocks.PrometheusCageBlock.entityOf(level, pos, state);
                    return cage == null ? null : cage.itemResources(side);
                },
                ModBlocks.PROMETHEUS_CAGE.get());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.OUIJA_BOARD.get(),
                (be, side) -> be.itemResources());
        // Copper Reel Rewinder: external pipes/hoppers insert only into input queue and extract only from output slots
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.REEL_REWINDER.get(),
                (be, side) -> be.itemResources());
        // Botania ManaReceiver & ManaSparkAttachable reflective capabilities (only when Botania is loaded)
        com.golemlogix.integration.botania.BotaniaCompat.registerCapabilities(event);
    }
}
