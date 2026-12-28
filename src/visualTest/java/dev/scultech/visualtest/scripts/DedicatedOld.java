package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** An old world on a dedicated server: bash server.sh dedicatedOld 0 WORLD */
public final class DedicatedOld {
    public static Script create() {
        return Dedicated.old();
    }

    private DedicatedOld() {}
}
