package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.client.render.Baked;
import com.golemlogix.client.render.PixelMesh;
import com.golemlogix.client.render.Sprites;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;
import static com.golemlogix.client.render.PixelMesh.smoothstep;

/**
 * Dynamic interior and doors of the 2x2 Copper Drive Bay cabinet:
 * ten cassettes (label colour = disk capacity, four LEDs = fill level) with spinning tape reels and glowing windings,
 * copper archivist golems patrolling the shelves through swinging brass saloon doors, pulsing front runes, and two
 * hinged glass display doors that swing open while the GUI is open.
 * <p>
 * Coordinates are in cabinet pixels ({@code 1/16} block): X left-to-right from the front ({@code 0..32}), Y up ({@code 0..32}),
 * Z inward from the front.
 */
public class DriveBayRenderer implements BlockEntityRenderer<CopperDriveBayBlockEntity> {
    private static final ResourceLocation CASSETTE = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/block/st16_cab_cassette.png");
    private static final ResourceLocation REEL = entityTex("bay_reel");
    private static final ResourceLocation TAPE = entityTex("bay_tape");
    private static final ResourceLocation TAPE_GLOW = entityTex("bay_tape_glow");
    private static final ResourceLocation WHITE = entityTex("bay_white");
    private static final ResourceLocation RUNES = entityTex("bay_runes_glow");
    private static final ResourceLocation GLASS_DISPLAY = PixelMesh.modBlock("st16_cab_glass_d");
    private static final ResourceLocation GLASS_GAUGE = PixelMesh.modBlock("st16_cab_glass_g");
    private static final ResourceLocation BRASS = PixelMesh.modBlock("j16_brass");

    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final Vector3f FWD_RIGHT = new Vector3f(-1f, 0f, 0f);
    private static final Vector3f FWD_LEFT = new Vector3f(1f, 0f, 0f);
    private static final Vector3f GOLEM_AT = new Vector3f();

    /** Label colours by capacity (1k, 4k, 16k, 64k, 256k): item disks are metals, fluid disks cold tints. */
    private static final int[] ITEM_LABEL = {0xFFD9803A, 0xFF9AA4B4, 0xFFF0C850, 0xFF55E6E0, 0xFFA070FF};
    private static final int[] FLUID_LABEL = {0xFF7AC8FF, 0xFFC4ECFF, 0xFF3E7CE6, 0xFF2A50B8, 0xFFD070FF};
    /** Cryo-Source capillary sight-tube palette (empty slot shows dark trough only). */
    private static final int TUBE_GLASS = 0xFF142228;
    private static final int TUBE_BRASS = 0xFFC8922E;
    private static final int TUBE_FROST_CYAN = 0xFF6EF0FF;
    private static final int TUBE_FROST_AMBER = 0xFFFFC458;
    private static final int TUBE_FROST_CRIMSON = 0xFFFF5244;
    private static final int CASSETTE_SIDE_TINT = 0xFF7C3A1E;
    private static final int SALOON_BRASS = 0xFFB8862B;
    private static final int SALOON_PANEL = 0xFF6A4A1A;

    /** Cassette and reel layout inside each shelf cell. */
    private static final float COL0 = 8.0f, COL1 = 16.0f, CASSETTE_W = 7.0f, CASSETTE_H = 4.0f;
    private static final float Z_FRONT = 3.60f, Z_BACK = 12.5f;
    private static final float REEL_R = 1.12f, REEL_DY = 2.08f, REEL_X0 = 1.85f, REEL_X1 = 5.15f;
    private static final float SHELF_TOP = 28f, SHELF_PITCH = 4.8f, SHELF_FLOOR_OFFSET = 0.5f;
    /** Partition doorways (centre X, height above shelf, Z span from glass into cabinet). */
    private static final float DOOR_X = 15.5f, DOOR_H = 3.4f, DOOR_Z0 = 2.5f, DOOR_Z1 = 6.0f;
    private static final int[] GOLEM_ROWS = {0, 2, 4};
    /** Display and gauge glass door vertical bounds and depth. */
    private static final float GLASS_Z = 0.8f, GLASS_Y0 = 4f, GLASS_Y1 = 28f;
    /** Distance within which sub-pixel spinning reels, swinging saloon doors, and 0.115-scale internal archivists animate. */
    private static final double DETAIL_SIGHT_SQ = 22.0 * 22.0;

    private static RenderType cassetteType, whiteType, tapeType, tapeGlowType, reelType, runesType;

    private static RenderType cassetteType() {
        return cassetteType != null ? cassetteType : (cassetteType = RenderType.entityCutoutNoCull(CASSETTE));
    }

    private static RenderType whiteType() {
        return whiteType != null ? whiteType : (whiteType = RenderType.entityCutoutNoCull(WHITE));
    }

    private static RenderType tapeType() {
        return tapeType != null ? tapeType : (tapeType = RenderType.entityCutoutNoCull(TAPE));
    }

    private static RenderType tapeGlowType() {
        return tapeGlowType != null ? tapeGlowType : (tapeGlowType = RenderType.eyes(TAPE_GLOW));
    }

    private static RenderType reelType() {
        return reelType != null ? reelType : (reelType = RenderType.entityCutoutNoCull(REEL));
    }

    private static RenderType runesType() {
        return runesType != null ? runesType : (runesType = RenderType.eyes(RUNES));
    }

    private record StaticMeshes(int epoch, boolean detail, int atlasEpoch,
                                Baked fronts, Baked bodiesAndTubes, Baked litFluid) {
    }

    private record ClosedDoorMeshes(int atlasEpoch, Baked closedDoorBrass, Baked closedDoorGlass) {
    }

    private static ClosedDoorMeshes closedDoors;

    public static void clearBaked() {
        closedDoors = null;
    }

    private static ClosedDoorMeshes closedDoors() {
        int atlasEpoch = Sprites.atlasEpoch();
        if (closedDoors == null || closedDoors.atlasEpoch() != atlasEpoch) {
            TextureAtlasSprite brassSprite = PixelMesh.sprite(BRASS);
            var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            TextureAtlasSprite displayGlass = atlas.apply(GLASS_DISPLAY);
            TextureAtlasSprite gaugeGlass = atlas.apply(GLASS_GAUGE);
            Baked brassMesh = Baked.bake((vc, pose) -> {
                PoseStack.Pose p = pose.last();
                emitGlassDoorBrass(vc, p, 0, 7.5f, 16f, 1f, brassSprite, 0f);
                emitGlassDoorBrass(vc, p, 0, 29.5f, 4f, -1f, brassSprite, 0f);
            });
            Baked glassMesh = Baked.bake((vc, pose) -> {
                PoseStack.Pose p = pose.last();
                emitGlassDoorPane(vc, p, 0, 7.5f, 16f, 1f, displayGlass, 0f);
                emitGlassDoorPane(vc, p, 0, 29.5f, 4f, -1f, gaugeGlass, 0f);
            });
            closedDoors = new ClosedDoorMeshes(atlasEpoch, brassMesh, glassMesh);
        }
        return closedDoors;
    }

    public DriveBayRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static ResourceLocation entityTex(String name) {
        return ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/" + name + ".png");
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public AABB getRenderBoundingBox(CopperDriveBayBlockEntity be) {
        BlockPos p = be.getBlockPos();
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CopperDriveBayBlock.FACING)) {
            return new AABB(p);
        }
        Direction right = CopperDriveBayBlock.rightOf(state.getValue(CopperDriveBayBlock.FACING));
        return new AABB(p).minmax(new AABB(p.relative(right).above())).inflate(0.25);
    }

    private static float shelfBottomY(int row) {
        return SHELF_TOP - SHELF_PITCH * (row + 1) + SHELF_FLOOR_OFFSET;
    }

    private static float slotX(int slot) {
        return slot % 2 == 0 ? COL0 : COL1;
    }

    @Override
    public void render(CopperDriveBayBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CopperDriveBayBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(CopperDriveBayBlock.FACING);
        // The cabinet's back, sides, top, and bottom are opaque chunk blocks: when closed and viewed from behind, nothing inside is visible.
        if (be.door <= 0.001f && be.doorPrev <= 0.001f
                && !MachineParts.isFaceVisible(pose, 0.5f + 0.5f * facing.getStepX(), 1.0f, 0.5f + 0.5f * facing.getStepZ(), facing, -0.15f)) {
            return;
        }

        Direction right = CopperDriveBayBlock.rightOf(facing);
        double distSq = MachineParts.cameraDistSq(pose, 0.5f + 0.5f * right.getStepX(), 1.0f, 0.5f + 0.5f * right.getStepZ());
        boolean detail = distSq < DETAIL_SIGHT_SQ;
        boolean active = state.getValue(GolemProperties.ACTIVE);
        float time = (be.getLevel().getGameTime() % 72000L) + partialTick;

        pose.pushPose();
        Quads.faceModel(pose, facing);
        PoseStack.Pose p = pose.last();

        if (be.getMask() != 0) {
            renderCassettes(be, p, buffers, light, active, detail, time);
        }
        boolean walking = active && be.getMask() != 0;
        if (detail) {
            renderSaloonDoors(p, buffers, light, walking, time);
            if (walking) {
                renderArchivistGolems(pose, buffers, light, time);
            }
        }
        if (active) {
            // pulsing runes on the plinth and top beam
            float pulse = 0.55f + 0.45f * Mth.sin(time * 0.09f);
            int a = (int) (255 * pulse);
            front(buffers.getBuffer(runesType()), p, 0f, 0f, 32f, 32f, -0.03f, 0f, 0f, 1f, 1f,
                    (a << 24) | 0xFFFFFF, LightTexture.FULL_BRIGHT);
        }
        // hinged display and gauge glass doors
        float ease = smoothstep(Mth.lerp(partialTick, be.doorPrev, be.door));
        if (ease <= 0.001f) {
            ClosedDoorMeshes doors = closedDoors();
            doors.closedDoorBrass().draw(buffers, Sprites.blocksCutoutNoCull(), p, light, 0);
            doors.closedDoorGlass().draw(buffers, Sprites.blocksTranslucent(), p, light, 0);
        } else {
            renderGlassDoor(p, buffers, light, 7.5f, 16f, 1f, BRASS, GLASS_DISPLAY, ease * 105f);
            renderGlassDoor(p, buffers, light, 29.5f, 4f, -1f, BRASS, GLASS_GAUGE, ease * 100f);
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------------------------- cassettes (batched by texture)

    private static int tubeColor(float fill) {
        if (fill < 0.65f) {
            return TUBE_FROST_CYAN;
        }
        return fill <= 0.85f ? TUBE_FROST_AMBER : TUBE_FROST_CRIMSON;
    }

    /** Builds or returns cached static cassette geometry (fronts, bodies+trough/caps, and lit cryo column) for this BE. */
    private static StaticMeshes staticMeshes(CopperDriveBayBlockEntity be, boolean detail) {
        int atlasEpoch = Sprites.atlasEpoch();
        int epoch = be.clientCacheEpoch;
        if (be.clientBakedCache instanceof StaticMeshes cached
                && cached.epoch() == epoch
                && cached.detail() == detail
                && cached.atlasEpoch() == atlasEpoch) {
            return cached;
        }
        Baked fronts = Baked.bake((vc, pose) -> {
            PoseStack.Pose p = pose.last();
            for (int slot = 0; slot < CopperDriveBayBlockEntity.SLOTS; slot++) {
                if (be.clientTier[slot] < 0) {
                    continue;
                }
                float x0 = slotX(slot), x1 = x0 + CASSETTE_W;
                float y0 = shelfBottomY(slot / 2), y1 = y0 + CASSETTE_H;
                front(vc, p, x0, y0, x1, y1, Z_FRONT, 0f, 0f, 1f, 1f, 0xFFFFFFFF, 0);
            }
        });
        Baked bodiesAndTubes = Baked.bake((vc, pose) -> {
            PoseStack.Pose p = pose.last();
            for (int slot = 0; slot < CopperDriveBayBlockEntity.SLOTS; slot++) {
                int tier = be.clientTier[slot];
                if (tier < 0) {
                    continue;
                }
                float x0 = slotX(slot), x1 = x0 + CASSETTE_W;
                float y0 = shelfBottomY(slot / 2), y1 = y0 + CASSETTE_H;
                int label = (be.clientFluid[slot] ? FLUID_LABEL : ITEM_LABEL)[tier];
                if (detail) {
                    sides(vc, p, x0, y0, x1, y1, Z_FRONT, Z_BACK, CASSETTE_SIDE_TINT, 0);
                    sides(vc, p, x0 + 0.90f, y0 + 0.08f, x0 + 1.38f, y0 + 0.78f, Z_FRONT - 0.09f, Z_FRONT, TUBE_BRASS, 0);
                    sides(vc, p, x1 - 1.38f, y0 + 0.08f, x1 - 0.90f, y0 + 0.78f, Z_FRONT - 0.09f, Z_FRONT, TUBE_BRASS, 0);
                }
                front(vc, p, x0 + 0.5f, y1 - 0.82f, x1 - 0.5f, y1 - 0.24f, Z_FRONT - 0.03f, 0.5f, 0.5f, 0.5f, 0.5f, label, 0);
                // Recessed frosted-glass Cryo-Source capillary sight-tube: dark glass trough + left/right brass end-caps
                front(vc, p, x0 + 1.35f, y0 + 0.14f, x1 - 1.35f, y0 + 0.72f, Z_FRONT - 0.03f, 0.5f, 0.5f, 0.5f, 0.5f, TUBE_GLASS, 0);
                front(vc, p, x0 + 0.90f, y0 + 0.08f, x0 + 1.38f, y0 + 0.78f, Z_FRONT - 0.09f, 0.5f, 0.5f, 0.5f, 0.5f, TUBE_BRASS, 0);
                front(vc, p, x1 - 1.38f, y0 + 0.08f, x1 - 0.90f, y0 + 0.78f, Z_FRONT - 0.09f, 0.5f, 0.5f, 0.5f, 0.5f, TUBE_BRASS, 0);
            }
        });
        Baked litFluid = Baked.bake((vc, pose) -> {
            PoseStack.Pose p = pose.last();
            for (int slot = 0; slot < CopperDriveBayBlockEntity.SLOTS; slot++) {
                if (be.clientTier[slot] < 0) {
                    continue;
                }
                float fill = Mth.clamp(be.clientFill[slot], 0f, 1f);
                if (fill <= 0f) {
                    continue;
                }
                float x0 = slotX(slot), x1 = x0 + CASSETTE_W;
                float y0 = shelfBottomY(slot / 2);
                float colX0 = x0 + 1.40f;
                float colW = Math.max(0.08f, ((x1 - 1.40f) - colX0) * fill);
                front(vc, p, colX0, y0 + 0.21f, colX0 + colW, y0 + 0.65f, Z_FRONT - 0.06f, 0.5f, 0.5f, 0.5f, 0.5f,
                        tubeColor(fill), LightTexture.FULL_BRIGHT);
            }
        });
        StaticMeshes meshes = new StaticMeshes(epoch, detail, atlasEpoch, fronts, bodiesAndTubes, litFluid);
        be.clientBakedCache = meshes;
        return meshes;
    }

    /** Draws all installed cassettes in texture-batched passes, replaying cached static geometry and animating tape reels. */
    private static void renderCassettes(CopperDriveBayBlockEntity be, PoseStack.Pose p, MultiBufferSource buffers,
                                        int light, boolean active, boolean detail, float time) {
        StaticMeshes meshes = staticMeshes(be, detail);
        meshes.fronts().draw(buffers, cassetteType(), p, light, 0);
        RenderType wt = whiteType();
        meshes.bodiesAndTubes().draw(buffers, wt, p, light, 0);
        meshes.litFluid().draw(buffers, wt, p, LightTexture.FULL_BRIGHT, 0);
        if (detail) {
            renderTapeWindings(be, p, buffers.getBuffer(tapeType()), light, active, time);
            if (active) {
                renderTapeGlow(be, p, buffers.getBuffer(tapeGlowType()), time);
            }
            renderReels(be, p, buffers.getBuffer(reelType()), light, active, time);
        }
    }

    private static void renderTapeWindings(CopperDriveBayBlockEntity be, PoseStack.Pose p, VertexConsumer tape,
                                           int light, boolean active, float time) {
        for (int slot = 0; slot < CopperDriveBayBlockEntity.SLOTS; slot++) {
            if (be.clientTier[slot] < 0) {
                continue;
            }
            float x0 = slotX(slot);
            float cy = shelfBottomY(slot / 2) + CASSETTE_H - REEL_DY;
            float fill = be.clientFill[slot];
            float spin = active ? time * 7f + slot * 29f : slot * 29f;
            spun(tape, p, x0 + REEL_X0, cy, 0.48f + 0.60f * fill, Z_FRONT - 0.06f, spin, 0xFFFFFFFF, light);
            spun(tape, p, x0 + REEL_X1, cy, 1.08f - 0.60f * fill, Z_FRONT - 0.06f, -spin, 0xFFFFFFFF, light);
        }
    }

    private static void renderTapeGlow(CopperDriveBayBlockEntity be, PoseStack.Pose p, VertexConsumer glow, float time) {
        for (int slot = 0; slot < CopperDriveBayBlockEntity.SLOTS; slot++) {
            if (be.clientTier[slot] < 0) {
                continue;
            }
            float x0 = slotX(slot);
            float cy = shelfBottomY(slot / 2) + CASSETTE_H - REEL_DY;
            float fill = be.clientFill[slot];
            float spin = time * 7f + slot * 29f;
            spun(glow, p, x0 + REEL_X0, cy, 0.48f + 0.60f * fill, Z_FRONT - 0.08f, spin, 0xFFFFFFFF, LightTexture.FULL_BRIGHT);
            spun(glow, p, x0 + REEL_X1, cy, 1.08f - 0.60f * fill, Z_FRONT - 0.08f, -spin, 0xFFFFFFFF, LightTexture.FULL_BRIGHT);
        }
    }

    private static void renderReels(CopperDriveBayBlockEntity be, PoseStack.Pose p, VertexConsumer reel,
                                    int light, boolean active, float time) {
        for (int slot = 0; slot < CopperDriveBayBlockEntity.SLOTS; slot++) {
            if (be.clientTier[slot] < 0) {
                continue;
            }
            float x0 = slotX(slot);
            float cy = shelfBottomY(slot / 2) + CASSETTE_H - REEL_DY;
            float spin = active ? time * 7f + slot * 29f : slot * 29f;
            spun(reel, p, x0 + REEL_X0, cy, REEL_R, Z_FRONT - 0.11f, spin, 0xFFFFFFFF, light);
            spun(reel, p, x0 + REEL_X1, cy, REEL_R, Z_FRONT - 0.11f, -spin * 1.1f, 0xFFFFFFFF, light);
        }
    }

    // ------------------------------------------------------------------------------------- partition doors & archivists

    /** Horizontal position of patrolling archivist {@code i} in cabinet pixels. */
    private static float golemX(int i, float time) {
        float phase = (time * 0.0095f + i * 0.37f) % 2f;
        float t = smoothstep(phase < 1f ? phase : 2f - phase);
        return 9.2f + 13.6f * t;
    }

    /** Brass saloon doors in the centre partition between columns: swing open as a patrolling archivist approaches. */
    private static void renderSaloonDoors(PoseStack.Pose p, MultiBufferSource buffers, int light, boolean walking, float time) {
        VertexConsumer vc = buffers.getBuffer(whiteType());
        float half = (DOOR_Z1 - DOOR_Z0) / 2f;
        for (int r = 0; r < 5; r++) {
            float yb = shelfBottomY(r);
            float open = 0f;
            for (int i = 0; walking && i < GOLEM_ROWS.length; i++) {
                if (GOLEM_ROWS[i] == r) {
                    float dx = Math.abs(golemX(i, time) - DOOR_X);
                    open = smoothstep(Mth.clamp(1f - (dx - 1.2f) / 1.6f, 0f, 1f));
                }
            }
            float a = open * 80f * Mth.DEG_TO_RAD;
            float y0 = yb + 0.3f, y1 = yb + DOOR_H - 0.4f;
            for (int side = 0; side < 2; side++) {
                float hz = side == 0 ? DOOR_Z0 : DOOR_Z1, dir = side == 0 ? 1f : -1f;
                float tipX = DOOR_X + Mth.sin(a) * half, tipZ = hz + dir * Mth.cos(a) * half;
                saloonLeaf(vc, p, DOOR_X, hz, tipX, tipZ, y0, y1, light);
            }
        }
    }

    private static void saloonLeaf(VertexConsumer vc, PoseStack.Pose p, float hx, float hz, float tx, float tz, float y0, float y1, int light) {
        verticalQuad(vc, p, hx, hz, tx, tz, y0, y1, SALOON_BRASS, light);
        float ix0 = hx + (tx - hx) * 0.2f, iz0 = hz + (tz - hz) * 0.2f;
        float ix1 = hx + (tx - hx) * 0.8f, iz1 = hz + (tz - hz) * 0.8f;
        verticalQuad(vc, p, ix0 - 0.03f, iz0, ix1 - 0.03f, iz1, y0 + 0.4f, y1 - 0.4f, SALOON_PANEL, light);
        verticalQuad(vc, p, ix0 + 0.03f, iz0, ix1 + 0.03f, iz1, y0 + 0.4f, y1 - 0.4f, SALOON_PANEL, light);
    }

    /** Three copper archivists patrolling shelves 0, 2, and 4 carrying crates left-to-right. */
    private static void renderArchivistGolems(PoseStack pose, MultiBufferSource buffers, int light, float time) {
        for (int i = 0; i < GOLEM_ROWS.length; i++) {
            float phase = (time * 0.0095f + i * 0.37f) % 2f;
            boolean toRight = phase < 1f;
            float x = golemX(i, time);
            float y = shelfBottomY(GOLEM_ROWS[i]);
            GOLEM_AT.set((16f - x) * PIXEL, y * PIXEL, 2.90f * PIXEL);
            CopperGolemPuppet.render(pose, buffers, light, GOLEM_AT, toRight ? FWD_RIGHT : FWD_LEFT, UP,
                    0.115f, time * 0.42f + i * 2f, true, toRight, 0f, i);
        }
    }

    // ------------------------------------------------------------------------------------- hinged glass doors

    /** Hinged cabinet door: brass frame and handle (cutout), followed by translucent display/gauge glass. */
    private static void renderGlassDoor(PoseStack.Pose p, MultiBufferSource buffers, int light, float hinge, float width, float dir,
                                        ResourceLocation brassTex, ResourceLocation glassTex, float angle) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite glass = atlas.apply(glassTex);
        TextureAtlasSprite brass = atlas.apply(brassTex);
        emitGlassDoorBrass(buffers.getBuffer(Sprites.blocksCutoutNoCull()),
                p, light, hinge, width, dir, brass, angle);
        emitGlassDoorPane(buffers.getBuffer(Sprites.blocksTranslucent()),
                p, light, hinge, width, dir, glass, angle);
    }

    private static void emitGlassDoorBrass(VertexConsumer vc, PoseStack.Pose p, int light, float hinge, float width, float dir,
                                           TextureAtlasSprite brass, float angle) {
        float c = Mth.cos(angle * Mth.DEG_TO_RAD), s = Mth.sin(angle * Mth.DEG_TO_RAD);
        float f = Math.min(0.7f, width * 0.15f);
        for (int side = -1; side <= 1; side += 2) {
            float t = side * 0.12f;
            boolean front = side < 0;
            doorStrip(vc, p, hinge, dir, c, s, 0f, width, GLASS_Y1 - f, GLASS_Y1, t, front, brass, light);
            doorStrip(vc, p, hinge, dir, c, s, 0f, width, GLASS_Y0, GLASS_Y0 + f, t, front, brass, light);
            doorStrip(vc, p, hinge, dir, c, s, 0f, f, GLASS_Y0, GLASS_Y1, t, front, brass, light);
            doorStrip(vc, p, hinge, dir, c, s, width - f, width, GLASS_Y0, GLASS_Y1, t, front, brass, light);
            doorStrip(vc, p, hinge, dir, c, s, f, width - f, 15.7f, 16.3f, t, front, brass, light);
        }
        // handle bracket at the free edge (both outer and inner faces so it stays solid when swung open)
        float h0 = width - Math.min(2.2f, width * 0.45f), h1 = h0 + 0.7f;
        doorStrip(vc, p, hinge, dir, c, s, h0, h1, 14f, 18f, -0.9f, true, brass, light);
        doorStrip(vc, p, hinge, dir, c, s, h0, h1, 14f, 18f, -0.5f, false, brass, light);
        doorStrip(vc, p, hinge, dir, c, s, h0, h1, 14f, 14.5f, -0.75f, true, brass, light);
        doorStrip(vc, p, hinge, dir, c, s, h0, h1, 14f, 14.5f, -0.65f, false, brass, light);
    }

    private static void emitGlassDoorPane(VertexConsumer gv, PoseStack.Pose p, int light, float hinge, float width, float dir,
                                          TextureAtlasSprite glass, float angle) {
        float c = Mth.cos(angle * Mth.DEG_TO_RAD), s = Mth.sin(angle * Mth.DEG_TO_RAD);
        float f = Math.min(0.7f, width * 0.15f);
        float d1 = width - f;
        float u0 = glass.getU(f / width), u1 = glass.getU(1f - f / width);
        float v0 = glass.getV(f / (GLASS_Y1 - GLASS_Y0)), v1 = glass.getV(1f - f / (GLASS_Y1 - GLASS_Y0));
        if (dir < 0) {
            float tmp = u0;
            u0 = u1;
            u1 = tmp;
        }
        for (int side = -1; side <= 1; side += 2) {
            float t = side * 0.04f;
            float ax = hinge + dir * (f * c + t * s), az = GLASS_Z - f * s + t * c;
            float bx = hinge + dir * (d1 * c + t * s), bz = GLASS_Z - d1 * s + t * c;
            doorQuad(gv, p, ax, az, bx, bz, GLASS_Y0 + f, GLASS_Y1 - f, u0, v0, u1, v1, dir, c, s, side < 0, light);
        }
    }

    private static void doorStrip(VertexConsumer vc, PoseStack.Pose p, float hinge, float dir, float c, float s,
                                  float d0, float d1, float y0, float y1, float t, boolean front, TextureAtlasSprite sprite, int light) {
        float ax = hinge + dir * (d0 * c + t * s), az = GLASS_Z - d0 * s + t * c;
        float bx = hinge + dir * (d1 * c + t * s), bz = GLASS_Z - d1 * s + t * c;
        float u0 = sprite.getU(0f), u1 = sprite.getU(Math.min(1f, (d1 - d0) * PIXEL));
        float v0 = sprite.getV(0f), v1 = sprite.getV(Math.min(1f, (y1 - y0) * PIXEL));
        doorQuad(vc, p, ax, az, bx, bz, y0, y1, u0, v0, u1, v1, dir, c, s, front, light);
    }

    /**
     * Emits one face of a hinged door quad with outward CCW winding and rotated outward normal in local space,
     * accounting for door direction ({@code dir > 0} left door, {@code dir < 0} right door) and side ({@code front} vs back).
     */
    private static void doorQuad(VertexConsumer vc, PoseStack.Pose p,
                                 float ax, float az, float bx, float bz,
                                 float y0, float y1, float u0, float v0, float u1, float v1,
                                 float dir, float c, float s, boolean front, int light) {
        float nx = (front ? 1f : -1f) * dir * s;
        float nz = (front ? -1f : 1f) * c;
        if ((dir > 0f) == front) {
            vertex(vc, p, ax, y0, az, u0, v1, 0xFFFFFFFF, light, nx, 0f, nz);
            vertex(vc, p, bx, y0, bz, u1, v1, 0xFFFFFFFF, light, nx, 0f, nz);
            vertex(vc, p, bx, y1, bz, u1, v0, 0xFFFFFFFF, light, nx, 0f, nz);
            vertex(vc, p, ax, y1, az, u0, v0, 0xFFFFFFFF, light, nx, 0f, nz);
        } else {
            vertex(vc, p, bx, y0, bz, u1, v1, 0xFFFFFFFF, light, nx, 0f, nz);
            vertex(vc, p, ax, y0, az, u0, v1, 0xFFFFFFFF, light, nx, 0f, nz);
            vertex(vc, p, ax, y1, az, u0, v0, 0xFFFFFFFF, light, nx, 0f, nz);
            vertex(vc, p, bx, y1, bz, u1, v0, 0xFFFFFFFF, light, nx, 0f, nz);
        }
    }

    // ------------------------------------------------------------------------ primitives in cabinet coordinates

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int color, int light, float nx, float ny, float nz) {
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        float lx = (16f - x) * PIXEL, ly = y * PIXEL, lz = z * PIXEL;
        float tnx = nm.m00() * nx + nm.m10() * ny + nm.m20() * nz;
        float tny = nm.m01() * nx + nm.m11() * ny + nm.m21() * nz;
        float tnz = nm.m02() * nx + nm.m12() * ny + nm.m22() * nz;
        vc.addVertex(
                        m.m00() * lx + m.m10() * ly + m.m20() * lz + m.m30(),
                        m.m01() * lx + m.m11() * ly + m.m21() * lz + m.m31(),
                        m.m02() * lx + m.m12() * ly + m.m22() * lz + m.m32())
                .setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(tnx, tny, tnz);
    }

    private static void front(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float x1, float y1, float z,
                              float u0, float v0, float u1, float v1, int color, int light) {
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        float tnx = -nm.m20(), tny = -nm.m21(), tnz = -nm.m22();
        float lx0 = (16f - x0) * PIXEL, lx1 = (16f - x1) * PIXEL;
        float ly0 = y0 * PIXEL, ly1 = y1 * PIXEL, lz = z * PIXEL;
        int ov = OverlayTexture.NO_OVERLAY;
        vc.addVertex(m.m00() * lx0 + m.m10() * ly1 + m.m20() * lz + m.m30(), m.m01() * lx0 + m.m11() * ly1 + m.m21() * lz + m.m31(), m.m02() * lx0 + m.m12() * ly1 + m.m22() * lz + m.m32())
                .setColor(color).setUv(u0, v0).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
        vc.addVertex(m.m00() * lx1 + m.m10() * ly1 + m.m20() * lz + m.m30(), m.m01() * lx1 + m.m11() * ly1 + m.m21() * lz + m.m31(), m.m02() * lx1 + m.m12() * ly1 + m.m22() * lz + m.m32())
                .setColor(color).setUv(u1, v0).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
        vc.addVertex(m.m00() * lx1 + m.m10() * ly0 + m.m20() * lz + m.m30(), m.m01() * lx1 + m.m11() * ly0 + m.m21() * lz + m.m31(), m.m02() * lx1 + m.m12() * ly0 + m.m22() * lz + m.m32())
                .setColor(color).setUv(u1, v1).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
        vc.addVertex(m.m00() * lx0 + m.m10() * ly0 + m.m20() * lz + m.m30(), m.m01() * lx0 + m.m11() * ly0 + m.m21() * lz + m.m31(), m.m02() * lx0 + m.m12() * ly0 + m.m22() * lz + m.m32())
                .setColor(color).setUv(u0, v1).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
    }

    private static void spun(VertexConsumer vc, PoseStack.Pose pose, float cx, float cy, float half, float z, float angle,
                             int color, int light) {
        float c = Mth.cos(angle * Mth.DEG_TO_RAD) * half, s = Mth.sin(angle * Mth.DEG_TO_RAD) * half;
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        float tnx = -nm.m20(), tny = -nm.m21(), tnz = -nm.m22();
        float lz = z * PIXEL;
        int ov = OverlayTexture.NO_OVERLAY;
        float ax = (16f - (cx - c - s)) * PIXEL, ay = (cy - s + c) * PIXEL;
        float bx = (16f - (cx + c - s)) * PIXEL, by = (cy + s + c) * PIXEL;
        float dx = (16f - (cx + c + s)) * PIXEL, dy = (cy + s - c) * PIXEL;
        float ex = (16f - (cx - c + s)) * PIXEL, ey = (cy - s - c) * PIXEL;
        vc.addVertex(m.m00() * ax + m.m10() * ay + m.m20() * lz + m.m30(), m.m01() * ax + m.m11() * ay + m.m21() * lz + m.m31(), m.m02() * ax + m.m12() * ay + m.m22() * lz + m.m32())
                .setColor(color).setUv(0f, 0f).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
        vc.addVertex(m.m00() * bx + m.m10() * by + m.m20() * lz + m.m30(), m.m01() * bx + m.m11() * by + m.m21() * lz + m.m31(), m.m02() * bx + m.m12() * by + m.m22() * lz + m.m32())
                .setColor(color).setUv(1f, 0f).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
        vc.addVertex(m.m00() * dx + m.m10() * dy + m.m20() * lz + m.m30(), m.m01() * dx + m.m11() * dy + m.m21() * lz + m.m31(), m.m02() * dx + m.m12() * dy + m.m22() * lz + m.m32())
                .setColor(color).setUv(1f, 1f).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
        vc.addVertex(m.m00() * ex + m.m10() * ey + m.m20() * lz + m.m30(), m.m01() * ex + m.m11() * ey + m.m21() * lz + m.m31(), m.m02() * ex + m.m12() * ey + m.m22() * lz + m.m32())
                .setColor(color).setUv(0f, 1f).setOverlay(ov).setLight(light).setNormal(tnx, tny, tnz);
    }

    private static void sides(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float x1, float y1, float z0, float z1,
                              int color, int light) {
        // top
        vertex(vc, pose, x0, y1, z0, 0.5f, 0.5f, color, light, 0, 1, 0);
        vertex(vc, pose, x1, y1, z0, 0.5f, 0.5f, color, light, 0, 1, 0);
        vertex(vc, pose, x1, y1, z1, 0.5f, 0.5f, color, light, 0, 1, 0);
        vertex(vc, pose, x0, y1, z1, 0.5f, 0.5f, color, light, 0, 1, 0);
        // bottom
        vertex(vc, pose, x0, y0, z1, 0.5f, 0.5f, color, light, 0, -1, 0);
        vertex(vc, pose, x1, y0, z1, 0.5f, 0.5f, color, light, 0, -1, 0);
        vertex(vc, pose, x1, y0, z0, 0.5f, 0.5f, color, light, 0, -1, 0);
        vertex(vc, pose, x0, y0, z0, 0.5f, 0.5f, color, light, 0, -1, 0);
        // left and right
        vertex(vc, pose, x0, y1, z1, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, pose, x0, y1, z0, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, pose, x0, y0, z0, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, pose, x0, y0, z1, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, pose, x1, y1, z0, 0.5f, 0.5f, color, light, -1, 0, 0);
        vertex(vc, pose, x1, y1, z1, 0.5f, 0.5f, color, light, -1, 0, 0);
        vertex(vc, pose, x1, y0, z1, 0.5f, 0.5f, color, light, -1, 0, 0);
        vertex(vc, pose, x1, y0, z0, 0.5f, 0.5f, color, light, -1, 0, 0);
    }

    private static void verticalQuad(VertexConsumer vc, PoseStack.Pose p, float x0, float z0, float x1, float z1,
                                     float y0, float y1, int color, int light) {
        vertex(vc, p, x0, y1, z0, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, p, x1, y1, z1, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, p, x1, y0, z1, 0.5f, 0.5f, color, light, 1, 0, 0);
        vertex(vc, p, x0, y0, z0, 0.5f, 0.5f, color, light, 1, 0, 0);
    }
}
