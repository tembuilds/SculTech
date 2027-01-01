package dev.scultech.ability;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SculTech.MODID)
public final class AbilityPayloads {
    /** What the player wants. CHARGE_: a key went down. LANCE, LEAP: it came up, number = ticks held. TENDRIL: number = id of the creature they saw it hit, or -1. CLING: number = 0 off, 1 climbing, 2 holding. GRIP: the same for the tentacles. GRAB: number = id of the creature they saw. WIND_UP: 1 a throw is drawn back, 0 not. THROW: number = ticks held. SPECIAL: sneak and strike. BLAST: fully charged. CUT, BOOST: number = 1 key down, 0 up. LAUNCH: off the ground, or out of a fall. SHIELD: number = 1 up, 0 down. CARD: what the ability card unlocks, or the early end of a Dust Form. CHARGE_FUSION: both keys are down. CROSSFIRE, CONFLUENCE: they were tapped, or held long enough. */
    public enum Wish { CHARGE_LANCE, CHARGE_LEAP, CANCEL, LANCE, LEAP, STRIKE, TENDRIL, RELEASE, ECHO, CLING, SPECIAL, CHARGE_BLAST, BLAST, CUT, LAUNCH, BOOST, SHIELD, CARD, GRAB, WIND_UP, THROW, GRIP, CHARGE_FUSION, CROSSFIRE, CONFLUENCE;
        private static final Wish[] ALL = values();
        static final StreamCodec<ByteBuf, Wish> CODEC = ByteBufCodecs.idMapper(i -> ALL[Math.floorMod(i, ALL.length)], Wish::ordinal);
    }

    /** The look comes along, because the last one the server knows can be a tick old. */
    public record Use(Wish wish, float yaw, float pitch, int number) implements CustomPacketPayload {
        public static final Type<Use> TYPE = new Type<>(SculTech.id("use_ability"));
        public static final StreamCodec<ByteBuf, Use> CODEC = StreamCodec.composite(
                Wish.CODEC, Use::wish, ByteBufCodecs.FLOAT, Use::yaw, ByteBufCodecs.FLOAT, Use::pitch, ByteBufCodecs.VAR_INT, Use::number, Use::new);

        @Override public Type<Use> type() { return TYPE; }
    }

    /**
     * What others see and hear. The player who did it shows it by themselves without waiting, and is only told what they cannot know.
     * at / number: LANCE end point / {@link Show#CHARGED} and {@link Show#MET}. LASH at.x = yaw, at.y = pitch. POUNCE direction. HIT where a strike landed / 1 from behind.
     * TENDRIL end point / creature or -1. CLING number as in {@link Wish}.
     * BLAST end point / {@link Show#MET}. RESONATE the next one it jumped to / id of the one before. CALL, BURST where / 1 for the Behemoth. SHRIKE where / id of the creature.
     * SWARM where / id of the creature, once for each. SHIELD where it was hit / 1 it broke. REBUILT where.
     * SLAM where / its range, and {@link Show#HARD} out of the air. SONIC direction / ticks. BULWARK, DUST ticks, 0 = over. STASIS middle / ticks, 0 = over. MIRROR where / id of the copy, 0 = it bursts.
     * JAB end point / creature or -1. POUND where / 0 a ground slam begins, 1 something that was slammed or thrown lands, 2 a ground slam lands. HOLD x = ticks left, y = of how many, z = 0 left or 1 right / creature. LET_GO, THROW where / creature.
     * SMASH where it goes / how many creatures. GRIP number as in {@link Wish}.
     * CROSSFIRE where / id of the creature, once for each. CONFLUENCE where / ticks until the burst, 0 = now, -1 = it ended without one. RISE where / 1 for what rises by a Confluence.
     */
    public enum Kind { CHARGE_LANCE, CHARGE_LEAP, CHARGE_END, LANCE, LEAP, LASH, POUNCE, HIT, TENDRIL, TENDRIL_END, ECHO, CLING, FEAST, OVERHEAT, SHADE, CHARGE_BLAST, BLAST, RESONATE, HUSH, CALL, BLOOM, BURST, SHRIKE, SWARM, SHIELD, REBUILT, SLAM, BULWARK, SONIC, STASIS, DUST, MIRROR,
        JAB, POUND, HOLD, LET_GO, THROW, SMASH, GRIP, CHARGE_FUSION, CROSSFIRE, CONFLUENCE, RISE;
        private static final Kind[] ALL = values();
        static final StreamCodec<ByteBuf, Kind> CODEC = ByteBufCodecs.idMapper(i -> ALL[Math.floorMod(i, ALL.length)], Kind::ordinal);
    }

    public record Show(int player, Kind kind, Vec3 at, int number) implements CustomPacketPayload {
        /** Bits of a LANCE or BLAST. MET: it ends at something, not in open air. */
        public static final int CHARGED = 1, MET = 2;
        /** Bit of a SLAM, above any range. */
        public static final int HARD = 256;

        public static int shot(boolean charged, boolean met) {
            return (charged ? CHARGED : 0) | (met ? MET : 0);
        }

        public static final Type<Show> TYPE = new Type<>(SculTech.id("show_ability"));
        public static final StreamCodec<ByteBuf, Show> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Show::player, Kind.CODEC, Show::kind, Vec3.STREAM_CODEC, Show::at, ByteBufCodecs.VAR_INT, Show::number, Show::new);

        @Override public Type<Show> type() { return TYPE; }
    }

    /** To one player: these are alive and near. */
    public record Reveal(List<Integer> entities) implements CustomPacketPayload {
        public static final int MOST = 256;
        public static final Type<Reveal> TYPE = new Type<>(SculTech.id("reveal"));
        public static final StreamCodec<ByteBuf, Reveal> CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MOST)).map(Reveal::new, Reveal::entities);

        @Override public Type<Reveal> type() { return TYPE; }
    }

    /** To one player: here is ore. */
    public record Scan(List<BlockPos> ores) implements CustomPacketPayload {
        public static final int MOST = 512;
        public static final Type<Scan> TYPE = new Type<>(SculTech.id("scan"));
        public static final StreamCodec<ByteBuf, Scan> CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)).map(Scan::new, Scan::ores);

        @Override public Type<Scan> type() { return TYPE; }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Use.TYPE, Use.CODEC, (use, context) -> {
            if (context.player() instanceof ServerPlayer player) AbilityServer.use(player, use);
        });
        registrar.playToClient(Show.TYPE, Show.CODEC); // handlers: client.ability.AbilityEffects
        registrar.playToClient(Reveal.TYPE, Reveal.CODEC);
        registrar.playToClient(Scan.TYPE, Scan.CODEC);
    }

    private AbilityPayloads() {}
}
