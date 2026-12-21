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
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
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

    /** Replace the recipe map between preview and pickup, including a replacement under the same recipe ID. */
    public static void openTerminalRecipeReload(GameTestHelper h) {
        baseNetwork(h);
        h.setBlock(TERM, ModBlocks.CRAFTING_TERMINAL.get());
        h.runAfterDelay(10, () -> {
            var level = h.getLevel();
            var manager = level.recipeAccess();
            RecipeMap original = manager.recipeMap();
            var common = new Recipe.CommonInfo(false);
            var book = new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, "");
            var logs = List.of(Ingredient.of(Items.OAK_LOG));
            RecipeMap old = RecipeMap.create(List.of(holder("reload_log", new ShapelessRecipe(
                    common, book, new ItemStackTemplate(Items.CHARCOAL, 1), logs))));
            RecipeMap replacement = RecipeMap.create(List.of(holder("reload_log", new ShapelessRecipe(
                    common, book, new ItemStackTemplate(Items.OAK_PLANKS, 4), logs))));
            ServerPlayer player = GolemGameTests.testPlayer(h);
            BlockPos pos = h.absolutePos(TERM);
            player.snapTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0f, 0f);
            TerminalMenu menu = new TerminalMenu(90, player.getInventory(), level, h.absolutePos(CORE), pos,
                    ModBlocks.CRAFTING_TERMINAL.get(), true, false, 0);
            player.containerMenu = menu;
            try {
                var field = RecipeManager.class.getDeclaredField("recipes");
                field.setAccessible(true);
                try {
                    field.set(manager, old);
                    menu.getSlot(1).set(new ItemStack(Items.OAK_LOG, 3));
                    menu.slotsChanged(menu.getSlot(1).container);
                    h.assertTrue(menu.getSlot(0).getItem().is(Items.CHARCOAL), "initial preview must show charcoal");

                    field.set(manager, replacement);
                    menu.clicked(0, 0, ContainerInput.PICKUP, player);
                    h.assertTrue(menu.getCarried().isEmpty() && menu.getSlot(1).getItem().getCount() == 3,
                            "a click on an obsolete preview must not dispense a result or spend input");
                    h.assertTrue(RecipeConflicts.sameChoice(menu.getSlot(0).getItem(), new ItemStack(Items.OAK_PLANKS, 4)),
                            "the replacement recipe must be shown before crafting");
                    menu.clicked(0, 0, ContainerInput.PICKUP, player);
                    h.assertTrue(RecipeConflicts.sameChoice(menu.getCarried(), new ItemStack(Items.OAK_PLANKS, 4))
                                    && menu.getSlot(1).getItem().getCount() == 2,
                            "the next click must use the new recipe exactly once");
                    menu.setCarried(ItemStack.EMPTY);

                    field.set(manager, RecipeMap.EMPTY);
                    menu.quickMoveStack(player, 0);
                    h.assertTrue(menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().getCount() == 2
                                    && player.getInventory().countItem(Items.OAK_PLANKS) == 0,
                            "shift crafting must reject a removed recipe without consuming logs");
                    field.set(manager, replacement);
                    menu.broadcastChanges();
                    h.assertTrue(menu.getSlot(0).getItem().is(Items.OAK_PLANKS), "an idle grid must show newly added recipes");
                    field.set(manager, RecipeMap.EMPTY);
                    menu.broadcastChanges();
                    h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "an idle grid must clear removed recipes");
                } finally {
                    field.set(manager, original);
                }
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            } finally {
                menu.removed(player);
                player.containerMenu = player.inventoryMenu;
            }
            h.succeed();
        });
    }

    /**
     * Audit 3.0.3 regression suite (live LRU cache active, temporary RecipeMap swap):
     * 1. Count-dependent crafting recipes never collide in cache or duplicate inputs on second terminal take.
     * 2. Dynamic server-state recipes are re-verified live before dispensing from Terminal ResultSlot.
     * 3. Conflicting container-remainder recipes compute remainders from the selected Blueprint Arbiter recipe in both directions.
     * 4. Stale Crafting, Smithing, and Stonecutting pattern cards enter INVALID_PATTERN without crafting a substitute recipe.
     */
    public static void audit303CountedDynamicRemaindersAndStalePatterns(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        h.setBlock(TERM, ModBlocks.CRAFTING_TERMINAL.get());
        h.setBlock(CPU, ModBlocks.CRYO_CALCULATOR.get());
        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity provider = h.getBlockEntity(PROV, PatternProviderBlockEntity.class);
        var level = h.getLevel();
        var mgr = level.recipeAccess();
        java.lang.reflect.Field recipesField;
        Object realMap;
        try {
            recipesField = net.minecraft.world.item.crafting.RecipeManager.class.getDeclaredField("recipes");
            recipesField.setAccessible(true);
            realMap = recipesField.get(mgr);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }

        Recipe.CommonInfo common = new Recipe.CommonInfo(false);
        CraftingRecipe.CraftingBookInfo craftBook = new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, "");
        java.util.concurrent.atomic.AtomicBoolean dynamicGate = new java.util.concurrent.atomic.AtomicBoolean(true);
        java.util.concurrent.atomic.AtomicInteger dynamicQuota = new java.util.concurrent.atomic.AtomicInteger(100);
        java.util.concurrent.atomic.AtomicInteger tierRemaining = new java.util.concurrent.atomic.AtomicInteger(2);

        RecipeHolder<CraftingRecipe> counted = holder("audit303_counted", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.EMERALD, 1), List.of(Ingredient.of(Items.AMETHYST_SHARD))) {
            @Override
            public boolean matches( net.minecraft.world.item.crafting.CraftingInput input, net.minecraft.world.level.Level lvl) {
                return super.matches(input, lvl) && input.getItem(0).getCount() >= 5;
            }
        });
        RecipeHolder<CraftingRecipe> dynamic = holder("audit303_dynamic", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.DIAMOND, 1), List.of(Ingredient.of(Items.PRISMARINE_CRYSTALS))) {
            @Override
            public boolean matches(net.minecraft.world.item.crafting.CraftingInput input, net.minecraft.world.level.Level lvl) {
                return super.matches(input, lvl) && dynamicGate.get() && dynamicQuota.get() > 0;
            }

            @Override
            public net.minecraft.core.NonNullList<ItemStack> getRemainingItems(net.minecraft.world.item.crafting.CraftingInput input) {
                dynamicQuota.decrementAndGet();
                return super.getRemainingItems(input);
            }
        });
        RecipeHolder<CraftingRecipe> waterDynamicSponge = holder("audit303_water_c", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.SPONGE, 1), List.of(Ingredient.of(Items.WATER_BUCKET))) {
            @Override
            public boolean matches(net.minecraft.world.item.crafting.CraftingInput input, net.minecraft.world.level.Level lvl) {
                return super.matches(input, lvl) && dynamicGate.get();
            }
        });
        RecipeHolder<CraftingRecipe> componentDynamic = holder("audit303_comp_dyn", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.GOLD_INGOT, 1), List.of(Ingredient.of(Items.COPPER_INGOT))) {
            @Override
            public ItemStack assemble(net.minecraft.world.item.crafting.CraftingInput input) {
                ItemStack out = new ItemStack(Items.GOLD_INGOT, 1);
                out.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                        net.minecraft.network.chat.Component.literal(tierRemaining.get() > 0 ? "Tier 2" : "Tier 1"));
                return out;
            }

            @Override
            public net.minecraft.core.NonNullList<ItemStack> getRemainingItems(net.minecraft.world.item.crafting.CraftingInput input) {
                tierRemaining.decrementAndGet();
                return super.getRemainingItems(input);
            }
        });
        RecipeHolder<CraftingRecipe> waterWithBucket = holder("audit303_water_a", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.CLAY_BALL, 1), List.of(Ingredient.of(Items.WATER_BUCKET))));
        RecipeHolder<CraftingRecipe> waterNoRemainder = holder("audit303_water_b", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.ICE, 1), List.of(Ingredient.of(Items.WATER_BUCKET))) {
            @Override
            public net.minecraft.core.NonNullList<ItemStack> getRemainingItems(net.minecraft.world.item.crafting.CraftingInput input) {
                return net.minecraft.core.NonNullList.withSize(input.size(), ItemStack.EMPTY);
            }
        });
        RecipeHolder<CraftingRecipe> lavaNoRemainderFirst = holder("audit303_lava_a", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.MAGMA_CREAM, 1), List.of(Ingredient.of(Items.LAVA_BUCKET))) {
            @Override
            public net.minecraft.core.NonNullList<ItemStack> getRemainingItems(net.minecraft.world.item.crafting.CraftingInput input) {
                return net.minecraft.core.NonNullList.withSize(input.size(), ItemStack.EMPTY);
            }
        });
        RecipeHolder<CraftingRecipe> lavaWithBucketSecond = holder("audit303_lava_b", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.BLAZE_POWDER, 1), List.of(Ingredient.of(Items.LAVA_BUCKET))));
        RecipeHolder<CraftingRecipe> removedCharcoal = holder("audit303_charcoal", new ShapelessRecipe(
                common, craftBook, new ItemStackTemplate(Items.CHARCOAL, 1), List.of(Ingredient.of(Items.OAK_LOG))));

        try {
            RecipeConflicts.clearCache();
            recipesField.set(mgr, net.minecraft.world.item.crafting.RecipeMap.create(List.of(counted, removedCharcoal)));
            var fiveOpts = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.AMETHYST_SHARD, 5)));
            var fourOpts = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.AMETHYST_SHARD, 4)));
            h.assertTrue(fiveOpts.size() == 1 && fiveOpts.getFirst().is(Items.EMERALD),
                    "5 shards must match counted recipe");
            h.assertTrue(fourOpts.isEmpty(),
                    "4 shards must NOT hit 5-shard cache entry, got " + fourOpts);

            ItemStack encodedOut = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.OAK_LOG))).getFirst();
            h.assertTrue(encodedOut.is(Items.CHARCOAL), "temporary oak_log -> charcoal active");
            provider.getContainer().setItem(0, GolemGameTests.card(
                    GolemGameTests.craftingPattern(encodedOut, new ItemStack(Items.OAK_LOG))));
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        } finally {
            try {
                recipesField.set(mgr, realMap);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        h.runAfterDelay(10, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(h);
            BlockPos absTerm = h.absolutePos(TERM);
            player.snapTo(absTerm.getX() + 0.5, absTerm.getY() + 1.0, absTerm.getZ() + 0.5, 0f, 0f);
            TerminalMenu menu = new TerminalMenu(89, player.getInventory(), level, h.absolutePos(CORE), absTerm,
                    ModBlocks.CRAFTING_TERMINAL.get(), true, false, 0);
            player.containerMenu = menu;
            try {
                RecipeConflicts.clearCache();
                recipesField.set(mgr, net.minecraft.world.item.crafting.RecipeMap.create(List.of(
                        counted, dynamic, waterWithBucket, waterNoRemainder, waterDynamicSponge,
                        lavaNoRemainderFirst, lavaWithBucketSecond, componentDynamic)));

                // 0. Dynamic cache wake-up (false -> true WITHOUT clearCache): both negative miss and partial conflict hit must refresh
                dynamicGate.set(false);
                var missWhileOff = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.PRISMARINE_CRYSTALS, 1)));
                var partialWhileOff = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.WATER_BUCKET, 1)));
                h.assertTrue(missWhileOff.isEmpty(), "dynamic recipe off -> empty options");
                h.assertTrue(partialWhileOff.size() == 2, "water conflict while dynamic sponge off -> 2 options, got " + partialWhileOff);
                dynamicGate.set(true);
                var wakeFromMiss = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.PRISMARINE_CRYSTALS, 1)));
                var wakeFromPartial = RecipeConflicts.craftingOptions(level, List.of(new ItemStack(Items.WATER_BUCKET, 1)));
                h.assertTrue(wakeFromMiss.size() == 1 && wakeFromMiss.getFirst().is(Items.DIAMOND),
                        "dynamic recipe turning ON must invalidate cached empty miss, got " + wakeFromMiss);
                h.assertTrue(wakeFromPartial.size() == 3,
                        "dynamic conflict turning ON must invalidate partial cached list (2 -> 3), got " + wakeFromPartial);

                // 1. Count-dependent recipe: first take yields 1 Emerald & 4 shards; second click yields nothing & keeps 4 shards
                menu.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 5));
                menu.slotsChanged(menu.getSlot(1).container);
                menu.clicked(0, 0, ContainerInput.PICKUP, player);
                h.assertTrue(menu.getCarried().is(Items.EMERALD) && menu.getCarried().getCount() == 1,
                        "first take must yield 1 Emerald");
                h.assertTrue(menu.getSlot(1).getItem().is(Items.AMETHYST_SHARD) && menu.getSlot(1).getItem().getCount() == 4,
                        "first take must leave 4 Amethyst Shards, got " + menu.getSlot(1).getItem());
                menu.setCarried(ItemStack.EMPTY);
                h.assertTrue(menu.getSlot(0).getItem().isEmpty(),
                        "result slot must clear when shard count drops to 4, got " + menu.getSlot(0).getItem());
                menu.clicked(0, 0, ContainerInput.PICKUP, player);
                h.assertTrue(menu.getCarried().isEmpty(),
                        "second take must not dispense phantom Emerald, got " + menu.getCarried());
                h.assertTrue(menu.getSlot(1).getItem().is(Items.AMETHYST_SHARD) && menu.getSlot(1).getItem().getCount() == 4,
                        "second click must not duplicate shards to 6, got " + menu.getSlot(1).getItem());

                // 1b. Shift-click (QUICK_MOVE) batch crafting on count-gated recipe (8 in grid + 10 in storage -> 4 Emeralds, 4 left in grid)
                GolemNetwork netBeforeShift = net(h, bay);
                netBeforeShift.insertItem(new ItemStack(Items.AMETHYST_SHARD, 10), false);
                player.getInventory().clearContent();
                menu.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                menu.slotsChanged(menu.getSlot(1).container);
                menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
                h.assertTrue(player.getInventory().countItem(Items.EMERALD) == 4,
                        "QUICK_MOVE from 8 shards (>=5 gate) must craft exactly 4 Emeralds, got "
                                + player.getInventory().countItem(Items.EMERALD));
                h.assertTrue(menu.getSlot(1).getItem().is(Items.AMETHYST_SHARD) && menu.getSlot(1).getItem().getCount() == 4,
                        "QUICK_MOVE must stop at 4 shards in grid, got " + menu.getSlot(1).getItem());
                h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "result slot must be empty after QUICK_MOVE hits 4 shards");
                netBeforeShift.extractItem(new ItemStack(Items.AMETHYST_SHARD), 10, false);
                player.getInventory().clearContent();
                menu.getSlot(1).set(ItemStack.EMPTY);

                // 2. Dynamic recipe: gate flips false AFTER previewing 1 Diamond, BEFORE player clicks slot 0
                dynamicGate.set(true);
                dynamicQuota.set(100);
                menu.getSlot(1).set(new ItemStack(Items.PRISMARINE_CRYSTALS, 1));
                menu.slotsChanged(menu.getSlot(1).container);
                h.assertTrue(menu.getSlot(0).getItem().is(Items.DIAMOND), "dynamic recipe previewed 1 Diamond");
                dynamicGate.set(false);
                menu.clicked(0, 0, ContainerInput.PICKUP, player);
                h.assertTrue(menu.getCarried().isEmpty(), "stale dynamic recipe must not dispense Diamond");
                h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "stale dynamic result slot must clear");
                h.assertTrue(menu.getSlot(1).getItem().is(Items.PRISMARINE_CRYSTALS) && menu.getSlot(1).getItem().getCount() == 1,
                        "dynamic miss must leave input stack intact at 1, got " + menu.getSlot(1).getItem());

                // 2b. Shift-click (QUICK_MOVE) when dynamic recipe invalidates mid-batch after 3 crafts
                dynamicGate.set(true);
                dynamicQuota.set(3);
                menu.getSlot(1).set(new ItemStack(Items.PRISMARINE_CRYSTALS, 8));
                menu.slotsChanged(menu.getSlot(1).container);
                menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
                h.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3,
                        "mid-batch dynamic invalidation must stop QUICK_MOVE at 3 Diamonds, got "
                                + player.getInventory().countItem(Items.DIAMOND));
                h.assertTrue(menu.getSlot(1).getItem().is(Items.PRISMARINE_CRYSTALS) && menu.getSlot(1).getItem().getCount() == 5,
                        "mid-batch dynamic invalidation must leave 5 Prismarine Crystals, got " + menu.getSlot(1).getItem());
                h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "result slot must clear when dynamic quota hits 0");
                player.getInventory().clearContent();
                menu.getSlot(1).set(ItemStack.EMPTY);
                dynamicQuota.set(100);

                // 2c. Shift-click (QUICK_MOVE) when dynamic recipe changes output components mid-batch ("Tier 2" -> "Tier 1" after 2 crafts)
                tierRemaining.set(2);
                menu.getSlot(1).set(new ItemStack(Items.COPPER_INGOT, 6));
                menu.slotsChanged(menu.getSlot(1).container);
                menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
                h.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 2,
                        "component-changing dynamic recipe must stop QUICK_MOVE after 2 Tier-2 Gold Ingots, got "
                                + player.getInventory().countItem(Items.GOLD_INGOT));
                h.assertTrue(menu.getSlot(1).getItem().is(Items.COPPER_INGOT) && menu.getSlot(1).getItem().getCount() == 4,
                        "component-changing QUICK_MOVE must leave 4 Copper Ingots, got " + menu.getSlot(1).getItem());
                player.getInventory().clearContent();
                menu.getSlot(1).set(ItemStack.EMPTY);
                dynamicGate.set(false);

                // 3a. Conflicting water_bucket recipes: selecting Ice (no remainder) must NOT return an extra empty bucket
                menu.getSlot(1).set(new ItemStack(Items.WATER_BUCKET));
                menu.slotsChanged(menu.getSlot(1).container);
                int iceIdx = RecipeConflicts.indexOfChoice(menu.craftConflictOptions(), new ItemStack(Items.ICE));
                h.assertTrue(iceIdx >= 0 && menu.clickMenuButton(player, TerminalMenu.BUTTON_SELECT_CRAFT_CONFLICT_BASE + iceIdx),
                        "selected Ice conflict variant");
                menu.clicked(0, 0, ContainerInput.PICKUP, player);
                h.assertTrue(menu.getCarried().is(Items.ICE) && menu.getCarried().getCount() == 1, "crafted 1 Ice");
                h.assertTrue(menu.getSlot(1).getItem().isEmpty(),
                        "Ice variant has empty remainder; must not leave phantom Bucket, got " + menu.getSlot(1).getItem());
                menu.setCarried(ItemStack.EMPTY);

                // 3b. Reverse container-remainder conflict: first recipe has NO remainder, selected second returns empty Bucket
                menu.getSlot(1).set(new ItemStack(Items.LAVA_BUCKET));
                menu.slotsChanged(menu.getSlot(1).container);
                int blazeIdx = RecipeConflicts.indexOfChoice(menu.craftConflictOptions(), new ItemStack(Items.BLAZE_POWDER));
                h.assertTrue(blazeIdx >= 0 && menu.clickMenuButton(player, TerminalMenu.BUTTON_SELECT_CRAFT_CONFLICT_BASE + blazeIdx),
                        "selected Blaze Powder conflict variant");
                menu.clicked(0, 0, ContainerInput.PICKUP, player);
                h.assertTrue(menu.getCarried().is(Items.BLAZE_POWDER) && menu.getCarried().getCount() == 1,
                        "crafted 1 Blaze Powder");
                h.assertTrue(menu.getSlot(1).getItem().is(Items.BUCKET) && menu.getSlot(1).getItem().getCount() == 1,
                        "Blaze Powder variant must preserve empty Bucket remainder, got " + menu.getSlot(1).getItem());
                menu.setCarried(ItemStack.EMPTY);
                menu.getSlot(1).set(ItemStack.EMPTY);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            } finally {
                try {
                    recipesField.set(mgr, realMap);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
                RecipeConflicts.clearCache();
                menu.removed(player);
            }

            // 4. Stale pattern checks against restored vanilla registry (Smithing target mismatch + Stonecutting count mismatch)
            h.assertTrue(com.golemlogix.crafting.CraftingJob.smithResult(level,
                    List.of(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                            new ItemStack(Items.DIAMOND_PICKAXE),
                            new ItemStack(Items.NETHERITE_INGOT)),
                    new ItemStack(Items.IRON_PICKAXE)) == null,
                    "strict smithResult must reject mismatched output item");
            h.assertTrue(com.golemlogix.crafting.CraftingJob.stonecutResult(level,
                    List.of(new ItemStack(Items.STONE)),
                    new ItemStack(Items.STONE_BRICKS, 3)) == null,
                    "strict stonecutResult must reject mismatched output count");

            GolemNetwork n = net(h, bay);
            n.insertItem(new ItemStack(Items.OAK_LOG, 16), false);
            var started = n.startCrafting(ItemKey.of(new ItemStack(Items.CHARCOAL)), 16);
            h.assertTrue(started.type() == GolemNetwork.StartType.STARTED, "job accepted for stale card test");
        });

        h.runAfterDelay(35, () -> {
            var cpuBe = h.getBlockEntity(CPU, com.golemlogix.blockentity.CryoCalculatorBlockEntity.class);
            var job = cpuBe.getJob();
            h.assertTrue(job != null && job.status() == com.golemlogix.crafting.CraftingJob.Status.INVALID_PATTERN,
                    "stale oak_log -> charcoal card must halt with INVALID_PATTERN instead of crafting Oak Planks, got "
                            + (job == null ? "null" : job.status()));
            h.assertTrue(job.doneExecutions() == 0, "stale card must execute 0 steps");
            cpuBe.cancelJob();

            GolemNetwork n = net(h, bay);
            h.assertTrue(n.itemCountOf(ItemKey.of(new ItemStack(Items.OAK_PLANKS))) == 0L,
                    "0 Oak Planks may be crafted from stale Charcoal pattern");
            h.assertTrue(n.itemCountOf(ItemKey.of(new ItemStack(Items.OAK_LOG))) == 16L,
                    "all 16 Oak Logs must be refunded after cancelling INVALID_PATTERN job");

            // 5. Fuzzy Smithing pattern with damaged + custom-named base tool must succeed (NOT hit INVALID_PATTERN) and preserve components
            PatternData fuzzySmith = new PatternData(
                    PatternData.Mode.SMITHING,
                    List.of(
                            new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                            new ItemStack(Items.DIAMOND_PICKAXE),
                            new ItemStack(Items.NETHERITE_INGOT)),
                    List.of(new ItemStack(Items.NETHERITE_PICKAXE)),
                    List.of(com.golemlogix.system.Fuzzy.RECIPE, com.golemlogix.system.Fuzzy.RECIPE, com.golemlogix.system.Fuzzy.RECIPE));
            provider.getContainer().setItem(0, GolemGameTests.card(fuzzySmith));
            h.getBlockEntity(bay, com.golemlogix.blockentity.CopperDriveBayBlockEntity.class)
                    .getContainer().setItem(1, new ItemStack(ModItems.COPPER_DISK_16K.get()));
            n = net(h, bay);
            ItemStack damagedNamed = new ItemStack(Items.DIAMOND_PICKAXE);
            damagedNamed.setDamageValue(42);
            damagedNamed.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Golem Delver"));
            h.assertTrue(n.insertItem(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1), false).isEmpty()
                    && n.insertItem(damagedNamed, false).isEmpty()
                    && n.insertItem(new ItemStack(Items.NETHERITE_INGOT, 1), false).isEmpty(),
                    "inserted smithing ingredients including damaged+named Diamond Pickaxe");
            var smithStart = n.startCrafting(ItemKey.of(new ItemStack(Items.NETHERITE_PICKAXE)), 1);
            h.assertTrue(smithStart.type() == GolemNetwork.StartType.STARTED,
                    "Fuzzy Smithing job with damaged+named Diamond Pickaxe must start: " + smithStart.type());
        });

        h.runAfterDelay(65, () -> {
            GolemNetwork n = net(h, bay);
            ItemStack expectedUpgraded = new ItemStack(Items.NETHERITE_PICKAXE);
            expectedUpgraded.setDamageValue(42);
            expectedUpgraded.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Golem Delver"));
            h.assertTrue(!n.hasActiveJobs(), "Fuzzy Smithing job must finish without stalling in INVALID_PATTERN");
            h.assertTrue(n.itemCountOf(ItemKey.of(expectedUpgraded)) == 1L,
                    "Fuzzy Smithing must deliver 1x Netherite Pickaxe preserving damage=42 & 'Golem Delver' name, got "
                            + n.listItems());
            h.succeed();
        });
    }
}
