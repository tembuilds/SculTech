package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;

/** {@link SiltFlight} with the SculTech suit: does it fly, and as fast as it should? */
public final class ScultechFlight {
    public static Script create() {
        return SiltFlight.fly(FormType.SCULTECH, 8_000_000, 9, 30, 54);
    }

    private ScultechFlight() {}
}
