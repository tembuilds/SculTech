package dev.scultech.ability;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityPayloads.Reveal;
import dev.scultech.ability.AbilityPayloads.Scan;
import dev.scultech.ability.AbilityPayloads.Show;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.form.Flight;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Decides and does everything an ability does, except moving the player: their own game does that, and here it is only checked and allowed. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class AbilityServer {
    /** Packets may bunch up: a charge counts when the server saw it for nearly long enough. */
    private static final int SLACK = 4;
    private static final int YANK_LIMIT = 40;
    private static final double LOSE_SIGHT = 48;
    /** As far as players are ever tracked, else someone misses the end of what they saw begin. */
    private static final int SIGHT = 512;
    private static final double SHOCK_RANGE = 6;
    /** More than anything has, whatever armour it wears. */
    private static final float DEVOUR_DAMAGE = 1_000_000F;
    private static final TagKey<Block> ORES = Tags.BlockItems.ORES.block();

    static Motion motion(Player player) {
        return player.getData(MOTION);
    }

    public static void use(ServerPlayer player, Use use) {
        if (!Float.isFinite(use.yaw()) || !Float.isFinite(use.pitch()) || !player.isAlive() || player.isSpectator()) return;
        Motion motion = motion(player);
        long now = player.level().getGameTime();
        float yaw = use.yaw(), pitch = Math.clamp(use.pitch(), -90F, 90F);
        switch (use.wish()) {
            case CHARGE_LANCE -> {
                if (!available(player, ARC_LANCE)) return;
                motion.lanceSince = now;
                show(player, Kind.CHARGE_LANCE, Vec3.ZERO, 0, false);
            }
            case CHARGE_LEAP -> {
                if (!available(player, SERVO_LEAP)) return;
                motion.leapSince = now;
                show(player, Kind.CHARGE_LEAP, Vec3.ZERO, 0, false);
            }
            case CANCEL -> endCharge(player, motion);
            case LANCE -> {
                boolean charged = use.number() >= CHARGE_TICKS && motion.lanceSince >= 0 && now - motion.lanceSince >= CHARGE_TICKS - SLACK;
                endCharge(player, motion);
                lance(player, yaw, pitch, charged);
            }
            case LEAP -> {
                long seen = motion.leapSince < 0 ? 1 : now - motion.leapSince + SLACK;
                endCharge(player, motion);
                leap(player, yaw, (int) Math.clamp(use.number(), 1, Math.max(1, seen)));
            }

            case STRIKE -> {
                if (available(player, LASH)) lash(player, yaw, pitch);
                else if (available(player, POUNCE)) pounce(player, yaw, pitch);
                else if (available(player, CALL)) Brood.call(player, yaw);
                else if (available(player, JAB)) {
                    if (motion.held.isEmpty()) Grapple.strike(player, yaw, pitch);
                    else Grapple.smash(player);
                }
            }
            case CHARGE_BLAST -> {
                if (motion.blastDue >= 0 || !usable(player, BLAST, blastCost(player))) return;
                motion.blastSince = now;
                show(player, Kind.CHARGE_BLAST, Vec3.ZERO, blastCharge(player), false);
            }
            case BLAST -> {
                if (motion.blastSince < 0 || motion.blastDue >= 0) return;
                motion.blastDue = motion.blastSince + Math.max(0, blastCharge(player) - SLACK);
                motion.blastYaw = yaw;
                motion.blastPitch = pitch;
                breathe(player, motion);
            }
            case TENDRIL -> tendril(player, yaw, pitch, use.number());
            case RELEASE -> {
                if (motion.tether != null && !motion.tether.yank()) endTether(player, motion, false);
            }
            case CUT -> Cutter.hold(player, motion, use.number() > 0);
            case LAUNCH -> Flight.launch(player);
            case BOOST -> Flight.boost(player, use.number() > 0);
            case SHIELD -> NanoCombat.shield(player, use.number() > 0);
            case CARD -> SuitAbility.use(player, yaw, pitch);
            case CHARGE_FUSION -> Fusion.charge(player, motion);
            case CROSSFIRE -> Fusion.crossfire(player, motion);
            case CONFLUENCE -> Fusion.confluence(player, motion);
            case ECHO -> echo(player);
            case CLING -> cling(player, motion, Math.clamp(use.number(), 0, 2));
            case GRAB -> Grapple.grab(player, yaw, pitch, use.number());
            case WIND_UP -> motion.throwSince = use.number() > 0 && !motion.held.isEmpty() ? now : -1;
            case THROW -> Grapple.hurl(player, yaw, pitch, use.number());
            case GRIP -> Grapple.grip(player, motion, Math.clamp(use.number(), 0, Grapple.STRIDE));
            case SPECIAL -> {
                if (Swarm.use(player)) return;
                if (available(player, SCAN)) scan(player);
                else if (available(player, DEVOUR)) devour(player, yaw, pitch);
                else if (available(player, SHADE)) shade(player);
                else if (available(player, HUSH)) Howl.hush(player);
                else if (available(player, BEHEMOTH)) Brood.behemoth(player, yaw);
                else if (available(player, POUND)) {
                    if (motion.held.isEmpty()) Grapple.pound(player, yaw, pitch);
                    else Grapple.dropAll(player);
                }
            }
        }
    }

    /** Takes the price, warms up, starts the cooldown. False, and nothing happened, if it may not be done. */
    static boolean pay(ServerPlayer player, String id, int cost, float heat) {
        if (!usable(player, id, cost) || !(Sculk.side(player, id) ? Sculk.spend(player, cost) : Forms.spend(player, cost))) return false;
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(id, player.level().getGameTime(), cooldown(player, id)));
        if (heat > 0F && !player.hasInfiniteMaterials()) {
            Forms.heat(player, heat);
            if (!Forms.ready(player)) show(player, Kind.OVERHEAT, Vec3.ZERO, 0, true);
        }
        return true;
    }

    // ---- Rivet ----

    public static boolean lance(ServerPlayer player, float yaw, float pitch, boolean charged) {
        charged &= affordable(player, CHARGED_COST);
        if (!pay(player, ARC_LANCE, charged ? CHARGED_COST : LANCE_COST, charged ? CHARGED_HEAT : LANCE_HEAT)) return false;
        Vec3 look = Aim.look(yaw, pitch);
        Aim.Line line = Aim.line(player, look, lanceRange(), 0.3);
        Vec3 end = line.to();
        boolean met = line.side() != null;
        for (LivingEntity target : line.met()) {
            if (!Aim.hurtable(player, target)) continue; // it passes pets by
            boolean hurt = hurt(player, target, ARC_LANCE_DAMAGE, lanceDamage(player, charged));
            if (hurt) target.knockback(charged ? CHARGED_KNOCKBACK : 0.3, -look.x, -look.z, source(player, ARC_LANCE_DAMAGE), 0F);
            if (hurt && target instanceof ServerPlayer other) other.syncVelocity = true;
            if (!charged) {
                end = Aim.entry(target, line.from(), line.to(), 0.3);
                met = true;
                break;
            }
        }
        player.level().gameEvent(player, GameEvent.PROJECTILE_SHOOT, player.position());
        show(player, Kind.LANCE, end, Show.shot(charged, met), false);
        return true;
    }

    public static boolean leap(ServerPlayer player, float yaw, int charge) {
        Motion motion = motion(player);
        long now = player.level().getGameTime();
        boolean jet = !player.onGround() && now - motion.lastGround > SLACK;
        if (player.isPassenger() || SuitAbility.rooted(player) || jet && motion.jets >= jets(player)) return false;
        if (jet) ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(SERVO_LEAP, now, 0)); // or one is down again before it is ready
        if (!pay(player, SERVO_LEAP, LEAP_COST, LEAP_HEAT)) return false;
        if (jet) motion.jets++;
        motion.lastGround = Long.MIN_VALUE / 2;
        carry(player, motion, 12);
        show(player, Kind.LEAP, Vec3.ZERO, charge, false);
        return true;
    }


    public static boolean scan(ServerPlayer player) {
        if (!pay(player, SCAN, ModConfig.SYNCED.scannerCost.get(), 0F)) return false;
        tell(player, new Scan(ores(player.level(), player.blockPosition(), ModConfig.SYNCED.scannerRange.get())));
        return true;
    }

    /** All ore within that many blocks, the nearest first. Loads nothing. */
    public static List<BlockPos> ores(ServerLevel level, BlockPos middle, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int cx = middle.getX() - range >> 4; cx <= middle.getX() + range >> 4; cx++) {
            for (int cz = middle.getZ() - range >> 4; cz <= middle.getZ() + range >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int cy = Math.max(level.getMinY(), middle.getY() - range) >> 4; cy <= Math.min(level.getMaxY(), middle.getY() + range) >> 4; cy++) {
                    if (!chunk.getSection(chunk.getSectionIndexFromSectionY(cy)).maybeHas(state -> state.is(ORES))) continue;
                    for (BlockPos pos : BlockPos.betweenClosed(cx << 4, cy << 4, cz << 4, (cx << 4) + 15, (cy << 4) + 15, (cz << 4) + 15)) {
                        if (pos.distSqr(middle) <= range * range && chunk.getBlockState(pos).is(ORES)) found.add(pos.immutable());
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(middle)));
        return List.copyOf(found.subList(0, Math.min(Scan.MOST, found.size())));
    }

    /** Shock Plating: whoever hits a suit in melee gets it back. */
    @SubscribeEvent
    static void shock(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        if (!(event.getEntity() instanceof ServerPlayer player) || !(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return;
        // Two such suits must not shock each other for ever, and a lance also names its shooter as what hit.
        if (attacker == player || source.is(DamageTypes.THORNS) || attacker.distanceToSqr(player) > SHOCK_RANGE * SHOCK_RANGE) return;
        if (!SuitModule.SHOCK_PLATING.in(player) || !Forms.ready(player) || !player.isAlive() || !Aim.hurtable(player, attacker)) return;
        if (!Forms.spend(player, ModConfig.SYNCED.shockCost.get()) || !hurt(player, attacker, DamageTypes.THORNS, ModConfig.SYNCED.shockDamage.get().floatValue())) return;
        Vec3 away = player.position().subtract(attacker.position());
        attacker.knockback(1, away.x, away.z, source(player, DamageTypes.THORNS), 0F);
        if (attacker instanceof ServerPlayer other) other.syncVelocity = true;
        show(player, Kind.HIT, attacker.getBoundingBox().getCenter(), 0, true);
    }

    // ---- symbiote ----

    public static boolean lash(ServerPlayer player, float yaw, float pitch) {
        if (!pay(player, LASH, LASH_COST, 0F)) return false;
        Motion motion = motion(player);
        motion.sweep = new Motion.Sweep(player.level().getGameTime(), yaw);
        player.resetFallDistance();
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        show(player, Kind.LASH, new Vec3(yaw, pitch, 0), 0, false);
        sweep(player, motion);
        return true;
    }

    /** The whip goes from right to left; everything is hit when it comes past. */
    private static void sweep(ServerPlayer player, Motion motion) {
        Motion.Sweep sweep = motion.sweep;
        if (sweep == null) return;
        long age = player.level().getGameTime() - sweep.start();
        float reached = 90F - 180F * (age + 1) / LASH_TICKS;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(lashRange(player) + 1),
                e -> !sweep.hit().contains(e.getId()) && Aim.hurtable(player, e) && Aim.inSweep(player, sweep.yaw(), e))) {
            if (Aim.sweepAngle(player, sweep.yaw(), target) < reached) continue;
            sweep.hit().add(target.getId());
            if (hurt(player, target, LASH_DAMAGE, strikeDamage(player, LASH))) {
                Vec3 left = Upgrade.HOOKS.in(player) ? player.position().subtract(target.position()) : Aim.look(sweep.yaw() - 60F, 0F); // along with the whip
                target.knockback(0.45, -left.x, -left.z, source(player, LASH_DAMAGE), 0F);
                show(player, Kind.HIT, target.getBoundingBox().getCenter(), 0, true);
            }
        }
        if (age + 1 >= LASH_TICKS) motion.sweep = null;
    }

    public static boolean pounce(ServerPlayer player, float yaw, float pitch) {
        if (player.isPassenger() || !pay(player, POUNCE, POUNCE_COST, 0F)) return false;
        Motion motion = motion(player);
        endTether(player, motion, true);
        motion.dash = new Motion.Dash(player.level().getGameTime() + pounceTicks(player) + 2 * SLACK, player.position(), player.fallDistance);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        show(player, Kind.POUNCE, Aim.look(yaw, pitch), 0, false);
        dash(player, motion);
        return true;
    }

    private static void dash(ServerPlayer player, Motion motion) {
        Motion.Dash dash = motion.dash;
        if (dash == null) return;
        carry(player, motion, SLACK);
        LivingEntity target = Aim.bump(player, dash.last, player.position(), 0.55);
        if (target != null) {
            boolean behind = Aim.fromBehind(dash.last, target);
            motion.dash = null;
            double dive = Upgrade.SKY_DIVE.in(player) ? Math.min(dash.fallen * ModConfig.SYNCED.skyDive.get(), ModConfig.SYNCED.skyDiveMost.get()) : 0;
            if (hurt(player, target, POUNCE_DAMAGE, (strikeDamage(player, POUNCE) + (float) dive) * (behind ? behind(player) : 1F))) {
                show(player, Kind.HIT, target.getBoundingBox().getCenter(), behind || dive >= 1 ? 1 : 0, true);
                if (target.isDeadOrDying() && Upgrade.CHAIN_POUNCE.in(player)) {
                    ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(POUNCE, player.level().getGameTime(), 0));
                }
            }
        } else if (player.level().getGameTime() >= dash.until) {
            motion.dash = null;
        } else {
            dash.last = player.position();
        }
    }

    public static boolean devour(ServerPlayer player, float yaw, float pitch) {
        LivingEntity target = prey(player, yaw, pitch);
        if (target == null || !pay(player, DEVOUR, LASH_COST, 0F)) return false;
        Vec3 at = target.getBoundingBox().getCenter();
        if (!target.hurtServer(player.level(), source(player, LASH_DAMAGE), DEVOUR_DAMAGE)) return false;
        player.heal(ModConfig.SYNCED.devourHeal.get().floatValue());
        show(player, Kind.FEAST, at, 0, true);
        return true;
    }

    /** Nobody sees the player until time is up or the player hits something. */
    public static boolean shade(ServerPlayer player) {
        if (!pay(player, SHADE, 0, 0F)) return false;
        int ticks = 20 * ModConfig.SYNCED.shadeSeconds.get();
        motion(player).shadeUntil = player.level().getGameTime() + ticks;
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false, true));
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(LOSE_SIGHT), mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
        show(player, Kind.SHADE, Vec3.ZERO, 0, true);
        return true;
    }

    private static boolean shaded(ServerPlayer player) {
        Motion motion = player.getExistingDataOrNull(MOTION);
        return motion != null && player.level().getGameTime() < motion.shadeUntil;
    }

    private static void endShade(ServerPlayer player, Motion motion) {
        long left = motion.shadeUntil - player.level().getGameTime();
        motion.shadeUntil = 0;
        MobEffectInstance effect = player.getEffect(MobEffects.INVISIBILITY);
        if (left > 0 && effect != null && !effect.isInfiniteDuration() && effect.getDuration() <= left + 1) player.removeEffect(MobEffects.INVISIBILITY); // a potion that lasts longer stays
    }

    @SubscribeEvent
    static void overlook(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && shaded(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void ambush(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && player != event.getEntity() && shaded(player)) event.setAmount(event.getAmount() * ModConfig.SYNCED.shadeHit.get().floatValue());
    }

    @SubscribeEvent
    static void ambushed(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && player != event.getEntity() && shaded(player)) endShade(player, motion(player));
    }

    public static boolean tendril(ServerPlayer player, float yaw, float pitch, int seen) {
        Motion motion = motion(player);
        Motion.Tether tether = player.isPassenger() || !usable(player, TENDRIL, tendrilCost(player)) ? null : grip(player, yaw, pitch, seen);
        if (tether == null || !pay(player, TENDRIL, tendrilCost(player), 0F)) {
            tell(player, new Show(player.getId(), Kind.TENDRIL_END, Vec3.ZERO, 0));
            return false;
        }
        motion.dash = null;
        motion.tether = tether;
        motion.holdUntil = 0;
        motion.barbed = tether.target() != null && Upgrade.BARBS.in(player);
        if (tether.target() != null) Sculk.touch(player, tether.target(), false);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        show(player, Kind.TENDRIL, tether.grip(), tether.target() == null ? -1 : tether.target().getId(), false);
        return true;
    }

    /** What a tendril thrown that way takes hold of. seen: the creature the player's own game says it hit, believed if it is about right. */
    private static Motion.@org.jspecify.annotations.Nullable Tether grip(ServerPlayer player, float yaw, float pitch, int seen) {
        Aim.Line line = Aim.line(player, Aim.look(yaw, pitch), tendrilRange(player), 0.3);
        LivingEntity target = line.met().isEmpty() ? null : line.met().getFirst();
        if (seen >= 0 && (target == null || target.getId() != seen) && player.level().getEntity(seen) instanceof LivingEntity claimed
                && Aim.meets(player, line.from(), line.to(), 1.5).contains(claimed) && player.hasLineOfSight(claimed)) target = claimed;
        if (target instanceof Player other && !player.canHarmPlayer(other)) return null;
        if (target == null && line.side() == null) return null;
        Vec3 at = target == null ? line.to() : target.getBoundingBox().getCenter();
        long pullAt = player.level().getGameTime() + (long) Math.ceil(at.distanceTo(line.from()) / TENDRIL_SPEED);
        return new Motion.Tether(at, target == null ? line.side().getBlockPos() : null, target, target != null && target.getMaxHealth() <= yankHealth(player), pullAt);
    }

    private static void pull(ServerPlayer player, Motion motion) {
        Motion.Tether tether = motion.tether;
        if (tether == null) return;
        long now = player.level().getGameTime();
        if (motion.holdUntil > 0) { // it is here, and held
            if (now >= motion.holdUntil || !available(player, TENDRIL) || !tether.target().isAlive()) endTether(player, motion, true);
            return;
        }
        LivingEntity target = tether.target();
        if (!available(player, TENDRIL) || player.isPassenger()
                || target != null && (!target.isAlive() || target.level() != player.level())
                || tether.block() != null && player.level().getBlockState(tether.block()).getCollisionShape(player.level(), tether.block()).isEmpty()) {
            endTether(player, motion, true);
            return;
        }
        if (motion.barbed && now >= tether.pullAt()) {
            motion.barbed = false;
            hurt(player, target, BARBS_DAMAGE, ModConfig.SYNCED.barbs.get().floatValue());
        }
        Vec3 grip = target == null ? tether.grip() : target.getBoundingBox().getCenter();
        Vec3 to = player.getBoundingBox().getCenter().subtract(grip);
        if (to.length() > tendrilRange(player) + 6) {
            endTether(player, motion, true);
        } else if (!tether.yank()) {
            carry(player, motion, SLACK);
            if (target != null && target.getBoundingBox().inflate(0.9).intersects(player.getBoundingBox())) endTether(player, motion, true);
        } else if (now >= tether.pullAt()) {
            boolean arrived = to.length() < 1.8 + target.getBbWidth() / 2;
            Vec3 speed = to.normalize().scale(arrived ? 0.05 : Math.min(REEL_SPEED, 0.25 + to.length() * 0.2));
            if (target.isPassenger()) target.stopRiding();
            target.setDeltaMovement(speed.x, speed.y + (target.onGround() ? 0.15 : 0.08), speed.z);
            target.needsSync = true;
            target.resetFallDistance();
            if (target instanceof ServerPlayer other) {
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
                other.applyPostImpulseGraceTime(SLACK);
            }
            if (arrived || now > tether.pullAt() + YANK_LIMIT) {
                int hold = arrived && Sculk.worn(player) ? ticks(ModConfig.SYNCED.scultechTendrilHold.get() + (Upgrade.BARBS.in(player) ? ModConfig.SYNCED.barbsHold.get() : 0)) : 0;
                if (hold > 0 && Sculk.pin(player, target, hold)) motion.holdUntil = now + hold;
                else endTether(player, motion, true);
            }
        }
    }

    /** @param tell the player's own game does not know yet */
    private static void endTether(ServerPlayer player, Motion motion, boolean tell) {
        if (motion.tether == null) return;
        if (motion.holdUntil > 0) Sculk.free(motion.tether.target());
        motion.holdUntil = 0;
        motion.tether = null;
        show(player, Kind.TENDRIL_END, Vec3.ZERO, 0, tell);
    }

    public static boolean echo(ServerPlayer player) {
        if (!pay(player, ECHO, ECHO_COST, 0F)) return false;
        tell(player, new Reveal(near(player).stream().limit(Reveal.MOST).map(Entity::getId).toList()));
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        show(player, Kind.ECHO, player.position(), 0, false);
        return true;
    }

    /** Whom an echo finds. */
    public static List<LivingEntity> near(ServerPlayer player) {
        double range = echoRange(player);
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.distanceToSqr(player) <= range * range);
    }

    private static boolean canCling(ServerPlayer player) {
        return available(player, POUNCE) && !player.isPassenger() && Aim.atWall(player);
    }

    private static void cling(ServerPlayer player, Motion motion, int how) {
        if (how != 0 && (!canCling(player) || !affordable(player, CLING_COST))) how = 0;
        if (how == motion.cling) return;
        motion.cling = how;
        show(player, Kind.CLING, Vec3.ZERO, how, false);
    }

    private static void climb(ServerPlayer player, Motion motion) {
        if (motion.cling == 0) return;
        long now = player.level().getGameTime();
        if (!canCling(player) || now >= motion.clingPaidUntil && !Forms.spend(player, CLING_COST)) {
            cling(player, motion, 0);
            return;
        }
        if (now >= motion.clingPaidUntil) motion.clingPaidUntil = now + CLING_EVERY;
        carry(player, motion, 2);
    }

    // ---- shared ----

    /** Pre: onGround is still what the player's own game reported. */
    @SubscribeEvent
    static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (gliding(player)) player.resetFallDistance();
        DustForm.recover(player);
        Motion motion = player.getExistingDataOrNull(MOTION);
        if (motion == null) return;
        long now = player.level().getGameTime();
        if (player.onGround()) {
            motion.lastGround = now;
            motion.jets = 0;
        }


        Brood.tick(player, motion);
        Swarm.tick(player, motion);
        NanoCombat.tick(player);
        FarHands.tick(player, motion);
        Sculk.tick(player, motion);
        if (!Forms.ready(player)) {
            if (!Sculk.ready(player)) {
                stop(player, motion);
                return;
            }
            Cutter.hold(player, motion, false); // the sculk half goes on
            Fusion.stop(player, motion);
        }
        Cutter.tick(player, motion);
        Shrike.tick(player, motion);
        breathe(player, motion);
        sweep(player, motion);
        dash(player, motion);
        pull(player, motion);
        climb(player, motion);
        Grapple.tick(player, motion);
        SuitAbility.tick(player, motion);
        Fusion.tick(player, motion);
        if (now <= motion.carriedUntil) {
            player.resetFallDistance();
            player.connection.resetFlyingTicks();
        }
    }

    /** The player's own game slows the fall while they hold jump. */
    private static boolean gliding(ServerPlayer player) {
        return player.getLastClientInput().jump() && Upgrade.GLIDE.in(player) && available(player, POUNCE);
    }

    private static void breathe(ServerPlayer player, Motion motion) {
        if (motion.blastDue < 0 || player.level().getGameTime() < motion.blastDue) return;
        endCharge(player, motion);
        Howl.blast(player, motion.blastYaw, motion.blastPitch);
    }

    private static void stop(ServerPlayer player, Motion motion) {
        endCharge(player, motion);
        endShade(player, motion);
        endTether(player, motion, true);
        cling(player, motion, 0);
        Grapple.stop(player, motion);
        Cutter.hold(player, motion, false);
        SuitAbility.stop(player, motion);
        Fusion.stop(player, motion);
        motion.sweep = null;
        motion.dash = null;
        if (motion.hushUntil > player.level().getGameTime()) show(player, Kind.HUSH, Vec3.ZERO, 0, true);
        motion.hushUntil = 0;
    }

    static void endCharge(ServerPlayer player, Motion motion) {
        if (motion.lanceSince < 0 && motion.leapSince < 0 && motion.blastSince < 0 && motion.fuseSince < 0) return;
        motion.lanceSince = motion.leapSince = motion.blastSince = motion.blastDue = motion.fuseSince = -1;
        show(player, Kind.CHARGE_END, Vec3.ZERO, 0, false);
    }

    static void carry(ServerPlayer player, Motion motion, int ticks) {
        motion.carriedUntil = Math.max(motion.carriedUntil, player.level().getGameTime() + ticks);
        player.applyPostImpulseGraceTime(ticks);
        player.resetFallDistance();
        player.connection.resetFlyingTicks();
    }

    static DamageSource source(ServerPlayer player, ResourceKey<DamageType> type) {
        return player.level().damageSources().source(type, player);
    }

    static boolean hurt(ServerPlayer player, LivingEntity target, ResourceKey<DamageType> type, float amount) {
        ServerLevel level = player.level();
        amount *= (float) ModConfig.SYNCED.abilityDamage.getAsDouble();
        if (target instanceof Player) amount *= (float) ModConfig.SYNCED.pvpDamage.getAsDouble();
        if (!target.hurtServer(level, source(player, type), amount)) return false;
        player.setLastHurtMob(target); // the player's wolves join in
        return true;
    }

    public static void show(ServerPlayer player, Kind kind, Vec3 at, int number, boolean toSelf) {
        Show show = new Show(player.getId(), kind, at, number);
        for (ServerPlayer other : player.level().players()) {
            if (other == player ? toSelf : other.distanceToSqr(player) < SIGHT * SIGHT) tell(other, show);
        }
    }

    static void tell(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload); // the players of the game tests have none
    }

    /** Feast: a Reaver's kill by hand or by lash heals. */
    @SubscribeEvent
    static void feast(LivingDeathEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player || event.getEntity() == player) return;
        if (!available(player, LASH)) return;
        boolean big = Upgrade.BIG_FEAST.in(player), hungry = big && player.getFoodData().needsFood();
        if (hungry) player.getFoodData().eat(ModConfig.SYNCED.bigFeastFood.get(), 0.5F);
        if (!hungry && player.getHealth() >= player.getMaxHealth()) return;
        player.heal(big ? ModConfig.SYNCED.bigFeast.get().floatValue() : FEAST);
        show(player, Kind.FEAST, event.getEntity().getBoundingBox().getCenter(), 0, true);
    }

    /** A Stalker's steps make no vibration. */
    @SubscribeEvent
    static void quiet(VanillaGameEvent event) {
        if (event.getVanillaEvent().is(GameEvent.STEP.key()) && event.getCause() instanceof ServerPlayer player && available(player, POUNCE)) {
            event.setCanceled(true);
        }
    }

    /** Where the tip of a player's tendril sits, for tests. */
    public static BlockPos gripBlock(ServerPlayer player) {
        Motion.Tether tether = motion(player).tether;
        return tether == null ? null : tether.block();
    }

    private AbilityServer() {}
}
