package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.wear;

import dev.scultech.ModConfig;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;

/** The blast of the repulsor: by day and night, from inside and outside, into a wall and into a creature. */
public final class Repulsor {
    private static Script script;

    public static Script create() {
        script = new Script().run("the hard case", mc -> mc.options.improvedTransparency().set(true));
        script.command("kill @e[type=!minecraft:player]").command("tp @s 0.5 -60 0.5 0 0").command("time set midnight")
                .command("fill 3 -60 6 8 -55 6 minecraft:stone_bricks").command("fill -8 -60 52 8 -50 52 minecraft:smooth_stone");
        mob("zombie", 0.5, 45);
        mob("zombie", -4.5, 7);
        script.server("wear", player -> {
            ModAttachments.setForm(player, FormState.NONE);
            wear(player, FormType.RIVET);
        }).ticks(5);
        for (String time : new String[] {"noon", "midnight"}) {
            script.command("time set " + time).hud(true).firstPerson(0, 1).ticks(3);
            shot(time + "_fp_far", true);
            script.firstPerson(-40, 5).ticks(2);
            shot(time + "_fp_wall", false);
            script.firstPerson(36, 5).ticks(2);
            shot(time + "_fp_mob", false);
            script.hud(false).look(-40, 5).orbit(35, 12, 4).ticks(2);
            shot(time + "_wall", true);
            script.look(36, 5).orbit(-30, 10, 3.5F).ticks(2);
            shot(time + "_mob", true);
        }
        script.command("time set noon").run("calm", mc -> ModConfig.CLIENT.lessFlashing.set(true));
        script.look(-40, 5).orbit(35, 12, 4).ticks(2);
        shot("calm_wall", true);
        script.run("not calm", mc -> ModConfig.CLIENT.lessFlashing.set(false));
        return script;
    }

    /** A tap, then a full charge. */
    private static void shot(String name, boolean late) {
        fresh();
        key(true);
        script.ticks(2);
        key(false);
        script.film(name + "_tap", late ? 5 : 3, 1).ticks(15);
        fresh();
        key(true);
        script.ticks(11).shot(name + "_half").ticks(12).shot(name + "_loaded");
        key(false);
        script.film(name + "_full", late ? 10 : 4, 1).ticks(15).command("tp @s 0.5 -60 0.5").ticks(1);
    }

    private static void key(boolean down) {
        script.run("strike", mc -> AbilityClient.key(Key.STRIKE, down, false));
    }

    private static void mob(String type, double x, double z) {
        script.command("summon minecraft:" + type + " " + x + " -60 " + z + " {NoAI:1b,Silent:1b,Invulnerable:0b,PersistenceRequired:1b,Rotation:[180f,0f],"
                + "Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:knockback_resistance\",base:1.0}],equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}");
    }

    private static void fresh() {
        script.server("fresh", player -> ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(FormType.RIVET, FormType.RIVET.capacity))).ticks(2)
                .run("no toasts", mc -> mc.gui.toastManager().clear());
    }

    private Repulsor() {}
}
