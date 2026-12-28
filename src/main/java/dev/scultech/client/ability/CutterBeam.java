package dev.scultech.client.ability;

import dev.scultech.ModConfig;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.Aim;
import dev.scultech.ability.Cutter;
import dev.scultech.SculTech;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.client.flight.FlightView;
import dev.scultech.form.FlightMode;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;

/** The laser of the STARLING and the stream of dust of the SILT: the own key, and what is seen and heard of everybody's. Drawn by {@link CutterDrawing} and {@link dev.scultech.client.render.silt.DustStream}. */
public final class CutterBeam {
    /** The key is down and nothing has ended it since. */
    private static boolean on;
    /** Ticks since the server last said it is on. */
    private static int asked;

    private CutterBeam() {}

    /** Is this player's laser seen? The own one at once, without waiting for the server. */
    public static boolean on(Player player) {
        return player == Minecraft.getInstance().player ? on : ModAttachments.form(player).cutting();
    }

    // ---- the key ----

    /** False: not now. */
    static boolean press(LocalPlayer player) {
        if (!usable(player)) return false;
        on = true;
        asked = 0;
        send(player, true);
        return true;
    }

    static void release(LocalPlayer player) {
        if (on) send(player, false);
        on = false;
    }

    static void reset() {
        on = false;
    }

    private static boolean usable(LocalPlayer player) {
        return Cutter.usable(player) && FlightControl.mode(player) != FlightMode.BOOST;
    }

    private static void send(LocalPlayer player, boolean down) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new Use(Wish.CUT, player.getYRot(), player.getXRot(), down ? 1 : 0));
    }

    // ---- every tick ----

    static void tick(ClientLevel level, LocalPlayer self) {
        if (on) {
            // Never off without telling the server: its last word may still be about the press before this one, and its laser would burn on.
            if (ModAttachments.form(self).cutting()) asked = 0;
            if (!usable(self) || ++asked > 40) release(self); // and the key has to be pressed again
        }
        for (Player player : level.players()) {
            Acting acting = AbilityEffects.ACTING.get(player.getId());
            boolean seen = on(player);
            if (seen || acting != null && acting.cut >= 0) tick(level, player, AbilityEffects.acting(player.getId()), seen);
        }
    }

    private static void tick(ClientLevel level, Player player, Acting acting, boolean seen) {
        Vec3 middle = player.getBoundingBox().getCenter();
        boolean dust = Cutter.dust(player);
        if (!seen) {
            acting.cut = -1;
            acting.cutTarget = null;
            if (dust) {
                FlightView.scatter(player, 0.25F, 0.7F);
                return;
            }
            AbilityEffects.sound(middle, SoundEvents.BEACON_DEACTIVATE, 0.35F, 2F);
            AbilityEffects.sound(middle, SoundEvents.COPPER_BULB_TURN_OFF, 0.6F, 1.6F);
            return;
        }
        if (acting.cut < 0) {
            acting.cut = AbilityEffects.time;
            acting.cutTarget = null;
            if (dust) {
                FlightView.scatter(player, 0.55F, 1.35F);
                AbilityEffects.sound(middle, SoundEvents.BREEZE_SHOOT, 0.35F, 1.5F);
            } else {
                AbilityEffects.sound(middle, SoundEvents.BEACON_ACTIVATE, 0.4F, 2F);
                AbilityEffects.sound(middle, SoundEvents.COPPER_BULB_TURN_ON, 0.7F, 1.8F);
                AbilityEffects.sound(middle, SoundEvents.FIREWORK_ROCKET_BLAST, 0.4F, 1.9F);
            }
        }
        int age = AbilityEffects.time - acting.cut;
        // Whom it burns is looked for once a tick, where exactly it ends in every frame.
        LivingEntity target = Cutter.aim(player, player.getViewYRot(1F), player.getViewXRot(1F)).target();
        if (target != acting.cutTarget) {
            acting.cutTarget = target;
            acting.cutSince = AbilityEffects.time;
        }
        if (age % 10 == 0 && (acting.hum == null || !Minecraft.getInstance().getSoundManager().isActive(acting.hum))) {
            Minecraft.getInstance().getSoundManager().play(acting.hum = new Hum(player, acting));
        }
        End end = end(player, acting, 1F);
        if (end.solid) hiss(level, player, end, age, dust);
    }

    /** 0..1: how far its damage has risen on the same target. */
    static float warm(Acting acting, float now) {
        double ticks = 20 * ModConfig.SYNCED.cutterWarmUp.get();
        return acting.cutTarget == null ? 0F : ticks <= 0 ? 1F : (float) Math.clamp((now - acting.cutSince) / ticks, 0, 1);
    }

    private static void hiss(ClientLevel level, Player player, End end, int age, boolean dust) {
        RandomSource random = level.getRandom();
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        Vec3 out = end.face == null ? player.getEyePosition().subtract(end.at).normalize() : Vec3.atLowerCornerOf(end.face.getUnitVec3i()), at = end.at.add(out.scale(0.06));
        if (!dust && age % (calm ? 6 : 2) == 0) spray(level, ParticleTypes.ELECTRIC_SPARK, at, out, 0.35);
        if (!dust && age % 5 == 0) level.addParticle(ParticleTypes.SMOKE, true, false, at.x, at.y, at.z, out.x * 0.03, 0.03, out.z * 0.03);
        if (end.face != null && age % (calm ? 4 : 2) == 0) {
            BlockState state = level.getBlockState(BlockPos.containing(end.at.subtract(out.scale(0.1))));
            if (!state.isAir()) spray(level, new BlockParticleOption(ParticleTypes.BLOCK, state), at, out, 2.5);
        }
        if (dust && age % 4 == 0) AbilityEffects.sound(end.at, SoundEvents.BRUSH_SAND, 0.35F, 1.3F + random.nextFloat() * 0.5F);
        if (!dust && age % 7 == 0) AbilityEffects.sound(end.at, SoundEvents.REDSTONE_TORCH_BURNOUT, 0.18F, 1.6F + random.nextFloat() * 0.4F);
    }

    private static void spray(ClientLevel level, ParticleOptions particle, Vec3 at, Vec3 out, double speed) {
        RandomSource random = level.getRandom();
        level.addParticle(particle, true, false, at.x, at.y, at.z, (out.x + random.triangle(0, 0.8)) * speed, (out.y + random.triangle(0.2, 0.8)) * speed, (out.z + random.triangle(0, 0.8)) * speed);
    }

    // ---- where it ends ----

    /** @param face of the block it hits, null for a creature or open air */
    record End(Vec3 at, boolean solid, @Nullable Direction face) {}

    /** The line of Cutter.aim, but from where the player is drawn in this frame, or the spot would tremble on the wall while they fly past. */
    static End end(Player player, Acting acting, float partial) {
        Vec3 from = player.getEyePosition(partial), to = from.add(player.getViewVector(partial).scale(Cutter.range(player)));
        LivingEntity target = acting.cutTarget;
        if (target != null && target.isAlive()) {
            AABB box = target.getBoundingBox().move(target.getPosition(partial).subtract(target.position()));
            Vec3 entry = box.contains(from) ? null : box.clip(from, to).or(() -> box.inflate(0.3).clip(from, to)).orElse(null);
            if (entry != null) return new End(entry, true, null);
        }
        BlockHitResult block = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return block.getType() == HitResult.Type.MISS ? new End(to, false, null) : new End(block.getLocation(), true, block.getDirection());
    }

    /** Stays with the player, and climbs an octave while the damage rises. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private final Player player;
        private final Acting acting;

        private final boolean dust;

        Hum(Player player, Acting acting) {
            super(Cutter.dust(player) ? SoundEvent.createVariableRangeEvent(SculTech.id("silt.swarm")) : SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.acting = acting;
            dust = Cutter.dust(player);
            looping = true;
            volume = dust ? 0.4F : 0.9F;
            pitch = 1F;
            tick();
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return dust ? CompletableFuture.completedFuture(FlightView.swarm()) : super.getStream(buffers, sound, looping);
        }

        @Override
        public void tick() {
            if (player.isRemoved() || acting.cut < 0) {
                stop();
                return;
            }
            float wanted = 1F + warm(acting, AbilityEffects.time);
            pitch += Math.clamp(wanted - pitch, -0.15F, 0.05F);
            x = player.getX();
            y = player.getY() + 1;
            z = player.getZ();
        }
    }
}
