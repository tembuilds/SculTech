package dev.scultech.form;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What lives in a player's body. */
public enum Host implements StringRepresentable {
    EMPTY, SYMBIOTE, NANITES,
    /** Both grown into one: the SculTech suit. Sculk takes its host for its own, as with a symbiote, but it has no genome. */
    FUSED;

    public static final Codec<Host> CODEC = StringRepresentable.fromEnum(Host::values);
    private static final Host[] VALUES = values();
    public static final StreamCodec<ByteBuf, Host> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], Host::ordinal);

    /** A suit lives in them, see {@link Implanting}. */
    public boolean implanted() {
        return this == NANITES || this == FUSED;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
