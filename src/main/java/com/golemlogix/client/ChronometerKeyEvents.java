package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.ghost.GolemKeys;
import com.golemlogix.network.OpenChronometerPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The "open Portable Chronometer" key: the server finds the Chronometer (hands, Curios slot, inventory) and opens its terminal. */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ChronometerKeyEvents {
    private ChronometerKeyEvents() {
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onScreenMouseScrolledPre(net.neoforged.neoforge.client.event.ScreenEvent.MouseScrolled.Pre event) {
        net.minecraft.client.gui.screens.Screen s = event.getScreen();
        double mx = event.getMouseX(), my = event.getMouseY();
        double sx = event.getScrollDeltaX(), sy = event.getScrollDeltaY();
        boolean consumed = switch (s) {
            case TerminalScreen ts -> ts.consumeModScroll(mx, my, sx, sy);
            case PatternEncoderScreen pes -> pes.consumeModScroll(mx, my, sx, sy);
            case ScrollSearchScreen<?> sss -> sss.consumeModScroll(mx, my, sx, sy);
            case InterfaceScreen ifs -> ifs.consumeModScroll();
            case GolemScreen<?> gs -> gs.consumeModScroll(mx, my, sx, sy);
            default -> false;
        };
        if (consumed) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onScreenMouseClickedPre(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre event) {
        net.minecraft.client.gui.screens.Screen s = event.getScreen();
        double mx = event.getMouseX(), my = event.getMouseY();
        int btn = event.getButton();
        boolean consumed = switch (s) {
            case TerminalScreen ts -> ts.consumeArbiterMouseClickPre(mx, my, btn);
            case PatternEncoderScreen pes -> pes.consumeArbiterMouseClickPre(mx, my, btn);
            default -> false;
        };
        if (consumed) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onScreenMouseDraggedPre(net.neoforged.neoforge.client.event.ScreenEvent.MouseDragged.Pre event) {
        net.minecraft.client.gui.screens.Screen s = event.getScreen();
        double mx = event.getMouseX(), my = event.getMouseY();
        boolean consumed = switch (s) {
            case TerminalScreen ts -> ts.consumeArbiterMouseDragPre(mx, my);
            case PatternEncoderScreen pes -> pes.consumeArbiterMouseDragPre(mx, my);
            default -> false;
        };
        if (consumed) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (GolemKeys.OPEN_CHRONOMETER.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                PacketDistributor.sendToServer(new OpenChronometerPayload());
            }
        }
    }
}
