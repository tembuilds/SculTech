import dev.scultech.fusion.HeartMenu;
import dev.scultech.gantry.GantryMenu;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

/** The fusion chamber: metal where the tech grows, bone and flesh where the sculk does, and both in the blocks between. Not part of the mod. Run with: bash tools/chamber_art.sh */
public class ChamberArt {
    private static final String ASSETS = "src/main/resources/assets/scultech/";
    private static final String BONE = "incubation_cradle_bone", RIM = "incubation_cradle_rim", FLESH = "incubation_cradle_flesh", AMBER = "flux_conduit_wire_", VEINS = "sculk_machine_veins_";
    private static final String[] SIDES = {"north", "east", "south", "west"}, LOOKS = {"loose", "tech", "sculk", "seam"};

    public static void main(String[] args) throws Exception {
        models();
        icons();
        screen();
    }

    // ---- models. Front to the north: then the tech side is the east, +x

    private static MachineModels.Model model() {
        MachineModels.Model m = new MachineModels.Model();
        m.cased = true;
        return m;
    }

    /** All six sides alike: panels between copper corners, and a strip of light in each. from, to: along x. */
    private static void tech(MachineModels.Model m, double from, double to, String corner, int light) {
        m.box("iron", Math.max(from, 0.8), 0.8, 0.8, Math.min(to, 15.2), 15.2, 15.2).no(from > 0 ? new String[] {"west"} : new String[0]);
        for (double x : new double[] {0, 12.8}) {
            if (x < from || x > to) continue;
            for (double y : new double[] {0, 12.8}) for (double z : new double[] {0, 12.8}) m.box(corner, x, y, z, x + 3.2, y + 3.2, z + 3.2);
            for (double y : new double[] {0.3, 13.5}) m.box("dark", x + (x > 0 ? 0.5 : 0.3), y, 3.2, x + (x > 0 ? 2.9 : 2.7), y + 2.2, 12.8).no("north", "south");
            for (double z : new double[] {0.3, 13.5}) m.box("dark", x + (x > 0 ? 0.5 : 0.3), 3.2, z, x + (x > 0 ? 2.9 : 2.7), 12.8, z + 2.2).no("up", "down");
        }
        boolean on = light > 0;
        double a = Math.max(from, 5), b = Math.min(to, 11);
        String lamp = AMBER + light;
        if (from == 0) m.box(lamp, 0.5, 7.2, 5, 1, 8.8, 11).no("east").glow(on);
        m.box(lamp, 15, 7.2, 5, 15.5, 8.8, 11).no("west").glow(on);
        m.box(lamp, a, 7.2, 0.5, b, 8.8, 1).no("south").glow(on);
        m.box(lamp, a, 7.2, 15, b, 8.8, 15.5).no("north").glow(on);
        m.box(lamp, a, 0.5, 7.2, b, 1, 8.8).no("up").glow(on);
        m.box(lamp, a, 15, 7.2, b, 15.5, 8.8).no("down").glow(on);
    }

    /** Skin that glows between ribs, and a knuckle of bone at each corner. */
    private static void sculk(MachineModels.Model m, double to, boolean on) {
        boolean whole = to == 16;
        m.box(VEINS + (on ? "on" : "off"), 0.9, 0.9, 0.9, Math.min(to, 15.1), 15.1, 15.1).no(whole ? new String[0] : new String[] {"east"}).glow(on);
        for (double x : whole ? new double[] {0.1, 12.3} : new double[] {0.1}) {
            for (double y : new double[] {0.1, 12.3}) for (double z : new double[] {0.1, 12.3}) m.box(BONE, x, y, z, x + 3.6, y + 3.6, z + 3.6);
            for (double y : new double[] {0.4, 13.2}) m.box(RIM, x + 0.6, y, 3.7, x + 3, y + 2.4, 12.3).no("north", "south");
            for (double z : new double[] {0.4, 13.2}) m.box(RIM, x + 0.6, 3.7, z, x + 3, 12.3, z + 2.4).no("up", "down");
        }
        // What creeps over the ribs: not the same on any two sides.
        m.box(FLESH, 5, 0.2, 2.2, Math.min(to, 9), 1.2, 7.4).no("up");
        m.box(FLESH, 4.4, 14.8, 8.6, Math.min(to, 10.4), 15.8, 13).no("down");
        m.box(FLESH, 4.6, 4, 0.3, Math.min(to, 7.4), 8.6, 1.3).no("south");
        m.box(FLESH, 5.4, 8, 14.7, Math.min(to, 10), 11.4, 15.7).no("north");
        m.box(FLESH, 0.3, 6, 6.4, 1.3, 11, 10).no("east");
        if (whole) m.box(FLESH, 14.7, 4.4, 5.4, 15.7, 8, 11).no("west");
    }

    private static MachineModels.Model casing(String look) {
        MachineModels.Model m = model();
        switch (look) {
            case "sculk" -> {
                m.particle = BONE;
                sculk(m, 16, true);
            }
            case "seam" -> {
                tech(m, 8.6, 16, "copper", 2);
                sculk(m, 7.4, true);
                // Where they meet: a seam of light all around.
                m.box("fusion_light", 7.4, 0.42, 0.42, 8.6, 15.58, 15.58).glow(true);
            }
            default -> tech(m, 0, 16, look.equals("tech") ? "copper" : "dark", look.equals("tech") ? 2 : 0);
        }
        return m;
    }

    /** In the floor: half a plate and half a mouth, with the ring on which the suit stands. */
    private static MachineModels.Model heart(boolean on) {
        MachineModels.Model m = model();
        m.particle = "gantry_dark";
        m.box("iron", 8, 0.8, 0.8, 15.2, 14, 15.2).no("west");
        m.box(VEINS + (on ? "on" : "off"), 0.8, 0.8, 0.8, 8, 14, 15.2).no("east").glow(on);
        for (double z : new double[] {0, 12.8}) {
            m.box("copper", 12.8, 0, z, 16, 3.2, z + 3.2);
            m.box("copper", 12.8, 12.6, z, 16, 15.8, z + 3.2);
            m.box("dark", 13.3, 3.2, z + 0.4, 15.6, 12.6, z + 2.8).no("up", "down");
            m.box(BONE, 0, 0, z, 3.4, 3.4, z + 3.2);
            m.box(BONE, 0, 12.4, z, 3.4, 15.8, z + 3.2);
            m.box(RIM, 0.5, 3.4, z + 0.4, 2.9, 12.4, z + 2.8).no("up", "down");
        }
        m.box("dark", 8, 14, 1, 14.8, 15, 15).no("down", "west");
        m.box(FLESH, 1.2, 14, 1, 8, 15, 15).no("down", "east");
        // two half rings around the light
        for (double z : new double[] {2.6, 11.8}) {
            m.box("copper", 8, 14.8, z, 12.2, 15.7, z + 1.6).no("down", "west");
            m.box(RIM, 3.8, 14.8, z, 8, 15.7, z + 1.6).no("down", "east");
        }
        m.box("copper", 11.8, 14.8, 4.2, 13.4, 15.6, 11.8).no("down");
        m.box(RIM, 2.6, 14.8, 4.2, 4.2, 15.6, 11.8).no("down");
        m.box(AMBER + (on ? 2 : 0), 8, 14.9, 5, 11, 15.3, 11).no("down", "west").glow(on);
        m.box("sculk_machine_inlet", 5, 14.9, 5, 8, 15.3, 11).no("down", "east").glow(on);
        // a window to the heart in front, and a vent behind
        m.box("dark", 5, 4.2, 0.3, 11, 10.6, 1);
        m.box(AMBER + (on ? 2 : 0), 8.1, 5, 0.15, 10.2, 9.8, 0.5).no("south").glow(on);
        m.box("sculk_machine_inlet", 5.8, 5, 0.15, 7.9, 9.8, 0.5).no("south").glow(on);
        for (int i = 0; i < 3; i++) m.box("dark", 5, 4.4 + i * 2.3, 14.9, 11, 5.6 + i * 2.3, 15.7).no("north");
        return m;
    }

    /** It looks along x to the other injector, this way out of its nozzle. The cable comes from behind or from the sides. */
    private static MachineModels.Model flux(boolean on) {
        MachineModels.Model m = model();
        int light = on ? 2 : 0;
        m.box("iron", 4, 0.6, 0.6, 15, 15.4, 15.4);
        for (double y : new double[] {0, 12.8}) for (double z : new double[] {0, 12.8}) {
            m.box("copper", 12.6, y, z, 16, y + 3.2, z + 3.2);
            m.box("dark", 4.6, y + 0.4, z + 0.4, 12.6, y + 2.8, z + 2.8).no("east");
        }
        // coils around the barrel
        for (int i = 0; i < 3; i++) m.box("copper", 5.2 + i * 2.4, 0.08 + i * 0.08, 0.08 + i * 0.08, 6.4 + i * 2.4, 15.92 - i * 0.08, 15.92 - i * 0.08);
        // the nozzle
        m.box("dark", 1.6, 4, 4, 4, 12, 12).no("east");
        m.box("copper", 0.6, 5, 5, 1.6, 11, 11).no("east");
        m.box(AMBER + light, 0.3, 6.4, 6.4, 0.6, 9.6, 9.6).no("east").glow(on);
        for (double z : new double[] {0.35, 15.25}) m.box(AMBER + light, 12.9, 5, z, 14.3, 11, z + 0.4).glow(on);
        for (double y : new double[] {0.35, 15.25}) m.box(AMBER + light, 12.9, y, 5, 14.3, y + 0.4, 11).glow(on);
        // where the cable goes in
        m.box("copper", 15, 4.6, 4.6, 15.8, 11.4, 11.4).no("west");
        m.box("dark", 15.5, 5.6, 5.6, 15.9, 10.4, 10.4).no("west");
        m.box("sculk_machine_port_" + (on ? "on" : "off"), 15.7, 6.4, 6.4, 15.96, 9.6, 9.6).only("east").glow(on);
        return m;
    }

    /** The same place in bone: a bladder in ribs, and a beak. */
    private static MachineModels.Model ichor(boolean on) {
        MachineModels.Model m = model();
        m.particle = BONE;
        m.box(VEINS + (on ? "on" : "off"), 2, 0.9, 0.9, 11, 15.1, 15.1).glow(on);
        for (double y : new double[] {0, 12.6}) for (double z : new double[] {0, 12.6}) {
            m.box(BONE, 0, y, z, 3.4, y + 3.4, z + 3.4);
            m.box(RIM, 3.4, y + 0.5, z + 0.5, 11.3, y + 2.9, z + 2.9).no("west");
        }
        for (int i = 0; i < 2; i++) m.box(BONE, 5 + i * 3.2, 0.2 + i * 0.08, 0.2 + i * 0.08, 6.4 + i * 3.2, 15.8 - i * 0.08, 15.8 - i * 0.08);
        m.box(FLESH, 11, 3.6, 3.6, 12.6, 12.4, 12.4).no("west");
        m.box(RIM, 12.6, 5, 5, 14.2, 11, 11).no("west");
        m.box(BONE, 14.2, 9.3, 5.6, 15.8, 10.6, 10.4).no("west");
        m.box(BONE, 14.2, 5.4, 5.6, 15.8, 6.7, 10.4).no("west");
        m.box("sculk_machine_inlet", 14.1, 6.7, 6.4, 14.6, 9.3, 9.6).no("west").glow(on);
        m.box(RIM, 0.4, 4.6, 4.6, 2, 11.4, 11.4).no("east");
        m.box("sculk_machine_inlet", 0.1, 6.2, 6.2, 0.4, 9.8, 9.8).no("east").glow(true);
        return m;
    }

    private static void models() throws Exception {
        // Both colours in one line, for the seam.
        BufferedImage seam = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double value = ArtMaker.hash(x / 2, y / 2, 410);
            seam.setRGB(x, y, value > 0.72 ? 0xFFFFE08A : value > 0.4 ? 0xFFD8FFF4 : 0xFF7DF3FA);
        }
        ArtMaker.save(seam, "block/fusion_light");

        MachineModels.casing = new Casing("fusion_casing");
        for (String look : LOOKS) MachineModels.write("fusion_casing_" + look, casing(look));
        MachineModels.write("fusion_heart", heart(false));
        MachineModels.write("fusion_heart_on", heart(true));
        for (boolean on : new boolean[] {false, true}) {
            MachineModels.write("flux_injector" + (on ? "_on" : ""), flux(on));
            MachineModels.write("ichor_injector" + (on ? "_on" : ""), ichor(on));
        }
        MachineModels.casing.save();
        MachineArt.blockstate("fusion_heart");
        states("fusion_casing", List.of("_loose", "_tech", "_sculk", "_seam"));
        for (String injector : new String[] {"flux_injector", "ichor_injector"}) {
            states(injector, List.of("", "_on", "_on", "_on"));
            item(injector, injector);
        }
        item("fusion_casing", "fusion_casing_loose");
        item("fusion_heart", "fusion_heart_on");
    }

    private static void item(String name, String model) throws Exception {
        MachineArt.item(name, "block/" + model);
    }

    private static void states(String name, List<String> models) throws Exception {
        StringBuilder states = new StringBuilder();
        for (int look = 0; look < 4; look++) for (int side = 0; side < 4; side++) {
            states.append(states.isEmpty() ? "" : ",\n").append("    \"facing=").append(SIDES[side]).append(",look=").append(LOOKS[look]).append("\": {\"model\": \"scultech:block/").append(name).append(models.get(look)).append('"')
                    .append(side > 0 ? ", \"y\": " + side * 90 : "").append('}');
        }
        Files.writeString(Path.of(ASSETS + "blockstates/" + name + ".json"), "{\n  \"variants\": {\n" + states + "\n  }\n}\n");
    }

    // ---- icons

    private static void icons() throws Exception {
        // A wafer that lives: paths of amber on the one side, veins on the other, and it has grown over its edge.
        BufferedImage circuit = ComponentArt.slab(2.5, 6.4, ComponentArt.CINDER, ComponentArt.CINDER, new int[] {0x04141A, 0x0A303A, 0x0F4C58, 0x1A7885, 0x29DFEB}, ComponentArt.CINDER);
        ComponentArt.overlay(circuit,
                "................",
                "................",
                "................",
                ".......s........",
                "......t.A.......",
                "....t.s..A......",
                "...s.ts.B..o....",
                "..t.s..WB.A.A...",
                "...s.t.LB..A....",
                "....t.sL.B......",
                "...s...t.A......",
                "..t...s.A.......",
                "..s....t........",
                "...r............",
                "...s............");
        ComponentArt.save(circuit, "living_circuit");
        // Two halves of a ball that do not want to be one, and the light between them.
        ComponentArt.sprite("seam_core",
                "................",
                "......qq86......",
                "....qrrLW9c6....",
                "...qrssLWddb6...",
                "..qrstrLWedcb6..",
                "..qstrsLWddcb6..",
                ".qrsrrLW9dccba6.",
                ".qstrrLWBdcAba6.",
                ".qrsrsPWBdAcba6.",
                ".qrrrrsLWdccba6.",
                "..qrtrsLWccba6..",
                "..qrrsrLWccba6..",
                "...qrrrLWcba6...",
                "....qqrLW9a6....",
                "......qq66......",
                "................");
    }

    // ---- the screen

    private static void screen() throws Exception {
        BufferedImage image = new BufferedImage(512, 256, BufferedImage.TYPE_INT_ARGB);
        int w = HeartMenu.WIDTH, h = HeartMenu.HEIGHT;
        ArtMaker.plate(image, w, h, HeartMenu.INVENTORY_Y - 7);
        ArtMaker.monitor(image, GantryMenu.HOLO_X, GantryMenu.HOLO_Y, GantryMenu.HOLO_W, GantryMenu.HOLO_H);
        ArtMaker.sunk(image, GantryMenu.HOLO_X, GantryMenu.HOLO_Y + GantryMenu.HOLO_H + 5, GantryMenu.HOLO_W, 8, 0x0B0D10); // energy
        ArtMaker.sunk(image, GantryMenu.PANEL_X - 2, 37, GantryMenu.PANEL_W + 4, h - 37 - 9, 0x20242A); // what the tabs show, down to the lower edge
        ArtMaker.slot(image, HeartMenu.IMPLANT_X, HeartMenu.IMPLANT_Y);
        for (int row = 0; row < 4; row++) for (int i = 0; i < 9; i++) ArtMaker.slot(image, HeartMenu.INVENTORY_X + i * 18, HeartMenu.INVENTORY_Y + row * 18 + (row == 3 ? 4 : 0));
        // Sculk that has come in over the lower left edge, as on the left of the suit.
        for (int y = 0; y < h; y++) for (int x = 0; x < 7; x++) {
            double reach = 6.5 * Math.clamp((y - h * 0.45) / (h * 0.4), 0, 1) * (0.45 + CradleArt.noise(x, y, 7, 420));
            if (x < reach && image.getRGB(x, y) >>> 24 != 0) image.setRGB(x, y, CradleGuiArt.flesh(x, y, ArtMaker.hash(x, y, 421) > 0.93 ? 1 : 0.5));
        }
        ArtMaker.save(image, "gui/container/chamber");
        for (String[] each : new String[][] {{"symbiote", "howler"}, {"symbiote", "brood"}, {"symbiote", "grappler"}, {"silt_implant", "implant"}, {"seam_core", "core"}, {"cindersteel_plate", "plate"}, {"scultech_suit", "suit"}}) {
            ArtMaker.save(ArtMaker.outline(ImageIO.read(new File(ASSETS + "textures/item/" + each[0] + ".png"))), "gui/sprites/container/chamber/ghost_" + each[1]);
        }
    }
}
