package dev.scultech.client.flight;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.client.flight.FlightSynth.Voice;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** How flying feels: the view leans into curves and widens with a boost, and everybody hears thrusters and wind. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class FlightView {
    private static final float MOST = 8F;

    private static float roll, rollBefore, pace;

    /** What a flying player was last seen doing. */
    private static final class Heard {
        FlightMode mode;
        /** Blocks per tick, smoothed. */
        float speed;
        Drone thrusters, wind;
    }

    private static final Map<Integer, Heard> HEARD = new HashMap<>();

    private FlightView() {}

    /** Blocks per second of the own player, smoothed, for the display. */
    public static float pace() {
        return pace * 20F;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer self = minecraft.player;
        if (level == null || self == null || minecraft.isPaused()) return;
        pace += (moved(self) - pace) * 0.4F;
        rollBefore = roll;
        float share = !ModConfig.CLIENT.flightRoll.get() ? 0F : 0.4F + 0.6F * Math.min(1F, ModConfig.CLIENT.shake.get().floatValue());
        // The wide curve of a boost is as steep as the narrow one of slower flight.
        double steep = FlightControl.turn() * (FlightControl.mode(self) == FlightMode.BOOST ? 2 : 1.2);
        roll += ((float) Math.clamp(steep, -MOST, MOST) * share - roll) * 0.2F;
        if (Math.abs(roll) < 0.02F) roll = 0F;
        for (Player player : level.players()) listen(minecraft, player, player == self);
        SwarmSound.tick(level);
        HEARD.entrySet().removeIf(entry -> entry.getValue().mode == FlightMode.NONE || !(level.getEntity(entry.getKey()) instanceof Player));
    }

    private static float moved(Player player) {
        double way = Math.sqrt(Mth.lengthSquared(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo));
        return way > 8 ? 0F : (float) way;
    }

    @SubscribeEvent
    static void lean(ViewportEvent.ComputeCameraAngles event) {
        if (roll == 0F && rollBefore == 0F || event.getCamera().entity() != Minecraft.getInstance().player || event.getCamera().isDetached()) return;
        event.setRoll(event.getRoll() + Mth.lerp((float) event.getPartialTick(), rollBefore, roll));
    }

    /** The camera itself goes there smoothly. */
    @SubscribeEvent
    static void widen(ComputeFovModifierEvent event) {
        if (event.getPlayer() == Minecraft.getInstance().player && FlightControl.mode(event.getPlayer()) == FlightMode.BOOST) {
            event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(event.getFovScale(), 1F, 1.12F));
        }
    }

    private static void listen(Minecraft minecraft, Player player, boolean own) {
        FlightMode mode = FlightControl.mode(player);
        Heard heard = HEARD.get(player.getId());
        if (heard == null) {
            if (mode == FlightMode.NONE) return;
            HEARD.put(player.getId(), heard = new Heard());
            heard.mode = FlightMode.NONE;
        }
        float loud = own ? 1F : 0.6F;
        boolean silt = ModAttachments.form(player).wears(FormType.SILT);
        float deep = silt ? 0.75F : 1F;
        if (mode != heard.mode) {
            if (mode == FlightMode.BOOST) {
                minecraft.getSoundManager().play(new Once(player, Voice.BOOST, 0.3F * loud, deep));
                if (silt) minecraft.getSoundManager().play(new Once(player, Voice.SCATTER, 0.5F * loud, 0.9F));
            } else if (mode.flying() && !heard.mode.flying()) {
                minecraft.getSoundManager().play(new Once(player, Voice.START, 0.25F * loud, deep));
                if (silt) minecraft.getSoundManager().play(new Once(player, Voice.SCATTER, 0.35F * loud, 1.1F));
            } else if (mode == FlightMode.SINK) {
                minecraft.getSoundManager().play(new Once(player, Voice.STOP, 0.35F * loud, deep));
            } else if (mode == FlightMode.NONE && player.onGround()) {
                float hard = Math.min(1F, heard.speed);
                minecraft.getSoundManager().play(new Once(player, Voice.STOP, 0.2F * loud, deep));
                if (hard > 0.6F) sound(player, SoundEvents.MACE_SMASH_GROUND, 0.2F * loud, 1.2F);
                if (own) SceneCamera.kick(0.4F + 1.4F * hard);
            }
            heard.mode = mode;
        }
        heard.speed += (moved(player) - heard.speed) * 0.3F;
        // Asked again and again, because the game forgets a loop that had no free channel or was out of earshot.
        if (mode.flying() && player.tickCount % 10 == 0) {
            if (heard.thrusters == null || !minecraft.getSoundManager().isActive(heard.thrusters)) minecraft.getSoundManager().play(heard.thrusters = new Drone(player, heard, silt ? Voice.SWARM : Voice.HUM, loud));
            if (heard.wind == null || !minecraft.getSoundManager().isActive(heard.wind)) minecraft.getSoundManager().play(heard.wind = new Drone(player, heard, Voice.AIR, loud));
        }
    }

    /** The rustle of the swarm, without an end. */
    public static AudioStream swarm() {
        return new FlightSynth(Voice.SWARM);
    }

    /** A part of the swarm leaves its wearer at once. */
    public static void scatter(Player player, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new Once(player, Voice.SCATTER, volume, pitch));
    }

    private static void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    /** The event has a sound of the game as a stand-in, but what is heard comes out of {@link FlightSynth}. */
    private static SoundEvent event(Player player, Voice voice) {
        return SoundEvent.createVariableRangeEvent(SculTech.id((swarms(voice) || ModAttachments.form(player).wears(FormType.SILT) ? "silt." : "flight.") + voice.name().toLowerCase(Locale.ROOT)));
    }

    /** Only a SILT has these. */
    private static boolean swarms(Voice voice) {
        return voice == Voice.SCATTER || voice == Voice.SWARM;
    }

    /** From where the player is now. */
    private static final class Once extends SimpleSoundInstance {
        private final Voice voice;

        Once(Player player, Voice voice, float volume, float pitch) {
            super(event(player, voice), SoundSource.PLAYERS, volume, pitch, SoundInstance.createUnseededRandom(), player.getX(), player.getY(), player.getZ());
            this.voice = voice;
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return CompletableFuture.completedFuture(new FlightSynth(voice));
        }
    }

    /** A loop that stays with the player and fades in and out. */
    private static final class Drone extends AbstractTickableSoundInstance {
        private final Player player;
        private final Heard heard;
        private final Voice voice;
        private final float loud;

        Drone(Player player, Heard heard, Voice voice, float loud) {
            super(event(player, voice), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.heard = heard;
            this.voice = voice;
            this.loud = loud;
            looping = true;
            volume = 0F;
            tick();
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return CompletableFuture.completedFuture(new FlightSynth(voice));
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            boolean on = heard.mode.flying() && !player.isRemoved();
            float wanted = !on ? 0F : voice == Voice.AIR ? Math.min(0.22F, heard.speed * heard.speed * 0.08F) : heard.mode == FlightMode.BOOST ? 0.22F : 0.09F + 0.06F * Math.min(1F, heard.speed);
            volume += (wanted * loud - volume) * 0.12F;
            if (!on && volume < 0.003F) {
                stop();
                return;
            }
            pitch = voice == Voice.AIR ? 0.8F + 0.2F * heard.speed : 0.9F + 0.2F * Math.min(2.5F, heard.speed);
            x = player.getX();
            y = player.getY();
            z = player.getZ();
        }
    }

    @SubscribeEvent
    static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        HEARD.clear();
        SwarmSound.clear();
        roll = rollBefore = pace = 0F;
    }
}
