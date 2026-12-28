
import dev.scultech.client.render.rivet.RivetShape;
import dev.scultech.gantry.GantryMenu;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Paints textures from the same tables the models are built from. Not part of the mod.
 * Run with: bash tools/art.sh
 */
public final class ArtMaker {
    /** Texture pixels per model pixel. */
    static final int S = 2;
    static final File OUT = new File("src/main/resources/assets/scultech/textures");

    public static void main(String[] args) throws Exception {
        rivet();
        blocks(); // pad and arms: GantryArt
        icons();
        screen();
    }

    // ---- helpers ----

    static BufferedImage image(int size) {
        return new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    }

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(OUT, name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file);
    }

    static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    /** Colour from a palette, dark to light, 0..1. Few steps, so it stays pixel art. */
    static int pick(int[] palette, double value) {
        int i = (int) Math.floor(value * palette.length);
        return 0xFF000000 | palette[Math.clamp(i, 0, palette.length - 1)];
    }

    // ---- the Rivet ----

    static final int[] IRON = {0x23272D, 0x343A42, 0x474F59, 0x5C6671, 0x76828D, 0x9AA6AF};
    static final int[] COPPER = {0x4A2417, 0x6E3621, 0x8F4A2C, 0xB0603A, 0xCF7D4E, 0xEBA673};
    static final int[] DARK = {0x101216, 0x181B20, 0x20242A, 0x2A2F37, 0x373D47, 0x4A525E};
    static final int[] AMBER_OFF = {0x2E1A0C, 0x4A2B12, 0x63401D};
    static final int[] AMBER_ON = {0xF08A1E, 0xFFB23E, 0xFFE08A};

    static final int[] PAINT = {0x868686, 0xA8A8A8, 0xC2C2C2, 0xD8D8D8, 0xECECEC, 0xFFFFFF};

    static BufferedImage suit;
    /** Only while the suit is painted: all copper in grey, for the second colour; the lamps in white; the edges in white. */
    static BufferedImage trim, lampWhite, wire;

    static void rivet() throws Exception {
        int size = RivetShape.TEXTURE_SIZE * S;
        BufferedImage base = image(size), glow = image(size), seam = image(size);
        BufferedImage suitPaint = image(size);
        trim = image(size);
        lampWhite = image(size);
        wire = image(size);
        List<RivetShape.Box> all = new ArrayList<>(RivetShape.BOXES);
        all.addAll(RivetShape.PACK);
        boxes(all, base, glow, seam, suitPaint);
        save(suitPaint, "entity/form/rivet_paint");
        save(base, "entity/form/rivet");
        save(glow, "entity/form/rivet_glow");
        save(seam, "entity/form/rivet_seam");
        save(trim, "entity/form/rivet_trim");
        save(lampWhite, "entity/form/rivet_lamp");
        save(wire, "entity/form/rivet_wire");
        BufferedImage flash = image(size);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) if (base.getRGB(x, y) >>> 24 > 0) flash.setRGB(x, y, -1);
        save(flash, "entity/form/rivet_flash");
        suit = base;
        trim = lampWhite = wire = null;
    }

    static void boxes(List<RivetShape.Box> boxes, BufferedImage base, BufferedImage glow, BufferedImage seam, BufferedImage paint) {
        int seed = 1;
        for (RivetShape.Box b : boxes) {
            int u = b.u(), v = b.v(), w = b.w(), h = b.h(), d = b.d();
            int[][] faces = {
                    {u + d, v, w, d, 1}, {u + d + w, v, w, d, -1}, // top, underside
                    {u, v + d, d, h, 0}, {u + d, v + d, w, h, 0}, {u + d + w, v + d, d, h, 0}, {u + 2 * d + w, v + d, w, h, 0}};
            for (int[] f : faces) face(base, glow, seam, b.painted() ? paint : null, b, f[0] * S, f[1] * S, f[2] * S, f[3] * S, f[4], seed++);
        }
    }

    /** paint: grey, to be tinted. The edges of a plate and its rivets are left out, there the metal shows. */
    static void face(BufferedImage base, BufferedImage glow, BufferedImage seam, BufferedImage paint, RivetShape.Box box, int x0, int y0, int w, int h, int up, int seed) {
        boolean lamp = box.material() == RivetShape.Material.GLOW;
        int[] palette = switch (box.material()) {
            case IRON -> IRON;
            case COPPER -> COPPER;
            case DARK -> DARK;
            case GLOW -> AMBER_OFF;
        };
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean top = y == 0, left = x == 0, bottom = y == h - 1, right = x == w - 1;
                // Light from above: a face gets darker downwards. Brushed noise, longer than high.
                double value = 0.56 - 0.24 * y / Math.max(1, h) + 0.10 * up;
                value += (hash(x / 3, y, seed) - 0.5) * 0.13 + (hash(x / 5, y / 4, seed + 77) - 0.5) * 0.12;
                if (w > 3 && h > 3) {
                    if (top) value = 0.95;
                    else if (left) value += 0.2;
                    if (bottom) value = 0.08;
                    else if (right) value -= 0.22;
                }
                if (box.material() == RivetShape.Material.COPPER && hash(x / 2, y / 2, seed + 5) > 0.93) value -= 0.28; // stains
                if (box.material() == RivetShape.Material.IRON && hash(x, y, seed + 9) > 0.985) value += 0.3; // scratches
                int colour = pick(palette, value);
                if (lamp) {
                    double fromEdge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
                    colour = pick(AMBER_OFF, 0.2 + 0.3 * fromEdge);
                    glow.setRGB(x0 + x, y0 + y, pick(AMBER_ON, w <= 2 || h <= 2 ? 0.7 : 0.1 + 0.4 * fromEdge));
                    if (lampWhite != null) lampWhite.setRGB(x0 + x, y0 + y, pick(PAINT, w <= 2 || h <= 2 ? 0.9 : 0.4 + 0.4 * fromEdge));
                }
                base.setRGB(x0 + x, y0 + y, colour);
                if (paint != null && w > 3 && h > 3 && !top && !left && !bottom && !right) paint.setRGB(x0 + x, y0 + y, pick(PAINT, value));
                if (trim != null && box.material() == RivetShape.Material.COPPER && (w <= 4 || h <= 4 || !top && !left && !bottom && !right)) trim.setRGB(x0 + x, y0 + y, pick(PAINT, value));
                if (top || left || bottom || right) seam.setRGB(x0 + x, y0 + y, 0xFFFFC46B);
                if (wire != null && (top || left || bottom || right)) wire.setRGB(x0 + x, y0 + y, 0xFFFFFFFF);
            }
        }
        if (box.rivets() && w >= 6 && h >= 5) {
            int in = 1;
            int[][] at = {{in, in + 1}, {w - 2 - in, in + 1}, {in, h - 3 - in + 1}, {w - 2 - in, h - 3 - in + 1}};
            for (int[] r : at) stud(base, paint, palette, x0 + r[0], y0 + r[1]);
            if (w >= 14) {
                stud(base, paint, palette, x0 + w / 2 - 1, y0 + in + 1);
                stud(base, paint, palette, x0 + w / 2 - 1, y0 + h - 3);
            }
        }
        // A dark joint across tall dark parts: they read as segments, not as a tube.
        if (box.material() == RivetShape.Material.DARK && h >= 10 && up == 0) {
            for (int y = 4; y < h - 2; y += 4) {
                for (int x = 0; x < w; x++) {
                    base.setRGB(x0 + x, y0 + y, 0xFF0A0B0E);
                    base.setRGB(x0 + x, y0 + y + 1, 0xFF000000 | DARK[4]);
                }
            }
        }
    }

    static void stud(BufferedImage base, BufferedImage paint, int[] palette, int x, int y) {
        stud(base, palette, x, y);
        if (paint != null) paint.setRGB(x, y, 2, 2, new int[4], 0, 2);
        if (trim != null) trim.setRGB(x, y, 2, 2, new int[4], 0, 2);
    }

    /** 2x2 dome with its shadow. */
    static void stud(BufferedImage image, int[] palette, int x, int y) {
        image.setRGB(x, y, 0xFF000000 | palette[5]);
        image.setRGB(x + 1, y, 0xFF000000 | palette[4]);
        image.setRGB(x, y + 1, 0xFF000000 | palette[3]);
        image.setRGB(x + 1, y + 1, 0xFF000000 | palette[0]);
    }

    // ---- blocks, 16 x 16 ----

    static void blocks() throws Exception {
        save(metal(IRON, 11, true), "block/gantry_plate");
        save(metal(IRON, 12, false), "block/gantry_iron");
        save(metal(COPPER, 13, false), "block/gantry_copper");
        save(metal(DARK, 14, false), "block/gantry_dark");
        int[][] lamps = {AMBER_OFF, {0x8A4A14, 0xB8691B, 0xD98324}, AMBER_ON};
        String[] names = {"off", "idle", "on"};
        for (int i = 0; i < 3; i++) {
            BufferedImage lamp = image(16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) lamp.setRGB(x, y, pick(lamps[i], 0.35 + 0.5 * hash(x / 2, y / 2, 40)));
            save(lamp, "block/gantry_lamp_" + names[i]);
            if (i < 2) save(monitor(i), "block/gantry_monitor_" + names[i]);
        }
    }

    /** Brushed metal that can be cut anywhere: every fourth row is a little step darker. */
    static BufferedImage metal(int[] palette, int seed, boolean plate) {
        BufferedImage image = image(16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double value = 0.52 + (hash(x / 3, y, seed) - 0.5) * 0.24 + (hash(x / 6, y / 5, seed + 1) - 0.5) * 0.18;
                if (plate) {
                    int py = y % 8;
                    if (py == 0) value = 0.9;
                    if (py == 7) value = 0.05;
                }
                image.setRGB(x, y, pick(palette, value));
            }
        }
        if (plate) for (int y : new int[] {2, 10}) for (int x : new int[] {5, 9}) stud(image, palette, x, y);
        return image;
    }

    static double fromMiddle(int x, int y) {
        // Between a circle and an octagon, like the pad itself.
        double dx = Math.abs(x - 7.5), dy = Math.abs(y - 7.5);
        return Math.max(Math.max(dx, dy), (dx + dy) * 0.74);
    }

    /** What the monitor at the front shows, 2 pixels per pixel of the block: a small suit between its readings. 0 off, 1 power, 2 at work. Used: 22 x 8. */
    static BufferedImage monitor(int state) {
        String[] man = {"..##..", ".####.", "######", "#.##.#", "#.##.#", "..##..", ".#..#.", ".#..#."};
        int[] ink = {0xFF10202A, 0xFF2FA9C4, 0xFF7FF0FF};
        BufferedImage image = image(32);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) image.setRGB(x, y, state == 0 ? 0xFF0B1116 : y % 2 == 0 ? 0xFF0B2A36 : 0xFF082029);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 6; x++) if (man[y].charAt(x) == '#') image.setRGB(8 + x, y, ink[state]);
        if (state == 0) {
            for (int i = 0; i < 4; i++) image.setRGB(2 + i, 5 - i, 0xFF1F2C35); // a reflection
            return image;
        }
        int[] left = {5, 3, 4}, right = state == 2 ? new int[] {5, 5, 4} : new int[] {2, 4, 1};
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 5; i++) {
                image.setRGB(1 + i, 1 + row * 2, i < left[row] ? ink[state] : 0xFF12404F);
                image.setRGB(16 + i, 1 + row * 2, i < right[row] ? 0xFFFFB23E : 0xFF4A2B12);
            }
        }
        return image;
    }

    // ---- item icons ----

    static final String[] CORE = {
            "................",
            "......dddd......",
            "....ddCccCdd....",
            "...dCcccccbCd...",
            "..dCcdddddddbd..",
            "..dcddaaaaddbd..",
            ".dCcdaAAAAadcbd.",
            ".dccdaAWWAadcbd.",
            ".dccdaAWWAadcbd.",
            ".dcbdaAAAAadbbd.",
            "..dcddaaaaddbd..",
            "..dbcddddddbbd..",
            "...dbccccbbbd...",
            "....ddbbbbdd....",
            "......dddd......",
            "................"};
    /** 1 legs, 2 torso, 3 arms, 4 helmet: which section a pixel belongs to, and its colour. */
    static final String[] SUIT = {
            "....dddddddd....",
            "....dHHIIIid....",
            "....dCccccbd....",
            "....dAaiiAad....",
            ".ddddiIccIidddd.",
            "dCCcdCccccbdCcbd",
            "dCccdCdAAdbdccbd",
            "dHiddcdAAdbddIid",
            "dIid.dbccbd.dIid",
            "dAad.dHIIid.dAad",
            ".dd.dHiccaid.dd.",
            "....dIiddIid....",
            "....dCcddcbd....",
            "....dIiddIid....",
            "...dHIiddIiid...",
            "...dddddddddd..."};

    static int section(int x, int y) {
        if (y <= 3 || y == 4 && x >= 5 && x <= 10) return 4;
        if (x <= 3 || x >= 12 || y <= 7 && (x == 4 || x == 11)) return 3;
        return y <= 8 ? 2 : 1;
    }

    static int colour(char c) {
        return 0xFF000000 | switch (c) {
            case 'd' -> DARK[1];
            case 'D' -> DARK[4];
            case 'i' -> IRON[2];
            case 'I' -> IRON[4];
            case 'H' -> 0xD3DADE;
            case 'b' -> COPPER[1];
            case 'c' -> COPPER[3];
            case 'C' -> COPPER[4];
            case 'a' -> AMBER_ON[0];
            case 'A' -> AMBER_ON[1];
            default -> 0xFFF3C4;
        };
    }

    static void icons() throws Exception {
        for (int built = 0; built <= 4; built++) {
            BufferedImage icon = image(16), paint = image(16);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    char c = (built == 0 ? CORE : SUIT)[y].charAt(x);
                    if (c == '.') continue;
                    boolean there = built == 0 || section(x, y) <= built;
                    // What is missing is a drawing: only its outline, in dull copper.
                    if (there) icon.setRGB(x, y, colour(c));
                    if (there && built > 0 && (c == 'i' || c == 'I' || y >= 5 && y <= 7 && (c == 'c' || c == 'C'))) paint.setRGB(x, y, c == 'I' || c == 'C' ? 0xFFECECEC : 0xFFB8B8B8);
                    else if (c == 'd') icon.setRGB(x, y, 0xFF6E3621);
                }
            }
            // The icons themselves were touched up since: only painted again if someone deletes them.
            if (!new File(OUT, "item/rivet_suit_" + built + ".png").exists()) save(icon, "item/rivet_suit_" + built);
            if (built > 0) save(paint, "item/rivet_suit_" + built + "_paint");
        }
    }

    // ---- the pad's screen ----

    static void screen() throws Exception {
        BufferedImage image = new BufferedImage(512, 256, BufferedImage.TYPE_INT_ARGB);
        plate(image, GantryMenu.WIDTH, GantryMenu.HEIGHT, 141);
        monitor(image, GantryMenu.HOLO_X, GantryMenu.HOLO_Y, GantryMenu.HOLO_W, GantryMenu.HOLO_H);
        sunk(image, GantryMenu.HOLO_X, GantryMenu.HOLO_Y + GantryMenu.HOLO_H + 5, GantryMenu.HOLO_W, 8, 0x0B0D10); // energy
        sunk(image, GantryMenu.PANEL_X - 2, 37, GantryMenu.PANEL_W + 4, 107, 0x20242A); // what the tabs show
        slot(image, GantryMenu.SUIT_X, GantryMenu.SUIT_Y);
        for (int i = 0; i < 4; i++) slot(image, GantryMenu.ARMOUR_X + i * 18, GantryMenu.ARMOUR_Y);
        for (int row = 0; row < 4; row++) for (int i = 0; i < 9; i++) slot(image, GantryMenu.INVENTORY_X + i * 18, GantryMenu.INVENTORY_Y + row * 18 + (row == 3 ? 4 : 0));
        save(image, "gui/container/gantry");
        String item = "src/main/resources/assets/scultech/textures/item/";
        save(outline(ImageIO.read(new File(item + "rivet_suit_0.png"))), "gui/sprites/container/gantry/ghost_core");
        save(outline(ImageIO.read(new File(item + "iron_plate.png"))), "gui/sprites/container/gantry/ghost_plate");
        save(outline(ImageIO.read(new File(item + "servo.png"))), "gui/sprites/container/gantry/ghost_servo");
        BufferedImage pane = image(16);
        for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) if (x + y != 9 && x + y != 12 || x < 3 || y < 3) pane.setRGB(x, y, -1);
        save(outline(pane), "gui/sprites/container/gantry/ghost_pane");
        for (String[] each : new String[][] {{"cindersteel_plate", "cindersteel"}, {"thruster", "thruster"}, {"homing_chip", "chip"}}) {
            save(outline(ImageIO.read(new File(item + each[0] + ".png"))), "gui/sprites/container/gantry/ghost_" + each[1]);
        }
        BufferedImage glass = image(16); // a block, seen from its corner
        java.awt.Graphics2D lines = glass.createGraphics();
        lines.setColor(new java.awt.Color(0x6B7681));
        lines.drawPolygon(new int[] {7, 14, 14, 7, 1, 1}, new int[] {1, 4, 11, 14, 11, 4}, 6);
        lines.drawPolyline(new int[] {1, 7, 14}, new int[] {4, 7, 4}, 3);
        lines.drawLine(7, 7, 7, 14);
        lines.dispose();
        save(glass, "gui/sprites/container/gantry/ghost_glass");
    }

    /** The metal of a whole screen in its copper frame. studs: a pair of them at this height too. */
    static void plate(BufferedImage image, int w, int h, int studs) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean corner = Math.min(x, w - 1 - x) + Math.min(y, h - 1 - y) < 3;
                if (corner) continue;
                int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
                double value = 0.62 + (hash(x / 7, y, 21) - 0.5) * 0.1;
                int colour = pick(DARK, value);
                if (edge == 0 || Math.min(x, w - 1 - x) + Math.min(y, h - 1 - y) == 3) colour = 0xFF07080A;
                else if (edge < 4) colour = pick(COPPER, (y < 4 || x < 4 ? 0.72 : 0.36) + (edge == 1 ? 0.14 : edge == 3 ? -0.2 : 0) + (hash(x / 4, y / 4, 22) - 0.5) * 0.12);
                else if (edge == 4) colour = 0xFF0B0D10;
                image.setRGB(x, y, colour);
            }
        }
        for (int[] at : new int[][] {{6, 6}, {w - 8, 6}, {6, h - 8}, {w - 8, h - 8}, {6, studs}, {w - 8, studs}}) stud(image, IRON, at[0], at[1]);
    }

    /** Glass in a copper frame: dark at the edges, a grid of light on the floor in perspective. */
    static void monitor(BufferedImage image, int x0, int y0, int w, int h) {
        for (int y = -3; y < h + 3; y++) {
            for (int x = -3; x < w + 3; x++) {
                int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
                boolean corner = Math.min(x, w - 1 - x) + Math.min(y, h - 1 - y) < -4;
                if (corner) continue;
                int colour;
                if (edge < 0) colour = pick(COPPER, edge == -2 ? 0.75 : edge == -1 ? 0.1 : x + y < (w + h) / 2 ? 0.55 : 0.3);
                else {
                    double dx = (x - w / 2.0) / w, dy = (y - h * 0.5) / h, light = Math.max(0, 1 - 2.4 * (dx * dx + dy * dy));
                    int r = (int) (5 + 6 * light), g = (int) (12 + 30 * light), b = (int) (18 + 40 * light);
                    double depth = (y - h * 0.80) / (h * 0.20); // the floor
                    if (depth > 0) {
                        double across = (x - w / 2.0) / (0.35 + depth), row = 6 / (0.25 + depth);
                        if (Math.abs(across / 14 - Math.round(across / 14)) < 0.05 || row - Math.floor(row) < 0.12) {
                            g += 34;
                            b += 40;
                        }
                    }
                    colour = 0xFF000000 | r << 16 | g << 8 | b;
                }
                image.setRGB(x0 + x, y0 + y, colour);
            }
        }
        for (int[] at : new int[][] {{-3, -3}, {w + 1, -3}, {-3, h + 1}, {w + 1, h + 1}}) stud(image, COPPER, x0 + at[0], y0 + at[1]);
    }

    /** Like the empty slots of a smithing table: only the edge of the item, and a trace of its inner lines. */
    static BufferedImage outline(BufferedImage item) {
        BufferedImage out = image(16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (clear(item, x, y)) continue;
                boolean edge = clear(item, x - 1, y) || clear(item, x + 1, y) || clear(item, x, y - 1) || clear(item, x, y + 1);
                if (edge) out.setRGB(x, y, 0xFF6B7681);
            }
        }
        return out;
    }

    private static boolean clear(BufferedImage image, int x, int y) {
        return x < 0 || y < 0 || x > 15 || y > 15 || image.getRGB(x, y) >>> 24 < 128;
    }

    static void sunk(BufferedImage image, int x0, int y0, int w, int h, int inside) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean dark = x == 0 || y == 0, light = x == w - 1 || y == h - 1;
                image.setRGB(x0 + x, y0 + y, 0xFF000000 | (dark && light ? DARK[3] : dark ? 0x07080A : light ? DARK[5] : inside));
            }
        }
    }

    /** x, y: of the item in it. */
    static void slot(BufferedImage image, int x, int y) {
        sunk(image, x - 1, y - 1, 18, 18, 0x14171B);
    }
}
