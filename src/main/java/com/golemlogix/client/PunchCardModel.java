package com.golemlogix.client;

import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.items.CopperPunchCardItem;
import com.golemlogix.items.FluidGhostItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Model of a written punch card: while Shift is held, what the card makes is drawn instead of the card (like AE2 patterns), in the inventory,
 * in a provider, in the hand. A blank card and a card without Shift are drawn as usual.
 */
public final class PunchCardModel extends BakedModelWrapper<BakedModel> {
    /** Only for DevShots screenshots: behave as if Shift were held. */
    public static boolean devShift = false;
    private static final ThreadLocal<Boolean> RENDERING_SHIFT = ThreadLocal.withInitial(() -> false);
    private static BlockEntityWithoutLevelRenderer renderer;
    private final ItemOverrides overrides;

    public PunchCardModel(BakedModel original) {
        super(original);
        ItemOverrides base = original.getOverrides();
        this.overrides = new ItemOverrides() {
            @Nullable
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                if (!RENDERING_SHIFT.get() && (Screen.hasShiftDown() || devShift)) {
                    ItemStack out = shiftOutput(stack);
                    if (!out.isEmpty()) {
                        RENDERING_SHIFT.set(true);
                        try {
                            return new ShiftedModel(Minecraft.getInstance().getItemRenderer().getModel(out, level, entity, seed));
                        } finally {
                            RENDERING_SHIFT.set(false);
                        }
                    }
                }
                return base.resolve(model, stack, level, entity, seed);
            }
        };
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    public static BlockEntityWithoutLevelRenderer renderer() {
        if (renderer == null) {
            Minecraft mc = Minecraft.getInstance();
            renderer = new ShiftRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
        }
        return renderer;
    }

    private static ItemStack shiftOutput(ItemStack stack) {
        PatternData data = stack.get(ModDataComponents.PATTERN.get());
        if (data == null) {
            return ItemStack.EMPTY;
        }
        ItemStack out = data.primaryOutput();
        return out.isEmpty() || out.getItem() instanceof CopperPunchCardItem ? ItemStack.EMPTY : out;
    }

    /**
     * Custom-renderer proxy so ItemRenderer delegates to ShiftRenderer with the actual output ItemStack instead of rendering
     * outModel with the CopperPunchCardItem stack (which broke BEWLR blocks, ItemColors tints, and applied card foil).
     */
    static final class ShiftedModel implements BakedModel {
        private final BakedModel outModel;

        ShiftedModel(BakedModel outModel) {
            this.outModel = outModel;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return List.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return outModel.useAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return outModel.isGui3d();
        }

        @Override
        public boolean usesBlockLight() {
            return outModel.usesBlockLight();
        }

        @Override
        public boolean isCustomRenderer() {
            return true;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return outModel.getParticleIcon();
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext transformType, PoseStack poseStack, boolean applyLeftHandTransform) {
            // No-op: ShiftRenderer delegates to ItemRenderer.render(out, ...), which applies outModel's transform once.
            return this;
        }
    }

    private static final class ShiftRenderer extends BlockEntityWithoutLevelRenderer {
        ShiftRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
            super(dispatcher, models);
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                                 MultiBufferSource bufferSource, int combinedLight, int combinedOverlay) {
            if (RENDERING_SHIFT.get()) {
                return;
            }
            ItemStack out = shiftOutput(stack);
            if (out.isEmpty()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            ItemRenderer ir = mc.getItemRenderer();
            boolean leftHand = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                    || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            RENDERING_SHIFT.set(true);
            poseStack.pushPose();
            try {
                // Undo ItemRenderer.render's (-0.5, -0.5, -0.5) before delegating to the real output's render path.
                poseStack.translate(0.5F, 0.5F, 0.5F);
                BakedModel outModel = ir.getModel(out, mc.level, mc.player, 0);
                if (FluidGhostItem.is(out) && renderFluidGhost(out, outModel, displayContext, leftHand, poseStack, bufferSource, combinedLight, combinedOverlay)) {
                    return;
                }
                ir.render(out, displayContext, leftHand, poseStack, bufferSource, combinedLight, combinedOverlay, outModel);
            } finally {
                poseStack.popPose();
                RENDERING_SHIFT.set(false);
            }
        }

        private static boolean renderFluidGhost(ItemStack out, BakedModel outModel, ItemDisplayContext displayContext,
                                                boolean leftHand, PoseStack poseStack, MultiBufferSource bufferSource,
                                                int combinedLight, int combinedOverlay) {
            FluidStack fluid = FluidGhostItem.fluid(out);
            if (fluid.isEmpty()) {
                return false;
            }
            IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
            ResourceLocation still = ext.getStillTexture(fluid);
            if (still == null) {
                return false;
            }
            int tint = ext.getTintColor(fluid);
            if ((tint >>> 24) == 0) {
                tint |= 0xFF000000;
            }
            outModel.applyTransform(displayContext, poseStack, leftHand);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
            VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
            PoseStack.Pose p = poseStack.last();
            vc.addVertex(p, 0f, 0f, 0.5f).setColor(tint).setUv(s.getU0(), s.getV1()).setOverlay(combinedOverlay).setLight(combinedLight).setNormal(p, 0f, 0f, 1f);
            vc.addVertex(p, 1f, 0f, 0.5f).setColor(tint).setUv(s.getU1(), s.getV1()).setOverlay(combinedOverlay).setLight(combinedLight).setNormal(p, 0f, 0f, 1f);
            vc.addVertex(p, 1f, 1f, 0.5f).setColor(tint).setUv(s.getU1(), s.getV0()).setOverlay(combinedOverlay).setLight(combinedLight).setNormal(p, 0f, 0f, 1f);
            vc.addVertex(p, 0f, 1f, 0.5f).setColor(tint).setUv(s.getU0(), s.getV0()).setOverlay(combinedOverlay).setLight(combinedLight).setNormal(p, 0f, 0f, 1f);
            return true;
        }
    }
}
