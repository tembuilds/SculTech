package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Strike Fins: strike by themselves at whoever fights the wearer. The fins in the air are only drawn. */
@EventBusSubscriber(modid = SculTech.MODID)
final class Shrike {
    /** Ticks a blow is remembered. */
    private static final int MEMORY = 100;
    /** Above this a creature is still immune from its last hit. */
    private static final int IMMUNE = 10;

    static void tick(ServerPlayer player, Motion motion) {
        long now = player.level().getGameTime();
        motion.fought.values().removeIf(when -> now - when >= MEMORY);
        int cost = ModConfig.SYNCED.shrikeCost.get();
        if (now < motion.shrikeNext || !SuitModule.SHRIKE_FINS.in(player) || !Abilities.affordable(player, cost)) return;
        double range = ModConfig.SYNCED.shrikeRange.get();
        LivingEntity target = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range), e -> fights(player, motion, e)
                && e.distanceToSqr(player) <= range * range && e.damageCooldownTime <= IMMUNE).stream().filter(player::hasLineOfSight).min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (target == null) return;
        int immune = target.damageCooldownTime;
        if (!AbilityServer.hurt(player, target, Abilities.SHRIKE_DAMAGE, ModConfig.SYNCED.shrikeDamage.get().floatValue())) return;
        target.damageCooldownTime = immune; // or it would swallow the wearer's own next blow
        Forms.spend(player, cost);
        motion.shrikeNext = now + Math.round(20 * ModConfig.SYNCED.shrikeSeconds.get());
        AbilityServer.show(player, Kind.SHRIKE, target.getBoundingBox().getCenter(), target.getId(), true);
    }

    private static boolean fights(ServerPlayer player, Motion motion, LivingEntity e) {
        return (motion.fought.containsKey(e.getId()) || e instanceof Mob mob && mob.getTarget() == player) && !(e instanceof AbstractVillager)
                && !(motion.cutting && motion.cutTarget == e.getId()) && Brood.mayHurt(player, e);
    }

    @SubscribeEvent
    static void blow(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == event.getEntity() || event.getSource().is(Abilities.SHRIKE_DAMAGE)) return;
        remember(event.getEntity(), attacker);
        remember(attacker, event.getEntity());
    }

    private static void remember(LivingEntity wearer, LivingEntity other) {
        if (!(wearer instanceof ServerPlayer player) || !SuitModule.SHRIKE_FINS.in(player)) return;
        Motion motion = AbilityServer.motion(player);
        motion.fought.put(other.getId(), player.level().getGameTime());
        if (other instanceof Player) motion.foes.put(other.getUUID(), player.level().getGameTime()); // what Brood.mayHurt asks about players
    }

    private Shrike() {}
}
