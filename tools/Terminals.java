import java.util.ArrayList;
import java.util.List;

/**
 * Three "cabinet" network devices: the Analog terminal (a CRT, green phosphor), the Crafting terminal (an amber screen, a crafting table)
 * and the Punch Card Encoder (nixie tubes, paper tape, a card magazine). The front is the screen that
 * {@code TerminalRenderer} draws over (a 7x7 unit window exactly in the middle); each has its own sides, back and roof, so that on approach
 * you can tell which block it is: the CRT has a picture tube sticking out at the back, the encoder a card magazine on top, the crafting terminal a work plate.
 * All textures are 64x64 (4 texels per unit), the models face NORTH, the block state rotates them.
 */
final class Terminals {
    static final int K = Forge2.K;
    static final int[] BRASS = Paint.BRASS, BRONZE = Paint.BRONZE, IRON = Paint.IRON, SLATE = Paint.SLATE_IRON,
            CYAN = Paint.CYAN, VIOLET = Paint.VIOLET, FROST = Paint.FROST, COPPER = Paint.COPPER, CREAM = Paint.CREAM;
    static final int[] COPPER_W = Atlant.COPPER, PATINA = Atlant.PATINA;
    static final int[] GREEN = {0x03180a, 0x07301a, 0x0f5a2c, 0x1c9448, 0x3cd070, 0x8cf4a4, 0xe0ffe8};
    static final int[] AMBER = {0x261304, 0x4a2608, 0x80420c, 0xc26a14, 0xf09a2c, 0xffc860, 0xfff0c8};

    static int at(int[] r, double i) {
        return Paint.at(r, i);
    }

    static int rgb(int c) {
        return Paint.rgb(c);
    }

    static int argb(int a, int c) {
        return Paint.argb(a, c);
    }

    // ------------------------------------------------------------------------------------------ details
    /** The base of any 16x16 panel: a dark iron frame and a bronze plate with grain and rivets in the corners. */
    static Paint plate(long seed, int[] ramp, double mid) {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.3, 1);
        p.slab(1.0, 1.0, 15.0, 15.0, ramp, mid, 1);
        p.streaks(1.2, 1.2, 14.8, 14.8, 0.08, seed, true);
        p.grain(1.0, 1.0, 15.0, 15.0, 0.05, seed + 1);
        for (double[] c : new double[][]{{2.0, 2.0}, {14.0, 2.0}, {2.0, 14.0}, {14.0, 14.0}}) {
            p.rivet(c[0], c[1], 0.38, BRASS);
        }
        return p;
    }

    /** A vent grate: dark slots with a light edge under each. */
    static void vent(Paint p, double x0, double y0, double x1, double y1, int slots) {
        p.slab(x0 - 0.3, y0 - 0.3, x1 + 0.3, y1 + 0.3, IRON, 1.3, 1);
        double step = (y1 - y0) / slots;
        for (int i = 0; i < slots; i++) {
            double y = y0 + i * step;
            p.rect(x0, y + 0.1, x1, y + step * 0.62, rgb(0x050607));
            p.rect(x0, y + step * 0.62, x1, y + step * 0.82, at(IRON, 3.4));
        }
    }

    static void knob(Paint p, double cx, double cy, double r, double tick) {
        p.disc(cx, cy, r + 0.22, at(IRON, 0.2));
        p.sphere(cx, cy, r, BRASS, 0.3, 1.0);
        p.line(cx, cy, cx + Math.cos(tick) * r * 0.85, cy + Math.sin(tick) * r * 0.85, Math.max(0.25, r * 0.24), at(IRON, 0.2));
    }

    static void led(Paint p, double cx, double cy, int[] ramp, double bright) {
        p.disc(cx, cy, 0.5, at(IRON, 0.2));
        p.disc(cx, cy, 0.36, at(ramp, bright));
        p.glowRect(cx - 0.1, cy - 0.1, cx + 0.1, cy + 0.1, 0.5, at(ramp, bright), 70);
    }

    /** A toggle lever. */
    static void toggle(Paint p, double cx, double cy, boolean up) {
        p.slab(cx - 0.55, cy - 0.8, cx + 0.55, cy + 0.8, IRON, 1.0, 1);
        p.line(cx, cy, cx, cy + (up ? -1.0 : 1.0), 0.3, at(BRASS, 4.0));
        p.sphere(cx, cy + (up ? -1.0 : 1.0), 0.32, BRASS, 0.4, 1.0);
    }

    /** A brass plate with a rune. */
    static void tag(Paint p, double x, double y, double w, double h, int glyph, int[] glow) {
        p.slab(x, y, x + w, y + h, BRASS, 3.0, 1);
        p.rect(x + 0.35, y + 0.35, x + w - 0.35, y + h - 0.35, rgb(0x0a0c10));
        p.glowRect(x + 0.4, y + 0.4, x + w - 0.4, y + h - 0.4, 0.4, at(glow, 3.2), 55);
        p.rune(x + w / 2 - h * 0.18, y + h * 0.17, h * 0.66, glyph, at(glow, 5.4), 0);
    }

    static final String[] DIGITS = {"111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
            "111100111001111", "111100111101111", "111001001010010", "111101111101111", "111101111001111"};

    /** A nixie tube digit (a 3x5 font, a cell of cell units). */
    static void digit(Paint p, double x, double y, int d, double cell, int core, int halo) {
        String g = DIGITS[d];
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 3; c++) {
                if (g.charAt(r * 3 + c) == '1') {
                    p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, core);
                }
            }
        }
        p.glowRect(x, y, x + 3 * cell, y + 5 * cell, cell * 1.2, halo, 60);
    }

    // ------------------------------------------------------------------------------- analog terminal (Mine Hoist Storage Access)
    /** Deepslate-iron framed panel variant used for upgraded Crafting Terminal (preserves {@link #plate} for Pattern Encoder). */
    static Paint slatePlate(long seed, int[] ramp, double mid) {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, SLATE, 1.9, 1);
        p.slab(1.0, 1.0, 15.0, 15.0, ramp, mid, 1);
        p.streaks(1.2, 1.2, 14.8, 14.8, 0.08, seed, true);
        p.grain(1.0, 1.0, 15.0, 15.0, 0.05, seed + 1);
        for (double[] c : new double[][]{{2.0, 2.0}, {14.0, 2.0}, {2.0, 14.0}, {14.0, 14.0}}) {
            p.rivet(c[0], c[1], 0.38, BRASS);
        }
        return p;
    }

    static void slateVent(Paint p, double x0, double y0, double x1, double y1, int slots) {
        p.slab(x0 - 0.3, y0 - 0.3, x1 + 0.3, y1 + 0.3, SLATE, 1.6, 1);
        double step = (y1 - y0) / slots;
        for (int i = 0; i < slots; i++) {
            double y = y0 + i * step;
            p.rect(x0, y + 0.1, x1, y + step * 0.62, rgb(0x090b0f));
            p.rect(x0, y + step * 0.62, x1, y + step * 0.82, at(SLATE, 4.0));
        }
    }

    static Paint termIron() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, SLATE, 2.6, 1);
        p.grain(0, 0, 16, 16, 0.06, 651);
        p.frame(0, 0, 16, 16, 0.5, rgb(SLATE[1]));
        p.frame(1.5, 1.5, 14.5, 14.5, 0.5, rgb(SLATE[4]));
        for (double[] r : new double[][]{{1.5, 1.5}, {13.5, 1.5}, {1.5, 13.5}, {13.5, 13.5}}) {
            p.rect(r[0], r[1], r[0] + 1.0, r[1] + 1.0, rgb(SLATE[0]));
            p.rect(r[0], r[1], r[0] + 0.5, r[1] + 0.5, rgb(SLATE[5]));
        }
        return p;
    }

    static Paint termCopper() {
        Paint p = new Paint(16, 16, K);
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double n = Atlant.hash(i / 2, j / 2, 653) * 0.45 + Atlant.noise(i, j, 10, 654) * 0.55;
                p.px(i, j, rgb(COPPER_W[Math.max(0, Math.min(4, (int) Math.round(n * 4)))]));
            }
        }
        p.frame(0, 0, 16, 16, 0.5, rgb(COPPER_W[0]));
        p.rect(0.5, 0.5, 15.5, 1.0, rgb(COPPER_W[5]));
        p.rect(0.5, 7.5, 15.5, 8.0, rgb(COPPER_W[0]));
        p.rect(0.5, 8.0, 15.5, 8.5, rgb(COPPER_W[4]));
        for (double[] r : new double[][]{{1.5, 1.5}, {13.5, 1.5}, {1.5, 13.5}, {13.5, 13.5}}) {
            p.rect(r[0], r[1], r[0] + 1.0, r[1] + 1.0, rgb(COPPER_W[0]));
            p.rect(r[0], r[1], r[0] + 0.5, r[1] + 0.5, rgb(COPPER_W[5]));
        }
        p.px(2, 3, rgb(PATINA[0]));
        p.px(p.w - 3, p.h - 4, rgb(PATINA[1]));
        return p;
    }

    static Paint termBrass() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 2.8, 1);
        p.streaks(0.5, 0.5, 15.5, 15.5, 0.06, 655, true);
        p.frame(0, 0, 16, 16, 0.5, rgb(BRASS[2]));
        return p;
    }

    static Paint termWalnut() {
        Paint p = new Paint(16, 16, K);
        int[] tones = {0x321f12, 0x3e2716, 0x4b301b, 0x583a21, 0x674629};
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double v = (j + 0.5) / K;
                int plank = (int) (v / 4);
                double t = Atlant.hash(plank, i / 5, 657) * 0.5 + Atlant.noise(i, j, 6, 658) * 0.5;
                p.px(i, j, rgb(tones[(int) Math.min(4, t * 5)]));
            }
        }
        for (double y = 4; y < 16; y += 4) {
            p.rect(0, y - 0.5, 16, y, rgb(0x22140b));
        }
        return p;
    }

    static Paint termLed(boolean green) {
        int[] ramp = green ? GREEN : AMBER;
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, SLATE, 1.5, 1);
        p.glowRect(3.0, 3.0, 13.0, 13.0, 1.0, at(ramp, 4.6), 210);
        p.rect(4.0, 4.0, 12.0, 12.0, at(ramp, 5.4));
        p.rect(5.0, 5.0, 8.4, 8.4, at(ramp, 6.0));
        return p;
    }

    static Paint craftBadge() {
        Paint p = new Paint(16, 8, K);
        p.slab(0, 0, 16, 8, BRASS, 2.8, 1);
        p.frame(0, 0, 16, 8, 0.5, rgb(BRONZE[1]));
        p.rect(2.0, 1.2, 14.0, 6.8, rgb(SLATE[0]));
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                double x0 = 3.2 + c * 3.4, y0 = 1.6 + r * 1.75;
                p.rect(x0, y0, x0 + 2.6, y0 + 1.35, at(AMBER, 4.2));
            }
        }
        return p;
    }

    /** Warm riveted copper framing for the Mine Hoist, with patina flecks and restrained corner hoarfrost. */
    static Paint hoistCopper() {
        Paint p = new Paint(16, 16, K);
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double n = Atlant.hash(i / 2, j / 2, 661) * 0.45 + Atlant.noise(i, j, 9, 662) * 0.55;
                p.px(i, j, rgb(COPPER_W[Math.max(1, Math.min(6, (int) Math.round(n * 5) + 1))]));
            }
        }
        p.frame(0, 0, 16, 16, 0.5, rgb(COPPER_W[0]));
        p.rect(0.5, 0.5, 15.5, 1.0, rgb(COPPER_W[7]));
        p.rect(0.5, 7.5, 15.5, 8.0, rgb(COPPER_W[1]));
        p.rect(0.5, 8.0, 15.5, 8.5, rgb(COPPER_W[5]));
        for (double[] r : new double[][]{{2.0, 2.0}, {8.0, 2.0}, {14.0, 2.0}, {2.0, 14.0}, {8.0, 14.0}, {14.0, 14.0}}) {
            p.rivet(r[0], r[1], 0.45, COPPER);
        }
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                if (Atlant.hash(i / 2, j / 2, 663) > 0.92) {
                    p.px(i, j, rgb(PATINA[1 + (int) (Atlant.hash(i, j, 664) * 4)]));
                }
            }
        }
        // Restrained pale-blue hoarfrost tucked strictly at corners & upper seam
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double u = (i + 0.5) / p.k, v = (j + 0.5) / p.k;
                double d = Math.min(Math.min(Math.hypot(u, v), Math.hypot(16 - u, v)),
                        Math.min(Math.hypot(u, 16 - v), Math.hypot(16 - u, 16 - v)));
                if (d < 1.8 && Atlant.hash(i, j, 665) < 0.52) {
                    p.px(i, j, rgb(FROST[d < 0.9 ? 6 : 4]));
                }
            }
        }
        p.frostLine(0.5, 15.5, 0.0, 0.55, 666);
        return p;
    }

    /** Rich dark walnut planking for hoist roof, panels, crate, operator deck, and unloading ramp. */
    static Paint hoistWalnut() {
        Paint p = new Paint(16, 16, K);
        int[] tones = {0x2b190d, 0x372112, 0x432a17, 0x51341d, 0x5e3e24};
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double v = (j + 0.5) / K;
                int plank = (int) (v / 4);
                double t = Atlant.hash(plank, i / 4, 667) * 0.55 + Atlant.noise(i, j, 5, 668) * 0.45;
                p.px(i, j, rgb(tones[(int) Math.min(4, t * 5)]));
            }
        }
        for (double y = 4; y < 16; y += 4) {
            p.rect(0, y - 0.5, 16, y, rgb(0x1b0f07));
        }
        p.frame(0, 0, 16, 16, 0.35, rgb(0x1f1108));
        return p;
    }

    /** Clean unfrosted borderless warm copper for thin BER moving parts (cage struts, winch flanges). */
    static Paint hoistCopperClean() {
        Paint p = new Paint(16, 16, K);
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double n = Atlant.hash(i / 2, j / 2, 661) * 0.45 + Atlant.noise(i, j, 9, 662) * 0.55;
                p.px(i, j, rgb(COPPER_W[Math.max(2, Math.min(6, (int) Math.round(n * 4) + 2))]));
            }
        }
        return p;
    }

    /** Warm golden brass for corner caps, guide rails, pulley, winch gear, console trim, and cross medallion. */
    static Paint hoistBrass() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 3.1, 1);
        p.streaks(0.5, 0.5, 15.5, 15.5, 0.07, 671, true);
        p.frame(0, 0, 16, 16, 0.5, rgb(BRASS[1]));
        p.rect(0.5, 0.5, 15.5, 1.0, rgb(BRASS[5]));
        for (double[] r : new double[][]{{2.0, 2.0}, {14.0, 2.0}, {2.0, 14.0}, {14.0, 14.0}}) {
            p.rivet(r[0], r[1], 0.35, BRASS);
        }
        // Restrained corner frost accent (keeps >=80% brass warm & unmistakable)
        for (int j = 0; j < p.h; j++) {
            for (int i = 0; i < p.w; i++) {
                double u = (i + 0.5) / p.k, v = (j + 0.5) / p.k;
                double d = Math.min(Math.min(Math.hypot(u, v), Math.hypot(16 - u, v)),
                        Math.min(Math.hypot(u, 16 - v), Math.hypot(16 - u, 16 - v)));
                if (d < 1.25 && Atlant.hash(i, j, 672) < 0.45) {
                    p.px(i, j, rgb(FROST[d < 0.65 ? 6 : 5]));
                }
            }
        }
        return p;
    }

    /** Clean unfrosted borderless golden brass for BER gears, pulleys, dials, hammer, and lever. */
    static Paint hoistBrassClean() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 3.2, 1);
        p.streaks(0.5, 0.5, 15.5, 15.5, 0.06, 671, true);
        return p;
    }

    /** Deep cast iron for hoist shaft interior ribs, axle mounts, and recessed console display wells. */
    static Paint hoistIron() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.8, 1);
        p.grain(0, 0, 16, 16, 0.06, 673);
        for (double x = 4; x < 16; x += 4) {
            p.rect(x - 0.3, 0, x, 16, rgb(IRON[1]));
            p.rect(x, 0, x + 0.3, 16, rgb(IRON[3]));
        }
        p.frame(0, 0, 16, 16, 0.5, rgb(IRON[1]));
        return p;
    }

    /** Pale-blue pixel-art icicle facets. */
    static Paint hoistIcicle() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, FROST, 3.6, 1);
        p.grain(0, 0, 16, 16, 0.06, 674);
        p.rect(0, 0, 6, 16, at(FROST, 5.4));
        p.rect(11, 0, 16, 16, at(FROST, 2.4));
        return p;
    }

    /** Animated frosted-glass Cryo-Source conduit tube filled with swirling cyan + amethyst-violet energy. */
    static Paint hoistCryoTube() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, FROST, 2.0, 1);
        p.rect(1.0, 0, 15.0, 16, rgb(0x101c2a));
        p.animFrames = 24;
        p.frameTime = 2;
        p.interpolate = false;
        p.animate(1.0, 0.0, 15.0, 16.0, (q, t) -> {
            for (int j = 0; j < q.h; j++) {
                double v = (j + 0.5) / q.k;
                for (int i = (int) (1.0 * q.k); i < (int) (15.0 * q.k); i++) {
                    double u = (i + 0.5) / q.k;
                    double swirlA = Math.sin((v * 0.55 + t * 2.0 * Math.PI) + u * 0.45);
                    double swirlB = Math.cos((v * 0.55 - t * 2.0 * Math.PI) * 1.1 - u * 0.5);
                    int col;
                    if (swirlA > 0.25) {
                        col = Paint.ramp(CYAN, 0.55 + 0.42 * swirlA);
                    } else if (swirlB > 0.2) {
                        col = Paint.ramp(VIOLET, 0.5 + 0.45 * swirlB);
                    } else {
                        col = Paint.mix(rgb(0x0b2234), at(FROST, 2.8), 0.25);
                    }
                    if (u < 2.3) {
                        col = Paint.mix(col, at(FROST, 5.8), 0.55);
                    } else if (u > 13.7) {
                        col = Paint.mix(col, at(FROST, 4.4), 0.4);
                    }
                    q.px(i, j, col);
                }
            }
        });
        return p;
    }

    /** Dark walnut hoist back panel: riveted iron winch inspection hatch & brass service plaque. */
    static Paint hoistBackPanel() {
        Paint p = hoistWalnut();
        p.slab(1.2, 1.6, 2.3, 14.4, IRON, 1.5, 1);
        p.slab(13.7, 1.6, 14.8, 14.4, IRON, 1.5, 1);
        p.slab(3.6, 2.8, 12.4, 13.0, IRON, 1.8, 1);
        p.frame(4.2, 3.4, 11.8, 12.4, 0.4, at(BRASS, 2.8));
        p.disc(8.0, 7.6, 1.6, at(BRASS, 2.8));
        p.disc(8.0, 7.6, 0.65, at(IRON, 1.2));
        for (double[] r : new double[][]{{4.6, 3.9}, {11.4, 3.9}, {4.6, 11.9}, {11.4, 11.9}}) {
            p.rivet(r[0], r[1], 0.35, BRASS);
        }
        p.frostLine(0.5, 15.5, 0.0, 0.45, 681);
        return p;
    }

    /** Dark walnut hoist left (+X) panel: brass counterweight frame & glowing cryo-level sight glass. */
    static Paint hoistLeftPanel() {
        Paint p = hoistWalnut();
        p.slab(2.4, 2.0, 13.6, 14.0, IRON, 1.3, 1);
        p.frame(2.4, 2.0, 13.6, 14.0, 0.4, at(BRASS, 3.0));
        p.slab(3.4, 3.0, 4.3, 13.0, BRASS, 2.6, 1);
        p.slab(11.7, 3.0, 12.6, 13.0, BRASS, 2.6, 1);
        p.slab(6.4, 3.0, 9.6, 13.0, BRASS, 2.8, 1);
        p.rect(7.1, 3.7, 8.9, 12.3, rgb(0x0b1620));
        p.glowRect(7.4, 6.2, 8.6, 11.8, 0.4, at(CYAN, 4.0), 110);
        p.rect(7.5, 6.5, 8.5, 11.6, at(CYAN, 5.2));
        p.frostLine(0.5, 15.5, 0.0, 0.45, 682);
        return p;
    }

    /** Dark walnut lower-right side panel with subtle glowing diamond cyan + amethyst-violet circuit rune. */
    static Paint hoistRunePanel() {
        Paint p = hoistWalnut();
        p.glowRect(4.0, 4.0, 12.0, 12.0, 0.7, at(CYAN, 3.2), 70);
        p.line(8.0, 3.4, 12.6, 8.0, 0.5, at(CYAN, 4.8));
        p.line(12.6, 8.0, 8.0, 12.6, 0.5, at(CYAN, 4.8));
        p.line(8.0, 12.6, 3.4, 8.0, 0.5, at(CYAN, 4.8));
        p.line(3.4, 8.0, 8.0, 3.4, 0.5, at(CYAN, 4.8));
        p.line(8.0, 1.8, 8.0, 3.4, 0.4, at(CYAN, 4.4));
        p.line(8.0, 12.6, 8.0, 14.2, 0.4, at(CYAN, 4.4));
        p.line(1.8, 8.0, 3.4, 8.0, 0.4, at(CYAN, 4.4));
        p.line(12.6, 8.0, 14.2, 8.0, 0.4, at(CYAN, 4.4));
        p.glowRect(6.2, 6.2, 9.8, 9.8, 0.6, at(VIOLET, 4.4), 140);
        p.rect(6.6, 6.6, 9.4, 9.4, at(VIOLET, 5.2));
        p.rect(7.35, 7.35, 8.65, 8.65, at(CYAN, 5.6));
        return p;
    }

    /** Glowing mini 3x3 cyan keypad tile for Crafting Forge right-side console. */
    static Paint forgeKeypad() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 2.8, 1);
        p.rect(1.2, 1.2, 14.8, 14.8, rgb(0x0b0e12));
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                double x0 = 2.0 + c * 4.2, y0 = 2.0 + r * 4.2;
                p.glowRect(x0, y0, x0 + 3.4, y0 + 3.4, 0.5, rgb(0x54e8ff), 170);
                p.rect(x0 + 0.2, y0 + 0.2, x0 + 3.2, y0 + 3.2, rgb(0x54e8ff));
                p.rect(x0 + 0.6, y0 + 0.6, x0 + 2.0, y0 + 2.0, rgb(0xc8fbff));
            }
        }
        return p;
    }

    /** Dark walnut Cryo-Forge back panel: cast-iron furnace louver grille with warm forge ember glow. */
    static Paint forgeBackPanel() {
        Paint p = hoistWalnut();
        p.slab(2.4, 2.2, 13.6, 13.8, IRON, 1.8, 1);
        p.frame(2.4, 2.2, 13.6, 13.8, 0.45, rgb(COPPER_W[4]));
        p.rect(3.5, 3.3, 12.5, 12.7, rgb(0x0a0706));
        p.glowRect(4.0, 8.5, 12.0, 12.0, 0.6, at(AMBER, 4.2), 140);
        p.rect(4.2, 9.2, 11.8, 11.8, at(AMBER, 5.0));
        for (int i = 0; i < 5; i++) {
            double y0 = 4.0 + i * 1.65;
            p.slab(3.5, y0, 12.5, y0 + 0.78, IRON, 2.0, 1);
        }
        for (double[] r : new double[][]{{3.0, 2.8}, {13.0, 2.8}, {3.0, 13.2}, {13.0, 13.2}}) {
            p.rivet(r[0], r[1], 0.35, COPPER);
        }
        p.frostLine(0.5, 15.5, 0.0, 0.45, 683);
        return p;
    }

    /** Dark walnut Cryo-Forge left (+X) panel: brass-framed forge tool rack (hammer & tongs) + thermal gauge. */
    static Paint forgeLeftPanel() {
        Paint p = hoistWalnut();
        p.frame(1.4, 1.4, 14.6, 14.6, 0.45, at(BRASS, 2.8));
        p.slab(2.6, 4.0, 13.4, 4.8, IRON, 2.0, 1);
        // Hanging hammer on left
        p.rect(4.7, 4.8, 5.3, 10.2, at(BRONZE, 3.0));
        p.slab(3.4, 9.8, 6.6, 11.7, IRON, 2.4, 1);
        // Hanging tongs on right
        p.line(10.0, 4.8, 10.8, 11.4, 0.42, at(SLATE, 3.6));
        p.line(11.0, 4.8, 9.6, 11.4, 0.42, at(SLATE, 3.2));
        p.disc(10.3, 8.2, 0.55, at(BRASS, 3.4));
        // Small thermal gauge in bottom-right
        p.disc(11.6, 12.2, 1.35, at(BRASS, 3.2));
        p.disc(11.6, 12.2, 0.9, rgb(0x140d08));
        p.disc(11.6, 12.2, 0.45, at(AMBER, 5.0));
        p.frostLine(0.5, 15.5, 0.0, 0.45, 684);
        return p;
    }

    /** Amethyst-violet roof medallion crystal (Paint.VIOLET). */
    static Paint hoistAmethyst() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, VIOLET, 2.8, 1);
        p.glowRect(2.0, 2.0, 14.0, 14.0, 1.5, at(VIOLET, 4.4), 170);
        p.rect(3.0, 3.0, 13.0, 13.0, at(VIOLET, 5.0));
        p.line(3.5, 12.5, 12.5, 3.5, 1.2, at(VIOLET, 5.6));
        p.rect(4.0, 4.0, 7.5, 7.5, at(VIOLET, 6.0));
        return p;
    }

    /** Square status gem / console button: unlit pewter-slate when off, glowing #54E8FF cyan when on. */
    static Paint hoistGem(boolean active) {
        Paint p = new Paint(16, 16, K);
        if (!active) {
            p.slab(0, 0, 16, 16, SLATE, 2.2, 1);
            p.slab(2.5, 2.5, 13.5, 13.5, SLATE, 3.4, 1);
            p.rect(3.5, 3.5, 7.5, 7.5, at(SLATE, 4.8));
            p.grain(2.5, 2.5, 13.5, 13.5, 0.05, 675);
        } else {
            int[] skyCyan = {0x0c4454, 0x16748c, 0x24a8c4, 0x54e8ff, 0x9cf3ff, 0xd8fbff};
            p.slab(0, 0, 16, 16, skyCyan, 2.2, 1);
            p.glowRect(2.0, 2.0, 14.0, 14.0, 1.2, rgb(0x54e8ff), 210);
            p.rect(2.5, 2.5, 13.5, 13.5, rgb(0x54e8ff));
            p.rect(4.0, 4.0, 8.5, 8.5, rgb(0xbef9ff));
        }
        return p;
    }

    /** Steel chain links / coiled winch drum texture used by HoistTerminalRenderer. */
    static Paint hoistChain() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.0, 1);
        for (int row = 0; row < 4; row++) {
            double y0 = row * 4.0;
            for (int col = 0; col < 4; col++) {
                double x0 = col * 4.0 + (row % 2) * 0.5;
                p.slab(x0 + 0.5, y0 + 0.5, x0 + 3.5, y0 + 3.5, SLATE, 2.6, 1);
                p.rect(x0 + 1.3, y0 + 1.3, x0 + 2.7, y0 + 2.7, rgb(0x090b0f));
            }
        }
        return p;
    }

    // --------------------------------------------------------------------------------------- crafting terminal
    static Paint craftFront() {
        Paint p = slatePlate(701, BRONZE, 2.8);
        p.slab(1.6, 1.5, 14.4, 14.5, SLATE, 1.1, 1);
        p.grain(1.6, 1.5, 14.4, 14.5, 0.07, 703);
        // square amber glass behind the recessed copper 3D bezel (dark iron inner reveal avoids flat yellow outline)
        p.slab(3.9, 3.9, 12.1, 12.1, SLATE, 0.6, 1);
        p.rect(4.4, 4.4, 11.6, 11.6, at(AMBER, 0.55));
        p.fill(4.4, 4.4, 11.6, 11.6, (u, v) -> Paint.ramp(AMBER, 0.14 + 0.1 * (1 - Math.hypot(u - 8, v - 8) / 5)));
        p.line(5.2, 5.2, 7.6, 4.8, 0.3, argb(70, 0xFFFFFF));
        return p;
    }

    /** Crafting side: a rack with a hammer and a saw on brass hooks; the front (u = 16) is the edge at the screen. */
    static Paint craftSide() {
        Paint p = slatePlate(711, BRONZE, 2.6);
        p.slab(2.6, 2.6, 13.4, 13.4, SLATE, 1.0, 1);
        p.grain(2.6, 2.6, 13.4, 13.4, 0.07, 712);
        // a workbench scene: a board on trestles, the saw goes back and forth and drops sawdust, the hammer above it taps
        p.slab(3.0, 10.6, 13.0, 11.8, BRONZE, 4.2, 1);
        p.streaks(3.1, 10.7, 12.9, 11.7, 0.1, 713, true);
        for (double x : new double[]{4.0, 11.4}) {
            p.slab(x, 11.8, x + 0.6, 13.2, BRONZE, 2.0, 1);
        }
        p.animFrames = 48;
        p.frameTime = 2;
        p.interpolate = false;
        p.animate(2.6, 2.6, 13.4, 13.4, (q, t) -> {
            double s = Math.sin(2 * Math.PI * 3 * t), dx = 1.3 * s;
            q.rect(8.5, 10.6, 8.75, 11.2, at(BRONZE, 1.0));
            for (int i = 0; i < 4; i++) {
                double fall = (t * 4 + i * 0.25) % 1.0;
                q.rect(8.3 + (i % 2) * 0.5, 11.9 + fall * 1.2, 8.5 + (i % 2) * 0.5, 12.1 + fall * 1.2, at(CREAM, 5.0));
            }
            saw(q, 3.6 + dx, 10.5, 6.2);
            double a = Math.toRadians(-35 + 18 * Math.sin(2 * Math.PI * t + 1.0));
            double hx = 8.5, hy = 3.6, ex = hx + Math.cos(a + Math.PI / 2) * 3.4, ey = hy + Math.sin(a + Math.PI / 2) * 3.4;
            q.line(hx, hy, ex, ey, 0.6, at(BRONZE, 4.2));
            q.line(ex - Math.cos(a) * 1.1, ey - Math.sin(a) * 1.1, ex + Math.cos(a) * 1.1, ey + Math.sin(a) * 1.1, 0.9, at(SLATE, 4.8));
            q.sphere(hx, hy, 0.45, BRASS, 0.3, 1.0);
        });
        tag(p, 2.8, 1.5, 3.6, 1.1, 6, AMBER);
        return p;
    }

    /**
     * A hacksaw: a trapezoid steel blade with teeth along the bottom edge and a shine along the back, a wooden "D" handle
     * on the right with brass screws. (x, y) is the bottom left end of the blade, len the blade length.
     */
    static void saw(Paint p, double x, double y, double len) {
        double h0 = 1.2, h1 = 2.4;
        p.polyFn(new double[]{x, x + len, x + len, x}, new double[]{y, y, y - h1, y - h0},
                (u, v) -> Paint.ramp(SLATE, 0.62 + 0.25 * (y - v) / h1));
        p.line(x, y - h0 + 0.1, x + len, y - h1 + 0.1, 0.18, at(SLATE, 6.0));
        for (double tx = x + 0.1; tx < x + len - 0.3; tx += 0.5) {
            p.poly(new double[]{tx, tx + 0.5, tx + 0.25}, new double[]{y, y, y + 0.4}, at(SLATE, 3.2));
        }
        double hx = x + len - 0.2;
        p.slab(hx, y - h1 - 0.6, hx + 2.2, y + 0.4, BRONZE, 4.0, 1);
        p.rect(hx + 0.6, y - h1 + 0.3, hx + 1.6, y - 0.4, at(SLATE, 0.8));
        p.rivet(hx + 0.3, y - h1 + 0.1, 0.22, BRASS);
        p.rivet(hx + 0.3, y - 0.3, 0.22, BRASS);
    }

    /** Crafting back: a gear train under a brass cover and a "3x3" plate. */
    static Paint craftBack() {
        Paint p = slatePlate(721, BRONZE, 2.4);
        p.slab(2.0, 2.0, 14.0, 14.0, SLATE, 1.2, 1);
        p.grain(2.0, 2.0, 14.0, 14.0, 0.07, 722);
        p.gear(5.6, 9.0, 3.2, 12, 0.1, BRASS, 3.0);
        p.gear(10.6, 6.2, 2.2, 9, 0.35, COPPER, 3.0);
        p.gear(11.6, 11.4, 1.5, 8, 0.2, BRASS, 2.8);
        p.slab(1.6, 1.6, 6.4, 3.2, BRASS, 2.8, 1);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                p.rect(2.0 + c * 1.35, 1.95 + r * 0.38, 2.9 + c * 1.35, 2.3 + r * 0.38, at(AMBER, 3.6));
            }
        }
        p.slab(1.5, 13.4, 14.5, 14.3, BRASS, 2.4, 1);
        p.sphere(8.0, 13.85, 0.8, BRASS, 0.3, 1.0);
        return p;
    }

    /** Centre of a work plate cell (0..8). */
    static double[] cell(int i) {
        return new double[]{2.7 + (i % 3) * 3.5 + 1.55, 2.7 + (i / 3) * 3.5 + 1.55};
    }

    /** A block on the plate seen from above: a square of the block colour with a light edge and a shadow. */
    static void block(Paint p, double cx, double cy, double s, int color) {
        p.tint(cx - s / 2 + 0.2, cy - s / 2 + 0.25, cx + s / 2 + 0.2, cy + s / 2 + 0.25, argb(90, 0x000000));
        p.rect(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, color);
        p.rect(cx - s / 2, cy - s / 2, cx + s / 2, cy - s / 2 + 0.25, Paint.shade(color, 1.35));
        p.rect(cx - s / 2, cy - s / 2, cx - s / 2 + 0.25, cy + s / 2, Paint.shade(color, 1.2));
        p.rect(cx - s / 2, cy + s / 2 - 0.25, cx + s / 2, cy + s / 2, Paint.shade(color, 0.6));
    }

    /** A flat copper golem seen from above: body, a head with an antenna, arms forward (along (dx, dy)), legs stepping. */
    static void flatGolem(Paint p, double cx, double cy, double dx, double dy, double step, int carried) {
        double len = Math.hypot(dx, dy);
        double fx = len < 1e-6 ? 0 : dx / len, fy = len < 1e-6 ? 1 : dy / len, sx = -fy, sy = fx;
        // legs (stepping in turn), body, arms to the load, head and antenna
        for (int k = -1; k <= 1; k += 2) {
            double off = k * 0.45 * Math.sin(step * Math.PI * 2);
            p.disc(cx + sx * k * 0.5 - fx * 0.6 + fx * off, cy + sy * k * 0.5 - fy * 0.6 + fy * off, 0.35, at(COPPER, 2.0));
        }
        p.disc(cx, cy, 0.95, at(COPPER, 1.0));
        p.disc(cx, cy, 0.85, at(COPPER, 3.4));
        for (int k = -1; k <= 1; k += 2) {
            p.line(cx + sx * k * 0.8, cy + sy * k * 0.8, cx + sx * k * 0.6 + fx * 1.3, cy + sy * k * 0.6 + fy * 1.3, 0.35, at(COPPER, 2.6));
        }
        if (carried != 0) {
            block(p, cx + fx * 1.7, cy + fy * 1.7, 1.3, carried);
        }
        p.disc(cx - fx * 0.15, cy - fy * 0.15, 0.6, at(COPPER, 4.6));
        p.disc(cx + fx * 0.15 + sx * 0.25, cy + fy * 0.15 + sy * 0.25, 0.13, at(CYAN, 5.4));
        p.disc(cx + fx * 0.15 - sx * 0.25, cy + fy * 0.15 - sy * 0.25, 0.13, at(CYAN, 5.4));
        p.disc(cx - fx * 0.35, cy - fy * 0.35, 0.18, at(COPPER, 6.0));
    }

    /**
     * Crafting roof: the work plate, a 3x3 grid of copper cells in a brass frame; a flat copper golem drags blocks
     * between the cells (two blocks swap places there and back, the cycle is closed), the other blocks lie still.
     */
    static Paint craftTop() {
        Paint p = slatePlate(731, BRONZE, 2.6);
        p.slab(2.0, 2.0, 14.0, 14.0, BRASS, 2.6, 1);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                double x = 2.7 + c * 3.5, y = 2.7 + r * 3.5;
                p.slab(x, y, x + 3.1, y + 3.1, COPPER, 2.8, 1);
                p.streaks(x + 0.2, y + 0.2, x + 2.9, y + 2.9, 0.07, 732 + r * 3 + c, true);
            }
        }
        p.frostLine(1.0, 15.0, 0, 0.5, 733);
        int stone = rgb(0x7e7e7e), wood = rgb(0xa8834e), gold = rgb(0xf0c850), iron = rgb(0xd8d8d8);
        // still blocks and two "wandering" ones: A (stone) and B (gold); moves: A 0->4, B 8->0, A 4->8, B 0->4, A 8->0, B 4->8
        int[][] moves = {{0, 0, 4}, {1, 8, 0}, {0, 4, 8}, {1, 0, 4}, {0, 8, 0}, {1, 4, 8}};
        int[] colors = {stone, gold};
        p.animFrames = 60;
        p.frameTime = 2;
        p.interpolate = false;
        p.animate(2.0, 2.0, 14.0, 14.0, (q, t) -> {
            block(q, cell(2)[0], cell(2)[1], 2.0, wood);
            block(q, cell(6)[0], cell(6)[1], 2.0, iron);
            int[] pos = {0, 8};
            double m = t * moves.length;
            int cur = (int) Math.floor(m);
            double f = m - cur;
            for (int i = 0; i < cur; i++) {
                pos[moves[i][0]] = moves[i][2];
            }
            int who = moves[cur][0];
            // move phase: 0..0.4 walks empty to the block, 0.4..0.5 takes it, 0.5..0.9 carries it, 0.9..1 puts it down
            double[] prevDrop = cur == 0 ? cell(moves[moves.length - 1][2]) : cell(moves[cur - 1][2]);
            double[] from = cell(moves[cur][1]), to = cell(moves[cur][2]);
            boolean carrying = f >= 0.45 && f < 0.95;
            for (int b = 0; b < 2; b++) {
                if (!(b == who && carrying)) {
                    int at = b == who && f >= 0.95 ? moves[cur][2] : pos[b];
                    block(q, cell(at)[0], cell(at)[1], 2.0, colors[b]);
                }
            }
            double gx, gy, dx, dy;
            if (f < 0.4) {
                double k = smooth(f / 0.4);
                gx = prevDrop[0] + (from[0] - prevDrop[0]) * k;
                gy = prevDrop[1] + (from[1] - prevDrop[1]) * k;
                dx = from[0] - prevDrop[0];
                dy = from[1] - prevDrop[1];
            } else if (f < 0.5) {
                gx = from[0];
                gy = from[1];
                dx = to[0] - from[0];
                dy = to[1] - from[1];
            } else if (f < 0.9) {
                double k = smooth((f - 0.5) / 0.4);
                gx = from[0] + (to[0] - from[0]) * k;
                gy = from[1] + (to[1] - from[1]) * k;
                dx = to[0] - from[0];
                dy = to[1] - from[1];
            } else {
                gx = to[0];
                gy = to[1];
                dx = to[0] - from[0];
                dy = to[1] - from[1];
            }
            // the golem stands in front of the cell (the load above it), not on the block itself
            double len = Math.max(1e-6, Math.hypot(dx, dy));
            double back = f >= 0.4 ? 1.7 : 1.7 * smooth(f / 0.4);
            flatGolem(q, gx - dx / len * back, gy - dy / len * back, dx, dy, t * 18, carrying ? colors[who] : 0);
        });
        return p;
    }

    static double smooth(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    // ---------------------------------------------------------------------------------------------- encoder
    /** The encoder typewriter beat: frames per cycle, frames per strike, strikes per line. */
    static final int ENC_FRAMES = 96, ENC_STRIKE = 4, ENC_LINE = 12;

    /** A nixie tube digit without its own halo (the living digits share a still halo: the glow layer is not animated). */
    static void digitPlain(Paint p, double x, double y, int d, double cell, int core) {
        String g = DIGITS[d];
        for (int r = 0; r < 5; r++) {
            for (int c = 0; c < 3; c++) {
                if (g.charAt(r * 3 + c) == '1') {
                    p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, core);
                }
            }
        }
    }

    /**
     * A mechanical split-flap display:
     * The halves of the plates fold from top to bottom.
     * flipPhase == -1: the still digit dCur.
     * flipPhase == 0: the top flap of dCur tips forward/down, revealing the top of dNext.
     * flipPhase == 1: the falling flap passes the middle line, casting a shadow downwards.
     * flipPhase == 2: the flap snaps shut on the bottom half, fixing dNext.
     */
    static void splitFlapDigit(Paint p, double x, double y, int dCur, int dNext, int flipPhase, double cell, int core, int bg) {
        double w = 3 * cell + 0.4, h = 5 * cell + 0.4;
        double bx = x - 0.2, by = y - 0.2;
        // Background plate of the display
        p.rect(bx, by, bx + w, by + h, bg);
        p.rect(bx, by, bx + w, by + 0.12, at(IRON, 1.4));
        p.rect(bx, by + h - 0.12, bx + w, by + h, at(IRON, 0.4));
        p.rect(bx, by, bx + 0.12, by + h, at(IRON, 0.9));
        p.rect(bx + w - 0.12, by, bx + w, by + h, at(IRON, 0.4));

        double midY = y + 2.5 * cell; // middle line of the flap cut

        String gCur = DIGITS[dCur];
        String gNext = DIGITS[dNext];

        if (flipPhase == -1) {
            // The still digit dCur
            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 3; c++) {
                    if (gCur.charAt(r * 3 + c) == '1') {
                        p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, core);
                    }
                }
            }
        } else if (flipPhase == 0) {
            // Phase 0: the top flap starts falling forward/down, dNext opens at the top
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 3; c++) {
                    if (gNext.charAt(r * 3 + c) == '1') {
                        p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, Paint.shade(core, 0.85));
                    }
                }
            }
            // The squashed falling flap of the old digit near the middle line
            for (int c = 0; c < 3; c++) {
                if (gCur.charAt(c) == '1' || gCur.charAt(3 + c) == '1') {
                    p.rect(x + c * cell, midY - 0.35, x + (c + 1) * cell, midY, Paint.shade(core, 0.6));
                }
            }
            // The old digit dCur is still visible at the bottom
            for (int r = 3; r < 5; r++) {
                for (int c = 0; c < 3; c++) {
                    if (gCur.charAt(r * 3 + c) == '1') {
                        p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, core);
                    }
                }
            }
        } else if (flipPhase == 1) {
            // Phase 1: the flap flies over the middle line, the top of dNext is fully visible, a shadow falls at the bottom
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 3; c++) {
                    if (gNext.charAt(r * 3 + c) == '1') {
                        p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, core);
                    }
                }
            }
            // Shadow and the squashed falling plate on the bottom half
            p.tint(bx, midY, bx + w, midY + 1.2 * cell, argb(160, 0x000000));
            for (int c = 0; c < 3; c++) {
                if (gNext.charAt(9 + c) == '1' || gNext.charAt(12 + c) == '1') {
                    p.rect(x + c * cell, midY + 0.08, x + (c + 1) * cell, midY + 0.45, Paint.shade(core, 0.7));
                }
            }
        } else if (flipPhase == 2) {
            // Phase 2: the flap snaps shut on the bottom part, fixing dNext
            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 3; c++) {
                    if (gNext.charAt(r * 3 + c) == '1') {
                        p.rect(x + c * cell, y + r * cell, x + (c + 1) * cell, y + (r + 1) * cell, core);
                    }
                }
            }
            // Highlight of the latch strike
            p.rect(bx + 0.2, by + h - 0.2, bx + w - 0.2, by + h, Paint.shade(core, 1.2));
        }

        // A horizontal mechanical seam between the flaps
        p.line(bx, midY, bx + w, midY, 0.15, rgb(0x060402));
        p.line(bx, midY + 0.08, bx + w, midY + 0.08, 0.08, rgb(0x281c10));
        // Brass hinge rivets at the edges
        p.disc(bx + 0.1, midY, 0.14, at(BRASS, 4.0));
        p.disc(bx + w - 0.1, midY, 0.14, at(BRASS, 4.0));
    }

    /**
     * The encoder face is alive, like a typewriter: a split-flap counter display, a punch card in
     * the slot moves left step by step, a little hammer above the slot strikes and punches a hole, the keys are pressed in turn; at the end
     * of a line the carriage returns, a second row is punched, then the card is replaced with a blank one.
     */
    static Paint encoderFront() {
        Paint p = plate(801, BRONZE, 2.7);
        p.animFrames = ENC_FRAMES;
        p.frameTime = 4;
        p.interpolate = false;
        p.slab(1.9, 1.9, 14.1, 14.1, IRON, 1.0, 1);
        p.grain(1.9, 1.9, 14.1, 14.1, 0.07, 803);
        // a nixie-style split-flap display behind glass: the digits flip from top to bottom, every digit strictly on its own
        p.slab(2.9, 3.0, 13.1, 6.6, BRASS, 2.6, 1);
        p.rect(3.3, 3.4, 12.7, 6.2, rgb(0x0a0604));
        p.glowRect(3.6, 3.7, 12.4, 5.95, 0.45, at(AMBER, 3.0), 40);

        // Sequences of random digits for the 4 display digits
        int[] SEQ3 = {7, 2, 9, 4, 1, 8, 3, 5};
        int[] SEQ2 = {6, 1, 8, 3};
        int[] SEQ1 = {4, 9};
        int[] SEQ0 = {2, 7};

        p.animate(3.3, 3.4, 12.7, 6.2, (q, t) -> {
            int f = (int) Math.floor(t * ENC_FRAMES) % ENC_FRAMES;

            // Digit 3 (ones): flips every 12 frames (f = 0..2, 12..14, 24..26, ...)
            int step3 = f / 12;
            int fRel3 = f % 12;
            int dCur3 = SEQ3[step3 % SEQ3.length];
            int dNext3 = SEQ3[(step3 + 1) % SEQ3.length];
            int phase3 = fRel3 < 3 ? fRel3 : -1;
            int show3 = (phase3 == -1 && fRel3 >= 3) ? dNext3 : dCur3;

            // Digit 2 (tens): flips every 24 frames with an offset of 6 (f = 6..8, 30..32, 54..56, 78..80)
            int f2 = (f + 96 - 6) % 96;
            int step2 = f2 / 24;
            int fRel2 = f2 % 24;
            int dCur2 = SEQ2[step2 % SEQ2.length];
            int dNext2 = SEQ2[(step2 + 1) % SEQ2.length];
            int phase2 = fRel2 < 3 ? fRel2 : -1;
            int show2 = (phase2 == -1 && fRel2 >= 3) ? dNext2 : dCur2;

            // Digit 1 (hundreds): flips every 48 frames with an offset of 18 (f = 18..20, 66..68)
            int f1 = (f + 96 - 18) % 96;
            int step1 = f1 / 48;
            int fRel1 = f1 % 48;
            int dCur1 = SEQ1[step1 % SEQ1.length];
            int dNext1 = SEQ1[(step1 + 1) % SEQ1.length];
            int phase1 = fRel1 < 3 ? fRel1 : -1;
            int show1 = (phase1 == -1 && fRel1 >= 3) ? dNext1 : dCur1;

            // Digit 0 (thousands): flips at f = 42..44 and f = 90..92
            int phase0 = -1, dCur0 = SEQ0[0], dNext0 = SEQ0[1];
            if (f >= 42 && f < 45) {
                phase0 = f - 42;
                dCur0 = SEQ0[0];
                dNext0 = SEQ0[1];
            } else if (f >= 90 && f < 93) {
                phase0 = f - 90;
                dCur0 = SEQ0[1];
                dNext0 = SEQ0[0];
            }
            int show0 = (f >= 45 && f < 90) ? SEQ0[1] : SEQ0[0];

            double cell = 0.44;
            int core = at(AMBER, 5.6);
            int cardBg = rgb(0x160e08);

            splitFlapDigit(q, 3.8, 3.75, (phase0 >= 0 ? dCur0 : show0), (phase0 >= 0 ? dNext0 : show0), phase0, cell, core, cardBg);
            splitFlapDigit(q, 6.0, 3.75, (phase1 >= 0 ? dCur1 : show1), (phase1 >= 0 ? dNext1 : show1), phase1, cell, core, cardBg);
            splitFlapDigit(q, 8.2, 3.75, (phase2 >= 0 ? dCur2 : show2), (phase2 >= 0 ? dNext2 : show2), phase2, cell, core, cardBg);
            splitFlapDigit(q, 10.4, 3.75, (phase3 >= 0 ? dCur3 : show3), (phase3 >= 0 ? dNext3 : show3), phase3, cell, core, cardBg);
        });
        // the feed slot (the card in it is a living detail)
        p.slab(2.9, 7.4, 13.1, 9.8, BRASS, 2.6, 1);
        p.rect(3.4, 8.0, 12.6, 9.3, rgb(0x050607));
        int[] row0 = {1, 0, 1, 1, 0, 1, 0, 0, 1, 1, 0, 1}, row1 = {0, 1, 1, 0, 1, 0, 1, 1, 0, 0, 1, 0};
        final double head = 8.6;
        p.animate(3.4, 6.2, 12.6, 9.4, (q, t) -> {
            int f = (int) Math.floor(t * ENC_FRAMES) % ENC_FRAMES;
            int line = f / (ENC_STRIKE * ENC_LINE);
            int step = (f % (ENC_STRIKE * ENC_LINE)) / ENC_STRIKE;
            boolean strike = f % ENC_STRIKE == 0;
            // carriage: the card moves a step left after every strike
            double dx = -step * 0.38;
            double x0 = 4.4 + dx, x1 = 11.6 + dx;
            double cx0 = Math.max(3.5, x0), cx1 = Math.min(12.5, x1);
            q.rect(cx0, 6.9, cx1, 8.7, rgb(0xE6DCB8));
            q.rect(cx0, 6.9, cx1, 7.1, rgb(0xFFFFFF));
            q.rect(cx0, 8.5, cx1, 8.7, rgb(0xB0A47C));
            // holes: column i is punched once it has been under the hammer (columns every 0.38 from the right edge of the line)
            for (int i = 0; i < ENC_LINE; i++) {
                double hx = head - (i - step) * 0.38;
                if (hx < cx0 || hx + 0.26 > cx1) {
                    continue;
                }
                if (line > 0 && row0[i] == 1) {
                    q.rect(hx, 7.35, hx + 0.26, 7.65, rgb(0x3A2A18));
                }
                boolean done = i < step || i == step && !strike;
                int[] row = line == 0 ? row0 : row1;
                if (done && row[i] == 1) {
                    q.rect(hx, line == 0 ? 7.35 : 7.85, hx + 0.26, line == 0 ? 7.65 : 8.15, rgb(0x3A2A18));
                }
            }
            // the little hammer above the slot: goes down to the card on a strike
            double hy = strike ? 6.75 : 6.3;
            q.rect(head - 0.25, hy - 0.2, head + 0.51, hy + 0.15, at(BRASS, 4.0));
            q.rect(head + 0.05, 6.2, head + 0.21, hy - 0.2, at(IRON, 1.8));
        });
        // keys (the pressed one lower and darker) and lamps
        p.animate(2.9, 10.8, 10.4, 12.7, (q, t) -> {
            int f = (int) Math.floor(t * ENC_FRAMES) % ENC_FRAMES;
            int step = (f % (ENC_STRIKE * ENC_LINE)) / ENC_STRIKE;
            boolean strike = f % ENC_STRIKE == 0;
            int pressed = strike ? (step * 3 + f / (ENC_STRIKE * ENC_LINE)) % 5 : -1;
            for (int i = 0; i < 5; i++) {
                boolean down = i == pressed;
                q.slab(3.0 + i * 1.5, 11.0 + (down ? 0.25 : 0), 4.2 + i * 1.5, 12.4 + (down ? 0.25 : 0), BRASS, down ? 2.0 : 3.0, 1);
            }
        });
        for (int i = 0; i < 3; i++) {
            led(p, 11.0 + i * 1.2, 11.7, i == 0 ? GREEN : i == 1 ? AMBER : VIOLET, 4.6);
        }
        // brass plate: every click of the hammer prints a new random rune (of 57 variants)
        p.animate(5.0, 12.8, 11.0, 14.8, (q, t) -> {
            int f = (int) Math.floor(t * ENC_FRAMES) % ENC_FRAMES;
            int step = f / ENC_STRIKE;
            boolean strike = f % ENC_STRIKE == 0;
            int glyph = Math.floorMod(step * 37 + (step * step * 13) + 7, Paint.RUNES.length);
            q.slab(5.6, 13.1, 10.4, 14.4, BRASS, strike ? 2.6 : 3.0, 1);
            int core = strike ? at(VIOLET, 6.2) : at(VIOLET, 5.4);
            int halo = strike ? at(VIOLET, 4.8) : at(VIOLET, 3.2);
            q.glowRect(6.0, 13.5, 10.0, 14.0, strike ? 0.6 : 0.4, halo, strike ? 90 : 55);
            q.rune(8.0 - 1.3 * 0.18, 13.1 + 1.3 * 0.17, 1.3 * 0.66, glyph, core, 0);
        });
        p.frostLine(1.0, 15.0, 0, 0.5, 804);
        return p;
    }

    /** Encoder side: a tape of perforated paper with holes crawling out of the slot; the front is the edge at the screen. */
    static Paint encoderSide() {
        Paint p = plate(811, BRONZE, 2.6);
        p.animFrames = ENC_FRAMES;
        p.frameTime = 4;
        p.interpolate = false;
        p.slab(2.4, 2.4, 13.6, 13.6, IRON, 0.9, 1);
        p.grain(2.4, 2.4, 13.6, 13.6, 0.07, 812);
        // the slot tray and the perforated tape: the tape is fed in jerks, a step on every strike of the machine
        p.slab(2.8, 6.6, 13.2, 9.8, BRASS, 2.6, 1);
        p.rect(3.2, 7.1, 12.8, 9.3, rgb(0x050607));
        p.animate(3.2, 5.4, 12.8, 8.0, (q, t) -> {
            int f = (int) Math.floor(t * ENC_FRAMES) % ENC_FRAMES;
            double shift = (f / ENC_STRIKE) * 0.5;
            q.rect(3.2, 5.4, 12.8, 8.0, rgb(0xE6DCB8));
            q.rect(3.2, 5.4, 12.8, 5.6, rgb(0xFFFFFF));
            q.rect(3.2, 7.8, 12.8, 8.0, rgb(0xB0A47C));
            for (int i = 0; i < 48; i++) {
                double x = 12.5 - ((i * 0.5 + shift) % 24.0);
                if (x < 3.3 || x > 12.5) {
                    continue;
                }
                if ((i * 5 + 1) % 7 < 4) {
                    q.rect(x, 5.9, x + 0.28, 6.18, rgb(0x3A2A18));
                }
                if ((i * 3 + 2) % 5 < 3) {
                    q.rect(x, 6.8, x + 0.28, 7.08, rgb(0x3A2A18));
                }
            }
        });
        // the paper goes down to a drum: the folds crawl down at the same step
        p.rect(4.4, 10.2, 11.6, 13.2, rgb(0xE6DCB8));
        p.animate(4.4, 10.2, 11.6, 13.2, (q, t) -> {
            int f = (int) Math.floor(t * ENC_FRAMES) % ENC_FRAMES;
            double shift = ((f / ENC_STRIKE) * 0.25) % 0.5;
            for (int i = 0; i < 6; i++) {
                q.line(4.4, 10.4 + i * 0.5 + shift, 11.6, 10.4 + i * 0.5 + shift, 0.12, rgb(0xB0A47C));
            }
        });
        for (double[] c : new double[][]{{4.4, 13.0}, {11.6, 13.0}}) {
            p.sphere(c[0], c[1], 0.7, BRASS, 0.3, 1.0);
        }
        tag(p, 1.6, 1.6, 3.6, 1.2, 8, VIOLET);
        return p;
    }

    /** Encoder back: a paper tape reel in a brass window, a rune plate. */
    static Paint encoderBack() {
        Paint p = plate(821, BRONZE, 2.5);
        p.slab(2.0, 2.6, 14.0, 12.4, BRASS, 2.8, 1);
        p.rect(2.6, 3.2, 13.4, 11.8, rgb(0x0a0604));
        // reel: a paper roll and brass cheeks
        p.disc(8, 7.5, 3.9, rgb(0xB0A47C));
        p.discFn(8, 7.5, 3.6, (u, v) -> {
            double d = Math.hypot(u - 8, v - 7.5);
            return Paint.ramp(CREAM, 0.45 + 0.12 * Math.sin(d * 9) + 0.2 * (1 - d / 3.6));
        });
        p.disc(8, 7.5, 1.0, at(BRASS, 2.0));
        p.sphere(8, 7.5, 0.7, BRASS, 0.3, 1.0);
        p.ring(8, 7.5, 3.6, 3.95, at(BRASS, 4.2));
        tag(p, 4.4, 13.0, 7.2, 1.5, 11, VIOLET);
        for (double x : new double[]{2.4, 13.6}) {
            p.sphere(x, 13.7, 0.55, BRASS, 0.3, 1.0);
        }
        return p;
    }

    /** Encoder roof: bronze with a slanted magazine window (under the tray). */
    static Paint encoderTop() {
        Paint p = plate(831, BRONZE, 2.5);
        p.slab(2.4, 2.4, 13.6, 13.6, IRON, 1.1, 1);
        p.grain(2.4, 2.4, 13.6, 13.6, 0.07, 832);
        p.frostLine(1.0, 15.0, 0, 0.5, 833);
        return p;
    }

    /** Magazine end: a stack of punch cards (cream cards, black hole edges). */
    static Paint cards() {
        Paint p = new Paint(16, 16, K);
        p.fill(0, 0, 16, 16, (u, v) -> Paint.ramp(CREAM, 0.55 + 0.25 * Math.sin(v * 5.0) * 0.5 + 0.15));
        for (double y = 0.6; y < 16; y += 1.0) {
            p.rect(0, y, 16, y + 0.12, at(CREAM, 1.2));
        }
        for (int i = 0; i < 40; i++) {
            double x = 0.6 + (i * 7) % 14, y = 0.4 + ((i * 11) % 15);
            p.rect(x, y, x + 0.34, y + 0.4, rgb(0x3A2A18));
        }
        return p;
    }

    /** An aged-brass magazine wall. */
    static Paint hopperWall() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, Paint.AGED_BRASS, 2.8, 1);
        p.streaks(0.3, 0.3, 15.7, 15.7, 0.07, 841, true);
        for (double x = 2; x < 16; x += 4) {
            p.rivet(x, 8, 0.45, Paint.AGED_BRASS);
        }
        return p;
    }

    static Paint bottom() {
        Paint p = plate(851, IRON, 1.8);
        vent(p, 4.0, 4.0, 12.0, 12.0, 6);
        return p;
    }

    static void textures() throws Exception {
        hoistCopper().save(Forge2.tex("hoist_copper"));
        hoistCopperClean().save(Forge2.tex("hoist_copper_clean"));
        hoistWalnut().save(Forge2.tex("hoist_walnut"));
        hoistBrass().save(Forge2.tex("hoist_brass"));
        hoistBrassClean().save(Forge2.tex("hoist_brass_clean"));
        hoistIron().save(Forge2.tex("hoist_iron"));
        hoistIcicle().save(Forge2.tex("hoist_icicle"));
        hoistCryoTube().save(Forge2.tex("hoist_cryo_tube"));
        hoistBackPanel().save(Forge2.tex("hoist_back_panel"));
        hoistLeftPanel().save(Forge2.tex("hoist_left_panel"));
        hoistRunePanel().save(Forge2.tex("hoist_rune_panel"));
        hoistAmethyst().save(Forge2.tex("hoist_amethyst"));
        hoistGem(false).save(Forge2.tex("hoist_gem_off"));
        hoistGem(true).save(Forge2.tex("hoist_gem_on"));
        hoistChain().save(Forge2.tex("hoist_chain"));
        for (String obsolete : new String[]{
                "hoist_slate", "hoist_rune_pillar", "forge_rune_strip", "forge_rune_plinth",
                "analog_terminal_front", "analog_terminal_side", "analog_terminal_side_glow",
                "analog_terminal_back", "analog_terminal_back_glow", "analog_terminal_top",
                "terminal_crt", "terminal_crt_glow", "term_led_g", "copper_casing",
                "crafting_terminal_front", "crafting_terminal_side", "crafting_terminal_side_glow",
                "crafting_terminal_back", "crafting_terminal_back.png.mcmeta",
                "crafting_terminal_top", "term_iron", "term_copper", "term_brass",
                "term_walnut", "term_led_a", "term_craft_badge"}) {
            java.nio.file.Files.deleteIfExists(Forge2.tex(obsolete).toPath());
            java.nio.file.Files.deleteIfExists(Forge2.RES.resolve("textures/block/" + obsolete + ".png.mcmeta"));
        }
        forgeKeypad().save(Forge2.tex("forge_keypad"));
        forgeBackPanel().save(Forge2.tex("forge_back_panel"));
        forgeLeftPanel().save(Forge2.tex("forge_left_panel"));
        encoderFront().save(Forge2.tex("pattern_encoder_front"));
        encoderSide().save(Forge2.tex("pattern_encoder_side"));
        encoderBack().save(Forge2.tex("pattern_encoder_back"));
        encoderTop().save(Forge2.tex("pattern_encoder_top"));
        cards().save(Forge2.tex("encoder_cards"));
        hopperWall().save(Forge2.tex("encoder_hopper"));
        bottom().save(Forge2.tex("terminal_bottom"));
    }

    // ---------------------------------------------------------------------------------------------- models
    static final double[] FULL = {0, 0, 16, 16};

    /** A box with the given faces: texture variable names (null = no face) and uv if wanted. */
    static Models.El box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Models.e(x0, y0, z0, x1, y1, z1);
    }

    static Models.El face(Models.El e, String dir, String tex, double... uv) {
        e.faces.put(dir, Models.El.face("#" + tex, uv.length == 4 ? uv : FULL));
        return e;
    }

    /**
     * Device body: depth d (along Z). The sides are drawn from the right part of the texture (the front is the edge u = 16), so the east
     * face has uv = [16 - d, 0, 16, 16], the west one mirrored.
     */
    static Models.El body(double d, double h, String name) {
        Models.El b = box(0, 0, 0, 16, h, d);
        double v1 = 16, v0 = 16 - h;
        face(b, "north", name + "_front", 0, v0, 16, v1);
        face(b, "east", name + "_side", 16 - d, v0, 16, v1);
        face(b, "west", name + "_side", 16, v0, 16 - d, v1);
        face(b, "up", name + "_top", 0, 0, 16, d);
        face(b, "down", "bottom", 0, 0, 16, d);
        face(b, "south", name + "_back", 0, v0, 16, v1);
        return b;
    }

    static String[][] tex(String name, String... more) {
        List<String[]> l = new ArrayList<>(List.of(new String[]{name + "_front", name + "_front"}, new String[]{name + "_side", name + "_side"},
                new String[]{name + "_back", name + "_back"}, new String[]{name + "_top", name + "_top"}, new String[]{"bottom", "terminal_bottom"}));
        for (int i = 0; i + 1 < more.length; i += 2) {
            l.add(new String[]{more[i], more[i + 1]});
        }
        return l.toArray(new String[0][]);
    }

    static void models() throws Exception {
        // --- Analog terminal: Mine Hoist Storage Access (warm copper + dark walnut + golden brass + Cryo-Source conduit + runes + discreet corner icicles)
        List<Models.El> a = new ArrayList<>();
        // 1. Roof (Y = 14.5..15.5) + top brass corner caps + cross medallion with glowing amethyst crystal
        a.add(box(0.0, 14.5, 0.0, 16.0, 15.5, 1.25).all("#copper"));
        a.add(box(0.0, 14.5, 14.75, 16.0, 15.5, 16.0).all("#copper"));
        a.add(box(0.0, 14.5, 1.25, 1.25, 15.5, 14.75).all("#copper"));
        a.add(box(14.75, 14.5, 1.25, 16.0, 15.5, 14.75).all("#copper"));
        a.add(box(1.25, 14.5, 1.25, 14.75, 15.45, 14.75).only("#walnut", "up", "down"));
        for (double[] cr : new double[][]{{0.0, 0.0}, {14.5, 0.0}, {0.0, 14.5}, {14.5, 14.5}}) {
            a.add(box(cr[0], 15.5, cr[1], cr[0] + 1.5, 15.85, cr[1] + 1.5).only("#brass", "north", "south", "east", "west", "up"));
        }
        // Roof center medallion (brass frame + cross arms + end pads + glowing amethyst crystal)
        a.add(box(6.0, 15.45, 6.0, 10.0, 15.80, 6.75).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(6.0, 15.45, 9.25, 10.0, 15.80, 10.0).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(6.0, 15.45, 6.75, 6.75, 15.80, 9.25).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(9.25, 15.45, 6.75, 10.0, 15.80, 9.25).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(6.75, 15.45, 6.75, 9.25, 15.92, 9.25).only("#amethyst", "north", "south", "east", "west", "up").glow(10));
        a.add(box(7.5, 15.45, 3.5, 8.5, 15.70, 6.0).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(7.25, 15.45, 2.25, 8.75, 15.80, 3.5).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(7.5, 15.45, 10.0, 8.5, 15.70, 12.5).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(7.25, 15.45, 12.5, 8.75, 15.80, 13.75).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(3.5, 15.45, 7.5, 6.0, 15.70, 8.5).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(2.25, 15.45, 7.25, 3.5, 15.80, 8.75).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(10.0, 15.45, 7.5, 12.5, 15.70, 8.5).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(12.5, 15.45, 7.25, 13.75, 15.80, 8.75).only("#brass", "north", "south", "east", "west", "up"));
        // Twin dark-iron winch cable service hatches on left roof above hoist shaft
        for (double hz0 : new double[]{2.1, 11.7}) {
            a.add(box(9.6, 15.45, hz0, 13.4, 15.72, hz0 + 2.2).only("#iron", "north", "south", "east", "west", "up"));
            a.add(box(10.9, 15.72, hz0 + 0.6, 12.1, 15.86, hz0 + 1.6).only("#brass", "north", "south", "east", "west", "up"));
        }

        // 2. Base / floor plinth (Y = 0..1) + bottom brass corner caps (Y = 0..1.5)
        for (double[] bc : new double[][]{{14.5, 0.5, 1.5}, {14.5, 14.5, 1.5}, {0.0, 14.5, 1.5}, {0.0, 0.75, 1.0}}) {
            Models.El cap = box(bc[0], 0.0, bc[1], bc[0] + 1.5, bc[2], bc[1] + (bc[1] == 0.75 ? 1.25 : 1.5)).all("#brass");
            face(cap, "down", "bottom", bc[0], bc[1], bc[0] + 1.5, bc[1] + (bc[1] == 0.75 ? 1.25 : 1.5));
            a.add(cap);
        }
        Models.El baseFloor = box(1.5, 0.0, 2.0, 14.5, 1.0, 14.5).only("#walnut", "up");
        face(baseFloor, "down", "bottom", 1.5, 2.0, 14.5, 14.5);
        a.add(baseFloor);
        Models.El baseSouth = box(1.5, 0.0, 14.5, 14.5, 1.0, 16.0).only("#copper", "north", "south", "up");
        face(baseSouth, "down", "bottom", 1.5, 14.5, 14.5, 16.0);
        a.add(baseSouth);
        Models.El baseEast = box(14.5, 0.0, 2.0, 16.0, 1.0, 14.5).only("#copper", "east", "west", "up");
        face(baseEast, "down", "bottom", 14.5, 2.0, 16.0, 14.5);
        a.add(baseEast);
        Models.El baseWest = box(0.0, 0.0, 2.0, 1.5, 1.0, 14.5).only("#copper", "north", "east", "west", "up");
        face(baseWest, "down", "bottom", 0.0, 2.0, 1.5, 14.5);
        a.add(baseWest);
        Models.El baseNorth = box(1.5, 0.0, 0.75, 14.5, 1.0, 2.0).only("#copper", "north", "south", "up");
        face(baseNorth, "down", "bottom", 1.5, 0.75, 14.5, 2.0);
        a.add(baseNorth);

        // 3. Back wall & viewer's LEFT (+X) frame pillar + 3 status gems + arcane rune pilaster
        a.add(box(14.5, 1.5, 14.5, 16.0, 14.5, 16.0).only("#copper", "north", "south", "east", "west"));
        a.add(box(0.0, 1.5, 14.5, 1.5, 14.5, 16.0).only("#copper", "north", "south", "east", "west"));
        Models.El hoistBack = box(1.5, 1.0, 14.5, 14.5, 14.5, 16.0).only("#walnut", "north");
        face(hoistBack, "south", "back_panel", 0, 0, 16, 16);
        a.add(hoistBack);
        // External iron winch brake pipe & brackets on back wall
        a.add(box(11.3, 3.6, 16.0, 12.1, 12.4, 16.38).only("#brass", "south", "east", "west", "up", "down"));
        a.add(box(10.8, 4.4, 16.0, 12.6, 5.1, 16.45).only("#iron", "south", "east", "west", "up", "down"));
        a.add(box(10.8, 10.9, 16.0, 12.6, 11.6, 16.45).only("#iron", "south", "east", "west", "up", "down"));
        a.add(box(14.5, 1.5, 0.5, 16.0, 14.5, 2.0).only("#copper", "north", "south", "east", "west"));
        // Clean warm copper pilaster inside left shaft pillar + brass mounting studs
        a.add(box(13.7, 1.0, 0.85, 14.5, 14.5, 2.0).only("#copper", "north", "south", "west"));
        a.add(box(13.85, 5.0, 0.72, 14.35, 5.8, 0.85).only("#brass", "north", "east", "west", "up", "down"));
        a.add(box(13.85, 9.8, 0.72, 14.35, 10.6, 0.85).only("#brass", "north", "east", "west", "up", "down"));
        Models.El eastPanel = box(14.5, 1.0, 2.0, 16.0, 14.5, 14.5).only("#walnut", "west");
        face(eastPanel, "east", "left_panel", 0, 0, 16, 16);
        a.add(eastPanel);
        a.add(box(15.85, 6.8, 2.0, 16.08, 8.0, 14.5).only("#copper", "north", "south", "east", "up", "down"));
        // 3 vertical square status gems on left pillar (Y = 6..12, top & bottom pewter/slate, center glowing cyan)
        double[] gemYs = {6.0, 8.25, 10.5};
        for (int gi = 0; gi < gemYs.length; gi++) {
            double gy = gemYs[gi];
            a.add(box(14.125, gy, 0.25, 15.625, gy + 1.5, 0.5).only("#brass", "north", "east", "west", "up", "down"));
            a.add(box(14.375, gy + 0.25, 0.15, 15.375, gy + 1.25, 0.25)
                    .only(gi == 1 ? "#gem_on" : "#gem_off", "north", "east", "west", "up", "down"));
        }

        // 4. Viewer's LEFT (X = 8..16) Hoist Shaft: dark iron/walnut back, vertical brass rails, crossbeam, pulley hub, 3 discreet corner icicles, ramp
        a.add(box(8.5, 1.0, 14.25, 14.5, 14.5, 14.75).only("#iron", "north", "west"));
        for (double rx : new double[]{9.8, 11.4, 13.0}) {
            a.add(box(rx, 1.0, 13.75, rx + 0.6, 14.5, 14.25).only("#walnut", "north", "east", "west"));
        }
        a.add(box(8.8, 1.0, 4.2, 9.3, 12.2, 4.75).only("#brass", "north", "south", "east", "west"));
        a.add(box(13.2, 1.0, 4.2, 13.7, 12.2, 4.75).only("#brass", "north", "south", "east", "west"));
        // Top horizontal crossbeam (split cleanly around central pulley housing)
        a.add(box(8.25, 12.2, 2.25, 10.0, 13.3, 3.45).all("#copper"));
        a.add(box(12.6, 12.2, 2.25, 13.7, 13.3, 3.45).all("#copper"));
        a.add(box(10.0, 11.75, 2.75, 12.6, 13.75, 3.95).all("#iron"));
        // 3 tiny discreet corner icicles under roof eaves
        double[][] icicles = {
                {14.6, 14.5, 0.20, 0.55, 0.95},
                {6.8, 14.5, 0.15, 0.50, 0.85},
                {0.20, 14.5, 14.3, 0.55, 0.95}
        };
        for (double[] ic : icicles) {
            a.add(box(ic[0], ic[1] - ic[4] * 0.55, ic[2], ic[0] + ic[3], ic[1], ic[2] + ic[3])
                    .only("#icicle", "north", "south", "east", "west", "down"));
            a.add(box(ic[0] + ic[3] * 0.22, ic[1] - ic[4], ic[2] + ic[3] * 0.22,
                    ic[0] + ic[3] * 0.78, ic[1] - ic[4] * 0.55, ic[2] + ic[3] * 0.78)
                    .only("#icicle", "north", "south", "east", "west", "down"));
        }
        // Bottom sloped brass-trimmed walnut unloading ramp (Z = -0.5..3.5, angle 22.5 deg sloping down toward -Z)
        a.add(box(9.4, 0.5, -0.3, 13.2, 1.1, 3.5).all("#walnut").rot("x", -22.5, 11.3, 1.0, 1.5));
        a.add(box(13.2, 0.5, -0.3, 13.7, 1.35, 3.5).all("#brass").rot("x", -22.5, 11.3, 1.0, 1.5));
        a.add(box(8.9, 0.5, -0.3, 9.4, 1.35, 3.5).all("#brass").rot("x", -22.5, 11.3, 1.0, 1.5));
        a.add(box(8.9, 0.5, -0.6, 13.7, 1.25, -0.3).all("#brass").rot("x", -22.5, 11.3, 1.0, 1.5));

        // 5. Viewer's RIGHT (X = 0..8) Winch Bay + Cryo-Source Conduit Tube + Operator Deck + Sloped 3-Window Console
        a.add(box(8.0, 1.0, 3.5, 8.5, 6.5, 14.5).only("#walnut", "north", "east", "west"));
        a.add(box(7.75, 7.5, 13.5, 8.5, 14.5, 14.5).only("#copper", "north", "east", "west"));
        a.add(box(7.75, 8.5, 3.5, 8.5, 14.5, 4.75).only("#copper", "north", "south", "east", "west", "down"));
        Models.El rightRuneWall = box(0.0, 1.0, 7.5, 1.25, 6.5, 14.5).only("#walnut", "north", "east");
        face(rightRuneWall, "west", "rune_panel", 0, 0, 16, 16);
        a.add(rightRuneWall);
        a.add(box(0.05, 1.0, 6.5, 1.25, 6.5, 7.5).only("#walnut", "north", "east", "west"));
        // Middle golem operator platform (X = 0..8.5, Y = 6.5..7.5, Z = 5..14.5)
        a.add(box(0.0, 6.5, 5.0, 8.5, 7.5, 6.25).only("#copper", "north", "south", "east", "west", "up", "down"));
        a.add(box(0.0, 6.5, 6.25, 1.25, 7.5, 14.5).only("#copper", "east", "west", "up", "down"));
        a.add(box(1.25, 6.5, 6.25, 8.5, 7.5, 14.5).only("#walnut", "east", "up", "down"));
        // Lever pivot housing on front-left of operator deck
        a.add(box(6.0, 7.5, 5.3, 7.4, 8.4, 6.7).only("#brass", "north", "south", "east", "west", "up"));
        // Upper winch bay frame (open on front -Z & right -X)
        a.add(box(0.0, 7.5, 13.5, 1.25, 14.5, 14.5).only("#copper", "north", "south", "east", "west"));
        a.add(box(0.0, 7.5, 5.0, 1.0, 14.5, 6.0).only("#copper", "north", "south", "east", "west"));
        a.add(box(1.25, 7.5, 13.5, 7.75, 14.5, 14.5).only("#walnut", "north", "south"));
        // Winch axle mounts shifted to Z=10.0..11.2 so Cryo-Source conduit tube fits cleanly at back-right Z=11.9..13.5
        a.add(box(1.2, 11.3, 10.0, 2.0, 12.5, 11.2).only("#iron", "north", "south", "east", "west", "up", "down"));
        a.add(box(7.2, 11.3, 10.0, 7.75, 12.5, 11.2).only("#iron", "north", "south", "west", "up", "down"));
        // Frosted-glass Cryo-Source conduit tube inside 3 antique-brass collars at back-right of upper bay (X=0.25..1.85, Z=11.9..13.5)
        a.add(box(0.25, 7.5, 11.9, 1.85, 8.15, 13.5).only("#brass", "north", "south", "east", "west", "up"));
        a.add(box(0.35, 8.15, 12.0, 1.75, 8.32, 13.4).only("#icicle", "north", "south", "east", "west", "up"));
        a.add(box(0.30, 10.7, 11.95, 1.80, 11.3, 13.45).all("#brass"));
        a.add(box(0.35, 13.68, 12.0, 1.75, 13.85, 13.4).only("#icicle", "north", "south", "east", "west", "down"));
        a.add(box(0.25, 13.85, 11.9, 1.85, 14.5, 13.5).only("#brass", "north", "south", "east", "west", "down"));
        a.add(box(0.50, 8.32, 12.15, 1.60, 10.7, 13.25).only("#cryo_tube", "north", "south", "east", "west").glow(12));
        a.add(box(0.50, 11.3, 12.15, 1.60, 13.68, 13.25).only("#cryo_tube", "north", "south", "east", "west").glow(12));
        // Subtle hoarfrost rime tufts along roof edges adjacent to brass corner caps
        a.add(box(1.5, 15.5, 0.05, 2.8, 15.72, 0.85).only("#icicle", "north", "south", "east", "west", "up"));
        a.add(box(13.2, 15.5, 0.05, 14.5, 15.72, 0.85).only("#icicle", "north", "south", "east", "west", "up"));
        a.add(box(0.05, 15.5, 13.2, 0.85, 15.72, 14.5).only("#icicle", "north", "south", "east", "west", "up"));

        // Lower sloped brass console (X = 0..8.25, Y = 0..6.5, Z = 0..7.2, rotated -22.5 deg around X at (4.125, 3.7, 3.6))
        a.add(box(0.05, 1.0, 1.4, 7.95, 1.45, 6.5).only("#copper", "north", "south", "east", "west", "up"));
        a.add(box(0.05, 1.45, 5.2, 7.95, 3.85, 6.5).only("#copper", "north", "south", "east", "west", "up"));
        a.add(box(0.6, 2.5, 0.6, 7.65, 4.2, 6.6).all("#walnut").rot("x", -22.5, 4.125, 3.7, 3.6));
        a.add(box(0.0, 2.5, 0.0, 8.25, 4.5, 0.6).all("#brass").rot("x", -22.5, 4.125, 3.7, 3.6));
        a.add(box(0.0, 2.5, 6.6, 8.25, 4.5, 7.2).all("#brass").rot("x", -22.5, 4.125, 3.7, 3.6));
        a.add(box(0.0, 2.5, 0.6, 0.6, 4.5, 6.6).all("#brass").rot("x", -22.5, 4.125, 3.7, 3.6));
        a.add(box(7.65, 2.5, 0.6, 8.25, 4.5, 6.6).all("#brass").rot("x", -22.5, 4.125, 3.7, 3.6));
        for (double[] cs : new double[][]{{0.0, 0.0}, {7.35, 0.0}, {0.0, 6.3}, {7.35, 6.3}}) {
            a.add(box(cs[0], 4.5, cs[1], cs[0] + 0.9, 4.75, cs[1] + 0.9)
                    .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
        }
        // Subtle hoarfrost rime on console top lip
        a.add(box(5.7, 4.5, 6.62, 7.2, 4.68, 7.15)
                .only("#icicle", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
        // 3 recessed dark display windows framed in brass (viewer's left X=6.275, center X=4.125, viewer's right X=1.975)
        for (double wx : new double[]{6.275, 4.125, 1.975}) {
            a.add(box(wx - 0.85, 4.2, 4.0, wx + 0.85, 4.34, 5.8).only("#iron", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
            a.add(box(wx - 1.05, 4.2, 3.75, wx + 1.05, 4.55, 4.0)
                    .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
            a.add(box(wx - 1.05, 4.2, 5.8, wx + 1.05, 4.55, 6.05)
                    .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
            a.add(box(wx + 0.85, 4.2, 4.0, wx + 1.05, 4.55, 5.8)
                    .only("#brass", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
            a.add(box(wx - 1.05, 4.2, 4.0, wx - 0.85, 4.55, 5.8)
                    .only("#brass", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
        }
        // Console lower-left gear dial pad (rotating brass gear rendered by BER at X=6.3, Y_local=4.55, Z_local=2.0)
        a.add(box(5.5, 4.2, 1.2, 7.1, 4.38, 2.8)
                .only("#iron", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
        // Console glowing cyan button below middle/right window
        a.add(box(1.8, 4.2, 1.1, 3.8, 4.5, 2.9)
                .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));
        a.add(box(2.15, 4.5, 1.45, 3.45, 4.82, 2.55)
                .only("#gem_on", "north", "south", "east", "west", "up").rot("x", -22.5, 4.125, 3.7, 3.6));

        Models.model("analog_terminal", false, "hoist_copper",
                new String[][]{
                        {"copper", "hoist_copper"}, {"walnut", "hoist_walnut"}, {"brass", "hoist_brass"},
                        {"iron", "hoist_iron"}, {"icicle", "hoist_icicle"}, {"cryo_tube", "hoist_cryo_tube"},
                        {"back_panel", "hoist_back_panel"}, {"left_panel", "hoist_left_panel"},
                        {"rune_panel", "hoist_rune_panel"},
                        {"amethyst", "hoist_amethyst"}, {"gem_off", "hoist_gem_off"},
                        {"gem_on", "hoist_gem_on"}, {"bottom", "terminal_bottom"}
                },
                a.toArray(new Models.El[0]));

        // --- Crafting terminal: Cryo-Forge Workbench (warm copper + dark walnut + golden brass + Cryo-Source condenser + anvil/vise + 3x3 plate + frost rime)
        List<Models.El> c = new ArrayList<>();
        // 1. Roof (Y = 14.5..15.5) + brass corner caps + frost tufts + raised brass cross medallion + amethyst crystal
        c.add(box(0.0, 14.5, 0.0, 16.0, 15.5, 1.25).all("#copper"));
        c.add(box(0.0, 14.5, 14.75, 16.0, 15.5, 16.0).all("#copper"));
        c.add(box(0.0, 14.5, 1.25, 1.25, 15.5, 14.75).all("#copper"));
        c.add(box(14.75, 14.5, 1.25, 16.0, 15.5, 14.75).all("#copper"));
        c.add(box(1.25, 14.5, 1.25, 14.75, 15.45, 14.75).only("#walnut", "up", "down"));
        for (double[] cr : new double[][]{{0.0, 0.0}, {14.5, 0.0}, {0.0, 14.5}, {14.5, 14.5}}) {
            c.add(box(cr[0], 15.5, cr[1], cr[0] + 1.5, 15.85, cr[1] + 1.5).only("#brass", "north", "south", "east", "west", "up"));
        }
        c.add(box(1.5, 15.5, 0.05, 2.9, 15.72, 0.85).only("#icicle", "north", "south", "east", "west", "up"));
        c.add(box(13.1, 15.5, 0.05, 14.5, 15.72, 0.85).only("#icicle", "north", "south", "east", "west", "up"));
        c.add(box(0.05, 15.5, 13.1, 0.85, 15.72, 14.5).only("#icicle", "north", "south", "east", "west", "up"));
        // Roof 3x3 raised brass skylight grid + centered amethyst crystal (distinct from Hoist medallion)
        for (double[] gz : new double[][]{{3.2, 3.65}, {6.2, 6.65}, {9.35, 9.8}, {12.35, 12.8}}) {
            c.add(box(3.2, 15.45, gz[0], 12.8, 15.82, gz[1]).only("#brass", "north", "south", "east", "west", "up"));
        }
        for (double[] rz : new double[][]{{3.65, 6.2}, {6.65, 9.35}, {9.8, 12.35}}) {
            for (double[] gx : new double[][]{{3.2, 3.65}, {6.2, 6.65}, {9.35, 9.8}, {12.35, 12.8}}) {
                c.add(box(gx[0], 15.45, rz[0], gx[1], 15.82, rz[1]).only("#brass", "east", "west", "up"));
            }
        }
        for (int rr = 0; rr < 3; rr++) {
            double z0 = rr == 0 ? 3.65 : rr == 1 ? 6.65 : 9.8;
            double z1 = rr == 0 ? 6.20 : rr == 1 ? 9.35 : 12.35;
            for (int cc = 0; cc < 3; cc++) {
                double x0 = cc == 0 ? 3.65 : cc == 1 ? 6.65 : 9.8;
                double x1 = cc == 0 ? 6.20 : cc == 1 ? 9.35 : 12.35;
                if (rr == 1 && cc == 1) {
                    c.add(box(x0, 15.45, z0, x1, 15.96, z1).only("#amethyst", "north", "south", "east", "west", "up").glow(10));
                } else {
                    c.add(box(x0, 15.45, z0, x1, 15.62, z1).only("#iron", "up"));
                }
            }
        }

        // 2. Base / floor plinth (Y = 0..1) + 4 bottom brass corner caps + lower front rune plinth
        for (double[] bc : new double[][]{{14.5, 0.5, 1.4}, {14.5, 14.5, 1.4}, {0.0, 14.5, 1.4}, {0.0, 0.75, 1.0}}) {
            double dz = bc[1] == 0.75 ? 1.25 : 1.5;
            Models.El cap = box(bc[0], 0.0, bc[1], bc[0] + 1.5, bc[2], bc[1] + dz).all("#brass");
            face(cap, "down", "bottom", bc[0], bc[1], bc[0] + 1.5, bc[1] + dz);
            c.add(cap);
        }
        Models.El cBaseFloor = box(1.5, 0.0, 2.0, 14.5, 1.0, 14.5).only("#walnut", "up");
        face(cBaseFloor, "down", "bottom", 1.5, 2.0, 14.5, 14.5);
        c.add(cBaseFloor);
        Models.El cBaseSouth = box(1.5, 0.0, 14.5, 14.5, 1.0, 16.0).only("#copper", "north", "south", "up");
        face(cBaseSouth, "down", "bottom", 1.5, 14.5, 14.5, 16.0);
        c.add(cBaseSouth);
        Models.El cBaseEast = box(14.5, 0.0, 2.0, 16.0, 1.0, 14.5).only("#copper", "east", "west", "up");
        face(cBaseEast, "down", "bottom", 14.5, 2.0, 16.0, 14.5);
        c.add(cBaseEast);
        Models.El cBaseWest = box(0.0, 0.0, 2.0, 1.5, 1.0, 14.5).only("#copper", "north", "east", "west", "up");
        face(cBaseWest, "down", "bottom", 0.0, 2.0, 1.5, 14.5);
        c.add(cBaseWest);
        Models.El cBaseNorthL = box(12.0, 0.0, 0.75, 14.5, 1.0, 2.0).only("#copper", "north", "south", "up");
        face(cBaseNorthL, "down", "bottom", 12.0, 0.75, 14.5, 2.0);
        c.add(cBaseNorthL);
        Models.El cBaseNorthR = box(1.5, 0.0, 0.75, 4.0, 1.0, 2.0).only("#copper", "north", "south", "up");
        face(cBaseNorthR, "down", "bottom", 1.5, 0.75, 4.0, 2.0);
        c.add(cBaseNorthR);
        Models.El cRunePlinth = box(4.6, 0.0, 0.55, 11.4, 1.0, 2.0).only("#iron", "north", "south", "up");
        face(cRunePlinth, "down", "bottom", 4.6, 0.55, 11.4, 2.0);
        c.add(cRunePlinth);
        c.add(box(6.6, 0.25, 0.42, 9.4, 0.85, 0.55).only("#brass", "north", "east", "west", "up", "down"));
        for (double bx : new double[]{4.0, 11.4}) {
            Models.El brk = box(bx, 0.0, 0.45, bx + 0.6, 1.05, 2.0).only("#iron", "north", "south", "east", "west", "up");
            face(brk, "down", "bottom", bx, 0.45, bx + 0.6, 2.0);
            c.add(brk);
        }

        // 3. Copper corner posts (with 3D brass trim), distinct furnace back wall & tool-rack left wall, header + gear emblem
        c.add(box(14.5, 1.4, 14.5, 16.0, 14.5, 16.0).only("#copper", "north", "south", "east", "west"));
        c.add(box(0.0, 1.4, 14.5, 1.5, 14.5, 16.0).only("#copper", "north", "south", "east", "west"));
        Models.El forgeBack = box(1.5, 1.0, 14.5, 14.5, 14.5, 16.0).only("#walnut", "north");
        face(forgeBack, "south", "back_panel", 0, 0, 16, 16);
        c.add(forgeBack);
        // Twin dark-iron Cryo-Exhaust flue pipes & brass collars on back wall
        for (double px : new double[]{3.8, 11.2}) {
            c.add(box(px, 3.0, 16.0, px + 1.0, 13.5, 16.42).only("#iron", "south", "east", "west", "up", "down"));
            c.add(box(px - 0.15, 5.2, 16.0, px + 1.15, 5.8, 16.48).only("#brass", "south", "east", "west", "up", "down"));
            c.add(box(px - 0.15, 10.6, 16.0, px + 1.15, 11.2, 16.48).only("#brass", "south", "east", "west", "up", "down"));
        }
        // Front-left warm copper corner post with 3D brass mid-band collar (no stretched rune stripe)
        c.add(box(14.5, 1.4, 0.5, 16.0, 14.5, 2.0).only("#copper", "north", "south", "east", "west"));
        c.add(box(14.42, 7.0, 0.42, 16.08, 7.8, 2.08).only("#brass", "north", "south", "east", "west", "up", "down"));
        // Left (+X) exterior walnut wall with forge tool rack & bellows rail
        Models.El forgeLeft = box(14.5, 1.0, 2.0, 16.0, 14.5, 14.5).only("#walnut", "west");
        face(forgeLeft, "east", "left_panel", 0, 0, 16, 16);
        c.add(forgeLeft);
        c.add(box(15.85, 11.8, 2.5, 16.20, 12.6, 14.0).only("#brass", "north", "south", "east", "up", "down"));
        c.add(box(15.85, 2.4, 2.5, 16.20, 3.2, 14.0).only("#iron", "north", "south", "east", "up", "down"));
        // Lower right (-X) exterior walnut wall (recessed behind console edge)
        c.add(box(0.0, 1.0, 7.5, 1.25, 6.5, 14.5).only("#walnut", "north", "east", "west"));
        c.add(box(0.05, 1.0, 6.5, 1.25, 6.5, 7.5).only("#walnut", "north", "east", "west"));
        // Upper front header beam + centered brass gear emblem + slender front-right post (at Z=5.0..6.2)
        c.add(box(1.5, 13.8, 0.5, 14.5, 14.5, 1.50).only("#copper", "north", "south", "east", "west", "down"));
        c.add(box(13.5, 13.2, 0.65, 14.5, 13.8, 1.50).only("#copper", "north", "south", "west", "down"));
        c.add(box(0.0, 7.5, 5.0, 1.2, 14.5, 6.2).only("#copper", "north", "south", "east", "west"));
        // Centered brass gear emblem on header beam (shifted up for open headroom into forge bay)
        c.add(box(6.8, 13.2, 0.12, 9.2, 15.0, 0.50).only("#brass", "north", "east", "west", "up", "down"));
        c.add(box(6.4, 13.7, 0.16, 6.8, 14.5, 0.50).only("#brass", "north", "west", "up", "down"));
        c.add(box(9.2, 13.7, 0.16, 9.6, 14.5, 0.50).only("#brass", "north", "east", "up", "down"));
        c.add(box(7.6, 12.9, 0.16, 8.4, 13.2, 0.50).only("#brass", "north", "east", "west", "down"));
        c.add(box(7.6, 15.0, 0.16, 8.4, 15.35, 0.50).only("#brass", "north", "east", "west", "up"));
        c.add(box(7.6, 13.7, 0.04, 8.4, 14.5, 0.12).only("#iron", "north", "east", "west", "up", "down"));
        // 3 discreet corner icicles under roof eaves
        for (double[] ic : new double[][]{{14.6, 14.5, 0.18, 0.55, 0.95}, {1.6, 14.5, 0.18, 0.50, 0.85}, {0.18, 14.5, 14.3, 0.55, 0.95}}) {
            c.add(box(ic[0], ic[1] - ic[4] * 0.55, ic[2], ic[0] + ic[3], ic[1], ic[2] + ic[3])
                    .only("#icicle", "north", "south", "east", "west", "down"));
            c.add(box(ic[0] + ic[3] * 0.22, ic[1] - ic[4], ic[2] + ic[3] * 0.22,
                    ic[0] + ic[3] * 0.78, ic[1] - ic[4] * 0.55, ic[2] + ic[3] * 0.78)
                    .only("#icicle", "north", "south", "east", "west", "down"));
        }

        // 4. Upper Work Deck (Y = 6.5..7.5, Z = 5..14.5) + Frosted Iron Anvil + Brass Vise + Cryo-Source Condenser Bay
        c.add(box(0.0, 6.5, 5.0, 14.5, 7.5, 6.25).only("#copper", "north", "south", "west", "up", "down"));
        c.add(box(0.0, 6.5, 6.25, 1.25, 7.5, 14.5).only("#copper", "east", "west", "up", "down"));
        c.add(box(1.25, 6.5, 6.25, 14.5, 7.5, 14.5).only("#walnut", "up", "down"));
        // Dark-iron frosted anvil (X = 10.6..14.5, Y = 7.5..10.05, Z = 6.4..9.4)
        c.add(box(11.0, 7.5, 6.6, 13.8, 8.2, 9.2).only("#iron", "north", "south", "east", "west", "up"));
        c.add(box(11.5, 8.2, 7.1, 13.3, 8.9, 8.7).only("#iron", "north", "south", "east", "west"));
        c.add(box(10.8, 8.9, 6.4, 14.0, 9.85, 9.4).all("#iron"));
        c.add(box(14.0, 9.15, 7.1, 14.5, 9.80, 8.7).only("#iron", "north", "south", "west", "up", "down"));
        c.add(box(13.5, 9.80, 7.1, 14.5, 10.05, 8.7).only("#icicle", "north", "south", "west", "up"));
        // Golden brass mechanical vise (X = 7.25..10.7, Y = 7.5..10.2, Z = 6.8..9.0)
        c.add(box(9.0, 7.5, 6.9, 10.6, 8.5, 8.9).only("#iron", "north", "south", "east", "west", "up"));
        c.add(box(10.1, 8.5, 7.0, 10.7, 10.0, 8.8).all("#brass"));
        c.add(box(8.8, 8.5, 7.0, 9.4, 10.0, 8.8).all("#brass"));
        c.add(box(9.4, 9.0, 7.65, 10.1, 9.4, 8.15).only("#brass", "north", "south", "up", "down"));
        c.add(box(7.5, 9.0, 7.65, 8.8, 9.4, 8.15).only("#brass", "north", "south", "up", "down"));
        c.add(box(7.25, 8.3, 7.7, 7.5, 10.2, 8.1).all("#brass"));
        // Vertical frosted-glass Cryo-Source condenser tube inside brass collars + frost rims at upper right bay (X=0.95..2.85, Z=10.65..12.55)
        c.add(box(0.95, 7.5, 10.65, 2.85, 8.30, 12.55).only("#brass", "north", "south", "east", "west", "up"));
        c.add(box(1.02, 8.30, 10.72, 2.78, 8.48, 12.48).only("#icicle", "north", "south", "east", "west", "up"));
        c.add(box(0.95, 13.70, 10.65, 2.85, 14.5, 12.55).only("#brass", "north", "south", "east", "west", "down"));
        c.add(box(1.02, 13.52, 10.72, 2.78, 13.70, 12.48).only("#icicle", "north", "south", "east", "west", "down"));
        c.add(box(1.25, 8.48, 10.95, 2.55, 13.52, 12.25).only("#cryo_tube", "north", "south", "east", "west").glow(12));
        // Brass pipe feeding drive gear mount (BER draws rotating drive gear at X=2.45, Y=9.5, Z=8.9)
        c.add(box(1.6, 7.7, 8.8, 2.2, 8.2, 10.65).only("#brass", "east", "west", "up", "down"));
        c.add(box(1.6, 8.2, 8.7, 2.2, 9.6, 9.3).only("#brass", "north", "south", "east", "west", "up"));
        c.add(box(1.4, 7.5, 8.4, 2.05, 9.9, 9.4).only("#iron", "north", "south", "east", "west", "up"));

        // 5. Front-Left Sloped (-22.5 deg) 3x3 Brass-Inlaid Crafting Plate (X = 8.15..14.45, clear of left post/wall X >= 14.5, pivot (11.30, 3.7, 3.6))
        c.add(box(8.25, 1.0, 1.4, 14.35, 1.45, 6.4).only("#copper", "north", "south", "east", "west", "up"));
        c.add(box(8.25, 1.45, 5.2, 14.35, 3.85, 6.4).only("#copper", "north", "south", "east", "west", "up"));
        c.add(box(8.45, 2.5, 0.4, 14.15, 4.2, 6.4).all("#walnut").rot("x", -22.5, 11.30, 3.7, 3.6));
        c.add(box(8.15, 2.5, 0.0, 14.45, 4.5, 0.4).all("#brass").rot("x", -22.5, 11.30, 3.7, 3.6));
        c.add(box(8.15, 2.5, 6.4, 14.45, 4.5, 6.8).all("#brass").rot("x", -22.5, 11.30, 3.7, 3.6));
        c.add(box(8.15, 2.5, 0.4, 8.45, 4.5, 6.4).all("#brass").rot("x", -22.5, 11.30, 3.7, 3.6));
        c.add(box(14.15, 2.5, 0.4, 14.45, 4.5, 6.4).all("#brass").rot("x", -22.5, 11.30, 3.7, 3.6));
        for (double[] cs : new double[][]{{8.15, 0.0}, {13.70, 0.0}, {8.15, 6.05}, {13.70, 6.05}}) {
            c.add(box(cs[0], 4.5, cs[1], cs[0] + 0.75, 4.75, cs[1] + 0.75)
                    .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 11.30, 3.7, 3.6));
        }
        // 3x3 inlaid brass grid bars & 9 dark iron pocket floors (colX={13.13, 11.30, 9.47}, rowZ={5.31, 3.40, 1.49})
        for (double[] hz : new double[][]{{0.42, 0.66}, {2.32, 2.58}, {4.22, 4.48}, {6.14, 6.38}}) {
            c.add(box(8.47, 4.2, hz[0], 14.13, 4.52, hz[1])
                    .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 11.30, 3.7, 3.6));
        }
        for (double[] rz : new double[][]{{0.66, 2.32}, {2.58, 4.22}, {4.48, 6.14}}) {
            for (double[] vx : new double[][]{{8.47, 8.67}, {10.27, 10.51}, {12.09, 12.33}, {13.93, 14.13}}) {
                c.add(box(vx[0], 4.2, rz[0], vx[1], 4.52, rz[1])
                        .only("#brass", "east", "west", "up").rot("x", -22.5, 11.30, 3.7, 3.6));
            }
        }
        for (double rzc : new double[]{5.31, 3.40, 1.49}) {
            for (double cxc : new double[]{13.13, 11.30, 9.47}) {
                c.add(box(cxc - 0.78, 4.2, rzc - 0.80, cxc + 0.78, 4.32, rzc + 0.80)
                        .only("#iron", "up").rot("x", -22.5, 11.30, 3.7, 3.6));
            }
        }

        // 6. Front-Right Sloped (-22.5 deg) Interactive Console (X = 0..8.0, pivot (4.0, 3.7, 3.6))
        c.add(box(0.05, 1.0, 1.4, 7.95, 1.45, 6.4).only("#copper", "north", "south", "east", "west", "up"));
        c.add(box(0.05, 1.45, 5.2, 7.95, 3.85, 6.4).only("#copper", "north", "south", "east", "west", "up"));
        c.add(box(0.5, 2.5, 0.5, 7.5, 4.2, 6.3).all("#walnut").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(0.0, 2.5, 0.0, 8.0, 4.5, 0.5).all("#brass").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(0.0, 2.5, 6.3, 8.0, 4.5, 6.8).all("#brass").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(0.0, 2.5, 0.5, 0.5, 4.5, 6.3).all("#brass").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(7.5, 2.5, 0.5, 8.0, 4.5, 6.3).all("#brass").rot("x", -22.5, 4.0, 3.7, 3.6));
        for (double[] cs : new double[][]{{0.0, 0.0}, {7.1, 0.0}, {0.0, 5.9}, {7.1, 5.9}}) {
            c.add(box(cs[0], 4.5, cs[1], cs[0] + 0.9, 4.75, cs[1] + 0.9)
                    .only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        }
        c.add(box(5.4, 4.5, 6.32, 6.9, 4.68, 6.76)
                .only("#icicle", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        // Mini 3x3 cyan keypad tile (top-left of right console)
        Models.El keypad = box(5.15, 4.2, 3.9, 7.15, 4.52, 5.9)
                .only("#brass", "north", "south", "east", "west").rot("x", -22.5, 4.0, 3.7, 3.6).glow(10);
        face(keypad, "up", "keypad", 0, 0, 16, 16);
        c.add(keypad);
        // Bottom-left gear dial pad (rotating brass gear rendered by BER at X=6.15, Y_local=4.55, Z_local=2.0)
        c.add(box(5.35, 4.2, 1.2, 6.95, 4.38, 2.8)
                .only("#iron", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        // Top-right output preview window (center X=2.6, Z_local=4.75)
        c.add(box(1.35, 4.2, 3.65, 3.85, 4.34, 5.85).only("#iron", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(1.10, 4.2, 3.40, 4.10, 4.55, 3.65).only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(1.10, 4.2, 5.85, 4.10, 4.55, 6.10).only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(3.85, 4.2, 3.65, 4.10, 4.55, 5.85).only("#brass", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(1.10, 4.2, 3.65, 1.35, 4.55, 5.85).only("#brass", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        // Bottom-right glowing cyan button
        c.add(box(1.6, 4.2, 1.1, 3.6, 4.5, 2.9).only("#brass", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));
        c.add(box(1.95, 4.5, 1.45, 3.25, 4.82, 2.55).only("#gem_on", "north", "south", "east", "west", "up").rot("x", -22.5, 4.0, 3.7, 3.6));

        Models.model("crafting_terminal", false, "hoist_copper",
                new String[][]{
                        {"copper", "hoist_copper"}, {"walnut", "hoist_walnut"}, {"brass", "hoist_brass"},
                        {"iron", "hoist_iron"}, {"icicle", "hoist_icicle"}, {"cryo_tube", "hoist_cryo_tube"},
                        {"amethyst", "hoist_amethyst"}, {"gem_on", "hoist_gem_on"},
                        {"keypad", "forge_keypad"}, {"back_panel", "forge_back_panel"},
                        {"left_panel", "forge_left_panel"}, {"bottom", "terminal_bottom"}
                },
                c.toArray(new Models.El[0]));

        // --- Encoder: a 16x13x16 body and a punch card magazine on top
        List<Models.El> e = new ArrayList<>();
        e.add(body(16, 13, "pattern_encoder"));
        double[][] walls = {{2, 3, 14, 3.7}, {2, 12.3, 14, 13}};
        for (double[] w : walls) {
            Models.El wl = box(w[0], 13, w[1], w[2], 16, w[3]);
            for (String d : new String[]{"north", "south", "east", "west", "up"}) {
                face(wl, d, "hopper");
            }
            e.add(wl);
        }
        for (double[] w : new double[][]{{2, 3.7, 2.7, 12.3}, {13.3, 3.7, 14, 12.3}}) {
            Models.El wl = box(w[0], 13, w[1], w[2], 15.2, w[3]);
            for (String d : new String[]{"north", "south", "east", "west", "up"}) {
                face(wl, d, "hopper");
            }
            e.add(wl);
        }
        Models.El stack = box(2.7, 13, 3.7, 13.3, 15.6, 12.3);
        for (String d : new String[]{"north", "south", "east", "west", "up"}) {
            face(stack, d, "cards");
        }
        e.add(stack);
        Models.model("pattern_encoder", false, "pattern_encoder_front", tex("pattern_encoder", "hopper", "encoder_hopper", "cards", "encoder_cards"),
                e.toArray(new Models.El[0]));
        for (String n : new String[]{"analog_terminal", "crafting_terminal", "pattern_encoder"}) {
            Models.facing4(n, n);
            Models.item(n, n);
            Forge2.addDisplay(n, 135, 0.7);
        }
    }

    static void all() throws Exception {
        textures();
        models();
    }
}
