package dev.scultech.form;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How someone in a Starling is in the air. Said by the server, for everybody's eyes: pose, flames and sounds follow from it. */
public enum FlightMode {
    /** On foot, or falling like anybody. */
    NONE,
    HOVER,
    /** Sprinting: goes where one looks. */
    FLY,
    BOOST,
    /** Out of power: down, slowly, until there is ground. Also without the suit, if it was taken away up there. */
    SINK;

    private static final FlightMode[] VALUES = values();
    public static final StreamCodec<ByteBuf, FlightMode> STREAM_CODEC = ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], FlightMode::ordinal);

    /** Carried by thrusters that obey. */
    public boolean flying() {
        return this == HOVER || this == FLY || this == BOOST;
    }
}
