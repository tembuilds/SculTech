package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.scripts.Silt.turned;

import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitPaint;
import dev.scultech.visualtest.Dummy;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;

/** The look of the SculTech suit: from all sides, near, painted, every step of both ways, on wide and slim bodies, and from inside. */
public final class Scultech {
    private static final SuitPaint[] PAINTS = {SuitPaint.NONE, new SuitPaint(0xFF2E7D6B, 0xFFC9A24A, 0xFF7CFFB0), new SuitPaint(0xFF8E2A24, 0xFF2A2A2E, 0xFFFF5040), new SuitPaint(0xFFD8DCE0, 0xFF2D4E8C, 0xFF59C8FF)};

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 100.5 -59.4 97.3").firstPerson(0, 5).ticks(60);
        s.run("sides", mc -> {
            Dummy.clear(mc);
            int i = 0;
            for (int angle : new int[] {0, 90, 180, 270}) Dummy.add(mc, i, 98.7 + 1.2 * i++, 100.5, i % 2 == 0 ? PlayerModelType.SLIM : PlayerModelType.WIDE, worn(SuitPaint.NONE), turned(angle));
        }).ticks(8).shot("a_sides");
        for (int angle : new int[] {0, 180}) s.run("paint", mc -> {
            Dummy.clear(mc);
            for (int i = 0; i < PAINTS.length; i++) Dummy.add(mc, i, 98.7 + 1.2 * i, 100.5, i % 2 == 0 ? PlayerModelType.SLIM : PlayerModelType.WIDE, worn(PAINTS[i]), turned(angle));
        }).ticks(8).shot("b_paint_" + angle);
        s.command("tp @s 100.5 -60.5 96.7");
        for (int angle : new int[] {0, 45, -45, 180, 135, -135}) s.run("near", mc -> {
            Dummy.clear(mc);
            Dummy.add(mc, 0, 100.5, 99.3, PlayerModelType.WIDE, worn(SuitPaint.NONE), turned(angle));
        }).ticks(6).shot("c_near_" + angle);
        s.film("c_alive", 4, 6);
        s.command("tp @s 100.5 -59.4 97.3");
        for (boolean out : new boolean[] {true, false}) for (int half = 0; half < 2; half++) for (int angle : new int[] {0, 150}) {
            int first = half;
            SceneType type = out ? SceneType.SCULTECH_DEPLOY : SceneType.SCULTECH_RETRACT;
            s.run("scene", mc -> {
                Dummy.clear(mc);
                for (int i = 0; i < 6; i++) Dummy.add(mc, i, 97.7 + 1.1 * i, 100.5, i % 2 == 0 ? PlayerModelType.WIDE : PlayerModelType.SLIM, scene(type, (first * 6 + i + 0.5F) * type.length / 12F), turned(angle));
            }).ticks(5).shot((out ? "d_deploy_" : "e_retract_") + angle + "_" + half);
        }
        s.run("fuse", mc -> {
            Dummy.clear(mc);
            for (int i = 0; i < 6; i++) Dummy.add(mc, i, 97.7 + 1.1 * i, 100.5, PlayerModelType.WIDE, scene(SceneType.SCULTECH_DEPLOY, new float[] {40, 42, 44, 45.9F, 47, 49}[i]), turned(0));
        }).ticks(5).shot("d_fuse").run("nobody", Dummy::clear);

        s.command("gamemode creative").command("tp @s 0.5 -60 0.5 0 0").hud(true).server("wear", player -> {
            player.getInventory().clearContent();
            Forms.clear(player);
            Forms.wear(player, FormType.SCULTECH);
        }).firstPerson(0, 5).ticks(15).shot("f_right").command("item replace entity @s weapon.mainhand with diamond_pickaxe").ticks(12).shot("f_tool")
                .command("item replace entity @s weapon.mainhand with filled_map").ticks(12).firstPerson(0, 65).ticks(4).shot("f_map").firstPerson(0, 5).command("item replace entity @s weapon.mainhand with air")
                .run("left", mc -> hand(mc, HumanoidArm.LEFT)).ticks(15).shot("f_left").run("right", mc -> hand(mc, HumanoidArm.RIGHT)).ticks(10);
        for (int frame : new int[] {28, 32, 36, 41, 44, 46, 48}) s.server("frame " + frame, player -> Forms.rehearse(player, SceneType.SCULTECH_DEPLOY, frame, 0F)).ticks(5).shot(String.format("g_own_out_%02d", frame));
        for (int frame : new int[] {1, 3, 6, 12}) s.server("frame " + frame, player -> Forms.rehearse(player, SceneType.SCULTECH_RETRACT, frame, 0F)).ticks(5).shot(String.format("g_own_in_%02d", frame));
        return s.server("off", Forms::clear).ticks(5);
    }

    private static void hand(Minecraft mc, HumanoidArm side) {
        mc.options.mainHand().set(side);
        mc.options.broadcastOptions();
    }

    private static FormState worn(SuitPaint paint) {
        return SiltPoses.fused(paint, FlightMode.NONE);
    }

    private static FormState scene(SceneType type, float frame) {
        Minecraft mc = Minecraft.getInstance();
        return worn(SuitPaint.NONE).withScene(Optional.of(new Scene(type, mc.level.getGameTime(), frame, 0F, mc.player.position(), 0F, Optional.empty(), 1)));
    }

    private Scultech() {}
}
