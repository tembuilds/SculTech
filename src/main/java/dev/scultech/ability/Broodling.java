package dev.scultech.ability;

import dev.scultech.ModConfig;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.PlayerTeam;
import org.jspecify.annotations.Nullable;

/** A creature that a Brood called. Fights for one player, is gone when its time is up or that player is, and leaves nothing behind. Never saved. */
public class Broodling extends PathfinderMob implements OwnableEntity, RangedAttackMob {
    /** Ticks it takes to climb out of the ground. */
    public static final int RISE = 16;
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER = SynchedEntityData.defineId(Broodling.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
    /** Game time. */
    private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(Broodling.class, EntityDataSerializers.LONG), ENDS = SynchedEntityData.defineId(Broodling.class, EntityDataSerializers.LONG);
    /** Blocks from the player: goes to them, is brought there, lets go of whatever it fights. */
    private static final double FOLLOW = 6, FETCH = 14, LEASH = 24;

    /** This very player, not whoever has the same id later. Server only. */
    @Nullable ServerPlayer master;

    public Broodling(EntityType<? extends Broodling> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.MAX_HEALTH, 24);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty()).define(BORN, 0L).define(ENDS, 0L);
    }

    void belongTo(ServerPlayer player, int ticks) {
        master = player;
        entityData.set(OWNER, Optional.of(EntityReference.of(player)));
        entityData.set(BORN, level().getGameTime());
        entityData.set(ENDS, level().getGameTime() + ticks);
    }

    public boolean isBehemoth() {
        return getType() == Brood.BEHEMOTH.get();
    }

    public boolean isArcher() {
        return getType() == Brood.ARCHER.get();
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference() {
        return entityData.get(OWNER).orElse(null);
    }

    public boolean isFrom(Player player) {
        EntityReference<LivingEntity> owner = getOwnerReference();
        return owner != null && owner.matches(player);
    }

    /** Game time at which it falls apart. */
    public long ends() {
        return entityData.get(ENDS);
    }

    public long born() {
        return entityData.get(BORN);
    }

    void liveLonger(int ticks) {
        entityData.set(ENDS, ends() + ticks);
    }

    /** 0 below the ground .. 1 all out. */
    public float risen(float partial) {
        return Math.clamp((level().getGameTime() - born() + partial) / RISE, 0F, 1F);
    }

    // ---- mind ----

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (getType() == Brood.ARCHER.get()) goalSelector.addGoal(2, new RangedAttackGoal(this, 1.1, 30, 14F));
        else goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(4, new Follow());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || risen(0F) < 1F;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (master == null || tickCount % 5 != 0) return;
        LivingEntity target = quarry(master);
        if (target != getTarget()) setTarget(target);
        setAggressive(target != null);
    }

    /** What the player hits comes first, then what hits the player, then what hits it. */
    private @Nullable LivingEntity quarry(ServerPlayer master) {
        if (distanceToSqr(master) > LEASH * LEASH) return null;
        for (LivingEntity target : new LivingEntity[] {Brood.recent(master, master.getLastHurtMob(), master.getLastHurtMobTimestamp()),
                Brood.recent(master, master.getLastHurtByMob(), master.getLastHurtByMobTimestamp()), getLastHurtByMob(), getTarget()}) {
            if (target != null && target.isAlive() && target.level() == level() && target.distanceToSqr(master) < LEASH * LEASH && Brood.mayHurt(master, target)) return target;
        }
        return null;
    }

    /** Comes along like a pet. */
    private final class Follow extends Goal {
        private int next;

        Follow() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return master != null && !master.isSpectator() && distanceToSqr(master) > FOLLOW * FOLLOW;
        }

        @Override
        public boolean canContinueToUse() {
            return master != null && !getNavigation().isDone() && distanceToSqr(master) > 9;
        }

        @Override
        public void start() {
            next = 0;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (master == null) return;
            getLookControl().setLookAt(master, 10F, getMaxHeadXRot());
            if (--next > 0) return;
            next = adjustedTickDelay(10);
            getNavigation().moveTo(master, 1.25);
        }
    }

    // ---- fighting ----

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(level() instanceof ServerLevel level)) return;
        ItemStack bow = getMainHandItem(), ammunition = new ItemStack(Items.ARROW);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammunition, power, bow);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Brood.shot(arrow, this);
        double x = target.getX() - getX(), y = target.getY(1.0 / 3) - arrow.getY(), z = target.getZ() - getZ();
        Projectile.spawnProjectileUsingShoot(arrow, level, ammunition, x, y + Math.sqrt(x * x + z * z) * arrow.getTrajectoryCorrectionFactor(), z, 1.6F, 4F);
        playSound(SoundEvents.SKELETON_SHOOT, 0.8F, 0.7F + random.nextFloat() * 0.2F);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return master != null && Brood.mayHurt(master, target) && super.canAttack(target);
    }

    @Override
    public @Nullable PlayerTeam getTeam() {
        PlayerTeam own = super.getTeam();
        return own != null || !(getOwner() instanceof Player owner) ? own : owner.getTeam();
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return getOwner() == other || super.considersEntityAsAlly(other);
    }

    // ---- the end ----

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            climb();
        } else if (isAlive()) {
            if (master == null || master.isRemoved() || !Brood.keeps(master) || master.level() != level()) Brood.vanish(this);
            else if (level().getGameTime() >= ends()) Brood.crumble(this);
            else if (distanceToSqr(master) > FETCH * FETCH && getTarget() == null || distanceToSqr(master) > LEASH * LEASH) Brood.fetch(this, master);
        }
    }

    /** Earth thrown up while it climbs out. */
    private void climb() {
        if (risen(0F) >= 1F) return;
        BlockState ground = level().getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ()));
        for (int i = isBehemoth() ? 12 : 5; i > 0; i--) {
            if (!ground.isAir()) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), getRandomX(0.8), getY() + 0.1, getRandomZ(0.8), 0, 0.15, 0);
        }
        level().addParticle(ParticleTypes.SCULK_CHARGE_POP, getRandomX(0.7), getY() + 0.1, getRandomZ(0.7), 0, 0.05, 0);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && !level().isClientSide()) Brood.burst(this);
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    /** Not even the bow. */
    @Override
    protected void dropEquipment(ServerLevel level) {}

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ---- what must not happen to it ----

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

    // ---- voice ----

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.SCULK_CLICKING;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SCULK.hitSound().map(Holder::value).orElse(SoundEvents.SCULK_CLICKING_STOP);
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SCULK_CATALYST.breakSound().map(Holder::value).orElse(SoundEvents.SCULK_CLICKING_STOP);
    }

    @Override
    public float getVoicePitch() {
        return (isBehemoth() ? 0.5F : 0.8F) + random.nextFloat() * 0.2F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        SoundEvents.SCULK.stepSound().ifPresent(sound -> playSound(sound.value(), isBehemoth() ? 0.6F : 0.2F, isBehemoth() ? 0.6F : 1F));
    }

    float damage() {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * (isArcher() ? ModConfig.SYNCED.archerDamage.get().floatValue() / 100F : 1F);
    }
}
