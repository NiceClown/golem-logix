package com.golemlogix.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * A square 18x18 brass button with an item icon (settings buttons to the left of the window: redstone, wait mode).
 * The icon and the tooltip change with the mode; the button can hide (for example without a Redstone Module).
 */
public class IconButton extends Button {
    private final Supplier<ItemStack> icon;
    private final Supplier<Component> tip;
    private final BooleanSupplier visibleIf;
    private final BooleanSupplier lit;
    private Component lastTip;

    public IconButton(int x, int y, Supplier<ItemStack> icon, Supplier<Component> tip, BooleanSupplier visibleIf, BooleanSupplier lit,
                      OnPress onPress) {
        super(x, y, 18, 18, Component.empty(), onPress, DEFAULT_NARRATION);
        this.icon = icon;
        this.tip = tip;
        this.visibleIf = visibleIf;
        this.lit = lit;
    }

    public boolean updateVisibility() {
        this.visible = visibleIf.getAsBoolean();
        return this.visible;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        super.onClick(mouseX, mouseY);
        if (!net.minecraft.client.Minecraft.getInstance().getLastInputType().isKeyboard()) {
            setFocused(false);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (!visible) {
            return;
        }
        boolean hover = GolemGui.isHighlightedHover(this);
        if (hover && tip != null) {
            Component t = tip.get();
            if (t == null) {
                if (lastTip != null) {
                    lastTip = null;
                    setTooltip(null);
                }
            } else if (!t.equals(lastTip)) {
                lastTip = t;
                setTooltip(Tooltip.create(t));
            }
        }
        boolean hoverActive = hover && active;
        int edge = !active ? GolemGui.BRASS_DARK : hoverActive ? GolemGui.CYAN : GolemGui.BRASS;
        int fill = !active ? GolemGui.WOOD_DISABLED : lit.getAsBoolean() ? 0xFF1B4A48 : GolemGui.WOOD;
        g.fill(getX(), getY(), getX() + width, getY() + height, GolemGui.WOOD_DARK);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, edge);
        g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, fill);
        g.pose().pushPose();
        g.pose().translate(getX() + 2f, getY() + 2f, 0f);
        g.pose().scale(0.875f, 0.875f, 1f);
        g.renderItem(icon.get(), 0, 0);
        g.pose().popPose();
        if (!active) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, 0x88140D09);
            g.pose().popPose();
        }
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return updateVisibility() && super.isMouseOver(mouseX, mouseY);
    }
}
