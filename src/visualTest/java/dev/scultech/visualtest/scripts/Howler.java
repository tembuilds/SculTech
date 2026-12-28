package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.form.Upgrade;
import dev.scultech.visualtest.Script;
import dev.scultech.visualtest.SculTechScript;

/** The Howler: body, blast, Resonance, Hush, Keen Ears and the ring around the crosshair. */
public final class Howler {
    public static Script create() {
        Script script = Strands.start(FormType.HOWLER, Strands.VIOLET, Upgrade.RESONANCE);
        Strands.mob(script, "husk", 0, 9, 180);
        Strands.mob(script, "husk", 4, 11, 180);
        Strands.mob(script, "husk", -3, 13, 180);
        script.look(0, 0).orbit(165, 6, 2.8F).ticks(3);
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.ticks(5).shot("charge_half").ticks(7).shot("charge_full").ticks(3).shot("blast_front").orbit(75, 10, 9);
        Strands.fresh(script);
        Strands.tap(script, Key.STRIKE);
        script.ticks(13).film("blast_side", 8, 1).ticks(10).hud(true).firstPerson(0, 0).ticks(4);
        script.command("effect give @e[type=husk] instant_damage 1 1");
        Strands.fresh(script);
        script.shot("fp_in_range");
        Strands.tap(script, Key.STRIKE);
        script.ticks(4).shot("fp_charge").ticks(9).film("fp_blast", 6, 1).ticks(12).shot("fp_cooldown");
        script.command("kill @e[type=!minecraft:player]").firstPerson(0, 0).ticks(3).shot("fp_nothing");
        // Something that walks, seen through a wall.
        script.command("time set midnight").command("fill -4 -60 6 6 -57 6 minecraft:stone").command("summon minecraft:cow 2.5 -60 10 {Silent:1b}").command("summon minecraft:zombie -1.5 -60 9 {Silent:1b,NoAI:1b}")
                .command("effect give @e[type=cow] levitation 1 0").ticks(12).shot("keen_ears").ticks(60).command("kill @e[type=!minecraft:player]").command("fill -4 -60 6 6 -57 6 minecraft:air").command("time set noon");
        Strands.form(script, FormType.HOWLER, Strands.VIOLET, Upgrade.HUSH);
        script.hud(false).orbit(30, 28, 14);
        Strands.special(script);
        script.ticks(8).shot("hush").release("key.sneak").ticks(4);
        Strands.tree(script);
        for (int frame = 18; frame <= 57; frame += 3) growing(script, "grow", SceneType.SYMBIOTE_MANIFEST, frame);
        for (int frame = 1; frame <= 19; frame += 2) growing(script, "fold", SceneType.SYMBIOTE_RETRACT, frame);
        return script.run("up", mc -> AbilityClient.key(Key.STRIKE, false, false));
    }

    private static void growing(Script script, String name, SceneType scene, int frame) {
        script.hud(false).orbit(35, 12, 3.4F).server(name + " " + frame, player -> SculTechScript.freeze(player, FormType.HOWLER, scene, frame)).ticks(3).shot(String.format("%s_%03d", name, frame));
    }
}
