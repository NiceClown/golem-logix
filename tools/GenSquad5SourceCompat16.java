import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Squad 5 generator: Unified Dark Occult-Victorian 16x16 textures (sc16_*.png, strictly 16x16)
 * and clean integer-voxel JSON blockstates, block models, item models, and items/ definitions
 * for the 11 Source/Fluid Machines & Magic Integration blocks (*_16px).
 */
public final class GenSquad5SourceCompat16 {
    private static final Path ASSETS = Path.of("src/main/resources/assets/golem_logix");
    private static final Path BS_DIR = ASSETS.resolve("blockstates");
    private static final Path BLOCK_MODEL_DIR = ASSETS.resolve("models/block");
    private static final Path ITEM_MODEL_DIR = ASSETS.resolve("models/item");
    private static final Path ITEMS_DIR = ASSETS.resolve("items");

    public static void main(String[] args) throws Exception {
        boolean texturesOnly = args.length > 0 && args[0].equals("--textures-only");
        generateTextures();
        if (!texturesOnly) {
            generateAllJson();
        }
        System.out.println("Squad 5: generated all sc16_*.png (16x16) textures" + (texturesOnly ? " (textures-only, 0 JSONs touched)." : " and all 11 blockstates/models/items JSONs."));
    }

    // =========================================================================
    // 1. PROCEDURAL 16x16 DARK OCCULT-VICTORIAN TEXTURES (ALL STRICTLY 16x16)
    // =========================================================================

    private static void generateTextures() throws IOException {
        // Shared dark occult-victorian architectural surfaces
        DarkOccult16.saveBlock("sc16_cast_iron", DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false));
        DarkOccult16.saveBlock("sc16_dark_brick", darkOccultBrick());
        DarkOccult16.saveBlock("sc16_bronze", DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false));
        DarkOccult16.saveBlock("sc16_aged_brass", DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false));
        DarkOccult16.saveBlock("sc16_dark_copper", DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, true));
        DarkOccult16.saveBlock("sc16_verdigris", verdigrisFrame());
        DarkOccult16.saveBlock("sc16_walnut", DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT));
        DarkOccult16.saveBlock("sc16_glass", clearFrostedGlass(DarkOccult16.CRYO_CYAN));
        DarkOccult16.saveBlock("sc16_frost", DarkOccult16.frostedGlass16(DarkOccult16.CRYO_CYAN, false));
        DarkOccult16.saveBlock("sc16_snow", snowCap16());
        DarkOccult16.saveBlock("sc16_gauge", occultGauge());

        // Emissive rune panels (+ _glow pairs for GlowModels / BER)
        saveRunePair("sc16_rune_cyan", DarkOccult16.CRYO_CYAN, 0);
        saveRunePair("sc16_rune_crimson", DarkOccult16.CRIMSON_WAX, 3);
        saveRunePair("sc16_rune_violet", DarkOccult16.OCCULT_VIOLET, 2);

        // Creative Source Jar
        DarkOccult16.saveBlock("sc16_cjar_obsidian", creativeObsidian());
        DarkOccult16.saveBlock("sc16_cjar_glass", clearFrostedGlass(DarkOccult16.OCCULT_VIOLET));
        saveCrystalPair("sc16_cjar_crystal");
        DarkOccult16.saveBlock("sc16_cjar_cork", corkSide());
        saveCorkTopPair("sc16_cjar_cork_top");

        // Antigravity Reactor 16px dedicated textures (dark umber-brown brick, 1px crosshair monitor, brass gauge)
        DarkOccult16.saveBlock("sc16_reactor_brick", reactorUmberBrick());
        DarkOccult16.saveBlock("sc16_reactor_monitor", reactorCrosshairMonitor());
        DarkOccult16.saveBlock("sc16_reactor_gauge", reactorPressureGauge());

        // Cryo-Distillation Tower 16px dedicated blood-burgundy masonry & blood condenser textures
        DarkOccult16.saveBlock("sc16_tower_brick", towerBloodBrick());
        DarkOccult16.saveBlock("sc16_tower_blood", towerBloodFluid());
        DarkOccult16.saveBlock("sc16_tower_vapour", towerBloodVapour());

        // Hollow Golem Head & Essentia Cryo-Cauldron (carved frosty snow-white golem head!)
        DarkOccult16.saveBlock("sc16_golem_iron", golemHeadIron());
        DarkOccult16.saveBlock("sc16_golem_cavity", golemCavity());
        DarkOccult16.saveBlock("sc16_golem_eye", golemEyeSocket());
        DarkOccult16.saveBlock("sc16_head_snow", golemHeadSnow());
        DarkOccult16.saveBlock("sc16_head_shadow", golemHeadShadow());
        DarkOccult16.saveBlock("sc16_head_cavity", golemHeadCavity());
        DarkOccult16.saveBlock("sc16_head_slit", golemHeadSlit());
        DarkOccult16.saveBlock("sc16_head_rim", golemHeadRim());
        DarkOccult16.saveBlock("sc16_cauldron_brew", cauldronBrew());

        // Ouija Board (Occultism)
        saveOuijaTopPair();
        saveOuijaSidePair();
        DarkOccult16.saveBlock("sc16_ouija_planchette", ouijaPlanchette());

        // Prometheus Cage (Occultism)
        saveCageBasePair();
        DarkOccult16.saveBlock("sc16_cage_bars", cageGlassBars());
        DarkOccult16.saveBlock("sc16_cage_cap", cageCap());

        // Logical Mana Receiver (Botania)
        DarkOccult16.saveBlock("sc16_livingrock", darkLivingrock(false));
        DarkOccult16.saveBlock("sc16_livingrock_mossy", darkLivingrock(true));
        DarkOccult16.saveBlock("sc16_livingwood", darkLivingwood());
        saveKeystonePair();
        DarkOccult16.saveBlock("sc16_mana_pool", manaPoolVortex());
        DarkOccult16.saveBlock("sc16_mana_snowflake", winterSnowflake());
        DarkOccult16.saveBlock("sc16_mana_jewel", manaCoreJewel());
        DarkOccult16.saveBlock("sc16_mana_calyx", hopperhockCalyx());
        DarkOccult16.saveBlock("sc16_mana_petals", hopperhockPetals());
        DarkOccult16.saveBlock("sc16_druid_cape", druidCape());
        DarkOccult16.saveBlock("sc16_mana_vines", creepingVines());
        saveManaSightPair();
        saveManaRuneBarPair();
    }

    private static BufferedImage darkOccultBrick() {
        BufferedImage im = DarkOccult16.img();
        int[] s = DarkOccult16.SLATE;
        int[] i = DarkOccult16.CAST_IRON;
        DarkOccult16.rect(im, 0, 0, 15, 15, i[0]); // deep mortar
        for (int row = 0; row < 4; row++) {
            int y0 = row * 4;
            int offset = (row % 2 == 0) ? 0 : 4;
            for (int b = 0; b < 2; b++) {
                int x0 = (offset + b * 8) % 16;
                for (int dx = 0; dx < 7; dx++) {
                    int x = (x0 + dx) & 15;
                    int topCol = (dx == 0 || dx == 1) ? s[3] : s[2];
                    int midCol = (((x + row) & 1) == 0) ? s[2] : s[1];
                    DarkOccult16.px(im, x, y0, topCol);
                    DarkOccult16.px(im, x, y0 + 1, midCol);
                    DarkOccult16.px(im, x, y0 + 2, s[1]);
                }
            }
        }
        return im;
    }

    private static BufferedImage verdigrisFrame() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.WEATHERED_COPPER, false);
        int[] ox = DarkOccult16.OXIDIZED_COPPER;
        int[] br = DarkOccult16.BRONZE;
        // Aged bronze corner studs and verdigris patina bands
        DarkOccult16.px(im, 2, 2, br[5]);
        DarkOccult16.px(im, 13, 2, br[4]);
        DarkOccult16.px(im, 2, 13, br[4]);
        DarkOccult16.px(im, 13, 13, br[3]);
        DarkOccult16.px(im, 5, 4, ox[4]);
        DarkOccult16.px(im, 6, 4, ox[3]);
        DarkOccult16.px(im, 10, 11, ox[4]);
        DarkOccult16.px(im, 11, 11, ox[3]);
        return im;
    }

    private static BufferedImage clearFrostedGlass(int[] tintRamp) {
        BufferedImage im = DarkOccult16.img();
        int max = tintRamp.length - 1;
        // Subtle transparent interior pane
        DarkOccult16.rectAlpha(im, 1, 1, 14, 14, tintRamp[Math.min(max, 3)], 38);
        // Crisp 1px frosted frame
        for (int i = 0; i < 16; i++) {
            DarkOccult16.pxAlpha(im, i, 0, tintRamp[Math.min(max, 5)], 175);
            DarkOccult16.pxAlpha(im, 0, i, tintRamp[Math.min(max, 5)], 175);
            DarkOccult16.pxAlpha(im, i, 15, tintRamp[1], 165);
            DarkOccult16.pxAlpha(im, 15, i, tintRamp[1], 165);
        }
        // Crisp specular diagonal glints
        int hi = tintRamp[max];
        int mid = tintRamp[Math.min(max, 5)];
        DarkOccult16.pxAlpha(im, 2, 2, hi, 210);
        DarkOccult16.pxAlpha(im, 3, 2, mid, 160);
        DarkOccult16.pxAlpha(im, 2, 3, mid, 160);
        DarkOccult16.pxAlpha(im, 4, 4, mid, 120);
        DarkOccult16.pxAlpha(im, 11, 10, mid, 130);
        DarkOccult16.pxAlpha(im, 12, 11, hi, 170);
        return im;
    }

    private static BufferedImage snowCap16() {
        BufferedImage im = DarkOccult16.img();
        int[] s = DarkOccult16.FROST_SNOW;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = 1 + (((x / 2 + y / 2) + (x & 1)) % 3);
                DarkOccult16.px(im, x, y, s[Math.min(s.length - 1, idx)]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, s[4], s[0]);
        return im;
    }

    private static BufferedImage occultGauge() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false);
        int[] iron = DarkOccult16.CAST_IRON;
        int[] paper = DarkOccult16.CREAM_PAPER;
        int[] red = DarkOccult16.CRIMSON_WAX;
        int[] brass = DarkOccult16.AGED_BRASS;
        // Inner dark bezel ring
        DarkOccult16.frame(im, 2, 2, 13, 13, iron[0], iron[3]);
        // Cream parchment dial
        DarkOccult16.rect(im, 3, 3, 12, 12, paper[4]);
        DarkOccult16.frame(im, 3, 3, 12, 12, paper[2], paper[5]);
        // Tick marks + crimson danger arc
        DarkOccult16.px(im, 4, 5, red[4]);
        DarkOccult16.px(im, 4, 6, red[3]);
        DarkOccult16.px(im, 5, 4, red[4]);
        DarkOccult16.px(im, 8, 4, iron[1]);
        DarkOccult16.px(im, 11, 5, iron[1]);
        DarkOccult16.px(im, 11, 9, iron[1]);
        // Needle pointing upper-right
        DarkOccult16.px(im, 8, 8, iron[0]);
        DarkOccult16.px(im, 9, 7, red[4]);
        DarkOccult16.px(im, 10, 6, red[5]);
        DarkOccult16.px(im, 7, 9, iron[2]);
        // Brass center pin
        DarkOccult16.px(im, 8, 8, brass[6]);
        return im;
    }

    private static void saveRunePair(String baseName, int[] runeRamp, int variant) throws IOException {
        BufferedImage base = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        BufferedImage glow = DarkOccult16.img();
        int[] brass = DarkOccult16.AGED_BRASS;
        // Brass inner inlay border
        DarkOccult16.frame(base, 2, 2, 13, 13, brass[4], brass[1]);
        DarkOccult16.rect(base, 3, 3, 12, 12, DarkOccult16.CAST_IRON[0]);
        // Glowing rune in center (5x5 at 5,5) + flanking glow dots
        DarkOccult16.runeGlyph(base, 5, 5, variant, runeRamp);
        DarkOccult16.runeGlyph(glow, 5, 5, variant, runeRamp);
        int dot = runeRamp[runeRamp.length - 2];
        int[][] dots = {{4, 4}, {11, 4}, {4, 11}, {11, 11}};
        for (int[] d : dots) {
            DarkOccult16.px(base, d[0], d[1], dot);
            DarkOccult16.px(glow, d[0], d[1], dot);
        }
        DarkOccult16.saveBlock(baseName, base);
        DarkOccult16.saveBlock(baseName + "_glow", glow);
    }

    private static BufferedImage creativeObsidian() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        int[] v = DarkOccult16.OCCULT_VIOLET;
        // Subtle occult violet veins in obsidian
        DarkOccult16.px(im, 3, 4, v[1]);
        DarkOccult16.px(im, 4, 5, v[2]);
        DarkOccult16.px(im, 5, 5, v[3]);
        DarkOccult16.px(im, 11, 10, v[1]);
        DarkOccult16.px(im, 12, 11, v[2]);
        DarkOccult16.px(im, 10, 12, v[3]);
        DarkOccult16.frame(im, 1, 1, 14, 14, v[2], DarkOccult16.CAST_IRON[0]);
        return im;
    }

    private static void saveCrystalPair(String name) throws IOException {
        BufferedImage im = DarkOccult16.img();
        BufferedImage glow = DarkOccult16.img();
        int[] v = DarkOccult16.OCCULT_VIOLET;
        int[] c = DarkOccult16.CRYO_CYAN;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int dist = Math.abs(x - 7) + Math.abs(y - 7);
                int col;
                if (dist <= 3) {
                    col = c[6 - dist / 2];
                } else if (dist <= 6) {
                    col = v[Math.max(2, 6 - (dist - 3))];
                } else {
                    col = v[Math.max(0, 3 - (dist - 6) / 2)];
                }
                DarkOccult16.px(im, x, y, col);
                if (dist <= 6) {
                    DarkOccult16.px(glow, x, y, col);
                }
            }
        }
        // Faceted specular glints
        DarkOccult16.px(im, 5, 5, c[6]);
        DarkOccult16.px(im, 6, 5, c[6]);
        DarkOccult16.px(glow, 5, 5, c[6]);
        DarkOccult16.px(glow, 6, 5, c[6]);
        DarkOccult16.saveBlock(name, im);
        DarkOccult16.saveBlock(name + "_glow", glow);
    }

    private static BufferedImage corkSide() {
        BufferedImage im = DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT);
        int[] wax = DarkOccult16.CRIMSON_WAX;
        // Crimson wax seal band across middle
        DarkOccult16.rect(im, 0, 5, 15, 10, wax[2]);
        DarkOccult16.hline(im, 0, 15, 5, wax[4]);
        DarkOccult16.hline(im, 0, 15, 10, wax[0]);
        DarkOccult16.rect(im, 6, 6, 9, 9, wax[4]);
        DarkOccult16.px(im, 7, 7, wax[5]);
        return im;
    }

    private static void saveCorkTopPair(String name) throws IOException {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_WALNUT, false);
        BufferedImage glow = DarkOccult16.img();
        int[] wax = DarkOccult16.CRIMSON_WAX;
        DarkOccult16.rect(im, 2, 2, 13, 13, wax[2]);
        DarkOccult16.frame(im, 2, 2, 13, 13, wax[4], wax[0]);
        DarkOccult16.runeGlyph(im, 5, 5, 0, DarkOccult16.OCCULT_VIOLET);
        DarkOccult16.runeGlyph(glow, 5, 5, 0, DarkOccult16.OCCULT_VIOLET);
        DarkOccult16.saveBlock(name, im);
        DarkOccult16.saveBlock(name + "_glow", glow);
    }

    /** Warm readable roasted umber-brown (бурые) occult masonry brick for Antigravity Reactor 16px base, matching [32x32]. */
    private static BufferedImage reactorUmberBrick() {
        BufferedImage im = DarkOccult16.img();
        int mortar  = 0x20120E; // warm dark umber mortar
        int shadow  = 0x331D17; // umber brick underside
        int darkMid = 0x3E241C; // shaded umber-brown brick body
        int mid     = 0x482A21; // warm roasted umber midtone (бурый, never cherry-red)
        int warmMid = 0x523127; // subtle warm umber variation
        int hi      = 0x5D372C; // top-left warm umber highlight bevel
        DarkOccult16.rect(im, 0, 0, 15, 15, mortar);
        for (int row = 0; row < 4; row++) {
            int y0 = row * 4;
            int offset = (row % 2 == 0) ? 0 : 4;
            for (int b = 0; b < 2; b++) {
                int x0 = (offset + b * 8) % 16;
                for (int dx = 0; dx < 7; dx++) {
                    int x = (x0 + dx) & 15;
                    int topCol = (dx == 0 || dx == 1) ? hi : (((x + row) & 1) == 0 ? warmMid : mid);
                    int midCol = (((x + b + row) % 3) == 0) ? darkMid : (((x + row) & 1) == 0 ? mid : warmMid);
                    int botCol = (dx == 6) ? mortar : shadow;
                    DarkOccult16.px(im, x, y0, topCol);
                    DarkOccult16.px(im, x, y0 + 1, midCol);
                    DarkOccult16.px(im, x, y0 + 2, botCol);
                }
            }
        }
        return im;
    }

    /** Rich readable blood-burgundy / oxblood boiler masonry for Cryo-Distillation Tower 16px, matching [32x32]. */
    private static BufferedImage towerBloodBrick() {
        BufferedImage im = DarkOccult16.img();
        int mortar  = 0x240C10; // deep oxblood mortar
        int shadow  = 0x3B141A; // dark burgundy underside
        int darkMid = 0x461820; // deep oxblood-burgundy body
        int mid     = 0x521D25; // rich readable blood-burgundy midtone
        int warmMid = 0x5E222B; // oxblood-burgundy variation
        int hi      = 0x692731; // top-left oxblood highlight bevel
        DarkOccult16.rect(im, 0, 0, 15, 15, mortar);
        for (int row = 0; row < 4; row++) {
            int y0 = row * 4;
            int offset = (row % 2 == 0) ? 0 : 4;
            for (int b = 0; b < 2; b++) {
                int x0 = (offset + b * 8) % 16;
                for (int dx = 0; dx < 7; dx++) {
                    int x = (x0 + dx) & 15;
                    int topCol = (dx == 0 || dx == 1) ? hi : (((x + row) & 1) == 0 ? warmMid : mid);
                    int midCol = (((x + b + row) % 3) == 0) ? darkMid : (((x + row) & 1) == 0 ? mid : warmMid);
                    int botCol = (dx == 6) ? mortar : shadow;
                    DarkOccult16.px(im, x, y0, topCol);
                    DarkOccult16.px(im, x, y0 + 1, midCol);
                    DarkOccult16.px(im, x, y0 + 2, botCol);
                }
            }
        }
        return im;
    }

    /** Deep arterial crimson blood fluid texture for Cryo-Distillation Tower 16px upper glass tank. */
    private static BufferedImage towerBloodFluid() {
        BufferedImage im = DarkOccult16.img();
        int[] ramp = {0x48070D, 0x620B14, 0x7E101C, 0x9B1626, 0xBC2234};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int wave = ((x * 3 + y * 5) ^ (x + y * 2)) & 7;
                int idx = (wave == 0) ? 4 : (wave <= 2 ? 3 : (wave <= 5 ? 2 : 1));
                if (y == 0 || y == 15) idx = Math.max(0, idx - 1);
                DarkOccult16.pxAlpha(im, x, y, ramp[idx], 232);
            }
        }
        // Subtle arterial specular droplets
        DarkOccult16.pxAlpha(im, 4, 3, 0xDC384A, 240);
        DarkOccult16.pxAlpha(im, 11, 7, 0xDC384A, 240);
        DarkOccult16.pxAlpha(im, 6, 12, 0xBC2234, 236);
        return im;
    }

    /** Translucent crimson blood-vapour inner condenser glow for Cryo-Distillation Tower 16px glass chamber. */
    private static BufferedImage towerBloodVapour() {
        BufferedImage im = DarkOccult16.img();
        for (int y = 0; y < 16; y++) {
            // Richer crimson vapour near the heated boiler bottom (y=15), softening gently upward
            int baseAlpha = 44 + (y * 54) / 15; // 44..98
            int baseCol = (y >= 10) ? 0x8E101E : (y >= 5 ? 0xA81828 : 0xBE2436);
            for (int x = 0; x < 16; x++) {
                int edge = (x == 0 || x == 15) ? 14 : 0;
                int shimmer = (((x + y * 2) & 3) == 0) ? 10 : 0;
                DarkOccult16.pxAlpha(im, x, y, baseCol, Math.min(130, baseAlpha + edge + shimmer));
            }
        }
        // Delicate rising crimson vapour wisps
        int[][] wisps = {{3, 12}, {4, 11}, {4, 9}, {11, 13}, {12, 11}, {11, 8}, {7, 14}, {8, 12}, {8, 6}, {5, 4}};
        for (int[] w : wisps) {
            DarkOccult16.pxAlpha(im, w[0], w[1], 0xD83446, 135);
        }
        return im;
    }

    /** Crisp 1px cryo-cyan circular crosshair radar monitor (aspect-compensated for ~1.76:1 reactor panel). */
    private static BufferedImage reactorCrosshairMonitor() {
        BufferedImage im = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        int bg = 0x051518;
        int border = 0x0B2C30;
        // Deep obsidian-teal CRT glass backing + subtle 1px inner bezel + corner ticks
        DarkOccult16.rect(im, 0, 0, 15, 15, bg);
        DarkOccult16.frame(im, 0, 0, 15, 15, border, 0x082226);
        DarkOccult16.px(im, 1, 1, c[2]);
        DarkOccult16.px(im, 14, 1, c[2]);
        DarkOccult16.px(im, 1, 14, c[2]);
        DarkOccult16.px(im, 14, 14, c[2]);

        // Subtle CRT background grid dots
        for (int gx : new int[]{3, 11}) {
            for (int gy : new int[]{3, 11}) {
                DarkOccult16.px(im, gx, gy, c[1]);
            }
        }

        // Crisp 1px crosshair axes centered at (7, 7)
        for (int x = 1; x <= 13; x++) {
            int dist = Math.abs(x - 7);
            int col = (dist == 0) ? c[6] : (dist <= 2 ? c[3] : (dist == 3 ? c[5] : (dist == 5 ? c[5] : c[3])));
            DarkOccult16.px(im, x, 7, col);
        }
        for (int y = 1; y <= 13; y++) {
            int dist = Math.abs(y - 7);
            int col = (dist == 0) ? c[6] : (dist <= 3 ? c[3] : (dist == 5 ? c[5] : c[2]));
            DarkOccult16.px(im, 7, y, col);
        }

        // Aspect-compensated 1px circular reticle ring around (7, 7) (rx=3, ry=5 -> circular on 24x13.6 panel)
        int[][] ring = {
                {6, 2}, {7, 2}, {8, 2},
                {5, 3}, {9, 3},
                {5, 4}, {9, 4},
                {4, 5}, {10, 5},
                {4, 6}, {10, 6},
                {4, 7}, {10, 7},
                {4, 8}, {10, 8},
                {4, 9}, {10, 9},
                {5, 10}, {9, 10},
                {5, 11}, {9, 11},
                {6, 12}, {7, 12}, {8, 12}
        };
        for (int[] pt : ring) {
            boolean cardinal = (pt[0] == 7 || pt[1] == 7);
            DarkOccult16.px(im, pt[0], pt[1], cardinal ? c[6] : c[4]);
        }

        // Subtle inner target corner brackets around center (6..8, 5..9)
        DarkOccult16.px(im, 6, 5, c[2]);
        DarkOccult16.px(im, 8, 5, c[2]);
        DarkOccult16.px(im, 6, 9, c[2]);
        DarkOccult16.px(im, 8, 9, c[2]);

        // Crisp 1px flanking scale ticks along horizontal axis (matching [32x32] oscilloscope ticks)
        DarkOccult16.px(im, 2, 5, c[2]);
        DarkOccult16.px(im, 2, 6, c[3]);
        DarkOccult16.px(im, 2, 8, c[3]);
        DarkOccult16.px(im, 2, 9, c[2]);
        DarkOccult16.px(im, 12, 5, c[2]);
        DarkOccult16.px(im, 12, 6, c[3]);
        DarkOccult16.px(im, 12, 8, c[3]);
        DarkOccult16.px(im, 12, 9, c[2]);
        DarkOccult16.px(im, 3, 6, c[2]);
        DarkOccult16.px(im, 3, 8, c[2]);
        DarkOccult16.px(im, 11, 6, c[2]);
        DarkOccult16.px(im, 11, 8, c[2]);
        DarkOccult16.px(im, 1, 7, c[4]);
        DarkOccult16.px(im, 13, 7, c[4]);

        // Single bright 1px center lock dot
        DarkOccult16.px(im, 7, 7, c[6]);
        return im;
    }

    /** Crisp circular aged-brass pressure gauge for Antigravity Reactor 16px side panels. */
    private static BufferedImage reactorPressureGauge() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        int[] br = DarkOccult16.AGED_BRASS;
        int[] bz = DarkOccult16.BRONZE;
        int[] paper = DarkOccult16.CREAM_PAPER;
        int[] crim = DarkOccult16.CRIMSON_WAX;
        int[] iron = DarkOccult16.CAST_IRON;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double r = Math.hypot(dx, dy);
                if (r <= 7.6 && r >= 5.3) {
                    DarkOccult16.px(im, x, y, (dx + dy < 0) ? br[6] : bz[3]);
                } else if (r < 5.3) {
                    DarkOccult16.px(im, x, y, (r > 4.3) ? paper[2] : paper[4]);
                }
            }
        }
        // Cardinal scale ticks + bold crimson pressure needle + raised brass hub
        DarkOccult16.px(im, 7, 3, iron[1]); DarkOccult16.px(im, 8, 3, iron[1]);
        DarkOccult16.px(im, 3, 7, iron[1]); DarkOccult16.px(im, 12, 7, crim[4]);
        DarkOccult16.px(im, 7, 12, iron[1]);
        DarkOccult16.px(im, 8, 6, crim[4]);
        DarkOccult16.px(im, 9, 5, crim[5]);
        DarkOccult16.px(im, 10, 4, crim[5]);
        DarkOccult16.rect(im, 7, 7, 8, 8, br[5]);
        DarkOccult16.px(im, 8, 8, iron[0]);
        return im;
    }

    private static BufferedImage golemHeadIron() {
        return golemHeadSnow();
    }

    /** Carved frosty snow-white golem head outer surface (FROST_SNOW ramp matching [32x32] bright iron-frost head). */
    private static BufferedImage golemHeadSnow() {
        BufferedImage im = DarkOccult16.img();
        int[] sn = DarkOccult16.FROST_SNOW;
        int[] moss = DarkOccult16.MOSS_VINE;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int c;
                if (x == 0 || y == 0) c = sn[4];
                else if (x == 15 || y == 15) c = sn[1];
                else if (x == 1 || y == 1) c = sn[4];
                else if (x == 14 || y == 14) c = sn[2];
                else {
                    int h = ((x * 7 + y * 13) & 7);
                    c = (h == 0) ? sn[4] : (h <= 4 ? sn[3] : sn[2]);
                }
                DarkOccult16.px(im, x, y, c);
            }
        }
        // Chiseled golem iron-frost masonry seams & bright bevel
        DarkOccult16.hline(im, 1, 14, 7, sn[1]);
        DarkOccult16.hline(im, 1, 14, 8, sn[4]);
        DarkOccult16.vline(im, 7, 1, 6, sn[1]);
        DarkOccult16.vline(im, 8, 1, 6, sn[4]);
        DarkOccult16.vline(im, 11, 8, 14, sn[1]);
        // Subtle frosted moss/vine accent on upper corner (classic Iron Golem touch)
        DarkOccult16.px(im, 2, 1, moss[3]);
        DarkOccult16.px(im, 2, 2, moss[2]);
        DarkOccult16.px(im, 3, 2, moss[4]);
        DarkOccult16.px(im, 3, 3, moss[2]);
        DarkOccult16.px(im, 13, 11, moss[3]);
        DarkOccult16.px(im, 13, 12, moss[4]);
        return im;
    }

    /** Cool icy shadow bevel for Hollow Golem Head cheekbones & underside (light-medium frost, never pitch-black). */
    private static BufferedImage golemHeadShadow() {
        BufferedImage im = DarkOccult16.img();
        int[] sn = DarkOccult16.FROST_SNOW;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int c = (((x + y) & 1) == 0) ? sn[1] : sn[2];
                DarkOccult16.px(im, x, y, c);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, sn[2], sn[0]);
        return im;
    }

    /** Dark carved stone-iron hollow basin interior for Hollow Golem Head. */
    private static BufferedImage golemHeadCavity() {
        BufferedImage im = DarkOccult16.img();
        int[] sl = DarkOccult16.SLATE;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = ((x / 2 + y / 2) & 1) == 0 ? 1 : 2;
                DarkOccult16.px(im, x, y, sl[idx]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, sl[3], sl[0]);
        return im;
    }

    /** Deep dark eye & mouth slit texture for Hollow Golem Head. */
    private static BufferedImage golemHeadSlit() {
        BufferedImage im = DarkOccult16.img();
        int[] iron = DarkOccult16.CAST_IRON;
        DarkOccult16.rect(im, 0, 0, 15, 15, iron[0]);
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.SLATE[2], 0x060709);
        return im;
    }

    /** Aged-brass & dark-walnut riveted cauldron top rim for Hollow Golem Head. */
    private static BufferedImage golemHeadRim() {
        BufferedImage im = DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT);
        int[] br = DarkOccult16.AGED_BRASS;
        int[] bz = DarkOccult16.BRONZE;
        DarkOccult16.frame(im, 0, 0, 15, 15, br[6], bz[2]);
        DarkOccult16.frame(im, 1, 1, 14, 14, br[4], bz[1]);
        // Raised aged-brass rivets along the walnut-brass rim
        for (int x = 3; x <= 12; x += 3) {
            DarkOccult16.px(im, x, 2, br[6]);
            DarkOccult16.px(im, x, 13, br[5]);
        }
        for (int y = 3; y <= 12; y += 3) {
            DarkOccult16.px(im, 2, y, br[6]);
            DarkOccult16.px(im, 13, y, br[5]);
        }
        return im;
    }

    private static BufferedImage golemCavity() {
        BufferedImage im = DarkOccult16.img();
        int[] i = DarkOccult16.CAST_IRON;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = ((x / 2 + y / 2) & 1) == 0 ? 0 : 1;
                DarkOccult16.px(im, x, y, i[idx]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, i[2], i[0]);
        return im;
    }

    private static BufferedImage golemEyeSocket() {
        BufferedImage im = DarkOccult16.img();
        DarkOccult16.rect(im, 0, 0, 15, 15, 0x090A0D);
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.CAST_IRON[1], 0x050608);
        return im;
    }

    private static BufferedImage cauldronBrew() {
        BufferedImage im = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        int[] v = DarkOccult16.OCCULT_VIOLET;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int dx = x - 8, dy = y - 8;
                int r2 = dx * dx + dy * dy;
                boolean swirl = ((dx + dy + (r2 / 6)) & 3) == 0;
                int col = swirl ? v[4] : c[r2 < 12 ? 5 : (r2 < 32 ? 4 : 3)];
                DarkOccult16.px(im, x, y, col);
            }
        }
        DarkOccult16.px(im, 6, 6, c[6]);
        DarkOccult16.px(im, 9, 8, c[6]);
        DarkOccult16.px(im, 7, 10, v[5]);
        return im;
    }

    private static void saveOuijaTopPair() throws IOException {
        BufferedImage im = DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT);
        BufferedImage glow = DarkOccult16.img();
        int[] brass = DarkOccult16.AGED_BRASS;
        int[] iron = DarkOccult16.CAST_IRON;
        int[] paper = DarkOccult16.CREAM_PAPER;
        int[] cyan = DarkOccult16.CRYO_CYAN;

        // Brass inlaid outer border
        DarkOccult16.frame(im, 0, 0, 15, 15, brass[5], brass[2]);
        DarkOccult16.frame(im, 1, 1, 14, 14, iron[1], iron[0]);

        // Sun & Moon corner sigils
        DarkOccult16.px(im, 2, 2, brass[6]);
        DarkOccult16.px(im, 3, 2, brass[4]);
        DarkOccult16.px(im, 13, 2, cyan[5]);
        DarkOccult16.px(im, 12, 2, cyan[3]);
        DarkOccult16.px(glow, 13, 2, cyan[5]);

        // Arc of miniature spirit letters across upper board (y = 3..5)
        for (int x = 3; x <= 12; x += 2) {
            int y = (x == 3 || x == 11) ? 5 : 4;
            DarkOccult16.px(im, x, y, paper[4]);
            DarkOccult16.px(glow, x, y, cyan[4]);
        }
        // Lower YES / NO / GOODBYE gilded strip (y = 12..13)
        for (int x = 3; x <= 12; x += 2) {
            DarkOccult16.px(im, x, 12, paper[3]);
        }
        DarkOccult16.hline(im, 5, 10, 13, brass[5]);

        // Central occult spirit-fire rune circle (x=6..9, y=6..9)
        DarkOccult16.rect(im, 6, 6, 9, 9, iron[0]);
        DarkOccult16.frame(im, 6, 6, 9, 9, cyan[4], cyan[2]);
        DarkOccult16.px(im, 7, 7, cyan[6]);
        DarkOccult16.px(im, 8, 8, cyan[6]);
        DarkOccult16.px(im, 8, 7, cyan[5]);
        DarkOccult16.px(im, 7, 8, cyan[5]);

        DarkOccult16.frame(glow, 6, 6, 9, 9, cyan[5], cyan[3]);
        DarkOccult16.rect(glow, 7, 7, 8, 8, cyan[6]);

        DarkOccult16.saveBlock("sc16_ouija_top", im);
        DarkOccult16.saveBlock("sc16_ouija_top_glow", glow);
    }

    private static void saveOuijaSidePair() throws IOException {
        BufferedImage im = DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT);
        BufferedImage glow = DarkOccult16.img();
        int[] brass = DarkOccult16.AGED_BRASS;
        int[] iron = DarkOccult16.CAST_IRON;
        int[] cyan = DarkOccult16.CRYO_CYAN;

        // Rows 6..7: tabletop rim (aged brass trim)
        DarkOccult16.rect(im, 0, 6, 15, 7, brass[4]);
        DarkOccult16.hline(im, 0, 15, 6, brass[6]);
        DarkOccult16.hline(im, 0, 15, 7, brass[1]);

        // Rows 8..12: pedestal core with recessed glowing plaque (x=5..10, y=9..11)
        DarkOccult16.rect(im, 4, 8, 11, 12, iron[1]);
        DarkOccult16.frame(im, 4, 8, 11, 12, brass[4], brass[1]);
        DarkOccult16.px(im, 6, 10, cyan[5]);
        DarkOccult16.px(im, 7, 9, cyan[4]);
        DarkOccult16.px(im, 8, 10, cyan[6]);
        DarkOccult16.px(im, 9, 10, cyan[5]);
        DarkOccult16.px(glow, 6, 10, cyan[5]);
        DarkOccult16.px(glow, 7, 9, cyan[4]);
        DarkOccult16.px(glow, 8, 10, cyan[6]);
        DarkOccult16.px(glow, 9, 10, cyan[5]);

        // Rows 13..15: heavy cast-iron plinth with glowing spirit-fire vents
        DarkOccult16.rect(im, 0, 13, 15, 15, iron[2]);
        DarkOccult16.hline(im, 0, 15, 13, iron[4]);
        DarkOccult16.hline(im, 0, 15, 15, iron[0]);
        for (int x = 3; x <= 12; x += 3) {
            DarkOccult16.px(im, x, 14, cyan[5]);
            DarkOccult16.px(im, x + 1, 14, cyan[4]);
            DarkOccult16.px(glow, x, 14, cyan[5]);
            DarkOccult16.px(glow, x + 1, 14, cyan[4]);
        }

        DarkOccult16.saveBlock("sc16_ouija_side", im);
        DarkOccult16.saveBlock("sc16_ouija_side_glow", glow);
    }

    private static BufferedImage ouijaPlanchette() {
        BufferedImage im = DarkOccult16.img();
        int[] w = DarkOccult16.DARK_WALNUT;
        int[] b = DarkOccult16.AGED_BRASS;
        int[] c = DarkOccult16.CRYO_CYAN;
        // Crisp 16x16 teardrop planchette pointing -Y (north) with crystal sight lens
        int[] halfWidths = {0, 1, 1, 2, 2, 3, 4, 4, 5, 5, 5, 5, 4, 3, 2, 0};
        for (int y = 1; y <= 14; y++) {
            int hw = halfWidths[y];
            for (int x = 8 - hw; x <= 7 + hw; x++) {
                boolean border = (x == 8 - hw || x == 7 + hw || y == 1 || y == 14);
                int col = border ? b[5] : (((x + y) & 1) == 0 ? w[4] : w[3]);
                DarkOccult16.px(im, x, y, col);
            }
        }
        // Brass-rimmed peephole lens at (6..9, 8..11)
        DarkOccult16.frame(im, 6, 8, 9, 11, b[6], b[2]);
        DarkOccult16.rectAlpha(im, 7, 9, 8, 10, c[5], 130);
        // Brass pointer tip
        DarkOccult16.px(im, 7, 1, b[6]);
        DarkOccult16.px(im, 8, 1, b[6]);
        return im;
    }

    private static void saveCageBasePair() throws IOException {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false);
        BufferedImage glow = DarkOccult16.img();
        int[] iron = DarkOccult16.CAST_IRON;
        int[] brass = DarkOccult16.AGED_BRASS;
        int[] cyan = DarkOccult16.CRYO_CYAN;

        DarkOccult16.rect(im, 1, 4, 14, 11, iron[1]);
        DarkOccult16.frame(im, 1, 4, 14, 11, brass[4], brass[1]);
        // Horizontal band of binding runes
        for (int x = 3; x <= 12; x += 3) {
            DarkOccult16.px(im, x, 6, cyan[5]);
            DarkOccult16.px(im, x + 1, 7, cyan[6]);
            DarkOccult16.px(im, x, 8, cyan[4]);
            DarkOccult16.px(im, x + 1, 9, cyan[5]);
            DarkOccult16.px(glow, x, 6, cyan[5]);
            DarkOccult16.px(glow, x + 1, 7, cyan[6]);
            DarkOccult16.px(glow, x, 8, cyan[4]);
            DarkOccult16.px(glow, x + 1, 9, cyan[5]);
        }
        DarkOccult16.saveBlock("sc16_cage_base", im);
        DarkOccult16.saveBlock("sc16_cage_base_glow", glow);
    }

    private static BufferedImage cageGlassBars() {
        BufferedImage im = DarkOccult16.img();
        int[] iron = DarkOccult16.CAST_IRON;
        int[] brass = DarkOccult16.AGED_BRASS;
        int[] cyan = DarkOccult16.CRYO_CYAN;
        // Faint frosted containment glass
        DarkOccult16.rectAlpha(im, 0, 0, 15, 15, cyan[2], 36);
        // Wrought-iron vertical prison bars at x=2, 7..8, 13
        for (int bx : new int[]{2, 7, 13}) {
            DarkOccult16.vline(im, bx, 0, 15, iron[3]);
            DarkOccult16.vline(im, bx + 1, 0, 15, iron[1]);
        }
        // Horizontal cross-bars at y=0, y=7..8, y=15
        DarkOccult16.hline(im, 0, 15, 0, iron[4]);
        DarkOccult16.hline(im, 0, 15, 7, brass[4]);
        DarkOccult16.hline(im, 0, 15, 8, iron[1]);
        DarkOccult16.hline(im, 0, 15, 15, iron[1]);
        // Specular glints on glass panes
        DarkOccult16.pxAlpha(im, 4, 2, cyan[6], 160);
        DarkOccult16.pxAlpha(im, 5, 3, cyan[5], 120);
        DarkOccult16.pxAlpha(im, 10, 11, cyan[5], 130);
        return im;
    }

    private static BufferedImage cageCap() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, true);
        int[] brass = DarkOccult16.AGED_BRASS;
        DarkOccult16.frame(im, 1, 1, 14, 14, brass[5], brass[1]);
        DarkOccult16.rivets(im, 1, 1, 14, 14, brass);
        return im;
    }

    private static BufferedImage darkLivingrock(boolean mossy) {
        BufferedImage im = DarkOccult16.img();
        int[] sl = DarkOccult16.SLATE;
        int[] lr = DarkOccult16.LIVINGROCK;
        int[] mv = DarkOccult16.MOSS_VINE;
        // Dark slate-livingrock cut stone masonry (moody occult Botania)
        DarkOccult16.rect(im, 0, 0, 15, 15, sl[0]);
        for (int row = 0; row < 2; row++) {
            int y0 = row * 8;
            int xOff = row * 4;
            for (int col = 0; col < 2; col++) {
                int x0 = (xOff + col * 8) & 15;
                for (int dy = 0; dy < 7; dy++) {
                    for (int dx = 0; dx < 7; dx++) {
                        int x = (x0 + dx) & 15;
                        int y = y0 + dy;
                        int c;
                        if (dy == 0 || dx == 0) {
                            c = lr[2];
                        } else if (dy == 6 || dx == 6) {
                            c = sl[1];
                        } else {
                            c = (((dx / 2 + dy / 2) & 1) == 0) ? lr[1] : sl[3];
                        }
                        DarkOccult16.px(im, x, y, c);
                    }
                }
            }
        }
        if (mossy) {
            int[][] patches = {{1, 1}, {2, 1}, {1, 2}, {2, 2}, {3, 2}, {2, 3}, {12, 1}, {13, 1}, {13, 2}, {12, 3},
                    {6, 8}, {7, 8}, {7, 9}, {8, 9}, {7, 10}};
            for (int k = 0; k < patches.length; k++) {
                DarkOccult16.px(im, patches[k][0], patches[k][1], mv[1 + (k % 3)]);
            }
        }
        return im;
    }

    private static BufferedImage darkLivingwood() {
        BufferedImage im = DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT);
        int[] c = DarkOccult16.CRYO_CYAN;
        int[] mv = DarkOccult16.MOSS_VINE;
        // Subtle glowing cyan mana-sap bark veins & moss specks
        DarkOccult16.px(im, 4, 2, c[2]);
        DarkOccult16.px(im, 4, 3, c[3]);
        DarkOccult16.px(im, 11, 9, c[2]);
        DarkOccult16.px(im, 11, 10, c[3]);
        DarkOccult16.px(im, 2, 13, mv[2]);
        DarkOccult16.px(im, 3, 14, mv[3]);
        return im;
    }

    private static void saveKeystonePair() throws IOException {
        BufferedImage im = darkLivingrock(true);
        BufferedImage glow = DarkOccult16.img();
        int[] brass = DarkOccult16.AGED_BRASS;
        DarkOccult16.frame(im, 1, 1, 14, 14, brass[5], brass[1]);
        DarkOccult16.runeGlyph(im, 5, 5, 4, DarkOccult16.CRYO_CYAN);
        DarkOccult16.runeGlyph(glow, 5, 5, 4, DarkOccult16.CRYO_CYAN);
        DarkOccult16.saveBlock("sc16_mana_keystone", im);
        DarkOccult16.saveBlock("sc16_mana_keystone_glow", glow);
    }

    private static BufferedImage manaPoolVortex() {
        BufferedImage im = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double r = Math.hypot(dx, dy);
                double a = Math.atan2(dy, dx);
                double spiral = Math.sin(a * 3.0 + r * 0.9);
                int idx = (r < 2.2) ? 6 : (r < 4.5 ? (spiral > 0 ? 5 : 4) : (spiral > 0.2 ? 4 : (r < 7.0 ? 3 : 2)));
                DarkOccult16.px(im, x, y, c[Math.max(1, Math.min(6, idx))]);
            }
        }
        return im;
    }

    private static BufferedImage winterSnowflake() {
        BufferedImage im = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        // Hollow-centered 16x16 Winter Rune snowflake (center 6..9 left transparent for Mana Spark!)
        String[] pat = {
                ".......##.......",
                ".....#.##.#.....",
                "..#...####...#..",
                "..##...##...##..",
                "...##..##..##...",
                ".#..##....##..#.",
                "..###......###..",
                "####........####",
                "####........####",
                "..###......###..",
                ".#..##....##..#.",
                "...##..##..##...",
                "..##...##...##..",
                "..#...####...#..",
                ".....#.##.#.....",
                ".......##......."
        };
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (pat[y].charAt(x) == '#') {
                    int dist = Math.abs(x - 7) + Math.abs(y - 7);
                    int col = dist <= 5 ? c[6] : (dist <= 8 ? c[5] : c[4]);
                    DarkOccult16.px(im, x, y, col);
                }
            }
        }
        return im;
    }

    private static BufferedImage manaCoreJewel() {
        BufferedImage im = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        int[] v = DarkOccult16.OCCULT_VIOLET;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int d = Math.abs(x - 7) + Math.abs(y - 7);
                int col = d <= 3 ? c[6] : (d <= 6 ? c[5] : (d <= 9 ? c[4] : v[4]));
                DarkOccult16.px(im, x, y, col);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, c[5], c[2]);
        return im;
    }

    private static BufferedImage hopperhockCalyx() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.MOSS_VINE, false);
        DarkOccult16.hline(im, 2, 13, 7, DarkOccult16.MOSS_VINE[4]);
        return im;
    }

    private static BufferedImage hopperhockPetals() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.OCCULT_VIOLET, false);
        int[] v = DarkOccult16.OCCULT_VIOLET;
        DarkOccult16.vline(im, 7, 1, 14, v[5]);
        DarkOccult16.vline(im, 8, 1, 14, v[2]);
        return im;
    }

    private static BufferedImage druidCape() {
        BufferedImage im = DarkOccult16.img();
        int[] mv = DarkOccult16.MOSS_VINE;
        int[] br = DarkOccult16.AGED_BRASS;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int shade = (x < 3 || x > 12) ? 1 : (y < 4 ? 3 : (((x + y) & 1) == 0 ? 2 : 3));
                DarkOccult16.px(im, x, y, mv[shade]);
            }
        }
        // Brass clasp at top & scalloped leaf hem at bottom
        DarkOccult16.rect(im, 6, 1, 9, 2, br[5]);
        DarkOccult16.px(im, 7, 1, br[6]);
        for (int x = 0; x < 16; x++) {
            if ((x % 4) == 0) {
                DarkOccult16.pxAlpha(im, x, 15, 0x00000000);
            } else {
                DarkOccult16.px(im, x, 14, mv[4]);
            }
        }
        return im;
    }

    private static BufferedImage creepingVines() {
        BufferedImage im = DarkOccult16.img();
        int[] mv = DarkOccult16.MOSS_VINE;
        int[] xs = {2, 3, 3, 4, 4, 3, 2, 2, 3, 4, 5, 5, 4, 3, 2, 2};
        for (int y = 0; y < 16; y++) {
            int x = xs[y];
            DarkOccult16.px(im, x, y, mv[2]);
            DarkOccult16.px(im, x + 1, y, mv[3]);
            if (y % 3 == 1) {
                DarkOccult16.px(im, x + 2, y, mv[4]);
            }
            int x2 = 13 - (xs[15 - y] / 2);
            DarkOccult16.px(im, x2, y, mv[1]);
            if (y % 2 == 0) {
                DarkOccult16.px(im, x2 - 1, y, mv[3]);
            }
        }
        return im;
    }

    private static void saveManaSightPair() throws IOException {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false);
        BufferedImage glow = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] iron = DarkOccult16.CAST_IRON;
        // Strict 1:1 aspect-ratio vertical sight tube in region x=6..9, y=3..12 (4x10 -> maps 2x5 geometry square!)
        DarkOccult16.rect(im, 6, 3, 9, 12, iron[0]);
        DarkOccult16.frame(im, 6, 3, 9, 12, br[5], br[2]);
        DarkOccult16.rect(im, 7, 4, 8, 11, c[4]);
        DarkOccult16.vline(im, 7, 4, 11, c[6]);
        DarkOccult16.vline(im, 8, 4, 11, c[4]);
        DarkOccult16.px(im, 7, 5, 0xE2FFFE);
        DarkOccult16.px(im, 8, 11, c[2]);
        DarkOccult16.rect(glow, 7, 4, 8, 11, c[4]);
        DarkOccult16.vline(glow, 7, 4, 11, c[6]);
        // Brass cross clamp at center
        DarkOccult16.hline(im, 6, 9, 7, br[5]);
        DarkOccult16.hline(im, 6, 9, 8, br[3]);
        DarkOccult16.saveBlock("sc16_mana_sight", im);
        DarkOccult16.saveBlock("sc16_mana_sight_glow", glow);
    }

    /**
     * Strict 1:1 pixel-aspect glowing cyan mana-vent rune bar for Logical Mana Receiver 16px lower panel
     * (region x=3..12, y=11..13 = exact 10x3 texels for 10x3 cuboid geometry, zero squashing).
     */
    private static void saveManaRuneBarPair() throws IOException {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        BufferedImage glow = DarkOccult16.img();
        int[] c = DarkOccult16.CRYO_CYAN;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] iron = DarkOccult16.CAST_IRON;
        // Recessed iron trough across y=10..14
        DarkOccult16.rect(im, 2, 10, 13, 14, iron[0]);
        DarkOccult16.hline(im, 2, 13, 10, br[5]);
        DarkOccult16.hline(im, 2, 13, 14, br[2]);
        // Exact 10x3 active region (x=3..12, y=11..13): 3 crisp 2x3 glowing cyan mana cells + 1px brass ribs
        int[] ribs = {3, 6, 9, 12};
        for (int rx : ribs) {
            boolean end = (rx == 3 || rx == 12);
            DarkOccult16.px(im, rx, 11, end ? br[6] : br[5]);
            DarkOccult16.px(im, rx, 12, end ? br[4] : br[3]);
            DarkOccult16.px(im, rx, 13, end ? br[2] : br[1]);
        }
        int[] cellStarts = {4, 7, 10};
        for (int cx : cellStarts) {
            boolean center = (cx == 7);
            // Row 0 (y=11): luminous icy-cyan top specular
            DarkOccult16.px(im, cx, 11, center ? c[6] : c[5]);
            DarkOccult16.px(im, cx + 1, 11, c[6]);
            // Row 1 (y=12): bright glowing mana core
            DarkOccult16.px(im, cx, 12, c[6]);
            DarkOccult16.px(im, cx + 1, 12, center ? 0xF2FFFF : c[5]);
            // Row 2 (y=13): deep saturated cyan underside
            DarkOccult16.px(im, cx, 13, c[3]);
            DarkOccult16.px(im, cx + 1, 13, c[4]);
            // Matching emissive glow mask
            DarkOccult16.px(glow, cx, 11, center ? c[6] : c[5]);
            DarkOccult16.px(glow, cx + 1, 11, c[6]);
            DarkOccult16.px(glow, cx, 12, c[6]);
            DarkOccult16.px(glow, cx + 1, 12, center ? 0xF2FFFF : c[5]);
            DarkOccult16.px(glow, cx, 13, c[3]);
            DarkOccult16.px(glow, cx + 1, 13, c[4]);
        }
        DarkOccult16.saveBlock("sc16_mana_rune_bar", im);
        DarkOccult16.saveBlock("sc16_mana_rune_bar_glow", glow);
    }

    // =========================================================================
    // 2. JSON MODELS, BLOCKSTATES, AND ITEMS FOR ALL 11 BLOCKS
    // =========================================================================

    private static void generateAllJson() throws IOException {
        Files.createDirectories(BS_DIR);
        Files.createDirectories(BLOCK_MODEL_DIR);
        Files.createDirectories(ITEM_MODEL_DIR);
        Files.createDirectories(ITEMS_DIR);

        // 1. creative_source_jar_16px (JSON rendered)
        writeBlockstateSimple("creative_source_jar_16px");
        writeCreativeSourceJarModel();
        writeItemParent("creative_source_jar_16px", "golem_logix:block/creative_source_jar_16px");
        writeItemsDef("creative_source_jar_16px");

        // 2. cryo_source_jar_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("cryo_source_jar_16px");
        writeParticleBlockModel("cryo_source_jar_16px", "golem_logix:block/sc16_bronze");
        writeCryoSourceJarItemModel();
        writeItemsDef("cryo_source_jar_16px");

        // 3. cryo_pump_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("cryo_pump_16px");
        writeParticleBlockModel("cryo_pump_16px", "golem_logix:block/sc16_dark_brick");
        writeCryoPumpItemModel();
        writeItemsDef("cryo_pump_16px");

        // 4. cryo_mixer_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("cryo_mixer_16px");
        writeParticleBlockModel("cryo_mixer_16px", "golem_logix:block/sc16_verdigris");
        writeCryoMixerItemModel();
        writeItemsDef("cryo_mixer_16px");

        // 5. cryo_distillation_tower_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("cryo_distillation_tower_16px");
        writeParticleBlockModel("cryo_distillation_tower_16px", "golem_logix:block/sc16_tower_brick");
        writeDistillationTowerItemModel();
        writeItemsDef("cryo_distillation_tower_16px");

        // 6. vis_condenser_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("vis_condenser_16px");
        writeParticleBlockModel("vis_condenser_16px", "golem_logix:block/sc16_dark_brick");
        writeVisCondenserItemModel();
        writeItemsDef("vis_condenser_16px");

        // 7. hollow_golem_head_16px (JSON rendered)
        writeBlockstateFacing("hollow_golem_head_16px");
        writeHollowGolemHeadModel();
        writeItemParent("hollow_golem_head_16px", "golem_logix:block/hollow_golem_head_16px");
        writeItemsDef("hollow_golem_head_16px");

        // 8. essentia_cryo_cauldron_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("essentia_cryo_cauldron_16px");
        writeParticleBlockModel("essentia_cryo_cauldron_16px", "golem_logix:block/sc16_golem_iron");
        writeEssentiaCauldronItemModel();
        writeItemsDef("essentia_cryo_cauldron_16px");

        // 9. ouija_board_16px (BER in-world, facing blockstate + 3D 16px integer-voxel model)
        writeBlockstateFacing("ouija_board_16px");
        writeOuijaBoardModel();
        writeItemParent("ouija_board_16px", "golem_logix:block/ouija_board_16px");
        writeItemsDef("ouija_board_16px");

        // 10. prometheus_cage_16px (BER in-world, 3D 16px integer-voxel item model)
        writeBlockstateSimple("prometheus_cage_16px");
        writeParticleBlockModel("prometheus_cage_16px", "golem_logix:block/sc16_cage_base");
        writePrometheusCageItemModel();
        writeItemsDef("prometheus_cage_16px");

        // 11. logical_mana_receiver_16px (JSON lower+upper + BER dynamics + 3D item model)
        writeBlockstateFacingHalf("logical_mana_receiver_16px");
        writeLogicalManaReceiverLowerModel();
        writeLogicalManaReceiverUpperModel();
        writeLogicalManaReceiverItemModel();
        writeItemsDef("logical_mana_receiver_16px");
    }

    // ---------- 1. Creative Source Jar (16x16 integer voxels) ----------
    private static void writeCreativeSourceJarModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_cast_iron");
        m.tex("obsidian", "golem_logix:block/sc16_cjar_obsidian");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("gauge", "golem_logix:block/sc16_gauge");
        m.tex("rune", "golem_logix:block/sc16_rune_violet");
        m.tex("glass", "golem_logix:block/sc16_cjar_glass");
        m.tex("crystal", "golem_logix:block/sc16_cjar_crystal");
        m.tex("cork", "golem_logix:block/sc16_cjar_cork");
        m.tex("cork_top", "golem_logix:block/sc16_cjar_cork_top");

        // Heavy obsidian plinth & cast-iron corner feet
        m.box(1, 0, 1, 15, 2, 15, "#obsidian");
        m.box(1, 0, 1, 3, 3, 3, "#iron");
        m.box(13, 0, 1, 15, 3, 3, "#iron");
        m.box(1, 0, 13, 3, 3, 15, "#iron");
        m.box(13, 0, 13, 15, 3, 15, "#iron");
        // Iron & aged-brass lower collar + rune plaques
        m.box(2, 2, 2, 14, 4, 14, "#iron");
        m.box(3, 3, 3, 13, 4, 13, "#brass");
        m.fullFaceBox(6, 2, 1, 10, 4, 2, "#gauge", "#brass");
        m.fullFaceBox(6, 2, 14, 10, 4, 15, "#rune", "#brass");
        // 4 aged-brass corner cage struts
        m.box(3, 4, 3, 4, 12, 4, "#brass");
        m.box(12, 4, 3, 13, 12, 4, "#brass");
        m.box(3, 4, 12, 4, 12, 13, "#brass");
        m.box(12, 4, 12, 13, 12, 13, "#brass");
        // Clear violet-tinted glass flask
        m.box(4, 4, 4, 12, 12, 12, "#glass");
        // Glowing floating violet-cyan infinite Source core crystal (fullbright)
        m.glowBox(6, 6, 6, 10, 10, 10, "#crystal");
        m.glowBox(7, 5, 7, 9, 11, 9, "#crystal");
        // Crown collar & crimson-waxed walnut stopper
        m.box(3, 12, 3, 13, 13, 13, "#brass");
        m.box(4, 13, 4, 12, 14, 12, "#iron");
        m.box(5, 14, 5, 11, 16, 11, "#cork", "#cork_top", "#cork");

        writeJson(BLOCK_MODEL_DIR.resolve("creative_source_jar_16px.json"), m.build());
    }

    // ---------- 2. Cryo-Source Jar Item Model (16x16 integer voxels) ----------
    private static void writeCryoSourceJarItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_bronze");
        m.tex("brick", "golem_logix:block/sc16_dark_brick");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("bronze", "golem_logix:block/sc16_bronze");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("frame", "golem_logix:block/sc16_verdigris");
        m.tex("glass", "golem_logix:block/sc16_glass");
        m.tex("cryo", "golem_logix:block/sc16_frost");
        m.tex("snow", "golem_logix:block/sc16_snow");
        m.tex("rune", "golem_logix:block/sc16_rune_cyan");

        // Dark plinth
        m.box(2, 0, 2, 14, 1, 14, "#iron");
        m.box(2, 1, 2, 14, 4, 14, "#brick");
        m.fullFaceBox(5, 1, 1, 11, 3, 2, "#rune", "#brass");
        m.box(2, 4, 2, 14, 5, 14, "#bronze");
        // Verdigris corner frame + glass + glowing cryo fill
        m.box(3, 5, 3, 4, 12, 4, "#frame");
        m.box(12, 5, 3, 13, 12, 4, "#frame");
        m.box(3, 5, 12, 4, 12, 13, "#frame");
        m.box(12, 5, 12, 13, 12, 13, "#frame");
        m.box(4, 5, 4, 12, 12, 12, "#glass");
        m.glowBox(5, 5, 5, 11, 10, 11, "#cryo");
        // Louvred aged-brass cap + snow crown + vent
        m.box(3, 12, 3, 13, 14, 13, "#brass");
        m.box(2, 14, 2, 14, 15, 14, "#snow");
        m.box(7, 15, 7, 9, 16, 9, "#brass");

        writeJson(ITEM_MODEL_DIR.resolve("cryo_source_jar_16px.json"), m.build());
    }

    // ---------- 3. Cryo-Pump Item Model (16x16 integer voxels) ----------
    private static void writeCryoPumpItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_dark_brick");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("brick", "golem_logix:block/sc16_dark_brick");
        m.tex("copper", "golem_logix:block/sc16_dark_copper");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("frame", "golem_logix:block/sc16_verdigris");
        m.tex("glass", "golem_logix:block/sc16_glass");
        m.tex("cryo", "golem_logix:block/sc16_frost");
        m.tex("gauge", "golem_logix:block/sc16_gauge");
        m.tex("snow", "golem_logix:block/sc16_snow");

        // Plinth + gauge
        m.box(1, 0, 1, 15, 1, 15, "#iron");
        m.box(1, 1, 1, 15, 4, 15, "#brick");
        m.box(1, 4, 1, 15, 5, 15, "#iron");
        m.fullFaceBox(2, 1, 0, 5, 4, 1, "#gauge", "#brass");
        // Rear copper intake collar
        m.box(5, 5, 13, 11, 11, 16, "#copper");
        m.box(4, 5, 15, 12, 12, 16, "#brass");
        // Left water/frost chamber
        m.box(7, 5, 2, 15, 6, 13, "#frame");
        m.box(7, 13, 2, 15, 14, 13, "#frame");
        m.box(8, 6, 3, 14, 13, 12, "#glass");
        m.glowBox(9, 6, 4, 13, 11, 11, "#cryo");
        m.box(8, 14, 3, 14, 15, 12, "#snow");
        m.box(10, 15, 6, 12, 16, 8, "#brass");
        // Right dark-copper pump cylinder + piston & lever
        m.box(2, 5, 5, 6, 12, 10, "#copper");
        m.box(1, 8, 4, 7, 9, 11, "#brass");
        m.box(3, 12, 7, 5, 15, 9, "#brass");
        m.box(1, 14, 7, 7, 15, 8, "#brass");

        writeJson(ITEM_MODEL_DIR.resolve("cryo_pump_16px.json"), m.build());
    }

    // ---------- 4. Cryo-Mixer Item Model (16x16 integer voxels) ----------
    private static void writeCryoMixerItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_verdigris");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("brick", "golem_logix:block/sc16_dark_brick");
        m.tex("copper", "golem_logix:block/sc16_dark_copper");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("frame", "golem_logix:block/sc16_verdigris");
        m.tex("glass", "golem_logix:block/sc16_glass");
        m.tex("cryo", "golem_logix:block/sc16_frost");
        m.tex("snow", "golem_logix:block/sc16_snow");
        m.tex("gauge", "golem_logix:block/sc16_gauge");

        // Plinth + wings + central verdigris core
        m.box(1, 0, 1, 15, 3, 15, "#brick");
        m.box(1, 3, 1, 15, 4, 15, "#iron");
        m.box(1, 4, 2, 5, 9, 14, "#brass");
        m.box(11, 4, 2, 15, 9, 14, "#brass");
        m.box(5, 4, 3, 11, 10, 13, "#frame");
        m.fullFaceBox(6, 6, 2, 10, 9, 3, "#gauge", "#brass");
        // Front output tray with snow
        m.box(9, 3, 0, 15, 4, 2, "#brass");
        m.box(10, 4, 0, 13, 6, 2, "#snow");
        // Twin upper flasks (water + cryo)
        m.box(2, 9, 4, 7, 14, 12, "#glass");
        m.glowBox(3, 9, 5, 6, 13, 11, "#cryo");
        m.box(9, 9, 4, 14, 14, 12, "#glass");
        m.box(10, 9, 5, 13, 12, 11, "#frame");
        // Snow caps & top copper manifold
        m.box(2, 14, 4, 7, 15, 12, "#snow");
        m.box(9, 14, 4, 14, 15, 12, "#snow");
        m.box(4, 15, 7, 12, 16, 9, "#copper");

        writeJson(ITEM_MODEL_DIR.resolve("cryo_mixer_16px.json"), m.build());
    }

    // ---------- 5. Cryo-Distillation Tower Item Model (16x16 integer voxels) ----------
    private static void writeDistillationTowerItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_tower_brick");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("brick", "golem_logix:block/sc16_tower_brick");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("frame", "golem_logix:block/sc16_verdigris");
        m.tex("glass", "golem_logix:block/sc16_glass");
        m.tex("blood", "golem_logix:block/sc16_tower_blood");
        m.tex("rune", "golem_logix:block/sc16_rune_crimson");
        m.tex("snow", "golem_logix:block/sc16_snow");
        m.tex("cryo", "golem_logix:block/sc16_frost");

        // Deep blood-burgundy masonry plinth with crimson rune band
        m.box(2, 0, 2, 14, 4, 14, "#brick");
        m.fullFaceBox(4, 1, 1, 12, 3, 2, "#rune", "#iron");
        m.box(2, 4, 2, 14, 5, 14, "#iron");
        // Distillation glass column + crimson blood / cryo internal core
        m.box(3, 5, 3, 4, 11, 4, "#frame");
        m.box(12, 5, 3, 13, 11, 4, "#frame");
        m.box(3, 5, 12, 4, 11, 13, "#frame");
        m.box(12, 5, 12, 13, 11, 13, "#frame");
        m.box(4, 5, 4, 12, 11, 12, "#glass");
        m.glowBox(6, 5, 6, 10, 9, 10, "#blood");
        m.glowBox(6, 9, 6, 10, 11, 10, "#cryo");
        // Brass louvred head + snow + vent spout
        m.box(3, 11, 3, 13, 14, 13, "#brass");
        m.box(2, 14, 2, 14, 15, 14, "#snow");
        m.box(7, 15, 7, 9, 16, 9, "#brass");

        writeJson(ITEM_MODEL_DIR.resolve("cryo_distillation_tower_16px.json"), m.build());
    }

    // ---------- 6. Vis Condenser Item Model (16x16 integer voxels) ----------
    private static void writeVisCondenserItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_dark_brick");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("brick", "golem_logix:block/sc16_dark_brick");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("frame", "golem_logix:block/sc16_verdigris");
        m.tex("glass", "golem_logix:block/sc16_glass");
        m.tex("gauge", "golem_logix:block/sc16_gauge");
        m.tex("crystal", "golem_logix:block/sc16_cjar_crystal");
        m.tex("snow", "golem_logix:block/sc16_snow");

        // Plinth with front Aura manometer
        m.box(2, 0, 2, 14, 5, 14, "#brick");
        m.box(1, 0, 1, 15, 1, 15, "#iron");
        m.fullFaceBox(5, 1, 1, 11, 5, 2, "#gauge", "#brass");
        // Condenser glass cylinder + violet Vis crystal
        m.box(3, 5, 3, 13, 6, 13, "#frame");
        m.box(4, 6, 4, 12, 11, 12, "#glass");
        m.glowBox(6, 7, 6, 10, 10, 10, "#crystal");
        m.box(3, 11, 3, 13, 12, 13, "#brass");
        m.box(2, 12, 2, 14, 13, 14, "#snow");
        // Top brass armillary sphere frame
        m.box(7, 13, 7, 9, 14, 9, "#brass");
        m.box(5, 14, 7, 11, 16, 9, "#brass");
        m.glowBox(7, 14, 7, 9, 16, 9, "#crystal");

        writeJson(ITEM_MODEL_DIR.resolve("vis_condenser_16px.json"), m.build());
    }

    // ---------- 7. Hollow Golem Head (16x16 integer voxels, carved frosty snow-white head) ----------
    private static void writeHollowGolemHeadModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:cutout");
        m.tex("particle", "golem_logix:block/sc16_head_snow");
        m.tex("snow", "golem_logix:block/sc16_head_snow");
        m.tex("shadow", "golem_logix:block/sc16_head_shadow");
        m.tex("cavity", "golem_logix:block/sc16_head_cavity");
        m.tex("slit", "golem_logix:block/sc16_head_slit");
        m.tex("rim", "golem_logix:block/sc16_head_rim");

        // Basin floor (integer 2..14)
        m.box(2, 0, 2, 14, 2, 14, "#shadow", "#cavity", "#shadow");
        // 4 hollow frosty snow-white skull walls (Y 2..10, open cavity 4..12)
        m.box(2, 2, 2, 14, 10, 4, "#snow", "#cavity", "#shadow");
        m.box(2, 2, 12, 14, 10, 14, "#snow", "#cavity", "#shadow");
        m.box(2, 2, 4, 4, 10, 12, "#snow", "#cavity", "#shadow");
        m.box(12, 2, 4, 14, 10, 12, "#snow", "#cavity", "#shadow");
        // Heavy carved brow ridge
        m.box(2, 8, 1, 14, 10, 2, "#snow");
        // Iconic protruding frosty Iron Golem nose
        m.box(6, 3, 0, 10, 8, 2, "#snow");
        // Deep dark hollow eye slits flanking nose
        m.box(3, 6, 1, 6, 8, 2, "#slit");
        m.box(10, 6, 1, 13, 8, 2, "#slit");
        // Carved dark mouth slit beneath nose
        m.box(5, 2, 1, 11, 3, 2, "#slit");
        // Frosted cheekbone ledges
        m.box(2, 5, 1, 6, 6, 2, "#shadow");
        m.box(10, 5, 1, 14, 6, 2, "#shadow");
        // Thick riveted aged-brass & dark-walnut cauldron top rim (Y 10..12, open interior 4..12)
        m.box(1, 10, 1, 15, 12, 4, "#rim");
        m.box(1, 10, 12, 15, 12, 15, "#rim");
        m.box(1, 10, 4, 4, 12, 12, "#rim");
        m.box(12, 10, 4, 15, 12, 12, "#rim");

        writeJson(BLOCK_MODEL_DIR.resolve("hollow_golem_head_16px.json"), m.build());
    }

    // ---------- 8. Essentia Cryo-Cauldron Item Model (16x16 integer voxels) ----------
    private static void writeEssentiaCauldronItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:cutout");
        m.tex("particle", "golem_logix:block/sc16_golem_iron");
        m.tex("iron", "golem_logix:block/sc16_golem_iron");
        m.tex("dark", "golem_logix:block/sc16_cast_iron");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("eye", "golem_logix:block/sc16_golem_eye");
        m.tex("frost", "golem_logix:block/sc16_frost");
        m.tex("brew", "golem_logix:block/sc16_cauldron_brew");
        m.tex("violet", "golem_logix:block/sc16_rune_violet");

        // Heat-sink base with frost ring
        m.box(1, 0, 1, 15, 2, 15, "#dark");
        m.box(2, 2, 2, 14, 4, 14, "#brass");
        m.glowBox(1, 0, 1, 3, 3, 3, "#frost");
        m.glowBox(13, 0, 1, 15, 3, 3, "#frost");
        // Hollowed Iron Golem Head cauldron
        m.box(2, 4, 2, 14, 14, 14, "#iron");
        m.box(6, 5, 1, 10, 11, 2, "#iron");
        m.box(2, 11, 1, 14, 13, 2, "#iron");
        m.box(3, 9, 1, 6, 11, 2, "#eye");
        m.box(10, 9, 1, 13, 11, 2, "#eye");
        // Brass cauldron rim + bubbling cyan-violet brew inside
        m.box(1, 14, 1, 15, 16, 4, "#brass");
        m.box(1, 14, 12, 15, 16, 15, "#brass");
        m.box(1, 14, 4, 4, 16, 12, "#brass");
        m.box(12, 14, 4, 15, 16, 12, "#brass");
        m.glowBox(4, 13, 4, 12, 15, 12, "#brew");
        // Side Auram (+X) & Gelum (-X) nozzles
        m.box(14, 6, 6, 16, 10, 10, "#brass");
        m.glowBox(15, 7, 7, 16, 9, 9, "#violet");
        m.box(0, 6, 6, 2, 10, 10, "#brass");
        m.glowBox(0, 7, 7, 1, 9, 9, "#frost");

        writeJson(ITEM_MODEL_DIR.resolve("essentia_cryo_cauldron_16px.json"), m.build());
    }

    // ---------- 9. Ouija Board (16x16 integer voxels) ----------
    private static void writeOuijaBoardModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:cutout");
        m.tex("particle", "golem_logix:block/sc16_ouija_side");
        m.tex("top", "golem_logix:block/sc16_ouija_top");
        m.tex("side", "golem_logix:block/sc16_ouija_side");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("dark", "golem_logix:block/sc16_cast_iron");

        // Integer-voxel plinth base (1..15, Y 0..3)
        m.box(1, 0, 1, 15, 3, 15, "#side", "#dark", "#dark");
        // Pedestal core (3..13, Y 3..8)
        m.box(3, 3, 3, 13, 8, 13, "#side", "#dark", "#dark");
        // Tabletop slab (1..15, Y 8..10) with full 16x16 Ouija board top face
        m.boxTopFull(1, 8, 1, 15, 10, 15, "#side", "#top", "#dark");
        // 4 aged-brass corner brackets
        m.box(0, 8, 0, 2, 10, 2, "#brass");
        m.box(14, 8, 0, 16, 10, 2, "#brass");
        m.box(0, 8, 14, 2, 10, 16, "#brass");
        m.box(14, 8, 14, 16, 10, 16, "#brass");

        writeJson(BLOCK_MODEL_DIR.resolve("ouija_board_16px.json"), m.build());
    }

    // ---------- 10. Prometheus Cage Item Model (16x16 integer voxels) ----------
    private static void writePrometheusCageItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:translucent");
        m.tex("particle", "golem_logix:block/sc16_cage_base");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("base", "golem_logix:block/sc16_cage_base");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("bars", "golem_logix:block/sc16_cage_bars");
        m.tex("cap", "golem_logix:block/sc16_cage_cap");
        m.tex("spirit", "golem_logix:block/sc16_cjar_crystal");

        // Plinth
        m.box(1, 0, 1, 15, 1, 15, "#iron");
        m.box(1, 1, 1, 15, 4, 15, "#base");
        m.box(2, 4, 2, 14, 5, 14, "#brass");
        // Wrought-iron corner struts + bars + trapped spirit glow inside
        m.box(2, 5, 2, 3, 13, 3, "#iron");
        m.box(13, 5, 2, 14, 13, 3, "#iron");
        m.box(2, 5, 13, 3, 13, 14, "#iron");
        m.box(13, 5, 13, 14, 13, 14, "#iron");
        m.box(3, 5, 3, 13, 13, 13, "#bars");
        m.glowBox(6, 7, 6, 10, 11, 10, "#spirit");
        // Containment cap
        m.box(1, 13, 1, 15, 15, 15, "#cap");
        m.box(6, 15, 6, 10, 16, 10, "#brass");

        writeJson(ITEM_MODEL_DIR.resolve("prometheus_cage_16px.json"), m.build());
    }

    // ---------- 11. Logical Mana Receiver (Lower + Upper + Item, 16x16 integer voxels) ----------
    private static void writeLogicalManaReceiverLowerModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:cutout");
        m.tex("particle", "golem_logix:block/sc16_livingrock_mossy");
        m.tex("livingrock", "golem_logix:block/sc16_livingrock");
        m.tex("mossy", "golem_logix:block/sc16_livingrock_mossy");
        m.tex("walnut", "golem_logix:block/sc16_walnut");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("iron", "golem_logix:block/sc16_cast_iron");
        m.tex("sight", "golem_logix:block/sc16_mana_sight");
        m.tex("dial", "golem_logix:block/sc16_gauge");
        m.tex("rune_bar", "golem_logix:block/sc16_mana_rune_bar");

        // Dark walnut base feet + core cabinet
        m.box(0, 0, 0, 16, 2, 16, "#walnut");
        m.box(1, 2, 1, 15, 12, 15, "#walnut");
        // 4 dark mossy livingrock corner pillars
        m.box(0, 2, 0, 2, 12, 2, "#mossy");
        m.box(14, 2, 0, 16, 12, 2, "#mossy");
        m.box(0, 2, 14, 2, 12, 16, "#mossy");
        m.box(14, 2, 14, 16, 12, 16, "#mossy");
        // Front lower mana rune-vent bar (strict 1:1 10x3 UV), twin sight tubes (strict 1:1 4x10 UV), and square brass dial
        m.uvFaceBox(3, 2, 0, 13, 5, 1, 3, 11, 13, 14, "#rune_bar", "#brass", true);
        m.uvFaceBox(2, 6, 0, 4, 11, 1, 6, 3, 10, 13, "#sight", "#brass", true);
        m.uvFaceBox(12, 6, 0, 14, 11, 1, 6, 3, 10, 13, "#sight", "#brass", true);
        m.fullFaceBox(5, 6, 0, 11, 12, 1, "#dial", "#brass");
        // Aged-brass belt molding (Y 12..13)
        m.box(0, 12, 0, 16, 13, 16, "#brass");
        // Open Livingrock-slate Mana Basin walls (Y 13..16, open cavity 2..14 for BER vortex!)
        m.box(0, 13, 0, 16, 16, 2, "#mossy", "#livingrock", "#brass");
        m.box(0, 13, 14, 16, 16, 16, "#livingrock", "#livingrock", "#brass");
        m.box(0, 13, 2, 2, 16, 14, "#livingrock", "#livingrock", "#brass");
        m.box(14, 13, 2, 16, 16, 14, "#livingrock", "#livingrock", "#brass");
        // Dark basin floor (Y 13..14)
        m.box(2, 13, 2, 14, 14, 14, "#iron");

        writeJson(BLOCK_MODEL_DIR.resolve("logical_mana_receiver_16px_lower.json"), m.build());
    }

    private static void writeLogicalManaReceiverUpperModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:cutout");
        m.tex("particle", "golem_logix:block/sc16_livingwood");
        m.tex("wood", "golem_logix:block/sc16_livingwood");
        m.tex("keystone", "golem_logix:block/sc16_mana_keystone");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("calyx", "golem_logix:block/sc16_mana_calyx");
        m.tex("petals", "golem_logix:block/sc16_mana_petals");
        m.tex("vines", "golem_logix:block/sc16_mana_vines");

        // Twin dark livingwood vertical arch posts (X 1..3 & X 13..15, Z 7..9)
        m.box(1, 0, 7, 3, 14, 9, "#wood");
        m.box(13, 0, 7, 15, 14, 9, "#wood");
        // Brass collar bands on posts
        m.box(0, 5, 6, 3, 6, 10, "#brass");
        m.box(13, 5, 6, 16, 6, 10, "#brass");
        m.box(0, 11, 6, 3, 12, 10, "#brass");
        m.box(13, 11, 6, 16, 12, 10, "#brass");
        // Stepped livingwood arch arms curving inward over the snowflake aperture
        m.box(2, 14, 7, 5, 16, 9, "#wood");
        m.box(11, 14, 7, 14, 16, 9, "#wood");
        m.box(4, 15, 7, 6, 17, 9, "#wood");
        m.box(10, 15, 7, 12, 17, 9, "#wood");
        // Glowing carved Livingrock arch keystone
        m.box(6, 15, 6, 10, 18, 10, "#keystone");
        // Upside-down Botania Hopperhock suspended from keystone underside
        m.box(6, 14, 6, 10, 15, 10, "#calyx");
        m.box(6, 12, 6, 10, 14, 10, "#petals");
        m.box(5, 12, 7, 6, 14, 9, "#petals");
        m.box(10, 12, 7, 11, 14, 9, "#petals");
        m.box(7, 12, 5, 9, 14, 6, "#petals");
        m.box(7, 12, 10, 9, 14, 11, "#petals");
        // Creeping vine fringes on posts (integer bounds, non-coplanar)
        m.box(1, 1, 6, 3, 11, 7, "#vines");
        m.box(13, 1, 6, 15, 11, 7, "#vines");

        writeJson(BLOCK_MODEL_DIR.resolve("logical_mana_receiver_16px_upper.json"), m.build());
    }

    private static void writeLogicalManaReceiverItemModel() throws IOException {
        ModelBuilder m = new ModelBuilder("minecraft:cutout");
        m.tex("particle", "golem_logix:block/sc16_livingrock_mossy");
        m.tex("livingrock", "golem_logix:block/sc16_livingrock");
        m.tex("mossy", "golem_logix:block/sc16_livingrock_mossy");
        m.tex("walnut", "golem_logix:block/sc16_walnut");
        m.tex("wood", "golem_logix:block/sc16_livingwood");
        m.tex("brass", "golem_logix:block/sc16_aged_brass");
        m.tex("pool", "golem_logix:block/sc16_mana_pool");
        m.tex("dial", "golem_logix:block/sc16_gauge");
        m.tex("keystone", "golem_logix:block/sc16_mana_keystone");
        m.tex("petals", "golem_logix:block/sc16_mana_petals");
        m.tex("jewel", "golem_logix:block/sc16_mana_jewel");

        // Compact 1-block preview combining basin + vortex + livingwood arch + floating jewel
        m.box(1, 0, 1, 15, 6, 15, "#walnut");
        m.fullFaceBox(5, 0, 0, 11, 6, 1, "#dial", "#brass");
        m.box(1, 6, 1, 15, 7, 15, "#brass");
        m.box(1, 7, 1, 15, 9, 3, "#mossy");
        m.box(1, 7, 13, 15, 9, 15, "#livingrock");
        m.box(1, 7, 3, 3, 9, 13, "#livingrock");
        m.box(13, 7, 3, 15, 9, 13, "#livingrock");
        m.glowBox(3, 7, 3, 13, 8, 13, "#pool");
        // Trellis arch + floating mana crystal
        m.box(1, 9, 7, 3, 15, 9, "#wood");
        m.box(13, 9, 7, 15, 15, 9, "#wood");
        m.box(3, 14, 7, 13, 16, 9, "#wood");
        m.box(6, 14, 6, 10, 16, 10, "#keystone");
        m.box(7, 13, 7, 9, 14, 9, "#petals");
        m.glowBox(7, 10, 7, 9, 12, 9, "#jewel");

        writeJson(ITEM_MODEL_DIR.resolve("logical_mana_receiver_16px.json"), m.build());
    }

    // =========================================================================
    // 3. JSON WRITER & INTEGER-VOXEL MODEL BUILDER (STRICT 1:1 UVs)
    // =========================================================================

    private static void writeBlockstateSimple(String id) throws IOException {
        String json = "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/" + id + "\"}\n  }\n}\n";
        writeJson(BS_DIR.resolve(id + ".json"), json);
    }

    private static void writeBlockstateFacing(String id) throws IOException {
        String json = "{\n  \"variants\": {\n"
                + "    \"facing=north\": {\"model\": \"golem_logix:block/" + id + "\"},\n"
                + "    \"facing=east\":  {\"model\": \"golem_logix:block/" + id + "\", \"y\": 90},\n"
                + "    \"facing=south\": {\"model\": \"golem_logix:block/" + id + "\", \"y\": 180},\n"
                + "    \"facing=west\":  {\"model\": \"golem_logix:block/" + id + "\", \"y\": 270}\n"
                + "  }\n}\n";
        writeJson(BS_DIR.resolve(id + ".json"), json);
    }

    private static void writeBlockstateFacingHalf(String id) throws IOException {
        String json = "{\n  \"variants\": {\n"
                + "    \"facing=north,half=lower\": {\"model\": \"golem_logix:block/" + id + "_lower\"},\n"
                + "    \"facing=east,half=lower\":  {\"model\": \"golem_logix:block/" + id + "_lower\", \"y\": 90},\n"
                + "    \"facing=south,half=lower\": {\"model\": \"golem_logix:block/" + id + "_lower\", \"y\": 180},\n"
                + "    \"facing=west,half=lower\":  {\"model\": \"golem_logix:block/" + id + "_lower\", \"y\": 270},\n"
                + "    \"facing=north,half=upper\": {\"model\": \"golem_logix:block/" + id + "_upper\"},\n"
                + "    \"facing=east,half=upper\":  {\"model\": \"golem_logix:block/" + id + "_upper\", \"y\": 90},\n"
                + "    \"facing=south,half=upper\": {\"model\": \"golem_logix:block/" + id + "_upper\", \"y\": 180},\n"
                + "    \"facing=west,half=upper\":  {\"model\": \"golem_logix:block/" + id + "_upper\", \"y\": 270}\n"
                + "  }\n}\n";
        writeJson(BS_DIR.resolve(id + ".json"), json);
    }

    private static void writeParticleBlockModel(String id, String particleTex) throws IOException {
        String json = "{\n  \"textures\": {\n    \"particle\": \"" + particleTex + "\"\n  }\n}\n";
        writeJson(BLOCK_MODEL_DIR.resolve(id + ".json"), json);
    }

    private static void writeItemParent(String id, String parent) throws IOException {
        String json = "{\n  \"parent\": \"" + parent + "\"\n}\n";
        writeJson(ITEM_MODEL_DIR.resolve(id + ".json"), json);
    }

    private static void writeItemsDef(String id) throws IOException {
        String json = "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"golem_logix:item/" + id + "\"\n  }\n}\n";
        writeJson(ITEMS_DIR.resolve(id + ".json"), json);
    }

    private static void writeJson(Path p, String content) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, content, StandardCharsets.UTF_8);
    }

    private static final class ModelBuilder {
        private final String renderType;
        private final Map<String, String> textures = new LinkedHashMap<>();
        private final List<String> elements = new ArrayList<>();

        ModelBuilder(String renderType) {
            this.renderType = renderType;
        }

        void tex(String key, String path) {
            textures.put(key, path);
        }

        void box(int x0, int y0, int z0, int x1, int y1, int z1, String allTex) {
            box(x0, y0, z0, x1, y1, z1, allTex, allTex, allTex, false, false, false);
        }

        void box(int x0, int y0, int z0, int x1, int y1, int z1, String sideTex, String topTex, String botTex) {
            box(x0, y0, z0, x1, y1, z1, sideTex, topTex, botTex, false, false, false);
        }

        void glowBox(int x0, int y0, int z0, int x1, int y1, int z1, String allTex) {
            box(x0, y0, z0, x1, y1, z1, allTex, allTex, allTex, true, false, false);
        }

        void fullFaceBox(int x0, int y0, int z0, int x1, int y1, int z1, String frontTex, String trimTex) {
            uvFaceBox(x0, y0, z0, x1, y1, z1, 0, 0, 16, 16, frontTex, trimTex, false);
        }

        void uvFaceBox(int x0, int y0, int z0, int x1, int y1, int z1,
                       int u0, int v0, int u1, int v1, String frontTex, String trimTex, boolean emissiveFront) {
            String light = emissiveFront ? ", \"neoforge_data\": {\"block_light\": 12, \"sky_light\": 12}" : "";
            StringBuilder sb = new StringBuilder();
            sb.append("    {\n");
            sb.append("      \"from\": [").append(x0).append(", ").append(y0).append(", ").append(z0).append("],\n");
            sb.append("      \"to\": [").append(x1).append(", ").append(y1).append(", ").append(z1).append("],\n");
            sb.append("      \"faces\": {\n");
            sb.append("        \"north\": {\"uv\": [").append(u0).append(", ").append(v0).append(", ").append(u1).append(", ").append(v1).append("], \"texture\": \"").append(frontTex).append("\"").append(light).append("},\n");
            sb.append("        \"south\": {\"uv\": [").append(u0).append(", ").append(v0).append(", ").append(u1).append(", ").append(v1).append("], \"texture\": \"").append(frontTex).append("\"").append(light).append("},\n");
            sb.append("        \"east\":  {\"uv\": [").append(clampUv(16 - z1)).append(", ").append(clampUv(16 - y1)).append(", ").append(clampUv(16 - z0)).append(", ").append(clampUv(16 - y0)).append("], \"texture\": \"").append(trimTex).append("\"},\n");
            sb.append("        \"west\":  {\"uv\": [").append(clampUv(z0)).append(", ").append(clampUv(16 - y1)).append(", ").append(clampUv(z1)).append(", ").append(clampUv(16 - y0)).append("], \"texture\": \"").append(trimTex).append("\"},\n");
            sb.append("        \"up\":    {\"uv\": [").append(clampUv(x0)).append(", ").append(clampUv(z0)).append(", ").append(clampUv(x1)).append(", ").append(clampUv(z1)).append("], \"texture\": \"").append(trimTex).append("\"},\n");
            sb.append("        \"down\":  {\"uv\": [").append(clampUv(x0)).append(", ").append(clampUv(16 - z1)).append(", ").append(clampUv(x1)).append(", ").append(clampUv(16 - z0)).append("], \"texture\": \"").append(trimTex).append("\"}\n");
            sb.append("      }\n");
            sb.append("    }");
            elements.add(sb.toString());
        }

        void boxTopFull(int x0, int y0, int z0, int x1, int y1, int z1, String sideTex, String topTex, String botTex) {
            box(x0, y0, z0, x1, y1, z1, sideTex, topTex, botTex, false, true, false);
        }

        private void box(int x0, int y0, int z0, int x1, int y1, int z1, String sideTex, String topTex, String botTex,
                         boolean fullBright, boolean fullTopUv, boolean unused) {
            String light = fullBright ? ", \"neoforge_data\": {\"block_light\": 15, \"sky_light\": 15}" : "";
            int nU0 = clampUv(16 - x1), nU1 = clampUv(16 - x0);
            int sU0 = clampUv(x0), sU1 = clampUv(x1);
            int wU0 = clampUv(z0), wU1 = clampUv(z1);
            int eU0 = clampUv(16 - z1), eU1 = clampUv(16 - z0);
            int v0 = clampUv(16 - y1), v1 = clampUv(16 - y0);
            if (v0 == v1) {
                v0 = 0;
                v1 = Math.min(16, Math.max(1, y1 - y0));
            }
            int tU0 = fullTopUv ? 0 : clampUv(x0);
            int tV0 = fullTopUv ? 0 : clampUv(z0);
            int tU1 = fullTopUv ? 16 : clampUv(x1);
            int tV1 = fullTopUv ? 16 : clampUv(z1);

            StringBuilder sb = new StringBuilder();
            sb.append("    {\n");
            sb.append("      \"from\": [").append(x0).append(", ").append(y0).append(", ").append(z0).append("],\n");
            sb.append("      \"to\": [").append(x1).append(", ").append(y1).append(", ").append(z1).append("],\n");
            sb.append("      \"faces\": {\n");
            sb.append("        \"north\": {\"uv\": [").append(nU0).append(", ").append(v0).append(", ").append(nU1).append(", ").append(v1).append("], \"texture\": \"").append(sideTex).append("\"").append(light).append("},\n");
            sb.append("        \"south\": {\"uv\": [").append(sU0).append(", ").append(v0).append(", ").append(sU1).append(", ").append(v1).append("], \"texture\": \"").append(sideTex).append("\"").append(light).append("},\n");
            sb.append("        \"west\":  {\"uv\": [").append(wU0).append(", ").append(v0).append(", ").append(wU1).append(", ").append(v1).append("], \"texture\": \"").append(sideTex).append("\"").append(light).append("},\n");
            sb.append("        \"east\":  {\"uv\": [").append(eU0).append(", ").append(v0).append(", ").append(eU1).append(", ").append(v1).append("], \"texture\": \"").append(sideTex).append("\"").append(light).append("},\n");
            sb.append("        \"up\":    {\"uv\": [").append(tU0).append(", ").append(tV0).append(", ").append(tU1).append(", ").append(tV1).append("], \"texture\": \"").append(topTex).append("\"").append(light).append("},\n");
            sb.append("        \"down\":  {\"uv\": [").append(clampUv(x0)).append(", ").append(clampUv(16 - z1)).append(", ").append(clampUv(x1)).append(", ").append(clampUv(16 - z0)).append("], \"texture\": \"").append(botTex).append("\"").append(light).append("}\n");
            sb.append("      }\n");
            sb.append("    }");
            elements.add(sb.toString());
        }

        private static int clampUv(int v) {
            return Math.max(0, Math.min(16, v));
        }

        String build() {
            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            sb.append("  \"parent\": \"minecraft:block/block\",\n");
            sb.append("  \"ambientocclusion\": false,\n");
            sb.append("  \"render_type\": \"").append(renderType).append("\",\n");
            sb.append("  \"textures\": {\n");
            int idx = 0;
            for (Map.Entry<String, String> e : textures.entrySet()) {
                sb.append("    \"").append(e.getKey()).append("\": \"").append(e.getValue()).append("\"");
                if (++idx < textures.size()) sb.append(",");
                sb.append("\n");
            }
            sb.append("  },\n");
            sb.append("  \"elements\": [\n");
            for (int i = 0; i < elements.size(); i++) {
                sb.append(elements.get(i));
                if (i + 1 < elements.size()) sb.append(",");
                sb.append("\n");
            }
            sb.append("  ]\n");
            sb.append("}\n");
            return sb.toString();
        }
    }
}
