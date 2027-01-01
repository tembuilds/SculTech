package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.ability.Sculk;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;

/** What wearing something costs, and what it gives back, tick by tick. */
final class Upkeep {
    private static final int ENERGY_PER_TICK = 5;
    private static final int FIRE_PER_TICK = 2;
    private static final float COOLING = 0.5F;
    private static final int HEAL_PRICE = 40;
    private static final int HEAL_EVERY = 20;
    private static final int HEAL_AFTER = 60; // the SculTech suit too, but it takes no ichor for it
    private static final int BITE_EVERY = 40;
    /** A starving symbiote stops biting at this health and hides. */
    static final float LETS_GO_AT = 4F;

    private Upkeep() {}

    static void tick(ServerPlayer player, Body body) {
        if (body.clock % 10 == 0) Sculk.refill(player);
        FormState form = ModAttachments.form(player);
        FormType worn = form.worn().orElse(null);
        if (form.genome().isPresent() && Forms.costFactor(FormType.REAVER) == 0) { // costs nothing: always well fed
            ModAttachments.setVitals(player, ModAttachments.vitals(player).withIchor(form.genome().get().strain().form().capacity));
        }
        if (worn != null) {
            Vitals vitals = ModAttachments.vitals(player);
            if (vitals.heat() > 0F) vitals = vitals.withHeat(vitals.heat() - COOLING * (SuitModule.COOLING_VENTS.in(player) ? ModConfig.SYNCED.coolingVents.get().floatValue() : 1F));
            if (!player.hasInfiniteMaterials()) {
                vitals = worn.isTech() ? tech(player, form, vitals, body) : symbiote(player, form, worn, vitals, body);
            }
            ModAttachments.setVitals(player, vitals);
            if (worn == FormType.SCULTECH) mend(player, form, body);
            if (!worn.isTech() && vitals.ichor() == 0 && form.scene().isEmpty() && body.clock % BITE_EVERY == 0 && !player.hasInfiniteMaterials()) starve(player);
        }
        form = ModAttachments.form(player); // starving may have changed it
        FormType gauge = form.worn().or(() -> ModAttachments.form(player).genome().map(genome -> genome.strain().form())).orElse(null);
        if (form.stowed()) { // the lamp on the pack shows its charge
            ModAttachments.setForm(player, form.withVigor(vigor(Gantry.data(ModAttachments.wardrobe(player).suit()).energy(), form.capacity(form.suit()))));
            return;
        }
        ModAttachments.setForm(player, form.withVigor(gauge == null ? 4 : vigor(ModAttachments.vitals(player).amount(gauge), form.capacity(gauge))));
    }

    private static Vitals tech(ServerPlayer player, FormState form, Vitals vitals, Body body) {
        if (body.clock % 10 != 0) return vitals; // ten ticks at once: every change is a packet to the player
        FormType worn = form.worn().orElseThrow();
        double perTick = wearing(worn) + (sealed(player) ? ModConfig.SYNCED.sealedHelmet.get() : 0) + Flight.price(player, body);
        int energy = vitals.energy() - due(body.clock / 10, perTick * 10 * Forms.costFactor(worn));
        if (SuitModule.SOLAR_SKIN.in(player) && sunny(player)) energy += 10 * solar(worn);
        if (Upgrade.CLOSED_LOOP.in(player) && vitals.charge() >= Sculk.most(player)) energy += ModConfig.SYNCED.closedLoop.get() / 2;
        // Never less than before for being too full: the config may have changed.
        energy = Math.min(energy, Math.max(vitals.energy(), form.capacity(worn)));
        return energy == vitals.energy() ? vitals : vitals.withEnergy(energy);
    }

    /** The sculk half closes wounds, with or without FE. */
    private static void mend(ServerPlayer player, FormState form, Body body) {
        if (form.scene().isEmpty() && body.clock % HEAL_EVERY == 0 && body.clock - body.lastHurt >= HEAL_AFTER && player.isAlive() && player.getHealth() < player.getMaxHealth()) {
            player.heal(ModConfig.SYNCED.scultechHeal.get().floatValue());
        }
    }

    private static int solar(FormType suit) {
        return (switch (suit) {
            case SILT -> ModConfig.SYNCED.siltSolar;
            case STARLING -> ModConfig.SYNCED.starlingSolar;
            case SCULTECH -> ModConfig.SYNCED.scultechSolar;
            default -> ModConfig.SYNCED.solarSkin;
        }).get();
    }

    /** FE per tick, before the config's factor. */
    static int wearing(FormType suit) {
        return suit.flies() ? ModConfig.SYNCED.flyer(suit).worn().get() : ENERGY_PER_TICK;
    }

    /** Under water with a helmet that keeps it out. */
    static boolean sealed(ServerPlayer player) {
        return SuitModule.SEALED_HELMET.in(player) && player.isEyeInFluid(FluidTags.WATER) && FormAttributes.powered(player, ModAttachments.form(player).worn().orElseThrow());
    }

    private static boolean sunny(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        return level.isBrightOutside() && level.canSeeSky(head) && !level.isRainingAt(head);
    }

    private static Vitals symbiote(ServerPlayer player, FormState form, FormType worn, Vitals vitals, Body body) {
        double factor = Forms.costFactor(worn);
        int drain = body.clock % 10 == 0 ? due(body.clock / 10, factor) : 0;
        if (player.isOnFire()) drain += due(body.clock, FIRE_PER_TICK * factor);
        int price = (int) Math.round(HEAL_PRICE * factor);
        int every = Upgrade.QUICK_HEALING.in(player) ? (int) Math.max(1, Math.round(HEAL_EVERY / ModConfig.SYNCED.quickHealing.get())) : HEAL_EVERY;
        if (form.scene().isEmpty() && body.clock % every == 0 && body.clock - body.lastHurt >= HEAL_AFTER
                && player.getHealth() < player.getMaxHealth() && vitals.ichor() - price >= worn.capacity * Forms.HUNGRY) {
            player.heal(1F);
            drain += price;
        }
        return drain == 0 ? vitals : vitals.withIchor(vitals.ichor() - drain);
    }

    private static void starve(ServerPlayer player) {
        if (player.getHealth() > LETS_GO_AT) {
            Forms.hurt(player, 1F, LETS_GO_AT);
            Forms.say(player, "starving");
        } else {
            Forms.retract(player);
            Forms.say(player, "lets_go");
        }
    }

    /** The whole units due in step n, so that fractions add up over time. */
    static int due(int step, double perStep) {
        return (int) (Math.floor((step + 1) * perStep) - Math.floor(step * perStep));
    }

    private static int vigor(int amount, int capacity) {
        float share = (float) amount / capacity;
        return share <= 0F ? 0 : share < Forms.HUNGRY ? 1 : share < 0.4F ? 2 : share < 0.7F ? 3 : 4;
    }
}
