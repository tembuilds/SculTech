package dev.scultech.client.flight;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.Sculk;
import dev.scultech.ability.SuitAbility;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.Drive;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Moves the wearer of a Starling. Vanilla still decides whether they fly at all (double-tap jump, touching the ground); how fast and where to is decided here,
 * by setting the speed of every single tick. What vanilla is going to add for the keys is taken off first, so nobody's saved fly speed has to be touched.
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class FlightControl {
    /** Blocks per tick of a jump start, and what is left of it a tick later: 5 blocks in all. CATCH: out of a fall. */
    private static final double LIFT = 1, FADE = 0.8, CATCH = 0.35;
    /** Degrees per tick. At 20 and 36 blocks per second that is a curve of 6 and of 21 blocks. */
    private static final double FLY_TURN = 9, BOOST_TURN = 5;
    private static final double SLOW = 0.35;

    private static boolean boost;
    /** The sprint key as it was, and whether that says anything. */
    private static boolean sprint, sprintKnown;
    private static double lift;
    /** Ticks since the jump start was asked for, -1 = not starting. */
    private static int start = -1;
    /** What was wanted in the last tick, null = somebody else moved the player. */
    private static @Nullable Vec3 speed;
    private static Vec3 place = Vec3.ZERO, left = Vec3.ZERO;
    /** Degrees per tick to the right that the way bends. */
    private static double turn;

    private FlightControl() {}

    /** How this player is in the air. Of the own player it is known at once, of others when the server has said it. */
    public static FlightMode mode(Player player) {
        FlightMode said = ModAttachments.form(player).flight();
        if (!(player instanceof LocalPlayer self) || self != Minecraft.getInstance().player) return said;
        if (steered(self)) return boost ? FlightMode.BOOST : self.isSprinting() ? FlightMode.FLY : FlightMode.HOVER;
        if (landed(self)) return FlightMode.NONE;
        // The power ran out this moment and the server has not yet said so. Spectators and whoever flies by other means are none of our business.
        boolean cut = said.flying() && self.getAbilities().flying && !self.hasInfiniteMaterials() && ModAttachments.form(self).flies();
        return said == FlightMode.SINK || cut ? FlightMode.SINK : FlightMode.NONE;
    }

    private static boolean steered(LocalPlayer player) {
        return player.getAbilities().flying && !player.isPassenger() && Flight.allowed(player);
    }

    private static boolean landed(LocalPlayer player) {
        return player.onGround() || player.isInWater() || player.isInLava() || player.isPassenger() || player.onClimbable();
    }

    static double turn() {
        return turn;
    }

    // ---- the key ----

    /** V went down. False: not now. */
    public static boolean press(LocalPlayer player) {
        if (steered(player)) {
            if (!Flight.mayBoost(player)) return false;
            boost(player, true);
            return true;
        }
        if (start >= 0) return true;
        if (player.getAbilities().flying || player.isPassenger() || !Abilities.usable(player, Abilities.LAUNCH, Flight.launchCost(player))) return false;
        send(player, Wish.LAUNCH, 0);
        start = 0;
        SceneCamera.kick(0.8F);
        return true;
    }

    /** The sprint key of a SculTech suit, whose move key belongs to the sculk arm: pressed again while it flies fast. With "Sprint: Toggle" one press begins it and the next one ends it. */
    private static void listen(LocalPlayer player) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean down = minecraft.options.keySprint.isDown(), toggles = minecraft.options.toggleSprint().get(), known = sprintKnown;
        boolean pressed = toggles ? down != sprint : down && !sprint;
        sprint = down;
        sprintKnown = minecraft.gui.screen() == null; // a screen lets go of every key, and may press this one again
        if (boost && (pressed || !toggles && !down)) boost(player, false);
        else if (pressed && known && sprintKnown && mode(player) == FlightMode.FLY) press(player);
    }

    /** V came up. */
    public static void release(LocalPlayer player) {
        if (boost) boost(player, false);
    }

    private static void boost(LocalPlayer player, boolean on) {
        boost = on;
        send(player, Wish.BOOST, on ? 1 : 0);
        if (on) SceneCamera.kick(1F);
    }

    private static void send(LocalPlayer player, Wish wish, int number) {
        ClientPacketDistributor.sendToServer(new Use(wish, player.getYRot(), player.getXRot(), number));
    }

    // ---- every tick ----

    /** Inside the player's tick, right after the keys were read and before anything moves. */
    @SubscribeEvent
    static void steer(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) return;
        if (Sculk.worn(player)) listen(player);
        if (start >= 0) takeOff(player);
        if (boost && (!steered(player) || !Flight.mayBoost(player))) boost(player, false); // the key has to be pressed again
        FlightMode mode = mode(player);
        if (Drive.dusted()) {
            if (boost) boost(player, false);
            drift(player, event.getInput());
        } else if (Sculk.worn(player) && SuitAbility.rooted(player)) { // a Confluence: on the spot
            if (boost) boost(player, false);
            speed = null;
            turn = 0;
            player.setDeltaMovement(player.getAbilities().flying ? added(player, event.getInput()).scale(-1) : Vec3.ZERO);
        } else if (Drive.on() || AbilityClient.reeling()) {
            speed = null;
            turn = 0;
            if (player.getAbilities().flying) player.setDeltaMovement(player.getDeltaMovement().subtract(added(player, event.getInput())));
        } else if (mode.flying()) {
            fly(player, event.getInput(), mode);
        } else {
            speed = null;
            turn = 0;
            if (start < 0) lift = 0;
            if (mode == FlightMode.SINK) sink(player);
        }
        place = player.position();
    }

    @SubscribeEvent
    static void moved(PlayerTickEvent.Post event) {
        if (event.getEntity() == Minecraft.getInstance().player) left = event.getEntity().getDeltaMovement();
    }

    /** Vanilla ends a flight in the tick it touches the ground, so it begins in the air. */
    private static void takeOff(LocalPlayer player) {
        if (!Flight.allowed(player) || player.isPassenger() || start > 5) {
            start = -1;
            return;
        }
        if (start++ == 0) {
            if (!player.onGround()) return; // one tick later, so the server hears of the start before it hears of the flight
            Vec3 now = player.getDeltaMovement();
            player.setDeltaMovement(now.x, LIFT, now.z);
            player.setOnGround(false); // or the ground slows it down
            lift = LIFT * FADE;
        } else if (!player.onGround() && player.mayFly()) {
            start = -1;
            if (lift == 0) lift = CATCH;
            if (player.getAbilities().flying) return;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
    }

    private static void fly(LocalPlayer player, ClientInput input, FlightMode mode) {
        Vec3 now = speed == null ? player.getDeltaMovement() : real(player).add(player.getDeltaMovement().subtract(left)); // blows count
        int up = up(input);
        double top = Flight.speed(player, mode);
        Vec2 keys = input.getMoveVector();
        Vec3 next;
        if (mode == FlightMode.HOVER) {
            Vec3 wanted = ahead(player, keys.x, keys.y).add(0, up, 0);
            if (wanted.lengthSqr() > 1) wanted = wanted.normalize();
            next = now.lerp(wanted.scale(top), now.length() > top * 1.05 ? 0.16 : 0.3);
        } else {
            next = curve(now, player.getLookAngle().add(0, up * 0.6, 0).normalize(), top, mode == FlightMode.BOOST);
        }
        if (lift > 0) {
            next = new Vec3(next.x, Math.max(next.y, lift), next.z);
            lift *= FADE;
            if (lift < 0.06 || up < 0 || player.verticalCollision) lift = 0;
        }
        turn = next.horizontalDistance() < SLOW || now.horizontalDistance() < SLOW ? 0
                : Mth.wrapDegrees(Math.toDegrees(Mth.atan2(next.z, next.x) - Mth.atan2(now.z, now.x)));
        speed = next;
        player.setDeltaMovement(next.subtract(added(player, input)));
    }

    /** As dust: like a spectator, whatever is in the way. Not below the world. */
    private static void drift(LocalPlayer player, ClientInput input) {
        Vec2 keys = input.getMoveVector();
        Vec3 wanted = ahead(player, keys.x, keys.y).add(0, up(input), 0);
        if (wanted.lengthSqr() > 1) wanted = wanted.normalize();
        Vec3 next = (speed == null ? player.getDeltaMovement() : speed).lerp(wanted.scale(ModConfig.SYNCED.dustSpeed.get() / 20 * (player.isSprinting() ? 2 : 1)), 0.35);
        speed = new Vec3(next.x, Math.max(next.y, player.level().getMinY() - player.getY()), next.z);
        turn = 0;
        player.setDeltaMovement(speed.subtract(added(player, input)));
    }

    private static int up(ClientInput input) {
        return (input.keyPresses.jump() ? 1 : 0) - (input.keyPresses.shift() ? 1 : 0);
    }

    /** Where walls and webs were in the way it is slower than wanted. */
    private static Vec3 real(LocalPlayer player) {
        Vec3 way = player.position().subtract(place);
        return new Vec3(held(speed.x, way.x), held(speed.y, way.y), held(speed.z, way.z));
    }

    private static double held(double wanted, double way) {
        return Math.abs(way) > Math.abs(wanted) - 0.001 ? wanted : way * wanted < 0 ? 0 : way;
    }

    /** Turns the way towards where one looks, a little every tick, and changes the speed by itself. Almost standing still there is nothing to turn. */
    private static Vec3 curve(Vec3 now, Vec3 look, double top, boolean boosting) {
        double pace = now.length();
        if (pace < SLOW) return now.lerp(look.scale(SLOW + 0.1), 0.35);
        double wanted = pace < top ? Math.min(top, pace + (boosting ? 0.09 : 0.06)) : Math.max(top, pace - 0.06);
        Vec3 way = now.scale(1 / pace);
        double angle = Math.acos(Math.clamp(way.dot(look), -1, 1)), step = Math.min(Math.toRadians(boosting ? BOOST_TURN : FLY_TURN), angle * 0.5);
        if (angle < 0.002) return look.scale(wanted);
        Vec3 side = look.subtract(way.scale(way.dot(look)));
        if (side.lengthSqr() < 1.0E-6) side = new Vec3(-way.z, 0.01, way.x); // straight back: any side will do
        return way.scale(Math.cos(step)).add(side.normalize().scale(Math.sin(step))).normalize().scale(wanted);
    }

    /** Blocks per tick that vanilla adds for the keys while flying: LocalPlayer.aiStep and modifyInput, Entity.moveRelative. */
    private static Vec3 added(LocalPlayer player, ClientInput input) {
        Vec2 keys = input.getMoveVector();
        float fly = player.getAbilities().getFlyingSpeed();
        float length = 0.98F * keys.length();
        if (length > 0F) {
            if (player.isUsingItem()) length *= player.getUseItem().getOrDefault(DataComponents.USE_EFFECTS, UseEffects.DEFAULT).speedMultiplier();
            float x = Math.abs(keys.x), y = Math.abs(keys.y);
            length = Math.min(1F, length * Mth.sqrt(1F + Mth.square(Math.min(x, y) / Math.max(x, y)))) * fly * (player.isSprinting() ? 2F : 1F) / keys.length();
        }
        return ahead(player, keys.x * length, keys.y * length).add(0, up(input) * fly * 3F, 0);
    }

    private static Vec3 ahead(LocalPlayer player, float side, float forward) {
        float sin = Mth.sin(player.getYRot() * Mth.DEG_TO_RAD), cos = Mth.cos(player.getYRot() * Mth.DEG_TO_RAD);
        return new Vec3(side * cos - forward * sin, 0, forward * cos + side * sin);
    }

    /** Down, but slowly. Vanilla's own steering in the air is all there is left. */
    private static void sink(LocalPlayer player) {
        double most = Flight.speed(player, FlightMode.SINK);
        Vec3 now = player.getDeltaMovement();
        double y = player.getAbilities().flying ? Math.max(-most, now.y - 0.1) : now.y < -most ? Math.min(-most, now.y + 0.25) : now.y;
        double brake = now.horizontalDistance() > 0.3 ? 0.85 : 1;
        player.setDeltaMovement(now.x * brake, y, now.z * brake);
    }

    @SubscribeEvent
    static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        boost = false;
        reset();
    }

    @SubscribeEvent
    static void respawn(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    /** Not the boost: the key comes up by itself when the world changes, and the server has to hear of that. */
    private static void reset() {
        lift = turn = 0;
        start = -1;
        speed = null;
    }
}
