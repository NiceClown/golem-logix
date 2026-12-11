package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.menu.RecipeMonitorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> client: the state of all Cryo-Calculators of the network for the Recipe Monitor.
 *
 * @param error access error key (empty = all is well)
 */
public record MonitorPayload(int containerId, String error, List<Cpu> cpus) implements CustomPacketPayload {
    public static final Type<MonitorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "monitor"));

    /** One job step: what comes out, how much is left, and optional Stamping Gateway target for Locate/Ping. */
    public record Step(ItemStack item, long left, @Nullable BlockPos providerPos, Component providerLabel) {
        public Step(ItemStack item, long left) {
            this(item, left, null, Component.empty());
        }
    }

    /**
     * A calculator (or a mainframe core: core 1.., 0 for a standalone calculator). state -1 = idle, otherwise the ordinal of CraftingJob.Status.
     * targets = ordered items (count = ordered), steps = remaining steps, waiting = what is expected from machines.
     * focusPos/focusLabel identify the waiting or blocked Stamping Gateway in the monitor's dimension (when any).
     */
    public record Cpu(BlockPos pos, int core, int state, int coprocessors, long done, long total, ItemStack current,
                      List<Step> targets, List<Step> steps, List<Step> waiting,
                      @Nullable BlockPos focusPos, Component focusLabel, boolean cpuInDim, long jobId) {
        public Cpu(BlockPos pos, int core, int state, int coprocessors, long done, long total, ItemStack current,
                   List<Step> targets, List<Step> steps, List<Step> waiting) {
            this(pos, core, state, coprocessors, done, total, current, targets, steps, waiting, null, Component.empty(), true, 0L);
        }
    }

    public static final int MAX_STEPS = 64, MAX_CPUS = 256;

    private static void writeSteps(RegistryFriendlyByteBuf buf, List<Step> list) {
        int n = Math.min(MAX_STEPS, list.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            Step s = list.get(i);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s.item().copyWithCount(1));
            buf.writeVarLong(s.left());
            boolean hasPos = s.providerPos() != null;
            buf.writeBoolean(hasPos);
            if (hasPos) {
                buf.writeBlockPos(s.providerPos());
                ComponentSerialization.STREAM_CODEC.encode(buf, s.providerLabel());
            }
        }
    }

    private static List<Step> readSteps(RegistryFriendlyByteBuf buf) {
        int n = PayloadCodecs.readCount(buf, MAX_STEPS);
        List<Step> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ItemStack item = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            long left = buf.readVarLong();
            BlockPos pos = null;
            Component label = Component.empty();
            if (buf.readBoolean()) {
                pos = buf.readBlockPos();
                label = ComponentSerialization.STREAM_CODEC.decode(buf);
            }
            out.add(new Step(item, left, pos, label));
        }
        return out;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, MonitorPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId);
                buf.writeUtf(p.error);
                int n = Math.min(MAX_CPUS, p.cpus.size());
                buf.writeVarInt(n);
                for (int i = 0; i < n; i++) {
                    Cpu c = p.cpus.get(i);
                    buf.writeBlockPos(c.pos());
                    buf.writeVarInt(c.core());
                    buf.writeVarInt(c.state());
                    buf.writeVarInt(c.coprocessors());
                    buf.writeVarLong(c.done());
                    buf.writeVarLong(c.total());
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, c.current().copyWithCount(1));
                    writeSteps(buf, c.targets());
                    writeSteps(buf, c.steps());
                    writeSteps(buf, c.waiting());
                    boolean hasFocus = c.focusPos() != null;
                    buf.writeBoolean(hasFocus);
                    if (hasFocus) {
                        buf.writeBlockPos(c.focusPos());
                        ComponentSerialization.STREAM_CODEC.encode(buf, c.focusLabel());
                    }
                    buf.writeBoolean(c.cpuInDim());
                    buf.writeLong(c.jobId());
                }
            },
            buf -> {
                int id = buf.readVarInt();
                String error = buf.readUtf();
                int n = PayloadCodecs.readCount(buf, MAX_CPUS);
                List<Cpu> cpus = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    BlockPos pos = buf.readBlockPos();
                    int core = buf.readVarInt();
                    int state = buf.readVarInt();
                    int cop = buf.readVarInt();
                    long done = buf.readVarLong();
                    long total = buf.readVarLong();
                    ItemStack current = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                    List<Step> targets = readSteps(buf);
                    List<Step> steps = readSteps(buf);
                    List<Step> waiting = readSteps(buf);
                    BlockPos focusPos = null;
                    Component focusLabel = Component.empty();
                    if (buf.readBoolean()) {
                        focusPos = buf.readBlockPos();
                        focusLabel = ComponentSerialization.STREAM_CODEC.decode(buf);
                    }
                    boolean cpuInDim = buf.readBoolean();
                    long jobId = buf.readLong();
                    cpus.add(new Cpu(pos, core, state, cop, done, total, current, targets, steps, waiting, focusPos, focusLabel, cpuInDim, jobId));
                }
                return new MonitorPayload(id, error, cpus);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MonitorPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof RecipeMonitorMenu menu && menu.containerId == payload.containerId) {
                menu.clientReceive(payload);
            }
        });
    }
}
