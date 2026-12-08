package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.recipe.AnvilCrushingRecipe;
import com.golemlogix.recipe.ChronometerUpgradeRecipe;
import com.golemlogix.recipe.DiamondCardUpgradeRecipe;
import com.golemlogix.recipe.NoCopperGolemCondition;
import com.golemlogix.recipe.SaturatorRecipe;
import com.golemlogix.recipe.SourceProviderCondition;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, GolemLogixMod.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, GolemLogixMod.MOD_ID);
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITION_CODECS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, GolemLogixMod.MOD_ID);

    public static final Supplier<MapCodec<NoCopperGolemCondition>> NO_COPPER_GOLEM_CONDITION =
            CONDITION_CODECS.register("no_copper_golem", () -> NoCopperGolemCondition.CODEC);
    public static final Supplier<MapCodec<SourceProviderCondition>> SOURCE_PROVIDER_CONDITION =
            CONDITION_CODECS.register("source_provider", () -> SourceProviderCondition.CODEC);

    public static final Supplier<RecipeSerializer<ChronometerUpgradeRecipe>> CHRONOMETER_UPGRADE =
            SERIALIZERS.register("chronometer_upgrade", () -> new SimpleCraftingRecipeSerializer<>(ChronometerUpgradeRecipe::new));

    public static final Supplier<RecipeSerializer<com.golemlogix.recipe.CopperTankJoinRecipe>> COPPER_TANK_JOIN =
            SERIALIZERS.register("copper_tank_join", () -> new SimpleCraftingRecipeSerializer<>(com.golemlogix.recipe.CopperTankJoinRecipe::new));

    public static final Supplier<RecipeSerializer<DiamondCardUpgradeRecipe>> DIAMOND_CARD_UPGRADE =
            SERIALIZERS.register("diamond_card_upgrade", () -> new SimpleCraftingRecipeSerializer<>(DiamondCardUpgradeRecipe::new));

    // the rituals, from data packs (modpacks can change and add them)
    public static final Supplier<RecipeType<SaturatorRecipe>> SATURATOR_TYPE = TYPES.register("saturator", () -> type("saturator"));
    public static final Supplier<RecipeSerializer<SaturatorRecipe>> SATURATOR = SERIALIZERS.register("saturator", SaturatorRecipe.Serializer::new);
    public static final Supplier<RecipeType<AnvilCrushingRecipe>> ANVIL_CRUSHING_TYPE = TYPES.register("anvil_crushing", () -> type("anvil_crushing"));
    public static final Supplier<RecipeSerializer<AnvilCrushingRecipe>> ANVIL_CRUSHING =
            SERIALIZERS.register("anvil_crushing", AnvilCrushingRecipe.Serializer::new);

    private static <T extends Recipe<?>> RecipeType<T> type(String name) {
        String id = GolemLogixMod.MOD_ID + ":" + name;
        return new RecipeType<>() {
            @Override
            public String toString() {
                return id;
            }
        };
    }
}
