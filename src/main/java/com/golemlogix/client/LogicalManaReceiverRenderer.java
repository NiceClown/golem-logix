package com.golemlogix.client;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.golemlogix.client.MachineParts.COPPER;
import static com.golemlogix.client.MachineParts.DARK;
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
 * Dynamic Concept 4 renderer layered seamlessly onto the chunk-meshed {@code logical_mana_receiver_lower/upper} JSON models:
 * <ul>
 *     <li>Live front brass manometer needle centered on the dial at {@code (8.0, 9.4, 0.35)}</li>
 *     <li>Swirling luminous cyan Cryo-Mana pool surface inside the hollowed basin {@code [2.5..13.5]}</li>
 *     <li>Glowing golden Hopperhock stamen tips, pulsing mana halo, emerald intake motes, and emerald-to-cyan droplets</li>
 *     <li>Always-visible spinning 3D icy Winter Rune snowflake centered at {@code (8.0, 23.0, 8.0)} px ({@code baseY + 1.4375}), matching Botania's exact Mana Spark sprite center</li>
 *     <li>Miniature Antigravity-Reactor-style counter-rotating brass & runic orbital gimbal rings centered around the snowflake & Spark whenever a Mana Spark is attached</li>
 *     <li>Two miniature Copper Golems wearing green leaf-druid capes on opposite basin corners stirring the pool with wooden paddles</li>
 *     <li>Dynamic overhead brass-and-ice conduit auto-connecting to adjacent Cryo-Source Jars</li>
 * </ul>
 */
public class LogicalManaReceiverRenderer implements BlockEntityRenderer<LogicalManaReceiverBlockEntity> {
    private static final ResourceLocation REC_BRASS = modBlock("mana_receiver_brass");
    private static final ResourceLocation CRYO_POOL = modBlock("mana_receiver_cryo_pool");
    private static final ResourceLocation WINTER_RUNE = modBlock("mana_receiver_winter_rune");
    private static final ResourceLocation DRUID_CAPE = modBlock("mana_receiver_druid_cape");
    private static final ResourceLocation GLOW = mcBlock("white_concrete");
    private static final ResourceLocation PADDLE_WOOD = mcBlock("spruce_planks");

    /** Exact Y center of Botania's Mana Spark visual sprite when attached to LOWER ({@code 1.25 + 0.25 * 0.75 = 1.4375} blocks = {@code 23.0 px}). */
    public static final float SPARK_CENTER_Y_PX = 23.0f;
    private static final float DIAL_CX = 8.0f, DIAL_CY = 9.4f, DIAL_Z = 0.32f;
    private static final double CREW_SIGHT_SQ = 42.0 * 42.0;

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f GOLEM_LEFT_POS = new Vector3f(2.25f * PIXEL, 16.0f * PIXEL, 4.1f * PIXEL);
    private static final Vector3f GOLEM_LEFT_FWD = new Vector3f(0.80f, 0f, 0.60f);
    private static final Vector3f GOLEM_RIGHT_POS = new Vector3f(13.75f * PIXEL, 16.0f * PIXEL, 11.9f * PIXEL);
    private static final Vector3f GOLEM_RIGHT_FWD = new Vector3f(-0.80f, 0f, -0.60f);

    private static final BlockPos.MutableBlockPos JAR_PROBE = new BlockPos.MutableBlockPos();

    private record Meshes(int atlasEpoch, Baked outerGimbal, Baked outerGimbalRunes, Baked innerGimbal) {
    }

    private static Meshes meshes;

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(epoch,
                    Baked.bake((vc, p) -> bakeGimbalRing(vc, p, 4.15f, 0.44f, REC_BRASS, 0xFFF0D488, 16)),
                    Baked.bake(LogicalManaReceiverRenderer::bakeGimbalRunes),
                    Baked.bake((vc, p) -> bakeGimbalRing(vc, p, 3.35f, 0.34f, COPPER, 0xFFF2B888, 12)));
        }
        return meshes;
    }

    public LogicalManaReceiverRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRender(LogicalManaReceiverBlockEntity be, Vec3 cameraPos) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(LogicalManaReceiverBlock.FACING)
                || !state.hasProperty(LogicalManaReceiverBlock.HALF)
                || state.getValue(LogicalManaReceiverBlock.HALF) != DoubleBlockHalf.LOWER) {
            return false;
        }
        BlockPos p = be.getBlockPos();
        double dx = cameraPos.x - (p.getX() + 0.5);
        double dy = cameraPos.y - (p.getY() + 1.0);
        double dz = cameraPos.z - (p.getZ() + 0.5);
        int dist = getViewDistance();
        return dx * dx + dy * dy + dz * dz < (double) dist * dist;
    }

    @Override
    public AABB getRenderBoundingBox(LogicalManaReceiverBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 1.1, p.getY(), p.getZ() - 1.1, p.getX() + 2.1, p.getY() + 2.5, p.getZ() + 2.1);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void render(LogicalManaReceiverBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || !state.hasProperty(LogicalManaReceiverBlock.FACING)
                || state.getValue(LogicalManaReceiverBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }

        BlockPos pos = be.getBlockPos();
        Direction facing = state.getValue(LogicalManaReceiverBlock.FACING);
        int lightLow = MachineParts.frontLight(level, pos, facing);
        int lightTop = LevelRenderer.getLightColor(level, pos.above());
        float work = Mth.lerp(partialTick, be.workPrev, be.work);
        float phase = Mth.lerp(partialTick, be.phasePrev, be.phase);
        float needle = Mth.lerp(partialTick, be.needlePrev, be.needle);
        float receivePulse = Mth.lerp(partialTick, be.receivePulsePrev, be.receivePulse);
        float time = ((level.getGameTime() + Math.floorMod(pos.asLong(), 59L)) % 72000L) + partialTick;
        float fillFrac = be.maxMana() > 0 ? Mth.clamp(be.currentMana() / (float) be.maxMana(), 0f, 1f) : 0f;
        boolean hasSpark = be.hasAttachedSpark();
        boolean disabled = be.clientStatus == LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA
                || be.clientStatus == LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG;
        boolean paused = be.clientStatus == LogicalManaReceiverBlockEntity.STATUS_REDSTONE;
        boolean active = !disabled && !paused && (be.clientWorking || be.clientReceiving || fillFrac > 0.01f);

        Meshes baked = meshes();
        RenderType solid = Sprites.blocksCutoutNoCull();
        VertexConsumer vc = buffers.getBuffer(solid);

        // World-aligned overhead brass-and-ice conduit connecting to any adjacent horizontal Cryo-Source Jar
        renderJarPipes(vc, pose.last(), level, pos, lightTop);

        boolean showCrew = MachineParts.cameraDistSq(pose, 0.5f, 1.35f, 0.5f) < CREW_SIGHT_SQ;

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Live front brass manometer needle aligned to logical_mana_receiver_lower.json dial [5.2..10.8, 6.6..12.2, z=0.4]
        renderManometerNeedle(vc, pose, needle, active, paused || disabled, lightLow);

        // 2. Swirling cyan Cryo-Mana pool surface inside the carved basin [2.5..13.5]
        renderCryoPool(vc, pose, time, phase, fillFrac, active, lightLow);

        // 3. Glowing Hopperhock stamens + falling emerald-to-cyan droplets + intake shimmer
        renderHopperhockEffects(vc, pose, time, work, receivePulse, active, showCrew, lightTop);

        // 4. Always-visible hovering spinning 3D Winter Rune snowflake dead-center at (8.0, 23.0, 8.0) px
        renderWinterRuneSnowflake(vc, pose, time, phase, active, hasSpark);

        // 5. Miniature Antigravity-Reactor-style counter-rotating orbital gimbal rings when Mana Spark is attached
        if (hasSpark) {
            renderSparkOrbitalRings(vc, buffers, solid, baked, pose, time, active, lightTop);
        }

        // 6. Two miniature leaf-druid-caped Copper Golems stirring the cryo-mana pool
        if (showCrew) {
            renderDruidGolems(pose, buffers, lightTop, time, phase, work, active);
        }

        pose.popPose();
    }

    private static void renderManometerNeedle(VertexConsumer vc, PoseStack pose, float needleFrac,
                                              boolean active, boolean warn, int light) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite glowSprite = sprite(GLOW);

        float angle = -135f + Mth.clamp(needleFrac, 0f, 1f) * 270f;
        pose.pushPose();
        pose.translate(DIAL_CX * PIXEL, DIAL_CY * PIXEL, DIAL_Z * PIXEL);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        PoseStack.Pose np = pose.last();
        box(vc, np, -0.18f, -0.36f, -0.04f, 0.18f, 1.85f, 0.05f, DARK, 0xFF3A1A14, light);
        int tipCol = warn ? 0xFFFF3838 : active ? 0xFF56F4FF : 0xFFE8A438;
        box(vc, np, -0.13f, 1.10f, -0.06f, 0.13f, 1.96f, 0.03f, glowSprite, tipCol, LightTexture.FULL_BRIGHT);
        pose.popPose();

        box(vc, p, DIAL_CX - 0.36f, DIAL_CY - 0.36f, DIAL_Z - 0.12f, DIAL_CX + 0.36f, DIAL_CY + 0.36f, DIAL_Z + 0.04f,
                REC_BRASS, LIGHT_BRASS, light);
    }

    private static void renderCryoPool(VertexConsumer vc, PoseStack pose, float time, float phase,
                                       float fillFrac, boolean active, int light) {
        TextureAtlasSprite pool = sprite(CRYO_POOL);
        float levelY = 14.35f + 0.70f * fillFrac + (active ? 0.07f * Mth.sin(time * 0.14f) : 0f);
        int poolLight = active || fillFrac > 0.02f ? LightTexture.FULL_BRIGHT : light;
        float shimmer = active ? 0.86f + 0.14f * Mth.sin(time * 0.12f) : 0.68f;
        int col = scaledRgb(0x7CF4FF, shimmer);

        pose.pushPose();
        pose.translate(8f * PIXEL, levelY * PIXEL, 8f * PIXEL);
        float swirl = (phase * 18f + time * 0.6f) % 360f;
        quad(vc, pose.last(),
                -4.88f, 0f, 4.88f,
                4.88f, 0f, 4.88f,
                4.88f, 0f, -4.88f,
                -4.88f, 0f, -4.88f,
                pool.getU0(), pool.getV0(), pool.getU1(), pool.getV1(), col, poolLight, 0f, 1f, 0f);

        pose.translate(0f, 0.04f * PIXEL, 0f);
        pose.mulPose(Axis.YP.rotationDegrees(swirl));
        float r = 3.45f;
        quad(vc, pose.last(),
                -r, 0f, r,
                r, 0f, r,
                r, 0f, -r,
                -r, 0f, -r,
                pool.getU0(), pool.getV0(), pool.getU1(), pool.getV1(), 0xFFFFFFFF, poolLight, 0f, 1f, 0f);
        pose.popPose();
    }

    private static void renderHopperhockEffects(VertexConsumer vc, PoseStack pose, float time, float work,
                                                float receivePulse, boolean active, boolean showCrew, int lightTop) {
        TextureAtlasSprite glowSprite = sprite(GLOW);
        PoseStack.Pose p = pose.last();

        // Glowing golden stamen pendants just beneath the upside-down purple Hopperhock bell (Y = 27.9..28.9)
        float bob = 0.12f * Mth.sin(time * 0.18f) * (active ? 1f : 0.3f);
        int stamenCol = receivePulse > 0.08f ? 0xFFFFF470 : 0xFFE8C038;
        int stamenLight = active ? LightTexture.FULL_BRIGHT : lightTop;
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI + 0.45f;
            float sx = 8.0f + Mth.cos(a) * 1.1f;
            float sz = 8.0f + Mth.sin(a) * 1.1f;
            float sy = 28.05f + bob * ((i & 1) == 0 ? 1f : -1f);
            box(vc, p, sx - 0.30f, sy, sz - 0.30f, sx + 0.30f, sy + 0.85f, sz + 0.30f, glowSprite, stamenCol, stamenLight);
        }

        if (!showCrew || (!active && receivePulse < 0.05f)) {
            return;
        }
        // Emerald-to-cyan droplets falling from Hopperhock (Y=28.0) through the Winter Rune into the basin (Y=15.3)
        int drops = receivePulse > 0.1f ? 7 : 5;
        float speed = 0.032f + 0.025f * work + 0.02f * receivePulse;
        for (int i = 0; i < drops; i++) {
            float u = (time * speed + i / (float) drops) % 1.0f;
            float dy = Mth.lerp(u, 28.0f, 15.3f);
            float spread = 0.40f * (1f - u * 0.45f);
            float ang = i * 2.1f + time * 0.08f;
            float dx = 8.0f + Mth.cos(ang) * spread;
            float dz = 8.0f + Mth.sin(ang) * spread;
            int r = (int) Mth.lerp(u, 0x38, 0x5C);
            int g = (int) Mth.lerp(u, 0xFF, 0xF8);
            int b = (int) Mth.lerp(u, 0x72, 0xFF);
            int dropCol = 0xFF000000 | (r << 16) | (g << 8) | b;
            float sz = 0.27f + 0.13f * Mth.sin(u * Mth.PI);
            box(vc, p, dx - sz, dy - sz * 1.2f, dz - sz, dx + sz, dy + sz * 1.2f, dz + sz,
                    glowSprite, dropCol, LightTexture.FULL_BRIGHT);
        }

        // Emerald Mana motes arcing from the upper-left brass sconce (Y=26.3) into the Hopperhock while receiving
        if (receivePulse > 0.06f) {
            for (int i = 0; i < 4; i++) {
                float u = (time * 0.075f + i * 0.25f) % 1.0f;
                float mx = Mth.lerp(u, 0.2f, 6.2f);
                float my = Mth.lerp(u, 26.3f, 29.8f) + 0.45f * Mth.sin(u * Mth.PI);
                float mz = 8.0f + 0.35f * Mth.cos(u * Mth.TWO_PI + i);
                box(vc, p, mx - 0.28f, my - 0.28f, mz - 0.28f, mx + 0.28f, my + 0.28f, mz + 0.28f,
                        glowSprite, 0xFF42FF78, LightTexture.FULL_BRIGHT);
            }
        }
    }

    /**
     * Always-visible hovering spinning 3D icy Winter Rune snowflake centered at {@code (8.0, 23.0, 8.0)} px
     * ({@code baseY + 1.4375}, exact visual center of Botania's Mana Spark sprite!).
     */
    private static void renderWinterRuneSnowflake(VertexConsumer vc, PoseStack pose, float time, float phase,
                                                  boolean active, boolean hasSpark) {
        TextureAtlasSprite rune = sprite(WINTER_RUNE);
        TextureAtlasSprite glowSprite = sprite(GLOW);
        float bob = hasSpark ? 0f : 0.28f * Mth.sin(time * 0.08f);
        float spin = (time * (active ? 1.55f : 0.65f) + phase * 18f) % 360f;
        float glow = active ? 0.88f + 0.12f * Mth.sin(time * 0.16f) : 0.72f;
        int col = scaledRgb(0x98F8FF, glow);

        pose.pushPose();
        pose.translate(8f * PIXEL, (SPARK_CENTER_Y_PX + bob) * PIXEL, 8f * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(spin));

        float half = 2.95f;
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 60f));
            PoseStack.Pose sp = pose.last();
            quad(vc, sp,
                    -half, -half, 0f,
                    half, -half, 0f,
                    half, half, 0f,
                    -half, half, 0f,
                    rune.getU0(), rune.getV1(), rune.getU1(), rune.getV0(),
                    col, LightTexture.FULL_BRIGHT, 0f, 0f, 1f);
            pose.popPose();
        }

        pose.mulPose(Axis.XP.rotationDegrees(45f));
        pose.mulPose(Axis.ZP.rotationDegrees(45f));
        float core = hasSpark ? 0.50f : 0.68f;
        box(vc, pose.last(), -core, -core, -core, core, core, core, glowSprite, 0xFFD8FCFF, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /**
     * Miniature Antigravity-Reactor-style counter-rotating brass & runic orbital gimbal rings centered dead-center
     * around the Winter Rune snowflake & attached Botania Mana Spark at {@code (8.0, 23.0, 8.0)} px.
     */
    private static void renderSparkOrbitalRings(VertexConsumer vc, MultiBufferSource buffers, RenderType solid, Meshes baked,
                                                PoseStack pose, float time, boolean active, int lightTop) {
        float spin = time * (active ? 1.85f : 0.95f);
        int runeCol = MachineParts.cyanRuneColor(time, true);

        pose.pushPose();
        pose.translate(8f * PIXEL, SPARK_CENTER_Y_PX * PIXEL, 8f * PIXEL);

        // Outer tilted brass & runic meridian ring (radius 4.45 px, cleanly inside arch & below Hopperhock)
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(24f + 6f * Mth.sin(time * 0.05f)));
        baked.outerGimbal().draw(buffers, solid, pose.last(), lightTop, 0);
        baked.outerGimbalRunes().draw(buffers, solid, pose.last(), LightTexture.FULL_BRIGHT, runeCol);
        pose.popPose();

        // Inner counter-rotating orthogonal copper-brass gimbal ring (radius 3.55 px)
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-spin * 0.85f));
        pose.mulPose(Axis.ZP.rotationDegrees(90f));
        pose.mulPose(Axis.XP.rotationDegrees(spin * 1.45f + 35f));
        baked.innerGimbal().draw(buffers, solid, pose.last(), lightTop, 0);
        pose.popPose();

        // 4 orbiting golden-cyan mana motes chasing the gimbal rim
        TextureAtlasSprite glowSprite = sprite(GLOW);
        PoseStack.Pose gp = pose.last();
        for (int i = 0; i < 4; i++) {
            float a = time * 0.09f + i * Mth.HALF_PI;
            float r = 3.85f;
            float ox = Mth.cos(a) * r;
            float oy = Mth.sin(a * 1.5f) * 1.30f;
            float oz = Mth.sin(a) * r;
            int moteCol = (i & 1) == 0 ? 0xFFFFE068 : 0xFF66F6FF;
            box(vc, gp, ox - 0.24f, oy - 0.24f, oz - 0.24f, ox + 0.24f, oy + 0.24f, oz + 0.24f,
                    glowSprite, moteCol, LightTexture.FULL_BRIGHT);
        }

        pose.popPose();
    }

    /** Two miniature Copper Golems in green leaf-druid capes standing on opposite basin rim corners stirring the pool. */
    private static void renderDruidGolems(PoseStack pose, MultiBufferSource buffers, int light,
                                          float time, float phase, float work, boolean active) {
        float stir = active ? phase * 1.25f + time * 0.08f : time * 0.03f;
        float amp = active ? 0.26f : 0.05f;
        float bow = active ? 0.18f + 0.04f * Mth.sin(stir) : 0.08f;

        float leftRightX = -1.25f + amp * Mth.sin(stir);
        float leftRightZ = 0.20f + amp * 0.6f * Mth.cos(stir);
        float leftLeftX = -1.18f - amp * 0.5f * Mth.sin(stir);
        CopperGolemPuppet.Arms leftArms = new CopperGolemPuppet.Arms(
                leftRightX, leftRightZ, leftLeftX, -0.18f, 0.16f * Mth.sin(stir * 0.5f),
                paddlePose -> renderStirringPaddle(paddlePose, buffers, light), null);
        CopperGolemPuppet.render(pose, buffers, light, GOLEM_LEFT_POS, GOLEM_LEFT_FWD, UP, 0.36f,
                time * 0.08f, false, false, bow, 0, null, leftArms,
                headPose -> renderDruidLeafMantle(headPose, buffers, light));

        float rightLeftX = -1.25f + amp * Mth.sin(stir + Mth.PI);
        float rightLeftZ = -0.20f - amp * 0.6f * Mth.cos(stir + Mth.PI);
        float rightRightX = -1.18f - amp * 0.5f * Mth.sin(stir + Mth.PI);
        CopperGolemPuppet.Arms rightArms = new CopperGolemPuppet.Arms(
                rightRightX, 0.18f, rightLeftX, rightLeftZ, -0.16f * Mth.sin(stir * 0.5f),
                null, paddlePose -> renderStirringPaddle(paddlePose, buffers, light));
        CopperGolemPuppet.render(pose, buffers, light, GOLEM_RIGHT_POS, GOLEM_RIGHT_FWD, UP, 0.36f,
                time * 0.08f + 1.9f, false, false, bow, 1, null, rightArms,
                headPose -> renderDruidLeafMantle(headPose, buffers, light));
    }

    /** Green leaf-druid shoulder mantle & cape anchored in CopperGolemPuppet's head/shoulder frame (+Y down, face -Z, back +Z). */
    private static void renderDruidLeafMantle(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutoutNoCull());
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite cape = sprite(DRUID_CAPE);
        // Sculpted leafy druid shoulder collar + flowing multi-tier green cloak draping down the golem's back
        box(vc, p, -5.0f, -0.3f, -3.5f, 5.0f, 1.8f, 4.2f, cape, WHITE, light);
        box(vc, p, -4.6f, 1.2f, 2.8f, 4.6f, 5.8f, 4.9f, cape, 0xFFF4FFF0, light);
        box(vc, p, -4.2f, 5.2f, 3.3f, 4.2f, 9.6f, 5.4f, cape, 0xFFD8F6D0, light);
        box(vc, p, -5.6f, 0.2f, -2.4f, -4.0f, 3.8f, 3.0f, cape, WHITE, light);
        box(vc, p, 4.0f, 0.2f, -2.4f, 5.6f, 3.8f, 3.0f, cape, WHITE, light);
    }

    /** Wooden stirring oar dipping from the copper golem's hand into the cryo-mana pool (-Z forward in hand frame). */
    private static void renderStirringPaddle(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(Sprites.blocksCutoutNoCull());
        PoseStack.Pose p = pose.last();
        box(vc, p, -0.55f, -0.55f, -11.5f, 0.55f, 0.55f, 2.2f, PADDLE_WOOD, WHITE, light);
        box(vc, p, -0.75f, -0.75f, -1.8f, 0.75f, 0.75f, -0.9f, REC_BRASS, LIGHT_BRASS, light);
        box(vc, p, -1.25f, -0.45f, -14.2f, 1.25f, 0.45f, -10.8f, PADDLE_WOOD, 0xFFE8D0A8, light);
    }

    // ----------------------------------------------------------------- baked gimbal rings

    private static void bakeGimbalRing(VertexConsumer vc, PoseStack pose, float radius, float thickness,
                                       ResourceLocation tex, int studTint, int segs) {
        for (int i = 0; i < segs; i++) {
            float a0 = i * Mth.TWO_PI / segs;
            float a1 = (i + 1) * Mth.TWO_PI / segs;
            float x0 = Mth.cos(a0) * radius, y0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius, y1 = Mth.sin(a1) * radius;
            PixelMesh.limb(vc, pose, x0, y0, 0f, x1, y1, 0f, thickness, tex, 0);
        }
        PoseStack.Pose p = pose.last();
        float r = thickness * 0.85f;
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI;
            float cx = Mth.cos(a) * radius, cy = Mth.sin(a) * radius;
            box(vc, p, cx - r, cy - r, -r, cx + r, cy + r, r, REC_BRASS, studTint, 0);
        }
    }

    private static void bakeGimbalRunes(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite glowSprite = sprite(GLOW);
        float radius = 4.15f;
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI + Mth.HALF_PI * 0.5f;
            float cx = Mth.cos(a) * radius, cy = Mth.sin(a) * radius;
            box(vc, p, cx - 0.34f, cy - 0.34f, -0.34f, cx + 0.34f, cy + 0.34f, 0.34f, glowSprite, WHITE, 0);
        }
    }

    /** Dynamic overhead brass-and-ice conduit auto-connecting from the basin rim to any adjacent horizontal Cryo-Source Jar. */
    private static void renderJarPipes(VertexConsumer vc, PoseStack.Pose p, Level level, BlockPos base, int light) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            JAR_PROBE.set(base.getX() + d.getStepX(), base.getY(), base.getZ() + d.getStepZ());
            BlockState s = level.getBlockState(JAR_PROBE);
            if (!(s.getBlock() instanceof CryoJarBlock) || s.getValue(CryoJarBlock.HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }
            pipeRun(vc, p, d, 6.2f, 9.6f, 1.15f, 14.5f, 17.5f, REC_BRASS, WHITE, light);
            pipeRun(vc, p, d, 8.2f, 10.6f, 1.0f, 15.2f, 17.4f, REC_BRASS, LIGHT_BRASS, light);
            pipeRun(vc, p, d, 8.6f, 10.8f, 1.05f, 17.4f, 33.4f, ICE, 0xE8D8FAFF, light);
            pipeRun(vc, p, d, 8.4f, 11.0f, 1.25f, 22.8f, 24.4f, REC_BRASS, LIGHT_BRASS, light);
            pipeRun(vc, p, d, 8.4f, 11.0f, 1.25f, 31.8f, 34.2f, REC_BRASS, WHITE, light);
            pipeRun(vc, p, d, 10.4f, 16.8f, 1.0f, 32.0f, 34.0f, ICE, 0xE8D8FAFF, light);
            pipeRun(vc, p, d, 15.0f, 17.4f, 1.25f, 31.2f, 34.2f, REC_BRASS, 0xFFE8C878, light);
        }
    }

    private static void pipeRun(VertexConsumer vc, PoseStack.Pose p, Direction d, float u0, float u1, float halfW,
                                float y0, float y1, ResourceLocation tex, int tint, int light) {
        float a0 = 8 + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u0 : -u1);
        float a1 = 8 + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? u1 : -u0);
        if (d.getAxis() == Direction.Axis.X) {
            box(vc, p, a0, y0, 8 - halfW, a1, y1, 8 + halfW, tex, tint, light);
        } else {
            box(vc, p, 8 - halfW, y0, a0, 8 + halfW, y1, a1, tex, tint, light);
        }
    }
}
