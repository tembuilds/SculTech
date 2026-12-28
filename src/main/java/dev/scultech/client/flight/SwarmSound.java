package dev.scultech.client.flight;

import dev.scultech.SculTech;
import dev.scultech.client.flight.FlightSynth.Voice;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** The rustle of the swarm while a SILT comes out or goes back in, for everybody near. The single notes over it belong to the {@link SceneType}. */
final class SwarmSound {
    /** When the scene began that was heard last. */
    private static final Map<Integer, Long> HEARD = new HashMap<>();

    static void tick(ClientLevel level) {
        for (Player player : level.players()) {
            Scene scene = ModAttachments.form(player).scene().orElse(null);
            if (scene == null || scene.type() != SceneType.SILT_DEPLOY && scene.type() != SceneType.SILT_RETRACT) continue;
            Long before = HEARD.put(player.getId(), scene.start());
            // Turned around it goes back in, whatever it was. Not for somebody who comes into view in the middle of it.
            boolean out = scene.type() == SceneType.SILT_DEPLOY == scene.rate() > 0F;
            if (before != null && before == scene.start() || level.getGameTime() - scene.start() > 6 || scene.rate() == 0F) continue;
            Minecraft.getInstance().getSoundManager().play(new Rustle(player, scene.start(), out ? Voice.RUSTLE : Voice.HUSH, Math.abs(scene.rate())));
        }
        HEARD.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    static void clear() {
        HEARD.clear();
    }

    /** Stays with the player, and fades if the scene ends early. */
    private static final class Rustle extends AbstractTickableSoundInstance {
        private final Player player;
        private final long scene;
        private final Voice voice;

        /** @param rate of the scene: twice as fast with a Reflex Beacon */
        Rustle(Player player, long scene, Voice voice, float rate) {
            super(SoundEvent.createVariableRangeEvent(SculTech.id(voice == Voice.RUSTLE ? "silt.rustle" : "silt.hush")), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.scene = scene;
            this.voice = voice;
            volume = player == Minecraft.getInstance().player ? 0.55F : 0.4F;
            pitch = Math.clamp(rate, 1F, 2F);
            follow();
        }

        private void follow() {
            x = player.getX();
            y = player.getY() + 1;
            z = player.getZ();
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return CompletableFuture.completedFuture(new FlightSynth(voice));
        }

        @Override
        public void tick() {
            follow();
            boolean goesOn = ModAttachments.form(player).scene().filter(now -> now.start() == scene).isPresent();
            if (player.isRemoved()) stop();
            if (!goesOn) volume *= 0.7F;
            if (volume < 0.01F) stop();
        }
    }

    private SwarmSound() {}
}
