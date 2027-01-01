package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;

/** The other half of {@link LanScultech}. */
public final class LanScultechGuest {
    public static Script create() {
        return LanSuit.watch(FormType.SCULTECH);
    }

    private LanScultechGuest() {}
}
