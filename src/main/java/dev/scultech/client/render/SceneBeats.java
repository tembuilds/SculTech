package dev.scultech.client.render;

import dev.scultech.client.render.rivet.GantrySpace;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.Sparks;
import dev.scultech.form.Beat;
import dev.scultech.form.BodyPart;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Plays the sounds, particles and camera kicks of every running scene, on each client by itself. */
public final class SceneBeats {
    private record Seen(Scene scene, float frame) {}

    private static final Map<UUID, Seen> LAST = new HashMap<>();

    private SceneBeats() {}

    public static void clear() {
        LAST.clear();
    }

    /** Client tick, every visible player. */
    public static void tick(ClientLevel level, Player player) {
        Scene scene = ModAttachments.form(player).scene().orElse(null);
        if (scene == null) {
            LAST.remove(player.getUUID());
            return;
        }
        long time = level.getGameTime();
        float now = scene.frame(time, 0F);
        Seen seen = LAST.get(player.getUUID());
        // A slow server sets the clock back every second; what was played stays played.
        if (seen != null && seen.scene.equals(scene)) now = scene.rate() < 0F ? Math.min(now, seen.frame) : Math.max(now, seen.frame);
        LAST.put(player.getUUID(), new Seen(scene, now));
        // Someone who arrives halfway hears what follows, not everything that came before.
        boolean known = seen != null && seen.scene.type() == scene.type() && seen.scene.seed() == scene.seed();
        float last = known ? seen.frame : now < 3F ? -1F : now;
        if (scene.rate() < 0F) {
            for (Beat beat : scene.type().beats()) {
                if (beat.tick() < last && beat.tick() >= now) play(level, player, scene, beat, 0.85F, 0.6F);
            }
        } else {
            for (Beat beat : scene.type().beats()) {
                if (beat.tick() > last && beat.tick() <= now) play(level, player, scene, beat, 1F, 1F);
            }
        }
    }

    private static void play(ClientLevel level, Player player, Scene scene, Beat beat, float pitch, float volume) {
        Vec3 at = place(player, beat.part());
        Vector3f[] contact = beat.part() == null ? null : RivetMotion.contact(scene.type(), beat.tick());
        if (contact != null) at = GantrySpace.toWorld(scene.anchor(), scene.yaw(), contact[0]);
        if (beat.sound() != null) {
            SoundEvent sound = BuiltInRegistries.SOUND_EVENT.getOptional(beat.sound()).orElse(null);
            if (sound != null) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, beat.volume() * volume, beat.pitch() * pitch, false);
        }
        if (ParticleTypes.ELECTRIC_SPARK.equals(particle(beat)) && scene.type().suit() == FormType.STARLING) {
            Vec3 middle = player.position().add(0, at.y - player.getY(), 0);
            Sparks.ring(level, at, beat.part() == BodyPart.HEAD || at.distanceToSqr(middle) < 0.01 ? new Vec3(0, 1, 0) : at.subtract(middle).normalize(), beat.count() * 2,
                    ModAttachments.form(player).colours().glow());
        } else if (ParticleTypes.ELECTRIC_SPARK.equals(particle(beat))) {
            Vec3 away = contact == null ? new Vec3(0, 0.05, 0) : GantrySpace.toWorld(Vec3.ZERO, scene.yaw(), contact[1]).subtract(GantrySpace.toWorld(Vec3.ZERO, scene.yaw(), new Vector3f()));
            Sparks.burst(level, at, away.normalize().scale(0.07), beat.count() * 2);
            if (beat.count() >= 20) { // the big clap also hits from behind
                Sparks.burst(level, place(player, BodyPart.BACK), away.normalize().scale(-0.07), beat.count());
            }
        } else if (particle(beat) instanceof ParticleOptions particle) {
            RandomSource random = player.getRandom();
            for (int i = 0; i < beat.count(); i++) {
                level.addParticle(particle, at.x + random.nextGaussian() * 0.18, at.y + random.nextGaussian() * 0.15, at.z + random.nextGaussian() * 0.18,
                        random.nextGaussian() * 0.06, random.nextDouble() * 0.06, random.nextGaussian() * 0.06);
            }
        }
        if (beat.kick() > 0F && player == Minecraft.getInstance().player) SceneCamera.kick(beat.kick());
    }

    private static @Nullable Object particle(Beat beat) {
        return beat.particle() == null ? null : BuiltInRegistries.PARTICLE_TYPE.getValue(beat.particle());
    }

    /** Roughly where a body part is, for everything without a plate. */
    private static Vec3 place(Player player, @Nullable BodyPart part) {
        if (part == null) return player.position().add(0, 0.1, 0);
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 front = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 feet = player.position();
        return switch (part) {
            case HEAD -> feet.add(0, 1.65, 0).add(front.scale(0.3));
            case CHEST -> feet.add(0, 1.2, 0).add(front.scale(0.25));
            case BACK -> feet.add(0, 1.2, 0).add(front.scale(-0.25));
            case PELVIS -> feet.add(0, 0.8, 0).add(front.scale(0.2));
            case LEFT_ARM -> feet.add(0, 1.15, 0).add(left.scale(0.55));
            case RIGHT_ARM -> feet.add(0, 1.15, 0).add(left.scale(-0.55));
            case LEFT_LEG -> feet.add(0, 0.35, 0).add(left.scale(0.15));
            case RIGHT_LEG -> feet.add(0, 0.35, 0).add(left.scale(-0.15));
        };
    }
}
