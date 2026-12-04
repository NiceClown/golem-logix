package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.SchematicConcentratorBlockEntity;
import com.golemlogix.blocks.SchematicConcentratorBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.GlowTypes;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.PixelMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Cryo Schematic Concentrator renderer:
 * <ul>
 *   <li>Rotating concentric brass-and-frost runic lens rings ({@code concentrator_holo.png}) inside the front Fresnel lens well.</li>
 *   <li>Recessed, softly beveled octagonal frost-crystal cabochon ({@code concentrator_crystal_soft.png}) rotating gently inside the lens well.</li>
 *   <li>Five engraved glowing copper punch cards ({@code concentrator_card.png}) fanning out from the lens beam when open.</li>
 *   <li>Two 3D mechanical brass toggle levers flanking the bottom punch-card slot that smoothly pivot with {@code holo}.</li>
 * </ul>
 */
public class ConcentratorRenderer extends LegacyBer<SchematicConcentratorBlockEntity> {
    private static final Identifier HOLO = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/concentrator_holo.png");
    private static final Identifier CARD = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/concentrator_card.png");
    private static final Identifier BRASS = modBlock("hoist_brass");
    private static final Identifier IRON = modBlock("concentrator_iron");
    private static final Identifier CRYSTAL = modBlock("concentrator_crystal_soft");

    private static final int WHITE = 0xFFFFFFFF;
    private static final float LENS_X = 8.0f;
    private static final float LENS_Y = 9.3f;
    private static final float LEVER_Y = 2.35f;
    private static final float LEVER_LEFT_X = 13.05f;
    private static final float LEVER_RIGHT_X = 2.95f;

    private record Meshes(TextureAtlasSprite atlasMark,
                          BerBuffers.Baked crystalPrism,
                          BerBuffers.Baked leverEscutcheon,
                          BerBuffers.Baked leverArm) {
    }

    private static Meshes meshes;

    public ConcentratorRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static Meshes meshes() {
        TextureAtlasSprite mark = sprite(BRASS);
        if (meshes == null || meshes.atlasMark() != mark) {
            meshes = new Meshes(
                    mark,
                    BerBuffers.bake(ConcentratorRenderer::bakeCrystalPrism),
                    BerBuffers.bake(ConcentratorRenderer::bakeLeverEscutcheon),
                    BerBuffers.bake(ConcentratorRenderer::bakeLeverArm)
            );
        }
        return meshes;
    }

    /** Bakes a flatter, softly beveled octagonal frost-crystal cabochon centered at origin (pixel units). */
    private static void bakeCrystalPrism(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite crystal = sprite(CRYSTAL);
        float u0 = crystal.getU0(), v0 = crystal.getV0(), u1 = crystal.getU1(), v1 = crystal.getV1();
        float rOuter = 1.12f;
        float rz = 0.33f;
        // Front-to-back profile rings (radius, z, argb tint) forming a rounded octagonal cabochon
        float[] radii = {0f, 0.44f, 0.84f, rOuter, 0.84f, 0.44f, 0f};
        float[] zs = {-rz, -0.29f, -0.18f, 0f, 0.18f, 0.29f, rz};
        int[] colors = {0xFFFFFFFF, 0xFFFAFEFF, 0xFFEAFAFF, 0xFFD4F3FF, 0xFFB8E8FA, 0xFFA4DDF4, 0xFF94D2EE};

        int sides = 8;
        float[] cos = new float[sides];
        float[] sin = new float[sides];
        for (int i = 0; i < sides; i++) {
            float angle = (i + 0.5f) * (Mth.TWO_PI / sides);
            cos[i] = Mth.cos(angle);
            sin[i] = Mth.sin(angle);
        }

        PoseStack.Pose p = pose.last();
        for (int ring = 0; ring < radii.length - 1; ring++) {
            float rA = radii[ring], zA = zs[ring];
            float rB = radii[ring + 1], zB = zs[ring + 1];
            int col = colors[ring];
            // Front half expands (rA < rB) and faces -Z; back half contracts (rA > rB) and faces +Z
            boolean frontHalf = rA < rB;
            for (int i = 0; i < sides; i++) {
                int j = (i + 1) % sides;
                float ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz;
                if (frontHalf) {
                    ax = rB * cos[j]; ay = rB * sin[j]; az = zB;
                    bx = rB * cos[i]; by = rB * sin[i]; bz = zB;
                    cx = rA * cos[i]; cy = rA * sin[i]; cz = zA;
                    dx = rA * cos[j]; dy = rA * sin[j]; dz = zA;
                } else {
                    ax = rA * cos[i]; ay = rA * sin[i]; az = zA;
                    bx = rA * cos[j]; by = rA * sin[j]; bz = zA;
                    cx = rB * cos[j]; cy = rB * sin[j]; cz = zB;
                    dx = rB * cos[i]; dy = rB * sin[i]; dz = zB;
                }
                // Outward normal via (b - a) x (d - a)
                float ux = bx - ax, uy = by - ay, uz = bz - az;
                float vx = dx - ax, vy = dy - ay, vz = dz - az;
                float nx = uy * vz - uz * vy;
                float ny = uz * vx - ux * vz;
                float nz = ux * vy - uy * vx;
                float lenSq = nx * nx + ny * ny + nz * nz;
                if (lenSq > 1e-8f) {
                    float inv = Mth.invSqrt(lenSq);
                    nx *= inv;
                    ny *= inv;
                    nz *= inv;
                } else {
                    nx = 0f;
                    ny = 0f;
                    nz = frontHalf ? -1f : 1f;
                }
                cabochonVertex(vc, p, ax, ay, az, rOuter, u0, v0, u1, v1, col, nx, ny, nz);
                cabochonVertex(vc, p, bx, by, bz, rOuter, u0, v0, u1, v1, col, nx, ny, nz);
                cabochonVertex(vc, p, cx, cy, cz, rOuter, u0, v0, u1, v1, col, nx, ny, nz);
                cabochonVertex(vc, p, dx, dy, dz, rOuter, u0, v0, u1, v1, col, nx, ny, nz);
            }
        }
    }

    private static void cabochonVertex(VertexConsumer vc, PoseStack.Pose p, float xPx, float yPx, float zPx,
                                       float rOuter, float u0, float v0, float u1, float v1,
                                       int color, float nx, float ny, float nz) {
        float u = Mth.lerp(0.5f + 0.46f * (xPx / rOuter), u0, u1);
        float v = Mth.lerp(0.5f - 0.46f * (yPx / rOuter), v0, v1);
        vc.addVertex(p, xPx * PIXEL, yPx * PIXEL, zPx * PIXEL)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(p, nx, ny, nz);
    }

    private static void bakeLeverEscutcheon(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        PoseStack.Pose p = pose.last();
        // Brass mounting rosette embedded into core wall at z=0.85 (extends back to 0.87)
        box(vc, p, -0.78f, -0.78f, -0.26f, 0.78f, 0.78f, 0.02f, brass, WHITE, 0);
        // Iron pivot socket collar inset cleanly into the rosette (no coplanar face at -0.26)
        box(vc, p, -0.42f, -0.42f, -0.42f, 0.42f, 0.42f, -0.22f, iron, WHITE, 0);
    }

    private static void bakeLeverArm(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        PoseStack.Pose p = pose.last();
        // Brass toggle lever shaft
        box(vc, p, -0.17f, 0.0f, -0.17f, 0.17f, 1.38f, 0.17f, brass, WHITE, 0);
        // Wrought-iron grip tip
        box(vc, p, -0.25f, 1.30f, -0.25f, 0.25f, 1.72f, 0.25f, iron, WHITE, 0);
    }

    @Override
    public int getViewDistance() {
        return 40;
    }

    @Override
    public AABB getRenderBoundingBox(SchematicConcentratorBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.6);
    }

    @Override
    public void render(SchematicConcentratorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (!be.getBlockState().hasProperty(SchematicConcentratorBlock.FACING) || be.getLevel() == null) {
            return;
        }
        Direction facing = be.getBlockState().getValue(SchematicConcentratorBlock.FACING);
        float holo = PixelMesh.smoothstep(Mth.lerp(partialTick, be.holoPrev, be.holo));
        float spin = Mth.lerp(partialTick, be.spinPrev, be.spin);
        float time = (be.getLevel().getGameTime() % 72000L) + partialTick;
        int frontLight = MachineParts.frontLight(be.getLevel(), be.getBlockPos(), facing);

        Meshes m = meshes();
        RenderType cutout = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Two 3D mechanical brass toggle levers flanking the bottom punch-card slot
        renderToggleLever(buffers, cutout, m, pose, LEVER_LEFT_X, 1f, holo, frontLight);
        renderToggleLever(buffers, cutout, m, pose, LEVER_RIGHT_X, -1f, holo, frontLight);

        // 2. Recessed softly beveled frost-crystal cabochon inside the center of the Fresnel lens well
        float prismBob = Mth.sin(time * 0.08f) * 0.06f;
        pose.pushPose();
        pose.translate(LENS_X * PIXEL, (LENS_Y + prismBob) * PIXEL, 0.38f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.05f) * 5f));
        pose.mulPose(Axis.YP.rotationDegrees(Mth.cos(time * 0.05f) * 5f));
        pose.mulPose(Axis.ZP.rotationDegrees(spin * 1.25f));
        m.crystalPrism().draw(buffers, cutout, pose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
        pose.popPose();

        // 3. Rotating concentric brass-and-frost runic lens rings (centered at lens well)
        pose.pushPose();
        pose.translate(LENS_X * PIXEL, LENS_Y * PIXEL, 0f);
        VertexConsumer vc = buffers.getBuffer(GlowTypes.glow(HOLO));
        float bright = 0.58f + 0.42f * holo + 0.05f * Mth.sin(time * 0.15f);
        disc(vc, pose, 3.45f, spin, bright, 0.55f);
        disc(vc, pose, 2.65f, -spin * 1.7f, bright * 0.78f, 0.42f);

        // 4. Five engraved glowing copper punch cards fanning out from the lens beam when open
        if (holo > 0.01f) {
            VertexConsumer cards = buffers.getBuffer(GlowTypes.glow(CARD));
            for (int k = 0; k < 5; k++) {
                float fanYaw = (k - 2) * 18f * holo;
                float fanRoll = (k - 2) * -8f * holo;
                float bob = Mth.sin(time * 0.12f + k * 1.3f) * 0.35f;
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(fanYaw));
                pose.translate(0f,
                        (0.6f + bob - Math.abs(k - 2) * 0.45f) * PIXEL * holo,
                        (-2.2f - 4.8f * holo - k * 0.06f) * PIXEL);
                pose.mulPose(Axis.ZP.rotationDegrees(fanRoll));
                pose.mulPose(Axis.XP.rotationDegrees(-8f));
                float s = holo;
                quad(cards, pose, -2.1f * s, -2.8f * s, 2.1f * s, 2.8f * s,
                        0f, 0f, 1f, 1f, holo * (k == 2 ? 1f : 0.82f));
                pose.popPose();
            }
        }
        pose.popPose();

        pose.popPose();
    }

    private static void renderToggleLever(MultiBufferSource buffers, RenderType cutout, Meshes m, PoseStack pose,
                                          float xPx, float sideSign, float holo, int light) {
        pose.pushPose();
        pose.translate(xPx * PIXEL, LEVER_Y * PIXEL, 0.85f * PIXEL);
        m.leverEscutcheon().draw(buffers, cutout, pose.last(), light, 0);

        pose.translate(0f, 0f, -0.35f * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(sideSign * (14f - 28f * holo)));
        pose.mulPose(Axis.XP.rotationDegrees(-16f - 28f * holo));
        m.leverArm().draw(buffers, cutout, pose.last(), light, 0);
        pose.popPose();
    }

    private static void disc(VertexConsumer vc, PoseStack pose, float r, float angle, float bright, float zPx) {
        pose.pushPose();
        pose.translate(0f, 0f, zPx * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        quad(vc, pose, -r, -r, r, r, 0f, 0f, 1f, 1f, bright);
        pose.popPose();
    }

    /** A square facing -Z (towards someone looking at the front), in pixels; brightness multiplies the colour. */
    private static void quad(VertexConsumer vc, PoseStack pose, float x0, float y0, float x1, float y1,
                             float u0, float v0, float u1, float v1, float bright) {
        int c = Math.max(0, Math.min(255, (int) (255 * bright)));
        int color = 0xFF000000 | (c << 16) | (c << 8) | c;
        PoseStack.Pose p = pose.last();
        vertex(vc, p, x1 * PIXEL, y0 * PIXEL, u0, v1, color);
        vertex(vc, p, x0 * PIXEL, y0 * PIXEL, u1, v1, color);
        vertex(vc, p, x0 * PIXEL, y1 * PIXEL, u1, v0, color);
        vertex(vc, p, x1 * PIXEL, y1 * PIXEL, u0, v0, color);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float u, float v, int color) {
        vc.addVertex(p, x, y, 0f).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0f, 0f, -1f);
    }
}
