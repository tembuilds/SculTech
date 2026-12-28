package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.visualtest.Script;

/** All in first person. */
public final class GantryFirst {
    public static Script create() {
        return Gantry.begin().hud(true).run("no cuts", mc -> ModConfig.CLIENT.cameraCuts.set(false)).server("step on", player -> Gantry.stand(player, 0, 0)).firstPerson(0, 5).ticks(20)
                .server("toggle", Forms::toggle).ticks(1).film("first", 62, 2).ticks(5).server("off", Forms::toggle).ticks(1).film("firstoff", 31, 2);
    }
}
