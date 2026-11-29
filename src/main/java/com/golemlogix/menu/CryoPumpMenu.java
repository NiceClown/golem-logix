package com.golemlogix.menu;

import com.golemlogix.blockentity.CryoPumpBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModMenus;
import com.golemlogix.system.CryoPumpMath;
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
 * Cryo-Pump menu: 1 snow/ice catalyst input slot, player inventory, and synced water/charge/status/rate telemetry.
 */
public class CryoPumpMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 166;
    public static final int DATA_COUNT = CryoPumpBlockEntity.DATA_COUNT;
    public static final int CATALYST_X = 80;
    public static final int CATALYST_Y = 34;
    public static final int PLAYER_INV_X = 8;
    public static final int PLAYER_INV_Y = 84;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public static CryoPumpMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new CryoPumpMenu(id, inv, new SimpleContainer(1), new SimpleContainerData(DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public CryoPumpMenu(int id, Inventory inv, Container catalyst, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.CRYO_PUMP.get(), id);
        this.access = access;
        this.data = data;
        addSlot(new Slot(catalyst, 0, CATALYST_X, CATALYST_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return CryoPumpMath.isCatalyst(stack);
            }
        });
        this.containerSlotCount = 1;
        addPlayerSlots(inv, PLAYER_INV_X, PLAYER_INV_Y);
        addDataSlots(data);
    }

    public int water() {
        return data.get(0);
    }

    public int waterCapacity() {
        return Math.max(1, data.get(1));
    }

    public int catalystCharge() {
        return data.get(2);
    }

    public int catalystMax() {
        return data.get(3);
    }

    public int status() {
        return data.get(4);
    }

    public int ratePerSecond() {
        return data.get(5);
    }

    public boolean isWorking() {
        return status() == CryoPumpBlockEntity.STATUS_WORKING;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.CRYO_PUMP.get());
    }
}
