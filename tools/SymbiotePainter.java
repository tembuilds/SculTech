import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.symbiote.SymbioteShape;
import dev.scultech.client.render.symbiote.SymbioteShape.Box;
import dev.scultech.client.render.symbiote.SymbioteShape.Kind;
import dev.scultech.client.render.symbiote.SymbioteShape.Material;
import dev.scultech.client.render.symbiote.SymbioteShape.Piece;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints everything the symbiote is made of, from the same table as the model. Not part of the mod. Run with: bash tools/symbiote.sh
 *
 * symbiote.png        the body
 * symbiote_glow.png   veins and eyes, in grey: the game multiplies them with the genome's colour
 * symbiote_edge.png   the glowing front while it spreads, grey as well
 * symbiote_on.png     alpha = when a pixel appears: tick of symbiote_manifest * 5, or for veins the distance from the breastbone * 250
 * symbiote_off.png    alpha = (24 - tick of symbiote_retract at which it is gone) * 10
 * gui/symbiote_veins.png: a corner of the screen being overgrown
 * symbiote_strand.png and _strand_glow: tendrils. 4 sides next to each other, 8 kinds of segment from root to tip.
 */
public final class SymbiotePainter {
    /** Texture pixels per model pixel. */
    static final int S = 2;
    static final File OUT = new File("src/main/resources/assets/scultech/textures");

    static final int[] FLESH = {0x04080B, 0x070E12, 0x0B161B, 0x102026, 0x162D33, 0x1E3F45, 0x2C5A60};
    static final int[] SHELL = {0x05090C, 0x0A1217, 0x111E24, 0x1A2E35, 0x25424A, 0x37606A, 0x558791};
    static final int[] BONE = {0x0C1519, 0x1F2B2C, 0x474B42, 0x7C7763, 0xA79E84, 0xC9BFA3, 0xE6DEC6};
    static final int[] GOO = {0x030608, 0x060B0E, 0x0A1418, 0x0F1D22, 0x17323A, 0x2D616B};

    static BufferedImage base, glow, edge, on, off;

    public static void main(String[] args) throws Exception {
        int size = SymbioteShape.TEXTURE_SIZE * S;
        base = image(size, SymbioteShape.TEXTURE_HEIGHT * S);
        glow = image(size, SymbioteShape.TEXTURE_HEIGHT * S);
        edge = image(size, SymbioteShape.TEXTURE_HEIGHT * S);
        on = image(size, SymbioteShape.TEXTURE_HEIGHT * S);
        off = image(size, SymbioteShape.TEXTURE_HEIGHT * S);
        int seed = 1;
        for (Piece piece : SymbioteShape.PIECES) for (Box box : piece.boxes()) box(piece, box, seed++);
        save(base, "entity/form/symbiote");
        save(glow, "entity/form/symbiote_glow");
        save(edge, "entity/form/symbiote_edge");
        save(on, "entity/form/symbiote_on");
        save(off, "entity/form/symbiote_off");
        strand();
        corner();
    }

    // ---- boxes ----

    interface Texel { void at(int u, int v, double x, double y, double z, int face, int a, int b, int w, int h); }

    /** The six faces the way ModelPart lays them out. face: 0 top, 1 underside, 2 front, 3 back, 4 right (-x), 5 left. a, b: texel in the face. */
    static void walk(Box b, Texel out) {
        int u = b.u() * S, v = b.v() * S, w = b.w() * S, h = b.h() * S, d = b.d() * S;
        double x0 = b.x(), y0 = b.y(), z0 = b.z(), x1 = x0 + b.w(), y1 = y0 + b.h(), z1 = z0 + b.d(), p = 1.0 / S, c = p / 2;
        for (int s = 0; s < w; s++) {
            for (int t = 0; t < d; t++) {
                out.at(u + d + s, v + t, x0 + s * p + c, y0, z1 - t * p - c, 0, s, t, w, d);
                out.at(u + d + w + s, v + t, x0 + s * p + c, y1, z1 - t * p - c, 1, s, t, w, d);
            }
            for (int t = 0; t < h; t++) {
                out.at(u + d + s, v + d + t, x0 + s * p + c, y0 + t * p + c, z0, 2, s, t, w, h);
                out.at(u + 2 * d + w + s, v + d + t, x1 - s * p - c, y0 + t * p + c, z1, 3, s, t, w, h);
            }
        }
        for (int s = 0; s < d; s++) {
            for (int t = 0; t < h; t++) {
                out.at(u + s, v + d + t, x0, y0 + t * p + c, z1 - s * p - c, 4, s, t, d, h);
                out.at(u + d + w + s, v + d + t, x1, y0 + t * p + c, z0 + s * p + c, 5, s, t, d, h);
            }
        }
    }

    static void box(Piece piece, Box box, int seed) {
        Material m = box.material();
        double px = piece.limb().x + piece.x(), py = piece.limb().y + piece.y(), pz = piece.limb().z + piece.z();
        double reach = 0.1;
        for (int i = 0; i < 8; i++) {
            reach = Math.max(reach, len(box.x() + (i & 1) * box.w(), box.y() + (i >> 1 & 1) * box.h(), box.z() + (i >> 2) * box.d()));
        }
        double far = reach;
        double[][] veins = m == Material.FLESH || m == Material.VEINS || m == Material.NECK_VEINS || m == Material.HAND_VEINS ? veins(piece, box, seed) : null;
        int stripW = 2 * (box.d() + box.w()) * S;

        walk(box, (u, v, x, y, z, face, a, b, w, h) -> {
            double gx = px + x, gy = py + y, gz = pz + z;
            boolean top = b == 0, left = a == 0, bottom = b == h - 1, right = a == w - 1;
            double light = face == 0 ? 0.2 : face == 1 ? -0.2 : 0.08 - 0.16 * b / h;
            int colour = 0;
            switch (m) {
                case FLESH -> {
                    // Sinews: ridges drawn out along the limb, over broad soft muscles.
                    double sinew = 1 - Math.abs(2 * noise(gx * 0.9 + noise(gx * 0.3, gy * 0.3, gz * 0.3, 5) * 3, gy * 0.22, gz * 0.9, 11) - 1);
                    double muscle = noise(gx * 0.33, gy * 0.26, gz * 0.33, 23);
                    double value = 0.12 + 0.36 * muscle + 0.34 * sinew * sinew + light;
                    if (sinew > 0.93 && muscle > 0.5 && hash(u, v / 2, 3) > 0.35) value += 0.26; // wet highlights
                    if (piece.kind() != Kind.COVER) {
                        if (top) value += 0.2;
                        if (left && face != 0) value += 0.1;
                        if (bottom || right) value -= 0.2;
                    }
                    colour = pick(FLESH, value);
                }
                case GOO -> {
                    double value = 0.3 + 0.4 * noise(gx * 0.5, gy * 0.35, gz * 0.5, 31) + light;
                    if (a > 0 && a < w - 1 && b == 1 || a == 1 && b > 0 && b < h / 2 && w > 2) value += 0.45;
                    colour = pick(GOO, value);
                }
                case SHELL -> {
                    double value = 0.32 + light + 0.2 * (noise(gx * 0.8, gy * 0.3, gz * 0.8, 47) - 0.5);
                    if (h > 4 && b % 6 == 5 && face > 1) value -= 0.2; // growth rings
                    if (top) value = 0.5 + 0.42 * noise(gx * 0.7, gy * 0.7, gz * 0.7, 53); // a worn edge, not a drawn outline
                    else if (left) value += 0.24 * noise(gx, gy * 0.6, gz, 59) * 1.6;
                    if (bottom) value = 0.06;
                    else if (right) value -= 0.16;
                    if (hash(u, v, 9) > 0.94) value += 0.16;
                    colour = pick(SHELL, value);
                }
                case BONE -> {
                    double value = 0.08 + 0.95 * Math.pow(Math.clamp((len(x, y, z) - 1) / Math.max(1, far - 1), 0, 1), 0.8);
                    value += (hash(u / 2, v, 13) - 0.5) * 0.16 + light * 0.6;
                    if (right && w > 1) value -= 0.18;
                    colour = pick(BONE, value);
                }
                case GLOW -> {
                    double fromEdge = Math.min(Math.min(a, w - 1 - a), Math.min(b, h - 1 - b));
                    colour = 0xFF10282C;
                    int level = (int) (255 * Math.clamp(0.5 + 0.5 * fromEdge, 0, 1));
                    glow.setRGB(u, v, grey(level));
                }
                default -> { }
            }

            double vein = 0;
            if (veins != null && face > 1) {
                int strip = switch (face) { case 4 -> a; case 2 -> box.d() * S + a; case 5 -> (box.d() + box.w()) * S + a; default -> (2 * box.d() + box.w()) * S + a; };
                vein = veins[strip][b];
                if (m == Material.FLESH && vein <= 0) { // swollen skin beside a vein
                    double beside = Math.max(veins[(strip + 1) % stripW][b], veins[(strip + stripW - 1) % stripW][b]);
                    if (beside > 0.55) colour = opaque(FLESH[b % 5 == 0 ? 3 : 4]);
                }
            }
            if (vein > 0) {
                int level = vein > 0.88 ? 255 : vein > 0.7 ? 185 : vein > 0.5 ? 115 : 60;
                glow.setRGB(u, v, grey(level));
                if (m == Material.FLESH) colour = opaque(0x0E2F35);
            }
            if (colour != 0) base.setRGB(u, v, opaque(colour));
            edge.setRGB(u, v, grey((int) (150 + 105 * hash(u, v, 71))));
            on.setRGB(u, v, (int) Math.clamp(Math.round(appears(piece, gx, gy, gz)), 1, 254) << 24 | 0xFFFFFF);
            off.setRGB(u, v, (int) Math.clamp(Math.round((24 - leaves(piece, gx, gy, gz)) * 10), 1, 254) << 24 | 0xFFFFFF);
        });
    }

    // ---- when ----

    static double soft(double x, double y, double z) {
        return (noise(x * 0.38, y * 0.38, z * 0.38, 61) - 0.5) * 1.3 + (noise(x, y, z, 67) - 0.5) * 0.7;
    }

    static double appears(Piece piece, double x, double y, double z) {
        double wild = soft(x, y, z); // about -1 .. 1
        if (piece.kind() == Kind.VEIN || piece.kind() == Kind.HOST) {
            double r = switch (piece.limb()) {
                case BODY -> 0.4 * len(x - 0.5, y - 3, z + 2) / 11;
                case HEAD -> 0.3 + 0.4 * -y / 8;
                case LEFT_ARM, RIGHT_ARM -> 0.25 + 0.65 * y / 12;
                default -> 0.35 + 0.6 * (y - 12) / 12;
            };
            return 4 + 240 * Math.clamp(r + 0.05 * wild, 0, 1);
        }
        double tick = switch (piece.limb()) {
            case BODY -> Math.clamp(6.4 + 1.38 * len(x - 0.8, y - 3, z + 2) + 2.2 * wild, 6, 21.6);
            case LEFT_ARM -> Math.clamp(18.4 + y / 12 * 6.6 + 1.7 * wild, 18, 25.7);
            case RIGHT_ARM -> Math.clamp(20 + y / 12 * 6.8 + 1.7 * wild, 19.5, 27.7);
            case LEFT_LEG -> Math.clamp(24.3 + (y - 12) / 12 * 6.8 + 1.7 * wild, 24, 31.7);
            case RIGHT_LEG -> Math.clamp(26.3 + (y - 12) / 12 * 6.8 + 1.7 * wild, 25.6, 33.7);
            case HEAD -> face(x, y, z, wild);
        };
        return tick * 5;
    }

    /** Laced shut from the left at 35, the right at 38, the left at 41. The rest creeps up from the neck. */
    static double face(double x, double y, double z, double wild) {
        double creep = Math.clamp(33.6 - y / 8 * 7.4 + 1.4 * wild, 33, 42.6);
        if (z > -3.9) return creep;
        double row = y + 0.13 * x + 0.5 * wild; // slanted
        double fromLeft = (4 - x) / 8 * 2, fromRight = (x + 4) / 8 * 2;
        double tick = row > -5.4 && row < -3.2 ? 35 + fromLeft : row >= -3.2 && row < -1 ? 38 + fromRight : row <= -6.4 || row >= -1 ? 41 + fromLeft : 42.2;
        return tick + 0.3 * wild;
    }

    static double leaves(Piece piece, double x, double y, double z) {
        double wild = soft(x, y, z);
        return switch (piece.limb()) {
            case HEAD -> Math.clamp(4.4 + (z + 4) / 8 * 4.6 + 0.9 * wild, 4, 9.8);
            case LEFT_ARM, RIGHT_ARM -> Math.clamp(15 - y / 14 * 6.2 + wild, 8, 15.8);
            case LEFT_LEG, RIGHT_LEG -> Math.clamp(15 - (y - 12) / 12 * 6.2 + wild, 8, 15.8);
            case BODY -> Math.clamp(20.2 - (Math.abs(x) * 0.7 + (2 - z) * 0.9 + Math.abs(y - 4) * 0.12) + wild, 14, 20);
        };
    }

    // ---- veins ----

    /** Random walks over the unrolled sides of a box: [along the strip][down]. 0 = none .. 1 = trunk. */
    static double[][] veins(Piece piece, Box box, int seed) {
        int w = 2 * (box.d() + box.w()) * S, h = box.h() * S;
        double[][] out = new double[w][h];
        // Bare skin and second skin show the same veins.
        Random random = new Random(piece.id().replace("vein_", "cover_").hashCode() * 31L + box.h());
        double front = (box.d() + box.w() / 2.0) * S;
        switch (piece.limb()) {
            case BODY -> {
                if (piece.kind() == Kind.COVER || piece.kind() == Kind.VEIN) {
                    for (int i = 0; i < 9; i++) grow(out, random, front + 1, 3.2 * S, i * Math.PI * 2 / 11 + random.nextDouble() * 0.4, 1, 26 + random.nextInt(22));
                    double back = (2 * box.d() + 1.5 * box.w()) * S; // along the spine
                    for (int i = 0; i < 6; i++) grow(out, random, back, (1 + i * 1.9) * S, i % 2 * Math.PI + (random.nextDouble() - 0.5), 0.9, 14);
                } else {
                    for (int i = 0; i < 5; i++) grow(out, random, random.nextDouble() * w, 0, Math.PI / 2 + random.nextDouble() - 0.5, 0.75, h * 2);
                }
            }
            case HEAD -> {
                for (int i = 0; i < 7; i++) grow(out, random, i * w / 7.0, h - 1, -Math.PI / 2 + (random.nextDouble() - 0.5) * 0.7, 0.85, 8 + random.nextInt(12));
            }
            default -> {
                int count = piece.kind() == Kind.COVER || piece.kind() == Kind.VEIN || piece.kind() == Kind.HOST ? 4 : 1 + w / 24;
                for (int i = 0; i < count; i++) grow(out, random, (i + random.nextDouble() * 0.6) * w / count, 0, Math.PI / 2 + (random.nextDouble() - 0.5) * 0.5, 1, h + 8);
            }
        }
        // The hidden ones: only the first rows at the neck, only the last at the hands.
        if (box.material() == Material.NECK_VEINS) fade(out, h, piece.limb() == Limb.HEAD);
        if (box.material() == Material.HAND_VEINS) fade(out, h, true);
        return out;
    }

    static void fade(double[][] veins, int h, boolean downwards) {
        for (double[] column : veins) for (int y = 0; y < h; y++) column[y] *= 0.35 + 0.65 * (downwards ? y + 1.0 : h - y) / h;
    }

    static void grow(double[][] out, Random random, double x, double y, double angle, double strength, int length) {
        double heading = angle, w = out.length, h = out[0].length;
        for (int i = 0; i < length && strength > 0.2; i++) {
            int px = Math.floorMod((int) Math.floor(x), (int) w), py = (int) Math.floor(y);
            if (py < 0 || py >= h) return;
            out[px][py] = Math.max(out[px][py], strength);
            if (strength > 0.93 && i < 5) out[Math.floorMod(px + 1, (int) w)][py] = Math.max(out[Math.floorMod(px + 1, (int) w)][py], strength * 0.8);
            heading += (random.nextDouble() - 0.5) * 1.1 + (angle - heading) * 0.22;
            x += Math.cos(heading);
            y += Math.sin(heading);
            strength *= 0.972;
            if (random.nextDouble() < 0.085) grow(out, random, x, y, heading + (random.nextBoolean() ? 0.9 : -0.9), strength * 0.7, length / 2);
        }
    }

    // ---- tendrils ----

    /** 64 x 128: 4 sides of 16 pixels, 8 rows of segments of 16 pixels, root on top. */
    static void strand() throws Exception {
        BufferedImage skin = image(64, 128), light = image(64, 128);
        for (int row = 0; row < 8; row++) {
            for (int side = 0; side < 4; side++) {
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        // Coarse on purpose: a segment is only a few model pixels wide.
                        int cx = x / 4, cy = y / 4;
                        double value = 0.2 + 0.4 * noise(cx * 0.8 + side * 4, (cy + row * 4) * 0.6, row, 83) + (side == 0 ? 0.12 : side == 2 ? -0.1 : 0);
                        if (cy == 0) value += 0.3;
                        if (cy == 3) value -= 0.25;
                        if (cx == 0) value += 0.12;
                        int colour = pick(row == 7 ? BONE : FLESH, row == 7 ? 0.45 + 0.5 * y / 15.0 : value);
                        skin.setRGB(side * 16 + x, row * 16 + y, colour);
                        // A vein winding along two of the sides, a ring of light before the tip.
                        double wind = 1.5 + 1.2 * Math.sin((row * 16 + y) * 0.14 + side);
                        double level = (side == 1 || side == 3) && Math.abs(cx - wind) < 0.75 ? 0.95 - row * 0.05 : 0;
                        if (row == 6 && cy > 0) level = 1;
                        if (row == 7) level = 0;
                        if (level > 0) light.setRGB(side * 16 + x, row * 16 + y, grey((int) (255 * level)));
                    }
                }
            }
        }
        save(skin, "entity/form/symbiote_strand");
        save(light, "entity/form/symbiote_strand_glow");
    }

    /**
     * symbiote_veins.png: one corner of the screen being overgrown, 8 stages next to each other, 128 texels each. Upper row: the flesh, lower row: the light in it.
     */
    static void corner() throws Exception {
        int n = 128, stages = 8;
        double[][] born = new double[n][n], thick = new double[n][n];
        for (double[] row : born) java.util.Arrays.fill(row, 9);
        Random random = new Random(20);
        for (int i = 0; i < 9; i++) {
            double angle = (i + 0.2 + 0.6 * random.nextDouble()) / 9 * Math.PI / 2;
            creep(born, thick, random, -3, -3, angle, 0, 0.0065 + 0.004 * random.nextDouble(), 3.6 - 1.6 * random.nextDouble(), 0);
        }
        BufferedImage out = image(n * stages, n * 2);
        for (int stage = 0; stage < stages; stage++) {
            double now = (stage + 1.0) / stages;
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                // Film between the veins, thickest in the corner.
                double film = now * 1.05 - Math.hypot(x, y) / n * 1.9 + 0.5 * noise(x * 0.09, y * 0.09, 3, 5) - 0.25;
                double age = now - born[x][y];
                boolean vein = age > 0 && thick[x][y] < 0.35 + age * 2.2;
                if (vein || film > 0) {
                    int alpha = vein ? 255 : (int) Math.min(235, 90 + film * 420);
                    out.setRGB(stage * n + x, y, alpha << 24 | pick(FLESH, vein ? 0.45 + 0.4 * noise(x * 0.3, y * 0.3, 1, 9) - 0.3 * thick[x][y] : 0.12 + 0.3 * noise(x * 0.2, y * 0.2, 2, 7)) & 0xFFFFFF);
                }
                if (vein && thick[x][y] < 0.42) {
                    // Brightest where it is growing.
                    int level = (int) Math.min(255, 70 + 200 * Math.exp(-age * 5));
                    out.setRGB(stage * n + x, n + y, level << 24 | 0xFFFFFF);
                }
            }
        }
        save(out, "gui/symbiote_veins");
    }

    static void creep(double[][] born, double[][] thick, Random random, double x, double y, double angle, double time, double speed, double width, int depth) {
        double turn = 0, straight = angle;
        while (time < 1.02 && width > 0.45) {
            turn = turn * 0.8 + (random.nextDouble() - 0.5) * 0.15 - 0.012 * (angle - straight);
            angle += turn;
            x += Math.cos(angle);
            y += Math.sin(angle);
            time += speed;
            width *= 0.99;
            int r = (int) Math.ceil(width) + 1;
            for (int px = (int) x - r; px <= x + r; px++) for (int py = (int) y - r; py <= y + r; py++) {
                if (px < 0 || py < 0 || px >= born.length || py >= born.length) continue;
                double d = Math.hypot(px - x, py - y) / width;
                if (d > 1) continue;
                if (time < born[px][py] - 0.02 || d < thick[px][py]) thick[px][py] = d;
                born[px][py] = Math.min(born[px][py], time);
            }
            if (depth < 3 && random.nextDouble() < 0.035) {
                creep(born, thick, random, x, y, angle + (random.nextBoolean() ? 1 : -1) * (0.5 + 0.5 * random.nextDouble()), time, speed * 1.15, width * 0.72, depth + 1);
            }
        }
    }

    // ---- helpers ----

    static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(OUT, name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file);
    }

    static int opaque(int rgb) {
        return 0xFF000000 | rgb;
    }

    static int grey(int level) {
        return 0xFF000000 | level << 16 | level << 8 | level;
    }

    static int pick(int[] palette, double value) {
        return opaque(palette[Math.clamp((int) Math.floor(value * palette.length), 0, palette.length - 1)]);
    }

    static double len(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }

    static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    /** Smooth noise 0..1 of the place on the body, so patterns run on across the seams between limbs. */
    static double noise(double x, double y, double z, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = fade(x - ix), fy = fade(y - iy), fz = fade(z - iz), sum = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            sum += hash(ix + a + seed * 57, iy + b, iz + c) * (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (c == 1 ? fz : 1 - fz);
        }
        return sum;
    }

    static double fade(double t) {
        return t * t * (3 - 2 * t);
    }
}
