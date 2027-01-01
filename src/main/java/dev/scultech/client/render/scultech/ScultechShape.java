package dev.scultech.client.render.scultech;

import dev.scultech.client.render.silt.SiltShape.Piece;
import dev.scultech.client.render.silt.SiltShape.Use;
import dev.scultech.client.render.suit.SuitBox;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The SculTech suit as plain boxes, in the space and with the limbs of {@link dev.scultech.client.render.silt.SiltShape}: pixels, +y DOWN, -z the front, +x the player's left.
 * The right half is tech, the left half is sculk. Over the closed layer on the skin lie two shells. On head and body each goes all the way round, and tools/ScultechArt.java paints only
 * its own half of it: the sculk reaches a little under the edge of the plates, so the torn line between them never shows a gap, and no two faces lie in one plane.
 */
public final class ScultechShape {
    public static final int TEXTURE_SIZE = 128;
    /** What the alpha of the mask counts for each tick of the way on. */
    public static final int STEPS = 5;

    /** PLATE: slides in from outside as one piece. LIVING: breathes. SEAM: closes last, over both halves. */
    public enum Kind { UNDER, SCULK, TECH, PLATE, LIVING, SEAM }

    public enum Skin { DARK, IRON, COPPER, FLESH, CLAW, HEART }

    public record Box(Piece piece, Kind kind, Skin skin, Use use, float x, float y, float z, int w, int h, int d, float grow, @Nullable Tilt tilt, int u, int v) implements SuitBox {
        /** The middle of it around the limb, as if it were not turned. */
        public float cx() {
            return x + w / 2F + (tilt == null ? 0F : tilt.px());
        }

        public float cy() {
            return y + h / 2F + (tilt == null ? 0F : tilt.py());
        }

        public float cz() {
            return z + d / 2F + (tilt == null ? 0F : tilt.pz());
        }

        /** The tick at which a plate sits. */
        float locks() {
            return reach(piece, cy()) + 2F;
        }
    }

    public static final List<Box> BOXES;
    private static final List<Box> MAKING = new ArrayList<>();
    private static int u, v, rowHeight;

    /** Where the halves meet, in half pixels to the player's left, row by row: torn, not cut. As on the logo. */
    private static final int[] TORN = {0, 0, 1, 1, 0, -1, -1, 0, 1, 1, 0, -1, -2, -1, 0, 1, 1, 0, -1, -1, 0, 1, 0, -1, -1, 0, 1, 0, 0, 1, 2, 1, 0, -1, 0, 1, 1, 0, -1, -1, 0, 0};

    /** @param y of head or body, or of the top of the head: how far back; @param other on the back it is torn in another way */
    public static float seam(float y, boolean other) {
        int row = (int) Math.floor((y + 9F) * 2F);
        return TORN[Math.floorMod(other ? 3 * row + 17 : row, TORN.length)] * 0.5F;
    }

    /** The tick of {@link dev.scultech.form.SceneType#SCULTECH_DEPLOY} at which both halves get here: up the legs and the body, down the arms, and last the head. The locks of the scene say the same. */
    public static float reach(Piece piece, float y) {
        return switch (piece) {
            case LEFT_LEG, RIGHT_LEG -> 14F - y;
            case CHEST, PELVIS -> 27F - 1.1F * y;
            case LEFT_ARM, RIGHT_ARM -> 28F + 0.8F * y;
            case HEAD -> 35.5F - 1.1F * y;
        };
    }

    static {
        // Heights of the three layers, over the skin: every kind of limb a little higher than the last, or they flicker where they meet.
        all(Piece.HEAD, -4, -8, -4, 8, 8, 8, 0.16, 0.34, 0.52);
        all(Piece.CHEST, -4, 0, -2, 8, 7, 4, 0.135, 0.3, 0.47);
        all(Piece.PELVIS, -4, 7, -2, 8, 5, 4, 0.11, 0.25, 0.42);
        for (int wide = 4; wide >= 3; wide--) {
            Use use = wide == 4 ? Use.WIDE : Use.SLIM;
            add(Piece.LEFT_ARM, Kind.UNDER, Skin.DARK, use, -1, -2, -2, wide, 12, 4, 0.085, null);
            add(Piece.LEFT_ARM, Kind.SCULK, Skin.FLESH, use, -1, -2, -2, wide, 12, 4, 0.21, null);
            add(Piece.LEFT_ARM, Kind.LIVING, Skin.FLESH, use, -1.4, 4.2, -2.5, wide + 1, 4, 5, 0.03, null); // forearm
            add(Piece.LEFT_ARM, Kind.LIVING, Skin.FLESH, use, -1.3, -3.2, -2.6, wide + 1, 4, 5, 0.02, null); // the shoulder is higher than the other
            float out = wide - 4;
            add(Piece.LEFT_ARM, Kind.LIVING, Skin.FLESH, use, 0.4 + out, -4.3, -1.6, 3, 2, 3, 0, null);
            for (int i = 0; i < 3; i++) add(Piece.LEFT_ARM, Kind.LIVING, Skin.CLAW, use, -0.5, -0.4, -0.5, 1, 3, 1, -0.1, new SuitBox.Tilt(0.1F + i * (1.2F + 0.35F * out), 10F, -1.7F + 0.2F * i, 0.35F, 0F, -0.12F + 0.12F * i));
            add(Piece.RIGHT_ARM, Kind.UNDER, Skin.DARK, use, 1 - wide, -2, -2, wide, 12, 4, 0.085, null);
            add(Piece.RIGHT_ARM, Kind.TECH, Skin.IRON, use, 1 - wide, -2, -2, wide, 12, 4, 0.37, null);
            add(Piece.RIGHT_ARM, Kind.PLATE, Skin.IRON, use, -3.5, -1.4, -3, 4, 3, 6, 0.02, new SuitBox.Tilt(-0.9F - out, -2F, 0F, 0F, 0F, -0.1F)); // pauldron
            add(Piece.RIGHT_ARM, Kind.PLATE, Skin.COPPER, use, -3.05 - out, 0.5, -2.5, 2, 2, 5, 0.06, null); // the plate below it
            add(Piece.RIGHT_ARM, Kind.PLATE, Skin.IRON, use, 0.45 - wide, 4.6, -2.5, wide + 1, 4, 5, 0.1, null); // gauntlet
            add(Piece.RIGHT_ARM, Kind.PLATE, Skin.COPPER, use, -3.85 - out, 5.2, -1.5, 1, 3, 3, 0, null); // and the emitter on it
        }
        add(Piece.LEFT_LEG, Kind.UNDER, Skin.DARK, Use.ALL, -2, 0, -2, 4, 12, 4, 0.06, null);
        add(Piece.LEFT_LEG, Kind.SCULK, Skin.FLESH, Use.ALL, -2, 0, -2, 4, 12, 4, 0.17, null);
        add(Piece.LEFT_LEG, Kind.LIVING, Skin.FLESH, Use.ALL, -1.6, 4.9, -1.9, 4, 4, 5, 0.08, null); // one thick calf
        add(Piece.LEFT_LEG, Kind.LIVING, Skin.FLESH, Use.ALL, -1, 3.1, -2.8, 3, 2, 1, 0, null);
        add(Piece.LEFT_LEG, Kind.LIVING, Skin.FLESH, Use.ALL, -1.7, 10.15, -3.1, 4, 2, 5, 0.07, null);
        add(Piece.RIGHT_LEG, Kind.UNDER, Skin.DARK, Use.ALL, -2, 0, -2, 4, 12, 4, 0.06, null);
        add(Piece.RIGHT_LEG, Kind.TECH, Skin.IRON, Use.ALL, -2, 0, -2, 4, 12, 4, 0.33, null);
        add(Piece.RIGHT_LEG, Kind.PLATE, Skin.IRON, Use.ALL, -2.75, 0.9, -1.5, 1, 3, 3, 0, null); // thigh
        add(Piece.RIGHT_LEG, Kind.PLATE, Skin.COPPER, Use.ALL, -1.9, 4.2, -2.95, 3, 2, 1, 0.05, null); // knee
        add(Piece.RIGHT_LEG, Kind.PLATE, Skin.IRON, Use.ALL, -2.2, 6.7, -2.8, 4, 3, 1, 0, null); // shin
        add(Piece.RIGHT_LEG, Kind.PLATE, Skin.IRON, Use.ALL, -2.4, 10, -3, 4, 2, 5, 0.12, null); // boot

        add(Piece.CHEST, Kind.PLATE, Skin.IRON, Use.ALL, -4.35, 0.7, -3.25, 3, 4, 1, 0, null); // breast
        add(Piece.CHEST, Kind.PLATE, Skin.IRON, Use.ALL, -4.3, 0.5, 2.1, 3, 5, 1, 0, null); // shoulder blade
        add(Piece.CHEST, Kind.PLATE, Skin.COPPER, Use.ALL, -3.9, 1.4, 2.9, 2, 4, 2, 0, null); // thruster
        add(Piece.PELVIS, Kind.PLATE, Skin.COPPER, Use.ALL, -4.2, 9.1, -2.8, 3, 2, 1, 0, null); // belt
        add(Piece.PELVIS, Kind.PLATE, Skin.IRON, Use.ALL, -4.1, 8.6, 1.9, 3, 3, 1, 0, null);
        add(Piece.CHEST, Kind.LIVING, Skin.FLESH, Use.ALL, 1.3, 0.8, -2.95, 3, 3, 1, 0, null); // muscles over the ribs
        add(Piece.CHEST, Kind.LIVING, Skin.FLESH, Use.ALL, 1.9, 4.3, -2.75, 2, 2, 1, 0, null);
        add(Piece.CHEST, Kind.LIVING, Skin.FLESH, Use.ALL, 1, 0.3, 1.95, 3, 5, 1, 0.05, null); // the hump the tendrils come from
        add(Piece.PELVIS, Kind.LIVING, Skin.FLESH, Use.ALL, 1.2, 7.8, -2.65, 2, 3, 1, 0, null);

        add(Piece.HEAD, Kind.PLATE, Skin.IRON, Use.ALL, -4.6, -6.3, -4.95, 4, 1, 2, 0, null); // brow
        add(Piece.HEAD, Kind.PLATE, Skin.COPPER, Use.ALL, -2.15, -9, -4.7, 1, 3, 9, 0.02, null); // crest
        add(Piece.HEAD, Kind.PLATE, Skin.COPPER, Use.ALL, -4.7, -2.6, -4.85, 2, 2, 3, 0, null); // cheek
        add(Piece.HEAD, Kind.PLATE, Skin.IRON, Use.ALL, -5.05, -5.6, -1.2, 1, 3, 3, 0, null); // ear
        add(Piece.HEAD, Kind.LIVING, Skin.FLESH, Use.ALL, 0.9, -8.75, -2.6, 3, 1, 5, 0, null); // bulges of the skull
        add(Piece.HEAD, Kind.LIVING, Skin.FLESH, Use.ALL, 3.75, -6.9, -1.4, 1, 4, 4, 0, null);
        add(Piece.HEAD, Kind.LIVING, Skin.FLESH, Use.ALL, 1.4, -1.4, -4.7, 2, 1, 1, 0.1, null);

        // Where one grows into the other: the heart, and fingers of sculk that hold the plates.
        add(Piece.CHEST, Kind.SEAM, Skin.HEART, Use.ALL, -1.5, 2, -3.7, 3, 3, 1, 0, null);
        add(Piece.CHEST, Kind.SEAM, Skin.FLESH, Use.ALL, -3, 1.05, -3.6, 4, 1, 1, -0.18, null);
        add(Piece.CHEST, Kind.SEAM, Skin.FLESH, Use.ALL, -2.3, 5.5, -2.95, 4, 1, 1, -0.16, null);
        add(Piece.CHEST, Kind.SEAM, Skin.FLESH, Use.ALL, -2.9, 1, 2.4, 4, 1, 1, -0.14, null);
        add(Piece.CHEST, Kind.SEAM, Skin.FLESH, Use.ALL, -2.1, 4, 2.45, 4, 1, 1, -0.17, null);
        add(Piece.PELVIS, Kind.SEAM, Skin.FLESH, Use.ALL, -2.5, 9.7, -3.05, 4, 1, 1, -0.15, null);
        add(Piece.PELVIS, Kind.SEAM, Skin.FLESH, Use.ALL, -2, 8.9, 2.1, 4, 1, 1, -0.13, null);
        add(Piece.HEAD, Kind.SEAM, Skin.FLESH, Use.ALL, -2.7, -9.1, -2.2, 4, 1, 1, -0.11, null);
        add(Piece.HEAD, Kind.SEAM, Skin.FLESH, Use.ALL, -2.6, -9.1, 1.4, 4, 1, 1, -0.14, null);
        add(Piece.HEAD, Kind.SEAM, Skin.FLESH, Use.ALL, -2.3, -2.3, -4.95, 3, 1, 1, -0.12, null);
        add(Piece.HEAD, Kind.SEAM, Skin.FLESH, Use.ALL, -2.7, -5, 3.75, 4, 1, 1, -0.12, null);
        BOXES = List.copyOf(MAKING);
    }

    /** What a body with such arms wears. */
    public static List<Box> worn(boolean slim) {
        return BOXES.stream().filter(box -> box.use != (slim ? Use.WIDE : Use.SLIM)).toList();
    }

    private static void all(Piece piece, double x, double y, double z, int w, int h, int d, double under, double sculk, double tech) {
        add(piece, Kind.UNDER, Skin.DARK, Use.ALL, x, y, z, w, h, d, under, null);
        add(piece, Kind.SCULK, Skin.FLESH, Use.ALL, x, y, z, w, h, d, sculk, null);
        add(piece, Kind.TECH, Skin.IRON, Use.ALL, x, y, z, w, h, d, tech, null);
    }

    /** Shelf packing, as for the others. */
    private static void add(Piece piece, Kind kind, Skin skin, Use use, double x, double y, double z, int w, int h, int d, double grow, SuitBox.@Nullable Tilt tilt) {
        int width = 2 * (d + w), height = d + h;
        if (u + width > TEXTURE_SIZE) {
            u = 0;
            v += rowHeight;
            rowHeight = 0;
        }
        MAKING.add(new Box(piece, kind, skin, use, (float) x, (float) y, (float) z, w, h, d, (float) grow, tilt, u, v));
        u += width;
        rowHeight = Math.max(rowHeight, height);
        if (v + rowHeight > TEXTURE_SIZE) throw new IllegalStateException("texture is full");
    }

    private ScultechShape() {}
}
