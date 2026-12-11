package com.golemlogix.menu;

import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.crafting.CraftingCpu;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModMenus;
import com.golemlogix.network.MonitorPayload;
import com.golemlogix.security.SecurityPermission;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Recipe Monitor console: a list of all Cryo-Calculators of the network with orders, progress, steps and waits. There are no slots:
 * the server sends a snapshot every half second, the "Cancel" button goes as a menu button press (100 + calculator number).
 */
public class RecipeMonitorMenu extends GolemMenu {
    public static final int BUTTON_CANCEL_BASE = 100;
    private static final int MAX_STEPS = 27;

    private record SentEntry(CraftingCpu cpu, long jobId) {
    }

    private record CpuKey(@Nullable ResourceKey<Level> dim, BlockPos pos, int core) {
        static CpuKey of(CraftingCpu cpu) {
            Level lvl = cpu.cpuLevel();
            return new CpuKey(lvl != null ? lvl.dimension() : null, cpu.cpuPos().immutable(), cpu.core());
        }
    }

    @Nullable
    private final Level level;
    @Nullable
    private final BlockPos pos;
    private final ContainerLevelAccess access;
    private final Player player;
    /** Processors and job IDs in the order of the monitor rows: row i cancels only if the same jobId is still active. */
    private List<SentEntry> sentOrder = List.of();
    private List<SentEntry> lastSentOrder = List.of();
    private final Map<CpuKey, Long> lastBroadcastJobs = new HashMap<>();
    private final Map<CpuKey, Long> jobSwitchedBroadcastTick = new HashMap<>();
    private boolean hadPriorBroadcast = false;
    private MonitorPayload lastSent;

    /** Client: the last snapshot. */
    @Nullable
    public MonitorPayload clientData;
    public int clientVersion = 0;

    public static RecipeMonitorMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new RecipeMonitorMenu(id, inv, null, null, ContainerLevelAccess.NULL);
    }

    public RecipeMonitorMenu(int id, Inventory inv, @Nullable Level level, @Nullable BlockPos pos, ContainerLevelAccess access) {
        super(ModMenus.RECIPE_MONITOR.get(), id);
        this.level = level;
        this.pos = pos;
        this.access = access;
        this.player = inv.player;
    }

    public void clientReceive(MonitorPayload p) {
        clientData = p;
        clientVersion++;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < BUTTON_CANCEL_BASE || level == null || pos == null) {
            return false;
        }
        int index = id - BUTTON_CANCEL_BASE;
        if (index >= sentOrder.size()) {
            return false;
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        if (net.accessError(pos) != null) {
            return false;
        }
        if (!net.hasPermission(player, SecurityPermission.CRAFT)
                && !net.hasPermission(player, SecurityPermission.BUILD)) {
            return false;
        }
        SentEntry target = sentOrder.get(index);
        for (CraftingCpu cpu : net.cpus()) {
            if (cpu == target.cpu() && !cpu.isRemoved()) {
                CraftingJob current = cpu.getJob();
                long switchedTick = jobSwitchedBroadcastTick.getOrDefault(CpuKey.of(cpu), Long.MIN_VALUE);
                if (target.jobId() == 0L || current == null || current.jobId() != target.jobId()
                        || level.getGameTime() == switchedTick) {
                    lastSent = null;
                    return false;
                }
                cpu.cancelJob();
                lastSent = null;
                return true;
            }
        }
        lastSent = null;
        return false;
    }

    /** Cancels a specific crafting job identified by its unique {@code jobId} (used by {@link com.golemlogix.network.CancelCraftingJobPayload}). */
    public boolean cancelJobById(Player player, int rowIndex, long jobId) {
        if (level == null || pos == null || rowIndex < 0 || jobId == 0L || !stillValid(player)) {
            return false;
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        if (net.accessError(pos) != null) {
            return false;
        }
        if (!net.hasPermission(player, SecurityPermission.CRAFT)
                && !net.hasPermission(player, SecurityPermission.BUILD)) {
            return false;
        }
        if (rowIndex < sentOrder.size()) {
            CraftingCpu target = sentOrder.get(rowIndex).cpu();
            for (CraftingCpu cpu : net.cpus()) {
                if (cpu == target && !cpu.isRemoved()) {
                    CraftingJob current = cpu.getJob();
                    if (current != null && current.jobId() == jobId) {
                        cpu.cancelJob();
                        lastSent = null;
                        return true;
                    }
                }
            }
        }
        for (CraftingCpu cpu : net.cpus()) {
            if (!cpu.isRemoved()) {
                CraftingJob current = cpu.getJob();
                if (current != null && current.jobId() == jobId) {
                    cpu.cancelJob();
                    lastSent = null;
                    return true;
                }
            }
        }
        lastSent = null;
        return false;
    }

    /** Builds the current server-side monitor snapshot (also used by GameTests). */
    @Nullable
    public MonitorPayload buildSnapshot() {
        if (level == null || pos == null) {
            return null;
        }
        GolemNetwork net = GolemNetwork.get(level, pos);
        String err = net.accessError(pos);
        List<MonitorPayload.Cpu> list = new ArrayList<>();
        List<SentEntry> order = new ArrayList<>();
        if (err == null) {
            List<CraftingCpu> cpus = new ArrayList<>(net.cpus());
            // busy ones first, then free ones; within that by coordinates (so the order does not jump)
            cpus.sort(Comparator.comparing((CraftingCpu c) -> c.isIdle()).thenComparingLong(c -> c.cpuPos().asLong()).thenComparingInt(CraftingCpu::core));
            for (CraftingCpu cpu : cpus) {
                if (cpu.isRemoved()) {
                    continue;
                }
                CraftingJob job = cpu.getJob();
                order.add(new SentEntry(cpu, job != null ? job.jobId() : 0L));
                list.add(describe(cpu, level, net));
            }
        }
        sentOrder = order;
        return new MonitorPayload(containerId, err == null ? "" : err, list);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (level == null || pos == null || !(player instanceof ServerPlayer sp)
                || (lastSent != null && level.getGameTime() % 10 != 0)) {
            return;
        }
        MonitorPayload p = buildSnapshot();
        if (p != null && (!samePayload(p, lastSent) || !sameOrder(sentOrder, lastSentOrder))) {
            if (hadPriorBroadcast) {
                long now = level.getGameTime();
                for (SentEntry e : sentOrder) {
                    CpuKey key = CpuKey.of(e.cpu());
                    long prevJobId = lastBroadcastJobs.getOrDefault(key, 0L);
                    if (e.jobId() != 0L && prevJobId != e.jobId()) {
                        jobSwitchedBroadcastTick.put(key, now);
                    }
                }
            }
            lastBroadcastJobs.clear();
            for (SentEntry e : sentOrder) {
                lastBroadcastJobs.put(CpuKey.of(e.cpu()), e.jobId());
            }
            hadPriorBroadcast = true;
            lastSent = p;
            lastSentOrder = sentOrder;
            PacketDistributor.sendToPlayer(sp, p);
        }
    }

    private static boolean sameOrder(List<SentEntry> a, List<SentEntry> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            SentEntry ea = a.get(i), eb = b.get(i);
            if (ea.cpu() != eb.cpu() || ea.jobId() != eb.jobId()) {
                return false;
            }
        }
        return true;
    }

    /** Compares snapshots by ItemStack contents (ItemStack uses reference equality). */
    private static boolean samePayload(MonitorPayload a, @Nullable MonitorPayload b) {
        if (b == null || a.containerId() != b.containerId() || !a.error().equals(b.error())
                || a.cpus().size() != b.cpus().size()) {
            return false;
        }
        for (int i = 0; i < a.cpus().size(); i++) {
            if (!sameCpu(a.cpus().get(i), b.cpus().get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameCpu(MonitorPayload.Cpu a, MonitorPayload.Cpu b) {
        return a.pos().equals(b.pos()) && a.core() == b.core() && a.state() == b.state()
                && a.coprocessors() == b.coprocessors() && a.done() == b.done() && a.total() == b.total()
                && a.cpuInDim() == b.cpuInDim() && a.jobId() == b.jobId()
                && Objects.equals(a.focusPos(), b.focusPos())
                && Objects.equals(a.focusLabel(), b.focusLabel())
                && ItemStack.matches(a.current(), b.current())
                && sameSteps(a.targets(), b.targets())
                && sameSteps(a.steps(), b.steps())
                && sameSteps(a.waiting(), b.waiting());
    }

    private static boolean sameSteps(List<MonitorPayload.Step> a, List<MonitorPayload.Step> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            MonitorPayload.Step sa = a.get(i), sb = b.get(i);
            if (sa.left() != sb.left() || !ItemStack.matches(sa.item(), sb.item())
                    || !Objects.equals(sa.providerPos(), sb.providerPos())
                    || !Objects.equals(sa.providerLabel(), sb.providerLabel())) {
                return false;
            }
        }
        return true;
    }

    private static Component providerLabel(Level level, BlockPos providerPos) {
        if (level.isLoaded(providerPos) && level.getBlockEntity(providerPos) instanceof PatternProviderBlockEntity be) {
            Component custom = be.getCustomName();
            if (custom != null && !custom.getString().isEmpty()) {
                return custom;
            }
            ItemStack machine = ConcentratorMenu.machineOf(level, be);
            if (!machine.isEmpty()) {
                return machine.getHoverName();
            }
            return be.getDisplayName();
        }
        return Component.translatable("block.golem_logix.pattern_provider");
    }

    @Nullable
    private static BlockPos providerInDim(@Nullable GlobalPos gp, Level monitorLevel) {
        return gp != null && gp.dimension().equals(monitorLevel.dimension()) ? gp.pos().immutable() : null;
    }

    private static MonitorPayload.Cpu describe(CraftingCpu cpu, Level monitorLevel, GolemNetwork net) {
        Level cpuLevel = cpu.cpuLevel();
        boolean cpuInDim = cpuLevel == null || cpuLevel.dimension().equals(monitorLevel.dimension());
        CraftingJob job = cpu.getJob();
        if (job == null) {
            return new MonitorPayload.Cpu(cpu.cpuPos(), cpu.core(), -1, cpu.getCoprocessors(), 0, 0, ItemStack.EMPTY,
                    List.of(), List.of(), List.of(), null, Component.empty(), cpuInDim, 0L);
        }
        List<MonitorPayload.Step> targets = new ArrayList<>();
        for (Map.Entry<ItemKey, Long> e : job.targets().entrySet()) {
            targets.add(new MonitorPayload.Step(e.getKey().stack(), e.getValue()));
        }
        List<MonitorPayload.Step> steps = new ArrayList<>();
        BlockPos fallbackStepProvider = null;
        for (CraftingJob.StepState s : job.steps()) {
            if (s.remaining <= 0) {
                continue;
            }
            if (fallbackStepProvider == null && !s.pattern.isInternalCpu()) {
                for (PatternProviderBlockEntity p : net.providersFor(s.pattern)) {
                    Level pl = p.getLevel() != null ? p.getLevel() : monitorLevel;
                    if (pl.dimension().equals(monitorLevel.dimension())) {
                        fallbackStepProvider = p.getBlockPos().immutable();
                        break;
                    }
                }
            }
            if (steps.size() >= MAX_STEPS) {
                continue;
            }
            ItemStack out = s.pattern.primaryOutput();
            if (!out.isEmpty()) {
                steps.add(new MonitorPayload.Step(out.copyWithCount(1), s.remaining * out.getCount()));
            }
        }
        List<CraftingJob.InFlight> flights = job.inFlight();
        List<MonitorPayload.Step> waiting = new ArrayList<>();
        BlockPos firstWaitingProvider = null;
        for (Map.Entry<ItemKey, Long> e : job.awaiting().entrySet()) {
            if (waiting.size() >= 9) {
                break;
            }
            BlockPos provPos = null;
            for (CraftingJob.InFlight f : flights) {
                if (f.left.getOrDefault(e.getKey(), 0L) > 0) {
                    BlockPos inDim = providerInDim(f.provider, monitorLevel);
                    if (inDim != null) {
                        provPos = inDim;
                        break;
                    }
                }
            }
            if (provPos != null && firstWaitingProvider == null) {
                firstWaitingProvider = provPos;
            }
            Component provLabel = provPos != null ? providerLabel(monitorLevel, provPos) : Component.empty();
            waiting.add(new MonitorPayload.Step(e.getKey().stack(), e.getValue(), provPos, provLabel));
        }

        BlockPos focusPos = firstWaitingProvider;
        if (focusPos == null) {
            focusPos = providerInDim(job.blockedProvider(), monitorLevel);
        }
        if (focusPos == null) {
            focusPos = fallbackStepProvider;
        }
        Component focusLabel = focusPos != null ? providerLabel(monitorLevel, focusPos) : Component.empty();

        return new MonitorPayload.Cpu(cpu.cpuPos(), cpu.core(), job.status().ordinal(), cpu.getCoprocessors(), job.doneExecutions(),
                job.totalExecutions(), job.current().stack(), targets, steps, waiting, focusPos, focusLabel, cpuInDim, job.jobId());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.RECIPE_MONITOR.get())
                && access.evaluate((lvl, p) -> {
                    if (lvl.isClientSide() || !lvl.isLoaded(p)) {
                        return true;
                    }
                    GolemNetwork net = GolemNetwork.get(lvl, p);
                    return net.hasPermission(player, SecurityPermission.CRAFT)
                            || net.hasPermission(player, SecurityPermission.BUILD);
                }, true);
    }
}
