package com.golemlogix.client;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Pure UI layout, scrolling, pin-docking, and hit-testing state for {@link BlueprintArbiterOverlay}.
 * Kept free of Minecraft client types so mouse-wheel scrolling and LMB selection can be unit-tested directly.
 */
final class BlueprintArbiterState {
    static final int BTN_W = 14, BTN_H = 13;
    static final int VISIBLE = 5;
    static final int CELL = 18;
    static final int NAV_W = 11;
    static final int PAD = 5;
    static final int HEADER_H = 11;

    private final boolean popupAbove;
    private int btnX, btnY, panelRight;
    private boolean open;
    private boolean pinned;
    private boolean draggingBar;
    private int scroll;

    BlueprintArbiterState(boolean popupAbove) {
        this.popupAbove = popupAbove;
    }

    void place(int btnX, int btnY, int panelRight) {
        this.btnX = btnX;
        this.btnY = btnY;
        this.panelRight = panelRight;
    }

    int btnX() {
        return btnX;
    }

    int btnY() {
        return btnY;
    }

    boolean isOpen() {
        return open;
    }

    boolean isPinned() {
        return pinned;
    }

    int scroll() {
        return scroll;
    }

    int normalizeTotal(int rawCount) {
        if (rawCount < 2) {
            open = false;
            pinned = false;
            draggingBar = false;
            scroll = 0;
            return 0;
        }
        int maxScroll = Math.max(0, rawCount - VISIBLE);
        if (scroll > maxScroll) {
            scroll = maxScroll;
        }
        if (scroll < 0) {
            scroll = 0;
        }
        return rawCount;
    }

    boolean blocksMouse(int rawCount, double mx, double my) {
        int total = normalizeTotal(rawCount);
        return open && total >= 2 && overPopup(total, mx, my);
    }

    boolean overButton(double mx, double my) {
        return mx >= btnX && mx < btnX + BTN_W && my >= btnY && my < btnY + BTN_H;
    }

    boolean overPopup(int total, double mx, double my) {
        int px = popupX(total), py = popupY(total);
        return mx >= px && mx < px + popupWidth(total) && my >= py && my < py + popupHeight(total);
    }

    static int popupWidth(int total) {
        if (total > VISIBLE) {
            return PAD * 2 + VISIBLE * CELL + (NAV_W + 2) * 2;
        }
        return Math.max(98, PAD * 2 + Math.max(2, total) * CELL);
    }

    static int popupHeight(int total) {
        return 4 + HEADER_H + CELL + (total > VISIBLE ? 7 : 0) + PAD;
    }

    int popupX(int total) {
        int pw = popupWidth(total);
        return Math.min(panelRight - pw, Math.max(4, btnX + BTN_W / 2 - pw / 2));
    }

    int popupY(int total) {
        int ph = popupHeight(total);
        if (popupAbove && btnY - ph >= 1) {
            return Math.max(1, btnY - ph - 2);
        }
        return btnY + BTN_H + 2;
    }

    int stripY(int total) {
        return popupY(total) + 4 + HEADER_H;
    }

    int cellsX(int total) {
        if (total > VISIBLE) {
            return popupX(total) + PAD + NAV_W + 2;
        }
        int vis = Math.min(VISIBLE, total);
        return popupX(total) + (popupWidth(total) - vis * CELL) / 2;
    }

    boolean mouseClicked(int rawCount, IntSupplier selectedIndex, double mx, double my, int button,
                         IntConsumer onSelect, Runnable onSound) {
        int total = normalizeTotal(rawCount);
        if (total < 2) {
            return false;
        }
        if (overButton(mx, my)) {
            if (button == 0) {
                open = !open;
                if (!open) {
                    pinned = false;
                } else {
                    centerOnSelected(total, selectedIndex.getAsInt());
                }
                onSound.run();
                return true;
            }
            if (button == 1) {
                if (!open) {
                    open = true;
                    pinned = true;
                    centerOnSelected(total, selectedIndex.getAsInt());
                } else {
                    pinned = !pinned;
                }
                onSound.run();
                return true;
            }
        }
        if (!open) {
            return false;
        }
        if (!overPopup(total, mx, my)) {
            if (!pinned) {
                open = false;
            }
            return false;
        }

        boolean scrollable = total > VISIBLE;
        int vis = Math.min(VISIBLE, total);
        int px = popupX(total);
        int stripY = stripY(total);
        int cellsX = cellsX(total);

        if (button == 0) {
            if (my >= stripY && my < stripY + CELL) {
                if (scrollable && mx >= px + PAD && mx < px + PAD + NAV_W) {
                    if (scroll > 0) {
                        scroll--;
                        onSound.run();
                    }
                    return true;
                }
                int rightNavX = cellsX + vis * CELL + 2;
                if (scrollable && mx >= rightNavX && mx < rightNavX + NAV_W) {
                    if (scroll + VISIBLE < total) {
                        scroll++;
                        onSound.run();
                    }
                    return true;
                }
                if (mx >= cellsX && mx < cellsX + vis * CELL) {
                    int idx = scroll + (int) ((mx - cellsX) / CELL);
                    if (idx >= 0 && idx < total) {
                        onSelect.accept(idx);
                        onSound.run();
                        if (!pinned) {
                            open = false;
                        }
                    }
                    return true;
                }
            }
            if (scrollable) {
                int barY = stripY + CELL + 2;
                if (mx >= cellsX && mx < cellsX + vis * CELL && my >= barY && my < barY + 6) {
                    draggingBar = true;
                    updateBarDrag(total, cellsX, vis * CELL, mx);
                    return true;
                }
            }
        }
        return true;
    }

    boolean mouseDragged(int rawCount, double mx) {
        if (!draggingBar) {
            return false;
        }
        int total = normalizeTotal(rawCount);
        if (total <= VISIBLE) {
            draggingBar = false;
            return false;
        }
        updateBarDrag(total, cellsX(total), VISIBLE * CELL, mx);
        return true;
    }

    void mouseReleased() {
        draggingBar = false;
    }

    boolean mouseScrolled(int rawCount, double mx, double my, double scrollY, IntConsumer onCycle) {
        int total = normalizeTotal(rawCount);
        if (total < 2 || scrollY == 0) {
            return false;
        }
        int dir = scrollY < 0 ? 1 : -1;
        if (open && overPopup(total, mx, my)) {
            if (total > VISIBLE) {
                scroll = Math.clamp(scroll + dir, 0, total - VISIBLE);
            } else {
                onCycle.accept(dir);
            }
            return true;
        }
        if (overButton(mx, my)) {
            onCycle.accept(dir);
            return true;
        }
        return false;
    }

    private void centerOnSelected(int total, int sel) {
        if (total <= VISIBLE) {
            scroll = 0;
            return;
        }
        scroll = Math.clamp(Math.max(0, sel) - VISIBLE / 2, 0, total - VISIBLE);
    }

    private void updateBarDrag(int total, int barX, int barW, double mx) {
        int max = Math.max(0, total - VISIBLE);
        if (max <= 0) {
            return;
        }
        double f = Math.clamp((mx - barX) / (double) barW, 0.0, 1.0);
        scroll = (int) Math.round(f * max);
    }
}
