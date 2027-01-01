package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Host;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/** The left half of a SculTech suit. It lives on its own charge, so it goes on when the FE are gone: tendril, blast, and Infest, which raises what it touched. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Sculk {
    private static final TagKey<EntityType<?>> CANNOT_BE_INFESTED = tag("cannot_be_infested"), CANNOT_BE_GRABBED = tag("cannot_be_grabbed");
    /** Ticks until a dead monster is gone and rises again. */
    private static final int FALLEN = 20;
    private static final int LOOKS = 5;
    private static final double SIGHT = 16, FOLLOW = 6, LEASH = 32, DRAG = 0.5;

    /** The sculk arm was on it. @param free by a Confluence: costs nothing, and there may be any number */
    record Touch(ServerPlayer by, long when, boolean free) {}

    /** Cannot leave that place. */
    record Pin(ServerPlayer by, Vec3 at, long until) {}

    /** It fights for them until then, and leaves nothing behind. */
    record Risen(ServerPlayer master, long ends) {}

    /** @param saved the monster as it was, null = one of the Brood's creatures takes its place */
    record Rising(long when, Vec3 at, float yaw, EntityType<?> type, @Nullable CompoundTag saved, boolean free) {}

    // Neither saved nor sent, only set.
    private static final Supplier<AttachmentType<Touch>> TOUCH = attachment("sculk_touch");
    private static final Supplier<AttachmentType<Pin>> PIN = attachment("sculk_pin");
    private static final Supplier<AttachmentType<Risen>> RISEN = attachment("sculk_risen");

    private Sculk() {}

    private static <T> Supplier<AttachmentType<T>> attachment(String name) {
        return Abilities.TYPES.register(name, () -> AttachmentType.<T>builder(() -> {
            throw new IllegalStateException("only set, never made up");
        }).build());
    }

    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, SculTech.id(name));
    }

    static void register() {} // the types above belong to the register of Abilities

    // ---- the charge, on both sides

    public static boolean worn(Player player) {
        return ModAttachments.form(player).wears(FormType.SCULTECH);
    }

    /** Paid with charge, and not with FE. */
    public static boolean side(Player player, String id) {
        return worn(player) && (id.equals(Abilities.TENDRIL) || id.equals(Abilities.BLAST));
    }

    /** Settled, with or without FE. */
    public static boolean ready(Player player) {
        return worn(player) && ModAttachments.form(player).ready() && player.isAlive() && !player.isSpectator();
    }

    public static float most(Player player) {
        return (float) (ModConfig.SYNCED.scultechCharge.get() + (Upgrade.DEEP_WELL.in(player) ? ModConfig.SYNCED.deepWell.get() : 0));
    }

    public static boolean affordable(Player player, int cost) {
        return player.hasInfiniteMaterials() || ModAttachments.vitals(player).charge() >= cost;
    }

    static boolean spend(ServerPlayer player, int cost) {
        if (!affordable(player, cost)) return false;
        if (!player.hasInfiniteMaterials()) ModAttachments.setVitals(player, ModAttachments.vitals(player).withCharge(ModAttachments.vitals(player).charge() - cost));
        return true;
    }

    public static void gain(ServerPlayer player, float amount) {
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withCharge(Math.min(most(player), ModAttachments.vitals(player).charge() + amount)));
    }

    /** Every half second, also while the suit is in them. Every change is a packet to the player. */
    public static void refill(ServerPlayer player) {
        boolean fused = ModAttachments.form(player).host() == Host.FUSED;
        if (!fused) ModAttachments.setVitals(player, ModAttachments.vitals(player).withCharge(0F));
        else if (!player.isOnFire()) gain(player, ModConfig.SYNCED.scultechRefill.get().floatValue() / 2F);
    }

    // ---- touched and held

    static void touch(ServerPlayer player, LivingEntity target, boolean free) {
        if (worn(player)) target.setData(TOUCH, new Touch(player, player.level().getGameTime(), free));
    }

    /** False: too big for that. */
    static boolean pin(ServerPlayer player, LivingEntity target, int ticks) {
        if (target.is(CANNOT_BE_GRABBED)) return false;
        target.setData(PIN, new Pin(player, target.position(), player.level().getGameTime() + ticks));
        return true;
    }

    static void free(LivingEntity target) {
        target.removeData(PIN);
    }

    static boolean pinned(Entity entity) {
        Pin pin = entity.getExistingDataOrNull(PIN);
        return pin != null && entity.level().getGameTime() < pin.until && pin.by.level() == entity.level() && !pin.by.isRemoved();
    }

    /** After whatever they wanted to do by themselves. */
    @SubscribeEvent
    static void after(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity target) || target.level().isClientSide()) return;
        if (target.hasData(RISEN)) target.clearFire(); // daylight
        Pin pin = target.getExistingDataOrNull(PIN);
        if (pin == null) return;
        if (!pinned(target)) {
            target.removeData(PIN);
            return;
        }
        if ((pin.until - target.level().getGameTime()) % 20 == 10 && Upgrade.LIVE_WIRE.in(pin.by)) AbilityServer.hurt(pin.by, target, Abilities.BARBS_DAMAGE, ModConfig.SYNCED.liveWire.get().floatValue());
        Vec3 back = pin.at.subtract(target.position());
        if (back.lengthSqr() > DRAG * DRAG) back = back.normalize().scale(DRAG);
        target.resetFallDistance();
        if (target instanceof ServerPlayer other) { // moved by their own game
            other.setDeltaMovement(back);
            other.connection.send(new ClientboundSetEntityMotionPacket(other));
            other.applyPostImpulseGraceTime(4);
            other.connection.resetFlyingTicks();
            return;
        }
        if (target instanceof Mob mob) mob.getNavigation().stop();
        target.setDeltaMovement(Vec3.ZERO);
        target.move(MoverType.SELF, back);
        target.setDeltaMovement(Vec3.ZERO);
    }

    // ---- Infest

    /** Somebody with such a suit killed it. */
    public static void killed(Player killer, LivingEntity dead) {
        if (killer instanceof ServerPlayer player && dead instanceof Enemy && !dead.hasData(RISEN) && ModAttachments.form(player).host() == Host.FUSED) gain(player, ModConfig.SYNCED.scultechKill.get().floatValue());
    }

    /** Last of all: nobody cancels this death any more. It drops what it always does. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void died(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob dead) || !(dead.level() instanceof ServerLevel level)) return;
        burst(dead);
        Touch touch = dead.getExistingDataOrNull(TOUCH);
        if (touch == null || !(dead instanceof Enemy) || dead instanceof Broodling || dead.hasData(RISEN) || dead.is(Tags.EntityTypes.BOSSES) || dead.is(CANNOT_BE_INFESTED)
                || dead instanceof OwnableEntity pet && pet.getOwnerReference() != null) return;
        ServerPlayer player = touch.by;
        long now = level.getGameTime();
        if (player.isRemoved() || player.level() != level || !ready(player) || now - touch.when > Abilities.ticks(ModConfig.SYNCED.scultechInfestTouch.get())) return;
        Motion motion = AbilityServer.motion(player);
        if (!touch.free && (count(player, motion) >= ModConfig.SYNCED.scultechInfestMost.get() + (Upgrade.WIDE_INFEST.in(player) ? ModConfig.SYNCED.wideInfest.get() : 0) || !spend(player, ModConfig.SYNCED.scultechInfestCost.get()))) return;
        // Those that think for themselves, like piglins, cannot be told whom to fight.
        CompoundTag saved = dead.targetSelector.getAvailableGoals().isEmpty() ? null : save(dead);
        motion.rising.add(new Rising(now + FALLEN, dead.position(), dead.getYRot(), dead.getType(), saved, touch.free));
    }

    private static long count(ServerPlayer player, Motion motion) {
        motion.risen.removeIf(mob -> mob.isRemoved() || !mob.isAlive());
        return motion.risen.size() + Brood.brood(player).size() + motion.rising.size();
    }

    private static CompoundTag save(Mob dead) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, dead.registryAccess());
        dead.saveWithoutId(out);
        CompoundTag saved = out.buildResult();
        for (String gone : List.of(Entity.TAG_PASSENGERS, "UUID", "leash", "Motion", "fall_distance")) saved.remove(gone);
        return saved;
    }

    private static void rise(ServerPlayer player, Motion motion, Rising rising) {
        ServerLevel level = player.level();
        int ticks = 20 * (ModConfig.SYNCED.scultechInfestSeconds.get() + (Upgrade.WIDE_INFEST.in(player) ? ModConfig.SYNCED.wideInfestSeconds.get() : 0));
        if (!level.isLoaded(net.minecraft.core.BlockPos.containing(rising.at))) return;
        if (rising.saved == null) {
            if (!Brood.rise(player, rising.at, rising.yaw, ticks)) return;
        } else {
            if (!(rising.type.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob)) return;
            mob.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), rising.saved));
            mob.snapTo(rising.at, rising.yaw, 0F);
            mob.setHealth(mob.getMaxHealth());
            mob.deathTime = mob.hurtTime = 0;
            mob.clearFire();
            mob.setCanPickUpLoot(false); // it would be gone with it
            mob.skipDropExperience();
            mob.targetSelector.removeAllGoals(goal -> true);
            mob.setData(RISEN, new Risen(player, level.getGameTime() + ticks));
            if (!level.addFreshEntity(mob)) return;
            motion.risen.add(mob);
        }
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, rising.at.x, rising.at.y + 0.5, rising.at.z, 30, 0.4, 0.5, 0.4, 0.03);
        level.sendParticles(ParticleTypes.SCULK_SOUL, rising.at.x, rising.at.y + 0.3, rising.at.z, 8, 0.3, 0.4, 0.3, 0.05);
        level.playSound(null, rising.at.x, rising.at.y, rising.at.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.5F, 1.5F);
        AbilityServer.show(player, Kind.RISE, rising.at, rising.free ? 1 : 0, true);
    }

    static void tick(ServerPlayer player, Motion motion) {
        if (motion.rising.isEmpty() && motion.risen.isEmpty()) return;
        long now = player.level().getGameTime();
        if (!ready(player)) {
            motion.rising.clear();
            motion.risen.forEach(Sculk::crumble);
            motion.risen.clear();
            return;
        }
        for (Rising rising : List.copyOf(motion.rising)) {
            if (now < rising.when) continue;
            motion.rising.remove(rising);
            rise(player, motion, rising);
        }
        for (Mob mob : motion.risen) {
            Risen risen = mob.getExistingDataOrNull(RISEN);
            if (mob.isRemoved() || !mob.isAlive() || risen == null) continue;
            if (now >= risen.ends || mob.level() != player.level()) {
                burst(mob);
                crumble(mob);
            }
            else if ((now + mob.getId()) % LOOKS == 0) lead(player, mob);
        }
        motion.risen.removeIf(mob -> mob.isRemoved() || !mob.isAlive());
    }

    /** Whom it fights: what is near and hostile, else it stays close to them. */
    private static void lead(ServerPlayer master, Mob mob) {
        LivingEntity target = mob.getTarget();
        if (target != null && (!target.isAlive() || !foe(master, mob, target) || target.distanceToSqr(master) > LEASH * LEASH)) target = null;
        if (target == null) {
            target = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(SIGHT), e -> e != mob && foe(master, mob, e) && Swarm.enemy(master, e) && mob.hasLineOfSight(e))
                    .stream().min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        }
        if (target != mob.getTarget()) mob.setTarget(target);
        mob.setAggressive(target != null);
        if (target == null && mob.distanceToSqr(master) > FOLLOW * FOLLOW) mob.getNavigation().moveTo(master, 1.1);
    }

    private static boolean foe(ServerPlayer master, Entity risen, LivingEntity target) {
        return !from(target, master) && Brood.mayHurt(master, target) && !(target instanceof Player other && other.isCreative());
    }

    /** One of their own. */
    static boolean from(Entity entity, Player master) {
        Risen risen = entity.getExistingDataOrNull(RISEN);
        return risen != null && risen.master == master;
    }

    /** It rose, and its time is not up. Also asked before it is saved: it never is. */
    public static boolean risen(Entity entity) {
        return entity.hasData(RISEN);
    }

    /** The Hive: it falls, or its time is up. */
    private static void burst(Mob mob) {
        Risen risen = mob.getExistingDataOrNull(RISEN);
        if (risen != null && ready(risen.master) && risen.master.level() == mob.level() && Upgrade.HIVE.in(risen.master)) Brood.burst(mob, risen.master, mob.getTarget(), ModConfig.SYNCED.hive.get());
    }

    private static void crumble(Mob mob) {
        if (mob.isRemoved() || !(mob.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, mob.getX(), mob.getY(0.5), mob.getZ(), 24, mob.getBbWidth() / 3, mob.getBbHeight() / 4, mob.getBbWidth() / 3, 0.03);
        level.playSound(null, mob.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 0.6F, 0.8F);
        mob.discard();
    }

    // ---- the rules they keep

    private static @Nullable ServerPlayer master(@Nullable Entity entity) {
        Risen risen = entity == null ? null : entity.getExistingDataOrNull(RISEN);
        return risen == null ? null : risen.master;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void guard(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        Entity by = event.getSource().getEntity();
        ServerPlayer master = master(by);
        if (master != null) {
            if (target == by) return;
            if (!foe(master, by, target)) {
                event.setCanceled(true);
                return;
            }
            if (target instanceof Player) event.setAmount(event.getAmount() * (float) ModConfig.SYNCED.pvpDamage.getAsDouble());
            target.setLastHurtByPlayer(master, 100); // their kills are the player's
        } else if (by instanceof Player player && from(target, player)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void pass(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide() || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) return;
        Projectile arrow = event.getProjectile();
        ServerPlayer master = master(arrow.getOwner());
        if (master != null && !foe(master, arrow.getOwner(), target) || arrow.getOwner() instanceof Player player && from(target, player)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void choose(LivingChangeTargetEvent event) {
        ServerPlayer master = master(event.getEntity());
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (master != null && target != null && !foe(master, event.getEntity(), target)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void drops(LivingDropsEvent event) {
        if (risen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void grief(EntityMobGriefingEvent event) {
        if (risen(event.getEntity())) event.setCanGrief(false);
    }

    // What comes out of these would be an ordinary monster.

    @SubscribeEvent
    static void split(MobSplitEvent event) {
        if (risen(event.getParent())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void turn(LivingConversionEvent.Pre event) {
        if (risen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void travel(EntityTravelToDimensionEvent event) {
        if (risen(event.getEntity())) event.setCanceled(true);
    }
}
