package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

public final class SymbioteCradle {
    public static Script create() {
        Script script = Symbiote.start();
        Symbiote.cradle(script);
        return script;
    }
}
