package dev.scultech.logistics;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What a node does for one channel. INSERT puts into the host block, EXTRACT takes out of it. */
public enum Mode implements StringRepresentable {
    OFF, EXTRACT, INSERT, BOTH;

    public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);
    public static final StreamCodec<ByteBuf, Mode> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, 4)], Mode::ordinal);

    public boolean inserts() {
        return this == INSERT || this == BOTH;
    }

    public boolean extracts() {
        return this == EXTRACT || this == BOTH;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
