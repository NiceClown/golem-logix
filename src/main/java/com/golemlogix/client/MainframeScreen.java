package com.golemlogix.client;

import com.golemlogix.blockentity.CryoMainframeBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.menu.MainframeMenu;
import com.google.common.base.Suppliers;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * Cryo-Mainframe window: two shelves of calculators (empty slots show a translucent calculator), with a summary below:
 * how many cores and how many are busy, steps per cycle per core and how many times the coprocessors count.
 */
public class MainframeScreen extends GolemScreen<MainframeMenu> {
    private static final Supplier<ItemStack> CALC = Suppliers.memoize(() -> new ItemStack(ModBlocks.CRYO_CALCULATOR.get()));

    public MainframeScreen(MainframeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, MainframeMenu.IMAGE_WIDTH, MainframeMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addRedstoneButton(menu::redstoneMode);
    }

    @Override
    protected void renderExtraBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GolemGui.inset(g, leftPos + MainframeMenu.SHELF_X - 3, topPos + MainframeMenu.SHELF_Y - 3, 6 * 18 + 4, 2 * 18 + 4);
        GolemGui.inset(g, leftPos + 7, topPos + 62, 162, 46);
    }

    @Override
    protected void renderOverlay(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        for (int i = 0; i < CryoMainframeBlockEntity.CALC_SLOTS; i++) {
            Slot s = menu.slots.get(i);
            if (!s.hasItem()) {
                int x = leftPos + s.x, y = topPos + s.y;
                g.renderItem(CALC.get(), x, y);
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);
                g.fill(x, y, x + 16, y + 16, 0xA8241A12);
                g.pose().popPose();
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        int x = 11, y = 66, maxW = 154;
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.mainframe.cores", menu.cores(), menu.busy()), x, y, maxW, GolemGui.CYAN);
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.mainframe.per_calc", menu.calculators(),
                CryoMainframeBlockEntity.coresPerCalculator()), x, y + 10, maxW, GolemGui.PARCHMENT);
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.mainframe.workers", menu.workersPerCore()), x, y + 20, maxW, GolemGui.PARCHMENT);
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.mainframe.multiplier", menu.multiplier()), x, y + 30, maxW, GolemGui.PARCHMENT_DIM);
    }
}
