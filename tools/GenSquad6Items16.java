import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Squad 6 procedural 16x16 Dark Occult-Victorian pixel-art generator for all 46 flat 2D items in ModItems16.java.
 * Every icon is hand-crafted pixel-by-pixel on an exact 16x16 grid with transparent background,
 * crisp 1px hue-shifted dark contours, top-left highlights, and bottom-right shading.
 */
public final class GenSquad6Items16 {
    private static final Path MODELS_ITEM_DIR = Path.of("src/main/resources/assets/golem_logix/models/item");
    private static final Path ITEMS_DEF_DIR   = Path.of("src/main/resources/assets/golem_logix/items");

    // Additional cohesive occult-victorian accent ramps (dark -> light)
    private static final int[] SAPPHIRE  = {0x09163B, 0x132B6E, 0x1E46A6, 0x2F68DB, 0x6298FA, 0xB8D8FF, 0xECF6FF};
    private static final int[] EMBER     = {0x2B0904, 0x5A1408, 0x91220C, 0xC83C12, 0xEB6B1E, 0xFAA43C, 0xFFE484};
    private static final int[] SILVER    = {0x1E222A, 0x3A414E, 0x5E687A, 0x8490A4, 0xABB7CA, 0xCED8E6, 0xEFF4FA};
    private static final int[] GOLD_ACC  = {0x2B1B04, 0x563809, 0x845A10, 0xB5831B, 0xDCA82C, 0xF2CC54, 0xFFF0A6};
    private static final int[] LEATHER   = {0x160A06, 0x29130B, 0x3E1E12, 0x542A1A, 0x6D3924, 0x8A4E34};
    private static final int[] BLUE_IRON = {0x0C131C, 0x162231, 0x23344A, 0x344B66, 0x4A6685, 0x6887A8, 0x90AECB};

    private static final Set<String> HANDHELD_ITEMS = Set.of(
            "forge_hammer_16px",
            "brass_setting_caliper_16px"
    );

    public static void main(String[] args) throws Exception {
        Map<String, BufferedImage> icons = new LinkedHashMap<>();

        // 1. Flattened Plates (3)
        icons.put("flattened_iron_core_16px", flattenedIronCore());
        icons.put("flattened_copper_matrix_16px", flattenedCopperMatrix());
        icons.put("flattened_cryo_substrate_16px", flattenedCryoSubstrate());

        // 2. Golem Minds (6)
        icons.put("raw_iron_mind_16px", rawMind(DarkOccult16.CAST_IRON, null, DarkOccult16.CRYO_CYAN, false));
        icons.put("raw_copper_mind_16px", rawMind(DarkOccult16.DARK_COPPER, DarkOccult16.WEATHERED_COPPER, DarkOccult16.CRYO_CYAN, false));
        icons.put("raw_snow_mind_16px", rawMind(DarkOccult16.FROST_SNOW, null, DarkOccult16.CRYO_CYAN, true));
        icons.put("torn_iron_mind_16px", tornMind(DarkOccult16.CAST_IRON, null, false));
        icons.put("torn_copper_mind_16px", tornMind(DarkOccult16.DARK_COPPER, DarkOccult16.WEATHERED_COPPER, false));
        icons.put("torn_snow_mind_16px", tornMind(DarkOccult16.FROST_SNOW, null, true));

        // 3. Occult Catalysts (3)
        icons.put("imploded_wither_plasma_16px", implodedWitherPlasma());
        icons.put("interdimensional_occult_matrix_16px", interdimensionalOccultMatrix());
        icons.put("plasma_temper_16px", plasmaTemper());

        // 4. Spirit Gems (4) & Cryo-Shackles (3)
        icons.put("foliot_spirit_gem_16px", spiritGem(DarkOccult16.CAST_IRON, DarkOccult16.CRYO_CYAN, 0));
        icons.put("djinni_spirit_gem_16px", spiritGem(DarkOccult16.AGED_BRASS, SAPPHIRE, 1));
        icons.put("afrit_spirit_gem_16px", spiritGem(DarkOccult16.CAST_IRON, EMBER, 2));
        icons.put("marid_spirit_gem_16px", spiritGem(GOLD_ACC, DarkOccult16.OCCULT_VIOLET, 3));

        icons.put("djinni_cryo_shackle_16px", cryoShackle(DarkOccult16.CAST_IRON, DarkOccult16.CRYO_CYAN, 0));
        icons.put("afrit_cryo_shackle_16px", cryoShackle(DarkOccult16.DARK_COPPER, EMBER, 1));
        icons.put("marid_cryo_shackle_16px", cryoShackle(GOLD_ACC, DarkOccult16.OCCULT_VIOLET, 2));

        // 5. Grimoire (1)
        icons.put("guide_book_16px", guideBook());

        // 6. Punch Cards (3)
        icons.put("copper_punch_card_16px", copperPunchCard());
        icons.put("diamond_punch_card_16px", diamondPunchCard());
        icons.put("identity_punch_card_16px", identityPunchCard());

        // 7. Tools & Devices (5)
        icons.put("pipe_plug_16px", pipePlug());
        icons.put("brass_setting_caliper_16px", brassSettingCaliper());
        icons.put("forge_hammer_16px", forgeHammer());
        icons.put("portable_chronometer_16px", portableChronometer());
        icons.put("aetherial_aspirator_16px", aetherialAspirator());

        // 8. Telegraph Cards (3)
        icons.put("aetherial_linkage_16px", aetherialLinkage());
        icons.put("aether_resonance_core_16px", aetherResonanceCore());
        icons.put("void_glass_prism_16px", voidGlassPrism());

        // 9. Item Cassettes (5) & Fluid Cassettes (5)
        String[] tiers = {"1k", "4k", "16k", "64k", "256k"};
        for (int t = 0; t < 5; t++) {
            icons.put("copper_disk_" + tiers[t] + "_16px", copperDisk(t));
            icons.put("fluid_disk_" + tiers[t] + "_16px", fluidDisk(t));
        }

        // 10. Machine Upgrades (4)
        icons.put("compressed_coprocessor_16px", compressedCoprocessor());
        icons.put("autocraft_module_16px", autocraftModule());
        icons.put("redstone_module_16px", redstoneModule());
        icons.put("fuzzy_card_16px", fuzzyCard());

        // 11. Bucket (1)
        icons.put("cryo_source_bucket_16px", cryoSourceBucket());

        if (icons.size() != 46) {
            throw new IllegalStateException("Expected 46 icons, got " + icons.size());
        }

        boolean texturesOnly = false;
        boolean disksOnly = false;
        Path sheetPath = null;
        for (String a : args) {
            if (a.equals("--textures-only")) {
                texturesOnly = true;
            } else if (a.equals("--disks-only")) {
                disksOnly = true;
                texturesOnly = true;
            } else if (a.startsWith("--sheet=")) {
                sheetPath = Path.of(a.substring("--sheet=".length()));
            }
        }

        Files.createDirectories(DarkOccult16.ITEM_TEX_DIR);
        if (!texturesOnly) {
            Files.createDirectories(MODELS_ITEM_DIR);
            Files.createDirectories(ITEMS_DEF_DIR);
        }

        int written = 0;
        for (Map.Entry<String, BufferedImage> entry : icons.entrySet()) {
            String id = entry.getKey();
            if (disksOnly && !id.startsWith("copper_disk_") && !id.startsWith("fluid_disk_")) {
                continue;
            }
            BufferedImage im = entry.getValue();
            if (im.getWidth() != 16 || im.getHeight() != 16) {
                throw new IllegalStateException(id + " is not 16x16: " + im.getWidth() + "x" + im.getHeight());
            }
            DarkOccult16.saveItem(id, im);
            written++;
            if (!texturesOnly) {
                writeItemModel(id, HANDHELD_ITEMS.contains(id));
                writeItemDef(id);
            }
        }

        if (sheetPath != null) {
            writeContactSheet(icons, sheetPath);
            System.out.println("Wrote preview contact sheet: " + sheetPath);
        }

        System.out.println("GenSquad6Items16: generated " + written + " 16x16 item textures"
                + (disksOnly ? " (disks-only)." : (texturesOnly ? " (textures-only)." : ", models, and item defs.")));
    }

    // ========================================================================= JSON Writers

    private static void writeItemModel(String id, boolean handheld) throws IOException {
        String parent = handheld ? "minecraft:item/handheld" : "minecraft:item/generated";
        String json = "{\n"
                + "  \"parent\": \"" + parent + "\",\n"
                + "  \"textures\": {\n"
                + "    \"layer0\": \"golem_logix:item/" + id + "\"\n"
                + "  }\n"
                + "}\n";
        Files.writeString(MODELS_ITEM_DIR.resolve(id + ".json"), json, StandardCharsets.UTF_8);
    }

    private static void writeItemDef(String id) throws IOException {
        String json = "{\n"
                + "  \"model\": {\n"
                + "    \"type\": \"minecraft:model\",\n"
                + "    \"model\": \"golem_logix:item/" + id + "\"\n"
                + "  }\n"
                + "}\n";
        Files.writeString(ITEMS_DEF_DIR.resolve(id + ".json"), json, StandardCharsets.UTF_8);
    }

    // ========================================================================= Pixel Art Helpers

    private static void px(BufferedImage im, int x, int y, int rgb) {
        DarkOccult16.px(im, x, y, rgb);
    }

    private static void rect(BufferedImage im, int x0, int y0, int x1, int y1, int rgb) {
        DarkOccult16.rect(im, x0, y0, x1, y1, rgb);
    }

    private static void hline(BufferedImage im, int x0, int x1, int y, int rgb) {
        DarkOccult16.hline(im, x0, x1, y, rgb);
    }

    private static void vline(BufferedImage im, int x, int y0, int y1, int rgb) {
        DarkOccult16.vline(im, x, y0, y1, rgb);
    }

    private static boolean isOpaque(BufferedImage im, int x, int y) {
        if (x < 0 || x >= im.getWidth() || y < 0 || y >= im.getHeight()) return false;
        return ((im.getRGB(x, y) >>> 24) & 0xFF) > 0;
    }

    /** Adds a crisp 1px 4-connected dark outline around all currently opaque pixels (does not overwrite existing pixels). */
    private static void outline4(BufferedImage im, int outlineRgb) {
        boolean[][] mask = new boolean[16][16];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                mask[y][x] = isOpaque(im, x, y);
            }
        }
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (mask[y][x]) continue;
                for (int[] d : dirs) {
                    int nx = x + d[0], ny = y + d[1];
                    if (nx >= 0 && nx < 16 && ny >= 0 && ny < 16 && mask[ny][nx]) {
                        px(im, x, y, outlineRgb);
                        break;
                    }
                }
            }
        }
    }

    /** Paints an ASCII 16x16 pixel map using a char -> RGB palette. '.' or ' ' = transparent. */
    private static BufferedImage paintGrid(String[] rows, Map<Character, Integer> pal) {
        BufferedImage im = DarkOccult16.img();
        for (int y = 0; y < 16 && y < rows.length; y++) {
            String row = rows[y];
            for (int x = 0; x < 16 && x < row.length(); x++) {
                char c = row.charAt(x);
                if (c == '.' || c == ' ') continue;
                Integer col = pal.get(c);
                if (col == null) {
                    throw new IllegalArgumentException("Unmapped glyph '" + c + "' at (" + x + "," + y + ")");
                }
                px(im, x, y, col);
            }
        }
        return im;
    }

    private static int clampRamp(int[] r, int idx) {
        return r[Math.max(0, Math.min(r.length - 1, idx))];
    }

    // ========================================================================= 1. Flattened Plates (3)

    /**
     * Flat isometric diamond/rhombus stamped plate (~14x9 horizontal perspective slab:
     * top diamond spans x=1..14, y=4..10; 2px 3D stepped front bevel thickness at y=8..12).
     */
    private static BufferedImage isoDiamondPlateBase(int[] topRamp, int[] skirtRamp, int rimHi, int rimLo, int outlineRgb) {
        BufferedImage im = DarkOccult16.img();
        int tmax = topRamp.length - 1;
        // 1. Flat isometric diamond top surface (y=4..10)
        for (int y = 4; y <= 10; y++) {
            int dy = Math.abs(y - 7); // 0 at widest row y=7, 3 at tips y=4,10
            int x0 = 1 + dy * 2;
            int x1 = 14 - dy * 2;
            for (int x = x0; x <= x1; x++) {
                int diag = (15 - x) + (11 - y);
                int idx = Math.max(1, Math.min(tmax - 1, 1 + (diag * (tmax - 1)) / 20));
                if (((x + y) & 1) == 0 && idx > 1) idx--;
                px(im, x, y, clampRamp(topRamp, idx));
            }
        }
        // Crisp top-left & top-right diamond bevel highlights
        px(im, 7, 4, rimHi); px(im, 8, 4, rimHi);
        px(im, 5, 5, rimHi); px(im, 6, 5, rimHi);
        px(im, 3, 6, rimHi); px(im, 4, 6, rimHi);
        px(im, 1, 7, rimHi); px(im, 2, 7, rimHi);
        px(im, 9, 5, rimLo); px(im, 10, 5, rimLo);
        px(im, 11, 6, rimLo); px(im, 12, 6, rimLo);
        px(im, 13, 7, rimLo); px(im, 14, 7, rimLo);

        // 2. 3D stepped underside thickness skirt along front-left (lit) and front-right (deep shade) V-edges
        int leftSkirt  = clampRamp(skirtRamp, Math.min(skirtRamp.length - 1, 2));
        int leftEdge   = clampRamp(skirtRamp, Math.min(skirtRamp.length - 1, 3));
        int rightSkirt = clampRamp(skirtRamp, 1);
        int rightEdge  = clampRamp(skirtRamp, 0);
        // Upper skirt row (directly beneath front V-edges)
        px(im, 1, 8, leftEdge); px(im, 2, 8, leftSkirt);
        px(im, 3, 9, leftEdge); px(im, 4, 9, leftSkirt);
        px(im, 5, 10, leftEdge); px(im, 6, 10, leftSkirt);
        px(im, 7, 11, leftEdge);
        px(im, 14, 8, rightEdge); px(im, 13, 8, rightSkirt);
        px(im, 12, 9, rightEdge); px(im, 11, 9, rightSkirt);
        px(im, 10, 10, rightEdge); px(im, 9, 10, rightSkirt);
        px(im, 8, 11, rightEdge);
        // Lower skirt thickness row
        px(im, 2, 9, leftSkirt);
        px(im, 4, 10, leftSkirt);
        px(im, 6, 11, leftSkirt);
        px(im, 7, 12, leftSkirt);
        px(im, 13, 9, rightSkirt);
        px(im, 11, 10, rightSkirt);
        px(im, 9, 11, rightSkirt);
        px(im, 8, 12, rightEdge);

        outline4(im, outlineRgb);
        return im;
    }

    private static BufferedImage flattenedIronCore() {
        int[] ir = DarkOccult16.CAST_IRON;
        int[] bi = BLUE_IRON;
        int[] gd = GOLD_ACC;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = isoDiamondPlateBase(
                new int[]{ir[1], bi[1], bi[2], bi[3], ir[4], ir[5]},
                ir,
                ir[6], ir[4], ir[0]
        );

        // 6 golden/aged-brass forged rivets at cardinal tips & shoulder corners (matching 32x32)
        px(im, 7, 4, gd[5]); px(im, 8, 4, gd[4]);
        px(im, 2, 7, gd[5]); px(im, 13, 7, gd[4]);
        px(im, 5, 6, gd[5]); px(im, 10, 6, gd[4]);
        px(im, 5, 8, gd[4]); px(im, 10, 8, gd[3]);
        px(im, 7, 10, gd[5]); px(im, 8, 10, gd[3]);

        // Recessed iron core housing with blazing cryo-cyan central rune square
        rect(im, 6, 6, 9, 8, ir[0]);
        px(im, 7, 6, cy[6]);
        px(im, 8, 6, cy[4]);
        px(im, 6, 7, cy[4]);
        px(im, 7, 7, 0xFFFFFF);
        px(im, 8, 7, cy[5]);
        px(im, 9, 7, gd[5]); // subtle gold rune spark inside core
        px(im, 7, 8, cy[5]);
        px(im, 8, 8, cy[3]);
        return im;
    }

    private static BufferedImage flattenedCopperMatrix() {
        int[] cu = TIER_COPPER;
        int[] gd = GOLD_ACC;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] ir = DarkOccult16.CAST_IRON;
        BufferedImage im = isoDiamondPlateBase(
                new int[]{cu[1], cu[2], cu[3], cu[4], cu[5]},
                DarkOccult16.DARK_COPPER,
                gd[6], gd[4], DarkOccult16.DARK_COPPER[0]
        );

        // Bright golden-brass outer diamond rim along front V-edge too
        px(im, 3, 8, gd[5]); px(im, 4, 8, gd[4]);
        px(im, 5, 9, gd[5]); px(im, 6, 9, gd[4]);
        px(im, 7, 10, gd[5]); px(im, 8, 10, gd[4]);
        px(im, 9, 9, gd[4]); px(im, 10, 9, gd[3]);
        px(im, 11, 8, gd[4]); px(im, 12, 8, gd[3]);

        // Glowing cyan printed logic circuit traces radiating across the copper diamond
        hline(im, 4, 12, 7, cy[5]);
        px(im, 5, 6, cy[4]); px(im, 10, 6, cy[4]);
        px(im, 6, 5, cy[5]); px(im, 9, 5, cy[4]);
        px(im, 7, 5, cy[6]);
        px(im, 5, 8, cy[4]); px(im, 10, 8, cy[4]);
        px(im, 7, 9, cy[5]); px(im, 8, 9, cy[4]);

        // Tiny dark-rimmed gold gear/via pad at left wing (matching 32x32)
        px(im, 3, 7, gd[6]);
        px(im, 2, 7, ir[1]);

        // Central recessed cast-iron logic chip with bright glowing cyan core
        rect(im, 6, 6, 9, 8, ir[0]);
        px(im, 7, 7, 0xFFFFFF);
        px(im, 8, 7, cy[6]);
        px(im, 7, 6, cy[4]);
        px(im, 8, 6, cy[4]);
        return im;
    }

    private static BufferedImage flattenedCryoSubstrate() {
        int[] fr = DarkOccult16.FROST_SNOW;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] gd = GOLD_ACC;
        int[] iceTop = {0x6BB4D4, 0x8CCEE8, 0xB2E4F5, 0xD8F4FF, 0xF2FBFF};
        int[] iceSkirt = {0x1E4B66, 0x357296, 0x5299BF, 0x74BCE0};
        BufferedImage im = isoDiamondPlateBase(iceTop, iceSkirt, 0xFFFFFF, fr[3], 0x1A3D54);

        // Crisp white-cyan central snowflake/rune emboss across the ice diamond
        px(im, 7, 5, 0xFFFFFF); px(im, 8, 5, cy[6]);
        px(im, 6, 6, 0xFFFFFF); px(im, 9, 6, 0xFFFFFF);
        hline(im, 5, 10, 7, 0xFFFFFF);
        px(im, 7, 7, cy[6]); px(im, 8, 7, cy[5]);
        px(im, 6, 8, 0xFFFFFF); px(im, 9, 8, 0xFFFFFF);
        px(im, 7, 9, cy[6]); px(im, 8, 9, 0xFFFFFF);

        // 4 prominent golden-brass corner clamps at North, South, West, East tips (matching 32x32)
        px(im, 7, 3, gd[6]); px(im, 8, 3, gd[5]);
        px(im, 7, 4, gd[4]); px(im, 8, 4, gd[2]);
        px(im, 1, 7, gd[6]); px(im, 2, 7, gd[4]);
        px(im, 13, 7, gd[5]); px(im, 14, 7, gd[3]);
        px(im, 7, 10, gd[5]); px(im, 8, 10, gd[4]);
        px(im, 7, 11, gd[3]); px(im, 8, 11, gd[2]);

        // Re-apply subtle dark outline around the protruding North clamp
        px(im, 6, 3, 0x1A3D54); px(im, 9, 3, 0x1A3D54);
        px(im, 7, 2, 0x1A3D54); px(im, 8, 2, 0x1A3D54);
        return im;
    }

    // ========================================================================= 2. Golem Minds (6)

    /**
     * Angled 3/4 side-profile mechanical brain hemisphere with curved sulci folds,
     * micro-gear/patina details, and an angled diagonal jagged glowing cyan fissure.
     */
    private static BufferedImage rawMind(int[] mat, int[] patina, int[] glow, boolean brightOutline) {
        int outline = brightOutline ? 0x264A66 : mat[0];
        int[] br = DarkOccult16.AGED_BRASS;
        // Angled 3/4 side-profile mechanical brain: raised rounded frontal lobe (right-top),
        // tucked cerebellum/temporal lobe (left-bottom), curved organic sulci folds, diagonal fissure!
        String[] shape = {
                "................",
                "................",
                ".........s......",
                "......hhhcHHH...",
                "...hhhHmfchHHHm.",
                "..hHHffHchHffHmd",
                "..hHfmHHcHmHHmmd",
                "..mHHmHcmHHffHmd",
                "..mHffmcfHHmHmDd",
                "..dHHmHcmHmHDdd.",
                "...dHfmchHDd....",
                "....dddc.dd.....",
                "................",
                "................",
                "................",
                "................"
        };
        int max = mat.length - 1;
        Map<Character, Integer> pal = Map.of(
                'h', clampRamp(mat, max),
                'H', clampRamp(mat, Math.max(1, max - 1)),
                'm', clampRamp(mat, Math.max(1, max - 2)),
                'd', clampRamp(mat, Math.max(0, max - 3)),
                'D', clampRamp(mat, Math.max(0, max - 4)),
                'f', clampRamp(mat, Math.max(0, brightOutline ? 0 : 1)),
                'c', glow[5],
                's', glow[6]
        );
        BufferedImage im = paintGrid(shape, pal);

        // Angled diagonal zig-zag electric cryo-cyan fissure (x=9 at top -> x=6 at bottom)
        px(im, 9, 2, glow[6]);
        px(im, 9, 3, 0xFFFFFF);
        px(im, 9, 4, glow[5]);
        px(im, 8, 5, glow[6]);
        px(im, 8, 6, glow[5]);
        px(im, 7, 7, glow[6]);
        px(im, 7, 8, glow[5]);
        px(im, 7, 9, glow[6]);
        px(im, 6, 10, glow[5]);
        px(im, 6, 11, glow[4]);

        if (patina != null) {
            // Copper mind: bright verdigris patina/micro-gear rivets matching 32x32
            int[][] spots = {{4, 5}, {6, 4}, {3, 7}, {5, 9}, {11, 4}, {13, 6}, {10, 7}, {11, 9}, {9, 9}};
            for (int[] p : spots) {
                px(im, p[0], p[1], patina[4]);
            }
            px(im, 5, 6, patina[5]);
            px(im, 12, 5, patina[5]);
        } else if (!brightOutline) {
            // Iron mind: clockwork brass micro-gears & crisp metallic ridge highlights
            px(im, 5, 5, br[5]);
            px(im, 11, 6, br[5]);
            px(im, 11, 7, br[3]);
            px(im, 4, 4, clampRamp(mat, max));
            px(im, 11, 4, clampRamp(mat, max));
        } else {
            // Snow mind: crisp icy specular folds
            px(im, 4, 4, 0xFFFFFF);
            px(im, 5, 4, 0xFFFFFF);
            px(im, 3, 6, 0xFFFFFF);
            px(im, 10, 4, 0xFFFFFF);
            px(im, 12, 5, 0xFFFFFF);
        }

        outline4(im, outline);
        // Re-brighten top cyan spark above outline
        px(im, 9, 2, glow[6]);
        px(im, 9, 3, 0xFFFFFF);
        return im;
    }

    /**
     * Torn golem mind: two clearly separated, angled 3/4 brain hemispheres pulled apart diagonally
     * with sawtooth jagged glowing cryo-cyan edges, crackling energy arcs across a clear 3px split gap,
     * and a falling glowing cyan droplet below.
     */
    private static BufferedImage tornMind(int[] mat, int[] patina, boolean brightOutline) {
        int outline = brightOutline ? 0x264A66 : mat[0];
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] br = DarkOccult16.AGED_BRASS;
        int max = mat.length - 1;
        // Left-lower hemisphere (x=1..6, y=4..12) vs Right-upper hemisphere (x=9..14, y=2..10) -> clear diagonal split!
        String[] shape = {
                "................",
                "................",
                ".........hhHH...",
                "........cHHfHH..",
                "..hhh...cHmHHmd.",
                ".hHHfc...cHfHmd.",
                ".hHfmhc..cHHmmd.",
                ".mHHmc..cHmffDd.",
                ".mHfmhc..cHHmDd.",
                ".dHHmc....cHDd..",
                "..dHfc.....dd...",
                "...ddc..........",
                "................",
                "................",
                "................",
                "................"
        };
        Map<Character, Integer> pal = Map.of(
                'h', clampRamp(mat, max),
                'H', clampRamp(mat, Math.max(1, max - 1)),
                'm', clampRamp(mat, Math.max(1, max - 2)),
                'd', clampRamp(mat, Math.max(0, max - 3)),
                'D', clampRamp(mat, Math.max(0, max - 4)),
                'f', clampRamp(mat, Math.max(0, brightOutline ? 0 : 1)),
                'c', cy[5]
        );
        BufferedImage im = paintGrid(shape, pal);

        if (patina != null) {
            int[][] spots = {{3, 5}, {2, 7}, {4, 9}, {11, 3}, {13, 5}, {11, 6}, {12, 8}};
            for (int[] p : spots) {
                px(im, p[0], p[1], patina[4]);
            }
            px(im, 4, 6, patina[5]);
            px(im, 12, 4, patina[5]);
        } else if (!brightOutline) {
            px(im, 3, 6, br[5]);
            px(im, 11, 5, br[4]);
        } else {
            px(im, 3, 5, 0xFFFFFF);
            px(im, 2, 6, 0xFFFFFF);
            px(im, 10, 3, 0xFFFFFF);
            px(im, 11, 3, 0xFFFFFF);
        }

        // White-hot glowing torn inner teeth along the jagged diagonal split
        px(im, 5, 5, cy[6]);
        px(im, 6, 6, 0xFFFFFF);
        px(im, 5, 7, cy[6]);
        px(im, 6, 8, cy[6]);
        px(im, 8, 3, 0xFFFFFF);
        px(im, 9, 5, cy[6]);
        px(im, 8, 7, 0xFFFFFF);
        px(im, 10, 9, cy[6]);

        outline4(im, outline);

        // Clear diagonal split gap: punch open air & draw crisp crackling cyan arcs + top star + falling drop
        px(im, 8, 2, cy[6]);
        px(im, 7, 4, cy[5]);
        px(im, 7, 6, cy[4]);
        px(im, 8, 6, cy[5]);
        px(im, 7, 8, cy[5]);
        // Falling Cryo-Source droplet below the torn mind (matching 32x32)
        px(im, 7, 13, cy[5]);
        px(im, 7, 14, cy[6]);
        return im;
    }

    // ========================================================================= 3. Occult Catalysts (3)

    private static BufferedImage implodedWitherPlasma() {
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] br = DarkOccult16.AGED_BRASS;
        BufferedImage im = DarkOccult16.img();

        // Swirling violet plasma orb (radius ~5.3)
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double d = Math.hypot(dx, dy);
                if (d <= 5.6) {
                    int idx = (d > 4.4) ? 4 : (d > 3.2 ? 3 : 2);
                    if (((x + y) & 1) == 0 && d > 3.5) idx = Math.min(5, idx + 1);
                    px(im, x, y, vi[idx]);
                }
            }
        }

        // Stark obsidian Wither skull inside the core
        rect(im, 5, 5, 10, 9, 0x090512);
        rect(im, 6, 10, 9, 11, 0x090512);
        // Glowing violet-white eyes
        px(im, 6, 7, vi[6]);
        px(im, 9, 7, vi[6]);
        px(im, 6, 6, vi[4]);
        px(im, 9, 6, vi[4]);
        // Teeth ticks
        px(im, 6, 10, vi[3]);
        px(im, 8, 10, vi[3]);
        px(im, 9, 10, vi[3]);

        // 4 diagonal dark-iron containment clamps with brass rivets & cyan cryo tips
        int[][] clamps = {{3, 3, 2, 2}, {12, 3, 13, 2}, {3, 12, 2, 13}, {12, 12, 13, 13}};
        for (int[] c : clamps) {
            px(im, c[0], c[1], ir[3]);
            px(im, c[0], c[1], br[4]);
            px(im, c[2], c[3], cy[5]);
        }
        // Electric cyan plasma arc sparks
        px(im, 7, 3, cy[6]);
        px(im, 8, 3, cy[4]);
        px(im, 3, 8, cy[5]);
        px(im, 12, 7, cy[5]);

        outline4(im, vi[0]);
        // Outer corner cyan spark tips
        px(im, 1, 1, cy[4]);
        px(im, 14, 1, cy[4]);
        px(im, 1, 14, cy[4]);
        px(im, 14, 14, cy[4]);
        return im;
    }

    private static BufferedImage interdimensionalOccultMatrix() {
        int[] gd = GOLD_ACC;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] cr = DarkOccult16.CREAM_PAPER;
        BufferedImage im = DarkOccult16.img();

        // 4 diagonal golden rift rays
        px(im, 1, 1, gd[6]); px(im, 2, 2, gd[5]); px(im, 3, 3, gd[4]);
        px(im, 14, 1, gd[5]); px(im, 13, 2, gd[4]); px(im, 12, 3, gd[3]);
        px(im, 1, 14, gd[5]); px(im, 2, 13, gd[4]); px(im, 3, 12, gd[3]);
        px(im, 14, 14, gd[4]); px(im, 13, 13, gd[3]); px(im, 12, 12, gd[2]);

        // Circular golden gimbal ring
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 5.9 && d >= 3.8) {
                    int idx = (x + y < 15) ? 5 : (x + y == 15 ? 4 : 3);
                    px(im, x, y, gd[idx]);
                } else if (d < 3.8) {
                    px(im, x, y, vi[0]);
                }
            }
        }
        // Alternating violet & cyan runes at N/S/E/W of the gimbal
        px(im, 7, 2, vi[5]); px(im, 8, 2, vi[4]);
        px(im, 7, 13, vi[5]); px(im, 8, 13, vi[4]);
        px(im, 2, 7, cy[5]); px(im, 2, 8, cy[4]);
        px(im, 13, 7, cy[5]); px(im, 13, 8, cy[4]);

        // All-seeing cosmic eye in the center
        hline(im, 5, 10, 7, cr[5]);
        hline(im, 5, 10, 8, cr[4]);
        hline(im, 6, 9, 6, cr[4]);
        hline(im, 6, 9, 9, cr[3]);
        // Violet iris & void pupil
        rect(im, 6, 6, 9, 9, vi[4]);
        px(im, 6, 6, cr[5]);
        px(im, 9, 6, cr[4]);
        px(im, 6, 9, cr[3]);
        px(im, 9, 9, cr[2]);
        rect(im, 7, 7, 8, 8, vi[0]);
        px(im, 7, 7, 0xFFFFFF); // bright eye glint

        outline4(im, br[0]);
        return im;
    }

    private static BufferedImage plasmaTemper() {
        int[] gd = GOLD_ACC;
        int[] fr = DarkOccult16.FROST_SNOW;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] ir = DarkOccult16.CAST_IRON;
        BufferedImage im = DarkOccult16.img();

        // Diagonal dual-ended rod: bottom-left warm amber/gold, top-right icy cryo/frost
        for (int i = 0; i < 12; i++) {
            int x = 2 + i;
            int y = 13 - i;
            boolean frostHalf = i >= 6;
            if (frostHalf) {
                px(im, x, y, fr[3]);
                px(im, x - 1, y, fr[4]);
                px(im, x, y + 1, cy[4]);
                px(im, x + 1, y, fr[2]);
                px(im, x, y - 1, fr[2]);
            } else {
                px(im, x, y, gd[4]);
                px(im, x - 1, y, gd[5]);
                px(im, x, y + 1, gd[2]);
                px(im, x + 1, y, gd[3]);
                px(im, x, y - 1, gd[5]);
            }
        }
        // Specular streaks along both ends
        px(im, 3, 11, 0xFFFFFF);
        px(im, 4, 10, gd[6]);
        px(im, 10, 4, 0xFFFFFF);
        px(im, 11, 3, fr[4]);

        // Ornate center aged-brass ring holding swirling occult-violet plasma core
        rect(im, 5, 5, 10, 10, gd[4]);
        px(im, 5, 5, gd[6]);
        px(im, 6, 5, gd[6]);
        px(im, 5, 6, gd[5]);
        px(im, 10, 10, gd[2]);
        px(im, 9, 10, gd[2]);
        px(im, 10, 9, gd[2]);
        // Gear notches around center bezel
        px(im, 7, 4, gd[5]); px(im, 8, 4, gd[4]);
        px(im, 7, 11, gd[2]); px(im, 8, 11, gd[2]);
        px(im, 4, 7, gd[5]); px(im, 4, 8, gd[4]);
        px(im, 11, 7, gd[3]); px(im, 11, 8, gd[2]);
        // Dark void core + glowing violet plasma swirl
        rect(im, 6, 6, 9, 9, vi[0]);
        px(im, 7, 6, vi[5]);
        px(im, 6, 7, vi[4]);
        px(im, 7, 7, vi[6]);
        px(im, 8, 7, vi[4]);
        px(im, 7, 8, vi[3]);
        px(im, 9, 9, vi[4]);
        px(im, 7, 7, 0xFFFFFF);

        outline4(im, ir[0]);
        return im;
    }

    // ========================================================================= 4. Spirit Gems & Cryo-Shackles

    /** tier: 0=foliot (iron+cyan), 1=djinni (brass+sapphire), 2=afrit (iron/brass+ember+prongs), 3=marid (gold+violet+crown+prongs). */
    private static BufferedImage spiritGem(int[] bezel, int[] gem, int tier) {
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = DarkOccult16.img();

        // Octagonal bezel x=4..11, y=2..13
        for (int y = 2; y <= 13; y++) {
            int inset = (y == 2 || y == 13) ? 2 : ((y == 3 || y == 12) ? 1 : 0);
            int x0 = 4 + inset;
            int x1 = 11 - inset;
            for (int x = x0; x <= x1; x++) {
                int idx = (x + y < 14) ? Math.min(bezel.length - 1, 5) : (x + y > 17 ? 2 : 4);
                px(im, x, y, clampRamp(bezel, idx));
            }
        }
        // Brass side lugs
        rect(im, 2, 7, 3, 8, br[5]);
        px(im, 2, 8, br[3]);
        rect(im, 12, 7, 13, 8, br[4]);
        px(im, 13, 8, br[2]);

        // Tier-specific accents
        if (tier >= 1) {
            px(im, 7, 2, cy[5]);
            px(im, 8, 2, cy[4]);
        }
        if (tier == 2) {
            // Afrit brass top & bottom clasps + 4 diagonal corner sparks
            hline(im, 6, 9, 2, br[5]);
            hline(im, 6, 9, 13, br[3]);
            px(im, 2, 3, EMBER[5]); px(im, 3, 4, br[4]);
            px(im, 13, 3, EMBER[5]); px(im, 12, 4, br[4]);
            px(im, 2, 12, br[4]); px(im, 3, 11, br[3]);
            px(im, 13, 12, br[4]); px(im, 12, 11, br[3]);
        } else if (tier == 3) {
            // Marid royal crown + 4 corner prongs + bottom gem
            hline(im, 6, 9, 1, GOLD_ACC[6]);
            px(im, 7, 1, cy[6]);
            px(im, 7, 14, cy[5]); px(im, 8, 14, DarkOccult16.OCCULT_VIOLET[5]);
            px(im, 2, 3, GOLD_ACC[5]); px(im, 3, 4, GOLD_ACC[4]);
            px(im, 13, 3, GOLD_ACC[5]); px(im, 12, 4, GOLD_ACC[4]);
            px(im, 2, 12, GOLD_ACC[4]); px(im, 3, 11, GOLD_ACC[3]);
            px(im, 13, 12, GOLD_ACC[4]); px(im, 12, 11, GOLD_ACC[3]);
        }

        // Faceted inner gem x=5..10, y=4..11
        int gmax = gem.length - 1;
        for (int y = 4; y <= 11; y++) {
            int inset = (y == 4 || y == 11) ? 1 : 0;
            for (int x = 5 + inset; x <= 10 - inset; x++) {
                int idx;
                if (x <= 7 && y <= 6) idx = gmax - 1;
                else if (x >= 9 && y >= 9) idx = 1;
                else if (x >= 9 || y >= 10) idx = 2;
                else idx = Math.max(2, gmax - 2);
                px(im, x, y, clampRamp(gem, idx));
            }
        }
        // Crisp gem specular highlight & bright core facet
        px(im, 6, 5, 0xFFFFFF);
        px(im, 7, 5, clampRamp(gem, gmax));
        px(im, 6, 6, clampRamp(gem, gmax));
        px(im, 7, 8, clampRamp(gem, gmax));
        px(im, 8, 8, 0xFFFFFF);

        outline4(im, DarkOccult16.CAST_IRON[0]);
        return im;
    }

    /** tier: 0=djinni (cast iron + cyan runes), 1=afrit (dark copper + ember runes), 2=marid (gold + violet runes + finial). */
    private static BufferedImage cryoShackle(int[] ring, int[] rune, int tier) {
        int[] br = DarkOccult16.AGED_BRASS;
        int[] fr = DarkOccult16.FROST_SNOW;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = DarkOccult16.img();

        // Circular manacle ring centered at (7.5, 8.0), outer r=5.4, inner r=2.6
        for (int y = 3; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                double d = Math.hypot(x - 7.5, y - 8.0);
                if (d <= 5.4 && d >= 2.6) {
                    int idx = (x + y < 14) ? Math.min(ring.length - 1, 5) : (x + y > 18 ? 2 : 3);
                    px(im, x, y, clampRamp(ring, idx));
                }
            }
        }
        // Glowing tier rune dots embedded around the collar
        int rBright = clampRamp(rune, rune.length - 2);
        int rHot = clampRamp(rune, rune.length - 1);
        px(im, 4, 6, rHot);
        px(im, 4, 9, rBright);
        px(im, 5, 11, rBright);
        px(im, 10, 5, rHot);
        px(im, 11, 7, rBright);
        px(im, 11, 10, rBright);

        // Top twin frost vents (x=5, y=2..3 and x=10, y=2..3)
        px(im, 5, 2, fr[4]); px(im, 5, 3, fr[2]);
        px(im, 10, 2, fr[4]); px(im, 10, 3, fr[2]);
        // Side frost vents
        px(im, 1, 7, fr[4]); px(im, 1, 8, fr[2]);
        px(im, 14, 7, fr[3]); px(im, 14, 8, fr[1]);
        if (tier >= 1) {
            // Brass side vent caps
            px(im, 1, 6, br[5]); px(im, 2, 6, br[4]);
            px(im, 14, 6, br[5]); px(im, 13, 6, br[4]);
        }
        if (tier == 2) {
            // Top finial for Marid
            px(im, 7, 1, GOLD_ACC[6]);
            px(im, 8, 1, GOLD_ACC[5]);
            px(im, 7, 2, GOLD_ACC[4]);
            px(im, 8, 2, GOLD_ACC[3]);
        }

        // Bottom brass lock buckle with tier jewel
        rect(im, 6, 11, 9, 14, br[4]);
        hline(im, 6, 9, 11, br[6]);
        hline(im, 6, 9, 14, br[2]);
        px(im, 7, 12, tier == 0 ? cy[6] : rHot);
        px(im, 8, 12, tier == 0 ? cy[5] : rBright);
        px(im, 7, 13, br[5]);

        outline4(im, DarkOccult16.CAST_IRON[0]);
        return im;
    }

    // ========================================================================= 5. Grimoire (1)

    private static BufferedImage guideBook() {
        int[] le = LEATHER;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] cr = DarkOccult16.CREAM_PAPER;
        int[] wax = DarkOccult16.CRIMSON_WAX;
        BufferedImage im = DarkOccult16.img();

        // Main dark leather cover (x=3..12, y=2..13)
        rect(im, 3, 2, 12, 13, le[3]);
        // Top-left leather highlight & right/bottom shade
        hline(im, 4, 12, 2, le[5]);
        vline(im, 12, 2, 13, le[2]);
        hline(im, 3, 12, 13, le[1]);

        // Spine on left (x=2..4)
        rect(im, 2, 2, 4, 13, le[2]);
        vline(im, 2, 2, 13, le[1]);
        vline(im, 4, 2, 13, le[4]);
        // Brass spine bands
        hline(im, 2, 4, 4, br[5]);
        hline(im, 2, 4, 11, br[4]);

        // Gilded cream page edges on right & bottom
        vline(im, 13, 3, 13, cr[4]);
        px(im, 13, 5, GOLD_ACC[5]);
        px(im, 13, 8, GOLD_ACC[5]);
        px(im, 13, 11, GOLD_ACC[5]);
        hline(im, 4, 13, 14, cr[3]);
        px(im, 7, 14, GOLD_ACC[4]);

        // Aged-brass corner clasps (top-right, bottom-right)
        rect(im, 11, 2, 12, 3, br[5]);
        px(im, 11, 2, br[6]);
        rect(im, 11, 12, 12, 13, br[4]);
        px(im, 12, 13, br[2]);

        // Frosty cryo latch on right middle
        px(im, 12, 7, cy[4]);
        px(im, 13, 7, cy[6]);
        px(im, 13, 8, cy[4]);

        // Copper emblem ring + glowing cyan golem rune in center of cover
        rect(im, 6, 5, 10, 9, cu[3]);
        px(im, 6, 5, br[5]);
        px(im, 10, 5, br[4]);
        px(im, 6, 9, br[4]);
        px(im, 10, 9, br[2]);
        rect(im, 7, 6, 9, 8, DarkOccult16.CAST_IRON[0]);
        // Glowing cyan golem eye / diamond rune
        px(im, 8, 6, cy[5]);
        px(im, 7, 7, cy[4]);
        px(im, 8, 7, cy[6]);
        px(im, 9, 7, cy[4]);
        px(im, 8, 8, cy[5]);

        // Subtle cyan rune dots above & below emblem
        px(im, 6, 3, cy[4]); px(im, 9, 3, cy[4]);
        px(im, 6, 11, cy[3]); px(im, 9, 11, cy[3]);

        // Crimson silk bookmark ribbon at bottom
        px(im, 8, 14, wax[4]);
        px(im, 8, 15, wax[3]);

        outline4(im, le[0]);
        return im;
    }

    // ========================================================================= 6. Punch Cards (3)

    private static BufferedImage notchedCopperCardBase() {
        int[] cu = TIER_COPPER;
        int[] gd = GOLD_ACC;
        BufferedImage im = DarkOccult16.img();

        // Notched warm bright copper card x=1..14, y=3..12 (top-left chamfer cut)
        for (int y = 3; y <= 12; y++) {
            for (int x = 1; x <= 14; x++) {
                if ((x == 1 && y <= 4) || (x == 2 && y == 3)) continue;
                int idx = (x + y < 14) ? 4 : (x + y > 21 ? 2 : 3);
                px(im, x, y, cu[idx]);
            }
        }
        // Crisp bright golden border trim (matching 32x32)
        hline(im, 3, 14, 3, gd[6]);
        px(im, 2, 4, gd[6]);
        vline(im, 1, 5, 12, gd[5]);
        hline(im, 1, 14, 12, gd[2]);
        vline(im, 14, 3, 12, gd[3]);
        return im;
    }

    private static BufferedImage copperPunchCard() {
        int[] cu = TIER_COPPER;
        int[] gd = GOLD_ACC;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] pat = DarkOccult16.WEATHERED_COPPER;
        BufferedImage im = notchedCopperCardBase();

        // Lavender-violet arcane header strip (matching 32x32 copper_punch_card.png)
        hline(im, 4, 8, 4, vi[5]);
        px(im, 5, 4, vi[6]);
        px(im, 7, 4, vi[6]);
        // Top-right golden triangle notch
        px(im, 12, 4, gd[5]); px(im, 11, 4, cu[0]);

        // Shimmering bright icy-cyan & verdigris punch matrix across card face (matching 32x32!)
        for (int y = 5; y <= 11; y++) {
            for (int x = 2; x <= 13; x++) {
                if (((x + y) & 1) == 0) {
                    px(im, x, y, pat[4]);
                }
            }
        }
        // Bright glowing icy-cyan punched data columns/clusters
        int[][] bright = {
                {2, 6}, {3, 6}, {5, 6}, {7, 6}, {8, 6}, {10, 6}, {12, 6}, {13, 6},
                {3, 7}, {4, 7}, {7, 7}, {8, 7}, {11, 7}, {12, 7},
                {2, 8}, {4, 8}, {7, 8}, {9, 8}, {11, 8}, {13, 8},
                {3, 9}, {5, 9}, {6, 9}, {8, 9}, {10, 9}, {12, 9},
                {2, 10}, {4, 10}, {7, 10}, {8, 10}, {10, 10}, {11, 10}, {13, 10},
                {3, 11}, {6, 11}, {7, 11}, {9, 11}, {12, 11}
        };
        for (int i = 0; i < bright.length; i++) {
            int bx = bright[i][0], by = bright[i][1];
            px(im, bx, by, (i % 3 == 0) ? 0xFFFFFF : (i % 2 == 0 ? cy[6] : cy[5]));
        }
        // Subtle dark copper anchor holes
        px(im, 5, 8, cu[0]);
        px(im, 9, 7, cu[0]);
        px(im, 6, 10, cu[0]);

        outline4(im, DarkOccult16.DARK_COPPER[0]);
        return im;
    }

    private static BufferedImage diamondPunchCard() {
        int[] cu = TIER_COPPER;
        int[] gd = GOLD_ACC;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = DarkOccult16.img();

        // Upright square warm bright copper punch card (x=4..14, y=2..13) with golden spine & diamond-cyan crystal sheen!
        for (int y = 2; y <= 13; y++) {
            for (int x = 4; x <= 14; x++) {
                int idx = (x + y < 14) ? 4 : (x + y > 21 ? 2 : 3);
                px(im, x, y, cu[idx]);
            }
        }
        hline(im, 4, 14, 2, gd[6]);
        hline(im, 4, 14, 13, gd[2]);
        vline(im, 14, 2, 13, gd[3]);
        vline(im, 4, 2, 13, cu[0]);

        // Left bright golden spine (x=1..3) studded with sparkling diamond-cyan crystal pips
        rect(im, 1, 2, 3, 13, gd[4]);
        vline(im, 1, 2, 13, gd[6]);
        vline(im, 3, 2, 13, gd[2]);
        for (int y : new int[]{3, 6, 9, 12}) {
            px(im, 2, y, 0xFFFFFF);
            px(im, 1, y, cy[5]);
            px(im, 3, y, cy[4]);
            if (y + 1 <= 12) px(im, 2, y + 1, cy[5]);
        }

        // Bold shimmering bright diamond-cyan crystalline diagonal sheen bands (top & bottom-right, matching 32x32!)
        px(im, 5, 4, cy[4]); px(im, 6, 4, cy[6]); px(im, 7, 4, 0xFFFFFF);
        px(im, 7, 3, cy[5]); px(im, 8, 3, cy[6]); px(im, 9, 3, 0xFFFFFF); px(im, 10, 3, cy[6]); px(im, 11, 3, cy[4]);
        px(im, 8, 4, cy[4]); px(im, 10, 4, cy[4]);

        px(im, 7, 12, cy[4]); px(im, 8, 12, cy[6]); px(im, 9, 12, 0xFFFFFF); px(im, 10, 12, cy[5]);
        px(im, 10, 11, cy[6]); px(im, 11, 11, 0xFFFFFF); px(im, 12, 11, cy[5]);
        px(im, 12, 10, cy[6]); px(im, 13, 10, cy[5]); px(im, 13, 9, cy[4]);

        // Bright gold corner clasps
        px(im, 13, 3, gd[6]); px(im, 13, 4, gd[4]);
        px(im, 13, 12, gd[6]); px(im, 12, 12, gd[4]);

        // Crisp alternating dark punched slots & bright golden data slots
        int[][] holes = {
                {6, 6}, {8, 6}, {10, 6}, {12, 6},
                {6, 8}, {8, 8}, {10, 8}, {12, 8},
                {6, 10}, {8, 10}, {10, 10}
        };
        for (int i = 0; i < holes.length; i++) {
            int hx = holes[i][0], hy = holes[i][1];
            px(im, hx, hy - 1, cu[0]);
            px(im, hx, hy, (i % 3 == 0) ? cu[0] : gd[6]);
        }

        outline4(im, DarkOccult16.DARK_COPPER[0]);
        return im;
    }

    private static BufferedImage identityPunchCard() {
        int[] cu = TIER_COPPER;
        int[] wax = DarkOccult16.CRIMSON_WAX;
        BufferedImage im = notchedCopperCardBase();

        // Crisp white-cyan notch glint on top-right (matching 32x32)
        px(im, 13, 3, 0xFFFFFF);

        // Dark charcoal punch holes on the left half
        int[][] holes = {
                {3, 5}, {5, 5}, {7, 5},
                {2, 7}, {4, 7}, {6, 7},
                {3, 9}, {5, 9}, {7, 9},
                {4, 11}, {6, 11}
        };
        for (int[] h : holes) {
            px(im, h[0], h[1], DarkOccult16.CAST_IRON[0]);
        }

        // Prominent scalloped bright crimson wax seal on the right half (x=9..13, y=5..10)
        rect(im, 9, 6, 13, 9, wax[4]);
        hline(im, 10, 12, 5, wax[5]);
        hline(im, 10, 12, 10, wax[2]);
        px(im, 9, 6, wax[5]);
        px(im, 13, 9, wax[2]);
        // Inner deep crimson ring + glowing bright white-gold emblem core
        rect(im, 10, 7, 12, 8, wax[1]);
        px(im, 10, 7, GOLD_ACC[6]);
        px(im, 11, 7, 0xFFFFFF);
        px(im, 11, 8, GOLD_ACC[6]);
        px(im, 12, 8, wax[3]);

        outline4(im, DarkOccult16.DARK_COPPER[0]);
        return im;
    }

    // ========================================================================= 7. Tools & Devices (5)

    private static BufferedImage pipePlug() {
        int[] cu = TIER_COPPER;
        int[] gd = GOLD_ACC;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] pat = DarkOccult16.WEATHERED_COPPER;
        BufferedImage im = DarkOccult16.img();

        // 3D isometric stepped weathered-copper pipe plug cap with protruding golden-brass '+' cross & glowing cyan frost pin!
        // Top angled copper face (y=1..5)
        hline(im, 7, 10, 1, cu[4]);
        hline(im, 4, 12, 2, cu[4]);
        hline(im, 2, 12, 3, cu[5]);
        hline(im, 2, 12, 4, cu[3]);
        // Left shaded copper side wall (x=1..5, y=3..13)
        for (int y = 3; y <= 13; y++) {
            int x0 = (y <= 12) ? 1 : 2;
            int x1 = (y <= 13) ? 5 : 4;
            for (int x = x0; x <= x1; x++) {
                px(im, x, y, (x <= 2) ? cu[1] : cu[2]);
            }
        }
        px(im, 3, 14, cu[1]); px(im, 4, 14, cu[2]);
        // Front-right copper cap body (x=6..13, y=4..13)
        for (int y = 4; y <= 13; y++) {
            int x1 = (y == 4 || y == 13) ? 12 : 13;
            for (int x = 6; x <= x1; x++) {
                px(im, x, y, (y <= 6) ? cu[4] : cu[3]);
            }
        }
        // Verdigris patina patches on top & left side (matching 32x32 pipe_plug.png)
        px(im, 6, 2, pat[4]); px(im, 6, 3, pat[3]);
        px(im, 10, 2, pat[4]); px(im, 11, 3, pat[3]);
        px(im, 12, 4, pat[4]); px(im, 12, 5, pat[3]);
        vline(im, 2, 5, 11, pat[3]);
        px(im, 4, 6, pat[4]); px(im, 5, 6, pat[4]);
        px(im, 4, 10, pat[4]); px(im, 4, 11, pat[3]);

        // Bold 3D protruding bright golden-brass '+' cross-bracket on front face
        // Crisp 1px dark copper drop shadow under & right of the '+' bracket for punchy 3D depth
        hline(im, 5, 13, 11, DarkOccult16.DARK_COPPER[0]);
        vline(im, 11, 5, 13, DarkOccult16.DARK_COPPER[0]);
        // Vertical bar (x=8..10, y=4..13)
        rect(im, 8, 4, 10, 13, gd[5]);
        hline(im, 8, 10, 4, gd[6]); // bright top bevel
        vline(im, 8, 5, 13, gd[4]);
        vline(im, 10, 5, 13, br[4]);
        hline(im, 8, 10, 13, br[2]);
        // Horizontal bar (x=5..13, y=7..10)
        rect(im, 5, 7, 13, 10, gd[5]);
        hline(im, 5, 13, 7, gd[6]); // bright top edge
        hline(im, 5, 13, 10, br[2]); // lower shadow bevel
        vline(im, 5, 7, 10, br[4]);
        vline(im, 13, 7, 10, br[3]);

        // Brilliant glowing cyan frost pin in center of the '+' bracket (x=8..10, y=7..9)
        rect(im, 8, 7, 10, 9, cy[5]);
        px(im, 9, 8, 0xFFFFFF);
        px(im, 9, 7, cy[6]);
        px(im, 8, 8, cy[6]);
        px(im, 10, 9, cy[4]);

        outline4(im, DarkOccult16.DARK_COPPER[0]);
        return im;
    }

    private static BufferedImage brassSettingCaliper() {
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] wd = DarkOccult16.DARK_WALNUT;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = DarkOccult16.img();

        // Diagonal Vernier caliper beam from bottom-left (2,13) to top-right (13,2)
        for (int i = 0; i <= 11; i++) {
            int x = 2 + i;
            int y = 13 - i;
            if (i <= 2) {
                // Dark walnut grip handle tail
                px(im, x, y, wd[4]);
                px(im, x + 1, y, wd[2]);
                px(im, x, y - 1, wd[5]);
            } else {
                // Aged-brass graduated beam
                px(im, x, y, br[5]);
                px(im, x + 1, y, br[3]);
                px(im, x, y - 1, br[6]);
            }
        }
        // Brass end cap at bottom-left
        px(im, 2, 13, br[5]);

        // Fixed upper measuring jaw (extends top-left from (11,3) toward (6,2)-(5,4))
        px(im, 10, 2, cu[5]); px(im, 9, 2, cu[5]); px(im, 8, 2, cu[4]);
        px(im, 7, 2, br[5]); px(im, 7, 3, cy[6]); // cyan upper probe tip!
        px(im, 11, 3, br[6]); px(im, 10, 3, cu[4]);

        // Sliding iron carriage around middle-upper beam (7,8)-(9,6)
        rect(im, 7, 6, 9, 8, ir[3]);
        px(im, 7, 6, ir[5]);
        px(im, 9, 8, ir[1]);
        // Cyan Vernier scale readout pixel on the carriage!
        px(im, 8, 7, cy[6]);
        px(im, 9, 6, cy[4]);

        // Sliding lower measuring jaw (extends top-left from carriage (7,7) to (4,5))
        px(im, 6, 6, cu[5]); px(im, 5, 5, cu[5]); px(im, 4, 5, cu[4]);
        px(im, 4, 4, br[5]); px(im, 5, 4, cy[6]); // cyan lower probe tip!

        // Small brass micrometer thumbwheel under carriage
        px(im, 10, 8, br[5]);
        px(im, 10, 9, br[3]);

        outline4(im, br[0]);
        return im;
    }

    private static BufferedImage forgeHammer() {
        int[] wd = DarkOccult16.DARK_WALNUT;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] fr = DarkOccult16.FROST_SNOW;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = DarkOccult16.img();

        // Diagonal wooden handle from pommel (2,13) to head (9,6)
        for (int i = 0; i <= 7; i++) {
            int x = 2 + i;
            int y = 13 - i;
            int c = (i % 2 == 0) ? wd[4] : wd[3];
            px(im, x, y, c);
            px(im, x + 1, y, wd[2]);
            px(im, x, y - 1, wd[5]);
        }
        // Brass pommel at bottom-left
        px(im, 2, 13, br[5]);
        px(im, 2, 14, br[3]);
        px(im, 3, 14, br[2]);
        // Copper collar under the head
        px(im, 7, 7, cu[5]);
        px(im, 8, 8, cu[3]);

        // Heavy forged hammer head angled perpendicular to handle: (6,2) -> (13,9)
        for (int s = -3; s <= 3; s++) {
            for (int t = -2; t <= 1; t++) {
                int x = 10 + s + t;
                int y = 5 + s - t;
                if (x < 1 || x > 14 || y < 1 || y > 14) continue;
                if (Math.abs(s) == 3) {
                    // Frost-rimmed striking faces
                    px(im, x, y, t >= 0 ? fr[4] : fr[2]);
                } else if (Math.abs(s) == 2) {
                    // Aged-brass / copper reinforcing bands
                    px(im, x, y, t >= 0 ? br[5] : cu[3]);
                } else {
                    // Dark cast-iron head core
                    px(im, x, y, t >= 0 ? ir[5] : (t == -1 ? ir[3] : ir[2]));
                }
            }
        }
        // Glowing cyan rune charge slit right on the hammer cheek!
        px(im, 9, 5, cy[6]);
        px(im, 10, 6, cy[5]);
        px(im, 10, 5, cy[4]);

        // Tiny frost glint on top striking face
        px(im, 7, 2, 0xFFFFFF);

        outline4(im, ir[0]);
        return im;
    }

    private static BufferedImage portableChronometer() {
        int[] gd = GOLD_ACC;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cu = TIER_COPPER;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] pat = DarkOccult16.WEATHERED_COPPER;
        int[] ir = DarkOccult16.CAST_IRON;
        BufferedImage im = DarkOccult16.img();

        // Top ribbed brass winding crown / antenna stem (x=6..9, y=1..2)
        rect(im, 6, 1, 9, 2, gd[4]);
        px(im, 6, 1, gd[6]); px(im, 8, 1, gd[6]);
        px(im, 7, 1, br[3]); px(im, 9, 2, br[2]);

        // Rectangular beveled brass-and-copper pocket chronometer casing (x=2..13, y=3..14)
        for (int y = 3; y <= 14; y++) {
            int inset = (y == 3 || y == 14) ? 1 : 0;
            for (int x = 2 + inset; x <= 13 - inset; x++) {
                boolean rim = (y == 3 || y == 14 || x == 2 + inset || x == 13 - inset);
                if (rim) {
                    int idx = (x + y < 15) ? 6 : (x + y > 21 ? 2 : 4);
                    px(im, x, y, gd[idx]);
                } else {
                    px(im, x, y, (y >= 10) ? cu[3] : br[4]);
                }
            }
        }
        // Subtle verdigris corner rivets (matching 32x32)
        px(im, 3, 4, pat[4]); px(im, 12, 4, pat[4]);
        px(im, 3, 13, pat[4]); px(im, 12, 13, pat[4]);
        // Small left & right brass side buttons/lugs
        px(im, 1, 5, gd[5]); px(im, 1, 6, br[3]);
        px(im, 14, 5, gd[5]); px(im, 14, 6, br[3]);

        // Large dark recessed emerald-teal chronometer CRT display screen (x=4..11, y=4..9)
        rect(im, 4, 4, 11, 9, 0x071C19);
        hline(im, 4, 11, 4, 0x0B2B26);
        // Bright glowing emerald-cyan chronometer/golem display glyph inside screen!
        int emBright = 0x52F5B4;
        int emHot    = 0xAEFFE0;
        // Central glyph head & cross-arms (matching 32x32 glowing green-cyan display!)
        px(im, 7, 5, emHot); px(im, 8, 5, emBright);
        px(im, 5, 6, emBright); px(im, 6, 6, cy[5]); px(im, 7, 6, 0xFFFFFF); px(im, 8, 6, emHot); px(im, 9, 6, cy[5]); px(im, 10, 6, emBright);
        px(im, 7, 7, emBright); px(im, 8, 7, cy[5]);
        px(im, 6, 8, cy[4]); px(im, 7, 8, emBright); px(im, 8, 8, emBright);

        // Lower control strip: glowing violet-white status pill (left) + twin dark brass speaker vents (right)
        rect(im, 4, 11, 6, 12, ir[0]);
        px(im, 4, 11, vi[5]); px(im, 5, 11, 0xFFFFFF); px(im, 6, 11, vi[4]);
        hline(im, 8, 11, 11, cu[1]);
        hline(im, 8, 11, 12, cu[2]);

        outline4(im, ir[0]);
        return im;
    }

    private static BufferedImage aetherialAspirator() {
        int[] gd = GOLD_ACC;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] pat = DarkOccult16.WEATHERED_COPPER;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] wax = DarkOccult16.CRIMSON_WAX;
        int[] ir = DarkOccult16.CAST_IRON;
        BufferedImage im = DarkOccult16.img();

        // Top bright golden-brass winding knob (x=6..9, y=1..2)
        rect(im, 6, 1, 9, 2, gd[5]);
        px(im, 6, 1, gd[6]); px(im, 7, 1, gd[6]);
        px(im, 9, 2, br[3]);

        // Upper & lower ribbed verdigris-teal dome caps with bright gold straps
        hline(im, 4, 11, 3, pat[4]);
        px(im, 5, 3, pat[5]); px(im, 7, 3, gd[6]); px(im, 8, 3, gd[5]); px(im, 10, 3, pat[5]);
        hline(im, 3, 12, 4, gd[5]); px(im, 3, 4, gd[6]); px(im, 12, 4, br[3]);
        hline(im, 3, 12, 12, gd[4]); px(im, 3, 12, gd[5]); px(im, 12, 12, br[2]);
        hline(im, 4, 11, 13, pat[4]);
        px(im, 6, 13, gd[5]); px(im, 9, 13, gd[4]);
        // Little brass base feet
        px(im, 5, 14, gd[5]); px(im, 10, 14, gd[3]);

        // Left brass gear-winder lug & right curved bright gold D-handle
        rect(im, 1, 7, 2, 10, gd[5]);
        px(im, 1, 7, gd[6]); px(im, 1, 8, gd[6]); px(im, 2, 10, br[2]);
        vline(im, 13, 5, 11, gd[4]);
        vline(im, 14, 6, 10, gd[5]); px(im, 14, 6, gd[6]);
        px(im, 13, 7, ir[0]); px(im, 13, 8, ir[0]); px(im, 13, 9, ir[0]);

        // Brass side frame pillars
        vline(im, 3, 4, 12, gd[5]);
        vline(im, 12, 4, 12, br[4]);

        // Crisp dark-indigo glass vacuum chamber (x=4..11, y=5..11) with twin specular glass edges
        rect(im, 4, 5, 11, 11, 0x162642);
        vline(im, 4, 5, 11, 0xCBE8FA); // crisp left glass reflection
        vline(im, 11, 5, 11, 0x8CB8D8); // right glass reflection

        // Upper chamber: glowing icy-cyan vacuum spirit/vortex core (matching 32x32!)
        hline(im, 6, 9, 6, cy[5]);
        px(im, 7, 5, cy[6]); px(im, 8, 5, cy[5]);
        px(im, 6, 6, 0xFFFFFF); px(im, 9, 6, 0xFFFFFF);
        px(im, 7, 7, cy[6]); px(im, 8, 7, cy[5]);
        px(im, 5, 7, cy[4]); px(im, 10, 7, cy[4]);
        px(im, 7, 8, cy[4]); px(im, 8, 8, cy[5]);

        // Lower chamber: golden-rimmed glowing violet portal mirror flanked by crimson magnet tips!
        rect(im, 7, 9, 8, 11, vi[5]);
        px(im, 7, 9, cy[6]);
        px(im, 8, 10, vi[6]);
        px(im, 7, 10, 0xFFFFFF);
        px(im, 6, 9, gd[5]); px(im, 9, 9, gd[5]);
        px(im, 6, 11, gd[4]); px(im, 9, 11, gd[4]);
        px(im, 5, 10, wax[5]); px(im, 10, 10, wax[5]);
        px(im, 5, 11, gd[5]); px(im, 10, 11, gd[4]);

        outline4(im, ir[0]);
        return im;
    }

    // ========================================================================= 8. Telegraph Cards (3)

    private static BufferedImage circuitCardBase(int[] body, int[] frame) {
        BufferedImage im = DarkOccult16.img();
        // Card body x=2..13, y=2..12
        rect(im, 2, 2, 13, 12, clampRamp(body, 3));
        // Subtle top-left shading gradient
        rect(im, 3, 3, 9, 7, clampRamp(body, 4));
        // Ornate brass frame
        DarkOccult16.frame(im, 2, 2, 13, 12, clampRamp(frame, frame.length - 1), clampRamp(frame, 2));
        // Corner studs
        px(im, 3, 3, clampRamp(frame, frame.length - 1));
        px(im, 12, 3, clampRamp(frame, 4));
        px(im, 3, 11, clampRamp(frame, 4));
        px(im, 12, 11, clampRamp(frame, 2));
        // Gold connector pins at bottom (y=13..14)
        for (int x : new int[]{4, 6, 8, 10, 11}) {
            px(im, x, 13, GOLD_ACC[5]);
            px(im, x, 14, GOLD_ACC[3]);
        }
        return im;
    }

    private static BufferedImage aetherialLinkage() {
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] ir = DarkOccult16.CAST_IRON;
        BufferedImage im = circuitCardBase(cu, br);

        // Twin dark-iron coil housings
        rect(im, 4, 6, 6, 10, ir[1]);
        rect(im, 9, 6, 11, 10, ir[1]);
        // Glowing cyan coil cores
        vline(im, 5, 6, 10, cy[5]);
        px(im, 5, 8, cy[6]);
        vline(im, 10, 6, 10, cy[5]);
        px(im, 10, 8, cy[6]);
        // Arcing cyan/violet energy bridge between the twin coils
        px(im, 6, 5, cy[5]);
        px(im, 7, 4, cy[6]);
        px(im, 8, 4, vi[5]);
        px(im, 9, 5, cy[5]);
        // Corner indicator runes
        px(im, 4, 4, cy[4]);
        px(im, 11, 4, vi[4]);

        outline4(im, cu[0]);
        return im;
    }

    private static BufferedImage aetherResonanceCore() {
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] ir = DarkOccult16.CAST_IRON;
        BufferedImage im = circuitCardBase(cu, br);

        // Dark-iron circular cog ring around core
        for (int y = 4; y <= 10; y++) {
            for (int x = 4; x <= 11; x++) {
                double d = Math.hypot(x - 7.5, y - 7.0);
                if (d <= 3.6 && d >= 2.2) {
                    px(im, x, y, ir[2]);
                }
            }
        }
        // Cog teeth
        px(im, 7, 3, ir[1]); px(im, 8, 3, ir[1]);
        px(im, 7, 11, ir[1]); px(im, 8, 11, ir[1]);
        // Glowing cyan resonant core crystal
        rect(im, 6, 5, 9, 9, cy[4]);
        px(im, 5, 6, cy[4]); px(im, 5, 7, cy[5]); px(im, 5, 8, cy[3]);
        px(im, 10, 6, cy[4]); px(im, 10, 7, cy[4]); px(im, 10, 8, cy[3]);
        // Bright white-cyan vertical core axis
        vline(im, 7, 5, 9, cy[6]);
        px(im, 8, 6, cy[5]);
        px(im, 8, 7, 0xFFFFFF);
        px(im, 6, 7, cy[2]);
        px(im, 9, 7, cy[2]);

        outline4(im, cu[0]);
        return im;
    }

    private static BufferedImage voidGlassPrism() {
        int[] ir = DarkOccult16.CAST_IRON;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        BufferedImage im = circuitCardBase(ir, br);

        // Ornate gold bezel ring inside the dark card
        for (int y = 3; y <= 11; y++) {
            for (int x = 3; x <= 12; x++) {
                double d = Math.hypot(x - 7.5, y - 7.0);
                if (d <= 4.3 && d >= 3.0) {
                    px(im, x, y, (x + y < 14) ? GOLD_ACC[6] : GOLD_ACC[4]);
                } else if (d < 3.0) {
                    int idx = (x <= 7 && y <= 6) ? 5 : (x >= 9 && y >= 8 ? 2 : 3);
                    px(im, x, y, vi[idx]);
                }
            }
        }
        // Faceted void-violet prism core & lavender-white crystal glints
        px(im, 6, 5, vi[6]);
        px(im, 7, 6, 0xFFFFFF);
        px(im, 8, 7, vi[5]);
        px(im, 7, 8, vi[4]);
        px(im, 9, 8, vi[6]);

        outline4(im, ir[0]);
        return im;
    }

    // ========================================================================= 9. Item & Fluid Cassettes (10)

    /** Bold, unmistakably color-segregated 5-tier ramps for 16x16 item & fluid storage disks. */
    private static final int[] TIER_COPPER    = {0x3A170C, 0x6E381D, 0x944C2A, 0xB8643B, 0xD47D4E, 0xEB9D6C, 0xFFC599};
    private static final int[] DISK_SILVER    = {0x323842, 0x5B6470, 0x7C8694, 0xA4B0BE, 0xC8D2DC, 0xDFE8F2, 0xEEF4FA};
    private static final int[] DISK_GOLD      = {0x4E3204, 0x865C0A, 0xB88414, 0xDBA420, 0xF5C832, 0xFFDC58, 0xFFE97D};
    private static final int[] DISK_CYAN      = {0x063440, 0x0C6070, 0x128C9E, 0x1BB8CC, 0x2EE6F5, 0x74F5FF, 0xA8FFFF};
    private static final int[] DISK_VIOLET    = {0x1A0929, 0x2A123D, 0x541B82, 0x862EC4, 0xB84DFF, 0xD880FF, 0xF0A8FF};

    private static final int[] FLUID_1K_AQUA  = {0x085E54, 0x12A696, 0x2CE6CE, 0x7EFFED, 0xD8FFF9};
    private static final int[] FLUID_4K_SKY   = {0x1E6CA8, 0x44A8F0, 0x82D6FF, 0xC2ECFF, 0xEEF9FF};
    private static final int[] FLUID_16K_BLUE = {0x0E309E, 0x1E5AE8, 0x3D86FF, 0x84BAFF, 0xD4E8FF};
    private static final int[] FLUID_64K_CYAN = {0x086B78, 0x12A8BA, 0x2EE6F5, 0x84F8FF, 0xD8FFFF};
    private static final int[] FLUID_256K_VIO = {0x4C129E, 0x8628E8, 0xB84DFF, 0xE094FF, 0xF7D8FF};
    private static final int[] OBSIDIAN_CASE  = {0x12071C, 0x2A123D, 0x3F1C5C, 0x5A2B80, 0x7A42A8};

    private static int[] diskTierRamp(int tier) {
        return switch (tier) {
            case 0 -> TIER_COPPER; // 1k: weathered terracotta-copper
            case 1 -> DISK_SILVER; // 4k: bright polished silver-iron
            case 2 -> DISK_GOLD;   // 16k: gleaming rich royal gold
            case 3 -> DISK_CYAN;   // 64k: luminous diamond cryo-cyan
            default -> DISK_VIOLET;// 256k: glowing royal violet-magenta
        };
    }

    private static int[] fluidLiquidRamp(int tier) {
        return switch (tier) {
            case 0 -> FLUID_1K_AQUA;
            case 1 -> FLUID_4K_SKY;
            case 2 -> FLUID_16K_BLUE;
            case 3 -> FLUID_64K_CYAN;
            default -> FLUID_256K_VIO;
        };
    }

    private static BufferedImage copperDisk(int tier) {
        int[] cu = TIER_COPPER;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] tr = diskTierRamp(tier);
        boolean isObsidian = (tier == 4);
        boolean isCopper   = (tier == 0);
        // Lower casing base: copper on 1k, subtle tier-tinted casing on 4k/16k/64k, deep obsidian-amethyst on 256k!
        int[] lowerCase = switch (tier) {
            case 0 -> cu;
            case 1 -> DISK_SILVER;
            case 2 -> DISK_GOLD;
            case 3 -> DISK_CYAN;
            default -> OBSIDIAN_CASE;
        };
        int outline = isObsidian ? OBSIDIAN_CASE[0] : (isCopper ? cu[0] : tr[0]);
        BufferedImage im = DarkOccult16.img();

        // 1. BOLD Tier-colored top ridge bar (y=2)
        hline(im, 2, 13, 2, tr[6]);

        // 2. Full upper hood & faceplate (x=1..14, y=3..7) painted unmistakably in the tier's signature material!
        rect(im, 1, 3, 14, 7, tr[4]);
        hline(im, 2, 13, 3, tr[5]);
        vline(im, 1, 3, 7, tr[5]);
        vline(im, 14, 3, 7, tr[2]);
        hline(im, 1, 14, 7, tr[2]);

        // 3. Lower cassette chassis (x=1..14, y=8..12) cohesive with tier (copper on 1k, silver/gold/cyan on 4k/16k/64k, deep obsidian on 256k!)
        rect(im, 1, 8, 14, 12, isObsidian ? OBSIDIAN_CASE[1] : lowerCase[2]);
        vline(im, 1, 8, 12, isObsidian ? OBSIDIAN_CASE[2] : lowerCase[3]);
        vline(im, 14, 8, 12, isObsidian ? OBSIDIAN_CASE[0] : lowerCase[1]);
        hline(im, 1, 14, 12, isObsidian ? OBSIDIAN_CASE[1] : lowerCase[1]);

        // 4. Prominent tier-colored corner trims / gems on all 4 corners
        px(im, 1, 3, tr[6]); px(im, 2, 3, tr[6]);
        px(im, 14, 3, tr[5]); px(im, 13, 3, tr[5]);
        px(im, 1, 12, tr[6]); px(im, 2, 12, tr[4]);
        px(im, 14, 12, tr[5]); px(im, 13, 12, tr[3]);
        if (isCopper) {
            // Subtle verdigris patina flecks only on 1k classic weathered copper
            px(im, 1, 6, DarkOccult16.WEATHERED_COPPER[4]);
            px(im, 14, 6, DarkOccult16.WEATHERED_COPPER[3]);
        }

        // 5. High-contrast Tier Label Banner (x=3..9, y=4..6) + Radiant 3x3 Tier Badge Jewel (x=10..12, y=4..6)
        if (isCopper) {
            // 1k: dark slate-brown banner on terracotta-copper hood (#6E381D / #3D2014)
            hline(im, 3, 9, 4, 0x542B18);
            hline(im, 3, 9, 5, 0x3D1E10);
            hline(im, 3, 9, 6, 0x4E2816);
        } else if (isObsidian) {
            // 256k: glowing royal violet-magenta banner framed inside obsidian-amethyst top
            hline(im, 2, 13, 3, OBSIDIAN_CASE[2]);
            px(im, 1, 3, tr[6]); px(im, 14, 3, tr[5]); // bright violet corner gems
            hline(im, 3, 9, 4, tr[6]);
            hline(im, 3, 9, 5, tr[4]);
            hline(im, 3, 9, 6, tr[5]);
        } else {
            // 4k Silver-white, 16k Vivid Gold, 64k Electric Cyan luminous banner
            hline(im, 3, 9, 4, tr[6]);
            hline(im, 3, 9, 5, tr[5]);
            hline(im, 3, 9, 6, tr[3]);
        }
        // Dark crisp frame around badge jewel (x=10..12, y=4..6)
        rect(im, 10, 4, 12, 6, tr[1]);
        px(im, 10, 4, tr[5]); px(im, 11, 4, tr[6]);
        px(im, 10, 5, tr[6]); px(im, 11, 5, 0xFFFFFF); px(im, 12, 5, tr[5]);
        px(im, 11, 6, tr[6]);

        // 6. Dark recessed tape window (x=2..13, y=8..11)
        rect(im, 2, 8, 13, 11, isObsidian ? 0x0C0514 : ir[0]);
        hline(im, 2, 13, 11, isObsidian ? OBSIDIAN_CASE[1] : ir[1]);

        // Progressive tape spool fill shifting left/right by tier
        if (tier >= 2) {
            rect(im, 3, 8, 6, 11, isObsidian ? OBSIDIAN_CASE[2] : tr[1]);
            px(im, 3, 8, tr[2]); px(im, 6, 9, tr[2]);
        }
        if (tier <= 2) {
            rect(im, 9, 8, 12, 11, tr[1]);
            px(im, 9, 9, tr[2]); px(im, 12, 8, tr[2]);
        }

        // 7. Twin TIER-COLORED Reel Hubs (so even the lower half pops with the tier color!)
        rect(im, 4, 9, 5, 10, tr[5]);
        px(im, 4, 9, tr[6]); px(im, 5, 10, ir[0]);
        rect(im, 10, 9, 11, 10, tr[5]);
        px(im, 10, 9, tr[6]); px(im, 10, 10, ir[0]);

        // Horizontal magnetic tape strand
        hline(im, 6, 9, 10, tr[3]);
        // Crisp diagonal white glass reflection on left of tape window
        px(im, 4, 8, 0xFFFFFF);
        px(im, 3, 9, 0xFFFFFF);
        px(im, 2, 10, 0xFFFFFF);

        // 8. Tier-colored connector teeth at bottom (y=13) + bright tier indicator pips along bottom lip
        for (int x : new int[]{5, 7, 9, 11}) {
            px(im, x, 13, tr[5]);
        }
        for (int i = 0; i <= tier; i++) {
            px(im, 3 + i * 2, 12, tr[6]);
        }

        outline4(im, outline);
        return im;
    }

    private static BufferedImage fluidDisk(int tier) {
        int[] tr = diskTierRamp(tier);
        int[] liq = fluidLiquidRamp(tier);
        boolean isObsidian = (tier == 4);
        int[] frame = isObsidian ? OBSIDIAN_CASE : tr;
        int outline = isObsidian ? OBSIDIAN_CASE[0] : tr[0];
        BufferedImage im = DarkOccult16.img();

        // Side tier-colored radiator pins (4 pairs)
        for (int y : new int[]{4, 6, 8, 10}) {
            px(im, 2, y, isObsidian ? tr[4] : tr[3]);
            px(im, 13, y, isObsidian ? tr[3] : tr[2]);
        }

        // Outer vertical cassette frame (x=3..12, y=1..13) boldly colored per tier!
        // 1k Terracotta-Copper, 4k Polished Silver, 16k Rich Gold, 64k Diamond Cyan, 256k Obsidian + Royal Violet hood!
        rect(im, 3, 1, 12, 13, clampRamp(frame, isObsidian ? 2 : 3));
        // Bold upper hood crown (y=1..2) in unmistakable tier color
        hline(im, 3, 12, 1, tr[6]);
        hline(im, 3, 12, 2, tr[4]);
        // Left bright bevel & right/bottom deep shade
        vline(im, 3, 2, 12, isObsidian ? OBSIDIAN_CASE[3] : tr[5]);
        vline(im, 12, 2, 13, isObsidian ? OBSIDIAN_CASE[1] : tr[2]);
        hline(im, 3, 12, 13, isObsidian ? OBSIDIAN_CASE[1] : tr[2]);

        // Corner accent gems / trims on all 4 corners
        px(im, 3, 1, tr[6]); px(im, 12, 1, tr[5]);
        px(im, 3, 13, tr[5]); px(im, 12, 13, tr[4]);

        // Top glowing tier jewel across crown center (y=1)
        px(im, 6, 1, tr[5]); px(im, 7, 1, 0xFFFFFF); px(im, 8, 1, tr[6]); px(im, 9, 1, tr[5]);

        // Right-frame glowing tier LED pips
        int leds = Math.min(3, tier);
        for (int i = 0; i < leds; i++) {
            px(im, 12, 7 + i, tr[6]);
        }

        // LARGE pressurized sight-glass tank window (x=4..11, y=3..11 -> 8x9 inner view!)
        int liquidTop = 7 - tier; // 1k=7 (55%), 4k=6 (65%), 16k=5 (75%), 64k=4 (85%), 256k=3 (95%)
        for (int y = 3; y <= 11; y++) {
            for (int x = 4; x <= 11; x++) {
                if (y < liquidTop) {
                    // Deep dark cryogenic vapor space
                    px(im, x, y, (x == 10) ? 0x162A38 : 0x0B1824);
                } else if (y == liquidTop) {
                    // Bright luminous meniscus line
                    px(im, x, y, (x >= 5 && x <= 9) ? liq[4] : liq[3]);
                } else {
                    // Rich shimmering liquid body
                    int idx = ((x + y) & 1) == 0 ? 2 : 3;
                    if (x == 4 || x == 11) idx = 1;
                    if (y == 11) idx = Math.max(1, idx - 1);
                    px(im, x, y, liq[idx]);
                }
            }
        }
        // Crisp vertical white glass specular streaks
        vline(im, 5, 8, 10, 0xFFFFFF);
        vline(im, 10, 4, 6, 0xFFFFFF);
        // Distinct bright white tier-rune inside liquid center
        switch (tier) {
            case 0 -> { // 1k: cross drop
                px(im, 7, 8, 0xFFFFFF); px(im, 8, 8, 0xFFFFFF);
                px(im, 7, 9, liq[4]); px(im, 8, 9, 0xFFFFFF);
                px(im, 7, 10, 0xFFFFFF);
            }
            case 1 -> { // 4k: twin columns
                vline(im, 7, 7, 10, 0xFFFFFF);
                vline(im, 9, 7, 10, liq[4]);
                px(im, 8, 8, 0xFFFFFF);
            }
            case 2 -> { // 16k: flag rune
                vline(im, 7, 6, 10, 0xFFFFFF);
                px(im, 8, 6, 0xFFFFFF); px(im, 9, 6, liq[4]);
                px(im, 8, 8, 0xFFFFFF);
            }
            case 3 -> { // 64k: V-chevron rune
                vline(im, 7, 5, 9, 0xFFFFFF);
                px(im, 8, 8, 0xFFFFFF); px(im, 9, 7, 0xFFFFFF); px(im, 9, 6, liq[4]);
            }
            default -> { // 256k: grand occult sigil
                vline(im, 8, 4, 9, 0xFFFFFF);
                hline(im, 7, 9, 5, 0xFFFFFF);
                hline(im, 7, 9, 7, 0xFFFFFF);
                px(im, 7, 4, liq[4]);
            }
        }

        // Tier-colored connector pins at bottom (y=14)
        px(im, 5, 14, tr[5]);
        px(im, 7, 14, tr[6]);
        px(im, 9, 14, tr[5]);
        px(im, 10, 14, tr[4]);

        outline4(im, outline);
        return im;
    }

    // ========================================================================= 10. Machine Upgrades (4)

    private static BufferedImage compressedCoprocessor() {
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = DarkOccult16.img();

        // Top brass latch lever (x=4..11, y=2..3)
        hline(im, 4, 10, 2, br[6]);
        hline(im, 4, 11, 3, br[4]);
        px(im, 4, 2, GOLD_ACC[6]);
        px(im, 8, 3, ir[1]);

        // Main dark-iron & copper ribbed module housing (x=2..13, y=4..13)
        rect(im, 2, 4, 13, 13, ir[1]);
        // Copper top bar & vertical side rails
        hline(im, 3, 12, 4, cu[5]);
        vline(im, 2, 5, 11, cu[4]);
        vline(im, 13, 5, 11, cu[2]);
        // Aged-brass corner bumpers
        rect(im, 2, 4, 3, 5, br[5]);
        rect(im, 12, 4, 13, 5, br[4]);
        rect(im, 2, 12, 3, 13, br[5]);
        rect(im, 12, 12, 13, 13, br[3]);

        // Horizontal aged-brass cooling fins across the dark radiator core
        hline(im, 3, 12, 6, br[5]);
        hline(im, 3, 12, 8, br[4]);
        hline(im, 3, 12, 10, br[4]);

        // Blazing vertical cyan cryo-core & snowflake center
        rect(im, 7, 5, 8, 10, cy[5]);
        px(im, 7, 5, cy[6]);
        px(im, 7, 7, 0xFFFFFF);
        px(im, 8, 7, cy[6]);
        px(im, 6, 7, cy[4]);
        px(im, 9, 7, cy[4]);
        px(im, 7, 9, cy[6]);
        // Bottom cyan status bar
        hline(im, 5, 10, 12, cy[5]);
        px(im, 6, 12, cy[6]);
        px(im, 5, 4, cy[5]); // top mini LED

        outline4(im, ir[0]);
        return im;
    }

    private static BufferedImage autocraftModule() {
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cy = DarkOccult16.CRYO_CYAN;
        BufferedImage im = circuitCardBase(cu, br);

        // Top cyan status bar
        hline(im, 9, 11, 3, cy[5]);

        // Left brass-framed crafting anvil/grid icon (x=4..8, y=5..10)
        rect(im, 4, 5, 8, 10, br[5]);
        rect(im, 5, 6, 7, 9, ir[1]);
        // Anvil/crafting silhouette inside
        hline(im, 5, 7, 6, ir[5]);
        px(im, 6, 7, ir[4]);
        hline(im, 5, 7, 8, ir[4]);

        // Right brass gear icon (cx=11, cy=8)
        px(im, 11, 6, br[6]);
        px(im, 10, 7, br[6]); px(im, 11, 7, br[5]); px(im, 12, 7, br[4]);
        px(im, 10, 8, br[5]); px(im, 11, 8, ir[0]); px(im, 12, 8, br[3]);
        px(im, 10, 9, br[4]); px(im, 11, 9, br[3]); px(im, 12, 9, br[2]);
        px(im, 11, 10, br[2]);

        outline4(im, cu[0]);
        return im;
    }

    private static BufferedImage redstoneModule() {
        int[] ir = DarkOccult16.CAST_IRON;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] wax = DarkOccult16.CRIMSON_WAX;
        int[] cr = DarkOccult16.CREAM_PAPER;
        BufferedImage im = circuitCardBase(ir, br);

        // Dark recessed interior
        rect(im, 3, 4, 12, 11, ir[0]);
        // Warm crimson glow behind redstone icon
        rect(im, 6, 5, 9, 10, wax[1]);

        // Bright glowing redstone dust/torch icon in center
        px(im, 7, 5, wax[5]); px(im, 8, 5, wax[4]);
        hline(im, 6, 9, 6, wax[4]);
        px(im, 7, 6, 0xFF9888); // bright redstone hot core
        hline(im, 6, 9, 7, wax[5]);
        px(im, 8, 7, wax[3]);
        px(im, 7, 8, wax[4]); px(im, 8, 8, wax[3]);
        hline(im, 6, 9, 9, wax[4]);

        // Flanking upper brass-rimmed indicator lamps
        px(im, 4, 5, cr[5]); px(im, 5, 5, wax[5]);
        px(im, 10, 5, cr[5]); px(im, 11, 5, wax[5]);
        // Lower brass terminals
        px(im, 4, 9, br[5]); px(im, 4, 10, br[3]);
        px(im, 11, 9, br[5]); px(im, 11, 10, br[3]);

        outline4(im, ir[0]);
        return im;
    }

    private static BufferedImage fuzzyCard() {
        int[] ir = DarkOccult16.CAST_IRON;
        int[] br = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] fr = DarkOccult16.FROST_SNOW;
        BufferedImage im = circuitCardBase(ir, br);

        // Dark recessed interior
        rect(im, 3, 4, 12, 11, ir[0]);

        // Brass octagonal frame around glowing fuzzy lens
        for (int y = 4; y <= 10; y++) {
            for (int x = 4; x <= 11; x++) {
                double d = Math.hypot(x - 7.5, y - 7.0);
                if (d <= 3.6 && d >= 2.7) {
                    px(im, x, y, br[5]);
                } else if (d < 2.7) {
                    px(im, x, y, fr[4]);
                }
            }
        }
        // Crisp split fuzzy-tag symbol inside the bright lens (asymmetrical left/right bars + chevron)
        px(im, 6, 6, cy[3]); px(im, 6, 7, cy[2]);
        px(im, 9, 6, cy[3]); px(im, 8, 7, cy[3]);
        px(im, 7, 8, cy[2]); px(im, 8, 8, cy[2]);
        px(im, 6, 9, cy[3]); px(im, 9, 9, cy[3]);

        // Bright top-right sparkle glint
        px(im, 11, 4, 0xFFFFFF);
        px(im, 11, 3, fr[3]);
        px(im, 12, 4, fr[3]);
        // Lower cyan sync dots
        px(im, 6, 11, cy[5]);
        px(im, 9, 11, cy[5]);

        outline4(im, ir[0]);
        return im;
    }

    // ========================================================================= 11. Bucket (1)

    private static BufferedImage cryoSourceBucket() {
        int[] bi = BLUE_IRON;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] fr = DarkOccult16.FROST_SNOW;
        int[] br = DarkOccult16.AGED_BRASS;
        BufferedImage im = DarkOccult16.img();

        // Classic iconic bucket silhouette filled to overflowing with blazing icy-cyan Cryo-Source!
        String[] shape = {
                "................",
                "................",
                "....hhmmmmdd....",
                "...hHCCCCCCmd...",
                "..hHCCWWWWCCmd..",
                "..hHCCCCCCCCmd..",
                "..hHmCCCCCCmdd..",
                "..hHsmCCCCmmdd..",
                "...hHsCCCCmdd...",
                "...hHsmCCmmdd...",
                "...hHsmCCmdd....",
                "...hHsmCmmdd....",
                "....hHsmmdd.....",
                ".....hsmdd......",
                "................",
                "................"
        };
        Map<Character, Integer> pal = Map.of(
                'h', fr[3],
                'H', bi[6],
                's', bi[4],
                'm', bi[3],
                'd', bi[1],
                'C', cy[5],
                'W', cy[6]
        );
        im = paintGrid(shape, pal);

        // Crisp dark-steel bucket back rim + aged-brass handle lugs
        hline(im, 4, 11, 2, bi[2]);
        px(im, 4, 2, fr[3]); px(im, 5, 2, bi[5]);
        px(im, 2, 5, br[5]); px(im, 13, 5, br[4]);
        // Gleaming frost-rim lip flanking the overflowing cyan liquid
        px(im, 3, 6, fr[4]); px(im, 4, 6, fr[3]); px(im, 5, 6, bi[5]);
        px(im, 11, 6, bi[2]); px(im, 12, 6, bi[1]);

        // Blazing brimming Cryo-Source icy-cyan liquid pool across top mouth (y=3..6)
        px(im, 5, 3, cy[4]); px(im, 6, 3, cy[6]); px(im, 7, 3, 0xFFFFFF); px(im, 8, 3, cy[6]); px(im, 9, 3, cy[5]); px(im, 10, 3, cy[4]);
        px(im, 4, 4, cy[5]); px(im, 5, 4, 0xFFFFFF); px(im, 6, 4, 0xFFFFFF); px(im, 7, 4, cy[6]); px(im, 8, 4, cy[6]); px(im, 9, 4, cy[5]); px(im, 10, 4, cy[5]); px(im, 11, 4, cy[4]);
        px(im, 4, 5, cy[4]); px(im, 5, 5, cy[6]); px(im, 6, 5, cy[6]); px(im, 7, 5, 0xFFFFFF); px(im, 8, 5, cy[6]); px(im, 9, 5, cy[5]); px(im, 10, 5, cy[4]); px(im, 11, 5, cy[3]);

        // Dramatic glowing icy-cyan Cryo-Source wave overflowing down the front of the bucket (y=6..11)
        px(im, 6, 6, cy[6]); px(im, 7, 6, 0xFFFFFF); px(im, 8, 6, cy[6]); px(im, 9, 6, cy[5]); px(im, 10, 6, cy[4]);
        px(im, 6, 7, cy[5]); px(im, 7, 7, cy[6]); px(im, 8, 7, 0xFFFFFF); px(im, 9, 7, cy[5]);
        px(im, 6, 8, cy[4]); px(im, 7, 8, cy[6]); px(im, 8, 8, cy[5]); px(im, 9, 8, cy[4]);
        px(im, 7, 9, cy[6]); px(im, 8, 9, cy[5]);
        px(im, 7, 10, cy[5]); px(im, 8, 10, cy[4]);
        px(im, 7, 11, cy[6]);

        outline4(im, cy[0]);
        return im;
    }

    // ========================================================================= Optional Contact Sheet

    private static void writeContactSheet(Map<String, BufferedImage> icons, Path out) throws IOException {
        int cols = 8;
        int rows = (icons.size() + cols - 1) / cols;
        int scale = 4; // 64x64 per icon
        int pad = 6;
        int cell = 16 * scale + pad * 2;
        BufferedImage sheet = new BufferedImage(cols * cell, rows * cell, BufferedImage.TYPE_INT_ARGB);
        // Dark checkerboard background so transparency & silhouettes pop clearly
        for (int y = 0; y < sheet.getHeight(); y++) {
            for (int x = 0; x < sheet.getWidth(); x++) {
                boolean alt = (((x / 8) + (y / 8)) & 1) == 0;
                sheet.setRGB(x, y, alt ? 0xFF2B2E36 : 0xFF23262D);
            }
        }
        int idx = 0;
        for (BufferedImage icon : icons.values()) {
            int cx = (idx % cols) * cell + pad;
            int cy = (idx / cols) * cell + pad;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = icon.getRGB(x, y);
                    if (((argb >>> 24) & 0xFF) == 0) continue;
                    for (int dy = 0; dy < scale; dy++) {
                        for (int dx = 0; dx < scale; dx++) {
                            sheet.setRGB(cx + x * scale + dx, cy + y * scale + dy, argb);
                        }
                    }
                }
            }
            idx++;
        }
        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }
        ImageIO.write(sheet, "PNG", out.toFile());
    }
}
