package com.golemlogix.client;

import net.minecraft.resources.ResourceLocation;

import static com.golemlogix.client.render.PixelMesh.modBlock;

/**
 * Shared Dark Occult-Victorian 16x16 sprite identifiers and tint constants for Source/Fluid Machines
 * and Magic Integration renderers.
 * All referenced PNGs live under {@code textures/block/sc16_*.png} and are strictly {@code 16x16}.
 */
final class Sc16Tex {
    static final ResourceLocation IRON         = modBlock("sc16_cast_iron");
    static final ResourceLocation BRICK        = modBlock("sc16_dark_brick");
    static final ResourceLocation BRONZE       = modBlock("sc16_bronze");
    static final ResourceLocation BRASS        = modBlock("sc16_aged_brass");
    static final ResourceLocation COPPER       = modBlock("sc16_dark_copper");
    static final ResourceLocation FRAME        = modBlock("sc16_verdigris");
    static final ResourceLocation WALNUT       = modBlock("sc16_walnut");
    static final ResourceLocation GLASS        = modBlock("sc16_glass");
    static final ResourceLocation ICE          = modBlock("sc16_frost");
    static final ResourceLocation SNOW         = modBlock("sc16_snow");
    static final ResourceLocation GAUGE        = modBlock("sc16_gauge");
    static final ResourceLocation RUNE_CYAN    = modBlock("sc16_rune_cyan");
    static final ResourceLocation RUNE_CRIMSON = modBlock("sc16_rune_crimson");
    static final ResourceLocation RUNE_VIOLET  = modBlock("sc16_rune_violet");

    static final ResourceLocation GOLEM_IRON    = modBlock("sc16_golem_iron");
    static final ResourceLocation GOLEM_CAVITY  = modBlock("sc16_golem_cavity");
    static final ResourceLocation GOLEM_EYE     = modBlock("sc16_golem_eye");
    static final ResourceLocation CAULDRON_BREW = modBlock("sc16_cauldron_brew");

    static final ResourceLocation OUIJA_TOP        = modBlock("sc16_ouija_top");
    static final ResourceLocation OUIJA_TOP_GLOW   = modBlock("sc16_ouija_top_glow");
    static final ResourceLocation OUIJA_SIDE       = modBlock("sc16_ouija_side");
    static final ResourceLocation OUIJA_SIDE_GLOW  = modBlock("sc16_ouija_side_glow");
    static final ResourceLocation OUIJA_PLANCHETTE = modBlock("sc16_ouija_planchette");

    static final ResourceLocation CAGE_BASE      = modBlock("sc16_cage_base");
    static final ResourceLocation CAGE_BASE_GLOW = modBlock("sc16_cage_base_glow");
    static final ResourceLocation CAGE_BARS      = modBlock("sc16_cage_bars");
    static final ResourceLocation CAGE_CAP       = modBlock("sc16_cage_cap");

    static final ResourceLocation LIVINGWOOD     = modBlock("sc16_livingwood");
    static final ResourceLocation MANA_POOL      = modBlock("sc16_mana_pool");
    static final ResourceLocation MANA_SNOWFLAKE = modBlock("sc16_mana_snowflake");
    static final ResourceLocation MANA_JEWEL     = modBlock("sc16_mana_jewel");
    static final ResourceLocation DRUID_CAPE     = modBlock("sc16_druid_cape");

    static final int WHITE      = 0xFFFFFFFF;
    static final int BRASS_HI   = 0xFFFFFFFF;
    static final int BRASS_DIM  = 0xFFE8DEC8;
    static final int IRON_TINT  = 0xFFFFFFFF;

    private Sc16Tex() {
    }
}
