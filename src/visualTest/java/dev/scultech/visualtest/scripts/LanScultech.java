package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;

/** {@link LanSuit} with the SculTech suit: bash lan.sh lanScultech lanScultechGuest */
public final class LanScultech {
    public static Script create() {
        return LanSuit.host(FormType.SCULTECH);
    }

    private LanScultech() {}
}
