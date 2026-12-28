import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Skins of the Brood's creatures: dead flesh that sculk has grown through. Not part of the mod. Run with: bash tools/brood_art.sh. The boxes are those of BroodRenderer. */
public final class BroodArt {
    static final int[] SCULK = {0xFF03070A, 0xFF07131A, 0xFF0B1F28, 0xFF123440, 0xFF1B4A56, 0xFF2A6670};
    static final int[] FLESH = {0xFF1A2422, 0xFF27352F, 0xFF364A3F, 0xFF476052, 0xFF5A7866, 0xFF6E8E7A};
    static final int[] BONE = {0xFF4C4636, 0xFF6C644E, 0xFF8E866B, 0xFFB1A98B, 0xFFD0C9AC, 0xFFE9E4CF};
    static final int[] CLOTH = {0xFF14161B, 0xFF1D2128, 0xFF282E37, 0xFF343C47, 0xFF414B58, 0xFF4E5967};

    enum Stuff { ZOMBIE_SKIN, BONES, CLOTHES, HIDE, SHELL, SAC, SPIKE }

    static BufferedImage base, glow;
    static int seed;

    public static void main(String[] args) throws Exception {
        start(64, 64, 1);
        box(0, 0, 8, 8, 8, Stuff.ZOMBIE_SKIN);
        box(16, 16, 8, 12, 4, Stuff.CLOTHES);
        box(40, 16, 4, 12, 4, Stuff.ZOMBIE_SKIN);
        box(0, 16, 4, 12, 4, Stuff.CLOTHES);
        growths();
        face(new String[] {
                "........",
                ".s......",
                "........",
                "kGGk.kgk",
                "kGWk.kkk",
                "...n..s.",
                ".kkkkk..",
                "..t.t.t."});
        veins(40, 20, 16, 12, 5);
        veins(16, 20, 24, 12, 4);
        save("infested_zombie");

        start(64, 64, 2);
        box(0, 0, 8, 8, 8, Stuff.BONES);
        box(16, 16, 8, 12, 4, Stuff.BONES);
        box(40, 16, 2, 12, 2, Stuff.BONES);
        box(0, 16, 2, 12, 2, Stuff.BONES);
        ribs();
        growths();
        face(new String[] {
                "........",
                ".s....s.",
                "........",
                ".kkk.kkk",
                ".kGk.kWk",
                "...kk...",
                "........",
                ".tktktk."});
        veins(40, 18, 8, 12, 3);
        veins(0, 18, 8, 12, 3);
        save("infested_skeleton");

        start(128, 64, 3);
        box(0, 0, 7, 7, 7, Stuff.HIDE);
        box(0, 14, 6, 2, 5, Stuff.SHELL);
        box(28, 0, 14, 13, 8, Stuff.HIDE);
        box(72, 0, 6, 15, 6, Stuff.HIDE);
        box(96, 0, 5, 12, 5, Stuff.HIDE);
        box(0, 24, 10, 9, 5, Stuff.SHELL);
        box(0, 40, 5, 5, 3, Stuff.SAC);
        box(30, 24, 8, 4, 8, Stuff.SHELL);
        for (int i = 0; i < 2; i++) box(62 + i * 4, 24, 1, 5, 1, Stuff.SPIKE);
        // Four small eyes, and a chest torn open over something that glows.
        for (int[] eye : new int[][] {{8, 10}, {9, 10}, {12, 10}, {10, 8}, {12, 8}}) light(eye[0], eye[1], eye[0] == 9 ? 255 : 200);
        for (int y = 0; y < 9; y++) {
            int half = new int[] {0, 1, 1, 2, 3, 2, 2, 1, 0}[y];
            for (int x = -half; x <= half; x++) {
                boolean rim = Math.abs(x) == half;
                if (rim) base.setRGB(43 + x, 10 + y, SCULK[0]);
                else light(43 + x, 10 + y, x == 0 ? 255 : 170);
            }
        }
        veins(72, 6, 24, 15, 9);
        veins(28, 8, 44, 13, 8);
        veins(96, 5, 20, 12, 5);
        save("behemoth");
    }

    static void growths() {
        box(0, 32, 6, 5, 3, Stuff.SAC);
        box(18, 32, 3, 3, 2, Stuff.SAC);
        box(28, 32, 4, 2, 5, Stuff.SHELL);
        for (int i = 0; i < 3; i++) box(46 + i * 4, 32, 1, 5 - i, 1, Stuff.SPIKE);
        box(0, 40, 1, 1, 3, Stuff.SPIKE);
    }

    static void ribs() {
        for (int face = 0; face < 2; face++) {
            int x0 = face == 0 ? 20 : 32;
            for (int y = 0; y < 12; y++) for (int x = 0; x < 8; x++) {
                boolean spine = x == 3 || x == 4;
                if (!spine && (y % 2 == 1 || y > 8 && y < 11)) base.setRGB(x0 + x, 20 + y, SCULK[y % 3 == 0 ? 1 : 0]);
            }
        }
    }

    static void face(String[] rows) {
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            int u = 8 + x, v = 8 + y;
            switch (rows[y].charAt(x)) {
                case 'k' -> base.setRGB(u, v, SCULK[0]);
                case 'n' -> base.setRGB(u, v, SCULK[1]);
                case 's' -> base.setRGB(u, v, SCULK[3]);
                case 't' -> base.setRGB(u, v, BONE[4]);
                case 'g' -> light(u, v, 150);
                case 'G' -> light(u, v, 215);
                case 'W' -> light(u, v, 255);
                default -> { }
            }
        }
    }

    // ---- painting

    static void start(int w, int h, int s) {
        base = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        glow = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        seed = s * 1000;
    }

    static void light(int x, int y, int level) {
        base.setRGB(x, y, 0xFF123C42);
        glow.setRGB(x, y, 0xFF000000 | level << 16 | level << 8 | level);
    }

    /** All six faces, as ModelPart lays them out. */
    static void box(int u, int v, int w, int h, int d, Stuff stuff) {
        seed += 17;
        face(u + d, v, w, d, 0, stuff);
        face(u + d + w, v, w, d, 1, stuff);
        face(u, v + d, d, h, 2, stuff);
        face(u + d, v + d, w, h, 3, stuff);
        face(u + d + w, v + d, d, h, 2, stuff);
        face(u + 2 * d + w, v + d, w, h, 4, stuff);
    }

    /** side: 0 top, 1 underside, 2 sides, 3 front, 4 back */
    static void face(int u, int v, int w, int h, int side, Stuff stuff) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int px = u + x, py = v + y;
            double soft = noise(px * 0.45, py * 0.32), fine = hash(px, py), light = side == 0 ? 0.16 : side == 1 ? -0.2 : 0.06 - 0.14 * y / h;
            boolean edge = x == 0 || y == 0, low = x == w - 1 || y == h - 1;
            double value = 0.28 + 0.4 * soft + 0.16 * (fine - 0.5) + light;
            int[] ramp = switch (stuff) {
                case ZOMBIE_SKIN -> FLESH;
                case BONES, SPIKE -> BONE;
                case CLOTHES -> CLOTH;
                default -> SCULK;
            };
            // Sculk has the lower and the outer parts already.
            boolean taken = noise(px * 0.38 + 40, py * 0.38) > (stuff == Stuff.ZOMBIE_SKIN || stuff == Stuff.BONES ? 0.56 : stuff == Stuff.CLOTHES ? 0.5 : 2);
            if (taken) {
                ramp = SCULK;
                value -= 0.04;
            }
            if (stuff == Stuff.SHELL) value += edge ? 0.34 : low ? -0.24 : 0;
            if (stuff == Stuff.HIDE) value += (hash(px / 2, py / 3) - 0.5) * 0.24 + (low ? -0.1 : 0);
            if (stuff == Stuff.SPIKE) value = 0.95 - 0.7 * y / Math.max(1, h);
            if (stuff == Stuff.CLOTHES && !taken && y == h - 1 && fine > 0.45) ramp = SCULK; // torn hems
            base.setRGB(px, py, pick(ramp, value));
            if (taken && fine > 0.9 && side > 1) light(px, py, 90 + (int) (hash(py, px) * 90));
            if (stuff == Stuff.SAC) {
                double away = Math.max(Math.abs(x + 0.5 - w / 2.0) / (w / 2.0), Math.abs(y + 0.5 - h / 2.0) / (h / 2.0));
                if (side == 4 && w > 3) {
                    if (away < 0.75) light(px, py, (int) (255 - 150 * away - 40 * fine));
                } else if (fine > 0.7) light(px, py, 90);
            }
        }
    }

    /** Glowing threads that wander down the four sides of a box. */
    static void veins(int u, int v, int w, int h, int count) {
        for (int i = 0; i < count; i++) {
            int x = (int) (hash(seed + i, 7) * w), y = (int) (hash(seed + i, 9) * h * 0.4), length = 3 + (int) (hash(seed + i, 11) * h * 0.6);
            for (int k = 0; k < length && y < h; k++) {
                if ((base.getRGB(u + x, v + y) >>> 24) != 0) light(u + x, v + y, Math.max(60, 190 - k * 16));
                if (hash(seed + i * 31, k) > 0.55) x = Math.floorMod(x + (hash(seed + i * 37, k) > 0.5 ? 1 : -1), w);
                else y++;
            }
        }
    }

    static int pick(int[] ramp, double value) {
        return ramp[Math.clamp((int) (value * ramp.length), 0, ramp.length - 1)];
    }

    static double hash(int x, int y) {
        long n = x * 374761393L + y * 668265263L + seed * 1442695041L;
        n = (n ^ n >>> 13) * 1274126177L;
        return ((n ^ n >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }

    static double noise(double x, double y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double top = hash(ix, iy) + (hash(ix + 1, iy) - hash(ix, iy)) * fx, low = hash(ix, iy + 1) + (hash(ix + 1, iy + 1) - hash(ix, iy + 1)) * fx;
        return top + (low - top) * fy;
    }

    static void save(String name) throws Exception {
        for (boolean lights : new boolean[] {false, true}) {
            File file = new File("src/main/resources/assets/scultech/textures/entity/brood/" + name + (lights ? "_glow" : "") + ".png");
            file.getParentFile().mkdirs();
            ImageIO.write(lights ? glow : base, "png", file);
        }
    }
}
