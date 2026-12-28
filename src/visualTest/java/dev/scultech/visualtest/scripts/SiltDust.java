package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterBeam;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.form.Implanting;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;

/** The stream of dust of a SILT: on a wall, on a husk, into the air and at night, as built and painted, from their own eyes and from outside. */
public final class SiltDust {
    private static final String R = "key.scultech.strike";

    public static Script create() {
        Script s = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").command("fill -8 -60 12 9 -52 12 minecraft:deepslate_bricks").server("wear", player -> SiltModules.wear(player, List.of())).ticks(10).firstPerson(0, 0).ticks(5);
        s.hold(R).film("start", 4, 1).ticks(10).film("wall_own", 2, 3).check("on", SiltDust::on).orbit(50, 12, 5).ticks(3).film("wall_out", 3, 2).look(35, 0).ticks(3).shot("wall_turned").orbit(150, 5, 4).ticks(3).shot("front").release(R).ticks(4).check("off", () -> !on());
        SiltModules.husk(s, 0.5, 8.5);
        s.look(0, 0).orbit(70, 10, 7).ticks(80).run("calm heat", mc -> {}).hold(R).ticks(12).film("husk_out", 3, 3).server("it is slow", player -> {
            var husks = player.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, player.getBoundingBox().inflate(20));
            if (husks.stream().noneMatch(husk -> husk.hasEffect(MobEffects.SLOWNESS) && husk.getHealth() < 100F && !husk.isOnFire())) throw new IllegalStateException("not slowed");
            if (ModAttachments.vitals(player).nanobots() >= 1_500) throw new IllegalStateException("free of charge");
        }).firstPerson(0, 5).ticks(5).shot("husk_own").release(R).command("kill @e[type=minecraft:husk]").command("time set midnight").ticks(70);
        s.server("painted", player -> {
            var implant = Implanting.current(player);
            Gantry.paint(implant, SuitPaint.Channel.PRIMARY, 0xB02020);
            Gantry.paint(implant, SuitPaint.Channel.SECONDARY, 0xE0B030);
            Gantry.paint(implant, SuitPaint.Channel.GLOW, 0x40E0FF);
            Implanting.change(player, implant);
        }).look(0, 0).orbit(60, 12, 5).ticks(5).hold(R).ticks(12).shot("night_painted").firstPerson(0, -30).ticks(4).shot("air_own").release(R).command("time set day").ticks(70)
                .run("calm", mc -> ModConfig.CLIENT.lessFlashing.set(true)).firstPerson(0, 0).hold(R).ticks(15).shot("calm").until("too hot", 200, () -> !on()).ticks(4).shot("hot").release(R).run("not calm", mc -> ModConfig.CLIENT.lessFlashing.set(false));
        return s.ticks(3);
    }

    private static boolean on() {
        return CutterBeam.on(Minecraft.getInstance().player);
    }

    private SiltDust() {}
}
