package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.FormType;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/** What the four tentacles of a Grappler can reach, grip and hold. The same on both sides; what they do is in {@link Grapple} and {@link FarHands}. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Tentacles {
    public static final TagKey<EntityType<?>> CANNOT_BE_GRABBED = TagKey.create(Registries.ENTITY_TYPE, SculTech.id("cannot_be_grabbed"));
    /** Ticks the strike key is held until it means grab or throw, and until a throw has its full strength. */
    public static final int HOLD = 5, WIND_UP = 20;
    /** So many tentacles must have hold of something. */
    public static final int ENOUGH = 2;
    /** Ticks from the key until a ground slam lands. */
    public static final int FALLS = 3;
    /** Blocks between two tentacles that hold on to a wall. */
    private static final double APART = 0.55;
    /** One tick of climbing slows what is left of the old movement down to this share. */
    public static final double GRIP_EASE = 0.4;

    /** Where a tentacle takes hold. @param face of the block there */
    public record Grip(BlockPos block, Vec3 at, Direction face) {}

    /** While they carry somebody over the ground: how far from the middle they still find a hold when there is none below, so far that they step over gaps. */
    private static final double ASTRIDE = 1.8;
    /** Deeper than this it is a gap and not a step. */
    private static final double GAP = 1.2;

    /** Up, around, and at a slant both ways. Straight down is the floor, see {@link #floor}. */
    public static final List<Vec3> WAYS = ways();

    /** Is the player of this game hanging? Set by the client, which knows first. */
    public static Predicate<Player> clientHangs = player -> false;

    private static List<Vec3> ways() {
        List<Vec3> ways = new ArrayList<>();
        // The steep ones matter close to a wall, where all others end at the same spot.
        for (float pitch : new float[] {0F, -65F, 65F, -35F, 35F}) for (int i = 0; i < 16; i++) ways.add(Aim.look(i * 22.5F, pitch));
        ways.add(16, new Vec3(0, 1, 0));
        return List.copyOf(ways);
    }

    // ---- numbers

    private static int stage(Player player) {
        return ModAttachments.form(player).genome().map(genome -> genome.stage()).orElse(1);
    }

    private static double longer(Player player) {
        return Upgrade.LONG_REACH.in(player) ? ModConfig.SYNCED.longReach.get() : 0;
    }

    static float wrecks(Player player) {
        return Upgrade.WRECKER.in(player) ? ModConfig.SYNCED.wrecker.get().floatValue() : 0F;
    }

    public static double strikeRange(Player player) {
        return ModConfig.SYNCED.strikeRange.get() + longer(player);
    }

    public static float strikeDamage(Player player) {
        return (float) (ModConfig.SYNCED.strikeDamage.get() + ModConfig.SYNCED.strikeStage.get() * (stage(player) - 1));
    }

    public static float poundDamage(Player player) {
        return (float) (ModConfig.SYNCED.poundDamage.get() + ModConfig.SYNCED.poundStage.get() * (stage(player) - 1)) + wrecks(player);
    }

    public static float smashDamage(Player player) {
        return (float) (ModConfig.SYNCED.smashDamage.get() + ModConfig.SYNCED.smashStage.get() * (stage(player) - 1)) + wrecks(player);
    }

    public static double grabRange(Player player) {
        return ModConfig.SYNCED.grabRange.get() + longer(player);
    }

    /** Creatures with more max health than this are too heavy. */
    public static double grabHealth(Player player) {
        return Upgrade.HEAVY_CATCH.in(player) ? Math.max(ModConfig.SYNCED.heavyCatch.get(), ModConfig.SYNCED.grabHealth.get()) : ModConfig.SYNCED.grabHealth.get();
    }

    /** Ticks this one can be held. */
    public static int grabTicks(Player player, LivingEntity target) {
        if (target instanceof Player) return (int) (20 * ModConfig.SYNCED.grabPlayerSeconds.get());
        return (int) (20 * (ModConfig.SYNCED.grabSeconds.get() + (Upgrade.HEAVY_CATCH.in(player) ? ModConfig.SYNCED.heavyCatchSeconds.get() : 0)));
    }

    /** How many creatures at once. */
    public static int hands(Player player) {
        return Upgrade.DOUBLE_GRASP.in(player) ? 2 : 1;
    }

    public static double gripRange(Player player) {
        return Upgrade.SWIFT_CLIMB.in(player) ? Math.max(ModConfig.SYNCED.swiftClimbGrip.get(), ModConfig.SYNCED.gripRange.get()) : ModConfig.SYNCED.gripRange.get();
    }

    /** Blocks per tick. */
    public static double gripSpeed(Player player) {
        return ModConfig.SYNCED.gripSpeed.get() / 20 * (Upgrade.SWIFT_CLIMB.in(player) ? 1 + ModConfig.SYNCED.swiftClimb.get() / 100 : 1);
    }

    /** From how far away blocks can be broken and placed, 0 = no farther than usual. */
    public static double reach(Player player) {
        return Abilities.available(player, Abilities.GRIP) ? ModConfig.SYNCED.blockReach.get() + (Upgrade.LONG_REACH.in(player) ? ModConfig.SYNCED.longReachBlocks.get() : 0) : 0;
    }

    // ---- grips

    /** Walls and ceilings around the body, no two closer together than {@link #APART}. Stops looking when there are enough. */
    public static List<Grip> grips(Player player, double range, int enough) {
        return grips(player, player.getBoundingBox().getCenter(), range, enough);
    }

    public static List<Grip> grips(Player player, Vec3 from, double range, int enough) {
        List<Grip> found = new ArrayList<>();
        for (Vec3 way : WAYS) {
            Grip grip = grip(player, from, way, range);
            if (grip == null || found.stream().anyMatch(other -> other.at.distanceToSqr(grip.at) < APART * APART)) continue;
            found.add(grip);
            if (found.size() >= enough) break;
        }
        return found;
    }

    /** What a tentacle would take hold of in that direction. */
    public static @Nullable Grip grip(Player player, Vec3 from, Vec3 way, double range) {
        Grip grip = touch(player, from, from.add(way.scale(range)));
        return grip == null || grip.face == Direction.UP ? null : grip;
    }

    /** The first block on that line, whichever way it faces. */
    public static @Nullable Grip touch(Player player, Vec3 from, Vec3 to) {
        BlockHitResult hit = player.level().clip(new ClipContext(from, Aim.loaded(player.level(), from, to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? null : new Grip(hit.getBlockPos(), hit.getLocation(), hit.getDirection());
    }

    /**
     * How high the ground is that the tentacles stand on, evened out, so that steps become a slope. NaN: nothing below that they reach.
     *
     * @param ahead where they are going, level and of length 1, or zero
     * @param range blocks below the feet
     */
    public static double floor(Player player, Vec3 ahead, double range) {
        AABB box = player.getBoundingBox();
        double wide = box.getXsize() / 2 - 0.02, under = Double.NaN, sum = 0;
        for (int i = 0; i < 5; i++) under = higher(under, floorAt(player, i == 0 ? 0 : i < 3 ? -wide : wide, i == 0 ? 0 : i % 2 == 0 ? -wide : wide, range));
        int found = 0;
        if (ahead != Vec3.ZERO) {
            // From far to near: where it goes deep down and comes up again behind is a gap, and they step over it.
            double behind = Double.NaN;
            for (double far : new double[] {2.8, 2.1, 1.4, 0.7}) {
                double there = floorAt(player, ahead.x * far, ahead.z * far, range);
                if (Double.isNaN(there) || there < behind - GAP) there = behind;
                behind = there;
                if (far > 1.5 || Double.isNaN(there)) continue;
                sum += there;
                found++;
            }
            if (under < behind - GAP) under = behind;
        }
        if (!Double.isNaN(under)) return Math.max((under + sum) / (found + 1), under - 0.6);
        if (found == 2) return sum / 2;
        // Astride a gap, or at the edge of a cliff.
        double around = Double.NaN;
        for (int i = 0; i < 8; i++) {
            Vec3 way = Aim.look(i * 45F, 0F);
            around = higher(around, floorAt(player, way.x * ASTRIDE, way.z * ASTRIDE, range));
        }
        return around;
    }

    private static double higher(double a, double b) {
        return Double.isNaN(a) || b > a ? b : a;
    }

    private static double floorAt(Player player, double x, double z, double range) {
        Vec3 middle = player.getBoundingBox().getCenter(), top = middle.add(x, 0, z);
        if ((x != 0 || z != 0) && touch(player, middle, top) != null) return Double.NaN;
        Grip grip = touch(player, top, new Vec3(top.x, player.getY() - range, top.z));
        return grip == null || grip.face != Direction.UP ? Double.NaN : grip.at.y;
    }

    /** May they hang here? slack: how much farther than usual, for what the server knows a moment too late. */
    public static boolean canHang(Player player, double slack) {
        return free(player) && grips(player, gripRange(player) + slack, ENOUGH).size() >= ENOUGH;
    }

    /** Nothing else moves them, and they can pay. */
    private static boolean free(Player player) {
        return Abilities.available(player, Abilities.GRIP) && Abilities.affordable(player, ModConfig.SYNCED.gripCost.get()) && !player.isPassenger() && !player.getAbilities().flying
                && !player.isInWater() && !player.isInLava() && !player.isFallFlying();
    }

    /** May the tentacles carry them over the ground here? Never higher than they reach down, so it is not flight. */
    public static boolean canStride(Player player, double slack) {
        return ModConfig.SYNCED.stride.get() && free(player) && !Double.isNaN(floor(player, Vec3.ZERO, gripRange(player) + slack));
    }

    public static boolean hangs(Player player) {
        if (!(player instanceof ServerPlayer)) return clientHangs.test(player);
        Motion motion = player.getExistingDataOrNull(Abilities.MOTION);
        return motion != null && motion.grip != 0;
    }

    /** Hanging by the tentacles leaves both hands free: mining is no slower than on the ground. */
    @SubscribeEvent
    static void steady(PlayerEvent.BreakSpeed event) {
        if (!event.getEntity().onGround() && hangs(event.getEntity())) event.setNewSpeed(event.getNewSpeed() * 5F);
    }

    // ---- creatures

    /** The rules of what may be held. Whether somebody else already does, only the server knows. */
    public static boolean grabbable(Player player, LivingEntity e) {
        if (!Aim.touchable(player, e) || e.is(Tags.EntityTypes.BOSSES) || e.is(CANNOT_BE_GRABBED) || e.getMaxHealth() > grabHealth(player)) return false;
        if (e instanceof Mob mob && mob.isNoAi()) return false; // put there for show, and it would hang in the air for ever
        for (Entity passenger : e.getIndirectPassengers()) if (passenger instanceof Player) return false;
        return !(e instanceof Player other) || ModConfig.SYNCED.grabPlayers.get() && player.canHarmPlayer(other) && !other.getAbilities().invulnerable;
    }

    /** The first creature in that direction, if it may be held. */
    public static @Nullable LivingEntity catchable(Player player, float yaw, float pitch, Predicate<LivingEntity> held) {
        for (LivingEntity met : Aim.line(player, Aim.look(yaw, pitch), grabRange(player), 0.3).met()) {
            if (!held.test(met)) return grabbable(player, met) ? met : null;
        }
        return null;
    }

    /** Where a ground slam lands: what they look at, or the ground below that. Null: nothing near enough. */
    public static @Nullable Vec3 poundSpot(Player player, float yaw, float pitch) {
        Aim.Line line = Aim.line(player, Aim.look(yaw, pitch), ModConfig.SYNCED.poundReach.get(), 0.3);
        LivingEntity target = line.met().stream().filter(met -> Aim.hurtable(player, met)).findFirst().orElse(null);
        if (target == null && line.side() != null) return line.to();
        Vec3 above = target == null ? line.to() : target.position().add(0, 0.1, 0);
        return below(player, above, target == null ? 5 : 3);
    }

    static @Nullable Vec3 below(Player player, Vec3 above, double range) {
        BlockHitResult ground = player.level().clip(new ClipContext(above, above.subtract(0, range, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return ground.getType() == HitResult.Type.MISS ? null : ground.getLocation();
    }

    public static boolean worn(Player player) {
        return ModAttachments.form(player).worn().orElse(null) == FormType.GRAPPLER;
    }

    private Tentacles() {}
}
