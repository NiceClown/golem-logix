package com.golemlogix.client;

import com.golemlogix.blockentity.StockRequesterBlockEntity;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.BusMenu;
import com.golemlogix.menu.StockRequesterMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.ArrayList;
import java.util.List;

public class StockRequesterScreen extends GolemScreen<StockRequesterMenu> {
    private static final Component LABEL_PLANNING_DEFERRED = Component.translatable("gui.golem_logix.planning_deferred");
    private static final List<Component> EMPTY_SLOT_TIP = List.of(
            Component.translatable("gui.golem_logix.requester.empty_title"),
            Component.translatable("gui.golem_logix.requester.empty_hint").withStyle(ChatFormatting.GRAY));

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
    protected void renderExtraBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GolemGui.inset(g, leftPos + StockRequesterMenu.GRID_X - 2, topPos + StockRequesterMenu.GRID_Y - 2, 56, 56);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        if (menu.isPlanningDeferred()) {
            int x = Math.max(inventoryLabelX + font.width(playerInventoryTitle) + 6, 66);
            GolemGui.drawFitted(g, font, LABEL_PLANNING_DEFERRED, x, 75, imageWidth - 8 - x, GolemGui.AMBER, false);
        }
    }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        super.renderSlot(g, slot);

        if (slot.index < StockRequesterBlockEntity.FILTER_SLOTS && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            int keep = BusMenu.keep(stack);
            boolean fluid = FluidGhostItem.is(stack)
                    || FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).isPresent();
            if (keep > 0) {
                String text = fluid ? InterfaceSlotScreen.bucketText(keep) : keep >= 10_000 ? keep / 1000 + "k" : Integer.toString(keep);
                g.renderItemDecorations(font, stack, slot.x, slot.y, text);
            } else if (FluidGhostItem.is(stack)) {
                g.renderItemDecorations(font, stack, slot.x, slot.y, FluidIcons.label(FluidGhostItem.amount(stack)));
            }
            int st = menu.getSlotStatus(slot.index);
            int color = switch (st) {
                case StockRequesterBlockEntity.STATUS_CRAFTING -> GolemGui.CYAN;
                case StockRequesterBlockEntity.STATUS_NO_PATTERN -> GolemGui.BRASS_L;
                case StockRequesterBlockEntity.STATUS_MISSING_INGREDIENTS -> GolemGui.RED;
                default -> GolemGui.GREEN; // OK
            };
            // Small status dot in top-left corner of the slot (over the item)
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(slot.x + 1, slot.y + 1, slot.x + 4, slot.y + 4, color);
            g.pose().popPose();
        }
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
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (hoveredSlot != null && hoveredSlot.index < StockRequesterBlockEntity.FILTER_SLOTS
                && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            g.renderComponentTooltip(font, EMPTY_SLOT_TIP, mouseX, mouseY);
            return;
        }
        super.renderTooltip(g, mouseX, mouseY);
    }
}
