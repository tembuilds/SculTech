import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A pipe in a riveted casing: flanges at every joint, plates in the metal of its kind, small windows with sculk behind them.
 * A pipe that glows has lamps standing out of the windows instead, in three states.
 * One 32 x 32 sheet with the pixel size of vanilla blocks, and every box ends on a whole pixel, so nothing is stretched and no two faces share a place.
 * Called by PipeArt.
 */
final class CasedPipe {
    /** 0-5 the metal of this kind, a-f the metal of its flanges, A-F dark iron, w worn through to the copper, k t g sculk (black, dim, bright), o O W lamp, r R red. */
    private static final String[]
            TUBE = {"454w54455443", "353311113452", "32w1kttk4322", "3331ktgk4w32", "253244443251", "1021w1121100"},
            ARM = {"54", "43", "3w", "32", "22", "11"},
            // the joint is in the middle: a flange at the high end uses the left half, one at the low end the right half
            FLANGE = {"fddf", "ebbe", "5cc5", "dbbd", "dbbd", "4bb4", "cbbc", "baab"},
            RIM = {"deeeeedc", "eccccccb", "eccccccb", "dccccccb", "dccccccb", "dccccccb", "dcccccca", "cbbbbbaa"},
            MOUTH = {"deeeeedc", "ec4443cb", "e4kkkk2b", "e4ktkk2b", "d3kkgk1b", "d3kkkk1a", "dc2211ba", "cbbbbbaa"},
            NODE = {"deeeeedc", "ef4443fb", "e4deec3b", "e3ekkc2b", "d3ektb2b", "dwccbb1a", "df2221fa", "cbbbbbaa"},
            PLATE = {"deeeeeeeeeec", "e5dddddddd5b", "edcccccccccb", "edcccccccccb", "edcccccccccb", "edcccccccccb", "edcccccccccb", "edcccccccccb", "edcccccccccb",
                    "edcccccccccb", "e4bbbbbbbb4a", "cbbbbbbbbbba"},
            PLATE_EDGE = {"d", "e", "e", "d", "d", "d", "d", "c", "c", "c", "b", "b"},
            PUMP = {"EFFFFFFFFD", "F5EEEEEE4C", "FEDDDDDDDC", "FEDDDDDDDC", "FEDDDDDDDC", "FEDDDDDDDC", "FEDDDDDDDC", "FEDDDDDDDC", "E4CCCCCC3B", "DCCCCCCCBB"},
            PUMP_EDGE = {"E", "F", "F", "E", "E", "E", "D", "D", "C", "C"},
            LAMP = {"O", "O", "O", "W", "W", "W", "O", "O", "O", "o"},
            PLUG = {"deeedc", "erbbrb", "dbrrbb", "dbrrba", "crbbra", "cbbaaa"},
            PLUG_EDGE = {"re", "rd", "rd", "Rc", "Rc", "Rb"};
    private static final int SIZE = 32;

    private record Tile(int u, int v, int w, int h) {
        Tile part(int from, int width) {
            return new Tile(u + from, v, width, h);
        }
    }

    private final int[] metal, trim;
    private final boolean glows;
    private final BufferedImage sheet = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    private int u, v, row;

    private CasedPipe(int[] metal, int[] trim, boolean glows) {
        this.metal = metal;
        this.trim = trim;
        this.glows = glows;
        for (int i = 0; i < SIZE * SIZE; i++) sheet.setRGB(i % SIZE, i / SIZE, 0xFF000000 | metal[2]); // no holes for the mipmaps
    }

    private int colour(char c) {
        if (c >= '0' && c <= '5') return metal[c - '0'];
        if (c >= 'a' && c <= 'f') return trim[c - 'a'];
        if (c >= 'A' && c <= 'F') return MachineKit.Mat.DARK.colours[c - 'A'];
        return switch (c) {
            case 'w' -> 0x7A5232;
            case 'k' -> glows ? 0x1A0E08 : 0x0A1418;
            case 't' -> glows ? 0x8A3E0C : 0x14808A;
            case 'g' -> glows ? 0xF08A1E : 0x29DFEB;
            case 'o' -> 0xF08A1E;
            case 'O' -> 0xFFB23E;
            case 'W' -> 0xFFE08A;
            case 'r' -> 0xC04A34;
            case 'R' -> 0x8A2E20;
            default -> throw new IllegalArgumentException("no colour " + c);
        };
    }

    private Tile tile(String... rows) {
        int w = rows[0].length(), h = rows.length;
        if (u + w > SIZE) {
            u = 0;
            v += row;
            row = 0;
        }
        for (int y = 0; y < h; y++) {
            if (rows[y].length() != w) throw new IllegalArgumentException("row " + y + " of " + String.join("/", rows));
            for (int x = 0; x < w; x++) sheet.setRGB(u + x, v + y, 0xFF000000 | colour(rows[y].charAt(x)));
        }
        Tile tile = new Tile(u, v, w, h);
        u += w;
        row = Math.max(row, h);
        return tile;
    }

    /**
     * A box along an axis. around: for the four long sides, its rows run across the box and its columns along it, the first column at the low end;
     * backwards: the same for sides that count the other way. low, high: the two ends, null = left out because something covers them.
     */
    private static String sleeve(int axis, int inset, int from, int to, Tile around, Tile backwards, Tile low, Tile high, int light) {
        int[] a = {inset, inset, inset}, b = {16 - inset, 16 - inset, 16 - inset};
        a[axis] = from;
        b[axis] = to;
        List<String> faces = new ArrayList<>();
        // side, axis and direction to the right, axis and direction downwards
        Object[][] sides = {{"down", 0, 1, 2, -1}, {"up", 0, 1, 2, 1}, {"north", 0, -1, 1, -1}, {"south", 0, 1, 1, -1}, {"west", 2, 1, 1, -1}, {"east", 2, -1, 1, -1}};
        for (int i = 0; i < 6; i++) {
            Object[] side = sides[i];
            int normal = i < 2 ? 1 : i < 4 ? 2 : 0;
            if (normal == axis) {
                Tile end = i % 2 == 0 ? low : high;
                boolean border = i % 2 == 0 ? from == 0 : to == 16;
                if (end != null) faces.add(face((String) side[0], end, 0, border));
            } else if ((int) side[1] == axis) {
                faces.add(face((String) side[0], (int) side[2] > 0 ? around : backwards, 0, false));
            } else { // turned left: the first column comes to lie at the bottom, the first row at the left
                faces.add(face((String) side[0], (int) side[4] < 0 ? around : backwards, 270, false));
            }
        }
        return "    {\"from\": [" + a[0] + ", " + a[1] + ", " + a[2] + "], \"to\": [" + b[0] + ", " + b[1] + ", " + b[2] + "], "
                + (light > 0 ? "\"light_emission\": " + light + ", " : "") + "\"faces\": {" + String.join(", ", faces) + "}}";
    }

    private static String face(String side, Tile tile, int rotation, boolean border) {
        double s = 16.0 / SIZE;
        return String.format(Locale.ROOT, "\"%s\": {\"uv\": [%s, %s, %s, %s], \"texture\": \"#all\"%s%s}", side, tile.u * s, tile.v * s, (tile.u + tile.w) * s, (tile.v + tile.h) * s,
                rotation == 0 ? "" : ", \"rotation\": " + rotation, border ? ", \"cullface\": \"" + side + "\"" : "");
    }

    static void write(String name, int[] metal, int[] trim, boolean glows) throws Exception {
        CasedPipe p = new CasedPipe(metal, trim, glows);
        Tile tube = p.tile(TUBE), arm = p.tile(ARM), flange = p.tile(FLANGE), plug = p.tile(PLUG), plugEdge = p.tile(PLUG_EDGE), plateEdge = p.tile(PLATE_EDGE),
                pumpEdge = p.tile(PUMP_EDGE), lamp = p.tile(LAMP), node = p.tile(NODE), rim = p.tile(RIM), mouth = p.tile(MOUTH), plate = p.tile(PLATE), pump = p.tile(PUMP);
        Tile atHigh = flange.part(0, 2), atLow = flange.part(2, 2);
        MachineArt.save(p.sheet, "block/" + name);

        for (int flow = glows ? 0 : -1; flow < (glows ? 3 : 0); flow++) {
            String state = glows ? "_" + flow : "";
            model(name, "node" + state, flow, sleeve(0, 4, 4, 12, node, node, node, node, 0), lamp(flow, 3.5, 7, 7), lamp(flow, 7, 3.5, 7), lamp(flow, 7, 7, 3.5));
            for (int axis = 0; axis < 3; axis++) {
                model(name, "xyz".charAt(axis) + state, flow, sleeve(axis, 5, 2, 14, tube, tube, null, null, 0),
                        sleeve(axis, 4, 0, 2, atLow, atHigh, null, rim, 0), sleeve(axis, 4, 14, 16, atHigh, atLow, rim, null, 0), // open: another pipe or the plate of the end lies there, and two faces in one plane flicker
                        lamp(flow, axis == 0 ? 6 : 4.5, axis == 1 ? 6 : axis == 0 ? 4.5 : 7, axis == 2 ? 6 : 7), lamp(flow, axis == 0 ? 6 : 7, axis == 1 ? 6 : axis == 0 ? 7 : 4.5, axis == 2 ? 6 : 4.5));
            }
            for (int i = 0; i < 6; i++) {
                int axis = i < 2 ? 1 : i < 4 ? 2 : 0;
                model(name, MachineArt.SIDES[i] + state, flow, i % 2 == 0 ? sleeve(axis, 5, 2, 4, arm, arm, null, null, 0) : sleeve(axis, 5, 12, 14, arm, arm, null, null, 0),
                        i % 2 == 0 ? sleeve(axis, 4, 0, 2, atLow, atHigh, null, rim, 0) : sleeve(axis, 4, 14, 16, atHigh, atLow, rim, null, 0));
            }
        }
        // In the hand both ends are seen.
        int shown = glows ? 1 : -1;
        model(name, "item", shown, sleeve(0, 5, 2, 14, tube, tube, null, null, 0), sleeve(0, 4, 0, 2, atLow, atHigh, mouth, rim, 0), sleeve(0, 4, 14, 16, atHigh, atLow, rim, mouth, 0),
                lamp(shown, 6, 4.5, 7), lamp(shown, 6, 7, 4.5));
        // The ends look north and lie around the flange, which stands out of the plate by one pixel.
        String base = sleeve(2, 2, 0, 1, plateEdge, plateEdge, plate, plate, 0);
        model(name, "in", -1, base);
        model(name, "out", -1, base, sleeve(2, 3, 1, 2, lamp, lamp, null, null, 12), sleeve(2, 3, 2, 3, pumpEdge, pumpEdge, null, pump, 0));
        model(name, "off", -1, sleeve(2, 5, 3, 5, plugEdge, plugEdge, plug, null, 0));
        PipeArt.blockstate(name, glows);
    }

    /** A block of light from this place to the opposite one, null for a pipe that does not glow. Its texture is made by MachineArt. */
    private static String lamp(int flow, double x, double y, double z) {
        if (flow < 0) return null;
        return MachineArt.box("#lamp", x, y, z, 16 - x, 16 - y, 16 - z, "").replace("\"faces\"", (flow > 0 ? "\"light_emission\": " + (flow == 1 ? 11 : 15) + ", " : "") + "\"faces\"");
    }

    /** flow: 0 to 2 for the parts that glow, otherwise -1. */
    private static void model(String name, String part, int flow, String... boxes) throws Exception {
        MachineKit.write("src/main/resources/assets/scultech/models/block/" + name + "_" + part + ".json", "{\n  \"parent\": \"minecraft:block/block\",\n  \"textures\": {\"all\": \"scultech:block/"
                + name + "\", \"particle\": \"scultech:block/" + name + "\"" + (flow < 0 ? "" : ", \"lamp\": \"scultech:block/" + name + "_wire_" + flow + "\"") + "},\n  \"elements\": [\n"
                + String.join(",\n", Arrays.stream(boxes).filter(Objects::nonNull).toList()) + "\n  ]\n}\n");
    }
}
