package dev.scultech.client.render.starling;

import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.suit.SuitBox;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.BodyPart;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The STARLING as plain boxes, like RivetShape and in the same space: 16 pixels = 1 block, +y DOWN, -z the front, +x the player's left, around
 * the pivot of the limb. tools/StarlingArt.java paints the texture from the same table.
 *
 * <p>Pale shells over a graphite frame. What makes it a bird are the slanted parts: feathers swept back from shoulders, back, calves and helmet.
 */
public final class StarlingShape {
    public static final int TEXTURE_SIZE = 256;

    /** SHELL takes the first colour, FRAME the second, GLOW the third. DARK is glass and nozzles and stays as it is. */
    public enum Material { SHELL, FRAME, DARK, GLOW }

    /** The eight parts that fly, in the order the gantry welds them. */
    public enum Piece implements SuitPiece {
        LEFT_LEG(Limb.LEFT_LEG, BodyPart.LEFT_LEG, 2.6F, 6.5F, 0, 23, 14, -1, true),
        RIGHT_LEG(Limb.RIGHT_LEG, BodyPart.RIGHT_LEG, -2.6F, 6.5F, 0, -23, 14, -1, false),
        PELVIS(Limb.BODY, BodyPart.PELVIS, 0, 11, 0, 0, 23.2F, 0, true),
        CHEST(Limb.BODY, BodyPart.CHEST, 0, 3, -3.6F, 23, -1, -6, true),
        BACK(Limb.BODY, BodyPart.BACK, 0, 4, 3.6F, -23, -2, -5, false),
        LEFT_ARM(Limb.LEFT_ARM, BodyPart.LEFT_ARM, 3.4F, 5.5F, 0, 23, 3, 4, true),
        RIGHT_ARM(Limb.RIGHT_ARM, BodyPart.RIGHT_ARM, -3.4F, 5.5F, 0, -23, 3, 4, false),
        HELMET(Limb.HEAD, BodyPart.HEAD, 0, -9, 0, 23, -17, 0, true);

        public static final List<Piece> ALL = List.of(values());

        public final Limb limb;
        /** When it locks and lets go: {@code SceneType.lock(part)}. */
        public final BodyPart part;
        private final float cx, cy, cz, hx, hy, hz;
        private final boolean leftArm;

        Piece(Limb limb, BodyPart part, float cx, float cy, float cz, float hx, float hy, float hz, boolean leftArm) {
            this.limb = limb;
            this.part = part;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.hx = hx;
            this.hy = hy;
            this.hz = hz;
            this.leftArm = leftArm;
        }

        public static Piece of(BodyPart part) {
            for (Piece piece : ALL) if (piece.part == part) return piece;
            throw new IllegalArgumentException(part.name());
        }

        @Override
        public Limb limb() {
            return limb;
        }

        @Override
        public int section() {
            return ordinal() + 1;
        }

        @Override
        public Vector3f grip() {
            return new Vector3f(cx, cy, cz);
        }

        @Override
        public Vector3f hook() {
            return new Vector3f(hx, hy, hz);
        }

        @Override
        public float hungDegrees() {
            return switch (this) {
                case PELVIS, CHEST, HELMET -> 0F;
                case BACK -> 180F;
                default -> leftArm ? 90F : -90F;
            };
        }

        @Override
        public float workDegrees() {
            return this == CHEST ? -55F : this == BACK ? -125F : 0F;
        }

        @Override
        public Hold hold() {
            float side = leftArm ? 1F : -1F;
            return switch (this) {
                case CHEST -> new Hold(new Vector3f(0F, 0F, 1F), new Vector3f(1F, 0F, 0F), 3.4F);
                case BACK -> new Hold(new Vector3f(0F, 0F, -1F), new Vector3f(1F, 0F, 0F), 1.6F); // by the spine, between the pods
                case HELMET -> new Hold(new Vector3f(0F, 1F, 0F), new Vector3f(1F, 0F, 0F), 0.8F); // by the crest
                default -> new Hold(new Vector3f(-side, 0F, 0F), new Vector3f(0F, 0F, 1F), 2.6F);
            };
        }

        @Override
        public boolean leftArm() {
            return leftArm;
        }

        @Override
        public boolean inPad() {
            return this == PELVIS;
        }
    }

    /** What only some suits have. No part of the suit itself, so neither the arms nor the pad know it. */
    public enum Extra { FIN }

    public record Box(Enum<?> piece, Material material, float x, float y, float z, int w, int h, int d, float grow, @Nullable Tilt tilt, int u, int v) implements SuitBox {}

    /** Where thrust comes out: place and direction in the space of the limb, pixels. For flames and trails. */
    public record Nozzle(Piece piece, float x, float y, float z, float dx, float dy, float dz, float radius) {}

    public static final List<Nozzle> NOZZLES;
    public static final List<Box> BOXES;
    /** One Strike Fin around its middle, the tip up (-y). It shares the texture. */
    public static final List<Box> FIN;

    static {
        Builder b = new Builder();
        legs(b);
        body(b);
        arms(b);
        helmet(b);
        BOXES = List.copyOf(b.boxes);
        fin(b); // last, so that nothing moves on the texture
        FIN = List.copyOf(b.boxes.subList(BOXES.size(), b.boxes.size()));
        List<Nozzle> nozzles = new ArrayList<>();
        for (int side = 1; side >= -1; side -= 2) {
            boolean left = side > 0;
            nozzles.add(new Nozzle(left ? Piece.LEFT_LEG : Piece.RIGHT_LEG, 0, 12.6F, 0, 0, 1, 0, 1F));
            nozzles.add(new Nozzle(left ? Piece.LEFT_ARM : Piece.RIGHT_ARM, side, 10.9F, 0, 0, 1, 0, 0.8F));
            nozzles.add(new Nozzle(Piece.BACK, side * 2.4F, 8.1F, 5.6F, 0, 0.955F, 0.296F, 1F));
        }
        NOZZLES = List.copyOf(nozzles);
    }

    private static final class Builder {
        final List<Box> boxes = new ArrayList<>();
        int u, v, rowHeight;

        /** Shelf packing, as for the Rivet. */
        void add(Enum<?> piece, Material material, double x, double y, double z, int w, int h, int d, double grow, SuitBox.@Nullable Tilt tilt) {
            int width = 2 * (d + w), height = d + h;
            if (u + width > TEXTURE_SIZE) {
                u = 0;
                v += rowHeight;
                rowHeight = 0;
            }
            boxes.add(new Box(piece, material, (float) x, (float) y, (float) z, w, h, d, (float) grow, tilt, u, v));
            u += width;
            rowHeight = Math.max(rowHeight, height);
            if (v + rowHeight > TEXTURE_SIZE) throw new IllegalStateException("texture is full");
        }

        void add(Enum<?> piece, Material material, double x, double y, double z, int w, int h, int d, double grow) {
            add(piece, material, x, y, z, w, h, d, grow, null);
        }

        /** Given for the left side, and the same mirrored for the right one. */
        void both(Piece left, Piece right, Material material, double x, double y, double z, int w, int h, int d, double grow, SuitBox.@Nullable Tilt tilt) {
            add(left, material, x, y, z, w, h, d, grow, tilt);
            add(right, material, -x - w, y, z, w, h, d, grow, tilt == null ? null : new SuitBox.Tilt(-tilt.px(), tilt.py(), tilt.pz(), tilt.xRot(), -tilt.yRot(), -tilt.zRot()));
        }

        void both(Piece piece, Material material, double x, double y, double z, int w, int h, int d, double grow, SuitBox.@Nullable Tilt tilt) {
            both(piece, piece, material, x, y, z, w, h, d, grow, tilt);
        }
    }

    /** What points up (-y) leans back with a negative xRot and outwards on the left with a positive zRot. */
    private static SuitBox.Tilt tilt(double px, double py, double pz, double xRot, double yRot, double zRot) {
        return new SuitBox.Tilt((float) px, (float) py, (float) pz, (float) xRot, (float) yRot, (float) zRot);
    }

    private static void legs(Builder b) {
        Piece l = Piece.LEFT_LEG, r = Piece.RIGHT_LEG;
        // Legs are 4x12x4, at x -2..2 around their pivot.
        b.both(l, r, Material.FRAME, -2, 0, -2, 4, 12, 4, 0.3, null);
        b.both(l, r, Material.SHELL, -2, 1, -2, 4, 4, 4, 0.42, null); // thigh
        b.both(l, r, Material.SHELL, -1, 4, -3, 2, 3, 1, 0.15, null); // knee
        b.both(l, r, Material.SHELL, -2, 7, -2, 4, 4, 4, 0.4, null); // shin
        b.both(l, r, Material.SHELL, -1, 6, -3, 2, 5, 1, 0.05, null); // its edge
        b.both(l, r, Material.SHELL, -2, 11, -4, 4, 1, 6, 0.5, null); // foot, wider than the frame and the shin: no two faces in one plane, see tools/flat_check.sh
        b.both(l, r, Material.GLOW, 2, 7, -1, 1, 4, 1, -0.2, null);
        b.both(l, r, Material.SHELL, -0.5, -6, -1, 1, 6, 2, -0.15, tilt(1.7, 9.5, 1.8, -0.7, 0, 0.22)); // calf fins, two feathers
        b.both(l, r, Material.FRAME, -0.5, -4, -1, 1, 4, 2, -0.2, tilt(1.7, 10.6, 2, -1.05, 0, 0.22));
        b.both(l, r, Material.DARK, -1, 11.6, -1, 2, 1, 2, 0, null);
        b.both(l, r, Material.GLOW, -1, 12, -1, 2, 1, 2, -0.25, null); // the thruster in the sole
    }

    private static void body(Builder b) {
        Piece p = Piece.PELVIS;
        // The body is 8x12x4. Front half and back half meet in the middle of the sides.
        b.add(p, Material.FRAME, -4, 10, -2, 8, 2, 4, 0.4);
        b.add(p, Material.SHELL, -1, 10, -3, 2, 3, 1, 0.2);
        b.both(p, Material.SHELL, 0, 0, -2, 1, 3, 4, 0, tilt(3.6, 9.8, 0, 0, 0, -0.3)); // hips
        b.both(p, Material.GLOW, 1.5, 10.5, -3, 2, 1, 1, -0.25, null);

        Piece c = Piece.CHEST;
        b.add(c, Material.FRAME, -4, 0, -2, 8, 10, 2, 0.35);
        // Two shells that meet in a keel, a slanted seam of light under each, and two smaller ones below.
        b.both(c, Material.SHELL, 0, 0, 0, 4, 5, 2, 0.1, tilt(0, 0.3, -3.9, 0, -0.32, 0));
        b.both(c, Material.GLOW, 0, 0, 0, 4, 1, 1, -0.2, tilt(0, 5.8, -3.5, 0, -0.32, -0.16));
        b.both(c, Material.SHELL, 0, 0, 0, 3, 2, 2, 0, tilt(0, 6.7, -3.3, 0, -0.32, -0.16));
        b.both(c, Material.SHELL, 1.5, -1, -2.5, 2, 1, 4, 0.2, null); // collar

        Piece k = Piece.BACK;
        b.add(k, Material.FRAME, -4, 0, 0, 8, 10, 2, 0.35);
        b.add(k, Material.SHELL, -1, 0, 2, 2, 9, 1, 0.3); // spine
        b.add(k, Material.GLOW, -0.5, 1, 3, 1, 6, 1, -0.2);
        b.both(k, Material.SHELL, 0, 0, 0, 3, 4, 1, 0.2, tilt(1.4, 0.3, 2.1, 0.12, 0, -0.12)); // shoulder blades
        b.both(k, Material.FRAME, -1, 0, 0, 2, 5, 2, 0.1, tilt(2.4, 2, 2.7, 0.3, 0, 0)); // thruster pods
        b.both(k, Material.SHELL, -1, -1, 0, 2, 3, 2, 0.3, tilt(2.4, 2, 2.7, 0.3, 0, 0));
        b.both(k, Material.DARK, -1, 5, 0, 2, 1, 2, 0.25, tilt(2.4, 2, 2.7, 0.3, 0, 0));
        b.both(k, Material.GLOW, -1, 5.5, 0, 2, 1, 2, -0.2, tilt(2.4, 2, 2.7, 0.3, 0, 0));
        b.both(k, Material.SHELL, -0.5, 0, -1, 1, 7, 2, -0.15, tilt(3.4, 5.5, 2.6, 0.5, 0, -0.55)); // the forked tail
    }

    private static void arms(Builder b) {
        Piece l = Piece.LEFT_ARM, r = Piece.RIGHT_ARM;
        // The left arm runs from x -1 to 3 around its pivot (slim: to 2), y -2 to 10.
        b.both(l, r, Material.FRAME, -1, -2, -2, 4, 12, 4, 0.3, null);
        b.both(l, r, Material.SHELL, -1, -2, -2, 4, 4, 4, 0.45, null); // shoulder
        b.both(l, r, Material.SHELL, -0.5, -8, -2, 1, 8, 3, -0.1, tilt(2.9, -1.6, 0.6, -0.95, 0, 0.5)); // wing: three feathers
        b.both(l, r, Material.FRAME, -0.5, -7, -1, 1, 7, 2, -0.15, tilt(3.3, -0.4, 0.9, -1.25, 0, 0.55));
        b.both(l, r, Material.SHELL, -0.5, -5, -1, 1, 5, 2, -0.15, tilt(3.5, 0.9, 1, -1.55, 0, 0.6));
        b.both(l, r, Material.SHELL, -1, 5, -2, 4, 4, 4, 0.44, null); // forearm
        b.both(l, r, Material.SHELL, 3, 3, -1, 1, 5, 2, 0.1, null); // its blade
        b.both(l, r, Material.GLOW, 3, 8, -0.5, 1, 1, 1, -0.1, null);
        b.both(l, r, Material.GLOW, 0, 5, -3, 2, 4, 1, -0.3, null);
        b.both(l, r, Material.DARK, 0, 9.7, -1, 2, 1, 2, 0.1, null);
        b.both(l, r, Material.GLOW, 0, 10.1, -1, 2, 1, 2, -0.25, null); // the thruster in the palm
    }

    private static void helmet(Builder b) {
        Piece h = Piece.HELMET;
        // The head is 8x8x8 up from its pivot.
        b.add(h, Material.FRAME, -4, -8, -4, 8, 8, 8, 0.35);
        b.add(h, Material.SHELL, -4, -8, -4, 8, 3, 8, 0.6);
        b.add(h, Material.SHELL, -4, -5, 0, 8, 4, 4, 0.55);
        b.both(h, Material.SHELL, 0, -2, 0, 4, 2, 1, 0.1, tilt(0, -4.7, -5.2, 0, -0.2, -0.16)); // brow, pulled down to a beak
        b.both(h, Material.DARK, 0, 0, 0, 4, 2, 1, 0, tilt(0, -4.7, -4.9, 0, -0.14, -0.16));
        b.both(h, Material.GLOW, 0, 0, 0, 4, 1, 1, -0.2, tilt(0, -4.4, -5.35, 0, -0.14, -0.16)); // the visor, a slit
        b.both(h, Material.SHELL, 0, 0, 0, 4, 3, 1, 0, tilt(0, -3, -5.3, 0, -0.32, -0.1)); // jaw
        b.both(h, Material.SHELL, -0.5, -1, 0, 1, 2, 7, -0.1, tilt(4.7, -4.4, -1.4, 0.32, 0.2, 0)); // swept back over the ears
        b.add(h, Material.SHELL, -0.5, -1, 0, 1, 2, 8, 0, tilt(0, -8.6, -3, 0.16, 0, 0)); // crest
    }

    private static void fin(Builder b) {
        Extra f = Extra.FIN;
        b.add(f, Material.SHELL, -0.5, -4, -1.5, 1, 7, 3, 0);
        b.add(f, Material.SHELL, -0.5, -7, -1, 1, 3, 2, -0.1); // the beak
        b.add(f, Material.FRAME, -0.5, -2, 1.5, 1, 6, 1, -0.1); // rear edge
        b.add(f, Material.GLOW, -1, -3, -0.5, 2, 4, 1, -0.35);
        b.add(f, Material.DARK, -1, 2, -1, 2, 2, 2, 0);
        b.add(f, Material.GLOW, -1, 2.5, -1, 2, 2, 2, -0.25);
    }

    private StarlingShape() {}
}
