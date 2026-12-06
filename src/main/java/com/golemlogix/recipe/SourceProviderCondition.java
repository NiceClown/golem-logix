package com.golemlogix.recipe;

import com.golemlogix.system.SourceHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * NeoForge recipe condition gated by the {@code [source_providers]} config and installed Source provider mods.
 * Supported {@code provider} values: {@code cryo_pump}, {@code cryo_source_jar}, {@code distillation}, {@code thaumaturge}, {@code occultism}, {@code botania}.
 */
public record SourceProviderCondition(String provider) implements ICondition {
    public static final MapCodec<SourceProviderCondition> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.fieldOf("provider").forGetter(SourceProviderCondition::provider)
    ).apply(inst, SourceProviderCondition::new));

    @Override
    public boolean test(IContext context) {
        return switch (provider) {
            case "cryo_pump" -> SourceHelper.cryoPumpEnabled(context);
            case "cryo_source_jar" -> SourceHelper.cryoSourceJarEnabled(context);
            case "distillation" -> SourceHelper.distillationEnabled(context);
            case "thaumaturge" -> SourceHelper.thaumaturgeSourceEnabled();
            case "occultism" -> SourceHelper.occultismSourceEnabled();
            case "botania" -> SourceHelper.botaniaSourceEnabled();
            default -> false;
        };
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
