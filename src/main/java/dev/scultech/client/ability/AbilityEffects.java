package dev.scultech.client.ability;

import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.minecraft.world.entity.projectile.Projectile;
import dev.scultech.ability.Fusion;
import dev.scultech.ability.Sculk;
import dev.scultech.ability.SuitAbility;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityPayloads.Reveal;
import dev.scultech.ability.AbilityPayloads.Scan;
import dev.scultech.ability.AbilityPayloads.Show;
import dev.scultech.ability.Aim;
import dev.scultech.client.flight.FlightView;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.client.render.rivet.Sparks;
import dev.scultech.client.render.silt.Grains;
import dev.scultech.client.render.silt.Raids;
import dev.scultech.client.render.silt.SiltMotion;
import dev.scultech.client.render.silt.SiltPulse;
import dev.scultech.client.render.starling.Shrikes;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.Genome;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Everything seen and heard of an ability, for every player in sight. Knows nothing about rules. Drawn by {@link AbilityDrawing}. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class AbilityEffects {
    /** @param met it ends at something. @param face of the block there, null for a creature */
    record Shot(int player, Vec3 end, boolean charged, boolean met, @Nullable Direction face, int start, int seed) {
        int life() {
            return charged ? RepulsorDrawing.CHARGED_LIFE : RepulsorDrawing.TAP_LIFE;
        }
    }

    /** tech: throws up sparks, not sculk. */
    record Wave(Vec3 centre, int colour, int start, float range, boolean tech) {
        Wave(Vec3 centre, int colour, int start, float range) {
            this(centre, colour, start, range, false);
        }
    }

    /** The air a Stasis Pulse holds still. */
    record Field(int player, Vec3 centre, int colour, int start, int ends) {}

    /** A blast. from: null = where that player's chest is. wide: 1 = the blast itself. met: it struck something at the end. */
    record Boom(int player, @Nullable Vec3 from, Vec3 end, int colour, float wide, boolean met, int start) {}

    /** Counts client ticks that were not paused. */
    static int time;
    static final List<Shot> SHOTS = new ArrayList<>();
    static final List<Wave> WAVES = new ArrayList<>();
    static final List<Boom> BOOMS = new ArrayList<>();
    static final List<Field> FIELDS = new ArrayList<>();
    static final Map<Integer, Acting> ACTING = new HashMap<>();
    /** For the local player's own dust after a leap. */
    private static final int LEAP_LIMIT = 200;

    static Acting acting(int player) {
        return ACTING.computeIfAbsent(player, id -> new Acting());
    }

    static void clear() {
        SHOTS.clear();
        WAVES.clear();
        BOOMS.clear();
        FIELDS.clear();
        ACTING.clear();
        Echolocation.clear();
        OreSight.clear();
    }

    /** How far a Howler's chest or a Brood's back stands open, 0..1. */
    public static float open(int player, float partial) {
        Acting acting = ACTING.get(player);
        if (acting == null) return 0F;
        float now = time + partial, blasted = Acting.progress(acting.blasted, now, 12F), called = Acting.progress(acting.called, now, 26F);
        return Math.max(Acting.charge(acting.blast, now, acting.blastTicks), Math.max(blasted < 0F ? 0F : 1F - blasted * blasted, called < 0F ? 0F : Mth.sin(Mth.PI * (float) Math.sqrt(called))));
    }

    static int colour(@Nullable Entity player) {
        return player instanceof Player p ? ModAttachments.form(p).genome().map(Genome::colour).orElse(Genome.DEFAULT_COLOUR) : Genome.DEFAULT_COLOUR;
    }

    /** 0xAARRGGBB of a suit's lights. */
    static int glow(Player player) {
        FormState form = ModAttachments.form(player);
        return form.colours().glow() != 0 ? form.colours().glow() : 0xFF000000 | (form.wears(FormType.SILT) ? Grains.LIME : form.wears(FormType.STARLING) ? 0xB79CFF : 0xFFB23E);
    }

    /** Ticks after which a Dust Form that should be over must be another one. */
    private static final int UNSEEN = 60;

    /** Ticks for which this player is still dust, 0 or less = they are not. */
    public static float dustLeft(int player, float partial) {
        Acting acting = ACTING.get(player);
        float left = acting == null ? 0F : acting.dustEnds - time - partial;
        if (left > 0F || !(Minecraft.getInstance().level instanceof ClientLevel level) || !(level.getEntity(player) instanceof Player dust) || !ModAttachments.form(dust).dust()) return left;
        return left < -UNSEEN ? UNSEEN : 0.5F; // the server is a little later, or nobody here saw it begin
    }

    public static float dustSince(int player, float partial) {
        return time + partial - acting(player).dust;
    }

    /** Projectiles hang in a Stasis Pulse, except those of the player who made it. */
    @SubscribeEvent
    static void hang(EntityTickEvent.Pre event) {
        if (FIELDS.isEmpty() || !(event.getEntity() instanceof Projectile projectile) || !projectile.level().isClientSide()) return;
        for (Field field : FIELDS) {
            if (projectile.getOwner() instanceof Player owner && owner.getId() == field.player || !SuitAbility.holds(field.centre, projectile)) continue;
            event.setCanceled(true);
            projectile.setOldPosAndRot();
            if (time % 4 == 0) projectile.level().addParticle(ParticleTypes.ELECTRIC_SPARK, projectile.getX(), projectile.getY(), projectile.getZ(), 0, 0, 0);
            return;
        }
    }

    @SubscribeEvent
    static void handlers(RegisterClientPayloadHandlersEvent event) {
        event.register(Show.TYPE, (show, context) -> {
            if (show.player() == context.player().getId()) {
                if (show.kind() == Kind.TENDRIL_END) AbilityClient.tendrilEnded();
                if (show.kind() == Kind.HIT) AbilityClient.dashHit();
                if (show.kind() == Kind.GRIP && show.number() == 0) GrappleControl.ended();
            }
            show(show);
        });
        event.register(Reveal.TYPE, (reveal, context) -> Echolocation.reveal(reveal.entities()));
        event.register(Scan.TYPE, (scan, context) -> {
            OreSight.show(scan.ores());
            AbilityClient.scanned();
        });
    }

    static void show(Show show) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(show.player()) instanceof Player player)) return;
        Acting acting = acting(show.player());
        Vec3 at = show.at(), middle = player.getBoundingBox().getCenter();
        RandomSource random = level.getRandom();
        boolean self = player == Minecraft.getInstance().player;
        switch (show.kind()) {
            case CHARGE_LANCE -> {
                acting.lance = time;
                sound(middle, SoundEvents.COPPER_BULB_TURN_ON, 0.5F, 1.4F);
            }
            case CHARGE_LEAP -> {
                acting.leap = time;
                sound(middle, SoundEvents.PISTON_CONTRACT, 0.35F, 1.5F);
            }
            case CHARGE_END -> acting.lance = acting.leap = acting.blast = acting.fuse = -1;
            case CHARGE_BLAST -> {
                acting.blast = time;
                acting.blastTicks = Math.max(1, show.number());
                sound(middle, SoundEvents.WARDEN_TENDRIL_CLICKS, 0.9F, 0.7F);
                sound(middle, SoundEvents.WARDEN_SONIC_CHARGE, 0.7F, Math.clamp(28F / acting.blastTicks, 1.4F, 2F)); // shorter than the warden's
            }
            case BLAST -> {
                acting.blast = -1;
                acting.blasted = time;
                BOOMS.add(new Boom(show.player(), Sculk.worn(player) ? AbilityDrawing.hand(player, true) : null, at, colour(player), 1F, (show.number() & Show.MET) != 0, time));
                sound(middle, SoundEvents.WARDEN_SONIC_BOOM, 1.4F, 1.3F);
                sound(middle, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.35F, 1.7F);
                Vec3 back = middle.subtract(at).normalize();
                if ((show.number() & Show.MET) != 0) {
                    BlockState state = level.getBlockState(BlockPos.containing(at.subtract(back.scale(0.1))));
                    if (!state.isAir()) burst(level, at, back, new BlockParticleOption(ParticleTypes.BLOCK, state), 24, 3);
                    burst(level, at, back, ParticleTypes.POOF, 6, 0.12);
                }
            }
            case RESONATE -> {
                Entity from = level.getEntity(show.number());
                BOOMS.add(new Boom(show.player(), from == null ? middle : from.getBoundingBox().getCenter(), at, colour(player), 0.6F, true, time));
                sound(at, SoundEvents.WARDEN_SONIC_BOOM, 0.7F, 1.8F);
            }
            case HUSH -> {
                acting.hushed = time + show.number();
                if (show.number() == 0) return; // over early
                sound(middle, SoundEvents.SCULK_CLICKING_STOP, 1F, 0.5F);
                sound(middle, SoundEvents.CONDUIT_DEACTIVATE, 0.8F, 1.2F);
            }
            case CALL -> {
                boolean big = show.number() == 1;
                acting.called = time;
                sound(middle, SoundEvents.SCULK_CATALYST_BLOOM, 1F, 0.8F);
                sound(at, SoundEvents.WARDEN_EMERGE, big ? 0.6F : 0.3F, big ? 1.4F : 2F);
                sound(at, SoundEvents.SCULK_BLOCK_SPREAD, 1F, big ? 0.5F : 0.8F);
                Vec3 behind = middle.add(Aim.look(player.yBodyRot, 0F).scale(-0.4));
                for (int i = 0; i < 14; i++) level.addParticle(new TrailParticleOption(at.add(random.triangle(0, 0.4), 0.1, random.triangle(0, 0.4)), colour(player), 10 + random.nextInt(8)),
                        behind.x + random.triangle(0, 0.3), behind.y + random.triangle(0.2, 0.4), behind.z + random.triangle(0, 0.3), 0, 0, 0);
            }
            case BLOOM -> {
                for (int i = 0; i < 6; i++) level.addParticle(ParticleTypes.SCULK_SOUL, at.x + random.triangle(0, 0.4), at.y, at.z + random.triangle(0, 0.4), 0, 0.05, 0);
                sound(at, SoundEvents.SCULK_CATALYST_BLOOM, 0.8F, 1.3F);
            }
            case BURST -> {
                WAVES.add(new Wave(at.subtract(0, 0.8, 0), colour(player), time, ModConfig.SYNCED.burstRange.get().floatValue()));
                burst(level, at, new Vec3(0, 1, 0), ParticleTypes.SCULK_CHARGE_POP, 20, 0.2);
                sound(at, SoundEvents.SLIME_SQUISH, 1F, 0.5F);
                sound(at, SoundEvents.WARDEN_ATTACK_IMPACT, 0.8F, 1.3F);
            }
            case SHRIKE -> {
                Shrikes.strike(player, show.number(), at);
                sound(middle, SoundEvents.BREEZE_SHOOT, 0.35F, 1.8F);
                sound(at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.7F);
                burst(level, at, middle.subtract(at).normalize(), ParticleTypes.CRIT, 8, 0.3);
            }
            case LANCE -> lance(level, player, acting, at, (show.number() & Show.CHARGED) != 0, (show.number() & Show.MET) != 0);
            case LEAP -> {
                acting.leapt = time;
                acting.inLeap = true;
                float power = show.number() / (float) LEAP_TICKS;
                sound(middle, SoundEvents.PISTON_EXTEND, 0.7F, 0.9F - 0.2F * power);
                sound(middle, SoundEvents.WIND_CHARGE_BURST.value(), 0.35F + 0.2F * power, 1.3F);
                dust(level, player, 10 + (int) (14 * power), 0.12F + 0.1F * power);
                for (int i = 0; i < 6; i++) level.addParticle(ParticleTypes.ELECTRIC_SPARK, player.getRandomX(0.6), player.getY() + 0.1, player.getRandomZ(0.6), 0, -0.4, 0);
            }
            case LASH -> {
                acting.lashed = time;
                acting.lashYaw = (float) at.x;
                acting.lashPitch = (float) at.y;
                sound(middle, SoundEvents.FISHING_BOBBER_THROW, 0.9F, 0.45F);
                sound(middle, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 0.65F);
                sound(middle, SoundEvents.SLIME_SQUISH, 0.5F, 0.7F);
            }
            case POUNCE -> {
                acting.pounced = time;
                acting.pounceDir = at;
                sound(middle, SoundEvents.PHANTOM_FLAP, 0.9F, 0.8F);
                sound(middle, SoundEvents.WARDEN_TENDRIL_CLICKS, 0.8F, 1.3F);
                dust(level, player, 8, 0.1F);
            }
            case HIT -> {
                boolean strong = show.number() == 1;
                sound(at, strong ? SoundEvents.WARDEN_ATTACK_IMPACT : SoundEvents.PLAYER_ATTACK_CRIT, strong ? 0.9F : 0.7F, strong ? 1.2F : 0.8F);
                int colour = colour(player);
                for (int i = 0; i < (strong ? 22 : 10); i++) {
                    level.addParticle(new DustParticleOptions(random.nextInt(3) == 0 ? colour : 0x0B1B20, strong ? 1.2F : 0.9F),
                            at.x + random.triangle(0, 0.4), at.y + random.triangle(0, 0.5), at.z + random.triangle(0, 0.4), 0, 0, 0);
                    level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, random.triangle(0, 0.6), random.triangle(0.1, 0.5), random.triangle(0, 0.6));
                }
                if (self) SceneCamera.kick(strong ? 1.6F : 0.5F);
            }
            case TENDRIL -> {
                // Others learn the face from their own world: the nearest one to the end point.
                boolean block = show.number() < 0;
                throwRope(player, at, show.number(), block ? face(at) : null, false);
            }
            case TENDRIL_END -> {
                if (acting.rope != null && acting.rope.end < 0) {
                    acting.rope.end = time;
                    sound(middle, SoundEvents.LEAD_BREAK, 0.45F, 1.4F);
                }
            }
            case ECHO -> {
                WAVES.add(new Wave(player.position(), colour(player), time, (float) echoRange(player)));
                sound(middle, SoundEvents.WARDEN_TENDRIL_CLICKS, 1F, 0.6F);
                sound(middle, SoundEvents.WARDEN_HEARTBEAT, 1F, 0.8F);
                sound(middle, SoundEvents.CONDUIT_ACTIVATE, 0.3F, 1.8F);
            }
            case CLING -> acting.cling = show.number();
            case GRIP -> Limbs.grip(player, show.number());
            case JAB -> {
                Limbs.strike(player, at);
                sound(middle, SoundEvents.FISHING_BOBBER_THROW, 0.8F, 0.6F);
                sound(middle, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 0.8F);
            }
            case POUND -> {
                if (show.number() == 0) {
                    Limbs.slam(player, at);
                    sound(middle, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.5F);
                    return;
                }
                boolean slam = show.number() == 2;
                if (slam) {
                    WAVES.add(new Wave(at, colour(player), time, ModConfig.SYNCED.poundRange.get().floatValue()));
                }
                BlockState ground = level.getBlockState(BlockPos.containing(at.subtract(0, 0.2, 0)));
                if (!ground.isAir()) burst(level, at, new Vec3(0, 1, 0), new BlockParticleOption(ParticleTypes.BLOCK, ground), slam ? 40 : 20, slam ? 4 : 3);
                burst(level, at, new Vec3(0, 1, 0), ParticleTypes.POOF, slam ? 10 : 5, 0.12);
                sound(at, SoundEvents.MACE_SMASH_GROUND, slam ? 1.1F : 0.8F, slam ? 0.7F : 0.9F);
                sound(at, SoundEvents.WARDEN_ATTACK_IMPACT, 0.7F, slam ? 0.8F : 1.1F);
                if (self) SceneCamera.kick(slam ? 1.8F : 1.2F);
            }
            case HOLD -> {
                Entity target = level.getEntity(show.number());
                boolean fresh = target != null && !Limbs.held(target);
                Limbs.hold(player, show.number(), (int) at.z, (int) at.x, (int) at.y);
                if (!fresh) return; // only told once more, for whoever has just come
                Vec3 there = target.getBoundingBox().getCenter();
                sound(there, SoundEvents.SLIME_SQUISH, 1F, 0.7F);
                sound(there, SoundEvents.LEAD_TIED, 0.8F, 0.7F);
                for (int i = 0; i < 8; i++) level.addParticle(ParticleTypes.SCULK_CHARGE_POP, target.getRandomX(1), target.getRandomY(), target.getRandomZ(1), 0, 0.02, 0);
            }
            case LET_GO -> {
                Limbs.letGo(player, show.number());
                sound(at, SoundEvents.LEAD_BREAK, 0.4F, 1F);
            }
            case THROW -> {
                Limbs.strike(player, at.add(player.getLookAngle().scale(2.5)));
                sound(at, SoundEvents.PLAYER_ATTACK_SWEEP, 1F, 0.5F);
                sound(at, SoundEvents.BREEZE_SHOOT, 0.4F, 0.8F);
            }
            case SMASH -> {
                sound(middle, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.6F);
                sound(middle, SoundEvents.SLIME_SQUISH, 0.6F, 0.6F);
            }
            case FEAST -> {
                Vec3 chest = middle.add(0, 0.2, 0);
                for (int i = 0; i < 12; i++) {
                    level.addParticle(new TrailParticleOption(chest, colour(player), 8 + random.nextInt(8)),
                            at.x + random.triangle(0, 0.5), at.y + random.triangle(0, 0.6), at.z + random.triangle(0, 0.5), 0, 0, 0);
                }
                sound(middle, SoundEvents.WARDEN_HEARTBEAT, 0.7F, 1.5F);
            }
            case SHADE -> {
                for (int i = 0; i < 24; i++) level.addParticle(ParticleTypes.SCULK_SOUL, player.getRandomX(0.8), player.getRandomY(), player.getRandomZ(0.8), 0, 0.04, 0);
                sound(middle, SoundEvents.SCULK_BLOCK_SPREAD, 1F, 0.5F);
                sound(middle, SoundEvents.PHANTOM_FLAP, 0.5F, 0.5F);
            }
            case SWARM -> {
                Raids.send(player, show.number(), at);
                if (acting.sent == time) return; // one sound for all of them
                acting.sent = time;
                FlightView.scatter(player, 0.8F, 0.75F);
                sound(middle, SoundEvents.BREEZE_SHOOT, 0.3F, 1.5F);
                sound(middle, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7F, 0.6F);
            }
            case SHIELD -> {
                boolean broke = show.number() == 1;
                SiltMotion.struck(player);
                sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 0.5F + 0.2F * random.nextFloat());
                sound(at, broke ? SoundEvents.SHIELD_BREAK.value() : SoundEvents.SHIELD_BLOCK.value(), 0.6F, broke ? 0.8F : 1.4F);
                burst(level, at, at.subtract(middle).normalize(), ParticleTypes.CRIT, broke ? 14 : 5, 0.3);
                if (broke) FlightView.scatter(player, 0.6F, 1.2F);
                if (self) SceneCamera.kick(broke ? 1.4F : 0.5F);
            }
            case REBUILT -> {
                SiltPulse.start(player, true);
                FlightView.scatter(player, 1F, 0.6F);
                sound(middle, SoundEvents.CONDUIT_ACTIVATE, 0.9F, 0.6F);
                sound(middle, SoundEvents.BEACON_POWER_SELECT, 0.8F, 0.5F);
                int glow = ModAttachments.form(player).colours().glow() == 0 ? 0xFF000000 | Grains.LIME : ModAttachments.form(player).colours().glow();
                for (int i = -1; i <= 1; i++) Sparks.ring(level, middle.add(0, i * 0.5, 0), new Vec3(0, 1, 0), 24, glow);
                if (self) SceneCamera.kick(2F);
            }
            case SLAM -> {
                boolean hard = (show.number() & Show.HARD) != 0;
                acting.slammed = time;
                acting.inLeap = false;
                WAVES.add(new Wave(at, glow(player), time, show.number() & Show.HARD - 1, true));
                for (int ring = 1; ring <= (hard ? 3 : 2); ring++) dust(level, player, 20 + 8 * ring, 0.14F * ring);
                BlockState ground = level.getBlockState(player.getOnPos());
                if (!ground.isAir()) burst(level, at, new Vec3(0, 1, 0), new BlockParticleOption(ParticleTypes.BLOCK, ground), hard ? 60 : 34, 5);
                sound(at, hard ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, 1.2F, 0.7F);
                sound(at, SoundEvents.IRON_GOLEM_ATTACK, 1F, 0.5F);
                sound(at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4F, 1.5F);
                if (self) SceneCamera.kick(hard ? 3.2F : 2.2F);
            }
            case BULWARK -> {
                acting.bulwark = time + show.number();
                if (show.number() == 0) {
                    sound(middle, SoundEvents.PISTON_CONTRACT, 0.7F, 0.7F);
                    return;
                }
                sound(middle, SoundEvents.PISTON_EXTEND, 0.9F, 0.6F);
                sound(middle, SoundEvents.ANVIL_LAND, 0.35F, 0.7F);
                sound(middle, SoundEvents.BEACON_ACTIVATE, 0.6F, 1.6F);
                dust(level, player, 14, 0.1F);
                Sparks.ring(level, middle, new Vec3(0, 1, 0), 24, glow(player));
                if (self) SceneCamera.kick(1F);
            }
            case SONIC -> {
                acting.burst = time;
                acting.burstDir = at;
                sound(middle, SoundEvents.WARDEN_SONIC_BOOM, 0.9F, 1.9F);
                sound(middle, SoundEvents.WIND_CHARGE_BURST.value(), 1F, 0.9F);
                sound(middle, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8F, 0.6F);
                for (int i = 0; i < 24; i++) level.addParticle(ParticleTypes.CLOUD, middle.x, middle.y, middle.z, random.triangle(-at.x * 0.3, 0.35), random.triangle(-at.y * 0.3, 0.35), random.triangle(-at.z * 0.3, 0.35));
            }
            case STASIS -> {
                FIELDS.removeIf(field -> field.player == show.player());
                if (show.number() == 0) {
                    sound(at, SoundEvents.BEACON_DEACTIVATE, 0.7F, 1.7F);
                    return;
                }
                FIELDS.add(new Field(show.player(), at, glow(player), time, time + show.number()));
                Sparks.ring(level, at, new Vec3(0, 1, 0), 32, glow(player));
                sound(at, SoundEvents.CONDUIT_ACTIVATE, 1F, 1.5F);
                sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1F, 0.5F);
                sound(at, SoundEvents.BEACON_POWER_SELECT, 0.7F, 0.6F);
                if (self) SceneCamera.kick(1F);
            }
            case DUST -> {
                if (show.number() == 0) {
                    acting.dustEnds = Math.min(acting.dustEnds, time + 1); // at once, in tick
                    return;
                }
                acting.dust = time;
                acting.dustEnds = time + show.number();
                FlightView.scatter(player, 0.9F, 0.9F);
                sound(middle, SoundEvents.BREEZE_SHOOT, 0.4F, 0.7F);
            }
            case MIRROR -> {
                if (show.number() != 0) {
                    Raids.send(player, show.number(), at);
                    FlightView.scatter(player, 0.8F, 0.6F);
                    sound(at, SoundEvents.CONDUIT_ACTIVATE, 0.6F, 1.8F);
                    return;
                }
                WAVES.add(new Wave(at.subtract(0, 0.8, 0), glow(player), time, ModConfig.SYNCED.mirrorBurst.get().floatValue(), true));
                for (int i = -1; i <= 1; i++) Sparks.ring(level, at.add(0, i * 0.5, 0), new Vec3(0, 1, 0), 24, glow(player));
                for (int i = 0; i < 50; i++) level.addParticle(new DustParticleOptions(i % 4 == 0 ? glow(player) & 0xFFFFFF : Grains.slate(random.nextFloat()), 1.1F),
                        at.x + random.triangle(0, 1), at.y + random.triangle(0, 1.2), at.z + random.triangle(0, 1), 0, 0, 0);
                sound(at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8F, 0.9F);
                sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 0.5F);
            }
            case CHARGE_FUSION -> {
                acting.fuse = time;
                sound(middle, SoundEvents.BEACON_ACTIVATE, 0.5F, 1.6F);
                sound(middle, SoundEvents.WARDEN_TENDRIL_CLICKS, 0.8F, 0.9F);
            }
            case CROSSFIRE -> {
                int ticks = (int) Math.round(ModConfig.SYNCED.crossfireSeconds.get() * 20);
                if (acting.crossed != time) acting.crossing.clear();
                acting.crossing.add(show.number());
                sound(at, SoundEvents.SLIME_SQUISH, 0.8F, 0.8F);
                if (acting.crossed == time) return; // one sound for all of them
                acting.crossed = time;
                acting.crossEnds = time + ticks;
                sound(middle, SoundEvents.FISHING_BOBBER_THROW, 1F, 0.5F);
                sound(middle, SoundEvents.BEACON_POWER_SELECT, 0.6F, 1.7F);
                sound(middle, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.5F, 1.4F);
                if (self) SceneCamera.kick(1F);
            }
            case CONFLUENCE -> {
                if (show.number() != 0) {
                    acting.confluence = time;
                    acting.confluenceEnds = time + Math.max(0, show.number());
                    if (show.number() < 0) {
                        sound(middle, SoundEvents.BEACON_DEACTIVATE, 0.8F, 0.8F);
                        return;
                    }
                    sound(middle, SoundEvents.WARDEN_SONIC_CHARGE, 1.4F, 0.7F);
                    sound(middle, SoundEvents.BEACON_ACTIVATE, 1F, 0.5F);
                    sound(middle, SoundEvents.CONDUIT_ACTIVATE, 1F, 0.6F);
                    return;
                }
                acting.confluenceEnds = time;
                float range = Fusion.confluenceRange(player);
                for (int i = -1; i <= 1; i++) WAVES.add(new Wave(at.add(0, i * 1.2 - 0.6, 0), i == 0 ? glow(player) : colour(player), time, range, i == 0));
                for (int i = -2; i <= 2; i++) Sparks.ring(level, at.add(0, i * 0.6, 0), new Vec3(0, 1, 0), 24, glow(player));
                burst(level, at, new Vec3(0, 1, 0), ParticleTypes.SCULK_SOUL, 40, 0.35);
                burst(level, at, new Vec3(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 60, 1.2);
                burst(level, at, new Vec3(0, 1, 0), ParticleTypes.EXPLOSION, 3, 0.3);
                sound(at, SoundEvents.WARDEN_SONIC_BOOM, 2F, 0.8F);
                sound(at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 0.7F);
                sound(at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1F, 0.6F);
                if (self) SceneCamera.kick(3.4F);
            }
            case RISE -> {
                Vec3 arm = AbilityDrawing.hand(player, true);
                for (int i = 0; i < 12; i++) level.addParticle(new TrailParticleOption(at.add(random.triangle(0, 0.4), 0.6, random.triangle(0, 0.4)), colour(player), 10 + random.nextInt(8)),
                        arm.x + random.triangle(0, 0.2), arm.y + random.triangle(0, 0.2), arm.z + random.triangle(0, 0.2), 0, 0, 0);
            }
            case OVERHEAT -> {
                acting.lance = acting.leap = acting.blast = acting.fuse = -1;
                Vec3 back = Aim.look(player.yBodyRot, 0F).scale(-1);
                Vec3 right = Aim.look(player.yBodyRot + 90F, 0F);
                for (int i = 0; i < 24; i++) {
                    Vec3 vent = middle.add(0, 0.45, 0).add(back.scale(0.35)).add(right.scale(i % 2 == 0 ? 0.2 : -0.2));
                    level.addParticle(ParticleTypes.CLOUD, vent.x, vent.y, vent.z,
                            back.x * 0.22 + random.triangle(0, 0.06), 0.12 + random.nextFloat() * 0.1, back.z * 0.22 + random.triangle(0, 0.06));
                }
            }
        }
    }

    private static void lance(ClientLevel level, Player player, Acting acting, Vec3 end, boolean charged, boolean met) {
        RandomSource random = level.getRandom();
        SHOTS.add(new Shot(player.getId(), end, charged, met, met ? face(end) : null, time, random.nextInt()));
        acting.fired = time;
        acting.firedCharged = charged;
        Vec3 from = player.getEyePosition(), back = from.subtract(end).normalize();
        sound(from, SoundEvents.LIGHTNING_BOLT_IMPACT, charged ? 0.8F : 0.4F, charged ? 1.2F : 1.9F);
        sound(from, SoundEvents.FIREWORK_ROCKET_BLAST, charged ? 1F : 0.6F, charged ? 0.6F : 1.3F);
        if (charged) sound(from, SoundEvents.TRIDENT_THUNDER.value(), 0.35F, 1.6F);
        if (charged) {
            // It goes through creatures: sparks where it enters each of them, and along the way.
            Vec3 way = end.subtract(from);
            for (LivingEntity through : Aim.line(player, way.normalize(), way.length(), 0.3).met()) {
                if (Aim.hurtable(player, through)) burst(level, Aim.entry(through, from, end, 0.3), back, ParticleTypes.CRIT, 8, 0.5);
            }
            for (double at = 3; at < way.length(); at += 1.5) {
                Vec3 spot = from.add(back.scale(-at));
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, spot.x + random.triangle(0, 0.3), spot.y + random.triangle(0, 0.3), spot.z + random.triangle(0, 0.3),
                        random.triangle(0, 0.2), random.triangle(0, 0.2), random.triangle(0, 0.2));
            }
        }
        if (!met) return;
        sound(end, SoundEvents.FIREWORK_ROCKET_BLAST, 0.5F, 1.7F);
        BlockState state = level.getBlockState(BlockPos.containing(end.subtract(back.scale(0.1))));
        burst(level, end, back, ParticleTypes.ELECTRIC_SPARK, charged ? 16 : 8, charged ? 0.7 : 0.45);
        burst(level, end, back, ParticleTypes.SMALL_FLAME, charged ? 10 : 4, charged ? 0.14 : 0.08);
        burst(level, end, back, ParticleTypes.POOF, charged ? 6 : 2, charged ? 0.12 : 0.06);
        if (state.isAir()) burst(level, end, back, ParticleTypes.CRIT, charged ? 16 : 8, 0.5); // a creature
        else burst(level, end, back, new BlockParticleOption(ParticleTypes.BLOCK, state), charged ? 28 : 12, 3);
    }

    /** Flies back to where the shot came from, more or less. Seen from as far as the shot reaches. */
    private static void burst(ClientLevel level, Vec3 at, Vec3 back, ParticleOptions particle, int count, double speed) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            level.addParticle(particle, true, false, at.x + back.x * 0.1, at.y + back.y * 0.1, at.z + back.z * 0.1,
                    (back.x * 0.6 + random.triangle(0, 1)) * speed, (back.y * 0.6 + random.triangle(0.2, 1)) * speed, (back.z * 0.6 + random.triangle(0, 1)) * speed);
        }
    }

    static void throwRope(Player player, Vec3 grip, int target, @Nullable Direction face, boolean miss) {
        Acting.Rope rope = new Acting.Rope(player.getEyePosition(), grip, target, face, time);
        rope.miss = miss;
        acting(player.getId()).rope = rope;
        Vec3 middle = player.getBoundingBox().getCenter();
        sound(middle, SoundEvents.FISHING_BOBBER_THROW, 0.8F, 0.7F);
        sound(middle, SoundEvents.SLIME_SQUISH, 0.6F, 1.3F);
    }

    private static @Nullable Direction face(Vec3 at) {
        Direction nearest = null;
        double best = 0.05;
        for (Direction direction : Direction.values()) {
            double along = at.get(direction.getAxis()), off = Math.abs(along - Math.round(along));
            BlockPos inside = BlockPos.containing(at.subtract(Vec3.atLowerCornerOf(direction.getUnitVec3i()).scale(0.05)));
            BlockPos outside = BlockPos.containing(at.add(Vec3.atLowerCornerOf(direction.getUnitVec3i()).scale(0.05)));
            ClientLevel level = Minecraft.getInstance().level;
            if (off < best && !level.getBlockState(inside).isAir() && level.getBlockState(outside).isAir()) {
                best = off;
                nearest = direction;
            }
        }
        return nearest;
    }

    // ---- every tick ----

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused()) return;
        time++;
        SHOTS.removeIf(shot -> time - shot.start >= shot.life());
        WAVES.removeIf(wave -> (time - wave.start) * ECHO_SPEED > wave.range + 4);
        BOOMS.removeIf(boom -> time - boom.start >= AbilityDrawing.BOOM_LIFE);
        FIELDS.removeIf(field -> time >= field.ends);
        for (Wave wave : WAVES) spray(level, wave);
        Echolocation.listen(level, minecraft.player);
        CutterBeam.tick(level, minecraft.player);
        ACTING.entrySet().removeIf(entry -> {
            if (!(level.getEntity(entry.getKey()) instanceof Player player)) return true;
            tick(level, player, entry.getValue());
            return false;
        });
    }

    private static void tick(ClientLevel level, Player player, Acting acting) {
        RandomSource random = level.getRandom();
        if (acting.lance >= 0) {
            int age = time - acting.lance;
            // A rising tone, one step every 4 ticks, then a click: loaded.
            if (age % 4 == 0 && age > 0 && age < CHARGE_TICKS) sound(player.position(), SoundEvents.COPPER_BULB_TURN_ON, 0.3F, 0.8F + age * 0.05F);
            if (age == CHARGE_TICKS) {
                sound(player.position(), SoundEvents.CROSSBOW_LOADING_END.value(), 0.8F, 1.5F);
                sound(player.position(), SoundEvents.BEACON_POWER_SELECT, 0.4F, 2F);
            }
            if (age > 4 && random.nextInt(3) == 0) {
                Vec3 at = AbilityDrawing.hand(player, false);
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, random.triangle(0, 0.3), random.triangle(0, 0.3), random.triangle(0, 0.3));
            }
        }
        if (acting.blast >= 0) {
            // Breath drawn in from all around.
            Vec3 chest = Sculk.worn(player) ? AbilityDrawing.hand(player, true) : player.position().add(0, player.getBbHeight() * 0.68, 0).add(Aim.look(player.yBodyRot, 0F).scale(0.35));
            for (int i = 0; i < 2; i++) {
                level.addParticle(new TrailParticleOption(chest, colour(player), 6), chest.x + random.triangle(0, 1.6), chest.y + random.triangle(0, 1.2), chest.z + random.triangle(0, 1.6), 0, 0, 0);
            }
        }
        if (acting.fuse >= 0 || time < acting.confluenceEnds) { // both halves draw in what is around
            boolean all = acting.fuse < 0;
            Vec3 seam = player.position().add(0, player.getBbHeight() * 0.68, 0);
            double far = all ? 5 : 1.4;
            for (int i = all ? 8 : 3; i > 0; i--) {
                level.addParticle(new TrailParticleOption(seam, i % 2 == 0 ? colour(player) : glow(player) & 0xFFFFFF, all ? 12 : 7), seam.x + random.triangle(0, far), seam.y + random.triangle(0, far * 0.7), seam.z + random.triangle(0, far), 0, 0, 0);
            }
            int age = time - (all ? acting.confluence : acting.fuse);
            if (age % 8 == 0) sound(seam, SoundEvents.WARDEN_HEARTBEAT, all ? 1.4F : 0.7F, Math.min(2F, 0.8F + age * 0.02F));
        }
        if (time < acting.crossEnds && (time - acting.crossed) % 7 == 0) sound(player.position(), SoundEvents.REDSTONE_TORCH_BURNOUT, 0.25F, 1.7F);
        if (acting.inLeap) {
            int age = time - acting.leapt;
            if (age > 3 && player.onGround()) {
                acting.inLeap = false;
                double fell = Math.min(1, age / 30.0);
                dust(level, player, 14 + (int) (16 * fell), 0.2F);
                sound(player.position(), SoundEvents.MACE_SMASH_GROUND, 0.25F + 0.2F * (float) fell, 1.3F);
                sound(player.position(), SoundEvents.PISTON_CONTRACT, 0.5F, 0.7F);
                if (player == Minecraft.getInstance().player) SceneCamera.kick(1F + (float) fell);
            } else if (age > LEAP_LIMIT || player.isInWater()) {
                acting.inLeap = false;
            } else if (age < 9) {
                Vec3 back = Aim.look(player.yBodyRot, 0F).scale(-0.1);
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 foot = player.position().add(Aim.look(player.yBodyRot + 90F, 0F).scale(side * 0.13));
                    level.addParticle(ParticleTypes.SMALL_FLAME, foot.x + back.x, foot.y, foot.z + back.z, back.x, -0.15, back.z);
                    level.addParticle(ParticleTypes.SMOKE, foot.x, foot.y, foot.z, back.x, -0.08, back.z);
                }
            }
        }
        if (time < acting.bulwark && time % 5 == 0) Sparks.ring(level, player.position().add(0, 0.3 + random.nextFloat() * 1.3, 0), new Vec3(0, 1, 0), 8, glow(player));
        if (time - acting.burst < SuitAbility.burstTicks()) {
            Vec3 middle = player.getBoundingBox().getCenter();
            Sparks.ring(level, middle, acting.burstDir, 16, glow(player));
            for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.CLOUD, player.getRandomX(0.5), player.getRandomY(), player.getRandomZ(0.5), 0, 0, 0);
        }
        if (time == acting.dustEnds) FlightView.scatter(player, 0.7F, 1.3F);
        if (time - acting.pounced < 6) {
            for (int i = 0; i < 4; i++) {
                level.addParticle(new DustParticleOptions(i == 0 ? colour(player) : 0x0B1B20, 1.3F), player.getRandomX(0.5), player.getRandomY(), player.getRandomZ(0.5), 0, 0, 0);
            }
        }
        acting.climbedBefore = acting.climbed;
        if (acting.cling == 1) {
            acting.climbed += 0.55F;
            if ((int) (acting.climbed / Mth.PI) != (int) (acting.climbedBefore / Mth.PI)) {
                sound(player.position(), SoundEvents.SLIME_SQUISH, 0.25F, 1.6F);
                Vec3 at = player.position().add(Aim.look(player.yBodyRot, 0F).scale(0.35)).add(0, 1.4, 0);
                for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.SCULK_CHARGE_POP, at.x + random.triangle(0, 0.3), at.y, at.z + random.triangle(0, 0.3), 0, 0.01, 0);
            }
        }
        if (acting.rope != null) tick(level, player, acting, acting.rope);
    }

    private static void tick(ClientLevel level, Player player, Acting acting, Acting.Rope rope) {
        if (rope.end >= 0) {
            if (time - rope.end > Acting.Rope.BACK) acting.rope = null;
            return;
        }
        Entity target = rope.target < 0 ? null : level.getEntity(rope.target);
        if (target != null) rope.lastGrip = target.getBoundingBox().getCenter();
        int out = Mth.ceil(rope.length / (float) TENDRIL_SPEED), age = time - rope.start;
        if (age == out && !rope.miss) {
            Vec3 at = rope.lastGrip;
            sound(at, SoundEvents.SLIME_SQUISH, 0.9F, 0.8F);
            sound(at, SoundEvents.LEAD_TIED, 0.7F, 0.8F);
            RandomSource random = level.getRandom();
            for (int i = 0; i < 10; i++) {
                level.addParticle(ParticleTypes.SCULK_CHARGE_POP, at.x, at.y, at.z, random.triangle(0, 0.08), random.triangle(0, 0.08), random.triangle(0, 0.08));
                if (rope.face != null) {
                    BlockState state = level.getBlockState(BlockPos.containing(at.subtract(Vec3.atLowerCornerOf(rope.face.getUnitVec3i()).scale(0.1))));
                    if (!state.isAir()) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, random.triangle(0, 2), random.nextFloat() * 2, random.triangle(0, 2));
                }
            }
        }
        if (age >= out && (rope.miss || rope.target >= 0 && target == null)) rope.end = time;
        if (age > 1200) rope.end = time;
    }

    /** Dust kicked up by the ring of an echo. */
    private static void spray(ClientLevel level, Wave wave) {
        double radius = (time - wave.start) * ECHO_SPEED;
        if (radius > wave.range) return;
        RandomSource random = level.getRandom();
        for (int i = 0; i < 5; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            level.addParticle(wave.tech ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SCULK_CHARGE_POP, wave.centre.x + Mth.cos(angle) * radius, wave.centre.y + random.nextFloat() * 1.2,
                    wave.centre.z + Mth.sin(angle) * radius, 0, 0.02, 0);
        }
    }

    /** A ring of whatever the player stands on. */
    private static void dust(ClientLevel level, Player player, int count, float speed) {
        BlockState ground = level.getBlockState(player.getOnPos());
        ParticleOptions particle = ground.isAir() ? null : new BlockParticleOption(ParticleTypes.BLOCK, ground);
        for (int i = 0; i < count; i++) {
            float angle = Mth.TWO_PI * i / count;
            double x = Mth.cos(angle), z = Mth.sin(angle);
            level.addParticle(ParticleTypes.POOF, player.getX() + x * 0.4, player.getY() + 0.1, player.getZ() + z * 0.4, x * speed, 0.02, z * speed);
            if (particle != null) level.addParticle(particle, player.getX() + x * 0.5, player.getY() + 0.1, player.getZ() + z * 0.5, x * speed * 20, 3, z * speed * 20);
        }
    }

    static void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    private AbilityEffects() {}
}
