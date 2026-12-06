package com.golemlogix.menu;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModMenus;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeSpec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;

/**
 * Logical Mana Receiver window: buffered Mana gauge, Source/s conversion readout, Spark link badge, status banner,
 * and right-hand upgrade column (up to 4 Compressed Co-Processors + 1 Redstone Module).
 */
public class LogicalManaReceiverMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 176;
    public static final int DATA_COUNT = LogicalManaReceiverBlockEntity.DATA_COUNT;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public static LogicalManaReceiverMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new LogicalManaReceiverMenu(id, inv,
                new SimpleContainer(UpgradeSpec.LOGICAL_MANA_RECEIVER.slots()),
                new SimpleContainerData(DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public LogicalManaReceiverMenu(int id, Inventory inv, Container upgrades,
                                   ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.LOGICAL_MANA_RECEIVER.get(), id);
        this.access = access;
        this.data = data;
        this.containerSlotCount = 0;

        addUpgradeSlots(upgrades, UpgradeSpec.LOGICAL_MANA_RECEIVER, IMAGE_WIDTH + 5, 8);
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    public int mana() {
        return unpackInt(data, 0, 1);
    }

    public int maxMana() {
        return Math.max(1, unpackInt(data, 2, 3));
    }

    public int ratePerSecond() {
        return Math.max(1, data.get(4));
    }

    public int status() {
        return data.get(5);
    }

    public int coprocessors() {
        return data.get(6);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(data.get(7));
    }

    public boolean sparkAttached() {
        return data.get(8) != 0;
    }

    public int manaPerSource() {
        return Math.max(1, data.get(9));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_REDSTONE) {
            data.set(7, redstoneMode().next(false).ordinal());
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.LOGICAL_MANA_RECEIVER.get());
    }
}
