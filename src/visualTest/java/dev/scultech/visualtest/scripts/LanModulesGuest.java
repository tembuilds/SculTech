package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link LanModules}. */
public final class LanModulesGuest {
    public static Script create() {
        return LanModules.watch();
    }

    private LanModulesGuest() {}
}
