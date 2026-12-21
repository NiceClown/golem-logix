package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.Chronometers;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.system.AspiratorGeometry;
import com.golemlogix.system.AspiratorMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.rgb;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Client-side 3D renderer for the intangible Phantom Industrial-Vacuum Copper Golem companion (Concept 2C):
 * <ul>
 *   <li>Semi-translucent spectral cyan-lit weathered copper golem hovering smoothly beside the player or Interface.</li>
 *   <li>Dark-walnut bellows backpack with phase-continuous accordion pleats, brass brackets, and leather straps.</li>
 *   <li>Twin frosted cryo-turbine coils with glowing cyan rings and white icicle crowns.</li>
 *   <li>Center top tilted miniature octagonal brass gimbaled Telegraph portal-mirror with glowing runes.</li>
 *   <li>Curved segmented ribbed copper hose feeding a two-handed wide flared brass intake scoop with T-bar handle.</li>
 *   <li>Sustained cyclonic tornado / whirlpool funnel anchored directly at the handheld brass scoop mouth, spinning
 *       ingested 3D miniature blocks smoothly down the intake throat even after rapid batch pickups.</li>
 * </ul>
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, value = Dist.CLIENT)
public final class PhantomAspiratorGolemRenderer {
    private static final Identifier WEATHERED_COPPER = mcBlock("weathered_copper");
    private static final Identifier EXPOSED_COPPER = mcBlock("exposed_copper");
    private static final Identifier COPPER = mcBlock("copper_block");
    private static final Identifier WHITE = mcBlock("white_concrete");
    private static final Identifier BRASS = modBlock("j16_brass");
    private static final Identifier DARK = modBlock("j16_iron");
    private static final Identifier ICE = modBlock("j16_frost");
    private static final Identifier WALNUT = modBlock("j16_walnut");
    private static final Identifier CRYO_COIL = modBlock("st16_tele_cryo_coil");
    private static final Identifier MIRROR_PORTAL = modBlock("st16_tele_mirror_portal");
    private static final Identifier GIMBAL_RUNES = modBlock("st16_tele_gimbal_runes");

    private static final float GOLEM_SCALE = 0.62f;
    private static final int SUCTION_HOLD_TICKS = 38;
    private static final int MAX_VORTEX_ITEMS = 28;
    private static final long PRESENCE_TIMEOUT_TICKS = 60L;
    private static final double MAX_RENDER_DIST_SQ = 48.0 * 48.0;
    private static final float PHASE_WRAP_RAD = 62831.853f;
    private static final float PHASE_WRAP_DEG = 360000.0f;

    private static final int OPAQUE_WHITE = 0xFFFFFFFF;
    private static final int LEATHER_TINT = 0xFF7B4E30;
    private static final int WALNUT_DARK_TINT = 0xFFC0A08A;
    private static final int BRASS_BRIGHT = 0xFFF2D488;
    private static final int SPECTRAL_COPPER = 0xAE5CF2FF;
    private static final int SPECTRAL_PATCH = 0xB478DCD6;
    private static final int SPECTRAL_EDGE = 0xCC70FFFF;
    private static final int EYE_CYAN = 0xFF84FFFF;
    private static final int SOCKET_DARK = 0xE60B1E28;

    private static final class VortexItem {
        final ItemStack stack;
        final float startTime;
        final float duration;
        final float startAngle;
        final float startRadiusPx;
        final float startZPx;
        final float heightOffsetPx;
        final float speedMul;

        VortexItem(ItemStack stack, float startTime, float duration, float startAngle,
                   float startRadiusPx, float startZPx, float heightOffsetPx, float speedMul) {
            this.stack = stack;
            this.startTime = startTime;
            this.duration = duration;
            this.startAngle = startAngle;
            this.startRadiusPx = startRadiusPx;
            this.startZPx = startZPx;
            this.heightOffsetPx = heightOffsetPx;
            this.speedMul = speedMul;
        }
    }

    private static final class CompanionState {
        boolean visible;
        boolean initialized;
        long lastPresenceTick;
        boolean hasTarget;
        Vec3 targetPos = Vec3.ZERO;
        Vec3 posPrev = Vec3.ZERO;
        Vec3 pos = Vec3.ZERO;
        float yawPrev;
        float yaw;
        float suctionPrev;
        float suction;
        int suctionHoldTicks;
        float nextSpawnTime;
        float pumpPhasePrev;
        float pumpPhase;
        float portalPhasePrev;
        float portalPhase;
        float vortexPhasePrev;
        float vortexPhase;
        int burstCounter;
        final List<VortexItem> vortexItems = new ArrayList<>();
    }

    private static final Map<Integer, CompanionState> STATES = new HashMap<>();
    private static final Map<BlockPos, CompanionState> BLOCK_STATES = new HashMap<>();

    private PhantomAspiratorGolemRenderer() {
    }

    public static void clear() {
        STATES.clear();
        BLOCK_STATES.clear();
    }

    public static void updatePresence(int playerEntityId, boolean visible, boolean hasTarget, float tx, float ty, float tz) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        if (!visible) {
            STATES.remove(playerEntityId);
            return;
        }
        CompanionState st = STATES.computeIfAbsent(playerEntityId, k -> new CompanionState());
        applyPresence(st, level.getGameTime(), hasTarget, tx, ty, tz);
    }

    public static void updateBlockPresence(BlockPos pos, boolean visible, boolean hasTarget, float tx, float ty, float tz) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || pos == null) {
            return;
        }
        BlockPos key = pos.immutable();
        if (!visible) {
            BLOCK_STATES.remove(key);
            return;
        }
        CompanionState st = BLOCK_STATES.computeIfAbsent(key, k -> new CompanionState());
        applyPresence(st, level.getGameTime(), hasTarget, tx, ty, tz);
    }

    private static void applyPresence(CompanionState st, long gameTime, boolean hasTarget, float tx, float ty, float tz) {
        st.visible = true;
        st.lastPresenceTick = gameTime;
        if (hasTarget) {
            Vec3 incoming = new Vec3(tx, ty, tz);
            st.targetPos = st.hasTarget ? st.targetPos.lerp(incoming, 0.24) : incoming;
            st.hasTarget = true;
        } else if (st.suctionHoldTicks <= 0 && st.vortexItems.isEmpty()) {
            st.hasTarget = false;
        }
    }

    public static void triggerSuctionBurst(int playerEntityId, float sx, float sy, float sz, List<ItemStack> stacks) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || stacks == null || stacks.isEmpty()) {
            return;
        }
        CompanionState st = STATES.computeIfAbsent(playerEntityId, k -> new CompanionState());
        applySuctionBurst(st, level.getGameTime(), sx, sy, sz, stacks);
    }

    public static void triggerBlockSuctionBurst(BlockPos pos, float sx, float sy, float sz, List<ItemStack> stacks) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || pos == null || stacks == null || stacks.isEmpty()) {
            return;
        }
        CompanionState st = BLOCK_STATES.computeIfAbsent(pos.immutable(), k -> new CompanionState());
        applySuctionBurst(st, level.getGameTime(), sx, sy, sz, stacks);
    }

    private static void applySuctionBurst(CompanionState st, long gt, float sx, float sy, float sz, List<ItemStack> stacks) {
        st.visible = true;
        st.lastPresenceTick = gt;
        Vec3 incoming = new Vec3(sx, sy, sz);
        st.targetPos = st.hasTarget ? st.targetPos.lerp(incoming, 0.24) : incoming;
        st.hasTarget = true;

        float now = (gt % 72000L);
        float lead = elapsedTicks(st.nextSpawnTime, now);
        float queueHead = (lead >= 0f && lead <= 18f) ? st.nextSpawnTime : now;

        int count = stacks.size();
        int added = 0;
        for (int i = 0; i < count; i++) {
            ItemStack s = stacks.get(i);
            if (s.isEmpty()) {
                continue;
            }
            if (st.vortexItems.size() >= MAX_VORTEX_ITEMS) {
                st.vortexItems.remove(0);
            }
            int idx = st.burstCounter++;
            float stagger = Math.min(16.0f, added * 1.15f);
            float spawnAt = (queueHead + stagger) % 72000f;
            float duration = 36.0f + (idx % 4) * 2.5f;
            float angle = (idx * 2.39996f) + (i * Mth.TWO_PI / Math.max(1, count));
            float radiusPx = 5.4f + 2.6f * ((idx % 5) / 4.0f);
            float startZPx = 22.0f + 4.8f * ((idx % 3) / 2.0f);
            float heightPx = ((idx % 5) - 2) * 0.62f;
            float speedMul = 0.90f + 0.20f * ((idx % 4) / 3.0f);
            st.vortexItems.add(new VortexItem(s.copyWithCount(1), spawnAt, duration, angle, radiusPx, startZPx, heightPx, speedMul));
            added++;
        }

        float totalLead = Math.min(16.0f, Math.max(0f, elapsedTicks(queueHead, now)) + Math.max(1, added) * 0.95f);
        st.nextSpawnTime = (now + totalLead) % 72000f;
        st.suctionHoldTicks = Math.max(st.suctionHoldTicks, SUCTION_HOLD_TICKS + Math.round(totalLead * 0.65f));
    }

    public static void clientTick(ClientLevel level) {
        if (STATES.isEmpty() && BLOCK_STATES.isEmpty()) {
            return;
        }
        long gameTime = level.getGameTime();
        float now = (gameTime % 72000L);
        Player local = Minecraft.getInstance().player;

        Iterator<Map.Entry<Integer, CompanionState>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, CompanionState> entry = it.next();
            int entityId = entry.getKey();
            CompanionState st = entry.getValue();
            Entity ent = level.getEntity(entityId);
            if (!(ent instanceof Player player) || !player.isAlive() || player.isSpectator()
                    || (gameTime - st.lastPresenceTick) > PRESENCE_TIMEOUT_TICKS) {
                it.remove();
                continue;
            }
            if (player == local && !localPlayerWantsGolem(player)) {
                it.remove();
                continue;
            }

            Vec3 desiredPos = AspiratorGeometry.golemPosition(player.position(), player.getYRot());
            Vec3 fallbackAim = AspiratorGeometry.defaultAimDirection(player.getYRot());
            Vec3 aim = st.hasTarget
                    ? AspiratorGeometry.aimDirection(desiredPos, st.targetPos, fallbackAim)
                    : fallbackAim;
            float desiredYaw = (float) Math.toDegrees(Math.atan2(aim.x, aim.z));
            stepCompanionState(st, desiredPos, desiredYaw, gameTime, now);
        }

        Iterator<Map.Entry<BlockPos, CompanionState>> bit = BLOCK_STATES.entrySet().iterator();
        while (bit.hasNext()) {
            Map.Entry<BlockPos, CompanionState> entry = bit.next();
            BlockPos pos = entry.getKey();
            CompanionState st = entry.getValue();
            if (!level.isLoaded(pos)
                    || !(level.getBlockEntity(pos) instanceof InterfaceBlockEntity ibe)
                    || !ibe.clientWantsPhantomGolem()
                    || (gameTime - st.lastPresenceTick) > PRESENCE_TIMEOUT_TICKS) {
                bit.remove();
                continue;
            }

            Vec3 desiredPos = AspiratorGeometry.blockGolemPosition(level, pos);
            float defaultYaw = AspiratorGeometry.blockDefaultYaw(level, pos);
            Vec3 fallbackAim = AspiratorGeometry.defaultAimDirection(defaultYaw);
            Vec3 aim = st.hasTarget
                    ? AspiratorGeometry.aimDirection(desiredPos, st.targetPos, fallbackAim)
                    : fallbackAim;
            float desiredYaw = (float) Math.toDegrees(Math.atan2(aim.x, aim.z));
            stepCompanionState(st, desiredPos, desiredYaw, gameTime, now);
        }
    }

    private static void stepCompanionState(CompanionState st, Vec3 desiredPos, float desiredYaw,
                                           long gameTime, float now) {
        if (!st.initialized) {
            st.pos = desiredPos;
            st.posPrev = desiredPos;
            st.yaw = desiredYaw;
            st.yawPrev = desiredYaw;
            st.initialized = true;
        } else {
            st.posPrev = st.pos;
            st.yawPrev = st.yaw;
            if (st.pos.distanceToSqr(desiredPos) > 36.0) {
                st.pos = desiredPos;
            } else {
                st.pos = st.pos.lerp(desiredPos, 0.22);
            }
            float deltaYaw = Mth.wrapDegrees(desiredYaw - st.yaw);
            st.yaw = st.yaw + Mth.clamp(deltaYaw * 0.16f, -9.0f, 9.0f);
        }

        if (st.suctionHoldTicks > 0) {
            st.suctionHoldTicks--;
        }
        st.vortexItems.removeIf(vi -> elapsedTicks(now, vi.startTime) >= vi.duration);

        st.suctionPrev = st.suction;
        st.suction = AspiratorMath.stepSuctionEnvelope(
                st.suction, st.suctionHoldTicks, st.hasTarget, !st.vortexItems.isEmpty());

        if (st.suction <= 0.01f && st.suctionHoldTicks <= 0 && st.vortexItems.isEmpty()
                && (gameTime - st.lastPresenceTick) > 12L) {
            st.hasTarget = false;
        }

        if (st.pumpPhase > PHASE_WRAP_RAD) {
            st.pumpPhase -= PHASE_WRAP_RAD;
        }
        st.pumpPhasePrev = st.pumpPhase;
        st.pumpPhase += 0.22f + 0.34f * st.suction;

        if (st.portalPhase > PHASE_WRAP_DEG) {
            st.portalPhase -= PHASE_WRAP_DEG;
        }
        st.portalPhasePrev = st.portalPhase;
        st.portalPhase += 1.8f + 5.8f * st.suction;

        if (st.vortexPhase > PHASE_WRAP_RAD) {
            st.vortexPhase -= PHASE_WRAP_RAD;
        }
        st.vortexPhasePrev = st.vortexPhase;
        st.vortexPhase += 0.22f + 0.36f * st.suction;
    }

    private static boolean localPlayerWantsGolem(Player player) {
        for (ItemStack chrono : Chronometers.carried(player)) {
            ItemStack mod = PortableChronometerItem.getAspirator(chrono);
            if (mod.isEmpty()) {
                continue;
            }
            AspiratorConfigData cfg = AetherialAspiratorItem.getConfig(mod);
            if (cfg.enabled() && cfg.showGolem()) {
                return true;
            }
        }
        return false;
    }

    private static float elapsedTicks(float now, float start) {
        float d = now - start;
        if (d < -36000f) {
            d += 72000f;
        } else if (d > 36000f) {
            d -= 72000f;
        }
        return d;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            STATES.clear();
            BLOCK_STATES.clear();
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || (STATES.isEmpty() && BLOCK_STATES.isEmpty())) {
            return;
        }
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = (level.getGameTime() % 72000L) + partialTick;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        FeatureRenderDispatcher featureDispatcher = mc.gameRenderer.getFeatureRenderDispatcher();
        SubmitNodeStorage submitStorage = featureDispatcher.getSubmitNodeStorage();

        boolean drewCutout = false;
        boolean drewTranslucent = false;
        boolean submittedItems = false;

        for (Map.Entry<Integer, CompanionState> entry : STATES.entrySet()) {
            CompanionState st = entry.getValue();
            if (!st.visible || !st.initialized) {
                continue;
            }
            Entity ent = level.getEntity(entry.getKey());
            if (!(ent instanceof Player player) || !player.isAlive() || player.isSpectator()) {
                continue;
            }
            int flags = renderCompanion(mc, level, st, entry.getKey() * 1.3f, partialTick, time, cam, pose, buffers, submitStorage);
            drewCutout |= (flags & 1) != 0;
            drewTranslucent |= (flags & 2) != 0;
            submittedItems |= (flags & 4) != 0;
        }

        for (Map.Entry<BlockPos, CompanionState> entry : BLOCK_STATES.entrySet()) {
            CompanionState st = entry.getValue();
            if (!st.visible || !st.initialized) {
                continue;
            }
            BlockPos pos = entry.getKey();
            if (!level.isLoaded(pos)
                    || !(level.getBlockEntity(pos) instanceof InterfaceBlockEntity ibe)
                    || !ibe.clientWantsPhantomGolem()) {
                continue;
            }
            int flags = renderCompanion(mc, level, st, (pos.hashCode() & 0xFF) * 0.25f, partialTick, time, cam, pose, buffers, submitStorage);
            drewCutout |= (flags & 1) != 0;
            drewTranslucent |= (flags & 2) != 0;
            submittedItems |= (flags & 4) != 0;
        }

        if (drewCutout) {
            buffers.endBatch(Sprites.blocksCutout());
        }
        if (drewTranslucent) {
            buffers.endBatch(Sprites.blocksTranslucent());
        }
        if (submittedItems) {
            featureDispatcher.renderAllFeatures();
            buffers.endBatch();
        }
    }

    private static int renderCompanion(Minecraft mc, ClientLevel level, CompanionState st, float bobPhase,
                                       float partialTick, float time, Vec3 cam, PoseStack pose,
                                       MultiBufferSource.BufferSource buffers, SubmitNodeStorage submitStorage) {
        double gx = Mth.lerp(partialTick, st.posPrev.x, st.pos.x);
        double gy = Mth.lerp(partialTick, st.posPrev.y, st.pos.y);
        double gz = Mth.lerp(partialTick, st.posPrev.z, st.pos.z);
        if (cam.distanceToSqr(gx, gy, gz) > MAX_RENDER_DIST_SQ) {
            return 0;
        }

        float yaw = Mth.lerp(partialTick, st.yawPrev, st.yaw);
        float suction = Mth.clamp(Mth.lerp(partialTick, st.suctionPrev, st.suction), 0f, 1f);
        float pumpPhase = Mth.lerp(partialTick, st.pumpPhasePrev, st.pumpPhase);
        float portalPhase = Mth.lerp(partialTick, st.portalPhasePrev, st.portalPhase);
        float vortexPhase = Mth.lerp(partialTick, st.vortexPhasePrev, st.vortexPhase);
        float bob = Mth.sin(time * 0.14f + bobPhase) * 0.085f;
        int rawLight = LevelRenderer.getLightCoords(level, BlockPos.containing(gx, gy + 0.5, gz));
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(rawLight), 8), LightCoordsUtil.sky(rawLight));

        pose.pushPose();
        pose.translate(gx - cam.x, gy + bob - cam.y, gz - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(GOLEM_SCALE, GOLEM_SCALE, GOLEM_SCALE);

        // Pass 1: Solid steampunk vacuum rig (bellows pack, cryo-coils, Telegraph mirror, copper hose, brass scoop)
        VertexConsumer solid = buffers.getBuffer(Sprites.blocksCutout());
        renderEquipment(solid, pose, light, time, suction, pumpPhase, portalPhase);
        int flags = 1;

        // Pass 2: Spectral translucent cyan-copper golem body + sustained 3D tornado/whirlpool funnel at the scoop
        VertexConsumer trans = buffers.getBuffer(Sprites.blocksTranslucent());
        renderSpectralBody(trans, pose, time, suction);
        renderVortexRibbons(trans, pose, vortexPhase, suction);
        flags |= 2;

        // Pass 3: Swirling miniature 3D blocks orbiting down the cyclonic whirlpool cone into the handheld brass scoop
        if (!st.vortexItems.isEmpty()) {
            for (int i = 0; i < st.vortexItems.size(); i++) {
                VortexItem vi = st.vortexItems.get(i);
                float age = elapsedTicks(time, vi.startTime);
                if (age < 0f || age >= vi.duration) {
                    continue;
                }
                float p = Mth.clamp(age / vi.duration, 0f, 1f);
                float axialPull = 0.30f * p + 0.70f * p * p * p;
                float zPx = Mth.lerp(axialPull, vi.startZPx, 9.35f);
                float funnel = (float) Math.pow(1.0f - p, 0.82);
                float radPx = Mth.lerp(funnel, 0.42f, vi.startRadiusPx);
                // Unified cyclonic tornado spin (+1) with accelerating whirlpool angular velocity as radius tightens
                float ang = vi.startAngle + (10.8f * p + 10.6f * p * p) * vi.speedMul;
                float ix = Mth.cos(ang) * radPx * PIXEL;
                float iy = (6.95f + Mth.sin(ang) * radPx * 0.76f + vi.heightOffsetPx * (1.0f - p)) * PIXEL;
                float entry = Mth.clamp(p / 0.12f, 0.38f, 1.0f);
                float shrink = 1.0f - 0.78f * p * p * p;
                float scale = 0.46f * entry * shrink;

                pose.pushPose();
                pose.translate(ix, iy, zPx * PIXEL);
                pose.mulPose(Axis.YP.rotationDegrees(age * 15f + i * 47f));
                pose.mulPose(Axis.XP.rotationDegrees(age * 11f));
                pose.scale(scale, scale, scale);

                ItemStackRenderState state = new ItemStackRenderState();
                mc.getItemModelResolver().updateForTopItem(state, vi.stack, ItemDisplayContext.FIXED, level, null, i);
                state.submit(pose, submitStorage, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
                flags |= 4;
            }
        }

        pose.popPose();
        return flags;
    }

    // ------------------------------------------------------------------ Pass 1: Steampunk Vacuum Rig (Concept 2C)

    private static void renderEquipment(VertexConsumer vc, PoseStack pose, int light, float time, float suction,
                                        float pumpPhase, float portalPhase) {
        PoseStack.Pose root = pose.last();
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite walnut = sprite(WALNUT);
        TextureAtlasSprite dark = sprite(DARK);
        TextureAtlasSprite ice = sprite(ICE);
        TextureAtlasSprite copper = sprite(COPPER);
        TextureAtlasSprite white = sprite(WHITE);
        TextureAtlasSprite coil = sprite(CRYO_COIL);

        float lean = 7.0f + 4.5f * suction;
        pose.pushPose();
        pose.translate(0f, 5.2f * PIXEL, 0f);
        pose.mulPose(Axis.XP.rotationDegrees(lean));
        pose.translate(0f, -5.2f * PIXEL, 0f);
        PoseStack.Pose bp = pose.last();

        // 1. Leather shoulder straps & polished brass chest buckles
        for (float side : new float[]{-1f, 1f}) {
            float sx0 = side < 0 ? -3.4f : 2.3f;
            float sx1 = side < 0 ? -2.3f : 3.4f;
            box(vc, bp, sx0, 10.7f, -3.2f, sx1, 11.7f, 2.9f, walnut, LEATHER_TINT, light);
            box(vc, bp, sx0, 5.4f, 2.3f, sx1, 11.1f, 3.0f, walnut, LEATHER_TINT, light);
            box(vc, bp, sx0 - 0.15f, 7.6f, 2.75f, sx1 + 0.15f, 8.7f, 3.25f, brass, BRASS_BRIGHT, light);
        }

        // 2. Dark-walnut bellows backpack housing + brass corner brackets
        box(vc, bp, -4.6f, 4.6f, -8.6f, 4.6f, 12.2f, -2.7f, walnut, OPAQUE_WHITE, light);
        box(vc, bp, -4.8f, 4.3f, -8.8f, 4.8f, 5.1f, -2.5f, dark, OPAQUE_WHITE, light);
        box(vc, bp, -4.8f, 11.7f, -8.8f, 4.8f, 12.5f, -2.5f, brass, OPAQUE_WHITE, light);
        for (float sx : new float[]{-4.85f, 3.85f}) {
            for (float sz : new float[]{-8.85f, -3.45f}) {
                box(vc, bp, sx, 4.5f, sz, sx + 1.0f, 12.3f, sz + 0.95f, brass, BRASS_BRIGHT, light);
            }
        }

        // 5 horizontal accordion bellows pleats pumping smoothly via integrated pumpPhase (zero phase jumps)
        float pump = 0.5f + 0.5f * Mth.sin(pumpPhase);
        float pleatDepth = 1.15f + 0.50f * pump * (0.4f + 0.6f * suction);
        for (int i = 0; i < 5; i++) {
            float py = 5.45f + i * 1.24f;
            box(vc, bp, -3.7f, py, -8.6f - pleatDepth, 3.7f, py + 0.72f, -8.5f, walnut, WALNUT_DARK_TINT, light);
            box(vc, bp, -3.9f, py + 0.18f, -8.7f - pleatDepth, 3.9f, py + 0.52f, -8.3f - pleatDepth, brass, BRASS_BRIGHT, light);
        }

        // 3. Twin frosted cryo-turbine coils rising from the left & right shoulders of the backpack
        float coilPulse = 0.62f + 0.24f * suction + 0.14f * Mth.sin(time * 0.20f);
        int coilTint = rgb(0.45f * coilPulse + 0.35f, 0.92f * coilPulse + 0.08f, 1.0f);
        for (float side : new float[]{-1f, 1f}) {
            float cx = side * 3.75f;
            float cz = -5.6f;
            box(vc, bp, cx - 1.55f, 12.2f, cz - 1.55f, cx + 1.55f, 13.15f, cz + 1.55f, brass, BRASS_BRIGHT, light);
            box(vc, bp, cx - 1.15f, 13.15f, cz - 1.15f, cx + 1.15f, 16.55f, cz + 1.15f, coil, coilTint, LightCoordsUtil.FULL_BRIGHT);
            for (float ry : new float[]{13.85f, 14.85f, 15.85f}) {
                box(vc, bp, cx - 1.32f, ry, cz - 1.32f, cx + 1.32f, ry + 0.36f, cz + 1.32f, dark, OPAQUE_WHITE, light);
            }
            box(vc, bp, cx - 1.52f, 16.45f, cz - 1.52f, cx + 1.52f, 17.25f, cz + 1.52f, ice, OPAQUE_WHITE, light);
            box(vc, bp, cx - 1.48f, 15.1f, cz - 0.35f, cx - 1.15f, 16.5f, cz + 0.25f, ice, OPAQUE_WHITE, light);
            box(vc, bp, cx + 1.15f, 15.4f, cz - 0.25f, cx + 1.48f, 16.5f, cz + 0.35f, ice, OPAQUE_WHITE, light);
            box(vc, bp, cx - 0.30f, 15.2f, cz + 1.15f, cx + 0.30f, 16.5f, cz + 1.48f, ice, OPAQUE_WHITE, light);
            box(vc, bp, cx - 0.25f, 15.5f, cz - 1.48f, cx + 0.25f, 16.5f, cz - 1.15f, ice, OPAQUE_WHITE, light);
            box(vc, bp, cx - 0.85f, 17.25f, cz - 0.85f, cx + 0.85f, 17.85f, cz + 0.85f, brass, BRASS_BRIGHT, light);
            box(vc, bp, cx - 0.50f, 17.85f, cz - 0.50f, cx + 0.50f, 18.45f, cz + 0.50f, brass, OPAQUE_WHITE, light);
        }

        // 4. Center top miniature octagonal brass gimbaled Telegraph portal-mirror
        renderBackpackMirror(vc, pose, brass, light, time, suction, portalPhase);

        pose.popPose();

        // 5. Curved segmented ribbed copper hose from backpack bottom-right (-X) to intake scoop right collar
        renderCopperHose(vc, pose, copper, brass, light, time, suction);

        // 6. Wide rectangular flared brass intake scoop & T-bar handlebar gripped by both hands
        renderIntakeScoop(vc, root, walnut, brass, dark, white, light, time, suction);
    }

    private static void renderBackpackMirror(VertexConsumer vc, PoseStack pose, TextureAtlasSprite brass,
                                             int light, float time, float suction, float portalPhase) {
        TextureAtlasSprite portalSprite = sprite(MIRROR_PORTAL);
        TextureAtlasSprite runeSprite = sprite(GIMBAL_RUNES);

        pose.pushPose();
        pose.translate(0f, 18.0f * PIXEL, -5.8f * PIXEL);
        float tilt = -18f + 3f * Mth.sin(time * 0.10f) - 3f * suction;
        pose.mulPose(Axis.XP.rotationDegrees(tilt));
        pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(time * 0.08f) * 8f));

        PoseStack.Pose mp = pose.last();
        box(vc, mp, -1.35f, -5.4f, -0.75f, 1.35f, -4.5f, 0.75f, brass, BRASS_BRIGHT, light);
        box(vc, mp, -0.55f, -4.6f, -0.55f, 0.55f, -3.6f, 0.55f, brass, OPAQUE_WHITE, light);
        limb(vc, pose, -0.5f, -3.9f, 0f, -4.0f, -0.2f, 0f, 0.58f, BRASS, light);
        limb(vc, pose, 0.5f, -3.9f, 0f, 4.0f, -0.2f, 0f, 0.58f, BRASS, light);
        box(vc, mp, -4.35f, -0.45f, -0.45f, -3.65f, 0.45f, 0.45f, brass, BRASS_BRIGHT, light);
        box(vc, mp, 3.65f, -0.45f, -0.45f, 4.35f, 0.45f, 0.45f, brass, BRASS_BRIGHT, light);

        for (int i = 0; i < 8; i++) {
            float tz = (i % 2 == 0) ? 0.48f : 0.44f;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 45f));
            box(vc, pose.last(), -1.62f, 3.35f, -tz, 1.62f, 3.96f, tz, brass, BRASS_BRIGHT, light);
            pose.popPose();
        }

        int runeTint = rgb(0.76f + 0.24f * suction, 0.88f + 0.12f * suction, 1.0f);
        doubleSidedSpriteQuad(vc, mp, 3.35f, 0.30f, runeSprite, runeTint, LightCoordsUtil.FULL_BRIGHT);

        int portalTint = rgb(0.86f + 0.14f * suction, 0.90f + 0.10f * suction, 1.0f);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(portalPhase));
        doubleSidedSpriteQuad(vc, pose.last(), 2.85f, 0.18f, portalSprite, portalTint, LightCoordsUtil.FULL_BRIGHT);
        pose.popPose();

        pose.popPose();
    }

    private static void renderCopperHose(VertexConsumer vc, PoseStack pose, TextureAtlasSprite copper,
                                         TextureAtlasSprite brass, int light, float time, float suction) {
        float p0x = -4.6f, p0y = 5.8f, p0z = -5.0f;
        float p1x = -8.2f, p1y = 4.2f, p1z = 1.0f;
        float p2x = -5.8f, p2y = 6.5f, p2z = 7.0f;
        int segs = 11;
        float sway = Mth.sin(time * 0.16f) * (0.16f + 0.18f * suction);
        for (int i = 0; i <= segs; i++) {
            float t = i / (float) segs;
            float u = 1f - t;
            float x = u * u * p0x + 2f * u * t * (p1x - sway) + t * t * p2x;
            float y = u * u * p0y + 2f * u * t * p1y + t * t * p2y;
            float z = u * u * p0z + 2f * u * t * p1z + t * t * p2z;
            boolean isRib = (i % 2 == 0);
            float r = (i == 0 || i == segs) ? 1.15f : (isRib ? 0.96f : 0.82f);
            TextureAtlasSprite spr = (i == 0 || i == segs) ? brass : (isRib ? copper : brass);
            int tint = (i == 0 || i == segs) ? BRASS_BRIGHT : (isRib ? OPAQUE_WHITE : 0xFFCFA260);
            box(vc, pose.last(), x - r, y - r, z - r, x + r, y + r, z + r, spr, tint, light);
        }
    }

    private static void renderIntakeScoop(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite walnut,
                                          TextureAtlasSprite brass, TextureAtlasSprite dark, TextureAtlasSprite white,
                                          int light, float time, float suction) {
        box(vc, p, -5.0f, 5.1f, 5.4f, 5.0f, 8.7f, 8.6f, walnut, OPAQUE_WHITE, light);
        box(vc, p, -5.2f, 5.0f, 5.3f, 5.2f, 5.6f, 8.45f, brass, OPAQUE_WHITE, light);
        box(vc, p, -5.2f, 8.3f, 5.3f, 5.2f, 8.9f, 8.45f, brass, BRASS_BRIGHT, light);
        box(vc, p, -6.1f, 5.5f, 6.0f, -4.9f, 7.6f, 8.1f, brass, BRASS_BRIGHT, light);

        box(vc, p, -7.2f, 8.9f, 8.5f, 7.2f, 9.75f, 12.3f, brass, BRASS_BRIGHT, light);
        box(vc, p, -7.2f, 4.15f, 8.5f, 7.2f, 5.0f, 12.3f, brass, OPAQUE_WHITE, light);
        box(vc, p, -7.2f, 5.0f, 8.5f, -6.35f, 8.9f, 12.3f, brass, BRASS_BRIGHT, light);
        box(vc, p, 6.35f, 5.0f, 8.5f, 7.2f, 8.9f, 12.3f, brass, BRASS_BRIGHT, light);
        box(vc, p, -7.35f, 5.4f, 8.8f, -6.95f, 8.5f, 11.4f, walnut, OPAQUE_WHITE, light);
        box(vc, p, 6.95f, 5.4f, 8.8f, 7.35f, 8.5f, 11.4f, walnut, OPAQUE_WHITE, light);
        box(vc, p, -6.35f, 5.0f, 8.45f, 6.35f, 8.9f, 9.0f, dark, OPAQUE_WHITE, light);

        float glow = 0.65f + 0.25f * suction + 0.10f * Mth.sin(time * 0.28f);
        int mouthTint = rgb(0.28f + 0.42f * suction, 0.92f * glow + 0.08f, 1.0f);
        box(vc, p, -6.15f, 5.15f, 8.95f, 6.15f, 8.75f, 9.35f, white, mouthTint, LightCoordsUtil.FULL_BRIGHT);

        box(vc, p, -1.0f, 8.8f, 6.4f, 1.0f, 10.3f, 7.8f, brass, BRASS_BRIGHT, light);
        box(vc, p, -5.2f, 9.85f, 6.65f, 5.2f, 10.75f, 7.55f, walnut, LEATHER_TINT, light);
        box(vc, p, -5.5f, 9.75f, 6.55f, -4.7f, 10.85f, 7.65f, brass, BRASS_BRIGHT, light);
        box(vc, p, 4.7f, 9.75f, 6.55f, 5.5f, 10.85f, 7.65f, brass, BRASS_BRIGHT, light);
    }

    // ------------------------------------------------------------------ Pass 2: Spectral Copper Golem & Tornado Funnel

    private static void renderSpectralBody(VertexConsumer vc, PoseStack pose, float time, float suction) {
        TextureAtlasSprite weathered = sprite(WEATHERED_COPPER);
        TextureAtlasSprite exposed = sprite(EXPOSED_COPPER);
        TextureAtlasSprite white = sprite(WHITE);

        float pulse = 0.85f + 0.15f * Mth.sin(time * 0.20f);
        int alpha = Math.clamp(Math.round((0.68f + 0.10f * suction) * 255f), 140, 225);
        int bodyTint = (alpha << 24) | (SPECTRAL_COPPER & 0x00FFFFFF);
        int patchTint = (alpha << 24) | (SPECTRAL_PATCH & 0x00FFFFFF);
        int edgeTint = (Math.min(255, alpha + 32) << 24) | (SPECTRAL_EDGE & 0x00FFFFFF);

        float lean = 7.0f + 4.5f * suction;
        float legSwing = Mth.sin(time * 0.14f) * (6.5f + 3.5f * suction);

        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? -1f : 1f;
            pose.pushPose();
            pose.translate(side * 1.9f * PIXEL, 5.2f * PIXEL, 0f);
            pose.mulPose(Axis.XP.rotationDegrees(side * legSwing));
            PoseStack.Pose lp = pose.last();
            box(vc, lp, -1.55f, -5.0f, -1.65f, 1.55f, 0.2f, 1.65f, weathered, bodyTint, LightCoordsUtil.FULL_BRIGHT);
            box(vc, lp, -1.62f, -5.05f, -1.72f, 1.62f, -3.9f, 1.72f, white, edgeTint, LightCoordsUtil.FULL_BRIGHT);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(0f, 5.2f * PIXEL, 0f);
        pose.mulPose(Axis.XP.rotationDegrees(lean));
        pose.translate(0f, -5.2f * PIXEL, 0f);
        PoseStack.Pose bp = pose.last();

        box(vc, bp, -3.75f, 5.1f, -2.5f, 3.75f, 11.2f, 2.5f, weathered, bodyTint, LightCoordsUtil.FULL_BRIGHT);
        box(vc, bp, -2.2f, 6.2f, 2.35f, 2.2f, 10.0f, 2.65f, exposed, patchTint, LightCoordsUtil.FULL_BRIGHT);

        pose.pushPose();
        pose.translate(0f, 11.6f * PIXEL, 0.4f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(-4.0f + 1.8f * suction));
        pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(time * 0.08f) * 4.5f));
        PoseStack.Pose hp = pose.last();
        box(vc, hp, -3.85f, 0.0f, -3.6f, 3.85f, 4.85f, 3.85f, weathered, bodyTint, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, -3.6f, 3.6f, -3.4f, 3.6f, 4.95f, 3.6f, exposed, patchTint, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, -0.95f, -0.65f, 3.75f, 0.95f, 2.05f, 5.35f, exposed, patchTint, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, -2.85f, 1.45f, 3.75f, -0.95f, 3.15f, 3.98f, white, SOCKET_DARK, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, 0.95f, 1.45f, 3.75f, 2.85f, 3.15f, 3.98f, white, SOCKET_DARK, LightCoordsUtil.FULL_BRIGHT);
        int eyeGlow = (0xFF << 24) | ((int) (0x68 * pulse) << 16) | ((int) (0xFA * pulse) << 8) | 0xFF;
        box(vc, hp, -2.55f, 1.75f, 3.92f, -1.25f, 2.85f, 4.08f, white, eyeGlow, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, 1.25f, 1.75f, 3.92f, 2.55f, 2.85f, 4.08f, white, EYE_CYAN, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, -0.65f, 4.85f, -0.65f, 0.65f, 6.45f, 0.65f, weathered, bodyTint, LightCoordsUtil.FULL_BRIGHT);
        box(vc, hp, -1.05f, 6.45f, -1.05f, 1.05f, 7.85f, 1.05f, white, edgeTint, LightCoordsUtil.FULL_BRIGHT);
        pose.popPose();

        for (float side : new float[]{-1f, 1f}) {
            pose.pushPose();
            pose.translate(side * 4.55f * PIXEL, 10.1f * PIXEL, 0.2f * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(-side * 12f));
            pose.mulPose(Axis.XP.rotationDegrees(88f - lean));
            PoseStack.Pose ap = pose.last();
            box(vc, ap, -1.35f, -0.9f, -1.45f, 1.35f, 6.8f, 1.45f, weathered, bodyTint, LightCoordsUtil.FULL_BRIGHT);
            box(vc, ap, -1.45f, 4.2f, -1.55f, 1.45f, 5.5f, 1.55f, exposed, patchTint, LightCoordsUtil.FULL_BRIGHT);
            box(vc, ap, -1.48f, 5.8f, -1.58f, 1.48f, 7.3f, 1.58f, white, edgeTint, LightCoordsUtil.FULL_BRIGHT);
            pose.popPose();
        }

        for (int c = 0; c < 2; c++) {
            float cx = (c == 0 ? -3.75f : 3.75f);
            float phase = ((time * 0.045f + c * 0.5f) % 1.0f);
            float wy = 18.6f + phase * 3.8f;
            float wa = Mth.sin(phase * Mth.PI) * (0.35f + 0.30f * suction);
            int wCol = (Math.clamp(Math.round(wa * 255f), 0, 255) << 24) | 0x6CF6FF;
            float wr = 0.45f + phase * 0.45f;
            float wx = cx + Mth.sin(time * 0.14f + c * 2f) * 0.4f;
            box(vc, bp, wx - wr, wy - wr, -5.6f - wr, wx + wr, wy + wr, -5.6f + wr, white, wCol, LightCoordsUtil.FULL_BRIGHT);
        }

        pose.popPose();
    }

    /**
     * Renders a phase-continuous 3D tornado / whirlpool funnel anchored directly inside the handheld brass scoop mouth
     * ({@code Z = 9.4 -> 28.5 px, Y = 6.95 px}): helical streamlines, concentric spinning whirlpool rings, and
     * inward-spiraling frost/aether motes.
     */
    private static void renderVortexRibbons(VertexConsumer vc, PoseStack pose, float vortexPhase, float suction) {
        TextureAtlasSprite white = sprite(WHITE);
        PoseStack.Pose p = pose.last();
        float u0 = white.getU0(), u1 = white.getU1(), v0 = white.getV0(), v1 = white.getV1();

        float intensity = 0.22f + 0.78f * suction;
        float zNear = 9.4f;
        float zFar = 20.5f + 8.0f * suction;
        float rNear = 1.65f;
        float rFar = 5.4f + 3.4f * suction;

        // 1. 8 helical tornado streamlines twisting smoothly down the flared funnel throat
        int ribbonCount = 8;
        int steps = 14;
        for (int r = 0; r < ribbonCount; r++) {
            float phaseOffset = r * (Mth.TWO_PI / ribbonCount);
            int rgbHex = (r & 1) == 0 ? 0x3EF6FF : 0xA6FFFF;
            for (int s = 0; s < steps; s++) {
                float t0 = s / (float) steps;
                float t1 = (s + 1) / (float) steps;
                float z0 = Mth.lerp(t0, zNear, zFar);
                float z1 = Mth.lerp(t1, zNear, zFar);

                float rad0 = Mth.lerp((float) Math.pow(t0, 1.22), rNear, rFar);
                float rad1 = Mth.lerp((float) Math.pow(t1, 1.22), rNear, rFar);

                float ang0 = vortexPhase + phaseOffset - t0 * 5.6f;
                float ang1 = vortexPhase + phaseOffset - t1 * 5.6f;

                float x0 = Mth.cos(ang0) * rad0;
                float y0 = 6.95f + Mth.sin(ang0) * rad0 * 0.74f;
                float x1 = Mth.cos(ang1) * rad1;
                float y1 = 6.95f + Mth.sin(ang1) * rad1 * 0.74f;

                float fade = Mth.sin(t0 * Mth.PI) * intensity;
                if (fade <= 0.02f) {
                    continue;
                }
                int a = Math.clamp(Math.round(fade * 210f), 0, 230);
                int col = (a << 24) | rgbHex;
                float w = (0.38f + 0.26f * suction) * (1.0f - 0.25f * t0);

                quad(vc, p, x0 - w, y0 - w, z0, x1 - w, y1 - w, z1, x1 + w, y1 + w, z1, x0 + w, y0 + w, z0,
                        u0, v0, u1, v1, col, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
                quad(vc, p, x0 + w, y0 + w, z0, x1 + w, y1 + w, z1, x1 - w, y1 - w, z1, x0 - w, y0 - w, z0,
                        u0, v0, u1, v1, col, LightCoordsUtil.FULL_BRIGHT, 0, -1, 0);
            }
        }

        if (suction <= 0.04f) {
            return;
        }

        // 2. 3 concentric spinning whirlpool eddy rings right in front of the handheld scoop mouth
        float[] ringT = {0.24f, 0.54f, 0.84f};
        int ringSegs = 12;
        for (int k = 0; k < ringT.length; k++) {
            float t = ringT[k];
            float rz = Mth.lerp(t, zNear, zFar);
            float rad = Mth.lerp((float) Math.pow(t, 1.22), rNear, rFar);
            float ringSpin = vortexPhase * (1.35f - 0.18f * k) + k * 1.7f;
            float w = 0.28f + 0.16f * suction;
            for (int s = 0; s < ringSegs; s++) {
                float a0 = ringSpin + (s / (float) ringSegs) * Mth.TWO_PI;
                float a1 = ringSpin + ((s + 1) / (float) ringSegs) * Mth.TWO_PI;
                float wave = 0.45f + 0.55f * Mth.sin(a0 * 2f - vortexPhase * 1.4f);
                int alpha = Math.clamp(Math.round(suction * wave * (1.05f - 0.45f * t) * 185f), 0, 215);
                if (alpha <= 6) {
                    continue;
                }
                int col = (alpha << 24) | ((k == 1) ? 0xB8FFFF : 0x56F8FF);
                float x0 = Mth.cos(a0) * rad;
                float y0 = 6.95f + Mth.sin(a0) * rad * 0.74f;
                float x1 = Mth.cos(a1) * rad;
                float y1 = 6.95f + Mth.sin(a1) * rad * 0.74f;

                quad(vc, p, x0, y0 - w, rz - w, x1, y1 - w, rz - w, x1, y1 + w, rz + w, x0, y0 + w, rz + w,
                        u0, v0, u1, v1, col, LightCoordsUtil.FULL_BRIGHT, 0, 0, 1);
                quad(vc, p, x0, y0 + w, rz + w, x1, y1 + w, rz + w, x1, y1 - w, rz - w, x0, y0 - w, rz - w,
                        u0, v0, u1, v1, col, LightCoordsUtil.FULL_BRIGHT, 0, 0, -1);
            }
        }

        // 3. 10 inward-spiraling cryo-aether motes continuously drawn down into the brass vacuum throat
        int moteCount = 10;
        for (int m = 0; m < moteCount; m++) {
            float cycle = ((vortexPhase * 0.11f + m / (float) moteCount) % 1.0f);
            if (cycle < 0f) {
                cycle += 1.0f;
            }
            float t = 1.0f - cycle;
            float mz = Mth.lerp(t, zNear + 0.3f, zFar);
            float mRad = Mth.lerp((float) Math.pow(t, 1.22), 0.7f, rFar * 0.96f);
            float mAng = vortexPhase * 1.45f + m * 2.39996f + (1.0f - t) * 6.5f;
            float mx = Mth.cos(mAng) * mRad;
            float my = 6.95f + Mth.sin(mAng) * mRad * 0.74f;
            float mr = (0.30f + 0.22f * t) * (0.65f + 0.35f * suction);
            int ma = Math.clamp(Math.round(Mth.sin(cycle * Mth.PI) * suction * 235f), 0, 245);
            if (ma <= 8) {
                continue;
            }
            int mCol = (ma << 24) | ((m & 1) == 0 ? 0xC8FFFF : 0x58F6FF);
            box(vc, p, mx - mr, my - mr, mz - mr, mx + mr, my + mr, mz + mr, white, mCol, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private static void doubleSidedSpriteQuad(VertexConsumer vc, PoseStack.Pose p, float halfSize, float zOffset,
                                              TextureAtlasSprite s, int color, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        quad(vc, p, -halfSize, -halfSize, zOffset, halfSize, -halfSize, zOffset,
                halfSize, halfSize, zOffset, -halfSize, halfSize, zOffset, u0, v0, u1, v1, color, light, 0, 0, 1);
        quad(vc, p, halfSize, -halfSize, -zOffset, -halfSize, -halfSize, -zOffset,
                -halfSize, halfSize, -zOffset, halfSize, halfSize, -zOffset, u0, v0, u1, v1, color, light, 0, 0, -1);
    }
}
