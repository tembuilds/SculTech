package dev.scultech.client.ability;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What one player is seen doing. All times are {@link AbilityEffects#time}; LONG_AGO = never. */
final class Acting {
    static final int LONG_AGO = -1000;

    /** Start of a charge, -1 = none. */
    int lance = -1, leap = -1;
    int fired = LONG_AGO;
    boolean firedCharged;
    int leapt = LONG_AGO;
    boolean inLeap;
    int lashed = LONG_AGO;
    float lashYaw, lashPitch;
    /** Start of a blast's charge, -1 = none, and how long it takes. */
    int blast = -1, blastTicks = 1;
    int blasted = LONG_AGO, called = LONG_AGO;
    /** Silence around them until then. */
    int hushed = LONG_AGO;
    int pounced = LONG_AGO;
    /** What an ability card does: a slam, the start of a Sonic Burst and of a Dust Form, and until when a Bulwark and that dust last. */
    int slammed = LONG_AGO, burst = LONG_AGO, dust = LONG_AGO, dustEnds = LONG_AGO, bulwark = LONG_AGO;
    Vec3 burstDir = Vec3.ZERO;
    /** Nanobots, at somebody. */
    int sent = LONG_AGO;
    Vec3 pounceDir = Vec3.ZERO;
    /** 0 no, 1 climbing, 2 holding. */
    int cling;
    float climbed, climbedBefore;
    /** Since when the laser is on, -1 = off. Whom it burns, and since when. */
    int cut = -1, cutSince;
    @Nullable LivingEntity cutTarget;
    @Nullable SoundInstance hum;
    @Nullable Rope rope;
    /** A SculTech suit: start of holding both keys, -1 = no. Whom a Crossfire holds, from when until when, and the same for the pull of a Confluence. */
    int fuse = -1, crossed = LONG_AGO, crossEnds = LONG_AGO, confluence = LONG_AGO, confluenceEnds = LONG_AGO;
    final java.util.List<Integer> crossing = new java.util.ArrayList<>();

    static final class Rope {
        /** The end point as it was thrown; with a target it follows that. */
        final Vec3 grip;
        final int target;
        final @Nullable Direction face;
        /** Straight distance when thrown. */
        final float length;
        final int start;
        /** When it lets go, -1 = still holding. Comes back in {@link #BACK} ticks. */
        int end = -1;
        /** It found nothing to hold. */
        boolean miss;
        Vec3 lastGrip;

        static final int BACK = 5;

        Rope(Vec3 from, Vec3 grip, int target, @Nullable Direction face, int start) {
            this.grip = this.lastGrip = grip;
            this.target = target;
            this.face = face;
            this.length = (float) from.distanceTo(grip);
            this.start = start;
        }
    }

    /** 0 = just begun, 1 = over; -1 = not running. */
    static float progress(int start, float now, float length) {
        float t = (now - start) / length;
        return t < 0F || t >= 1F ? -1F : t;
    }

    static float charge(int start, float now, float length) {
        return start < 0 ? 0F : Math.clamp((now - start) / length, 0F, 1F);
    }
}
