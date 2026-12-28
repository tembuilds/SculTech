package dev.scultech.client.render.rivet;

import dev.scultech.client.render.suit.SuitBox;
import dev.scultech.client.render.suit.SuitPiece;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * The Rivet suit as plain boxes. No Minecraft classes in here: the texture maker (tools/ArtMaker.java) reads the same table, so model and
 * texture can never disagree.
 *
 * <p>Lengths are model pixels (16 = 1 block of an unscaled player), +y is DOWN, -z is the front, +x is the player's left. Every piece is built
 * around the pivot of the limb it sits on.
 */
public final class RivetShape {
    public static final int TEXTURE_SIZE = 256;

    public enum Limb {
        HEAD(0, 0, 0), BODY(0, 0, 0), RIGHT_ARM(-5, 2, 0), LEFT_ARM(5, 2, 0), RIGHT_LEG(-1.9F, 12, 0), LEFT_LEG(1.9F, 12, 0);

        public final float x, y, z;

        Limb(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public enum Material { IRON, COPPER, DARK, GLOW }

    /**
     * What the arms carry, each as one thing.
     * cx..cz: where the gripper holds it, relative to the limb's pivot. hx..hz: where it hangs on the column, model space.
     * contact: tick of rivet_dress at which it touches the player.
     */
    public enum Piece implements SuitPiece {
        BOOT_LEFT(Limb.LEFT_LEG, 1.5F, 8.2F, 0, 23, 18.2F, 0, 22, true),
        BOOT_RIGHT(Limb.RIGHT_LEG, -1.5F, 8.2F, 0, -23, 18.2F, 0, 28, false),
        GREAVE_LEFT(Limb.LEFT_LEG, 2.8F, 2.5F, 0, 23, 11, -1, 36, true),
        GREAVE_RIGHT(Limb.RIGHT_LEG, -2.8F, 2.5F, 0, -23, 11, -1, 40, false),
        BELT(Limb.BODY, 0, 11F, 0, 0, 23.2F, 0, 46, true),
        CHEST(Limb.BODY, 0, 3F, -4.4F, 23, -1, -6, 58, true),
        BACK(Limb.BODY, 0, 4F, 4.6F, -23, -2, -5, 58, false),
        SHOULDER_LEFT(Limb.LEFT_ARM, 2.6F, 0F, 0, 23, -2, 4, 70, true),
        SHOULDER_RIGHT(Limb.RIGHT_ARM, -2.6F, 0F, 0, -23, -2, 4, 74, false),
        GAUNTLET_LEFT(Limb.LEFT_ARM, 3.9F, 7F, 0, 23, 6.5F, 4, 82, true),
        GAUNTLET_RIGHT(Limb.RIGHT_ARM, -3.9F, 7F, 0, -23, 6.5F, 4, 86, false),
        HELMET(Limb.HEAD, 0, -9F, 0, 23, -17, 0, 102, true),
        /** Hinged on the helmet, closes at 108. */
        VISOR(Limb.HEAD, 0, -9F, 0, 23, -17, 0, 102, true);

        public static final List<Piece> ALL = List.of(values());

        public final Limb limb;
        public final float cx, cy, cz, hx, hy, hz;
        public final int contact;
        /** Which arm brings it: the one on the player's left hand side, or the other. */
        public final boolean leftArm;

        Piece(Limb limb, float cx, float cy, float cz, float hx, float hy, float hz, int contact, boolean leftArm) {
            this.limb = limb;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.hx = hx;
            this.hy = hy;
            this.hz = hz;
            this.contact = contact;
            this.leftArm = leftArm;
        }

        @Override
        public Limb limb() {
            return limb;
        }

        /** Which quarter of the suit it belongs to, 1 legs .. 4 helmet, in the order the gantry welds them. */
        @Override
        public int section() {
            return switch (this) {
                case BOOT_LEFT, BOOT_RIGHT, GREAVE_LEFT, GREAVE_RIGHT, BELT -> 1;
                case CHEST, BACK -> 2;
                case SHOULDER_LEFT, SHOULDER_RIGHT, GAUNTLET_LEFT, GAUNTLET_RIGHT -> 3;
                case HELMET, VISOR -> 4;
            };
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
                case CHEST, HELMET, VISOR, BELT -> 0F;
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
                case CHEST -> new Hold(new Vector3f(0F, 0F, 1F), new Vector3f(1F, 0F, 0F), 2.3F); // by the furnace frame
                case BACK -> new Hold(new Vector3f(0F, 0F, -1F), new Vector3f(1F, 0F, 0F), 4.4F); // around both tanks
                case HELMET, VISOR -> new Hold(new Vector3f(0F, 1F, 0F), new Vector3f(1F, 0F, 0F), 1.8F); // by the crest
                case SHOULDER_LEFT, SHOULDER_RIGHT -> new Hold(new Vector3f(-0.8F * side, 0.6F, 0F), new Vector3f(0F, 0F, 1F), 3.4F);
                case GAUNTLET_LEFT, GAUNTLET_RIGHT -> new Hold(new Vector3f(-side, 0F, 0F), new Vector3f(0F, 0F, 1F), 1.2F); // by the side piston
                case BOOT_LEFT, BOOT_RIGHT -> new Hold(new Vector3f(-side, 0F, 0F), new Vector3f(0F, 0F, 1F), 2.9F);
                default -> new Hold(new Vector3f(-side, 0F, 0F), new Vector3f(0F, 0F, 1F), 2.3F);
            };
        }

        @Override
        public boolean leftArm() {
            return leftArm;
        }

        @Override
        public boolean inPad() {
            return this == BELT;
        }

        /** The visor hangs on the helmet. */
        @Override
        public SuitPiece holder() {
            return this == VISOR ? HELMET : this;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** The parts of the suit folded up on the back. They move by themselves only while it folds and unfolds. */
    public enum Pack { CASE, SIDE_LEFT, SIDE_RIGHT, DOOR, LID }

    /** One box. u, v: corner of its unfolded faces in the texture, laid out as ModelPart does: width 2(d+w), height d+h. */
    public record Box(Enum<?> piece, Material material, float x, float y, float z, int w, int h, int d, float grow, boolean rivets, int u, int v) implements SuitBox {
        public int sheetWidth() {
            return 2 * (d + w);
        }

        public int sheetHeight() {
            return d + h;
        }

        /** Iron plates and the two big copper ones take paint. Trim, joints and lamps stay metal. */
        public boolean painted() {
            return material == Material.IRON || material == Material.COPPER && w >= 6;
        }
    }

    /** The eight rivets of the rivet run, on chest and belt: x, y, z relative to the body. Two rows down the front. */
    public static final float[][] RIVETS = {
            {-3.6F, 1.5F, -4.3F}, {3.6F, 1.5F, -4.3F}, {-3.6F, 4F, -4.3F}, {3.6F, 4F, -4.3F},
            {-3.2F, 7F, -4.1F}, {3.2F, 7F, -4.1F}, {-2.6F, 10.6F, -3.6F}, {2.6F, 10.6F, -3.6F}};

    public static final List<Box> BOXES;
    /** Relative to the body, behind it. Shares the texture, after everything else, so that nothing above moves. */
    public static final List<Box> PACK;

    static {
        Builder b = new Builder(TEXTURE_SIZE);
        suit(b);
        BOXES = List.copyOf(b.boxes);
        pack(b);
        PACK = List.copyOf(b.boxes.subList(BOXES.size(), b.boxes.size()));
    }

    /** Collects boxes and gives each its place in a square texture. */
    static final class Builder {
        final List<Box> boxes = new ArrayList<>();
        final int size;
        int u, v, rowHeight;

        Builder(int size) {
            this.size = size;
        }

        /** Shelf packing: always the same result for the same table. */
        void add(Enum<?> piece, Material material, double x, double y, double z, int w, int h, int d, double grow, boolean rivets) {
            int width = 2 * (d + w), height = d + h;
            if (u + width > size) {
                u = 0;
                v += rowHeight;
                rowHeight = 0;
            }
            boxes.add(new Box(piece, material, (float) x, (float) y, (float) z, w, h, d, (float) grow, rivets, u, v));
            u += width;
            rowHeight = Math.max(rowHeight, height);
            if (v + rowHeight > size) throw new IllegalStateException("texture is full");
        }

        /** The same box on the other side of the body, with its own piece of texture. */
        void both(Piece left, Piece right, Material material, double x, double y, double z, int w, int h, int d, double grow, boolean rivets) {
            add(left, material, x, y, z, w, h, d, grow, rivets);
            add(right, material, -x - w, y, z, w, h, d, grow, rivets);
        }
    }

    private static void suit(Builder b) {
        // Legs are 4x12x4, at x -2..2 around their pivot. The vanilla trouser layer is 0.25 larger, so start at 0.35.
        b.both(Piece.BOOT_LEFT, Piece.BOOT_RIGHT, Material.DARK, -2, 8, -2, 4, 4, 4, 0.55, false);
        b.both(Piece.BOOT_LEFT, Piece.BOOT_RIGHT, Material.IRON, -2, 10, -4, 4, 2, 6, 0.6, true); // toe cap
        b.both(Piece.BOOT_LEFT, Piece.BOOT_RIGHT, Material.COPPER, -2, 7, -2, 4, 1, 4, 0.8, false); // collar
        b.both(Piece.BOOT_LEFT, Piece.BOOT_RIGHT, Material.DARK, -1, 8, 2, 2, 3, 2, 0.2, false); // heel piston

        b.both(Piece.GREAVE_LEFT, Piece.GREAVE_RIGHT, Material.DARK, -2, 0, -2, 4, 8, 4, 0.4, false);
        b.both(Piece.GREAVE_LEFT, Piece.GREAVE_RIGHT, Material.IRON, -2, 0, -3, 4, 3, 1, 0.45, true); // thigh plate
        b.both(Piece.GREAVE_LEFT, Piece.GREAVE_RIGHT, Material.COPPER, -1, 3, -4, 2, 2, 2, 0.35, true); // knee
        b.both(Piece.GREAVE_LEFT, Piece.GREAVE_RIGHT, Material.IRON, -2, 5, -3, 4, 3, 1, 0.3, false); // shin
        b.both(Piece.GREAVE_LEFT, Piece.GREAVE_RIGHT, Material.IRON, 2, 0, -2, 1, 5, 4, 0.2, true); // outer thigh

        b.add(Piece.BELT, Material.DARK, -4, 10, -2, 8, 2, 4, 0.75, false);
        b.add(Piece.BELT, Material.COPPER, -2, 9, -4, 4, 3, 1, 0.2, true);
        b.add(Piece.BELT, Material.GLOW, -1, 10, -5, 2, 1, 1, 0.1, false);
        b.add(Piece.BELT, Material.IRON, 4, 9, -2, 1, 4, 4, 0.3, true);
        b.add(Piece.BELT, Material.IRON, -5, 9, -2, 1, 4, 4, 0.3, true);

        // The body is 8x12x4. Front half and back half meet in the middle of the sides.
        b.add(Piece.CHEST, Material.DARK, -4, 0, -2, 8, 10, 2, 0.5, false);
        b.add(Piece.CHEST, Material.COPPER, -4, 0, -4, 8, 6, 2, 0.35, true); // breast plate
        b.add(Piece.CHEST, Material.IRON, -3, 6, -3, 6, 3, 1, 0.3, true); // belly
        b.add(Piece.CHEST, Material.DARK, -2, 1, -5, 4, 4, 1, 0.1, false); // furnace frame
        b.add(Piece.CHEST, Material.GLOW, -1, 2, -5, 2, 2, 1, 0.2, false); // furnace window
        b.add(Piece.CHEST, Material.IRON, -5, -1, -3, 3, 2, 3, 0.2, false); // collar
        b.add(Piece.CHEST, Material.IRON, 2, -1, -3, 3, 2, 3, 0.2, false);

        b.add(Piece.BACK, Material.DARK, -4, 0, 0, 8, 10, 2, 0.5, false);
        b.add(Piece.BACK, Material.IRON, -3, 0, 2, 6, 8, 2, 0.4, true); // boiler
        b.add(Piece.BACK, Material.COPPER, -4, 1, 4, 2, 6, 2, 0.15, false); // tanks
        b.add(Piece.BACK, Material.COPPER, 2, 1, 4, 2, 6, 2, 0.15, false);
        b.add(Piece.BACK, Material.DARK, -4, -2, 4, 2, 3, 2, -0.3, false); // exhausts
        b.add(Piece.BACK, Material.DARK, 2, -2, 4, 2, 3, 2, -0.3, false);
        b.add(Piece.BACK, Material.GLOW, -1, 2, 4, 2, 4, 1, 0, false); // gauge

        // The left arm runs from x -1 to 3 around its pivot (slim: to 2), y -2 to 10.
        b.both(Piece.SHOULDER_LEFT, Piece.SHOULDER_RIGHT, Material.DARK, -1, -2, -2, 4, 6, 4, 0.4, false);
        b.both(Piece.SHOULDER_LEFT, Piece.SHOULDER_RIGHT, Material.COPPER, -1, -4, -3, 6, 3, 6, 0.25, true); // pauldron
        b.both(Piece.SHOULDER_LEFT, Piece.SHOULDER_RIGHT, Material.IRON, 3, -1, -3, 2, 3, 6, 0.1, true);
        b.both(Piece.GAUNTLET_LEFT, Piece.GAUNTLET_RIGHT, Material.DARK, -1, 4, -2, 4, 6, 4, 0.45, false);
        b.both(Piece.GAUNTLET_LEFT, Piece.GAUNTLET_RIGHT, Material.IRON, -1, 4, -2, 4, 4, 4, 0.85, true); // cuff
        b.both(Piece.GAUNTLET_LEFT, Piece.GAUNTLET_RIGHT, Material.COPPER, 3, 5, -1, 2, 4, 2, 0.1, false); // side piston
        b.both(Piece.GAUNTLET_LEFT, Piece.GAUNTLET_RIGHT, Material.GLOW, 0, 4, -4, 2, 2, 1, 0.1, false); // wrist lamp

        // The head is 8x8x8 up from its pivot, the hat layer 0.5 larger. The front is left open for the visor.
        b.add(Piece.HELMET, Material.IRON, -4, -8, -3, 8, 8, 7, 0.75, true);
        b.add(Piece.HELMET, Material.COPPER, -1, -9, -4, 2, 1, 8, 0.6, false); // crest
        b.add(Piece.HELMET, Material.COPPER, 4, -5, -2, 1, 3, 3, 0.5, true); // ears
        b.add(Piece.HELMET, Material.COPPER, -5, -5, -2, 1, 3, 3, 0.5, true);
        b.add(Piece.HELMET, Material.IRON, -4, -8, -4, 8, 2, 1, 0.78, false); // brow
        b.add(Piece.VISOR, Material.IRON, -4, -6, -4, 8, 6, 1, 0.7, true);
        b.add(Piece.VISOR, Material.COPPER, -2, -2, -6, 4, 2, 1, 0.3, false); // breathing grille
        b.add(Piece.VISOR, Material.GLOW, -3, -4, -5, 2, 1, 1, 0.15, false); // eyes
        b.add(Piece.VISOR, Material.GLOW, 1, -4, -5, 2, 1, 1, 0.15, false);
    }

    private static void pack(Builder b) {
        b.add(Pack.CASE, Material.DARK, -4, 2, 2, 8, 8, 3, 0.3, false);
        b.add(Pack.CASE, Material.COPPER, -4, 10, 3, 8, 2, 2, 0.2, false); // the rolled up legs
        b.add(Pack.CASE, Material.GLOW, -1, 9, 5, 2, 1, 1, 0.1, false);
        for (int side = -1; side <= 1; side += 2) { // straps: over the shoulder and down the chest
            double x = side * 3 - 0.5;
            b.add(Pack.CASE, Material.DARK, x, -1, -3, 1, 1, 6, 0.15, false);
            b.add(Pack.CASE, Material.DARK, x, 0, -3, 1, 8, 1, 0.1, false);
            b.add(Pack.CASE, Material.COPPER, x, 3, -4, 1, 1, 1, 0.2, false); // buckle
        }
        b.add(Pack.SIDE_LEFT, Material.IRON, 4, 2, 2, 1, 7, 3, 0.2, true);
        b.add(Pack.SIDE_RIGHT, Material.IRON, -5, 2, 2, 1, 7, 3, 0.2, true);
        b.add(Pack.DOOR, Material.IRON, -3, 3, 5, 6, 5, 1, 0.3, true);
        b.add(Pack.LID, Material.IRON, -4, 0, 2, 8, 2, 4, 0.35, true);
        b.add(Pack.LID, Material.COPPER, -1, 1, 6, 2, 2, 1, 0.1, false); // latch
    }

    private RivetShape() {}
}
