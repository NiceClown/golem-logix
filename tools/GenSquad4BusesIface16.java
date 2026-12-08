import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Squad 4 (p16-buses-iface) Unified Dark Occult-Victorian 16x16 asset generator for 7 blocks:
 * <ol>
 *   <li>{@code stock_requester_16px} (Copper Order Ledger - enclosed canopy booth + drawers + open ledger)</li>
 *   <li>{@code formation_bus_16px} (Directional 6-facing Mason's gantry with enclosed upper hood)</li>
 *   <li>{@code annihilation_bus_16px} (Directional 6-facing Hewer's armored hood + cyan-violet plasma coils)</li>
 *   <li>{@code vacuum_import_bus_16px} (Multipart 6-facing + pipe arms/stubs, cast-iron & cyan intake funnel)</li>
 *   <li>{@code injector_export_bus_16px} (Multipart 6-facing + pipe arms/stubs, bronze/copper injector nozzle)</li>
 *   <li>{@code periscope_storage_bus_16px} (Multipart 6-facing + pipe arms/stubs, aged-brass cyan-lens monocle)</li>
 *   <li>{@code golem_interface_16px} (Full-cube cast-iron, dark copper & aged-brass interface with cyan ports)</li>
 * </ol>
 * All textures are strictly 16x16 pixels prefixed {@code bi16_}, using {@link DarkOccult16} ramps exclusively.
 * All geometry uses strict integer 0..16 cuboids with 1:1 UVs and zero coplanar overlaps.
 */
public final class GenSquad4BusesIface16 {
    static final Path ASSETS = Path.of("src/main/resources/assets/golem_logix");
    static final Path TEX_DIR = ASSETS.resolve("textures/block");
    static final Path BS_DIR = ASSETS.resolve("blockstates");
    static final Path BLOCK_MODEL_DIR = ASSETS.resolve("models/block");
    static final Path ITEM_MODEL_DIR = ASSETS.resolve("models/item");
    static final Path ITEMS_DIR = ASSETS.resolve("items");
    static final String NS = "golem_logix:block/";

    static final List<String> GENERATED_PNGS = new ArrayList<>();
    static final List<Path> GENERATED_JSONS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Files.createDirectories(TEX_DIR);
        Files.createDirectories(BS_DIR);
        Files.createDirectories(BLOCK_MODEL_DIR);
        Files.createDirectories(ITEM_MODEL_DIR);
        Files.createDirectories(ITEMS_DIR);

        boolean texturesOnly = args.length > 0 && args[0].equals("--textures-only");
        boolean periscopeOnly = args.length > 0 && args[0].equals("--periscope-only");
        boolean formAnnihOnly = args.length > 0 && args[0].equals("--form-annih-only");
        if (texturesOnly) {
            generateTextures();
        } else if (periscopeOnly) {
            save("bi16_periscope_lens", texPeriscopeLens(false, false));
            save("bi16_periscope_lens_glow", texPeriscopeLens(true, false));
            save("bi16_periscope_lens_item", texPeriscopeLens(false, true));
            generatePeriscopeBus();
        } else if (formAnnihOnly) {
            save("bi16_form_stone", texFormStone());
            save("bi16_form_copper", texFormCopper());
            save("bi16_form_brass", texFormBrass());
            save("bi16_form_wood", texFormWood());
            save("bi16_form_arch", texFormArch(false));
            save("bi16_form_arch_glow", texFormArch(true));
            save("bi16_anni_iron", texAnniIron());
            save("bi16_anni_bronze", texAnniBronze());
            save("bi16_anni_brass", texAnniBrass());
            save("bi16_anni_coil", texAnniCoil(false));
            save("bi16_anni_coil_glow", texAnniCoil(true));
            generateFormationBus();
            generateAnnihilationBus();
        } else {
            generateTextures();
            generateStockRequester();
            generateFormationBus();
            generateAnnihilationBus();
            generateMultipartBuses();
            generateGolemInterface();
        }

        verifyAll();
        String mode = periscopeOnly ? " (periscope-only)" : (formAnnihOnly ? " (form-annih-only)" : "");
        System.out.println("Squad 4 complete" + mode
                + ": generated & verified " + GENERATED_PNGS.size()
                + " 16x16 bi16_*.png sprites and " + GENERATED_JSONS.size() + " JSON files.");
    }

    // =========================================================================
    // 1. DARK OCCULT-VICTORIAN 16x16 TEXTURES (all prefixed bi16_)
    // =========================================================================

    static void save(String name, BufferedImage im) throws IOException {
        if (im.getWidth() != 16 || im.getHeight() != 16) {
            throw new IllegalStateException("Non-16x16 texture: " + name + " (" + im.getWidth() + "x" + im.getHeight() + ")");
        }
        DarkOccult16.saveBlock(name, im);
        GENERATED_PNGS.add(name);
    }

    static void generateTextures() throws IOException {
        // Shared occult-victorian architectural materials
        save("bi16_cast_iron", texCastIron());
        save("bi16_bronze", texBronze());
        save("bi16_aged_brass", texAgedBrass());
        save("bi16_dark_copper", texDarkCopper());
        save("bi16_walnut", DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT));
        save("bi16_pipe_socket", texPipeSocket());
        save("bi16_pipe_glass", texPipeGlass(false));
        save("bi16_pipe_glass_glow", texPipeGlass(true));

        // 1. Stock Requester (Copper Order Ledger)
        save("bi16_ledger_drawers", texLedgerDrawers(false));
        save("bi16_ledger_drawers_glow", texLedgerDrawers(true));
        save("bi16_ledger_book", texLedgerBook());
        save("bi16_ledger_pages", texLedgerPages());
        save("bi16_ledger_back", texLedgerBack(false));
        save("bi16_ledger_back_glow", texLedgerBack(true));
        save("bi16_ledger_roof", texLedgerRoof());

        // 2. Formation Bus (vanilla smooth-stone / stonecutter gray + warm cut-copper + warm brass + timber)
        save("bi16_form_stone", texFormStone());
        save("bi16_form_copper", texFormCopper());
        save("bi16_form_brass", texFormBrass());
        save("bi16_form_wood", texFormWood());
        save("bi16_form_arch", texFormArch(false));
        save("bi16_form_arch_glow", texFormArch(true));

        // 3. Annihilation Bus (vanilla stone/andesite quarry-gray + warm oxidized copper + brass + plasma coils)
        save("bi16_anni_iron", texAnniIron());
        save("bi16_anni_bronze", texAnniBronze());
        save("bi16_anni_brass", texAnniBrass());
        save("bi16_anni_coil", texAnniCoil(false));
        save("bi16_anni_coil_glow", texAnniCoil(true));

        // 4, 5, 6. Multipart World/Inventory Buses
        save("bi16_bus_side_import", texBusSide(0, false));
        save("bi16_bus_side_import_glow", texBusSide(0, true));
        save("bi16_bus_side_export", texBusSide(1, false));
        save("bi16_bus_side_export_glow", texBusSide(1, true));
        save("bi16_bus_side_periscope", texBusSide(2, false));
        save("bi16_bus_side_periscope_glow", texBusSide(2, true));

        save("bi16_bus_top_import", texBusTop(0, false));
        save("bi16_bus_top_import_glow", texBusTop(0, true));
        save("bi16_bus_top_export", texBusTop(1, false));
        save("bi16_bus_top_export_glow", texBusTop(1, true));
        save("bi16_bus_top_periscope", texBusTop(2, false));
        save("bi16_bus_top_periscope_glow", texBusTop(2, true));

        save("bi16_vacuum_funnel", texVacuumFunnel(false));
        save("bi16_vacuum_funnel_glow", texVacuumFunnel(true));
        save("bi16_injector_nozzle", texInjectorNozzle(false));
        save("bi16_injector_nozzle_glow", texInjectorNozzle(true));
        save("bi16_periscope_lens", texPeriscopeLens(false, false));
        save("bi16_periscope_lens_glow", texPeriscopeLens(true, false));
        save("bi16_periscope_lens_item", texPeriscopeLens(false, true));

        // 7. Golem Interface
        save("bi16_interface_side", texInterfaceSide(false, false));
        save("bi16_interface_side_glow", texInterfaceSide(true, false));
        save("bi16_interface_side_item", texInterfaceSide(false, true));
        save("bi16_interface_top", texInterfaceTop(false, false));
        save("bi16_interface_top_glow", texInterfaceTop(true, false));
        save("bi16_interface_top_item", texInterfaceTop(false, true));
    }

    static BufferedImage texCastIron() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false);
        int[] r = DarkOccult16.CAST_IRON;
        DarkOccult16.hline(im, 1, 14, 7, r[0]);
        DarkOccult16.hline(im, 1, 14, 8, r[4]);
        DarkOccult16.rivets(im, 1, 1, 14, 14, r);
        return im;
    }

    static BufferedImage texBronze() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.BRONZE, false);
        int[] b = DarkOccult16.BRONZE;
        int[] ab = DarkOccult16.AGED_BRASS;
        // Subtle horizontal brushed sheen
        for (int y = 2; y <= 13; y += 3) {
            DarkOccult16.hline(im, 2, 13, y, b[3]);
        }
        DarkOccult16.rivets(im, 1, 1, 14, 14, ab);
        return im;
    }

    static BufferedImage texAgedBrass() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false);
        int[] b = DarkOccult16.BRONZE;
        // Deep bronze outer chamfer to avoid loud yellow edges
        DarkOccult16.frame(im, 0, 0, 15, 15, DarkOccult16.AGED_BRASS[4], b[1]);
        DarkOccult16.px(im, 0, 0, DarkOccult16.AGED_BRASS[6]);
        DarkOccult16.px(im, 15, 15, b[0]);
        return im;
    }

    static BufferedImage texDarkCopper() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, true);
        // Subtle weathered verdigris patina flecks only at two seam corners
        DarkOccult16.px(im, 2, 8, DarkOccult16.WEATHERED_COPPER[2]);
        DarkOccult16.px(im, 13, 6, DarkOccult16.WEATHERED_COPPER[1]);
        DarkOccult16.px(im, 8, 13, DarkOccult16.WEATHERED_COPPER[2]);
        return im;
    }

    static BufferedImage texPipeSocket() {
        BufferedImage im = DarkOccult16.img();
        int[] ir = DarkOccult16.CAST_IRON;
        int[] br = DarkOccult16.AGED_BRASS;
        DarkOccult16.bevelPlate(im, 0, 0, 15, 15, ir, false);
        // Centered 6x6 socket zone at 5..10 (also looks great at 4..11 or full 0..15)
        DarkOccult16.frame(im, 4, 4, 11, 11, br[4], br[1]);
        DarkOccult16.rect(im, 5, 5, 10, 10, ir[1]);
        DarkOccult16.frame(im, 5, 5, 10, 10, br[5], br[2]);
        DarkOccult16.rect(im, 6, 6, 9, 9, ir[0]);
        DarkOccult16.px(im, 7, 7, 0x05070A);
        DarkOccult16.px(im, 8, 7, 0x05070A);
        DarkOccult16.px(im, 7, 8, 0x05070A);
        DarkOccult16.px(im, 8, 8, 0x05070A);
        // Corner bolts around socket collar
        DarkOccult16.px(im, 3, 3, br[5]);
        DarkOccult16.px(im, 12, 3, br[4]);
        DarkOccult16.px(im, 3, 12, br[4]);
        DarkOccult16.px(im, 12, 12, br[2]);
        return im;
    }

    static BufferedImage texPipeGlass(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] cy = DarkOccult16.CRYO_CYAN;
        // Pipe arm faces sample arbitrary 4x3 / 4x5 integer spans across 0..15 -> tile frosted cryo-crystal cleanly!
        if (!glowOnly) {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int cluster = ((x / 2) + (y / 2)) % 3;
                    int idx = 2 + cluster;
                    if (((x + y) & 3) == 0) idx = Math.min(5, idx + 1);
                    DarkOccult16.px(im, x, y, cy[idx]);
                }
            }
            // Crisp specular frost facets spaced across the tile
            for (int y = 1; y < 16; y += 4) {
                for (int x = 2; x < 16; x += 4) {
                    DarkOccult16.px(im, x, y, cy[6]);
                    DarkOccult16.px(im, (x + 1) & 15, (y + 1) & 15, cy[5]);
                }
            }
        } else {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (((x + y) % 4) == 0) {
                        DarkOccult16.px(im, x, y, cy[5]);
                    } else if ((x % 4 == 2) && (y % 4 == 1)) {
                        DarkOccult16.px(im, x, y, cy[6]);
                    }
                }
            }
        }
        return im;
    }

    // ---- Stock Requester (Copper Order Ledger) textures ----

    static BufferedImage texLedgerDrawers(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] w = DarkOccult16.DARK_WALNUT;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cy = DarkOccult16.CRYO_CYAN;
        if (!glowOnly) {
            im = DarkOccult16.walnutPlanks(w);
            // Active cabinet north face covers x=1..14, y=10..14 (world y=1..6, height 5px)
            DarkOccult16.frame(im, 1, 10, 14, 14, ab[4], w[0]);
            // Left clerk drawer (x=2..5, y=11..13)
            DarkOccult16.rect(im, 2, 11, 5, 13, w[2]);
            DarkOccult16.frame(im, 2, 11, 5, 13, w[4], w[0]);
            DarkOccult16.hline(im, 3, 4, 12, ab[5]); // brass pull
            // Right clerk drawer (x=10..13, y=11..13)
            DarkOccult16.rect(im, 10, 11, 13, 13, w[2]);
            DarkOccult16.frame(im, 10, 11, 13, 13, w[4], w[0]);
            DarkOccult16.hline(im, 11, 12, 12, ab[5]); // brass pull
            // Center punch-card slot bezel (x=6..9, y=10..14)
            DarkOccult16.rect(im, 6, 10, 9, 14, ir[2]);
            DarkOccult16.frame(im, 6, 10, 9, 14, ab[4], ir[0]);
            DarkOccult16.vline(im, 7, 11, 13, cy[4]);
            DarkOccult16.vline(im, 8, 11, 13, cy[2]);
            DarkOccult16.px(im, 7, 12, cy[6]);
        } else {
            DarkOccult16.vline(im, 7, 11, 13, cy[5]);
            DarkOccult16.px(im, 7, 12, cy[6]);
            DarkOccult16.px(im, 8, 12, cy[4]);
        }
        return im;
    }

    static BufferedImage texLedgerBook() {
        BufferedImage im = DarkOccult16.img();
        int[] w = DarkOccult16.DARK_WALNUT;
        int[] cp = DarkOccult16.CREAM_PAPER;
        int[] wax = DarkOccult16.CRIMSON_WAX;
        int[] ab = DarkOccult16.AGED_BRASS;
        // Fill full canvas with walnut/leather cover, then paint open ledger across x=3..12, y=3..8
        DarkOccult16.rect(im, 0, 0, 15, 15, w[1]);
        DarkOccult16.frame(im, 3, 3, 12, 8, ab[4], w[0]);
        // Left & right open cream parchment pages
        DarkOccult16.rect(im, 4, 4, 7, 7, cp[4]);
        DarkOccult16.rect(im, 8, 4, 11, 7, cp[5]);
        // Center spine shadow
        DarkOccult16.vline(im, 7, 4, 7, cp[1]);
        DarkOccult16.vline(im, 8, 4, 7, cp[2]);
        // Ink ledger lines on left & right pages
        DarkOccult16.hline(im, 5, 6, 5, cp[0]);
        DarkOccult16.hline(im, 5, 6, 6, cp[1]);
        DarkOccult16.hline(im, 9, 10, 5, cp[0]);
        DarkOccult16.hline(im, 9, 10, 6, cp[1]);
        // Crimson wax ribbon bookmark peeking at spine bottom
        DarkOccult16.px(im, 8, 7, wax[4]);
        DarkOccult16.px(im, 8, 8, wax[5]);
        return im;
    }

    static BufferedImage texLedgerPages() {
        BufferedImage im = DarkOccult16.img();
        int[] cp = DarkOccult16.CREAM_PAPER;
        int[] w = DarkOccult16.DARK_WALNUT;
        for (int y = 0; y < 16; y++) {
            int c = (y % 4 == 0) ? w[1] : ((y & 1) == 0 ? cp[4] : cp[2]);
            DarkOccult16.hline(im, 0, 15, y, c);
        }
        return im;
    }

    static BufferedImage texLedgerBack(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] w = DarkOccult16.DARK_WALNUT;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        if (!glowOnly) {
            im = DarkOccult16.walnutPlanks(w);
            // Booth interior back panel spans x=2..13, y=2..13 (world y=2..14)
            DarkOccult16.frame(im, 2, 2, 13, 13, ab[4], w[0]);
            DarkOccult16.frame(im, 4, 3, 11, 10, DarkOccult16.BRONZE[4], w[0]);
            DarkOccult16.rect(im, 5, 4, 10, 9, DarkOccult16.CAST_IRON[1]);
            DarkOccult16.runeGlyph(im, 5, 4, 0, cy);
        } else {
            DarkOccult16.runeGlyph(im, 5, 4, 0, cy);
        }
        return im;
    }

    static BufferedImage texLedgerRoof() {
        BufferedImage im = DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, false);
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] ab = DarkOccult16.AGED_BRASS;
        // Victorian stepped roof ribbing
        for (int x = 3; x <= 12; x += 3) {
            DarkOccult16.vline(im, x, 1, 14, cu[1]);
            DarkOccult16.vline(im, x + 1, 1, 14, cu[5]);
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, ab[5], cu[0]);
        DarkOccult16.frame(im, 1, 1, 14, 14, ab[3], DarkOccult16.BRONZE[1]);
        return im;
    }

    // ---- Vanilla-Palette Ramps for Formation Bus & Annihilation Bus ----
    static final int[] FORM_STONE  = {0x44474C, 0x5A5D62, 0x6C7076, 0x7C8086, 0x8D9197, 0x9A9EA4, 0xB2B6BC};
    static final int[] ANNI_STONE  = {0x404348, 0x585B60, 0x696D73, 0x797D83, 0x898D93, 0x969A9F, 0xAEB2B8};
    static final int[] VAN_COPPER  = {0x663420, 0x8C4B32, 0xA0573A, 0xB46545, 0xC87350, 0xD88765, 0xE8A284};
    static final int[] VAN_PATINA  = {0x2B574B, 0x3A7464, 0x4E9481, 0x64B09C};
    static final int[] VAN_BRASS   = {0x5A4212, 0x7A5A1A, 0x947022, 0xB0862B, 0xC89C38, 0xDCB44E, 0xF0CE70};
    static final int[] VAN_WOOD    = {0x3E2412, 0x54321A, 0x6B4123, 0x80502D, 0x94613A, 0xA8744B};

    // ---- Formation Bus textures (Vanilla Smooth-Stone / Cut-Copper / Warm Brass / Timber) ----

    static BufferedImage texFormStone() {
        BufferedImage im = DarkOccult16.img();
        int[] st = FORM_STONE;
        // Vanilla smooth-stone / stonecutter light-medium stone gray with subtle masonry grain & framed bolts
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int hash = ((x * 13 + y * 29) ^ (x * 7)) & 7;
                int idx = (hash == 0) ? 2 : (hash <= 3 ? 3 : (hash <= 6 ? 4 : 5));
                DarkOccult16.px(im, x, y, st[idx]);
            }
        }
        // Crisp recessed bevel border + inner stonecutter molding line
        DarkOccult16.frame(im, 0, 0, 15, 15, st[5], st[1]);
        DarkOccult16.frame(im, 1, 1, 14, 14, st[6], st[2]);
        // 4 crisp recessed stone/iron corner bolts matching form_iron.png
        for (int[] b : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            DarkOccult16.px(im, b[0], b[1], st[0]);
            DarkOccult16.px(im, b[0] - 1, b[1] - 1, st[6]);
        }
        return im;
    }

    static BufferedImage texFormCopper() {
        BufferedImage im = DarkOccult16.img();
        int[] cu = VAN_COPPER;
        int[] pat = VAN_PATINA;
        // Warm vanilla cut-copper orange-terracotta with horizontal seam & light verdigris flecks (matching form_copper.png)
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int diag = (30 - (x + y)) * 2 / 30;
                int idx = 2 + diag;
                if (((x / 2 + y / 2) & 1) == 0 && idx > 2) idx--;
                DarkOccult16.px(im, x, y, cu[idx]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, cu[5], cu[1]);
        DarkOccult16.hline(im, 1, 14, 7, cu[1]);
        DarkOccult16.hline(im, 1, 14, 8, cu[5]);
        // Warm corner copper rivets
        for (int[] b : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            DarkOccult16.px(im, b[0], b[1], cu[0]);
            DarkOccult16.px(im, b[0], b[1] - 1, cu[6]);
        }
        // Light oxidized verdigris flecks matching [32x32] form_copper.png
        for (int[] p : new int[][]{{4, 3}, {10, 2}, {5, 6}, {11, 6}, {4, 10}, {7, 10}, {11, 12}}) {
            DarkOccult16.px(im, p[0], p[1], pat[2]);
        }
        DarkOccult16.px(im, 4, 10, pat[3]);
        return im;
    }

    static BufferedImage texFormBrass() {
        BufferedImage im = DarkOccult16.img();
        int[] br = VAN_BRASS;
        // Warm vanilla golden-brass brackets & hoist beam (matching form_brass.png)
        for (int y = 0; y < 16; y++) {
            int band = ((y / 3) & 1) == 0 ? 4 : 3;
            for (int x = 0; x < 16; x++) {
                int idx = (((x + y) & 3) == 0) ? Math.min(5, band + 1) : band;
                DarkOccult16.px(im, x, y, br[idx]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, br[5], br[1]);
        DarkOccult16.px(im, 0, 0, br[6]);
        for (int[] b : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            DarkOccult16.px(im, b[0], b[1], br[0]);
            DarkOccult16.px(im, b[0], b[1] - 1, br[6]);
        }
        return im;
    }

    static BufferedImage texFormWood() {
        return DarkOccult16.walnutPlanks(VAN_WOOD);
    }

    static BufferedImage texFormArch(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] br = VAN_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        if (!glowOnly) {
            im = texFormCopper();
            // Front lintel beam covers y=3 (world y=12..13), x=2..13
            DarkOccult16.hline(im, 2, 13, 3, br[5]);
            DarkOccult16.px(im, 3, 3, cy[4]);
            DarkOccult16.px(im, 12, 3, cy[4]);
            DarkOccult16.px(im, 7, 3, cy[5]);
            DarkOccult16.px(im, 8, 3, cy[5]);
        } else {
            DarkOccult16.px(im, 3, 3, cy[5]);
            DarkOccult16.px(im, 12, 3, cy[5]);
            DarkOccult16.px(im, 7, 3, cy[6]);
            DarkOccult16.px(im, 8, 3, cy[6]);
        }
        return im;
    }

    // ---- Annihilation Bus textures (Vanilla Stone/Andesite Quarry-Gray + Oxidized Copper + Brass + Plasma Coils) ----

    static BufferedImage texAnniIron() {
        BufferedImage im = DarkOccult16.img();
        int[] st = ANNI_STONE;
        // Vanilla stone / andesite quarry-gray armored hood matching anni_iron.png (#585B60 .. #969A9F)
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int hash = ((x * 17 + y * 31) ^ (y * 11)) & 7;
                int idx = (hash == 0) ? 1 : (hash <= 2 ? 2 : (hash <= 5 ? 3 : (hash == 6 ? 4 : 5)));
                DarkOccult16.px(im, x, y, st[idx]);
            }
        }
        // Outer quarry-stone bevel
        DarkOccult16.frame(im, 0, 0, 15, 15, st[5], st[1]);
        DarkOccult16.hline(im, 1, 14, 1, st[6]);
        // Center horizontal armor plate seam matching anni_iron.png
        DarkOccult16.hline(im, 1, 14, 7, st[0]);
        DarkOccult16.hline(im, 1, 14, 8, st[5]);
        // 4 bold armored corner rivets
        for (int[] b : new int[][]{{2, 3}, {13, 3}, {2, 12}, {13, 12}}) {
            DarkOccult16.px(im, b[0], b[1], st[0]);
            DarkOccult16.px(im, b[0] - 1, b[1] - 1, st[6]);
        }
        return im;
    }

    static BufferedImage texAnniBronze() {
        BufferedImage im = DarkOccult16.img();
        int[] cu = VAN_COPPER;
        int[] pat = VAN_PATINA;
        // Warm vanilla cut-copper terracotta rear hull with oxidized verdigris patina patches (matching anni_copper.png!)
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = (((x * 7 + y * 13) & 3) == 0) ? 3 : 2;
                if (x + y < 12) idx = Math.min(4, idx + 1);
                DarkOccult16.px(im, x, y, cu[idx]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, cu[5], cu[1]);
        DarkOccult16.hline(im, 1, 14, 7, cu[1]);
        DarkOccult16.hline(im, 1, 14, 8, cu[5]);
        // Bold vanilla weathered-copper verdigris patches matching [32x32] anni_copper.png
        DarkOccult16.rect(im, 5, 1, 8, 3, pat[1]);
        DarkOccult16.rect(im, 7, 2, 10, 3, pat[1]);
        DarkOccult16.px(im, 9, 3, pat[3]);
        DarkOccult16.rect(im, 1, 5, 3, 6, pat[1]);
        DarkOccult16.px(im, 3, 4, pat[2]);
        DarkOccult16.rect(im, 12, 4, 13, 6, pat[1]);
        DarkOccult16.rect(im, 6, 10, 7, 14, pat[1]);
        DarkOccult16.px(im, 6, 13, pat[3]);
        DarkOccult16.rect(im, 1, 8, 2, 10, pat[2]);
        DarkOccult16.rect(im, 14, 10, 14, 13, pat[1]);
        // Warm copper corner rivets
        for (int[] b : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            DarkOccult16.px(im, b[0], b[1], cu[0]);
            DarkOccult16.px(im, b[0], b[1] - 1, cu[6]);
        }
        return im;
    }

    static BufferedImage texAnniBrass() {
        BufferedImage im = DarkOccult16.img();
        int[] br = VAN_BRASS;
        // Warm vanilla brass collar rib & coil brackets matching anni_brass.png
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int hash = ((x * 11 + y * 19) & 3);
                int idx = (hash == 0) ? 2 : (hash <= 2 ? 3 : 4);
                DarkOccult16.px(im, x, y, br[idx]);
            }
        }
        DarkOccult16.frame(im, 0, 0, 15, 15, br[5], br[1]);
        DarkOccult16.px(im, 0, 0, br[6]);
        DarkOccult16.px(im, 2, 8, br[0]);
        DarkOccult16.px(im, 2, 7, br[6]);
        DarkOccult16.px(im, 13, 8, br[0]);
        DarkOccult16.px(im, 13, 7, br[6]);
        return im;
    }

    static BufferedImage texAnniCoil(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        // Glowing violet-cyan Plasma Temper coil matching anni_coil.png (repeating across arbitrary 2x5 UV spans!)
        if (!glowOnly) {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int col = x & 3;
                    if (col == 1 || col == 2) {
                        // Electric icy-cyan core vein
                        DarkOccult16.px(im, x, y, ((y + x) % 3 == 0) ? cy[6] : cy[5]);
                    } else {
                        // Vibrant violet-magenta plasma coils flanking the cyan core
                        boolean ridge = ((y + (x / 2)) % 3 == 0);
                        DarkOccult16.px(im, x, y, ridge ? vi[5] : vi[3]);
                    }
                }
            }
            DarkOccult16.hline(im, 0, 15, 0, vi[1]);
            DarkOccult16.hline(im, 0, 15, 15, vi[1]);
        } else {
            for (int y = 1; y <= 14; y++) {
                for (int x = 0; x < 16; x++) {
                    int col = x & 3;
                    if (col == 1 || col == 2) {
                        DarkOccult16.px(im, x, y, ((y & 1) == 0) ? cy[6] : cy[5]);
                    } else if ((y % 3) == 0) {
                        DarkOccult16.px(im, x, y, vi[5]);
                    }
                }
            }
        }
        return im;
    }

    // ---- Multipart Bus textures (0 = Vacuum Import, 1 = Injector Export, 2 = Periscope Storage) ----

    static BufferedImage texBusSide(int variant, boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] br = DarkOccult16.BRONZE;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] led = variant == 0 ? DarkOccult16.CRYO_CYAN : (variant == 1 ? DarkOccult16.OCCULT_VIOLET : DarkOccult16.CRYO_CYAN);
        // Body side covers world y=5..11 (v=5..11), z=3..9 (u=3..9 on west, u=7..13 on east) -> center 6x6 tile at 0..15 and repeat!
        // We paint a clean 1:1 6x6 side housing motif centered at u=5..10, v=5..10 (we pass explicit 6x6 uv [5, 5, 11, 11]!).
        if (!glowOnly) {
            DarkOccult16.bevelPlate(im, 0, 0, 15, 15, variant == 2 ? br : ir, false);
            // 6x6 side panel at pixels 5..10
            DarkOccult16.rect(im, 5, 5, 10, 10, ir[2]);
            DarkOccult16.frame(im, 5, 5, 10, 10, variant == 0 ? ir[5] : br[5], br[0]);
            DarkOccult16.frame(im, 6, 6, 9, 9, ab[4], ir[0]);
            DarkOccult16.rect(im, 7, 7, 8, 8, ir[0]);
            // Glowing status pips in upper-left & lower-right of 6x6 panel
            DarkOccult16.px(im, 6, 6, led[5]);
            DarkOccult16.px(im, 9, 9, variant == 2 ? DarkOccult16.OCCULT_VIOLET[5] : led[4]);
        } else {
            DarkOccult16.px(im, 6, 6, led[6]);
            DarkOccult16.px(im, 9, 9, variant == 2 ? DarkOccult16.OCCULT_VIOLET[5] : led[5]);
        }
        return im;
    }

    static BufferedImage texBusTop(int variant, boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] ir = DarkOccult16.CAST_IRON;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] ac = variant == 0 ? DarkOccult16.CRYO_CYAN : (variant == 1 ? DarkOccult16.AGED_BRASS : DarkOccult16.OCCULT_VIOLET);
        // Top indicator plate is [6, 11, 4]..[10, 12, 8] -> 4x4 face with UV [6, 4, 10, 8] (pixels x=6..9, y=4..7)
        if (!glowOnly) {
            DarkOccult16.bevelPlate(im, 0, 0, 15, 15, ab, false);
            DarkOccult16.rect(im, 6, 4, 9, 7, ir[1]);
        }
        if (variant == 0) {
            // Inward cryo-cyan diamond/arrows pointing to center
            DarkOccult16.px(im, 7, 4, ac[4]);
            DarkOccult16.px(im, 8, 4, ac[4]);
            DarkOccult16.px(im, 6, 5, ac[4]);
            DarkOccult16.px(im, 9, 5, ac[4]);
            DarkOccult16.px(im, 7, 5, ac[6]);
            DarkOccult16.px(im, 8, 6, ac[6]);
            DarkOccult16.px(im, 7, 7, ac[4]);
            DarkOccult16.px(im, 8, 7, ac[4]);
        } else if (variant == 1) {
            // Outward export chevron (amber-brass + violet core)
            int[] vi = DarkOccult16.OCCULT_VIOLET;
            DarkOccult16.px(im, 7, 4, ab[6]);
            DarkOccult16.px(im, 8, 4, ab[6]);
            DarkOccult16.px(im, 6, 5, ab[5]);
            DarkOccult16.px(im, 9, 5, ab[5]);
            DarkOccult16.px(im, 7, 6, vi[5]);
            DarkOccult16.px(im, 8, 6, vi[5]);
            DarkOccult16.px(im, 6, 7, ab[4]);
            DarkOccult16.px(im, 9, 7, ab[4]);
        } else {
            // Watching occult-violet eye across 4x4 cap
            DarkOccult16.px(im, 6, 5, ac[3]);
            DarkOccult16.px(im, 7, 5, ac[5]);
            DarkOccult16.px(im, 8, 5, ac[5]);
            DarkOccult16.px(im, 9, 5, ac[3]);
            DarkOccult16.px(im, 6, 6, ac[3]);
            DarkOccult16.px(im, 7, 6, ac[6]);
            DarkOccult16.px(im, 8, 6, ac[6]);
            DarkOccult16.px(im, 9, 6, ac[3]);
        }
        return im;
    }

    static BufferedImage texVacuumFunnel(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        // Front funnel face is 12x12 -> UV [2, 2, 14, 14] (pixels x=2..13, y=2..13)
        if (!glowOnly) {
            DarkOccult16.bevelPlate(im, 0, 0, 15, 15, ir, false);
            DarkOccult16.bevelPlate(im, 2, 2, 13, 13, ir, false);
            // Corner aged-brass bolts on the 12x12 intake rim
            DarkOccult16.px(im, 3, 3, ab[5]);
            DarkOccult16.px(im, 12, 3, ab[4]);
            DarkOccult16.px(im, 3, 12, ab[4]);
            DarkOccult16.px(im, 12, 12, ab[3]);
            // Dark recessed turbine throat (4..11)
            DarkOccult16.rect(im, 4, 4, 11, 11, ir[0]);
            DarkOccult16.frame(im, 3, 4, 12, 11, ir[3], ir[1]);
            DarkOccult16.frame(im, 4, 3, 11, 12, ir[3], ir[1]);
            // Dark copper spiral suction vanes
            int[][] blades = {
                    {5, 4}, {6, 5}, {10, 5}, {11, 6},
                    {4, 10}, {5, 9}, {9, 10}, {10, 11},
                    {8, 4}, {8, 5}, {7, 10}, {7, 11},
                    {4, 7}, {5, 7}, {10, 8}, {11, 8}
            };
            for (int[] b : blades) {
                DarkOccult16.px(im, b[0], b[1], cu[4]);
            }
            // Aged-brass inner collar + glowing cryo-cyan vortex core (6..9)
            DarkOccult16.frame(im, 6, 6, 9, 9, ab[5], ab[2]);
            DarkOccult16.rect(im, 7, 7, 8, 8, cy[5]);
            DarkOccult16.px(im, 7, 7, cy[6]);
        } else {
            DarkOccult16.rect(im, 7, 7, 8, 8, cy[5]);
            DarkOccult16.px(im, 7, 7, cy[6]);
            DarkOccult16.px(im, 6, 7, cy[3]);
            DarkOccult16.px(im, 9, 8, cy[3]);
        }
        return im;
    }

    static BufferedImage texInjectorNozzle(boolean glowOnly) {
        BufferedImage im = DarkOccult16.img();
        int[] ir = DarkOccult16.CAST_IRON;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] vi = DarkOccult16.OCCULT_VIOLET;
        int[] cy = DarkOccult16.CRYO_CYAN;
        // Front muzzle face is 4x4 -> UV [6, 6, 10, 10] (pixels x=6..9, y=6..9)
        if (!glowOnly) {
            DarkOccult16.bevelPlate(im, 0, 0, 15, 15, ir, false);
            DarkOccult16.frame(im, 6, 6, 9, 9, ab[5], ir[1]);
            DarkOccult16.rect(im, 7, 7, 8, 8, vi[3]);
            DarkOccult16.px(im, 7, 7, cy[5]);
        } else {
            DarkOccult16.px(im, 7, 7, cy[6]);
            DarkOccult16.px(im, 8, 7, vi[5]);
            DarkOccult16.px(im, 7, 8, vi[5]);
            DarkOccult16.px(im, 8, 8, vi[4]);
        }
        return im;
    }

    static BufferedImage texPeriscopeLens(boolean glowOnly, boolean staticItemEye) {
        BufferedImage im = DarkOccult16.img();
        int[] br = DarkOccult16.BRONZE;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cy = DarkOccult16.CRYO_CYAN;
        // Sleek compact 8x8 3D-octagonal monocle face samples pixels x=4..11, y=4..11 (chamfered corners outside geometry)
        if (!glowOnly) {
            DarkOccult16.bevelPlate(im, 0, 0, 15, 15, br, false);
            // Outer octagonal aged-brass / dark-iron monocle bezel rim (4..11)
            DarkOccult16.frame(im, 4, 4, 11, 11, ab[6], br[1]);
            // Subtle dark-iron cardinal degree notches flanking the 4 glowing cyan studs
            DarkOccult16.px(im, 6, 4, ir[2]); DarkOccult16.px(im, 9, 4, ir[1]);
            DarkOccult16.px(im, 6, 11, ir[1]); DarkOccult16.px(im, 9, 11, ir[0]);
            DarkOccult16.px(im, 4, 6, ir[2]); DarkOccult16.px(im, 4, 9, ir[1]);
            DarkOccult16.px(im, 11, 6, ir[1]); DarkOccult16.px(im, 11, 9, ir[0]);
            // 4 crisp glowing cyan cardinal pips (matching 32x32 bus_lens.png)
            DarkOccult16.px(im, 7, 4, cy[6]); DarkOccult16.px(im, 8, 4, cy[5]);
            DarkOccult16.px(im, 7, 11, cy[5]); DarkOccult16.px(im, 8, 11, cy[4]);
            DarkOccult16.px(im, 4, 7, cy[6]); DarkOccult16.px(im, 4, 8, cy[5]);
            DarkOccult16.px(im, 11, 7, cy[5]); DarkOccult16.px(im, 11, 8, cy[4]);

            // Deep circular icy cryo-blue glass lens well (5..10 -> 6px diameter, cleanly fits PeriscopeEyeRenderer!)
            for (int y = 5; y <= 10; y++) {
                for (int x = 5; x <= 10; x++) {
                    boolean corner = (x == 5 || x == 10) && (y == 5 || y == 10);
                    if (corner) {
                        // Curved aged-brass octagonal inner bezel bevel corners (outside eye travel radius)
                        DarkOccult16.px(im, x, y, (x == 5 && y == 5) ? ab[5] : (x == 10 && y == 10 ? ab[2] : ab[4]));
                    } else {
                        int d = Math.abs(x - 7) + Math.abs(y - 7);
                        int idx = (d <= 2) ? 3 : (d <= 3 ? 2 : 1);
                        DarkOccult16.px(im, x, y, cy[idx]);
                    }
                }
            }
            // Subtle glass rim sheen on upper-left lens curve
            DarkOccult16.px(im, 6, 5, cy[5]);
            DarkOccult16.px(im, 5, 6, cy[4]);
            if (staticItemEye) {
                // Static teal ender-eye iris + dark vertical slit pupil + white glint for item preview
                DarkOccult16.rect(im, 6, 6, 9, 9, 0x248A72);
                DarkOccult16.px(im, 6, 6, 0x62D8B8);
                DarkOccult16.px(im, 9, 6, 0x165E4D);
                DarkOccult16.px(im, 6, 9, 0x165E4D);
                DarkOccult16.px(im, 9, 9, 0x0E3F34);
                DarkOccult16.vline(im, 7, 7, 8, 0x050B0A);
                DarkOccult16.vline(im, 8, 7, 8, 0x050B0A);
                DarkOccult16.px(im, 6, 6, 0xF2FBFF);
            }
        } else {
            // Glow layer: 4 cardinal cyan pips on compact 8x8 monocle bezel
            DarkOccult16.px(im, 7, 4, cy[6]); DarkOccult16.px(im, 8, 4, cy[5]);
            DarkOccult16.px(im, 7, 11, cy[5]); DarkOccult16.px(im, 8, 11, cy[4]);
            DarkOccult16.px(im, 4, 7, cy[6]); DarkOccult16.px(im, 4, 8, cy[5]);
            DarkOccult16.px(im, 11, 7, cy[5]); DarkOccult16.px(im, 11, 8, cy[4]);
        }
        return im;
    }

    // ---- Golem Interface textures ----

    static BufferedImage texInterfaceSide(boolean glowOnly, boolean staticItem) {
        BufferedImage im = DarkOccult16.img();
        int[] w = DarkOccult16.DARK_WALNUT;
        int[] ir = DarkOccult16.CAST_IRON;
        int[] br = DarkOccult16.BRONZE;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] cy = DarkOccult16.CRYO_CYAN;
        int[] cp = DarkOccult16.CREAM_PAPER;
        if (!glowOnly) {
            im = DarkOccult16.walnutPlanks(w);
            // Cast-iron recessed core trim around 1..14
            DarkOccult16.frame(im, 1, 1, 14, 14, ir[3], ir[0]);
            // Metronome scale housing at x=2..3 (outer rim x=1..4, y=4..11 -> aligned to InterfaceRenderer u=2.85, y_world=5.2..11.6!)
            DarkOccult16.rect(im, 2, 4, 3, 11, br[1]);
            DarkOccult16.frame(im, 2, 4, 3, 11, br[4], ir[0]);
            DarkOccult16.px(im, 2, 4, ab[5]);
            DarkOccult16.px(im, 3, 4, ab[4]);
            // Tick marks inside metronome scale
            DarkOccult16.px(im, 2, 6, cp[4]);
            DarkOccult16.px(im, 2, 8, cp[4]);
            DarkOccult16.px(im, 3, 7, cp[3]);
            DarkOccult16.px(im, 3, 9, cp[3]);
            // Metronome base pivot block + cyan dot
            DarkOccult16.hline(im, 2, 3, 11, ir[3]);
            DarkOccult16.px(im, 2, 10, cy[5]);
            if (staticItem) {
                // Static brass pendulum bob on the metronome for item model
                DarkOccult16.px(im, 3, 7, cu[5]);
                DarkOccult16.px(im, 3, 10, ab[5]);
            }
            // Central glowing cyan transfer port well (x=5..10, y=5..10)
            paintInterfacePortWell(im, staticItem);
            // Subtle cast-iron bolts on right side
            DarkOccult16.px(im, 13, 5, ir[4]);
            DarkOccult16.px(im, 13, 10, ir[4]);
        } else {
            DarkOccult16.px(im, 2, 10, cy[5]);
            paintInterfacePortGlow(im);
        }
        return im;
    }

    static BufferedImage texInterfaceTop(boolean glowOnly, boolean staticItem) {
        BufferedImage im = DarkOccult16.img();
        int[] w = DarkOccult16.DARK_WALNUT;
        int[] ir = DarkOccult16.CAST_IRON;
        if (!glowOnly) {
            im = DarkOccult16.walnutPlanks(w);
            DarkOccult16.frame(im, 1, 1, 14, 14, ir[3], ir[0]);
            // Top & bottom cast-iron louver vents
            for (int y : new int[]{2, 13}) {
                DarkOccult16.hline(im, 5, 10, y, ir[0]);
                DarkOccult16.hline(im, 5, 10, y == 2 ? 3 : 12, ir[4]);
            }
            paintInterfacePortWell(im, staticItem);
        } else {
            paintInterfacePortGlow(im);
        }
        return im;
    }

    static void paintInterfacePortWell(BufferedImage im, boolean withStaticTurbine) {
        int[] ir = DarkOccult16.CAST_IRON;
        int[] cu = DarkOccult16.DARK_COPPER;
        int[] ab = DarkOccult16.AGED_BRASS;
        int[] cy = DarkOccult16.CRYO_CYAN;
        DarkOccult16.rect(im, 5, 5, 10, 10, ir[0]);
        DarkOccult16.frame(im, 5, 5, 10, 10, ir[3], ir[1]);
        // Luminous cyan aperture core (6..9)
        DarkOccult16.rect(im, 6, 6, 9, 9, cy[3]);
        DarkOccult16.rect(im, 7, 7, 8, 8, cy[5]);
        DarkOccult16.px(im, 7, 7, cy[6]);
        if (withStaticTurbine) {
            // Crisp 16x16 dark-copper iris blades framing the hollow glowing cyan center
            int[][] blades = {{6, 5}, {9, 5}, {10, 6}, {10, 9}, {9, 10}, {6, 10}, {5, 9}, {5, 6}};
            for (int[] b : blades) {
                DarkOccult16.px(im, b[0], b[1], cu[5]);
            }
            DarkOccult16.px(im, 6, 6, ab[5]);
            DarkOccult16.px(im, 9, 6, ab[4]);
            DarkOccult16.px(im, 6, 9, ab[4]);
            DarkOccult16.px(im, 9, 9, ab[3]);
        }
    }

    static void paintInterfacePortGlow(BufferedImage im) {
        int[] cy = DarkOccult16.CRYO_CYAN;
        DarkOccult16.rect(im, 6, 6, 9, 9, cy[4]);
        DarkOccult16.rect(im, 7, 7, 8, 8, cy[6]);
    }

    // =========================================================================
    // 2. INTEGER-VOXEL MODEL BUILDER (1:1 UVs, zero coplanar check)
    // =========================================================================

    static final class Box {
        final int x0, y0, z0, x1, y1, z1;
        final Map<String, Face> faces = new LinkedHashMap<>();
        String rotAxis;
        double rotAngle;
        int[] rotOrigin;

        Box(int x0, int y0, int z0, int x1, int y1, int z1) {
            if (x0 >= x1 || y0 >= y1 || z0 >= z1) {
                throw new IllegalArgumentException("Degenerate box: [" + x0 + "," + y0 + "," + z0 + "]..[" + x1 + "," + y1 + "," + z1 + "]");
            }
            if (x0 < 0 || y0 < 0 || z0 < 0 || x1 > 16 || y1 > 16 || z1 > 16) {
                throw new IllegalArgumentException("Out-of-bounds box: [" + x0 + "," + y0 + "," + z0 + "]..[" + x1 + "," + y1 + "," + z1 + "]");
            }
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
        }

        Box all(String tex) {
            for (String d : new String[]{"north", "south", "east", "west", "up", "down"}) {
                face(d, tex);
            }
            return this;
        }

        Box only(String tex, String... dirs) {
            faces.clear();
            for (String d : dirs) {
                face(d, tex);
            }
            return this;
        }

        Box face(String dir, String tex) {
            faces.put(dir, new Face(tex, autoUv(dir), 0));
            return this;
        }

        Box face(String dir, String tex, int u0, int v0, int u1, int v1) {
            faces.put(dir, new Face(tex, new int[]{u0, v0, u1, v1}, 0));
            return this;
        }

        Box remove(String... dirs) {
            for (String d : dirs) {
                faces.remove(d);
            }
            return this;
        }

        Box glow(int light) {
            for (Face f : faces.values()) {
                f.light = light;
            }
            return this;
        }

        Box rot(String axis, double angle, int ox, int oy, int oz) {
            this.rotAxis = axis;
            this.rotAngle = angle;
            this.rotOrigin = new int[]{ox, oy, oz};
            return this;
        }

        /** Standard Minecraft 1:1 UV matching face pixel span on a 16x16 texture. */
        int[] autoUv(String dir) {
            return switch (dir) {
                case "north" -> new int[]{16 - x1, 16 - y1, 16 - x0, 16 - y0};
                case "south" -> new int[]{x0, 16 - y1, x1, 16 - y0};
                case "west"  -> new int[]{z0, 16 - y1, z1, 16 - y0};
                case "east"  -> new int[]{16 - z1, 16 - y1, 16 - z0, 16 - y0};
                case "up"    -> new int[]{x0, z0, x1, z1};
                case "down"  -> new int[]{x0, 16 - z1, x1, 16 - z0};
                default -> throw new IllegalArgumentException(dir);
            };
        }

        Box shifted(int dx, int dy, int dz) {
            Box b = new Box(x0 + dx, y0 + dy, z0 + dz, x1 + dx, y1 + dy, z1 + dz);
            for (var e : faces.entrySet()) {
                Face f = e.getValue();
                b.faces.put(e.getKey(), new Face(f.tex, f.uv.clone(), f.light));
            }
            if (rotOrigin != null) {
                b.rot(rotAxis, rotAngle, rotOrigin[0] + dx, rotOrigin[1] + dy, rotOrigin[2] + dz);
            }
            return b;
        }
    }

    static final class Face {
        final String tex;
        final int[] uv;
        int light;

        Face(String tex, int[] uv, int light) {
            this.tex = tex;
            this.uv = uv;
            this.light = light;
        }
    }

    static Box box(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new Box(x0, y0, z0, x1, y1, z1);
    }

    /** Checks that no two unrotated boxes have overlapping coplanar faces with the same facing direction. */
    static void checkNoCoplanar(String name, List<Box> boxes) {
        for (int i = 0; i < boxes.size(); i++) {
            Box a = boxes.get(i);
            if (a.rotAxis != null) continue;
            for (int j = i + 1; j < boxes.size(); j++) {
                Box b = boxes.get(j);
                if (b.rotAxis != null) continue;
                for (String d : a.faces.keySet()) {
                    if (!b.faces.containsKey(d)) continue;
                    boolean samePlane = switch (d) {
                        case "north" -> a.z0 == b.z0 && overlap(a.x0, a.x1, b.x0, b.x1) && overlap(a.y0, a.y1, b.y0, b.y1);
                        case "south" -> a.z1 == b.z1 && overlap(a.x0, a.x1, b.x0, b.x1) && overlap(a.y0, a.y1, b.y0, b.y1);
                        case "west"  -> a.x0 == b.x0 && overlap(a.y0, a.y1, b.y0, b.y1) && overlap(a.z0, a.z1, b.z0, b.z1);
                        case "east"  -> a.x1 == b.x1 && overlap(a.y0, a.y1, b.y0, b.y1) && overlap(a.z0, a.z1, b.z0, b.z1);
                        case "down"  -> a.y0 == b.y0 && overlap(a.x0, a.x1, b.x0, b.x1) && overlap(a.z0, a.z1, b.z0, b.z1);
                        case "up"    -> a.y1 == b.y1 && overlap(a.x0, a.x1, b.x0, b.x1) && overlap(a.z0, a.z1, b.z0, b.z1);
                        default -> false;
                    };
                    if (samePlane) {
                        throw new IllegalStateException("Coplanar face overlap in " + name + " on " + d
                                + " between box #" + i + " and #" + j);
                    }
                }
            }
        }
    }

    static boolean overlap(int a0, int a1, int b0, int b1) {
        return Math.max(a0, b0) < Math.min(a1, b1);
    }

    static void writeJson(Path p, String content) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, content, StandardCharsets.UTF_8);
        GENERATED_JSONS.add(p);
    }

    static void writeBlockModel(String name, String renderType, String particle,
                                Map<String, String> textures, List<Box> boxes, String displayBlock) throws IOException {
        checkNoCoplanar(name, boxes);
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"parent\": \"minecraft:block/block\",\n");
        sb.append("  \"ambientocclusion\": false,\n");
        if (renderType != null) {
            sb.append("  \"render_type\": \"minecraft:").append(renderType).append("\",\n");
        }
        if (displayBlock != null) {
            sb.append(displayBlock);
        }
        sb.append("  \"textures\": {\n");
        sb.append("    \"particle\": \"").append(NS).append(particle).append("\"");
        for (var e : textures.entrySet()) {
            sb.append(",\n    \"").append(e.getKey()).append("\": \"").append(NS).append(e.getValue()).append("\"");
        }
        sb.append("\n  },\n");
        sb.append("  \"elements\": [\n");
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            sb.append("    {\n");
            sb.append("      \"from\": [").append(b.x0).append(", ").append(b.y0).append(", ").append(b.z0).append("],\n");
            sb.append("      \"to\": [").append(b.x1).append(", ").append(b.y1).append(", ").append(b.z1).append("],\n");
            if (b.rotAxis != null) {
                sb.append("      \"rotation\": {\"origin\": [")
                        .append(b.rotOrigin[0]).append(", ").append(b.rotOrigin[1]).append(", ").append(b.rotOrigin[2])
                        .append("], \"axis\": \"").append(b.rotAxis).append("\", \"angle\": ").append(b.rotAngle).append("},\n");
            }
            sb.append("      \"faces\": {\n");
            int fi = 0;
            for (var fe : b.faces.entrySet()) {
                Face f = fe.getValue();
                sb.append("        \"").append(fe.getKey()).append("\": {\"uv\": [")
                        .append(f.uv[0]).append(", ").append(f.uv[1]).append(", ").append(f.uv[2]).append(", ").append(f.uv[3])
                        .append("], \"texture\": \"#").append(f.tex).append("\"");
                if (f.light > 0) {
                    sb.append(", \"neoforge_data\": {\"block_light\": ").append(f.light).append(", \"sky_light\": ").append(f.light).append("}");
                }
                sb.append("}");
                if (++fi < b.faces.size()) sb.append(",");
                sb.append("\n");
            }
            sb.append("      }\n");
            sb.append("    }");
            if (i + 1 < boxes.size()) sb.append(",");
            sb.append("\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        writeJson(BLOCK_MODEL_DIR.resolve(name + ".json"), sb.toString());
    }

    static void writeItemAndClient(String id, String parentBlockModel) throws IOException {
        writeJson(ITEM_MODEL_DIR.resolve(id + ".json"),
                "{\n  \"parent\": \"" + NS + parentBlockModel + "\"\n}\n");
        writeJson(ITEMS_DIR.resolve(id + ".json"),
                "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"golem_logix:item/" + id + "\"\n  }\n}\n");
    }

    static String displayBlock(int guiY, double guiScale) {
        return "  \"display\": {\n"
                + "    \"gui\": {\"rotation\": [30, " + guiY + ", 0], \"translation\": [0, 0, 0], \"scale\": [" + guiScale + ", " + guiScale + ", " + guiScale + "]},\n"
                + "    \"ground\": {\"rotation\": [0, 0, 0], \"translation\": [0, 3, 0], \"scale\": [0.25, 0.25, 0.25]},\n"
                + "    \"fixed\": {\"rotation\": [0, 180, 0], \"translation\": [0, 0, 0], \"scale\": [0.5, 0.5, 0.5]},\n"
                + "    \"thirdperson_righthand\": {\"rotation\": [75, 45, 0], \"translation\": [0, 2.5, 0], \"scale\": [0.375, 0.375, 0.375]},\n"
                + "    \"firstperson_righthand\": {\"rotation\": [0, 135, 0], \"translation\": [0, 0, 0], \"scale\": [0.4, 0.4, 0.4]},\n"
                + "    \"firstperson_lefthand\": {\"rotation\": [0, 135, 0], \"translation\": [0, 0, 0], \"scale\": [0.4, 0.4, 0.4]}\n"
                + "  },\n";
    }

    static Map<String, String> texMap(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put(kv[i], kv[i + 1]);
        }
        return m;
    }

    // =========================================================================
    // 3. BLOCK 1: stock_requester_16px (Copper Order Ledger Booth)
    // =========================================================================

    static void generateStockRequester() throws IOException {
        List<Box> els = new ArrayList<>();

        // Base walnut & iron plinth (y=0..1)
        els.add(box(0, 0, 0, 16, 1, 16).all("walnut").face("down", "iron"));

        // Lower drawer & card-slot cabinet (y=1..6, z=1..14)
        // North face: drawers + glowing cyan card slot; East/West: dark copper beveled plates; Up (y=6): clerk standing platform at z=10..14!
        els.add(box(1, 1, 1, 15, 6, 14).all("copper").face("north", "drawers").face("up", "walnut").remove("down"));

        // Front desk counter deck (y=6..7, z=1..10) - leaves recessed clerk standing well at z=10..14 (y=6)
        els.add(box(1, 6, 1, 15, 7, 10).all("walnut").face("north", "brass").remove("down"));

        // 4 Full-height aged-brass & dark-copper booth corner pillars (y=1..14)
        els.add(box(0, 1, 0, 2, 14, 2).all("brass").remove("down", "up"));
        els.add(box(14, 1, 0, 16, 14, 2).all("brass").remove("down", "up"));
        els.add(box(0, 1, 14, 2, 14, 16).all("brass").remove("down", "up"));
        els.add(box(14, 1, 14, 16, 14, 16).all("brass").remove("down", "up"));

        // Side dwarf wainscot rails (y=6..8, x=0..1 and 15..16, z=2..14) - open above y=8..14 for clear side sightlines
        els.add(box(0, 6, 2, 1, 8, 14).all("walnut").face("west", "bronze").remove("north", "south"));
        els.add(box(15, 6, 2, 16, 8, 14).all("walnut").face("east", "bronze").remove("north", "south"));

        // Full rear booth wall (x=2..14, y=1..14, z=14..16): interior glowing occult order-sigil plaque, exterior dark copper
        els.add(box(2, 1, 14, 14, 14, 16).all("copper").face("north", "back").remove("down", "up", "east", "west"));

        // Enclosed Victorian canopy roof (MANDATE #3! y=14..16 cleanly above the clerk golem & poppy at y=6..13.6!)
        els.add(box(0, 14, 0, 16, 15, 16).all("roof").face("north", "brass").face("south", "brass")
                .face("east", "brass").face("west", "brass").face("down", "walnut"));
        els.add(box(1, 15, 1, 15, 16, 15).all("roof").remove("down"));
        // Front aged-brass canopy valance fascia beam (y=13..14, z=0..1)
        els.add(box(2, 13, 0, 14, 14, 1).all("brass").remove("up", "east", "west"));

        // Tilted dark-walnut lectern reading slope (pivot [8, 7, 6], +22.5 deg -> aligns with StockRequesterRenderer is16!)
        els.add(box(3, 7, 2, 13, 8, 10).all("walnut").rot("x", 22.5, 8, 7, 6));
        // Open cream-parchment ledger book resting on lectern slope
        els.add(box(3, 8, 3, 13, 9, 9).all("pages").face("up", "book").rot("x", 22.5, 8, 7, 6));

        // Aged-brass inkwell on right corner of the counter (x=12..14, y=7..9, z=8..10)
        els.add(box(12, 7, 8, 14, 9, 10).all("brass").face("up", "iron").remove("down"));

        Map<String, String> tex = texMap(
                "walnut", "bi16_walnut",
                "copper", "bi16_dark_copper",
                "bronze", "bi16_bronze",
                "brass", "bi16_aged_brass",
                "iron", "bi16_cast_iron",
                "drawers", "bi16_ledger_drawers",
                "book", "bi16_ledger_book",
                "pages", "bi16_ledger_pages",
                "back", "bi16_ledger_back",
                "roof", "bi16_ledger_roof"
        );
        writeBlockModel("stock_requester_16px", "cutout", "bi16_dark_copper", tex, els, displayBlock(135, 0.625));
        writeJson(BS_DIR.resolve("stock_requester_16px.json"),
                "{\n"
                        + "  \"variants\": {\n"
                        + "    \"facing=north\": {\"model\": \"" + NS + "stock_requester_16px\"},\n"
                        + "    \"facing=east\": {\"model\": \"" + NS + "stock_requester_16px\", \"y\": 90},\n"
                        + "    \"facing=south\": {\"model\": \"" + NS + "stock_requester_16px\", \"y\": 180},\n"
                        + "    \"facing=west\": {\"model\": \"" + NS + "stock_requester_16px\", \"y\": 270}\n"
                        + "  }\n"
                        + "}\n");
        writeItemAndClient("stock_requester_16px", "stock_requester_16px");
    }

    // =========================================================================
    // 4. BLOCK 2: formation_bus_16px (6-facing Mason's Gantry w/ Enclosed Hood)
    // =========================================================================

    static void generateFormationBus() throws IOException {
        List<Box> els = new ArrayList<>();

        // Vanilla smooth-stone / stonecutter lower chassis base (y=0..2, z=2..15)
        els.add(box(0, 0, 2, 16, 2, 15).all("stone"));
        // Front warm brass corner stanchion brackets + lower stone tie bar (z=0..2)
        els.add(box(0, 0, 0, 2, 5, 2).all("brass"));
        els.add(box(14, 0, 0, 16, 5, 2).all("brass"));
        els.add(box(2, 0, 1, 14, 2, 2).all("stone").remove("south"));

        // Mason's warm timber workbench counter (y=2..4, z=1..5 - cleanly below block mouth y=4.6 and in front of golem z=6.3)
        els.add(box(2, 2, 1, 14, 4, 5).all("wood").face("north", "wood").remove("down"));

        // Copper golem standing stone plinth (y=2..3, z=5..8 - aligns with FormationBusRenderer GOLEM_Y=3.2, GOLEM_Z=6.3)
        els.add(box(4, 2, 5, 12, 3, 8).all("stone").remove("down"));

        // Delivery chute behind golem (z=8..12): timber floor + warm cut-copper side walls
        els.add(box(4, 2, 8, 12, 4, 12).all("wood").remove("down", "south"));
        els.add(box(3, 2, 8, 4, 5, 12).all("copper").remove("down", "south"));
        els.add(box(12, 2, 8, 13, 5, 12).all("copper").remove("down", "south"));

        // 4 Vanilla smooth-stone / stonecutter gantry corner pillars (y=2..13, matching [32x32] Formation Bus!)
        els.add(box(0, 2, 2, 2, 13, 4).all("stone").remove("down", "up"));
        els.add(box(14, 2, 2, 16, 13, 4).all("stone").remove("down", "up"));
        els.add(box(0, 2, 12, 2, 13, 14).all("stone").remove("down", "up"));
        els.add(box(14, 2, 12, 16, 13, 14).all("stone").remove("down", "up"));

        // Side lower & upper stone gantry tie-rails (inset to x=1..2 / 14..15 for crisp relief)
        els.add(box(1, 2, 4, 2, 4, 12).only("stone", "east", "west", "up"));
        els.add(box(14, 2, 4, 15, 4, 12).only("stone", "east", "west", "up"));
        els.add(box(1, 11, 4, 2, 13, 12).only("stone", "east", "west", "down"));
        els.add(box(14, 11, 4, 15, 13, 12).only("stone", "east", "west", "down"));

        // Rear warm vanilla cut-copper bulkhead wall (z=12..15) + flush rear pipe docking socket (z=15..16)
        els.add(box(2, 2, 12, 14, 13, 15).all("copper").remove("down", "up"));
        els.add(box(5, 5, 15, 11, 11, 16).all("stone").face("south", "socket").remove("north"));

        // Front warm cut-copper & brass lintel arch beam (y=12..13, z=2..4 - cleanly above golem top 11.36 & mouth 11.8!)
        els.add(box(2, 12, 2, 14, 13, 4).all("copper").face("north", "arch").remove("up", "east", "west"));

        // Overhead warm brass hoist crane crossbar tucked cleanly under canopy (y=12..13, z=7..9)
        els.add(box(2, 12, 7, 14, 13, 9).all("brass").remove("up"));

        // FULL ENCLOSED UPPER HOOD / ROOF (y=13..15 stonecutter outer frame + y=15..16 warm cut-copper ridge crown)
        els.add(box(0, 13, 2, 16, 15, 15).all("stone").face("north", "stone").face("up", "stone"));
        els.add(box(2, 15, 3, 14, 16, 14).all("copper").face("north", "brass").face("up", "copper").remove("down"));

        Map<String, String> tex = texMap(
                "stone", "bi16_form_stone",
                "copper", "bi16_form_copper",
                "brass", "bi16_form_brass",
                "wood", "bi16_form_wood",
                "arch", "bi16_form_arch",
                "socket", "bi16_pipe_socket"
        );
        writeBlockModel("formation_bus_16px", "cutout", "bi16_form_stone", tex, els, displayBlock(135, 0.625));
        writeFacing6Blockstate("formation_bus_16px");
        writeItemAndClient("formation_bus_16px", "formation_bus_16px");
    }

    // =========================================================================
    // 5. BLOCK 3: annihilation_bus_16px (6-facing Armored Breaker Hood + Coils)
    // =========================================================================

    static void generateAnnihilationBus() throws IOException {
        List<Box> els = new ArrayList<>();

        // Armored vanilla stone/andesite quarry-gray base chassis (y=0..2, z=1..15) - niche floor top at y=2 matches AnnihilationBusRenderer FLOOR=2f!
        els.add(box(1, 0, 1, 15, 2, 15).all("iron"));

        // Front stepped stone/andesite jaw-guard apron + 4 breaker teeth (z=0..1, y=1..4)
        els.add(box(2, 1, 0, 14, 3, 1).all("iron").remove("south"));
        for (int tx : new int[]{3, 6, 9, 12}) {
            els.add(box(tx, 3, 0, tx + 1, 4, 1).all("iron").remove("down"));
        }

        // Front armored quarry-gray hood cheeks (y=2..12, z=1..6 - cleanly frames mini IronGolem at x=4.5..11.5, z=1.8..5.4!)
        els.add(box(1, 2, 1, 3, 12, 6).all("iron").remove("down", "up", "south"));
        els.add(box(13, 2, 1, 15, 12, 6).all("iron").remove("down", "up", "south"));

        // FULL ENCLOSED FRONT ARMORED QUARRY-GRAY HOOD ROOF (y=12..14 main hood + y=14..15 brow)
        els.add(box(1, 12, 1, 15, 14, 6).all("iron").remove("south"));
        els.add(box(3, 14, 2, 13, 15, 6).all("iron").remove("down", "south"));

        // Raised warm vanilla brass structural collar rib + inner stone niche backwall (z=6..7)
        els.add(box(0, 2, 6, 2, 13, 7).all("brass").remove("up"));
        els.add(box(14, 2, 6, 16, 13, 7).all("brass").remove("up"));
        els.add(box(2, 2, 6, 14, 13, 7).all("iron").remove("down", "up", "east", "west", "south"));
        els.add(box(0, 13, 6, 16, 15, 7).all("brass"));
        els.add(box(4, 15, 6, 12, 16, 7).all("brass").remove("down"));

        // Warm oxidized cut-copper rear bastion hull (z=7..15) + stepped upper carapace + rear pipe socket (z=15..16)
        els.add(box(1, 2, 7, 15, 13, 15).all("bronze").remove("down", "north"));
        els.add(box(2, 13, 7, 14, 15, 15).all("bronze").remove("down", "north"));
        els.add(box(4, 15, 7, 12, 16, 14).all("bronze").remove("down", "north"));
        els.add(box(5, 5, 15, 11, 11, 16).all("iron").face("south", "socket").remove("north"));

        // Side glowing violet-cyan Plasma Temper coil mounts (west x=0..1 & east x=15..16, z=9..13)
        for (boolean west : new boolean[]{true, false}) {
            int x0 = west ? 0 : 15;
            int x1 = west ? 1 : 16;
            String inner = west ? "east" : "west";
            els.add(box(x0, 4, 9, x1, 5, 13).all("brass").remove(inner));
            els.add(box(x0, 10, 9, x1, 11, 13).all("brass").remove(inner));
            els.add(box(x0, 5, 10, x1, 10, 12).all("coil").remove(inner, "up", "down").glow(13));
            els.add(box(x0, 5, 9, x1, 10, 10).all("iron").remove(inner, "up", "down", "south"));
        }

        Map<String, String> tex = texMap(
                "iron", "bi16_anni_iron",
                "bronze", "bi16_anni_bronze",
                "brass", "bi16_anni_brass",
                "coil", "bi16_anni_coil",
                "socket", "bi16_pipe_socket"
        );
        writeBlockModel("annihilation_bus_16px", "cutout", "bi16_anni_iron", tex, els, displayBlock(135, 0.625));
        writeFacing6Blockstate("annihilation_bus_16px");
        writeItemAndClient("annihilation_bus_16px", "annihilation_bus_16px");
    }

    static void writeFacing6Blockstate(String id) throws IOException {
        writeJson(BS_DIR.resolve(id + ".json"),
                "{\n"
                        + "  \"variants\": {\n"
                        + "    \"facing=north\": {\"model\": \"" + NS + id + "\"},\n"
                        + "    \"facing=east\": {\"model\": \"" + NS + id + "\", \"y\": 90},\n"
                        + "    \"facing=south\": {\"model\": \"" + NS + id + "\", \"y\": 180},\n"
                        + "    \"facing=west\": {\"model\": \"" + NS + id + "\", \"y\": 270},\n"
                        + "    \"facing=up\": {\"model\": \"" + NS + id + "\", \"x\": 270},\n"
                        + "    \"facing=down\": {\"model\": \"" + NS + id + "\", \"x\": 90}\n"
                        + "  }\n"
                        + "}\n");
    }

    // =========================================================================
    // 6. BLOCKS 4, 5, 6: MULTIPART PIPE BUSES (Vacuum, Injector, Periscope)
    // =========================================================================

    static final String[][] ROT6 = {
            {"north", ""}, {"east", ", \"y\": 90"}, {"south", ", \"y\": 180"}, {"west", ", \"y\": 270"},
            {"up", ", \"x\": 270"}, {"down", ", \"x\": 90"}
    };
    static final String[] SHIFTS = {"px", "nx", "py", "ny"};
    /** Integer shift from block center (8) to bus body center (6) along facing axis: 8 - 6 = 2 px! */
    static final int BUS_SHIFT = 2;

    static int[] shiftOf(String s) {
        return switch (s) {
            case "px" -> new int[]{BUS_SHIFT, 0};
            case "nx" -> new int[]{-BUS_SHIFT, 0};
            case "py" -> new int[]{0, BUS_SHIFT};
            default   -> new int[]{0, -BUS_SHIFT};
        };
    }

    static String opposite(String d) {
        return switch (d) {
            case "north" -> "south";
            case "south" -> "north";
            case "east"  -> "west";
            case "west"  -> "east";
            case "up"    -> "down";
            default      -> "up";
        };
    }

    static String localUp(String facing) {
        return switch (facing) {
            case "up"   -> "south";
            case "down" -> "north";
            default     -> "up";
        };
    }

    static int[] vec(String d) {
        return switch (d) {
            case "north" -> new int[]{0, 0, -1};
            case "south" -> new int[]{0, 0, 1};
            case "east"  -> new int[]{1, 0, 0};
            case "west"  -> new int[]{-1, 0, 0};
            case "up"    -> new int[]{0, 1, 0};
            default      -> new int[]{0, -1, 0};
        };
    }

    static int[] rotate(int[] v, int x, int y) {
        int[] r = v.clone();
        for (int i = 0; i < x / 90; i++) {
            r = new int[]{r[0], r[2], -r[1]};
        }
        for (int i = 0; i < y / 90; i++) {
            r = new int[]{-r[2], r[1], r[0]};
        }
        return r;
    }

    static String[] crossRotation(String d, String f) {
        for (String s : SHIFTS) {
            int[] sh = shiftOf(s);
            int[] sv = {Integer.signum(sh[0]), Integer.signum(sh[1]), 0};
            for (int x = 0; x < 360; x += 90) {
                for (int y = 0; y < 360; y += 90) {
                    if (Arrays.equals(rotate(vec("north"), x, y), vec(d))
                            && Arrays.equals(rotate(sv, x, y), vec(f))) {
                        return new String[]{s, (x != 0 ? ", \"x\": " + x : "") + (y != 0 ? ", \"y\": " + y : "")};
                    }
                }
            }
        }
        throw new IllegalStateException("No cross rotation for side " + d + " of facing " + f);
    }

    /** Shared integer-voxel pipe arms and unconnected stubs for all three 16px multipart buses. */
    static void generateSharedBusParts() throws IOException {
        Map<String, String> tex = texMap(
                "iron", "bi16_cast_iron",
                "brass", "bi16_aged_brass",
                "socket", "bi16_pipe_socket",
                "glass", "bi16_pipe_glass"
        );

        // Back stub (body back is at Z=9 -> mirrored to north-facing model at Z = 16 - 9 = 7, sticks out 1px to Z=6..7)
        writeBlockModel("bi16_bus_stub_back", "cutout", "bi16_cast_iron", tex,
                List.of(box(6, 6, 6, 10, 10, 7).all("iron").face("north", "socket", 6, 6, 10, 10).remove("south")),
                null);

        // Back arm (extends from block boundary Z=0 to body back Z=7)
        List<Box> armBack = List.of(
                box(5, 5, 0, 11, 11, 1).all("iron").face("north", "socket", 5, 5, 11, 11),
                box(6, 6, 1, 10, 10, 6).only("glass", "east", "west", "up", "down"),
                box(5, 5, 6, 11, 11, 7).all("brass").remove("south")
        );
        writeBlockModel("bi16_bus_arm_back", "cutout", "bi16_cast_iron", tex, armBack, null);

        // Cross stubs & cross arms (shifted by +-2 integer pixels to align with body center Z=6; body face at Z=5)
        for (String s : SHIFTS) {
            int[] d = shiftOf(s);
            int dx = d[0], dy = d[1];
            writeBlockModel("bi16_bus_stub_cross_" + s, "cutout", "bi16_cast_iron", tex,
                    List.of(box(6 + dx, 6 + dy, 4, 10 + dx, 10 + dy, 5).all("iron")
                            .face("north", "socket", 6, 6, 10, 10).remove("south")),
                    null);
            List<Box> armCross = List.of(
                    box(5 + dx, 5 + dy, 0, 11 + dx, 11 + dy, 1).all("iron").face("north", "socket", 5, 5, 11, 11),
                    box(6 + dx, 6 + dy, 1, 10 + dx, 10 + dy, 4).only("glass", "east", "west", "up", "down"),
                    box(5 + dx, 5 + dy, 4, 11 + dx, 11 + dy, 5).all("brass").remove("south")
            );
            writeBlockModel("bi16_bus_arm_cross_" + s, "cutout", "bi16_cast_iron", tex, armCross, null);
        }
    }

    /** Shared 6x6x6 technical bus body (X=5..11, Y=5..11, Z=3..9) + 4x4x1 glowing rune top cap (Y=11..12). */
    static List<Box> busCommonBody(String bodyCapTex) {
        List<Box> l = new ArrayList<>();
        l.add(box(5, 5, 3, 11, 11, 9)
                .face("north", "iron")
                .face("south", "iron")
                .face("east", "side", 5, 5, 11, 11)
                .face("west", "side", 5, 5, 11, 11)
                .face("up", bodyCapTex)
                .face("down", bodyCapTex));
        l.add(box(6, 11, 4, 10, 12, 8).all("brass").face("up", "top").remove("down"));
        return l;
    }

    /** Four unconnected 4x4x1 sockets (east, west, down, back) for centered bus item models. */
    static List<Box> busItemStubs() {
        return List.of(
                box(11, 6, 4, 12, 10, 8).all("iron").face("east", "socket", 6, 6, 10, 10).remove("west"),
                box(4, 6, 4, 5, 10, 8).all("iron").face("west", "socket", 6, 6, 10, 10).remove("east"),
                box(6, 4, 4, 10, 5, 8).all("iron").face("down", "socket", 6, 6, 10, 10).remove("up"),
                box(6, 6, 9, 10, 10, 10).all("iron").face("south", "socket", 6, 6, 10, 10).remove("north")
        );
    }

    static void writeBusMultipartBlockstate(String id) throws IOException {
        List<String> parts = new ArrayList<>();
        for (String[] f : ROT6) {
            parts.add("    {\"when\": {\"facing\": \"" + f[0] + "\"}, \"apply\": {\"model\": \"" + NS + id + "_body\"" + f[1] + "}}");
        }
        for (String[] d : ROT6) {
            String back = opposite(d[0]);
            boolean backStub = !localUp(back).equals(d[0]);
            for (String link : new String[]{"false", "true"}) {
                boolean arm = link.equals("true");
                String kind = arm ? "arm" : "stub";
                if (arm || backStub) {
                    parts.add("    {\"when\": {\"AND\": [{\"facing\": \"" + back + "\"}, {\"" + d[0] + "\": \"" + link + "\"}]}, \"apply\": {\"model\": \""
                            + NS + "bi16_bus_" + kind + "_back\"" + d[1] + "}}");
                }
                for (String[] f : ROT6) {
                    if (f[0].equals(d[0]) || f[0].equals(back) || (!arm && localUp(f[0]).equals(d[0]))) {
                        continue;
                    }
                    String[] r = crossRotation(d[0], f[0]);
                    parts.add("    {\"when\": {\"AND\": [{\"facing\": \"" + f[0] + "\"}, {\"" + d[0] + "\": \"" + link + "\"}]}, \"apply\": {\"model\": \""
                            + NS + "bi16_bus_" + kind + "_cross_" + r[0] + "\"" + r[1] + "}}");
                }
            }
        }
        writeJson(BS_DIR.resolve(id + ".json"), "{\n  \"multipart\": [\n" + String.join(",\n", parts) + "\n  ]\n}\n");
    }

    static void writeBusModels(String id, String bodyCapTex, List<Box> front, Map<String, String> tex,
                               String particle, String itemLensOverride) throws IOException {
        List<Box> body = new ArrayList<>(busCommonBody(bodyCapTex));
        body.addAll(front);
        writeBlockModel(id + "_body", "cutout", particle, tex, body, null);

        // Item model: body + front + 4 stubs shifted +3 along Z so Z=0..10 sits centered at Z=3..13
        List<Box> item = new ArrayList<>();
        for (Box b : body) item.add(b.shifted(0, 0, 3));
        for (Box s : busItemStubs()) item.add(s.shifted(0, 0, 3));
        writeBlockModel(id + "_item", "cutout", particle, tex, item, displayBlock(135, 1.0));

        if (itemLensOverride == null) {
            writeItemAndClient(id, id + "_item");
        } else {
            writeJson(ITEM_MODEL_DIR.resolve(id + ".json"),
                    "{\n  \"parent\": \"" + NS + id + "_item\",\n"
                            + "  \"textures\": {\n    \"lens\": \"" + NS + itemLensOverride + "\"\n  }\n}\n");
            writeJson(ITEMS_DIR.resolve(id + ".json"),
                    "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"golem_logix:item/" + id + "\"\n  }\n}\n");
        }
        writeBusMultipartBlockstate(id);
    }

    static void generateMultipartBuses() throws IOException {
        generateSharedBusParts();

        // 4. vacuum_import_bus_16px: cast-iron intake bell + dark-copper taper + bronze throat
        List<Box> vacFront = List.of(
                box(2, 2, 0, 14, 14, 1).all("iron").face("north", "funnel"),
                box(3, 3, 1, 13, 13, 2).all("copper").remove("north"),
                box(4, 4, 2, 12, 12, 3).all("bronze").remove("north", "south")
        );
        writeBusModels("vacuum_import_bus_16px", "copper", vacFront, texMap(
                "iron", "bi16_cast_iron",
                "copper", "bi16_dark_copper",
                "bronze", "bi16_bronze",
                "brass", "bi16_aged_brass",
                "socket", "bi16_pipe_socket",
                "side", "bi16_bus_side_import",
                "top", "bi16_bus_top_import",
                "funnel", "bi16_vacuum_funnel"
        ), "bi16_cast_iron", null);

        // 5. injector_export_bus_16px: cast-iron muzzle + dark-copper cooling flange + aged-brass breech collar
        List<Box> injFront = List.of(
                box(6, 6, 0, 10, 10, 1).all("iron").face("north", "nozzle").remove("south"),
                box(5, 5, 1, 11, 11, 2).all("copper"),
                box(4, 4, 2, 12, 12, 3).all("bronze").face("north", "brass").remove("south")
        );
        writeBusModels("injector_export_bus_16px", "bronze", injFront, texMap(
                "iron", "bi16_cast_iron",
                "copper", "bi16_dark_copper",
                "bronze", "bi16_bronze",
                "brass", "bi16_aged_brass",
                "socket", "bi16_pipe_socket",
                "side", "bi16_bus_side_export",
                "top", "bi16_bus_top_export",
                "nozzle", "bi16_injector_nozzle"
        ), "bi16_bronze", null);

        generatePeriscopeBus();
    }

    static void generatePeriscopeBus() throws IOException {
        // 6. periscope_storage_bus_16px: sleek compact 8x8x1 3D-octagonal aged-brass monocle (Z=0..1)
        //    + 6x6x1 dark-bronze focusing ring (Z=1..2) + 4x4x1 telescopic dark-copper optical neck (Z=2..3)
        List<Box> perFront = List.of(
                // 3D-octagonal monocle bezel (8x8x1 with physically notched 1px chamfer corners at 4/11)
                box(5, 4, 0, 11, 12, 1).all("brass").face("north", "lens").face("south", "bronze"),
                box(4, 5, 0, 5, 11, 1).all("brass").face("north", "lens").face("south", "bronze").remove("east"),
                box(11, 5, 0, 12, 11, 1).all("brass").face("north", "lens").face("south", "bronze").remove("west"),
                // Compact 6x6x1 dark-bronze focusing barrel stepped 1px inward
                box(5, 5, 1, 11, 11, 2).all("bronze").remove("north"),
                // Sleek 4x4x1 dark-copper telescopic neck connecting to the 6x6 bus body at Z=3
                box(6, 6, 2, 10, 10, 3).all("copper").remove("north", "south")
        );
        writeBusModels("periscope_storage_bus_16px", "bronze", perFront, texMap(
                "iron", "bi16_cast_iron",
                "copper", "bi16_dark_copper",
                "bronze", "bi16_bronze",
                "brass", "bi16_aged_brass",
                "socket", "bi16_pipe_socket",
                "side", "bi16_bus_side_periscope",
                "top", "bi16_bus_top_periscope",
                "lens", "bi16_periscope_lens"
        ), "bi16_aged_brass", "bi16_periscope_lens_item");
    }

    // =========================================================================
    // 7. BLOCK 7: golem_interface_16px (Full-Block Cast-Iron / Copper / Brass)
    // =========================================================================

    static List<Box> buildInterfaceBoxes() {
        List<Box> els = new ArrayList<>();

        // Recessed dark-walnut & cyan-port core (1..15 -> cleanly behind InterfaceRenderer turbines at depth 0.55 & pendulums at depth 0.42!)
        els.add(box(1, 1, 1, 15, 15, 15)
                .face("north", "side")
                .face("south", "side")
                .face("east", "side")
                .face("west", "side")
                .face("up", "top")
                .face("down", "top"));

        // 8 Riveted dark-copper 3x3x3 corner armor brackets (planes at 0,3 / 13,16 -> zero coplanarity with core at 1,15!)
        for (int x : new int[]{0, 13}) {
            for (int y : new int[]{0, 13}) {
                for (int z : new int[]{0, 13}) {
                    els.add(box(x, y, z, x + 3, y + 3, z + 3).all("copper"));
                }
            }
        }

        // 12 Forged cast-iron frame rails running cleanly between copper corners (3..13)
        for (int a : new int[]{0, 15}) {
            for (int b : new int[]{0, 15}) {
                els.add(box(3, a, b, 13, a + 1, b + 1).all("iron").remove("east", "west"));
                els.add(box(a, 3, b, a + 1, 13, b + 1).all("iron").remove("up", "down"));
                els.add(box(a, b, 3, a + 1, b + 1, 13).all("iron").remove("north", "south"));
            }
        }

        // 6 Octagonal-cutout cast-iron & aged-brass transfer port bezels framing [5..11] apertures on all 6 faces
        // (depth 0..1 with inward face removed -> zero coplanarity with core at depth 1; leaves metronome u=1.85..3.85 completely clear!)
        // North (z=0..1) & South (z=15..16)
        for (int z0 : new int[]{0, 15}) {
            String inner = (z0 == 0) ? "south" : "north";
            String outer = (z0 == 0) ? "north" : "south";
            els.add(box(5, 11, z0, 11, 12, z0 + 1).all("iron").face(outer, "brass").remove(inner));
            els.add(box(5, 4, z0, 11, 5, z0 + 1).all("iron").face(outer, "brass").remove(inner));
            els.add(box(4, 5, z0, 5, 11, z0 + 1).all("iron").face(outer, "brass").remove(inner));
            els.add(box(11, 5, z0, 12, 11, z0 + 1).all("iron").face(outer, "brass").remove(inner));
        }
        // West (x=0..1) & East (x=15..16)
        for (int x0 : new int[]{0, 15}) {
            String inner = (x0 == 0) ? "east" : "west";
            String outer = (x0 == 0) ? "west" : "east";
            els.add(box(x0, 11, 5, x0 + 1, 12, 11).all("iron").face(outer, "brass").remove(inner));
            els.add(box(x0, 4, 5, x0 + 1, 5, 11).all("iron").face(outer, "brass").remove(inner));
            els.add(box(x0, 5, 4, x0 + 1, 11, 5).all("iron").face(outer, "brass").remove(inner));
            els.add(box(x0, 5, 11, x0 + 1, 11, 12).all("iron").face(outer, "brass").remove(inner));
        }
        // Down (y=0..1) & Up (y=15..16)
        for (int y0 : new int[]{0, 15}) {
            String inner = (y0 == 0) ? "up" : "down";
            String outer = (y0 == 0) ? "down" : "up";
            els.add(box(5, y0, 11, 11, y0 + 1, 12).all("iron").face(outer, "brass").remove(inner));
            els.add(box(5, y0, 4, 11, y0 + 1, 5).all("iron").face(outer, "brass").remove(inner));
            els.add(box(4, y0, 5, 5, y0 + 1, 11).all("iron").face(outer, "brass").remove(inner));
            els.add(box(11, y0, 5, 12, y0 + 1, 11).all("iron").face(outer, "brass").remove(inner));
        }

        return els;
    }

    static void generateGolemInterface() throws IOException {
        List<Box> els = buildInterfaceBoxes();
        Map<String, String> blockTex = texMap(
                "side", "bi16_interface_side",
                "top", "bi16_interface_top",
                "iron", "bi16_cast_iron",
                "copper", "bi16_dark_copper",
                "brass", "bi16_aged_brass"
        );
        Map<String, String> itemTex = texMap(
                "side", "bi16_interface_side_item",
                "top", "bi16_interface_top_item",
                "iron", "bi16_cast_iron",
                "copper", "bi16_dark_copper",
                "brass", "bi16_aged_brass"
        );
        writeBlockModel("golem_interface_16px", "cutout", "bi16_cast_iron", blockTex, els, null);
        writeBlockModel("golem_interface_16px_item", "cutout", "bi16_cast_iron", itemTex, els, displayBlock(225, 0.625));
        writeJson(BS_DIR.resolve("golem_interface_16px.json"),
                "{\n  \"variants\": {\n    \"\": {\"model\": \"" + NS + "golem_interface_16px\"}\n  }\n}\n");
        writeItemAndClient("golem_interface_16px", "golem_interface_16px_item");
    }

    // =========================================================================
    // 8. SELF-VERIFICATION (16x16 PNG dimensions, JSON balance, sprite/model refs)
    // =========================================================================

    static void verifyAll() throws IOException {
        // 1. Verify every bi16_*.png is strictly 16x16
        for (String name : GENERATED_PNGS) {
            Path p = TEX_DIR.resolve(name + ".png");
            if (!Files.exists(p)) {
                throw new IllegalStateException("Missing PNG: " + p);
            }
            BufferedImage im = ImageIO.read(p.toFile());
            if (im == null || im.getWidth() != 16 || im.getHeight() != 16) {
                throw new IllegalStateException("Invalid PNG size for " + p + ": "
                        + (im == null ? "null" : im.getWidth() + "x" + im.getHeight()));
            }
        }

        // 2. Verify every generated JSON has balanced delimiters and every golem_logix:block/... and item/... ref exists
        Pattern blockTexRef = Pattern.compile("\"golem_logix:block/([a-z0-9_]+)\"");
        Pattern itemModelRef = Pattern.compile("\"golem_logix:item/([a-z0-9_]+)\"");

        for (Path jp : GENERATED_JSONS) {
            String s = Files.readString(jp, StandardCharsets.UTF_8);
            checkJsonBalanced(jp, s);

            boolean isModelFile = jp.toString().replace('\\', '/').contains("/models/");
            boolean isBlockstate = jp.toString().replace('\\', '/').contains("/blockstates/");
            boolean isClientItem = jp.toString().replace('\\', '/').contains("/items/");

            if (isBlockstate) {
                Matcher m = blockTexRef.matcher(s);
                while (m.find()) {
                    Path ref = BLOCK_MODEL_DIR.resolve(m.group(1) + ".json");
                    if (!Files.exists(ref)) {
                        throw new IllegalStateException("Broken blockstate model ref in " + jp + " -> " + ref);
                    }
                }
            } else if (isClientItem) {
                Matcher m = itemModelRef.matcher(s);
                while (m.find()) {
                    Path ref = ITEM_MODEL_DIR.resolve(m.group(1) + ".json");
                    if (!Files.exists(ref)) {
                        throw new IllegalStateException("Broken items/*.json ref in " + jp + " -> " + ref);
                    }
                }
            } else if (isModelFile) {
                // Distinguish "parent" (model ref) from texture values (png ref)
                for (String line : s.split("\n")) {
                    Matcher m = blockTexRef.matcher(line);
                    while (m.find()) {
                        String refName = m.group(1);
                        if (line.contains("\"parent\"")) {
                            Path ref = BLOCK_MODEL_DIR.resolve(refName + ".json");
                            if (!Files.exists(ref)) {
                                throw new IllegalStateException("Broken parent model ref in " + jp + " -> " + ref);
                            }
                        } else {
                            Path ref = TEX_DIR.resolve(refName + ".png");
                            if (!Files.exists(ref)) {
                                throw new IllegalStateException("Broken texture ref in " + jp + " -> " + ref);
                            }
                        }
                    }
                }
            }
        }
    }

    static void checkJsonBalanced(Path path, String s) {
        int braces = 0, brackets = 0;
        boolean inStr = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                inStr = !inStr;
            } else if (!inStr) {
                if (c == '{') braces++;
                else if (c == '}') braces--;
                else if (c == '[') brackets++;
                else if (c == ']') brackets--;
                if (braces < 0 || brackets < 0) {
                    throw new IllegalStateException("Unbalanced JSON in " + path);
                }
            }
        }
        if (inStr || braces != 0 || brackets != 0) {
            throw new IllegalStateException("Unbalanced JSON in " + path + " (braces=" + braces + ", brackets=" + brackets + ")");
        }
    }
}
