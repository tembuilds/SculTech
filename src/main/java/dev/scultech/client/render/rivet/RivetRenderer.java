package dev.scultech.client.render.rivet;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormRenderer;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.rivet.RivetShape.Pack;
import dev.scultech.client.render.rivet.RivetShape.Piece;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;

/** The Rivet on a player, worn or on its way. The robot arms themselves belong to the gantry's block entity renderer. */
public final class RivetRenderer implements FormRenderer {
    private @Nullable RivetPlates plates;

    @Override
    public void bake(EntityModelSet models) {
        plates = new RivetPlates();
    }

    /** Also used by the gantry for a docked suit. Null before the first resource load. */
    public @Nullable RivetPlates plates() {
        return plates;
    }

    @Override
    public void submitBody(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual,
                           PlayerModel model, boolean slim) {
        if (plates == null || visual.worn() == null && visual.scene() == null) return;
        Scene scene = visual.scene();
        // Hooks and arms stand where the scene says, even while the player is still turning towards the front.
        Matrix4f toPlayer = scene == null || scene.machine().isEmpty() ? new Matrix4f() : gantryToPlayer(state, scene);
        Matrix4f toGantry = new Matrix4f(toPlayer).invert();
        Function<Limb, Matrix4f> limbs = limb -> new Matrix4f(toGantry).mul(matrix(RivetPose.part(model, limb)));
        for (Piece piece : Piece.ALL) {
            RivetMotion.Placement at = placement(visual, piece, limbs, false);
            if (at == null || state.isInvisible && at.power() <= 0F) continue;
            at.matrix().mulLocal(toPlayer);
            plates.submit(poseStack, collector, piece, at, visual.paint(), light, overlay, state.outlineColor);
        }
    }

    /** The suit folded up on the back, or on its way there or from there. */
    public void submitPack(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual, PlayerModel model) {
        if (plates == null || state.isInvisible || !visual.stowed() && !visual.in(SceneType.RIVET_EJECT) && !visual.in(SceneType.RIVET_UNFOLD)) return;
        Matrix4f body = matrix(model.body);
        for (Pack part : Pack.values()) {
            RivetMotion.Placement at = visual.stowed() ? RivetMotion.packed(part, body, lamps(visual)) : RivetMotion.packDuring(visual.sceneType(), visual.frame(), part, body);
            if (at != null) plates.submit(poseStack, collector, part, at, visual.paint(), light, overlay, state.outlineColor);
        }
    }

    /** From the space of the choreography, which stands at the scene's anchor, to that of the player as they are drawn now. Pixels. */
    private static Matrix4f gantryToPlayer(AvatarRenderState state, Scene scene) {
        Vec3 off = scene.anchor().subtract(state.x, state.y, state.z);
        return GantrySpace.matrix(state.bodyRot).invert().translate((float) off.x, (float) off.y, (float) off.z).mul(GantrySpace.matrix(scene.yaw()));
    }

    @Override
    public void submitArm(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, FormVisual visual,
                          HumanoidArm side, boolean slim) {
        if (plates == null) return;
        ModelPart arm = new ModelPart(List.of(), Map.of()); // only carries the pose
        FirstPersonForms.poseArm(arm, side);
        Matrix4f matrix = matrix(arm);
        Limb limb = side == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        for (Piece piece : Piece.ALL) {
            if (piece.limb != limb) continue;
            RivetMotion.Placement at = placement(visual, piece, l -> matrix, true);
            if (at != null) plates.submit(poseStack, collector, piece, at, visual.paint(), light, OverlayTexture.NO_OVERLAY, 0);
        }
    }

    private static RivetMotion.@Nullable Placement placement(FormVisual visual, Piece piece, Function<Limb, Matrix4f> limbs, boolean near) {
        SceneType scene = visual.sceneType();
        if (scene == null || scene.kind == SceneType.Kind.NEUTRAL) return RivetMotion.worn(piece, limbs, lamps(visual));
        return RivetMotion.during(scene, visual.frame(), piece, limbs, near);
    }

    /** Lamps breathe a little, dim with the charge, and flicker when it is nearly gone. */
    public static float lamps(FormVisual visual) {
        if (visual.vigor() <= 0) return 0F;
        float breath = 0.94F + 0.06F * (float) Math.sin(visual.age() * 0.09F);
        if (visual.vigor() > 1) return breath * (0.7F + 0.075F * visual.vigor());
        return (int) (visual.age() * 0.7F) * 7919 % 5 == 0 ? 0.15F : 0.6F * breath;
    }

    public static Matrix4f matrix(ModelPart part) {
        return new Matrix4f().translation(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
    }

    @Override
    public boolean hidesArm(FormVisual visual, HumanoidArm side) {
        return false; // the plates have gaps, the arm stays under them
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

    @Override
    public void pose(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side) {
        SceneType scene = visual.sceneType();
        // Called once per arm: pose the whole body once, on the second call.
        if (side != HumanoidArm.LEFT || scene != SceneType.RIVET_DRESS && scene != SceneType.RIVET_UNDRESS) return;
        RivetPose.apply(model, RivetPose.weight(visual.frame(), scene.length));
    }
}
