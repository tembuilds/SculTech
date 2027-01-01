package dev.scultech.ability;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** What the Brood calls out of the ground, and the rules its creatures keep. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Brood {
    static final DeferredRegister.Entities TYPES = DeferredRegister.createEntities(SculTech.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<Broodling>> WALKER = type("infested_zombie", 0.6F, 1.95F, 1.74F), ARCHER = type("infested_skeleton", 0.6F, 1.99F, 1.74F),
            BEHEMOTH = type("behemoth", 0.95F, 2.95F, 2.6F);

    /** How long a fight of the player's counts, in ticks. */
    private static final int MEMORY = 200;
    /** Arrows in the air and who shot them, because the archer may be gone when they land. Server thread only. */
    private static final Map<Projectile, Broodling> ARROWS = new WeakHashMap<>();

    private static DeferredHolder<EntityType<?>, EntityType<Broodling>> type(String name, float width, float height, float eyes) {
        // Nothing but the ability makes them, and no world remembers them.
        return TYPES.registerEntityType(name, Broodling::new, MobCategory.MISC, b -> b.sized(width, height).eyeHeight(eyes).noSave().noSummon().noLootTable().clientTrackingRange(8));
    }

    @SubscribeEvent
    static void attributes(EntityAttributeCreationEvent event) {
        for (var type : List.of(WALKER, ARCHER, BEHEMOTH)) event.put(type.get(), Broodling.attributes().build());
    }

    // ---- calling ----

    static boolean call(ServerPlayer player, float yaw) {
        List<Broodling> brood = brood(player);
        if (brood.stream().filter(b -> !b.isBehemoth()).count() >= broodMost(player)) return refuse(player, "full");
        Motion motion = AbilityServer.motion(player);
        boolean archer = Upgrade.ARCHERS.in(player) && motion.called % 2 == 1;
        ModConfig.Synced config = ModConfig.SYNCED;
        int seconds = config.callSeconds.get() + (Upgrade.LONG_LIFE.in(player) ? config.longLife.get() : 0);
        double health = config.callHealth.get() + (Upgrade.THICK_SHELLS.in(player) ? config.thickShells.get() : 0);
        double damage = config.callDamage.get() + (Upgrade.SHARP_TEETH.in(player) ? config.sharpTeeth.get() : 0);
        if (!raise(player, yaw, archer ? ARCHER.get() : WALKER.get(), CALL, health, damage, seconds)) return false;
        motion.called++;
        return true;
    }

    static boolean behemoth(ServerPlayer player, float yaw) {
        if (brood(player).stream().anyMatch(Broodling::isBehemoth)) return refuse(player, "full");
        ModConfig.Synced config = ModConfig.SYNCED;
        return raise(player, yaw, BEHEMOTH.get(), Abilities.BEHEMOTH, config.behemothHealth.get(), config.behemothDamage.get(), config.behemothSeconds.get());
    }

    private static boolean raise(ServerPlayer player, float yaw, EntityType<Broodling> type, String id, double health, double damage, int seconds) {
        if (!usable(player, id, callCost())) return false;
        ServerLevel level = player.level();
        Broodling creature = type.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (creature == null) return false;
        // In sight, but not where the player aims: by turns on the right and on the left.
        float aside = player.level().getGameTime() / 20 % 2 == 0 ? 50F : -50F;
        if (!place(creature, player.blockPosition(), BlockPos.containing(player.position().add(Aim.look(yaw + aside, 0F).scale(creature.isBehemoth() ? 3.5 : 2.5))))) return refuse(player, "no_room");
        if (!AbilityServer.pay(player, id, callCost(), 0F)) return false;
        return add(player, creature, yaw, health, damage, seconds);
    }

    /** In place of a monster that the sculk half of a SculTech suit raises. */
    static boolean rise(ServerPlayer player, Vec3 at, float yaw, int ticks) {
        Broodling creature = WALKER.get().create(player.level(), EntitySpawnReason.MOB_SUMMONED);
        if (creature == null) return false;
        creature.snapTo(at);
        return add(player, creature, yaw, ModConfig.SYNCED.callHealth.get(), ModConfig.SYNCED.callDamage.get(), ticks / 20);
    }

    private static boolean add(ServerPlayer player, Broodling creature, float yaw, double health, double damage, int seconds) {
        set(creature, Attributes.MAX_HEALTH, health);
        set(creature, Attributes.ATTACK_DAMAGE, damage * ModConfig.SYNCED.abilityDamage.getAsDouble());
        if (creature.isBehemoth()) {
            set(creature, Attributes.KNOCKBACK_RESISTANCE, 0.8);
            set(creature, Attributes.ATTACK_KNOCKBACK, 1.5);
            set(creature, Attributes.STEP_HEIGHT, 1);
        }
        if (creature.isArcher()) creature.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        creature.setHealth(creature.getMaxHealth());
        creature.setYRot(yaw);
        creature.setYHeadRot(yaw);
        creature.setYBodyRot(yaw);
        creature.belongTo(player, seconds * 20);
        if (!player.level().addFreshEntity(creature)) return false;
        AbilityServer.motion(player).brood.add(creature);
        AbilityServer.show(player, Kind.CALL, creature.position(), creature instanceof Broodling brood && brood.isBehemoth() ? 1 : 0, true);
        return true;
    }

    private static void set(Broodling creature, Holder<Attribute> attribute, double value) {
        creature.getAttribute(attribute).setBaseValue(value);
    }

    private static boolean refuse(ServerPlayer player, String why) {
        player.sendOverlayMessage(Component.translatable("message.scultech.brood." + why));
        return false;
    }

    /** Firm ground with room above it: there, else as near to it as possible. Never through a wall, seen from the player. */
    private static boolean place(Broodling creature, BlockPos middle, BlockPos wanted) {
        List<BlockPos> near = BlockPos.betweenClosedStream(middle.offset(-3, -3, -3), middle.offset(3, 2, 3)).map(BlockPos::immutable)
                .sorted(java.util.Comparator.comparingDouble(pos -> pos.distSqr(wanted))).toList();
        // Not inside somebody else, unless there is no other place.
        return near.stream().anyMatch(pos -> stand(creature, middle, pos) && creature.level().getEntitiesOfClass(LivingEntity.class, creature.getBoundingBox(), e -> e != creature && !e.isSpectator()).isEmpty())
                || near.stream().anyMatch(pos -> stand(creature, middle, pos));
    }

    private static boolean stand(Broodling creature, BlockPos player, BlockPos pos) {
        var level = creature.level();
        if (!level.hasChunkAt(pos)) return false;
        double floor = level.getBlockFloorHeight(pos);
        if (!level.getFluidState(pos).isEmpty() || Double.isInfinite(floor) || floor > 0.5 || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) && floor <= 0) return false;
        creature.snapTo(pos.getX() + 0.5, pos.getY() + Math.max(0, floor), pos.getZ() + 0.5, creature.getYRot(), 0F);
        if (!level.noCollision(creature)) return false;
        Vec3 eyes = Vec3.atBottomCenterOf(player).add(0, 1.4, 0);
        return level.clip(new net.minecraft.world.level.ClipContext(eyes, creature.position().add(0, 1.2, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, creature))
                .getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** It fell behind. */
    static void fetch(Broodling creature, ServerPlayer player) {
        if (creature.tickCount % 10 != 0 || !player.onGround()) return;
        Vec3 before = creature.position();
        BlockPos beside = player.blockPosition().offset(creature.getRandom().nextIntBetweenInclusive(-2, 2), 0, creature.getRandom().nextIntBetweenInclusive(-2, 2));
        creature.getNavigation().stop();
        creature.setTarget(null);
        if (!place(creature, player.blockPosition(), beside)) creature.setPos(before);
    }

    // ---- living and ending ----

    /** Those that are left, oldest first. */
    static List<Broodling> brood(ServerPlayer player) {
        List<Broodling> brood = AbilityServer.motion(player).brood;
        brood.removeIf(b -> b.isRemoved() || !b.isAlive());
        return brood;
    }

    /** Out, or at most shaking its head. */
    static boolean keeps(ServerPlayer player) {
        FormState form = ModAttachments.form(player);
        return player.isAlive() && !player.isSpectator() && form.worn().filter(worn -> worn == FormType.BROOD || worn == FormType.SCULTECH).isPresent()
                && form.scene().filter(scene -> scene.type().kind != SceneType.Kind.NEUTRAL).isEmpty();
    }

    /** Creatures in places where nothing moves cannot see for themselves that it is over. */
    static void tick(ServerPlayer player, Motion motion) {
        if (motion.brood.isEmpty()) return;
        boolean keeps = keeps(player);
        // One tick later than they would do it: crumbling may burst.
        for (Broodling creature : List.copyOf(brood(player))) if (!keeps || creature.level() != player.level() || player.level().getGameTime() > creature.ends()) vanish(creature);
    }

    /** Gone at once, without a burst. */
    static void vanish(Broodling creature) {
        crumbs(creature, 14);
        creature.discard();
    }

    /** Its time is up. */
    static void crumble(Broodling creature) {
        burst(creature);
        crumbs(creature, 30);
        creature.level().playSound(null, creature.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 0.8F, 0.7F);
        creature.discard();
    }

    private static void crumbs(Broodling creature, int count) {
        if (!(creature.level() instanceof ServerLevel level)) return;
        double wide = creature.getBbWidth() / 3, high = creature.getBbHeight() / 4;
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, creature.getX(), creature.getY() + 2 * high, creature.getZ(), count, wide, high, wide, 0.03);
        level.sendParticles(ParticleTypes.SCULK_SOUL, creature.getX(), creature.getY() + high, creature.getZ(), count / 5, wide, high, wide, 0.03);
    }

    static void burst(Broodling creature) {
        ServerPlayer master = creature.master;
        if (master == null || master.isRemoved() || !keeps(master)) return;
        if (Upgrade.BURST.in(master) || Upgrade.HIVE.in(master)) burst(creature, master, creature.getTarget(), (Upgrade.HIVE.in(master) ? ModConfig.SYNCED.hive : ModConfig.SYNCED.burst).get());
    }

    static void burst(LivingEntity creature, ServerPlayer master, @Nullable LivingEntity fights, double damage) {
        double range = ModConfig.SYNCED.burstRange.get();
        ServerLevel level = (ServerLevel) creature.level();
        float amount = (float) damage * (float) ModConfig.SYNCED.abilityDamage.getAsDouble();
        DamageSource source = level.damageSources().source(BURST_DAMAGE, creature);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, creature.getBoundingBox().inflate(range), e -> e != creature)) {
            boolean fought = target == fights || target == creature.getLastHurtByMob();
            if (target.getBoundingBox().distanceToSqr(creature.getBoundingBox().getCenter()) > (range + 1) * (range + 1) || !mayHurt(master, target) || !fought && !Aim.enemy(master, target)) continue;
            target.hurtServer(level, source, amount);
        }
        AbilityServer.show(master, Kind.BURST, creature.getBoundingBox().getCenter(), creature instanceof Broodling brood && brood.isBehemoth() ? 1 : 0, true);
    }

    // ---- whom they fight ----

    static @Nullable LivingEntity recent(ServerPlayer player, @Nullable LivingEntity other, int when) {
        return other != null && player.tickCount - when < MEMORY ? other : null;
    }

    /** Neither the player, their pets and team mates, nor somebody they have no quarrel with. */
    static boolean mayHurt(ServerPlayer master, LivingEntity target) {
        if (!Aim.hurtable(master, target) || master.isAlliedTo(target)) return false;
        if (target instanceof OwnableEntity pet && pet.getOwnerReference() != null) {
            LivingEntity owner = pet.getOwner();
            if (owner == null) return false; // offline: nobody to have a quarrel with
            if (owner instanceof Player) return mayHurt(master, owner);
        }
        if (!(target instanceof Player)) return true;
        Motion motion = master.getExistingDataOrNull(MOTION);
        Long blow = motion == null ? null : motion.foes.get(target.getUUID());
        return blow != null && master.level().getGameTime() - blow < MEMORY
                || recent(master, master.getLastHurtMob(), master.getLastHurtMobTimestamp()) == target
                || recent(master, master.getLastHurtByMob(), master.getLastHurtByMobTimestamp()) == target;
    }

    /** Vanilla only remembers the last one who struck, and that may be a creature or a zombie in between. */
    @SubscribeEvent
    static void quarrel(LivingDamageEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        ServerPlayer hurt = event.getEntity() instanceof Broodling creature ? creature.master : event.getEntity() instanceof ServerPlayer player ? player : null;
        ServerPlayer by = attacker instanceof ServerPlayer player ? player : attacker instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner ? owner : null;
        if (hurt == null || by == null || hurt == by) return;
        if (keeps(hurt)) AbilityServer.motion(hurt).foes.put(by.getUUID(), level.getGameTime());
        if (keeps(by)) AbilityServer.motion(by).foes.put(hurt.getUUID(), level.getGameTime());
    }

    static void shot(Projectile arrow, Broodling archer) {
        ARROWS.put(arrow, archer);
    }

    private static @Nullable Broodling from(DamageSource source) {
        return source.getEntity() instanceof Broodling creature ? creature : source.getDirectEntity() instanceof Projectile arrow ? ARROWS.get(arrow) : null;
    }

    /** Whatever they do, however it happens. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void guard(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel)) return;
        Broodling creature = from(event.getSource());
        if (creature != null) {
            ServerPlayer master = creature.master;
            if (master == null || master.isRemoved() || !mayHurt(master, target)) {
                event.setCanceled(true);
                return;
            }
            if (event.getSource().getDirectEntity() instanceof Projectile) event.setAmount(creature.damage());
            if (target instanceof Player) event.setAmount(event.getAmount() * (float) ModConfig.SYNCED.pvpDamage.getAsDouble());
            target.setLastHurtByPlayer(master, 100); // their kills are the player's
        } else if (target instanceof Broodling own && event.getSource().getEntity() instanceof Player player && own.isFrom(player)) {
            event.setCanceled(true);
        }
    }

    /** Arrows fly past those they must not hurt. */
    @SubscribeEvent
    static void pass(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) return;
        Broodling archer = event.getProjectile().level().isClientSide() ? null : ARROWS.get(event.getProjectile());
        boolean friendly = archer != null && (archer.master == null || archer.master.isRemoved() || !mayHurt(archer.master, target))
                || target instanceof Broodling own && event.getProjectile().getOwner() instanceof Player player && own.isFrom(player);
        if (friendly) event.setCanceled(true);
    }

    /** Bloom: a kill feeds them all. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void bloom(LivingDeathEvent event) {
        if (event.getEntity() instanceof Broodling || !(event.getEntity().level() instanceof ServerLevel)) return;
        Broodling creature = from(event.getSource());
        ServerPlayer player = creature != null ? creature.master : event.getSource().getEntity() instanceof ServerPlayer killer ? killer : null;
        Motion motion = player == null || player == event.getEntity() ? null : player.getExistingDataOrNull(MOTION);
        int ticks = 20 * ModConfig.SYNCED.bloom.get();
        if (motion == null || ticks == 0 || motion.brood.isEmpty() || brood(player).isEmpty()) return;
        for (Broodling each : brood(player)) each.liveLonger(ticks);
        AbilityServer.show(player, Kind.BLOOM, event.getEntity().getBoundingBox().getCenter(), 0, true);
    }

    private Brood() {}
}
