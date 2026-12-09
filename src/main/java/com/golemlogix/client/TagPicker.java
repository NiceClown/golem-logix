package com.golemlogix.client;

import com.golemlogix.menu.GolemMenu;
import com.golemlogix.network.FuzzyTagPayload;
import com.golemlogix.system.Fuzzy;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;
import java.util.Objects;

/**
 * The fuzzy tag list of a slot window (a bus slot, an Interface slot) with a Fuzzy Card: what may stand for the ghost - the item
 * itself with any components, or any item of one of its tags, each with its name and how many items it holds. One click picks,
 * the wheel scrolls; the chosen one is lit.
 */
final class TagPicker {
    static final int ROW = 12, VISIBLE = 6;
    private static final Component HEADER = Component.translatable("gui.golem_logix.bus.tag");
    private static final Component TAG_ANY = Component.translatable("gui.golem_logix.bus.tag_any");
    private static final Component TAG_ANY_HINT = Component.translatable("gui.golem_logix.bus.tag_any.hint");

    private final GolemMenu menu;
    private final int slot;
    private final List<TagKey<Item>> tags;
    private final Component[] tagNames;
    private final int[] tagSizes;
    private final String[] tagSizeLabels;
    private int x, y, w, scroll;
    private boolean draggingScroll = false;

    TagPicker(GolemMenu menu, int slot, ItemStack ghost) {
        this.menu = menu;
        this.slot = slot;
        this.tags = Fuzzy.tagsOf(ghost);
        int n = this.tags.size();
        this.tagNames = new Component[n];
        this.tagSizes = new int[n];
        this.tagSizeLabels = new String[n];
        for (int i = 0; i < n; i++) {
            TagKey<Item> t = this.tags.get(i);
            this.tagNames[i] = tagName(t);
            this.tagSizes[i] = Fuzzy.tagSize(t);
            this.tagSizeLabels[i] = Integer.toString(this.tagSizes[i]);
        }
    }

    int rows() {
        return Math.min(VISIBLE, tags.size() + 1);
    }

    /** Height from the label to the bottom of the list. */
    int height() {
        return 12 + rows() * ROW + 2;
    }

    /** Placed at x, y (the label's top left), w wide. */
    void place(int x, int y, int w) {
        this.x = x;
        this.y = y;
        this.w = w;
        scroll = Math.max(0, Math.min(scroll, tags.size() + 1 - rows()));
    }

    private int listY() {
        return y + 12;
    }

    private boolean hasScrollbar() {
        return tags.size() + 1 > VISIBLE;
    }

    private int listRight() {
        return hasScrollbar() ? x + w - 5 : x + w;
    }

    /** The choice under the mouse: -1 for none, 0 for "any components", k for the tag k - 1. */
    private int choiceAt(double mx, double my) {
        if (mx < x || mx >= listRight() || my < listY() || my >= listY() + rows() * ROW) {
            return -1;
        }
        int idx = scroll + (int) ((my - listY()) / ROW);
        return idx >= 0 && idx < tags.size() + 1 ? idx : -1;
    }

    private boolean overScrollbar(double mx, double my) {
        return hasScrollbar() && mx >= x + w - 5 && mx < x + w + 1 && my >= listY() && my < listY() + rows() * ROW;
    }

    private void dragScroll(double my) {
        int max = Math.max(0, tags.size() + 1 - VISIBLE);
        if (max <= 0) {
            return;
        }
        double f = (my - listY()) / (double) (rows() * ROW);
        scroll = (int) Math.round(Math.max(0, Math.min(1, f)) * max);
    }

    /** A tag's name: its translation where a mod gives one (c:glass_blocks: "Glass Blocks"), otherwise its id. */
    static Component tagName(TagKey<Item> t) {
        var id = t.location();
        return Component.translatableWithFallback("tag.item." + id.getNamespace() + "." + id.getPath().replace('/', '.'), "#" + id);
    }

    void background(GuiGraphicsExtractor g) {
        GolemGui.inset(g, x - 1, listY() - 1, w + 2, rows() * ROW + 2);
    }

    void extract(GuiGraphicsExtractor g, Font font, ItemStack ghost, int mouseX, int mouseY) {
        GolemGui.drawFitted(g, font, HEADER, x, y, w, GolemGui.PARCHMENT, false);
        TagKey<Item> cur = Fuzzy.tag(ghost);
        int hover = choiceAt(mouseX, mouseY);
        int right = listRight();
        int rowW = right - x;
        for (int r = 0; r < rows(); r++) {
            int k = scroll + r, ry = listY() + r * ROW;
            TagKey<Item> t = k == 0 ? null : tags.get(k - 1);
            boolean chosen = Objects.equals(t, cur);
            if (chosen) {
                g.fill(x, ry, right, ry + ROW, 0x6038B0A8);
            } else if (k == hover) {
                g.fill(x, ry, right, ry + ROW, 0x28F2D070);
            }
            Component name = k == 0 ? TAG_ANY : tagNames[k - 1];
            String n = k == 0 ? "" : tagSizeLabels[k - 1];
            int nw = font.width(n);
            int maxNameW = Math.max(0, rowW - 12 - nw);
            String label = name.getString();
            if (font.width(label) > maxNameW) {
                label = font.plainSubstrByWidth(label, Math.max(0, maxNameW - font.width("\u2026"))) + "\u2026";
            }
            g.text(font, label, x + 3, ry + 2, chosen ? GolemGui.CYAN : GolemGui.PARCHMENT, false);
            g.text(font, n, right - 3 - nw, ry + 2, 0xFF8A7A66, false);
        }
        int total = tags.size() + 1;
        if (total > VISIBLE) {
            int trackH = rows() * ROW;
            int barH = Math.max(10, trackH * VISIBLE / total);
            int barY = listY() + (trackH - barH) * scroll / (total - VISIBLE);
            int sx = x + w - 4;
            g.fill(sx, listY(), x + w, listY() + trackH, GolemGui.WOOD_DARK);
            g.fill(sx, barY, x + w, barY + barH, GolemGui.BRASS);
            g.fill(sx, barY, x + w, barY + 1, GolemGui.BRASS_L);
            g.fill(sx, barY + barH - 1, x + w, barY + barH, GolemGui.BRASS_DARK);
        }
        if (hover >= 1) {
            int ti = hover - 1;
            TagKey<Item> t = tags.get(ti);
            g.setComponentTooltipForNextFrame(font, List.of(tagNames[ti], Component.literal("#" + t.location()).withStyle(ChatFormatting.DARK_GRAY),
                    Component.translatable("gui.golem_logix.bus.tag_items", tagSizes[ti]).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else if (hover == 0) {
            g.setTooltipForNextFrame(font, TAG_ANY_HINT, mouseX, mouseY);
        }
    }

    boolean clicked(double mx, double my, int button) {
        if (button == 0 && overScrollbar(mx, my)) {
            draggingScroll = true;
            dragScroll(my);
            return true;
        }
        int k = button == 0 ? choiceAt(mx, my) : -1;
        if (k < 0) {
            return false;
        }
        String id = k == 0 ? "" : tags.get(k - 1).location().toString();
        ClientPacketDistributor.sendToServer(new FuzzyTagPayload(menu.containerId, slot, id));
        return true;
    }

    boolean dragged(double my) {
        if (draggingScroll) {
            dragScroll(my);
            return true;
        }
        return false;
    }

    void released() {
        draggingScroll = false;
    }

    boolean scrolled(double sy) {
        if (tags.size() + 1 <= VISIBLE || sy == 0) {
            return false;
        }
        scroll = Math.max(0, Math.min(tags.size() + 1 - VISIBLE, scroll - (int) Math.signum(sy)));
        return true;
    }
}
