package com.golemlogix.recipe;

import com.golemlogix.integration.ars.ArsCompat;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.golemlogix.integration.thaumaturge.ThaumaturgeCompat;
import com.golemlogix.system.SourceHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * NeoForge recipe condition gated by the {@code [source_providers]} config and fork-safe mod integration guards.
 * Supported {@code provider} values: {@code cryo_pump}, {@code cryo_source_jar}, {@code distillation}, {@code thaumaturge},
 * {@code occultism}, {@code botania}, plus config-independent compat checks {@code thaumaturge_compat}, {@code occultism_compat},
 * {@code ars_compat}, {@code create_compat}.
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
            case "thaumaturge_compat" -> ThaumaturgeCompat.isLoaded();
            case "occultism_compat" -> OccultismCompat.isLoaded();
            case "ars_compat" -> ArsCompat.isLoaded();
            case "create_compat" -> SourceHelper.createLoaded();
            default -> false;
        };
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
