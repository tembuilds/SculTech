import java.awt.image.BufferedImage;
import java.util.function.IntBinaryOperator;

/** The two creative sources and the two looks of the creative tab. Run with: bash tools/creative_art.sh */
public final class CreativeArt {
    static final int[] IRON = MachinePanel.IRON, COPPER = MachinePanel.COPPER, BONE = CradleArt.BONE, FLESH = CradleArt.FLESH;
    static final int[] AMBER = {0xA85A14, 0xF08A1E, 0xFFB23E, 0xFFE08A, 0xFFF6D0};
    static final int[] TEAL = {0x0B3A42, 0x0F5F6B, 0x159AA6, 0x29DFEB, 0xA8FBFF};
    static final int BLACK = 0x0A0B0E, FRAMES = 8;

    public static void main(String[] args) throws Exception {
        CradleArt.save(film(CreativeArt::energy), "block/creative_energy_source");
        CradleArt.save(film(CreativeArt::ichor), "block/creative_ichor_source");
        CradleArt.save(techPage(), "gui/container/creative_tab_tech");
        CradleArt.save(sculkPage(), "gui/container/creative_tab_sculk");
        for (boolean sculk : new boolean[] {false, true}) {
            String id = sculk ? "sculk" : "tech", folder = "gui/sprites/container/creative_tab/";
            CradleArt.save(scroller(sculk), folder + "scroller_" + id);
            CradleArt.save(tab(sculk, true), folder + "top_" + id);
            CradleArt.save(tab(sculk, false), folder + "bottom_" + id);
            CradleArt.save(button(sculk, false), folder + "switch_" + id);
            CradleArt.save(button(sculk, true), folder + "switch_" + id + "_hover");
        }
    }

    static int solid(int rgb) {
        return 0xFF000000 | rgb;
    }

    // ---- blocks ----

    interface Frame {
        int at(int x, int y, int frame);
    }

    static BufferedImage film(Frame frame) {
        return CradleArt.paint(16, 16 * FRAMES, (x, y) -> solid(frame.at(x, y % 16, y / 16)));
    }

    /** Digits: iron, letters a-f: copper, #: black, *: the core. */
    static final String[] CASE = {
            "7666666666666664",
            "6fe5555ed5555fe3",
            "6ec4444db4444ec3",
            "654##########343",
            "654#********#643",
            "654#********#643",
            "654#********#643",
            "6fd#********#fd3",
            "6db#********#db3",
            "654#********#643",
            "654#********#643",
            "654#********#643",
            "653##########643",
            "6fe5666ed6666fe3",
            "6ec4444db4444ec3",
            "4333333333333332"};
    static final String[] BOLT = {".....##.", "....##..", "...##...", "..#####.", "....##..", "...##...", "..##....", "..#....."};

    static int energy(int x, int y, int frame) {
        char c = CASE[y].charAt(x);
        if (c == '#') return BLACK;
        if (c >= 'a') return COPPER[c - 'a'];
        if (c != '*') return IRON[c - '0'];
        if (BOLT[y - 4].charAt(x - 4) == '#') return AMBER[4];
        // rings that run outwards from the bolt
        double ring = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
        double wave = 0.5 + 0.5 * Math.cos((ring / 4 - (double) frame / FRAMES) * 2 * Math.PI);
        return wave > 0.75 ? 0xF08A1E : wave > 0.45 ? 0xC86E18 : wave > 0.15 ? 0x9A5014 : 0x74390F;
    }

    static int ichor(int x, int y, int frame) {
        double dx = x - 7.5, dy = y - 7.5, r = Math.hypot(dx, dy), angle = Math.atan2(dy, dx);
        if (r < 4.6) { // the pool turns, two arms, one quarter turn further and it looks the same after the film
            double wave = 0.5 + 0.5 * Math.sin(angle * 2 + r * 1.1 - 2 * Math.PI * frame / FRAMES);
            if (r < 1.2) return TEAL[4];
            return TEAL[wave > 0.75 ? 3 : wave > 0.4 ? 2 : 1];
        }
        // four claws of bone from the corners, holding the pool
        double diagonal = Math.abs(Math.abs(dx) - Math.abs(dy)), out = (Math.abs(dx) + Math.abs(dy)) / 2;
        boolean claw = out > 3.4 && diagonal < (out - 2.6) * 0.55;
        if (claw) {
            boolean light = dx + dy < 0 || dx * dy < 0 && dy < dx;
            boolean rim = diagonal + 1 >= (out - 2.6) * 0.55 && out > 5;
            return BONE[(light ? 4 : 3) - (rim ? dy > dx ? 2 : 0 : 0)];
        }
        if (r < 5.6) return FLESH[0];
        double n = CradleArt.noise(x, y, 4, 31) * 0.7 + CradleArt.hash(x, y, 32) * 0.3;
        if (CradleArt.hash(x, y, 35) > 0.96) return TEAL[(int) (CradleArt.hash(x, y, 36) * FRAMES + frame) % FRAMES < 4 ? 2 : 1]; // sculk specks, not all at once
        return FLESH[n > 0.62 ? 4 : n > 0.48 ? 3 : n > 0.34 ? 2 : 1];
    }

    // ---- the page of the tab: 195 x 136, slots where vanilla has them ----

    static final int W = 195, H = 136;

    static BufferedImage techPage() {
        MachinePanel p = new MachinePanel(W, H);
        for (int y = 6; y < 9; y++) for (int x = 6; x < 9; x++) p.image.setRGB(x, y, p.image.getRGB(x + 12, y)); // the title starts here
        for (int x = 64; x < 130; x += 15) p.rivet(x, 9);
        for (int row = 0; row < 5; row++) for (int column = 0; column < 9; column++) p.slot(9 + column * 18, 18 + row * 18);
        for (int column = 0; column < 9; column++) p.slot(9 + column * 18, 112);
        p.sunken(174, 17, 14, 114, 0x0F1114);
        return p.image;
    }

    static int bone(int x, int y, double v) {
        return CradleArt.pick(BONE, v + (CradleArt.hash(x, y, 71) - 0.5) * 0.12 + (CradleArt.noise(x, y, 8, 72) - 0.5) * 0.28);
    }

    static int flesh(int x, int y) {
        double fold = Math.abs(CradleArt.noise(x, y, 8, 73) - 0.5) * 2;
        return CradleArt.pick(FLESH, 0.5 - fold * 0.3 + (CradleArt.hash(x, y, 74) - 0.5) * 0.12);
    }

    static BufferedImage sculkPage() {
        BufferedImage image = CradleArt.image(256, 256);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int edge = Math.min(Math.min(x, W - 1 - x), Math.min(y, H - 1 - y)), corner = Math.min(x, W - 1 - x) + Math.min(y, H - 1 - y);
            if (corner < 3) continue;
            boolean light = x == edge || y == edge;
            int argb = edge == 0 || corner == 3 ? 0xFF030607 : edge < 4 ? bone(x, y, edge == 1 ? light ? 0.95 : 0.4 : edge == 2 ? 0.7 : light ? 0.4 : 0.8)
                    : edge == 4 ? 0xFF030607 : flesh(x, y);
            if (edge > 4 && CradleArt.hash(x, y, 91) > (y < 17 && x < 58 ? 1 : 0.98)) argb = solid(TEAL[CradleArt.hash(x, y, 92) > 0.5 ? 2 : 1]); // specks, as on sculk
            image.setRGB(x, y, argb);
        }
        for (int row = 0; row < 6; row++) for (int column = 0; column < 9; column++) sculkHole(image, 8 + column * 18, row == 5 ? 111 : 17 + row * 18, 18, 18, 77);
        sculkHole(image, 174, 17, 14, 114, 0);
        return image;
    }

    static void sculkHole(BufferedImage image, int x0, int y0, int w, int h, int seed) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean dark = x == 0 || y == 0, light = x == w - 1 || y == h - 1;
            image.setRGB(x0 + x, y0 + y, dark && light ? 0xFF12292F : dark ? 0xFF020405 : light ? 0xFF2F6067
                    : seed == 0 ? 0xFF060B0E : CradleArt.mix(0xFF13292F, 0xFF19343B, CradleArt.hash(x, y, seed)));
        }
    }

    /** 26 x 33. The last five rows lie over the frame of the page and open it. */
    static BufferedImage tab(boolean sculk, boolean top) {
        IntBinaryOperator paint = (x, y) -> {
            int side = Math.min(x, 25 - x), edge = Math.min(side, y), corner = side + y;
            if (corner < (sculk ? 3 : 2)) return 0;
            if (y > 27) return side < 5 ? 0 : body(sculk, x, y);
            boolean light = top ? x == edge || y == edge : x == edge; // the bottom one is painted upside down
            if (edge == 0 || corner == (sculk ? 3 : 2)) return solid(sculk ? 0x030607 : BLACK);
            if (edge == 4) return solid(sculk ? 0x030607 : 0x0F1114);
            if (edge > 4) return body(sculk, x, y);
            if (sculk) return bone(x, y, edge == 1 ? light ? 0.95 : 0.4 : edge == 2 ? 0.7 : light ? 0.4 : 0.8);
            return solid(edge == 1 ? light ? IRON[7] : IRON[3] : edge == 2 ? light ? IRON[5] : IRON[2] : COPPER[light ? 4 : 2]);
        };
        return CradleArt.paint(26, 33, top ? paint : (x, y) -> paint.applyAsInt(x, 32 - y));
    }

    static int body(boolean sculk, int x, int y) {
        return sculk ? flesh(x, y) : solid(CradleArt.hash(x / 7, y, 3) > 0.7 ? 0x393F48 : 0x333941);
    }

    static BufferedImage scroller(boolean sculk) {
        return CradleArt.paint(12, 15, (x, y) -> {
            boolean light = x == 0 || y == 0, dark = x == 11 || y == 14, groove = x > 1 && x < 10 && y > 1 && y < 13 && y % 2 == 0;
            int[] c = sculk ? BONE : COPPER;
            return solid(light && dark ? c[3] : light ? c[5] : dark ? c[1] : groove ? c[1] : c[3]);
        });
    }

    // ---- the switch: two halves, the one that is shown stands out and is lit ----

    static final String[] GEAR = {
            "..#..#..",
            ".######.",
            "###..###",
            ".#....#.",
            ".#....#.",
            "###..###",
            ".######.",
            "..#..#.."};
    static final String[] EYE = {
            "...###...",
            ".##...##.",
            "#...#...#",
            "#..###..#",
            "#...#...#",
            ".##...##.",
            "...###..."};

    static BufferedImage button(boolean sculk, boolean hover) {
        return CradleArt.paint(34, 12, (x, y) -> {
            if (x == 0 || y == 0 || x == 33 || y == 11) return hover ? 0xFFFFFFFF : solid(BLACK);
            boolean right = x > 16, on = right == sculk;
            int u = right ? x - 17 : x - 1, gx = u - (right ? 3 : 4), gy = y - 2; // each half is 16 x 10
            String[] picture = right ? EYE : GEAR;
            boolean sign = gx >= 0 && gy >= 0 && gy < picture.length && gx < picture[0].length() && picture[gy].charAt(gx) == '#';
            boolean light = u == 0 || y == 1, dark = u == 15 || y == 10;
            if (!on) return solid(sign ? right ? TEAL[1] : COPPER[2] : light ? 0x07080A : 0x14171B);
            if (right) return solid(sign ? TEAL[3] : light ? BONE[5] : dark ? BONE[1] : FLESH[2]);
            return solid(sign ? AMBER[2] : light ? COPPER[5] : dark ? COPPER[1] : IRON[2]);
        });
    }
}
