package dev.scultech.client.gantry;

import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.RivetMotion.Gripper;
import dev.scultech.client.render.rivet.WeldMotion;
import dev.scultech.form.SceneType;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * What one arm does when, including nothing: then it watches the nearest person and looks away when they look back. Lives on the client,
 * remembers a little from frame to frame.
 */
final class ArmMind {
    private static final double SIGHT = 9;
    /** Ticks to glide from one occupation to the next. */
    private static final float CHANGE = 9F;

    private @Nullable Object occupation;
    private @Nullable Gripper last, before;
    private double changed, time;
    private final Quaternionf gaze = new Quaternionf();
    private int watched = -1; // an entity id: a player would keep a world that was left in memory
    private double noticed = -100, shyUntil;
    private float shy;

    /** @param toWorld from the choreography's pixels to the world, relative to origin */
    Gripper update(GantryStage stage, boolean leftArm, double now, List<? extends Player> people, Vec3 origin, Matrix4f toWorld) {
        float passed = (float) Math.clamp(now - time, 0, 5);
        boolean longAgo = last == null || now - time > 40 || now < time;
        time = now;
        Object current = stage.scene() != null ? stage.scene() : stage.section() > 0 ? "weld" : "idle";
        if (!current.equals(occupation)) {
            before = longAgo ? null : last;
            changed = now;
            occupation = current;
        }
        Gripper wanted = idle(leftArm, now, longAgo ? 1000F : passed, people, stage.flying() ? stage.player() : null, origin, toWorld);
        if (stage.scene() == SceneType.RIVET_DRESS || stage.scene() == SceneType.RIVET_UNDRESS || stage.scene() == SceneType.REFUSE_SUIT) {
            wanted = RivetMotion.gripper(stage.scene(), stage.frame(), leftArm);
        } else if (stage.section() > 0) {
            wanted = WeldMotion.gripper(stage.look(), stage.section(), stage.weldFrame(), leftArm);
        }
        float t = (float) (now - changed) / CHANGE;
        if (before != null && t < 1F) wanted = before.blend(wanted, Ease.smooth(t));
        return last = wanted;
    }

    /** @param flying whoever the parts of this pad fly to or from right now: nothing is more interesting */
    private Gripper idle(boolean leftArm, double now, float passed, List<? extends Player> people, @Nullable Player flying, Vec3 origin, Matrix4f toWorld) {
        float side = leftArm ? 1F : -1F, slow = (float) (now % 100_000) + (leftArm ? 0F : 37F);
        Vector3f wrist = RivetMotion.rest(leftArm).add(2F * side, -5F + (float) Math.sin(slow * 0.045F) * 0.8F, 3F + (float) Math.sin(slow * 0.031F) * 0.6F);

        Vec3 eye = origin.add(new Vec3(toWorld.transformPosition(new Vector3f(wrist))));
        Player nearest = null;
        double best = SIGHT * SIGHT;
        if (flying != null) nearest = flying;
        else for (Player person : people) {
            double distance = person.getEyePosition().distanceToSqr(eye);
            if (!person.isSpectator() && person.isAlive() && distance < best) {
                best = distance;
                nearest = person;
            }
        }
        int id = nearest == null ? -1 : nearest.getId();
        if (id != watched) {
            watched = id;
            if (nearest != null) noticed = now;
        }

        Vector3f way;
        if (nearest == null) { // looks around, bored
            way = new Vector3f(-side * 0.35F + 0.5F * (float) Math.sin(slow * 0.021F), 0.6F + 0.2F * (float) Math.sin(slow * 0.013F), -0.8F);
        } else {
            Vec3 to = nearest.getEyePosition().subtract(eye).normalize();
            // Caught: they look straight at it.
            if (nearest.getViewVector(1F).dot(to.scale(-1)) > 0.975 && flying == null && now - noticed > 25 && now > shyUntil + 60) shyUntil = now + 45 + nearest.getRandom().nextInt(30);
            way = toWorld.invert(new Matrix4f()).transformDirection(to.toVector3f()).normalize();
            float target = flying == null && now < shyUntil ? 1F : 0F;
            shy += (target - shy) * (1F - (float) Math.exp(-passed * 0.35F));
            // Up and outwards, whistling. With a short peek back in the middle.
            float peek = shy * (0.8F + 0.2F * (float) Math.sin(slow * 0.22F));
            way.lerp(new Vector3f(side * 0.75F, -0.55F, -0.35F), peek).normalize();
        }
        gaze.slerp(RivetMotion.pointing(way), 1F - (float) Math.exp(-passed * 0.16F));

        // Two quick snaps of the jaws for a new face, else a slow breath.
        float greeting = (float) (now - noticed), open = 0.3F + 0.08F * (float) Math.sin(slow * 0.06F);
        if (greeting > 6F && greeting < 20F) open = Math.abs((float) Math.cos((greeting - 6F) / 14F * Math.PI * 2F));
        if (flying != null) open = 1F; // they have just let go, or are about to take it back
        Vector3f at = new Vector3f(0F, 7F, 0F).rotate(gaze).add(wrist);
        return new Gripper(at, new Quaternionf(gaze), 1.5F, open, false, 0F);
    }
}
