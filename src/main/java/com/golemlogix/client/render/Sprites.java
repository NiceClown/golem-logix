package com.golemlogix.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Block atlas epoch tracking and cached block-atlas {@link RenderType}s for MC 1.21.1 BERs. */
public final class Sprites {
    private static volatile int atlasEpoch = 1;
    private static RenderType blocksCutout;
    private static RenderType blocksCutoutNoCull;
    private static RenderType blocksTranslucent;

    private Sprites() {
    }

    /** Monotonic counter bumped on every client resource/atlas reload so baked BER meshes avoid per-frame sprite lookups. */
    public static int atlasEpoch() {
        return atlasEpoch;
    }

    public static void onAtlasReload() {
        atlasEpoch++;
    }

    public static RenderType blocksCutout() {
        RenderType rt = blocksCutout;
        if (rt == null) {
            rt = RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
            blocksCutout = rt;
        }
        return rt;
    }

    public static RenderType blocksCutoutNoCull() {
        RenderType rt = blocksCutoutNoCull;
        if (rt == null) {
            rt = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
            blocksCutoutNoCull = rt;
        }
        return rt;
    }

    public static RenderType blocksTranslucent() {
        RenderType rt = blocksTranslucent;
        if (rt == null) {
            rt = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
            blocksTranslucent = rt;
        }
        return rt;
    }

    public static TextureAtlasSprite block(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
    }
}
