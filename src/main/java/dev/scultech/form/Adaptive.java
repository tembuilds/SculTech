package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

/** Adaptive Plating: the swarm learns from what hits it. Each hit of the same kind hurts less than the last. What it knows is in the {@link Vitals}, so the HUD knows it too. */
public final class Adaptive {
    /** Until this cooldown is over it remembers. */
    static final String MEMORY = "adaptive";

    /** New ones only at the end: sent by number. */
    public enum Kind { MELEE, PROJECTILE, FIRE, EXPLOSION, MAGIC, OTHER }

    /** @param steps 1.. */
    public record Learned(Kind kind, int steps) {}

    private Adaptive() {}

    static Kind kind(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return Kind.EXPLOSION;
        if (source.is(DamageTypeTags.IS_PROJECTILE)) return Kind.PROJECTILE;
        if (source.is(DamageTypeTags.IS_FIRE)) return Kind.FIRE;
        if (source.is(Tags.DamageTypes.IS_MAGIC) || source.is(Tags.DamageTypes.IS_WITHER)) return Kind.MAGIC;
        return source.is(Tags.DamageTypes.IS_PHYSICAL) && source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity() ? Kind.MELEE : Kind.OTHER;
    }

    /** After so many hits of one kind it cannot get better. Both sides. */
    public static int most() {
        double step = ModConfig.SYNCED.adaptiveStep.get();
        return step <= 0 ? 0 : Math.min(MOST, (int) Math.ceil(ModConfig.SYNCED.adaptiveMost.get() / step));
    }

    private static final int MOST = 100;

    /** What it is set to right now, or null. On a client for its own player. */
    public static @Nullable Learned learned(Player player) {
        Vitals vitals = ModAttachments.vitals(player);
        int steps = vitals.adapted() >> 3;
        if (steps == 0 || !vitals.onCooldown(MEMORY, player.level().getGameTime()) || !SuitModule.ADAPTIVE_PLATING.in(player)) return null;
        return new Learned(Kind.values()[Math.min(vitals.adapted() & 7, Kind.values().length - 1)], steps);
    }

    /** Ticks until it forgets. */
    public static long left(Player player) {
        return ModAttachments.vitals(player).cooldowns().getOrDefault(MEMORY, 0L) - player.level().getGameTime();
    }

    /** Percent that a hit of the kind it is set to hurts less. */
    public static double less(int steps) {
        return Math.min(steps * ModConfig.SYNCED.adaptiveStep.get(), ModConfig.SYNCED.adaptiveMost.get());
    }

    /** A hit gets through to the swarm: 0..1, how much of it still counts. Then it knows better. */
    static float meet(ServerPlayer player, DamageSource source) {
        if (!SuitModule.ADAPTIVE_PLATING.in(player)) return 1F;
        Kind kind = kind(source);
        Learned before = learned(player);
        int steps = before != null && before.kind == kind ? before.steps : 0;
        int next = Math.min(steps + 1, most());
        if (next > steps && !Forms.spend(player, ModConfig.SYNCED.adaptiveCost.get())) next = steps;
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withAdapted(next == 0 ? 0 : kind.ordinal() | next << 3)
                .withCooldown(MEMORY, player.level().getGameTime(), 20 * ModConfig.SYNCED.adaptiveSeconds.get()));
        return (float) (1 - Math.clamp(less(steps) / 100, 0, 1));
    }
}
