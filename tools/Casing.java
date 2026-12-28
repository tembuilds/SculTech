import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * The metal of the machines that fill their block, painted like the casing of the pipes: every face has its own place on one sheet, with a bright edge at the top left,
 * a dark one at the bottom right, glints, rivets and worn spots. One pixel is 1/16 block. Faces of the same size and metal share a few variants. Used by MachineModels.
 */
final class Casing {

    private static final int SIZE = 128, WORN = 0x7A5232;
    private static final Map<String, int[]> METALS = Map.of("copper", MachineKit.Mat.COPPER.colours, "iron", MachineKit.Mat.IRON.colours, "dark", MachineKit.Mat.DARK.colours,
            "steel", MachineKit.Mat.STEEL.colours, "deck", MachineKit.Mat.DARK.colours, "plate", MachineKit.Mat.IRON.colours);

    private final BufferedImage sheet = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    private final Map<String, int[]> places = new HashMap<>();
    private int u, v, row;
    final String name;

    /** name: of the texture, below block/. */
    Casing(String name) {
        this.name = name;
        for (int i = 0; i < SIZE * SIZE; i++) sheet.setRGB(i % SIZE, i / SIZE, 0xFF000000 | METALS.get("iron")[2]); // no holes for the mipmaps
    }

    static boolean has(String texture) {
        return METALS.containsKey(texture);
    }

    void save() throws Exception {
        MachineArt.save(sheet, "block/" + name);
    }

    /** The picture of one face as uv. part: what is seen, whole: the face it is a piece of; both are left, top, right, bottom as one looks at it. flat: without edges;
     * open: left, top, right, bottom, where it goes on in the next block and has no edge. */
    double[] uv(String metal, double[] part, double[] whole, boolean flat, boolean... open) {
        double wide = whole[2] - whole[0], high = whole[3] - whole[1];
        int w = Math.max(1, (int) Math.round(wide)), h = Math.max(1, (int) Math.round(high));
        int variant = Math.floorMod((int) Math.round(whole[0] * 7 + whole[1] * 13), 3);
        int[] at = places.computeIfAbsent(metal + w + "x" + h + (flat ? "flat" : "") + variant + Arrays.toString(open), key -> paint(metal, w, h, variant, flat, open));
        double s = 16.0 / SIZE;
        return new double[] {(at[0] + (part[0] - whole[0]) / wide * w) * s, (at[1] + (part[1] - whole[1]) / high * h) * s,
                (at[0] + (part[2] - whole[0]) / wide * w) * s, (at[1] + (part[3] - whole[1]) / high * h) * s};
    }

    private int[] paint(String metal, int w, int h, int variant, boolean flat, boolean[] open) {
        if (u + w > SIZE) {
            u = 0;
            v += row;
            row = 0;
        }
        if (v + h > SIZE) throw new IllegalStateException("the sheet of the casing is full");
        int[] colours = METALS.get(metal);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int rgb = metal.equals("deck") ? deck(x, y, w, h) : flat ? colours[2 + (MachinePanel.hash(x, y, 91 + variant) > 0.7 ? 1 : 0)] : metal(metal, x, y, w, h, variant, open);
            sheet.setRGB(u + x, v + y, 0xFF000000 | rgb);
        }
        int[] at = {u, v};
        u += w;
        row = Math.max(row, h);
        return at;
    }

    /** One pixel of a face of w by h. */
    static int metal(String metal, int x, int y, int w, int h, int variant, boolean... open) {
        int[] colours = METALS.get(metal);
        double hash = MachinePanel.hash(x + w * 5, y + h * 3, 90 + variant);
        if (w == 1 && h == 1) return colours[4];
        if (w == 1 || h == 1) { // a bar: one glint, a dull end
            int i = x + y, n = Math.max(w, h), glint = n / 4 + variant % 2;
            return colours[i == glint ? 5 : i == n - 1 ? 2 : Math.abs(i - glint) == 1 ? 4 : 3];
        }
        boolean goesOn = open.length > 0, plate = metal.equals("plate");
        boolean left = x == 0 && !(goesOn && open[0]), top = y == 0 && !(goesOn && open[1]), right = x == w - 1 && !(goesOn && open[2]), low = y == h - 1 && !(goesOn && open[3]);
        if (plate && h > 9) { // tall plates are riveted together from shorter ones
            top |= y % 8 == 0;
            low |= y % 8 == 7;
        }
        if (plate && w >= 5 && h >= 5 && !top && !low && (x == 1 || x == w - 2) && y % 8 == 2) return MachineKit.Mat.COPPER.colours[5];
        boolean corner = (x == 1 && !(goesOn && open[0]) || x == w - 2 && !(goesOn && open[2])) && (y == 1 && !(goesOn && open[1]) || y == h - 2 && !(goesOn && open[3]));
        if (w >= 7 && h >= 7 && corner) return metal.equals("copper") ? MachineKit.Mat.IRON.colours[5] : MachineKit.Mat.COPPER.colours[y == 1 ? 5 : 4];
        if (top && left) return colours[5];
        if (top && right || low && left) return colours[2];
        if (low && right) return colours[0];
        if (top) return colours[x == 1 + variant % 2 && w > 3 ? 5 : 4];
        if (left) return colours[y == 1 + variant && h > 3 ? 5 : y > h * 2 / 3 ? 3 : 4];
        if (low || right) return colours[1];
        if (!metal.equals("copper") && hash > 0.975) return WORN;
        // inside: a slanted streak of light over a surface that gets darker downwards
        int streak = Math.floorMod(x + y - variant, 9);
        int shade = y * 3 < h ? 3 : 2;
        if (w > 3 && h > 3 && streak == 3) shade++;
        return colours[Math.clamp(shade + (hash < 0.12 ? -1 : 0), 1, 5)];
    }

    /** The pad's deck: an iron rim, warning stripes in the corners, a grating whose bars catch the light. */
    private static int deck(int x, int y, int w, int h) {
        int[] iron = MachineKit.Mat.IRON.colours, dark = MachineKit.Mat.DARK.colours;
        int dx = Math.min(x, w - 1 - x), dy = Math.min(y, h - 1 - y);
        if (dx == 0 || dy == 0) return iron[x == 0 && y == 0 ? 5 : x == 0 || y == 0 ? 4 : 1];
        if (dx + dy < 5) return Math.floorMod(x + y, 4) < 2 ? dx + dy == 2 ? 0xFFB23E : 0xD98324 : 0x181B20;
        return (x + y) % 2 == 0 ? dark[x + y < w ? 5 : 4] : dark[1];
    }
}
