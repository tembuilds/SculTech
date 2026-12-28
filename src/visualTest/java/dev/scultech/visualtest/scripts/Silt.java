package dev.scultech.visualtest.scripts;

import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Dummy;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerModelType;

/** The look of the SILT: from all sides, with less and less of a reserve, painted, and every step of coming out and going in, on wide and slim bodies. */
public final class Silt {
    private static final SuitPaint TEAL = new SuitPaint(0xFF2E7D6B, 0xFFC9A24A, 0xFF7CFFB0), RED = new SuitPaint(0xFF8E2A24, 0xFF2A2A2E, 0xFFFFC04A), WHITE = new SuitPaint(0xFFD8DCE0, 0xFF2D4E8C, 0xFF59C8FF);

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode spectator").command("tp @s 100.5 -59.4 96.9");
        for (int angle : new int[] {0, 180}) {
            s.run("reserve", mc -> {
                Dummy.clear(mc);
                int i = 0;
                for (int swarm : new int[] {10, 6, 3, 1, 0}) Dummy.add(mc, i, 98.1 + 1.2 * i++, 100.5, PlayerModelType.WIDE, SiltPoses.worn(swarm, SuitPaint.NONE, FlightMode.NONE), turned(angle));
            }).firstPerson(0, 5).ticks(8).shot("a_reserve_" + angle);
            s.run("paint", mc -> {
                Dummy.clear(mc);
                int i = 0;
                for (SuitPaint paint : new SuitPaint[] {TEAL, RED, WHITE}) for (int swarm : new int[] {10, 0}) Dummy.add(mc, i, 97.7 + 1.1 * i++, 100.5, i % 4 < 2 ? PlayerModelType.SLIM : PlayerModelType.WIDE, SiltPoses.worn(swarm, paint, FlightMode.NONE), turned(angle));
            }).ticks(8).shot("b_paint_" + angle);
        }
        // Near enough to see the pixels move.
        s.run("one", mc -> {
            Dummy.clear(mc);
            Dummy.add(mc, 0, 100.5, 98.9, PlayerModelType.WIDE, SiltPoses.worn(10, SuitPaint.NONE, FlightMode.NONE), turned(20));
        }).firstPerson(0, 4).ticks(6).film("c_alive", 4, 7);

        for (boolean out : new boolean[] {true, false}) for (int half = 0; half < 2; half++) for (int angle : new int[] {0, 150}) {
            int first = half;
            SceneType type = out ? SceneType.SILT_DEPLOY : SceneType.SILT_RETRACT;
            s.run("scene", mc -> {
                Dummy.clear(mc);
                for (int i = 0; i < 6; i++) Dummy.add(mc, i, 97.7 + 1.1 * i, 100.5, i % 2 == 0 ? PlayerModelType.WIDE : PlayerModelType.SLIM, scene(type, (first * 6 + i) * type.length / 12F + type.length / 24F), turned(angle));
            }).ticks(5).shot((out ? "d_deploy_" : "e_retract_") + angle + "_" + half);
        }
        s.run("nobody", Dummy::clear);
        firstPerson(s);
        return s;
    }

    private static java.util.function.Consumer<Dummy> turned(float angle) {
        return dummy -> {
            dummy.setYBodyRot(180F + angle);
            dummy.yBodyRotO = 180F + angle;
            dummy.setYHeadRot(180F + angle);
            dummy.yHeadRotO = 180F + angle;
        };
    }

    private static FormState scene(SceneType type, float frame) {
        Minecraft mc = Minecraft.getInstance();
        return SiltPoses.worn(10, SuitPaint.NONE, FlightMode.NONE).withScene(Optional.of(new Scene(type, mc.level.getGameTime(), frame, 0F, mc.player.position(), 0F, Optional.empty(), 1)));
    }

    /** Their own hands: bare, with a tool, with a map. Then the swarm running down the arm. */
    private static void firstPerson(Script s) {
        s.command("gamemode creative").command("tp @s 0.5 -60 0.5 0 0").hud(true).server("wear", player -> {
            player.getInventory().clearContent();
            Forms.clear(player);
            Forms.wear(player, FormType.SILT);
        }).firstPerson(0, 5).ticks(15).shot("f_hand").command("item replace entity @s weapon.mainhand with diamond_pickaxe").ticks(12).shot("f_tool")
                .command("item replace entity @s weapon.mainhand with filled_map").ticks(12).shot("f_map").firstPerson(0, 65).ticks(4).shot("f_map_down").firstPerson(0, 5).command("item replace entity @s weapon.mainhand with air").ticks(12)
                .server("low", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withNanobots(150))).ticks(40).shot("f_low");
        for (int frame : new int[] {10, 16, 22, 28, 30, 33, 35, 37}) s.server("frame " + frame, player -> Forms.rehearse(player, SceneType.SILT_DEPLOY, frame, 0F)).ticks(5).shot(String.format("g_own_out_%02d", frame));
        for (int frame : new int[] {1, 3, 6, 10}) s.server("frame " + frame, player -> Forms.rehearse(player, SceneType.SILT_RETRACT, frame, 0F)).ticks(5).shot(String.format("g_own_in_%02d", frame));
        s.server("off", Forms::clear).ticks(5);
    }

    private Silt() {}
}
