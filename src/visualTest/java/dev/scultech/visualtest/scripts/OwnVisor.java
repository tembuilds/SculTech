package dev.scultech.visualtest.scripts;



import dev.scultech.form.BodyPart;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.SceneType;
import dev.scultech.visualtest.Script;
import java.util.Locale;

/** Every way in and out of every suit and symbiote, seen through one's own eyes while the head closes. In one session, so each comes right after another. */
public final class OwnVisor {
    private static void look(Script s, FormType form, SceneType scene) {
        int lock = Math.max(4, scene.lock(BodyPart.HEAD));
        for (int frame : scene == SceneType.STARLING_LEAVE || scene == SceneType.SILT_RETRACT ? new int[] {2, 4} : new int[] {lock - 1, lock + 2}) {
            s.server(scene + " " + frame, player -> {
                        if (!form.isTech()) Forms.host(player, form, Genome.DEFAULT_COLOUR);
                        if (!Forms.rehearse(player, scene, frame, 0F)) throw new IllegalStateException("refused");
                    }).ticks(4)
                    .shot(String.format(Locale.ROOT, "%s_%s_%03d", form.getSerializedName(), scene.getSerializedName(), frame));
        }
        s.server("off", Forms::clear).ticks(2);
    }

    public static Script create() {
        Script s = new Script().hud(true).command("gamemode survival").firstPerson(0, 5).ticks(5);
        look(s, FormType.STARLING, SceneType.STARLING_CALL);
        for (FormType symbiote : new FormType[] {FormType.REAVER, FormType.STALKER, FormType.HOWLER, FormType.BROOD, FormType.GRAPPLER}) {
            look(s, symbiote, SceneType.SYMBIOTE_MANIFEST);
            look(s, symbiote, SceneType.SYMBIOTE_RETRACT);
        }
        look(s, FormType.REAVER, SceneType.SYMBIOTE_FIRST_BOND);
        look(s, FormType.RIVET, SceneType.RIVET_UNFOLD);
        look(s, FormType.RIVET, SceneType.RIVET_EJECT);
        look(s, FormType.SILT, SceneType.SILT_DEPLOY);
        look(s, FormType.SILT, SceneType.SILT_RETRACT);
        look(s, FormType.STARLING, SceneType.STARLING_LEAVE);
        look(s, FormType.REAVER, SceneType.SYMBIOTE_MANIFEST);
        return s;
    }

    private OwnVisor() {}
}
