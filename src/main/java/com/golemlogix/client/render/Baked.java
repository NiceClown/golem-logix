package com.golemlogix.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Geometry built once and then only replayed, for machines with thousands of faces: nothing is computed again per frame, the stored
 * vertices go straight into the buffer of the render type, moved by the pose. Build it with bake, with the pose and the light of no
 * account (the light is given when it is drawn, or preserved when {@link #KEEP_LIGHT} is passed).
 */
public final class Baked {
    /** Sentinel light value for {@link #draw}: preserves each vertex's baked light coordinate instead of overriding it. */
    public static final int KEEP_LIGHT = -1;
    private static final Direction[] DIRS = Direction.values();
    private static final Vector3f SCRATCH_NORMAL = new Vector3f();

    private final Recorder recorder;

    private Baked(Recorder recorder) {
        this.recorder = recorder;
    }

    /** Records what draw puts into a vertex consumer, under an identity pose. */
    public static Baked bake(BiConsumer<VertexConsumer, PoseStack> draw) {
        Recorder recorder = new Recorder(64);
        draw.accept(recorder, new PoseStack());
        recorder.trim();
        return new Baked(recorder);
    }

    /** Emits all baked quads of a {@link BlockState}'s model into {@code vc} for one-time mesh baking. */
    public static void drawBlock(PoseStack.Pose pose, VertexConsumer vc, BlockState state) {
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        BakedModel model = dispatcher.getBlockModel(state);
        dispatcher.getModelRenderer().renderModel(pose, vc, state, model, 1f, 1f, 1f, 0,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    /** Emits all baked quads of a standalone {@link ModelResourceLocation} into {@code vc} for one-time mesh baking. */
    public static void drawModel(PoseStack.Pose pose, VertexConsumer vc, ModelResourceLocation id) {
        var mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(id);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose, vc, null, model, 1f, 1f, 1f, 0,
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    /**
     * Emits a standalone model's quads with vanilla directional face shading ({@code UP=1.0}, {@code NORTH/SOUTH=0.8},
     * {@code EAST/WEST=0.6}, {@code DOWN=0.5}) computed from each quad's pose-transformed normal, split by emission pass.
     * Required when baking models onto {@code DefaultVertexFormat.BLOCK} buffers where dynamic GPU normal lighting is inactive.
     *
     * @param emissiveOnly {@code true} to emit only emissive ({@code !shade} or baked-light) quads unshaded; {@code false} for lit quads.
     */
    public static void drawModelShaded(PoseStack.Pose pose, VertexConsumer vc, ModelResourceLocation id,
                                       int light, boolean emissiveOnly) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        RandomSource random = RandomSource.create();
        for (Direction side : DIRS) {
            random.setSeed(42L);
            emitShadedQuads(pose, vc, model.getQuads(null, side, random, ModelData.EMPTY, null), light, emissiveOnly);
        }
        random.setSeed(42L);
        emitShadedQuads(pose, vc, model.getQuads(null, null, random, ModelData.EMPTY, null), light, emissiveOnly);
    }

    private static void emitShadedQuads(PoseStack.Pose pose, VertexConsumer vc, List<BakedQuad> quads,
                                        int light, boolean emissiveOnly) {
        for (BakedQuad quad : quads) {
            boolean emissive = !quad.isShade() || hasBakedLight(quad);
            if (emissive != emissiveOnly) {
                continue;
            }
            float shade = (!emissive && quad.isShade()) ? faceShade(pose, quad) : 1f;
            vc.putBulkData(pose, quad, shade, shade, shade, 1f, light, OverlayTexture.NO_OVERLAY);
        }
    }

    /** Checks NeoForge vertex stride word 6 for baked block/sky light (from {@code neoforge_data}). */
    private static boolean hasBakedLight(BakedQuad quad) {
        int[] v = quad.getVertices();
        for (int i = 6; i < v.length; i += 8) {
            if (v[i] != 0) {
                return true;
            }
        }
        return false;
    }

    /** Computes vanilla directional block-face shade from a quad's world-transformed geometric normal (supports rotated chamfers). */
    private static float faceShade(PoseStack.Pose pose, BakedQuad quad) {
        int[] v = quad.getVertices();
        if (v.length < 32) {
            return 1f;
        }
        float x0 = Float.intBitsToFloat(v[0]), y0 = Float.intBitsToFloat(v[1]), z0 = Float.intBitsToFloat(v[2]);
        float x1 = Float.intBitsToFloat(v[8]), y1 = Float.intBitsToFloat(v[9]), z1 = Float.intBitsToFloat(v[10]);
        float x2 = Float.intBitsToFloat(v[16]), y2 = Float.intBitsToFloat(v[17]), z2 = Float.intBitsToFloat(v[18]);
        float x3 = Float.intBitsToFloat(v[24]), y3 = Float.intBitsToFloat(v[25]), z3 = Float.intBitsToFloat(v[26]);
        float ax = x2 - x0, ay = y2 - y0, az = z2 - z0;
        float bx = x3 - x1, by = y3 - y1, bz = z3 - z1;
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        Direction dir = quad.getDirection();
        float dx = dir.getStepX(), dy = dir.getStepY(), dz = dir.getStepZ();
        float lenSq = nx * nx + ny * ny + nz * nz;
        if (lenSq < 1e-10f) {
            nx = dx;
            ny = dy;
            nz = dz;
        } else if (nx * dx + ny * dy + nz * dz < 0f) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        SCRATCH_NORMAL.set(nx, ny, nz);
        pose.transformNormal(SCRATCH_NORMAL, SCRATCH_NORMAL);
        float tLenSq = SCRATCH_NORMAL.lengthSquared();
        if (tLenSq > 1e-10f) {
            SCRATCH_NORMAL.mul(org.joml.Math.invsqrt(tLenSq));
        }
        float tx = SCRATCH_NORMAL.x, ty = SCRATCH_NORMAL.y, tz = SCRATCH_NORMAL.z;
        float shadeY = ty >= 0f ? 1.0f : 0.5f;
        return tx * tx * 0.6f + ty * ty * shadeY + tz * tz * 0.8f;
    }

    /** Draws it where the pose stands now. tint: replaces the colour it was built with, 0 keeps that. */
    public void draw(MultiBufferSource buffers, RenderType type, PoseStack.Pose pose, int light, int tint) {
        if (recorder.count > 0) {
            recorder.replay(buffers.getBuffer(type), pose, light, tint);
        }
    }

    /** Vertices of one render type: position (3f), texture (2f), normal (3f) = 8 floats; colour, overlay, light = 3 ints. */
    private static final class Recorder implements VertexConsumer {
        private static final int STRIDE_F = 8;

        private float[] f;
        private int[] i;
        private int count;

        Recorder(int initialVertices) {
            this.f = new float[STRIDE_F * initialVertices];
            this.i = new int[3 * initialVertices];
        }

        private int base() {
            return (count - 1) * STRIDE_F;
        }

        private void grow() {
            f = Arrays.copyOf(f, f.length * 2);
            i = Arrays.copyOf(i, i.length * 2);
        }

        void trim() {
            int fn = count * STRIDE_F;
            if (f.length > fn) {
                f = Arrays.copyOf(f, fn);
                i = Arrays.copyOf(i, count * 3);
            }
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            int idx = count++;
            int b = idx * STRIDE_F;
            int c = idx * 3;
            if (b + STRIDE_F > f.length) {
                grow();
            }
            f[b] = x;
            f[b + 1] = y;
            f[b + 2] = z;
            f[b + 3] = 0f;
            f[b + 4] = 0f;
            f[b + 5] = 0f;
            f[b + 6] = 1f;
            f[b + 7] = 0f;
            i[c] = -1;
            i[c + 1] = OverlayTexture.NO_OVERLAY;
            i[c + 2] = LightTexture.FULL_BRIGHT;
            return this;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords,
                              float nx, float ny, float nz) {
            int idx = count++;
            int b = idx * STRIDE_F;
            int c = idx * 3;
            if (b + STRIDE_F > f.length) {
                grow();
            }
            f[b] = x;
            f[b + 1] = y;
            f[b + 2] = z;
            f[b + 3] = u;
            f[b + 4] = v;
            f[b + 5] = nx;
            f[b + 6] = ny;
            f[b + 7] = nz;
            i[c] = color;
            i[c + 1] = overlayCoords;
            i[c + 2] = lightCoords;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            i[(count - 1) * 3] = (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            i[(count - 1) * 3] = color;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            int b = base();
            f[b + 3] = u;
            f[b + 4] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            i[(count - 1) * 3 + 1] = (v & 0xFFFF) << 16 | (u & 0xFFFF);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            i[(count - 1) * 3 + 2] = (v & 0xFFFF) << 16 | (u & 0xFFFF);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            int b = base();
            f[b + 5] = x;
            f[b + 6] = y;
            f[b + 7] = z;
            return this;
        }

        void replay(VertexConsumer vc, PoseStack.Pose pose, int light, int tint) {
            Matrix4f m = pose.pose();
            float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
            float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
            float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
            float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
            Matrix3f nm = pose.normal();
            float n00 = nm.m00(), n01 = nm.m01(), n02 = nm.m02();
            float n10 = nm.m10(), n11 = nm.m11(), n12 = nm.m12();
            float n20 = nm.m20(), n21 = nm.m21(), n22 = nm.m22();
            boolean unitNormal = Math.abs(n00 * n00 + n01 * n01 + n02 * n02 - 1f) < 1e-3f
                    && Math.abs(n10 * n10 + n11 * n11 + n12 * n12 - 1f) < 1e-3f
                    && Math.abs(n20 * n20 + n21 * n21 + n22 * n22 - 1f) < 1e-3f;
            float[] fv = this.f;
            int[] iv = this.i;
            int total = this.count;
            for (int n = 0, b = 0, c = 0; n < total; n++, b += STRIDE_F, c += 3) {
                float x = fv[b], y = fv[b + 1], z = fv[b + 2];
                float nx = fv[b + 5], ny = fv[b + 6], nz = fv[b + 7];
                float tnx = n00 * nx + n10 * ny + n20 * nz;
                float tny = n01 * nx + n11 * ny + n21 * nz;
                float tnz = n02 * nx + n12 * ny + n22 * nz;
                if (!unitNormal) {
                    float lenSq = tnx * tnx + tny * tny + tnz * tnz;
                    if (lenSq > 1e-8f) {
                        float inv = Mth.invSqrt(lenSq);
                        tnx *= inv;
                        tny *= inv;
                        tnz *= inv;
                    }
                }
                float px = m00 * x + m10 * y + m20 * z + m30;
                float py = m01 * x + m11 * y + m21 * z + m31;
                float pz = m02 * x + m12 * y + m22 * z + m32;
                int col = tint != 0 ? tint : iv[c];
                int lgt = light >= 0 ? light : iv[c + 2];
                vc.addVertex(px, py, pz).setColor(col).setUv(fv[b + 3], fv[b + 4])
                        .setOverlay(iv[c + 1]).setLight(lgt).setNormal(tnx, tny, tnz);
            }
        }
    }
}
