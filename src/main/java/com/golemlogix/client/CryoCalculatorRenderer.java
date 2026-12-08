package com.golemlogix.client;

import com.golemlogix.blockentity.CryoCalculatorBlockEntity;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;

/**
 * Dynamic 16x16 Dark Occult-Victorian renderer for {@code golem_logix:cryo_calculator}:
 * inside both front and back glazed bays, 2 chunky 6x2x2 dark aged-brass counting rollers spinning around X
 * at opposing ratios (1.0 and -0.65); on left and right flanks, 2 interlocking dark-copper side cogwheels;
 * on the dark-walnut roof deck (y=16), the original living {@link SnowCrew} multi-height snowmen &amp;
 * Atlant foreman assembling the floating current-step item.
 */
public class CryoCalculatorRenderer implements BlockEntityRenderer<CryoCalculatorBlockEntity> {
    private static final ResourceLocation DRUM_TEX   = modBlock("calc16_drum");
    private static final ResourceLocation BRONZE_TEX = modBlock("cm16_bronze");
    private static final ResourceLocation COPPER_TEX = modBlock("j16_copper");
    private static final ResourceLocation IRON_TEX   = modBlock("j16_iron");

    private static final int WHITE = 0xFFFFFFFF;

    private static final float[] ROLLER_Y = {6.0f, 10.0f};
    private static final float[] ROLLER_Z = {3.0f, 13.0f};
    private static final float[] ROLLER_RATIO = {1.0f, -0.65f};
    private static final float[] SIDE_X = {3.0f, 13.0f};

    private static final Direction[] DIRS = Direction.values();
    private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();
    private static final Vector3f PROJ = new Vector3f();
    private static final Map<CryoCalculatorBlockEntity, ClockworkState> CLOCKWORK = new WeakHashMap<>();

    private record Meshes(int atlasEpoch,
                          Baked countingRoller,
                          Baked sideGear) {
    }

    private static final class ClockworkState {
        long lastTick = Long.MIN_VALUE;
        long lightTick = Long.MIN_VALUE;
        int cachedBayLight;
        int cachedTopLight;
        float angle;
    }

    private static Meshes meshes;

    public CryoCalculatorRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void clearBaked() {
        meshes = null;
        CLOCKWORK.clear();
    }

    @Override
    public AABB getRenderBoundingBox(CryoCalculatorBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 1.4, 0);
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    Baked.bake(CryoCalculatorRenderer::bakeCountingRoller),
                    Baked.bake((vc, p) -> bakeCogwheelX(vc, p, COPPER_TEX, BRONZE_TEX, 2.2f, 1.0f))
            );
        }
        return meshes;
    }

    private static void bakeCogwheelX(VertexConsumer vc, PoseStack pose, ResourceLocation toothTex, ResourceLocation hubTex,
                                      float outerRadiusPx, float thicknessPx) {
        float halfT = thicknessPx * 0.5f;
        float coreR = Math.max(1.0f, outerRadiusPx - 0.8f);
        box(vc, pose.last(), -halfT, -coreR, -coreR, halfT, coreR, coreR, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT, -0.75f, -outerRadiusPx, halfT, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.02f, -outerRadiusPx, -0.75f, halfT - 0.02f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(45f));
        box(vc, pose.last(), -halfT + 0.04f, -0.75f, -outerRadiusPx, halfT - 0.04f, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.06f, -outerRadiusPx, -0.75f, halfT - 0.06f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.popPose();
        box(vc, pose.last(), -(halfT + 0.25f), -1.0f, -1.0f, halfT + 0.25f, 1.0f, 1.0f, hubTex, WHITE, 0);
    }

    private static void bakeCountingRoller(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        box(vc, p, -5.0f, -0.5f, -0.5f, 5.0f, 0.5f, 0.5f, IRON_TEX, WHITE, 0);
        box(vc, p, -3.0f, -1.0f, -1.0f, 3.0f, 1.0f, 1.0f, DRUM_TEX, WHITE, 0);
    }

    @Override
    public void render(CryoCalculatorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        BlockState state = be.getBlockState();
        boolean active = state.hasProperty(GolemProperties.ACTIVE) && state.getValue(GolemProperties.ACTIVE);
        long gameTime = level.getGameTime();
        float time = (gameTime % 72000L) + partialTick;
        float spin = Mth.lerp(partialTick, be.spinPrev, be.spin);
        float foreman = Mth.lerp(partialTick, be.foremanPrev, be.foreman);

        ClockworkState st = CLOCKWORK.computeIfAbsent(be, k -> new ClockworkState());
        if (st.lightTick != gameTime) {
            BlockPos pos = be.getBlockPos();
            st.cachedTopLight = LevelRenderer.getLightColor(level, pos.above());
            st.cachedBayLight = bayLight(level, pos, spin, active);
            st.lightTick = gameTime;
        }
        float angle = advanceClockwork(st, gameTime, partialTick, active ? Math.max(spin, 0.75f) : spin);

        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutout();

        // 1. Front & back glazed bays: 2 chunky 6x2x2 dark aged-brass counting rollers
        for (int b = 0; b < ROLLER_Z.length; b++) {
            float dir = (b == 0) ? 1f : -1f;
            float z = ROLLER_Z[b];
            for (int r = 0; r < ROLLER_Y.length; r++) {
                pose.pushPose();
                pose.translate(8.0f * PIXEL, ROLLER_Y[r] * PIXEL, z * PIXEL);
                pose.mulPose(Axis.XP.rotationDegrees(angle * ROLLER_RATIO[r] * dir));
                m.countingRoller().draw(buffers, cutout, pose.last(), st.cachedBayLight, 0);
                pose.popPose();
            }
        }

        // 2. Left & right flanks: 2 interlocking dark-copper side cogwheels per flank
        for (float x : SIDE_X) {
            pose.pushPose();
            pose.translate(x * PIXEL, 6.0f * PIXEL, 6.5f * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(angle * 1.1f));
            m.sideGear().draw(buffers, cutout, pose.last(), st.cachedBayLight, 0);
            pose.popPose();

            pose.pushPose();
            pose.translate(x * PIXEL, 10.0f * PIXEL, 9.5f * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(-angle * 1.1f + 22.5f));
            m.sideGear().draw(buffers, cutout, pose.last(), st.cachedBayLight, 0);
            pose.popPose();
        }

        // 3. Dark-walnut roof deck (y=16): ORIGINAL multi-height SnowCrew + Atlant foreman
        float appear = PixelMesh.smoothstep(spin);
        float bob = Mth.sin(time * 0.1f) * 0.03f;
        PROJ.set(0.5f, 1.0f + 0.78f * appear + bob, 0.5f);
        SnowCrew.render(pose, buffers, st.cachedTopLight, time, be.getBlockPos().asLong(), 1.0f, spin, foreman, PROJ);

        // 4. Floating mini item preview of current step above the SnowCrew
        ItemStack current = be.clientDisplayItem();
        if (!current.isEmpty() && appear > 0.005f) {
            float size = (current.getItem() instanceof BlockItem ? 0.5f : 0.42f) * appear;
            pose.pushPose();
            pose.translate(PROJ.x, PROJ.y, PROJ.z);
            pose.mulPose(Axis.YP.rotationDegrees(time * 3.0f));
            pose.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(current, ItemDisplayContext.FIXED,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
            pose.popPose();
        }
    }

    private static float advanceClockwork(ClockworkState st, long gameTime, float partialTick, float spin) {
        float speed = 0.30f + 4.4f * spin;
        if (st.lastTick == Long.MIN_VALUE) {
            st.lastTick = gameTime;
        } else if (gameTime != st.lastTick) {
            long dt = gameTime - st.lastTick;
            if (dt > 0L) {
                st.angle = (st.angle + speed * Math.min(4L, dt)) % 3600f;
            }
            st.lastTick = gameTime;
        }
        return st.angle + speed * partialTick;
    }

    private static int bayLight(Level level, BlockPos pos, float spin, boolean active) {
        int block = (active || spin > 0.05f) ? 9 : 5;
        int sky = 0;
        for (Direction d : DIRS) {
            LIGHT_POS.setWithOffset(pos, d);
            int c = LevelRenderer.getLightColor(level, LIGHT_POS);
            block = Math.max(block, LightTexture.block(c));
            sky = Math.max(sky, LightTexture.sky(c));
        }
        return LightTexture.pack(block, sky);
    }
}
