package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link LanSuit}. */
public final class LanSuitGuest {
    public static Script create() {
        return LanSuit.watch(dev.scultech.form.FormType.SILT);
    }

    private LanSuitGuest() {}
}
