package dev.scultech.visualtest.scripts;

import dev.scultech.ability.Broodling;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.form.FormType;
import dev.scultech.form.Upgrade;
import dev.scultech.visualtest.Script;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;

/** The Brood: body, creatures from the ground up, the giant, and the display beside the hotbar. */
public final class Brood {
    public static Script create() {
        Script script = Strands.start(FormType.BROOD, Strands.GREEN, Upgrade.ARCHERS, Upgrade.BIGGER_BROOD, Upgrade.BEHEMOTH);
        script.look(0, 0).orbit(20, 10, 3F).ticks(3);
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.ticks(3).shot("open_back").ticks(3).shot("open_back_2").orbit(100, 12, 5).ticks(4).shot("rising").ticks(12).check("one came", () -> count() == 1).orbit(200, 8, 5).ticks(3).shot("zombie");
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.ticks(25).check("two", () -> count() == 2).shot("zombie_and_skeleton");
        Strands.fresh(script);
        Strands.special(script);
        script.ticks(8).orbit(150, 12, 8).shot("behemoth_rising").release("key.sneak").ticks(24).check("three", () -> count() == 3).shot("all_front").orbit(210, 10, 7).ticks(2).shot("all_front_2").orbit(30, 14, 8).ticks(2).shot("all_back");
        script.hud(true).firstPerson(0, 10).ticks(4).shot("fp_hud").command("kill @e[type=item]");
        // They go for what the player hits.
        script.command("summon minecraft:iron_golem 0.5 -60 3 {NoAI:1b,Silent:1b}").ticks(3).firstPerson(0, 5).tap("key.attack").ticks(40).shot("fp_fight").hud(false).orbit(70, 14, 8).ticks(10).film("fight", 4, 5)
                .command("kill @e[type=iron_golem]").ticks(20);
        Strands.tree(script);
        script.server("retract", player -> dev.scultech.form.Forms.wear(player, null)).ticks(6).check("all gone", () -> count() == 0).hud(true).firstPerson(0, 0).ticks(2).shot("gone");
        return script;
    }

    private static long count() {
        return StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false).filter(e -> e instanceof Broodling && e.isAlive()).count();
    }
}
