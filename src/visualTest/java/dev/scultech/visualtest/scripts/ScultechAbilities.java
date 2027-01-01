package dev.scultech.visualtest.scripts;

import dev.scultech.ability.Abilities;
import dev.scultech.ability.Sculk;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Both arms of the SculTech suit by key, in survival: tendril, blast, both fusion abilities, the nanoforge, and the split HUD with them. */
public final class ScultechAbilities {
    private static final String V = "key.scultech.move", R = "key.scultech.strike";

    public static Script create() {
        Script s = new Script().hud(true).command("gamerule natural_health_regeneration false").command("gamerule mob_drops false").command("tp @s 0.5 -60 0.5 0 0").command("fill -8 -60 24 9 -50 24 minecraft:deepslate_bricks").look(0, 0);
        StarlingFlight.begin(s, FormType.SCULTECH);
        full(s).ticks(20).firstPerson(0, 0).ticks(3).shot("hud_full");
        // Tendril: a small one comes, a wall pulls.
        husk(s, 0, 12).firstPerson(0, 0).ticks(2).hold(V).ticks(1).release(V).ticks(4).shot("tendril_own").ticks(3).orbit(150, 10, 5).ticks(4).shot("tendril_front").ticks(8).orbit(40, 10, 5).ticks(3).shot("tendril_held")
                .check("it came", () -> charge() < 95F).command("kill @e[type=husk]").ticks(30);
        full(s).firstPerson(0, -8).hold(V).ticks(1).release(V).ticks(14).orbit(60, 10, 5).ticks(2).shot("tendril_wall").until("at the wall", 60, () -> me().getZ() > 20).ticks(20).shot("tendril_arrived")
                .until("down", 100, () -> me().onGround()).command("tp @s 0.5 -60 0.5 0 0").ticks(10);
        // Blast: nothing happens before the key comes up.
        husk(full(s), 0, 8).firstPerson(0, 0).hold(V).ticks(8).shot("blast_breath_own").ticks(20).shot("blast_full_own").check("waits for the key", () -> charge() > 95F).orbit(160, 8, 4).ticks(3).shot("blast_full")
                .release(V).ticks(4).shot("blast_front").check("paid", () -> charge() < 75F).ticks(16).command("kill @e[type=husk]").ticks(40);
        // Crossfire: both keys, tapped.
        for (int i = 0; i < 5; i++) s.command("summon husk " + (2 * i - 4) + ".5 -60 9.5 {Rotation:[180f,0f],PersistenceRequired:1b,NoAI:1b,Health:90f,attributes:[{id:\"minecraft:max_health\",base:90.0}]}"); // they live through it
        full(s).firstPerson(0, 0).ticks(5).hold(R).ticks(3).check("the beam at once", () -> CutterBeam.on(me())).hold(V).ticks(3).check("no beam while both are held", () -> !CutterBeam.on(me())).release(R).release(V).ticks(5).shot("crossfire_own").ticks(9).shot("crossfire_own_2")
                .check("paid", () -> charge() < 65F && Abilities.remaining(me(), Abilities.CROSSFIRE) > 0).orbit(155, 15, 6).ticks(4).shot("crossfire_front").orbit(30, 20, 6).ticks(6).shot("crossfire_back").ticks(40).command("kill @e[type=husk]").ticks(40);
        // Confluence: both held, in the air.
        for (int i = 0; i < 5; i++) husk(s, 3 * i - 6, 7);
        full(s).hold("key.jump").ticks(1).release("key.jump").ticks(2).hold("key.jump").ticks(1).release("key.jump").ticks(12).firstPerson(0, 20).check("flies", () -> me().getAbilities().flying).hold(R).hold(V).ticks(16).shot("fusion_charge_own").orbit(160, 8, 4).ticks(3).shot("fusion_charge").ticks(16).release(R).release(V).ticks(6).check("paid", () -> charge() < 10F).shot("confluence_front").firstPerson(0, 20).ticks(4).shot("confluence_own").orbit(30, 25, 8).ticks(4).shot("confluence_pull")
                .until("over", 60, () -> !dev.scultech.ability.SuitAbility.rooted(me())).ticks(2).shot("confluence_burst").ticks(26).shot("confluence_risen").check("they rose", () -> me().level().getEntities(me(), me().getBoundingBox().inflate(20)).stream().anyMatch(e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive()));
        // The nanoforge, and the sculk half without FE.
        full(s).command("kill @e[type=husk]").hold("key.sneak").until("lands", 60, () -> me().onGround()).release("key.sneak").ticks(5).firstPerson(0, 0).hold("key.attack").ticks(1).release("key.attack").ticks(4).shot("blade_own").orbit(150, 8, 4).ticks(2).hold("key.attack").ticks(1).release("key.attack").ticks(4).shot("blade")
                .hold("key.use").ticks(10).shot("shield").firstPerson(0, 0).ticks(3).shot("shield_own").release("key.use").ticks(20);
        return s.server("no FE", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(0))).ticks(20).shot("hud_no_power").check("the sculk goes on", () -> Sculk.ready(me())).hold(V).ticks(1).release(V).ticks(6).shot("tendril_no_power")
                .server("off", Forms::clear).ticks(5);
    }

    private static Script husk(Script s, int x, int z) {
        return s.command("summon husk " + x + ".5 -60 " + z + ".5 {Rotation:[180f,0f],PersistenceRequired:1b,NoAI:1b}");
    }

    private static Script full(Script s) {
        return s.server("full", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(8_000_000).withHeat(0F).withCharge(100F)));
    }

    private static float charge() {
        return ModAttachments.vitals(me()).charge();
    }

    private static LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    private ScultechAbilities() {}
}
