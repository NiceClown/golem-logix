package com.golemlogix.client.ghost;

import com.golemlogix.client.GolemGui;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * A hint in the screen corner while the projection is on: what is left to place and which keys to press.
 */
public final class GhostHud {
    private static final Component TITLE_FULL = Component.translatable("gui.golem_logix.ghost.title.full");
    private static final Component TITLE_SATURATOR = Component.translatable("gui.golem_logix.ghost.title.saturator");
    private static final Component TITLE_MAINFRAME = Component.translatable("gui.golem_logix.ghost.title.mainframe");
    private static final Component TITLE_CATALOG = Component.translatable("gui.golem_logix.ghost.title.catalog");
    private static final Component TITLE_TOWER = Component.translatable("gui.golem_logix.ghost.title.tower");
    private static final Component STATE_AIM = Component.translatable("gui.golem_logix.ghost.aim");
    private static final Component STATE_LOCKED = Component.translatable("gui.golem_logix.ghost.locked");
    private static final Component STATE_FOLLOWING = Component.translatable("gui.golem_logix.ghost.following");
    private static final Component COMPLETE = Component.translatable("gui.golem_logix.ghost.complete");

    private static final Map<Item, ItemStack> ICON_CACHE = new IdentityHashMap<>();
    private static Component cachedConfirmKey;
    private static Component cachedCancelKey;
    private static Component cachedKeysHint;

    private GhostHud() {
    }

    static void clearCache() {
        ICON_CACHE.clear();
        cachedConfirmKey = null;
        cachedCancelKey = null;
        cachedKeysHint = null;
    }

    private static Component keysHint() {
        Component confirm = GolemKeys.GHOST_CONFIRM.getTranslatedKeyMessage();
        Component cancel = GolemKeys.GHOST_CANCEL.getTranslatedKeyMessage();
        if (cachedKeysHint == null || !confirm.equals(cachedConfirmKey) || !cancel.equals(cachedCancelKey)) {
            cachedConfirmKey = confirm;
            cachedCancelKey = cancel;
            cachedKeysHint = Component.translatable("gui.golem_logix.ghost.keys", confirm, cancel);
        }
        return cachedKeysHint;
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!GhostProjection.isActive() || mc.level == null || mc.options.hideGui) {
            return;
        }
        var font = mc.font;
        int x = 8, y = 8;
        Component title = switch (GhostProjection.variant()) {
            case FULL -> TITLE_FULL;
            case SATURATOR -> TITLE_SATURATOR;
            case MAINFRAME -> TITLE_MAINFRAME;
            case CATALOG -> TITLE_CATALOG;
            default -> TITLE_TOWER;
        };
        Map<Item, Integer> missing = GhostProjection.cachedMissingItems(mc.level);
        Component state = GhostProjection.anchor() == null ? STATE_AIM
                : GhostProjection.isLocked() ? STATE_LOCKED : STATE_FOLLOWING;
        Component hint = keysHint();
        boolean complete = GhostProjection.anchor() != null && missing.isEmpty();
        int rows = Math.max(1, missing.size());
        int w = Math.max(176, Math.max(font.width(title), Math.max(font.width(state), font.width(hint))) + 6);
        if (complete) {
            w = Math.max(w, font.width(COMPLETE) + 6);
        }
        int h = 38 + rows * 18 + 14;
        int x0 = x - 5, y0 = y - 5, x1 = x + w + 1, y1 = y + h + 1;
        g.fill(x0, y0, x1, y1, GolemGui.WOOD_DARK);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, GolemGui.BRASS);
        g.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, 0xD0140D09);
        g.drawString(font, title, x, y, GolemGui.BRASS_L, true);
        g.drawString(font, state, x, y + 11, GhostProjection.isLocked() ? GolemGui.GREEN : GolemGui.CYAN, true);

        int yy = y + 26;
        if (complete) {
            g.drawString(font, COMPLETE, x, yy + 4, GolemGui.GREEN, true);
        } else {
            int maxItemW = Math.max(80, w - 26);
            for (Map.Entry<Item, Integer> e : missing.entrySet()) {
                ItemStack s = ICON_CACHE.computeIfAbsent(e.getKey(), ItemStack::new);
                g.renderItem(s, x, yy);
                String prefix = "\u00d7" + e.getValue() + "  ";
                int nameW = Math.max(20, maxItemW - font.width(prefix));
                g.drawString(font, prefix + font.plainSubstrByWidth(s.getHoverName().getString(), nameW), x + 20, yy + 4, GolemGui.PARCHMENT, true);
                yy += 18;
            }
        }
        g.drawString(font, hint, x, y + h - 14, 0xFF9A8E78, false);
    }
}
