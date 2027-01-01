package dev.scultech.visualtest.scripts;

import dev.scultech.form.FormType;
import dev.scultech.visualtest.Script;

/** {@link SiltItem} with the SculTech suit. */
public final class ScultechItem {
    public static Script create() {
        return SiltItem.show(FormType.SCULTECH);
    }

    private ScultechItem() {}
}
