import java.awt.image.BufferedImage;

/**
 * Generates the shared 16x16 dark occult-victorian base block sprites ({@code j16_*.png}) using {@link DarkOccult16}.
 * Strict 16x16 grid: crisp 1px bevels, deliberate 2x1/2x2 shading clusters, authentic dark Golem Logix ramps.
 */
public final class GenJappa16Base {
    public static final int[] COPPER  = DarkOccult16.DARK_COPPER;
    public static final int[] PATINA  = DarkOccult16.OXIDIZED_COPPER;
    public static final int[] BRASS   = DarkOccult16.AGED_BRASS;
    public static final int[] WALNUT  = DarkOccult16.DARK_WALNUT;
    public static final int[] IRON    = DarkOccult16.CAST_IRON;
    public static final int[] FROST   = DarkOccult16.CRYO_CYAN;
    public static final int[] SNOW    = DarkOccult16.FROST_SNOW;
    public static final int[] PUMPKIN = DarkOccult16.CARVED_PUMPKIN;

    public static void main(String[] args) throws Exception {
        DarkOccult16.saveBlock("j16_copper", DarkOccult16.bevelPlate(DarkOccult16.DARK_COPPER, true));
        DarkOccult16.saveBlock("j16_brass", DarkOccult16.bevelPlate(DarkOccult16.AGED_BRASS, false));
        DarkOccult16.saveBlock("j16_iron", DarkOccult16.bevelPlate(DarkOccult16.CAST_IRON, false));
        DarkOccult16.saveBlock("j16_walnut", DarkOccult16.walnutPlanks(DarkOccult16.DARK_WALNUT));
        DarkOccult16.saveBlock("j16_frost", DarkOccult16.frostedGlass16(DarkOccult16.CRYO_CYAN, false));
        DarkOccult16.saveBlock("j16_frost_glow", DarkOccult16.frostedGlass16(DarkOccult16.CRYO_CYAN, true));
        DarkOccult16.saveBlock("j16_golem_copper", golemCopper16());
        DarkOccult16.saveBlock("j16_snow", snow16());
        DarkOccult16.saveBlock("j16_pumpkin", pumpkin16());
        System.out.println("Generated 9 dark occult-victorian j16_* 16x16 sprites via DarkOccult16.");
    }

    static BufferedImage golemCopper16() {
        BufferedImage im = DarkOccult16.img();
        int[] r = DarkOccult16.DARK_COPPER;
        int[] p = DarkOccult16.WEATHERED_COPPER;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = ((x + y) % 3 == 0) ? 4 : (((x ^ y) & 1) == 0 ? 3 : 2);
                DarkOccult16.px(im, x, y, r[idx]);
            }
        }
        // Subtle aged patina flecks
        DarkOccult16.px(im, 2, 13, p[2]);
        DarkOccult16.px(im, 3, 14, p[1]);
        DarkOccult16.px(im, 12, 12, p[2]);
        return im;
    }

    static BufferedImage snow16() {
        BufferedImage im = DarkOccult16.img();
        int[] s = DarkOccult16.FROST_SNOW;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int idx = 1 + (((x / 2 + y / 2) + (x & 1)) % 3);
                DarkOccult16.px(im, x, y, s[Math.min(s.length - 1, idx)]);
            }
        }
        return im;
    }

    static BufferedImage pumpkin16() {
        BufferedImage im = DarkOccult16.img();
        int[] p = DarkOccult16.CARVED_PUMPKIN;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int rib = (x % 4 == 0) ? 1 : (x % 4 == 2 ? 4 : 3);
                DarkOccult16.px(im, x, y, p[rib]);
            }
        }
        // Crisp 1px carved dark eyes & grin on a 3x3 face zone (x=0..2, y=0..2)
        DarkOccult16.px(im, 0, 1, 0x1A0A03);
        DarkOccult16.px(im, 2, 1, 0x1A0A03);
        DarkOccult16.px(im, 1, 2, 0x1A0A03);
        return im;
    }
}
