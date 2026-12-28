import dev.scultech.silt.FabricatorMenu;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

/** Everything of the SILT that is no suit: the nanobot fabricator, its drones, the icons and the background of its screen. Not part of the mod. Run with: bash tools/silt_art.sh */
public class SiltArt {
    static final String ASSETS = "src/main/resources/assets/scultech/";
    /** Outline, shade, body, light, shine: smooth slate, and what is awake in it. */
    static final int[] SLATE = {0x14181C, 0x262D33, 0x3A444C, 0x566069, 0x8995A0}, LIME = {0x2F4A08, 0x5E8F10, 0x8FD11E, 0xB8FF3C, 0xEEFFC4};
    static final String[] STATES = {"off", "idle", "on"};

    public static void main(String[] args) throws Exception {
        textures();
        models();
        SiltSuitArt.make();
        icons();
        screen();
    }

    // ---- textures of the machine

    /** Many small things, close together: no two neighbours the same, a few of them awake. */
    static BufferedImage swarm(int size, int seed, double awake) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            double value = ArtMaker.hash(x, y, seed), wide = ArtMaker.hash(x / 3, y / 3, seed + 1);
            int[] tones = ArtMaker.hash(x, y, seed + 2) < awake ? LIME : SLATE;
            image.setRGB(x, y, 0xFF000000 | tones[tones == LIME ? 2 + (int) (value * 1.99) : 1 + (int) (value * 1.6 + wide * 1.2)]);
        }
        return image;
    }

    private static void textures() throws Exception {
        ArtMaker.save(swarm(16, 311, 0.05), "block/nanobot_swarm");
        for (int state = 0; state < 3; state++) {
            int frames = state == 2 ? 8 : 1;
            BufferedImage lime = new BufferedImage(16, 16 * frames, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 16 * frames; y++) for (int x = 0; x < 16; x++) {
                double value = ArtMaker.hash(x / 2, y / 2, 320), d = Math.max(Math.abs(x - 7.5), Math.abs(y % 16 - 7.5));
                double wave = 0.5 + 0.5 * Math.cos((d / 8 - (y / 16) / (double) frames) * 2 * Math.PI); // awake it runs outwards, like the light of the conduits
                lime.setRGB(x, y, 0xFF000000 | LIME[state == 0 ? 0 : state == 1 ? 1 + (int) (value * 1.99) : 2 + (int) (wave * 2.5)]);
            }
            ArtMaker.save(lime, "block/nanobot_light_" + STATES[state]);
        }
        Files.writeString(Path.of(ASSETS + "textures/block/nanobot_light_on.png.mcmeta"), "{\n  \"animation\": {\"frametime\": 2, \"interpolate\": true}\n}\n");
        // Where one lies: soft dark pads between seams, so that it is a table for somebody and not a workbench.
        BufferedImage mould = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean seam = y % 5 == 0 || x == 7 || x == 8;
            boolean stud = y % 5 == 0 && (x == 4 || x == 11), light = y % 5 == 1 || x == 9, shade = y % 5 == 4 || x == 6;
            mould.setRGB(x, y, stud ? 0xFFCF7D4E : ArtMaker.pick(ArtMaker.DARK, seam ? 0.05 : light ? 0.95 : shade ? 0.4 : 0.62));
        }
        ArtMaker.save(mould, "block/nanobot_fabricator_mould");
        // For the grains in the air: one tile dark, one awake, in grey so that both can be tinted.
        BufferedImage grains = new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 32; x++) {
            int grey = x < 16 ? 150 + (int) (105 * ArtMaker.hash(x / 2, y / 2, 340)) : 215 + (int) (40 * ArtMaker.hash(x, y, 341));
            grains.setRGB(x, y, 0xFF000000 | grey << 16 | grey << 8 | grey);
        }
        ArtMaker.save(grains, "entity/silt/grains");
    }

    // ---- models. The head points north. Sizes in 1/16 block

    /** One block of the table without what is only at its end. */
    private static MachineModels.Model body(String state, boolean head) {
        MachineModels.Model m = new MachineModels.Model();
        m.cased = true;
        boolean on = !state.equals("off");
        double a = head ? 1 : 0, b = head ? 16 : 15; // the end of the machine is set back, the other end meets the other block
        m.box("dark", 0.2, 0, a, 15.8, 1, b).no(head ? "south" : "north");
        if (head) m.box("dark", 1, 0, 0.2, 15, 1, 1).no("south");
        else m.box("dark", 1, 0, 15, 15, 1, 15.8).no("north");
        m.box("iron", 1.6, 1, a + (head ? 0.4 : 0), 14.4, 6, b - (head ? 0 : 0.4)).no("down", head ? "south" : "north");
        // copper shoes at the corners, as under the pad
        m.both("copper", 0, 0.5, head ? 0 : 13, 3, 3.4, head ? 3 : 16);
        // the rim: dark, with a copper edge and a strip of light under it
        m.box("dark", 0.6, 6, a, 15.4, 8, b).no(head ? "south" : "north");
        m.both("copper", 0.3, 7.4, a - 0.3 * (head ? 1 : -1), 1.3, 8.7, head ? 16 : 15.3);
        for (double x : new double[] {1.2, 14.4}) m.box("nanobot_light_" + state, x, 4.9, head ? 4 : 0, x + 0.4, 5.5, head ? 16 : 12).no(head ? "south" : "north", x < 8 ? "east" : "west").glow(on);
        // ribs on the flanks
        for (double z : head ? new double[] {5, 10} : new double[] {4.6, 9.6}) m.both("dark", 0.9, 1, z, 1.6, 4.4, z + 1.8);
        if (head) {
            m.box("nanobot_fabricator_mould", 1.6, 8, 10, 14.4, 8.9, 16).no("down", "south");
            m.both("nanobot_fabricator_mould", 1.6, 8, 2.4, 4, 8.9, 10);
        } else {
            m.box("nanobot_fabricator_mould", 4, 8, 0, 12, 8.9, 14.8).no("down", "north");
            m.both("nanobot_fabricator_mould", 1.6, 8, 0, 4, 8.9, 5);
        }
        return m;
    }

    /** The light of the conduits, as on the other machines. */
    private static String lamp(String state) {
        return "flux_conduit_wire_" + List.of(STATES).indexOf(state);
    }

    private static MachineModels.Model foot(String state) {
        MachineModels.Model m = body(state, false);
        boolean on = !state.equals("off");
        // where the canisters stand, beside the legs
        for (double z : new double[] {6, 10.4}) {
            m.both("copper", 0.5, 8, z, 3.9, 9.4, z + 3.4);
            m.both("dark", 1.1, 8.9, z + 0.6, 3.3, 9.6, z + 2.8);
        }
        // the monitor at the end, and the lamp under it
        m.box("dark", 2.8, 1.4, 14.8, 13.2, 6.4, 15.6);
        m.box("gantry_monitor_" + state, 3.5, 2.6, 15.65, 12.5, 5.8, 15.65).only("south").uv(0, 0, 11, 4).glow(on);
        m.box(lamp(state), 6.5, 1.7, 15.4, 9.5, 2.2, 15.9).glow(on);
        return m;
    }

    private static MachineModels.Model head(String state) {
        MachineModels.Model m = body(state, true);
        boolean on = !state.equals("off");
        // the rail over the head, where the drones sit
        m.both("iron", 1.4, 5, 0.4, 3.4, 16.8, 1.8);
        m.both("copper", 1.1, 8.6, 0.2, 3.7, 9.6, 2);
        m.box("dark", 0.4, 16.6, 0, 15.6, 18.4, 2.2);
        m.box("copper", 0.2, 18.4, -0.2, 15.8, 19, 2.4);
        m.box(lamp(state), 1.4, 17.2, 2, 14.6, 17.7, 2.4).no("north").glow(on);
        // four places, each with a light that calls the drone home
        for (int i = 0; i < 4; i++) m.box("nanobot_light_" + state, slot(i) - 0.9, 18.8, 0.2, slot(i) + 0.9, 19.2, 2).no("down").glow(on);
        // cables down the back
        m.both("dark", 4.6, 2, -0.2, 5.6, 16.6, 1);
        m.box("dark", 6.4, 1, 0, 9.6, 4.4, 1.2);
        return m;
    }

    /** Middle of the place of a drone on the rail, across. The renderer has the same. */
    static double slot(int i) {
        return 2.3 + i * 3.8;
    }

    /** Its middle at 8 8 8, it looks north. Two arms with a claw in front, two fans at its sides. */
    private static MachineModels.Model drone() {
        MachineModels.Model m = new MachineModels.Model();
        m.particle = "gantry_dark";
        m.cased = true;
        m.box("dark", 7, 7.2, 6.6, 9, 8.8, 9.4);
        m.box("copper", 7.3, 8.8, 7.2, 8.7, 9.3, 9);
        m.box("nanobot_light_on", 7.4, 7.6, 6.3, 8.6, 8.4, 6.8).no("south").glow(true);
        for (double x : new double[] {6.2, 8.8}) {
            m.box("copper", x, 7.6, 7.2, x + 1, 8.4, 8.8);
            m.box("nanobot_light_on", x + 0.15, 7.35, 7.4, x + 0.85, 7.7, 8.6).no("up").glow(true);
        }
        for (double x : new double[] {7.1, 8.5}) m.box("steel", x, 6.5, 6.4, x + 0.4, 7.4, 6.8);
        return m;
    }

    /** Stands on y 0, its middle at 8 8. */
    private static MachineModels.Model canister() {
        MachineModels.Model m = new MachineModels.Model();
        m.particle = "gantry_dark";
        m.cased = true;
        m.box("dark", 6.9, 0, 6.9, 9.1, 0.8, 9.1);
        m.box("nanobot_swarm", 7.1, 0.8, 7.1, 8.9, 3.6, 8.9).no("up", "down");
        m.box("copper", 6.9, 3.6, 6.9, 9.1, 4.3, 9.1);
        m.box("nanobot_light_on", 7.5, 4.1, 7.5, 8.5, 4.6, 8.5).no("down").glow(true);
        return m;
    }

    private static void shifted(MachineModels.Model into, MachineModels.Model from, double x, double y, double z) {
        for (MachineModels.Part part : from) {
            double[] c = {part.from[0] + x, part.from[1] + y, part.from[2] + z, part.to[0] + x, part.to[1] + y, part.to[2] + z};
            MachineModels.Part copy = into.box(part.texture, c);
            copy.faces = part.faces;
            copy.other.putAll(part.other);
            copy.uv = part.uv;
            copy.light = part.light;
        }
    }

    private static void models() throws Exception {
        MachineModels.casing = new Casing("nanobot_casing");
        MachineModels.near = 0.03;
        StringBuilder states = new StringBuilder();
        String[] sides = {"north", "east", "south", "west"};
        for (int light = 0; light < 3; light++) {
            MachineModels.write("nanobot_fabricator_foot_" + STATES[light], foot(STATES[light]));
            MachineModels.write("nanobot_fabricator_head_" + STATES[light], head(STATES[light]));
            for (int side = 0; side < 4; side++) for (String part : new String[] {"foot", "head"}) {
                states.append(states.isEmpty() ? "" : ",\n").append("    \"facing=").append(sides[side]).append(",light=").append(light).append(",part=").append(part)
                        .append("\": {\"model\": \"scultech:block/nanobot_fabricator_").append(part).append('_').append(STATES[light]).append('"').append(side > 0 ? ", \"y\": " + side * 90 : "").append('}');
            }
        }
        Files.writeString(Path.of(ASSETS + "blockstates/nanobot_fabricator.json"), "{\n  \"variants\": {\n" + states + "\n  }\n}\n");
        MachineModels.write("nanobot_drone", drone());
        MachineModels.write("nanobot_canister", canister());

        // In the hand: all of it, the drones at home.
        MachineModels.Model whole = new MachineModels.Model();
        whole.cased = true;
        shifted(whole, foot("idle"), 0, 0, 8);
        shifted(whole, head("idle"), 0, 0, -8);
        for (int i = 0; i < 4; i++) shifted(whole, drone(), slot(i) - 8, 19.2 - 6.5, -8 + 1.1 - 8);
        MachineModels.write("nanobot_fabricator_whole", whole);
        MachineModels.casing.save();
        Files.writeString(Path.of(ASSETS + "models/block/nanobot_fabricator_item.json"), """
                {
                  "parent": "scultech:block/nanobot_fabricator_whole",
                  "display": {
                    "gui": {"rotation": [30, 225, 0], "translation": [0, -0.5, 0], "scale": [0.42, 0.42, 0.42]},
                    "ground": {"translation": [0, 2, 0], "scale": [0.2, 0.2, 0.2]},
                    "fixed": {"rotation": [0, 90, 0], "scale": [0.4, 0.4, 0.4]},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [0.27, 0.27, 0.27]},
                    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.28, 0.28, 0.28]},
                    "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [0.28, 0.28, 0.28]}
                  }
                }
                """);
        Files.writeString(Path.of(ASSETS + "items/nanobot_fabricator.json"), "{\n  \"model\": {\"type\": \"minecraft:model\", \"model\": \"scultech:block/nanobot_fabricator_item\"}\n}\n");
    }

    // ---- icons

    /** 1..5 slate, a..e copper, l m n o lime, others see {@link ComponentArt}. */
    private static BufferedImage icon(String... rows) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char c = rows[y].charAt(x);
            if (c == '.') continue;
            int slate = "12345".indexOf(c), lime = "klmno".indexOf(c), copper = "abcde".indexOf(c);
            image.setRGB(x, y, 0xFF000000 | (slate >= 0 ? SLATE[slate] : lime >= 0 ? LIME[lime] : ComponentArt.COPPER[copper]));
        }
        return image;
    }

    private static void icons() throws Exception {
        // A glass in a copper mount, and the swarm in it that will not lie still.
        ComponentArt.save(icon(
                "......1111......",
                ".....1nnnn1.....",
                "...aaaaaaaaaa...",
                "...aedddccbba...",
                "...aaaaaaaaaa...",
                "....15234231....",
                "....1532n321....",
                "....14324231....",
                "....153n2341....",
                "....12433241....",
                "....1542o231....",
                "....13n32421....",
                "...aaaaaaaaaa...",
                "...aedddccbba...",
                "...abcccbbbba...",
                "....aaaaaaaa...."), "nanobot_canister");
        // Grown, not cut: slate prisms with light in the joints.
        ComponentArt.save(icon(
                ".......11.......",
                "......1541......",
                "......1541......",
                "..11.155n31.....",
                ".154115on31.....",
                ".154415nm31.11..",
                ".15nm15443115n1.",
                "..15m1543n114n1.",
                "..154154no1541..",
                "...15154nn1531..",
                "...15n1443m431..",
                "...154n14no31...",
                "....154nnm31....",
                "....11444321....",
                "......12221.....",
                ".......111......"), "lattice_crystal");
        BufferedImage sheets = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        sheets.getGraphics().drawImage(ComponentArt.slab(5.8, 6.4, SLATE), 0, 0, null);
        sheets.getGraphics().drawImage(ComponentArt.slab(3, 6.4, LIME), 0, 0, null);
        sheets.getGraphics().drawImage(ComponentArt.slab(0.2, 6.4, SLATE), 0, 0, null);
        ComponentArt.save(sheets, "layered_wafer");
        // Pressed into one, with paths of light on its face.
        BufferedImage wafer = ComponentArt.slab(2.5, 6.4, SLATE, SLATE, LIME, SLATE);
        ComponentArt.overlay(wafer,
                "................",
                "................",
                "................",
                "................",
                ".......n........",
                ".....m..n.......",
                "......n..m......",
                "....n..O...n....",
                "...m..OnO.m.....",
                ".....n..O..n....",
                "......m..n......",
                ".......n........",
                "........m.......");
        ComponentArt.save(wafer, "nano_wafer");
        // A closed slate drop with one seam of light: what tells them what to be.
        ComponentArt.save(icon(
                "................",
                "......1111......",
                "....11544311....",
                "...1554443321...",
                "..155444n43221..",
                "..15444nn43321..",
                ".1544441nm33321.",
                ".1544441onm3321.",
                ".1444433noo1221.",
                ".1443333mnn1221.",
                "..14333332nm21..",
                "..1333322nn221..",
                "...13222n2221...",
                "....11222211....",
                "......1111......",
                "................"), "silt_core");
        // The whole suit, asleep: a small sleeping body of grains, with the forked seam.
        implant(
                "................",
                "......1111......",
                ".....154321.....",
                ".....14n321.....",
                "......1321......",
                "...11n5432n11...",
                "..154nn43nn321..",
                "..1431nnnn1221..",
                "..14213nm31221..",
                "..13n133321n21..",
                "...1.143321.1...",
                ".....143321.....",
                "..n..13n221..n..",
                "......1321......",
                "...n...11..n....",
                "................");
    }

    /** As built for the ghost in the table's screen, and in three greys that the item definition tints: bright slate, dark slate, lights. */
    private static void implant(String... rows) throws Exception {
        ArtMaker.save(icon(rows), "item/silt_implant"); // the item definition and its model are written by hand
        String[] parts = {"345", "12", "mno"}, names = {"_paint", "_trim", "_lamp"};
        int[][] greys = {{0x8C, 0xBF, 0xFF}, {0x80, 0xFF}, {0x80, 0xEB, 0xFF}};
        for (int part = 0; part < 3; part++) {
            BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int tone = parts[part].indexOf(rows[y].charAt(x));
                if (tone >= 0) image.setRGB(x, y, 0xFF000000 | greys[part][tone] * 0x010101);
            }
            ArtMaker.save(image, "item/silt_implant" + names[part]);
        }
    }

    // ---- the screen

    private static void screen() throws Exception {
        BufferedImage image = new BufferedImage(512, 256, BufferedImage.TYPE_INT_ARGB);
        int w = FabricatorMenu.WIDTH, h = FabricatorMenu.HEIGHT;
        ArtMaker.plate(image, w, h, FabricatorMenu.INVENTORY_Y - 7);
        ArtMaker.monitor(image, dev.scultech.gantry.GantryMenu.HOLO_X, dev.scultech.gantry.GantryMenu.HOLO_Y, dev.scultech.gantry.GantryMenu.HOLO_W, dev.scultech.gantry.GantryMenu.HOLO_H);
        ArtMaker.sunk(image, dev.scultech.gantry.GantryMenu.HOLO_X, dev.scultech.gantry.GantryMenu.HOLO_Y + dev.scultech.gantry.GantryMenu.HOLO_H + 5, dev.scultech.gantry.GantryMenu.HOLO_W, 8, 0x0B0D10); // energy
        ArtMaker.sunk(image, dev.scultech.gantry.GantryMenu.PANEL_X - 2, 37, dev.scultech.gantry.GantryMenu.PANEL_W + 4, h - 37 - 9, 0x20242A); // what the tabs show, down to the lower edge
        ArtMaker.slot(image, FabricatorMenu.IMPLANT_X, FabricatorMenu.IMPLANT_Y);
        for (int row = 0; row < 4; row++) for (int i = 0; i < 9; i++) ArtMaker.slot(image, FabricatorMenu.INVENTORY_X + i * 18, FabricatorMenu.INVENTORY_Y + row * 18 + (row == 3 ? 4 : 0));
        ArtMaker.save(image, "gui/container/fabricator");
        for (String[] each : new String[][] {{"silt_core", "core"}, {"nanobot_canister", "canister"}, {"cindersteel_plate", "plate"}, {"thruster", "thruster"}, {"silt_implant", "implant"}}) {
            ArtMaker.save(ArtMaker.outline(ImageIO.read(new File(ASSETS + "textures/item/" + each[0] + ".png"))), "gui/sprites/container/fabricator/ghost_" + each[1]);
        }
    }
}
