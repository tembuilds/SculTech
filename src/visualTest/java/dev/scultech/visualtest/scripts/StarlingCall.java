package dev.scultech.visualtest.scripts;

import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The Starling comes and goes: from outside, through one's own eyes, backwards, off a pad; then really flown: all poses and flames. */
public final class StarlingCall {
    private static final Vec3 FAR = new Vec3(14, 9, 26), PAD = new Vec3(3, 0, 5);
    private static final String V = "key.scultech.move", R = "key.scultech.strike", FORWARD = "key.forward", SPRINT = "key.sprint";

    public static Script create() {
        Script script = new Script().hud(false).look(0, 0).server("empty hands", player -> player.getInventory().clearContent());
        for (int frame : new int[] {6, 11, 18, 28, 31, 43, 52, 60, 71, 73}) call(script, "a_call_" + pad(frame), SceneType.STARLING_CALL, frame, FAR, 150, 6);
        for (int frame : new int[] {1, 4, 8, 13, 18, 24}) call(script, "b_leave_" + pad(frame), SceneType.STARLING_LEAVE, frame, FAR, 150, 6);
        script.server("backwards", player -> scene(player, SceneType.STARLING_CALL, 64, -2, FAR)).orbit(150, 8, 6).ticks(2).film("c_back", 5, 4).ticks(20)
                .server("walking", player -> scene(player, SceneType.STARLING_CALL, 0, 1, FAR)).hold(FORWARD).orbit(120, 8, 5).ticks(8).film("d_walk", 8, 8).release(FORWARD).ticks(10);
        script.command("tp @s 0.5 -60 0.5 0 0").command("setblock ~3 ~ ~5 scultech:gantry_pad").ticks(5);
        for (int frame : new int[] {0, 12, 30, 50}) call(script, "e_pad_" + pad(frame), SceneType.STARLING_CALL, frame, PAD, 75, 8);
        call(script, "e_pad_leave_18", SceneType.STARLING_LEAVE, 18, PAD, 75, 8);
        call(script, "e_pad_leave_28", SceneType.STARLING_LEAVE, 28, PAD, 75, 8);
        script.command("setblock ~3 ~ ~5 air").hud(true).firstPerson(0, 0).ticks(2);
        for (int frame : new int[] {4, 9, 12, 13, 15, 26, 30, 45, 70, 73, 74, 76, 78}) {
            script.server("call " + frame, player -> scene(player, SceneType.STARLING_CALL, frame, 0, FAR)).ticks(4).shot("f_eyes_" + pad(frame));
        }
        script.server("leave", player -> scene(player, SceneType.STARLING_LEAVE, 2, 0, FAR)).ticks(4).shot("f_eyes_leave_02")
                .server("leave", player -> scene(player, SceneType.STARLING_LEAVE, 8, 0, FAR)).ticks(4).shot("f_eyes_leave_08").hud(false);

        StarlingFlight.wear(script);
        script.command("tp @s 0.5 -60 0.5 0 0").look(0, 0).ticks(5).orbit(90, 5, 5).hold(V).ticks(3).release(V).ticks(4).shot("g_start").ticks(16).shot("h_hover_side")
                .orbit(150, 5, 4).ticks(2).shot("h_hover_front").orbit(20, 5, 4).ticks(2).shot("h_hover_back")
                .hold(FORWARD).orbit(90, 5, 5).ticks(12).shot("h_hover_ahead").hold(R).ticks(12).shot("i_laser_hover").look(0, -30).orbit(60, 5, 5).ticks(8).shot("i_laser_hover_up").look(0, 0)
                .hold(SPRINT).orbit(90, 5, 5).ticks(20).shot("i_laser_fly").release(R).ticks(16).shot("j_fly_side").orbit(150, 12, 5).ticks(2).shot("j_fly_front").orbit(10, 15, 5).ticks(2).shot("j_fly_back");
        script.look(0, -35).orbit(90, 0, 5).ticks(14).shot("j_fly_up").look(0, 0).ticks(12);
        turn(script, 0, 6, 14).orbit(10, 10, 5).shot("k_bank_right");
        turn(script, 84, 6, 6).orbit(150, 10, 5).shot("k_bank_right_front").ticks(12);
        script.hold(V).orbit(90, 5, 6).ticks(26).shot("l_boost_side").orbit(30, 15, 8).ticks(3).shot("l_boost_back").check("boosts", () -> mode() == FlightMode.BOOST).release(V)
                .look(120, 50).orbit(110, 5, 6).until("ground", 160, () -> Minecraft.getInstance().player.onGround()).release(FORWARD).release(SPRINT).orbit(75, 5, 4).film("m_landing", 7, 2).ticks(25).shot("m_stands");
        script.look(0, 0).hold(V).ticks(3).release(V).hold("key.jump").ticks(30).release("key.jump")
                .server("empty", player -> ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(0))).orbit(120, 5, 5).ticks(22).shot("n_sink");
        script.server("sword and colours", player -> {
            Forms.clear(player);
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
            player.getInventory().setSelectedSlot(0);
        }).ticks(20);
        call(script, "o_sword_call", SceneType.STARLING_CALL, 40, FAR, 150, 5);
        StarlingFlight.wear(script);
        script.server("colours", player -> ModAttachments.setForm(player, new dev.scultech.form.FormState(ModAttachments.form(player).host(), ModAttachments.form(player).genome(), Optional.of(FormType.STARLING),
                        Optional.empty(), 4, new dev.scultech.form.SuitPaint(0xFF2E7D6B, 0xFFC9A24A, 0xFF7CFFB0), false, java.util.List.of(), FormType.STARLING, FlightMode.NONE, false, 10, false, false)))
                .look(0, -10).orbit(120, 5, 4).ticks(5).hold(V).ticks(3).release(V).ticks(14).shot("o_sword_hover").hold(FORWARD).hold(SPRINT).ticks(25).shot("o_sword_fly").release(FORWARD).release(SPRINT);
        return script.server("off", Forms::clear).ticks(20);
    }

    private static FlightMode mode() {
        return dev.scultech.client.flight.FlightControl.mode(Minecraft.getInstance().player);
    }

    private static Script turn(Script script, int from, int step, int ticks) {
        for (int i = 1; i <= ticks; i++) script.look(from + i * step, 0).ticks(1);
        return script;
    }

    private static void call(Script script, String name, SceneType type, int frame, Vec3 from, float angle, float distance) {
        script.server(name, player -> scene(player, type, frame, 0, from)).orbit(angle, 10, distance).ticks(4).shot(name);
    }

    /** As if it came from there, seen from the player. */
    private static void scene(ServerPlayer player, SceneType type, float frame, float rate, Vec3 from) {
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.of(FormType.STARLING)).withScene(Optional.of(
                new Scene(type, player.level().getGameTime(), frame, rate, player.position().add(from), 0F, Optional.empty(), 5))));
    }

    private static String pad(int frame) {
        return String.format("%02d", frame);
    }

    private StarlingCall() {}
}
