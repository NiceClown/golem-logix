package com.golemlogix.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/**
 * A button in the mod's style (brass frame); its label may change dynamically.
 */
public class GolemButton extends Button {
    private final Supplier<Component> label;
    private final Supplier<Component> tooltip;
    private final Supplier<Boolean> highlighted;
    private Component lastTooltip;

    public GolemButton(int x, int y, int w, int h, Supplier<Component> label, Supplier<Component> tooltip,
                       Supplier<Boolean> highlighted, OnPress onPress) {
        super(x, y, w, h, label.get(), onPress, DEFAULT_NARRATION);
        this.label = label;
        this.tooltip = tooltip;
        this.highlighted = highlighted;
        if (tooltip != null) {
            lastTooltip = tooltip.get();
            if (lastTooltip != null) {
                setTooltip(Tooltip.create(lastTooltip));
            }
        }
    }

    public GolemButton(int x, int y, int w, int h, Component label, OnPress onPress) {
        this(x, y, w, h, () -> label, null, () -> false, onPress);
    }

    protected int highlightColor() {
        return GolemGui.CYAN;
    }

    protected int idleEdgeColor() {
        return GolemGui.BRASS;
    }

    protected int fillTint() {
        return 0;
    }

    @Override
    public void onClick(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        super.onClick(event, doubleClick);
        if (!Minecraft.getInstance().getLastInputType().isKeyboard()) {
            setFocused(false);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        setMessage(label.get());
        boolean hoveredOrFocused = GolemGui.isHighlightedHover(this);
        if (tooltip != null && hoveredOrFocused) {
            Component t = tooltip.get();
            if (t == null) {
                if (lastTooltip != null) {
                    lastTooltip = null;
                    setTooltip(null);
                }
            } else if (!t.equals(lastTooltip)) {
                lastTooltip = t;
                setTooltip(Tooltip.create(t));
            }
        }
        boolean hover = hoveredOrFocused && active;
        int accent = highlightColor();
        int edge = !active ? GolemGui.BRASS_DARK : hover ? accent : idleEdgeColor();
        int fill = !active ? GolemGui.WOOD_DISABLED : hover ? GolemGui.WOOD_LIGHT : GolemGui.WOOD;
        g.fill(getX(), getY(), getX() + width, getY() + height, GolemGui.WOOD_DARK);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, edge);
        g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, fill);
        int tint = active ? fillTint() : 0;
        if (tint != 0) {
            g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, tint);
        }
        if (highlighted.get() && active) {
            g.fill(getX() + 2, getY() + height - 4, getX() + width - 2, getY() + height - 2, accent);
        }
        var font = Minecraft.getInstance().font;
        int color = !active ? 0xFF6B5C4A : hover ? accent : GolemGui.PARCHMENT;
        // a long label is scaled down so it does not stick out of the button frame
        int textWidth = font.width(getMessage());
        float fit = Math.min(1f, (width - 6f) / Math.max(1, textWidth));
        g.pose().pushMatrix();
        g.pose().translate(getX() + width / 2f, getY() + height / 2f);
        g.pose().scale(fit, fit);
        g.centeredText(font, getMessage(), 0, -4, color);
        g.pose().popMatrix();
    }
}
