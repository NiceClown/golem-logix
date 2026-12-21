package com.golemlogix.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Primitives for drawing interfaces in the occult-analog style: dark wood, brass edges,
 * a teal accent. Everything is drawn by code, no GUI textures are needed.
 */
public final class GolemGui {
    public static final int WOOD_DARK = 0xFF1E140E;
    public static final int WOOD = 0xFF2E2016;
    public static final int WOOD_DISABLED = 0xFF211710;
    public static final int WOOD_LIGHT = 0xFF4A3322;
    public static final int BRASS = 0xFFB8862B;
    public static final int BRASS_DARK = 0xFF6E4E17;
    public static final int BRASS_L = 0xFFF2D070;
    public static final int COPPER = 0xFFB87333;
    public static final int CYAN = 0xFF38D9D6;
    public static final int CYAN_DARK = 0xFF1B6E6C;
    public static final int CYAN_CORE = 0xFF9CF8FF;
    public static final int HINT_TEXT = 0xFF7CB8B4;
    public static final int PARCHMENT = 0xFFE8D8B0;
    public static final int PARCHMENT_DIM = 0xFFA89880;
    public static final int SLOT_BG = 0xFF140D09;
    public static final int SLOT_EDGE_DARK = 0xFF0B0705;
    public static final int SLOT_EDGE_LIGHT = 0xFF5A4230;
    public static final int RED = 0xFFE05A4F;
    public static final int RED_DARK = 0xFF6A1E1A;
    public static final int GREEN = 0xFF6FD68A;

    private GolemGui() {
    }

    /** Main window panel. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, WOOD_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BRASS_DARK);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, BRASS);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, WOOD);
        // inner shadow at the top left and light at the bottom right
        g.fill(x + 3, y + 3, x + w - 3, y + 4, WOOD_DARK);
        g.fill(x + 3, y + 3, x + 4, y + h - 3, WOOD_DARK);
        g.fill(x + 3, y + h - 4, x + w - 3, y + h - 3, WOOD_LIGHT);
        g.fill(x + w - 4, y + 3, x + w - 3, y + h - 3, WOOD_LIGHT);
        // rivets in the corners
        rivet(g, x + 5, y + 5);
        rivet(g, x + w - 8, y + 5);
        rivet(g, x + 5, y + h - 8);
        rivet(g, x + w - 8, y + h - 8);
    }

    private static void rivet(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 3, y + 3, COPPER);
        g.fill(x, y, x + 1, y + 1, PARCHMENT);
    }

    /** A sunken frame (for lists, status). */
    public static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, SLOT_EDGE_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SLOT_BG);
        g.fill(x, y + h - 1, x + w, y + h, SLOT_EDGE_LIGHT);
        g.fill(x + w - 1, y, x + w, y + h, SLOT_EDGE_LIGHT);
    }

    /** Background of an 18x18 inventory slot (x, y are the top left corner of the slot, not of the item). */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        inset(g, x, y, 18, 18);
    }

    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, double fraction, int color) {
        inset(g, x, y, w, h);
        int fill = (int) Math.round((w - 2) * Math.max(0, Math.min(1, fraction)));
        if (fill > 0) {
            g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, color);
            g.fill(x + 1, y + 1, x + 1 + fill, y + 2, 0x40FFFFFF);
        }
    }

    /** Draws left-aligned text scaled down if wider than {@code maxWidth}, vertically centered on an 8px line. */
    public static void drawFitted(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int maxWidth, int color) {
        drawFitted(g, font, text, x, y, maxWidth, color, false);
    }

    /** Draws left-aligned text scaled down if wider than {@code maxWidth}, vertically centered on an 8px line. */
    public static void drawFitted(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        if (maxWidth <= 0) {
            return;
        }
        int w = font.width(text);
        if (w <= maxWidth) {
            g.text(font, text, x, y, color, shadow);
            return;
        }
        float s = maxWidth / (float) w;
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1f - s) * 4f);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    /** Draws left-aligned string scaled down if wider than {@code maxWidth}, vertically centered on an 8px line. */
    public static void drawFitted(GuiGraphicsExtractor g, Font font, String text, int x, int y, int maxWidth, int color, boolean shadow) {
        if (maxWidth <= 0) {
            return;
        }
        int w = font.width(text);
        if (w <= maxWidth) {
            g.text(font, text, x, y, color, shadow);
            return;
        }
        float s = maxWidth / (float) w;
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1f - s) * 4f);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    /** Draws text centered around {@code cx}, scaled down if wider than {@code maxWidth}. */
    public static void drawFittedCentered(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int maxWidth, int color, boolean shadow) {
        if (maxWidth <= 0) {
            return;
        }
        int w = font.width(text);
        if (w <= maxWidth) {
            g.text(font, text, cx - w / 2, y, color, shadow);
            return;
        }
        float s = maxWidth / (float) w;
        g.pose().pushMatrix();
        g.pose().translate(cx - (w * s) / 2f, y + (1f - s) * 4f);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    /** Draws a string centered around {@code cx}, scaled down if wider than {@code maxWidth}. */
    public static void drawFittedCentered(GuiGraphicsExtractor g, Font font, String text, int cx, int y, int maxWidth, int color, boolean shadow) {
        if (maxWidth <= 0) {
            return;
        }
        int w = font.width(text);
        if (w <= maxWidth) {
            g.text(font, text, cx - w / 2, y, color, shadow);
            return;
        }
        float s = maxWidth / (float) w;
        g.pose().pushMatrix();
        g.pose().translate(cx - (w * s) / 2f, y + (1f - s) * 4f);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
    }

    /** Draws word-wrapped text inside {@code maxWidth x maxHeight}, scaling down cleanly if wrapped lines exceed {@code maxHeight}. */
    public static void drawWrappedBounded(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int maxWidth, int maxHeight, int color) {
        if (maxWidth <= 0 || maxHeight <= 0) {
            return;
        }
        int textH = font.wordWrapHeight(text, maxWidth);
        if (textH <= maxHeight) {
            g.textWithWordWrap(font, text, x, y, maxWidth, color);
            return;
        }
        float s = maxHeight / (float) textH;
        int wrapW = Math.max(40, (int) (maxWidth / s));
        int wrappedH = font.wordWrapHeight(text, wrapW);
        if (wrappedH * s > maxHeight) {
            s = maxHeight / (float) wrappedH;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.textWithWordWrap(font, text, 0, 0, wrapW, color);
        g.pose().popMatrix();
    }

    /**
     * Beveled brass scrollbar with sunken walnut channel and riveted brass thumb.
     * {@code x, y, w, h} are the outer bounds of the track inset (typical width 7 or 8).
     */
    public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int w, int h,
                                 int scroll, int maxScroll, int visible, int total) {
        inset(g, x, y, w, h);
        int tx = x + 1, ty = y + 1, tw = w - 2, th = h - 2;
        if (tw <= 0 || th <= 0) {
            return;
        }
        if (maxScroll <= 0) {
            g.fill(tx, ty, tx + tw, ty + th, 0xFF241810);
            if (tw >= 3 && th >= 4) {
                g.fill(tx, ty, tx + tw, ty + 1, BRASS_DARK);
                g.fill(tx, ty + th - 1, tx + tw, ty + th, BRASS_DARK);
            }
            return;
        }
        int handle = Math.max(12, Math.min(th, th * Math.max(1, visible) / Math.max(1, total)));
        int clamped = Math.max(0, Math.min(maxScroll, scroll));
        int hy = ty + (th - handle) * clamped / maxScroll;
        g.fill(tx, hy, tx + tw, hy + handle, BRASS);
        g.fill(tx, hy, tx + tw, hy + 1, BRASS_L);
        g.fill(tx, hy, tx + 1, hy + handle, BRASS_L);
        g.fill(tx, hy + handle - 1, tx + tw, hy + handle, BRASS_DARK);
        g.fill(tx + tw - 1, hy, tx + tw, hy + handle, BRASS_DARK);
        if (tw >= 4 && handle >= 12) {
            int cx = tx + tw / 2;
            int cy = hy + handle / 2;
            g.fill(cx - 1, cy, cx + 1, cy + 1, CYAN);
            if (tw >= 5 && handle >= 16) {
                g.fill(cx, cy - 1, cx + 1, cy + 2, CYAN_CORE);
            }
        }
    }

    /**
     * Pixel-drawn beveled brass crafting/progress arrow with a luminous cyan core.
     * {@code progress} is clamped to {@code [0, 1]} (use {@code 1.0} for static crafting arrows).
     */
    public static void craftingArrow(GuiGraphicsExtractor g, int x, int y, int w, int h, double progress) {
        if (w < 8 || h < 6) {
            return;
        }
        int midY = y + h / 2;
        int headW = Math.min(6, Math.max(3, h / 2));
        int shaftW = w - headW;
        // Shaft brass housing & walnut trough
        g.fill(x, midY - 3, x + shaftW + 1, midY + 3, BRASS_DARK);
        g.fill(x, midY - 3, x + shaftW, midY - 2, BRASS);
        g.fill(x + 1, midY - 2, x + shaftW, midY - 1, BRASS_L);
        g.fill(x + 1, midY - 1, x + shaftW + 1, midY + 2, SLOT_BG);
        g.fill(x + 1, midY + 2, x + shaftW, midY + 3, BRASS_DARK);
        // Brass arrowhead frame
        for (int s = 0; s < headW; s++) {
            int top = midY - headW + s;
            int bot = midY + headW - s;
            int hx = x + shaftW + s;
            g.fill(hx, top, hx + 1, bot, s == 0 ? BRASS_DARK : BRASS);
            g.fill(hx, top, hx + 1, top + 1, BRASS_L);
            g.fill(hx, bot - 1, hx + 1, bot, BRASS_DARK);
            if (s > 0 && bot - top > 2) {
                g.fill(hx, top + 1, hx + 1, bot - 1, SLOT_BG);
            }
        }
        // Luminous cyan progress fill
        double p = Math.max(0.0, Math.min(1.0, progress));
        int totalInner = Math.max(1, w - 3);
        int fill = (int) Math.round(totalInner * p);
        if (fill > 0) {
            int shaftFill = Math.min(fill, shaftW);
            if (shaftFill > 0) {
                g.fill(x + 1, midY - 1, x + 1 + shaftFill, midY + 2, CYAN);
                g.fill(x + 1, midY - 1, x + 1 + shaftFill, midY, CYAN_CORE);
            }
            int headFill = fill - shaftW;
            if (headFill > 0) {
                int maxSteps = Math.min(headW - 1, headFill);
                for (int s = 0; s < maxSteps; s++) {
                    int hx = x + shaftW + 1 + s;
                    int half = Math.max(1, headW - 2 - s);
                    g.fill(hx, midY - half, hx + 1, midY + half, CYAN);
                    g.fill(hx, midY - Math.max(1, half - 1), hx + 1, midY, CYAN_CORE);
                }
            }
        }
    }

    /** Standard 20x12 static brass-and-cyan crafting arrow (replaces raw ASCII "=>"). */
    public static void craftingArrow(GuiGraphicsExtractor g, int x, int y) {
        craftingArrow(g, x, y, 20, 12, 1.0);
    }

    /** Luminous cyan selection highlight + corner brackets drawn over an 18x18 slot at {@code (x, y)}. */
    public static void slotSelected(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 1, CYAN);
        g.fill(x, y + 17, x + 18, y + 18, CYAN);
        g.fill(x, y, x + 1, y + 18, CYAN);
        g.fill(x + 17, y, x + 18, y + 18, CYAN);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0x4038D9D6);
        // Bright corner ticks
        g.fill(x + 1, y + 1, x + 4, y + 2, CYAN_CORE);
        g.fill(x + 1, y + 1, x + 2, y + 4, CYAN_CORE);
        g.fill(x + 14, y + 1, x + 17, y + 2, CYAN_CORE);
        g.fill(x + 16, y + 1, x + 17, y + 4, CYAN_CORE);
        g.fill(x + 1, y + 16, x + 4, y + 17, CYAN_CORE);
        g.fill(x + 1, y + 14, x + 2, y + 17, CYAN_CORE);
        g.fill(x + 14, y + 16, x + 17, y + 17, CYAN_CORE);
        g.fill(x + 16, y + 14, x + 17, y + 17, CYAN_CORE);
    }

    /** A 6x6 brass-rimmed status indicator lamp (green/amber/red). */
    public static void statusLamp(GuiGraphicsExtractor g, int x, int y, int bodyColor, int specularColor) {
        g.fill(x, y, x + 6, y + 6, BRASS_DARK);
        g.fill(x, y, x + 5, y + 1, BRASS);
        g.fill(x, y, x + 1, y + 5, BRASS);
        g.fill(x + 1, y + 1, x + 5, y + 5, bodyColor);
        g.fill(x + 1, y + 1, x + 3, y + 2, specularColor);
    }

    /** Walnut-and-brass riveted offline/notice plaque with a parchment banner and wrapped detail lines. */
    public static void offlinePlaque(GuiGraphicsExtractor g, Font font, Component header, Component detail,
                                     int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, WOOD_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BRASS_DARK);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, BRASS);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, WOOD);
        rivet(g, x + 5, y + 5);
        rivet(g, x + w - 8, y + 5);
        rivet(g, x + 5, y + h - 8);
        rivet(g, x + w - 8, y + h - 8);

        int hw = Math.min(w - 24, Math.max(54, font.width(header) + 12));
        int hx = x + (w - hw) / 2;
        int hy = y + 6;
        g.fill(hx, hy, hx + hw, hy + 12, BRASS_DARK);
        g.fill(hx + 1, hy + 1, hx + hw - 1, hy + 11, PARCHMENT);
        drawFittedCentered(g, font, header, x + w / 2, hy + 2, hw - 6, 0xFF4A1812, false);
        // Subtle cyan rune dots flanking the parchment banner
        if (hx - x > 14) {
            g.fill(hx - 6, hy + 5, hx - 4, hy + 7, CYAN);
            g.fill(hx + hw + 4, hy + 5, hx + hw + 6, hy + 7, CYAN);
        }

        int textMaxW = w - 16;
        List<FormattedCharSequence> lines = font.split(detail, textMaxW);
        int dy = hy + 16;
        int maxLines = Math.max(1, (y + h - 5 - dy) / 9);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            FormattedCharSequence line = lines.get(i);
            int lw = font.width(line);
            g.text(font, line, x + (w - lw) / 2, dy + i * 9, PARCHMENT, false);
        }
    }

    /** True when the widget is hovered by the pointer, or focused specifically via keyboard navigation. */
    public static boolean isHighlightedHover(net.minecraft.client.gui.components.AbstractWidget w) {
        return w.isHovered() || (w.isFocused() && net.minecraft.client.Minecraft.getInstance().getLastInputType().isKeyboard());
    }

    /** Schedules a single-Component hover tooltip auto-wrapped to fit the current GUI width without clipping off-screen. */
    public static void tooltip(GuiGraphicsExtractor g, Font font, Component line, int mouseX, int mouseY) {
        tooltip(g, font, List.of(line), mouseX, mouseY);
    }

    /** Schedules a multi-Component hover tooltip auto-wrapped to fit the current GUI width while preserving all text styles. */
    public static void tooltip(GuiGraphicsExtractor g, Font font, List<Component> lines, int mouseX, int mouseY) {
        g.setTooltipForNextFrame(font, wrapTooltipLines(font, lines), mouseX, mouseY);
    }

    /** Splits tooltip lines so long localized strings never overflow off-screen even at GUI Scale 4 (480px width). */
    public static List<FormattedCharSequence> wrapTooltipLines(Font font, List<Component> lines) {
        int guiW = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int maxW = Math.max(130, Math.min(196, guiW > 0 ? guiW / 2 - 18 : 196));
        List<FormattedCharSequence> out = new java.util.ArrayList<>(lines.size() + 2);
        for (Component c : lines) {
            List<FormattedCharSequence> parts = font.split(c, maxW);
            if (parts.isEmpty()) {
                out.add(FormattedCharSequence.EMPTY);
            } else {
                out.addAll(parts);
            }
        }
        return out;
    }

    public static String formatCount(long n) {
        if (n < 1000) {
            return Long.toString(n);
        }
        if (n < 1_000_000) {
            return trim(n / 1000.0) + "k";
        }
        if (n < 1_000_000_000L) {
            return trim(n / 1_000_000.0) + "M";
        }
        return trim(n / 1_000_000_000.0) + "G";
    }

    /** Fluid volume in buckets (1000 mB = 1) for the terminal list: with tenths up to a thousand, abbreviated beyond. */
    public static String formatBuckets(long mb) {
        if (mb <= 0) {
            return "0";
        }
        if (mb < 50) {
            return "<0.1";
        }
        return mb < 1_000_000 ? trim(mb / 1000.0) : formatCount(mb / 1000);
    }

    private static String trim(double v) {
        if (v >= 100) {
            return Long.toString(Math.round(v));
        }
        String s = String.format(java.util.Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
