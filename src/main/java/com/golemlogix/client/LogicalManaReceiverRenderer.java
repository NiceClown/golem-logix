package com.golemlogix.client;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.LegacyBer;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.BRASS;
import static com.golemlogix.client.MachineParts.COPPER;
import static com.golemlogix.client.MachineParts.DARK;
import static com.golemlogix.client.MachineParts.FRAME;
import static com.golemlogix.client.MachineParts.ICE;
import static com.golemlogix.client.MachineParts.LIGHT_BRASS;
import static com.golemlogix.client.MachineParts.WHITE;
import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.mcBlock;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.quad;
import static com.golemlogix.client.render.PixelMesh.scaledRgb;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Concept 4 Logical Mana Receiver dynamic renderer (static Livingrock basin &amp; livingwood trellis arch come from JSON):
 * <ul>
 *   <li>Swirling cyan Cryo-Mana vortex inside the basin + live front brass manometer needle.</li>
 *   <li>Pulsing emerald-to-cyan Mana droplets descending from the upside-down purple Hopperhock.</li>
 *   <li>Always-visible hovering spinning 3D icy Winter Rune snowflake centered at {@code (8.0, 23.0, 8.0) px}
 *       (exact visual center of an attached Botania Mana Spark).</li>
 *   <li>Miniature Antigravity-Reactor-style counter-rotating brass &amp; runic orbital gimbal rings centered around
 *       the snowflake whenever {@link LogicalManaReceiverBlockEntity#hasAttachedSpark()} is {@code true}.</li>
 *   <li>Two miniature leaf-druid-caped Copper Golems perched on opposite basin corners stirring the pool.</li>
 *   <li>Dynamic overhead brass-and-ice connector pipe auto-docking into adjacent {@code Cryo-Source Jars}.</li>
 * </ul>
 */
public class LogicalManaReceiverRenderer extends LegacyBer<LogicalManaReceiverBlockEntity> {
    private static final Identifier CRYO_POOL_TEX = modBlock("mana_receiver_cryo_pool");
    private static final Identifier WINTER_RUNE_TEX = modBlock("mana_receiver_winter_rune");
    private static final Identifier CORE_JEWEL_TEX = modBlock("mana_receiver_core_jewel");
    private static final Identifier DRUID_CAPE_TEX = modBlock("mana_receiver_druid_cape");
    private static final Identifier LIVINGWOOD_TEX = modBlock("mana_receiver_livingwood");
    private static final Identifier GLOW_TEX = mcBlock("white_concrete");

    /** Exact visual Spark center confirmed from Botania 457-SNAPSHOT BaseSparkRenderer (baseY + 1.4375 = 23.0 px). */
    public static final float SNOWFLAKE_CENTER_Y = 23.0f;

    private static final float DIAL_CENTER_X = 8.0f;
    private static final float DIAL_CENTER_Y = 8.8f;
    private static final float DIAL_Z = 0.34f;

    private static final float GOLEM_SCALE = 0.25f;
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f GOLEM_POS_A = new Vector3f(1.55f * PIXEL, 16.0f * PIXEL, 1.55f * PIXEL);
    private static final Vector3f GOLEM_POS_B = new Vector3f(14.45f * PIXEL, 16.0f * PIXEL, 14.45f * PIXEL);
    private static final Vector3f SCRATCH_FWD = new Vector3f();

    private static final double CREW_SIGHT_SQ = 36.0 * 36.0;
    private static final double DETAIL_SIGHT_SQ = 48.0 * 48.0;
    private static final BlockPos.MutableBlockPos JAR_PROBE = new BlockPos.MutableBlockPos();

    private record Meshes(int atlasEpoch,
                          BerBuffers.Baked outerGimbal,
                          BerBuffers.Baked outerRunes,
                          BerBuffers.Baked midGimbal,
                          BerBuffers.Baked innerGimbal) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            // Outer gimbal radius 3.95 + width/2 0.20 = 4.15 px <= 4.3 px around Y=23.0 -> well clear above liquid surface!
            meshes = new Meshes(epoch,
                    BerBuffers.bake((vc, pose) -> bakeRing(vc, pose, 3.95f, 0.40f, 0.36f, 24, FRAME, WHITE)),
                    BerBuffers.bake((vc, pose) -> bakeRuneRing(vc, pose, 3.95f, 0.42f, 24)),
                    BerBuffers.bake((vc, pose) -> {
                        bakeRing(vc, pose, 3.30f, 0.34f, 0.32f, 20, BRASS, LIGHT_BRASS);
                        bakeTeeth(vc, pose, 12, 2.90f, 3.16f, 0.16f, 0.18f, BRASS, LIGHT_BRASS);
                    }),
                    BerBuffers.bake((vc, pose) -> bakeRing(vc, pose, 2.65f, 0.28f, 0.26f, 16, COPPER, WHITE)));
        }
        return meshes;
    }

    public LogicalManaReceiverRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    @Override
    public boolean shouldRender(LogicalManaReceiverBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(LogicalManaReceiverBlock.FACING)
                || !state.hasProperty(LogicalManaReceiverBlock.HALF)
                || state.getValue(LogicalManaReceiverBlock.HALF) != DoubleBlockHalf.LOWER) {
            return false;
        }
        return super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(LogicalManaReceiverBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 0.6, p.getY(), p.getZ() - 0.6, p.getX() + 1.6, p.getY() + 2.4, p.getZ() + 1.6);
    }

    @Override
    public void render(LogicalManaReceiverBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(LogicalManaReceiverBlock.FACING)
                || !state.hasProperty(LogicalManaReceiverBlock.HALF)
                || state.getValue(LogicalManaReceiverBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }

        BlockPos pos = be.getBlockPos();
        Direction facing = state.getValue(LogicalManaReceiverBlock.FACING);
        int lightLow = MachineParts.frontLight(level, pos, facing);
        int lightMid = LevelRenderer.getLightCoords(level, pos.above());
        int lightTop = LevelRenderer.getLightCoords(level, pos.above(2));

        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        float manaFill = Mth.lerp(partialTick, be.manaFillPrev, be.manaFill);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 67L)) % 72000L) + partialTick;
        boolean working = be.clientWorking || work > 0.15f;
        boolean receiving = be.clientReceiving;
        boolean hasSpark = be.hasAttachedSpark();

        double distSq = MachineParts.cameraDistSq(pose, 0.5f, 1.1f, 0.5f);
        boolean showCrew = distSq < CREW_SIGHT_SQ;
        boolean showDetail = distSq < DETAIL_SIGHT_SQ;

        RenderType solid = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer vc = buffers.getBuffer(solid);

        // World-aligned overhead brass-and-ice pipe connecting to any adjacent Cryo-Source Jar
        renderJarPipes(vc, pose.last(), level, pos, lightTop, working);

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        // 1. Swirling cyan Cryo-Mana basin vortex surface
        renderPoolVortex(buffers, pose, manaFill, time, working, lightLow);

        // 2. Front brass manometer needle sweeping with Mana buffer fill
        if (showDetail) {
            renderDialNeedle(vc, pose, manaFill, lightLow);
        }

        // 3. Emerald-to-cyan Mana droplets descending from the upside-down Hopperhock
        if (showDetail && (working || receiving || hasSpark)) {
            renderHopperhockDroplets(vc, p, time, hasSpark || receiving);
        }

        // 4. Always-visible hovering spinning 3D Winter Rune snowflake centered at (8.0, 23.0, 8.0) px
        renderWinterSnowflake(buffers, pose, time, working || hasSpark, hasSpark);

        // 5. Antigravity-Reactor-style orbital gimbal rings around the snowflake whenever a Spark is attached
        if (hasSpark) {
            renderSparkOrbitalGimbals(pose, buffers, meshes(), solid, lightMid, time, working);
        }

        // 6. Two miniature druid-caped Copper Golems perched on opposite basin corners stirring the pool
        if (showCrew) {
            renderDruidGolems(pose, buffers, lightMid, phase, time, working);
        }

        pose.popPose();
    }

    private static void renderPoolVortex(MultiBufferSource buffers, PoseStack pose, float manaFill, float time,
                                         boolean working, int light) {
        TextureAtlasSprite pool = sprite(CRYO_POOL_TEX);
        // Single stationary wall-to-wall square quad ([2.0..14.0] x [2.0..14.0]) animated by 20-frame .mcmeta sprite strip
        // — vertices are NEVER rotated in 3D, so there are zero rotating square corners or edges!
        float y = 14.6f + 0.50f * Mth.clamp(manaFill, 0f, 1f);
        int poolLight = (working || manaFill > 0.01f) ? LightCoordsUtil.FULL_BRIGHT : light;
        float pulse = working ? (0.90f + 0.10f * Mth.sin(time * 0.14f)) : (0.82f + 0.16f * manaFill);
        int tint = scaledRgb(0xFFFFFF, pulse);

        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose bp = pose.last();
        quad(vc, bp, 2.0f, y, 14.0f, 14.0f, y, 14.0f, 14.0f, y, 2.0f, 2.0f, y, 2.0f,
                pool.getU0(), pool.getV0(), pool.getU1(), pool.getV1(), tint, poolLight, 0f, 1f, 0f);
    }

    private static void renderDialNeedle(VertexConsumer vc, PoseStack pose, float manaFill, int light) {
        // Needle sweeps from -120 deg (empty) to +120 deg (full) around front dial center
        float angleDeg = Mth.lerp(Mth.clamp(manaFill, 0f, 1f), 120f, -120f);
        pose.pushPose();
        pose.translate(DIAL_CENTER_X * PIXEL, DIAL_CENTER_Y * PIXEL, DIAL_Z * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(angleDeg));
        PoseStack.Pose np = pose.last();
        // Crimson indicator hand + brass center cap sized for the crisp 12x12 pixel-art manometer dial
        box(vc, np, -0.18f, -0.30f, -0.14f, 0.18f, 1.85f, 0.04f, GLOW_TEX, 0xFFC82E24, light);
        box(vc, np, -0.36f, -0.36f, -0.20f, 0.36f, 0.36f, 0.06f, BRASS, LIGHT_BRASS, light);
        pose.popPose();
    }

    private static void renderHopperhockDroplets(VertexConsumer vc, PoseStack.Pose p, float time, boolean activeIntake) {
        TextureAtlasSprite glow = sprite(GLOW_TEX);
        int count = activeIntake ? 6 : 4;
        for (int i = 0; i < count; i++) {
            float u = (time * 0.032f + i / (float) count) % 1.0f;
            float y = Mth.lerp(u, 28.4f, 14.5f);
            float a = time * 0.07f + i * 2.1f;
            float spread = 0.55f * Mth.sin(u * Mth.PI);
            float x = 8.0f + Mth.cos(a) * spread;
            float z = 8.0f + Mth.sin(a) * spread;
            // Gradient from Botania emerald green (#38F268) at Hopperhock petals down to Cryo cyan (#4CEEFF) near basin
            int r = (int) Mth.lerp(u, 0x38, 0x4C);
            int g = (int) Mth.lerp(u, 0xF2, 0xEE);
            int b = (int) Mth.lerp(u, 0x68, 0xFF);
            int col = 0xFF000000 | (r << 16) | (g << 8) | b;
            float sz = 0.28f + 0.10f * (1f - Math.abs(u - 0.5f) * 2f);
            box(vc, p, x - sz, y - sz, z - sz, x + sz, y + sz, z + sz, glow, col, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    private static void renderWinterSnowflake(MultiBufferSource buffers, PoseStack pose, float time,
                                              boolean energized, boolean hasSpark) {
        TextureAtlasSprite rune = sprite(WINTER_RUNE_TEX);
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        // Lock dead-center at Y=23.0 px when a Spark is attached so Spark sits inside snowflake with 0.0 px offset
        float bob = hasSpark ? 0f : 0.28f * Mth.sin(time * 0.09f);
        float spin = time * (energized ? 2.4f : 1.0f);
        float half = 2.50f;
        int col = energized ? 0xFFE8FCFF : 0xFFC8F0FF;

        pose.pushPose();
        pose.translate(8.0f * PIXEL, (SNOWFLAKE_CENTER_Y + bob) * PIXEL, 8.0f * PIXEL);

        // Three intersecting vertical hollow-centered snowflake planes (0, 60, 120 deg)
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            if (i > 0) {
                pose.mulPose(Axis.YP.rotationDegrees(i * 60f));
            }
            PoseStack.Pose sp = pose.last();
            quad(vc, sp, -half, -half, 0f, half, -half, 0f, half, half, 0f, -half, half, 0f,
                    rune.getU0(), rune.getV0(), rune.getU1(), rune.getV1(), col, LightCoordsUtil.FULL_BRIGHT, 0f, 0f, 1f);
            quad(vc, sp, half, -half, 0f, -half, -half, 0f, -half, half, 0f, half, half, 0f,
                    rune.getU0(), rune.getV0(), rune.getU1(), rune.getV1(), col, LightCoordsUtil.FULL_BRIGHT, 0f, 0f, -1f);
            pose.popPose();
        }
        pose.popPose();

        // When NO Spark is attached: render a textured pixel-art faceted Cryo-Mana Core Jewel inside the hollow snowflake core.
        // When a Mana Spark IS attached: skip the inner jewel completely so ONLY the Botania Mana Spark sits inside!
        if (!hasSpark) {
            renderCoreJewel(vc, pose, time, energized);
        }
        pose.popPose();
    }

    /** Fullbright textured faceted Cryo-Mana Core Jewel rendered inside the hollow snowflake aperture when no Spark is attached. */
    private static void renderCoreJewel(VertexConsumer vc, PoseStack pose, float time, boolean energized) {
        TextureAtlasSprite jewel = sprite(CORE_JEWEL_TEX);
        float u0 = jewel.getU0(), v0 = jewel.getV0(), u1 = jewel.getU1(), v1 = jewel.getV1();
        float h = 0.86f;
        float pulse = energized ? (0.94f + 0.06f * Mth.sin(time * 0.16f)) : 0.90f;
        int colTop = scaledRgb(0xFFFFFF, pulse);
        int colSide = scaledRgb(0xE8FAFF, pulse);
        int colBot = scaledRgb(0xC8EEFF, pulse);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-time * 1.45f));
        pose.mulPose(Axis.XP.rotationDegrees(35.264f));
        pose.mulPose(Axis.ZP.rotationDegrees(45f));
        PoseStack.Pose jp = pose.last();

        // 6 fully UV-mapped faceted crystal faces using uniform upward normal so facets stay luminous without grey shading
        quad(vc, jp, -h, -h, h, h, -h, h, h, h, h, -h, h, h, u0, v0, u1, v1, colSide, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
        quad(vc, jp, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, u0, v0, u1, v1, colSide, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
        quad(vc, jp, h, -h, h, h, -h, -h, h, h, -h, h, h, h, u0, v0, u1, v1, colTop, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
        quad(vc, jp, -h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, u0, v0, u1, v1, colBot, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
        quad(vc, jp, -h, h, h, h, h, h, h, h, -h, -h, h, -h, u0, v0, u1, v1, colTop, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
        quad(vc, jp, -h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, u0, v0, u1, v1, colBot, LightCoordsUtil.FULL_BRIGHT, 0f, 1f, 0f);
        pose.popPose();
    }

    private static void renderSparkOrbitalGimbals(PoseStack pose, MultiBufferSource buffers, Meshes baked,
                                                  RenderType solid, int light, float time, boolean working) {
        float spin = time * (working ? 1.45f : 0.75f);
        int runeCol = MachineParts.cyanRuneColor(time, true);

        pose.pushPose();
        pose.translate(8.0f * PIXEL, SNOWFLAKE_CENTER_Y * PIXEL, 8.0f * PIXEL);

        // Outer vertical frame ring + glowing cyan rune band
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(spin * 1.15f));
        baked.outerGimbal().draw(buffers, solid, pose.last(), light, 0);
        baked.outerRunes().draw(buffers, solid, pose.last(), LightCoordsUtil.FULL_BRIGHT, runeCol);

        // Middle horizontal toothed brass gimbal ring counter-tilting
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.mulPose(Axis.ZP.rotationDegrees(-spin * 1.35f));
        baked.midGimbal().draw(buffers, solid, pose.last(), light, 0);

        // Inner tumbling copper gimbal ring
        pose.mulPose(Axis.XP.rotationDegrees(spin * 1.95f + 35f));
        baked.innerGimbal().draw(buffers, solid, pose.last(), light, 0);
        pose.popPose();

        pose.popPose();
    }

    private static void renderDruidGolems(PoseStack pose, MultiBufferSource buffers, int light,
                                          float phase, float time, boolean working) {
        renderStirringGolem(pose, buffers, light, GOLEM_POS_A, phase, time, 0f, working, 0);
        renderStirringGolem(pose, buffers, light, GOLEM_POS_B, phase, time, Mth.PI, working, 1);
    }

    private static void renderStirringGolem(PoseStack pose, MultiBufferSource buffers, int light,
                                            Vector3f pos, float phase, float time, float offset,
                                            boolean working, int variant) {
        // Face inward toward basin center (8, 14.5, 8)
        SCRATCH_FWD.set(8.0f * PIXEL - pos.x, 0f, 8.0f * PIXEL - pos.z).normalize();
        float stir = Mth.sin(phase * 1.25f + offset);
        float sway = Mth.cos(phase * 1.25f + offset);
        float bow = 0.24f + (working ? 0.06f * stir : 0.02f);
        float armX = -0.95f + 0.16f * stir;
        float armZ = 0.18f + 0.08f * sway;
        float headYaw = 0.14f * sway;

        java.util.function.Consumer<PoseStack> paddle = hp -> renderStirringOar(hp, buffers, light);
        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                armX, armZ, armX, -armZ, headYaw, paddle, null);
        CopperGolemPuppet.render(pose, buffers, light, pos, SCRATCH_FWD, UP, GOLEM_SCALE,
                new CopperGolemPuppet.Anim(time * 0.08f + offset, false, false, bow), variant, null, arms);

        // Green leaf-druid cape draped behind the miniature Copper Golem's shoulders
        renderDruidCape(pose, buffers, light, pos, SCRATCH_FWD, bow, stir);
    }

    private static void renderStirringOar(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(42f));
        PoseStack.Pose p = pose.last();
        // Livingwood handle + brass ferrule + dipped oar blade
        box(vc, p, -0.45f, -0.45f, -1.6f, 0.45f, 0.45f, 9.2f, LIVINGWOOD_TEX, WHITE, light);
        box(vc, p, -0.60f, -0.60f, 3.8f, 0.60f, 0.60f, 4.7f, BRASS, LIGHT_BRASS, light);
        box(vc, p, -1.15f, -0.35f, 8.4f, 1.15f, 0.35f, 11.4f, LIVINGWOOD_TEX, 0xFFD8D0B8, light);
        pose.popPose();
    }

    private static void renderDruidCape(PoseStack pose, MultiBufferSource buffers, int light,
                                        Vector3f golemPos, Vector3f forward, float bow, float stir) {
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite cape = sprite(DRUID_CAPE_TEX);
        float yawDeg = (float) Math.toDegrees(Math.atan2(forward.x, forward.z));
        pose.pushPose();
        pose.translate(golemPos.x, golemPos.y + 2.75f * PIXEL, golemPos.z);
        pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
        pose.mulPose(Axis.XP.rotationDegrees(20f + bow * 18f + stir * 4f));
        PoseStack.Pose cp = pose.last();
        // Draped leafy mantle behind shoulders (negative Z is behind golem in local forward=+Z frame)
        float hw = 1.25f;
        float h = 2.45f;
        float z = -0.95f;
        quad(vc, cp, -hw, -h, z, hw, -h, z, hw * 0.85f, 0.1f, z + 0.15f, -hw * 0.85f, 0.1f, z + 0.15f,
                cape.getU0(), cape.getV1(), cape.getU1(), cape.getV0(), WHITE, light, 0f, 0f, -1f);
        quad(vc, cp, hw, -h, z, -hw, -h, z, -hw * 0.85f, 0.1f, z + 0.15f, hw * 0.85f, 0.1f, z + 0.15f,
                cape.getU0(), cape.getV1(), cape.getU1(), cape.getV0(), 0xFFD8E8D8, light, 0f, 0f, 1f);
        // Leafy shoulder collar
        box(vc, cp, -1.10f, -0.25f, -1.10f, 1.10f, 0.35f, 0.25f, DRUID_CAPE_TEX, WHITE, light);
        pose.popPose();
    }

    /** Overhead brass-and-ice connector pipe auto-docking from the basin side to any adjacent Cryo-Source Jar. */
    private static void renderJarPipes(VertexConsumer vc, PoseStack.Pose p, Level level, BlockPos base,
                                       int light, boolean working) {
        int iceLight = working ? LightCoordsUtil.FULL_BRIGHT : light;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            JAR_PROBE.set(base.getX() + d.getStepX(), base.getY(), base.getZ() + d.getStepZ());
            BlockState s = level.getBlockState(JAR_PROBE);
            if (!(s.getBlock() instanceof CryoJarBlock) || s.getValue(CryoJarBlock.HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }
            // Side outlet collar on basin rim (Y=13.4..16.2) -> vertical brass/ice riser -> overhead bridge into Jar top
            pipeRun(vc, p, d, 6.4f, 10.6f, 1.20f, 13.5f, 16.0f, BRASS, LIGHT_BRASS, light);
            pipeRun(vc, p, d, 8.8f, 11.2f, 1.00f, 15.6f, 20.5f, BRASS, WHITE, light);
            pipeRun(vc, p, d, 8.9f, 11.1f, 0.90f, 20.5f, 29.0f, ICE, 0xFFE4FAFF, iceLight);
            pipeRun(vc, p, d, 8.7f, 11.3f, 1.15f, 29.0f, 34.0f, BRASS, 0xFFE8C878, light);
            pipeRun(vc, p, d, 8.8f, 17.4f, 0.95f, 32.1f, 34.0f, BRASS, 0xFFE8C878, light);
            pipeRun(vc, p, d, 11.4f, 14.8f, 1.08f, 31.95f, 34.15f, ICE, 0xFFE4FAFF, iceLight);
            pipeRun(vc, p, d, 14.8f, 17.2f, 1.25f, 31.4f, 34.1f, BRASS, WHITE, light);
        }
    }

    private static void pipeRun(VertexConsumer vc, PoseStack.Pose p, Direction d, float u0, float u1, float halfW,
                                float y0, float y1, Identifier tex, int tint, int light) {
        float a0 = 8f + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u0 : -u1);
        float a1 = 8f + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u1 : -u0);
        if (d.getAxis() == Direction.Axis.X) {
            box(vc, p, a0, y0, 8f - halfW, a1, y1, 8f + halfW, tex, tint, light);
        } else {
            box(vc, p, 8f - halfW, y0, a0, 8f + halfW, y1, a1, tex, tint, light);
        }
    }

    /** Segmented circular ring in the XY plane around the Z axis (matching AntigravityReactor / JarWholeRenderer style). */
    private static void bakeRing(VertexConsumer vc, PoseStack pose, float radius, float width, float depth,
                                 int segments, Identifier tex, int color) {
        float chord = 2f * radius * Mth.sin(Mth.PI / segments) + 0.08f;
        for (int i = 0; i < segments; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 360f / segments));
            box(vc, pose.last(), -chord / 2f, radius - width / 2f, -depth / 2f,
                    chord / 2f, radius + width / 2f, depth / 2f, tex, color, 0);
            pose.popPose();
        }
    }

    /** Glowing cyan runic inlay strip orbiting on the outer gimbal ring. */
    private static void bakeRuneRing(VertexConsumer vc, PoseStack pose, float radius, float depth, int segments) {
        float chord = 2f * radius * Mth.sin(Mth.PI / segments) * 0.62f;
        for (int i = 0; i < segments; i += 2) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 360f / segments));
            box(vc, pose.last(), -chord / 2f, radius - 0.14f, -depth / 2f - 0.02f,
                    chord / 2f, radius + 0.14f, depth / 2f + 0.02f, GLOW_TEX, WHITE, 0);
            pose.popPose();
        }
    }

    /** Miniature brass gear teeth inside the middle gimbal ring. */
    private static void bakeTeeth(VertexConsumer vc, PoseStack pose, int count, float r0, float r1,
                                  float halfWide, float halfDeep, Identifier tex, int color) {
        for (int i = 0; i < count; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 360f / count));
            box(vc, pose.last(), -halfWide, r0, -halfDeep, halfWide, r1, halfDeep, tex, color, 0);
            pose.popPose();
        }
    }
}
