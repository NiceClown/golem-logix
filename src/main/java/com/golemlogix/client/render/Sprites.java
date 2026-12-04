package com.golemlogix.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

/** Block textures by id (since 1.21.9 the atlases live in the AtlasManager). */
public final class Sprites {
    private static volatile int atlasEpoch = 1;
    private static RenderType blocksCutout;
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
            rt = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
            blocksCutout = rt;
        }
        return rt;
    }

    public static RenderType blocksTranslucent() {
        RenderType rt = blocksTranslucent;
        if (rt == null) {
            rt = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
            blocksTranslucent = rt;
        }
        return rt;
    }

    public static TextureAtlas blocks() {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
    }

    public static TextureAtlasSprite block(Identifier id) {
        return blocks().getSprite(id);
    }
}
