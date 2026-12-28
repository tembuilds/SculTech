import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.scultech.client.render.rivet.ArmShape;
import dev.scultech.client.render.rivet.RivetShape;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The look of the gantry pad and its arms: their shapes from tools/models, the metal of the machines ({@link Casing}), the light of the conduits.
 * Not part of the mod. Run with: bash tools/gantry_art.sh
 */
public final class GantryArt {
    private static final String[] STATES = {"off", "idle", "on"};
    private static final int[][] RING = {{0x2E1A0C, 0x4A2B12, 0x63401D}, {0x8A4A14, 0xB8691B, 0xD98324}, {0xD96F12, 0xF08A1E, 0xFFB23E, 0xFFE08A, 0xFFF6D0}};
    private static final int FRAMES = 8;

    public static void main(String[] args) throws Exception {
        Casing casing = new Casing("gantry_casing");
        for (int light = 0; light < 3; light++) model(casing, "block/gantry_pad_" + STATES[light], light);
        for (String part : new String[] {"bottom", "middle", "top"}) model(casing, "block/gantry_arm_" + part, 1);
        model(casing, "item/gantry_arm", 1);
        casing.save();
        MachineArt.save(deck(), "block/gantry_pad_top");
        for (int light = 0; light < 3; light++) ring(light);
        monitor();
        arms();
    }

    /** The same boxes with other pictures. light: 0 to 2, as the conduit. */
    private static void model(Casing casing, String name, int light) throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(Path.of("tools/models/" + name.replace('/', '_') + ".json"))).getAsJsonObject(), textures = model.getAsJsonObject("textures");
        for (String metal : new String[] {"iron", "copper", "dark", "plate"}) textures.remove(metal);
        textures.addProperty("casing", "scultech:block/" + casing.name);
        textures.addProperty("lamp", "scultech:block/flux_conduit_wire_" + light);
        for (JsonElement element : model.getAsJsonArray("elements")) {
            JsonObject box = element.getAsJsonObject(), faces = box.getAsJsonObject("faces");
            double[] from = numbers(box, "from"), to = numbers(box, "to");
            for (String side : faces.keySet()) {
                JsonObject face = faces.getAsJsonObject(side);
                String texture = face.get("texture").getAsString().substring(1);
                if (!Casing.has(texture)) continue;
                double[] seen = MachineModels.seen(side, from, to);
                JsonArray uv = new JsonArray();
                for (double value : casing.uv(texture, seen, seen, false, MachineModels.open(side, List.copyOf(faces.keySet()), from, to))) uv.add(value);
                face.addProperty("texture", "#casing");
                face.add("uv", uv);
            }
        }
        List<String> boxes = new ArrayList<>();
        for (JsonElement box : model.remove("elements").getAsJsonArray()) boxes.add("    " + box);
        String head = model.toString();
        MachineKit.write("src/main/resources/assets/scultech/models/" + name + ".json", head.substring(0, head.length() - 1) + ",\n  \"elements\": [\n" + String.join(",\n", boxes) + "\n  ]\n}\n");
    }

    private static double[] numbers(JsonObject box, String key) {
        return box.getAsJsonArray(key).asList().stream().mapToDouble(JsonElement::getAsDouble).toArray();
    }

    /** Stripes in the corners, an iron rim, a groove for the ring, a grating, and two feet to show where to stand. Seen: 2 to 14. */
    private static BufferedImage deck() {
        String[] feet = {"......", ".54...", ".43...", ".43...", ".32...", "..3...", ".42..."};
        int[] iron = MachineKit.Mat.IRON.colours, dark = MachineKit.Mat.DARK.colours, copper = MachineKit.Mat.COPPER.colours;
        BufferedImage image = ArtMaker.image(16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double r = ArtMaker.fromMiddle(x, y);
            boolean lit = x + y < 15;
            int colour = r > 6.4 ? Math.floorMod(x + y, 4) < 2 ? lit ? 0xFFB23E : 0xD98324 : 0x181B20
                    : r > 6 ? iron[lit ? x == 7 || y == 7 ? 5 : 4 : 1] : r > 4.9 ? 0x0A0B0E : (x + y) % 2 == 0 ? dark[lit ? 5 : 4] : dark[1];
            image.setRGB(x, y, 0xFF000000 | colour);
        }
        for (int y = 0; y < feet.length; y++) for (int x = 0; x < 3; x++) {
            char c = feet[y].charAt(x);
            if (c == '.') continue;
            image.setRGB(4 + x, 4 + y, 0xFF000000 | copper[c - '0']);
            image.setRGB(11 - x, 4 + y, 0xFF000000 | copper[c - '0']);
        }
        return image;
    }

    /** Four pieces of light in the groove. At work it runs from the front to the back. */
    private static void ring(int light) throws Exception {
        int frames = light == 2 ? FRAMES : 1;
        BufferedImage image = new BufferedImage(16, 16 * frames, BufferedImage.TYPE_INT_ARGB);
        int[] inks = RING[light];
        for (int f = 0; f < frames; f++) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double r = ArtMaker.fromMiddle(x, y);
                if (r <= 4.9 || r > 6 || x == y || x + y == 15) continue;
                double value = light == 2 ? 0.5 + 0.5 * Math.cos((y / 16.0 - f / (double) FRAMES) * 2 * Math.PI) : x + y < 15 ? 0.9 : 0.5;
                image.setRGB(x, f * 16 + y, ArtMaker.pick(inks, value));
            }
            for (int x : new int[] {7, 8}) image.setRGB(x, f * 16 + 3, 0xFF000000 | inks[inks.length - 1]); // which way is the front
        }
        MachineArt.save(image, "block/gantry_pad_ring_" + STATES[light]);
        if (light == 2) animate("gantry_pad_ring_on", ", \"interpolate\": true");
    }

    /** At work the readings beside the small suit move, as on the other machines. */
    private static void monitor() throws Exception {
        BufferedImage still = ArtMaker.monitor(2), image = new BufferedImage(32, 32 * FRAMES, BufferedImage.TYPE_INT_ARGB);
        for (int f = 0; f < FRAMES; f++) {
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) image.setRGB(x, f * 32 + y, still.getRGB(x, y));
            for (int row = 0; row < 3; row++) {
                int left = 2 + (int) (3.9 * Math.abs(Math.sin((f / (double) FRAMES + row * 0.31) * Math.PI))), right = 1 + (f / 2 + row) % 5;
                for (int i = 0; i < 5; i++) {
                    image.setRGB(1 + i, f * 32 + 1 + row * 2, i < left ? 0xFF7FF0FF : 0xFF12404F);
                    image.setRGB(16 + i, f * 32 + 1 + row * 2, i < right ? 0xFFFFB23E : 0xFF4A2B12);
                }
            }
        }
        MachineArt.save(image, "block/gantry_monitor_on");
        animate("gantry_monitor_on", "");
    }

    private static void animate(String texture, String more) throws Exception {
        MachineKit.write("src/main/resources/assets/scultech/textures/block/" + texture + ".png.mcmeta", "{\n  \"animation\": {\"frametime\": 3" + more + "}\n}\n");
    }

    /** The parts of the arm that move. Their sheet has two pixels per 1/16 block; the metal is painted as coarse as on the blocks. */
    private static void arms() throws Exception {
        int s = ArtMaker.S, size = ArmShape.TEXTURE_SIZE * s, seed = 0;
        BufferedImage base = ArtMaker.image(size), glow = ArtMaker.image(size);
        for (RivetShape.Box b : ArmShape.BOXES) {
            int u = b.u(), v = b.v(), w = b.w(), h = b.h(), d = b.d();
            int[][] faces = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}};
            String metal = switch (b.material()) {
                case IRON -> b.rivets() ? "plate" : "iron";
                case COPPER -> "copper";
                case DARK, GLOW -> "dark";
            };
            for (int[] f : faces) {
                int variant = seed++ % 3;
                for (int y = 0; y < f[3] * s; y++) for (int x = 0; x < f[2] * s; x++) {
                    int px = x / s, py = y / s, at = Math.min(Math.min(px, f[2] - 1 - px), Math.min(py, f[3] - 1 - py));
                    boolean lamp = b.material() == RivetShape.Material.GLOW;
                    base.setRGB(f[0] * s + x, f[1] * s + y, 0xFF000000 | (lamp ? at > 0 ? 0x63401D : 0x4A2B12 : Casing.metal(metal, px, py, f[2], f[3], variant)));
                    if (lamp) glow.setRGB(f[0] * s + x, f[1] * s + y, 0xFF000000 | (at > 0 || Math.min(f[2], f[3]) < 3 ? 0xFFE08A : 0xFFB23E));
                }
            }
        }
        for (int i = 1; i <= 4; i++) base.setRGB(size - 1 - i % 2, size - 1 - i / 3, 0xFFFFFFFF); // plain white, for the cables
        MachineArt.save(base, "entity/gantry");
        MachineArt.save(glow, "entity/gantry_glow");
    }
}
