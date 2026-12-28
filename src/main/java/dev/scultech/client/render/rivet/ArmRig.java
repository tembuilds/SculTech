package dev.scultech.client.render.rivet;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Two-bone reach: where turret, upper arm, forearm and hand are for a gripper at a given place. Pure maths, blocks, +y up. The matrices are for
 * the parts of {@link ArmShape}, whose own +y is down. A place out of reach is no error: the arm stretches towards it.
 */
public record ArmRig(Matrix4f turret, Matrix4f upper, Matrix4f fore, Matrix4f hand, Vector3f elbow, Vector3f wrist) {
    private static final float LONGEST = 2F * ArmShape.BONE - 0.02F, SHORTEST = 0.3F;

    /**
     * @param target   between the tips of the jaws; @param rotation of the gripper, its +y points out of the hand
     * @param elbowWay where the elbow should go, roughly
     */
    public static ArmRig reach(Vector3f shoulder, Vector3f target, Quaternionf rotation, Vector3f elbowWay) {
        Vector3f wrist = new Vector3f(0F, -ArmShape.HAND, 0F).rotate(rotation).add(target);
        Vector3f way = new Vector3f(wrist).sub(shoulder);
        float distance = way.length();
        if (distance < 1E-3F) way.set(0F, 0F, 1F);
        else way.div(distance);
        distance = Math.clamp(distance, SHORTEST, LONGEST);
        wrist = new Vector3f(way).mul(distance).add(shoulder);

        Vector3f out = new Vector3f(elbowWay).sub(new Vector3f(way).mul(elbowWay.dot(way))).normalize();
        float half = distance / 2F, height = (float) Math.sqrt(ArmShape.BONE * ArmShape.BONE - half * half);
        Vector3f elbow = new Vector3f(way).mul(half).add(new Vector3f(out).mul(height)).add(shoulder);

        Vector3f hinge = new Vector3f(way).cross(out);
        Vector3f back = new Vector3f(shoulder).sub(elbow).normalize(), on = new Vector3f(wrist).sub(elbow).normalize();
        // The turret stays upright and turns with the hinge.
        Vector3f level = new Vector3f(hinge.x, 0F, hinge.z);
        if (level.lengthSquared() < 1E-4F) level.set(1F, 0F, 0F);
        return new ArmRig(frame(shoulder, level.normalize(), new Vector3f(0F, -1F, 0F)), frame(shoulder, hinge, back), frame(elbow, hinge, on),
                new Matrix4f().translation(wrist).rotate(rotation), elbow, wrist);
    }

    /** At this place, with this x and y axis. */
    private static Matrix4f frame(Vector3f at, Vector3f x, Vector3f y) {
        return new Matrix4f().translation(at).rotate(new Quaternionf().setFromNormalized(new Matrix3f(x, y, new Vector3f(x).cross(y))));
    }

    /** At a, +y towards b. */
    public static Matrix4f towards(Vector3f a, Vector3f b) {
        return new Matrix4f().translation(a).rotate(new Quaternionf().rotationTo(new Vector3f(0F, 1F, 0F), new Vector3f(b).sub(a).normalize()));
    }
}
