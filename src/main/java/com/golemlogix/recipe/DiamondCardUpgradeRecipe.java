package com.golemlogix.recipe;

import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.init.ModRecipes;
import com.golemlogix.items.CopperPunchCardItem;
import com.golemlogix.items.DiamondPunchCardItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Upgrades an already-encoded Copper Punch Card into a Diamond-Dusted Punch Card with one Diamond
 * while preserving its encoded {@link PatternData} (and MAX_STACK_SIZE = 1).
 * Blank Copper Punch Cards are handled by the shapeless {@code diamond_punch_card} recipe.
 */
public class DiamondCardUpgradeRecipe extends CustomRecipe {
    public static final DiamondCardUpgradeRecipe INSTANCE = new DiamondCardUpgradeRecipe();
    public static final RecipeSerializer<DiamondCardUpgradeRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Nullable
    private static PatternData parse(CraftingInput input) {
        ItemStack card = ItemStack.EMPTY;
        boolean diamond = false;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (s.getItem() instanceof CopperPunchCardItem && !(s.getItem() instanceof DiamondPunchCardItem)) {
                if (!card.isEmpty() || !CopperPunchCardItem.hasPattern(s)) {
                    return null;
                }
                card = s;
            } else if (s.is(Items.DIAMOND) && !diamond) {
                diamond = true;
            } else {
                return null;
            }
        }
        if (card.isEmpty() || !diamond) {
            return null;
        }
        return card.get(ModDataComponents.PATTERN.get());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return parse(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        PatternData pattern = parse(input);
        if (pattern == null) {
            return ItemStack.EMPTY;
        }
        return CopperPunchCardItem.written(ModItems.DIAMOND_PUNCH_CARD.get(), pattern);
    }

    @Override
    public RecipeSerializer<DiamondCardUpgradeRecipe> getSerializer() {
        return ModRecipes.DIAMOND_CARD_UPGRADE.get();
    }
}
