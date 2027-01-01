package dev.scultech.client.render.silt;

import dev.scultech.silt.SculTechItem;
import dev.scultech.form.FormType;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormPoses;
import dev.scultech.client.render.FormRenderer;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetRenderer;
import dev.scultech.client.render.silt.SiltShape.Piece;
import dev.scultech.client.render.starling.FlightPose;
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
import net.minecraft.core.ClientAsset;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The SILT on a player. Nothing of them shows while it is out: it has a closed layer on every limb that moves with it, their hat, sleeves and jacket are not drawn,
 * and even the skin below is swapped for a dark one, for whatever else might draw that.
 */
public final class SiltRenderer implements FormRenderer {
    /** Everything is covered from this tick on, see {@link SiltShape#reach}. */
    private static final float COVERED = 37F;
    private static final Map<PlayerModelType, PlayerSkin> SKINS;

    static {
        ClientAsset.Texture dark = new ClientAsset.ResourceTexture(SculTech.id("entity/silt/skin"));
        SKINS = Map.of(PlayerModelType.WIDE, PlayerSkin.insecure(dark, null, null, PlayerModelType.WIDE), PlayerModelType.SLIM, PlayerSkin.insecure(dark, null, null, PlayerModelType.SLIM));
    }

    private @Nullable SiltBody body;

    /** For whoever is covered from head to foot. */
    public static PlayerSkin dark(PlayerModelType model) {
        return SKINS.get(model);
    }

    @Override
    public void bake(EntityModelSet models) {
        if (body == null) body = new SiltBody();
    }

    /** How far it has spread, in ticks of the way out; less than 0: over all of them. */
    static float spread(FormVisual visual) {
        if (visual.in(SceneType.SILT_DEPLOY)) return visual.frame() >= COVERED ? -1F : visual.frame();
        if (visual.in(SceneType.SILT_RETRACT)) return visual.frame() <= 0F ? -1F : COVERED * (1F - Ease.between(visual.frame(), 0F, SceneType.SILT_RETRACT.length - 1F));
        return -1F;
    }

    private static SiltMotion.Pose motion(AvatarRenderState state) {
        SiltMotion.Pose motion = state.getRenderData(SiltMotion.KEY);
        return motion == null ? SiltMotion.Pose.STILL : motion;
    }

    /** They come on when the face has closed, and go out before it opens. */
    private static float power(FormVisual visual, float upTo) {
        if (visual.in(SceneType.SILT_DEPLOY)) return RivetRenderer.lamps(visual) * (0.4F + 0.6F * Ease.between(visual.frame(), COVERED - 1F, SceneType.SILT_DEPLOY.length));
        return upTo < 0F ? RivetRenderer.lamps(visual) : 0.4F * RivetRenderer.lamps(visual);
    }

    private static SiltBody.Look look(FormVisual visual, SiltMotion.Pose motion, float upTo) {
        return new SiltBody.Look(upTo, motion.thick(), upTo >= 0F ? -1 : (int) motion.stir() % SiltBody.STIR, power(visual, upTo), visual.paint());
    }

    @Override
    public void submitBody(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual, PlayerModel model, boolean slim) {
        if (body == null || visual.worn() == null) return;
        float upTo = spread(visual);
        SiltMotion.Pose motion = motion(state);
        SiltBody.Look look = look(visual, motion, upTo);
        if (state.isInvisible && look.power() <= 0F) return;
        FlightPose flight = state.getRenderData(FlightPose.KEY);
        for (Piece piece : Piece.ALL) {
            Matrix4f at = RivetRenderer.matrix(RivetPose.part(model, piece.limb));
            body.submit(poseStack, collector, piece, slim, at, look, light, overlay, state.outlineColor);
            grains(poseStack, collector, piece, slim, at, visual, motion, upTo, flight, state, light);
            if (piece != (state.mainArm == HumanoidArm.RIGHT ? Piece.RIGHT_ARM : Piece.LEFT_ARM)) continue;
            forged(poseStack, collector, light, at, state, visual, model, slim);
        }
    }

    /** What the nanoforge has made in the main hand, at: that arm. */
    public static void forged(PoseStack poseStack, SubmitNodeCollector collector, int light, Matrix4f at, AvatarRenderState state, FormVisual visual, PlayerModel model, boolean slim) {
        SiltMotion.Pose motion = motion(state);
        tool(poseStack, collector, light, at, state.mainArm, slim, motion, state.ageInTicks, visual, TILT);
        if (motion.shield() <= 0F) return;
        // Before the hand, upright, and towards what they look at.
        Vector3f hand = at.transformPosition(palm(state.mainArm, slim));
        poseStack.pushPose();
        poseStack.translate(hand.x / 16F, hand.y / 16F, hand.z / 16F);
        poseStack.mulPose(new Matrix4f().rotateY(model.head.yRot).rotateX(0.5F * model.head.xRot).translate(0F, -1.5F / 16F, -4.6F / 16F));
        shield(poseStack, collector, light, motion, state.ageInTicks, visual);
        poseStack.popPose();
    }

    /** How far a tool leans forwards out of the hand. */
    private static final float TILT = -0.9F, TILT_OWN = -0.5F;

    private static Vector3f palm(HumanoidArm side, boolean slim) {
        return new Vector3f((side == HumanoidArm.RIGHT ? -1F : 1F) * (slim ? 0.5F : 1F), 9F, 0F);
    }

    private static int light(FormVisual visual) {
        return visual.worn() == FormType.SCULTECH && visual.paint().glow() == 0 ? SculTechItem.AMBER : Grains.glow(visual.paint().glow());
    }

    private static int base(FormVisual visual) {
        return visual.paint().primary() == 0 ? visual.worn() == FormType.SCULTECH ? 0x3A3A46 : Grains.SLATE : visual.paint().primary() & 0xFFFFFF;
    }

    private static void tool(PoseStack poseStack, SubmitNodeCollector collector, int light, Matrix4f arm, HumanoidArm side, boolean slim, SiltMotion.Pose motion, float age, FormVisual visual, float tilt) {
        if (motion.out() <= 0F) return;
        Vector3f palm = palm(side, slim);
        poseStack.pushPose();
        org.joml.Matrix3f upright = new org.joml.Matrix3f(poseStack.last().normal());
        if (tilt == TILT_OWN) upright.identity().rotateZ(Mth.PI);
        poseStack.mulPose(new Matrix4f(arm).setTranslation(arm.m30() / 16F, arm.m31() / 16F, arm.m32() / 16F).translate(palm.x / 16F, palm.y / 16F, palm.z / 16F).rotateX(tilt));
        poseStack.last().normal().set(upright); // lit as if the arm hung down, or a swing would darken its lights
        collector.submitCustomGeometry(poseStack, Grains.TYPE, (last, buffer) -> SiltTools.tool(new Grains.Pen(last, buffer, light, true), motion.tool(), motion.out(), age, base(visual), light(visual)));
        poseStack.popPose();
    }

    private static void shield(PoseStack poseStack, SubmitNodeCollector collector, int light, SiltMotion.Pose motion, float age, FormVisual visual) {
        collector.submitCustomGeometry(poseStack, Grains.TYPE, (last, buffer) -> SiltTools.shield(new Grains.Pen(last, buffer, light, true), motion.shield(), motion.struck(), age, base(visual), light(visual)));
    }

    private static void grains(PoseStack poseStack, SubmitNodeCollector collector, Piece piece, boolean slim, Matrix4f at, FormVisual visual, SiltMotion.Pose motion, float upTo,
                               @Nullable FlightPose flight, AvatarRenderState state, int light) {
        boolean spreads = upTo > 0F, hit = motion.hit() < 15F && upTo < 0F, flies = flight != null && flight.jet() > 0.5F && piece != Piece.HEAD && piece != Piece.PELVIS;
        if (!spreads && !hit && !flies) return;
        int glow = Grains.glow(visual.paint().glow()), seed = state.id;
        float age = state.ageInTicks;
        boolean aims = flight != null && flight.aim() > 0.5F && (piece == Piece.RIGHT_ARM) == (state.mainArm == HumanoidArm.RIGHT);
        poseStack.pushPose();
        poseStack.mulPose(new Matrix4f(at).setTranslation(at.m30() / 16F, at.m31() / 16F, at.m32() / 16F));
        collector.submitCustomGeometry(poseStack, Grains.TYPE, (last, buffer) -> {
            Grains.Pen pen = new Grains.Pen(last, buffer, light, true);
            if (spreads) SiltGrains.front(pen, piece, slim, upTo, glow);
            if (hit) SiltGrains.burst(pen, piece, slim, motion.hit(), motion.thick(), glow, seed + (int) (age - motion.hit()));
            if (flies) stream(pen, piece, slim, flight, aims, age, glow, seed * 1_000);
        });
        poseStack.popPose();
    }

    private static void stream(Grains.Pen pen, Piece piece, boolean slim, FlightPose flight, boolean aims, float age, int glow, int seed) {
        float jet = flight.jet(), weak = 1F - 0.75F * flight.sink();
        Vector3f down = new Vector3f(0F, 1F, 0F);
        switch (piece) {
            case LEFT_ARM, RIGHT_ARM -> {
                if (!aims) SiltGrains.stream(pen, new Vector3f(piece.leftArm() ? slim ? 0.5F : 1F : slim ? -0.5F : -1F, 10.2F, 0F), down, 1.5F, 0.7F * jet, (int) (9 * weak), age, glow, seed + piece.ordinal() * 100);
            }
            case LEFT_LEG, RIGHT_LEG -> SiltGrains.stream(pen, new Vector3f(0F, 12.2F, 0F), down, 1.7F, 1.15F * jet, (int) (16 * weak), age, glow, seed + piece.ordinal() * 100);
            case CHEST -> {
                for (int side = -1; side <= 1; side += 2) SiltGrains.stream(pen, new Vector3f(side * 2.1F, 2.5F, 2.7F), new Vector3f(side * 0.18F, 0.86F, 0.48F).normalize(), 1.2F, 0.95F * jet, (int) (11 * weak), age, glow, seed + 900 + side * 50);
            }
            default -> {}
        }
    }

    @Override
    public void submitArm(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, FormVisual visual, HumanoidArm side, boolean slim) {
        if (body == null || visual.worn() == null) return;
        ModelPart arm = new ModelPart(List.of(), Map.of()); // only carries the pose
        FirstPersonForms.poseArm(arm, side);
        Piece piece = side == HumanoidArm.RIGHT ? Piece.RIGHT_ARM : Piece.LEFT_ARM;
        float upTo = spread(visual);
        SiltMotion.Pose motion = motion(state);
        SiltBody.Look look = look(visual, motion, upTo);
        Matrix4f at = RivetRenderer.matrix(arm);
        body.submit(poseStack, collector, piece, slim, at, look, light, OverlayTexture.NO_OVERLAY, 0);
        grains(poseStack, collector, piece, slim, at, visual, motion, upTo, null, state, light);
        forgedOwn(poseStack, collector, light, at, state, visual, side, slim);
    }

    /** The same in first person. */
    public static void forgedOwn(PoseStack poseStack, SubmitNodeCollector collector, int light, Matrix4f at, AvatarRenderState state, FormVisual visual, HumanoidArm side, boolean slim) {
        if (side != state.mainArm) return;
        SiltMotion.Pose motion = motion(state);
        tool(poseStack, collector, light, at, side, slim, motion, state.ageInTicks, visual, TILT_OWN);
        if (motion.shield() <= 0F) return;
        // Not with the arm but with the view, low on that side, so that it leaves enough of it free.
        // The arm comes turned into the world with the camera, so the shield has to be turned with it too.
        Quaternionf view = new Quaternionf(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        Vector3f palm = palm(side, slim), hand = view.transformInverse(poseStack.last().pose().transformPosition(at.transformPosition(palm).div(16F)));
        float right = side == HumanoidArm.RIGHT ? 1F : -1F;
        poseStack.pushPose();
        PoseStack.Pose last = poseStack.last();
        last.pose().rotation(view).translate(hand.x - right * 0.16F, hand.y + 0.08F, hand.z - 0.16F).rotateY(right * 0.3F).rotateZ(Mth.PI).scale(0.74F);
        last.normal().rotation(view).rotateZ(Mth.PI);
        shield(poseStack, collector, light, motion, state.ageInTicks, visual);
        poseStack.popPose();
    }

    /** Only while it still spreads over it. */
    @Override
    public boolean hidesArm(FormVisual visual, HumanoidArm side) {
        return visual.worn() != null && spread(visual) < 0F;
    }

    @Override
    public void extract(AvatarRenderState state, FormVisual visual) {
        if (visual.worn() == null) return;
        float upTo = spread(visual);
        boolean all = upTo < 0F;
        // The outer layer of a skin lies as high as the swarm does. It goes once that is above it.
        if (all || upTo > 24F) state.showHat = false;
        if (all || upTo > 12F) state.showJacket = false;
        if (all || upTo > 17F) state.showLeftSleeve = state.showRightSleeve = false;
        if (all || upTo > 23F) state.showLeftPants = state.showRightPants = false;
        state.showExtraEars = false;
        state.arrowCount = state.stingerCount = 0; // swallowed
        if (all) state.skin = dark(state.skin.model());
    }

    /** Coming out it lifts their chin and opens their hands a little. They may walk and fight meanwhile, so nothing else is held. */
    @Override
    public void pose(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side) {
        if (visual.scene() == null) {
            FlightPose flight = state.getRenderData(FlightPose.KEY);
            if (flight != null) flight.apply(model, state, side);
            return;
        }
        float weight = RivetPose.weight(visual.frame(), visual.scene().type().length), open = 0.3F * weight;
        ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        if (!(side == HumanoidArm.RIGHT ? state.rightHandItemState : state.leftHandItemState).isEmpty()) arm.xRot = arm.xRot * 0.5F - (float) Math.PI / 10F;
        arm.zRot += side == HumanoidArm.RIGHT ? open : -open;
        if (side == HumanoidArm.LEFT) model.head.xRot -= 0.22F * (visual.in(SceneType.SILT_DEPLOY) ? Ease.smooth(Ease.between(visual.frame(), 18F, 26F)) * (1F - Ease.smooth(Ease.between(visual.frame(), 34F, 40F))) : 0F);
    }
}
