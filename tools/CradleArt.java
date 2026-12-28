import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntBinaryOperator;
import javax.imageio.ImageIO;

/** Paints the textures and writes the block models of the cradle part. Not part of the mod. Run with: bash tools/cradle_art.sh */
public final class CradleArt {
    static final File ASSETS = new File("src/main/resources/assets/scultech");

    static final int[] BONE = {0x5B513F, 0x7E735A, 0xA3987B, 0xC0B596, 0xD8CEB2, 0xEEE7D2};
    static final int[] FLESH = {0x05090C, 0x081217, 0x0C1C22, 0x12292F, 0x1B3A40, 0x2A5258};
    static final int GLOW = 0x29DFEB;

    public static void main(String[] args) throws Exception {
        blockTextures();
        blockModels();
        items();
        CradleGuiArt.paint();
    }

    // ---- helpers ----

    static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static BufferedImage paint(int w, int h, IntBinaryOperator argb) {
        BufferedImage image = image(w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setRGB(x, y, argb.applyAsInt(x, y));
        return image;
    }

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(ASSETS, "textures/" + name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }

    static void write(String path, String text) throws Exception {
        File file = new File(ASSETS, path);
        file.getParentFile().mkdirs();
        Files.writeString(file.toPath(), text);
    }

    static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    /** Smooth noise that tiles after 16 pixels. */
    static double noise(double x, double y, int cell, int seed) {
        int n = 16 / cell;
        double fx = x / cell, fy = y / cell;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
        double tx = fx - ix, ty = fy - iy;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        double a = hash(Math.floorMod(ix, n), Math.floorMod(iy, n), seed), b = hash(Math.floorMod(ix + 1, n), Math.floorMod(iy, n), seed);
        double c = hash(Math.floorMod(ix, n), Math.floorMod(iy + 1, n), seed), d = hash(Math.floorMod(ix + 1, n), Math.floorMod(iy + 1, n), seed);
        return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty;
    }

    static int pick(int[] palette, double value) {
        return 0xFF000000 | palette[Math.clamp((int) Math.floor(value * palette.length), 0, palette.length - 1)];
    }

    static int mix(int a, int b, double t) {
        int out = 0;
        for (int s = 0; s <= 24; s += 8) out |= (int) Math.round((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t) << s;
        return out;
    }

    // ---- block textures ----

    static void blockTextures() throws Exception {
        // Bone along the grain: long fibres, a few cracks, lighter on the left.
        save(paint(16, 16, (x, y) -> {
            double v = 0.62 + (hash(x, y / 6, 1) - 0.5) * 0.34 + (noise(x, y, 4, 2) - 0.5) * 0.3;
            if (hash(x, y / 4, 3) > 0.93) v -= 0.4;
            if (hash(x + 1, y / 4, 3) > 0.93) v += 0.2;
            return pick(BONE, v);
        }), "block/incubation_cradle_bone");
        // Worn rim: smooth, chipped edges, pores.
        save(paint(16, 16, (x, y) -> {
            double v = 0.72 + (noise(x, y, 4, 5) - 0.5) * 0.45 + (hash(x, y, 6) - 0.5) * 0.1;
            if (hash(x, y, 7) > 0.95) v = 0.18;
            else if (hash(x, y + 1, 7) > 0.95) v = 0.95;
            if (x == 0 || y == 0) v += 0.15;
            if (x == 15 || y == 15) v -= 0.25;
            return pick(BONE, v);
        }), "block/incubation_cradle_rim");
        // Sculk skin: folds, sparse pores that shine a little on their own.
        save(paint(16, 16, (x, y) -> {
            double fold = Math.abs(noise(x, y, 4, 11) - 0.5) * 2;
            double v = 0.62 - fold * 0.75 + (hash(x, y, 12) - 0.5) * 0.18;
            if (hash(x, y, 13) > 0.972) return 0xFF1F8D96;
            if (hash(x - 1, y, 13) > 0.972 || hash(x, y - 1, 13) > 0.972) v = 0.85;
            return pick(FLESH, v);
        }), "block/incubation_cradle_flesh");
        // Glass: barely there, a border with nicks, two streaks. The lower right border is darker.
        save(paint(16, 16, (x, y) -> {
            boolean edge = x == 3 || x == 12 || y == 0;
            if (edge) return hash(x, y, 21) > 0.12 ? x == 12 ? 0xB04F7C80 : 0xC0A9D3D2 : 0x40709A9C;
            int d = x + y;
            if ((d == 12 || d == 13) && y > 2 && y < 9 || d == 20 && y > 9 && y < 14) return 0x7CD8F2F0;
            return 0x1A6FB4B8;
        }), "block/incubation_cradle_glass");
        // Sensor feelers, cut out.
        String[] feeler = {
                "................", "..o..........o..", "..ob........bo..", "...bb......bb...", "...ab......ba...", "....ab....ba....",
                "....aa....aa....", ".....aa..aa.....", ".....aa..aa.....", "......aaaa......", "......aaaa......", "......aaaa......",
                "................", "................", "................", "................"};
        save(sprite(feeler, Map.of('a', 0xFF0C1C22, 'b', 0xFF1B5A60, 'o', 0xFF39D6E0)), "block/incubation_cradle_feeler");
        ichor();
        culture();
    }

    /** Used by the renderer, grey so that it can take any colour: 16 frames side by side would be overkill, it scrolls. */
    static void ichor() throws Exception {
        save(paint(16, 16, (x, y) -> {
            double band = noise(x, y, 8, 31) * 0.6 + noise(x, y, 4, 32) * 0.4;
            int g = band > 0.66 ? 235 : band > 0.52 ? 190 : band > 0.38 ? 150 : 118;
            return 0xFF000000 | g << 16 | g << 8 | g;
        }), "entity/culture_ichor");
        // Glowing threads that climb the bone, drawn over the block in the colour of the culture.
        // Rows 0-2: one thread along the rim with short branches. Below: four pairs of columns, a thread that climbs a post.
        BufferedImage veins = image(16, 16);
        int[] along = {1, 1, 2, 2, 1, 1, 0, 0, 1, 1, 1, 2, 2, 2, 1, 1};
        for (int x = 0; x < 16; x++) {
            veins.setRGB(x, along[x], 0xF0FFFFFF);
            if (x % 5 == 1) veins.setRGB(x, along[x] == 0 ? 1 : along[x] - 1, 0x80FFFFFF);
        }
        for (int post = 0; post < 8; post++) {
            for (int y = 3; y < 16; y++) {
                int side = hash(post, y / 3, 41) > 0.5 ? 1 : 0;
                veins.setRGB(post * 2 + side, y, (70 + y * 11) << 24 | 0xFFFFFF);
                if (y % 4 == 3) veins.setRGB(post * 2 + 1 - side, y, (30 + y * 5) << 24 | 0xFFFFFF);
            }
        }
        save(veins, "entity/culture_veins");
    }

    /** Skin, one eye and a bubble. The eye is white: the renderer gives it the colour of the genome. */
    static void culture() throws Exception {
        save(paint(16, 16, (x, y) -> {
            double fold = Math.abs(noise(x, y, 4, 51) - 0.5) * 2;
            double v = 0.5 - fold * 0.55 + (hash(x, y, 52) - 0.5) * 0.12;
            if (hash(x, y, 53) > 0.975) return 0xFF4C8A8F; // wet
            if (hash(x + 1, y, 53) > 0.975) v += 0.3;
            return pick(FLESH, v);
        }), "entity/culture_skin");
        // Thin cracks that light up with every heartbeat.
        save(paint(16, 16, (x, y) -> {
            double d = Math.abs(noise(x, y, 4, 57) - 0.5) + Math.abs(noise(x, y, 8, 58) - 0.5) * 0.35;
            return d < 0.045 ? 0xFFFFFFFF : d < 0.075 ? 0x60FFFFFF : 0;
        }), "entity/culture_glow");
        String[] eye = {
                "..oooo..", ".owwwwo.", "owWkkWwo", "owWkkWwo", "owWkkWwo", "owWkkWwo", ".owwwwo.", "..oooo.."};
        save(sprite(eye, Map.of('o', 0xFF8A8A8A, 'w', 0xFFE4E4E4, 'W', 0xFFFFFFFF, 'k', 0xFF1C2A2E)), "entity/culture_eye");
        save(paint(16, 16, (x, y) -> (x % 4 == 0 && y % 4 == 0) ? 0xFFFFFFFF : 0xA0FFFFFF), "entity/culture_bubble");
    }

    static BufferedImage sprite(String[] rows, Map<Character, Integer> colours) {
        return paint(rows[0].length(), rows.length, (x, y) -> colours.getOrDefault(rows[y].charAt(x), 0));
    }

    // ---- block models ----

    /** One element: corners in pixels, a texture for the sides and one for the ends. */
    record Element(double[] from, double[] to, String side, String end, String faces, String rotation, double textureY) {
        Element(double[] from, double[] to, String side, String end, String faces, String rotation) {
            this(from, to, side, end, faces, rotation, to[1] > 16 ? to[1] - 16 : 0);
        }

        /** Written out, because the game refuses to work them out for anything above 16. */
        private String uv(String face) {
            double x0 = from[0], x1 = to[0], z0 = from[2], z1 = to[2], v0 = 16 - to[1] + textureY, v1 = 16 - from[1] + textureY;
            double[] uv = switch (face) {
                case "north" -> new double[] {16 - x1, v0, 16 - x0, v1};
                case "south" -> new double[] {x0, v0, x1, v1};
                case "west" -> new double[] {z0, v0, z1, v1};
                case "east" -> new double[] {16 - z1, v0, 16 - z0, v1};
                case "up" -> new double[] {x0, z0, x1, z1};
                default -> new double[] {x0, 16 - z1, x1, 16 - z0};
            };
            return "[" + number(uv[0]) + ", " + number(uv[1]) + ", " + number(uv[2]) + ", " + number(uv[3]) + "]";
        }

        String json() {
            StringBuilder out = new StringBuilder("    { \"from\": " + list(from) + ", \"to\": " + list(to));
            if (rotation != null) out.append(", \"rotation\": ").append(rotation);
            out.append(", \"faces\": { ");
            List<String> parts = new ArrayList<>();
            for (String face : faces.split(" ")) {
                boolean vertical = face.equals("up") || face.equals("down");
                String cull = switch (face) {
                    case "up" -> to[1] == 16;
                    case "down" -> from[1] == 0;
                    default -> false;
                } ? ", \"cullface\": \"" + face + "\"" : "";
                parts.add("\"" + face + "\": { \"texture\": \"#" + (vertical ? end : side) + "\", \"uv\": " + uv(face) + cull + " }");
            }
            return out.append(String.join(", ", parts)).append(" } }").toString();
        }

        private static String list(double[] v) {
            return String.format(Locale.ROOT, "[%s, %s, %s]", number(v[0]), number(v[1]), number(v[2]));
        }

        private static String number(double v) {
            return v == Math.rint(v) ? Integer.toString((int) v) : Double.toString(v);
        }
    }

    static final String ALL = "north east south west up down", SIDES = "north east south west";

    static Element box(double x0, double y0, double z0, double x1, double y1, double z1, String side, String end) {
        return new Element(new double[] {x0, y0, z0}, new double[] {x1, y1, z1}, side, end, ALL, null);
    }

    /** The same element at all four corners or sides. */
    static List<Element> around(Element e) {
        List<Element> all = new ArrayList<>();
        double[] a = e.from, b = e.to;
        for (int turn = 0; turn < 4; turn++) {
            all.add(new Element(a, b, e.side, e.end, e.faces, turned(e.rotation, turn)));
            // A quarter turn clockwise seen from above: (x, z) -> (16 - z, x).
            double[] na = {16 - b[2], a[1], a[0]}, nb = {16 - a[2], b[1], b[0]};
            a = na;
            b = nb;
        }
        return all;
    }

    private static String turned(String rotation, int turn) {
        if (rotation == null) return null;
        String[] p = rotation.split(","); // axis, angle, x, y, z
        boolean alongX = p[0].equals("x");
        double angle = Double.parseDouble(p[1]), x = Double.parseDouble(p[2]), y = Double.parseDouble(p[3]), z = Double.parseDouble(p[4]);
        for (int i = 0; i < turn; i++) {
            if (!alongX) angle = -angle;
            alongX = !alongX;
            double old = x;
            x = 16 - z;
            z = old;
        }
        return String.format(Locale.ROOT, "{ \"origin\": [%s, %s, %s], \"axis\": \"%s\", \"angle\": %s }", x, y, z, alongX ? "x" : "z", angle);
    }

    static final String TEXTURES = """
              "textures": {
                "particle": "scultech:block/incubation_cradle_bone",
                "bone": "scultech:block/incubation_cradle_bone",
                "rim": "scultech:block/incubation_cradle_rim",
                "flesh": "scultech:block/incubation_cradle_flesh",
                "feeler": "scultech:block/incubation_cradle_feeler",
                "glass": { "sprite": "scultech:block/incubation_cradle_glass", "force_translucent": true }
              },
            """;

    static String model(List<Element> elements, String extra) {
        StringBuilder out = new StringBuilder("{\n" + extra + TEXTURES + "  \"elements\": [\n");
        for (int i = 0; i < elements.size(); i++) out.append(elements.get(i).json()).append(i < elements.size() - 1 ? ",\n" : "\n");
        return out.append("  ]\n}\n").toString();
    }

    static List<Element> basin() {
        List<Element> e = new ArrayList<>();
        e.add(box(3, 0.05, 3, 13, 3, 13, "flesh", "flesh"));
        e.add(box(1.5, 2.5, 1.5, 14.5, 4, 14.5, "rim", "rim"));
        e.add(new Element(new double[] {3, 4, 3}, new double[] {13, 4.1, 13}, "flesh", "flesh", "up", null));
        e.addAll(around(box(0.75, 0, 0.75, 3.75, 5, 3.75, "bone", "rim"))); // toes
        e.addAll(around(box(1.25, 5, 1.25, 3.25, 13, 3.25, "bone", "rim"))); // corner posts
        // Ribs: bent outwards, two on each side but the front, which has a row of teeth.
        for (int turn = 1; turn < 4; turn++) {
            for (double x : new double[] {5.25, 9.25}) {
                e.add(around(box(x, 4, 1.25, x + 1.5, 7, 2.5, "bone", "rim")).get(turn));
                e.add(around(box(x - 0.1, 6, 0.5, x + 1.6, 11, 1.75, "bone", "rim")).get(turn));
                e.add(around(box(x, 10, 1.25, x + 1.5, 13, 2.5, "bone", "rim")).get(turn));
            }
        }
        for (int i = 0; i < 4; i++) {
            double x = 3.9 + i * 2.2, long1 = i % 3 == 0 ? 2.5 : 3.5;
            e.add(box(x, 13 - long1, 0.9, x + 1.4, 13, 2.1, "rim", "rim"));
            e.add(box(x + 0.35, 13 - long1 - 1.25, 1.1, x + 1.05, 13 - long1, 1.8, "rim", "rim"));
            e.add(box(x, 4, 1.1, x + 1.2, 5.5 + (i % 3 == 0 ? 0.75 : 0), 2.1, "rim", "rim"));
        }
        // Ring that carries the glass.
        e.add(box(0, 13, 0, 16, 16, 3, "rim", "rim"));
        e.add(box(0, 13, 13, 16, 16, 16, "rim", "rim"));
        e.add(box(0, 13, 3, 3, 16, 13, "rim", "rim"));
        e.add(box(13, 13, 3, 16, 16, 13, "rim", "rim"));
        return e;
    }

    static List<Element> glass() {
        List<Element> e = new ArrayList<>();
        e.add(new Element(new double[] {3, 0, 3}, new double[] {13, 13, 13}, "glass", "glass", SIDES, null));
        // Fingers of bone that hold the glass: a knuckle on the ring, a long joint leaning in, a tip on the lid.
        e.addAll(around(box(0.75, 0, 0.75, 3.25, 2, 3.25, "bone", "rim")));
        e.addAll(around(box(1.25, 2, 1.25, 2.9, 7, 2.9, "bone", "rim")));
        e.addAll(around(box(1, 6.5, 1, 3.1, 8, 3.1, "rim", "rim")));
        e.addAll(around(box(1.5, 8, 1.5, 3, 12.5, 3, "bone", "rim")));
        // Lid: sculk held by bone, with a spine across and the feelers of the sensor it is made from.
        e.add(box(2, 12, 2, 14, 14, 14, "flesh", "flesh"));
        e.addAll(around(box(1.25, 11.9, 1.25, 4.25, 14.5, 4.25, "rim", "rim")));
        e.add(box(4, 14, 4, 12, 14.9, 12, "flesh", "flesh"));
        for (int i = 0; i < 4; i++) {
            double z = 1.9 + i * 3.4; // a little beyond the lid at both ends
            e.add(box(6.5, 13.5, z, 9.5, i == 0 || i == 3 ? 15 : 16, z + 2, "rim", "rim"));
        }
        for (double z : new double[] {5.5, 10.5}) {
            e.add(new Element(new double[] {0, 11, z}, new double[] {16, 27, z}, "feeler", "feeler", "north south", null));
        }
        return e;
    }

    /** Two visible faces in the same plane, looking the same way, flicker. Element without: rotated ones. */
    static void noFlicker(String name, List<Element> all) {
        String[] faces = {"west", "east", "down", "up", "north", "south"};
        List<String> found = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) for (int j = 0; j < i; j++) for (int f = 0; f < 6; f++) {
            Element a = all.get(i), b = all.get(j);
            int axis = f / 2;
            if (!a.faces.contains(faces[f]) || !b.faces.contains(faces[f])) continue;
            double plane = f % 2 == 0 ? a.from[axis] : a.to[axis];
            if (Math.abs(plane - (f % 2 == 0 ? b.from[axis] : b.to[axis])) > 0.01) continue;
            double[] middle = new double[3];
            boolean apart = false;
            for (int k = 0; k < 3; k++) {
                double low = Math.max(a.from[k], b.from[k]), high = Math.min(a.to[k], b.to[k]);
                if (k != axis && high - low < 0.01) apart = true;
                middle[k] = (low + high) / 2;
            }
            middle[axis] = plane + (f % 2 == 0 ? -0.02 : 0.02);
            if (apart || all.stream().anyMatch(e -> { // buried in something else
                for (int k = 0; k < 3; k++) if (middle[k] <= e.from[k] || middle[k] >= e.to[k]) return false;
                return true;
            })) continue;
            found.add(name + " flickers " + faces[f] + " at " + java.util.Arrays.toString(middle));
        }
        if (!found.isEmpty()) throw new IllegalStateException(String.join("\n", found));
    }

    static void blockModels() throws Exception {
        noFlicker("basin", basin());
        noFlicker("glass", glass());
        // The first one stays a rotation string until here, so nothing to do for it.
        write("models/block/incubation_cradle_basin.json", model(basin(), ""));
        write("models/block/incubation_cradle_glass.json", model(glass(), ""));
        StringBuilder variants = new StringBuilder("{\n  \"variants\": {\n");
        String[] facings = {"north", "east", "south", "west"};
        for (int i = 0; i < 4; i++) {
            for (String half : new String[] {"lower", "upper"}) {
                String model = half.equals("lower") ? "basin" : "glass";
                variants.append("    \"facing=").append(facings[i]).append(",half=").append(half).append("\": { \"model\": \"scultech:block/incubation_cradle_")
                        .append(model).append('"').append(i == 0 ? "" : ", \"y\": " + i * 90).append(" }").append(i == 3 && model.equals("glass") ? "\n" : ",\n");
            }
        }
        write("blockstates/incubation_cradle.json", variants.append("  }\n}\n").toString());
        // The item shows both halves in one model.
        List<Element> both = new ArrayList<>(basin());
        for (Element e : glass()) {
            both.add(new Element(new double[] {e.from[0], e.from[1] + 16, e.from[2]}, new double[] {e.to[0], e.to[1] + 16, e.to[2]}, e.side, e.end, e.faces, null, 16 + e.textureY));
        }
        both.removeIf(e -> e.to[1] > 32); // the feelers would leave the allowed box
        write("models/item/incubation_cradle.json", model(both, """
                  "gui_light": "side",
                  "display": {
                    "gui": { "rotation": [30, 225, 0], "translation": [0, -2.6, 0], "scale": [0.42, 0.42, 0.42] },
                    "ground": { "rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.22, 0.22, 0.22] },
                    "fixed": { "rotation": [0, 180, 0], "translation": [0, -4, 0], "scale": [0.45, 0.45, 0.45] },
                    "thirdperson_righthand": { "rotation": [75, 45, 0], "translation": [0, 1.5, 1], "scale": [0.28, 0.28, 0.28] },
                    "firstperson_righthand": { "rotation": [0, 45, 0], "translation": [-1, 1.5, 0], "scale": [0.2, 0.2, 0.2] },
                    "firstperson_lefthand": { "rotation": [0, 225, 0], "translation": [-1, 1.5, 0], "scale": [0.2, 0.2, 0.2] }
                  },
                """));
        write("items/incubation_cradle.json", "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"scultech:item/incubation_cradle\" } }\n");
    }

    // ---- items ----

    static void items() throws Exception {
        // Copper syringe with an amethyst needle, a glass belly for the sample and a ring to pull.
        String[] probe = {
                "..............uu", ".............uyu", "............uxwu", "...........uxwu.", "........aauxwu..", ".......aedawu...", ".......adddca...",
                "......gggdcba...", ".....gFtggca....", "....gFTtsga.....", "...agTtssg......", "...aedtsg.......", ".aaaadca........", "aeddcaa.........",
                "ada.ba..........", ".abbba.........."};
        save(sprite(probe, Map.ofEntries(Map.entry('u', 0xFF33205A), Map.entry('w', 0xFF8D5FC4), Map.entry('x', 0xFFC79BF0), Map.entry('y', 0xFFFBE4FF),
                Map.entry('a', 0xFF4A2417), Map.entry('b', 0xFF7E3F25), Map.entry('c', 0xFFB0603A), Map.entry('d', 0xFFDB8454), Map.entry('e', 0xFFF7C299),
                Map.entry('g', 0xFF2F5C61), Map.entry('F', 0xFFEAFBFA), Map.entry('T', 0xFF8FD6D6), Map.entry('t', 0xFF2BA3AD), Map.entry('s', 0xFF12616B))), "item/biopsy_probe");
        flat("biopsy_probe", "minecraft:item/handheld", null);

        // Spore: a knotted seed with short roots; what glows is a layer of its own.
        String[] spore = {
                "................", "......pppp......", "....pprsrrpp....", "...prssrrGrqp...", "..prssGGrGGqqp..", "..prsrGrrrGqqp..", ".prssGGrrrGGqqp.",
                ".prsrGrrrrrrqqp.", ".prrrGGrrGGqqqp.", ".pqrrrrrGGqqqpp.", "..pqqrrGGqqqqp..", "..ppqqqqqqqppsp.", ".psrppqqqpprppp.", ".pp.prp.psp.pp..",
                "...pp....pp.....", "................"};
        Map<Character, Integer> dark = Map.of('p', 0xFF04141A, 'q', 0xFF0A303A, 'r', 0xFF0F4C58, 's', 0xFF1A7885, 'G', 0xFF0F4C58);
        save(sprite(spore, dark), "item/symbiote_spore");
        save(sprite(spore, Map.of('G', 0xFFFFFFFF)), "item/symbiote_spore_glow");
        flat("symbiote_spore", "minecraft:item/generated", "symbiote_spore_glow");

        // Symbiote: a jar with a bone lid, something pressed against the glass, three eyes left and one right.
        String[] jar = {
                "....kkkkkkk.....", "...klmmmmnnk....", "...kmnnnnook....", "....kkkkkkk.....", "....gFT.Thg.....", "...gF.....hg....", "..gF..ppp..hg...",
                "..gF.psrrp.hg...", ".gF.psrrrqp.hg..", ".gFprEErEEqphg..", ".gTpsEErEEqqpg..", ".gpsrrrrErqqqg..", ".gpqrrrqqqqqqg..", "..gpqqqqqqqpg...",
                "...ggggggggg....", "................"};
        Map<Character, Integer> glass = new java.util.HashMap<>(Map.of('k', 0xFF4A412F, 'l', 0xFFEEE7D2, 'm', 0xFFD8CEB2, 'n', 0xFFB0A586, 'o', 0xFF7E735A,
                'g', 0xFF2F5C61, 'h', 0xFF6FA5A8, 'F', 0xFFEAFBFA, 'T', 0xFFA9D3D2));
        glass.putAll(Map.of('p', 0xFF04141A, 'q', 0xFF0A303A, 'r', 0xFF0F4C58, 's', 0xFF1A7885, 'E', 0xFF0F4C58));
        save(sprite(jar, glass), "item/symbiote");
        save(sprite(jar, Map.of('E', 0xFFFFFFFF)), "item/symbiote_glow");
        flat("symbiote", "minecraft:item/generated", "symbiote_glow");
    }

    static void flat(String id, String parent, String glowLayer) throws Exception {
        String layers = "\"layer0\": \"scultech:item/" + id + "\"" + (glowLayer == null ? "" : ", \"layer1\": \"scultech:item/" + glowLayer + "\"");
        write("models/item/" + id + ".json", "{ \"parent\": \"" + parent + "\", \"textures\": { " + layers + " } }\n");
        String tints = glowLayer == null ? "" : ", \"tints\": [ { \"type\": \"minecraft:constant\", \"value\": -1 }, { \"type\": \"scultech:glow\" } ]";
        write("items/" + id + ".json", "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"scultech:item/" + id + "\"" + tints + " } }\n");
    }
}

/** The screen. Kept apart because it is all about one picture. */
final class CradleGuiArt {
    static final int W = 248, H = 223;
    /** Same places as in CradleScreen. */
    static final int GAUGE_X = 10, GAUGE_Y = 20, GAUGE_W = 12, GAUGE_H = 106, GLASS_X = 28, GLASS_Y = 20, GLASS_W = 50, GLASS_H = 78;
    static final int SHOW_X = 86, SHOW_Y = 20, SHOW_W = 152, SHOW_H = 84, INVENTORY_X = 43, INVENTORY_Y = 141;

    static void paint() throws Exception {
        CradleArt.save(back(), "gui/container/incubation_cradle");
        CradleArt.save(veins(), "gui/container/incubation_cradle_veins");
        CradleArt.save(bodies(false), "gui/container/incubation_cradle_culture");
        CradleArt.save(bodies(true), "gui/container/incubation_cradle_culture_glow");
        CradleArt.save(unknown(), "gui/sprites/container/incubation_cradle_unknown");
        for (String state : new String[] {"", "_hover", "_off"}) CradleArt.save(button(state, 50, 16), "gui/sprites/container/incubation_cradle_button" + state);
        for (String state : new String[] {"", "_hover", "_off"}) CradleArt.save(button(state, 72, 16), "gui/sprites/container/incubation_cradle_wide" + state);
        for (String state : new String[] {"", "_hover", "_off"}) CradleArt.save(button(state, 56, 13), "gui/sprites/container/incubation_cradle_tab" + state);
        CradleArt.save(tree(), "gui/upgrades");
        CradleArt.save(node(), "gui/sprites/upgrade/node");

        CradleArt.save(CradleArt.paint(GAUGE_W, 32, (x, y) -> {
            double n = CradleArt.noise(x, y, 8, 61) * 0.6 + CradleArt.noise(x, y, 4, 62) * 0.4;
            int g = (n > 0.62 ? 220 : n > 0.45 ? 180 : 140) - (x > 8 ? 30 : 0) + (x == 1 ? 25 : 0);
            return 0xFF000000 | g << 16 | g << 8 | g;
        }), "gui/sprites/container/incubation_cradle_ichor");
        CradleArt.save(eye(), "gui/sprites/container/incubation_cradle_eye");
    }

    static int bone(int x, int y, double v) {
        double n = v + (CradleArt.hash(x, y, 71) - 0.5) * 0.12 + (CradleArt.noise(x, y, 8, 72) - 0.5) * 0.28;
        return CradleArt.pick(CradleArt.BONE, n);
    }

    static int flesh(int x, int y, double v) {
        double fold = Math.abs(CradleArt.noise(x, y, 8, 73) - 0.5) * 2;
        double n = v - fold * 0.3 + (CradleArt.hash(x, y, 74) - 0.5) * 0.12;
        return CradleArt.pick(CradleArt.FLESH, n);
    }

    /** Distance to the outer edge, with a wavy line and round corners. */
    static double edge(int x, int y, int w, int h) {
        double dx = Math.min(x, w - 1 - x), dy = Math.min(y, h - 1 - y);
        double wave = Math.sin((x + y * 0.7) * 0.31) * 0.7 + Math.sin((x - y) * 0.13) * 0.8;
        double d = Math.min(dx, dy);
        if (dx < 7 && dy < 7) d = 7 - Math.hypot(7 - dx, 7 - dy);
        return d + Math.min(0, wave);
    }

    static BufferedImage back() {
        BufferedImage image = CradleArt.image(256, 256);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double d = edge(x, y, W, H);
            if (d < 0) continue;
            boolean light = x + y * W / H < W;
            int argb;
            if (d < 1) argb = 0xFF2A251B;
            else if (d < 5) argb = bone(x, y, d < 2 ? light ? 0.92 : 0.5 : d < 4 ? 0.7 : light ? 0.42 : 0.62);
            else if (d < 6) argb = 0xFF030607;
            else argb = flesh(x, y, 0.5);
            image.setRGB(x, y, argb);
        }
        // Teeth along the frame, longer in the middle of each side. They grow inwards from top and bottom.
        for (int x = 14; x < W - 14; x += 9) {
            int length = 2 + (int) (CradleArt.hash(x, 0, 75) * 3);
            if (x < 72 || x > 176) tooth(image, x, 5, length, 1); // the title hangs there
            tooth(image, x + 4, H - 6, length, -1);
        }
        hole(image, GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : 0xFF060B0E);
        // Marks on the gauge, every 1,000 mB.
        for (int i = 1; i < 8; i++) for (int x = 0; x < (i % 2 == 0 ? 5 : 3); x++) image.setRGB(GAUGE_X + x, GAUGE_Y + GAUGE_H - GAUGE_H * i / 8, 0xFF7E735A);
        hole(image, GLASS_X, GLASS_Y, GLASS_W, GLASS_H, (x, y) -> {
            double r = Math.hypot((x - GLASS_W / 2.0) / GLASS_W, (y - GLASS_H * 0.45) / GLASS_H) * 2;
            int c = CradleArt.mix(0xFF1D4248, 0xFF081419, Math.clamp(r + (CradleArt.hash(x / 2, y / 2, 76) - 0.5) * 0.12, 0, 1));
            return x == 0 || y == 0 ? 0xFF03080A : c;
        });
        hole(image, SHOW_X, SHOW_Y, SHOW_W, SHOW_H, (x, y) -> { // behind the strand
            double r = Math.hypot((x - SHOW_W / 2.0) / SHOW_W, (y - SHOW_H * 0.5) / SHOW_H) * 1.7;
            return CradleArt.mix(0xFF1D4F58, 0xFF081419, Math.clamp(r + (CradleArt.hash(x / 2, y / 2, 76) - 0.5) * 0.12, 0, 1));
        });
        slot(image, 45, 111); // DNA sample
        // Growth bar: four cells.
        for (int i = 0; i < 4; i++) hole(image, GLASS_X + i * 13, 102, 11, 4, (x, y) -> 0xFF060B0E);
        for (int row = 0; row < 4; row++) for (int column = 0; column < 9; column++) {
            slot(image, INVENTORY_X + column * 18, INVENTORY_Y + row * 18 + (row == 3 ? 4 : 0));
        }
        return image;
    }

    static void tooth(BufferedImage image, int x, int y, int length, int down) {
        for (int i = 0; i < length; i++) {
            int half = i < length / 2 ? 1 : 0;
            for (int dx = -half; dx <= half; dx++) image.setRGB(x + dx, y + i * down, CradleArt.pick(CradleArt.BONE, dx < 0 ? 0.95 : dx > 0 ? 0.4 : 0.7));
        }
    }

    /** A hole in the skin with a bone rim, dark above and left, light below and right. */
    static void hole(BufferedImage image, int x0, int y0, int w, int h, IntBinaryOperator inside) {
        for (int y = -2; y < h + 2; y++) for (int x = -2; x < w + 2; x++) {
            boolean rim = x < 0 || y < 0 || x >= w || y >= h;
            boolean corner = (x == -2 || x == w + 1) && (y == -2 || y == h + 1);
            if (corner) continue;
            boolean outer = x == -2 || y == -2 || x == w + 1 || y == h + 1;
            int argb = !rim ? inside.applyAsInt(x, y) : outer ? bone(x0 + x, y0 + y, x == -2 || y == -2 ? 0.85 : 0.45) : bone(x0 + x, y0 + y, x == -1 || y == -1 ? 0.3 : 0.72);
            image.setRGB(x0 + x, y0 + y, argb);
        }
    }

    static void slot(BufferedImage image, int x0, int y0) {
        for (int y = -1; y < 17; y++) for (int x = -1; x < 17; x++) {
            boolean dark = x == -1 || y == -1, light = x == 16 || y == 16;
            image.setRGB(x0 + x, y0 + y, dark && light ? 0xFF12292F : dark ? 0xFF020405 : light ? 0xFF2A5258 : CradleArt.mix(0xFF0A171B, 0xFF0F2228, CradleArt.hash(x, y, 77)));
        }
    }

    /** Glowing threads between the parts, white, tinted and pulsing in the game. */
    static BufferedImage veins() {
        BufferedImage image = CradleArt.image(256, 256);
        int[][] paths = {{24, 60, 27, 40}, {24, 100, 27, 116}, {80, 30, 83, 44}, {80, 80, 83, 70}, {80, 116, 83, 100}, {16, 130, 42, 150}, {30, 130, 42, 196},
                {206, 190, 238, 132}, {206, 160, 240, 136}, {60, 131, 58, 139}, {150, 128, 176, 139}, {12, 210, 42, 170}, {207, 205, 240, 180}};
        for (int i = 0; i < paths.length; i++) {
            int[] p = paths[i];
            int steps = Math.max(Math.abs(p[2] - p[0]), Math.abs(p[3] - p[1]));
            for (int s = 0; s <= steps; s++) {
                double t = (double) s / steps, bend = Math.sin(t * Math.PI * 2 + i) * 2.5 * Math.sin(t * Math.PI) + (CradleArt.hash(i, s / 3, 81) - 0.5) * 2;
                int x = (int) Math.round(p[0] + (p[2] - p[0]) * t + bend), y = (int) Math.round(p[1] + (p[3] - p[1]) * t + bend * 0.5);
                if (x < 7 || x > W - 8 || image.getRGB(x, y) != 0) continue;
                image.setRGB(x, y, (int) (200 - 130 * t) << 24 | 0xFFFFFF);
            }
        }
        // Nothing over the windows, cards and slots.
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            boolean covered = y >= 18 && y < 128 && (x < 24 || x >= 26 && x < 81 || x >= 84 && x < 240) || y >= 140 && x >= 42 && x < 206;
            if (covered) image.setRGB(x, y, 0);
        }
        return image;
    }

    /** Four stages of 48 x 48 side by side: a knot, a lump with arms, one with a maw, and the whole thing. */
    static BufferedImage bodies(boolean glow) {
        BufferedImage image = CradleArt.image(256, 64);
        double[] radii = {6.5, 11, 15.5, 20};
        for (int stage = 0; stage < 4; stage++) for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++) {
            double dx = x - 23.5, dy = y - 23.5, angle = Math.atan2(dy, dx), distance = Math.hypot(dx, dy * 0.95);
            double r = radii[stage] * (0.82 + 0.10 * Math.sin(angle * 3 + stage) + 0.07 * Math.sin(angle * 5 + 1.3 * stage) + 0.05 * Math.sin(angle * 9));
            // Threads to the glass.
            double arm = Math.pow(Math.max(0, Math.sin(angle * (2.5 + stage) + stage * 0.7)), 26);
            boolean thread = distance >= r && distance < radii[stage] + 3 + arm * 14 && arm > 0.35 + (distance - r) / 30;
            if (distance >= r && !thread) continue;
            double fold = Math.abs(CradleArt.noise(x + stage * 5, y, 8, 91) - 0.5) + Math.abs(CradleArt.noise(x, y, 4, 92) - 0.5) * 0.5;
            if (glow) {
                if (!thread && fold < 0.075 && distance < r - 1.5) image.setRGB(stage * 48 + x, y, fold < 0.045 ? 0xFFFFFFFF : 0x70FFFFFF);
                continue;
            }
            double rim = (r - distance) / r, light = (-dx - dy) / (radii[stage] * 2.6);
            double v = thread ? 0.35 : 0.36 + light * 0.45 - fold * 0.35 + (rim < 0.12 ? light > 0 ? 0.3 : -0.2 : 0);
            image.setRGB(stage * 48 + x, y, CradleArt.pick(CradleArt.FLESH, Math.clamp(v, 0, 0.99)));
        }
        return image;
    }

    /** 36 x 52, white with a carved edge, tinted by the screen. */
    static BufferedImage unknown() {
        String[] rows = {"..#####..", ".#######.", "###...###", "##.....##", ".......##", "......###", "....####.", "...####..", "...##....", "...##....", ".........", "...##....", "...##...."};
        return CradleArt.paint(36, 52, (x, y) -> {
            if (rows[y / 4].charAt(x / 4) != '#') return 0;
            boolean top = y < 4 || rows[(y - 1) / 4].charAt(x / 4) != '#' || y % 4 == 0 && y == 0, left = x == 0 || rows[y / 4].charAt((x - 1) / 4) != '#';
            boolean low = y == 51 || rows[(y + 1) / 4].charAt(x / 4) != '#', right = x == 35 || rows[y / 4].charAt((x + 1) / 4) != '#';
            int g = top || left ? 255 : low || right ? 120 : 190 + (int) (CradleArt.noise(x, y, 4, 95) * 40);
            return 0xFF000000 | g << 16 | g << 8 | g;
        });
    }

    /** Background of the upgrades, 300 x 208: skin in a frame of bone, and a window for the words. */
    static BufferedImage tree() {
        int w = 300, h = 208;
        BufferedImage image = CradleArt.image(512, 256);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            double d = edge(x, y, w, h);
            if (d < 0) continue;
            boolean light = x + y * w / h < w;
            double depth = Math.hypot((x - 97) / 130.0, (y - 110) / 120.0);
            image.setRGB(x, y, d < 1 ? 0xFF2A251B : d < 5 ? bone(x, y, d < 2 ? light ? 0.92 : 0.5 : d < 4 ? 0.7 : light ? 0.42 : 0.62) : d < 6 ? 0xFF030607
                    : CradleArt.mix(flesh(x, y, 0.42), 0xFF05090C, Math.clamp(0.25 + depth * 0.35, 0, 1)));
        }
        for (int x = 14; x < w - 14; x += 9) {
            int length = 2 + (int) (CradleArt.hash(x, 0, 75) * 3);
            if (x > 190) tooth(image, x, 5, length, 1);
            tooth(image, x + 4, h - 6, length, -1);
        }
        hole(image, 192, 10, 100, 188, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : CradleArt.mix(0xFF0A171B, 0xFF0D1D22, CradleArt.hash(x, y, 78)));
        for (int y = 24; y < 186; y++) if (y % 5 < 3) image.setRGB(116 + (int) Math.round(Math.sin(y * 0.2)), y, 0xFF1B3A40); // between both halves
        return image;
    }

    /** 22 x 22: a ring of bone around a dark place. */
    static BufferedImage node() {
        return CradleArt.paint(22, 22, (x, y) -> {
            int dx = Math.min(x, 21 - x), dy = Math.min(y, 21 - y);
            if (dx + dy < 3) return 0;
            if (dx == 0 || dy == 0 || dx + dy == 3) return 0xFF05090C;
            if (dx == 1 || dy == 1 || dx + dy == 4) return bone(x + 20, y + 40, x == 1 || y == 1 ? 0.85 : 0.5);
            return CradleArt.mix(0xFF12333A, 0xFF081419, Math.clamp(Math.hypot(x - 10.5, y - 10.5) / 10, 0, 1));
        });
    }

    static BufferedImage button(String state, int w, int h) {
        double shade = state.equals("_hover") ? 0.16 : state.equals("_off") ? -0.42 : 0;
        return CradleArt.paint(w, h, (x, y) -> {
            int dx = Math.min(x, w - 1 - x), dy = Math.min(y, h - 1 - y);
            if (dx + dy < 2) return 0;
            if (dx == 0 || dy == 0 || dx + dy == 2) return 0xFF05090C;
            boolean lit = x == 1 || y == 1, dark = x == w - 2 || y == h - 2 || y == h - 3;
            return bone(x + 7, y + 90, (lit ? 0.95 : dark ? 0.45 : 0.72) + shade);
        });
    }

    /** 9 x 7, white, the pupil is drawn by the screen because it moves. */
    static BufferedImage eye() {
        String[] rows = {"..ooooo..", ".owwwwwo.", "owwwwwwwo", "owwwwwwwo", "owwwwwwwo", ".owwwwwo.", "..ooooo.."};
        return CradleArt.sprite(rows, Map.of('o', 0xFF7C7C7C, 'w', 0xFFFFFFFF));
    }
}
