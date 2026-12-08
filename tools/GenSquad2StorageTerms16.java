import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Squad 2 (p16-storage-terms) strict 16x16 Dark Occult-Victorian procedural texture & JSON model generator
 * for all 10 owned Storage, Enclosed-Roof Terminal, Manometer, Resonator & Telegraph blocks:
 * <ol>
 *   <li>copper_drive_bay_16px (2x2 cabinet)</li>
 *   <li>cryo_void_valve_16px</li>
 *   <li>copper_reel_rewinder_16px (darkened R1 revision)</li>
 *   <li>copper_tank_16px</li>
 *   <li>analog_terminal_16px (with full enclosed roof &amp; front posts)</li>
 *   <li>crafting_terminal_16px (darkened R1 revision with full enclosed roof &amp; front posts)</li>
 *   <li>security_terminal_16px</li>
 *   <li>stock_manometer_16px</li>
 *   <li>eternal_frost_resonator_16px</li>
 *   <li>cryo_source_telegraph_16px</li>
 * </ol>
 *
 * Run from D:\ai-16px-compare:
 *   javac -d build/tool16_2 tools/DarkOccult16.java tools/GenSquad2StorageTerms16.java
 *   java -cp build/tool16_2 GenSquad2StorageTerms16
 */
public final class GenSquad2StorageTerms16 {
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
    static final int[] PAPER     = DarkOccult16.CREAM_PAPER;
    static final int[] SNOW      = DarkOccult16.FROST_SNOW;
    static final int[] CRT_GREEN = {0x04160A, 0x092A14, 0x124B24, 0x1F783C, 0x38B45E, 0x7CE696};

    static final Path ASSETS = Path.of("src/main/resources/assets/golem_logix");
    static final Path TEX_DIR = ASSETS.resolve("textures/block");
    static final Path BS_DIR = ASSETS.resolve("blockstates");
    static final Path BLOCK_MODEL_DIR = ASSETS.resolve("models/block");
    static final Path ITEM_MODEL_DIR = ASSETS.resolve("models/item");
    static final Path ITEMS_DIR = ASSETS.resolve("items");
    static final String NS = "golem_logix:block/";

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

        genDriveBay();
        genCryoVoidValve();
        genReelRewinder();
        genCopperTank();
        genAnalogTerminal();
        genCraftingTerminal();
        genSecurityTerminal();
        genStockManometer();
        genEternalFrostResonator();
        genTelegraph();

        System.out.println("GenSquad2StorageTerms16 complete: " + pngCount + " strict 16x16 PNGs, " + jsonCount + " JSON files.");
    }

    // =========================================================================
    // Pixel & Save Helpers
    // =========================================================================

    static BufferedImage img() { return DarkOccult16.img(); }
    static void px(BufferedImage im, int x, int y, int rgb) { DarkOccult16.px(im, x, y, rgb); }
    static void pxA(BufferedImage im, int x, int y, int rgb, int a) { DarkOccult16.pxAlpha(im, x, y, rgb, a); }
    static void rect(BufferedImage im, int x0, int y0, int x1, int y1, int rgb) { DarkOccult16.rect(im, x0, y0, x1, y1, rgb); }
    static void rectA(BufferedImage im, int x0, int y0, int x1, int y1, int rgb, int a) { DarkOccult16.rectAlpha(im, x0, y0, x1, y1, rgb, a); }
    static void hline(BufferedImage im, int x0, int x1, int y, int rgb) { DarkOccult16.hline(im, x0, x1, y, rgb); }
    static void vline(BufferedImage im, int x, int y0, int y1, int rgb) { DarkOccult16.vline(im, x, y0, y1, rgb); }
    static void frame(BufferedImage im, int x0, int y0, int x1, int y1, int hi, int lo) { DarkOccult16.frame(im, x0, y0, x1, y1, hi, lo); }

    static void fillPlate(BufferedImage im, int x0, int y0, int x1, int y1, int[] r, boolean bolts) {
        DarkOccult16.bevelPlate(im, x0, y0, x1, y1, r, bolts);
    }

    static void fillWalnut(BufferedImage im, int x0, int y0, int x1, int y1) {
        BufferedImage w = DarkOccult16.walnutPlanks();
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (x >= 0 && x < 16 && y >= 0 && y < 16) {
                    im.setRGB(x, y, w.getRGB(x, y));
                }
            }
        }
    }

    static void bolt(BufferedImage im, int x, int y, int[] r) {
        px(im, x, y, r[1]);
        if (y > 0) px(im, x, y - 1, r[Math.min(r.length - 1, 5)]);
    }

    static void savePng(String name, BufferedImage im) throws IOException {
        if (im.getWidth() != 16 || im.getHeight() != 16) {
            throw new IllegalStateException(name + " is " + im.getWidth() + "x" + im.getHeight() + ", expected 16x16!");
        }
        DarkOccult16.saveBlock(name, im);
        pngCount++;
    }

    static void writeJson(Path p, String content) throws IOException {
        if (texturesOnly) return;
        Files.writeString(p, content, StandardCharsets.UTF_8);
        jsonCount++;
    }

    static void writeItemDef(String name) throws IOException {
        String json = "{\n"
                + "  \"model\": {\n"
                + "    \"type\": \"minecraft:model\",\n"
                + "    \"model\": \"golem_logix:item/" + name + "\"\n"
                + "  }\n"
                + "}\n";
        writeJson(ITEMS_DIR.resolve(name + ".json"), json);
    }

    static void writeItemParent(String name, String blockModelName) throws IOException {
        writeJson(ITEM_MODEL_DIR.resolve(name + ".json"),
                "{\n  \"parent\": \"golem_logix:block/" + blockModelName + "\"\n}\n");
    }

    static void writeFacing4Blockstate(String name, String modelName) throws IOException {
        String json = "{\n"
                + "  \"variants\": {\n"
                + "    \"facing=north\": {\"model\": \"golem_logix:block/" + modelName + "\"},\n"
                + "    \"facing=east\": {\"model\": \"golem_logix:block/" + modelName + "\", \"y\": 90},\n"
                + "    \"facing=south\": {\"model\": \"golem_logix:block/" + modelName + "\", \"y\": 180},\n"
                + "    \"facing=west\": {\"model\": \"golem_logix:block/" + modelName + "\", \"y\": 270}\n"
                + "  }\n"
                + "}\n";
        writeJson(BS_DIR.resolve(name + ".json"), json);
    }

    // =========================================================================
    // JSON Element & Model Builder (1:1 Voxel UVs)
    // =========================================================================

    static final class El {
        final double x0, y0, z0, x1, y1, z1;
        final Map<String, Face> faces = new LinkedHashMap<>();
        String rotAxis;
        double rotAngle;
        double[] rotOrigin;

        El(double x0, double y0, double z0, double x1, double y1, double z1) {
            this.x0 = x0; this.y0 = y0; this.z0 = z0;
            this.x1 = x1; this.y1 = y1; this.z1 = z1;
        }

        El face(String dir, String tex) { return face(dir, tex, autoUv(dir), 0); }
        El face(String dir, String tex, double[] uv) { return face(dir, tex, uv, 0); }
        El face(String dir, String tex, double[] uv, int light) {
            faces.put(dir, new Face(tex, uv, light));
            return this;
        }
        El faceLit(String dir, String tex, int light) { return face(dir, tex, autoUv(dir), light); }

        El all(String tex) { return all(tex, 0); }
        El all(String tex, int light) {
            for (String d : new String[]{"north", "south", "east", "west", "up", "down"}) {
                face(d, tex, autoUv(d), light);
            }
            return this;
        }

        El sides(String n, String s, String e, String w, String u, String d) {
            if (n != null) face("north", n);
            if (s != null) face("south", s);
            if (e != null) face("east", e);
            if (w != null) face("west", w);
            if (u != null) face("up", u);
            if (d != null) face("down", d);
            return this;
        }

        El rot(String axis, double angle, double ox, double oy, double oz) {
            this.rotAxis = axis; this.rotAngle = angle; this.rotOrigin = new double[]{ox, oy, oz};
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
            double du = u1 - u0, dv = v1 - v0;
            if (u0 < 0 || u1 > 16) { u0 = 0; u1 = Math.min(16, Math.max(1, Math.abs(du))); }
            if (v0 < 0 || v1 > 16) { v0 = 0; v1 = Math.min(16, Math.max(1, Math.abs(dv))); }
            return new double[]{u0, v0, u1, v1};
        }
    }

    record Face(String tex, double[] uv, int light) {}

    static String fmt(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-5) return Long.toString(Math.round(v));
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    static String buildModel(String renderType, boolean ao, String display, Map<String, String> textures, List<El> elements) {
        StringBuilder sb = new StringBuilder("{\n  \"parent\": \"minecraft:block/block\",\n");
        if (!ao) sb.append("  \"ambientocclusion\": false,\n");
        if (renderType != null) sb.append("  \"render_type\": \"").append(renderType).append("\",\n");
        if (display != null) sb.append(display);
        sb.append("  \"textures\": {\n");
        int ti = 0;
        for (var e : textures.entrySet()) {
            sb.append("    \"").append(e.getKey()).append("\": \"").append(e.getValue()).append("\"");
            sb.append(++ti < textures.size() ? ",\n" : "\n");
        }
        sb.append("  },\n  \"elements\": [\n");
        for (int i = 0; i < elements.size(); i++) {
            El el = elements.get(i);
            sb.append("    {\n");
            sb.append("      \"from\": [").append(fmt(el.x0)).append(", ").append(fmt(el.y0)).append(", ").append(fmt(el.z0)).append("],\n");
            sb.append("      \"to\": [").append(fmt(el.x1)).append(", ").append(fmt(el.y1)).append(", ").append(fmt(el.z1)).append("],\n");
            if (el.rotAxis != null) {
                sb.append("      \"rotation\": {\"origin\": [")
                  .append(fmt(el.rotOrigin[0])).append(", ").append(fmt(el.rotOrigin[1])).append(", ").append(fmt(el.rotOrigin[2]))
                  .append("], \"axis\": \"").append(el.rotAxis).append("\", \"angle\": ").append(fmt(el.rotAngle)).append("},\n");
            }
            sb.append("      \"faces\": {\n");
            int fi = 0;
            for (var fe : el.faces.entrySet()) {
                Face f = fe.getValue();
                sb.append("        \"").append(fe.getKey()).append("\": {\"uv\": [")
                  .append(fmt(f.uv[0])).append(", ").append(fmt(f.uv[1])).append(", ")
                  .append(fmt(f.uv[2])).append(", ").append(fmt(f.uv[3]))
                  .append("], \"texture\": \"#").append(f.tex).append("\"");
                if (f.light > 0) {
                    sb.append(", \"neoforge_data\": {\"block_light\": ").append(f.light).append(", \"sky_light\": ").append(f.light).append("}");
                }
                sb.append("}").append(++fi < el.faces.size() ? ",\n" : "\n");
            }
            sb.append("      }\n    }").append(i + 1 < elements.size() ? ",\n" : "\n");
        }
        sb.append("  ]\n}\n");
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

    static final String RESONATOR_DISPLAY = """
              "display": {
                "gui": {"rotation": [30, 135, 0], "translation": [0, -1, 0], "scale": [0.5, 0.5, 0.5]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
                "fixed": {"rotation": [0, 180, 0], "translation": [0, -1, 0], "scale": [0.45, 0.45, 0.45]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.35, 0.35, 0.35]},
                "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38]},
                "firstperson_lefthand": {"rotation": [0, 135, 0], "translation": [0, 0, 0], "scale": [0.38, 0.38, 0.38]}
              },
            """;

    static final String CABINET_ITEM_DISPLAY = """
              "display": {
                "gui": {"rotation": [30, 135, 0], "translation": [0, 0, 0], "scale": [0.31, 0.31, 0.31]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
                "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.2, 0.2, 0.2]},
                "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.25, 0.25, 0.25]},
                "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.25, 0.25, 0.25]}
              },
            """;

    // =========================================================================
    // 1. COPPER DRIVE BAY 16PX (2x2x1 Copper Reel Cabinet)
    // =========================================================================

    static void genDriveBay() throws IOException {
        // Textures (strict 16x16 Dark Occult-Victorian)
        String[] cells = {"bl", "br", "tl", "tr"};
        for (int idx = 0; idx < 4; idx++) {
            boolean top = idx >= 2;
            boolean right = (idx & 1) == 1;
            // Front elevation plate for plinth/cornice/posts
            BufferedImage fr = DarkOccult16.bevelPlate(COPPER, false);
            // Dark-copper & aged-brass riveted trim along bottom plinth (bl/br) and top cornice (tl/tr),
            // replacing the digital neon-cyan dashed border; subtle cyan corner pin kept at outer corner only
            if (!top) {
                fillPlate(fr, 0, 12, 15, 15, COPPER, false);
                hline(fr, 0, 15, 12, BRASS[5]);
                hline(fr, 0, 15, 13, BRONZE[2]);
                hline(fr, 0, 15, 15, IRON[0]);
                for (int x = 3; x <= 12; x += 3) {
                    px(fr, x, 13, BRASS[5]);
                    px(fr, x, 14, BRONZE[1]);
                }
                px(fr, !right ? 2 : 13, 14, CYAN[4]);
            } else {
                fillPlate(fr, 0, 0, 15, 3, BRONZE, false);
                hline(fr, 0, 15, 0, BRASS[5]);
                hline(fr, 0, 15, 1, COPPER[2]);
                hline(fr, 0, 15, 3, IRON[0]);
                for (int x = 3; x <= 12; x += 3) {
                    px(fr, x, 1, BRASS[5]);
                    px(fr, x, 2, IRON[1]);
                }
                px(fr, !right ? 2 : 13, 2, CYAN[4]);
            }
            // Outer vertical dark-iron corner edge
            if (!right) {
                vline(fr, 0, 0, 15, IRON[2]);
                vline(fr, 1, 0, 15, BRASS[4]);
            } else {
                vline(fr, 15, 0, 15, IRON[1]);
                vline(fr, 14, 0, 15, BRASS[3]);
            }
            savePng("st16_cab_front_" + cells[idx], fr);

            // Back panel: dark cast iron with glowing cyan occult relief runes & aged brass frame
            BufferedImage bk = DarkOccult16.bevelPlate(IRON, false);
            frame(bk, 1, 1, 14, 14, BRONZE[4], BRONZE[1]);
            DarkOccult16.runeGlyph(bk, 5, 5, idx, CYAN);
            bolt(bk, 2, 2, BRASS);
            bolt(bk, 13, 2, BRASS);
            bolt(bk, 2, 13, BRASS);
            bolt(bk, 13, 13, BRASS);
            savePng("st16_cab_back_" + cells[idx], bk);
        }

        // Side panel (dark copper + cast-iron strapping + patina)
        BufferedImage side = DarkOccult16.bevelPlate(COPPER, true);
        frame(side, 0, 0, 15, 15, IRON[4], IRON[0]);
        hline(side, 1, 14, 7, BRASS[4]);
        hline(side, 1, 14, 8, BRASS[2]);
        px(side, 3, 4, WEATHERED[3]);
        px(side, 12, 11, OXIDIZED[3]);
        savePng("st16_cab_side", side);

        // Top panel (dark bronze/copper roof with cast-iron cornice & subtle frost edge)
        BufferedImage top = DarkOccult16.bevelPlate(BRONZE, false);
        frame(top, 0, 0, 15, 15, BRASS[5], IRON[0]);
        fillPlate(top, 2, 2, 13, 13, IRON, true);
        px(top, 2, 1, SNOW[3]); px(top, 3, 1, SNOW[2]);
        px(top, 12, 14, SNOW[2]);
        savePng("st16_cab_top", top);

        // Structural beam
        BufferedImage beam = DarkOccult16.bevelPlate(IRON, false);
        frame(beam, 0, 0, 15, 15, IRON[5], IRON[0]);
        savePng("st16_cab_beam", beam);

        // Interior dark walnut & cast-iron wall behind cassettes
        BufferedImage wall = DarkOccult16.walnutPlanks();
        frame(wall, 0, 0, 15, 15, IRON[1], IRON[0]);
        for (int y = 3; y < 15; y += 4) hline(wall, 1, 14, y, IRON[0]);
        savePng("st16_cab_wall", wall);

        // Cutout iron lattice grate over left cryo-vial bay
        BufferedImage mesh = img();
        frame(mesh, 0, 0, 15, 15, BRASS[4], IRON[0]);
        for (int y = 0; y < 16; y += 4) hline(mesh, 0, 15, y, IRON[3]);
        for (int x = 0; x < 16; x += 4) vline(mesh, x, 0, 15, IRON[4]);
        for (int y = 0; y < 16; y += 4)
            for (int x = 0; x < 16; x += 4)
                px(mesh, x, y, BRASS[5]);
        savePng("st16_cab_mesh", mesh);

        // Glowing Cryo-Source vial column
        BufferedImage vial = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int dist = Math.abs(x - 7);
                int idx = dist <= 1 ? 6 : (dist <= 3 ? 5 : (dist <= 5 ? 3 : 1));
                if ((y & 3) == 1 && dist <= 2) idx = Math.min(6, idx + 1);
                px(vial, x, y, CYAN[idx]);
            }
        }
        savePng("st16_cab_vial", vial);

        // Right gauge bay machine interior
        BufferedImage mach = DarkOccult16.bevelPlate(IRON, false);
        // Two miniature analog dial circles
        for (int cy : new int[]{4, 11}) {
            rect(mach, 5, cy - 2, 10, cy + 2, BRASS[4]);
            rect(mach, 6, cy - 1, 9, cy + 1, PAPER[4]);
            px(mach, 7, cy, CRIMSON[4]);
            px(mach, 8, cy - 1, CRIMSON[3]);
        }
        vline(mach, 2, 1, 14, COPPER[4]);
        vline(mach, 13, 1, 14, COPPER[3]);
        savePng("st16_cab_machine", mach);

        // Translucent 16x16 display door glass & gauge door glass
        savePng("st16_cab_glass_d", makeCabinetGlass(CYAN, 88));
        savePng("st16_cab_glass_g", makeCabinetGlass(CYAN, 110));

        // 16x16 dark-copper & aged-brass cassette front for DriveBayRenderer (16px variant)
        BufferedImage cas = img();
        fillPlate(cas, 0, 0, 15, 15, COPPER, false);
        frame(cas, 0, 0, 15, 15, BRASS[5], IRON[0]);
        // Top label recess (y=1..3)
        rect(cas, 1, 1, 14, 3, IRON[1]);
        // Central tape deck window (x=2..13, y=5..11)
        rect(cas, 2, 5, 13, 11, IRON[0]);
        frame(cas, 2, 5, 13, 11, IRON[3], BRASS[2]);
        // Two reel socket hubs inside
        rect(cas, 4, 7, 5, 9, BRONZE[4]);
        rect(cas, 10, 7, 11, 9, BRONZE[4]);
        // Lower capillary sight-tube trough (y=12..14)
        rect(cas, 2, 12, 13, 14, IRON[1]);
        px(cas, 1, 13, BRASS[5]);
        px(cas, 14, 13, BRASS[3]);
        savePng("st16_cab_cassette", cas);

        // Build 2x2 Cabinet Geometry in cabinet coordinates (X 0..32 left->right from front, Y 0..32 up, Z 0..16 inward)
        // Aligned with DriveBayRenderer: display X 7.5..23.5 (shelving X 8..23, 5 shelves), gauge X 25.5..29.5, mesh X 2..6
        List<CabBox> cabWorld = buildCabinetBoxes(false);
        List<CabBox> cabItem = buildCabinetBoxes(true);

        String[] facings = {"north", "east", "south", "west"};
        int[] rotYs = {0, 90, 180, 270};
        StringBuilder bs = new StringBuilder("{\n  \"variants\": {\n");
        boolean firstBs = true;

        List<El> itemAll = new ArrayList<>();
        Map<String, String> itemTex = new LinkedHashMap<>();
        itemTex.put("particle", NS + "st16_cab_beam");

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                String key = cells[row * 2 + col];
                List<El> cellEls = new ArrayList<>();
                Set<String> vars = new LinkedHashSet<>();
                sliceCabinet(cabWorld, col, row, 0, 0, false, cellEls, vars);

                Map<String, String> tex = new LinkedHashMap<>();
                tex.put("particle", NS + "st16_cab_beam");
                for (String v : vars) tex.put(v, cabTexPath(v, key));
                writeJson(BLOCK_MODEL_DIR.resolve("copper_drive_bay_16px_" + key + ".json"),
                        buildModel("minecraft:cutout", false, null, tex, cellEls));

                // Item model combines all 4 cells centered at [-8..24, -8..24]
                Set<String> itemVars = new LinkedHashSet<>();
                sliceCabinet(cabItem, col, row, 16.0 * (1 - col) - 8.0, 16.0 * row - 8.0, true, itemAll, itemVars);
                for (String v : itemVars) itemTex.put(v, cabTexPath(v, key));

                for (int f = 0; f < 4; f++) {
                    if (!firstBs) bs.append(",\n");
                    firstBs = false;
                    bs.append("    \"facing=").append(facings[f]).append(",part=").append(key)
                      .append("\": {\"model\": \"golem_logix:block/copper_drive_bay_16px_").append(key).append("\"");
                    if (rotYs[f] != 0) bs.append(", \"y\": ").append(rotYs[f]);
                    bs.append("}");
                }
            }
        }
        bs.append("\n  }\n}\n");
        writeJson(BS_DIR.resolve("copper_drive_bay_16px.json"), bs.toString());

        writeJson(BLOCK_MODEL_DIR.resolve("copper_drive_bay_16px_item.json"),
                buildModel("minecraft:translucent", false, CABINET_ITEM_DISPLAY, itemTex, itemAll));
        writeItemParent("copper_drive_bay_16px", "copper_drive_bay_16px_item");
        writeItemDef("copper_drive_bay_16px");
    }

    static BufferedImage makeCabinetGlass(int[] tintRamp, int centerAlpha) {
        BufferedImage im = img();
        rectA(im, 1, 1, 14, 14, tintRamp[2], centerAlpha);
        for (int i = 0; i < 16; i++) {
            pxA(im, i, 0, tintRamp[5], 210);
            pxA(im, 0, i, tintRamp[5], 210);
            pxA(im, i, 15, tintRamp[1], 210);
            pxA(im, 15, i, tintRamp[1], 210);
        }
        pxA(im, 2, 2, SNOW[4], 200);
        pxA(im, 3, 2, tintRamp[6], 180);
        pxA(im, 2, 3, tintRamp[6], 180);
        pxA(im, 11, 12, tintRamp[5], 160);
        pxA(im, 12, 11, SNOW[3], 170);
        return im;
    }

    record CabBox(double x0, double y0, double z0, double x1, double y1, double z1,
                  String front, String back, String left, String right, String top, String bottom, int glow) {}

    static List<CabBox> buildCabinetBoxes(boolean withGlass) {
        List<CabBox> b = new ArrayList<>();
        // Outer dark-copper & cast-iron frame: plinth y=0..4, crown y=28..32, 4 vertical posts
        b.add(new CabBox(0, 0, 0, 32, 4, 16, "elev", "back", "side", "side", "beam", "beam", 0));
        b.add(new CabBox(0, 28, 0, 32, 32, 16, "elev", "back", "side", "side", "top", "beam", 0));
        b.add(new CabBox(0, 4, 0, 2, 28, 16, "elev", "back", "side", "beam", null, null, 0));
        b.add(new CabBox(6, 4, 0, 7.5, 28, 16, "elev", "back", "beam", "beam", null, null, 0));
        b.add(new CabBox(23.5, 4, 0, 25.5, 28, 16, "elev", "back", "beam", "beam", null, null, 0));
        b.add(new CabBox(29.5, 4, 0, 32, 28, 16, "elev", "back", "beam", "side", null, null, 0));

        // Left cryo-vial bay (X 2..6): dark back, cutout iron mesh grate, glowing cyan vial + brass collars
        b.add(new CabBox(2, 4, 14, 6, 28, 16, "beam", "back", null, null, null, null, 0));
        b.add(new CabBox(2, 4, 2, 6, 28, 2, "mesh", "mesh", null, null, null, null, 0));
        b.add(new CabBox(3, 6, 6, 5, 26, 8, "vial", "vial", "vial", "vial", "brass", "brass", 14));
        for (int cy : new int[]{9, 16, 23}) {
            b.add(new CabBox(2.5, cy, 5.5, 5.5, cy + 1, 8.5, "brass", "brass", "brass", "brass", "brass", "brass", 0));
        }

        // Main cassette bay (X 7.5..23.5): recessed dark walnut back wall, 5 shelves, center partition w/ archivist doorways
        b.add(new CabBox(7.5, 4, 14, 23.5, 28, 16, "wall", "back", null, null, null, null, 0));
        for (int r = 0; r < 5; r++) {
            double yb = 28.0 - 4.8 * (r + 1);
            b.add(new CabBox(7.5, yb, 1.5, 23.5, yb + 0.5, 14, "brass", null, null, null, "beam", "beam", 0));
            double yt = r == 0 ? 28.0 : yb + 4.8;
            // Center partition behind swinging saloon doorway (Z=6..14) + lintel above doorway (Y=yb+3.9..yt)
            b.add(new CabBox(15.2, yb + 0.5, 6.0, 15.8, yt, 14, "beam", null, "beam", "beam", null, null, 0));
            b.add(new CabBox(15.2, yb + 3.9, 2.5, 15.8, yt, 6.0, "brass", null, "brass", "brass", null, "brass", 0));
        }

        // Right gauge bay (X 25.5..29.5)
        b.add(new CabBox(25.5, 4, 14, 29.5, 28, 16, "machine", "back", null, null, null, null, 0));
        b.add(new CabBox(26.5, 16, 11, 28.5, 18, 14, "brass", null, "brass", "brass", "brass", "brass", 0));

        if (withGlass) {
            // Static glass doors & 4 preview cassettes for inventory icon
            b.add(new CabBox(7.5, 4, 1, 23.5, 28, 1, "glass_d", "glass_d", null, null, null, null, 0));
            b.add(new CabBox(25.5, 4, 1, 29.5, 28, 1, "glass_g", "glass_g", null, null, null, null, 0));
            for (int row : new int[]{0, 2, 4}) {
                double yb = 28.0 - 4.8 * (row + 1) + 0.5;
                b.add(new CabBox(8, yb, 4, 15, yb + 4, 12, "cassette", null, "copper", "copper", "copper", null, 0));
                b.add(new CabBox(16, yb, 4, 23, yb + 4, 12, "cassette", null, "copper", "copper", "copper", null, 0));
            }
        }
        return b;
    }

    static void sliceCabinet(List<CabBox> boxes, int col, int row, double dx, double dy, boolean cellVar,
                             List<El> out, Set<String> vars) {
        double cx0 = 16.0 * col, cx1 = cx0 + 16.0, cy0 = 16.0 * row, cy1 = cy0 + 16.0;
        String suffix = (row == 0 ? "b" : "t") + (col == 0 ? "l" : "r");
        for (CabBox b : boxes) {
            double ax0 = Math.max(b.x0, cx0), ax1 = Math.min(b.x1, cx1);
            double ay0 = Math.max(b.y0, cy0), ay1 = Math.min(b.y1, cy1);
            if (ax1 - ax0 <= 1e-6 || ay1 - ay0 <= 1e-6) continue;
            boolean cutL = ax0 > b.x0 + 1e-6 || (Math.abs(ax0 - cx0) < 1e-6 && col == 1);
            boolean cutR = ax1 < b.x1 - 1e-6 || (Math.abs(ax1 - cx1) < 1e-6 && col == 0);
            boolean cutB = ay0 > b.y0 + 1e-6 || (Math.abs(ay0 - cy0) < 1e-6 && row == 1);
            boolean cutT = ay1 < b.y1 - 1e-6 || (Math.abs(ay1 - cy1) < 1e-6 && row == 0);

            double fx0 = 16.0 * (col + 1) - ax1 + dx;
            double fx1 = 16.0 * (col + 1) - ax0 + dx;
            double fy0 = ay0 - cy0 + dy;
            double fy1 = ay1 - cy0 + dy;
            El el = new El(fx0, fy0, b.z0, fx1, fy1, b.z1);

            double uL = ax0 - cx0, uR = ax1 - cx0;
            double vT = 16.0 - (ay1 - cy0), vB = 16.0 - (ay0 - cy0);
            if (b.front != null) {
                String t = resolveCabVar(b.front, cellVar, suffix, vars);
                double[] uv = b.front.equals("cassette") ? new double[]{0, 0, 16, 16} : new double[]{uL, vT, uR, vB};
                el.face("north", t, uv, b.glow);
            }
            if (b.back != null) {
                String t = resolveCabVar(b.back, cellVar, suffix, vars);
                el.face("south", t, new double[]{16 - uR, vT, 16 - uL, vB}, b.glow);
            }
            if (b.left != null && !cutL) {
                String t = resolveCabVar(b.left, cellVar, suffix, vars);
                el.face("east", t, new double[]{16 - b.z1, vT, 16 - b.z0, vB}, b.glow);
            }
            if (b.right != null && !cutR) {
                String t = resolveCabVar(b.right, cellVar, suffix, vars);
                el.face("west", t, new double[]{b.z0, vT, b.z1, vB}, b.glow);
            }
            if (b.top != null && !cutT) {
                String t = resolveCabVar(b.top, cellVar, suffix, vars);
                el.face("up", t, new double[]{16 - uR, b.z0, 16 - uL, b.z1}, b.glow);
            }
            if (b.bottom != null && !cutB) {
                String t = resolveCabVar(b.bottom, cellVar, suffix, vars);
                el.face("down", t, new double[]{16 - uR, 16 - b.z1, 16 - uL, 16 - b.z0}, b.glow);
            }
            if (!el.faces.isEmpty()) out.add(el);
        }
    }

    static String resolveCabVar(String v, boolean cellVar, String suffix, Set<String> vars) {
        String out = (cellVar && (v.equals("elev") || v.equals("back"))) ? (v + "_" + suffix) : v;
        vars.add(out);
        return out;
    }

    static String cabTexPath(String v, String cell) {
        if (v.equals("elev")) return NS + "st16_cab_front_" + cell;
        if (v.startsWith("elev_")) return NS + "st16_cab_front_" + v.substring(5);
        if (v.equals("back")) return NS + "st16_cab_back_" + cell;
        if (v.startsWith("back_")) return NS + "st16_cab_back_" + v.substring(5);
        if (v.equals("brass")) return NS + "j16_brass";
        if (v.equals("copper")) return NS + "j16_copper";
        return NS + "st16_cab_" + v;
    }

    // =========================================================================
    // 2. CRYO VOID VALVE 16PX
    // =========================================================================

    static void genCryoVoidValve() throws IOException {
        // Front cassette workbench panel (idle & active)
        for (boolean active : new boolean[]{false, true}) {
            BufferedImage fr = DarkOccult16.bevelPlate(COPPER, false);
            frame(fr, 0, 0, 15, 15, IRON[4], IRON[0]);
            // Brass cassette partition slot at x=4..11, y=10..12
            frame(fr, 3, 9, 12, 13, BRASS[5], BRASS[1]);
            rect(fr, 4, 10, 11, 12, IRON[0]);
            hline(fr, 4, 11, 12, IRON[2]);
            // Status relief gem at x=7..8, y=14 (deep occult violet-purple when active)
            rect(fr, 7, 14, 8, 14, active ? VIOLET[5] : CYAN[2]);
            px(fr, 6, 14, active ? CYAN[5] : IRON[2]);
            px(fr, 9, 14, active ? CYAN[5] : IRON[2]);
            savePng(active ? "st16_valve_front_active" : "st16_valve_front", fr);
        }

        // Body plate (dark cast iron + dark copper)
        BufferedImage body = DarkOccult16.bevelPlate(IRON, false);
        fillPlate(body, 2, 2, 13, 13, COPPER, true);
        savePng("st16_valve_body", body);

        // Side-mount flange plate
        BufferedImage flange = DarkOccult16.bevelPlate(IRON, false);
        frame(flange, 1, 1, 14, 14, BRASS[4], IRON[0]);
        bolt(flange, 3, 3, BRASS); bolt(flange, 12, 3, BRASS);
        bolt(flange, 3, 12, BRASS); bolt(flange, 12, 12, BRASS);
        savePng("st16_valve_flange", flange);

        // Cutout chamber glass
        BufferedImage glass = img();
        frame(glass, 0, 0, 15, 15, CYAN[4], CYAN[1]);
        px(glass, 1, 1, SNOW[4]); px(glass, 2, 1, CYAN[5]); px(glass, 1, 2, CYAN[5]);
        px(glass, 13, 13, CYAN[3]); px(glass, 12, 14, CYAN[2]);
        savePng("st16_valve_glass", glass);

        // Void relief core (idle deep violet / active glowing occult violet-purple + cyan sparks matching 32x32)
        for (boolean active : new boolean[]{false, true}) {
            BufferedImage core = DarkOccult16.frostedGlass16(VIOLET, active);
            if (active) {
                // Deep occult purple border framing bright glowing violet vortex + cryo-cyan sparks
                frame(core, 0, 0, 15, 15, VIOLET[2], VIOLET[0]);
                rect(core, 5, 5, 10, 10, VIOLET[5]);
                rect(core, 6, 6, 9, 9, VIOLET[6]);
                px(core, 3, 4, CYAN[6]); px(core, 4, 5, CYAN[5]);
                px(core, 12, 4, CYAN[5]); px(core, 11, 5, CYAN[6]);
                px(core, 4, 11, CYAN[5]); px(core, 5, 12, CYAN[6]);
                px(core, 11, 10, CYAN[6]); px(core, 10, 11, CYAN[5]);
                px(core, 7, 7, CYAN[6]); px(core, 8, 8, CYAN[5]);
            }
            savePng(active ? "st16_valve_core_active" : "st16_valve_core", core);
        }

        // Exhaust relief chimney (idle / active)
        for (boolean active : new boolean[]{false, true}) {
            BufferedImage ch = DarkOccult16.bevelPlate(IRON, false);
            frame(ch, 0, 0, 15, 15, BRONZE[5], IRON[0]);
            for (int y = 3; y <= 12; y += 3) {
                hline(ch, 2, 13, y, IRON[0]);
                hline(ch, 3, 12, y + 1, active ? VIOLET[4] : CYAN[1]);
                if (active) {
                    px(ch, 5, y + 1, CYAN[5]);
                    px(ch, 10, y + 1, CYAN[5]);
                }
            }
            savePng(active ? "st16_valve_chimney_active" : "st16_valve_chimney", ch);
        }

        // 4 Models: standalone/attached x idle/active
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_void_valve_16px.json"), buildVoidValveModel(false, false));
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_void_valve_16px_active.json"), buildVoidValveModel(false, true));
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_void_valve_16px_attached.json"), buildVoidValveModel(true, false));
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_void_valve_16px_attached_active.json"), buildVoidValveModel(true, true));

        // 16-variant blockstate
        StringBuilder bs = new StringBuilder("{\n  \"variants\": {\n");
        String[] facings = {"north", "east", "south", "west"};
        int[] rotYs = {0, 90, 180, 270};
        boolean first = true;
        for (int f = 0; f < 4; f++) {
            for (boolean attached : new boolean[]{false, true}) {
                for (boolean active : new boolean[]{false, true}) {
                    if (!first) bs.append(",\n");
                    first = false;
                    String m = "cryo_void_valve_16px" + (attached ? "_attached" : "") + (active ? "_active" : "");
                    bs.append("    \"facing=").append(facings[f])
                      .append(",attached=").append(attached)
                      .append(",active=").append(active)
                      .append("\": {\"model\": \"golem_logix:block/").append(m).append("\"");
                    if (rotYs[f] != 0) bs.append(", \"y\": ").append(rotYs[f]);
                    bs.append("}");
                }
            }
        }
        bs.append("\n  }\n}\n");
        writeJson(BS_DIR.resolve("cryo_void_valve_16px.json"), bs.toString());
        writeItemParent("cryo_void_valve_16px", "cryo_void_valve_16px_active");
        writeItemDef("cryo_void_valve_16px");
    }

    static String buildVoidValveModel(boolean attached, boolean active) {
        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "st16_valve_body");
        tex.put("front", NS + (active ? "st16_valve_front_active" : "st16_valve_front"));
        tex.put("body", NS + "st16_valve_body");
        tex.put("flange", NS + "st16_valve_flange");
        tex.put("glass", NS + "st16_valve_glass");
        tex.put("core", NS + (active ? "st16_valve_core_active" : "st16_valve_core"));
        tex.put("chimney", NS + (active ? "st16_valve_chimney_active" : "st16_valve_chimney"));
        tex.put("iron", NS + "j16_iron");
        tex.put("brass", NS + "j16_brass");
        tex.put("copper", NS + "j16_copper");

        List<El> els = new ArrayList<>();
        // Foot plinth [3,0,3]..[13,2,13]
        els.add(new El(3, 0, 3, 13, 2, 13).all("iron"));
        // Lower cassette workbench housing [3,2,3]..[13,6,13]
        els.add(new El(3, 2, 3, 13, 6, 13).sides("front", "body", "body", "body", "brass", null));
        // Protruding front brass cassette lip [4,2,2]..[12,5,3]
        els.add(new El(4, 2, 2, 12, 5, 3).sides("front", null, "brass", "brass", "brass", "brass"));
        // Central relief chamber: 4 aged-brass pillars [4,6,4]..[5,12,5] etc.
        els.add(new El(4, 6, 4, 5, 12, 5).all("brass"));
        els.add(new El(11, 6, 4, 12, 12, 5).all("brass"));
        els.add(new El(4, 6, 11, 5, 12, 12).all("brass"));
        els.add(new El(11, 6, 11, 12, 12, 12).all("brass"));
        // Cutout glass chamber walls [5,6,5]..[11,12,11]
        els.add(new El(5, 6, 5, 11, 12, 5).face("north", "glass", new double[]{0, 0, 16, 16}).face("south", "glass", new double[]{0, 0, 16, 16}));
        els.add(new El(5, 6, 11, 11, 12, 11).face("north", "glass", new double[]{0, 0, 16, 16}).face("south", "glass", new double[]{0, 0, 16, 16}));
        els.add(new El(5, 6, 5, 5, 12, 11).face("west", "glass", new double[]{0, 0, 16, 16}).face("east", "glass", new double[]{0, 0, 16, 16}));
        els.add(new El(11, 6, 5, 11, 12, 11).face("west", "glass", new double[]{0, 0, 16, 16}).face("east", "glass", new double[]{0, 0, 16, 16}));
        // Inner glowing void crystal core [7,7,7]..[9,11,9]
        els.add(new El(7, 7, 7, 9, 11, 9).all("core", active ? 15 : 4));
        // Upper relief cap & tapered vent chimney
        els.add(new El(4, 12, 4, 12, 14, 12).sides("iron", "iron", "iron", "iron", "brass", "iron"));
        els.add(new El(6, 14, 6, 10, 16, 10).sides("chimney", "chimney", "chimney", "chimney", "core", null)
                .face("up", "core", new double[]{4, 4, 12, 12}, active ? 15 : 0));

        if (attached) {
            // Side-mounted flush wall flange against z=16 (copper_drive_bay_16px side!)
            els.add(new El(3, 4, 14, 13, 13, 16).all("flange"));
            els.add(new El(5, 6, 12, 11, 11, 14).all("copper"));
        } else {
            // Rear closed iron valve cap
            els.add(new El(5, 6, 13, 11, 11, 14).all("flange"));
        }
        return buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, els);
    }

    // =========================================================================
    // 3. COPPER REEL REWINDER 16PX (DARKENED R1 REVISION!)
    // =========================================================================

    static void genReelRewinder() throws IOException {
        savePng("rew16_front", rewFront(false));
        savePng("rew16_front_active", rewFront(true));
        savePng("rew16_side", rewSide());
        savePng("rew16_back", rewBack());
        savePng("rew16_top", rewTop());
        savePng("rew16_deck", rewDeck());
        savePng("rew16_head", rewHead(false));
        savePng("rew16_head_active", rewHead(true));

        String bs = "{\n"
                + "  \"variants\": {\n"
                + "    \"facing=north,active=false\": {\"model\": \"golem_logix:block/copper_reel_rewinder_16px\"},\n"
                + "    \"facing=north,active=true\":  {\"model\": \"golem_logix:block/copper_reel_rewinder_16px_active\"},\n"
                + "    \"facing=east,active=false\":  {\"model\": \"golem_logix:block/copper_reel_rewinder_16px\", \"y\": 90},\n"
                + "    \"facing=east,active=true\":   {\"model\": \"golem_logix:block/copper_reel_rewinder_16px_active\", \"y\": 90},\n"
                + "    \"facing=south,active=false\": {\"model\": \"golem_logix:block/copper_reel_rewinder_16px\", \"y\": 180},\n"
                + "    \"facing=south,active=true\":  {\"model\": \"golem_logix:block/copper_reel_rewinder_16px_active\", \"y\": 180},\n"
                + "    \"facing=west,active=false\":  {\"model\": \"golem_logix:block/copper_reel_rewinder_16px\", \"y\": 270},\n"
                + "    \"facing=west,active=true\":   {\"model\": \"golem_logix:block/copper_reel_rewinder_16px_active\", \"y\": 270}\n"
                + "  }\n"
                + "}\n";
        writeJson(BS_DIR.resolve("copper_reel_rewinder_16px.json"), bs);

        writeJson(BLOCK_MODEL_DIR.resolve("copper_reel_rewinder_16px.json"), buildRewinderModel(false, false));
        writeJson(BLOCK_MODEL_DIR.resolve("copper_reel_rewinder_16px_active.json"), buildRewinderModel(true, false));
        writeJson(BLOCK_MODEL_DIR.resolve("copper_reel_rewinder_16px_item.json"), buildRewinderModel(true, true));
        writeItemParent("copper_reel_rewinder_16px", "copper_reel_rewinder_16px_item");
        writeItemDef("copper_reel_rewinder_16px");
    }

    static BufferedImage rewFront(boolean active) {
        BufferedImage im = img();
        fillPlate(im, 0, 0, 15, 7, COPPER, false);
        hline(im, 0, 15, 7, BRASS[3]);
        fillPlate(im, 0, 8, 15, 14, COPPER, false);
        rect(im, 0, 15, 15, 15, IRON[1]);
        hline(im, 0, 15, 8, BRASS[5]);
        px(im, 0, 8, BRASS[6]); px(im, 15, 8, BRASS[1]);
        bolt(im, 1, 9, BRASS); bolt(im, 14, 9, BRASS);
        // Aged-brass cassette mouth bezel (x=3..12, y=10..13)
        fillPlate(im, 3, 10, 12, 13, BRASS, false);
        rect(im, 4, 11, 11, 12, IRON[0]);
        hline(im, 4, 11, 13, BRASS[4]);
        // Cyan cryo-status indicators
        int hi = active ? CYAN[5] : CYAN[1], lo = active ? CYAN[3] : CYAN[0];
        px(im, 1, 11, hi); px(im, 2, 11, lo);
        px(im, 14, 11, hi); px(im, 13, 11, lo);
        return im;
    }

    static BufferedImage rewSide() {
        BufferedImage im = img();
        fillWalnut(im, 0, 0, 15, 7);
        hline(im, 0, 15, 4, BRASS[5]); hline(im, 0, 15, 7, BRASS[1]);
        vline(im, 10, 4, 7, BRASS[4]); vline(im, 15, 4, 7, IRON[0]);
        rect(im, 12, 5, 13, 6, IRON[2]); px(im, 12, 5, IRON[5]);
        fillPlate(im, 0, 8, 15, 14, COPPER, false);
        rect(im, 0, 15, 15, 15, IRON[1]);
        hline(im, 0, 15, 8, BRASS[5]);
        // Iron louvered vent framed in aged brass
        fillPlate(im, 4, 10, 11, 13, BRASS, false);
        rect(im, 5, 11, 10, 12, IRON[0]);
        hline(im, 5, 10, 12, IRON[2]);
        px(im, 2, 13, WEATHERED[2]); px(im, 13, 13, OXIDIZED[2]);
        return im;
    }

    static BufferedImage rewBack() {
        BufferedImage im = img();
        fillWalnut(im, 0, 0, 15, 7);
        fillPlate(im, 1, 4, 14, 7, BRASS, false);
        fillWalnut(im, 2, 5, 13, 6);
        fillPlate(im, 0, 8, 15, 14, COPPER, false);
        rect(im, 0, 15, 15, 15, IRON[1]);
        hline(im, 0, 15, 8, BRASS[5]);
        fillPlate(im, 5, 10, 10, 13, IRON, false);
        rect(im, 7, 11, 8, 12, CYAN[4]);
        return im;
    }

    static BufferedImage rewTop() {
        BufferedImage im = img();
        fillPlate(im, 0, 0, 15, 15, BRASS, false);
        fillWalnut(im, 2, 2, 13, 13);
        hline(im, 1, 14, 10, BRASS[5]);
        rect(im, 7, 11, 8, 12, IRON[2]); px(im, 7, 11, IRON[5]);
        bolt(im, 2, 2, BRASS); bolt(im, 13, 2, BRASS);
        bolt(im, 2, 13, BRASS); bolt(im, 13, 13, BRASS);
        return im;
    }

    static BufferedImage rewDeck() {
        BufferedImage im = img();
        rect(im, 0, 0, 15, 15, IRON[1]);
        fillPlate(im, 1, 1, 14, 10, BRASS, false);
        fillPlate(im, 2, 2, 13, 9, IRON, false);
        hline(im, 4, 11, 3, IRON[0]);
        px(im, 4, 3, BRASS[4]); px(im, 11, 3, BRASS[4]);
        fillPlate(im, 3, 5, 6, 8, COPPER, false); rect(im, 4, 6, 5, 7, IRON[0]);
        fillPlate(im, 9, 5, 12, 8, COPPER, false); rect(im, 10, 6, 11, 7, IRON[0]);
        rect(im, 7, 5, 8, 8, BRASS[3]); px(im, 7, 5, BRASS[5]);
        return im;
    }

    static BufferedImage rewHead(boolean active) {
        BufferedImage im = DarkOccult16.bevelPlate(IRON, false);
        rect(im, 6, 6, 9, 9, BRASS[4]);
        rect(im, 7, 7, 8, 8, active ? CYAN[5] : CYAN[1]);
        if (active) px(im, 7, 7, CYAN[6]);
        return im;
    }

    static String buildRewinderModel(boolean active, boolean isItem) {
        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "rew16_front");
        tex.put("front", NS + (active ? "rew16_front_active" : "rew16_front"));
        tex.put("side", NS + "rew16_side");
        tex.put("back", NS + "rew16_back");
        tex.put("top", NS + "rew16_top");
        tex.put("deck", NS + "rew16_deck");
        tex.put("head", NS + (active ? "rew16_head_active" : "rew16_head"));
        tex.put("copper", NS + "j16_copper");
        tex.put("brass", NS + "j16_brass");
        tex.put("iron", NS + "j16_iron");
        tex.put("walnut", NS + "j16_walnut");
        if (isItem) tex.put("frost", NS + "j16_frost_glow");

        List<El> els = new ArrayList<>();
        els.add(new El(0, 0, 0, 16, 8, 16).sides("front", "back", "side", "side", "top", "iron"));
        els.add(new El(1, 8, 10, 15, 12, 16).sides("side", "back", "side", "side", "top", "walnut"));
        // Slanted dark-iron & aged-brass tape deck
        els.add(new El(1, 8, 1, 15, 10, 11).rot("x", -22.5, 8, 8, 1)
                .face("north", "brass", new double[]{1, 6, 15, 8})
                .face("south", "brass", new double[]{1, 6, 15, 8})
                .face("east", "brass", new double[]{1, 6, 11, 8})
                .face("west", "brass", new double[]{1, 6, 11, 8})
                .face("up", "deck", new double[]{1, 1, 15, 11})
                .face("down", "iron", new double[]{1, 1, 15, 11}));
        // Read/write head
        int hl = active ? 15 : 0;
        els.add(new El(7, 10, 2, 9, 11, 4).rot("x", -22.5, 8, 8, 1)
                .face("north", "head", new double[]{7, 7, 9, 8}, hl)
                .face("south", "head", new double[]{7, 7, 9, 8}, 0)
                .face("east", "head", new double[]{7, 7, 9, 8}, 0)
                .face("west", "head", new double[]{7, 7, 9, 8}, 0)
                .face("up", "head", new double[]{7, 7, 9, 9}, hl));

        if (isItem) {
            // Static dark-copper/aged-brass cross-reels + cyan tape core + brass crank + protruding cassette
            for (int rx : new int[]{3, 10}) {
                els.add(new El(rx, 10, 6, rx + 4, 11, 8).rot("x", -22.5, 8, 8, 1).all("copper"));
                els.add(new El(rx + 1, 10, 5, rx + 3, 11, 9).rot("x", -22.5, 8, 8, 1).all("copper"));
                els.add(new El(rx + 1, 11, 6, rx + 3, 12, 8).rot("x", -22.5, 8, 8, 1).all("brass"));
            }
            els.add(new El(7, 12, 11, 8, 14, 12).all("brass"));
            els.add(new El(6, 14, 11, 8, 15, 12).all("brass"));
            els.add(new El(4, 3, 0, 12, 5, 1).sides("brass", "copper", "copper", "copper", "copper", "copper"));
        }
        return buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, els);
    }

    // =========================================================================
    // 4. COPPER TANK 16PX
    // =========================================================================

    static void genCopperTank() throws IOException {
        // Side band (bottom y=0..3 -> v=13..16, top y=13..16 -> v=0..3)
        BufferedImage side = DarkOccult16.bevelPlate(COPPER, false);
        // Top collar (v=0..2)
        fillPlate(side, 0, 0, 15, 2, COPPER, false);
        hline(side, 0, 15, 0, BRASS[5]);
        hline(side, 0, 15, 2, IRON[1]);
        // Bottom foot & copper plinth (v=13..15)
        fillPlate(side, 0, 13, 15, 14, COPPER, false);
        hline(side, 0, 15, 13, BRASS[5]);
        rect(side, 0, 15, 15, 15, IRON[1]);
        px(side, 3, 1, BRASS[5]); px(side, 12, 1, BRASS[5]);
        px(side, 3, 14, BRASS[5]); px(side, 12, 14, BRASS[5]);
        savePng("st16_tank_side", side);

        // Lid / base plate (dark copper + bolted cast-iron hatch)
        BufferedImage lid = DarkOccult16.bevelPlate(COPPER, false);
        frame(lid, 0, 0, 15, 15, BRASS[4], IRON[0]);
        fillPlate(lid, 3, 3, 12, 12, IRON, true);
        rect(lid, 7, 7, 8, 8, BRASS[4]);
        savePng("st16_tank_lid", lid);

        // Corner pillar (cast iron tie-rod + aged-brass collars at y=3 & y=12)
        BufferedImage pil = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean left = (x & 1) == 0;
                int c = left ? IRON[4] : IRON[2];
                if (y == 3 || y == 12) c = left ? BRASS[5] : BRASS[2];
                px(pil, x, y, c);
            }
        }
        savePng("st16_tank_pillar", pil);

        // Clear cutout glass pane (1px frosted border + crisp diagonal shine, 100% transparent center)
        BufferedImage gl = img();
        for (int x = 2; x <= 13; x++) {
            px(gl, x, 3, CYAN[4]);
            px(gl, x, 12, CYAN[2]);
        }
        for (int y = 3; y <= 12; y++) {
            px(gl, 2, y, CYAN[4]);
            px(gl, 13, y, CYAN[2]);
        }
        px(gl, 2, 3, SNOW[4]); px(gl, 3, 3, CYAN[5]); px(gl, 2, 4, CYAN[5]);
        px(gl, 4, 5, SNOW[4]); px(gl, 5, 4, CYAN[5]);
        px(gl, 11, 10, CYAN[5]); px(gl, 10, 11, SNOW[3]);
        savePng("st16_tank_glass", gl);

        // Pressure gauge dial face (aged brass ring + cream/dark face + scale ticks)
        BufferedImage gauge = img();
        fillPlate(gauge, 0, 0, 15, 15, BRASS, false);
        rect(gauge, 2, 2, 13, 13, PAPER[4]);
        frame(gauge, 2, 2, 13, 13, IRON[1], PAPER[5]);
        // Tick marks
        px(gauge, 7, 3, IRON[0]); px(gauge, 8, 3, IRON[0]);
        px(gauge, 3, 7, IRON[0]); px(gauge, 12, 7, CRIMSON[4]);
        px(gauge, 4, 4, IRON[1]); px(gauge, 11, 4, CRIMSON[3]);
        px(gauge, 4, 11, IRON[1]); px(gauge, 11, 11, CRIMSON[4]);
        // Center pivot pin
        rect(gauge, 7, 7, 8, 8, BRASS[4]);
        savePng("st16_tank_gauge", gauge);

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "st16_tank_side");
        tex.put("side", NS + "st16_tank_side");
        tex.put("lid", NS + "st16_tank_lid");
        tex.put("pillar", NS + "st16_tank_pillar");
        tex.put("glass", NS + "st16_tank_glass");
        tex.put("gauge", NS + "st16_tank_gauge");
        tex.put("brass", NS + "j16_brass");
        tex.put("iron", NS + "j16_iron");

        List<El> els = new ArrayList<>();
        // Base plinth [1,0,1]..[15,3,15] & top cap [1,13,1]..[15,16,15]
        els.add(new El(1, 0, 1, 15, 3, 15).sides("side", "side", "side", "side", "lid", "lid"));
        els.add(new El(1, 13, 1, 15, 16, 15).sides("side", "side", "side", "side", "lid", "lid"));
        // 4 corner tie-rod pillars [1,3,1]..[2,13,2] etc.
        els.add(new El(1, 3, 1, 2, 13, 2).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new El(14, 3, 1, 15, 13, 2).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new El(1, 3, 14, 2, 13, 15).sides("pillar", "pillar", "pillar", "pillar", null, null));
        els.add(new El(14, 3, 14, 15, 13, 15).sides("pillar", "pillar", "pillar", "pillar", null, null));
        // 4 cutout glass walls
        double[] guv = {2, 3, 14, 13};
        els.add(new El(2, 3, 2, 14, 13, 2).face("north", "glass", guv).face("south", "glass", guv));
        els.add(new El(2, 3, 14, 14, 13, 14).face("north", "glass", guv).face("south", "glass", guv));
        els.add(new El(2, 3, 2, 2, 13, 14).face("west", "glass", guv).face("east", "glass", guv));
        els.add(new El(14, 3, 2, 14, 13, 14).face("west", "glass", guv).face("east", "glass", guv));
        // North & South aged-brass gauge housings centered at (8,8) so CopperTankRenderer needle at z=1.24 / 14.76 clears cleanly!
        els.add(new El(6, 6, 1.35, 10, 10, 2).sides("gauge", "iron", "brass", "brass", "brass", "brass")
                .face("north", "gauge", new double[]{0, 0, 16, 16}));
        els.add(new El(6, 6, 14, 10, 10, 14.65).sides("iron", "gauge", "brass", "brass", "brass", "brass")
                .face("south", "gauge", new double[]{0, 0, 16, 16}));

        writeJson(BLOCK_MODEL_DIR.resolve("copper_tank_16px.json"),
                buildModel("minecraft:cutout", false, null, tex, els));
        writeJson(BS_DIR.resolve("copper_tank_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/copper_tank_16px\"}\n  }\n}\n");
        writeItemParent("copper_tank_16px", "copper_tank_16px");
        writeItemDef("copper_tank_16px");
    }

    // =========================================================================
    // 5. ANALOG TERMINAL 16PX (MINE HOIST BOOTH - WITH FULL ENCLOSED ROOF!)
    // =========================================================================

    static void genAnalogTerminal() throws IOException {
        // Front trim & roof fascia
        BufferedImage fr = DarkOccult16.bevelPlate(COPPER, false);
        hline(fr, 0, 15, 0, BRASS[5]); hline(fr, 0, 15, 1, IRON[1]);
        hline(fr, 0, 15, 14, IRON[2]); hline(fr, 0, 15, 15, IRON[0]);
        // 3 vertical status gems on left pillar (x=14..15 in model -> u=0..1 on north!)
        px(fr, 0, 5, IRON[3]); px(fr, 1, 5, IRON[2]);
        px(fr, 0, 7, CYAN[5]); px(fr, 1, 7, CYAN[4]);
        px(fr, 0, 9, IRON[3]); px(fr, 1, 9, IRON[2]);
        savePng("st16_hoist_front", fr);

        // Side wall (dark walnut panel framed in dark copper & cast iron)
        BufferedImage side = DarkOccult16.bevelPlate(COPPER, false);
        fillWalnut(side, 2, 2, 13, 13);
        frame(side, 2, 2, 13, 13, IRON[0], WALNUT[5]);
        hline(side, 1, 14, 7, BRASS[4]);
        hline(side, 1, 14, 8, BRASS[2]);
        savePng("st16_hoist_side", side);

        // Back wall (dark cast-iron & copper with glowing cyan network conduit)
        BufferedImage back = DarkOccult16.bevelPlate(IRON, false);
        frame(back, 0, 0, 15, 15, COPPER[4], IRON[0]);
        fillPlate(back, 5, 8, 10, 13, BRONZE, false);
        rect(back, 7, 10, 8, 11, CYAN[5]);
        DarkOccult16.runeGlyph(back, 5, 2, 0, CYAN);
        savePng("st16_hoist_back", back);

        // Full Enclosed Booth Roof Top (dark iron & copper cornice with inset skylight & brass cross-ribs!)
        BufferedImage top = DarkOccult16.bevelPlate(COPPER, false);
        frame(top, 0, 0, 15, 15, BRASS[5], IRON[0]);
        fillPlate(top, 2, 2, 13, 13, IRON, false);
        // Inset frosted cyan skylight & hoist vent grille
        rect(top, 4, 4, 11, 11, CYAN[2]);
        frame(top, 4, 4, 11, 11, BRASS[5], IRON[0]);
        for (int i = 5; i <= 10; i++) {
            px(top, i, 7, BRASS[4]); px(top, i, 8, IRON[1]);
            px(top, 7, i, BRASS[4]); px(top, 8, i, IRON[1]);
        }
        px(top, 5, 5, CYAN[5]); px(top, 10, 5, CYAN[5]);
        px(top, 5, 10, CYAN[4]); px(top, 10, 10, CYAN[4]);
        savePng("st16_hoist_top", top);

        // Sloped 3-window console surface
        BufferedImage con = DarkOccult16.walnutPlanks();
        frame(con, 0, 0, 15, 15, BRASS[5], BRASS[1]);
        // 3 dark iron recessed item slots along top half (y=2..7)
        for (int x0 : new int[]{2, 6, 10}) {
            rect(con, x0, 2, x0 + 2, 7, IRON[0]);
            frame(con, x0, 2, x0 + 2, 7, BRASS[4], IRON[2]);
        }
        // Lower-left dial pad & lower-right cyan confirm button
        rect(con, 2, 10, 5, 13, IRON[1]);
        rect(con, 9, 10, 13, 13, CYAN[4]);
        px(con, 10, 11, CYAN[6]);
        savePng("st16_hoist_console", con);

        // Right lower rune panel
        BufferedImage rune = DarkOccult16.bevelPlate(IRON, false);
        frame(rune, 1, 1, 14, 14, BRASS[4], IRON[0]);
        DarkOccult16.runeGlyph(rune, 5, 5, 2, CYAN);
        savePng("st16_hoist_rune", rune);

        // Cryo conduit tube
        BufferedImage tube = DarkOccult16.frostedGlass16(CYAN, true);
        hline(tube, 0, 15, 0, BRASS[5]); hline(tube, 0, 15, 15, BRASS[2]);
        hline(tube, 0, 15, 7, BRASS[4]); hline(tube, 0, 15, 8, IRON[1]);
        savePng("st16_hoist_tube", tube);

        // Iron hoist chain texture
        BufferedImage chain = img();
        fillPlate(chain, 0, 0, 15, 15, IRON, false);
        for (int y = 0; y < 16; y += 4) {
            rect(chain, 5, y, 10, y + 2, IRON[5]);
            rect(chain, 6, y + 1, 9, y + 1, IRON[0]);
        }
        savePng("st16_hoist_chain", chain);

        writeFacing4Blockstate("analog_terminal_16px", "analog_terminal_16px");
        writeItemDef("analog_terminal_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "st16_hoist_side");
        tex.put("front", NS + "st16_hoist_front");
        tex.put("side", NS + "st16_hoist_side");
        tex.put("back", NS + "st16_hoist_back");
        tex.put("top", NS + "st16_hoist_top");
        tex.put("console", NS + "st16_hoist_console");
        tex.put("rune", NS + "st16_hoist_rune");
        tex.put("tube", NS + "st16_hoist_tube");
        tex.put("copper", NS + "j16_copper");
        tex.put("brass", NS + "j16_brass");
        tex.put("iron", NS + "j16_iron");
        tex.put("walnut", NS + "j16_walnut");
        tex.put("frost", NS + "j16_frost_glow");

        List<El> els = new ArrayList<>();
        // 1. Base plinth floor [0,0,0]..[16,2,16]
        els.add(new El(0, 0, 0, 16, 2, 16).sides("front", "back", "side", "side", "iron", "iron"));
        // 2. FULL ENCLOSED STRUCTURAL BOOTH ROOF [0,14,0]..[16,16,16] (supports blocks/pipes above!)
        els.add(new El(0, 14, 0, 16, 16, 16).sides("front", "back", "side", "side", "top", "iron"));
        // 3. Solid Back Wall [0,2,14]..[16,14,16]
        els.add(new El(0, 2, 14, 16, 14, 16).sides("walnut", "back", "side", "side", null, null));
        // 4. Left Outer Wall (+X hoist shaft side) [14,2,2]..[16,14,14] + Front-Left Corner Post [14,2,0]..[16,14,2]
        els.add(new El(14, 2, 2, 16, 14, 14).sides(null, null, "side", "walnut", null, null));
        els.add(new El(14, 2, 0, 16, 14, 2).sides("front", "copper", "side", "copper", null, null));
        // 5. Front-Right Corner Structural Post [0,2,0]..[1,14,1] (supports roof cleanly while keeping diorama open!)
        els.add(new El(0, 2, 0, 1, 14, 1).all("copper"));
        // 6. Back-Right Pillar [0,2,13]..[2,14,14] & Lower Right Rune Wall [0,2,7]..[2,7,13]
        els.add(new El(0, 2, 13, 2, 14, 14).all("copper"));
        els.add(new El(0, 2, 7, 2, 7, 13).sides("walnut", null, "walnut", "rune", null, null));
        // 7. Hoist Shaft Guide Rails & Overhead Pulley Crossbeam (viewer's LEFT: X=9..14)
        els.add(new El(9, 2, 4, 10, 14, 5).all("brass"));
        els.add(new El(13, 2, 4, 14, 14, 5).all("brass"));
        els.add(new El(9, 12, 2, 14, 14, 4).all("iron"));
        // Sloped unloading ramp at bottom of shaft
        els.add(new El(9, 1, 0, 14, 2, 4).rot("x", -22.5, 11.5, 1.5, 2).sides("brass", "walnut", "brass", "brass", "walnut", "iron"));
        // 8. Operator Deck [1,6,5]..[9,7,14] + Lever Housing [6,7,5]..[8,8,7]
        els.add(new El(1, 6, 5, 9, 7, 14).sides("copper", null, "copper", "copper", "walnut", "iron"));
        els.add(new El(6, 7, 5, 8, 8, 7).all("brass"));
        // 9. Glowing Cryo-Source Conduit Column at back-right [1,7,12]..[2,14,13]
        els.add(new El(1, 7, 12, 2, 14, 13).all("tube", 12));
        // 10. Lower Sloped 3-Window Console [1,2,1]..[8,4,7] (-22.5 deg)
        els.add(new El(1, 2, 1, 8, 4, 7).rot("x", -22.5, 4.5, 3.5, 4.0)
                .face("up", "console", new double[]{0, 0, 16, 16})
                .face("north", "brass").face("south", "brass")
                .face("east", "brass").face("west", "brass").face("down", "iron"));

        writeJson(BLOCK_MODEL_DIR.resolve("analog_terminal_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, els));

        // Item model adds static hoist crate, pulley wheel & winch drum preview
        List<El> itemEls = new ArrayList<>(els);
        itemEls.add(new El(10, 3, 2, 13, 6, 5).all("walnut")); // hoist crate
        itemEls.add(new El(11, 6, 3, 12, 12, 4).all("iron"));  // hoist chain
        itemEls.add(new El(10, 11, 1, 13, 14, 2).all("brass")); // pulley wheel
        itemEls.add(new El(2, 10, 9, 7, 13, 12).all("brass"));  // winch drum
        writeJson(ITEM_MODEL_DIR.resolve("analog_terminal_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, itemEls));
    }

    // =========================================================================
    // 6. CRAFTING TERMINAL 16PX (DARKENED R1 REVISION + FULL ENCLOSED ROOF!)
    // =========================================================================

    static void genCraftingTerminal() throws IOException {
        // ft16_front.png + ft16_front_glow.png
        BufferedImage front = img(), frontGlow = img();
        fillPlate(front, 0, 0, 15, 8, COPPER, false);
        hline(front, 0, 15, 0, BRASS[5]); hline(front, 0, 15, 1, BRASS[2]);
        bolt(front, 1, 3, BRASS); bolt(front, 14, 3, BRASS);
        bolt(front, 1, 7, BRASS); bolt(front, 14, 7, BRASS);
        px(front, 2, 5, WEATHERED[3]); px(front, 13, 4, WEATHERED[3]);
        // Lower counter drawer front (rows y=9..15 corresponding to block y=0..7!)
        fillPlate(front, 0, 9, 15, 15, IRON, false);
        frame(front, 0, 9, 15, 15, BRASS[5], IRON[0]);
        fillWalnut(front, 2, 10, 13, 14);
        frame(front, 2, 10, 13, 14, WALNUT[0], WALNUT[5]);
        // Aged-brass drawer pull
        hline(front, 6, 9, 12, BRASS[6]); hline(front, 6, 9, 13, BRASS[2]);
        // Glowing cyan cryo-gems flanking drawer
        px(front, 3, 12, CYAN[5]); px(front, 3, 13, CYAN[2]);
        px(front, 12, 12, CYAN[5]); px(front, 12, 13, CYAN[2]);
        px(frontGlow, 3, 12, CYAN[6]); px(frontGlow, 12, 12, CYAN[6]);
        savePng("ft16_front", front);
        savePng("ft16_front_glow", frontGlow);

        // ft16_side.png
        BufferedImage side = img();
        fillPlate(side, 0, 0, 15, 8, COPPER, false);
        hline(side, 0, 15, 0, BRASS[5]); hline(side, 0, 15, 1, IRON[1]);
        fillPlate(side, 0, 9, 15, 15, COPPER, false);
        fillWalnut(side, 2, 10, 13, 14);
        frame(side, 2, 10, 13, 14, WALNUT[0], WALNUT[5]);
        hline(side, 1, 14, 12, BRASS[4]); hline(side, 1, 14, 13, BRASS[1]);
        savePng("ft16_side", side);

        // ft16_back.png + ft16_back_glow.png
        BufferedImage back = DarkOccult16.bevelPlate(IRON, true), backGlow = img();
        frame(back, 0, 0, 15, 15, COPPER[4], IRON[0]);
        fillPlate(back, 5, 9, 10, 14, BRONZE, false);
        rect(back, 7, 11, 8, 12, CYAN[4]); px(back, 7, 11, CYAN[6]);
        rect(backGlow, 7, 11, 8, 12, CYAN[5]); px(backGlow, 7, 11, CYAN[6]);
        bolt(back, 2, 2, BRASS); bolt(back, 13, 2, BRASS);
        savePng("ft16_back", back);
        savePng("ft16_back_glow", backGlow);

        // ft16_deck_top.png: bright aged-brass-trimmed 3x3 crafting grid (x=6..14, y=1..9) + cast-iron anvil hearth (x=1..5)
        BufferedImage deck = DarkOccult16.bevelPlate(BRASS, false);
        fillWalnut(deck, 1, 10, 14, 14);
        fillPlate(deck, 1, 1, 5, 9, IRON, false);
        px(deck, 2, 2, COPPER[4]); px(deck, 4, 2, COPPER[4]);
        px(deck, 2, 8, BRASS[4]); px(deck, 4, 8, BRASS[4]);
        // Prominent bright aged-brass 3x3 crafting grid trim around 9 recessed dark walnut cells
        rect(deck, 5, 0, 15, 10, BRASS[4]);
        frame(deck, 5, 0, 15, 10, BRASS[6], BRASS[2]);
        for (int cy = 0; cy < 3; cy++) {
            for (int cx = 0; cx < 3; cx++) {
                int bx = 6 + cx * 3, by = 1 + cy * 3;
                px(deck, bx, by, WALNUT[4]);     px(deck, bx + 1, by, WALNUT[3]);
                px(deck, bx, by + 1, WALNUT[2]); px(deck, bx + 1, by + 1, WALNUT[1]);
                // Crisp bright aged-brass divider bars between cells
                px(deck, bx + 2, by, BRASS[5]); px(deck, bx + 2, by + 1, BRASS[4]);
                px(deck, bx, by + 2, BRASS[5]); px(deck, bx + 1, by + 2, BRASS[4]); px(deck, bx + 2, by + 2, BRASS[6]);
            }
        }
        savePng("ft16_deck_top", deck);

        // ft16_roof_top.png: FULL ENCLOSED BOOTH ROOF with crisp frosted-cyan skylight & aged-brass cross-mullions (grid moved to counter!)
        BufferedImage roof = DarkOccult16.bevelPlate(COPPER, false);
        frame(roof, 0, 0, 15, 15, BRASS[5], IRON[0]);
        fillPlate(roof, 2, 2, 13, 13, IRON, false);
        // Frosted cryo-cyan skylight with aged-brass cross-mullions (x=4..11, y=4..11)
        rect(roof, 4, 4, 11, 11, CYAN[2]);
        frame(roof, 4, 4, 11, 11, BRASS[5], BRONZE[1]);
        rect(roof, 5, 5, 10, 10, CYAN[3]);
        px(roof, 5, 5, SNOW[4]); px(roof, 6, 5, CYAN[5]); px(roof, 5, 6, CYAN[5]);
        px(roof, 9, 9, CYAN[4]); px(roof, 10, 10, CYAN[4]);
        for (int i = 4; i <= 11; i++) {
            px(roof, i, 7, BRASS[5]); px(roof, i, 8, BRONZE[1]);
            px(roof, 7, i, BRASS[5]); px(roof, 8, i, BRONZE[1]);
        }
        px(roof, 7, 7, BRASS[6]);
        bolt(roof, 2, 2, BRASS); bolt(roof, 13, 2, BRASS);
        bolt(roof, 2, 13, BRASS); bolt(roof, 13, 13, BRASS);
        savePng("ft16_roof_top", roof);

        // ft16_frost_core.png + ft16_frost_core_glow.png
        BufferedImage core = DarkOccult16.bevelPlate(IRON, false), coreGlow = img();
        frame(core, 5, 2, 10, 5, BRASS[5], IRON[0]);
        rect(core, 6, 3, 9, 4, CYAN[4]); px(core, 7, 3, CYAN[6]); px(core, 8, 4, CYAN[5]);
        rect(coreGlow, 6, 3, 9, 4, CYAN[5]); px(coreGlow, 7, 3, CYAN[6]);
        frame(core, 4, 8, 11, 13, BRASS[5], IRON[0]);
        rect(core, 5, 9, 10, 12, CYAN[4]); rect(core, 6, 10, 9, 11, CYAN[6]);
        rect(coreGlow, 5, 9, 10, 12, CYAN[5]); rect(coreGlow, 6, 10, 9, 11, CYAN[6]);
        savePng("ft16_frost_core", core);
        savePng("ft16_frost_core_glow", coreGlow);

        // ft16_anvil.png
        BufferedImage anvil = DarkOccult16.bevelPlate(IRON, false);
        for (int y = 0; y < 16; y += 4) {
            hline(anvil, 0, 15, y, IRON[5]);
            hline(anvil, 0, 15, y + 3, IRON[0]);
        }
        savePng("ft16_anvil", anvil);

        writeFacing4Blockstate("crafting_terminal_16px", "crafting_terminal_16px");
        writeItemDef("crafting_terminal_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "ft16_front");
        tex.put("front", NS + "ft16_front");
        tex.put("side", NS + "ft16_side");
        tex.put("back", NS + "ft16_back");
        tex.put("deck", NS + "ft16_deck_top");
        tex.put("roof", NS + "ft16_roof_top");
        tex.put("core", NS + "ft16_frost_core");
        tex.put("anvil", NS + "ft16_anvil");
        tex.put("copper", NS + "j16_copper");
        tex.put("brass", NS + "j16_brass");
        tex.put("walnut", NS + "j16_walnut");
        tex.put("iron", NS + "j16_iron");

        List<El> base = new ArrayList<>();
        // Lower front console counter [0,0,0]..[16,7,16] (lowered from y=10 -> y=7 so smith torso & hammer stay fully visible!)
        base.add(new El(0, 0, 0, 16, 7, 16).sides("front", "back", "side", "side", "walnut", "iron"));
        // Visible brass-trimmed 3x3 crafting grid & anvil deck on counter top [1,7,1]..[15,8,10]
        base.add(new El(1, 7, 1, 15, 8, 10).sides("brass", "walnut", "brass", "brass", "deck", null));
        // Compact forged mini-anvil on right hearth (y=8..10)
        base.add(new El(2, 8, 3, 5, 9, 6).sides("iron", "iron", "iron", "iron", null, null));
        base.add(new El(2, 9, 3, 5, 10, 6).all("anvil"));
        base.add(new El(1, 9, 4, 2, 10, 5).all("anvil"));
        // Rear smith floor step [2,7,10]..[14,7.5,14]
        base.add(new El(2, 7, 10, 14, 7.5, 14).sides(null, null, null, null, "walnut", null));
        // Slim rear hood side walls & back wall (stop cleanly under roof at y=14, leaving wide view of CopperGolemPuppet!)
        base.add(new El(14, 7, 11, 16, 14, 16).sides("front", "back", "side", "copper", null, null));
        base.add(new El(0, 7, 12, 2, 14, 16).sides("front", "back", "copper", "side", null, null));
        base.add(new El(2, 7, 14, 14, 14, 16).sides("copper", "back", null, null, null, null));
        // Recessed glowing cyan frost core window on rear wall [5,9,13]..[11,13,14]
        base.add(new El(5, 9, 13, 11, 13, 14)
                .face("north", "core", new double[]{5, 2, 11, 6}, 14)
                .face("east", "brass").face("west", "brass").face("up", "brass").face("down", "brass"));
        // 1x1 FRONT CORNER PILLARS (y=7..14)
        base.add(new El(0, 7, 0, 1, 14, 1).sides("copper", "copper", "brass", "copper", null, null));
        base.add(new El(15, 7, 0, 16, 14, 1).sides("copper", "copper", "copper", "brass", null, null));
        // FULL ENCLOSED SKYLIGHT ROOF (y=14..16)
        base.add(new El(0, 14, 0, 16, 16, 16).sides("front", "back", "side", "side", "roof", "iron"));

        writeJson(BLOCK_MODEL_DIR.resolve("crafting_terminal_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, base));

        // Item model: enclosed booth + static brass drive gear preview (no chibi golem!)
        List<El> itemEls = new ArrayList<>(base);
        itemEls.add(new El(1, 9, 8, 2, 13, 12).all("brass"));
        itemEls.add(new El(1, 10, 9, 3, 12, 11).all("iron"));
        writeJson(ITEM_MODEL_DIR.resolve("crafting_terminal_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, itemEls));
    }

    // =========================================================================
    // 7. SECURITY TERMINAL 16PX (DARK CAST-IRON & AGED-BRASS VAULT BOOTH)
    // =========================================================================

    static void genSecurityTerminal() throws IOException {
        // Front lower vault door & upper roof fascia
        BufferedImage fr = DarkOccult16.bevelPlate(IRON, false);
        hline(fr, 0, 15, 0, BRASS[5]); hline(fr, 0, 15, 1, IRON[1]);
        // Glowing cyan crest gem centered on lintel (y=0..1, x=7..8)
        rect(fr, 7, 0, 8, 1, CYAN[5]);
        // Lower vault door panel (y=10..15)
        fillPlate(fr, 0, 10, 15, 15, IRON, false);
        frame(fr, 0, 10, 15, 15, BRASS[5], IRON[0]);
        // Card slot slit in center (x=7..8, y=12..13)
        rect(fr, 7, 11, 8, 14, BRASS[4]);
        vline(fr, 7, 12, 13, IRON[0]);
        // Dial socket on viewer's left (model X=12 -> north u=3..4)
        rect(fr, 2, 11, 5, 14, BRONZE[3]);
        frame(fr, 2, 11, 5, 14, BRASS[5], IRON[0]);
        // Semaphore bay on viewer's right (model X=3..5 -> north u=11..13)
        rect(fr, 10, 11, 14, 14, IRON[1]);
        frame(fr, 10, 11, 14, 14, BRASS[4], IRON[0]);
        savePng("st16_sec_front", fr);

        // Armored side wall with prominent aged-brass vault-wheel medallion relief (not flat black!)
        BufferedImage side = DarkOccult16.bevelPlate(IRON, true);
        frame(side, 0, 0, 15, 15, BRASS[4], IRON[0]);
        frame(side, 1, 1, 14, 14, BRONZE[3], IRON[1]);
        // Upper armored viewing slit (y=2..3)
        rect(side, 4, 2, 11, 3, IRON[0]);
        hline(side, 4, 11, 2, BRASS[5]);
        // Corner aged-brass vault bolts
        bolt(side, 2, 2, BRASS); bolt(side, 13, 2, BRASS);
        bolt(side, 2, 13, BRASS); bolt(side, 13, 13, BRASS);
        // Aged-brass vault-wheel medallion centered at (7.5, 9.0)
        for (int y = 4; y <= 14; y++) {
            for (int x = 2; x <= 13; x++) {
                double dx = x - 7.5, dy = y - 9.0;
                double r = Math.hypot(dx, dy);
                if (r >= 4.2 && r <= 5.2) {
                    px(side, x, y, (dx + dy < 0) ? BRONZE[1] : IRON[0]);
                } else if (r >= 3.1 && r < 4.2) {
                    px(side, x, y, (dx + dy < 0) ? BRASS[6] : BRASS[3]);
                } else if (r < 3.1) {
                    px(side, x, y, IRON[1]);
                }
            }
        }
        // 4 radial vault-wheel spokes + raised brass center hub
        hline(side, 4, 11, 9, BRASS[5]);
        vline(side, 7, 6, 12, BRASS[5]);
        vline(side, 8, 6, 12, BRASS[4]);
        rect(side, 7, 8, 8, 10, BRASS[6]);
        px(side, 8, 10, BRONZE[2]);
        savePng("st16_sec_side", side);

        // Back wall
        BufferedImage back = DarkOccult16.bevelPlate(IRON, true);
        frame(back, 0, 0, 15, 15, COPPER[4], IRON[0]);
        DarkOccult16.runeGlyph(back, 5, 5, 3, CYAN);
        savePng("st16_sec_back", back);

        // Roof top
        BufferedImage top = DarkOccult16.bevelPlate(IRON, false);
        frame(top, 0, 0, 15, 15, BRASS[5], IRON[0]);
        fillPlate(top, 3, 3, 12, 12, COPPER, true);
        rect(top, 7, 7, 8, 8, CYAN[4]);
        savePng("st16_sec_top", top);

        // Interior dark-green phosphor security CRT monitor
        BufferedImage crt = DarkOccult16.bevelPlate(IRON, false);
        frame(crt, 2, 2, 13, 13, BRASS[5], IRON[0]);
        rect(crt, 3, 3, 12, 12, CRT_GREEN[0]);
        // Phosphor scanlines & security readout bars
        for (int y = 4; y <= 11; y += 2) hline(crt, 4, 11, y, CRT_GREEN[1]);
        hline(crt, 4, 9, 4, CRT_GREEN[4]);
        hline(crt, 4, 11, 6, CRT_GREEN[3]);
        hline(crt, 4, 7, 8, CRT_GREEN[5]);
        hline(crt, 4, 10, 10, CRT_GREEN[3]);
        px(crt, 11, 4, CRT_GREEN[5]);
        savePng("st16_sec_crt", crt);

        // Red & Green semaphore flag sprites (16x16 dark occult crimson & emerald)
        BufferedImage fRed = DarkOccult16.bevelPlate(CRIMSON, false);
        frame(fRed, 0, 0, 15, 15, BRASS[5], CRIMSON[0]);
        savePng("st16_sec_flag_red", fRed);

        BufferedImage fGrn = DarkOccult16.bevelPlate(CRT_GREEN, false);
        frame(fGrn, 0, 0, 15, 15, BRASS[5], CRT_GREEN[0]);
        savePng("st16_sec_flag_green", fGrn);

        writeFacing4Blockstate("security_terminal_16px", "security_terminal_16px");
        writeItemDef("security_terminal_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "st16_sec_front");
        tex.put("front", NS + "st16_sec_front");
        tex.put("side", NS + "st16_sec_side");
        tex.put("back", NS + "st16_sec_back");
        tex.put("top", NS + "st16_sec_top");
        tex.put("crt", NS + "st16_sec_crt");
        tex.put("iron", NS + "j16_iron");
        tex.put("brass", NS + "j16_brass");
        tex.put("copper", NS + "j16_copper");
        tex.put("walnut", NS + "j16_walnut");
        tex.put("flag_red", NS + "st16_sec_flag_red");
        tex.put("flag_green", NS + "st16_sec_flag_green");

        List<El> els = new ArrayList<>();
        // Lower heavy vault pedestal [0,0,1]..[16,6,16] (SecurityTerminalRenderer dial/card/flags sit at Z=0.88..1.10!)
        els.add(new El(0, 0, 1, 16, 6, 16).sides("front", "back", "side", "side", "walnut", "iron"));
        // Upper enclosed vault roof [0,14,0]..[16,16,16]
        els.add(new El(0, 14, 0, 16, 16, 16).sides("front", "back", "side", "side", "top", "iron"));
        // Back wall with glowing dark-green phosphor CRT screen facing watchman/viewer!
        els.add(new El(0, 6, 13, 16, 14, 16).sides("iron", "back", "side", "side", null, null));
        els.add(new El(4, 7, 12, 12, 13, 13).face("north", "crt", new double[]{0, 0, 16, 16}, 12)
                .face("east", "brass").face("west", "brass").face("up", "brass").face("down", "brass"));
        // Armored side walls & front corner pillars (leaving wide X=2..14, Y=6..14 arch for original CopperGolemPuppet watchman!)
        els.add(new El(0, 6, 1, 2, 14, 13).sides("copper", null, "iron", "side", null, null));
        els.add(new El(14, 6, 1, 16, 14, 13).sides("copper", null, "side", "iron", null, null));
        // Subtle brass counter trim rail across booth sill
        els.add(new El(2, 6, 1, 14, 6.4, 2).all("brass"));

        writeJson(BLOCK_MODEL_DIR.resolve("security_terminal_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, els));

        // Item model adds static vault combination dial + semaphore flags
        List<El> itemEls = new ArrayList<>(els);
        itemEls.add(new El(11, 2, 0, 14, 5, 1).all("brass")); // combination dial
        itemEls.add(new El(2, 4, 0, 5, 5, 1).all("flag_red"));
        itemEls.add(new El(2, 2, 0, 5, 3, 1).all("flag_green"));
        writeJson(ITEM_MODEL_DIR.resolve("security_terminal_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, itemEls));
    }

    // =========================================================================
    // 8. STOCK MANOMETER 16PX (6-FACING DIRECTIONAL CONSOLE!)
    // =========================================================================

    static void genStockManometer() throws IOException {
        // Circular pressure dial face (16x16 cream-parchment / iron rim with crimson danger zone!)
        BufferedImage dial = DarkOccult16.bevelPlate(IRON, false);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 6.8 && d > 5.8) px(dial, x, y, BRASS[4]);
                else if (d <= 5.8) px(dial, x, y, PAPER[4]);
            }
        }
        // Dark scale ticks around dial & crimson upper-right redline
        px(dial, 7, 2, IRON[0]); px(dial, 8, 2, IRON[0]);
        px(dial, 3, 4, IRON[1]); px(dial, 2, 7, IRON[1]); px(dial, 3, 10, IRON[1]);
        px(dial, 12, 4, CRIMSON[4]); px(dial, 13, 7, CRIMSON[4]); px(dial, 12, 10, CRIMSON[5]);
        rect(dial, 7, 7, 8, 8, BRASS[5]);
        savePng("st16_mano_dial", dial);

        // Cryo tube texture
        BufferedImage tube = DarkOccult16.frostedGlass16(CYAN, true);
        hline(tube, 0, 15, 0, BRASS[5]); hline(tube, 0, 15, 15, BRASS[2]);
        savePng("st16_mano_tube", tube);

        // 16x16 crisp sweeping crimson/aged-brass needle texture (transparent outside needle!)
        BufferedImage needle = img();
        // Centered at (7.5, 7.5), pointing straight UP (-Y) so rotation aligns identically with StockManometerRenderer
        vline(needle, 7, 2, 10, CRIMSON[4]);
        vline(needle, 8, 2, 10, CRIMSON[5]);
        px(needle, 7, 1, CRIMSON[5]);
        rect(needle, 6, 6, 9, 9, BRASS[4]);
        rect(needle, 7, 7, 8, 8, BRASS[6]);
        savePng("st16_mano_needle", needle);

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "j16_iron");
        tex.put("iron", NS + "j16_iron");
        tex.put("copper", NS + "j16_copper");
        tex.put("brass", NS + "j16_brass");
        tex.put("dial", NS + "st16_mano_dial");
        tex.put("tube", NS + "st16_mano_tube");

        List<El> els = new ArrayList<>();
        // Rear wall mounting flange [1,1,14]..[15,15,16] + brass corner bolts
        els.add(new El(1, 1, 14, 15, 15, 16).all("iron"));
        for (int[] b : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            els.add(new El(b[0], b[1], 13, b[0] + 1, b[1] + 1, 14).all("brass"));
        }
        // Main console housing [2,2,6]..[14,13,14] + base [2,1,5]..[14,2,15] + copper crown [2,13,5]..[14,14,14]
        els.add(new El(2, 2, 6, 14, 13, 14).all("iron"));
        els.add(new El(2, 1, 5, 14, 2, 15).all("iron"));
        els.add(new El(2, 13, 5, 14, 14, 14).all("copper"));
        // Front aged-brass dial bezel around [3,3]..[13,13] (needle sits at z=4.78 in front of dial at z=5!)
        els.add(new El(2, 13, 4, 14, 14, 6).all("brass"));
        els.add(new El(2, 2, 4, 14, 3, 6).all("brass"));
        els.add(new El(2, 3, 4, 3, 13, 6).all("brass"));
        els.add(new El(13, 3, 4, 14, 13, 6).all("brass"));
        // Recessed dial plate [3,3,5]..[13,13,6]
        els.add(new El(3, 3, 5, 13, 13, 6).face("north", "dial", new double[]{0, 0, 16, 16}));
        // Top cryo pressure tube [7,14,9]..[9,16,11] + twin side cryo sight-tubes [1,5,8]..[2,11,10] & [14,5,8]..[15,11,10]
        els.add(new El(6, 14, 8, 10, 15, 12).all("iron"));
        els.add(new El(7, 15, 9, 9, 16, 11).all("tube", 14));
        els.add(new El(1, 5, 8, 2, 11, 10).all("tube", 14));
        els.add(new El(14, 5, 8, 15, 11, 10).all("tube", 14));

        writeJson(BLOCK_MODEL_DIR.resolve("stock_manometer_16px.json"),
                buildModel("minecraft:cutout", false, FRONT_DISPLAY, tex, els));

        String bs = "{\n"
                + "  \"variants\": {\n"
                + "    \"facing=north\": {\"model\": \"golem_logix:block/stock_manometer_16px\"},\n"
                + "    \"facing=east\": {\"model\": \"golem_logix:block/stock_manometer_16px\", \"y\": 90},\n"
                + "    \"facing=south\": {\"model\": \"golem_logix:block/stock_manometer_16px\", \"y\": 180},\n"
                + "    \"facing=west\": {\"model\": \"golem_logix:block/stock_manometer_16px\", \"y\": 270},\n"
                + "    \"facing=up\": {\"model\": \"golem_logix:block/stock_manometer_16px\", \"x\": 270},\n"
                + "    \"facing=down\": {\"model\": \"golem_logix:block/stock_manometer_16px\", \"x\": 90}\n"
                + "  }\n"
                + "}\n";
        writeJson(BS_DIR.resolve("stock_manometer_16px.json"), bs);
        writeItemParent("stock_manometer_16px", "stock_manometer_16px");
        writeItemDef("stock_manometer_16px");
    }

    // =========================================================================
    // 9. ETERNAL FROST RESONATOR 16PX
    // =========================================================================

    static void genEternalFrostResonator() throws IOException {
        // Dark bronze & patinated-copper body with glowing cyan runes
        BufferedImage body = DarkOccult16.bevelPlate(BRONZE, false);
        frame(body, 0, 0, 15, 15, IRON[4], IRON[0]);
        DarkOccult16.runeGlyph(body, 5, 5, 0, CYAN);
        px(body, 2, 12, WEATHERED[4]); px(body, 3, 12, OXIDIZED[3]);
        px(body, 13, 3, WEATHERED[3]);
        hline(body, 1, 14, 1, SNOW[3]);
        savePng("st16_res_body", body);

        // East gauge side panel
        BufferedImage gauges = DarkOccult16.bevelPlate(BRONZE, false);
        frame(gauges, 0, 0, 15, 15, IRON[4], IRON[0]);
        for (int cy : new int[]{5, 11}) {
            rect(gauges, 5, cy - 2, 10, cy + 2, BRASS[4]);
            rect(gauges, 6, cy - 1, 9, cy + 1, PAPER[4]);
            px(gauges, 8, cy, CRIMSON[4]);
        }
        savePng("st16_res_gauges", gauges);

        // Top bronze/iron frame plate
        BufferedImage top = DarkOccult16.bevelPlate(IRON, false);
        frame(top, 0, 0, 15, 15, BRONZE[5], IRON[0]);
        hline(top, 1, 14, 1, SNOW[3]); hline(top, 1, 14, 14, SNOW[2]);
        savePng("st16_res_top", top);

        // Front glowing cyan frequency dial (16x16)
        BufferedImage dial = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 7.5 && d > 5.8) px(dial, x, y, BRONZE[4]);
                else if (d <= 5.8 && d > 4.8) px(dial, x, y, BRASS[5]);
                else if (d <= 4.8) px(dial, x, y, d < 2.0 ? CYAN[6] : CYAN[4]);
            }
        }
        // Dark needle & center hub
        px(dial, 7, 4, IRON[0]); px(dial, 7, 5, IRON[0]); px(dial, 7, 6, IRON[0]);
        rect(dial, 7, 7, 8, 8, BRASS[5]);
        savePng("st16_res_dial", dial);

        // Translucent frosted vortex chamber glass
        savePng("st16_res_glass", makeCabinetGlass(CYAN, 64));

        // Glowing rune pad at chamber base
        BufferedImage pad = DarkOccult16.bevelPlate(IRON, false);
        frame(pad, 2, 2, 13, 13, CYAN[5], CYAN[2]);
        DarkOccult16.runeGlyph(pad, 5, 5, 4, CYAN);
        savePng("st16_res_pad", pad);

        // Patinated copper coolant pipe with glowing cyan capillary
        BufferedImage pipe = DarkOccult16.bevelPlate(WEATHERED, false);
        vline(pipe, 7, 0, 15, CYAN[5]);
        vline(pipe, 8, 0, 15, CYAN[4]);
        hline(pipe, 0, 15, 3, IRON[3]); hline(pipe, 0, 15, 4, BRASS[4]);
        hline(pipe, 0, 15, 11, IRON[3]); hline(pipe, 0, 15, 12, BRASS[4]);
        savePng("st16_res_pipe", pipe);

        // Spinning levitating frost crystal sprite for EternalFrostResonatorRenderer (16px)
        BufferedImage crys = DarkOccult16.frostedGlass16(CYAN, true);
        frame(crys, 0, 0, 15, 15, SNOW[4], CYAN[2]);
        savePng("st16_res_crystal", crys);

        writeFacing4Blockstate("eternal_frost_resonator_16px", "eternal_frost_resonator_16px");
        writeItemDef("eternal_frost_resonator_16px");

        Map<String, String> tex = new LinkedHashMap<>();
        tex.put("particle", NS + "st16_res_body");
        tex.put("body", NS + "st16_res_body");
        tex.put("gauges", NS + "st16_res_gauges");
        tex.put("top", NS + "st16_res_top");
        tex.put("dial", NS + "st16_res_dial");
        tex.put("glass", NS + "st16_res_glass");
        tex.put("pad", NS + "st16_res_pad");
        tex.put("pipe", NS + "st16_res_pipe");
        tex.put("iron", NS + "j16_iron");
        tex.put("bronze", NS + "j16_copper");
        tex.put("brass", NS + "j16_brass");
        tex.put("crystal", NS + "st16_res_crystal");

        List<El> els = new ArrayList<>();
        // Plinth [0,0,0]..[16,1,16] + lower body [1,1,1]..[15,8,15] + upper iron rim [0,8,0]..[16,9,16]
        els.add(new El(0, 0, 0, 16, 1, 16).all("iron"));
        els.add(new El(1, 1, 1, 15, 8, 15).sides("body", "body", "gauges", "body", null, null));
        // Deck rim split so central glowing rune pad [3,8,3]..[13,9,13] has zero coplanar overlap!
        els.add(new El(0, 8, 0, 16, 9, 3).all("iron"));
        els.add(new El(0, 8, 13, 16, 9, 16).all("iron"));
        els.add(new El(0, 8, 3, 3, 9, 13).all("iron"));
        els.add(new El(13, 8, 3, 16, 9, 13).all("iron"));
        els.add(new El(3, 8, 3, 13, 9, 13).face("up", "pad", new double[]{0, 0, 16, 16}, 14));
        // Front glowing dial bezel [5,2,0]..[11,8,1]
        els.add(new El(5, 2, 0, 11, 8, 1).sides("dial", null, "iron", "iron", "iron", "iron")
                .face("north", "dial", new double[]{0, 0, 16, 16}, 12));
        // 4 dark-bronze & cast-iron corner chamber posts [1,9,1]..[3,15,3] etc.
        els.add(new El(1, 9, 1, 3, 15, 3).all("bronze"));
        els.add(new El(13, 9, 1, 15, 15, 3).all("bronze"));
        els.add(new El(1, 9, 13, 3, 15, 15).all("bronze"));
        els.add(new El(13, 9, 13, 15, 15, 15).all("bronze"));
        // 4 translucent frosted chamber glass panes [3,9,2]..[13,15,2] etc.
        els.add(new El(3, 9, 2, 13, 15, 2).face("north", "glass", new double[]{0, 0, 16, 16}).face("south", "glass", new double[]{0, 0, 16, 16}));
        els.add(new El(3, 9, 14, 13, 15, 14).face("north", "glass", new double[]{0, 0, 16, 16}).face("south", "glass", new double[]{0, 0, 16, 16}));
        els.add(new El(2, 9, 3, 2, 15, 13).face("west", "glass", new double[]{0, 0, 16, 16}).face("east", "glass", new double[]{0, 0, 16, 16}));
        els.add(new El(14, 9, 3, 14, 15, 13).face("west", "glass", new double[]{0, 0, 16, 16}).face("east", "glass", new double[]{0, 0, 16, 16}));
        // Top frame around exhaust opening [5..11, 5..11]
        els.add(new El(1, 15, 1, 15, 16, 5).sides("body", "body", "body", "body", "top", "iron"));
        els.add(new El(1, 15, 11, 15, 16, 15).sides("body", "body", "body", "body", "top", "iron"));
        els.add(new El(1, 15, 5, 5, 16, 11).sides("body", "body", "body", "body", "top", "iron"));
        els.add(new El(11, 15, 5, 15, 16, 11).sides("body", "body", "body", "body", "top", "iron"));
        // Exhaust chimney walls (y=16..19, thickness 1px around [6..10, 6..10] vortex opening)
        els.add(new El(5, 16, 5, 11, 19, 6).all("iron"));
        els.add(new El(5, 16, 10, 11, 19, 11).all("iron"));
        els.add(new El(5, 16, 6, 6, 19, 10).all("iron"));
        els.add(new El(10, 16, 6, 11, 19, 10).all("iron"));
        // Twin patinated-copper external coolant pipe loops (west & east)
        els.add(new El(-2, 3, 7, 1, 5, 9).all("pipe"));
        els.add(new El(-2, 5, 7, 0, 13, 9).all("pipe"));
        els.add(new El(-2, 11, 7, 2, 13, 9).all("pipe"));
        els.add(new El(15, 3, 7, 18, 5, 9).all("pipe"));
        els.add(new El(16, 5, 7, 18, 13, 9).all("pipe"));
        els.add(new El(14, 11, 7, 18, 13, 9).all("pipe"));

        writeJson(BLOCK_MODEL_DIR.resolve("eternal_frost_resonator_16px.json"),
                buildModel("minecraft:translucent", false, RESONATOR_DISPLAY, tex, els));

        // Item model adds static floating frost crystal inside glass chamber!
        List<El> itemEls = new ArrayList<>(els);
        itemEls.add(new El(7, 10, 7, 9, 14, 9).all("crystal", 15));
        writeJson(ITEM_MODEL_DIR.resolve("eternal_frost_resonator_16px.json"),
                buildModel("minecraft:translucent", false, RESONATOR_DISPLAY, tex, itemEls));
    }

    // =========================================================================
    // 10. CRYO-SOURCE TELEGRAPH 16PX (2x2x3 MULTIBLOCK + OCTAGONAL PORTAL PAVILION)
    // =========================================================================

    static void genTelegraph() throws IOException {
        // Dark weathered copper base plating
        BufferedImage cop = DarkOccult16.bevelPlate(EXPOSED, true);
        px(cop, 3, 4, WEATHERED[3]); px(cop, 12, 11, OXIDIZED[3]);
        savePng("st16_tele_copper", cop);

        // Dark verdigris oxidized-copper roof canopy with crisp frost-white eave icicle accents
        BufferedImage verd = DarkOccult16.bevelPlate(OXIDIZED, false);
        frame(verd, 0, 0, 15, 15, WEATHERED[5], OXIDIZED[0]);
        for (int x = 3; x < 14; x += 4) vline(verd, x, 1, 14, OXIDIZED[1]);
        // Frost-white snow lip & dangling icicle teeth along upper/lower cyan eaves
        for (int x = 1; x <= 14; x++) {
            px(verd, x, 0, (x % 3 == 0) ? SNOW[4] : SNOW[3]);
            if (x % 4 == 1 || x % 4 == 2) px(verd, x, 1, SNOW[3]);
            px(verd, x, 15, (x % 2 == 0) ? SNOW[4] : SNOW[2]);
            if (x % 3 == 1) px(verd, x, 14, SNOW[4]);
        }
        savePng("st16_tele_verdigris", verd);

        // Crisp frost-white icicle & snow-crust rim texture (replaces turquoise j16_frost on eaves/icicles)
        BufferedImage ice = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean ridge = ((x * 5 + y * 3) & 7) < 3;
                int c;
                if (y <= 2) c = (x % 3 == 0) ? SNOW[4] : SNOW[3];
                else if (y >= 13) c = ((x + y) % 2 == 0) ? SNOW[2] : SNOW[1];
                else c = ridge ? SNOW[4] : (((x + y) & 1) == 0 ? SNOW[3] : SNOW[2]);
                px(ice, x, y, c);
            }
        }
        // Subtle vertical crystalline icicle streaks
        for (int x = 2; x <= 14; x += 4) {
            vline(ice, x, 1, 13, SNOW[4]);
            vline(ice, x + 1, 3, 14, SNOW[1]);
        }
        savePng("st16_tele_ice", ice);

        // Dark walnut & cast-iron telegraph booth panel
        BufferedImage panel = DarkOccult16.walnutPlanks();
        frame(panel, 0, 0, 15, 15, BRASS[4], IRON[0]);
        frame(panel, 2, 2, 13, 13, IRON[0], WALNUT[5]);
        savePng("st16_tele_panel", panel);

        // Aged-brass occult frieze band
        BufferedImage band = DarkOccult16.bevelPlate(BRASS, false);
        hline(band, 0, 15, 7, IRON[1]); hline(band, 0, 15, 8, IRON[1]);
        for (int x = 2; x <= 14; x += 4) px(band, x, 7, CYAN[4]);
        savePng("st16_tele_band", band);

        // Circular aged-brass pressure gauge
        BufferedImage gauge = DarkOccult16.bevelPlate(IRON, false);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double r = Math.hypot(dx, dy);
                if (r <= 7.4 && r >= 5.4) {
                    px(gauge, x, y, (dx + dy < 0) ? BRASS[6] : BRASS[3]);
                } else if (r < 5.4) {
                    px(gauge, x, y, (r > 4.4) ? PAPER[2] : PAPER[4]);
                }
            }
        }
        px(gauge, 7, 3, IRON[1]); px(gauge, 12, 7, IRON[1]); px(gauge, 3, 7, IRON[1]); px(gauge, 7, 12, IRON[1]);
        px(gauge, 8, 6, CRIMSON[4]); px(gauge, 9, 5, CRIMSON[4]); px(gauge, 10, 4, CRIMSON[5]);
        rect(gauge, 7, 7, 8, 8, IRON[0]);
        savePng("st16_tele_gauge", gauge);

        // Circular aged-brass-bezeled cyan crosshair radar screen (matching [32x32] resonator_dial!)
        BufferedImage dial = DarkOccult16.bevelPlate(IRON, false);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double r = Math.hypot(dx, dy);
                if (r <= 7.5 && r >= 5.8) {
                    px(dial, x, y, (dx + dy < 0) ? BRASS[6] : BRONZE[3]);
                } else if (r < 5.8) {
                    // Deep dark-teal CRT radar interior + sharp concentric radar ring
                    if (r >= 3.8 && r <= 4.7) px(dial, x, y, CYAN[4]);
                    else px(dial, x, y, CYAN[0]);
                }
            }
        }
        // Sharp circular cyan crosshair reticle + bright glowing radar center blip
        hline(dial, 3, 12, 7, CYAN[5]);
        hline(dial, 3, 12, 8, CYAN[4]);
        vline(dial, 7, 3, 12, CYAN[5]);
        vline(dial, 8, 3, 12, CYAN[4]);
        rect(dial, 7, 7, 8, 8, CYAN[6]);
        px(dial, 10, 5, SNOW[4]); // active radar echo blip
        savePng("st16_tele_dial", dial);

        // Glowing Cryo-Source mast coil column
        BufferedImage coil = DarkOccult16.frostedGlass16(CYAN, true);
        for (int y = 2; y < 15; y += 4) {
            hline(coil, 0, 15, y, BRASS[5]);
            hline(coil, 0, 15, y + 1, IRON[1]);
        }
        savePng("st16_tele_cryo_coil", coil);

        // Swirling OCCULT_VIOLET + CRYO_CYAN circular portal mirror disc (transparent outside circle!)
        BufferedImage portal = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double r = Math.hypot(dx, dy);
                if (r <= 7.2) {
                    double ang = Math.atan2(dy, dx);
                    double swirl = Math.sin(ang * 3.0 + r * 0.95);
                    if (r < 2.2) {
                        px(portal, x, y, CYAN[6]);
                    } else if (swirl > 0.15) {
                        int idx = Math.min(6, Math.max(2, (int) (6 - r * 0.45)));
                        px(portal, x, y, CYAN[idx]);
                    } else {
                        int idx = Math.min(6, Math.max(1, (int) (5 - r * 0.40)));
                        px(portal, x, y, VIOLET[idx]);
                    }
                }
            }
        }
        savePng("st16_tele_mirror_portal", portal);

        // Transparent astrolabe gimbal rune ring (glowing cyan runes on outer ring!)
        BufferedImage gimbal = img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double r = Math.hypot(x - 7.5, y - 7.5);
                if (r >= 6.0 && r <= 7.6) {
                    boolean rune = ((x + y) & 1) == 0;
                    px(gimbal, x, y, rune ? CYAN[5] : BRASS[4]);
                }
            }
        }
        savePng("st16_tele_gimbal_runes", gimbal);

        // Mast crystal (violet-cyan occult prism)
        BufferedImage crys = DarkOccult16.frostedGlass16(VIOLET, true);
        rect(crys, 6, 4, 9, 11, CYAN[5]);
        rect(crys, 7, 6, 8, 9, CYAN[6]);
        savePng("st16_tele_crystal", crys);

        // Front base rune/radar screen (12x6 wide aspect -> 2:1 ellipse renders as circular cyan crosshair radar!)
        BufferedImage runes = DarkOccult16.bevelPlate(IRON, false);
        rect(runes, 1, 1, 14, 14, CYAN[0]);
        // Central circular crosshair radar (compensated for 2:1 wide fitWall stretch)
        for (int y = 2; y <= 13; y++) {
            for (int x = 4; x <= 11; x++) {
                double dx = (x - 7.5) * 2.0, dy = (y - 7.5);
                double r = Math.hypot(dx, dy);
                if (r >= 4.6 && r <= 6.2) px(runes, x, y, CYAN[5]);
            }
        }
        hline(runes, 5, 10, 7, CYAN[6]);
        hline(runes, 5, 10, 8, CYAN[5]);
        vline(runes, 7, 2, 13, CYAN[6]);
        vline(runes, 8, 2, 13, CYAN[5]);
        rect(runes, 7, 7, 8, 8, SNOW[4]);
        // Flanking signal bar pips on left & right
        px(runes, 2, 4, CYAN[5]); px(runes, 2, 7, CYAN[6]); px(runes, 2, 11, CYAN[4]);
        px(runes, 13, 4, CYAN[4]); px(runes, 13, 8, CYAN[6]); px(runes, 13, 11, CYAN[5]);
        savePng("st16_tele_runes", runes);

        // Blockstate & particle block model (in-world rendering is done by TelegraphRenderer!)
        writeJson(BS_DIR.resolve("cryo_source_telegraph_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/cryo_source_telegraph_16px\"}\n  }\n}\n");
        writeJson(BLOCK_MODEL_DIR.resolve("cryo_source_telegraph_16px.json"),
                "{\n  \"textures\": {\n    \"particle\": \"golem_logix:block/st16_tele_copper\"\n  }\n}\n");

        // Crisp 3D 16x16 dark occult-victorian miniature Telegraph item model!
        Map<String, String> itemTex = new LinkedHashMap<>();
        itemTex.put("particle", NS + "st16_tele_copper");
        itemTex.put("copper", NS + "st16_tele_copper");
        itemTex.put("verd", NS + "st16_tele_verdigris");
        itemTex.put("walnut", NS + "j16_walnut");
        itemTex.put("brass", NS + "j16_brass");
        itemTex.put("iron", NS + "j16_iron");
        itemTex.put("coil", NS + "st16_tele_cryo_coil");
        itemTex.put("portal", NS + "st16_tele_mirror_portal");
        itemTex.put("crystal", NS + "st16_tele_crystal");

        List<El> iels = new ArrayList<>();
        // 2x2 base slab [1,0,1]..[15,5,15]
        iels.add(new El(1, 0, 1, 15, 5, 15).sides("copper", "copper", "copper", "copper", "walnut", "iron"));
        // Telegraph key desk on front-right [8,5,2]..[14,6,7]
        iels.add(new El(8, 5, 2, 14, 6, 7).all("brass"));
        // Mast lattice + cryo coils on back-left [2,5,8]..[8,11,14]
        iels.add(new El(3, 5, 9, 7, 11, 13).all("brass"));
        iels.add(new El(2, 5, 10, 3, 11, 12).all("coil", 14));
        iels.add(new El(7, 5, 10, 8, 11, 12).all("coil", 14));
        // Upper pavilion stage floor [1,11,7]..[9,12,15] + corner brass posts
        iels.add(new El(1, 11, 7, 9, 12, 15).sides("verd", "verd", "verd", "verd", "walnut", "brass"));
        iels.add(new El(2, 12, 8, 3, 15, 9).all("brass"));
        iels.add(new El(7, 12, 8, 8, 15, 9).all("brass"));
        iels.add(new El(2, 12, 13, 3, 15, 14).all("brass"));
        iels.add(new El(7, 12, 13, 8, 15, 14).all("brass"));
        // Swirling violet-cyan portal mirror inside pavilion!
        iels.add(new El(3, 12, 11, 7, 15, 12).face("north", "portal", new double[]{0, 0, 16, 16}, 15)
                .face("south", "portal", new double[]{0, 0, 16, 16}, 15)
                .face("east", "brass").face("west", "brass").face("up", "brass").face("down", "brass"));
        // Verdigris pavilion canopy & crystal finial
        iels.add(new El(1, 15, 7, 9, 16, 15).all("verd"));
        iels.add(new El(3, 16, 9, 7, 17, 13).all("verd"));
        iels.add(new El(4, 17, 10, 6, 19, 12).all("crystal", 15));

        writeJson(ITEM_MODEL_DIR.resolve("cryo_source_telegraph_16px.json"),
                buildModel("minecraft:cutout", false, RESONATOR_DISPLAY, itemTex, iels));
        writeItemDef("cryo_source_telegraph_16px");
    }
}
