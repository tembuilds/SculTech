package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;

/** {@link DedicatedSuit} with the SculTech suit: bash server.sh dedicatedScultech 0 */
public final class DedicatedScultech {
    public static Script create() {
        return DedicatedSuit.play(FormType.SCULTECH, 8_000_000, 40_000);
    }

    private DedicatedScultech() {}
}
