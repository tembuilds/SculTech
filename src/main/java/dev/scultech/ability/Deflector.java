package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;

/** The module that lets projectiles bounce off. Asked for everything that is about to hit a player. */
public final class Deflector {
    /** On both sides, or other players' games would take the arrow for a hit and remove it. They only guess, the server knows about price and pause. */
    public static boolean deflects(Player wearer, Projectile projectile) {
        if (!SuitModule.DEFLECTOR.in(wearer) || projectile.getOwner() == wearer) return false;
        if (!(wearer instanceof ServerPlayer player)) return true;
        if (!SuitModule.DEFLECTOR.works(player)) return false;
        Motion motion = AbilityServer.motion(player);
        long now = player.level().getGameTime();
        if (now < motion.deflectNext) return projectile.getId() == motion.deflected; // that one may still be inside them for a tick or two
        if (!Forms.spend(player, ModConfig.SYNCED.deflectorCost.get())) return false;
        motion.deflectNext = now + Math.round(20 * ModConfig.SYNCED.deflectorSeconds.get());
        motion.deflected = projectile.getId();
        player.level().playSound(null, player, SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
        player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, projectile.getX(), projectile.getY(), projectile.getZ(), 12, 0.15, 0.15, 0.15, 0.4);
        if (projectile instanceof ShulkerBullet) projectile.discard(); // it would turn round and come back
        return true;
    }

    private Deflector() {}
}
