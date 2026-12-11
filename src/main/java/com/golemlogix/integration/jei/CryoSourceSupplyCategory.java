package com.golemlogix.integration.jei;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModFluids;
import com.golemlogix.system.SourceHelper;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Single-page JEI category showing all three network blocks that synthesize and supply
 * Liquid Cryo-Source on the fly from network Source into autocrafting and external machines.
 */
public class CryoSourceSupplyCategory implements IRecipeCategory<CryoSourceSupplyCategory.Entry> {
    public enum Entry {
        INSTANCE
    }

    public static final RecipeType<Entry> TYPE =
            RecipeType.create(GolemLogixMod.MOD_ID, "cryo_source_supply", Entry.class);

    private static final int W = 170, H = 90;
    private static final int TOP_Y = 4;
    private static final int SRC_X = 6;
    private static final int M1_X = 37, M2_X = 57, M3_X = 77;
    private static final int ARROW_X = 108, OUT_X = 144;
    private static final int BROWN = 0xFF6A4A2A;
    private static final int TEAL = 0xFF2A6E8A;
    private static final int SUB = 0xFF4F5D73;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;
    private final Component title;

    public CryoSourceSupplyCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(W, H);
        this.icon = guiHelper.createDrawableItemLike(ModBlocks.INJECTOR_EXPORT_BUS.get());
        this.slot = guiHelper.getSlotDrawable();
        this.arrow = guiHelper.getRecipeArrow();
        this.title = Component.translatable("jei.golem_logix.category.cryo_source_supply");
    }

    public static List<Entry> recipes() {
        return List.of(Entry.INSTANCE);
    }

    private static long batchSourceCost() {
        int perMb = GolemConfig.SPEC.isLoaded() ? GolemConfig.CRYO_SOURCE_COST.get() : 1;
        return 1000L * perMb;
    }

    private static List<ItemStack> sourceJars() {
        List<ItemStack> jars = new ArrayList<>(3);
        if (SourceHelper.cryoSourceJarEnabled()) {
            jars.add(new ItemStack(ModBlocks.CRYO_SOURCE_JAR.get()));
        }
        ResourceLocation arsJar = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source_jar");
        if (SourceHelper.arsNouveauLoaded() && BuiltInRegistries.ITEM.containsKey(arsJar)) {
            jars.add(new ItemStack(BuiltInRegistries.ITEM.get(arsJar)));
        }
        jars.add(new ItemStack(ModBlocks.CREATIVE_SOURCE_JAR.get()));
        return jars;
    }

    @Override
    public RecipeType<Entry> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public int getWidth() {
        return W;
    }

    @Override
    public int getHeight() {
        return H;
    }

    @SuppressWarnings("removal")
    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Entry recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, SRC_X + 1, TOP_Y + 1)
                .addItemStacks(sourceJars())
                .addRichTooltipCallback((view, tip) -> tip.add(
                        Component.translatable("jei.golem_logix.cryo_supply.jar_tip", batchSourceCost())
                                .withStyle(ChatFormatting.AQUA)));

        builder.addSlot(RecipeIngredientRole.CATALYST, M1_X + 1, TOP_Y + 1)
                .addItemStack(new ItemStack(ModBlocks.INJECTOR_EXPORT_BUS.get()))
                .addRichTooltipCallback((view, tip) -> tip.add(
                        Component.translatable("jei.golem_logix.cryo_supply.bus_tip").withStyle(ChatFormatting.GOLD)));

        builder.addSlot(RecipeIngredientRole.CATALYST, M2_X + 1, TOP_Y + 1)
                .addItemStack(new ItemStack(ModBlocks.PATTERN_PROVIDER.get()))
                .addRichTooltipCallback((view, tip) -> tip.add(
                        Component.translatable("jei.golem_logix.cryo_supply.gateway_tip").withStyle(ChatFormatting.GOLD)));

        builder.addSlot(RecipeIngredientRole.CATALYST, M3_X + 1, TOP_Y + 1)
                .addItemStack(new ItemStack(ModBlocks.GOLEM_INTERFACE.get()))
                .addRichTooltipCallback((view, tip) -> tip.add(
                        Component.translatable("jei.golem_logix.cryo_supply.interface_tip").withStyle(ChatFormatting.GOLD)));

        builder.addSlot(RecipeIngredientRole.OUTPUT, OUT_X + 1, TOP_Y + 1)
                .setFluidRenderer(1000, false, 16, 16)
                .addFluidStack(ModFluids.CRYO_SOURCE.get(), 1000L);
    }

    @Override
    public void draw(Entry recipe, IRecipeSlotsView slotsView, GuiGraphics g, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        slot.draw(g, SRC_X, TOP_Y);
        g.drawString(font, "+", SRC_X + 22, TOP_Y + 5, BROWN, false);
        slot.draw(g, M1_X, TOP_Y);
        slot.draw(g, M2_X, TOP_Y);
        slot.draw(g, M3_X, TOP_Y);
        arrow.draw(g, ARROW_X, TOP_Y + 1);
        slot.draw(g, OUT_X, TOP_Y);

        g.fill(4, 25, W - 4, 26, 0x336A4A2A);
        drawFitted(g, font, Component.translatable("jei.golem_logix.cryo_supply.line_bus"), 5, 29, BROWN);
        drawFitted(g, font, Component.translatable("jei.golem_logix.cryo_supply.line_gateway"), 5, 40, BROWN);
        drawFitted(g, font, Component.translatable("jei.golem_logix.cryo_supply.line_interface"), 5, 51, BROWN);

        g.fill(4, 63, W - 4, 64, 0x336A4A2A);
        drawFittedCentered(g, font, Component.translatable("jei.golem_logix.cryo_supply.cost", batchSourceCost()), 67, TEAL);
        drawFittedCentered(g, font, Component.translatable("jei.golem_logix.cryo_supply.filter_tip"), 78, SUB);
    }

    private static void drawFitted(GuiGraphics g, Font font, Component line, int x, int y, int color) {
        int avail = W - x - 4;
        int lw = font.width(line);
        if (lw <= avail) {
            g.drawString(font, line, x, y, color, false);
            return;
        }
        float scale = (float) avail / lw;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, line, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void drawFittedCentered(GuiGraphics g, Font font, Component line, int y, int color) {
        int avail = W - 8;
        int lw = font.width(line);
        if (lw <= avail) {
            g.drawString(font, line, (W - lw) / 2, y, color, false);
            return;
        }
        float scale = (float) avail / lw;
        g.pose().pushPose();
        g.pose().translate(4, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, line, 0, 0, color, false);
        g.pose().popPose();
    }
}
