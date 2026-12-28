package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** Being watched by a machine that does not want to be caught watching. Then close-ups. */
public final class GantryIdle {
    public static Script create() {
        return Gantry.begin().server("in front", player -> Gantry.stand(player, 0, 3)).firstPerson(100, 0).ticks(50).firstPerson(180, -10).ticks(3).shot("idle_watching")
                .firstPerson(-153.5F, -20.5F).film("idle_caught", 9, 6)
                .firstPerson(180, 20).ticks(4).shot("idle_pad").firstPerson(180, -30).ticks(4).shot("idle_up")
                .server("beside", player -> Gantry.stand(player, 3.6, 1.6)).firstPerson(125, 5).ticks(20).shot("idle_side")
                .server("behind", player -> Gantry.stand(player, 1.5, -3)).firstPerson(10, 0).ticks(20).shot("idle_behind");
    }
}
