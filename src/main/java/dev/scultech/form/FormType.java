package dev.scultech.form;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** Everything that can be worn. What it does to the body: {@link FormStat}. */
public enum FormType implements StringRepresentable {
    RIVET(Path.TECH, 200_000),
    REAVER(Path.SYMBIOTE, 2_000),
    STALKER(Path.SYMBIOTE, 2_000),
    HOWLER(Path.SYMBIOTE, 2_000),
    BROOD(Path.SYMBIOTE, 2_000),
    /** The capacity is the default of the config, ask {@link SuitData#capacity()}. */
    STARLING(Path.TECH, 1_600_000),
    /** Nanobots that live in their wearer, see {@link Implanting}. The capacity is the default of the config too. */
    SILT(Path.TECH, 4_000_000),
    GRAPPLER(Path.SYMBIOTE, 2_000),
    /** Half suit, half symbiote, and lives in its wearer like the SILT. For energy and modules it is tech. The capacity is the default of the config too. */
    SCULTECH(Path.TECH, 8_000_000);

    public enum Path { TECH, SYMBIOTE }

    public static final Codec<FormType> CODEC = StringRepresentable.fromEnum(FormType::values);
    private static final FormType[] VALUES = values();
    public static final StreamCodec<ByteBuf, FormType> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], FormType::ordinal);

    public final Path path;
    /** FE for tech, mB of ichor for a symbiote. */
    public final int capacity;

    FormType(Path path, int capacity) {
        this.path = path;
        this.capacity = capacity;
    }

    public boolean isTech() {
        return path == Path.TECH;
    }

    /** Lives in its wearer as {@link #host}, comes out by itself and has no pad: other machines than a gantry build, paint and charge it. */
    public boolean implanted() {
        return this == SILT || this == SCULTECH;
    }

    /** What its wearer hosts. Only for those that are {@link #implanted}. */
    public Host host() {
        return this == SCULTECH ? Host.FUSED : Host.NANITES;
    }

    /** Carries its wearer through the air, and has the laser that goes with it. */
    public boolean flies() {
        return this == STARLING || implanted();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
