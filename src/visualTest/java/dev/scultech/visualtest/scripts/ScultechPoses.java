package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

/** {@link SiltPoses} with the SculTech suit. */
public final class ScultechPoses {
    public static Script create() {
        return SiltPoses.scultech();
    }

    private ScultechPoses() {}
}
