package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.scripts.StarlingFlight.me;
import static dev.scultech.visualtest.scripts.StarlingFlight.measure;
import static dev.scultech.visualtest.scripts.StarlingFlight.modes;
import static dev.scultech.visualtest.scripts.StarlingFlight.still;

import dev.scultech.client.ability.CutterBeam;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;

/** The SILT, or another suit, flown with keys, in survival: how fast, and how its swarm looks on the way, at the laser, at a hit and when the power is gone. */
public final class SiltFlight {
    private static final String V = "key.scultech.move", R = "key.scultech.strike", FORWARD = "key.forward", SPRINT = "key.sprint";

    public static Script create() {
        return fly(FormType.SILT, 4_000_000, 8, 26, 46);
    }

    /** @param hover the speeds it has to reach, blocks per second */
    static Script fly(FormType suit, int energy, double hover, double fly, double boost) {
        boolean twin = suit == FormType.SCULTECH; // its V belongs to the sculk arm: twice jump to take off, sprint once more to boost
        Script s = new Script().hud(true).command("gamerule natural_health_regeneration false").command("tp @s 0.5 -60 -60.5 0 0").command("fill -8 -60 -45 9 -45 -45 minecraft:deepslate_bricks").look(0, 0);
        StarlingFlight.begin(s, suit);
        s.server("full", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(energy))).ticks(20).firstPerson(0, 0).ticks(3).hold(R).ticks(12).shot("laser_own").check("on", () -> CutterBeam.on(me()))
                .orbit(40, 12, 4).ticks(12).shot("laser_outside").orbit(150, 5, 4).ticks(20).shot("laser_front").firstPerson(0, 0).until("too hot", 200, () -> !CutterBeam.on(me())).ticks(6).shot("laser_hot").release(R).ticks(60);
        (twin ? s.look(180, 0).hold("key.jump").ticks(1).release("key.jump").ticks(2).hold("key.jump").ticks(1).release("key.jump") : s.look(180, 0).hold(V).ticks(2).release(V)).ticks(twin ? 3 : 18);
        if (twin) s.hold("key.jump").ticks(15).release("key.jump").ticks(20); // up, as far as the other suits are thrown
        s.firstPerson(180, 0).ticks(2).shot("hover_own");
        modes(FlightMode.HOVER);
        still("hangs still");
        for (int angle : new int[] {20, 160, 270}) s.orbit(angle, 5, 4).ticks(3).shot("hover_" + angle);
        s.firstPerson(180, 0).hold(FORWARD);
        measure("hover ahead", 25, hover * 0.92, hover * 1.06);
        s.hold(SPRINT);
        measure("fly", 40, fly * 0.93, fly * 1.04);
        modes(FlightMode.FLY);
        for (int angle : new int[] {30, 90, 200}) s.orbit(angle, 10, 5).ticks(3).shot("fly_" + angle);
        for (int angle : new int[] {40, 330}) s.orbit(angle, 30, 2.2F).ticks(3).shot("fly_near_" + angle);
        (twin ? s.firstPerson(180, 0).release(SPRINT).ticks(3) : s.firstPerson(180, 0)).hold(twin ? SPRINT : V);
        measure("boost", 35, boost * 0.94, boost * 1.04);
        modes(FlightMode.BOOST);
        s.shot("boost_own");
        for (int angle : new int[] {25, 90, 180}) s.orbit(angle, 12, 7).ticks(4).shot("boost_" + angle);
        s.release(V).release(SPRINT).release(FORWARD).firstPerson(180, 0).ticks(40);
        still("stops");
        s.orbit(200, 5, 3).ticks(3).server("hit", player -> player.hurtServer(player.level(), player.level().damageSources().generic(), 40F)).ticks(5).film("hit", 3, 3).ticks(10)
                .firstPerson(180, 0).server("empty", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(0))).ticks(8);
        modes(FlightMode.SINK);
        s.orbit(200, 5, 4).ticks(6).shot("sink").until("down", 300, () -> me().onGround()).ticks(10).shot("down");
        return s.server("off", Forms::clear).ticks(5);
    }

    private SiltFlight() {}
}
