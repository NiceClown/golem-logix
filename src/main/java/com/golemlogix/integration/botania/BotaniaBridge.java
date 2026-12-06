package com.golemlogix.integration.botania;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.violetmoon.botania.api.mana.spark.ManaSpark;
import org.violetmoon.botania.api.mana.spark.ManaSparkHelper;
import org.violetmoon.botania.common.item.ManaSparkItem;
import org.violetmoon.botania.common.item.WandOfTheForestItem;

/**
 * Runtime bridge to Botania item and Spark helpers. Only loaded when {@link BotaniaCompat#isLoaded()} is {@code true}.
 */
final class BotaniaBridge {
    private BotaniaBridge() {
    }

    static boolean isManaSpark(ItemStack stack) {
        return stack.getItem() instanceof ManaSparkItem;
    }

    static boolean isWandOfTheForest(ItemStack stack) {
        return stack.getItem() instanceof WandOfTheForestItem;
    }

    static boolean tryAttachSpark(Level level, BlockPos basePos, ItemStack sparkStack, ItemStack otherHandStack, Player player) {
        ItemStack sparkArg = player.isCreative() ? sparkStack.copy() : sparkStack;
        ItemStack dyeArg = player.isCreative() ? otherHandStack.copy() : otherHandStack;
        return ManaSparkItem.attachSpark(level, basePos, sparkArg, dyeArg);
    }

    static boolean hasAttachedSpark(Level level, BlockPos basePos) {
        return ManaSparkHelper.getAttachedSpark(level, basePos) != null;
    }

    static void tickAttachedSpark(Level level, BlockPos basePos) {
        ManaSpark spark = ManaSparkHelper.getAttachedSpark(level, basePos);
        if (spark != null) {
            ManaSparkHelper.registerTransferFromSparksAround(spark, level, basePos);
        }
    }
}
