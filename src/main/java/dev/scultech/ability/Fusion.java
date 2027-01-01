package dev.scultech.ability;

import static dev.scultech.ability.Abilities.CONFLUENCE;
import static dev.scultech.ability.Abilities.CONFLUENCE_DAMAGE;
import static dev.scultech.ability.Abilities.CROSSFIRE;
import static dev.scultech.ability.Abilities.CROSSFIRE_DAMAGE;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.Forms;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** What both halves of a SculTech suit do together. Each is paid with FE and with charge. */
public final class Fusion {
    /** Ticks: up to there both keys were only tapped, and so long they are held for a Confluence. */
    public static final int TAP = 12, HOLD = 30;
    private static final int SLACK = 4, HIT_EVERY = 10;
    private static final double PULL = 0.9;

    static final class Crossfire {
        final List<LivingEntity> targets;
        final long[] next;
        final long until;

        Crossfire(List<LivingEntity> targets, long now, long until) {
            this.targets = targets;
            this.until = until;
            next = new long[targets.size()];
            java.util.Arrays.fill(next, now + SLACK);
        }
    }

    private Fusion() {}

    // ---- both sides

    public static boolean usable(Player player, String id) {
        boolean all = id.equals(CONFLUENCE);
        return Abilities.usable(player, id, (all ? ModConfig.SYNCED.confluenceEnergy : ModConfig.SYNCED.crossfireEnergy).get())
                && Sculk.affordable(player, (all ? ModConfig.SYNCED.confluenceCost : ModConfig.SYNCED.crossfireCost).get());
    }

    /** Blocks. shortcut: a client knows the upgrades of its own player only and draws the plain range for others, send it along if that is ever missed */
    public static float confluenceRange(Player player) {
        return (float) (ModConfig.SYNCED.confluenceRange.get() + (Upgrade.UNDERTOW.in(player) ? ModConfig.SYNCED.undertow.get() : 0));
    }

    // ---- server

    private static boolean pay(ServerPlayer player, String id) {
        boolean all = id.equals(CONFLUENCE);
        return usable(player, id) && AbilityServer.pay(player, id, (all ? ModConfig.SYNCED.confluenceEnergy : ModConfig.SYNCED.crossfireEnergy).get(), 0F)
                && Sculk.spend(player, (all ? ModConfig.SYNCED.confluenceCost : ModConfig.SYNCED.crossfireCost).get());
    }

    static void charge(ServerPlayer player, Motion motion) {
        if (!Abilities.available(player, CROSSFIRE) || motion.confluence > 0) return;
        AbilityServer.endCharge(player, motion);
        motion.fuseSince = player.level().getGameTime();
        AbilityServer.show(player, Kind.CHARGE_FUSION, Vec3.ZERO, HOLD, false);
    }

    private static List<LivingEntity> near(ServerPlayer player, double range) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range), e -> e.distanceToSqr(player) <= range * range && Swarm.enemy(player, e) && !Sculk.from(e, player));
    }

    static boolean crossfire(ServerPlayer player, Motion motion) {
        AbilityServer.endCharge(player, motion);
        if (motion.crossfire != null || motion.confluence > 0) return false;
        List<LivingEntity> targets = near(player, ModConfig.SYNCED.crossfireRange.get()).stream().filter(player::hasLineOfSight)
                .sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(ModConfig.SYNCED.crossfireTargets.get()).toList();
        if (targets.isEmpty()) {
            Forms.say(player, "crossfire_none");
            return false;
        }
        if (!pay(player, CROSSFIRE)) return false;
        long now = player.level().getGameTime();
        int ticks = Abilities.ticks(ModConfig.SYNCED.crossfireSeconds.get());
        motion.crossfire = new Crossfire(new ArrayList<>(targets), now, now + ticks);
        for (LivingEntity target : targets) {
            Sculk.touch(player, target, false);
            Sculk.pin(player, target, ticks);
            AbilityServer.show(player, Kind.CROSSFIRE, target.getBoundingBox().getCenter(), target.getId(), true);
        }
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        return true;
    }

    static boolean confluence(ServerPlayer player, Motion motion) {
        long held = motion.fuseSince < 0 ? 0 : player.level().getGameTime() - motion.fuseSince;
        AbilityServer.endCharge(player, motion);
        if (held < HOLD - SLACK || motion.confluence > 0 || motion.crossfire != null || player.isPassenger() || !pay(player, CONFLUENCE)) return false;
        int ticks = Abilities.ticks(ModConfig.SYNCED.confluenceSeconds.get());
        motion.confluence = player.level().getGameTime() + ticks;
        SuitAbility.root(player, true);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        AbilityServer.show(player, Kind.CONFLUENCE, player.getBoundingBox().getCenter(), ticks, true);
        return true;
    }

    static void tick(ServerPlayer player, Motion motion) {
        long now = player.level().getGameTime();
        if (motion.crossfire != null) cross(player, motion.crossfire, now);
        if (motion.crossfire != null && (now >= motion.crossfire.until || motion.crossfire.targets.stream().noneMatch(LivingEntity::isAlive))) motion.crossfire = null;
        if (motion.confluence == 0) return;
        AbilityServer.carry(player, motion, SLACK);
        double range = confluenceRange(player);
        Vec3 middle = player.getBoundingBox().getCenter();
        if (now < motion.confluence) {
            for (LivingEntity target : near(player, range)) drag(target, middle);
            return;
        }
        SuitAbility.root(player, false);
        motion.confluence = 0;
        AbilityServer.show(player, Kind.CONFLUENCE, middle, 0, true);
        List<LivingEntity> caught = near(player, range);
        if (Upgrade.UNDERTOW.in(player)) player.heal(caught.size() * ModConfig.SYNCED.undertowHeal.get().floatValue());
        for (LivingEntity target : caught) {
            Sculk.touch(player, target, true);
            Vec3 away = target.position().subtract(player.position());
            if (AbilityServer.hurt(player, target, CONFLUENCE_DAMAGE, ModConfig.SYNCED.confluenceDamage.get().floatValue())) target.knockback(1, -away.x, -away.z, AbilityServer.source(player, CONFLUENCE_DAMAGE), 0F);
            if (target instanceof ServerPlayer other) other.syncVelocity = true;
        }
    }

    private static void cross(ServerPlayer player, Crossfire crossfire, long now) {
        for (int i = 0; i < crossfire.next.length; i++) {
            LivingEntity target = crossfire.targets.get(i);
            if (now < crossfire.next[i] || !target.isAlive() || target.level() != player.level()) continue;
            Sculk.touch(player, target, false);
            // Not a clock: a hit that something else swallowed is tried again in the next tick.
            if (AbilityServer.hurt(player, target, CROSSFIRE_DAMAGE, ModConfig.SYNCED.crossfireDamage.get().floatValue())) crossfire.next[i] = now + HIT_EVERY;
        }
    }

    private static void drag(LivingEntity target, Vec3 middle) {
        Vec3 way = middle.subtract(target.getBoundingBox().getCenter());
        double distance = way.length();
        Vec3 speed = distance < 2 ? Vec3.ZERO : way.scale(Math.min(PULL, 0.15 + distance * 0.06) / distance);
        if (target.isPassenger()) target.stopRiding();
        target.setDeltaMovement(speed.x, speed.y + (target.onGround() ? 0.12 : 0.05), speed.z);
        target.needsSync = true;
        target.resetFallDistance();
        if (target instanceof ServerPlayer other) {
            other.connection.send(new ClientboundSetEntityMotionPacket(other));
            other.applyPostImpulseGraceTime(SLACK);
        }
    }

    /** The power is gone, or they are. */
    static void stop(ServerPlayer player, Motion motion) {
        if (motion.crossfire != null) motion.crossfire.targets.forEach(Sculk::free);
        motion.crossfire = null;
        if (motion.confluence > 0) {
            SuitAbility.root(player, false);
            AbilityServer.show(player, Kind.CONFLUENCE, Vec3.ZERO, -1, true);
        }
        motion.confluence = 0;
    }
}
