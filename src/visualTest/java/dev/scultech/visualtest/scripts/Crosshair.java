package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;

/** The marks around the crosshair at many sizes, in a black room so that they can be measured: bash tools/crosshair_check.sh afterwards. */
public final class Crosshair {
    /** Width, height, GUI scale. 0 = the whole screen. */
    private static final int[][] SIZES = {{1280, 720, 1}, {1280, 720, 2}, {1280, 720, 3}, {1366, 768, 1}, {1366, 768, 2}, {1366, 768, 3}, {1015, 603, 1}, {1015, 603, 2}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}};

    public static Script create() {
        Script script = new Script().hud(true).command("time set midnight").command("fill -6 -61 -6 6 -52 16 black_concrete hollow").command("tp @s 0.5 -60 0.5 0 0");
        Strands.form(script, FormType.HOWLER, Strands.VIOLET);
        script.command("summon husk 0.5 -60 6 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:20f,active_effects:[{id:\"invisibility\",duration:-1,show_particles:0b},{id:\"regeneration\",amplifier:9,duration:-1,show_particles:0b}]}")
                .firstPerson(0, 0).ticks(10);
        for (int[] at : SIZES) {
            size(script, at).shot("howler_range" + name(at));
            Strands.fresh(script);
            Strands.tap(script, Key.STRIKE);
            script.ticks(8).shot("howler_charge" + name(at)).ticks(14).command("kill @e[type=!player]")
                    .command("summon husk 0.5 -60 6 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:20f,active_effects:[{id:\"invisibility\",duration:-1,show_particles:0b}]}");
        }
        script.command("kill @e[type=!player]").command("tp @s 0.5 -60 0.5 0 0").ticks(25); // the blasts pushed them back
        Strands.form(script, FormType.GRAPPLER, Grappler.ROSE);
        script.command("summon husk 0.5 -60 5 {Silent:1b,PersistenceRequired:1b,Health:20f,active_effects:[{id:\"invisibility\",duration:-1,show_particles:0b},{id:\"slowness\",amplifier:9,duration:-1,show_particles:0b}]}").ticks(10);
        for (int[] at : SIZES) size(script, at).shot("grappler_range" + name(at));
        Strands.fresh(script);
        GrapplerFight.grab(script, 1);
        script.ticks(3).run("winds up", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(26);
        for (int[] at : SIZES) size(script, at).shot("grappler_throw" + name(at));
        return script.check("still held", () -> !Limbs.holds(Minecraft.getInstance().player).isEmpty()).run("throws", mc -> AbilityClient.key(Key.STRIKE, false, false)).run("a window again", mc -> {
            full(mc, false);
        }).ticks(3);
    }

    private static String name(int[] at) {
        return "_" + (at[0] == 0 ? "full" : at[0] + "x" + at[1]) + "_s" + at[2];
    }

    private static Script size(Script script, int[] at) {
        return script.run("size" + name(at), mc -> {
            full(mc, at[0] == 0);
            if (at[0] != 0) mc.getWindow().setWindowed(at[0], at[1]);
            mc.options.guiScale().set(at[2]);
            mc.resizeGui();
        }).ticks(4);
    }

    private static void full(Minecraft mc, boolean on) {
        if (mc.getWindow().isWindowFullscreen() != on) mc.getWindow().setFullscreen(on);
    }

    private Crosshair() {}
}
