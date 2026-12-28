package dev.scultech.form;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What lives in a player's body. */
public enum Host implements StringRepresentable {
    EMPTY, SYMBIOTE, NANITES;

    public static final Codec<Host> CODEC = StringRepresentable.fromEnum(Host::values);
    private static final Host[] VALUES = values();
    public static final StreamCodec<ByteBuf, Host> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], Host::ordinal);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
