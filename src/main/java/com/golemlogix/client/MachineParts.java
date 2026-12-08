package com.golemlogix.client;

import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.system.ClientRenderMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.limb;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Shared material textures, lighting probes, valve-wheel/bracket sub-assemblies, and world-aware helpers used by the cryo
 * machines ({@link CryoJarRenderer}, {@link JarWholeRenderer}, {@link DistillationTowerRenderer}, {@link CryoMixerRenderer}) and
 * directional bus renderers.
 */
final class MachineParts {
    static final Identifier BRICK = mcBlock("nether_bricks"), DARK = modBlock("j16_iron"), BRASS = modBlock("j16_brass"),
            ICE = modBlock("j16_frost"), GLASS = modBlock("sat16_glass"), RUNES = modBlock("sc16_reactor_monitor"),
            RUNES_WIDE = modBlock("st16_tele_runes"), GAUGE = modBlock("st16_tele_dial"),
            FRAME = mcBlock("weathered_copper"), SNOW = mcBlock("snow"),
            CRYO = modBlock("cryo_source_still"), COPPER = mcBlock("copper_block");
    static final int BRICK_TINT = 0xFFC89A8A, WHITE = 0xFFFFFFFF, LIGHT_BRASS = 0xFFF5E2B8, DIM_BRASS = 0xFFDCC49A;

    private static final Direction[] DIRS = Direction.values();
    private static final float[] GOLEM_TURNS = {0f, 180f, 90f, 270f};
    private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos PROBE_POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos SOCKET_POS = new BlockPos.MutableBlockPos();

    private MachineParts() {
    }

    /**
     * Squared distance from the camera to block-local {@code (lx, ly, lz)} via the active {@link PoseStack}.
     * Uses the pose matrix rather than raw {@code cameraPos - blockPos} so sub-levels/contraptions transformed into
     * world space compute the true camera distance.
     */
    static double cameraDistSq(PoseStack pose, float lx, float ly, float lz) {
        Matrix4f m = pose.last().pose();
        float vx = m.m00() * lx + m.m10() * ly + m.m20() * lz + m.m30();
        float vy = m.m01() * lx + m.m11() * ly + m.m21() * lz + m.m31();
        float vz = m.m02() * lx + m.m12() * ly + m.m22() * lz + m.m32();
        return (double) vx * vx + (double) vy * vy + (double) vz * vz;
    }

    static boolean isFaceVisible(PoseStack pose, float lx, float ly, float lz, Direction face, double minFront) {
        return isFaceVisible(pose, lx, ly, lz, face.getStepX(), face.getStepY(), face.getStepZ(), minFront);
    }

    /**
     * Returns true when the camera lies in front of the plane at block-local {@code (lx, ly, lz)} with outward normal
     * {@code (nx, ny, nz)} by more than {@code minFront}, evaluated through {@code pose} for rotated sub-levels.
     */
    static boolean isFaceVisible(PoseStack pose, float lx, float ly, float lz, float nx, float ny, float nz, double minFront) {
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        float vx = m.m00() * lx + m.m10() * ly + m.m20() * lz + m.m30();
        float vy = m.m01() * lx + m.m11() * ly + m.m21() * lz + m.m31();
        float vz = m.m02() * lx + m.m12() * ly + m.m22() * lz + m.m32();
        Matrix3f nm = last.normal();
        float tnx = nm.m00() * nx + nm.m10() * ny + nm.m20() * nz;
        float tny = nm.m01() * nx + nm.m11() * ny + nm.m21() * nz;
        float tnz = nm.m02() * nx + nm.m12() * ny + nm.m22() * nz;
        return ClientRenderMath.isScalarFaceVisible(vx, vy, vz, tnx, tny, tnz, minFront);
    }

    /**
     * Brightest light around a directional block except behind it (side windows let light in even when a full block sits directly
     * in front of the face).
     */
    static int frontLight(Level level, BlockPos pos, Direction facing) {
        int self = LevelRenderer.getLightCoords(level, pos);
        int block = LightCoordsUtil.block(self), sky = LightCoordsUtil.sky(self);
        Direction back = facing.getOpposite();
        for (Direction d : DIRS) {
            if (d != back) {
                LIGHT_POS.setWithOffset(pos, d);
                int c = LevelRenderer.getLightCoords(level, LIGHT_POS);
                block = Math.max(block, LightCoordsUtil.block(c));
                sky = Math.max(sky, LightCoordsUtil.sky(c));
            }
        }
        return LightCoordsUtil.pack(block, sky);
    }

    /**
     * Extra vertical-axis turn (degrees in the model frame) for a side-mounted golem bracket: prefers the right side ({@code -X}),
     * falling back to left, back, or front when a neighbouring block occupies that space up to {@code height} blocks high.
     */
    static float golemTurn(Level level, BlockPos pos, Direction facing, int height) {
        for (int i = 0; i < 4; i++) {
            Direction side = switch (i) {
                case 0 -> facing.getCounterClockWise();
                case 1 -> facing.getClockWise();
                case 2 -> facing.getOpposite();
                default -> facing;
            };
            boolean free = true;
            for (int k = 0; k < height && free; k++) {
                PROBE_POS.set(pos.getX() + side.getStepX(), pos.getY() + k, pos.getZ() + side.getStepZ());
                free = level.getBlockState(PROBE_POS).getCollisionShape(level, PROBE_POS).isEmpty();
            }
            if (free) {
                return GOLEM_TURNS[i];
            }
        }
        return 0f;
    }

    /**
     * Brass sockets where network pipes dock onto a two-block-tall jar (world-aligned pixels, {@code Y 0..32}).
     * Returns whether a pipe docks from above.
     */
    static boolean jarSockets(VertexConsumer vc, PoseStack.Pose p, Level level, BlockPos pos, int light) {
        boolean above = false;
        for (int half = 0; half < 2; half++) {
            for (Direction d : DIRS) {
                if (d == Direction.DOWN || (d == Direction.UP && half == 0)) {
                    continue;
                }
                SOCKET_POS.set(pos.getX() + d.getStepX(), pos.getY() + half + d.getStepY(), pos.getZ() + d.getStepZ());
                BlockState n = level.getBlockState(SOCKET_POS);
                if (!(n.getBlock() instanceof SnowPipeBlock)
                        || n.getValue(SnowPipeBlock.LINKS.get(d.getOpposite())) != SnowPipeBlock.Link.DEVICE) {
                    continue;
                }
                if (d == Direction.UP) {
                    above = true;
                    box(vc, p, 4.4f, 29.4f, 4.4f, 11.6f, 32f, 11.6f, BRASS, 0xFFE8C878, light);
                    continue;
                }
                // from the block's face 3 px in (to the glass), around the pipe's axis at the middle of the half
                float y = half * 16 + 8;
                float a0 = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 13f : 0f;
                float a1 = a0 + 3f;
                if (d.getAxis() == Direction.Axis.X) {
                    box(vc, p, a0, y - 3.6f, 4.4f, a1, y + 3.6f, 11.6f, BRASS, 0xFFE8C878, light);
                } else {
                    box(vc, p, 4.4f, y - 3.6f, a0, 11.6f, y + 3.6f, a1, BRASS, 0xFFE8C878, light);
                }
            }
        }
        return above;
    }

    /** Degrees a jar/reactor valve wheel has turned: a quarter turn every 70 ticks while active, still when empty. */
    static float valveTurnAngle(float time, boolean on) {
        if (!on) {
            return 0f;
        }
        float cycle = time / 70f;
        float k = cycle - (float) Math.floor(cycle);
        float ease = k < 0.25f ? Mth.sin(k / 0.25f * Mth.HALF_PI) : 1f;
        return ((float) Math.floor(cycle) + ease) * 90f;
    }

    /** Cyan rune colour for jars and reactors: dim when empty, breathing softly while holding Source. */
    static int cyanRuneColor(float time, boolean on) {
        float glow = on ? 0.55f + 0.45f * (0.8f + 0.2f * Mth.sin(time * 0.08f)) : 0.18f;
        return 0xFF000000 | ((int) (0x50 * glow) << 16) | ((int) (0xF0 * glow) << 8) | (int) (0xF0 * glow);
    }

    /**
     * 3D brass-caged horizontal cryo sight-tube for small machine plinths and the Giga Jar, replacing stretched 2D rune strips.
     * Draws a dark iron trough, stepped brass end collars, glowing capillary frost fluid, travelling energy beads, a sliding
     * brass pressure collar, and vertical brass guard ribs without coplanar Z-fighting.
     */
    static void plinthSightTube(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float wallZ,
                                int color, boolean active, float phase, float stroke, int light, boolean detail) {
        TextureAtlasSprite darkSprite = sprite(DARK), brassSprite = sprite(BRASS), iceSprite = sprite(ICE);
        // 1. Dark recessed iron trough and top/bottom trim rails
        box(vc, p, x0 + 0.35f, y0 + 0.12f, wallZ - 0.12f, x1 - 0.35f, y1 - 0.12f, wallZ + 0.04f, darkSprite, WHITE, light);
        box(vc, p, x0 + 0.40f, y1 - 0.28f, wallZ - 0.34f, x1 - 0.40f, y1, wallZ + 0.02f, darkSprite, 0xFF3E4248, light);
        box(vc, p, x0 + 0.40f, y0, wallZ - 0.34f, x1 - 0.40f, y0 + 0.28f, wallZ + 0.02f, darkSprite, 0xFF3E4248, light);

        // 2. Stepped warm brass end collars (untinted by cryo color)
        box(vc, p, x0, y0 - 0.06f, wallZ - 0.50f, x0 + 0.85f, y1 + 0.06f, wallZ + 0.04f, brassSprite, DIM_BRASS, light);
        box(vc, p, x1 - 0.85f, y0 - 0.06f, wallZ - 0.50f, x1, y1 + 0.06f, wallZ + 0.04f, brassSprite, DIM_BRASS, light);
        box(vc, p, x0 + 0.85f, y0 + 0.20f, wallZ - 0.40f, x0 + 1.15f, y1 - 0.20f, wallZ + 0.02f, brassSprite, LIGHT_BRASS, light);
        box(vc, p, x1 - 1.15f, y0 + 0.20f, wallZ - 0.40f, x1 - 0.85f, y1 - 0.20f, wallZ + 0.02f, brassSprite, LIGHT_BRASS, light);

        // 3. Horizontal frosted capillary fluid column and upper specular glint
        float innerX0 = x0 + 1.10f;
        float innerX1 = x1 - 1.10f;
        float innerLen = innerX1 - innerX0;
        if (innerLen <= 0.8f) {
            return;
        }
        float midY = (y0 + y1) * 0.5f;
        float tubeHalf = Math.max(0.45f, (y1 - y0 - 0.85f) * 0.5f);
        int fluidLight = active ? LightCoordsUtil.FULL_BRIGHT : light;
        int fluidCol = active ? scaleColor(color, 0.78f) : 0xFF1A2830;
        int glintCol = active ? brightenColor(color, 0.45f) : 0xFF4C606A;
        box(vc, p, innerX0, midY - tubeHalf, wallZ - 0.28f, innerX1, midY + tubeHalf, wallZ - 0.14f,
                iceSprite, fluidCol, fluidLight);
        box(vc, p, innerX0, midY + tubeHalf * 0.35f, wallZ - 0.31f, innerX1, midY + tubeHalf * 0.85f, wallZ - 0.29f,
                iceSprite, glintCol, fluidLight);

        if (!detail) {
            return;
        }

        // 4. Travelling frost-energy beads behind the brass cage
        if (active) {
            int beadCount = Math.max(2, Math.round(innerLen / 3.8f));
            float travelMin = innerX0 + 0.35f;
            float travelMax = innerX1 - 0.35f;
            int beadCol = brightenColor(color, 0.70f);
            for (int i = 0; i < beadCount; i++) {
                float t;
                if (stroke != 0f) {
                    t = Mth.clamp((i + 0.5f) / beadCount + 0.16f * stroke + 0.04f * Mth.sin(phase * 0.3f + i), 0.06f, 0.94f);
                } else {
                    float raw = (phase * 0.022f + (float) i / beadCount) % 1f;
                    t = raw < 0f ? raw + 1f : raw;
                }
                float edge = smoothstep(Math.min(t, 1f - t) / 0.12f);
                if (edge > 0.05f) {
                    float bx = Mth.lerp(t, travelMin, travelMax);
                    float by = midY + tubeHalf * 0.18f * Mth.sin(phase * 0.18f + i * 2.1f);
                    float bw = 0.52f * edge;
                    float bh = tubeHalf * 0.62f * edge;
                    box(vc, p, bx - bw, by - bh, wallZ - 0.36f, bx + bw, by + bh, wallZ - 0.30f,
                            iceSprite, beadCol, LightCoordsUtil.FULL_BRIGHT);
                }
            }
        }

        // 5. Sliding brass pressure-meniscus collar
        float ringMin = innerX0 + 0.7f;
        float ringMax = innerX1 - 0.7f;
        float ringX = !active
                ? ringMin
                : (stroke != 0f
                        ? Mth.lerp(0.5f + 0.32f * stroke, ringMin, ringMax)
                        : Mth.lerp(0.5f + 0.24f * Mth.sin(phase * 0.045f) + 0.08f * Mth.sin(phase * 0.11f), ringMin, ringMax));
        box(vc, p, ringX - 0.24f, midY - tubeHalf - 0.16f, wallZ - 0.43f,
                ringX + 0.24f, midY + tubeHalf + 0.16f, wallZ - 0.37f, brassSprite, LIGHT_BRASS, light);

        // 6. Vertical brass protective guard ribs standing in front of glass and sliding collar
        int ribCount = Math.max(2, Math.round(innerLen / 3.6f) - 1);
        for (int i = 1; i <= ribCount; i++) {
            float rx = Mth.lerp((float) i / (ribCount + 1), innerX0, innerX1);
            box(vc, p, rx - 0.17f, y0 + 0.02f, wallZ - 0.47f,
                    rx + 0.17f, y1 - 0.02f, wallZ - 0.44f, brassSprite, DIM_BRASS, light);
        }
    }

    private static int scaleColor(int argb, float scale) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, (int) (((argb >>> 16) & 0xFF) * scale));
        int g = Math.min(255, (int) (((argb >>> 8) & 0xFF) * scale));
        int b = Math.min(255, (int) ((argb & 0xFF) * scale));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int brightenColor(int argb, float towardWhite) {
        int a = (argb >>> 24) & 0xFF;
        int r = (int) Mth.lerp(towardWhite, (argb >>> 16) & 0xFF, 255f);
        int g = (int) Mth.lerp(towardWhite, (argb >>> 8) & 0xFF, 255f);
        int b = (int) Mth.lerp(towardWhite, argb & 0xFF, 255f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Bracketed golem platform on a machine's right side: dark grated deck from {@code x0} to {@code x1} (top at {@code y}),
     * bolted brass wall plate, and two diagonal brass struts down to the plinth at {@code (footX, footY)}.
     */
    static void platform(VertexConsumer vc, PoseStack pose, float x0, float x1, float y, float z0, float z1, float footY, float footX,
                         int light) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite darkSprite = sprite(DARK), brassSprite = sprite(BRASS);
        box(vc, p, x0, y - 0.6f, z0, x1, y, z1, darkSprite, WHITE, light);
        box(vc, p, x0 - 0.2f, y - 0.8f, z0 - 0.2f, x0 + 0.6f, y + 0.2f, z1 + 0.2f, brassSprite, WHITE, light);
        // the bracket plate on the frame with two bolts
        box(vc, p, x1 - 0.5f, y - 2.4f, z0 + 0.2f, x1, y + 0.6f, z1 - 0.2f, brassSprite, 0xFFD8B880, light);
        box(vc, p, x1 - 0.8f, y - 1.6f, z0 + 0.8f, x1 - 0.4f, y - 1.2f, z0 + 1.2f, darkSprite, WHITE, light);
        box(vc, p, x1 - 0.8f, y - 1.6f, z1 - 1.2f, x1 - 0.4f, y - 1.2f, z1 - 0.8f, darkSprite, WHITE, light);
        // two struts from under the deck's outer edge down to the plinth
        limb(vc, pose, x0 + 0.6f, y - 0.6f, z0 + 0.5f, footX, footY, z0 + 0.5f, 0.55f, BRASS, light);
        limb(vc, pose, x0 + 0.6f, y - 0.6f, z1 - 0.5f, footX, footY, z1 - 0.5f, 0.55f, BRASS, light);
        box(vc, p, footX - 0.3f, footY - 0.5f, z0 + 0.1f, footX + 0.3f, footY + 0.5f, z1 - 0.1f, brassSprite, 0xFFC8A060, light);
    }

    /** Brass hand wheel in the YZ plane (axle along X) at {@code (x, y, z)} pixels, turned by {@code angle} degrees. */
    static void wheelX(VertexConsumer vc, PoseStack pose, float x, float y, float z, float r, float angle, int light) {
        pose.pushPose();
        pose.translate(x * PIXEL, y * PIXEL, z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brassSprite = sprite(BRASS);
        box(vc, p, -0.5f, -0.35f, -r, 0.5f, 0.35f, r, brassSprite, WHITE, light);
        box(vc, p, -0.5f, -r, -0.35f, 0.5f, r, 0.35f, brassSprite, WHITE, light);
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f;
            float cy = Mth.sin(a) * r, cz = Mth.cos(a) * r;
            box(vc, p, -0.45f, cy - 0.45f, cz - 0.45f, 0.45f, cy + 0.45f, cz + 0.45f, brassSprite, 0xFFF0D080, light);
        }
        box(vc, p, -0.7f, -0.6f, -0.6f, 0.7f, 0.6f, 0.6f, DARK, WHITE, light);
        pose.popPose();
    }

    /** Brass hand wheel in the XY plane (axle along Z) at {@code (x, y, z)} pixels, turned by {@code angle} degrees. */
    static void wheelZ(VertexConsumer vc, PoseStack pose, float x, float y, float z, float r, float angle, int light) {
        pose.pushPose();
        pose.translate(x * PIXEL, y * PIXEL, z * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite brassSprite = sprite(BRASS);
        box(vc, p, -r, -0.35f, -0.4f, r, 0.35f, 0.4f, brassSprite, WHITE, light);
        box(vc, p, -0.35f, -r, -0.4f, 0.35f, r, 0.4f, brassSprite, WHITE, light);
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f;
            float cx = Mth.cos(a) * r, cy = Mth.sin(a) * r;
            box(vc, p, cx - 0.5f, cy - 0.5f, -0.45f, cx + 0.5f, cy + 0.5f, 0.45f, brassSprite, LIGHT_BRASS, light);
        }
        box(vc, p, -0.7f, -0.7f, -0.6f, 0.7f, 0.7f, 0.6f, DARK, WHITE, light);
        pose.popPose();
    }

    /** Renders a scaled block standing with the middle of its base at {@code (x, y, z)} pixels, rotated by {@code yaw} degrees. */
    static void scaledBlock(PoseStack pose, MultiBufferSource buffers, BlockState state, float x, float y, float z, float scale,
                            float yaw, int light) {
        pose.pushPose();
        pose.translate(x * PIXEL, y * PIXEL, z * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(scale, scale, scale);
        pose.translate(-0.5f, 0f, -0.5f);
        BerBuffers.block(buffers, state, pose, light);
        pose.popPose();
    }
}
