package dev.scultech.ability;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a player is in the middle of. Server only. */
final class Motion {
    /** Game time when the charge began, -1 = none. */
    long lanceSince = -1, leapSince = -1, blastSince = -1;
    /** A blast that came too early, because the server is slower than the player's own game: when it goes off, and where to. */
    long blastDue = -1;
    float blastYaw, blastPitch;
    long lastGround = Long.MIN_VALUE / 2;
    /** Leaps in mid-air since then. */
    int jets;
    /** Until then the player is moved by an ability: no fall distance, no complaints about the way they move. */
    long carriedUntil;
    @Nullable Sweep sweep;
    @Nullable Dash dash;
    @Nullable Tether tether;
    /** 0 no, 1 climbing, 2 holding still. */
    int cling;
    long clingPaidUntil;
    /** The laser is on; whom it burns, since when, and when it may hurt again. */
    boolean cutting;
    int cutTarget = -1;
    long cutSince, cutNext;
    /** Ticks since it was switched on. */
    int cutTicks;
    /** What it mines, with which tool, how far that is (1 = broken), and when the next block may begin. */
    @Nullable BlockPos minePos;
    @Nullable BlockState mineState;
    @Nullable ItemStack mineTool;
    float mined;
    long mineNext;
    /** Creatures they hit or were hit by, and when. Only kept with Strike Fins, which may strike again at {@code shrikeNext}. */
    final Map<Integer, Long> fought = new HashMap<>();
    long shrikeNext;
    /** Where the Swarm of a SILT is right now. */
    final List<Swarm.Bite> bites = new ArrayList<>();
    long magnetPaidUntil;
    /** The last projectile that bounced off, and when the next one may. */
    int deflected = -1;
    long deflectNext;
    /** What an ability card is doing, see {@link SuitAbility}. All times 0 = not now. Where a Ground Slam began to drop; what a Bulwark has kept of the hits. */
    long slamUntil, bulwarkUntil, dustUntil;
    double slamFrom;
    /** Where dust last had room to reform. */
    @Nullable Vec3 dustSafe;
    float stored;
    SuitAbility.@Nullable Burst burst;
    SuitAbility.@Nullable Field field;
    /** What the tentacles of a Grappler hold, when a throw began to be drawn back (-1 = not), and how they grip: 0 no, 1 climbing, 2 hanging still, 3 walking on them. */
    final List<Grapple.Held> held = new ArrayList<>();
    long throwSince = -1;
    /** Where a ground slam is about to land, and when. */
    @Nullable Vec3 pound;
    long poundAt;
    int grip;
    long gripPaidUntil;
    FarHands.@Nullable Click click;
    FarHands.@Nullable Placed placed;
    /** Unseen until then, or until the first hit. */
    long shadeUntil;
    /** No sound leaves the player's surroundings until then. */
    long hushUntil;
    /** The creatures they called, oldest first. */
    final List<Broodling> brood = new ArrayList<>();
    /** Players they fight, by themselves or through a creature or pet, and the game time of the last blow. */
    final Map<UUID, Long> foes = new HashMap<>();
    /** How many so far: every second one may be an archer. */
    int called;

    /** What a tendril of a SculTech suit pulled in is held until then, 0 = nothing. When both keys went down, -1 = they are not. */
    long holdUntil, fuseSince = -1;
    /** The tendril on its way will hurt when it gets there. */
    boolean barbed;
    /** Monsters that rise in a moment, and those that did. */
    final List<Sculk.Rising> rising = new ArrayList<>();
    final List<Mob> risen = new ArrayList<>();
    Fusion.@Nullable Crossfire crossfire;
    /** When the burst of a Confluence comes, 0 = none. */
    long confluence;

    record Sweep(long start, float yaw, Set<Integer> hit) {
        Sweep(long start, float yaw) {
            this(start, yaw, new HashSet<>());
        }
    }

    static final class Dash {
        final long until;
        Vec3 last;
        /** Blocks fallen before it began. */
        final double fallen;

        Dash(long until, Vec3 from, double fallen) {
            this.until = until;
            this.last = from;
            this.fallen = fallen;
        }
    }

    /**
     * @param block  what the tip sits in, null when it holds a creature
     * @param yank   the creature comes to the player, not the other way round
     * @param pullAt game time at which the tip has arrived
     */
    record Tether(Vec3 grip, @Nullable BlockPos block, @Nullable LivingEntity target, boolean yank, long pullAt) {}
}
