package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.StockManometerBlockEntity;
import com.golemlogix.blocks.StockManometerBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;

/**
 * Stock Manometer renderer: draws the rotating brass dial needle on the front face (pointing by stock / threshold ratio),
 * copper signal bridges connecting to adjacent redstone receivers, and miniature copper golems carrying redstone dust across
 * active bridges.
 */
public class StockManometerRenderer extends LegacyBer<StockManometerBlockEntity> {
    private static final Identifier NEEDLE = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/stock_manometer_needle.png");
    private static final Identifier COPPER = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/dev_copper_plain.png");

    /** Dial needle geometry (recessed inside the front bezel at z = 4.9 px). */
    private static final float DIAL_Z = 4.78f * PIXEL;
    private static final float NEEDLE_RADIUS = 4.1f * PIXEL;
    private static final double NEEDLE_MIN_ANGLE = -135.0;
    private static final double NEEDLE_SWEEP = 270.0;

    private static final float TINY_SCALE = 0.11f;
    /** Beyond this distance (blocks) a 2-pixel golem is invisible and skipped; the copper bridges remain visible. */
    private static final double TINY_SIGHT = 24.0;
    /** Bridge deck half-width, thickness, handrail height, and post spacing (blocks). */
    private static final float DECK_W = 0.7f * PIXEL, DECK_T = 0.2f * PIXEL, RAIL_H = 0.9f * PIXEL, POST_STEP = 2f * PIXEL;

    private static final Direction[] DIRS = Direction.values();
    private static final Quaternionf[] FACING_TURN = new Quaternionf[6];
    private static final Quaternionf[] FACING_INV = new Quaternionf[6];
    static {
        for (Direction d : DIRS) {
            Quaternionf q = d == Direction.UP ? Axis.XP.rotationDegrees(90f)
                    : d == Direction.DOWN ? Axis.XP.rotationDegrees(-90f)
                    : Axis.YP.rotationDegrees(180f - d.toYRot());
            FACING_TURN[d.ordinal()] = q;
            FACING_INV[d.ordinal()] = new Quaternionf(q).conjugate();
        }
    }

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f SCRATCH_LOCAL = new Vector3f();
    private static final Vector3f SCRATCH_FROM = new Vector3f();
    private static final Vector3f SCRATCH_TO = new Vector3f();
    private static final Vector3f SCRATCH_ALONG = new Vector3f();
    private static final Vector3f SCRATCH_AT = new Vector3f();
    private static final Vector3f SCRATCH_FWD = new Vector3f();
    private static final Vector3f DECK_X = new Vector3f();
    private static final Vector3f DECK_Y = new Vector3f();
    private static final Vector3f DECK_Z = new Vector3f();
    private static final Matrix3f DECK_MAT = new Matrix3f();
    private static final Quaternionf DECK_Q = new Quaternionf();
    private static final BlockPos.MutableBlockPos NEIGHBOUR = new BlockPos.MutableBlockPos();

    // Per-bridge scratch storage shared between pass 1 (copper decks) and pass 2 (golems) on the render thread
    private static final boolean[] BRIDGE_ACTIVE = new boolean[6];
    private static final float[] BRIDGE_FROM_X = new float[6], BRIDGE_FROM_Y = new float[6], BRIDGE_FROM_Z = new float[6];
    private static final float[] BRIDGE_ALONG_X = new float[6], BRIDGE_ALONG_Y = new float[6], BRIDGE_ALONG_Z = new float[6];
    private static final float[] BRIDGE_SPEED = new float[6];
    private static ItemStack redstoneStack;
    private static net.minecraft.client.renderer.rendertype.RenderType needleType;
    private static net.minecraft.client.renderer.rendertype.RenderType copperType;

    private static net.minecraft.client.renderer.rendertype.RenderType needleType() {
        var rt = needleType;
        if (rt == null) {
            rt = RenderTypes.entityCutout(NEEDLE);
            needleType = rt;
        }
        return rt;
    }

    private static net.minecraft.client.renderer.rendertype.RenderType copperType() {
        var rt = copperType;
        if (rt == null) {
            rt = RenderTypes.entityCutout(COPPER);
            copperType = rt;
        }
        return rt;
    }

    public StockManometerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public AABB getRenderBoundingBox(StockManometerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.0);
    }

    @Override
    public void render(StockManometerBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || !be.getBlockState().hasProperty(StockManometerBlock.FACING)) {
            return;
        }
        renderBridges(be, partialTick, pose, buffers, light);
        renderNeedle(be, pose, buffers, light);
    }

    /** Rotating brass gauge needle centred on the recessed clock face. */
    private static void renderNeedle(StockManometerBlockEntity be, PoseStack pose, MultiBufferSource buffers, int light) {
        Direction facing = be.getFacing();
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(FACING_TURN[facing.ordinal()]);
        pose.translate(-0.5f, -0.5f, -0.5f);
        pose.translate(8f * PIXEL, 8f * PIXEL, DIAL_Z);

        double ratio = be.getThreshold() <= 0 ? 0.0 : (double) be.getStockCount() / Math.max(1.0, 2.0 * be.getThreshold());
        float targetAngle = (float) (NEEDLE_MIN_ANGLE + Math.clamp(ratio, 0.0, 1.0) * NEEDLE_SWEEP);
        pose.mulPose(Axis.ZP.rotationDegrees(-targetAngle));

        VertexConsumer vc = buffers.getBuffer(needleType());
        PoseStack.Pose p = pose.last();
        vertex(vc, p, NEEDLE_RADIUS, -NEEDLE_RADIUS, 0f, 0f, 1f, light);
        vertex(vc, p, -NEEDLE_RADIUS, -NEEDLE_RADIUS, 0f, 1f, 1f, light);
        vertex(vc, p, -NEEDLE_RADIUS, NEEDLE_RADIUS, 0f, 1f, 0f, light);
        vertex(vc, p, NEEDLE_RADIUS, NEEDLE_RADIUS, 0f, 0f, 0f, light);
        pose.popPose();
    }

    /**
     * World-oriented copper bridges to adjacent redstone receivers: pass 1 batches all copper bridge decks on one buffer,
     * pass 2 renders the tiny redstone-carrying golems when within {@link #TINY_SIGHT}.
     */
    private static void renderBridges(StockManometerBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        Level level = be.getLevel();
        BlockPos pos = be.getBlockPos();
        long now = level.getGameTime();
        int steps = (int) Math.max(0, Math.min(3, now - be.bridgeTick));
        be.bridgeTick = now;
        int signal = be.getSignal();
        boolean near = MachineParts.cameraDistSq(pose, 0.5f, 0.5f, 0.5f) < TINY_SIGHT * TINY_SIGHT;

        if (renderBridgeDecks(be, level, pos, pose, buffers, light, now, steps, signal, near)) {
            renderBridgeGolems(be, level, partialTick, pose, buffers, light, now, signal);
        }
    }

    private static void refreshBridgeCache(StockManometerBlockEntity be, Level level, BlockPos pos, int facingOrd, long now) {
        Quaternionf q = FACING_TURN[facingOrd];
        Quaternionf invQ = FACING_INV[facingOrd];
        int mask = 0;
        for (int i = 0; i < DIRS.length; i++) {
            Direction d = DIRS[i];
            if (!be.hasBridge(d)) {
                be.clientBridgeLen[i] = 0f;
                continue;
            }
            rim(q, invQ, d, SCRATCH_FROM);
            landing(level, pos, d, SCRATCH_FROM, SCRATCH_TO);
            SCRATCH_ALONG.set(SCRATCH_TO).sub(SCRATCH_FROM);
            float length = SCRATCH_ALONG.length();
            if (length < 1e-3f) {
                be.clientBridgeLen[i] = 0f;
                continue;
            }
            mask |= (1 << i);
            be.clientBridgeFromX[i] = SCRATCH_FROM.x;
            be.clientBridgeFromY[i] = SCRATCH_FROM.y;
            be.clientBridgeFromZ[i] = SCRATCH_FROM.z;
            be.clientBridgeAlongX[i] = SCRATCH_ALONG.x;
            be.clientBridgeAlongY[i] = SCRATCH_ALONG.y;
            be.clientBridgeAlongZ[i] = SCRATCH_ALONG.z;
            be.clientBridgeLen[i] = length;
        }
        be.clientBridgeMask = mask;
        be.clientBridgeFacing = facingOrd;
        be.clientBridgeTick = now;
    }

    /** Pass 1: draws all active copper decks, advances trip phases, and records bridge vectors for nearby golems. */
    private static boolean renderBridgeDecks(StockManometerBlockEntity be, Level level, BlockPos pos, PoseStack pose,
                                             MultiBufferSource buffers, int light, long now, int steps, int signal, boolean near) {
        int facingOrd = be.getFacing().ordinal();
        if (be.clientBridgeMask < 0 || be.clientBridgeFacing != facingOrd
                || be.clientBridgeTick == Long.MIN_VALUE || Math.abs(now - be.clientBridgeTick) >= 20L) {
            refreshBridgeCache(be, level, pos, facingOrd, now);
        }
        int mask = be.clientBridgeMask;
        if (mask == 0) {
            for (int i = 0; i < DIRS.length; i++) {
                be.bridgePhase[i] = 0f;
                BRIDGE_ACTIVE[i] = false;
            }
            return false;
        }

        VertexConsumer copper = buffers.getBuffer(copperType());
        boolean anyNear = false;

        for (int i = 0; i < DIRS.length; i++) {
            BRIDGE_ACTIVE[i] = false;
            if ((mask & (1 << i)) == 0) {
                be.bridgePhase[i] = 0f;
                continue;
            }
            float length = be.clientBridgeLen[i];
            SCRATCH_FROM.set(be.clientBridgeFromX[i], be.clientBridgeFromY[i], be.clientBridgeFromZ[i]);
            SCRATCH_ALONG.set(be.clientBridgeAlongX[i], be.clientBridgeAlongY[i], be.clientBridgeAlongZ[i]);
            deck(copper, pose, SCRATCH_FROM, SCRATCH_ALONG, length, light);

            float speed = (0.05f + 0.006f * signal) * PIXEL / length;
            float phase = be.bridgePhase[i];
            for (int k = 0; k < steps; k++) {
                if (phase > 0f || signal > 0) {
                    phase += speed;
                    if (phase >= 2f) {
                        phase = signal > 0 ? phase - 2f : 0f;
                    }
                }
            }
            be.bridgePhase[i] = phase;
            if (near) {
                BRIDGE_ACTIVE[i] = true;
                BRIDGE_FROM_X[i] = SCRATCH_FROM.x;
                BRIDGE_FROM_Y[i] = SCRATCH_FROM.y;
                BRIDGE_FROM_Z[i] = SCRATCH_FROM.z;
                BRIDGE_ALONG_X[i] = SCRATCH_ALONG.x;
                BRIDGE_ALONG_Y[i] = SCRATCH_ALONG.y;
                BRIDGE_ALONG_Z[i] = SCRATCH_ALONG.z;
                BRIDGE_SPEED[i] = speed;
                anyNear = true;
            }
        }
        return anyNear;
    }

    /** Pass 2: renders tiny copper golems walking back and forth over each active bridge carrying redstone dust. */
    private static void renderBridgeGolems(StockManometerBlockEntity be, Level level, float partialTick, PoseStack pose,
                                           MultiBufferSource buffers, int light, long now, int signal) {
        if (redstoneStack == null) {
            redstoneStack = new ItemStack(Items.REDSTONE);
        }
        float baseTime = (now % 72000L) + partialTick;
        for (int i = 0; i < DIRS.length; i++) {
            if (!BRIDGE_ACTIVE[i]) {
                continue;
            }
            float phase = be.bridgePhase[i];
            float speed = BRIDGE_SPEED[i];
            boolean moving = phase > 0f || signal > 0;
            float shown = moving ? phase + speed * partialTick : 0f;
            boolean carrying = moving && shown < 1f;
            float f = Mth.clamp(shown < 1f ? shown : 2f - shown, 0.08f, 0.94f);
            float fromX = BRIDGE_FROM_X[i], fromY = BRIDGE_FROM_Y[i], fromZ = BRIDGE_FROM_Z[i];
            float alongX = BRIDGE_ALONG_X[i], alongY = BRIDGE_ALONG_Y[i], alongZ = BRIDGE_ALONG_Z[i];
            SCRATCH_AT.set(fromX + alongX * f, fromY + alongY * f + DECK_T, fromZ + alongZ * f);
            float fx = alongX, fz = alongZ;
            if (fx * fx + fz * fz < 1e-5f) {
                // vertical bridge: face toward the clock axis
                fx = 0.5f - fromX;
                fz = 0.5f - fromZ;
                if (fx * fx + fz * fz < 1e-5f) {
                    fx = 1f;
                }
            } else if (moving && shown >= 1f) {
                fx = -fx;
                fz = -fz;
            }
            SCRATCH_FWD.set(fx, 0f, fz);
            float time = baseTime + i * 13f;
            CopperGolemPuppet.render(pose, buffers, light, SCRATCH_AT, SCRATCH_FWD, UP, TINY_SCALE,
                    new CopperGolemPuppet.Anim(moving ? time * 0.45f : time * 0.1f, moving, carrying, 0f), 0, carrying ? hands -> {
                        hands.scale(0.6f, 0.6f, 0.6f);
                        BerBuffers.item(buffers, redstoneStack, ItemDisplayContext.FIXED,
                                LightCoordsUtil.FULL_BRIGHT, hands, level, 0);
                    } : null);
        }
    }

    /** Where a bridge leaves the clock casing for world side {@code d} (block units), docked clear of dial and sight-tube. */
    private static void rim(Quaternionf q, Quaternionf invQ, Direction d, Vector3f out) {
        SCRATCH_LOCAL.set(d.getStepX(), d.getStepY(), d.getStepZ()).rotate(invQ);
        if (Math.abs(SCRATCH_LOCAL.x) > 0.5f) {
            out.set(Math.signum(SCRATCH_LOCAL.x) * 5.8f, 0f, 1.0f);
        } else if (Math.abs(SCRATCH_LOCAL.y) > 0.5f) {
            // route up past the top cryo sight-tube rather than clipping through it
            out.set(SCRATCH_LOCAL.y > 0f ? -2.8f : 0f, Math.signum(SCRATCH_LOCAL.y) * 5.6f, 0.5f);
        } else if (SCRATCH_LOCAL.z < 0f) {
            out.set(0f, -6.2f, -3.5f);
        } else {
            out.set(0f, 5.2f, 1.5f);
        }
        out.rotate(q).div(16f).add(0.5f, 0.5f, 0.5f);
    }

    /** Bridge destination on neighbour {@code d}: atop low receivers (dust/repeater/rail), or at the face of tall blocks. */
    private static void landing(Level level, BlockPos pos, Direction d, Vector3f from, Vector3f out) {
        NEIGHBOUR.setWithOffset(pos, d);
        var shape = level.getBlockState(NEIGHBOUR).getShape(level, NEIGHBOUR);
        float top = shape.isEmpty() ? PIXEL : (float) shape.max(Direction.Axis.Y);
        out.set(from);
        if (d == Direction.UP) {
            out.y = 1f;
        } else if (d == Direction.DOWN) {
            out.y = top - 1f;
        } else {
            boolean low = top <= 0.5f;
            float edge = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1f : 0f;
            float past = (low ? 3f * PIXEL : 0f) * d.getAxisDirection().getStep();
            if (d.getAxis() == Direction.Axis.X) {
                out.x = edge + past;
            } else {
                out.z = edge + past;
            }
            out.y = low ? top + 0.01f : Math.min(from.y, top);
        }
    }

    /** Copper bridge deck with end foot plates, handrails, and evenly spaced posts. */
    private static void deck(VertexConsumer vc, PoseStack pose, Vector3f from, Vector3f along, float length, int light) {
        DECK_Z.set(along).div(length);
        DECK_X.set(UP).cross(DECK_Z);
        if (DECK_X.lengthSquared() < 1e-4f) {
            DECK_X.set(1f, 0f, 0f);
        }
        DECK_X.normalize();
        DECK_Y.set(DECK_Z).cross(DECK_X);
        DECK_MAT.set(DECK_X.x, DECK_X.y, DECK_X.z, DECK_Y.x, DECK_Y.y, DECK_Y.z, DECK_Z.x, DECK_Z.y, DECK_Z.z);
        DECK_Q.setFromNormalized(DECK_MAT);
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(DECK_Q);
        PoseStack.Pose p = pose.last();
        box(vc, p, -DECK_W, -DECK_T, 0f, DECK_W, 0f, length, light);
        box(vc, p, -DECK_W - 0.1f * PIXEL, -DECK_T * 1.5f, -0.3f * PIXEL, DECK_W + 0.1f * PIXEL, 0.02f * PIXEL, 0.3f * PIXEL, light);
        box(vc, p, -DECK_W - 0.1f * PIXEL, -DECK_T * 1.5f, length - 0.3f * PIXEL, DECK_W + 0.1f * PIXEL, 0.02f * PIXEL, length + 0.3f * PIXEL, light);
        float w = 0.06f * PIXEL;
        for (int sIdx = -1; sIdx <= 1; sIdx += 2) {
            float side = sIdx * DECK_W;
            box(vc, p, side - w, RAIL_H, 0f, side + w, RAIL_H + 2f * w, length, light);
            for (float s = POST_STEP / 2f; s < length; s += POST_STEP) {
                box(vc, p, side - w, 0f, s - w, side + w, RAIL_H, s + w, light);
            }
        }
        pose.popPose();
    }

    private static void box(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        face(vc, p, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0f, 0f, -1f, light);
        face(vc, p, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, 0f, 0f, 1f, light);
        face(vc, p, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1f, 0f, 0f, light);
        face(vc, p, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1f, 0f, 0f, light);
        face(vc, p, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 1f, 0f, light);
        face(vc, p, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0f, -1f, 0f, light);
    }

    private static void face(VertexConsumer vc, PoseStack.Pose p,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int light) {
        vc.addVertex(p, ax, ay, az).setColor(0xFFFFFFFF).setUv(0f, 0.25f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(p, bx, by, bz).setColor(0xFFFFFFFF).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(p, cx, cy, cz).setColor(0xFFFFFFFF).setUv(0.25f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(p, dx, dy, dz).setColor(0xFFFFFFFF).setUv(0.25f, 0.25f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int light) {
        vc.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(p, 0f, 0f, -1f);
    }
}
