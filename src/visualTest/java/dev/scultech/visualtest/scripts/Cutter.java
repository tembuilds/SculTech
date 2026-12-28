package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/** The laser of the Starling: own eyes and outside, on a wall, on a zombie until it dies, in flight, until the vents open. */
public final class Cutter {
    private static final String R = "key.scultech.strike", V = "key.scultech.move";

    public static Script create() {
        Script script = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").command("time set midnight").command("fill -8 -60 9 8 -52 9 minecraft:deepslate_bricks").look(0, 0);
        StarlingFlight.wear(script);
        script.ticks(5).firstPerson(0, 0).ticks(3).hold(R).ticks(2).check("seen at once", () -> CutterBeam.on(me())).shot("cutter_fp_start").ticks(10).film("cutter_fp_wall", 3, 2)
                .server("the server too", player -> {
                    if (!ModAttachments.form(player).cutting()) throw new IllegalStateException("not cutting");
                }).look(20, -10).ticks(4).shot("cutter_fp_side").release(R).ticks(3).check("off", () -> !CutterBeam.on(me())).ticks(60)
                .look(0, 0).orbit(40, 12, 4).ticks(2).hold(R).ticks(12).film("cutter_wall", 3, 2).orbit(150, 5, 4).ticks(1).shot("cutter_front").release(R).ticks(70);
        script.command("summon minecraft:zombie 2.5 -60 6.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:20f,equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}")
                .look(-20, 5).orbit(-50, 12, 4).ticks(5).hold(R).ticks(8).film("cutter_mob", 4, 6)
                .until("it dies", 60, () -> me().level().getEntitiesOfClass(Mob.class, new AABB(me().blockPosition()).inflate(20), Mob::isAlive).isEmpty()).shot("cutter_dead").release(R).ticks(80);
        script.run("calm", mc -> ModConfig.CLIENT.lessFlashing.set(true)).look(-30, 0).orbit(40, 12, 4).ticks(2).hold(R).ticks(30).shot("cutter_calm").release(R)
                .run("not calm", mc -> ModConfig.CLIENT.lessFlashing.set(false)).ticks(70);
        script.server("painted", player -> ModAttachments.setForm(player, withGlow(player, 0xFF35E07A))).ticks(3).hold(R).ticks(20).shot("cutter_painted").release(R)
                .server("bare", player -> ModAttachments.setForm(player, withGlow(player, 0))).command("time set noon").ticks(70);
        script.firstPerson(0, 25).hold(V).ticks(2).release(V).ticks(25).hold(R).hold("key.right").ticks(15).film("cutter_flying", 3, 1).orbit(60, 10, 5).ticks(2).film("cutter_flying_outside", 3, 1)
                .hold(V).ticks(4).check("a boost ends it", () -> !CutterBeam.on(me())).release(V).ticks(5).check("and it needs a new press", () -> !CutterBeam.on(me())).release("key.right").release(R).ticks(30);
        return script.firstPerson(180, 20).ticks(60).hold(R).ticks(3).check("on", () -> CutterBeam.on(me())).until("too hot", 200, () -> !CutterBeam.on(me())).ticks(4).shot("cutter_hot").check("still flying", () -> me().getAbilities().flying)
                .ticks(70).check("off until pressed again", () -> !CutterBeam.on(me())).release(R).ticks(2).hold(R).ticks(3).check("ready again", () -> CutterBeam.on(me())).release(R)
                .hold("key.sneak").ticks(3).hold(R).ticks(2).check("sneaking only means down up here", () -> CutterBeam.on(me())).release(R).release("key.sneak").ticks(3).server("off", Forms::clear).ticks(5);
    }

    private static dev.scultech.form.FormState withGlow(net.minecraft.server.level.ServerPlayer player, int glow) {
        var form = ModAttachments.form(player);
        return new dev.scultech.form.FormState(form.host(), form.genome(), form.worn(), form.scene(), form.vigor(), new SuitPaint(0, 0, glow), form.stowed(), form.modules(), form.suit(), form.flight(), form.cutting(), form.swarm(), form.shield(), form.dust());
    }

    private static net.minecraft.client.player.LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    private Cutter() {}
}
