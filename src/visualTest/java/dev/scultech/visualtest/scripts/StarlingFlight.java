package dev.scultech.visualtest.scripts;

import com.mojang.logging.LogUtils;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** Really flown, with keys, in survival: jump start, hover, flight, boost, landing, empty. Everything is measured in blocks per second. */
public final class StarlingFlight {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String V = "key.scultech.move", FORWARD = "key.forward", SPRINT = "key.sprint", JUMP = "key.jump", SNEAK = "key.sneak";
    private static final int FULL = 1_600_000;
    private static Script script;
    private static Vec3 from = Vec3.ZERO;
    private static int energy;
    private static float health;
    private static double ground;

    public static Script create() {
        script = new Script().hud(true).command("gamerule natural_health_regeneration false").command("tp @s 0.5 -60 -60.5 0 0").look(0, 0);
        wear(script);
        script.ticks(5).run("ground", mc -> {
            ground = mc.player.getY();
            health = mc.player.getHealth();
        }).firstPerson(0, 0);

        start();
        script.ticks(20).check("5 blocks up", () -> height() > 4 && height() < 6.5);
        modes(FlightMode.HOVER);
        script.shot("flight_hover");
        script.server("energy", player -> energy = ModAttachments.vitals(player).energy()).ticks(40)
                .server("the price of hovering", player -> {
                    int used = energy - ModAttachments.vitals(player).energy();
                    LOGGER.info("hovering for 40 ticks: {} FE", used);
                    if (used < 35 * 95 || used > 45 * 95 + 950) throw new IllegalStateException("paid " + used);
                });
        still("hangs still");
        script.hold(FORWARD);
        measure("hover ahead", 25, 5.5, 6.5);
        script.release(FORWARD);
        still("stops");
        script.hold(JUMP);
        measure("up", 20, 5.5, 6.5);
        script.release(JUMP);
        still("stops up there");
        script.hold(SNEAK);
        measure("down", 15, 5.5, 6.5);
        script.release(SNEAK);

        script.server("hungry", player -> player.getFoodData().setFoodLevel(2)).look(0, -20).hold(FORWARD).hold(SPRINT);
        measure("fly", 40, 19, 21);
        modes(FlightMode.FLY);
        script.shot("flight_fast").look(0, 0);
        turn("flight_turn", 180, 10);
        measure("fly back", 15, 19, 21);
        script.hold(V);
        measure("boost", 35, 34.5, 37.5);
        modes(FlightMode.BOOST);
        script.shot("flight_boost");
        turn("flight_boost_turn", 90, 5);
        script.release(V);
        measure("slower again", 25, 19, 21);
        modes(FlightMode.FLY);
        script.orbit(20, 10, 5).ticks(3).shot("flight_outside").release(FORWARD).release(SPRINT).ticks(30);
        still("stops after flying");

        script.firstPerson(0, 0).hold(JUMP).ticks(30).release(JUMP).ticks(10).hold(JUMP).ticks(2).release(JUMP).ticks(2).hold(JUMP).ticks(2).release(JUMP).ticks(12)
                .check("a double tap ends it", () -> FlightControl.mode(me()) == FlightMode.NONE && me().getDeltaMovement().y < -0.5);
        start();
        script.ticks(14);
        still("caught");
        script.look(0, 80).hold(FORWARD).hold(SPRINT).until("ground", 100, () -> me().onGround()).release(FORWARD).release(SPRINT).ticks(5);
        modes(FlightMode.NONE);
        script.check("landed unhurt", () -> me().getHealth() >= health);

        script.look(0, 0).ticks(20);
        start();
        script.ticks(15);
        charge(0.19);
        script.ticks(6).shot("flight_low").hold(FORWARD).hold(SPRINT).ticks(30);
        charge(0.07);
        script.ticks(6).hold(V);
        measure("no boost any more", 20, 19, 21);
        script.shot("flight_last").release(V).look(180, -15).ticks(35).look(180, 0);
        charge(0);
        script.ticks(12).shot("flight_sink");
        measure("sinks", 12, 7, 11);
        modes(FlightMode.SINK);
        script.until("down", 200, () -> me().onGround()).release(FORWARD).release(SPRINT).ticks(5).check("down unhurt", () -> me().getHealth() >= health).shot("flight_down");
        modes(FlightMode.NONE);
        // The power cut of a sonic boom: down for two seconds, then it catches them.
        charge(1);
        script.ticks(3);
        start();
        script.ticks(15).hold(JUMP).ticks(40).release(JUMP).server("cut", player -> Forms.lock(player, 40)).ticks(15).shot("flight_cut");
        modes(FlightMode.SINK);
        script.ticks(45);
        modes(FlightMode.HOVER);
        return script.server("off", Forms::clear).ticks(10).check("sinks without the suit too", () -> FlightControl.mode(me()) != FlightMode.HOVER).ticks(5);
    }

    static void wear(Script script) {
        wear(script, FormType.STARLING);
    }

    /** Flown in the same way by the script of another suit. */
    static Script begin(Script own, FormType suit) {
        script = own;
        wear(own, suit);
        return own;
    }

    static void wear(Script script, FormType suit) {
        script.server("wear", player -> {
            Forms.clear(player);
            if (!Forms.wear(player, suit)) throw new IllegalStateException("refused");
            player.setGameMode(GameType.SURVIVAL);
            ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(FULL));
        });
    }

    static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    static double height() {
        return me().getY() - ground;
    }

    static void start() {
        script.hold(V).ticks(2).release(V);
        for (int i = 0; i < 6; i++) script.run("height", mc -> LOGGER.info("height {} speed {}", height(), mc.player.getDeltaMovement())).ticks(1);
    }

    static void charge(double share) {
        script.server("charge " + share, player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy((int) (FULL * share))));
    }

    /** The last ten of so many ticks. */
    static void measure(String name, int ticks, double least, double most) {
        script.ticks(ticks - 10).run("from", mc -> from = mc.player.position()).ticks(10).step(name, driver -> {
            double speed = me().position().distanceTo(from) * 2;
            LOGGER.info("{}: {} blocks/s, height {}, {}", name, speed, height(), FlightControl.mode(me()));
            if (speed < least || speed > most) throw new IllegalStateException(name + ": " + speed + " blocks/s");
            return true;
        });
    }

    static void still(String name) {
        measure(name, 25, 0, 0.3);
    }

    /** Both sides say the same. */
    static void modes(FlightMode mode) {
        script.check("flies like " + mode, () -> FlightControl.mode(me()) == mode).server("the server knows " + mode, player -> {
            FormState form = ModAttachments.form(player);
            if (form.flight() != mode) throw new IllegalStateException("the server says " + form.flight());
        });
    }

    /** Looks to the side step by step, as a mouse does. */
    static void turn(String picture, float yaw, int step) {
        for (int i = step; i <= Math.abs(yaw); i += step) {
            script.look(yaw == 90 ? 180 + i : i, 0).ticks(1);
            if (i >= Math.abs(yaw) / 2 && i < Math.abs(yaw) / 2 + step) script.shot(picture);
        }
    }

    private StarlingFlight() {}
}
