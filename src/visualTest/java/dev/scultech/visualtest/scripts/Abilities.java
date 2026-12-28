package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.wear;

import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Genome;
import dev.scultech.form.Host;
import dev.scultech.form.Strain;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.Optional;

/** Every ability at its best moment. Keys are pressed through AbilityClient.key, as the HUD does. */
public final class Abilities {
    private static Script script;

    public static Script create() {
        script = new Script().hud(false).run("needs its own pipelines", mc -> mc.options.improvedTransparency().set(true));
        rivet();
        symbiote();
        return script;
    }

    private static void rivet() {
        reset();
        script.command("time set midnight").command("fill -8 -60 22 8 -52 22 minecraft:smooth_stone");
        mob("zombie", 0, 8, 180);
        mob("zombie", 0.5, 12, 180);
        form(FormType.RIVET, null);
        script.look(0, 2).orbit(150, 8, 3.2F);
        down(Key.STRIKE, false).ticks(12).shot("lance_charge_half").ticks(10).shot("lance_charge_full");
        up(Key.STRIKE).orbit(120, 12, 7).ticks(1).shot("lance_charged_side_1").ticks(1).shot("lance_charged_side_2").ticks(3).shot("lance_charged_side_3").ticks(15);
        fresh();
        script.orbit(25, 14, 5);
        tap(Key.STRIKE).ticks(1).shot("lance_tap_back").ticks(15).hud(true).firstPerson(0, 2).ticks(3);
        fresh();
        tap(Key.STRIKE).ticks(1).shot("fp_lance_tap").ticks(2).shot("fp_lance_tap_late").ticks(16);
        fresh();
        down(Key.STRIKE, false).ticks(22).shot("fp_lance_charge");
        up(Key.STRIKE).ticks(1).shot("fp_lance_charged").ticks(2).shot("fp_lance_charged_late").ticks(16);
        script.hud(false).orbit(140, 8, 6);
        fresh();
        down(Key.MOVE, false).ticks(14).shot("leap_crouch");
        up(Key.MOVE).ticks(2).shot("leap_start").ticks(6).shot("leap_up").until("landed", 100, () -> net.minecraft.client.Minecraft.getInstance().player.onGround())
                .shot("leap_land").ticks(2).shot("leap_land_2").ticks(20).command("gamemode survival");
        fresh();
        script.server("hot", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withHeat(95))).orbit(30, 12, 4);
        tap(Key.STRIKE).ticks(3).shot("overheat_1").ticks(4).shot("overheat_2").command("gamemode creative").ticks(20).hud(true);
    }

    private static void symbiote() {
        reset();
        script.command("time set noon").hud(false);
        form(FormType.REAVER, Strain.REAVER);
        mob("husk", 2.6, 2.4, 180);
        mob("pillager", 0, 4, 180);
        mob("husk", -2.6, 2.4, 180);
        script.look(0, 5).orbit(180, 30, 7).ticks(3);
        tap(Key.STRIKE).film("lash_front", 8, 1).ticks(15);
        fresh();
        script.hud(true).firstPerson(0, 5).ticks(3);
        tap(Key.STRIKE).film("fp_lash", 6, 1).ticks(20);
        // The wall of the first half is still there, 22 blocks away.
        script.command("kill @e[type=!minecraft:player]").command("fill -8 -60 22 8 -48 22 minecraft:smooth_stone").look(0, -18).hud(false).orbit(90, 10, 9).ticks(3);
        fresh();
        down(Key.MOVE, false).film("tendril_block", 5, 2).ticks(4).shot("tendril_block_late").ticks(12).orbit(50, 0, 5).ticks(1).shot("tendril_hang");
        up(Key.MOVE).ticks(2).shot("tendril_release").ticks(20).command("tp @s 0.5 -60 0.5 0 0");
        fresh();
        script.hud(true).firstPerson(0, -18).ticks(4);
        down(Key.MOVE, false).film("fp_tendril", 5, 2);
        up(Key.MOVE).ticks(20).command("tp @s 0.5 -60 0.5 0 0").hud(false).look(0, 0);
        script.command("summon minecraft:zombie 0.5 -60 12 {Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:movement_speed\",base:0.0}],equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}");
        fresh();
        script.orbit(100, 12, 8).ticks(5);
        tap(Key.MOVE).film("tendril_mob", 8, 2).ticks(10).command("kill @e[type=!minecraft:player]");
        // Too heavy: the player goes there.
        mob("iron_golem", 0, 14, 180);
        fresh();
        script.orbit(70, 12, 8);
        down(Key.MOVE, false).film("tendril_heavy", 8, 2);
        up(Key.MOVE).ticks(10).command("kill @e[type=!minecraft:player]").command("tp @s 0.5 -60 0.5 0 0").command("gamemode survival");
        script.command("summon minecraft:pig 0.5 -60 4 {NoAI:1b,Silent:1b,Health:1f}")
                .server("hurt", player -> player.setHealth(10F)).orbit(140, 12, 5);
        fresh();
        tap(Key.STRIKE).ticks(2).film("feast", 4, 2).ticks(5).command("gamemode creative").command("kill @e[type=!minecraft:player]");

        reset();
        form(FormType.STALKER, Strain.STALKER);
        mob("iron_golem", 0, 6, 0);
        script.look(0, 0).orbit(100, 10, 7).ticks(3);
        tap(Key.STRIKE).film("pounce", 7, 1).ticks(10).command("kill @e[type=!minecraft:player]").command("tp @s 0.5 -60 0.5 0 0");
        script.command("fill -4 -60 2 4 -48 2 minecraft:deepslate_bricks").look(0, 0).orbit(50, 5, 4.5F).ticks(3);
        fresh();
        script.hold("key.forward").ticks(16).shot("cling_climb").ticks(3).shot("cling_climb_2").ticks(3).release("key.forward").hold("key.sneak").ticks(10)
                .shot("cling_hold").release("key.sneak").ticks(25).command("fill -4 -60 2 4 -48 2 minecraft:air");

        reset();
        script.command("time set midnight");
        form(FormType.STALKER, Strain.STALKER);
        mob("cow", -4, 9, 90);
        mob("zombie", 3, 14, 180);
        mob("spider", 6, 7, 120);
        script.command("fill -1 -60 10 7 -56 10 minecraft:stone").hud(true).firstPerson(0, 8).ticks(4);
        script.run("echo", mc -> AbilityClient.key(Key.MOVE, true, true)).ticks(4).shot("fp_echo_ring").ticks(4).shot("fp_echo_ring_2").ticks(20).shot("fp_echo_outline")
                .ticks(150).shot("fp_echo_over").hud(false).orbit(30, 35, 14);
        fresh();
        script.run("echo", mc -> AbilityClient.key(Key.MOVE, true, true)).ticks(6).shot("echo_ring").ticks(30);
    }

    private static void reset() {
        script.command("kill @e[type=!minecraft:player]").command("fill -10 -60 -4 10 -46 24 minecraft:air").command("tp @s 0.5 -60 0.5 0 0");
    }

    private static void mob(String type, double x, double z, int yaw) {
        script.command("summon minecraft:" + type + " " + (x + 0.5) + " -60 " + z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + yaw + "f,0f]}");
    }

    private static void form(FormType type, Strain strain) {
        script.server("wear " + type, player -> {
            ModAttachments.setForm(player, strain == null ? FormState.NONE
                    : FormState.NONE.withHost(Host.SYMBIOTE, Optional.of(new Genome(strain, 1, Genome.DEFAULT_COLOUR))));
            wear(player, type);
            ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(type, type.capacity));
        }).ticks(5);
    }

    /** No cooldowns, no heat, full. */
    private static void fresh() {
        script.server("fresh", player -> ModAttachments.form(player).worn().ifPresent(type ->
                ModAttachments.setVitals(player, Vitals.EMPTY.withAmount(type, type.capacity)))).ticks(2)
                .run("no toasts", mc -> mc.gui.toastManager().clear());
    }

    private static Script down(Key key, boolean sneaking) {
        return script.run(key + " down", mc -> AbilityClient.key(key, true, sneaking));
    }

    private static Script up(Key key) {
        return script.run(key + " up", mc -> AbilityClient.key(key, false, false));
    }

    private static Script tap(Key key) {
        down(key, false).ticks(2);
        return up(key);
    }
}
