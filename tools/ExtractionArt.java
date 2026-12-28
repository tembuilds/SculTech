import java.awt.image.BufferedImage;

/** The screen of the spawner game: the ring with its vein, beside it the page with the warning, and beside that the spawner, dark and lit. Not part of the mod. Run with: bash tools/extraction_art.sh */
public final class ExtractionArt {
    /** The same places as in ExtractionScreen. */
    static final int W = 196, H = 208, MIDDLE_X = 98, MIDDLE_Y = 110, RING_IN = 60, RING_OUT = 71;
    /** The spawner is an odd number of pixels wide, like the ring, so that both have the same middle. */
    static final int ICON = 33, ICON_X = 2 * W + 4;

    /** How far from the middle the vein runs. The same as in ExtractionScreen. */
    static double vein(double degrees) {
        double a = Math.toRadians(degrees);
        return 65.5 + 1.5 * Math.sin(5 * a + 0.7) + 0.8 * Math.sin(11 * a);
    }

    /** From the front: a cage of nine windows with a flame behind the bars. */
    private static void spawner(BufferedImage to, int x0, int y0, boolean lit) {
        int[] steel = {0xFF0B1218, 0xFF1D2932, 0xFF30414C, 0xFF4A606D, 0xFF708A97};
        for (int y = 0; y < ICON; y++) for (int x = 0; x < ICON; x++) {
            int argb, across = bar(x), down = bar(y), edge = ICON - 1;
            if ((x == 0 || x == edge) && (y == 0 || y == edge)) continue;
            if (x == 0 || y == 0 || x == edge || y == edge) argb = steel[0];
            else if (across >= 0 && down >= 0) argb = across == 1 && down == 1 ? steel[4] : steel[across == 2 || down == 2 ? 1 : 3]; // a rivet at each crossing
            else if (across >= 0 || down >= 0) argb = steel[new int[] {3, 2, 1}[Math.max(across, down)]];
            else {
                double dx = Math.abs(x - 16), dy = y - 16, wide = dy > 8 || dy < -11 ? 0 : dy > 2 ? 7 - (dy - 2) * 0.7 : 7 * (dy + 12) / 14;
                double depth = wide - dx + (CradleArt.hash(Math.abs(x - 16), y, 81) - 0.5) * 1.2;
                boolean shade = bar(x - 1) >= 0 || bar(y - 1) >= 0;
                argb = depth > 4 ? lit ? 0xFFFFFFFF : 0xFFB8FBFF : depth > 2 ? lit ? 0xFFB8FBFF : 0xFF29DFEB : depth > 0 ? lit ? 0xFF29DFEB : 0xFF14808C : lit ? 0xFF0F4A54 : 0xFF071116;
                if (shade) argb = CradleArt.mix(argb, 0xFF05090C, 0.45);
            }
            to.setRGB(x0 + x, y0 + y, argb);
        }
    }

    /** 0 the light side of a bar, 1 its middle, 2 its dark side, -1 between the bars. */
    private static int bar(int at) {
        for (int from : new int[] {1, 10, 20, 29}) if (at >= from && at < from + 3) return at - from;
        return -1;
    }

    public static void main(String[] args) throws Exception {
        BufferedImage image = CradleArt.image(512, 256);
        for (int page = 0; page < 2; page++) page(image, page);
        for (int lit = 0; lit < 2; lit++) spawner(image, ICON_X, lit * ICON, lit == 1);
        CradleArt.save(image, "gui/container/spawner_extraction");
    }

    private static void page(BufferedImage to, int page) {
        BufferedImage image = CradleArt.image(W, H);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double d = CradleGuiArt.edge(x, y, W, H);
            if (d < 0) continue;
            boolean light = x + y * W / H < W;
            image.setRGB(x, y, d < 1 ? 0xFF2A251B : d < 5 ? CradleGuiArt.bone(x, y, d < 2 ? light ? 0.92 : 0.5 : d < 4 ? 0.7 : light ? 0.42 : 0.62) : d < 6 ? 0xFF030607 : CradleGuiArt.flesh(x, y, 0.42));
        }
        for (int x = 14; x < W - 14; x += 9) {
            int length = 2 + (int) (CradleArt.hash(x, 0, 75) * 3);
            if (x < 34 || x > W - 34) CradleGuiArt.tooth(image, x, 5, length, 1);
            CradleGuiArt.tooth(image, x + 4, H - 6, length, -1);
        }
        if (page == 1) CradleGuiArt.hole(image, 14, 26, W - 28, 142, (x, y) -> CradleArt.mix(0xFF12333A, 0xFF060B0E, Math.clamp(Math.hypot(x - 84, (y - 22) * 1.2) / 90 + (CradleArt.hash(x / 2, y / 2, 76) - 0.5) * 0.1, 0, 1)));
        else for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double r = Math.hypot(x - MIDDLE_X, y - MIDDLE_Y), lit = (x - MIDDLE_X + y - MIDDLE_Y) / r / 1.42;
            if (r >= RING_OUT + 4) continue;
            int argb;
            if (r >= RING_OUT + 3) argb = 0xFF05090C;
            else if (r >= RING_OUT) argb = CradleGuiArt.bone(x, y, 0.62 - lit * 0.3);
            else if (r >= RING_IN) {
                // The track, and in it a vein of sculk with thin shoots to both sides.
                double turn = Math.toDegrees(Math.atan2(x - MIDDLE_X, MIDDLE_Y - y)), off = r - vein(turn), thick = 2 + 0.6 * Math.sin(Math.toRadians(turn) * 17);
                double shoot = Math.abs(((turn + 360 + off * 1.6) % 24) - 12) * Math.PI / 180 * r;
                boolean twig = shoot < 0.7 && CradleArt.hash((int) ((turn + 360 + off * 1.6) / 24), off > 0 ? 1 : 0, 79) > 0.3;
                argb = r < RING_IN + 1 || r >= RING_OUT - 1 ? 0xFF020405 : Math.abs(off) < thick ? CradleArt.pick(new int[] {0x184650, 0x1F5660, 0x2A7F8A}, 0.5 - off * 0.2 * (lit < 0 ? -1 : 1) + (CradleArt.hash(x, y, 80) - 0.5) * 0.4)
                        : Math.abs(off) < thick + 1 ? 0xFF05090C : twig ? 0xFF1F464D : CradleArt.mix(0xFF0A171B, 0xFF0D1D22, CradleArt.hash(x, y, 78));
            } else if (r >= RING_IN - 2) argb = CradleGuiArt.bone(x, y, 0.55 + lit * 0.3);
            else argb = CradleArt.mix(0xFF17474F, 0xFF050A0D, Math.clamp(r / RING_IN * 1.05 + (CradleArt.hash(x / 2, y / 2, 76) - 0.5) * 0.12, 0, 1));
            image.setRGB(x, y, argb);
        }
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) to.setRGB(page * W + x, y, image.getRGB(x, y));
    }
}
