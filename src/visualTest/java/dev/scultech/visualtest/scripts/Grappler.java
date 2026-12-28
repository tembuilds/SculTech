package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.form.Upgrade;
import dev.scultech.visualtest.Script;
import dev.scultech.visualtest.SculTechScript;

/** The Grappler: how it looks, how it comes and goes, its upgrades. Fighting: GrapplerFight, climbing: GrapplerClimb, building: GrapplerBuild. */
public final class Grappler {
    static final int ROSE = 0xFF6FA0;

    public static Script create() {
        Script script = Strands.start(FormType.GRAPPLER, ROSE, Upgrade.LONG_REACH, Upgrade.HEAVY_CATCH, Upgrade.SWIFT_CLIMB, Upgrade.WRECKER, Upgrade.DOUBLE_GRASP);
        script.orbit(30, 10, 4.5F).film("idle", 6, 8).hud(true).firstPerson(0, 0).ticks(5).shot("fp_idle");
        Strands.tree(script);
        for (int frame : new int[] {3, 6, 9, 12}) script.hud(false).orbit(20, 10, 3.6F).server("retract " + frame, player -> SculTechScript.freeze(player, FormType.GRAPPLER, SceneType.SYMBIOTE_RETRACT, frame)).ticks(3).shot(String.format("retract_%03d", frame));
        for (int frame = 18; frame <= 50; frame += 4) growing(script, "manifest", SceneType.SYMBIOTE_MANIFEST, frame);
        for (int frame = 1; frame <= 19; frame += 3) growing(script, "fold", SceneType.SYMBIOTE_RETRACT, frame);
        return script;
    }

    /** Calls the tentacles, or sends them away. */
    static Script twice(Script script) {
        return script.hold("key.jump").ticks(1).release("key.jump").ticks(1).hold("key.jump").ticks(1).release("key.jump").ticks(1);
    }

    static Script once(Script script) {
        return script.hold("key.jump").ticks(2).release("key.jump");
    }

    private static void growing(Script script, String name, SceneType scene, int frame) {
        script.hud(false).orbit(25, 10, 3.8F).server(name + " " + frame, player -> SculTechScript.freeze(player, FormType.GRAPPLER, scene, frame)).ticks(3).shot(String.format("%s_%03d", name, frame));
    }

    private Grappler() {}
}
