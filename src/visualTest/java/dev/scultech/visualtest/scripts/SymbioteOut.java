package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

public final class SymbioteOut {
    public static Script create() {
        Script script = Symbiote.start();
        Symbiote.out(script);
        return script;
    }
}
