package com.golemlogix.client;

import com.golemlogix.menu.PatternEncoderMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class PatternEncoderScreen extends GolemScreen<PatternEncoderMenu> {
    public static final int ARROW_X = 90, ARROW_Y = 38, ARROW_W = 22, ARROW_H = 12;

    public PatternEncoderScreen(PatternEncoderMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, PatternEncoderMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new GolemButton(leftPos + 28, topPos + 70, 58, 13,
                () -> Component.translatable(menu.isCraftingMode() ? "gui.golem_logix.encoder.mode_crafting" : "gui.golem_logix.encoder.mode_processing"),
                () -> Component.translatable("gui.golem_logix.encoder.mode_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_TOGGLE)));
        // fuzzy mode: lit while on
        addRenderableWidget(new GolemButton(leftPos + 88, topPos + 70, 26, 13,
                () -> Component.literal("≈"),
                () -> Component.translatable("gui.golem_logix.encoder.fuzzy_tooltip"), menu::isFuzzy,
                b -> menuButton(PatternEncoderMenu.BUTTON_FUZZY)));
        addRenderableWidget(new GolemButton(leftPos + 56, topPos + 84, 54, 18,
                () -> Component.translatable("gui.golem_logix.encoder.encode"),
                () -> Component.translatable("gui.golem_logix.encoder.encode_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_ENCODE)));
        addRenderableWidget(new GolemButton(leftPos + 28, topPos + 105, 52, 13,
                () -> Component.translatable("gui.golem_logix.encoder.clear"),
                () -> Component.translatable("gui.golem_logix.encoder.clear_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_CLEAR)));
        addRenderableWidget(new GolemButton(leftPos + 84, topPos + 105, 52, 13,
                () -> Component.translatable("gui.golem_logix.encoder.load"),
                () -> Component.translatable("gui.golem_logix.encoder.load_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_LOAD)));
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        GolemGui.craftingArrow(g, leftPos + ARROW_X, topPos + ARROW_Y, ARROW_W, ARROW_H, 1.0);
        if (menu.isCraftingMode()) {
            // in crafting table mode only the first output is available: draw a walnut grate over slots 2 and 3
            for (int i = 1; i < 3; i++) {
                int x = leftPos + 118, y = topPos + 18 + i * 18;
                g.fill(x - 1, y - 1, x + 17, y + 17, 0xE0120B07);
                for (int k = 2; k < 16; k += 5) {
                    g.fill(x + k, y + 1, x + k + 1, y + 15, GolemGui.WOOD_LIGHT);
                }
                g.fill(x + 1, y + 7, x + 15, y + 8, GolemGui.SLOT_EDGE_LIGHT);
            }
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (menu.isCraftingMode() && menu.getCarried().isEmpty()
                && mouseX >= leftPos + 117 && mouseX < leftPos + 135
                && mouseY >= topPos + 35 && mouseY < topPos + 71) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.encoder.crafting_out_disabled")
                    .withStyle(ChatFormatting.GRAY), mouseX, mouseY);
            return;
        }
        super.extractTooltip(g, mouseX, mouseY);
    }

    /** A middle-click on a processing pattern cell (nine inputs, three outputs) opens its window: count or mB, and tag. */
    @Override
    protected int filterSlots() {
        return menu.isCraftingMode() ? -1 : PatternEncoderMenu.OUT_START + 3;
    }

    @Override
    protected FilterSlotScreen slotWindow(com.golemlogix.menu.GolemMenu gm, int slot) {
        return FilterSlotScreen.count(this, gm, slot);
    }
}
