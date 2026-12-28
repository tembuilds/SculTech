package dev.scultech.client.render.rivet;

import dev.scultech.client.render.rivet.RivetMotion.Gripper;
import dev.scultech.client.render.rivet.RivetMotion.Placement;
import dev.scultech.client.render.rivet.RivetShape.Piece;
import dev.scultech.client.render.suit.SuitBox;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.gantry.SuitSection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * How the arms build one section of either suit. Its pieces come one after another, each in an equal share of the time: a raw plate rises out of
 * the pad, one arm lifts it, the other welds around its edge, then it goes onto its hook. Same space as {@link RivetMotion}.
 */
public final class WeldMotion {
    /** Shares of a piece's time: it is out of the pad, lifted, welded, on its hook. */
    private static final float RISEN = 0.18F, LIFTED = 0.32F, WELDED = 0.76F, HUNG = 0.96F;
    private static final Vector3f WORKPLACE = new Vector3f(0F, 3F, -3F);
    private static final Map<Object, float[]> BOUNDS = new IdentityHashMap<>(); // x0 y0 z0 x1 y1 z1

    static {
        bounds(SuitLook.RIVET.boxes);
        bounds(SuitLook.STARLING.boxes);
    }

    /** Fins and other slanted parts stick out, the torch goes around what they sit on. */
    private static void bounds(List<? extends SuitBox> boxes) {
        for (SuitBox box : boxes) {
            if (box.tilt() != null) continue;
            float[] b = BOUNDS.computeIfAbsent(box.piece(), p -> new float[] {99, 99, 99, -99, -99, -99});
            b[0] = Math.min(b[0], box.x() - box.grow());
            b[1] = Math.min(b[1], box.y() - box.grow());
            b[2] = Math.min(b[2], box.z() - box.grow());
            b[3] = Math.max(b[3], box.x() + box.w() + box.grow());
            b[4] = Math.max(b[4], box.y() + box.h() + box.grow());
            b[5] = Math.max(b[5], box.z() + box.d() + box.grow());
        }
    }

    /** Ticks for one piece of this section. */
    public static float each(SuitLook look, int section) {
        return (float) SuitSection.ticks(look.suit) / look.carried(section).size();
    }

    private record Moment(SuitPiece piece, float t) {}

    private static Moment at(SuitLook look, int section, float frame) {
        List<SuitPiece> pieces = look.carried(section);
        float each = each(look, section);
        int i = Math.clamp((int) (frame / each), 0, pieces.size() - 1);
        return new Moment(pieces.get(i), Math.clamp(frame / each - i, 0F, 1F));
    }

    /** Where a piece of the section being built is, or null while there is nothing to see of it yet. */
    public static @Nullable Placement plate(SuitLook look, int section, float frame, SuitPiece piece) {
        SuitPiece carried = piece.holder();
        Moment now = at(look, section, frame);
        List<SuitPiece> pieces = look.carried(section);
        int order = pieces.indexOf(carried) - pieces.indexOf(now.piece);
        if (order > 0) return null;
        if (order < 0) return RivetMotion.docked(piece);
        float t = now.t, hot = t < LIFTED ? 0F : t < WELDED ? 0.25F + 0.75F * Ease.between(t, LIFTED, WELDED) : 1F - Ease.between(t, WELDED, 1F);
        return new Placement(RivetMotion.at(piece, position(carried, t), turned(carried, t)), false, hot, 0F);
    }

    private static Vector3f position(SuitPiece piece, float t) {
        Vector3f below = new Vector3f(0F, 36F, 0F), risen = new Vector3f(0F, 19F, -2F), hook = piece.hook();
        if (piece.inPad()) { // never leaves the pad's ring for long
            Vector3f up = new Vector3f(0F, 12F, 0F);
            return t < LIFTED ? hook.add(0F, 6F, 0F).lerp(up, Ease.smooth(t / LIFTED)) : up.lerp(hook, Ease.smooth(Ease.between(t, WELDED, HUNG)));
        }
        if (t < RISEN) return below.lerp(risen, Ease.out(t / RISEN));
        if (t < LIFTED) return risen.lerp(WORKPLACE, Ease.smooth(Ease.between(t, RISEN + 0.02F, LIFTED)));
        if (t < WELDED) return new Vector3f(WORKPLACE);
        float u = Ease.between(t, WELDED, HUNG);
        return new Vector3f(WORKPLACE).lerp(hook, Ease.smooth(u)).add(0F, -4F * (float) Math.sin(u * Math.PI), 0F);
    }

    /** While it is worked on, the holding arm shows it around a little. */
    private static Quaternionf turned(SuitPiece piece, float t) {
        float show = piece.inPad() ? 0F : 0.45F * (float) Math.sin(Ease.between(t, LIFTED, WELDED) * Math.PI * 2F);
        return new Quaternionf().rotateY((float) Math.toRadians(piece.workDegrees()) + show)
                .slerp(RivetMotion.hung(piece), Ease.smooth(Ease.between(t, WELDED, HUNG - 0.04F)));
    }

    public static Gripper gripper(SuitLook look, int section, float frame, boolean leftArm) {
        Moment now = at(look, section, frame);
        SuitPiece piece = now.piece;
        float t = now.t;
        boolean holds = piece.leftArm() == leftArm && !piece.inPad();
        Gripper rest = RivetMotion.gripper(dev.scultech.form.SceneType.SEVERANCE, 0F, leftArm); // any scene without a part for the arms
        if (holds) {
            Gripper on = RivetMotion.holding(piece, position(piece, t), turned(piece, t));
            if (t < RISEN) return RivetMotion.travel(rest, RivetMotion.holding(piece, position(piece, RISEN), turned(piece, RISEN)), t / RISEN, leftArm);
            return t < HUNG ? on : RivetMotion.travel(on, rest, Ease.between(t, HUNG, 1F), leftArm);
        }
        boolean welds = !piece.inPad() || !leftArm;
        if (!welds) return rest;
        if (t < LIFTED) return RivetMotion.travel(rest, torch(piece, LIFTED), Ease.between(t, 0.06F, LIFTED), leftArm);
        if (t < WELDED) return torch(piece, t);
        return RivetMotion.travel(torch(piece, WELDED), rest, Ease.between(t, WELDED, 1F), leftArm);
    }

    /** Is the torch burning, and where? Pixels, or null. */
    public static @Nullable Vector3f spark(SuitLook look, int section, float frame) {
        Moment now = at(look, section, frame);
        return now.t < LIFTED || now.t >= WELDED ? null : torch(now.piece, now.t).position();
    }

    /** Going once around the edge of the side that faces the welding arm. */
    private static Gripper torch(SuitPiece piece, float t) {
        Matrix4f plate = RivetMotion.at(piece, position(piece, t), turned(piece, t));
        Vector3f arm = new Vector3f(piece.leftArm() || piece.inPad() ? -1F : 1F, -0.25F, -0.45F);
        float[] b = BOUNDS.get(piece);
        Vector3f normal = new Vector3f();
        int axis = 0;
        boolean high = false;
        float best = -9F;
        for (int i = 0; i < 6; i++) {
            Vector3f n = new Vector3f().setComponent(i % 3, i < 3 ? -1F : 1F);
            Vector3f turned = plate.transformDirection(new Vector3f(n));
            if (turned.dot(arm) > best) {
                best = turned.dot(arm);
                normal = turned;
                axis = i % 3;
                high = i >= 3;
            }
        }
        // Once around a slightly smaller rectangle.
        float around = Ease.between(t, LIFTED, WELDED) * 4F;
        float a = Math.clamp(Math.abs((around + 0.5F) % 4F - 2F) - 0.5F, 0F, 1F), c = Math.clamp(Math.abs((around + 3.5F) % 4F - 2F) - 0.5F, 0F, 1F);
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        Vector3f p = new Vector3f();
        p.setComponent(axis, high ? b[axis + 3] : b[axis]);
        p.setComponent(u, b[u] + (b[u + 3] - b[u]) * (0.15F + 0.7F * a));
        p.setComponent(v, b[v] + (b[v + 3] - b[v]) * (0.15F + 0.7F * c));
        Vector3f at = plate.transformPosition(p).add(new Vector3f(normal).mul(0.6F));
        return new Gripper(at, RivetMotion.pointing(new Vector3f(normal).negate().add(arm.normalize().mul(-0.6F))), 2F, 0.1F, false, 1F);
    }

    // ---- The Rivet, for whoever does not ask yet which suit it is. ----

    public static final float LENGTH = 200F;

    public static List<SuitPiece> pieces(int section) {
        return SuitLook.RIVET.carried(section);
    }

    public static @Nullable Placement plate(int section, float frame, Piece piece) {
        return plate(SuitLook.RIVET, section, frame, piece);
    }

    public static Gripper gripper(int section, float frame, boolean leftArm) {
        return gripper(SuitLook.RIVET, section, frame, leftArm);
    }

    public static @Nullable Vector3f spark(int section, float frame) {
        return spark(SuitLook.RIVET, section, frame);
    }

    private WeldMotion() {}
}
