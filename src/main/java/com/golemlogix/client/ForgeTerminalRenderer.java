package com.golemlogix.client;

import com.golemlogix.blockentity.TerminalBlockEntity;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.box;
import static com.golemlogix.client.render.PixelMesh.modBlock;
import static com.golemlogix.client.render.PixelMesh.smoothstep;
import static com.golemlogix.client.render.PixelMesh.sprite;

/**
 * Dynamic renderer for the Cryo-Forge Crafting Terminal ({@code golem_logix:crafting_terminal}):
 * sloped 3x3 {@code craftGrid[0..8]} preview pockets, sloped console output window ({@code recent[0]})
 * with glowing cyan bezel, rotating console gear dial & upper-right brass drive gear, pulsing Cryo-Source
 * condenser core, vise-clamped workpiece ({@code recent[0]}), miniature Copper Golem smith wielding a brass
 * forging hammer, and 3-strike craft animation with emissive cryo-spark bursts.
 */
public final class ForgeTerminalRenderer {
    private static final ResourceLocation WALNUT = modBlock("hoist_walnut");
    private static final ResourceLocation BRASS = modBlock("hoist_brass_clean");
    private static final ResourceLocation IRON = modBlock("hoist_iron");
    private static final ResourceLocation AMETHYST = modBlock("hoist_amethyst");
    private static final ResourceLocation GEM_ON = modBlock("hoist_gem_on");
    private static final ResourceLocation GEM_OFF = modBlock("hoist_gem_off");

    private static final int WHITE = 0xFFFFFFFF;
    private static final int CYAN_COLOR = 0xFF54E8FF;
    private static final int FROST_SPARK_COLOR = 0xFFA8F6FF;
    private static final int INACTIVE_TINT = 0xFF889498;
    private static final float CRAFT_ANIM_TICKS = 45f;

    /** Left 3x3 sloped crafting plate pivot and grid centers (NORTH orientation, pixels). */
    private static final float GRID_PIVOT_X = 11.30f, GRID_PIVOT_Y = 3.7f, GRID_PIVOT_Z = 3.6f;
    private static final float[] GRID_COL_X = {13.13f, 11.30f, 9.47f};
    private static final float[] GRID_ROW_Z = {5.31f, 3.40f, 1.49f};
    private static final float GRID_ITEM_Y = 4.42f;

    /** Right sloped interactive console pivot and widget centers (NORTH orientation, pixels). */
    private static final float CONSOLE_PIVOT_X = 4.0f, CONSOLE_PIVOT_Y = 3.7f, CONSOLE_PIVOT_Z = 3.6f;
    private static final float CONSOLE_TILT_DEG = -22.5f;
    private static final float OUT_WIN_X = 2.6f, OUT_WIN_Y = 4.44f, OUT_WIN_Z = 4.75f;
    private static final float DIAL_X = 6.15f, DIAL_Y = 4.55f, DIAL_Z = 2.0f;
    private static final float BTN_X = 2.6f, BTN_Y = 4.84f, BTN_Z = 2.0f;

    /** Upper-right brass drive gear and Cryo-Source condenser interior core (pixels). */
    private static final float DRIVE_GEAR_X = 2.55f, DRIVE_GEAR_Y = 9.5f, DRIVE_GEAR_Z = 8.9f;
    private static final float CRYO_CORE_X = 1.90f, CRYO_CORE_Y = 11.0f, CRYO_CORE_Z = 11.60f;

    /** Vise workpiece clamp center and cryo-spark origin between vise & anvil (pixels). */
    private static final float VISE_X = 9.75f, VISE_Y = 10.55f, VISE_Z = 7.55f;
    private static final float SPARK_X = 9.8f, SPARK_Y = 10.75f, SPARK_Z = 7.4f;

    /** Golem smith standing on rear deck behind anvil & vise. */
    private static final Vector3f SMITH_POS = new Vector3f(7.2f * PIXEL, 7.5f * PIXEL, 9.0f * PIXEL);
    private static final Vector3f SMITH_FWD = new Vector3f(0.35f, 0f, -0.937f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);

    private record Meshes(int atlasEpoch,
                          Baked hammer,
                          Baked driveGear,
                          Baked consoleDial,
                          Baked outputHighlight,
                          Baked cryoCore,
                          Baked gemDim,
                          Baked sparkVoxel) {
    }

    private static Meshes meshes;

    private ForgeTerminalRenderer() {
    }

    public static void clearBaked() {
        meshes = null;
    }

    private static Meshes meshes() {
        int epoch = Sprites.atlasEpoch();
        if (meshes == null || meshes.atlasEpoch() != epoch) {
            meshes = new Meshes(
                    epoch,
                    Baked.bake(ForgeTerminalRenderer::bakeHammer),
                    Baked.bake(ForgeTerminalRenderer::bakeDriveGear),
                    Baked.bake(ForgeTerminalRenderer::bakeConsoleDial),
                    Baked.bake(ForgeTerminalRenderer::bakeOutputHighlight),
                    Baked.bake(ForgeTerminalRenderer::bakeCryoCore),
                    Baked.bake(ForgeTerminalRenderer::bakeGemDim),
                    Baked.bake(ForgeTerminalRenderer::bakeSparkVoxel)
            );
        }
        return meshes;
    }

    private static void bakeHammer(VertexConsumer vc, PoseStack pose) {
        // Baked in golem hand space (puppet scaled by 0.26f, -Z points forward / up during arm swing)
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite walnut = sprite(WALNUT);
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        box(vc, p, -0.8f, -0.6f, -9.0f, 0.8f, 0.6f, 1.8f, walnut, WHITE, 0);
        box(vc, p, -1.5f, -2.5f, -10.6f, 1.5f, 2.5f, -7.4f, iron, WHITE, 0);
        box(vc, p, -1.6f, -2.6f, -9.5f, 1.6f, 2.6f, -8.5f, brass, WHITE, 0);
    }

    private static void bakeDriveGear(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        box(vc, pose.last(), -0.35f, -1.35f, -1.35f, 0.35f, 1.35f, 1.35f, brass, WHITE, 0);
        for (int t = 0; t < 10; t++) {
            float tx = (t % 2 == 0) ? 0.32f : 0.28f;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(t * 36f));
            box(vc, pose.last(), -tx, 1.32f, -0.26f, tx, 1.72f, 0.26f, brass, WHITE, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -0.52f, -0.45f, -0.45f, 0.52f, 0.45f, 0.45f, iron, WHITE, 0);
    }

    private static void bakeConsoleDial(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite brass = sprite(BRASS);
        TextureAtlasSprite iron = sprite(IRON);
        box(vc, pose.last(), -0.55f, 0.0f, -0.55f, 0.55f, 0.32f, 0.55f, brass, WHITE, 0);
        for (int t = 0; t < 8; t++) {
            float inset = (t % 2 == 0) ? 0.02f : 0.05f;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(t * 45f));
            box(vc, pose.last(), -0.18f, inset, 0.52f, 0.18f, 0.32f - inset, 0.82f, brass, WHITE, 0);
            pose.popPose();
        }
        box(vc, pose.last(), -0.20f, 0.32f, -0.20f, 0.20f, 0.46f, 0.20f, iron, WHITE, 0);
    }

    private static void bakeOutputHighlight(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        TextureAtlasSprite gem = sprite(GEM_ON);
        // Frame around output window X = -1.50..+1.50, Z = -1.35..+1.35 relative to (OUT_WIN_X, OUT_WIN_Z)
        box(vc, p, -1.50f, 0.0f, -1.35f, 1.50f, 0.08f, -1.17f, gem, CYAN_COLOR, LightTexture.FULL_BRIGHT);
        box(vc, p, -1.50f, 0.0f, 1.17f, 1.50f, 0.08f, 1.35f, gem, CYAN_COLOR, LightTexture.FULL_BRIGHT);
        box(vc, p, -1.50f, 0.0f, -1.17f, -1.32f, 0.08f, 1.17f, gem, CYAN_COLOR, LightTexture.FULL_BRIGHT);
        box(vc, p, 1.32f, 0.0f, -1.17f, 1.50f, 0.08f, 1.17f, gem, CYAN_COLOR, LightTexture.FULL_BRIGHT);
    }

    private static void bakeCryoCore(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite gem = sprite(GEM_ON);
        TextureAtlasSprite amethyst = sprite(AMETHYST);
        box(vc, pose.last(), -0.32f, -2.10f, -0.32f, 0.32f, 2.10f, 0.32f, gem, CYAN_COLOR, LightTexture.FULL_BRIGHT);
        for (int i = 0; i < 4; i++) {
            float y = -1.55f + i * 1.0f;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 45f));
            box(vc, pose.last(), -0.52f, y - 0.18f, -0.18f, 0.52f, y + 0.18f, 0.18f,
                    (i & 1) == 0 ? gem : amethyst, (i & 1) == 0 ? FROST_SPARK_COLOR : WHITE, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    private static void bakeGemDim(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite off = sprite(GEM_OFF);
        box(vc, pose.last(), -0.52f, -0.52f, -0.03f, 0.52f, 0.52f, 0.04f, off, WHITE, 0);
    }

    private static void bakeSparkVoxel(VertexConsumer vc, PoseStack pose) {
        TextureAtlasSprite gem = sprite(GEM_ON);
        box(vc, pose.last(), -0.30f, -0.30f, -0.30f, 0.30f, 0.30f, 0.30f, gem, FROST_SPARK_COLOR, LightTexture.FULL_BRIGHT);
    }

    public static void render(TerminalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                              int light, Direction facing, boolean active) {
        if (be.getLevel() == null) {
            return;
        }
        long gameTime = be.getLevel().getGameTime();
        float time = (gameTime % 72000L) + partialTick;
        int frontLight = MachineParts.frontLight(be.getLevel(), be.getBlockPos(), facing);

        // 3 rhythmic hammer strikes over 45 ticks whenever a craft completes
        float age = (gameTime - be.lastCraftGameTime) + partialTick;
        boolean crafting = age >= 0f && age < CRAFT_ANIM_TICKS;
        float strikeSwing = 0f;
        float sparkBurst = 0f;
        if (crafting) {
            float sub = (age % 15f) / 15f;
            if (sub < 0.40f) {
                strikeSwing = -smoothstep(sub / 0.40f);
            } else if (sub < 0.60f) {
                float drop = (sub - 0.40f) / 0.20f;
                strikeSwing = -1f + 1.45f * drop * drop;
            } else {
                float recover = (sub - 0.60f) / 0.40f;
                strikeSwing = 0.45f * (1f - smoothstep(recover));
                sparkBurst = recover < 0.65f ? 1f - (recover / 0.65f) : 0f;
            }
        }

        float gearSpeed = crafting ? 3.2f : (active ? 0.65f : 0f);
        float driveGearDeg = time * gearSpeed + (crafting ? age * 4.5f : 0f);
        float dialDeg = -time * gearSpeed * 0.85f;
        float cryoDeg = active ? (time * 1.6f) : 0f;

        Meshes m = meshes();
        RenderType cutout = RenderType.cutout();

        pose.pushPose();
        Quads.faceModel(pose, facing);

        // 1. Upper-right brass drive gear
        pose.pushPose();
        pose.translate(DRIVE_GEAR_X * PIXEL, DRIVE_GEAR_Y * PIXEL, DRIVE_GEAR_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(driveGearDeg));
        m.driveGear().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        // 2. Cryo-Source condenser glowing helix core
        if (active) {
            pose.pushPose();
            float bob = Mth.sin(time * 0.09f) * 0.16f;
            pose.translate(CRYO_CORE_X * PIXEL, (CRYO_CORE_Y + bob) * PIXEL, CRYO_CORE_Z * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(cryoDeg));
            m.cryoCore().draw(buffers, cutout, pose.last(), LightTexture.FULL_BRIGHT, 0);
            pose.popPose();
        }

        // 3. Left sloped 3x3 crafting grid items (craftGrid[0..8])
        int itemLight = active ? LightTexture.FULL_BRIGHT : frontLight;
        var itemRenderer = Minecraft.getInstance().getItemRenderer();
        pose.pushPose();
        pose.translate(GRID_PIVOT_X * PIXEL, GRID_PIVOT_Y * PIXEL, GRID_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(CONSOLE_TILT_DEG));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int slot = row * 3 + col;
                ItemStack stack = be.getCraftSlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                pose.pushPose();
                pose.translate((GRID_COL_X[col] - GRID_PIVOT_X) * PIXEL,
                        (GRID_ITEM_Y - GRID_PIVOT_Y) * PIXEL,
                        (GRID_ROW_Z[row] - GRID_PIVOT_Z) * PIXEL);
                pose.mulPose(Axis.YP.rotationDegrees(180f));
                pose.mulPose(Axis.XP.rotationDegrees(-90f));
                float s = 1.24f * PIXEL;
                pose.scale(s, s, 0.004f);
                itemRenderer.renderStatic(stack, ItemDisplayContext.GUI, itemLight, OverlayTexture.NO_OVERLAY,
                        pose, buffers, be.getLevel(), 20 + slot);
                pose.popPose();
            }
        }
        pose.popPose();

        // 4. Right sloped console: gear dial, inactive button dim cover, output highlight frame, output preview item
        ItemStack crafted = be.getRecent(0);
        pose.pushPose();
        pose.translate(CONSOLE_PIVOT_X * PIXEL, CONSOLE_PIVOT_Y * PIXEL, CONSOLE_PIVOT_Z * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(CONSOLE_TILT_DEG));

        pose.pushPose();
        pose.translate((DIAL_X - CONSOLE_PIVOT_X) * PIXEL, (DIAL_Y - CONSOLE_PIVOT_Y) * PIXEL, (DIAL_Z - CONSOLE_PIVOT_Z) * PIXEL);
        pose.mulPose(Axis.YP.rotationDegrees(dialDeg));
        m.consoleDial().draw(buffers, cutout, pose.last(), frontLight, 0);
        pose.popPose();

        if (!active) {
            pose.pushPose();
            pose.translate((BTN_X - CONSOLE_PIVOT_X) * PIXEL, (BTN_Y - CONSOLE_PIVOT_Y) * PIXEL, (BTN_Z - CONSOLE_PIVOT_Z) * PIXEL);
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            pose.scale(1.30f, 1.10f, 1f);
            m.gemDim().draw(buffers, cutout, pose.last(), frontLight, 0);
            pose.popPose();
        }

        if (!crafted.isEmpty()) {
            pose.pushPose();
            pose.translate((OUT_WIN_X - CONSOLE_PIVOT_X) * PIXEL, (4.56f - CONSOLE_PIVOT_Y) * PIXEL, (OUT_WIN_Z - CONSOLE_PIVOT_Z) * PIXEL);
            int frameLight = active ? LightTexture.FULL_BRIGHT : frontLight;
            int frameTint = active ? 0 : INACTIVE_TINT;
            m.outputHighlight().draw(buffers, cutout, pose.last(), frameLight, frameTint);
            pose.popPose();

            pose.pushPose();
            pose.translate((OUT_WIN_X - CONSOLE_PIVOT_X) * PIXEL, (OUT_WIN_Y - CONSOLE_PIVOT_Y) * PIXEL, (OUT_WIN_Z - CONSOLE_PIVOT_Z) * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(180f));
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            float s = 1.75f * PIXEL;
            pose.scale(s, s, 0.004f);
            itemRenderer.renderStatic(crafted, ItemDisplayContext.GUI, itemLight, OverlayTexture.NO_OVERLAY,
                    pose, buffers, be.getLevel(), 30);
            pose.popPose();
        }
        pose.popPose();

        // 5. Vise workpiece clamped between upper deck vise jaws
        if (!crafted.isEmpty()) {
            pose.pushPose();
            pose.translate(VISE_X * PIXEL, VISE_Y * PIXEL, VISE_Z * PIXEL);
            pose.mulPose(Axis.YP.rotationDegrees(14f));
            pose.mulPose(Axis.XP.rotationDegrees(-24f));
            float vs = 2.05f * PIXEL;
            pose.scale(vs, vs, vs);
            itemRenderer.renderStatic(crafted, ItemDisplayContext.FIXED,
                    active ? LightTexture.FULL_BRIGHT : dimBlockLight(frontLight), OverlayTexture.NO_OVERLAY,
                    pose, buffers, be.getLevel(), 31);
            pose.popPose();
        }

        // 6. Emissive cryo-spark bursts on hammer impact
        if (sparkBurst > 0.01f && active) {
            renderCryoSparks(buffers, cutout, m.sparkVoxel(), pose, sparkBurst, age);
        }

        // 7. Miniature Copper Golem smith holding forging hammer behind anvil & vise
        float idleSwing = active ? Mth.sin(time * 0.09f) * 0.08f : 0f;
        float rightX = crafting ? (-1.05f + strikeSwing * 0.72f) : (active ? (-0.95f + idleSwing) : -0.45f);
        float leftX = crafting ? (-0.85f + Mth.clamp(strikeSwing, 0f, 0.3f) * 0.25f) : (active ? -0.75f : -0.40f);
        float headYaw = crafting ? (0.18f + strikeSwing * 0.10f) : (active ? (0.12f + Mth.sin(time * 0.05f) * 0.14f) : 0.08f);
        float bow = crafting ? (0.18f + Math.max(0f, strikeSwing) * 0.28f) : (active ? 0.10f : 0.14f);

        CopperGolemPuppet.Arms arms = new CopperGolemPuppet.Arms(
                rightX, 0.16f, leftX, -0.14f, headYaw,
                p -> m.hammer().draw(buffers, cutout, p.last(), frontLight, 0),
                null
        );
        CopperGolemPuppet.Anim anim = new CopperGolemPuppet.Anim(active ? time * 0.1f : 0f, false, false, bow);
        CopperGolemPuppet.render(pose, buffers, frontLight, SMITH_POS, SMITH_FWD, UP, 0.24f, anim, 0, null, arms);

        pose.popPose();
    }

    private static void renderCryoSparks(MultiBufferSource buffers, RenderType cutout, Baked spark,
                                         PoseStack pose, float burst, float age) {
        float travel = 1f - burst;
        for (int i = 0; i < 6; i++) {
            float angle = (i * 60f + age * 11f) * Mth.DEG_TO_RAD;
            float dist = (0.35f + travel * 1.45f) * PIXEL;
            float dx = Mth.cos(angle) * dist;
            float dz = Mth.sin(angle) * dist;
            float dy = (0.25f + travel * 1.35f - travel * travel * 0.85f) * PIXEL;
            pose.pushPose();
            pose.translate(SPARK_X * PIXEL + dx, SPARK_Y * PIXEL + dy, SPARK_Z * PIXEL + dz);
            float scale = 0.85f * burst + 0.10f;
            pose.scale(scale, scale, scale);
            spark.draw(buffers, cutout, pose.last(), LightTexture.FULL_BRIGHT, 0);
            pose.popPose();
        }
    }

    private static int dimBlockLight(int packed) {
        return LightTexture.pack(Math.max(0, LightTexture.block(packed) / 2), LightTexture.sky(packed));
    }
}
