package com.golemlogix.integration.jei;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.OuijaBoardBlockEntity;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlocks;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;

/**
 * JEI category for the Spirit-Fire Ouija Crucible: Igniter indicator + Demon's Dream Fruit catalyst + Input +
 * 200 Source -> Output, covering Golem Logix Cryo-Shackle transmutations and live Occultism Spirit Fire recipes.
 */
public class OuijaRecipeCategory implements IRecipeCategory<OuijaRecipeCategory.Recipe> {
    public record Recipe(List<ItemStack> inputs, ItemStack output, int sourceCost, int ticks) {
    }

    public static final RecipeType<Recipe> TYPE =
            RecipeType.create(GolemLogixMod.MOD_ID, "ouija_board", Recipe.class);

    private static final int W = 152, H = 44;
    private static final int IGNITER_X = 6, CATALYST_X = 28, IN_X = 56, OUT_X = 126, SLOT_Y = 6;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;
    private final Component title;

    public OuijaRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(W, H);
        this.icon = guiHelper.createDrawableItemLike(ModBlocks.OUIJA_BOARD.get());
        this.slot = guiHelper.getSlotDrawable();
        this.arrow = guiHelper.getRecipeArrow();
        this.title = Component.translatable("jei.golem_logix.category.ouija_board");
    }

    public static int configuredSourceCost() {
        if (!SourceHelper.sourceRequired()) {
            return 0;
        }
        return GolemConfig.SPEC.isLoaded() ? GolemConfig.OUIJA_SOURCE_PER_CRAFT.get() : 200;
    }

    public static int configuredBaseTicks() {
        return GolemConfig.SPEC.isLoaded() ? GolemConfig.OUIJA_BASE_TICKS.get() : 100;
    }

    private static ItemStack daturaStack() {
        Item item = BuiltInRegistries.ITEM.getOptional(OuijaBoardBlockEntity.DATURA_ID).orElse(Items.AIR);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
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
        int chargesPerCatalyst = GolemConfig.SPEC.isLoaded() ? GolemConfig.OUIJA_RECIPES_PER_CATALYST.get() : 16;
        builder.addSlot(RecipeIngredientRole.RENDER_ONLY, IGNITER_X + 1, SLOT_Y + 1)
                .addItemStack(new ItemStack(Items.FLINT_AND_STEEL))
                .addRichTooltipCallback((view, tip) -> tip.add(
                        Component.translatable("jei.golem_logix.ouija_board.igniter_tip")
                                .withStyle(ChatFormatting.AQUA)));

        ItemStack datura = daturaStack();
        if (!datura.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, CATALYST_X + 1, SLOT_Y + 1)
                    .addItemStack(datura)
                    .addRichTooltipCallback((view, tip) -> tip.add(
                            Component.translatable("jei.golem_logix.ouija_board.catalyst_tip", chargesPerCatalyst)
                                    .withStyle(ChatFormatting.LIGHT_PURPLE)));
        }

        builder.addSlot(RecipeIngredientRole.INPUT, IN_X + 1, SLOT_Y + 1)
                .addItemStacks(recipe.inputs());
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUT_X + 1, SLOT_Y + 1)
                .addItemStack(recipe.output());
    }

    @Override
    public void draw(Recipe recipe, IRecipeSlotsView slotsView, GuiGraphics g, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        slot.draw(g, IGNITER_X, SLOT_Y);
        slot.draw(g, CATALYST_X, SLOT_Y);
        g.drawString(font, "+", CATALYST_X + 20, SLOT_Y + 5, 0xFF6A4A2A, false);
        slot.draw(g, IN_X, SLOT_Y);
        arrow.draw(g, (IN_X + 18 + OUT_X) / 2 - 12, SLOT_Y + 1);
        slot.draw(g, OUT_X, SLOT_Y);

        String sec = recipe.ticks() % 20 == 0
                ? String.valueOf(recipe.ticks() / 20)
                : String.format(Locale.ROOT, "%.1f", recipe.ticks() / 20f);
        Component costLine = Component.translatable("jei.golem_logix.ouija_board.cost", recipe.sourceCost(), sec);
        g.drawString(font, costLine, (W - font.width(costLine)) / 2, SLOT_Y + 24, 0xFF2A6E8A, false);
    }
}
