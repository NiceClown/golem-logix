package com.golemlogix.items;

import com.golemlogix.config.GolemConfig;
import com.golemlogix.system.OccultismMachineMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Bound occult spirit gem consumed by the Prometheus Cage to generate Cryo-Source.
 * Supports Unbreaking (probabilistic durability saving in the cage) while blocking Mending and all item repair.
 */
public class SpiritGemItem extends Item {
    public enum SpiritTier {
        FOLIOT("foliot", OccultismMachineMath.FOLIOT_DEFAULT_RATE, OccultismMachineMath.FOLIOT_DEFAULT_DURABILITY,
                GolemConfig.FOLIOT_SOURCE_PER_SEC, GolemConfig.FOLIOT_MAX_DURABILITY, ChatFormatting.GREEN),
        DJINNI("djinni", OccultismMachineMath.DJINNI_DEFAULT_RATE, OccultismMachineMath.DJINNI_DEFAULT_DURABILITY,
                GolemConfig.DJINNI_SOURCE_PER_SEC, GolemConfig.DJINNI_MAX_DURABILITY, ChatFormatting.AQUA),
        AFRIT("afrit", OccultismMachineMath.AFRIT_DEFAULT_RATE, OccultismMachineMath.AFRIT_DEFAULT_DURABILITY,
                GolemConfig.AFRIT_SOURCE_PER_SEC, GolemConfig.AFRIT_MAX_DURABILITY, ChatFormatting.GOLD),
        MARID("marid", OccultismMachineMath.MARID_DEFAULT_RATE, OccultismMachineMath.MARID_DEFAULT_DURABILITY,
                GolemConfig.MARID_SOURCE_PER_SEC, GolemConfig.MARID_MAX_DURABILITY, ChatFormatting.LIGHT_PURPLE);

        private final String id;
        private final int defaultRate;
        private final int defaultDurability;
        private final ModConfigSpec.IntValue rateConfig;
        private final ModConfigSpec.IntValue durabilityConfig;
        private final ChatFormatting color;

        SpiritTier(String id, int defaultRate, int defaultDurability,
                   ModConfigSpec.IntValue rateConfig, ModConfigSpec.IntValue durabilityConfig,
                   ChatFormatting color) {
            this.id = id;
            this.defaultRate = defaultRate;
            this.defaultDurability = defaultDurability;
            this.rateConfig = rateConfig;
            this.durabilityConfig = durabilityConfig;
            this.color = color;
        }

        public String id() {
            return id;
        }

        /** 1-based id used by ContainerData / BE sync (0 represents empty/no gem). */
        public int dataId() {
            return ordinal() + 1;
        }

        @Nullable
        public static SpiritTier byDataId(int dataId) {
            int idx = dataId - 1;
            SpiritTier[] values = values();
            return idx >= 0 && idx < values.length ? values[idx] : null;
        }

        public int defaultSourcePerSec() {
            return defaultRate;
        }

        public int defaultMaxDurability() {
            return defaultDurability;
        }

        public int sourcePerSec() {
            return GolemConfig.SPEC.isLoaded() ? rateConfig.get() : defaultRate;
        }

        public int maxDurability() {
            return Math.max(1, GolemConfig.SPEC.isLoaded() ? durabilityConfig.get() : defaultDurability);
        }

        public ChatFormatting color() {
            return color;
        }
    }

    private final SpiritTier tier;

    public SpiritGemItem(SpiritTier tier, Properties properties) {
        super(properties.durability(tier.defaultMaxDurability()).setNoRepair());
        this.tier = tier;
    }

    public SpiritTier tier() {
        return tier;
    }

    public int sourcePerSec() {
        return tier.sourcePerSec();
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return tier.maxDurability();
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getCount() == 1;
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public boolean isRepairable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return false;
    }

    @Override
    public boolean canGrindstoneRepair(ItemStack stack) {
        return false;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        if (enchantment.is(Enchantments.MENDING)) {
            return false;
        }
        if (enchantment.is(Enchantments.UNBREAKING)) {
            return true;
        }
        return super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        if (enchantment.is(Enchantments.MENDING)) {
            return false;
        }
        if (enchantment.is(Enchantments.UNBREAKING)) {
            return true;
        }
        return super.isPrimaryItemFor(stack, enchantment);
    }

    /** Pure enchantment policy check delegating to {@link OccultismMachineMath}. */
    public static boolean isEnchantmentKeyAllowed(@Nullable ResourceKey<Enchantment> key) {
        return key != null && OccultismMachineMath.isSpiritGemEnchantmentAllowed(key.location().toString());
    }

    /** Pure Anvil policy check delegating to {@link OccultismMachineMath}. */
    public static boolean isAnvilCombineBlocked(boolean leftIsSpiritGem, boolean rightIsSpiritGem, boolean rightHasMending) {
        return OccultismMachineMath.isSpiritGemAnvilBlocked(leftIsSpiritGem, rightIsSpiritGem, rightHasMending);
    }

    /** Returns true if an Anvil operation with these stacks must be canceled (item-merge repair or Mending). */
    public static boolean shouldCancelAnvilUpdate(ItemStack left, ItemStack right) {
        if (left.isEmpty() || !(left.getItem() instanceof SpiritGemItem)) {
            return false;
        }
        boolean rightIsGem = right.getItem() instanceof SpiritGemItem;
        boolean rightHasMending = hasMending(right.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY))
                || hasMending(right.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        return OccultismMachineMath.isSpiritGemAnvilBlocked(true, rightIsGem, rightHasMending);
    }

    private static boolean hasMending(ItemEnchantments enchantments) {
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(Enchantments.MENDING)) {
                return true;
            }
        }
        return false;
    }

    public static int remainingDurability(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SpiritGemItem gem)) {
            return 0;
        }
        int max = gem.getMaxDamage(stack);
        int damage = Math.max(0, stack.getDamageValue());
        return Math.max(0, max - damage);
    }

    public static int sourcePerDurability() {
        return GolemConfig.SPEC.isLoaded() ? Math.max(1, GolemConfig.PROMETHEUS_SOURCE_PER_DURABILITY.get()) : 100;
    }

    public static long remainingSource(ItemStack stack) {
        return (long) remainingDurability(stack) * sourcePerDurability();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag tooltipFlag) {
        int max = getMaxDamage(stack);
        int rem = remainingDurability(stack);
        long remSource = remainingSource(stack);
        lines.add(Component.translatable("tooltip.golem_logix.spirit_gem.rate", sourcePerSec())
                .withStyle(tier.color()));
        lines.add(Component.translatable("tooltip.golem_logix.spirit_gem.charge", rem, max, remSource)
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.golem_logix.spirit_gem.enchant_hint")
                .withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, context, lines, tooltipFlag);
    }
}
