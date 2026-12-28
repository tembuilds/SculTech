package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link LanSilt}. */
public final class LanSiltGuest {
    public static Script create() {
        return LanSilt.watch();
    }

    private LanSiltGuest() {}
}
