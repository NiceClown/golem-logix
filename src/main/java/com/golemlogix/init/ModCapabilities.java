package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.ManaSaturatorBlockEntity;
import com.golemlogix.blocks.SaturatorPartBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Automation access to the mod's blocks. Mana Saturator: an item onto the anvil and the finished plates through any part of the machine. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModCapabilities {
    private ModCapabilities() {
    }

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.MANA_SATURATOR.get(),
                (be, side) -> be.automation());
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) -> {
                    var controller = SaturatorPartBlock.controllerOf(pos, state);
                    return level.isLoaded(controller) && level.getBlockEntity(controller) instanceof ManaSaturatorBlockEntity saturator
                            ? saturator.automation() : null;
                },
                ModBlocks.SATURATOR_PART.get());
        // Pattern Provider: its return slots take what the machines hand back (into the network)
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.automation());
        // ...and its return tanks the fluids (a machine's fluid result for a job, or anything piped in)
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.fluidReturns());
        // Interface: handing out stock and taking into the network, from any side
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.fluids());
        // Cryo-Distillation Tower: blood goes in through any of its blocks
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> {
                    var tower = com.golemlogix.blocks.DistillationTowerBlock.entityOf(level, pos, state);
                    return tower == null ? null : tower.input();
                },
                ModBlocks.CRYO_DISTILLATION_TOWER.get());
        // Cryo-Mixer: water and Cryo-Source go in through either block, the snow or ice comes out of the tray
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> {
                    var mixer = com.golemlogix.blocks.CryoMixerBlock.entityOf(level, pos, state);
                    return mixer == null ? null : mixer.input();
                },
                ModBlocks.CRYO_MIXER.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) -> {
                    var mixer = com.golemlogix.blocks.CryoMixerBlock.entityOf(level, pos, state);
                    return mixer == null ? null : mixer.tray();
                },
                ModBlocks.CRYO_MIXER.get());
        // Copper Tank: one tank from every side; as an item, the fluid it carries (buckets, the terminal, other mods' machines)
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.COPPER_TANK.get(), (be, side) -> be.tank());
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new com.golemlogix.items.CopperTankItem.Contents(stack),
                ModBlocks.COPPER_TANK.get().asItem());
        // Cryo-Pump: water in via pipes/buckets from any side; snow/ice catalysts insert-only from any side
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.CRYO_PUMP.get(), (be, side) -> be.fluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CRYO_PUMP.get(), (be, side) -> be.itemHandler());
        com.golemlogix.integration.thaumaturge.ThaumaturgeCompat.registerCapabilities(event);
        // Occultism machines: Prometheus Cage (both halves insert-only Spirit Gems) & Ouija Board (strict input/output routing)
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) -> {
                    var cage = com.golemlogix.blocks.PrometheusCageBlock.entityOf(level, pos, state);
                    return cage == null ? null : cage.itemHandler(side);
                },
                ModBlocks.PROMETHEUS_CAGE.get());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.OUIJA_BOARD.get(),
                (be, side) -> be.itemHandler());
        // Copper Reel Rewinder: external pipes/hoppers insert only into input queue and extract only from output slots
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.REEL_REWINDER.get(),
                (be, side) -> be.itemHandler());
        com.golemlogix.integration.botania.BotaniaCompat.registerCapabilities(event);
    }
}
