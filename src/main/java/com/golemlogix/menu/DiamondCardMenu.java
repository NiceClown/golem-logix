package com.golemlogix.menu;

import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.CopperPunchCardItem;
import com.golemlogix.items.DiamondPunchCardItem;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Held-item configuration menu for an encoded {@link DiamondPunchCardItem}: lets the player cycle per-input
 * target machine sides (Default / Up / Down / North / South / East / West), reset all sides, or clear the pattern.
 */
public class DiamondCardMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 220;
    public static final int INPUT_SLOTS = 9;

    public static final int BUTTON_CYCLE_NEXT_BASE = 0;   // 0..8
    public static final int BUTTON_CYCLE_PREV_BASE = 10;  // 10..18
    public static final int BUTTON_RESET_SLOT_BASE = 20;  // 20..28
    public static final int BUTTON_RESET_ALL = 30;
    public static final int BUTTON_CLEAR_PATTERN = 31;

    /** Deterministic cycle order for per-input target faces: Default -> Up -> Down -> North -> South -> East -> West. */
    public static final @Nullable Direction[] FACE_CYCLE = {
            null, Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    public final int lockedSlot;
    private int lockedMenuSlot = -1;
    private final Inventory playerInventory;
    private final PatternData initialPattern;
    private final ContainerData faceData;

    public static int faceToIndex(@Nullable Direction face) {
        return com.golemlogix.data.InputFaceRouting.nameToCycleIndex(PatternData.serializeFace(face));
    }

    @Nullable
    public static Direction indexToFace(int index) {
        return PatternData.parseFace(com.golemlogix.data.InputFaceRouting.cycleIndexToName(index));
    }

    @Nullable
    public static Direction cycleFace(@Nullable Direction current, int delta) {
        return PatternData.parseFace(
                com.golemlogix.data.InputFaceRouting.cycleName(PatternData.serializeFace(current), delta));
    }

    public static DiamondCardMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        int locked = buf.readVarInt();
        PatternData data = PatternData.STREAM_CODEC.decode(buf);
        return new DiamondCardMenu(id, inv, locked, data);
    }

    public DiamondCardMenu(int id, Inventory inv, int lockedSlot, PatternData initialPattern) {
        super(ModMenus.DIAMOND_CARD.get(), id);
        this.lockedSlot = lockedSlot;
        this.playerInventory = inv;
        this.initialPattern = initialPattern;

        boolean server = !inv.player.level().isClientSide();
        if (server) {
            this.faceData = new ContainerData() {
                @Override
                public int get(int index) {
                    PatternData cur = currentPattern();
                    return cur != null ? faceToIndex(cur.inputFace(index)) : 0;
                }

                @Override
                public void set(int index, int value) {
                }

                @Override
                public int getCount() {
                    return INPUT_SLOTS;
                }
            };
        } else {
            SimpleContainerData clientFaces = new SimpleContainerData(INPUT_SLOTS);
            for (int i = 0; i < INPUT_SLOTS; i++) {
                clientFaces.set(i, faceToIndex(initialPattern.inputFace(i)));
            }
            this.faceData = clientFaces;
        }

        this.containerSlotCount = 0;
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        lockCardSlot(inv);
        this.addDataSlots(this.faceData);
    }

    private void lockCardSlot(Inventory inv) {
        if (lockedSlot < 0 || lockedSlot >= Inventory.INVENTORY_SIZE) {
            return;
        }
        for (int i = playerStart; i < playerEnd; i++) {
            Slot s = this.slots.get(i);
            if (s.container == inv && s.getContainerSlot() == lockedSlot) {
                Slot lock = new LockedSlot(inv, lockedSlot, s.x, s.y);
                lock.index = i;
                this.slots.set(i, lock);
                this.lockedMenuSlot = i;
                break;
            }
        }
    }

    /** Slot holding the currently configured Diamond Punch Card: cannot be picked up, swapped, or dropped. */
    public static final class LockedSlot extends Slot {
        public LockedSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    public int lockedMenuSlot() {
        return lockedMenuSlot;
    }

    public ItemStack cardStack() {
        if (lockedSlot < 0 || lockedSlot >= playerInventory.getContainerSize()) {
            return ItemStack.EMPTY;
        }
        return playerInventory.getItem(lockedSlot);
    }

    @Nullable
    public PatternData currentPattern() {
        ItemStack stack = cardStack();
        if (stack.getItem() instanceof DiamondPunchCardItem) {
            PatternData live = stack.get(ModDataComponents.PATTERN.get());
            if (live != null) {
                return live;
            }
        }
        return playerInventory.player.level().isClientSide() ? initialPattern : null;
    }

    public PatternData.Mode patternMode() {
        PatternData cur = currentPattern();
        return cur != null ? cur.mode() : initialPattern.mode();
    }

    public boolean supportsRouting() {
        return patternMode() == PatternData.Mode.PROCESSING;
    }

    public List<ItemStack> inputs() {
        PatternData cur = currentPattern();
        return cur != null ? cur.inputs() : initialPattern.inputs();
    }

    public List<ItemStack> outputs() {
        PatternData cur = currentPattern();
        return cur != null ? cur.outputs() : initialPattern.outputs();
    }

    /** Current synced face override for input slot {@code slot} (null = Default). */
    @Nullable
    public Direction faceFor(int slot) {
        if (slot < 0 || slot >= INPUT_SLOTS) {
            return null;
        }
        return indexToFace(faceData.get(slot));
    }

    public boolean hasAnyFaceOverride() {
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (faceData.get(i) != 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (lockedSlot >= 0) {
            if (slotId >= 0 && slotId == lockedMenuSlot) {
                return;
            }
            if (clickType == ContainerInput.SWAP && button == lockedSlot) {
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide()) {
            return true;
        }
        if (!stillValid(player)) {
            return false;
        }
        ItemStack card = cardStack();
        PatternData data = card.get(ModDataComponents.PATTERN.get());
        if (data == null) {
            return false;
        }

        if (id == BUTTON_CLEAR_PATTERN) {
            ItemStack blank = new ItemStack(card.getItem(), 1);
            playerInventory.setItem(lockedSlot, blank);
            playerInventory.setChanged();
            syncOffhandIfNeeded(player);
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 0.8f);
            player.sendOverlayMessage(Component.translatable("message.golem_logix.card.cleared"));
            player.closeContainer();
            return true;
        }

        if (data.mode() != PatternData.Mode.PROCESSING) {
            return false;
        }

        PatternData updated = null;
        if (id >= BUTTON_CYCLE_NEXT_BASE && id < BUTTON_CYCLE_NEXT_BASE + INPUT_SLOTS) {
            int slot = id - BUTTON_CYCLE_NEXT_BASE;
            if (isEditableInput(data, slot)) {
                updated = data.withInputFace(slot, cycleFace(data.inputFace(slot), 1));
            }
        } else if (id >= BUTTON_CYCLE_PREV_BASE && id < BUTTON_CYCLE_PREV_BASE + INPUT_SLOTS) {
            int slot = id - BUTTON_CYCLE_PREV_BASE;
            if (isEditableInput(data, slot)) {
                updated = data.withInputFace(slot, cycleFace(data.inputFace(slot), -1));
            }
        } else if (id >= BUTTON_RESET_SLOT_BASE && id < BUTTON_RESET_SLOT_BASE + INPUT_SLOTS) {
            int slot = id - BUTTON_RESET_SLOT_BASE;
            if (isEditableInput(data, slot)) {
                updated = data.withInputFace(slot, null);
            }
        } else if (id == BUTTON_RESET_ALL) {
            updated = data.withoutInputFaces();
        } else {
            return false;
        }

        if (updated != null && !updated.equals(data)) {
            playerInventory.setItem(lockedSlot, CopperPunchCardItem.written(card.getItem(), updated));
            playerInventory.setChanged();
            syncOffhandIfNeeded(player);
            broadcastChanges();
        }
        return true;
    }

    private static boolean isEditableInput(PatternData data, int slot) {
        return slot >= 0 && slot < data.inputs().size() && !data.inputs().get(slot).isEmpty();
    }

    private void syncOffhandIfNeeded(Player player) {
        if (lockedSlot == Inventory.SLOT_OFFHAND && player instanceof ServerPlayer sp) {
            sp.inventoryMenu.broadcastChanges();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (lockedSlot < 0 || lockedSlot >= player.getInventory().getContainerSize()) {
            return false;
        }
        ItemStack s = player.getInventory().getItem(lockedSlot);
        return s.getItem() instanceof DiamondPunchCardItem && CopperPunchCardItem.hasPattern(s);
    }
}
