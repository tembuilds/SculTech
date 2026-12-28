package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;
import static dev.scultech.visualtest.SculTechScript.wear;

import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** The Starling worn: from all sides, beside a Rivet from the same places, walking, painted, in first person, half closed, and its icons. */
public final class Starling {
    public static Script create() {
        Script script = new Script().look(0, 0).hud(false).orbit(180, 8, 3).server("wear", player -> dress(player, FormType.STARLING, SuitPaint.NONE)).ticks(6);
        around(script, "a_starling");
        script.hold("key.forward").ticks(7).orbit(125, 8, 3).ticks(2).shot("b_walk").release("key.forward").ticks(10)
                .server("rivet", player -> dress(player, FormType.RIVET, SuitPaint.NONE)).ticks(4);
        around(script, "c_rivet");
        script.server("paint", player -> dress(player, FormType.STARLING, new SuitPaint(0xFF2E7D6B, 0xFFC9A24A, 0xFF7CFFB0))).ticks(4)
                .orbit(150, 8, 3).ticks(2).shot("d_painted_front").orbit(25, 8, 3).ticks(2).shot("d_painted_back")
                .server("plain", player -> dress(player, FormType.STARLING, SuitPaint.NONE));
        for (int frame : new int[] {24, 48, 76}) {
            script.server("call " + frame, player -> freeze(player, FormType.STARLING, SceneType.STARLING_CALL, frame)).orbit(155, 8, 3).ticks(4).shot(String.format("e_call_%02d", frame));
        }
        return script.server("worn", player -> wear(player, FormType.STARLING)).hud(true).firstPerson(0, 10).ticks(12).shot("f_first_person")
                .server("icons", player -> {
                    for (int sections = 0; sections <= 8; sections++) {
                        ItemStack suit = new ItemStack(Gantry.STARLING_SUIT.get());
                        suit.set(ModComponents.SUIT, SuitData.core(FormType.STARLING).withSections(sections));
                        player.getInventory().setItem(sections, suit);
                    }
                }).ticks(12).shot("g_icons");
    }

    private static void around(Script script, String name) {
        for (int angle : new int[] {180, 145, 90, 30, 0}) script.orbit(angle, 8, 3).ticks(3).shot(String.format("%s_%03d", name, angle));
    }

    private static void dress(ServerPlayer player, FormType suit, SuitPaint paint) {
        Forms.wear(player, null);
        Forms.wear(player, suit); // with a full charge, so its lights are on
        player.getInventory().clearContent();
        ItemStack stack = Gantry.sample(suit);
        if (paint.primary() != 0) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(paint.primary() & 0xFFFFFF));
        stack.set(ModComponents.SUIT_COLOURS, new SuitPaint.Accents(paint.secondary(), paint.glow()));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(stack, false));
    }
}
