package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PatternEncoderBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.PatternEncoderMenu;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.RecipeConflicts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;

import java.util.List;
import java.util.Optional;

import static com.golemlogix.gametest.GolemGameTests.CORE;
import static com.golemlogix.gametest.GolemGameTests.CPU;
import static com.golemlogix.gametest.GolemGameTests.PROV;
import static com.golemlogix.gametest.GolemGameTests.TERM;
import static com.golemlogix.gametest.GolemGameTests.baseNetwork;
import static com.golemlogix.gametest.GolemGameTests.net;

/**
 * End-to-end GameTests for Blueprint Arbiter (Polymorph-style native recipe conflict resolution) across:
 * - Crafting Terminal & Wireless Chronometer crafting grid (option enumeration, LMB selection, cycling, auto-refill persistence, JEI "+")
 * - Copper Card Perforator across Crafting, Smithing, and Furnace/Cooking (Processing) modes + batching + card re-edit
 * - Cryo-Calculator CPU autocrafting + Fuzzy #tag substitution on non-default conflicting recipes
 */
public final class BlueprintArbiterGameTests {
    private BlueprintArbiterGameTests() {
    }

    private static List<RecipeHolder<?>> buildTestConflicts(GameTestHelper h) {
        HolderGetter<Item> items = h.getLevel().registryAccess().lookupOrThrow(Registries.ITEM);
        Recipe.CommonInfo common = new Recipe.CommonInfo(false);
        CraftingRecipe.CraftingBookInfo craftBook = new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, "");
        AbstractCookingRecipe.CookingBookInfo cookBook = new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, "");

        // 1. Three conflicting shapeless crafting recipes: Amethyst Shard + Prismarine Shard -> 1 Emerald | 2 Lapis | 3 Quartz
        List<Ingredient> pairIngs = List.of(Ingredient.of(Items.AMETHYST_SHARD), Ingredient.of(Items.PRISMARINE_SHARD));
        RecipeHolder<CraftingRecipe> craftA = holder("arbiter_craft_a", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.EMERALD, 1), pairIngs));
        RecipeHolder<CraftingRecipe> craftB = holder("arbiter_craft_b", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.LAPIS_LAZULI, 2), pairIngs));
        RecipeHolder<CraftingRecipe> craftC = holder("arbiter_craft_c", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.QUARTZ, 3), pairIngs));

        // 2. Two conflicting #minecraft:planks + Prismarine Crystals crafting recipes (for Fuzzy substitute CPU test)
        Ingredient planksTag = Ingredient.of(items.getOrThrow(ItemTags.PLANKS));
        List<Ingredient> plankConflictIngs = List.of(planksTag, Ingredient.of(Items.PRISMARINE_CRYSTALS));
        RecipeHolder<CraftingRecipe> plankCraftA = holder("arbiter_plank_a", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.BARREL, 1), plankConflictIngs));
        RecipeHolder<CraftingRecipe> plankCraftB = holder("arbiter_plank_b", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.COMPOSTER, 1), plankConflictIngs));

        // 3. Two conflicting Smithing recipes: [Netherite Upgrade Template, Golden Sword, Amethyst Shard] -> Diamond Sword | Iron Sword
        Optional<Ingredient> tpl = Optional.of(Ingredient.of(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        Ingredient base = Ingredient.of(Items.GOLDEN_SWORD);
        Optional<Ingredient> add = Optional.of(Ingredient.of(Items.AMETHYST_SHARD));
        RecipeHolder<SmithingTransformRecipe> smithA = holder("arbiter_smith_a", new SmithingTransformRecipe(
                common, tpl, base, add, new ItemStackTemplate(Items.DIAMOND_SWORD, 1)));
        RecipeHolder<SmithingTransformRecipe> smithB = holder("arbiter_smith_b", new SmithingTransformRecipe(
                common, tpl, base, add, new ItemStackTemplate(Items.IRON_SWORD, 1)));

        // 4. Three conflicting Cooking recipes (Smelting + Smelting + Blasting) for Prismarine Crystals
        Ingredient cookIn = Ingredient.of(Items.PRISMARINE_CRYSTALS);
        RecipeHolder<SmeltingRecipe> cookA = holder("arbiter_cook_a", new SmeltingRecipe(
                common, cookBook, cookIn, new ItemStackTemplate(Items.GLOWSTONE_DUST, 1), 0.1f, 200));
        RecipeHolder<SmeltingRecipe> cookB = holder("arbiter_cook_b", new SmeltingRecipe(
                common, cookBook, cookIn, new ItemStackTemplate(Items.REDSTONE, 2), 0.1f, 200));
        RecipeHolder<BlastingRecipe> cookC = holder("arbiter_cook_c", new BlastingRecipe(
                common, cookBook, cookIn, new ItemStackTemplate(Items.GUNPOWDER, 1), 0.1f, 100));

        return List.of(craftA, craftB, craftC, plankCraftA, plankCraftB, smithA, smithB, cookA, cookB, cookC);
    }

    private static <T extends Recipe<?>> RecipeHolder<T> holder(String name, T recipe) {
        return new RecipeHolder<>(ResourceKey.create(Registries.RECIPE,
                Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, name)), recipe);
    }

    /** Crafting Terminal Blueprint Arbiter: conflict list, direct select, cycle prev/next, refill persistence, and JEI "+" output pick. */
    public static void terminalCraftingConflictsRefillAndJei(GameTestHelper h) {
        List<RecipeHolder<?>> token = RecipeConflicts.addTestExtraRecipes(buildTestConflicts(h));
        BlockPos bay = baseNetwork(h);
        h.setBlock(TERM, ModBlocks.CRAFTING_TERMINAL.get());

        h.runAfterDelay(10, () -> {
            try {
                GolemNetwork n = net(h, bay);
                n.insertItem(new ItemStack(Items.AMETHYST_SHARD, 16), false);
                n.insertItem(new ItemStack(Items.PRISMARINE_SHARD, 16), false);

                ServerPlayer player = GolemGameTests.testPlayer(h);
                BlockPos absCore = h.absolutePos(CORE);
                BlockPos absTerm = h.absolutePos(TERM);
                player.snapTo(absTerm.getX() + 0.5, absTerm.getY() + 1.0, absTerm.getZ() + 0.5, 0f, 0f);
                TerminalMenu menu = new TerminalMenu(77, player.getInventory(), h.getLevel(), absCore, absTerm,
                        ModBlocks.CRAFTING_TERMINAL.get(), true, false, 0);
                player.containerMenu = menu;

                // Lay out Amethyst + Prismarine in slots 1 and 2 of TerminalMenu (craft grid slots 0 and 1)
                menu.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 1));
                menu.getSlot(2).set(new ItemStack(Items.PRISMARINE_SHARD, 1));
                menu.slotsChanged(menu.getSlot(1).container);

                List<ItemStack> opts = menu.craftConflictOptions();
                h.assertTrue(opts.size() == 3, "Blueprint Arbiter must list 3 conflicting crafting outputs, got " + opts.size());
                h.assertTrue(menu.getSlot(0).getItem().is(Items.EMERALD),
                        "default conflict winner must be 1x Emerald, got " + menu.getSlot(0).getItem());

                // Select option 1 (2x Lapis Lazuli) via direct popup click
                h.assertTrue(menu.clickMenuButton(player, TerminalMenu.BUTTON_SELECT_CRAFT_CONFLICT_BASE + 1),
                        "clicking conflict option 1 must succeed");
                ItemStack sel1 = menu.getSlot(0).getItem();
                h.assertTrue(sel1.is(Items.LAPIS_LAZULI) && sel1.getCount() == 2,
                        "selected output must switch to 2x Lapis Lazuli, got " + sel1);

                // Cycle next -> 3x Quartz, then cycle prev -> back to 2x Lapis Lazuli (Shift + wheel behavior)
                menu.clickMenuButton(player, TerminalMenu.BUTTON_CYCLE_CRAFT_CONFLICT_NEXT);
                h.assertTrue(menu.getSlot(0).getItem().is(Items.QUARTZ) && menu.getSlot(0).getItem().getCount() == 3,
                        "cycling next must pick 3x Quartz, got " + menu.getSlot(0).getItem());
                menu.clickMenuButton(player, TerminalMenu.BUTTON_CYCLE_CRAFT_CONFLICT_PREV);
                h.assertTrue(menu.getSlot(0).getItem().is(Items.LAPIS_LAZULI) && menu.getSlot(0).getItem().getCount() == 2,
                        "cycling prev must return to 2x Lapis Lazuli, got " + menu.getSlot(0).getItem());

                // Take result via PICKUP -> network auto-refills grid AND keeps 2x Lapis Lazuli selected!
                menu.clicked(0, 0, ContainerInput.PICKUP, player);
                h.assertTrue(menu.getCarried().is(Items.LAPIS_LAZULI) && menu.getCarried().getCount() == 2,
                        "player picked up 2x Lapis Lazuli");
                menu.setCarried(ItemStack.EMPTY);
                h.assertTrue(menu.getSlot(0).getItem().is(Items.LAPIS_LAZULI) && menu.getSlot(0).getItem().getCount() == 2,
                        "after auto-refill from network, Blueprint Arbiter must stay pinned on 2x Lapis Lazuli, got "
                                + menu.getSlot(0).getItem());

                // JEI "+" transfer targeting 3x Quartz must fill grid AND automatically resolve conflict to 3x Quartz!
                List<List<ItemStack>> jeiInputs = List.of(
                        List.of(new ItemStack(Items.AMETHYST_SHARD)),
                        List.of(new ItemStack(Items.PRISMARINE_SHARD)),
                        List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
                menu.fillGrid(player, jeiInputs, false, new ItemStack(Items.QUARTZ, 3));
                h.assertTrue(menu.getSlot(0).getItem().is(Items.QUARTZ) && menu.getSlot(0).getItem().getCount() == 3,
                        "JEI '+' transfer with preferred output must auto-select 3x Quartz, got " + menu.getSlot(0).getItem());

                menu.removed(player);
            } finally {
                RecipeConflicts.removeTestExtraRecipes(token);
            }
            h.succeed();
        });
    }

    /** Perforator + CPU Autocrafting across Crafting (with Fuzzy #planks), Smithing, and Furnace/Cooking (Processing + x2 batch). */
    public static void encoderAndCpuConflictsAllModes(GameTestHelper h) {
        List<RecipeHolder<?>> token = RecipeConflicts.addTestExtraRecipes(buildTestConflicts(h));
        BlockPos bay = baseNetwork(h);
        h.setBlock(CPU, ModBlocks.CRYO_CALCULATOR.get());
        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        BlockPos encPos = new BlockPos(1, 1, 1);
        h.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get());

        h.runAfterDelay(10, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(h);
            PatternEncoderBlockEntity encBe = h.getBlockEntity(encPos, PatternEncoderBlockEntity.class);
            PatternEncoderMenu enc = new PatternEncoderMenu(88, player.getInventory(), encBe.getItems(),
                    encBe.data(), ContainerLevelAccess.NULL);
            player.containerMenu = enc;
            encBe.getItems().setItem(PatternEncoderMenu.CARD_IN, new ItemStack(ModItems.COPPER_PUNCH_CARD.get(), 8));

            // --- A. Furnace / Cooking conflict in Mode.PROCESSING + x2 batch preservation ---
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_MODE_PROCESSING);
            enc.getContainer().setItem(0, new ItemStack(Items.PRISMARINE_CRYSTALS, 1));
            h.assertTrue(enc.getContainer().getItem(PatternEncoderMenu.OUT_START).isEmpty(),
                    "manual Processing input must not force-overwrite OUT_START before player picks a cooking option");
            List<ItemStack> cookOpts = enc.conflictOptions();
            h.assertTrue(cookOpts.size() == 3, "Processing single-input cooking conflict must offer 3 options, got " + cookOpts.size());
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_SELECT_CONFLICT_BASE + 1);
            h.assertTrue(enc.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.REDSTONE)
                            && enc.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 2,
                    "selecting cooking option 1 must fill 2x Redstone");
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
            h.assertTrue(enc.getContainer().getItem(0).getCount() == 2
                            && enc.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 4,
                    "x2 batching doubled input to 2 and Redstone output to 4");
            // Switching conflict while batched at x2 must scale Gunpowder (1 -> 2)!
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_SELECT_CONFLICT_BASE + 2);
            h.assertTrue(enc.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.GUNPOWDER)
                            && enc.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 2,
                    "switching cooking conflict at x2 batch must yield 2x Gunpowder, got "
                            + enc.getContainer().getItem(PatternEncoderMenu.OUT_START));

            // --- B. Crafting conflict + Fuzzy #planks + card re-edit + CPU autocrafting with Birch Planks ---
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_CLEAR);
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_MODE_CRAFTING);
            if (!enc.isFuzzy()) {
                enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_FUZZY);
            }
            enc.getContainer().setItem(0, new ItemStack(Items.OAK_PLANKS, 1));
            enc.getContainer().setItem(1, new ItemStack(Items.PRISMARINE_CRYSTALS, 1));
            List<ItemStack> plankOpts = enc.conflictOptions();
            h.assertTrue(plankOpts.size() == 2, "Crafting #planks conflict must offer 2 options (Barrel, Composter), got " + plankOpts.size());
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_SELECT_CONFLICT_BASE + 1);
            h.assertTrue(enc.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.COMPOSTER),
                    "Perforator OUT_START must switch to Composter");
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_ENCODE);
            ItemStack composterCard = enc.getContainer().removeItemNoUpdate(PatternEncoderMenu.CARD_OUT);
            PatternData composterPat = composterCard.get(ModDataComponents.PATTERN.get());
            h.assertTrue(composterPat != null && composterPat.primaryOutput().is(Items.COMPOSTER),
                    "encoded crafting card must store Composter as primaryOutput");

            // Re-loading the encoded card for editing must NOT overwrite Composter back to Barrel!
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_CLEAR);
            enc.getContainer().setItem(PatternEncoderMenu.CARD_OUT, composterCard.copy());
            enc.getSlot(PatternEncoderMenu.CARD_OUT).setByPlayer(composterCard.copy(), ItemStack.EMPTY);
            h.assertTrue(enc.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.COMPOSTER),
                    "loading encoded conflict card back into Perforator must preserve Composter output");
            enc.getContainer().removeItemNoUpdate(PatternEncoderMenu.CARD_OUT);

            // --- C. Smithing conflict + JEI "+" fillFromRecipe + CPU autocrafting ---
            enc.fillFromRecipe(PatternData.Mode.SMITHING,
                    List.of(
                            List.of(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)),
                            List.of(new ItemStack(Items.GOLDEN_SWORD)),
                            List.of(new ItemStack(Items.AMETHYST_SHARD))),
                    List.of(new ItemStack(Items.IRON_SWORD)));
            h.assertTrue(enc.conflictOptions().size() == 2, "Smithing conflict must offer 2 options");
            h.assertTrue(enc.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.IRON_SWORD),
                    "JEI '+' Smithing transfer must auto-select Iron Sword");
            enc.clickMenuButton(player, PatternEncoderMenu.BUTTON_ENCODE);
            ItemStack smithCard = enc.getContainer().removeItemNoUpdate(PatternEncoderMenu.CARD_OUT);
            PatternData smithPat = smithCard.get(ModDataComponents.PATTERN.get());
            h.assertTrue(smithPat != null && smithPat.primaryOutput().is(Items.IRON_SWORD),
                    "encoded smithing card must store Iron Sword as primaryOutput");

            // Install both cards into PatternProvider and stock Birch Planks (Fuzzy substitute for Oak Planks!) + Smithing inputs
            PatternProviderBlockEntity gateway = h.getBlockEntity(PROV, PatternProviderBlockEntity.class);
            gateway.getContainer().setItem(0, composterCard);
            gateway.getContainer().setItem(1, smithCard);

            GolemNetwork n = GolemNetwork.refresh(h.getLevel(), h.absolutePos(bay));
            n.insertItem(new ItemStack(Items.BIRCH_PLANKS, 4), false);
            n.insertItem(new ItemStack(Items.PRISMARINE_CRYSTALS, 4), false);
            n.insertItem(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1), false);
            n.insertItem(new ItemStack(Items.GOLDEN_SWORD, 1), false);
            n.insertItem(new ItemStack(Items.AMETHYST_SHARD, 1), false);

            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.COMPOSTER)), 2).type() == GolemNetwork.StartType.STARTED,
                    "CPU must start Fuzzy Composter job using Birch Planks substitute");
        });

        h.runAfterDelay(30, () -> {
            GolemNetwork n = net(h, bay);
            h.assertTrue(n.itemCountOf(ItemKey.of(new ItemStack(Items.COMPOSTER))) == 2L
                            && n.itemCountOf(ItemKey.of(new ItemStack(Items.BARREL))) == 0L,
                    "CPU must craft 2x Composter (not Barrel!), got composter="
                            + n.itemCountOf(ItemKey.of(new ItemStack(Items.COMPOSTER))));
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.IRON_SWORD)), 1).type() == GolemNetwork.StartType.STARTED,
                    "CPU must start conflicting Smithing Iron Sword job");
        });

        h.runAfterDelay(50, () -> {
            try {
                GolemNetwork n = net(h, bay);
                h.assertTrue(n.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_SWORD))) == 1L
                                && n.itemCountOf(ItemKey.of(new ItemStack(Items.DIAMOND_SWORD))) == 0L,
                        "CPU must smith 1x Iron Sword (not Diamond Sword!), got iron_sword="
                                + n.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_SWORD))));
            } finally {
                RecipeConflicts.removeTestExtraRecipes(token);
            }
            h.succeed();
        });
    }
}
