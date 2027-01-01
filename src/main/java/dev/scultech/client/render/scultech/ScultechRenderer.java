package dev.scultech.client.render.scultech;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormRenderer;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetRenderer;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.silt.SiltRenderer;
import dev.scultech.client.render.silt.SiltShape.Piece;
import dev.scultech.client.render.starling.Flames;
import dev.scultech.client.render.starling.FlightPose;
import dev.scultech.client.render.starling.Flock;
import dev.scultech.client.render.symbiote.SculkHalf;
import dev.scultech.form.SceneType;
import dev.scultech.silt.SculTechItem;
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
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The SculTech suit on a player: sculk on the left, tech on the right, whichever hand is the main one. Like the SILT it covers all of them. */
public final class ScultechRenderer implements FormRenderer {
    /** 0..1: both halves work together, and the line between them stands open. */
    public static final ContextKey<Float> OPEN = new ContextKey<>(SculTech.id("scultech_open"));
    /** Everything is there from this tick on. */
    private static final float WHOLE = SceneType.FUSED + 1F;

    private @Nullable ScultechBody body;

    @Override
    public void bake(EntityModelSet models) {
        if (body == null) body = ScultechBody.get();
    }

    /** The tick of the way on that this looks like; less than 0: whole. */
    private static float upTo(FormVisual visual) {
        if (visual.in(SceneType.SCULTECH_DEPLOY)) return visual.frame() >= WHOLE ? -1F : visual.frame();
        if (visual.in(SceneType.SCULTECH_RETRACT)) return visual.frame() <= 0F ? -1F : WHOLE * (1F - Ease.between(visual.frame(), 0F, SceneType.SCULTECH_RETRACT.length - 1F));
        return -1F;
    }

    private static ScultechBody.Look look(FormVisual visual, float upTo) {
        boolean calm = ModConfig.CLIENT.lessFlashing.getAsBoolean();
        float flash = 0F;
        if (visual.in(SceneType.SCULTECH_DEPLOY) && visual.frame() > SceneType.MEET) {
            // The line lights up while it closes, and both halves answer with one beat.
            flash = visual.frame() < SceneType.FUSED ? 0.5F * Ease.between(visual.frame(), SceneType.FUSED - 2F, SceneType.FUSED) : 1F - Ease.between(visual.frame(), SceneType.FUSED, SceneType.SCULTECH_DEPLOY.length);
            if (calm) flash *= 0.35F;
        }
        float lamps = RivetRenderer.lamps(visual), power = visual.in(SceneType.SCULTECH_DEPLOY) ? lamps * (0.45F + 0.55F * Ease.between(visual.frame(), SceneType.FUSED - 1F, SceneType.FUSED + 2F)) : lamps;
        float age = visual.age(), beat = Mth.sin(age * Mth.TWO_PI / (ScultechBody.WAVE * ScultechBody.WAVES));
        return new ScultechBody.Look(upTo, power, 0.72F + (calm ? 0.08F : 0.2F) * beat, Mth.positiveModulo(age / ScultechBody.WAVE, ScultechBody.WAVES), flash, Mth.sin(age * 0.085F), visual.paint());
    }

    @Override
    public void submitBody(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual, PlayerModel model, boolean slim) {
        if (body == null || visual.worn() == null) return;
        float upTo = upTo(visual);
        ScultechBody.Look look = look(visual, upTo);
        for (Piece piece : Piece.ALL) body.submit(pose, collector, piece, slim, RivetRenderer.matrix(RivetPose.part(model, piece.limb)), look, light, overlay, state.outlineColor);
        // shortcut: tools come out of the main hand, because the game swings that one. Left-handed people hold them in the sculk; give the swing its own arm if that matters.
        SiltRenderer.forged(pose, collector, light, RivetRenderer.matrix(state.mainArm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm), state, visual, model, slim);
        FlightPose flight = state.getRenderData(FlightPose.KEY);
        Matrix4f back = RivetRenderer.matrix(model.body), head = RivetRenderer.matrix(model.head);
        SculkHalf.submit(pose, collector, light, overlay, state.outlineColor, state, back, head, flight == null ? new Quaternionf() : flight.body(), flight == null ? 0F : flight.flat(),
                upTo < 0F ? 1F : Ease.smooth(Ease.between(upTo, 28F, 42F)), upTo < 0F ? 1F : Ease.smooth(Ease.between(upTo, 41F, 47F)), look.pulse());
        if (flight != null && flight.jet() > 0.5F) flames(pose, collector, state, visual, flight, model);
    }

    private static final Vector3f BACK = new Vector3f(-0.22F, 0.84F, 0.5F).normalize(), DOWN = new Vector3f(0F, 1F, 0F);

    /** Only tech burns: the boot, the hand and the thruster on the shoulder blade. */
    private static void flames(PoseStack pose, SubmitNodeCollector collector, AvatarRenderState state, FormVisual visual, FlightPose flight, PlayerModel model) {
        Flames flames = new Flames();
        int seed = state.id * 31;
        float hand = 0.6F * flight.jet() * (1F - flight.aim());
        jet(flames, model, Limb.RIGHT_ARM, new Vector3f(-1F, 10.4F, 0F), DOWN, hand, 1F, seed + 1, flight);
        jet(flames, model, Limb.BODY, new Vector3f(-2.9F, 5.5F, 3.9F), BACK, flight.jet(), 1.1F, seed + 2, flight);
        // Of a boost the long trail comes out of the boot, see Flock.
        Vector3f foot = jet(flames, model, Limb.RIGHT_LEG, new Vector3f(0F, 12.3F, 0F), DOWN, 1.1F * flight.jet() * (1F - Math.min(1F, 1.6F * flight.tuck())), 1.5F, seed + 3, flight);
        if (flight.tuck() > 0.01F) Flock.footAt(state.id, true, pose.last().pose().transformPosition(foot));
        flames.submit(pose, collector, visual.paint().glow() == 0 ? SculTechItem.AMBER : visual.paint().glow());
    }

    private static Vector3f jet(Flames flames, PlayerModel model, Limb on, Vector3f at, Vector3f way, float length, float radius, int seed, FlightPose flight) {
        Matrix4f limb = RivetRenderer.matrix(RivetPose.part(model, on));
        Vector3f from = limb.transformPosition(at).div(16F);
        // Without power it only spits now and then.
        if (flight.sink() <= 0.5F || Flames.hash(seed, (int) flight.age() / 3) <= 0.45F) flames.jet(from, limb.transformDirection(new Vector3f(way)), length, radius, Flames.PIXEL, seed, flight.age());
        return from;
    }

    @Override
    public void submitArm(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, FormVisual visual, HumanoidArm side, boolean slim) {
        if (body == null || visual.worn() == null) return;
        ModelPart arm = new ModelPart(List.of(), Map.of()); // only carries the pose
        FirstPersonForms.poseArm(arm, side);
        body.submit(pose, collector, side == HumanoidArm.RIGHT ? Piece.RIGHT_ARM : Piece.LEFT_ARM, slim, RivetRenderer.matrix(arm), look(visual, upTo(visual)), light, OverlayTexture.NO_OVERLAY, 0);
        SiltRenderer.forgedOwn(pose, collector, light, RivetRenderer.matrix(arm), state, visual, side, slim);
    }

    /** Only while it still grows over it. */
    @Override
    public boolean hidesArm(FormVisual visual, HumanoidArm side) {
        return visual.worn() != null && upTo(visual) < 0F;
    }

    @Override
    public void extract(AvatarRenderState state, FormVisual visual) {
        if (visual.worn() == null) return;
        float upTo = upTo(visual);
        boolean all = upTo < 0F;
        // The outer layer of a skin lies higher than the sculk. It goes once most of that is under it.
        if (all || upTo > 40F) state.showHat = false;
        if (all || upTo > 20F) state.showJacket = false;
        if (all || upTo > 31F) state.showLeftSleeve = state.showRightSleeve = false;
        if (all || upTo > 7F) state.showLeftPants = state.showRightPants = false;
        state.showExtraEars = false;
        state.arrowCount = state.stingerCount = 0;
        if (all) state.skin = SiltRenderer.dark(state.skin.model());
    }

    /** They stand a little wider, hands open, and look up when it closes over the face. They may walk and fight meanwhile, so nothing else is held. */
    @Override
    public void pose(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side) {
        if (visual.scene() == null) {
            FlightPose flight = state.getRenderData(FlightPose.KEY);
            if (flight != null) flight.apply(model, state, side);
            float seam = state.getRenderDataOrDefault(OPEN, 0F);
            if (seam > 0F) {
                ModelPart part = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
                part.xRot = Mth.lerp(seam, part.xRot, 0.35F);
                part.zRot = Mth.lerp(seam, part.zRot, side == HumanoidArm.RIGHT ? 1.15F : -1.15F);
                if (side == HumanoidArm.LEFT) model.head.xRot -= 0.3F * seam;
            }
            return;
        }
        float weight = RivetPose.weight(visual.frame(), visual.scene().type().length), open = 0.38F * weight;
        ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        if (!(side == HumanoidArm.RIGHT ? state.rightHandItemState : state.leftHandItemState).isEmpty()) arm.xRot = arm.xRot * 0.5F - (float) Math.PI / 10F;
        arm.zRot += side == HumanoidArm.RIGHT ? open : -open;
        if (side != HumanoidArm.LEFT || !visual.in(SceneType.SCULTECH_DEPLOY)) return;
        model.head.xRot -= 0.24F * Ease.smooth(Ease.between(visual.frame(), 32F, 39F)) * (1F - Ease.smooth(Ease.between(visual.frame(), 46F, 50F)));
    }
}
