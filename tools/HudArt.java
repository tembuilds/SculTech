import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Paints the HUD sprites and the advancement background. Not part of the mod. Run with: bash tools/hud_art.sh */
public final class HudArt {
    static final File GUI = new File("src/main/resources/assets/scultech/textures/gui"), HUD = new File(GUI, "sprites/hud");
    // From dark to light.
    static final int[] IRON = {0x14171B, 0x23272D, 0x343A42, 0x4A525B, 0x6B757F, 0x9AA6AF}, COPPER = {0x4A2417, 0x7A3E26, 0xB0623C, 0xEBA673};
    /** The Starling: graphite in a pale ceramic rim, violet where the Rivet has copper. */
    static final int[] GRAPHITE = {0x15151B, 0x24242D, 0x3A3A46, 0x6E6C7C, 0xB4AFC0, 0xE9E4EE}, VIOLET = {0x2A1C4A, 0x4C3486, 0x7A5AC0, 0xC4A2FF};
    /** The SILT: smooth slate, and rings that fall apart into single pixels. */
    static final int[] SLATE = {0x101418, 0x1D242A, 0x2C363E, 0x4B5862, 0x7C8B96, 0xB4C0C9}, LIME = {0x24340C, 0x4A6A18, 0x84B82C, 0xC8FF5A};
    static final int[] FLESH = {0x05090C, 0x091216, 0x0D1B20, 0x12262C, 0x1B3A40, 0x2B5259};

    /** Also in TechPanel: a dial is 38 x 38, its scale runs clockwise over 270 degrees from the lower left. */
    static final int DIAL = 38, ENERGY = 20, HEAT = 10, RING = 20;

    public static void main(String[] args) throws IOException {
        HUD.mkdirs();
        dial("dial", IRON, COPPER);
        dial("dial_starling", GRAPHITE, VIOLET);
        dial("dial_silt", SLATE, LIME);
        twinDial();
        half("dial_half", false);
        half("dial_charge", true);
        swarm();
        scale("dial_energy", ENERGY, 13.7, 17.3);
        scale("dial_heat", HEAT, 9.6, 12.3);
        ring("hold_ring", DIAL, 6.3, 8.5, 0);
        ring("hold_vein", 34, 13.2, 15.4, 0.7);
        core();
        halves("core_left", "core_right", "core", "core");
        readout("readout", IRON);
        readout("readout_starling", GRAPHITE);
        readout("readout_silt", SLATE);
        readout("readout_scultech", GRAPHITE);
        slot("slot_silt", SLATE, LIME);
        slot("slot_iron", IRON, COPPER);
        slot("slot_starling", GRAPHITE, VIOLET);
        dialTrim("dial_trim", false);
        dialTrim("dial_trim_silt", true);
        slotTrim();
        fleshSlot();
        join("slot_scultech", "slot_starling", "slot_flesh", 16);
        heart();
        eye();
        seed();
        symbols();
        background();
    }

    // ---- tech

    static void dial(String name, int[] frame, int[] trim) throws IOException {
        BufferedImage image = image(DIAL, DIAL);
        for (int y = 0; y < DIAL; y++) {
            for (int x = 0; x < DIAL; x++) {
                double dx = x - 18.5, dy = y - 18.5, r = Math.hypot(dx, dy);
                if (r > 18.95) continue;
                double light = -(dx + dy) / Math.max(1, r) / 1.42; // 1 = faces the light
                int colour;
                if (r > 17.5) colour = frame[light > 0.5 ? 5 : light > 0 ? 4 : light > -0.6 ? 3 : 2];
                else if (r > 13.5) colour = track(dx, dy, ENERGY, frame);
                else if (r > 12.4) colour = frame == SLATE && hash(x * 5 + 3, y * 3 + 1) < 0.42 ? frame[1] : trim[light > 0.55 ? 3 : light > -0.1 ? 2 : light > -0.7 ? 1 : 0];
                else if (r > 9.4) colour = track(dx, dy, HEAT, frame);
                else if (r > 8.4) colour = frame[light < -0.5 ? 4 : light < 0.2 ? 3 : 2]; // a rim that goes down
                else colour = light > 0.6 && r > 6.6 ? 0x0B0D10 : 0x101317;
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        if (frame == IRON) for (int[] at : new int[][] {{12, 31}, {24, 31}}) rivet(image, at[0], at[1]);
        save(image, HUD, name);
    }

    /** The SculTech suit: the dial of a Starling with copper on the left, flesh with its own grooves on the right, and the seam between them. */
    static void twinDial() throws IOException {
        dial("dial_scultech", GRAPHITE, COPPER);
        BufferedImage image = ImageIO.read(new File(HUD, "dial_scultech.png"));
        for (int y = 0; y < DIAL; y++) for (int x = 18; x < DIAL; x++) {
            double dx = x - 18.5, dy = y - 18.5, a = Math.atan2(dy, dx), r = Math.hypot(dx, dy) + 0.35 * Math.sin(a * 9) + 0.25 * Math.sin(a * 13 + 1);
            if (image.getRGB(x, y) >>> 24 == 0) continue;
            double light = -(dx + dy) / Math.max(1, Math.hypot(dx, dy)) / 1.42;
            int segment = segment(-dx, dy, ENERGY), colour;
            if (r > 17.5) colour = FLESH[light > 0 ? 5 : light > -0.6 ? 4 : 3];
            else if (r > 13.5) colour = segment == -1 ? FLESH[3] : segment == -2 ? FLESH[0] : 0x0E2A2E;
            else if (r > 8.4) colour = FLESH[hash(x, y) > 0.86 ? 5 : r > 12.4 ? 4 : hash(x * 3, y * 7) > 0.5 ? 2 : 3];
            else colour = 0x080D10;
            image.setRGB(x, y, 0xFF000000 | colour);
        }
        for (int y = 1; y < DIAL - 1; y++) if (Math.abs(y - 18.5) > 8) image.setRGB(18, y, 0xFF000000 | (y % 3 == 0 ? 0xD8CFB8 : 0x6E6A5E));
        save(image, HUD, "dial_scultech");
    }

    /** Half of the energy scale, filled from below to the top. Also in TechPanel: 10 segments. */
    static void half(String name, boolean right) throws IOException {
        int segments = ENERGY / 2;
        BufferedImage image = image(DIAL * (segments + 1), DIAL);
        for (int frame = 1; frame <= segments; frame++) for (int y = 0; y < DIAL; y++) for (int x = 0; x < DIAL; x++) {
            double dx = x - 18.5, dy = y - 18.5, r = Math.hypot(dx, dy);
            if (r <= 13.5 || r > 17.5 || (right ? x < 20 : x > 16)) continue;
            int segment = segment(right ? -dx : dx, dy, ENERGY);
            if (segment < 0 || segment >= frame) continue;
            image.setRGB(frame * DIAL + x, y, grey(r > 16.3 ? 1 : r > 14.5 ? 0.86 : 0.62));
        }
        save(image, HUD, name);
    }

    /** Both halves of a picture apart. */
    static void halves(String left, String right, String a, String b) throws IOException {
        for (int side = 0; side < 2; side++) {
            BufferedImage image = ImageIO.read(new File(HUD, (side == 0 ? a : b) + ".png"));
            int middle = image.getWidth() / 2;
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) if (side == 0 ? x >= middle : x <= middle) image.setRGB(x, y, 0);
            save(image, HUD, side == 0 ? left : right);
        }
    }

    /** The left half of one picture and the right half of another. */
    static void join(String name, String a, String b, int size) throws IOException {
        BufferedImage left = ImageIO.read(new File(HUD, a + ".png")), right = ImageIO.read(new File(HUD, b + ".png")), image = image(size, size);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) image.setRGB(x, y, (x < size / 2 ? left : right).getRGB(x, y));
        save(image, HUD, name);
    }

    /** The ring between the two scales in grey, laid over the dial in the colour of painted lights. Same shape as in dial. */
    static void dialTrim(String name, boolean torn) throws IOException {
        BufferedImage image = image(DIAL, DIAL);
        for (int y = 0; y < DIAL; y++) {
            for (int x = 0; x < DIAL; x++) {
                double dx = x - 18.5, dy = y - 18.5, r = Math.hypot(dx, dy), light = -(dx + dy) / Math.max(1, r) / 1.42;
                if (r > 12.4 && r <= 13.5 && !(torn && hash(x * 5 + 3, y * 3 + 1) < 0.42)) image.setRGB(x, y, grey(light > 0.55 ? 1 : light > -0.1 ? 0.68 : light > -0.7 ? 0.42 : 0.24));
            }
        }
        save(image, HUD, name);
    }

    /** Also in TechPanel: 21 steps from nothing to all of them, 15 x 15 each, white. Four rows, in each some of them have moved. It thins from the rim to the middle. */
    static void swarm() throws IOException {
        int s = 15, steps = 20;
        BufferedImage image = image(s * (steps + 1), s * 4);
        double[][] order = new double[s][s];
        java.util.List<Double> all = new java.util.ArrayList<>();
        for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) if (Math.hypot(x - 7, y - 7) <= 7.4) all.add(order[y][x] = 0.62 * Math.hypot(x - 7, y - 7) / 7.4 + 0.38 * hash(x * 7 + 1, y * 13 + 5));
        java.util.Collections.sort(all);
        for (int row = 0; row < 4; row++) for (int step = 0; step <= steps; step++) for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
            double r = Math.hypot(x - 7, y - 7);
            if (r > 7.4) continue;
            double other = hash(x * 3 + row * 41, y * 5 + row * 17);
            boolean there = step > 0 && order[y][x] <= all.get(all.size() * step / steps - 1) && other > 0.1;
            image.setRGB(step * s + x, row * s + y, there ? grey(other > 0.86 ? 1 : 0.4 + 0.42 * hash(x + 9, y * 3 + row / 2) - 0.02 * r) : 0xC00C1013);
        }
        save(image, HUD, "swarm");
    }

    static int track(double dx, double dy, int segments, int[] frame) {
        int segment = segment(dx, dy, segments);
        return segment == -1 ? frame[2] : segment == -2 ? 0x0C0E11 : frame == IRON ? 0x2A211B : frame == SLATE ? 0x1C2418 : 0x231D2E;
    }

    /** Which segment of the scale a point is in, -1 = below, where the scale is open, -2 = the gap between two. */
    static int segment(double dx, double dy, int segments) {
        double turn = Math.toDegrees(Math.atan2(dy, dx)) - 135; // 0 at the lower left
        turn = ((turn % 360) + 360) % 360;
        if (turn > 270) return -1;
        double at = turn / 270 * segments, r = Math.hypot(dx, dy), width = Math.toRadians(270.0 / segments) * r;
        return (at - Math.floor(at)) * width < 0.95 && at > 0.3 ? -2 : (int) Math.min(segments - 1, at);
    }

    /** Frame n: the first n segments lit. White, tinted in the game. */
    static void scale(String name, int segments, double inner, double outer) throws IOException {
        BufferedImage image = image(DIAL * (segments + 1), DIAL);
        for (int frame = 1; frame <= segments; frame++) {
            for (int y = 0; y < DIAL; y++) {
                for (int x = 0; x < DIAL; x++) {
                    double dx = x - 18.5, dy = y - 18.5, r = Math.hypot(dx, dy);
                    if (r <= inner - 0.2 || r > outer + 0.2) continue;
                    int segment = segment(dx, dy, segments);
                    if (segment < 0 || segment >= frame) continue;
                    double across = (r - inner) / (outer - inner);
                    image.setRGB(frame * DIAL + x, y, grey(across > 0.7 ? 1 : across > 0.25 ? 0.86 : 0.62));
                }
            }
        }
        save(image, HUD, name);
    }

    /** Fills clockwise from the top while V is held. Frame 0 is the empty groove. */
    static void ring(String name, int size, double inner, double outer, double ragged) throws IOException {
        BufferedImage image = image(size * (RING + 1), size);
        double middle = (size - 1) / 2.0;
        for (int frame = 0; frame <= RING; frame++) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    double dx = x - middle, dy = y - middle, a = Math.atan2(dy, dx), r = Math.hypot(dx, dy) + ragged * Math.sin(a * 7) + ragged * 0.6 * Math.sin(a * 11 + 1);
                    if (frame == 0) {
                        if (r > inner - 1 && r <= outer + 1) image.setRGB(x, y, r > outer || r <= inner ? 0xA0000000 : 0xD0101317);
                        continue;
                    }
                    double turn = ((Math.toDegrees(a) + 90) % 360 + 360) % 360;
                    if (r > inner && r <= outer && turn / 360 * RING < frame) image.setRGB(frame * size + x, y, grey(r > (inner + outer) / 2 ? 1 : 0.8));
                }
            }
        }
        save(image, HUD, name);
    }

    /** The lamp in the middle of the dial, white. */
    static void core() throws IOException {
        BufferedImage image = image(13, 13);
        for (int y = 0; y < 13; y++) {
            for (int x = 0; x < 13; x++) {
                double dx = x - 6, dy = y - 6, r = Math.hypot(dx, dy);
                if (r > 5.6) continue;
                double value = r > 4.5 ? 0.3 : r > 3.4 ? 0.16 : r > 2.2 ? 0.55 : 1;
                if (r > 2.2 && r <= 4.5 && (x == 6 || y == 6)) value = 0.42; // four spokes
                image.setRGB(x, y, grey(value));
            }
        }
        save(image, HUD, "core");
    }

    /** A small window in an iron frame. 50 x 20. */
    static void readout(String name, int[] frame) throws IOException {
        int w = 50, h = 20;
        BufferedImage image = image(w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((x == 0 || x == w - 1) && (y == 0 || y == h - 1)) continue;
                boolean top = y == 0 || x == 0, low = y == h - 1 || x == w - 1;
                int colour = top ? frame[4] : low ? frame[2] : y == 1 || x == 1 ? 0x08090B : y == h - 2 || x == w - 2 ? frame[1] : 0x0F1114;
                if (y == 10 && x > 2 && x < w - 3) colour = 0x1B1F24;
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        save(image, HUD, name);
    }

    static void slot(String name, int[] frame, int[] trim) throws IOException {
        BufferedImage image = image(16, 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int edge = Math.min(Math.min(x, y), Math.min(15 - x, 15 - y));
                if ((x == 0 || x == 15) && (y == 0 || y == 15)) continue;
                boolean light = x + y < 15;
                int colour = edge == 0 ? frame[light ? 4 : 2] : edge == 1 ? 0x0B0D10 : 0x171B1F;
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        for (int[] at : new int[][] {{1, 1}, {14, 1}, {1, 14}, {14, 14}}) image.setRGB(at[0], at[1], 0xFF000000 | trim[2]);
        save(image, HUD, name);
    }

    /** The corners of a slot, for the same. */
    static void slotTrim() throws IOException {
        BufferedImage image = image(16, 16);
        for (int[] at : new int[][] {{1, 1}, {14, 1}, {1, 14}, {14, 14}}) image.setRGB(at[0], at[1], grey(0.68));
        save(image, HUD, "slot_trim");
    }

    static void rivet(BufferedImage image, int x, int y) {
        image.setRGB(x, y, 0xFF000000 | IRON[5]);
        image.setRGB(x + 1, y, 0xFF000000 | IRON[4]);
        image.setRGB(x, y + 1, 0xFF000000 | IRON[3]);
        image.setRGB(x + 1, y + 1, 0xFF000000 | IRON[1]);
    }

    // ---- symbiote

    /** Skin stretched over a hole. No straight edge anywhere. */
    static void fleshSlot() throws IOException {
        BufferedImage image = image(16, 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5, a = Math.atan2(dy, dx);
                double size = 7.9 + 0.5 * Math.sin(a * 3 + 0.8) + 0.45 * Math.sin(a * 5 + 2);
                double r = Math.pow(Math.pow(Math.abs(dx), 3.2) + Math.pow(Math.abs(dy), 3.2), 1 / 3.2);
                if (r > size) continue;
                double light = -(dx + dy) / 15;
                int colour = r > size - 1.1 ? FLESH[light > 0.25 ? 5 : light > -0.3 ? 4 : 2] : r > size - 2.2 ? FLESH[light > 0 ? 3 : 2] : FLESH[hash(x, y) > 0.8 ? 1 : 0];
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        save(image, HUD, "slot_flesh");
    }

    /** The knot at the end of the vein: three sizes of one beat, 30 x 30 each. Second row: its light, white. */
    static void heart() throws IOException {
        int s = 30;
        BufferedImage image = image(s * 3, s * 2);
        for (int frame = 0; frame < 3; frame++) {
            double size = 9.6 + frame * 1.1;
            for (int y = 0; y < s; y++) {
                for (int x = 0; x < s; x++) {
                    double dx = x - 14.5, dy = (y - 14.5) * 1.06, a = Math.atan2(dy, dx), r = Math.hypot(dx, dy);
                    double edge = size + 0.6 * Math.sin(a * 3 + 0.6) + 0.5 * Math.sin(a * 5 + 2.1) + 0.4 * Math.sin(a * 9);
                    // Roots that hold it in place.
                    for (double root : new double[] {0.35, 1.5, 2.55, 4.0, 5.3}) {
                        double off = Math.abs(Math.atan2(Math.sin(a - root), Math.cos(a - root)));
                        edge += Math.max(0, 3.6 - off * 20);
                    }
                    if (r > edge) continue;
                    double light = -(dx * 0.8 + dy) / size, ridge = Math.sin(a * 7 + r * 0.55);
                    int shade = (int) Math.floor(2.1 + 1.6 * light + (ridge > 0.55 ? 0.9 : ridge < -0.6 ? -0.9 : 0) - (r > edge - 1.2 ? 1.2 : 0));
                    image.setRGB(frame * s + x, y, 0xFF000000 | FLESH[Math.clamp(shade, 0, 5)]);
                    // Light in the furrows, strongest around the eye.
                    if (ridge < -0.72 && r > 5.5 && r < edge - 1.5) image.setRGB(frame * s + x, s + y, alpha(0.9 - 0.045 * r));
                }
            }
        }
        save(image, HUD, "heart");
    }

    /** Four stages from shut to open, 15 x 9 each. Row two: the light, white. */
    static void eye() throws IOException {
        int w = 15, h = 9;
        BufferedImage image = image(w * 4, h * 2);
        for (int frame = 0; frame < 4; frame++) {
            double open = new double[] {0.35, 1.5, 2.7, 3.7}[frame];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double dx = (x - 7) / 6.6, half = open * (1 - dx * dx);
                    double dy = Math.abs(y - 4);
                    if (half <= 0 || dy > half + 1) continue;
                    if (dy > half) {
                        image.setRGB(frame * w + x, y, 0xFF000000 | FLESH[y < 4 ? 5 : 1]); // lids
                        continue;
                    }
                    image.setRGB(frame * w + x, y, 0xFF05090C);
                    boolean pupil = Math.abs(x - 7) < 1 && frame > 0;
                    double glow = pupil ? 0.12 : 1 - 0.55 * Math.abs(dx) - 0.06 * dy;
                    image.setRGB(frame * w + x, h + y, alpha(glow));
                }
            }
        }
        save(image, HUD, "eye");
    }

    /** All that shows of a hidden one: a knot under the skin, 13 x 13, and its light in the lower half. */
    static void seed() throws IOException {
        BufferedImage image = image(13, 26);
        String[] map = {
                "......1......",
                "......1..1...",
                "..1...12.1...",
                "...1.1321....",
                "...124#321...",
                "....3###3....",
                "1123#o##3211.",
                "....3###32...",
                "...123#31.1..",
                "...1.121...1.",
                "..1...1......",
                "......11.....",
                "............."};
        for (int y = 0; y < 13; y++) {
            for (int x = 0; x < 13; x++) {
                char c = map[y].charAt(x);
                if (c == '.') continue;
                int shade = c == '#' ? 2 : c == 'o' ? 5 : Math.clamp(c - '0', 0, 4);
                image.setRGB(x, y, (c == '1' ? 0xB0 : 0xFF) << 24 | FLESH[shade]);
                if (c == '#' || c == 'o') image.setRGB(x, 13 + y, alpha(c == 'o' ? 1 : 0.55));
                else if (c == '3') image.setRGB(x, 13 + y, alpha(0.25));
            }
        }
        save(image, HUD, "seed");
    }

    // ---- symbols, 12 x 12, white, tinted in the game

    static void symbols() throws IOException {
        symbol("crossfire",
                "#..........#",
                ".#........#.",
                "..##....##..",
                "...#+..+#...",
                "....+##+....",
                ".....##.....",
                ".....##.....",
                "....+##+....",
                "...#+..+#...",
                "..##....##..",
                ".#........#.",
                "#..........#");
        symbol("confluence",
                ".....##.....",
                ".....##.....",
                "..+..##..+..",
                "...+....+...",
                "....####....",
                "##..#++#..##",
                "##..#++#..##",
                "....####....",
                "...+....+...",
                "..+..##..+..",
                ".....##.....",
                ".....##.....");
        symbol("lance",
                "..........#.",
                ".........##.",
                "........##..",
                "..+....##...",
                "...+..###...",
                "....+####...",
                "...####+....",
                "...###..+...",
                "...##....+..",
                "..##........",
                ".##.........",
                ".#..........");
        symbol("leap",
                ".....##.....",
                "....####....",
                "...######...",
                "..##.##.##..",
                ".#...##...#.",
                ".....##.....",
                "....++++....",
                ".....++.....",
                "............",
                "..--.--.--..",
                ".-...--...-.",
                "............");
        symbol("cutter",
                "............",
                "..........#.",
                "........##+.",
                ".......##+..",
                ".....##++...",
                "....##+.....",
                "#..##+......",
                ".####.......",
                "..##..#.....",
                ".#..#...#...",
                "#....#......",
                "..#.....-...");
        symbol("boost",
                ".....##.....",
                "....####....",
                "...##++##...",
                "..##.++.##..",
                ".##..##..##.",
                "....####....",
                "...##++##...",
                "..##.++.##..",
                ".....++.....",
                ".....++.....",
                ".....--.....",
                "............");
        symbol("lash",
                "......####..",
                "....##....#.",
                "...#.......#",
                "..#..+++...#",
                "..#.+...+..#",
                ".#..+......#",
                ".#..+.....#.",
                ".#...+...#..",
                ".##.....+...",
                "..##........",
                "...##.......",
                "....#.......");
        symbol("pounce",
                "............",
                "..#...#...#.",
                "..#...#...#.",
                "..##..##..##",
                "...#...#...#",
                "...##..##..#",
                "...+#..+#..+",
                "....#...#...",
                "....+...+...",
                ".....+...+..",
                "............",
                "............");
        symbol("tendril",
                "..........##",
                ".........#.#",
                "........##..",
                ".......##...",
                "......##.+..",
                "......#...+.",
                ".....##...+.",
                ".....#......",
                "....##......",
                ".####.......",
                "+##+........",
                "............");
        symbol("echo",
                "............",
                "...++++++...",
                "..+......+..",
                ".+..####..+.",
                ".+.#....#.+.",
                ".+.#.##.#.+.",
                ".+.#.##.#.+.",
                ".+.#....#.+.",
                ".+..####..+.",
                "..+......+..",
                "...++++++...",
                "............");
        symbol("blast",
                "............",
                ".........+..",
                "......#...+.",
                "...#...#..+.",
                "##..#..#...+",
                "###.#...#..+",
                "###.#...#..+",
                "##..#..#...+",
                "...#...#..+.",
                "......#...+.",
                ".........+..",
                "............");
        symbol("call",
                ".....##.....",
                "....####....",
                "....#..#....",
                "....####....",
                "..#..##..#..",
                "..########..",
                ".....##.....",
                "....####....",
                "-.+.####.+.-",
                ".++++++++++.",
                "..--++++--..",
                "....----....");
        symbol("jab",
                "............",
                "........#...",
                ".........#..",
                "+++....####.",
                "..+++++####.",
                "+++....####.",
                ".........#..",
                "........#...",
                "............",
                ".-..-..-..-.",
                "............",
                "............");
        symbol("pound",
                "..++....++..",
                "..++....++..",
                "...++..++...",
                "...++..++...",
                "..####.###..",
                "..####.###..",
                "..#..#.#.#..",
                "............",
                "#..#....#..#",
                ".#..#..#..#.",
                "############",
                "..--.--.--..");
        symbol("smash",
                "...++++.....",
                "..+....+....",
                ".......+....",
                "...####+....",
                "...#--#+....",
                "...####.....",
                "....##......",
                "...####.....",
                "#...##...#..",
                ".#......#...",
                "##########..",
                ".--.--.--...");
        symbol("set_down",
                ".....##.....",
                ".....##.....",
                ".....##.....",
                "..#..##..#..",
                "..##.##.##..",
                "...######...",
                "....####....",
                ".....##.....",
                "............",
                "############",
                ".++++++++++.",
                "............");
        // What a tentacle of the Grappler is doing.
        picture("limb_idle", "........", "...##...", "..#..#..", ".#...#..", ".#..#...", ".#......", "..#.....", "..#.....");
        picture("limb_grip", "#..##..#", "#..##..#", "##.##.##", ".######.", "..####..", "...##...", "...##...", "...##...");
        picture("limb_hold", "..####..", ".#....#.", "#.####.#", "#.####.#", ".#....#.", "..####..", "...##...", "...##...");
        picture("limb_strike", "...##...", "..####..", ".######.", "...##...", "...##...", "...##...", "...++...", "...++...");
        picture("limb_slam", "...##...", "...##...", "...##...", ".######.", "..####..", "...##...", "........", "########");
        picture("limb_block", "..####..", "..#++#..", "..#++#..", "#.####.#", ".#....#.", "..####..", "...##...", "...##...");
        picture("brood_zombie",
                ".########.",
                "##########",
                "##########",
                "#--####--#",
                "#--####--#",
                "####--####",
                "##########",
                ".#------#.",
                ".########.",
                "..######..");
        picture("brood_skeleton",
                "..######..",
                ".########.",
                "##########",
                "#--####--#",
                "#--####--#",
                "####--####",
                ".########.",
                "..#-#-##..",
                "..#-#-##..",
                "..........");
        picture("brood_behemoth",
                "#........#",
                "##..##..##",
                "##########",
                "##########",
                "##-####-##",
                "#+-#--#-+#",
                "#########+",
                "##-#--#-##",
                ".##-##-##.",
                "..######..");
    }

    static void symbol(String name, String... map) throws IOException {
        picture("symbol_" + name, map);
    }

    static void picture(String name, String... map) throws IOException {
        BufferedImage image = image(map[0].length(), map.length);
        for (int y = 0; y < map.length; y++) {
            for (int x = 0; x < map[y].length(); x++) {
                char c = map[y].charAt(x);
                if (c != '.') image.setRGB(x, y, grey(c == '#' ? 1 : c == '+' ? 0.68 : name.startsWith("brood") ? 0.15 : 0.42));
            }
        }
        save(image, HUD, name);
    }

    // ---- advancements: riveted plates that something has begun to grow over

    static void background() throws IOException {
        BufferedImage image = image(16, 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // Plates of 16 x 16 in the light of the upper left, brushed from side to side.
                int colour = x == 1 || y == 1 ? 0x2C3138 : x == 15 || y == 15 ? 0x1A1D22 : hash(x / 5, y) > 0.7 ? 0x25292F : IRON[1];
                if (x == 0 || y == 0) colour = hash(x * 3 + 5, y * 7 + 1) > 0.6 ? FLESH[3] : FLESH[1]; // in the seams something grows
                image.setRGB(x, y, 0xFF000000 | colour);
            }
        }
        for (int[] at : new int[][] {{3, 3}, {13, 3}, {3, 13}, {13, 13}}) image.setRGB(at[0], at[1], 0xFF000000 | IRON[3]);
        // It has come through in one corner.
        String[] shoot = {"#o#+...", "o##....", "##+....", "+.+....", "...+..."};
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 7; x++) {
                char c = shoot[y].charAt(x);
                if (c != '.') image.setRGB(x, y, 0xFF000000 | (c == 'o' ? 0x1A6A72 : c == '#' ? FLESH[4] : FLESH[3]));
            }
        }
        save(image, new File(GUI, "advancements/backgrounds"), "scultech");
    }

    // ----

    static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static int grey(double value) {
        return 0xFF000000 | (int) (value * 255) * 0x010101;
    }

    static int alpha(double value) {
        return (int) (Math.clamp(value, 0, 1) * 255) << 24 | 0xFFFFFF;
    }

    static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    static void save(BufferedImage image, File folder, String name) throws IOException {
        folder.mkdirs();
        ImageIO.write(image, "png", new File(folder, name + ".png"));
    }
}
