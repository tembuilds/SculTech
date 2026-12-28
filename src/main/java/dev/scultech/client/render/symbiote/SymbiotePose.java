package dev.scultech.client.render.symbiote;

import static dev.scultech.client.render.symbiote.Phase.keys;

import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.symbiote.SymbioteShape.Owner;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** How a host stands, staggers and kneels. Angles in radians, lengths in pixels, +y down, -z front. */
final class SymbiotePose {
    /**
     * lean: trunk around the hips, forwards; roll: trunk sideways to the left; drop: everything above the feet; back: the whole body backwards;
     * head*: added to where the head looks, looking: how much of the player's own looking is left; neck: how far the head hangs forwards;
     * arms: x forwards negative, z away from the body, y inwards; own: how much of the vanilla arm and leg swing is left; legs: x backwards, z apart.
     */
    private static final class Stance {
        float lean, roll, drop, back;
        float headX, headY, headZ, looking = 1F, neck;
        float rightX, rightY, rightZ, leftX, leftY, leftZ, own = 1F;
        float legRight, legLeft, apart, walking = 1F;

        void arms(float x, float y, float z) {
            rightX = leftX = x;
            rightY = leftY = y;
            rightZ = leftZ = z;
        }

        void blend(Stance to, float w) {
            lean += (to.lean - lean) * w;
            roll += (to.roll - roll) * w;
            drop += (to.drop - drop) * w;
            back += (to.back - back) * w;
            headX += (to.headX - headX) * w;
            headY += (to.headY - headY) * w;
            headZ += (to.headZ - headZ) * w;
            looking += (to.looking - looking) * w;
            neck += (to.neck - neck) * w;
            rightX += (to.rightX - rightX) * w;
            rightY += (to.rightY - rightY) * w;
            rightZ += (to.rightZ - rightZ) * w;
            leftX += (to.leftX - leftX) * w;
            leftY += (to.leftY - leftY) * w;
            leftZ += (to.leftZ - leftZ) * w;
            own += (to.own - own) * w;
            legRight += (to.legRight - legRight) * w;
            legLeft += (to.legLeft - legLeft) * w;
            apart += (to.apart - apart) * w;
            walking += (to.walking - walking) * w;
        }
    }

    /**
     * Called for each arm that has our pose, after vanilla swung arms and legs.
     *
     * @param whole true for exactly one of the calls: moves trunk, head and legs as well
     */
    static void apply(HumanoidModel<?> model, AvatarRenderState state, FormVisual visual, HumanoidArm side, boolean whole) {
        Stance s = stance(state, visual);
        if (s == null) return;
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        float mirror = right ? 1F : -1F;
        arm.xRot = arm.xRot * s.own + (right ? s.rightX : s.leftX);
        arm.yRot = arm.yRot * s.own - mirror * (right ? s.rightY : s.leftY);
        arm.zRot = arm.zRot * s.own + mirror * (right ? s.rightZ : s.leftZ);
        if (!whole) return;

        // The trunk turns around the hips, 12 below the neck.
        float cos = Mth.cos(s.roll), sin = Mth.sin(s.roll), tall = Mth.cos(s.lean), forth = Mth.sin(s.lean), aside = 12F * tall * sin;
        float neckY = 12F - 12F * tall * cos + s.drop, neckZ = -12F * forth + s.back;
        model.body.xRot += s.lean;
        model.body.zRot += s.roll;
        model.body.x += aside;
        model.body.y += neckY;
        model.body.z += neckZ;
        for (ModelPart shoulder : new ModelPart[] {model.rightArm, model.leftArm}) {
            float x = shoulder.x, y = shoulder.y;
            shoulder.x = aside + x * cos - y * tall * sin;
            shoulder.y = neckY + x * sin + y * tall * cos;
            shoulder.z += neckZ + y * forth;
        }
        model.head.xRot = model.head.xRot * s.looking + s.headX;
        model.head.yRot = model.head.yRot * s.looking + s.headY;
        model.head.zRot += s.headZ;
        model.head.x += aside;
        model.head.y += neckY + s.neck * 0.55F;
        model.head.z += neckZ - s.neck;
        for (int i = 0; i < 2; i++) {
            ModelPart leg = i == 0 ? model.rightLeg : model.leftLeg;
            leg.xRot = leg.xRot * s.walking + (i == 0 ? s.legRight : s.legLeft);
            leg.zRot += (i == 0 ? 1F : -1F) * s.apart;
            leg.y += s.drop;
            leg.z += s.back;
        }
    }

    private static Stance stance(AvatarRenderState state, FormVisual visual) {
        if (state.swimAmount > 0F || state.isFallFlying || state.isPassenger || state.bedOrientation != null) return null;
        Phase phase = Phase.of(visual);
        if (phase.settled()) {
            if (state.isCrouching) return null; // vanilla's own crouch is low enough
            return rest(phase.strain(), visual, state.walkAnimationSpeed);
        }
        float f = visual.frame();
        if (visual.sceneType() == null) return null;
        Stance scene = switch (visual.sceneType()) {
            case SYMBIOTE_MANIFEST -> manifest(f, false);
            case SYMBIOTE_FIRST_BOND -> f < 30F ? struggle(f) : manifest(f - 30F, true);
            case SYMBIOTE_RETRACT -> retract(f);
            case REFUSE_SUIT -> refuse(f);
            case SEVERANCE -> kneel(f, visual.age());
            default -> null;
        };
        if (scene == null) return null;
        Stance rest = phase.strain() == null ? new Stance() : rest(phase.strain(), visual, state.walkAnimationSpeed);
        float fromRest = switch (visual.sceneType()) {
            case SYMBIOTE_MANIFEST -> Ease.smooth(Ease.between(f, 48.6F, 50F));
            case SYMBIOTE_FIRST_BOND -> Ease.smooth(Ease.between(f, 78.6F, 80F));
            case SYMBIOTE_RETRACT, SEVERANCE -> 1F - Ease.smooth(Ease.between(f, 0F, 4F));
            default -> 0F;
        };
        scene.blend(rest, fromRest);
        return scene;
    }

    /** Settled. It never stands straight and never quite still. */
    private static Stance rest(Owner strain, FormVisual visual, float walk) {
        Stance s = new Stance();
        float age = visual.age(), breath = Mth.sin(age * 0.08F), shift = Mth.sin(age * 0.031F);
        walk = Math.min(1F, walk);
        if (strain == Owner.REAVER) {
            s.lean = 0.36F + 0.018F * breath + 0.1F * walk;
            s.roll = -0.05F + 0.012F * shift; // the heavy arm pulls
            s.neck = 3.2F;
            s.headX = 0.02F * breath;
            s.rightX = 0.08F + 0.02F * breath;
            s.rightZ = 0.2F + 0.02F * breath;
            s.leftX = -0.05F;
            s.leftZ = 0.16F - 0.02F * breath;
            s.own = 0.85F;
            s.apart = 0.07F;
        } else if (strain == Owner.HOWLER) {
            // Chest first. Drawing breath it leans back, then throws itself into the blast.
            float open = Ease.smooth(visual.open());
            s.lean = 0.14F + 0.022F * breath + 0.16F * walk - 0.26F * open;
            s.roll = 0.012F * shift;
            s.neck = 1.6F - 1.2F * open;
            s.headX = 0.02F * breath - 0.34F * open;
            s.rightX = s.leftX = 0.05F + 0.35F * open;
            s.rightZ = s.leftZ = 0.2F + 0.02F * breath + 0.55F * open;
            s.own = 0.9F - 0.6F * open;
            s.apart = 0.06F + 0.06F * open;
        } else if (strain == Owner.BROOD) {
            // Bent under what it carries, and further down when it lets something out.
            float open = Ease.smooth(visual.open());
            s.lean = 0.5F + 0.02F * breath + 0.1F * walk + 0.28F * open;
            s.roll = 0.03F * shift;
            s.neck = 2.8F;
            s.headZ = 0.04F * Mth.sin(age * 0.019F);
            s.headX = -0.3F * open;
            s.rightX = 0.1F + 0.03F * breath - 0.9F * open;
            s.leftX = 0.04F - 0.03F * breath - 0.9F * open;
            s.rightZ = s.leftZ = 0.18F + 0.02F * breath;
            s.own = 0.85F - 0.6F * open;
            s.drop = 0.8F * open;
            s.apart = 0.09F;
        } else if (strain == Owner.GRAPPLER) {
            // Stands easy: others carry the weight. The arms hang a little away from the body, ready to work.
            s.lean = 0.2F + 0.02F * breath + 0.12F * walk;
            s.roll = 0.02F * shift;
            s.neck = 2F;
            s.headZ = 0.03F * Mth.sin(age * 0.021F);
            s.rightX = 0.02F + 0.02F * breath;
            s.leftX = 0.02F - 0.02F * breath;
            s.rightZ = s.leftZ = 0.14F + 0.02F * breath;
            s.own = 0.95F;
            s.apart = 0.07F;
        } else {
            s.lean = 0.48F + 0.015F * breath + 0.22F * walk;
            s.roll = 0.02F * shift;
            s.neck = 3.2F;
            s.headZ = 0.05F * Mth.sin(age * 0.023F + 1F);
            s.rightX = -0.1F + 0.03F * breath + 0.5F * walk;
            s.leftX = -0.02F - 0.03F * breath + 0.5F * walk;
            s.rightY = s.leftY = 0.12F;
            s.rightZ = s.leftZ = 0.12F + 0.02F * breath;
            s.apart = 0.04F;
        }
        return s;
    }

    private static Stance manifest(float t, boolean bond) {
        Stance s = new Stance();
        float from = bond ? 1F : 0F;
        s.lean = keys(t, 0, 0.42F * from, 5, 0.52F, 14, 0.34F, 22, -0.24F, 28, 0.16F, 34, 0.02F, 41, -0.34F, 43.6F, -0.4F, 44.8F, 0.56F, 47, 0.4F, 50, 0.3F);
        s.headX = keys(t, 0, 0.5F * from, 5, 0.6F, 14, 0.5F, 21, -0.45F, 25, 0.42F, 33, 0.3F, 41, -0.72F, 43.6F, -0.78F, 44.8F, 0.32F, 47, 0.05F, 50, 0F);
        s.looking = keys(t, 0, 1F - from, 4, 0F, 44, 0F, 49, 1F);
        // Hands to the chest, out in front to stare at them, flung back while the face closes, then loose.
        s.arms(keys(t, 0, -1.15F * from, 4, -1.25F, 13, -1.1F, 18, -1.0F, 28, -1.15F, 33, 0.35F, 43.6F, 0.65F, 45, -0.35F, 50, 0F),
                keys(t, 0, 0.6F * from, 4, 0.66F, 13, 0.6F, 18, 0.05F, 28, -0.05F, 45, 0F),
                keys(t, 0, 0F, 13, 0F, 18, 0.22F, 28, 0.3F, 33, 0.5F, 43.6F, 0.75F, 45, 0.6F, 50, 0.16F));
        s.own = keys(t, 0, 1F - from, 4, 0F, 46, 0F, 50, 0.9F);
        s.walking = 0.6F;
        s.apart = keys(t, 0, 0F, 24, 0.05F, 33, 0.13F, 50, 0.06F);
        s.drop = keys(t, 0, 0F, 5, 0.6F, 22, 0F, 44, -0.2F, 44.9F, 0.8F, 50, 0F);
        s.neck = keys(t, 0, 0F, 43, 0F, 45, 2F);
        // Surges in the chest, then one jolt for every ridge of the spine, then the shudder.
        for (float surge : new float[] {8F, 10.5F, 13F}) s.lean += 0.1F * bump(t, surge, 1.6F);
        if (t > 13.8F && t < 23F) {
            float jolt = (float) Math.exp(-(t - Mth.floor(t)) * 3F);
            s.lean -= 0.075F * jolt;
            s.roll += (Mth.floor(t) % 2 == 0 ? 0.06F : -0.06F) * jolt;
            s.headZ += (Mth.floor(t) % 3 - 1) * 0.12F * jolt;
        }
        for (float lace : new float[] {35F, 38F, 41F}) {
            float pull = (lace == 38F ? -1F : 1F) * bump(t, lace + 0.8F, 1.6F);
            s.headY -= 0.28F * pull;
            s.headZ += 0.14F * pull;
        }
        shake(s, t, 0.11F * keys(t, 47.4F, 0F, 48.2F, 1F, 50, 0F));
        return s;
    }

    /** First bond: it hits at 10, bites at 12, 17, 22 and 27. */
    private static Stance struggle(float t) {
        Stance s = new Stance();
        s.lean = keys(t, 0, 0F, 6, -0.12F, 9.8F, -0.2F, 11.6F, -0.62F, 15, 0.1F, 20, -0.1F, 25, 0.3F, 30, 0.42F);
        s.back = keys(t, 0, 0F, 9.9F, 0.4F, 11.8F, 4.5F, 16, 3F, 30, 0F);
        s.drop = keys(t, 0, 0F, 10, 0F, 12, 0.7F, 30, 0F);
        s.headX = keys(t, 0, 0F, 9.8F, -0.1F, 11.6F, 0.5F, 13.5F, -0.4F, 20, 0.35F, 30, 0.5F);
        s.looking = keys(t, 0, 1F, 6, 0.4F, 11, 0F);
        s.arms(keys(t, 0, 0F, 5, -0.5F, 9.8F, -1.5F, 11.8F, -0.5F, 15, -1.3F, 30, -1.15F),
                keys(t, 0, 0F, 9.8F, 0.35F, 11.8F, -0.1F, 15, 0.72F, 30, 0.6F),
                keys(t, 0, 0F, 9.8F, 0.1F, 11.8F, 1.15F, 15, 0.05F, 30, 0F));
        s.own = keys(t, 0, 1F, 5, 0F);
        s.walking = keys(t, 0, 1F, 10, 0.4F);
        s.legLeft = keys(t, 9.9F, 0F, 11.8F, 0.42F, 17, 0.2F, 30, 0F);
        s.legRight = keys(t, 9.9F, 0F, 11.8F, -0.3F, 17, -0.1F, 30, 0F);
        int n = 0;
        for (float bite : new float[] {12F, 17F, 22F, 27F}) {
            float b = bump(t, bite + 0.9F, 1.8F) * (n % 2 == 0 ? 1F : -1F);
            s.lean += 0.22F * Math.abs(b);
            s.roll += 0.17F * b;
            s.headZ -= 0.3F * b;
            s.headY += 0.3F * b;
            // One hand tears at it, the other loses its grip.
            if (n % 2 == 0) s.rightX -= 0.5F * b;
            else s.leftX += 0.5F * b;
            n++;
        }
        shake(s, t, t > 11F ? 0.025F : 0F);
        return s;
    }

    private static Stance retract(float t) {
        Stance s = new Stance();
        s.lean = keys(t, 0, 0.3F, 4, 0.36F, 9, -0.12F, 15, 0.1F, 17.5F, -0.2F, 21, 0F);
        s.headX = keys(t, 0, 0F, 4, 0.5F, 9, -0.5F, 14, 0.25F, 18, 0F, 24, 0F);
        s.headY = keys(t, 17, 0F, 20, -0.75F, 22, -0.75F, 24, 0F); // to the wisp on the left shoulder
        s.headZ = keys(t, 17, 0F, 20, -0.12F, 24, 0F);
        s.looking = keys(t, 0, 1F, 3, 0.2F, 20, 0.2F, 24, 1F);
        s.neck = keys(t, 0, 2F, 6, 0F);
        s.arms(keys(t, 0, 0F, 9, 0.1F, 24, 0F), 0F, keys(t, 0, 0.16F, 9, 0.4F, 16, 0.18F, 24, 0F));
        s.own = keys(t, 0, 0.6F, 4, 0.2F, 24, 1F);
        s.walking = 0.6F + 0.4F * Ease.between(t, 16F, 24F);
        s.apart = keys(t, 0, 0.06F, 20, 0F);
        shake(s, t, 0.03F * keys(t, 13, 0F, 16, 1F, 20, 0F));
        return s;
    }

    /** Looks down at a leg that has its own opinion. */
    private static Stance refuse(float t) {
        Stance s = new Stance();
        float w = Ease.smooth(Math.min(t / 6F, (30F - t) / 4F));
        float slap = bump(t, 24.4F, 2.2F);
        s.looking = 1F - 0.8F * w;
        s.headX = keys(t, 8, 0F, 15, 0.55F, 20, 0.62F, 24.6F, 0.2F, 30, 0F);
        s.headY = keys(t, 8, 0F, 15, -0.5F, 24, -0.55F, 30, 0F);
        s.lean = keys(t, 10, 0F, 19.5F, 0.12F, 21, -0.08F, 24.5F, -0.16F, 30, 0F);
        s.roll = keys(t, 18, 0F, 21, -0.12F, 24.6F, -0.2F, 30, 0F);
        s.arms(keys(t, 0, 0F, 19, -0.15F, 21, -0.5F, 30, 0F), 0F, keys(t, 0, 0F, 6, 0.3F, 19, 0.35F, 21.5F, 0.95F, 25, 0.9F, 30, 0F));
        s.own = 1F - w;
        s.walking = 1F - w;
        s.apart = 0.1F * w;
        s.legLeft = -0.16F * slap - keys(t, 19, 0F, 21, 0.1F, 30, 0F);
        shake(s, t, 0.035F * keys(t, 14, 0F, 20, 1F, 26, 0.4F, 30, 0F));
        return s;
    }

    /** Severance: on both knees until it has let go. */
    private static Stance kneel(float t, float age) {
        Stance s = new Stance();
        float down = keys(t, 0, 0F, 9, 1F, 88, 1F, 99, 0F);
        s.drop = 9.4F * down;
        s.legLeft = 1.36F * down;
        s.legRight = 1.3F * down;
        s.apart = 0.1F * down;
        s.walking = 1F - down;
        s.own = 1F - down;
        s.looking = 1F - down;
        s.lean = keys(t, 0, 0F, 10, 0.34F, 38, 0.42F, 46, -0.12F, 74, -0.2F, 80, -0.05F, 84, 0.5F, 90, 0.4F, 100, 0F);
        s.headX = keys(t, 0, 0F, 10, 0.45F, 38, 0.55F, 46, -0.4F, 74, -0.55F, 80, 0F, 85, 0.6F, 92, 0.1F, 100, 0F);
        s.arms(keys(t, 0, 0F, 10, -0.75F, 38, -0.6F, 46, 0.1F, 76, 0.3F, 84, -0.5F, 100, 0F),
                keys(t, 0, 0F, 10, 0.3F, 38, 0.35F, 46, 0F),
                keys(t, 0, 0F, 10, 0.1F, 38, 0.05F, 46, 0.5F, 76, 0.7F, 84, 0.1F, 100, 0F));
        s.lean += 0.05F * down * Mth.sin(age * 0.2F);
        shake(s, t, 0.03F * keys(t, 34, 0F, 44, 1F, 76, 1F, 81, 0F));
        return s;
    }

    private static void shake(Stance s, float t, float strength) {
        s.lean += strength * Mth.sin(t * 5.1F);
        s.roll += strength * 0.8F * Mth.sin(t * 6.3F + 1F);
        s.headZ += strength * 1.4F * Mth.sin(t * 7.2F);
        s.rightZ += strength * 1.2F * Mth.sin(t * 6.7F + 2F);
        s.leftZ += strength * 1.2F * Mth.sin(t * 5.9F);
    }

    /** One rounded pulse, highest in the middle. */
    static float bump(float t, float middle, float half) {
        float x = Math.abs(t - middle) / half;
        return x >= 1F ? 0F : 0.5F + 0.5F * Mth.cos(x * Mth.PI);
    }

    private SymbiotePose() {}
}
