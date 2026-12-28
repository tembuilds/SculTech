package dev.scultech.client.render.starling;

import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.starling.StarlingShape.Piece;
import dev.scultech.form.SceneType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The way of one part between its place far away (0) and the limb (1). The first bit is a wide curve, then it hangs in front of its place, swings
 * round, and snaps in. Pure maths over the current places of both ends, so it follows a moving player, and played backwards it is the way home.
 */
final class Route {
    /** Up to here it is the curve. */
    static final float CURVE = 0.62F;
    /** Longest way in ticks; the first parts have less. */
    private static final float LONGEST = 28F, LEAVE = 14F;
    /** Blocks from the limb where it hangs, and from where it snaps. */
    private static final float OFF = 0.75F, NEAR = 0.17F;

    private final Vector3f from, toFrom = new Vector3f(), toHang = new Vector3f(), hang, seat, out;
    private final Quaternionf start, end, turned = new Quaternionf();
    private final Vector3f axis;
    private final float turns, size, seatSize;
    private final boolean near;
    private final Vector3f grip;

    /** Which way the part comes off its limb, in the space of the limb. */
    static Vector3f out(Piece piece) {
        return switch (piece) {
            case LEFT_ARM, LEFT_LEG -> new Vector3f(1F, 0F, 0F);
            case RIGHT_ARM, RIGHT_LEG -> new Vector3f(-1F, 0F, 0F);
            case CHEST, PELVIS -> new Vector3f(0F, 0F, -1F);
            case BACK -> new Vector3f(0F, 0F, 1F);
            case HELMET -> new Vector3f(0F, -1F, 0F);
        };
    }

    /**
     * @param home where the part hangs on its pad, or null; @param far else the point it comes from
     * @param limb the place it belongs to. All of them blocks from the camera, matrices as SuitPlates draws them
     */
    Route(Piece piece, @org.jspecify.annotations.Nullable Matrix4f home, Vector3f far, Matrix4f limb, int seed) {
        int s = seed * 31 + piece.ordinal() * 7;
        near = home != null;
        grip = piece.grip().div(16F);
        seat = limb.transformPosition(new Vector3f(grip));
        end = limb.getNormalizedRotation(new Quaternionf());
        seatSize = limb.getScale(new Vector3f()).x;
        out = limb.transformDirection(out(piece)).normalize();
        hang = new Vector3f(out).mul(OFF).add(seat);
        axis = new Vector3f(Flames.hash(s, 1) - 0.5F, Flames.hash(s, 2) - 0.5F, Flames.hash(s, 3) - 0.5F).add(0.01F, 0F, 0F).normalize();
        if (near) {
            from = home.transformPosition(new Vector3f(grip));
            start = home.getNormalizedRotation(new Quaternionf());
            size = home.getScale(new Vector3f()).x;
        } else {
            from = new Vector3f(far).add(3F * (Flames.hash(s, 4) - 0.5F), 1F + 2F * Flames.hash(s, 5), 3F * (Flames.hash(s, 6) - 0.5F));
            start = new Quaternionf().rotateXYZ(6F * Flames.hash(s, 7), 6F * Flames.hash(s, 8), 0F);
            size = 0.2F;
        }
        turns = near ? 0.25F : 1.5F;
        float distance = from.distance(hang);
        Vector3f side = new Vector3f(hang).sub(from).cross(0F, 1F, 0F);
        if (side.lengthSquared() < 0.01F) side.set(1F, 0F, 0F);
        // Each its own way round: some wide to the left, some to the right, all of them above the ground.
        side.normalize((piece.ordinal() % 2 == 0 ? 1F : -1F) * (0.12F + 0.22F * Flames.hash(s, 9)) * distance);
        toFrom.set(from).lerp(hang, near ? 0F : 0.35F).add(side).add(0F, near ? 0.9F : 0.12F * distance, 0F);
        toHang.set(out).mul(Math.min(3F, 0.5F + 0.12F * distance)).add(hang).add(0F, Math.min(1.5F, 0.06F * distance), 0F);
    }

    // ---- when ----

    /** 0..1 along the way at this frame. Below 0: not started or long gone, if it has no hook to hang on. Not asked while it is on the limb. */
    static float along(SceneType scene, Piece piece, float frame, boolean near) {
        float lock = scene.lock(piece.part);
        if (scene.kind == SceneType.Kind.ON) {
            float ticks = Math.min(lock, LONGEST), t = (frame - lock + ticks) / ticks, last = Math.min(9F, ticks * 0.42F) / ticks;
            if (t <= 0F) return near ? 0F : -1F;
            if (t < 1F - last) return CURVE * (near ? Ease.smooth(t / (1F - last)) : Ease.out(t / (1F - last)));
            return CURVE + (1F - CURVE) * Math.min(1F, (t - 1F + last) / last);
        }
        float t = (frame - lock) / Math.min(LEAVE, scene.length - lock);
        if (t >= 1F) return near ? 0F : -1F;
        if (t < 0.25F) return 1F - (1F - CURVE) * Ease.out(t / 0.25F);
        float rest = (t - 0.25F) / 0.75F;
        return CURVE * (1F - (near ? Ease.smooth(rest) : Ease.in(rest)));
    }

    // ---- where ----

    /** Of the point the part is held by. */
    Vector3f place(float along, Vector3f result) {
        if (along >= CURVE) return result.set(out).mul(gap((along - CURVE) / (1F - CURVE))).add(seat);
        float t = Math.max(0F, along) / CURVE, u = 1F - t, a = u * u * u, b = 3F * u * u * t, c = 3F * u * t * t, d = t * t * t;
        return result.set(a * from.x + b * toFrom.x + c * toHang.x + d * hang.x, a * from.y + b * toFrom.y + c * toHang.y + d * hang.y,
                a * from.z + b * toFrom.z + c * toHang.z + d * hang.z);
    }

    private static float gap(float t) {
        return t < 0.65F ? Mth.lerp(Ease.smooth(t / 0.65F), OFF, NEAR) : NEAR * (1F - Ease.in((t - 0.65F) / 0.35F));
    }

    /** As SuitPlates wants it: turned around the point it is held by, distance in pixels. */
    Matrix4f matrix(float along) {
        Vector3f at = place(along, new Vector3f());
        float t = Math.clamp(along / CURVE, 0F, 1F), scale = Mth.lerp(near ? t : Math.min(1F, t * 3F), size, seatSize);
        if (along < CURVE) {
            start.slerp(end, Ease.smooth(t), turned).rotateAxis((1F - t) * (1F - t) * turns * Mth.TWO_PI, axis);
        } else {
            // Swings past and back before it goes in.
            float swing = Math.min(1F, (along - CURVE) / (1F - CURVE) / 0.65F);
            turned.identity().rotateAxis(0.6F * Mth.sin(swing * Mth.TWO_PI) * (1F - swing), out).mul(end);
        }
        Matrix4f matrix = new Matrix4f().translation(at).rotate(turned).scale(scale).translate(-grip.x, -grip.y, -grip.z);
        return matrix.setTranslation(matrix.m30() * 16F, matrix.m31() * 16F, matrix.m32() * 16F);
    }
}
