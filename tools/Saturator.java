import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Mana Saturator, a 3x3x2 multiblock (48x48x32 units): from the concept, a brass machine with rune panels, glass columns
 * of Source, a press over an anvil and a crystal on the top beam. The front, back and sides are big "pictures" cut
 * by block cells; on top of them three-dimensional details (columns, posts, the anvil, the crystal). The press, the Source level in the columns and
 * the item are drawn by {@code ManaSaturatorRenderer}. The cell shapes in Java ({@code SaturatorShapes}) must be kept in line with
 * the boxes of {@link #geometry()}.
 *
 * <pre>
 * heights (Y): plinth 0..3, wings 3..28, columns and press chamber 28..39, top beam 39..44, crystal 44..48
 * depth (Z): 0..32; the press chamber and the pedestal are in the front half (Z 2..14), the back half of the middle is a blind wall
 * </pre>
 */
final class Saturator {
    static final int K = Forge2.K;
    static final int[] BRASS = Paint.AGED_BRASS, BRONZE = Paint.BRONZE, IRON = Paint.IRON, CYAN = Paint.CYAN, VIOLET = Paint.VIOLET,
            FROST = Paint.FROST, COPPER = Paint.COPPER, CREAM = Paint.CREAM, AMBER = Terminals.AMBER;
    static final int RED = Paint.argb(255, 0xb02020);

    private static void agedBrassBlock(Paint p, double x0, double y0, double x1, double y1, long seed) {
        p.slab(x0, y0, x1, y1, BRASS, 2.9, 2);
        p.grain(x0, y0, x1, y1, 0.05, seed);
        double cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, r = Math.min(x1 - x0, y1 - y0) * 0.30;
        p.disc(cx, cy, r + 0.18, at(BRASS, 1.0));
        p.screw(cx, cy, r, BRASS, 0.5);
        for (double[] c : new double[][]{{x0 + 0.5, y0 + 0.5}, {x1 - 0.5, y0 + 0.5}, {x0 + 0.5, y1 - 0.5}, {x1 - 0.5, y1 - 0.5}}) {
            p.rivet(c[0], c[1], 0.28, BRASS);
        }
    }

    static int at(int[] r, double i) {
        return Paint.at(r, i);
    }

    static int rgb(int c) {
        return Paint.rgb(c);
    }

    static int argb(int a, int c) {
        return Paint.argb(a, c);
    }

    // ================================================================================================ detail "bricks"
    static void runeTablet(Paint p, double x0, double y0, double x1, double y1, int[] glyphs) {
        p.slab(x0, y0, x1, y1, BRASS, 3.0, 1);
        p.slab(x0 + 0.6, y0 + 0.6, x1 - 0.6, y1 - 0.6, IRON, 0.8, 1);
        p.glowRect(x0 + 0.8, y0 + 0.8, x1 - 0.8, y1 - 0.8, 0.7, at(VIOLET, 3.5), 60);
        double h = y1 - y0 - 1.8, w = (x1 - x0 - 1.4) / glyphs.length;
        for (int i = 0; i < glyphs.length; i++) {
            p.rune(x0 + 0.9 + i * w + w * 0.18, y0 + 0.9, h, glyphs[i], at(VIOLET, 5.4), at(VIOLET, 3.0));
        }
        for (double[] c : new double[][]{{x0 + 0.3, y0 + 0.3}, {x1 - 0.3, y0 + 0.3}, {x0 + 0.3, y1 - 0.3}, {x1 - 0.3, y1 - 0.3}}) {
            p.rivet(c[0], c[1], 0.16, BRASS);
        }
    }

    /** A window with gears and a copper golem working behind the glass. */
    static void golemWindow(Paint p, double x0, double y0, double x1, double y1) {
        p.slab(x0, y0, x1, y1, BRASS, 2.8, 1);
        p.slab(x0 + 0.5, y0 + 0.5, x1 - 0.5, y1 - 0.5, IRON, 0.7, 1);
        double cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
        p.gear(x0 + 1.5, y0 + 1.7, 1.1, 8, 0.2, BRASS, 3.0);
        p.gear(x1 - 1.6, y0 + 2.0, 1.4, 9, 0.4, COPPER, 3.0);
        // golem: a square head with an antenna, a body, arms
        double gx = cx - 0.2, gy = y1 - 3.4;
        p.slab(gx - 0.7, gy, gx + 0.7, gy + 1.0, COPPER, 3.4, 1);
        p.rect(gx - 0.1, gy - 0.5, gx + 0.1, gy, at(COPPER, 4.5));
        p.disc(gx - 0.35, gy + 0.4, 0.14, rgb(0x050607));
        p.disc(gx + 0.35, gy + 0.4, 0.14, rgb(0x050607));
        p.slab(gx - 0.9, gy + 1.0, gx + 0.9, gy + 2.2, COPPER, 2.8, 1);
        p.rect(gx - 1.3, gy + 1.1, gx - 0.9, gy + 2.0, at(COPPER, 2.4));
        p.rect(gx + 0.9, gy + 1.1, gx + 1.3, gy + 2.0, at(COPPER, 2.4));
        p.rect(x0 + 0.6, y0 + 0.6, x1 - 0.6, y0 + 0.75, argb(110, 0xE0F4FF));
        p.line(x0 + 0.7, y1 - 1.6, x0 + 2.0, y0 + 0.9, 0.18, argb(70, 0xFFFFFF));
    }

    /** Left and right panels: a big rune square in a carved frame. */
    static void wingPanel(Paint p, double x0, int glyph, long seed) {
        double x1 = x0 + 16, y0 = 20, y1 = 45;
        Forge2.beam(p, x0, y0, x1, y1, 2.5, false, seed);
        p.grain(x0, y0, x1, y1, 0.04, seed + 1);
        // cornice, the top edge
        p.slab(x0, y0, x1, y0 + 1.7, BRASS, 2.95, 1);
        for (double x = x0 + 1.3; x < x1; x += 2.9) {
            p.rivet(x, y0 + 0.85, 0.2, BRASS);
        }
        // frame
        p.slab(x0 + 2.0, y0 + 3.0, x1 - 2.0, y1 - 5.4, BRASS, 2.7, 1);
        p.slab(x0 + 2.7, y0 + 3.7, x1 - 2.7, y1 - 6.1, IRON, 0.8, 1);
        p.grain(x0 + 2.7, y0 + 3.7, x1 - 2.7, y1 - 6.1, 0.07, seed + 2);
        double cx = x0 + 8, cy = (y0 + 3.7 + y1 - 6.1) / 2;
        // carved pattern: a rhombus of thin light lines and a ring
        double r = 4.4;
        for (int i = 0; i < 4; i++) {
            double a0 = i * Math.PI / 2 + Math.PI / 4, a1 = a0 + Math.PI / 2;
            p.line(cx + Math.cos(a0) * r, cy + Math.sin(a0) * r, cx + Math.cos(a1) * r, cy + Math.sin(a1) * r, 0.16, at(IRON, 3.3));
        }
        p.ring(cx, cy, 3.4, 3.55, at(IRON, 3.0));
        p.glowRect(cx - 1.6, cy - 3.0, cx + 1.6, cy + 3.0, 1.6, at(VIOLET, 3.4), 80);
        p.rune(cx - 1.6, cy - 3.0, 6.0, glyph, at(VIOLET, 5.8), at(VIOLET, 3.2));
        // corner bolts of the frame and a bottom plate with a gauge
        for (double[] c : new double[][]{{x0 + 3.3, y0 + 4.3}, {x1 - 3.3, y0 + 4.3}, {x0 + 3.3, y1 - 6.7}, {x1 - 3.3, y1 - 6.7}}) {
            p.screw(c[0], c[1], 0.45, BRASS, c[0]);
        }
        p.slab(x0 + 2.0, y1 - 4.4, x1 - 2.0, y1 - 0.6, BRASS, 2.6, 1);
        p.slab(x0 + 2.6, y1 - 3.8, x1 - 2.6, y1 - 1.2, IRON, 0.9, 1);
        p.gauge(cx - 2.3, y1 - 2.5, 1.0, glyph * 7 % 100 + 40, RED);
        p.gauge(cx + 2.3, y1 - 2.5, 1.0, 130 - glyph * 5 % 60, RED);
        // frost on the cornice and icicles
        p.frostLine(x0, x1, y0 - 0.1, 0.7, seed + 3);
        p.icicle(x0 + 3.0, y0 + 1.7, 1.3, 0.55);
        p.icicle(x1 - 4.0, y0 + 1.7, 1.7, 0.55);
    }

    /** The central box (a dense pipe): an inlet for the network pipe, a window with a golem, gauges. */
    static void crate(Paint p) {
        double x0 = 16, x1 = 32, y0 = 32, y1 = 45;
        Forge2.beam(p, x0, y0, x1, y1, 2.4, true, 1101);
        p.grain(x0, y0, x1, y1, 0.05, 1102);
        p.slab(x0, y0, x1, y0 + 1.5, BRASS, 2.95, 1);
        for (double x = x0 + 1.2; x < x1; x += 2.6) {
            p.rivet(x, y0 + 0.75, 0.2, BRASS);
        }
        // inlet: a brass ring with a teal rim and a dark hole (the network pipe connects here)
        // the inlet is compact (6.4 units): the window with the golem on the left and the gauges on the right stay open
        double cx = 24, cy = 40;
        p.disc(cx, cy, 3.2, at(BRASS, 1.1));
        p.sphere(cx, cy, 3.05, BRASS, 0.25, 0.95);
        p.ring(cx, cy, 2.3, 2.45, at(BRASS, 5.0));
        p.disc(cx, cy, 2.2, rgb(0x061419));
        p.ring(cx, cy, 1.9, 2.1, at(CYAN, 4.8));
        p.glowRect(cx - 1.9, cy - 1.9, cx + 1.9, cy + 1.9, 0.4, at(CYAN, 3.2), 40);
        p.disc(cx, cy, 1.6, rgb(0x040a0d));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            p.screw(cx + Math.cos(a) * 2.7, cy + Math.sin(a) * 2.7, 0.22, BRASS, a);
        }
        // window and instruments on the sides
        golemWindow(p, x0 + 0.9, y0 + 3.2, x0 + 4.7, y1 - 2.0);
        p.gauge(x1 - 2.6, y0 + 5.6, 1.35, 60, RED);
        p.gauge(x1 - 2.6, y0 + 9.7, 1.1, 130, RED);
        p.slab(x1 - 4.1, y1 - 2.6, x1 - 1.2, y1 - 1.5, BRASS, 3.0, 1);
        // corner plates
        for (double[] c : new double[][]{{x0, y1 - 2.0}, {x1 - 2.0, y1 - 2.0}}) {
            agedBrassBlock(p, c[0], c[1], c[0] + 2.0, c[1] + 2.0, (long) c[0]);
        }
        p.frostLine(x0, x1, y0 + 1.5, 0.45, 1103);
    }

    static void beamFront(Paint p) {
        double y0 = 4, y1 = 9;
        Forge2.beam(p, 0, y0, 48, y1, 2.9, true, 1001);
        p.slab(4.4, y0 + 0.9, 43.6, y1 - 0.9, BRONZE, 1.6, 1);
        Forge2.frieze(p, 4.6, 43.4, y0 + 0.9, y1 - 0.9, 2.1);
        agedBrassBlock(p, 0, y0, 4.4, y1, 1002);
        agedBrassBlock(p, 43.6, y0, 48, y1, 1003);
        // gauges at the ends and a rune plate in the middle
        p.slab(7.2, y0 + 0.2, 13.0, y1 - 0.2, BRASS, 3.0, 1);
        p.gauge(10.1, (y0 + y1) / 2, 2.0, 72, RED);
        p.slab(35.0, y0 + 0.2, 40.8, y1 - 0.2, BRASS, 3.0, 1);
        p.gauge(37.9, (y0 + y1) / 2, 2.0, 118, RED);
        runeTablet(p, 18.5, y0 + 0.3, 29.5, y1 - 0.3, new int[]{1, 12, 8, 16});
        p.frostLine(0, 48, y0 - 0.05, 0.8, 1004);
        for (double x : new double[]{6.0, 15.0, 33.0, 42.0}) {
            p.icicle(x, y1, 1.2 + (x % 3) * 0.5, 0.6);
        }
    }

    static void plinthFront(Paint p) {
        double y0 = 45, y1 = 48;
        Forge2.beam(p, 0, y0, 48, y1, 2.6, true, 1011);
        p.slab(3.8, y0 + 0.5, 44.2, y1 - 0.5, BRONZE, 1.5, 1);
        Forge2.frieze(p, 4.0, 44.0, y0 + 0.5, y1 - 0.5, 1.9);
        agedBrassBlock(p, 0, y0, 3.8, y1, 1012);
        agedBrassBlock(p, 44.2, y0, 48, y1, 1013);
        for (double x : new double[]{8.0, 21.8, 35.6}) {
            p.slab(x, y0 + 0.2, x + 4.6, y1 - 0.2, BRASS, 3.0, 1);
            p.slab(x + 0.6, y0 + 0.7, x + 4.0, y1 - 0.7, IRON, 0.9, 1);
            p.rune(x + 1.55, y0 + 0.8, 1.4, (int) x, at(VIOLET, 5.4), at(VIOLET, 3.0));
        }
    }

    static Paint frontElevation() {
        Paint p = new Paint(48, 48, K);
        p.slab(0, 0, 48, 48, IRON, 1.4, 1);
        beamFront(p);
        wingPanel(p, 0, 1, 1021);
        wingPanel(p, 32, 12, 1031);
        crate(p);
        plinthFront(p);
        return p;
    }

    // ================================================================================================ back
    static void fan(Paint p, double cx, double cy, double r) {
        p.slab(cx - r - 0.9, cy - r - 0.9, cx + r + 0.9, cy + r + 0.9, BRASS, 2.6, 1);
        p.slab(cx - r - 0.4, cy - r - 0.4, cx + r + 0.4, cy + r + 0.4, IRON, 0.8, 1);
        p.disc(cx, cy, r, at(BRASS, 1.2));
        p.ring(cx, cy, r - 0.45, r, at(BRASS, 4.4));
        // the impeller turns: two of seven blades per cycle
        p.animate(cx - r + 0.5, cy - r + 0.5, cx + r - 0.5, cy + r - 0.5, (q, t) -> {
            q.disc(cx, cy, r - 0.5, rgb(0x050607));
            for (int b = 0; b < 7; b++) {
                double a0 = b * 2 * Math.PI / 7 + t * 2 * Math.PI * 2 / 7;
                for (double rr = 0.9; rr < r - 0.6; rr += 0.08) {
                    double a = a0 + rr * 0.42;
                    q.disc(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr, 0.28 + rr * 0.06, Paint.ramp(IRON, 0.35 + 0.35 * (rr / r) + 0.1 * Math.sin(a * 2)));
                }
            }
            for (double rr = 1.8; rr < r - 0.5; rr += 1.7) {
                q.ring(cx, cy, rr, rr + 0.1, argb(150, 0x000000));
            }
            q.sphere(cx, cy, 0.8, BRASS, 0.3, 1.0);
            q.disc(cx, cy, 0.25, at(IRON, 0.1));
        });
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + Math.PI / 4;
            p.screw(cx + Math.cos(a) * (r + 0.1) * 1.18, cy + Math.sin(a) * (r + 0.1) * 1.18, 0.34, BRASS, a);
        }
    }

    /** A brass pipe with glowing windows: the windows blink in random order (every pipe has its own pattern). */
    static void pipeRun(Paint p, double x, double y0, double y1, long seed) {
        p.slab(x, y0, x + 1.3, y1, BRASS, 2.4, 1);
        Random r = new Random(seed);
        List<Double> ys = new ArrayList<>();
        for (double y = y0 + 1.0 + r.nextDouble(); y < y1 - 2.0; y += 4.2 + r.nextDouble() * 1.4) {
            ys.add(y);
        }
        int salt = (int) (seed % 1000);
        p.animate(x - 0.2, y0, x + 1.5, y1, (q, t) -> {
            for (int i = 0; i < ys.size(); i++) {
                double y = ys.get(i);
                boolean on = CabBack.blink(t, salt * 7 + i, 8);
                q.rect(x + 0.3, y, x + 1.0, y + 1.7, rgb(0x061a20));
                q.rect(x + 0.4, y + 0.12, x + 0.9, y + 1.58, at(CYAN, on ? 4.6 : 1.8));
                if (on) {
                    q.glowRect(x + 0.4, y + 0.12, x + 0.9, y + 1.58, 0.5, at(CYAN, 3.5), 70);
                }
            }
            for (double y = y0 + 3.0; y < y1 - 1.0; y += 7.5) {
                q.slab(x - 0.2, y, x + 1.5, y + 0.6, BRASS, 3.5, 1);
            }
        });
    }

    /**
     * A network socket drawn right on the wall (at the back and on the sides): a 10x10 brass square with a ring, a teal rim
     * and a dark hole, like the front inlet, only flush.
     */
    static void portAt(Paint p, double cx, double cy) {
        double s = 10.0 / 16.0;
        p.slab(cx - 5, cy - 5, cx + 5, cy + 5, BRASS, 2.8, 1);
        p.disc(cx, cy, 7.4 * s, at(BRASS, 1.1));
        p.sphere(cx, cy, 7.2 * s, BRASS, 0.25, 0.95);
        p.ring(cx, cy, 5.2 * s, 5.5 * s, at(BRASS, 5.0));
        p.disc(cx, cy, 5.0 * s, rgb(0x061419));
        p.ring(cx, cy, 4.3 * s, 4.7 * s, at(CYAN, 4.8));
        p.glowRect(cx - 4.2 * s, cy - 4.2 * s, cx + 4.2 * s, cy + 4.2 * s, 0.6, at(CYAN, 3.2), 45);
        p.disc(cx, cy, 3.6 * s, rgb(0x040a0d));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            p.screw(cx + Math.cos(a) * 6.3 * s, cy + Math.sin(a) * 6.3 * s, 0.32, BRASS, a);
        }
        for (double[] c : new double[][]{{cx - 4.4, cy - 4.4}, {cx + 4.4, cy - 4.4}, {cx - 4.4, cy + 4.4}, {cx + 4.4, cy + 4.4}}) {
            p.rivet(c[0], c[1], 0.3, BRASS);
        }
    }

    static Paint backElevation() {
        Paint p = new Paint(48, 48, K);
        p.slab(0, 0, 48, 48, IRON, 1.4, 1);
        p.grain(0, 0, 48, 48, 0.06, 1201);
        beamFront(p);
        p.rect(18.5, 4.3, 29.5, 8.7, rgb(0x0a0c10));
        runeTablet(p, 18.5, 4.3, 29.5, 8.7, new int[]{13, 4, 17, 0});
        plinthFront(p);
        // frame posts at the edges and between the sections
        for (double x : new double[]{0, 15.8, 31.2, 46.8}) {
            Forge2.beam(p, x, 9, x + 1.2, 45, 2.9, false, (long) (1210 + x));
        }
        // left section: a big fan over a grate, gears on top
        p.gear(8.0, 14.4, 4.4, 14, 0.1, BRASS, 3.0);
        p.gear(12.8, 18.2, 2.2, 9, 0.35, COPPER, 3.0);
        p.gear(3.3, 18.0, 1.7, 8, 0.2, COPPER, 2.8);
        fan(p, 8.0, 31.0, 5.4);
        Terminals.vent(p, 2.8, 40.0, 13.4, 43.4, 3);
        // middle: louvres, a rune plate, an amber screen higher up, the network socket at the bottom
        p.slab(17.6, 10.0, 30.4, 18.2, BRASS, 2.6, 1);
        p.rect(18.2, 10.6, 29.8, 17.6, rgb(0x050607));
        for (int i = 0; i < 5; i++) {
            double y = 10.6 + i * (7.0 / 5);
            p.slab(18.2, y + 0.2, 29.8, y + 0.2 + 7.0 / 5 * 0.6, IRON, 3.2, 1);
        }
        runeTablet(p, 18.0, 19.2, 30.0, 24.2, new int[]{0, 12, 16, 8, 3});
        // amber screen and a row of lamps
        p.slab(18.0, 25.2, 30.0, 31.6, BRASS, 2.8, 1);
        // the amber screen "counts": the bars dance, each at its own integer tempo; the lamps under it wink
        Random r = new Random(1221);
        double[] base = new double[14], amp = new double[14], ph = new double[14];
        int[] fq = new int[14];
        for (int i = 0; i < 14; i++) {
            base[i] = 1.2 + r.nextDouble() * 2.2;
            amp[i] = 0.5 + r.nextDouble() * 1.3;
            ph[i] = r.nextDouble() * Math.PI * 2;
            fq[i] = 1 + r.nextInt(4);
        }
        p.animate(18.6, 25.8, 29.4, 33.4, (q, t) -> {
            q.rect(18.6, 25.8, 29.4, 31.0, rgb(0x1d1004));
            for (int i = 0; i < 14; i++) {
                double h = Math.max(0.3, Math.min(4.4, base[i] + amp[i] * Math.sin(2 * Math.PI * fq[i] * t + ph[i])));
                double bx = 19.1 + i * 0.72;
                q.rect(bx, 30.5 - h, bx + 0.5, 30.5, at(AMBER, 3.6 + h / 5 * 2));
            }
            q.glowRect(18.8, 26.0, 29.2, 30.8, 0.5, at(AMBER, 3.0), 40);
            for (int i = 0; i < 6; i++) {
                q.disc(19.6 + i * 2.0, 32.8, 0.42, at(AMBER, CabBack.blink(t, 40 + i, 8) ? 5.0 : 2.0));
            }
        });
        portAt(p, 24.0, 39.5);
        // right section: three pipes with teal energy, gauges, a valve
        for (double x : new double[]{34.2, 38.4, 42.6}) {
            pipeRun(p, x, 10.0, 44.0, (long) x);
        }
        p.gauge(37.2, 17.0, 1.7, 70, RED);
        p.gauge(41.4, 28.5, 1.5, 125, RED);
        p.disc(36.1, 38.0, 1.6, at(BRASS, 1.2));
        p.ring(36.1, 38.0, 1.2, 1.55, at(BRASS, 4.5));
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 4;
            p.line(36.1 - Math.cos(a) * 1.35, 38.0 - Math.sin(a) * 1.35, 36.1 + Math.cos(a) * 1.35, 38.0 + Math.sin(a) * 1.35, 0.2, at(BRASS, 4.0));
        }
        p.sphere(36.1, 38.0, 0.4, BRASS, 0.4, 1.0);
        p.frostLine(33.0, 47.0, 9.2, 0.6, 1222);
        return p;
    }

    // ================================================================================================ sides (a 32 x 48 picture)
    /** The left side: u grows towards the front, so the left edge of the picture is the back of the machine. */
    static Paint sideLeft() {
        Paint p = new Paint(32, 48, K);
        p.slab(0, 0, 32, 48, IRON, 1.4, 1);
        Forge2.beam(p, 0, 4, 32, 9, 2.9, true, 1301);
        p.slab(1.0, 4.9, 31.0, 8.1, BRONZE, 1.6, 1);
        Forge2.frieze(p, 1.2, 30.8, 4.9, 8.1, 2.1);
        Forge2.beam(p, 0, 45, 32, 48, 2.6, true, 1302);
        // wing: a frame with a grate and gauges higher up, the network socket at the bottom of the back half
        Forge2.beam(p, 0, 20, 32, 45, 2.5, true, 1303);
        p.grain(0, 20, 32, 45, 0.04, 1304);
        p.slab(0, 20, 32, 21.7, BRASS, 2.95, 1);
        p.slab(2.0, 23.0, 30.0, 33.0, BRASS, 2.7, 1);
        p.slab(2.7, 23.7, 29.3, 32.3, IRON, 0.8, 1);
        Terminals.vent(p, 4.0, 25.0, 20.0, 31.0, 5);
        p.gauge(23.6, 28.0, 1.6, 70, RED);
        p.gauge(27.4, 28.0, 1.4, 120, RED);
        // back edge: a brass post and a piece of the back wall above the wing (Z 28..32 right to left from 0)
        p.slab(0, 9, 4.0, 20, IRON, 1.0, 1);
        p.gear(2.0, 14.0, 1.8, 8, 0.2, BRASS, 3.0);
        portAt(p, 8.0, 39.5);
        pipeRun(p, 20.0, 35.0, 44.4, 1305);
        pipeRun(p, 25.0, 35.0, 44.4, 1307);
        p.rect(14.0, 33.8, 32, 34.3, at(BRASS, 4.2));
        p.frostLine(0, 32, 19.9, 0.7, 1306);
        return p;
    }

    /** The right side: u grows towards the back, the left edge of the picture is the front. */
    static Paint sideRight() {
        Paint p = new Paint(32, 48, K);
        p.slab(0, 0, 32, 48, IRON, 1.4, 1);
        Forge2.beam(p, 0, 4, 32, 9, 2.9, true, 1311);
        p.slab(1.0, 4.9, 31.0, 8.1, BRONZE, 1.6, 1);
        Forge2.frieze(p, 1.2, 30.8, 4.9, 8.1, 2.1);
        Forge2.beam(p, 0, 45, 32, 48, 2.6, true, 1312);
        Forge2.beam(p, 0, 20, 32, 45, 2.5, true, 1313);
        p.grain(0, 20, 32, 45, 0.04, 1314);
        p.slab(0, 20, 32, 21.7, BRASS, 2.95, 1);
        p.slab(2.0, 23.0, 30.0, 33.0, BRASS, 2.7, 1);
        p.slab(2.7, 23.7, 29.3, 32.3, IRON, 0.8, 1);
        // rune plates and pipes higher up, the network socket at the bottom of the back half
        runeTablet(p, 4.0, 24.2, 14.0, 27.8, new int[]{4, 11});
        runeTablet(p, 4.0, 28.4, 14.0, 32.0, new int[]{16, 0});
        for (double x : new double[]{17.0, 21.0, 25.0}) {
            pipeRun(p, x, 23.8, 32.3, (long) x * 3);
        }
        p.slab(28.0, 9, 32, 20, IRON, 1.0, 1);
        p.gear(30.0, 14.0, 1.8, 8, 0.5, COPPER, 3.0);
        portAt(p, 24.0, 39.5);
        pipeRun(p, 6.0, 35.0, 44.4, 1315);
        pipeRun(p, 11.0, 35.0, 44.4, 1317);
        p.rect(0, 33.8, 18.0, 34.3, at(BRASS, 4.2));
        p.frostLine(0, 32, 19.9, 0.7, 1316);
        return p;
    }

    // ================================================================================================ shared tiles
    static Paint brassTile() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, Paint.AGED_BRASS, 2.8, 1);
        p.streaks(0.3, 0.3, 15.7, 15.7, 0.07, 131, true);
        p.grain(0, 0, 16, 16, 0.04, 132);
        return p;
    }

    static Paint bronzeTile() {
        Paint p = new Paint(16, 16, K);
        Forge2.beam(p, 0, 0, 16, 16, 2.7, true, 1401);
        p.slab(1.0, 1.0, 15.0, 15.0, BRONZE, 2.2, 1);
        for (double[] c : new double[][]{{2.2, 2.2}, {13.8, 2.2}, {2.2, 13.8}, {13.8, 13.8}}) {
            p.rivet(c[0], c[1], 0.4, BRASS);
        }
        Carve.filigree(p, 3.2, 3.2, 12.8, 12.8, 2.2, at(BRASS, 3.3), at(BRASS, 5.2));
        Carve.sigil(p, 8, 8, 2.6, at(BRONZE, 0.4), at(CYAN, 4.6));
        return p;
    }


    static Paint darkTile() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.2, 1);
        p.grain(0, 0, 16, 16, 0.07, 1411);
        return p;
    }

    /** Wing deck (top): a brass plate with a rune circle and snow along the edge. */
    static Paint deckTile() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 2.8, 1);
        p.streaks(0.3, 0.3, 15.7, 15.7, 0.07, 1421, true);
        p.slab(1.5, 1.5, 14.5, 14.5, IRON, 0.9, 1);
        p.ring(8, 8, 4.2, 4.5, at(VIOLET, 4.5));
        p.glowRect(6, 6, 10, 10, 1.4, at(VIOLET, 3.2), 60);
        for (double[] c : new double[][]{{0.8, 0.8}, {15.2, 0.8}, {0.8, 15.2}, {15.2, 15.2}}) {
            p.rivet(c[0], c[1], 0.35, BRASS);
        }
        p.frostLine(0, 16, 0, 0.8, 1422);
        return p;
    }

    /** Top of the beam: bronze sheets, vent slots, frost. */
    /**
     * The roof over the whole machine (48 x 32 units, cut into the six cells by {@link Big3.Face#colDep}): one even bronze deck with a
     * single grid of rivets running across the block joints, the five same louvred vents for the Cooling Co-Processors and a rune ring
     * round the crystal of the owner cell. Every piece is symmetric in its cell (no rim, no frost bands, no seams on the joints), so
     * the deck reads the same from every side and the blocks under it do not show.
     */
    static Paint roof() {
        Paint p = new Paint(48, 32, K);
        p.slab(0, 0, 48, 32, BRONZE, 2.3, 0);
        p.grain(0, 0, 48, 32, 0.04, 1441);
        for (double x = 2; x < 48; x += 4) {
            for (double z = 2; z < 32; z += 4) {
                p.screw(x, z, 0.35, BRASS, x + z);
            }
        }
        for (int c = 0; c < 3; c++) {
            for (int d = 0; d < 2; d++) {
                if (c == 1 && d == 0) {
                    continue;
                }
                double cx = 16 * c + 8, cz = 16 * d + 8;
                p.slab(cx - 4.2, cz - 4.2, cx + 4.2, cz + 4.2, BRASS, 3.0, 1);
                Terminals.vent(p, cx - 3.5, cz - 3.5, cx + 3.5, cz + 3.5, 5);
            }
        }
        p.ring(24, 8, 5.6, 6.2, at(VIOLET, 3.2));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            double x = 24 + Math.cos(a) * 5.9, z = 8 + Math.sin(a) * 5.9;
            p.glowRect(x - 0.25, z - 0.25, x + 0.25, z + 0.25, 0.01, at(VIOLET, 5.2), 255);
        }
        return p;
    }

    /** Anvil: a brass plate with a purple ring of runes and a dark centre under the item. */
    static Paint anvilTop() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 2.8, 1);
        p.slab(1.0, 1.0, 15.0, 15.0, IRON, 0.7, 1);
        p.discFn(8, 8, 5.6, (u, v) -> Paint.ramp(VIOLET, 0.08 + 0.15 * (1 - Math.hypot(u - 8, v - 8) / 5.6)));
        p.ring(8, 8, 5.0, 5.4, at(VIOLET, 5.0));
        p.ring(8, 8, 3.2, 3.4, at(VIOLET, 3.5));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            p.rune(8 + Math.cos(a) * 4.2 - 0.3, 8 + Math.sin(a) * 4.2 - 0.6, 1.2, i * 2 + 1, at(VIOLET, 5.8), 0);
        }
        p.glowRect(6.5, 6.5, 9.5, 9.5, 1.8, at(VIOLET, 3.4), 70);
        for (double[] c : new double[][]{{1.0, 1.0}, {15.0, 1.0}, {1.0, 15.0}, {15.0, 15.0}}) {
            p.rivet(c[0], c[1], 0.4, BRASS);
        }
        // cold edge: a bluish film over the frame and frost grown from the edges
        p.tint(0, 0, 16, 1.0, argb(110, 0x9fd4f0));
        p.tint(0, 15.0, 16, 16, argb(110, 0x9fd4f0));
        p.tint(0, 1.0, 1.0, 15.0, argb(110, 0x9fd4f0));
        p.tint(15.0, 1.0, 16, 15.0, argb(110, 0x9fd4f0));
        p.frostLine(0, 16, 0, 0.6, 1461);
        p.frostLine(0, 16, 15.3, 0.45, 1462);
        rime(p, 1471, 0, 0, 16, 16, 9);
        return p;
    }

    /** Rime "stars": short white crosses with a light blue halo, thicker near the edges of the rectangle. */
    static void rime(Paint p, long seed, double x0, double y0, double x1, double y1, int count) {
        Random r = new Random(seed);
        for (int i = 0; i < count; i++) {
            double t = r.nextDouble(), s = 0.35 + r.nextDouble() * 0.45;
            // closer to the edge: pick a side and press against it
            double x, y;
            switch (r.nextInt(4)) {
                case 0 -> {
                    x = x0 + t * (x1 - x0);
                    y = y0 + 0.4 + r.nextDouble() * 1.6;
                }
                case 1 -> {
                    x = x0 + t * (x1 - x0);
                    y = y1 - 0.4 - r.nextDouble() * 1.6;
                }
                case 2 -> {
                    x = x0 + 0.4 + r.nextDouble() * 1.6;
                    y = y0 + t * (y1 - y0);
                }
                default -> {
                    x = x1 - 0.4 - r.nextDouble() * 1.6;
                    y = y0 + t * (y1 - y0);
                }
            }
            p.line(x - s, y, x + s, y, 0.22, argb(170, 0xE8F8FF));
            p.line(x, y - s, x, y + s, 0.22, argb(170, 0xE8F8FF));
            p.line(x - s * 0.6, y - s * 0.6, x + s * 0.6, y + s * 0.6, 0.15, argb(110, 0xB6E0F2));
            p.line(x - s * 0.6, y + s * 0.6, x + s * 0.6, y - s * 0.6, 0.15, argb(110, 0xB6E0F2));
        }
    }

    /** The pedestal rod: dark iron, a column of glowing runes in a brass frame, teal veins and frost. */
    static Paint pedestal() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.3, 1);
        p.grain(0, 0, 16, 16, 0.07, 1491);
        p.slab(5.2, 1.2, 10.8, 14.8, BRASS, 2.7, 1);
        p.slab(5.8, 1.8, 10.2, 14.2, IRON, 0.6, 1);
        p.glowRect(6.2, 2.2, 9.8, 13.8, 0.8, at(VIOLET, 3.2), 55);
        for (int i = 0; i < 3; i++) {
            p.rune(7.0, 2.6 + i * 3.8, 3.0, 5 + i * 6, at(VIOLET, 5.6), at(VIOLET, 3.0));
        }
        for (double x : new double[]{2.2, 13.2}) {
            p.rect(x, 0.5, x + 0.6, 15.5, rgb(0x061a20));
            p.rect(x + 0.15, 0.6, x + 0.45, 15.4, at(CYAN, 4.2));
            p.glowRect(x + 0.15, 0.6, x + 0.45, 15.4, 0.4, at(CYAN, 3.4), 60);
        }
        p.frostLine(0, 16, 0, 0.7, 1492);
        rime(p, 1493, 0, 0, 16, 16, 6);
        return p;
    }

    /** Top of the pedestal base: bronze, a ring of runes around the rod, brass bolts. */
    static Paint pedestalBase() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRONZE, 2.4, 1);
        p.grain(0, 0, 16, 16, 0.05, 1494);
        p.ring(8, 8, 6.4, 6.9, at(BRASS, 4.4));
        p.ring(8, 8, 4.3, 4.6, at(BRASS, 3.4));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5 + 0.3;
            p.rune(8 + Math.cos(a) * 5.45 - 0.35, 8 + Math.sin(a) * 5.45 - 0.6, 1.2, i * 3 + 4, at(VIOLET, 5.6), 0);
        }
        for (double[] c : new double[][]{{1.2, 1.2}, {14.8, 1.2}, {1.2, 14.8}, {14.8, 14.8}}) {
            p.screw(c[0], c[1], 0.5, BRASS, c[0]);
        }
        p.frostLine(0, 16, 0, 0.6, 1495);
        return p;
    }

    /** Cryo tube: frosted glass, a teal vein along the axis, ice rings. */
    static Paint cryoTube() {
        Paint p = new Paint(16, 16, K);
        p.fill(0, 0, 16, 16, (u, v) -> {
            double e = Math.abs((u % 4) - 2) / 2;
            int glass = Paint.mix(Paint.ramp(FROST, 0.55), Paint.ramp(CYAN, 0.7), 1 - e);
            return e < 0.3 ? Paint.ramp(CYAN, 0.85) : glass;
        });
        for (double y = 1; y < 16; y += 3.2) {
            p.rect(0, y, 16, y + 0.4, Paint.ramp(FROST, 0.95));
        }
        return p;
    }

    /** Anvil sides: cold bluish steel, forged faces, frost along the top edge and rime spots. */
    static Paint anvilSide() {
        Paint p = new Paint(16, 16, K);
        p.fill(0, 0, 16, 16, (u, v) -> Paint.mix(Paint.ramp(IRON, 0.62 - 0.22 * v / 16), Paint.ramp(FROST, 0.1), 0.32));
        p.streaks(0, 0, 16, 16, 0.08, 1481, true);
        p.grain(0, 0, 16, 16, 0.05, 1482);
        // forged bevels: a light top edge, a dark bottom one, hammer marks
        p.rect(0, 0, 16, 0.6, Paint.mix(at(IRON, 5.4), at(FROST, 3.0), 0.5));
        p.rect(0, 15.4, 16, 16, at(IRON, 0.6));
        Random r = new Random(1483);
        for (int i = 0; i < 7; i++) {
            double x = 1 + r.nextDouble() * 14, y = 2 + r.nextDouble() * 12;
            p.ring(x, y, 0.55, 0.8, argb(255, Paint.mix(at(IRON, 2.0), at(FROST, 1.0), 0.3)));
        }
        p.frostLine(0, 16, 0, 0.8, 1484);
        rime(p, 1485, 0, 0, 16, 16, 7);
        return p;
    }

    /** Anvil plinth: dark slate, a brass trim at the top and bottom, one thin teal rune line. */
    static Paint satAnvilBase() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.1, 1);
        p.grain(0, 0, 16, 16, 0.06, 1851);
        p.rect(0, 0, 16, 1.4, at(BRASS, 3.8));
        p.rect(0, 1.4, 16, 1.9, at(BRASS, 1.6));
        p.rect(0, 14.4, 16, 16, at(BRASS, 2.2));
        p.glowRect(1.0, 7.4, 15.0, 8.4, 0.4, at(CYAN, 4.6), 70);
        for (double x = 2.0; x < 15; x += 3.0) {
            p.rune(x, 6.6, 2.4, (int) x + 3, at(CYAN, 5.8), at(CYAN, 3.0));
        }
        return p;
    }

    /** Anvil waist: aged bronze, brass hoops and a teal rune belt in the middle. */
    static Paint satAnvilCasing() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRONZE, 2.2, 1);
        p.streaks(0.4, 0.4, 15.6, 15.6, 0.08, 1861, false);
        p.slab(0, 0, 16, 2.4, BRASS, 3.0, 1);
        p.slab(0, 13.6, 16, 16, BRASS, 2.6, 1);
        p.rect(0, 6.4, 16, 9.6, rgb(0x10161a));
        p.glowRect(0.4, 6.8, 15.6, 9.2, 0.3, at(CYAN, 3.6), 60);
        for (int i = 0; i < 4; i++) {
            p.rune(1.0 + i * 4.0, 6.7, 2.6, i * 5 + 2, at(CYAN, 6.0), at(CYAN, 3.4));
        }
        return p;
    }

    /** Forged steel of the body, horn and heel: dark, with a highlight along the top edge and forging marks. */
    static Paint satAnvilSteel() {
        Paint p = new Paint(16, 16, K);
        // Paint.at takes a palette step (0..6); dark forged steel with a light top edge
        p.fill(0, 0, 16, 16, (u, v) -> at(IRON, 1.6 + 1.3 * (1.0 - v / 16.0) + 0.2 * Math.sin(u * 1.3 + v * 0.4)));
        p.streaks(0.3, 0.3, 15.7, 15.7, 0.07, 1881, true);
        p.rect(0, 0, 16, 0.8, at(IRON, 3.4));
        p.rect(0, 15.2, 16, 16, at(IRON, 0.5));
        Random r = new Random(1882);
        for (int i = 0; i < 5; i++) {
            double x = 1.5 + r.nextDouble() * 13, y = 3 + r.nextDouble() * 10;
            p.line(x - 0.9, y, x + 0.9, y + 0.3, 0.16, at(IRON, 3.6));
        }
        return p;
    }
    /** The anvil striking face: blued steel with forging marks, bevelled edges and a fine rune engraving. */
    static Paint satAnvilFace() {
        Paint p = new Paint(16, 16, K);
        // Dark forged steel with a metallic shine
        p.slab(0, 0, 16, 16, IRON, 1.6, 1);
        p.streaks(0.5, 0.5, 15.5, 15.5, 0.08, 1871, true);
        p.grain(0, 0, 16, 16, 0.05, 1872);

        // Bevels around the edges
        p.rect(0, 0, 16, 0.8, at(IRON, 4.2));
        p.rect(0, 15.2, 16, 16, at(IRON, 0.6));
        p.rect(0, 0, 0.8, 16, at(IRON, 3.8));
        p.rect(15.2, 0, 16, 16, at(IRON, 0.8));

        // Hammer marks and cross notches
        Random r = new Random(1873);
        for (int i = 0; i < 6; i++) {
            double x = 2.5 + r.nextDouble() * 11, y = 2.5 + r.nextDouble() * 11;
            p.line(x - 1.2, y - 0.8, x + 1.2, y + 0.8, 0.16, at(IRON, 3.4));
            p.line(x - 0.8, y + 1.0, x + 0.8, y - 1.0, 0.14, at(IRON, 0.8));
        }

        // An occult rune pattern in the middle
        p.glowRect(6.0, 6.0, 10.0, 10.0, 0.5, at(CYAN, 3.2), 45);
        p.ring(8, 8, 2.4, 2.65, at(CYAN, 4.8));
        p.rune(6.8, 6.8, 2.4, 5, at(CYAN, 5.4), at(CYAN, 3.0));

        p.frostLine(0, 16, 0, 0.5, 1874);
        return p;
    }

    /** Translucent faceted crystal ice of a deep sapphire-azure tint (16x16 units = 32x32 px at 2 px/unit). */
    static Paint ice() {
        Paint p = new Paint(16, 16, K);
        p.fill(0, 0, 16, 16, (u, v) -> {
            // Tile-seamless angular crystal facets across 0..16 units (periods divide 16)
            double a = Math.PI * 2.0 / 16.0;
            double f1 = Math.sin((u + v) * a * 2.0 + 0.4) * 0.5 + 0.5;
            double f2 = Math.cos((u - v * 2.0) * a * 2.0 - 0.8) * 0.5 + 0.5;
            double facet = Math.floor((f1 * 0.6 + f2 * 0.4) * 5.0) / 4.0;
            int base = Paint.mix(rgb(0x46A6CE), rgb(0x98E8FF), 0.15 + 0.78 * facet);
            int alpha = (int) (170 + 60 * Math.abs(f1 - 0.5) * 2.0);
            return argb(alpha, base & 0xFFFFFF);
        });
        // Crisp 2-px/unit diagonal crystal glints & frost veins distributed organically across 16x16
        double[][] glints = {
                {0.8, 1.2, 4.2, 4.6}, {6.2, 0.8, 10.4, 5.0}, {11.8, 2.0, 15.0, 5.2},
                {1.4, 6.4, 5.2, 10.2}, {7.6, 6.0, 11.4, 9.8}, {12.4, 7.6, 15.2, 10.4},
                {0.8, 11.4, 4.4, 15.0}, {5.8, 11.8, 9.6, 15.4}, {11.0, 11.2, 14.8, 15.0}
        };
        for (double[] g : glints) {
            p.line(g[0], g[1], g[2], g[3], 0.28, argb(220, 0xEAF9FF));
            p.line(g[0] + 0.35, g[1] + 0.15, g[2] + 0.35, g[3] + 0.15, 0.18, argb(150, 0x26749C));
        }
        for (double[] sp : new double[][]{{2.5, 2.9}, {8.3, 2.9}, {13.4, 3.6}, {3.3, 8.3}, {9.5, 7.9}, {13.8, 9.0}, {2.6, 13.2}, {7.7, 13.6}, {12.9, 13.1}}) {
            p.sparkle(sp[0], sp[1], argb(245, 0xFFFFFF));
        }
        return p;
    }

    /** The back wall of the press chamber (16 x 24): dark iron, a glowing rune circle behind the item, pipes at the edges. */
    static Paint chamberWall() {
        Paint p = new Paint(16, 24, K);
        p.slab(0, 0, 16, 24, IRON, 1.0, 1);
        p.grain(0, 0, 16, 24, 0.07, 1441);
        // the wall is visible from Y 40 (v = 0) downwards: the rune circle at the item level (Y ~ 34) is at v = (40 - 34) * 16 / 24 ~ 4 picture units
        double cx = 8, cy = 9.0;
        p.glowRect(cx - 3, cy - 3, cx + 3, cy + 3, 4.0, at(VIOLET, 3.0), 90);
        p.ring(cx, cy, 5.2, 5.5, at(VIOLET, 5.2));
        p.ring(cx, cy, 3.6, 3.75, at(VIOLET, 4.0));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            p.rune(cx + Math.cos(a) * 4.45 - 0.3, cy + Math.sin(a) * 4.45 - 0.55, 1.1, i * 3 + 2, at(VIOLET, 6.0), 0);
        }
        for (int i = 0; i < 5; i++) {
            double a = i * 2 * Math.PI / 5 + 0.3;
            p.line(cx, cy, cx + Math.cos(a) * 3.4, cy + Math.sin(a) * 3.4, 0.12, at(VIOLET, 3.8));
        }
        for (double x : new double[]{0.5, 14.3}) {
            pipeRun(p, x, 0, 24, (long) (x * 10) + 7);
        }
        return p;
    }

    /** The wall above the wings (16 x 16), visible through the glass columns: gears and a tube. */
    static Paint wallTile() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, IRON, 1.0, 1);
        p.grain(0, 0, 16, 16, 0.07, 1451);
        p.gear(5.0, 8.0, 3.8, 12, 0.2, BRASS, 2.8);
        p.gear(11.6, 5.0, 2.4, 9, 0.35, COPPER, 2.8);
        p.gear(12.6, 12.0, 1.7, 8, 0.1, BRASS, 2.6);
        p.slab(0, 14.0, 16, 15.0, BRASS, 2.4, 1);
        return p;
    }

    /** An inlet for the network pipe: a brass square, a ring, a teal rim and a dark hole. 10x10 units on a 16x16 texture. */
    static Paint port() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 2.8, 1);
        p.disc(8, 8, 7.4, at(BRASS, 1.1));
        p.sphere(8, 8, 7.2, BRASS, 0.25, 0.95);
        p.ring(8, 8, 5.2, 5.5, at(BRASS, 5.0));
        p.disc(8, 8, 5.0, rgb(0x061419));
        p.ring(8, 8, 4.3, 4.7, at(CYAN, 4.8));
        p.glowRect(4.2, 4.2, 11.8, 11.8, 0.9, at(CYAN, 3.2), 45);
        p.disc(8, 8, 3.6, rgb(0x040a0d));
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            p.screw(8 + Math.cos(a) * 6.3, 8 + Math.sin(a) * 6.3, 0.5, BRASS, a);
        }
        for (double[] c : new double[][]{{0.9, 0.9}, {15.1, 0.9}, {0.9, 15.1}, {15.1, 15.1}}) {
            p.rivet(c[0], c[1], 0.45, BRASS);
        }
        return p;
    }

    static Paint glass() {
        Paint p = new Paint(16, 16, K);
        p.tint(0, 0, 16, 16, argb(78, 0x8fe8f0));
        for (double off : new double[]{0.0, 5.0, 11.0}) {
            p.line(1.0 + off * 0.5, 5.0 + off * 0.5, 6.0 + off * 0.9, 1.0 + off * 0.2, 0.3, argb(80, 0xFFFFFF));
        }
        p.rect(0, 0, 16, 0.25, argb(120, 0xE0F4FF));
        p.rect(0, 15.75, 16, 16, argb(120, 0xE0F4FF));
        p.rect(0, 0, 0.25, 16, argb(120, 0xE0F4FF));
        p.rect(15.75, 0, 16, 16, argb(120, 0xE0F4FF));
        return p;
    }

    static Paint crystal() {
        Paint p = new Paint(16, 16, K);
        double[][][] tri = {{{0, 0}, {16, 0}, {8, 8}}, {{0, 0}, {8, 8}, {0, 16}}, {{16, 0}, {16, 16}, {8, 8}}, {{0, 16}, {16, 16}, {8, 8}}};
        double[] tone = {0.74, 0.56, 0.4, 0.26};
        for (int i = 0; i < 4; i++) {
            final double t = tone[i];
            p.polyFn(new double[]{tri[i][0][0], tri[i][1][0], tri[i][2][0]}, new double[]{tri[i][0][1], tri[i][1][1], tri[i][2][1]},
                    (u, v) -> argb(255, Paint.ramp(VIOLET, t - 0.08 * Math.hypot(u - 8, v - 8) / 8) & 0xFFFFFF));
        }
        p.line(0, 0, 8, 8, 0.35, argb(200, 0xE8DCFF));
        p.line(16, 0, 8, 8, 0.25, argb(110, 0xE8DCFF));
        return p;
    }

    // ================================================================================================ dynamic textures
    /** Column liquid (drawn by the renderer): solid teal with soft seamless shimmer, no spark pixels. */
    static Paint liquid() {
        Paint p = new Paint(16, 16, K);
        double t = 2 * Math.PI / 16;
        // only whole harmonics of period 16, so the texture does not "stitch" into squares when tiled
        p.fill(0, 0, 16, 16, (u, v) -> Paint.ramp(CYAN, 0.5 + 0.045 * Math.sin(u * t + v * t) + 0.035 * Math.cos(2 * v * t - u * t)
                + 0.02 * Math.sin(3 * u * t)));
        return p;
    }

    /** Press brass (plate and rod): smooth with grain and rivets along the edge. */
    static Paint press() {
        Paint p = new Paint(16, 16, K);
        p.slab(0, 0, 16, 16, BRASS, 3.0, 1);
        p.streaks(0.3, 0.3, 15.7, 15.7, 0.07, 1511, false);
        p.grain(0, 0, 16, 16, 0.04, 1512);
        p.rect(3.0, 0, 5.0, 16, at(BRASS, 4.4));
        p.rect(11.0, 0, 11.4, 16, at(BRASS, 1.4));
        for (double y = 2; y < 16; y += 4) {
            p.rivet(8, y, 0.45, BRASS);
        }
        return p;
    }

    // ================================================================================================ model
    /** A relief frame on the front: four brass bars of thickness th around a rectangle (in the picture: x0..x1, y0..y1, y down). */
    static void frameRect(Big3 m, Big3.Face brass, double x0, double y0, double x1, double y1, double th, double z1) {
        double yt = 48 - y1, yb = 48 - y0;
        m.box(x0, yb - th, 0, x1, yb, z1).all(brass);
        m.box(x0, yt, 0, x1, yt + th, z1).all(brass);
        m.box(x0, yt + th, 0, x0 + th, yb - th, z1).all(brass);
        m.box(x1 - th, yt + th, 0, x1, yb - th, z1).all(brass);
    }

    /** A bump on the front over a picture rectangle (y down): the face is the same picture, the sides are brass. */
    static void raised(Big3 m, Big3.Face brass, Big3.Face face, double x0, double y0, double x1, double y1, double zFront) {
        m.box(x0, 48 - y1, zFront, x1, 48 - y0, 1).front(face).left(brass).right(brass).top(brass).bottom(brass);
    }

    static Big3 geometry() {
        Big3 m = new Big3(3, 3, 2);
        Big3.Face front = Big3.Face.colRow("sat_f"), back = Big3.Face.colRow("sat_b"), left = Big3.Face.depRow("sat_l"),
                right = Big3.Face.depRow("sat_r");
        Big3.Face bronze = Big3.Face.of("sat_bronze"), brass = Big3.Face.of("sat_brass"), dark = Big3.Face.of("sat_dark"),
                deck = Big3.Face.of("sat_deck"), top = Big3.Face.colDep("sat_roof"), glass = Big3.Face.of("sat_glass"),
                wall = Big3.Face.of("sat_wall"), crystalF = Big3.Face.of("sat_crystal").glow(15);
        Big3.Face anvil = Big3.Face.map("sat_anvil", (x, y, z) -> new double[]{(31 - x) * 16 / 14, (z - 2) * 16 / 12}).glow(11);
        Big3.Face chamber = Big3.Face.map("sat_chamber", (x, y, z) -> new double[]{x - 16, (40 - y) * 16 / 24});
        Big3.Face port = Big3.Face.map("sat_port", (x, y, z) -> new double[]{(x - 20.8) * 2.5, (11.2 - y) * 2.5});
        Big3.Face litFront = front.glow(12);

        // the plinth sticks forward as a step; the bodies of the wings, the box and the beam are moved back 1 unit for the relief.
        // Below the central box is the network socket (the plinth is cut so it has its own bottom)
        Big3.Face portBottom = Big3.Face.map("sat_port", (x, y, z) -> new double[]{(29 - x) * 1.6, (z - 3) * 1.6});
        m.box(0, 0, 0, 19, 3, 32).front(front).back(back).left(left).top(deck).bottom(dark);
        m.box(29, 0, 0, 48, 3, 32).front(front).back(back).right(right).top(deck).bottom(dark);
        m.box(19, 0, 0, 29, 3, 3).front(front).top(deck).bottom(dark);
        m.box(19, 0, 3, 29, 3, 13).top(deck).bottom(portBottom);
        m.box(19, 0, 13, 29, 3, 32).back(back).top(deck).bottom(dark);
        m.box(0, 3, 1, 16, 28, 32).front(front).back(back).left(left).right(bronze).top(deck);
        m.box(32, 3, 1, 48, 28, 32).front(front).back(back).left(bronze).right(right).top(deck);
        // the central box (the network pipe connects to it), the blind back half of the column
        m.box(16, 3, 1, 32, 16, 16).front(front).top(deck);
        m.box(16, 3, 16, 32, 16, 32).back(back);
        m.box(16, 16, 16, 32, 39, 32).back(back).front(chamber);
        // pedestal: base, rod (the press stands on an End Rod), anvil
        // pedestal: a bronze base with a ring of runes, a dark rod with a rune column, brass holders and four
        // cryo tubes in the corners (a glowing teal vein in frost)
        Big3.Face baseTop = Big3.Face.map("sat_pedestal_base", (x, y, z) -> new double[]{(x - 19) * 1.6, (z - 3) * 1.6}).glow(9);
        Big3.Face stemX = Big3.Face.map("sat_pedestal", (x, y, z) -> new double[]{(x - 21) * 16 / 6, (27 - y) * 16 / 9});
        Big3.Face stemZ = Big3.Face.map("sat_pedestal", (x, y, z) -> new double[]{(z - 5) * 16 / 6, (27 - y) * 16 / 9});
        Big3.Face tube = Big3.Face.of("sat_cryo_tube").glow(10);
        m.box(19, 16, 3, 29, 18, 13).all(bronze).top(baseTop);
        m.box(21, 18, 5, 27, 27, 11).front(stemX).back(stemX).left(stemZ).right(stemZ);
        for (double y : new double[]{18, 26.2}) {
            m.box(20.6, y, 4.6, 27.4, y + 0.8, 11.4).all(brass);
        }
        for (double[] c : new double[][]{{20.2, 4.2}, {27.0, 4.2}, {20.2, 11.0}, {27.0, 11.0}}) {
            m.box(c[0], 18.8, c[1], c[0] + 0.8, 26.2, c[1] + 0.8).sides(tube);
        }
        // anvil: support, neck, the working plate with a horn and a heel; cold bluish steel, frost and icicles along the front edge
        Big3.Face anvilSide = Big3.Face.of("sat_anvil_side"), ice = Big3.Face.of("sat_ice");
        m.box(18.5, 27, 3, 29.5, 27.7, 13).all(anvilSide);
        m.box(20.5, 27.7, 4.5, 27.5, 28.4, 11.5).all(anvilSide);
        m.box(17.6, 28.0, 6, 20.5, 28.4, 10).all(anvilSide);
        m.box(27.5, 28.0, 5, 30.4, 28.4, 11).all(anvilSide);
        m.box(17, 28.4, 2, 31, 29.5, 14).all(anvilSide).top(anvil);
        for (double[] ic : new double[][]{{18.3, 0.9}, {21.4, 0.55}, {24.6, 1.1}, {28.2, 0.7}}) {
            m.box(ic[0], 28.4 - ic[1], 2.15, ic[0] + 0.45, 28.4, 2.6).all(ice);
        }
        // press chamber posts
        for (double x : new double[]{17, 29}) {
            for (double z : new double[]{2, 12}) {
                m.box(x, 29.5, z, x + 2, 39, z + 2).all(brass);
            }
        }
        // walls above the wings (visible through the columns)
        m.box(0, 28, 28, 16, 39, 32).front(wall).back(back).left(left).right(bronze);
        m.box(32, 28, 28, 48, 39, 32).front(wall).back(back).left(bronze).right(right);
        // glass Source columns (the renderer draws the liquid): glass, three bands and corner ties
        for (double x : new double[]{3, 35}) {
            m.box(x, 28, 3, x + 10, 39, 13).sides(glass);
            m.box(x - 0.6, 28, 2.4, x + 10.6, 29.4, 13.6).all(brass);
            m.box(x - 0.6, 33.2, 2.4, x + 10.6, 34.4, 13.6).all(brass);
            m.box(x - 0.6, 37.8, 2.4, x + 10.6, 39, 13.6).all(brass);
            for (double cx : new double[]{x - 0.4, x + 9.6}) {
                for (double cz : new double[]{2.6, 12.4}) {
                    m.box(cx, 29.4, cz, cx + 0.8, 37.8, cz + 0.8).all(brass);
                }
            }
        }
        // top beam
        m.box(0, 39, 1, 48, 44, 32).front(front).back(back).left(left).right(right).top(top).bottom(bronze);
        // front relief: frames of the rune panels, glowing inlays, the inlet, the window, gauges, a rune plate
        for (double x0 : new double[]{0, 32}) {
            frameRect(m, brass, x0 + 2.0, 23.0, x0 + 14.0, 39.6, 0.7, 1);
            raised(m, brass, litFront, x0 + 2.7, 23.7, x0 + 13.3, 38.9, 0.3);
            frameRect(m, brass, x0 + 2.0, 40.6, x0 + 14.0, 44.4, 0.5, 1);
        }
        // network inlet: small (6.4x6.4) and shallow, it does not overlap the golem window and the gauges of the box
        m.box(20.8, 4.8, 0.4, 27.2, 11.2, 1).front(port).left(brass).right(brass).top(brass).bottom(brass);
        raised(m, brass, front, 16.9, 35.2, 20.7, 43.0, 0.2);
        for (double[] g : new double[][]{{7.2, 13.0}, {35.0, 40.8}}) {
            raised(m, brass, front, g[0], 4.2, g[1], 8.8, 0.2);
        }
        raised(m, brass, litFront, 18.5, 4.3, 29.5, 8.7, 0.2);
        // crystal on the beam: a brass base and a stepped gem
        m.box(19.5, 44, 3.5, 28.5, 45, 12.5).all(brass);
        m.box(21, 45, 5, 27, 46.5, 11).all(crystalF).rot("y", 45, 24, 45, 8);
        m.box(22.2, 46.5, 6.2, 25.8, 47.5, 9.8).all(crystalF).rot("y", 45, 24, 46.5, 8);
        m.box(23, 47.5, 7, 25, 48, 9).all(crystalF).rot("y", 45, 24, 47.5, 8);
        return m;
    }
    static String modelJson(Big3.Cell cell, String display) {
        StringBuilder sb = new StringBuilder("{\n  \"parent\": \"minecraft:block/block\",\n  \"ambientocclusion\": false,\n");
        sb.append("  \"render_type\": \"minecraft:translucent\",\n");
        sb.append(display);
        sb.append("  \"textures\": {\n    \"particle\": \"").append(Forge2.NS).append("sat_bronze\"");
        for (String v : cell.vars) {
            sb.append(",\n    \"").append(v).append("\": \"").append(Forge2.NS).append(v).append("\"");
        }
        sb.append("\n  },\n  \"elements\": [\n").append(String.join(",\n", cell.elements)).append("\n  ]\n}\n");
        return sb.toString();
    }

    static String cellName(int col, int row, int dep) {
        return "saturator_c" + col + row + dep;
    }

    static final String[] ROT_Y = {"", ", \"y\": 90", ", \"y\": 180", ", \"y\": 270"};
    static final String[] FACING = {"north", "east", "south", "west"};

    /**
     * The Saturator before assembly (and the item) is a magic anvil: a slate plinth with a rune line, a splayed steel
     * base, a narrow bronze waist with a teal rune belt, a wide flat body with a striking face, a long horn to
     * the west and a heel to the east. Blanks are forged on the face by hand (see ManaSaturatorBlockEntity).
     */
    static void pressModel() throws Exception {
        List<Models.El> l = new ArrayList<>();
        // plinth and splayed base
        l.add(Models.e(1.0, 0.0, 2.5, 15.0, 1.6, 13.5).all("#anvil_base").glow(9));
        l.add(Models.e(2.0, 1.6, 3.5, 14.0, 3.4, 12.5).all("#anvil_steel"));
        l.add(Models.e(3.4, 3.4, 4.5, 12.6, 4.8, 11.5).all("#anvil_steel"));
        // narrow waist with a rune belt and brass ties at the corners
        Models.El waist = Models.e(5.0, 4.8, 5.5, 11.0, 9.6, 10.5).all("#anvil_steel").glow(8);
        for (String side : new String[]{"north", "south", "east", "west"}) {
            waist.face(side, "#anvil_casing", 0, 0, 16, 16);
        }
        l.add(waist);
        // widening under the body
        l.add(Models.e(3.6, 9.6, 4.5, 12.4, 10.8, 11.5).all("#anvil_steel"));
        // the anvil body and the striking face
        l.add(Models.e(2.4, 10.8, 3.6, 13.0, 14.3, 12.4).all("#anvil_steel"));
        l.add(Models.e(2.6, 14.3, 3.9, 12.8, 14.9, 12.1).all("#anvil_steel").face("up", "#anvil_face", 0, 0, 16, 16).glow(5));
        // horn: narrows to the west
        l.add(Models.e(1.0, 11.6, 5.0, 2.4, 14.3, 11.0).all("#anvil_steel"));
        l.add(Models.e(0.2, 12.6, 6.4, 1.0, 14.1, 9.6).all("#anvil_steel"));
        // heel with a square hole on top
        l.add(Models.e(13.0, 12.2, 4.6, 15.4, 14.3, 11.4).all("#anvil_steel"));
        l.add(Models.e(13.6, 14.3, 7.0, 14.6, 14.32, 9.0).only("#anvil_base", "up"));
        Models.model("mana_saturator_press", false, "sat_anvil_steel",
                new String[][]{{"anvil_base", "sat_anvil_base"}, {"anvil_casing", "sat_anvil_casing"},
                        {"anvil_face", "sat_anvil_face"}, {"anvil_steel", "sat_anvil_steel"}}, l.toArray(new Models.El[0]));
        Models.item("mana_saturator", "mana_saturator_press");
        Forge2.addDisplay("mana_saturator_press", 135, 0.625);
    }
    /** Roof grilles for Cooling Co-Processors: the top row, except the owner (1, 2, 0). */
    static boolean isVent(int col, int row, int dep) {
        return row == 2 && !(col == 1 && dep == 0);
    }

    static void models() throws Exception {
        Big3 m = geometry();
        m.closeHoles("mana_saturator");
        m.lint("mana_saturator");
        // multipart: the cell by (facing, cell) and, on the roof grilles, a cooler when cooler=true
        List<String> parts = new ArrayList<>();
        for (int dep = 0; dep < 2; dep++) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    int index = col + 3 * row + 9 * dep;
                    Big3.Cell cell = m.slice(col, row, dep);
                    String name = cellName(col, row, dep);
                    Forge2.write(Forge2.RES.resolve("models/block/" + name + ".json"), modelJson(cell, ""));
                    for (int f = 0; f < 4; f++) {
                        parts.add("    {\"when\": {\"facing\": \"" + FACING[f] + "\", \"cell\": \"" + index + "\"}, \"apply\": {\"model\": \""
                                + Forge2.NS + name + "\"" + ROT_Y[f] + "}}");
                        if (isVent(col, row, dep)) {
                            parts.add("    {\"when\": {\"facing\": \"" + FACING[f] + "\", \"cell\": \"" + index + "\", \"cooler\": \"true\"}, "
                                    + "\"apply\": {\"model\": \"" + Forge2.NS + "saturator_cooler\"" + ROT_Y[f] + "}}");
                        }
                    }
                }
            }
        }
        Forge2.write(Forge2.RES.resolve("blockstates/saturator_part.json"),
                "{\n  \"multipart\": [\n" + String.join(",\n", parts) + "\n  ]\n}\n");
        // owner: a compact press before assembly, cell (1, 2, 0) after
        StringBuilder ctl = new StringBuilder("{\n  \"variants\": {\n");
        for (int f = 0; f < 4; f++) {
            ctl.append("    \"facing=").append(FACING[f]).append(",formed=false\": {\"model\": \"").append(Forge2.NS).append("mana_saturator_press\"").append(ROT_Y[f]).append("},\n");
            ctl.append("    \"facing=").append(FACING[f]).append(",formed=true\": {\"model\": \"").append(Forge2.NS).append(cellName(1, 2, 0)).append("\"")
                    .append(ROT_Y[f]).append("}").append(f < 3 ? ",\n" : "\n");
        }
        Forge2.write(Forge2.RES.resolve("blockstates/mana_saturator.json"), ctl.append("  }\n}\n").toString());
        pressModel();
        java.nio.file.Files.deleteIfExists(Forge2.RES.resolve("models/block/mana_saturator.json"));
    }

    // ================================================================================================ writing
    static void textures() throws Exception {
        Paint front = frontElevation();
        Paint back = backElevation();
        Paint left = sideLeft(), right = sideRight();
        front.save(Forge2.PREVIEW.resolve("sat_front.png").toFile());
        back.save(Forge2.PREVIEW.resolve("sat_back.png").toFile());
        left.save(Forge2.PREVIEW.resolve("sat_left.png").toFile());
        right.save(Forge2.PREVIEW.resolve("sat_right.png").toFile());
        for (int c = 0; c < 3; c++) {
            for (int r = 0; r < 3; r++) {
                int y0 = 16 * (2 - r);
                if (c != 1 || r != 1) {
                    front.crop(16 * c, y0, 16, 16).save(Forge2.tex("sat_f_" + c + r));   // cell (1, 1) is open at the front (the pedestal)
                }
                back.crop(32 - 16 * c, y0, 16, 16).save(Forge2.tex("sat_b_" + c + r));
            }
        }
        for (int d = 0; d < 2; d++) {
            for (int r = 0; r < 3; r++) {
                int y0 = 16 * (2 - r);
                left.crop(d == 0 ? 16 : 0, y0, 16, 16).save(Forge2.tex("sat_l_" + d + r));
                right.crop(16 * d, y0, 16, 16).save(Forge2.tex("sat_r_" + d + r));
            }
        }
        brassTile().save(Forge2.tex("sat_brass"));
        bronzeTile().save(Forge2.tex("sat_bronze"));
        darkTile().save(Forge2.tex("sat_dark"));
        deckTile().save(Forge2.tex("sat_deck"));
        Paint roof = roof();
        for (int c = 0; c < 3; c++) {
            for (int d = 0; d < 2; d++) {
                roof.crop(16 * c, 16 * d, 16, 16).save(Forge2.tex("sat_roof_" + c + d));
            }
        }
        anvilTop().save(Forge2.tex("sat_anvil"));
        anvilSide().save(Forge2.tex("sat_anvil_side"));
        satAnvilBase().save(Forge2.tex("sat_anvil_base"));
        satAnvilCasing().save(Forge2.tex("sat_anvil_casing"));
        satAnvilFace().save(Forge2.tex("sat_anvil_face"));
        satAnvilSteel().save(Forge2.tex("sat_anvil_steel"));
        ice().save(Forge2.tex("sat_ice"));
        pedestal().save(Forge2.tex("sat_pedestal"));
        pedestalBase().save(Forge2.tex("sat_pedestal_base"));
        cryoTube().save(Forge2.tex("sat_cryo_tube"));
        chamberWall().save(Forge2.tex("sat_chamber"));
        wallTile().save(Forge2.tex("sat_wall"));
        glass().save(Forge2.tex("sat_glass"));
        port().save(Forge2.tex("sat_port"));
        crystal().save(Forge2.tex("sat_crystal"));
        liquid().save(Forge2.entityTex("saturator_liquid"));
        press().save(Forge2.entityTex("saturator_press"));
        for (String old : new String[]{"saturator_stone", "saturator_liquid", "sat_f_11", "sat_anvil_horn"}) {
            java.nio.file.Files.deleteIfExists(Forge2.tex(old).toPath());
        }
    }

    static void all() throws Exception {
        textures();
        models();
    }
}
