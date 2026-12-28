package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

public final class SymbioteWorn {
    public static Script create() {
        Script script = Symbiote.start();
        Symbiote.worn(script);
        return script;
    }
}
