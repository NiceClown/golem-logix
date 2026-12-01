package com.golemlogix.menu;

import com.golemlogix.blockentity.PrometheusCageBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.SpiritGemItem;
import com.golemlogix.items.SpiritGemItem.SpiritTier;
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
import org.jetbrains.annotations.Nullable;

/**
 * Prometheus Cage window: active Spirit Gem slot (0), queued Spirit Gem slot (1),
 * Compressed Co-Processor upgrade slot on the right, and live rate/durability telemetry.
 */
public class PrometheusCageMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 166;
    public static final int ACTIVE_X = 62;
    public static final int ACTIVE_Y = 34;
    public static final int QUEUE_X = 98;
    public static final int QUEUE_Y = 34;
    public static final int DATA_COUNT = PrometheusCageBlockEntity.DATA_COUNT;

    private final ContainerLevelAccess access;
    private final ContainerData data;

    public static PrometheusCageMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new PrometheusCageMenu(id, inv, new SimpleContainer(2),
                new SimpleContainer(UpgradeSpec.PROMETHEUS_CAGE.slots()),
                new SimpleContainerData(DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public PrometheusCageMenu(int id, Inventory inv, Container gems, Container upgrades,
                              ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.PROMETHEUS_CAGE.get(), id);
        this.access = access;
        this.data = data;

        addSlot(new SpiritGemSlot(gems, PrometheusCageBlockEntity.SLOT_ACTIVE, ACTIVE_X, ACTIVE_Y));
        addSlot(new SpiritGemSlot(gems, PrometheusCageBlockEntity.SLOT_QUEUE, QUEUE_X, QUEUE_Y));
        this.containerSlotCount = 2;

        addUpgradeSlots(upgrades, UpgradeSpec.PROMETHEUS_CAGE, IMAGE_WIDTH + 5, 8);
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    @Nullable
    public SpiritTier activeTier() {
        return SpiritTier.byDataId(data.get(0));
    }

    public int activeDurability() {
        return unpackInt(data, 1, 2);
    }

    public int activeMaxDurability() {
        return unpackInt(data, 3, 4);
    }

    public double ratePerSecond() {
        return unpackInt(data, 5, 6) / 10.0;
    }

    public int status() {
        return data.get(7);
    }

    public boolean isWorking() {
        return data.get(8) != 0;
    }

    public boolean isDisabledByConfig() {
        int s = status();
        return s == PrometheusCageBlockEntity.STATUS_DISABLED_BY_CONFIG
                || s == PrometheusCageBlockEntity.STATUS_NO_OCCULTISM;
    }

    public int coprocessors() {
        return data.get(9);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.PROMETHEUS_CAGE.get());
    }

    private static final class SpiritGemSlot extends Slot {
        SpiritGemSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof SpiritGemItem;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
