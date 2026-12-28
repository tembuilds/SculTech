package dev.scultech.client.render.rivet;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * From the space of the choreography (pixels of a player's model who stands on the pad) to blocks around the scene's anchor. Vanilla draws
 * players turned upside down, scaled by 0.9375 and 1.501 above their feet, so the machine has to do the same.
 */
public final class GantrySpace {
    /** Blocks per pixel. */
    public static final float PIXEL = 0.9375F / 16F;

    public static Matrix4f matrix(float yaw) {
        return new Matrix4f().rotate(turn(yaw)).scale(0.9375F).translate(0F, -1.501F, 0F).scale(1 / 16F);
    }

    public static Quaternionf turn(float yaw) {
        return new Quaternionf().rotateY((float) Math.toRadians(180F - yaw)).rotateZ((float) Math.PI);
    }

    /** With 1 = 1 block, as the plates are drawn. */
    public static Matrix4f model(float yaw) {
        return new Matrix4f().rotate(turn(yaw)).scale(0.9375F).translate(0F, -1.501F, 0F);
    }

    public static Vec3 toWorld(Vec3 anchor, float yaw, Vector3f pixels) {
        return anchor.add(new Vec3(matrix(yaw).transformPosition(new Vector3f(pixels))));
    }

    private GantrySpace() {}
}
