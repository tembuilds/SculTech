package dev.scultech.ability;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.Forms;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/** Server half of the Grappler: strikes, slams, climbing, and creatures that are held and thrown. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Grapple {
    /** Hung a little beside the crosshair, so that it stays free. Degrees to the left for the first creature, to the right for the second. */
    private static final float ASIDE = 24F;
    private static final double AHEAD = 4, TOO_FAR = 6;
    /** Blocks per tick a held creature is moved, and while it is slammed. */
    private static final double HAUL = 1, SWING = 1.7;
    /** Ticks of a slam: up, down, back. */
    private static final int UP = 4, DOWN = 8, BACK = 12;
    private static final int BLIND = 10, TOLD = 20, FLIGHT = 100, SLACK = 4;

    /** On a held creature. Neither saved nor sent, so nothing of it stays behind. */
    static final Supplier<AttachmentType<Held>> HELD = Abilities.TYPES.register("held", () -> AttachmentType.<Held>builder(() -> {
        throw new IllegalStateException("only set, never made up");
    }).build());
    /** On a thrown one. */
    static final Supplier<AttachmentType<Hurled>> HURLED = Abilities.TYPES.register("hurled", () -> AttachmentType.<Hurled>builder(() -> {
        throw new IllegalStateException("only set, never made up");
    }).build());

    static final class Held {
        final ServerPlayer player;
        final LivingEntity entity;
        final long since;
        final int ticks;
        /** 0 left, 1 right. */
        final int side;
        /** Ticks for which a wall has been between. */
        int blind;
        /** When a slam began, -1 = none, and where it goes. */
        long slam = -1;
        Vec3 ground = Vec3.ZERO;

        Held(ServerPlayer player, LivingEntity entity, long since, int ticks, int side) {
            this.player = player;
            this.entity = entity;
            this.since = since;
            this.ticks = ticks;
            this.side = side;
        }

        boolean pet() {
            return entity instanceof OwnableEntity pet && pet.getOwnerReference() != null && pet.getOwnerReference().matches(player);
        }
    }

    /** @param power 0..1 */
    record Hurled(ServerPlayer player, float power, long since) {}

    static void register() {} // the types above belong to the register of Abilities

    // ---- strikes

    public static boolean strike(ServerPlayer player, float yaw, float pitch) {
        if (!motion(player).held.isEmpty() || !AbilityServer.pay(player, JAB, ModConfig.SYNCED.strikeCost.get(), 0F)) return false;
        Vec3 look = Aim.look(yaw, pitch);
        Aim.Line line = Aim.line(player, look, Tentacles.strikeRange(player), 0.3);
        LivingEntity target = line.met().stream().filter(met -> Aim.hurtable(player, met)).findFirst().orElse(null);
        Vec3 end = target == null ? line.to() : Aim.entry(target, line.from(), line.to(), 0.3);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        AbilityServer.show(player, Kind.JAB, end, target == null ? -1 : target.getId(), false);
        if (target != null && attack(player, target, false, Tentacles.strikeDamage(player))) {
            push(player, target, look.x, look.z, 0.4);
            AbilityServer.show(player, Kind.HIT, target.getBoundingBox().getCenter(), 0, true);
        }
        return true;
    }

    public static boolean pound(ServerPlayer player, float yaw, float pitch) {
        Vec3 spot = Tentacles.poundSpot(player, yaw, pitch);
        if (spot == null || !motion(player).held.isEmpty() || !AbilityServer.pay(player, POUND, ModConfig.SYNCED.poundCost.get(), 0F)) return false;
        motion(player).pound = spot;
        motion(player).poundAt = player.level().getGameTime() + Tentacles.FALLS;
        AbilityServer.show(player, Kind.POUND, spot, 0, true);
        return true;
    }

    private static void pounds(ServerPlayer player, Motion motion) {
        Vec3 spot = motion.pound;
        if (spot == null || player.level().getGameTime() < motion.poundAt) return;
        motion.pound = null;
        if (spot.distanceToSqr(player.position()) > 32 * 32) return; // they are elsewhere by now
        player.level().gameEvent(player, GameEvent.HIT_GROUND, spot);
        AbilityServer.show(player, Kind.POUND, spot, 2, true);
        crash(player, spot, ModConfig.SYNCED.poundRange.get(), Tentacles.poundDamage(player), null);
    }

    /** Everything around the spot, except what is held and whoever it is about. Breaks no blocks. */
    private static void crash(ServerPlayer player, Vec3 spot, double range, float damage, @Nullable LivingEntity except) {
        if (range <= 0 || damage <= 0F) return;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(range + 1),
                e -> e != except && !e.hasData(HELD) && Aim.hurtable(player, e) && e.getBoundingBox().distanceToSqr(spot) <= range * range)) {
            if (!attack(player, target, true, damage)) continue;
            Vec3 away = target.position().subtract(spot);
            push(player, target, away.x, away.z, 0.5);
        }
    }

    /** Whoever guards a place is asked first, as for a hit by hand. */
    private static boolean attack(ServerPlayer player, LivingEntity target, boolean crush, float damage) {
        return CommonHooks.onPlayerAttackTarget(player, target) && AbilityServer.hurt(player, target, crush ? CRUSH_DAMAGE : TENTACLE_DAMAGE, damage);
    }

    private static void push(ServerPlayer player, LivingEntity target, double x, double z, double strength) {
        target.knockback(strength, -x, -z, AbilityServer.source(player, TENTACLE_DAMAGE), 0F);
        if (target instanceof ServerPlayer other) other.syncVelocity = true;
    }

    // ---- holding

    /** @param seen the creature the player's own game says it is, or -1; believed if it is about right */
    public static boolean grab(ServerPlayer player, float yaw, float pitch, int seen) {
        Motion motion = motion(player);
        if (motion.held.size() >= Tentacles.hands(player) || !usable(player, GRAB, ModConfig.SYNCED.grabCost.get())) return false;
        LivingEntity target = Tentacles.catchable(player, yaw, pitch, e -> e.hasData(HELD));
        if (seen >= 0 && (target == null || target.getId() != seen) && player.level().getEntity(seen) instanceof LivingEntity claimed && Tentacles.grabbable(player, claimed)) {
            Vec3 from = player.getEyePosition(), to = from.add(Aim.look(yaw, pitch).scale(Tentacles.grabRange(player)));
            if (Aim.meets(player, from, to, 1.5).contains(claimed) && player.hasLineOfSight(claimed)) target = claimed;
        }
        if (target == null || target.hasData(HELD)) return false;
        int side = motion.held.isEmpty() ? 0 : 1 - motion.held.getFirst().side;
        Held held = new Held(player, target, player.level().getGameTime(), Tentacles.grabTicks(player, target), side);
        if (!held.pet() && !CommonHooks.onPlayerAttackTarget(player, target)) return false;
        if (!Forms.spend(player, ModConfig.SYNCED.grabCost.get())) return false; // ready again some time after it is let go
        target.stopRiding();
        target.ejectPassengers();
        target.removeData(HURLED);
        target.setData(HELD, held);
        motion.held.add(held);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        tell(held);
        return true;
    }

    private static void tell(Held held) {
        long left = held.since + held.ticks - held.player.level().getGameTime();
        AbilityServer.show(held.player, Kind.HOLD, new Vec3(left, held.ticks, held.side), held.entity.getId(), true);
    }

    /** Lets go of one. It simply falls. */
    static void drop(Held held) {
        held.entity.removeData(HELD);
        Motion motion = motion(held.player);
        if (!motion.held.remove(held)) return;
        held.entity.resetFallDistance();
        AbilityServer.show(held.player, Kind.LET_GO, held.entity.getBoundingBox().getCenter(), held.entity.getId(), true);
        ModAttachments.setVitals(held.player, ModAttachments.vitals(held.player).withCooldown(GRAB, held.player.level().getGameTime(), cooldown(held.player, GRAB)));
    }

    static void dropAll(ServerPlayer player) {
        Motion motion = player.getExistingDataOrNull(MOTION);
        if (motion == null) return;
        for (Held held : List.copyOf(motion.held)) drop(held);
        motion.throwSince = -1;
    }

    /** Down into the ground with it, or two against each other. */
    public static boolean smash(ServerPlayer player) {
        Motion motion = motion(player);
        List<Held> victims = motion.held.stream().filter(held -> !held.pet()).toList();
        if (victims.isEmpty() || !AbilityServer.pay(player, SMASH, ModConfig.SYNCED.smashCost.get(), 0F)) return false;
        long now = player.level().getGameTime();
        for (Held held : victims) {
            held.slam = now;
            if (victims.size() > 1) {
                Vec3 right = Aim.look(player.getYRot() + 90F, 0F);
                held.ground = aside(held, 0F).add(right.scale(Math.signum(side(held)) * held.entity.getBbWidth() / 2));
            } else {
                Vec3 rest = aside(held, side(held)), spot = Tentacles.below(player, rest, 6);
                held.ground = spot == null ? rest.subtract(0, 2, 0) : spot.add(0, held.entity.getBbHeight() / 2, 0);
            }
        }
        AbilityServer.show(player, Kind.SMASH, victims.getFirst().ground, victims.size(), true);
        return true;
    }

    /** @param ticks the key was held */
    public static boolean hurl(ServerPlayer player, float yaw, float pitch, int ticks) {
        Motion motion = motion(player);
        long seen = motion.throwSince < 0 ? 0 : player.level().getGameTime() - motion.throwSince + SLACK;
        motion.throwSince = -1;
        if (motion.held.isEmpty() || !available(player, GRAB)) return false;
        float power = 0.25F + 0.75F * (float) Math.clamp(Math.min(ticks, seen) / (double) Tentacles.WIND_UP, 0, 1);
        Vec3 aim = player.getEyePosition().add(Aim.look(yaw, pitch).scale(Math.max(4, ModConfig.SYNCED.throwDistance.get())));
        for (Held held : List.copyOf(motion.held)) {
            LivingEntity target = held.entity;
            boolean pet = held.pet();
            drop(held);
            if (pet) continue; // set down, not thrown
            Vec3 way = aim.subtract(target.getBoundingBox().getCenter()).normalize().add(0, 0.22, 0);
            // Air takes 9 % of the speed each tick.
            target.setDeltaMovement(way.scale(ModConfig.SYNCED.throwDistance.get() * 0.115 * power));
            target.setOnGround(false);
            target.needsSync = true;
            target.setData(HURLED, new Hurled(player, power, player.level().getGameTime()));
            if (target instanceof ServerPlayer other) {
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
                other.applyPostImpulseGraceTime(FLIGHT);
            }
            AbilityServer.show(player, Kind.THROW, target.getBoundingBox().getCenter(), target.getId(), true);
        }
        player.level().gameEvent(player, GameEvent.PROJECTILE_SHOOT, player.position());
        return true;
    }

    private static float side(Held held) {
        return held.side == 0 ? -ASIDE : ASIDE;
    }

    /** Where the middle of a held creature belongs, so many degrees to the right of where the player looks. */
    private static Vec3 aside(Held held, float degrees) {
        ServerPlayer player = held.player;
        return player.getEyePosition().add(Aim.look(player.getYRot() + degrees, Math.clamp(player.getXRot(), -80F, 80F)).scale(AHEAD + held.entity.getBbWidth() / 2)).subtract(0, 0.3, 0);
    }

    private static Vec3 wanted(Held held, long now) {
        Vec3 rest = aside(held, side(held));
        long age = held.slam < 0 ? BACK : now - held.slam;
        if (age >= DOWN) return rest;
        return age < UP ? rest.add(0, 2, 0) : held.ground;
    }

    /** Once a tick, before the player moves. Whether it still can be held. */
    static void tick(ServerPlayer player, Motion motion) {
        climb(player, motion);
        pounds(player, motion);
        long now = player.level().getGameTime();
        for (Held held : List.copyOf(motion.held)) {
            LivingEntity target = held.entity;
            held.blind = player.hasLineOfSight(target) ? 0 : held.blind + 1;
            if (!target.isAlive() || target.isRemoved() || target.level() != player.level() || now - held.since >= held.ticks || held.blind > BLIND || !available(player, GRAB)
                    || target.isPassenger() || target.distanceTo(player) > Tentacles.grabRange(player) + TOO_FAR || target instanceof Player && !Tentacles.grabbable(player, target)) {
                drop(held);
                continue;
            }
            if ((now - held.since) % TOLD == 0) tell(held);
            if (held.slam >= 0 && now - held.slam == DOWN - 1) land(held);
            if (now - held.slam >= BACK) held.slam = -1;
            // Players are moved by their own game: it is only told where to.
            if (target instanceof ServerPlayer other) {
                Vec3 way = way(held, now);
                other.setDeltaMovement(way);
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
                other.applyPostImpulseGraceTime(SLACK);
                other.connection.resetFlyingTicks();
                other.resetFallDistance();
            }
        }
    }

    private static Vec3 way(Held held, long now) {
        Vec3 way = wanted(held, now).subtract(held.entity.getBoundingBox().getCenter());
        double most = held.slam >= 0 ? SWING : HAUL;
        return way.lengthSqr() > most * most ? way.normalize().scale(most) : way;
    }

    private static void land(Held held) {
        ServerPlayer player = held.player;
        LivingEntity target = held.entity;
        Vec3 spot = target.position();
        float damage = Tentacles.smashDamage(player);
        player.level().gameEvent(player, GameEvent.HIT_GROUND, spot);
        AbilityServer.show(player, Kind.POUND, spot, 1, true);
        crash(player, spot, ModConfig.SYNCED.smashRange.get(), damage / 2, target);
        attack(player, target, true, damage);
    }

    /** After whatever the creature wanted to do by itself: it stays where the tentacle holds it. */
    @SubscribeEvent
    static void after(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity target) || target.level().isClientSide()) return;
        Held held = target.getExistingDataOrNull(HELD);
        if (held != null && !(target instanceof Player)) {
            if (target instanceof Mob mob) mob.getNavigation().stop();
            target.setDeltaMovement(Vec3.ZERO);
            target.move(MoverType.SELF, way(held, target.level().getGameTime()));
            target.setDeltaMovement(Vec3.ZERO);
            target.resetFallDistance();
        }
        Hurled hurled = target.getExistingDataOrNull(HURLED);
        if (hurled != null) fly(target, hurled);
    }

    private static void fly(LivingEntity target, Hurled hurled) {
        ServerPlayer player = hurled.player;
        long age = target.level().getGameTime() - hurled.since;
        if (age > FLIGHT || !target.isAlive() || player.level() != target.level()) {
            target.removeData(HURLED);
            return;
        }
        if (age < 2) return;
        LivingEntity struck = player.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(0.35), e -> e != target && Aim.hurtable(player, e)).stream().findFirst().orElse(null);
        if (struck == null && !target.horizontalCollision && !target.verticalCollision && !target.onGround() && !target.isInWater()) return;
        target.removeData(HURLED);
        target.resetFallDistance();
        if (target.isInWater()) return;
        float damage = ModConfig.SYNCED.throwDamage.get().floatValue() * hurled.power + Tentacles.wrecks(player);
        AbilityServer.show(player, Kind.POUND, target.position(), 1, true);
        if (struck != null) {
            Vec3 speed = target.getDeltaMovement();
            if (attack(player, struck, true, damage)) push(player, struck, speed.x, speed.z, 0.8);
            target.setDeltaMovement(speed.scale(0.2));
        }
        if (Aim.hurtable(player, target)) attack(player, target, true, damage);
    }

    /** By a tentacle, or by the tendrils of a SculTech suit. */
    private static boolean caught(Entity entity) {
        return entity.hasData(HELD) || Sculk.pinned(entity);
    }

    /** The landing of a throw has a price of its own. */
    @SubscribeEvent
    static void fall(LivingFallEvent event) {
        if (event.getEntity().getExistingDataOrNull(HURLED) != null || caught(event.getEntity())) event.setCanceled(true);
    }

    /** What is held cannot bite. It still shoots, and a creeper still explodes. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void bite(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        Entity by = source.getDirectEntity();
        if (by != null && by == source.getEntity() && !(by instanceof Player) && by != event.getEntity() && caught(by) && !source.is(DamageTypeTags.IS_EXPLOSION)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void stay(EntityTeleportEvent.EnderEntity event) {
        if (caught(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void struck(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getInflictedDamage() >= ModConfig.SYNCED.grabBreak.get()) dropAll(player);
    }

    @SubscribeEvent
    static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) dropAll(player);
    }

    /** Logged out, changed the dimension, unloaded, gone. */
    @SubscribeEvent
    static void left(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof ServerPlayer player) dropAll(player);
        Held held = event.getEntity().getExistingDataOrNull(HELD);
        if (held != null) drop(held);
    }

    // ---- climbing

    /** On the ground: walks on them. */
    public static final int STRIDE = 3;
    /** Blocks fallen after which the ground is hit first, before the tentacles lift somebody up again. */
    public static final float HARD_FALL = 3F;

    /** @param how 0 lets go, 1 climbs, 2 hangs still, {@link #STRIDE} */
    static void grip(ServerPlayer player, Motion motion, int how) {
        boolean refused = how != 0 && (!holds(player, how) || how == STRIDE && motion.grip == 0 && player.fallDistance > HARD_FALL + 1);
        if (refused) how = 0;
        if (how == motion.grip && !refused) return;
        motion.grip = how;
        AbilityServer.show(player, Kind.GRIP, Vec3.ZERO, how, refused);
    }

    private static boolean holds(ServerPlayer player, int how) {
        return how == STRIDE ? Tentacles.canStride(player, 1) : Tentacles.canHang(player, 1);
    }

    /** Their feet are above it, but they walk over it all the same. */
    private static void gather(ServerPlayer player) {
        double lift = ModConfig.SYNCED.strideHeight.get() + 0.5;
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().expandTowards(0, -lift, 0).inflate(1, 0, 1), e -> e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof AbstractArrow)) {
            if (!entity.isRemoved()) entity.playerTouch(player);
        }
    }

    private static void climb(ServerPlayer player, Motion motion) {
        if (motion.grip == 0) return;
        long now = player.level().getGameTime();
        if (!holds(player, motion.grip) || now >= motion.gripPaidUntil && !Forms.spend(player, ModConfig.SYNCED.gripCost.get())) {
            motion.grip = 0;
            AbilityServer.show(player, Kind.GRIP, Vec3.ZERO, 0, true);
            return;
        }
        if (now >= motion.gripPaidUntil) {
            motion.gripPaidUntil = now + CLING_EVERY;
            AbilityServer.show(player, Kind.GRIP, Vec3.ZERO, motion.grip, false); // also for whoever has only just come into sight
        }
        AbilityServer.carry(player, motion, 2);
        if (motion.grip == STRIDE && !player.isSpectator()) gather(player);
    }

    static void stop(ServerPlayer player, Motion motion) {
        dropAll(player);
        if (motion.grip != 0) AbilityServer.show(player, Kind.GRIP, Vec3.ZERO, 0, true);
        motion.grip = 0;
        motion.pound = null;
    }

    private static Motion motion(ServerPlayer player) {
        return AbilityServer.motion(player);
    }

    // ---- for tests

    public static List<LivingEntity> holding(ServerPlayer player) {
        return motion(player).held.stream().map(held -> held.entity).toList();
    }

    private Grapple() {}
}
