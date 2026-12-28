package dev.scultech.ability;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where a strike goes and whom it meets. The same on both sides, so the client can show at once what the server is going to say. */
public final class Aim {
    /** A straight line that ends at the first block. @param side the block's face, null in open air */
    public record Line(Vec3 from, Vec3 to, @Nullable BlockHitResult side, List<LivingEntity> met) {}

    public static Vec3 look(float yaw, float pitch) {
        return Vec3.directionFromRotation(pitch, yaw);
    }

    /** Everything alive that can be touched, nearest first. Ends early where the world is not loaded. */
    public static Line line(Player player, Vec3 look, double range, double margin) {
        Vec3 from = player.getEyePosition(), to = loaded(player.level(), from, from.add(look.scale(range)));
        BlockHitResult block = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean hit = block.getType() != HitResult.Type.MISS;
        if (hit) to = block.getLocation();
        return new Line(from, to, hit ? block : null, meets(player, from, to, margin));
    }

    /** The part of the line that lies in loaded chunks: on the server, looking at a block loads its chunk and waits for it. */
    static Vec3 loaded(Level level, Vec3 from, Vec3 to) {
        // The same walk that vanilla does over blocks, over chunks.
        BlockPos missing = BlockGetter.<@Nullable BlockPos, Level>traverseBlocks(new Vec3(from.x / 16, 0, from.z / 16), new Vec3(to.x / 16, 0, to.z / 16), level,
                (l, chunk) -> l.getChunkSource().getChunkNow(chunk.getX(), chunk.getZ()) == null ? chunk.immutable() : null, l -> null);
        if (missing == null) return to;
        AABB column = new AABB(missing.getX() * 16, -1.0E5, missing.getZ() * 16, missing.getX() * 16 + 16, 1.0E5, missing.getZ() * 16 + 16);
        Vec3 border = column.contains(from) ? from : column.clip(from, to).orElse(from);
        return border.add(from.subtract(border).normalize().scale(0.001));
    }

    static List<LivingEntity> meets(Player player, Vec3 from, Vec3 to, double margin) {
        List<LivingEntity> met = new ArrayList<>(player.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(margin + 1),
                e -> touchable(player, e) && crosses(e.getBoundingBox().inflate(margin), from, to)));
        met.sort(Comparator.comparingDouble(e -> e.getBoundingBox().distanceToSqr(from)));
        return met;
    }

    /** The dragon cannot be touched itself, only its parts, and those are not alive. */
    public static List<EnderDragon> dragons(Player player, Line line) {
        return player.level().getEntitiesOfClass(EnderDragon.class, new AABB(line.from(), line.to()).inflate(8),
                dragon -> dragon.isAlive() && Arrays.stream(dragon.getSubEntities()).anyMatch(part -> crosses(part.getBoundingBox(), line.from(), line.to())));
    }

    private static boolean crosses(AABB box, Vec3 from, Vec3 to) {
        return box.contains(from) || box.clip(from, to).isPresent();
    }

    /** Where the line enters a creature's box. */
    public static Vec3 entry(LivingEntity target, Vec3 from, Vec3 to, double margin) {
        AABB box = target.getBoundingBox().inflate(margin);
        return box.contains(from) ? from : box.clip(from, to).orElse(box.getCenter());
    }

    public static boolean touchable(Player player, LivingEntity e) {
        return e != player && e.isAlive() && !e.isSpectator() && e.isPickable() && e.getRootVehicle() != player.getRootVehicle();
    }

    /** Touchable, and neither the player's own pet nor protected by team or PvP rules. */
    public static boolean hurtable(Player player, LivingEntity e) {
        if (!touchable(player, e)) return false;
        if (e instanceof OwnableEntity pet && pet.getOwnerReference() != null && pet.getOwnerReference().matches(player)) return false;
        return !(e instanceof Player other) || player.canHarmPlayer(other);
    }

    /** Hostile by nature, or after this player right now. What acts by itself keeps to these. */
    public static boolean enemy(Player player, LivingEntity e) {
        if (!hurtable(player, e)) return false;
        return e instanceof Mob mob && mob.getTarget() == player || e instanceof Enemy && !(e instanceof NeutralMob);
    }

    /** Within the half circle in front, as seen from the player's middle, and nothing solid in between. */
    public static boolean inSweep(Player player, float yaw, LivingEntity target) {
        Vec3 chest = player.position().add(0, player.getBbHeight() * 0.6, 0);
        return target.getBoundingBox().distanceToSqr(chest) <= Mth.square(Abilities.lashRange(player))
                && Math.abs(sweepAngle(player, yaw, target)) <= 90F && player.hasLineOfSight(target);
    }

    /** Degrees from straight ahead, positive to the right. */
    public static float sweepAngle(Player player, float yaw, LivingEntity target) {
        Vec3 to = target.position().subtract(player.position());
        if (to.horizontalDistanceSqr() < 0.01) return 0F;
        return Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(to.z, to.x)) - 90F - yaw);
    }

    /** The target looks away from someone standing there. */
    public static boolean fromBehind(Vec3 from, LivingEntity target) {
        Vec3 to = target.position().subtract(from).multiply(1, 0, 1);
        if (to.lengthSqr() < 1.0E-4) return false;
        return to.normalize().dot(look(target.getYHeadRot(), 0F)) > 0.5;
    }

    /** First creature a body meets on its way. */
    public static @Nullable LivingEntity bump(Player player, Vec3 from, Vec3 to, double margin) {
        double half = player.getBbWidth() / 2 + margin;
        Vec3 middle = new Vec3(0, player.getBbHeight() / 2, 0);
        Vec3 a = from.add(middle), b = to.add(middle);
        LivingEntity first = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(2.5), e -> hurtable(player, e))) {
            AABB box = e.getBoundingBox().inflate(half, player.getBbHeight() / 2 + margin * 0.5, half);
            double distance = e.distanceToSqr(from);
            if (distance < nearest && crosses(box, a, b)) {
                nearest = distance;
                first = e;
            }
        }
        return first;
    }

    /** Is there a wall right beside the player that could be held on to? */
    public static boolean atWall(Player player) {
        AABB box = player.getBoundingBox().deflate(0, 0.2, 0).inflate(0.07, 0, 0.07);
        return player.level().getBlockCollisions(player, box).iterator().hasNext();
    }

    /** Start velocity of a leap: 3 to 6 blocks up and 4 ahead. */
    public static Vec3 leap(float yaw, int charge) {
        double height = 3 + 3 * (Math.clamp(charge, 1, Abilities.LEAP_TICKS) - 1) / (double) (Abilities.LEAP_TICKS - 1);
        double low = 0, high = 2;
        for (int i = 0; i < 20; i++) {
            double middle = (low + high) / 2;
            if (rise(middle) < height) low = middle; else high = middle;
        }
        // Air slows sideways movement to 91 % each tick.
        double ahead = 4 * 0.09 / (1 - Math.pow(0.91, airTime(high)));
        return look(yaw, 0F).scale(ahead).add(0, high, 0);
    }

    private static double rise(double speed) {
        double y = 0;
        for (double v = speed; v > 0; v = (v - 0.08) * 0.98) y += v;
        return y;
    }

    private static int airTime(double speed) {
        int ticks = 0;
        double y = 0;
        for (double v = speed; y >= 0 && ticks < 100; v = (v - 0.08) * 0.98, ticks++) y += v;
        return ticks;
    }

    private Aim() {}
}
