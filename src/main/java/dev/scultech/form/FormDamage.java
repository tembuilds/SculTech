package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

/** What a form does to a hit, on top of the armour attributes. */
@EventBusSubscriber(modid = SculTech.MODID)
final class FormDamage {
    private static final int ENERGY_PER_POINT = 200; // what lives in its wearer has its own
    private static final float LIGHTNING_LOSS = 0.25F;
    private static final int POWER_CUT = 40;
    private static final float WEAKNESS = 0.5F;
    /** The sculk half of a SculTech suit still protects when its FE are gone. */
    private static final float SCULK_HALF = 0.5F;
    private static final String SECOND_HEART = "second_heart";

    private FormDamage() {}

    /** Before armour: fire and sonic booms hurt a symbiote half as much again. */
    @SubscribeEvent
    static void incoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        FormState form = ModAttachments.form(player);
        if (form.worn().isEmpty() || form.worn().get().isTech()) return;
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && Upgrade.ASH_SKIN.in(player)) return;
        if (event.getSource().is(DamageTypeTags.IS_FIRE) || event.getSource().is(DamageTypes.SONIC_BOOM)) {
            event.setAmount(event.getAmount() * (1F + WEAKNESS * form.share(player.level().getGameTime())));
        }
    }

    /** Held in the air by the gantry, unable to do anything: nothing may happen to them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void held(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (ModAttachments.form(player).scene().filter(scene -> scene.type().safe()).isPresent()) event.setCanceled(true);
    }

    /** With power a suit that flies breaks every fall. */
    @SubscribeEvent
    static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ModAttachments.form(player).flies() || !FormAttributes.powered(player, ModAttachments.form(player).worn().orElseThrow())) return;
        Scene scene = ModAttachments.form(player).scene().orElse(null);
        float frame = scene == null ? 0F : scene.frame(player.level().getGameTime(), 0F);
        if (scene == null || scene.type().comesOut() && scene.rate() > 0F || ModAttachments.form(player).guarded() || scene.type().protects(BodyPart.LEFT_LEG, frame) && scene.type().protects(BodyPart.RIGHT_LEG, frame)) event.setCanceled(true);
    }

    /** After armour, enchantments and effects. */
    @SubscribeEvent
    static void taken(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        FormState form = ModAttachments.form(player);
        FormType worn = form.worn().orElse(null);
        float share = form.share(player.level().getGameTime());
        if (worn == null || share <= 0F) return;
        DamageSource source = event.getSource();
        if (worn.isTech() && source.is(DamageTypes.SONIC_BOOM)) Forms.lock(player, POWER_CUT);
        if (worn == FormType.SILT && source.is(DamageTypes.SONIC_BOOM)) Nanobots.scatter(player, ModConfig.SYNCED.nanobotsScattered.get());
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypes.STARVE) || source.is(DamageTypes.SONIC_BOOM)) return;
        boolean powered = FormAttributes.powered(player, worn);
        if (!powered && worn != FormType.SCULTECH) return;
        DamageContainer hit = event.getContainer();
        float raw = hit.getNewDamage() + hit.getReduction(Reduction.ARMOR) + hit.getReduction(Reduction.ENCHANTMENTS) + hit.getReduction(Reduction.MOB_EFFECTS);
        double reduction = Math.min(1, FormStat.REDUCTION.amount(worn) + FormAttributes.extra(player, FormStat.REDUCTION));
        event.setNewDamage(event.getNewDamage() * (1F - (float) reduction * share * (powered ? 1F : SCULK_HALF)));
        if (worn == FormType.SILT && event.getNewDamage() > 0F) event.setNewDamage(Nanobots.absorb(player, event.getNewDamage() * Adaptive.meet(player, source), share));
        if (worn.isTech() && !player.hasInfiniteMaterials()) {
            Vitals vitals = ModAttachments.vitals(player);
            double loss = Math.min(raw, 100_000F) * share * (worn == FormType.SILT ? ModConfig.SYNCED.siltHit.get() : worn == FormType.SCULTECH ? ModConfig.SYNCED.scultechHit.get() : ENERGY_PER_POINT) * Forms.costFactor(worn);
            if (source.is(DamageTypeTags.IS_LIGHTNING)) loss += vitals.energy() * LIGHTNING_LOSS;
            ModAttachments.setVitals(player, vitals.withEnergy(vitals.energy() - (int) Math.round(loss)));
        }
    }

    @SubscribeEvent
    static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getInflictedDamage() > 0F) {
            Body body = Body.of(player);
            body.lastHurt = body.clock;
            if (ModAttachments.form(player).scene().filter(scene -> scene.type().surgical()).isPresent()) Forms.interrupt(player);
            if (player.getHealth() > 0F && player.getHealth() <= ModConfig.SYNCED.reflexHealth.get()) Calling.reflex(player, body);
        }
    }

    /** Second Heart: a deadly hit does not kill. After totems, before anyone hears of the death. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void secondHeart(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (ModAttachments.form(player).worn().isEmpty() || !Upgrade.SECOND_HEART.in(player)) return;
        Vitals vitals = ModAttachments.vitals(player);
        long now = player.level().getGameTime();
        if (vitals.onCooldown(SECOND_HEART, now)) return;
        ModAttachments.setVitals(player, vitals.withCooldown(SECOND_HEART, now, 20 * ModConfig.SYNCED.secondHeartCooldown.get()));
        event.setCanceled(true);
        player.setHealth(ModConfig.SYNCED.secondHeart.get().floatValue());
        player.level().playSound(null, player, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2F, 0.6F);
        player.level().sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY(0.6), player.getZ(), 24, 0.4, 0.5, 0.4, 0.08);
        Forms.say(player, "second_heart");
    }

    /** Held by a machine, nobody is knocked about. */
    @SubscribeEvent
    static void knockback(LivingKnockBackEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof ServerPlayer player && ModAttachments.form(player).scene().map(scene -> scene.type().clamped).orElse(false)) event.setCanceled(true);
    }
}
