package com.golemlogix.menu;

import com.golemlogix.crafting.CraftingPlan;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.init.ModMenus;
import com.golemlogix.init.ModSounds;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.Chronometers;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.network.CraftPlanPayload;
import com.golemlogix.network.CraftRequestPayload;
import com.golemlogix.network.TerminalActionPayload;
import com.golemlogix.network.TerminalInfoPayload;
import com.golemlogix.network.TerminalListPayload;
import com.golemlogix.security.SecurityPermission;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.Recipes;
import com.golemlogix.system.SourceHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Network terminal menu. The item list does not live in slots: the server sends it in packets
 * ({@link TerminalSync}), the client draws it (search and sorting happen on the client), and the player's
 * actions come back in packets. The "Crafting Terminal" variant (and the Portable Chronometer) adds a 3x3
 * grid that refills from the network. Autocraft orders live in {@link TerminalOrders} and cursor fluid
 * container transactions in {@link TerminalFluids}.
 */
public class TerminalMenu extends GolemMenu {
    public static final int LIST_X = 10;
    public static final int LIST_Y = 24;
    public static final int COLS = 9;
    public static final int WIDTH = 186;

    public static final int CRAFT_GRID_X = 36;
    public static final int RESULT_X = 130;
    /** Chronometer: the Source charge gauge to the right of the result. */
    public static final int GAUGE_X = 160;
    /** Wireless Chronometer: external right-hand brass tab holding the Aetherial Aspirator slot & quick controls. */
    public static final int ASPIRATOR_TAB_X = WIDTH;
    public static final int ASPIRATOR_TAB_Y = 114;
    public static final int ASPIRATOR_TAB_W = 46;
    public static final int ASPIRATOR_TAB_H = 68;
    public static final int ASPIRATOR_SLOT_X = ASPIRATOR_TAB_X + 15;
    public static final int ASPIRATOR_SLOT_Y = ASPIRATOR_TAB_Y + 9;
    public static final int BUTTON_CLEAR_GRID = 0;
    public static final int BUTTON_OPEN_ASPIRATOR = 1;
    public static final int BUTTON_TOGGLE_ASPIRATOR = 2;
    public static final int BUTTON_CYCLE_CRAFT_CONFLICT_PREV = 18;
    public static final int BUTTON_CYCLE_CRAFT_CONFLICT_NEXT = 19;
    public static final int BUTTON_SELECT_CRAFT_CONFLICT_BASE = 10_000;

    /** Default number of list rows of the window. */
    public static int defaultRows(boolean crafting) {
        return crafting ? 3 : 5;
    }

    /** The status line (12 px) right under the list. */
    public static int infoY(int rows) {
        return LIST_Y + rows * 18 + 3;
    }

    public static int craftY(int rows) {
        return infoY(rows) + 14;
    }

    /**
     * Top of the player inventory; the normal terminal has an "Inventory" label above it (invY - 11). The crafting terminal has no label:
     * this way the window (236 px) fits a 1280x720 screen at GUI scale 3.
     */
    public static int invY(boolean crafting, int rows) {
        return crafting ? craftY(rows) + 54 + 5 : infoY(rows) + 26;
    }

    public static int imageHeight(boolean crafting, int rows) {
        return invY(crafting, rows) + 82;
    }

    // --- shared state
    public final boolean crafting;
    public final boolean wireless;
    /**
     * Inventory slot with the Chronometer the terminal was opened through (0..8 hotbar, 40 offhand; -1 none). While the window
     * is open the Chronometer in it does not move: otherwise it would leave the inventory (to the cursor, the network, the ground) and the window would close.
     */
    public final int lockedSlot;
    private int lockedMenuSlot = -1;
    private int aspiratorMenuSlot = -1;
    private final SimpleContainer aspiratorContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            persistAspiratorSlot();
        }
    };
    private boolean syncingAspirator;
    /** How many list rows are shown (client; the server does not depend on the layout). */
    public int rows;

    // --- server side
    @Nullable
    private final Level netLevel;
    @Nullable
    private final BlockPos anchor;
    @Nullable
    private final BlockPos devicePos;
    @Nullable
    private final Block expectedBlock;
    private final int wirelessTier;
    /** Exact Chronometer stack instance bound at open time on the server; removal or replacement invalidates the menu. */
    @Nullable
    private final ItemStack boundChronometer;
    private final TerminalSync sync = new TerminalSync();
    private long lastDrainTick = -1;

    // --- crafting
    private final CraftingContainer craftSlots;
    private final ResultContainer resultSlots = new ResultContainer();
    private final Player player;
    private boolean updatingGrid;
    private ItemStack lastCraftResult = ItemStack.EMPTY;
    @Nullable
    private RecipeHolder<CraftingRecipe> activeCraftRecipe;
    /** Also track a nonempty grid with no match so a reload can make a new recipe visible. */
    @Nullable
    private WeakReference<RecipeMap> previewRecipes;
    @Nullable
    private ItemStack preferredCraftOutput;
    private final java.util.Map<List<ItemKey>, ItemStack> rememberedCraftOutputs = new java.util.HashMap<>();

    // --- client side
    private final ArrayList<TerminalListPayload.Entry> clientEntryList = new ArrayList<>();
    private final ArrayList<EntryKey> clientEntryKeyList = new ArrayList<>();
    public final List<TerminalListPayload.Entry> clientEntries = clientEntryList;
    private Object2IntOpenHashMap<EntryKey> clientIndex = newClientIndex(16);
    private int clientIndexCap = 16;
    public TerminalInfoPayload clientInfo = null;
    public int clientVersion = 0;
    private boolean lastUpdateCountOnly = false;
    private final ArrayList<EntryKey> lastDeltaKeys = new ArrayList<>();
    private final ArrayList<TerminalListPayload.Entry> lastDeltaEntries = new ArrayList<>();
    private static final int MAX_INPLACE_DELTA = 128;
    /** Client: the last order plan received (for the order window's planner). */
    @Nullable
    public CraftPlanPayload clientPlan;

    /** Non-copying lookup key for {@link #clientIndex} and {@code TerminalCatalog}; {@link TerminalListPayload.Entry#key()} is never mutated. */
    public static final class EntryKey {
        final ItemStack stack;
        final int hash;

        public EntryKey(ItemStack stack) {
            this.stack = stack;
            this.hash = ItemStack.hashItemAndComponents(stack);
        }

        public ItemStack stack() {
            return stack;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof EntryKey k && hash == k.hash && ItemStack.isSameItemSameComponents(stack, k.stack);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    public EntryKey clientEntryKey(int index) {
        return clientEntryKeyList.get(index);
    }

    public boolean isLastUpdateCountOnly() {
        return lastUpdateCountOnly;
    }

    public List<EntryKey> lastDeltaKeys() {
        return lastDeltaKeys;
    }

    public List<TerminalListPayload.Entry> lastDeltaEntries() {
        return lastDeltaEntries;
    }

    private static Object2IntOpenHashMap<EntryKey> newClientIndex(int expected) {
        Object2IntOpenHashMap<EntryKey> map = new Object2IntOpenHashMap<>(expected);
        map.defaultReturnValue(-1);
        return map;
    }

    public static TerminalMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        boolean crafting = buf.readBoolean();
        boolean wireless = buf.readBoolean();
        int locked = wireless ? buf.readVarInt() : -1;
        return new TerminalMenu(id, inv, null, null, null, null, crafting, wireless, 0, locked);
    }

    public TerminalMenu(int id, Inventory inv, @Nullable Level netLevel, @Nullable BlockPos anchor,
                        @Nullable BlockPos devicePos, @Nullable Block expectedBlock,
                        boolean crafting, boolean wireless, int wirelessTier) {
        this(id, inv, netLevel, anchor, devicePos, expectedBlock, crafting, wireless, wirelessTier, -1);
    }

    public TerminalMenu(int id, Inventory inv, @Nullable Level netLevel, @Nullable BlockPos anchor,
                        @Nullable BlockPos devicePos, @Nullable Block expectedBlock,
                        boolean crafting, boolean wireless, int wirelessTier, int lockedSlot) {
        super(ModMenus.TERMINAL.get(), id);
        this.lockedSlot = lockedSlot;
        this.player = inv.player;
        this.netLevel = netLevel;
        this.anchor = anchor;
        this.devicePos = devicePos;
        this.expectedBlock = expectedBlock;
        this.crafting = crafting;
        this.wireless = wireless;
        this.wirelessTier = wirelessTier;
        this.boundChronometer = wireless ? resolveSlotChronometer(inv.player) : null;
        this.rows = defaultRows(crafting);
        this.craftSlots = new TransientCraftingContainer(this, 3, 3);

        if (crafting) {
            int cy = craftY(rows);
            this.addSlot(new NetworkResultSlot(inv.player, craftSlots, resultSlots, 0, RESULT_X, cy + 18));
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    this.addSlot(new Slot(craftSlots, c + r * 3, CRAFT_GRID_X + c * 18, cy + r * 18));
                }
            }
            this.containerSlotCount = 10;
        }
        if (wireless) {
            initAspiratorSlot();
        }
        addPlayerSlots(inv, LIST_X, invY(crafting, rows));
        if (wireless) {
            lockChronometerSlot(inv);
        }
    }

    private void initAspiratorSlot() {
        ItemStack chrono = chronometer();
        if (chrono != null) {
            ItemStack installed = PortableChronometerItem.getAspirator(chrono);
            if (!installed.isEmpty()) {
                syncingAspirator = true;
                try {
                    aspiratorContainer.setItem(0, installed.copy());
                } finally {
                    syncingAspirator = false;
                }
            }
        }
        aspiratorMenuSlot = this.slots.size();
        this.addSlot(new Slot(aspiratorContainer, 0, ASPIRATOR_SLOT_X, ASPIRATOR_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof AetherialAspiratorItem
                        && (player.level().isClientSide() || chronometer() != null);
            }

            @Override
            public boolean mayPickup(Player p) {
                return p.level().isClientSide() || chronometer(p) != null;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
    }

    private void persistAspiratorSlot() {
        if (syncingAspirator || player == null || player.level().isClientSide()) {
            return;
        }
        ItemStack live = chronometer();
        if (live != null) {
            PortableChronometerItem.setAspirator(live, aspiratorContainer.getItem(0));
            player.getInventory().setChanged();
        }
    }

    /** Menu slot index of the Chronometer's Aetherial Aspirator upgrade slot, or -1 on wired terminals. */
    public int aspiratorMenuSlot() {
        return aspiratorMenuSlot;
    }

    /** Current Aetherial Aspirator stack in the Chronometer upgrade slot, or EMPTY. */
    public ItemStack aspiratorStack() {
        if (aspiratorMenuSlot < 0 || aspiratorMenuSlot >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = this.slots.get(aspiratorMenuSlot).getItem();
        return (!s.isEmpty() && s.getItem() instanceof AetherialAspiratorItem) ? s : ItemStack.EMPTY;
    }

    public boolean hasAspirator() {
        return !aspiratorStack().isEmpty();
    }

    public boolean isAspiratorEnabled() {
        ItemStack mod = aspiratorStack();
        return !mod.isEmpty() && AetherialAspiratorItem.getConfig(mod).enabled();
    }

    /** Locks the inventory slot holding the active Chronometer (Curios slots are outside this menu). */
    private void lockChronometerSlot(Inventory inv) {
        if (lockedSlot < 0 || lockedSlot >= Inventory.INVENTORY_SIZE) {
            return;
        }
        for (int i = playerStart; i < playerEnd; i++) {
            Slot s = this.slots.get(i);
            if (s.container == inv && s.getContainerSlot() == lockedSlot) {
                Slot lock = new LockedSlot(inv, lockedSlot, s.x, s.y);
                lock.index = i;
                this.slots.set(i, lock);
                lockedMenuSlot = i;
            }
        }
    }

    /** The slot with the Chronometer of the open terminal: it cannot be taken, replaced or thrown out. */
    public static final class LockedSlot extends Slot {
        LockedSlot(Container container, int slot, int x, int y) {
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

    /** Number of the locked menu slot (-1 = none): the screen draws a frame on it. */
    public int lockedMenuSlot() {
        return lockedMenuSlot;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (lockedSlot >= 0) {
            // any clicks on the Chronometer slot and swapping with it by a hotbar number (or F with the offhand) do nothing
            if (slotId >= 0 && slotId == lockedMenuSlot) {
                return;
            }
            if (clickType == ContainerInput.SWAP && button == lockedSlot) {
                return;
            }
        }
        if (wireless && slotId >= 0 && slotId == aspiratorMenuSlot && !player.level().isClientSide()
                && chronometer(player) == null) {
            return;
        }
        if (crafting && slotId == 0 && !player.level().isClientSide() && !verifyLiveCraftResult()) {
            broadcastFullState();
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /** Client: a new list height; the grid and inventory slots move down or up. */
    public void relayout(int newRows) {
        this.rows = newRows;
        if (crafting) {
            int cy = craftY(rows);
            Slot result = this.slots.get(0);
            result.x = RESULT_X;
            result.y = cy + 18;
            for (int i = 0; i < 9; i++) {
                Slot s = this.slots.get(1 + i);
                s.x = CRAFT_GRID_X + (i % 3) * 18;
                s.y = cy + (i / 3) * 18;
            }
        }
        int iy = invY(crafting, rows);
        for (int i = playerStart; i < playerEnd; i++) {
            int k = i - playerStart;
            Slot s = this.slots.get(i);
            s.x = LIST_X + (k % 9) * 18;
            s.y = k < 27 ? iy + (k / 9) * 18 : iy + 58;
        }
    }

    // =================================================================== server

    /**
     * Returns the cached server network for this terminal. Safe without a forced scan because {@code NetworkCache}
     * invalidates synchronously on block/plug/telegraph/multiblock/periscope mutations, while core power, security
     * cards, drive-bay disks/priorities, crafting CPUs, and pattern indexes are read live through cached BE refs.
     */
    private GolemNetwork network() {
        return GolemNetwork.get(netLevel, anchor);
    }

    @Nullable
    private String accessError(GolemNetwork net) {
        return net.accessError(devicePos);
    }

    private boolean checkAccess(ServerPlayer sp, GolemNetwork net) {
        String err = accessError(net);
        if (err != null) {
            sp.sendOverlayMessage(Component.translatable(err));
            return false;
        }
        return true;
    }

    private static boolean requirePermission(ServerPlayer sp, GolemNetwork net, SecurityPermission permission) {
        if (!net.hasPermission(sp, permission)) {
            sp.sendOverlayMessage(Component.translatable("message.golem_logix.security_denied"));
            return false;
        }
        return true;
    }

    public void handleAction(ServerPlayer sp, TerminalActionPayload p) {
        if (netLevel == null) {
            return;
        }
        GolemNetwork net = network();
        if (!checkAccess(sp, net)) {
            return;
        }
        SecurityPermission required = switch (p.action()) {
            case TAKE_STACK, TAKE_HALF, TAKE_ONE, TO_INVENTORY, FLUID_FILL_CARRIED -> SecurityPermission.EXTRACT;
            case INSERT_ALL, INSERT_ONE, FLUID_DRAIN_CARRIED, CLEAR_GRID -> SecurityPermission.INSERT;
        };
        if (!requirePermission(sp, net, required)) {
            return;
        }
        sp.level().playSound(null, sp.blockPosition(), ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.25f, 1.4f);
        ItemStack keyStack = p.key();
        switch (p.action()) {
            case TAKE_STACK -> take(net, keyStack, Amount.STACK);
            case TAKE_HALF -> take(net, keyStack, Amount.HALF);
            case TAKE_ONE -> take(net, keyStack, Amount.ONE);
            case TO_INVENTORY -> toInventory(net, sp, keyStack);
            case INSERT_ALL -> insertCarried(net, false);
            case INSERT_ONE -> insertCarried(net, true);
            case FLUID_FILL_CARRIED -> recordDeviceInteraction(TerminalFluids.fillCarried(this, net, sp, p.fluid()));
            case FLUID_DRAIN_CARRIED -> recordDeviceInteraction(TerminalFluids.drainCarried(this, net, sp));
            case CLEAR_GRID -> clearGrid(net, sp);
        }
        sync.markDirty();
    }

    private void recordDeviceInteraction(ItemStack stack) {
        if (stack.isEmpty() || netLevel == null || netLevel.isClientSide() || devicePos == null || !netLevel.isLoaded(devicePos)) {
            return;
        }
        if (netLevel.getBlockState(devicePos).getBlock() instanceof com.golemlogix.blocks.AnalogTerminalBlock
                && netLevel.getBlockEntity(devicePos) instanceof com.golemlogix.blockentity.TerminalBlockEntity be) {
            be.recordInteraction(stack);
        }
    }

    private enum Amount {STACK, HALF, ONE}

    private void take(GolemNetwork net, ItemStack keyStack, Amount amount) {
        if (keyStack.isEmpty()) {
            return;
        }
        ItemKey key = ItemKey.of(keyStack);
        ItemStack carried = getCarried();
        if (!carried.isEmpty() && !key.matches(carried)) {
            return;
        }
        int max = key.stack().getMaxStackSize();
        int space = max - carried.getCount();
        if (space <= 0) {
            return;
        }
        long have = net.itemCountOf(key);
        if (have <= 0) {
            return;
        }
        int want = switch (amount) {
            case STACK -> (int) Math.min(max, have);
            case HALF -> (int) Math.max(1, (Math.min(max, have) + 1) / 2);
            case ONE -> 1;
        };
        want = Math.min(want, space);
        ItemStack got = net.extractItem(key.stack(), want, false);
        if (got.isEmpty()) {
            return;
        }
        recordDeviceInteraction(got);
        if (carried.isEmpty()) {
            setCarried(got);
        } else {
            carried.grow(got.getCount());
            setCarried(carried);
        }
    }

    private void toInventory(GolemNetwork net, ServerPlayer sp, ItemStack keyStack) {
        if (keyStack.isEmpty()) {
            return;
        }
        ItemKey key = ItemKey.of(keyStack);
        ItemStack got = net.extractItem(key.stack(), key.stack().getMaxStackSize(), false);
        if (got.isEmpty()) {
            return;
        }
        recordDeviceInteraction(got);
        sp.getInventory().add(got);
        if (!got.isEmpty()) {
            ItemStack rest = net.insertItem(got, false);
            if (!rest.isEmpty()) {
                sp.drop(rest, false);
            }
        }
    }

    private void insertCarried(GolemNetwork net, boolean one) {
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            return;
        }
        ItemStack sample = carried.copyWithCount(1);
        int n = one ? 1 : carried.getCount();
        ItemStack rest = net.insertItem(carried.copyWithCount(n), false);
        int accepted = n - rest.getCount();
        if (accepted > 0) {
            carried.shrink(accepted);
            setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            recordDeviceInteraction(sample);
        }
    }

    // ------------------------------------------------------------------ crafting grid

    private void drainGrid(ServerPlayer sp, @Nullable GolemNetwork net, boolean canInsert, boolean notifySlots) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = craftSlots.removeItemNoUpdate(i);
            if (s.isEmpty()) {
                continue;
            }
            if (canInsert && net != null) {
                s = net.insertItem(s, false);
            }
            if (!s.isEmpty()) {
                sp.getInventory().placeItemBackInInventory(s);
            }
        }
        if (notifySlots) {
            slotsChanged(craftSlots);
        }
    }

    private void clearGrid(GolemNetwork net, ServerPlayer sp) {
        if (!crafting) {
            return;
        }
        drainGrid(sp, net, true, true);
    }

    /** Runs a batch of crafting-grid mutations without re-running recipe lookup on every slot change. */
    private void withUpdatingGrid(Runnable action) {
        boolean prev = updatingGrid;
        updatingGrid = true;
        try {
            action.run();
        } finally {
            updatingGrid = prev;
        }
    }

    /**
     * A recipe from JEI ("+"): the grid contents go back to the network, then every cell is filled with the first ingredient option
     * that is in the network (or, if not, in the player's inventory). max = by full stacks, otherwise one each.
     */
    public void fillGrid(ServerPlayer sp, List<List<ItemStack>> options, boolean max) {
        fillGrid(sp, options, max, ItemStack.EMPTY);
    }

    public void fillGrid(ServerPlayer sp, List<List<ItemStack>> options, boolean max, ItemStack preferredOutput) {
        if (!crafting || netLevel == null) {
            return;
        }
        preferredCraftOutput = preferredOutput.isEmpty() ? null : preferredOutput.copy();
        GolemNetwork net = network();
        boolean netOnline = accessError(net) == null;
        // returning items from the grid requires INSERT; pulling ingredients requires EXTRACT
        boolean canInsert = netOnline && net.hasPermission(sp, SecurityPermission.INSERT);
        boolean canExtract = netOnline && net.hasPermission(sp, SecurityPermission.EXTRACT);
        withUpdatingGrid(() -> {
            drainGrid(sp, net, canInsert, false);

            Inventory inv = sp.getInventory();
            for (int i = 0; i < Math.min(9, options.size()); i++) {
                fillGridSlot(i, options.get(i), max, net, canExtract, inv);
            }
            inv.setChanged();
        });
        if (preferredCraftOutput != null && !craftSlots.isEmpty()) {
            rememberedCraftOutputs.put(craftGridSignature(), preferredCraftOutput.copy());
        }
        updateCraftResult();
        sync.markDirty();
    }

    private void fillGridSlot(int slotIndex, List<ItemStack> opts, boolean max, GolemNetwork net, boolean canExtract, Inventory inv) {
        for (ItemStack opt : opts) {
            if (opt.isEmpty()) {
                continue;
            }
            ItemStack key = opt.copyWithCount(1);
            int want = max ? key.getMaxStackSize() : 1;
            int have = canExtract ? net.extractItem(key, want, false).getCount() : 0;
            for (int k = 0; k < inv.getNonEquipmentItems().size() && have < want; k++) {
                if (k == lockedSlot) {
                    continue;
                }
                ItemStack st = inv.getNonEquipmentItems().get(k);
                if (ItemStack.isSameItemSameComponents(st, key)) {
                    int take = Math.min(want - have, st.getCount());
                    st.shrink(take);
                    if (st.isEmpty()) {
                        inv.setItem(k, ItemStack.EMPTY);
                    }
                    have += take;
                }
            }
            if (have > 0) {
                craftSlots.setItem(slotIndex, key.copyWithCount(have));
                return;
            }
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CLEAR_GRID && player instanceof ServerPlayer sp && netLevel != null) {
            GolemNetwork net = network();
            if (checkAccess(sp, net) && requirePermission(sp, net, SecurityPermission.INSERT)) {
                clearGrid(net, sp);
                sync.markDirty();
            }
            return true;
        }
        if (wireless && id == BUTTON_OPEN_ASPIRATOR && player instanceof ServerPlayer sp) {
            ItemStack chrono = chronometer();
            if (chrono != null && !PortableChronometerItem.getAspirator(chrono).isEmpty()) {
                sp.level().playSound(null, sp.blockPosition(), ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.25f, 1.35f);
                AetherialAspiratorItem.openForChronometer(sp, lockedSlot);
                return true;
            }
            return false;
        }
        if (wireless && id == BUTTON_TOGGLE_ASPIRATOR && player instanceof ServerPlayer sp) {
            ItemStack chrono = chronometer();
            if (chrono == null) {
                return false;
            }
            ItemStack mod = PortableChronometerItem.getAspirator(chrono);
            if (mod.isEmpty()) {
                return false;
            }
            AspiratorConfigData cur = AetherialAspiratorItem.getConfig(mod);
            ItemStack updated = mod.copyWithCount(1);
            AetherialAspiratorItem.setConfig(updated, cur.withEnabled(!cur.enabled()));
            PortableChronometerItem.setAspirator(chrono, updated);
            syncingAspirator = true;
            try {
                aspiratorContainer.setItem(0, updated.copy());
            } finally {
                syncingAspirator = false;
            }
            player.getInventory().setChanged();
            sp.level().playSound(null, sp.blockPosition(), ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.25f,
                    cur.enabled() ? 1.05f : 1.45f);
            return true;
        }
        if (crafting && id >= BUTTON_SELECT_CRAFT_CONFLICT_BASE && player instanceof ServerPlayer) {
            return selectCraftConflict(id - BUTTON_SELECT_CRAFT_CONFLICT_BASE);
        }
        if (crafting && (id == BUTTON_CYCLE_CRAFT_CONFLICT_PREV || id == BUTTON_CYCLE_CRAFT_CONFLICT_NEXT)
                && player instanceof ServerPlayer) {
            return cycleCraftConflict(id == BUTTON_CYCLE_CRAFT_CONFLICT_NEXT ? 1 : -1);
        }
        return false;
    }

    private List<ItemKey> craftGridSignature() {
        List<ItemKey> sig = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            ItemStack s = craftSlots.getItem(i);
            sig.add(s.isEmpty() ? null : ItemKey.of(s));
        }
        return sig;
    }

    private boolean selectCraftConflict(int idx) {
        List<ItemStack> opts = com.golemlogix.system.RecipeConflicts.craftingOptions(player.level(), craftSlots.asCraftInput());
        if (idx < 0 || idx >= opts.size()) {
            return false;
        }
        ItemStack chosen = opts.get(idx).copy();
        preferredCraftOutput = chosen;
        if (!craftSlots.isEmpty()) {
            rememberedCraftOutputs.put(craftGridSignature(), chosen.copy());
        }
        updateCraftResult();
        return true;
    }

    private boolean cycleCraftConflict(int delta) {
        List<ItemStack> opts = com.golemlogix.system.RecipeConflicts.craftingOptions(player.level(), craftSlots.asCraftInput());
        if (opts.size() <= 1) {
            return false;
        }
        int cur = com.golemlogix.system.RecipeConflicts.indexOfChoice(opts, resultSlots.getItem(0));
        int next = Math.floorMod((cur < 0 ? 0 : cur) + delta, opts.size());
        return selectCraftConflict(next);
    }

    private void refillGrid(ItemStack[] before) {
        if (netLevel == null || player.level().isClientSide()) {
            return;
        }
        GolemNetwork net = network();
        if (accessError(net) != null || !net.hasPermission(player, SecurityPermission.EXTRACT)) {
            return;
        }
        for (int i = 0; i < 9; i++) {
            if (!before[i].isEmpty() && craftSlots.getItem(i).isEmpty()) {
                ItemStack got = net.extractItem(before[i], 1, false);
                if (!got.isEmpty()) {
                    craftSlots.setItem(i, got);
                }
            }
        }
        sync.markDirty();
    }

    private class NetworkResultSlot extends ResultSlot {
        NetworkResultSlot(Player player, CraftingContainer craftSlots, Container container, int slot, int x, int y) {
            super(player, craftSlots, container, slot, x, y);
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            ItemStack[] before = new ItemStack[9];
            for (int i = 0; i < 9; i++) {
                before[i] = craftSlots.getItem(i).copy();
            }
            ItemStack craftedOutput = !stack.isEmpty() ? stack.copy() : lastCraftResult;
            ItemStack craftedSample = !craftedOutput.isEmpty() ? craftedOutput.copyWithCount(1) : ItemStack.EMPTY;
            withUpdatingGrid(() -> {
                checkTakeAchievements(stack);
                consumeCraftInputs(player, craftedOutput);
                refillGrid(before);
            });
            if (!player.level().isClientSide() && !craftedSample.isEmpty()) {
                recordCraft(before, craftedSample);
            }
            updateCraftResult();
        }
    }

    private void consumeCraftInputs(Player player, ItemStack craftedOutput) {
        CraftingInput.Positioned positioned = craftSlots.asPositionedCraftInput();
        CraftingInput input = positioned.input();
        if (input.isEmpty()) {
            return;
        }
        Level level = player.level();
        net.minecraft.core.NonNullList<ItemStack> remaining;
        if (!level.isClientSide()) {
            RecipeHolder<CraftingRecipe> used = activeCraftRecipe;
            if (used == null || !used.value().matches(input, level)) {
                ItemStack preferred = preferredCraftOutput != null ? preferredCraftOutput
                        : rememberedCraftOutputs.get(craftGridSignature());
                used = com.golemlogix.system.RecipeConflicts.resolveCraftingLive(level, input, preferred)
                        .map(com.golemlogix.system.RecipeConflicts.Match::holder)
                        .orElse(null);
            }
            if (used == null) {
                return;
            }
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(player);
            try {
                remaining = used.value().getRemainingItems(input);
            } finally {
                net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(null);
            }
        } else {
            RecipeHolder<CraftingRecipe> clientUsed = com.golemlogix.system.RecipeConflicts
                    .resolveCrafting(level, input, craftedOutput)
                    .map(com.golemlogix.system.RecipeConflicts.Match::holder)
                    .orElse(null);
            remaining = clientUsed != null
                    ? clientUsed.value().getRemainingItems(input)
                    : CraftingRecipe.defaultCraftingReminder(input);
        }
        int left = positioned.left();
        int top = positioned.top();
        for (int y = 0; y < input.height(); y++) {
            for (int x = 0; x < input.width(); x++) {
                int slotIdx = x + left + (y + top) * craftSlots.getWidth();
                ItemStack gridStack = craftSlots.getItem(slotIdx);
                int remIdx = x + y * input.width();
                ItemStack remStack = remIdx < remaining.size() ? remaining.get(remIdx).copy() : ItemStack.EMPTY;
                if (!gridStack.isEmpty()) {
                    craftSlots.removeItem(slotIdx, 1);
                    gridStack = craftSlots.getItem(slotIdx);
                }
                if (!remStack.isEmpty()) {
                    if (gridStack.isEmpty()) {
                        craftSlots.setItem(slotIdx, remStack);
                    } else if (ItemStack.isSameItemSameComponents(gridStack, remStack)) {
                        remStack.grow(gridStack.getCount());
                        craftSlots.setItem(slotIdx, remStack);
                    } else if (!player.getInventory().add(remStack)) {
                        player.drop(remStack, false);
                    }
                }
            }
        }
    }

    private boolean refreshPreviewAfterReload() {
        if (previewRecipes == null || previewRecipes.refersTo(Recipes.map(player.level()))) {
            return false;
        }
        updateCraftResult();
        return true;
    }

    private boolean verifyLiveCraftResult() {
        // A click can arrive before the next broadcast. Never spend inputs on a replacement the player hasn't seen.
        if (refreshPreviewAfterReload()) {
            return false;
        }
        Level level = player.level();
        ItemStack current = resultSlots.getItem(0);
        if (current.isEmpty() || activeCraftRecipe == null) {
            if (!current.isEmpty()) {
                updateCraftResult();
            }
            return false;
        }
        CraftingInput input = craftSlots.asCraftInput();
        if (input.isEmpty() || !activeCraftRecipe.value().matches(input, level)) {
            updateCraftResult();
            return false;
        }
        ItemStack fresh;
        try {
            fresh = activeCraftRecipe.value().assemble(input);
        } catch (RuntimeException ex) {
            updateCraftResult();
            return false;
        }
        if (fresh == null || !fresh.isItemEnabled(level.enabledFeatures())
                || !com.golemlogix.system.RecipeConflicts.sameChoice(fresh, current)) {
            updateCraftResult();
            return false;
        }
        return true;
    }

    private void recordCraft(ItemStack[] grid, ItemStack result) {
        if (result.isEmpty() || netLevel == null || netLevel.isClientSide() || devicePos == null || !netLevel.isLoaded(devicePos)) {
            return;
        }
        if (netLevel.getBlockState(devicePos).getBlock() instanceof com.golemlogix.blocks.CraftingTerminalBlock
                && netLevel.getBlockEntity(devicePos) instanceof com.golemlogix.blockentity.TerminalBlockEntity be) {
            be.recordCraft(grid, result);
        }
    }

    private void recordCraftPreview(ItemStack result) {
        if (result.isEmpty() || netLevel == null || netLevel.isClientSide() || devicePos == null || !netLevel.isLoaded(devicePos)) {
            return;
        }
        if (netLevel.getBlockState(devicePos).getBlock() instanceof com.golemlogix.blocks.CraftingTerminalBlock
                && netLevel.getBlockEntity(devicePos) instanceof com.golemlogix.blockentity.TerminalBlockEntity be) {
            be.recordCraftPreview(craftSlots, result);
        }
    }

    @Override
    public void slotsChanged(Container container) {
        // as with the vanilla crafting table: super is not called, otherwise every grid change forces a broadcast
        if (!crafting || container != craftSlots || updatingGrid) {
            return;
        }
        updateCraftResult();
    }

    public List<ItemStack> craftConflictOptions() {
        return crafting ? com.golemlogix.system.RecipeConflicts.craftingOptions(player.level(), craftSlots.asCraftInput()) : List.of();
    }

    private void updateCraftResult() {
        Level level = player.level();
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return;
        }
        CraftingInput input = craftSlots.asCraftInput();
        if (input.isEmpty()) {
            previewRecipes = null;
        } else {
            RecipeMap recipes = Recipes.map(level);
            if (previewRecipes == null || !previewRecipes.refersTo(recipes)) {
                previewRecipes = new WeakReference<>(recipes);
            }
        }
        resultSlots.setRecipeUsed(null);
        ItemStack result = ItemStack.EMPTY;
        RecipeHolder<CraftingRecipe> selectedHolder = null;
        List<ItemKey> sig = input.isEmpty() ? null : craftGridSignature();
        ItemStack preferred = preferredCraftOutput != null ? preferredCraftOutput
                : (sig != null ? rememberedCraftOutputs.get(sig) : null);
        var match = com.golemlogix.system.RecipeConflicts.resolveCraftingLive(level, input, preferred);
        if (match.isPresent()) {
            ItemStack matchedOut = match.get().output();
            if (preferredCraftOutput != null
                    && !ItemStack.isSameItemSameComponents(matchedOut, preferredCraftOutput)) {
                preferredCraftOutput = null;
                ItemStack remembered = sig != null ? rememberedCraftOutputs.get(sig) : null;
                if (remembered != null) {
                    match = com.golemlogix.system.RecipeConflicts.resolveCraftingLive(level, input, remembered);
                }
            }
            RecipeHolder<CraftingRecipe> holder = match.get().holder();
            if (resultSlots.setRecipeUsed(sp, holder)) {
                selectedHolder = holder;
                result = match.get().output().copy();
            }
        } else {
            preferredCraftOutput = null;
        }
        activeCraftRecipe = selectedHolder;
        if (!result.isEmpty()) {
            lastCraftResult = result.copyWithCount(1);
            recordCraftPreview(result);
        } else {
            lastCraftResult = ItemStack.EMPTY;
        }
        resultSlots.setItem(0, result);
        setRemoteSlot(0, result);
        sp.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), 0, result));
    }

    // ------------------------------------------------------------------ craft requests

    /**
     * An order from the order window: a preview sends the plan to the window's planner (CraftPlanPayload);
     * a start sends the outcome there too (the window closes if the order started, otherwise it shows the reason).
     */
    public void handleCraftRequest(ServerPlayer sp, CraftRequestPayload p) {
        if (netLevel == null || p.key().isEmpty()) {
            return;
        }
        GolemNetwork net = network();
        if (!checkAccess(sp, net)) {
            TerminalOrders.sendPlan(sp, containerId, p.request(), CraftPlanPayload.Status.OFFLINE, null);
            return;
        }
        if (TerminalOrders.handleCraftRequest(sp, containerId, net, p)) {
            sync.markDirty();
        }
    }

    /** Planner rows: per item, how much to take from the network, how much to craft, how much is missing. */
    public static List<CraftPlanPayload.Entry> planEntries(CraftingPlan plan) {
        return TerminalOrders.planEntries(plan);
    }

    public void clientReceivePlan(CraftPlanPayload p) {
        clientPlan = p;
    }

    /**
     * Precraft (Ctrl + "+" in JEI): one job for all missing ingredients that have patterns.
     * What cannot be crafted is listed in chat.
     */
    public void handlePrecraft(ServerPlayer sp, List<ItemStack> items, List<Integer> counts) {
        if (netLevel == null) {
            return;
        }
        GolemNetwork net = network();
        if (!checkAccess(sp, net)) {
            return;
        }
        if (TerminalOrders.handlePrecraft(sp, net, items, counts)) {
            sync.markDirty();
        }
    }

    // ------------------------------------------------------------------ wireless: Chronometer charge

    /** Resolves the live Chronometer in the exact slot this wireless terminal was opened from, without cross-slot fallback. */
    @Nullable
    private ItemStack resolveSlotChronometer(Player p) {
        if (lockedSlot == Chronometers.CURIO) {
            ItemStack worn = Chronometers.worn(p);
            return Chronometers.is(worn) ? worn : null;
        }
        if (lockedSlot == Inventory.SLOT_OFFHAND) {
            ItemStack off = p.getOffhandItem();
            return Chronometers.is(off) ? off : null;
        }
        if (lockedSlot >= 0 && lockedSlot < Inventory.INVENTORY_SIZE) {
            ItemStack stack = p.getInventory().getItem(lockedSlot);
            return Chronometers.is(stack) ? stack : null;
        }
        return null;
    }

    /** The exact Chronometer instance this terminal was opened through, or null if removed or replaced. */
    @Nullable
    private ItemStack chronometer() {
        return chronometer(this.player);
    }

    @Nullable
    private ItemStack chronometer(Player p) {
        if (!wireless || p == null) {
            return null;
        }
        ItemStack live = resolveSlotChronometer(p);
        if (live == null || live.isEmpty()) {
            return null;
        }
        if (netLevel != null && (boundChronometer == null || live != boundChronometer)) {
            return null;
        }
        return live;
    }

    /** Once a second while the window is open: the Chronometer spends Source (unless the network's Resonator powers it). */
    private void drainCharge(ServerPlayer sp, GolemNetwork net) {
        ItemStack chrono = chronometer();
        if (chrono == null || !SourceHelper.sourceRequired()) {
            return;
        }
        boolean resonator = net.hasResonator();
        PortableChronometerItem.setResonator(chrono, resonator);
        if (resonator) {
            PortableChronometerItem.setCharge(chrono, PortableChronometerItem.MAX_CHARGE);
            return;
        }
        int charge = PortableChronometerItem.getCharge(chrono) - PortableChronometerItem.DRAIN_PER_SECOND;
        PortableChronometerItem.setCharge(chrono, Math.max(0, charge));
        if (charge <= 0) {
            sp.sendOverlayMessage(Component.translatable("message.golem_logix.chronometer.empty").withStyle(ChatFormatting.RED));
            sp.closeContainer();
        }
    }

    // ------------------------------------------------------------------ sync

    @Override
    public void broadcastChanges() {
        refreshPreviewAfterReload();
        super.broadcastChanges();
        if (!(player instanceof ServerPlayer sp) || netLevel == null) {
            return;
        }
        long tick = player.level().getGameTime();
        if (!sync.isDue(tick)) {
            return;
        }
        sync.clearForce();
        GolemNetwork net = network();
        String err = accessError(net);

        if (wireless && tick % 20 == 0 && tick != lastDrainTick && err == null) {
            lastDrainTick = tick;
            drainCharge(sp, net);
        }
        ItemStack chrono = wireless && SourceHelper.sourceRequired() ? chronometer() : null;
        sync.sync(sp, containerId, net, err, wireless, chrono);
    }

    // ------------------------------------------------------------------ client

    public void clientReceiveList(TerminalListPayload p) {
        List<TerminalListPayload.Entry> incoming = p.entries();
        boolean countOnly = !p.reset() && !incoming.isEmpty() && incoming.size() <= MAX_INPLACE_DELTA;
        lastDeltaKeys.clear();
        lastDeltaEntries.clear();
        if (p.reset()) {
            clientEntryList.clear();
            clientEntryKeyList.clear();
            int need = incoming.size() >= TerminalListPayload.CHUNK
                    ? TerminalListPayload.CHUNK * 4 : incoming.size();
            if (need > clientIndexCap) {
                clientIndex = newClientIndex(need);
                clientIndexCap = need;
            } else {
                clientIndex.clear();
            }
        }
        if (!incoming.isEmpty()) {
            clientEntryList.ensureCapacity(clientEntryList.size() + incoming.size());
            clientEntryKeyList.ensureCapacity(clientEntryKeyList.size() + incoming.size());
        }
        for (TerminalListPayload.Entry e : incoming) {
            EntryKey k = new EntryKey(e.key());
            if (e.count() <= 0 && !e.craftable()) {
                countOnly = false;
                int at = clientIndex.removeInt(k);
                if (at >= 0) {
                    // the last entry takes the place of the one that is gone (the screen sorts its own copy)
                    int lastIdx = clientEntryList.size() - 1;
                    TerminalListPayload.Entry last = clientEntryList.remove(lastIdx);
                    EntryKey lastKey = clientEntryKeyList.remove(lastIdx);
                    if (at < lastIdx) {
                        clientEntryList.set(at, last);
                        clientEntryKeyList.set(at, lastKey);
                        clientIndex.put(lastKey, at);
                    }
                }
            } else {
                int prev = clientIndex.putIfAbsent(k, clientEntryList.size());
                if (prev < 0) {
                    countOnly = false;
                    clientEntryList.add(e);
                    clientEntryKeyList.add(k);
                } else {
                    TerminalListPayload.Entry old = clientEntryList.get(prev);
                    if (countOnly) {
                        if (old.craftable() != e.craftable() || com.golemlogix.items.FluidGhostItem.is(e.key())) {
                            countOnly = false;
                        } else {
                            lastDeltaKeys.add(clientEntryKeyList.get(prev));
                            lastDeltaEntries.add(e);
                        }
                    }
                    clientEntryList.set(prev, e);
                }
            }
        }
        lastUpdateCountOnly = countOnly && !lastDeltaKeys.isEmpty();
        clientVersion++;
    }

    /** Client: O(1) lookup of an item's current entry in {@link #clientEntries}, or null if absent. */
    @Nullable
    public TerminalListPayload.Entry clientEntryOf(ItemStack stack) {
        int at = clientIndex.getInt(new EntryKey(stack));
        return at >= 0 ? clientEntryList.get(at) : null;
    }

    public void clientReceiveInfo(TerminalInfoPayload p) {
        TerminalInfoPayload prev = clientInfo;
        clientInfo = p;
        if (fluidsDiffer(prev, p)) {
            lastUpdateCountOnly = false;
            clientVersion++;
        }
    }

    private static boolean fluidsDiffer(@Nullable TerminalInfoPayload a, TerminalInfoPayload b) {
        if (a == null) {
            return !b.fluids().isEmpty();
        }
        var fa = a.fluids();
        var fb = b.fluids();
        if (fa == fb) {
            return false;
        }
        if (fa.size() != fb.size()) {
            return true;
        }
        for (int i = 0, n = fa.size(); i < n; i++) {
            if (!net.neoforged.neoforge.fluids.FluidStack.matches(fa.get(i), fb.get(i))) {
                return true;
            }
        }
        return false;
    }

    public int craftGridStart() {
        return 1;
    }

    // ------------------------------------------------------------------ slots

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || slot instanceof LockedSlot) {
            return ItemStack.EMPTY;
        }
        if (crafting && index == 0) {
            return quickMoveCraftResult(player, slot);
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (wireless && index == aspiratorMenuSlot) {
            if (!player.level().isClientSide() && chronometer(player) == null) {
                return ItemStack.EMPTY;
            }
            if (!this.moveItemStackTo(stack, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
            return finishQuickMove(slot, stack, copy, player);
        }
        if (wireless && aspiratorMenuSlot >= 0 && index >= playerStart && index < playerEnd
                && stack.getItem() instanceof AetherialAspiratorItem
                && !this.slots.get(aspiratorMenuSlot).hasItem()
                && (player.level().isClientSide() || chronometer(player) != null)) {
            if (this.moveItemStackTo(stack, aspiratorMenuSlot, aspiratorMenuSlot + 1, false)) {
                return finishQuickMove(slot, stack, copy, player);
            }
        }
        if (crafting && index >= 1 && index < 10) {
            if (!quickMoveFromGrid(player, slot, stack)) {
                return ItemStack.EMPTY;
            }
            return finishQuickMove(slot, stack, copy, player);
        }
        if (!quickMoveFromPlayer(player, stack)) {
            return ItemStack.EMPTY;
        }
        return finishQuickMove(slot, stack, copy, player);
    }

    /** Shift-click on the crafting result crafts at most one full stack so network refill cannot stall a tick. */
    private ItemStack quickMoveCraftResult(Player player, Slot slot) {
        ItemStack first = slot.getItem().copy();
        int limit = first.getMaxStackSize();
        int crafted = 0;
        while (slot.hasItem()) {
            if (!player.level().isClientSide() && !verifyLiveCraftResult()) {
                break;
            }
            ItemStack stack = slot.getItem();
            if (crafted > 0 && (!ItemStack.isSameItemSameComponents(stack, first) || crafted + stack.getCount() > limit)) {
                break;
            }
            ItemStack copy = stack.copy();
            stack.getItem().onCraftedBy(stack, player);
            if (!this.moveItemStackTo(stack, playerStart, playerEnd, true)) {
                break;
            }
            int moved = copy.getCount() - stack.getCount();
            if (moved <= 0) {
                break;
            }
            crafted += moved;
            slot.onQuickCraft(stack, copy);
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            slot.onTake(player, stack);
            if (!stack.isEmpty()) {
                player.drop(stack, false);
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    private boolean quickMoveFromGrid(Player player, Slot slot, ItemStack stack) {
        // from the grid into the network (on the server), otherwise into the inventory
        if (player.level().isClientSide()) {
            return false;
        }
        if (netLevel != null) {
            GolemNetwork net = network();
            if (accessError(net) == null && net.hasPermission(player, SecurityPermission.INSERT)) {
                ItemStack rest = net.insertItem(stack.copy(), false);
                stack.setCount(rest.getCount());
                sync.markDirty();
            }
        }
        if (!stack.isEmpty() && !this.moveItemStackTo(stack, playerStart, playerEnd, false)) {
            slot.setChanged();
            return false;
        }
        return true;
    }

    private boolean quickMoveFromPlayer(Player player, ItemStack stack) {
        if (player.level().isClientSide() || netLevel == null) {
            return false;
        }
        GolemNetwork net = network();
        String err = accessError(net);
        if (err != null) {
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable(err));
            }
            return false;
        }
        if (!net.hasPermission(player, SecurityPermission.INSERT)) {
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("message.golem_logix.security_denied"));
            }
            return false;
        }
        ItemStack sample = stack.copyWithCount(1);
        ItemStack rest = net.insertItem(stack.copy(), false);
        if (rest.getCount() == stack.getCount()) {
            return false;
        }
        stack.setCount(rest.getCount());
        recordDeviceInteraction(sample);
        sync.markDirty();
        return true;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != resultSlots && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        if (netLevel == null) {
            return true;
        }
        if (anchor == null || !netLevel.isLoaded(anchor)) {
            return false;
        }
        if (wireless ? !stillValidWireless(player) : !stillValidWired(player)) {
            return false;
        }
        GolemNetwork net = GolemNetwork.get(netLevel, anchor);
        return !net.hasSecurityTerminal()
                || net.hasPermission(player, SecurityPermission.INSERT)
                || net.hasPermission(player, SecurityPermission.EXTRACT)
                || net.hasPermission(player, SecurityPermission.CRAFT);
    }

    private boolean stillValidWireless(Player player) {
        return chronometer(player) != null && PortableChronometerItem.inRange(wirelessTier, player, netLevel, anchor);
    }

    private boolean stillValidWired(Player player) {
        return player.level() == netLevel && devicePos != null && expectedBlock != null
                && netLevel.isLoaded(devicePos) && netLevel.getBlockState(devicePos).is(expectedBlock)
                && player.distanceToSqr(devicePos.getX() + 0.5, devicePos.getY() + 0.5, devicePos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (crafting && !player.level().isClientSide() && player instanceof ServerPlayer sp) {
            GolemNetwork net = netLevel != null ? network() : null;
            boolean netOk = net != null && accessError(net) == null && net.hasPermission(sp, SecurityPermission.INSERT);
            drainGrid(sp, net, netOk, false);
        }
    }

    /** For the client: the type key for an action. */
    public static ItemStack keyOf(ItemStack stack) {
        return stack.copyWithCount(1);
    }
}
