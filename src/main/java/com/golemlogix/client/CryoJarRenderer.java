package com.golemlogix.client;

import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.JarForm;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.CRYO;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.fitWall;

/**
 * Pure 16x16 Cryo-Source Jar renderer, two blocks high, drawn from its lower half: a dark brick plinth with a cyan
 * sight-tube, brass valves, and gauge; a verdigris-framed glass flask holding icy Cryo-Source; a louvred brass cap
 * under snow with icicles and vent pipe; and a small copper golem on a side bracket turning the valve. Joined
 * multiblocks delegate to {@link JarWholeRenderer}.
 * <p>
 * Pixels in the north-facing frame: front is Z 0, viewer's right is -X; Y 0..32 over both halves.
 */
public class CryoJarRenderer implements BlockEntityRenderer<CryoJarBlockEntity> {
    private static final float FLASK_BOTTOM = 9.06f, FLASK_TOP = 20.94f;

    private static final Vector3f GOLEM_POS = new Vector3f(-1.8f * PIXEL, 11.2f * PIXEL, 2.8f * PIXEL);
    private static final Vector3f FWD_EAST = new Vector3f(1f, 0f, 0f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final PoseStack SCRATCH_POSE = new PoseStack();

    /** Pre-baked static parts of a single jar (invalidated automatically when the block atlas reloads). */
    private record SingleMeshes(int atlasEpoch, Baked body,
                                Baked bracket, Baked wheel) {
    }

    private static SingleMeshes singleMeshes;

    public static void clearBaked() {
        singleMeshes = null;
    }

    private static SingleMeshes singleMeshes() {
        int epoch = Sprites.atlasEpoch();
        if (singleMeshes == null || singleMeshes.atlasEpoch() != epoch) {
            singleMeshes = new SingleMeshes(epoch,
                    Baked.bake(CryoJarRenderer::bakeSingleBody),
                    Baked.bake((vc, p) -> {
                        box(vc, p.last(), 1f, 9f, 2f, 2f, 21f, 3f, Sc16Tex.COPPER, WHITE, 0);
                        box(vc, p.last(), -3f, 10f, 1f, 1f, 11f, 5f, Sc16Tex.IRON, WHITE, 0);
                        box(vc, p.last(), -3f, 9f, 2f, 1f, 10f, 4f, Sc16Tex.BRONZE, WHITE, 0);
                    }),
                    Baked.bake((vc, p) -> MachineParts.wheelX(vc, p, 0f, 0f, 0f, 2.0f, 0f, 0)));
        }
        return singleMeshes;
    }

    /** Cached iron golem parts for {@link AntigravityReactorRenderer} so children are never looked up by string each frame. */
    record IronGolemParts(ModelPart root, ModelPart head, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg) {
        static IronGolemParts bake(BlockEntityRendererProvider.Context context) {
            ModelPart root = context.bakeLayer(ModelLayers.IRON_GOLEM);
            return new IronGolemParts(root, root.getChild("head"), root.getChild("right_arm"), root.getChild("left_arm"),
                    root.getChild("right_leg"), root.getChild("left_leg"));
        }
    }

    private final IronGolemParts ironGolem;

    public CryoJarRenderer(BlockEntityRendererProvider.Context context) {
        ironGolem = IronGolemParts.bake(context);
    }

    /** Headless constructor for culling/bounds tests without a live renderer context. */
    public static CryoJarRenderer createForTest() {
        return new CryoJarRenderer();
    }

    CryoJarRenderer() {
        ironGolem = null;
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public boolean shouldRenderOffScreen(CryoJarBlockEntity be) {
        return true;
    }

    @Override
    public boolean shouldRender(CryoJarBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        boolean valid = state.hasProperty(CryoJarBlock.FACING) && state.hasProperty(CryoJarBlock.HALF);
        boolean lower = valid && state.getValue(CryoJarBlock.HALF) == DoubleBlockHalf.LOWER;
        return shouldRenderJar(valid, lower, be.form(), be.isController(), be.getBlockPos(), cameraPos, getViewDistance());
    }

    static boolean shouldRenderJar(boolean validState, boolean isLower, JarForm form, boolean isController,
                                   BlockPos pos, Vec3 cameraPos, int viewDistance) {
        return com.golemlogix.system.ClientRenderMath.shouldRenderCryoJar(
                validState, isLower, form == JarForm.SINGLE, isController,
                (pos.getX() + 0.5) - cameraPos.x,
                (pos.getY() + 0.5) - cameraPos.y,
                (pos.getZ() + 0.5) - cameraPos.z,
                viewDistance);
    }

    @Override
    public AABB getRenderBoundingBox(CryoJarBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return switch (be.form()) {
            case SINGLE -> new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 1.5, p.getY() + 2.2, p.getZ() + 1.5);
            case GIGA -> new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 2.5, p.getY() + 4.5, p.getZ() + 2.5);
            case SUPER -> new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 3.5, p.getY() + 8.5, p.getZ() + 3.5);
        };
    }

    @Override
    public void render(CryoJarBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(CryoJarBlock.FACING) || state.getValue(CryoJarBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }
        if (be.form() != JarForm.SINGLE) {
            if (be.isController()) {
                JarWholeRenderer.render(be, ironGolem, partialTick, pose, buffers);
            }
            return;
        }
        BlockPos pos = be.getBlockPos();
        int light = LevelRenderer.getLightColor(level, pos.above());
        float fill = Mth.lerp(partialTick, be.fillPrev, be.fill);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 61L)) % 72000L) + partialTick;
        boolean charged = be.clientSource() > 0;
        RenderType solid = Sprites.blocksCutout();

        VertexConsumer vc = buffers.getBuffer(solid);
        boolean pipeAbove = MachineParts.jarSockets(vc, pose.last(), level, pos, light);
        Direction facing = state.getValue(CryoJarBlock.FACING);
        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 1.0f, 0.5f) < CREW_SIGHT_SQ;
        float golemTurn = showCrew ? MachineParts.golemTurn(level, pos, facing, 2) : 0f;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        SingleMeshes baked = singleMeshes();
        baked.body().draw(buffers, solid, p, light, 0);

        int rune = MachineParts.cyanRuneColor(time, charged);
        MachineParts.plinthSightTube(vc, p, 1.5f, 1.65f, 14.5f, 3.70f, 1.0f, rune, charged, time, 0f, light, showCrew);
        if (!pipeAbove) {
            box(vc, p, 7f, 29f, 7f, 9f, 31f, 9f, Sc16Tex.BRASS, WHITE, light);
            box(vc, p, 6f, 31f, 6f, 10f, 32f, 10f, Sc16Tex.ICE, WHITE, light);
        }

        if (showCrew) {
            renderGolemBracket(baked, solid, pose, buffers, golemTurn, light, time, charged);
        }
        renderFluidAndGlass(p, buffers, fill, light);
        pose.popPose();
    }

    private static void renderGolemBracket(SingleMeshes baked, RenderType solid, PoseStack pose, MultiBufferSource buffers,
                                           float golemTurn, int light, float time, boolean charged) {
        float turn = MachineParts.valveTurnAngle(time, charged);
        PoseStack.Pose bp = SCRATCH_POSE.last();
        bp.pose().set(pose.last().pose());
        bp.normal().set(pose.last().normal());
        if (golemTurn != 0f) {
            SCRATCH_QUAT.rotationY(golemTurn * Mth.DEG_TO_RAD);
            bp.pose().rotateAround(SCRATCH_QUAT, 0.5f, 0.5f, 0.5f);
            bp.normal().rotate(SCRATCH_QUAT);
        }
        baked.bracket().draw(buffers, solid, bp, light, 0);

        SCRATCH_QUAT.rotationX(turn * Mth.DEG_TO_RAD);
        bp.pose().translate(0.6f * PIXEL, 14.2f * PIXEL, 2.8f * PIXEL).rotate(SCRATCH_QUAT);
        bp.normal().rotate(SCRATCH_QUAT);
        baked.wheel().draw(buffers, solid, bp, light, 0);

        bp.pose().set(pose.last().pose());
        bp.normal().set(pose.last().normal());
        if (golemTurn != 0f) {
            SCRATCH_QUAT.rotationY(golemTurn * Mth.DEG_TO_RAD);
            bp.pose().rotateAround(SCRATCH_QUAT, 0.5f, 0.5f, 0.5f);
            bp.normal().rotate(SCRATCH_QUAT);
        }
        float reach = charged ? -1.15f + 0.12f * Mth.sin(turn * Mth.DEG_TO_RAD) : -0.9f;
        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(reach, 0.2f, reach, -0.2f, 0.15f * Mth.sin(time * 0.017f));
        CopperGolemPuppet.render(SCRATCH_POSE, buffers, light, GOLEM_POS, FWD_EAST,
                UP, 0.36f, new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0.08f), 1, null, arms);
    }

    private static void renderFluidAndGlass(PoseStack.Pose p, MultiBufferSource buffers, float fill, int light) {
        VertexConsumer tv = buffers.getBuffer(Sprites.blocksTranslucent());
        if (fill > 0.002f) {
            float top = FLASK_BOTTOM + (FLASK_TOP - FLASK_BOTTOM) * Math.min(1f, fill);
            box(tv, p, 3.4f, FLASK_BOTTOM, 3.4f, 12.6f, top, 12.6f, CRYO, 0xE0FFFFFF, LightTexture.FULL_BRIGHT);
        }
        box(tv, p, 3f, 9.02f, 3f, 13f, 20.98f, 13f, Sc16Tex.GLASS, WHITE, light);
    }

    private static void bakeSingleBody(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        // Integer-voxel dark occult-victorian plinth: cast-iron foot, dark brick core, bronze collar
        box(vc, p, 1f, 0f, 1f, 15f, 1f, 15f, Sc16Tex.IRON, WHITE, 0);
        box(vc, p, 1f, 1f, 1f, 15f, 6f, 15f, Sc16Tex.BRICK, WHITE, 0);
        box(vc, p, 1f, 6f, 1f, 15f, 8f, 15f, Sc16Tex.BRONZE, WHITE, 0);
        // Front aged-brass valves & pressure gauge
        box(vc, p, 10f, 4f, 0f, 11f, 6f, 1f, Sc16Tex.BRASS, WHITE, 0);
        box(vc, p, 13f, 4f, 0f, 14f, 6f, 1f, Sc16Tex.BRASS, WHITE, 0);
        fitWall(vc, p, 2f, 4f, 6f, 8f, 0.8f, Sc16Tex.GAUGE, WHITE, 0);
        // 4 integer verdigris/bronze corner posts & flask rings
        for (int[] c : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            box(vc, p, c[0], 9f, c[1], c[0] + 1f, 21f, c[1] + 1f, Sc16Tex.FRAME, WHITE, 0);
        }
        box(vc, p, 2f, 8f, 2f, 14f, 9f, 14f, Sc16Tex.BRONZE, WHITE, 0);
        box(vc, p, 2f, 21f, 2f, 14f, 22f, 14f, Sc16Tex.BRONZE, WHITE, 0);
        // Louvred aged-brass cap + snow crown + crisp frost icicles
        // The core ends under the last louvre. The ice hangs in front of the brass lip.
        box(vc, p, 2f, 22f, 2f, 14f, 27f, 14f, Sc16Tex.BRASS, Sc16Tex.BRASS_DIM, 0);
        for (int y = 23; y <= 27; y += 2) {
            box(vc, p, 1f, y, 1f, 15f, y + 1f, 15f, Sc16Tex.BRASS, WHITE, 0);
        }
        box(vc, p, 1f, 28f, 1f, 15f, 29f, 15f, Sc16Tex.SNOW, WHITE, 0);
        for (int[] ic : new int[][]{{2, 2}, {6, 1}, {10, 2}, {13, 1}}) {
            box(vc, p, ic[0], 28f - ic[1], 0.4375f, ic[0] + 1f, 28f, 1f, Sc16Tex.ICE, WHITE, 0);
        }
    }
}
