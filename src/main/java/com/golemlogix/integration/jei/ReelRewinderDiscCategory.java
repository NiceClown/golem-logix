package com.golemlogix.integration.jei;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.system.ReelRewinderMath;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Copper Reel Rewinder vinyl engraving: overwrites any music disc into the Clockwork master disc for Source. */
public class ReelRewinderDiscCategory implements IRecipeCategory<ReelRewinderDiscCategory.Recipe> {
    public record Recipe(List<ItemStack> inputs, ItemStack output, int sourceCost) {
    }

    public static final RecipeType<Recipe> TYPE =
            RecipeType.create(GolemLogixMod.MOD_ID, "reel_rewinder_disc", Recipe.class);

    private static final int W = 150, H = 42;
    private static final int IN_X = 20, OUT_X = 112, SLOT_Y = 4;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;
    private final Component title;

    public ReelRewinderDiscCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(W, H);
        this.icon = guiHelper.createDrawableItemLike(ModBlocks.COPPER_REEL_REWINDER.get());
        this.slot = guiHelper.getSlotDrawable();
        this.arrow = guiHelper.getRecipeArrow();
        this.title = Component.translatable("jei.golem_logix.category.reel_rewinder_disc");
    }

    public static List<Recipe> recipes() {
        List<ItemStack> discs = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack candidate = new ItemStack(item);
            if (ReelRewinderBlockEntity.isRecordableDisc(candidate)) {
                discs.add(candidate);
            }
        }
        if (discs.isEmpty()) {
            discs.add(new ItemStack(Items.MUSIC_DISC_13));
            discs.add(new ItemStack(Items.MUSIC_DISC_CAT));
        }
        return List.of(new Recipe(
                List.copyOf(discs),
                new ItemStack(ModItems.MUSIC_DISC_CLOCKWORK.get()),
                ReelRewinderMath.DISC_RECORD_SOURCE));
    }

    @Override
    public RecipeType<Recipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, IN_X + 1, SLOT_Y + 1).addItemStacks(recipe.inputs());
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUT_X + 1, SLOT_Y + 1).addItemStack(recipe.output());
    }

    @Override
    public void draw(Recipe recipe, IRecipeSlotsView slotsView, GuiGraphics g, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        slot.draw(g, IN_X, SLOT_Y);
        slot.draw(g, OUT_X, SLOT_Y);
        arrow.draw(g, (IN_X + 18 + OUT_X) / 2 - 12, SLOT_Y + 1);
        Component line = Component.translatable("jei.golem_logix.rewinder.source_cost", recipe.sourceCost());
        g.drawString(font, line, (W - font.width(line)) / 2, SLOT_Y + 25, 0xFF2A6E8A, false);
    }
}
