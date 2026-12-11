package com.golemlogix.menu;

import com.golemlogix.blockentity.CryoCalculatorBlockEntity;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModMenus;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.network.CalculatorStatusPayload;
import com.golemlogix.security.SecurityPermission;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.Ingredients;
import com.golemlogix.system.ItemKey;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeSpec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cryo-Calculator status window: progress of the current job, contents, cancel button, Compressed Co-Processor and Redstone Module slots.
 */
public class CalculatorMenu extends GolemMenu {
    public static final int IMAGE_HEIGHT = 228;
    public static final int IMAGE_WIDTH = 176;

    @Nullable
    private final CryoCalculatorBlockEntity be;
    private final ContainerLevelAccess access;
    private final Player player;
    private final ContainerData data;
    private CalculatorStatusPayload lastSent = null;
    private long lastSyncedJobId = 0L;
    private boolean hadPriorBroadcast = false;
    private long lastBroadcastJobId = 0L;
    private long jobSwitchedBroadcastTick = Long.MIN_VALUE;

    /** Client state. */
    public CalculatorStatusPayload clientStatus = null;

    public static CalculatorMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new CalculatorMenu(id, inv, null, new SimpleContainer(UpgradeSpec.CALCULATOR.slots()), new SimpleContainerData(1),
                ContainerLevelAccess.NULL);
    }

    public CalculatorMenu(int id, Inventory inv, @Nullable CryoCalculatorBlockEntity be, Container upgrades, ContainerData data,
                          ContainerLevelAccess access) {
        super(ModMenus.CALCULATOR.get(), id);
        this.be = be;
        this.access = access;
        this.player = inv.player;
        this.data = data;
        if (be != null && !be.isRemoved() && be.getJob() != null) {
            this.lastSyncedJobId = be.getJob().jobId();
        }
        addUpgradeSlots(upgrades, UpgradeSpec.CALCULATOR, IMAGE_WIDTH + 5, 8);
        addPlayerSlots(inv, 8, IMAGE_HEIGHT - 82);
        addDataSlots(data);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(data.get(0));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && be != null && !be.isRemoved()) {
            if (be.getLevel() != null && !be.getLevel().isClientSide()) {
                GolemNetwork net = GolemNetwork.get(be.getLevel(), be.getBlockPos());
                if (!net.hasPermission(player, SecurityPermission.CRAFT)
                        && !net.hasPermission(player, SecurityPermission.BUILD)) {
                    return false;
                }
            }
            CraftingJob current = be.getJob();
            if (current == null || lastSyncedJobId == 0L || current.jobId() != lastSyncedJobId
                    || (be.getLevel() != null && be.getLevel().getGameTime() == jobSwitchedBroadcastTick)) {
                lastSent = null;
                return false;
            }
            be.cancelJob();
            lastSent = null;
            return true;
        }
        if (id == BUTTON_REDSTONE) {
            data.set(0, redstoneMode().next(true).ordinal());
            return true;
        }
        return false;
    }

    /** Cancels this calculator's job only if its unique {@code jobId} still matches (used by {@link com.golemlogix.network.CancelCraftingJobPayload}). */
    public boolean cancelJobById(Player player, long jobId) {
        if (be == null || be.isRemoved() || jobId == 0L || !stillValid(player)) {
            return false;
        }
        if (be.getLevel() != null && !be.getLevel().isClientSide()) {
            GolemNetwork net = GolemNetwork.get(be.getLevel(), be.getBlockPos());
            if (!net.hasPermission(player, SecurityPermission.CRAFT)
                    && !net.hasPermission(player, SecurityPermission.BUILD)) {
                return false;
            }
        }
        CraftingJob current = be.getJob();
        if (current == null || current.jobId() != jobId) {
            lastSent = null;
            return false;
        }
        be.cancelJob();
        lastSent = null;
        return true;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (be == null || be.isRemoved() || be.getLevel() == null || !(player instanceof ServerPlayer sp)) {
            return;
        }
        if (lastSent != null && sp.level().getGameTime() % 5 != 0) {
            return;
        }
        GolemNetwork net = GolemNetwork.get(be.getLevel(), be.getBlockPos());
        CraftingJob current = be.getJob();
        long currentJobId = current != null ? current.jobId() : 0L;
        CalculatorStatusPayload p = buildStatus(net.isOnline());
        if (currentJobId != lastSyncedJobId || !sameStatus(p, lastSent)) {
            if (hadPriorBroadcast && currentJobId != 0L && currentJobId != lastBroadcastJobId) {
                jobSwitchedBroadcastTick = sp.level().getGameTime();
            }
            hadPriorBroadcast = true;
            lastBroadcastJobId = currentJobId;
            lastSent = p;
            lastSyncedJobId = currentJobId;
            PacketDistributor.sendToPlayer(sp, p);
        }
    }

    private CalculatorStatusPayload buildStatus(boolean online) {
        CraftingJob job = be.getJob();
        CraftingJob helped = job == null ? be.helpedJob() : null;
        if (helped != null) {
            // no order of its own: it shows the one it is lending its steps to
            return new CalculatorStatusPayload(containerId, helped.status().ordinal(), helped.doneExecutions(), helped.totalExecutions(),
                    be.getCoprocessors(), be.getWorkers(), helped.awaitingTotal(), online,
                    helped.target().toStack(1), helped.amount(), List.of(), true, 0L);
        }
        if (job == null) {
            return new CalculatorStatusPayload(containerId, -1, 0, 0, be.getCoprocessors(), be.getWorkers(), 0, online,
                    ItemStack.EMPTY, 0, List.of(), false, 0L);
        }
        List<ItemStack> contents = new ArrayList<>();
        for (Map.Entry<ItemKey, Long> e : job.inventory().entrySet()) {
            if (contents.size() >= 8) {
                break;
            }
            int n = (int) Math.min(e.getValue(), Integer.MAX_VALUE);
            // a fluid shows as its ghost with the mB of the job
            contents.add(Ingredients.isFluid(e.getKey())
                    ? FluidGhostItem.withAmount(e.getKey().stack(), n) : e.getKey().toStack(n));
        }
        return new CalculatorStatusPayload(containerId, job.status().ordinal(), job.doneExecutions(), job.totalExecutions(),
                be.getCoprocessors(), be.getWorkers(), job.awaitingTotal(), online,
                job.target().toStack(1), job.amount(), contents, false, job.jobId());
    }

    /** Compares payloads by ItemStack contents (ItemStack does not override Object.equals). */
    private static boolean sameStatus(CalculatorStatusPayload a, @Nullable CalculatorStatusPayload b) {
        if (b == null || a.containerId() != b.containerId() || a.state() != b.state()
                || a.done() != b.done() || a.total() != b.total()
                || a.coprocessors() != b.coprocessors() || a.workers() != b.workers()
                || a.awaiting() != b.awaiting() || a.online() != b.online()
                || a.amount() != b.amount() || a.helping() != b.helping() || a.jobId() != b.jobId()
                || !ItemStack.matches(a.target(), b.target())
                || a.contents().size() != b.contents().size()) {
            return false;
        }
        for (int i = 0; i < a.contents().size(); i++) {
            if (!ItemStack.matches(a.contents().get(i), b.contents().get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValidNetwork(access, player, ModBlocks.CRYO_CALCULATOR.get());
    }
}
