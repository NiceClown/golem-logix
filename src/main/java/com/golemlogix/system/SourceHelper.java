package com.golemlogix.system;

import com.golemlogix.blockentity.CreativeSourceJarBlockEntity;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.EternalFrostResonatorBlockEntity;
import com.golemlogix.blockentity.PipeBlockEntity;
import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModTags;
import com.golemlogix.integration.ModCompatGuard;
import com.golemlogix.integration.ars.ArsCompat;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.golemlogix.integration.thaumaturge.ThaumaturgeCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Universal Source helper: the mod's unlimited blocks (Creative Source Jar, Resonator)
 * and Ars Nouveau jars / tiles (ISourceTile, through reflection, so Ars Nouveau stays optional).
 */
public class SourceHelper {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static Class<?> sourceTileClass = null;
    private static Method getSourceMethod = null;
    private static Method getMaxSourceMethod = null;
    private static Method removeSourceMethod = null;
    private static Method addSourceMethod = null;
    private static Method canProvideMethod = null;
    private static Method canAcceptMethod = null;
    private static volatile boolean checkedArsNouveau = false;
    /** Whether a concrete ISourceTile class overrides 2-arg removeSource(int, boolean) / addSource(int, boolean). */
    private static final Map<Class<?>, Boolean> OVERRIDES_REMOVE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> OVERRIDES_ADD = new ConcurrentHashMap<>();

    private static boolean overridesRemoveSource(Class<?> cls) {
        return OVERRIDES_REMOVE.computeIfAbsent(cls, c -> {
            try {
                return c.getMethod("removeSource", int.class, boolean.class).getDeclaringClass() != sourceTileClass;
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static boolean overridesAddSource(Class<?> cls) {
        return OVERRIDES_ADD.computeIfAbsent(cls, c -> {
            try {
                return c.getMethod("addSource", int.class, boolean.class).getDeclaringClass() != sourceTileClass;
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static final ModCompatGuard NEOVITAE_GUARD = ModCompatGuard.ofRegistry("neovitae",
            "neovitae:essentia_vitae_source + neovitae:tabula_rasa",
            () -> BuiltInRegistries.FLUID.containsKey(ResourceLocation.fromNamespaceAndPath("neovitae", "essentia_vitae_source"))
                    && BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath("neovitae", "tabula_rasa")));
    private static final ModCompatGuard CREATE_GUARD = ModCompatGuard.ofRegistry("create",
            "create:pressing/mixing/sequenced_assembly/filling/deploying recipe serializers",
            () -> BuiltInRegistries.RECIPE_SERIALIZER.containsKey(ResourceLocation.fromNamespaceAndPath("create", "pressing"))
                    && BuiltInRegistries.RECIPE_SERIALIZER.containsKey(ResourceLocation.fromNamespaceAndPath("create", "mixing"))
                    && BuiltInRegistries.RECIPE_SERIALIZER.containsKey(ResourceLocation.fromNamespaceAndPath("create", "sequenced_assembly"))
                    && BuiltInRegistries.RECIPE_SERIALIZER.containsKey(ResourceLocation.fromNamespaceAndPath("create", "filling"))
                    && BuiltInRegistries.RECIPE_SERIALIZER.containsKey(ResourceLocation.fromNamespaceAndPath("create", "deploying")));

    private static void initArsNouveau() {
        if (checkedArsNouveau || !ArsCompat.isLoaded()) {
            return;
        }
        synchronized (SourceHelper.class) {
            if (checkedArsNouveau || !ArsCompat.isLoaded()) {
                return;
            }
            try {
                Class<?> cls = Class.forName("com.hollingsworth.arsnouveau.api.source.ISourceTile",
                        false, SourceHelper.class.getClassLoader());
                getSourceMethod = cls.getMethod("getSource");
                getMaxSourceMethod = cls.getMethod("getMaxSource");
                removeSourceMethod = cls.getMethod("removeSource", int.class, boolean.class);
                addSourceMethod = cls.getMethod("addSource", int.class, boolean.class);
                canProvideMethod = cls.getMethod("canProvideSource");
                canAcceptMethod = cls.getMethod("canAcceptSource");
                sourceTileClass = cls;
            } catch (Throwable t) {
                sourceTileClass = null;
                ArsCompat.disable(t);
            }
            checkedArsNouveau = true;
        }
    }

    public static boolean arsNouveauLoaded() {
        if (!ArsCompat.isLoaded()) {
            return false;
        }
        initArsNouveau();
        return sourceTileClass != null && ArsCompat.isLoaded();
    }

    /** Whether Thaumaturge is loaded (enables Vis Condenser and Essentia Cryo-Cauldron as Source producers). */
    public static boolean thaumaturgeLoaded() {
        return ThaumaturgeCompat.isLoaded();
    }

    /** Whether Occultism is loaded (enables Prometheus Engine as a Source producer). */
    public static boolean occultismLoaded() {
        return OccultismCompat.isLoaded();
    }

    /** Whether Botania is loaded (enables Logical Mana Receiver as a Source producer). */
    public static boolean botaniaLoaded() {
        return BotaniaCompat.isLoaded();
    }

    /** Whether Neo Vitae is loaded with its expected blood fluid and Tabula Rasa item registered. */
    public static boolean neovitaeLoaded() {
        return NEOVITAE_GUARD.isAvailable();
    }

    /** Whether Create is loaded with its expected recipe serializers registered. */
    public static boolean createLoaded() {
        return CREATE_GUARD.isAvailable();
    }

    /** Whether a blood mod for the Cryo-Distillation Tower is there: Neo Vitae, or any fluid a modpack put into the tag. */
    public static boolean distillationAvailable() {
        return distillationAvailable(null);
    }

    /** Condition-aware check for blood distillation availability (reads {@link ICondition.IContext#getTag} during recipe loading). */
    public static boolean distillationAvailable(@Nullable ICondition.IContext context) {
        if (neovitaeLoaded()) {
            return true;
        }
        if (context != null && !context.getTag(ModTags.CRYO_DISTILLABLE).isEmpty()) {
            return true;
        }
        return BuiltInRegistries.FLUID.getTag(ModTags.CRYO_DISTILLABLE)
                .map(t -> t.size() > 0).orElse(false);
    }

    public static boolean arsNouveauConfigEnabled() {
        return !GolemConfig.SPEC.isLoaded() || GolemConfig.SOURCE_ARS_NOUVEAU.get();
    }

    public static boolean distillationConfigEnabled() {
        return !GolemConfig.SPEC.isLoaded() || GolemConfig.SOURCE_DISTILLATION.get();
    }

    public static boolean thaumaturgeConfigEnabled() {
        return !GolemConfig.SPEC.isLoaded() || GolemConfig.SOURCE_THAUMATURGE.get();
    }

    public static boolean occultismConfigEnabled() {
        return !GolemConfig.SPEC.isLoaded() || GolemConfig.SOURCE_OCCULTISM.get();
    }

    public static boolean botaniaConfigEnabled() {
        return !GolemConfig.SPEC.isLoaded() || GolemConfig.SOURCE_BOTANIA.get();
    }

    public static boolean cryoPumpForceOnConfig() {
        return GolemConfig.SPEC.isLoaded() && GolemConfig.CRYO_PUMP_FORCE_ON.get();
    }

    public static SourceProviderPolicy.CryoPumpMode cryoPumpConfigMode() {
        if (!GolemConfig.SPEC.isLoaded()) {
            return SourceProviderPolicy.CryoPumpMode.AUTO;
        }
        return SourceProviderPolicy.effectiveCryoPumpMode(
                GolemConfig.SOURCE_CRYO_PUMP.get(), GolemConfig.CRYO_PUMP_FORCE_ON.get());
    }

    /** Pure policy helper for Cryo-Pump activation under {@code [source_providers]}. */
    public static boolean resolveCryoPumpEnabled(
            SourceProviderPolicy.CryoPumpMode mode,
            boolean arsEnabled,
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean botaniaEnabled) {
        return SourceProviderPolicy.isCryoPumpEnabled(
                mode, arsEnabled, distillationEnabled, thaumaturgeEnabled, occultismEnabled, botaniaEnabled);
    }

    /** Pure policy helper for Cryo-Source Jar recipe/info availability. */
    public static boolean resolveCryoSourceJarEnabled(
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean botaniaEnabled,
            boolean cryoPumpEnabled) {
        return SourceProviderPolicy.isCryoSourceJarEnabled(
                false, distillationEnabled, thaumaturgeEnabled, occultismEnabled, botaniaEnabled, cryoPumpEnabled);
    }

    /** Pure policy helper for Cryo-Source Jar recipe/info availability (including Ars Nouveau siphon support). */
    public static boolean resolveCryoSourceJarEnabled(
            boolean arsEnabled,
            boolean distillationEnabled,
            boolean thaumaturgeEnabled,
            boolean occultismEnabled,
            boolean botaniaEnabled,
            boolean cryoPumpEnabled) {
        return SourceProviderPolicy.isCryoSourceJarEnabled(
                arsEnabled, distillationEnabled, thaumaturgeEnabled, occultismEnabled, botaniaEnabled, cryoPumpEnabled);
    }

    /** Whether Ars Nouveau Source Jars / ISourceTile blocks are loaded and enabled in {@code [source_providers]}. */
    public static boolean arsNouveauEnabled() {
        return arsNouveauLoaded() && arsNouveauConfigEnabled();
    }

    /** Whether Thaumaturge Source generators (Vis Condenser and Essentia Cryo-Cauldron) are loaded and enabled in config. */
    public static boolean thaumaturgeSourceEnabled() {
        return thaumaturgeLoaded() && thaumaturgeConfigEnabled();
    }

    /** Whether Occultism Source generators (Prometheus Engine) are loaded and enabled in config. */
    public static boolean occultismSourceEnabled() {
        return occultismLoaded() && occultismConfigEnabled();
    }

    /** Whether Botania Source conversion (Logical Mana Receiver) is loaded and enabled in config. */
    public static boolean botaniaSourceEnabled() {
        return botaniaLoaded() && botaniaConfigEnabled();
    }

    /** Whether Cryo-Distillation is available (Neo Vitae or distillable fluid tag) and enabled in config. */
    public static boolean distillationEnabled() {
        return distillationEnabled(null);
    }

    public static boolean distillationEnabled(@Nullable ICondition.IContext context) {
        return distillationConfigEnabled() && distillationAvailable(context);
    }

    /** Whether any enabled Source-providing magic mod (Ars Nouveau, Cryo-Distillation, Thaumaturge, Occultism, or Botania) is active. */
    public static boolean hasSourceProviderMod() {
        return hasSourceProviderMod(null);
    }

    public static boolean hasSourceProviderMod(@Nullable ICondition.IContext context) {
        return arsNouveauEnabled() || distillationEnabled(context) || thaumaturgeSourceEnabled()
                || occultismSourceEnabled() || botaniaSourceEnabled();
    }

    /** Whether the standalone Cryo-Pump is enabled under the current {@code [source_providers]} config and installed mods. */
    public static boolean cryoPumpEnabled() {
        return cryoPumpEnabled(null);
    }

    public static boolean cryoPumpEnabled(@Nullable ICondition.IContext context) {
        return resolveCryoPumpEnabled(cryoPumpConfigMode(),
                arsNouveauEnabled(), distillationEnabled(context), thaumaturgeSourceEnabled(),
                occultismSourceEnabled(), botaniaSourceEnabled());
    }

    /** Whether Cryo-Source Jars have at least one enabled producer or Ars Nouveau Source siphon source. */
    public static boolean cryoSourceJarEnabled() {
        return cryoSourceJarEnabled(null);
    }

    public static boolean cryoSourceJarEnabled(@Nullable ICondition.IContext context) {
        return resolveCryoSourceJarEnabled(
                arsNouveauEnabled(), distillationEnabled(context), thaumaturgeSourceEnabled(), occultismSourceEnabled(),
                botaniaSourceEnabled(), cryoPumpEnabled(context));
    }

    /** Whether any mod providing copper golems (Copper Age Backport, Friends & Foes, or a modpack entity/tag) is present. */
    public static boolean hasCopperGolemMod() {
        return hasCopperGolemMod(null);
    }

    /** Condition-aware check for copper golem mods (uses {@link ICondition.IContext#getTag} during recipe loading when provided). */
    public static boolean hasCopperGolemMod(@Nullable ICondition.IContext context) {
        for (ResourceLocation key : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (key.getPath().contains("copper_golem")) {
                return true;
            }
        }
        if (context != null && !context.getTag(ModTags.COPPER_GOLEMS).isEmpty()) {
            return true;
        }
        return BuiltInRegistries.ENTITY_TYPE.getTag(ModTags.COPPER_GOLEMS)
                .map(t -> t.size() > 0).orElse(false);
    }

    /**
     * Whether Source has to be paid. Controlled solely by {@link GolemConfig#REQUIRE_SOURCE}: the network and
     * Mana Saturator always require Source when enabled (supplied by Ars Nouveau, Neo Vitae, Thaumaturge,
     * or the built-in Cryo-Pump when no magic mod is installed).
     */
    public static boolean sourceRequired() {
        return GolemConfig.REQUIRE_SOURCE.get();
    }

    /** A Source supplier connected to the network. */
    public interface Supplier {
        boolean infinite();

        int available();

        /** Takes up to amount, returns what was taken. */
        int drain(int amount);

        /** Pours up to amount Source into this supplier if it accepts Source (jars). */
        default int fill(int amount, boolean simulate) {
            return 0;
        }

        /** Collects the underlying leaf suppliers (flattening pass-throughs such as Cryo-Diodes) for deduplication. */
        default void collectLeafSuppliers(Set<Supplier> out) {
            out.add(this);
        }

        /** Drains up to amount from leaf suppliers not yet in {@code seen}, recording each drained leaf in {@code seen}. */
        default int drainUnique(int amount, Set<Supplier> seen) {
            return seen.add(this) ? drain(amount) : 0;
        }
    }

    private static final class InfiniteSupplier implements Supplier {
        @Override
        public boolean infinite() {
            return true;
        }

        @Override
        public int available() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int drain(int amount) {
            return amount;
        }
    }

    private static final InfiniteSupplier INFINITE = new InfiniteSupplier();

    private static final class ArsSupplier implements Supplier {
        private final BlockEntity be;

        private ArsSupplier(BlockEntity be) {
            this.be = be;
        }

        @Override
        public boolean infinite() {
            return false;
        }

        @Override
        public int available() {
            if (!arsNouveauConfigEnabled() || be.isRemoved()) {
                return 0;
            }
            try {
                if (!(boolean) canProvideMethod.invoke(be)) {
                    return 0;
                }
                if (overridesRemoveSource(be.getClass())) {
                    return Math.max(0, (int) removeSourceMethod.invoke(be, Integer.MAX_VALUE, true));
                }
                return Math.max(0, (int) getSourceMethod.invoke(be));
            } catch (Throwable t) {
                return 0;
            }
        }

        @Override
        public int drain(int amount) {
            if (!arsNouveauConfigEnabled() || be.isRemoved() || amount <= 0) {
                return 0;
            }
            int take = Math.min(amount, available());
            if (take <= 0) {
                return 0;
            }
            try {
                if (overridesRemoveSource(be.getClass())) {
                    return Math.max(0, Math.min(take, (int) removeSourceMethod.invoke(be, take, false)));
                }
                int before = (int) getSourceMethod.invoke(be);
                removeSourceMethod.invoke(be, take, false);
                int after = (int) getSourceMethod.invoke(be);
                return Math.max(0, Math.min(take, before - after));
            } catch (Throwable t) {
                return 0;
            }
        }

        @Override
        public int fill(int amount, boolean simulate) {
            if (amount <= 0 || be.isRemoved() || be.getLevel() == null) {
                return 0;
            }
            return fillAt(be.getLevel(), be.getBlockPos(), amount, simulate);
        }

        @Override
        public boolean equals(Object o) {
            return this == o || (o instanceof ArsSupplier other && be == other.be);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(be);
        }
    }

    /** Whether {@code be} is an active external Ars Nouveau {@code ISourceTile} (for pipe docking and jar siphoning). */
    public static boolean isArsSourceTile(@Nullable BlockEntity be) {
        if (be == null || be.isRemoved()
                || be instanceof CryoJarBlockEntity
                || be instanceof CreativeSourceJarBlockEntity
                || be instanceof EternalFrostResonatorBlockEntity
                || !arsNouveauEnabled()) {
            return false;
        }
        initArsNouveau();
        return sourceTileClass != null && sourceTileClass.isInstance(be);
    }

    /**
     * Siphons up to {@code maxAmount} Source into a {@code width x 2 x width} Cryo-Source Jar / Giga Jar / Reactor
     * rooted at {@code origin} from touching Ars Nouveau {@code ISourceTile} blocks, plus (when {@code includeNetworks}
     * is true, i.e. Giga Jar and Antigravity Reactor) Ars Nouveau leaf suppliers on open {@link GolemNetwork}s touching it.
     */
    public static int siphonArsSourceForJar(Level level, BlockPos origin, int width, boolean includeNetworks, int maxAmount) {
        if (maxAmount <= 0 || !arsNouveauEnabled()) {
            return 0;
        }
        initArsNouveau();
        if (sourceTileClass == null) {
            return 0;
        }
        return siphonExternalSourceForJar(level, origin, width, includeNetworks, maxAmount,
                be -> isArsSourceTile(be) ? new ArsSupplier(be) : null,
                leaf -> leaf instanceof ArsSupplier);
    }

    /** Testable geometric + network siphon helper for {@link CryoJarBlockEntity}. */
    public static int siphonExternalSourceForJar(
            Level level, BlockPos origin, int width, boolean includeNetworks, int maxAmount,
            java.util.function.Function<BlockEntity, Supplier> adjacentAdapter,
            java.util.function.Predicate<Supplier> networkLeafFilter) {
        if (maxAmount <= 0 || width <= 0) {
            return 0;
        }
        int minX = origin.getX(), maxX = minX + width - 1;
        int minY = origin.getY(), maxY = minY + 1;
        int minZ = origin.getZ(), maxZ = minZ + width - 1;
        Set<Supplier> seen = new HashSet<>();
        List<BlockPos> region = includeNetworks ? new ArrayList<>(width * width * 2) : null;
        int taken = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    if (region != null) {
                        region.add(cell);
                    }
                    if (taken >= maxAmount) {
                        continue;
                    }
                    for (Direction d : DIRECTIONS) {
                        BlockPos np = cell.relative(d);
                        int nx = np.getX(), ny = np.getY(), nz = np.getZ();
                        if (nx >= minX && nx <= maxX && ny >= minY && ny <= maxY && nz >= minZ && nz <= maxZ) {
                            continue;
                        }
                        if (!level.isLoaded(np)) {
                            continue;
                        }
                        BlockEntity be = level.getBlockEntity(np);
                        if (be == null || be instanceof CryoJarBlockEntity || be instanceof CreativeSourceJarBlockEntity
                                || be instanceof EternalFrostResonatorBlockEntity) {
                            continue;
                        }
                        Supplier ext = adjacentAdapter.apply(be);
                        if (ext != null && !ext.infinite() && seen.add(ext)) {
                            taken += ext.drain(maxAmount - taken);
                            if (taken >= maxAmount) {
                                break;
                            }
                        }
                    }
                }
            }
        }
        if (includeNetworks && taken < maxAmount && region != null) {
            Set<GolemNetwork> nets = adjacentNetworks(level, region);
            if (!nets.isEmpty()) {
                Set<Supplier> leaves = new LinkedHashSet<>();
                for (GolemNetwork net : nets) {
                    for (Supplier s : net.sources()) {
                        s.collectLeafSuppliers(leaves);
                    }
                }
                for (Supplier leaf : leaves) {
                    if (taken >= maxAmount) {
                        break;
                    }
                    if (leaf != null && !leaf.infinite() && !(leaf instanceof CryoJarBlockEntity)
                            && networkLeafFilter.test(leaf) && seen.add(leaf)) {
                        taken += leaf.drain(maxAmount - taken);
                    }
                }
            }
        }
        return taken;
    }

    /**
     * Returns the Source supplier if the block entity is one. The Eternal Frost Resonator does not count as a supplier:
     * it does not feed the network but powers Portable Chronometers remotely (see {@link GolemNetwork#hasResonator()}).
     */
    public static Supplier asSupplier(BlockEntity be) {
        if (be instanceof CreativeSourceJarBlockEntity) {
            return INFINITE;
        }
        if (be instanceof CryoJarBlockEntity jar) {
            return jar.owner();
        }
        if (be instanceof EternalFrostResonatorBlockEntity) {
            return null;
        }
        if (arsNouveauEnabled()) {
            initArsNouveau();
            if (sourceTileClass != null && sourceTileClass.isInstance(be)) {
                return new ArsSupplier(be);
            }
        }
        return null;
    }

    /**
     * Takes up to amount Source from the suppliers adjacent to the area (the set of machine positions): the area positions themselves are skipped.
     * An unlimited supplier gives everything requested.
     */
    public static int drainAround(Level level, Collection<BlockPos> region, int amount) {
        Set<BlockPos> inside = region.size() <= 1 ? null : new HashSet<>(region);
        Set<BlockEntity> seen = new HashSet<>();
        int taken = 0;
        for (BlockPos cell : region) {
            for (Direction dir : DIRECTIONS) {
                BlockPos p = cell.relative(dir);
                if ((inside != null && inside.contains(p)) || !level.isLoaded(p)) {
                    continue;
                }
                BlockEntity be = level.getBlockEntity(p);
                if (be == null || !seen.add(owner(be))) {
                    continue;
                }
                Supplier s = asSupplier(be);
                if (s == null) {
                    continue;
                }
                if (s.infinite()) {
                    return amount;
                }
                taken += s.drain(amount - taken);
                if (taken >= amount) {
                    return taken;
                }
            }
        }
        return taken;
    }

    /**
     * The entity that really holds a supplier's Source: for the upper half of a Cryo-Source Jar its lower half, otherwise the entity
     * itself. The network counts every supplier once by it (a jar touching it with both halves is one jar).
     */
    public static BlockEntity owner(BlockEntity be) {
        if (be instanceof CryoJarBlockEntity jar) {
            BlockEntity o = jar.owner();
            return o == null ? be : o;
        }
        return be;
    }

    /** Pours Source into the jar at p (a Cryo-Source Jar or an Ars Nouveau one); simulate only says how much would go in. */
    private static int fillAt(Level level, BlockPos p, int amount, boolean simulate) {
        if (amount <= 0 || !level.isLoaded(p)) {
            return 0;
        }
        BlockEntity be = level.getBlockEntity(p);
        if (be instanceof CryoJarBlockEntity jar) {
            return jar.fill(amount, simulate);
        }
        if (!arsNouveauEnabled()) {
            return 0;
        }
        initArsNouveau();
        if (be == null || be.isRemoved() || sourceTileClass == null || !sourceTileClass.isInstance(be)) {
            return 0;
        }
        try {
            if (!(boolean) canAcceptMethod.invoke(be)) {
                return 0;
            }
            if (overridesAddSource(be.getClass())) {
                return Math.max(0, Math.min(amount, (int) addSourceMethod.invoke(be, amount, simulate)));
            }
            int max = (int) getMaxSourceMethod.invoke(be);
            int before = (int) getSourceMethod.invoke(be);
            int add = Math.max(0, Math.min(amount, max - before));
            if (add <= 0 || simulate) {
                return add;
            }
            addSourceMethod.invoke(be, add, false);
            int after = (int) getSourceMethod.invoke(be);
            return Math.max(0, Math.min(add, after - before));
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** Pours Source into the jars beside a block (generators). Returns how much was poured. */
    public static int pushSourceToNeighbours(Level level, BlockPos pos, int amount) {
        return fillAround(level, List.of(pos), amount, false);
    }

    /**
     * Pours up to amount Source into the jars touching a machine (its blocks are skipped); a jar touched with both halves or from
     * several blocks is counted once. Returns how much went in; simulate: how much would.
     */
    public static int fillAround(Level level, Collection<BlockPos> region, int amount, boolean simulate) {
        Set<BlockPos> inside = region.size() <= 1 ? null : new HashSet<>(region);
        Set<BlockEntity> seen = new HashSet<>();
        int left = amount;
        for (BlockPos cell : region) {
            for (Direction dir : DIRECTIONS) {
                if (left <= 0) {
                    return amount - left;
                }
                BlockPos p = cell.relative(dir);
                if ((inside != null && inside.contains(p)) || !level.isLoaded(p)) {
                    continue;
                }
                BlockEntity be = level.getBlockEntity(p);
                if (be == null || !seen.add(owner(be))) {
                    continue;
                }
                left -= fillAt(level, p, left, simulate);
            }
        }
        return amount - left;
    }

    /**
     * Takes up to amount Source from suppliers touching region OR connected through open Snow Pipes / networks.
     * Drains adjacent jars first, then applies active Giga Jar network discount when draining a powered network,
     * falling back to direct network Source suppliers so unpowered pipe runs work without an Atlas Core.
     */
    public static int drainAroundAndNetworks(Level level, Collection<BlockPos> region, int amount) {
        if (amount <= 0) {
            return 0;
        }
        int taken = drainAround(level, region, amount);
        if (taken >= amount) {
            return taken;
        }
        Set<GolemNetwork> nets = adjacentNetworks(level, region);
        if (nets.isEmpty()) {
            return taken;
        }
        Set<Supplier> visited = new LinkedHashSet<>();
        for (GolemNetwork net : nets) {
            if (taken >= amount) {
                return taken;
            }
            if (net.hasInfiniteSource()) {
                return amount;
            }
            if (net.hasCore() && net.isOnline() && net.sourceDiscountPercent() > 0 && net.consumeSource(amount - taken)) {
                return amount;
            }
            for (Supplier s : net.sources()) {
                if (taken >= amount) {
                    return taken;
                }
                taken += s.drainUnique(amount - taken, visited);
            }
        }
        return taken;
    }

    /**
     * Pours up to amount Source into jars touching region AND networked jars (joined multiblock jars first,
     * then single Cryo-Source Jars and Ars Nouveau jars) on every open Snow Pipe / network touching region.
     * Each jar owner is filled at most once.
     */
    public static int fillAroundAndNetworks(Level level, Collection<BlockPos> region, int amount, boolean simulate) {
        if (amount <= 0) {
            return 0;
        }
        int put = fillAround(level, region, amount, simulate);
        if (put >= amount) {
            return put;
        }
        Set<GolemNetwork> nets = adjacentNetworks(level, region);
        if (nets.isEmpty()) {
            return put;
        }
        return put + fillNetworkTargets(level, region, nets, amount - put, simulate);
    }

    /**
     * Pours up to amount Source into jars directly touching region AND networked jars reached strictly through
     * an open {@link GolemNode} directly below {@code lowerPos} (linking {@link Direction#UP} into {@code lowerPos}).
     * Side and top pipes are ignored; each jar owner is filled at most once.
     */
    public static int fillAroundAndBottomNetwork(Level level, Collection<BlockPos> region, BlockPos lowerPos, int amount, boolean simulate) {
        if (amount <= 0) {
            return 0;
        }
        int put = fillAround(level, region, amount, simulate);
        if (put >= amount) {
            return put;
        }
        BlockPos below = lowerPos.below();
        if (!level.isLoaded(below)) {
            return put;
        }
        BlockState belowState = level.getBlockState(below);
        if (!(belowState.getBlock() instanceof GolemNode n)) {
            return put;
        }
        if (belowState.getBlock() instanceof SnowPipeBlock) {
            if (PipeBlockEntity.plugged(level, below, Direction.UP)) {
                return put;
            }
        } else if (!n.canLink(belowState, level.getBlockState(lowerPos), Direction.UP)) {
            return put;
        }
        GolemNetwork net = GolemNetwork.get(level, below);
        return put + fillNetworkTargets(level, region, Collections.singleton(net), amount - put, simulate);
    }

    private static int fillNetworkTargets(Level level, Collection<BlockPos> region, Set<GolemNetwork> nets, int left, boolean simulate) {
        if (left <= 0 || nets.isEmpty()) {
            return 0;
        }
        Set<BlockPos> inside = region.size() <= 1 ? null : new HashSet<>(region);
        Set<Object> nearOwners = collectAdjacentOwners(level, region, inside);
        List<Supplier> joinedTargets = null;
        List<Supplier> otherTargets = null;
        Set<Object> seenFar = new HashSet<>();
        for (GolemNetwork net : nets) {
            for (CryoJarBlockEntity jar : net.joinedJars()) {
                CryoJarBlockEntity owner = jar.owner();
                if (owner != null && !nearOwners.contains(owner) && seenFar.add(owner)) {
                    if (joinedTargets == null) {
                        joinedTargets = new ArrayList<>();
                    }
                    joinedTargets.add(owner);
                }
            }
            for (Supplier s : net.sources()) {
                Object key = s instanceof BlockEntity be ? owner(be) : s;
                if (!nearOwners.contains(key) && seenFar.add(key)) {
                    if (otherTargets == null) {
                        otherTargets = new ArrayList<>();
                    }
                    otherTargets.add(s);
                }
            }
        }
        int put = fillTargets(joinedTargets, left, simulate);
        put += fillTargets(otherTargets, left - put, simulate);
        return put;
    }

    private static int fillTargets(@Nullable List<Supplier> targets, int left, boolean simulate) {
        if (targets == null || left <= 0) {
            return 0;
        }
        int put = 0;
        for (Supplier target : targets) {
            if (put >= left) {
                break;
            }
            put += target.fill(left - put, simulate);
        }
        return put;
    }

    private static Set<GolemNetwork> adjacentNetworks(Level level, Collection<BlockPos> region) {
        Set<BlockPos> inside = region.size() <= 1 ? null : new HashSet<>(region);
        Set<GolemNetwork> nets = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos cell : region) {
            for (Direction d : DIRECTIONS) {
                BlockPos p = cell.relative(d);
                if ((inside != null && inside.contains(p)) || !level.isLoaded(p)) {
                    continue;
                }
                BlockState state = level.getBlockState(p);
                if (!(state.getBlock() instanceof GolemNode)) {
                    continue;
                }
                if (state.getBlock() instanceof SnowPipeBlock && PipeBlockEntity.plugged(level, p, d.getOpposite())) {
                    continue;
                }
                nets.add(GolemNetwork.get(level, p));
            }
        }
        return nets;
    }

    private static Set<Object> collectAdjacentOwners(Level level, Collection<BlockPos> region, Set<BlockPos> inside) {
        Set<Object> near = new HashSet<>();
        for (BlockPos cell : region) {
            for (Direction d : DIRECTIONS) {
                BlockPos p = cell.relative(d);
                if ((inside == null || !inside.contains(p)) && level.isLoaded(p)) {
                    BlockEntity be = level.getBlockEntity(p);
                    if (be != null) {
                        near.add(owner(be));
                    }
                }
            }
        }
        return near;
    }
}
