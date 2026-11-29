package com.golemlogix.recipe;

import com.golemlogix.system.SourceHelper;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;

/** NeoForge recipe condition satisfied only when no mod providing copper golems is installed. */
public final class NoCopperGolemCondition implements ICondition {
    public static final NoCopperGolemCondition INSTANCE = new NoCopperGolemCondition();
    public static final MapCodec<NoCopperGolemCondition> CODEC = MapCodec.unit(INSTANCE);

    private NoCopperGolemCondition() {
    }

    @Override
    public boolean test(IContext context) {
        return !SourceHelper.hasCopperGolemMod(context);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
