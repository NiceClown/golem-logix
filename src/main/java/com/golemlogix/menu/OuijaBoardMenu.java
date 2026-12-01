package com.golemlogix.menu;

import com.golemlogix.blockentity.OuijaBoardBlockEntity;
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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Spirit-Fire Ouija Crucible window: Igniter (0), Demon's Dream Fruit catalyst (1), Input (2),
 * Output (3), upgrade column on the right (4 Compressed Co-Processors + Redstone Module), and synced craft/fire/Source state.
 */
public class OuijaBoardMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 182;
    public static final int IGNITER_X = 26, IGNITER_Y = 22;
    public static final int CATALYST_X = 26, CATALYST_Y = 52;
    public static final int INPUT_X = 62, INPUT_Y = 37;
    public static final int OUTPUT_X = 126, OUTPUT_Y = 37;
    public static final int DATA_COUNT = OuijaBoardBlockEntity.DATA_COUNT;
    public static final int BUTTON_AUTO_OUTPUT = 2;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public static OuijaBoardMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new OuijaBoardMenu(id, inv, new SimpleContainer(OuijaBoardBlockEntity.SLOT_COUNT),
                new SimpleContainer(UpgradeSpec.OUIJA_BOARD.slots()),
                new SimpleContainerData(DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public OuijaBoardMenu(int id, Inventory inv, Container inventory, Container upgrades,
                          ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.OUIJA_BOARD.get(), id);
        this.access = access;
        this.data = data;

        // 0: Igniter
        addSlot(new Slot(inventory, OuijaBoardBlockEntity.SLOT_IGNITER, IGNITER_X, IGNITER_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return OuijaBoardBlockEntity.isIgniter(stack);
            }
        });
        // 1: Demon's Dream Fruit catalyst
        addSlot(new Slot(inventory, OuijaBoardBlockEntity.SLOT_CATALYST, CATALYST_X, CATALYST_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return OuijaBoardBlockEntity.isCatalyst(stack);
            }
        });
        // 2: Input
        addSlot(new Slot(inventory, OuijaBoardBlockEntity.SLOT_INPUT, INPUT_X, INPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !OuijaBoardBlockEntity.isIgniter(stack) && !OuijaBoardBlockEntity.isCatalyst(stack);
            }
        });
        // 3: Output (take-only)
        addSlot(new Slot(inventory, OuijaBoardBlockEntity.SLOT_OUTPUT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        this.containerSlotCount = OuijaBoardBlockEntity.SLOT_COUNT;

        addUpgradeSlots(upgrades, UpgradeSpec.OUIJA_BOARD, IMAGE_WIDTH + 5, 8);
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    public int progress() {
        return unpackInt(data, 0, 8);
    }

    public int maxProgress() {
        return Math.max(1, unpackInt(data, 1, 9));
    }

    public int fireCharges() {
        return data.get(2);
    }

    public int maxFireCharges() {
        return Math.max(1, data.get(3));
    }

    public boolean sourceShortage() {
        return data.get(4) != 0;
    }

    public boolean redstoneDisabled() {
        return data.get(5) != 0;
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(data.get(6));
    }

    public int status() {
        return data.get(7);
    }

    public boolean isWorking() {
        return status() == OuijaBoardBlockEntity.STATUS_WORKING;
    }

    public boolean autoOutput() {
        return data.get(10) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_AUTO_OUTPUT) {
            data.set(10, autoOutput() ? 0 : 1);
            return true;
        }
        if (id == BUTTON_REDSTONE) {
            data.set(6, redstoneMode().next(true).ordinal());
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.OUIJA_BOARD.get());
    }
}
