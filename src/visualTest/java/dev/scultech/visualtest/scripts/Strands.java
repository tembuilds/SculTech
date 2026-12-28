package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;
import static dev.scultech.visualtest.SculTechScript.wear;

import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Growth;
import dev.scultech.form.Host;
import dev.scultech.form.SceneType;
import dev.scultech.form.Strain;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import java.util.Optional;

/** Howler and Brood: how they look, what they do, and what is on the screen. The scripts are Howler and Brood. */
public final class Strands {
    static final int VIOLET = 0xB06CFF, GREEN = 0x9BE03C;

    private Strands() {}

    static Script start(FormType type, int colour, Upgrade... upgrades) {
        Script script = new Script().look(0, 0).hud(false).run("needs its own pipelines", mc -> mc.options.improvedTransparency().set(true));
        form(script, type, colour, upgrades);
        String n = type.getSerializedName();
        script.orbit(180, 6, 2.7F).ticks(30).shot("worn_a_front").orbit(215, 6, 2.7F).ticks(2).shot("worn_b_right").orbit(145, 6, 2.7F).ticks(2).shot("worn_c_left").orbit(90, 4, 2.7F).ticks(2)
                .shot("worn_d_side").orbit(25, 12, 2.9F).ticks(2).shot("worn_e_back").hold("key.forward").ticks(9).orbit(125, 6, 2.9F).ticks(2).shot("worn_f_walk").release("key.forward").ticks(10)
                .hold("key.sneak").ticks(8).orbit(140, 6, 2.7F).ticks(1).shot("worn_g_sneak").release("key.sneak").ticks(6);
        for (int frame : new int[] {14, 24, 38, 45, 48}) {
            script.orbit(160, 6, 3.2F).server("manifest " + frame, player -> freeze(player, type, SceneType.SYMBIOTE_MANIFEST, frame)).ticks(3).shot(String.format("manifest_%s_%03d", n, frame));
        }
        script.command("tp @s 0.5 -60 0.5 0 0");
        form(script, type, colour, upgrades);
        return script;
    }

    static void form(Script script, FormType type, int colour, Upgrade... upgrades) {
        script.server("wear " + type, player -> {
            Growth growth = new Growth(List.of(upgrades), 5_000, java.util.Arrays.stream(upgrades).filter(Upgrade::last).findFirst());
            ModAttachments.setForm(player, FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(Strain.of(type), 1, colour, growth))));
            wear(player, type);
            ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(type, type.capacity));
        }).ticks(6);
    }

    /** No cooldowns, full. */
    static void fresh(Script script) {
        script.server("fresh", player -> ModAttachments.form(player).worn().ifPresent(type -> ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(type, type.capacity)))).ticks(2)
                .run("no toasts", mc -> mc.gui.toastManager().clear());
    }

    static void mob(Script script, String type, double x, double z, int yaw) {
        script.command("summon minecraft:" + type + " " + (x + 0.5) + " -60 " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + yaw + "f,0f]}");
    }

    static void tap(Script script, Key key) {
        script.run(key + " down", mc -> AbilityClient.key(key, true, false)).ticks(1).run(key + " up", mc -> AbilityClient.key(key, false, false));
    }

    static void special(Script script) {
        script.hold("key.sneak").ticks(4).run("special", mc -> AbilityClient.key(Key.STRIKE, true, true)).ticks(1).run("special", mc -> AbilityClient.key(Key.STRIKE, false, false));
    }

    static void tree(Script script) {
        script.hud(true).firstPerson(0, 0).tap("key.scultech.upgrades").ticks(6).shot("tree").run("close", mc -> mc.gui.setScreen(null)).ticks(2);
    }

}
