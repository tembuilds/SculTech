package dev.scultech.client.render.starling;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormPoses;
import dev.scultech.client.render.FormRenderer;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.rivet.RivetMotion.Placement;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetRenderer;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.starling.StarlingShape.Piece;
import dev.scultech.client.render.starling.StarlingShape.Nozzle;
import dev.scultech.form.BodyPart;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The Starling on a player: all of it when worn, and of a suit that comes or leaves the parts that are locked. Those in the air are not on the player. */
public final class StarlingRenderer implements FormRenderer {
    /** Radians: how far the arms are held off the body while the parts come. */
    static final float OPEN = 0.45F;
    /** Pixels above the pad while the gantry puts it on. */
    private static final float LIFT = 7F;

    private @Nullable StarlingPlates plates;

    @Override
    public void bake(EntityModelSet models) {
        plates = new StarlingPlates();
    }

    /** For everybody who draws parts of it elsewhere. Null before the first resource load. */
    public @Nullable StarlingPlates plates() {
        return plates;
    }

    @Override
    public void submitBody(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual,
                           PlayerModel model, boolean slim) {
        if (plates == null) return;
        if (visual.scene() != null && visual.sceneType().suit() == FormType.STARLING) {
            Matrix4f[] limbs = new Matrix4f[Limb.values().length];
            for (Limb limb : Limb.values()) limbs[limb.ordinal()] = new Matrix4f(poseStack.last().pose()).mul(Flock.blocks(RivetRenderer.matrix(RivetPose.part(model, limb))));
            Flock.limbsAt(state.id, limbs);
        }
        FlightPose flight = state.getRenderData(FlightPose.KEY);
        if (visual.sceneType() == SceneType.STARLING_DRESS) flight = dressing(visual.frame(), state.ageInTicks);
        if (flight != null && flight.jet() > 0.5F) flames(poseStack, collector, state, visual, flight, model);
        Shrikes.submitBody(poseStack, collector, state, placement(visual, Piece.BACK, RivetPose.part(model, Limb.BODY)), plates, visual.paint(), light, overlay);
        for (Piece piece : Piece.ALL) {
            Placement at = placement(visual, piece, RivetPose.part(model, piece.limb));
            if (at == null || state.isInvisible && at.power() <= 0F) continue;
            plates.submit(poseStack, collector, piece, at, visual.paint(), light, overlay, state.outlineColor);
        }
    }

    /** On its own thrusters, as soon as all of it is there, and down on a knee. */
    private static FlightPose dressing(float frame, float age) {
        float jet = 8F * Ease.between(frame, SceneType.STARLING_DRESS.lock(BodyPart.HEAD), SceneType.SINKS) * (1F - Ease.between(frame, SceneType.LANDS - 1F, SceneType.LANDS + 1F));
        return new FlightPose(0F, 0F, 0F, 0F, 0F, 0F, 0F, FlightPose.landing(frame - SceneType.LANDS), jet, 0F, age);
    }

    private static void flames(PoseStack poseStack, SubmitNodeCollector collector, AvatarRenderState state, FormVisual visual, FlightPose flight, PlayerModel model) {
    Flames flames = new Flames();
    int seed = state.id * 31;
    for (Nozzle nozzle : StarlingShape.NOZZLES) {
        boolean palm = nozzle.piece() == Piece.RIGHT_ARM || nozzle.piece() == Piece.LEFT_ARM;
        // Of a boost the long trail comes out of the feet, see Flock.
        boolean foot = nozzle.piece() == Piece.RIGHT_LEG || nozzle.piece() == Piece.LEFT_LEG;
        float length = flight.jet() * (foot ? 1F - Math.min(1F, 1.6F * flight.tuck()) : 1F) * (palm ? 0.6F : nozzle.piece() == Piece.BACK ? 0.8F : 1F);
        if (palm && (nozzle.piece() == Piece.RIGHT_ARM) == (state.mainArm == HumanoidArm.RIGHT)) length *= 1F - flight.aim(); // the laser comes out there
        seed += 17;
        // Without power it only spits now and then.
        if (flight.sink() > 0.5F && Flames.hash(seed, (int) flight.age() / 3) > 0.45F) continue;
        Matrix4f limb = Flock.blocks(RivetRenderer.matrix(RivetPose.part(model, nozzle.piece().limb)));
        Vector3f at = limb.transformPosition(new Vector3f(nozzle.x(), nozzle.y(), nozzle.z()).div(16F));
        if (foot && flight.tuck() > 0.01F) Flock.footAt(state.id, nozzle.piece() == Piece.RIGHT_LEG, poseStack.last().pose().transformPosition(new Vector3f(at)));
        flames.jet(at, limb.transformDirection(new Vector3f(nozzle.dx(), nozzle.dy(), nozzle.dz())), length, nozzle.radius(), Flames.PIXEL, seed, flight.age());
    }
    flames.submit(poseStack, collector, visual.paint().glow());
}

@Override
public void submitArm(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, FormVisual visual,
                          HumanoidArm side, boolean slim) {
        if (plates == null) return;
        ModelPart arm = new ModelPart(List.of(), Map.of()); // only carries the pose
        FirstPersonForms.poseArm(arm, side);
        Piece piece = side == HumanoidArm.RIGHT ? Piece.RIGHT_ARM : Piece.LEFT_ARM;
        Placement at = placement(visual, piece, arm);
        if (at != null) plates.submit(poseStack, collector, piece, at, visual.paint(), light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** Lifted off the pad with the arms wide, so that everything can come to its place. */
    private static void dress(HumanoidModel<?> model, AvatarRenderState state, float frame, HumanoidArm side) {
        float up = Ease.smooth(Ease.between(frame, 3F, SceneType.RISEN)) * (1F - Ease.in(Ease.between(frame, SceneType.SINKS, SceneType.LANDS)));
        float wide = Ease.smooth(Ease.between(frame, 6F, SceneType.RISEN + 4F)) * (1F - 0.6F * Ease.smooth(Ease.between(frame, 72F, 88F))) * (1F - Ease.between(frame, SceneType.SINKS, SceneType.LANDS));
        dressing(frame, state.ageInTicks).apply(model, state, side);
        float right = side == HumanoidArm.RIGHT ? 1F : -1F, sway = 0.05F * Mth.sin(state.ageInTicks * 0.12F) * up;
        ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        arm.zRot += right * (1.15F * wide + sway);
        arm.xRot -= 0.15F * wide;
        // Everything but the arms once, whichever of the two comes: as in FlightPose.
        if (side == HumanoidArm.LEFT || state.leftArmPose != FormPoses.SCENE.getValue()) {
            for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightLeg, model.leftLeg}) part.y -= LIFT * up;
            model.rightLeg.xRot += (0.12F + sway) * up;
            model.leftLeg.xRot += (0.3F - sway) * up;
            model.rightLeg.zRot += 0.1F * up;
            model.leftLeg.zRot -= 0.1F * up;
            model.head.xRot -= 0.2F * wide;
        }
        arm.y -= LIFT * up;
    }

    /** Null while the part is not on its limb. */
    private static @Nullable Placement placement(FormVisual visual, Piece piece, ModelPart limb) {
        SceneType scene = visual.sceneType();
        if (scene == null || scene.kind == SceneType.Kind.NEUTRAL) return visual.worn() == null ? null : new Placement(RivetRenderer.matrix(limb), true, 0F, RivetRenderer.lamps(visual));
        if (!scene.protects(piece.part, visual.frame())) return null;
        float since = visual.frame() - scene.lock(piece.part), flash = scene.kind == SceneType.Kind.ON ? 0.75F * (1F - Ease.between(since, 0.5F, 4.5F)) : 0F;
        // The light goes through all of it once the helmet is on, and out before the first part leaves.
        float power = scene.kind == SceneType.Kind.ON ? Math.max(0.35F * Ease.between(since, 0F, 3F), Ease.between(visual.frame(), scene.length - 4F, scene.length - 1F))
                : 1F - Ease.between(visual.frame(), 0F, 3F);
        Matrix4f at = RivetRenderer.matrix(limb);
        // It hits a little too far in, then sits.
        if (scene.kind == SceneType.Kind.ON && since < 3F) at.translate(Route.out(piece).mul(-0.9F * (float) Math.sin(since / 3F * Math.PI)));
        return new Placement(at, true, flash, power);
    }

    @Override
    public boolean hidesArm(FormVisual visual, HumanoidArm side) {
        return false; // the shells have gaps, the arm stays under them
    }

    @Override
    public void extract(AvatarRenderState state, FormVisual visual) {
        if (!visual.settled()) return;
        state.showHat = false;
        state.showJacket = false;
        state.showLeftSleeve = false;
        state.showRightSleeve = false;
        state.showLeftPants = false;
        state.showRightPants = false;
    }

    /** Arms a little away from the body, so that the parts find their way in. The player may walk meanwhile, so nothing else is held. */
    @Override
    public void pose(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side) {
        if (visual.sceneType() == SceneType.STARLING_DRESS) {
            dress(model, state, visual.frame(), side);
            return;
        }
        if (visual.scene() == null) {
            FlightPose flight = state.getRenderData(FlightPose.KEY);
            if (flight != null) flight.apply(model, state, side);
            return;
        }
        float open = RivetPose.weight(visual.frame(), visual.scene().type().length) * OPEN;
        ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        if (!(side == HumanoidArm.RIGHT ? state.rightHandItemState : state.leftHandItemState).isEmpty()) arm.xRot = arm.xRot * 0.5F - (float) Math.PI / 10F;
        arm.zRot += side == HumanoidArm.RIGHT ? open : -open;
    }
}
