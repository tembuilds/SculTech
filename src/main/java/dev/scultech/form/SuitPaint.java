package dev.scultech.form;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The colours of a suit, opaque. 0 = as it was built.
 *
 * @param primary   the plates. On the item it is the component dyed_color, as it was when a suit had one colour only
 * @param secondary copper plates and trim. 0: the big copper plates follow the primary colour, the trim stays copper
 * @param glow      the lamps
 */
public record SuitPaint(int primary, int secondary, int glow) {
    public enum Channel { PRIMARY, SECONDARY, GLOW }

    /** What of it is not in dyed_color: the component suit_colours. */
    public record Accents(int secondary, int glow) {
        public static final com.mojang.serialization.Codec<Accents> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                com.mojang.serialization.Codec.INT.optionalFieldOf("secondary", 0).forGetter(Accents::secondary),
                com.mojang.serialization.Codec.INT.optionalFieldOf("glow", 0).forGetter(Accents::glow)).apply(i, Accents::new));
        public static final StreamCodec<ByteBuf, Accents> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.INT, Accents::secondary, ByteBufCodecs.INT, Accents::glow, Accents::new);
        public static final Accents NONE = new Accents(0, 0);
    }

    public static final SuitPaint NONE = new SuitPaint(0, 0, 0);

    public static final StreamCodec<ByteBuf, SuitPaint> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.INT, SuitPaint::primary, ByteBufCodecs.INT, SuitPaint::secondary,
            ByteBufCodecs.INT, SuitPaint::glow, SuitPaint::new);

    public int get(Channel channel) {
        return switch (channel) {
            case PRIMARY -> primary;
            case SECONDARY -> secondary;
            case GLOW -> glow;
        };
    }

    public SuitPaint with(Channel channel, int colour) {
        return switch (channel) {
            case PRIMARY -> new SuitPaint(colour, secondary, glow);
            case SECONDARY -> new SuitPaint(primary, colour, glow);
            case GLOW -> new SuitPaint(primary, secondary, colour);
        };
    }
}
