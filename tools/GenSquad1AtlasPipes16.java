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
 * Squad 1 Generator: Converts 12 Core Atlas Array & Transparent Living Pipe/Routing blocks
 * to the Unified Dark Occult-Victorian 16x16 Style inside D:\ai-16px-compare.
 *
 * Owned blocks:
 *  1. atlas_core_16px
 *  2. overgrown_atlas_core_16px
 *  3. atlas_casing_16px
 *  4. atlas_conduit_16px
 *  5. atlas_atlant_16px
 *  6. channel_expander_16px
 *  7. quantum_channel_expander_16px
 *  8. cable_bushing_16px
 *  9. basic_snow_pipe_16px
 * 10. dense_frost_pipe_16px
 * 11. cryo_diode_16px
 * 12. channel_counter_16px
 */
public final class GenSquad1AtlasPipes16 {
    static final Path ASSETS = Path.of("src/main/resources/assets/golem_logix");
    static final Path TEX = ASSETS.resolve("textures/block");
    static final Path BLOCKSTATES = ASSETS.resolve("blockstates");
    static final Path BLOCK_MODELS = ASSETS.resolve("models/block");
    static final Path ITEM_MODELS = ASSETS.resolve("models/item");
    static final Path ITEMS = ASSETS.resolve("items");

    static int pngCount = 0;
    static int jsonCount = 0;

    public static void main(String[] args) throws Exception {
        Files.createDirectories(TEX);
        Files.createDirectories(BLOCKSTATES);
        Files.createDirectories(BLOCK_MODELS);
        Files.createDirectories(ITEM_MODELS);
        Files.createDirectories(ITEMS);

        boolean texturesOnly = args.length > 0 && args[0].equals("--textures-only");
        boolean pillarOnly = args.length > 0 && args[0].equals("--pillar-only");
        if (texturesOnly) {
            generateTextures();
            System.out.println("GenSquad1AtlasPipes16 (--textures-only) complete: " + pngCount + " PNGs, 0 JSONs touched.");
            return;
        }
        if (pillarOnly) {
            savePng("ap16_conduit_ice", texConduitIce16());
            savePng("ap16_pillar_beam_cyan", texPillarBeamCobalt16());
            saveAnimPng("ap16_pillar_beam_quantum", texPillarBeamQuantum16(24), 24, 2, true);
            generateAtlasConduit();
            generateChannelExpanders();
            System.out.println("GenSquad1AtlasPipes16 (--pillar-only) complete: " + pngCount + " PNGs, " + jsonCount + " JSON files.");
            return;
        }

        generateTextures();

        generateAtlasCore();
        generateOvergrownAtlasCore();
        generateAtlasCasing();
        generateAtlasConduit();
        generateAtlasAtlant();
        generateChannelExpanders();
        generateCableBushing();
        generateLivingPipes();
        generateCryoDiode();
        generateChannelCounter();

        System.out.println("GenSquad1AtlasPipes16 complete: " + pngCount + " 16x16 PNGs, " + jsonCount + " JSON files.");
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    static void savePng(String name, BufferedImage im) throws Exception {
        if (im.getWidth() != 16 || im.getHeight() != 16) {
            throw new IllegalStateException(name + " must be 16x16, got " + im.getWidth() + "x" + im.getHeight());
        }
        String file = name.endsWith(".png") ? name : name + ".png";
        ImageIO.write(im, "PNG", TEX.resolve(file).toFile());
        pngCount++;
    }

    static void saveAnimPng(String name, BufferedImage im, int frames, int frametime, boolean interpolate) throws Exception {
        if (im.getWidth() != 16 || im.getHeight() != 16 * frames) {
            throw new IllegalStateException(name + " must be 16x" + (16 * frames) + ", got " + im.getWidth() + "x" + im.getHeight());
        }
        String file = name.endsWith(".png") ? name : name + ".png";
        ImageIO.write(im, "PNG", TEX.resolve(file).toFile());
        pngCount++;
        String mcmeta = "{\n"
                + "  \"animation\": {\n"
                + "    \"frametime\": " + frametime + ",\n"
                + "    \"width\": 16,\n"
                + "    \"height\": 16,\n"
                + "    \"interpolate\": " + interpolate + "\n"
                + "  }\n"
                + "}\n";
        Files.writeString(TEX.resolve(file + ".mcmeta"), mcmeta, StandardCharsets.UTF_8);
        jsonCount++;
    }

    static void saveJson(Path p, String content) throws Exception {
        Files.createDirectories(p.getParent());
        Files.writeString(p, content, StandardCharsets.UTF_8);
        jsonCount++;
    }

    static void writeItemDef(String name) throws Exception {
        String itemDef = "{\n"
                + "  \"model\": {\n"
                + "    \"type\": \"minecraft:model\",\n"
                + "    \"model\": \"golem_logix:item/" + name + "\"\n"
                + "  }\n"
                + "}\n";
        saveJson(ITEMS.resolve(name + ".json"), itemDef);
    }

    static void writeItemModelParent(String name, String blockModel) throws Exception {
        saveJson(ITEM_MODELS.resolve(name + ".json"),
                "{\n  \"parent\": \"golem_logix:block/" + blockModel + "\"\n}\n");
    }

    static int clampUv(int v) {
        return Math.max(0, Math.min(16, v));
    }

    // =========================================================================
    // JSON MODEL BUILDER
    // =========================================================================

    static final class Model {
        String parent = "minecraft:block/block";
        String renderType = "minecraft:cutout";
        boolean ambientOcclusion = true;
        final Map<String, String> textures = new LinkedHashMap<>();
        final List<String> elements = new ArrayList<>();
        String displayBlock = null;

        Model tex(String k, String v) {
            textures.put(k, v);
            return this;
        }

        Model elem(String json) {
            elements.add(json);
            return this;
        }

        Model box(int x0, int y0, int z0, int x1, int y1, int z1,
                  String n, String s, String e, String w, String u, String d) {
            return elem(boxElem(x0, y0, z0, x1, y1, z1, null, autoFaces(x0, y0, z0, x1, y1, z1, n, s, e, w, u, d, 0)));
        }

        Model boxAll(int x0, int y0, int z0, int x1, int y1, int z1, String tex) {
            return box(x0, y0, z0, x1, y1, z1, tex, tex, tex, tex, tex, tex);
        }

        Model boxLit(int x0, int y0, int z0, int x1, int y1, int z1,
                     String n, String s, String e, String w, String u, String d, int light) {
            return elem(boxElem(x0, y0, z0, x1, y1, z1, null, autoFaces(x0, y0, z0, x1, y1, z1, n, s, e, w, u, d, light)));
        }

        Model boxAllLit(int x0, int y0, int z0, int x1, int y1, int z1, String tex, int light) {
            return boxLit(x0, y0, z0, x1, y1, z1, tex, tex, tex, tex, tex, tex, light);
        }

        Model boxF(double x0, double y0, double z0, double x1, double y1, double z1,
                   String n, String s, String e, String w, String u, String d) {
            return elem(boxElemF(x0, y0, z0, x1, y1, z1, null, autoFacesF(x0, y0, z0, x1, y1, z1, n, s, e, w, u, d, 0)));
        }

        Model boxAllF(double x0, double y0, double z0, double x1, double y1, double z1, String tex) {
            return boxF(x0, y0, z0, x1, y1, z1, tex, tex, tex, tex, tex, tex);
        }

        Model boxLitF(double x0, double y0, double z0, double x1, double y1, double z1,
                      String n, String s, String e, String w, String u, String d, int light) {
            return elem(boxElemF(x0, y0, z0, x1, y1, z1, null, autoFacesF(x0, y0, z0, x1, y1, z1, n, s, e, w, u, d, light)));
        }

        String build() {
            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            if (parent != null) {
                sb.append("  \"parent\": \"").append(parent).append("\",\n");
            }
            if (!ambientOcclusion) {
                sb.append("  \"ambientocclusion\": false,\n");
            }
            if (renderType != null) {
                sb.append("  \"render_type\": \"").append(renderType).append("\",\n");
            }
            if (displayBlock != null) {
                sb.append(displayBlock);
            }
            sb.append("  \"textures\": {\n");
            int ti = 0;
            for (var e : textures.entrySet()) {
                sb.append("    \"").append(e.getKey()).append("\": \"").append(e.getValue()).append("\"");
                if (++ti < textures.size()) sb.append(",");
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

    static String fmtNum(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-4) {
            return Integer.toString((int) Math.rint(v));
        }
        return String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    static String boxElemF(double x0, double y0, double z0, double x1, double y1, double z1,
                           String rotJson, Map<String, String> faces) {
        StringBuilder sb = new StringBuilder();
        sb.append("    {\n");
        sb.append("      \"from\": [").append(fmtNum(x0)).append(", ").append(fmtNum(y0)).append(", ").append(fmtNum(z0)).append("],\n");
        sb.append("      \"to\": [").append(fmtNum(x1)).append(", ").append(fmtNum(y1)).append(", ").append(fmtNum(z1)).append("],\n");
        if (rotJson != null) {
            sb.append("      \"rotation\": ").append(rotJson).append(",\n");
        }
        sb.append("      \"faces\": {\n");
        int i = 0;
        for (var e : faces.entrySet()) {
            sb.append("        \"").append(e.getKey()).append("\": ").append(e.getValue());
            if (++i < faces.size()) sb.append(",");
            sb.append("\n");
        }
        sb.append("      }\n");
        sb.append("    }");
        return sb.toString();
    }

    static String boxElem(int x0, int y0, int z0, int x1, int y1, int z1,
                          String rotJson, Map<String, String> faces) {
        return boxElemF(x0, y0, z0, x1, y1, z1, rotJson, faces);
    }

    static String face(String tex, int u0, int v0, int u1, int v1) {
        return "{\"uv\": [" + u0 + ", " + v0 + ", " + u1 + ", " + v1 + "], \"texture\": \"#" + tex + "\"}";
    }

    static String faceCull(String tex, int u0, int v0, int u1, int v1, String cull) {
        return "{\"uv\": [" + u0 + ", " + v0 + ", " + u1 + ", " + v1 + "], \"texture\": \"#" + tex + "\", \"cullface\": \"" + cull + "\"}";
    }

    static String faceLit(String tex, int u0, int v0, int u1, int v1, int light) {
        if (light <= 0) return face(tex, u0, v0, u1, v1);
        return "{\"uv\": [" + u0 + ", " + v0 + ", " + u1 + ", " + v1 + "], \"texture\": \"#" + tex
                + "\", \"neoforge_data\": {\"block_light\": " + light + ", \"sky_light\": " + light + "}}";
    }

    static Map<String, String> autoFaces(int x0, int y0, int z0, int x1, int y1, int z1,
                                         String n, String s, String e, String w, String u, String d, int light) {
        Map<String, String> m = new LinkedHashMap<>();
        int wX = Math.min(16, Math.max(1, x1 - x0));
        int wZ = Math.min(16, Math.max(1, z1 - z0));
        int hY = Math.min(16, Math.max(1, y1 - y0));

        int ux0 = clampUv(x0), ux1 = ux0 + wX;
        if (ux1 > 16) { ux0 = 16 - wX; ux1 = 16; }

        int uz0 = clampUv(z0), uz1 = uz0 + wZ;
        if (uz1 > 16) { uz0 = 16 - wZ; uz1 = 16; }

        int vy0 = clampUv(16 - y1), vy1 = vy0 + hY;
        if (vy1 > 16) { vy0 = 16 - hY; vy1 = 16; }

        if (n != null) m.put("north", faceLit(n, ux0, vy0, ux1, vy1, light));
        if (s != null) m.put("south", faceLit(s, ux0, vy0, ux1, vy1, light));
        if (e != null) m.put("east",  faceLit(e, uz0, vy0, uz1, vy1, light));
        if (w != null) m.put("west",  faceLit(w, uz0, vy0, uz1, vy1, light));
        if (u != null) m.put("up",    faceLit(u, ux0, uz0, ux1, uz1, light));
        if (d != null) m.put("down",  faceLit(d, ux0, uz0, ux1, uz1, light));
        return m;
    }

    static Map<String, String> autoFacesF(double x0, double y0, double z0, double x1, double y1, double z1,
                                          String n, String s, String e, String w, String u, String d, int light) {
        int ix0 = (int) Math.floor(x0), iy0 = (int) Math.floor(y0), iz0 = (int) Math.floor(z0);
        int ix1 = Math.max(ix0 + 1, (int) Math.ceil(x1));
        int iy1 = Math.max(iy0 + 1, (int) Math.ceil(y1));
        int iz1 = Math.max(iz0 + 1, (int) Math.ceil(z1));
        return autoFaces(ix0, iy0, iz0, ix1, iy1, iz1, n, s, e, w, u, d, light);
    }

    // =========================================================================
    // PROCEDURAL 16x16 DARK OCCULT-VICTORIAN TEXTURES
    // =========================================================================

    static void generateTextures() throws Exception {
        // Shared dark-occult materials
        savePng("ap16_iron", DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false));
        savePng("ap16_bronze", DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false));
        savePng("ap16_brass", DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false));
        savePng("ap16_copper", DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, false));
        savePng("ap16_walnut", DarkOccult16.walnutPlanks());
        savePng("ap16_crimson_iron", texCrimsonIron());

        // Atlas Core & Overgrown Atlas Core
        savePng("ap16_atlas_core_rune", texAtlasCoreRune());
        savePng("ap16_crystal_cyan", texCrystalFacet(DarkOccult16.CRYO_CYAN, DarkOccult16.CRYO_CYAN));
        savePng("ap16_overgrown_casing", texOvergrownCasing());
        savePng("ap16_overgrown_rune", texOvergrownRune());
        savePng("ap16_overgrown_crystal", texCrystalFacet(DarkOccult16.CRYO_CYAN, DarkOccult16.OXIDIZED_COPPER));
        savePng("ap16_overgrown_vines", texOvergrownVines());

        // Atlas Casing, Conduit & Formed Pillar Energy Streams
        savePng("ap16_casing_side", texCasingSide(false));
        savePng("ap16_casing_formed", texCasingSide(true));
        savePng("ap16_casing_top", texCasingTop());
        savePng("ap16_frost_col", texFrostColumn());
        savePng("ap16_casing_medallion", texCasingMedallion());
        savePng("ap16_conduit_ice", texConduitIce16());
        savePng("ap16_pillar_beam_cyan", texPillarBeamCobalt16());
        saveAnimPng("ap16_pillar_beam_quantum", texPillarBeamQuantum16(24), 24, 2, true);

        // Atlas Atlant (ancient mossy golem-stone with dark-copper bracers & glowing cyan chest core)
        savePng("ap16_atlant_stone", texAtlantStone());
        savePng("ap16_atlant_body", texAtlantBody(false));
        savePng("ap16_atlant_body_formed", texAtlantBody(true));
        savePng("ap16_atlant_limb", texAtlantLimb());
        savePng("ap16_atlant_belt", texAtlantBelt());
        savePng("ap16_atlant_head", texAtlantHead(false));
        savePng("ap16_atlant_head_formed", texAtlantHead(true));

        // Channel Expanders & Cable Bushing (warm dark weathered copper & bronze frames)
        savePng("ap16_exp_cyan", texExpanderCore(DarkOccult16.CRYO_CYAN, DarkOccult16.DARK_COPPER, false));
        savePng("ap16_exp_top_cyan", texExpanderTop(DarkOccult16.DARK_COPPER, DarkOccult16.AGED_BRASS, DarkOccult16.CRYO_CYAN));
        savePng("ap16_exp_quantum", texExpanderCore(DarkOccult16.OCCULT_VIOLET, DarkOccult16.DARK_COPPER, true));
        savePng("ap16_exp_top_quantum", texExpanderTop(DarkOccult16.DARK_COPPER, DarkOccult16.BRONZE, DarkOccult16.OCCULT_VIOLET));
        savePng("ap16_exp_prism", texCrystalFacet(DarkOccult16.OCCULT_VIOLET, DarkOccult16.CRYO_CYAN));
        savePng("ap16_bushing_face", texBushingFace());

        // Cryo-Diode
        savePng("ap16_diode_body", texDiodeBody());
        savePng("ap16_diode_arrow_side", texDiodeArrow(false));
        savePng("ap16_diode_arrow_top", texDiodeArrow(true));

        // Transparent Living Pipes (Basic 4..12 & Dense 2..14) + Dark Occult collars/docks/plugs/tally
        savePng("ap16_glass_basic_h", texPipeGlassH(4, 11, false, false));
        savePng("ap16_glass_basic_h_lit", texPipeGlassH(4, 11, true, false));
        savePng("ap16_glass_basic_v", texPipeGlassV(4, 11, false, false));
        savePng("ap16_glass_basic_v_lit", texPipeGlassV(4, 11, true, false));
        savePng("ap16_glass_basic_end", texPipeGlassEnd(5, 10, false, false));
        savePng("ap16_glass_basic_end_lit", texPipeGlassEnd(5, 10, true, false));

        savePng("ap16_glass_dense_h", texPipeGlassH(2, 13, false, true));
        savePng("ap16_glass_dense_h_lit", texPipeGlassH(2, 13, true, true));
        savePng("ap16_glass_dense_v", texPipeGlassV(2, 13, false, true));
        savePng("ap16_glass_dense_v_lit", texPipeGlassV(2, 13, true, true));
        savePng("ap16_glass_dense_end", texPipeGlassEnd(3, 12, false, true));
        savePng("ap16_glass_dense_end_lit", texPipeGlassEnd(3, 12, true, true));

        savePng("ap16_pipe_snow", texPipeSnow());
        savePng("pipe16_ring", texPipeCollar(DarkOccult16.BRONZE, DarkOccult16.AGED_BRASS));
        savePng("pipe16_hub", texPipeCollar(DarkOccult16.BRONZE, DarkOccult16.AGED_BRASS));
        savePng("pipe16_cap", texPipeCapFlange());
        savePng("ap16_plug_copper", texPlugCopper());
        savePng("ap16_dock_iris", texDockIris());
        savePng("ap16_dock_crest", texDockCrest());
        savePng("ap16_tally_walnut", texTallyWalnut());
        savePng("ap16_tally_brass", DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false));
        savePng("ap16_tally_lantern", texTallyLantern());
        savePng("ap16_tally_flag", texTallyFlag());
        savePng("ap16_tally_roof", texVerdigrisRoof(false));

        // Channel Counter Victorian station kiosk textures
        savePng("cnt16_walnut", texCntWalnut());
        savePng("cnt16_brass", DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false));
        savePng("cnt16_copper", texCntCopper());
        savePng("cnt16_plaque", texCntPlaque());
        savePng("cnt16_back", texCntBack());
        savePng("cnt16_card", texCntCard());
        savePng("cnt16_roof", texVerdigrisRoof(false));
        savePng("cnt16_roof_snow", texVerdigrisRoof(true));
        savePng("cnt16_lantern", texTallyLantern());
    }

    static BufferedImage texCrimsonIron() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CRIMSON_WAX, false);
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.CRIMSON_WAX[4], DarkOccult16.CAST_IRON[0]);
        DarkOccult16.rivets(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS);
        return im;
    }

    static BufferedImage texAtlasCoreRune() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        DarkOccult16.frame(im, 1, 1, 14, 14, DarkOccult16.AGED_BRASS[4], DarkOccult16.AGED_BRASS[1]);
        DarkOccult16.rect(im, 2, 2, 13, 13, DarkOccult16.CAST_IRON[0]);
        DarkOccult16.rect(im, 3, 3, 12, 12, DarkOccult16.OCCULT_VIOLET[0]);
        // Subtle occult violet corner accents
        for (int[] c : new int[][]{{3, 3}, {12, 3}, {3, 12}, {12, 12}}) {
            DarkOccult16.px(im, c[0], c[1], DarkOccult16.OCCULT_VIOLET[4]);
        }
        // Central 5x5 glowing cryo-cyan rune at (5..9, 5..9) -> shifted nicely into 16x16
        DarkOccult16.runeGlyph(im, 5, 5, 0, DarkOccult16.CRYO_CYAN);
        DarkOccult16.px(im, 8, 8, DarkOccult16.CRYO_CYAN[6]);
        return im;
    }

    static BufferedImage texCrystalFacet(int[] mainRamp, int[] accentRamp) {
        BufferedImage im = DarkOccult16.img();
        int maxM = mainRamp.length - 1;
        int maxA = accentRamp.length - 1;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int dx = Math.abs(x - 7) + Math.abs(y - 7);
                if (dx <= 3) {
                    DarkOccult16.px(im, x, y, mainRamp[maxM]);
                } else if (dx <= 6) {
                    DarkOccult16.px(im, x, y, mainRamp[Math.max(0, maxM - 1)]);
                } else if (dx <= 9) {
                    DarkOccult16.px(im, x, y, ((x + y) & 1) == 0 ? mainRamp[Math.max(0, maxM - 2)] : mainRamp[Math.max(0, maxM - 1)]);
                } else if (dx <= 12) {
                    DarkOccult16.px(im, x, y, accentRamp[Math.min(maxA, 4)]);
                } else {
                    // Keep outer corners bright & luminous so small PixelMesh.box UVs at (0,0) still glow cyan
                    DarkOccult16.px(im, x, y, accentRamp[Math.min(maxA, 3)]);
                }
            }
        }
        // Sharp crystalline top-left specular ridges
        DarkOccult16.px(im, 0, 0, mainRamp[Math.max(0, maxM - 1)]);
        DarkOccult16.px(im, 1, 0, mainRamp[Math.max(0, maxM - 2)]);
        DarkOccult16.px(im, 0, 1, mainRamp[Math.max(0, maxM - 2)]);
        DarkOccult16.px(im, 5, 5, mainRamp[maxM]);
        DarkOccult16.px(im, 6, 4, mainRamp[maxM]);
        DarkOccult16.px(im, 4, 6, mainRamp[maxM]);
        DarkOccult16.px(im, 10, 10, accentRamp[Math.min(maxA, 5)]);
        return im;
    }

    static BufferedImage texOvergrownCasing() {
        // Warm weathered-copper & livingrock mossy plinth matching [32x32] Overgrown Atlas Core
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, false);
        DarkOccult16.bevelPlate(im, 2, 2, 13, 13, DarkOccult16.LIVINGROCK, false);
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                if (((x * 7 + y * 13) % 7) == 0) {
                    DarkOccult16.px(im, x, y, DarkOccult16.WEATHERED_COPPER[3]);
                }
            }
        }
        // Creeping lush Botania moss clusters along top & corners
        int[][] moss = {
                {1, 1}, {2, 1}, {3, 1}, {4, 1}, {1, 2}, {2, 2}, {3, 2}, {5, 1},
                {10, 1}, {11, 1}, {12, 1}, {13, 1}, {14, 1}, {13, 2}, {14, 2}, {12, 2},
                {1, 13}, {2, 13}, {2, 14}, {3, 14}, {12, 14}, {13, 13}, {14, 13}, {14, 12}
        };
        for (int i = 0; i < moss.length; i++) {
            DarkOccult16.px(im, moss[i][0], moss[i][1], DarkOccult16.MOSS_VINE[(i % 3) + 2]);
        }
        DarkOccult16.px(im, 2, 1, DarkOccult16.MOSS_VINE[4]);
        DarkOccult16.px(im, 13, 1, DarkOccult16.MOSS_VINE[4]);
        return im;
    }

    static BufferedImage texOvergrownRune() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, false);
        DarkOccult16.frame(im, 1, 1, 14, 14, DarkOccult16.AGED_BRASS[4], DarkOccult16.AGED_BRASS[1]);
        DarkOccult16.rect(im, 2, 2, 13, 13, DarkOccult16.SLATE[0]);
        DarkOccult16.frame(im, 2, 2, 13, 13, DarkOccult16.MOSS_VINE[3], DarkOccult16.MOSS_VINE[1]);
        // Bright glowing Botania mana-cyan rune glyph centered cleanly
        DarkOccult16.runeGlyph(im, 5, 5, 1, DarkOccult16.CRYO_CYAN);
        DarkOccult16.px(im, 7, 7, DarkOccult16.CRYO_CYAN[6]);
        DarkOccult16.px(im, 8, 7, DarkOccult16.CRYO_CYAN[6]);
        // Tiny creeping moss tendrils in corners only (keeps rune crisp and open)
        DarkOccult16.px(im, 2, 2, DarkOccult16.MOSS_VINE[4]);
        DarkOccult16.px(im, 3, 2, DarkOccult16.MOSS_VINE[3]);
        DarkOccult16.px(im, 2, 3, DarkOccult16.MOSS_VINE[3]);
        DarkOccult16.px(im, 13, 12, DarkOccult16.MOSS_VINE[3]);
        DarkOccult16.px(im, 12, 13, DarkOccult16.MOSS_VINE[3]);
        DarkOccult16.px(im, 13, 13, DarkOccult16.MOSS_VINE[4]);
        return im;
    }

    static BufferedImage texOvergrownVines() {
        BufferedImage im = DarkOccult16.img(); // transparent alpha=0 by default
        // Organic hanging Botania moss vines hugging the outer corner posts & top crown while leaving center open
        int[] cols = {0, 1, 3, 12, 14, 15};
        int[] lens = {14, 11, 8, 9, 12, 14};
        for (int i = 0; i < cols.length; i++) {
            int cx = cols[i];
            int len = lens[i];
            for (int y = 0; y < len; y++) {
                int wobble = ((y / 3 + i) % 2 == 0) ? 0 : (cx < 8 ? 1 : -1);
                int x = Math.max(0, Math.min(15, cx + wobble));
                int shade = (y < 2) ? 3 : (y == len - 1 ? 4 : ((y & 1) == 0 ? 2 : 3));
                DarkOccult16.px(im, x, y, DarkOccult16.MOSS_VINE[shade]);
                if (y % 4 == 2 && x + 1 < 16 && (x < 4 || x > 10)) {
                    DarkOccult16.px(im, x + 1, y, DarkOccult16.MOSS_VINE[4]);
                }
            }
        }
        // Top moss swag framing upper rail without obscuring crystal/rune core
        for (int x = 0; x < 16; x++) {
            if (x % 3 != 1) {
                DarkOccult16.px(im, x, 0, DarkOccult16.MOSS_VINE[2]);
            }
            if (x <= 4 || x >= 11 || x == 7 || x == 8) {
                DarkOccult16.px(im, x, 1, DarkOccult16.MOSS_VINE[3]);
            }
            if (x <= 3 || x >= 12) {
                DarkOccult16.px(im, x, 2, DarkOccult16.MOSS_VINE[4]);
            }
        }
        // Glowing Botania mana-cyan blossoms along the vines
        DarkOccult16.px(im, 1, 6, DarkOccult16.CRYO_CYAN[5]);
        DarkOccult16.px(im, 14, 8, DarkOccult16.CRYO_CYAN[5]);
        DarkOccult16.px(im, 3, 3, DarkOccult16.CRYO_CYAN[4]);
        DarkOccult16.px(im, 12, 4, DarkOccult16.CRYO_CYAN[4]);
        return im;
    }

    static BufferedImage texCasingSide(boolean formed) {
        // 100% SYMMETRIC dark weathered-copper & dark-bronze plate with aged-brass inset trim & central glowing cyan rivet/eye port!
        BufferedImage im = DarkOccult16.img();
        // Outer dark weathered-copper armored bezel (0..15)
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int edge = Math.min(Math.min(x, 15 - x), Math.min(y, 15 - y));
                if (edge == 0) {
                    DarkOccult16.px(im, x, y, (x == 0 || y == 0) ? DarkOccult16.DARK_COPPER[4] : DarkOccult16.DARK_COPPER[1]);
                } else if (edge == 1) {
                    DarkOccult16.px(im, x, y, DarkOccult16.DARK_COPPER[3]);
                } else if (edge == 2) {
                    // Crisp aged-brass inset trim ring (2..13)
                    boolean hi = (x == 2 || y == 2);
                    DarkOccult16.px(im, x, y, hi ? DarkOccult16.AGED_BRASS[5] : DarkOccult16.AGED_BRASS[2]);
                } else {
                    // Symmetric recessed dark-bronze & copper core panel (3..12)
                    int dx = Math.abs(x - 7) + Math.abs(y - 7);
                    int idx = (dx <= 5) ? 3 : 2;
                    if (((x + y) & 1) == 0 && edge == 3) idx = 1;
                    DarkOccult16.px(im, x, y, DarkOccult16.DARK_COPPER[idx]);
                }
            }
        }
        // Symmetric weathered verdigris patina accents at mid-edges
        for (int[] pat : new int[][]{{7, 1}, {8, 1}, {7, 14}, {8, 14}, {1, 7}, {1, 8}, {14, 7}, {14, 8}}) {
            DarkOccult16.px(im, pat[0], pat[1], DarkOccult16.WEATHERED_COPPER[3]);
        }
        // 4 symmetric aged-brass corner bolts at (1,1),(14,1),(1,14),(14,14)
        for (int[] b : new int[][]{{1, 1}, {14, 1}, {1, 14}, {14, 14}}) {
            DarkOccult16.px(im, b[0], b[1], DarkOccult16.AGED_BRASS[6]);
        }
        // Symmetric inner bronze corner notches (4,4),(11,4),(4,11),(11,11)
        for (int[] c : new int[][]{{4, 4}, {11, 4}, {4, 11}, {11, 11}}) {
            DarkOccult16.px(im, c[0], c[1], DarkOccult16.BRONZE[1]);
        }
        // Symmetric central 6x6 aged-brass & dark-iron eye bezel (5..10)
        DarkOccult16.frame(im, 5, 5, 10, 10, DarkOccult16.AGED_BRASS[5], DarkOccult16.AGED_BRASS[2]);
        DarkOccult16.rect(im, 6, 6, 9, 9, DarkOccult16.CAST_IRON[0]);
        // Central 2x2 glowing cryo-cyan rivet/eye port (7..8)
        if (formed) {
            DarkOccult16.px(im, 7, 7, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.px(im, 8, 7, DarkOccult16.CRYO_CYAN[5]);
            DarkOccult16.px(im, 7, 8, DarkOccult16.CRYO_CYAN[5]);
            DarkOccult16.px(im, 8, 8, DarkOccult16.OCCULT_VIOLET[5]);
            // Subtle formed cardinal cyan glow pips on bezel
            DarkOccult16.px(im, 7, 4, DarkOccult16.CRYO_CYAN[3]);
            DarkOccult16.px(im, 8, 4, DarkOccult16.CRYO_CYAN[3]);
            DarkOccult16.px(im, 7, 11, DarkOccult16.CRYO_CYAN[3]);
            DarkOccult16.px(im, 8, 11, DarkOccult16.CRYO_CYAN[3]);
        } else {
            DarkOccult16.px(im, 7, 7, DarkOccult16.CRYO_CYAN[5]);
            DarkOccult16.px(im, 8, 7, DarkOccult16.CRYO_CYAN[4]);
            DarkOccult16.px(im, 7, 8, DarkOccult16.CRYO_CYAN[4]);
            DarkOccult16.px(im, 8, 8, DarkOccult16.CRYO_CYAN[3]);
        }
        return im;
    }

    static BufferedImage texCasingTop() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, true);
        DarkOccult16.frame(im, 2, 2, 13, 13, DarkOccult16.AGED_BRASS[5], DarkOccult16.AGED_BRASS[2]);
        DarkOccult16.rivets(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS);
        return im;
    }

    static BufferedImage texFrostColumn() {
        // Seamless vertical glowing cyan-to-white frost energy spine (ZERO horizontal seams!)
        BufferedImage im = DarkOccult16.img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int dist = Math.abs(x * 2 - 15) / 2;
                int wave = ((y + x * 2) % 4 == 0) ? 1 : 0;
                int idx = Math.max(2, Math.min(6, 6 - dist / 2 - wave));
                DarkOccult16.px(im, x, y, DarkOccult16.CRYO_CYAN[idx]);
            }
            DarkOccult16.px(im, 0, y, DarkOccult16.BRONZE[2]);
            DarkOccult16.px(im, 15, y, DarkOccult16.BRONZE[1]);
            DarkOccult16.px(im, 7, y, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.px(im, 8, y, (y % 3 == 0) ? DarkOccult16.CRYO_CYAN[6] : DarkOccult16.CRYO_CYAN[5]);
        }
        return im;
    }

    static BufferedImage texCasingMedallion() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        DarkOccult16.frame(im, 1, 1, 14, 14, DarkOccult16.AGED_BRASS[4], DarkOccult16.AGED_BRASS[1]);
        DarkOccult16.rect(im, 2, 2, 13, 13, DarkOccult16.CAST_IRON[0]);
        DarkOccult16.gearIcon(im, 7, 7, 5, DarkOccult16.AGED_BRASS);
        DarkOccult16.px(im, 7, 7, DarkOccult16.CRYO_CYAN[4]);
        return im;
    }

    static int mixRgb(int c1, int c2, double t) {
        double k = Math.max(0.0, Math.min(1.0, t));
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = (int) Math.round(r1 + (r2 - r1) * k);
        int g = (int) Math.round(g1 + (g2 - g1) * k);
        int b = (int) Math.round(b1 + (b2 - b1) * k);
        return (r << 16) | (g << 8) | b;
    }

    static double pillarFacet(int x, int y, double phaseShift, double freqDiag, double freqVert) {
        double angY = (y * 2.0 * Math.PI) / 16.0;
        double angX = (x * 2.0 * Math.PI) / 16.0;
        double v = 0.50
                + 0.28 * Math.sin(angY * freqVert + angX * freqDiag + phaseShift)
                + 0.14 * Math.cos(angY * (freqVert + 1.0) - angX * (freqDiag * 0.5) + phaseShift * 1.7)
                + 0.08 * Math.sin((angX - angY) * 2.0 + phaseShift * 0.6);
        return Math.max(0.0, Math.min(1.0, v));
    }

    /**
     * Tier 0 - Atlas Conduit 16px (`ap16_conduit_ice.png`):
     * Bright white-cyan central spine (x=7..8), vivid icy turquoise-aqua inner aura (x=6,9),
     * pale frost sky-blue faceted outer field (x=4..5, 10..11 + margins) with crisp diagonal white frost sparkles.
     * Vertically seamless mod 16 so stacked blocks and GlowModels cross-block gradients join invisibly.
     */
    static BufferedImage texConduitIce16() {
        BufferedImage im = DarkOccult16.img();
        int[] skyRamp = {0x6EA8F4, 0x7EB8FF, 0x90C4FF, 0xA2CEFF, 0xB8DCFF};
        int[] aquaAura = {0x26D6CA, 0x2EE0D4, 0x42ECE0};
        int[] coreSpine = {0xE2FFFF, 0xECFFFF, 0xF5FFFF};

        for (int y = 0; y < 16; y++) {
            double angY = (y * 2.0 * Math.PI) / 16.0;
            for (int x = 0; x < 16; x++) {
                int col;
                if (x == 7 || x == 8) {
                    double s = Math.sin(angY + (x == 7 ? 0.0 : 0.6));
                    int idx = (y == 0 || y == 15) ? 1 : (s > 0.4 ? 2 : (s < -0.4 ? 0 : 1));
                    col = coreSpine[idx];
                } else if (x == 6 || x == 9) {
                    double s = Math.sin(angY * 2.0 + (x == 6 ? 0.3 : 1.1));
                    int idx = (y == 0 || y == 15) ? 1 : (s > 0.35 ? 2 : (s < -0.35 ? 0 : 1));
                    col = aquaAura[idx];
                } else {
                    double f = pillarFacet(x, y, 0.4, 2.0, 1.0);
                    int idx = Math.min(skyRamp.length - 1, (int) (f * skyRamp.length));
                    col = skyRamp[idx];
                }
                DarkOccult16.px(im, x, y, col);
            }
        }
        // Crisp diagonal white frost sparkles (matching 32x32 conduit_ice.png)
        int[][] frostSparkles = {
                {4, 3, 0xF4FCFF}, {5, 2, 0xFFFFFF},
                {10, 6, 0xFFFFFF}, {11, 5, 0xEAF8FF},
                {5, 10, 0xEAF8FF}, {4, 11, 0xFFFFFF},
                {11, 13, 0xFFFFFF}, {10, 14, 0xE6F6FF},
                {1, 4, 0xFFFFFF}, {2, 3, 0xE8F8FF},
                {13, 8, 0xFFFFFF}, {14, 7, 0xE8F8FF},
                {2, 12, 0xFFFFFF}, {14, 2, 0xF0FAFF}
        };
        for (int[] sp : frostSparkles) {
            DarkOccult16.px(im, sp[0], sp[1], sp[2]);
        }
        return im;
    }

    /**
     * Tier 1 - Channel Expander 16px (`ap16_pillar_beam_cyan.png`):
     * Bright white-azure central spine (x=7..8), electric azure inner rim (x=6,9),
     * rich deep cobalt / sapphire royal blue outer field (x=4..5, 10..11 + margins) with starlight motes.
     * Vertically seamless mod 16 and core-aligned with Tier 0 & Tier 2 for smooth GlowModels vertical gradients.
     */
    static BufferedImage texPillarBeamCobalt16() {
        BufferedImage im = DarkOccult16.img();
        int[] cobaltRamp = {0x0D2B75, 0x123892, 0x1848AD, 0x205BC4, 0x2D70DC};
        int[] azureRim = {0x1E6EE8, 0x267CF2, 0x3F94FF};
        int[] coreSpine = {0xD8F0FF, 0xE4F6FF, 0xF0FAFF};

        for (int y = 0; y < 16; y++) {
            double angY = (y * 2.0 * Math.PI) / 16.0;
            for (int x = 0; x < 16; x++) {
                int col;
                if (x == 7 || x == 8) {
                    double s = Math.sin(angY + (x == 7 ? 0.2 : 0.9));
                    int idx = (y == 0 || y == 15) ? 1 : (s > 0.4 ? 2 : (s < -0.4 ? 0 : 1));
                    col = coreSpine[idx];
                } else if (x == 6 || x == 9) {
                    double s = Math.sin(angY * 2.0 + (x == 6 ? 0.7 : 1.9));
                    int idx = (y == 0 || y == 15) ? 1 : (s > 0.35 ? 2 : (s < -0.35 ? 0 : 1));
                    col = azureRim[idx];
                } else {
                    double f = pillarFacet(x, y, 2.1, 2.0, 1.0);
                    int idx = Math.min(cobaltRamp.length - 1, (int) (f * cobaltRamp.length));
                    col = cobaltRamp[idx];
                }
                DarkOccult16.px(im, x, y, col);
            }
        }
        // Starlight sapphire motes (matching 32x32 conduit_blue.png)
        int[][] stars = {
                {4, 2, 0x8AC8FF}, {11, 4, 0xB8E0FF}, {5, 7, 0x76B8FF},
                {10, 9, 0xC6E8FF}, {4, 12, 0xA8D8FF}, {11, 14, 0x78BEFF},
                {1, 3, 0x9AD2FF}, {2, 10, 0xC0E4FF}, {13, 6, 0x96CEFF}, {14, 13, 0xB8E0FF}
        };
        for (int[] st : stars) {
            DarkOccult16.px(im, st[0], st[1], st[2]);
        }
        return im;
    }

    /**
     * Tier 2 - Quantum Channel Expander 16px (`ap16_pillar_beam_quantum.png`, 16 x 16*frames animated strip):
     * Bright white-lilac core spine (x=7..8), vivid electric amethyst-violet inner rim (x=6,9),
     * deep quantum amethyst-purple faceted outer field (x=4..5, 10..11 + margins) with drifting twinkling sparkles.
     */
    static BufferedImage texPillarBeamQuantum16(int frames) {
        BufferedImage strip = new BufferedImage(16, 16 * frames, BufferedImage.TYPE_INT_ARGB);
        int[] amethystRamp = {0x260C58, 0x3D1782, 0x5A22AD, 0x7433CE, 0x904DE8};
        int[][] sparkleSeeds = {
                {4, 2, 0}, {11, 5, 4}, {5, 8, 9}, {10, 11, 14},
                {4, 13, 18}, {11, 1, 21}, {5, 4, 11}, {10, 14, 6},
                {1, 3, 2}, {2, 9, 13}, {13, 7, 7}, {14, 12, 19}
        };

        for (int f = 0; f < frames; f++) {
            double phase = (f * 2.0 * Math.PI) / frames;
            int yOff = f * 16;
            for (int y = 0; y < 16; y++) {
                double angY = (y * 2.0 * Math.PI) / 16.0;
                // Smooth upward flowing quantum harmonic wave (matching 32x32 conduit_quantum.png!)
                double wave = 0.5 + 0.35 * Math.sin(angY * 2.0 + phase) + 0.15 * Math.cos(angY * 3.0 - phase * 2.0);
                for (int x = 0; x < 16; x++) {
                    int col;
                    if (x == 7 || x == 8) {
                        col = mixRgb(0xF0D2FF, 0xFCEBFF, 0.35 + 0.65 * wave);
                    } else if (x == 6 || x == 9) {
                        col = mixRgb(0x9842F5, 0xC684FF, 0.25 + 0.75 * wave);
                    } else {
                        double facet = pillarFacet(x, y, 3.8 + 0.35 * Math.sin(phase), 2.0, 1.0);
                        int idx = Math.min(amethystRamp.length - 1, (int) (facet * amethystRamp.length));
                        int base = amethystRamp[idx];
                        // Subtle upward shimmer across amethyst facets
                        col = mixRgb(base, 0x9A56FF, Math.max(0.0, (wave - 0.55) * 0.42));
                    }
                    strip.setRGB(x, yOff + y, 0xFF000000 | col);
                }
            }
            // Twinkling & gently drifting quantum lilac starlight sparkles
            for (int[] sp : sparkleSeeds) {
                int sx = sp[0];
                int sy = Math.floorMod(sp[1] - (f / 4), 16);
                double twinkle = 0.5 + 0.5 * Math.sin(phase * 2.0 + sp[2] * 0.9);
                if (twinkle > 0.48) {
                    double k = (twinkle - 0.48) / 0.52;
                    int prev = strip.getRGB(sx, yOff + sy) & 0xFFFFFF;
                    int lit = mixRgb(prev, 0xFCEBFF, 0.45 + 0.55 * k);
                    strip.setRGB(sx, yOff + sy, 0xFF000000 | lit);
                }
            }
        }
        return strip;
    }

    /** Carved ancient mossy golem-stone (LIVINGROCK + creeping MOSS_VINE) for Atlant head sides/nose. */
    static BufferedImage texAtlantStone() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.LIVINGROCK, false);
        // Subtle carved stone mortar & weathering
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                if (((x * 5 + y * 11) % 13) == 0) {
                    DarkOccult16.px(im, x, y, DarkOccult16.LIVINGROCK[1]);
                }
            }
        }
        // Creeping moss tufts
        for (int[] m : new int[][]{{2, 2}, {3, 2}, {2, 3}, {12, 11}, {13, 11}, {13, 12}, {12, 12}}) {
            DarkOccult16.px(im, m[0], m[1], DarkOccult16.MOSS_VINE[3]);
        }
        DarkOccult16.px(im, 2, 2, DarkOccult16.MOSS_VINE[4]);
        DarkOccult16.px(im, 13, 11, DarkOccult16.MOSS_VINE[4]);
        return im;
    }

    static BufferedImage texAtlantBody(boolean formed) {
        // Ancient mossy golem-stone torso (LIVINGROCK + MOSS_VINE + dark-copper shoulder trim + glowing cyan chest core)
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.LIVINGROCK, false);
        // Sculpted dark-copper shoulder harness & lower collar trim
        for (int x = 1; x <= 14; x++) {
            DarkOccult16.px(im, x, 1, DarkOccult16.DARK_COPPER[4]);
            DarkOccult16.px(im, x, 2, DarkOccult16.DARK_COPPER[2]);
            DarkOccult16.px(im, x, 13, DarkOccult16.DARK_COPPER[3]);
            DarkOccult16.px(im, x, 14, DarkOccult16.AGED_BRASS[2]);
        }
        // Creeping Botania-style moss vines draping across the stone chest
        int[][] vines = {
                {2, 3}, {3, 3}, {3, 4}, {4, 4}, {2, 5}, {3, 5}, {2, 6},
                {13, 3}, {12, 3}, {12, 4}, {13, 4}, {13, 5}, {12, 9}, {13, 10}, {12, 11}, {11, 11}, {3, 11}, {4, 12}
        };
        for (int i = 0; i < vines.length; i++) {
            DarkOccult16.px(im, vines[i][0], vines[i][1], DarkOccult16.MOSS_VINE[(i % 3) + 2]);
        }
        // Central recessed iron socket with glowing cryo-cyan '+' chest core (matches [32x32] mossy stone Atlants!)
        DarkOccult16.frame(im, 5, 5, 10, 10, DarkOccult16.DARK_COPPER[4], DarkOccult16.CAST_IRON[1]);
        DarkOccult16.rect(im, 6, 6, 9, 9, DarkOccult16.CAST_IRON[0]);
        int cHi = formed ? DarkOccult16.CRYO_CYAN[6] : DarkOccult16.CRYO_CYAN[5];
        int cMid = formed ? DarkOccult16.CRYO_CYAN[5] : DarkOccult16.CRYO_CYAN[3];
        DarkOccult16.rect(im, 7, 6, 8, 9, cMid);
        DarkOccult16.rect(im, 6, 7, 9, 8, cMid);
        DarkOccult16.rect(im, 7, 7, 8, 8, cHi);
        return im;
    }

    static BufferedImage texAtlantLimb() {
        // Carved mossy golem-stone arms & legs with dark-copper & aged-brass bracer bands
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.LIVINGROCK, false);
        // Dark-copper & aged-brass bracer cuffs
        for (int x = 1; x <= 14; x++) {
            DarkOccult16.px(im, x, 4, DarkOccult16.DARK_COPPER[2]);
            DarkOccult16.px(im, x, 5, DarkOccult16.DARK_COPPER[4]);
            DarkOccult16.px(im, x, 6, DarkOccult16.AGED_BRASS[4]);
            DarkOccult16.px(im, x, 10, DarkOccult16.DARK_COPPER[2]);
            DarkOccult16.px(im, x, 11, DarkOccult16.DARK_COPPER[4]);
            DarkOccult16.px(im, x, 12, DarkOccult16.AGED_BRASS[3]);
        }
        // Mossy stone creeping vines
        for (int[] m : new int[][]{{3, 2}, {4, 2}, {3, 3}, {11, 7}, {12, 7}, {12, 8}, {4, 8}, {5, 9}}) {
            DarkOccult16.px(im, m[0], m[1], DarkOccult16.MOSS_VINE[3]);
        }
        DarkOccult16.px(im, 3, 2, DarkOccult16.MOSS_VINE[4]);
        DarkOccult16.px(im, 12, 7, DarkOccult16.MOSS_VINE[4]);
        return im;
    }

    static BufferedImage texAtlantBelt() {
        // Dark weathered-copper & aged-brass belt, boots & capital palm pads contrasting cleanly against mossy stone
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, false);
        DarkOccult16.frame(im, 1, 1, 14, 14, DarkOccult16.AGED_BRASS[5], DarkOccult16.AGED_BRASS[2]);
        DarkOccult16.rect(im, 6, 5, 9, 10, DarkOccult16.AGED_BRASS[4]);
        DarkOccult16.rect(im, 7, 6, 8, 9, DarkOccult16.LIVINGROCK[3]);
        DarkOccult16.px(im, 2, 13, DarkOccult16.MOSS_VINE[3]);
        DarkOccult16.px(im, 13, 2, DarkOccult16.MOSS_VINE[3]);
        return im;
    }

    static BufferedImage texAtlantHead(boolean formed) {
        // Carved mossy golem-stone face (LIVINGROCK) + dark-copper brow ridge + moss vines + glowing cryo-cyan eyes
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.LIVINGROCK, false);
        // Dark-copper & aged-brass brow crown ridge
        DarkOccult16.rect(im, 1, 1, 14, 3, DarkOccult16.DARK_COPPER[3]);
        DarkOccult16.hline(im, 1, 14, 3, DarkOccult16.AGED_BRASS[4]);
        // Stoic recessed stone eye sockets (y=5..7)
        DarkOccult16.rect(im, 3, 5, 6, 7, DarkOccult16.CAST_IRON[0]);
        DarkOccult16.rect(im, 9, 5, 12, 7, DarkOccult16.CAST_IRON[0]);
        int eyeHi = formed ? DarkOccult16.CRYO_CYAN[6] : DarkOccult16.CRYO_CYAN[5];
        int eyeMid = formed ? DarkOccult16.CRYO_CYAN[5] : DarkOccult16.CRYO_CYAN[3];
        DarkOccult16.rect(im, 4, 6, 5, 6, eyeHi);
        DarkOccult16.px(im, 5, 6, eyeMid);
        DarkOccult16.rect(im, 10, 6, 11, 6, eyeHi);
        DarkOccult16.px(im, 10, 6, eyeMid);
        // Forehead glowing rune when formed
        if (formed) {
            DarkOccult16.px(im, 7, 2, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.px(im, 8, 2, DarkOccult16.CRYO_CYAN[5]);
        }
        // Creeping moss vines along stone temples & cheek
        for (int[] m : new int[][]{{1, 4}, {2, 4}, {1, 5}, {2, 8}, {1, 9}, {13, 4}, {14, 4}, {14, 5}, {13, 9}}) {
            DarkOccult16.px(im, m[0], m[1], DarkOccult16.MOSS_VINE[3]);
        }
        DarkOccult16.px(im, 2, 4, DarkOccult16.MOSS_VINE[4]);
        DarkOccult16.px(im, 13, 4, DarkOccult16.MOSS_VINE[4]);
        // Chiseled stone jaw & beard lines (y=11..14)
        for (int y = 11; y <= 14; y++) {
            DarkOccult16.hline(im, 2, 13, y, (y % 2 == 0) ? DarkOccult16.LIVINGROCK[2] : DarkOccult16.LIVINGROCK[3]);
        }
        DarkOccult16.hline(im, 4, 11, 11, DarkOccult16.LIVINGROCK[1]);
        return im;
    }

    static BufferedImage texExpanderCore(int[] mainRamp, int[] frameRamp, boolean quantum) {
        BufferedImage im = DarkOccult16.frostedGlass16(mainRamp, true);
        // Dark iron containment ribs around 16x16 core
        DarkOccult16.frame(im, 0, 0, 15, 15, frameRamp[3], frameRamp[0]);
        // Horizontal & vertical dark lattice bars
        for (int i = 1; i <= 14; i++) {
            DarkOccult16.px(im, i, 4, frameRamp[1]);
            DarkOccult16.px(im, i, 11, frameRamp[1]);
        }
        // Glowing central rune / prism
        DarkOccult16.runeGlyph(im, 5, 5, quantum ? 3 : 4, quantum ? DarkOccult16.CRYO_CYAN : mainRamp);
        if (quantum) {
            // Dual-tone cyan-violet corner sparkles
            DarkOccult16.px(im, 2, 2, DarkOccult16.CRYO_CYAN[5]);
            DarkOccult16.px(im, 13, 2, DarkOccult16.OCCULT_VIOLET[6]);
            DarkOccult16.px(im, 2, 13, DarkOccult16.OCCULT_VIOLET[6]);
            DarkOccult16.px(im, 13, 13, DarkOccult16.CRYO_CYAN[5]);
        }
        return im;
    }

    static BufferedImage texExpanderTop(int[] bodyRamp, int[] trimRamp, int[] glowRamp) {
        BufferedImage im = DarkOccult16.bevelPlate(bodyRamp, false);
        DarkOccult16.frame(im, 2, 2, 13, 13, trimRamp[5], trimRamp[1]);
        DarkOccult16.rect(im, 4, 4, 11, 11, bodyRamp[0]);
        DarkOccult16.frame(im, 5, 5, 10, 10, glowRamp[5], glowRamp[3]);
        DarkOccult16.rect(im, 7, 7, 8, 8, glowRamp[6]);
        return im;
    }

    static BufferedImage texBushingFace() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        // Dark copper inner structural casing
        DarkOccult16.bevelPlate(im, 2, 2, 13, 13, DarkOccult16.DARK_COPPER, false);
        // Aged-brass socket collar (5..10)
        DarkOccult16.bevelPlate(im, 5, 5, 10, 10, DarkOccult16.AGED_BRASS, false);
        // Dark iron recess (6..9)
        DarkOccult16.rect(im, 6, 6, 9, 9, DarkOccult16.CAST_IRON[0]);
        // Central 2x2 glowing cyan socket (7..8)
        DarkOccult16.rect(im, 7, 7, 8, 8, DarkOccult16.CRYO_CYAN[5]);
        DarkOccult16.px(im, 7, 7, DarkOccult16.CRYO_CYAN[6]);
        DarkOccult16.px(im, 8, 8, DarkOccult16.CRYO_CYAN[4]);
        return im;
    }

    static BufferedImage texDiodeBody() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false);
        DarkOccult16.frame(im, 2, 2, 13, 13, DarkOccult16.CAST_IRON[4], DarkOccult16.CAST_IRON[0]);
        DarkOccult16.rivets(im, 2, 2, 13, 13, DarkOccult16.AGED_BRASS);
        return im;
    }

    /**
     * Directional cryo-diode arrow plate:
     * top=false (east/west faces, UV z=3..13 -> u=3..13, v=3..13): arrow points LEFT (-u = -Z = north facing)
     * top=true (up/down faces, UV x=3..13, z=3..13): arrow points UP (-v = -Z = north facing)
     */
    static BufferedImage texDiodeArrow(boolean top) {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false);
        DarkOccult16.bevelPlate(im, 3, 3, 12, 12, DarkOccult16.CAST_IRON, false);
        DarkOccult16.frame(im, 4, 4, 11, 11, DarkOccult16.AGED_BRASS[4], DarkOccult16.AGED_BRASS[1]);
        DarkOccult16.rect(im, 5, 5, 10, 10, DarkOccult16.CAST_IRON[0]);
        // Crisp glowing cyan chevron pointing -Z
        if (!top) {
            // Pointing LEFT (-u) for east/west faces (wait: on east face u=0..16 runs south->north? Actually in MC auto-UV, east face u runs +Z -> -Z? Let's draw a symmetric chevron using explicit UVs in model!)
            // Here arrow points LEFT (-x in texture)
            DarkOccult16.px(im, 5, 7, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.px(im, 5, 8, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.rect(im, 6, 6, 7, 9, DarkOccult16.CRYO_CYAN[5]);
            DarkOccult16.rect(im, 8, 5, 8, 10, DarkOccult16.CRYO_CYAN[4]);
            DarkOccult16.rect(im, 8, 7, 10, 8, DarkOccult16.CRYO_CYAN[5]);
        } else {
            // Pointing UP (-y in texture = north -Z)
            DarkOccult16.px(im, 7, 5, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.px(im, 8, 5, DarkOccult16.CRYO_CYAN[6]);
            DarkOccult16.rect(im, 6, 6, 9, 7, DarkOccult16.CRYO_CYAN[5]);
            DarkOccult16.rect(im, 5, 8, 10, 8, DarkOccult16.CRYO_CYAN[4]);
            DarkOccult16.rect(im, 7, 8, 8, 10, DarkOccult16.CRYO_CYAN[5]);
        }
        return im;
    }

    /**
     * Semi-transparent cool icy-blue frosted cryo-glass wall for horizontal side faces (east/west) spanning y0..y1.
     * Crisp 1px dark-bronze/aged-brass edge trim on y0 and y1, ice-white frost specular line on y0+1,
     * and unmistakable cryo-blue transparent interior (alpha 56..74) so snowmen couriers inside are crystal clear!
     */
    static BufferedImage texPipeGlassH(int y0, int y1, boolean lit, boolean dense) {
        BufferedImage im = DarkOccult16.img(); // fully transparent outside y0..y1
        int[] railRamp = dense ? DarkOccult16.AGED_BRASS : DarkOccult16.BRONZE;
        int glassTint = dense ? (lit ? 0x5EB6F6 : 0x4E9CE4) : (lit ? 0x6EC2FA : 0x5CA8EA);
        int glassDeep = dense ? 0x3E86D4 : 0x4C94DC;
        int baseAlpha = lit ? (dense ? 72 : 64) : (dense ? 62 : 56);

        for (int x = 0; x < 16; x++) {
            // Outer 1px opaque dark-bronze / aged-brass edge trim
            int hiRail = ((x / 2) & 1) == 0 ? railRamp[4] : railRamp[3];
            int loRail = ((x / 2) & 1) == 0 ? railRamp[2] : railRamp[1];
            DarkOccult16.px(im, x, y0, hiRail);
            DarkOccult16.px(im, x, y1, loRail);

            // Clear semi-transparent cool icy-blue cryo-glass interior
            for (int y = y0 + 1; y <= y1 - 1; y++) {
                int a = baseAlpha;
                int c = ((y == y1 - 1) && !lit) ? glassDeep : glassTint;
                // Crisp 1px frost-white specular highlight along upper-inner glass edge
                if (y == y0 + 1 && (x % 4 != 3)) {
                    c = 0xE2F6FF;
                    a = lit ? 195 : 165;
                }
                // Subtle diagonal icy-blue crystalline sheen pixel
                if ((x + y) % 8 == 0 && y > y0 + 1 && y < y1 - 1) {
                    c = 0xBCE8FF;
                    a = lit ? 130 : 105;
                }
                // Active glowing frost-blue inner rim along lower inner edge
                if (lit && (y == y1 - 1) && ((x % 3) != 0)) {
                    c = 0x8CD8FF;
                    a = 180;
                }
                DarkOccult16.pxAlpha(im, x, y, c, a);
            }
        }
        return im;
    }

    /** Semi-transparent cool icy-blue frosted cryo-glass wall for top/bottom faces (up/down) spanning x0..x1. */
    static BufferedImage texPipeGlassV(int x0, int x1, boolean lit, boolean dense) {
        BufferedImage im = DarkOccult16.img();
        int[] railRamp = dense ? DarkOccult16.AGED_BRASS : DarkOccult16.BRONZE;
        int glassTint = dense ? (lit ? 0x5EB6F6 : 0x4E9CE4) : (lit ? 0x6EC2FA : 0x5CA8EA);
        int glassDeep = dense ? 0x3E86D4 : 0x4C94DC;
        int baseAlpha = lit ? (dense ? 72 : 64) : (dense ? 62 : 56);

        for (int y = 0; y < 16; y++) {
            int hiRail = ((y / 2) & 1) == 0 ? railRamp[4] : railRamp[3];
            int loRail = ((y / 2) & 1) == 0 ? railRamp[2] : railRamp[1];
            DarkOccult16.px(im, x0, y, hiRail);
            DarkOccult16.px(im, x1, y, loRail);

            for (int x = x0 + 1; x <= x1 - 1; x++) {
                int a = baseAlpha;
                int c = ((x == x1 - 1) && !lit) ? glassDeep : glassTint;
                if (x == x0 + 1 && (y % 4 != 3)) {
                    c = 0xE2F6FF;
                    a = lit ? 195 : 165;
                }
                if ((x + y) % 8 == 0 && x > x0 + 1 && x < x1 - 1) {
                    c = 0xBCE8FF;
                    a = lit ? 130 : 105;
                }
                if (lit && (x == x1 - 1) && ((y % 3) != 0)) {
                    c = 0x8CD8FF;
                    a = 180;
                }
                DarkOccult16.pxAlpha(im, x, y, c, a);
            }
        }
        return im;
    }

    /** Semi-transparent cool icy-blue frosted glass window pane for closed hub faces (p0..p1, p0..p1). */
    static BufferedImage texPipeGlassEnd(int p0, int p1, boolean lit, boolean dense) {
        BufferedImage im = DarkOccult16.img();
        int glassTint = dense ? (lit ? 0x5EB6F6 : 0x4E9CE4) : (lit ? 0x6EC2FA : 0x5CA8EA);
        int baseAlpha = lit ? 70 : 58;
        for (int y = p0; y <= p1; y++) {
            for (int x = p0; x <= p1; x++) {
                DarkOccult16.pxAlpha(im, x, y, glassTint, baseAlpha);
            }
        }
        // Crisp 1px top-left frost specular corner highlight
        DarkOccult16.pxAlpha(im, p0, p0, 0xE6F8FF, 190);
        DarkOccult16.pxAlpha(im, p0 + 1, p0, 0xD0F0FF, 155);
        DarkOccult16.pxAlpha(im, p0, p0 + 1, 0xD0F0FF, 155);
        if (lit) {
            DarkOccult16.pxAlpha(im, p0, p1, 0x8CD8FF, 185);
            DarkOccult16.pxAlpha(im, p1, p0, 0x8CD8FF, 185);
            DarkOccult16.pxAlpha(im, p1, p1, 0x8CD8FF, 185);
        }
        return im;
    }

    static BufferedImage texPipeSnow() {
        BufferedImage im = DarkOccult16.img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = (((x / 2) + (y / 2)) & 1) == 0 ? 3 : 2;
                if ((x * 5 + y * 3) % 11 == 0) idx = 4;
                if ((x * 7 + y * 2) % 13 == 0) idx = 1;
                DarkOccult16.px(im, x, y, DarkOccult16.FROST_SNOW[idx]);
            }
        }
        // Subtle icy blue shadow along edges
        DarkOccult16.vline(im, 0, 0, 15, DarkOccult16.FROST_SNOW[0]);
        DarkOccult16.vline(im, 15, 0, 15, DarkOccult16.FROST_SNOW[0]);
        return im;
    }

    static BufferedImage texPipeCollar(int[] primary, int[] accent) {
        BufferedImage im = DarkOccult16.bevelPlate(primary, false);
        // Dark iron seam & muted rivets so collars look crisp from any UV crop
        for (int i = 0; i < 16; i++) {
            DarkOccult16.px(im, i, 7, accent[2]);
            DarkOccult16.px(im, i, 8, accent[4]);
            DarkOccult16.px(im, 7, i, accent[2]);
            DarkOccult16.px(im, 8, i, accent[4]);
        }
        DarkOccult16.rivets(im, 0, 0, 15, 15, DarkOccult16.CAST_IRON);
        return im;
    }

    static BufferedImage texPipeCapFlange() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false);
        DarkOccult16.bevelPlate(im, 2, 2, 13, 13, DarkOccult16.BRONZE, false);
        DarkOccult16.rect(im, 4, 4, 11, 11, DarkOccult16.CAST_IRON[1]);
        for (int[] b : new int[][]{{1, 1}, {14, 1}, {1, 14}, {14, 14}}) {
            DarkOccult16.px(im, b[0], b[1], DarkOccult16.CAST_IRON[1]);
        }
        return im;
    }

    static BufferedImage texPlugCopper() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false);
        DarkOccult16.frame(im, 1, 1, 14, 14, DarkOccult16.AGED_BRASS[5], DarkOccult16.BRONZE[1]);
        DarkOccult16.rivets(im, 1, 1, 14, 14, DarkOccult16.AGED_BRASS);
        return im;
    }

    static BufferedImage texDockIris() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        // Dark concentric mechanical iris shutter blades
        DarkOccult16.frame(im, 1, 1, 14, 14, DarkOccult16.BRONZE[4], DarkOccult16.BRONZE[1]);
        DarkOccult16.frame(im, 3, 3, 12, 12, DarkOccult16.CAST_IRON[4], DarkOccult16.CAST_IRON[0]);
        // Radial blade seam lines
        for (int i = 2; i <= 13; i++) {
            DarkOccult16.px(im, i, i, DarkOccult16.CAST_IRON[0]);
            DarkOccult16.px(im, i, 15 - i, DarkOccult16.CAST_IRON[0]);
            DarkOccult16.px(im, 7, i, DarkOccult16.CAST_IRON[1]);
            DarkOccult16.px(im, i, 7, DarkOccult16.CAST_IRON[1]);
        }
        // Aged-brass iris hinge pins
        for (int[] p : new int[][]{{3, 7}, {12, 7}, {7, 3}, {7, 12}}) {
            DarkOccult16.px(im, p[0], p[1], DarkOccult16.AGED_BRASS[5]);
        }
        return im;
    }

    static BufferedImage texDockCrest() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false);
        DarkOccult16.rect(im, 2, 2, 13, 13, DarkOccult16.BRONZE[1]);
        // Raised aged-brass Golem emblem relief in center
        DarkOccult16.rect(im, 4, 4, 11, 11, DarkOccult16.AGED_BRASS[4]);
        DarkOccult16.frame(im, 4, 4, 11, 11, DarkOccult16.AGED_BRASS[6], DarkOccult16.AGED_BRASS[2]);
        // Glowing cryo-cyan golem eyes in the medallion
        DarkOccult16.rect(im, 5, 7, 6, 7, DarkOccult16.CRYO_CYAN[5]);
        DarkOccult16.rect(im, 9, 7, 10, 7, DarkOccult16.CRYO_CYAN[5]);
        // Lightning-rod crest pin
        DarkOccult16.rect(im, 7, 2, 8, 4, DarkOccult16.AGED_BRASS[6]);
        return im;
    }

    static BufferedImage texTallyWalnut() {
        BufferedImage im = DarkOccult16.walnutPlanks();
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS[4], DarkOccult16.AGED_BRASS[1]);
        return im;
    }

    static BufferedImage texTallyLantern() {
        BufferedImage im = DarkOccult16.img();
        DarkOccult16.rect(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS[5]);
        DarkOccult16.rect(im, 2, 2, 13, 13, DarkOccult16.AGED_BRASS[6]);
        DarkOccult16.rect(im, 4, 4, 11, 11, DarkOccult16.CREAM_PAPER[5]);
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.BRONZE[3], DarkOccult16.BRONZE[1]);
        return im;
    }

    static BufferedImage texTallyFlag() {
        BufferedImage im = DarkOccult16.img();
        DarkOccult16.rect(im, 0, 0, 15, 15, DarkOccult16.CRIMSON_WAX[3]);
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS[5], DarkOccult16.AGED_BRASS[2]);
        DarkOccult16.rect(im, 5, 5, 10, 10, DarkOccult16.AGED_BRASS[5]);
        DarkOccult16.rect(im, 6, 6, 9, 9, DarkOccult16.CRIMSON_WAX[4]);
        return im;
    }

    static BufferedImage texCntWalnut() {
        BufferedImage im = DarkOccult16.walnutPlanks();
        for (int x = 0; x < 16; x++) {
            DarkOccult16.px(im, x, 0, DarkOccult16.DARK_WALNUT[5]);
            DarkOccult16.px(im, x, 15, DarkOccult16.DARK_WALNUT[0]);
            DarkOccult16.px(im, x, 3, DarkOccult16.AGED_BRASS[4]);
            DarkOccult16.px(im, x, 4, DarkOccult16.DARK_WALNUT[0]);
        }
        for (int y = 0; y < 16; y++) {
            DarkOccult16.px(im, 0, y, DarkOccult16.DARK_WALNUT[4]);
            DarkOccult16.px(im, 15, y, DarkOccult16.DARK_WALNUT[0]);
        }
        return im;
    }

    static BufferedImage texCntCopper() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, false);
        DarkOccult16.px(im, 3, 12, DarkOccult16.WEATHERED_COPPER[2]);
        DarkOccult16.px(im, 4, 12, DarkOccult16.WEATHERED_COPPER[1]);
        DarkOccult16.px(im, 12, 3, DarkOccult16.WEATHERED_COPPER[2]);
        return im;
    }

    static BufferedImage texCntPlaque() {
        BufferedImage im = DarkOccult16.img();
        DarkOccult16.bevelPlate(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS, false);
        DarkOccult16.rect(im, 1, 1, 14, 14, DarkOccult16.CAST_IRON[0]);
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                DarkOccult16.px(im, x, y, y < 8 ? DarkOccult16.CAST_IRON[1] : DarkOccult16.CAST_IRON[0]);
            }
        }
        for (int x = 1; x <= 14; x++) {
            DarkOccult16.px(im, x, 7, DarkOccult16.CAST_IRON[0]);
            DarkOccult16.px(im, x, 8, DarkOccult16.CAST_IRON[2]);
        }
        return im;
    }

    static BufferedImage texCntBack() {
        BufferedImage im = DarkOccult16.walnutPlanks();
        DarkOccult16.bevelPlate(im, 2, 3, 13, 12, DarkOccult16.AGED_BRASS, false);
        for (int y = 4; y <= 11; y++) {
            for (int x = 3; x <= 12; x++) {
                DarkOccult16.px(im, x, y, DarkOccult16.DARK_WALNUT[(y & 1) == 0 ? 2 : 1]);
            }
        }
        DarkOccult16.bevelPlate(im, 4, 6, 11, 10, DarkOccult16.CAST_IRON, false);
        return im;
    }

    /** Crisp bright cream-white split-flap digit card with dark-brass outer rim and subtle horizontal hinge crease. */
    static BufferedImage texCntCard() {
        BufferedImage im = DarkOccult16.img();
        // Warm bright ivory-cream paper card face
        DarkOccult16.rect(im, 0, 0, 15, 15, DarkOccult16.CREAM_PAPER[5]);
        // Subtle warm paper shading on lower half (classic split-flap lower leaf)
        DarkOccult16.rect(im, 1, 8, 14, 14, DarkOccult16.CREAM_PAPER[4]);
        // Crisp 1px aged-brass outer border frame
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS[4], DarkOccult16.AGED_BRASS[2]);
        // Crisp 1px split-flap hinge line across middle
        DarkOccult16.hline(im, 1, 14, 7, DarkOccult16.CREAM_PAPER[2]);
        // Tiny aged-brass side hinge pips
        DarkOccult16.px(im, 0, 7, DarkOccult16.AGED_BRASS[5]);
        DarkOccult16.px(im, 15, 7, DarkOccult16.AGED_BRASS[5]);
        return im;
    }

    /** Patinated verdigris-teal Victorian standing-seam roof shingles, optionally dusted with frosted snow cap. */
    static BufferedImage texVerdigrisRoof(boolean snowDusted) {
        BufferedImage im = DarkOccult16.img();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (snowDusted) {
                    // Thick crisp snow blanket over patinated verdigris eaves
                    int snowEdge = 11 + ((x * 3) % 3);
                    if (y <= snowEdge) {
                        int si = (y < 4) ? 4 : ((x + y) % 3 == 0 ? 4 : 3);
                        if (y == snowEdge) si = 1;
                        DarkOccult16.px(im, x, y, DarkOccult16.FROST_SNOW[si]);
                    } else {
                        int vi = (x % 4 == 0) ? 1 : ((y & 1) == 0 ? 3 : 4);
                        DarkOccult16.px(im, x, y, DarkOccult16.OXIDIZED_COPPER[vi]);
                    }
                } else {
                    // Patinated verdigris-teal standing-seam copper roof tiles
                    if (x % 4 == 0) {
                        DarkOccult16.px(im, x, y, DarkOccult16.OXIDIZED_COPPER[1]);
                    } else if (x % 4 == 1) {
                        DarkOccult16.px(im, x, y, DarkOccult16.OXIDIZED_COPPER[5]);
                    } else {
                        int shade = ((y / 3 + x) & 1) == 0 ? 3 : 4;
                        DarkOccult16.px(im, x, y, DarkOccult16.OXIDIZED_COPPER[shade]);
                    }
                    if (y % 4 == 3) {
                        DarkOccult16.px(im, x, y, DarkOccult16.OXIDIZED_COPPER[2]);
                    }
                }
            }
        }
        // Subtle aged-brass eave trim on bottom row
        if (!snowDusted) {
            DarkOccult16.hline(im, 0, 15, 15, DarkOccult16.AGED_BRASS[3]);
            DarkOccult16.hline(im, 0, 15, 0, DarkOccult16.WEATHERED_COPPER[5]);
        }
        return im;
    }

    // =========================================================================
    // 1. ATLAS CORE (atlas_core_16px)
    // =========================================================================

    static void generateAtlasCore() throws Exception {
        saveJson(BLOCKSTATES.resolve("atlas_core_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/atlas_core_16px\"}\n  }\n}\n");
        saveJson(BLOCK_MODELS.resolve("atlas_core_16px.json"), buildAtlasCoreModel(false));
        saveJson(BLOCK_MODELS.resolve("atlas_core_16px_item.json"), buildAtlasCoreModel(true));
        writeItemModelParent("atlas_core_16px", "atlas_core_16px_item");
        writeItemDef("atlas_core_16px");
    }

    static String buildAtlasCoreModel(boolean isItem) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_atlas_core_rune");
        m.tex("casing", "golem_logix:block/ap16_casing_side");
        m.tex("iron", "golem_logix:block/ap16_iron");
        m.tex("bronze", "golem_logix:block/ap16_bronze");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("rune", "golem_logix:block/ap16_atlas_core_rune");
        m.tex("crystal", "golem_logix:block/ap16_crystal_cyan");

        // Heavy dark-iron plinth base [0,0,0]..[16,3,16]
        m.box(0, 0, 0, 16, 3, 16, "casing", "casing", "casing", "casing", "iron", "casing");
        // Glowing dark rune core [2,3,2]..[14,11,14]
        m.boxLit(2, 3, 2, 14, 11, 14, "rune", "rune", "rune", "rune", "rune", null, 12);
        // Four dark-bronze structural corner posts [0,3,0]..[3,11,3] etc.
        int[][] corners = {{0, 0}, {13, 0}, {0, 13}, {13, 13}};
        for (int[] c : corners) {
            m.boxAll(c[0], 3, c[1], c[0] + 3, 11, c[1] + 3, "bronze");
        }
        // Aged-brass collar flange [1,11,1]..[15,13,15] (hollow ring around crystal socket)
        m.boxAll(1, 11, 1, 15, 13, 4, "brass");
        m.boxAll(1, 11, 12, 15, 13, 15, "brass");
        m.boxAll(1, 11, 4, 4, 13, 12, "brass");
        m.boxAll(12, 11, 4, 15, 13, 12, "brass");
        // Lower glowing crystal base emerging from socket [5,11,5]..[11,16,11]
        m.boxAllLit(5, 11, 5, 11, 16, 11, "crystal", 15);

        if (isItem) {
            // Static 16px openwork cage & crystal crown preview for GUI/hand
            m.displayBlock = "  \"display\": {\n"
                    + "    \"gui\": {\"rotation\": [30, 225, 0], \"translation\": [0, -1.5, 0], \"scale\": [0.54, 0.54, 0.54]},\n"
                    + "    \"ground\": {\"rotation\": [0, 0, 0], \"translation\": [0, 2, 0], \"scale\": [0.25, 0.25, 0.25]},\n"
                    + "    \"fixed\": {\"rotation\": [0, 0, 0], \"translation\": [0, -1, 0], \"scale\": [0.45, 0.45, 0.45]},\n"
                    + "    \"thirdperson_righthand\": {\"rotation\": [75, 45, 0], \"translation\": [0, 2.5, 0], \"scale\": [0.35, 0.35, 0.35]},\n"
                    + "    \"firstperson_righthand\": {\"rotation\": [0, 45, 0], \"translation\": [0, 0, 0], \"scale\": [0.38, 0.38, 0.38]}\n"
                    + "  },\n";
            // Openwork brass corner cage posts [3,13,3]..[4,22,4] etc.
            int[][] posts = {{3, 3}, {12, 3}, {3, 12}, {12, 12}};
            for (int[] p : posts) {
                m.boxAll(p[0], 13, p[1], p[0] + 1, 22, p[1] + 1, "brass");
                m.boxAll(p[0], 22, p[1], p[0] + 1, 24, p[1] + 1, "iron");
            }
            m.boxAll(3, 21, 3, 13, 22, 4, "brass");
            m.boxAll(3, 21, 12, 13, 22, 13, "brass");
            m.boxAll(3, 21, 4, 4, 22, 12, "brass");
            m.boxAll(12, 21, 4, 13, 22, 12, "brass");
            // Stepped glowing crystal spire
            m.boxAllLit(5, 16, 5, 11, 22, 11, "crystal", 15);
            m.boxAllLit(6, 22, 6, 10, 25, 10, "crystal", 15);
            m.boxAllLit(7, 25, 7, 9, 27, 9, "crystal", 15);
        }
        return m.build();
    }

    // =========================================================================
    // 2. OVERGROWN ATLAS CORE (overgrown_atlas_core_16px)
    // =========================================================================

    static void generateOvergrownAtlasCore() throws Exception {
        saveJson(BLOCKSTATES.resolve("overgrown_atlas_core_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/overgrown_atlas_core_16px\"}\n  }\n}\n");

        Model m = new Model();
        m.ambientOcclusion = false;
        m.displayBlock = "  \"display\": {\n"
                + "    \"gui\": {\"rotation\": [30, 225, 0], \"translation\": [0, -1.5, 0], \"scale\": [0.54, 0.54, 0.54]},\n"
                + "    \"ground\": {\"rotation\": [0, 0, 0], \"translation\": [0, 2, 0], \"scale\": [0.25, 0.25, 0.25]},\n"
                + "    \"fixed\": {\"rotation\": [0, 0, 0], \"translation\": [0, -1, 0], \"scale\": [0.45, 0.45, 0.45]},\n"
                + "    \"thirdperson_righthand\": {\"rotation\": [75, 45, 0], \"translation\": [0, 2.5, 0], \"scale\": [0.35, 0.35, 0.35]},\n"
                + "    \"firstperson_righthand\": {\"rotation\": [0, 45, 0], \"translation\": [0, 0, 0], \"scale\": [0.38, 0.38, 0.38]}\n"
                + "  },\n";
        m.tex("particle", "golem_logix:block/ap16_overgrown_rune");
        m.tex("casing", "golem_logix:block/ap16_overgrown_casing");
        m.tex("iron", "golem_logix:block/ap16_iron");
        m.tex("bronze", "golem_logix:block/ap16_bronze");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("rune", "golem_logix:block/ap16_overgrown_rune");
        m.tex("crystal", "golem_logix:block/ap16_overgrown_crystal");
        m.tex("vines", "golem_logix:block/ap16_overgrown_vines");

        // 1. Mossy livingrock & weathered-copper plinth [0,0,0]..[16,3,16]
        m.boxAll(0, 0, 0, 16, 3, 16, "casing");
        // 2. Glowing Botania mana-cyan rune chamber [2,3,2]..[14,10,14]
        m.boxLit(2, 3, 2, 14, 10, 14, "rune", "rune", "rune", "rune", "rune", null, 13);
        // 3. Four bronze structural corner pillars + dark-iron capitals
        for (int[] c : new int[][]{{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
            m.boxAll(c[0], 3, c[1], c[0] + 2, 10, c[1] + 2, "bronze");
            m.boxAll(c[0], 10, c[1], c[0] + 2, 12, c[1] + 2, "iron");
        }
        // 4. Aged-brass collar flange [1,10,1]..[15,12,15] + dark-iron socket pedestal [4,10,4]..[12,13,12]
        m.boxAll(3, 10, 1, 13, 12, 3, "brass");
        m.boxAll(3, 10, 13, 13, 12, 15, "brass");
        m.boxAll(1, 10, 3, 3, 12, 13, "brass");
        m.boxAll(13, 10, 3, 15, 12, 13, "brass");
        m.boxAll(4, 10, 4, 12, 13, 12, "iron");

        // 5. Full upper openwork aged-brass & dark-iron crystal cage spire (y=12..24, matching [32x32] Overgrown Core!)
        for (int[] p : new int[][]{{3, 3}, {12, 3}, {3, 12}, {12, 12}}) {
            m.boxAll(p[0], 12, p[1], p[0] + 1, 22, p[1] + 1, "brass");
            m.boxAll(p[0], 22, p[1], p[0] + 1, 24, p[1] + 1, "iron");
        }
        // Top aged-brass cage frame rails (y=21..22)
        m.boxAll(3, 21, 3, 13, 22, 4, "brass");
        m.boxAll(3, 21, 12, 13, 22, 13, "brass");
        m.boxAll(3, 21, 4, 4, 22, 12, "brass");
        m.boxAll(12, 21, 4, 13, 22, 12, "brass");

        // 6. Full 2-tier glowing Botania mana-cyan crystal spire rising through the cage (y=13..27!)
        m.boxAllLit(5, 13, 5, 11, 16, 11, "crystal", 15);
        m.boxAllLit(5, 16, 5, 11, 22, 11, "crystal", 15);
        m.boxAllLit(6, 22, 6, 10, 25, 10, "crystal", 15);
        m.boxAllLit(7, 25, 7, 9, 27, 9, "crystal", 15);

        // 7. Draped cutout living moss vine curtains on BOTH lower chamber (y=3..11) AND upper cage (y=12..22)!
        // Lower chamber vine curtains sitting 0.1px proud of [2..14] (zero z-fighting, leaving center rune bright!)
        Map<String, String> vLowN = new LinkedHashMap<>();
        vLowN.put("north", face("vines", 0, 0, 16, 10));
        m.elem(boxElemF(2, 3, 1.90, 14, 11, 1.90, null, vLowN));

        Map<String, String> vLowS = new LinkedHashMap<>();
        vLowS.put("south", face("vines", 0, 0, 16, 10));
        m.elem(boxElemF(2, 3, 14.10, 14, 11, 14.10, null, vLowS));

        Map<String, String> vLowW = new LinkedHashMap<>();
        vLowW.put("west", face("vines", 0, 0, 16, 10));
        m.elem(boxElemF(1.90, 3, 2, 1.90, 11, 14, null, vLowW));

        Map<String, String> vLowE = new LinkedHashMap<>();
        vLowE.put("east", face("vines", 0, 0, 16, 10));
        m.elem(boxElemF(14.10, 3, 2, 14.10, 11, 14, null, vLowE));

        // Upper crystal cage vine curtains sitting 0.1px proud of [3..13] (y=12..22)
        Map<String, String> vUpN = new LinkedHashMap<>();
        vUpN.put("north", face("vines", 0, 0, 16, 14));
        m.elem(boxElemF(3, 12, 2.90, 13, 22, 2.90, null, vUpN));

        Map<String, String> vUpS = new LinkedHashMap<>();
        vUpS.put("south", face("vines", 0, 0, 16, 14));
        m.elem(boxElemF(3, 12, 13.10, 13, 22, 13.10, null, vUpS));

        Map<String, String> vUpW = new LinkedHashMap<>();
        vUpW.put("west", face("vines", 0, 0, 16, 14));
        m.elem(boxElemF(2.90, 12, 3, 2.90, 22, 13, null, vUpW));

        Map<String, String> vUpE = new LinkedHashMap<>();
        vUpE.put("east", face("vines", 0, 0, 16, 14));
        m.elem(boxElemF(13.10, 12, 3, 13.10, 22, 13, null, vUpE));

        saveJson(BLOCK_MODELS.resolve("overgrown_atlas_core_16px.json"), m.build());
        writeItemModelParent("overgrown_atlas_core_16px", "overgrown_atlas_core_16px");
        writeItemDef("overgrown_atlas_core_16px");
    }

    // =========================================================================
    // 3. ATLAS CASING (atlas_casing_16px)
    // =========================================================================

    static void generateAtlasCasing() throws Exception {
        // 20 variants matching atlas_casing.json (facing x part)
        String[] parts = {"none", "column_low", "column_high", "top_edge", "top_corner"};
        String[][] facings = {{"north", ""}, {"east", ", \"y\": 90"}, {"south", ", \"y\": 180"}, {"west", ", \"y\": 270"}};
        StringBuilder bs = new StringBuilder("{\n  \"variants\": {\n");
        int total = parts.length * facings.length;
        int idx = 0;
        for (String pt : parts) {
            String modelName = pt.equals("none") ? "atlas_casing_16px" : "atlas_casing_16px_" + pt;
            for (String[] fc : facings) {
                String rot = pt.equals("none") ? "" : fc[1];
                bs.append("    \"facing=").append(fc[0]).append(",part=").append(pt)
                        .append("\": {\"model\": \"golem_logix:block/").append(modelName).append("\"").append(rot).append("}");
                if (++idx < total) bs.append(",");
                bs.append("\n");
            }
        }
        bs.append("  }\n}\n");
        saveJson(BLOCKSTATES.resolve("atlas_casing_16px.json"), bs.toString());

        // Base unformed cube
        saveJson(BLOCK_MODELS.resolve("atlas_casing_16px.json"), buildAtlasCasingBase(false));
        // Formed column_low & column_high
        saveJson(BLOCK_MODELS.resolve("atlas_casing_16px_column_low.json"), buildAtlasCasingColumn(true));
        saveJson(BLOCK_MODELS.resolve("atlas_casing_16px_column_high.json"), buildAtlasCasingColumn(false));
        // Formed top_edge & top_corner
        saveJson(BLOCK_MODELS.resolve("atlas_casing_16px_top_edge.json"), buildAtlasCasingTop(false));
        saveJson(BLOCK_MODELS.resolve("atlas_casing_16px_top_corner.json"), buildAtlasCasingTop(true));

        writeItemModelParent("atlas_casing_16px", "atlas_casing_16px");
        writeItemDef("atlas_casing_16px");
    }

    static void addCasingCube(Model m) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("north", faceCull("side", 0, 0, 16, 16, "north"));
        f.put("south", faceCull("side", 0, 0, 16, 16, "south"));
        f.put("east",  faceCull("side", 0, 0, 16, 16, "east"));
        f.put("west",  faceCull("side", 0, 0, 16, 16, "west"));
        f.put("down",  faceCull("side", 0, 0, 16, 16, "down"));
        f.put("up",    faceCull("top",  0, 0, 16, 16, "up"));
        m.elem(boxElem(0, 0, 0, 16, 16, 16, null, f));
    }

    static String buildAtlasCasingBase(boolean formed) {
        Model m = new Model();
        m.tex("particle", "golem_logix:block/ap16_casing_side");
        m.tex("side", formed ? "golem_logix:block/ap16_casing_formed" : "golem_logix:block/ap16_casing_side");
        m.tex("top", "golem_logix:block/ap16_casing_top");
        addCasingCube(m);
        return m.build();
    }

    static String buildAtlasCasingColumn(boolean low) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_casing_formed");
        m.tex("side", "golem_logix:block/ap16_casing_formed");
        m.tex("top", "golem_logix:block/ap16_casing_top");
        m.tex("ice", "golem_logix:block/ap16_frost_col");
        m.tex("brass", "golem_logix:block/ap16_brass");
        addCasingCube(m);
        if (low) {
            // Protruding aged-brass foot cap [3,0,-3]..[13,2,0]
            m.box(3, 0, -3, 13, 2, 0, "brass", null, "brass", "brass", "brass", "brass");
            // Glowing vertical cryo-frost column [5,2,-2]..[11,16,0]
            m.boxLit(5, 2, -2, 11, 16, 0, "ice", null, "ice", "ice", null, null, 15);
        } else {
            // Glowing vertical cryo-frost column [5,0,-2]..[11,14,0]
            m.boxLit(5, 0, -2, 11, 14, 0, "ice", null, "ice", "ice", null, null, 15);
            // Aged-brass crown cap [3,14,-3]..[13,16,0]
            m.box(3, 14, -3, 13, 16, 0, "brass", null, "brass", "brass", "brass", "brass");
        }
        return m.build();
    }

    static String buildAtlasCasingTop(boolean corner) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_casing_formed");
        m.tex("side", "golem_logix:block/ap16_casing_formed");
        m.tex("top", "golem_logix:block/ap16_casing_top");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("copper", "golem_logix:block/ap16_copper");
        m.tex("walnut", "golem_logix:block/ap16_walnut");
        m.tex("medallion", "golem_logix:block/ap16_casing_medallion");
        addCasingCube(m);

        // North edge top railing (y=16..22) for orbiting barrel-carrier golems
        m.box(1, 16, 0, 3, 21, 2, "brass", "brass", "brass", "brass", null, null);
        m.box(7, 16, 0, 9, 21, 2, "brass", "brass", "brass", "brass", null, null);
        m.box(13, 16, 0, 15, 21, 2, "brass", "brass", "brass", "brass", null, null);
        m.boxAll(0, 18, 1, 16, 19, 2, "brass");
        m.boxAll(0, 21, 0, 16, 22, 2, "walnut");
        // North outer frieze & clockwork medallion relief
        m.box(0, 14, -1, 16, 16, 0, "copper", null, "copper", "copper", "copper", "copper");
        m.box(0, 0, -1, 16, 2, 0, "copper", null, "copper", "copper", "copper", "copper");
        m.box(0, 2, -1, 2, 14, 0, "copper", null, "copper", "copper", null, null);
        m.box(14, 2, -1, 16, 14, 0, "copper", null, "copper", "copper", null, null);
        Map<String, String> medN = new LinkedHashMap<>();
        medN.put("north", face("medallion", 0, 0, 16, 16));
        medN.put("east",  face("brass", 0, 4, 1, 12));
        medN.put("west",  face("brass", 0, 4, 1, 12));
        medN.put("up",    face("brass", 4, 0, 12, 1));
        medN.put("down",  face("brass", 4, 0, 12, 1));
        m.elem(boxElem(4, 4, -1, 12, 12, 0, null, medN));

        if (corner) {
            // West edge top railing & outer frieze
            m.box(0, 16, 7, 2, 21, 9, "brass", "brass", "brass", "brass", null, null);
            m.box(0, 16, 13, 2, 21, 15, "brass", "brass", "brass", "brass", null, null);
            m.boxAll(1, 18, 2, 2, 19, 16, "brass");
            m.boxAll(0, 21, 2, 2, 22, 16, "walnut");
            m.box(-1, 14, 0, 0, 16, 16, "copper", "copper", null, "copper", "copper", "copper");
            m.box(-1, 0, 0, 0, 2, 16, "copper", "copper", null, "copper", "copper", "copper");
            m.box(-1, 2, 0, 0, 14, 2, "copper", "copper", null, "copper", null, null);
            m.box(-1, 2, 14, 0, 14, 16, "copper", "copper", null, "copper", null, null);
            Map<String, String> medW = new LinkedHashMap<>();
            medW.put("west",  face("medallion", 0, 0, 16, 16));
            medW.put("north", face("brass", 0, 4, 1, 12));
            medW.put("south", face("brass", 0, 4, 1, 12));
            medW.put("up",    face("brass", 0, 4, 1, 12));
            medW.put("down",  face("brass", 0, 4, 1, 12));
            m.elem(boxElem(-1, 4, 4, 0, 12, 12, null, medW));
        }
        return m.build();
    }

    // =========================================================================
    // 4. ATLAS CONDUIT (atlas_conduit_16px)
    // =========================================================================

    static void generateAtlasConduit() throws Exception {
        String bs = "{\n"
                + "  \"variants\": {\n"
                + "    \"down=false,up=false\": {\"model\": \"golem_logix:block/atlas_conduit_16px\"},\n"
                + "    \"down=false,up=true\":  {\"model\": \"golem_logix:block/atlas_conduit_16px_bottom\"},\n"
                + "    \"down=true,up=true\":   {\"model\": \"golem_logix:block/atlas_conduit_16px_mid\"},\n"
                + "    \"down=true,up=false\":  {\"model\": \"golem_logix:block/atlas_conduit_16px_top\"}\n"
                + "  }\n"
                + "}\n";
        saveJson(BLOCKSTATES.resolve("atlas_conduit_16px.json"), bs);

        saveJson(BLOCK_MODELS.resolve("atlas_conduit_16px.json"), buildAtlasConduitModel(true, true));
        saveJson(BLOCK_MODELS.resolve("atlas_conduit_16px_bottom.json"), buildAtlasConduitModel(true, false));
        saveJson(BLOCK_MODELS.resolve("atlas_conduit_16px_mid.json"), buildAtlasConduitModel(false, false));
        saveJson(BLOCK_MODELS.resolve("atlas_conduit_16px_top.json"), buildAtlasConduitModel(false, true));

        writeItemModelParent("atlas_conduit_16px", "atlas_conduit_16px");
        writeItemDef("atlas_conduit_16px");
    }

    static String buildAtlasConduitModel(boolean hasBottomCap, boolean hasTopCap) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_copper");
        m.tex("copper", "golem_logix:block/ap16_copper");
        m.tex("bronze", "golem_logix:block/ap16_bronze");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("ice", "golem_logix:block/ap16_conduit_ice");

        // Uninterrupted seamless vertical glowing energy column [4,0,4]..[12,16,12] with exact 1:1 UV [4,0,12,16]
        Map<String, String> beamF = new LinkedHashMap<>();
        beamF.put("north", faceLit("ice", 4, 0, 12, 16, 14));
        beamF.put("south", faceLit("ice", 4, 0, 12, 16, 14));
        beamF.put("east",  faceLit("ice", 4, 0, 12, 16, 14));
        beamF.put("west",  faceLit("ice", 4, 0, 12, 16, 14));
        if (hasTopCap) beamF.put("up", faceLit("ice", 4, 4, 12, 12, 14));
        if (hasBottomCap) beamF.put("down", faceLit("ice", 4, 4, 12, 12, 14));
        m.elem(boxElem(4, 0, 4, 12, 16, 12, null, beamF));

        // 4 slender vertical dark-copper corner rails [1,0,1]..[3,16,3] etc. (y=0..16 continuous)
        int railY0 = hasBottomCap ? 2 : 0;
        int railY1 = hasTopCap ? 14 : 16;
        for (int[] c : new int[][]{{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
            m.box(c[0], railY0, c[1], c[0] + 2, railY1, c[1] + 2, "copper", "copper", "copper", "copper", null, null);
        }
        if (hasBottomCap) {
            addConduitCollar(m, 0, 2);
        }
        if (hasTopCap) {
            addConduitCollar(m, 14, 16);
        }
        return m.build();
    }

    static void addConduitCollar(Model m, int y0, int y1) {
        for (int[] c : new int[][]{{0, 0}, {13, 0}, {0, 13}, {13, 13}}) {
            m.boxAll(c[0], y0, c[1], c[0] + 3, y1, c[1] + 3, "bronze");
        }
        m.box(3, y0, 1, 13, y1, 3, "brass", "brass", null, null, "brass", "brass");
        m.box(3, y0, 13, 13, y1, 15, "brass", "brass", null, null, "brass", "brass");
        m.box(1, y0, 3, 3, y1, 13, null, null, "brass", "brass", "brass", "brass");
        m.box(13, y0, 3, 15, y1, 13, null, null, "brass", "brass", "brass", "brass");
    }

    // =========================================================================
    // 5. ATLAS ATLANT (atlas_atlant_16px)
    // =========================================================================

    static void generateAtlasAtlant() throws Exception {
        String[][] facings = {{"north", ""}, {"east", ", \"y\": 90"}, {"south", ", \"y\": 180"}, {"west", ", \"y\": 270"}};
        StringBuilder bs = new StringBuilder("{\n  \"variants\": {\n");
        int idx = 0;
        for (boolean formed : new boolean[]{false, true}) {
            for (String half : new String[]{"lower", "upper"}) {
                String suffix = formed ? "_formed" : "";
                String model = "atlas_atlant_16px_" + half + suffix;
                for (String[] fc : facings) {
                    bs.append("    \"facing=").append(fc[0]).append(",formed=").append(formed)
                            .append(",half=").append(half).append("\": {\"model\": \"golem_logix:block/")
                            .append(model).append("\"").append(fc[1]).append("}");
                    if (++idx < 16) bs.append(",");
                    bs.append("\n");
                }
            }
        }
        bs.append("  }\n}\n");
        saveJson(BLOCKSTATES.resolve("atlas_atlant_16px.json"), bs.toString());

        saveJson(BLOCK_MODELS.resolve("atlas_atlant_16px_lower.json"), buildAtlantLower(false));
        saveJson(BLOCK_MODELS.resolve("atlas_atlant_16px_lower_formed.json"), buildAtlantLower(true));
        saveJson(BLOCK_MODELS.resolve("atlas_atlant_16px_upper.json"), buildAtlantUpper(false));
        saveJson(BLOCK_MODELS.resolve("atlas_atlant_16px_upper_formed.json"), buildAtlantUpper(true));
        saveJson(BLOCK_MODELS.resolve("atlas_atlant_16px_item.json"), buildAtlantItem());

        writeItemModelParent("atlas_atlant_16px", "atlas_atlant_16px_item");
        writeItemDef("atlas_atlant_16px");
    }

    static String buildAtlantLower(boolean formed) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_atlant_body");
        m.tex("body", formed ? "golem_logix:block/ap16_atlant_body_formed" : "golem_logix:block/ap16_atlant_body");
        m.tex("limb", "golem_logix:block/ap16_atlant_limb");
        m.tex("belt", "golem_logix:block/ap16_atlant_belt");
        // Boots
        m.boxAll(2, 0, 5, 7, 2, 11, "belt");
        m.boxAll(9, 0, 5, 14, 2, 11, "belt");
        // Legs
        m.boxAll(3, 2, 6, 7, 10, 10, "limb");
        m.boxAll(9, 2, 6, 13, 10, 10, "limb");
        // Waist/belt
        m.boxAll(4, 10, 6, 12, 13, 10, "belt");
        // Lower armored torso
        if (formed) {
            m.boxAllLit(2, 13, 4, 14, 16, 12, "body", 10);
        } else {
            m.boxAll(2, 13, 4, 14, 16, 12, "body");
        }
        return m.build();
    }

    static String buildAtlantUpper(boolean formed) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_atlant_body");
        m.tex("body", formed ? "golem_logix:block/ap16_atlant_body_formed" : "golem_logix:block/ap16_atlant_body");
        m.tex("limb", "golem_logix:block/ap16_atlant_limb");
        m.tex("belt", "golem_logix:block/ap16_atlant_belt");
        // Broad chest/shoulders
        if (formed) {
            m.boxAllLit(2, 0, 4, 14, 6, 12, "body", 11);
        } else {
            m.boxAll(2, 0, 4, 14, 6, 12, "body");
        }
        // Raised supporting arms
        m.boxAll(0, 2, 6, 3, 14, 10, "limb");
        m.boxAll(13, 2, 6, 16, 14, 10, "limb");
        // Capital palm pads bracing the Array above
        m.boxAll(0, 14, 5, 4, 16, 11, "belt");
        m.boxAll(12, 14, 5, 16, 16, 11, "belt");
        return m.build();
    }

    static String buildAtlantItem() {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.displayBlock = "  \"display\": {\n"
                + "    \"gui\": {\"rotation\": [25, 220, 0], \"translation\": [0, -1, 0], \"scale\": [0.64, 0.64, 0.64]},\n"
                + "    \"ground\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 0], \"scale\": [0.35, 0.35, 0.35]},\n"
                + "    \"fixed\": {\"rotation\": [0, 180, 0], \"translation\": [0, -1, 0], \"scale\": [0.6, 0.6, 0.6]},\n"
                + "    \"thirdperson_righthand\": {\"rotation\": [75, 45, 0], \"translation\": [0, 2.5, 0], \"scale\": [0.375, 0.375, 0.375]},\n"
                + "    \"firstperson_righthand\": {\"rotation\": [0, 135, 0], \"translation\": [0, 0, 0], \"scale\": [0.4, 0.4, 0.4]}\n"
                + "  },\n";
        m.tex("particle", "golem_logix:block/ap16_atlant_stone");
        m.tex("stone", "golem_logix:block/ap16_atlant_stone");
        m.tex("body", "golem_logix:block/ap16_atlant_body_formed");
        m.tex("limb", "golem_logix:block/ap16_atlant_limb");
        m.tex("belt", "golem_logix:block/ap16_atlant_belt");
        m.tex("head", "golem_logix:block/ap16_atlant_head");
        // Compact full mossy stone statue silhouette in 0..16 height
        m.boxAll(4, 0, 6, 7, 5, 10, "limb");
        m.boxAll(9, 0, 6, 12, 5, 10, "limb");
        m.boxAll(5, 5, 6, 11, 7, 10, "belt");
        m.boxAll(3, 7, 5, 13, 12, 11, "body");
        m.boxAll(1, 8, 6, 3, 15, 10, "limb");
        m.boxAll(13, 8, 6, 15, 15, 10, "limb");
        m.boxAll(1, 15, 5, 4, 16, 11, "belt");
        m.boxAll(12, 15, 5, 15, 16, 11, "belt");
        // Mossy stone head with full face UV on north
        Map<String, String> hf = new LinkedHashMap<>();
        hf.put("north", face("head", 0, 0, 16, 16));
        hf.put("south", face("stone", 5, 0, 11, 5));
        hf.put("east",  face("stone", 5, 0, 11, 5));
        hf.put("west",  face("stone", 5, 0, 11, 5));
        hf.put("up",    face("belt", 5, 5, 11, 11));
        hf.put("down",  face("stone", 5, 5, 11, 11));
        m.elem(boxElem(5, 12, 5, 11, 17, 11, null, hf));
        m.boxAll(7, 12, 4, 9, 14, 5, "stone");
        return m.build();
    }

    // =========================================================================
    // 6. CHANNEL EXPANDER & QUANTUM CHANNEL EXPANDER
    // =========================================================================

    static void generateChannelExpanders() throws Exception {
        // Shared 16px pillar pipe socket
        Model sock = new Model();
        sock.ambientOcclusion = false;
        sock.tex("particle", "golem_logix:block/ap16_iron");
        sock.tex("iron", "golem_logix:block/ap16_iron");
        sock.tex("brass", "golem_logix:block/ap16_brass");
        sock.box(3, 3, 1, 13, 13, 4, null, null, "iron", "iron", "iron", "iron");
        sock.boxAll(2, 2, 0, 14, 14, 1, "brass");
        saveJson(BLOCK_MODELS.resolve("atlas_pillar_socket_16px.json"), sock.build());

        generateExpanderVariant("channel_expander_16px", false);
        generateExpanderVariant("quantum_channel_expander_16px", true);
    }

    static void generateExpanderVariant(String id, boolean quantum) throws Exception {
        String bs = "{\n"
                + "  \"multipart\": [\n"
                + "    {\"when\": {\"formed\": \"false\"}, \"apply\": {\"model\": \"golem_logix:block/" + id + "\"}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"down\": \"false\", \"up\": \"false\"}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_pillar_single\"}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"down\": \"false\", \"up\": \"true\"},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_pillar_bottom\"}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"down\": \"true\", \"up\": \"true\"},   \"apply\": {\"model\": \"golem_logix:block/" + id + "_pillar_mid\"}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"down\": \"true\", \"up\": \"false\"},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_pillar_top\"}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"pipe\": \"true\", \"facing\": \"north\"}, \"apply\": {\"model\": \"golem_logix:block/atlas_pillar_socket_16px\"}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"pipe\": \"true\", \"facing\": \"east\"},  \"apply\": {\"model\": \"golem_logix:block/atlas_pillar_socket_16px\", \"y\": 90}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"pipe\": \"true\", \"facing\": \"south\"}, \"apply\": {\"model\": \"golem_logix:block/atlas_pillar_socket_16px\", \"y\": 180}},\n"
                + "    {\"when\": {\"formed\": \"true\", \"pipe\": \"true\", \"facing\": \"west\"},  \"apply\": {\"model\": \"golem_logix:block/atlas_pillar_socket_16px\", \"y\": 270}}\n"
                + "  ]\n"
                + "}\n";
        saveJson(BLOCKSTATES.resolve(id + ".json"), bs);

        saveJson(BLOCK_MODELS.resolve(id + ".json"), buildExpanderCube(quantum));
        saveJson(BLOCK_MODELS.resolve(id + "_pillar_single.json"), buildExpanderPillar(quantum, true, true));
        saveJson(BLOCK_MODELS.resolve(id + "_pillar_bottom.json"), buildExpanderPillar(quantum, true, false));
        saveJson(BLOCK_MODELS.resolve(id + "_pillar_mid.json"), buildExpanderPillar(quantum, false, false));
        saveJson(BLOCK_MODELS.resolve(id + "_pillar_top.json"), buildExpanderPillar(quantum, false, true));

        writeItemModelParent(id, id);
        writeItemDef(id);
    }

    static String buildExpanderCube(boolean quantum) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", quantum ? "golem_logix:block/ap16_exp_quantum" : "golem_logix:block/ap16_exp_cyan");
        // Warm dark weathered copper / bronze outer frame so expanders integrate seamlessly with atlas_casing_16px!
        m.tex("frame", "golem_logix:block/ap16_copper");
        m.tex("trim", quantum ? "golem_logix:block/ap16_bronze" : "golem_logix:block/ap16_brass");
        m.tex("core", quantum ? "golem_logix:block/ap16_exp_quantum" : "golem_logix:block/ap16_exp_cyan");
        m.tex("top", quantum ? "golem_logix:block/ap16_exp_top_quantum" : "golem_logix:block/ap16_exp_top_cyan");
        if (quantum) {
            m.tex("prism", "golem_logix:block/ap16_exp_prism");
        }

        // Glowing recessed core [2,2,2]..[14,14,14]
        Map<String, String> coreF = new LinkedHashMap<>();
        int glow = quantum ? 14 : 13;
        coreF.put("north", faceLit("core", 0, 0, 16, 16, glow));
        coreF.put("south", faceLit("core", 0, 0, 16, 16, glow));
        coreF.put("east",  faceLit("core", 0, 0, 16, 16, glow));
        coreF.put("west",  faceLit("core", 0, 0, 16, 16, glow));
        m.elem(boxElem(2, 2, 2, 14, 14, 14, null, coreF));

        // Top & bottom dark weathered-copper end caps
        m.box(0, 0, 0, 16, 2, 16, "frame", "frame", "frame", "frame", "top", "top");
        m.box(0, 14, 0, 16, 16, 16, "frame", "frame", "frame", "frame", "top", "top");
        // 4 dark weathered-copper corner structural posts
        for (int[] c : new int[][]{{0, 0}, {14, 0}, {0, 14}, {14, 14}}) {
            m.boxAll(c[0], 2, c[1], c[0] + 2, 14, c[1] + 2, "frame");
        }
        // Horizontal aged-brass/bronze trim ribs mid-height (y=7..9)
        m.boxAll(1, 7, 1, 15, 9, 2, "trim");
        m.boxAll(1, 7, 14, 15, 9, 15, "trim");
        m.boxAll(1, 7, 2, 2, 9, 14, "trim");
        m.boxAll(14, 7, 2, 15, 9, 14, "trim");

        if (quantum) {
            // Glowing violet corner crystal prisms tucked into corners
            for (int[] c : new int[][]{{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
                m.boxAllLit(c[0], 3, c[1], c[0] + 2, 6, c[1] + 2, "prism", 15);
                m.boxAllLit(c[0], 10, c[1], c[0] + 2, 13, c[1] + 2, "prism", 15);
            }
        }
        return m.build();
    }

    static String buildExpanderPillar(boolean quantum, boolean bottomCap, boolean topCap) {
        Model m = new Model();
        m.ambientOcclusion = false;
        String beamTex = quantum ? "golem_logix:block/ap16_pillar_beam_quantum" : "golem_logix:block/ap16_pillar_beam_cyan";
        m.tex("particle", beamTex);
        m.tex("copper", "golem_logix:block/ap16_copper");
        m.tex("bronze", "golem_logix:block/ap16_bronze");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("beam", beamTex);

        // Seamless, uninterrupted vertical glowing energy stream [4,0,4]..[12,16,12] with exact 1:1 UV [4,0,12,16]
        Map<String, String> beamF = new LinkedHashMap<>();
        beamF.put("north", faceLit("beam", 4, 0, 12, 16, 14));
        beamF.put("south", faceLit("beam", 4, 0, 12, 16, 14));
        beamF.put("east",  faceLit("beam", 4, 0, 12, 16, 14));
        beamF.put("west",  faceLit("beam", 4, 0, 12, 16, 14));
        if (topCap) beamF.put("up", faceLit("beam", 4, 4, 12, 12, 14));
        if (bottomCap) beamF.put("down", faceLit("beam", 4, 4, 12, 12, 14));
        m.elem(boxElem(4, 0, 4, 12, 16, 12, null, beamF));

        // 4 slender vertical dark weathered-copper corner rails [1,y0,1]..[3,y1,3] etc. (matching [32x32] formed pillar!)
        int railY0 = bottomCap ? 2 : 0;
        int railY1 = topCap ? 14 : 16;
        for (int[] c : new int[][]{{1, 1}, {13, 1}, {1, 13}, {13, 13}}) {
            m.box(c[0], railY0, c[1], c[0] + 2, railY1, c[1] + 2, "copper", "copper", "copper", "copper", null, null);
        }
        if (bottomCap) {
            addConduitCollar(m, 0, 2);
        }
        if (topCap) {
            addConduitCollar(m, 14, 16);
        }
        return m.build();
    }

    // =========================================================================
    // 7. CABLE BUSHING (cable_bushing_16px)
    // =========================================================================

    static void generateCableBushing() throws Exception {
        saveJson(BLOCKSTATES.resolve("cable_bushing_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"golem_logix:block/cable_bushing_16px\"}\n  }\n}\n");

        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/ap16_bushing_face");
        m.tex("face", "golem_logix:block/ap16_bushing_face");
        m.tex("iron", "golem_logix:block/ap16_iron");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("cyan", "golem_logix:block/ap16_crystal_cyan");

        // Core pass-through plinth [1,1,1]..[15,15,15]
        m.boxAll(1, 1, 1, 15, 15, 15, "face");
        // 8 dark cast-iron corner armor blocks (3x3x3 at each corner)
        for (int x : new int[]{0, 13}) {
            for (int y : new int[]{0, 13}) {
                for (int z : new int[]{0, 13}) {
                    m.boxAll(x, y, z, x + 3, y + 3, z + 3, "iron");
                }
            }
        }
        // 6 hollow aged-brass pass-through bezels + central 2x2 glowing cyan sockets (zero z-fighting)
        // North & South
        for (int z0 : new int[]{0, 15}) {
            m.boxAll(5, 9, z0, 11, 11, z0 + 1, "brass");
            m.boxAll(5, 5, z0, 11, 7, z0 + 1, "brass");
            m.boxAll(5, 7, z0, 7, 9, z0 + 1, "brass");
            m.boxAll(9, 7, z0, 11, 9, z0 + 1, "brass");
            m.boxAllLit(7, 7, z0, 9, 9, z0 + 1, "cyan", 14);
        }
        // West & East
        for (int x0 : new int[]{0, 15}) {
            m.boxAll(x0, 9, 5, x0 + 1, 11, 11, "brass");
            m.boxAll(x0, 5, 5, x0 + 1, 7, 11, "brass");
            m.boxAll(x0, 7, 5, x0 + 1, 9, 7, "brass");
            m.boxAll(x0, 7, 9, x0 + 1, 9, 11, "brass");
            m.boxAllLit(x0, 7, 7, x0 + 1, 9, 9, "cyan", 14);
        }
        // Down & Up
        for (int y0 : new int[]{0, 15}) {
            m.boxAll(5, y0, 9, 11, y0 + 1, 11, "brass");
            m.boxAll(5, y0, 5, 11, y0 + 1, 7, "brass");
            m.boxAll(5, y0, 7, 7, y0 + 1, 9, "brass");
            m.boxAll(9, y0, 7, 11, y0 + 1, 9, "brass");
            m.boxAllLit(7, y0, 7, 9, y0 + 1, 9, "cyan", 14);
        }

        saveJson(BLOCK_MODELS.resolve("cable_bushing_16px.json"), m.build());
        writeItemModelParent("cable_bushing_16px", "cable_bushing_16px");
        writeItemDef("cable_bushing_16px");
    }

    // =========================================================================
    // 8. TRANSPARENT LIVING PIPES (basic_snow_pipe_16px & dense_frost_pipe_16px)
    // =========================================================================

    static void generateLivingPipes() throws Exception {
        // Basic: 4..12 (8x8 glass tube), Dense: 2..14 (12x12 glass tube)
        generatePipeVariant("basic_snow_pipe_16px", 4, 12, false);
        generatePipeVariant("dense_frost_pipe_16px", 2, 14, true);
    }

    static void generatePipeVariant(String id, int lo, int hi, boolean dense) throws Exception {
        String glassPrefix = dense ? "ap16_glass_dense" : "ap16_glass_basic";

        // 1) Translucent glass tube models (straight, arm, end) - unlit & lit
        saveJson(BLOCK_MODELS.resolve(id + "_straight.json"), buildPipeStraightGlass(lo, hi, glassPrefix, false));
        saveJson(BLOCK_MODELS.resolve(id + "_straight_lit.json"), buildPipeStraightGlass(lo, hi, glassPrefix, true));
        saveJson(BLOCK_MODELS.resolve(id + "_arm.json"), buildPipeArmGlass(lo, hi, glassPrefix, false));
        saveJson(BLOCK_MODELS.resolve(id + "_arm_lit.json"), buildPipeArmGlass(lo, hi, glassPrefix, true));
        saveJson(BLOCK_MODELS.resolve(id + "_end.json"), buildPipeEndGlass(lo, hi, glassPrefix, false));
        saveJson(BLOCK_MODELS.resolve(id + "_end_lit.json"), buildPipeEndGlass(lo, hi, glassPrefix, true));

        // 2) Opaque cutout metal collars, openwork junction hub, snow floor, device flange cap, and dense reducer
        saveJson(BLOCK_MODELS.resolve(id + "_collar.json"), buildPipeCollarRing(lo, hi, dense));
        saveJson(BLOCK_MODELS.resolve(id + "_snow.json"), buildPipeSnowFloor(lo, hi));
        saveJson(BLOCK_MODELS.resolve(id + "_hub.json"), buildPipeOpenHub(lo, hi, dense));
        saveJson(BLOCK_MODELS.resolve(id + "_cap.json"), buildPipeFlangeCap(lo, hi));
        if (dense) {
            saveJson(BLOCK_MODELS.resolve(id + "_reducer.json"), buildDenseReducer());
        }

        // 3) Inventory item model (transparent frosted glass tube + dark copper/brass collar rings)
        saveJson(BLOCK_MODELS.resolve(id + "_item.json"), buildPipeItemModel(lo, hi, glassPrefix, dense));
        writeItemModelParent(id, id + "_item");
        writeItemDef(id);

        // 4) Full multipart blockstate matching SnowPipeBlock predicates
        String notStraight = "{\"AND\": ["
                + "{\"OR\": [{\"north\": \"none\"}, {\"south\": \"none\"}, {\"east\": \"pipe|device|reducer\"}, {\"west\": \"pipe|device|reducer\"}, {\"up\": \"pipe|device|reducer\"}, {\"down\": \"pipe|device|reducer\"}]},"
                + "{\"OR\": [{\"east\": \"none\"}, {\"west\": \"none\"}, {\"north\": \"pipe|device|reducer\"}, {\"south\": \"pipe|device|reducer\"}, {\"up\": \"pipe|device|reducer\"}, {\"down\": \"pipe|device|reducer\"}]},"
                + "{\"OR\": [{\"up\": \"none\"}, {\"down\": \"none\"}, {\"north\": \"pipe|device|reducer\"}, {\"south\": \"pipe|device|reducer\"}, {\"east\": \"pipe|device|reducer\"}, {\"west\": \"pipe|device|reducer\"}]}"
                + "]}";
        String straightZ = "{\"AND\": [{\"north\": \"pipe|device|reducer\"}, {\"south\": \"pipe|device|reducer\"}, {\"east\": \"none\"}, {\"west\": \"none\"}, {\"up\": \"none\"}, {\"down\": \"none\"}]}";
        String straightX = "{\"AND\": [{\"east\": \"pipe|device|reducer\"}, {\"west\": \"pipe|device|reducer\"}, {\"north\": \"none\"}, {\"south\": \"none\"}, {\"up\": \"none\"}, {\"down\": \"none\"}]}";
        String straightY = "{\"AND\": [{\"up\": \"pipe|device|reducer\"}, {\"down\": \"pipe|device|reducer\"}, {\"north\": \"none\"}, {\"south\": \"none\"}, {\"east\": \"none\"}, {\"west\": \"none\"}]}";

        List<String> parts = new ArrayList<>();
        // Straight glass tubes + opaque collar rings + snow floor (on horizontal Z/X runs)
        parts.add("    {\"when\": {\"AND\": [" + straightZ + ", {\"active\": \"false\"}]}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_straight\"}}");
        parts.add("    {\"when\": {\"AND\": [" + straightZ + ", {\"active\": \"true\"}]},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_straight_lit\"}}");
        parts.add("    {\"when\": " + straightZ + ", \"apply\": {\"model\": \"golem_logix:block/" + id + "_collar\"}}");
        parts.add("    {\"when\": " + straightZ + ", \"apply\": {\"model\": \"golem_logix:block/" + id + "_snow\"}}");

        parts.add("    {\"when\": {\"AND\": [" + straightX + ", {\"active\": \"false\"}]}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_straight\", \"y\": 90}}");
        parts.add("    {\"when\": {\"AND\": [" + straightX + ", {\"active\": \"true\"}]},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_straight_lit\", \"y\": 90}}");
        parts.add("    {\"when\": " + straightX + ", \"apply\": {\"model\": \"golem_logix:block/" + id + "_collar\", \"y\": 90}}");
        parts.add("    {\"when\": " + straightX + ", \"apply\": {\"model\": \"golem_logix:block/" + id + "_snow\", \"y\": 90}}");

        parts.add("    {\"when\": {\"AND\": [" + straightY + ", {\"active\": \"false\"}]}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_straight\", \"x\": 90}}");
        parts.add("    {\"when\": {\"AND\": [" + straightY + ", {\"active\": \"true\"}]},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_straight_lit\", \"x\": 90}}");
        parts.add("    {\"when\": " + straightY + ", \"apply\": {\"model\": \"golem_logix:block/" + id + "_collar\", \"x\": 90}}");

        // Openwork hub cage when not straight
        parts.add("    {\"when\": " + notStraight + ", \"apply\": {\"model\": \"golem_logix:block/" + id + "_hub\"}}");

        // 6 directions: arm glass, closed end glass pane, device flange cap, dense reducer
        String[][] dirs = {
                {"north", ""},
                {"east",  ", \"y\": 90"},
                {"south", ", \"y\": 180"},
                {"west",  ", \"y\": 270"},
                {"up",    ", \"x\": 270"},
                {"down",  ", \"x\": 90"}
        };
        for (String[] d : dirs) {
            String dir = d[0];
            String rot = d[1];
            parts.add("    {\"when\": {\"AND\": [{\"" + dir + "\": \"pipe|device|reducer\"}, " + notStraight + ", {\"active\": \"false\"}]}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_arm\"" + rot + "}}");
            parts.add("    {\"when\": {\"AND\": [{\"" + dir + "\": \"pipe|device|reducer\"}, " + notStraight + ", {\"active\": \"true\"}]},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_arm_lit\"" + rot + "}}");
            parts.add("    {\"when\": {\"AND\": [{\"" + dir + "\": \"none\"}, " + notStraight + ", {\"active\": \"false\"}]}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_end\"" + rot + "}}");
            parts.add("    {\"when\": {\"AND\": [{\"" + dir + "\": \"none\"}, " + notStraight + ", {\"active\": \"true\"}]},  \"apply\": {\"model\": \"golem_logix:block/" + id + "_end_lit\"" + rot + "}}");
            parts.add("    {\"when\": {\"" + dir + "\": \"device\"}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_cap\"" + rot + "}}");
            if (dense) {
                parts.add("    {\"when\": {\"" + dir + "\": \"reducer\"}, \"apply\": {\"model\": \"golem_logix:block/" + id + "_reducer\"" + rot + "}}");
            }
        }

        StringBuilder bs = new StringBuilder("{\n  \"multipart\": [\n");
        for (int i = 0; i < parts.size(); i++) {
            bs.append(parts.get(i));
            if (i + 1 < parts.size()) bs.append(",");
            bs.append("\n");
        }
        bs.append("  ]\n}\n");
        saveJson(BLOCKSTATES.resolve(id + ".json"), bs.toString());
    }

    static String buildPipeStraightGlass(int lo, int hi, String glassPrefix, boolean lit) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:translucent";
        String gh = "golem_logix:block/" + glassPrefix + "_h" + (lit ? "_lit" : "");
        String gv = "golem_logix:block/" + glassPrefix + "_v" + (lit ? "_lit" : "");
        m.tex("particle", gh);
        m.tex("gh", gh);
        m.tex("gv", gv);
        int light = lit ? 10 : 0;

        Map<String, String> f = new LinkedHashMap<>();
        f.put("east", faceLit("gh", 0, lo, 16, hi, light));
        f.put("west", faceLit("gh", 0, lo, 16, hi, light));
        f.put("up",   faceLit("gv", lo, 0, hi, 16, light));
        f.put("down", faceLit("gv", lo, 0, hi, 16, light));
        m.elem(boxElem(lo, lo, 0, hi, hi, 16, null, f));
        return m.build();
    }

    static String buildPipeArmGlass(int lo, int hi, String glassPrefix, boolean lit) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:translucent";
        String gh = "golem_logix:block/" + glassPrefix + "_h" + (lit ? "_lit" : "");
        String gv = "golem_logix:block/" + glassPrefix + "_v" + (lit ? "_lit" : "");
        m.tex("particle", gh);
        m.tex("gh", gh);
        m.tex("gv", gv);
        int light = lit ? 10 : 0;

        // Arm connects outer edge z=0 to hub wall z=lo
        Map<String, String> f = new LinkedHashMap<>();
        f.put("east", faceLit("gh", 0, lo, lo, hi, light));
        f.put("west", faceLit("gh", 0, lo, lo, hi, light));
        f.put("up",   faceLit("gv", lo, 0, hi, lo, light));
        f.put("down", faceLit("gv", lo, 0, hi, lo, light));
        m.elem(boxElem(lo, lo, 0, hi, hi, lo, null, f));
        return m.build();
    }

    static String buildPipeEndGlass(int lo, int hi, String glassPrefix, boolean lit) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:translucent";
        String ge = "golem_logix:block/" + glassPrefix + "_end" + (lit ? "_lit" : "");
        m.tex("particle", ge);
        m.tex("end", ge);
        int light = lit ? 10 : 0;

        // Single outward frosted window pane inside the openwork hub frame (lo+1..hi-1 at z=lo)
        Map<String, String> f = new LinkedHashMap<>();
        f.put("north", faceLit("end", lo + 1, lo + 1, hi - 1, hi - 1, light));
        m.elem(boxElem(lo + 1, lo + 1, lo, hi - 1, hi - 1, lo + 1, null, f));
        return m.build();
    }

    static String buildPipeCollarRing(int lo, int hi, boolean dense) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:cutout";
        m.tex("particle", "golem_logix:block/pipe16_ring");
        m.tex("ring", "golem_logix:block/pipe16_ring");
        // Sleek flush dark-bronze/aged-brass collar hugging [lo..hi] cleanly (0.45px proud, NO bottom rib or top nub!)
        double oLo = lo - 0.45;
        double oHi = hi + 0.45;
        m.boxAllF(oLo, hi, 7.0, oHi, oHi, 9.0, "ring");
        m.boxAllF(oLo, oLo, 7.0, oHi, lo, 9.0, "ring");
        m.boxAllF(oLo, lo, 7.0, lo, hi, 9.0, "ring");
        m.boxAllF(hi, lo, 7.0, oHi, hi, 9.0, "ring");
        return m.build();
    }

    static String buildPipeSnowFloor(int lo, int hi) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:cutout";
        m.tex("particle", "golem_logix:block/ap16_pipe_snow");
        m.tex("snow", "golem_logix:block/ap16_pipe_snow");
        // Crisp 1px snow track sitting cleanly inside the lower glass wall so couriers walk on snow
        m.box(lo + 1, lo, 0, hi - 1, lo + 1, 16, null, null, "snow", "snow", "snow", null);
        return m.build();
    }

    /** Openwork 12-edge dark-copper/bronze cage + 8 aged-brass corner brackets around [lo..hi]. */
    static String buildPipeOpenHub(int lo, int hi, boolean dense) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:cutout";
        m.tex("particle", "golem_logix:block/pipe16_hub");
        m.tex("rail", "golem_logix:block/pipe16_hub");
        m.tex("corner", "golem_logix:block/ap16_brass");

        // 8 1x1x1 aged-brass corners at the 8 vertices of [lo..hi]
        for (int x : new int[]{lo, hi - 1}) {
            for (int y : new int[]{lo, hi - 1}) {
                for (int z : new int[]{lo, hi - 1}) {
                    m.boxAll(x, y, z, x + 1, y + 1, z + 1, "corner");
                }
            }
        }
        // 12 1x1 dark-copper frame bars spanning between corners (leaving lo+1..hi-1 completely open!)
        int inLo = lo + 1, inHi = hi - 1;
        // 4 X-axis bars
        for (int y : new int[]{lo, hi - 1}) {
            for (int z : new int[]{lo, hi - 1}) {
                m.boxAll(inLo, y, z, inHi, y + 1, z + 1, "rail");
            }
        }
        // 4 Y-axis bars
        for (int x : new int[]{lo, hi - 1}) {
            for (int z : new int[]{lo, hi - 1}) {
                m.boxAll(x, inLo, z, x + 1, inHi, z + 1, "rail");
            }
        }
        // 4 Z-axis bars
        for (int x : new int[]{lo, hi - 1}) {
            for (int y : new int[]{lo, hi - 1}) {
                m.boxAll(x, y, inLo, x + 1, y + 1, inHi, "rail");
            }
        }
        return m.build();
    }

    /** Hollow 4-bar aged-brass/dark-bronze flush flange collar framing [lo..hi] at z=0..1.6 when linking to a device. */
    static String buildPipeFlangeCap(int lo, int hi) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:cutout";
        m.tex("particle", "golem_logix:block/pipe16_cap");
        m.tex("cap", "golem_logix:block/pipe16_cap");
        double oLo = Math.max(0.0, lo - 0.55);
        double oHi = Math.min(16.0, hi + 0.55);
        m.boxAllF(oLo, hi, 0.0, oHi, oHi, 1.6, "cap");
        m.boxAllF(oLo, oLo, 0.0, oHi, lo, 1.6, "cap");
        m.boxAllF(oLo, lo, 0.0, lo, hi, 1.6, "cap");
        m.boxAllF(hi, lo, 0.0, oHi, hi, 1.6, "cap");
        return m.build();
    }

    /** Hollow aged-brass adapter washer stepping dense (2..14) down to basic (4..12) at z=0..2. */
    static String buildDenseReducer() {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:cutout";
        m.tex("particle", "golem_logix:block/ap16_brass");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.boxAll(2, 12, 0, 14, 14, 2, "brass");
        m.boxAll(2, 2, 0, 14, 4, 2, "brass");
        m.boxAll(2, 4, 0, 4, 12, 2, "brass");
        m.boxAll(12, 4, 0, 14, 12, 2, "brass");
        return m.build();
    }

    static String buildPipeItemModel(int lo, int hi, String glassPrefix, boolean dense) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:translucent";
        m.displayBlock = "  \"display\": {\n"
                + "    \"gui\": {\"rotation\": [30, 135, 0], \"translation\": [0, 0, 0], \"scale\": [0.68, 0.68, 0.68]},\n"
                + "    \"ground\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 0], \"scale\": [0.45, 0.45, 0.45]},\n"
                + "    \"fixed\": {\"rotation\": [0, 180, 0], \"translation\": [0, 0, 0], \"scale\": [0.72, 0.72, 0.72]},\n"
                + "    \"thirdperson_righthand\": {\"rotation\": [75, 45, 0], \"translation\": [0, 2.5, 0], \"scale\": [0.375, 0.375, 0.375]},\n"
                + "    \"firstperson_righthand\": {\"rotation\": [0, 45, 0], \"translation\": [0, 0, 0], \"scale\": [0.4, 0.4, 0.4]},\n"
                + "    \"firstperson_lefthand\": {\"rotation\": [0, 225, 0], \"translation\": [0, 0, 0], \"scale\": [0.4, 0.4, 0.4]}\n"
                + "  },\n";
        m.tex("particle", "golem_logix:block/" + glassPrefix + "_h_lit");
        m.tex("gh", "golem_logix:block/" + glassPrefix + "_h_lit");
        m.tex("gv", "golem_logix:block/" + glassPrefix + "_v_lit");
        m.tex("ring", "golem_logix:block/pipe16_ring");
        m.tex("cap", "golem_logix:block/pipe16_cap");
        m.tex("snow", "golem_logix:block/ap16_pipe_snow");

        // Transparent frosted glass conduit [lo,lo,1]..[hi,hi,15]
        Map<String, String> f = new LinkedHashMap<>();
        f.put("east", face("gh", 1, lo, 15, hi));
        f.put("west", face("gh", 1, lo, 15, hi));
        f.put("up",   face("gv", lo, 1, hi, 15));
        f.put("down", face("gv", lo, 1, hi, 15));
        m.elem(boxElem(lo, lo, 1, hi, hi, 15, null, f));

        // Snow strip inside
        m.box(lo + 1, lo, 2, hi - 1, lo + 1, 14, null, null, "snow", "snow", "snow", null);

        // Central sleek flush collar ring & two end flanges (hollow)
        double oLo = Math.max(0.0, lo - 0.50), oHi = Math.min(16.0, hi + 0.50);
        for (int z0 : new int[]{0, 7, 14}) {
            String t = (z0 == 7) ? "ring" : "cap";
            m.boxAllF(oLo, hi, z0, oHi, oHi, z0 + 2, t);
            m.boxAllF(oLo, oLo, z0, oHi, lo, z0 + 2, t);
            m.boxAllF(oLo, lo, z0, lo, hi, z0 + 2, t);
            m.boxAllF(hi, lo, z0, oHi, hi, z0 + 2, t);
        }
        return m.build();
    }

    // =========================================================================
    // 9. CRYO-DIODE (cryo_diode_16px)
    // =========================================================================

    static void generateCryoDiode() throws Exception {
        String bs = "{\n"
                + "  \"variants\": {\n"
                + "    \"facing=north\": {\"model\": \"golem_logix:block/cryo_diode_16px\"},\n"
                + "    \"facing=east\":  {\"model\": \"golem_logix:block/cryo_diode_16px\", \"y\": 90},\n"
                + "    \"facing=south\": {\"model\": \"golem_logix:block/cryo_diode_16px\", \"y\": 180},\n"
                + "    \"facing=west\":  {\"model\": \"golem_logix:block/cryo_diode_16px\", \"y\": 270},\n"
                + "    \"facing=up\":    {\"model\": \"golem_logix:block/cryo_diode_16px\", \"x\": 270},\n"
                + "    \"facing=down\":  {\"model\": \"golem_logix:block/cryo_diode_16px\", \"x\": 90}\n"
                + "  }\n"
                + "}\n";
        saveJson(BLOCKSTATES.resolve("cryo_diode_16px.json"), bs);

        saveJson(BLOCK_MODELS.resolve("cryo_diode_16px.json"), buildCryoDiodeModel(false));
        saveJson(BLOCK_MODELS.resolve("cryo_diode_16px_item.json"), buildCryoDiodeModel(true));
        writeItemModelParent("cryo_diode_16px", "cryo_diode_16px_item");
        writeItemDef("cryo_diode_16px");
    }

    static String buildCryoDiodeModel(boolean isItem) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.renderType = "minecraft:translucent";
        m.tex("particle", "golem_logix:block/ap16_diode_body");
        m.tex("body", "golem_logix:block/ap16_diode_body");
        m.tex("arrow_side", "golem_logix:block/ap16_diode_arrow_side");
        m.tex("arrow_top", "golem_logix:block/ap16_diode_arrow_top");
        m.tex("brass", "golem_logix:block/ap16_brass");
        m.tex("iron", "golem_logix:block/ap16_iron");
        m.tex("gh", "golem_logix:block/ap16_glass_basic_h_lit");
        m.tex("gv", "golem_logix:block/ap16_glass_basic_v_lit");
        if (isItem) {
            m.tex("wheel", "golem_logix:block/ap16_crimson_iron");
        }

        // Frosted-quartz glass inlet & outlet stubs [4,4,0]..[12,12,3] and [4,4,13]..[12,12,16]
        for (int[] zr : new int[][]{{0, 3}, {13, 16}}) {
            Map<String, String> gf = new LinkedHashMap<>();
            gf.put("east", faceLit("gh", zr[0], 4, zr[1], 12, 8));
            gf.put("west", faceLit("gh", zr[0], 4, zr[1], 12, 8));
            gf.put("up",   faceLit("gv", 4, zr[0], 12, zr[1], 8));
            gf.put("down", faceLit("gv", 4, zr[0], 12, zr[1], 8));
            m.elem(boxElem(4, 4, zr[0], 12, 12, zr[1], null, gf));
        }

        // Aged-brass inlet & outlet collar flanges at z=2..4 and z=12..14
        m.boxAll(2, 2, 2, 14, 14, 4, "brass");
        m.boxAll(2, 2, 12, 14, 14, 14, "brass");

        // Central dark-bronze directional valve chamber [3,3,4]..[13,13,12] with glowing flow chevron pointing -Z
        Map<String, String> bf = new LinkedHashMap<>();
        bf.put("north", face("body", 3, 3, 13, 13));
        bf.put("south", face("body", 3, 3, 13, 13));
        // On WEST face, u=0..16 runs north(-Z)->south(+Z), so arrow pointing LEFT (-u) points NORTH (-Z)!
        bf.put("west",  faceLit("arrow_side", 3, 3, 13, 13, 13));
        // On EAST face, u=0..16 runs south(+Z)->north(-Z), so flip u=[13..3] so arrow points NORTH (-Z)!
        bf.put("east",  faceLit("arrow_side", 13, 3, 3, 13, 13));
        bf.put("up",    faceLit("arrow_top", 3, 3, 13, 13, 13));
        bf.put("down",  faceLit("arrow_top", 3, 13, 13, 3, 13));
        m.elem(boxElem(3, 3, 4, 13, 13, 12, null, bf));

        // Top cast-iron bonnet & valve stem [6,13,6]..[10,14,10] + [7,14,7]..[9,15,9]
        m.boxAll(6, 13, 6, 10, 14, 10, "iron");
        m.boxAll(7, 14, 7, 9, 15, 9, "brass");

        if (isItem) {
            // Static 16px crimson-iron & aged-brass handwheel on top for inventory preview (non-overlapping spokes)
            m.boxAll(4, 15, 4, 12, 16, 5, "wheel");
            m.boxAll(4, 15, 11, 12, 16, 12, "wheel");
            m.boxAll(4, 15, 5, 5, 16, 11, "wheel");
            m.boxAll(11, 15, 5, 12, 16, 11, "wheel");
            m.boxAll(5, 15, 7, 7, 16, 9, "wheel");
            m.boxAll(9, 15, 7, 11, 16, 9, "wheel");
            m.boxAll(7, 15, 5, 9, 16, 7, "wheel");
            m.boxAll(7, 15, 9, 9, 16, 11, "wheel");
            m.boxAll(7, 15, 7, 9, 16, 9, "brass");
        }
        return m.build();
    }

    // =========================================================================
    // 10. CHANNEL COUNTER (channel_counter_16px) - Darkened & Original Golem
    // =========================================================================

    static void generateChannelCounter() throws Exception {
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_floor.json"), buildCounterModel(0, 0, false, false));
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_pipe_basic.json"), buildCounterModel(0, 4, false, false));
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_pipe_dense.json"), buildCounterModel(0, 2, false, false));
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_hub_dense.json"), buildCounterModel(-2, 0, false, false));
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_hub_basic.json"), buildCounterModel(-4, 0, false, false));
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_side.json"), buildCounterModel(0, 0, true, false));
        saveJson(BLOCK_MODELS.resolve("channel_counter_16px_item.json"), buildCounterModel(0, 0, false, true));

        String itemModel = "{\n"
                + "  \"parent\": \"golem_logix:block/channel_counter_16px_item\",\n"
                + "  \"display\": {\n"
                + "    \"gui\": {\n"
                + "      \"rotation\": [28, 215, 0],\n"
                + "      \"translation\": [0, -0.5, 0],\n"
                + "      \"scale\": [0.72, 0.72, 0.72]\n"
                + "    },\n"
                + "    \"fixed\": {\n"
                + "      \"rotation\": [0, 180, 0],\n"
                + "      \"translation\": [0, 0, 0],\n"
                + "      \"scale\": [0.75, 0.75, 0.75]\n"
                + "    }\n"
                + "  }\n"
                + "}\n";
        saveJson(ITEM_MODELS.resolve("channel_counter_16px.json"), itemModel);
        writeItemDef("channel_counter_16px");

        String[][] mounts = {
                {"floor",      "channel_counter_16px_floor"},
                {"pipe_basic", "channel_counter_16px_pipe_basic"},
                {"pipe_dense", "channel_counter_16px_pipe_dense"},
                {"side_block", "channel_counter_16px_side"},
                {"side_basic", "channel_counter_16px_side"},
                {"side_dense", "channel_counter_16px_side"},
                {"hub_basic",  "channel_counter_16px_hub_basic"},
                {"hub_dense",  "channel_counter_16px_hub_dense"}
        };
        String[][] facings = {{"north", ""}, {"east", ", \"y\": 90"}, {"south", ", \"y\": 180"}, {"west", ", \"y\": 270"}};

        StringBuilder bs = new StringBuilder("{\n  \"variants\": {\n");
        int total = mounts.length * facings.length;
        int idx = 0;
        for (String[] mt : mounts) {
            for (String[] fc : facings) {
                bs.append("    \"facing=").append(fc[0]).append(",mount=").append(mt[0])
                        .append("\": {\"model\": \"golem_logix:block/").append(mt[1]).append("\"").append(fc[1]).append("}");
                if (++idx < total) bs.append(",");
                bs.append("\n");
            }
        }
        bs.append("  }\n}\n");
        saveJson(BLOCKSTATES.resolve("channel_counter_16px.json"), bs.toString());
    }

    static String buildCounterModel(int dy, int saddleDrop, boolean wallBracket, boolean isItem) {
        Model m = new Model();
        m.ambientOcclusion = false;
        m.tex("particle", "golem_logix:block/cnt16_walnut");
        m.tex("walnut", "golem_logix:block/cnt16_walnut");
        m.tex("brass", "golem_logix:block/cnt16_brass");
        m.tex("copper", "golem_logix:block/cnt16_copper");
        m.tex("back", "golem_logix:block/cnt16_back");
        m.tex("iron", "golem_logix:block/ap16_iron");
        m.tex("roof", "golem_logix:block/cnt16_roof");
        m.tex("roof_snow", "golem_logix:block/cnt16_roof_snow");
        m.tex("lantern", "golem_logix:block/cnt16_lantern");
        if (isItem) {
            m.tex("card", "golem_logix:block/cnt16_card");
        }

        // 1. Aged-brass & dark-walnut station kiosk plinth [1, dy, 4]..[15, 3+dy, 12]
        m.boxAll(1, dy, 4, 3, 2 + dy, 12, "brass");
        m.boxAll(13, dy, 4, 15, 2 + dy, 12, "brass");
        m.box(3, dy, 4, 13, 2 + dy, 12, "walnut", "walnut", "walnut", "walnut", "walnut", "iron");
        // Counter desk sill [1, 2+dy, 3]..[15, 3+dy, 12]
        m.box(1, 2 + dy, 3, 15, 3 + dy, 12, "brass", "walnut", "brass", "brass", "walnut", "brass");

        // Pipe saddle clamps gripping the 8x8 basic (-4..0) or 12x12 dense (-2..0) pipe below
        if (saddleDrop > 0) {
            m.boxAll(3, -saddleDrop, 6, 5, 0, 10, "brass");
            m.boxAll(11, -saddleDrop, 6, 13, 0, 10, "brass");
            m.boxAll(5, -Math.max(1, saddleDrop - 1), 7, 11, 0, 9, "iron");
        }

        // 2. Open Victorian booth window [1, 3+dy, 4]..[15, 12+dy, 12] - CLEAR front view of CopperGolemPuppet!
        // Interior step-stool for the CopperGolemPuppet clerk [6, 3+dy, 7]..[10, 4+dy, 10]
        m.boxAll(6, 3 + dy, 7, 10, 4 + dy, 10, "iron");
        // Left & right dark walnut & aged-brass booth corner posts (open window x=3..13 unobstructed!)
        m.box(1, 3 + dy, 4, 3, 12 + dy, 12, "brass", "walnut", "walnut", "walnut", "walnut", "walnut");
        m.box(13, 3 + dy, 4, 15, 12 + dy, 12, "brass", "walnut", "walnut", "walnut", "walnut", "walnut");
        // Rear walnut cabinet wall
        m.box(3, 3 + dy, 11, 13, 12 + dy, 12, "walnut", "back", "walnut", "walnut", "walnut", "walnut");

        // 3. Upper fascia cornice & brass hanging rod for the 4 cream-white split-flap cards
        m.box(1, 12 + dy, 3, 15, 13 + dy, 12, "brass", "walnut", "brass", "brass", "roof", "walnut");
        m.boxAllF(3.0, 11.45 + dy, 4.15, 13.0, 12.0 + dy, 4.80, "brass");

        // Twin glowing warm Victorian station lanterns on upper left & right eaves
        m.boxAllF(0.2, 11.6 + dy, 4.2, 1.0, 12.2 + dy, 5.8, "iron");
        m.boxLitF(0.25, 10.1 + dy, 4.35, 0.95, 11.6 + dy, 5.65, "lantern", "lantern", "lantern", "lantern", "lantern", "lantern", 15);
        m.boxAllF(0.2, 9.7 + dy, 4.2, 1.0, 10.1 + dy, 5.8, "brass");

        m.boxAllF(15.0, 11.6 + dy, 4.2, 15.8, 12.2 + dy, 5.8, "iron");
        m.boxLitF(15.05, 10.1 + dy, 4.35, 15.75, 11.6 + dy, 5.65, "lantern", "lantern", "lantern", "lantern", "lantern", "lantern", 15);
        m.boxAllF(15.0, 9.7 + dy, 4.2, 15.8, 10.1 + dy, 5.8, "brass");

        // 4. Iconic snow-dusted patinated verdigris-teal pitched mansard roof cap (y=13..17+dy)
        // Flared verdigris eave cornice with snow dusting on top edge
        m.box(1, 13 + dy, 3, 15, 14 + dy, 13, "roof", "roof", "roof", "roof", "roof_snow", "brass");
        // Lower pitched verdigris mansard tier
        m.box(2, 14 + dy, 4, 14, 15 + dy, 12, "roof", "roof", "roof", "roof", "roof_snow", null);
        // Upper snow-dusted verdigris mansard tier
        m.box(3, 15 + dy, 5, 13, 16 + dy, 11, "roof_snow", "roof_snow", "roof_snow", "roof_snow", "roof_snow", null);
        // Snow-capped roof ridge + twin aged-brass corner finials
        m.box(4, 16 + dy, 6, 12, 17 + dy, 10, "roof_snow", "roof_snow", "roof_snow", "roof_snow", "roof_snow", null);
        m.boxAllF(3.1, 16.0 + dy, 7.4, 4.0, 17.4 + dy, 8.6, "brass");
        m.boxAllF(12.0, 16.0 + dy, 7.4, 12.9, 17.4 + dy, 8.6, "brass");

        // 5. Rear aged-brass wall bracket for side mounts
        if (wallBracket) {
            m.boxAll(4, 3 + dy, 12, 12, 11 + dy, 16, "brass");
        }

        // 6. Item preview: 4 crisp cream-white split-flap cards hanging in the upper fascia header (NO chest block!)
        if (isItem) {
            for (double cx : new double[]{4.55, 6.85, 9.15, 11.45}) {
                m.boxLitF(cx - 0.90, 9.0, 4.2, cx + 0.90, 11.5, 4.6, "card", "card", "brass", "brass", "brass", "brass", 15);
            }
        }

        return m.build();
    }
}
