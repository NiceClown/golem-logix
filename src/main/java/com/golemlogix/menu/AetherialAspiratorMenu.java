package com.golemlogix.menu;

import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.init.ModMenus;
import com.golemlogix.init.ModSounds;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.Chronometers;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.system.Fuzzy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 54-slot (9x6) filter and settings menu for the {@link AetherialAspiratorItem}.
 * Supports editing either a standalone held Aspirator ({@code fromChronometer == false}) or the Aspirator installed
 * inside a {@link PortableChronometerItem} ({@code fromChronometer == true}, with a Back button returning to the Chronometer).
 */
public class AetherialAspiratorMenu extends GolemMenu {
    public static final int IMAGE_WIDTH = 212;
    public static final int IMAGE_HEIGHT = 252;

    public static final int FILTER_START = 0;
    public static final int FILTER_COUNT = AspiratorConfigData.SLOTS;
    public static final int FILTER_END = FILTER_START + FILTER_COUNT;

    public static final int GRID_X = 25;
    public static final int GRID_Y = 51;
    public static final int INV_Y = 171;

    public static final int BUTTON_TOGGLE_ENABLED = 0;
    public static final int BUTTON_RADIUS_DEC = 1;
    public static final int BUTTON_RADIUS_INC = 2;
    public static final int BUTTON_RADIUS_MIN = 3;
    public static final int BUTTON_RADIUS_MAX = 4;
    public static final int BUTTON_TOGGLE_GOLEM = 5;
    public static final int BUTTON_TOGGLE_MODE = 6;
    public static final int BUTTON_TOGGLE_FUZZY = 7;
    public static final int BUTTON_CLEAR = 8;
    public static final int BUTTON_BACK = 9;

    private static final int DATA_COUNT = 2;

    public final int lockedSlot;
    public final boolean fromChronometer;
    @Nullable
    public final BlockPos interfacePos;

    private final Player player;
    private final SimpleContainer filters = new SimpleContainer(FILTER_COUNT);
    private final ContainerData data;
    @Nullable
    private final ItemStack boundContainerStack;
    private int lockedMenuSlot = -1;

    private boolean enabled = true;
    private int radius = AspiratorConfigData.DEFAULT_RADIUS;
    private boolean showGolem = true;
    private boolean blacklist = false;
    private boolean fuzzy = false;

    public static AetherialAspiratorMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        int lockedSlot = buf.readVarInt();
        boolean fromChronometer = buf.readBoolean();
        boolean fromInterface = buf.readBoolean();
        BlockPos interfacePos = fromInterface ? buf.readBlockPos() : null;
        return new AetherialAspiratorMenu(id, inv, lockedSlot, fromChronometer, interfacePos, new SimpleContainerData(DATA_COUNT));
    }

    public AetherialAspiratorMenu(int id, Inventory inv, int lockedSlot, boolean fromChronometer) {
        this(id, inv, lockedSlot, fromChronometer, null, null);
    }

    public AetherialAspiratorMenu(int id, Inventory inv, BlockPos interfacePos) {
        this(id, inv, -1, false, interfacePos.immutable(), null);
    }

    private AetherialAspiratorMenu(int id, Inventory inv, int lockedSlot, boolean fromChronometer,
                                   @Nullable BlockPos interfacePos, @Nullable ContainerData clientData) {
        super(ModMenus.AETHERIAL_ASPIRATOR.get(), id);
        this.player = inv.player;
        this.lockedSlot = lockedSlot;
        this.fromChronometer = fromChronometer;
        this.interfacePos = interfacePos;

        for (int i = 0; i < FILTER_COUNT; i++) {
            int col = i % AspiratorConfigData.COLS;
            int row = i / AspiratorConfigData.COLS;
            this.addSlot(new GhostSlot(filters, i, GRID_X + col * 18, GRID_Y + row * 18));
        }

        this.containerSlotCount = FILTER_END;
        addPlayerSlots(inv, GRID_X, INV_Y);
        lockTargetSlot(inv);

        if (clientData != null) {
            this.boundContainerStack = null;
            this.data = clientData;
        } else {
            this.boundContainerStack = resolveSlotContainer();
            loadFromTarget();
            this.data = new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> radius;
                        case 1 -> packFlags();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {
                }

                @Override
                public int getCount() {
                    return DATA_COUNT;
                }
            };
        }
        addDataSlots(this.data);
    }

    private void lockTargetSlot(Inventory inv) {
        if (lockedSlot < 0 || lockedSlot >= Inventory.INVENTORY_SIZE) {
            return;
        }
        for (int i = playerStart; i < playerEnd; i++) {
            Slot s = this.slots.get(i);
            if (s.container == inv && s.getContainerSlot() == lockedSlot) {
                Slot lock = new TerminalMenu.LockedSlot(inv, lockedSlot, s.x, s.y);
                lock.index = i;
                this.slots.set(i, lock);
                lockedMenuSlot = i;
            }
        }
    }

    public int lockedMenuSlot() {
        return lockedMenuSlot;
    }

    private int packFlags() {
        return (enabled ? 1 : 0)
                | (showGolem ? 2 : 0)
                | (blacklist ? 4 : 0)
                | (fuzzy ? 8 : 0);
    }

    public int radius() {
        return AspiratorConfigData.clampRadius(data.get(0));
    }

    public boolean isEnabled() {
        return (data.get(1) & 1) != 0;
    }

    public boolean isShowGolem() {
        return (data.get(1) & 2) != 0;
    }

    public boolean isBlacklist() {
        return (data.get(1) & 4) != 0;
    }

    public boolean isFuzzy() {
        return (data.get(1) & 8) != 0;
    }

    public boolean isFilterSlot(int slotId) {
        return slotId >= FILTER_START && slotId < FILTER_END;
    }

    public int filledCount() {
        int n = 0;
        for (int i = 0; i < FILTER_COUNT; i++) {
            if (!filters.getItem(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    public boolean fromInterface() {
        return interfacePos != null;
    }

    public boolean hasBackButton() {
        return fromChronometer || interfacePos != null;
    }

    @Nullable
    private InterfaceBlockEntity resolveInterface() {
        if (interfacePos == null) {
            return null;
        }
        Level level = player.level();
        if (!level.isLoaded(interfacePos)) {
            return null;
        }
        if (player.distanceToSqr(interfacePos.getX() + 0.5, interfacePos.getY() + 0.5, interfacePos.getZ() + 0.5) > 64.0) {
            return null;
        }
        if (!GolemMenu.hasBuildPermission(player, level, interfacePos)) {
            return null;
        }
        return level.getBlockEntity(interfacePos) instanceof InterfaceBlockEntity ibe && !ibe.isRemoved() ? ibe : null;
    }

    @Nullable
    private ItemStack resolveSlotContainer() {
        if (interfacePos != null) {
            return null;
        }
        if (fromChronometer) {
            if (lockedSlot == Chronometers.CURIO) {
                ItemStack worn = Chronometers.worn(player);
                return Chronometers.is(worn) ? worn : null;
            }
            if (lockedSlot == Inventory.SLOT_OFFHAND) {
                ItemStack off = player.getOffhandItem();
                return Chronometers.is(off) ? off : null;
            }
            if (lockedSlot >= 0 && lockedSlot < Inventory.INVENTORY_SIZE) {
                ItemStack s = player.getInventory().getItem(lockedSlot);
                return Chronometers.is(s) ? s : null;
            }
            return null;
        }
        if (lockedSlot == Inventory.SLOT_OFFHAND) {
            ItemStack off = player.getOffhandItem();
            return off.getItem() instanceof AetherialAspiratorItem ? off : null;
        }
        if (lockedSlot >= 0 && lockedSlot < Inventory.INVENTORY_SIZE) {
            ItemStack held = player.getInventory().getItem(lockedSlot);
            return held.getItem() instanceof AetherialAspiratorItem ? held : null;
        }
        return null;
    }

    @Nullable
    private ItemStack resolveBoundContainer() {
        ItemStack live = resolveSlotContainer();
        if (live == null || live.isEmpty()) {
            return null;
        }
        if (!player.level().isClientSide() && (boundContainerStack == null || live != boundContainerStack)) {
            return null;
        }
        return live;
    }

    @Nullable
    private ItemStack resolveChronometer() {
        return fromChronometer ? resolveBoundContainer() : null;
    }

    private ItemStack resolveTargetModule() {
        if (interfacePos != null) {
            InterfaceBlockEntity ibe = resolveInterface();
            return ibe != null ? ibe.aspiratorStack() : ItemStack.EMPTY;
        }
        if (fromChronometer) {
            ItemStack chrono = resolveChronometer();
            return chrono != null ? PortableChronometerItem.getAspirator(chrono) : ItemStack.EMPTY;
        }
        ItemStack held = resolveBoundContainer();
        return held != null ? held : ItemStack.EMPTY;
    }

    private void loadFromTarget() {
        ItemStack mod = resolveTargetModule();
        AspiratorConfigData cfg = AetherialAspiratorItem.getConfig(mod);
        for (int i = 0; i < FILTER_COUNT; i++) {
            filters.setItem(i, cfg.filterAt(i).copy());
        }
        this.enabled = cfg.enabled();
        this.radius = cfg.radius();
        this.showGolem = cfg.showGolem();
        this.blacklist = cfg.blacklist();
        this.fuzzy = cfg.fuzzy();
    }

    private void saveToTarget() {
        if (player.level().isClientSide()) {
            return;
        }
        List<ItemStack> list = new ArrayList<>(FILTER_COUNT);
        for (int i = 0; i < FILTER_COUNT; i++) {
            ItemStack s = filters.getItem(i);
            list.add(s.isEmpty() || FluidGhostItem.is(s) ? ItemStack.EMPTY : s.copyWithCount(1));
        }
        AspiratorConfigData next = new AspiratorConfigData(list, blacklist, fuzzy, enabled, radius, showGolem);
        if (interfacePos != null) {
            InterfaceBlockEntity ibe = resolveInterface();
            if (ibe == null || !ibe.hasAspirator()) {
                return;
            }
            ibe.setAspiratorConfig(next);
            return;
        }
        if (fromChronometer) {
            ItemStack chrono = resolveChronometer();
            if (chrono == null) {
                return;
            }
            ItemStack installed = PortableChronometerItem.getAspirator(chrono);
            if (installed.isEmpty()) {
                return;
            }
            ItemStack updated = installed.copyWithCount(1);
            AetherialAspiratorItem.setConfig(updated, next);
            PortableChronometerItem.setAspirator(chrono, updated);
            player.getInventory().setChanged();
        } else {
            ItemStack mod = resolveTargetModule();
            if (mod.isEmpty()) {
                return;
            }
            AetherialAspiratorItem.setConfig(mod, next);
            player.getInventory().setChanged();
        }
    }

    public static ItemStack normalizeFilter(ItemStack raw) {
        if (raw.isEmpty() || FluidGhostItem.is(raw)) {
            return ItemStack.EMPTY;
        }
        return Fuzzy.plain(raw).copyWithCount(1);
    }

    private boolean addUniqueFilter(ItemStack normalized) {
        if (normalized.isEmpty()) {
            return false;
        }
        int firstEmpty = -1;
        for (int i = 0; i < FILTER_COUNT; i++) {
            ItemStack existing = filters.getItem(i);
            if (existing.isEmpty()) {
                if (firstEmpty < 0) {
                    firstEmpty = i;
                }
            } else if (ItemStack.isSameItemSameComponents(Fuzzy.plain(existing), normalized)) {
                return false;
            }
        }
        if (firstEmpty >= 0) {
            filters.setItem(firstEmpty, normalized);
            return true;
        }
        return false;
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (resolveTargetModule().isEmpty()) {
            return false;
        }
        switch (id) {
            case BUTTON_TOGGLE_ENABLED -> {
                enabled = !enabled;
                saveToTarget();
                playClick(p, enabled ? 1.45f : 1.05f);
                return true;
            }
            case BUTTON_RADIUS_DEC -> {
                int next = AspiratorConfigData.clampRadius(radius - 1);
                if (next != radius) {
                    radius = next;
                    saveToTarget();
                    playClick(p, 1.15f);
                }
                return true;
            }
            case BUTTON_RADIUS_INC -> {
                int next = AspiratorConfigData.clampRadius(radius + 1);
                if (next != radius) {
                    radius = next;
                    saveToTarget();
                    playClick(p, 1.35f);
                }
                return true;
            }
            case BUTTON_RADIUS_MIN -> {
                if (radius != AspiratorConfigData.MIN_RADIUS) {
                    radius = AspiratorConfigData.MIN_RADIUS;
                    saveToTarget();
                    playClick(p, 1.0f);
                }
                return true;
            }
            case BUTTON_RADIUS_MAX -> {
                if (radius != AspiratorConfigData.MAX_RADIUS) {
                    radius = AspiratorConfigData.MAX_RADIUS;
                    saveToTarget();
                    playClick(p, 1.5f);
                }
                return true;
            }
            case BUTTON_TOGGLE_GOLEM -> {
                showGolem = !showGolem;
                saveToTarget();
                playClick(p, showGolem ? 1.4f : 1.1f);
                return true;
            }
            case BUTTON_TOGGLE_MODE -> {
                blacklist = !blacklist;
                saveToTarget();
                playClick(p, 1.25f);
                return true;
            }
            case BUTTON_TOGGLE_FUZZY -> {
                fuzzy = !fuzzy;
                saveToTarget();
                playClick(p, 1.3f);
                return true;
            }
            case BUTTON_CLEAR -> {
                boolean any = false;
                for (int i = 0; i < FILTER_COUNT; i++) {
                    if (!filters.getItem(i).isEmpty()) {
                        filters.setItem(i, ItemStack.EMPTY);
                        any = true;
                    }
                }
                if (any) {
                    saveToTarget();
                    playClick(p, 0.95f);
                }
                return true;
            }
            case BUTTON_BACK -> {
                if (fromChronometer && p instanceof ServerPlayer sp) {
                    ItemStack chrono = resolveChronometer();
                    if (chrono != null) {
                        playClick(sp, 1.2f);
                        PortableChronometerItem.open(sp, chrono, lockedSlot);
                        return true;
                    }
                } else if (interfacePos != null && p instanceof ServerPlayer sp) {
                    InterfaceBlockEntity ibe = resolveInterface();
                    if (ibe != null) {
                        playClick(sp, 1.2f);
                        sp.openMenu(new SimpleMenuProvider(
                                (cid, inv, pl) -> new InterfaceMenu(cid, inv, ibe.getConfig(), ibe.getStock(),
                                        ibe.getInbox(), ibe.getUpgrades(), ibe.getAspirator(), ibe.menuData(), ibe),
                                Component.translatable("block.golem_logix.golem_interface")));
                        return true;
                    }
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    private static void playClick(Player p, float pitch) {
        if (!p.level().isClientSide()) {
            p.level().playSound(null, p.blockPosition(), ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.25f, pitch);
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player p) {
        if (lockedSlot >= 0) {
            if (slotId >= 0 && slotId == lockedMenuSlot) {
                return;
            }
            if (clickType == ContainerInput.SWAP && button == lockedSlot) {
                return;
            }
        }
        if (isFilterSlot(slotId)) {
            handleFilterClick(slotId - FILTER_START, clickType);
            return;
        }
        super.clicked(slotId, button, clickType, p);
    }

    private void handleFilterClick(int fi, ContainerInput clickType) {
        if (resolveTargetModule().isEmpty()) {
            return;
        }
        if (clickType == ContainerInput.QUICK_MOVE) {
            filters.setItem(fi, ItemStack.EMPTY);
            saveToTarget();
            return;
        }
        if (clickType != ContainerInput.PICKUP) {
            return;
        }
        ItemStack carried = getCarried();
        if (!carried.isEmpty()) {
            ItemStack normalized = normalizeFilter(carried);
            if (!normalized.isEmpty()) {
                filters.setItem(fi, normalized);
                saveToTarget();
            }
            return;
        }
        if (!filters.getItem(fi).isEmpty()) {
            filters.setItem(fi, ItemStack.EMPTY);
            saveToTarget();
        }
    }

    @Override
    public void setGhost(Player p, int slotId, ItemStack stack) {
        if (!isFilterSlot(slotId) || resolveTargetModule().isEmpty()) {
            return;
        }
        int fi = slotId - FILTER_START;
        if (stack.isEmpty()) {
            filters.setItem(fi, ItemStack.EMPTY);
            saveToTarget();
            return;
        }
        ItemStack normalized = normalizeFilter(stack);
        if (!normalized.isEmpty()) {
            filters.setItem(fi, normalized);
            saveToTarget();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || slot instanceof GhostSlot || slot instanceof TerminalMenu.LockedSlot) {
            return ItemStack.EMPTY;
        }
        if (index >= playerStart && index < playerEnd && !resolveTargetModule().isEmpty()) {
            ItemStack normalized = normalizeFilter(slot.getItem());
            if (!normalized.isEmpty() && addUniqueFilter(normalized)) {
                saveToTarget();
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean fuzzyActive(int slotId) {
        return isFilterSlot(slotId) && itemGhost(slotId) && isFuzzy();
    }

    @Override
    public void cycleFuzzy(int slotId) {
        super.cycleFuzzy(slotId);
        if (isFilterSlot(slotId)) {
            saveToTarget();
        }
    }

    @Override
    public void setFuzzyTag(int slotId, String tagId) {
        super.setFuzzyTag(slotId, tagId);
        if (isFilterSlot(slotId)) {
            saveToTarget();
        }
    }

    @Override
    public boolean stillValid(Player p) {
        return !resolveTargetModule().isEmpty();
    }
}
