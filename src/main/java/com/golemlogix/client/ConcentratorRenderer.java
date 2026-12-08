package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.SchematicConcentratorBlockEntity;
import com.golemlogix.blocks.SchematicConcentratorBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.GlowTypes;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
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
 * Pure 16x16 Cryo Schematic Concentrator renderer:
 * <ul>
 *   <li>Rotating concentric brass-and-frost runic lens rings ({@code concentrator_holo.png}) seated cleanly behind the prism.</li>
 *   <li>Luminous 16x16 beveled octagonal frost-crystal cabochon ({@code cm16_conc_crystal}) rotating inside the Fresnel lens well.</li>
 *   <li>Five engraved glowing copper punch cards ({@code concentrator_card.png}) fanning out from the lens beam when open.</li>
 *   <li>Lower physical copper punch card ({@code enc16_card}) smoothly gliding out of the recessed brass slot when open.</li>
 *   <li>Two 3D mechanical brass toggle levers flanking the bottom punch-card slot that smoothly pivot with {@code holo}.</li>
 * </ul>
 */
public class ConcentratorRenderer extends LegacyBer<SchematicConcentratorBlockEntity> {
    private static final Identifier HOLO = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/concentrator_holo.png");
    private static final Identifier CARD = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/concentrator_card.png");
    private static final Identifier BRASS = modBlock("cm16_aged_brass");
    private static final Identifier IRON = modBlock("j16_iron");
    private static final Identifier CRYSTAL = modBlock("cm16_conc_crystal");
    private static final Identifier SLOT_CARD = modBlock("enc16_card");

    private static final int WHITE = 0xFFFFFFFF;
    private static final float LENS_X = 8.0f;
    private static final float LENS_Y = 9.3f;
    private static final float LEVER_Y = 2.35f;
    private static final float LEVER_LEFT_X = 13.05f;
    private static final float LEVER_RIGHT_X = 2.95f;

    private record Meshes(int atlasEpoch,
                          BerBuffers.Baked crystalPrism,
                          BerBuffers.Baked slotCard,
                          BerBuffers.Baked leverEscutcheon,
                          BerBuffers.Baked leverArm) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    public ConcentratorRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    BerBuffers.bake(ConcentratorRenderer::bakeCrystalPrism),
                    BerBuffers.bake(ConcentratorRenderer::bakeSlotCard),
                    BerBuffers.bake(ConcentratorRenderer::bakeLeverEscutcheon),
                    BerBuffers.bake(ConcentratorRenderer::bakeLeverArm)
            );
        }
        return meshes;
    }

    /** Bakes a crisp, luminous 16x16 faceted cryo-crystal cabochon that stays jewel-bright from every spin angle. */
    private static void bakeCrystalPrism(VertexConsumer vc, PoseStack pose) {
        bakeCabochon(vc, pose, sprite(CRYSTAL), 1.10f, 0.27f,
                new int[]{0xFFFFFFFF, 0xFFF4FFFF, 0xFFD8FCFF, 0xFFB6F4FF, 0xFF8EE8FA, 0xFF68DAF2, 0xFF4CC8E8});
    }

    /** Bakes a crisp punched copper schematic card that glides out of the lower 16px ejection slot when open. */
    private static void bakeSlotCard(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite card = sprite(SLOT_CARD);
        box(vc, pose.last(), -2.2f, -0.14f, -1.6f, 2.2f, 0.14f, 1.6f, card, WHITE, 0);
    }

    private static void bakeCabochon(VertexConsumer vc, PoseStack pose, TextureAtlasSprite crystal,
                                     float rOuter, float rz, int[] colors) {
        float u0 = crystal.getU0(), v0 = crystal.getV0(), u1 = crystal.getU1(), v1 = crystal.getV1();
        float[] radii = {0f, rOuter * 0.40f, rOuter * 0.75f, rOuter, rOuter * 0.75f, rOuter * 0.40f, 0f};
        float[] zs = {-rz, -rz * 0.88f, -rz * 0.55f, 0f, rz * 0.55f, rz * 0.88f, rz};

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
                if (frontHalf) {
                    ny = Math.max(ny, 0.25f);
                    nz = Math.min(nz, -0.78f);
                    float nInv = Mth.invSqrt(nx * nx + ny * ny + nz * nz);
                    nx *= nInv;
                    ny *= nInv;
                    nz *= nInv;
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
        box(vc, p, -0.78f, -0.78f, -0.26f, 0.78f, 0.78f, 0.02f, brass, WHITE, 0);
        box(vc, p, -0.42f, -0.42f, -0.42f, 0.42f, 0.42f, -0.22f, iron, WHITE, 0);
    }

    private static void bakeLeverArm(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.17f, 0.0f, -0.17f, 0.17f, 1.38f, 0.17f, brass, WHITE, 0);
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
        renderToggleLever(buffers, cutout, m, pose, LEVER_LEFT_X, 1.00f, 1f, holo, frontLight);
        renderToggleLever(buffers, cutout, m, pose, LEVER_RIGHT_X, 1.00f, -1f, holo, frontLight);

        // 1b. Physical engraved copper punch card smoothly sliding out of the recessed lower brass slot when open
        if (holo > 0.01f) {
            float slideZ = Mth.lerp(holo, 2.40f, -0.60f);
            float flutter = Mth.sin(time * 0.18f) * 1.2f * holo;
            pose.pushPose();
            pose.translate(LENS_X * PIXEL, 2.40f * PIXEL, slideZ * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(2.5f * holo + flutter));
            m.slotCard().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        // 2. Luminous 16x16 beveled frost-crystal cabochon inside the center of the Fresnel lens well
        float prismBob = Mth.sin(time * 0.08f) * 0.06f;
        pose.pushPose();
        pose.translate(LENS_X * PIXEL, (LENS_Y + prismBob) * PIXEL, 0.44f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.05f) * 5f));
        pose.mulPose(Axis.YP.rotationDegrees(Mth.cos(time * 0.05f) * 5f));
        pose.mulPose(Axis.ZP.rotationDegrees(spin * 1.25f));
        m.crystalPrism().draw(buffers, cutout, pose.last(), LightCoordsUtil.FULL_BRIGHT, 0);
        pose.popPose();

        // 3. Rotating concentric brass-and-frost runic lens rings cleanly behind the crystal
        pose.pushPose();
        pose.translate(LENS_X * PIXEL, LENS_Y * PIXEL, 0f);
        VertexConsumer vc = buffers.getBuffer(GlowTypes.glow(HOLO));
        float bright = 0.58f + 0.42f * holo + 0.05f * Mth.sin(time * 0.15f);
        disc(vc, pose, 3.16f, spin, bright, 0.84f);
        disc(vc, pose, 2.38f, -spin * 1.7f, bright * 0.84f, 0.76f);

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
                                          float xPx, float zPx, float sideSign, float holo, int light) {
        pose.pushPose();
        pose.translate(xPx * PIXEL, LEVER_Y * PIXEL, zPx * PIXEL);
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
