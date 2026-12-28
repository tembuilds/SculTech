import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Paints the screen of the sculk node. Colours and noise come from CradleArt, which lies beside it. Run with: bash tools/node_screen_art.sh */
public final class NodeScreenArt {
    /** Same places as in NodeMenu and NodeScreen. */
    static final int W = 314, H = 229, LIST_X = 10, LIST_Y = 19, LIST_W = 104, LIST_H = 95, SPINE_X = 121, HEAD_X = 129, HEAD_W = 174, HEAD_H = 13, INVENTORY_X = 76, INVENTORY_Y = 145;
    static final String SPRITES = "gui/sprites/container/sculk_node/";

    public static void main(String[] args) throws Exception {
        CradleArt.save(back(), "gui/container/sculk_node");
        for (String state : new String[] {"", "_hover", "_lit", "_off"}) button(state);
        CradleArt.save(slot(), SPRITES + "filter");
        icons();
    }

    static int bone(int x, int y, double v) {
        return CradleArt.pick(CradleArt.BONE, v + (CradleArt.hash(x, y, 171) - 0.5) * 0.12 + (CradleArt.noise(x, y, 8, 172) - 0.5) * 0.25);
    }

    /** Darker than the cradle and with slow folds that run down, like something hanging. */
    static int flesh(int x, int y) {
        double bend = Math.sin(y * 0.045) * 5 + Math.sin(y * 0.11 + x * 0.02) * 2;
        double fold = Math.abs(Math.sin((x + bend) * 0.16 + CradleArt.noise(x, y, 8, 173) * 1.6));
        double v = 0.16 + fold * 0.26 + (CradleArt.hash(x, y, 174) - 0.5) * 0.10;
        if (y > 138 && CradleArt.hash(x, y, 175) > 0.994) return 0xFF1F8D96;
        return CradleArt.pick(CradleArt.FLESH, v);
    }

    static double edge(int x, int y) {
        double dx = Math.min(x, W - 1 - x), dy = Math.min(y, H - 1 - y), d = Math.min(dx, dy);
        if (dx < 8 && dy < 8) d = 8 - Math.hypot(8 - dx, 8 - dy);
        return d + Math.min(0, Math.sin((x - y * 0.6) * 0.23) * 0.8 + Math.sin((x + y) * 0.11) * 0.7);
    }

    static BufferedImage back() {
        BufferedImage image = CradleArt.image(512, 256);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double d = edge(x, y);
            if (d < 0) continue;
            boolean light = x * H + y * W < W * H;
            image.setRGB(x, y, d < 1 ? 0xFF2A251B : d < 5 ? bone(x, y, d < 2 ? light ? 0.92 : 0.5 : d < 4 ? 0.68 : light ? 0.4 : 0.6) : d < 6 ? 0xFF030607 : flesh(x, y));
        }
        // Ribs that hold the inventory from both sides.
        for (int rib = 0; rib < 4; rib++) for (int side = 0; side < 2; side++) rib(image, rib, side == 1);
        hole(image, LIST_X, LIST_Y, LIST_W, LIST_H);
        hole(image, HEAD_X, LIST_Y, HEAD_W, HEAD_H);
        hole(image, 246, 148, 58, 36); // the upgrade
        spine(image);
        for (int row = 0; row < 4; row++) for (int column = 0; column < 9; column++) cell(image, INVENTORY_X + column * 18, INVENTORY_Y + row * 18 + (row == 3 ? 4 : 0));
        return image;
    }

    static void rib(BufferedImage image, int rib, boolean right) {
        double length = 50 - rib * 5;
        for (double t = 0; t <= 1; t += 0.004) {
            double x = INVENTORY_X - 4 - t * length, y = INVENTORY_Y + 4 + rib * 18 + Math.sin(t * 2.6) * 9 - t * 4, thick = 2.1 - t * 1.1;
            for (int dy = -2; dy <= 2; dy++) {
                if (Math.abs(dy) > thick) continue;
                int px = (int) Math.round(x), py = (int) Math.round(y) + dy;
                double v = (dy < 0 ? 0.82 : dy == 0 ? 0.6 : 0.3) - t * 0.35;
                image.setRGB(right ? W - 1 - px : px, py, bone(px, py, v));
            }
            int px = (int) Math.round(x), py = (int) Math.round(y + thick) + 1;
            image.setRGB(right ? W - 1 - px : px, py, 0xFF030607);
        }
    }

    /** Between the list and the settings. The light of the channel runs in its groove. */
    static void spine(BufferedImage image) {
        for (int y = LIST_Y - 2; y < LIST_Y + 116; y++) {
            int step = (y - LIST_Y + 2) % 9;
            int half = step == 8 ? 1 : step == 0 || step == 7 ? 2 : 3;
            for (int dx = -half - 1; dx <= half + 1; dx++) {
                int x = SPINE_X + dx;
                boolean outline = Math.abs(dx) > half;
                image.setRGB(x, y, outline || dx == 0 ? 0xFF05090C : step == 8 ? bone(x, y, 0.15) : bone(x, y, (dx < 0 ? 0.66 : 0.42) + (step == 1 ? 0.2 : step >= 6 ? -0.2 : 0)));
            }
        }
    }

    static void hole(BufferedImage image, int x0, int y0, int w, int h) {
        for (int y = -2; y < h + 2; y++) for (int x = -2; x < w + 2; x++) {
            boolean inside = x >= 0 && y >= 0 && x < w && y < h, outer = x == -2 || y == -2 || x == w + 1 || y == h + 1;
            if ((x == -2 || x == w + 1) && (y == -2 || y == h + 1)) continue;
            int argb = inside ? x == 0 || y == 0 ? 0xFF020405 : CradleArt.mix(0xFF070D11, 0xFF0B161B, CradleArt.noise(x, y, 8, 176)) | 0xFF000000
                    : bone(x0 + x, y0 + y, outer ? x == -2 || y == -2 ? 0.8 : 0.42 : x == -1 || y == -1 ? 0.25 : 0.68);
            image.setRGB(x0 + x, y0 + y, argb);
        }
    }

    static void cell(BufferedImage image, int x0, int y0) {
        for (int y = -1; y < 17; y++) for (int x = -1; x < 17; x++) {
            boolean dark = x == -1 || y == -1, light = x == 16 || y == 16;
            image.setRGB(x0 + x, y0 + y, dark && light ? 0xFF12292F : dark ? 0xFF020405 : light ? 0xFF2A5258 : 0xFF000000 | CradleArt.mix(0xFF0A171B, 0xFF0F2228, CradleArt.hash(x, y, 177)));
        }
    }

    /** A filter place: held by four bone corners, open between them, so that it does not look like a slot that keeps things. */
    static BufferedImage slot() {
        return CradleArt.paint(18, 18, (x, y) -> {
            int dx = Math.min(x, 17 - x), dy = Math.min(y, 17 - y);
            if (dx == 0 || dy == 0) return dx + dy < 5 ? bone(x, y, x + y < 17 ? 0.85 : 0.5) : 0xFF16303A;
            return dx + dy < 4 ? 0xFF16303A : 0xFF081217;
        });
    }

    static void button(String state) throws Exception {
        double shade = state.equals("_hover") ? 0.14 : state.equals("_off") ? -0.6 : 0;
        boolean lit = state.equals("_lit"), off = state.equals("_off");
        CradleArt.save(CradleArt.paint(20, 16, (x, y) -> {
            int dx = Math.min(x, 19 - x), dy = Math.min(y, 15 - y);
            if (dx + dy < 1) return 0;
            if (dx == 0 || dy == 0) return 0xFF05090C;
            if (dx == 1 || dy == 1) return CradleArt.pick(CradleArt.BONE, (x == 1 || y == 1 ? 0.8 : 0.4) + shade + (lit ? 0.1 : 0));
            // white where the screen lays the colour of the channel over it
            return lit ? 0xFF1B2A2F : off ? 0xFF070D10 : state.isEmpty() ? 0xFF10232A : 0xFF1A3A43;
        }), SPRITES + "button" + state);
        Files.writeString(Path.of(CradleArt.ASSETS.getPath(), "textures", SPRITES + "button" + state + ".png.mcmeta"),
                "{\"gui\": {\"scaling\": {\"type\": \"nine_slice\", \"width\": 20, \"height\": 16, \"border\": 3}}}\n");
    }

    static void icon(String name, Map<Character, Integer> colours, String... rows) throws Exception {
        CradleArt.save(CradleArt.sprite(rows, colours), SPRITES + name);
    }

    static void icons() throws Exception {
        icon("kind_item", Map.of('o', 0xFF33241A, 'a', 0xFFE8BE84, 'b', 0xFFC08A50, 'c', 0xFF7E5530, 'k', 0xFFF3E9CF),
                "ooooooooo", "oaaaaaaao", "obbbbbbco", "ooookoooo", "oabokobbo", "obbokobco", "obbbobbco", "occccccco", "ooooooooo");
        icon("kind_fluid", Map.of('o', 0xFF10254A, 'a', 0xFFB8E4FF, 'b', 0xFF4F9CF0, 'c', 0xFF2B62C0),
                "....o....", "...obo...", "...obo...", "..obbbo..", ".obabbbo.", ".oabbbco.", ".obbbcco.", "..obcco..", "...ooo...");
        icon("kind_energy", Map.of('o', 0xFF4A2417, 'a', 0xFFFFE08A, 'b', 0xFFF08A1E),
                ".....ooo.", "....oabo.", "...oabo..", "..oaboo..", ".oaaaabo.", "..ooabo..", "..oabo...", ".oabo....", ".ooo.....");
        // A drop with a slit pupil.
        icon("kind_ichor", Map.of('o', 0xFF04141A, 'a', 0xFF9FF6FA, 'b', 0xFF29DFEB, 'c', 0xFF128089, 'k', 0xFF05090C),
                "..o...o..", ".obo.obo.", ".obbobbo.", "obabkbbbo", "obbbkbbco", "obbbkbcco", ".obbkcco.", "..obcco..", "...ooo...");
        icon("rename", Map.of('o', 0xFF2A251B, 'a', 0xFFEEE7D2, 'b', 0xFFA3987B, 'g', 0xFF29DFEB),
                "......oo.", ".....oaao", "....oaabo", "...oaabo.", "..oaabo..", ".oaabo...", ".obbo....", ".goo.....", "g........");
        icon("delete", Map.of('o', 0xFF3A1410, 'a', 0xFFF0A08A, 'b', 0xFFC24A34),
                "oo.....oo", "oao...obo", ".oao.obo.", "..oaobo..", "...oao...", "..obobo..", ".obo.obo.", "obo...obo", "oo.....oo");
    }
}
