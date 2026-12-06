package com.golemlogix.integration.botania;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.system.SourceHelper;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Zero-JAR reflective bridge for Botania ({@code modId = "botania"}).
 * <p>
 * When Botania is absent (dormant mode), no Botania classes are ever resolved and no capabilities are registered.
 * When Botania is present at runtime, reflectively resolves {@code BotaniaNeoForgeCapabilities} plus
 * {@code ManaReceiver.LOOKUP} and {@code ManaSparkAttachable.LOOKUP} and registers dynamic proxy adapters
 * via {@link BotaniaReflectiveProxies}.
 */
public final class BotaniaCompat {
    public static final String MOD_ID = "botania";
    public static final Identifier MANA_SPARK_ID = Identifier.fromNamespaceAndPath(MOD_ID, "mana_spark");
    public static final Identifier WAND_OF_THE_FOREST_ID = Identifier.fromNamespaceAndPath(MOD_ID, "wand_of_the_forest");
    public static final Identifier WAND_OF_THE_ELVEN_FOREST_ID = Identifier.fromNamespaceAndPath(MOD_ID, "wand_of_the_elven_forest");

    private static final String CAPABILITIES_CLASS = "org.violetmoon.botania.api.neoforge.BotaniaNeoForgeCapabilities";
    private static final String MANA_RECEIVER_CLASS = "org.violetmoon.botania.api.mana.ManaReceiver";
    private static final String SPARK_ATTACHABLE_CLASS = "org.violetmoon.botania.api.mana.capability.ManaSparkAttachable";
    private static final Identifier MANA_RECEIVER_CAP_ID = Identifier.fromNamespaceAndPath(MOD_ID, "mana_receiver");
    private static final Identifier SPARK_ATTACHABLE_CAP_ID = Identifier.fromNamespaceAndPath(MOD_ID, "mana_spark_attachable");

    private static volatile boolean loggedReflectionWarning;

    private BotaniaCompat() {
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /**
     * Registers Botania {@code ManaReceiver} (both halves, nullable {@link Direction}) and
     * {@code ManaSparkAttachable} (canonical {@code LOWER} half, {@link Void}) capabilities reflectively
     * when Botania is loaded. Any future API signature change logs once and never crashes startup.
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (!isLoaded()) {
            return;
        }
        try {
            Class<?> manaReceiverClass = Class.forName(MANA_RECEIVER_CLASS);
            BlockCapability<Object, Direction> manaReceiverCap =
                    resolveBlockCapability(manaReceiverClass, "LOOKUP", MANA_RECEIVER_CAP_ID, Direction.class);
            if (manaReceiverCap != null) {
                event.registerBlock(manaReceiverCap,
                        (level, pos, state, be, side) -> {
                            if (!SourceHelper.botaniaSourceEnabled()) {
                                return null;
                            }
                            LogicalManaReceiverBlockEntity receiver = LogicalManaReceiverBlock.entityOf(level, pos, state);
                            return receiver == null ? null : BotaniaReflectiveProxies.createManaReceiverProxy(manaReceiverClass, receiver);
                        },
                        ModBlocks.LOGICAL_MANA_RECEIVER.get());
            }

            Class<?> sparkAttachableClass = Class.forName(SPARK_ATTACHABLE_CLASS);
            BlockCapability<Object, Void> sparkAttachableCap =
                    resolveBlockCapability(sparkAttachableClass, "LOOKUP", SPARK_ATTACHABLE_CAP_ID, Void.class);
            if (sparkAttachableCap != null) {
                event.registerBlockEntity(sparkAttachableCap,
                        ModBlockEntities.LOGICAL_MANA_RECEIVER.get(),
                        (be, ctx) -> SourceHelper.botaniaSourceEnabled()
                                ? BotaniaReflectiveProxies.createSparkAttachableProxy(sparkAttachableClass, be)
                                : null);
            }
        } catch (Throwable t) {
            logReflectionWarningOnce("Botania detected, but reflective capability registration failed; Logical Mana Receiver will stay dormant", t);
        }
    }

    @SuppressWarnings("unchecked")
    private static <C> BlockCapability<Object, C> resolveBlockCapability(
            Class<?> apiClass, String lookupFieldName, Identifier fallbackId, Class<C> contextClass) {
        try {
            Class<?> capsClass = Class.forName(CAPABILITIES_CLASS);
            Field lookupField = apiClass.getField(lookupFieldName);
            Object lookup = lookupField.get(null);
            if (lookup != null) {
                for (Method m : capsClass.getMethods()) {
                    if ("getBlockApiLookupById".equals(m.getName()) && m.getParameterCount() == 1
                            && m.getParameterTypes()[0].isInstance(lookup)) {
                        Object cap = m.invoke(null, lookup);
                        if (cap instanceof BlockCapability<?, ?> blockCap) {
                            return (BlockCapability<Object, C>) blockCap;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fall through to direct BlockCapability.create lookup by canonical Botania capability id.
        }
        return (BlockCapability<Object, C>) BlockCapability.create(fallbackId, apiClass, contextClass);
    }

    private static void logReflectionWarningOnce(String message, Throwable t) {
        if (!loggedReflectionWarning) {
            loggedReflectionWarning = true;
            GolemLogixMod.LOGGER.warn(message, t);
        }
    }
}
