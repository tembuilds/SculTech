package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.scripts.AbilityCards.*;

import dev.scultech.ability.Mirror;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** The two ability cards of the SILT: a cloud of dust, and the copy. */
public final class AbilityCardsSilt {
    public static Script create() {
        Script s = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").look(0, 0).server("wear", player -> silt(player)).ticks(20).shot("silt_locked");
        s.server("dust", player -> silt(player, SuitModule.DUST_FORM)).ticks(8).shot("dust_ready");
        s.command("fill -4 -60 6 4 -55 9 minecraft:stone").ticks(3);
        press(s).film("dust_own", 6, 3).server("a hit", player -> {
            if (player.hurtServer(player.level(), player.damageSources().generic(), 5F)) throw new IllegalStateException("dust was hit");
        }).hold("key.forward").until("in the wall", 60, () -> Minecraft.getInstance().player.getZ() > 7).release("key.forward").ticks(12).check("it stays in there", () -> inWall()).shot("dust_in_wall")
                .hold("key.attack").hold("key.use").ticks(8).release("key.attack").release("key.use").check("no digging", () -> !Minecraft.getInstance().level.getBlockState(new BlockPos(0, -59, 9)).isAir())
                .orbit(70, 10, 5).ticks(3).shot("dust_wall_out").firstPerson(0, 0).hold("key.forward").until("behind it", 60, () -> Minecraft.getInstance().player.getZ() > 13).release("key.forward")
                .hold("key.jump").ticks(10).release("key.jump").check("up", () -> Minecraft.getInstance().player.getY() > -58).shot("dust_behind").orbit(70, 10, 5).film("dust_out", 4, 3).firstPerson(180, 10)
                .hold("key.forward").until("in it again", 60, () -> Minecraft.getInstance().player.getZ() < 8.5).release("key.forward")
                .until("the last seconds", 200, () -> dust() > 0F && dust() < 50F).film("dust_last", 4, 6).until("over", 60, () -> dust() <= 0F).ticks(6).check("out of the wall", () -> !inWall()).shot("dust_reformed")
                .check("not hurt", () -> Minecraft.getInstance().player.getHealth() == Minecraft.getInstance().player.getMaxHealth())
                .command("fill -4 -60 6 4 -55 9 minecraft:air").command("tp @s 0.5 -60 0.5 0 0").firstPerson(0, 0).ticks(4).server("again", player -> silt(player, SuitModule.DUST_FORM)).ticks(8);
        press(s).ticks(10);
        press(s).ticks(5).check("no dust", () -> dust() <= 0F).shot("dust_ended");
        s.server("mirror", player -> silt(player, SuitModule.MIRROR_SWARM)).command("tp @s 0.5 -60 0.5 0 0").firstPerson(0, 5).ticks(10);
        s.command("summon minecraft:husk 3.5 -60 7.5 {Silent:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}").ticks(2);
        press(s).film("mirror_own", 6, 3).check("a copy", () -> copies() == 1).command("tp @s -2.5 -60 -1.5 -40 5").firstPerson(-40, 5).ticks(3).shot("mirror_beside").film("mirror_husk", 4, 10).orbit(-120, 10, 5).ticks(2).shot("mirror_both")
                .until("it bursts", 160, () -> copies() == 0).film("mirror_burst", 4, 1).check("it hurts", () -> hurt(4)).check("nobody hit the player", () -> Minecraft.getInstance().player.getHealth() == Minecraft.getInstance().player.getMaxHealth());
        return s.command("kill @e[type=minecraft:husk]").server("off", Forms::clear).ticks(5);
    }

    private static float dust() {
        return dev.scultech.client.ability.AbilityEffects.dustLeft(Minecraft.getInstance().player.getId(), 0F);
    }

    private static boolean inWall() {
        var player = Minecraft.getInstance().player;
        return !player.level().noBlockCollision(player, player.getBoundingBox().deflate(0.01));
    }

    private static int copies() {
        return Minecraft.getInstance().level.getEntitiesOfClass(Mirror.class, Minecraft.getInstance().player.getBoundingBox().inflate(20)).size();
    }

    private AbilityCardsSilt() {}
}
