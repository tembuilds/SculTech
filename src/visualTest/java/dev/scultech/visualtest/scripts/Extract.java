package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Implanting;
import dev.scultech.form.SuitPaint;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;

/** A painted SILT comes out, seen by the player it lived in, and goes in again: twice as fast, from the item and in its colours. */
public final class Extract {
    public static Script create() {
        Script script = Fabricator.begin().hud(true).run("cuts", mc -> ModConfig.CLIENT.cameraCuts.set(true)).server("host", player -> {
            Fabricator.stock(player);
            Fabricator.stand(player, 1.6, 1);
            Forms.host(player, FormType.SILT, 0);
        }).firstPerson(90, 20).ticks(5).server("paint", player -> {
            Fabricator.table(player).paint(player, SuitPaint.Channel.PRIMARY, 0xFF8A2F2A);
            Fabricator.table(player).paint(player, SuitPaint.Channel.GLOW, 0xFF4FD8FF);
        }).ticks(5);
        Implant.lie(script).film("out", 21, 10).ticks(12).check("out", () -> !Implanting.hosts(Minecraft.getInstance().player)).shot("done");
        return Implant.lie(script).film("again", 20, 10).ticks(16).check("in", () -> Implanting.hosts(Minecraft.getInstance().player));
    }

    private Extract() {}
}
