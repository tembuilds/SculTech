package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.visualtest.Script;

/** Undressing, refusal and ejection from outside. */
public final class GantryOff {
    public static Script create() {
        return Gantry.begin().run("cuts", mc -> ModConfig.CLIENT.cameraCuts.set(false)).server("step on", player -> Gantry.stand(player, 0, 0)).orbit(200, 8, 3.4F).ticks(20)
                .server("dressed", player -> { Gantry.pad(player).release(player); Forms.wear(player, FormType.RIVET); }).ticks(5)
                .server("off", Forms::toggle).ticks(1).film("undress", 31, 2).ticks(10)
                .server("host", player -> Forms.host(player, FormType.REAVER, 0x7A1FA2)).ticks(5).server("refuse", Forms::toggle).ticks(1).film("refuse", 18, 2)
                .server("nobody", player -> Forms.host(player, null, 0)).server("away", player -> { Forms.wear(player, FormType.RIVET); Gantry.stand(player, 0, 3); }).ticks(10)
                .server("eject", Forms::toggle).ticks(1).film("eject", 13, 2);
    }
}
