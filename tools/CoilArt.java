import java.awt.image.BufferedImage;

/** The Sculk Coil: textures, models and block states. Run with: bash tools/coil_art.sh */
public final class CoilArt {
    static final int[] IRON = MachinePanel.IRON, COPPER = MachinePanel.COPPER, FLESH = CradleArt.FLESH;
    static final String[] STATES = {"disconnected", "idle", "active"};
    /** Dark to light, for each state. */
    static final int[][] GLOW = {{0x2A0E0C, 0x4A1511, 0x7A1F18, 0xB93425}, {0x0B3A42, 0x0F5F6B, 0x127B88, 0x1C9DAA}, {0x159AA6, 0x29DFEB, 0x7DF3FA, 0xD9FEFF}};

    public static void main(String[] args) throws Exception {
        // Sculk that has grown over an iron plate: iron at the corners, veins in between.
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            int in = Math.min(Math.min(x, 15 - x), Math.min(y, 15 - y));
            boolean corner = Math.min(x, 15 - x) + Math.min(y, 15 - y) < 6;
            if (corner) return solid(in == 0 ? IRON[x + y < 15 ? 7 : 3] : IRON[4 + (int) (CradleArt.hash(x / 2, y, 3) * 2)]);
            return solid(flesh(x, y, 11));
        }), "block/sculk_coil_top");
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            if (y == 0 || y == 4) return solid(IRON[y == 0 ? 7 : 2]);
            if (x < 3 || x > 12) return solid(IRON[x == 0 || x == 13 ? 6 : 4]);
            return solid(flesh(x, y, 12));
        }), "block/sculk_coil_side");
        // The winding: wire next to wire, lit from the upper left.
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            int row = (y + (x > 7 ? 1 : 0)) % 3;
            return solid(COPPER[row == 0 ? 4 : row == 1 ? 3 : 1]);
        }), "block/sculk_coil_wire");
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> solid(flesh(x, y, 13))), "block/sculk_coil_flesh");
        for (int s = 0; s < 3; s++) {
            int[] glow = GLOW[s];
            BufferedImage core = CradleArt.paint(16, 16, (x, y) -> solid(CradleArt.pick(glow, 0.25 + 0.6 * CradleArt.noise(x, y, 3, 21) + (x + y < 14 ? 0.12 : 0))));
            CradleArt.save(core, "block/sculk_coil_glow_" + STATES[s]);
            // Veins of light on the plate. Everything else is clear.
            CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
                int dx = Math.min(x, 15 - x), dy = Math.min(y, 15 - y), a = Math.max(dx, dy), b = Math.min(dx, dy);
                boolean vein = b > 0 && a < 7 && (Math.abs(dx - dy) == (dx % 3 == 0 ? 1 : 0) || a == 5 && b % 3 == 1 || a == 3 && b == 2);
                return vein ? solid(glow[1 + (x + y) % 3]) : 0;
            }), "block/sculk_coil_vein_" + STATES[s]);
            CradleArt.write("models/block/sculk_coil_" + STATES[s] + ".json", model(STATES[s], s));
        }
        screen();
        StringBuilder states = new StringBuilder("{\n  \"variants\": {\n");
        for (int s = 0; s < 3; s++) states.append("    \"state=").append(STATES[s]).append("\": {\"model\": \"scultech:block/sculk_coil_").append(STATES[s]).append(s < 2 ? "\"},\n" : "\"}\n");
        CradleArt.write("blockstates/sculk_coil.json", states + "  }\n}\n");
        CradleArt.write("items/sculk_coil.json", "{\n  \"model\": {\"type\": \"minecraft:model\", \"model\": \"scultech:block/sculk_coil_active\"}\n}\n");
    }

    static int solid(int rgb) {
        return 0xFF000000 | rgb;
    }

    static int flesh(int x, int y, int seed) {
        double n = CradleArt.noise(x, y, 4, seed) * 0.7 + CradleArt.hash(x, y, seed + 1) * 0.3;
        return CradleArt.hash(x, y, seed + 2) > 0.95 ? 0x1A7885 : FLESH[1 + (int) Math.min(3, n * 4)];
    }

    /** The background of its screen. Same places as in SculkCoilScreen. */
    static void screen() throws Exception {
        int w = 260, h = 229;
        BufferedImage back = CradleArt.image(512, 256);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            double d = CradleGuiArt.edge(x, y, w, h);
            if (d < 0) continue;
            boolean light = x * h + y * w < w * h;
            back.setRGB(x, y, d < 1 ? 0xFF2A251B : d < 5 ? CradleGuiArt.bone(x, y, d < 2 ? light ? 0.92 : 0.5 : d < 4 ? 0.7 : light ? 0.42 : 0.62) : d < 6 ? 0xFF030607 : CradleGuiArt.flesh(x, y, 0.42));
        }
        CradleGuiArt.hole(back, 10, 30, 104, 108, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : 0xFF000000 | CradleArt.mix(0xFF070D11, 0xFF0B161B, CradleArt.noise(x, y, 8, 176)));
        CradleGuiArt.hole(back, 126, 19, 124, 119, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : 0xFF000000 | CradleArt.mix(0xFF0D2228, 0xFF070D11, Math.clamp(Math.hypot(x - 62, y - 17) / 45, 0, 1)));
        CradleGuiArt.hole(back, 186, 148, 64, 40, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : 0xFF000000 | CradleArt.mix(0xFF0D2228, 0xFF070D11, Math.clamp(y / 40.0, 0, 1)));
        NodeScreenArt.cell(back, 210, 166);
        for (int row = 0; row < 4; row++) for (int column = 0; column < 9; column++) NodeScreenArt.cell(back, 14 + column * 18, 145 + row * 18 + (row == 3 ? 4 : 0));
        // The winding around the light, seen from above.
        for (int y = 0; y < 36; y++) for (int x = 0; x < 36; x++) {
            double r = Math.hypot(x - 17.5, y - 17.5), a = Math.atan2(y - 17.5, x - 17.5);
            if (r > 17.5 || r < 11) continue;
            boolean claw = Math.abs(Math.sin(2 * a)) > 0.985 + (r - 17) * 0.012;
            back.setRGB(170 + x, 18 + y, claw ? solid(x + y < 35 ? 0x1A7885 : FLESH[1]) : solid(COPPER[r > 16.6 || r < 11.8 ? 0 : Math.floorMod((int) Math.floor(a * 14 + r * 0.7), 3)]));
        }
        CradleArt.save(back, "gui/container/sculk_coil");
        // White, tinted in the game.
        CradleArt.save(CradleArt.paint(32, 32, (x, y) -> {
            double r = Math.hypot(x - 15.5, y - 15.5);
            if (r > 15.5) return 0;
            int alpha = r < 6 ? 255 : r < 10 ? 170 : r < 12.5 ? 70 : 25;
            return alpha << 24 | (r < 3.5 ? 0xFFFFFF : CradleArt.hash(x, y, 31) > 0.5 ? 0xD0D0D0 : 0xE8E8E8);
        }), "gui/sprites/container/sculk_coil/core");
    }

    private static final java.util.List<CradleArt.Element> ALL = new java.util.ArrayList<>();
    private static final StringBuilder OUT = new StringBuilder();

    static String model(String state, int s) {
        OUT.setLength(0);
        ALL.clear();
        int light = new int[] {6, 10, 15}[s];
        box(0, 0, 0, 16, 3, 16, "side", "top", 0, "");
        plane(3.25, "vein", light); // any closer to the plate and it flickers from far away
        box(3, 3, 3, 13, 4, 13, "iron", "iron", 0, "");
        box(5, 4, 5, 11, 11, 11, "flesh", "flesh", 0, "");
        for (int y : new int[] {5, 8}) box(4, y, 4, 12, y + 2, 12, "wire", "wire", 0, "");
        for (int y : new int[] {7, 10}) box(4.6, y, 4.6, 11.4, y + 1, 11.4, "glow", "glow", light, "");
        box(4.5, 11, 4.5, 11.5, 12, 11.5, "iron", "iron", 0, "");
        // Four claws around the eye.
        for (int[] c : new int[][] {{4, 4}, {11, 4}, {4, 11}, {11, 11}}) box(c[0], 11.5, c[1], c[0] + 1, 15, c[1] + 1, "flesh", "flesh", 0, "");
        box(6, 12.5, 6, 10, 16, 10, "glow", "glow", light, "");
        OUT.setLength(OUT.length() - 2);
        CradleArt.noFlicker("sculk_coil_" + state, ALL);
        return """
                {
                  "parent": "minecraft:block/block",
                  "textures": {"particle": "scultech:block/sculk_coil_top", "top": "scultech:block/sculk_coil_top", "side": "scultech:block/sculk_coil_side", "iron": "scultech:block/gantry_iron",
                    "wire": "scultech:block/sculk_coil_wire", "flesh": "scultech:block/sculk_coil_flesh", "glow": "scultech:block/sculk_coil_glow_%1$s", "vein": "scultech:block/sculk_coil_vein_%1$s"},
                  "elements": [
                """.formatted(state) + OUT + "\n  ]\n}\n";
    }

    private static void box(double x0, double y0, double z0, double x1, double y1, double z1, String side, String end, int light, String more) {
        ALL.add(CradleArt.box(x0, y0, z0, x1, y1, z1, side, end));
        OUT.append("    {\"from\": [").append(x0).append(", ").append(y0).append(", ").append(z0).append("], \"to\": [").append(x1).append(", ").append(y1).append(", ").append(z1).append("]")
                .append(light > 0 ? ", \"light_emission\": " + light : "").append(more).append(", \"faces\": {");
        String[] faces = {"north", "east", "south", "west", "up", "down"};
        for (int i = 0; i < 6; i++) OUT.append(i == 0 ? "" : ", ").append("\"").append(faces[i]).append("\": {\"texture\": \"#").append(i < 4 ? side : end)
                .append(side.equals("side") && i < 4 ? "\", \"uv\": [0, 0, 16, 5]}" : "\"}");
        OUT.append("}},\n");
    }

    private static void plane(double y, String texture, int light) {
        ALL.add(new CradleArt.Element(new double[] {0, y, 0}, new double[] {16, y, 16}, texture, texture, "up", null));
        OUT.append("    {\"from\": [0, ").append(y).append(", 0], \"to\": [16, ").append(y).append(", 16], \"light_emission\": ").append(light)
                .append(", \"faces\": {\"up\": {\"texture\": \"#").append(texture).append("\"}}},\n");
    }

    private CoilArt() {}
}
