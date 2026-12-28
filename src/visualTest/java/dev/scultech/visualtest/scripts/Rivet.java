package dev.scultech.visualtest.scripts;

import static dev.scultech.visualtest.SculTechScript.freeze;

import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import dev.scultech.visualtest.Script;
import java.util.Optional;

public final class Rivet {
    public static Script create() {
        Script script = new Script().look(0, 0).hud(false).orbit(180, 8, 4);
        for (int frame : new int[] {0, 18, 26, 34, 44, 52, 54, 57, 60, 68, 72, 80, 84, 100, 106, 112, 119}) {
            script.server("freeze " + frame, player -> freeze(player, FormType.RIVET, SceneType.RIVET_DRESS, frame))
                    .ticks(4).shot(String.format("dress_%03d", frame));
        }
        script.server("worn", player -> ModAttachments.setForm(player, FormState.NONE.withWorn(Optional.of(FormType.RIVET)))).ticks(4)
                .shot("worn_front").orbit(140, 8, 3).ticks(2).shot("worn_side").orbit(20, 8, 3).ticks(2).shot("worn_back")
                .hold("key.forward").ticks(7).orbit(130, 8, 3).ticks(2).shot("worn_walk").release("key.forward")
                .hud(true).firstPerson(0, 10).ticks(4).shot("fp_worn")
                .run("no camera cuts", mc -> dev.scultech.ModConfig.CLIENT.cameraCuts.set(false));
        for (int frame : new int[] {66, 69, 71, 77, 80, 83, 90, 113, 119}) {
            script.server("freeze " + frame, player -> freeze(player, FormType.RIVET, SceneType.RIVET_DRESS, frame))
                    .ticks(4).shot(String.format("fp_dress_%03d", frame));
        }
        return script;
    }
}
