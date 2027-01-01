package dev.scultech.ability;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.Forms;
import dev.scultech.form.Nanobots;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/** What the ability cards unlock, on Sneak + move. As with all abilities the player's own game moves them, see client.ability.Drive. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class SuitAbility {
    /** Blocks per tick. */
    public static final double BURST_SPEED = 2, DROP_SPEED = 1.8;
    /** Ticks a drop may take. */
    public static final int DROP_MOST = 100;
    private static final int SLACK = 4;
    /** Blocks fallen from which a slam counts as a hard one. */
    private static final double HARD = 3;

    private static final Identifier ROOTED = SculTech.id("rooted");
    private static final Map<Holder<Attribute>, AttributeModifier> ROOTS = Map.of(
            Attributes.MOVEMENT_SPEED, new AttributeModifier(ROOTED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            Attributes.JUMP_STRENGTH, new AttributeModifier(ROOTED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
            Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(ROOTED, 1, AttributeModifier.Operation.ADD_VALUE),
            Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, new AttributeModifier(ROOTED, 1, AttributeModifier.Operation.ADD_VALUE));

    /** The air in which projectiles hang. */
    static final class Field {
        final Vec3 centre;
        final long until;
        final Set<Projectile> held = new HashSet<>();

        Field(Vec3 centre, long until) {
            this.centre = centre;
            this.until = until;
        }
    }

    static final class Burst {
        final long until;
        final Set<LivingEntity> hit = new HashSet<>();
        Vec3 last;

        Burst(long until, Vec3 last) {
            this.until = until;
            this.last = last;
        }
    }

    // ---- both sides ----

    /** FE. */
    public static int cost(SuitModule card) {
        ModConfig.Synced config = ModConfig.SYNCED;
        return switch (card) {
            case GROUND_SLAM -> config.slamCost.get();
            case BULWARK -> config.bulwarkCost.get();
            case SONIC_BURST -> config.sonicCost.get();
            case STASIS_PULSE -> config.stasisCost.get();
            case DUST_FORM -> config.dustCost.get();
            case MIRROR_SWARM -> config.mirrorCost.get();
            default -> 0;
        };
    }

    /** Nanobots it uses up. */
    public static int reserve(SuitModule card) {
        return card == SuitModule.DUST_FORM ? ModConfig.SYNCED.dustReserve.get() : card == SuitModule.MIRROR_SWARM ? ModConfig.SYNCED.mirrorReserve.get() : 0;
    }

    /** Nobody starts one of these from a saddle. */
    public static boolean moves(SuitModule card) {
        return card != SuitModule.STASIS_PULSE && card != SuitModule.MIRROR_SWARM;
    }

    public static int burstTicks() {
        return Math.max(1, (int) Math.ceil(ModConfig.SYNCED.sonicDistance.get() / BURST_SPEED));
    }

    private static int ticks(double seconds) {
        return Math.max(1, (int) Math.round(seconds * 20));
    }

    /** Held in place by a Bulwark or a Confluence. */
    public static boolean rooted(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(ROOTED);
    }

    // ---- server ----

    static void use(ServerPlayer player, float yaw, float pitch) {
        SuitModule card = SuitModule.ability(player);
        if (card == null) return;
        Motion motion = AbilityServer.motion(player);
        if (DustForm.is(player)) { // pressed again: enough
            DustForm.end(player);
            return;
        }
        if (moves(card) && player.isPassenger()) return;
        int units = reserve(card);
        if (ModAttachments.vitals(player).nanobots() < units) {
            Forms.say(player, "nanobots_few");
            return;
        }
        if (!AbilityServer.pay(player, card.getSerializedName(), cost(card), 0F)) return;
        if (units > 0) Nanobots.scatter(player, units);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        long now = player.level().getGameTime();
        switch (card) {
            case GROUND_SLAM -> {
                if (player.onGround() || now - motion.lastGround <= SLACK) {
                    slam(player, 0);
                } else {
                    motion.slamFrom = player.getY();
                    motion.slamUntil = now + DROP_MOST;
                }
            }
            case BULWARK -> {
                motion.stored = 0F;
                motion.bulwarkUntil = now + ticks(ModConfig.SYNCED.bulwarkSeconds.get());
                root(player, true);
                AbilityServer.show(player, Kind.BULWARK, Vec3.ZERO, (int) (motion.bulwarkUntil - now), true);
            }
            case SONIC_BURST -> {
                motion.burst = new Burst(now + burstTicks() + SLACK, player.position());
                AbilityServer.carry(player, motion, SLACK);
                AbilityServer.show(player, Kind.SONIC, Aim.look(yaw, pitch), burstTicks(), false);
            }
            case STASIS_PULSE -> {
                endField(player, motion);
                int ticks = ticks(ModConfig.SYNCED.stasisSeconds.get());
                motion.field = new Field(player.getBoundingBox().getCenter(), now + ticks);
                AbilityServer.show(player, Kind.STASIS, motion.field.centre, ticks, true);
                slow(player, motion.field, now);
            }
            case DUST_FORM -> DustForm.begin(player, motion);
            case MIRROR_SWARM -> {
                Mirror mirror = Mirror.build(player, yaw);
                AbilityServer.show(player, Kind.MIRROR, mirror.getBoundingBox().getCenter(), mirror.getId(), true);
            }
            default -> {}
        }
    }

    static void tick(ServerPlayer player, Motion motion) {
        long now = player.level().getGameTime();
        if (motion.slamUntil > 0) {
            AbilityServer.carry(player, motion, SLACK);
            if (player.onGround()) {
                double fallen = Math.max(0, motion.slamFrom - player.getY());
                motion.slamUntil = 0;
                slam(player, fallen);
            } else if (now >= motion.slamUntil || player.isInWater() || player.isPassenger()) {
                motion.slamUntil = 0;
            }
        }
        if (motion.bulwarkUntil > 0 && now >= motion.bulwarkUntil) {
            float stored = Math.min(motion.stored, ModConfig.SYNCED.bulwarkMost.get().floatValue());
            endBulwark(player, motion);
            if (stored > 0F) {
                shock(player, ModConfig.SYNCED.bulwarkRange.get(), stored);
                AbilityServer.show(player, Kind.SLAM, player.position(), ModConfig.SYNCED.bulwarkRange.get().intValue(), true);
            }
        }
        if (motion.burst != null) burst(player, motion, motion.burst, now);
        if (motion.field != null) {
            if (now >= motion.field.until) endField(player, motion);
            else if (now % 10 == 0) slow(player, motion.field, now);
        }
        DustForm.tick(player, motion);
    }

    /** The suit is off, out of power or dead. */
    static void stop(ServerPlayer player, Motion motion) {
        motion.slamUntil = 0;
        motion.burst = null;
        endBulwark(player, motion);
        endField(player, motion);
        DustForm.end(player);
    }

    private static void slam(ServerPlayer player, double fallen) {
        ModConfig.Synced config = ModConfig.SYNCED;
        shock(player, config.slamRange.get(), (float) (config.slamDamage.get() + Math.min(fallen * config.slamFall.get(), config.slamFallMost.get())));
        AbilityServer.show(player, Kind.SLAM, player.position(), config.slamRange.get().intValue() | (fallen >= HARD ? AbilityPayloads.Show.HARD : 0), true);
    }

    /** Everything around them is hit and thrown back. */
    private static void shock(ServerPlayer player, double range, float damage) {
        for (LivingEntity target : around(player, player.position(), range)) {
            if (player.hasLineOfSight(target) && AbilityServer.hurt(player, target, SLAM_DAMAGE, damage)) push(player, target, target.position().subtract(player.position()), 1.6, SLAM_DAMAGE);
        }
    }

    private static List<LivingEntity> around(ServerPlayer player, Vec3 middle, double range) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().move(middle.subtract(player.position())).inflate(range), e -> Aim.hurtable(player, e) && e.getBoundingBox().distanceToSqr(middle) <= range * range);
    }

    private static void push(ServerPlayer player, LivingEntity target, Vec3 away, double strength, ResourceKey<DamageType> type) {
        target.knockback(strength, -away.x, -away.z, AbilityServer.source(player, type), 0F);
        if (target instanceof ServerPlayer other) other.syncVelocity = true;
    }

    private static void burst(ServerPlayer player, Motion motion, Burst burst, long now) {
        AbilityServer.carry(player, motion, SLACK);
        Vec3 step = player.position().subtract(burst.last);
        // Slower than this they have stopped, or not yet begun.
        if (step.length() > BURST_SPEED / 4) {
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().expandTowards(step.scale(-1)).inflate(0.8), e -> Aim.hurtable(player, e) && !burst.hit.contains(e))) {
                burst.hit.add(target);
                if (!AbilityServer.hurt(player, target, SONIC_DAMAGE, ModConfig.SYNCED.sonicDamage.get().floatValue())) continue;
                push(player, target, step, 1, SONIC_DAMAGE);
                AbilityServer.show(player, Kind.HIT, target.getBoundingBox().getCenter(), 0, true);
            }
        }
        burst.last = player.position();
        if (now >= burst.until) motion.burst = null;
    }

    private static void slow(ServerPlayer player, Field field, long now) {
        for (LivingEntity target : around(player, field.centre, ModConfig.SYNCED.stasisRange.get())) {
            if (Swarm.enemy(player, target)) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) Math.min(20, field.until - now), ModConfig.SYNCED.stasisSlow.get() - 1), player);
        }
    }

    /** What hung there falls down; what flies by its own power is gone. */
    private static void endField(ServerPlayer player, Motion motion) {
        Field field = motion.field;
        if (field == null) return;
        motion.field = null;
        for (Projectile projectile : field.held) {
            if (projectile.isRemoved()) continue;
            if (projectile instanceof AbstractHurtingProjectile || projectile instanceof ShulkerBullet || projectile instanceof FireworkRocketEntity) {
                projectile.discard();
            } else {
                projectile.setDeltaMovement(Vec3.ZERO);
                projectile.needsSync = true;
            }
        }
        AbilityServer.show(player, Kind.STASIS, field.centre, 0, true);
    }

    /** Asked on both sides, or it would fly on for whoever watches. */
    public static boolean holds(Vec3 centre, Projectile projectile) {
        double range = ModConfig.SYNCED.stasisRange.get();
        return projectile.getDeltaMovement().lengthSqr() > 1.0E-4 && projectile.position().distanceToSqr(centre) <= range * range;
    }

    @SubscribeEvent
    static void hang(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile projectile) || !(projectile.level() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            Motion motion = player.getExistingDataOrNull(MOTION);
            if (motion == null || motion.field == null || projectile.getOwner() == player || !holds(motion.field.centre, projectile)) continue;
            motion.field.held.add(projectile);
            event.setCanceled(true);
            return;
        }
    }

    static void root(ServerPlayer player, boolean on) {
        ROOTS.forEach((attribute, modifier) -> {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) return;
            if (on) instance.addOrUpdateTransientModifier(modifier);
            else instance.removeModifier(modifier);
        });
    }

    private static void endBulwark(ServerPlayer player, Motion motion) {
        if (motion.bulwarkUntil == 0) return;
        motion.bulwarkUntil = 0;
        motion.stored = 0F;
        root(player, false);
        AbilityServer.show(player, Kind.BULWARK, Vec3.ZERO, 0, true);
    }

    private static @Nullable Motion motion(LivingEntity entity) {
        return entity instanceof ServerPlayer player ? player.getExistingDataOrNull(MOTION) : null;
    }

    /** Last, so that it keeps a part of what would really have hurt. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void brace(LivingDamageEvent.Pre event) {
        Motion motion = motion(event.getEntity());
        if (motion == null || motion.bulwarkUntil == 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float kept = event.getNewDamage() * ModConfig.SYNCED.bulwarkLess.get().floatValue() / 100F;
        motion.stored += kept;
        event.setNewDamage(event.getNewDamage() - kept);
    }

    @SubscribeEvent
    static void land(LivingFallEvent event) {
        Motion motion = motion(event.getEntity());
        if (motion != null && motion.slamUntil > 0) event.setCanceled(true);
    }

    private SuitAbility() {}
}
