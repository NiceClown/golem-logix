package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.network.CalculatorStatusPayload;
import com.golemlogix.network.CraftDonePayload;
import com.golemlogix.network.CraftRequestPayload;
import com.golemlogix.network.MonitorPayload;
import com.golemlogix.network.PrecraftPayload;
import com.golemlogix.network.RecipeFillPayload;
import com.golemlogix.network.SecretStatePayload;
import com.golemlogix.network.TerminalActionPayload;
import com.golemlogix.network.TerminalInfoPayload;
import com.golemlogix.network.TerminalListPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class ModNetwork {
    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("5");
        registrar.playToClient(TerminalListPayload.TYPE, TerminalListPayload.STREAM_CODEC, TerminalListPayload::handle);
        registrar.playToClient(TerminalInfoPayload.TYPE, TerminalInfoPayload.STREAM_CODEC, TerminalInfoPayload::handle);
        registrar.playToClient(CalculatorStatusPayload.TYPE, CalculatorStatusPayload.STREAM_CODEC, CalculatorStatusPayload::handle);
        registrar.playToClient(CraftDonePayload.TYPE, CraftDonePayload.STREAM_CODEC, CraftDonePayload::handle);
        registrar.playToClient(MonitorPayload.TYPE, MonitorPayload.STREAM_CODEC, MonitorPayload::handle);
        registrar.playToClient(SecretStatePayload.TYPE, SecretStatePayload.STREAM_CODEC, SecretStatePayload::handle);
        registrar.playToClient(com.golemlogix.network.CraftPlanPayload.TYPE, com.golemlogix.network.CraftPlanPayload.STREAM_CODEC,
                com.golemlogix.network.CraftPlanPayload::handle);
        registrar.playToClient(com.golemlogix.network.ConcentratorLayoutPayload.TYPE, com.golemlogix.network.ConcentratorLayoutPayload.STREAM_CODEC,
                com.golemlogix.network.ConcentratorLayoutPayload::handle);
        registrar.playToClient(com.golemlogix.network.AspiratorPresencePayload.TYPE, com.golemlogix.network.AspiratorPresencePayload.STREAM_CODEC,
                com.golemlogix.network.AspiratorPresencePayload::handle);
        registrar.playToClient(com.golemlogix.network.AspiratorVisualPayload.TYPE, com.golemlogix.network.AspiratorVisualPayload.STREAM_CODEC,
                com.golemlogix.network.AspiratorVisualPayload::handle);
        registrar.playToClient(com.golemlogix.network.BlockAspiratorPresencePayload.TYPE, com.golemlogix.network.BlockAspiratorPresencePayload.STREAM_CODEC,
                com.golemlogix.network.BlockAspiratorPresencePayload::handle);
        registrar.playToClient(com.golemlogix.network.BlockAspiratorVisualPayload.TYPE, com.golemlogix.network.BlockAspiratorVisualPayload.STREAM_CODEC,
                com.golemlogix.network.BlockAspiratorVisualPayload::handle);
        registrar.playToServer(TerminalActionPayload.TYPE, TerminalActionPayload.STREAM_CODEC, TerminalActionPayload::handle);
        registrar.playToServer(CraftRequestPayload.TYPE, CraftRequestPayload.STREAM_CODEC, CraftRequestPayload::handle);
        registrar.playToServer(RecipeFillPayload.TYPE, RecipeFillPayload.STREAM_CODEC, RecipeFillPayload::handle);
        registrar.playToServer(PrecraftPayload.TYPE, PrecraftPayload.STREAM_CODEC, PrecraftPayload::handle);
        registrar.playToServer(com.golemlogix.network.GhostSetPayload.TYPE, com.golemlogix.network.GhostSetPayload.STREAM_CODEC,
                com.golemlogix.network.GhostSetPayload::handle);
        registrar.playToServer(com.golemlogix.network.InterfaceAmountPayload.TYPE, com.golemlogix.network.InterfaceAmountPayload.STREAM_CODEC,
                com.golemlogix.network.InterfaceAmountPayload::handle);
        registrar.playToServer(com.golemlogix.network.FilterSlotPayload.TYPE, com.golemlogix.network.FilterSlotPayload.STREAM_CODEC,
                com.golemlogix.network.FilterSlotPayload::handle);
        registrar.playToServer(com.golemlogix.network.FuzzyTagPayload.TYPE, com.golemlogix.network.FuzzyTagPayload.STREAM_CODEC,
                com.golemlogix.network.FuzzyTagPayload::handle);
        registrar.playToServer(com.golemlogix.network.AnvilStrikePayload.TYPE, com.golemlogix.network.AnvilStrikePayload.STREAM_CODEC,
                com.golemlogix.network.AnvilStrikePayload::handle);
        registrar.playToServer(com.golemlogix.network.OpenChronometerPayload.TYPE, com.golemlogix.network.OpenChronometerPayload.STREAM_CODEC,
                com.golemlogix.network.OpenChronometerPayload::handle);
        registrar.playToServer(com.golemlogix.network.FuzzyCyclePayload.TYPE, com.golemlogix.network.FuzzyCyclePayload.STREAM_CODEC,
                com.golemlogix.network.FuzzyCyclePayload::handle);
        registrar.playToServer(com.golemlogix.network.MenuScrollPayload.TYPE, com.golemlogix.network.MenuScrollPayload.STREAM_CODEC,
                com.golemlogix.network.MenuScrollPayload::handle);
        registrar.playToServer(com.golemlogix.network.ManometerConfigPayload.TYPE, com.golemlogix.network.ManometerConfigPayload.STREAM_CODEC,
                com.golemlogix.network.ManometerConfigPayload::handle);
        registrar.playToServer(com.golemlogix.network.SecurityTogglePayload.TYPE, com.golemlogix.network.SecurityTogglePayload.STREAM_CODEC,
                com.golemlogix.network.SecurityTogglePayload::handle);
        registrar.playToServer(com.golemlogix.network.CaliperRotatePayload.TYPE, com.golemlogix.network.CaliperRotatePayload.STREAM_CODEC,
                com.golemlogix.network.CaliperRotatePayload::handle);
        registrar.playToServer(com.golemlogix.network.RenameMenuTargetPayload.TYPE, com.golemlogix.network.RenameMenuTargetPayload.STREAM_CODEC,
                com.golemlogix.network.RenameMenuTargetPayload::handle);
        registrar.playToServer(com.golemlogix.network.CancelCraftingJobPayload.TYPE, com.golemlogix.network.CancelCraftingJobPayload.STREAM_CODEC,
                com.golemlogix.network.CancelCraftingJobPayload::handle);
    }
}
