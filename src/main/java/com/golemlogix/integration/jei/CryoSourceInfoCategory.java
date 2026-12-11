package com.golemlogix.integration.jei;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.GolemGui;
import com.golemlogix.client.book.BookScreen;
import com.golemlogix.init.ModFluids;
import com.golemlogix.init.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * First JEI tab ("i" Information) for Liquid Cryo-Source, explaining that it is not network energy,
 * cannot be bucketed or found in the world, and providing a clickable button that opens the
 * "Cryo-Source Generators" chapter of the Occult Logistics Grimoire.
 */
public class CryoSourceInfoCategory implements IRecipeCategory<CryoSourceInfoCategory.Entry> {
    public enum Entry {
        INSTANCE
    }

    // Prefix "a_" guarantees JEI's default naturalOrder places this Info tab before cryo_source_supply and cryo_mixer.
    public static final RecipeType<Entry> TYPE =
            RecipeType.create(GolemLogixMod.MOD_ID, "a_cryo_source_info", Entry.class);

    private static final int W = 170, H = 125;
    private static final int SLOT_X = 3, SLOT_Y = 1;
    private static final int BTN_X = 25, BTN_Y = 1, BTN_W = 142, BTN_H = 18;
    private static final ScreenRectangle BTN_RECT = new ScreenRectangle(BTN_X, BTN_Y, BTN_W, BTN_H);

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final Component title;
    private final ItemStack bookStack;

    public CryoSourceInfoCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(W, H);
        this.slot = guiHelper.getSlotDrawable();
        this.title = Component.translatable("jei.golem_logix.category.cryo_source_info");
        this.bookStack = new ItemStack(ModItems.GUIDE_BOOK.get());
        this.icon = new IDrawable() {
            @Override
            public int getWidth() {
                return 16;
            }

            @Override
            public int getHeight() {
                return 16;
            }

            @Override
            public void draw(GuiGraphics g, int xOffset, int yOffset) {
                g.fill(xOffset + 1, yOffset + 1, xOffset + 15, yOffset + 15, GolemGui.BRASS_DARK);
                g.fill(xOffset + 2, yOffset + 2, xOffset + 14, yOffset + 14, 0xFF132634);
                g.fill(xOffset + 3, yOffset + 3, xOffset + 13, yOffset + 4, 0xFF38D9D6);
                g.fill(xOffset + 7, yOffset + 5, xOffset + 9, yOffset + 7, 0xFF7CF4F0);
                g.fill(xOffset + 7, yOffset + 8, xOffset + 9, yOffset + 12, 0xFF7CF4F0);
                g.fill(xOffset + 6, yOffset + 12, xOffset + 10, yOffset + 13, 0xFF7CF4F0);
            }
        };
    }

    public static List<Entry> recipes() {
        return List.of(Entry.INSTANCE);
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
        builder.addSlot(RecipeIngredientRole.INPUT, SLOT_X + 1, SLOT_Y + 1)
                .setFluidRenderer(1000, false, 16, 16)
                .addFluidStack(ModFluids.CRYO_SOURCE.get(), 1000L);
        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT)
                .addFluidStack(ModFluids.CRYO_SOURCE.get(), 1000L);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Entry recipe, IFocusGroup focuses) {
        List<FormattedText> text = List.of(
                Component.translatable("jei.golem_logix.cryo_info.p1"),
                Component.empty(),
                Component.translatable("jei.golem_logix.cryo_info.p2"),
                Component.empty(),
                Component.translatable("jei.golem_logix.cryo_info.p3")
        );
        builder.addScrollBoxWidget(W, H - 23, 0, 23).setContents(text);

        builder.addInputHandler(new IJeiInputHandler() {
            @Override
            public ScreenRectangle getArea() {
                return BTN_RECT;
            }

            @Override
            public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
                if (input.getKey().getType() != InputConstants.Type.MOUSE || input.getKey().getValue() != 0) {
                    return false;
                }
                if (!input.isSimulate()) {
                    Minecraft mc = Minecraft.getInstance();
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
                    mc.setScreen(BookScreen.openAt("cryo_gen_overview"));
                }
                return true;
            }
        });
    }

    @Override
    public void draw(Entry recipe, IRecipeSlotsView slotsView, GuiGraphics g, double mouseX, double mouseY) {
        slot.draw(g, SLOT_X, SLOT_Y);
        boolean hover = mouseX >= BTN_X && mouseX < BTN_X + BTN_W && mouseY >= BTN_Y && mouseY < BTN_Y + BTN_H;
        int border = hover ? 0xFF38D9D6 : GolemGui.BRASS_DARK;
        int bg = hover ? 0xFF1D3546 : 0xFF14222E;
        g.fill(BTN_X, BTN_Y, BTN_X + BTN_W, BTN_Y + BTN_H, border);
        g.fill(BTN_X + 1, BTN_Y + 1, BTN_X + BTN_W - 1, BTN_Y + BTN_H - 1, bg);

        g.pose().pushPose();
        g.pose().translate(BTN_X + 3, BTN_Y + 2, 0);
        g.pose().scale(0.875f, 0.875f, 1f);
        g.renderItem(bookStack, 0, 0);
        g.pose().popPose();

        Font font = Minecraft.getInstance().font;
        Component label = Component.translatable("jei.golem_logix.cryo_info.open_generators")
                .withStyle(st -> st.withUnderlined(true));
        int avail = BTN_W - 22;
        int lw = font.width(label);
        float scale = lw > avail ? (float) avail / lw : 1.0f;
        int tx = BTN_X + 19 + Math.max(0, Math.round((avail - lw * scale) / 2f));
        g.pose().pushPose();
        g.pose().translate(tx, BTN_Y + 5, 0);
        if (scale < 1.0f) {
            g.pose().scale(scale, scale, 1f);
        }
        g.drawString(font, label, 0, 0, hover ? 0xFF7CF4F0 : 0xFF38D9D6, false);
        g.pose().popPose();
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, Entry recipe, IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        if (mouseX >= BTN_X && mouseX < BTN_X + BTN_W && mouseY >= BTN_Y && mouseY < BTN_Y + BTN_H) {
            tooltip.add(Component.translatable("jei.golem_logix.cryo_info.btn_tip1").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("jei.golem_logix.cryo_info.btn_tip2").withStyle(ChatFormatting.AQUA));
        }
    }
}
