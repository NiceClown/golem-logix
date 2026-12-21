package com.golemlogix.menu;

import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModMenus;
import com.golemlogix.system.DiskStorage;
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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Menu for the Copper Reel Rewinder: 3 input queue slots, 1 active deck slot, 4 extract-only output slots,
 * 2 upgrade slots (up to 28 Compressed Co-Processors + Redstone Module), direction/policy toggles, and manual eject.
 */
public class ReelRewinderMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 188;

    public static final int INPUT_X = 10, INPUT_Y = 24;
    public static final int ACTIVE_X = 80, ACTIVE_Y = 20;
    public static final int OUTPUT_X = 150, OUTPUT_Y = 18;

    public static final int BUTTON_DIRECTION = 1;
    public static final int BUTTON_POLICY = 2;
    public static final int BUTTON_EJECT = 3;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final Runnable ejectAction;

    public static ReelRewinderMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new ReelRewinderMenu(id, inv,
                new SimpleContainer(ReelRewinderBlockEntity.INPUT_SLOTS),
                new SimpleContainer(1),
                new SimpleContainer(ReelRewinderBlockEntity.OUTPUT_SLOTS),
                new SimpleContainer(UpgradeSpec.REEL_REWINDER.slots()),
                new SimpleContainerData(ReelRewinderBlockEntity.DATA_COUNT),
                ContainerLevelAccess.NULL,
                () -> {
                });
    }

    public ReelRewinderMenu(int id, Inventory inv, Container input, Container active, Container output,
                            Container upgrades, ContainerData data, ContainerLevelAccess access,
                            Runnable ejectAction) {
        super(ModMenus.REEL_REWINDER.get(), id);
        this.access = access;
        this.data = data;
        this.ejectAction = ejectAction;

        // 0..2: input queue (disks only, 1 per slot)
        for (int i = 0; i < ReelRewinderBlockEntity.INPUT_SLOTS; i++) {
            addSlot(new DiskSlot(input, i, INPUT_X, INPUT_Y + i * 18, true));
        }
        // 3: active working cassette slot (disks only)
        addSlot(new DiskSlot(active, 0, ACTIVE_X, ACTIVE_Y, true));
        // 4..7: finished output slots (extract-only)
        for (int i = 0; i < ReelRewinderBlockEntity.OUTPUT_SLOTS; i++) {
            addSlot(new DiskSlot(output, i, OUTPUT_X, OUTPUT_Y + i * 18, false));
        }
        this.containerSlotCount = ReelRewinderBlockEntity.INPUT_SLOTS + 1 + ReelRewinderBlockEntity.OUTPUT_SLOTS;

        addUpgradeSlots(upgrades, UpgradeSpec.REEL_REWINDER, IMAGE_WIDTH + 5, 8);
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    public int directionMode() {
        return data.get(0);
    }

    public int completionPolicy() {
        return data.get(1);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(data.get(2));
    }

    public int status() {
        return data.get(3);
    }

    public int fillPermille() {
        return data.get(4);
    }

    public int speedCount() {
        return data.get(5);
    }

    public int activeStored() {
        return getInt32(data, 6, 7);
    }

    public int activeCapacity() {
        return getInt32(data, 8, 9);
    }

    public ItemStack activeDisk() {
        return slots.get(ReelRewinderBlockEntity.INPUT_SLOTS).getItem();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_DIRECTION) {
            data.set(0, directionMode() == ReelRewinderBlockEntity.REEL_TO_NETWORK
                    ? ReelRewinderBlockEntity.NETWORK_TO_REEL
                    : ReelRewinderBlockEntity.REEL_TO_NETWORK);
            return true;
        }
        if (id == BUTTON_POLICY) {
            data.set(1, completionPolicy() == ReelRewinderBlockEntity.WHEN_DONE
                    ? ReelRewinderBlockEntity.WHEN_IDLE
                    : ReelRewinderBlockEntity.WHEN_DONE);
            return true;
        }
        if (id == BUTTON_EJECT) {
            ejectAction.run();
            return true;
        }
        if (id == BUTTON_REDSTONE) {
            data.set(2, redstoneMode().next(true).ordinal());
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValidNetwork(access, player, ModBlocks.COPPER_REEL_REWINDER.get());
    }

    private static final class DiskSlot extends Slot {
        private final boolean allowInsert;

        DiskSlot(Container container, int slot, int x, int y, boolean allowInsert) {
            super(container, slot, x, y);
            this.allowInsert = allowInsert;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return allowInsert && ReelRewinderBlockEntity.isValidInput(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }
    }
}
