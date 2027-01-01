package dev.scultech.form;

import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import dev.scultech.ModConfig;
import dev.scultech.ability.Sculk;
import dev.scultech.SculTech;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.research.Researcher;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = SculTech.MODID)
public final class FormEvents {
    /** Ichor from one kill, at most. */
    private static final int KILL_CAP = 2_000;

    /** Does a symbiote or a SculTech suit live in this one, worn or hidden? Or in whoever threw, shot or dropped it? Then sculk sensors and wardens take it for their own. */
    public static boolean kin(@Nullable Entity entity) {
        if (entity instanceof TraceableEntity thing && thing.getOwner() != entity) entity = thing.getOwner();
        return entity instanceof Player player && (ModAttachments.form(player).host() == Host.SYMBIOTE || ModAttachments.form(player).host() == Host.FUSED);
    }

    /** Before equipment is compared with last tick, so what slipped past the lock never gives its bonus. */
    @SubscribeEvent
    static void sweep(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Flight.observe(player);
        if (!player.isAlive() || ModAttachments.form(player).worn().isEmpty()) return;
        if (ModAttachments.form(player).deployed()) Deploying.store(player);
        else ArmourSwap.takeOff(player, null);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) Forms.tick(player);
    }

    @SubscribeEvent
    static void breathe(LivingBreatheEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Upkeep.sealed(player)) event.setCanBreathe(true);
    }

    /** Both sides, so the client does not even swing. */
    @SubscribeEvent
    static void attack(AttackEntityEvent event) {
        if (ModAttachments.form(event.getEntity()).scene().map(scene -> scene.type().handsBusy()).orElse(false)) event.setCanceled(true);
    }

    // An unfinished scene counts as "not worn": after a crash (login), and whenever the player leaves the place where it plays.

    @SubscribeEvent
    static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        // Hosts from before there was a list. Ahead of the rest, which may end a scene that takes the strand away.
        ModAttachments.form(event.getEntity()).genome().ifPresent(genome -> Researcher.learn(event.getEntity(), genome.strain()));
        interrupt(event);
        if (event.getEntity() instanceof ServerPlayer player) {
            Flight.resume(player);
            Calling.resume(player);
        }
    }

    /** Before the player is saved. */
    @SubscribeEvent
    static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        interrupt(event);
    }

    @SubscribeEvent
    static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        interrupt(event);
    }

    @SubscribeEvent
    static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        interrupt(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void gameMode(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.getNewGameMode() == GameType.SPECTATOR) interrupt(event);
    }

    private static void interrupt(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Forms.interrupt(player);
    }

    /** Darkness from a shrieker (no source) or a warden. Whoever hosts sculk sees through it; everyone else around does not. */
    @SubscribeEvent
    static void darkness(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(MobEffects.DARKNESS) && kin(event.getEntity()) && (event.getEffectSource() == null || event.getEffectSource() instanceof Warden)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Last of all, because anyone may still cancel the death. For mobs this is before sculk catalysts hear of it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void died(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead instanceof ServerPlayer player) Forms.died(player);
        else if (!(dead instanceof Player) && dead.level() instanceof ServerLevel level) {
            Player killer = killer(dead, event);
            if (killer != null) Sculk.killed(killer, dead);
            shareExperience(level, dead, event);
        }
    }

    private static @Nullable Player killer(LivingEntity dead, LivingDeathEvent event) {
        return event.getSource().getEntity() instanceof Player direct ? direct : dead.getLastHurtByPlayerMemoryTime() > 0 ? dead.getLastHurtByPlayer() : null;
    }

    @SubscribeEvent
    static void frenzy(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || event.getEntity() == player || !Upgrade.FRENZY.in(player) || !Forms.ready(player)) return;
        Body body = Body.of(player);
        body.frenzy = body.clock < body.frenzyUntil ? body.frenzy + 1 : 1;
        body.frenzyUntil = body.clock + 20 * ModConfig.SYNCED.frenzySeconds.get();
    }

    /**
     * Cradles around drink it, half of it if the killer wears a symbiote: that drinks the other half. Without a cradle it drinks first, on its own.
     * Only what nobody wants is left to catalysts and orbs.
     */
    private static void shareExperience(ServerLevel level, LivingEntity dead, LivingDeathEvent event) {
        if (dead.wasExperienceConsumed() || !dead.shouldDropExperience()) return;
        boolean byPlayer = dead.getLastHurtByPlayerMemoryTime() > 0;
        int xp = dead.getExperienceReward(level, event.getSource().getEntity());
        int left = xp;
        Player killer = killer(dead, event);
        ServerPlayer wearer = killer instanceof ServerPlayer player && !player.isSpectator() && ModAttachments.form(player).worn().map(worn -> !worn.isTech() || worn == FormType.SCULTECH).orElse(false) ? player : null;
        List<CradleBlockEntity> cradles = xp > 0 && ModConfig.SYNCED.killIchor.get() > 0 ? Cradle.hungry(level, dead.position()) : List.of();
        if (!cradles.isEmpty()) {
            int all = Cradle.killIchor(dead, xp), forCradles = wearer == null ? all : all / 2;
            int spare = Cradle.absorb(level, dead.position(), forCradles, cradles), used = Math.min(xp, ModConfig.SYNCED.killPoints.get());
            if (wearer != null) {
                Forms.feed(wearer, Math.min(all - forCradles + spare, KILL_CAP));
                Forms.nourish(wearer, all - forCradles + spare);
                spare = 0;
            }
            left -= used - (int) ((long) used * spare / Math.max(1, forCradles));
        } else if (wearer != null) {
            int offered = Math.min(left * Cradle.MB_PER_XP, KILL_CAP);
            int drunk = offered - Forms.feed(wearer, offered);
            Forms.nourish(wearer, (int) Math.min((long) xp * Cradle.MB_PER_XP, Integer.MAX_VALUE)); // on top: the player still gets the experience
            left -= (drunk + Cradle.MB_PER_XP - 1) / Cradle.MB_PER_XP;
        }
        if (left == xp) return;
        dead.skipDropExperience();
        if (left > 0 && byPlayer && level.getGameRules().get(GameRules.MOB_DROPS)) ExperienceOrb.award(level, dead.position(), left);
    }

    private FormEvents() {}
}
