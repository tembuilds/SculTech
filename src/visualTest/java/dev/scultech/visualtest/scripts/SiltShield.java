package dev.scultech.visualtest.scripts;

import dev.scultech.form.SuitModule;
import dev.scultech.visualtest.Script;
import java.util.List;

/** The shield of the Nano Combat Kit, looking all ways: from their own eyes, from before and from beside. */
public final class SiltShield {
    public static Script create() {
        Script s = new Script().hud(true).command("tp @s 0.5 -60 0.5 0 0").server("wear", player -> SiltModules.wear(player, List.of(SuitModule.NANO_COMBAT))).ticks(10).firstPerson(0, 0).hold("key.use").ticks(15);
        for (int yaw : new int[] {0, 45, 90, 180, 250}) {
            s.firstPerson(yaw, 0).ticks(12).shot("own_" + yaw);
            for (int side : new int[] {0, 90, 180}) s.orbit(side, 10, 4).ticks(4).shot("out_" + yaw + "_" + side);
        }
        for (int pitch : new int[] {-60, 60}) s.firstPerson(120, pitch).ticks(12).shot("own_pitch_" + pitch).orbit(90, 10, 4).ticks(4).shot("out_pitch_" + pitch);
        return s.release("key.use").ticks(10);
    }

    private SiltShield() {}
}
