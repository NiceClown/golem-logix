package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.blockentity.CardCatalogBlockEntity;
import com.golemlogix.blocks.CardCatalogBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.init.ModItems;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Pure 16x16 Dark Occult-Victorian renderer for the formed {@code 5x2x2} {@code golem_logix:punch_card_catalog}
 * multiblock ({@code 80 x 32 x 32} integer model pixels):
 * warm oiled walnut, dark bronze pilasters/cornice, tarnished copper siding, muted aged-brass trim,
 * 16 chunky 7x6 sliding card drawers, round brass-bezeled glowing cyan porthole lens, 4 rotating parchment
 * punch-card roof cylinders, and the original {@link CopperGolemPuppet} side guardians holding
 * {@link ModItems#COPPER_PUNCH_CARD} on vanilla copper pedestals.
 */
public class CardCatalogRenderer implements BlockEntityRenderer<CardCatalogBlockEntity> {
    public static final int DRAWERS = 16;

    static final ResourceLocation CAT16_IRON   = modBlock("cat16_iron");
    static final ResourceLocation CAT16_BRONZE = modBlock("cm16_cat_bronze");
    static final ResourceLocation CAT16_BRASS  = modBlock("cat16_brass");
    static final ResourceLocation CAT16_COPPER = modBlock("cat16_copper");
    static final ResourceLocation CAT16_WALNUT = modBlock("cat16_walnut");
    static final ResourceLocation CAT16_DRAWER = modBlock("cat16_drawer");
    static final ResourceLocation CAT16_CARDS  = modBlock("cat16_cards");
    static final ResourceLocation CAT16_SCREEN = modBlock("cat16_screen");
    static final ResourceLocation CAT16_DRUM   = modBlock("cat16_drum");
    static final ResourceLocation FROST        = modBlock("j16_frost");
    static final ResourceLocation FROST_GLOW   = modBlock("j16_frost_glow");

    private static final ResourceLocation[] PEDESTAL_TEX = {
            mcBlock("copper_block"),
            mcBlock("exposed_copper"),
            mcBlock("weathered_copper"),
            mcBlock("oxidized_copper")
    };

    private static final int WHITE = 0xFFFFFFFF;
    private static final int TRAY_FLOOR_TINT = 0xFFBFA892;

    static final int[] DRAWER_COL_X = {-14, -5, 14, 23};
    private static final int[] DRAWER_ROW_Y = {3, 10, 17, 24};
    private static final float[][] ROLLER_X = {{-12.3f, -4.2f}, {-2.3f, 5.8f}, {7.7f, 15.8f}, {17.7f, 25.8f}};
    private static final float ROLLER_Y = 36f;
    private static final float ROLLER_Z = 7f;

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f FWD_NORTH = new Vector3f(0f, 0f, -1f);
    private static final Vector3f SCRATCH_POS = new Vector3f();
    private static final Supplier<ItemStack> PUNCH_CARD = Suppliers.memoize(() -> new ItemStack(ModItems.COPPER_PUNCH_CARD.get()));

    private record Meshes(int atlasEpoch,
                          Baked cabinet,
                          Baked[] rollers,
                          Baked cogwheel) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    public CardCatalogRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            Baked[] rollers = new Baked[ROLLER_X.length];
            for (int r = 0; r < ROLLER_X.length; r++) {
                float x0 = ROLLER_X[r][0];
                float x1 = ROLLER_X[r][1];
                rollers[r] = Baked.bake((vc, pose) -> CatalogCabinetMesh.bakeParchmentRoller(vc, pose, x0, x1));
            }
            meshes = new Meshes(
                    epoch,
                    Baked.bake(CatalogCabinetMesh::bakeCabinet),
                    rollers,
                    Baked.bake(CatalogCabinetMesh::bakeCogwheel)
            );
        }
        return meshes;
    }

    @Override
    public boolean shouldRender(CardCatalogBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CardCatalogBlock.FORMED) || !state.getValue(CardCatalogBlock.FORMED)) {
            return false;
        }
        return BlockEntityRenderer.super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(CardCatalogBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        BlockState s = be.getBlockState();
        if (!s.hasProperty(CardCatalogBlock.FACING)) {
            return new AABB(pos);
        }
        Direction f = s.getValue(CardCatalogBlock.FACING);
        Direction cw = f.getClockWise();
        Direction back = f.getOpposite();
        int dxA = Math.abs(cw.getStepX()) * 2;
        int dzA = Math.abs(cw.getStepZ()) * 2;
        int dxD = back.getStepX();
        int dzD = back.getStepZ();
        return new AABB(
                pos.getX() - dxA + Math.min(0, dxD) - 1.5,
                pos.getY() - 1.5,
                pos.getZ() - dzA + Math.min(0, dzD) - 1.5,
                pos.getX() + 1 + dxA + Math.max(0, dxD) + 1.5,
                pos.getY() + 2.0 + 1.5,
                pos.getZ() + 1 + dzA + Math.max(0, dzD) + 1.5
        );
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public boolean shouldRenderOffScreen(CardCatalogBlockEntity be) {
        return true;
    }

    @Override
    public void render(CardCatalogBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(CardCatalogBlock.FORMED) || !state.getValue(CardCatalogBlock.FORMED)) {
            return;
        }

        Direction facing = state.getValue(CardCatalogBlock.FACING);
        float time = (level.getGameTime() % 72000L) + partialTick;
        int light = LevelRenderer.getLightColor(level, be.getBlockPos().relative(facing));
        light = LightTexture.pack(Math.max(LightTexture.block(light), 6), LightTexture.sky(light));

        float open = smoothstep(Mth.lerp(partialTick, be.drawersPrev, be.drawers));
        float drums = Mth.lerp(partialTick, be.drumsPrev, be.drums);
        int cap = Math.max(1, be.clientCapacity());
        float fill = be.clientCapacity() == 0 ? 0f : Math.min(1f, be.clientCards() / (float) cap);

        Meshes baked = meshes();
        RenderType solid = Sprites.blocksCutout();

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        baked.cabinet().draw(buffers, solid, p, light, 0);

        VertexConsumer vc = buffers.getBuffer(solid);
        renderDrawers(be, vc, p, light, time, open);
        renderConsole(vc, pose, p, light, time, open, fill);
        renderRoofRollersAndCog(pose, buffers, solid, baked, light, time, open, drums);
        renderPedestalsAndGuardians(be, vc, pose, p, buffers, light, time, open);

        pose.popPose();
    }

    private static void renderDrawers(CardCatalogBlockEntity be, VertexConsumer vc, PoseStack.Pose p,
                                      int light, float time, float open) {
        TextureAtlasSprite drawerSprite = sprite(CAT16_DRAWER);
        TextureAtlasSprite walnutSprite = sprite(CAT16_WALNUT);
        TextureAtlasSprite cardsSprite = sprite(CAT16_CARDS);

        int idleDrawer = (int) ((time / 70f) % DRAWERS);
        float idlePhase = (time % 70f) / 70f;
        long seed = be.getBlockPos().asLong();

        for (int i = 0; i < DRAWERS; i++) {
            float x = DRAWER_COL_X[i / 4];
            float y = DRAWER_ROW_Y[i % 4];
            float wave = 0.5f + 0.5f * Mth.sin(time * 0.07f + i * 2.1f + (seed & 7L));
            float out = open * (1.5f + 3.5f * wave * wave);
            if (i == (idleDrawer * 5 + 3) % DRAWERS && idlePhase < 0.5f) {
                out = Math.max(out, 3.0f * Mth.sin(idlePhase * 2f * Mth.PI));
            }
            renderDrawer(vc, p, x, y, out, light, drawerSprite, walnutSprite, cardsSprite);
        }
    }

    private static void renderDrawer(VertexConsumer vc, PoseStack.Pose p, float x, float y, float out, int light,
                                     TextureAtlasSprite drawerSprite, TextureAtlasSprite walnutSprite,
                                     TextureAtlasSprite cardsSprite) {
        float zFront = -out;
        float zBack = 1f - out;
        box(vc, p, x, y, zFront, x + 7f, y + 6f, zBack, drawerSprite, WHITE, light);

        if (out > 0.1f) {
            box(vc, p, x, y, zBack, x + 7f, y + 1f, 2f, walnutSprite, TRAY_FLOOR_TINT, light);
            box(vc, p, x, y + 1f, zBack, x + 1f, y + 5f, 2f, walnutSprite, WHITE, light);
            box(vc, p, x + 6f, y + 1f, zBack, x + 7f, y + 5f, 2f, walnutSprite, WHITE, light);

            if (out > 0.3f) {
                float c1z0 = zBack + 0.25f;
                box(vc, p, x + 1f, y + 1f, c1z0, x + 6f, y + 5f, c1z0 + 1f, cardsSprite, WHITE, light);
            }
            if (out > 1.8f) {
                float c2z0 = zBack + 1.75f;
                box(vc, p, x + 1f, y + 1f, c2z0, x + 6f, y + 5f, c2z0 + 1f, cardsSprite, WHITE, light);
            }
        }
    }

    private static void renderConsole(VertexConsumer vc, PoseStack pose, PoseStack.Pose p,
                                      int light, float time, float open, float fill) {
        TextureAtlasSprite screenSprite = sprite(CAT16_SCREEN);
        float u0 = screenSprite.getU0(), v0 = screenSprite.getV0(), u1 = screenSprite.getU1(), v1 = screenSprite.getV1();
        quad(vc, p, 12.4f, 18.6f, -0.18f, 3.6f, 18.6f, -0.18f, 3.6f, 27.4f, -0.18f, 12.4f, 27.4f, -0.18f,
                u0, v0, u1, v1, WHITE, LightTexture.FULL_BRIGHT, 0, 0, -1);
        quad(vc, p, 3.6f, 18.6f, 32.18f, 12.4f, 18.6f, 32.18f, 12.4f, 27.4f, 32.18f, 3.6f, 27.4f, 32.18f,
                u0, v0, u1, v1, WHITE, LightTexture.FULL_BRIGHT, 0, 0, 1);

        if (fill > 0.01f) {
            float fx = 5f + Math.max(0.5f, 6f * fill);
            box(vc, p, 5f, 14f, 0f, fx, 16f, 1f, FROST_GLOW, WHITE, LightTexture.FULL_BRIGHT);
        }

        TextureAtlasSprite ironSprite = sprite(CAT16_IRON);
        TextureAtlasSprite brassSprite = sprite(CAT16_BRASS);
        for (int k = 0; k < 2; k++) {
            float lx = (k == 0) ? 6f : 10f;
            float baseTilt = (k == 0 ? 1f : -1f) * (open > 0.5f ? -18f : 18f);
            float idleSway = 3f * Mth.sin(time * 0.05f + k * 2f);
            pose.pushPose();
            pose.translate(lx * PIXEL, 8f * PIXEL, 0f);
            pose.mulPose(Axis.XP.rotationDegrees(-38f + baseTilt + idleSway));
            PoseStack.Pose lp = pose.last();
            box(vc, lp, -0.5f, 0f, -0.5f, 0.5f, 3f, 0.5f, ironSprite, WHITE, light);
            box(vc, lp, -0.5f, 3f, -0.5f, 0.5f, 4f, 0.5f, brassSprite, WHITE, light);
            pose.popPose();
        }
    }

    private static void renderRoofRollersAndCog(PoseStack pose, MultiBufferSource buffers, RenderType solid,
                                                Meshes baked, int light, float time, float open, float drums) {
        for (int r = 0; r < ROLLER_X.length; r++) {
            float angle = drums * 45f / (1f + (3 - r) * 0.55f) + r * 22.5f;
            pose.pushPose();
            pose.translate(0f, ROLLER_Y * PIXEL, ROLLER_Z * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(angle));
            baked.rollers()[r].draw(buffers, solid, pose.last(), light, 0);
            pose.popPose();
        }

        pose.pushPose();
        pose.translate(28.8f * PIXEL, ROLLER_Y * PIXEL, ROLLER_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(-drums * 60f - time * (open > 0.1f ? 0f : 0.25f)));
        baked.cogwheel().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();
    }

    private static void renderPedestalsAndGuardians(CardCatalogBlockEntity be, VertexConsumer vc, PoseStack pose,
                                                    PoseStack.Pose p, MultiBufferSource buffers,
                                                    int light, float time, float open) {
        for (int k = 0; k < 2; k++) {
            boolean right = (k == 1);
            int ox = Math.max(0, Math.min(3, be.golemOxidation(k)));
            float px0 = right ? 32.02f : -32f;
            float px1 = right ? 48f : -16.02f;
            box(vc, p, px0, 0.02f, 0.5f, px1, 5.8f, 15.5f, PEDESTAL_TEX[ox], WHITE, light);
        }
        for (int k = 0; k < 2; k++) {
            renderOriginalSideGolem(be, pose, buffers, light, time, open, k);
        }
    }

    private static void renderOriginalSideGolem(CardCatalogBlockEntity be, PoseStack pose, MultiBufferSource buffers,
                                                int light, float time, float open, int k) {
        boolean right = k == 1;
        int ox = Math.max(0, Math.min(3, be.golemOxidation(k)));
        float cx = right ? 40.5f : -24.5f;
        float cz = 7.5f;
        float breathe = Mth.sin(time * 0.06f + k * 2f) * 0.02f;
        float wave = open > 0.05f ? open * (0.35f + 0.25f * Mth.sin(time * 0.25f + k)) : 0.08f * Mth.sin(time * 0.03f + k);
        float look = open > 0.05f ? open * 0.35f : 0.15f * Mth.sin(time * 0.012f + k * 3f);
        float scale = 1.15f + breathe;

        Consumer<PoseStack> holdCard = hp -> {
            hp.scale(0.38f, 0.38f, 0.38f);
            hp.mulPose(Axis.XP.rotationDegrees(90f));
            hp.mulPose(Axis.ZP.rotationDegrees(right ? -15f : 15f));
            hp.translate(0f, 0.15f, 0f);
            Minecraft.getInstance().getItemRenderer().renderStatic(PUNCH_CARD.get(), ItemDisplayContext.FIXED,
                    light, OverlayTexture.NO_OVERLAY, hp, buffers, be.getLevel(), 0);
        };
        CopperGolemPuppet.Arms arms = right
                ? new CopperGolemPuppet.Arms(-0.65f - wave, 0.10f, -1.30f, -0.05f, look, holdCard, null)
                : new CopperGolemPuppet.Arms(-1.30f, 0.05f, -0.65f - wave, -0.10f, -look, null, holdCard);

        SCRATCH_POS.set(cx * PIXEL, 6f * PIXEL, cz * PIXEL);
        CopperGolemPuppet.render(pose, buffers, light, SCRATCH_POS, FWD_NORTH,
                UP, scale, new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0f), ox, null, arms);
    }
}
