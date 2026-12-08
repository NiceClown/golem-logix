package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * 15-second through-wall Cryo-Beacon Ping renderer: renders a pulsing cryo-cyan &amp; warm-brass double 3D bounding
 * box with animated corner brackets and a camera-facing walnut-and-brass floating label plaque visible through walls.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class WorldPingRenderer {
    public static final int DURATION_TICKS = WorldPingTracker.DURATION_TICKS;
    public static final int MAX_PINGS = WorldPingTracker.MAX_PINGS;
    private static final int FADE_TICKS = 40;

    private static final WorldPingTracker<ResourceKey<Level>, GlobalPos, Component> TRACKER = new WorldPingTracker<>();

    private WorldPingRenderer() {
    }

    /** Adds or refreshes a 15-second ping for {@code pos} in the player's current dimension. */
    public static void pingBlock(BlockPos pos, Component label, boolean keepScreenOpen) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || pos == null) {
            return;
        }
        Component safeLabel = label.getString().isEmpty()
                ? Component.translatable("block.golem_logix.pattern_provider") : label;
        GlobalPos gp = GlobalPos.of(level.dimension(), pos.immutable());
        TRACKER.add(level.dimension(), gp, safeLabel, level.getGameTime());

        int dist = Math.round((float) Math.sqrt(player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)));
        mc.gui.setOverlayMessage(
                Component.translatable("gui.golem_logix.ping.highlighted", safeLabel, pos.getX(), pos.getY(), pos.getZ(), dist),
                false);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.35f, 0.45f));
        if (!keepScreenOpen) {
            mc.setScreen(null);
        }
    }

    /** Whether {@code pos} currently has an active ping in the client's dimension. */
    public static boolean isPinged(@Nullable BlockPos pos) {
        if (pos == null) {
            return false;
        }
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && TRACKER.contains(GlobalPos.of(level.dimension(), pos));
    }

    public static void clientTick(ClientLevel level) {
        TRACKER.tick(level.dimension(), level.getGameTime());
    }

    public static void clear() {
        TRACKER.clear();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            clientTick(level);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            TRACKER.clear();
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || TRACKER.size() == 0) {
            return;
        }
        long gameTime = level.getGameTime();
        List<WorldPingTracker.Entry<ResourceKey<Level>, GlobalPos, Component>> active = TRACKER.snapshot(level.dimension(), gameTime);
        if (active.isEmpty()) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = (gameTime % 72000L) + partialTick;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        // Sort farthest to nearest so closer beacons and plaques overlay cleanly
        active.sort(Comparator.comparingDouble((WorldPingTracker.Entry<ResourceKey<Level>, GlobalPos, Component> e) ->
                cam.distanceToSqr(e.key().pos().getX() + 0.5, e.key().pos().getY() + 0.5, e.key().pos().getZ() + 0.5)).reversed());

        // Pass 1: 3D through-wall cryo-cyan & warm-brass double boxes + animated corner brackets
        VertexConsumer quadVc = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        for (var entry : active) {
            BlockPos bp = entry.key().pos();
            float fade = fadeFactor(entry, gameTime, partialTick);
            if (fade <= 0.01f) {
                continue;
            }
            float dist = (float) cam.distanceTo(new Vec3(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5));
            float phase = (bp.getX() * 0.37f + bp.getY() * 0.53f + bp.getZ() * 0.29f);
            float pulse = 0.5f + 0.5f * Mth.sin(time * 0.24f + phase);

            pose.pushPose();
            pose.translate(bp.getX() - cam.x, bp.getY() - cam.y, bp.getZ() - cam.z);
            Matrix4f m = pose.last().pose();

            // Subtle translucent cryo core aura
            int auraColor = withAlpha(GolemGui.CYAN, (0.09f + 0.06f * pulse) * fade);
            drawCuboid(quadVc, m, -0.004f, -0.004f, -0.004f, 1.004f, 1.004f, 1.004f, auraColor);

            // Inner cryo-cyan wireframe box
            float t = Mth.clamp(0.016f + dist * 0.0011f, 0.016f, 0.060f);
            int cyanColor = withAlpha(pulse > 0.65f ? GolemGui.CYAN_CORE : GolemGui.CYAN, (0.82f + 0.16f * pulse) * fade);
            drawWireframeBox(quadVc, m, -0.012f, -0.012f, -0.012f, 1.012f, 1.012f, 1.012f, t, cyanColor);

            // Outer warm-brass pulsing wireframe box
            float expand = 0.055f + 0.022f * pulse;
            int brassColor = withAlpha(pulse > 0.5f ? GolemGui.BRASS_L : GolemGui.BRASS, (0.72f + 0.20f * pulse) * fade);
            drawWireframeBox(quadVc, m, -expand, -expand, -expand, 1f + expand, 1f + expand, 1f + expand, t * 0.85f, brassColor);

            // Animated corner brackets on all 8 corners
            float brkExpand = expand + 0.018f + 0.022f * pulse;
            int cornerColor = withAlpha(GolemGui.CYAN_CORE, (0.88f + 0.12f * pulse) * fade);
            drawCornerBrackets(quadVc, m, -brkExpand, -brkExpand, -brkExpand, 1f + brkExpand, 1f + brkExpand, 1f + brkExpand,
                    0.22f, t * 1.15f, cornerColor);

            pose.popPose();
        }
        buffers.endBatch(RenderType.textBackgroundSeeThrough());

        // Pass 2: Floating camera-facing walnut-and-brass label plaques above each pinged block
        Font font = mc.font;
        for (var entry : active) {
            BlockPos bp = entry.key().pos();
            float fade = fadeFactor(entry, gameTime, partialTick);
            if (fade <= 0.01f) {
                continue;
            }
            float dist = (float) cam.distanceTo(new Vec3(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5));
            int distMeters = Math.round(dist);
            float bob = Mth.sin(time * 0.12f + (bp.getX() + bp.getZ()) * 0.5f) * 0.05f;

            Component tagText = Component.translatable("gui.golem_logix.ping.tag", entry.label(), distMeters);
            int tw = font.width(tagText);
            float padX = 5f, padY = 3f;
            float x0 = -tw / 2f - padX;
            float x1 = tw / 2f + padX;
            float y0 = -4f - padY;
            float y1 = 5f + padY;

            pose.pushPose();
            pose.translate(bp.getX() + 0.5 - cam.x, bp.getY() + 1.42 + bob - cam.y, bp.getZ() + 0.5 - cam.z);
            pose.mulPose(event.getCamera().rotation());
            float scale = Mth.clamp(0.021f + dist * 0.0020f, 0.022f, 0.145f);
            pose.scale(scale, -scale, scale);

            Matrix4f pm = pose.last().pose();
            VertexConsumer bg = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
            // Outer brass frame (farthest back along camera -Z; +Z points toward viewer)
            drawDoubleSidedQuad(bg, pm, x0 - 1.2f, y0 - 1.2f, x1 + 1.2f, y1 + 1.2f, -0.02f, withAlpha(GolemGui.BRASS, 0.94f * fade));
            // Dark walnut body
            drawDoubleSidedQuad(bg, pm, x0, y0, x1, y1, -0.01f, withAlpha(GolemGui.WOOD_DARK, 0.92f * fade));
            // Inner brass highlight bar along top edge
            drawDoubleSidedQuad(bg, pm, x0, y0, x1, y0 + 0.8f, -0.005f, withAlpha(GolemGui.BRASS_L, 0.88f * fade));
            // Glowing cyan corner accents on plaque
            drawDoubleSidedQuad(bg, pm, x0, y0, x0 + 2.2f, y0 + 2.2f, -0.002f, withAlpha(GolemGui.CYAN_CORE, 0.96f * fade));
            drawDoubleSidedQuad(bg, pm, x1 - 2.2f, y0, x1, y0 + 2.2f, -0.002f, withAlpha(GolemGui.CYAN_CORE, 0.96f * fade));
            buffers.endBatch(RenderType.textBackgroundSeeThrough());

            int textColor = withAlpha(GolemGui.CYAN_CORE, fade);
            font.drawInBatch(tagText, -tw / 2f, -4f, textColor, false, pm, buffers,
                    Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
            buffers.endBatch();

            pose.popPose();
        }
    }

    private static float fadeFactor(WorldPingTracker.Entry<?, ?, ?> entry, long gameTime, float partialTick) {
        float remaining = (entry.expiresTick() - gameTime) - partialTick;
        if (remaining <= 0f) {
            return 0f;
        }
        return remaining < FADE_TICKS ? Mth.clamp(remaining / FADE_TICKS, 0f, 1f) : 1f;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.clamp(Math.round(alpha * 255f), 0, 255);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    /** Draws the 12 edges of a 3D bounding box as crisp volumetric cuboids of half-width {@code r}. */
    private static void drawWireframeBox(VertexConsumer vc, Matrix4f m,
                                         float x0, float y0, float z0, float x1, float y1, float z1,
                                         float r, int argb) {
        drawCuboid(vc, m, x0 - r, y0 - r, z0 - r, x1 + r, y0 + r, z0 + r, argb);
        drawCuboid(vc, m, x0 - r, y1 - r, z0 - r, x1 + r, y1 + r, z0 + r, argb);
        drawCuboid(vc, m, x0 - r, y0 - r, z1 - r, x1 + r, y0 + r, z1 + r, argb);
        drawCuboid(vc, m, x0 - r, y1 - r, z1 - r, x1 + r, y1 + r, z1 + r, argb);
        drawCuboid(vc, m, x0 - r, y0 + r, z0 - r, x0 + r, y1 - r, z0 + r, argb);
        drawCuboid(vc, m, x1 - r, y0 + r, z0 - r, x1 + r, y1 - r, z0 + r, argb);
        drawCuboid(vc, m, x0 - r, y0 + r, z1 - r, x0 + r, y1 - r, z1 + r, argb);
        drawCuboid(vc, m, x1 - r, y0 + r, z1 - r, x1 + r, y1 - r, z1 + r, argb);
        drawCuboid(vc, m, x0 - r, y0 - r, z0 + r, x0 + r, y0 + r, z1 - r, argb);
        drawCuboid(vc, m, x1 - r, y0 - r, z0 + r, x1 + r, y0 + r, z1 - r, argb);
        drawCuboid(vc, m, x0 - r, y1 - r, z0 + r, x0 + r, y1 + r, z1 - r, argb);
        drawCuboid(vc, m, x1 - r, y1 - r, z0 + r, x1 + r, y1 + r, z1 - r, argb);
    }

    /** Draws 8 tri-axial corner brackets around a 3D box. */
    private static void drawCornerBrackets(VertexConsumer vc, Matrix4f m,
                                           float x0, float y0, float z0, float x1, float y1, float z1,
                                           float len, float r, int argb) {
        float[] xs = {x0, x1};
        float[] ys = {y0, y1};
        float[] zs = {z0, z1};
        for (int xi = 0; xi < 2; xi++) {
            float sx = xi == 0 ? 1f : -1f;
            float cx = xs[xi];
            for (int yi = 0; yi < 2; yi++) {
                float sy = yi == 0 ? 1f : -1f;
                float cy = ys[yi];
                for (int zi = 0; zi < 2; zi++) {
                    float sz = zi == 0 ? 1f : -1f;
                    float cz = zs[zi];
                    float ex = cx + sx * len;
                    float ey = cy + sy * len;
                    float ez = cz + sz * len;
                    drawCuboid(vc, m, Math.min(cx, ex) - r, cy - r, cz - r, Math.max(cx, ex) + r, cy + r, cz + r, argb);
                    drawCuboid(vc, m, cx - r, Math.min(cy, ey) - r, cz - r, cx + r, Math.max(cy, ey) + r, cz + r, argb);
                    drawCuboid(vc, m, cx - r, cy - r, Math.min(cz, ez) - r, cx + r, cy + r, Math.max(cz, ez) + r, argb);
                }
            }
        }
    }

    /** Emits a 6-face colored cuboid in POSITION_COLOR_LIGHTMAP format (full bright). */
    private static void drawCuboid(VertexConsumer vc, Matrix4f m,
                                   float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
        int light = LightTexture.FULL_BRIGHT;
        emitQuad(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, argb, light);
        emitQuad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, argb, light);
        emitQuad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, argb, light);
        emitQuad(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, argb, light);
        emitQuad(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, argb, light);
        emitQuad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, argb, light);
    }

    private static void drawDoubleSidedQuad(VertexConsumer vc, Matrix4f m,
                                            float x0, float y0, float x1, float y1, float z, int argb) {
        int light = LightTexture.FULL_BRIGHT;
        emitQuad(vc, m, x0, y0, z, x0, y1, z, x1, y1, z, x1, y0, z, argb, light);
        emitQuad(vc, m, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, argb, light);
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f m,
                                 float ax, float ay, float az,
                                 float bx, float by, float bz,
                                 float cx, float cy, float cz,
                                 float dx, float dy, float dz,
                                 int argb, int light) {
        vc.addVertex(m, ax, ay, az).setColor(argb).setLight(light);
        vc.addVertex(m, bx, by, bz).setColor(argb).setLight(light);
        vc.addVertex(m, cx, cy, cz).setColor(argb).setLight(light);
        vc.addVertex(m, dx, dy, dz).setColor(argb).setLight(light);
    }

    /** Utility to draw a compact brass reticle Ping button in 2D GUI screens. */
    public static void drawPingButton(GuiGraphics g, int x, int y, int size,
                                      boolean hovered, boolean activePing) {
        int edge = hovered ? GolemGui.CYAN : activePing ? GolemGui.CYAN_DARK : GolemGui.BRASS;
        int fill = hovered ? GolemGui.WOOD_LIGHT : GolemGui.WOOD;
        int reticle = hovered ? GolemGui.CYAN_CORE : activePing ? GolemGui.CYAN : GolemGui.BRASS_L;
        g.fill(x, y, x + size, y + size, GolemGui.WOOD_DARK);
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, edge);
        g.fill(x + 2, y + 2, x + size - 2, y + size - 2, fill);
        int cx = x + size / 2;
        int cy = y + size / 2;
        g.fill(cx - 3, cy, cx - 1, cy + 1, reticle);
        g.fill(cx + 2, cy, cx + 4, cy + 1, reticle);
        g.fill(cx, cy - 3, cx + 1, cy - 1, reticle);
        g.fill(cx, cy + 2, cx + 1, cy + 4, reticle);
        g.fill(cx, cy, cx + 1, cy + 1, hovered || activePing ? GolemGui.CYAN_CORE : GolemGui.CYAN);
    }
}
