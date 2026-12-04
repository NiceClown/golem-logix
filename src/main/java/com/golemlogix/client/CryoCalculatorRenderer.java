package com.golemlogix.client;

import com.golemlogix.blockentity.CryoCalculatorBlockEntity;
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
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Cryo-Calculator at work: inside the glazed brass-and-copper arithmometer bays, three horizontal toothed brass counting drums
 * and interlocking copper side cogwheels turn smoothly with {@code spin}. On the walnut roof deck, a crew of snowmen of
 * different heights assembles the item, tossing packed-ice parts into a mini model of the current step (and a foreman with an
 * atlant head appears when coprocessors boost the work; see {@link SnowCrew}).
 */
public class CryoCalculatorRenderer implements BlockEntityRenderer<CryoCalculatorBlockEntity> {
    private static final ResourceLocation DRUM_BRASS = modBlock("calc_drum_brass");
    private static final ResourceLocation GEAR_COPPER = modBlock("calc_gear_copper");
    private static final ResourceLocation BRASS = modBlock("calc_brass");
    private static final ResourceLocation IRON = modBlock("calc_iron");

    private static final int WHITE = 0xFFFFFFFF;
    private static final float[] DRUM_Y = {4.50f, 6.65f, 8.80f};
    private static final float[] DRUM_Z = {3.10f, 12.90f};
    private static final float[] DRUM_RATIO = {1.0f, -0.65f, 0.40f};
    private static final float[] PINION_X = {3.55f, 12.45f};
    private static final float[] PINION_Y = {5.58f, 7.72f};
    private static final float[] SIDE_X = {2.72f, 13.28f};

    private static final Direction[] DIRS = Direction.values();
    private static final double DETAIL_SIGHT_SQ = 32.0 * 32.0;
    private static final Vector3f PROJ = new Vector3f();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();
    private static final Map<CryoCalculatorBlockEntity, ClockworkState> CLOCKWORK = new WeakHashMap<>();

    private record Meshes(int atlasEpoch, Baked countingDrum, Baked sideGear) {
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

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    Baked.bake(CryoCalculatorRenderer::bakeCountingDrum),
                    Baked.bake(CryoCalculatorRenderer::bakeSideGear)
            );
        }
        return meshes;
    }

    private static void bakeCountingDrum(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite drum = sprite(DRUM_BRASS);
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);

        // Axle rod extending into the vertical brass stanchions (x = -3.50..+3.50)
        box(vc, pose.last(), -3.50f, -0.22f, -0.22f, 3.50f, 0.22f, 0.22f, iron, WHITE, 0);
        // Brass end flange collars
        box(vc, pose.last(), -2.95f, -0.82f, -0.82f, -2.65f, 0.82f, 0.82f, brass, WHITE, 0);
        box(vc, pose.last(), 2.65f, -0.82f, -0.82f, 2.95f, 0.82f, 0.82f, brass, WHITE, 0);

        // 8-sided toothed counting drum barrel (alternating X inset eliminates coplanar overlap)
        for (int i = 0; i < 8; i++) {
            float dx = (i % 2 == 0) ? 0f : 0.025f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(i * 45f));
            box(vc, pose.last(), -2.64f + dx, 0.34f, -0.32f, 2.64f - dx, 0.66f, 0.32f, drum, WHITE, 0);
            box(vc, pose.last(), -2.48f + dx, 0.66f, -0.15f, 2.48f - dx, 0.86f, 0.15f, drum, WHITE, 0);
            pose.popPose();
        }
    }

    private static void bakeSideGear(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite copper = sprite(GEAR_COPPER);
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);

        // Axle & brass center hub
        box(vc, pose.last(), -0.42f, -0.20f, -0.20f, 0.42f, 0.20f, 0.20f, iron, WHITE, 0);
        box(vc, pose.last(), -0.34f, -0.36f, -0.36f, 0.34f, 0.36f, 0.36f, brass, WHITE, 0);
        // Copper gear body
        box(vc, pose.last(), -0.24f, -0.76f, -0.76f, 0.24f, 0.76f, 0.76f, copper, WHITE, 0);
        // 8 interlocking copper teeth in YZ plane (alternating X inset avoids overlap flicker)
        for (int t = 0; t < 8; t++) {
            float tx = (t % 2 == 0) ? 0.02f : 0.05f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(t * 45f));
            box(vc, pose.last(), -0.24f + tx, 0.74f, -0.17f, 0.24f - tx, 1.06f, 0.17f, copper, WHITE, 0);
            pose.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(CryoCalculatorBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 1.4, 0);
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void render(CryoCalculatorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }
        long gameTime = level.getGameTime();
        float time = (gameTime % 72000L) + partialTick;
        float spin = Mth.lerp(partialTick, be.spinPrev, be.spin);
        float foreman = Mth.lerp(partialTick, be.foremanPrev, be.foreman);
        boolean showDetail = MachineParts.cameraDistSq(pose, 0.5f, 0.75f, 0.5f) < DETAIL_SIGHT_SQ;

        ClockworkState st = CLOCKWORK.computeIfAbsent(be, k -> new ClockworkState());
        if (showDetail) {
            if (st.lightTick != gameTime) {
                BlockPos pos = be.getBlockPos();
                st.cachedTopLight = LevelRenderer.getLightColor(level, pos.above());
                st.cachedBayLight = bayLight(level, pos, spin);
                st.lightTick = gameTime;
            }
            float drumAngle = advanceClockwork(st, gameTime, partialTick, spin);
            renderClockwork(pose, buffers, st.cachedBayLight, drumAngle);
        }

        float appear = PixelMesh.smoothstep(spin);
        float bob = Mth.sin(time * 0.1f) * 0.03f;
        PROJ.set(0.5f, 1.0f + 0.78f * appear + bob, 0.5f);
        if (showDetail) {
            SnowCrew.render(pose, buffers, st.cachedTopLight, time, be.getBlockPos().asLong(), 1.0f, spin, foreman, PROJ);
        }

        // mini model of the current item: floats above the roof while the calculator works (held by the visual window)
        ItemStack current = be.clientDisplayItem();
        if (!current.isEmpty() && appear > 0.005f) {
            float size = (current.getItem() instanceof BlockItem ? 0.5f : 0.42f) * appear;
            pose.pushPose();
            pose.translate(PROJ.x, PROJ.y, PROJ.z);
            pose.mulPose(SCRATCH_QUAT.rotationY(time * 3f * Mth.DEG_TO_RAD));
            pose.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(current, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    pose, buffers, level, 0);
            pose.popPose();
        }
    }

    private static float advanceClockwork(ClockworkState st, long gameTime, float partialTick, float spin) {
        float speed = 0.25f + 4.5f * spin;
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

    private static void renderClockwork(PoseStack pose, MultiBufferSource buffers, int light, float angle) {
        Meshes m = meshes();
        RenderType cutout = Sprites.blocksCutoutNoCull();

        // 1. 3 horizontal brass toothed counting drums inside front & back bays
        for (int b = 0; b < DRUM_Z.length; b++) {
            float dir = (b == 0) ? 1f : -1f;
            float z = DRUM_Z[b];
            for (int i = 0; i < DRUM_Y.length; i++) {
                pose.pushPose();
                pose.translate(8.0f * PIXEL, DRUM_Y[i] * PIXEL, z * PIXEL);
                pose.mulPose(SCRATCH_QUAT.rotationX(angle * DRUM_RATIO[i] * dir * Mth.DEG_TO_RAD));
                m.countingDrum().draw(buffers, cutout, pose.last(), light, 0);
                pose.popPose();
            }

            // Meshing copper pinion cogwheels on both ends of the counting drums
            for (int px = 0; px < PINION_X.length; px++) {
                for (int py = 0; py < PINION_Y.length; py++) {
                    float gearDir = ((px + py) % 2 == 0) ? 1.25f : -1.25f;
                    float phaseOffset = ((px + py) % 2 == 0) ? 0f : 22.5f;
                    pose.pushPose();
                    pose.translate(PINION_X[px] * PIXEL, PINION_Y[py] * PIXEL, z * PIXEL);
                    pose.scale(0.85f, 0.85f, 0.85f);
                    pose.mulPose(SCRATCH_QUAT.rotationX((angle * gearDir + phaseOffset) * Mth.DEG_TO_RAD));
                    m.sideGear().draw(buffers, cutout, pose.last(), light, 0);
                    pose.popPose();
                }
            }
        }

        // 2. Interlocking copper side cogwheels flanking the glowing side frost diamonds
        for (int sx = 0; sx < SIDE_X.length; sx++) {
            float x = SIDE_X[sx];
            drawSideGear(pose, buffers, cutout, m.sideGear(), light, x, 5.00f, 5.60f, 1.0f, angle * 1.1f);
            drawSideGear(pose, buffers, cutout, m.sideGear(), light, x, 10.00f, 10.40f, 1.0f, -angle * 1.1f + 22.5f);
            drawSideGear(pose, buffers, cutout, m.sideGear(), light, x, 5.00f, 10.40f, 0.80f, angle * 1.4f + 22.5f);
            drawSideGear(pose, buffers, cutout, m.sideGear(), light, x, 10.00f, 5.60f, 0.80f, -angle * 1.4f);
        }
    }

    private static void drawSideGear(PoseStack pose, MultiBufferSource buffers, RenderType cutout, Baked gear,
                                     int light, float x, float y, float z, float scale, float deg) {
        pose.pushPose();
        pose.translate(x * PIXEL, y * PIXEL, z * PIXEL);
        pose.scale(scale, scale, scale);
        pose.mulPose(SCRATCH_QUAT.rotationX(deg * Mth.DEG_TO_RAD));
        gear.draw(buffers, cutout, pose.last(), light, 0);
        pose.popPose();
    }

    private static int bayLight(Level level, BlockPos pos, float spin) {
        int block = spin > 0.05f ? 8 : 5;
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
