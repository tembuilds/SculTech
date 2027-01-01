package dev.scultech.client.render;

import dev.scultech.client.render.rivet.RivetRenderer;
import dev.scultech.client.render.scultech.ScultechRenderer;
import dev.scultech.client.render.silt.SiltRenderer;
import dev.scultech.client.render.starling.StarlingRenderer;
import dev.scultech.client.render.symbiote.SymbioteRenderer;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;

/** Which renderer draws what. */
public final class FormRenderers {
    public static final RivetRenderer RIVET = new RivetRenderer();
    public static final StarlingRenderer STARLING = new StarlingRenderer();
    public static final SiltRenderer SILT = new SiltRenderer();
    public static final ScultechRenderer SCULTECH = new ScultechRenderer();
    public static final SymbioteRenderer SYMBIOTE = new SymbioteRenderer();

    /** A refused suit is a matter of the symbiote: its tendrils do the slapping. The flying boot is drawn by the gantry. */
    public static FormRenderer of(FormVisual visual) {
        if (visual.worn() != null) return of(visual.worn());
        SceneType scene = visual.sceneType();
        if (scene == null && visual.stowed()) return RIVET;
        return scene == null || scene.suit() == null ? SYMBIOTE : of(scene.suit());
    }

    private static FormRenderer of(FormType worn) {
        return switch (worn) {
            case STARLING -> STARLING;
            case SILT -> SILT;
            case SCULTECH -> SCULTECH;
            default -> worn.isTech() ? RIVET : SYMBIOTE;
        };
    }

    private FormRenderers() {}
}
