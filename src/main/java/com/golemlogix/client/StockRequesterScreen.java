package com.golemlogix.client;

import com.golemlogix.blockentity.StockRequesterBlockEntity;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.BusMenu;
import com.golemlogix.menu.StockRequesterMenu;
import com.golemlogix.system.Transfers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class StockRequesterScreen extends GolemScreen<StockRequesterMenu> {
    private static final List<Component> EMPTY_SLOT_TIP = List.of(
            Component.translatable("gui.golem_logix.requester.empty_title"),
            Component.translatable("gui.golem_logix.requester.empty_hint").withStyle(ChatFormatting.GRAY));
    private static final Component PLANNING_DEFERRED = Component.translatable("gui.golem_logix.planning_deferred");
    private static final int AMBER = 0xFFFFB74D;

    public StockRequesterScreen(StockRequesterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, StockRequesterMenu.IMAGE_WIDTH, StockRequesterMenu.IMAGE_HEIGHT);
    }

    @Override
    protected int filterSlots() {
        return StockRequesterBlockEntity.FILTER_SLOTS;
    }

    @Override
    protected boolean keepsAmounts() {
        return true;
    }

    @Override
    protected boolean labelFluidGhosts() {
        return false;
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        GolemGui.inset(g, leftPos + StockRequesterMenu.GRID_X - 2, topPos + StockRequesterMenu.GRID_Y - 2, 56, 56);
        if (menu.planningDeferred()) {
            GolemGui.drawFitted(g, font, PLANNING_DEFERRED, leftPos + 66, topPos + 75, 102, AMBER, true);
        }
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);

        if (slot.index < StockRequesterBlockEntity.FILTER_SLOTS && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            int keep = BusMenu.keep(stack);
            boolean fluid = FluidGhostItem.is(stack) || !Transfers.fluidOf(stack).isEmpty();
            if (keep > 0) {
                String text = fluid ? InterfaceSlotScreen.bucketText(keep) : keep >= 1000 ? GolemGui.formatCount(keep) : Integer.toString(keep);
                drawKeepCount(g, text, slot.x, slot.y);
            } else if (FluidGhostItem.is(stack)) {
                drawKeepCount(g, FluidIcons.label(FluidGhostItem.amount(stack)), slot.x, slot.y);
            }
            int st = menu.getSlotStatus(slot.index);
            int color = switch (st) {
                case StockRequesterBlockEntity.STATUS_CRAFTING -> GolemGui.CYAN;
                case StockRequesterBlockEntity.STATUS_NO_PATTERN -> GolemGui.BRASS_L;
                case StockRequesterBlockEntity.STATUS_MISSING_INGREDIENTS -> GolemGui.RED;
                default -> GolemGui.GREEN; // OK
            };
            // Small status dot in top-left corner of the slot
            g.fill(slot.x + 1, slot.y + 1, slot.x + 4, slot.y + 4, color);
        }
    }

    /** Right-aligned compact keep-amount label scaled cleanly inside the 16x16 slot cell. */
    private void drawKeepCount(GuiGraphicsExtractor g, String text, int x, int y) {
        int tw = font.width(text);
        float scale = tw > 12 ? Math.min(0.68f, 15f / tw) : 1.0f;
        g.pose().pushMatrix();
        g.pose().translate(x + 16f - tw * scale, y + 16f - 8f * scale);
        if (scale < 1.0f) {
            g.pose().scale(scale, scale);
        }
        g.text(font, text, 0, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && hoveredSlot.index < StockRequesterBlockEntity.FILTER_SLOTS && hoveredSlot.getItem() == stack) {
            int st = menu.getSlotStatus(hoveredSlot.index);
            String key = "gui.golem_logix.requester.status." + switch (st) {
                case StockRequesterBlockEntity.STATUS_CRAFTING -> "crafting";
                case StockRequesterBlockEntity.STATUS_NO_PATTERN -> "no_pattern";
                case StockRequesterBlockEntity.STATUS_MISSING_INGREDIENTS -> "missing";
                default -> "ok";
            };
            lines = new ArrayList<>(lines);
            lines.add(Math.min(1, lines.size()), Component.translatable(key));
        }
        return lines;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (hoveredSlot != null && hoveredSlot.index < StockRequesterBlockEntity.FILTER_SLOTS
                && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            g.setComponentTooltipForNextFrame(font, EMPTY_SLOT_TIP, mouseX, mouseY);
            return;
        }
        super.extractTooltip(g, mouseX, mouseY);
    }
}
