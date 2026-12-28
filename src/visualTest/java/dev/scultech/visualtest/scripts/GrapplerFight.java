package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormType;
import dev.scultech.form.Upgrade;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;

/** Strike, both slams, grab, two at once, throw: from outside and through the eyes of the Grappler. */
public final class GrapplerFight {
    public static Script create() {
        Script script = new Script().look(0, 0).hud(false).command("tp @s 0.5 -60 0.5 0 0").command("time set midnight").command("effect give @s night_vision infinite 0 true");
        Strands.form(script, FormType.GRAPPLER, Grappler.ROSE, Upgrade.LONG_REACH, Upgrade.HEAVY_CATCH, Upgrade.WRECKER, Upgrade.DOUBLE_GRASP);
        mob(script, 5);
        script.orbit(120, 14, 7).ticks(6);
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.film("strike", 6, 1).command("kill @e[type=!player]").ticks(20).look(0, 35);
        Strands.fresh(script);
        Strands.special(script);
        script.film("ground_slam", 9, 1).release("key.sneak").ticks(5).look(0, 0);

        mob(script, 5);
        script.ticks(3).hud(true).firstPerson(0, 0).ticks(3).shot("fp_in_range");
        Strands.fresh(script);
        grab(script, 1);
        script.film("fp_grab", 5, 1).ticks(8).shot("fp_held");
        mob(script, 6);
        script.ticks(3);
        grab(script, 2);
        script.ticks(12).shot("fp_two").hud(false).orbit(200, 12, 9).ticks(2).shot("two_front").orbit(20, 14, 7).ticks(2).shot("two_back");
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.film("smash_two", 7, 2).hud(true).firstPerson(0, -8).run("hold", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(18).shot("fp_wind_up")
                .run("let go", mc -> AbilityClient.key(Key.STRIKE, false, false)).film("fp_throw", 6, 2).check("thrown", () -> Limbs.holds(Minecraft.getInstance().player).isEmpty()).ticks(10).command("kill @e[type=!player]").ticks(20);

        mob(script, 4);
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.film("fp_strike", 6, 1).firstPerson(0, 0).ticks(10);
        Strands.fresh(script);
        grab(script, 1);
        script.ticks(10);
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.film("fp_smash", 8, 2).hud(false).orbit(110, 12, 7).ticks(2).shot("held_side");
        Strands.special(script);
        script.release("key.sneak").ticks(10).check("set down", () -> Limbs.holds(Minecraft.getInstance().player).isEmpty()).command("kill @e[type=!player]").firstPerson(0, 40).ticks(20);
        Strands.fresh(script);
        Strands.special(script);
        script.film("fp_ground_slam", 7, 1).release("key.sneak");
        return script;
    }

    /** With a mind of its own, or it could not be grabbed. */
    private static void mob(Script script, int z) {
        script.command("summon minecraft:husk 0.5 -60 " + z + " {Silent:1b,PersistenceRequired:1b,Health:20f}");
    }

    static void grab(Script script, int expected) {
        script.run("hold the key", mc -> AbilityClient.key(Key.STRIKE, true, false)).until("holds " + expected, 20, () -> Limbs.holds(Minecraft.getInstance().player).size() == expected)
                .run("let go of the key", mc -> AbilityClient.key(Key.STRIKE, false, false));
    }

    private GrapplerFight() {}
}
