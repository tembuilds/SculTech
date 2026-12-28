package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

public final class SymbioteOwnEyes {
    public static Script create() {
        Script script = Symbiote.start();
        Symbiote.eyes(script);
        return script;
    }
}
