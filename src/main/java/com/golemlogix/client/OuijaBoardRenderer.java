package com.golemlogix.client;

import com.golemlogix.blockentity.OuijaBoardBlockEntity;
import com.golemlogix.blocks.OuijaBoardBlock;
import com.golemlogix.client.render.Baked;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.BRASS;
import static com.golemlogix.client.MachineParts.DARK;
import static com.golemlogix.client.MachineParts.LIGHT_BRASS;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.scaledRgb;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Spirit-Fire Ouija Crucible renderer:
 * <ul>
 *   <li>Tabletop pedestal and Ouija board ({@code ouija_board_top.png}, {@code ouija_board_side.png} + pulsing {@code _glow.png}).</li>
 *   <li>Gliding planchette ({@code ouija_planchette.png}) and active input item on the board surface.</li>
 *   <li>2 miniature copper golems ({@link CopperGolemPuppet}) and 1 miniature snow golem ({@link SnowmanPuppet})
 *       around the board guiding the planchette and item as {@code progress / maxProgress} advances.</li>
 * </ul>
 */
public class OuijaBoardRenderer implements BlockEntityRenderer<OuijaBoardBlockEntity> {
    private static final ResourceLocation TOP_TEX = modBlock("ouija_board_top");
    private static final ResourceLocation TOP_GLOW_TEX = modBlock("ouija_board_top_glow");
    private static final ResourceLocation SIDE_TEX = modBlock("ouija_board_side");
    private static final ResourceLocation SIDE_GLOW_TEX = modBlock("ouija_board_side_glow");
    private static final ResourceLocation PLANCHETTE_TEX = modBlock("ouija_planchette");
    private static final ResourceLocation GLOW = mcBlock("white_concrete");

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final float RITUAL_CYCLE_TICKS = 120.0f;
    private static final float[][] RUNE_WAYPOINTS = {
            {5.8f, 6.0f},
            {10.2f, 6.0f},
            {10.0f, 10.0f},
            {6.0f, 10.0f}
    };
    private static final double CREW_SIGHT_SQ = 40.0 * 40.0;

    private static final Vector3f SCRATCH_FWD = new Vector3f();
    private static final Vector3f SCRATCH_POS = new Vector3f();
    private static final Vector3f SNOW_REST_L = new Vector3f(7.5f, 8.0f, 3.5f);
    private static final Vector3f SNOW_REST_R = new Vector3f(-7.5f, 8.0f, 3.5f);

    private record Meshes(TextureAtlasSprite atlasMark, Baked board) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        TextureAtlasSprite mark = sprite(TOP_TEX);
        if (meshes == null || meshes.atlasMark() != mark) {
            meshes = new Meshes(mark, Baked.bake(OuijaBoardRenderer::bakeBoard));
        }
        return meshes;
    }

    public OuijaBoardRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public AABB getRenderBoundingBox(OuijaBoardBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 0.15, p.getY(), p.getZ() - 0.15, p.getX() + 1.15, p.getY() + 1.25, p.getZ() + 1.15);
    }

    @Override
    public int getViewDistance() {
        return 80;
    }

    @Override
    public void render(OuijaBoardBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(OuijaBoardBlock.FACING)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        int light = LevelRenderer.getLightColor(level, pos.above());
        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 53L)) % 72000L) + partialTick;
        boolean working = be.clientWorking || work > 0.05f;
        Direction facing = state.getValue(OuijaBoardBlock.FACING);

        Meshes baked = meshes();
        RenderType solid = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer vc = buffers.getBuffer(solid);

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.board().draw(buffers, solid, p, light, 0);
        renderGlowOverlays(vc, p, working, be.clientFireCharges > 0, time, light);

        // Slow, deliberate 6-second 4-waypoint rune circuit decoupled from Co-Processor speedup
        float segTicks = RITUAL_CYCLE_TICKS / 4.0f;
        float cyclePos = (time % RITUAL_CYCLE_TICKS) / segTicks;
        int seg = ((int) cyclePos) & 3;
        int nextSeg = (seg + 1) & 3;
        float localT = cyclePos - (int) cyclePos;
        boolean isMoving = working && localT > 0.30f;
        float moveT = 0f;
        if (localT > 0.30f) {
            float u = (localT - 0.30f) / 0.70f;
            moveT = u * u * (3f - 2f * u);
        }
        float stepPhase = isMoving ? moveT * Mth.TWO_PI * 2f : 0f;

        float px, pz, planchetteYaw;
        if (working || work > 0.01f) {
            float cx = Mth.lerp(moveT, RUNE_WAYPOINTS[seg][0], RUNE_WAYPOINTS[nextSeg][0]);
            float cz = Mth.lerp(moveT, RUNE_WAYPOINTS[seg][1], RUNE_WAYPOINTS[nextSeg][1]);
            px = Mth.lerp(work, 8.0f, cx);
            pz = Mth.lerp(work, 8.0f, cz);
            planchetteYaw = work * Mth.cos((time / RITUAL_CYCLE_TICKS) * Mth.TWO_PI) * 14f;
        } else {
            px = 8.0f;
            pz = 8.0f;
            planchetteYaw = Mth.sin(time * 0.03f) * 3f;
        }

        // Planchette on board surface (Y=10.17)
        renderPlanchette(vc, pose, px, pz, planchetteYaw, light);

        // Active input item seated directly on top of the moving planchette
        ItemStack input = be.clientInputStack;
        if (!input.isEmpty()) {
            renderBoardItem(pose, buffers, level, input, px, pz, planchetteYaw, light);
        }

        // 2 Copper Golems + 1 Snow Golem tightly clustered around (px, pz), physically pushing together
        if (MachineParts.cameraDistSq(pose, 0.5f, 0.7f, 0.5f) < CREW_SIGHT_SQ) {
            renderCrew(pose, buffers, light, px, pz, working, work, isMoving, stepPhase, time);
        }

        pose.popPose();
    }

    private static void renderGlowOverlays(VertexConsumer vc, PoseStack.Pose p, boolean working, boolean hasFire,
                                           float time, int light) {
        float pulse = working
                ? (0.68f + 0.32f * Mth.sin(time * 0.24f))
                : hasFire ? (0.38f + 0.14f * Mth.sin(time * 0.07f)) : 0.20f;
        int col = working ? scaledRgb(0x64F8FF, pulse) : scaledRgb(0x38A8C8, pulse);
        int glowLight = (working || hasFire) ? LightTexture.FULL_BRIGHT : light;

        // Top rune glow (1:1 over ouija_board_top)
        TextureAtlasSprite topGlow = sprite(TOP_GLOW_TEX);
        Quads.top(vc, p, 0.5f * PIXEL, 0.5f * PIXEL, 15.5f * PIXEL, 15.5f * PIXEL, 10.03f * PIXEL,
                topGlow.getU0(), topGlow.getV0(), topGlow.getU1(), topGlow.getV1(), col, glowLight);

        // Plinth rune vents glow (aligned with rows 26..31 of ouija_board_side)
        TextureAtlasSprite sg = sprite(SIDE_GLOW_TEX);
        float u0 = sg.getU(1f / 16f), u1 = sg.getU(15f / 16f);
        float v0 = sg.getV(13f / 16f), v1 = sg.getV(1f);
        quad(vc, p, 15f, 0f, 0.96f, 1f, 0f, 0.96f, 1f, 3f, 0.96f, 15f, 3f, 0.96f, u0, v0, u1, v1, col, glowLight, 0, 0, -1);
        quad(vc, p, 1f, 0f, 15.04f, 15f, 0f, 15.04f, 15f, 3f, 15.04f, 1f, 3f, 15.04f, u0, v0, u1, v1, col, glowLight, 0, 0, 1);
        quad(vc, p, 0.96f, 0f, 1f, 0.96f, 0f, 15f, 0.96f, 3f, 15f, 0.96f, 3f, 1f, u0, v0, u1, v1, col, glowLight, -1, 0, 0);
        quad(vc, p, 15.04f, 0f, 15f, 15.04f, 0f, 1f, 15.04f, 3f, 1f, 15.04f, 3f, 15f, u0, v0, u1, v1, col, glowLight, 1, 0, 0);

        // Pedestal central plaque glow (aligned with rows 16..25 of ouija_board_side)
        float pu0 = sg.getU(3f / 16f), pu1 = sg.getU(13f / 16f);
        float pv0 = sg.getV(8f / 16f), pv1 = sg.getV(13f / 16f);
        quad(vc, p, 13f, 3f, 2.96f, 3f, 3f, 2.96f, 3f, 8f, 2.96f, 13f, 8f, 2.96f, pu0, pv0, pu1, pv1, col, glowLight, 0, 0, -1);
        quad(vc, p, 3f, 3f, 13.04f, 13f, 3f, 13.04f, 13f, 8f, 13.04f, 3f, 8f, 13.04f, pu0, pv0, pu1, pv1, col, glowLight, 0, 0, 1);

        // Subtle Spirit-Fire ember core inside the central well when lit
        if (working || hasFire) {
            TextureAtlasSprite glowSprite = sprite(GLOW);
            float sz = working ? (0.36f + 0.08f * Mth.sin(time * 0.3f)) : 0.25f;
            int fireCol = scaledRgb(working ? 0x5CEEFF : 0x2898C0, pulse);
            box(vc, p, 8f - sz, 10.01f, 8f - sz, 8f + sz, 10.09f, 8f + sz, glowSprite, fireCol, LightTexture.FULL_BRIGHT);
        }
    }

    private static void renderPlanchette(VertexConsumer vc, PoseStack pose, float px, float pz, float yawDeg, int light) {
        TextureAtlasSprite s = sprite(PLANCHETTE_TEX);
        pose.pushPose();
        pose.translate(px * PIXEL, 10.12f * PIXEL, pz * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
        float r = 2.15f * PIXEL;
        // Matching teardrop-shaped base layer underneath for clean 3D depth with zero rectangular corners
        Quads.top(vc, pose.last(), -r, -r, r, r, -0.05f * PIXEL, s.getU0(), s.getV0(), s.getU1(), s.getV1(), 0xFF6E4E34, light);
        Quads.top(vc, pose.last(), -r, -r, r, r, 0f, s.getU0(), s.getV0(), s.getU1(), s.getV1(), 0xFFFFFFFF, light);
        pose.popPose();
    }

    private static void renderBoardItem(PoseStack pose, MultiBufferSource buffers, Level level, ItemStack input,
                                        float px, float pz, float planchetteYaw, int light) {
        boolean isBlock = input.getItem() instanceof BlockItem;
        pose.pushPose();
        if (isBlock) {
            pose.translate(px * PIXEL, 10.13f * PIXEL + 0.12f, pz * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(planchetteYaw));
            pose.scale(0.24f, 0.24f, 0.24f);
        } else {
            pose.translate(px * PIXEL, 10.21f * PIXEL, pz * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(planchetteYaw));
            pose.mulPose(Axis.XP.rotationDegrees(90f));
            pose.scale(0.28f, 0.28f, 0.28f);
        }
        Minecraft.getInstance().getItemRenderer().renderStatic(input, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        pose.popPose();
    }

    private static void renderCrew(PoseStack pose, MultiBufferSource buffers, int light, float px, float pz,
                                   boolean working, float work, boolean isMoving, float stepPhase, float time) {
        float clusterScale = Mth.lerp(work, 1.32f, 1.0f);

        // Copper Golem 1 (back-right of planchette)
        float c1x = Mth.clamp(px - 2.75f * clusterScale, 2.35f, 13.65f);
        float c1z = Mth.clamp(pz + 1.65f * clusterScale, 2.35f, 13.65f);
        renderCopperGuide(pose, buffers, light, c1x, c1z, px, pz, working, work, isMoving, stepPhase, 0f, time);

        // Copper Golem 2 (back-center of planchette)
        float c2x = Mth.clamp(px + 0.35f * clusterScale, 2.35f, 13.65f);
        float c2z = Mth.clamp(pz + 3.15f * clusterScale, 2.35f, 13.65f);
        renderCopperGuide(pose, buffers, light, c2x, c2z, px, pz, working, work, isMoving, stepPhase, Mth.PI, time);

        // Snow Golem (left side of planchette, leaving front view of planchette, item, and all 3 pairs of goggles open)
        float sx = Mth.clamp(px + 2.95f * clusterScale, 2.35f, 13.65f);
        float sz = Mth.clamp(pz - 0.95f * clusterScale, 2.35f, 13.65f);
        SCRATCH_POS.set(sx * PIXEL, 10.0f * PIXEL, sz * PIXEL);
        SCRATCH_FWD.set(px - sx, 0f, pz - sz);
        float snowYaw = (float) Math.toDegrees(Math.atan2(SCRATCH_FWD.x, SCRATCH_FWD.z));
        SnowmanPuppet.Pose snowPose;
        if (working) {
            float reach = isMoving ? Mth.sin(stepPhase) * 0.6f : 0f;
            float bob = isMoving ? Math.abs(Mth.sin(stepPhase)) * 0.45f : 0f;
            float squash = isMoving ? 0.04f * Math.abs(Mth.sin(stepPhase)) : 0f;
            Vector3f lh = new Vector3f(3.0f, 8.2f + reach * 0.5f, 13.0f + reach * 0.6f);
            Vector3f rh = new Vector3f(-3.0f, 8.2f - reach * 0.5f, 13.0f - reach * 0.6f);
            snowPose = new SnowmanPuppet.Pose(bob, squash, 0f, 18f, lh, rh);
        } else {
            float idle = Mth.sin(time * 0.04f);
            snowPose = new SnowmanPuppet.Pose(0f, 0f, idle * 6f, 6f, SNOW_REST_L, SNOW_REST_R);
        }
        SnowmanPuppet.render(pose, buffers, light, SCRATCH_POS, snowYaw, 0.24f, SnowmanPuppet.Head.SNOW, snowPose, null,
                hp -> renderOtherworldGoggles(hp, buffers, light, 3.5f, -3.5f, 3.5f, -4.6f));
    }

    private static void renderCopperGuide(PoseStack pose, MultiBufferSource buffers, int light,
                                          float gx, float gz, float px, float pz, boolean working, float work,
                                          boolean isMoving, float stepPhase, float stepOffset, float time) {
        SCRATCH_POS.set(gx * PIXEL, 10.0f * PIXEL, gz * PIXEL);
        SCRATCH_FWD.set(px - gx, 0f, pz - gz);
        if (SCRATCH_FWD.lengthSquared() < 1e-4f) {
            SCRATCH_FWD.set(0f, 0f, -1f);
        } else {
            SCRATCH_FWD.normalize();
        }
        CopperGolemPuppet.Arms arms;
        float bow;
        if (working) {
            float push = isMoving ? Mth.sin(stepPhase + stepOffset) : 0f;
            arms = new CopperGolemPuppet.Arms(
                    -1.08f + 0.10f * push, 0.10f,
                    -1.08f - 0.10f * push, -0.10f,
                    0f);
            bow = 0.26f * work;
        } else {
            float idle = Mth.sin(time * 0.04f + stepOffset);
            arms = new CopperGolemPuppet.Arms(-0.40f, 0.12f, -0.40f, -0.12f, 0.08f * idle);
            bow = 0.03f;
        }
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, SCRATCH_FWD, UP, 0.30f,
                new CopperGolemPuppet.Anim(stepPhase + stepOffset, working && isMoving, false, bow), 0, null, arms,
                hp -> renderOtherworldGoggles(hp, buffers, light, 4.0f, -5.0f, 5.0f, -2.95f));
    }

    /**
     * Draws 3D Otherworld Goggles in a puppet head's model frame (+Y down, -Z forward, 16 pixels = 1 block):
     * dark leather strap around the head, brass temple clasps, gold/brass rims + bridge, and glowing amethyst lenses.
     */
    private static void renderOtherworldGoggles(PoseStack pose, MultiBufferSource buffers, int light,
                                                float halfW, float frontZ, float backZ, float eyeY) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite glowSprite = sprite(GLOW);

        int leather = 0xFF5A2A14;
        int rimTint = 0xFFF2C858;
        int lensTint = 0xFFD868FF;

        float strapX = halfW + 0.24f;
        float strapBackZ = backZ + 0.24f;
        float strapTop = eyeY - 0.42f;
        float strapBot = eyeY + 0.42f;
        box(vc, p, -strapX, strapTop, frontZ - 0.08f, -halfW + 0.05f, strapBot, strapBackZ, glowSprite, leather, light);
        box(vc, p, halfW - 0.05f, strapTop, frontZ - 0.08f, strapX, strapBot, strapBackZ, glowSprite, leather, light);
        box(vc, p, -strapX, strapTop, backZ - 0.05f, strapX, strapBot, strapBackZ, glowSprite, leather, light);
        box(vc, p, -strapX - 0.08f, strapTop - 0.12f, -0.5f, -strapX + 0.06f, strapBot + 0.12f, 0.5f, BRASS, rimTint, light);
        box(vc, p, strapX - 0.06f, strapTop - 0.12f, -0.5f, strapX + 0.08f, strapBot + 0.12f, 0.5f, BRASS, rimTint, light);

        float rimOuterX = halfW - 0.2f;
        float rimInnerX = 0.55f;
        float rimTop = eyeY - 0.95f;
        float rimBot = eyeY + 0.95f;
        float rimZ0 = frontZ - 0.70f;
        float rimZ1 = frontZ + 0.08f;

        box(vc, p, -rimInnerX, eyeY - 0.35f, rimZ0 + 0.10f, rimInnerX, eyeY + 0.35f, rimZ1, BRASS, rimTint, light);

        for (int side = -1; side <= 1; side += 2) {
            float x0 = side < 0 ? -rimOuterX : rimInnerX;
            float x1 = side < 0 ? -rimInnerX : rimOuterX;
            box(vc, p, x0, rimTop, rimZ0, x1, rimBot, rimZ1, BRASS, rimTint, light);
            box(vc, p, x0 + 0.34f, rimTop + 0.34f, rimZ0 - 0.10f, x1 - 0.34f, rimBot - 0.34f, rimZ0 + 0.05f,
                    glowSprite, lensTint, LightTexture.FULL_BRIGHT);
        }
    }

    private static void bakeBoard(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite side = sprite(SIDE_TEX);
        // Plinth base (1..15, Y 0..3 -> v 13..16)
        sideBox(vc, p, 1.0f, 0.0f, 1.0f, 15.0f, 3.0f, 15.0f, side);
        // Pedestal core (3..13, Y 3..8 -> v 8..13)
        sideBox(vc, p, 3.0f, 3.0f, 3.0f, 13.0f, 8.0f, 13.0f, side);
        // Tabletop slab sides & dark underside (0.5..15.5, Y 8..9.95 -> v 6..8)
        sideBox(vc, p, 0.5f, 8.0f, 0.5f, 15.5f, 9.95f, 15.5f, side);
        // Tabletop Ouija board top face (full UV map of ouija_board_top.png at Y 10.0)
        TextureAtlasSprite topSprite = sprite(TOP_TEX);
        Quads.top(vc, p, 0.5f * PIXEL, 0.5f * PIXEL, 15.5f * PIXEL, 15.5f * PIXEL, 10.0f * PIXEL,
                topSprite.getU0(), topSprite.getV0(), topSprite.getU1(), topSprite.getV1(), WHITE, 0);
        // 4 brass corner brackets
        float[][] corners = {{0.25f, 0.25f}, {13.75f, 0.25f}, {0.25f, 13.75f}, {13.75f, 13.75f}};
        for (float[] c : corners) {
            box(vc, p, c[0], 7.75f, c[1], c[0] + 2.0f, 10.25f, c[1] + 2.0f, BRASS, LIGHT_BRASS, 0);
        }
    }

    /** Draws a horizontal tier box whose vertical side UVs match block-model coordinates (1 - y/16). */
    private static void sideBox(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0,
                                float x1, float y1, float z1, TextureAtlasSprite side) {
        float u0 = side.getU(x0 / 16f), u1 = side.getU(x1 / 16f);
        float uz0 = side.getU(z0 / 16f), uz1 = side.getU(z1 / 16f);
        float v0 = side.getV(1f - y1 / 16f), v1 = side.getV(1f - y0 / 16f);
        // North (-Z) and South (+Z)
        quad(vc, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, v0, u1, v1, WHITE, 0, 0, 0, -1);
        quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v0, u1, v1, WHITE, 0, 0, 0, 1);
        // West (-X) and East (+X)
        quad(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, uz0, v0, uz1, v1, WHITE, 0, -1, 0, 0);
        quad(vc, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, uz0, v0, uz1, v1, WHITE, 0, 1, 0, 0);
        // Dark underside and top collar
        TextureAtlasSprite dark = sprite(DARK);
        float du0 = dark.getU0(), dv0 = dark.getV0(), du1 = dark.getU1(), dv1 = dark.getV1();
        quad(vc, p, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, du0, dv0, du1, dv1, WHITE, 0, 0, 1, 0);
        quad(vc, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, du0, dv0, du1, dv1, WHITE, 0, 0, -1, 0);
    }
}
