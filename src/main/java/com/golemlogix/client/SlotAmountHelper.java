package com.golemlogix.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Shared amount formatting, bucket-suffix parsing, step labels, and numeric input box creation
 * for {@link FilterSlotScreen}, {@link InterfaceSlotScreen}, and {@link CraftRequestScreen}.
 */
final class SlotAmountHelper {
    static final int[] FLUID_DELTAS = {-10_000, -1000, -100, 100, 1000, 10_000};
    static final int[] ITEM_DELTAS = {-64, -10, -1, 1, 10, 64};

    static final Component UNIT_MB = Component.translatable("gui.golem_logix.interface.unit_mb");
    static final Component UNIT_ITEMS = Component.translatable("gui.golem_logix.interface.unit_items");
    static final Component CLEAR_LABEL = Component.translatable("gui.golem_logix.interface.clear");
    static final Component DONE_LABEL = Component.translatable("gui.golem_logix.interface.done");

    private SlotAmountHelper() {
    }

    /** Formats a signed step delta (+64, -10, +1B, -10B). */
    static String deltaLabel(int d) {
        String sign = d > 0 ? "+" : "-";
        int a = Math.abs(d);
        return sign + (a >= 1000 && a % 1000 == 0 ? a / 1000 + "B" : Integer.toString(a));
    }

    /**
     * Applies a +/- step button delta with clamping. For items starting at {@code 1}, a positive step larger than 1
     * snaps directly to {@code delta} (e.g. {@code 1 + 10 -> 10}, {@code 1 + 64 -> 64}) for cleaner round counts.
     */
    static int stepAmount(int current, int delta, boolean fluid, int min, int max) {
        return AmountMath.stepAmount(current, delta, fluid, min, max);
    }

    /** Mouse-wheel step over a keep-limit filter slot (0 = Off; Shift jumps by stack / 10 buckets). */
    static int wheelKeepStep(int current, int dir, boolean fluid, boolean shift, int maxStack) {
        return AmountMath.wheelKeepStep(current, dir, fluid, shift, maxStack);
    }

    /** Mouse-wheel step over a keep-limit or threshold filter slot with an explicit lower bound. */
    static int wheelKeepStep(int current, int dir, boolean fluid, boolean shift, int maxStack, int min) {
        return AmountMath.wheelKeepStep(current, dir, fluid, shift, maxStack, min);
    }

    /** Non-repeating item keep-limit presets: {0, 1, 4, 16, 64} for unstackables, {0, stack/4, stack, 4x, 16x} otherwise. */
    static int[] itemKeepPresets(int maxStack) {
        return AmountMath.itemKeepPresets(maxStack);
    }

    /** Strictly positive non-repeating item threshold presets (min = 1, used by Stock Manometer). */
    static int[] itemThresholdPresets(int maxStack) {
        return AmountMath.itemThresholdPresets(maxStack);
    }

    /** Pure-JVM amount math so unit tests can run without Minecraft client classes on the test classpath. */
    static final class AmountMath {
        private AmountMath() {
        }

        static int stepAmount(int current, int delta, boolean fluid, int min, int max) {
            long raw = !fluid && current == 1 && delta > 1 ? delta : (long) current + delta;
            return (int) Math.max(min, Math.min(max, raw));
        }

        static int wheelKeepStep(int current, int dir, boolean fluid, boolean shift, int maxStack) {
            return wheelKeepStep(current, dir, fluid, shift, maxStack, 0);
        }

        static int wheelKeepStep(int current, int dir, boolean fluid, boolean shift, int maxStack, int min) {
            if (dir == 0) {
                return current;
            }
            int sign = dir > 0 ? 1 : -1;
            int step = fluid ? (shift ? 10_000 : 1000) : (shift ? (maxStack <= 1 ? 10 : maxStack) : 1);
            return stepAmount(current, sign * step, fluid, min, Integer.MAX_VALUE);
        }

        static int[] itemKeepPresets(int maxStack) {
            int s = Math.max(1, maxStack);
            return s <= 1
                    ? new int[]{0, 1, 4, 16, 64}
                    : new int[]{0, Math.max(1, s / 4), s, s * 4, s * 16};
        }

        static int[] itemThresholdPresets(int maxStack) {
            int s = Math.max(1, maxStack);
            return s <= 1
                    ? new int[]{1, 4, 16, 64, 256}
                    : s < 64
                    ? new int[]{1, Math.max(2, s / 4), s, s * 4, s * 16}
                    : new int[]{1, 16, 64, 256, 1024};
        }

        static int parseAmount(String raw, boolean fluid, int fallback) {
            String s = raw;
            int mult = 1;
            if (!s.isEmpty() && "bBвВ".indexOf(s.charAt(s.length() - 1)) >= 0) {
                s = s.substring(0, s.length() - 1);
                mult = fluid ? 1000 : 1;
            }
            try {
                return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, Long.parseLong(s) * mult));
            } catch (NumberFormatException e) {
                return fallback;
            }
        }
    }

    /** Formats a fluid volume in mB as buckets ("1B", "1.5B"). */
    static String bucketText(int mb) {
        return mb % 1000 == 0 ? mb / 1000 + "B" : String.format(Locale.ROOT, "%.1fB", mb / 1000f);
    }

    /** Parses a typed non-negative amount; trailing 'B'/'b' (Latin or Cyrillic) multiplies by 1000 for fluids. */
    static int parseAmount(String raw, boolean fluid, int fallback) {
        return AmountMath.parseAmount(raw, fluid, fallback);
    }

    /** Creates a borderless parchment amount EditBox with regex validation. */
    static EditBox createAmountBox(Font font, int x, int y, int w, int maxLen, String regex, String initial) {
        EditBox box = new EditBox(font, x, y, w, 12, Component.empty());
        box.setBordered(false);
        box.setMaxLength(maxLen);
        box.setFilter(s -> s.isEmpty() || s.matches(regex));
        box.setTextColor(GolemGui.PARCHMENT);
        box.setValue(initial);
        return box;
    }

    static boolean isEnterKey(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
    }

    /** Right-aligned compact keep-amount label scaled cleanly inside a 16x16 slot cell. */
    static void drawKeepCount(GuiGraphics g, Font font, String text, int x, int y) {
        int tw = font.width(text);
        float scale = tw > 12 ? Math.min(0.68f, 15f / tw) : 1.0f;
        g.pose().pushPose();
        g.pose().translate(x + 16f - tw * scale, y + 16f - 8f * scale, 200f);
        if (scale < 1.0f) {
            g.pose().scale(scale, scale, 1.0f);
        }
        g.drawString(font, text, 0, 0, 0xFFFFFFFF, true);
        g.pose().popPose();
    }
}
