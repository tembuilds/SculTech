package dev.scultech.ability;

import static dev.scultech.ability.Abilities.CUTTER;
import static dev.scultech.ability.Abilities.CUTTER_DAMAGE;
import static dev.scultech.ability.Abilities.DUST_DAMAGE;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.Flight;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Nanobots;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The laser of the STARLING and the stream of dust of the SILT: on while the key is held. The server aims with the look it knows and takes price, heat and health; everybody draws the beam for themselves, see {@link #aim}. */
public final class Cutter {
    private static final int HIT_EVERY = 10, BURN_SECONDS = 3, SLOW_TICKS = 40;
    private static final double MARGIN = 0.3;

    /** @param target the first creature it meets that may be hurt, or null. @param block where it ends if it meets none, null in open air */
    public record Beam(Vec3 from, Vec3 to, @Nullable LivingEntity target, @Nullable BlockHitResult block) {}

    private Cutter() {}

    private static ModConfig.Synced.Flyer numbers(Player player) {
        return ModConfig.SYNCED.flyer(Flight.suit(player));
    }

    /** Nanobots instead of light: slows instead of burning, and uses some of them up. */
    public static boolean dust(Player player) {
        return Flight.suit(player) == FormType.SILT;
    }

    /** Blocks. */
    public static double range(Player player) {
        return numbers(player).cutterRange().get();
    }

    /** FE per tick. */
    public static int cost(Player player) {
        return numbers(player).cutterCost().get();
    }

    /** The same on both sides. */
    public static Beam aim(Player player, float yaw, float pitch) {
        Aim.Line line = Aim.line(player, Aim.look(yaw, pitch), range(player), MARGIN);
        for (LivingEntity target : line.met()) {
            if (Aim.hurtable(player, target)) return new Beam(line.from(), Aim.entry(target, line.from(), line.to(), 0), target, null); // it passes pets by
        }
        List<EnderDragon> dragons = Aim.dragons(player, line);
        return dragons.isEmpty() ? new Beam(line.from(), line.to(), null, line.side()) : new Beam(line.from(), line.to(), dragons.getFirst(), null);
    }

    /** Both sides: may it be switched on now? */
    public static boolean usable(Player player) {
        return Abilities.usable(player, CUTTER, cost(player)) && (!dust(player) || ModAttachments.vitals(player).nanobots() > 0) && ModAttachments.form(player).flight() != FlightMode.BOOST;
    }

    /** After so many ticks on the same target. */
    public static float damage(Player player, int ticks) {
        double least = numbers(player).cutterDamage().get(), warm = 20 * ModConfig.SYNCED.cutterWarmUp.get();
        double most = Math.max(least, numbers(player).cutterMost().get());
        double lens = SuitModule.FOCUS_LENS.in(player) ? ModConfig.SYNCED.focusLens.get() : 0;
        return (float) (least + (most - least) * (warm <= 0 ? 1 : Math.min(1, ticks / warm)) + lens);
    }

    static void hold(ServerPlayer player, Motion motion, boolean on) {
        if (on == motion.cutting || on && !usable(player)) return;
        motion.cutting = on;
        motion.cutTarget = -1;
        motion.cutTicks = 0;
        Mining.stop(player, motion);
        ModAttachments.setForm(player, ModAttachments.form(player).withCutting(on));
        if (on) player.level().gameEvent(player, GameEvent.PROJECTILE_SHOOT, player.position());
    }

    static void tick(ServerPlayer player, Motion motion) {
        if (!motion.cutting) return;
        if (!usable(player) || !Forms.spend(player, cost(player))) {
            hold(player, motion, false); // the key has to be pressed again
            return;
        }
        boolean dust = dust(player);
        if (dust) {
            long each = ModConfig.SYNCED.siltDustReserve.get(), n = motion.cutTicks++;
            Nanobots.scatter(player, (int) ((n + 1) * each / 20 - n * each / 20));
        }
        long now = player.level().getGameTime();
        Beam beam = aim(player, player.getYRot(), player.getXRot());
        LivingEntity target = beam.target();
        if (target == null) {
            motion.cutTarget = -1;
        } else {
            if (motion.cutTarget != target.getId()) {
                motion.cutTarget = target.getId();
                motion.cutSince = now;
            }
            if (Upgrade.LIVING_BEAM.in(player)) Sculk.touch(player, target, false);
            // Not a clock: a hit that something else swallowed is tried again in the next tick.
            if (now >= motion.cutNext && AbilityServer.hurt(player, target, dust ? DUST_DAMAGE : CUTTER_DAMAGE, damage(player, (int) (now - motion.cutSince)))) {
                motion.cutNext = now + HIT_EVERY;
                int slow = ModConfig.SYNCED.siltDustSlow.get();
                if (!dust) target.igniteForSeconds(BURN_SECONDS);
                else if (slow > 0) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, slow - 1), player);
            }
        }
        if (Mining.laser(player, motion, beam.from(), beam.block())) return; // that makes no heat
        Forms.heat(player, numbers(player).cutterHeat().get().floatValue());
        if (ModAttachments.vitals(player).onCooldown(CUTTER, now)) {
            hold(player, motion, false);
            AbilityServer.show(player, Kind.OVERHEAT, Vec3.ZERO, 0, true);
        }
    }
}
