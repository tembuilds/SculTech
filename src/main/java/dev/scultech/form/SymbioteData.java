package dev.scultech.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Item component of a symbiote outside a body. */
public record SymbioteData(Genome genome, int ichor) {
    public static final Codec<SymbioteData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Genome.CODEC.fieldOf("genome").forGetter(SymbioteData::genome),
            Codec.INT.optionalFieldOf("ichor", 0).forGetter(SymbioteData::ichor)
    ).apply(i, SymbioteData::new));

    public static final StreamCodec<ByteBuf, SymbioteData> STREAM_CODEC = StreamCodec.composite(
            Genome.STREAM_CODEC, SymbioteData::genome,
            ByteBufCodecs.VAR_INT, SymbioteData::ichor,
            SymbioteData::new);
}
