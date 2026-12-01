package com.golemlogix.integration.occultism;

import com.klikli_dev.occultism.api.common.blockentity.IStorageController;
import com.klikli_dev.occultism.api.common.blockentity.IStorageControllerProxy;
import com.klikli_dev.occultism.api.common.data.GlobalBlockPos;
import com.klikli_dev.occultism.crafting.recipe.OccultismRecipeManager;
import com.klikli_dev.occultism.crafting.recipe.SpiritFireRecipe;
import com.klikli_dev.occultism.registry.OccultismRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Occultism API bridge. Loaded ONLY when {@link OccultismCompat#isLoaded()} is {@code true}.
 */
final class OccultismBridge {
    private OccultismBridge() {
    }

    @Nullable
    static GlobalPos canonicalStorageTarget(Level level, BlockPos pos) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof IStorageControllerProxy proxy)) {
            return null;
        }
        GlobalBlockPos link = proxy.getLinkedStorageControllerPosition();
        if (link == null) {
            return null;
        }
        ResourceKey<Level> dim = link.getDimensionKey();
        BlockPos targetPos = link.getPos();
        if (dim == null || targetPos == null) {
            return null;
        }
        if (dim.equals(level.dimension()) && targetPos.equals(pos)) {
            return null;
        }
        return GlobalPos.of(dim, targetPos.immutable());
    }

    static boolean isStorageProxy(Level level, BlockPos pos) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return false;
        }
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof IStorageControllerProxy && !(be instanceof IStorageController);
    }

    static ItemStack findSpiritFireResult(ServerLevel level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return level.recipeAccess()
                .getRecipeFor(OccultismRecipes.SPIRIT_FIRE_TYPE.get(), new SingleRecipeInput(stack), level)
                .map(holder -> templateOutput(holder.value()))
                .orElse(ItemStack.EMPTY);
    }

    static List<OccultismCompat.SpiritFireEntry> allSpiritFireRecipes(@Nullable Level level) {
        if (level == null) {
            return List.of();
        }
        Collection<RecipeHolder<SpiritFireRecipe>> holders =
                OccultismRecipeManager.get().getRecipesByType(OccultismRecipes.SPIRIT_FIRE_TYPE.get(), level);
        if (holders.isEmpty()) {
            return List.of();
        }
        List<OccultismCompat.SpiritFireEntry> out = new ArrayList<>(holders.size());
        for (RecipeHolder<SpiritFireRecipe> holder : holders) {
            SpiritFireRecipe recipe = holder.value();
            List<Ingredient> ingredients = recipe.getIngredients();
            if (ingredients.isEmpty()) {
                continue;
            }
            Ingredient input = ingredients.get(0);
            ItemStack output = templateOutput(recipe);
            if (!input.isEmpty() && !output.isEmpty()) {
                out.add(new OccultismCompat.SpiritFireEntry(input, output));
            }
        }
        return List.copyOf(out);
    }

    private static ItemStack templateOutput(SpiritFireRecipe recipe) {
        ItemStack out = recipe.assemble(null);
        return out.isEmpty() ? ItemStack.EMPTY : out;
    }
}
