package dev.scultech.ability;

import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityPayloads.Show;
import dev.scultech.form.Upgrade;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What the Howler does. Server only. */
public final class Howl {
    /** Half as wide as the blast, on top of the creature's own size. */
    private static final double WIDE = 0.5;

    /** Hits everything in a line up to the first wall. */
    static boolean blast(ServerPlayer player, float yaw, float pitch) {
        if (!pay(player)) return false;
        Vec3 look = Aim.look(yaw, pitch);
        Aim.Line line = Aim.line(player, look, blastRange(player), WIDE);
        float damage = blastDamage(player);
        List<LivingEntity> hit = new ArrayList<>();
        for (LivingEntity target : line.met()) {
            // The edge of the blast must not reach round a corner.
            boolean straight = target.getBoundingBox().contains(line.from()) || target.getBoundingBox().clip(line.from(), line.to()).isPresent();
            if (Aim.hurtable(player, target) && (straight || player.hasLineOfSight(target)) && strike(player, target, look, damage)) hit.add(target);
        }
        for (LivingEntity dragon : Aim.dragons(player, line)) if (strike(player, dragon, look, damage)) hit.add(dragon);
        int jumps = Upgrade.RESONANCE.in(player) ? ModConfig.SYNCED.resonance.get() : Upgrade.ECHO_CHAIN.in(player) ? ModConfig.SYNCED.echoChain.get() : 0;
        resonate(player, hit, damage * ModConfig.SYNCED.resonanceDamage.get().floatValue() / 100F, jumps);
        player.level().gameEvent(player, GameEvent.ENTITY_ACTION, player.position());
        AbilityServer.show(player, Kind.BLAST, line.to(), line.side() == null ? 0 : Show.MET, false);
        return true;
    }

    private static boolean pay(ServerPlayer player) {
        return AbilityServer.pay(player, BLAST, blastCost(player), 0F);
    }

    private static boolean strike(ServerPlayer player, LivingEntity target, Vec3 way, float damage) {
        boolean shock = Upgrade.SHOCKWAVE.in(player);
        ItemStack shield = target.getItemBlockingWith();
        BlocksAttacks blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
        if (shock && blocks != null) blocks.disable(player.level(), target, ModConfig.SYNCED.shockwaveShield.get().floatValue(), shield);
        Sculk.touch(player, target, false); // before it may die of it
        if (!AbilityServer.hurt(player, target, BLAST_DAMAGE, damage)) return false;
        target.knockback(shock ? ModConfig.SYNCED.shockwave.get() : 0.4, -way.x, -way.z, AbilityServer.source(player, BLAST_DAMAGE), 0F);
        if (target instanceof ServerPlayer other) other.syncVelocity = true;
        AbilityServer.show(player, Kind.HIT, target.getBoundingBox().getCenter(), 0, true);
        return true;
    }

    /** From everything hit so far to the nearest enemy that was not. */
    private static void resonate(ServerPlayer player, List<LivingEntity> hit, float damage, int jumps) {
        double range = ModConfig.SYNCED.resonanceRange.get();
        for (int i = jumps; i > 0; i--) {
            LivingEntity from = null, to = null;
            double nearest = range * range;
            for (LivingEntity source : hit) {
                LivingEntity next = next(player, source, hit, range);
                if (next == null || next.distanceToSqr(source) > nearest) continue;
                nearest = next.distanceToSqr(source);
                from = source;
                to = next;
            }
            if (to == null) return;
            Vec3 way = to.position().subtract(from.position());
            hit.add(to); // also when it took no damage, or it would be tried again
            if (strike(player, to, way, damage)) AbilityServer.show(player, Kind.RESONATE, to.getBoundingBox().getCenter(), from.getId(), true);
        }
    }

    private static @Nullable LivingEntity next(ServerPlayer player, LivingEntity from, List<LivingEntity> hit, double range) {
        return player.level().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(range), e -> !hit.contains(e) && Aim.enemy(player, e) && e.hasLineOfSight(from))
                .stream().min(java.util.Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
    }

    static boolean hush(ServerPlayer player) {
        if (!AbilityServer.pay(player, HUSH, 0, 0F)) return false;
        int ticks = 20 * ModConfig.SYNCED.hushSeconds.get();
        AbilityServer.motion(player).hushUntil = player.level().getGameTime() + ticks;
        AbilityServer.show(player, Kind.HUSH, Vec3.ZERO, ticks, true);
        return true;
    }

    /** No vibration comes from there. */
    public static boolean hushed(ServerLevel level, Vec3 at) {
        double range = ModConfig.SYNCED.hushRange.get();
        for (ServerPlayer player : level.players()) {
            Motion motion = player.getExistingDataOrNull(MOTION);
            if (motion != null && level.getGameTime() < motion.hushUntil && player.distanceToSqr(at) <= range * range) return true;
        }
        return false;
    }

    private Howl() {}
}
