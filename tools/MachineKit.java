import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Builds block models from boxes and paints one texture that has its own place for every face, so each part gets its own edges, light and
 * rivets. Sizes in 1/16 block, the front looks north (-z). Several models can share one sheet: see {@link #model}.
 */
final class MachineKit {
    enum Mat {
        IRON(0x23272D, 0x343A42, 0x474F59, 0x5C6671, 0x76828D, 0x9AA6AF),
        DARK(0x101216, 0x181B20, 0x20242A, 0x2A2F37, 0x373D47, 0x4A525E),
        STEEL(0x3E4650, 0x5C6671, 0x7C8893, 0x9AA6AF, 0xB9C3C9, 0xDCE3E6),
        COPPER(0x4A2417, 0x6E3621, 0x8F4A2C, 0xB0603A, 0xCF7D4E, 0xEBA673),
        COIL(0x4A2417, 0x6E3621, 0x8F4A2C, 0xB0603A, 0xCF7D4E, 0xEBA673),
        LAMP_OFF(0x2E1A0C, 0x4A2B12, 0x63401D, 0x7A5026, 0x7A5026, 0x7A5026),
        LAMP_ON(0xD96F12, 0xF08A1E, 0xFFB23E, 0xFFC75E, 0xFFE08A, 0xFFE08A),
        BLACK(0x08090B, 0x0C0E11, 0x101216, 0x14171B, 0x181B20, 0x1C2025);

        final int[] colours;

        Mat(int... colours) {
            this.colours = colours;
        }
    }

    interface Painter {
        /** 0 = darkest, 1 = lightest of the material. */
        double value(int x, int y, int w, int h);
    }

    private static final String[] SIDES = {"down", "up", "north", "south", "west", "east"};
    private static final String TEXTURES = "src/main/resources/assets/scultech/textures/", MODELS = "src/main/resources/assets/scultech/models/";

    private static final class Face {
        Box box;
        String side;
        int w, h, u, v, seed;
        BufferedImage pixels;
    }

    final class Box {
        final double[] from, to;
        final Mat mat;
        final Map<String, Face> faces = new LinkedHashMap<>();
        final Map<String, Painter> painters = new LinkedHashMap<>();
        String rotation = "";
        int light;
        boolean rivets, flat;

        Box(Mat mat, double... c) {
            this.mat = mat;
            from = new double[] {c[0], c[1], c[2]};
            to = new double[] {c[3], c[4], c[5]};
            double dx = c[3] - c[0], dy = c[4] - c[1], dz = c[5] - c[2];
            for (String side : SIDES) {
                Face face = new Face();
                face.box = this;
                face.side = side;
                face.w = (int) Math.max(1, Math.ceil((side.equals("west") || side.equals("east") ? dz : dx) - 0.01));
                face.h = (int) Math.max(1, Math.ceil((side.equals("up") || side.equals("down") ? dz : dy) - 0.01));
                face.seed = seed++;
                faces.put(side, face);
            }
        }

        /** Leaves out faces nobody can see. */
        Box no(String... sides) {
            for (String side : sides) faces.remove(side);
            return this;
        }

        Box rivets() {
            rivets = true;
            return this;
        }

        /** No edges, for round things made of several boxes. */
        Box flat() {
            flat = true;
            return this;
        }

        Box glow(int light) {
            this.light = light;
            return this;
        }

        Box turn(String axis, double angle, double x, double y, double z) {
            rotation = ", \"rotation\": {\"origin\": [" + n(x) + ", " + n(y) + ", " + n(z) + "], \"axis\": \"" + axis + "\", \"angle\": " + n(angle) + "}";
            return this;
        }

        Box paint(String side, Painter painter) {
            painters.put(side, painter);
            return this;
        }
    }

    private final int size;
    private int seed = 1;
    private final Map<String, List<Box>> models = new LinkedHashMap<>();
    private List<Box> now;

    MachineKit(int size) {
        this.size = size;
    }

    /** Boxes from here on belong to this model file (below models/). */
    MachineKit model(String name) {
        now = models.computeIfAbsent(name, key -> new ArrayList<>());
        return this;
    }

    Box box(Mat mat, double x0, double y0, double z0, double x1, double y1, double z1) {
        Box box = new Box(mat, x0, y0, z0, x1, y1, z1);
        now.add(box);
        return box;
    }

    /** Eight sides around the z axis, made of four crossed boxes, each a hair shorter so that their ends do not flicker. */
    void drum(Mat mat, double cx, double cy, double r, double z0, double z1, boolean ends) {
        double half = r * Math.tan(Math.PI / 8);
        for (int i = 0; i < 4; i++) {
            double in = i * 0.03;
            Box box = box(mat, cx - half, cy - r, z0 + in, cx + half, cy + r, z1 - in).no("west", "east").turn("z", i * 45, cx, cy, 8).flat();
            if (!ends) box.no("north", "south");
        }
    }

    /** Paints everything into one texture (below textures/) and writes the models. */
    void save(String texture) throws Exception {
        List<Face> faces = new ArrayList<>();
        models.values().forEach(boxes -> boxes.forEach(box -> faces.addAll(box.faces.values())));
        faces.sort((a, b) -> b.h != a.h ? b.h - a.h : b.w - a.w);
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) image.setRGB(x, y, 0xFF2A2F37); // no holes for the mipmaps
        int u = 0, v = 0, row = 0;
        for (Face face : faces) {
            if (u + face.w > size) {
                u = 0;
                v += row;
                row = 0;
            }
            if (v + face.h > size) throw new IllegalStateException(texture + " does not fit into " + size);
            face.u = u;
            face.v = v;
            row = Math.max(row, face.h);
            u += face.w;
            paint(image, face);
        }
        File file = new File(TEXTURES + texture + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file + ", used to line " + (v + row) + " of " + size);
        for (Map.Entry<String, List<Box>> model : models.entrySet()) {
            StringBuilder json = new StringBuilder("{\n  \"parent\": \"minecraft:block/block\",\n  \"textures\": {\"all\": \"scultech:" + texture
                    + "\", \"particle\": \"scultech:" + texture + "\"},\n  \"elements\": [\n");
            String comma = "";
            for (Box box : model.getValue()) {
                json.append(comma).append(json(box));
                comma = ",\n";
            }
            write(MODELS + model.getKey() + ".json", json + "\n  ]\n}\n");
        }
    }

    static void write(String path, String text) throws Exception {
        File file = new File(path);
        file.getParentFile().mkdirs();
        Files.writeString(file.toPath(), text);
    }

    private String json(Box box) {
        StringBuilder json = new StringBuilder("    {\"from\": " + list(box.from) + ", \"to\": " + list(box.to) + box.rotation
                + (box.light > 0 ? ", \"light_emission\": " + box.light : "") + ", \"faces\": {");
        String comma = "";
        for (Face face : box.faces.values()) {
            double s = 16.0 / size;
            json.append(comma).append("\"").append(face.side).append("\": {\"uv\": ")
                    .append(list(face.u * s, face.v * s, (face.u + face.w) * s, (face.v + face.h) * s)).append(", \"texture\": \"#all\"");
            if (box.rotation.isEmpty() && atBorder(box, face.side)) json.append(", \"cullface\": \"").append(face.side).append("\"");
            json.append("}");
            comma = ", ";
        }
        return json + "}}";
    }

    private static boolean atBorder(Box box, String side) {
        return switch (side) {
            case "down" -> box.from[1] == 0;
            case "up" -> box.to[1] == 16;
            case "north" -> box.from[2] == 0;
            case "south" -> box.to[2] == 16;
            case "west" -> box.from[0] == 0;
            default -> box.to[0] == 16;
        };
    }

    private void paint(BufferedImage image, Face face) {
        Box box = face.box;
        int w = face.w, h = face.h;
        int up = face.side.equals("up") ? 1 : face.side.equals("down") ? -1 : 0;
        Painter painter = box.painters.get(face.side);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double value = 0.52 - (up == 0 ? 0.18 * y / Math.max(1, h) : 0) + 0.10 * up;
                value += (MachinePanel.hash(x / 3, y, face.seed) - 0.5) * 0.14;
                if (box.mat == Mat.COIL && !box.flat || box.mat == Mat.COIL && !face.side.equals("north") && !face.side.equals("south")) {
                    value = (up == 0 ? x : y) % 2 == 0 ? 0.75 : 0.22; // windings, across the z axis
                }
                if (!box.flat) {
                    if (h > 2) value += y == 0 ? 0.3 : y == h - 1 ? -0.28 : 0;
                    if (w > 2) value += x == 0 ? 0.15 : x == w - 1 ? -0.16 : 0;
                }
                if (box.mat == Mat.COPPER && MachinePanel.hash(x / 2, y / 2, face.seed + 5) > 0.92) value -= 0.2;
                if (painter != null) value = painter.value(x, y, w, h);
                if (box.mat == Mat.LAMP_ON || box.mat == Mat.LAMP_OFF) {
                    if (painter == null) value = 0.3 + 0.3 * Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y)) + (x + y == 0 ? 0.3 : 0);
                }
                image.setRGB(face.u + x, face.v + y, 0xFF000000 | box.mat.colours[Math.clamp((int) Math.floor(value * 6), 0, 5)]);
            }
        }
        if (box.rivets && w >= 5 && h >= 3) {
            for (int x : w >= 12 ? new int[] {1, w / 2 - 1, w - 2} : new int[] {1, w - 2}) {
                for (int y : h >= 6 ? new int[] {1, h - 2} : new int[] {h / 2}) {
                    image.setRGB(face.u + x, face.v + y, 0xFF000000 | box.mat.colours[5]);
                    if (y + 1 < h) image.setRGB(face.u + x, face.v + y + 1, 0xFF000000 | box.mat.colours[0]);
                }
            }
        }
    }

    private static String list(double... values) {
        StringBuilder list = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) list.append(i == 0 ? "" : ", ").append(n(values[i]));
        return list + "]";
    }

    private static String n(double value) {
        String text = String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "");
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }
}
