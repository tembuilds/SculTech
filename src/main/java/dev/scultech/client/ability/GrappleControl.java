package dev.scultech.client.ability;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.Aim;
import dev.scultech.ability.Grapple;
import dev.scultech.ability.Tentacles;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.client.render.symbiote.Limbs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import org.jspecify.annotations.Nullable;

/** Keys and climbing of a Grappler, for the player of this game. One key does four things: a tap strikes or slams, held it grabs or throws. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class GrappleControl {
    /** Ticks until they try again after they have lost their hold. */
    private static final int LOCK = 6;
    private static final double LEAP = 0.9;
    /** The same on the ground as {@link Tentacles#GRIP_EASE} on a wall. */
    private static final double WALK_EASE = 0.38;

    /** Ticks the strike key is down, -1 = it is not, or it has done what it was pressed for. */
    private static int held = -1;
    /** Ticks a throw has been drawn back, -1 = not. */
    private static int wound = -1;
    /** Ticks after a jump until they catch the player again, and after a leap off a wall, or it would end where it began. */
    private static final int JUMPED = 8, LEAPT = 12;
    /** Ticks in which the second tap has to come, as for creative flight. */
    private static final int DOUBLE = 7;

    /** 0 no, 1 climbing, 2 hanging still, 3 walking on them. */
    private static int grip;
    private static int lock, since;
    /** They stand on the ground, not on walls. Changes only every few ticks, or it would flicker at a corner. */
    private static boolean ground;
    private static int switched;
    private static Vec3 speed = Vec3.ZERO;
    /** The player called them. Without that they never do anything by themselves. */
    private static boolean engaged;
    /** The jump key: down, gone down in this tick, the second of two taps in this tick, and still down since that one. */
    private static boolean jumped, pressed, toggled, swallowed;
    /** Ticks left for the second tap. */
    private static int taps;
    /** Jumped off a wall without a direction: back to it when they fall. */
    private static boolean offWall;

    static {
        Tentacles.clientHangs = Limbs::hangs;
    }

    // ---- the strike key

    static void press(LocalPlayer player, boolean sneaking) {
        if (!sneaking) {
            held = 0;
            return;
        }
        if (!Limbs.holds(player).isEmpty()) AbilityClient.send(player, Wish.SPECIAL, 0);
        else if (usable(player, POUND, ModConfig.SYNCED.poundCost.get()) && Tentacles.poundSpot(player, player.getYRot(), player.getXRot()) != null) AbilityClient.send(player, Wish.SPECIAL, 0);
        else AbilityClient.refuse(player);
    }

    static void release(LocalPlayer player, boolean interrupted) {
        int ticks = held;
        held = -1;
        if (wound >= 0) {
            AbilityClient.send(player, interrupted ? Wish.WIND_UP : Wish.THROW, interrupted ? 0 : wound);
            if (!interrupted) SceneCamera.kick(0.8F);
            wound = -1;
            return;
        }
        if (ticks < 0 || ticks >= Tentacles.HOLD || interrupted || !available(player, JAB)) return;
        if (!Limbs.holds(player).isEmpty()) {
            if (usable(player, SMASH, ModConfig.SYNCED.smashCost.get())) AbilityClient.send(player, Wish.STRIKE, 0);
            else AbilityClient.refuse(player);
            return;
        }
        if (!usable(player, JAB, ModConfig.SYNCED.strikeCost.get())) {
            AbilityClient.refuse(player);
            return;
        }
        AbilityClient.send(player, Wish.STRIKE, 0);
        Aim.Line line = Aim.line(player, player.getLookAngle(), Tentacles.strikeRange(player), 0.3);
        LivingEntity target = line.met().stream().filter(met -> Aim.hurtable(player, met)).findFirst().orElse(null);
        AbilityClient.show(player, Kind.JAB, target == null ? line.to() : Aim.entry(target, line.from(), line.to(), 0.3), target == null ? -1 : target.getId());
        SceneCamera.kick(0.3F);
    }

    /** Every tick, also while no key is down. */
    static void tick(LocalPlayer player) {
        if (!available(player, JAB)) {
            held = wound = -1;
            return;
        }
        if (wound >= 0) {
            wound++;
            if (!Limbs.holds(player).isEmpty()) return;
            wound = -1; // it got away
            AbilityClient.send(player, Wish.WIND_UP, 0);
        }
        if (held < 0 || ++held < Tentacles.HOLD) return;
        int holding = Limbs.holds(player).size();
        LivingEntity target = holding < Tentacles.hands(player) ? target(player) : null;
        if (target != null && usable(player, GRAB, ModConfig.SYNCED.grabCost.get())) {
            AbilityClient.send(player, Wish.GRAB, target.getId());
            held = -1; // letting go of the key means nothing now
        } else if (holding > 0 && target == null) {
            wound = 0;
            held = -1;
            AbilityClient.send(player, Wish.WIND_UP, 1);
        }
    }

    /** Whom a held key would grab right now. */
    public static @Nullable LivingEntity target(LocalPlayer player) {
        return Tentacles.catchable(player, player.getYRot(), player.getXRot(), Limbs::held);
    }

    static float charge() {
        return wound < 0 ? 0F : Math.min(1F, wound / (float) Tentacles.WIND_UP);
    }

    // ---- the jump key

    /**
     * Every tick, before anything moves. Two quick taps call the tentacles, two more send them away; nothing else ever does. Whoever may fly keeps the
     * two taps for flying, and sneaks for the tentacles.
     */
    static void listen(LocalPlayer player) {
        boolean down = Minecraft.getInstance().options.keyJump.isDown(); // the key itself: the game's auto-jump is no tap
        pressed = down && !jumped;
        jumped = down;
        toggled = false;
        if (!down) swallowed = false;
        if (taps > 0) taps--;
        if (!available(player, GRIP) || !player.isAlive() || player.isPassenger() || player.getAbilities().flying || player.isInWater() || player.isInLava() || player.isFallFlying() || player.isSleeping()) {
            taps = 0;
            if (engaged) engage(player, false);
            return;
        }
        if (!pressed || player.mayFly() && !player.isShiftKeyDown()) return;
        if (taps == 0) {
            taps = DOUBLE;
            return;
        }
        taps = 0;
        toggled = swallowed = true;
        engage(player, !engaged);
    }

    /** The second tap was meant for the tentacles: no elytra opens and no creative flight begins. */
    @SubscribeEvent
    static void swallow(MovementInputUpdateEvent event) {
        if (!swallowed || event.getEntity() != Minecraft.getInstance().player) return;
        Input keys = event.getInput().keyPresses;
        event.getInput().keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(), false, keys.shift(), keys.sprint());
    }

    private static void engage(LocalPlayer player, boolean on) {
        engaged = on;
        lock = 0;
        offWall = false;
        AbilityEffects.sound(player.position(), on ? SoundEvents.SCULK_BLOCK_SPREAD : SoundEvents.SCULK_CLICKING_STOP, on ? 0.7F : 0.4F, on ? 1.3F : 1.1F);
    }

    /** Called with two taps, whether or not they have hold of something right now. */
    public static boolean engaged() {
        return engaged;
    }

    // ---- climbing

    /** Before the player moves. Whether the tentacles carry them. */
    static boolean move(LocalPlayer player) {
        if (lock > 0) lock--;
        if (!engaged) {
            stop(player);
            return false;
        }
        Vec2 keys = player.input.getMoveVector();
        boolean moving = keys.lengthSquared() > 0.01F, sneak = player.isShiftKeyDown();
        Vec3 way = moving ? ahead(player, keys).normalize() : Vec3.ZERO;
        if (grip == 0) {
            if (lock > 0) return false;
            if (!sneak && catches(player, way)) {
                Vec3 now = player.getDeltaMovement();
                speed = new Vec3(now.x, Math.max(now.y, -0.5), now.z);
                ground = true;
            } else if (reaches(player, keys, moving)) {
                speed = player.getDeltaMovement().scale(0.5);
                ground = false;
            } else {
                return false;
            }
            since = switched = 0;
            offWall = false;
        } else if (pressed && since > 1) {
            // One tap is a jump like any other, and they catch the player again.
            boolean leaps = !ground && keys.y > 0.1F;
            offWall = !ground && !leaps;
            stop(player);
            lock = leaps ? LEAPT : JUMPED;
            if (leaps) {
                player.setDeltaMovement(player.getLookAngle().scale(LEAP));
                SceneCamera.kick(0.5F);
            } else {
                player.jumpFromGround();
            }
            return true;
        }
        since++;
        switched++;
        Vec3 wanted = wanted(player, keys);
        double floor = ModConfig.SYNCED.stride.get() ? Tentacles.floor(player, way, Tentacles.gripRange(player)) : Double.NaN, above = player.getY() - floor;
        boolean hangs = Tentacles.canHang(player, 0.4), stands = !Double.isNaN(floor) && Tentacles.canStride(player, 0.4);
        if (!hangs && !stands) {
            stop(player);
            lock = LOCK / 2;
            return false;
        }
        double lift = 0;
        boolean wall = false;
        if (stands) {
            lift = lift(player, way, floor, sneak ? 0 : ModConfig.SYNCED.strideHeight.get());
            wall = lift < 0;
            lift = Math.max(0, lift);
        }
        boolean before = ground;
        if (!hangs) ground = true;
        else if (!stands) ground = false;
        else if (ground && switched > 3) ground = !wall || wanted.y <= 0;
        else if (!ground && switched > 3) ground = above < ModConfig.SYNCED.strideHeight.get() + 0.25 && !wall && wanted.y < 0.3 * Tentacles.gripSpeed(player);
        if (ground != before) switched = 0;
        if (ground) {
            if (sneak && player.onGround()) {
                stop(player);
                return false;
            }
            double up = Math.clamp((floor + lift - player.getY()) * 0.35, -0.42, 0.36), fast = Tentacles.gripSpeed(player) * Math.min(1, keys.length());
            speed = new Vec3(Mth.lerp(WALK_EASE, speed.x, way.x * fast), Mth.lerp(0.5, speed.y, up), Mth.lerp(WALK_EASE, speed.z, way.z * fast));
        } else {
            if (player.onGround() && wanted.y <= 0 && since > 3) {
                stop(player);
                return false;
            }
            speed = within(player, speed.lerp(wanted, Tentacles.GRIP_EASE));
        }
        player.setDeltaMovement(speed);
        player.resetFallDistance();
        say(player, ground ? Grapple.STRIDE : wanted.lengthSqr() > 1.0E-4 ? 1 : 2);
        return true;
    }

    /** On the ground they lift the player at once, and whoever comes down from a jump does not touch it at all. */
    private static boolean catches(LocalPlayer player, Vec3 way) {
        if (player.onClimbable() || !ModConfig.SYNCED.stride.get()) return false;
        if (!player.onGround() && (player.getDeltaMovement().y > 0 && !toggled || player.fallDistance > Grapple.HARD_FALL)) return false;
        if (!Tentacles.canStride(player, 0)) return false;
        double above = player.getY() - Tentacles.floor(player, way, Tentacles.gripRange(player));
        return above < ModConfig.SYNCED.strideHeight.get() + (toggled ? 0.6 : 0.2);
    }

    /** Walls and ceilings: when called in the air, when walking into one, and before a fall gets deep. Close above the ground that is waited for instead. */
    private static boolean reaches(LocalPlayer player, Vec2 keys, boolean moving) {
        if (player.onClimbable()) return false;
        boolean wall = player.horizontalCollision && moving && blocked(player, ahead(player, keys).scale(0.1).add(0, 1.1, 0));
        boolean falls = !player.onGround() && player.getDeltaMovement().y <= 0
                && (offWall || player.fallDistance > Grapple.HARD_FALL || !Tentacles.canStride(player, 0));
        return (wall || falls || toggled && !player.onGround()) && Tentacles.canHang(player, 0);
    }

    /**
     * How high above that floor there is room, also a little farther on, so that they duck in time for a door.
     *
     * @return below 0: a wall right ahead
     */
    private static double lift(LocalPlayer player, Vec3 way, double floor, double most) {
        double lift = most;
        AABB feet = player.getBoundingBox().deflate(1.0E-3).move(0, floor - player.getY() + 0.01, 0);
        for (double far : way == Vec3.ZERO ? new double[] {0} : new double[] {0, 0.35, 0.8, 1.3}) {
            double room = -1;
            for (double up = Math.max(most, 0); room < 0 && up > -0.1; up -= 0.15) {
                if (player.level().noCollision(player, feet.move(way.x * far, Math.max(0, up), way.z * far))) room = Math.max(0, up);
            }
            if (room >= 0) lift = Math.min(lift, room);
            else if (far == 0.35) return -1;
            else if (far > 0) break; // a wall farther on hides what is behind it
        }
        return lift;
    }

    /** Never farther out than the tentacles reach: what leads there is left away, the rest goes on. */
    private static Vec3 within(LocalPlayer player, Vec3 speed) {
        if (speed.lengthSqr() < 1.0E-4) return speed;
        for (Vec3 part : new Vec3[] {speed, new Vec3(speed.x, 0, speed.z), new Vec3(0, speed.y, 0), new Vec3(speed.x, 0, 0), new Vec3(0, 0, speed.z)}) {
            if (part.lengthSqr() > 1.0E-4 && Tentacles.grips(player, player.getBoundingBox().getCenter().add(free(player, part.scale(1.5))), Tentacles.gripRange(player), Tentacles.ENOUGH).size() >= Tentacles.ENOUGH) return part;
        }
        return Vec3.ZERO;
    }

    private static Vec3 ahead(LocalPlayer player, Vec2 keys) {
        return Aim.look(player.getYRot(), 0F).scale(keys.y).subtract(Aim.look(player.getYRot() + 90F, 0F).scale(keys.x));
    }

    /** Where they look; against a wall it goes up, or down for whoever looks down. */
    private static Vec3 wanted(LocalPlayer player, Vec2 keys) {
        Vec3 way = player.getLookAngle().scale(keys.y).subtract(Aim.look(player.getYRot() + 90F, 0F).scale(keys.x));
        if (way.lengthSqr() < 0.01) return Vec3.ZERO;
        way = way.normalize();
        Vec3 open = free(player, new Vec3(Math.signum(way.x) * 0.08, 0, Math.signum(way.z) * 0.08));
        double x = Math.abs(way.x) > 0.01 && open.x == 0 ? way.x : 0, z = Math.abs(way.z) > 0.01 && open.z == 0 ? way.z : 0, stopped = Math.sqrt(x * x + z * z);
        // What is left of the push into the wall keeps them close to it.
        if (stopped > 0) way = new Vec3(way.x - x * 0.8, way.y + stopped * (player.getXRot() > 35F ? -1 : 1), way.z - z * 0.8);
        if (way.lengthSqr() > 1) way = way.normalize();
        return way.scale(Tentacles.gripSpeed(player));
    }

    /** Without the parts that would lead into a block. */
    private static Vec3 free(LocalPlayer player, Vec3 way) {
        return new Vec3(way.x != 0 && blocked(player, new Vec3(way.x, 0, 0)) ? 0 : way.x, way.y != 0 && blocked(player, new Vec3(0, way.y, 0)) ? 0 : way.y,
                way.z != 0 && blocked(player, new Vec3(0, 0, way.z)) ? 0 : way.z);
    }

    private static boolean blocked(LocalPlayer player, Vec3 by) {
        AABB box = player.getBoundingBox().deflate(1.0E-3).move(by);
        return !player.level().noCollision(player, box);
    }

    static void stop(LocalPlayer player) {
        speed = Vec3.ZERO;
        say(player, 0);
    }

    /** The server ended it. */
    static void ended() {
        grip = 0;
        lock = LOCK;
        speed = Vec3.ZERO;
    }

    private static void say(LocalPlayer player, int how) {
        if (how == grip) return;
        grip = how;
        AbilityClient.send(player, Wish.GRIP, how);
        AbilityClient.show(player, Kind.GRIP, Vec3.ZERO, how);
    }

    static void reset() {
        held = wound = -1;
        grip = lock = taps = 0;
        engaged = toggled = swallowed = offWall = false;
        speed = Vec3.ZERO;
        Limbs.clear();
    }

    private GrappleControl() {}
}
