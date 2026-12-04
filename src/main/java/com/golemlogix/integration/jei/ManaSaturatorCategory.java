package com.golemlogix.integration.jei;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.GolemGui;
import com.golemlogix.init.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/** Mana Saturator: a block on the anvil, an arrow, two plates; under the arrow the Source cost and the time. */
public class ManaSaturatorCategory implements IRecipeCategory<ManaSaturatorRecipe> {
    public static final RecipeType<ManaSaturatorRecipe> TYPE =
            RecipeType.create(GolemLogixMod.MOD_ID, "mana_saturator", ManaSaturatorRecipe.class);

    private static final int W = 150, H = 40;
    private static final int IN_X = 26, OUT_X = 106, SLOT_Y = 4;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;
    private final Component title;
    private final Map<ManaSaturatorRecipe, Component> costLineCache = new IdentityHashMap<>();

    public ManaSaturatorCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(W, H);
        this.icon = guiHelper.createDrawableItemLike(ModBlocks.MANA_SATURATOR.get());
        this.slot = guiHelper.getSlotDrawable();
        this.arrow = guiHelper.getRecipeArrow();
        this.title = Component.translatable("jei.golem_logix.category.mana_saturator");
    }

    @Override
    public RecipeType<ManaSaturatorRecipe> getRecipeType() {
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

    /** For older JEI versions where the size is taken only from the background. */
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
    public void setRecipe(IRecipeLayoutBuilder builder, ManaSaturatorRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, IN_X + 1, SLOT_Y + 1).addItemStacks(recipe.inputs());
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUT_X + 1, SLOT_Y + 1).addItemStack(recipe.output());
    }

    @Override
    public void draw(ManaSaturatorRecipe recipe, IRecipeSlotsView slotsView, GuiGraphics g, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        slot.draw(g, IN_X, SLOT_Y);
        slot.draw(g, OUT_X, SLOT_Y);
        arrow.draw(g, (IN_X + OUT_X + 18) / 2 - 12, SLOT_Y + 1);
        Component cost = costLineCache.computeIfAbsent(recipe, ManaSaturatorCategory::formatCostLine);
        GolemGui.drawFittedCentered(g, font, cost, W / 2, SLOT_Y + 24, W - 4, 0xFF5A3C9A, false);
    }

    private static Component formatCostLine(ManaSaturatorRecipe recipe) {
        // seconds without coolers: 5 for the mod's own rituals, half of the Imbuement Chamber's time for Source Gems
        String seconds = recipe.ticks() % 20 == 0 ? String.valueOf(recipe.ticks() / 20)
                : String.format(Locale.ROOT, "%.1f", recipe.ticks() / 20f);
        return Component.translatable("jei.golem_logix.source_cost", recipe.sourceCost(), seconds);
    }
}
