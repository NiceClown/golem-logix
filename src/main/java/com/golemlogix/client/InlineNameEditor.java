package com.golemlogix.client;

import com.golemlogix.menu.GolemMenu;
import com.golemlogix.network.RenameMenuTargetPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Reusable walnut-and-brass inline nameplate editor used in Stamping Gateway and Cryo-Void Relief Valve screens:
 * a compact brass quill button toggles an inline {@link EditBox} (max 32 chars) with {@code ✓} Save and {@code ✕} Clear
 * buttons. Enter saves, Esc cancels without closing the parent screen, and typing swallows inventory hotkeys.
 */
final class InlineNameEditor {
    private static final Component GLYPH_EDIT = Component.literal("\u270E");
    private static final Component GLYPH_SAVE = Component.literal("\u2713");
    private static final Component GLYPH_CLEAR = Component.literal("\u2715");
    private static final Component HINT_NAME = Component.translatable("gui.golem_logix.rename.hint").withStyle(ChatFormatting.DARK_GRAY);
    private static final Component TIP_SAVE = Component.translatable("gui.golem_logix.rename.save");
    private static final Component TIP_CLEAR = Component.translatable("gui.golem_logix.rename.clear");

    private final int containerId;
    private final Supplier<String> currentName;
    private final BooleanSupplier enabled;
    private final Consumer<String> onSaved;

    private final GolemButton toggleButton;
    private final EditBox editBox;
    private final GolemButton saveButton;
    private final GolemButton clearButton;

    private final int barX, barY, barW, barH;
    private boolean editing;

    InlineNameEditor(
            Font font,
            int containerId,
            int toggleX, int toggleY, int toggleW, int toggleH,
            int barX, int barY, int barW, int barH,
            Supplier<Component> toggleTooltip,
            BooleanSupplier enabled,
            Supplier<String> currentName,
            Consumer<String> onSaved,
            Consumer<AbstractWidget> addWidget) {
        this.containerId = containerId;
        this.barX = barX;
        this.barY = barY;
        this.barW = barW;
        this.barH = barH;
        this.enabled = enabled;
        this.currentName = currentName;
        this.onSaved = onSaved;

        this.toggleButton = new GolemButton(
                toggleX, toggleY, toggleW, toggleH,
                () -> GLYPH_EDIT,
                toggleTooltip,
                () -> !currentName.get().isEmpty(),
                b -> open()) {
            @Override
            protected int idleEdgeColor() {
                return !currentName.get().isEmpty() ? GolemGui.BRASS_L : GolemGui.BRASS;
            }
        };

        int btnW = 12;
        int gap = 1;
        int boxW = Math.max(24, barW - (btnW + gap) * 2 - 4);
        this.editBox = new EditBox(font, barX + 3, barY + Math.max(1, (barH - 8) / 2), boxW, 10,
                Component.translatable("gui.golem_logix.rename.hint"));
        this.editBox.setBordered(false);
        this.editBox.setMaxLength(GolemMenu.MAX_CUSTOM_NAME);
        this.editBox.setTextColor(GolemGui.PARCHMENT);
        this.editBox.setHint(HINT_NAME);

        int saveX = barX + barW - btnW * 2 - gap;
        int clearX = barX + barW - btnW;
        this.saveButton = new GolemButton(
                saveX, barY, btnW, barH,
                () -> GLYPH_SAVE, () -> TIP_SAVE, () -> true,
                b -> commit(editBox.getValue())) {
            @Override
            protected int highlightColor() {
                return GolemGui.GREEN;
            }
        };
        this.clearButton = new GolemButton(
                clearX, barY, btnW, barH,
                () -> GLYPH_CLEAR, () -> TIP_CLEAR, () -> false,
                b -> commit("")) {
            @Override
            protected int highlightColor() {
                return GolemGui.RED;
            }
        };

        addWidget.accept(toggleButton);
        addWidget.accept(editBox);
        addWidget.accept(saveButton);
        addWidget.accept(clearButton);
        syncWidgets();
    }

    boolean isEditing() {
        return editing;
    }

    void open() {
        if (!enabled.getAsBoolean()) {
            return;
        }
        editing = true;
        editBox.setValue(currentName.get());
        editBox.moveCursorToEnd(false);
        editBox.setFocused(true);
        syncWidgets();
    }

    void cancel() {
        if (!editing) {
            return;
        }
        editing = false;
        editBox.setFocused(false);
        syncWidgets();
    }

    void commit(String raw) {
        String sanitized = GolemMenu.sanitizeCustomName(raw);
        ClientPacketDistributor.sendToServer(new RenameMenuTargetPayload(containerId, sanitized));
        onSaved.accept(sanitized);
        editing = false;
        editBox.setFocused(false);
        syncWidgets();
    }

    void tick() {
        if (editing && !enabled.getAsBoolean()) {
            cancel();
            return;
        }
        syncWidgets();
    }

    private void syncWidgets() {
        boolean canUse = enabled.getAsBoolean();
        toggleButton.active = canUse;
        toggleButton.visible = !editing;
        editBox.visible = editing;
        editBox.active = editing;
        saveButton.visible = editing;
        saveButton.active = editing;
        clearButton.visible = editing;
        clearButton.active = editing;
    }

    void renderBackground(GuiGraphicsExtractor g) {
        syncWidgets();
        if (!editing) {
            return;
        }
        int btnW = 12;
        int gap = 1;
        int boxFrameW = barW - (btnW + gap) * 2 - 1;
        GolemGui.inset(g, barX, barY, boxFrameW, barH);
        int accent = editBox.isFocused() ? GolemGui.CYAN : GolemGui.BRASS;
        g.fill(barX, barY, barX + boxFrameW, barY + 1, accent);
        g.fill(barX, barY + barH - 1, barX + boxFrameW, barY + barH, GolemGui.BRASS_DARK);
    }

    boolean mouseClicked(MouseButtonEvent event) {
        if (!editing) {
            return false;
        }
        double mx = event.x(), my = event.y();
        boolean inside = mx >= barX && mx < barX + barW && my >= barY && my < barY + barH;
        if (!inside) {
            cancel();
            return false;
        }
        if (event.button() == 1 && editBox.isMouseOver(mx, my)) {
            editBox.setValue("");
            return true;
        }
        return false;
    }

    boolean keyPressed(KeyEvent event) {
        if (!editing) {
            return false;
        }
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            commit(editBox.getValue());
            return true;
        }
        if (!editBox.isFocused()) {
            editBox.setFocused(true);
        }
        editBox.keyPressed(event);
        return true;
    }

    boolean charTyped(CharacterEvent event) {
        if (!editing) {
            return false;
        }
        if (!editBox.isFocused()) {
            editBox.setFocused(true);
        }
        return editBox.charTyped(event);
    }
}
