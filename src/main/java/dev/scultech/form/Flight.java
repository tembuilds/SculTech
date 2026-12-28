package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * Flying with a Starling or a SILT. The wearer's own game moves them, as it does with every movement; the server allows it, says how it looks, and takes the price
 * for the speed it sees itself. What the client claims can only make it dearer.
 */
public final class Flight {
    /** Key of Vitals.cooldowns. */
    public static final String LAUNCH = "launch";
    public static final int LAUNCH_TICKS = 20;
    private static final Identifier PERMISSION = SculTech.id("flight");
    /** A step longer than this is a teleport. */
    private static final double LEAP = 10;
    /** Hanging in the air for so long is flying, whatever the client says. */
    private static final int HANGING = 80;
    private static final int WINDOW = 10;

    private Flight() {}

    /** Both sides: a suit that flies, worn and settled, with power, and the server lets people fly. A client only knows it about its own player. */
    public static boolean allowed(Player player) {
        return ModAttachments.form(player).flies() && Forms.ready(player) && powered(player) && ModConfig.SYNCED.flight.get();
    }

    private static boolean powered(Player player) {
        return player.hasInfiniteMaterials() || ModAttachments.vitals(player).energy() > 0;
    }

    /** The suit whose numbers count: a Starling, if they wear none that flies. */
    public static FormType suit(Player player) {
        return ModAttachments.form(player).worn().filter(FormType::flies).orElse(FormType.STARLING);
    }

    private static ModConfig.Synced.Flyer numbers(Player player) {
        return ModConfig.SYNCED.flyer(suit(player));
    }

    /** FE for a jump start. */
    public static int launchCost(Player player) {
        return numbers(player).launchCost().get();
    }

    /** 0..1 of the energy that the worn suit holds with its modules. */
    public static float charge(Player player) {
        return (float) ModAttachments.vitals(player).energy() / ModAttachments.form(player).capacity(ModAttachments.form(player).worn().orElse(FormType.STARLING));
    }

    /** Both sides. */
    public static boolean mayBoost(Player player) {
        return allowed(player) && (player.hasInfiniteMaterials() || charge(player) * 100 > ModConfig.SYNCED.lastPower.get());
    }

    /** Blocks per tick, with the modules this player has in. */
    public static double speed(Player player, FlightMode mode) {
        return speed(suit(player), mode) + (mode == FlightMode.BOOST && SuitModule.OVERDRIVE_THRUSTERS.in(player) ? ModConfig.SYNCED.overdriveSpeed.get() / 20 : 0);
    }

    /** FE per tick with these modules, before the config's factor. */
    public static int cost(Player player, FlightMode mode) {
        return cost(suit(player), mode) + (mode == FlightMode.BOOST && SuitModule.OVERDRIVE_THRUSTERS.in(player) ? ModConfig.SYNCED.overdriveCost.get() : 0);
    }

    /** Blocks per tick, as built. */
    public static double speed(FormType suit, FlightMode mode) {
        ModConfig.Synced.Flyer numbers = ModConfig.SYNCED.flyer(suit);
        return switch (mode) {
            case NONE -> 0;
            case HOVER -> numbers.hoverSpeed().get() / 20;
            case FLY -> numbers.flySpeed().get() / 20;
            case BOOST -> numbers.boostSpeed().get() / 20;
            case SINK -> ModConfig.SYNCED.sinkSpeed.get() / 20;
        };
    }

    /** FE per tick, before the config's factor. */
    public static int cost(FormType suit, FlightMode mode) {
        ModConfig.Synced.Flyer numbers = ModConfig.SYNCED.flyer(suit);
        return switch (mode) {
            case HOVER -> numbers.hoverCost().get();
            case FLY -> numbers.flyCost().get();
            case BOOST -> numbers.boostCost().get();
            default -> 0;
        };
    }

    /** FE per tick for this speed, wherever it comes from. */
    static double cost(Player player, double speed) {
        FormType suit = suit(player);
        double hover = speed(suit, FlightMode.HOVER), fly = speed(suit, FlightMode.FLY);
        // The config may set a slower mode as fast as the next one.
        if (speed <= Math.max((hover + fly) / 2, 1.1 * hover)) return cost(suit, FlightMode.HOVER);
        if (speed <= Math.max((fly + speed(suit, FlightMode.BOOST)) / 2, 1.1 * fly)) return cost(suit, FlightMode.FLY);
        return cost(player, FlightMode.BOOST) * Math.max(1, speed / (1.1 * speed(player, FlightMode.BOOST)));
    }

    /** In the air on thrusters, or sinking: no moment to take the suit off. */
    static boolean aloft(ServerPlayer player) {
        FlightMode mode = ModAttachments.form(player).flight();
        return mode == FlightMode.SINK || mode.flying() && !player.onGround();
    }

    /** Logged out up there. The flight itself is saved, the permission is not, and the game asks for it before {@link #tick} could give it. */
    static void resume(ServerPlayer player) {
        permit(player, allowed(player));
        if (ModAttachments.form(player).flies() && !player.mayFly() && !player.onGround()) {
            ModAttachments.setForm(player, ModAttachments.form(player).withFlight(FlightMode.SINK)); // without power up there; the first tick knows better if they swim or ride
        }
    }

    static void tick(ServerPlayer player, Body body) {
        boolean allowed = allowed(player), was = player.getAbilities().flying && player.mayFly();
        permit(player, allowed);
        Vec3 way = body.lastPlace == null ? Vec3.ZERO : body.place.subtract(body.lastPlace);
        double step = way.length();
        body.lastPlace = body.place;
        FlightMode mode = ModAttachments.form(player).flight();

        if (player.mayFly()) {
            if (mode == FlightMode.SINK && !landed(player, body) || allowed && hangs(player, body, way.y)) fly(player, true); // the power is back, or it was never said
        } else if (was || mode == FlightMode.SINK) {
            if (was) fly(player, false);
            mode = down(player, body) ? FlightMode.NONE : FlightMode.SINK;
            ModAttachments.setForm(player, ModAttachments.form(player).withFlight(mode));
            body.boost = false;
            // Only as long as they really go down slowly: the client decides about that.
            if (mode == FlightMode.SINK && step <= speed(player, FlightMode.SINK) * 1.5) player.resetFallDistance();
            return;
        }

        boolean flying = allowed && player.getAbilities().flying && !player.isPassenger();
        body.boost &= flying && mayBoost(player);
        ModAttachments.setForm(player, ModAttachments.form(player).withFlight(!flying ? FlightMode.NONE : body.boost ? FlightMode.BOOST
                : player.isSprinting() ? FlightMode.FLY : FlightMode.HOVER));
        if (flying) {
            player.resetFallDistance();
            player.applyPostImpulseGraceTime(4); // or a corner taken at speed pulls them back
            body.flown++;
            if (step < LEAP) body.way += step;
        }
    }

    /** FE per tick to add to the bill of the last ten, asked once in ten ticks. */
    static double price(ServerPlayer player, Body body) {
        double price = body.flown == 0 ? 0 : Math.max(cost(player, ModAttachments.form(player).flight()), cost(player, body.way / body.flown)) * Math.min(body.flown, WINDOW) / WINDOW;
        body.flown = 0;
        body.way = 0;
        return price;
    }

    /** Before the server moves them, see {@link Body#place}. */
    static void observe(ServerPlayer player) {
        Body body = Body.of(player);
        body.place = player.position();
        body.ground = player.onGround();
    }

    /** The word alone is not enough: up to four blocks above the ground it can be the server's own, from letting them fall. */
    private static boolean stands(ServerPlayer player, Body body) {
        return body.ground && !player.level().noCollision(player, player.getBoundingBox().move(body.place.subtract(player.position())).expandTowards(0, -0.1, 0));
    }

    private static boolean down(ServerPlayer player, Body body) {
        return stands(player, body) || player.isInWater() || player.isInLava() || player.isPassenger();
    }

    /** A vine is no ground: who only brushes past it goes on sinking. */
    private static boolean landed(ServerPlayer player, Body body) {
        return down(player, body) || player.onClimbable();
    }

    /** With the permission nobody is thrown out for flying, so someone has to notice a client that does it in secret. */
    private static boolean hangs(ServerPlayer player, Body body, double up) {
        boolean hanging = !player.getAbilities().flying && !landed(player, body) && !player.isFallFlying() && !player.hasEffect(MobEffects.LEVITATION)
                && up > -0.03 && player.level().getBlockState(BlockPos.containing(body.place)).isAir();
        body.hanging = hanging ? body.hanging + 1 : 0;
        return body.hanging >= HANGING;
    }

    private static void fly(ServerPlayer player, boolean on) {
        if (player.getAbilities().flying == on) return;
        player.getAbilities().flying = on;
        player.onUpdateAbilities();
    }

    private static void permit(ServerPlayer player, boolean on) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight == null || flight.hasModifier(PERMISSION) == on) return;
        if (on) flight.addTransientModifier(new AttributeModifier(PERMISSION, 1, AttributeModifier.Operation.ADD_VALUE));
        else flight.removeModifier(PERMISSION);
    }

    /** From a standstill or out of a fall. The client moves, here it only pays. */
    public static boolean launch(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (!allowed(player) || player.getAbilities().flying || player.isPassenger() || ModAttachments.vitals(player).onCooldown(LAUNCH, now)
                || !Forms.spend(player, launchCost(player))) return false;
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(LAUNCH, now, LAUNCH_TICKS));
        player.resetFallDistance();
        player.applyPostImpulseGraceTime(LAUNCH_TICKS);
        return true;
    }

    /** The wish, not the fact: see {@link #tick}. It has to be pressed again after it ended. */
    public static void boost(ServerPlayer player, boolean on) {
        Body.of(player).boost = on && mayBoost(player) && player.getAbilities().flying;
    }
}
