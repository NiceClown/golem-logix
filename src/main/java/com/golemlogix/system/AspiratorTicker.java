package com.golemlogix.system;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.Chronometers;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.network.AspiratorPresencePayload;
import com.golemlogix.network.AspiratorVisualPayload;
import com.golemlogix.network.BlockAspiratorPresencePayload;
import com.golemlogix.network.BlockAspiratorVisualPayload;
import com.golemlogix.security.SecurityPermission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side two-stage Gather -&gt; Suction engine for the {@link AetherialAspiratorItem} installed inside a
 * carried {@link PortableChronometerItem}:
 * <ul>
 *   <li>Stage 1 (Magnetic Gather): smoothly steers eligible {@link ItemEntity} drops within {@code radius} (1..11)
 *       toward the Phantom Golem's nozzle focal cluster point.</li>
 *   <li>Stage 2 (Atomic Suction): once within {@code 0.95} blocks of the focal point (or after {@code 10} pull ticks so
 *       geometry never stalls pickup), atomically inserts into the bound {@link GolemNetwork}, deducts 1 Source charge
 *       when required and no Resonator is present, leaves any excess remainder safely on the ground, and broadcasts a
 *       coalesced {@link AspiratorVisualPayload} burst to nearby observers.</li>
 * </ul>
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class AspiratorTicker {
    public static final double ARRIVAL_RADIUS = AspiratorMath.ARRIVAL_RADIUS;
    public static final double ARRIVAL_RADIUS_SQ = AspiratorMath.ARRIVAL_RADIUS_SQ;
    public static final int MAX_PULL_TICKS = AspiratorMath.MAX_FLIGHT_TICKS;
    private static final int MAX_ENTITIES_PER_TICK = 64;
    private static final int MAX_INSPECTED_PER_TICK = 192;
    private static final int MAX_SCANNED_PER_TICK = 1024;
    private static final int PRESENCE_HEARTBEAT_TICKS = 15;
    private static final long PULL_STALE_TICKS = 60L;
    private static final double STALL_MOVE_EPS_SQ = 0.02 * 0.02;

    private static final class PullState {
        Object ownerId;
        int ticks;
        int stallTicks;
        Vec3 lastPos;
        long lastGameTime;

        PullState(Object ownerId, int ticks, int stallTicks, Vec3 lastPos, long lastGameTime) {
            this.ownerId = ownerId;
            this.ticks = ticks;
            this.stallTicks = stallTicks;
            this.lastPos = lastPos;
            this.lastGameTime = lastGameTime;
        }
    }

    private static final class PresenceRecord {
        boolean visible;
        boolean hasTarget;
        float targetX;
        float targetY;
        float targetZ;
        long lastSentTick;
    }

    private static final Map<UUID, PullState> PULLS = new HashMap<>();
    private static final Map<UUID, PresenceRecord> PRESENCE = new HashMap<>();
    private static final Map<GlobalPos, PresenceRecord> BLOCK_PRESENCE = new HashMap<>();
    private static final Map<UUID, Integer> PLAYER_SCAN_CURSOR = new HashMap<>();
    private static final Map<GlobalPos, Integer> BLOCK_SCAN_CURSOR = new HashMap<>();
    private static long lastPruneTick = -1L;

    private AspiratorTicker() {
    }

    /**
     * Safety filter for ground item entities: skips dead/empty entities and any entity with a non-zero pickup delay.
     * Skipping while {@link ItemEntity#hasPickUpDelay()} is true automatically ignores decorative pedestal items
     * ({@code INFINITE_PICKUP_DELAY = 32767}) and preserves the full vanilla throw grace window for Q-dropped items
     * headed for Mana Pools, Cauldrons, or hoppers.
     */
    public static boolean isEligibleItemEntity(@Nullable ItemEntity item) {
        return item != null && item.isAlive() && !item.getItem().isEmpty() && !item.hasPickUpDelay();
    }

    /**
     * Ownership-aware eligibility filter: stationary collectors ({@code ownerUuid == null}) skip all drops targeted to a
     * specific player, while portable collectors accept only untargeted drops or drops targeted to {@code ownerUuid}.
     */
    public static boolean isEligibleFor(@Nullable ItemEntity item, @Nullable UUID ownerUuid) {
        if (!isEligibleItemEntity(item)) {
            return false;
        }
        UUID target = item.getTarget();
        return target == null || (ownerUuid != null && target.equals(ownerUuid));
    }

    /** First carried Chronometer on {@code player} with an installed, enabled Aetherial Aspirator, or null. */
    @Nullable
    public static ActiveModule findActiveModule(ServerPlayer player) {
        for (ItemStack chrono : Chronometers.carried(player)) {
            ItemStack mod = PortableChronometerItem.getAspirator(chrono);
            if (mod.isEmpty()) {
                continue;
            }
            AspiratorConfigData cfg = AetherialAspiratorItem.getConfig(mod);
            if (cfg.enabled()) {
                return new ActiveModule(chrono, mod, cfg);
            }
        }
        return null;
    }

    public record ActiveModule(ItemStack chronometer, ItemStack module, AspiratorConfigData config) {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            tickPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
            PresenceRecord rec = PRESENCE.get(target.getUUID());
            if (rec != null && rec.visible && viewer.connection != null) {
                PacketDistributor.sendToPlayer(viewer, new AspiratorPresencePayload(
                        target.getId(), true, rec.hasTarget, rec.targetX, rec.targetY, rec.targetZ));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        PRESENCE.remove(id);
        PLAYER_SCAN_CURSOR.remove(id);
        PULLS.values().removeIf(ps -> id.equals(ps.ownerId));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PULLS.clear();
        PRESENCE.clear();
        BLOCK_PRESENCE.clear();
        PLAYER_SCAN_CURSOR.clear();
        BLOCK_SCAN_CURSOR.clear();
        lastPruneTick = -1L;
    }

    /** Prunes cached stationary block presence and in-flight pull states inside an unloaded chunk. */
    public static void onChunkUnload(ServerLevel level, ChunkPos chunkPos) {
        if (BLOCK_PRESENCE.isEmpty() && BLOCK_SCAN_CURSOR.isEmpty() && PULLS.isEmpty()) {
            return;
        }
        var dim = level.dimension();
        int cx = chunkPos.getMinBlockX() >> 4;
        int cz = chunkPos.getMinBlockZ() >> 4;
        BLOCK_PRESENCE.keySet().removeIf(gp -> gp.dimension().equals(dim)
                && (gp.pos().getX() >> 4) == cx && (gp.pos().getZ() >> 4) == cz);
        BLOCK_SCAN_CURSOR.keySet().removeIf(gp -> gp.dimension().equals(dim)
                && (gp.pos().getX() >> 4) == cx && (gp.pos().getZ() >> 4) == cz);
        PULLS.values().removeIf(ps -> ps.ownerId instanceof GlobalPos gp
                && gp.dimension().equals(dim)
                && (gp.pos().getX() >> 4) == cx && (gp.pos().getZ() >> 4) == cz);
    }

    /** Prunes cached stationary block presence and in-flight pull states for an unloaded level. */
    public static void onLevelUnload(ServerLevel level) {
        if (BLOCK_PRESENCE.isEmpty() && BLOCK_SCAN_CURSOR.isEmpty() && PULLS.isEmpty()) {
            return;
        }
        var dim = level.dimension();
        BLOCK_PRESENCE.keySet().removeIf(gp -> gp.dimension().equals(dim));
        BLOCK_SCAN_CURSOR.keySet().removeIf(gp -> gp.dimension().equals(dim));
        PULLS.values().removeIf(ps -> ps.ownerId instanceof GlobalPos gp && gp.dimension().equals(dim));
    }

    /** Whether a stationary Magnet-Collector block currently broadcasts a visible 3D Phantom Vacuum Golem. */
    public static boolean hasVisibleBlockPresence(@Nullable Level level, BlockPos pos) {
        if (level == null) {
            return false;
        }
        PresenceRecord rec = BLOCK_PRESENCE.get(GlobalPos.of(level.dimension(), pos.immutable()));
        return rec != null && rec.visible;
    }

    /** Clears stationary block presence and in-flight pull states for an Interface at {@code pos}. */
    public static void clearBlockPresence(@Nullable Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) {
            return;
        }
        GlobalPos key = GlobalPos.of(level.dimension(), pos.immutable());
        PresenceRecord rec = BLOCK_PRESENCE.remove(key);
        BLOCK_SCAN_CURSOR.remove(key);
        PULLS.values().removeIf(ps -> key.equals(ps.ownerId));
        if (rec != null && rec.visible && level instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersTrackingChunk(serverLevel, new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4),
                    new BlockAspiratorPresencePayload(pos, false, false, 0f, 0f, 0f));
        }
    }

    /**
     * Runs one server tick of stationary Magnet-Collector gather/suction for a Golem Interface at {@code pos}.
     * Wired Interfaces operate on their 1 network channel (no Chronometer battery needed) and insert losslessly
     * via {@link GolemNetwork#insertFromMachine(ItemStack)} so waiting autocraft CPU jobs are satisfied first.
     *
     * @return total item count ingested into {@code net} during this tick
     */
    public static int tickBlock(Level level, BlockPos pos, InterfaceBlockEntity be, GolemNetwork net, boolean operational) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        long gameTime = level.getGameTime();
        maybePruneStalePulls(gameTime);

        GlobalPos ownerKey = GlobalPos.of(level.dimension(), pos.immutable());
        if (!operational || !be.hasAspirator()) {
            BLOCK_SCAN_CURSOR.remove(ownerKey);
            syncBlockPresence(serverLevel, pos, false, false, 0f, 0f, 0f, gameTime);
            return 0;
        }
        AspiratorConfigData cfg = be.aspiratorConfig();
        if (!cfg.enabled()) {
            BLOCK_SCAN_CURSOR.remove(ownerKey);
            syncBlockPresence(serverLevel, pos, false, false, 0f, 0f, 0f, gameTime);
            return 0;
        }

        AABB scanBox = new AABB(pos).inflate(cfg.radius());
        List<ItemEntity> nearby = level.getEntitiesOfClass(ItemEntity.class, scanBox,
                item -> isEligibleFor(item, null));
        List<ItemEntity> candidates = new ArrayList<>();
        Vec3 targetPos = selectCandidates(nearby, cfg, net, true, BLOCK_SCAN_CURSOR, ownerKey, candidates);
        boolean hasTarget = !candidates.isEmpty();
        final Vec3 focalPos;
        if (cfg.showGolem()) {
            Vec3 golemPos = AspiratorGeometry.blockGolemPosition(level, pos);
            float defaultYaw = AspiratorGeometry.blockDefaultYaw(level, pos);
            Vec3 defaultAim = AspiratorGeometry.defaultAimDirection(defaultYaw);
            Vec3 aimDir = hasTarget ? AspiratorGeometry.aimDirection(golemPos, targetPos, defaultAim) : defaultAim;
            focalPos = AspiratorGeometry.focalPoint(golemPos, aimDir);
        } else {
            // When 3D Phantom Golem animation is hidden, pull items directly into the Golem Interface block center
            focalPos = new Vec3(pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5);
        }

        List<ItemStack> visualStacks = new ArrayList<>(BlockAspiratorVisualPayload.MAX_STACKS);
        double visSumX = 0.0, visSumY = 0.0, visSumZ = 0.0;
        int visCount = 0;
        int totalIngested = 0;

        for (ItemEntity item : candidates) {
            if (!isEligibleFor(item, null)) {
                PULLS.remove(item.getUUID());
                continue;
            }
            UUID itemId = item.getUUID();
            Vec3 itemPos = item.position();
            PullState ps = PULLS.get(itemId);
            if (ps == null || !ownerKey.equals(ps.ownerId) || (gameTime - ps.lastGameTime) > 12L) {
                ps = new PullState(ownerKey, 1, 0, itemPos, gameTime);
                PULLS.put(itemId, ps);
            } else {
                ps.ticks++;
                if (itemPos.distanceToSqr(ps.lastPos) < STALL_MOVE_EPS_SQ) {
                    ps.stallTicks++;
                } else {
                    ps.stallTicks = 0;
                }
                ps.lastPos = itemPos;
                ps.lastGameTime = gameTime;
            }

            double distSq = itemPos.distanceToSqr(focalPos);
            if (AspiratorMath.shouldIngestNow(distSq, ps.ticks, ps.stallTicks, cfg.showGolem())) {
                // Stage 2: lossless suction into network (waiting autocraft jobs first, then storage)
                ItemStack before = item.getItem();
                ItemStack remainder = net.insertFromMachine(before.copy());
                int accepted = before.getCount() - remainder.getCount();
                if (accepted > 0) {
                    totalIngested += accepted;
                    if (remainder.isEmpty()) {
                        item.discard();
                    } else {
                        item.setItem(remainder);
                    }
                    PULLS.remove(itemId);
                    if (visualStacks.size() < BlockAspiratorVisualPayload.MAX_STACKS) {
                        visualStacks.add(before.copyWithCount(1));
                        visSumX += item.getX();
                        visSumY += item.getY() + 0.15;
                        visSumZ += item.getZ();
                        visCount++;
                    }
                }
            } else {
                // Stage 1: smooth simultaneous spiral gather toward the stationary golem's scoop mouth
                Vec3 curVel = item.getDeltaMovement();
                double[] nextVel = AspiratorMath.computePullVelocity(
                        focalPos.x - itemPos.x, focalPos.y - itemPos.y, focalPos.z - itemPos.z,
                        curVel.x, curVel.y, curVel.z, ps.ticks);
                item.setDeltaMovement(nextVel[0], nextVel[1], nextVel[2]);
                item.hurtMarked = true;
            }
        }

        syncBlockPresence(serverLevel, pos, cfg.showGolem(), hasTarget,
                hasTarget ? (float) targetPos.x : 0f,
                hasTarget ? (float) targetPos.y : 0f,
                hasTarget ? (float) targetPos.z : 0f,
                gameTime);

        if (visCount > 0 && cfg.showGolem()) {
            PacketDistributor.sendToPlayersTrackingChunk(serverLevel, new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4),
                    new BlockAspiratorVisualPayload(
                            pos,
                            (float) (visSumX / visCount),
                            (float) (visSumY / visCount),
                            (float) (visSumZ / visCount),
                            visualStacks));
        }

        return totalIngested;
    }

    private static void syncBlockPresence(ServerLevel level, BlockPos pos, boolean visible, boolean hasTarget,
                                          float tx, float ty, float tz, long gameTime) {
        GlobalPos key = GlobalPos.of(level.dimension(), pos.immutable());
        PresenceRecord rec = BLOCK_PRESENCE.get(key);
        if (!visible) {
            if (rec != null && rec.visible) {
                BLOCK_PRESENCE.remove(key);
                PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4),
                        new BlockAspiratorPresencePayload(pos, false, false, 0f, 0f, 0f));
            }
            return;
        }
        boolean shouldSend;
        if (rec == null) {
            rec = new PresenceRecord();
            BLOCK_PRESENCE.put(key, rec);
            shouldSend = true;
        } else {
            boolean targetMoved = rec.hasTarget != hasTarget
                    || (hasTarget && (sq(rec.targetX - tx) + sq(rec.targetY - ty) + sq(rec.targetZ - tz) > 0.36f));
            shouldSend = !rec.visible || targetMoved || (gameTime - rec.lastSentTick) >= PRESENCE_HEARTBEAT_TICKS;
        }
        if (shouldSend) {
            rec.visible = true;
            rec.hasTarget = hasTarget;
            rec.targetX = tx;
            rec.targetY = ty;
            rec.targetZ = tz;
            rec.lastSentTick = gameTime;
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4),
                    new BlockAspiratorPresencePayload(pos, true, hasTarget, tx, ty, tz));
        }
    }

    /** Runs one server tick of the Aspirator gather/suction cycle for {@code sp} (also directly callable from GameTests). */
    public static void tickPlayer(ServerPlayer sp) {
        if (sp.level().isClientSide()) {
            return;
        }
        long gameTime = sp.level().getGameTime();
        maybePruneStalePulls(gameTime);

        if (!sp.isAlive() || sp.isSpectator()) {
            PLAYER_SCAN_CURSOR.remove(sp.getUUID());
            syncPresence(sp, false, false, 0f, 0f, 0f, gameTime);
            return;
        }

        ActiveModule active = findActiveModule(sp);
        if (active == null) {
            PLAYER_SCAN_CURSOR.remove(sp.getUUID());
            syncPresence(sp, false, false, 0f, 0f, 0f, gameTime);
            return;
        }

        ItemStack chrono = active.chronometer();
        AspiratorConfigData cfg = active.config();
        PortableChronometerItem.TargetCore target = PortableChronometerItem.resolveLiveCore(sp, chrono);
        if (target == null) {
            PLAYER_SCAN_CURSOR.remove(sp.getUUID());
            syncPresence(sp, false, false, 0f, 0f, 0f, gameTime);
            return;
        }

        GolemNetwork net = GolemNetwork.get(target.level(), target.pos());
        if (!net.isOnline() || net.accessError(null) != null || !net.hasPermission(sp, SecurityPermission.INSERT)) {
            PLAYER_SCAN_CURSOR.remove(sp.getUUID());
            syncPresence(sp, false, false, 0f, 0f, 0f, gameTime);
            return;
        }

        boolean sourceRequired = SourceHelper.sourceRequired();
        boolean resonator = false;
        int charge = 0;
        if (sourceRequired) {
            resonator = net.hasResonator();
            PortableChronometerItem.setResonator(chrono, resonator);
            if (resonator) {
                PortableChronometerItem.setCharge(chrono, PortableChronometerItem.MAX_CHARGE);
            } else {
                charge = PortableChronometerItem.getCharge(chrono);
                if (charge <= 0) {
                    PLAYER_SCAN_CURSOR.remove(sp.getUUID());
                    syncPresence(sp, false, false, 0f, 0f, 0f, gameTime);
                    return;
                }
            }
        }

        UUID playerId = sp.getUUID();
        AABB scanBox = sp.getBoundingBox().inflate(cfg.radius());
        List<ItemEntity> nearby = sp.level().getEntitiesOfClass(ItemEntity.class, scanBox,
                item -> isEligibleFor(item, playerId));
        List<ItemEntity> candidates = new ArrayList<>();
        Vec3 targetPos = selectCandidates(nearby, cfg, net, false, PLAYER_SCAN_CURSOR, playerId, candidates);

        Vec3 golemPos = AspiratorGeometry.golemPosition(sp.position(), sp.getYRot());
        Vec3 defaultAim = AspiratorGeometry.defaultAimDirection(sp.getYRot());
        boolean hasTarget = !candidates.isEmpty();
        Vec3 aimDir = hasTarget ? AspiratorGeometry.aimDirection(golemPos, targetPos, defaultAim) : defaultAim;
        Vec3 focalPos = cfg.showGolem()
                ? AspiratorGeometry.focalPoint(golemPos, aimDir)
                : new Vec3(sp.getX(), sp.getY() + 0.75, sp.getZ());

        List<ItemStack> visualStacks = new ArrayList<>(AspiratorVisualPayload.MAX_STACKS);
        double visSumX = 0.0, visSumY = 0.0, visSumZ = 0.0;
        int visCount = 0;

        for (ItemEntity item : candidates) {
            if (!isEligibleFor(item, playerId)) {
                PULLS.remove(item.getUUID());
                continue;
            }
            if (sourceRequired && !resonator && charge <= 0) {
                break;
            }
            UUID itemId = item.getUUID();
            Vec3 itemPos = item.position();
            PullState ps = PULLS.get(itemId);
            if (ps == null || !sp.getUUID().equals(ps.ownerId) || (gameTime - ps.lastGameTime) > 12L) {
                ps = new PullState(sp.getUUID(), 1, 0, itemPos, gameTime);
                PULLS.put(itemId, ps);
            } else {
                ps.ticks++;
                if (itemPos.distanceToSqr(ps.lastPos) < STALL_MOVE_EPS_SQ) {
                    ps.stallTicks++;
                } else {
                    ps.stallTicks = 0;
                }
                ps.lastPos = itemPos;
                ps.lastGameTime = gameTime;
            }

            double distSq = itemPos.distanceToSqr(focalPos);
            if (AspiratorMath.shouldIngestNow(distSq, ps.ticks, ps.stallTicks, cfg.showGolem())) {
                // Stage 2: atomic suction into the bound GolemNetwork (100% lossless)
                ItemStack before = item.getItem();
                ItemStack remainder = net.insertItem(before.copy(), false);
                int accepted = before.getCount() - remainder.getCount();
                if (accepted > 0) {
                    if (sourceRequired && !resonator) {
                        charge = Math.max(0, charge - 1);
                        PortableChronometerItem.setCharge(chrono, charge);
                        sp.getInventory().setChanged();
                    }
                    if (remainder.isEmpty()) {
                        item.discard();
                    } else {
                        item.setItem(remainder);
                    }
                    PULLS.remove(itemId);
                    if (visualStacks.size() < AspiratorVisualPayload.MAX_STACKS) {
                        visualStacks.add(before.copyWithCount(1));
                        visSumX += item.getX();
                        visSumY += item.getY() + 0.15;
                        visSumZ += item.getZ();
                        visCount++;
                    }
                }
            } else {
                // Stage 1: smooth simultaneous spiral gather toward the handheld brass scoop mouth
                Vec3 curVel = item.getDeltaMovement();
                double[] nextVel = AspiratorMath.computePullVelocity(
                        focalPos.x - itemPos.x, focalPos.y - itemPos.y, focalPos.z - itemPos.z,
                        curVel.x, curVel.y, curVel.z, ps.ticks);
                item.setDeltaMovement(nextVel[0], nextVel[1], nextVel[2]);
                item.hurtMarked = true;
            }
        }

        boolean visible = cfg.showGolem() && (!sourceRequired || resonator || charge > 0);
        syncPresence(sp, visible, hasTarget,
                hasTarget ? (float) targetPos.x : 0f,
                hasTarget ? (float) targetPos.y : 0f,
                hasTarget ? (float) targetPos.z : 0f,
                gameTime);

        if (visCount > 0 && cfg.showGolem() && sp.connection != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new AspiratorVisualPayload(
                    sp.getId(),
                    (float) (visSumX / visCount),
                    (float) (visSumY / visCount),
                    (float) (visSumZ / visCount),
                    visualStacks));
        }
    }

    private static void syncPresence(ServerPlayer sp, boolean visible, boolean hasTarget,
                                     float tx, float ty, float tz, long gameTime) {
        UUID id = sp.getUUID();
        PresenceRecord rec = PRESENCE.get(id);
        if (!visible) {
            if (rec != null && rec.visible) {
                PRESENCE.remove(id);
                if (sp.connection != null) {
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                            new AspiratorPresencePayload(sp.getId(), false, false, 0f, 0f, 0f));
                }
            }
            return;
        }
        boolean shouldSend;
        if (rec == null) {
            rec = new PresenceRecord();
            PRESENCE.put(id, rec);
            shouldSend = true;
        } else {
            boolean targetMoved = rec.hasTarget != hasTarget
                    || (hasTarget && (sq(rec.targetX - tx) + sq(rec.targetY - ty) + sq(rec.targetZ - tz) > 0.36f));
            shouldSend = !rec.visible || targetMoved || (gameTime - rec.lastSentTick) >= PRESENCE_HEARTBEAT_TICKS;
        }
        if (shouldSend) {
            rec.visible = true;
            rec.hasTarget = hasTarget;
            rec.targetX = tx;
            rec.targetY = ty;
            rec.targetZ = tz;
            rec.lastSentTick = gameTime;
            if (sp.connection != null) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp,
                        new AspiratorPresencePayload(sp.getId(), true, hasTarget, tx, ty, tz));
            }
        }
    }

    /**
     * Round-robin candidate selector with separate budgets for cheap filter/cache checks ({@link #MAX_SCANNED_PER_TICK})
     * and network insert simulations ({@link #MAX_INSPECTED_PER_TICK}) so large waves of filtered-out or uninsertable
     * drops cannot starve eligible items while preserving a hard per-tick work cap.
     */
    private static <K> Vec3 selectCandidates(List<ItemEntity> nearby, AspiratorConfigData cfg, GolemNetwork net,
                                             boolean checkMachineWants, Map<K, Integer> cursors, K ownerKey,
                                             List<ItemEntity> candidates) {
        int total = nearby.size();
        if (total == 0) {
            cursors.remove(ownerKey);
            return Vec3.ZERO;
        }
        int start = Math.floorMod(cursors.getOrDefault(ownerKey, 0), total);
        Set<ItemKey> rejected = null;
        int visited = 0;
        int simulated = 0;
        double sumX = 0.0, sumY = 0.0, sumZ = 0.0;
        for (; visited < total && visited < MAX_SCANNED_PER_TICK
                && candidates.size() < MAX_ENTITIES_PER_TICK
                && simulated < MAX_INSPECTED_PER_TICK; visited++) {
            ItemEntity item = nearby.get((start + visited) % total);
            ItemStack stack = item.getItem();
            if (!cfg.allows(stack)) {
                continue;
            }
            ItemKey key = ItemKey.of(stack);
            if (rejected != null && rejected.contains(key)) {
                continue;
            }
            simulated++;
            boolean canAccept = (checkMachineWants && net.machineWants(stack) > 0)
                    || net.insertItem(stack, true).getCount() < stack.getCount();
            if (!canAccept) {
                if (rejected == null) {
                    rejected = new HashSet<>();
                }
                rejected.add(key);
                continue;
            }
            candidates.add(item);
            sumX += item.getX();
            sumY += item.getY() + 0.15;
            sumZ += item.getZ();
        }
        if (visited >= total) {
            cursors.remove(ownerKey);
        } else {
            cursors.put(ownerKey, (start + visited) % total);
        }
        return candidates.isEmpty()
                ? Vec3.ZERO
                : new Vec3(sumX / candidates.size(), sumY / candidates.size(), sumZ / candidates.size());
    }

    private static float sq(float v) {
        return v * v;
    }

    private static void maybePruneStalePulls(long gameTime) {
        if (PULLS.isEmpty() || (gameTime - lastPruneTick) < PULL_STALE_TICKS) {
            return;
        }
        lastPruneTick = gameTime;
        Iterator<Map.Entry<UUID, PullState>> it = PULLS.entrySet().iterator();
        while (it.hasNext()) {
            if ((gameTime - it.next().getValue().lastGameTime) > PULL_STALE_TICKS) {
                it.remove();
            }
        }
    }
}
