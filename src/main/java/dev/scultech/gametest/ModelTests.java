package dev.scultech.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.scultech.SculTech;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Faces of a block model that lie in one plane flicker: whichever is drawn on top changes from pixel to pixel. */
final class ModelTests {
    private static final String[] FACES = {"west", "east", "down", "up", "north", "south"};
    /** In pixels. Closer than this and it flickers from a few blocks away. */
    private static final double APART = 0.05;

    private record Box(double[] from, double[] to, JsonObject faces, String turn) {
        double plane(int face) {
            return (face % 2 == 0 ? from : to)[face / 2];
        }
    }

    static void add(Tests tests) {
        tests.test("models_do_not_flicker", 40, ModelTests::flicker);
    }

    private static void flicker(GameTestHelper helper) {
        TreeSet<String> models = new TreeSet<>();
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
            if (id.getNamespace().equals(SculTech.MODID) && read("blockstates/" + id.getPath()) instanceof JsonObject states) models(states, models);
        }
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals(SculTech.MODID) && read("items/" + id.getPath()) instanceof JsonObject item) models(item, models);
        }
        helper.assertTrue(models.size() > 20, "found the models: " + models);
        List<String> found = new ArrayList<>();
        for (String model : models) {
            JsonObject json = read("models/" + Identifier.parse(model).getPath());
            if (json != null && json.has("elements")) check(model, json.getAsJsonArray("elements"), found);
        }
        // A pipe draws its end over the arm that leads there.
        for (String pipe : List.of("item_pipe", "fluid_pipe", "flux_conduit")) {
            String glow = pipe.equals("flux_conduit") ? "_0" : "";
            for (String[] pair : new String[][] {{"_north" + glow, "_in"}, {"_north" + glow, "_out"}, {"_z" + glow, "_in"}, {"_z" + glow, "_out"}, {"_node" + glow, "_off"}}) {
                JsonArray together = new JsonArray();
                for (String part : pair) together.addAll(read("models/block/" + pipe + part).getAsJsonArray("elements"));
                check(pipe + String.join(" with ", pair), together, found);
            }
        }
        helper.assertTrue(found.isEmpty(), found.size() + " flickering faces: " + String.join("; ", found.subList(0, Math.min(8, found.size()))));
        helper.succeed();
    }

    private static void models(JsonElement in, TreeSet<String> out) {
        if (in instanceof JsonArray array) array.forEach(e -> models(e, out));
        if (!(in instanceof JsonObject object)) return;
        for (var entry : object.entrySet()) {
            if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive()) out.add(entry.getValue().getAsString());
            else models(entry.getValue(), out);
        }
    }

    private static void check(String model, JsonArray elements, List<String> found) {
        List<Box> boxes = new ArrayList<>();
        for (JsonElement e : elements) {
            JsonObject o = e.getAsJsonObject();
            boxes.add(new Box(numbers(o, "from"), numbers(o, "to"), o.getAsJsonObject("faces"), o.has("rotation") ? o.get("rotation").toString() : ""));
        }
        for (int i = 0; i < boxes.size(); i++) for (int j = 0; j < i; j++) for (int face = 0; face < 6; face++) {
            Box a = boxes.get(i), b = boxes.get(j);
            if (!a.turn.equals(b.turn) || !a.faces.has(FACES[face]) || !b.faces.has(FACES[face]) || Math.abs(a.plane(face) - b.plane(face)) >= APART) continue;
            double[] seen = seen(boxes, a, b, face);
            if (seen != null) found.add(model + " " + FACES[face] + " at " + Arrays.toString(seen));
        }
    }

    /** A point where both faces lie open, or null. What is buried in a third box does not matter. */
    private static double @Nullable [] seen(List<Box> boxes, Box a, Box b, int face) {
        int axis = face / 2, u = (axis + 1) % 3, v = (axis + 2) % 3;
        double lowU = Math.max(a.from[u], b.from[u]), highU = Math.min(a.to[u], b.to[u]), lowV = Math.max(a.from[v], b.from[v]), highV = Math.min(a.to[v], b.to[v]);
        if (highU - lowU < 0.01 || highV - lowV < 0.01) return null;
        for (int i = 0; i < 100; i++) {
            double[] at = new double[3];
            at[axis] = a.plane(face) + (face % 2 == 0 ? -0.06 : 0.06);
            at[u] = lowU + (highU - lowU) * (i % 10 + 0.5) / 10;
            at[v] = lowV + (highV - lowV) * (i / 10 + 0.5) / 10;
            if (boxes.stream().noneMatch(box -> box.turn.equals(a.turn) && inside(box, at))) return at;
        }
        return null;
    }

    private static boolean inside(Box box, double[] at) {
        for (int k = 0; k < 3; k++) if (at[k] <= box.from[k] || at[k] >= box.to[k]) return false;
        return true;
    }

    private static double[] numbers(JsonObject object, String key) {
        return object.getAsJsonArray(key).asList().stream().mapToDouble(JsonElement::getAsDouble).toArray();
    }

    private static @Nullable JsonObject read(String path) {
        try (var in = ModelTests.class.getResourceAsStream("/assets/" + SculTech.MODID + "/" + path + ".json")) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private ModelTests() {}
}
