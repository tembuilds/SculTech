package dev.scultech.visualtest.scripts;

import dev.scultech.ModConfig;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SceneType;
import dev.scultech.visualtest.Script;

/** The scene as the player sees it: camera cuts on, first person before and after. */
public final class GantryScene {
    public static Script create() {
        return Gantry.begin().hud(true).run("cuts", mc -> ModConfig.CLIENT.cameraCuts.set(true)).server("step on", player -> Gantry.stand(player, 0, 0)).firstPerson(0, 5).ticks(20)
                .server("toggle", Forms::toggle).ticks(1).film("scene", 42, 3).ticks(5).server("off", Forms::toggle).ticks(1).film("off", 23, 3);
    }
}
