package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link LanNodes}. */
public final class LanNodesGuest {
    public static Script create() {
        return LanNodes.asGuest();
    }

    private LanNodesGuest() {}
}
