package dev.scultech.client.render.rivet;

import dev.scultech.client.render.rivet.RivetShape.Limb;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;

/** How the player stands while the gantry works. Known to the arms as well, so that they reach for where the limb really is. */
public final class RivetPose {
    /** Around x (forwards), and around z (sideways, outwards positive). */
    private static float outwards(Limb limb) {
        return switch (limb) {
            case LEFT_ARM, RIGHT_ARM -> 0.62F;
            case LEFT_LEG, RIGHT_LEG -> 0.10F;
            default -> 0F;
        };
    }

    private static float zRot(Limb limb) {
        return limb.x < 0 ? outwards(limb) : -outwards(limb);
    }

    /** 0..1: how far the player has taken this pose, over a scene of the given length. */
    public static float weight(float frame, float length) {
        return Ease.smooth(Math.clamp(Math.min(frame / 8F, (length - frame) / 6F), 0F, 1F));
    }

    /** From limb space to model space, in pixels. */
    public static Matrix4f limb(Limb limb) {
        return new Matrix4f().translation(limb.x, limb.y, limb.z).rotateZ(zRot(limb));
    }

    public static void apply(HumanoidModel<?> model, float weight) {
        for (Limb limb : Limb.values()) {
            ModelPart part = part(model, limb);
            part.x += (limb.x - part.x) * weight;
            part.y += (limb.y - part.y) * weight;
            part.z += (limb.z - part.z) * weight;
            part.xRot *= 1F - weight;
            part.yRot *= 1F - weight;
            part.zRot += (zRot(limb) - part.zRot) * weight;
        }
    }

    public static ModelPart part(HumanoidModel<?> model, Limb limb) {
        return switch (limb) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
        };
    }

    private RivetPose() {}
}
