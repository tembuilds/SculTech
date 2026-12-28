import java.util.ArrayList;
import java.util.List;

/** The Ichor Tank and the Fluid Tank: glass, models, block states and items. The frames use the textures of the cradle and of the gantry. Run with: bash tools/tank_art.sh */
public final class TankArt {
    public static void main(String[] args) throws Exception {
        // Cut out, not translucent, so that the fluid behind it never fades with it. The marks are at 25, 50 and 75 percent.
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> {
            if ((y == 5 || y == 11) && x == 12 || y == 8 && x > 10 && x < 13) return 0xFFA9D3D2;
            return pane(x, y, 2);
        }), "block/tank_glass");
        CradleArt.save(CradleArt.paint(16, 16, (x, y) -> pane(x, y, 3)), "block/tank_lid");
        tank("ichor_tank", "incubation_cradle_flesh", "incubation_cradle_bone", "incubation_cradle_rim");
        tank("fluid_tank", "gantry_iron", "gantry_iron", "gantry_copper");
    }

    /** Edges, lit from the upper left, and two short streaks. */
    private static int pane(int x, int y, int from) {
        int to = 15 - from;
        if (x < from || y < from || x > to || y > to) return 0;
        if (x == from || y == from) return CradleArt.hash(x, y, 3) > 0.15 ? 0xFFA9D3D2 : 0;
        if (x == to || y == to) return CradleArt.hash(x, y, 4) > 0.15 ? 0xFF4F7C80 : 0;
        return x + y == 10 && x > 3 && x < 8 || x + y == 13 && x > 5 && x < 8 ? 0xFFD8F2F0 : 0;
    }

    /** body: floor and upper ring. post: the four posts. trim: what holds them at the corners. The inside is 1.5 to 14.5 wide and 2 to 14.2 high, as in TankRenderer. */
    private static void tank(String name, String body, String post, String trim) throws Exception {
        List<CradleArt.Element> e = new ArrayList<>();
        e.add(CradleArt.box(0.5, 0.05, 0.5, 15.5, 2, 15.5, "body", "body"));
        e.add(CradleArt.box(0.5, 14, 0.5, 15.5, 15.75, 3, "body", "body"));
        e.add(CradleArt.box(0.5, 14, 13, 15.5, 15.75, 15.5, "body", "body"));
        e.add(CradleArt.box(0.5, 14, 3, 3, 15.75, 13, "body", "body"));
        e.add(CradleArt.box(13, 14, 3, 15.5, 15.75, 13, "body", "body"));
        e.addAll(CradleArt.around(CradleArt.box(0, 0, 0, 3.5, 2.75, 3.5, "trim", "trim")));
        e.addAll(CradleArt.around(CradleArt.box(0, 13.25, 0, 3.5, 16, 3.5, "trim", "trim")));
        e.addAll(CradleArt.around(CradleArt.box(0.25, 2, 0.25, 2, 14, 2, "post", "post")));
        e.addAll(CradleArt.around(CradleArt.box(0, 7, 0, 2.5, 9, 2.5, "trim", "trim")));
        e.add(new CradleArt.Element(new double[] {1, 2, 1}, new double[] {15, 14, 15}, "glass", "glass", CradleArt.SIDES, null));
        e.add(new CradleArt.Element(new double[] {3, 15, 3}, new double[] {13, 15, 13}, "lid", "lid", "up", null));
        CradleArt.noFlicker(name, e);
        CradleArt.write("models/block/" + name + ".json", """
                {
                  "parent": "minecraft:block/block",
                  "textures": {"particle": "scultech:block/%3$s", "body": "scultech:block/%1$s", "post": "scultech:block/%2$s", "trim": "scultech:block/%3$s",
                    "glass": "scultech:block/tank_glass", "lid": "scultech:block/tank_lid"},
                  "elements": [
                """.formatted(body, post, trim) + String.join(",\n", e.stream().map(CradleArt.Element::json).toList()) + "\n  ]\n}\n");
        CradleArt.write("blockstates/" + name + ".json", "{\n  \"variants\": {\"\": {\"model\": \"scultech:block/" + name + "\"}}\n}\n");
        CradleArt.write("items/" + name + ".json", """
                {
                  "model": {"type": "minecraft:composite", "models": [
                    {"type": "minecraft:model", "model": "scultech:block/%1$s"},
                    {"type": "minecraft:special", "base": "scultech:block/%1$s", "model": {"type": "scultech:tank"}}
                  ]}
                }
                """.formatted(name));
    }

    private TankArt() {}
}
