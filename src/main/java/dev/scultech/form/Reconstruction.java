package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityServer;
import dev.scultech.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** The module of a SILT that puts its wearer together again: a deadly hit does not kill. */
@EventBusSubscriber(modid = SculTech.MODID)
final class Reconstruction {
    /** Ticks in which only something stronger than what nearly killed them can hurt them again, half of it as after any hit. */
    private static final int GRACE = 40;

    private Reconstruction() {}

    /** It would save them now. */
    static boolean able(ServerPlayer player) {
        Vitals vitals = ModAttachments.vitals(player);
        return SuitModule.RECONSTRUCTION.in(player) && !vitals.onCooldown(Abilities.RECONSTRUCTION, player.level().getGameTime())
                && vitals.nanobots() >= ModConfig.SYNCED.reconstructReserve.get() && Abilities.affordable(player, ModConfig.SYNCED.reconstructCost.get());
    }

    /** After totems, before anyone hears of the death, like Second Heart. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void rebuild(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (!able(player) || !Forms.spend(player, ModConfig.SYNCED.reconstructCost.get())) return;
        Nanobots.scatter(player, ModConfig.SYNCED.reconstructReserve.get());
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(Abilities.RECONSTRUCTION, player.level().getGameTime(), Abilities.cooldown(player, Abilities.RECONSTRUCTION)));
        event.setCanceled(true);
        player.setHealth(ModConfig.SYNCED.reconstructHealth.get().floatValue());
        player.clearFire();
        player.damageCooldownTime = Math.max(player.damageCooldownTime, GRACE);
        AbilityServer.show(player, Kind.REBUILT, player.getBoundingBox().getCenter(), 0, true);
        Forms.say(player, "reconstructed");
    }
}
