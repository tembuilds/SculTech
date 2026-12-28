package dev.scultech.client.render.symbiote;

import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.symbiote.SymbioteShape.Owner;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;

/**
 * How far the symbiote is out. Everything that grows, creeps or opens only looks at this.
 *
 * @param strain  null while nothing is worn
 * @param leaving false: t is a tick of symbiote_manifest (50 = settled, below 0 = still fighting it), true: a tick of symbiote_retract
 */
record Phase(Owner strain, boolean leaving, float t) {
    static final float SETTLED = 50F;

    static Phase of(FormVisual visual) {
        FormType worn = visual.worn();
        if (worn == null || worn.path != FormType.Path.SYMBIOTE) return new Phase(null, false, -1F);
        Owner strain = Owner.valueOf(worn.name());
        SceneType scene = visual.sceneType();
        if (scene == null) return new Phase(strain, false, SETTLED);
        return switch (scene) {
            case SYMBIOTE_MANIFEST -> new Phase(strain, false, visual.frame());
            case SYMBIOTE_FIRST_BOND -> new Phase(strain, false, visual.frame() - 30F);
            case SYMBIOTE_RETRACT -> new Phase(strain, true, visual.frame());
            // Let go while it was out: it drains off during the first 40 ticks.
            case SEVERANCE -> new Phase(strain, true, Math.min(24F, visual.frame() * 0.6F));
            default -> new Phase(strain, false, SETTLED);
        };
    }

    boolean settled() {
        return strain != null && !leaving && t >= SETTLED;
    }

    /** Is this limb of the player's own body completely under it? Lock is the tick of symbiote_manifest that closes it. */
    boolean swallowed(float lock) {
        return strain != null && (leaving ? t < 3F : t >= lock);
    }

    /** 0: as wide as the player's clothes .. 1: drawn tight into the shape of the strain. */
    float tight(float lock) {
        return leaving ? 1F - Ease.smooth(Ease.between(t, 0F, 3F)) : Ease.smooth(Ease.between(t, lock, lock + 4F));
    }

    /** Straight lines through (time, value) pairs, softened. */
    static float keys(float t, float... pairs) {
        if (t <= pairs[0]) return pairs[1];
        for (int i = 2; i < pairs.length; i += 2) {
            if (t < pairs[i]) return pairs[i - 1] + (pairs[i + 1] - pairs[i - 1]) * Ease.smooth((t - pairs[i - 2]) / (pairs[i] - pairs[i - 2]));
        }
        return pairs[pairs.length - 1];
    }
}
