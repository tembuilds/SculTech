package dev.scultech.visualtest.scripts;

import dev.scultech.visualtest.Script;

public final class SymbioteLive {
    public static Script create() {
        Script script = Symbiote.start();
        Symbiote.live(script);
        return script;
    }
}
