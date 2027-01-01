package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.FormState;
import dev.scultech.form.Forms;
import dev.scultech.form.Nanobots;
import dev.scultech.form.SuitModule;
import dev.scultech.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** The Nano Combat Kit, also built into the SculTech suit, makes weapons of the empty hand: a blade to hit, a shield while the use key is held. What the blade adds is in the attributes, see FormAttributes. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class NanoCombat {
    private static final double PUSH = 0.5; // like a shield

    private NanoCombat() {}

    /** The hand is free and the suit can pay for what grows from it. On both sides, on a client only true for its own player. */
    public static boolean ready(Player player) {
        return SuitModule.NANO_COMBAT.works(player) && player.getMainHandItem().isEmpty() && Abilities.affordable(player, ModConfig.SYNCED.nanoforgeCost.get());
    }

    // ---- the blade

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void hit(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ready(player)) Forms.spend(player, ModConfig.SYNCED.nanoforgeCost.get());
    }

    // ---- the shield

    /** Both sides: it could be up now. */
    public static boolean mayShield(Player player) {
        return ready(player) && !ModAttachments.form(player).cutting() && (Sculk.worn(player) || ModAttachments.vitals(player).nanobots() > 0) && !player.isUsingItem() && !player.isSleeping();
    }

    static void shield(ServerPlayer player, boolean up) {
        FormState form = ModAttachments.form(player);
        if (form.shield() == up || up && !mayShield(player)) return;
        AbilityServer.motion(player); // so that it is asked every tick
        ModAttachments.setForm(player, form.withShield(up));
    }

    static void tick(ServerPlayer player) {
        if (ModAttachments.form(player).shield() && !mayShield(player)) shield(player, false);
    }

    /** Before armour and everything else that softens a hit, but after whoever changes how hard it is. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void stop(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ModAttachments.form(player).shield() || event.getAmount() <= 0F) return;
        DamageSource source = event.getSource();
        Vec3 from = source.getSourcePosition();
        if (from == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !front(player, from)) return;
        if (!mayShield(player) || !Forms.spend(player, ModConfig.SYNCED.nanoforgeCost.get())) return;
        float left = Sculk.worn(player) ? Forms.spend(player, Math.round(Math.min(event.getAmount(), 100_000F) * ModConfig.SYNCED.scultechHit.get())) ? 0F : event.getAmount() : Nanobots.shield(player, event.getAmount());
        if (left > 0F) {
            event.setAmount(left);
            shield(player, false); // the key has to be pressed again
        } else event.setCanceled(true);
        if (source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity()) {
            Vec3 way = player.position().subtract(attacker.position());
            attacker.knockback(PUSH, way.x, way.z, source, 0F);
        }
        Vec3 chest = player.getEyePosition().subtract(0, 0.35, 0);
        AbilityServer.show(player, Kind.SHIELD, chest.add(from.subtract(chest).normalize().scale(0.7)), left > 0F ? 1 : 0, true);
    }

    /** In the half before their eyes, like a shield. */
    private static boolean front(Player player, Vec3 from) {
        Vec3 way = from.subtract(player.position()).multiply(1, 0, 1);
        return way.dot(Aim.look(player.getYHeadRot(), 0F)) > 0;
    }
}
