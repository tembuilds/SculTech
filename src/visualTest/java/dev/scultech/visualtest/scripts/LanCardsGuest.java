package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** The other half of {@link LanCards}. */
public final class LanCardsGuest {
    public static Script create() {
        return LanCards.watch();
    }

    private LanCardsGuest() {}
}
