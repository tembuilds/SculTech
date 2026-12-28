package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One particular symbiote. An item component while it is an item, part of the player's state while it lives in them.
 *
 * @param colour glow colour, 0xRRGGBB
 */
public record Genome(Strain strain, int stage, int colour, Growth growth) {
    public static final int DEFAULT_COLOUR = 0x29DFEB;

    /** One that has learned nothing yet. */
    public Genome(Strain strain, int stage, int colour) {
        this(strain, stage, colour, Growth.NONE);
    }

    public static final Codec<Genome> CODEC = RecordCodecBuilder.create(i -> i.group(
            Strain.CODEC.fieldOf("strain").forGetter(Genome::strain),
            Codec.intRange(1, 3).optionalFieldOf("stage", 1).forGetter(Genome::stage),
            Codec.INT.optionalFieldOf("colour", DEFAULT_COLOUR).forGetter(Genome::colour),
            Growth.CODEC.optionalFieldOf("growth", Growth.NONE).forGetter(Genome::growth)
    ).apply(i, Genome::new));

    public static final StreamCodec<ByteBuf, Genome> STREAM_CODEC = StreamCodec.composite(
            Strain.STREAM_CODEC, Genome::strain,
            ByteBufCodecs.VAR_INT, Genome::stage,
            ByteBufCodecs.INT, Genome::colour,
            Growth.STREAM_CODEC, Genome::growth,
            Genome::new);

    public Genome withColour(int newColour) {
        return new Genome(strain, stage, newColour, growth);
    }

    public Genome withGrowth(Growth newGrowth) {
        return new Genome(strain, stage, colour, newGrowth);
    }
}
