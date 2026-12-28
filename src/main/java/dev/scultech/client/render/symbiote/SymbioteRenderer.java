package dev.scultech.client.render.symbiote;

import static dev.scultech.client.render.symbiote.Phase.keys;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormPoses;
import dev.scultech.client.WarmUp;
import dev.scultech.client.render.FormRenderer;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.symbiote.Strands.Strand;
import dev.scultech.client.render.symbiote.SymbioteParts.Canvas;
import dev.scultech.client.render.symbiote.SymbioteParts.Part;
import dev.scultech.client.render.symbiote.SymbioteShape.Arms;
import dev.scultech.client.render.symbiote.SymbioteShape.Kind;
import dev.scultech.client.render.symbiote.SymbioteShape.Owner;
import dev.scultech.client.render.symbiote.SymbioteShape.Piece;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitPaint;
import dev.scultech.form.Strain;
import dev.scultech.form.Genome;
import dev.scultech.form.SceneType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** A symbiote on a player: worn, on its way, hidden, or being let go. */
public final class SymbioteRenderer implements FormRenderer {
    /** What only we need besides the FormVisual. The poses are what vanilla had chosen before ours took their place; null = left alone. */
    private record Extra(@Nullable ArmPose right, @Nullable ArmPose left, Vector3f @Nullable [][] tendrils, float[] claws) {}

    private static final ContextKey<Extra> EXTRA = new ContextKey<>(SculTech.id("symbiote_extra"));
    private static final Map<Limb, String> VANILLA = new EnumMap<>(Map.of(Limb.HEAD, "head", Limb.BODY, "body", Limb.RIGHT_ARM, "right_arm",
            Limb.LEFT_ARM, "left_arm", Limb.RIGHT_LEG, "right_leg", Limb.LEFT_LEG, "left_leg"));

    private static final List<Part> EVERYBODY = SymbioteParts.of(Owner.ANY);
    private static final Map<Owner, List<Part>> STRAINS = Map.of(Owner.REAVER, SymbioteParts.of(Owner.REAVER), Owner.STALKER, SymbioteParts.of(Owner.STALKER),
            Owner.HOWLER, SymbioteParts.of(Owner.HOWLER), Owner.BROOD, SymbioteParts.of(Owner.BROOD), Owner.GRAPPLER, SymbioteParts.of(Owner.GRAPPLER));

    @Override
    public void bake(EntityModelSet models) {}

    /** See {@link WarmUp}. */
    public void preload(Player player) {
        WarmUp.textures(List.of(SymbioteTypes.SKIN, SymbioteTypes.GLOW, SymbioteTypes.EDGE, SymbioteTypes.MASK_ON, SymbioteTypes.MASK_OFF, SymbioteTypes.STRAND_SKIN, SymbioteTypes.STRAND_GLOW, SymbioteScreen.VEINS));
        WarmUp.classes(SymbiotePose.class, SymbioteMotion.class, SymbioteScenes.class, SymbioteWorld.class, SymbioteShape.class, Strands.class, Tendrils.class, Limbs.class, CultureModel.class, Phase.class);
        // Once through all of it, for nobody to see.
        Tendrils.tick(player, FormType.REAVER);
        Tendrils.clear();
        AvatarRenderState state = new AvatarRenderState();
        FormVisual visual = new FormVisual(FormType.REAVER, new Genome(Strain.REAVER, 1, Genome.DEFAULT_COLOUR), null, 0F, 4, 0F, 0F, SuitPaint.NONE, false, 0F);
        still(state, visual);
        extract(state, visual);
    }

    // ---- state ----

    /** Called by the state modifier, which still has the player at hand. Before extract. */
    public void remember(Player player, AvatarRenderState state, FormVisual visual) {
        remember(state, visual, Tendrils.shown(player, state.partialTick), Limbs.open(player, state.partialTick));
    }

    /** For a picture of somebody who is not there: instead of the other one. */
    public void still(AvatarRenderState state, FormVisual visual) {
        remember(state, visual, Tendrils.still(visual.worn(), state.ageInTicks), Limbs.open(null, 0F));
    }

    private static void remember(AvatarRenderState state, FormVisual visual, Vector3f @Nullable [][] tendrils, float[] claws) {
        boolean ours = visual.worn() != null && visual.scene() == null;
        ArmPose right = ours && simple(state.rightArmPose) ? state.rightArmPose : null, left = ours && simple(state.leftArmPose) ? state.leftArmPose : null;
        if (right != null) state.rightArmPose = FormPoses.SCENE.getValue();
        if (left != null) state.leftArmPose = FormPoses.SCENE.getValue();
        state.setRenderData(EXTRA, new Extra(right, left, tendrils, claws));
    }

    /** Bows, shields and the like keep vanilla's own pose. */
    private static boolean simple(ArmPose pose) {
        return pose == ArmPose.EMPTY || pose == ArmPose.ITEM;
    }

    @Override
    public void extract(AvatarRenderState state, FormVisual visual) {
        Phase phase = Phase.of(visual);
        for (Part part : EVERYBODY) {
            Piece p = part.piece();
            if (p.kind() == Kind.COVER && phase.swallowed(p.on())) state.overrideModelPartVisibility(VANILLA.get(p.limb()), false);
        }
    }

    @Override
    public void pose(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side) {
        boolean right = side == HumanoidArm.RIGHT, whole = !right;
        Extra extra = state.getRenderData(EXTRA);
        if (visual.scene() == null && extra != null) {
            // Take over what the replaced pose would have done.
            ModelPart arm = right ? model.rightArm : model.leftArm;
            if ((right ? extra.right : extra.left) == ArmPose.ITEM) arm.xRot = arm.xRot * 0.5F - Mth.PI / 10F;
            arm.yRot = 0F;
            whole = right == (extra.left == null);
        }
        SymbiotePose.apply(model, state, visual, side, whole);
    }

    // ---- drawing ----

    @Override
    public void submitBody(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state, FormVisual visual,
                           PlayerModel model, boolean slim) {
        if (visual.genome() == null && visual.worn() == null) return;
        Canvas canvas = new Canvas(poseStack, collector, light, overlay, state.outlineColor, colour(visual));
        Map<Limb, Matrix4f> limbs = new EnumMap<>(Limb.class);
        for (Limb limb : Limb.values()) limbs.put(limb, matrix(RivetPose.part(model, limb)));
        Phase phase = Phase.of(visual);
        draw(canvas, visual, phase, limbs, slim, state.isInvisible, false);
        if (state.isInvisible) return;

        List<Strand> strands = new ArrayList<>(), claws = new ArrayList<>();
        Extra extra = state.getRenderData(EXTRA);
        if (phase.strain() != null && extra != null && extra.tendrils != null) back(strands, claws, extra, limbs.get(Limb.BODY), phase, visual);
        if (visual.in(SceneType.REFUSE_SUIT)) SymbioteScenes.slap(strands, limbs.get(Limb.LEFT_LEG), visual.frame());
        if (visual.in(SceneType.SYMBIOTE_FIRST_BOND)) SymbioteScenes.gripped(canvas, strands, limbs.get(Limb.BODY), visual);
        Strands.submit(canvas, strands);
        Strands.claws(canvas, claws);
        if (visual.in(SceneType.SYMBIOTE_RETRACT)) SymbioteScenes.wisp(canvas, limbs.get(Limb.BODY), visual);
    }

    @Override
    public void submitArm(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, FormVisual visual,
                          HumanoidArm side, boolean slim) {
        if (visual.genome() == null && visual.worn() == null) return;
        Canvas canvas = new Canvas(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0, colour(visual));
        ModelPart arm = new ModelPart(List.of(), Map.of()); // only carries the pose
        FirstPersonForms.poseArm(arm, side);
        Limb limb = side == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        Matrix4f first = matrix(arm);
        // In front of your own eyes the big forearm would hide its own claws.
        if (visual.worn() == FormType.REAVER && side == HumanoidArm.RIGHT && hidesArm(visual, side)) first.scale(0.72F, 1.06F, 0.72F);
        draw(canvas, visual, Phase.of(visual), Map.of(limb, first), slim, state.isInvisible, true);
    }

    @Override
    public boolean hidesArm(FormVisual visual, HumanoidArm side) {
        return Phase.of(visual).swallowed(side == HumanoidArm.RIGHT ? 28F : 26F);
    }

    /** First person scenes: you see your hands go under. In front of the camera, blocks, +x right, +y up, -z away. */
    public void holdUp(PoseStack pose, FormVisual visual, HumanoidArm side) {
        float right = side == HumanoidArm.RIGHT ? 1F : -1F, f = visual.frame();
        // in: towards the middle, up, out: away from the eyes, turn: palms, all 0 = where vanilla holds an empty hand
        float in = 0F, up = 0F, out = 0F, turn = 0F, shake = 0F;
        switch (visual.sceneType()) {
            case SYMBIOTE_MANIFEST, SYMBIOTE_FIRST_BOND -> {
                float t = visual.in(SceneType.SYMBIOTE_FIRST_BOND) ? f - 30F : f;
                in = keys(t, 0, 0F, 5, 0.3F, 13, 0.3F, 18, 0.2F, 30, 0.22F, 34, 0.05F, 44, 0F, 45, 0.22F, 50, 0F);
                up = keys(t, 0, 0F, 5, -0.12F, 13, -0.1F, 18, 0.12F, 30, 0.14F, 35, -0.7F, 44, -0.7F, 45.2F, 0.16F, 47, 0.1F, 50, 0F);
                out = keys(t, 0, 0F, 13, 0.02F, 18, 0.2F, 30, 0.22F, 44, 0F, 45.2F, 0.3F, 50, 0F);
                turn = keys(t, 13, 0F, 18, -14F, 24, 12F, 30, -6F, 34, 0F, 45.2F, -16F, 50, 0F);
                shake = keys(t, 0, 0F, 14, 0.4F, 28, 1F, 32, 0F, 47.4F, 0F, 48.2F, 1.2F, 50, 0F);
                if (t < 0F) {
                    // Grabbing at the thing on the chest.
                    in = keys(f, 0, 0F, 6, 0.1F, 9.8F, 0.3F, 11.4F, -0.2F, 15, 0.36F, 30, 0F);
                    up = keys(f, 0, 0F, 9.8F, 0.14F, 11.4F, 0.2F, 15, -0.14F, 30, 0F);
                    out = keys(f, 0, 0F, 9.8F, 0.3F, 12, 0F);
                    for (float bite : new float[] {12F, 17F, 22F, 27F}) up += 0.09F * right * SymbiotePose.bump(f, bite + 0.9F, 1.8F);
                    shake = f > 11F ? 0.8F : 0F;
                }
            }
            case SYMBIOTE_RETRACT -> {
                in = keys(f, 0, 0F, 8, 0.2F, 16, 0.2F, 24, 0F);
                up = keys(f, 0, 0F, 8, 0.1F, 16, 0.1F, 24, 0F);
                turn = keys(f, 4, 0F, 10, 12F, 18, -8F, 24, 0F);
                shake = 0.3F;
            }
            case SEVERANCE -> {
                in = keys(f, 0, 0F, 10, 0.24F, 40, 0.2F, 48, -0.1F, 80, -0.1F, 86, 0.2F, 100, 0F);
                up = keys(f, 0, 0F, 10, 0.05F, 40, 0F, 48, -0.12F, 80, -0.1F, 84, -0.45F, 100, 0F);
                shake = keys(f, 0, 0F, 6, 0.9F, 40, 0.5F, 80, 0.9F, 84, 0F);
            }
            case REFUSE_SUIT -> up = -0.8F * Math.min(1F, Math.min(f / 5F, (30F - f) / 5F));
            default -> { }
        }
        pose.translate(-right * in + shake * 0.012F * Mth.sin(f * 5.3F + right), up + shake * 0.014F * Mth.sin(f * 6.7F), -out);
        pose.rotateDegrees(Axis.ZP, right * turn + shake * 1.5F * Mth.sin(f * 4.1F + right));
    }

    private static void draw(Canvas canvas, FormVisual visual, Phase phase, Map<Limb, Matrix4f> limbs, boolean slim, boolean invisible, boolean near) {
        boolean calm = calm();
        for (Part part : EVERYBODY) {
            Piece p = part.piece();
            Matrix4f limb = limbs.get(p.limb());
            if (limb == null || p.arms() == (slim ? Arms.WIDE : Arms.SLIM)) continue;
            switch (p.kind()) {
                case COVER -> cover(canvas, part, limb, phase, visual, invisible, calm);
                case VEIN -> veins(canvas, part, limb, phase, visual, invisible, calm);
                case HOST -> host(canvas, part, limb, phase, visual, invisible, calm);
                default -> {
                    if (phase.strain() != null) piece(canvas, part, p.kind() == Kind.SPLASH ? new Matrix4f() : limb, phase, visual, invisible, calm);
                }
            }
        }
        if (phase.strain() == null) return;
        for (Part part : STRAINS.get(phase.strain())) {
            // The eyes sit right behind the shoulder: what grows there would only be in the way.
            if (near && part.piece().y() < 3F) continue;
            Matrix4f limb = limbs.get(part.piece().limb());
            if (limb != null) piece(canvas, part, limb, phase, visual, invisible, calm);
        }
    }

    private static void piece(Canvas canvas, Part part, Matrix4f limb, Phase phase, FormVisual visual, boolean invisible, boolean calm) {
        Piece p = part.piece();
        Matrix4f place = SymbioteMotion.place(p, phase, visual);
        if (place == null) return;
        Matrix4f matrix = new Matrix4f(limb).mul(place);
        if (!invisible) canvas.solid(part, matrix);
        float unseen = invisible ? 0.3F : 1F;
        if (p.kind() == Kind.EYE) {
            float open = SymbioteMotion.open(p, phase, visual.age());
            float power = visual.vigor() <= 0 ? 0.35F : visual.vigor() == 1 ? 0.75F : 1F;
            if (open > 0.15F) canvas.shine(part, matrix, power * unseen, 0.1F + 0.6F * SymbiotePose.bump(phase.leaving() ? 50F : phase.t(), 45.4F, 2F));
        } else if (p.id().equals("heart") || p.id().startsWith("glow_")) {
            canvas.shine(part, matrix, Math.max(SymbioteMotion.pulse(visual, 0F, calm), visual.open()) * unseen, 0.6F * visual.open());
        } else if (p.kind() == Kind.GROWTH) {
            canvas.shine(part, matrix, SymbioteMotion.pulse(visual, SymbioteMotion.distance(p), calm) * unseen, 0F);
        }
    }

    private static void cover(Canvas canvas, Part part, Matrix4f limb, Phase phase, FormVisual visual, boolean invisible, boolean calm) {
        Piece p = part.piece();
        if (visual.in(SceneType.REFUSE_SUIT) && p.limb() == Limb.LEFT_LEG && !invisible) {
            // Only this leg, and only to the knee: enough to hit with.
            float upTo = keys(visual.frame(), 13, 23.5F, 20, 29F, 26, 29F, 30, 23.5F);
            if (upTo > 24F) canvas.spread(part, new Matrix4f(limb).translate(p.x(), p.y(), p.z()), SymbioteTypes.MASK_ON, upTo * 5F / 255F, (upTo + 0.7F) * 5F / 255F, 0.8F, 0.9F);
            return;
        }
        if (phase.strain() == null) return;
        Matrix4f matrix = new Matrix4f(limb).mul(SymbioteMotion.cover(p, phase, visual));
        float pulse = SymbioteMotion.pulse(visual, SymbioteMotion.distance(p), calm), t = phase.t();
        if (phase.swallowed(p.on())) {
            if (!invisible) canvas.solid(part, matrix);
            // Still hot from closing.
            float fresh = phase.leaving() ? 0F : 1F - Ease.between(t, p.on(), p.on() + 5F);
            canvas.shine(part, matrix, Math.max(pulse, fresh) * (invisible ? 0.3F : 1F), 0.4F * fresh);
        } else if (!invisible) {
            if (phase.leaving()) {
                float left = (24F - t) * 10F / 255F;
                if (t < p.off()) canvas.spread(part, matrix, SymbioteTypes.MASK_OFF, left - 8F / 255F, left, calm ? 0.5F : 0.85F, 0.9F);
            } else if (t > 5F) {
                canvas.spread(part, matrix, SymbioteTypes.MASK_ON, t * 5F / 255F, (t + 0.9F) * 5F / 255F, calm ? 0.55F : 0.75F + 0.25F * Mth.sin(t * 2.6F), 0.8F);
            }
        }
    }

    private static void veins(Canvas canvas, Part part, Matrix4f limb, Phase phase, FormVisual visual, boolean invisible, boolean calm) {
        Piece p = part.piece();
        if (visual.scene() == null || phase.swallowed(p.on())) return;
        float reach = SymbioteMotion.reach(p, phase, visual);
        if (reach <= 0.01F) return;
        float strength = calm ? 0.8F : 0.78F + 0.22F * Mth.sin(visual.frame() * 1.3F);
        canvas.veins(part, new Matrix4f(limb).translate(p.x(), p.y(), p.z()), reach, strength * (invisible ? 0.3F : 1F));
    }

    /** What is left to see of a hidden one. */
    private static void host(Canvas canvas, Part part, Matrix4f limb, Phase phase, FormVisual visual, boolean invisible, boolean calm) {
        float strength = phase.strain() != null || visual.genome() == null ? 0F
                : visual.in(SceneType.SEVERANCE) ? 0.5F * (1F - Ease.between(visual.frame(), 8F, 26F)) : 0.24F + 0.22F * SymbioteMotion.pulse(visual, 6F, calm);
        // Fades in where the last of the skin has drained off.
        if (visual.in(SceneType.SYMBIOTE_RETRACT)) strength = 0.35F * Ease.between(visual.frame(), 18F, 24F);
        if (strength <= 0F) return;
        Piece p = part.piece();
        canvas.shine(part, new Matrix4f(limb).translate(p.x(), p.y(), p.z()), strength * (invisible ? 0.3F : 1F), 0F);
    }

    private static void back(List<Strand> strands, List<Strand> claws, Extra extra, Matrix4f body, Phase phase, FormVisual visual) {
        Vector3f[][] tendrils = extra.tendrils;
        boolean four = visual.worn() == FormType.GRAPPLER, howler = visual.worn() == FormType.HOWLER;
        Tendrils.Kind[] kinds = Tendrils.kinds(visual.worn());
        for (int i = 0; i < Math.min(kinds.length, tendrils.length); i++) {
            // The four big ones push out of their sockets one after the other as soon as these are there, and draw back in the reverse order before they are gone.
            // Those of a Howler do the same as soon as its back is closed. The others whip out at the end.
            boolean slow = four || howler;
            float turn = four ? phase.leaving() ? (3 - i) * 2.6F : 20.5F + i * 5.4F : phase.leaving() ? 2F + (1 - i) * 2F : 21F + i * 4F, takes = phase.leaving() ? four ? 8.5F : 10F : four ? 13.3F : 17F;
            float out = slow ? phase.leaving() ? 1F - Ease.smooth(Ease.between(phase.t(), turn, turn + takes)) : Ease.smooth(Ease.between(phase.t(), turn, turn + takes))
                    : phase.leaving() ? 1F - Ease.smooth(Ease.between(phase.t(), 11F, 18F)) : keys(phase.t(), 46.6F, 0F, 49F, 1.08F, 50F, 1F);
            if (out <= (slow ? 0.004F : 0.03F)) continue;
            Vector3f[] chain = tendrils[i];
            // The simulation knows nothing of leaning and crouching: hang the root where the back really is.
            Vector3f shift = body.transformPosition(new Vector3f(kinds[i].x(), kinds[i].y(), kinds[i].z())).sub(chain[0]);
            int n = chain.length - 1;
            Vector3f[] points = new Vector3f[n + 1];
            for (int k = 0; k <= n; k++) {
                float at = Math.min(n, k * Math.min(1F, out)), part = at - (int) at;
                Vector3f p = new Vector3f(chain[(int) at]).lerp(chain[Math.min(n, (int) at + 1)], part);
                // What grips something stays where it is, however the back leans.
                points[k] = p.add(new Vector3f(shift).mul(four ? Math.max(0F, 1F - (float) k / kinds[i].segments()) : 1F - 0.35F * k / n));
            }
            // The claw comes out closed and small, and opens at the end.
            float grown = slow ? Math.min(1F, 0.25F + 1.1F * out) : Math.min(1F, 0.4F + 0.6F * out);
            if (four && extra.claws[i] >= 0F && out > 0.06F) Strands.claw(claws, points, extra.claws[i] * Ease.smooth(Ease.between(out, 0.75F, 1F)), kinds[i].thick() * Math.min(1F, 0.35F + 0.65F * out));
            strands.add(new Strand(points, kinds[i].thick() * grown, kinds[i].thick() * 0.4F * (four ? Math.min(1F, 0.5F + 0.5F * out) : 1F), SymbioteMotion.pulse(visual, 8F, calm())));
        }
    }

    static int colour(FormVisual visual) {
        return visual.genome() == null ? Genome.DEFAULT_COLOUR : visual.genome().colour();
    }

    static boolean calm() {
        return ModConfig.CLIENT_SPEC.isLoaded() && ModConfig.CLIENT.lessFlashing.getAsBoolean();
    }

    static Matrix4f matrix(ModelPart part) {
        return new Matrix4f().translation(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
    }
}
