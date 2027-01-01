import dev.scultech.client.render.scultech.ScultechBody;
import dev.scultech.client.render.scultech.ScultechShape;
import dev.scultech.client.render.scultech.ScultechShape.Box;
import dev.scultech.client.render.scultech.ScultechShape.Kind;
import dev.scultech.client.render.scultech.ScultechShape.Skin;
import dev.scultech.client.render.silt.SiltShape.Piece;
import java.awt.image.BufferedImage;

/**
 * Paints the SculTech suit from the table its model is built from, and its item. Every pixel asks where it is on the body, so nothing breaks at the edge of a box.
 * Colours and motifs are those of tools/Logo.java. Run with: bash tools/scultech_art.sh
 */
public final class ScultechArt {
    static final int[] IRON = Logo.IRON, COPPER = Logo.COPPER, DARK = {0x0C0E11, 0x15181D, 0x1D2127, 0x272C33, 0x323841, 0x454D58},
            FLESH = {0x05090C, 0x0A1418, 0x0F2025, 0x142D32, 0x1B3A40, 0x275058}, AMBER_OFF = {0x4A2B12, 0x7A4818, 0xA8661E}, AMBER_ON = {0xF08A1E, 0xFFB23E, 0xFFE08A},
            GREY = {0x868686, 0xA8A8A8, 0xC2C2C2, 0xD8D8D8, 0xECECEC, 0xFFFFFF};
    static final int GLOW = Logo.GLOW, DIM = Logo.GLOW_DIM, WHITE = 0xE8FFFF;

    static final int SIZE = ScultechShape.TEXTURE_SIZE * SiltSuitArt.S;
    static final BufferedImage base = image(), paint = image(), trim = image(), lamp = image(), glow = image(), vein = image(), seam = image(), spread = image(), wire = image(), flash = image();
    /** A beat of the heart on its way through the veins. */
    static final BufferedImage[] wave = new BufferedImage[ScultechBody.WAVES];

    private static BufferedImage image() {
        return new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    }

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < wave.length; i++) wave[i] = image();
        for (Box b : ScultechShape.BOXES) {
            double ox = b.tilt() == null ? 0 : b.tilt().px(), oy = b.tilt() == null ? 0 : b.tilt().py(), oz = b.tilt() == null ? 0 : b.tilt().pz();
            SiltSuitArt.faces(b, (px, py, x, y, z, nx, ny, nz, edge) -> pixel(b, px, py, x + ox, y + oy, z + oz, nx, ny, nz, edge));
        }
        String[] names = {"", "_paint", "_trim", "_lamp", "_glow", "_vein", "_seam", "_spread", "_wire", "_flash"};
        BufferedImage[] all = {base, paint, trim, lamp, glow, vein, seam, spread, wire, flash};
        for (int i = 0; i < all.length; i++) ArtMaker.save(all[i], "entity/scultech/suit" + names[i]);
        for (int i = 0; i < wave.length; i++) ArtMaker.save(wave[i], "entity/scultech/suit_wave" + i);
        item();
    }

    private static void pixel(Box box, int px, int py, double x, double y, double z, int nx, int ny, int nz, boolean edge) {
        Piece piece = box.piece();
        boolean trunk = piece == Piece.HEAD || piece == Piece.CHEST || piece == Piece.PELVIS, back = nz > 0;
        // Every layer that goes all the way round belongs to one half only.
        double line = ny == 0 ? ScultechShape.seam((float) y, back) : ScultechShape.seam((float) z * 0.9F + (ny < 0 ? 2F : 9F), true), off = x - line;
        boolean right = piece == Piece.RIGHT_ARM || piece == Piece.RIGHT_LEG || trunk && off < 0;
        int row = row(y);
        float reach = ScultechShape.reach(piece, (float) y);
        // For the hologram in the chamber.
        flash.setRGB(px, py, -1);
        if (edge && box.kind() != Kind.UNDER) wire.setRGB(px, py, -1);

        if (box.kind() == Kind.UNDER) {
            double value = 0.35 + 0.25 * (ArtMaker.hash((int) Math.floor(x * 2) + 31 * (int) Math.floor(z * 2), row, 500) - 0.5);
            base.setRGB(px, py, ArtMaker.pick(right ? DARK : FLESH, value));
            mark(px, py, reach - 2.5F + jitter(x, y, z, right));
            return;
        }
        if (box.kind() == Kind.TECH && !right || box.kind() == Kind.SCULK && trunk && off < -1.1) return;

        float when = box.kind() == Kind.SEAM || trunk && Math.abs(off) < 1.1 && box.kind() != Kind.PLATE ? closes(piece, y) : reach + jitter(x, y, z, right);
        if (box.kind() == Kind.SEAM) when = Math.min(46F, when + 1F);
        mark(px, py, when);
        if (box.skin() == Skin.HEART) heart(px, py, x, y, nx, ny, nz);
        else if (box.kind() == Kind.TECH || box.kind() == Kind.PLATE) tech(box, px, py, x, y, z, nx, ny, nz, edge, off, trunk);
        else sculk(box, px, py, x, y, z, nx, ny, nz, off, trunk);
    }

    private static int row(double y) {
        return Math.floorMod((int) Math.floor((y + 9) * 2), 1_000);
    }

    /** From the belt up over the face, while the heart begins to beat. */
    private static float closes(Piece piece, double y) {
        return (float) Math.clamp(40 + (12 - y) / 20 * 6, 40, 46);
    }

    /** Sculk creeps in tongues, plates come row by row. */
    private static float jitter(double x, double y, double z, boolean right) {
        if (right) return (float) (1.5 - Math.floorMod((int) Math.floor(y + 40), 3)) * 0.9F;
        return (float) (4.5 * (SymbiotePainter.noise(x * 0.7 + 20, y * 0.25 + 20, z * 0.7 + 20, 510) - 0.5) + 1.6 * (ArtMaker.hash((int) Math.floor(x) + 31 * (int) Math.floor(z), (int) Math.floor(y), 511) - 0.5));
    }

    private static void mark(int px, int py, float tick) {
        spread.setRGB(px, py, Math.clamp(Math.round(tick * ScultechShape.STEPS), 1, 250) << 24);
    }

    // ---- the tech half

    private static void tech(Box box, int px, int py, double x, double y, double z, int nx, int ny, int nz, boolean edge, double off, boolean trunk) {
        Piece piece = box.piece();
        boolean plate = box.kind() == Kind.PLATE, front = nz < 0;
        double dice = ArtMaker.hash((int) Math.floor(x * 2) + 31 * (int) Math.floor(z * 2), (int) Math.floor(y * 2), 520 + piece.ordinal());
        int[] metal = box.skin() == Skin.COPPER ? COPPER : IRON;
        double value = 0.68 - 0.016 * (trunk ? y : 1.2 * y) + (ny < 0 ? 0.16 : ny > 0 ? -0.34 : nx != 0 ? -0.1 : nz > 0 ? -0.06 : 0) + (dice - 0.5) * 0.1;
        boolean light = false;
        if (plate) {
            double top = y - box.cy() + box.h() / 2.0, low = box.h() - top;
            if (ny == 0 && top < 0.5) value += 0.3;
            else if (ny == 0 && low < 0.5) value -= 0.3;
            else if (edge && ny == 0) value -= 0.12;
            light = light(box, x, y, z, nx, ny, nz);
            boolean rim = ny == 0 && top < 0.5 && box.h() >= 3 && box.skin() == Skin.IRON && (piece == Piece.RIGHT_ARM || piece == Piece.CHEST);
            if (rim) { // plates end in copper
                metal = COPPER;
                value = nx != 0 ? 0.75 : 0.9;
            }
            if (box.skin() == Skin.COPPER && piece == Piece.CHEST && ny > 0) { // the mouth of the thruster
                light = !edge;
                metal = DARK;
            }
            if (!edge && dice > 0.985) value += 0.3; // a rivet
        } else {
            double local = piece == Piece.HEAD ? y + 8 : y;
            // Joints stay dark: elbow, knee, the soles, between breast and belt.
            boolean joint = switch (piece) {
                case RIGHT_ARM -> y > 2.9 && y < 4.4 || y > 9;
                case RIGHT_LEG -> y > 5.9 && y < 6.9;
                case CHEST -> y > 5.4 && Math.floorMod((int) Math.floor(y * 2), 2) == 0;
                case HEAD -> front ? y > -2.5 && x > -2.6 && Math.floorMod((int) Math.floor(y * 2), 2) == 0 || visor(x, y) == 1 : y > -1;
                default -> false;
            };
            boolean groove = switch (piece) {
                case RIGHT_ARM -> Math.abs(y - 7.25) < 0.26;
                case RIGHT_LEG -> Math.abs(y - 9.25) < 0.26 || Math.abs(y - 3.75) < 0.26;
                case HEAD -> !front && Math.abs(y + 5.75) < 0.26 || nz > 0 && Math.abs(y + 2.75) < 0.26;
                case PELVIS -> Math.abs(y - 8.25) < 0.26;
                default -> false;
            };
            if (piece == Piece.HEAD && (ny < 0 || y < -5.5) && off > -1.3) metal = COPPER;
            if (piece == Piece.RIGHT_ARM && y > 2.4 && y < 3 || piece == Piece.RIGHT_ARM && y > 8.5 && y < 9) metal = COPPER;
            if (joint) metal = DARK;
            if (groove) value -= 0.38;
            if (Math.floorMod((int) Math.floor(local * 2), 7) == 0) value += 0.07;
            light = piece == Piece.HEAD && front && visor(x, y) == 2 || light(box, x, y, z, nx, ny, nz);
        }
        // The last row before the sculk: a dark edge, and where a root of it grips, the root.
        if (!plate && trunk && ny == 0) {
            if (grips(y, off, nz > 0)) {
                flesh(px, py, 0.55 + 0.3 * dice, off < -2.1 || dice > 0.8);
                if (off < -2.1) veins(px, py, GLOW, 1);
                return;
            }
            if (off > -0.5) {
                metal = DARK;
                value = 0.15 + 0.3 * dice;
                light = false;
            }
        }
        if (light) {
            amber(px, py, piece == Piece.HEAD && front ? y < -4 ? 0.95 : 0.55 : 0.35 + 0.5 * dice);
            return;
        }
        base.setRGB(px, py, ArtMaker.pick(metal, value));
        (metal == IRON ? paint : trim).setRGB(px, py, ArtMaker.pick(GREY, metal == DARK ? value * 0.9 : value));
        if (edge) seam.setRGB(px, py, 0xFF6A4C1C);
        if (metal == DARK) trim.setRGB(px, py, 0); // never painted
    }

    private static void amber(int px, int py, double bright) {
        base.setRGB(px, py, ArtMaker.pick(AMBER_OFF, bright));
        glow.setRGB(px, py, ArtMaker.pick(AMBER_ON, bright));
        lamp.setRGB(px, py, ArtMaker.pick(GREY, bright));
    }

    /** The eye of the logo. 0: plate, 1: its dark frame, 2: light. */
    private static int visor(double x, double y) {
        if (x > -3.5 && x < -1 && y > -4.5 && y < -3.5) return 2;
        return x < -0.5 && y > -5 && y < -3 ? 1 : 0;
    }

    /** Lines of light on the plates: thin, straight, with one bend. */
    private static boolean light(Box box, double x, double y, double z, int nx, int ny, int nz) {
        boolean front = nz < 0, out = nx < 0;
        if (ny != 0) return false;
        if (box.kind() == Kind.TECH) return switch (box.piece()) {
            case RIGHT_LEG -> front && near(x, -0.75) && y > 1 && y < 4 || out && near(z, 1.25) && y > 7 && y < 11;
            case RIGHT_ARM -> out && near(z, 1.75) && y > 4.5 && y < 8;
            case PELVIS -> front && near(y, 11.25) && x > -3 && x < -1 || nz > 0 && near(x, -0.75) && y > 7 && y < 8.5;
            default -> false;
        };
        boolean iron = box.skin() == Skin.IRON;
        return switch (box.piece()) {
            case CHEST -> iron && (front ? near(x, -2.25) && y > 2.4 && y < 4 || near(y, 2.25) && x < -2 && x > -3.6 : nz > 0 && near(x, -1.75) && y > 1.4 && y < 4.6) || !iron && nz > 0 && near(y, 2.75);
            case PELVIS -> iron && nz > 0 && near(y, 9.75) && x > -3.6 && x < -1.6;
            case HEAD -> iron && out && Math.abs(y + 4.1) < 0.6 && Math.abs(z - 0.3) < 0.6;
            case RIGHT_ARM -> iron ? box.h() == 3 ? out && near(y, -2.25) && Math.abs(z) < 2 : front && Math.abs(x + 1) < 0.6 && Math.abs(y - 6.6) < 1.1 : box.w() == 1 && out && Math.abs(y - 6.7) < 0.6 && Math.abs(z) < 0.6;
            case RIGHT_LEG -> iron && (front && box.h() == 3 ? near(x, -0.45) && y > 7.1 && y < 9.4 : box.h() == 2 && (front || out) && near(y, 10.75) && Math.abs(x + 0.4) < 1.2);
            default -> false;
        };
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.25;
    }

    // ---- the seam

    /** Roots of the sculk over the edge of the plates. */
    private static boolean grips(double y, double off, boolean back) {
        int row = Math.floorMod((int) Math.floor((y + 9) * 2) + (back ? 3 : 0), 9);
        if (off > 0 || off < -2.6) return false;
        return off > -1.3 ? row == 4 : row == (off < -2.1 ? 6 : 5);
    }

    /** Traces of the plates into the sculk. 0: none, 1: trace, 2: its end. */
    private static int trace(double y, double off, boolean back) {
        int row = Math.floorMod((int) Math.floor((y + 9) * 2) + (back ? 5 : 0), 11);
        if (off < 0 || off > 2.5) return 0;
        if (off < 1.5 ? row == 8 : row == 9) return off > 2 ? 2 : 1;
        return 0;
    }

    /** One half of it is a lamp, the other is alive, and in the middle both are white. */
    private static void heart(int px, int py, double x, double y, int nx, int ny, int nz) {
        boolean right = x < 0 || nx < 0;
        double far = Math.max(Math.abs(x), Math.abs(y - 3.5));
        if (nz >= 0 || far > 1) {
            boolean corner = Math.abs(x) > 1 && Math.abs(y - 3.5) > 1;
            if (right) {
                base.setRGB(px, py, ArtMaker.pick(corner ? DARK : COPPER, ny < 0 || y < 2.5 ? 0.85 : ny > 0 || y > 4.5 ? 0.25 : 0.55));
                if (!corner) trim.setRGB(px, py, ArtMaker.pick(GREY, 0.6));
            } else flesh(px, py, corner ? 0.2 : 0.75, false);
            return;
        }
        boolean hot = far < 0.5;
        seam.setRGB(px, py, 0xFFFFFFFF);
        if (right) {
            amber(px, py, hot ? 1 : 0.6);
            if (hot) glow.setRGB(px, py, 0xFFFFFBE8);
        } else {
            base.setRGB(px, py, 0xFF000000 | DIM);
            veins(px, py, hot ? WHITE : GLOW, 0);
        }
    }

    // ---- the sculk half

    private static void sculk(Box box, int px, int py, double x, double y, double z, int nx, int ny, int nz, double off, boolean trunk) {
        Piece piece = box.piece();
        boolean finger = box.kind() == Kind.SEAM, claw = box.skin() == Skin.CLAW;
        // From one place on the whole body, so that sinews and veins run on from limb to limb.
        double gx = x + (piece == Piece.LEFT_ARM ? 5 : piece == Piece.LEFT_LEG ? 1.9 : 0) + 20, gy = y + (piece == Piece.LEFT_ARM ? 2 : piece == Piece.LEFT_LEG ? 12 : 0) + 20, gz = z + 20;
        double sinew = 1 - Math.abs(2 * SymbiotePainter.noise(gx * 0.9 + SymbiotePainter.noise(gx * 0.3, gy * 0.3, gz * 0.3, 5) * 3, gy * 0.24, gz * 0.9, 530) - 1);
        double muscle = SymbiotePainter.noise(gx * 0.35, gy * 0.28, gz * 0.35, 531), dice = ArtMaker.hash((int) Math.floor(x * 2) + 31 * (int) Math.floor(z * 2), (int) Math.floor(y * 2), 532);
        double value = 0.14 + 0.38 * muscle + 0.34 * sinew * sinew + (ny < 0 ? 0.14 : ny > 0 ? -0.2 : 0);
        if (box.kind() == Kind.LIVING) { // a little paler, and dark around its foot
            double top = y - box.cy() + box.h() / 2.0;
            value += top < 0.5 ? 0.22 : top > box.h() - 0.5 ? -0.18 : 0.06;
        }
        if (claw) value = 0.75 - 0.2 * (y - 9.5);
        if (finger) value = 0.45 + 0.35 * dice;

        int shine = 0;
        if (!claw && !finger) shine = line(gx, gy, gz, 0.33, 0.2, 533) < 0.27 ? dice > 0.8 ? 3 : 2 : line(gx, gy, gz, 0.5, 0.42, 534) < 0.25 && muscle > 0.52 ? 1 : 0;
        if (claw && y > 11.2) shine = 2;
        if (finger) shine = x < box.cx() - box.w() / 2.0 + 0.5 ? 3 : dice > 0.75 ? 1 : 0;

        if (trunk && box.kind() == Kind.SCULK && ny == 0) {
            int trace = piece == Piece.HEAD && nz < 0 && eye(x, y) > 0 ? 0 : trace(y, off, nz > 0);
            if (trace == 1) {
                amber(px, py, 0.5 + 0.3 * dice);
                return;
            }
            if (trace == 2) { // where both lights meet
                base.setRGB(px, py, 0xFF000000 | DIM);
                veins(px, py, WHITE, 0);
                glow.setRGB(px, py, 0xFF000000 | Logo.AMBER_HOT);
                lamp.setRGB(px, py, -1);
                seam.setRGB(px, py, -1);
                return;
            }
        }
        if (trunk && off > -0.01 && off < 2 && box.kind() == Kind.SCULK && ny == 0) shine = off > 0.5 ? 0 : row(y) % 3 == 0 ? 3 : 2; // dark beside the line, or it would not stand out
        if (piece == Piece.HEAD && nz < 0 && box.kind() == Kind.SCULK) {
            int eye = eye(x, y);
            if (eye == 1) {
                value = 0;
                shine = 0;
            } else if (eye > 1) {
                base.setRGB(px, py, 0xFF000000 | DIM);
                veins(px, py, eye == 3 ? WHITE : GLOW, 0);
                return;
            }
        }
        if (trunk && Math.abs(off) < 1) seam.setRGB(px, py, 0xFF000000 | (off > 0 ? GLOW : DIM));
        flesh(px, py, value, shine > 0);
        if (shine > 0) veins(px, py, shine == 3 ? GLOW : shine == 2 ? 0x189AA5 : 0x0F6068, distance(piece, x, y, z));
    }

    /** Pixels to the nearest line where a soft noise is one half: lines that wind and never end, and are as thin everywhere. */
    private static double line(double x, double y, double z, double wide, double high, int seed) {
        double e = 0.25, n = SymbiotePainter.noise(x * wide, y * high, z * wide, seed), dx = SymbiotePainter.noise((x + e) * wide, y * high, z * wide, seed) - n,
                dy = SymbiotePainter.noise(x * wide, (y + e) * high, z * wide, seed) - n, dz = SymbiotePainter.noise(x * wide, y * high, (z + e) * wide, seed) - n;
        return Math.abs(n - 0.5) / Math.max(0.012, Math.sqrt(dx * dx + dy * dy + dz * dz) / e);
    }

    private static void flesh(int px, int py, double value, boolean vein) {
        base.setRGB(px, py, vein ? 0xFF0F4A50 : ArtMaker.pick(FLESH, value));
    }

    /** far: blocks of the body from the heart, for the beat; 0: always lit. */
    private static void veins(int px, int py, int colour, double far) {
        vein.setRGB(px, py, 0xFF000000 | colour);
        if (far > 0) wave[Math.floorMod((int) (far * 0.55), wave.length)].setRGB(px, py, 0xFF000000 | (colour == GLOW ? WHITE : GLOW));
    }

    private static double distance(Piece piece, double x, double y, double z) {
        return switch (piece) {
            case LEFT_ARM -> 6 + Math.max(0, y + 2);
            case LEFT_LEG -> 10 + y;
            case HEAD -> 4 - y;
            default -> 1 + Math.sqrt(x * x + (y - 3.5) * (y - 3.5) + (z + 2) * (z + 2));
        };
    }

    /** Three, none as big as another. 1: its dark rim, 2: light, 3: the brightest. */
    private static int eye(double x, double y) {
        int best = 0;
        for (double[] e : new double[][] {{1.9, -4.1, 1, 0.75}, {3.05, -5.9, 0.5, 0.5}, {3.2, -2.1, 0.5, 0.5}}) {
            double dx = Math.abs(x - e[0]), dy = Math.abs(y - e[1]);
            if (dx < e[2] && dy < e[3]) best = dx < 0.5 && dy < 0.5 && (e[2] > 0.6 || x < e[0]) ? 3 : 2;
            else if (dx < e[2] + 0.5 && dy < e[3] + 0.5) best = Math.max(best, 1);
        }
        return best;
    }

    // ---- the item

    /** a-f iron, A-F copper, k dark, m-o amber: these take paint. 1-5 sculk, x y z its light, w where both meet. */
    private static final String[] ITEM = {
            "....DEy...4.y...",
            "....eDx3.3.3....",
            "....eDy443......",
            "....mnx5z3......",
            "....bCy343......",
            "...FEFwy44y44...",
            "..fedekx4345y3..",
            "..edcnowzy44x3..",
            "..cbkdewx3434x3.",
            "..DC.cby43y.33y.",
            "..cb.DCx4x3.23..",
            "..k..dey443.y.x.",
            ".....nckx43.....",
            ".....DC.3x4.....",
            ".....dn.43x.....",
            "....edc.2343...."};

    private static void item() throws Exception {
        BufferedImage whole = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        BufferedImage[] parts = new BufferedImage[4]; // what never takes paint, and three greys
        for (int i = 0; i < parts.length; i++) parts[i] = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char c = ITEM[y].charAt(x);
            if (c == '.') continue;
            int rgb, part = 0, tone = 0;
            if (c >= 'a' && c <= 'f') {
                rgb = IRON[c - 'a'];
                part = 1;
                tone = c - 'a';
            } else if (c >= 'A' && c <= 'F') {
                rgb = COPPER[c - 'A'];
                part = 2;
                tone = c - 'A';
            } else if (c >= 'm' && c <= 'o') {
                rgb = AMBER_ON[c - 'm'];
                part = 3;
                tone = 2 * (c - 'm') + 1;
            } else rgb = c == 'k' ? DARK[1] : c == 'x' ? DIM : c == 'y' ? GLOW : c == 'z' ? WHITE : c == 'w' ? 0xFFFFFF : FLESH[c - '0'];
            whole.setRGB(x, y, 0xFF000000 | rgb);
            parts[part].setRGB(x, y, part == 0 ? 0xFF000000 | rgb : 0xFF000000 | new int[] {0x50, 0x74, 0x98, 0xBC, 0xDE, 0xFF}[tone] * 0x010101);
        }
        ArtMaker.save(whole, "item/scultech_suit"); // the item definition and its model are written by hand
        String[] names = {"_flesh", "_paint", "_trim", "_lamp"};
        for (int i = 0; i < parts.length; i++) ArtMaker.save(parts[i], "item/scultech_suit" + names[i]);
    }

    private ScultechArt() {}
}
