import dev.scultech.client.render.suit.*;
import dev.scultech.client.render.silt.SiltShape;
import dev.scultech.client.render.starling.StarlingShape;
import dev.scultech.client.render.rivet.RivetShape;
import java.util.*;

/** Lists faces of a suit that lie in one plane, look the same way and overlap, on a standing player: those flicker. Tilted boxes are left out. bash tools/flat_check.sh */
public final class FlatCheck {
    record Cube(String name, double[] a, double[] b) {}

    public static void main(String[] args) {
        Map<String, List<? extends SuitBox>> suits = new LinkedHashMap<>();
        suits.put("STARLING", StarlingShape.BOXES);
        suits.put("RIVET", RivetShape.BOXES);
        suits.put("SILT in a machine", SiltShape.BOXES);
        for (boolean slim : new boolean[] {false, true}) for (int level = 0; level <= 10; level++) {
            List<SuitBox> worn = new ArrayList<>(SiltShape.worn(slim, true, 1F)); // the closed layer, and what the reserve lays over it
            if (level > 0) worn.addAll(SiltShape.worn(slim, false, level / 10F));
            suits.put("SILT " + (slim ? "slim " : "wide ") + level, worn);
        }
        for (boolean slim : new boolean[] {false, true}) suits.put("SCULTECH " + (slim ? "slim" : "wide"), dev.scultech.client.render.scultech.ScultechShape.worn(slim));
        suits.forEach((name, boxes) -> {
            List<Cube> cubes = new ArrayList<>();
            for (SuitBox box : boxes) {
                if (box.tilt() != null || !(box.piece() instanceof SuitPiece piece)) continue;
                double[] p = switch (piece.limb()) { case LEFT_LEG -> new double[] {1.9, 12, 0}; case RIGHT_LEG -> new double[] {-1.9, 12, 0};
                    case LEFT_ARM -> new double[] {5, 2, 0}; case RIGHT_ARM -> new double[] {-5, 2, 0}; default -> new double[3]; };
                double g = SuitPlates.grow(box);
                cubes.add(new Cube(box.piece() + " " + box.x() + "," + box.y() + "," + box.z() + " " + box.w() + "x" + box.h() + "x" + box.d() + " +" + box.grow(),
                        new double[] {p[0] + box.x() - g, p[1] + box.y() - g, p[2] + box.z() - g},
                        new double[] {p[0] + box.x() + box.w() + g, p[1] + box.y() + box.h() + g, p[2] + box.z() + box.d() + g}));
            }
            System.out.println(name);
            for (int i = 0; i < cubes.size(); i++) for (int j = i + 1; j < cubes.size(); j++) for (int axis = 0; axis < 3; axis++) for (int side = 0; side < 2; side++) {
                Cube one = cubes.get(i), two = cubes.get(j);
                double p = side == 0 ? one.a[axis] : one.b[axis], q = side == 0 ? two.a[axis] : two.b[axis];
                if (Math.abs(p - q) > 0.021) continue;
                int u = (axis + 1) % 3, v = (axis + 2) % 3;
                double u0 = Math.max(one.a[u], two.a[u]), u1 = Math.min(one.b[u], two.b[u]), v0 = Math.max(one.a[v], two.a[v]), v1 = Math.min(one.b[v], two.b[v]);
                if (u1 - u0 < 0.01 || v1 - v0 < 0.01) continue;
                // Seen anywhere? Look for a point of the shared area that no third box covers.
                boolean seen = false;
                for (int s = 0; s < 24 && !seen; s++) for (int t = 0; t < 24 && !seen; t++) {
                    double[] at = new double[3];
                    at[axis] = p + (side == 0 ? -0.022 : 0.022);
                    at[u] = u0 + (u1 - u0) * (s + 0.5) / 24;
                    at[v] = v0 + (v1 - v0) * (t + 0.5) / 24;
                    seen = cubes.stream().noneMatch(c -> at[0] > c.a[0] && at[0] < c.b[0] && at[1] > c.a[1] && at[1] < c.b[1] && at[2] > c.a[2] && at[2] < c.b[2]);
                }
                if (seen) System.out.printf(Locale.ROOT, "  %s%s: %s | %s  (%.2f x %.2f)%n", side == 0 ? "-" : "+", "xyz".charAt(axis), one.name, two.name, u1 - u0, v1 - v0);
            }
        });
    }
}
