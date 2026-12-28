import java.awt.image.BufferedImage;

/** Symbiote Generator and ichor crystallarium: bone and sculk like the cradle, copper where energy is. Run with: bash tools/sculk_machine_art.sh */
public final class SculkMachineArt {
    /** Height of the wheel's axle and its radius. The renderer turns it around the axle. */
    static final double AXLE = 8.75, WHEEL = 5.7;
    private static final String BONE = "incubation_cradle_bone", RIM = "incubation_cradle_rim", FLESH = "incubation_cradle_flesh", COPPER = "gantry_copper", WIRE = "sculk_coil_wire";
    private static final String INLET = "sculk_machine_inlet", TREAD = "sculk_machine_tread";

    public static void main(String[] args) throws Exception {
        textures();
        for (boolean on : new boolean[] {false, true}) {
            MachineModels.write("symbiote_generator" + (on ? "_on" : ""), generator(on));
            MachineModels.write("ichor_geode" + (on ? "_on" : ""), geode(on));
        }
        MachineModels.Model wheel = wheel(), together = generator(true);
        MachineModels.write("symbiote_generator_wheel", wheel);
        together.addAll(wheel);
        MachineModels.noFlicker("generator with its wheel", together);
        MachineArt.blockstate("symbiote_generator");
        MachineArt.blockstate("ichor_geode");
        MachineArt.item("symbiote_generator", "block/symbiote_generator", "block/symbiote_generator_wheel");
        MachineArt.item("ichor_geode", "block/ichor_geode");
        generatorScreen();
        geodeScreen();
    }

    // ---- models, the front looks north

    private static MachineModels.Model model() {
        MachineModels.Model m = new MachineModels.Model();
        m.particle = BONE;
        return m;
    }

    /** An opening in the middle of one side: a square of bone, and ichor that shines deep in it. */
    private static void inlet(MachineModels.Model m, String side) {
        double[][] parts = {{5, 5, 0, 11, 6.2, 1.4}, {5, 9.8, 0, 11, 11, 1.4}, {5, 6.2, 0, 6.2, 9.8, 1.4}, {9.8, 6.2, 0, 11, 9.8, 1.4}, {6.1, 6.1, 0.7, 9.9, 9.9, 1.3}};
        for (int i = 0; i < parts.length; i++) {
            double[] p = parts[i];
            double[] c = switch (side) {
                case "west" -> new double[] {p[2], p[1], p[0], p[5], p[4], p[3]};
                case "east" -> new double[] {16 - p[5], p[1], p[0], 16 - p[2], p[4], p[3]};
                case "south" -> new double[] {p[0], p[1], 16 - p[5], p[3], p[4], 16 - p[2]};
                default -> new double[] {p[0], 16 - p[5], p[1], p[3], 16 - p[2], p[4]};
            };
            m.box(i < 4 ? RIM : INLET, c).glow(i == 4);
        }
    }

    private static MachineModels.Model generator(boolean on) {
        String veins = "sculk_machine_veins_" + (on ? "on" : "off"), port = "sculk_machine_port_" + (on ? "on" : "off");
        MachineModels.Model m = model();
        m.box(FLESH, 1, 0.2, 1, 15, 2.4, 14.8);
        m.both(BONE, 0, 0, 0, 3.2, 2, 3.2);
        m.both(BONE, 0, 0, 12.6, 3.2, 3, 15.6);
        m.box(RIM, 3.2, 0.5, 0.4, 12.8, 1.9, 1.4);
        // A rib around the open front of the wheel, in five pieces.
        for (int i = -2; i <= 2; i++) {
            double less = Math.abs(i) % 2 * 0.12;
            m.box(i % 2 == 0 ? BONE : RIM, 5.3, AXLE + 6.1, 0.9 + less, 10.7, AXLE + 7.2, 2.5 - less).turn("z", i * 45, 8, AXLE, 8);
        }
        m.both(BONE, 0.9, 2, 0.8, 2.1, 6.5, 2.6);
        // Behind the wheel: skin, held by bone.
        m.box(veins, 1.6, 2.4, 12, 14.4, 14.2, 14.9).glow(on);
        m.both(BONE, 0.5, 3, 11.8, 2.4, 13.4, 15.1);
        m.box(RIM, 2.2, 13.2, 11.6, 13.8, 15.4, 15.2);
        // Inlets for ichor left, right and above, each on a bone from front to back.
        inlet(m, "west");
        inlet(m, "east");
        inlet(m, "up");
        m.both(BONE, 0.7, 7.4, 2.4, 1.5, 8.6, 5.2);
        m.both(BONE, 0.7, 7.4, 10.8, 1.5, 8.6, 12);
        m.box(BONE, 7.4, 14.9, 2.3, 8.6, 15.7, 5.2);
        m.box(BONE, 7.4, 14.9, 10.8, 8.6, 15.7, 11.8);
        // The one socket for energy: copper, amber light, windings on both sides.
        m.box(COPPER, 3.6, 11, 14.7, 12.4, 12.4, 16);
        m.box(COPPER, 3.6, 3.6, 14.7, 12.4, 5, 16);
        m.both(COPPER, 3.6, 5, 14.7, 5, 11, 16);
        m.box(port, 4.9, 4.9, 14.8, 11.1, 11.1, 15.3).only("south").glow(true);
        m.both(WIRE, 2.2, 6, 14.6, 3.7, 10, 15.6);
        return m;
    }

    private static MachineModels.Model wheel() {
        MachineModels.Model m = model();
        double half = WHEEL * Math.tan(Math.PI / 12);
        for (int i = 0; i < 12; i++) {
            double less = i % 2 * 0.12;
            int turn = i * 30;
            m.box(i % 2 == 0 ? RIM : BONE, 8 - half, AXLE + 4.8, 3 + less, 8 + half, AXLE + WHEEL, 4.2 - less).turn("z", turn, 8, AXLE, 8);
            m.box(i % 2 == 0 ? RIM : BONE, 8 - half, AXLE + 4.8, 10 + less, 8 + half, AXLE + WHEEL, 11.2 - less).turn("z", turn, 8, AXLE, 8);
            m.box(i % 3 == 0 ? COPPER : TREAD, 7, AXLE + 5, 4, 9, AXLE + 5.5, 10.2).turn("z", turn, 8, AXLE, 8);
            if (i % 3 == 0) m.box(COPPER, 7.3, AXLE + 4.6, 2.75, 8.7, AXLE + 5.85, 4.4).turn("z", turn, 8, AXLE, 8);
        }
        for (int i = 0; i < 3; i++) m.box(COPPER, 7.5, AXLE - 4.9, 10.3 + i * 0.1, 8.5, AXLE + 4.9, 10.9 - i * 0.1).turn("z", 15 + i * 60, 8, AXLE, 8);
        m.box(COPPER, 6.6, AXLE - 1.4, 9.9, 9.4, AXLE + 1.4, 11.3);
        m.box(RIM, 7.2, AXLE - 0.8, 9.5, 8.8, AXLE + 0.8, 12.4);
        return m;
    }

    private static MachineModels.Model geode(boolean on) {
        String veins = "sculk_machine_veins_" + (on ? "on" : "off");
        MachineModels.Model m = model();
        m.box(FLESH, 1.4, 0.2, 1.4, 14.6, 3, 14.6);
        // The basin.
        m.box(veins, 1.2, 1, 1.2, 14.8, 5.4, 3).glow(on);
        m.box(veins, 1.2, 1, 13, 14.8, 6.8, 14.8).glow(on);
        m.both(veins, 1.2, 1, 3, 3, 6.8, 13);
        m.box(RIM, 0.8, 5, 0.8, 15.2, 6, 3.2);
        m.box(RIM, 0.8, 6.4, 12.8, 15.2, 7.6, 15.2);
        m.both(RIM, 0.8, 6.4, 3.2, 3.2, 7.6, 12.8);
        // Teeth along the front.
        for (int i = 0; i < 4; i++) m.box(BONE, 3.9 + i * 2.3, i % 3 == 0 ? 2.6 : 1.6, 0.5, 5.2 + i * 2.3, 5.7, 1.5);
        // Four claws that bend inwards, the ones behind longer.
        for (boolean back : new boolean[] {false, true}) {
            claw(m, back, BONE, 0, 0, 2.8, back ? 8.4 : 7);
            claw(m, back, RIM, 0.5, back ? 8 : 6.6, 2.9, back ? 11 : 9);
            claw(m, back, BONE, 1, back ? 10.6 : 8.6, 3.3, back ? 13.2 : 10.8);
            claw(m, back, RIM, 1.7, back ? 12.8 : 10.4, 3.8, back ? 14.8 : 12);
            if (back) claw(m, true, BONE, 2.6, 14.4, 4.3, 15.8);
        }
        // Sculk that creeps over the rim.
        m.box(FLESH, 3.4, 6.9, 12.5, 5.6, 8, 15.4);
        m.box(FLESH, 10.7, 5.4, 0.6, 12.4, 6.3, 3.4);
        m.box(FLESH, 0.6, 7, 11.2, 3.4, 7.9, 12.9);
        m.box(FLESH, 12.6, 7, 3, 15.4, 7.9, 4.8);
        // Where the crystals sit.
        m.box(FLESH, 4.6, 3, 4.6, 11.4, 4.6, 11.4);
        m.box(FLESH, 5.8, 4.6, 5.8, 10.2, 5.8, 10.2);
        inlet(m, "west");
        inlet(m, "east");
        inlet(m, "south");
        return m;
    }

    private static void claw(MachineModels.Model m, boolean back, String texture, double in, double y0, double to, double y1) {
        if (back) m.both(texture, in, y0, 16 - to, to, y1, 16 - in);
        else m.both(texture, in, y0, in, to, y1, to);
    }

    // ---- textures

    private static int solid(int rgb) {
        return 0xFF000000 | rgb;
    }

    private static void textures() throws Exception {
        // A throat: skin folds around ichor. Only the middle is seen.
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            double r = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
            return solid(r > 2 ? 0x0F5F6B : r > 1 ? 0x1C9DAA : 0x7DF3FA);
        }), "block/" + INLET);
        // Copper with grooves for the feet, and a thread of sculk.
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            if (CradleArt.hash(x, y / 2, 201) > 0.8) return solid(0x1A7885);
            int[] c = CradleArt.FLESH;
            return y % 3 == 0 ? solid(0x1C9DAA) : CradleArt.pick(c, 0.45 + 0.5 * CradleArt.noise(x, y, 4, 202));
        }), "block/" + TREAD);
        int[] amber = {0x6E1E08, 0xB23A0C, 0xD96F12, 0xF08A1E, 0xFFB23E, 0xFFE08A};
        for (boolean on : new boolean[] {false, true}) {
            String state = on ? "_on" : "_off";
            // Skin with a net of veins.
            CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
                // Three threads that wind upwards, with short branches.
                for (int i = 0; i < 3; i++) {
                    int at = 2 + i * 5 + (int) Math.round(1.6 * Math.sin(y * 0.55 + i * 2.1)), off = x - at;
                    if (off == 0) return solid(on ? y % 4 == 0 ? 0xD9FEFF : 0x4FE6F0 : y % 4 == 0 ? 0x1A7885 : 0x13606C);
                    if (Math.abs(off) == 1 && (y + i * 2) % 5 == 0 || off == 2 && (y + i * 2) % 10 == 0) return solid(on ? 0x1C9DAA : 0x0F4C58);
                }
                return solid(CoilArt.flesh(x, y, 213));
            }), "block/sculk_machine_veins" + state);
            // Square rings of amber around a bright contact.
            CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
                double r = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
                return solid(r > 2.6 ? 0x2A1208 : amber[(r > 1.6 ? 2 : r > 0.6 ? 0 : 4) + (on ? 1 : 0)]);
            }), "block/sculk_machine_port" + state);
        }
        // White: the renderer gives it the colour of what grows. Bright edges, a line of light, darker towards the root.
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            double v = 0.92 + (CradleArt.noise(x, y, 4, 221) - 0.5) * 0.3 - y * 0.012;
            if ((x + y) % 7 == 0) v += 0.2;
            if (x % 4 == 0) v += 0.12;
            int g = (int) (255 * Math.clamp(Math.round(v * 8) / 8.0, 0.3, 1));
            return solid(g << 16 | g << 8 | g);
        }), "entity/geode_crystal");
    }

    // ---- screens: 176 x 176, same places as in the menus and screens. Moving parts from x = 176 on

    private static BufferedImage panel() {
        int w = 176, h = 176;
        BufferedImage back = CradleArt.image(256, 256);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            double d = CradleGuiArt.edge(x, y, w, h);
            if (d < 0) continue;
            boolean light = x + y < w;
            back.setRGB(x, y, d < 1 ? 0xFF2A251B : d < 4 ? CradleGuiArt.bone(x, y, d < 2 ? light ? 0.92 : 0.5 : light ? 0.6 : 0.5) : d < 5 ? 0xFF030607 : CradleGuiArt.flesh(x, y, 0.42));
        }
        for (int row = 0; row < 4; row++) for (int column = 0; column < 9; column++) NodeScreenArt.cell(back, 8 + column * 18, 94 + row * 18 + (row == 3 ? 4 : 0));
        return back;
    }

    /** Empty, with marks at every quarter; full lies at x = u of the same picture. */
    private static void tube(BufferedImage image, int x0, int y0, int u, int[] colours) {
        int w = 10, h = 52;
        CradleGuiArt.hole(image, x0, y0, w, h, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : y % 13 == 0 && x > 6 ? 0xFF7E735A : 0xFF060B0E);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            double v = 0.55 + (CradleArt.noise(x, y, 4, 231) - 0.5) * 0.6 + (x < 3 ? 0.2 : x > 7 ? -0.25 : 0);
            image.setRGB(u + x, 16 + y, CradleArt.pick(colours, v));
        }
    }

    private static final int[] ICHOR = {0x0F5F6B, 0x127B88, 0x1C9DAA, 0x29DFEB, 0x7DF3FA}, AMBER = {0x8F3A0A, 0xD96F12, 0xF08A1E, 0xFFB23E, 0xFFE08A};

    private static void generatorScreen() throws Exception {
        BufferedImage image = panel();
        tube(image, 14, 24, 188, ICHOR);
        tube(image, 153, 24, 176, AMBER);
        CradleGuiArt.hole(image, 32, 25, 48, 48, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : 0xFF000000 | CradleArt.mix(0xFF0D2228, 0xFF070D11, Math.clamp(Math.hypot(x - 24, y - 24) / 26, 0, 1)));
        // The wheel around the slot, four pictures from one rung to the next.
        for (int frame = 0; frame < 4; frame++) for (int y = 0; y < 40; y++) for (int x = 0; x < 40; x++) {
            double r = Math.hypot(x - 19.5, y - 19.5), a = Math.atan2(y - 19.5, x - 19.5) / (2 * Math.PI) * 12 + frame / 4.0;
            if (r > 19.8 || r < 13.2) continue;
            double part = a - Math.floor(a);
            boolean rung = part < 0.3;
            int argb = r > 19 || r < 14 ? 0xFF2A251B : r > 16.4 ? CradleGuiArt.bone(x, y, x + y < 39 ? 0.8 : 0.5) : rung ? solid(CoilArt.COPPER[x + y < 39 ? 4 : 3]) : 0;
            if (rung && r > 16.4 && r <= 19) argb = CradleGuiArt.bone(x, y, 0.3);
            image.setRGB(176 + frame % 2 * 40 + x, 72 + frame / 2 * 40 + y, argb);
        }
        NodeScreenArt.cell(image, 48, 41);
        CradleArt.save(image, "gui/container/symbiote_generator");
    }

    private static void geodeScreen() throws Exception {
        BufferedImage image = panel();
        tube(image, 153, 24, 176, ICHOR);
        CradleGuiArt.hole(image, 11, 21, 135, 56, (x, y) -> x == 0 || y == 0 ? 0xFF020405 : 0xFF000000 | CradleArt.mix(0xFF070D11, 0xFF0B161B, CradleArt.noise(x, y, 8, 176)));
        // Claws around the gem and the copies.
        for (int left : new int[] {20, 112}) for (int[] c : new int[][] {{0, 0}, {1, 0}, {0, 1}, {1, 1}}) for (int i = 0; i < 7; i++) for (int j = 0; j < 7; j++) {
            if (i > 2 && j > 2 || i + j > 7) continue;
            int x = c[0] == 0 ? left + i : left + 23 - i, y = c[1] == 0 ? 37 + j : 60 - j;
            image.setRGB(x, y, i == 0 && j == 0 ? 0xFF2A251B : CradleGuiArt.bone(x, y, i == 0 || j == 0 ? 0.85 : 0.5));
        }
        NodeScreenArt.cell(image, 24, 41);
        NodeScreenArt.cell(image, 116, 41);
        CradleGuiArt.hole(image, 50, 47, 56, 4, (x, y) -> 0xFF060B0E);
        for (int y = 0; y < 4; y++) for (int x = 0; x < 56; x++) image.setRGB(176 + x, 72 + y, solid(ICHOR[y == 0 ? 4 : y == 3 ? 1 : 3]));
        CradleArt.save(image, "gui/container/ichor_geode");
    }

    private SculkMachineArt() {}
}
