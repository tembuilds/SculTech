package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import java.util.Optional;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** The copy of its wearer that a Mirror Swarm builds. It stands there, enemies go for it and cannot hurt it, and at the end it bursts. Never saved. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Mirror extends Mob implements OwnableEntity {
    static final DeferredRegister.Entities TYPES = DeferredRegister.createEntities(SculTech.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<Mirror>> TYPE = TYPES.registerEntityType("mirror", Mirror::new, MobCategory.MISC,
            b -> b.sized(0.6F, 1.8F).eyeHeight(1.62F).noSave().noSummon().noLootTable().clientTrackingRange(8));
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER = SynchedEntityData.defineId(Mirror.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
    private static final double AHEAD = 1.5;

    /** Server only. */
    private @Nullable ServerPlayer master;

    private Mirror(EntityType<? extends Mirror> type, Level level) {
        super(type, level);
    }

    @SubscribeEvent
    static void attributes(EntityAttributeCreationEvent event) {
        event.put(TYPE.get(), createMobAttributes().add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).build());
    }

    /** Before the player, or where they stand if there is no room. */
    static Mirror build(ServerPlayer player, float yaw) {
        Mirror mirror = new Mirror(TYPE.get(), player.level());
        mirror.master = player;
        mirror.entityData.set(OWNER, Optional.of(EntityReference.of(player)));
        Vec3 way = Aim.look(yaw, 0F).scale(AHEAD);
        boolean room = player.level().noCollision(player, player.getBoundingBox().expandTowards(way));
        mirror.snapTo(room ? player.position().add(way) : player.position(), yaw, 0F);
        mirror.setYBodyRot(yaw);
        mirror.setYHeadRot(yaw);
        player.level().addFreshEntity(mirror);
        mirror.lure(player);
        return mirror;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference() {
        return entityData.get(OWNER).orElse(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (master == null || master.isRemoved() || !master.isAlive() || master.level() != level() || !ModAttachments.form(master).wears(FormType.SILT)) discard();
        else if (tickCount >= 20 * ModConfig.SYNCED.mirrorSeconds.get()) burst(master);
        else if (tickCount % 10 == 0) lure(master);
    }

    /** Whoever is after the player, and whoever would be. */
    private void lure(ServerPlayer player) {
        double range = ModConfig.SYNCED.mirrorRange.get();
        for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(range), mob -> mob.distanceToSqr(this) <= range * range && !(mob instanceof OwnableEntity pet && pet.getOwner() == player))) {
            LivingEntity target = mob.getTarget();
            if (target != player && (target != null || !(mob instanceof Enemy) || mob instanceof NeutralMob)) continue;
            mob.setTarget(this);
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, this);
        }
    }

    private void burst(ServerPlayer player) {
        double range = ModConfig.SYNCED.mirrorBurst.get();
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), e -> e.getBoundingBox().distanceToSqr(position()) <= range * range)) {
            if (hasLineOfSight(target) && (Swarm.enemy(player, target) || target instanceof Mob mob && mob.getTarget() == this && Aim.hurtable(player, target))) {
                AbilityServer.hurt(player, target, Abilities.SWARM_DAMAGE, ModConfig.SYNCED.mirrorDamage.get().floatValue());
            }
        }
        AbilityServer.show(player, Kind.MIRROR, getBoundingBox().getCenter(), 0, true);
        discard();
    }

    /** Blows go through it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, damage);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }
}
