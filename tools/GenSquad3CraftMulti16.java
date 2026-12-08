import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Squad 3 (p16-craft-multi) Dark Occult-Victorian 16x16 texture & JSON asset generator.
 * Covers 9 Autocrafting & Monitoring blocks (+ 2 part blocks) and all 3 giant autocrafting multiblocks:
 *   1. pattern_encoder_16px     (enc16_*.png + cm16_enc_roof.png + enclosed roof & front pillars)
 *   2. pattern_provider_16px    (cm16_provider_*.png + cube & directional nozzle models)
 *   3. cryo_calculator_16px     (calc16_*.png darkened + active glow)
 *   4. cooling_coprocessor_16px (cm16_cop_*.png + <= 16 integer-voxel cuboids)
 *   5. schematic_concentrator_16px (cm16_conc_*.png + enclosed roof & cryo corner tubes)
 *   6. recipe_monitor_16px      (cm16_mon_*.png + cm16_gauge.png + arcane vortex porthole + roof deck)
 *   7. mana_saturator_16px + saturator_part_16px (sat16_*.png darkened + cm16_sat_bronze.png)
 *   8. punch_card_catalog_16px  (cat16_*.png darkened + cm16_cat_bronze.png)
 *   9. cryo_mainframe_16px + mainframe_part_16px (cm16_mf_*.png + unformed block & formed hull sprites)
 *
 * Run from D:\ai-16px-compare:
 *   javac -d build/tool16_3 tools/DarkOccult16.java tools/GenSquad3CraftMulti16.java
 *   java -cp build/tool16_3 GenSquad3CraftMulti16
 */
public final class GenSquad3CraftMulti16 {
    static final int[] IRON      = DarkOccult16.CAST_IRON;
    static final int[] SLATE     = DarkOccult16.SLATE;
    static final int[] BRONZE    = DarkOccult16.BRONZE;
    static final int[] BRASS     = DarkOccult16.AGED_BRASS;
    static final int[] COPPER    = DarkOccult16.DARK_COPPER;
    static final int[] EXPOSED   = DarkOccult16.EXPOSED_COPPER;
    static final int[] WEATHERED = DarkOccult16.WEATHERED_COPPER;
    static final int[] OXIDIZED  = DarkOccult16.OXIDIZED_COPPER;
    static final int[] WALNUT    = DarkOccult16.DARK_WALNUT;
    static final int[] CYAN      = DarkOccult16.CRYO_CYAN;
    static final int[] VIOLET    = DarkOccult16.OCCULT_VIOLET;
    static final int[] CRIMSON   = DarkOccult16.CRIMSON_WAX;
    static final int[] CREAM     = DarkOccult16.CREAM_PAPER;
    static final int[] SNOW      = DarkOccult16.FROST_SNOW;

    static final Path ASSETS          = Path.of("src/main/resources/assets/golem_logix");
    static final Path TEX_DIR         = ASSETS.resolve("textures/block");
    static final Path BS_DIR          = ASSETS.resolve("blockstates");
    static final Path BLOCK_MODEL_DIR = ASSETS.resolve("models/block");
    static final Path ITEM_MODEL_DIR  = ASSETS.resolve("models/item");
    static final Path ITEMS_DIR       = ASSETS.resolve("items");

    static int pngCount = 0;
    static int jsonCount = 0;
    static boolean texturesOnly = false;

    public static void main(String[] args) throws Exception {
        texturesOnly = args.length > 0 && args[0].equals("--textures-only");
        Files.createDirectories(TEX_DIR);
        Files.createDirectories(BS_DIR);
        Files.createDirectories(BLOCK_MODEL_DIR);
        Files.createDirectories(ITEM_MODEL_DIR);
        Files.createDirectories(ITEMS_DIR);

        // Shared Squad 3 Dark Occult materials
        generateSharedMaterials();

        // 1. Pattern Encoder 16px (Revised R1: dark occult + full enclosed roof & front corner pillars)
        generatePatternEncoder();

        // 2. Pattern Provider 16px (Stamping Gateway: all + directional)
        generatePatternProvider();

        // 3. Cryo Calculator 16px (Revised R1: dark cast-iron, bronze, walnut & cyan glass)
        generateCryoCalculator();

        // 4. Cooling Coprocessor 16px (<= 16 cuboids dark cryo chamber + bellows pleat textures)
        generateCoolingCoprocessor();

        // 5. Schematic Concentrator 16px (dark walnut/iron booth + enclosed canopy + cryo corner tubes)
        generateSchematicConcentrator();

        // 6. Recipe Monitor 16px (dark cast-iron & aged-brass monitor + occult violet porthole + roof deck)
        generateRecipeMonitor();

        // 7. Mana Saturator 16px + Saturator Part 16px (Revised R1: moody dark iron/bronze/walnut)
        generateManaSaturator();

        // 8. Punch Card Catalog 16px (Revised R1: deep oiled walnut, bronze, tarnished copper)
        generatePunchCardCatalog();

        // 9. Cryo Mainframe 16px + Mainframe Part 16px (5x2x2 Cryo-Counting Hall)
        generateCryoMainframe();

        System.out.println("GenSquad3CraftMulti16 complete: " + pngCount + " strict 16x16 PNGs, " + jsonCount + " JSON files.");
    }

    // =========================================================================
    // Low-Level Helpers (delegating to DarkOccult16, enforcing 16x16)
    // =========================================================================

    static BufferedImage img() {
        return DarkOccult16.img();
    }

    static void px(BufferedImage im, int x, int y, int rgb) {
        DarkOccult16.px(im, x, y, rgb);
    }

    static void clearPx(BufferedImage im, int x, int y) {
        if (x >= 0 && x < 16 && y >= 0 && y < 16) {
            im.setRGB(x, y, 0x00000000);
        }
    }

    static void rect(BufferedImage im, int x0, int y0, int x1, int y1, int rgb) {
        DarkOccult16.rect(im, x0, y0, x1, y1, rgb);
    }

    static void frame(BufferedImage im, int x0, int y0, int x1, int y1, int hi, int lo, int cornerHi, int cornerLo) {
        DarkOccult16.frame(im, x0, y0, x1, y1, hi, lo);
        px(im, x0, y0, cornerHi);
        px(im, x1, y1, cornerLo);
    }

    /** Dark occult metal fill - calibrated midtones (indices 1..4) matching DarkOccult16.bevelPlate. */
    static void fillDarkMetal(BufferedImage im, int x0, int y0, int x1, int y1, int[] r) {
        int max = r.length - 1;
        int w = Math.max(1, x1 - x0);
        int h = Math.max(1, y1 - y0);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int diag = ((w + h) - ((x - x0) + (y - y0))) * 3 / Math.max(1, w + h); // 0..3
                int idx = Math.max(1, Math.min(max - 2, 1 + diag));
                if (((x / 2 + y / 2) & 1) == 0 && idx > 1) {
                    idx--;
                }
                px(im, x, y, r[idx]);
            }
        }
    }

    static void fillWalnut(BufferedImage im, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++) {
            int band = y >> 2;
            int row = y & 3;
            int base = (row == 0) ? WALNUT[4] : (row == 3 ? WALNUT[0] : WALNUT[3]);
            int knot = (band * 5 + 3) & 15;
            int jx = (band % 2 == 0) ? 7 : 13;
            for (int x = x0; x <= x1; x++) {
                int c = base;
                if (row == 1 && (x == knot || x == ((knot + 1) & 15))) c = WALNUT[1];
                if (row == 2 && x == ((knot + 7) & 15)) c = WALNUT[4];
                if (x == jx && row < 3) c = WALNUT[0];
                if (x == ((jx + 1) & 15) && row == 1) c = WALNUT[4];
                px(im, x, y, c);
            }
        }
    }

    static void bolt(BufferedImage im, int x, int y, int[] r) {
        px(im, x, y, r[0]);
        if (y > 0) px(im, x, y - 1, r[Math.min(r.length - 1, 5)]);
    }

    static void savePng(String name, BufferedImage im) throws Exception {
        if (im.getWidth() != 16 || im.getHeight() != 16) {
            throw new IllegalStateException(name + " is not 16x16: " + im.getWidth() + "x" + im.getHeight());
        }
        DarkOccult16.saveBlock(name, im);
        pngCount++;
    }

    static void saveAnimPng(String name, BufferedImage im, int frames, int frametime, boolean interpolate) throws Exception {
        if (im.getWidth() != 16 || im.getHeight() != 16 * frames) {
            throw new IllegalStateException(name + " is not 16x" + (16 * frames) + ": " + im.getWidth() + "x" + im.getHeight());
        }
        DarkOccult16.saveBlock(name, im);
        DarkOccult16.saveBlockMcmeta(name, frametime, interpolate);
        pngCount++;
        jsonCount++;
    }

    static void writeJson(Path p, String content) throws Exception {
        if (texturesOnly) return;
        Files.writeString(p, content, StandardCharsets.UTF_8);
        jsonCount++;
    }

    static void writeItemDef(String name) throws Exception {
        String json = "{\n"
                + "  \"model\": {\n"
                + "    \"type\": \"minecraft:model\",\n"
                + "    \"model\": \"golem_logix:item/" + name + "\"\n"
                + "  }\n"
                + "}\n";
        writeJson(ITEMS_DIR.resolve(name + ".json"), json);
    }

    static void writeParentItemModel(String name) throws Exception {
        writeJson(ITEM_MODEL_DIR.resolve(name + ".json"),
                "{\n  \"parent\": \"golem_logix:block/" + name + "\"\n}\n");
    }

    static void writeFacingBlockstate(String name) throws Exception {
        String json = "{\n"
                + "  \"variants\": {\n"
                + "    \"facing=north\": {\"model\": \"golem_logix:block/" + name + "\"},\n"
                + "    \"facing=east\": {\"model\": \"golem_logix:block/" + name + "\", \"y\": 90},\n"
                + "    \"facing=south\": {\"model\": \"golem_logix:block/" + name + "\", \"y\": 180},\n"
                + "    \"facing=west\": {\"model\": \"golem_logix:block/" + name + "\", \"y\": 270}\n"
                + "  }\n"
                + "}\n";
        writeJson(BS_DIR.resolve(name + ".json"), json);
    }

    // =========================================================================
    // Shared Dark Occult Materials (cm16_bronze, cm16_gauge, cm16_crimson)
    // =========================================================================

    static void generateSharedMaterials() throws Exception {
        // cm16_bronze.png: heavy dark bronze structural plate
        savePng("cm16_bronze.png", DarkOccult16.bevelPlate(BRONZE, false));

        // cm16_aged_brass.png: muted dark aged-brass plate (specular ONLY on corner rivets/top-left)
        BufferedImage ab = img();
        fillDarkMetal(ab, 0, 0, 15, 15, BRASS);
        frame(ab, 0, 0, 15, 15, BRASS[4], BRASS[0], BRASS[6], BRASS[0]);
        bolt(ab, 2, 2, BRASS);
        bolt(ab, 13, 2, BRASS);
        bolt(ab, 2, 13, BRASS);
        bolt(ab, 13, 13, BRASS);
        savePng("cm16_aged_brass.png", ab);

        // cm16_gauge.png: crisp 16x16 dark occult analog dial gauge
        BufferedImage g = img();
        rect(g, 0, 0, 15, 15, BRONZE[1]);
        frame(g, 0, 0, 15, 15, BRASS[4], BRONZE[0], BRASS[6], BRONZE[0]);
        frame(g, 1, 1, 14, 14, BRONZE[4], BRONZE[1], BRASS[5], BRONZE[0]);
        // Cream parchment dial face (3..12)
        rect(g, 2, 2, 13, 13, CREAM[2]);
        rect(g, 3, 3, 12, 12, CREAM[4]);
        // Cut corners into round bevel
        px(g, 2, 2, BRONZE[2]); px(g, 13, 2, BRONZE[2]);
        px(g, 2, 13, BRONZE[2]); px(g, 13, 13, BRONZE[2]);
        // Tick marks
        px(g, 7, 3, IRON[0]); px(g, 8, 3, IRON[0]);
        px(g, 3, 7, IRON[0]); px(g, 12, 7, IRON[0]);
        px(g, 4, 4, IRON[1]); px(g, 11, 4, CRIMSON[3]);
        // Crimson indicator needle pointing up-right + iron center pin
        px(g, 8, 7, CRIMSON[4]);
        px(g, 9, 6, CRIMSON[4]);
        px(g, 10, 5, CRIMSON[3]);
        rect(g, 7, 7, 8, 8, IRON[1]);
        px(g, 7, 7, BRASS[5]);
        savePng("cm16_gauge.png", g);
    }

    // =========================================================================
    // 1. PATTERN ENCODER 16PX (REVISED R1: Dark Occult + Full Enclosed Roof)
    // =========================================================================

    static void generatePatternEncoder() throws Exception {
        // enc16_front.png + enc16_front_glow.png
        BufferedImage front = img();
        BufferedImage frontGlow = img();
        fillWalnut(front, 0, 0, 15, 8);
        rect(front, 0, 0, 15, 0, BRONZE[4]);
        rect(front, 0, 1, 15, 1, BRONZE[1]);
        for (int y = 1; y <= 8; y++) {
            px(front, 0, y, BRONZE[4]);
            px(front, 1, y, BRONZE[2]);
            px(front, 14, y, BRONZE[4]);
            px(front, 15, y, BRONZE[1]);
        }
        bolt(front, 1, 3, BRASS);
        bolt(front, 14, 3, BRASS);
        bolt(front, 1, 7, BRASS);
        bolt(front, 14, 7, BRASS);

        // Lower pedestal (rows 9..15): dark copper & bronze framed dark walnut
        fillDarkMetal(front, 0, 9, 15, 15, COPPER);
        frame(front, 0, 9, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        fillWalnut(front, 2, 12, 13, 14);
        frame(front, 2, 12, 13, 14, WALNUT[0], WALNUT[4], WALNUT[0], WALNUT[4]);
        rect(front, 6, 13, 9, 13, BRASS[4]);
        px(front, 6, 13, BRASS[6]);
        // Glowing cyan mode pip
        px(front, 2, 10, CYAN[4]);
        px(frontGlow, 2, 10, CYAN[5]);
        px(front, 13, 10, BRASS[4]);
        savePng("enc16_front.png", front);
        savePng("enc16_front_glow.png", frontGlow);

        // enc16_side.png
        BufferedImage side = img();
        fillWalnut(side, 0, 0, 15, 8);
        frame(side, 0, 0, 15, 8, BRONZE[4], BRONZE[0], BRASS[5], BRONZE[0]);
        fillDarkMetal(side, 0, 9, 15, 15, COPPER);
        frame(side, 0, 9, 15, 15, COPPER[4], COPPER[0], BRONZE[5], IRON[0]);
        fillDarkMetal(side, 6, 10, 12, 14, IRON);
        frame(side, 6, 10, 12, 14, IRON[0], IRON[4], IRON[0], IRON[4]);
        bolt(side, 2, 11, BRASS);
        bolt(side, 14, 11, BRASS);
        savePng("enc16_side.png", side);

        // enc16_back.png
        BufferedImage back = img();
        fillDarkMetal(back, 0, 0, 15, 15, COPPER);
        frame(back, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[6], BRONZE[0]);
        fillWalnut(back, 2, 2, 13, 13);
        frame(back, 2, 2, 13, 13, WALNUT[0], WALNUT[4], WALNUT[0], WALNUT[4]);
        rect(back, 6, 6, 9, 9, IRON[2]);
        frame(back, 6, 6, 9, 9, IRON[4], IRON[0], IRON[5], IRON[0]);
        rect(back, 7, 7, 8, 8, BRASS[3]);
        px(back, 7, 7, BRASS[5]);
        bolt(back, 3, 3, BRASS);
        bolt(back, 12, 3, BRASS);
        bolt(back, 3, 12, BRASS);
        bolt(back, 12, 12, BRASS);
        savePng("enc16_back.png", back);

        // enc16_desk_top.png + enc16_desk_top_glow.png
        BufferedImage desk = img();
        BufferedImage deskGlow = img();
        fillWalnut(desk, 0, 0, 15, 15);
        frame(desk, 0, 0, 15, 15, BRONZE[4], BRONZE[0], BRASS[5], BRONZE[0]);
        for (int y = 1; y <= 8; y++) {
            px(desk, 4, y, BRASS[4]);
            px(desk, 11, y, BRASS[3]);
        }
        fillDarkMetal(desk, 5, 1, 10, 8, IRON);
        frame(desk, 5, 1, 10, 8, IRON[0], IRON[3], IRON[0], IRON[4]);
        rect(desk, 5, 5, 10, 5, CYAN[4]);
        px(desk, 6, 5, CYAN[6]);
        px(desk, 9, 5, CYAN[6]);
        rect(deskGlow, 5, 5, 10, 5, CYAN[4]);
        px(deskGlow, 6, 5, CYAN[6]);
        px(deskGlow, 9, 5, CYAN[6]);
        fillDarkMetal(desk, 1, 9, 14, 14, IRON);
        rect(desk, 2, 2, 3, 3, BRONZE[4]);
        px(desk, 2, 2, CREAM[4]);
        px(desk, 3, 3, IRON[0]);
        savePng("enc16_desk_top.png", desk);
        savePng("enc16_desk_top_glow.png", deskGlow);

        // enc16_roller.png + enc16_roller_glow.png
        BufferedImage roller = img();
        BufferedImage rollerGlow = img();
        for (int y = 0; y < 16; y += 2) {
            for (int x = 0; x < 16; x++) {
                px(roller, x, y,     BRASS[4]);
                px(roller, x, y + 1, BRONZE[2]);
            }
            for (int x = 1; x < 16; x += 2) {
                int ry = ((x / 2) & 1) == 0 ? y : (y + 1);
                px(roller, x, ry, CYAN[4]);
                px(rollerGlow, x, ry, CYAN[5]);
            }
        }
        savePng("enc16_roller.png", roller);
        savePng("enc16_roller_glow.png", rollerGlow);

        // enc16_card.png
        BufferedImage card = img();
        fillDarkMetal(card, 0, 0, 15, 15, COPPER);
        frame(card, 0, 0, 15, 15, COPPER[5], COPPER[1], BRASS[5], COPPER[0]);
        int[][] holes = {
                {2, 2}, {4, 2}, {7, 2}, {10, 2}, {13, 2},
                {3, 5}, {6, 5}, {9, 5}, {12, 5},
                {2, 8}, {5, 8}, {8, 8}, {11, 8}, {13, 8}
        };
        for (int[] h : holes) {
            px(card, h[0], h[1], IRON[0]);
            px(card, h[0], h[1] + 1, COPPER[5]);
        }
        rect(card, 0, 12, 5, 15, COPPER[4]);
        frame(card, 0, 12, 5, 15, BRASS[4], COPPER[1], BRASS[6], COPPER[0]);
        px(card, 1, 13, IRON[0]);
        px(card, 3, 13, IRON[0]);
        px(card, 2, 14, IRON[0]);
        px(card, 4, 14, IRON[0]);
        savePng("enc16_card.png", card);

        // cm16_enc_roof.png: dark copper & bronze cross-braced enclosed roof cap
        BufferedImage roof = img();
        fillDarkMetal(roof, 0, 0, 15, 15, COPPER);
        frame(roof, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[6], BRONZE[0]);
        // Cross-braced cast-iron/bronze roof ribs
        for (int i = 1; i < 15; i++) {
            px(roof, i, 7, BRONZE[1]);
            px(roof, i, 8, BRONZE[4]);
            px(roof, 7, i, BRONZE[1]);
            px(roof, 8, i, BRONZE[4]);
        }
        rect(roof, 6, 6, 9, 9, IRON[2]);
        frame(roof, 6, 6, 9, 9, BRASS[4], IRON[0], BRASS[6], IRON[0]);
        px(roof, 7, 7, CYAN[3]);
        px(roof, 8, 8, CYAN[2]);
        bolt(roof, 2, 2, BRASS);
        bolt(roof, 13, 2, BRASS);
        bolt(roof, 2, 13, BRASS);
        bolt(roof, 13, 13, BRASS);
        px(roof, 4, 11, WEATHERED[2]);
        px(roof, 11, 4, WEATHERED[1]);
        savePng("cm16_enc_roof.png", roof);

        // Models & Blockstate
        writeFacingBlockstate("pattern_encoder_16px");
        writeItemDef("pattern_encoder_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", "golem_logix:block/enc16_front");
        tex.put("front", "golem_logix:block/enc16_front");
        tex.put("side", "golem_logix:block/enc16_side");
        tex.put("back", "golem_logix:block/enc16_back");
        tex.put("desk", "golem_logix:block/enc16_desk_top");
        tex.put("roof", "golem_logix:block/cm16_enc_roof");
        tex.put("bronze", "golem_logix:block/cm16_bronze");
        tex.put("brass", "golem_logix:block/cm16_aged_brass");
        tex.put("copper", "golem_logix:block/j16_copper");
        tex.put("walnut", "golem_logix:block/j16_walnut");
        tex.put("iron", "golem_logix:block/j16_iron");

        List<Element> base = new ArrayList<>();
        // Lower front keyboard apron [0,0,0]..[14,4,2]
        base.add(new Element(0, 0, 0, 14, 4, 2).sides("front", null, null, "side", "iron", "copper"));
        // Main pedestal core [0,0,2]..[14,7,16]
        base.add(new Element(0, 0, 2, 14, 7, 16).sides("front", "back", "side", "side", "desk", "copper"));
        // +X side framing around recessed side gear bay (x=14..16, y=1..6, z=6..13)
        base.add(new Element(14, 0, 0, 16, 1, 16).sides("front", "back", "side", null, "iron", "copper"));
        base.add(new Element(14, 6, 2, 16, 7, 16).sides("front", "back", "side", null, "desk", "iron"));
        base.add(new Element(14, 1, 0, 16, 4, 2).sides("front", null, "side", null, "iron", null));
        base.add(new Element(14, 1, 2, 16, 6, 6).sides("front", "iron", "side", null, null, null));
        base.add(new Element(14, 1, 13, 16, 6, 16).sides("iron", "back", "side", null, null, null));

        // Stepped front punch-desk [1,7,1]..[15,9,9] + raised rear platen [1,9,6]..[15,10,9]
        base.add(new Element(1, 7, 1, 15, 9, 9).sides("bronze", "walnut", "walnut", "walnut", "desk", "walnut"));
        base.add(new Element(1, 9, 6, 15, 10, 9).sides("bronze", "walnut", "walnut", "walnut", "walnut", null));
        // Aged-brass cheek brackets holding the 6px carriage roller (x=5..11) at y=11, z=7
        base.add(new Element(4, 10, 6, 5, 12, 8).all("brass"));
        base.add(new Element(11, 10, 6, 12, 12, 8).all("brass"));

        // Rear booth walls (y=7..14)
        base.add(new Element(0, 7, 10, 2, 14, 16).sides("front", "back", "walnut", "side", null, null));
        base.add(new Element(14, 7, 10, 16, 14, 16).sides("front", "back", "side", "walnut", null, null));
        base.add(new Element(2, 7, 14, 14, 14, 16).sides("walnut", "back", null, null, null, null));

        // RESTORED 1x1 FRONT CORNER PILLARS (y=7..14) & side upper lintels
        base.add(new Element(0, 7, 1, 1, 14, 2).all("bronze"));
        base.add(new Element(15, 7, 1, 16, 14, 2).all("bronze"));
        base.add(new Element(0, 13, 2, 1, 14, 10).all("iron"));
        base.add(new Element(15, 13, 2, 16, 14, 10).all("iron"));

        // RESTORED FULL ENCLOSED 16x16 ROOF (y=14..16): dark bronze cornice + cross-braced dark copper roof cap
        base.add(new Element(0, 14, 0, 16, 15, 16).sides("bronze", "bronze", "bronze", "bronze", "roof", "walnut"));
        base.add(new Element(1, 15, 1, 15, 16, 15).sides("copper", "copper", "copper", "copper", "roof", null));

        writeJson(BLOCK_MODEL_DIR.resolve("pattern_encoder_16px.json"),
                buildModelJson("minecraft:cutout", FRONT_DISPLAY, tex, base));

        // Item model: full enclosed booth + static 4 keys, runic roller, copper card, crank & side gear (no chibi voxel golem!)
        Map<String, String> itemTex = new LinkedHashMap<>(tex);
        itemTex.put("roller", "golem_logix:block/enc16_roller");
        itemTex.put("card", "golem_logix:block/enc16_card");
        List<Element> itemEls = new ArrayList<>(base);
        for (int kx : new int[]{2, 5, 9, 12}) {
            itemEls.add(new Element(kx, 4, 0, kx + 2, 5, 2).all("brass"));
        }
        itemEls.add(new Element(5, 10, 6, 11, 12, 8).all("roller"));
        itemEls.add(new Element(5, 9, 2, 11, 10, 6)
                .face("up", "card", new double[]{0, 12, 6, 16})
                .face("north", "copper").face("south", "copper").face("east", "copper").face("west", "copper"));
        itemEls.add(new Element(4, 9, 10, 5, 13, 14).all("brass"));
        itemEls.add(new Element(14, 2, 8, 16, 5, 11).all("brass"));

        writeJson(ITEM_MODEL_DIR.resolve("pattern_encoder_16px.json"),
                buildModelJson("minecraft:cutout", FRONT_DISPLAY, itemTex, itemEls));
    }

    // =========================================================================
    // 2. PATTERN PROVIDER 16PX (Dark-Copper & Aged-Brass Analog Stamping Gateway)
    // =========================================================================

    static void paintProviderAnalogFace(BufferedImage base, BufferedImage glow, String sign) {
        // Outer dark-copper & bronze casing + corner aged-brass screws
        fillDarkMetal(base, 0, 0, 15, 15, COPPER);
        frame(base, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        // Inner aged-brass bevel trim (1..14)
        frame(base, 1, 1, 14, 14, BRASS[5], BRASS[1], BRASS[6], BRONZE[0]);
        // Dark slate recessed face (2..13)
        fillDarkMetal(base, 2, 2, 13, 13, SLATE);
        DarkOccult16.hline(base, 2, 13, 2, SLATE[0]);
        DarkOccult16.vline(base, 2, 2, 13, SLATE[0]);

        // Top glowing cyan glyph readout bar (x=3..12, y=3..4)
        rect(base, 3, 3, 12, 4, IRON[0]);
        int[][] glyphs = {{4, 3}, {4, 4}, {6, 3}, {7, 4}, {9, 3}, {9, 4}, {11, 3}, {12, 4}};
        for (int i = 0; i < glyphs.length; i++) {
            int c = (i % 3 == 0) ? CYAN[6] : CYAN[4];
            px(base, glyphs[i][0], glyphs[i][1], c);
            px(glow, glyphs[i][0], glyphs[i][1], c);
        }

        // Brass punch-card feed slot (y=7..8) + warm cream punch card sticking out (y=5..7)
        rect(base, 3, 7, 12, 8, BRASS[4]);
        DarkOccult16.hline(base, 3, 12, 8, BRASS[2]);
        rect(base, 4, 7, 11, 7, IRON[0]);
        // Warm cream punch card with dark punch holes
        rect(base, 5, 5, 10, 7, CREAM[4]);
        DarkOccult16.hline(base, 5, 10, 5, CREAM[5]);
        px(base, 6, 6, WALNUT[0]);
        px(base, 8, 6, WALNUT[1]);
        px(base, 9, 6, WALNUT[0]);

        // Subtle aged-brass directional emblem (y=9..11)
        if ("sun".equals(sign)) {
            rect(base, 7, 10, 8, 10, BRASS[6]);
            px(base, 7, 9, BRASS[4]);  px(base, 8, 11, BRASS[4]);
            px(base, 6, 10, BRASS[4]); px(base, 9, 10, BRASS[4]);
        } else if ("left".equals(sign)) {
            DarkOccult16.hline(base, 6, 10, 10, BRASS[5]);
            px(base, 5, 10, BRASS[6]);
            px(base, 6, 9, BRASS[5]); px(base, 6, 11, BRASS[5]);
        } else if ("right".equals(sign)) {
            DarkOccult16.hline(base, 5, 9, 10, BRASS[5]);
            px(base, 10, 10, BRASS[6]);
            px(base, 9, 9, BRASS[5]); px(base, 9, 11, BRASS[5]);
        }

        // 4 colorful status LED pins along bottom recessed strip (y=12)
        int[] pinX = {4, 6, 9, 11};
        int[] pinC = {0x3CE070, 0xF0C850, CYAN[5], CRIMSON[5]};
        for (int i = 0; i < 4; i++) {
            px(base, pinX[i], 13, IRON[0]);
            px(base, pinX[i], 12, pinC[i]);
            px(glow, pinX[i], 12, pinC[i]);
        }

        // Corner brass screws on outer copper frame
        px(base, 0, 0, BRASS[6]); px(base, 15, 0, BRASS[5]);
        px(base, 0, 15, BRASS[5]); px(base, 15, 15, BRASS[4]);
    }

    static void generatePatternProvider() throws Exception {
        // cm16_provider_all.png + glow (dark-copper & aged-brass analog punch-card stamping gateway)
        BufferedImage all = img();
        BufferedImage allGlow = img();
        paintProviderAnalogFace(all, allGlow, "sun");
        savePng("cm16_provider_all.png", all);
        savePng("cm16_provider_all_glow.png", allGlow);

        // cm16_provider_top.png & cm16_provider_top_dir.png (copper/bronze vent grate + subtle directional pointer)
        for (boolean dir : new boolean[]{false, true}) {
            BufferedImage top = img();
            fillDarkMetal(top, 0, 0, 15, 15, COPPER);
            frame(top, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
            frame(top, 1, 1, 14, 14, BRASS[4], BRONZE[0], BRASS[5], BRONZE[0]);
            rect(top, 4, 4, 11, 11, IRON[0]);
            frame(top, 4, 4, 11, 11, BRASS[4], IRON[1], BRASS[5], IRON[0]);
            for (int y = 5; y <= 10; y += 2) {
                DarkOccult16.hline(top, 5, 10, y, SLATE[2]);
            }
            // Subtle cyan rune pips flanking grate
            px(top, 2, 7, CYAN[4]); px(top, 13, 7, CYAN[4]);
            px(top, 7, 2, CYAN[4]); px(top, 8, 13, CYAN[4]);
            if (dir) {
                // Crisp small aged-brass chevron pointing toward -Z north (y=0)
                DarkOccult16.vline(top, 7, 5, 10, BRASS[5]);
                DarkOccult16.vline(top, 8, 5, 10, BRASS[4]);
                px(top, 6, 6, BRASS[5]); px(top, 9, 6, BRASS[5]);
                px(top, 7, 4, BRASS[6]); px(top, 8, 4, BRASS[6]);
            } else {
                // Central aged-brass sun hub
                rect(top, 7, 7, 8, 8, BRASS[5]);
                px(top, 7, 7, BRASS[6]);
            }
            bolt(top, 2, 2, BRASS); bolt(top, 13, 2, BRASS);
            bolt(top, 2, 13, BRASS); bolt(top, 13, 13, BRASS);
            savePng(dir ? "cm16_provider_top_dir.png" : "cm16_provider_top.png", top);
        }

        // cm16_provider_out.png + glow (Recessed directional stamping nozzle throat)
        BufferedImage out = img();
        BufferedImage outGlow = img();
        fillDarkMetal(out, 0, 0, 15, 15, IRON);
        frame(out, 0, 0, 15, 15, BRASS[5], BRONZE[0], BRASS[6], IRON[0]);
        frame(out, 2, 2, 13, 13, BRASS[4], IRON[0], BRASS[6], IRON[0]);
        rect(out, 3, 3, 12, 12, IRON[0]);
        // Concentric circular glowing cryo-cyan stamping aperture inside recessed throat
        for (int y = 3; y <= 12; y++) {
            for (int x = 3; x <= 12; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 4.4 && d > 3.1) {
                    px(out, x, y, CYAN[4]);
                    px(outGlow, x, y, CYAN[5]);
                } else if (d <= 3.1 && d > 1.8) {
                    px(out, x, y, CYAN[1]);
                } else if (d <= 1.8) {
                    px(out, x, y, CYAN[5]);
                    px(outGlow, x, y, CYAN[6]);
                }
            }
        }
        px(out, 7, 7, CYAN[6]); px(outGlow, 7, 7, CYAN[6]);
        savePng("cm16_provider_out.png", out);
        savePng("cm16_provider_out_glow.png", outGlow);

        // cm16_provider_side_w / side_e + glow (analog stamping gateway sides with small brass directional chevron toward -Z!)
        BufferedImage sideW = img(), sideWGlow = img();
        paintProviderAnalogFace(sideW, sideWGlow, "left");
        savePng("cm16_provider_side_w.png", sideW);
        savePng("cm16_provider_side_w_glow.png", sideWGlow);
        savePng("cm16_provider_side.png", sideW);
        savePng("cm16_provider_side_glow.png", sideWGlow);

        BufferedImage sideE = img(), sideEGlow = img();
        paintProviderAnalogFace(sideE, sideEGlow, "right");
        savePng("cm16_provider_side_e.png", sideE);
        savePng("cm16_provider_side_e_glow.png", sideEGlow);

        // cm16_provider_back.png (dark copper & bronze backplate with gear & rivets)
        BufferedImage back = img();
        fillDarkMetal(back, 0, 0, 15, 15, COPPER);
        frame(back, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        fillDarkMetal(back, 3, 3, 12, 12, SLATE);
        frame(back, 3, 3, 12, 12, BRASS[4], IRON[0], BRASS[5], IRON[0]);
        DarkOccult16.gearIcon(back, 8, 8, 3, BRASS);
        bolt(back, 2, 2, BRASS); bolt(back, 13, 2, BRASS);
        bolt(back, 2, 13, BRASS); bolt(back, 13, 13, BRASS);
        savePng("cm16_provider_back.png", back);

        // Blockstate (exact 7 output variants!)
        String bs = """
                {
                  "variants": {
                    "output=all":   {"model": "golem_logix:block/pattern_provider_16px"},
                    "output=north": {"model": "golem_logix:block/pattern_provider_16px_directional"},
                    "output=east":  {"model": "golem_logix:block/pattern_provider_16px_directional", "y": 90},
                    "output=south": {"model": "golem_logix:block/pattern_provider_16px_directional", "y": 180},
                    "output=west":  {"model": "golem_logix:block/pattern_provider_16px_directional", "y": 270},
                    "output=up":    {"model": "golem_logix:block/pattern_provider_16px_directional", "x": 270},
                    "output=down":  {"model": "golem_logix:block/pattern_provider_16px_directional", "x": 90}
                  }
                }
                """;
        writeJson(BS_DIR.resolve("pattern_provider_16px.json"), bs);
        writeParentItemModel("pattern_provider_16px");
        writeItemDef("pattern_provider_16px");

        // Omnidirectional cube model (analog punch-card stamping gateway on all 4 vertical faces + vent top/bottom)
        Map<String, String> allTex = new LinkedHashMap<>();
        allTex.put("particle", "golem_logix:block/cm16_provider_all");
        allTex.put("face", "golem_logix:block/cm16_provider_all");
        allTex.put("glow", "golem_logix:block/cm16_provider_all_glow");
        allTex.put("top", "golem_logix:block/cm16_provider_top");
        List<Element> allEls = new ArrayList<>();
        allEls.add(new Element(0, 0, 0, 16, 16, 16).sides("face", "face", "face", "face", "top", "top"));
        allEls.add(new Element(-0.04, -0.04, -0.04, 16.04, 16.04, 16.04).noShade()
                .faceGlow("north", "glow", new double[]{0, 0, 16, 16})
                .faceGlow("south", "glow", new double[]{0, 0, 16, 16})
                .faceGlow("east", "glow", new double[]{0, 0, 16, 16})
                .faceGlow("west", "glow", new double[]{0, 0, 16, 16}));
        writeJson(BLOCK_MODEL_DIR.resolve("pattern_provider_16px.json"),
                buildModelJson("minecraft:cutout", null, allTex, allEls));

        // Directional stepped recessed stamping nozzle model (output faces -Z north)
        Map<String, String> dirTex = new LinkedHashMap<>();
        dirTex.put("particle", "golem_logix:block/cm16_provider_all");
        dirTex.put("out", "golem_logix:block/cm16_provider_out");
        dirTex.put("out_glow", "golem_logix:block/cm16_provider_out_glow");
        dirTex.put("side_w", "golem_logix:block/cm16_provider_side_w");
        dirTex.put("side_w_glow", "golem_logix:block/cm16_provider_side_w_glow");
        dirTex.put("side_e", "golem_logix:block/cm16_provider_side_e");
        dirTex.put("side_e_glow", "golem_logix:block/cm16_provider_side_e_glow");
        dirTex.put("top_dir", "golem_logix:block/cm16_provider_top_dir");
        dirTex.put("top", "golem_logix:block/cm16_provider_top");
        dirTex.put("back", "golem_logix:block/cm16_provider_back");
        dirTex.put("bronze", "golem_logix:block/cm16_bronze");
        dirTex.put("brass", "golem_logix:block/cm16_aged_brass");
        dirTex.put("copper", "golem_logix:block/j16_copper");
        dirTex.put("iron", "golem_logix:block/j16_iron");

        List<Element> dirEls = new ArrayList<>();
        // 1. Main rear gateway housing [0,0,3]..[16,16,16]
        dirEls.add(new Element(0, 0, 3, 16, 16, 16)
                .face("north", "bronze")
                .face("south", "back", new double[]{0, 0, 16, 16})
                .face("east", "side_e", new double[]{0, 0, 16, 16})
                .face("west", "side_w", new double[]{0, 0, 16, 16})
                .face("up", "top_dir", new double[]{0, 0, 16, 16})
                .face("down", "top", new double[]{0, 0, 16, 16}));
        // Side analog glow overlays (cyan glyph bar + colorful status pins!)
        dirEls.add(new Element(-0.04, 0, 3, 16.04, 16, 16).noShade()
                .faceGlow("east", "side_e_glow", new double[]{0, 0, 16, 16})
                .faceGlow("west", "side_w_glow", new double[]{0, 0, 16, 16}));
        // 2. Stepped copper & bronze shoulder collar [1,1,1]..[15,15,3]
        dirEls.add(new Element(1, 1, 1, 15, 15, 3)
                .face("north", "bronze")
                .face("east", "copper").face("west", "copper")
                .face("up", "copper").face("down", "copper"));
        // 3. Hollow stepped aged-brass directional nozzle lip [2,2,0]..[14,14,1] framing recessed 8x8 throat!
        dirEls.add(new Element(2, 12, 0, 14, 14, 1).sides("brass", null, "brass", "brass", "brass", "iron"));
        dirEls.add(new Element(2, 2, 0, 14, 4, 1).sides("brass", null, "brass", "brass", "iron", "brass"));
        dirEls.add(new Element(2, 4, 0, 4, 12, 1).sides("brass", null, "iron", "brass", null, null));
        dirEls.add(new Element(12, 4, 0, 14, 12, 1).sides("brass", null, "brass", "iron", null, null));
        // 4. Recessed glowing cyan stamping discharge face seated inside throat at z=0.98
        dirEls.add(new Element(4, 4, 0.98, 12, 12, 1.02)
                .face("north", "out", new double[]{2, 2, 14, 14}));
        dirEls.add(new Element(4, 4, 0.92, 12, 12, 0.96).noShade()
                .faceGlow("north", "out_glow", new double[]{2, 2, 14, 14}));

        writeJson(BLOCK_MODEL_DIR.resolve("pattern_provider_16px_directional.json"),
                buildModelJson("minecraft:cutout", null, dirTex, dirEls));
    }

    // =========================================================================
    // 3. CRYO CALCULATOR 16PX (REVISED R1: Dark Cast-Iron, Bronze, Walnut)
    // =========================================================================

    static void generateCryoCalculator() throws Exception {
        // calc16_plinth.png
        BufferedImage plinth = img();
        fillDarkMetal(plinth, 0, 0, 15, 15, IRON);
        frame(plinth, 0, 0, 15, 15, IRON[4], IRON[0], IRON[5], IRON[0]);
        rect(plinth, 0, 13, 15, 13, BRONZE[4]);
        rect(plinth, 0, 14, 15, 14, COPPER[3]);
        rect(plinth, 0, 15, 15, 15, IRON[0]);
        px(plinth, 0, 13, BRASS[5]);
        px(plinth, 15, 13, BRONZE[1]);
        px(plinth, 3, 14, BRASS[4]);
        px(plinth, 12, 14, BRASS[4]);
        savePng("calc16_plinth.png", plinth);

        // calc16_roof_top.png
        BufferedImage roofTop = img();
        fillWalnut(roofTop, 1, 1, 14, 14);
        frame(roofTop, 0, 0, 15, 15, BRONZE[4], BRONZE[0], BRASS[6], BRONZE[0]);
        frame(roofTop, 1, 1, 14, 14, WALNUT[0], WALNUT[4], WALNUT[0], WALNUT[4]);
        px(roofTop, 2, 2, BRASS[5]); px(roofTop, 13, 2, BRASS[4]);
        px(roofTop, 2, 13, BRASS[4]); px(roofTop, 13, 13, BRASS[3]);
        frame(roofTop, 6, 6, 9, 9, COPPER[4], COPPER[0], BRASS[5], COPPER[0]);
        rect(roofTop, 7, 7, 8, 8, CYAN[3]);
        px(roofTop, 7, 7, CYAN[5]);
        savePng("calc16_roof_top.png", roofTop);

        // calc16_roof_side.png
        BufferedImage roofSide = img();
        fillWalnut(roofSide, 0, 0, 15, 15);
        rect(roofSide, 0, 0, 15, 0, BRONZE[4]);
        rect(roofSide, 0, 1, 15, 1, WALNUT[2]);
        rect(roofSide, 0, 2, 15, 2, BRONZE[1]);
        px(roofSide, 0, 0, BRASS[5]);
        px(roofSide, 1, 1, BRASS[4]);
        px(roofSide, 14, 1, BRASS[4]);
        px(roofSide, 7, 1, COPPER[4]);
        px(roofSide, 8, 1, COPPER[3]);
        savePng("calc16_roof_side.png", roofSide);

        // calc16_pillar.png (dark bronze & cast-iron corner mullions with 1px aged-brass highlight edge)
        BufferedImage pillar = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean left = (x & 1) == 0;
                int c = left ? BRONZE[4] : BRONZE[1];
                if (y == 3 || y == 12) c = left ? BRASS[5] : BRONZE[0];
                if (y == 4 || y == 11) c = IRON[1];
                px(pillar, x, y, c);
            }
        }
        savePng("calc16_pillar.png", pillar);

        // calc16_glass.png (crisp 16x16 cyan-tinted transparent glass)
        BufferedImage glass = img();
        for (int x = 2; x <= 13; x++) {
            px(glass, x, 3, CYAN[3]);
            px(glass, x, 12, CYAN[1]);
        }
        for (int y = 3; y <= 12; y++) {
            px(glass, 2, y, CYAN[3]);
            px(glass, 13, y, CYAN[1]);
        }
        px(glass, 2, 3, CYAN[6]);
        px(glass, 3, 3, CYAN[5]);
        px(glass, 2, 4, CYAN[5]);
        px(glass, 13, 12, CYAN[0]);
        px(glass, 4, 5, CYAN[6]);
        px(glass, 5, 4, CYAN[4]);
        px(glass, 10, 10, CYAN[4]);
        px(glass, 11, 9, SNOW[3]);
        savePng("calc16_glass.png", glass);

        // calc16_core_idle, active, active_glow
        BufferedImage coreIdle = img();
        BufferedImage coreActive = img();
        BufferedImage coreGlow = img();
        fillDarkMetal(coreIdle, 0, 0, 15, 15, IRON);
        fillDarkMetal(coreActive, 0, 0, 15, 15, IRON);
        frame(coreIdle, 5, 3, 10, 12, BRONZE[3], IRON[0], BRONZE[4], IRON[0]);
        frame(coreActive, 5, 3, 10, 12, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        for (int y = 4; y <= 11; y++) {
            boolean bright = (y % 2 == 0);
            px(coreIdle, 6, y, bright ? CYAN[1] : VIOLET[1]);
            px(coreIdle, 9, y, bright ? VIOLET[1] : CYAN[1]);
            px(coreActive, 6, y, bright ? CYAN[5] : VIOLET[4]);
            px(coreActive, 9, y, bright ? VIOLET[4] : CYAN[5]);
            px(coreGlow, 6, y, bright ? CYAN[5] : VIOLET[4]);
            px(coreGlow, 9, y, bright ? VIOLET[4] : CYAN[5]);
        }
        rect(coreIdle, 7, 7, 8, 8, CYAN[2]);
        rect(coreActive, 7, 7, 8, 8, CYAN[5]);
        rect(coreGlow, 7, 7, 8, 8, CYAN[6]);
        savePng("calc16_core_idle.png", coreIdle);
        savePng("calc16_core_active.png", coreActive);
        savePng("calc16_core_active_glow.png", coreGlow);

        // calc16_drum.png (dark bronze/aged-brass drum with cast-iron abacus ticks)
        BufferedImage drum = img();
        for (int y = 0; y < 16; y += 2) {
            for (int x = 0; x < 16; x++) {
                boolean tick = (x & 1) == 1;
                px(drum, x, y,     tick ? IRON[0] : BRASS[4]);
                px(drum, x, y + 1, tick ? BRONZE[0] : BRONZE[2]);
            }
        }
        savePng("calc16_drum.png", drum);

        // Blockstate & Models
        String bs = """
                {
                  "variants": {
                    "active=false": {"model": "golem_logix:block/cryo_calculator_16px"},
                    "active=true":  {"model": "golem_logix:block/cryo_calculator_16px_active"}
                  }
                }
                """;
        writeJson(BS_DIR.resolve("cryo_calculator_16px.json"), bs);
        writeItemDef("cryo_calculator_16px");

        List<Element> idleEls = buildCryoCalcElements(false);
        List<Element> activeEls = buildCryoCalcElements(true);

        writeJson(BLOCK_MODEL_DIR.resolve("cryo_calculator_16px.json"),
                buildModelJson("minecraft:cutout", null, cryoCalcTextures(false), idleEls));
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_calculator_16px_active.json"),
                buildModelJson("minecraft:cutout", null, cryoCalcTextures(true), activeEls));

        // Item model: clean dark occult arithmometer + visible counting rollers & dark-copper gears (no chibi voxel snowman!)
        Map<String, String> itemTex = new LinkedHashMap<>(cryoCalcTextures(true));
        itemTex.put("drum", "golem_logix:block/calc16_drum");
        itemTex.put("copper", "golem_logix:block/j16_copper");
        List<Element> itemEls = new ArrayList<>(activeEls);
        for (int rz : new int[]{2, 12}) {
            itemEls.add(new Element(5, 5, rz, 11, 7, rz + 2).all("drum"));
            itemEls.add(new Element(5, 9, rz, 11, 11, rz + 2).all("drum"));
        }
        for (int gx : new int[]{2, 13}) {
            itemEls.add(new Element(gx, 4, 5, gx + 1, 8, 9).all("copper"));
            itemEls.add(new Element(gx, 8, 8, gx + 1, 12, 12).all("copper"));
        }
        writeJson(ITEM_MODEL_DIR.resolve("cryo_calculator_16px.json"),
                buildModelJson("minecraft:cutout", null, itemTex, itemEls));
    }

    static Map<String, String> cryoCalcTextures(boolean active) {
        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", "golem_logix:block/calc16_roof_top");
        tex.put("plinth", "golem_logix:block/calc16_plinth");
        tex.put("roof_top", "golem_logix:block/calc16_roof_top");
        tex.put("roof_side", "golem_logix:block/calc16_roof_side");
        tex.put("pillar", "golem_logix:block/calc16_pillar");
        tex.put("glass", "golem_logix:block/calc16_glass");
        tex.put("core", active ? "golem_logix:block/calc16_core_active" : "golem_logix:block/calc16_core_idle");
        if (active) {
            tex.put("core_glow", "golem_logix:block/calc16_core_active_glow");
        }
        tex.put("iron", "golem_logix:block/j16_iron");
        return tex;
    }

    static List<Element> buildCryoCalcElements(boolean active) {
        List<Element> els = new ArrayList<>();
        els.add(new Element(0, 0, 0, 16, 3, 16).sides("plinth", "plinth", "plinth", "plinth", "iron", "iron"));
        els.add(new Element(0, 13, 0, 16, 16, 16).sides("roof_side", "roof_side", "roof_side", "roof_side", "roof_top", "iron"));
        els.add(new Element(0, 3, 0, 2, 13, 2).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new Element(14, 3, 0, 16, 13, 2).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new Element(0, 3, 14, 2, 13, 16).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new Element(14, 3, 14, 16, 13, 16).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new Element(5, 3, 5, 11, 13, 11).sides("core", "core", "core", "core", null, null));
        if (active) {
            double[] coreUv = {5, 3, 11, 13};
            els.add(new Element(4.96, 3, 4.96, 11.04, 13, 11.04).noShade()
                    .faceGlow("north", "core_glow", coreUv)
                    .faceGlow("south", "core_glow", coreUv)
                    .faceGlow("east", "core_glow", coreUv)
                    .faceGlow("west", "core_glow", coreUv));
        }
        double[] glassUv = {2, 3, 14, 13};
        els.add(new Element(2, 3, 1, 14, 13, 1).face("north", "glass", glassUv).face("south", "glass", glassUv));
        els.add(new Element(2, 3, 15, 14, 13, 15).face("north", "glass", glassUv).face("south", "glass", glassUv));
        els.add(new Element(1, 3, 2, 1, 13, 14).face("west", "glass", glassUv).face("east", "glass", glassUv));
        els.add(new Element(15, 3, 2, 15, 13, 14).face("west", "glass", glassUv).face("east", "glass", glassUv));
        return els;
    }

    // =========================================================================
    // 4. COOLING COPROCESSOR 16PX (<= 16 cuboids dark iron & aged-brass chamber)
    // =========================================================================

    static void generateCoolingCoprocessor() throws Exception {
        // cm16_cop_plinth.png + glow (y=0..4 dark iron/bronze base with glowing cryo vent slits)
        BufferedImage plinth = img();
        BufferedImage plinthGlow = img();
        fillDarkMetal(plinth, 0, 0, 15, 15, IRON);
        frame(plinth, 0, 12, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        // Glowing cyan intake vents at rows 13..14
        rect(plinth, 3, 13, 5, 14, CYAN[4]);
        rect(plinth, 10, 13, 12, 14, CYAN[4]);
        px(plinth, 4, 13, CYAN[6]); px(plinth, 11, 13, CYAN[6]);
        rect(plinthGlow, 3, 13, 5, 14, CYAN[5]);
        rect(plinthGlow, 10, 13, 12, 14, CYAN[5]);
        bolt(plinth, 1, 14, BRASS); bolt(plinth, 14, 14, BRASS);
        savePng("cm16_cop_plinth.png", plinth);
        savePng("cm16_cop_plinth_glow.png", plinthGlow);

        // cm16_cop_top.png + glow (upper dark walnut & bronze deck with octagonal cyan rune inlay)
        BufferedImage top = img();
        BufferedImage topGlow = img();
        fillWalnut(top, 0, 0, 15, 15);
        frame(top, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[6], BRONZE[0]);
        frame(top, 1, 1, 14, 14, WALNUT[0], WALNUT[4], WALNUT[0], WALNUT[4]);
        // Glowing cyan rune near front (-Z = top of UV y=2..6, x=6..10) where operator golem glances!
        frame(top, 5, 2, 10, 6, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        rect(top, 6, 3, 9, 5, IRON[0]);
        DarkOccult16.runeGlyph(top, 5, 2, 0, CYAN);
        DarkOccult16.runeGlyph(topGlow, 5, 2, 0, CYAN);
        bolt(top, 2, 2, BRASS); bolt(top, 13, 2, BRASS);
        bolt(top, 2, 13, BRASS); bolt(top, 13, 13, BRASS);
        savePng("cm16_cop_top.png", top);
        savePng("cm16_cop_top_glow.png", topGlow);

        // cm16_cop_bellows.png (stitched slate-leather & bronze bellows pleat)
        BufferedImage bellows = img();
        fillDarkMetal(bellows, 0, 0, 15, 15, SLATE);
        frame(bellows, 0, 0, 15, 15, BRONZE[4], SLATE[0], BRASS[5], SLATE[0]);
        for (int x = 2; x <= 13; x += 3) {
            px(bellows, x, 1, BRASS[4]);
            px(bellows, x, 14, BRASS[3]);
        }
        savePng("cm16_cop_bellows.png", bellows);

        // cm16_cop_glass.png (16x16 frosted cyan cutout window for y=4..12)
        BufferedImage glass = img();
        for (int x = 2; x <= 13; x++) {
            px(glass, x, 4, CYAN[3]);
            px(glass, x, 11, CYAN[1]);
        }
        for (int y = 4; y <= 11; y++) {
            px(glass, 2, y, CYAN[3]);
            px(glass, 13, y, CYAN[1]);
        }
        px(glass, 2, 4, CYAN[6]); px(glass, 3, 4, CYAN[4]); px(glass, 2, 5, CYAN[4]);
        px(glass, 4, 6, SNOW[4]); px(glass, 5, 5, CYAN[5]);
        px(glass, 10, 9, CYAN[4]); px(glass, 11, 8, SNOW[3]);
        savePng("cm16_cop_glass.png", glass);

        writeFacingBlockstate("cooling_coprocessor_16px");
        writeItemDef("cooling_coprocessor_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", "golem_logix:block/cm16_cop_top");
        tex.put("plinth", "golem_logix:block/cm16_cop_plinth");
        tex.put("plinth_glow", "golem_logix:block/cm16_cop_plinth_glow");
        tex.put("top", "golem_logix:block/cm16_cop_top");
        tex.put("top_glow", "golem_logix:block/cm16_cop_top_glow");
        tex.put("glass", "golem_logix:block/cm16_cop_glass");
        tex.put("iron", "golem_logix:block/j16_iron");
        tex.put("bronze", "golem_logix:block/cm16_bronze");
        tex.put("brass", "golem_logix:block/cm16_aged_brass");
        tex.put("walnut", "golem_logix:block/j16_walnut");

        // Strictly <= 16 clean integer-voxel cuboids!
        List<Element> els = new ArrayList<>();
        // 1. Cast-iron & bronze base plinth [0,0,0]..[16,4,16] + glow overlay
        els.add(new Element(0, 0, 0, 16, 4, 16).sides("plinth", "plinth", "plinth", "plinth", "iron", "iron"));
        els.add(new Element(-0.04, 0, -0.04, 16.04, 4, 16.04).noShade()
                .faceGlow("north", "plinth_glow", new double[]{0, 12, 16, 16})
                .faceGlow("south", "plinth_glow", new double[]{0, 12, 16, 16})
                .faceGlow("east", "plinth_glow", new double[]{0, 12, 16, 16})
                .faceGlow("west", "plinth_glow", new double[]{0, 12, 16, 16}));
        // 2-5. Four 2x8x2 dark iron & bronze corner columns [y=4..12]
        els.add(new Element(0, 4, 0, 2, 12, 2).all("iron"));
        els.add(new Element(14, 4, 0, 16, 12, 2).all("iron"));
        els.add(new Element(0, 4, 14, 2, 12, 16).all("iron"));
        els.add(new Element(14, 4, 14, 16, 12, 16).all("iron"));
        // 6-8. Three frosted glass cryo windows (north, south, east - leaving west x=1 open for bellows plunger clamp!)
        double[] gUv = {2, 4, 14, 12};
        els.add(new Element(2, 4, 1, 14, 12, 1).face("north", "glass", gUv).face("south", "glass", gUv));
        els.add(new Element(2, 4, 15, 14, 12, 15).face("north", "glass", gUv).face("south", "glass", gUv));
        els.add(new Element(15, 4, 2, 15, 12, 14).face("east", "glass", gUv).face("west", "glass", gUv));
        // 9. Enclosed upper walnut & bronze deck [0,12,0]..[16,14,16] + deck rune glow
        els.add(new Element(0, 12, 0, 16, 14, 16).sides("bronze", "bronze", "bronze", "bronze", "top", "iron"));
        els.add(new Element(0, 14.04, 0, 16, 14.04, 16).noShade()
                .faceGlow("up", "top_glow", new double[]{0, 0, 16, 16}));
        // 10-11. Twin fulcrum A-frame bronze/brass stanchions supporting walking beam at (8, 17, 8)
        els.add(new Element(7, 14, 6, 9, 17, 7).all("bronze"));
        els.add(new Element(7, 14, 9, 9, 17, 10).all("bronze"));
        // 12. Fulcrum pivot axle pin
        els.add(new Element(7, 16, 7, 9, 18, 9).all("brass"));

        writeJson(BLOCK_MODEL_DIR.resolve("cooling_coprocessor_16px.json"),
                buildModelJson("minecraft:cutout", null, tex, els));

        // Item model: add static 4 bellows pleats + walking beam so inventory icon reads unmistakably!
        Map<String, String> itemTex = new LinkedHashMap<>(tex);
        itemTex.put("bellows", "golem_logix:block/cm16_cop_bellows");
        List<Element> itemEls = new ArrayList<>(els);
        for (int by : new int[]{5, 7, 9, 11}) {
            itemEls.add(new Element(2, by, 2, 14, by + 1, 14).all("bellows"));
        }
        itemEls.add(new Element(1, 16, 7, 12, 17, 9).all("brass"));
        itemEls.add(new Element(11, 16, 5, 12, 17, 11).all("walnut"));
        itemEls.add(new Element(1, 11, 7, 2, 16, 9).all("bronze"));
        writeJson(ITEM_MODEL_DIR.resolve("cooling_coprocessor_16px.json"),
                buildModelJson("minecraft:cutout", TALL_DISPLAY, itemTex, itemEls));
    }

    // =========================================================================
    // 5. SCHEMATIC CONCENTRATOR 16PX (3D Octagonal Brass Bezel + Recessed Slot)
    // =========================================================================

    static void generateSchematicConcentrator() throws Exception {
        // cm16_conc_front.png + glow: dark walnut housing + deep obsidian-teal recessed optical well centered at
        // texture (7.5, 6.7) == block (8.0, 9.3), surrounded by glowing cryo-cyan indicator pips (NO flat teal square!)
        BufferedImage front = img();
        BufferedImage frontGlow = img();
        fillWalnut(front, 0, 0, 15, 15);
        frame(front, 0, 0, 15, 15, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        // Subtle inner shadow frame behind corner pillars & canopy
        frame(front, 1, 1, 14, 14, WALNUT[0], WALNUT[1], WALNUT[0], WALNUT[1]);
        // Corner brass cabinet studs
        px(front, 2, 2, BRASS[5]); px(front, 13, 2, BRASS[4]);
        px(front, 2, 13, BRASS[4]); px(front, 13, 13, BRASS[3]);

        // Deep dark obsidian-teal optical well behind 3D octagonal bezel (center x=7.5, y=6.7 -> block x=8.0, y=9.3)
        for (int y = 2; y <= 11; y++) {
            for (int x = 3; x <= 12; x++) {
                double dx = x - 7.5;
                double dy = y - 6.7;
                double d = Math.hypot(dx, dy);
                if (d <= 4.8) {
                    if (d > 3.6) {
                        // Aged-brass backing ring behind 3D bezel with subtle dark bezel shadow
                        px(front, x, y, (dx + dy < 0) ? BRASS[4] : BRONZE[2]);
                    } else if (d > 3.0) {
                        // Deep cast-iron optical rim shadow
                        px(front, x, y, IRON[0]);
                    } else {
                        // Deep dark obsidian-teal optical recess (lets additive holo rings & crystal cabochon POP!)
                        int col;
                        if (d < 1.3) {
                            col = 0x0A242B;
                        } else if (d < 2.2) {
                            col = 0x071A21;
                        } else {
                            col = 0x051218;
                        }
                        px(front, x, y, col);
                    }
                }
            }
        }
        // Subtle specular lens depth glint in upper-left of obsidian well (stays dark enough not to wash out crystal)
        px(front, 6, 5, 0x103842);

        // 8 crisp glowing cryo-cyan indicator pips nestled cleanly in the brass ring channel (r ~ 3.6..4.0)
        // between the outer 3D octagonal brass bezel (r=4.0..4.7) and inner iron collar (r=2.7..3.2)!
        int[][] pips = {
                {6, 3}, {9, 3},
                {4, 5}, {11, 5},
                {4, 8}, {11, 8},
                {6, 10}, {9, 10}
        };
        for (int[] pip : pips) {
            px(front, pip[0], pip[1], CYAN[5]);
            px(frontGlow, pip[0], pip[1], CYAN[5]);
        }

        // Recessed dark horizontal punch-card slot backing (x=5..10, y=13..14 -> block y=1..3, framed by 3D brass lips!)
        rect(front, 4, 12, 11, 14, BRONZE[2]);
        rect(front, 5, 13, 10, 14, 0x080A0D);
        DarkOccult16.hline(front, 5, 10, 12, BRASS[4]);
        savePng("cm16_conc_front.png", front);
        savePng("cm16_conc_front_glow.png", frontGlow);

        // cm16_conc_crystal.png: luminous faceted icy cryo-crystal cabochon sprite for ConcentratorRenderer (16x16)
        BufferedImage crys = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = (x - 7.5) / 7.5;
                double dy = (y - 7.5) / 7.5;
                double d = Math.hypot(dx, dy);
                // Crisp faceted diamond/octagon gem shading with bright top-left specular gleam
                double facet = (Math.abs(dx) + Math.abs(dy)) * 0.55 + d * 0.45;
                int c;
                if (d < 0.24 || (x >= 5 && x <= 7 && y >= 5 && y <= 7)) {
                    c = 0xF4FFFF;
                } else if (facet < 0.48) {
                    c = (dx + dy < 0.15) ? 0xCCF9FF : 0x98EEFA;
                } else if (facet < 0.76) {
                    c = (dx + dy < 0.1) ? 0x6BE0F2 : 0x3AC2DC;
                } else if (facet < 1.02) {
                    c = 0x2098B8;
                } else {
                    c = 0x14708C;
                }
                px(crys, x, y, c);
            }
        }
        // Crisp white-cyan upper-left cabochon specular glint
        px(crys, 5, 5, 0xFFFFFF); px(crys, 6, 5, 0xFFFFFF); px(crys, 5, 6, 0xFFFFFF);
        px(crys, 7, 7, 0xE8FFFF); px(crys, 8, 7, 0xD4FCFF);
        savePng("cm16_conc_crystal.png", crys);

        // cm16_conc_side.png
        BufferedImage side = img();
        fillWalnut(side, 0, 0, 15, 15);
        frame(side, 0, 0, 15, 15, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        fillDarkMetal(side, 3, 3, 12, 12, IRON);
        frame(side, 3, 3, 12, 12, BRONZE[3], IRON[0], BRASS[4], IRON[0]);
        DarkOccult16.gearIcon(side, 8, 8, 4, BRASS);
        bolt(side, 2, 2, BRASS); bolt(side, 13, 2, BRASS);
        bolt(side, 2, 13, BRASS); bolt(side, 13, 13, BRASS);
        savePng("cm16_conc_side.png", side);

        // cm16_conc_top.png
        BufferedImage top = img();
        fillDarkMetal(top, 0, 0, 15, 15, COPPER);
        frame(top, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        fillWalnut(top, 3, 3, 12, 12);
        frame(top, 3, 3, 12, 12, BRONZE[4], WALNUT[0], BRASS[5], WALNUT[0]);
        rect(top, 6, 6, 9, 9, IRON[1]);
        rect(top, 7, 7, 8, 8, CYAN[4]);
        px(top, 2, 12, WEATHERED[2]); px(top, 12, 2, WEATHERED[2]);
        savePng("cm16_conc_top.png", top);

        writeFacingBlockstate("schematic_concentrator_16px");
        writeParentItemModel("schematic_concentrator_16px");
        writeItemDef("schematic_concentrator_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", "golem_logix:block/cm16_conc_front");
        tex.put("front", "golem_logix:block/cm16_conc_front");
        tex.put("front_glow", "golem_logix:block/cm16_conc_front_glow");
        tex.put("side", "golem_logix:block/cm16_conc_side");
        tex.put("top", "golem_logix:block/cm16_conc_top");
        tex.put("iron", "golem_logix:block/j16_iron");
        tex.put("bronze", "golem_logix:block/cm16_bronze");
        tex.put("brass", "golem_logix:block/cm16_aged_brass");
        tex.put("copper", "golem_logix:block/j16_copper");
        tex.put("frost", "golem_logix:block/j16_frost_glow");

        List<Element> els = new ArrayList<>();
        // Heavy cast-iron & dark-copper base [0,0,0]..[16,1,16]
        els.add(new Element(0, 0, 0, 16, 1, 16).sides("copper", "copper", "copper", "copper", "iron", "iron"));
        // Recessed main magic-lantern body [1,1,1]..[15,14,15] (front at z=1 aligns cleanly with ConcentratorRenderer!)
        els.add(new Element(1, 1, 1, 15, 14, 15).sides("front", "iron", "side", "side", null, null));
        els.add(new Element(1, 1, 0.96, 15, 14, 1).noShade()
                .faceGlow("north", "front_glow", new double[]{1, 2, 15, 15}));

        // Four corner pillars with glowing cyan cryo tubes (y=8..12) capped by aged-brass collars
        int[][] corners = {{0, 0}, {14, 0}, {0, 14}, {14, 14}};
        for (int[] c : corners) {
            int cx = c[0], cz = c[1];
            els.add(new Element(cx, 1, cz, cx + 2, 7, cz + 2).all("copper"));
            els.add(new Element(cx, 7, cz, cx + 2, 8, cz + 2).all("brass"));
            els.add(new Element(cx, 8, cz, cx + 2, 12, cz + 2).noShade()
                    .faceGlow("north", "frost", new double[]{0, 0, 2, 4})
                    .faceGlow("south", "frost", new double[]{0, 0, 2, 4})
                    .faceGlow("east", "frost", new double[]{0, 0, 2, 4})
                    .faceGlow("west", "frost", new double[]{0, 0, 2, 4}));
            els.add(new Element(cx, 12, cz, cx + 2, 14, cz + 2).all("brass"));
        }

        // Full enclosed top canopy/roof (y=14..16)
        els.add(new Element(0, 14, 0, 16, 15, 16).sides("bronze", "bronze", "bronze", "bronze", "top", "iron"));
        els.add(new Element(2, 15, 2, 14, 16, 14).sides("copper", "copper", "copper", "copper", "top", null));

        // 3D Octagonal Aged-Brass Fresnel Lens Bezel centered at (8.0, 9.3) matching [32x32] & ConcentratorRenderer!
        // Cardinal bars (z=0.24..1.02)
        els.add(new Element(5.9, 13.3, 0.24, 10.1, 14.0, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(5.9, 4.6, 0.24, 10.1, 5.3, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(3.3, 7.2, 0.24, 4.0, 11.4, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(12.0, 7.2, 0.24, 12.7, 11.4, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        // Diagonal 45-deg bars (z=0.30..1.02 so cardinal & diagonal bars NEVER z-fight!)
        els.add(new Element(5.9, 13.3, 0.30, 10.1, 14.0, 1.02).rotate(8.0, 9.3, 0.66, "z", 45)
                .sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(5.9, 13.3, 0.30, 10.1, 14.0, 1.02).rotate(8.0, 9.3, 0.66, "z", -45)
                .sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(5.9, 4.6, 0.30, 10.1, 5.3, 1.02).rotate(8.0, 9.3, 0.66, "z", 45)
                .sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(5.9, 4.6, 0.30, 10.1, 5.3, 1.02).rotate(8.0, 9.3, 0.66, "z", -45)
                .sides("brass", null, "brass", "brass", "brass", "brass"));
        // 4 cardinal aged-brass bezel mounting lugs (z=0.16..1.02)
        els.add(new Element(7.4, 13.2, 0.16, 8.6, 14.1, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(7.4, 4.5, 0.16, 8.6, 5.4, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(3.2, 8.7, 0.16, 4.1, 9.9, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(11.9, 8.7, 0.16, 12.8, 9.9, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));

        // Inner recessed stepped cast-iron Fresnel collar around the obsidian well (cardinal z=0.72, diag z=0.76)
        els.add(new Element(6.7, 12.0, 0.72, 9.3, 12.5, 1.02).sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(6.7, 6.1, 0.72, 9.3, 6.6, 1.02).sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(4.8, 8.0, 0.72, 5.3, 10.6, 1.02).sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(10.7, 8.0, 0.72, 11.2, 10.6, 1.02).sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(6.7, 12.0, 0.76, 9.3, 12.5, 1.02).rotate(8.0, 9.3, 0.89, "z", 45)
                .sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(6.7, 12.0, 0.76, 9.3, 12.5, 1.02).rotate(8.0, 9.3, 0.89, "z", -45)
                .sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(6.7, 6.1, 0.76, 9.3, 6.6, 1.02).rotate(8.0, 9.3, 0.89, "z", 45)
                .sides("iron", null, "iron", "iron", "iron", "iron"));
        els.add(new Element(6.7, 6.1, 0.76, 9.3, 6.6, 1.02).rotate(8.0, 9.3, 0.89, "z", -45)
                .sides("iron", null, "iron", "iron", "iron", "iron"));

        // 3D Recessed Aged-Brass Punch-Card Ejection Slot between the two levers (matching [32x32]!)
        els.add(new Element(4.5, 1.25, 0.24, 11.5, 1.85, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(4.5, 2.95, 0.24, 11.5, 3.55, 1.02).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(4.5, 1.85, 0.28, 5.15, 2.95, 1.02).sides("brass", null, "brass", "brass", null, null));
        els.add(new Element(10.85, 1.85, 0.28, 11.5, 2.95, 1.02).sides("brass", null, "brass", "brass", null, null));
        // Deep dark recessed slot throat [____]
        els.add(new Element(5.15, 1.85, 0.80, 10.85, 2.95, 1.02).face("north", "iron"));
        // 4 crisp aged-brass feed guide teeth along lower slot lip
        for (double tx : new double[]{5.6, 6.9, 8.6, 9.9}) {
            els.add(new Element(tx, 1.85, 0.44, tx + 0.5, 2.15, 0.78).sides("brass", null, "brass", "brass", "brass", null));
        }

        writeJson(BLOCK_MODEL_DIR.resolve("schematic_concentrator_16px.json"),
                buildModelJson("minecraft:cutout", FRONT_DISPLAY, tex, els));
    }

    // =========================================================================
    // 6. RECIPE MONITOR 16PX (Riveted Brass Porthole + Animated Cosmos Vortex)
    // =========================================================================

    static void generateRecipeMonitor() throws Exception {
        // cm16_mon_front.png + glow: warm dark copper/bronze cabinet, top frost icicles,
        // round riveted aged-brass porthole bezel with left/right/top clasps & glowing cyan rim pips!
        BufferedImage front = img();
        BufferedImage frontGlow = img();
        fillDarkMetal(front, 0, 0, 15, 15, COPPER);
        frame(front, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        // Subtle walnut/copper recessed cabinet body
        fillWalnut(front, 1, 1, 14, 14);
        frame(front, 1, 1, 14, 14, COPPER[4], BRONZE[0], COPPER[5], IRON[0]);

        // Subtle hanging frost snow & icicles along the top copper edge (matching [32x32]!)
        int[] icicleLen = {1, 2, 1, 0, 1, 1, 0, 0, 0, 0, 1, 2, 1, 2, 1, 0};
        for (int x = 0; x < 16; x++) {
            int len = icicleLen[x];
            for (int y = 0; y < len; y++) {
                int c = (y == 0) ? SNOW[4] : ((y == len - 1) ? CYAN[5] : SNOW[2]);
                px(front, x, y, c);
            }
        }
        // Corner brass studs
        px(front, 1, 14, BRASS[5]); px(front, 14, 14, BRASS[4]);

        // Round riveted aged-brass porthole bezel centered at (7.5, 8.0)
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5;
                double dy = y - 8.0;
                double d = Math.hypot(dx, dy);
                if (d <= 4.95) {
                    // Clean circular cutout opening for the recessed animated cosmos vortex!
                    clearPx(front, x, y);
                } else if (d <= 5.55) {
                    // Dark bevel inner rim with subtle cyan highlight on diagonals
                    px(front, x, y, IRON[0]);
                } else if (d <= 7.05) {
                    // Round aged-brass riveted porthole ring (top-left lit)
                    int bCol;
                    if (dx + dy < -3.0) bCol = BRASS[6];
                    else if (dx + dy < 1.5) bCol = BRASS[5];
                    else if (dx + dy < 4.5) bCol = BRASS[4];
                    else bCol = BRONZE[3];
                    px(front, x, y, bCol);
                }
            }
        }
        // Cyan glowing rim pips tucked neatly along the inner circular bezel (matching [32x32]!)
        int[][] rimPips = {
                {5, 3}, {10, 3},
                {3, 5}, {12, 5},
                {3, 11}, {12, 11},
                {5, 13}, {10, 13}
        };
        for (int[] rp : rimPips) {
            px(front, rp[0], rp[1], CYAN[5]);
            px(frontGlow, rp[0], rp[1], CYAN[5]);
        }
        // Subtle aged-brass rivets on the porthole bezel ring
        px(front, 4, 3, BRASS[2]); px(front, 11, 3, BRASS[2]);
        px(front, 4, 13, BRASS[2]); px(front, 11, 13, BRASS[2]);
        // Left & right aged-brass clasps (9 o'clock & 3 o'clock)
        rect(front, 0, 6, 2, 10, BRASS[5]);
        DarkOccult16.hline(front, 0, 2, 6, BRASS[6]);
        DarkOccult16.hline(front, 0, 2, 10, BRONZE[1]);
        DarkOccult16.vline(front, 2, 6, 10, IRON[0]);
        rect(front, 13, 6, 15, 10, BRASS[4]);
        DarkOccult16.hline(front, 13, 15, 6, BRASS[5]);
        DarkOccult16.hline(front, 13, 15, 10, BRONZE[1]);
        DarkOccult16.vline(front, 13, 6, 10, IRON[0]);
        // Top aged-brass clasp (12 o'clock)
        rect(front, 6, 1, 9, 2, BRASS[5]);
        DarkOccult16.hline(front, 6, 9, 1, BRASS[6]);
        px(front, 7, 2, BRONZE[2]); px(front, 8, 2, BRONZE[2]);
        // Bottom clasp with tiny occult violet indicator
        rect(front, 6, 14, 9, 15, BRASS[4]);
        px(front, 7, 15, VIOLET[5]); px(front, 8, 15, VIOLET[4]);
        px(frontGlow, 7, 15, VIOLET[5]);
        savePng("cm16_mon_front.png", front);
        savePng("cm16_mon_front_glow.png", frontGlow);

        // cm16_mon_vortex.png + .mcmeta: TRUE 16x16-per-frame 24-frame animated deep-cosmos starry nebula!
        final int frames = 24;
        BufferedImage vortex = DarkOccult16.img(16, 16 * frames);
        // Deterministic star catalog orbiting smoothly & twinkling in exact phase with the 24-frame loop
        double[][] stars = {
                {2.6, 0.3, 1.0, 0.0},
                {3.8, 1.8, 1.0, 1.2},
                {4.9, 3.1, 1.0, 2.5},
                {5.8, 4.6, 1.0, 3.8},
                {3.2, 5.4, 2.0, 0.7},
                {6.3, 0.9, 1.0, 4.9},
                {4.4, 2.4, 2.0, 2.1},
                {5.3, 5.9, 1.0, 5.4},
                {2.2, 3.9, 2.0, 1.6},
                {6.6, 3.6, 1.0, 3.1}
        };
        for (int f = 0; f < frames; f++) {
            double phase = (2.0 * Math.PI * f) / frames;
            int yOff = f * 16;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    double dx = x - 7.5;
                    double dy = y - 7.5;
                    double r = Math.hypot(dx, dy);
                    double ang = Math.atan2(dy, dx);

                    // Deep dark-cosmos space base (#090814 -> #110E24)
                    double bgR = 9.0, bgG = 8.0, bgB = 20.0;

                    // Dual logarithmic spiral arms (arm 1 = luminous cryo-cyan, arm 2 = royal violet)
                    double twist = r * 0.68;
                    double aCyan   = Math.cos(2.0 * (ang + twist - phase));
                    double aViolet = Math.cos(2.0 * (ang + twist - phase) + Math.PI);

                    // Smooth radial envelope peaking in mid-arms, fading cleanly to dark space at edges
                    double radialEnv = Math.exp(-Math.pow((r - 3.6) / 3.4, 2.0));
                    double cyanArm   = Math.pow(Math.max(0.0, aCyan * 0.5 + 0.5), 2.3) * radialEnv;
                    double violetArm = Math.pow(Math.max(0.0, aViolet * 0.5 + 0.5), 2.0) * radialEnv;
                    // Subtle outer dark violet nebula wisp
                    double outerGlow = Math.exp(-Math.pow((r - 5.2) / 2.6, 2.0)) * (0.28 + 0.22 * Math.sin(ang * 2.0 - phase + r * 0.5));

                    // Luminous pulsing white-cyan-violet galactic core
                    double corePulse = 0.88 + 0.12 * Math.sin(phase * 2.0);
                    double core = Math.exp(-(r * r) / 4.2) * corePulse;

                    double rr = bgR + cyanArm * 38.0 + violetArm * 116.0 + outerGlow * 46.0 + core * 225.0;
                    double gg = bgG + cyanArm * 212.0 + violetArm * 54.0 + outerGlow * 22.0 + core * 238.0;
                    double bb = bgB + cyanArm * 226.0 + violetArm * 224.0 + outerGlow * 102.0 + core * 255.0;

                    // Add twinkling white stars orbiting smoothly along the spiral
                    for (double[] st : stars) {
                        double sr = st[0];
                        double sAng = st[1] + phase; // exact 2*PI revolution over 24 frames -> 100% seamless loop!
                        double sx = 7.5 + sr * Math.cos(sAng);
                        double sy = 7.5 + sr * Math.sin(sAng);
                        double dist = Math.hypot(x - sx, y - sy);
                        if (dist < 0.95) {
                            double twinkle = 0.45 + 0.55 * Math.sin(phase * st[2] + st[3]);
                            double starW = (1.0 - dist / 0.95) * twinkle;
                            rr += starW * 245.0;
                            gg += starW * 250.0;
                            bb += starW * 255.0;
                        }
                    }

                    int ri = Math.max(0, Math.min(255, (int) Math.round(rr)));
                    int gi = Math.max(0, Math.min(255, (int) Math.round(gg)));
                    int bi = Math.max(0, Math.min(255, (int) Math.round(bb)));
                    px(vortex, x, yOff + y, (ri << 16) | (gi << 8) | bi);
                }
            }
        }
        saveAnimPng("cm16_mon_vortex.png", vortex, frames, 2, true);

        // cm16_mon_side.png
        BufferedImage side = img();
        fillDarkMetal(side, 0, 0, 15, 15, COPPER);
        frame(side, 0, 0, 15, 15, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        fillWalnut(side, 2, 2, 13, 13);
        frame(side, 2, 2, 13, 13, WALNUT[0], WALNUT[4], WALNUT[0], WALNUT[4]);
        // Horizontal bronze band + tiny status pips
        rect(side, 1, 7, 14, 8, BRONZE[3]);
        px(side, 4, 7, VIOLET[4]); px(side, 11, 7, CYAN[4]);
        bolt(side, 2, 2, BRASS); bolt(side, 13, 2, BRASS);
        bolt(side, 2, 13, BRASS); bolt(side, 13, 13, BRASS);
        savePng("cm16_mon_side.png", side);

        // cm16_mon_back.png
        BufferedImage back = img();
        fillDarkMetal(back, 0, 0, 15, 15, IRON);
        frame(back, 0, 0, 15, 15, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        // Ventilation louver slats
        for (int r : new int[]{3, 6, 9, 12}) {
            rect(back, 3, r, 12, r, IRON[3]);
            rect(back, 3, r + 1, 12, r + 1, IRON[0]);
        }
        savePng("cm16_mon_back.png", back);

        // cm16_mon_top.png + cm16_mon_deck.png (roof platform for LampGolem at y=16.4)
        BufferedImage top = img();
        fillDarkMetal(top, 0, 0, 15, 15, COPPER);
        frame(top, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        fillDarkMetal(top, 3, 3, 12, 12, IRON);
        savePng("cm16_mon_top.png", top);

        BufferedImage deck = img();
        fillWalnut(deck, 0, 0, 15, 15);
        frame(deck, 0, 0, 15, 15, BRASS[4], BRONZE[0], BRASS[6], BRONZE[0]);
        DarkOccult16.runeGlyph(deck, 5, 5, 2, VIOLET);
        savePng("cm16_mon_deck.png", deck);

        writeFacingBlockstate("recipe_monitor_16px");
        writeParentItemModel("recipe_monitor_16px");
        writeItemDef("recipe_monitor_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", "golem_logix:block/cm16_mon_side");
        tex.put("front", "golem_logix:block/cm16_mon_front");
        tex.put("front_glow", "golem_logix:block/cm16_mon_front_glow");
        tex.put("side", "golem_logix:block/cm16_mon_side");
        tex.put("back", "golem_logix:block/cm16_mon_back");
        tex.put("top", "golem_logix:block/cm16_mon_top");
        tex.put("bottom", "golem_logix:block/j16_iron");
        tex.put("portal", "golem_logix:block/cm16_mon_vortex");
        tex.put("bronze", "golem_logix:block/cm16_bronze");
        tex.put("brass", "golem_logix:block/cm16_aged_brass");
        tex.put("deck", "golem_logix:block/cm16_mon_deck");
        tex.put("gauge", "golem_logix:block/cm16_gauge");

        List<Element> els = new ArrayList<>();
        // Enclosed casing [0,0,0]..[16,16,16]
        els.add(new Element(0, 0, 0, 16, 16, 16).sides("front", "back", "side", "side", "top", "bottom"));
        // Glowing cyan porthole rim pips overlay at z=-0.03
        els.add(new Element(0, 0, -0.03, 16, 16, 0).noShade()
                .faceGlow("north", "front_glow", new double[]{0, 0, 16, 16}));
        // Recessed full-bright animated cosmos vortex at z=1.2 (behind round cutout porthole & orbiting punch cards at z=0.9!)
        els.add(new Element(2.8, 2.8, 1.2, 13.2, 13.2, 1.2).noShade()
                .faceGlow("north", "portal", new double[]{0, 0, 16, 16}));
        // Inner aged-brass porthole barrel walls (z=0.04..1.2)
        els.add(new Element(2.8, 2.8, 0.04, 3.0, 13.2, 1.2).face("east", "brass"));
        els.add(new Element(13.0, 2.8, 0.04, 13.2, 13.2, 1.2).face("west", "brass"));
        els.add(new Element(2.8, 13.0, 0.04, 13.2, 13.2, 1.2).face("down", "brass"));
        els.add(new Element(2.8, 2.8, 0.04, 13.2, 3.0, 1.2).face("up", "brass"));
        // 3D Aged-Brass Porthole Clasps (left, right, top - crisp integer-voxel relief matching [32x32]!)
        els.add(new Element(0, 6, -0.45, 2, 10, 0).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(14, 6, -0.45, 16, 10, 0).sides("brass", null, "brass", "brass", "brass", "brass"));
        els.add(new Element(6, 13, -0.35, 10, 15, 0).sides("brass", null, "brass", "brass", "brass", "brass"));
        // Roof deck [3,16,3]..[13,16.4,13] matching LampGolem y=16.4
        els.add(new Element(3, 16, 3, 13, 16.4, 13)
                .face("north", "brass").face("south", "brass").face("east", "brass").face("west", "brass")
                .face("up", "deck", new double[]{0, 0, 16, 16}));
        // Twin front roof gauges
        els.add(new Element(1, 16, 2, 4, 18, 3)
                .face("north", "gauge", new double[]{0, 0, 16, 16})
                .face("south", "brass").face("east", "brass").face("west", "brass").face("up", "brass"));
        els.add(new Element(12, 16, 2, 15, 18, 3)
                .face("north", "gauge", new double[]{0, 0, 16, 16})
                .face("south", "brass").face("east", "brass").face("west", "brass").face("up", "brass"));

        writeJson(BLOCK_MODEL_DIR.resolve("recipe_monitor_16px.json"),
                buildModelJson("minecraft:cutout", FRONT_DISPLAY, tex, els));
    }

    // =========================================================================
    // 7. MANA SATURATOR 16PX + SATURATOR PART 16PX (REVISED R1: Dark Occult)
    // =========================================================================

    static void generateManaSaturator() throws Exception {
        // sat16_iron.png: heavy dark cast-iron plate
        BufferedImage iron = img();
        fillDarkMetal(iron, 0, 0, 15, 15, IRON);
        for (int x = 1; x < 15; x++) {
            px(iron, x, 7, IRON[0]);
            px(iron, x, 8, IRON[3]);
        }
        frame(iron, 0, 0, 15, 15, IRON[4], IRON[0], IRON[5], IRON[0]);
        bolt(iron, 2, 2, IRON); bolt(iron, 13, 2, IRON);
        bolt(iron, 2, 13, IRON); bolt(iron, 13, 13, IRON);
        savePng("sat16_iron.png", iron);

        // cm16_sat_bronze.png: heavy moody dark bronze for beams & pillars (replaces bright yellow brass!)
        BufferedImage bronze = img();
        fillDarkMetal(bronze, 0, 0, 15, 15, BRONZE);
        frame(bronze, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[5], BRONZE[0]);
        for (int i = 2; i <= 13; i++) {
            px(bronze, i, 2, BRONZE[1]); px(bronze, 2, i, BRONZE[1]);
            px(bronze, i, 13, BRONZE[4]); px(bronze, 13, i, BRONZE[4]);
        }
        bolt(bronze, 3, 3, BRASS); bolt(bronze, 12, 3, BRASS);
        bolt(bronze, 3, 12, BRASS); bolt(bronze, 12, 12, BRASS);
        savePng("cm16_sat_bronze.png", bronze);

        // sat16_brass.png: darkened muted aged brass (subtle highlights only!)
        BufferedImage brass = img();
        fillDarkMetal(brass, 0, 0, 15, 15, BRASS);
        frame(brass, 0, 0, 15, 15, BRASS[4], BRASS[0], BRASS[6], BRASS[0]);
        for (int i = 2; i <= 13; i++) {
            px(brass, i, 2, BRASS[1]); px(brass, 2, i, BRASS[1]);
            px(brass, i, 13, BRASS[4]); px(brass, 13, i, BRASS[4]);
        }
        bolt(brass, 3, 3, BRASS); bolt(brass, 12, 3, BRASS);
        bolt(brass, 3, 12, BRASS); bolt(brass, 12, 12, BRASS);
        savePng("sat16_brass.png", brass);

        // sat16_copper.png: deep dark cut copper with subtle weathered patina
        BufferedImage copper = img();
        fillDarkMetal(copper, 0, 0, 15, 15, COPPER);
        frame(copper, 0, 0, 15, 15, COPPER[4], COPPER[0], COPPER[5], IRON[0]);
        for (int i = 1; i < 15; i++) {
            px(copper, i, 7, COPPER[1]); px(copper, i, 8, COPPER[4]);
            px(copper, 7, i, COPPER[1]); px(copper, 8, i, COPPER[4]);
        }
        px(copper, 8, 8, COPPER[5]);
        px(copper, 6, 6, WEATHERED[2]);
        px(copper, 9, 13, WEATHERED[1]);
        px(copper, 2, 12, WEATHERED[2]);
        savePng("sat16_copper.png", copper);

        // sat16_walnut.png: deep oiled dark walnut deck
        savePng("sat16_walnut.png", DarkOccult16.walnutPlanks());

        // sat16_rune_left/right.png & _glow.png: distinct glowing violet-purple occult runes (hourglass left, triple-cross right)
        savePng("sat16_rune_left.png", makeSatRuneTablet(false, true));
        savePng("sat16_rune_left_glow.png", makeSatRuneTablet(true, true));
        savePng("sat16_rune_right.png", makeSatRuneTablet(false, false));
        savePng("sat16_rune_right_glow.png", makeSatRuneTablet(true, false));
        // Keep legacy sat16_rune names synced to left rune
        savePng("sat16_rune.png", makeSatRuneTablet(false, true));
        savePng("sat16_rune_glow.png", makeSatRuneTablet(true, true));

        // sat16_frieze.png & sat16_frieze_glow.png: top header beam glowing violet rune frieze & aged-brass relief
        savePng("sat16_frieze.png", makeSatFrieze(false));
        savePng("sat16_frieze_glow.png", makeSatFrieze(true));

        // sat16_porthole.png & sat16_porthole_glow.png: lower center forge glowing cyan porthole & aged-brass bezel
        savePng("sat16_porthole.png", makeSatPorthole(false));
        savePng("sat16_porthole_glow.png", makeSatPorthole(true));

        // sat16_glass.png: smooth translucent glowing cryo-cyan mana glass + vertical specular sheen (no checkerboard!)
        BufferedImage glass = img();
        DarkOccult16.rectAlpha(glass, 1, 1, 14, 14, CYAN[3], 72);
        for (int i = 0; i < 16; i++) {
            DarkOccult16.pxAlpha(glass, i, 0, CYAN[5], 190);
            DarkOccult16.pxAlpha(glass, 0, i, CYAN[5], 190);
            DarkOccult16.pxAlpha(glass, i, 15, CYAN[1], 185);
            DarkOccult16.pxAlpha(glass, 15, i, CYAN[1], 185);
        }
        // Crisp vertical specular sheen streaks along glass column
        for (int y = 1; y <= 14; y++) {
            DarkOccult16.pxAlpha(glass, 2, y, SNOW[4], (y >= 2 && y <= 12) ? 195 : 145);
            DarkOccult16.pxAlpha(glass, 3, y, CYAN[6], (y >= 2 && y <= 11) ? 135 : 95);
            DarkOccult16.pxAlpha(glass, 11, y, CYAN[5], (y >= 3 && y <= 13) ? 105 : 75);
        }
        DarkOccult16.pxAlpha(glass, 1, 1, SNOW[4], 220);
        DarkOccult16.pxAlpha(glass, 2, 1, SNOW[4], 220);
        DarkOccult16.pxAlpha(glass, 1, 2, CYAN[6], 200);
        savePng("sat16_glass.png", glass);

        // sat16_liquid.png: smooth glowing cryo-cyan mana column fill with vertical luminous sheen (NO checkerboard!)
        BufferedImage liq = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int col;
                if (x == 0 || x == 15) {
                    col = CYAN[2];
                } else if (x == 1 || x == 14) {
                    col = CYAN[3];
                } else if (x == 3 || x == 4) {
                    col = (y % 5 == 1) ? CYAN[6] : CYAN[5];
                } else if (x == 5) {
                    col = CYAN[5];
                } else if (x == 10) {
                    col = (y % 6 == 3) ? CYAN[5] : CYAN[4];
                } else {
                    col = ((y == 1 || y == 7 || y == 13) && x >= 2 && x <= 13) ? CYAN[5] : CYAN[4];
                }
                px(liq, x, y, col);
            }
        }
        // Subtle luminous top meniscus sheen
        for (int x = 2; x <= 13; x++) {
            px(liq, x, 0, (x >= 3 && x <= 6) ? CYAN[6] : CYAN[5]);
        }
        savePng("sat16_liquid.png", liq);

        // sat16_vent.png
        BufferedImage vent = img();
        rect(vent, 0, 0, 15, 15, IRON[0]);
        frame(vent, 0, 0, 15, 15, BRONZE[4], BRONZE[0], BRASS[5], IRON[0]);
        for (int r : new int[]{3, 6, 9, 12}) {
            rect(vent, 2, r, 13, r, IRON[3]);
            rect(vent, 2, r + 1, 13, r + 1, IRON[1]);
            px(vent, 2, r, IRON[4]);
        }
        savePng("sat16_vent.png", vent);

        // sat16_crystal_glow.png
        BufferedImage crys = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int sum = x + y;
                int c;
                if (sum < 7) c = CYAN[6];
                else if (sum < 13) c = (((x / 2 + y / 2) & 1) == 0) ? CYAN[4] : CYAN[3];
                else if (sum < 21) c = (((x / 2 + y / 2) & 1) == 0) ? VIOLET[4] : VIOLET[5];
                else c = (((x / 2 + y / 2) & 1) == 0) ? VIOLET[2] : VIOLET[3];
                px(crys, x, y, c);
            }
        }
        frame(crys, 0, 0, 15, 15, CYAN[6], VIOLET[1], CYAN[6], VIOLET[0]);
        for (int i = 2; i < 14; i++) {
            px(crys, i, 15 - i, CYAN[6]);
        }
        savePng("sat16_crystal_glow.png", crys);

        // sat16_anvil_top.png
        BufferedImage anvilTop = img();
        fillDarkMetal(anvilTop, 0, 0, 15, 15, IRON);
        for (int y = 3; y <= 12; y++) {
            for (int x = 3; x <= 12; x++) {
                px(anvilTop, x, y, (((x / 2 + y / 2) & 1) == 0) ? IRON[4] : IRON[3]);
            }
        }
        frame(anvilTop, 0, 0, 15, 15, IRON[5], IRON[0], IRON[6], IRON[0]);
        rect(anvilTop, 1, 2, 2, 3, BRONZE[4]); rect(anvilTop, 13, 2, 14, 3, BRONZE[4]);
        rect(anvilTop, 1, 12, 2, 13, BRONZE[3]); rect(anvilTop, 13, 12, 14, 13, BRONZE[3]);
        rect(anvilTop, 7, 6, 8, 9, VIOLET[3]);
        rect(anvilTop, 6, 7, 9, 8, CYAN[3]);
        rect(anvilTop, 7, 7, 8, 8, CYAN[5]);
        savePng("sat16_anvil_top.png", anvilTop);

        // sat16_anvil_waist.png & glow
        savePng("sat16_anvil_waist.png", makeSatAnvilWaist(false));
        savePng("sat16_anvil_waist_glow.png", makeSatAnvilWaist(true));

        // sat16_curtain.png: Victorian theater velvet pleated drapery (#1D050A .. #7A1B2E) + golden-brass lower tassel fringe
        savePng("sat16_curtain.png", makeSatTheaterCurtain());

        // sat16_curtain_valance.png: Victorian theater draped pelmet/valance + aged-brass rod & scalloped gold tassel hem
        savePng("sat16_curtain_valance.png", makeSatTheaterValance());

        // Blockstates & Unformed Anvil Model (darkened!)
        String bs = """
                {
                  "variants": {
                    "facing=north,formed=false": {"model": "golem_logix:block/mana_saturator_16px"},
                    "facing=north,formed=true":  {"model": "golem_logix:block/mana_saturator_16px"},
                    "facing=east,formed=false":  {"model": "golem_logix:block/mana_saturator_16px", "y": 90},
                    "facing=east,formed=true":   {"model": "golem_logix:block/mana_saturator_16px", "y": 90},
                    "facing=south,formed=false": {"model": "golem_logix:block/mana_saturator_16px", "y": 180},
                    "facing=south,formed=true":  {"model": "golem_logix:block/mana_saturator_16px", "y": 180},
                    "facing=west,formed=false":  {"model": "golem_logix:block/mana_saturator_16px", "y": 270},
                    "facing=west,formed=true":   {"model": "golem_logix:block/mana_saturator_16px", "y": 270}
                  }
                }
                """;
        writeJson(BS_DIR.resolve("mana_saturator_16px.json"), bs);
        writeJson(BS_DIR.resolve("saturator_part_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/mana_saturator_16px\"}\n  }\n}\n");
        writeParentItemModel("mana_saturator_16px");
        writeItemDef("mana_saturator_16px");

        Map<String, String> anvilTex = new LinkedHashMap<>();
        anvilTex.put("particle", "golem_logix:block/sat16_iron");
        anvilTex.put("copper", "golem_logix:block/sat16_copper");
        anvilTex.put("bronze", "golem_logix:block/cm16_sat_bronze");
        anvilTex.put("brass", "golem_logix:block/sat16_brass");
        anvilTex.put("iron", "golem_logix:block/sat16_iron");
        anvilTex.put("anvil_top", "golem_logix:block/sat16_anvil_top");
        anvilTex.put("waist", "golem_logix:block/sat16_anvil_waist");
        anvilTex.put("waist_glow", "golem_logix:block/sat16_anvil_waist_glow");

        List<Element> anvilEls = new ArrayList<>();
        anvilEls.add(new Element(1, 0, 3, 15, 2, 13).sides("copper", "copper", "copper", "copper", "copper", "iron"));
        anvilEls.add(new Element(2, 2, 4, 14, 4, 12).all("bronze"));
        anvilEls.add(new Element(4, 4, 5, 12, 9, 11).sides("waist", "waist", "waist", "waist", "iron", "iron"));
        anvilEls.add(new Element(3.96, 4, 4.96, 12.04, 9, 11.04).noShade()
                .faceGlow("north", "waist_glow", new double[]{4, 6, 12, 11})
                .faceGlow("south", "waist_glow", new double[]{4, 6, 12, 11})
                .faceGlow("east", "waist_glow", new double[]{5, 6, 11, 11})
                .faceGlow("west", "waist_glow", new double[]{5, 6, 11, 11}));
        anvilEls.add(new Element(2, 9, 3, 14, 11, 13).all("bronze"));
        anvilEls.add(new Element(0, 11, 2, 16, 15, 14).sides("iron", "iron", "iron", "iron", "anvil_top", "iron"));

        writeJson(BLOCK_MODEL_DIR.resolve("mana_saturator_16px.json"),
                buildModelJson("minecraft:cutout", FRONT_DISPLAY, anvilTex, anvilEls));
    }

    static BufferedImage makeSatRuneTablet(boolean glowOnly, boolean isLeftHourglass) {
        BufferedImage im = img();
        if (!glowOnly) {
            fillDarkMetal(im, 0, 0, 15, 15, IRON);
            // Aged-brass & bronze carved outer tablet frame (u=2..13 visible on wing face)
            frame(im, 2, 0, 13, 15, BRASS[5], BRONZE[0], BRASS[6], BRONZE[0]);
            for (int y = 1; y <= 14; y++) {
                for (int x = 3; x <= 12; x++) {
                    px(im, x, y, ((x + y) & 1) == 0 ? IRON[0] : IRON[1]);
                }
            }
            // Subtle engraved diamond border & corner aged-brass rivets
            px(im, 3, 1, BRASS[5]); px(im, 12, 1, BRASS[5]);
            px(im, 3, 14, BRASS[4]); px(im, 12, 14, BRASS[4]);
            px(im, 4, 7, IRON[2]); px(im, 11, 7, IRON[2]);
            px(im, 4, 8, IRON[2]); px(im, 11, 8, IRON[2]);
        }
        int vGlow = glowOnly ? VIOLET[6] : VIOLET[5];
        int vHi   = glowOnly ? VIOLET[5] : VIOLET[4];
        int vMid  = glowOnly ? VIOLET[4] : VIOLET[3];
        int vHalo = VIOLET[2];

        if (isLeftHourglass) {
            // Left pillar: glowing violet-purple hourglass occult sigil (matching [32x32]!)
            if (!glowOnly) {
                rect(im, 5, 3, 10, 12, vHalo);
                rect(im, 4, 2, 11, 2, vHalo);
                rect(im, 4, 13, 11, 13, vHalo);
            }
            // Top & bottom horizontal bars of hourglass
            rect(im, 4, 2, 11, 2, vHi);
            px(im, 7, 2, vGlow); px(im, 8, 2, vGlow);
            rect(im, 4, 13, 11, 13, vHi);
            px(im, 7, 13, vGlow); px(im, 8, 13, vGlow);
            // Diagonal hourglass strokes converging to glowing center waist
            px(im, 4, 3, vMid); px(im, 11, 3, vMid);
            px(im, 5, 4, vHi);  px(im, 10, 4, vHi);
            px(im, 6, 5, vHi);  px(im, 9, 5, vHi);
            px(im, 6, 6, vHi);  px(im, 9, 6, vHi);
            rect(im, 7, 6, 8, 9, vGlow); // blazing hourglass nexus
            px(im, 6, 9, vHi);  px(im, 9, 9, vHi);
            px(im, 6, 10, vHi); px(im, 9, 10, vHi);
            px(im, 5, 11, vHi); px(im, 10, 11, vHi);
            px(im, 4, 12, vMid); px(im, 11, 12, vMid);
            // Subtle upper & lower rune center sparks inside hourglass bowls
            px(im, 7, 4, vMid); px(im, 8, 4, vMid);
            px(im, 7, 11, vMid); px(im, 8, 11, vMid);
        } else {
            // Right pillar: glowing violet-purple triple-cross occult sigil (matching [32x32]!)
            if (!glowOnly) {
                rect(im, 6, 2, 9, 13, vHalo);
                rect(im, 4, 7, 11, 8, vHalo);
            }
            // Central vertical occult staff
            rect(im, 7, 2, 8, 13, vHi);
            px(im, 7, 2, vGlow); px(im, 8, 2, vGlow);
            px(im, 7, 13, vGlow); px(im, 8, 13, vGlow);
            // Upper crossbar (y=4)
            rect(im, 5, 4, 10, 4, vHi);
            px(im, 7, 4, vGlow); px(im, 8, 4, vGlow);
            // Middle wide crossbar (y=7..8)
            rect(im, 4, 7, 11, 8, vHi);
            px(im, 4, 7, vMid); px(im, 11, 8, vMid);
            rect(im, 7, 7, 8, 8, vGlow);
            // Lower crossbar (y=11)
            rect(im, 5, 11, 10, 11, vHi);
            px(im, 7, 11, vGlow); px(im, 8, 11, vGlow);
            // Short vertical serif ticks on middle crossbar ends
            px(im, 4, 6, vMid); px(im, 11, 6, vMid);
            px(im, 4, 9, vMid); px(im, 11, 9, vMid);
        }
        return im;
    }

    static BufferedImage makeSatFrieze(boolean glowOnly) {
        BufferedImage im = img();
        if (!glowOnly) {
            fillDarkMetal(im, 0, 0, 15, 15, IRON);
            // Aged-brass top & bottom relief moldings
            rect(im, 0, 0, 15, 1, BRASS[4]);
            DarkOccult16.hline(im, 0, 15, 0, BRASS[6]);
            rect(im, 0, 14, 15, 15, BRASS[3]);
            DarkOccult16.hline(im, 0, 15, 15, BRONZE[0]);
            // End brass brackets
            rect(im, 0, 2, 0, 13, BRASS[5]);
            rect(im, 15, 2, 15, 13, BRASS[2]);
            rect(im, 1, 2, 14, 13, IRON[0]);
            // Subtle aged-brass dividers between the 3 frieze runes
            DarkOccult16.vline(im, 5, 3, 12, BRONZE[3]);
            DarkOccult16.vline(im, 10, 3, 12, BRONZE[3]);
        }
        int vGlow = glowOnly ? VIOLET[6] : VIOLET[5];
        int vHi   = glowOnly ? VIOLET[5] : VIOLET[4];
        int vMid  = glowOnly ? VIOLET[4] : VIOLET[3];
        // Rune 1 (x=1..4): diamond-eye sigil
        px(im, 2, 4, vHi); px(im, 3, 4, vHi);
        px(im, 1, 7, vMid); px(im, 2, 6, vGlow); px(im, 3, 6, vGlow); px(im, 4, 7, vMid);
        px(im, 2, 9, vHi); px(im, 3, 9, vHi);
        px(im, 2, 11, vMid); px(im, 3, 11, vMid);
        // Rune 2 (x=6..9): central occult hourglass/star
        px(im, 6, 4, vHi); px(im, 9, 4, vHi);
        px(im, 7, 5, vHi); px(im, 8, 5, vHi);
        rect(im, 7, 6, 8, 9, vGlow);
        px(im, 6, 7, vMid); px(im, 9, 7, vMid);
        px(im, 6, 8, vMid); px(im, 9, 8, vMid);
        px(im, 7, 10, vHi); px(im, 8, 10, vHi);
        px(im, 6, 11, vHi); px(im, 9, 11, vHi);
        // Rune 3 (x=11..14): triple-bar glyph
        rect(im, 12, 4, 13, 11, vHi);
        px(im, 11, 5, vMid); px(im, 14, 5, vMid);
        px(im, 11, 7, vGlow); px(im, 12, 7, vGlow); px(im, 13, 7, vGlow); px(im, 14, 7, vGlow);
        px(im, 11, 10, vMid); px(im, 14, 10, vMid);
        return im;
    }

    static BufferedImage makeSatPorthole(boolean glowOnly) {
        BufferedImage im = img();
        if (!glowOnly) {
            fillDarkMetal(im, 0, 0, 15, 15, BRONZE);
            frame(im, 0, 0, 15, 15, BRASS[4], BRONZE[0], BRASS[6], IRON[0]);
            bolt(im, 1, 1, BRASS); bolt(im, 14, 1, BRASS);
            bolt(im, 1, 14, BRASS); bolt(im, 14, 14, BRASS);
        }
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (!glowOnly) {
                    if (d <= 7.2 && d > 5.1) {
                        int shade = (x + y < 13) ? BRASS[6] : ((x + y < 17) ? BRASS[4] : BRONZE[2]);
                        px(im, x, y, shade);
                    } else if (d <= 5.1 && d > 4.2) {
                        px(im, x, y, IRON[0]);
                    }
                }
                if (d <= 4.3 && d > 2.9) {
                    px(im, x, y, glowOnly ? CYAN[5] : CYAN[4]);
                } else if (d <= 2.9 && d > 1.7) {
                    px(im, x, y, glowOnly ? CYAN[4] : CYAN[2]);
                } else if (d <= 1.7) {
                    px(im, x, y, glowOnly ? CYAN[6] : CYAN[5]);
                }
            }
        }
        // Specular lens glint on upper-left of glowing cyan porthole
        px(im, 5, 5, CYAN[6]);
        px(im, 6, 5, CYAN[6]);
        px(im, 5, 6, CYAN[5]);
        return im;
    }

    static BufferedImage makeSatAnvilWaist(boolean glowOnly) {
        BufferedImage im = img();
        if (!glowOnly) {
            fillDarkMetal(im, 0, 0, 15, 15, IRON);
            rect(im, 0, 5, 15, 5, BRONZE[4]);
            rect(im, 0, 11, 15, 11, BRONZE[3]);
            rect(im, 0, 6, 15, 10, IRON[0]);
            frame(im, 0, 0, 15, 15, IRON[4], IRON[0], IRON[5], IRON[0]);
        }
        int cHi = glowOnly ? CYAN[6] : CYAN[5];
        int cMid = glowOnly ? CYAN[4] : CYAN[3];
        int vHi = glowOnly ? VIOLET[5] : VIOLET[4];
        rect(im, 7, 7, 8, 9, cHi);
        px(im, 6, 8, cMid); px(im, 9, 8, cMid);
        rect(im, 4, 7, 4, 9, vHi); rect(im, 11, 7, 11, 9, vHi);
        px(im, 5, 8, vHi); px(im, 10, 8, vHi);
        return im;
    }

    static BufferedImage makeSatTheaterCurtain() {
        BufferedImage im = img();
        // Rich Victorian theater burgundy-crimson velvet ramp (deep crease -> velvet highlight ridge)
        int[] velvet = {0x1D050A, 0x2A0810, 0x420E19, 0x5E1524, 0x7A1B2E, 0x96283E};
        // 4 sculpted vertical velvet pleats (4px period: deep crease, shadow slope, rich ridge, soft velvet highlight)
        int[] pleatIdx = {0, 2, 4, 3, 1, 2, 5, 3, 0, 2, 4, 3, 1, 2, 5, 3};
        for (int y = 0; y < 13; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = pleatIdx[x];
                // Top shadow tuck right beneath the pelmet/valance
                if (y == 0) {
                    idx = Math.max(0, idx - 2);
                } else if (y == 1) {
                    idx = Math.max(0, idx - 1);
                } else if (y == 12) {
                    // Subtle gather shadow just above golden hem braid
                    idx = Math.max(0, idx - 1);
                } else if (y >= 4 && y <= 9 && (x % 4 == 2) && ((y & 1) == 0)) {
                    // Soft plush velvet vertical sheen along ridge crests
                    idx = Math.min(velvet.length - 1, idx + 1);
                }
                px(im, x, y, velvet[idx]);
            }
        }
        // Ornate golden-brass embroidered trim & lower tassel fringe (rows 13..15)
        for (int x = 0; x < 16; x++) {
            boolean crest = (x % 4 == 2);
            boolean crease = (x % 4 == 0);
            // Row 13: woven aged-brass hem band
            px(im, x, 13, crest ? BRASS[6] : (crease ? BRASS[2] : BRASS[4]));
            // Row 14: braided fringe header with dark pleat notches
            px(im, x, 14, crease ? BRONZE[1] : (crest ? BRASS[5] : BRASS[3]));
            // Row 15: hanging golden-brass tassel tufts alternating with dark shadow gaps
            px(im, x, 15, ((x & 1) == 0) ? (crease ? BRONZE[0] : BRASS[5]) : velvet[0]);
        }
        return im;
    }

    static BufferedImage makeSatTheaterValance() {
        BufferedImage im = img();
        int[] velvet = {0x1D050A, 0x2A0810, 0x420E19, 0x5E1524, 0x7A1B2E, 0x96283E};
        // Row 0..1: Aged-brass theater curtain rod + dark bronze curtain rings
        for (int x = 0; x < 16; x++) {
            boolean ring = (x == 1 || x == 7 || x == 8 || x == 14);
            px(im, x, 0, ring ? BRASS[6] : BRASS[4]);
            px(im, x, 1, ring ? BRONZE[1] : BRASS[2]);
        }
        // Two scalloped velvet swags across x=0..7 and x=8..15 with cutout silhouette below!
        for (int x = 0; x < 16; x++) {
            double local = (x < 8) ? (x - 3.5) / 3.5 : (x - 11.5) / 3.5; // -1..+1 across each swag
            // Scallop sag: deeper in center of each swag (row 13), tucked higher at swag tie-points (row 8)
            int bottomY = (int) Math.round(13.2 - 4.4 * (local * local));
            for (int y = 2; y <= bottomY; y++) {
                if (y == bottomY) {
                    // Hanging golden-brass tassel fringe tip
                    px(im, x, y, ((x & 1) == 0) ? BRASS[5] : BRASS[3]);
                } else if (y == bottomY - 1) {
                    // Curved golden-brass swag braid border
                    px(im, x, y, (Math.abs(local) < 0.45) ? BRASS[6] : BRASS[4]);
                } else {
                    // Draped curved swag velvet folds radiating from tie-points
                    double fold = Math.sin((y - 2) * 1.15 - Math.abs(local) * 2.2);
                    int idx = (fold > 0.45) ? 5 : (fold > 0.05 ? 4 : (fold > -0.45 ? 3 : 1));
                    if (y == 2) idx = Math.max(0, idx - 2);
                    px(im, x, y, velvet[idx]);
                }
            }
        }
        // Aged-brass rosette tie-pins where the swags meet (x=0, x=7..8, x=15)
        px(im, 0, 5, BRASS[5]); px(im, 7, 5, BRASS[6]); px(im, 8, 5, BRASS[5]); px(im, 15, 5, BRASS[4]);
        px(im, 7, 6, BRASS[4]); px(im, 8, 6, BRASS[3]);
        return im;
    }

    // =========================================================================
    // 8. PUNCH CARD CATALOG 16PX (REVISED R1: Deep Walnut, Bronze, Tarnished Copper)
    // =========================================================================

    static void generatePunchCardCatalog() throws Exception {
        // cm16_cat_bronze.png: heavy dark bronze structural frame
        BufferedImage bronze = img();
        fillDarkMetal(bronze, 0, 0, 15, 15, BRONZE);
        frame(bronze, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[5], BRONZE[0]);
        bolt(bronze, 2, 2, BRASS); bolt(bronze, 13, 2, BRASS);
        bolt(bronze, 2, 13, BRASS); bolt(bronze, 13, 13, BRASS);
        savePng("cm16_cat_bronze.png", bronze);

        // cat16_iron.png
        savePng("cat16_iron.png", DarkOccult16.bevelPlate(IRON, false));

        // cat16_brass.png (muted aged brass)
        BufferedImage brass = img();
        fillDarkMetal(brass, 0, 0, 15, 15, BRASS);
        frame(brass, 0, 0, 15, 15, BRASS[4], BRASS[0], BRASS[6], BRASS[0]);
        bolt(brass, 2, 2, BRASS); bolt(brass, 13, 2, BRASS);
        bolt(brass, 2, 13, BRASS); bolt(brass, 13, 13, BRASS);
        savePng("cat16_brass.png", brass);

        // cat16_copper.png (deep tarnished copper with subtle verdigris patina)
        BufferedImage copper = img();
        fillDarkMetal(copper, 0, 0, 15, 15, COPPER);
        frame(copper, 0, 0, 15, 15, COPPER[4], COPPER[0], BRONZE[5], IRON[0]);
        for (int i = 1; i < 15; i++) {
            px(copper, i, 7, COPPER[1]); px(copper, i, 8, COPPER[4]);
            px(copper, 7, i, COPPER[1]); px(copper, 8, i, COPPER[4]);
        }
        px(copper, 3, 12, WEATHERED[2]);
        px(copper, 11, 3, WEATHERED[1]);
        px(copper, 12, 11, OXIDIZED[1]);
        savePng("cat16_copper.png", copper);

        // cat16_walnut.png (deep oiled walnut)
        savePng("cat16_walnut.png", DarkOccult16.walnutPlanks());

        // cat16_unformed_front.png
        BufferedImage uf = img();
        rect(uf, 0, 0, 15, 15, WALNUT[0]);
        frame(uf, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[6], IRON[0]);
        for (int y = 1; y <= 14; y++) {
            px(uf, 7, y, BRONZE[4]); px(uf, 8, y, BRONZE[1]);
        }
        for (int x = 1; x <= 14; x++) {
            px(uf, x, 7, BRONZE[4]); px(uf, x, 8, BRONZE[1]);
            px(uf, x, 1, BRONZE[2]); px(uf, x, 14, IRON[1]);
        }
        for (int[] d : new int[][]{{1, 2}, {9, 2}, {1, 9}, {9, 9}}) {
            int dx = d[0], dy = d[1];
            rect(uf, dx, dy, dx + 5, dy + 4, WALNUT[3]);
            frame(uf, dx, dy, dx + 5, dy + 4, BRONZE[4], WALNUT[0], BRASS[5], WALNUT[0]);
            px(uf, dx + 1, dy + 2, WALNUT[2]); px(uf, dx + 4, dy + 2, WALNUT[4]);
            // Antique cream index label + muted aged-brass pull
            px(uf, dx + 2, dy + 1, CREAM[3]); px(uf, dx + 3, dy + 1, CREAM[1]);
            px(uf, dx + 2, dy + 3, BRASS[5]); px(uf, dx + 3, dy + 3, BRASS[3]);
        }
        // Central glowing cyan index gem in cast-iron bezel
        px(uf, 6, 6, IRON[0]); px(uf, 9, 6, IRON[0]);
        px(uf, 6, 9, IRON[0]); px(uf, 9, 9, IRON[0]);
        px(uf, 7, 7, CYAN[6]); px(uf, 8, 7, CYAN[4]);
        px(uf, 7, 8, CYAN[3]); px(uf, 8, 8, CYAN[2]);
        savePng("cat16_unformed_front.png", uf);

        // cat16_side.png
        BufferedImage side = img();
        fillDarkMetal(side, 0, 0, 15, 15, COPPER);
        frame(side, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        frame(side, 2, 2, 13, 13, BRONZE[1], BRONZE[4], BRONZE[0], BRASS[5]);
        fillWalnut(side, 3, 3, 12, 12);
        for (int x = 3; x <= 12; x++) {
            px(side, x, 7, BRONZE[4]); px(side, x, 8, BRONZE[1]);
        }
        for (int[] c : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            px(side, c[0], c[1], BRASS[5]);
        }
        savePng("cat16_side.png", side);

        // cat16_top.png
        BufferedImage top = img();
        fillWalnut(top, 0, 0, 15, 15);
        frame(top, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[6], BRONZE[0]);
        frame(top, 1, 1, 14, 14, BRONZE[3], BRONZE[1], BRONZE[4], BRONZE[0]);
        frame(top, 2, 2, 13, 13, WALNUT[0], WALNUT[4], WALNUT[0], WALNUT[4]);
        frame(top, 6, 6, 9, 9, BRONZE[4], BRONZE[0], BRASS[5], BRONZE[0]);
        rect(top, 7, 7, 8, 8, COPPER[3]);
        px(top, 7, 7, COPPER[5]);
        savePng("cat16_top.png", top);

        // cat16_drawer.png (aligned 7x6 tiles at bottom-left 0..6, 10..15)
        BufferedImage dr = img();
        fillWalnut(dr, 0, 0, 15, 15);
        frame(dr, 0, 0, 15, 15, BRONZE[4], BRONZE[0], BRASS[5], BRONZE[0]);
        paintDarkDrawer7x6(dr, 0, 10);
        paintDarkDrawer7x6(dr, 8, 10);
        paintDarkDrawer7x6(dr, 0, 2);
        paintDarkDrawer7x6(dr, 8, 2);
        savePng("cat16_drawer.png", dr);

        // cat16_cards.png
        BufferedImage cards = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int c = ((x + y) & 1) == 0 ? COPPER[4] : COPPER[3];
                if (y % 5 == 0) c = COPPER[5];
                px(cards, x, y, c);
            }
        }
        for (int x = 0; x < 16; x++) {
            px(cards, x, 15, COPPER[1]);
            px(cards, x, 11, BRASS[4]);
        }
        for (int y = 0; y < 16; y++) {
            px(cards, 0, y, COPPER[5]);
            px(cards, 4, y, COPPER[2]);
        }
        int[][] holes = {
                {1, 12}, {3, 12}, {2, 13}, {1, 14}, {3, 14},
                {6, 12}, {8, 12}, {7, 13}, {6, 14}, {8, 14},
                {11, 12}, {13, 12}, {12, 13}, {11, 14}, {13, 14},
                {1, 2}, {3, 2}, {2, 3}, {1, 4}, {3, 4},
                {6, 2}, {8, 2}, {7, 3}, {6, 4}, {8, 4},
                {11, 2}, {13, 2}, {12, 3}, {11, 4}, {13, 4},
                {1, 7}, {3, 7}, {2, 8}, {1, 9}, {3, 9},
                {6, 7}, {8, 7}, {7, 8}, {6, 9}, {8, 9},
                {11, 7}, {13, 7}, {12, 8}, {11, 9}, {13, 9}
        };
        for (int[] h : holes) px(cards, h[0], h[1], IRON[0]);
        savePng("cat16_cards.png", cards);

        // cat16_screen.png: round aged-brass-bezeled glowing cyan porthole lens matching [32x32]!
        BufferedImage scr = img();
        fillWalnut(scr, 0, 0, 15, 15);
        frame(scr, 0, 0, 15, 15, BRONZE[4], BRONZE[0], BRASS[5], BRONZE[0]);
        bolt(scr, 1, 1, BRASS); bolt(scr, 14, 1, BRASS);
        bolt(scr, 1, 14, BRASS); bolt(scr, 14, 14, BRASS);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 7.4 && d > 5.4) {
                    int bCol = (x + y < 13) ? BRASS[6] : ((x + y < 17) ? BRASS[4] : BRONZE[2]);
                    px(scr, x, y, bCol);
                } else if (d <= 5.4 && d > 4.7) {
                    px(scr, x, y, IRON[0]);
                } else if (d <= 4.7) {
                    int cCol = (d < 2.2) ? CYAN[3] : (d < 3.6 ? CYAN[2] : CYAN[1]);
                    px(scr, x, y, cCol);
                }
            }
        }
        // Cardinal aged-brass bezel studs
        px(scr, 7, 1, BRASS[6]); px(scr, 8, 1, BRASS[5]);
        px(scr, 7, 14, BRONZE[2]); px(scr, 8, 14, BRONZE[1]);
        px(scr, 1, 7, BRASS[5]); px(scr, 14, 7, BRONZE[3]);
        // Glowing cryo-cyan index readout lines + archivist reticle inside round lens
        DarkOccult16.hline(scr, 5, 10, 6, CYAN[5]);
        DarkOccult16.hline(scr, 5, 9, 8, CYAN[4]);
        DarkOccult16.hline(scr, 6, 10, 10, CYAN[5]);
        px(scr, 7, 7, CYAN[6]); px(scr, 8, 7, CYAN[6]);
        px(scr, 8, 9, CYAN[6]);
        // Crisp curved glass specular highlight at upper-left
        px(scr, 5, 4, SNOW[4]); px(scr, 6, 4, CYAN[6]); px(scr, 4, 5, CYAN[6]);
        savePng("cat16_screen.png", scr);

        // cat16_drum.png: warm cream/parchment punched-card rolls with aged-brass divider bands!
        BufferedImage drum = img();
        for (int band = 0; band < 2; band++) {
            int y0 = band * 8;
            // Thin aged-brass binding strap at top of each 8px roll band
            rect(drum, 0, y0, 15, y0, BRASS[5]);
            // Warm cream/parchment punched-card paper (y0+1..y0+6)
            rect(drum, 0, y0 + 1, 15, y0 + 2, CREAM[5]);
            rect(drum, 0, y0 + 3, 15, y0 + 5, CREAM[4]);
            rect(drum, 0, y0 + 6, 15, y0 + 6, CREAM[3]);
            // Subtle shadow under roll seam
            rect(drum, 0, y0 + 7, 15, y0 + 7, BRASS[2]);
            // Crisp dark punched card perforations & column index ticks
            for (int x = 1; x <= 14; x += 2) {
                if ((x + band * 3) % 4 != 0) {
                    px(drum, x, y0 + 2, WALNUT[1]);
                }
                if ((x * 3 + band) % 5 < 3) {
                    px(drum, x, y0 + 4, IRON[0]);
                }
                if ((x + band) % 3 == 0) {
                    px(drum, x, y0 + 5, WALNUT[2]);
                }
            }
            // Faint cream vertical card seam
            DarkOccult16.vline(drum, 7, y0 + 1, y0 + 6, CREAM[2]);
            DarkOccult16.vline(drum, 15, y0 + 1, y0 + 6, CREAM[2]);
        }
        savePng("cat16_drum.png", drum);

        // JSON definitions (already clean cube, ensure synced)
        String bs = """
                {
                  "variants": {
                    "facing=north,formed=false": {"model": "golem_logix:block/punch_card_catalog_16px"},
                    "facing=east,formed=false":  {"model": "golem_logix:block/punch_card_catalog_16px", "y": 90},
                    "facing=south,formed=false": {"model": "golem_logix:block/punch_card_catalog_16px", "y": 180},
                    "facing=west,formed=false":  {"model": "golem_logix:block/punch_card_catalog_16px", "y": 270},
                    "facing=north,formed=true":  {"model": "golem_logix:block/punch_card_catalog_16px"},
                    "facing=east,formed=true":   {"model": "golem_logix:block/punch_card_catalog_16px", "y": 90},
                    "facing=south,formed=true":  {"model": "golem_logix:block/punch_card_catalog_16px", "y": 180},
                    "facing=west,formed=true":   {"model": "golem_logix:block/punch_card_catalog_16px", "y": 270}
                  }
                }
                """;
        writeJson(BS_DIR.resolve("punch_card_catalog_16px.json"), bs);
        writeParentItemModel("punch_card_catalog_16px");
        writeItemDef("punch_card_catalog_16px");

        Map<String, String> catTex = new LinkedHashMap<>();
        catTex.put("particle", "golem_logix:block/cat16_side");
        catTex.put("front", "golem_logix:block/cat16_unformed_front");
        catTex.put("side", "golem_logix:block/cat16_side");
        catTex.put("top", "golem_logix:block/cat16_top");
        catTex.put("bottom", "golem_logix:block/cat16_iron");
        List<Element> catEls = List.of(
                new Element(0, 0, 0, 16, 16, 16).sides("front", "side", "side", "side", "top", "bottom"));
        writeJson(BLOCK_MODEL_DIR.resolve("punch_card_catalog_16px.json"),
                buildModelJson(null, FRONT_DISPLAY, catTex, catEls));
    }

    static void paintDarkDrawer7x6(BufferedImage im, int x0, int y0) {
        rect(im, x0 + 1, y0 + 1, x0 + 5, y0 + 4, WALNUT[3]);
        px(im, x0 + 1, y0 + 2, WALNUT[2]);
        px(im, x0 + 5, y0 + 2, WALNUT[4]);
        px(im, x0 + 2, y0 + 4, WALNUT[2]);
        px(im, x0 + 4, y0 + 4, WALNUT[2]);
        frame(im, x0, y0, x0 + 6, y0 + 5, BRONZE[4], BRONZE[0], BRASS[5], BRONZE[0]);
        // Antique cream card label
        px(im, x0 + 2, y0 + 1, CREAM[3]);
        px(im, x0 + 3, y0 + 1, CREAM[2]);
        px(im, x0 + 4, y0 + 1, CREAM[3]);
        px(im, x0 + 2, y0 + 2, WALNUT[0]);
        px(im, x0 + 3, y0 + 2, WALNUT[0]);
        px(im, x0 + 4, y0 + 2, WALNUT[0]);
        // Subtle 1px aged-brass pull knob + shadow
        px(im, x0 + 3, y0 + 3, BRASS[5]);
        px(im, x0 + 3, y0 + 4, WALNUT[0]);
    }

    // =========================================================================
    // 9. CRYO MAINFRAME 16PX + MAINFRAME PART 16PX (5x2x2 Cryo-Counting Hall)
    // =========================================================================

    static void generateCryoMainframe() throws Exception {
        // cm16_mf_iron.png: heavy dark forged cast iron
        savePng("cm16_mf_iron.png", DarkOccult16.bevelPlate(IRON, false));

        // cm16_mf_bronze.png: heavy moody dark bronze for structural posts & door frames
        BufferedImage bronze = img();
        fillDarkMetal(bronze, 0, 0, 15, 15, BRONZE);
        frame(bronze, 0, 0, 15, 15, BRONZE[5], BRONZE[0], BRASS[5], BRONZE[0]);
        bolt(bronze, 2, 2, BRASS); bolt(bronze, 13, 2, BRASS);
        bolt(bronze, 2, 13, BRASS); bolt(bronze, 13, 13, BRASS);
        savePng("cm16_mf_bronze.png", bronze);

        // cm16_mf_copper.png: dark weathered bronze & copper siding with subtle patinated accents (closer to [32x32]!)
        BufferedImage wcop = img();
        fillDarkMetal(wcop, 0, 0, 15, 15, COPPER);
        frame(wcop, 0, 0, 15, 15, BRONZE[4], BRONZE[0], BRASS[5], IRON[0]);
        for (int i = 1; i < 15; i++) {
            px(wcop, i, 7, BRONZE[0]); px(wcop, i, 8, COPPER[4]);
        }
        // Subtle weathered bronze grain + restrained patinated verdigris accents along corners/seams
        rect(wcop, 2, 2, 5, 3, BRONZE[3]);
        rect(wcop, 10, 11, 13, 12, BRONZE[2]);
        px(wcop, 2, 13, WEATHERED[2]); px(wcop, 3, 13, WEATHERED[1]);
        px(wcop, 12, 2, WEATHERED[2]); px(wcop, 13, 3, OXIDIZED[1]);
        px(wcop, 6, 8, WEATHERED[1]);
        bolt(wcop, 2, 2, BRASS); bolt(wcop, 13, 2, BRASS);
        bolt(wcop, 2, 13, BRASS); bolt(wcop, 13, 13, BRASS);
        savePng("cm16_mf_copper.png", wcop);

        // cm16_mf_walnut.png: deep walnut paneling
        savePng("cm16_mf_walnut.png", DarkOccult16.walnutPlanks());

        // cm16_mf_floor.png: dark walnut workshop floor with snow frost dust & bronze edge
        BufferedImage floor = DarkOccult16.walnutPlanks();
        frame(floor, 0, 0, 15, 15, BRONZE[3], WALNUT[0], BRONZE[4], WALNUT[0]);
        px(floor, 2, 3, SNOW[1]); px(floor, 3, 3, SNOW[0]);
        px(floor, 11, 10, SNOW[1]); px(floor, 12, 11, CYAN[2]);
        savePng("cm16_mf_floor.png", floor);

        // cm16_mf_glass.png: crisp 16x16 transparent cryo-cyan door glass
        BufferedImage glass = img();
        for (int i = 0; i < 16; i++) {
            px(glass, i, 0, CYAN[2]); px(glass, 0, i, CYAN[2]);
            px(glass, i, 15, CYAN[0]); px(glass, 15, i, CYAN[0]);
        }
        px(glass, 1, 1, CYAN[5]); px(glass, 2, 1, CYAN[3]); px(glass, 1, 2, CYAN[3]);
        px(glass, 3, 3, SNOW[4]); px(glass, 4, 2, CYAN[5]); px(glass, 2, 4, CYAN[5]);
        px(glass, 11, 11, CYAN[4]); px(glass, 12, 10, SNOW[3]);
        savePng("cm16_mf_glass.png", glass);

        // cm16_mf_plinth.png + glow (carved dark iron plinth with glowing cyan/violet runes)
        BufferedImage pl = img();
        BufferedImage plGlow = img();
        fillDarkMetal(pl, 0, 0, 15, 15, IRON);
        frame(pl, 0, 0, 15, 15, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        for (int row : new int[]{3, 11}) {
            rect(pl, 1, row - 1, 14, row + 1, IRON[0]);
            for (int x = 2; x <= 13; x += 2) {
                int c = ((x / 2 + row) & 1) == 0 ? CYAN[5] : VIOLET[4];
                px(pl, x, row, c);
                px(plGlow, x, row, c);
                if (x % 4 == 2) {
                    px(pl, x + 1, row - 1, CYAN[3]);
                    px(plGlow, x + 1, row - 1, CYAN[4]);
                }
            }
        }
        // Center crystal diamond (rows 6..9, cols 6..9)
        rect(pl, 6, 6, 9, 9, CYAN[3]);
        rect(pl, 7, 7, 8, 8, CYAN[6]);
        rect(plGlow, 6, 6, 9, 9, CYAN[4]);
        rect(plGlow, 7, 7, 8, 8, CYAN[6]);
        savePng("cm16_mf_plinth.png", pl);
        savePng("cm16_mf_plinth_glow.png", plGlow);

        // cm16_mf_back_gears.png + glow (clockwork bronze medallion + glowing cyan/violet rune diamond)
        BufferedImage bg = img();
        BufferedImage bgGlow = img();
        fillDarkMetal(bg, 0, 0, 15, 15, IRON);
        frame(bg, 0, 0, 15, 15, BRONZE[4], IRON[0], BRASS[5], IRON[0]);
        DarkOccult16.gearIcon(bg, 3, 3, 2, BRONZE);
        DarkOccult16.gearIcon(bg, 12, 3, 2, BRONZE);
        DarkOccult16.gearIcon(bg, 3, 12, 2, BRONZE);
        DarkOccult16.gearIcon(bg, 12, 12, 2, BRONZE);
        DarkOccult16.runeGlyph(bg, 5, 5, 0, CYAN);
        DarkOccult16.runeGlyph(bgGlow, 5, 5, 0, CYAN);
        px(bg, 7, 7, VIOLET[5]); px(bg, 8, 8, CYAN[6]);
        px(bgGlow, 7, 7, VIOLET[6]); px(bgGlow, 8, 8, CYAN[6]);
        savePng("cm16_mf_back_gears.png", bg);
        savePng("cm16_mf_back_gears_glow.png", bgGlow);

        // cm16_mf_rune_drum.png + glow (4 crisp 4px Nixie/rune readout bands in aged-brass & obsidian glass - no chunky neon blocks!)
        BufferedImage rd = img();
        BufferedImage rdGlow = img();
        int[][] nixie = {
                {1, 2, 4, 6, 7, 9, 11, 12, 14},
                {2, 3, 5, 7, 8, 10, 12, 13},
                {1, 3, 5, 6, 8, 10, 11, 14},
                {2, 4, 5, 7, 9, 10, 12, 13}
        };
        for (int b = 0; b < 4; b++) {
            int y0 = b * 4;
            rect(rd, 0, y0, 15, y0, BRASS[4]);
            rect(rd, 0, y0 + 1, 15, y0 + 2, IRON[0]);
            rect(rd, 0, y0 + 3, 15, y0 + 3, BRONZE[1]);
            // Subtle aged-brass Nixie tube dividers every 4px
            for (int x = 0; x < 16; x += 4) {
                px(rd, x, y0 + 1, BRONZE[2]);
                px(rd, x, y0 + 2, BRONZE[1]);
            }
            for (int idx = 0; idx < nixie[b].length; idx++) {
                int x = nixie[b][idx];
                int ry = ((idx + b) & 1) == 0 ? y0 + 1 : y0 + 2;
                int c = ((idx + b) % 3 == 0) ? CYAN[6] : CYAN[4];
                px(rd, x, ry, c);
                px(rdGlow, x, ry, c);
            }
        }
        savePng("cm16_mf_rune_drum.png", rd);
        savePng("cm16_mf_rune_drum_glow.png", rdGlow);

        // cm16_mf_clock.png (miniature aged-brass clock dial for top frieze!)
        BufferedImage clk = img();
        fillDarkMetal(clk, 0, 0, 15, 15, BRONZE);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 7.4 && d > 5.7) {
                    px(clk, x, y, (x + y < 14) ? BRASS[6] : BRASS[3]);
                } else if (d <= 5.7 && d > 5.0) {
                    px(clk, x, y, IRON[0]);
                } else if (d <= 5.0) {
                    px(clk, x, y, (d < 2.2) ? CREAM[5] : CREAM[4]);
                }
            }
        }
        // Clock cardinal hour ticks (12, 3, 6, 9)
        px(clk, 7, 3, IRON[0]); px(clk, 8, 3, IRON[0]);
        px(clk, 7, 12, IRON[0]); px(clk, 8, 12, IRON[0]);
        px(clk, 3, 7, IRON[0]); px(clk, 3, 8, IRON[0]);
        px(clk, 12, 7, IRON[0]); px(clk, 12, 8, IRON[0]);
        // Clock hands (~10:10) + crimson second hand + brass pin
        px(clk, 6, 6, IRON[0]); px(clk, 5, 5, IRON[1]);
        px(clk, 9, 6, IRON[0]); px(clk, 10, 5, IRON[0]); px(clk, 11, 4, IRON[1]);
        px(clk, 8, 9, CRIMSON[4]); px(clk, 8, 10, CRIMSON[4]);
        rect(clk, 7, 7, 8, 8, BRASS[5]);
        savePng("cm16_mf_clock.png", clk);

        // cm16_mf_valve.png (crimson wax industrial valve wheel texture)
        BufferedImage valve = img();
        fillDarkMetal(valve, 0, 0, 15, 15, CRIMSON);
        frame(valve, 0, 0, 15, 15, CRIMSON[4], CRIMSON[0], CRIMSON[5], CRIMSON[0]);
        savePng("cm16_mf_valve.png", valve);

        // cm16_mf_front.png + glow (unformed Cryo-Counting Hall controller front face: dark weathered bronze & copper)
        BufferedImage mf = img();
        BufferedImage mfGlow = img();
        fillDarkMetal(mf, 0, 0, 15, 15, COPPER);
        frame(mf, 0, 0, 15, 15, BRONZE[5], IRON[0], BRASS[6], IRON[0]);
        px(mf, 2, 1, WEATHERED[2]); px(mf, 13, 14, WEATHERED[2]);
        rect(mf, 2, 2, 13, 13, IRON[0]);
        frame(mf, 2, 2, 13, 13, BRONZE[4], IRON[1], BRASS[5], IRON[0]);
        // Twin glazed cryo-hall window panes + glowing central rune mullion
        rect(mf, 3, 3, 6, 12, CYAN[1]);
        rect(mf, 9, 3, 12, 12, CYAN[1]);
        px(mf, 4, 4, CYAN[4]); px(mf, 5, 5, CYAN[3]);
        px(mf, 10, 4, CYAN[4]); px(mf, 11, 5, CYAN[3]);
        rect(mf, 7, 3, 8, 12, BRONZE[3]);
        rect(mf, 7, 6, 8, 9, CYAN[5]);
        px(mf, 7, 7, VIOLET[5]); px(mf, 8, 8, CYAN[6]);
        rect(mfGlow, 7, 6, 8, 9, CYAN[5]);
        px(mfGlow, 7, 7, VIOLET[5]); px(mfGlow, 8, 8, CYAN[6]);
        px(mfGlow, 4, 4, CYAN[4]); px(mfGlow, 10, 4, CYAN[4]);
        bolt(mf, 1, 1, BRASS); bolt(mf, 14, 1, BRASS);
        bolt(mf, 1, 14, BRASS); bolt(mf, 14, 14, BRASS);
        savePng("cm16_mf_front.png", mf);
        savePng("cm16_mf_front_glow.png", mfGlow);

        // Blockstates & Unformed Model
        String mfBs = """
                {
                  "variants": {
                    "facing=north,formed=false": {"model": "golem_logix:block/cryo_mainframe_16px"},
                    "facing=east,formed=false":  {"model": "golem_logix:block/cryo_mainframe_16px", "y": 90},
                    "facing=south,formed=false": {"model": "golem_logix:block/cryo_mainframe_16px", "y": 180},
                    "facing=west,formed=false":  {"model": "golem_logix:block/cryo_mainframe_16px", "y": 270},
                    "facing=north,formed=true":  {"model": "golem_logix:block/cryo_mainframe_16px"},
                    "facing=east,formed=true":   {"model": "golem_logix:block/cryo_mainframe_16px", "y": 90},
                    "facing=south,formed=true":  {"model": "golem_logix:block/cryo_mainframe_16px", "y": 180},
                    "facing=west,formed=true":   {"model": "golem_logix:block/cryo_mainframe_16px", "y": 270}
                  }
                }
                """;
        writeJson(BS_DIR.resolve("cryo_mainframe_16px.json"), mfBs);
        writeJson(BS_DIR.resolve("mainframe_part_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"minecraft:block/air\"}\n  }\n}\n");
        writeParentItemModel("cryo_mainframe_16px");
        writeItemDef("cryo_mainframe_16px");

        Map<String, String> mfTex = new LinkedHashMap<>();
        mfTex.put("particle", "golem_logix:block/cm16_mf_copper");
        mfTex.put("front", "golem_logix:block/cm16_mf_front");
        mfTex.put("front_glow", "golem_logix:block/cm16_mf_front_glow");
        mfTex.put("side", "golem_logix:block/cm16_mf_copper");
        mfTex.put("top", "golem_logix:block/cm16_mf_walnut");
        mfTex.put("bottom", "golem_logix:block/cm16_mf_iron");
        List<Element> mfEls = new ArrayList<>();
        mfEls.add(new Element(0, 0, 0, 16, 16, 16).sides("front", "side", "side", "side", "top", "bottom"));
        mfEls.add(new Element(0, 0, -0.04, 16, 16, 0).noShade()
                .faceGlow("north", "front_glow", new double[]{0, 0, 16, 16}));
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_mainframe_16px.json"),
                buildModelJson("minecraft:cutout", FRONT_DISPLAY, mfTex, mfEls));
    }

    // =========================================================================
    // JSON Model Builder (strict 1:1 voxel UV mapping + neoforge_data glow)
    // =========================================================================

    static final class Element {
        final double x0, y0, z0, x1, y1, z1;
        final Map<String, Face> faces = new LinkedHashMap<>();
        boolean shade = true;
        double[] rotOrigin;
        String rotAxis;
        double rotAngle;

        Element(double x0, double y0, double z0, double x1, double y1, double z1) {
            this.x0 = x0; this.y0 = y0; this.z0 = z0;
            this.x1 = x1; this.y1 = y1; this.z1 = z1;
        }

        Element noShade() {
            this.shade = false;
            return this;
        }

        Element rotate(double ox, double oy, double oz, String axis, double angle) {
            this.rotOrigin = new double[]{ox, oy, oz};
            this.rotAxis = axis;
            this.rotAngle = angle;
            return this;
        }

        Element face(String dir, String tex) {
            return face(dir, tex, autoUv(dir), false);
        }

        Element face(String dir, String tex, double[] uv) {
            return face(dir, tex, uv, false);
        }

        Element faceGlow(String dir, String tex, double[] uv) {
            return face(dir, tex, uv, true);
        }

        Element face(String dir, String tex, double[] uv, boolean glow) {
            faces.put(dir, new Face(tex, uv, glow));
            return this;
        }

        Element all(String tex) {
            for (String d : new String[]{"north", "south", "east", "west", "up", "down"}) {
                face(d, tex);
            }
            return this;
        }

        Element sides(String n, String s, String e, String w, String u, String d) {
            if (n != null) face("north", n);
            if (s != null) face("south", s);
            if (e != null) face("east", e);
            if (w != null) face("west", w);
            if (u != null) face("up", u);
            if (d != null) face("down", d);
            return this;
        }

        double[] autoUv(String dir) {
            double u0, v0, u1, v1;
            switch (dir) {
                case "north" -> { u0 = 16 - x1; v0 = 16 - y1; u1 = 16 - x0; v1 = 16 - y0; }
                case "south" -> { u0 = x0;      v0 = 16 - y1; u1 = x1;      v1 = 16 - y0; }
                case "west"  -> { u0 = z0;      v0 = 16 - y1; u1 = z1;      v1 = 16 - y0; }
                case "east"  -> { u0 = 16 - z1; v0 = 16 - y1; u1 = 16 - z0; v1 = 16 - y0; }
                case "up"    -> { u0 = x0;      v0 = z0;      u1 = x1;      v1 = z1;      }
                case "down"  -> { u0 = x0;      v0 = 16 - z1; u1 = x1;      v1 = 16 - z0; }
                default -> throw new IllegalArgumentException(dir);
            }
            double du = u1 - u0;
            double dv = v1 - v0;
            if (u0 < 0 || u1 > 16) { u0 = 0; u1 = Math.min(16, Math.abs(du)); }
            if (v0 < 0 || v1 > 16) { v0 = 0; v1 = Math.min(16, Math.abs(dv)); }
            return new double[]{u0, v0, u1, v1};
        }
    }

    record Face(String tex, double[] uv, boolean glow) {}

    static String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-6) {
            return Long.toString(Math.round(v));
        }
        return String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    static String buildModelJson(String renderType, String customDisplay, Map<String, String> textures, List<Element> elements) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"parent\": \"minecraft:block/block\",\n");
        if (renderType != null) {
            sb.append("  \"render_type\": \"").append(renderType).append("\",\n");
        }
        if (customDisplay != null) {
            sb.append(customDisplay);
        }
        sb.append("  \"textures\": {\n");
        int ti = 0;
        for (Map.Entry<String, String> e : textures.entrySet()) {
            sb.append("    \"").append(e.getKey()).append("\": \"").append(e.getValue()).append("\"");
            sb.append(++ti < textures.size() ? ",\n" : "\n");
        }
        sb.append("  },\n");
        sb.append("  \"elements\": [\n");
        for (int i = 0; i < elements.size(); i++) {
            Element el = elements.get(i);
            sb.append("    {\n");
            sb.append("      \"from\": [").append(fmt(el.x0)).append(", ").append(fmt(el.y0)).append(", ").append(fmt(el.z0)).append("],\n");
            sb.append("      \"to\": [").append(fmt(el.x1)).append(", ").append(fmt(el.y1)).append(", ").append(fmt(el.z1)).append("],\n");
            if (!el.shade) {
                sb.append("      \"shade\": false,\n");
            }
            if (el.rotOrigin != null) {
                sb.append("      \"rotation\": {\"origin\": [")
                        .append(fmt(el.rotOrigin[0])).append(", ")
                        .append(fmt(el.rotOrigin[1])).append(", ")
                        .append(fmt(el.rotOrigin[2]))
                        .append("], \"axis\": \"").append(el.rotAxis)
                        .append("\", \"angle\": ").append(fmt(el.rotAngle)).append("},\n");
            }
            sb.append("      \"faces\": {\n");
            int fi = 0;
            for (Map.Entry<String, Face> fe : el.faces.entrySet()) {
                Face f = fe.getValue();
                sb.append("        \"").append(fe.getKey()).append("\": {\"uv\": [")
                        .append(fmt(f.uv[0])).append(", ").append(fmt(f.uv[1])).append(", ")
                        .append(fmt(f.uv[2])).append(", ").append(fmt(f.uv[3]))
                        .append("], \"texture\": \"#").append(f.tex).append("\"");
                if (f.glow) {
                    sb.append(", \"neoforge_data\": {\"block_light\": 15, \"sky_light\": 15}");
                }
                sb.append("}").append(++fi < el.faces.size() ? ",\n" : "\n");
            }
            sb.append("      }\n");
            sb.append("    }").append(i + 1 < elements.size() ? ",\n" : "\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    static final String FRONT_DISPLAY = """
              "display": {
                "gui": {"rotation": [30, 135, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
                "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
                "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
                "firstperson_lefthand": {"rotation": [0, 135, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}
              },
            """;

    static final String TALL_DISPLAY = """
              "display": {
                "gui": {"rotation": [30, 225, 0], "translation": [0, -1.2, 0], "scale": [0.55, 0.55, 0.55]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
                "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.45, 0.45, 0.45]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.35, 0.35, 0.35]},
                "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38]},
                "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38]}
              },
            """;
}
