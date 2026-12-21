package com.golemlogix.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/** Fixed square waterline. Only the UVs turn, keeping all four corners inside the atlas sprite. */
final class BasinSurface {
    private BasinSurface() {}

    static void draw(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite texture, float y,
                     float halfWidth, float angle, int color, int light) {
        float c = Mth.cos(angle) * 0.348f;
        float s = Mth.sin(angle) * 0.348f;
        float lo = (8f - halfWidth) / 16f;
        float hi = (8f + halfWidth) / 16f;
        y /= 16f;
        corner(vc, p, texture, lo, y, hi, -c - s,  c - s, color, light);
        corner(vc, p, texture, hi, y, hi,  c - s,  c + s, color, light);
        corner(vc, p, texture, hi, y, lo,  c + s, -c + s, color, light);
        corner(vc, p, texture, lo, y, lo, -c + s, -c - s, color, light);
    }

    private static void corner(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite texture,
                               float x, float y, float z, float u, float v, int color, int light) {
        vc.addVertex(p, x, y, z).setColor(color).setUv(texture.getU(0.5f + u), texture.getV(0.5f + v))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 1, 0);
    }
}
