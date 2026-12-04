package com.golemlogix.client;

import com.golemlogix.items.IdentityPunchCardItem;
import com.golemlogix.menu.SecurityTerminalMenu;
import com.golemlogix.network.SecurityTogglePayload;
import com.golemlogix.security.SecurityPermission;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Security Terminal window: the identity cards of the players let into the network; a click picks a card, and four icon
 * toggles under the cards set what its player may do (put in, take out, order crafts, build and open the network's blocks).
 * The owner's name at the bottom; without a card a player may do nothing.
 */
public class SecurityTerminalScreen extends GolemScreen<SecurityTerminalMenu> {
    private int selectedSlot = 0;
    private final List<IconButton> permButtons = new ArrayList<>(4);

    public SecurityTerminalScreen(SecurityTerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, SecurityTerminalMenu.IMAGE_WIDTH, SecurityTerminalMenu.IMAGE_HEIGHT);
    }

    private ItemStack selected() {
        return selectedSlot >= 0 && selectedSlot < menu.getCards().getContainerSize() ? menu.getCards().getItem(selectedSlot) : ItemStack.EMPTY;
    }

    private boolean isBoundCardSelected() {
        ItemStack card = selected();
        return !card.isEmpty() && IdentityPunchCardItem.isBound(card);
    }

    private boolean has(SecurityPermission perm) {
        ItemStack card = selected();
        return !card.isEmpty() && IdentityPunchCardItem.isBound(card) && perm.test(IdentityPunchCardItem.getPermissions(card));
    }

    private void syncPermButtons() {
        boolean active = isBoundCardSelected();
        for (IconButton b : permButtons) {
            b.active = active;
        }
    }

    @Override
    protected void init() {
        super.init();
        permButtons.clear();
        Object[][] perms = {{SecurityPermission.INSERT, Items.HOPPER, "insert"}, {SecurityPermission.EXTRACT, Items.DROPPER, "extract"},
                {SecurityPermission.CRAFT, Items.CRAFTING_TABLE, "craft"}, {SecurityPermission.BUILD, Items.IRON_PICKAXE, "build"}};
        for (int i = 0; i < perms.length; i++) {
            SecurityPermission perm = (SecurityPermission) perms[i][0];
            ItemStack icon = new ItemStack((net.minecraft.world.item.Item) perms[i][1]);
            String key = "gui.golem_logix.security.perm." + perms[i][2];
            IconButton btn = new IconButton(leftPos + 52 + i * 22, topPos + 70, () -> icon,
                    () -> Component.translatable(key).append("\n").append(Component.translatable(has(perm) ? "gui.golem_logix.security.on"
                            : "gui.golem_logix.security.off").withStyle(has(perm) ? ChatFormatting.GREEN : ChatFormatting.RED))
                            .append("\n").append(Component.translatable(key + ".hint").withStyle(ChatFormatting.GRAY)),
                    () -> true, () -> has(perm), b -> toggle(perm));
            permButtons.add(btn);
            addRenderableWidget(btn);
        }
        syncPermButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        syncPermButtons();
    }

    private void toggle(SecurityPermission perm) {
        ItemStack card = selected();
        if (!card.isEmpty() && IdentityPunchCardItem.isBound(card)) {
            ClientPacketDistributor.sendToServer(new SecurityTogglePayload(menu.containerId, selectedSlot, perm.mask));
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        for (int i = 0; i < menu.getCards().getContainerSize() && i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            if (event.x() >= leftPos + slot.x - 1 && event.x() < leftPos + slot.x + 17
                    && event.y() >= topPos + slot.y - 1 && event.y() < topPos + slot.y + 17) {
                selectedSlot = i;
                syncPermButtons();
                break;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        if (selectedSlot >= 0 && selectedSlot < menu.getCards().getContainerSize() && selectedSlot < menu.slots.size()) {
            var slot = menu.getSlot(selectedSlot);
            GolemGui.slotSelected(g, leftPos + slot.x - 1, topPos + slot.y - 1);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        GolemGui.drawFitted(g, font, title, 8, 6, imageWidth - 16, GolemGui.PARCHMENT, false);
        ItemStack card = selected();
        Component who = card.isEmpty() ? Component.translatable("gui.golem_logix.security.no_card")
                : IdentityPunchCardItem.isBound(card) ? Component.literal(IdentityPunchCardItem.getOwnerName(card))
                : Component.translatable("gui.golem_logix.security.unbound");
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.security.rights"), 8, 75, 42, GolemGui.PARCHMENT, false);
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.security.card_owner", who), 8, 91, imageWidth - 16, GolemGui.CYAN, false);
        int invY = imageHeight - 94;
        g.text(font, playerInventoryTitle, 8, invY, GolemGui.PARCHMENT, false);
        String owner = menu.getOwnerName().isEmpty() ? "-" : menu.getOwnerName();
        Component ownerComp = Component.translatable("gui.golem_logix.security.owner", owner);
        int invEnd = 8 + font.width(playerInventoryTitle) + 8;
        int ownerMaxW = Math.max(40, imageWidth - 8 - invEnd);
        int ownerDrawW = Math.min(ownerMaxW, font.width(ownerComp));
        GolemGui.drawFitted(g, font, ownerComp, imageWidth - 8 - ownerDrawW, invY, ownerMaxW, GolemGui.PARCHMENT_DIM, false);
    }
}
