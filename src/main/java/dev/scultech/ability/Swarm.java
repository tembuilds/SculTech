package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.Forms;
import dev.scultech.form.Nanobots;
import dev.scultech.registry.ModAttachments;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;

/** The module that sends a part of the nanobots at the nearest enemies. They stay on them until time is up; the grains in the air are only drawn. */
final class Swarm {
    /** Ticks until they are there. */
    static final int FLIGHT = 10;
    private static final int EVERY = 20;
    /** Above this a creature is still immune from its last hit. */
    private static final int IMMUNE = 10;

    /** Those on one creature. */
    static final class Bite {
        final LivingEntity target;
        long next;
        int left;

        Bite(LivingEntity target, long next, int left) {
            this.target = target;
            this.next = next;
            this.left = left;
        }
    }

    /** Sneak + strike. False: that key is free for something else. */
    static boolean use(ServerPlayer player) {
        if (!Abilities.available(player, Abilities.SWARM)) return false;
        List<LivingEntity> targets = targets(player);
        if (targets.isEmpty()) {
            if (Abilities.available(player, Abilities.SCAN)) return false;
            Forms.say(player, "swarm_none");
            return true;
        }
        int units = ModConfig.SYNCED.swarmReserve.get();
        if (ModAttachments.vitals(player).nanobots() < units) {
            Forms.say(player, "swarm_few");
            return true;
        }
        if (!AbilityServer.pay(player, Abilities.SWARM, ModConfig.SYNCED.swarmCost.get(), 0F)) return true;
        Nanobots.scatter(player, units);
        Motion motion = AbilityServer.motion(player);
        for (LivingEntity target : targets) {
            motion.bites.add(new Bite(target, player.level().getGameTime() + FLIGHT, ModConfig.SYNCED.swarmSeconds.get()));
            AbilityServer.show(player, Kind.SWARM, target.getBoundingBox().getCenter(), target.getId(), true);
        }
        return true;
    }

    /** The nearest ones that fight them or are hostile by nature. Players only after a blow. */
    static List<LivingEntity> targets(ServerPlayer player) {
        double range = ModConfig.SYNCED.swarmRange.get();
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range), e -> e.distanceToSqr(player) <= range * range && enemy(player, e)).stream()
                .filter(player::hasLineOfSight).sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(ModConfig.SYNCED.swarmTargets.get()).toList();
    }

    static boolean enemy(ServerPlayer player, LivingEntity e) {
        return !(e instanceof AbstractVillager) && Brood.mayHurt(player, e) && (Aim.enemy(player, e) || Brood.recent(player, player.getLastHurtMob(), player.getLastHurtMobTimestamp()) == e
                || Brood.recent(player, player.getLastHurtByMob(), player.getLastHurtByMobTimestamp()) == e);
    }

    static void tick(ServerPlayer player, Motion motion) {
        if (motion.bites.isEmpty()) return;
        long now = player.level().getGameTime();
        float damage = ModConfig.SYNCED.swarmDamage.get().floatValue();
        for (Bite bite : motion.bites) {
            LivingEntity target = bite.target;
            if (now < bite.next || target.damageCooldownTime > IMMUNE) continue; // a hit that something else swallowed is tried again
            int immune = target.damageCooldownTime;
            if (target.level() == player.level()) AbilityServer.hurt(player, target, Abilities.SWARM_DAMAGE, damage);
            target.damageCooldownTime = immune; // or it would swallow the wearer's own next blow
            bite.next = now + EVERY;
            bite.left--;
        }
        motion.bites.removeIf(bite -> bite.left <= 0 || !bite.target.isAlive() || bite.target.level() != player.level());
    }

    private Swarm() {}
}
