package dev.scultech.fusion;

import dev.scultech.ModConfig;
import net.minecraft.util.Mth;

/** The rules of the two valves, without a world around them. */
public final class Balance {
    /** How far the flows are apart. */
    public enum Band { CLOSE, NEAR, FAR }

    /** Valves are open 0..OPEN. */
    public static final int OPEN = 100;
    /** With a flow of this or more it goes as fast as it can. */
    private static final float ENOUGH = 0.5F;

    /** 0..1 behind a valve: two slow waves, never the same for both sides. @param seed of this fusion; @param time in ticks since it began */
    public static float pressure(int seed, boolean sculk, int time) {
        float phase = Mth.positiveModulo(seed * (sculk ? 0.618034F : 0.414214F), 1F) * Mth.TWO_PI, slow = Mth.TWO_PI * time / (sculk ? 340F : 290F), fast = Mth.TWO_PI * time / (sculk ? 130F : 155F);
        float wave = 0.75F * Mth.sin(slow + phase) + 0.25F * Mth.sin(fast + 2.3F * phase);
        return 1F - ModConfig.SYNCED.fusionSwing.get() / 100F * (0.5F + 0.5F * wave);
    }

    public static float flow(int valve, float pressure) {
        return (float) valve / OPEN * pressure;
    }

    public static Band band(float tech, float sculk) {
        float apart = Math.abs(tech - sculk) * 100F;
        return apart < ModConfig.SYNCED.fusionClose.get() ? Band.CLOSE : apart <= ModConfig.SYNCED.fusionNear.get() ? Band.NEAR : Band.FAR;
    }

    /** How much of the fusion one tick does. */
    public static double progress(float tech, float sculk) {
        double share = switch (band(tech, sculk)) {
            case CLOSE -> 1;
            case NEAR -> 0.5;
            case FAR -> 0.2;
        };
        return share * Math.min(1F, (tech + sculk) / 2F / ENOUGH) / (20.0 * ModConfig.SYNCED.fusionSeconds.get());
    }

    /** What one tick does to the stability, which is 0..1. */
    public static double stability(Band band) {
        ModConfig.Synced config = ModConfig.SYNCED;
        return switch (band) {
            case CLOSE -> config.fusionRecover.get();
            case NEAR -> -config.fusionLoss.get();
            case FAR -> -config.fusionHeavyLoss.get();
        } / 2000.0;
    }

    private Balance() {}
}
