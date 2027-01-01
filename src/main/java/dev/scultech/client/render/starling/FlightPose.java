package dev.scultech.client.render.starling;

import dev.scultech.SculTech;
import dev.scultech.client.render.FormVisual;
import dev.scultech.form.FormType;
import dev.scultech.client.render.FormPoses;
import dev.scultech.client.render.rivet.Ease;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How a flying body is seen in one frame. Everything runs from 0 to 1 except the angles, which are radians.
 *
 * @param air   in the air on thrusters at all
 * @param flat  fast: legs together, arms swept back like wings
 * @param tuck  boosting: arms close to the body
 * @param sink  going down without power
 * @param lean  of the whole body, forwards: 0 upright, half a turn head first
 * @param bank  around its own length, positive to the right
 * @param aim   the main arm points where the head looks
 * @param land  down on a knee and a fist
 * @param jet   length of the flames, pixels
 * @param yaw   where the body faces, degrees
 */
public record FlightPose(float air, float flat, float tuck, float sink, float lean, float bank, float aim, float land, float jet, float yaw, float age) {
    public static final ContextKey<FlightPose> KEY = new ContextKey<>(SculTech.id("flight_pose"));

    /** The turn of the body in the space of the model. The same in the world is {@link Flying#before}. */
    public Quaternionf body() {
        return new Quaternionf().rotateX(lean).rotateY(-bank);
    }

    /** Called for each arm that vanilla does not need itself. */
    public void apply(HumanoidModel<?> model, AvatarRenderState state, HumanoidArm side) {
        // Everything but the arms once, whichever of the two comes.
        if (side == HumanoidArm.LEFT || state.leftArmPose != FormPoses.SCENE.getValue()) body(model, state);
        arm(side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, state, side);
    }

    /** The arm that the laser comes out of. Of a SculTech suit it is the one of metal, whichever hand is the main one. */
    public static HumanoidArm beam(AvatarRenderState state) {
        FormVisual visual = state.getRenderData(FormVisual.KEY);
        return visual != null && visual.worn() == FormType.SCULTECH ? HumanoidArm.RIGHT : state.mainArm;
    }

    private void body(HumanoidModel<?> model, AvatarRenderState state) {
        if (Math.abs(lean) + Math.abs(bank) > 0.01F) {
            Vector3f angles = look(state, 0F);
            model.head.setRotation(Math.clamp(angles.x, -1.25F, 0.9F), Math.clamp(angles.y, -1.2F, 1.2F), Math.clamp(angles.z, -0.7F, 0.7F));
        }
        float sway = 0.05F * Mth.sin(age * 0.11F) * (1F - flat) * (1F - sink), flutter = 0.03F * Mth.sin(age * 0.9F) * flat;
        leg(model.rightLeg, Mth.lerp(flat, 0.14F + sway, 0.05F + flutter), Mth.lerp(flat, 0.07F, 0.02F) + 0.08F * sink);
        leg(model.leftLeg, Mth.lerp(flat, 0.36F - sway, 0.09F - flutter), -Mth.lerp(flat, 0.07F, 0.02F) - 0.08F * sink);
        if (land <= 0F) return;
        // The pivots of the legs come down by 6 pixels: the left foot in front, the right knee behind, the back bent over them.
        shift(model.leftLeg, 6F, 3F);
        shift(model.rightLeg, 6F, 3F);
        shift(model.body, 11.5F, -7F);
        shift(model.head, 11.5F, -7F);
        shift(model.leftArm, 10.6F, -5.3F);
        shift(model.rightArm, 10.6F, -5.3F);
        model.leftLeg.xRot = Mth.lerp(land, model.leftLeg.xRot, -1.05F);
        model.rightLeg.xRot = Mth.lerp(land, model.rightLeg.xRot, 1.2F);
        model.body.xRot = Mth.lerp(land, model.body.xRot, 1F);
    }

    private void shift(ModelPart part, float y, float z) {
        part.y += y * land;
        part.z += z * land;
    }

    private void leg(ModelPart leg, float back, float out) {
        leg.xRot = Mth.lerp(air, leg.xRot, Mth.lerp(sink, back, 0.06F));
        leg.zRot = Mth.lerp(air, leg.zRot, out);
    }

    private void arm(ModelPart arm, AvatarRenderState state, HumanoidArm side) {
        float right = side == HumanoidArm.RIGHT ? 1F : -1F;
        boolean holds = !(side == HumanoidArm.RIGHT ? state.rightHandItemState : state.leftHandItemState).isEmpty();
        float x = holds ? arm.xRot * 0.5F - Mth.PI / 10F : arm.xRot, y = 0F, z = arm.zRot;
        float back = Mth.lerp(flat, holds ? -0.3F : 0.12F, 0.16F), out = Mth.lerp(flat, 0.5F, Mth.lerp(tuck, 0.62F, 0.2F));
        x = Mth.lerp(air, x, back * (1F - sink));
        z = Mth.lerp(air, z, right * Mth.lerp(sink, out, 0.95F));
        if (land > 0F) {
            boolean fist = side != state.mainArm; // the other one is swept back, with whatever it holds
            x = Mth.lerp(land, x, fist ? -0.12F : 1.25F);
            z = Mth.lerp(land, z, right * (fist ? 0.12F : 0.75F));
        }
        if (aim > 0F && side == beam(state)) {
            Vector3f angles = look(state, -Mth.HALF_PI);
            x = Mth.rotLerpRad(aim, x, angles.x);
            y = Mth.rotLerpRad(aim, y, angles.y);
            z = Mth.rotLerpRad(aim, z, angles.z);
        }
        arm.setRotation(x, y, z);
    }

    /** Angles for a part of the turned body that looks where the head looks; tilt: how far the part's own front is above that. */
    private Vector3f look(AvatarRenderState state, float tilt) {
        return body().conjugate().rotateY(state.yRot * Mth.DEG_TO_RAD).rotateX(state.xRot * Mth.DEG_TO_RAD + tilt).getEulerAnglesZYX(new Vector3f());
    }

    /** 0..1 over the ticks since the ground was hit: down at once, a moment of rest, and up. */
    static float landing(float since) {
        return Ease.out(Ease.between(since, -0.5F, 1.5F)) * (1F - Ease.smooth(Ease.between(since, 7F, 13F)));
    }
}
