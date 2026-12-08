package com.golemlogix.client;

import net.minecraft.resources.Identifier;

import static com.golemlogix.client.render.PixelMesh.modBlock;

/**
 * Shared Dark Occult-Victorian 16x16 sprite identifiers and tint constants for Source/Fluid Machines
 * and Magic Integration renderers.
 * All referenced PNGs live under {@code textures/block/sc16_*.png} and are strictly {@code 16x16}.
 */
final class Sc16Tex {
    static final Identifier IRON         = modBlock("sc16_cast_iron");
    static final Identifier BRICK        = modBlock("sc16_dark_brick");
    static final Identifier BRONZE       = modBlock("sc16_bronze");
    static final Identifier BRASS        = modBlock("sc16_aged_brass");
    static final Identifier COPPER       = modBlock("sc16_dark_copper");
    static final Identifier FRAME        = modBlock("sc16_verdigris");
    static final Identifier WALNUT       = modBlock("sc16_walnut");
    static final Identifier GLASS        = modBlock("sc16_glass");
    static final Identifier ICE          = modBlock("sc16_frost");
    static final Identifier SNOW         = modBlock("sc16_snow");
    static final Identifier GAUGE        = modBlock("sc16_gauge");
    static final Identifier RUNE_CYAN    = modBlock("sc16_rune_cyan");
    static final Identifier RUNE_CRIMSON = modBlock("sc16_rune_crimson");
    static final Identifier RUNE_VIOLET  = modBlock("sc16_rune_violet");

    static final Identifier GOLEM_IRON    = modBlock("sc16_golem_iron");
    static final Identifier GOLEM_CAVITY  = modBlock("sc16_golem_cavity");
    static final Identifier GOLEM_EYE     = modBlock("sc16_golem_eye");
    static final Identifier CAULDRON_BREW = modBlock("sc16_cauldron_brew");

    static final Identifier OUIJA_TOP        = modBlock("sc16_ouija_top");
    static final Identifier OUIJA_TOP_GLOW   = modBlock("sc16_ouija_top_glow");
    static final Identifier OUIJA_SIDE       = modBlock("sc16_ouija_side");
    static final Identifier OUIJA_SIDE_GLOW  = modBlock("sc16_ouija_side_glow");
    static final Identifier OUIJA_PLANCHETTE = modBlock("sc16_ouija_planchette");

    static final Identifier CAGE_BASE      = modBlock("sc16_cage_base");
    static final Identifier CAGE_BASE_GLOW = modBlock("sc16_cage_base_glow");
    static final Identifier CAGE_BARS      = modBlock("sc16_cage_bars");
    static final Identifier CAGE_CAP       = modBlock("sc16_cage_cap");

    static final Identifier LIVINGWOOD     = modBlock("sc16_livingwood");
    static final Identifier MANA_POOL      = modBlock("sc16_mana_pool");
    static final Identifier MANA_SNOWFLAKE = modBlock("sc16_mana_snowflake");
    static final Identifier MANA_JEWEL     = modBlock("sc16_mana_jewel");
    static final Identifier DRUID_CAPE     = modBlock("sc16_druid_cape");

    static final int WHITE      = 0xFFFFFFFF;
    static final int BRASS_HI   = 0xFFFFFFFF;
    static final int BRASS_DIM  = 0xFFE8DEC8;
    static final int IRON_TINT  = 0xFFFFFFFF;

    private Sc16Tex() {
    }
}
