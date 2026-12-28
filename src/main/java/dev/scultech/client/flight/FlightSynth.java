package dev.scultech.client.flight;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

/**
 * The voice of a flying STARLING or SILT, worked out while it is heard instead of read from a file: a loop never comes to its end, so it has no seam.
 * Only sines and soft noise. Loudness and pitch over time belong to whoever plays it.
 */
final class FlightSynth implements AudioStream {
    /**
     * HUM: soft fifths that beat slowly against each other. AIR: a breath. SWARM: thousands of small things that click against each other over a low fifth. The others are
     * heard once: RUSTLE as long as a SILT needs to come out, HUSH until it is back in, SCATTER for its start and boost.
     */
    enum Voice {
        HUM(0F), AIR(0F), SWARM(0F), START(0.9F), BOOST(1.3F), STOP(0.8F), RUSTLE(2.05F), HUSH(1.05F), SCATTER(0.7F);

        /** Seconds, 0 = for ever. */
        final float length;

        Voice(float length) {
            this.length = length;
        }
    }

    static final int RATE = 44_100;
    private static final double TURN = Math.PI * 2;

    private final Voice voice;
    private long at;
    /** Phase of the gliding tone, and the memory of the two filters. */
    private double phase, low, lower;
    private int noise = 0x2F6E2B1;
    /** What each kind of nanobot rings with: two samples of memory. */
    private final double[] rings = new double[PITCHES.length], rang = new double[PITCHES.length];
    private static final double[] PITCHES = {1_150, 1_730, 2_480, 3_390, 4_700};

    FlightSynth(Voice voice) {
        this.voice = voice;
    }

    @Override
    public AudioFormat getFormat() {
        return new AudioFormat(RATE, 16, 1, true, false);
    }

    /** Empty once a voice with an end is over. */
    @Override
    public ByteBuffer read(int expectedSize) {
        int samples = expectedSize / 2;
        if (voice.length > 0F) samples = (int) Math.clamp((long) (voice.length * RATE) - at, 0L, samples);
        ByteBuffer buffer = BufferUtils.createByteBuffer(samples * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < samples; i++) buffer.putShort((short) (Math.clamp(next(), -1.0, 1.0) * 32_000));
        return buffer.flip();
    }

    @Override
    public void close() {}

    /** The next sample, -1..1. */
    double next() {
        double t = (double) at++ / RATE;
        return switch (voice) {
            case HUM -> 0.55 * (0.40 * sine(98, t) + 0.26 * sine(98.6, t) + 0.20 * sine(147, t) + 0.12 * sine(196.7, t)
                    + 0.05 * sine(588, t) * (0.6 + 0.4 * sine(0.37, t)) + 0.03 * sine(882.8, t) * (0.5 + 0.5 * sine(0.23, t))) * (0.88 + 0.12 * sine(0.61, t));
            case AIR -> 1.6 * breath(0.035) * (0.8 + 0.2 * sine(0.29, t));
            case SWARM -> 0.24 * sine(65.4, t) + 0.17 * sine(98.3, t) * (0.7 + 0.3 * sine(0.43, t)) + 0.10 * sine(131.2, t) * (0.6 + 0.4 * sine(5.3, t)) + 0.34 * clicks(900 + 350 * sine(0.31, t), 0);
            // More and more of them, higher and higher, until they lock.
            case RUSTLE -> ramp(t, 0.15, 1.72, 2.05) * (0.52 * clicks(260 + 2_300 * share(t, 1.7), 0.85 * share(t, 1.7)) + 0.22 * glide(65.4, 131, t / 1.7) + 0.5 * breath(0.05));
            case HUSH -> ramp(t, 0.05, 0.3, 1.05) * (0.62 * clicks(2_400 - 2_100 * share(t, 1), 0.8 - 0.9 * share(t, 1)) + 0.22 * glide(131, 58, t) + 0.5 * breath(0.05));
            case SCATTER -> envelope(t, 0.03, 0.7) * (0.6 * clicks(2_600 - 2_000 * share(t, 0.7), 0.5) + 0.7 * breath(0.08));
            case START -> envelope(t, 0.12, 0.9) * (0.34 * glide(196, 392, t / 0.55) + 0.12 * sine(784, t) * fade(t, 0.5) + 0.5 * breath(0.05));
            case BOOST -> envelope(t, 0.07, 1.3) * (0.36 * glide(131, 392, t / 0.35) + 0.14 * sine(49, t) + 0.10 * sine(1176, t) * fade(t, 0.45) + 0.8 * breath(0.09));
            case STOP -> envelope(t, 0.02, 0.8) * (0.34 * glide(330, 131, t / 0.6) + 0.10 * sine(660, t) * fade(t, 0.3) + 0.3 * breath(0.04));
        };
    }

    private static double sine(double pitch, double t) {
        return Math.sin(TURN * (pitch * t % 1));
    }

    /** From one pitch to another, with an octave above it. */
    private double glide(double from, double to, double share) {
        double x = Math.clamp(share, 0, 1);
        phase += from * Math.pow(to / from, x * x * (3 - 2 * x)) / RATE;
        return 0.8 * Math.sin(TURN * phase) + 0.2 * Math.sin(2 * TURN * phase);
    }

    /** Noise without its sharp part. open: 0..1 */
    private double breath(double open) {
        noise ^= noise << 13;
        noise ^= noise >>> 17;
        noise ^= noise << 5;
        low += (noise / 2_147_483_648.0 - low) * open;
        lower += (low - lower) * open;
        return lower;
    }

    /** Single clicks that ring for some milliseconds. rate: a second; high: -1..1, which of them are more */
    private double clicks(double rate, double high) {
        double sum = 0;
        breath(0); // the next chance
        double chance = (noise & 0xFFFFFF) / (double) 0x1000000;
        int hit = -1;
        if (chance < rate / RATE) {
            double which = (noise >>> 24) / 256.0;
            hit = (int) Math.clamp(Math.pow(which, Math.pow(2, -1.6 * high)) * PITCHES.length, 0, PITCHES.length - 1);
        }
        for (int i = 0; i < PITCHES.length; i++) {
            double fall = 0.9955 - 0.0006 * i, next = 2 * fall * Math.cos(TURN * PITCHES[i] / RATE) * rings[i] - fall * fall * rang[i];
            if (i == hit) next += (0.35 + 0.65 * (chance * RATE / rate)) * Math.sin(TURN * PITCHES[i] / RATE);
            rang[i] = rings[i];
            rings[i] = next;
            sum += next / (1 + 0.35 * i);
        }
        return 0.6 * sum;
    }

    private static double share(double t, double length) {
        return Math.clamp(t / length, 0, 1);
    }

    /** Up, stays, and down to nothing. */
    private static double ramp(double t, double rise, double falls, double length) {
        double in = Math.min(1, t / rise), out = Math.clamp((length - t) / (length - falls), 0, 1);
        return in * in * (3 - 2 * in) * out * out;
    }

    private static double fade(double t, double length) {
        return Math.exp(-4 * t / length);
    }

    /** Begins and ends at nothing, so that there is no click. */
    private static double envelope(double t, double rise, double length) {
        double in = Math.min(1, t / rise), out = Math.clamp((length - t) / (length - rise), 0, 1);
        return in * in * (3 - 2 * in) * out * out;
    }
}
