import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Thermal dynamo, die press, laser focuser and core drill: full blocks in one housing, with the shapes of the gantry pad and the metal of the pipes ({@link Casing}). Sizes in 1/16 block, the front looks north (-z). Part of tools/machine_art.sh.
 */
final class MachineModels {
    /** Height of the dynamo's shaft. The renderer turns the wheel around it. */
    static final double SHAFT = 8.5;
    /** Where the metal of the cased models that are written now is painted. */
    static Casing casing;
    /** Faces closer than this are in one plane. ModelTests has the same; older shapes may set the limit they were built with. */
    static double near = 0.055;
    private static final String[] SIDES = {"west", "east", "down", "up", "north", "south"};

    static final class Part {
        final double[] from, to;
        final String texture;
        final Map<String, String> other = new LinkedHashMap<>();
        List<String> faces = new ArrayList<>(List.of(SIDES));
        String axis;
        double angle;
        double[] origin;
        double[] uv;
        int light;
        /** For the casing: the face this one is a piece of, on the outer side given with it; without edges. */
        double[] whole;
        String wholeSide;
        boolean flat;

        Part(String texture, double... c) {
            this.texture = texture;
            from = new double[] {c[0], c[1], c[2]};
            to = new double[] {c[3], c[4], c[5]};
        }

        Part only(String... sides) {
            faces = new ArrayList<>(List.of(sides));
            return this;
        }

        Part no(String... sides) {
            faces.removeAll(List.of(sides));
            return this;
        }

        Part face(String side, String texture) {
            other.put(side, texture);
            return this;
        }

        Part turn(String axis, double angle, double... origin) {
            this.axis = axis;
            this.angle = angle;
            this.origin = origin;
            return this;
        }

        Part glow(boolean on) {
            light = on ? 15 : 0;
            return this;
        }

        Part uv(double... uv) {
            this.uv = uv;
            return this;
        }

        Part up(double y) {
            Part part = new Part(texture, from[0], from[1] + y, from[2], to[0], to[1] + y, to[2]);
            part.faces = faces;
            part.other.putAll(other);
            return part;
        }
    }

    static final class Model extends ArrayList<Part> {
        String particle = "gantry_iron";
        /** Metal from the sheet of {@link Casing} and light like that of the conduits, instead of the pad's textures. */
        boolean cased;

        Part box(String texture, double... c) {
            Part part = new Part(texture, c);
            add(part);
            return part;
        }

        /** The same on the other side of the middle. */
        void both(String texture, double... c) {
            box(texture, c);
            box(texture, 16 - c[3], c[1], c[2], 16 - c[0], c[4], c[5]);
        }

        /** Eight sides around the shaft: four crossed boxes, each a little shorter, so that their ends do not lie in one plane. */
        void drum(String texture, double r, double z0, double z1, boolean glow, boolean ends) {
            double half = r * Math.tan(Math.PI / 8);
            for (int i = 0; i < 4; i++) {
                double in = i * 0.06;
                Part part = box(texture, 8 - half, SHAFT - r, z0 + in, 8 + half, SHAFT + r, z1 - in).no("west", "east").turn("z", i * 45, 8, SHAFT, 8).glow(glow);
                if (!ends) part.no("north", "south");
                part.flat = true;
            }
        }
    }

    static void make() throws Exception {
        textures();
        casing = new Casing("machine_casing");
        for (boolean on : new boolean[] {false, true}) {
            write("thermal_dynamo" + (on ? "_on" : ""), dynamo(on));
            write("die_press" + (on ? "_on" : ""), press(on));
            write("laser_focuser" + (on ? "_on" : ""), focuser(on));
            write("core_drill" + (on ? "_on" : ""), drill(on));
        }
        // Those in the housing: they fill their block and stay in it, the wheel too, however it is turned.
        Model whole = dynamo(true);
        fills("thermal dynamo", whole);
        fills("die press", press(true));
        fills("laser focuser", focuser(true));
        fills("core drill", drill(true));
        Model wheel = wheel(), ram = ram(), rod = new Model(), raised = new Model();
        rod.cased = raised.cased = true;
        rod.box("steel", 7, 8, 7, 9, 12, 9).no("up", "down");
        for (Part part : ram) raised.add(part.up(3));
        raised.box("steel", 7, 11.2, 7, 9, 12, 9).no("up", "down");
        write("thermal_dynamo_wheel", wheel);
        write("die_press_ram", ram);
        write("die_press_rod", rod); // stretched by the renderer between ram and head
        write("die_press_ram_up", raised); // for the item: the same, raised
        write("core_drill_bit", bit());
        casing.save();
        // What moves must not lie in one plane with what stands still either, wherever it is.
        Model dynamo = dynamo(true);
        dynamo.addAll(wheel);
        noFlicker("dynamo with its wheel", dynamo);
        for (double up = 0; up <= 4.3; up += 0.05) {
            Model press = press(true);
            for (Part part : ram) press.add(part.up(up));
            noFlicker("press at " + up, press);
        }
    }

    // ---- the housing: a full block, 16 on every side, which all machines share

    /** Eight copper corners, four posts, a floor, a roof with the pad's deck. Everything between stands a little back; corners and sockets reach the edge of the block. */
    private static Model housing(boolean on) {
        Model m = new Model();
        m.cased = true;
        for (double z : new double[] {0, 13}) {
            m.both("copper", 0, 0, z, 3, 3.2, z + 3);
            m.both("copper", 0, 12.9, z, 3, 16, z + 3);
            double in = z == 0 ? 0.4 : 13.2;
            m.both("iron", 0.4, 3.2, in, 2.8, 12.9, in + 2.4);
            m.both("dark", 0.15, 7.2, in - 0.25, 3.05, 8.8, in + 2.65); // a collar
            // a small light on both outer sides of every collar
            double front = z == 0 ? 0.06 : 15.74, middle = in + 0.7;
            for (double x : new double[] {1.1, 13.9}) m.box("lamp", x, 7.6, front, x + 1, 8.4, front + 0.2).no(z == 0 ? "south" : "north").glow(on);
            m.box("lamp", 0.06, 7.6, middle, 0.26, 8.4, middle + 1).no("east").glow(on);
            m.box("lamp", 15.74, 7.6, middle, 15.94, 8.4, middle + 1).no("west").glow(on);
        }
        // floor and roof
        m.box("dark", 0.5, 0.3, 0.5, 15.5, 1.2, 15.5);
        m.box("iron", 0.8, 13.4, 3, 15.2, 15.2, 15.2);
        m.box("iron", 2.4, 15.2, 2.8, 13.6, 15.5, 13.6).no("down").face("up", "deck");
        socket(m, "up", on);
        socket(m, "down", on);
        return m;
    }

    /** Where a pipe or a node sits: a copper ring, level with the edge of the block, and a contact in it. */
    private static void socket(Model m, String side, boolean on) {
        int axis = side.equals("west") || side.equals("east") ? 0 : side.equals("up") || side.equals("down") ? 1 : 2;
        boolean high = side.equals("up") || side.equals("east") || side.equals("south");
        // One picture for the four pieces: whole pixels, two wide would hide the lamps beside it.
        double[][] ring = {{5, 5, 11, 6}, {5, 10, 11, 11}, {5, 6, 6, 10}, {10, 6, 11, 10}};
        for (double[] r : ring) {
            Part piece = slab("copper", axis, high, 1.4, 0, r);
            piece.whole = new double[] {5, 5, 5, 11, 11, 11};
            piece.wholeSide = side;
            m.add(piece);
        }
        m.add(slab("dark", axis, high, 1.4, 0.45, new double[] {6, 6, 10, 10}));
        m.add(slab("lamp", axis, high, 0.6, 0.2, new double[] {7, 7, 9, 9}).glow(on));
    }

    /** A flat piece at one side of the block, from deep to edge below its surface. at: along the other two axes, in their order. */
    private static Part slab(String texture, int axis, boolean high, double deep, double edge, double[] at) {
        double[] c = new double[6];
        int a = axis == 0 ? 1 : 0, b = axis == 2 ? 1 : 2;
        c[a] = at[0];
        c[b] = at[1];
        c[a + 3] = at[2];
        c[b + 3] = at[3];
        c[axis] = high ? 16 - deep : edge;
        c[axis + 3] = high ? 16 - edge : deep;
        return new Part(texture, c).no(SIDES[axis * 2 + (high ? 0 : 1)]);
    }

    /** The pad's tilted monitor as a lintel: its feet at the edge, leaning back into the block. */
    private static void lintel(Model m, boolean on) {
        double y = 12.5;
        double[] hinge = {8, y, 1};
        m.box("dark", 3, y - 0.1, 0.45, 13, y + 3, 2.2).turn("x", 22.5, hinge);
        m.box("copper", 2.9, y - 0.5, 0.15, 13.1, y + 0.1, 2.3).turn("x", 22.5, hinge);
        m.box("copper", 2.9, y + 2.9, 0.1, 13.1, y + 3.4, 2.3).turn("x", 22.5, hinge);
        m.box("monitor", 3.5, y + 0.1, 0.3, 12.5, y + 2.9, 0.3).only("north").uv(0, 0, 9, 3).turn("x", 22.5, hinge).glow(on);
        m.box("dark", 3, 12.5, 2, 13, 15.2, 3).no("south"); // closes the roof behind it
    }

    // ---- thermal dynamo

    private static Model dynamo(boolean on) {
        Model m = housing(on);
        lintel(m, on);
        // The firebox fills the lower quarter; its lid is the floor of the room with the wheel.
        m.box("iron", 1, 1.2, 1, 15, 4.8, 15).no("down").face("up", "dark");
        m.box("fire", 4, 1.6, 0.9, 12, 4.1, 0.9).only("north").uv(4, 12, 12, 15).glow(on);
        m.box("copper", 3, 0.9, 0.2, 13, 1.6, 1.1).no("south");
        m.box("copper", 3, 4.1, 0.2, 13, 4.9, 1.1).no("south");
        m.both("copper", 3, 1.6, 0.2, 4, 4.1, 1.1);
        for (int i = 0; i < 4; i++) m.box("dark", 5 + i * 1.8, 1.6, 0.4, 5.6 + i * 1.8, 4.1, 0.8).no("up", "down");
        // cooling fins above and below the sockets, left and right: this is where the ice belongs
        m.both("dark", 0.9, 4.6, 2.6, 2.4, 13.4, 13.4);
        for (double y : new double[] {3.35, 11.6}) for (int i = 0; i < 2; i++) m.both("copper", 0.2, y + i * 0.8, 3.2, 1.2, y + i * 0.8 + 0.4, 12.8);
        for (double z : new double[] {3.5, 11.9}) for (double x : new double[] {0.6, 14.8}) m.box("lamp", x, 5.4, z, x + 0.6, 10.6, z + 0.6).glow(on);
        socket(m, "west", on);
        socket(m, "east", on);
        // the back: a wall, cable ducts, the third socket
        m.box("dark", 2.4, 4.6, 13.6, 13.6, 13.4, 15.1);
        m.both("copper", 3.3, 1.8, 14.8, 4.2, 13.2, 15.8);
        m.both("iron", 3.1, 3.2, 14.9, 4.4, 4, 15.95);
        m.both("iron", 3.1, 12, 14.9, 4.4, 12.8, 15.95);
        m.box("copper", 5.2, 2, 14.8, 10.8, 3.6, 15.6);
        for (int i = 0; i < 4; i++) m.box("dark", 5.8 + i * 1.2, 2.3, 15, 6.4 + i * 1.2, 3.3, 15.8);
        socket(m, "south", on);
        // the generator: iron bells, windings, and a ring that glows between them
        m.box("dark", 5, 4.8, 5, 11, 7, 12).no("down");
        m.drum("dark", 1.3, 2.6, 4.6, false, true);
        m.drum("iron", 3.7, 4.4, 5.6, false, true);
        m.drum("coil", 3.2, 5.4, 11.6, false, false);
        m.drum("lamp", 3.45, 7.6, 8.4, on, true);
        m.drum("iron", 3.7, 11.2, 12.4, false, true);
        // the guard in front of the wheel, level with the edge of the block
        m.box("copper", 3, 8.1, 0.05, 6.4, 8.9, 0.7);
        m.box("copper", 9.6, 8.1, 0.05, 13, 8.9, 0.7);
        m.box("copper", 7.6, 4.9, 0.05, 8.4, 6.9, 0.7).no("down");
        m.box("copper", 7.6, 10.1, 0.05, 8.4, 12.2, 0.7);
        m.box("copper", 6.4, 6.9, 0, 9.6, 10.1, 0.7);
        // chimney: a slot in the deck
        m.box("copper", 11.4, 15.2, 5, 13.2, 15.9, 11).no("down");
        m.box(on ? "lamp" : "dark", 11.9, 16, 5.5, 12.7, 16, 10.5).only("up").glow(on);
        return m;
    }

    /** Turned by the renderer. */
    private static Model wheel() {
        Model m = new Model();
        m.cased = true;
        double r = 3.4, in = 2.4, half = r * Math.tan(Math.PI / 8);
        for (int i = 0; i < 8; i++) {
            double less = i % 2 * 0.12;
            m.box(i % 4 == 0 ? "copper" : "iron", 8 - half, SHAFT + in, 1.8 + less, 8 + half, SHAFT + r, 3.2 - less).turn("z", i * 45, 8, SHAFT, 8);
        }
        for (int i = 0; i < 2; i++) m.box("dark", 7.4, SHAFT - in - 0.1, 2.1 + i * 0.1, 8.6, SHAFT + in + 0.1, 2.9 - i * 0.1).turn("z", 22.5 + i * 90, 8, SHAFT, 8);
        m.box("copper", 6.9, SHAFT - 1.1, 1.6, 9.1, SHAFT + 1.1, 3.4);
        m.box("steel", 7.4, SHAFT - 0.6, 1.2, 8.6, SHAFT + 0.6, 1.6).no("south");
        return m;
    }

    // ---- what press, focuser and drill share inside the housing

    /** Left and right: a wall with the socket, and light standing upright on its inner side. */
    private static void flanks(Model m, boolean on, double low) {
        m.both("dark", 0.9, low, 2.6, 2.4, 13.4, 13.4);
        for (double z : new double[] {3.6, 11.8}) for (double x : new double[] {2.2, 13.2}) m.box("lamp", x, 5.4, z, x + 0.6, 11.4, z + 0.6).glow(on);
        socket(m, "west", on);
        socket(m, "east", on);
    }

    /** The back: a wall with the socket between two cable ducts. */
    private static void back(Model m, boolean on, double low) {
        m.box("dark", 2.4, low, 13.6, 13.6, 13.4, 15.1);
        m.both("copper", 3.3, 1.8, 14.8, 4.2, 13.2, 15.8);
        m.both("iron", 3.1, 3.2, 14.9, 4.4, 4, 15.95);
        m.both("iron", 3.1, 12, 14.9, 4.4, 12.8, 15.95);
        socket(m, "south", on);
    }

    // ---- die press

    private static Model press(boolean on) {
        Model m = housing(on);
        lintel(m, on);
        flanks(m, on, 3.2);
        back(m, on, 2.9);
        // the bed, with a sill and three lights in front
        m.box("iron", 1, 1.2, 1, 15, 3.4, 15).no("down");
        m.box("copper", 3, 2.7, 0.2, 13, 3.6, 1.2).no("south");
        m.box("copper", 3, 0.9, 0.2, 13, 1.5, 1.1).no("south");
        for (int i = 0; i < 3; i++) m.box("lamp", 4.5 + i * 3, 1.8, 0.7, 5.5 + i * 3, 2.4, 1.1).no("south").glow(on);
        // the die
        m.box("copper", 4.2, 3.4, 4.2, 11.8, 3.8, 11.8).no("down");
        m.box("steel", 5, 3.8, 5, 11, 4, 11).no("down");
        // rails for the ears of the ram
        m.both("steel", 2.3, 3.4, 7, 3.05, 12.6, 9);
        m.both("iron", 2.3, 3.4, 6.2, 3.3, 4.4, 9.8);
        // two cylinders on each side
        for (double z : new double[] {3.4, 11.4}) {
            m.both("copper", 0.35, 2.6, z, 1.5, 13.2, z + 1.2);
            m.both("iron", 0.15, 4, z - 0.2, 1.6, 5, z + 1.4);
            m.both("iron", 0.15, 11.2, z - 0.2, 1.6, 12.2, z + 1.4);
        }
        // the head the rod comes out of
        m.box("iron", 3.4, 12.3, 3.3, 12.6, 13.6, 12.8).no("up");
        m.box("copper", 5.6, 11.4, 5.6, 10.4, 12.3, 10.4).no("up");
        return m;
    }

    /** Everything that moves, in its lowest position: its face at y = 4.5, just on a plate. */
    private static Model ram() {
        Model m = new Model();
        m.cased = true;
        m.box("steel", 4.7, 4.5, 4.7, 11.3, 5.8, 11.3).no("up");
        m.box("dark", 4.3, 5.8, 4.3, 11.7, 7.3, 11.7);
        m.box("copper", 4.05, 6.25, 4.05, 11.95, 6.85, 11.95);
        m.both("copper", 3.15, 6, 6.8, 4.5, 7.1, 9.2);
        m.box("copper", 6.2, 7.3, 6.2, 9.8, 8.2, 9.8).no("down");
        return m;
    }

    // ---- laser focuser

    /** Where the beams meet. The renderer and the block entity have the same numbers. */
    private static final double[] FOCUS = {8, 8.2, 8};

    private static Model focuser(boolean on) {
        Model m = housing(on);
        lintel(m, on);
        flanks(m, on, 3.2);
        back(m, on, 2.9);
        m.box("iron", 1, 1.2, 1, 15, 3.4, 15).no("down").face("up", "dark");
        // charged cells in front
        m.box("copper", 3, 0.9, 0.2, 13, 1.5, 1.1).no("south");
        m.box("copper", 3, 3.1, 0.2, 13, 3.7, 1.2).no("south");
        for (int i = 0; i < 4; i++) {
            m.box("dark", 3.4 + i * 2.4, 1.5, 0.5, 5.4 + i * 2.4, 3.1, 1.1).no("up", "down", "south");
            m.box("lamp", 3.9 + i * 2.4, 1.8, 0.3, 4.9 + i * 2.4, 2.8, 0.7).no("south").glow(on);
        }
        // coils on the sides, above and below the sockets
        m.both("coil", 0.3, 3.4, 3.2, 1.3, 4.6, 12.8);
        m.both("coil", 0.3, 11.5, 3.2, 1.3, 12.7, 12.8);
        // the lens in the floor, and a coil over the focus
        m.box("copper", 5.8, 3.4, 5.8, 10.2, 3.8, 10.2).no("down");
        m.box("dark", 6.4, 3.8, 6.4, 9.6, 4.05, 9.6).no("down");
        m.box("steel", 7, 4.05, 7, 9, 4.3, 9).no("down");
        m.box("lamp", 7.5, 4.3, 7.5, 8.5, 4.4, 8.5).no("down").glow(on);
        m.box("coil", 4.6, 12.5, 4.6, 11.4, 13.6, 11.4).no("up");
        m.box("copper", 5.8, 12.1, 5.8, 10.2, 12.5, 10.2).no("up");
        // two lasers left, two right, one behind
        for (double angle : new double[] {30, -30, 150, 210}) laser(m, on, "z", angle);
        laser(m, on, "x", -30);
        return m;
    }

    /** Points at the focus, whatever its angle. Its end is in the wall. */
    private static void laser(Model m, boolean on, String axis, double angle) {
        String[] textures = {"lamp", "steel", "copper", "dark", "iron"};
        double[] at = {3.8, 4, 4.6, 5.1, 6.1, 6.6}, half = {0.4, 0.7, 1.2, 0.95, 1.15};
        for (int i = 0; i < 5; i++) {
            double low = FOCUS[1] - half[i], high = FOCUS[1] + half[i];
            (axis.equals("z") ? m.box(textures[i], 8 + at[i], low, 8 - half[i], 8 + at[i + 1], high, 8 + half[i]) : m.box(textures[i], 8 - half[i], low, 8 + at[i], 8 + half[i], high, 8 + at[i + 1]))
                    .turn(axis, angle, FOCUS).glow(on && i == 0);
        }
    }

    // ---- core drill

    private static Model drill(boolean on) {
        Model m = housing(on);
        lintel(m, on);
        flanks(m, on, 3.4);
        back(m, on, 3.4);
        // four walls around the rock it bites into
        m.both("iron", 1, 1.2, 1, 3, 3.6, 15);
        m.box("iron", 3, 1.2, 1, 13, 3.6, 3).no("down", "west", "east");
        m.box("iron", 3, 1.2, 13, 13, 3.6, 15).no("down", "west", "east");
        m.box("rubble", 3, 1.2, 3, 13, 1.6, 13).only("up");
        double[][] rocks = {{3, 3, 3, 1.1}, {10.4, 3, 2.6, 0.8}, {3, 10.6, 2.4, 0.9}, {10.2, 10.2, 2.8, 1.2}, {6.6, 11.2, 2.2, 0.6 - 0.1}, {11.4, 6.6, 1.6, 0.7}, {3, 6.8, 1.4, 0.4}};
        for (double[] rock : rocks) m.box("rubble", rock[0], 1.6, rock[1], rock[0] + rock[2], 1.6 + rock[3], rock[1] + rock[2]).no("down");
        // what it broke off lies in a chute in front
        m.box("copper", 3, 0.9, 0.2, 13, 1.5, 1.1).no("south");
        m.box("copper", 3, 3.1, 0.2, 13, 3.8, 1.2).no("south");
        m.both("copper", 3, 1.5, 0.2, 4, 3.1, 1.1);
        m.box("rubble", 4, 1.5, 0.85, 12, 3.1, 0.85).only("north");
        m.box("rubble", 4.6, 1.5, 0.45, 7, 2.3, 1).no("down", "south");
        m.box("rubble", 8.2, 1.5, 0.55, 11.2, 2, 1).no("down", "south");
        // crossed braces behind the sockets
        for (int i = 0; i < 2; i++) for (double x : new double[] {0.5 + i * 0.1, 14.5 - i * 0.1}) m.box("steel", x, 7.5, 1.6, x + 1, 8.5, 14.4).turn("x", i == 0 ? 42 : -42, 8, 8, 8);
        // the motor under the roof
        m.box("dark", 3.6, 12.6, 3.4, 12.4, 13.6, 12.6).no("up");
        m.box("coil", 4.8, 12, 4.8, 11.2, 12.6, 11.2).no("up");
        m.box("copper", 5.8, 11.5, 5.8, 10.2, 12, 10.2).no("up");
        return m;
    }

    /** Everything that turns, in its lowest position. Square layers, each turned a little further, so that their corners wind around the cone. */
    private static Model bit() {
        Model m = new Model();
        m.cased = true;
        int layers = 11;
        for (int i = 0; i < layers; i++) {
            double half = 0.4 + i * 0.33, y = 1.2 + i * 0.66;
            m.box(i % 3 == 1 ? "copper" : "steel", 8 - half, y, 8 - half, 8 + half, y + 0.66, 8 + half).turn("y", i * 14, 8, 0, 8);
        }
        m.box("dark", 6, 8.46, 6, 10, 9.4, 10).no("down");
        m.box("dark", 6, 8.46, 6, 10, 9.34, 10).no("down").turn("y", 45, 8, 0, 8);
        m.box("steel", 7.2, 9.4, 7.2, 8.8, 13.4, 8.8).no("up", "down");
        return m;
    }

    // ---- textures

    private static final int[] STEEL = {0x3E4650, 0x5C6671, 0x7C8893, 0x9AA6AF, 0xB9C3C9, 0xDCE3E6}, IRON = {0x23272D, 0x343A42, 0x474F59, 0x5C6671, 0x76828D, 0x9AA6AF},
            DARK = {0x101216, 0x181B20, 0x20242A, 0x2A2F37, 0x373D47, 0x4A525E}, COPPER = {0x4A2417, 0x6E3621, 0x8F4A2C, 0xB0603A, 0xCF7D4E, 0xEBA673},
            FIRE = {0x6E1E08, 0xB23A0C, 0xD96F12, 0xF08A1E, 0xFFB23E, 0xFFE08A};
    private static final int FRAMES = 8;

    private static int pick(int[] palette, double value) {
        return 0xFF000000 | palette[Math.clamp((int) Math.floor(value * palette.length), 0, palette.length - 1)];
    }

    private static void textures() throws Exception {
        BufferedImage steel = image(16, 1), coil = image(16, 1), deck = image(16, 1), cold = image(16, 1), fire = image(16, FRAMES), rubble = image(16, 1);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                steel.setRGB(x, y, pick(STEEL, 0.55 + (MachinePanel.hash(x / 4, y, 71) - 0.5) * 0.3 + (x % 8 == 7 ? 0.25 : 0)));
                coil.setRGB(x, y, pick(COPPER, (y % 2 == 0 ? 0.72 : 0.2) + (MachinePanel.hash(x / 3, y, 72) - 0.5) * 0.12));
                // the pad's deck without the ring and the feet: stripes in the corners, a step, a grating
                double dx = Math.abs(x - 7.5), dy = Math.abs(y - 7.5), r = Math.max(Math.max(dx, dy), (dx + dy) * 0.74);
                deck.setRGB(x, y, r > 6.4 ? (x + y & 3) < 2 ? 0xFFD98324 : 0xFF181B20 : r > 5.4 ? pick(IRON, x + y < 15 ? 0.78 : 0.42) : pick(DARK, (x + y) % 3 == 0 ? 0.8 : 0.35));
                cold.setRGB(x, y, y > 13 ? pick(DARK, 0.3 + 0.4 * MachinePanel.hash(x, y, 73)) : 0xFF08090B);
                double crumb = MachinePanel.hash(x / 2, (y + x / 2 % 2) / 2, 76);
                rubble.setRGB(x, y, crumb > 0.95 ? 0xFFCF7D4E : pick(DARK, 0.35 + crumb * 0.5 + (MachinePanel.hash(x, y, 77) - 0.5) * 0.35));
                for (int f = 0; f < FRAMES; f++) { // tongues that climb; rows 12 to 14 are seen
                    double noise = MachinePanel.hash(x, Math.floorMod(y + f, FRAMES), 74) * 0.5 + MachinePanel.hash(x / 2, Math.floorMod(y / 2 + f, FRAMES), 75) * 0.5;
                    fire.setRGB(x, y + f * 16, pick(FIRE, 0.86 - Math.max(0, 14 - y) * 0.2 + (noise - 0.5) * 0.7));
                }
            }
        }
        MachineArt.save(steel, "block/machine_steel");
        MachineArt.save(coil, "block/machine_coil");
        MachineArt.save(deck, "block/machine_deck");
        MachineArt.save(rubble, "block/machine_rubble");
        MachineArt.save(cold, "block/thermal_dynamo_fire_off");
        MachineArt.save(fire, "block/thermal_dynamo_fire_on");
        animate("thermal_dynamo_fire_on", 2);
        Map<String, String[]> pictures = Map.of(
                "thermal_dynamo", new String[] {"..#...", "..##..", ".###.#", "######", "######", ".####."},
                "die_press", new String[] {".####.", "..##..", "..##..", "######", "......", "######"},
                "laser_focuser", new String[] {"#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"},
                "core_drill", new String[] {"######", ".####.", ".####.", "..##..", "..##..", "......"});
        for (String machine : pictures.keySet()) {
            for (boolean on : new boolean[] {false, true}) {
                String name = machine + "_monitor_" + (on ? "on" : "off");
                MachineArt.save(monitor(machine, pictures.get(machine), on), "block/" + name);
                if (on) animate(name, 3);
            }
        }
    }

    private static BufferedImage image(int size, int frames) {
        return new BufferedImage(size, size * frames, BufferedImage.TYPE_INT_ARGB);
    }

    private static void animate(String texture, int ticks) throws Exception {
        MachineKit.write("src/main/resources/assets/scultech/textures/block/" + texture + ".png.mcmeta", "{\n  \"animation\": {\"frametime\": " + ticks + "}\n}\n");
    }

    /** 2 pixels per pixel of the block, 18 x 6 are seen: readings, a picture of the machine, readings. The same inks as on the pad's monitor. */
    private static BufferedImage monitor(String machine, String[] picture, boolean on) {
        int frames = on ? FRAMES : 1;
        BufferedImage image = image(32, frames);
        for (int f = 0; f < frames; f++) {
            int top = f * 32;
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) image.setRGB(x, top + y, !on ? 0xFF0B1116 : y % 2 == 0 ? 0xFF0B2A36 : 0xFF082029);
            for (int y = 0; y < 6; y++) {
                for (int x = 0; x < 6; x++) {
                    if (picture[y].charAt(x) != '#') continue;
                    int down = 0;
                    if (on) switch (machine) {
                        case "thermal_dynamo" -> { if (y < 2 && f % 2 == 1) continue; } // the flame flickers at its tips
                        case "die_press" -> down = y < 4 && f >= FRAMES - 2 ? 1 : 0; // the die comes down once in a while
                        case "laser_focuser" -> { if (f % 4 < 2 && y == f % 4 || f % 4 < 2 && y == 5 - f % 4) continue; } // light runs inwards
                        default -> down = f % 4 / 2; // the drill goes up and down
                    }
                    image.setRGB(6 + x, top + y + down, on ? 0xFF7FF0FF : 0xFF10202A);
                }
            }
            for (int row = 0; row < 3; row++) {
                int left = 2 + (int) (2.9 * Math.abs(Math.sin((f / (double) FRAMES + row * 0.31) * Math.PI))), right = 1 + (f / 2 + row) % 4;
                for (int i = 0; i < 4; i++) {
                    image.setRGB(1 + i, top + row * 2, !on ? 0xFF10202A : i < left ? 0xFF2FA9C4 : 0xFF12404F);
                    image.setRGB(13 + i, top + row * 2, !on ? 0xFF2E1A0C : i < right ? 0xFFFFB23E : 0xFF4A2B12);
                }
            }
        }
        return image;
    }

    // ---- files

    static void write(String name, Model model) throws Exception {
        noFlicker(name, model);
        boolean on = name.endsWith("_on");
        String machine = on ? name.substring(0, name.length() - 3) : name;
        Map<String, String> textures = new LinkedHashMap<>();
        textures.put("particle", model.particle);
        for (Part part : model) {
            for (String side : part.faces) {
                String texture = part.other.getOrDefault(side, part.texture);
                if (model.cased && Casing.has(texture)) {
                    textures.put("casing", casing.name);
                    continue;
                }
                textures.put(texture, switch (texture) {
                    case "lamp" -> model.cased ? "flux_conduit_wire_" + (on ? 2 : 0) : "gantry_lamp_" + (on ? "on" : "off");
                    case "monitor" -> machine + "_monitor_" + (on ? "on" : "off");
                    case "fire" -> "thermal_dynamo_fire_" + (on ? "on" : "off");
                    case "steel", "coil", "deck", "rubble" -> "machine_" + texture;
                    default -> texture.contains("_") ? texture : "gantry_" + texture;
                });
            }
        }
        StringBuilder json = new StringBuilder("{\n  \"parent\": \"minecraft:block/block\",\n  \"textures\": {");
        String comma = "";
        for (Map.Entry<String, String> texture : textures.entrySet()) {
            json.append(comma).append('"').append(texture.getKey()).append("\": \"scultech:block/").append(texture.getValue()).append('"');
            comma = ", ";
        }
        json.append("},\n");

        json.append("  \"elements\": [\n");
        comma = "";
        for (Part part : model) {
            json.append(comma).append("    {\"from\": ").append(list(part.from)).append(", \"to\": ").append(list(part.to));
            if (part.axis != null) json.append(", \"rotation\": {\"origin\": ").append(list(part.origin)).append(", \"axis\": \"").append(part.axis).append("\", \"angle\": ").append(number(part.angle)).append("}");
            if (part.light > 0) json.append(", \"light_emission\": ").append(part.light);
            json.append(", \"faces\": {");
            String between = "";
            for (String side : part.faces) {
                String texture = part.other.getOrDefault(side, part.texture);
                boolean cased = model.cased && Casing.has(texture);
                double[] uv = part.uv;
                if (cased) {
                    double[] seen = seen(side, part.from, part.to);
                    double[] whole = side.equals(part.wholeSide) ? seen(side, Arrays.copyOf(part.whole, 3), Arrays.copyOfRange(part.whole, 3, 6)) : seen;
                    uv = casing.uv(texture, seen, whole, part.flat && (side.equals("north") || side.equals("south")), open(side, part.faces, part.from, part.to));
                }
                json.append(between).append('"').append(side).append("\": {\"texture\": \"#").append(cased ? "casing" : texture).append('"');
                if (uv != null) json.append(", \"uv\": ").append(list(uv));
                json.append('}');
                between = ", ";
            }
            json.append("}}");
            comma = ",\n";
        }
        MachineKit.write("src/main/resources/assets/scultech/models/block/" + name + ".json", json + "\n  ]\n}\n");
    }

    /** At which edges (left, top, right, bottom) a face goes on in the next block: there the box ends at the border and has no side. */
    static boolean[] open(String side, List<String> faces, double[] from, double[] to) {
        String[] around = switch (side) {
            case "north" -> new String[] {"east", "up", "west", "down"};
            case "south" -> new String[] {"west", "up", "east", "down"};
            case "west" -> new String[] {"north", "up", "south", "down"};
            case "east" -> new String[] {"south", "up", "north", "down"};
            case "up" -> new String[] {"west", "north", "east", "south"};
            default -> new String[] {"west", "south", "east", "north"};
        };
        boolean[] open = new boolean[4];
        for (int i = 0; i < 4; i++) {
            int at = List.of(SIDES).indexOf(around[i]);
            open[i] = !faces.contains(around[i]) && (at % 2 == 0 ? from : to)[at / 2] % 16 == 0;
        }
        return open;
    }

    /** Left, top, right and bottom of a face for one who looks at it. */
    static double[] seen(String side, double[] from, double[] to) {
        return switch (side) {
            case "north" -> new double[] {16 - to[0], 16 - to[1], 16 - from[0], 16 - from[1]};
            case "south" -> new double[] {from[0], 16 - to[1], to[0], 16 - from[1]};
            case "west" -> new double[] {from[2], 16 - to[1], to[2], 16 - from[1]};
            case "east" -> new double[] {16 - to[2], 16 - to[1], 16 - from[2], 16 - from[1]};
            case "up" -> new double[] {from[0], from[2], to[0], to[2]};
            default -> new double[] {from[0], 16 - to[2], to[0], 16 - from[2]};
        };
    }

    /**
     * Two visible faces in the same plane, looking the same way, flicker. Parts that are turned by the same angle around the same point are compared with
     * each other, all others can only cross.
     */
    static void noFlicker(String name, List<Part> all) {
        List<String> found = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) for (int j = 0; j < i; j++) for (int f = 0; f < 6; f++) {
            Part a = all.get(i), b = all.get(j);
            int axis = f / 2;
            if (!same(a, b) || !a.faces.contains(SIDES[f]) || !b.faces.contains(SIDES[f])) continue;
            double plane = f % 2 == 0 ? a.from[axis] : a.to[axis];
            if (Math.abs(plane - (f % 2 == 0 ? b.from[axis] : b.to[axis])) > near) continue;
            double[] middle = new double[3];
            boolean apart = false;
            for (int k = 0; k < 3; k++) {
                double low = Math.max(a.from[k], b.from[k]), high = Math.min(a.to[k], b.to[k]);
                if (k != axis && high - low < 0.01) apart = true;
                middle[k] = (low + high) / 2;
            }
            middle[axis] = plane + (f % 2 == 0 ? -0.04 : 0.04);
            if (apart || all.stream().anyMatch(part -> { // buried in something else
                if (!same(part, a)) return false;
                for (int k = 0; k < 3; k++) if (middle[k] <= part.from[k] || middle[k] >= part.to[k]) return false;
                return true;
            })) continue;
            found.add(name + " flickers " + SIDES[f] + " at " + Arrays.toString(middle));
        }
        if (!found.isEmpty()) throw new IllegalStateException(String.join("\n", found));
    }

    /** Reaches all six sides of the block and goes beyond none. */
    private static void fills(String name, List<Part> all) {
        double[] low = {99, 99, 99}, high = {-99, -99, -99};
        for (Part part : all) for (int corner = 0; corner < 8; corner++) {
            double[] at = {corner % 2 == 0 ? part.from[0] : part.to[0], corner / 2 % 2 == 0 ? part.from[1] : part.to[1], corner / 4 == 0 ? part.from[2] : part.to[2]};
            if (part.axis != null) {
                int a = part.axis.equals("x") ? 1 : part.axis.equals("y") ? 2 : 0, b = (a + 1) % 3;
                double angle = Math.toRadians(part.angle), x = at[a] - part.origin[a], y = at[b] - part.origin[b];
                at[a] = part.origin[a] + x * Math.cos(angle) - y * Math.sin(angle);
                at[b] = part.origin[b] + x * Math.sin(angle) + y * Math.cos(angle);
            }
            for (int k = 0; k < 3; k++) {
                low[k] = Math.min(low[k], at[k]);
                high[k] = Math.max(high[k], at[k]);
            }
        }
        for (int k = 0; k < 3; k++) if (Math.abs(low[k]) > 1.0E-6 || Math.abs(high[k] - 16) > 1.0E-6) throw new IllegalStateException(name + " fills " + Arrays.toString(low) + " to " + Arrays.toString(high));
    }

    private static boolean same(Part a, Part b) {
        return a.axis == null ? b.axis == null : a.axis.equals(b.axis) && Math.abs(a.angle - b.angle) < 0.01 && Arrays.equals(a.origin, b.origin);
    }

    private static String list(double... values) {
        StringBuilder list = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) list.append(i == 0 ? "" : ", ").append(number(values[i]));
        return list + "]";
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "");
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }
}
