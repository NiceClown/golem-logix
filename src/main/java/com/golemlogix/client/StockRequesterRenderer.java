package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.StockRequesterBlockEntity;
import com.golemlogix.client.render.PixelMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.golemlogix.client.render.PixelMesh.PIXEL;

/**
 * Copper Order Ledger: the Storekeeper, a small copper golem standing behind the lectern. While an order is being
 * crafted it bends over the book and scribbles; otherwise it waits and glances round the workshop. Periodically it turns
 * a page. A poppy on its head shows worst order status: red blinking (missing ingredients), yellow (no pattern), green (all fine).
 */
public class StockRequesterRenderer implements BlockEntityRenderer<StockRequesterBlockEntity> {
    /** 16x16 canopy-roofed booth storekeeper standing well behind the tilted ledger desk (fits under y=14 canopy). */
    private static final float SCALE = 0.24f, FEET_Y = 6f, FEET_Z = 12.2f;

    private static final ResourceLocation STEM = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/dev_ledger_flower_stem.png");
    private static final ResourceLocation PETALS = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/dev_ledger_flower_petals.png");
    private static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "textures/entity/dev_ledger_page.png");
    /** A page is turned every PAGE_EVERY ticks (twice as often while writing); the turn takes PAGE_TICKS. */
    private static final int PAGE_EVERY = 240, PAGE_TICKS = 24;
    /** Beyond this distance (blocks) the icons on the open pages are too small to make out and are skipped. */
    private static final double PAGE_SIGHT = 24.0;
    private static final double SIN_225 = Math.sin(Math.toRadians(22.5));
    private static final double COS_225 = Math.cos(Math.toRadians(22.5));
    private static final Vector3f GOLEM_POS = new Vector3f(0.5f, FEET_Y * PIXEL, FEET_Z * PIXEL);
    private static final Vector3f FWD_NORTH = new Vector3f(0f, 0f, -1f);
    private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
    private static final ItemStack[] KEPT = new ItemStack[StockRequesterBlockEntity.FILTER_SLOTS];

    private record OrderSummary(boolean writing, boolean missing, boolean noPattern) {
    }

    public StockRequesterRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public void render(StockRequesterBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || !be.getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return;
        }
        Direction facing = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        OrderSummary status = summarizeOrders(be);
        float time = (be.getLevel().getGameTime() % 72000L) + partialTick;
        float seed = (be.getBlockPos().hashCode() & 255) * 0.37f;
        int every = status.writing ? PAGE_EVERY / 2 : PAGE_EVERY;
        float inTurn = (time + seed * 7) % every;
        float turn = inTurn < PAGE_TICKS ? inTurn / PAGE_TICKS : -1f;

        CopperGolemPuppet.Arms arms;
        CopperGolemPuppet.Anim anim;
        if (turn >= 0f) {
            // one hand follows the page over from right to left, the other holds the book
            float sweep = Mth.sin(turn * Mth.PI);
            arms = new CopperGolemPuppet.Arms(-0.9f, 0.05f, -1.0f - 0.35f * sweep, -0.35f + 0.75f * turn, 0f);
            anim = new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0.3f);
        } else if (status.writing) {
            // the quill hand scribbles over the page, the other holds the book open
            float s = Mth.sin(time * 0.9f) * 0.12f;
            arms = new CopperGolemPuppet.Arms(-1.05f + s, 0.05f + Mth.cos(time * 0.9f) * 0.05f, -0.85f, -0.1f, 0f);
            anim = new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0.35f);
        } else {
            arms = new CopperGolemPuppet.Arms(-0.1f, 0.12f, -0.1f, -0.12f, Mth.sin((time + seed * 40) * 0.02f) * 0.7f);
            anim = new CopperGolemPuppet.Anim(time * 0.1f, false, false, 0f);
        }

        int color = status.missing ? 0xE02420 : status.noPattern ? 0xF0C020 : 0x7CFF3A;
        // red blinks fast, yellow slower, green only breathes
        float glow;
        if (status.missing || status.noPattern) {
            int period = status.missing ? 10 : 24;
            glow = (time % period) < period * 0.5f ? 1f : 0.35f;
        } else {
            glow = 0.75f + 0.25f * Mth.sin(time * 0.08f);
        }
        int tint = PixelMesh.scaledRgb(color, glow);
        int flowerLight = glow > 0.9f || !(status.missing || status.noPattern) ? LightTexture.FULL_BRIGHT : -1;

        boolean showPages = pagesInSight(pose, facing);
        pose.pushPose();
        Quads.orient(pose, facing);
        int lit = MachineParts.frontLight(be.getLevel(), be.getBlockPos(), facing);
        CopperGolemPuppet.render(pose, buffers, lit, GOLEM_POS, FWD_NORTH, UP, SCALE, anim, 0, null, arms, head -> {
            PoseStack.Pose p = head.last();
            cross(buffers.getBuffer(RenderType.entityCutoutNoCull(STEM)), p, 0xFFFFFFFF, lit);
            cross(buffers.getBuffer(RenderType.entityCutoutNoCull(PETALS)), p, tint, flowerLight < 0 ? lit : flowerLight);
        });
        if (turn >= 0f) {
            page(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PAGE)), turn, lit);
        }
        if (showPages) {
            pageItems(be, pose, buffers, lit);
        }
        pose.popPose();
    }

    private static OrderSummary summarizeOrders(StockRequesterBlockEntity be) {
        boolean writing = false, missing = false, noPattern = false;
        for (int i = 0; i < StockRequesterBlockEntity.FILTER_SLOTS; i++) {
            int st = be.getSlotStatus(i);
            writing |= st == StockRequesterBlockEntity.STATUS_CRAFTING;
            missing |= st == StockRequesterBlockEntity.STATUS_MISSING_INGREDIENTS;
            noPattern |= st == StockRequesterBlockEntity.STATUS_NO_PATTERN;
        }
        return new OrderSummary(writing, missing, noPattern);
    }

    /**
     * Whether the open pages can be seen from the camera: near enough to make out the pictures, and on the side the pages face (the
     * lectern's tilt turns them towards the back of the block).
     */
    private static boolean pagesInSight(PoseStack pose, Direction facing) {
        if (MachineParts.cameraDistSq(pose, 0.5f, 9.1f / 16f, 0.5f) > PAGE_SIGHT * PAGE_SIGHT) {
            return false;
        }
        Direction back = facing.getOpposite();
        return MachineParts.isFaceVisible(pose, 0.5f, 9.1f / 16f, 0.5f,
                (float) (back.getStepX() * SIN_225), (float) COS_225, (float) (back.getStepZ() * SIN_225), 0f);
    }

    /**
     * What the ledger keeps, drawn flat on the open pages like the picture on a storage drawer: half on each page, as large as the
     * count allows. The frame is the lectern's part of the model, tilted 22.5 degrees about X round (8, 11, 8), its top y = 12.5.
     */
    private static void pageItems(StockRequesterBlockEntity be, PoseStack pose, MultiBufferSource buffers, int light) {
        int n = 0;
        for (int i = 0; i < StockRequesterBlockEntity.FILTER_SLOTS; i++) {
            ItemStack stack = be.getFilters().getItem(i);
            if (!stack.isEmpty()) {
                KEPT[n++] = stack;
            }
        }
        if (n == 0) {
            return;
        }
        int rows = n <= 2 ? 1 : n <= 4 ? 2 : 3, cols = n <= 6 ? 1 : 2;
        float size = (n <= 2 ? 4.4f : n <= 4 ? 3.6f : n <= 6 ? 2.6f : 2.2f) * 0.76f;
        int onLeft = (n + 1) / 2;
        pose.pushPose();
        pose.translate(8f * PIXEL, 7f * PIXEL, 6f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(22.5f));
        pose.translate(0f, 2.05f * PIXEL, 0f);
        for (int i = 0; i < n; i++) {
            ItemStack stack = KEPT[i];
            KEPT[i] = null;
            boolean left = i < onLeft;
            int at = left ? i : i - onLeft;
            int row = Math.min(at / cols, rows - 1), col = at % cols;
            float pageX = left ? -2.3f : 2.1f;
            float colOff = 0.95f;
            float x = cols == 1 ? pageX : pageX + (col == 0 ? -colOff : colOff);
            float rowStep = rows == 2 ? 2.6f : 1.8f;
            float z = rows == 1 ? 0f : (row - (rows - 1) / 2f) * rowStep;
            pose.pushPose();
            pose.translate(x * PIXEL, 0f, z * PIXEL);
            // the picture lies on the page, its top towards the far edge for a reader at the back of the block
            pose.mulPose(Axis.XP.rotationDegrees(-90f));
            float s = size * PIXEL;
            pose.scale(s, s, 0.004f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** The poppy on top of the antenna's ball (model pixels, Y down; the ball's top is y = -13): two quads crossed at 45 degrees, 8 by 8. */
    private static void cross(VertexConsumer vc, PoseStack.Pose p, int argb, int light) {
        float h = 2.83f * PIXEL, y0 = -12.6f * PIXEL, y1 = -20.6f * PIXEL;
        // one quad a plane: this render type draws both sides, a second quad on top of the first would flicker
        vert(vc, p, -h, y1, -h, 0f, 0f, argb, light);
        vert(vc, p, -h, y0, -h, 0f, 1f, argb, light);
        vert(vc, p, h, y0, h, 1f, 1f, argb, light);
        vert(vc, p, h, y1, h, 1f, 0f, argb, light);

        vert(vc, p, -h, y1, h, 0f, 0f, argb, light);
        vert(vc, p, -h, y0, h, 0f, 1f, argb, light);
        vert(vc, p, h, y0, -h, 1f, 1f, argb, light);
        vert(vc, p, h, y1, -h, 1f, 0f, argb, light);
    }

    /**
     * The turning page: the right half of the open ledger lifts about the spine (x = 8 on the book's top) and lies down on the left.
     * The book is the model's lectern part, tilted 22.5° about X round (8, 11, 8); its top is y = 12.5, z 3.5..12.5.
     */
    private static void page(PoseStack pose, VertexConsumer vc, float turn, int light) {
        pose.pushPose();
        pose.translate(8f * PIXEL, 7f * PIXEL, 6f * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(22.5f));
        pose.translate(0f, 2.12f * PIXEL, 0f);
        pose.mulPose(Axis.ZP.rotationDegrees(180f * turn));
        PoseStack.Pose p = pose.last();
        float w = 4.3f * PIXEL, z0 = -2.8f * PIXEL, z1 = 2.8f * PIXEL;
        // lit as if it lay flat all the way over: paper does not go dark while it turns
        float a = Mth.PI * turn, nx = Mth.sin(a), ny = Mth.cos(a);
        vc.addVertex(p, 0f, 0f, z0).setColor(0xFFFFFFFF).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, 0f);
        vc.addVertex(p, 0f, 0f, z1).setColor(0xFFFFFFFF).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, 0f);
        vc.addVertex(p, w, 0f, z1).setColor(0xFFFFFFFF).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, 0f);
        vc.addVertex(p, w, 0f, z0).setColor(0xFFFFFFFF).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, 0f);
        pose.popPose();
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int argb, int light) {
        vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0f, 1f, 0f);
    }
}
