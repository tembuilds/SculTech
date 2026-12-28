package dev.scultech.client.render.rivet;

import dev.scultech.client.render.rivet.RivetShape.Box;
import dev.scultech.client.render.rivet.RivetShape.Builder;
import dev.scultech.client.render.rivet.RivetShape.Material;
import java.util.List;

/**
 * The moving parts of the gantry as plain boxes, like {@link RivetShape}. 16 pixels = 1 block, +y is DOWN, so that the painted light comes from
 * above. Every part turns around its own origin.
 */
public final class ArmShape {
    public static final int TEXTURE_SIZE = 128;
    /** Each of the two bones, and from the wrist to between the tips of the jaws. */
    public static final float BONE = 1.6F, HAND = 0.4F;
    /** Shoulder above the floor of the pad. */
    public static final float SHOULDER = 2.6F;

    public enum Part {
        /** On top of the column, turns left and right. The shoulder is its origin. */
        TURRET,
        /** From the shoulder at the origin up to the elbow at y = -25.6. */
        UPPER,
        /** From the elbow at the origin down to the wrist at y = 25.6. */
        FORE,
        /** From the wrist at the origin along +y. The jaws and the nozzle belong to it. */
        HAND, JAW, NOZZLE,
        /** Flame at the tip of the nozzle, around its origin. */
        FLAME,
        /** Along +y. */
        PISTON_BARREL, PISTON_ROD,
        /** The pad: one half of the foot clamps (front), the ring that lifts the belt, and what it stands on (length 1). */
        CLAMP, LIFT, LIFT_ROD,
        /** Where an arm is missing. */
        MARK,
        CORE
    }

    public static final List<Box> BOXES = build();

    private static List<Box> build() {
        Builder b = new Builder(TEXTURE_SIZE);
        b.add(Part.TURRET, Material.DARK, -5, 4, -5, 10, 3, 10, 0, false);
        b.add(Part.TURRET, Material.COPPER, -4, 3, -4, 8, 1, 8, 0.2, false);
        b.add(Part.TURRET, Material.IRON, 2.6, -3, -3, 2, 7, 6, 0, true); // cheeks on both sides of the upper arm
        b.add(Part.TURRET, Material.IRON, -4.6, -3, -3, 2, 7, 6, 0, true);
        b.add(Part.TURRET, Material.COPPER, -5, -1, -1, 10, 2, 2, 0.35, false); // hinge pin

        b.add(Part.UPPER, Material.DARK, -2, -23, -2, 4, 24, 4, 0, false);
        b.add(Part.UPPER, Material.IRON, -2, -14, -2, 4, 10, 4, 0.6, true); // shell
        b.add(Part.UPPER, Material.COPPER, -2, -4, -2, 4, 1, 4, 0.8, false);
        b.add(Part.UPPER, Material.COPPER, -2, -16, -2, 4, 1, 4, 0.7, false);
        b.add(Part.UPPER, Material.IRON, 2, -28, -2, 1, 7, 4, 0.1, true); // fork around the elbow
        b.add(Part.UPPER, Material.IRON, -3, -28, -2, 1, 7, 4, 0.1, true);
        b.add(Part.UPPER, Material.COPPER, -4, -27, -1, 8, 2, 2, 0.1, false);

        b.add(Part.FORE, Material.DARK, -2, -2, -2, 4, 4, 4, -0.1, false); // elbow drum
        b.add(Part.FORE, Material.IRON, -2, 2, -2, 4, 11, 4, 0.1, true);
        b.add(Part.FORE, Material.COPPER, -2, 13, -2, 4, 2, 4, 0.35, true);
        b.add(Part.FORE, Material.DARK, -1, 15, -1, 2, 9, 2, 0.3, false);
        b.add(Part.FORE, Material.GLOW, -1, 5, 2, 2, 5, 1, -0.1, false); // work lamps, front and back
        b.add(Part.FORE, Material.GLOW, -1, 5, -3, 2, 5, 1, -0.1, false);
        b.add(Part.FORE, Material.COPPER, -1, 23, -1, 2, 2, 2, 0.6, false);

        b.add(Part.HAND, Material.DARK, -1, -1, -1, 2, 2, 2, 0.4, false);
        b.add(Part.HAND, Material.COPPER, -2, 1, -2, 4, 2, 4, 0.1, true);
        b.add(Part.HAND, Material.IRON, -6, 2, -1, 12, 1, 2, 0, false); // the rail the jaws slide on
        b.add(Part.HAND, Material.GLOW, -1, 1, 1, 2, 2, 2, -0.3, false); // the eye
        b.add(Part.JAW, Material.COPPER, 0, 1, -1, 2, 2, 2, 0.3, false); // inner side at x = 0, the left one is turned around
        b.add(Part.JAW, Material.IRON, 0, 3, -1, 1, 4, 2, 0, false);
        b.add(Part.JAW, Material.DARK, 0, 6, -1, 1, 1, 2, 0.12, false); // rubber tip
        b.add(Part.NOZZLE, Material.COPPER, -1, 2, -1, 2, 2, 2, -0.2, false);
        b.add(Part.NOZZLE, Material.DARK, -1, 4, -1, 2, 2, 2, -0.55, false);
        b.add(Part.FLAME, Material.GLOW, -1, -1, -1, 2, 2, 2, -0.35, false);

        b.add(Part.PISTON_BARREL, Material.COPPER, -1, 0, -1, 2, 9, 2, 0, false);
        b.add(Part.PISTON_ROD, Material.IRON, -1, 0, -1, 2, 10, 2, -0.45, false);

        b.add(Part.CLAMP, Material.IRON, -5, -1, -8, 10, 1, 2, 0, false); // low, so that the boots stay in sight
        b.add(Part.CLAMP, Material.COPPER, -4, -2, -7, 3, 2, 1, 0.1, false);
        b.add(Part.CLAMP, Material.COPPER, 1, -2, -7, 3, 2, 1, 0.1, false);
        b.add(Part.LIFT, Material.DARK, -7, 0, -7, 14, 1, 2, 0, false);
        b.add(Part.LIFT, Material.DARK, -7, 0, 5, 14, 1, 2, 0, false);
        b.add(Part.LIFT, Material.COPPER, -7, 0, -5, 2, 1, 10, 0, false);
        b.add(Part.LIFT, Material.COPPER, 5, 0, -5, 2, 1, 10, 0, false);
        b.add(Part.LIFT, Material.GLOW, -2, 0, -8, 4, 1, 1, 0, false);
        b.add(Part.LIFT_ROD, Material.IRON, -1, 0, -1, 2, 16, 2, -0.3, false);

        b.add(Part.MARK, Material.GLOW, -7, -1, -7, 14, 1, 1, 0, false);
        b.add(Part.MARK, Material.GLOW, -7, -1, 6, 14, 1, 1, 0, false);
        b.add(Part.MARK, Material.GLOW, -7, -1, -6, 1, 1, 12, 0, false);
        b.add(Part.MARK, Material.GLOW, 6, -1, -6, 1, 1, 12, 0, false);

        b.add(Part.CORE, Material.DARK, -2, -2, -2, 4, 4, 4, 0, false);
        b.add(Part.CORE, Material.GLOW, -1, -1, -3, 2, 2, 6, 0.1, false);
        b.add(Part.CORE, Material.COPPER, -2, -3, -2, 4, 1, 4, 0.3, false);
        b.add(Part.CORE, Material.COPPER, -2, 2, -2, 4, 1, 4, 0.3, false);
        return List.copyOf(b.boxes);
    }

    private ArmShape() {}
}
