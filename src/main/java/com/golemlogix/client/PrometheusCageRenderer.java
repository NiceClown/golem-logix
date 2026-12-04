package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PrometheusCageBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.PrometheusCageBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.integration.occultism.OccultismClientCompat;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.BRASS;
import static com.golemlogix.client.MachineParts.COPPER;
import static com.golemlogix.client.MachineParts.DARK;
import static com.golemlogix.client.MachineParts.ICE;
import static com.golemlogix.client.MachineParts.LIGHT_BRASS;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.scaledRgb;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Prometheus Cage renderer (1x2x1 tall glass-and-iron containment prison):
 * <ul>
 *   <li>Baked plinth base + glowing rune inlay ({@code prometheus_cage_base.png} + {@code _glow.png}), containment cap
 *       ({@code prometheus_cage_cap.png}), and translucent glass + iron cage walls ({@code prometheus_cage_bars.png}).</li>
 *   <li>4 visually distinct chained spirit models ({@code spirit_foliot.png}..{@code spirit_marid.png}) suspended by
 *       iron chains ({@code spirit_chain.png}).</li>
 *   <li>2 flanking miniature guard golems ({@link CopperGolemPuppet}) wielding twin lightning rods aimed at the spirit,
 *       with rod-thrust animation, crackling lightning arcs, and cryo sparks when working.</li>
 * </ul>
 */
public class PrometheusCageRenderer extends LegacyBer<PrometheusCageBlockEntity> {
    private static final Identifier BASE_TEX = modBlock("prometheus_cage_base");
    private static final Identifier BASE_GLOW_TEX = modBlock("prometheus_cage_base_glow");
    private static final Identifier BARS_TEX = modBlock("prometheus_cage_bars");
    private static final Identifier CAP_TEX = modBlock("prometheus_cage_cap");
    private static final Identifier GLOW = mcBlock("white_concrete");

    private static final Identifier SPIRIT_CHAIN = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/spirit_chain.png");
    private static final Identifier[] SPIRIT_TEX = {
            null,
            Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/spirit_foliot.png"),
            Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/spirit_djinni.png"),
            Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/spirit_afrit.png"),
            Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/spirit_marid.png")
    };

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final float GUARD_SCALE = 0.42f;
    private static final float ROD_TILT_DEG = 82f;
    private static final float ROD_TIP_Z = -6.0f;

    private static final Vector3f GUARD_POS_RIGHT = new Vector3f(-2.6f * PIXEL, 3.6f * PIXEL, 4.4f * PIXEL);
    private static final Vector3f GUARD_POS_LEFT = new Vector3f(18.6f * PIXEL, 3.6f * PIXEL, 4.4f * PIXEL);
    private static final Vector3f FRONT_POS_RIGHT = new Vector3f(1.8f * PIXEL, 3.6f * PIXEL, -2.4f * PIXEL);
    private static final Vector3f FRONT_POS_LEFT = new Vector3f(14.2f * PIXEL, 3.6f * PIXEL, -2.4f * PIXEL);

    private static final double CREW_SIGHT_SQ = 44.0 * 44.0;
    private static final BlockPos.MutableBlockPos JAR_PROBE = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos SIDE_PROBE = new BlockPos.MutableBlockPos();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final Vector3f SCRATCH_LIMB = new Vector3f();
    private static final Vector3f SCRATCH_FWD = new Vector3f();
    private static final Vector3f SCRATCH_TIP_R = new Vector3f();
    private static final Vector3f SCRATCH_TIP_L = new Vector3f();
    private static final Vector3f SCRATCH_BASIS_F = new Vector3f();
    private static final Vector3f SCRATCH_BASIS_U = new Vector3f();
    private static final Vector3f SCRATCH_BASIS_X = new Vector3f();
    private static final org.joml.Matrix3f SCRATCH_BASIS_MAT = new org.joml.Matrix3f();
    private static final org.joml.Matrix4f SCRATCH_TIP_MAT = new org.joml.Matrix4f();
    private static final Quaternionf SCRATCH_ARM_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_LIMB_POSE = new PoseStack();

    private record Meshes(int atlasEpoch, BerBuffers.Baked cageFrame,
                          BerBuffers.Baked sidePedestalRight, BerBuffers.Baked sidePedestalLeft) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    BerBuffers.bake(PrometheusCageRenderer::bakeCageFrame),
                    BerBuffers.bake(PrometheusCageRenderer::bakeSidePedestalRight),
                    BerBuffers.bake(PrometheusCageRenderer::bakeSidePedestalLeft));
        }
        return meshes;
    }

    public PrometheusCageRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRender(PrometheusCageBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(PrometheusCageBlock.FACING) || !state.hasProperty(PrometheusCageBlock.HALF)
                || state.getValue(PrometheusCageBlock.HALF) != DoubleBlockHalf.LOWER) {
            return false;
        }
        return super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(PrometheusCageBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 0.8, p.getY(), p.getZ() - 0.8, p.getX() + 1.8, p.getY() + 2.3, p.getZ() + 1.8);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void submit(State<PrometheusCageBlockEntity> state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        if (state.blockEntity == null || state.blockEntity.getLevel() == null) {
            return;
        }
        if (camera != null && camera.initialized && camera.pos != null) {
            LegacyBer.camera = camera.pos;
        }
        BerBuffers buffers = BerBuffers.acquire(collector);
        try {
            renderCage(state.blockEntity, state.partialTick, poseStack, buffers, collector, camera);
        } finally {
            buffers.flushAndRelease();
        }
    }

    @Override
    public void render(PrometheusCageBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        renderCage(be, partialTick, pose, buffers, null, null);
    }

    private void renderCage(PrometheusCageBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                            @Nullable SubmitNodeCollector collector, @Nullable CameraRenderState camera) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(PrometheusCageBlock.FACING)
                || !state.hasProperty(PrometheusCageBlock.HALF)
                || state.getValue(PrometheusCageBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        int lightLow = LevelRenderer.getLightCoords(level, pos);
        int lightMid = LevelRenderer.getLightCoords(level, pos.above());
        int lightTop = LevelRenderer.getLightCoords(level, pos.above(2));
        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 71L)) % 72000L) + partialTick;
        int tierId = be.clientTierId;
        boolean working = be.clientWorking || work > 0.05f;
        Direction facing = state.getValue(PrometheusCageBlock.FACING);

        Meshes baked = meshes();
        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer vc = buffers.getBuffer(solid);

        // Overhead Cryo-Source Jar pipes (world-aligned)
        renderJarPipes(vc, pose.last(), level, pos, lightTop);

        boolean rightClear = isSideClear(level, pos, facing.getCounterClockWise());
        boolean leftClear = isSideClear(level, pos, facing.getClockWise());
        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 1.0f, 0.5f) < CREW_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.cageFrame().draw(buffers, solid, p, lightMid, 0);
        renderBaseGlow(vc, p, tierId, working, time, lightLow);

        if (showCrew) {
            renderGuardGolems(baked, solid, pose, buffers, rightClear, leftClear, lightLow, working, work, phase, time);
        }

        // Chained spirit (real Occultism entity when available, stylized fallback otherwise) + chains + lightning
        if (tierId >= 1 && tierId <= 4) {
            renderSpiritChains(pose, buffers, tierId, working, time, lightMid);
            int spiritLight = working ? LightCoordsUtil.FULL_BRIGHT : lightMid;
            boolean submittedReal = collector != null && camera != null && OccultismCompat.isLoaded()
                    && OccultismClientCompat.submitSpirit(tierId, level, working, time, partialTick, spiritLight,
                    pose, collector, camera);
            if (!submittedReal) {
                renderFallbackSpirit(pose, buffers, tierId, working, phase, time);
            }
        }
        if (working && tierId >= 1 && tierId <= 4) {
            renderLightningAndSparks(pose, buffers, rightClear, leftClear, tierId, work, phase, time);
        }

        // Translucent tinted glass & iron cage bars drawn in order(1) so real translucent spirits render cleanly behind glass
        if (collector != null) {
            collector.order(1).submitCustomGeometry(pose, RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
                    (glassPose, glassVc) -> drawCageGlassAndBars(glassVc, glassPose, lightMid));
        } else {
            drawCageGlassAndBars(buffers.getBuffer(RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)), p, lightMid);
        }

        pose.popPose();
    }

    private static boolean isSideClear(Level level, BlockPos pos, Direction dir) {
        SIDE_PROBE.set(pos.getX() + dir.getStepX(), pos.getY(), pos.getZ() + dir.getStepZ());
        return level.getBlockState(SIDE_PROBE).getCollisionShape(level, SIDE_PROBE).isEmpty();
    }

    private static void renderBaseGlow(VertexConsumer vc, PoseStack.Pose p, int tierId, boolean working, float time, int light) {
        int baseTint;
        int targetLight = light;
        if (tierId > 0) {
            int rgb = switch (tierId) {
                case 1 -> 0x48F078;
                case 2 -> 0x38E8FF;
                case 3 -> 0xFF6828;
                default -> 0xC878FF;
            };
            float pulse = working ? (0.72f + 0.28f * Mth.sin(time * 0.22f)) : 0.45f;
            baseTint = scaledRgb(rgb, pulse);
            targetLight = LightCoordsUtil.FULL_BRIGHT;
        } else {
            baseTint = 0xFF284850;
        }
        fitWall(vc, p, 1.0f, 1.0f, 15.0f, 4.5f, 0.45f, BASE_GLOW_TEX, baseTint, targetLight);
        // Back and side rune strips
        TextureAtlasSprite glowSprite = sprite(BASE_GLOW_TEX);
        quad(vc, p, 1.0f, 1.0f, 15.55f, 15.0f, 1.0f, 15.55f, 15.0f, 4.5f, 15.55f, 1.0f, 4.5f, 15.55f,
                glowSprite.getU0(), glowSprite.getV0(), glowSprite.getU1(), glowSprite.getV1(), baseTint, targetLight, 0, 0, 1);
    }

    private static void renderGuardGolems(Meshes baked, RenderType solid, PoseStack pose, MultiBufferSource buffers,
                                          boolean rightClear, boolean leftClear, int light, boolean working,
                                          float work, float phase, float time) {
        VertexConsumer vc = buffers.getBuffer(solid);
        PoseStack.Pose p = pose.last();
        if (rightClear) {
            baked.sidePedestalRight().draw(buffers, solid, p, light, 0);
        } else {
            box(vc, p, 0.2f, 0.0f, -4.4f, 4.2f, 3.6f, 0.2f, DARK, WHITE, light);
            box(vc, p, 0.0f, 3.2f, -4.6f, 4.4f, 3.7f, 0.2f, BRASS, LIGHT_BRASS, light);
        }
        if (leftClear) {
            baked.sidePedestalLeft().draw(buffers, solid, p, light, 0);
        } else {
            box(vc, p, 11.8f, 0.0f, -4.4f, 15.8f, 3.6f, 0.2f, DARK, WHITE, light);
            box(vc, p, 11.6f, 3.2f, -4.6f, 16.0f, 3.7f, 0.2f, BRASS, LIGHT_BRASS, light);
        }

        // Right-side guard (-X)
        renderSingleGuard(pose, buffers, light, working, work, phase, time, 0f,
                rightClear ? GUARD_POS_RIGHT : FRONT_POS_RIGHT, rightClear);
        // Left-side guard (+X)
        renderSingleGuard(pose, buffers, light, working, work, phase, time, 1.9f,
                leftClear ? GUARD_POS_LEFT : FRONT_POS_LEFT, !leftClear);
    }

    private static void guardForward(Vector3f pos, Vector3f out) {
        out.set(8.0f * PIXEL - pos.x, 0f, 8.0f * PIXEL - pos.z);
        if (out.lengthSquared() < 1e-6f) {
            out.set(0f, 0f, 1f);
        } else {
            out.normalize();
        }
    }

    private static float guardCastX(boolean working, float phase, float time, float phaseOffset) {
        if (working) {
            return -2.10f + 0.05f * Mth.sin(phase * 1.4f + phaseOffset);
        }
        return -1.18f + 0.04f * Mth.sin(time * 0.05f + phaseOffset);
    }

    private static float guardBow(boolean working, float work) {
        return working ? 0.08f * work : 0.02f;
    }

    private static void renderSingleGuard(PoseStack pose, MultiBufferSource buffers, int light, boolean working,
                                          float work, float phase, float time, float phaseOffset,
                                          Vector3f pos, boolean useRightHand) {
        guardForward(pos, SCRATCH_FWD);
        float castX = guardCastX(working, phase, time, phaseOffset);
        float offX = working ? -0.25f : -0.22f;
        float rightX = useRightHand ? castX : offX;
        float leftX = useRightHand ? offX : castX;
        float rightZ = useRightHand ? 0.12f : 0.14f;
        float leftZ = useRightHand ? -0.14f : -0.12f;
        float bow = guardBow(working, work);
        java.util.function.Consumer<PoseStack> rod = hp -> renderLightningRod(hp, buffers, light, working, time + phaseOffset * 4f);
        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                rightX, rightZ, leftX, leftZ, 0f,
                useRightHand ? rod : null,
                useRightHand ? null : rod);
        CopperGolemPuppet.render(pose, buffers, light, pos, SCRATCH_FWD, UP, GUARD_SCALE,
                new CopperGolemPuppet.Anim(time * 0.07f + phaseOffset, false, false, bow), 1, null, arms);
    }

    /** Single lightning rod held in the guard golem's inner casting hand, angled forward/upward toward the spirit. */
    private static void renderLightningRod(PoseStack pose, MultiBufferSource buffers, int light, boolean working, float time) {
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(ROD_TILT_DEG));
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.52f, -0.52f, -1.2f, 0.52f, 0.52f, 1.4f, DARK, WHITE, light);
        box(vc, p, -0.42f, -0.42f, -5.4f, 0.42f, 0.42f, -1.2f, COPPER, 0xFFF2BC88, light);
        box(vc, p, -0.78f, -0.78f, -3.5f, 0.78f, 0.78f, -2.8f, BRASS, LIGHT_BRASS, light);
        box(vc, p, -0.86f, -0.86f, -5.3f, 0.86f, 0.86f, -4.6f, BRASS, LIGHT_BRASS, light);
        float pulse = working ? (0.72f + 0.28f * Mth.sin(time * 0.65f)) : 0.35f;
        int tipCol = working ? scaledRgb(0x64F8FF, pulse) : 0xFF3A7880;
        box(vc, p, -0.92f, -0.92f, -6.6f, 0.92f, 0.92f, -5.3f, sprite(GLOW), tipCol,
                working ? LightCoordsUtil.FULL_BRIGHT : light);
        pose.popPose();
    }

    /** Computes the exact block-pixel position of a guard golem's single raised rod tip through CopperGolemPuppet's joint chain. */
    private static void computeRodTip(Vector3f pos, boolean rightArm, float bow, float armX, float armZ, Vector3f out) {
        guardForward(pos, SCRATCH_FWD);
        Vector3f f = SCRATCH_BASIS_F.set(SCRATCH_FWD).normalize();
        float dot = UP.dot(f);
        Vector3f u = SCRATCH_BASIS_U.set(UP.x - f.x * dot, UP.y - f.y * dot, UP.z - f.z * dot).normalize();
        Vector3f x = SCRATCH_BASIS_X.set(u).cross(f).normalize();
        SCRATCH_QUAT.setFromNormalized(SCRATCH_BASIS_MAT.set(x.x, x.y, x.z, u.x, u.y, u.z, f.x, f.y, f.z));

        SCRATCH_ARM_QUAT.rotationZYX(armZ, 0f, armX);
        SCRATCH_TIP_MAT.identity()
                .translate(pos)
                .rotate(SCRATCH_QUAT)
                .scale(GUARD_SCALE)
                .rotateX(Mth.PI)
                .translate(0f, -5f * PIXEL, 0f)
                .rotateX(bow * 0.35f)
                .translate((rightArm ? -4f : 4f) * PIXEL, -6f * PIXEL, 0f)
                .rotate(SCRATCH_ARM_QUAT)
                .translate((rightArm ? -1.5f : 1.5f) * PIXEL, 8.5f * PIXEL, 0f)
                .rotateX((float) Math.toRadians(ROD_TILT_DEG));
        SCRATCH_TIP_MAT.transformPosition(0f, 0f, ROD_TIP_Z * PIXEL, out);
        out.mul(16f);
    }

    private static float spiritY(int tierId, boolean working, float time) {
        float bob = Mth.sin(time * (working ? 0.14f : 0.06f)) * (working ? 0.65f : 0.35f);
        return switch (tierId) {
            case 1 -> 16.5f + bob;
            case 2 -> 16.8f + bob;
            case 3 -> 16.6f + bob * 0.7f;
            default -> 17.2f + bob;
        };
    }

    private static void renderSpiritChains(PoseStack pose, MultiBufferSource buffers, int tierId, boolean working,
                                           float time, int light) {
        float spiritY = spiritY(tierId, working, time);
        // Suspension iron chains connecting cap hooks (Y=27.6) down to spirit shackles
        VertexConsumer chainVc = buffers.getBuffer(RenderTypes.entityCutout(SPIRIT_CHAIN));
        renderChain(chainVc, pose, 4.4f, 27.6f, 4.4f, 5.6f, spiritY + 2.4f, 7.6f, light);
        renderChain(chainVc, pose, 11.6f, 27.6f, 4.4f, 10.4f, spiritY + 2.4f, 7.6f, light);
        if (tierId >= 3) {
            // Afrit & Marid have heavy lower anchor chains too!
            renderChain(chainVc, pose, 4.6f, 5.6f, 11.4f, 5.8f, spiritY - 2.6f, 8.6f, light);
            renderChain(chainVc, pose, 11.4f, 5.6f, 11.4f, 10.2f, spiritY - 2.6f, 8.6f, light);
        }
    }

    private static void renderFallbackSpirit(PoseStack pose, MultiBufferSource buffers, int tierId, boolean working,
                                             float phase, float time) {
        Identifier tex = SPIRIT_TEX[tierId];
        float sway = Mth.sin(time * (working ? 0.11f : 0.045f)) * (tierId == 1 ? 10f : 5f);
        float spiritY = spiritY(tierId, working, time);

        // Chained spirit model (distinct silhouette, pose, and accessories per tier!)
        VertexConsumer svc = buffers.getBuffer(RenderTypes.entityCutout(tex));
        pose.pushPose();
        pose.translate(8f * PIXEL, spiritY * PIXEL, 8f * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(sway));

        switch (tierId) {
            case 1 -> renderFoliot(svc, pose, working, time);
            case 2 -> renderDjinni(svc, buffers, pose, working, phase, time);
            case 3 -> renderAfrit(svc, buffers, pose, working, phase, time);
            default -> renderMarid(svc, buffers, pose, working, phase, time);
        }
        pose.popPose();
    }

    /** Tier 1 Foliot: small hunched impish horned silhouette swaying gently. */
    private static void renderFoliot(VertexConsumer vc, PoseStack pose, boolean working, float time) {
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(-22f)); // hunched forward toward viewer (-Z)
        PoseStack.Pose p = pose.last();
        // Hunched imp torso
        spiritBox(vc, p, -2.0f, -2.2f, -1.6f, 2.0f, 1.4f, 1.6f, 0xFF74F092);
        // Imp head + glowing face front
        spiritBox(vc, p, -1.7f, 1.3f, -1.8f, 1.7f, 4.1f, 1.4f, 0xFF88FFAA);
        spiritFace(vc, p, -1.5f, 1.5f, 1.5f, 3.9f, -1.84f, 0xFFFFFFFF);
        // Short curved imp horns & pointed ears
        spiritBox(vc, p, -2.1f, 3.6f, -0.8f, -1.3f, 5.5f, 0.2f, 0xFFD8FFE0);
        spiritBox(vc, p, 1.3f, 3.6f, -0.8f, 2.1f, 5.5f, 0.2f, 0xFFD8FFE0);
        spiritBox(vc, p, -2.9f, 2.1f, -0.4f, -1.7f, 3.1f, 0.4f, 0xFF5CE07A);
        spiritBox(vc, p, 1.7f, 2.1f, -0.4f, 2.9f, 3.1f, 0.4f, 0xFF5CE07A);
        // Dangling spindly arms & tucked legs
        float twitch = working ? Mth.sin(time * 0.45f) * 0.5f : 0f;
        spiritBox(vc, p, -3.0f, -1.8f + twitch, -1.0f, -2.0f, 1.2f + twitch, 0.2f, 0xFF68E888);
        spiritBox(vc, p, 2.0f, -1.8f - twitch, -1.0f, 3.0f, 1.2f - twitch, 0.2f, 0xFF68E888);
        spiritBox(vc, p, -1.6f, -4.4f, -0.8f, -0.4f, -2.1f, 0.6f, 0xFF4EC068);
        spiritBox(vc, p, 0.4f, -4.4f, -0.8f, 1.6f, -2.1f, 0.6f, 0xFF4EC068);
        pose.popPose();
    }

    /** Tier 2 Djinni: levitating robed/horned spirit torso with rotating arcane ring. */
    private static void renderDjinni(VertexConsumer vc, MultiBufferSource buffers, PoseStack pose,
                                     boolean working, float phase, float time) {
        PoseStack.Pose p = pose.last();
        // Tapering wispy genie tail + robed torso
        spiritBox(vc, p, -1.0f, -5.2f, -1.0f, 1.0f, -2.6f, 1.0f, 0xFF38B8E8);
        spiritBox(vc, p, -1.9f, -2.6f, -1.5f, 1.9f, -0.2f, 1.5f, 0xFF48D4F8);
        spiritBox(vc, p, -2.6f, -0.2f, -1.8f, 2.6f, 2.6f, 1.8f, 0xFF64EAFF);
        // Outstretched mystical sleeves / arms
        spiritBox(vc, p, -4.0f, 0.6f, -1.2f, -2.5f, 2.4f, 1.0f, 0xFF4CE0FF);
        spiritBox(vc, p, 2.5f, 0.6f, -1.2f, 4.0f, 2.4f, 1.0f, 0xFF4CE0FF);
        // Head + face + swept horns
        spiritBox(vc, p, -1.8f, 2.7f, -1.8f, 1.8f, 5.7f, 1.8f, 0xFF84F4FF);
        spiritFace(vc, p, -1.6f, 2.9f, 1.6f, 5.5f, -1.84f, 0xFFFFFFFF);
        spiritBox(vc, p, -2.6f, 5.2f, -0.6f, -1.5f, 7.6f, 0.8f, 0xFFD8FCFF);
        spiritBox(vc, p, 1.5f, 5.2f, -0.6f, 2.6f, 7.6f, 0.8f, 0xFFD8FCFF);

        // Rotating arcane ring orbiting its waist
        VertexConsumer gvc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite glowSprite = sprite(GLOW);
        pose.pushPose();
        pose.translate(0f, -1.0f * PIXEL, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(time * (working ? 4.5f : 1.6f) + phase * 18f));
        pose.mulPose(Axis.XP.rotationDegrees(10f));
        PoseStack.Pose rp = pose.last();
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f;
            float rx = Mth.cos(a) * 4.3f;
            float rz = Mth.sin(a) * 4.3f;
            int col = (i & 1) == 0 ? 0xFF4CEEFF : 0xFFE8D078;
            box(gvc, rp, rx - 0.55f, -0.35f, rz - 0.55f, rx + 0.55f, 0.35f, rz + 0.55f,
                    glowSprite, col, LightCoordsUtil.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /** Tier 3 Afrit: heavy armored/broad-shouldered demon with horns & pulsing crimson/flame aura. */
    private static void renderAfrit(VertexConsumer vc, MultiBufferSource buffers, PoseStack pose,
                                    boolean working, float phase, float time) {
        PoseStack.Pose p = pose.last();
        // Heavy armored lower waist & broad demonic chest
        spiritBox(vc, p, -2.2f, -4.6f, -1.8f, 2.2f, -1.4f, 1.8f, 0xFFD83C18);
        spiritBox(vc, p, -3.5f, -1.4f, -2.3f, 3.5f, 2.6f, 2.3f, 0xFFFF5828);
        // Heavy flared demon shoulder pauldrons & muscular arms
        spiritBox(vc, p, -4.8f, 0.6f, -2.2f, -3.2f, 3.2f, 2.2f, 0xFFFF8830);
        spiritBox(vc, p, 3.2f, 0.6f, -2.2f, 4.8f, 3.2f, 2.2f, 0xFFFF8830);
        spiritBox(vc, p, -4.6f, -2.4f, -1.4f, -3.4f, 0.6f, 1.2f, 0xFFE04818);
        spiritBox(vc, p, 3.4f, -2.4f, -1.4f, 4.6f, 0.6f, 1.2f, 0xFFE04818);
        // Demon head + face + thick curved ram horns
        spiritBox(vc, p, -2.0f, 2.7f, -2.1f, 2.0f, 6.0f, 2.1f, 0xFFFF6E38);
        spiritFace(vc, p, -1.8f, 2.9f, 1.8f, 5.8f, -2.14f, 0xFFFFFFFF);
        spiritBox(vc, p, -3.5f, 5.2f, -1.2f, -1.9f, 7.8f, 0.6f, 0xFFFFB040);
        spiritBox(vc, p, 1.9f, 5.2f, -1.2f, 3.5f, 7.8f, 0.6f, 0xFFFFB040);
        spiritBox(vc, p, -4.2f, 6.8f, 0.0f, -3.0f, 8.6f, 1.4f, 0xFFFFD060);
        spiritBox(vc, p, 3.0f, 6.8f, 0.0f, 4.2f, 8.6f, 1.4f, 0xFFFFD060);

        // Pulsing crimson/flame aura + rising flame wisps
        VertexConsumer gvc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite glowSprite = sprite(GLOW);
        float pulse = 0.7f + 0.3f * Mth.sin(time * (working ? 0.38f : 0.14f));
        box(gvc, p, -1.3f, -0.4f, -2.5f, 1.3f, 1.8f, -2.2f, glowSprite, scaledRgb(0xFF4818, pulse), LightCoordsUtil.FULL_BRIGHT);
        int wisps = working ? 8 : 5;
        for (int i = 0; i < wisps; i++) {
            float u = ((time * (working ? 0.045f : 0.018f) + i / (float) wisps) % 1.0f);
            float a = u * Mth.TWO_PI + i * 1.4f + phase * 0.5f;
            float r = 4.2f + 0.8f * Mth.sin(u * Mth.PI);
            float fx = Mth.cos(a) * r;
            float fz = Mth.sin(a) * r;
            float fy = Mth.lerp(u, -4.5f, 6.5f);
            float sz = (0.45f + 0.25f * Mth.sin(u * Mth.PI)) * pulse;
            int col = scaledRgb((i & 1) == 0 ? 0xFF3818 : 0xFFA828, pulse);
            box(gvc, p, fx - sz, fy - sz, fz - sz, fx + sz, fy + sz, fz + sz, glowSprite, col, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    /** Tier 4 Marid: tall regal crowned djinn with swept horns & counter-rotating dual cryo rings. */
    private static void renderMarid(VertexConsumer vc, MultiBufferSource buffers, PoseStack pose,
                                    boolean working, float phase, float time) {
        PoseStack.Pose p = pose.last();
        // Tall regal djinn tapering vortex tail + armored royal torso
        spiritBox(vc, p, -1.1f, -6.2f, -1.1f, 1.1f, -3.4f, 1.1f, 0xFF7058D8);
        spiritBox(vc, p, -2.1f, -3.4f, -1.6f, 2.1f, -0.2f, 1.6f, 0xFF9868F0);
        spiritBox(vc, p, -3.1f, -0.2f, -2.0f, 3.1f, 3.6f, 2.0f, 0xFFC084FF);
        // Regal broad shoulders & crossed arms
        spiritBox(vc, p, -4.4f, 1.4f, -1.6f, -3.0f, 3.8f, 1.6f, 0xFF60E8FF);
        spiritBox(vc, p, 3.0f, 1.4f, -1.6f, 4.4f, 3.8f, 1.6f, 0xFF60E8FF);
        spiritBox(vc, p, -4.2f, -1.4f, -1.2f, -3.1f, 1.4f, 1.0f, 0xFFB078FF);
        spiritBox(vc, p, 3.1f, -1.4f, -1.2f, 4.2f, 1.4f, 1.0f, 0xFFB078FF);
        // Noble head + face + tall swept horns
        spiritBox(vc, p, -2.0f, 3.7f, -2.0f, 2.0f, 7.1f, 2.0f, 0xFFD8A8FF);
        spiritFace(vc, p, -1.8f, 3.9f, 1.8f, 6.9f, -2.04f, 0xFFFFFFFF);
        spiritBox(vc, p, -3.4f, 6.4f, -0.4f, -2.0f, 9.8f, 1.2f, 0xFF84F4FF);
        spiritBox(vc, p, 2.0f, 6.4f, -0.4f, 3.4f, 9.8f, 1.2f, 0xFF84F4FF);

        // Regal 3-point crown + counter-rotating dual cryo rings
        VertexConsumer gvc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite glowSprite = sprite(GLOW);
        TextureAtlasSprite brassSprite = sprite(BRASS);
        box(gvc, p, -2.2f, 7.1f, -2.2f, 2.2f, 7.8f, 2.2f, brassSprite, LIGHT_BRASS, LightCoordsUtil.FULL_BRIGHT);
        box(gvc, p, -0.5f, 7.8f, -2.3f, 0.5f, 9.0f, -1.5f, glowSprite, 0xFF60F8FF, LightCoordsUtil.FULL_BRIGHT);
        box(gvc, p, -2.2f, 7.8f, -2.2f, -1.3f, 8.7f, -1.4f, brassSprite, LIGHT_BRASS, LightCoordsUtil.FULL_BRIGHT);
        box(gvc, p, 1.3f, 7.8f, -2.2f, 2.2f, 8.7f, -1.4f, brassSprite, LIGHT_BRASS, LightCoordsUtil.FULL_BRIGHT);

        float spin = time * (working ? 4.8f : 1.8f) + phase * 22f;
        // Inner icy-cyan ring
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(22f));
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        PoseStack.Pose r1 = pose.last();
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f;
            float rx = Mth.cos(a) * 4.5f;
            float rz = Mth.sin(a) * 4.5f;
            box(gvc, r1, rx - 0.5f, -0.35f, rz - 0.5f, rx + 0.5f, 0.35f, rz + 0.5f,
                    glowSprite, 0xFF5CF6FF, LightCoordsUtil.FULL_BRIGHT);
        }
        pose.popPose();
        // Outer counter-rotating royal violet ring
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-22f));
        pose.mulPose(Axis.YP.rotationDegrees(-spin * 0.85f));
        PoseStack.Pose r2 = pose.last();
        for (int i = 0; i < 10; i++) {
            float a = i * Mth.TWO_PI / 10f;
            float rx = Mth.cos(a) * 5.6f;
            float rz = Mth.sin(a) * 5.6f;
            int col = (i & 1) == 0 ? 0xFFD080FF : 0xFFFFE078;
            box(gvc, r2, rx - 0.45f, -0.3f, rz - 0.45f, rx + 0.45f, 0.3f, rz + 0.45f,
                    glowSprite, col, LightCoordsUtil.FULL_BRIGHT);
        }
        pose.popPose();
    }

    private static void spiritBox(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0,
                                  float x1, float y1, float z1, int tint) {
        Quads.box(vc, p, x0 * PIXEL, y0 * PIXEL, z0 * PIXEL, x1 * PIXEL, y1 * PIXEL, z1 * PIXEL,
                0.30f, 0.38f, 0.70f, 0.76f, tint, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void spiritFace(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1,
                                   float z, int tint) {
        quad(vc, p, x1, y0, z, x0, y0, z, x0, y1, z, x1, y1, z,
                0.06f, 0.06f, 0.94f, 0.94f, tint, LightCoordsUtil.FULL_BRIGHT, 0, 0, -1);
    }

    private static void renderChain(VertexConsumer vc, PoseStack pose, float fx, float fy, float fz,
                                    float tx, float ty, float tz, int light) {
        Vector3f d = SCRATCH_LIMB.set(tx - fx, ty - fy, tz - fz);
        float len = d.length();
        if (len < 1e-3f) {
            return;
        }
        d.div(len);
        SCRATCH_QUAT.rotationTo(0f, 1f, 0f, d.x, d.y, d.z);
        PoseStack.Pose lp = SCRATCH_LIMB_POSE.last();
        lp.set(pose.last());
        lp.pose().translate(fx * PIXEL, fy * PIXEL, fz * PIXEL).rotate(SCRATCH_QUAT);
        lp.normal().rotate(SCRATCH_QUAT);
        float hw = 0.65f;
        float vMax = Math.max(1f, len / 4.0f);
        // Crossed double-sided chain planes (u=0.375..0.625 covers chain pixels 12..20 in spirit_chain.png)
        quad(vc, lp, -hw, 0, 0, hw, 0, 0, hw, len, 0, -hw, len, 0, 0.375f, 0f, 0.625f, vMax, 0xFFFFFFFF, light, 0, 0, 1);
        quad(vc, lp, hw, 0, 0, -hw, 0, 0, -hw, len, 0, hw, len, 0, 0.375f, 0f, 0.625f, vMax, 0xFFFFFFFF, light, 0, 0, -1);
        quad(vc, lp, 0, 0, -hw, 0, 0, hw, 0, len, hw, 0, len, -hw, 0.375f, 0f, 0.625f, vMax, 0xFFFFFFFF, light, -1, 0, 0);
        quad(vc, lp, 0, 0, hw, 0, 0, -hw, 0, len, -hw, 0, len, hw, 0.375f, 0f, 0.625f, vMax, 0xFFFFFFFF, light, 1, 0, 0);
    }

    /** Crackling lightning arcs and blue/cyan cryo sparks jumping from each guard's single raised rod tip into the spirit. */
    private static void renderLightningAndSparks(PoseStack pose, MultiBufferSource buffers, boolean rightClear,
                                                 boolean leftClear, int tierId, float work, float phase, float time) {
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite glowSprite = sprite(GLOW);
        float chestBase = switch (tierId) {
            case 1 -> 14.5f;
            case 4 -> 16.0f;
            default -> 15.5f;
        };
        float spiritY = chestBase + Mth.sin(time * 0.14f) * 0.48f;
        float bow = guardBow(true, work);

        Vector3f rightPos = rightClear ? GUARD_POS_RIGHT : FRONT_POS_RIGHT;
        computeRodTip(rightPos, rightClear, bow, guardCastX(true, phase, time, 0f), rightClear ? 0.12f : -0.12f, SCRATCH_TIP_R);
        Vector3f leftPos = leftClear ? GUARD_POS_LEFT : FRONT_POS_LEFT;
        computeRodTip(leftPos, !leftClear, bow, guardCastX(true, phase, time, 1.9f), !leftClear ? 0.12f : -0.12f, SCRATCH_TIP_L);

        int tickStep = (int) (time * 0.9f);
        drawLightningArc(vc, pose, SCRATCH_TIP_R.x, SCRATCH_TIP_R.y, SCRATCH_TIP_R.z,
                7.5f, spiritY, 8.0f, tickStep, glowSprite);
        drawLightningArc(vc, pose, SCRATCH_TIP_L.x, SCRATCH_TIP_L.y, SCRATCH_TIP_L.z,
                8.5f, spiritY, 8.0f, tickStep + 17, glowSprite);

        // Blue/cyan cryo sparks orbiting & bursting near the spirit
        PoseStack.Pose p = pose.last();
        int sparkCount = 4 + tierId;
        for (int i = 0; i < sparkCount; i++) {
            float u = ((time * 0.085f + i / (float) sparkCount) % 1.0f);
            float a = u * Mth.TWO_PI * 1.5f + i * 2.1f;
            float r = 1.6f + 2.8f * Mth.sin(u * Mth.PI);
            float sx = 8.0f + Mth.cos(a) * r;
            float sz = 8.0f + Mth.sin(a) * r;
            float sy = spiritY - 2.2f + u * 5.0f;
            float szBox = 0.28f + 0.18f * Mth.sin(u * Mth.PI);
            int col = (i & 1) == 0 ? 0xFF60F8FF : 0xFFB8FCFF;
            box(vc, p, sx - szBox, sy - szBox, sz - szBox, sx + szBox, sy + szBox, sz + szBox,
                    glowSprite, col, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private static void drawLightningArc(VertexConsumer vc, PoseStack pose, float fx, float fy, float fz,
                                         float tx, float ty, float tz, int seed, TextureAtlasSprite glowSprite) {
        int segs = 4;
        float px = fx, py = fy, pz = fz;
        for (int i = 1; i <= segs; i++) {
            float t = i / (float) segs;
            float nx = Mth.lerp(t, fx, tx);
            float ny = Mth.lerp(t, fy, ty);
            float nz = Mth.lerp(t, fz, tz);
            if (i < segs) {
                int h = (seed * 31 + i * 97) & 0xFF;
                nx += ((h & 0xF) / 15f - 0.5f) * 1.4f;
                ny += (((h >> 4) & 0xF) / 15f - 0.5f) * 1.4f;
                nz += (((h * 7) & 0xF) / 15f - 0.5f) * 1.2f;
            }
            int col = (i & 1) == 0 ? 0xFFD8FCFF : 0xFF42E8FF;
            coloredLimb(vc, pose, px, py, pz, nx, ny, nz, 0.24f, glowSprite, col);
            px = nx;
            py = ny;
            pz = nz;
        }
    }

    private static void coloredLimb(VertexConsumer vc, PoseStack pose, float fx, float fy, float fz,
                                    float tx, float ty, float tz, float t, TextureAtlasSprite sprite, int color) {
        Vector3f d = SCRATCH_LIMB.set(tx - fx, ty - fy, tz - fz);
        float len = d.length();
        if (len < 1e-3f) {
            return;
        }
        d.div(len);
        SCRATCH_QUAT.rotationTo(0f, 1f, 0f, d.x, d.y, d.z);
        PoseStack.Pose lp = SCRATCH_LIMB_POSE.last();
        lp.set(pose.last());
        lp.pose().translate(fx * PIXEL, fy * PIXEL, fz * PIXEL).rotate(SCRATCH_QUAT);
        lp.normal().rotate(SCRATCH_QUAT);
        box(vc, lp, -t / 2f, -t / 4f, -t / 2f, t / 2f, len + t / 4f, t / 2f, sprite, color, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void drawCageGlassAndBars(VertexConsumer tv, PoseStack.Pose p, int light) {
        TextureAtlasSprite s = sprite(BARS_TEX);
        float u0 = s.getU0(), v0 = s.getV0(), u1 = s.getU1(), v1 = s.getV1();
        float x0 = 2.2f, x1 = 13.8f, z0 = 2.2f, z1 = 13.8f, y0 = 5.5f, y1 = 28.0f;
        int col = 0xFFFFFFFF;
        // Front (-Z), Back (+Z), Right (-X), Left (+X) glass & bar faces
        quad(tv, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u0, v0, u1, v1, col, light, 0, 0, -1);
        quad(tv, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v0, u1, v1, col, light, 0, 0, 1);
        quad(tv, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u0, v0, u1, v1, col, light, -1, 0, 0);
        quad(tv, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u0, v0, u1, v1, col, light, 1, 0, 0);
    }

    private static void bakeCageFrame(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Lower containment plinth (Y 0..5.5)
        box(vc, p, 0.0f, 0.0f, 0.0f, 16.0f, 1.5f, 16.0f, DARK, WHITE, 0);
        box(vc, p, 0.5f, 1.5f, 0.5f, 15.5f, 4.5f, 15.5f, BASE_TEX, WHITE, 0);
        box(vc, p, 1.2f, 4.5f, 1.2f, 14.8f, 5.5f, 14.8f, BRASS, 0xFFE6C270, 0);

        // 4 iron-and-brass corner cage struts (Y 5.5..28.0)
        float[][] corners = {{1.5f, 1.5f}, {13.3f, 1.5f}, {1.5f, 13.3f}, {13.3f, 13.3f}};
        for (float[] c : corners) {
            box(vc, p, c[0], 5.5f, c[1], c[0] + 1.2f, 28.0f, c[1] + 1.2f, DARK, WHITE, 0);
            box(vc, p, c[0] - 0.1f, 15.6f, c[1] - 0.1f, c[0] + 1.3f, 16.6f, c[1] + 1.3f, BRASS, LIGHT_BRASS, 0);
        }

        // Upper heavy containment cap (Y 28.0..32.0)
        box(vc, p, 1.0f, 28.0f, 1.0f, 15.0f, 29.0f, 15.0f, BRASS, 0xFFE6C270, 0);
        box(vc, p, 0.8f, 29.0f, 0.8f, 15.2f, 31.2f, 15.2f, CAP_TEX, WHITE, 0);
        box(vc, p, 3.0f, 31.2f, 3.0f, 13.0f, 32.0f, 13.0f, DARK, WHITE, 0);
        box(vc, p, 6.5f, 31.5f, 6.5f, 9.5f, 32.4f, 9.5f, BRASS, LIGHT_BRASS, 0);
    }

    private static void bakeSidePedestalRight(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -4.8f, 0.0f, 2.2f, 0.0f, 3.6f, 6.6f, DARK, WHITE, 0);
        box(vc, p, -5.0f, 3.1f, 2.0f, 0.2f, 3.7f, 6.8f, BRASS, LIGHT_BRASS, 0);
    }

    private static void bakeSidePedestalLeft(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, 16.0f, 0.0f, 2.2f, 20.8f, 3.6f, 6.6f, DARK, WHITE, 0);
        box(vc, p, 15.8f, 3.1f, 2.0f, 21.0f, 3.7f, 6.8f, BRASS, LIGHT_BRASS, 0);
    }

    /** Overhead brass-and-ice outlet pipes auto-connecting from the cage cap to adjacent Cryo-Source Jars. */
    private static void renderJarPipes(VertexConsumer vc, PoseStack.Pose p, Level level, BlockPos base, int light) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            JAR_PROBE.set(base.getX() + d.getStepX(), base.getY(), base.getZ() + d.getStepZ());
            BlockState s = level.getBlockState(JAR_PROBE);
            if (!(s.getBlock() instanceof CryoJarBlock) || s.getValue(CryoJarBlock.HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }
            pipeRun(vc, p, d, 6.2f, 8.2f, 0.95f, 29.0f, 34.0f, BRASS, WHITE, light);
            pipeRun(vc, p, d, 6.2f, 17.4f, 1.0f, 32.2f, 34.0f, BRASS, 0xFFE8C878, light);
            pipeRun(vc, p, d, 10.6f, 12.2f, 1.3f, 31.9f, 34.3f, ICE, WHITE, light);
            pipeRun(vc, p, d, 14.8f, 17.2f, 1.2f, 31.4f, 33.8f, BRASS, WHITE, light);
        }
    }

    private static void pipeRun(VertexConsumer vc, PoseStack.Pose p, Direction d, float u0, float u1, float halfW,
                                float y0, float y1, Identifier tex, int tint, int light) {
        float a0 = 8 + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u0 : -u1);
        float a1 = 8 + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u1 : -u0);
        if (d.getAxis() == Direction.Axis.X) {
            box(vc, p, a0, y0, 8 - halfW, a1, y1, 8 + halfW, tex, tint, light);
        } else {
            box(vc, p, 8 - halfW, y0, a0, 8 + halfW, y1, a1, tex, tint, light);
        }
    }
}
