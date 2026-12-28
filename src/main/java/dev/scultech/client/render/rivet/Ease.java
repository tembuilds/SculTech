package dev.scultech.client.render.rivet;

/** Small curves, all from 0..1 to 0..1. */
public final class Ease {
    public static float clamp(float t) {
        return Math.clamp(t, 0F, 1F);
    }

    /** Slow, fast, slow. */
    public static float smooth(float t) {
        t = clamp(t);
        return t * t * (3F - 2F * t);
    }

    /** Ever faster, for a plate that is slammed on. */
    public static float in(float t) {
        t = clamp(t);
        return t * t;
    }

    public static float out(float t) {
        t = 1F - clamp(t);
        return 1F - t * t;
    }

    /** Where t lies between from and to, clamped to 0..1. */
    public static float between(float t, float from, float to) {
        return clamp((t - from) / (to - from));
    }

    private Ease() {}
}
