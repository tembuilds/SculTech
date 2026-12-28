package dev.scultech.cradle;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** What {@link Extraction} and its screen tell each other. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class ExtractionPayloads {
    /** To one player: this is what it takes. Opens the screen with the warning. */
    public record Offer(int roots, int misses) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(SculTech.id("extraction_offer"));
        public static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Offer::roots, ByteBufCodecs.VAR_INT, Offer::misses, Offer::new);

        @Override public Type<Offer> type() { return TYPE; }
    }

    /**
     * To one player: the next root. Angles are in degrees, clockwise from the top.
     *
     * @param cut   roots that are cut already
     * @param start where the pulse stands
     * @param speed degrees per ms, negative against the clock
     * @param lead  ms until the pulse starts
     * @param limit ms it runs
     */
    public record Round(int number, int roots, int cut, int misses, int allowed, float start, float speed, float light, float width, int lead, int limit) implements CustomPacketPayload {
        public static final Type<Round> TYPE = new Type<>(SculTech.id("extraction_round"));
        public static final StreamCodec<ByteBuf, Round> CODEC = StreamCodec.ofMember(Round::write, Round::read);

        private void write(ByteBuf to) {
            for (int number : new int[] {number, roots, cut, misses, allowed, lead, limit}) ByteBufCodecs.VAR_INT.encode(to, number);
            for (float number : new float[] {start, speed, light, width}) to.writeFloat(number);
        }

        private static Round read(ByteBuf from) {
            int[] whole = new int[7];
            for (int i = 0; i < whole.length; i++) whole[i] = ByteBufCodecs.VAR_INT.decode(from);
            return new Round(whole[0], whole[1], whole[2], whole[3], whole[4], from.readFloat(), from.readFloat(), from.readFloat(), from.readFloat(), whole[5], whole[6]);
        }

        /** @param at ms since the pulse started */
        public float angle(float at) {
            return start + speed * Math.clamp(at, 0F, limit);
        }

        public boolean hits(float at) {
            return Math.abs(Mth.wrapDegrees(angle(at) - light)) <= width / 2F;
        }

        @Override public Type<Round> type() { return TYPE; }
    }

    /** OVER: it ended without a result, and the spawner is as it was. */
    public enum Outcome { WON, LOST, OVER }

    public record End(Outcome outcome) implements CustomPacketPayload {
        public static final Type<End> TYPE = new Type<>(SculTech.id("extraction_end"));
        public static final StreamCodec<ByteBuf, End> CODEC = ByteBufCodecs.idMapper(i -> Outcome.values()[Math.floorMod(i, Outcome.values().length)], Outcome::ordinal).map(End::new, End::outcome);

        @Override public Type<End> type() { return TYPE; }
    }

    /** To the server. {@link #BEGIN} and {@link #LEAVE} instead of the number of a round. */
    public record Cut(int round, int at) implements CustomPacketPayload {
        public static final int BEGIN = -1, LEAVE = -2;
        public static final Type<Cut> TYPE = new Type<>(SculTech.id("extraction_cut"));
        public static final StreamCodec<ByteBuf, Cut> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Cut::round, ByteBufCodecs.VAR_INT, Cut::at, Cut::new);

        @Override public Type<Cut> type() { return TYPE; }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Offer.TYPE, Offer.CODEC); // handlers: client.cradle.ExtractionScreen
        registrar.playToClient(Round.TYPE, Round.CODEC);
        registrar.playToClient(End.TYPE, End.CODEC);
        registrar.playToServer(Cut.TYPE, Cut.CODEC, (cut, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            switch (cut.round) {
                case Cut.BEGIN -> Extraction.begin(player, Util.getMillis());
                case Cut.LEAVE -> Extraction.leave(player);
                default -> Extraction.cut(player, cut.round, cut.at, Util.getMillis());
            }
        });
    }

    private ExtractionPayloads() {}
}
