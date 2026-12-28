package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What a channel carries. Ichor is a fluid like any other, but never travels in a fluid channel, and nothing else in an ichor channel. */
public enum Kind implements StringRepresentable {
    ITEM, FLUID, ENERGY, ICHOR;

    public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
    public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, 4)], Kind::ordinal);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
