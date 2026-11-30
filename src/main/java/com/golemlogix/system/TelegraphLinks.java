package com.golemlogix.system;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.items.TelegraphLinkCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Links between Cryo-Source Telegraphs (server). A telegraph with a written Aetherial Linkage card in its Memory slot is a
 * receiver: it links to the telegraph the card names (the host), if both are loaded, the host's seal is still the one on the card
 * and the distance is within the better range of the two (no card: localWirelessRange blocks in one dimension, the Aether Resonance
 * Core: the whole dimension, the Void-Glass Prism: any dimension). A host may have any number of receivers. The network walk asks
 * this registry for a telegraph's partners, so a link joins both sides into one network.
 * <p>
 * Live endpoints are indexed in memory by persistent UUID (surviving ship/sub-level relocation), with a coordinate fallback for
 * legacy link cards written before host UUIDs existed. Nothing is saved here; the registry fills again as telegraphs load.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID)
public final class TelegraphLinks {
    private static final Comparator<GlobalPos> ORDER = Comparator.<GlobalPos, String>comparing(g -> g.dimension().identifier().toString())
            .thenComparing(GlobalPos::pos);
    private static final TelegraphLinkIndex<TelegraphBlockEntity, GlobalPos, Level> INDEX =
            new TelegraphLinkIndex<>(ORDER, TelegraphLinks::isLive);

    /** What a telegraph's Memory slot amounts to. */
    public enum Status {
        /** No card in the Memory slot. */
        NO_CARD,
        /** A blank card: nothing written on it. */
        BLANK,
        LINKED,
        /** No telegraph stands where the card points (or its dimension does not exist). */
        HOST_MISSING,
        /** The named telegraph is not loaded right now. */
        HOST_UNLOADED,
        /** The named telegraph was reset since the card was written. */
        OUTDATED,
        /** The card names this very telegraph. */
        SELF,
        OUT_OF_RANGE
    }

    /** A partner of a telegraph in the network walk; toHost = this telegraph is the receiver of the link (each link counted once). */
    public record Partner(GolemNetwork.Node node, boolean toHost) {
    }

    private TelegraphLinks() {
    }

    public static void clear() {
        INDEX.clear();
    }

    /** Evicts all tracked telegraphs belonging to an unloaded level so closed dimensions/sub-levels never leak. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level unloaded && !unloaded.isClientSide()) {
            INDEX.evictLevel(unloaded);
        }
    }

    private static boolean isLive(@Nullable TelegraphBlockEntity be) {
        Level hl = be == null ? null : be.getLevel();
        return hl != null && !hl.isClientSide() && !be.isRemoved() && hl.isLoaded(be.getBlockPos());
    }

    /** The telegraph loaded or its Memory card changed: (re)register it as a live host and (if holding a card) receiver. */
    public static void track(TelegraphBlockEntity t) {
        Level level = t.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        GlobalPos self = GlobalPos.of(level.dimension(), t.getBlockPos());
        TelegraphLinkCardItem.Link link = TelegraphLinkCardItem.link(t.memoryCard());
        UUID targetHostId = link == null ? null : link.hostId().orElse(null);
        GlobalPos legacyTarget = link != null && targetHostId == null ? link.target() : null;
        INDEX.track(t, level, t.id(), self, targetHostId, legacyTarget);
    }

    /** The telegraph unloaded or was removed. */
    public static void untrack(TelegraphBlockEntity t) {
        if (t.getLevel() == null || !t.getLevel().isClientSide()) {
            INDEX.untrack(t);
        }
    }

    /** The loaded receivers that name this telegraph (whatever their status), sorted deterministically. */
    public static List<TelegraphBlockEntity> receiversOf(TelegraphBlockEntity host) {
        Level level = host.getLevel();
        if (level == null || level.isClientSide()) {
            return List.of();
        }
        Set<TelegraphBlockEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<TelegraphBlockEntity> out = new ArrayList<>();
        for (TelegraphBlockEntity rt : INDEX.uuidReceiversOf(host.id())) {
            if (isLive(rt) && seen.add(rt)) {
                out.add(rt);
            }
        }
        MinecraftServer server = level.getServer();
        if (server != null) {
            for (GlobalPos r : INDEX.legacyReceiversOf(GlobalPos.of(level.dimension(), host.getBlockPos()))) {
                ServerLevel rl = server.getLevel(r.dimension());
                if (rl != null && rl.isLoaded(r.pos()) && rl.getBlockEntity(r.pos()) instanceof TelegraphBlockEntity rt
                        && !rt.isRemoved() && seen.add(rt)) {
                    out.add(rt);
                }
            }
        }
        out.sort((a, b) -> TelegraphLinkIndex.compareEndpoints(ORDER,
                GlobalPos.of(a.getLevel().dimension(), a.getBlockPos()), a.id(),
                GlobalPos.of(b.getLevel().dimension(), b.getBlockPos()), b.id()));
        return out;
    }

    /** Live network node of the host named by {@code t}'s Memory card (used to invalidate both sides on link changes). */
    @Nullable
    public static GolemNetwork.Node targetNode(TelegraphBlockEntity t) {
        TelegraphLinkCardItem.Link link = TelegraphLinkCardItem.link(t.memoryCard());
        Level level = t.getLevel();
        if (link == null || level == null || level.isClientSide()) {
            return null;
        }
        if (link.hostId().isPresent()) {
            TelegraphBlockEntity host = INDEX.host(link.hostId().get());
            return isLive(host) ? new GolemNetwork.Node(host.getLevel(), host.getBlockPos()) : null;
        }
        MinecraftServer server = level.getServer();
        ServerLevel hostLevel = server == null ? null : server.getLevel(link.target().dimension());
        return hostLevel == null ? null : new GolemNetwork.Node(hostLevel, link.target().pos());
    }

    /** What the receiver's Memory card amounts to right now. */
    public static Status status(TelegraphBlockEntity receiver) {
        return resolve(receiver).status;
    }

    /** The host the receiver is linked to, or null. */
    @Nullable
    public static TelegraphBlockEntity hostOf(TelegraphBlockEntity receiver) {
        Resolved r = resolve(receiver);
        return r.status == Status.LINKED ? r.host : null;
    }

    private record Resolved(Status status, @Nullable TelegraphBlockEntity host) {
    }

    private static Resolved resolve(TelegraphBlockEntity t) {
        if (t.memoryCard().isEmpty()) {
            return new Resolved(Status.NO_CARD, null);
        }
        TelegraphLinkCardItem.Link link = TelegraphLinkCardItem.link(t.memoryCard());
        if (link == null) {
            return new Resolved(Status.BLANK, null);
        }
        Level level = t.getLevel();
        if (level == null || level.isClientSide()) {
            return new Resolved(Status.HOST_UNLOADED, null);
        }
        MinecraftServer server = level.getServer();
        TelegraphBlockEntity host;
        Level hostLevel;
        BlockPos hostPos;
        if (link.hostId().isPresent()) {
            UUID hostId = link.hostId().get();
            if (hostId.equals(t.id())) {
                return new Resolved(Status.SELF, null);
            }
            host = INDEX.host(hostId);
            if (!isLive(host)) {
                ServerLevel targetLevel = server == null ? null : server.getLevel(link.target().dimension());
                BlockPos targetPos = link.target().pos();
                boolean targetLoaded = targetLevel != null && targetLevel.isLoaded(targetPos);
                boolean liveHostAtTarget = targetLoaded
                        && targetLevel.getBlockEntity(targetPos) instanceof TelegraphBlockEntity h
                        && !h.isRemoved()
                        && hostId.equals(h.id());
                return new Resolved(TelegraphLinkIndex.missingOrUnloaded(targetLevel != null, targetLoaded, liveHostAtTarget), null);
            }
            if (host == t) {
                return new Resolved(Status.SELF, null);
            }
            hostLevel = host.getLevel();
            hostPos = host.getBlockPos();
        } else {
            // Legacy fallback for cards written before persistent TelegraphId existed
            ServerLevel legacyLevel = server == null ? null : server.getLevel(link.target().dimension());
            hostPos = link.target().pos();
            if (legacyLevel == null) {
                return new Resolved(Status.HOST_MISSING, null);
            }
            if (legacyLevel == level && hostPos.equals(t.getBlockPos())) {
                return new Resolved(Status.SELF, null);
            }
            if (!legacyLevel.isLoaded(hostPos)) {
                return new Resolved(Status.HOST_UNLOADED, null);
            }
            if (!(legacyLevel.getBlockEntity(hostPos) instanceof TelegraphBlockEntity legacyHost) || legacyHost.isRemoved()) {
                return new Resolved(Status.HOST_MISSING, null);
            }
            host = legacyHost;
            hostLevel = legacyLevel;
        }
        if (host.seal() != link.seal()) {
            return new Resolved(Status.OUTDATED, host);
        }
        int tier = Math.max(t.rangeTier(), host.rangeTier());
        BlockPos p = t.getBlockPos();
        // shortcut: Tier 0 uses raw BlockPos distance across Sable plotgrid; use Tier 1 Aether Core or add sable-companion if cross-ship Tier 0 is requested
        if (!PortableChronometerItem.inRange(tier, level, new Vec3(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5),
                hostLevel, hostPos, GolemConfig.LOCAL_TELEGRAPH_RANGE.get())) {
            return new Resolved(Status.OUT_OF_RANGE, host);
        }
        return new Resolved(Status.LINKED, host);
    }

    /** The telegraphs a telegraph is linked to: its host, then the receivers that are linked to it. */
    public static List<Partner> partners(Level level, BlockPos pos) {
        if (level.isClientSide() || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof TelegraphBlockEntity t) || t.isRemoved()) {
            return List.of();
        }
        List<Partner> out = new ArrayList<>(2);
        TelegraphBlockEntity host = hostOf(t);
        if (host != null) {
            // if two telegraphs point at each other, avoid duplicate links and count the pair only once
            boolean mutual = hostOf(host) == t;
            boolean countLink = !mutual || TelegraphLinkIndex.compareEndpoints(ORDER,
                    GlobalPos.of(level.dimension(), pos), t.id(),
                    GlobalPos.of(host.getLevel().dimension(), host.getBlockPos()), host.id()) < 0;
            out.add(new Partner(new GolemNetwork.Node(host.getLevel(), host.getBlockPos()), countLink));
        }
        for (TelegraphBlockEntity r : receiversOf(t)) {
            if (r != host && hostOf(r) == t) {
                out.add(new Partner(new GolemNetwork.Node(r.getLevel(), r.getBlockPos()), false));
            }
        }
        return out;
    }

    /** How many receivers are linked to this telegraph now. */
    public static int linkedReceivers(TelegraphBlockEntity host) {
        int n = 0;
        for (TelegraphBlockEntity r : receiversOf(host)) {
            if (hostOf(r) == host) {
                n++;
            }
        }
        return n;
    }
}
