package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.BlockQuads;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Powered Atlas Core renderer:
 * <ul>
 * <li>16x16 openwork aged-brass lantern cage and tiered crystal crown (cyan on Atlas Core, verdant on Overgrown Atlas Core).</li>
 * <li>Copper golems running along inclined orbits around the crystal (three orbits on a formed array, one on a starter tower).</li>
 * <li>On a formed array: four mini golems ferrying barrel crates around the top casing ring, plus glowing purple glyphs
 * drifting across all five exposed faces of the multiblock.</li>
 * </ul>
 */
public class AtlasCoreRenderer extends LegacyBer<AtlasCoreBlockEntity> {
    private static final Identifier GLYPH = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/atlas_glyph.png");
    private static final Identifier CORE_CRYSTAL = PixelMesh.modBlock("ap16_crystal_cyan");
    private static final Identifier OVERGROWN_CRYSTAL = PixelMesh.modBlock("ap16_overgrown_crystal");
    private static final Identifier RIM_BRASS = PixelMesh.modBlock("ap16_brass");
    private static final Identifier RIM_IRON = PixelMesh.modBlock("ap16_iron");
    private static final int WHITE = 0xFFFFFFFF;

    private static final int ORBITS = 3;
    /** Orbit centre: crystal protruding above the ring and openwork lantern cage (block fractions). */
    private static final float CENTER_Y = 1.28f;
    private static final float ORBIT_RADIUS = 0.62f;
    private static final float ORBIT_GOLEM_SCALE = 0.17f;

    /** Top casing ring geometry and carrier timing. */
    private static final float RING_Y = 1.0f;
    private static final float WALK_TICKS = 52f;
    private static final float PAUSE_TICKS = 30f;
    private static final int CYCLE_TICKS = 2 * (int) (WALK_TICKS + PAUSE_TICKS);
    private static final float CYCLE = CYCLE_TICKS;
    private static final float RING_GOLEM_SCALE = 0.2f;
    private static final float[][] CORNERS = {{-0.5f, -0.5f}, {1.5f, -0.5f}, {1.5f, 1.5f}, {-0.5f, 1.5f}};

    /** Plating cells on side and top faces eligible for drifting purple array glyphs. */
    private static final int[][] SIDE_CELLS = {{-1, 0}, {0, 0}, {1, 0}};
    private static final int[][] TOP_CELLS = {{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};
    private static final float GLYPH_MOVE = 40f, GLYPH_STAY = 30f, GLYPH_HALF = 0.17f;
    private static final double GOLEM_SIGHT_SQ = 32.0 * 32.0;
    private static final double BARREL_SIGHT_SQ = 40.0 * 40.0;
    private static final Direction[] GLYPH_FACES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};

    private static TextureAtlasSprite cornerBarrelsAtlasMark;
    private static BerBuffers.Baked cornerBarrelsMesh;
    private static BerBuffers.Baked crystalCrownMesh;
    private static BerBuffers.Baked overgrownCrystalCrownMesh;
    private static BerBuffers.Baked lanternCageMesh;

    private static void ensureBaked() {
        TextureAtlasSprite mark = PixelMesh.sprite(MachineParts.BRASS);
        if (cornerBarrelsMesh == null || crystalCrownMesh == null || overgrownCrystalCrownMesh == null
                || lanternCageMesh == null || cornerBarrelsAtlasMark != mark) {
            cornerBarrelsAtlasMark = mark;
            BlockState barrel = Blocks.BARREL.defaultBlockState();
            cornerBarrelsMesh = BerBuffers.bake((vc, p) -> {
                for (float[] c : CORNERS) {
                    for (int k = 0; k < 2; k++) {
                        p.pushPose();
                        p.translate(0.5f + (c[0] - 0.5f) * 0.97f, RING_Y + 0.09f + k * 0.18f, 0.5f + (c[1] - 0.5f) * 0.97f);
                        p.mulPose(Axis.YP.rotationDegrees(k * 23f + c[0] * 40f));
                        p.scale(0.18f, 0.18f, 0.18f);
                        p.translate(-0.5, -0.5, -0.5);
                        BlockQuads.draw(p.last(), vc, barrel, 0, OverlayTexture.NO_OVERLAY);
                        p.popPose();
                    }
                }
            });
            crystalCrownMesh = bakeCrystalCrown(CORE_CRYSTAL);
            overgrownCrystalCrownMesh = bakeCrystalCrown(OVERGROWN_CRYSTAL);
            lanternCageMesh = BerBuffers.bake((vc, p) -> {
                PoseStack.Pose lp = p.last();
                TextureAtlasSprite brass = PixelMesh.sprite(RIM_BRASS);
                TextureAtlasSprite iron = PixelMesh.sprite(RIM_IRON);
                // Four 1x10x1 integer-voxel aged-brass corner posts
                PixelMesh.box(vc, lp, 3f, 12f, 3f, 4f, 22f, 4f, brass, WHITE, 0);
                PixelMesh.box(vc, lp, 3f, 12f, 12f, 4f, 22f, 13f, brass, WHITE, 0);
                PixelMesh.box(vc, lp, 12f, 12f, 3f, 13f, 22f, 4f, brass, WHITE, 0);
                PixelMesh.box(vc, lp, 12f, 12f, 12f, 13f, 22f, 13f, brass, WHITE, 0);
                // Top aged-brass frame rails
                PixelMesh.box(vc, lp, 3f, 21f, 3f, 13f, 22f, 4f, brass, WHITE, 0);
                PixelMesh.box(vc, lp, 3f, 21f, 12f, 13f, 22f, 13f, brass, WHITE, 0);
                PixelMesh.box(vc, lp, 3f, 21f, 4f, 4f, 22f, 12f, brass, WHITE, 0);
                PixelMesh.box(vc, lp, 12f, 21f, 4f, 13f, 22f, 12f, brass, WHITE, 0);
                // Four dark cast-iron finials
                PixelMesh.box(vc, lp, 3f, 22f, 3f, 4f, 24f, 4f, iron, WHITE, 0);
                PixelMesh.box(vc, lp, 3f, 22f, 12f, 4f, 24f, 13f, iron, WHITE, 0);
                PixelMesh.box(vc, lp, 12f, 22f, 3f, 13f, 24f, 4f, iron, WHITE, 0);
                PixelMesh.box(vc, lp, 12f, 22f, 12f, 13f, 24f, 13f, iron, WHITE, 0);
            });
        }
    }

    private static BerBuffers.Baked bakeCrystalCrown(Identifier crystalId) {
        return BerBuffers.bake((vc, p) -> {
            PoseStack.Pose lp = p.last();
            TextureAtlasSprite crystal = PixelMesh.sprite(crystalId);
            crystalBox(vc, lp, 5f, 16f, 5f, 11f, 22f, 11f, crystal);
            crystalBox(vc, lp, 6f, 22f, 6f, 10f, 25f, 10f, crystal);
            crystalBox(vc, lp, 7f, 25f, 7f, 9f, 27f, 9f, crystal);
        });
    }

    /** Crystal tier with centered symmetric UVs matching the 16x16 diamond facet. */
    private static void crystalBox(VertexConsumer vc, PoseStack.Pose p,
                                   float x0, float y0, float z0, float x1, float y1, float z1, TextureAtlasSprite s) {
        float u0 = s.getU(x0 / 16f), u1 = s.getU(x1 / 16f);
        float sv0 = s.getV(Math.max(0f, 0.5f - (y1 - y0) / 32f)), sv1 = s.getV(Math.min(1f, 0.5f + (y1 - y0) / 32f));
        float tv0 = s.getV(z0 / 16f), tv1 = s.getV(z1 / 16f);
        PixelMesh.quad(vc, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, sv0, u1, sv1, WHITE, LightCoordsUtil.FULL_BRIGHT, 0, 0, -1);
        PixelMesh.quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, sv0, u1, sv1, WHITE, LightCoordsUtil.FULL_BRIGHT, 0, 0, 1);
        PixelMesh.quad(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u0, sv0, u1, sv1, WHITE, LightCoordsUtil.FULL_BRIGHT, -1, 0, 0);
        PixelMesh.quad(vc, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u0, sv0, u1, sv1, WHITE, LightCoordsUtil.FULL_BRIGHT, 1, 0, 0);
        PixelMesh.quad(vc, p, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u0, tv0, u1, tv1, WHITE, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
        PixelMesh.quad(vc, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, tv0, u1, tv1, WHITE, LightCoordsUtil.FULL_BRIGHT, 0, -1, 0);
    }

    private static BerBuffers.Baked cornerBarrels() {
        ensureBaked();
        return cornerBarrelsMesh;
    }

    public static void clearBaked() {
        cornerBarrelsAtlasMark = null;
        cornerBarrelsMesh = null;
        crystalCrownMesh = null;
        overgrownCrystalCrownMesh = null;
        lanternCageMesh = null;
    }

    private static final Vector3f[] ORBIT_U = new Vector3f[ORBITS];
    private static final Vector3f[] ORBIT_V = new Vector3f[ORBITS];
    static {
        for (int i = 0; i < ORBITS; i++) {
            Quaternionf plane = new Quaternionf()
                    .rotateY((float) Math.toRadians(i * 60f))
                    .rotateX((float) Math.toRadians(25f + i * 35f));
            ORBIT_U[i] = plane.transform(new Vector3f(1f, 0f, 0f));
            ORBIT_V[i] = plane.transform(new Vector3f(0f, 0f, 1f));
        }
    }

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f SCRATCH_RADIAL = new Vector3f();
    private static final Vector3f SCRATCH_POS = new Vector3f();
    private static final Vector3f SCRATCH_FWD = new Vector3f();
    private static final float[] GLYPH_A = new float[2];
    private static final float[] GLYPH_B = new float[2];

    public AtlasCoreRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(AtlasCoreBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.2, 2.4, 2.2);
    }

    @Override
    public void render(AtlasCoreBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        long gameTime = be.getLevel().getGameTime();
        // core block sits surrounded by casings: take max light with the open cell above it (cached per gameTime tick)
        if (be.clientLightTick != gameTime) {
            be.clientLightTick = gameTime;
            be.clientAboveLight = LevelRenderer.getLightCoords(be.getLevel(), be.getBlockPos().above());
        }
        int above = be.clientAboveLight;
        light = LightCoordsUtil.pack(
                Math.max(LightCoordsUtil.block(light), LightCoordsUtil.block(above)),
                Math.max(LightCoordsUtil.sky(light), LightCoordsUtil.sky(above)));
        // Suppress the protruding crystal spire, lantern cage, and orbiting golems when a non-air block (e.g. ChannelCounter) sits directly above the core
        boolean openAbove = be.getLevel().getBlockState(be.getBlockPos().above()).isAir();
        if (openAbove) {
            ensureBaked();
            lanternCageMesh.draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), light, 0);
            BerBuffers.Baked crown = be.getBlockState().is(ModBlocks.OVERGROWN_ATLAS_CORE.get())
                    ? overgrownCrystalCrownMesh : crystalCrownMesh;
            crown.draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
        }
        if (!be.isPowered()) {
            return;
        }
        float time = (gameTime % 72000L) + partialTick;
        double distSq = MachineParts.cameraDistSq(pose, 0.5f, 1.0f, 0.5f);
        boolean showGolems = distSq < GOLEM_SIGHT_SQ;
        if (showGolems && openAbove) {
            renderOrbits(be, time, pose, buffers, light);
        }
        if (be.isFormed()) {
            if (distSq < BARREL_SIGHT_SQ) {
                cornerBarrels().draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), light, 0);
            }
            if (showGolems) {
                renderRingGolems(gameTime, partialTick, pose, buffers, light);
            }
            renderGlyphs(gameTime, partialTick, time, pose, buffers);
        }
    }

    private static void renderOrbits(AtlasCoreBlockEntity be, float time, PoseStack pose, MultiBufferSource buffers, int light) {
        int count = be.isFormed() ? ORBITS : 1;
        for (int i = 0; i < count; i++) {
            Vector3f u = ORBIT_U[i];
            Vector3f v = ORBIT_V[i];
            float angle = (float) Math.toRadians(time * (2.2f + i * 0.5f) + i * 120f);
            float ca = Mth.cos(angle), sa = Mth.sin(angle);
            SCRATCH_RADIAL.set(u.x * ca + v.x * sa, u.y * ca + v.y * sa, u.z * ca + v.z * sa);
            SCRATCH_POS.set(0.5f + SCRATCH_RADIAL.x * ORBIT_RADIUS, CENTER_Y + SCRATCH_RADIAL.y * ORBIT_RADIUS,
                    0.5f + SCRATCH_RADIAL.z * ORBIT_RADIUS);
            SCRATCH_FWD.set(-u.x * sa + v.x * ca, -u.y * sa + v.y * ca, -u.z * sa + v.z * ca);
            // walk along the sphere surface around the crystal (head points radially outward)
            float arc = angle * ORBIT_RADIUS;
            CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, SCRATCH_FWD, SCRATCH_RADIAL, ORBIT_GOLEM_SCALE,
                    arc * 14f, true, false, 0f, i);
        }
    }

    /** Four mini copper golems patrolling each edge of the top casing ring, bowing to swap crates at each corner. */
    private static void renderRingGolems(long gameTime, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float cycleBase = Math.floorMod(gameTime, CYCLE_TICKS) + partialTick;
        for (int s = 0; s < 4; s++) {
            float[] a = CORNERS[s], b = CORNERS[(s + 1) % 4];
            float dx = b[0] - a[0], dz = b[1] - a[1];
            float len = Mth.sqrt(dx * dx + dz * dz);
            dx /= len;
            dz /= len;
            // outward lane offset keeps adjacent sides' golems from colliding
            float ox = dz, oz = -dx;
            float pad = 0.28f;
            float t = (cycleBase + s * (CYCLE / 4f)) % CYCLE;
            boolean forwardLeg = t < WALK_TICKS + PAUSE_TICKS;
            float leg = forwardLeg ? t : t - (WALK_TICKS + PAUSE_TICKS);
            float fromX = forwardLeg ? a[0] : b[0], fromZ = forwardLeg ? a[1] : b[1];
            float sx = forwardLeg ? dx : -dx, sz = forwardLeg ? dz : -dz;
            boolean walking = leg < WALK_TICKS;
            float run = walking ? leg / WALK_TICKS : 1f;
            float dist = pad + (len - 2f * pad) * run;
            float px = fromX + sx * dist + ox * 0.14f;
            float pz = fromZ + sz * dist + oz * 0.14f;

            float bow = 0f;
            boolean carrying = true;
            if (!walking) {
                float k = (leg - WALK_TICKS) / PAUSE_TICKS;
                bow = Mth.sin((float) Math.PI * k);
                carrying = k < 0.35f || k > 0.65f;
            }
            SCRATCH_POS.set(px, RING_Y + 0.005f, pz);
            SCRATCH_FWD.set(sx, 0f, sz);
            CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, SCRATCH_FWD, UP, RING_GOLEM_SCALE,
                    (leg * 0.5f) + s, walking, carrying, bow, s);
        }
    }

    /** Drifting purple glyphs on the four upper side faces and top face of the formed array. */
    private static void renderGlyphs(long gameTime, float partialTick, float pulseTime, PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer vc = null;
        PoseStack.Pose p = pose.last();
        double cycle = GLYPH_MOVE + GLYPH_STAY;
        double fullTime = gameTime + (double) partialTick;
        float e = 0.004f, es = 0.135f;
        for (int face = 0; face < 5; face++) {
            float fx = face == 2 ? -1f - es : face == 3 ? 2f + es : 0.5f;
            float fy = face == 4 ? 1f + e : 0.5f;
            float fz = face == 0 ? -1f - es : face == 1 ? 2f + es : 0.5f;
            if (!MachineParts.isFaceVisible(pose, fx, fy, fz, GLYPH_FACES[face], -0.15)) {
                continue;
            }
            if (vc == null) {
                vc = buffers.getBuffer(RenderTypes.eyes(GLYPH));
            }
            double local = fullTime + face * 17.0;
            long step = (long) Math.floor(local / cycle);
            float k = PixelMesh.smoothstep(Mth.clamp((float) ((local - step * cycle) / GLYPH_MOVE), 0f, 1f));
            glyphPoint(face, step, GLYPH_A);
            glyphPoint(face, step + 1, GLYPH_B);
            float u = Mth.lerp(k, GLYPH_A[0], GLYPH_B[0]), v = Mth.lerp(k, GLYPH_A[1], GLYPH_B[1]);
            int alpha = (int) (200 + 55 * Mth.sin(pulseTime * 0.15f + face));
            int color = (Mth.clamp(alpha, 0, 255) << 24) | 0xFFFFFF;
            switch (face) {
                case 0 -> glyphQuad(vc, p, u, v, -1f - es, -1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, -1f, color);
                case 1 -> glyphQuad(vc, p, u, v, 2f + es, 1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, color);
                case 2 -> glyphQuad(vc, p, -1f - es, v, u, 0f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, 0f, color);
                case 3 -> glyphQuad(vc, p, 2f + es, v, u, 0f, 0f, -1f, 0f, 1f, 0f, 1f, 0f, 0f, color);
                default -> glyphQuad(vc, p, u, 1f + e, v, 1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f, color);
            }
        }
    }

    private static float rnd(int face, long step, int salt) {
        long h = face * 0x9E3779B97F4A7C15L ^ step * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 40) / (float) (1L << 24);
    }

    private static void glyphPoint(int face, long step, float[] out) {
        int[][] cells = face == 4 ? TOP_CELLS : SIDE_CELLS;
        int[] c = cells[(int) (rnd(face, step, 1) * cells.length) % cells.length];
        out[0] = c[0] + 0.25f + 0.5f * rnd(face, step, 2);
        out[1] = c[1] + 0.25f + 0.5f * rnd(face, step, 3);
    }

    private static void glyphQuad(VertexConsumer vc, PoseStack.Pose p,
                                  float cx, float cy, float cz,
                                  float rx, float ry, float rz,
                                  float ux, float uy, float uz,
                                  float nx, float ny, float nz, int color) {
        float hrX = rx * GLYPH_HALF, hrY = ry * GLYPH_HALF, hrZ = rz * GLYPH_HALF;
        float huX = ux * GLYPH_HALF, huY = uy * GLYPH_HALF, huZ = uz * GLYPH_HALF;
        vc.addVertex(p, cx - hrX + huX, cy - hrY + huY, cz - hrZ + huZ).setColor(color).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, nx, ny, nz);
        vc.addVertex(p, cx - hrX - huX, cy - hrY - huY, cz - hrZ - huZ).setColor(color).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, nx, ny, nz);
        vc.addVertex(p, cx + hrX - huX, cy + hrY - huY, cz + hrZ - huZ).setColor(color).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, nx, ny, nz);
        vc.addVertex(p, cx + hrX + huX, cy + hrY + huY, cz + hrZ + huZ).setColor(color).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, nx, ny, nz);
    }
}
