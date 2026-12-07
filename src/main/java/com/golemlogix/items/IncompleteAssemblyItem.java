package com.golemlogix.items;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.system.SourceHelper;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * A part on Create's assembly line (the transitional item of a create:sequenced_assembly recipe). Like Create's own unfinished
 * parts it shows how far the assembly went: Create keeps the progress in its component "create:sequenced_assembly", read here
 * by name, so the mod needs no Create code (without Create the item is never made).
 */
public class IncompleteAssemblyItem extends Item {
    private static final ResourceLocation COMPONENT = ResourceLocation.fromNamespaceAndPath("create", "sequenced_assembly");
    @Nullable
    private static volatile DataComponentType<?> cachedType;
    private static volatile boolean typeLookedUp;
    @Nullable
    private static volatile java.lang.reflect.Method progressMethod;
    private static volatile boolean methodFailed;

    public IncompleteAssemblyItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Nullable
    private static DataComponentType<?> componentType() {
        if (!SourceHelper.createLoaded()) {
            return null;
        }
        if (!typeLookedUp) {
            cachedType = BuiltInRegistries.DATA_COMPONENT_TYPE.get(COMPONENT);
            typeLookedUp = true;
        }
        return cachedType;
    }

    /** 0..1, or -1 if the stack carries no assembly progress. */
    public static float progress(ItemStack stack) {
        DataComponentType<?> type = componentType();
        Object value = type == null ? null : stack.get(type);
        if (value == null || methodFailed) {
            return -1f;
        }
        try {
            java.lang.reflect.Method m = progressMethod;
            if (m == null || m.getDeclaringClass() != value.getClass()) {
                m = value.getClass().getMethod("progress");
                progressMethod = m;
            }
            return ((Number) m.invoke(value)).floatValue();
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            if (!methodFailed) {
                methodFailed = true;
                GolemLogixMod.LOGGER.warn("Incompatible Create 'create:sequenced_assembly' component; hiding assembly progress bar: {}", e.toString());
            }
            return -1f;
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return progress(stack) >= 0f;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(Mth.clamp(progress(stack), 0f, 1f) * 13f);
    }

    /** From Create's grey-blue to the cryo cyan as the assembly goes on. */
    @Override
    public int getBarColor(ItemStack stack) {
        float t = Mth.clamp(progress(stack), 0f, 1f);
        int from = 0x4A6A7A, to = 0x5CE6F0;
        int r = (int) Mth.lerp(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, from & 0xFF, to & 0xFF);
        return (r << 16) | (g << 8) | b;
    }
}
