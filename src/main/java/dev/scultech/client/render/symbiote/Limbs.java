package dev.scultech.client.render.symbiote;

import dev.scultech.ability.Tentacles;
import dev.scultech.ability.Tentacles.Grip;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * What each of the four tentacles of a Grappler is doing, for every player in sight. While it has nothing to do it is one of the {@link Tendrils};
 * with a task its tip goes to a place in the world, and the rest follows in a curve. Upper left, upper right, lower left, lower right.
 */
public final class Limbs {
    public enum Task { IDLE, GRIP, HOLD, STRIKE, SLAM, BLOCK }

    /** One creature in its grip. @param side 0 left, 1 right. ends, told: game time */
    public record Hold(int entity, int side, long ends, int ticks, long told) {}

    /** @param line from the back to the tip, in the world. @param open how far the claw stands open, below 0 = it is wound around something */
    public record Seen(Vec3[] line, float open, Task task, boolean upper, boolean left) {}

    private static final int FORGET = 45, STRIKE = 7, SLAM = 9, WORK = 8, BETWEEN = 3;
    private static final int COIL = 14;
    /** Walking on them: ticks between two steps, blocks one may stay behind, and ticks it looks ahead. */
    private static final int STEP = 2;
    private static final double STRETCH = 1.6, LEAD = 5;

    private static final class Limb {
        final boolean left, upper;
        Task task = Task.IDLE;
        /** Where the tip is, and one tick before. */
        Vec3 tip = Vec3.ZERO, tipBefore = Vec3.ZERO;
        /** Away from what it touches. */
        Vec3 normal = new Vec3(0, 1, 0);
        /** The same, eased, so that the curve does not jump when it changes from the ground to a wall. */
        Vec3 bent = normal, bentBefore = normal;
        /** A step from one hold to the next: from where, and how many ticks it takes. */
        Vec3 from = Vec3.ZERO;
        int time = 1;
        /** 0 hangs loose .. 1 stretched out to its task. */
        float busy, busyBefore, open = 0.4F, openBefore = 0.4F;
        @Nullable Grip grip;
        boolean touched;
        Vec3 aim = Vec3.ZERO;
        long since;
        int entity = -1;

        Limb(int i) {
            left = i % 2 == 0;
            upper = i < 2;
        }

        void start(Task next, long now) {
            task = next;
            since = now;
            touched = false;
        }
    }

    private static final class Body {
        final Limb[] limbs = {new Limb(0), new Limb(1), new Limb(2), new Limb(3)};
        final List<Hold> holds = new ArrayList<>();
        int grip;
        float hang, hangBefore;
        long regripped, worked;
        /** How high the last step was. */
        double ground;
        int next;
        @Nullable Vec3 position;
    }

    private static final Map<UUID, Body> BODIES = new HashMap<>();

    private static Body body(Player player) {
        return BODIES.computeIfAbsent(player.getUUID(), id -> new Body());
    }

    public static void clear() {
        BODIES.clear();
    }

    // ---- what they are told

    /** @param how 0 no, 1 climbing, 2 hanging still, 3 walking on them */
    public static void grip(Player player, int how) {
        body(player).grip = how;
    }

    public static void hold(Player player, int entity, int side, int left, int ticks) {
        Body body = body(player);
        long now = player.level().getGameTime();
        body.holds.removeIf(hold -> hold.entity == entity || hold.side == side);
        body.holds.add(new Hold(entity, side, now + left, ticks, now));
    }

    public static void letGo(Player player, int entity) {
        body(player).holds.removeIf(hold -> hold.entity == entity);
    }

    /** The next free upper one shoots out. */
    public static void strike(Player player, Vec3 at) {
        Body body = body(player);
        Limb limb = body.limbs[body.next ^= 1];
        // The one that has only just let go is the one that throws.
        for (int i = 0; i < 2; i++) if (body.limbs[i].task == Task.HOLD && held(body, body.limbs[i]) == null) (limb = body.limbs[i]).task = Task.IDLE;
        if (limb.task == Task.HOLD || limb.task == Task.STRIKE) limb = body.limbs[body.next ^= 1];
        if (limb.task == Task.HOLD) return;
        limb.aim = at;
        limb.normal = player.getEyePosition().subtract(at).normalize();
        limb.start(Task.STRIKE, player.level().getGameTime());
    }

    /** Both upper ones come down there. */
    public static void slam(Player player, Vec3 at) {
        Vec3 right = Vec3.directionFromRotation(0F, player.yBodyRot + 90F);
        for (int i = 0; i < 2; i++) {
            Limb limb = body(player).limbs[i];
            if (limb.task == Task.HOLD) continue;
            limb.aim = at.add(right.scale(i == 0 ? -0.5 : 0.5));
            limb.normal = new Vec3(0, 1, 0);
            limb.start(Task.SLAM, player.level().getGameTime());
        }
    }

    // ---- what others ask

    /** What this player holds, the left one first. */
    public static List<Hold> holds(Player player) {
        Body body = BODIES.get(player.getUUID());
        return body == null ? List.of() : List.copyOf(body.holds);
    }

    /** By anybody in sight. */
    public static boolean held(Entity entity) {
        for (Body body : BODIES.values()) for (Hold hold : body.holds) if (hold.entity == entity.getId()) return true;
        return false;
    }

    public static Task task(Player player, int limb) {
        Body body = BODIES.get(player.getUUID());
        return body == null ? Task.IDLE : body.limbs[limb].task;
    }

    public static boolean hangs(Player player) {
        Body body = BODIES.get(player.getUUID());
        return body != null && body.grip != 0;
    }

    /** As they were told: 0 no, 1 climbing, 2 hanging still, 3 walking on them. */
    public static int grip(Player player) {
        Body body = BODIES.get(player.getUUID());
        return body == null ? 0 : body.grip;
    }

    /** 0..1, eased. */
    public static float hang(Player player, float partial) {
        Body body = BODIES.get(player.getUUID());
        return body == null ? 0F : Mth.lerp(partial, body.hangBefore, body.hang);
    }

    // ---- every tick

    static void tick(Player player) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Body body = body(player);
        long now = level.getGameTime();
        body.holds.removeIf(hold -> now - hold.told > FORGET || !(level.getEntity(hold.entity) instanceof LivingEntity));
        body.holds.sort(java.util.Comparator.comparingInt(Hold::side));
        body.hangBefore = body.hang;
        body.hang += ((body.grip != 0 ? 1F : 0F) - body.hang) * 0.25F;
        Vec3[] idle = Tendrils.tips(player);
        boolean fresh = body.position == null || body.position.distanceToSqr(player.position()) > 64;
        body.position = player.position();
        if (!stride(body)) body.ground = player.getY();

        work(player, body, now);
        grips(player, body, now);
        for (int i = 0; i < 4; i++) {
            Limb limb = body.limbs[i];
            Hold hold = held(body, limb);
            if (hold != null && limb.task != Task.HOLD) {
                limb.start(Task.HOLD, now);
                limb.entity = hold.entity;
            } else if (hold == null && limb.task == Task.HOLD) {
                limb.start(Task.IDLE, now);
            } else if (hold != null) {
                limb.entity = hold.entity;
            }
            step(player, level, limb, idle == null ? player.position().add(0, 1, 0) : idle[i], now, fresh);
        }
    }

    /** The upper ones hold; something wide takes the lower one of that side as well. */
    private static @Nullable Hold held(Body body, Limb limb) {
        for (Hold hold : body.holds) {
            if (hold.side == 0 != limb.left) continue;
            if (limb.upper) return hold;
            Entity entity = Minecraft.getInstance().level.getEntity(hold.entity);
            return entity != null && entity.getBbWidth() > 0.95F && body.grip == 0 ? hold : null;
        }
        return null;
    }

    /** Whoever swings an arm at a block that is farther away than arms are does it with a tentacle. */
    private static void work(Player player, Body body, long now) {
        if (player.isSwinging() && player.pick(player.blockInteractionRange(), 1F, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getLocation().distanceToSqr(player.getEyePosition()) > 3 * 3) {
            Limb limb = null;
            for (Limb one : body.limbs) if (one.task == Task.BLOCK) limb = one;
            for (int i : new int[] {1, 0, 3, 2}) if (limb == null && (body.limbs[i].task == Task.IDLE || body.limbs[i].task == Task.GRIP)) limb = body.limbs[i];
            if (limb == null) return;
            if (limb.task != Task.BLOCK) limb.start(Task.BLOCK, now);
            limb.normal = Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i());
            // Beside the spot, so that they see what they are doing.
            Vec3 aside = Vec3.directionFromRotation(0F, player.getYRot() + (limb.left ? -90F : 90F)).add(0, limb.upper ? 0.5 : -0.5, 0);
            limb.aim = hit.getLocation().add(aside.subtract(limb.normal.scale(aside.dot(limb.normal))).scale(0.3));
            body.worked = now;
        }
    }

    /** One lets go and reaches for the next hold at a time, so the others always carry. */
    private static void grips(Player player, Body body, long now) {
        double range = Tentacles.gripRange(player) + 0.6;
        Vec3 middle = player.getBoundingBox().getCenter(), speed = player.position().subtract(player.xo, player.yo, player.zo);
        Limb worst = null;
        double most = 0;
        for (Limb limb : body.limbs) {
            if (body.grip == 0) {
                if (limb.task == Task.GRIP) limb.start(Task.IDLE, now);
                limb.grip = null;
                continue;
            }
            if (limb.task != Task.GRIP && limb.task != Task.IDLE) continue;
            // Stretched, left behind, or holding on to nothing.
            double need = limb.grip == null ? 10 : gone(player, limb.grip) ? 8 : stride(body) ? limb.grip.at().distanceTo(foothold(player, limb, speed.scale(LEAD))) / STRETCH
                    : limb.grip.at().distanceTo(middle.add(speed.scale(5))) / (range * (speed.lengthSqr() > 0.01 ? 0.72 : 1)); // nobody climbs with both arms trailing
            if (need > 0.95 && need > most) {
                most = need;
                worst = limb;
            }
        }
        if (worst == null || now - body.regripped < (stride(body) ? STEP : BETWEEN)) return;
        body.regripped = now;
        Grip found = stride(body) ? stand(player, foothold(player, worst, speed.scale(LEAD)), middle) : null;
        if (found == null) found = search(player, body, worst, middle.add(speed.scale(5)), range);
        worst.grip = found;
        if (found == null) {
            if (worst.task == Task.GRIP) worst.start(Task.IDLE, now);
            return;
        }
        worst.start(Task.GRIP, now);
        worst.from = worst.tip;
        worst.aim = found.at();
        worst.time = (int) Math.clamp(Math.round(2 + worst.from.distanceTo(worst.aim) * 0.8), 3, 7);
        worst.normal = Vec3.atLowerCornerOf(found.face().getUnitVec3i());
    }

    private static boolean stride(Body body) {
        return body.grip == dev.scultech.ability.Grapple.STRIDE;
    }

    /** Where it would like to stand: out to its side, the upper ones ahead and the lower ones behind. */
    private static Vec3 foothold(Player player, Limb limb, Vec3 ahead) {
        Vec3 right = Vec3.directionFromRotation(0F, player.yBodyRot + 90F), front = Vec3.directionFromRotation(0F, player.yBodyRot);
        return player.position().add(ahead.x, 0, ahead.z).add(right.scale(limb.left ? -1.45 : 1.45)).add(front.scale(limb.upper ? 1.15 : -0.95)).with(net.minecraft.core.Direction.Axis.Y, body(player).ground);
    }

    /** Down to the ground there, or against what stands in between. */
    private static @Nullable Grip stand(Player player, Vec3 spot, Vec3 middle) {
        Vec3 top = new Vec3(spot.x, middle.y + 0.2, spot.z);
        Grip wall = Tentacles.touch(player, middle, top);
        if (wall != null) return wall;
        Grip floor = Tentacles.touch(player, top, top.subtract(0, Tentacles.gripRange(player) + 1.4, 0));
        if (floor != null) body(player).ground = floor.at().y;
        return floor;
    }

    private static boolean gone(Player player, Grip grip) {
        return player.level().getBlockState(grip.block()).getCollisionShape(player.level(), grip.block()).isEmpty();
    }

    private static @Nullable Grip search(Player player, Body body, Limb limb, Vec3 from, double range) {
        Vec3 right = Vec3.directionFromRotation(0F, player.yBodyRot + 90F);
        Vec3 own = right.scale(limb.left ? -0.8 : 0.8).add(0, limb.upper ? 0.7 : -0.6, 0), middle = from;
        // Not all from the same point, or close to a wall they would all end up in the same place.
        BlockHitResult side = player.level().clip(new ClipContext(from, from.add(own.scale(1.2)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        from = from.lerp(side.getLocation(), side.getType() == HitResult.Type.MISS ? 1 : 0.8);
        Grip best = null;
        double score = -1.0E9;
        Vec3 along = player.position().subtract(player.xo, player.yo, player.zo).normalize();
        for (Vec3 way : Tentacles.WAYS) {
            Grip grip = Tentacles.grip(player, from, way.yRot(-player.yBodyRot * Mth.DEG_TO_RAD), range - 0.3);
            if (grip == null || grip.at().distanceTo(middle) > range) continue;
            Vec3 to = grip.at().subtract(middle);
            double points = to.normalize().dot(own) * 1.4 + to.normalize().dot(along) * 0.9 - Math.abs(to.length() - 1.7) * 0.5;
            for (Limb other : body.limbs) if (other != limb && other.grip != null) points -= Math.max(0, 1.2 - other.grip.at().distanceTo(grip.at()));
            if (points > score) {
                score = points;
                best = grip;
            }
        }
        return best;
    }

    private static void step(Player player, ClientLevel level, Limb limb, Vec3 loose, long now, boolean fresh) {
        long age = now - limb.since;
        limb.tipBefore = limb.tip;
        limb.busyBefore = limb.busy;
        limb.openBefore = limb.open;
        limb.bentBefore = limb.bent;
        Vec3 goal = loose;
        double ease = 0.4;
        float open = 0.4F;
        switch (limb.task) {
            case GRIP -> {
                // A step: off the old hold, in a bow, and down on the new one. Closes on the way and opens to take hold.
                float part = Math.min(1F, (age + 1F) / limb.time), way = part * part * (3F - 2F * part);
                double far = limb.from.distanceTo(limb.aim);
                goal = limb.from.lerp(limb.aim, way).add(limb.normal.scale(Mth.sin(Mth.PI * part) * Math.min(0.75, far * 0.24)));
                ease = 1;
                open = part < 0.6F ? 0.2F : 1F;
                if (!limb.touched && part >= 1F) {
                    limb.touched = true;
                    touch(level, player, limb);
                }
            }
            case HOLD -> {
                Entity entity = level.getEntity(limb.entity);
                if (entity != null) goal = entity.getBoundingBox().getCenter();
                ease = age < 4 ? 0.5 : 1;
                open = 0F;
            }
            case STRIKE -> {
                // Draws back, shoots out, hits, swings back.
                goal = age < 1 ? loose.add(0, 0.7, 0) : age < 4 ? limb.aim : loose;
                ease = age < 4 ? 0.85 : 0.35;
                open = age < 2 ? 1F : 0F;
                if (age >= STRIKE) limb.start(Task.IDLE, now);
            }
            case SLAM -> {
                goal = age < 1 ? player.getEyePosition().add(limb.aim.subtract(player.getEyePosition()).multiply(0.4, 0, 0.4)).add(0, 2, 0) : age < 6 ? limb.aim : loose;
                ease = age < 6 ? 0.8 : 0.35;
                open = 0F;
                if (age >= SLAM) limb.start(Task.IDLE, now);
            }
            case BLOCK -> {
                goal = limb.aim.add(limb.normal.scale(0.12 * Math.max(0, Mth.sin(now * 1.3F))));
                open = 0.7F + 0.3F * Mth.sin(now * 1.3F);
                if (now - body(player).worked > WORK) limb.start(Task.IDLE, now);
            }
            default -> {}
        }
        boolean away = limb.task != Task.IDLE && !(limb.task == Task.STRIKE && age >= 5) && !(limb.task == Task.SLAM && age >= 7);
        limb.busy += ((away ? 1F : 0F) - limb.busy) * (away ? 0.55F : 0.22F);
        limb.open += (open - limb.open) * 0.5F;
        limb.bent = limb.bent.lerp(limb.normal, limb.task == Task.STRIKE || limb.task == Task.SLAM ? 1 : 0.35);
        limb.tip = fresh || limb.task == Task.IDLE && limb.busy < 0.05F ? loose : limb.tip.add(goal.subtract(limb.tip).scale(ease));
        if (!fresh) return;
        limb.tipBefore = limb.tip;
        limb.grip = null; // it is somewhere else now, and so are its holds
    }

    private static void touch(ClientLevel level, Player player, Limb limb) {
        level.playLocalSound(limb.aim.x, limb.aim.y, limb.aim.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, stride(body(player)) ? 0.12F : 0.35F, 0.8F + 0.3F * level.getRandom().nextFloat(), false);
        BlockState state = limb.grip == null ? null : level.getBlockState(limb.grip.block());
        if (state == null || state.isAir()) return;
        for (int i = 0; i < (stride(body(player)) ? 1 : 3); i++) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), limb.aim.x, limb.aim.y, limb.aim.z, limb.normal.x, limb.normal.y, limb.normal.z);
    }

    // ---- how it looks

    /** The four lines in the model space of the player, for the renderer. idle: the {@link Tendrils} */
    static Vector3f[][] bend(Player player, Vector3f[][] idle, float partial) {
        Body body = BODIES.get(player.getUUID());
        if (body == null) return idle;
        Vec3 position = player.getPosition(partial);
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Vector3f[][] all = new Vector3f[4][];
        for (int i = 0; i < 4; i++) {
            Limb limb = body.limbs[i];
            float busy = Mth.lerp(partial, limb.busyBefore, limb.busy);
            if (busy < 0.02F) {
                all[i] = idle[i];
                continue;
            }
            Vec3 root = Tendrils.world(idle[i][0], position, yaw);
            Vec3 side = Tendrils.world(new Vector3f(idle[i][0]).add(limb.left ? 10F : -10F, limb.upper ? -9F : 1F, 9F), position, yaw).subtract(root).normalize();
            Vec3[] line = line(limb, root, side, idle[i].length - 1, partial);
            all[i] = new Vector3f[line.length];
            for (int k = 0; k < line.length; k++) {
                Vector3f there = Tendrils.local(line[k], position, yaw);
                all[i][k] = k < idle[i].length ? new Vector3f(idle[i][k]).lerp(there, busy) : there;
            }
        }
        return all;
    }

    /** How far each claw stands open. */
    static float[] open(@Nullable Player player, float partial) {
        Body body = player == null ? null : BODIES.get(player.getUUID());
        float[] open = {0.4F, 0.4F, 0.4F, 0.4F};
        if (body != null) for (int i = 0; i < 4; i++) open[i] = coiled(body.limbs[i]) ? -1F : Mth.lerp(partial, body.limbs[i].openBefore, body.limbs[i].open);
        return open;
    }

    private static boolean coiled(Limb limb) {
        return limb.task == Task.HOLD && limb.busy > 0.7F;
    }

    /** From the root to the tip in n pieces, and around whatever it holds. */
    private static Vec3[] line(Limb limb, Vec3 root, Vec3 out, int n, float partial) {
        Vec3 tip = limb.tipBefore.lerp(limb.tip, partial), normal = limb.bentBefore.lerp(limb.bent, partial);
        Entity entity = limb.task == Task.HOLD ? Minecraft.getInstance().level.getEntity(limb.entity) : null;
        boolean coil = entity != null && coiled(limb);
        double radius = 0, tall = 0, turn = 0;
        Vec3 middle = tip;
        if (entity != null) {
            normal = root.subtract(tip).normalize();
            if (coil) {
                middle = entity.getPosition(partial).add(0, entity.getBbHeight() / 2, 0);
                radius = entity.getBbWidth() / 2 * 1.2 + 0.07;
                tall = entity.getBbHeight() * 0.32;
                turn = Mth.atan2(root.z - middle.z, root.x - middle.x);
                tip = middle.add(Math.cos(turn) * radius, tall * 0.5, Math.sin(turn) * radius);
            }
        }
        double far = tip.distanceTo(root), swing = Math.clamp(far * 0.42, 0.2, 2.2);
        Vec3 b = root.add(out.scale(swing)), c = tip.add(normal.scale(swing * 0.7));
        Vec3[] line = new Vec3[n + 1 + (coil ? COIL : 0)];
        for (int k = 0; k <= n; k++) line[k] = curve(root, b, c, tip, k / (double) n);
        for (int k = 1; k < line.length - n; k++) {
            double s = k / (double) COIL, a = turn + (limb.left ? 1 : -1) * s * Mth.TWO_PI * 1.5;
            line[n + k] = middle.add(Math.cos(a) * radius, tall * (0.5 - s), Math.sin(a) * radius);
        }
        return line;
    }

    static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double s) {
        double r = 1 - s;
        return a.scale(r * r * r).add(b.scale(3 * r * r * s)).add(c.scale(3 * r * s * s)).add(d.scale(s * s * s));
    }

    /**
     * What the player sees of their own ones: those that do something, coming in from the edges of the view.
     *
     * @param right,up of the camera
     */
    public static List<Seen> seen(Player player, Vec3 eye, Vec3 right, Vec3 up, Vec3 ahead, float partial) {
        Body body = BODIES.get(player.getUUID());
        if (body == null || ModAttachments.form(player).worn().orElse(null) != FormType.GRAPPLER) return List.of();
        List<Seen> all = new ArrayList<>();
        for (Limb limb : body.limbs) {
            float busy = Mth.lerp(partial, limb.busyBefore, limb.busy);
            if (busy < 0.15F) continue;
            Vec3 root = eye.add(right.scale(limb.left ? -1.7 : 1.7)).add(up.scale(limb.upper ? 1.1 : -1.2)).subtract(ahead.scale(0.2));
            Vec3 out = ahead.scale(0.8).add(right.scale(limb.left ? -0.4 : 0.4)).normalize();
            all.add(new Seen(line(limb, root, out, 20, partial), coiled(limb) ? -1F : Mth.lerp(partial, limb.openBefore, limb.open), limb.task, limb.upper, limb.left));
        }
        return all;
    }

    /** Three fingers at the end of a line, in whatever measure that is. */
    public static List<Vector3f[]> fingers(Vector3f[] line, float open, float thick) {
        return Strands.fingers(line, open, thick);
    }

    private Limbs() {}
}
