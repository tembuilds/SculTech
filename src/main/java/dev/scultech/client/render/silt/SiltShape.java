package dev.scultech.client.render.silt;

import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.suit.SuitBox;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.form.BodyPart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The SILT as plain boxes, in the space of StarlingShape: pixels, +y DOWN, -z the front, +x the player's left, around the pivot of the limb.
 * One closed skin without plates or joints: what gives it a shape is painted on, by tools/SiltSuitArt.java, from where a pixel is on the body.
 * Worn it has two layers. The one below lies on the skin of the player and is always closed; the thick one over it is the reserve, and sinks in as that is used up.
 */
public final class SiltShape {
    public static final int TEXTURE_SIZE = 128;

    /** No machine holds or welds them, so all that a gantry asks has no meaning here. */
    public enum Piece implements SuitPiece {
        HEAD(Limb.HEAD, BodyPart.HEAD, 0, -4, 0),
        CHEST(Limb.BODY, BodyPart.CHEST, 0, 4, 0),
        PELVIS(Limb.BODY, BodyPart.PELVIS, 0, 10, 0),
        LEFT_ARM(Limb.LEFT_ARM, BodyPart.LEFT_ARM, 1, 5, 0),
        RIGHT_ARM(Limb.RIGHT_ARM, BodyPart.RIGHT_ARM, -1, 5, 0),
        LEFT_LEG(Limb.LEFT_LEG, BodyPart.LEFT_LEG, 0, 6, 0),
        RIGHT_LEG(Limb.RIGHT_LEG, BodyPart.RIGHT_LEG, 0, 6, 0);

        public static final List<Piece> ALL = List.of(values());

        public final Limb limb;
        public final BodyPart part;
        private final float cx, cy, cz;

        Piece(Limb limb, BodyPart part, float cx, float cy, float cz) {
            this.limb = limb;
            this.part = part;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
        }

        @Override
        public Limb limb() {
            return limb;
        }

        /** Always there. */
        @Override
        public int section() {
            return 0;
        }

        @Override
        public Vector3f grip() {
            return new Vector3f(cx, cy, cz);
        }

        @Override
        public Vector3f hook() {
            return new Vector3f();
        }

        @Override
        public float hungDegrees() {
            return 0F;
        }

        @Override
        public Hold hold() {
            return new Hold(new Vector3f(0F, 0F, 1F), new Vector3f(1F, 0F, 0F), 2F);
        }

        @Override
        public boolean leftArm() {
            return this == LEFT_ARM || this == LEFT_LEG;
        }

        @Override
        public boolean inPad() {
            return false;
        }
    }

    public enum Layer { UNDER, SHELL, RELIEF }

    /** Where a box is drawn: the arms of a player are 4 or 3 pixels wide. */
    public enum Use { ALL, WORN, WIDE, SLIM }

    /** sink: where a relief goes as the reserve runs out, pixels. */
    public record Box(Piece piece, Layer layer, Use use, float x, float y, float z, int w, int h, int d, float grow, Vector3f sink, int u, int v) implements SuitBox {
        /** thick: 0..1, how much of the reserve is left. */
        Box at(float thick) {
            float gone = layer == Layer.RELIEF ? SUNK[Math.round(thick * 10F)] : 1F - thick, less = layer == Layer.UNDER ? 0F : layer == Layer.SHELL ? (grow - 0.14F - rank(piece)) * gone : 0.3F * gone;
            return new Box(piece, layer, use, x + sink.x * gone, y + sink.y * gone, z + sink.z * gone, w, h, d, grow - less, sink, u, v);
        }
    }

    /** How far a relief has gone, for each tenth of the reserve: about in step with it, but at no level so that one lies exactly in the skin. */
    private static final float[] SUNK = {1F, 0.9F, 0.85F, 0.68F, 0.6F, 0.55F, 0.5F, 0.2F, 0.15F, 0.08F, 0F};

    /** Where limbs meet their skins may not lie in one plane, or they flicker: each kind of limb is a little higher than the last. See tools/flat_check.sh */
    private static float rank(Piece piece) {
        return 0.025F * switch (piece) {
            case HEAD -> 4;
            case CHEST -> 3;
            case PELVIS -> 2;
            case LEFT_ARM, RIGHT_ARM -> 1;
            case LEFT_LEG, RIGHT_LEG -> 0;
        };
    }

    /** The painted ones, all of them. */
    public static final List<Box> PAINTED;
    /** As a machine shows it. */
    public static final List<Box> BOXES;
    private static final List<Box> MAKING = new ArrayList<>();
    private static int u, v, rowHeight;
    /** Enough to lie over the skin without flicker, too little to be seen. */
    private static final float UNDER = 0.06F, HEAD = 0.425F;

    static {
        shell(Piece.HEAD, Use.ALL, -4, -8, -4, 8, 8, 8, HEAD);
        relief(Piece.HEAD, Use.ALL, -3, -7, -4.72, 6, 2, 1, 0.1, 0, 0, 0.8); // brow, over the visor
        relief(Piece.HEAD, Use.ALL, -2, -3, -4.66, 4, 3, 1, 0.1, 0, 0, 0.56); // jaw
        under(Piece.HEAD, Use.WORN, -4, -8, -4, 8, 8, 8);
        relief(Piece.HEAD, Use.ALL, -3, -7, 3.6, 6, 6, 1, 0.1, 0, 0, -0.7); // the back of the skull is round
        shell(Piece.CHEST, Use.ALL, -4, 0, -2, 8, 7, 4, 0.4);
        under(Piece.CHEST, Use.WORN, -4, 0, -2, 8, 7, 4);
        relief(Piece.CHEST, Use.ALL, -3.5, 1, -3, 7, 4, 1, 0.1, 0, 0, 0.8); // breast
        relief(Piece.CHEST, Use.ALL, -3, 0.5, 2, 6, 6, 1, 0.1, 0, 0, -0.8); // shoulder blades
        shell(Piece.PELVIS, Use.ALL, -4, 7, -2, 8, 5, 4, 0.33);
        under(Piece.PELVIS, Use.WORN, -4, 7, -2, 8, 5, 4);
        for (int side = 1; side >= -1; side -= 2) {
            Piece arm = side > 0 ? Piece.LEFT_ARM : Piece.RIGHT_ARM, leg = side > 0 ? Piece.LEFT_LEG : Piece.RIGHT_LEG;
            for (int wide = 4; wide >= 3; wide--) {
                Use use = wide == 4 ? Use.WIDE : Use.SLIM;
                both(arm, Layer.SHELL, use, side, -1, -2, -2, wide, 12, 4, 0.3, 0, 0, 0);
                both(arm, Layer.UNDER, use, side, -1, -2, -2, wide, 12, 4, UNDER + rank(arm), 0, 0, 0);
                both(arm, Layer.RELIEF, use, side, -0.7, -2.4, -2.5, wide, 4, 5, 0.12, -0.35, 0.4, 0); // shoulder
                both(arm, Layer.RELIEF, use, side, -1, 4, -2.4, wide, 4, 4, 0.12, 0, 0, 0.4); // forearm
            }
            both(leg, Layer.SHELL, Use.ALL, side, -2, 0, -2, 4, 12, 4, 0.24, 0, 0, 0);
            both(leg, Layer.UNDER, Use.WORN, side, -2, 0, -2, 4, 12, 4, UNDER, 0, 0, 0);
            both(leg, Layer.RELIEF, Use.ALL, side, -2, 1, -2.4, 4, 4, 4, 0.1, 0, 0, 0.4); // thigh
            both(leg, Layer.RELIEF, Use.ALL, side, -2, 6, -1.6, 4, 4, 4, 0.12, 0, 0, -0.4); // calf
        }
        PAINTED = List.copyOf(MAKING);
        BOXES = PAINTED.stream().filter(box -> box.layer != Layer.UNDER && box.use != Use.WORN && box.use != Use.SLIM).toList();
    }

    /** One layer of the worn suit. thick: 0..1 */
    public static List<Box> worn(boolean slim, boolean under, float thick) {
        return PAINTED.stream().filter(box -> (box.layer == Layer.UNDER) == under && box.use != (slim ? Use.WIDE : Use.SLIM)).map(box -> box.at(thick)).toList();
    }

    /**
     * The tick of {@link dev.scultech.form.SceneType#SILT_DEPLOY} at which the swarm gets here: out of the breastbone and over the body, down the limbs, up the back of the head,
     * and last the face, from its rim to its middle. The locks of the scene say the same for whole parts.
     */
    public static float reach(Piece piece, float x, float y, float z) {
        return switch (piece) {
            case CHEST, PELVIS -> 1F + 1.45F * (float) Math.sqrt(x * x + (y - 2.5F) * (y - 2.5F) + 2.3F * (z + 2F) * (z + 2F));
            case LEFT_ARM, RIGHT_ARM -> 7.5F + 1.25F * (y + 2.4F) + 0.3F * Math.abs(x) + 0.35F * (z + 2F);
            case LEFT_LEG, RIGHT_LEG -> 14.5F + 1.15F * y + 0.35F * (z + 2F);
            case HEAD -> z < -3.9F ? 28F + 1.45F * (4F - Math.max(Math.abs(x), Math.abs(y + 4F))) : 19F - 0.85F * y + (z < 0F ? 0.4F * -z : 0F);
        };
    }

    private static void shell(Piece piece, Use use, double x, double y, double z, int w, int h, int d, double grow) {
        add(piece, Layer.SHELL, use, x, y, z, w, h, d, grow, 0, 0, 0);
    }

    private static void under(Piece piece, Use use, double x, double y, double z, int w, int h, int d) {
        add(piece, Layer.UNDER, use, x, y, z, w, h, d, UNDER + rank(piece), 0, 0, 0);
    }

    private static void relief(Piece piece, Use use, double x, double y, double z, int w, int h, int d, double grow, double sx, double sy, double sz) {
        add(piece, Layer.RELIEF, use, x, y, z, w, h, d, grow, sx, sy, sz);
    }

    private static void both(Piece piece, Layer layer, Use use, int side, double x, double y, double z, int w, int h, int d, double grow, double sx, double sy, double sz) {
        add(piece, layer, use, side > 0 ? x : -x - w, y, z, w, h, d, grow, side * sx, sy, sz);
    }

    /** Shelf packing, as for the others. */
    private static void add(Piece piece, Layer layer, Use use, double x, double y, double z, int w, int h, int d, double grow, double sx, double sy, double sz) {
        int width = 2 * (d + w), height = d + h;
        if (u + width > TEXTURE_SIZE) {
            u = 0;
            v += rowHeight;
            rowHeight = 0;
        }
        MAKING.add(new Box(piece, layer, use, (float) x, (float) y, (float) z, w, h, d, (float) grow, new Vector3f((float) sx, (float) sy, (float) sz), u, v));
        u += width;
        rowHeight = Math.max(rowHeight, height);
        if (v + rowHeight > TEXTURE_SIZE) throw new IllegalStateException("texture is full");
    }

    private SiltShape() {}
}
