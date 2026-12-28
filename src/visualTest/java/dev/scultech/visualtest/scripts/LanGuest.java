package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link Lan}. */
public final class LanGuest {
    public static Script create() {
        return Lan.guest();
    }

    private LanGuest() {}
}
