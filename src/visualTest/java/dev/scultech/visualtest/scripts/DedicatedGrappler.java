package dev.scultech.visualtest.scripts;

import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.AbilityClient.Key;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Everything the Grappler does, on a real dedicated server: bash server.sh dedicatedGrappler 0 */
public final class DedicatedGrappler {
    private static Script script;

    public static Script create() {
        script = new Script().hud(true).run("no pause", mc -> mc.options.pauseOnLostFocus = false).check("not singleplayer", () -> Minecraft.getInstance().getSingleplayerServer() == null);
        say("time set midnight");
        say("gamerule advance_time false");
        say("tp @s 0.5 -60 0.5 0 0");
        say("scultech form grappler");
        script.until("worn", 100, () -> ModAttachments.form(mc().player).ready() && ModAttachments.form(mc().player).wears(FormType.GRAPPLER)).firstPerson(0, 0);
        say("gamemode survival");
        husk();
        Strands.tap(script, Key.STRIKE);
        script.ticks(4).shot("server_strike").ticks(20);
        GrapplerFight.grab(script, 1);
        script.ticks(12).shot("server_held");
        Strands.tap(script, Key.STRIKE);
        script.ticks(25).check("still held after the slam", () -> Limbs.holds(mc().player).size() == 1).run("winds up", mc -> AbilityClient.key(Key.STRIKE, true, false)).ticks(16)
                .run("throws", mc -> AbilityClient.key(Key.STRIKE, false, false)).ticks(6).check("thrown", () -> Limbs.holds(mc().player).isEmpty()).shot("server_thrown").ticks(20);
        say("kill @e[type=husk]");
        script.firstPerson(0, 40).ticks(5);
        Strands.special(script);
        script.ticks(3).shot("server_ground_slam").release("key.sneak").ticks(10).firstPerson(0, 0);

        say("setblock 0 -59 9 stone");
        say("item replace entity @s weapon with bricks 3");
        script.ticks(5).hold("key.use").ticks(1).release("key.use").until("placed from afar", 40, () -> block(8) == Blocks.BRICKS).ticks(5).check("one used", () -> mc().player.getMainHandItem().getCount() == 2).shot("server_placed");
        say("item replace entity @s weapon with iron_pickaxe");
        script.ticks(5).hold("key.attack").until("starts", 10, () -> SiltModules.grab(mc())).until("broken from afar", 80, () -> SiltModules.grab(mc()) && block(8) == Blocks.AIR).release("key.attack").ticks(10);

        say("fill -4 -60 5 4 -52 5 stone_bricks");
        say("fill -4 -52 -4 4 -52 4 oak_planks");
        say("tp @s 0.5 -60 3.5 0 0");
        script.ticks(5).hold("key.forward").ticks(20).check("not by themselves", () -> !Limbs.hangs(mc().player));
        Grappler.twice(script).until("climbs", 40, () -> Limbs.hangs(mc().player)).until("high up", 100, () -> mc().player.getY() > -55.5).release("key.forward").orbit(50, 5, 5).ticks(100)
                .check("the server lets them hang", () -> Limbs.hangs(mc().player) && mc().player.getY() > -56).shot("server_hang").check("no damage", () -> mc().player.getHealth() >= 20F);
        Grappler.twice(script).until("let go", 60, () -> !Limbs.hangs(mc().player) && mc().player.onGround());
        return script.run("/stop", mc -> mc.player.connection.sendCommand("stop"));
    }

    private static void husk() {
        say("summon husk 0.5 -60 5 {Silent:1b,PersistenceRequired:1b,Health:20f}");
    }

    private static Block block(int z) {
        return mc().level.getBlockState(new BlockPos(0, -59, z)).getBlock();
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void say(String command) {
        script.run("/" + command, mc -> mc.player.connection.sendCommand(command)).ticks(3);
    }

    private DedicatedGrappler() {}
}
