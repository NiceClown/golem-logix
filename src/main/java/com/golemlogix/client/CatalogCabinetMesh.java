package com.golemlogix.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.resources.ResourceLocation;

import static com.golemlogix.client.CardCatalogRenderer.CAT16_BRASS;
import static com.golemlogix.client.CardCatalogRenderer.CAT16_BRONZE;
import static com.golemlogix.client.CardCatalogRenderer.CAT16_COPPER;
import static com.golemlogix.client.CardCatalogRenderer.CAT16_DRUM;
import static com.golemlogix.client.CardCatalogRenderer.CAT16_IRON;
import static com.golemlogix.client.CardCatalogRenderer.CAT16_WALNUT;
import static com.golemlogix.client.CardCatalogRenderer.DRAWER_COL_X;
import static com.golemlogix.client.CardCatalogRenderer.FROST;
import static com.golemlogix.client.render.PixelMesh.box;

/**
 * Pure 16x16 static mesh baking for {@link CardCatalogRenderer}: warm oiled-walnut &amp; dark-bronze cabinet hull,
 * drawer dividers, central console housing, rear archive index window, vertical frost conduits, roof parchment
 * punch-card rollers, copper steam flue, and drive cogwheel.
 */
final class CatalogCabinetMesh {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DARK_NICHE_TINT = 0xFF7A685C;

    private static final int[] SHELF_Y = {2, 9, 16, 23};
    private static final float[] STANCHION_X = {-14f, -4f, 6f, 16f, 26f};

    private CatalogCabinetMesh() {
    }

    /** Bakes all static cutout cabinet geometry into a single replayable mesh (light is overridden at draw time). */
    static void bakeCabinet(VertexConsumer vc, PoseStack pose) {
        PoseStack.Pose p = pose.last();
        int light = 0;

        // --- Base Plinth (Y 0..2): forged cast iron + dark bronze molding ---
        box(vc, p, -16, 0, 0, 32, 1, 32, CAT16_IRON, WHITE, light);
        box(vc, p, -16, 1, 0, 32, 2, 32, CAT16_BRONZE, WHITE, light);

        // --- Roof Cornice (Y 30..32): dark bronze rim perimeter + deep walnut roof deck ---
        box(vc, p, -16, 30, 0, 32, 32, 1, CAT16_BRONZE, WHITE, light);
        box(vc, p, -16, 30, 31, 32, 32, 32, CAT16_BRONZE, WHITE, light);
        box(vc, p, -16, 30, 1, -15, 32, 31, CAT16_BRONZE, WHITE, light);
        box(vc, p, 31, 30, 1, 32, 32, 31, CAT16_BRONZE, WHITE, light);
        box(vc, p, -15, 30, 1, 31, 32, 31, CAT16_WALNUT, WHITE, light);

        // --- Outer Left & Right 2px Dark-Bronze Pilasters & Tarnished Copper Side Walls ---
        for (int s = 0; s < 2; s++) {
            int x0 = (s == 0) ? -16 : 30;
            int x1 = x0 + 2;
            box(vc, p, x0, 2, 0, x1, 30, 2, CAT16_BRONZE, WHITE, light);
            box(vc, p, x0, 2, 30, x1, 30, 32, CAT16_BRONZE, WHITE, light);
            box(vc, p, x0, 2, 2, x1, 30, 16, CAT16_COPPER, WHITE, light);
            box(vc, p, x0, 2, 16, x1, 15, 30, CAT16_COPPER, WHITE, light);
            box(vc, p, x0, 15, 16, x1, 17, 30, CAT16_BRONZE, WHITE, light);
            box(vc, p, x0, 17, 16, x1, 30, 30, CAT16_WALNUT, WHITE, light);
        }

        // --- Inner 2px Dark-Bronze Vertical Mullions framing the 8px Central Console ---
        box(vc, p, 2, 2, 0, 4, 30, 4, CAT16_BRONZE, WHITE, light);
        box(vc, p, 12, 2, 0, 14, 30, 4, CAT16_BRONZE, WHITE, light);

        // --- Drawer Bays: Deep Walnut Backing & Integer Dividers ---
        box(vc, p, -14, 2, 2, 2, 30, 4, CAT16_WALNUT, DARK_NICHE_TINT, light);
        box(vc, p, 14, 2, 2, 30, 30, 4, CAT16_WALNUT, DARK_NICHE_TINT, light);
        box(vc, p, -7, 2, 0, -5, 30, 2, CAT16_WALNUT, WHITE, light);
        box(vc, p, 21, 2, 0, 23, 30, 2, CAT16_WALNUT, WHITE, light);

        for (int sy : SHELF_Y) {
            for (int colX : DRAWER_COL_X) {
                box(vc, p, colX, sy, 0, colX + 7, sy + 1, 2, CAT16_WALNUT, WHITE, light);
            }
        }

        // --- Central 8px Archive Console Static Housing ---
        box(vc, p, 4, 2, 0, 12, 3, 1, CAT16_BRONZE, WHITE, light);
        box(vc, p, 4, 2, 1, 12, 13, 4, CAT16_WALNUT, WHITE, light);
        box(vc, p, 5, 6, 0, 7, 10, 1, CAT16_IRON, WHITE, light);
        box(vc, p, 9, 6, 0, 11, 10, 1, CAT16_IRON, WHITE, light);
        box(vc, p, 4, 13, 1, 12, 17, 4, CAT16_IRON, WHITE, light);
        box(vc, p, 4, 13, 0, 12, 14, 1, CAT16_BRASS, WHITE, light);
        box(vc, p, 4, 16, 0, 12, 17, 1, CAT16_BRASS, WHITE, light);
        box(vc, p, 4, 14, 0, 5, 16, 1, CAT16_BRASS, WHITE, light);
        box(vc, p, 11, 14, 0, 12, 16, 1, CAT16_BRASS, WHITE, light);
        box(vc, p, 4, 17, 1, 12, 30, 4, CAT16_WALNUT, WHITE, light);
        box(vc, p, 3.6f, 18.4f, 0.2f, 12.4f, 27.6f, 1.0f, CAT16_IRON, WHITE, light);

        // --- Rear Wall + 10x10 Aged-Brass Framed Index Window ---
        for (int b = 0; b < 2; b++) {
            int bx0 = (b == 0) ? -14 : 14;
            int bx1 = bx0 + 16;
            box(vc, p, bx0, 2, 30, bx1, 15, 32, CAT16_COPPER, WHITE, light);
            box(vc, p, bx0, 15, 30, bx1, 17, 32, CAT16_BRONZE, WHITE, light);
            box(vc, p, bx0, 17, 30, bx1, 30, 32, CAT16_WALNUT, WHITE, light);
        }
        box(vc, p, 2, 2, 30, 4, 30, 32, CAT16_BRONZE, WHITE, light);
        box(vc, p, 12, 2, 30, 14, 30, 32, CAT16_BRONZE, WHITE, light);
        box(vc, p, 4, 2, 30, 12, 18, 32, CAT16_WALNUT, WHITE, light);
        box(vc, p, 4, 18, 30, 12, 28, 31, CAT16_IRON, WHITE, light);
        box(vc, p, 4, 28, 30, 12, 30, 32, CAT16_WALNUT, WHITE, light);

        box(vc, p, 3, 18, 32, 13, 19, 33, CAT16_BRASS, WHITE, light);
        box(vc, p, 3, 27, 32, 13, 28, 33, CAT16_BRASS, WHITE, light);
        box(vc, p, 3, 19, 32, 4, 27, 33, CAT16_BRASS, WHITE, light);
        box(vc, p, 12, 19, 32, 13, 27, 33, CAT16_BRASS, WHITE, light);

        // --- Chunky 4x4 Dark-Bronze & Frost Cryo-Conduit Pipes ---
        bakeVerticalConduit(vc, p, -20, 22, light);
        bakeVerticalConduit(vc, p, 32, 22, light);
        bakeVerticalConduit(vc, p, -12, 32, light);
        bakeVerticalConduit(vc, p, 24, 32, light);
        box(vc, p, -8, 2, 32, 24, 6, 36, CAT16_BRONZE, WHITE, light);

        // --- Roof Roller Cradle: 5 Dark-Bronze & Aged-Brass Stanchions framing 4 Parchment Punch-Card Cylinders ---
        for (float sx : STANCHION_X) {
            box(vc, p, sx, 32, 4, sx + 1.5f, 34, 10, CAT16_BRONZE, WHITE, light);
            box(vc, p, sx, 34, 5, sx + 1.5f, 38.5f, 9, CAT16_BRONZE, WHITE, light);
            box(vc, p, sx, 38.5f, 4.8f, sx + 1.5f, 39.2f, 9.2f, CAT16_BRASS, WHITE, light);
        }
        box(vc, p, -15, 35, 6, -14, 37, 8, CAT16_IRON, WHITE, light);
        box(vc, p, 27.5f, 35, 6, 28.5f, 37, 8, CAT16_IRON, WHITE, light);

        // --- Roof Copper & Bronze Steam Flue ---
        box(vc, p, 20, 32, 20, 26, 34, 26, CAT16_BRONZE, WHITE, light);
        box(vc, p, 21, 34, 21, 25, 41, 25, CAT16_COPPER, WHITE, light);
        box(vc, p, 20, 41, 20, 26, 43, 21, CAT16_BRONZE, WHITE, light);
        box(vc, p, 20, 41, 25, 26, 43, 26, CAT16_BRONZE, WHITE, light);
        box(vc, p, 20, 41, 21, 21, 43, 25, CAT16_BRONZE, WHITE, light);
        box(vc, p, 25, 41, 21, 26, 43, 25, CAT16_BRONZE, WHITE, light);
        box(vc, p, 21, 41, 21, 25, 42, 25, CAT16_IRON, WHITE, light);
    }

    private static void bakeVerticalConduit(VertexConsumer vc, PoseStack.Pose p, int x0, int z0, int light) {
        int x1 = x0 + 4;
        int z1 = z0 + 4;
        box(vc, p, x0, 2, z0, x1, 6, z1, CAT16_BRONZE, WHITE, light);
        box(vc, p, x0, 6, z0, x1, 14, z1, FROST, WHITE, light);
        box(vc, p, x0, 14, z0, x1, 18, z1, CAT16_BRONZE, WHITE, light);
        box(vc, p, x0, 18, z0, x1, 26, z1, FROST, WHITE, light);
        box(vc, p, x0, 26, z0, x1, 30, z1, CAT16_BRONZE, WHITE, light);
    }

    /** Bakes an 8-sided rotating parchment punch-card roof cylinder with aged-brass end flanges. */
    static void bakeParchmentRoller(VertexConsumer vc, PoseStack pose, float x0, float x1) {
        float capW = 0.75f;
        for (int f = 0; f < 8; f++) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(f * 45f));
            PoseStack.Pose p = pose.last();
            box(vc, p, x0, -1.05f, -2.45f, x0 + capW, 1.05f, -2.05f, CAT16_BRASS, WHITE, 0);
            box(vc, p, x1 - capW, -1.05f, -2.45f, x1, 1.05f, -2.05f, CAT16_BRASS, WHITE, 0);
            box(vc, p, x0 + capW, -0.96f, -2.25f, x1 - capW, 0.96f, -1.80f, CAT16_DRUM, WHITE, 0);
            pose.popPose();
        }
        box(vc, pose.last(), x0, -1.95f, -1.95f, x0 + capW, 1.95f, 1.95f, CAT16_BRASS, WHITE, 0);
        box(vc, pose.last(), x1 - capW, -1.95f, -1.95f, x1, 1.95f, 1.95f, CAT16_BRASS, WHITE, 0);
        box(vc, pose.last(), x0 - 0.25f, -0.7f, -0.7f, x1 + 0.25f, 0.7f, 0.7f, CAT16_IRON, WHITE, 0);
    }

    /** Bakes the chunky 16x16 aged-brass drive cogwheel in the YZ plane. */
    static void bakeCogwheel(VertexConsumer vc, PoseStack pose) {
        bakeCogwheelX(vc, pose, CAT16_BRASS, CAT16_IRON, 3.5f, 2.0f);
    }

    private static void bakeCogwheelX(VertexConsumer vc, PoseStack pose, ResourceLocation toothTex, ResourceLocation hubTex,
                                      float outerRadiusPx, float thicknessPx) {
        float halfT = thicknessPx * 0.5f;
        float coreR = Math.max(1.0f, outerRadiusPx - 0.8f);
        box(vc, pose.last(), -halfT, -coreR, -coreR, halfT, coreR, coreR, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT, -0.75f, -outerRadiusPx, halfT, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.02f, -outerRadiusPx, -0.75f, halfT - 0.02f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(45f));
        box(vc, pose.last(), -halfT + 0.04f, -0.75f, -outerRadiusPx, halfT - 0.04f, 0.75f, outerRadiusPx, toothTex, WHITE, 0);
        box(vc, pose.last(), -halfT + 0.06f, -outerRadiusPx, -0.75f, halfT - 0.06f, outerRadiusPx, 0.75f, toothTex, WHITE, 0);
        pose.popPose();
        box(vc, pose.last(), -(halfT + 0.25f), -1.0f, -1.0f, halfT + 0.25f, 1.0f, 1.0f, hubTex, WHITE, 0);
    }
}
