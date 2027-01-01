package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The swarm a SILT is made of. It throws itself in the way of what would still hurt, and is built anew from FE, deployed or not. The number is in the {@link Vitals}, for its
 * owner; how thick the suit looks is in the {@link FormState}, for everybody.
 */
public final class Nanobots {
    private Nanobots() {}

    /** Both sides. */
    public static int most(List<SuitModule> modules) {
        return ModConfig.SYNCED.nanobots.get() + (modules.contains(SuitModule.SPARE_SWARM) ? ModConfig.SYNCED.spareSwarm.get() : 0);
    }

    /** Of the one in this player. */
    public static int most(Player player) {
        return most(ModAttachments.form(player).modules());
    }

    public static int most(ItemStack implant) {
        return most(Gantry.data(implant).modules());
    }

    /** 0..1. For their own player only on a client. */
    public static float share(Player player) {
        return Math.clamp((float) ModAttachments.vitals(player).nanobots() / most(player), 0F, 1F);
    }

    /** What is left of this damage. protects: how much of the body is covered, 0..1. */
    static float absorb(ServerPlayer player, float damage, float protects) {
        Vitals vitals = ModAttachments.vitals(player);
        double each = ModConfig.SYNCED.nanobotsPerPoint.get();
        double points = damage * protects * ModConfig.SYNCED.nanobotShare.get() / 100;
        if (each > 0) points = Math.min(points, vitals.nanobots() / each);
        // If they would die anyway it keeps what Reconstruction needs.
        if (each > 0 && damage - points >= player.getHealth() + player.getAbsorptionAmount() && Reconstruction.able(player)) {
            points = Math.min(points, (vitals.nanobots() - ModConfig.SYNCED.reconstructReserve.get()) / each);
        }
        if (points <= 0) return damage;
        ModAttachments.setVitals(player, vitals.withNanobots(vitals.nanobots() - (int) Math.ceil(points * each - 1.0E-4)));
        return (float) (damage - points);
    }

    /** The shield of a Nano Combat Kit stops this. What it is too weak for is given back. */
    public static float shield(ServerPlayer player, float damage) {
        Vitals vitals = ModAttachments.vitals(player);
        Body body = Body.of(player);
        body.lastHurt = body.clock; // they rebuild later, as after any hit
        double each = ModConfig.SYNCED.nanoforgeShield.get();
        double points = each <= 0 ? damage : Math.min(damage, vitals.nanobots() / each);
        ModAttachments.setVitals(player, vitals.withNanobots(vitals.nanobots() - (int) Math.ceil(points * each - 1.0E-4)));
        return points >= damage ? 0F : (float) (damage - points);
    }

    /** So many are gone. */
    public static void scatter(ServerPlayer player, int lost) {
        Vitals vitals = ModAttachments.vitals(player);
        ModAttachments.setVitals(player, vitals.withNanobots(vitals.nanobots() - lost));
    }

    /** Every tick, for everybody. */
    static void tick(ServerPlayer player, Body body) {
        FormState form = ModAttachments.form(player);
        if (form.host() == Host.NANITES && body.clock % 10 == 0) build(player, form, body);
        if (form.asleep()) ModAttachments.setCharge(player, Gantry.data(ModAttachments.implant(player).item()).energy());
        if (form.host() != Host.NANITES) return;
        int left = ModAttachments.vitals(player).nanobots();
        ModAttachments.setForm(player, ModAttachments.form(player).withSwarm(Math.clamp((int) Math.ceil((double) FormState.WHOLE * left / most(player)), 0, FormState.WHOLE)));
    }

    /** What ten ticks bring. */
    private static void build(ServerPlayer player, FormState form, Body body) {
        Vitals vitals = ModAttachments.vitals(player);
        int most = most(player), missing = most - vitals.nanobots();
        if (missing < 0) { // the config has changed, or the Spare Swarm is out
            ModAttachments.setVitals(player, vitals.withNanobots(most));
            return;
        }
        if (missing == 0 || body.clock - body.lastHurt < 20 * ModConfig.SYNCED.nanobotWait.get()) return;
        int made = Math.min(missing, Upkeep.due(body.clock / 10, ModConfig.SYNCED.nanobotsPerSecond.get() / 2));
        double each = player.hasInfiniteMaterials() ? 0 : ModConfig.SYNCED.nanobotCost.get() * Forms.costFactor(FormType.SILT);
        ItemStack implant = ModAttachments.implant(player).item();
        int energy = form.asleep() ? Gantry.data(implant).energy() : vitals.energy();
        if (each > 0) made = (int) Math.min(made, energy / each);
        if (made <= 0 || energy <= 0 && !player.hasInfiniteMaterials()) return;
        int left = energy - (int) Math.round(made * each);
        vitals = vitals.withNanobots(vitals.nanobots() + made);
        ModAttachments.setVitals(player, form.asleep() ? vitals : vitals.withEnergy(left));
        if (!form.asleep() || left == energy) return;
        ItemStack paid = implant.copy();
        paid.set(ModComponents.SUIT, Gantry.data(paid).withEnergy(left));
        Implanting.change(player, paid);
    }

    // ---- the implant as an item. It says nothing while they are all there

    public static int in(ItemStack implant) {
        return Math.min(implant.getOrDefault(ModComponents.NANOBOTS, most(implant)), most(implant));
    }

    public static void pack(ItemStack implant, int left) {
        if (left >= most(implant)) implant.remove(ModComponents.NANOBOTS);
        else implant.set(ModComponents.NANOBOTS, left);
    }
}
