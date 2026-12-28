package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link LanStarling}. */
public final class LanStarlingGuest {
    public static Script create() {
        return LanStarling.guest();
    }

    private LanStarlingGuest() {}
}
