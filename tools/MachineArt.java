import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Conduit, plate, servo and the screens. The models of the machines are in MachineModels. Run with: bash tools/machine_art.sh */
public final class MachineArt {
    private static final String ASSETS = "src/main/resources/assets/scultech/";

    public static void main(String[] args) throws Exception {
        MachineModels.make();
        for (String name : new String[] {"thermal_dynamo", "die_press", "laser_focuser", "core_drill"}) blockstate(name);
        item("thermal_dynamo", "block/thermal_dynamo", "block/thermal_dynamo_wheel");
        item("die_press", "block/die_press", "block/die_press_ram_up");
        item("laser_focuser", "block/laser_focuser");
        item("core_drill", "block/core_drill", "block/core_drill_bit");
        conduit();
        items();
        screens();
    }

    static void blockstate(String name) throws Exception {
        StringBuilder json = new StringBuilder("{\n  \"variants\": {\n");
        String[] sides = {"north", "east", "south", "west"};
        for (int i = 0; i < 8; i++) {
            json.append("    \"facing=").append(sides[i % 4]).append(",lit=").append(i > 3).append("\": {\"model\": \"scultech:block/").append(name).append(i > 3 ? "_on" : "")
                    .append("\"").append(i % 4 > 0 ? ", \"y\": " + i % 4 * 90 : "").append("}").append(i < 7 ? ",\n" : "\n");
        }
        MachineKit.write(ASSETS + "blockstates/" + name + ".json", json + "  }\n}\n");
    }

    static void item(String name, String... models) throws Exception {
        StringBuilder json = new StringBuilder();
        for (String model : models) json.append(json.isEmpty() ? "" : ",\n    ").append("{\"type\": \"minecraft:model\", \"model\": \"scultech:").append(model).append("\"}");
        MachineKit.write(ASSETS + "items/" + name + ".json", models.length == 1 ? "{\n  \"model\": " + json + "\n}\n"
                : "{\n  \"model\": {\"type\": \"minecraft:composite\", \"models\": [\n    " + json + "\n  ]}\n}\n");
    }

    // ---- flux conduit ----

    static final String[] SIDES = {"down", "up", "north", "south", "west", "east"};

    private static void conduit() throws Exception {
        // The light in the casing (which is in PipeArt): dark, or beads of light that run out from the middle of every block.
        int frames = 8;
        for (int flow = 0; flow < 3; flow++) {
            BufferedImage wire = new BufferedImage(16, flow == 0 ? 16 : 16 * frames, BufferedImage.TYPE_INT_ARGB);
            int[] glow = {0x8A3E0C, 0xC86414, 0xF08A1E, 0xFFB23E, 0xFFE08A, 0xFFF6D0};
            for (int y = 0; y < wire.getHeight(); y++) {
                for (int x = 0; x < 16; x++) {
                    double d = Math.max(Math.abs(x - 7.5), Math.abs(y % 16 - 7.5));
                    double wave = 0.5 + 0.5 * Math.cos((d / 8 - (y / 16) / (double) frames) * 2 * Math.PI);
                    int rgb = flow == 0 ? (x + y) % 3 == 0 ? 0x3A2A24 : 0x2A1D19 : glow[(int) Math.clamp(flow == 1 ? wave * 3.4 : 1.6 + wave * 4.2, 0, 5)];
                    wire.setRGB(x, y, 0xFF000000 | rgb);
                }
            }
            save(wire, "block/flux_conduit_wire_" + flow);
            if (flow > 0) MachineKit.write(ASSETS + "textures/block/flux_conduit_wire_" + flow + ".png.mcmeta",
                    "{\n  \"animation\": {\"frametime\": " + (flow == 1 ? 4 : 2) + ", \"interpolate\": true}\n}\n");
        }
    }

    /** True unless exactly two opposite sides are connected: those are drawn as one long tube. */
    static String nodeCondition() {
        StringBuilder or = new StringBuilder("{\"OR\": [");
        for (int a = 0; a < 6; a++) {
            for (int b = a + 1; b < 6; b++) if (a / 2 != b / 2) or.append("{\"").append(SIDES[a]).append("\": \"true\", \"").append(SIDES[b]).append("\": \"true\"}, ");
        }
        // or on every axis one side that is not connected
        for (int bits = 0; bits < 8; bits++) {
            or.append("{");
            for (int pair = 0; pair < 3; pair++) or.append(pair > 0 ? ", " : "").append("\"").append(SIDES[pair * 2 + (bits >> pair & 1)]).append("\": \"false\"");
            or.append(bits < 7 ? "}, " : "}");
        }
        return or + "]}";
    }

    static String exactly(String a, String b) {
        StringBuilder json = new StringBuilder();
        for (String side : SIDES) json.append(", \"").append(side).append("\": \"").append(side.equals(a) || side.equals(b)).append("\"");
        return json.toString();
    }

    /** Without uv: the game then takes the part of the texture that lies at the same place as the face. */
    static String box(String texture, double x0, double y0, double z0, double x1, double y1, double z1, String without) {
        StringBuilder json = new StringBuilder("    {\"from\": [" + x0 + ", " + y0 + ", " + z0 + "], \"to\": [" + x1 + ", " + y1 + ", " + z1 + "], \"faces\": {");
        boolean any = false;
        for (String side : SIDES) {
            if (without.contains(side)) continue;
            json.append(any ? ", " : "").append("\"").append(side).append("\": {\"texture\": \"").append(texture).append("\"}");
            any = true;
        }
        return json + "}}";
    }

    // ---- plate and servo ----

    private static void items() throws Exception {
        BufferedImage plate = ComponentArt.slab(3.5, 6.4, ComponentArt.IRON, ComponentArt.IRON);
        for (int[] hole : new int[][] {{7, 6}, {12, 8}, {3, 8}, {8, 10}}) plate.setRGB(hole[0], hole[1], 0xFF23272D);
        flat(plate, "item/iron_plate");
        // a horn on its hub, the motor in a copper shell with an ear on each side, a lamp
        flat(ComponentArt.image(
                "................",
                "..1111111111....",
                ".155555544321...",
                ".133333333221...",
                "..111115431.....",
                ".....1543211....",
                "..aaaeeddccbaa..",
                ".aeeeeddddddcba.",
                ".abbbbbbbbbbbba.",
                "1154444443333211",
                "154W444443332211",
                "113A333333222111",
                "..133333322221..",
                "..aeedddddccba..",
                "..abbbbbbbbbba..",
                "...aaaaaaaaaa..."), "item/servo");
    }

    private static void flat(BufferedImage image, String name) throws Exception {
        save(image, name);
        String id = name.substring(5);
        MachineKit.write(ASSETS + "models/item/" + id + ".json", "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\"layer0\": \"scultech:" + name + "\"}\n}\n");
        item(id, "item/" + id);
    }

    // ---- screens ----

    private static void screens() throws Exception {
        MachinePanel p = new MachinePanel(176, 176);
        p.workspace(7, 17, 162, 66);
        p.gauge(13, 23, 10, 54);                 // heat
        p.framedSlot(48, 55);
        p.playerSlots(8, 94);
        p.gauge(152, 23, 12, 54);                // energy
        p.sunken(74, 22, 72, 23, 0x0C0E11);      // output
        flame(p, 49, 35, false);
        flame(p, 176, 0, true);
        for (int i = 0; i < 4; i++) p.sunken(74 + i * 18, 60, 18, 18, 0x14171B); // the four kinds of cooling
        energyFill(p, 176, 16, 10, 52);
        heatFill(p, 188, 16, 8, 52);
        p.save("gui/container/thermal_dynamo");

        p = new MachinePanel(176, 176);
        p.workspace(7, 17, 162, 66);
        p.framedSlot(48, 41);
        p.framedSlot(116, 41);
        p.playerSlots(8, 94);
        p.gauge(152, 23, 12, 54);
        // a little press between the slots, its ram is drawn by the screen
        p.sunken(72, 24, 36, 44, 0x0C0E11);
        p.fill(74, 26, 32, 5, MachinePanel.IRON[5]);
        p.fill(74, 26, 32, 1, MachinePanel.IRON[8]);
        p.fill(74, 30, 32, 1, MachinePanel.IRON[2]);
        for (int x : new int[] {75, 102}) {
            p.fill(x, 31, 3, 28, MachinePanel.IRON[4]);
            p.fill(x, 31, 1, 28, MachinePanel.IRON[6]);
        }
        p.fill(74, 59, 32, 7, MachinePanel.IRON[4]);
        p.fill(74, 59, 32, 1, MachinePanel.IRON[7]);
        p.fill(81, 57, 18, 2, MachinePanel.COPPER[3]);
        p.fill(81, 57, 18, 1, MachinePanel.COPPER[5]);
        for (int i = 0; i < 2; i++) { // arrows
            int x = i == 0 ? 68 : 109;
            for (int k = 0; k < 3; k++) p.fill(x + k - (i == 0 ? 1 : 0), 47 + k, 1, 5 - 2 * k, MachinePanel.COPPER[4]);
        }
        energyFill(p, 176, 16, 10, 52);
        // the ram, 22 x 9
        p.fill(200, 0, 22, 9, MachinePanel.IRON[6]);
        p.fill(200, 0, 22, 1, MachinePanel.IRON[8]);
        p.fill(200, 5, 22, 1, MachinePanel.IRON[2]);
        p.fill(202, 6, 18, 3, 0xB9C3C9);
        p.fill(202, 8, 18, 1, 0x7C8893);
        for (int x : new int[] {200, 201, 220, 221}) for (int y = 6; y < 9; y++) p.image.setRGB(x, y, 0);
        p.save("gui/container/die_press");
        focuserScreen();
        drillScreen();
    }

    /** The colours of the cutter's beam, from its edge to its core. */
    private static final int[] BEAM = {0x3A1F6E, 0x6A3FC0, 0xB388FF, 0xFFFFFF};

    private static void focuserScreen() throws Exception {
        MachinePanel p = new MachinePanel(176, 176);
        p.workspace(7, 17, 162, 66);
        for (int i = 0; i < 3; i++) p.slot(26, 23 + i * 18);
        p.framedSlot(116, 41);
        p.playerSlots(8, 94);
        p.gauge(152, 23, 12, 54);
        energyFill(p, 176, 16, 10, 52);
        for (int k = 0; k < 3; k++) for (int x : new int[] {45, 108}) p.fill(x + k, 47 + k, 1, 5 - 2 * k, MachinePanel.COPPER[4]);
        // the chamber, 56 x 44 inside, its middle at 77, 43
        p.sunken(48, 20, 58, 46, 0x0C0E11);
        for (int x : new int[] {49, 101}) {
            p.fill(x, 21, 4, 44, MachinePanel.IRON[4]);
            p.fill(x, 21, 1, 44, MachinePanel.IRON[6]);
        }
        p.fill(68, 61, 18, 4, MachinePanel.IRON[5]);
        p.fill(68, 61, 18, 1, MachinePanel.COPPER[5]);
        p.fill(74, 58, 6, 3, MachinePanel.IRON[7]);
        double[] ways = {30, 150, 210, 330, 90};
        for (double way : ways) {
            double dx = Math.cos(Math.toRadians(way)), dy = Math.sin(Math.toRadians(way));
            if (way != 90) for (int y = 20; y < 66; y++) for (int x = 49; x < 105; x++) {
                double along = (x + 0.5 - 77) * dx + (y + 0.5 - 43) * dy, off = Math.abs((x + 0.5 - 77) * dy - (y + 0.5 - 43) * dx);
                if (along > 16 && along < 28 && off < (along < 19 ? 2 : along < 21.5 ? 4.2 : 3.4))
                    p.set(x, y, along < 19 ? MachinePanel.IRON[8] : along < 21.5 ? MachinePanel.COPPER[off < 2 ? 5 : 3] : MachinePanel.IRON[off < 1.5 ? 6 : 4]);
            }
            // the beams, at 0, 180 and 60, 180: two pictures that take turns
            for (int frame = 0; frame < 2; frame++) for (int y = 20; y < 66; y++) for (int x = 48; x < 106; x++) {
                double along = (x + 0.5 - 77) * dx + (y + 0.5 - 43) * dy, off = Math.abs((x + 0.5 - 77) * dy - (y + 0.5 - 43) * dx);
                if (along < 0 || along > (way == 90 ? 15 : 16) || off > 1.6) continue;
                boolean notch = Math.floorMod((int) along + frame * 3, 6) < 2;
                int colour = off < 0.75 ? 3 : notch ? 2 : 1, at = frame * 60 + x - 48;
                if ((p.image.getRGB(at, 160 + y) & 0xFF) < (BEAM[colour] & 0xFF) || p.image.getRGB(at, 160 + y) == 0) p.set(at, 160 + y, BEAM[colour]);
            }
        }
        // the star core in five sizes, 15 x 15 each, from 130, 180 on
        for (int size = 0; size < 5; size++) for (int y = -7; y <= 7; y++) for (int x = -7; x <= 7; x++) {
            double r = 3 + size, away = Math.abs(x) + Math.abs(y) + 0.9 * Math.min(Math.abs(x), Math.abs(y));
            if (away > r) continue;
            p.set(130 + size * 16 + 7 + x, 187 + y, away > r - 1 ? BEAM[1] : away > r * 0.65 ? BEAM[2] : away > r * 0.4 ? 0xF3E4FF : 0xFFF1C0);
        }
        p.save("gui/container/laser_focuser");
    }

    private static void drillScreen() throws Exception {
        MachinePanel p = new MachinePanel(176, 176);
        p.workspace(7, 17, 162, 66);
        for (int i = 0; i < 9; i++) p.slot(88 + i % 3 * 18, 23 + i / 3 * 18);
        p.playerSlots(8, 94);
        p.gauge(152, 23, 12, 54);
        energyFill(p, 176, 16, 10, 52);
        // the shaft, and the rock below
        p.sunken(12, 20, 66, 46, 0x0C0E11);
        for (int x : new int[] {14, 72}) {
            p.fill(x, 21, 4, 44, MachinePanel.IRON[4]);
            p.fill(x, 21, 1, 44, MachinePanel.IRON[6]);
        }
        p.fill(13, 21, 64, 5, MachinePanel.IRON[5]);
        p.fill(13, 21, 64, 1, MachinePanel.IRON[8]);
        p.fill(13, 25, 64, 1, MachinePanel.IRON[2]);
        for (int x = 13; x < 77; x++) {
            int top = 55 + (int) (MachinePanel.hash(x / 3, 1, 81) * 3) + (Math.abs(x - 45) < 8 ? 2 : 0);
            for (int y = top; y < 65; y++) {
                double n = MachinePanel.hash(x / 3, y / 2, 82);
                p.set(x, y, n > 0.93 ? MachinePanel.COPPER[4] : y == top ? 0x5C6067 : n > 0.6 ? 0x44484F : n > 0.25 ? 0x383C43 : 0x2A2D33);
            }
        }
        // the drill in four turns, 34 x 28 each, from 0, 180 on: its thread climbs
        for (int frame = 0; frame < 4; frame++) for (int y = 0; y < 28; y++) {
            double half = y < 4 ? 8 : 1 + (27 - y) * 0.62;
            for (int x = 0; x < 34; x++) {
                double at = (x + 0.5 - 17) / half;
                if (Math.abs(at) >= 1) continue;
                double thread = Math.asin(at) / Math.PI + y / 9.0 + frame / 4.0, bright = 0.62 - at * 0.38;
                boolean groove = thread - Math.floor(thread) < 0.36;
                int[] steel = {0x3E4650, 0x5C6671, 0x7C8893, 0x9AA6AF, 0xB9C3C9, 0xDCE3E6};
                p.set(frame * 36 + x, 180 + y, y < 4 ? MachinePanel.COPPER[Math.clamp((int) (bright * 6), 0, 5)] : groove ? MachinePanel.IRON[bright > 0.6 ? 5 : 3] : steel[Math.clamp((int) (bright * 6), 0, 5)]);
            }
        }
        p.save("gui/container/core_drill");
    }

    /** 14 x 14. */
    private static void flame(MachinePanel p, int x, int y, boolean on) {
        String[] rows = {
                "......1.......", "......11......", ".....121......", ".....122..1...", "..1..1221.1...", "..11.12221....", ".121.122221.1.",
                ".1221223221121", "12222233322221", "12232333332221", "12233334333221", ".122334443321.", "..1223444321..", "...11222211..."};
        for (int j = 0; j < 14; j++) {
            for (int i = 0; i < 14; i++) {
                int c = rows[j].charAt(i) - '0';
                if (c > 0) p.set(x + i, y + j, on ? MachinePanel.AMBER[c + 1] : c == 1 ? 0x2B3037 : 0x24282E);
            }
        }
    }

    private static void energyFill(MachinePanel p, int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) p.set(x + i, y + j, MachinePanel.AMBER[j % 4 == 3 ? 2 : i < 2 ? 5 : i > w - 3 ? 3 : 4]);
        }
    }

    private static void heatFill(MachinePanel p, int x, int y, int w, int h) {
        int[] c = {0xFFE08A, 0xFFB23E, 0xF08A1E, 0xD85A1A, 0xA83A1C, 0x6E2A24, 0x40303C, 0x2C3A50};
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) p.set(x + i, y + j, c[Math.clamp((j * 8 + (i * 3 + j) % 5) / h, 0, 7)]);
    }

    static void save(BufferedImage image, String name) throws Exception {
        File file = new File(ASSETS + "textures/" + name + ".png");
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file);
    }
}
