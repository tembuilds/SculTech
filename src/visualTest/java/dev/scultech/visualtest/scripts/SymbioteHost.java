package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

public final class SymbioteHost {
    public static Script create() {
        Script script = Symbiote.start();
        Symbiote.host(script);
        return script;
    }
}
