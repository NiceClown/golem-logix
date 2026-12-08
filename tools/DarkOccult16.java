import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared 16x16 Dark Occult-Victorian Art Bible procedural pixel-painting library for Golem Logix.
 * All palettes match tools/Paint.java's dark occult-victorian mood on a strict, crisp 16x16 pixel grid
 * (top-left light, 1px bevels, deliberate 2x1/2x2 shading clusters, zero muddy anti-aliasing).
 */
public final class DarkOccult16 {
    // ------------------------------------------------------------------ Dark Occult-Victorian Ramps (dark -> light)
    public static final int[] CAST_IRON        = {0x1E2229, 0x2D333D, 0x3E4654, 0x525B6C, 0x677286, 0x7E8BA2, 0x99A7BF};
    public static final int[] SLATE            = {0x282625, 0x3B3836, 0x4F4B48, 0x635E5A, 0x79736E, 0x918A84, 0xABA39C};
    public static final int[] BRONZE           = {0x22120A, 0x3B1F11, 0x58301A, 0x774425, 0x975A31, 0xB77543, 0xD6945E};
    public static final int[] AGED_BRASS       = {0x261807, 0x452D0F, 0x664518, 0x875E23, 0xA87931, 0xC69747, 0xE1B96A};
    public static final int[] DARK_COPPER      = {0x2A1108, 0x4D2212, 0x70341C, 0x934A27, 0xB56235, 0xD37D4C, 0xEC9D6C};
    public static final int[] EXPOSED_COPPER   = {0x38221C, 0x52342B, 0x6E493D, 0x8A5F50, 0xA37767, 0xBC9080};
    public static final int[] WEATHERED_COPPER = {0x263E36, 0x37594D, 0x4B7767, 0x619481, 0x79B09B, 0x94C9B5};
    public static final int[] OXIDIZED_COPPER  = {0x1D3935, 0x2A544E, 0x39736A, 0x4B9287, 0x61B2A4, 0x7CCFC1};
    public static final int[] DARK_WALNUT      = {0x24150B, 0x382213, 0x4E311C, 0x664127, 0x7E5333, 0x976641};
    public static final int[] CRYO_CYAN        = {0x062426, 0x0D4547, 0x136F70, 0x20A8A6, 0x45D6D2, 0x96F2EE, 0xE2FFFE};
    public static final int[] OCCULT_VIOLET    = {0x160B30, 0x2C1A5C, 0x4A2E9A, 0x7050D8, 0x9E80F8, 0xC8B4FF, 0xF2ECFF};
    public static final int[] CRIMSON_WAX      = {0x2E0606, 0x540D0D, 0x7E1515, 0xAA2020, 0xD43232, 0xF45858};
    public static final int[] CREAM_PAPER      = {0x52472C, 0x736542, 0x98885C, 0xBBA978, 0xDAC99A, 0xF0E3BE};

    // Secondary accents matching the dark occult mood
    public static final int[] FROST_SNOW       = {0x7B96A8, 0x9BB7C9, 0xBDDAE8, 0xDDF0FA, 0xF2FBFF};
    public static final int[] CARVED_PUMPKIN   = {0x381706, 0x5E280B, 0x8A3E12, 0xB0561A, 0xCF7429};
    public static final int[] MOSS_VINE        = {0x142612, 0x223E1E, 0x335B2B, 0x487A3B, 0x649C50};
    public static final int[] LIVINGROCK       = {0x4A4842, 0x66635B, 0x848076, 0xA39E93, 0xC2BDB0, 0xDDD9CD};

    public static final Path BLOCK_TEX_DIR = Path.of("src/main/resources/assets/golem_logix/textures/block");
    public static final Path ITEM_TEX_DIR  = Path.of("src/main/resources/assets/golem_logix/textures/item");

    private DarkOccult16() {
    }

    // ------------------------------------------------------------------ Canvas & Pixel Primitives

    public static BufferedImage img() {
        return new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
    }

    public static BufferedImage img(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    public static int op(int rgb) {
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }

    public static int argb(int alpha, int rgb) {
        return ((Math.max(0, Math.min(255, alpha))) << 24) | (rgb & 0x00FFFFFF);
    }

    public static void px(BufferedImage im, int x, int y, int rgb) {
        if (x >= 0 && x < im.getWidth() && y >= 0 && y < im.getHeight()) {
            im.setRGB(x, y, op(rgb));
        }
    }

    /** Sets a pixel with an explicit packed 0xAARRGGBB color (alpha preserved directly). */
    public static void pxAlpha(BufferedImage im, int x, int y, int argbColor) {
        if (x >= 0 && x < im.getWidth() && y >= 0 && y < im.getHeight()) {
            im.setRGB(x, y, argbColor);
        }
    }

    /** Sets a pixel with an explicit 0..255 alpha and 24-bit RGB color. */
    public static void pxAlpha(BufferedImage im, int x, int y, int rgb, int alpha) {
        pxAlpha(im, x, y, argb(alpha, rgb));
    }

    /** Alpha-composites a 24-bit RGB color with alpha (0..255) over the existing pixel. */
    public static void blendPx(BufferedImage im, int x, int y, int rgb, int alpha) {
        if (x < 0 || x >= im.getWidth() || y < 0 || y >= im.getHeight() || alpha <= 0) {
            return;
        }
        if (alpha >= 255) {
            px(im, x, y, rgb);
            return;
        }
        int dst = im.getRGB(x, y);
        int da = (dst >>> 24) & 0xFF;
        if (da == 0) {
            im.setRGB(x, y, argb(alpha, rgb));
            return;
        }
        int sr = (rgb >> 16) & 0xFF, sg = (rgb >> 8) & 0xFF, sb = rgb & 0xFF;
        int dr = (dst >> 16) & 0xFF, dg = (dst >> 8) & 0xFF, db = dst & 0xFF;
        int inv = 255 - alpha;
        int outA = Math.min(255, alpha + (da * inv) / 255);
        int r = (sr * alpha + dr * inv) / 255;
        int g = (sg * alpha + dg * inv) / 255;
        int b = (sb * alpha + db * inv) / 255;
        im.setRGB(x, y, (outA << 24) | (r << 16) | (g << 8) | b);
    }

    public static void rect(BufferedImage im, int x0, int y0, int x1, int y1, int rgb) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                px(im, x, y, rgb);
            }
        }
    }

    public static void rectAlpha(BufferedImage im, int x0, int y0, int x1, int y1, int rgb, int alpha) {
        int c = argb(alpha, rgb);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                pxAlpha(im, x, y, c);
            }
        }
    }

    public static void hline(BufferedImage im, int x0, int x1, int y, int rgb) {
        for (int x = x0; x <= x1; x++) {
            px(im, x, y, rgb);
        }
    }

    public static void vline(BufferedImage im, int x, int y0, int y1, int rgb) {
        for (int y = y0; y <= y1; y++) {
            px(im, x, y, rgb);
        }
    }

    /** 1px solid rectangular outline. */
    public static void frame(BufferedImage im, int x0, int y0, int x1, int y1, int rgb) {
        hline(im, x0, x1, y0, rgb);
        hline(im, x0, x1, y1, rgb);
        vline(im, x0, y0, y1, rgb);
        vline(im, x1, y0, y1, rgb);
    }

    /** 1px top-left lit / bottom-right shaded beveled frame. */
    public static void frame(BufferedImage im, int x0, int y0, int x1, int y1, int hi, int lo) {
        hline(im, x0, x1, y0, hi);
        vline(im, x0, y0, y1, hi);
        hline(im, x0, x1, y1, lo);
        vline(im, x1, y0, y1, lo);
    }

    /** Draws four corner rivets inset by 1px inside (x0..x1, y0..y1). */
    public static void rivets(BufferedImage im, int x0, int y0, int x1, int y1, int[] ramp) {
        int hi = ramp[Math.min(ramp.length - 1, 5)];
        int lo = ramp[Math.min(ramp.length - 1, 1)];
        int[][] corners = {{x0 + 1, y0 + 1}, {x1 - 1, y0 + 1}, {x0 + 1, y1 - 1}, {x1 - 1, y1 - 1}};
        for (int[] c : corners) {
            px(im, c[0], c[1], lo);
            if (c[1] - 1 >= y0) {
                px(im, c[0], c[1] - 1, hi);
            }
        }
    }

    // ------------------------------------------------------------------ Procedural 16x16 Materials

    /**
     * Full 16x16 dark occult-victorian metal plate: top-left bevel, subtle 2x2 Jappa cluster shading,
     * optional cut-plate cross seam or recessed corner bolts.
     */
    public static BufferedImage bevelPlate(int[] ramp, boolean cutGrid) {
        BufferedImage im = img();
        bevelPlate(im, 0, 0, 15, 15, ramp, !cutGrid);
        if (cutGrid) {
            int dark = ramp[Math.min(ramp.length - 1, 1)];
            int hi = ramp[Math.min(ramp.length - 1, 4)];
            int spec = ramp[Math.min(ramp.length - 1, 5)];
            for (int i = 1; i < 15; i++) {
                px(im, i, 7, dark);
                px(im, i, 8, hi);
                px(im, 7, i, dark);
                px(im, 8, i, hi);
            }
            px(im, 8, 8, spec);
            px(im, 7, 7, ramp[0]);
        }
        return im;
    }

    /** Paints a beveled metal plate onto an arbitrary sub-rectangle of an existing image. */
    public static void bevelPlate(BufferedImage im, int x0, int y0, int x1, int y1, int[] ramp, boolean cornerRivets) {
        int max = ramp.length - 1;
        int w = Math.max(1, x1 - x0);
        int h = Math.max(1, y1 - y0);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int relX = x - x0;
                int relY = y - y0;
                int diag = ((w + h) - (relX + relY)) * 3 / Math.max(1, w + h); // 0..3 top-left brighter
                int idx = Math.max(1, Math.min(max - 2, 1 + diag));
                if (((relX / 2 + relY / 2) & 1) == 0 && idx > 1) {
                    idx--;
                }
                px(im, x, y, ramp[idx]);
            }
        }
        // Crisp 1px outer bevel
        int hi = ramp[Math.min(max, max - 1)];
        int lo = ramp[Math.min(max, 1)];
        int cornerHi = ramp[max];
        int cornerLo = ramp[0];
        frame(im, x0, y0, x1, y1, hi, lo);
        px(im, x0, y0, cornerHi);
        if (x0 + 1 <= x1) px(im, x0 + 1, y0, cornerHi);
        if (y0 + 1 <= y1) px(im, x0, y0 + 1, cornerHi);
        px(im, x1, y1, cornerLo);

        if (cornerRivets && (x1 - x0) >= 6 && (y1 - y0) >= 6) {
            int[][] bolts = {{x0 + 2, y0 + 2}, {x1 - 2, y0 + 2}, {x0 + 2, y1 - 2}, {x1 - 2, y1 - 2}};
            for (int[] c : bolts) {
                px(im, c[0], c[1], ramp[0]);
                px(im, c[0], c[1] - 1, ramp[Math.min(max, max - 2)]);
            }
        }
    }

    /** Rich dark walnut wood planks (4 horizontal 4px planks with staggered vertical joints & knots). */
    public static BufferedImage walnutPlanks() {
        return walnutPlanks(DARK_WALNUT);
    }

    public static BufferedImage walnutPlanks(int[] r) {
        BufferedImage im = img();
        int max = r.length - 1;
        for (int band = 0; band < 4; band++) {
            int y0 = band * 4;
            rect(im, 0, y0, 15, y0, r[Math.min(max, 4)]);
            rect(im, 0, y0 + 1, 15, y0 + 2, r[Math.min(max, 3)]);
            rect(im, 0, y0 + 3, 15, y0 + 3, r[0]);
            // Subtle grain modulation
            for (int x = 0; x < 16; x++) {
                if (((x + band * 3) % 5) == 0) {
                    px(im, x, y0 + 1, r[Math.min(max, 2)]);
                }
                if (((x + band * 7) % 6) == 0) {
                    px(im, x, y0 + 2, r[Math.min(max, 4)]);
                }
            }
            int knot = (band * 5 + 3) & 15;
            px(im, knot, y0 + 1, r[1]);
            px(im, (knot + 1) & 15, y0 + 1, r[1]);
            px(im, (knot + 7) & 15, y0 + 2, r[Math.min(max, 4)]);
            // Vertical plank joint
            int jx = (band % 2 == 0) ? 7 : 13;
            px(im, jx, y0, r[0]);
            px(im, jx, y0 + 1, r[0]);
            px(im, jx, y0 + 2, r[0]);
            px(im, (jx + 1) & 15, y0 + 1, r[Math.min(max, 4)]);
        }
        return im;
    }

    /**
     * Deep cryogenic frost glass / cryo-crystal surface matching Paint.java's CYAN ramp.
     * When {@code glow} is true, renders an energized luminescent cryo-cyan core with crisp specular facets.
     */
    public static BufferedImage frostedGlass16(boolean glow) {
        return frostedGlass16(CRYO_CYAN, glow);
    }

    public static BufferedImage frostedGlass16(int[] r, boolean glow) {
        BufferedImage im = img();
        int max = r.length - 1;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int cluster = ((x / 2) + (y / 2)) % 3;
                int idx = glow ? (3 + cluster) : (1 + cluster);
                px(im, x, y, r[Math.min(max, idx)]);
            }
        }
        // Dark frost border with bright top-left crystalline rim
        frame(im, 0, 0, 15, 15, r[Math.min(max, glow ? 5 : 4)], r[glow ? 1 : 0]);
        // Crisp 1px crystalline diagonal glints
        px(im, 2, 2, r[max]);
        px(im, 3, 2, r[Math.min(max, 5)]);
        px(im, 2, 3, r[Math.min(max, 5)]);
        px(im, 4, 4, r[Math.min(max, glow ? 6 : 4)]);
        px(im, 10, 9, r[Math.min(max, glow ? 6 : 5)]);
        px(im, 11, 10, r[Math.min(max, glow ? 5 : 4)]);
        return im;
    }

    // ------------------------------------------------------------------ Occult Motifs (Runes & Clockwork Gears)

    private static final String[][] RUNES_5X5 = {
            // 0: Ansuz / Cryo sigil
            {
                    "..#..",
                    ".#.#.",
                    "#.#.#",
                    ".#.#.",
                    "..#.."
            },
            // 1: Algiz / Atlas trident
            {
                    "#.#.#",
                    ".###.",
                    "..#..",
                    "..#..",
                    ".###."
            },
            // 2: Othala / Occult diamond-legs
            {
                    "..#..",
                    ".#.#.",
                    "..#..",
                    ".#.#.",
                    "#...#"
            },
            // 3: Dagaz / Hourglass bindrune
            {
                    "#...#",
                    "##.##",
                    "#.#.#",
                    "##.##",
                    "#...#"
            },
            // 4: Ingwaz / Flux lozenge
            {
                    ".###.",
                    "#...#",
                    "#.#.#",
                    "#...#",
                    ".###."
            }
    };

    /**
     * Paints a crisp 5x5 occult rune glyph at top-left (x, y) using {@code ramp}
     * (dark etched backing shifted +1y, bright emissive strokes, white-hot center pixel).
     */
    public static void runeGlyph(BufferedImage im, int x, int y, int variant, int[] ramp) {
        String[] glyph = RUNES_5X5[Math.floorMod(variant, RUNES_5X5.length)];
        int max = ramp.length - 1;
        int shadow = ramp[0];
        int mid = ramp[Math.min(max, max - 2)];
        int bright = ramp[Math.min(max, max - 1)];
        int core = ramp[max];
        // Etched shadow
        for (int gy = 0; gy < 5; gy++) {
            for (int gx = 0; gx < 5; gx++) {
                if (glyph[gy].charAt(gx) == '#') {
                    px(im, x + gx, y + gy + 1, shadow);
                }
            }
        }
        // Emissive rune strokes
        for (int gy = 0; gy < 5; gy++) {
            for (int gx = 0; gx < 5; gx++) {
                if (glyph[gy].charAt(gx) == '#') {
                    boolean center = (gx == 2 && gy == 2);
                    boolean upperLeft = (gx + gy <= 3);
                    px(im, x + gx, y + gy, center ? core : (upperLeft ? bright : mid));
                }
            }
        }
    }

    /**
     * Paints a crisp clockwork cog/gear centered at (cx, cy) with outer radius r (typically 2..5 on a 16x16 canvas).
     */
    public static void gearIcon(BufferedImage im, int cx, int cy, int r, int[] ramp) {
        int max = ramp.length - 1;
        int rim = Math.max(1, r - 1);
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int d2 = dx * dx + dy * dy;
                boolean tooth = (Math.abs(dx) == r && dy == 0)
                        || (Math.abs(dy) == r && dx == 0)
                        || (r >= 3 && Math.abs(dx) == r - 1 && Math.abs(dy) == r - 1);
                boolean ring = d2 <= rim * rim && d2 >= 1;
                if (tooth || ring) {
                    int idx;
                    if (dx + dy < 0) {
                        idx = Math.min(max, max - 1);
                    } else if (dx + dy == 0) {
                        idx = Math.min(max, max - 2);
                    } else {
                        idx = Math.min(max, 2);
                    }
                    px(im, cx + dx, cy + dy, ramp[idx]);
                }
            }
        }
        // Dark axle bore
        px(im, cx, cy, ramp[0]);
        if (r >= 4) {
            px(im, cx - 1, cy - 1, ramp[1]);
        }
    }

    // ------------------------------------------------------------------ Save Helpers

    public static void saveBlock(String name, BufferedImage im) throws IOException {
        Files.createDirectories(BLOCK_TEX_DIR);
        String file = name.endsWith(".png") ? name : name + ".png";
        ImageIO.write(im, "PNG", BLOCK_TEX_DIR.resolve(file).toFile());
    }

    public static void saveItem(String name, BufferedImage im) throws IOException {
        Files.createDirectories(ITEM_TEX_DIR);
        String file = name.endsWith(".png") ? name : name + ".png";
        ImageIO.write(im, "PNG", ITEM_TEX_DIR.resolve(file).toFile());
    }

    public static void saveBlockMcmeta(String name, int frametime, boolean interpolate) throws IOException {
        Files.createDirectories(BLOCK_TEX_DIR);
        String file = name.endsWith(".png") ? name + ".mcmeta" : name + ".png.mcmeta";
        String json = "{\"animation\":{\"frametime\":" + frametime + ",\"interpolate\":" + interpolate + "}}\n";
        Files.writeString(BLOCK_TEX_DIR.resolve(file), json, StandardCharsets.UTF_8);
    }
}
